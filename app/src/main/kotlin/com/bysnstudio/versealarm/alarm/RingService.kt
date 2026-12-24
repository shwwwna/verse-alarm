package com.bysnstudio.versealarm.alarm

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import com.bysnstudio.versealarm.app

/** Keeps the process alive and allowed to play sound while [Ringer] does the work. */
class RingService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ringer = app.ringer
        when (intent?.action) {
            SNOOZE -> ringer.snooze()
            SHOW -> if (ringer.active) show()
            else -> {
                // No intent means Android restarted us after killing the process.
                val id = intent?.getIntExtra(AlarmReceiver.ID, TEST_ID) ?: app.alarms.ring?.alarmId
                show(ringer.session?.alarm ?: ringer.alarmFor(id ?: TEST_ID))
                if (id != null) ringer.start(id)
            }
        }
        if (!ringer.active) stop()
        return START_STICKY
    }

    private fun show(alarm: Alarm? = null) {
        val notice = Notices.ringing(this, alarm ?: app.ringer.session?.alarm ?: return)
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0
        // Refused only if exact alarms are off. Ring anyway, for as long as Android lets us.
        runCatching { ServiceCompat.startForeground(this, Notices.RINGING_ID, notice, type) }
            .onFailure { Log.e("RingService", "Could not go to the foreground", it) }
    }

    private fun stop() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val START = "start"
        const val SNOOZE = "snooze"
        /** The notification was swiped away. Put it back, since it's the way to the ring screen. */
        const val SHOW = "show"
    }
}
