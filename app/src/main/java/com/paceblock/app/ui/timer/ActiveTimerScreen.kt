package com.paceblock.app.ui.timer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paceblock.app.model.PhaseKind
import com.paceblock.app.model.ThemeMode
import com.paceblock.app.model.TimerSessionState
import com.paceblock.app.model.TimerStatus
import com.paceblock.app.model.VisualTheme
import com.paceblock.app.ui.aura.AuraCircleIconButton
import com.paceblock.app.ui.aura.AuraHairlineProgressBar
import com.paceblock.app.ui.aura.AuraPrimaryPillButton
import com.paceblock.app.ui.dune.AppearanceSheet
import com.paceblock.app.ui.dune.DuneBackground
import com.paceblock.app.ui.dune.DuneCloseIcon
import com.paceblock.app.ui.dune.DuneStage
import com.paceblock.app.ui.dune.DuneTwoMoonsIcon
import com.paceblock.app.ui.theme.AuraSerifFamily
import com.paceblock.app.ui.theme.LocalDunePalette
import com.paceblock.app.ui.theme.formatCountdown
import com.paceblock.app.ui.theme.formatDuration
import com.paceblock.app.ui.theme.tabular
import kotlin.math.roundToInt

@Composable
fun ActiveTimerScreen(
    state: TimerSessionState,
    visualTheme: VisualTheme,
    themeMode: ThemeMode,
    onUpdateTheme: (VisualTheme) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    muted: Boolean,
    ttsEnabled: Boolean,
    keepScreenOn: Boolean,
    onTogglePause: () -> Unit,
    onCompleteManual: () -> Unit,
    onNudgeRest: (Int) -> Unit,
    onSkip: () -> Unit,
    onPrevious: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    var showExitConfirm by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    val isActive = state.status == TimerStatus.RUNNING || state.status == TimerStatus.PAUSED

    val context = LocalContext.current
    DisposableEffect(context, keepScreenOn, state.status) {
        val window = context.findActivity()?.window
        if (window != null && keepScreenOn && isActive) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler(enabled = isActive) {
        showExitConfirm = true
    }

    if (state.status == TimerStatus.COMPLETED) {
        SessionCompleteScreen(
            state = state,
            visualTheme = visualTheme,
            onDone = onExit,
            modifier = modifier
        )
        return
    }

    val phase = state.currentPhase
    val kind = phase?.kind ?: PhaseKind.WORK
    val mappedStage = when (kind) {
        PhaseKind.REST -> DuneStage.REST
        PhaseKind.MANUAL_WORK -> DuneStage.MANUAL
        else -> DuneStage.WORK
    }
    val phaseDuration = phase?.durationMs
    val isHalfwayPulse = phase?.halfwayChime == true &&
        state.halfwayFired &&
        phaseDuration != null &&
        state.elapsedInPhaseMs < (phaseDuration / 2L + 2200L)

    var surgeCount by remember { mutableIntStateOf(0) }
    var surgeInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(state.currentIndex) {
        if (surgeInitialized) {
            surgeCount++
        } else {
            surgeInitialized = true
        }
    }
    LaunchedEffect(isHalfwayPulse) {
        if (isHalfwayPulse) {
            surgeCount++
        }
    }

    val targetProgressColor = if (isHalfwayPulse) palette.spiceDot else palette.progressActive
    val progressColor by animateColorAsState(
        targetValue = targetProgressColor,
        animationSpec = tween(300),
        label = "progressColor"
    )

    val phaseProgress = remember(phaseDuration, kind, state.elapsedInPhaseMs, state.remainingMs) {
        when {
            phaseDuration != null && phaseDuration > 0L ->
                (state.elapsedInPhaseMs.toFloat() / phaseDuration.toFloat()).coerceIn(0f, 1f)
            kind == PhaseKind.MANUAL_WORK -> 0.18f
            state.remainingMs == 0L -> 1f
            else -> 0f
        }
    }

    val isPaused = state.status == TimerStatus.PAUSED
    val isTimedActive = kind != PhaseKind.REST && kind != PhaseKind.MANUAL_WORK
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val quietLine = remember(state.status, kind, phase, state.currentIndex, state.phases.size) {
        val nextTitle = phase?.nextTitle
        val cueNote = phase?.cueNote
        when {
            state.status == TimerStatus.PAUSED -> "Paused"
            (kind == PhaseKind.REST || kind == PhaseKind.PREP || kind == PhaseKind.TRANSITION) &&
                !nextTitle.isNullOrBlank() -> "Next · $nextTitle"
            !cueNote.isNullOrBlank() -> cueNote
            state.phases.isNotEmpty() -> "${state.currentIndex + 1} / ${state.phases.size}"
            else -> ""
        }
    }

    val swipeThresholdPx = with(LocalDensity.current) { 80.dp.toPx() }
    val currentOnSkip by rememberUpdatedState(onSkip)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnTogglePause by rememberUpdatedState(onTogglePause)
    val currentSwipeThreshold by rememberUpdatedState(swipeThresholdPx)

    DuneBackground(
        visualTheme = visualTheme,
        isLight = palette.isLight,
        stage = mappedStage,
        progress = phaseProgress,
        isPaused = isPaused,
        surgeTrigger = surgeCount,
        modifier = modifier.fillMaxSize()
    ) {
        if (!isLandscape) {
            val isGiediPortrait = visualTheme == VisualTheme.GIEDI_PRIME
            val centerYFraction = if (isGiediPortrait) 0.505f else 0.31f

            // Full-bleed swipe surface aligned to the exact GLSL shader viewport
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onDragCancel = { totalDrag = 0f },
                            onDragEnd = {
                                val threshold = currentSwipeThreshold
                                when {
                                    totalDrag <= -threshold -> currentOnSkip()
                                    totalDrag >= threshold -> currentOnPrevious()
                                }
                                totalDrag = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                totalDrag += dragAmount
                            }
                        )
                    }
            ) {
                Layout(
                    modifier = Modifier.fillMaxSize(),
                    content = {
                        TimerCenterpiece(
                            title = phase?.title ?: state.sequenceName,
                            kind = kind,
                            remainingMs = state.remainingMs,
                            elapsedInPhaseMs = state.elapsedInPhaseMs,
                            isPaused = isPaused,
                            quietLine = quietLine,
                            landscape = false,
                            giediPitConstrained = isGiediPortrait,
                            onTapDigits = currentOnTogglePause,
                            modifier = if (isGiediPortrait) {
                                Modifier.fillMaxWidth(0.56f)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                            }
                        )
                    }
                ) { measurables, constraints ->
                    val placeable = measurables.first().measure(
                        constraints.copy(minWidth = 0, minHeight = 0)
                    )
                    val x = (constraints.maxWidth - placeable.width) / 2
                    val y = (constraints.maxHeight * centerYFraction - placeable.height / 2f)
                        .roundToInt()
                        .coerceIn(0, (constraints.maxHeight - placeable.height).coerceAtLeast(0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.placeRelative(x, y)
                    }
                }
            }

            // System-bar-inset top bar and bottom controls
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                AuraHairlineProgressBar(
                    totalSegments = state.phases.size,
                    currentIndex = state.currentIndex,
                    currentProgress = phaseProgress,
                    activeColor = progressColor
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraCircleIconButton(
                        contentDescription = "Exit",
                        onClick = { showExitConfirm = true }
                    ) { tint ->
                        DuneCloseIcon(tint = tint)
                    }
                    AuraCircleIconButton(
                        contentDescription = "Options",
                        onClick = { showOptionsSheet = true }
                    ) { tint ->
                        DuneTwoMoonsIcon(tint = tint)
                    }
                }

                Spacer(Modifier.weight(1f))

                TimerControlRow(
                    kind = kind,
                    isPaused = isPaused,
                    onTogglePause = onTogglePause,
                    onCompleteManual = onCompleteManual,
                    onNudgeRest = onNudgeRest,
                    landscape = false
                )

                Spacer(Modifier.height(6.dp))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            ) {
                AuraHairlineProgressBar(
                    totalSegments = state.phases.size,
                    currentIndex = state.currentIndex,
                    currentProgress = phaseProgress,
                    activeColor = progressColor
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuraCircleIconButton(
                        contentDescription = "Exit",
                        onClick = { showExitConfirm = true }
                    ) { tint ->
                        DuneCloseIcon(tint = tint)
                    }
                    AuraCircleIconButton(
                        contentDescription = "Options",
                        onClick = { showOptionsSheet = true }
                    ) { tint ->
                        DuneTwoMoonsIcon(tint = tint)
                    }
                }

                if (isTimedActive && !isPaused) {
                    TimerCenterpiece(
                        title = phase?.title ?: state.sequenceName,
                        kind = kind,
                        remainingMs = state.remainingMs,
                        elapsedInPhaseMs = state.elapsedInPhaseMs,
                        isPaused = false,
                        quietLine = quietLine,
                        landscape = true,
                        giediPitConstrained = false,
                        onTapDigits = currentOnTogglePause,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .pointerInput(Unit) {
                                var totalDrag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onDragCancel = { totalDrag = 0f },
                                    onDragEnd = {
                                        val threshold = currentSwipeThreshold
                                        when {
                                            totalDrag <= -threshold -> currentOnSkip()
                                            totalDrag >= threshold -> currentOnPrevious()
                                        }
                                        totalDrag = 0f
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        totalDrag += dragAmount
                                    }
                                )
                            }
                    )

                    Spacer(Modifier.height(6.dp))

                    TimerHintLine(
                        text = "Tap clock to pause · Swipe to skip",
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimerCenterpiece(
                            title = phase?.title ?: state.sequenceName,
                            kind = kind,
                            remainingMs = state.remainingMs,
                            elapsedInPhaseMs = state.elapsedInPhaseMs,
                            isPaused = isPaused,
                            quietLine = quietLine,
                            landscape = true,
                            giediPitConstrained = false,
                            onTapDigits = currentOnTogglePause,
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxHeight()
                                .pointerInput(Unit) {
                                    var totalDrag = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { totalDrag = 0f },
                                        onDragCancel = { totalDrag = 0f },
                                        onDragEnd = {
                                            val threshold = currentSwipeThreshold
                                            when {
                                                totalDrag <= -threshold -> currentOnSkip()
                                                totalDrag >= threshold -> currentOnPrevious()
                                            }
                                            totalDrag = 0f
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            totalDrag += dragAmount
                                        }
                                    )
                                }
                        )

                        Box(
                            modifier = Modifier
                                .weight(0.44f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            TimerControlRow(
                                kind = kind,
                                isPaused = isPaused,
                                onTogglePause = onTogglePause,
                                onCompleteManual = onCompleteManual,
                                onNudgeRest = onNudgeRest,
                                landscape = true
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOptionsSheet) {
        TimerOptionsSheet(
            muted = muted,
            ttsEnabled = ttsEnabled,
            keepScreenOn = keepScreenOn,
            onDismiss = { showOptionsSheet = false },
            onPrevious = {
                showOptionsSheet = false
                onPrevious()
            },
            onSkip = {
                showOptionsSheet = false
                onSkip()
            },
            onOpenAppearance = {
                showOptionsSheet = false
                showAppearanceSheet = true
            },
            onToggleMute = onToggleMute,
            onToggleTts = onToggleTts,
            onToggleKeepScreenOn = onToggleKeepScreenOn
        )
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

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("End timer?") },
            text = { Text("Your progress in \"${state.sequenceName}\" will stop.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitConfirm = false
                        onExit()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = palette.danger
                    )
                ) {
                    Text("End")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExitConfirm = false },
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
private fun TimerCenterpiece(
    title: String,
    kind: PhaseKind,
    remainingMs: Long,
    elapsedInPhaseMs: Long,
    isPaused: Boolean,
    quietLine: String,
    landscape: Boolean,
    giediPitConstrained: Boolean,
    onTapDigits: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    val isManual = kind == PhaseKind.MANUAL_WORK
    val digitsText = if (isManual) formatDuration(elapsedInPhaseMs) else formatCountdown(remainingMs)
    val baseDigitColor = palette.timerCenterText
    val digitColor = if (isPaused) baseDigitColor.copy(alpha = 0.48f) else baseDigitColor
    val maxFontSp = when {
        giediPitConstrained -> 68f
        landscape -> 132f
        else -> 104f
    }
    val minFontSp = if (giediPitConstrained) 36f else 48f
    val titleSizeSp = when {
        giediPitConstrained -> 26.sp
        landscape -> 34.sp
        else -> 36.sp
    }
    val titleLineHeightSp = when {
        giediPitConstrained -> 28.sp
        landscape -> 36.sp
        else -> 38.sp
    }
    val noteSizeSp = if (giediPitConstrained) 12.sp else 14.sp
    val noteLineHeightSp = if (giediPitConstrained) 16.sp else 20.sp
    val vSpacing = when {
        giediPitConstrained -> 6.dp
        landscape -> 8.dp
        else -> 10.dp
    }

    Column(
        modifier = modifier
            .semantics {
                contentDescription = if (isPaused) "Resume" else "Pause"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapDigits
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = AuraSerifFamily,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Normal,
                fontSize = titleSizeSp,
                lineHeight = titleLineHeightSp,
                letterSpacing = 0.sp
            ),
            color = palette.timerCenterText,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(Modifier.height(vSpacing))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            contentAlignment = Alignment.Center
        ) {
            val emWidth = digitsText
                .sumOf { ch -> if (ch == ':') 0.28 else 0.58 }
                .toFloat()
                .coerceAtLeast(1.9f)
            val widthRatio = if (giediPitConstrained) 0.90f else 0.96f
            val widthBoundSp = (maxWidth.value * widthRatio) / emWidth
            val heightBoundSp = if (maxHeight.value.isFinite() && maxHeight.value > 0f) {
                maxHeight.value * 0.92f
            } else {
                maxFontSp
            }
            val computedSp = minOf(widthBoundSp, heightBoundSp, maxFontSp).coerceAtLeast(minFontSp)

            Text(
                text = digitsText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = computedSp.sp,
                    lineHeight = (computedSp * 1.02f).sp,
                    letterSpacing = (-computedSp * 0.025f).sp
                ).tabular(),
                color = digitColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(Modifier.height(vSpacing))

        Text(
            text = quietLine,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = noteSizeSp,
                lineHeight = noteLineHeightSp,
                fontWeight = FontWeight.Normal
            ).tabular(),
            color = palette.timerCenterMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

@Composable
private fun TimerControlRow(
    kind: PhaseKind,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onCompleteManual: () -> Unit,
    onNudgeRest: (Int) -> Unit,
    landscape: Boolean
) {
    val palette = LocalDunePalette.current
    when (kind) {
        PhaseKind.MANUAL_WORK -> {
            val height: Dp = if (landscape) 88.dp else 112.dp
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    onClick = onCompleteManual,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .semantics { contentDescription = "Done" },
                    shape = RoundedCornerShape(22.dp),
                    color = palette.accent,
                    contentColor = palette.onAccent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 28.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = palette.onAccent,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(if (landscape) 8.dp else 10.dp))
                TimerHintLine(
                    text = "Tap when set is finished · rest starts automatically",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        PhaseKind.REST -> {
            if (isPaused) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RestNudgePill(
                        text = "−15s",
                        contentDescription = "Subtract 15 seconds",
                        onClick = { onNudgeRest(-15) }
                    )
                    AuraPrimaryPillButton(
                        text = "Resume",
                        onClick = onTogglePause,
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { this.contentDescription = "Resume" }
                    )
                    RestNudgePill(
                        text = "+15s",
                        contentDescription = "Add 15 seconds",
                        onClick = { onNudgeRest(15) }
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RestNudgePill(
                            text = "−15s",
                            contentDescription = "Subtract 15 seconds",
                            onClick = { onNudgeRest(-15) }
                        )
                        RestNudgePill(
                            text = "+15s",
                            contentDescription = "Add 15 seconds",
                            onClick = { onNudgeRest(15) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    TimerHintLine(
                        text = "Tap clock to pause · Swipe to skip",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        else -> {
            if (isPaused) {
                AuraPrimaryPillButton(
                    text = "Resume",
                    onClick = onTogglePause,
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { this.contentDescription = "Resume" }
                )
            } else {
                TimerHintLine(
                    text = "Tap clock to pause · Swipe to skip",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun TimerHintLine(
    text: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    val shadowColor = if (palette.visualTheme == VisualTheme.GIEDI_PRIME && palette.isLight) {
        Color.White.copy(alpha = 0.55f)
    } else {
        Color.Black.copy(alpha = 0.48f)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Normal,
            shadow = Shadow(
                color = shadowColor,
                offset = Offset(0f, 1f),
                blurRadius = 6f
            )
        ),
        color = palette.timerFooterText,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 8.dp)
    )
}

@Composable
private fun RestNudgePill(
    text: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    val palette = LocalDunePalette.current
    val pillContainer = when {
        palette.visualTheme == VisualTheme.DESERT_HORIZON && palette.isLight ->
            palette.accent.copy(alpha = 0.56f)
        palette.visualTheme == VisualTheme.GIEDI_PRIME && palette.isLight ->
            palette.sheetBackground.copy(alpha = 0.72f)
        else ->
            palette.surfaceElevated.copy(alpha = 0.72f)
    }
    val pillBorder = if (palette.visualTheme == VisualTheme.DESERT_HORIZON && palette.isLight) {
        palette.timerFooterText.copy(alpha = 0.34f)
    } else {
        palette.borderStrong
    }
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(52.dp)
            .widthIn(min = 76.dp)
            .semantics { this.contentDescription = contentDescription },
        shape = RoundedCornerShape(50),
        color = pillContainer,
        border = BorderStroke(1.dp, pillBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ).tabular(),
                color = palette.timerFooterText,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerOptionsSheet(
    muted: Boolean,
    ttsEnabled: Boolean,
    keepScreenOn: Boolean,
    onDismiss: () -> Unit,
    onPrevious: () -> Unit,
    onSkip: () -> Unit,
    onOpenAppearance: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleKeepScreenOn: () -> Unit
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
                .padding(bottom = 20.dp)
        ) {
            SheetActionRow(
                label = "Previous",
                subtitle = "Restart step or step back one",
                onClick = onPrevious
            )
            SheetActionRow(
                label = "Skip",
                subtitle = "Jump to the next phase now",
                onClick = onSkip
            )
            SheetActionRow(
                label = "Appearance",
                subtitle = "Switch world or light/dark mode",
                onClick = onOpenAppearance
            )

            HorizontalDivider(
                color = palette.border,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            SheetToggleRow(
                label = "Sound",
                subtitle = "Beeps and chimes over your music",
                checked = !muted,
                onToggle = onToggleMute
            )
            SheetToggleRow(
                label = "Voice",
                subtitle = "Speaks Go, Rest, and step names",
                checked = ttsEnabled,
                onToggle = onToggleTts
            )
            SheetToggleRow(
                label = "Keep screen on",
                subtitle = "Prevents display sleep while running",
                checked = keepScreenOn,
                onToggle = onToggleKeepScreenOn
            )

            HorizontalDivider(
                color = palette.border,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
            )

            Text(
                text = "Tap clock to pause · Swipe left to skip · Swipe right to go back",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    label: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalDunePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp
            ),
            color = palette.textPrimary,
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp
            ),
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SheetToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalDunePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp
                ),
                color = palette.textPrimary,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                ),
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                checkedBorderColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceVariant,
                uncheckedBorderColor = palette.borderStrong
            )
        )
    }
}

@Composable
private fun SessionCompleteScreen(
    state: TimerSessionState,
    visualTheme: VisualTheme,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    val totalText = formatDuration(state.totalElapsedMs)

    DuneBackground(
        visualTheme = visualTheme,
        isLight = palette.isLight,
        stage = DuneStage.HOME,
        progress = 1f,
        isPaused = false,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Complete",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = AuraSerifFamily,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Normal,
                        fontSize = 54.sp,
                        lineHeight = 56.sp,
                        letterSpacing = 0.sp
                    ),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = state.sequenceName,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(28.dp))

                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val emWidth = totalText
                        .sumOf { ch -> if (ch == ':') 0.28 else 0.58 }
                        .toFloat()
                        .coerceAtLeast(1.9f)
                    val widthBoundSp = (maxWidth.value * 0.94f) / emWidth
                    val fontSizeSp = minOf(widthBoundSp, 76f).coerceAtLeast(44f)

                    Text(
                        text = totalText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.04f).sp,
                            letterSpacing = (-2).sp
                        ).tabular(),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AuraPrimaryPillButton(
                text = "Done",
                onClick = onDone,
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
