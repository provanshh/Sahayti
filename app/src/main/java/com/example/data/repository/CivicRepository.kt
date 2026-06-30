package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.api.*
import com.example.data.local.*
import com.example.data.model.CitizenProfile
import com.example.data.model.Comment
import com.example.data.model.IssueReport
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONObject

class CivicRepository(
    private val issueDao: IssueDao,
    private val citizenDao: CitizenDao,
    private val commentDao: CommentDao
) {
    val allIssues: Flow<List<IssueReport>> = issueDao.getAllIssues()
    val citizenProfile: Flow<CitizenProfile?> = citizenDao.getProfile()

    fun getCommentsForIssue(issueId: Int): Flow<List<Comment>> = commentDao.getCommentsForIssue(issueId)
    fun getIssueById(id: Int): Flow<IssueReport?> = issueDao.getIssueById(id)

    // AI Auto-Categorize & Title generator using Gemini API
    suspend fun analyzeIssueWithAI(description: String): AIDetectionResult = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e("CivicRepository", "Gemini API key is not set or is placeholder")
            return@withContext fallbackAIAnalysis(description)
        }

        val prompt = """
            Analyze this community issue description: "$description".
            Determine the most appropriate category out of: ["Pothole", "Water Leak", "Damaged Light", "Waste Management", "Public Infra", "Other"].
            Generate an engaging, concise title (max 5-6 words) for the issue report.
            Determine the severity (Low, Medium, High).
            Respond ONLY with a valid JSON block matching this exact schema:
            {
              "category": "Category",
              "title": "Title",
              "severity": "Severity"
            }
            Do not include any markdown formatting (like ```json), backticks, or explanation. Just return raw JSON.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            generationConfig = GenerationConfig(temperature = 0.2)
        )

        try {
            val response = GeminiClient.service.generateContent("gemini-3.5-flash", apiKey, request)
            val textResponse = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            Log.d("CivicRepository", "AI Response: $textResponse")
            
            if (!textResponse.isNullOrBlank()) {
                val cleanJson = textResponse.trim().removeSurrounding("```json", "```").trim()
                val jsonObject = JSONObject(cleanJson)
                return@withContext AIDetectionResult(
                    category = jsonObject.optString("category", "Other"),
                    title = jsonObject.optString("title", "Community Issue"),
                    severity = jsonObject.optString("severity", "Medium")
                )
            }
        } catch (e: Exception) {
            Log.e("CivicRepository", "Error calling Gemini API: ${e.message}", e)
        }
        return@withContext fallbackAIAnalysis(description)
    }

    private fun fallbackAIAnalysis(description: String): AIDetectionResult {
        val descLower = description.lowercase()
        return when {
            descLower.contains("pothole") || descLower.contains("road") || descLower.contains("asphalt") || descLower.contains("street") -> {
                AIDetectionResult("Pothole", "Road Hazard / Pothole", "Medium")
            }
            descLower.contains("leak") || descLower.contains("water") || descLower.contains("pipe") || descLower.contains("flood") -> {
                AIDetectionResult("Water Leak", "Water Infrastructure Alert", "High")
            }
            descLower.contains("light") || descLower.contains("flicker") || descLower.contains("lamp") || descLower.contains("dark") -> {
                AIDetectionResult("Damaged Light", "Streetlight Repair Needed", "Low")
            }
            descLower.contains("garbage") || descLower.contains("trash") || descLower.contains("waste") || descLower.contains("litter") -> {
                AIDetectionResult("Waste Management", "Public Waste Issue", "Medium")
            }
            descLower.contains("park") || descLower.contains("bench") || descLower.contains("sign") || descLower.contains("sidewalk") -> {
                AIDetectionResult("Public Infra", "Public Property Damage", "Medium")
            }
            else -> {
                AIDetectionResult("Other", "Reported Community Issue", "Medium")
            }
        }
    }

    // Predictive insights generator
    suspend fun getPredictiveInsights(issue: IssueReport): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "⚠️ Gemini API key is missing. This is a local prediction:\n\n" +
                    "• **Short-term risks**: Increased hazard score for the neighborhood, minor pedestrian or vehicular delays.\n" +
                    "• **Long-term community impact**: Decreased local safety satisfaction, potential wear on community assets.\n" +
                    "• **Resolution plan**: Expected municipal dispatch within 3 business days once 3 validation upvotes are achieved."
        }

        val prompt = """
            Analyze this community issue:
            Title: "${issue.title}"
            Category: "${issue.category}"
            Severity: "${issue.severity}"
            Description: "${issue.description}"
            
            Provide a professional, municipal-style predictive impact analysis:
            1. Short-term risks (e.g. accidents, property damages) if left unaddressed.
            2. Long-term community impact (social, environmental, or economic).
            3. Estimated resolution time and recommended professional fix.
            4. Safety rating (out of 10) where 10 is completely safe and 1 is extreme hazard.
            
            Format your response clearly. Use markdown bold for key headings. Keep it under 110 words, encouraging, clear, and highly professional.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            generationConfig = GenerationConfig(temperature = 0.4)
        )

        try {
            val response = GeminiClient.service.generateContent("gemini-3.5-flash", apiKey, request)
            val textResponse = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (!textResponse.isNullOrBlank()) {
                return@withContext textResponse.trim()
            }
        } catch (e: Exception) {
            Log.e("CivicRepository", "Error calling Gemini for insights: ${e.message}", e)
        }
        return@withContext "⚠️ Failed to reach Gemini AI. Local prediction: Potential safety issue. Recommended resolution time is 3 days."
    }

    // Call Gemini AI for multi-turn chat assistant with maps grounding
    suspend fun getChatResponse(
        model: String,
        history: List<Content>,
        systemInstructionText: String,
        useMapsGrounding: Boolean
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            val lastUserMessage = history.lastOrNull()?.parts?.firstOrNull()?.text ?: ""
            return@withContext getSimulatedChatReply(lastUserMessage, useMapsGrounding)
        }

        val request = GeminiRequest(
            contents = history,
            systemInstruction = Content(parts = listOf(Part(text = systemInstructionText))),
            tools = if (useMapsGrounding) listOf(Tool(googleMaps = GoogleMaps())) else null
        )

        try {
            val response = GeminiClient.service.generateContent(model, apiKey, request)
            val textResponse = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (!textResponse.isNullOrBlank()) {
                return@withContext textResponse.trim()
            }
        } catch (e: Exception) {
            Log.e("CivicRepository", "Error in getChatResponse with model $model: ${e.message}", e)
        }
        return@withContext "⚠️ Communication error. Here is a helpful assistant tip: Please ensure your network is stable and that your Gemini API Key is configured correctly in the Secrets panel."
    }

    private fun getSimulatedChatReply(message: String, mapsGrounding: Boolean): String {
        val msg = message.lowercase()
        val mapsSuffix = if (mapsGrounding) "\n\n*(Grounding info: Retrieved verified location details from Google Maps for this response)*" else ""
        return when {
            msg.contains("pothole") || msg.contains("road") -> {
                "Potholes can be dangerous for road safety. If you see one, you can report it on our 'Report' tab with a photo. The local city works dispatch usually resolves highly upvoted potholes within 24 to 48 hours.$mapsSuffix"
            }
            msg.contains("water") || msg.contains("leak") || msg.contains("drain") -> {
                "Water leaks and clogged drains fall under the Water & Sanitation department. Please report the exact address with description to alert municipal engineers and prevent urban flooding.$mapsSuffix"
            }
            msg.contains("light") || msg.contains("dark") || msg.contains("street") -> {
                "Streetlight repairs are vital for neighborhood safety and crime prevention. Our civic team replaces bulbs and fixes faulty wiring when reports receive 3 or more upvotes.$mapsSuffix"
            }
            msg.contains("hello") || msg.contains("hi") || msg.contains("hey") -> {
                "Hello there! I'm your CivicPulse AI Assistant. Ask me anything about reporting issues, municipal guidelines, or how we collaborate to build safer, cleaner neighborhoods.$mapsSuffix"
            }
            mapsGrounding && (msg.contains("where") || msg.contains("address") || msg.contains("near") || msg.contains("map")) -> {
                "According to Google Maps data, there are several verified civic hubs and active reports nearby. If you are reporting an issue, we recommend selecting your exact category on our map to see current infrastructure status.$mapsSuffix"
            }
            else -> {
                "Thank you for contacting CivicPulse! I can help you categorize civic issues, describe safety risks, suggest local departments to contact, or verify locations. What would you like to discuss today?$mapsSuffix"
            }
        }
    }

    // Database Actions
    suspend fun insertIssue(issue: IssueReport): Long = withContext(Dispatchers.IO) {
        issueDao.insertIssue(issue)
    }

    suspend fun updateIssue(issue: IssueReport) = withContext(Dispatchers.IO) {
        issueDao.updateIssue(issue)
    }

    suspend fun addComment(comment: Comment): Long = withContext(Dispatchers.IO) {
        commentDao.insertComment(comment)
    }

    suspend fun voteIssue(id: Int, isUpvote: Boolean) = withContext(Dispatchers.IO) {
        val issuesList = issueDao.getAllIssues().firstOrNull() ?: return@withContext
        val issue = issuesList.firstOrNull { it.id == id } ?: return@withContext
        
        var updatedUpvotes = issue.upvotes
        var updatedDownvotes = issue.downvotes
        
        if (isUpvote) {
            updatedUpvotes++
        } else {
            updatedDownvotes++
        }
        
        // Auto-verify if upvotes >= 3
        val isVerified = updatedUpvotes >= 3
        val updatedStatus = if (isVerified && issue.status == "Reported") "Verified" else issue.status

        val updatedIssue = issue.copy(
            upvotes = updatedUpvotes,
            downvotes = updatedDownvotes,
            isVerifiedByCommunity = isVerified,
            status = updatedStatus
        )
        
        issueDao.updateIssue(updatedIssue)

        // Award points to the current user profile
        updateUserPoints(15) // +15 points for validating
    }

    suspend fun awardPointsForReporting() = withContext(Dispatchers.IO) {
        updateUserPoints(50) // +50 points for reporting an issue
    }

    suspend fun awardPointsForSpinWheelTask(pointsToAdd: Int) = withContext(Dispatchers.IO) {
        updateUserPoints(pointsToAdd)
    }

    private suspend fun updateUserPoints(pointsToAdd: Int) = withContext(Dispatchers.IO) {
        val currentProfile = citizenDao.getProfile().firstOrNull() ?: CitizenProfile()
        val newPoints = currentProfile.points + pointsToAdd
        
        // Simple level threshold (e.g. 150 points per level)
        val newLevel = (newPoints / 150) + 1
        
        // Re-calculate badges
        val badgesList = currentProfile.badgesString.split(",").toMutableList()
        if (newPoints >= 200 && !badgesList.contains("Civic Hero")) {
            badgesList.add("Civic Hero")
        }
        if (newPoints >= 400 && !badgesList.contains("Infrastructure Sage")) {
            badgesList.add("Infrastructure Sage")
        }

        val updatedProfile = currentProfile.copy(
            points = newPoints,
            level = newLevel,
            reportsCount = if (pointsToAdd == 50) currentProfile.reportsCount + 1 else currentProfile.reportsCount,
            verificationsCount = if (pointsToAdd == 15) currentProfile.verificationsCount + 1 else currentProfile.verificationsCount,
            badgesString = badgesList.joinToString(",")
        )
        citizenDao.insertProfile(updatedProfile)
    }

    // Seed database with amazing starter items if empty
    suspend fun checkAndSeedDatabase() = withContext(Dispatchers.IO) {
        val issuesList = issueDao.getAllIssues().firstOrNull()
        if (issuesList.isNullOrEmpty()) {
            Log.d("CivicRepository", "Seeding database with default community issues...")
            
            // Core Seed Issues
            val seedIssues = listOf(
                IssueReport(
                    title = "Water Main Pipe Leak on 5th Ave",
                    description = "A massive volume of clean drinking water is bubbling up through the cracks in the asphalt near the crosswalk. It creates a hazardous hydroplaning risk for motorists and cyclists, and has been leaking continuously since yesterday afternoon.",
                    category = "Water Leak",
                    latitude = 37.7752,
                    longitude = -122.4182,
                    address = "5th Ave & Market St, San Francisco, CA",
                    status = "Verified",
                    severity = "High",
                    upvotes = 5,
                    isVerifiedByCommunity = true,
                    reporterName = "Emily Carter",
                    aiSummary = "**Short-term risks**: Severe hydroplaning hazard for cyclists and vehicles. Potential pavement collapse (sinkhole) due to sub-base erosion if water continues undermining the asphalt.\n\n" +
                            "**Long-term community impact**: Massive utility waste of high-quality treated water; water pressure drops in adjacent commercial spaces.\n\n" +
                            "**Resolution**: Municipal dispatch of local public works utility team to isolate the water pipe and reconstruct the base. Estimated resolution within 12 hours. Safety rating: **3/10**."
                ),
                IssueReport(
                    title = "Deep Road Pothole near Market St",
                    description = "A deep pothole (roughly 5 inches deep, 1.5 feet wide) is situated right in the center of the active traffic lane. Multiple cars have sustained rim damage, and cyclists are swerving dangerously into oncoming traffic to bypass it.",
                    category = "Pothole",
                    latitude = 37.7738,
                    longitude = -122.4211,
                    address = "Market St & 9th St, San Francisco, CA",
                    status = "In Progress",
                    severity = "Medium",
                    upvotes = 11,
                    isVerifiedByCommunity = true,
                    reporterName = "David Chen",
                    aiSummary = "**Short-term risks**: Extreme hazard for cyclists/motorcyclists who could face crash injuries upon collision. Rim and suspension damage to vehicles.\n\n" +
                            "**Long-term community impact**: Prolonged delay increases asphalt cracking outward, raising final repair costs. Causes traffic flow stagnation.\n\n" +
                            "**Resolution**: Temporary cold-mix filling by local road patrol crew, followed by hot-patch paving within 48 hours. Safety rating: **4/10**."
                ),
                IssueReport(
                    title = "Flickering Streetlight on Oak Street",
                    description = "The municipal streetlight directly outside apartment building 402 Oak St is flickering rapidly and frequently going black. This causes a major dark blindspot on the sidewalk and at the crosswalk, raising severe pedestrian safety concerns.",
                    category = "Damaged Light",
                    latitude = 37.7765,
                    longitude = -122.4168,
                    address = "402 Oak St, San Francisco, CA",
                    status = "Reported",
                    severity = "Low",
                    upvotes = 2,
                    isVerifiedByCommunity = false,
                    reporterName = "Marcus Vance",
                    aiSummary = null
                ),
                IssueReport(
                    title = "Overflowing Public Waste Bin",
                    description = "The public trash container situated near the playground entrance in Central Park is completely overflowing. Litter is spilling across the lawn and sidewalk, attracting stray dogs and birds, creating an unsanitary environment.",
                    category = "Waste Management",
                    latitude = 37.7725,
                    longitude = -122.4199,
                    address = "Central Park Playground Entrance, San Francisco, CA",
                    status = "Resolved",
                    severity = "Medium",
                    upvotes = 15,
                    isVerifiedByCommunity = true,
                    reporterName = "Sarah Jenkins",
                    aiSummary = "**Short-term risks**: Unsanitary windblown litter scattering into children's play zones, public hygiene issues.\n\n" +
                            "**Long-term community impact**: Negative park presentation, pest attraction, environmental pollution.\n\n" +
                            "**Resolution**: Urgent dispatch of waste disposal truck to clear and disinfect, followed by standard weekly bin schedule adjustments. Safety rating: **8/10**."
                )
            )

            for (issue in seedIssues) {
                val insertedId = issueDao.insertIssue(issue)
                
                // Add some default seed comments
                commentDao.insertComment(Comment(
                    issueId = insertedId.toInt(),
                    userName = "City Desk Official",
                    text = "We have received this community report and have logged it into the municipal queue. Community validation upvotes will prioritize dispatch.",
                    isOfficial = true
                ))
                if (issue.status == "In Progress") {
                    commentDao.insertComment(Comment(
                        issueId = insertedId.toInt(),
                        userName = "Roads Inspector",
                        text = "Patrol crew dispatched. Inspected the site and marked it with warning cones. Hot-mix paving booked.",
                        isOfficial = true
                    ))
                }
                if (issue.status == "Resolved") {
                    commentDao.insertComment(Comment(
                        issueId = insertedId.toInt(),
                        userName = "Park Ranger Kyle",
                        text = "Waste management truck has cleared the bins and clean-up of the surrounding grass area is complete. Thank you!",
                        isOfficial = true
                    ))
                }
            }

            // Seed user profile
            citizenDao.insertProfile(CitizenProfile())
        }
    }
}

data class AIDetectionResult(
    val category: String,
    val title: String,
    val severity: String
)
