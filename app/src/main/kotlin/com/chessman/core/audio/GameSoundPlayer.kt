package com.chessman.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class ChessSoundEffect {
    MOVE,
    CAPTURE,
    CHECK,
    GAME_END,
}

/**
 * Lightweight, asset-free audio cue abstraction for gameplay feedback.
 */
interface GameSoundPlayer {
    fun play(effect: ChessSoundEffect)
}

object NoOpGameSoundPlayer : GameSoundPlayer {
    override fun play(effect: ChessSoundEffect) = Unit
}

/**
 * Synthesizes subtle wooden-tap and chime tones off the main thread via [AudioTrack].
 * Failures on devices or emulators without audio hardware are safely ignored.
 */
@Singleton
class AndroidGameSoundPlayer @Inject constructor() : GameSoundPlayer {

    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun play(effect: ChessSoundEffect) {
        audioScope.launch {
            runCatching {
                val samples = synthesizeSamples(effect)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
                    .build()

                try {
                    track.write(samples, 0, samples.size)
                    track.play()
                    val durationMs = (samples.size * 1000L) / SAMPLE_RATE_HZ + 15L
                    delay(durationMs)
                } finally {
                    runCatching { track.stop() }
                    track.release()
                }
            }
        }
    }

    private fun synthesizeSamples(effect: ChessSoundEffect): ShortArray {
        val (freqHz, durationMs, decay, amplitude) = when (effect) {
            ChessSoundEffect.MOVE -> ToneSpec(freqHz = 260.0, durationMs = 36, decay = 95.0, amplitude = 0.25)
            ChessSoundEffect.CAPTURE -> ToneSpec(freqHz = 195.0, durationMs = 48, decay = 70.0, amplitude = 0.34)
            ChessSoundEffect.CHECK -> ToneSpec(freqHz = 520.0, durationMs = 70, decay = 40.0, amplitude = 0.28)
            ChessSoundEffect.GAME_END -> ToneSpec(freqHz = 440.0, durationMs = 110, decay = 24.0, amplitude = 0.28)
        }
        val count = (SAMPLE_RATE_HZ * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE_HZ
            val envelope = exp(-decay * t)
            val wave = sin(2.0 * PI * freqHz * t)
            (wave * envelope * amplitude * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private data class ToneSpec(
        val freqHz: Double,
        val durationMs: Int,
        val decay: Double,
        val amplitude: Double,
    )

    private companion object {
        const val SAMPLE_RATE_HZ = 22_050
    }
}
