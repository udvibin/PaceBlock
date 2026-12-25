package com.paceblock.app

import android.app.Application
import com.paceblock.app.data.SequenceRepository
import com.paceblock.app.platform.TimerSessionHolder

class PaceBlockApplication : Application() {
    lateinit var sequenceRepository: SequenceRepository
        private set

    lateinit var timerHolder: TimerSessionHolder
        private set

    override fun onCreate() {
        super.onCreate()
        sequenceRepository = SequenceRepository(this)
        timerHolder = TimerSessionHolder(this)
    }
}
