package com.paceblock.app.diagnostics

import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

object DiagnosticsLogic {
    const val MAX_EVENTS: Int = 1000
    const val MAX_SESSIONS: Int = 200
    const val JANK_THRESHOLD_MS: Float = 20f

    private const val MAX_CRASH_DETAIL_CHARS: Int = 8192

    private val lineJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encodeEventLine(event: DiagnosticEvent): String =
        lineJson.encodeToString(DiagnosticEvent.serializer(), event)

    fun decodeEventLine(line: String): DiagnosticEvent? {
        if (line.isBlank()) return null
        return try {
            lineJson.decodeFromString(DiagnosticEvent.serializer(), line)
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeEventLines(lines: Sequence<String>): List<DiagnosticEvent> =
        lines.mapNotNull(::decodeEventLine).toList()

    fun encodeSessionLine(session: SessionSummaryRecord): String =
        lineJson.encodeToString(SessionSummaryRecord.serializer(), session)

    fun decodeSessionLine(line: String): SessionSummaryRecord? {
        if (line.isBlank()) return null
        return try {
            lineJson.decodeFromString(SessionSummaryRecord.serializer(), line)
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeSessionLines(lines: Sequence<String>): List<SessionSummaryRecord> =
        lines.mapNotNull(::decodeSessionLine).toList()

    fun trimEvents(
        events: List<DiagnosticEvent>,
        maxEvents: Int = MAX_EVENTS
    ): List<DiagnosticEvent> {
        if (maxEvents <= 0) return emptyList()
        if (events.size <= maxEvents) return events
        return events
            .sortedWith(
                compareByDescending<DiagnosticEvent> { it.id }
                    .thenByDescending { it.timestampEpochMs }
            )
            .take(maxEvents)
    }

    fun trimSessions(
        sessions: List<SessionSummaryRecord>,
        maxSessions: Int = MAX_SESSIONS
    ): List<SessionSummaryRecord> {
        if (maxSessions <= 0) return emptyList()
        if (sessions.size <= maxSessions) return sessions
        return sessions
            .sortedWith(
                compareByDescending<SessionSummaryRecord> { it.endedAtEpochMs }
                    .thenByDescending { it.startedAtEpochMs }
            )
            .take(maxSessions)
    }

    fun formatCrashDetail(threadName: String, throwable: Throwable): String {
        val header = "thread=$threadName | ${throwable.javaClass.name}: ${throwable.message.orEmpty()}"
        val stack = throwable.stackTraceToString()
        val combined = "$header\n$stack"
        return if (combined.length > MAX_CRASH_DETAIL_CHARS) {
            combined.take(MAX_CRASH_DETAIL_CHARS)
        } else {
            combined
        }
    }

    fun encodeExportBundle(bundle: DiagnosticsExportBundle): String =
        prettyJson.encodeToString(DiagnosticsExportBundle.serializer(), bundle)

    fun decodeExportBundle(json: String): DiagnosticsExportBundle =
        prettyJson.decodeFromString(DiagnosticsExportBundle.serializer(), json)
}

/**
 * Pure JVM sliding-window frame timing accumulator.
 * Not internally synchronized; callers sharing instances across threads must guard access.
 */
class FrameStatsCalculator(
    private val windowSize: Int = 60,
    private val jankThresholdMs: Float = DiagnosticsLogic.JANK_THRESHOLD_MS
) {
    private val window = FloatArray(windowSize.coerceAtLeast(1))
    private var cursor = 0
    private var count = 0
    private var maxFrameMs = 0f
    private var jankFrameCount = 0

    fun record(frameDeltaMs: Float) {
        if (!frameDeltaMs.isFinite() || frameDeltaMs <= 0f) return
        window[cursor] = frameDeltaMs
        cursor = (cursor + 1) % window.size
        if (count < window.size) count++
        if (frameDeltaMs > maxFrameMs) {
            maxFrameMs = frameDeltaMs
        }
        if (frameDeltaMs > jankThresholdMs) {
            jankFrameCount++
        }
    }

    fun snapshot(
        shaderMode: String = "Unknown",
        lastTickDriftMs: Long = 0L,
        maxTickDriftMs: Long = 0L
    ): LivePerfMetrics {
        if (count == 0) {
            return LivePerfMetrics(
                fps = 0,
                avgFrameMs = 0f,
                maxFrameMs = 0f,
                jankFrameCount = 0,
                shaderMode = shaderMode,
                lastTickDriftMs = lastTickDriftMs,
                maxTickDriftMs = maxTickDriftMs
            )
        }
        var sum = 0f
        for (i in 0 until count) {
            sum += window[i]
        }
        val avg = sum / count
        val fps = if (avg > 0f) (1000f / avg).roundToInt().coerceIn(0, 240) else 0
        return LivePerfMetrics(
            fps = fps,
            avgFrameMs = avg,
            maxFrameMs = maxFrameMs,
            jankFrameCount = jankFrameCount,
            shaderMode = shaderMode,
            lastTickDriftMs = lastTickDriftMs,
            maxTickDriftMs = maxTickDriftMs
        )
    }

    fun reset() {
        window.fill(0f)
        cursor = 0
        count = 0
        maxFrameMs = 0f
        jankFrameCount = 0
    }
}
