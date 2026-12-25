package com.paceblock.app.diagnostics

import kotlinx.serialization.Serializable

@Serializable
enum class DiagnosticCategory {
    SESSION,
    TIMER,
    AUDIO,
    SERVICE,
    LIFECYCLE,
    SHADER,
    PERF,
    CRASH,
    SYSTEM
}

@Serializable
enum class DiagnosticLevel {
    INFO,
    WARN,
    ERROR
}

@Serializable
data class DiagnosticEvent(
    val id: Long,
    val timestampEpochMs: Long,
    val uptimeMs: Long,
    val category: DiagnosticCategory,
    val level: DiagnosticLevel,
    val event: String,
    val detail: String = ""
)

@Serializable
data class SessionSummaryRecord(
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val sequenceName: String,
    val outcome: String,
    val phasesCompleted: Int,
    val totalPhases: Int,
    val elapsedMs: Long,
    val pauseCount: Int,
    val skipCount: Int,
    val nudgeCount: Int,
    val backgroundCount: Int,
    val maxTickDriftMs: Long,
    val jankFrames: Int,
    val theme: String
)

data class LivePerfMetrics(
    val fps: Int = 0,
    val avgFrameMs: Float = 0f,
    val maxFrameMs: Float = 0f,
    val jankFrameCount: Int = 0,
    val shaderMode: String = "Unknown",
    val lastTickDriftMs: Long = 0L,
    val maxTickDriftMs: Long = 0L
)

data class DeviceSnapshot(
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val appVersion: String,
    val batteryPct: Int,
    val isCharging: Boolean,
    val isPowerSave: Boolean,
    val heapUsedMb: Int,
    val heapMaxMb: Int,
    val agslSupported: Boolean,
    val notificationPermissionGranted: Boolean
)

@Serializable
data class LivePerfMetricsDto(
    val fps: Int,
    val avgFrameMs: Float,
    val maxFrameMs: Float,
    val jankFrameCount: Int,
    val shaderMode: String,
    val lastTickDriftMs: Long,
    val maxTickDriftMs: Long
)

@Serializable
data class DeviceSnapshotDto(
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val appVersion: String,
    val batteryPct: Int,
    val isCharging: Boolean,
    val isPowerSave: Boolean,
    val heapUsedMb: Int,
    val heapMaxMb: Int,
    val agslSupported: Boolean,
    val notificationPermissionGranted: Boolean
)

@Serializable
data class DiagnosticsExportBundle(
    val exportedAtEpochMs: Long,
    val visualTheme: String,
    val themeMode: String,
    val device: DeviceSnapshotDto,
    val liveMetrics: LivePerfMetricsDto,
    val sessions: List<SessionSummaryRecord>,
    val events: List<DiagnosticEvent>
)

fun LivePerfMetrics.toDto(): LivePerfMetricsDto = LivePerfMetricsDto(
    fps = fps,
    avgFrameMs = avgFrameMs,
    maxFrameMs = maxFrameMs,
    jankFrameCount = jankFrameCount,
    shaderMode = shaderMode,
    lastTickDriftMs = lastTickDriftMs,
    maxTickDriftMs = maxTickDriftMs
)

fun DeviceSnapshot.toDto(): DeviceSnapshotDto = DeviceSnapshotDto(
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

object DiagnosticsBridge {
    @Volatile
    var recorder: DiagnosticsRecorder? = null

    @Volatile
    var activeThemeLabel: String = "unknown"
}
