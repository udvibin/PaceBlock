package com.paceblock.app.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.paceblock.app.diagnostics.DiagnosticCategory
import com.paceblock.app.diagnostics.DiagnosticLevel
import com.paceblock.app.diagnostics.DiagnosticsBridge
import com.paceblock.app.model.PhaseKind
import com.paceblock.app.model.TimelinePhase
import com.paceblock.app.model.TimerEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Coordinates synthesized PCM cues, optional on-device [TextToSpeech],
 * transient music-ducking audio focus ([AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK]),
 * and distinct haptic [VibrationEffect] patterns.
 */
class CueAudioController(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val toneSynthesizer = ToneSynthesizer()

    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val vibrator: Vibrator? = resolveVibrator(appContext)

    private val cueAudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { /* no-op */ }

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(cueAudioAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()

    private val activeFocusHolders = AtomicInteger(0)
    private val utteranceCounter = AtomicInteger(0)
    private val pendingUtteranceTokens = ConcurrentHashMap<String, AtomicBoolean>()

    @Volatile
    private var tts: TextToSpeech? = null
    private val ttsInitializing = AtomicBoolean(false)
    private val ttsReady = AtomicBoolean(false)
    @Volatile
    private var pendingSpeech: String? = null
    private val isShutdown = AtomicBoolean(false)

    /**
     * Dispatches tone, optional TTS voice announcement, and haptic feedback for a [TimerEvent].
     * Haptics still fire when [muted] is true so cues remain noticeable while silent or pocketed.
     */
    fun handleEvent(event: TimerEvent, muted: Boolean, ttsEnabled: Boolean) {
        if (isShutdown.get()) return

        when (event) {
            is TimerEvent.CountdownPip -> {
                vibrateCountdownPip()
                if (!muted) {
                    playWithDucking(safetyTimeoutMs = 1_200L) { done ->
                        toneSynthesizer.playCountdownPip(event.secondsLeft, onComplete = done)
                    }
                }
            }

            is TimerEvent.PhaseStarted -> {
                val phase = event.phase
                vibrateForPhase(phase.kind)
                if (!muted) {
                    playWithDucking(safetyTimeoutMs = 1_800L) { done ->
                        when (phase.kind) {
                            PhaseKind.WORK, PhaseKind.MANUAL_WORK ->
                                toneSynthesizer.playGoChime(onComplete = done)
                            PhaseKind.REST ->
                                toneSynthesizer.playRestChime(onComplete = done)
                            PhaseKind.PREP, PhaseKind.TRANSITION ->
                                toneSynthesizer.playTransitionChime(onComplete = done)
                        }
                    }
                    if (ttsEnabled) {
                        val phrase = buildPhaseAnnouncement(phase)
                        if (phrase.isNotBlank()) {
                            speakDelayed(phrase, delayMs = TTS_AFTER_CHIME_DELAY_MS)
                        }
                    }
                }
            }

            is TimerEvent.HalfwayReached -> {
                vibrateHalfway()
                if (!muted) {
                    playWithDucking(safetyTimeoutMs = 1_500L) { done ->
                        toneSynthesizer.playHalfwayChirp(onComplete = done)
                    }
                    if (ttsEnabled) {
                        val note = event.phase.cueNote.trim()
                        val phrase = if (note.isNotEmpty()) "Halfway. $note" else "Halfway"
                        speakDelayed(phrase, delayMs = TTS_AFTER_CHIME_DELAY_MS)
                    }
                }
            }

            TimerEvent.SessionCompleted -> {
                vibrateComplete()
                if (!muted) {
                    playWithDucking(safetyTimeoutMs = 2_200L) { done ->
                        toneSynthesizer.playCompleteFanfare(onComplete = done)
                    }
                    if (ttsEnabled) {
                        speakDelayed("Session complete", delayMs = TTS_AFTER_FANFARE_DELAY_MS)
                    }
                }
            }
        }
    }

    /** Optionally pre-warm TTS lazily once user enables it. Safe to call repeatedly. */
    fun warmUpTtsIfNeeded() {
        if (isShutdown.get()) return
        ensureTtsInitialized()
    }

    fun shutdown() {
        if (!isShutdown.compareAndSet(false, true)) return
        toneSynthesizer.release()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (t: Throwable) {
            Log.w(TAG, "Error shutting down TTS: ${t.message}")
        } finally {
            tts = null
            ttsReady.set(false)
            pendingSpeech = null
        }
        pendingUtteranceTokens.clear()
        forceAbandonAudioFocus()
        scope.cancel()
    }

    private fun playWithDucking(
        safetyTimeoutMs: Long,
        block: (onComplete: () -> Unit) -> Unit
    ) {
        val tokenReleased = AtomicBoolean(false)
        val releaseFocus = {
            if (tokenReleased.compareAndSet(false, true)) {
                releaseAudioFocus()
            }
        }

        acquireAudioFocus()
        scope.launch {
            delay(safetyTimeoutMs)
            releaseFocus()
        }

        try {
            block(releaseFocus)
        } catch (t: Throwable) {
            Log.w(TAG, "Cue playback failed: ${t.message}")
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.AUDIO,
                event = "cue_error",
                detail = "playback: ${t.javaClass.simpleName}: ${t.message}",
                level = DiagnosticLevel.WARN
            )
            releaseFocus()
        }
    }

    private fun acquireAudioFocus() {
        val am = audioManager ?: return
        if (activeFocusHolders.incrementAndGet() == 1) {
            try {
                val result = am.requestAudioFocus(focusRequest)
                if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    DiagnosticsBridge.recorder?.record(
                        category = DiagnosticCategory.AUDIO,
                        event = "audio_focus_denied",
                        detail = "result=$result",
                        level = DiagnosticLevel.WARN
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "requestAudioFocus failed: ${t.message}")
                DiagnosticsBridge.recorder?.record(
                    category = DiagnosticCategory.AUDIO,
                    event = "cue_error",
                    detail = "requestAudioFocus: ${t.javaClass.simpleName}: ${t.message}",
                    level = DiagnosticLevel.WARN
                )
            }
        }
    }

    private fun releaseAudioFocus() {
        val remaining = activeFocusHolders.decrementAndGet()
        if (remaining <= 0) {
            activeFocusHolders.set(0)
            try {
                audioManager?.abandonAudioFocusRequest(focusRequest)
            } catch (t: Throwable) {
                Log.w(TAG, "abandonAudioFocusRequest failed: ${t.message}")
            }
        }
    }

    private fun forceAbandonAudioFocus() {
        activeFocusHolders.set(0)
        try {
            audioManager?.abandonAudioFocusRequest(focusRequest)
        } catch (_: Throwable) {
            // Ignore cleanup failures.
        }
    }

    private fun speakDelayed(text: String, delayMs: Long) {
        ensureTtsInitialized()
        scope.launch {
            delay(delayMs)
            if (isShutdown.get()) return@launch
            speakNow(text)
        }
    }

    private fun ensureTtsInitialized() {
        if (ttsReady.get() || isShutdown.get()) return
        if (!ttsInitializing.compareAndSet(false, true)) return

        try {
            val engine = TextToSpeech(appContext) { status ->
                if (isShutdown.get()) {
                    try {
                        tts?.shutdown()
                    } catch (_: Throwable) {
                    }
                    return@TextToSpeech
                }
                if (status == TextToSpeech.SUCCESS) {
                    val instance = tts
                    try {
                        instance?.setAudioAttributes(cueAudioAttributes)
                        val defaultLocale = Locale.getDefault()
                        val localeResult = instance?.setLanguage(defaultLocale)
                        val chosenLocale = if (localeResult == TextToSpeech.LANG_MISSING_DATA ||
                            localeResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            instance.setLanguage(Locale.US)
                            Locale.US
                        } else {
                            defaultLocale
                        }
                        instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}
                            override fun onDone(utteranceId: String?) {
                                releaseUtteranceFocus(utteranceId)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                releaseUtteranceFocus(utteranceId)
                            }
                            override fun onError(utteranceId: String?, errorCode: Int) {
                                releaseUtteranceFocus(utteranceId)
                            }
                            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                                releaseUtteranceFocus(utteranceId)
                            }
                        })
                        ttsReady.set(true)
                        DiagnosticsBridge.recorder?.record(
                            category = DiagnosticCategory.AUDIO,
                            event = "tts_ready",
                            detail = "locale=${chosenLocale.toLanguageTag()}"
                        )
                        val queued = pendingSpeech
                        pendingSpeech = null
                        if (!queued.isNullOrBlank()) {
                            speakNow(queued)
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "TTS configuration failed: ${t.message}")
                        DiagnosticsBridge.recorder?.record(
                            category = DiagnosticCategory.AUDIO,
                            event = "tts_error",
                            detail = "config: ${t.javaClass.simpleName}: ${t.message}",
                            level = DiagnosticLevel.WARN
                        )
                        ttsReady.set(false)
                    }
                } else {
                    Log.w(TAG, "TTS initialization failed with status=$status")
                    DiagnosticsBridge.recorder?.record(
                        category = DiagnosticCategory.AUDIO,
                        event = "tts_error",
                        detail = "initStatus=$status",
                        level = DiagnosticLevel.WARN
                    )
                    ttsReady.set(false)
                }
                ttsInitializing.set(false)
            }
            tts = engine
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to instantiate TextToSpeech: ${t.message}")
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.AUDIO,
                event = "tts_error",
                detail = "instantiate: ${t.javaClass.simpleName}: ${t.message}",
                level = DiagnosticLevel.WARN
            )
            ttsInitializing.set(false)
        }
    }

    private fun speakNow(text: String) {
        if (isShutdown.get()) return
        val instance = tts
        if (!ttsReady.get() || instance == null) {
            pendingSpeech = text
            ensureTtsInitialized()
            return
        }

        val utteranceId = "pb_utt_${utteranceCounter.incrementAndGet()}"
        val token = AtomicBoolean(false)
        pendingUtteranceTokens[utteranceId] = token
        acquireAudioFocus()
        scope.launch {
            // Hard safety cap so audio focus is always abandoned even if TTS stalls.
            delay(TTS_FOCUS_TIMEOUT_MS)
            releaseUtteranceFocus(utteranceId)
        }
        try {
            val result = instance.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                DiagnosticsBridge.recorder?.record(
                    category = DiagnosticCategory.AUDIO,
                    event = "tts_error",
                    detail = "speakResult=$result",
                    level = DiagnosticLevel.WARN
                )
                releaseUtteranceFocus(utteranceId)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "TTS speak failed: ${t.message}")
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.AUDIO,
                event = "tts_error",
                detail = "speak: ${t.javaClass.simpleName}: ${t.message}",
                level = DiagnosticLevel.WARN
            )
            releaseUtteranceFocus(utteranceId)
        }
    }

    private fun releaseUtteranceFocus(utteranceId: String?) {
        val id = utteranceId ?: return
        val token = pendingUtteranceTokens.remove(id) ?: return
        if (token.compareAndSet(false, true)) {
            releaseAudioFocus()
        }
    }

    private fun buildPhaseAnnouncement(phase: TimelinePhase): String {
        return when (phase.kind) {
            PhaseKind.PREP -> {
                val upcoming = phase.nextTitle?.trim().orEmpty()
                val base = if (upcoming.isNotEmpty()) "Get ready. $upcoming" else "Get ready"
                appendNote(base, phase.nextCueNote)
            }
            PhaseKind.WORK, PhaseKind.MANUAL_WORK -> {
                val title = phase.title.trim()
                val base = if (title.isNotEmpty()) "Go. $title" else "Go"
                appendNote(base, phase.cueNote)
            }
            PhaseKind.REST -> {
                val upcoming = phase.nextTitle?.trim().orEmpty()
                val base = if (upcoming.isNotEmpty()) "Rest. Next, $upcoming" else "Rest"
                appendNote(base, phase.nextCueNote)
            }
            PhaseKind.TRANSITION -> {
                val upcoming = phase.nextTitle?.trim().orEmpty()
                val base = if (upcoming.isNotEmpty()) "Next, $upcoming" else phase.title
                appendNote(base, phase.nextCueNote)
            }
        }
    }

    private fun appendNote(base: String, note: String?): String {
        val clean = note?.trim().orEmpty()
        return if (clean.isNotEmpty()) "$base. $clean" else base
    }

    private fun vibrateCountdownPip() {
        vibrateOneShot(durationMs = 35L, amplitude = 115)
    }

    private fun vibrateForPhase(kind: PhaseKind) {
        when (kind) {
            PhaseKind.WORK, PhaseKind.MANUAL_WORK -> {
                vibrateWaveform(
                    timings = longArrayOf(0L, 100L, 60L, 140L),
                    amplitudes = intArrayOf(0, 220, 0, 255)
                )
            }
            PhaseKind.REST -> {
                vibrateOneShot(durationMs = 180L, amplitude = 150)
            }
            PhaseKind.PREP, PhaseKind.TRANSITION -> {
                vibrateOneShot(durationMs = 70L, amplitude = 135)
            }
        }
    }

    private fun vibrateHalfway() {
        vibrateWaveform(
            timings = longArrayOf(0L, 65L, 65L, 65L),
            amplitudes = intArrayOf(0, 200, 0, 200)
        )
    }

    private fun vibrateComplete() {
        vibrateWaveform(
            timings = longArrayOf(0L, 100L, 70L, 100L, 70L, 240L),
            amplitudes = intArrayOf(0, 180, 0, 220, 0, 255)
        )
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        try {
            if (!vib.hasVibrator()) return
            val resolvedAmp = if (vib.hasAmplitudeControl()) {
                amplitude.coerceIn(1, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            vib.vibrate(VibrationEffect.createOneShot(durationMs, resolvedAmp))
        } catch (t: Throwable) {
            Log.w(TAG, "Haptic vibration failed: ${t.message}")
        }
    }

    private fun vibrateWaveform(timings: LongArray, amplitudes: IntArray) {
        val vib = vibrator ?: return
        try {
            if (!vib.hasVibrator()) return
            val effect = if (vib.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            vib.vibrate(effect)
        } catch (t: Throwable) {
            Log.w(TAG, "Haptic waveform failed: ${t.message}")
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to obtain Vibrator: ${t.message}")
            null
        }
    }

    companion object {
        private const val TAG = "CueAudioController"
        private const val TTS_AFTER_CHIME_DELAY_MS = 220L
        private const val TTS_AFTER_FANFARE_DELAY_MS = 450L
        private const val TTS_FOCUS_TIMEOUT_MS = 6_000L
    }
}
