package com.paceblock.app.data

import com.paceblock.app.model.DescendingCircuitBlock
import com.paceblock.app.model.ManualRestBlock
import com.paceblock.app.model.SequenceSection
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.StepSpec
import com.paceblock.app.model.TimedLoopBlock

object DefaultPresets {
    val all: List<SequenceSpec> = listOf(
        SequenceSpec(
            id = "preset_bodyweight_amrap",
            name = "Bodyweight AMRAP",
            section = SequenceSection.PRIMARY,
            pinnedToHome = true,
            prepSec = 5,
            isBuiltIn = true,
            blocks = listOf(
                TimedLoopBlock(
                    id = "blk_amrap",
                    title = "Bodyweight AMRAP",
                    rounds = 3,
                    roundRestSec = 60,
                    steps = listOf(
                        StepSpec("s_pushups", "Push-Ups", 60, 30, "Chest to floor"),
                        StepSpec("s_squats", "Squats", 60, 30, "Full depth"),
                        StepSpec("s_lunges", "Reverse Lunges", 60, 30, "Switch legs at 30s", halfwayChime = true),
                        StepSpec("s_plank", "Plank", 60, 30, "Brace core"),
                        StepSpec("s_burpees", "Burpees", 60, 30, "Steady pace")
                    )
                )
            )
        ),
        SequenceSpec(
            id = "preset_descending_circuit",
            name = "Descending Circuit",
            section = SequenceSection.PRIMARY,
            pinnedToHome = true,
            prepSec = 5,
            isBuiltIn = true,
            blocks = listOf(
                DescendingCircuitBlock(
                    id = "blk_desc",
                    title = "Descending Circuit",
                    roundDurationsSec = listOf(60, 45, 30),
                    transitionSec = 10,
                    steps = listOf(
                        StepSpec("d_squats", "Air Squats", 60, 0),
                        StepSpec("d_pushups", "Push-Ups", 60, 0),
                        StepSpec("d_split_squats", "Split Squats", 60, 0, "Switch halfway", halfwayChime = true),
                        StepSpec("d_plank", "Plank", 60, 0)
                    )
                )
            )
        ),
        SequenceSpec(
            id = "preset_self_paced_sets",
            name = "Self-Paced Sets",
            section = SequenceSection.PRIMARY,
            pinnedToHome = true,
            prepSec = 0,
            isBuiltIn = true,
            blocks = listOf(
                ManualRestBlock(
                    id = "blk_manual",
                    title = "Working Set",
                    sets = 3,
                    restSec = 120,
                    cueNote = "Tap Done when finished"
                )
            )
        ),
        SequenceSpec(
            id = "preset_focus",
            name = "Focus 25 / 5",
            section = SequenceSection.PRIMARY,
            pinnedToHome = true,
            prepSec = 0,
            isBuiltIn = true,
            blocks = listOf(
                TimedLoopBlock(
                    id = "blk_focus",
                    title = "Focus",
                    rounds = 4,
                    steps = listOf(
                        StepSpec("f_1", "Focus", 1500, 300)
                    )
                )
            )
        )
    )

    fun byId(id: String): SequenceSpec? = all.find { it.id == id }
}
