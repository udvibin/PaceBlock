package com.paceblock.app.platform

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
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
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.start(sequence = sequence, nowMs = nowMs, variantId = variantId)
            emitted to engine.state
        }
        publishState(newState)
        dispatchEvents(events)

        if (newState.status == TimerStatus.RUNNING) {
            ensureTickLoopRunning()
            if (!isInForeground) {
                requestForegroundService()
            }
        } else {
            cancelTickLoop()
            stopServiceIfActive()
        }
    }

    override fun togglePause() {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState) = synchronized(engineLock) {
            val emitted = when (engine.state.status) {
                TimerStatus.RUNNING -> engine.pause(nowMs)
                TimerStatus.PAUSED -> engine.resume(nowMs)
                TimerStatus.IDLE, TimerStatus.COMPLETED -> emptyList()
            }
            emitted to engine.state
        }
        publishState(newState)
        dispatchEvents(events)

        when (newState.status) {
            TimerStatus.RUNNING -> ensureTickLoopRunning()
            TimerStatus.PAUSED -> cancelTickLoop()
            TimerStatus.IDLE, TimerStatus.COMPLETED -> {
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
        publishState(newState)
        dispatchEvents(events)
        reconcileLifecycle(newState)
    }

    override fun nudgeRest(deltaSec: Int) {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.nudgeRest(deltaSec * 1000L, nowMs)
            emitted to engine.state
        }
        publishState(newState)
        dispatchEvents(events)
        reconcileLifecycle(newState)
    }

    override fun skipPhase() {
        val nowMs = SystemClock.elapsedRealtime()
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.skip(nowMs)
            emitted to engine.state
        }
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
        publishState(newState)
        dispatchEvents(events)
        reconcileLifecycle(newState)
    }

    override fun stop() {
        cancelTickLoop()
        val (events, newState) = synchronized(engineLock) {
            val emitted = engine.stop()
            emitted to engine.state
        }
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
        if (status == TimerStatus.RUNNING || status == TimerStatus.PAUSED) {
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
                cancelTickLoop()
                stopServiceIfActive()
            }
        }
    }

    private fun ensureTickLoopRunning() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                val nowMs = SystemClock.elapsedRealtime()
                val (events, newState) = synchronized(engineLock) {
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
            audioController.handleEvent(event = event, muted = mutedNow, ttsEnabled = ttsNow)
        }
    }

    private fun requestForegroundService() {
        val intent = TimerService.createIntent(appContext, TimerService.ACTION_SHOW_FOREGROUND)
        try {
            ContextCompat.startForegroundService(appContext, intent)
            serviceActive = true
        } catch (e: Exception) {
            // Gracefully handle Android 12–17 ForegroundServiceStartNotAllowedException
            // or SecurityException without crashing the timer session.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Log.w(TAG, "Unable to promote TimerService in background: ${e.javaClass.simpleName}: ${e.message}")
            } else {
                Log.w(TAG, "Unable to start TimerService: ${e.message}")
            }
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
    }
}
