package com.paceblock.app.model

enum class PhaseKind {
    PREP,
    WORK,
    REST,
    TRANSITION,
    MANUAL_WORK
}

data class TimelinePhase(
    val index: Int,
    val totalPhases: Int,
    val kind: PhaseKind,
    val title: String,
    val subtitle: String,
    val cueNote: String,
    val durationMs: Long?,
    val halfwayChime: Boolean,
    val nextTitle: String?,
    val nextCueNote: String?
)

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

data class TimerSessionState(
    val sequenceId: String = "",
    val sequenceName: String = "",
    val status: TimerStatus = TimerStatus.IDLE,
    val phases: List<TimelinePhase> = emptyList(),
    val currentIndex: Int = 0,
    val remainingMs: Long = 0L,
    val elapsedInPhaseMs: Long = 0L,
    val totalElapsedMs: Long = 0L,
    val halfwayFired: Boolean = false,
    val lastCountdownPipSec: Int? = null
) {
    val currentPhase: TimelinePhase?
        get() = phases.getOrNull(currentIndex)
}

sealed interface TimerEvent {
    data class CountdownPip(val secondsLeft: Int) : TimerEvent
    data class PhaseStarted(val phase: TimelinePhase) : TimerEvent
    data class HalfwayReached(val phase: TimelinePhase) : TimerEvent
    data object SessionCompleted : TimerEvent
}
