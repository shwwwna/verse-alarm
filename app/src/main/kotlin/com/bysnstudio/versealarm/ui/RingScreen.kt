package com.bysnstudio.versealarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.bysnstudio.versealarm.puzzle.Progress
import java.time.LocalTime

class RingActions(
    val stop: () -> Unit = {},
    val snooze: () -> Unit = {},
    val tap: (Int) -> Unit = {},
    val help: () -> Unit = {},
    val close: () -> Unit = {},
)

@Composable
fun RingScreen(session: RingSession, time: LocalTime, actions: RingActions) = Surface(Modifier.fillMaxSize()) {
    Column(Modifier.safeDrawingPadding().padding(20.dp)) {
        when (val stage = session.stage) {
            // The way out is there before the verse is.
            Stage.Loading -> {
                BigTime(session, time, Modifier.weight(1f))
                WaysOut(session, actions)
            }
            Stage.Plain -> {
                BigTime(session, time, Modifier.weight(1f))
                if (session.canSnooze) QuietButton("Snooze 5 min", Modifier.fillMaxWidth().padding(vertical = 16.dp).heightIn(min = 64.dp), actions.snooze)
                BigButton("Stop", Modifier.fillMaxWidth().heightIn(min = 96.dp), onClick = actions.stop)
            }
            is Stage.Solving -> {
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Text(timeText(time), style = MaterialTheme.typography.displaySmall)
                    Text(session.alarm.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End)
                }
                PuzzleView(if (stage.review) "${stage.ref} · Review" else stage.ref, stage.game, session.helpReady, actions.tap, actions.help, Modifier.weight(1f))
                WaysOut(session, actions)
            }
            is Stage.Finished -> {
                FullVerse(stage.ref, stage.text, Modifier.weight(1f))
                if (stage.progress != null) Text(
                    nextStep(stage.progress), Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BigButton("Good morning", Modifier.fillMaxWidth().heightIn(min = 72.dp), onClick = actions.close)
            }
        }
    }
}

@Composable
private fun BigTime(session: RingSession, time: LocalTime, modifier: Modifier) =
    Column(modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(timeText(time), style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center)
        Text(session.alarm.label.ifBlank { "Alarm" }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }

@Composable
private fun WaysOut(session: RingSession, actions: RingActions) =
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        if (session.canSnooze) QuietButton("Snooze", Modifier.weight(1f), actions.snooze)
        HoldToStop(actions.stop, Modifier.weight(1f))
    }

@Composable
fun FullVerse(ref: String, text: String, modifier: Modifier = Modifier) =
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Text(text, style = MaterialTheme.typography.headlineMedium)
        Text(ref, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
    }

/** What happens with this verse from here. */
fun nextStep(p: Progress): String = when {
    p.learned && p.reviews == 0 -> "Learned. The next verse starts tomorrow. This one comes back in about ${p.gap} days."
    p.learned -> "Comes back in about ${p.gap} days."
    p.clean > 0 -> "Level ${p.level} of 4. One more morning without a mistake moves you up."
    else -> "Level ${p.level} of 4. Two mornings without a mistake move you up."
}
