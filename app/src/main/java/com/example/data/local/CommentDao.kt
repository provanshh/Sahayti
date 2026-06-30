package com.example.data.local

import androidx.room.*
import com.example.data.model.Comment
import kotlinx.coroutines.flow.Flow

@Dao
interface CommentDao {
    @Query("SELECT * FROM comments WHERE issueId = :issueId ORDER BY timestamp ASC")
    fun getCommentsForIssue(issueId: Int): Flow<List<Comment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: Comment): Long
}
