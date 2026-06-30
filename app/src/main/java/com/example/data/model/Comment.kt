package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "comments")
data class Comment(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val issueId: Int,
    val userName: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isOfficial: Boolean = false
)
