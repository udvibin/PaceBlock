package com.paceblock.app.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Collections
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure-Kotlin PCM 16-bit mono waveform synthesizer played via [AudioTrack]
 * on [AudioAttributes.USAGE_MEDIA] / [AudioAttributes.CONTENT_TYPE_SONIFICATION].
 * Zero external audio files, zero buffering lag, full offline reliability.
 */
class ToneSynthesizer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activeTracks = Collections.synchronizedSet(mutableSetOf<AudioTrack>())

    /** Crisp short high pip for 3-2-1 countdown cues. */
    fun playCountdownPip(secondsLeft: Int, onComplete: (() -> Unit)? = null): Long {
        val freq = if (secondsLeft <= 1) 1174.66 else 987.77 // D6 for final pip, B5 for 3 & 2
        val samples = buildTone(
            frequencyHz = freq,
            durationMs = 85,
            volume = 0.45,
            attackMs = 6,
            releaseMs = 28,
            secondHarmonic = 0.12
        )
        return playPcm(samples, onComplete)
    }

    /** Bright ascending two-tone chime for Work / Active start. */
    fun playGoChime(onComplete: (() -> Unit)? = null): Long {
        val first = buildTone(
            frequencyHz = 523.25, // C5
            durationMs = 105,
            volume = 0.55,
            attackMs = 8,
            releaseMs = 24,
            secondHarmonic = 0.18
        )
        val gap = silenceSamples(25)
        val second = buildTone(
            frequencyHz = 783.99, // G5
            durationMs = 190,
            volume = 0.65,
            attackMs = 8,
            releaseMs = 65,
            secondHarmonic = 0.16
        )
        return playPcm(concat(first, gap, second), onComplete)
    }

    /** Calm descending warm tone for Rest / Pause start. */
    fun playRestChime(onComplete: (() -> Unit)? = null): Long {
        val first = buildTone(
            frequencyHz = 440.0, // A4
            durationMs = 140,
            volume = 0.50,
            attackMs = 14,
            releaseMs = 45,
            secondHarmonic = 0.08
        )
        val gap = silenceSamples(30)
        val second = buildTone(
            frequencyHz = 329.63, // E4
            durationMs = 240,
            volume = 0.48,
            attackMs = 14,
            releaseMs = 110,
            secondHarmonic = 0.06
        )
        return playPcm(concat(first, gap, second), onComplete)
    }

    /** Soft single amber ping for Prep / Transition phases. */
    fun playTransitionChime(onComplete: (() -> Unit)? = null): Long {
        val ping = buildTone(
            frequencyHz = 659.25, // E5
            durationMs = 185,
            volume = 0.48,
            attackMs = 12,
            releaseMs = 95,
            secondHarmonic = 0.10
        )
        return playPcm(ping, onComplete)
    }

    /** Sharp double-chirp for halfway notifications. */
    fun playHalfwayChirp(onComplete: (() -> Unit)? = null): Long {
        val chirp = buildTone(
            frequencyHz = 880.0, // A5
            durationMs = 75,
            volume = 0.55,
            attackMs = 5,
            releaseMs = 22,
            secondHarmonic = 0.15
        )
        val gap = silenceSamples(55)
        return playPcm(concat(chirp, gap, chirp), onComplete)
    }

    /** Celebratory 3-note ascending arpeggio for session completion. */
    fun playCompleteFanfare(onComplete: (() -> Unit)? = null): Long {
        val note1 = buildTone(
            frequencyHz = 523.25, // C5
            durationMs = 120,
            volume = 0.55,
            attackMs = 8,
            releaseMs = 30,
            secondHarmonic = 0.18
        )
        val note2 = buildTone(
            frequencyHz = 659.25, // E5
            durationMs = 120,
            volume = 0.58,
            attackMs = 8,
            releaseMs = 30,
            secondHarmonic = 0.18
        )
        val note3 = buildTone(
            frequencyHz = 783.99, // G5
            durationMs = 320,
            volume = 0.65,
            attackMs = 10,
            releaseMs = 150,
            secondHarmonic = 0.20
        )
        val gap = silenceSamples(30)
        return playPcm(concat(note1, gap, note2, gap, note3), onComplete)
    }

    fun release() {
        val tracks = synchronized(activeTracks) {
            activeTracks.toList().also { activeTracks.clear() }
        }
        tracks.forEach { safeReleaseTrack(it) }
        scope.cancel()
    }

    private fun playPcm(samples: ShortArray, onComplete: (() -> Unit)?): Long {
        val durationMs = ((samples.size * 1000L) / SAMPLE_RATE).coerceAtLeast(1L)
        if (samples.isEmpty()) {
            onComplete?.invoke()
            return 0L
        }

        val byteSize = samples.size * 2
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to create AudioTrack (headless/no-audio device?): ${t.message}")
            onComplete?.invoke()
            return 0L
        }

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            Log.w(TAG, "AudioTrack failed to initialize; skipping playback.")
            safeReleaseTrack(track)
            onComplete?.invoke()
            return 0L
        }

        activeTracks.add(track)
        scope.launch {
            try {
                val written = track.write(samples, 0, samples.size)
                if (written <= 0) {
                    Log.w(TAG, "AudioTrack write returned $written")
                    return@launch
                }
                track.play()
                delay(durationMs + CLEANUP_PADDING_MS)
            } catch (t: Throwable) {
                Log.w(TAG, "AudioTrack playback error: ${t.message}")
            } finally {
                activeTracks.remove(track)
                safeReleaseTrack(track)
                onComplete?.invoke()
            }
        }
        return durationMs
    }

    private fun safeReleaseTrack(track: AudioTrack) {
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
        } catch (_: Throwable) {
            // Ignore stop failures on already-stopped or torn-down tracks.
        }
        try {
            track.release()
        } catch (_: Throwable) {
            // Ignore release failures.
        }
    }

    private fun buildTone(
        frequencyHz: Double,
        durationMs: Int,
        volume: Double,
        attackMs: Int,
        releaseMs: Int,
        secondHarmonic: Double = 0.0
    ): ShortArray {
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        if (sampleCount <= 0) return ShortArray(0)

        val attackSamples = min((SAMPLE_RATE * attackMs) / 1000, sampleCount / 2).coerceAtLeast(1)
        val releaseSamples = min((SAMPLE_RATE * releaseMs) / 1000, sampleCount / 2).coerceAtLeast(1)
        val normalizer = 1.0 + secondHarmonic
        val maxAmp = (volume.coerceIn(0.0, 1.0) * Short.MAX_VALUE) / normalizer

        return ShortArray(sampleCount) { i ->
            val envelope = when {
                i < attackSamples -> {
                    // Smooth raised-cosine fade-in (zero click)
                    val x = i.toDouble() / attackSamples
                    0.5 * (1.0 - kotlin.math.cos(PI * x))
                }
                i >= sampleCount - releaseSamples -> {
                    // Smooth raised-cosine fade-out (zero pop)
                    val remaining = (sampleCount - 1 - i).coerceAtLeast(0)
                    val x = remaining.toDouble() / releaseSamples
                    0.5 * (1.0 - kotlin.math.cos(PI * x))
                }
                else -> 1.0
            }

            val phase = 2.0 * PI * frequencyHz * i / SAMPLE_RATE
            val wave = sin(phase) + secondHarmonic * sin(2.0 * phase)
            val sample = (wave * envelope * maxAmp).toInt()
            sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun silenceSamples(durationMs: Int): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count.coerceAtLeast(0))
    }

    private fun concat(vararg arrays: ShortArray): ShortArray {
        var total = 0
        for (arr in arrays) total += arr.size
        val out = ShortArray(total)
        var offset = 0
        for (arr in arrays) {
            arr.copyInto(out, destinationOffset = offset)
            offset += arr.size
        }
        return out
    }

    companion object {
        private const val TAG = "ToneSynthesizer"
        private const val SAMPLE_RATE = 24_000
        private const val CLEANUP_PADDING_MS = 45L
    }
}
