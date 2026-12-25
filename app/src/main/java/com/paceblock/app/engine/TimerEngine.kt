package com.paceblock.app.engine

import com.paceblock.app.model.PhaseKind
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.TimerEvent
import com.paceblock.app.model.TimerSessionState
import com.paceblock.app.model.TimerStatus
import kotlin.math.ceil

class TimerEngine {

    var state: TimerSessionState = TimerSessionState()
        private set

    private var lastTickMs: Long = 0L

    fun start(sequence: SequenceSpec, nowMs: Long, variantId: String? = null): List<TimerEvent> {
        val phases = TimelineFlattener.flatten(sequence, variantId)
        lastTickMs = nowMs

        if (phases.isEmpty()) {
            state = TimerSessionState(
                sequenceId = sequence.id,
                sequenceName = sequence.name,
                status = TimerStatus.COMPLETED,
                phases = emptyList(),
                currentIndex = 0,
                remainingMs = 0L,
                elapsedInPhaseMs = 0L,
                totalElapsedMs = 0L,
                halfwayFired = false,
                lastCountdownPipSec = null
            )
            return listOf(TimerEvent.SessionCompleted)
        }

        val first = phases[0]
        state = TimerSessionState(
            sequenceId = sequence.id,
            sequenceName = sequence.name,
            status = TimerStatus.RUNNING,
            phases = phases,
            currentIndex = 0,
            remainingMs = first.durationMs ?: 0L,
            elapsedInPhaseMs = 0L,
            totalElapsedMs = 0L,
            halfwayFired = false,
            lastCountdownPipSec = null
        )
        return listOf(TimerEvent.PhaseStarted(first))
    }

    fun tick(nowMs: Long): List<TimerEvent> {
        if (state.status != TimerStatus.RUNNING) {
            return emptyList()
        }
        val deltaMs = (nowMs - lastTickMs).coerceAtLeast(0L)
        lastTickMs = nowMs
        if (deltaMs == 0L) {
            return emptyList()
        }
        return advanceBy(deltaMs)
    }

    fun pause(nowMs: Long): List<TimerEvent> {
        if (state.status != TimerStatus.RUNNING) {
            return emptyList()
        }
        val events = tick(nowMs)
        if (state.status == TimerStatus.RUNNING) {
            state = state.copy(status = TimerStatus.PAUSED)
        }
        return events
    }

    fun resume(nowMs: Long): List<TimerEvent> {
        if (state.status != TimerStatus.PAUSED) {
            return emptyList()
        }
        lastTickMs = nowMs
        state = state.copy(status = TimerStatus.RUNNING)
        return emptyList()
    }

    fun completeManual(nowMs: Long): List<TimerEvent> {
        if (state.status != TimerStatus.RUNNING && state.status != TimerStatus.PAUSED) {
            return emptyList()
        }
        if (state.currentPhase?.kind != PhaseKind.MANUAL_WORK) {
            return emptyList()
        }
        if (state.status == TimerStatus.RUNNING) {
            tick(nowMs)
        } else {
            lastTickMs = nowMs
        }
        return advanceToNextPhase(nextStatus = TimerStatus.RUNNING)
    }

    fun nudgeRest(deltaMs: Long, nowMs: Long): List<TimerEvent> {
        if (state.status != TimerStatus.RUNNING && state.status != TimerStatus.PAUSED) {
            return emptyList()
        }
        if (state.currentPhase?.kind != PhaseKind.REST) {
            return emptyList()
        }
        val events = if (state.status == TimerStatus.RUNNING) {
            tick(nowMs).toMutableList()
        } else {
            lastTickMs = nowMs
            mutableListOf()
        }

        // Re-check in case settling tick() already auto-advanced past REST.
        if (state.currentPhase?.kind != PhaseKind.REST ||
            (state.status != TimerStatus.RUNNING && state.status != TimerStatus.PAUSED)
        ) {
            return events
        }

        val updatedRemaining = state.remainingMs + deltaMs
        if (updatedRemaining <= 0L) {
            events.addAll(advanceToNextPhase(nextStatus = state.status))
        } else {
            val newSecsLeft = ceil(updatedRemaining / 1000.0).toInt()
            val updatedLastPip = when {
                updatedRemaining > 3000L -> null
                state.lastCountdownPipSec != null && newSecsLeft > state.lastCountdownPipSec!! -> null
                else -> state.lastCountdownPipSec
            }
            state = state.copy(
                remainingMs = updatedRemaining,
                lastCountdownPipSec = updatedLastPip
            )
        }
        return events
    }

    fun skip(nowMs: Long): List<TimerEvent> {
        if (state.status != TimerStatus.RUNNING && state.status != TimerStatus.PAUSED) {
            return emptyList()
        }
        lastTickMs = nowMs
        return advanceToNextPhase(nextStatus = state.status)
    }

    fun previous(nowMs: Long): List<TimerEvent> {
        if ((state.status != TimerStatus.RUNNING && state.status != TimerStatus.PAUSED) ||
            state.phases.isEmpty()
        ) {
            return emptyList()
        }
        lastTickMs = nowMs
        val targetIndex = if (state.elapsedInPhaseMs > 2000L || state.currentIndex == 0) {
            state.currentIndex
        } else {
            (state.currentIndex - 1).coerceAtLeast(0)
        }
        val phase = state.phases[targetIndex]
        state = state.copy(
            currentIndex = targetIndex,
            remainingMs = phase.durationMs ?: 0L,
            elapsedInPhaseMs = 0L,
            halfwayFired = false,
            lastCountdownPipSec = null
        )
        return listOf(TimerEvent.PhaseStarted(phase))
    }

    fun stop(): List<TimerEvent> {
        lastTickMs = 0L
        state = TimerSessionState()
        return emptyList()
    }

    private fun advanceBy(initialDeltaMs: Long): List<TimerEvent> {
        val events = mutableListOf<TimerEvent>()
        var remainingDelta = initialDeltaMs
        var totalElapsed = state.totalElapsedMs
        var index = state.currentIndex
        var remainingInPhase = state.remainingMs
        var elapsedInPhase = state.elapsedInPhaseMs
        var halfwayFired = state.halfwayFired
        var lastPipSec = state.lastCountdownPipSec
        var status = state.status

        while (status == TimerStatus.RUNNING) {
            val phase = state.phases.getOrNull(index)
            if (phase == null) {
                status = TimerStatus.COMPLETED
                events.add(TimerEvent.SessionCompleted)
                break
            }

            val duration = phase.durationMs
            if (duration == null) {
                // MANUAL_WORK counts up and never auto-advances.
                elapsedInPhase += remainingDelta
                totalElapsed += remainingDelta
                remainingInPhase = 0L
                remainingDelta = 0L
                break
            }

            if (remainingDelta >= remainingInPhase) {
                val consumed = remainingInPhase.coerceAtLeast(0L)
                elapsedInPhase += consumed
                totalElapsed += consumed
                remainingDelta -= consumed

                val nextIndex = index + 1
                if (nextIndex >= state.phases.size) {
                    index = state.phases.lastIndex
                    remainingInPhase = 0L
                    status = TimerStatus.COMPLETED
                    events.add(TimerEvent.SessionCompleted)
                    break
                } else {
                    index = nextIndex
                    val nextPhase = state.phases[index]
                    remainingInPhase = nextPhase.durationMs ?: 0L
                    elapsedInPhase = 0L
                    halfwayFired = false
                    lastPipSec = null
                    events.add(TimerEvent.PhaseStarted(nextPhase))
                    if (remainingDelta == 0L) {
                        break
                    }
                }
            } else {
                elapsedInPhase += remainingDelta
                totalElapsed += remainingDelta
                remainingInPhase -= remainingDelta
                remainingDelta = 0L

                if (phase.halfwayChime &&
                    !halfwayFired &&
                    duration >= 2000L &&
                    elapsedInPhase >= duration / 2L
                ) {
                    halfwayFired = true
                    events.add(TimerEvent.HalfwayReached(phase))
                }

                if (remainingInPhase > 0L) {
                    val secsLeft = ceil(remainingInPhase / 1000.0).toInt()
                    val pipAllowed = duration > 3000L || secsLeft < duration / 1000.0
                    if (secsLeft in 1..3 && lastPipSec != secsLeft && pipAllowed) {
                        lastPipSec = secsLeft
                        events.add(TimerEvent.CountdownPip(secsLeft))
                    }
                }
                break
            }
        }

        state = state.copy(
            status = status,
            currentIndex = index,
            remainingMs = remainingInPhase,
            elapsedInPhaseMs = elapsedInPhase,
            totalElapsedMs = totalElapsed,
            halfwayFired = halfwayFired,
            lastCountdownPipSec = lastPipSec
        )
        return events
    }

    private fun advanceToNextPhase(nextStatus: TimerStatus): List<TimerEvent> {
        val nextIndex = state.currentIndex + 1
        return if (nextIndex >= state.phases.size) {
            state = state.copy(
                status = TimerStatus.COMPLETED,
                remainingMs = 0L,
                halfwayFired = false,
                lastCountdownPipSec = null
            )
            listOf(TimerEvent.SessionCompleted)
        } else {
            val nextPhase = state.phases[nextIndex]
            state = state.copy(
                status = nextStatus,
                currentIndex = nextIndex,
                remainingMs = nextPhase.durationMs ?: 0L,
                elapsedInPhaseMs = 0L,
                halfwayFired = false,
                lastCountdownPipSec = null
            )
            listOf(TimerEvent.PhaseStarted(nextPhase))
        }
    }
}
