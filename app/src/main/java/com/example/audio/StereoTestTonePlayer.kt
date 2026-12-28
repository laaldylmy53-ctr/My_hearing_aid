package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plays a gentle warm acoustic chime through AudioTrack with mathematically exact
 * left/right stereo balance (-1f = full left, 0f = center, +1f = full right).
 */
class StereoTestTonePlayer {

    suspend fun playTone(
        balance: Float,
        forceChannel: Channel = Channel.BOTH
    ) = withContext(Dispatchers.Default) {
        val sampleRate = 44100
        val durationMs = 520
        val numSamples = (sampleRate * durationMs) / 1000
        val freqHz = when (forceChannel) {
            Channel.LEFT -> 440.0
            Channel.RIGHT -> 554.37
            Channel.BOTH -> 523.25
        }

        val leftGain = when (forceChannel) {
            Channel.LEFT -> 1.0f
            Channel.RIGHT -> 0.0f
            Channel.BOTH -> if (balance <= 0f) 1.0f else (1.0f - balance).coerceIn(0f, 1f)
        }
        val rightGain = when (forceChannel) {
            Channel.LEFT -> 0.0f
            Channel.RIGHT -> 1.0f
            Channel.BOTH -> if (balance >= 0f) 1.0f else (1.0f + balance).coerceIn(0f, 1f)
        }

        val buffer = ShortArray(numSamples * 2)
        val fadeSamples = (sampleRate * 0.045).toInt()
        for (i in 0 until numSamples) {
            val env = when {
                i < fadeSamples -> i.toFloat() / fadeSamples
                i > numSamples - fadeSamples -> (numSamples - i).toFloat() / fadeSamples
                else -> 1f
            }
            val sample = (sin(2.0 * PI * freqHz * i / sampleRate) * 0.35 +
                sin(2.0 * PI * (freqHz * 2.0) * i / sampleRate) * 0.08) * env
            val base = (sample * Short.MAX_VALUE).toInt()
            buffer[i * 2] = (base * leftGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            buffer[i * 2 + 1] = (base * rightGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(buffer.size * 2)
                .build()

            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep((durationMs + 80).toLong())
            track.stop()
            track.release()
        }
    }

    enum class Channel { LEFT, RIGHT, BOTH }
}
