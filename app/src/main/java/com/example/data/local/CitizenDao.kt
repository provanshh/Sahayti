package com.example.data.local

import androidx.room.*
import com.example.data.model.CitizenProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface CitizenDao {
    @Query("SELECT * FROM citizen_profile WHERE id = 1")
    fun getProfile(): Flow<CitizenProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: CitizenProfile)

    @Update
    suspend fun updateProfile(profile: CitizenProfile)
}
