package com.example.data.local

import androidx.room.*
import com.example.data.model.IssueReport
import kotlinx.coroutines.flow.Flow

@Dao
interface IssueDao {
    @Query("SELECT * FROM issues ORDER BY timestamp DESC")
    fun getAllIssues(): Flow<List<IssueReport>>

    @Query("SELECT * FROM issues WHERE id = :id")
    fun getIssueById(id: Int): Flow<IssueReport?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssue(issue: IssueReport): Long

    @Update
    suspend fun updateIssue(issue: IssueReport)

    @Delete
    suspend fun deleteIssue(issue: IssueReport)
}
