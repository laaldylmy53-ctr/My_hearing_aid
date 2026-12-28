package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import com.example.data.local.HeadphoneProfile
import kotlin.math.roundToInt

/**
 * Manages system media volume (STREAM_MUSIC) and global audio effects (Equalizer,
 * BassBoost, LoudnessEnhancer for speech clarity, and DynamicsProcessing Limiter on API 28+).
 *
 * Gracefully degrades to UI-tracked values if the device/ROM denies global session 0 effects.
 */
class AudioController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null

    private var currentStatus = AudioEngineStatus()
    private var bandsCache: List<EqBandUi> = defaultEqBands()

    private var speechClarityOn: Boolean = false
    private var limiterOn: Boolean = true
    private var bassBoostLevel: Int = 0

    init {
        attachEffects()
    }

    fun attachEffects(): AudioEngineStatus {
        releaseEffects()

        var eqAttached = false
        var bbAttached = false
        var leAttached = false
        var dpAttached = false

        runCatching {
            val eq = Equalizer(0, 0).apply { enabled = true }
            val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            val minDb = (range[0] / 100f).coerceAtLeast(-15f)
            val maxDb = (range[1] / 100f).coerceAtMost(15f)
            bandsCache = (0 until numBands).map { i ->
                val centerHz = (eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(20)
                val levelDb = (eq.getBandLevel(i.toShort()) / 100f).coerceIn(minDb, maxDb)
                EqBandUi(
                    index = i,
                    centerFreqHz = centerHz,
                    freqLabel = formatFrequencyLabel(centerHz),
                    minDb = minDb,
                    maxDb = maxDb,
                    levelDb = levelDb
                )
            }
            equalizer = eq
            eqAttached = true
        }.onFailure { e ->
            Log.w(TAG, "Global Equalizer unavailable: ${e.message}")
            bandsCache = defaultEqBands()
        }

        runCatching {
            val bb = BassBoost(0, 0).apply {
                if (strengthSupported) {
                    enabled = bassBoostLevel > 0
                    setStrength(bassBoostLevel.coerceIn(0, 1000).toShort())
                }
            }
            bassBoost = bb
            bbAttached = bb.strengthSupported
        }.onFailure { e ->
            Log.w(TAG, "Global BassBoost unavailable: ${e.message}")
        }

        runCatching {
            val le = LoudnessEnhancer(0).apply {
                setTargetGain(if (speechClarityOn) SPEECH_GAIN_MB else 0)
                enabled = speechClarityOn
            }
            loudnessEnhancer = le
            leAttached = true
        }.onFailure { e ->
            Log.w(TAG, "Global LoudnessEnhancer unavailable: ${e.message}")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    false, 0,
                    false, 0,
                    true
                ).build()
                val dp = DynamicsProcessing(0, 0, config)
                val limiter = DynamicsProcessing.Limiter(
                    true,
                    limiterOn,
                    0,
                    2.0f,
                    60.0f,
                    10.0f,
                    if (limiterOn) -1.5f else 0f,
                    0.0f
                )
                dp.setLimiterAllChannelsTo(limiter)
                dp.enabled = limiterOn
                dynamicsProcessing = dp
                dpAttached = true
            }.onFailure { e ->
                Log.w(TAG, "Global DynamicsProcessing Limiter unavailable: ${e.message}")
            }
        }

        val note = when {
            eqAttached && dpAttached -> "محرك الصوت والمحدد متصلان مباشرة بالنظام"
            eqAttached -> "المعادل متصل بالنظام"
            else -> "وضع المعاينة: هذا الجهاز يقيّد المؤثرات العامة للتطبيقات"
        }

        currentStatus = AudioEngineStatus(
            equalizerAttached = eqAttached,
            bassBoostAttached = bbAttached,
            loudnessAttached = leAttached,
            limiterAttached = dpAttached,
            bandCount = bandsCache.size,
            statusNote = note
        )
        return currentStatus
    }

    fun getStatus(): AudioEngineStatus = currentStatus

    fun getBands(): List<EqBandUi> = bandsCache

    fun getVolumePercent(): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((current.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun setVolumePercent(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun adjustVolumeStep(deltaSteps: Int): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val next = (current + deltaSteps).coerceIn(0, max)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        }
        return ((next.toFloat() / max.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun setBandLevelDb(bandIndex: Int, levelDb: Float): List<EqBandUi> {
        bandsCache = bandsCache.map { band ->
            if (band.index == bandIndex) {
                band.copy(levelDb = levelDb.coerceIn(band.minDb, band.maxDb))
            } else band
        }
        applyBandsToHardware()
        return bandsCache
    }

    fun setAllBandsDb(targetLevelsDb: List<Float>): List<EqBandUi> {
        val count = bandsCache.size
        bandsCache = bandsCache.mapIndexed { i, band ->
            val mapped = interpolateBand(targetLevelsDb, i, count)
            band.copy(levelDb = mapped.coerceIn(band.minDb, band.maxDb))
        }
        applyBandsToHardware()
        return bandsCache
    }

    fun setSpeechClarity(enabled: Boolean) {
        speechClarityOn = enabled
        applyBandsToHardware()
        runCatching {
            loudnessEnhancer?.apply {
                setTargetGain(if (enabled) SPEECH_GAIN_MB else 0)
                this.enabled = enabled
            }
        }
    }

    fun setBassBoost(strength: Int) {
        bassBoostLevel = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.apply {
                if (strengthSupported) {
                    enabled = bassBoostLevel > 0
                    setStrength(bassBoostLevel.toShort())
                }
            }
        }
    }

    fun setLimiterEnabled(enabled: Boolean) {
        limiterOn = enabled
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dynamicsProcessing?.apply {
                    val limiter = DynamicsProcessing.Limiter(
                        true,
                        enabled,
                        0,
                        2.0f,
                        60.0f,
                        10.0f,
                        if (enabled) -1.5f else 0f,
                        0.0f
                    )
                    setLimiterAllChannelsTo(limiter)
                    this.enabled = enabled
                }
            }
        }
        applyBandsToHardware()
    }

    fun applyProfile(profile: HeadphoneProfile) {
        setVolumePercent(profile.volumePercent)
        speechClarityOn = profile.speechClarityEnabled
        limiterOn = profile.limiterEnabled
        bassBoostLevel = profile.bassBoostStrength.coerceIn(0, 1000)
        setAllBandsDb(profile.parseBandLevelsDb())
        setBassBoost(bassBoostLevel)
        setSpeechClarity(speechClarityOn)
        setLimiterEnabled(limiterOn)
    }

    private fun applyBandsToHardware() {
        val eq = equalizer ?: return
        // Apply anti-distortion headroom drop if limiter is on and total positive boost is high
        val maxBoost = bandsCache.maxOfOrNull { it.levelDb } ?: 0f
        val speechBoostAtIndex = { hz: Int ->
            if (!speechClarityOn) 0f
            else when {
                hz in 1000..4500 -> 3.0f
                hz in 500..999 -> 1.2f
                hz < 180 -> -1.5f
                else -> 0f
            }
        }
        val headroomDrop = if (limiterOn && (maxBoost + if (speechClarityOn) 2.5f else 0f) > 6.5f) {
            -2.0f
        } else 0f

        bandsCache.forEach { band ->
            val effectiveDb = (band.levelDb + speechBoostAtIndex(band.centerFreqHz) + headroomDrop)
                .coerceIn(band.minDb, band.maxDb)
            val millibels = (effectiveDb * 100f).roundToInt().toShort()
            runCatching {
                eq.setBandLevel(band.index.toShort(), millibels)
            }
        }
    }

    private fun interpolateBand(source: List<Float>, targetIndex: Int, targetCount: Int): Float {
        if (source.isEmpty()) return 0f
        if (source.size == targetCount) return source[targetIndex]
        if (targetCount <= 1 || source.size == 1) return source.first()
        val pos = (targetIndex.toFloat() / (targetCount - 1)) * (source.size - 1)
        val low = pos.toInt().coerceIn(0, source.lastIndex)
        val high = (low + 1).coerceIn(0, source.lastIndex)
        val fraction = pos - low
        return source[low] * (1f - fraction) + source[high] * fraction
    }

    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        dynamicsProcessing = null
    }

    companion object {
        private const val TAG = "AudioController"
        private const val SPEECH_GAIN_MB = 250 // gentle +2.5 dB vocal presence boost
    }
}
