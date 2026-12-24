package com.bysnstudio.versealarm

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.AlarmReceiver
import com.bysnstudio.versealarm.alarm.RescheduleReceiver
import com.bysnstudio.versealarm.alarm.RingService
import com.bysnstudio.versealarm.alarm.Scheduler
import com.bysnstudio.versealarm.data.Store
import java.time.DayOfWeek
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RingingTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val store = Store(context)
    private val scheduler = Scheduler(context)
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val audio = context.getSystemService(AudioManager::class.java)
    private val controller = Robolectric.buildService(RingService::class.java).create()

    @After fun stop() {
        send(RingService.STOP)
    }

    private fun send(action: String, id: Int = 0) {
        val intent = Intent(context, RingService::class.java).setAction(action).putExtra(AlarmReceiver.ID, id)
        controller.get().onStartCommand(intent, 0, 1)
    }

    private fun ringOneAlarm(days: Set<DayOfWeek> = emptySet()) {
        scheduler.save(Alarm(1, 6, 0, days))
        send(AlarmReceiver.FIRE, 1)
    }

    @Test fun savingSchedulesAnAlarmClock() {
        scheduler.save(Alarm(1, 6, 0))
        assertEquals(store.alarm(1)!!.nextAt, alarms.scheduledAlarms.single().triggerAtTime)
        assertNotNull(alarms.scheduledAlarms.single().alarmClockInfo)
        scheduler.delete(1)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test fun rebootSetsAlarmsAgain() {
        scheduler.save(Alarm(1, 6, 0))
        alarms.scheduledAlarms.clear()
        RescheduleReceiver().onReceive(context, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertEquals(store.alarm(1)!!.nextAt, alarms.scheduledAlarms.single().triggerAtTime)
    }

    @Test fun oneTimeAlarmRingsAndTurnsOff() {
        ringOneAlarm()
        assertEquals(1, RingService.ringing?.alarmId)
        assertEquals(false, store.alarm(1)!!.enabled)
    }

    @Test fun repeatingAlarmDeliveredTwiceKeepsTomorrow() {
        ringOneAlarm(DayOfWeek.values().toSet())
        val next = store.alarm(1)!!.nextAt
        send(AlarmReceiver.FIRE, 1)
        assertEquals(next, store.alarm(1)!!.nextAt)
    }

    @Test fun alarmVolumeIsRaisedThenPutBack() {
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 1, 0)
        ringOneAlarm()
        assertTrue(audio.getStreamVolume(AudioManager.STREAM_ALARM) > 1)
        send(RingService.STOP)
        assertEquals(1, audio.getStreamVolume(AudioManager.STREAM_ALARM))
    }

    @Test fun snoozeSchedulesTheNextRoundTwiceOnly() {
        ringOneAlarm()
        repeat(2) {
            send(RingService.SNOOZE)
            assertNull(RingService.ringing)
            assertEquals(store.session!!.snoozedUntil, alarms.scheduledAlarms.single().triggerAtTime)
            send(AlarmReceiver.SNOOZE_ENDED)
            assertNotNull(RingService.ringing)
        }
        send(RingService.SNOOZE)
        assertNotNull("a third snooze is refused", RingService.ringing)
    }

    @Test fun stopEndsIt() {
        ringOneAlarm()
        send(RingService.STOP)
        assertNull(RingService.ringing)
        assertNull(store.session)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test fun ringingCutOffByARebootRingsAgain() {
        ringOneAlarm()
        controller.destroy()
        alarms.scheduledAlarms.clear()
        RescheduleReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun unansweredAlarmGivesUp() {
        ringOneAlarm()
        // The limit is measured on the wall clock, so age the session rather than wait.
        val session = RingService.ringing!!
        store.session = session.copy(startedAt = session.startedAt - TimeUnit.MINUTES.toMillis(16))
        controller.get().onStartCommand(Intent(AlarmReceiver.FIRE), android.app.Service.START_FLAG_REDELIVERY, 2)
        ShadowSystemClock.advanceBy(2, TimeUnit.SECONDS)
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(RingService.ringing)
        val titles = shadowOf(context.getSystemService(NotificationManager::class.java))
            .allNotifications.map { it.extras.getCharSequence("android.title").toString() }
        assertTrue(titles.toString(), "Missed alarm" in titles)
    }
}
