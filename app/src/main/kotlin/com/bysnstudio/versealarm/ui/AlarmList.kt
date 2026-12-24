package com.bysnstudio.versealarm.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bysnstudio.versealarm.R
import com.bysnstudio.versealarm.alarm.Alarm
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** A thing the phone needs allowed before alarms can be trusted. */
data class Fix(val text: Int, val action: () -> Unit)

fun weekDays(): List<DayOfWeek> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    return (0L..6L).map { first.plus(it) }
}

fun DayOfWeek.short(): String = getDisplayName(TextStyle.SHORT, Locale.getDefault())

@Composable
fun AlarmList(
    alarms: List<Alarm>,
    snoozedUntil: Long?,
    fixes: List<Fix>,
    onAdd: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onCancelSnooze: () -> Unit,
) {
    val context = LocalContext.current
    val timeFormat = DateFormat.getTimeFormat(context)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.app_name),
                Modifier.padding(vertical = 16.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (snoozedUntil != null) item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.snoozed_until, timeFormat.format(Date(snoozedUntil))))
                            TextButton(onCancelSnooze) { Text(stringResource(R.string.stop_alarm)) }
                        }
                    }
                }
                items(fixes) { fix ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(fix.text))
                            TextButton(fix.action) { Text(stringResource(R.string.allow)) }
                        }
                    }
                }
                if (alarms.isEmpty()) item { Text(stringResource(R.string.no_alarms)) }
                items(alarms, key = { it.id }) { alarm ->
                    val time = timeOf(context, alarm.hour, alarm.minute)
                    val label = stringResource(R.string.alarm_switch, time)
                    Card(onClick = { onEdit(alarm) }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(time, fontSize = 40.sp)
                                Text(repeatText(alarm.days))
                                alarm.nextAt?.let {
                                    val day = DateFormat.format("EEE", it).toString()
                                    Text(
                                        stringResource(R.string.next_ring, day, timeFormat.format(Date(it))),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            Switch(
                                alarm.enabled,
                                { onToggle(alarm, it) },
                                Modifier.semantics { contentDescription = label },
                            )
                        }
                    }
                }
            }
            Button(onAdd, Modifier.fillMaxWidth().padding(vertical = 12.dp).height(56.dp)) {
                Text(stringResource(R.string.add_alarm))
            }
        }
    }
}

private fun timeOf(context: android.content.Context, hour: Int, minute: Int): String {
    val calendar = Calendar.getInstance()
    calendar.set(2000, Calendar.JANUARY, 1, hour, minute)
    return DateFormat.getTimeFormat(context).format(calendar.time)
}

@Composable
private fun repeatText(days: Set<DayOfWeek>): String = when (days.size) {
    0 -> stringResource(R.string.once)
    7 -> stringResource(R.string.every_day)
    else -> weekDays().filter { it in days }.joinToString(" ") { it.short() }
}
