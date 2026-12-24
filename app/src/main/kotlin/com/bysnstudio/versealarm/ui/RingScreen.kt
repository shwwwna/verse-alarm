package com.bysnstudio.versealarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.alarm.RingSession
import com.bysnstudio.versealarm.alarm.Stage
import java.time.LocalTime

class RingActions(val stop: () -> Unit = {}, val snooze: () -> Unit = {})

@Composable
fun RingScreen(session: RingSession, time: LocalTime, actions: RingActions) = Surface(Modifier.fillMaxSize()) {
    Column(Modifier.safeDrawingPadding().padding(20.dp)) {
        when (session.stage) {
            Stage.Plain -> PlainRing(session, time, actions)
        }
    }
}

@Composable
private fun PlainRing(session: RingSession, time: LocalTime, actions: RingActions) {
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(timeText(time), style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center)
            Text(session.alarm.label.ifBlank { "Alarm" }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }
        if (session.canSnooze) QuietButton("Snooze 5 min", Modifier.fillMaxWidth().heightIn(min = 64.dp), actions.snooze)
        BigButton("Stop", Modifier.fillMaxWidth().heightIn(min = 96.dp), onClick = actions.stop)
    }
}
