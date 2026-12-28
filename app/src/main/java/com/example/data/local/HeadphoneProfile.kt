package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "headphone_profiles")
data class HeadphoneProfile(
    @PrimaryKey val deviceKey: String,
    val deviceName: String,
    val presetId: String,
    val bandLevelsCsv: String,
    val bassBoostStrength: Int,
    val speechClarityEnabled: Boolean,
    val limiterEnabled: Boolean,
    val volumePercent: Int,
    val balance: Float,
    val autoApply: Boolean = true,
    val lastConnectedAt: Long = System.currentTimeMillis()
) {
    fun parseBandLevelsDb(): List<Float> =
        bandLevelsCsv.split(",")
            .mapNotNull { it.trim().toFloatOrNull() }
            .ifEmpty { listOf(0f, 0f, 0f, 0f, 0f) }

    companion object {
        fun encodeBandLevels(levelsDb: List<Float>): String =
            levelsDb.joinToString(",") { "%.1f".format(java.util.Locale.US, it) }
    }
}
