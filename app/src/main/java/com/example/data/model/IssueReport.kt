package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "issues")
data class IssueReport(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val category: String, // Pothole, Water Leak, Damaged Light, Waste Management, Public Infra, Other
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val imageUrl: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "Reported", // Reported, Validating, Verified, In Progress, Resolved
    val severity: String = "Medium", // Low, Medium, High
    val reporterName: String = "Citizen",
    val upvotes: Int = 0,
    val downvotes: Int = 0,
    val isVerifiedByCommunity: Boolean = false,
    val aiSummary: String? = null // For storing predictive impact insights from Gemini
) : Serializable
