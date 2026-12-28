package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ProfileRepository(private val dao: HeadphoneProfileDao) {
    val allProfiles: Flow<List<HeadphoneProfile>> = dao.getAllProfiles()

    fun observeProfile(deviceKey: String): Flow<HeadphoneProfile?> =
        dao.observeProfile(deviceKey)

    suspend fun getProfileOnce(deviceKey: String): HeadphoneProfile? =
        dao.getProfileOnce(deviceKey)

    suspend fun saveProfile(profile: HeadphoneProfile) =
        dao.upsertProfile(profile)

    suspend fun setAutoApply(deviceKey: String, autoApply: Boolean) =
        dao.updateAutoApply(deviceKey, autoApply)

    suspend fun deleteProfile(deviceKey: String) =
        dao.deleteProfile(deviceKey)
}
