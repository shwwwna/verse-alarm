package com.bysnstudio.versealarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bysnstudio.versealarm.app

/** An alarm is due, or a ring that died has to come back. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.app
        when (intent.action) {
            FIRE -> {
                val id = intent.getIntExtra(ID, TEST_ID)
                // Turned off or deleted in the same instant it came due.
                if (id != TEST_ID && app.alarms.find(id)?.on != true) return
                app.ringer.launch(id)
            }
            RESUME -> app.alarms.ring?.let { if (!app.ringer.active) app.ringer.launch(it.alarmId) }
        }
    }

    companion object {
        const val FIRE = "com.bysnstudio.versealarm.FIRE"
        const val RESUME = "com.bysnstudio.versealarm.RESUME"
        const val ID = "id"
    }
}

/** Restart, app update, clock or time zone change: plan everything again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = context.app.scheduler.scheduleAll()
}
