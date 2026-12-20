package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural WebAudio-style synthesizer for crisp spell SFX without bundled MP3 assets.
 */
class MagicAudioEngine {
    @Volatile
    var isMuted: Boolean = false

    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    fun playCast(pitchScale: Float = 1.0f) {
        if (isMuted) return
        playTone(
            durationMs = 150,
            startFreq = 320f * pitchScale,
            endFreq = 860f * pitchScale,
            noiseMix = 0.25f,
            volume = 0.16f
        )
    }

    fun playSpellHeavy() {
        if (isMuted) return
        playTone(
            durationMs = 310,
            startFreq = 190f,
            endFreq = 620f,
            noiseMix = 0.38f,
            volume = 0.22f
        )
    }

    fun playHit(critical: Boolean = false) {
        if (isMuted) return
        playTone(
            durationMs = if (critical) 180 else 95,
            startFreq = if (critical) 280f else 210f,
            endFreq = 75f,
            noiseMix = 0.42f,
            volume = if (critical) 0.18f else 0.11f
        )
    }

    fun playHeal() {
        if (isMuted) return
        playChime(floatArrayOf(523.25f, 659.25f, 783.99f), 260, 0.14f)
    }

    fun playUpgrade() {
        if (isMuted) return
        playChime(floatArrayOf(587.33f, 880f, 1174.66f), 280, 0.15f)
    }

    fun playKill() {
        if (isMuted) return
        playChime(floatArrayOf(392f, 523.25f, 659.25f, 1046.5f), 420, 0.20f)
    }

    fun playTowerDown() {
        if (isMuted) return
        playTone(
            durationMs = 520,
            startFreq = 150f,
            endFreq = 45f,
            noiseMix = 0.6f,
            volume = 0.26f
        )
    }

    fun playVictory() {
        if (isMuted) return
        playChime(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 700, 0.22f)
    }

    fun playDefeat() {
        if (isMuted) return
        playChime(floatArrayOf(392f, 349.23f, 311.13f, 261.63f), 700, 0.20f)
    }

    fun playPing(urgent: Boolean = false) {
        if (isMuted) return
        if (urgent) {
            playChime(floatArrayOf(880f, 1174.66f, 880f), 260, 0.16f)
        } else {
            playChime(floatArrayOf(659.25f, 987.77f), 200, 0.14f)
        }
    }

    private fun playTone(
        durationMs: Int,
        startFreq: Float,
        endFreq: Float,
        noiseMix: Float,
        volume: Float
    ) {
        executor.execute {
            runCatching {
                val samples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(samples)
                var phase = 0.0
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val env = exp(-t * 4.5f) * (1f - t).coerceAtLeast(0f)
                    val freq = startFreq + (endFreq - startFreq) * t
                    phase += (2.0 * PI * freq) / sampleRate
                    val wave = sin(phase).toFloat()
                    val noise = (Random.nextFloat() * 2f - 1f)
                    val mixed = (wave * (1f - noiseMix) + noise * noiseMix) * env * volume
                    buffer[i] = (mixed * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }
                writeTrack(buffer)
            }
        }
    }

    private fun playChime(freqs: FloatArray, durationMs: Int, volume: Float) {
        executor.execute {
            runCatching {
                val samples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(samples)
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val env = exp(-t * 3.2f)
                    var sum = 0f
                    for (k in freqs.indices) {
                        val onset = k * 0.09f
                        if (t >= onset) {
                            val localT = (t - onset)
                            val localEnv = exp(-localT * 4.2f)
                            sum += sin(2.0 * PI * freqs[k] * i / sampleRate).toFloat() * localEnv
                        }
                    }
                    val valSample = (sum / freqs.size) * volume * env.coerceAtLeast(0.15f)
                    buffer[i] = (valSample * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                }
                writeTrack(buffer)
            }
        }
    }

    private fun writeTrack(buffer: ShortArray) {
        val byteLen = buffer.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(byteLen.coerceAtLeast(2048))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buffer, 0, buffer.size)
        track.play()
        Thread.sleep((buffer.size * 1000L / sampleRate) + 40L)
        track.release()
    }

    fun release() {
        executor.shutdownNow()
    }
}
