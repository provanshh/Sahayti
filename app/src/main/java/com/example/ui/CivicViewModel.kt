package com.example.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.CitizenProfile
import com.example.data.model.Comment
import com.example.data.model.IssueReport
import com.example.data.repository.CivicRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class CivicViewModel(private val repository: CivicRepository) : ViewModel() {

    // Issues list state
    val issuesState: StateFlow<List<IssueReport>> = repository.allIssues
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // User Profile state
    val profileState: StateFlow<CitizenProfile?> = repository.citizenProfile
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Draft state for reporting new issues
    var draftTitle by mutableStateOf("")
    var draftDescription by mutableStateOf("")
    var draftCategory by mutableStateOf("Other")
    var draftSeverity by mutableStateOf("Medium")
    var draftAddress by mutableStateOf("Market St, San Francisco, CA")
    var draftLatitude by mutableStateOf(37.7749)
    var draftLongitude by mutableStateOf(-122.4194)
    var draftImageUrl by mutableStateOf<String?>(null)

    // UI flags
    var isAIAnalyzingDraft by mutableStateOf(false)
        private set

    // Selected issue for detail screen
    private val _selectedIssueId = MutableStateFlow<Int?>(null)
    val selectedIssue: StateFlow<IssueReport?> = _selectedIssueId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else repository.getIssueById(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Comments for active selected issue
    val activeComments: StateFlow<List<Comment>> = _selectedIssueId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.getCommentsForIssue(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Gemini Predictive insights state
    private val _predictiveInsights = MutableStateFlow<String?>(null)
    val predictiveInsights: StateFlow<String?> = _predictiveInsights.asStateFlow()

    var isGeneratingInsights by mutableStateOf(false)
        private set

    // Real-time Notification System state
    private val _notifications = MutableStateFlow<List<CivicNotification>>(listOf(
        CivicNotification(
            title = "Pothole Report Escalated! 🚀",
            desc = "Your reported pothole in BTM 4th Block has been verified by 3 citizens and escalated to Public Works.",
            issueTitle = "Large Road Pothole",
            timestamp = System.currentTimeMillis() - 3600000 * 2
        ),
        CivicNotification(
            title = "Water Leakage In Progress 💧",
            desc = "The broken water main report on 24th Main Road has been assigned to the Water Supply Board.",
            issueTitle = "Water Leakage Main Road",
            timestamp = System.currentTimeMillis() - 3600000 * 8
        )
    ))
    val notifications: StateFlow<List<CivicNotification>> = _notifications.asStateFlow()

    // Global Theme Preference State
    private val _themePreference = MutableStateFlow("Light")
    val themePreference: StateFlow<String> = _themePreference.asStateFlow()

    fun setThemePreference(preference: String) {
        _themePreference.value = preference
    }

    fun addNotification(title: String, desc: String, issueTitle: String, type: String = "INFO") {
        val newNotification = CivicNotification(
            title = title,
            desc = desc,
            issueTitle = issueTitle,
            timestamp = System.currentTimeMillis(),
            type = type
        )
        _notifications.value = listOf(newNotification) + _notifications.value
    }

    fun markAllNotificationsRead() {
        _notifications.value = _notifications.value.map { it.copy(isRead = true) }
    }

    fun updateIssueStatus(id: Int, newStatus: String) {
        viewModelScope.launch {
            val issuesList = repository.allIssues.first()
            val issue = issuesList.firstOrNull { it.id == id } ?: return@launch
            val updated = issue.copy(status = newStatus)
            repository.updateIssue(updated)
            
            val descText = when (newStatus) {
                "In Progress" -> "A municipal work crew has accepted the ticket and maintenance has commenced."
                "Resolved" -> "Civic crews have resolved and closed the issue! Thank you for your support."
                "Verified" -> "The community has validated this issue. It is now escalated to official municipal coordinators."
                else -> "The status has been updated to $newStatus."
            }
            
            addNotification(
                title = "Status Changed: $newStatus 🔔",
                desc = "The report \"${issue.title}\" has been marked as $newStatus. $descText",
                issueTitle = issue.title,
                type = "STATUS"
            )
        }
    }

    init {
        // Run database initialization seed on start
        viewModelScope.launch {
            repository.checkAndSeedDatabase()
        }
    }

    fun selectIssue(id: Int?) {
        _selectedIssueId.value = id
        _predictiveInsights.value = null // Reset insights
        if (id != null) {
            viewModelScope.launch {
                // Pre-load if already exists in issue, or keep null
                val issue = issuesState.value.firstOrNull { it.id == id }
                _predictiveInsights.value = issue?.aiSummary
            }
        }
    }

    // AI Auto-Fill draft fields based on the description
    fun autoFillDraftWithAI() {
        if (draftDescription.isBlank()) return
        viewModelScope.launch {
            isAIAnalyzingDraft = true
            val result = repository.analyzeIssueWithAI(draftDescription)
            draftTitle = result.title
            draftCategory = result.category
            draftSeverity = result.severity
            isAIAnalyzingDraft = false
        }
    }

    // Submit new report
    fun submitReport(reporterName: String, onSuccess: () -> Unit) {
        if (draftTitle.isBlank() || draftDescription.isBlank()) return
        viewModelScope.launch {
            val finalReporterName = reporterName.ifBlank { "Citizen" }
            
            // Randomize position slightly around base draft coord to simulate placing on custom map
            val offsetLat = (Math.random() - 0.5) * 0.015
            val offsetLng = (Math.random() - 0.5) * 0.015
            val finalLat = draftLatitude + offsetLat
            val finalLng = draftLongitude + offsetLng

            val newIssue = IssueReport(
                title = draftTitle,
                description = draftDescription,
                category = draftCategory,
                severity = draftSeverity,
                address = draftAddress,
                latitude = finalLat,
                longitude = finalLng,
                reporterName = finalReporterName,
                imageUrl = draftImageUrl
            )

            val insertedId = repository.insertIssue(newIssue)
            
            // Add initial welcome comment
            repository.addComment(Comment(
                issueId = insertedId.toInt(),
                userName = "Civic Desk Official",
                text = "Thank you for reporting this issue! It has been successfully listed. Other community members can now upvote to validate and escalate this report.",
                isOfficial = true
            ))

            // Reward points to reporter
            repository.awardPointsForReporting()

            // Trigger notification
            addNotification(
                title = "New Issue Reported! 📣",
                desc = "Your report \"${draftTitle}\" was successfully submitted near ${draftAddress}. Earned +50 Civic Points!",
                issueTitle = draftTitle
            )

            // Reset draft
            resetDraft()
            onSuccess()
        }
    }

    private fun resetDraft() {
        draftTitle = ""
        draftDescription = ""
        draftCategory = "Other"
        draftSeverity = "Medium"
        draftAddress = "Market St, San Francisco, CA"
        draftLatitude = 37.7749;
        draftLongitude = -122.4194;
        draftImageUrl = null
    }

    fun awardPointsForSpinWheelTask(points: Int, taskName: String) {
        viewModelScope.launch {
            repository.awardPointsForSpinWheelTask(points)
            addNotification(
                title = "Task Completed! 🎉",
                desc = "You completed the task \"$taskName\"! Earned +$points Civic Points!",
                issueTitle = "Spin Wheel Challenge",
                type = "REWARD"
            )
        }
    }

    // Upvote / Community verification of an issue
    fun upvoteIssue(id: Int) {
        viewModelScope.launch {
            repository.voteIssue(id, isUpvote = true)
            // Trigger notifications for verification milestone
            val updatedIssuesList = issuesState.value
            val issue = updatedIssuesList.firstOrNull { it.id == id }
            if (issue != null) {
                if (issue.upvotes == 3) {
                    addNotification(
                        title = "Issue Escalated! 🚀",
                        desc = "The issue \"${issue.title}\" has received 3 validations and is now escalated to official municipal departments. You earned +15 Civic Points for validating!",
                        issueTitle = issue.title,
                        type = "STATUS"
                    )
                } else {
                    addNotification(
                        title = "Validation Received 👍",
                        desc = "The issue \"${issue.title}\" received a new community validation. Currently at ${issue.upvotes}/3 upvotes. You earned +15 Civic Points!",
                        issueTitle = issue.title,
                        type = "UPVOTE"
                    )
                }
            }
        }
    }

    // Add a comment to an issue
    fun addComment(issueId: Int, userName: String, text: String, isOfficial: Boolean = false) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.addComment(
                Comment(
                    issueId = issueId,
                    userName = userName.ifBlank { "Citizen" },
                    text = text,
                    isOfficial = isOfficial
                )
            )
        }
    }

    // Call Gemini AI for community impact insights
    fun generatePredictiveInsights(issue: IssueReport) {
        if (isGeneratingInsights) return
        viewModelScope.launch {
            isGeneratingInsights = true
            val insights = repository.getPredictiveInsights(issue)
            
            // Store results inside Room so user doesn't have to regenerate
            val updatedIssue = issue.copy(aiSummary = insights)
            repository.updateIssue(updatedIssue)
            
            _predictiveInsights.value = insights
            isGeneratingInsights = false
        }
    }

    // Chatbot States
    val chatMessages = androidx.compose.runtime.mutableStateListOf<ChatMessage>().apply {
        add(ChatMessage(sender = ChatSender.SYSTEM, text = "Hello! I am your CivicPulse AI Assistant. How can I assist you with city reporting, community safety, or maps verification today?"))
    }
    var selectedModel by mutableStateOf("gemini-3.5-flash")
    var useMapsGrounding by mutableStateOf(true)
    var isChatThinking by mutableStateOf(false)

    // Voice Companion States
    var isVoiceActive by mutableStateOf(false)
    var voiceStateText by mutableStateOf("Idle")

    // TTS speak event callback (triggered in ViewModel, handled in UI)
    var onSpeakRequested: ((String) -> Unit)? = null

    fun sendChatMessage(text: String) {
        if (text.isBlank()) return
        val userMsg = ChatMessage(sender = ChatSender.USER, text = text)
        chatMessages.add(userMsg)
        
        viewModelScope.launch {
            isChatThinking = true
            
            // Map our chat messages to Gemini's REST API Content list
            val apiHistory = chatMessages
                .filter { it.sender != ChatSender.SYSTEM } // Skip system intro
                .map { msg ->
                    com.example.api.Content(
                        parts = listOf(com.example.api.Part(text = msg.text)),
                        role = if (msg.sender == ChatSender.USER) "user" else "model"
                    )
                }

            val systemPrompt = """
                You are CivicPulse AI, a smart, polite, and helpful assistant designed for the CivicPulse Android platform.
                Your job is to assist citizens in reporting community issues (like potholes, water leaks, broken streetlights, or waste management).
                Provide useful advice on community guidelines, municipal departments, and report escalation (e.g. 3 verification upvotes escalates an issue to city works).
                Be concise, encouraging, and informative. Keep responses under 130 words.
            """.trimIndent()

            val aiResponse = repository.getChatResponse(
                model = selectedModel,
                history = apiHistory,
                systemInstructionText = systemPrompt,
                useMapsGrounding = useMapsGrounding
            )

            chatMessages.add(ChatMessage(sender = ChatSender.GEMINI, text = aiResponse))
            isChatThinking = false

            // If user is using the Voice companion, read aloud the response
            if (isVoiceActive) {
                voiceStateText = "Speaking..."
                onSpeakRequested?.invoke(aiResponse)
            }
        }
    }

    fun startVoiceAssistant() {
        isVoiceActive = true
        voiceStateText = "Listening..."
        onSpeakRequested?.invoke("Hello! I am your real-time Voice Assistant. Please say something or type your question!")
    }

    fun stopVoiceAssistant() {
        isVoiceActive = false
        voiceStateText = "Idle"
    }

    // Community Chat Section States
    val communityPosts = androidx.compose.runtime.mutableStateListOf<CommunityPost>().apply {
        add(CommunityPost(
            userName = "Ananya Sharma",
            text = "Anyone else facing water pressure issues in Koramangala 4th block today? Hope the municipal desk is onto it.",
            timestamp = "10m ago",
            likes = 5,
            comments = listOf(
                CommunityComment(userName = "Amit Verma", text = "Yes, it is very low in our block too. Hope it's fixed soon.", timestamp = "8m ago"),
                CommunityComment(userName = "Rajesh K", text = "I reported it through the Map tab. Status is currently 'In Progress'.", timestamp = "5m ago")
            )
        ))
        add(CommunityPost(
            userName = "Michael Chang",
            text = "Thank you to the municipal team for repairing the street light on 10th cross! It looks so bright and safe now.",
            timestamp = "1h ago",
            likes = 12,
            comments = listOf(
                CommunityComment(userName = "Priyah S", text = "Awesome work! Civic Pulse really helps get things resolved.", timestamp = "45m ago")
            )
        ))
        add(CommunityPost(
            userName = "Meera Joshi",
            text = "Please segregate plastic bottles and dry waste before throwing them in the community garbage collectors. Let's keep our environment clean!",
            timestamp = "3h ago",
            likes = 8,
            comments = listOf(
                CommunityComment(userName = "Kiran Patel", text = "Absolutely, waste segregation makes a massive difference!", timestamp = "2h ago")
            )
        ))
    }

    fun addCommunityPost(userName: String, text: String) {
        if (text.isBlank()) return
        val authorName = userName.ifBlank { "Citizen" }
        communityPosts.add(0, CommunityPost(
            userName = authorName,
            text = text,
            timestamp = "Just now",
            likes = 0
        ))
    }

    fun likeCommunityPost(postId: String) {
        val index = communityPosts.indexOfFirst { it.id == postId }
        if (index != -1) {
            val post = communityPosts[index]
            val isLikedNow = !post.isLiked
            val newLikes = if (isLikedNow) post.likes + 1 else post.likes - 1
            communityPosts[index] = post.copy(likes = newLikes, isLiked = isLikedNow)
        }
    }

    fun commentOnCommunityPost(postId: String, userName: String, text: String) {
        if (text.isBlank()) return
        val index = communityPosts.indexOfFirst { it.id == postId }
        if (index != -1) {
            val post = communityPosts[index]
            val authorName = userName.ifBlank { "Citizen" }
            val updatedComments = post.comments + CommunityComment(
                userName = authorName,
                text = text,
                timestamp = "Just now"
            )
            communityPosts[index] = post.copy(comments = updatedComments)
        }
    }
}

enum class ChatSender {
    USER, GEMINI, SYSTEM
}

data class CommunityPost(
    val id: String = java.util.UUID.randomUUID().toString(),
    val userName: String,
    val text: String,
    val timestamp: String,
    val likes: Int,
    val isLiked: Boolean = false,
    val comments: List<CommunityComment> = emptyList()
)

data class CommunityComment(
    val id: String = java.util.UUID.randomUUID().toString(),
    val userName: String,
    val text: String,
    val timestamp: String
)

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: ChatSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

class CivicViewModelFactory(private val repository: CivicRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CivicViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CivicViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

data class CivicNotification(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val desc: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val issueTitle: String,
    val type: String = "INFO"
)
