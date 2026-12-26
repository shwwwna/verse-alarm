package com.bysnstudio.versealarm.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmTest {
    private val manila = ZoneId.of("Asia/Manila")
    private val newYork = ZoneId.of("America/New_York")
    private fun at(text: String, zone: ZoneId = manila): ZonedDateTime = java.time.LocalDateTime.parse(text).atZone(zone)
    private val ZonedDateTime.ms get() = toInstant().toEpochMilli()

    private val six = Alarm(1, LocalTime.of(6, 0))
    private val thursday = "2026-12-24"

    @Test fun oneTimeAlarmRingsTodayOrTomorrow() {
        assertEquals(at("2026-12-24T06:00"), nextRing(six, at("${thursday}T05:59:59")))
        assertEquals(at("2026-12-25T06:00"), nextRing(six, at("${thursday}T06:00")))
    }

    @Test fun oneTimeAlarmDoesNotMoveToTheNextDay() {
        val on = six.turnedOn(at("${thursday}T05:00"))
        assertEquals(LocalDate.parse(thursday), on.date)
        assertNull(nextRing(on, at("${thursday}T06:00")))
    }

    @Test fun repeatingAlarmPicksTheNextChosenDay() {
        val a = six.copy(days = setOf(MONDAY, THURSDAY))
        assertEquals(at("2026-12-24T06:00"), nextRing(a, at("${thursday}T05:00")))
        assertEquals(at("2026-12-28T06:00"), nextRing(a, at("${thursday}T06:00")))
        // Only today's weekday, already past: a week from now.
        assertEquals(at("2026-12-31T06:00"), nextRing(six.copy(days = setOf(THURSDAY)), at("${thursday}T06:00")))
        assertEquals(at("2026-12-25T06:00"), nextRing(six.copy(days = setOf(FRIDAY)), at("${thursday}T23:00")))
    }

    @Test fun offMeansNever() = assertNull(nextRing(six.copy(enabled = false), at("${thursday}T05:00")))

    @Test fun skippedHourRingsAfterTheSameAmountOfSleep() {
        // New York, 2026-03-08: 2:00 jumps to 3:00.
        val a = Alarm(1, LocalTime.of(2, 30), days = setOf(SUNDAY))
        assertEquals(at("2026-03-08T03:30", newYork), nextRing(a, at("2026-03-08T00:00", newYork)))
        assertEquals(at("2026-03-15T02:30", newYork), nextRing(a, at("2026-03-08T03:30", newYork)))
    }

    @Test fun repeatedHourRingsOnce() {
        // New York, 2026-11-01: 1:00 to 2:00 happens twice.
        val a = Alarm(1, LocalTime.of(1, 30), days = setOf(SUNDAY))
        val first = nextRing(a, at("2026-11-01T00:00", newYork))!!
        assertEquals("-04:00", first.offset.id)
        assertEquals(at("2026-11-08T01:30", newYork), nextRing(a, first))
        assertEquals(at("2026-11-08T01:30", newYork), nextRing(a, first.plusMinutes(45)))
    }

    @Test fun planningTwiceChangesNothing() {
        val now = at("${thursday}T05:00")
        val once = plan(six.turnedOn(now), now)
        assertEquals(at("${thursday}T06:00").ms, once.ringAt)
        assertEquals(once, plan(once.alarm, now))
    }

    @Test fun ringsLateIfThePhoneWasRestarting() {
        val planned = plan(six.turnedOn(at("${thursday}T05:00")), at("${thursday}T05:00")).alarm
        val now = at("${thursday}T06:10")
        val late = plan(planned, now)
        assertEquals(now.ms + CATCH_UP_MS, late.ringAt)
        assertNull(late.missedAt)
        assertTrue(late.alarm.enabled)
        assertEquals(now.ms + 1000 + CATCH_UP_MS, plan(late.alarm, now.plusSeconds(1)).ringAt)
    }

    @Test fun tooLateIsMissedOnceAndTheNextOneStaysOn() {
        val daily = six.copy(days = setOf(THURSDAY, FRIDAY))
        val planned = plan(daily, at("${thursday}T05:00")).alarm
        val p = plan(planned, at("${thursday}T07:00"))
        assertEquals(at("${thursday}T06:00").ms, p.missedAt)
        assertEquals(at("2026-12-25T06:00").ms, p.ringAt)
        assertNull(plan(p.alarm, at("${thursday}T07:01")).missedAt)

        val once = plan(plan(six.turnedOn(at("${thursday}T05:00")), at("${thursday}T05:00")).alarm, at("${thursday}T07:00"))
        assertEquals(at("${thursday}T06:00").ms, once.missedAt)
        assertNull(once.ringAt)
        assertFalse(once.alarm.enabled)
    }

    @Test fun correctingAWildClockIsNotAMissedAlarm() {
        val planned = plan(six.copy(days = setOf(THURSDAY)), at("2020-01-01T00:00")).alarm
        val p = plan(planned, at("${thursday}T05:00"))
        assertNull(p.missedAt)
        assertEquals(at("${thursday}T06:00").ms, p.ringAt)
    }

    @Test fun travelKeepsTheLocalTime() {
        val planned = plan(six.turnedOn(at("${thursday}T01:00")), at("${thursday}T01:00")).alarm
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(at("${thursday}T06:00", tokyo).ms, plan(planned, at("${thursday}T02:30", tokyo)).ringAt)
        // Landed after 6:00 local time: missed, not silently dropped.
        val p = plan(planned, at("${thursday}T06:20", tokyo))
        assertEquals(at("${thursday}T06:00", tokyo).ms, p.missedAt)
        assertFalse(p.alarm.enabled)
    }

    @Test fun startingTurnsOffAOneTimeAlarmAndMovesOnARepeatingOne() {
        val now = at("${thursday}T06:00")
        val once = started(plan(six.turnedOn(at("${thursday}T05:00")), at("${thursday}T05:00")).alarm, now)
        assertFalse(once.on)
        assertNull(plan(once, now).ringAt)

        val daily = plan(six.copy(days = setOf(THURSDAY, FRIDAY)), at("${thursday}T05:00")).alarm
        assertEquals(at("2026-12-25T06:00").ms, started(daily, now).pendingAt)
        // The clock was corrected back half a second between the ring and this.
        assertEquals(at("2026-12-25T06:00").ms, started(daily, now.minusNanos(500_000_000)).pendingAt)
    }

    @Test fun snoozeRingsEvenForAOneTimeAlarmAndKeepsItsCount() {
        val now = at("${thursday}T06:01")
        val snoozed = six.copy(enabled = false, snoozeUntil = now.ms + SNOOZE_MS, snoozes = 1)
        assertTrue(snoozed.on)
        val p = plan(snoozed, now)
        assertEquals(now.ms + SNOOZE_MS, p.ringAt)
        assertEquals(1, p.alarm.snoozes)
        assertEquals(1, started(p.alarm, now.plusMinutes(5)).snoozes)
        assertNull(started(p.alarm, now.plusMinutes(5)).snoozeUntil)
    }

    @Test fun snoozeCountResetsTheNextDay() {
        val daily = six.copy(days = setOf(THURSDAY, FRIDAY), snoozes = 2)
        assertEquals(0, started(daily, at("${thursday}T06:00")).snoozes)
        // Planning happens while it rings too, and must not hand out extra snoozes.
        assertEquals(2, plan(daily, at("${thursday}T07:00")).alarm.snoozes)
    }

    @Test fun movingTheClockBackDoesNotStretchASnooze() {
        val now = at("${thursday}T06:00")
        val snoozed = six.copy(enabled = false, snoozeUntil = now.ms + SNOOZE_MS, snoozes = 1)
        val back = now.minusHours(1)
        assertEquals(back.ms + SNOOZE_MS, plan(snoozed, back).ringAt)
    }

    @Test fun turningOffDropsTheSnooze() {
        val off = six.copy(snoozeUntil = 5, snoozes = 1, pendingAt = 9).turnedOff()
        assertFalse(off.on)
        assertNull(off.dueAt)
    }

    @Test fun skippingLeavesOutOneRingOnly() {
        val now = at("${thursday}T22:00")
        val daily = six.copy(days = DayOfWeek.entries.toSet()).skippingNext(now)
        assertEquals(setOf(LocalDate.parse("2026-12-25")), daily.skips)
        assertEquals(at("2026-12-26T06:00"), nextRing(daily, now))
        assertEquals(at("2026-12-27T06:00"), nextRing(daily, at("2026-12-26T06:00")))
        assertEquals(at("2026-12-25T06:00"), nextRing(daily.copy(skips = emptySet()), now))
        // A second time adds a day and keeps the first.
        assertEquals(at("2026-12-27T06:00"), nextRing(daily.skippingNext(now), now))

        val weekly = six.copy(days = setOf(THURSDAY))
        assertEquals(at("2027-01-07T06:00"), nextRing(weekly.skippingNext(now), now))
        assertEquals(at("2027-01-21T06:00"), nextRing(weekly.skippingNext(now).skippingNext(now).skippingNext(now), now))
        assertTrue("A one-time alarm has a switch for this", six.turnedOn(now).skippingNext(now).skips.isEmpty())
    }

    @Test fun aSkippedRingIsNeverCalledMissed() {
        val now = at("${thursday}T22:00")
        val planned = plan(six.copy(days = setOf(FRIDAY, MONDAY)).skippingNext(now), now)
        assertEquals(at("2026-12-28T06:00").ms, planned.ringAt)
        for (later in listOf("2026-12-25T06:00", "2026-12-25T06:05", "2026-12-25T09:00")) {
            val p = plan(planned.alarm, at(later))
            assertNull(later, p.missedAt)
            assertEquals(later, at("2026-12-28T06:00").ms, p.ringAt)
        }
        assertTrue("Past days are forgotten", plan(planned.alarm, at("2026-12-26T00:00")).alarm.skips.isEmpty())
    }

    @Test fun aSkipIsShownUntilItsTimePasses() {
        val now = at("${thursday}T22:00")
        val a = six.copy(days = setOf(FRIDAY)).skippingNext(now)
        assertEquals(a.skips.toList(), a.skipping(at("2026-12-25T05:59")))
        assertTrue(a.skipping(at("2026-12-25T06:00")).isEmpty())
        assertTrue(a.turnedOff().skips.isEmpty())
    }

    @Test fun editingKeepsASkipOnlyIfTheTimeAndDaysStay() {
        val now = at("${thursday}T22:00")
        val old = six.copy(days = setOf(FRIDAY, MONDAY)).skippingNext(now)
        assertEquals(1, old.skips.size)
        assertEquals(old.skips, old.copy(label = "Work").savedOver(old, now).skips)
        assertTrue(old.copy(time = LocalTime.of(7, 0)).savedOver(old, now).skips.isEmpty())
        assertTrue(old.copy(days = setOf(FRIDAY)).savedOver(old, now).skips.isEmpty())
        assertTrue(six.savedOver(null, now).skips.isEmpty())
    }

    @Test fun untilReadsNaturally() {
        assertEquals("less than a minute", untilText(59_000))
        assertEquals("1 min", untilText(60_000))
        assertEquals("2 min", untilText(60_001))
        assertEquals("7 h", untilText(7 * 60 * MINUTE))
        assertEquals("7 h 20 min", untilText(440 * MINUTE))
        assertEquals("1 day 1 h", untilText(25 * 60 * MINUTE))
        assertEquals("3 days", untilText(72 * 60 * MINUTE))
    }

    @Test fun volumeClimbsDropsOnTapsAndIsSilentInACall() {
        assertTrue(loudness(0, null, false) in 0.05f..0.2f)
        assertTrue(loudness(10_000, null, false) < loudness(20_000, null, false))
        assertEquals(1f, loudness(30_000, null, false), 0f)
        assertEquals(1f, loudness(600_000, null, false), 0f)
        assertTrue(loudness(60_000, 19_999, false) < 0.25f)
        assertEquals(1f, loudness(60_000, 20_000, false), 0f)
        // Tapping never makes the first, quiet seconds louder.
        assertEquals(loudness(0, null, false), loudness(0, 0, false), 0f)
        assertEquals(0f, loudness(60_000, null, true), 0f)
    }
}
