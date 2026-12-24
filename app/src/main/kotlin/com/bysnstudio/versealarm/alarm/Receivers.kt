package com.bysnstudio.versealarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Keeps the phone awake between this broadcast and the service taking over.
        context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "versealarm:receiver")
            .acquire(30_000)
        val service = Intent(context, RingService::class.java)
            .setAction(intent.action)
            .putExtra(ID, intent.getIntExtra(ID, 0))
        try {
            ContextCompat.startForegroundService(context, service)
        } catch (e: RuntimeException) {
            Log.e("VerseAlarm", "Could not start ringing", e)
            Notifications.missed(context)
        }
    }

    companion object {
        const val FIRE = "com.bysnstudio.versealarm.FIRE"
        const val SNOOZE_ENDED = "com.bysnstudio.versealarm.SNOOZE_ENDED"
        const val ID = "alarmId"
    }
}

/** Android forgets all alarms at shutdown, so they are set again here. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val clockChanged = intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED
        val missed = Scheduler(context)
            .rescheduleAll(clockChanged, ringingNow = RingService.ringing != null)
        if (missed > 0) Notifications.missed(context)
    }
}
