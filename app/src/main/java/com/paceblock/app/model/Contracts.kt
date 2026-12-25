package com.paceblock.app.model

import kotlinx.coroutines.flow.StateFlow

interface SequenceStore {
    val sequences: StateFlow<List<SequenceSpec>>
    val preferences: StateFlow<AppPreferences>
    suspend fun upsertSequence(sequence: SequenceSpec)
    suspend fun deleteSequence(id: String)
    suspend fun duplicateSequence(id: String): SequenceSpec?
    suspend fun resetBuiltInSequence(id: String)
    suspend fun togglePin(id: String)
    suspend fun setSelectedVariant(sequenceId: String, variantId: String)
    suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences)
}

interface TimerController {
    val state: StateFlow<TimerSessionState>
    val muted: StateFlow<Boolean>
    val ttsEnabled: StateFlow<Boolean>
    val keepScreenOn: StateFlow<Boolean>
    fun start(sequence: SequenceSpec, variantId: String? = null)
    fun togglePause()
    fun completeManualPhase()
    fun nudgeRest(deltaSec: Int)
    fun skipPhase()
    fun previousPhase()
    fun stop()
    fun toggleMute()
    fun toggleTts()
    fun toggleKeepScreenOn()
}
