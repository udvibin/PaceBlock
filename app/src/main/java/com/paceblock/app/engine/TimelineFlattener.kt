package com.paceblock.app.engine

import com.paceblock.app.model.BlockSpec
import com.paceblock.app.model.DescendingCircuitBlock
import com.paceblock.app.model.ManualRestBlock
import com.paceblock.app.model.PhaseKind
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.StepSpec
import com.paceblock.app.model.TimedLoopBlock
import com.paceblock.app.model.TimelinePhase

object TimelineFlattener {

    private data class RawPhase(
        val kind: PhaseKind,
        val title: String,
        val subtitle: String,
        val cueNote: String,
        val durationMs: Long?,
        val halfwayChime: Boolean
    )

    fun flatten(sequence: SequenceSpec, variantId: String? = null): List<TimelinePhase> {
        val bodyPhases = mutableListOf<RawPhase>()

        for (block in sequence.blocks) {
            flattenBlock(block, variantId, bodyPhases)
        }

        // Remove any trailing rest phase at the very end of the entire sequence.
        while (bodyPhases.isNotEmpty() && bodyPhases.last().kind == PhaseKind.REST) {
            bodyPhases.removeAt(bodyPhases.lastIndex)
        }

        if (bodyPhases.isEmpty()) {
            return emptyList()
        }

        val allRaw = mutableListOf<RawPhase>()
        if (sequence.prepSec > 0) {
            allRaw.add(
                RawPhase(
                    kind = PhaseKind.PREP,
                    title = "Get Ready",
                    subtitle = sequence.name,
                    cueNote = "",
                    durationMs = sequence.prepSec * 1000L,
                    halfwayChime = false
                )
            )
        }
        allRaw.addAll(bodyPhases)

        val total = allRaw.size
        return allRaw.mapIndexed { index, raw ->
            val nextInfoPhase = when (raw.kind) {
                PhaseKind.PREP, PhaseKind.REST, PhaseKind.TRANSITION -> {
                    findNextActivePhase(allRaw, index + 1) ?: allRaw.getOrNull(index + 1)
                }
                PhaseKind.WORK, PhaseKind.MANUAL_WORK -> {
                    allRaw.getOrNull(index + 1)
                }
            }
            TimelinePhase(
                index = index,
                totalPhases = total,
                kind = raw.kind,
                title = raw.title,
                subtitle = raw.subtitle,
                cueNote = raw.cueNote,
                durationMs = raw.durationMs,
                halfwayChime = raw.halfwayChime,
                nextTitle = nextInfoPhase?.title,
                nextCueNote = nextInfoPhase?.cueNote?.takeIf { it.isNotBlank() }
            )
        }
    }

    private fun flattenBlock(
        block: BlockSpec,
        variantId: String?,
        out: MutableList<RawPhase>
    ) {
        when (block) {
            is TimedLoopBlock -> flattenTimedLoop(block, variantId, out)
            is DescendingCircuitBlock -> flattenDescendingCircuit(block, out)
            is ManualRestBlock -> flattenManualRest(block, out)
        }
    }

    private fun flattenTimedLoop(
        block: TimedLoopBlock,
        variantId: String?,
        out: MutableList<RawPhase>
    ) {
        val selectedVariant = if (block.variants.isNotEmpty()) {
            block.variants.find { it.id == variantId }
                ?: block.variants.find { it.id == block.defaultVariantId }
                ?: block.variants.first()
        } else {
            null
        }

        val effectiveRounds = (selectedVariant?.rounds ?: block.rounds).coerceAtLeast(0)
        if (effectiveRounds == 0) return

        val effectiveSteps: List<StepSpec> = if (selectedVariant != null) {
            val variantWorkSec = if (selectedVariant.workSec > 0) {
                selectedVariant.workSec
            } else {
                selectedVariant.continuousMinSec ?: 0
            }
            val variantRestSec = selectedVariant.restSec.coerceAtLeast(0)
            when {
                block.steps.isEmpty() -> listOf(
                    StepSpec(
                        id = "${block.id}_${selectedVariant.id}",
                        name = block.title,
                        workSec = variantWorkSec,
                        restSec = variantRestSec
                    )
                )
                block.steps.size == 1 -> {
                    val only = block.steps[0]
                    listOf(
                        only.copy(
                            name = only.name.ifBlank { block.title },
                            workSec = variantWorkSec,
                            restSec = variantRestSec
                        )
                    )
                }
                else -> block.steps.map { step ->
                    step.copy(
                        workSec = variantWorkSec,
                        restSec = variantRestSec
                    )
                }
            }
        } else {
            block.steps
        }

        if (effectiveSteps.isEmpty()) return

        val baseSubtitle = if (selectedVariant != null) {
            if (block.title.isNotBlank()) "${block.title} • ${selectedVariant.label}" else selectedVariant.label
        } else {
            block.title
        }

        for (round in 1..effectiveRounds) {
            val roundSubtitle = if (effectiveRounds > 1) {
                "$baseSubtitle • Round $round/$effectiveRounds"
            } else {
                baseSubtitle
            }
            val isLastRound = round == effectiveRounds

            for ((sIdx, step) in effectiveSteps.withIndex()) {
                if (step.workSec <= 0) continue

                out.add(
                    RawPhase(
                        kind = PhaseKind.WORK,
                        title = step.name.ifBlank { block.title },
                        subtitle = roundSubtitle,
                        cueNote = step.cueNote,
                        durationMs = step.workSec * 1000L,
                        halfwayChime = step.halfwayChime
                    )
                )

                val isLastStepInRound = sIdx == effectiveSteps.lastIndex
                when {
                    isLastStepInRound && !isLastRound && block.roundRestSec > 0 -> {
                        out.add(
                            RawPhase(
                                kind = PhaseKind.REST,
                                title = "Rest",
                                subtitle = "$baseSubtitle • Round $round Complete",
                                cueNote = "",
                                durationMs = block.roundRestSec * 1000L,
                                halfwayChime = false
                            )
                        )
                    }
                    step.restSec > 0 -> {
                        out.add(
                            RawPhase(
                                kind = PhaseKind.REST,
                                title = "Rest",
                                subtitle = roundSubtitle,
                                cueNote = "",
                                durationMs = step.restSec * 1000L,
                                halfwayChime = false
                            )
                        )
                    }
                }
            }
        }
    }

    private fun flattenDescendingCircuit(
        block: DescendingCircuitBlock,
        out: MutableList<RawPhase>
    ) {
        val validRounds = block.roundDurationsSec.filter { it > 0 }
        if (validRounds.isEmpty() || block.steps.isEmpty()) return

        for ((rIdx, roundSec) in validRounds.withIndex()) {
            val roundNumber = rIdx + 1
            for ((sIdx, step) in block.steps.withIndex()) {
                out.add(
                    RawPhase(
                        kind = PhaseKind.WORK,
                        title = step.name.ifBlank { block.title },
                        subtitle = "${block.title} • Round $roundNumber/${validRounds.size} (${roundSec}s)",
                        cueNote = step.cueNote,
                        durationMs = roundSec * 1000L,
                        halfwayChime = step.halfwayChime
                    )
                )

                val isLastInBlock = rIdx == validRounds.lastIndex && sIdx == block.steps.lastIndex
                if (block.transitionSec > 0 && !isLastInBlock) {
                    out.add(
                        RawPhase(
                            kind = PhaseKind.TRANSITION,
                            title = "Transition",
                            subtitle = block.title,
                            cueNote = "",
                            durationMs = block.transitionSec * 1000L,
                            halfwayChime = false
                        )
                    )
                }
            }
        }
    }

    private fun flattenManualRest(
        block: ManualRestBlock,
        out: MutableList<RawPhase>
    ) {
        val totalSets = block.sets.coerceAtLeast(0)
        if (totalSets == 0) return

        for (set in 1..totalSets) {
            out.add(
                RawPhase(
                    kind = PhaseKind.MANUAL_WORK,
                    title = block.title,
                    subtitle = "Set $set of $totalSets",
                    cueNote = block.cueNote,
                    durationMs = null,
                    halfwayChime = false
                )
            )

            if (block.restSec > 0) {
                out.add(
                    RawPhase(
                        kind = PhaseKind.REST,
                        title = "Rest",
                        subtitle = "After Set $set of $totalSets",
                        cueNote = "",
                        durationMs = block.restSec * 1000L,
                        halfwayChime = false
                    )
                )
            }
        }
    }

    private fun findNextActivePhase(phases: List<RawPhase>, startIndex: Int): RawPhase? {
        for (i in startIndex until phases.size) {
            val phase = phases[i]
            if (phase.kind == PhaseKind.WORK || phase.kind == PhaseKind.MANUAL_WORK) {
                return phase
            }
        }
        return null
    }
}
