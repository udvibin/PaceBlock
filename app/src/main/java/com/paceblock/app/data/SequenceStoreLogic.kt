package com.paceblock.app.data

import com.paceblock.app.model.AppPreferences
import com.paceblock.app.model.SequenceSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PersistedState(
    val sequences: List<SequenceSpec> = DefaultPresets.all,
    val preferences: AppPreferences = AppPreferences()
)

object SequenceStoreLogic {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun decode(raw: String?): PersistedState {
        if (raw.isNullOrBlank()) return PersistedState()
        return try {
            json.decodeFromString<PersistedState>(raw)
        } catch (_: SerializationException) {
            PersistedState()
        } catch (_: IllegalArgumentException) {
            PersistedState()
        }
    }

    fun encode(state: PersistedState): String = json.encodeToString(state)

    fun upsert(list: List<SequenceSpec>, sequence: SequenceSpec): List<SequenceSpec> {
        val index = list.indexOfFirst { it.id == sequence.id }
        return if (index >= 0) {
            list.toMutableList().apply { set(index, sequence) }
        } else {
            list + sequence
        }
    }

    fun delete(list: List<SequenceSpec>, id: String): List<SequenceSpec> =
        list.filterNot { it.id == id }

    fun duplicate(
        list: List<SequenceSpec>,
        id: String,
        newId: String
    ): Pair<List<SequenceSpec>, SequenceSpec?> {
        val original = list.find { it.id == id } ?: return list to null
        val copy = original.copy(
            id = newId,
            name = "${original.name} (Copy)",
            isBuiltIn = false,
            pinnedToHome = false
        )
        return (list + copy) to copy
    }

    fun resetBuiltIn(list: List<SequenceSpec>, id: String): List<SequenceSpec> {
        val default = DefaultPresets.byId(id) ?: return list
        return upsert(list, default)
    }

    fun togglePin(list: List<SequenceSpec>, id: String): List<SequenceSpec> =
        list.map { seq ->
            if (seq.id == id) seq.copy(pinnedToHome = !seq.pinnedToHome) else seq
        }

    fun setSelectedVariant(
        preferences: AppPreferences,
        sequenceId: String,
        variantId: String
    ): AppPreferences = preferences.copy(
        selectedVariants = preferences.selectedVariants + (sequenceId to variantId)
    )
}
