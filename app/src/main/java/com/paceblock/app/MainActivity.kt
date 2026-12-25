package com.paceblock.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceblock.app.diagnostics.DiagnosticCategory
import com.paceblock.app.model.AppPreferences
import com.paceblock.app.model.SequenceSpec
import com.paceblock.app.model.ThemeMode
import com.paceblock.app.model.TimerStatus
import com.paceblock.app.model.VisualTheme
import com.paceblock.app.platform.LauncherIconManager
import com.paceblock.app.ui.editor.TimerEditorSheet
import com.paceblock.app.ui.home.HomeScreen
import com.paceblock.app.ui.theme.LocalDunePalette
import com.paceblock.app.ui.theme.PaceBlockTheme
import com.paceblock.app.ui.timer.ActiveTimerScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Gracefully ignored if denied; in-app timer remains fully functional. */ }

    private var requestedNotificationPermission = false
    private var latestVisualTheme: VisualTheme = VisualTheme.DESERT_HORIZON
    private var latestIsLight: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        requestedNotificationPermission = savedInstanceState?.getBoolean(KEY_ASKED_NOTIF) ?: false
        requestNotificationsOnce()

        val app = application as PaceBlockApplication

        setContent {
            val preferences by app.sequenceRepository.preferences.collectAsStateWithLifecycle()
            val isLight = when (preferences.themeMode) {
                ThemeMode.LIGHT -> true
                ThemeMode.DARK -> false
                ThemeMode.SYSTEM -> !isSystemInDarkTheme()
            }
            PaceBlockTheme(
                visualTheme = preferences.visualTheme,
                isLight = isLight
            ) {
                SideEffect {
                    latestVisualTheme = preferences.visualTheme
                    latestIsLight = isLight
                    val barStyle = if (isLight) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle
                    )
                }
                PaceBlockRoot(
                    app = app,
                    preferences = preferences
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_ASKED_NOTIF, requestedNotificationPermission)
    }

    override fun onStart() {
        super.onStart()
        (application as PaceBlockApplication).timerHolder.onAppForegrounded()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isFinishing && !isChangingConfigurations) {
            (application as PaceBlockApplication).timerHolder.onAppBackgrounded()
        }
    }

    override fun onStop() {
        super.onStop()
        // Never flash a Foreground Service notification during Portrait <-> Landscape rotation.
        if (!isChangingConfigurations) {
            (application as PaceBlockApplication).timerHolder.onAppBackgrounded()
            LauncherIconManager.syncLauncherIcon(this, latestVisualTheme, latestIsLight)
        }
    }

    private fun requestNotificationsOnce() {
        if (requestedNotificationPermission) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private companion object {
        const val KEY_ASKED_NOTIF = "asked_notification_permission"
    }
}

@Composable
private fun PaceBlockRoot(
    app: PaceBlockApplication,
    preferences: AppPreferences
) {
    val store = app.sequenceRepository
    val timer = app.timerHolder
    val scope = rememberCoroutineScope()
    val palette = LocalDunePalette.current

    val sequences by store.sequences.collectAsStateWithLifecycle()
    val timerState by timer.state.collectAsStateWithLifecycle()
    val muted by timer.muted.collectAsStateWithLifecycle()
    val ttsEnabled by timer.ttsEnabled.collectAsStateWithLifecycle()
    val keepScreenOn by timer.keepScreenOn.collectAsStateWithLifecycle()

    // Apply persisted audio/screen preferences to the controller once when starting from idle.
    var initialPrefsSynced by remember { mutableStateOf(false) }
    LaunchedEffect(preferences, timerState.status) {
        if (!initialPrefsSynced && timerState.status == TimerStatus.IDLE) {
            if (timer.muted.value != preferences.muted) timer.toggleMute()
            if (timer.ttsEnabled.value != preferences.defaultTtsEnabled) timer.toggleTts()
            if (timer.keepScreenOn.value != preferences.defaultKeepScreenOn) timer.toggleKeepScreenOn()
            initialPrefsSynced = true
        }
    }

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingSequence by remember { mutableStateOf<SequenceSpec?>(null) }

    fun launchSequence(sequence: SequenceSpec) {
        // Apply per-sequence default TTS preference when starting a session.
        if (timer.ttsEnabled.value != sequence.ttsEnabledByDefault) {
            timer.toggleTts()
        }
        timer.start(sequence, null)
    }

    fun updateVisualTheme(next: VisualTheme) {
        scope.launch {
            store.updatePreferences { it.copy(visualTheme = next) }
        }
        app.diagnosticsRecorder.record(
            category = DiagnosticCategory.LIFECYCLE,
            event = "theme_changed",
            detail = "visualTheme=${next.name}, themeMode=${preferences.themeMode.name}"
        )
    }

    fun updateThemeMode(next: ThemeMode) {
        scope.launch {
            store.updatePreferences { it.copy(themeMode = next) }
        }
        app.diagnosticsRecorder.record(
            category = DiagnosticCategory.LIFECYCLE,
            event = "theme_changed",
            detail = "visualTheme=${preferences.visualTheme.name}, themeMode=${next.name}"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        if (timerState.status != TimerStatus.IDLE) {
            ActiveTimerScreen(
                state = timerState,
                visualTheme = preferences.visualTheme,
                themeMode = preferences.themeMode,
                onUpdateTheme = ::updateVisualTheme,
                onUpdateThemeMode = ::updateThemeMode,
                muted = muted,
                ttsEnabled = ttsEnabled,
                keepScreenOn = keepScreenOn,
                onTogglePause = { timer.togglePause() },
                onCompleteManual = { timer.completeManualPhase() },
                onNudgeRest = { deltaSec -> timer.nudgeRest(deltaSec) },
                onSkip = { timer.skipPhase() },
                onPrevious = { timer.previousPhase() },
                onToggleMute = {
                    val nextMuted = !muted
                    timer.toggleMute()
                    scope.launch {
                        store.updatePreferences { it.copy(muted = nextMuted) }
                    }
                },
                onToggleTts = {
                    val nextTts = !ttsEnabled
                    timer.toggleTts()
                    scope.launch {
                        store.updatePreferences { it.copy(defaultTtsEnabled = nextTts) }
                    }
                },
                onToggleKeepScreenOn = {
                    val nextKeep = !keepScreenOn
                    timer.toggleKeepScreenOn()
                    scope.launch {
                        store.updatePreferences { it.copy(defaultKeepScreenOn = nextKeep) }
                    }
                },
                onExit = { timer.stop() }
            )
        } else {
            HomeScreen(
                sequences = sequences,
                visualTheme = preferences.visualTheme,
                themeMode = preferences.themeMode,
                diagnosticsRecorder = app.diagnosticsRecorder,
                onUpdateTheme = ::updateVisualTheme,
                onUpdateThemeMode = ::updateThemeMode,
                onStartSequence = { seq -> launchSequence(seq) },
                onEditSequence = { seq ->
                    editingSequence = seq
                    showEditorSheet = true
                },
                onDuplicateSequence = { id ->
                    scope.launch {
                        store.duplicateSequence(id)
                    }
                },
                onResetBuiltIn = { id ->
                    scope.launch {
                        store.resetBuiltInSequence(id)
                    }
                },
                onDeleteSequence = { id ->
                    scope.launch {
                        store.deleteSequence(id)
                    }
                },
                onCreateNew = {
                    editingSequence = null
                    showEditorSheet = true
                }
            )

            if (showEditorSheet) {
                TimerEditorSheet(
                    initial = editingSequence,
                    onDismiss = {
                        showEditorSheet = false
                        editingSequence = null
                    },
                    onSave = { saved ->
                        showEditorSheet = false
                        editingSequence = null
                        scope.launch {
                            store.upsertSequence(saved)
                        }
                    },
                    onSaveAndStart = { saved ->
                        showEditorSheet = false
                        editingSequence = null
                        scope.launch {
                            store.upsertSequence(saved)
                        }
                        launchSequence(saved)
                    }
                )
            }
        }
    }
}
