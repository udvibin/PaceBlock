package com.paceblock.app.diagnostics

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class DiagnosticsRecorder(context: Context) {

    private val appContext: Context = context.applicationContext
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val diagnosticsDir = File(appContext.filesDir, DIR_NAME)
    private val eventsFile = File(diagnosticsDir, EVENTS_FILE_NAME)
    private val sessionsFile = File(diagnosticsDir, SESSIONS_FILE_NAME)
    private val latestReportFile = File(diagnosticsDir, LATEST_REPORT_FILE_NAME)

    private val fileLock = Any()
    private val stateLock = Any()
    private val metricsLock = Any()

    private val frameStats = FrameStatsCalculator()
    private var shaderMode: String = "Unknown"
    private var lastTickDriftMs: Long = 0L
    private var maxTickDriftMs: Long = 0L
    private var lastMetricsEmitUptimeMs: Long = 0L

    private val nextEventId = AtomicLong(1L)
    private val clearGeneration = AtomicInteger(0)
    private val crashHandlerInstalled = AtomicBoolean(false)
    private val crashHandlingInProgress = AtomicBoolean(false)

    private var initialLoadComplete = false
    private val preLoadEvents = ArrayList<DiagnosticEvent>()
    private val preLoadSessions = ArrayList<SessionSummaryRecord>()

    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    private val _sessions = MutableStateFlow<List<SessionSummaryRecord>>(emptyList())
    val sessions: StateFlow<List<SessionSummaryRecord>> = _sessions.asStateFlow()

    private val _liveMetrics = MutableStateFlow(LivePerfMetrics())
    val liveMetrics: StateFlow<LivePerfMetrics> = _liveMetrics.asStateFlow()

    init {
        val generationAtStart = clearGeneration.get()
        ioScope.launch {
            loadPersistedHistory(generationAtStart)
        }
    }

    fun record(
        category: DiagnosticCategory,
        event: String,
        detail: String = "",
        level: DiagnosticLevel = DiagnosticLevel.INFO
    ) {
        val entry = DiagnosticEvent(
            id = nextEventId.getAndIncrement(),
            timestampEpochMs = System.currentTimeMillis(),
            uptimeMs = SystemClock.elapsedRealtime(),
            category = category,
            level = level,
            event = event,
            detail = detail
        )

        val generation = clearGeneration.get()
        val shouldPersistNow = synchronized(stateLock) {
            val loaded = initialLoadComplete
            if (!loaded) {
                preLoadEvents.add(entry)
            }
            val updated = buildList(_events.value.size + 1) {
                add(entry)
                addAll(_events.value)
            }
            _events.value = DiagnosticsLogic.trimEvents(updated)
            loaded
        }

        if (shouldPersistNow) {
            val encoded = DiagnosticsLogic.encodeEventLine(entry)
            ioScope.launch {
                if (clearGeneration.get() != generation) return@launch
                appendLineLocked(eventsFile, encoded)
            }
        }
    }

    fun recordFrameSample(frameDeltaMs: Float) {
        val snapshotToEmit = synchronized(metricsLock) {
            frameStats.record(frameDeltaMs)
            val now = SystemClock.elapsedRealtime()
            if (now - lastMetricsEmitUptimeMs >= LIVE_METRICS_THROTTLE_MS) {
                lastMetricsEmitUptimeMs = now
                frameStats.snapshot(shaderMode, lastTickDriftMs, maxTickDriftMs)
            } else {
                null
            }
        }
        if (snapshotToEmit != null) {
            _liveMetrics.value = snapshotToEmit
        }
    }

    fun recordShaderState(mode: String, error: String? = null) {
        val snapshotToEmit = synchronized(metricsLock) {
            shaderMode = mode
            lastMetricsEmitUptimeMs = SystemClock.elapsedRealtime()
            frameStats.snapshot(shaderMode, lastTickDriftMs, maxTickDriftMs)
        }
        _liveMetrics.value = snapshotToEmit

        val hasError = !error.isNullOrBlank()
        val detail = if (hasError) "$mode | error=$error" else mode
        record(
            category = DiagnosticCategory.SHADER,
            event = "shader_state",
            detail = detail,
            level = if (hasError) DiagnosticLevel.WARN else DiagnosticLevel.INFO
        )
    }

    fun recordTickDrift(driftMs: Long) {
        val safeDrift = driftMs.coerceAtLeast(0L)
        val snapshotToEmit = synchronized(metricsLock) {
            lastTickDriftMs = safeDrift
            if (safeDrift > maxTickDriftMs) {
                maxTickDriftMs = safeDrift
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastMetricsEmitUptimeMs >= LIVE_METRICS_THROTTLE_MS) {
                lastMetricsEmitUptimeMs = now
                frameStats.snapshot(shaderMode, lastTickDriftMs, maxTickDriftMs)
            } else {
                null
            }
        }
        if (snapshotToEmit != null) {
            _liveMetrics.value = snapshotToEmit
        }
    }

    fun recordSessionSummary(summary: SessionSummaryRecord) {
        val generation = clearGeneration.get()
        val shouldPersistNow = synchronized(stateLock) {
            val loaded = initialLoadComplete
            if (!loaded) {
                preLoadSessions.add(summary)
            }
            val updated = buildList(_sessions.value.size + 1) {
                add(summary)
                addAll(_sessions.value)
            }
            _sessions.value = DiagnosticsLogic.trimSessions(updated)
            loaded
        }

        if (shouldPersistNow) {
            val encoded = DiagnosticsLogic.encodeSessionLine(summary)
            ioScope.launch {
                if (clearGeneration.get() != generation) return@launch
                appendLineLocked(sessionsFile, encoded)
            }
        }
    }

    fun captureDeviceSnapshot(): DeviceSnapshot {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val rawModel = Build.MODEL?.trim().orEmpty()
        val model = when {
            manufacturer.isEmpty() -> rawModel.ifEmpty { "Unknown" }
            rawModel.isEmpty() -> manufacturer
            rawModel.startsWith(manufacturer, ignoreCase = true) -> rawModel
            else -> "$manufacturer $rawModel"
        }

        val androidVersion = Build.VERSION.RELEASE ?: "unknown"
        val sdkInt = Build.VERSION.SDK_INT

        val appVersion = try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.getPackageInfo(appContext.packageName, 0)
            }
            pkgInfo.versionName ?: "unknown"
        } catch (_: Throwable) {
            "unknown"
        }

        val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = try {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                ?.takeIf { it in 0..100 } ?: -1
        } catch (_: Throwable) {
            -1
        }
        val isCharging = try {
            batteryManager?.isCharging ?: false
        } catch (_: Throwable) {
            false
        }

        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = try {
            powerManager?.isPowerSaveMode ?: false
        } catch (_: Throwable) {
            false
        }

        val runtime = Runtime.getRuntime()
        val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / BYTES_PER_MB)
            .toInt()
            .coerceAtLeast(0)
        val heapMaxMb = (runtime.maxMemory() / BYTES_PER_MB)
            .toInt()
            .coerceAtLeast(0)

        val agslSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val notificationPermissionGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        return DeviceSnapshot(
            model = model,
            androidVersion = androidVersion,
            sdkInt = sdkInt,
            appVersion = appVersion,
            batteryPct = batteryPct,
            isCharging = isCharging,
            isPowerSave = isPowerSave,
            heapUsedMb = heapUsedMb,
            heapMaxMb = heapMaxMb,
            agslSupported = agslSupported,
            notificationPermissionGranted = notificationPermissionGranted
        )
    }

    fun buildExportJson(visualTheme: String, themeMode: String): String {
        val currentMetrics = synchronized(metricsLock) {
            frameStats.snapshot(shaderMode, lastTickDriftMs, maxTickDriftMs)
        }
        _liveMetrics.value = currentMetrics

        val bundle = DiagnosticsExportBundle(
            exportedAtEpochMs = System.currentTimeMillis(),
            visualTheme = visualTheme,
            themeMode = themeMode,
            device = captureDeviceSnapshot().toDto(),
            liveMetrics = currentMetrics.toDto(),
            sessions = _sessions.value,
            events = _events.value
        )

        val json = DiagnosticsLogic.encodeExportBundle(bundle)
        ioScope.launch {
            writeTextLocked(latestReportFile, json)
        }
        return json
    }

    fun clearAll() {
        clearGeneration.incrementAndGet()
        synchronized(stateLock) {
            initialLoadComplete = true
            preLoadEvents.clear()
            preLoadSessions.clear()
            _events.value = emptyList()
            _sessions.value = emptyList()
            nextEventId.set(1L)
        }

        val resetMetrics = synchronized(metricsLock) {
            frameStats.reset()
            lastTickDriftMs = 0L
            maxTickDriftMs = 0L
            lastMetricsEmitUptimeMs = 0L
            frameStats.snapshot(shaderMode, 0L, 0L)
        }
        _liveMetrics.value = resetMetrics

        ioScope.launch {
            synchronized(fileLock) {
                try {
                    if (eventsFile.exists()) eventsFile.delete()
                } catch (_: Throwable) {
                }
                try {
                    if (sessionsFile.exists()) sessionsFile.delete()
                } catch (_: Throwable) {
                }
                try {
                    if (latestReportFile.exists()) latestReportFile.delete()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun installCrashHandler() {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                if (crashHandlingInProgress.compareAndSet(false, true)) {
                    val crashEvent = DiagnosticEvent(
                        id = nextEventId.getAndIncrement(),
                        timestampEpochMs = System.currentTimeMillis(),
                        uptimeMs = SystemClock.elapsedRealtime(),
                        category = DiagnosticCategory.CRASH,
                        level = DiagnosticLevel.ERROR,
                        event = "uncaught_exception",
                        detail = DiagnosticsLogic.formatCrashDetail(thread.name, throwable)
                    )
                    val encoded = DiagnosticsLogic.encodeEventLine(crashEvent)
                    appendLineLocked(eventsFile, encoded)
                }
            } catch (_: Throwable) {
                // Never mask the original uncaught exception.
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun loadPersistedHistory(generationAtStart: Int) {
        val (loadedEvents, loadedSessions, shouldCompactEvents, shouldCompactSessions) =
            synchronized(fileLock) {
                val rawEvents = if (eventsFile.exists()) {
                    try {
                        eventsFile.useLines { DiagnosticsLogic.decodeEventLines(it) }
                    } catch (_: Throwable) {
                        emptyList()
                    }
                } else {
                    emptyList()
                }

                val rawSessions = if (sessionsFile.exists()) {
                    try {
                        sessionsFile.useLines { DiagnosticsLogic.decodeSessionLines(it) }
                    } catch (_: Throwable) {
                        emptyList()
                    }
                } else {
                    emptyList()
                }

                val trimmedEvents = DiagnosticsLogic.trimEvents(rawEvents.asReversed())
                val trimmedSessions = DiagnosticsLogic.trimSessions(rawSessions.asReversed())
                val compactE = rawEvents.size > DiagnosticsLogic.MAX_EVENTS + COMPACT_SLACK_EVENTS
                val compactS = rawSessions.size > DiagnosticsLogic.MAX_SESSIONS + COMPACT_SLACK_SESSIONS
                LoadResult(trimmedEvents, trimmedSessions, compactE, compactS)
            }

        if (clearGeneration.get() != generationAtStart) return

        val (pendingEventsToPersist, pendingSessionsToPersist) = synchronized(stateLock) {
            if (clearGeneration.get() != generationAtStart) return
            val maxLoadedId = loadedEvents.maxOfOrNull { it.id } ?: 0L
            val remappedPreLoad = preLoadEvents.mapIndexed { idx, ev ->
                ev.copy(id = maxLoadedId + idx + 1L)
            }
            val desiredNext = maxLoadedId + remappedPreLoad.size + 1L
            nextEventId.updateAndGet { current -> maxOf(current, desiredNext) }

            val mergedEvents = buildList(remappedPreLoad.size + loadedEvents.size) {
                addAll(remappedPreLoad.asReversed())
                addAll(loadedEvents)
            }
            val mergedSessions = buildList(preLoadSessions.size + loadedSessions.size) {
                addAll(preLoadSessions.asReversed())
                addAll(loadedSessions)
            }

            _events.value = DiagnosticsLogic.trimEvents(mergedEvents)
            _sessions.value = DiagnosticsLogic.trimSessions(mergedSessions)
            val sessionsCopy = preLoadSessions.toList()
            preLoadEvents.clear()
            preLoadSessions.clear()
            initialLoadComplete = true
            remappedPreLoad to sessionsCopy
        }

        if (shouldCompactEvents) {
            val mergedChronological = loadedEvents.asReversed() + pendingEventsToPersist
            val trimmedChronological = DiagnosticsLogic.trimEvents(mergedChronological).asReversed()
            val content = trimmedChronological.joinToString(separator = "\n", postfix = "\n") {
                DiagnosticsLogic.encodeEventLine(it)
            }
            if (clearGeneration.get() == generationAtStart) {
                writeTextLocked(eventsFile, content)
            }
        } else if (pendingEventsToPersist.isNotEmpty() && clearGeneration.get() == generationAtStart) {
            val content = pendingEventsToPersist.joinToString(separator = "\n", postfix = "\n") {
                DiagnosticsLogic.encodeEventLine(it)
            }
            appendLineLocked(eventsFile, content.trimEnd('\n'))
        }

        if (shouldCompactSessions) {
            val mergedChronological = loadedSessions.asReversed() + pendingSessionsToPersist
            val trimmedChronological = DiagnosticsLogic.trimSessions(mergedChronological).asReversed()
            val content = trimmedChronological.joinToString(separator = "\n", postfix = "\n") {
                DiagnosticsLogic.encodeSessionLine(it)
            }
            if (clearGeneration.get() == generationAtStart) {
                writeTextLocked(sessionsFile, content)
            }
        } else if (pendingSessionsToPersist.isNotEmpty() && clearGeneration.get() == generationAtStart) {
            val content = pendingSessionsToPersist.joinToString(separator = "\n", postfix = "\n") {
                DiagnosticsLogic.encodeSessionLine(it)
            }
            appendLineLocked(sessionsFile, content.trimEnd('\n'))
        }
    }

    private fun appendLineLocked(file: File, line: String) {
        synchronized(fileLock) {
            try {
                if (!diagnosticsDir.exists()) {
                    diagnosticsDir.mkdirs()
                }
                file.appendText("$line\n")
            } catch (_: Throwable) {
                // Best-effort diagnostics persistence.
            }
        }
    }

    private fun writeTextLocked(file: File, text: String) {
        synchronized(fileLock) {
            try {
                if (!diagnosticsDir.exists()) {
                    diagnosticsDir.mkdirs()
                }
                file.writeText(text)
            } catch (_: Throwable) {
                // Best-effort diagnostics persistence.
            }
        }
    }

    private data class LoadResult(
        val events: List<DiagnosticEvent>,
        val sessions: List<SessionSummaryRecord>,
        val compactEvents: Boolean,
        val compactSessions: Boolean
    )

    companion object {
        private const val DIR_NAME = "diagnostics"
        private const val EVENTS_FILE_NAME = "events.jsonl"
        private const val SESSIONS_FILE_NAME = "sessions.jsonl"
        private const val LATEST_REPORT_FILE_NAME = "latest_report.json"

        private const val LIVE_METRICS_THROTTLE_MS = 1000L
        private const val BYTES_PER_MB = 1024L * 1024L
        private const val COMPACT_SLACK_EVENTS = 200
        private const val COMPACT_SLACK_SESSIONS = 50
    }
}
