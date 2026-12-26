package com.bysnstudio.versealarm

import android.app.Application
import android.content.Context
import com.bysnstudio.versealarm.alarm.Notices
import com.bysnstudio.versealarm.alarm.Ringer
import com.bysnstudio.versealarm.alarm.Scheduler
import com.bysnstudio.versealarm.data.AlarmStore
import com.bysnstudio.versealarm.data.ProgressStore
import com.bysnstudio.versealarm.data.RingLog
import com.bysnstudio.versealarm.data.loadVerses

/** May start before the first unlock after a reboot, so nothing here can touch normal app storage. */
class App : Application() {
    val alarms by lazy { AlarmStore(this) }
    val scheduler by lazy { Scheduler(this, alarms) }
    val progress by lazy { ProgressStore(this) }
    val ringLog by lazy { RingLog(this) }
    /** Slow the first time, so not on the main thread. */
    val verses by lazy { loadVerses(this) }
    val ringer by lazy { Ringer(this) }

    override fun onCreate() {
        super.onCreate()
        Notices.createChannels(this)

        // A crash while ringing would mean silence. Ring again in two seconds, with a plain Stop button instead of the puzzle.
        val default = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { ringer.onCrash() }
            default?.uncaughtException(thread, error)
        }
    }
}

val Context.app get() = applicationContext as App
