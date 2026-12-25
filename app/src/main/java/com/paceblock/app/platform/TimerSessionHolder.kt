package com.paceblock.app.platform

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.paceblock.app.diagnostics.DiagnosticCategory
import com.paceblock.app.diagnostics.DiagnosticLevel
import com.paceblock.app.diagnostics.DiagnosticsBridge
import com.paceblock.app.diagnostics.SessionSummaryRecord
import com.paceblock.app.engine.TimerEngine
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.TimerController
import com.paceblock.app.model.TimerEvent
import com.paceblock.app.model.TimerSessionState
import com.paceblock.app.model.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight internal bridge so [TimerService] can invoke actions directly on
 * the app-scoped [TimerSessionHolder] without depending on the Application class.
 */
internal object ActiveTimerBridge {
    @Volatile
    var controller: TimerSessionHolder? = null
}

/**
 * App-scoped owner of the drift-proof [TimerEngine], coroutine tick loop,
 * [CueAudioController], and foreground/background [TimerService] coordination.
 */
class TimerSessionHolder(context: Context) : TimerController {

    private val appContext: Context = context.applicationContext
    private val engineLock = Any()
    private val engine = TimerEngine()
    private val audioController = CueAudioController(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var tickJob: Job? = null

    private var runActive: Boolean = false
    private var runStartedAtEpochMs: Long = 0L
    private var runSequenceName: String = ""
    private var runTotalPhases: Int = 0
    private var runPauseCount: Int = 0
    private var runSkipCount: Int = 0
    private var runNudgeCount: Int = 0
    private var runBackgroundCount: Int = 0
    private var runMaxTickDriftMs: Long = 0L
    private var runStartJankFrames: Int = 0

    @Volatile
    private var isInForeground: Boolean = true

    @Volatile
    private var serviceActive: Boolean = false

    private val _state = MutableStateFlow(TimerSessionState())
    override val state: StateFlow<TimerSessionState> = _state.asStateFlow()

    private val _muted = MutableStateFlow(false)
    override val muted: StateFlow<Boolean> = _muted.asStateFlow()

    private val _ttsEnabled = MutableStateFlow(false)
    override val ttsEnabled: StateFlow<Boolean> = _ttsEnabled.asStateFlow()

    private val _keepScreenOn = MutableStateFlow(true)
    override val keepScreenOn: StateFlow<Boolean> = _keepScreenOn.asStateFlow()

    init {
        ActiveTimerBridge.controller = this
    }

    /** Optional hook to apply persisted default preferences. */
    fun applyDefaultPreferences(muted: Boolean, ttsEnabled: Boolean, keepScreenOn: Boolean) {
        _muted.value = muted
        _ttsEnabled.value = ttsEnabled
        _keepScreenOn.value = keepScreenOn
        if (ttsEnabled && !muted) {
            audioController.warmUpTtsIfNeeded()
        }
    }

    override fun start(sequence: SequenceSpec, variantId: String?) {
        _ttsEnabled.value = sequence.ttsEnabledByDefault
        if (sequence.ttsEnabledByDefault && !_muted.value) {
            audioController.warmUpTtsIfNeeded()
        }

        val nowMs = SystemClock.elapsedRealtime()
        val nowEpochMs = System.currentTimeMillis()
        val startJank = DiagnosticsBridge.recorder?.liveMetrics?.value?.jankFrameCount ?: 0
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.start(sequence = sequence, nowMs = nowMs, variantId = variantId)
            val stateAfter = engine.state
            if (stateAfter.status == TimerStatus.RUNNING || stateAfter.status == TimerStatus.PAUSED) {
                runActive = true
                runStartedAtEpochMs = nowEpochMs
                runSequenceName = stateAfter.sequenceName
                runTotalPhases = stateAfter.phases.size
                runPauseCount = 0
                runSkipCount = 0
                runNudgeCount = 0
                runBackgroundCount = 0
                runMaxTickDriftMs = 0L
                runStartJankFrames = startJank
            } else {
                runActive = false
            }
            emitted to stateAfter
        }
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SESSION,
            event = "session_start",
            detail = "seq=${newState.sequenceName} phases=${newState.phases.size}" +
                if (variantId != null) " variant=$variantId" else ""
        )
        publishState(newState)
        dispatchEvents(events)

        if (newState.status == TimerStatus.RUNNING) {
            ensureTickLoopRunning()
            if (!isInForeground) {
                requestForegroundService()
            }
        } else {
            if (newState.status == TimerStatus.COMPLETED) {
                finalizeRunIfActive(outcome = "COMPLETED", fallbackState = newState)
            }
            cancelTickLoop()
            stopServiceIfActive()
        }
    }

    override fun togglePause() {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState, actionEvent) = synchronized(engineLock) {
            val before = engine.state.status
            val emitted = when (before) {
                TimerStatus.RUNNING -> engine.pause(nowMs)
                TimerStatus.PAUSED -> engine.resume(nowMs)
                TimerStatus.IDLE, TimerStatus.COMPLETED -> emptyList()
            }
            val after = engine.state
            val loggedAction = when {
                before == TimerStatus.RUNNING && after.status == TimerStatus.PAUSED -> {
                    if (runActive) runPauseCount++
                    "phase_paused"
                }
                before == TimerStatus.PAUSED && after.status == TimerStatus.RUNNING -> {
                    "phase_resumed"
                }
                else -> null
            }
            Triple(emitted, after, loggedAction)
        }
        if (actionEvent != null) {
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.SESSION,
                event = actionEvent,
                detail = "phase=${newState.currentIndex + 1}/${newState.phases.size}"
            )
        }
        publishState(newState)
        dispatchEvents(events)

        when (newState.status) {
            TimerStatus.RUNNING -> ensureTickLoopRunning()
            TimerStatus.PAUSED -> cancelTickLoop()
            TimerStatus.IDLE, TimerStatus.COMPLETED -> {
                if (newState.status == TimerStatus.COMPLETED) {
                    finalizeRunIfActive(outcome = "COMPLETED", fallbackState = newState)
                }
                cancelTickLoop()
                stopServiceIfActive()
            }
        }
    }

    override fun completeManualPhase() {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.completeManual(nowMs)
            emitted to engine.state
        }
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SESSION,
            event = "manual_completed",
            detail = "phase=${newState.currentIndex + 1}/${newState.phases.size}"
        )
        publishState(newState)
        dispatchEvents(events)
        reconcileLifecycle(newState)
    }

    override fun nudgeRest(deltaSec: Int) {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.nudgeRest(deltaSec * 1000L, nowMs)
            if (runActive) runNudgeCount++
            emitted to engine.state
        }
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SESSION,
            event = "rest_nudged",
            detail = "deltaSec=$deltaSec"
        )
        publishState(newState)
        dispatchEvents(events)
        reconcileLifecycle(newState)
    }

    override fun skipPhase() {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.skip(nowMs)
            if (runActive) runSkipCount++
            emitted to engine.state
        }
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SESSION,
            event = "phase_skipped",
            detail = "phase=${newState.currentIndex + 1}/${newState.phases.size}"
        )
        publishState(newState)
        dispatchEvents(events)
        reconcileLifecycle(newState)
    }

    override fun previousPhase() {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.previous(nowMs)
            emitted to engine.state
        }
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SESSION,
            event = "phase_previous",
            detail = "phase=${newState.currentIndex + 1}/${newState.phases.size}"
        )
        publishState(newState)
        dispatchEvents(events)
        reconcileLifecycle(newState)
    }

    override fun stop() {
        cancelTickLoop()
        val (previousState, events, newState) = synchronized(engineLock) {
            val prev = engine.state
            val emitted = engine.stop()
            Triple(prev, emitted, engine.state)
        }
        finalizeRunIfActive(outcome = "STOPPED", fallbackState = previousState)
        publishState(newState)
        dispatchEvents(events)
        stopServiceIfActive()
    }

    override fun toggleMute() {
        val nowMuted = !_muted.value
        _muted.value = nowMuted
        if (!nowMuted && _ttsEnabled.value) {
            audioController.warmUpTtsIfNeeded()
        }
    }

    override fun toggleTts() {
        val nowEnabled = !_ttsEnabled.value
        _ttsEnabled.value = nowEnabled
        if (nowEnabled && !_muted.value) {
            audioController.warmUpTtsIfNeeded()
        }
    }

    override fun toggleKeepScreenOn() {
        _keepScreenOn.value = !_keepScreenOn.value
    }

    /**
     * Called when the app UI enters the foreground.
     * Hides the persistent notification and demotes [TimerService].
     */
    fun onAppForegrounded() {
        isInForeground = true
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.LIFECYCLE,
            event = "app_foreground",
            detail = "status=${_state.value.status}"
        )
        if (serviceActive) {
            sendServiceCommand(TimerService.ACTION_ENTER_FOREGROUND)
        }
    }

    /**
     * Called when the user leaves the app (or locks the screen) while not rotating.
     * Promotes [TimerService] to a foreground notification if a session is active.
     */
    fun onAppBackgrounded() {
        isInForeground = false
        val status = _state.value.status
        val isActive = status == TimerStatus.RUNNING || status == TimerStatus.PAUSED
        if (isActive) {
            synchronized(engineLock) {
                if (runActive) runBackgroundCount++
            }
        }
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.LIFECYCLE,
            event = "app_background",
            detail = "status=$status"
        )
        if (isActive) {
            requestForegroundService()
        }
    }

    internal fun onServiceStopped() {
        serviceActive = false
    }

    fun shutdown() {
        cancelTickLoop()
        stopServiceIfActive()
        if (ActiveTimerBridge.controller === this) {
            ActiveTimerBridge.controller = null
        }
        audioController.shutdown()
        scope.cancel()
    }

    private fun reconcileLifecycle(newState: TimerSessionState) {
        when (newState.status) {
            TimerStatus.RUNNING -> ensureTickLoopRunning()
            TimerStatus.PAUSED -> cancelTickLoop()
            TimerStatus.IDLE, TimerStatus.COMPLETED -> {
                if (newState.status == TimerStatus.COMPLETED) {
                    finalizeRunIfActive(outcome = "COMPLETED", fallbackState = newState)
                }
                cancelTickLoop()
                stopServiceIfActive()
            }
        }
    }

    private fun ensureTickLoopRunning() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            var expectedTickMs = SystemClock.elapsedRealtime() + TICK_INTERVAL_MS
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                val nowMs = SystemClock.elapsedRealtime()
                val driftMs = (nowMs - expectedTickMs).coerceAtLeast(0L)
                expectedTickMs = nowMs + TICK_INTERVAL_MS

                DiagnosticsBridge.recorder?.recordTickDrift(driftMs)
                if (driftMs > TICK_STALL_WARN_MS) {
                    DiagnosticsBridge.recorder?.record(
                        category = DiagnosticCategory.TIMER,
                        event = "tick_stall",
                        detail = "driftMs=$driftMs",
                        level = DiagnosticLevel.WARN
                    )
                }

                val (events, newState) = synchronized(engineLock) {
                    if (runActive && driftMs > runMaxTickDriftMs) {
                        runMaxTickDriftMs = driftMs
                    }
                    if (engine.state.status != TimerStatus.RUNNING) {
                        emptyList<TimerEvent>() to engine.state
                    } else {
                        val emitted = engine.tick(nowMs)
                        emitted to engine.state
                    }
                }
                publishState(newState)
                dispatchEvents(events)

                if (newState.status != TimerStatus.RUNNING) {
                    if (newState.status == TimerStatus.COMPLETED) {
                        finalizeRunIfActive(outcome = "COMPLETED", fallbackState = newState)
                    }
                    if (newState.status == TimerStatus.COMPLETED || newState.status == TimerStatus.IDLE) {
                        stopServiceIfActive()
                    }
                    break
                }
            }
        }
    }

    private fun cancelTickLoop() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun publishState(newState: TimerSessionState) {
        _state.value = newState
    }

    private fun dispatchEvents(events: List<TimerEvent>) {
        if (events.isEmpty()) return
        val mutedNow = _muted.value
        val ttsNow = _ttsEnabled.value
        for (event in events) {
            when (event) {
                is TimerEvent.PhaseStarted -> {
                    DiagnosticsBridge.recorder?.record(
                        category = DiagnosticCategory.SESSION,
                        event = "phase_started",
                        detail = "${event.phase.kind} ${event.phase.index + 1}/${event.phase.totalPhases} ${event.phase.title}"
                    )
                }
                TimerEvent.SessionCompleted -> {
                    finalizeRunIfActive(outcome = "COMPLETED", fallbackState = _state.value)
                }
                else -> Unit
            }
            audioController.handleEvent(event = event, muted = mutedNow, ttsEnabled = ttsNow)
        }
    }

    private fun finalizeRunIfActive(outcome: String, fallbackState: TimerSessionState) {
        val currentJank = DiagnosticsBridge.recorder?.liveMetrics?.value?.jankFrameCount ?: 0
        val summary = synchronized(engineLock) {
            if (!runActive) return
            runActive = false
            val totalPhases = fallbackState.phases.size.coerceAtLeast(runTotalPhases)
            val phasesCompleted = if (outcome == "COMPLETED") {
                totalPhases
            } else {
                fallbackState.currentIndex.coerceIn(0, totalPhases)
            }
            SessionSummaryRecord(
                startedAtEpochMs = runStartedAtEpochMs,
                endedAtEpochMs = System.currentTimeMillis(),
                sequenceName = runSequenceName.ifBlank { fallbackState.sequenceName },
                outcome = outcome,
                phasesCompleted = phasesCompleted,
                totalPhases = totalPhases,
                elapsedMs = fallbackState.totalElapsedMs,
                pauseCount = runPauseCount,
                skipCount = runSkipCount,
                nudgeCount = runNudgeCount,
                backgroundCount = runBackgroundCount,
                maxTickDriftMs = runMaxTickDriftMs,
                jankFrames = (currentJank - runStartJankFrames).coerceAtLeast(0),
                theme = DiagnosticsBridge.activeThemeLabel
            )
        }

        val eventName = if (outcome == "COMPLETED") "session_completed" else "session_stopped"
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SESSION,
            event = eventName,
            detail = "seq=${summary.sequenceName} phases=${summary.phasesCompleted}/${summary.totalPhases} elapsedMs=${summary.elapsedMs}"
        )
        DiagnosticsBridge.recorder?.recordSessionSummary(summary)
    }

    private fun requestForegroundService() {
        val intent = TimerService.createIntent(appContext, TimerService.ACTION_SHOW_FOREGROUND)
        try {
            ContextCompat.startForegroundService(appContext, intent)
            serviceActive = true
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.SERVICE,
                event = "fgs_promote",
                detail = "status=${_state.value.status}"
            )
        } catch (e: Exception) {
            // Gracefully handle Android 12–17 ForegroundServiceStartNotAllowedException
            // or SecurityException without crashing the timer session.
            val errDetail = "${e.javaClass.simpleName}: ${e.message}"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Log.w(TAG, "Unable to promote TimerService in background: $errDetail")
            } else {
                Log.w(TAG, "Unable to start TimerService: ${e.message}")
            }
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.SERVICE,
                event = "fgs_promote_error",
                detail = errDetail,
                level = DiagnosticLevel.WARN
            )
            serviceActive = false
        }
    }

    private fun stopServiceIfActive() {
        if (!serviceActive) return
        sendServiceCommand(TimerService.ACTION_STOP)
    }

    private fun sendServiceCommand(action: String) {
        val intent = TimerService.createIntent(appContext, action)
        try {
            appContext.startService(intent)
        } catch (e: Exception) {
            Log.w(TAG, "startService($action) failed, falling back to stopService: ${e.message}")
            try {
                appContext.stopService(Intent(appContext, TimerService::class.java))
            } catch (stopErr: Exception) {
                Log.w(TAG, "stopService fallback failed: ${stopErr.message}")
            }
        } finally {
            if (action == TimerService.ACTION_STOP || action == TimerService.ACTION_ENTER_FOREGROUND) {
                serviceActive = false
            }
        }
    }

    companion object {
        private const val TAG = "TimerSessionHolder"
        private const val TICK_INTERVAL_MS = 50L
        private const val TICK_STALL_WARN_MS = 250L
    }
}
