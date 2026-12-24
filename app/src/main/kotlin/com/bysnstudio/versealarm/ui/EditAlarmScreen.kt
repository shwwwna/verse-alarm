package com.bysnstudio.versealarm.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.nextRing
import com.bysnstudio.versealarm.alarm.untilText
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

class EditActions(
    val save: (Alarm) -> Unit = {},
    val delete: (() -> Unit)? = null,
    val back: () -> Unit = {},
    /** Opens the phone's sound picker, then calls back with a file and a title, or not at all. */
    val pickSound: (onPicked: (String, String) -> Unit) -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditAlarmScreen(alarm: Alarm, isNew: Boolean, now: ZonedDateTime, actions: EditActions) {
    var draft by remember { mutableStateOf(alarm) }
    var confirmDelete by remember { mutableStateOf(false) }
    val clock = rememberTimePickerState(alarm.time.hour, alarm.time.minute, DateFormat.is24HourFormat(LocalContext.current))
    val edited = draft.copy(time = LocalTime.of(clock.hour, clock.minute))

    Column(Modifier.fillMaxSize()) {
        TitleBar(if (isNew) "New alarm" else "Edit alarm", onBack = actions.back) {
            if (actions.delete != null) TextButton({ confirmDelete = true }) { Text("Delete") }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            Arrangement.spacedBy(20.dp),
        ) {
            TimePicker(clock, Modifier.align(Alignment.CenterHorizontally))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionTitle("Repeat")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (day in weekOrder()) {
                        val full = day.getDisplayName(TextStyle.FULL, Locale.getDefault())
                        FilterChip(
                            day in draft.days,
                            { draft = draft.copy(days = if (day in draft.days) draft.days - day else draft.days + day) },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = full },
                        )
                    }
                }
                if (!draft.repeats) Quiet("No days picked, so it rings once.")
            }

            SwitchRow(
                "Fill in a verse to stop it", if (draft.verse) null else "Off, so it has a plain Stop button.", draft.verse,
            ) { draft = draft.copy(verse = it) }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionTitle("Sound")
                Text(draft.soundName ?: "Bell", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuietButton("Pick a phone sound") {
                        actions.pickSound { file, name -> draft = draft.copy(soundFile = file, soundName = name) }
                    }
                    if (draft.soundFile != null) QuietButton("Use the bell") {
                        draft = draft.copy(soundFile = null, soundName = null)
                    }
                }
                Text("Volume ${draft.volume}%", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
                Slider(
                    draft.volume.toFloat(), { draft = draft.copy(volume = (it / 10).roundToInt() * 10) },
                    Modifier.semantics { contentDescription = "Volume" }, valueRange = 20f..100f, steps = 7,
                )
                Quiet("Starts quiet and reaches this level after 30 seconds.")
                SwitchRow("Vibrate", null, draft.vibrate) { draft = draft.copy(vibrate = it) }
            }

            OutlinedTextField(
                draft.label, { draft = draft.copy(label = it.take(40)) }, Modifier.fillMaxWidth(),
                label = { Text("Name (optional)") }, singleLine = true,
            )
        }
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            nextRing(edited.copy(enabled = true, date = null), now)?.let {
                Quiet("Rings in ${untilText(it.toInstant().toEpochMilli() - now.toInstant().toEpochMilli())}")
            }
            BigButton("Save", Modifier.fillMaxWidth()) { actions.save(edited) }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this alarm?") },
        confirmButton = { TextButton({ confirmDelete = false; actions.delete?.invoke() }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Keep it") } },
    )
}

@Composable
private fun Quiet(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun SwitchRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (detail != null) Quiet(detail)
    }
    Switch(checked, null)
}
