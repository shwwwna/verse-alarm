package com.bysnstudio.versealarm.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bysnstudio.versealarm.R
import java.util.Date
import kotlinx.coroutines.delay

/** Always dark, to avoid a flash of white at 6am. */
@Composable
fun RingScreen(snoozesLeft: Int, onSnooze: () -> Unit, onStop: () -> Unit) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = Date()
        }
    }
    VerseAlarmTheme(dark = true) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.safeDrawingPadding().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Spacer(Modifier.weight(1f))
                Text(DateFormat.getTimeFormat(context).format(now), fontSize = 64.sp)
                Spacer(Modifier.weight(1f))
                if (snoozesLeft > 0) {
                    Button(onSnooze, Modifier.fillMaxWidth().height(96.dp)) {
                        Text(stringResource(R.string.snooze), style = MaterialTheme.typography.headlineSmall)
                    }
                    Text(pluralStringResource(R.plurals.snoozes_left, snoozesLeft, snoozesLeft))
                }
                OutlinedButton(onStop, Modifier.fillMaxWidth().height(72.dp)) {
                    Text(stringResource(R.string.stop), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
