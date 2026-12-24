package com.bysnstudio.versealarm.alarm

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

// When alarms ring. No Android code, so it can be tested without a phone.

const val SNOOZE_MILLIS = 5 * 60_000L
const val MAX_SNOOZES = 2
const val RING_LIMIT_MILLIS = 15 * 60_000L

data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    /** Empty means ring once. */
    val days: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
    /** Percent of the phone's loudest alarm volume. */
    val volume: Int = 80,
    /** The next time this alarm is due, in epoch milliseconds. Null until scheduled. */
    val nextAt: Long? = null,
)

/**
 * The first time strictly after [after] that [alarm] should ring. A time skipped by daylight saving
 * rings that much later, and a repeated time rings only the first time round.
 */
fun nextRing(alarm: Alarm, after: Long, zone: ZoneId): Long {
    val from = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
    val time = LocalTime.of(alarm.hour, alarm.minute)
    return (0L..8L).asSequence()
        .map { from.plusDays(it) }
        .filter { alarm.days.isEmpty() || it.dayOfWeek in alarm.days }
        .map { ZonedDateTime.of(it, time, zone).toInstant().toEpochMilli() }
        .first { it > after }
}

data class Plan(val alarm: Alarm, val missed: Boolean = false)

/**
 * What to schedule for [alarm] after a reboot, update or clock change. An alarm that came due less
 * than [RING_LIMIT_MILLIS] ago keeps its past time, so it rings at once.
 * [clockChanged] recomputes a future time, so the alarm follows the local clock.
 */
fun replan(alarm: Alarm, now: Long, zone: ZoneId, clockChanged: Boolean): Plan {
    if (!alarm.enabled) return Plan(alarm.copy(nextAt = null))
    val due = alarm.nextAt
    if (due != null && due <= now) {
        if (now - due < RING_LIMIT_MILLIS) return Plan(alarm)
        return Plan(afterRinging(alarm, now, zone), missed = true)
    }
    if (due != null && !clockChanged) return Plan(alarm)
    return Plan(alarm.copy(nextAt = nextRing(alarm, now, zone)))
}

/** The alarm once [now] has passed it: a repeating one moves on, a one-time one turns off. */
fun afterRinging(alarm: Alarm, now: Long, zone: ZoneId): Alarm =
    if (alarm.days.isEmpty()) {
        alarm.copy(enabled = false, nextAt = null)
    } else {
        alarm.copy(nextAt = nextRing(alarm, now, zone))
    }

/** An alarm that has gone off and not been stopped yet. */
data class Session(
    val alarmId: Int,
    val volume: Int,
    /** When the current round of ringing began. */
    val startedAt: Long,
    val snoozesUsed: Int = 0,
    /** Null while ringing. */
    val snoozedUntil: Long? = null,
) {
    val snoozesLeft get() = MAX_SNOOZES - snoozesUsed

    fun snooze(now: Long): Session? =
        if (snoozesLeft <= 0) null
        else copy(snoozesUsed = snoozesUsed + 1, snoozedUntil = now + SNOOZE_MILLIS)

    fun expired(now: Long) = now - (snoozedUntil ?: startedAt) >= RING_LIMIT_MILLIS
}
