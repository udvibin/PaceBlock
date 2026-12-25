package com.paceblock.app.data

import com.paceblock.app.model.AppPreferences
import com.paceblock.app.model.DescendingCircuitBlock
import com.paceblock.app.model.ManualRestBlock
import com.paceblock.app.model.ProgressionVariant
import com.paceblock.app.model.SequenceSection
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.StepSpec
import com.paceblock.app.model.ThemeMode
import com.paceblock.app.model.TimedLoopBlock
import com.paceblock.app.model.VisualTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SequenceRepositoryTest {

    @Test
    fun defaultPresets_containsExactFourBuiltInPresets() {
        val presets = DefaultPresets.all
        assertEquals(4, presets.size)
        assertTrue(presets.all { it.isBuiltIn })
        assertTrue(presets.all { it.section == SequenceSection.PRIMARY })
        assertTrue(presets.all { it.pinnedToHome })

        val expectedIds = listOf(
            "preset_bodyweight_amrap",
            "preset_descending_circuit",
            "preset_self_paced_sets",
            "preset_focus"
        )
        assertEquals(expectedIds, presets.map { it.id })
    }

    @Test
    fun defaultPresets_structureMatchesStreamlinedSpec() {
        // Bodyweight AMRAP
        val amrap = DefaultPresets.byId("preset_bodyweight_amrap")
        assertNotNull(amrap)
        assertEquals("Bodyweight AMRAP", amrap!!.name)
        assertEquals(5, amrap.prepSec)
        val amrapBlock = amrap.blocks.single() as TimedLoopBlock
        assertEquals("blk_amrap", amrapBlock.id)
        assertEquals("Bodyweight AMRAP", amrapBlock.title)
        assertEquals(3, amrapBlock.rounds)
        assertEquals(60, amrapBlock.roundRestSec)
        assertEquals(
            listOf(
                StepSpec("s_pushups", "Push-Ups", 60, 30, "Chest to floor"),
                StepSpec("s_squats", "Squats", 60, 30, "Full depth"),
                StepSpec("s_lunges", "Reverse Lunges", 60, 30, "Switch legs at 30s", halfwayChime = true),
                StepSpec("s_plank", "Plank", 60, 30, "Brace core"),
                StepSpec("s_burpees", "Burpees", 60, 30, "Steady pace")
            ),
            amrapBlock.steps
        )

        // Descending Circuit
        val descending = DefaultPresets.byId("preset_descending_circuit")
        assertNotNull(descending)
        assertEquals("Descending Circuit", descending!!.name)
        assertEquals(5, descending.prepSec)
        val descBlock = descending.blocks.single() as DescendingCircuitBlock
        assertEquals("blk_desc", descBlock.id)
        assertEquals("Descending Circuit", descBlock.title)
        assertEquals(listOf(60, 45, 30), descBlock.roundDurationsSec)
        assertEquals(10, descBlock.transitionSec)
        assertEquals(
            listOf(
                StepSpec("d_squats", "Air Squats", 60, 0),
                StepSpec("d_pushups", "Push-Ups", 60, 0),
                StepSpec("d_split_squats", "Split Squats", 60, 0, "Switch halfway", halfwayChime = true),
                StepSpec("d_plank", "Plank", 60, 0)
            ),
            descBlock.steps
        )

        // Self-Paced Sets
        val selfPaced = DefaultPresets.byId("preset_self_paced_sets")
        assertNotNull(selfPaced)
        assertEquals("Self-Paced Sets", selfPaced!!.name)
        assertEquals(0, selfPaced.prepSec)
        val manualBlock = selfPaced.blocks.single() as ManualRestBlock
        assertEquals(
            ManualRestBlock(
                id = "blk_manual",
                title = "Working Set",
                sets = 3,
                restSec = 120,
                cueNote = "Tap Done when finished"
            ),
            manualBlock
        )

        // Focus 25 / 5
        val focus = DefaultPresets.byId("preset_focus")
        assertNotNull(focus)
        assertEquals("Focus 25 / 5", focus!!.name)
        assertEquals(0, focus.prepSec)
        val focusBlock = focus.blocks.single() as TimedLoopBlock
        assertEquals("blk_focus", focusBlock.id)
        assertEquals("Focus", focusBlock.title)
        assertEquals(4, focusBlock.rounds)
        assertEquals(listOf(StepSpec("f_1", "Focus", 1500, 300)), focusBlock.steps)
    }

    @Test
    fun jsonRoundTrip_preservesAllPolymorphicBlocksVariantsAndPreferences() {
        val mixed = SequenceSpec(
            id = "custom_mixed",
            name = "Mixed Session",
            section = SequenceSection.FOCUS_CUSTOM,
            pinnedToHome = true,
            prepSec = 8,
            ttsEnabledByDefault = true,
            isBuiltIn = false,
            blocks = listOf(
                TimedLoopBlock(
                    id = "b1",
                    title = "Timed",
                    rounds = 4,
                    roundRestSec = 45,
                    defaultVariantId = "v2",
                    steps = listOf(StepSpec("s1", "Work", 40, 20, "Keep pace", halfwayChime = true)),
                    variants = listOf(
                        ProgressionVariant("v1", "Easy", 30, 30, 4),
                        ProgressionVariant("v2", "Hard", 45, 15, 6, 120, 180)
                    )
                ),
                DescendingCircuitBlock(
                    id = "b2",
                    title = "Circuit",
                    roundDurationsSec = listOf(60, 45, 30),
                    transitionSec = 10,
                    steps = listOf(StepSpec("s2", "Move", 60, cueNote = "Switch", halfwayChime = true))
                ),
                ManualRestBlock(
                    id = "b3",
                    title = "Manual",
                    sets = 5,
                    restSec = 120,
                    cueNote = "Tap Done"
                )
            )
        )
        val state = PersistedState(
            sequences = DefaultPresets.all + mixed,
            preferences = AppPreferences(
                muted = true,
                defaultTtsEnabled = true,
                defaultKeepScreenOn = false,
                selectedVariants = mapOf(
                    "custom_mixed" to "v2"
                )
            )
        )

        val encoded = SequenceStoreLogic.encode(state)
        assertTrue(encoded.contains("\"type\":\"timed_loop\""))
        assertTrue(encoded.contains("\"type\":\"descending_circuit\""))
        assertTrue(encoded.contains("\"type\":\"manual_rest\""))

        val decoded = SequenceStoreLogic.decode(encoded)
        assertEquals(state, decoded)
    }

    @Test
    fun editBuiltInAndResetBuiltIn_restoresOriginal() {
        val original = DefaultPresets.byId("preset_bodyweight_amrap")!!
        val edited = original.copy(
            name = "My Edited AMRAP",
            prepSec = 10,
            pinnedToHome = false
        )

        val afterEdit = SequenceStoreLogic.upsert(DefaultPresets.all, edited)
        assertEquals("My Edited AMRAP", afterEdit.find { it.id == original.id }?.name)
        assertEquals(DefaultPresets.all.size, afterEdit.size)

        val afterReset = SequenceStoreLogic.resetBuiltIn(afterEdit, original.id)
        assertEquals(original, afterReset.find { it.id == original.id })

        val afterDelete = SequenceStoreLogic.delete(afterReset, original.id)
        assertNull(afterDelete.find { it.id == original.id })
        val restoredAfterDelete = SequenceStoreLogic.resetBuiltIn(afterDelete, original.id)
        assertEquals(original, restoredAfterDelete.find { it.id == original.id })

        // Non-built-in reset is a no-op
        assertEquals(restoredAfterDelete, SequenceStoreLogic.resetBuiltIn(restoredAfterDelete, "unknown_id"))
    }

    @Test
    fun duplicate_createsNonBuiltInCopyWithNewIdAndPreservedBlocks() {
        val original = DefaultPresets.byId("preset_descending_circuit")!!
        val (updated, copy) = SequenceStoreLogic.duplicate(DefaultPresets.all, original.id, "dup_1")

        assertNotNull(copy)
        assertEquals(DefaultPresets.all.size + 1, updated.size)
        assertEquals("dup_1", copy!!.id)
        assertEquals("${original.name} (Copy)", copy.name)
        assertFalse(copy.isBuiltIn)
        assertFalse(copy.pinnedToHome)
        assertEquals(original.section, copy.section)
        assertEquals(original.prepSec, copy.prepSec)
        assertEquals(original.blocks, copy.blocks)

        val (unchanged, missing) = SequenceStoreLogic.duplicate(updated, "does_not_exist", "dup_2")
        assertNull(missing)
        assertEquals(updated, unchanged)
    }

    @Test
    fun deleteAndTogglePin_updateExpectedItems() {
        val afterDelete = SequenceStoreLogic.delete(DefaultPresets.all, "preset_focus")
        assertEquals(3, afterDelete.size)
        assertNull(afterDelete.find { it.id == "preset_focus" })

        val afterUnpin = SequenceStoreLogic.togglePin(afterDelete, "preset_bodyweight_amrap")
        assertFalse(afterUnpin.find { it.id == "preset_bodyweight_amrap" }!!.pinnedToHome)

        val afterRepin = SequenceStoreLogic.togglePin(afterUnpin, "preset_bodyweight_amrap")
        assertTrue(afterRepin.find { it.id == "preset_bodyweight_amrap" }!!.pinnedToHome)
    }

    @Test
    fun selectedVariants_persistedAcrossEncodeDecode() {
        val prefs = SequenceStoreLogic.setSelectedVariant(
            AppPreferences(),
            "custom_cardio",
            "w4"
        )
        val encoded = SequenceStoreLogic.encode(PersistedState(preferences = prefs))
        val decoded = SequenceStoreLogic.decode(encoded)
        assertEquals("w4", decoded.preferences.selectedVariants["custom_cardio"])
    }

    @Test
    fun decode_handlesNullBlankCorruptAndUnknownKeys() {
        val defaultState = PersistedState()
        assertEquals(defaultState, SequenceStoreLogic.decode(null))
        assertEquals(defaultState, SequenceStoreLogic.decode(""))
        assertEquals(defaultState, SequenceStoreLogic.decode("   "))
        assertEquals(defaultState, SequenceStoreLogic.decode("{not valid json"))
        assertEquals(defaultState, SequenceStoreLogic.decode("{\"sequences\":\"wrong_type\"}"))

        val withUnknownKey = """{"unknownField":123,"preferences":{"muted":true,"extra":42}}"""
        val decoded = SequenceStoreLogic.decode(withUnknownKey)
        assertTrue(decoded.preferences.muted)
        assertEquals(DefaultPresets.all, decoded.sequences)
    }

    @Test
    fun themePreferences_roundTripAndLegacyDecodeDefaults() {
        for (visualTheme in VisualTheme.entries) {
            for (themeMode in ThemeMode.entries) {
                val state = PersistedState(
                    preferences = AppPreferences(
                        visualTheme = visualTheme,
                        themeMode = themeMode
                    )
                )
                val encoded = SequenceStoreLogic.encode(state)
                val decoded = SequenceStoreLogic.decode(encoded)
                assertEquals(visualTheme, decoded.preferences.visualTheme)
                assertEquals(themeMode, decoded.preferences.themeMode)
            }
        }

        val legacyJson = """{"preferences":{"muted":true,"defaultTtsEnabled":false,"defaultKeepScreenOn":true,"selectedVariants":{"a":"b"}}}"""
        val legacyDecoded = SequenceStoreLogic.decode(legacyJson)
        assertTrue(legacyDecoded.preferences.muted)
        assertEquals("b", legacyDecoded.preferences.selectedVariants["a"])
        assertEquals(VisualTheme.DESERT_HORIZON, legacyDecoded.preferences.visualTheme)
        assertEquals(ThemeMode.SYSTEM, legacyDecoded.preferences.themeMode)
    }
}
