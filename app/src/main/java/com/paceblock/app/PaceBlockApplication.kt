package com.paceblock.app

import android.app.Application
import android.os.Build
import com.paceblock.app.data.SequenceRepository
import com.paceblock.app.diagnostics.DiagnosticCategory
import com.paceblock.app.diagnostics.DiagnosticsBridge
import com.paceblock.app.diagnostics.DiagnosticsRecorder
import com.paceblock.app.platform.TimerSessionHolder

class PaceBlockApplication : Application() {
    lateinit var diagnosticsRecorder: DiagnosticsRecorder
        private set

    lateinit var sequenceRepository: SequenceRepository
        private set

    lateinit var timerHolder: TimerSessionHolder
        private set

    override fun onCreate() {
        super.onCreate()
        diagnosticsRecorder = DiagnosticsRecorder(this)
        DiagnosticsBridge.recorder = diagnosticsRecorder
        diagnosticsRecorder.installCrashHandler()
        diagnosticsRecorder.record(
            category = DiagnosticCategory.SYSTEM,
            event = "app_launch",
            detail = "sdk=${Build.VERSION.SDK_INT}"
        )

        sequenceRepository = SequenceRepository(this)
        timerHolder = TimerSessionHolder(this)
    }
}
