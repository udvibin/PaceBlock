package com.paceblock.app.platform

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.paceblock.app.MainActivity
import com.paceblock.app.diagnostics.DiagnosticCategory
import com.paceblock.app.diagnostics.DiagnosticLevel
import com.paceblock.app.diagnostics.DiagnosticsBridge
import com.paceblock.app.model.PhaseKind
import com.paceblock.app.model.TimerSessionState
import com.paceblock.app.model.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil

/**
 * Foreground Service implementing "Show Notification Only When Away".
 *
 * - Hidden while PaceBlock is visible in the foreground.
 * - Promoted cleanly when the user leaves the app or locks the screen during an active session.
 * - Demoted and removed immediately on returning to the app or when the session completes/stops.
 */
class TimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var updaterJob: Job? = null
    private var notificationManager: NotificationManager? = null
    private var isForeground: Boolean = false

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SERVICE,
            event = "fgs_action",
            detail = action.substringAfterLast('.')
        )

        when (action) {
            ACTION_SHOW_FOREGROUND -> {
                val controller = ActiveTimerBridge.controller
                val current = controller?.state?.value
                if (current == null || !current.isActive()) {
                    dismissAndStop()
                    return START_NOT_STICKY
                }
                promoteToForeground(current)
                startUpdaterLoop()
            }

            ACTION_ENTER_FOREGROUND, ACTION_STOP -> {
                dismissAndStop()
            }

            ACTION_TOGGLE_PAUSE -> {
                val controller = ActiveTimerBridge.controller
                controller?.togglePause()
                refreshOrStop(controller?.state?.value)
            }

            ACTION_COMPLETE_MANUAL -> {
                val controller = ActiveTimerBridge.controller
                controller?.completeManualPhase()
                refreshOrStop(controller?.state?.value)
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        cancelUpdater()
        if (isForeground) {
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (_: Throwable) {
            }
            isForeground = false
        }
        try {
            notificationManager?.cancel(NOTIFICATION_ID)
        } catch (_: Throwable) {
        }
        ActiveTimerBridge.controller?.onServiceStopped()
        DiagnosticsBridge.recorder?.record(
            category = DiagnosticCategory.SERVICE,
            event = "fgs_stopped"
        )
        scope.cancel()
        super.onDestroy()
    }

    private fun promoteToForeground(state: TimerSessionState) {
        val notification = buildNotification(state)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForeground = true
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.SERVICE,
                event = "fgs_started",
                detail = "sdk=${Build.VERSION.SDK_INT}"
            )
        } catch (t: Throwable) {
            // Gracefully handle ForegroundServiceStartNotAllowedException, SecurityException, etc.
            val errDetail = "${t.javaClass.simpleName}: ${t.message}"
            Log.w(TAG, "startForeground failed: $errDetail")
            DiagnosticsBridge.recorder?.record(
                category = DiagnosticCategory.SERVICE,
                event = "fgs_start_error",
                detail = errDetail,
                level = DiagnosticLevel.WARN
            )
            isForeground = false
            dismissAndStop()
        }
    }

    private fun startUpdaterLoop() {
        if (updaterJob?.isActive == true) return
        updaterJob = scope.launch {
            while (isActive) {
                delay(UPDATE_INTERVAL_MS)
                val current = ActiveTimerBridge.controller?.state?.value
                if (current == null || !current.isActive()) {
                    dismissAndStop()
                    break
                }
                postUpdate(current)
            }
        }
    }

    private fun refreshOrStop(state: TimerSessionState?) {
        if (state == null || !state.isActive()) {
            dismissAndStop()
            return
        }
        if (isForeground) {
            postUpdate(state)
        } else {
            promoteToForeground(state)
            startUpdaterLoop()
        }
    }

    private fun postUpdate(state: TimerSessionState) {
        if (!isForeground) return
        if (!hasNotificationPermission()) return
        try {
            notificationManager?.notify(NOTIFICATION_ID, buildNotification(state))
        } catch (t: Throwable) {
            Log.w(TAG, "Notification update failed: ${t.message}")
        }
    }

    private fun dismissAndStop() {
        cancelUpdater()
        if (isForeground) {
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (_: Throwable) {
            }
            isForeground = false
        }
        try {
            notificationManager?.cancel(NOTIFICATION_ID)
        } catch (_: Throwable) {
        }
        ActiveTimerBridge.controller?.onServiceStopped()
        stopSelf()
    }

    private fun cancelUpdater() {
        updaterJob?.cancel()
        updaterJob = null
    }

    private fun buildNotification(state: TimerSessionState): Notification {
        val phase = state.currentPhase
        val phaseLabel = when (phase?.kind) {
            PhaseKind.PREP -> "GET READY"
            PhaseKind.WORK -> "WORK"
            PhaseKind.REST -> "REST"
            PhaseKind.TRANSITION -> "TRANSITION"
            PhaseKind.MANUAL_WORK -> "MANUAL"
            null -> "TIMER"
        }

        val contentTitle = if (phase != null &&
            phase.title.isNotBlank() &&
            !phase.title.equals(phaseLabel, ignoreCase = true)
        ) {
            "$phaseLabel • ${phase.title}"
        } else {
            phaseLabel
        }

        val pausedSuffix = if (state.status == TimerStatus.PAUSED) " (Paused)" else ""
        val contentText = when {
            phase == null -> if (state.status == TimerStatus.PAUSED) "Paused" else "Running"
            phase.kind == PhaseKind.MANUAL_WORK -> {
                val elapsed = formatElapsed(state.elapsedInPhaseMs)
                if (phase.subtitle.isNotBlank()) {
                    "$elapsed elapsed • ${phase.subtitle}$pausedSuffix"
                } else {
                    "$elapsed elapsed$pausedSuffix"
                }
            }
            else -> {
                val remaining = formatCountdown(state.remainingMs)
                val next = phase.nextTitle?.takeIf {
                    it.isNotBlank() && (phase.kind == PhaseKind.REST ||
                        phase.kind == PhaseKind.TRANSITION ||
                        phase.kind == PhaseKind.PREP)
                }
                if (next != null) {
                    "$remaining$pausedSuffix • Next: $next"
                } else {
                    "$remaining$pausedSuffix"
                }
            }
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleLabel = if (state.status == TimerStatus.PAUSED) "Resume" else "Pause"
        val togglePendingIntent = PendingIntent.getService(
            this,
            REQ_TOGGLE_PAUSE,
            createIntent(this, ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setSubText(state.sequenceName.takeIf { it.isNotBlank() })
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, toggleLabel, togglePendingIntent)

        if (phase?.kind == PhaseKind.MANUAL_WORK) {
            val donePendingIntent = PendingIntent.getService(
                this,
                REQ_COMPLETE_MANUAL,
                createIntent(this, ACTION_COMPLETE_MANUAL),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Done", donePendingIntent)
        }

        return builder.build()
    }

    private fun ensureNotificationChannel() {
        val manager = notificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Active Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows the running PaceBlock timer while the app is in the background"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun TimerSessionState.isActive(): Boolean =
        status == TimerStatus.RUNNING || status == TimerStatus.PAUSED

    private fun formatCountdown(remainingMs: Long): String {
        val totalSec = ceil(remainingMs.coerceAtLeast(0L) / 1000.0).toLong()
        return formatSeconds(totalSec)
    }

    private fun formatElapsed(elapsedMs: Long): String {
        val totalSec = elapsedMs.coerceAtLeast(0L) / 1000L
        return formatSeconds(totalSec)
    }

    private fun formatSeconds(totalSec: Long): String {
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    companion object {
        private const val TAG = "TimerService"

        const val CHANNEL_ID = "paceblock_timer_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_SHOW_FOREGROUND = "com.paceblock.app.action.SHOW_FOREGROUND"
        const val ACTION_ENTER_FOREGROUND = "com.paceblock.app.action.ENTER_FOREGROUND"
        const val ACTION_STOP = "com.paceblock.app.action.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.paceblock.app.action.TOGGLE_PAUSE"
        const val ACTION_COMPLETE_MANUAL = "com.paceblock.app.action.COMPLETE_MANUAL"

        private const val REQ_OPEN_APP = 2001
        private const val REQ_TOGGLE_PAUSE = 2002
        private const val REQ_COMPLETE_MANUAL = 2003

        private const val UPDATE_INTERVAL_MS = 1_000L

        fun createIntent(context: Context, action: String): Intent {
            return Intent(context, TimerService::class.java).apply {
                this.action = action
            }
        }
    }
}
