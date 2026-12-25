package com.paceblock.app.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsLogicTest {

    @Test
    fun eventJsonlRoundTripAndCorruptLineSkipping() {
        val e1 = DiagnosticEvent(
            id = 1L,
            timestampEpochMs = 1_700_000_000_000L,
            uptimeMs = 1234L,
            category = DiagnosticCategory.SESSION,
            level = DiagnosticLevel.INFO,
            event = "session_start",
            detail = "HIIT 20m"
        )
        val e2 = DiagnosticEvent(
            id = 2L,
            timestampEpochMs = 1_700_000_005_000L,
            uptimeMs = 6234L,
            category = DiagnosticCategory.TIMER,
            level = DiagnosticLevel.WARN,
            event = "tick_stall",
            detail = "driftMs=310"
        )

        val encoded = listOf(
            DiagnosticsLogic.encodeEventLine(e1),
            "",
            "   ",
            "{not valid json",
            "{\"unknown\":123}",
            DiagnosticsLogic.encodeEventLine(e2)
        ).asSequence()

        val decoded = DiagnosticsLogic.decodeEventLines(encoded)
        assertEquals(listOf(e1, e2), decoded)
        assertNull(DiagnosticsLogic.decodeEventLine(""))
        assertNull(DiagnosticsLogic.decodeEventLine("{broken"))
    }

    @Test
    fun sessionJsonlRoundTripAndCorruptLineSkipping() {
        val s1 = SessionSummaryRecord(
            startedAtEpochMs = 1_700_000_000_000L,
            endedAtEpochMs = 1_700_000_120_000L,
            sequenceName = "Morning Mobility",
            outcome = "COMPLETED",
            phasesCompleted = 6,
            totalPhases = 6,
            elapsedMs = 120_000L,
            pauseCount = 1,
            skipCount = 0,
            nudgeCount = 2,
            backgroundCount = 1,
            maxTickDriftMs = 42L,
            jankFrames = 3,
            theme = "DESERT_HORIZON / DARK"
        )

        val encoded = listOf(
            "corrupt-line",
            "",
            DiagnosticsLogic.encodeSessionLine(s1),
            "{incomplete"
        ).asSequence()

        val decoded = DiagnosticsLogic.decodeSessionLines(encoded)
        assertEquals(listOf(s1), decoded)
    }

    @Test
    fun trimEventsCapsAtMaxAndKeepsNewest() {
        val total = DiagnosticsLogic.MAX_EVENTS + 150
        val ascending = (1..total).map { i ->
            DiagnosticEvent(
                id = i.toLong(),
                timestampEpochMs = 1_700_000_000_000L + i,
                uptimeMs = i.toLong(),
                category = DiagnosticCategory.PERF,
                level = DiagnosticLevel.INFO,
                event = "ev_$i"
            )
        }

        val trimmed = DiagnosticsLogic.trimEvents(ascending)
        assertEquals(DiagnosticsLogic.MAX_EVENTS, trimmed.size)
        assertEquals(total.toLong(), trimmed.first().id)
        assertEquals((total - DiagnosticsLogic.MAX_EVENTS + 1).toLong(), trimmed.last().id)
    }

    @Test
    fun trimSessionsCapsAtMaxAndKeepsNewest() {
        val total = DiagnosticsLogic.MAX_SESSIONS + 40
        val ascending = (1..total).map { i ->
            SessionSummaryRecord(
                startedAtEpochMs = i * 1000L,
                endedAtEpochMs = i * 1000L + 500L,
                sequenceName = "Seq $i",
                outcome = "COMPLETED",
                phasesCompleted = 4,
                totalPhases = 4,
                elapsedMs = 500L,
                pauseCount = 0,
                skipCount = 0,
                nudgeCount = 0,
                backgroundCount = 0,
                maxTickDriftMs = 10L,
                jankFrames = 0,
                theme = "DESERT_HORIZON"
            )
        }

        val trimmed = DiagnosticsLogic.trimSessions(ascending)
        assertEquals(DiagnosticsLogic.MAX_SESSIONS, trimmed.size)
        assertEquals("Seq $total", trimmed.first().sequenceName)
        assertEquals("Seq ${total - DiagnosticsLogic.MAX_SESSIONS + 1}", trimmed.last().sequenceName)
    }

    @Test
    fun frameStatsCalculatorComputesFpsAverageMaxAndJank() {
        val calc = FrameStatsCalculator()
        calc.record(Float.NaN)
        calc.record(0f)
        calc.record(-5f)

        calc.record(16f)
        calc.record(16f)
        calc.record(20f)   // boundary: NOT jank (> 20f required)
        calc.record(28f)   // jank!

        val metrics = calc.snapshot(
            shaderMode = "AGSL GPU",
            lastTickDriftMs = 12L,
            maxTickDriftMs = 35L
        )
        assertEquals(20f, metrics.avgFrameMs, 0.01f)
        assertEquals(50, metrics.fps)
        assertEquals(28f, metrics.maxFrameMs, 0.01f)
        assertEquals(1, metrics.jankFrameCount)
        assertEquals("AGSL GPU", metrics.shaderMode)
        assertEquals(12L, metrics.lastTickDriftMs)
        assertEquals(35L, metrics.maxTickDriftMs)

        calc.reset()
        val afterReset = calc.snapshot(shaderMode = "Canvas")
        assertEquals(0, afterReset.fps)
        assertEquals(0f, afterReset.avgFrameMs, 0.001f)
        assertEquals(0f, afterReset.maxFrameMs, 0.001f)
        assertEquals(0, afterReset.jankFrameCount)
        assertEquals("Canvas", afterReset.shaderMode)
    }

    @Test
    fun formatCrashDetailIncludesThreadTypeMessageAndStack() {
        val ex = IllegalStateException("Boom during tick")
        val detail = DiagnosticsLogic.formatCrashDetail("TimerThread", ex)
        assertTrue(detail.contains("thread=TimerThread"))
        assertTrue(detail.contains("java.lang.IllegalStateException"))
        assertTrue(detail.contains("Boom during tick"))
        assertTrue(detail.contains("formatCrashDetailIncludesThreadTypeMessageAndStack"))
    }

    @Test
    fun exportBundleJsonSerializesAndRoundTrips() {
        val event = DiagnosticEvent(
            id = 7L,
            timestampEpochMs = 1_700_000_001_000L,
            uptimeMs = 5000L,
            category = DiagnosticCategory.SYSTEM,
            level = DiagnosticLevel.INFO,
            event = "app_launch",
            detail = "sdk=35"
        )
        val session = SessionSummaryRecord(
            startedAtEpochMs = 1_700_000_000_000L,
            endedAtEpochMs = 1_700_000_060_000L,
            sequenceName = "Test Run",
            outcome = "STOPPED",
            phasesCompleted = 2,
            totalPhases = 5,
            elapsedMs = 60_000L,
            pauseCount = 1,
            skipCount = 1,
            nudgeCount = 0,
            backgroundCount = 0,
            maxTickDriftMs = 25L,
            jankFrames = 2,
            theme = "GIEDI_PRIME"
        )
        val bundle = DiagnosticsExportBundle(
            exportedAtEpochMs = 1_700_000_070_000L,
            visualTheme = "GIEDI_PRIME",
            themeMode = "DARK",
            device = DeviceSnapshot(
                model = "Google Pixel 9",
                androidVersion = "15",
                sdkInt = 35,
                appVersion = "1.0",
                batteryPct = 88,
                isCharging = true,
                isPowerSave = false,
                heapUsedMb = 42,
                heapMaxMb = 256,
                agslSupported = true,
                notificationPermissionGranted = true
            ).toDto(),
            liveMetrics = LivePerfMetrics(
                fps = 60,
                avgFrameMs = 16.5f,
                maxFrameMs = 19.2f,
                jankFrameCount = 0,
                shaderMode = "AGSL GPU",
                lastTickDriftMs = 2L,
                maxTickDriftMs = 14L
            ).toDto(),
            sessions = listOf(session),
            events = listOf(event)
        )

        val json = DiagnosticsLogic.encodeExportBundle(bundle)
        assertTrue(json.contains("\"visualTheme\": \"GIEDI_PRIME\""))
        assertTrue(json.contains("\"shaderMode\": \"AGSL GPU\""))

        val roundTrip = DiagnosticsLogic.decodeExportBundle(json)
        assertNotNull(roundTrip)
        assertEquals(bundle, roundTrip)
    }
}
