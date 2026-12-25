package com.paceblock.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.paceblock.app.model.AppPreferences
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.SequenceStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID

private val Context.paceBlockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "paceblock_store"
)

class SequenceRepository(private val context: Context) : SequenceStore {
    private val dataStore: DataStore<Preferences> = context.applicationContext.paceBlockDataStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _sequences = MutableStateFlow(DefaultPresets.all)
    override val sequences: StateFlow<List<SequenceSpec>> = _sequences.asStateFlow()

    private val _preferences = MutableStateFlow(AppPreferences())
    override val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    init {
        scope.launch {
            dataStore.data
                .catch { error ->
                    if (error is IOException) {
                        emit(emptyPreferences())
                    } else {
                        throw error
                    }
                }
                .map { prefs -> SequenceStoreLogic.decode(prefs[STATE_KEY]) }
                .collect { state ->
                    _sequences.value = state.sequences
                    _preferences.value = state.preferences
                }
        }
    }

    override suspend fun upsertSequence(sequence: SequenceSpec) {
        mutate { current ->
            current.copy(sequences = SequenceStoreLogic.upsert(current.sequences, sequence))
        }
    }

    override suspend fun deleteSequence(id: String) {
        mutate { current ->
            current.copy(sequences = SequenceStoreLogic.delete(current.sequences, id))
        }
    }

    override suspend fun duplicateSequence(id: String): SequenceSpec? {
        var created: SequenceSpec? = null
        val newId = "seq_${UUID.randomUUID()}"
        mutate { current ->
            val (updatedList, copy) = SequenceStoreLogic.duplicate(current.sequences, id, newId)
            created = copy
            current.copy(sequences = updatedList)
        }
        return created
    }

    override suspend fun resetBuiltInSequence(id: String) {
        mutate { current ->
            current.copy(sequences = SequenceStoreLogic.resetBuiltIn(current.sequences, id))
        }
    }

    override suspend fun togglePin(id: String) {
        mutate { current ->
            current.copy(sequences = SequenceStoreLogic.togglePin(current.sequences, id))
        }
    }

    override suspend fun setSelectedVariant(sequenceId: String, variantId: String) {
        mutate { current ->
            current.copy(
                preferences = SequenceStoreLogic.setSelectedVariant(
                    current.preferences,
                    sequenceId,
                    variantId
                )
            )
        }
    }

    override suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        mutate { current ->
            current.copy(preferences = transform(current.preferences))
        }
    }

    private suspend fun mutate(transform: (PersistedState) -> PersistedState) {
        var updatedState: PersistedState? = null
        dataStore.edit { prefs ->
            val current = SequenceStoreLogic.decode(prefs[STATE_KEY])
            val next = transform(current)
            updatedState = next
            prefs[STATE_KEY] = SequenceStoreLogic.encode(next)
        }
        updatedState?.let { next ->
            _sequences.value = next.sequences
            _preferences.value = next.preferences
        }
    }

    private companion object {
        val STATE_KEY = stringPreferencesKey("persisted_state_json")
    }
}
