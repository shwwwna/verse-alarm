package com.bysnstudio.versealarm.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.bysnstudio.versealarm.MainActivity
import com.bysnstudio.versealarm.app
import com.bysnstudio.versealarm.data.AlarmStore
import java.time.ZonedDateTime

/** Not a saved alarm: the "ring in 10 seconds" check on the setup screen. */
const val TEST_ID = 0
const val TEST_DELAY_MS = 10_000L
private const val RESUME_CODE = -1

/** Turns plans into requests to Android's AlarmManager. Each alarm has one request, for its snooze or its next regular ring. */
class Scheduler(private val context: Context, private val store: AlarmStore) {
    private val manager = context.getSystemService(AlarmManager::class.java)

    /** Safe to call at any time, as often as you like. Android forgets every alarm on restart, so this has to rebuild them all. */
    fun scheduleAll(now: ZonedDateTime = ZonedDateTime.now()) {
        resumeInterruptedRing(now.toInstant().toEpochMilli())
        val plans = store.alarms.map { plan(it, now) }
        store.replaceAll(plans.map { it.alarm })
        for (p in plans) {
            if (p.ringAt == null) cancel(p.alarm.id) else request(p.ringAt, fire(p.alarm.id))
            if (p.missedAt != null) {
                Notices.missed(context, p.alarm, p.missedAt, poweredOff = true)
                context.app.ringLog.add(p.missedAt, null)
            }
        }
    }

    /** Saves [alarm] and schedules it. */
    fun put(alarm: Alarm) {
        store.put(alarm)
        if (!alarm.snoozed) Notices.cancelSnoozed(context, alarm.id)
        scheduleAll()
    }

    fun remove(id: Int) {
        cancel(id)
        store.remove(id)
        Notices.cancelSnoozed(context, id)
    }

    fun test() = request(System.currentTimeMillis() + TEST_DELAY_MS, fire(TEST_ID))

    /** If the process dies while ringing, this brings the ring back. Moved forward for as long as the ring is alive. */
    fun resumeRingIn(ms: Long) = request(System.currentTimeMillis() + ms, resume(), quiet = true)
    fun cancelResume() = manager.cancel(resume())

    private fun resumeInterruptedRing(now: Long) {
        val ring = store.ring ?: return
        if (context.app.ringer.active) return
        if (now - ring.startedAt in 0..RING_LIMIT_MS) return resumeRingIn(CATCH_UP_MS)
        context.app.ringer.putVolumeBack(ring)
        store.ring = null
        store.find(ring.alarmId)?.let { Notices.missed(context, it, ring.startedAt, poweredOff = true) }
    }

    private fun cancel(id: Int) = manager.cancel(fire(id))

    /** [quiet] keeps the request out of the status bar and the lock screen's "next alarm". */
    @SuppressLint("MissingPermission")
    private fun request(at: Long, intent: PendingIntent, quiet: Boolean = false) {
        try {
            if (quiet) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            else manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, openApp(context)), intent)
        } catch (e: SecurityException) {
            // Android 12, with "Alarms & reminders" turned off. Late is better than never, and the setup screen says how to fix it.
            Log.e("Scheduler", "Exact alarms are not allowed", e)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    private fun fire(id: Int) = broadcast(id, AlarmReceiver.FIRE)
    private fun resume() = broadcast(RESUME_CODE, AlarmReceiver.RESUME)

    private fun broadcast(code: Int, action: String) = PendingIntent.getBroadcast(
        context, code,
        Intent(context, AlarmReceiver::class.java).setAction(action).putExtra(AlarmReceiver.ID, code)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
    context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)
