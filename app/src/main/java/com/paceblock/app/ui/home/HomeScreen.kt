package com.paceblock.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paceblock.app.diagnostics.DiagnosticsRecorder
import com.paceblock.app.model.BlockSpec
import com.paceblock.app.model.DescendingCircuitBlock
import com.paceblock.app.model.ManualRestBlock
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.ThemeMode
import com.paceblock.app.model.TimedLoopBlock
import com.paceblock.app.model.VisualTheme
import com.paceblock.app.ui.aura.AuraCircleIconButton
import com.paceblock.app.ui.aura.AuraPrimaryPillButton
import com.paceblock.app.ui.diagnostics.DiagnosticsTab
import com.paceblock.app.ui.dune.AppearanceSheet
import com.paceblock.app.ui.dune.DuneBackground
import com.paceblock.app.ui.dune.DuneStage
import com.paceblock.app.ui.dune.DuneStarAddIcon
import com.paceblock.app.ui.dune.DuneTwoMoonsIcon
import com.paceblock.app.ui.theme.AuraSerifFamily
import com.paceblock.app.ui.theme.LocalDunePalette
import com.paceblock.app.ui.theme.formatSecondsCompact
import com.paceblock.app.ui.theme.tabular

private enum class HomeTab(val label: String) {
    TIMERS("Timers"),
    DIAGNOSTICS("Diagnostics")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    sequences: List<SequenceSpec>,
    visualTheme: VisualTheme,
    themeMode: ThemeMode,
    diagnosticsRecorder: DiagnosticsRecorder,
    onUpdateTheme: (VisualTheme) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onStartSequence: (SequenceSpec) -> Unit,
    onEditSequence: (SequenceSpec) -> Unit,
    onDuplicateSequence: (String) -> Unit,
    onResetBuiltIn: (String) -> Unit,
    onDeleteSequence: (String) -> Unit,
    onCreateNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    val isLight = palette.isLight

    var selectedTab by remember { mutableStateOf(HomeTab.TIMERS) }
    var selectedForActions by remember { mutableStateOf<SequenceSpec?>(null) }
    var pendingDelete by remember { mutableStateOf<SequenceSpec?>(null) }
    var showHowItWorks by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }

    DuneBackground(
        visualTheme = visualTheme,
        isLight = isLight,
        stage = DuneStage.HOME,
        progress = 0f,
        isPaused = false,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Minimal editorial header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "PaceBlock",
                    fontFamily = AuraSerifFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Normal,
                    fontSize = 38.sp,
                    lineHeight = 40.sp,
                    letterSpacing = (-0.5).sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AuraCircleIconButton(
                        contentDescription = "Appearance",
                        onClick = { showAppearanceSheet = true }
                    ) { tint ->
                        DuneTwoMoonsIcon(tint = tint)
                    }
                    AuraCircleIconButton(
                        contentDescription = "New timer",
                        onClick = onCreateNew
                    ) { tint ->
                        DuneStarAddIcon(tint = tint)
                    }
                }
            }

            // Quiet editorial 2-tab strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                HomeTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Column(
                        modifier = Modifier
                            .width(IntrinsicSize.Max)
                            .clickable { selectedTab = tab },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp,
                            color = if (selected) palette.textPrimary else palette.textMuted,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(if (selected) palette.accent else Color.Transparent)
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 22.dp),
                thickness = 1.dp,
                color = palette.border
            )

            if (selectedTab == HomeTab.DIAGNOSTICS) {
                DiagnosticsTab(
                    recorder = diagnosticsRecorder,
                    visualTheme = visualTheme,
                    themeMode = themeMode,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (sequences.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Tap + to create a timer",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        HowItWorksLink(
                            color = palette.textPrimary,
                            shadow = null,
                            onClick = { showHowItWorks = true }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp)
                ) {
                    itemsIndexed(
                        items = sequences,
                        key = { _, seq -> seq.id }
                    ) { index, seq ->
                        TimerRow(
                            sequence = seq,
                            showSpiceDot = index == 0,
                            onClick = { onStartSequence(seq) },
                            onLongClick = { selectedForActions = seq }
                        )
                        if (index < sequences.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 22.dp),
                                thickness = 1.dp,
                                color = palette.border
                            )
                        }
                    }

                    item(key = "footer_hint") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.sheetBackground.copy(alpha = 0.76f),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Tap to start · Hold to edit",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 12.sp,
                                            color = palette.homeFooterText
                                        ),
                                        textAlign = TextAlign.Center
                                    )
                                    HowItWorksLink(
                                        color = palette.homeFooterText,
                                        shadow = null,
                                        onClick = { showHowItWorks = true },
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAppearanceSheet) {
        AppearanceSheet(
            visualTheme = visualTheme,
            themeMode = themeMode,
            onSelectTheme = onUpdateTheme,
            onSelectMode = onUpdateThemeMode,
            onDismiss = { showAppearanceSheet = false }
        )
    }

    if (showHowItWorks) {
        HowItWorksSheet(onDismiss = { showHowItWorks = false })
    }

    selectedForActions?.let { seq ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedForActions = null },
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
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = seq.name,
                    fontFamily = AuraSerifFamily,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Normal,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    letterSpacing = (-0.3).sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp)
                )
                HorizontalDivider(color = palette.border)

                SheetActionRow(
                    label = "Edit",
                    subtitle = "Change name, timings, or steps",
                    onClick = {
                        selectedForActions = null
                        onEditSequence(seq)
                    }
                )
                SheetActionRow(
                    label = "Duplicate",
                    subtitle = "Make an editable copy",
                    onClick = {
                        selectedForActions = null
                        onDuplicateSequence(seq.id)
                    }
                )
                if (seq.isBuiltIn) {
                    SheetActionRow(
                        label = "Reset to default",
                        subtitle = "Restore original built-in timings",
                        onClick = {
                            selectedForActions = null
                            onResetBuiltIn(seq.id)
                        }
                    )
                }
                HorizontalDivider(color = palette.border)
                SheetActionRow(
                    label = "Delete",
                    subtitle = "Remove this timer permanently",
                    color = palette.danger,
                    onClick = {
                        selectedForActions = null
                        pendingDelete = seq
                    }
                )
            }
        }
    }

    pendingDelete?.let { seq ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete timer?") },
            text = { Text("\"${seq.name}\" will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSequence(seq.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = palette.danger
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDelete = null },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = palette.textSecondary
                    )
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HowItWorksLink(
    color: Color,
    shadow: Shadow?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = "How PaceBlock works",
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.sp,
            color = color,
            textDecoration = TextDecoration.Underline,
            shadow = shadow
        ),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HowItWorksSheet(
    onDismiss: () -> Unit
) {
    val palette = LocalDunePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "How PaceBlock works",
                fontFamily = AuraSerifFamily,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Normal,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.3).sp,
                color = palette.textPrimary,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
            )
            HorizontalDivider(color = palette.border)

            HelpItem(
                title = "Start & Edit",
                body = "Tap any timer to start right away. Hold a row to edit, duplicate, reset, or delete."
            )
            HorizontalDivider(color = palette.border)
            HelpItem(
                title = "Auto vs. Manual",
                body = "Auto runs hands-free from start to finish. Manual waits for you to tap Done, then runs your rest automatically."
            )
            HorizontalDivider(color = palette.border)
            HelpItem(
                title = "While Running",
                body = "Tap the clock to pause. Swipe left to skip, right to go back. Tap the moons icon for sound, voice, screen awake, and world."
            )
            HorizontalDivider(color = palette.border)
            HelpItem(
                title = "Stays Out of Your Way",
                body = "Beeps play over your music without pausing it. Keeps running if you lock your phone or switch apps."
            )

            Spacer(Modifier.height(24.dp))
            AuraPrimaryPillButton(
                text = "Got it",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                containerColor = palette.accent,
                contentColor = palette.onAccent
            )
        }
    }
}

@Composable
private fun HelpItem(
    title: String,
    body: String
) {
    val palette = LocalDunePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 15.dp)
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = palette.textSecondary
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimerRow(
    sequence: SequenceSpec,
    showSpiceDot: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalDunePalette.current
    val specLine = remember(sequence) { formatSequenceSpecLine(sequence) }
    val durationLabel = remember(sequence) { formatSequenceDurationShort(sequence) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showSpiceDot) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(palette.spiceDot)
                    )
                }
                Text(
                    text = sequence.name,
                    fontSize = 18.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.25).sp,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = specLine,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp).tabular(),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = durationLabel,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            ).tabular(),
            color = palette.textMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun SheetActionRow(
    label: String,
    subtitle: String,
    color: Color = LocalDunePalette.current.textPrimary,
    onClick: () -> Unit
) {
    val palette = LocalDunePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = color
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontSize = 13.sp,
            color = palette.textMuted
        )
    }
}

private fun formatSequenceSpecLine(sequence: SequenceSpec): String {
    val blocks = sequence.blocks
    if (blocks.isEmpty()) return "Empty"
    if (blocks.size == 1) return formatBlockSpecLine(blocks.first())
    return if (blocks.any { it is ManualRestBlock }) {
        "${blocks.size} blocks · Self-paced"
    } else {
        "${blocks.size} blocks"
    }
}

private fun formatBlockSpecLine(block: BlockSpec): String = when (block) {
    is TimedLoopBlock -> {
        val steps = block.steps
        if (steps.isEmpty()) {
            val roundWord = if (block.rounds == 1) "round" else "rounds"
            "${block.rounds} $roundWord"
        } else if (steps.size == 1) {
            val s = steps.first()
            if (s.restSec > 0) {
                "${formatSecondsCompact(s.workSec)} work · ${formatSecondsCompact(s.restSec)} rest × ${block.rounds}"
            } else {
                "${formatSecondsCompact(s.workSec)} work × ${block.rounds}"
            }
        } else {
            val first = steps.first()
            val uniform = steps.all { it.workSec == first.workSec && it.restSec == first.restSec }
            if (uniform) {
                if (first.restSec > 0) {
                    "${formatSecondsCompact(first.workSec)} work · ${formatSecondsCompact(first.restSec)} rest · ${steps.size} moves × ${block.rounds}"
                } else {
                    "${formatSecondsCompact(first.workSec)} work · ${steps.size} moves × ${block.rounds}"
                }
            } else {
                "${steps.size} moves × ${block.rounds}"
            }
        }
    }
    is DescendingCircuitBlock -> {
        val ladder = if (block.roundDurationsSec.isEmpty()) {
            "Descending"
        } else {
            "${block.roundDurationsSec.joinToString(" → ")}s"
        }
        val moveWord = if (block.steps.size == 1) "move" else "moves"
        "$ladder · ${block.steps.size} $moveWord"
    }
    is ManualRestBlock -> {
        if (block.restSec > 0) {
            "Self-paced · ${formatSecondsCompact(block.restSec)} rest × ${block.sets}"
        } else {
            "Self-paced × ${block.sets}"
        }
    }
}

private fun formatSequenceDurationShort(sequence: SequenceSpec): String {
    if (sequence.blocks.any { it is ManualRestBlock }) return "Manual"
    var totalSec = sequence.prepSec
    sequence.blocks.forEachIndexed { bIdx, block ->
        val isLastBlock = bIdx == sequence.blocks.lastIndex
        when (block) {
            is TimedLoopBlock -> {
                for (r in 1..block.rounds) {
                    block.steps.forEachIndexed { sIdx, step ->
                        val isLastStep = sIdx == block.steps.lastIndex
                        totalSec += step.workSec
                        if (isLastStep && r < block.rounds && block.roundRestSec > 0) {
                            totalSec += block.roundRestSec
                        } else if (!(isLastBlock && r == block.rounds && isLastStep)) {
                            totalSec += step.restSec
                        }
                    }
                }
            }
            is DescendingCircuitBlock -> {
                block.roundDurationsSec.forEachIndexed { rIdx, dur ->
                    block.steps.forEachIndexed { sIdx, _ ->
                        totalSec += dur
                        val isVeryLast = rIdx == block.roundDurationsSec.lastIndex &&
                            sIdx == block.steps.lastIndex
                        if (!isVeryLast) totalSec += block.transitionSec
                    }
                }
            }
            is ManualRestBlock -> Unit
        }
    }
    return formatRoundedDuration(totalSec)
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
