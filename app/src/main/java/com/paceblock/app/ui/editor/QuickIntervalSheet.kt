package com.paceblock.app.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paceblock.app.model.BlockSpec
import com.paceblock.app.model.DescendingCircuitBlock
import com.paceblock.app.model.ManualRestBlock
import com.paceblock.app.model.SequenceSection
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.StepSpec
import com.paceblock.app.model.TimedLoopBlock
import com.paceblock.app.ui.aura.AuraPrimaryPillButton
import com.paceblock.app.ui.theme.AuraSerifFamily
import com.paceblock.app.ui.theme.LocalDunePalette
import com.paceblock.app.ui.theme.formatSecondsCompact
import com.paceblock.app.ui.theme.tabular
import java.util.UUID

private val DefaultDescendingLadder = listOf(60, 45, 30)
private const val DefaultTransitionSec = 10

private enum class EditorMode(val label: String) {
    AUTO("Auto"),
    MANUAL("Manual")
}

private data class EditableStep(
    val id: String,
    val name: String,
    val cueNote: String = "",
    val halfwayChime: Boolean = false
)

private fun newShortId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerEditorSheet(
    initial: SequenceSpec?,
    onDismiss: () -> Unit,
    onSave: (SequenceSpec) -> Unit,
    onSaveAndStart: (SequenceSpec) -> Unit
) {
    val palette = LocalDunePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val firstBlock = remember(initial) { initial?.blocks?.firstOrNull() }

    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var mode by remember(initial) {
        mutableStateOf(
            if (firstBlock is ManualRestBlock) EditorMode.MANUAL else EditorMode.AUTO
        )
    }

    // Auto interval parameters
    var workSec by remember(initial) {
        mutableIntStateOf(
            when (firstBlock) {
                is TimedLoopBlock -> firstBlock.steps.firstOrNull()?.workSec ?: 60
                is DescendingCircuitBlock -> firstBlock.roundDurationsSec.firstOrNull() ?: 60
                else -> 60
            }
        )
    }
    var restSec by remember(initial) {
        mutableIntStateOf(
            when (firstBlock) {
                is TimedLoopBlock -> firstBlock.steps.firstOrNull()?.restSec ?: 30
                else -> 30
            }
        )
    }
    var rounds by remember(initial) {
        mutableIntStateOf(
            when (firstBlock) {
                is TimedLoopBlock -> firstBlock.rounds.coerceAtLeast(1)
                else -> 10
            }
        )
    }

    // Optional steps / descending parameters
    var descending by remember(initial) {
        mutableStateOf(firstBlock is DescendingCircuitBlock)
    }
    var stepsExpanded by remember(initial) {
        mutableStateOf(
            firstBlock is DescendingCircuitBlock ||
                (firstBlock is TimedLoopBlock && firstBlock.steps.size > 1)
        )
    }
    var steps by remember(initial) {
        mutableStateOf(
            when (firstBlock) {
                is TimedLoopBlock -> firstBlock.steps.map {
                    EditableStep(it.id, it.name, it.cueNote, it.halfwayChime)
                }.ifEmpty {
                    listOf(EditableStep(newShortId("step"), "Move 1"))
                }
                is DescendingCircuitBlock -> firstBlock.steps.map {
                    EditableStep(it.id, it.name, it.cueNote, it.halfwayChime)
                }.ifEmpty {
                    listOf(EditableStep(newShortId("step"), "Move 1"))
                }
                else -> listOf(EditableStep(newShortId("step"), "Move 1"))
            }
        )
    }

    // Manual parameters
    var sets by remember(initial) {
        mutableIntStateOf(
            when (firstBlock) {
                is ManualRestBlock -> firstBlock.sets.coerceAtLeast(1)
                else -> 3
            }
        )
    }
    var manualRestSec by remember(initial) {
        mutableIntStateOf(
            when (firstBlock) {
                is ManualRestBlock -> firstBlock.restSec.coerceAtLeast(0)
                else -> 120
            }
        )
    }

    val descendingLadder = remember(firstBlock) {
        (firstBlock as? DescendingCircuitBlock)?.roundDurationsSec ?: DefaultDescendingLadder
    }
    val descendingTransitionSec = remember(firstBlock) {
        (firstBlock as? DescendingCircuitBlock)?.transitionSec ?: DefaultTransitionSec
    }
    val descendingHelpText = remember(descendingLadder, descendingTransitionSec) {
        val ladderText = descendingLadder.joinToString("s → ") + "s"
        "Shortens each round: $ladderText with ${descendingTransitionSec}s between moves"
    }

    fun generateDefaultName(): String = when (mode) {
        EditorMode.AUTO -> {
            if (descending) {
                "${descendingLadder.joinToString(" → ")}s"
            } else if (steps.size > 1) {
                if (restSec > 0) {
                    "${formatSecondsCompact(workSec)} / ${formatSecondsCompact(restSec)} · ${steps.size} moves"
                } else {
                    "${formatSecondsCompact(workSec)} · ${steps.size} moves"
                }
            } else {
                if (restSec > 0) {
                    "${formatSecondsCompact(workSec)} / ${formatSecondsCompact(restSec)}"
                } else {
                    "${formatSecondsCompact(workSec)} × $rounds"
                }
            }
        }
        EditorMode.MANUAL -> {
            val setWord = if (sets == 1) "set" else "sets"
            if (manualRestSec > 0) {
                "$sets $setWord · ${formatSecondsCompact(manualRestSec)}"
            } else {
                "$sets $setWord"
            }
        }
    }

    fun buildSequence(): SequenceSpec {
        val seqId = initial?.id ?: newShortId("timer")
        val resolvedName = name.trim().ifBlank { generateDefaultName() }
        val resolvedPrepSec = initial?.prepSec ?: if (mode == EditorMode.MANUAL) 0 else 5

        val primaryBlock: BlockSpec = when (mode) {
            EditorMode.AUTO -> {
                if (descending) {
                    val existing = firstBlock as? DescendingCircuitBlock
                    val cleanSteps = steps.mapIndexed { idx, s ->
                        StepSpec(
                            id = s.id,
                            name = s.name.trim().ifBlank { "Move ${idx + 1}" },
                            workSec = workSec.coerceAtLeast(5),
                            restSec = 0,
                            cueNote = s.cueNote,
                            halfwayChime = s.halfwayChime
                        )
                    }
                    DescendingCircuitBlock(
                        id = existing?.id ?: "${seqId}_blk",
                        title = resolvedName,
                        steps = cleanSteps,
                        roundDurationsSec = descendingLadder,
                        transitionSec = descendingTransitionSec
                    )
                } else if (steps.size > 1) {
                    val existing = firstBlock as? TimedLoopBlock
                    val cleanSteps = steps.mapIndexed { idx, s ->
                        StepSpec(
                            id = s.id,
                            name = s.name.trim().ifBlank { "Move ${idx + 1}" },
                            workSec = workSec.coerceAtLeast(5),
                            restSec = restSec.coerceAtLeast(0),
                            cueNote = s.cueNote,
                            halfwayChime = s.halfwayChime
                        )
                    }
                    TimedLoopBlock(
                        id = existing?.id ?: "${seqId}_blk",
                        title = resolvedName,
                        rounds = rounds.coerceAtLeast(1),
                        roundRestSec = existing?.roundRestSec ?: 0,
                        steps = cleanSteps
                    )
                } else {
                    val existing = firstBlock as? TimedLoopBlock
                    val existingSingleStep = if (existing != null && existing.steps.size == 1) {
                        existing.steps.first()
                    } else {
                        null
                    }
                    val editedSingle = steps.firstOrNull()
                    val stepName = when {
                        editedSingle != null &&
                            editedSingle.name.isNotBlank() &&
                            editedSingle.name.trim() != "Move 1" -> editedSingle.name.trim()
                        existingSingleStep != null -> existingSingleStep.name
                        else -> "Work"
                    }
                    TimedLoopBlock(
                        id = existing?.id ?: "${seqId}_blk",
                        title = resolvedName,
                        rounds = rounds.coerceAtLeast(1),
                        roundRestSec = existing?.roundRestSec ?: 0,
                        steps = listOf(
                            StepSpec(
                                id = existingSingleStep?.id ?: editedSingle?.id ?: "${seqId}_step",
                                name = stepName,
                                workSec = workSec.coerceAtLeast(5),
                                restSec = restSec.coerceAtLeast(0),
                                cueNote = existingSingleStep?.cueNote ?: editedSingle?.cueNote ?: "",
                                halfwayChime = existingSingleStep?.halfwayChime
                                    ?: editedSingle?.halfwayChime
                                    ?: false
                            )
                        )
                    )
                }
            }
            EditorMode.MANUAL -> {
                val existing = firstBlock as? ManualRestBlock
                ManualRestBlock(
                    id = existing?.id ?: "${seqId}_blk",
                    title = existing?.title ?: "Working Set",
                    sets = sets.coerceAtLeast(1),
                    restSec = manualRestSec.coerceAtLeast(0),
                    cueNote = existing?.cueNote ?: "Tap Done when finished"
                )
            }
        }

        val remainingBlocks = initial?.blocks?.drop(1).orEmpty()
        return SequenceSpec(
            id = seqId,
            name = resolvedName,
            section = initial?.section ?: SequenceSection.PRIMARY,
            pinnedToHome = initial?.pinnedToHome ?: true,
            prepSec = resolvedPrepSec,
            ttsEnabledByDefault = initial?.ttsEnabledByDefault ?: false,
            isBuiltIn = initial?.isBuiltIn ?: false,
            blocks = listOf(primaryBlock) + remainingBlocks
        )
    }

    val modeHelpCaption = when (mode) {
        EditorMode.AUTO -> "Runs hands-free. Every phase advances on its own."
        EditorMode.MANUAL -> "Self-paced work. Tap Done when finished and rest starts automatically."
    }

    val stepsSummary = when {
        descending -> "Descending"
        steps.size > 1 -> "${steps.size} moves"
        else -> "Optional"
    }

    val previewPrepSec = initial?.prepSec ?: 5
    val previewRoundRestSec = (firstBlock as? TimedLoopBlock)?.roundRestSec ?: 0
    val previewText = when (mode) {
        EditorMode.AUTO -> {
            val totalSec = estimateAutoDurationSec(
                prepSec = previewPrepSec,
                descending = descending,
                stepCount = steps.size.coerceAtLeast(1),
                workSec = workSec,
                restSec = restSec,
                rounds = rounds,
                roundRestSec = previewRoundRestSec,
                ladder = descendingLadder,
                transitionSec = descendingTransitionSec
            )
            val est = formatRoundedDuration(totalSec)
            when {
                descending -> {
                    val moveWord = if (steps.size == 1) "move" else "moves"
                    "${steps.size} $moveWord · ${descendingLadder.joinToString(" → ")}s (~$est)"
                }
                steps.size > 1 -> {
                    if (restSec > 0) {
                        "${steps.size} moves · ${formatSecondsCompact(workSec)} / ${formatSecondsCompact(restSec)} × $rounds (~$est)"
                    } else {
                        "${steps.size} moves · ${formatSecondsCompact(workSec)} × $rounds (~$est)"
                    }
                }
                else -> {
                    val roundWord = if (rounds == 1) "round" else "rounds"
                    if (restSec > 0) {
                        "${formatSecondsCompact(workSec)} work · ${formatSecondsCompact(restSec)} rest · $rounds $roundWord (~$est)"
                    } else {
                        "${formatSecondsCompact(workSec)} work · $rounds $roundWord (~$est)"
                    }
                }
            }
        }
        EditorMode.MANUAL -> {
            val setWord = if (sets == 1) "set" else "sets"
            if (manualRestSec > 0) {
                "Tap Done · ${formatSecondsCompact(manualRestSec)} rest · $sets $setWord"
            } else {
                "Tap Done · $sets $setWord"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetBackground,
        contentColor = palette.textPrimary,
        scrimColor = palette.scrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(palette.borderStrong)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 8.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // Minimal serif name input
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = AuraSerifFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Normal,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.3).sp,
                    color = palette.textPrimary
                ),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Timer name",
                                fontFamily = AuraSerifFamily,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Normal,
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                letterSpacing = (-0.3).sp,
                                color = palette.textMuted
                            )
                        }
                        inner()
                    }
                }
            )
            HorizontalDivider(color = palette.border)

            Spacer(Modifier.height(16.dp))

            // 2-tab underline mode bar (Auto | Manual)
            ModeUnderlineBar(
                selected = mode,
                onSelect = { mode = it }
            )

            Spacer(Modifier.height(12.dp))

            // 1-line contextual help caption
            Text(
                text = modeHelpCaption,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.textSecondary
            )

            Spacer(Modifier.height(8.dp))

            when (mode) {
                EditorMode.AUTO -> {
                    if (!descending) {
                        StepperRow(
                            label = "Work",
                            valueText = formatClockMMSS(workSec),
                            onDecrement = { workSec = stepDownDuration(workSec, minSec = 5) },
                            onIncrement = { workSec = stepUpDuration(workSec) }
                        )
                        HorizontalDivider(color = palette.border)
                        StepperRow(
                            label = "Rest",
                            valueText = formatClockMMSS(restSec),
                            onDecrement = { restSec = stepDownDuration(restSec, minSec = 0) },
                            onIncrement = { restSec = stepUpDuration(restSec) }
                        )
                        HorizontalDivider(color = palette.border)
                        StepperRow(
                            label = "Rounds",
                            valueText = "$rounds",
                            onDecrement = { rounds = (rounds - 1).coerceAtLeast(1) },
                            onIncrement = { rounds = (rounds + 1).coerceAtMost(99) }
                        )
                        HorizontalDivider(color = palette.border)
                    }

                    // Collapsible Steps / Descending disclosure row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { stepsExpanded = !stepsExpanded }
                            .padding(vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Steps",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Name individual moves or turn on a descending ladder.",
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = palette.textMuted
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stepsSummary,
                                fontSize = 13.sp,
                                color = palette.textSecondary
                            )
                            Icon(
                                imageVector = if (stepsExpanded) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = if (stepsExpanded) "Collapse steps" else "Expand steps",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = stepsExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = palette.border)

                            steps.forEachIndexed { index, step ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicTextField(
                                        value = step.name,
                                        onValueChange = { updatedName ->
                                            steps = steps.toMutableList().apply {
                                                set(index, step.copy(name = updatedName))
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = FontFamily.SansSerif,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = palette.textPrimary
                                        ),
                                        cursorBrush = SolidColor(palette.accent),
                                        modifier = Modifier.weight(1f),
                                        decorationBox = { inner ->
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                if (step.name.isEmpty()) {
                                                    Text(
                                                        text = "Move ${index + 1}",
                                                        fontSize = 15.sp,
                                                        color = palette.textMuted
                                                    )
                                                }
                                                inner()
                                            }
                                        }
                                    )
                                    if (steps.size > 1) {
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove step",
                                            tint = palette.textMuted,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    steps = steps.toMutableList().apply {
                                                        removeAt(index)
                                                    }
                                                }
                                        )
                                    }
                                }
                                HorizontalDivider(color = palette.border)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        steps = steps + EditableStep(
                                            id = newShortId("step"),
                                            name = "Move ${steps.size + 1}"
                                        )
                                    }
                                    .padding(vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Add step",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textSecondary
                                )
                            }

                            HorizontalDivider(color = palette.border)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Descending",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = palette.textPrimary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = descendingHelpText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp
                                        ).tabular(),
                                        color = palette.textMuted
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Switch(
                                    checked = descending,
                                    onCheckedChange = { descending = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onAccent,
                                        checkedTrackColor = palette.accent,
                                        checkedBorderColor = Color.Transparent,
                                        uncheckedThumbColor = palette.textSecondary,
                                        uncheckedTrackColor = palette.surfaceVariant,
                                        uncheckedBorderColor = palette.borderStrong
                                    )
                                )
                            }
                        }
                    }
                }

                EditorMode.MANUAL -> {
                    StepperRow(
                        label = "Sets",
                        valueText = "$sets",
                        onDecrement = { sets = (sets - 1).coerceAtLeast(1) },
                        onIncrement = { sets = (sets + 1).coerceAtMost(99) }
                    )
                    HorizontalDivider(color = palette.border)
                    StepperRow(
                        label = "Rest",
                        valueText = formatClockMMSS(manualRestSec),
                        onDecrement = { manualRestSec = stepDownDuration(manualRestSec, minSec = 0) },
                        onIncrement = { manualRestSec = stepUpDuration(manualRestSec) }
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Live plain-English preview line
            Text(
                text = previewText,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp).tabular(),
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            if (initial == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = { onSave(buildSequence()) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(50),
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.borderStrong)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Save",
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = palette.textPrimary
                            )
                        }
                    }

                    AuraPrimaryPillButton(
                        text = "Start",
                        onClick = { onSaveAndStart(buildSequence()) },
                        modifier = Modifier.weight(1f),
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    )
                }
            } else {
                AuraPrimaryPillButton(
                    text = "Save",
                    onClick = { onSave(buildSequence()) },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                )
            }
        }
    }
}

@Composable
private fun ModeUnderlineBar(
    selected: EditorMode,
    onSelect: (EditorMode) -> Unit
) {
    val palette = LocalDunePalette.current
    Box(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            thickness = 1.dp,
            color = palette.border
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            EditorMode.entries.forEach { tab ->
                val isSelected = tab == selected
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .clickable { onSelect(tab) }
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) palette.textPrimary else palette.textSecondary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (isSelected) palette.accent else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val palette = LocalDunePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StepperIconButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Decrease $label",
                onClick = onDecrement
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp
                ).tabular(),
                color = palette.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(64.dp)
            )
            StepperIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Increase $label",
                onClick = onIncrement
            )
        }
    }
}

@Composable
private fun StepperIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = LocalDunePalette.current
    Surface(
        onClick = onClick,
        modifier = Modifier.size(38.dp),
        shape = CircleShape,
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.borderStrong)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = palette.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun estimateAutoDurationSec(
    prepSec: Int,
    descending: Boolean,
    stepCount: Int,
    workSec: Int,
    restSec: Int,
    rounds: Int,
    roundRestSec: Int,
    ladder: List<Int>,
    transitionSec: Int
): Int {
    var totalSec = prepSec
    if (descending) {
        ladder.forEachIndexed { rIdx, dur ->
            for (sIdx in 0 until stepCount) {
                totalSec += dur
                val isVeryLast = rIdx == ladder.lastIndex && sIdx == stepCount - 1
                if (!isVeryLast) totalSec += transitionSec
            }
        }
    } else {
        for (r in 1..rounds) {
            for (sIdx in 0 until stepCount) {
                val isLastStep = sIdx == stepCount - 1
                totalSec += workSec
                if (isLastStep && r < rounds && roundRestSec > 0) {
                    totalSec += roundRestSec
                } else if (!(r == rounds && isLastStep)) {
                    totalSec += restSec
                }
            }
        }
    }
    return totalSec
}

private fun formatRoundedDuration(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    if (s < 60) return "${s}s"
    val totalMinutes = (s + 30) / 60
    return if (totalMinutes >= 60) {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        if (minutes == 0) "${hours}h" else "${hours}h ${minutes}m"
    } else {
        "${totalMinutes}m"
    }
}

private fun stepUpDuration(current: Int, maxSec: Int = 3600): Int {
    val step = when {
        current < 60 -> 5
        current < 300 -> 15
        else -> 60
    }
    return (current + step).coerceAtMost(maxSec)
}

private fun stepDownDuration(current: Int, minSec: Int): Int {
    val step = when {
        current <= 60 -> 5
        current <= 300 -> 15
        else -> 60
    }
    return (current - step).coerceAtLeast(minSec)
}

private fun formatClockMMSS(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
