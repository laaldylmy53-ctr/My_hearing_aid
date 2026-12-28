package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HeadphoneProfileDao {
    @Query("SELECT * FROM headphone_profiles ORDER BY lastConnectedAt DESC")
    fun getAllProfiles(): Flow<List<HeadphoneProfile>>

    @Query("SELECT * FROM headphone_profiles WHERE deviceKey = :deviceKey LIMIT 1")
    fun observeProfile(deviceKey: String): Flow<HeadphoneProfile?>

    @Query("SELECT * FROM headphone_profiles WHERE deviceKey = :deviceKey LIMIT 1")
    suspend fun getProfileOnce(deviceKey: String): HeadphoneProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: HeadphoneProfile)

    @Query("UPDATE headphone_profiles SET autoApply = :autoApply WHERE deviceKey = :deviceKey")
    suspend fun updateAutoApply(deviceKey: String, autoApply: Boolean)

    @Query("DELETE FROM headphone_profiles WHERE deviceKey = :deviceKey")
    suspend fun deleteProfile(deviceKey: String)
}
