package com.paceblock.app.engine

import com.paceblock.app.model.DescendingCircuitBlock
import com.paceblock.app.model.ManualRestBlock
import com.paceblock.app.model.PhaseKind
import com.paceblock.app.model.ProgressionVariant
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.StepSpec
import com.paceblock.app.model.TimedLoopBlock
import com.paceblock.app.model.TimerEvent
import com.paceblock.app.model.TimerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {

    @Test
    fun prepWorkRestAutoAdvanceToCompletion() {
        val seq = SequenceSpec(
            id = "s1",
            name = "Simple Interval",
            prepSec = 5,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Intervals",
                    steps = listOf(StepSpec("st1", "Sprint", workSec = 10, restSec = 6, cueNote = "Fast pace")),
                    rounds = 2
                )
            )
        )

        val engine = TimerEngine()
        val startEvents = engine.start(seq, nowMs = 1_000L)
        assertEquals(TimerStatus.RUNNING, engine.state.status)
        assertEquals(4, engine.state.phases.size) // PREP, WORK1, REST1, WORK2 (trailing rest omitted)
        assertEquals(PhaseKind.PREP, engine.state.currentPhase?.kind)
        assertEquals("Sprint", engine.state.currentPhase?.nextTitle)
        assertEquals("Fast pace", engine.state.currentPhase?.nextCueNote)
        assertTrue(startEvents.single() is TimerEvent.PhaseStarted)

        // Advance through PREP (5s) -> WORK1
        val e1 = engine.tick(nowMs = 6_000L)
        assertEquals(PhaseKind.WORK, engine.state.currentPhase?.kind)
        assertEquals(10_000L, engine.state.remainingMs)
        assertEquals(5_000L, engine.state.totalElapsedMs)
        assertTrue(e1.any { it is TimerEvent.PhaseStarted && it.phase.kind == PhaseKind.WORK })

        // Advance through WORK1 (10s) -> REST1
        val e2 = engine.tick(nowMs = 16_000L)
        assertEquals(PhaseKind.REST, engine.state.currentPhase?.kind)
        assertEquals(6_000L, engine.state.remainingMs)
        assertEquals("Sprint", engine.state.currentPhase?.nextTitle)
        assertTrue(e2.any { it is TimerEvent.PhaseStarted && it.phase.kind == PhaseKind.REST })

        // Advance through REST1 (6s) -> WORK2
        engine.tick(nowMs = 22_000L)
        assertEquals(PhaseKind.WORK, engine.state.currentPhase?.kind)
        assertEquals(10_000L, engine.state.remainingMs)
        assertNull(engine.state.currentPhase?.nextTitle)

        // Advance through WORK2 (10s) -> COMPLETED
        val e4 = engine.tick(nowMs = 32_000L)
        assertEquals(TimerStatus.COMPLETED, engine.state.status)
        assertEquals(31_000L, engine.state.totalElapsedMs)
        assertEquals(0L, engine.state.remainingMs)
        assertTrue(e4.contains(TimerEvent.SessionCompleted))
    }

    @Test
    fun monotonicDeltasAndLargeTickOvershoot() {
        val seq = SequenceSpec(
            id = "s2",
            name = "Drift Proof",
            prepSec = 3,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Loop",
                    steps = listOf(StepSpec("st1", "Work", workSec = 5, restSec = 4)),
                    rounds = 2
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 10_000L)

        // Clock moves backwards -> clamped to 0 delta
        val backwards = engine.tick(nowMs = 9_500L)
        assertTrue(backwards.isEmpty())
        assertEquals(3_000L, engine.state.remainingMs)
        assertEquals(0L, engine.state.totalElapsedMs)

        // Huge single tick: 3s prep + 5s work1 + 4s rest1 + 2s into work2 = 14s
        val jumpEvents = engine.tick(nowMs = 23_500L) // 14_000ms after lastTickMs (9_500ms)
        assertEquals(3, engine.state.currentIndex) // WORK2
        assertEquals(PhaseKind.WORK, engine.state.currentPhase?.kind)
        assertEquals(3_000L, engine.state.remainingMs)
        assertEquals(2_000L, engine.state.elapsedInPhaseMs)
        assertEquals(14_000L, engine.state.totalElapsedMs)

        val startedKinds = jumpEvents.filterIsInstance<TimerEvent.PhaseStarted>().map { it.phase.kind }
        assertEquals(listOf(PhaseKind.WORK, PhaseKind.REST, PhaseKind.WORK), startedKinds)
    }

    @Test
    fun countdownPipsFireExactlyOnceFor321() {
        val seq = SequenceSpec(
            id = "s3",
            name = "Pips",
            prepSec = 0,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Single",
                    steps = listOf(StepSpec("st1", "Hold", workSec = 10))
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)

        val collectedPips = mutableListOf<Int>()
        for (t in 500L..10_000L step 500L) {
            val events = engine.tick(t)
            collectedPips += events.filterIsInstance<TimerEvent.CountdownPip>().map { it.secondsLeft }
        }

        assertEquals(listOf(3, 2, 1), collectedPips)
        assertEquals(TimerStatus.COMPLETED, engine.state.status)
    }

    @Test
    fun halfwayChimeFiresOnceOnlyWhenEnabled() {
        val seq = SequenceSpec(
            id = "s4",
            name = "Halfway",
            prepSec = 0,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Switch",
                    steps = listOf(
                        StepSpec("st1", "Lunges", workSec = 10, restSec = 0, halfwayChime = true),
                        StepSpec("st2", "Squats", workSec = 10, restSec = 0, halfwayChime = false)
                    ),
                    rounds = 1
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)

        val halfwayEvents = mutableListOf<String>()
        for (t in 1_000L..20_000L step 1_000L) {
            val events = engine.tick(t)
            halfwayEvents += events.filterIsInstance<TimerEvent.HalfwayReached>().map { it.phase.title }
        }

        assertEquals(listOf("Lunges"), halfwayEvents)
        assertFalse(halfwayEvents.contains("Squats"))
    }

    @Test
    fun descendingCircuitDurationsTransitionsAndNextMetadata() {
        val seq = SequenceSpec(
            id = "s5",
            name = "Descending Bodyweight Circuit",
            prepSec = 5,
            blocks = listOf(
                DescendingCircuitBlock(
                    id = "dc1",
                    title = "Circuit",
                    steps = listOf(
                        StepSpec("a", "Air Squats", workSec = 0, cueNote = "Deep squats"),
                        StepSpec("b", "Split Squats", workSec = 0, cueNote = "Switch sides", halfwayChime = true)
                    ),
                    roundDurationsSec = listOf(60, 45, 30),
                    transitionSec = 10
                )
            )
        )

        val phases = TimelineFlattener.flatten(seq)
        // 1 PREP + 3 rounds * 2 steps (6 WORK) + 5 TRANSITION (omitted after final step of final round) = 12
        assertEquals(12, phases.size)

        val workPhases = phases.filter { it.kind == PhaseKind.WORK }
        assertEquals(
            listOf(60_000L, 60_000L, 45_000L, 45_000L, 30_000L, 30_000L),
            workPhases.map { it.durationMs }
        )

        val transitions = phases.filter { it.kind == PhaseKind.TRANSITION }
        assertEquals(5, transitions.size)
        assertTrue(transitions.all { it.durationMs == 10_000L })

        // First transition points to Split Squats + cue note
        assertEquals("Split Squats", transitions[0].nextTitle)
        assertEquals("Switch sides", transitions[0].nextCueNote)
        assertTrue(workPhases[1].halfwayChime)

        // Verify indices and totalPhases populated
        assertEquals((0 until 12).toList(), phases.map { it.index })
        assertTrue(phases.all { it.totalPhases == 12 })
    }

    @Test
    fun manualRestCountsUpNeverAutoAdvancesAndRestAutoAdvances() {
        val seq = SequenceSpec(
            id = "s6",
            name = "Self Paced",
            prepSec = 0,
            blocks = listOf(
                ManualRestBlock(
                    id = "m1",
                    title = "Push Sets",
                    sets = 2,
                    restSec = 30,
                    cueNote = "Clean form"
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)
        assertEquals(PhaseKind.MANUAL_WORK, engine.state.currentPhase?.kind)
        assertNull(engine.state.currentPhase?.durationMs)

        // Count up for 10 minutes — must never auto-advance
        val longTick = engine.tick(nowMs = 600_000L)
        assertTrue(longTick.isEmpty())
        assertEquals(PhaseKind.MANUAL_WORK, engine.state.currentPhase?.kind)
        assertEquals(600_000L, engine.state.elapsedInPhaseMs)
        assertEquals(600_000L, engine.state.totalElapsedMs)

        // Complete manual set 1 -> REST 30s
        val doneEvents = engine.completeManual(nowMs = 602_000L)
        assertEquals(PhaseKind.REST, engine.state.currentPhase?.kind)
        assertEquals(30_000L, engine.state.remainingMs)
        assertEquals(602_000L, engine.state.totalElapsedMs)
        assertEquals("Push Sets", engine.state.currentPhase?.nextTitle)
        assertEquals("Clean form", engine.state.currentPhase?.nextCueNote)
        assertTrue(doneEvents.single() is TimerEvent.PhaseStarted)

        // Rest hits 0:00 -> auto-advances to Set 2 (MANUAL_WORK)
        val restEnd = engine.tick(nowMs = 632_000L)
        assertEquals(PhaseKind.MANUAL_WORK, engine.state.currentPhase?.kind)
        assertEquals("Set 2 of 2", engine.state.currentPhase?.subtitle)
        assertTrue(restEnd.any { it is TimerEvent.PhaseStarted && it.phase.kind == PhaseKind.MANUAL_WORK })

        // Complete final set -> COMPLETED (no trailing rest)
        val finalEvents = engine.completeManual(nowMs = 640_000L)
        assertEquals(TimerStatus.COMPLETED, engine.state.status)
        assertEquals(listOf(TimerEvent.SessionCompleted), finalEvents)
    }

    @Test
    fun mixedSequenceCombinesAllThreeBlockTypes() {
        val seq = SequenceSpec(
            id = "s7",
            name = "Hybrid",
            prepSec = 5,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Warmup",
                    steps = listOf(StepSpec("w1", "Jacks", workSec = 10, restSec = 5)),
                    rounds = 1
                ),
                DescendingCircuitBlock(
                    id = "b2",
                    title = "Circuit",
                    steps = listOf(
                        StepSpec("c1", "Squat", workSec = 0),
                        StepSpec("c2", "Plank", workSec = 0)
                    ),
                    roundDurationsSec = listOf(20, 15),
                    transitionSec = 5
                ),
                ManualRestBlock(
                    id = "b3",
                    title = "Finisher",
                    sets = 2,
                    restSec = 10
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)

        // Advance through Prep (5) + Warmup Work (10) + Warmup Rest (5) + Circuit (20+5+20+5+15+5+15 = 85) = 105s
        // Overshoot huge tick (200s) MUST stop at MANUAL_WORK ("Finisher" Set 1)
        engine.tick(nowMs = 200_000L)
        assertEquals(PhaseKind.MANUAL_WORK, engine.state.currentPhase?.kind)
        assertEquals("Finisher", engine.state.currentPhase?.title)
        assertEquals("Set 1 of 2", engine.state.currentPhase?.subtitle)

        engine.completeManual(nowMs = 205_000L)
        assertEquals(PhaseKind.REST, engine.state.currentPhase?.kind)
        assertEquals(10_000L, engine.state.remainingMs)

        engine.tick(nowMs = 215_000L)
        assertEquals(PhaseKind.MANUAL_WORK, engine.state.currentPhase?.kind)
        assertEquals("Set 2 of 2", engine.state.currentPhase?.subtitle)

        engine.completeManual(nowMs = 220_000L)
        assertEquals(TimerStatus.COMPLETED, engine.state.status)
    }

    @Test
    fun nudgeRestAdjustsClampsResetsPipsAndNoOpsOnNonRest() {
        val seq = SequenceSpec(
            id = "s8",
            name = "Nudge Test",
            prepSec = 0,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Loop",
                    steps = listOf(StepSpec("st1", "Run", workSec = 10, restSec = 20)),
                    rounds = 2
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)

        // No-op on WORK
        val noop = engine.nudgeRest(15_000L, nowMs = 2_000L)
        assertTrue(noop.isEmpty())
        assertEquals(PhaseKind.WORK, engine.state.currentPhase?.kind)
        assertEquals(10_000L, engine.state.remainingMs)

        // Move to REST (20s remaining at t=10s)
        engine.tick(nowMs = 10_000L)
        assertEquals(PhaseKind.REST, engine.state.currentPhase?.kind)
        assertEquals(20_000L, engine.state.remainingMs)

        // Advance to 2s remaining -> pip 2 fires
        val pipEvents = engine.tick(nowMs = 28_000L)
        assertTrue(pipEvents.contains(TimerEvent.CountdownPip(2)))

        // Nudge +15s -> 17s remaining, lastCountdownPipSec reset
        engine.nudgeRest(15_000L, nowMs = 28_000L)
        assertEquals(17_000L, engine.state.remainingMs)
        assertNull(engine.state.lastCountdownPipSec)

        // Saved sequence is never mutated
        assertEquals(20, (seq.blocks[0] as TimedLoopBlock).steps[0].restSec)

        // Wait until 3s left -> pip 3 fires cleanly again
        val pip3 = engine.tick(nowMs = 42_000L)
        assertTrue(pip3.contains(TimerEvent.CountdownPip(3)))

        // Nudge -15s -> clamps to 0 and immediately advances to next WORK phase
        val clampAdvance = engine.nudgeRest(-15_000L, nowMs = 42_000L)
        assertEquals(PhaseKind.WORK, engine.state.currentPhase?.kind)
        assertEquals(10_000L, engine.state.remainingMs)
        assertTrue(clampAdvance.any { it is TimerEvent.PhaseStarted && it.phase.kind == PhaseKind.WORK })
    }

    @Test
    fun pauseAndResumeFreezeElapsedAndRemaining() {
        val seq = SequenceSpec(
            id = "s9",
            name = "Pause Test",
            prepSec = 0,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Focus",
                    steps = listOf(StepSpec("st1", "Study", workSec = 60))
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)
        engine.tick(nowMs = 15_000L)
        engine.pause(nowMs = 20_000L)

        assertEquals(TimerStatus.PAUSED, engine.state.status)
        assertEquals(40_000L, engine.state.remainingMs)
        assertEquals(20_000L, engine.state.elapsedInPhaseMs)
        assertEquals(20_000L, engine.state.totalElapsedMs)

        // Ticking while paused does nothing
        assertTrue(engine.tick(nowMs = 50_000L).isEmpty())
        assertEquals(40_000L, engine.state.remainingMs)
        assertEquals(20_000L, engine.state.totalElapsedMs)

        // Resume at t=50_000 and tick 5s
        engine.resume(nowMs = 50_000L)
        engine.tick(nowMs = 55_000L)
        assertEquals(TimerStatus.RUNNING, engine.state.status)
        assertEquals(35_000L, engine.state.remainingMs)
        assertEquals(25_000L, engine.state.elapsedInPhaseMs)
        assertEquals(25_000L, engine.state.totalElapsedMs)
    }

    @Test
    fun skipAndPreviousRestartOrStepBack() {
        val seq = SequenceSpec(
            id = "s10",
            name = "Nav Test",
            prepSec = 5,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Nav",
                    steps = listOf(StepSpec("st1", "Work", workSec = 10, restSec = 10)),
                    rounds = 2
                )
            )
        )

        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)
        assertEquals(0, engine.state.currentIndex)

        // Skip PREP -> WORK1
        val skip1 = engine.skip(nowMs = 1_000L)
        assertEquals(1, engine.state.currentIndex)
        assertTrue(skip1.single() is TimerEvent.PhaseStarted)

        // Under 2s elapsed -> previous steps back to index 0 (PREP)
        engine.tick(nowMs = 2_500L) // 1.5s elapsed
        engine.previous(nowMs = 2_500L)
        assertEquals(0, engine.state.currentIndex)
        assertEquals(5_000L, engine.state.remainingMs)

        // Over 2s elapsed -> previous restarts current phase
        engine.skip(nowMs = 3_000L) // index 1
        engine.tick(nowMs = 6_000L) // 3s elapsed
        val restart = engine.previous(nowMs = 6_000L)
        assertEquals(1, engine.state.currentIndex)
        assertEquals(10_000L, engine.state.remainingMs)
        assertEquals(0L, engine.state.elapsedInPhaseMs)
        assertTrue(restart.single() is TimerEvent.PhaseStarted)

        // Skip past end -> COMPLETED
        engine.skip(nowMs = 6_000L) // REST1
        engine.skip(nowMs = 6_000L) // WORK2
        val done = engine.skip(nowMs = 6_000L)
        assertEquals(TimerStatus.COMPLETED, engine.state.status)
        assertEquals(listOf(TimerEvent.SessionCompleted), done)
    }

    @Test
    fun timedLoopVariantSelectionW1ToW4() {
        val ramp = SequenceSpec(
            id = "ramp",
            name = "Cardio Interval Ramp",
            prepSec = 5,
            blocks = listOf(
                TimedLoopBlock(
                    id = "r1",
                    title = "Ramp",
                    steps = listOf(StepSpec("st1", "Run", workSec = 30, restSec = 30)),
                    rounds = 10,
                    variants = listOf(
                        ProgressionVariant("w1", "W1", workSec = 30, restSec = 30, rounds = 10),
                        ProgressionVariant("w2", "W2", workSec = 45, restSec = 30, rounds = 10),
                        ProgressionVariant("w3", "W3", workSec = 60, restSec = 30, rounds = 10),
                        ProgressionVariant(
                            "w4",
                            "W4",
                            workSec = 150,
                            restSec = 60,
                            rounds = 3,
                            continuousMinSec = 120,
                            continuousMaxSec = 180
                        )
                    ),
                    defaultVariantId = "w1"
                )
            )
        )

        val defaultW1 = TimelineFlattener.flatten(ramp)
        assertEquals(10, defaultW1.count { it.kind == PhaseKind.WORK })
        assertEquals(30_000L, defaultW1.first { it.kind == PhaseKind.WORK }.durationMs)

        val w3 = TimelineFlattener.flatten(ramp, variantId = "w3")
        assertEquals(10, w3.count { it.kind == PhaseKind.WORK })
        assertEquals(60_000L, w3.first { it.kind == PhaseKind.WORK }.durationMs)

        val w4 = TimelineFlattener.flatten(ramp, variantId = "w4")
        assertEquals(3, w4.count { it.kind == PhaseKind.WORK })
        assertEquals(2, w4.count { it.kind == PhaseKind.REST })
        assertEquals(150_000L, w4.first { it.kind == PhaseKind.WORK }.durationMs)
        assertEquals(60_000L, w4.first { it.kind == PhaseKind.REST }.durationMs)
    }

    @Test
    fun emptySequenceCompletesSafely() {
        val empty = SequenceSpec(
            id = "empty",
            name = "Empty",
            prepSec = 5,
            blocks = emptyList()
        )
        assertTrue(TimelineFlattener.flatten(empty).isEmpty())

        val engine = TimerEngine()
        val events = engine.start(empty, nowMs = 0L)
        assertEquals(TimerStatus.COMPLETED, engine.state.status)
        assertEquals(listOf(TimerEvent.SessionCompleted), events)
        assertNull(engine.state.currentPhase)
    }

    @Test
    fun stopResetsStateToIdle() {
        val seq = SequenceSpec(
            id = "stop",
            name = "Stop",
            prepSec = 5,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Work",
                    steps = listOf(StepSpec("s", "Go", workSec = 10))
                )
            )
        )
        val engine = TimerEngine()
        engine.start(seq, nowMs = 0L)
        engine.tick(nowMs = 3_000L)
        assertTrue(engine.stop().isEmpty())
        assertEquals(TimerStatus.IDLE, engine.state.status)
        assertTrue(engine.state.phases.isEmpty())
        assertEquals(0L, engine.state.totalElapsedMs)
    }
}
