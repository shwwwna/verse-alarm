package com.bysnstudio.versealarm.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.untilText
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

class AlarmListActions(
    val add: () -> Unit = {},
    val edit: (Alarm) -> Unit = {},
    val switch: (Alarm, Boolean) -> Unit = { _, _ -> },
    val finishNow: (Alarm) -> Unit = {},
    /** True: leave out its next ring too. False: stop skipping. */
    val skip: (Alarm, Boolean) -> Unit = { _, _ -> },
    val openSetup: () -> Unit = {},
)

@Composable
fun AlarmListScreen(alarms: List<Alarm>, now: ZonedDateTime, problems: Int, actions: AlarmListActions) {
    Column(Modifier.fillMaxSize()) {
        TitleBar("Alarms")
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (problems > 0) item {
                Warning(
                    if (problems == 1) "1 phone setting can stop your alarm from ringing properly. Fix it"
                    else "$problems phone settings can stop your alarm from ringing properly. Fix them",
                    onClick = actions.openSetup,
                )
            }
            val next = alarms.filter { it.dueAt != null }.minByOrNull { it.dueAt!! }
            if (next != null) item {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Next one rings in ${untilText(next.dueAt!! - now.toInstant().toEpochMilli())}",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // A one-time alarm has a switch for this, and a snooze has to be finished.
                    if (next.repeats && !next.snoozed) TextButton({ actions.skip(next, true) }) { Text("Skip it") }
                }
            }
            if (alarms.isEmpty()) item {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 24.dp), Arrangement.spacedBy(8.dp)) {
                    Text("No alarms yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Set one a few minutes from now first, to see how it rings on this phone.",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(alarms, key = { it.id }) { AlarmCard(it, now, actions) }
        }
        BigButton("Add alarm", Modifier.fillMaxWidth().padding(16.dp), onClick = actions.add)
    }
}

@Composable
private fun AlarmCard(alarm: Alarm, now: ZonedDateTime, actions: AlarmListActions) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val time = timeText(alarm.time)
    Surface(
        { actions.edit(alarm) }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        time, style = MaterialTheme.typography.displaySmall,
                        color = if (alarm.on) MaterialTheme.colorScheme.onSurface else quiet,
                    )
                    val details = listOf(alarm.label, whenText(alarm, now.toLocalDate())).filter { it.isNotBlank() }
                    Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = quiet)
                }
                Switch(
                    alarm.on, { actions.switch(alarm, it) },
                    Modifier.semantics { contentDescription = "Alarm at $time" },
                )
            }
            val skipped = alarm.skipping(now)
            if (skipped.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${skipped.joinToString { dayText(it, now.toLocalDate()) }} skipped", Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton({ actions.skip(alarm, false) }) { Text("Don't skip") }
                }
            }
            alarm.snoozeUntil?.let {
                Text(
                    "Snoozed until ${timeText(Instant.ofEpochMilli(it).atZone(now.zone).toLocalTime())}",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                )
                QuietButton("I'm up, finish it now", Modifier.fillMaxWidth()) { actions.finishNow(alarm) }
            }
        }
    }
}

@Composable
fun timeText(time: LocalTime): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "H:mm" else "h:mm a"
    return time.format(DateTimeFormatter.ofPattern(pattern))
}

/** "Today", "Every day", "Weekdays", "Mon, Wed". */
fun whenText(alarm: Alarm, today: LocalDate, locale: Locale = Locale.getDefault()): String {
    val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    return when {
        alarm.repeats && alarm.days.size == 7 -> "Every day"
        alarm.days == weekend -> "Weekends"
        alarm.days == DayOfWeek.entries.toSet() - weekend -> "Weekdays"
        alarm.repeats -> weekOrder(locale).filter { it in alarm.days }.joinToString { it.getDisplayName(TextStyle.SHORT, locale) }
        alarm.date == null -> "Once"
        else -> dayText(alarm.date, today, locale)
    }
}

/** "Today", "Tomorrow", "Fri 25 Dec". */
fun dayText(day: LocalDate, today: LocalDate, locale: Locale = Locale.getDefault()): String = when (day) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> day.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))
}

/** The seven days, starting where weeks start here. */
fun weekOrder(locale: Locale = Locale.getDefault()): List<DayOfWeek> =
    WeekFields.of(locale).firstDayOfWeek.let { first -> (0L..6L).map { first.plus(it) } }

