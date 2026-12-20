package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural PCM synthesizer for arcade SFX without bundled audio files.
 * Pre-generates short mono 16-bit waveforms on initialization and fails silently on
 * headless devices without an audio sink.
 */
class SoundEffects {
    private val sampleRate = 22050
    private val buffers = HashMap<GameEvent, ShortArray>()

    @Volatile
    var enabled: Boolean = true

    init {
        try {
            buffers[GameEvent.FIRE] = synthSweep(0.065f, 1180f, 360f, 0.22f)
            buffers[GameEvent.EXPLOSION] = synthNoiseBurst(0.22f, 0.40f)
            buffers[GameEvent.HIT] = synthNoiseBurst(0.16f, 0.45f)
            buffers[GameEvent.PICKUP] = synthArpeggio(floatArrayOf(587f, 880f, 1174f), 0.055f, 0.28f)
            buffers[GameEvent.SHIELD_BREAK] = synthSweep(0.18f, 920f, 220f, 0.34f)
            buffers[GameEvent.LEVEL_UP] = synthArpeggio(floatArrayOf(523f, 659f, 784f, 1046f), 0.07f, 0.32f)
            buffers[GameEvent.MISSION_COMPLETE] = synthArpeggio(floatArrayOf(659f, 784f, 988f, 1318f), 0.065f, 0.30f)
            buffers[GameEvent.GAME_OVER] = synthArpeggio(floatArrayOf(440f, 349f, 261f, 196f), 0.11f, 0.35f)
        } catch (_: Throwable) {
            // Gracefully ignore audio initialization failures.
        }
    }

    fun play(event: GameEvent) {
        if (!enabled) return
        val pcm = buffers[event] ?: return
        try {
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
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.setNotificationMarkerPosition(pcm.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    try {
                        t?.release()
                    } catch (_: Throwable) {
                    }
                }

                override fun onPeriodicNotification(t: AudioTrack?) = Unit
            })
            track.play()
        } catch (_: Throwable) {
            // Ignore playback failures on restricted/emulator audio sinks.
        }
    }

    private fun synthSweep(durationSec: Float, startHz: Float, endHz: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * t
            val env = (1f - t) * (1f - t)
            phase += 2.0 * PI * freq / sampleRate
            val sample = (sin(phase) * env * gain).coerceIn(-1.0, 1.0)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthNoiseBurst(durationSec: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var prev = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val env = (1f - t) * (1f - t)
            val white = Random.nextFloat() * 2f - 1f
            prev = prev * 0.65f + white * 0.35f
            val sample = (prev * env * gain).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthArpeggio(freqs: FloatArray, noteSec: Float, gain: Float): ShortArray {
        val perNote = (sampleRate * noteSec).toInt().coerceAtLeast(1)
        val out = ShortArray(freqs.size * perNote)
        var phase = 0.0
        freqs.forEachIndexed { noteIndex, freq ->
            for (i in 0 until perNote) {
                val t = i.toFloat() / perNote
                val env = (1f - t * 0.7f)
                phase += 2.0 * PI * freq / sampleRate
                val sample = (sin(phase) * env * gain).coerceIn(-1.0, 1.0)
                out[noteIndex * perNote + i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }
}
