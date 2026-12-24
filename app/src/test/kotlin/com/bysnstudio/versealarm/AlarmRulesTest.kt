package com.bysnstudio.versealarm

import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.MAX_SNOOZES
import com.bysnstudio.versealarm.alarm.RING_LIMIT_MILLIS
import com.bysnstudio.versealarm.alarm.SNOOZE_MILLIS
import com.bysnstudio.versealarm.alarm.Session
import com.bysnstudio.versealarm.alarm.nextRing
import com.bysnstudio.versealarm.alarm.replan
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmRulesTest {
    private val manila = ZoneId.of("Asia/Manila")
    private val newYork = ZoneId.of("America/New_York")

    private fun at(text: String, zone: ZoneId = manila) =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private val six = Alarm(1, 6, 0)

    // 2026-12-24 is a Thursday.
    @Test fun ringsLaterTodayElseTomorrow() {
        assertEquals(at("2026-12-24T06:00"), nextRing(six, at("2026-12-24T05:59"), manila))
        assertEquals(at("2026-12-25T06:00"), nextRing(six, at("2026-12-24T06:00"), manila))
    }

    @Test fun repeatsOnChosenWeekdays() {
        val alarm = six.copy(days = setOf(MONDAY, FRIDAY))
        assertEquals(at("2026-12-25T06:00"), nextRing(alarm, at("2026-12-24T07:00"), manila))
        assertEquals(at("2026-12-28T06:00"), nextRing(alarm, at("2026-12-25T06:00"), manila))
        val weekly = six.copy(days = setOf(THURSDAY))
        assertEquals(at("2026-12-31T06:00"), nextRing(weekly, at("2026-12-24T06:00"), manila))
    }

    @Test fun skippedHourRingsThatMuchLater() {
        val alarm = Alarm(1, 2, 30)
        assertEquals(at("2026-03-08T03:30", newYork), nextRing(alarm, at("2026-03-08T01:00", newYork), newYork))
    }

    @Test fun repeatedHourRingsOnce() {
        val alarm = Alarm(1, 1, 30, days = java.time.DayOfWeek.values().toSet())
        val first = nextRing(alarm, at("2026-11-01T00:00", newYork), newYork)
        val early = LocalDateTime.parse("2026-11-01T01:30").toInstant(ZoneOffset.ofHours(-4)).toEpochMilli()
        assertEquals(early, first)
        assertEquals(at("2026-11-02T01:30", newYork), nextRing(alarm, first, newYork))
    }

    @Test fun justDueStillRingsAfterAReboot() {
        val due = six.copy(nextAt = at("2026-12-24T06:00"))
        val plan = replan(due, at("2026-12-24T06:10"), manila, clockChanged = false)
        assertEquals(due, plan.alarm)
        assertFalse(plan.missed)
    }

    @Test fun longOverdueIsReportedMissed() {
        val once = six.copy(nextAt = at("2026-12-24T06:00"))
        val plan = replan(once, at("2026-12-24T09:00"), manila, clockChanged = false)
        assertTrue(plan.missed)
        assertFalse(plan.alarm.enabled)
        assertNull(plan.alarm.nextAt)

        val daily = once.copy(days = setOf(THURSDAY, FRIDAY))
        assertEquals(
            at("2026-12-25T06:00"),
            replan(daily, at("2026-12-24T09:00"), manila, clockChanged = false).alarm.nextAt,
        )
    }

    @Test fun travelFollowsTheLocalClock() {
        val alarm = six.copy(nextAt = at("2026-12-25T06:00"))
        val tokyo = ZoneId.of("Asia/Tokyo")
        val plan = replan(alarm, at("2026-12-24T12:00"), tokyo, clockChanged = true)
        assertEquals(at("2026-12-25T06:00", tokyo), plan.alarm.nextAt)
    }

    @Test fun onlyTwoSnoozes() {
        var session = Session(1, 80, startedAt = 0)
        repeat(MAX_SNOOZES) {
            session = session.snooze(1000)!!
            assertEquals(1000 + SNOOZE_MILLIS, session.snoozedUntil)
        }
        assertNull(session.snooze(2000))
    }

    @Test fun givesUpAfterFifteenMinutes() {
        val session = Session(1, 80, startedAt = 0)
        assertFalse(session.expired(RING_LIMIT_MILLIS - 1))
        assertTrue(session.expired(RING_LIMIT_MILLIS))
    }
}
