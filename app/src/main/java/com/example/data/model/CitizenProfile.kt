package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "citizen_profile")
data class CitizenProfile(
    @PrimaryKey val id: Int = 1, // Single profile for the current user
    val name: String = "Active Citizen",
    val points: Int = 120, // Initial points
    val level: Int = 1,
    val reportsCount: Int = 2,
    val verificationsCount: Int = 4,
    val badgesString: String = "Pothole Patrol,Community Guardian" // Comma-separated list of earned badges
)
