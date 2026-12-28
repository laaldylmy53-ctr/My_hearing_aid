package com.example.audio

enum class EqPreset(
    val id: String,
    val titleAr: String,
    val defaultBandsDb: List<Float>,
    val defaultBassBoost: Int = 0,
    val speechClarity: Boolean = false
) {
    FLAT(
        id = "flat",
        titleAr = "متوازن",
        defaultBandsDb = listOf(0f, 0f, 0f, 0f, 0f)
    ),
    MUSIC(
        id = "music",
        titleAr = "موسيقى",
        defaultBandsDb = listOf(3.5f, 1.5f, -0.5f, 2.0f, 3.5f),
        defaultBassBoost = 250
    ),
    MOVIES(
        id = "movies",
        titleAr = "أفلام",
        defaultBandsDb = listOf(4.5f, 2.0f, 1.5f, 2.5f, 3.0f),
        defaultBassBoost = 400
    ),
    CALLS(
        id = "calls",
        titleAr = "مكالمات",
        defaultBandsDb = listOf(-4.0f, -1.0f, 4.0f, 5.0f, 1.5f),
        defaultBassBoost = 0,
        speechClarity = true
    ),
    BASS(
        id = "bass",
        titleAr = "Bass",
        defaultBandsDb = listOf(7.0f, 4.5f, 0f, 0.5f, 1.5f),
        defaultBassBoost = 750
    ),
    CUSTOM(
        id = "custom",
        titleAr = "مخصص",
        defaultBandsDb = listOf(0f, 0f, 0f, 0f, 0f)
    );

    companion object {
        fun fromId(id: String): EqPreset =
            entries.firstOrNull { it.id == id } ?: FLAT
    }
}

data class EqBandUi(
    val index: Int,
    val centerFreqHz: Int,
    val freqLabel: String,
    val minDb: Float,
    val maxDb: Float,
    val levelDb: Float
)

data class BluetoothAudioDevice(
    val key: String,
    val name: String,
    val address: String?,
    val batteryPercent: Int?,
    val isConnected: Boolean,
    val connectionTypeLabel: String
)

data class AudioEngineStatus(
    val equalizerAttached: Boolean = false,
    val bassBoostAttached: Boolean = false,
    val loudnessAttached: Boolean = false,
    val limiterAttached: Boolean = false,
    val bandCount: Int = 5,
    val statusNote: String = "تم تهيئة محرك الصوت"
)

fun formatFrequencyLabel(freqHz: Int): String = when {
    freqHz >= 1000 -> {
        val khz = freqHz / 1000f
        if (khz % 1f == 0f) "${khz.toInt()}k" else "${"%.1f".format(java.util.Locale.US, khz)}k"
    }
    else -> "$freqHz"
}

fun defaultEqBands(): List<EqBandUi> = listOf(
    EqBandUi(0, 60, "60", -12f, 12f, 0f),
    EqBandUi(1, 230, "230", -12f, 12f, 0f),
    EqBandUi(2, 910, "910", -12f, 12f, 0f),
    EqBandUi(3, 3600, "3.6k", -12f, 12f, 0f),
    EqBandUi(4, 14000, "14k", -12f, 12f, 0f)
)
