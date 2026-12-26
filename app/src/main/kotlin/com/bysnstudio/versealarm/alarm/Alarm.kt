package com.bysnstudio.versealarm.alarm

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

// When does an alarm ring next? No Android code in here, so all of it is tested without a phone.

const val MINUTE = 60_000L
const val SNOOZE_MS = 5 * MINUTE
const val MAX_SNOOZES = 2
/** An alarm nobody answers stops after this long. One that came due this recently while the phone was off still rings. */
const val RING_LIMIT_MS = 15 * MINUTE
/** How soon a late alarm rings once we notice it. */
const val CATCH_UP_MS = 2_000L

data class Alarm(
    val id: Int,
    val time: LocalTime,
    /** Empty means it rings once, on [date]. */
    val days: Set<DayOfWeek> = emptySet(),
    val date: LocalDate? = null,
    val enabled: Boolean = true,
    val label: String = "",
    /** Percent of the phone's full alarm volume. */
    val volume: Int = 80,
    val vibrate: Boolean = true,
    /** True: fill in a verse to stop it. False: a plain Stop button. */
    val verse: Boolean = true,
    /** A sound copied into the app's own storage, or null for the built-in bell. */
    val soundFile: String? = null,
    val soundName: String? = null,
    /** Regular ring the system has been asked for, in epoch milliseconds. Still set after that moment means it never rang. */
    val pendingAt: Long? = null,
    val snoozeUntil: Long? = null,
    /** Snoozes used so far. Goes back to 0 at the next regular ring, see [started]. */
    val snoozes: Int = 0,
    /** Days this repeating alarm stays quiet. */
    val skips: Set<LocalDate> = emptySet(),
) {
    val repeats get() = days.isNotEmpty()
    val snoozed get() = snoozeUntil != null
    /** What the switch in the list shows: a one-time alarm is already off while it is snoozed. */
    val on get() = enabled || snoozed
    val dueAt get() = snoozeUntil ?: pendingAt

    /** Off, with any snooze dropped. */
    fun turnedOff() = copy(enabled = false, date = null, pendingAt = null, snoozeUntil = null, snoozes = 0, skips = emptySet())

    /** On, starting fresh from [now]. A one-time alarm gets the next date that has this time ahead of it. */
    fun turnedOn(now: ZonedDateTime): Alarm {
        val fresh = turnedOff().copy(enabled = true)
        return fresh.copy(date = if (repeats) null else nextRing(fresh, now)?.toLocalDate())
    }

    /** Saved over [old] in the editor. Skipped days survive a new name or sound, but not a new time or other weekdays. */
    fun savedOver(old: Alarm?, now: ZonedDateTime): Alarm =
        turnedOn(now).copy(skips = old?.skips?.takeIf { old.time == time && old.days == days }.orEmpty())

    /** Leaves out the next regular ring as well. */
    fun skippingNext(now: ZonedDateTime): Alarm =
        if (repeats) copy(skips = skips + setOfNotNull(nextRing(this, now)?.toLocalDate())) else this

    /** The skipped days still ahead, in order. */
    fun skipping(now: ZonedDateTime): List<LocalDate> =
        if (enabled) skips.filter { ZonedDateTime.of(it, time, now.zone) > now }.sorted() else emptyList()
}

/**
 * The first moment strictly after [now] that [alarm] should ring, ignoring snoozes, or null if there is none.
 * On the day clocks go forward, a time that doesn't exist rings as late as the clocks moved (2:30 becomes 3:30, the same
 * amount of sleep). On the day they go back, a time that happens twice rings the first time only.
 */
fun nextRing(alarm: Alarm, now: ZonedDateTime): ZonedDateTime? {
    fun on(day: LocalDate) = ZonedDateTime.of(day, alarm.time, now.zone)
    if (!alarm.enabled) return null
    if (!alarm.repeats && alarm.date != null) return on(alarm.date).takeIf { it > now }
    val today = now.toLocalDate()
    // A weekly alarm needs one more week for each day it skips.
    return (0L..7L * (alarm.skips.size + 1)).map { today.plusDays(it) }
        .filter { !alarm.repeats || it.dayOfWeek in alarm.days && it !in alarm.skips }
        .map(::on).firstOrNull { it > now }
}

/** What to ask the system for. [missedAt] is set when the alarm should have rung and it is too late to do it now. */
data class Plan(val alarm: Alarm, val ringAt: Long?, val missedAt: Long?)

fun plan(alarm: Alarm, now: ZonedDateTime): Plan {
    val nowMs = now.toInstant().toEpochMilli()
    val late = alarm.dueAt?.let { nowMs - it } ?: -1

    // Due while the phone was off or restarting. dueAt stays as it is, so planning again gives the same answer.
    if (late in 0..RING_LIMIT_MS) return Plan(alarm, nowMs + CATCH_UP_MS, null)

    // A snooze can only end up further away than this if someone moved the clock back.
    val snooze = alarm.snoozeUntil?.takeIf { late < 0 }?.coerceAtMost(nowMs + SNOOZE_MS)
    val next = nextRing(alarm, now)?.toInstant()?.toEpochMilli()
    val planned = alarm.copy(
        // A one-time alarm whose moment has passed is finished.
        enabled = alarm.enabled && next != null,
        pendingAt = next,
        snoozeUntil = snooze,
        skips = alarm.skips.filter { it >= now.toLocalDate() }.toSet(),
    )
    val missed = when {
        // Over a day late is more likely a wrong clock being corrected than a missed alarm.
        late > RING_LIMIT_MS -> alarm.dueAt.takeIf { late < 24 * 60 * MINUTE }
        // The time zone changed and skipped past a one-time alarm.
        alarm.enabled && next == null && alarm.date != null ->
            ZonedDateTime.of(alarm.date, alarm.time, now.zone).toInstant().toEpochMilli().takeIf { nowMs - it < 24 * 60 * MINUTE }
        else -> null
    }
    return Plan(planned, snooze ?: next, missed)
}

/** The alarm once it has started ringing: nothing outstanding, and not rung twice if the clock steps back a moment. */
fun started(alarm: Alarm, now: ZonedDateTime): Alarm {
    val due = alarm.pendingAt?.let { Instant.ofEpochMilli(it).atZone(now.zone) }
    val from = if (due != null && due > now) due else now
    val next = if (alarm.repeats) nextRing(alarm, from)?.toInstant()?.toEpochMilli() else null
    return alarm.copy(
        enabled = alarm.enabled && alarm.repeats,
        date = null,
        pendingAt = next,
        snoozeUntil = null,
        snoozes = if (alarm.snoozed) alarm.snoozes else 0,
    )
}

/** "7 h 20 min", "3 days 2 h", "less than a minute". Rounds up, so 7:00 is never said to be "9 min" away at 6:50:30. */
fun untilText(ms: Long): String {
    val minutes = (ms + MINUTE - 1) / MINUTE
    val (d, h, m) = Triple(minutes / (24 * 60), minutes / 60 % 24, minutes % 60)
    return when {
        ms < MINUTE -> "less than a minute"
        d > 0 -> listOfNotNull(if (d == 1L) "1 day" else "$d days", "$h h".takeIf { h > 0 }).joinToString(" ")
        h > 0 -> listOfNotNull("$h h", "$m min".takeIf { m > 0 }).joinToString(" ")
        else -> "$m min"
    }
}
