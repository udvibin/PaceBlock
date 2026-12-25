package com.paceblock.app.ui.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceblock.app.diagnostics.DeviceSnapshot
import com.paceblock.app.diagnostics.DiagnosticCategory
import com.paceblock.app.diagnostics.DiagnosticEvent
import com.paceblock.app.diagnostics.DiagnosticLevel
import com.paceblock.app.diagnostics.DiagnosticsRecorder
import com.paceblock.app.diagnostics.SessionSummaryRecord
import com.paceblock.app.model.ThemeMode
import com.paceblock.app.model.VisualTheme
import com.paceblock.app.ui.aura.EditorialLabel
import com.paceblock.app.ui.theme.LocalDunePalette
import com.paceblock.app.ui.theme.formatDuration
import com.paceblock.app.ui.theme.tabular
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DiagnosticFilter(val label: String) {
    ALL("All"),
    TIMER("Timer"),
    PERF("Perf"),
    AUDIO("Audio"),
    SERVICE("Service"),
    ERRORS("Errors");

    fun matches(event: DiagnosticEvent): Boolean = when (this) {
        ALL -> true
        TIMER -> event.category == DiagnosticCategory.TIMER ||
            event.category == DiagnosticCategory.SESSION
        PERF -> event.category == DiagnosticCategory.PERF ||
            event.category == DiagnosticCategory.SHADER
        AUDIO -> event.category == DiagnosticCategory.AUDIO
        SERVICE -> event.category == DiagnosticCategory.SERVICE ||
            event.category == DiagnosticCategory.LIFECYCLE
        ERRORS -> event.level == DiagnosticLevel.WARN ||
            event.level == DiagnosticLevel.ERROR
    }
}

@Composable
fun DiagnosticsTab(
    recorder: DiagnosticsRecorder,
    visualTheme: VisualTheme,
    themeMode: ThemeMode,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    val context = LocalContext.current

    val events by recorder.events.collectAsStateWithLifecycle()
    val sessions by recorder.sessions.collectAsStateWithLifecycle()
    val live by recorder.liveMetrics.collectAsStateWithLifecycle()

    var snapshot by remember(recorder) { mutableStateOf(recorder.captureDeviceSnapshot()) }
    LaunchedEffect(recorder) {
        while (true) {
            delay(3_000L)
            snapshot = recorder.captureDeviceSnapshot()
        }
    }

    var selectedFilter by remember { mutableStateOf(DiagnosticFilter.ALL) }
    var copied by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2_000L)
            copied = false
        }
    }

    val filteredEvents = remember(events, selectedFilter) {
        if (selectedFilter == DiagnosticFilter.ALL) {
            events
        } else {
            events.filter(selectedFilter::matches)
        }
    }
    val recentSessions = remember(sessions) { sessions.take(5) }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    val cardColor = palette.surface.copy(alpha = 0.80f)
    val cardBorder = remember(palette.border) { BorderStroke(1.dp, palette.border) }
    val batteryStatus = when {
        snapshot.isCharging && snapshot.isPowerSave -> "Charging · Saver"
        snapshot.isCharging -> "Charging"
        snapshot.isPowerSave -> "Saver"
        else -> "Normal"
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Telemetry Grid (2 columns × 3 rows)
        item(key = "telemetry_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCard(
                        label = "FPS",
                        value = "${live.fps} fps",
                        detail = "${live.jankFrameCount} jank",
                        cardColor = cardColor,
                        border = cardBorder,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCard(
                        label = "SHADER",
                        value = live.shaderMode,
                        detail = if (snapshot.agslSupported) "AGSL supported" else "Canvas fallback",
                        cardColor = cardColor,
                        border = cardBorder,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCard(
                        label = "TICK DRIFT",
                        value = "max ${live.maxTickDriftMs}ms",
                        detail = "last ${live.lastTickDriftMs}ms",
                        cardColor = cardColor,
                        border = cardBorder,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCard(
                        label = "BATTERY",
                        value = "${snapshot.batteryPct}%",
                        detail = batteryStatus,
                        cardColor = cardColor,
                        border = cardBorder,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryCard(
                        label = "MEMORY",
                        value = "${snapshot.heapUsedMb}/${snapshot.heapMaxMb} MB",
                        detail = "Heap used",
                        cardColor = cardColor,
                        border = cardBorder,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryCard(
                        label = "RECORDED",
                        value = "${events.size} events",
                        detail = "${sessions.size} runs",
                        cardColor = cardColor,
                        border = cardBorder,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Concise Device Metadata Line
        item(key = "device_line") {
            DeviceLineCard(
                snapshot = snapshot,
                cardColor = cardColor,
                border = cardBorder
            )
        }

        // 3. Action Strip (Copy JSON | Share | Clear)
        item(key = "action_strip") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPillButton(
                    label = if (copied) "Copied" else "Copy JSON",
                    containerColor = if (copied) palette.accent else cardColor,
                    contentColor = if (copied) palette.onAccent else palette.textPrimary,
                    border = if (copied) null else cardBorder,
                    onClick = {
                        val json = recorder.buildExportJson(visualTheme.name, themeMode.name)
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("PaceBlock Diagnostics", json)
                        )
                        copied = true
                    },
                    modifier = Modifier.weight(1f)
                )
                ActionPillButton(
                    label = "Share",
                    containerColor = cardColor,
                    contentColor = palette.textPrimary,
                    border = cardBorder,
                    onClick = {
                        val json = recorder.buildExportJson(visualTheme.name, themeMode.name)
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "PaceBlock Diagnostics")
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        val chooser = Intent.createChooser(sendIntent, "Share diagnostics")
                        runCatching { context.startActivity(chooser) }
                    },
                    modifier = Modifier.weight(1f)
                )
                ActionPillButton(
                    label = "Clear",
                    containerColor = cardColor,
                    contentColor = palette.danger,
                    border = cardBorder,
                    onClick = { showClearDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Filter Chips
        item(key = "filter_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiagnosticFilter.entries.forEach { filter ->
                    val selected = filter == selectedFilter
                    Surface(
                        onClick = { selectedFilter = filter },
                        shape = RoundedCornerShape(50),
                        color = if (selected) palette.accent else cardColor,
                        contentColor = if (selected) palette.onAccent else palette.textSecondary,
                        border = if (selected) null else cardBorder
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            letterSpacing = 0.2.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // 5. Recent Runs (up to 5 newest)
        if (recentSessions.isNotEmpty()) {
            item(key = "recent_runs_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditorialLabel(
                        text = "RECENT RUNS",
                        color = palette.textMuted,
                        modifier = Modifier.padding(start = 2.dp, top = 4.dp)
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = cardColor,
                        border = cardBorder
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            recentSessions.forEachIndexed { index, record ->
                                SessionSummaryRow(record = record)
                                if (index < recentSessions.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        thickness = 1.dp,
                                        color = palette.border
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Event Log
        item(key = "event_log_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorialLabel(
                    text = "EVENT LOG",
                    color = palette.textMuted
                )
                Text(
                    text = "${filteredEvents.size}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = palette.textMuted
                )
            }
        }

        if (filteredEvents.isEmpty()) {
            item(key = "event_log_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = cardColor,
                    border = cardBorder
                ) {
                    Text(
                        text = if (events.isEmpty()) {
                            "No diagnostic events recorded yet."
                        } else {
                            "No events match the ${selectedFilter.label} filter."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                    )
                }
            }
        } else {
            items(
                items = filteredEvents,
                key = { it.id }
            ) { event ->
                EventLogRow(
                    event = event,
                    formattedTime = timeFormat.format(Date(event.timestampEpochMs)),
                    cardColor = cardColor,
                    border = cardBorder
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Clear diagnostics?") },
            text = { Text("Recorded events, run summaries, and frame metrics will be cleared.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        recorder.clearAll()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = palette.danger
                    )
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDialog = false },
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
private fun TelemetryCard(
    label: String,
    value: String,
    detail: String,
    cardColor: Color,
    border: BorderStroke,
    modifier: Modifier = Modifier
) {
    val palette = LocalDunePalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            EditorialLabel(
                text = label,
                color = palette.textMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp
                ).tabular(),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp).tabular(),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeviceLineCard(
    snapshot: DeviceSnapshot,
    cardColor: Color,
    border: BorderStroke
) {
    val palette = LocalDunePalette.current
    val notifLabel = if (snapshot.notificationPermissionGranted) "OK" else "Off"
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = border
    ) {
        Text(
            text = "${snapshot.model} · Android ${snapshot.androidVersion} (API ${snapshot.sdkInt}) · Notif $notifLabel",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp).tabular(),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
        border = border
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun SessionSummaryRow(record: SessionSummaryRecord) {
    val palette = LocalDunePalette.current
    val isCompleted = record.outcome.equals("COMPLETED", ignoreCase = true)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = record.sequenceName,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = record.outcome,
                style = MaterialTheme.typography.labelSmall,
                color = if (isCompleted) palette.spiceDot else palette.textMuted,
                maxLines = 1
            )
        }
        Text(
            text = "${formatDuration(record.elapsedMs)} · ${record.phasesCompleted}/${record.totalPhases} steps · drift ${record.maxTickDriftMs}ms · jank ${record.jankFrames} · ${record.theme}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp).tabular(),
            color = palette.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EventLogRow(
    event: DiagnosticEvent,
    formattedTime: String,
    cardColor: Color,
    border: BorderStroke
) {
    val palette = LocalDunePalette.current
    val dotColor = when (event.level) {
        DiagnosticLevel.ERROR -> palette.danger
        DiagnosticLevel.WARN -> palette.spiceDot
        DiagnosticLevel.INFO -> palette.textMuted
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.2.sp
                    ).tabular(),
                    color = palette.textMuted,
                    maxLines = 1
                )
                Text(
                    text = event.category.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = palette.textSecondary,
                    maxLines = 1
                )
                Text(
                    text = event.event,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (event.detail.isNotBlank()) {
                Text(
                    text = event.detail,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ).tabular(),
                    color = palette.textSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 13.dp)
                )
            }
        }
    }
}
