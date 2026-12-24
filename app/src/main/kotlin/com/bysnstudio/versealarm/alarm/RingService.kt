package com.bysnstudio.versealarm.alarm

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ServiceCompat
import com.bysnstudio.versealarm.data.Store

/** Rings until snoozed, stopped, or nobody has answered for 15 minutes. */
class RingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var ringer: Ringer? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val tick = object : Runnable {
        override fun run() {
            val session = ringing ?: return
            if (session.expired(System.currentTimeMillis())) {
                Notifications.missed(this@RingService)
                Scheduler(this@RingService).endSession()
                finish()
                return
            }
            ringer?.tick()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val scheduler = Scheduler(this)
        when (intent?.action) {
            AlarmReceiver.FIRE, AlarmReceiver.SNOOZE_ENDED -> {
                // Android requires the notification within seconds, so it comes before everything else.
                val current = ringing ?: Store(this).session
                foreground(current ?: Session(0, 80, System.currentTimeMillis()))
                val session = if (flags and START_FLAG_REDELIVERY != 0) {
                    // Android killed us mid-ring and is starting us again: don't move the alarm on twice.
                    Store(this).session?.takeIf { it.snoozedUntil == null }
                } else if (intent.action == AlarmReceiver.FIRE) {
                    scheduler.fired(intent.getIntExtra(AlarmReceiver.ID, 0))
                } else {
                    scheduler.snoozeEnded()
                }
                when {
                    session != null -> ring(session)
                    ringing == null -> finish()
                }
            }
            SNOOZE -> {
                val session = ringing
                if (session == null) finish() else if (scheduler.snooze(session)) finish()
            }
            STOP -> {
                scheduler.endSession()
                finish()
            }
            else -> if (ringing == null) finish()
        }
        return if (ringing != null) START_REDELIVER_INTENT else START_NOT_STICKY
    }

    private fun ring(session: Session) {
        stopRinging()
        ringing = session
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "versealarm:ringing")
            .apply { acquire(RING_LIMIT_MILLIS + 60_000) }
        ringer = Ringer(this, session.volume).also { it.start() }
        foreground(session)
        handler.postDelayed(tick, 1000)
    }

    private fun foreground(session: Session) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        } else {
            0
        }
        ServiceCompat.startForeground(this, Notifications.RINGING, Notifications.ringing(this, session), type)
    }

    private fun stopRinging() {
        handler.removeCallbacks(tick)
        ringer?.stop()
        ringer = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun finish() {
        stopRinging()
        ringing = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopRinging()
        ringing = null
        super.onDestroy()
    }

    companion object {
        const val SNOOZE = "com.bysnstudio.versealarm.SNOOZE"
        const val STOP = "com.bysnstudio.versealarm.STOP"

        /** The alarm ringing right now. Screens redraw when it changes. */
        var ringing by mutableStateOf<Session?>(null)
            private set
    }
}
