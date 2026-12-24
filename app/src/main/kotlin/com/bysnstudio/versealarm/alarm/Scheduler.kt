package com.bysnstudio.versealarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.bysnstudio.versealarm.MainActivity
import com.bysnstudio.versealarm.data.Store
import java.time.ZoneId

/** The only place that talks to AlarmManager. */
class Scheduler(
    private val context: Context,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val store = Store(context)
    private val manager = context.getSystemService(AlarmManager::class.java)

    /** Saves a new or edited alarm and schedules it afresh. */
    fun save(alarm: Alarm) {
        dropSession(alarm.id)
        val next = if (alarm.enabled) nextRing(alarm, now(), zone()) else null
        apply(alarm.copy(nextAt = next))
    }

    fun delete(id: Int) {
        dropSession(id)
        manager.cancel(firePendingIntent(id))
        store.remove(id)
    }

    /** Called when [id] goes off. Moves it on straight away, so a crash can't lose tomorrow. */
    fun fired(id: Int): Session? {
        val alarm = store.alarm(id)?.takeIf { it.enabled } ?: return null
        // A minute's margin: the same occurrence delivered twice, or a touch early, must not skip
        // tomorrow or ring again.
        apply(afterRinging(alarm, now() + 60_000, zone()))
        manager.cancel(snoozePendingIntent())
        return Session(alarm.id, alarm.volume, startedAt = now()).also { store.session = it }
    }

    /** Called when a snooze ends. */
    fun snoozeEnded(): Session? =
        store.session?.copy(startedAt = now(), snoozedUntil = null)?.also { store.session = it }

    fun snooze(session: Session): Boolean {
        val snoozed = session.snooze(now()) ?: return false
        store.session = snoozed
        setExact(snoozed.snoozedUntil!!, snoozePendingIntent())
        return true
    }

    fun endSession() {
        manager.cancel(snoozePendingIntent())
        store.session = null
    }

    /**
     * Schedules everything again after a reboot, update or clock change. Safe to call twice.
     * Returns how many alarms were missed.
     */
    fun rescheduleAll(clockChanged: Boolean, ringingNow: Boolean): Int {
        var missed = 0
        store.alarms().forEach {
            val plan = replan(it, now(), zone(), clockChanged)
            if (plan.missed) missed++
            apply(plan.alarm)
        }
        val session = store.session
        if (session != null && !ringingNow) {
            if (session.expired(now())) {
                missed++
                endSession()
            } else {
                // Cut off while ringing: ring again now. A clock set backwards must not stretch a snooze.
                val at = minOf(session.snoozedUntil ?: now(), now() + SNOOZE_MILLIS)
                store.session = session.copy(snoozedUntil = at)
                setExact(at, snoozePendingIntent())
            }
        }
        return missed
    }

    private fun dropSession(alarmId: Int) {
        if (store.session?.alarmId == alarmId) endSession()
    }

    private fun apply(alarm: Alarm) {
        store.put(alarm)
        val intent = firePendingIntent(alarm.id)
        val at = alarm.nextAt
        if (at == null) manager.cancel(intent) else setExact(at, intent)
    }

    fun canScheduleExact() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

    private fun setExact(at: Long, intent: PendingIntent) {
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), intent)
        } catch (e: SecurityException) {
            // Android 12 lets the user take the permission away. A late alarm beats none.
            Log.e("VerseAlarm", "Exact alarms not allowed", e)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    private fun firePendingIntent(id: Int) = broadcast(
        id,
        Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.FIRE)
            .setData(Uri.parse("versealarm://alarm/$id"))
            .putExtra(AlarmReceiver.ID, id),
    )

    private fun snoozePendingIntent() =
        broadcast(0, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.SNOOZE_ENDED))

    private fun broadcast(code: Int, intent: Intent) = PendingIntent.getBroadcast(
        context, code, intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
