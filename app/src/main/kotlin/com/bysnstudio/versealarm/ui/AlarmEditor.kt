package com.bysnstudio.versealarm.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.R
import com.bysnstudio.versealarm.alarm.Alarm
import java.time.DayOfWeek
import kotlin.math.roundToInt

/** [isNew] hides Delete. Saving always turns the alarm on. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditor(
    alarm: Alarm,
    isNew: Boolean,
    onSave: (Alarm) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val time = rememberTimePickerState(alarm.hour, alarm.minute, DateFormat.is24HourFormat(context))
    var days by rememberSaveable { mutableStateOf(alarm.days.map { it.value }.toSet().toIntArray()) }
    var volume by rememberSaveable { mutableStateOf(alarm.volume.toFloat()) }
    BackHandler(onBack = onCancel)
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TimePicker(time)
            Text(stringResource(R.string.repeat))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                weekDays().forEach { day ->
                    FilterChip(
                        selected = day.value in days,
                        onClick = {
                            days = if (day.value in days) {
                                days.filter { it != day.value }.toIntArray()
                            } else {
                                days + day.value
                            }
                        },
                        label = { Text(day.short()) },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }
            val volumeLabel = stringResource(R.string.volume)
            Text(volumeLabel)
            Slider(
                volume,
                { volume = it },
                Modifier.semantics { contentDescription = volumeLabel },
                valueRange = 10f..100f,
            )
            Button(
                onClick = {
                    onSave(
                        alarm.copy(
                            hour = time.hour,
                            minute = time.minute,
                            days = days.map { DayOfWeek.of(it) }.toSet(),
                            volume = volume.roundToInt(),
                            enabled = true,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(stringResource(R.string.save)) }
            TextButton(onCancel) { Text(stringResource(R.string.cancel)) }
            if (!isNew) TextButton(onDelete) { Text(stringResource(R.string.delete)) }
        }
    }
}
