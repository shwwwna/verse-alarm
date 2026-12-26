package com.bysnstudio.versealarm.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import com.bysnstudio.versealarm.App
import com.bysnstudio.versealarm.data.AlarmStore
import com.bysnstudio.versealarm.data.RingEntry
import com.bysnstudio.versealarm.data.RingLog
import com.bysnstudio.versealarm.data.RingRecord
import com.bysnstudio.versealarm.data.earlyStorage
import com.bysnstudio.versealarm.puzzle.fold
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

/** The Android side, on Robolectric. It checks what the app asks the system for. It can't show that a real phone obeys. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RingingTest {
    private val app = RuntimeEnvironment.getApplication() as App
    private val manager = app.getSystemService(AlarmManager::class.java)
    private val notices = app.getSystemService(NotificationManager::class.java)
    private val audio = app.getSystemService(AudioManager::class.java)

    private fun addAlarm(change: Alarm.() -> Alarm = { this }): Alarm {
        val alarm = Alarm(1, LocalTime.now().plusHours(2).withNano(0), days = DayOfWeek.entries.toSet()).change()
        app.scheduler.put(alarm.turnedOn(ZonedDateTime.now()))
        return app.alarms.find(1)!!
    }

    private fun scheduled() = shadowOf(manager).scheduledAlarms

    /** What the system does when an alarm is due: broadcast, then the service it starts. */
    private fun fire(action: String = AlarmReceiver.FIRE, id: Int = 1) {
        AlarmReceiver().onReceive(app, Intent(action).putExtra(AlarmReceiver.ID, id))
        val intent = shadowOf(app).nextStartedService
        if (intent != null) Robolectric.buildService(RingService::class.java, intent).create().startCommand(0, 1)
    }

    private fun missed() = shadowOf(notices).allNotifications
        .count { it.extras.getCharSequence("android.title").toString().startsWith("Missed alarm") }

    @Test fun usesAnAlarmClockSoAndroidNeverDelaysIt() {
        val alarm = addAlarm()
        assertEquals(1, scheduled().size)
        assertEquals(alarm.pendingAt, scheduled().single().alarmClockInfo!!.triggerTime)
    }

    @Test fun turningOffAndDeletingCancel() {
        val alarm = addAlarm()
        app.scheduler.put(alarm.turnedOff())
        assertEquals(0, scheduled().size)
        addAlarm()
        app.scheduler.remove(1)
        assertEquals(0, scheduled().size)
    }

    @Test fun restartUpdateAndClockChangesRebuildEveryAlarm() {
        for (action in listOf(
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
        )) {
            addAlarm()
            for (a in scheduled().toList()) manager.cancel(a.operation!!)
            assertEquals(0, scheduled().size)
            val receivers = app.packageManager.queryBroadcastReceivers(Intent(action).setPackage(app.packageName), 0)
            assertEquals(action, 1, receivers.size)
            RescheduleReceiver().onReceive(app, Intent(action))
            assertEquals(action, 1, scheduled().size)
        }
    }

    @Test fun alarmsAreReadableBeforeTheFirstUnlock() {
        addAlarm { copy(label = "Work", soundFile = "s1", soundName = "Waves", volume = 60) }
        assertTrue(app.earlyStorage().isDeviceProtectedStorage)
        assertEquals(app.alarms.alarms, AlarmStore(app).alarms)
        for (c in listOf(AlarmReceiver::class.java, RescheduleReceiver::class.java)) {
            assertTrue(app.packageManager.getReceiverInfo(android.content.ComponentName(app, c), 0).directBootAware)
        }
        assertTrue(app.packageManager.getServiceInfo(android.content.ComponentName(app, RingService::class.java), 0).directBootAware)
        assertTrue(app.packageManager.getActivityInfo(android.content.ComponentName(app, RingActivity::class.java), 0).directBootAware)
    }

    @Test fun oneBrokenAlarmDoesNotLoseTheOthers() {
        addAlarm()
        val prefs = app.earlyStorage().getSharedPreferences("alarms", 0)
        val good = prefs.getString("alarms", null)!!
        prefs.edit().putString("alarms", good.dropLast(1) + ",{\"id\":2}]").commit()
        assertEquals(listOf(1), AlarmStore(app).alarms.map { it.id })
        prefs.edit().putString("alarms", "not json").commit()
        assertEquals(emptyList<Alarm>(), AlarmStore(app).alarms)
    }

    @Test fun ringsAndStops() {
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 1, 0)
        addAlarm()
        fire()
        assertTrue(app.ringer.active)
        assertNotNull(app.ringer.session)
        assertTrue(app.ringer.canSnooze(app.alarms.find(1)!!))
        assertEquals(6, audio.getStreamVolume(AudioManager.STREAM_ALARM)) // 80% of 7, rounded up
        // Tomorrow's ring, plus the watchdog that brings this one back if the process dies.
        assertEquals(2, scheduled().size)

        app.ringer.stop()
        assertFalse(app.ringer.active)
        assertNull(app.ringer.session)
        assertNull(app.alarms.ring)
        assertEquals(1, audio.getStreamVolume(AudioManager.STREAM_ALARM))
        assertEquals(1, scheduled().size)
        assertTrue(app.alarms.find(1)!!.enabled)
    }

    @Test fun ringingNotificationOpensFullScreenAndCannotBeSwiped() {
        addAlarm()
        val n = Notices.ringing(app, app.alarms.find(1)!!)
        assertNotNull(n.fullScreenIntent)
        assertNotNull(n.deleteIntent)
        assertEquals("alarm", n.category)
        assertEquals(1, n.actions.size)
        assertNull(Notices.ringing(app, app.alarms.find(1)!!.copy(snoozes = MAX_SNOOZES)).actions)
    }

    @Test fun snoozesTwiceThenNoMore() {
        addAlarm()
        repeat(MAX_SNOOZES) { n ->
            fire()
            assertTrue(app.ringer.session!!.canSnooze)
            app.ringer.snooze()
            assertFalse(app.ringer.active)
            val alarm = app.alarms.find(1)!!
            assertEquals(n + 1, alarm.snoozes)
            assertEquals(alarm.snoozeUntil, scheduled().single().alarmClockInfo!!.triggerTime)
        }
        fire()
        assertFalse(app.ringer.session!!.canSnooze)
        app.ringer.snooze()
        assertTrue(app.ringer.active)
        app.ringer.stop()
        fire()
        assertTrue(app.ringer.session!!.canSnooze)
    }

    @Test fun stopsAfter15MinutesAndSaysSo() {
        addAlarm()
        fire()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(14))
        assertTrue(app.ringer.active)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(2))
        assertFalse(app.ringer.active)
        assertEquals(1, missed())
        assertTrue(app.alarms.find(1)!!.enabled)
        assertEquals(1, scheduled().size)
    }

    @Test fun crashWhileRingingRingsAgainWithAPlainStop() {
        addAlarm()
        fire()
        app.ringer.onCrash()
        val saved = AlarmStore(app).ring!!
        assertTrue(saved.plain)
        assertEquals(1, saved.alarmId)
        val soonest = scheduled().minOf { it.triggerAtMs }
        assertTrue(soonest <= System.currentTimeMillis() + CATCH_UP_MS + 1000)
    }

    @Test fun aRingCutShortByARestartComesBack() {
        addAlarm()
        app.alarms.ring = RingRecord(1, System.currentTimeMillis() - 2 * MINUTE, restoreVolume = 3)
        app.scheduler.scheduleAll()
        assertEquals(2, scheduled().size)
        fire(AlarmReceiver.RESUME, -1)
        assertTrue(app.ringer.active)
        assertEquals(1, app.ringer.session!!.alarm.id)
        // The 15 minutes count from the first ring, and the phone's own volume is still remembered.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(13).plusSeconds(5))
        assertFalse(app.ringer.active)
        assertEquals(3, audio.getStreamVolume(AudioManager.STREAM_ALARM))
    }

    @Test fun anOldLeftoverNeitherRingsNorCutsTheNextRingShort() {
        addAlarm()
        app.alarms.ring = RingRecord(1, System.currentTimeMillis() - 24 * 60 * MINUTE)
        fire()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(5))
        assertTrue(app.ringer.active)
        app.ringer.stop()

        app.alarms.ring = RingRecord(1, System.currentTimeMillis() - 60 * MINUTE)
        app.scheduler.scheduleAll()
        assertNull(app.alarms.ring)
        assertEquals(1, missed())
    }

    @Test fun aSecondAlarmJoinsTheOneRinging() {
        addAlarm()
        app.scheduler.put(Alarm(2, LocalTime.now().plusHours(1).withNano(0)).turnedOn(ZonedDateTime.now()))
        fire()
        fire(id = 2)
        assertEquals(1, app.ringer.session!!.alarm.id)
        assertFalse(app.alarms.find(2)!!.on)
        app.ringer.stop()
        assertFalse(app.ringer.active)
    }

    private fun solving(): Stage.Solving {
        val end = System.nanoTime() + 5_000_000_000
        while (app.ringer.session!!.stage == Stage.Loading && System.nanoTime() < end) {
            Thread.sleep(5)
            shadowOf(Looper.getMainLooper()).idle()
        }
        return app.ringer.session!!.stage as Stage.Solving
    }

    private fun tapRight() {
        val g = solving().game
        val want = fold(g.puzzle.tokens[g.current!!].text)
        app.ringer.tap(g.puzzle.tiles.indices.first { it !in g.used && fold(g.puzzle.tiles[it]) == want })
    }

    @Test fun finishingTheVerseStopsItAndCountsAsAMorning() {
        addAlarm()
        fire()
        assertTrue("Rings before the verse is there", app.ringer.active)
        val ref = solving().ref
        repeat(2) { tapRight() }
        assertTrue(app.ringer.active)
        tapRight()
        assertFalse(app.ringer.active)
        assertNull(app.alarms.ring)
        val end = app.ringer.session!!.stage as Stage.Finished
        assertEquals(ref, end.ref)
        assertEquals(1, end.progress!!.clean)
        assertEquals(1, app.progress.of(ref).mornings)
        app.ringer.stop()
        assertNull(app.ringer.session)
    }

    @Test fun helpComesAfterFiveWrongTapsOrTwoMinutes() {
        addAlarm()
        fire()
        val g = solving().game
        val wrong = g.puzzle.tiles.indices.first { fold(g.puzzle.tiles[it]) != fold(g.puzzle.tokens[g.current!!].text) }
        repeat(4) { app.ringer.tap(wrong) }
        assertFalse(app.ringer.session!!.helpReady)
        app.ringer.tap(wrong)
        assertTrue(app.ringer.session!!.helpReady)
        app.ringer.stop()

        fire()
        solving()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(110))
        assertFalse(app.ringer.session!!.helpReady)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(12))
        assertTrue(app.ringer.session!!.helpReady)
        app.ringer.help()
        assertTrue(solving().game.helped)
    }

    @Test fun stoppingWithoutFinishingChangesNoProgress() {
        addAlarm()
        fire()
        solving()
        tapRight()
        app.ringer.stop()
        assertTrue(app.progress.progress.isEmpty())
    }

    @Test fun plainAlarmsAndCrashedRingsSkipThePuzzle() {
        addAlarm { copy(verse = false) }
        fire()
        assertEquals(Stage.Plain, app.ringer.session!!.stage)
        app.ringer.stop()
        addAlarm()
        app.alarms.ring = RingRecord(1, System.currentTimeMillis(), plain = true)
        fire(AlarmReceiver.RESUME, -1)
        assertEquals(Stage.Plain, app.ringer.session!!.stage)
    }

    @Test fun aSwitchedOffAlarmStaysQuiet() {
        app.scheduler.put(addAlarm().turnedOff())
        fire()
        assertFalse(app.ringer.active)
    }

    @Test fun testAlarmRingsWithoutBeingSaved() {
        app.scheduler.test()
        assertEquals(1, scheduled().size)
        fire(id = TEST_ID)
        assertTrue(app.ringer.active)
        assertFalse(app.ringer.session!!.canSnooze)
        app.ringer.stop()
        assertEquals(emptyList<Alarm>(), app.alarms.alarms)
    }

    @Test fun recordsWhetherEachAlarmRangOnTime() {
        val due = System.currentTimeMillis() - 40_000
        app.alarms.put(addAlarm().copy(pendingAt = due))
        fire()
        val rang = app.ringLog.entries.single()
        assertEquals(due, rang.dueAt)
        assertTrue("${rang.lateMs}", rang.lateMs!! in 40_000L..60_000L)
        assertEquals(app.ringLog.entries, RingLog(app).entries)

        // Neither a snooze nor picking up a ring that was cut short is another alarm.
        app.ringer.snooze()
        fire()
        app.ringer.stop()
        app.alarms.ring = RingRecord(1, System.currentTimeMillis() - MINUTE)
        fire(AlarmReceiver.RESUME, -1)
        assertTrue(app.ringer.active)
        assertEquals(1, app.ringLog.entries.size)
        app.ringer.stop()

        val slept = System.currentTimeMillis() - 60 * MINUTE
        app.alarms.put(app.alarms.find(1)!!.copy(pendingAt = slept))
        app.scheduler.scheduleAll()
        assertEquals(RingEntry(slept, null), app.ringLog.entries.first())
    }

    @Test fun skippingMovesTheRequestAndUndoingBringsItBack() {
        val alarm = addAlarm()
        app.scheduler.put(alarm.skippingNext(ZonedDateTime.now()))
        val day = 24 * 60 * MINUTE
        assertEquals(alarm.pendingAt!! + day, scheduled().single().alarmClockInfo!!.triggerTime)
        assertEquals(app.alarms.alarms, AlarmStore(app).alarms)
        app.scheduler.put(app.alarms.find(1)!!.copy(skips = emptySet()))
        assertEquals(alarm.pendingAt, scheduled().single().alarmClockInfo!!.triggerTime)
    }

    @Test fun startsWithoutAChosenSoundThatIsMissing() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(3000, 0) }
        addAlarm { copy(soundFile = "gone") }
        fire()
        assertTrue(app.ringer.active)
    }
}
