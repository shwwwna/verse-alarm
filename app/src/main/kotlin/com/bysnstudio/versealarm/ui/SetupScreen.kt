package com.bysnstudio.versealarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.R
import com.bysnstudio.versealarm.alarm.untilText
import com.bysnstudio.versealarm.data.Check
import com.bysnstudio.versealarm.data.Maker
import com.bysnstudio.versealarm.data.RingEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SetupActions(val fix: (Check) -> Unit = {}, val openMakerSettings: () -> Unit = {}, val test: () -> Unit = {})

private val Check.title get() = when (this) {
    Check.NOTIFICATIONS -> "Notifications"
    Check.FULL_SCREEN -> "Show over the lock screen"
    Check.EXACT -> "Alarms & reminders"
    Check.BATTERY -> "Unrestricted battery"
    Check.SILENCED -> "Do Not Disturb"
}

private val Check.problem get() = when (this) {
    Check.NOTIFICATIONS -> "Off. The alarm would ring, but you'd have to open the app to stop it."
    Check.FULL_SCREEN -> "Off. The alarm would ring, but the screen would stay dark."
    Check.EXACT -> "Off. Alarms can ring many minutes late."
    Check.BATTERY -> "Android may put the app to sleep. Open Battery on the next screen and choose Unrestricted."
    Check.SILENCED -> "Set to total silence, which mutes alarms too. Allow alarms, or turn it off."
}

@Composable
fun SetupScreen(checks: Map<Check, Boolean>, maker: Maker?, rings: List<RingEntry>, actions: SetupActions) {
    var testing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Phone check")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            for ((check, ok) in checks) Step(check.title, if (ok) "On" else check.problem, ok, "Fix") { actions.fix(check) }
            when (maker) {
                Maker.SAMSUNG -> Step(
                    "Never sleeping apps",
                    "Samsung puts apps to sleep, and their alarms with them. The app can't check for it. On the next screen, tap + and " +
                        "add Verse Alarm. If another screen opens, look in Settings, Battery, Background usage limits.",
                    null, "Open the list", actions.openMakerSettings,
                )
                Maker.OTHER -> Step(
                    "Autostart",
                    "Phones from this maker close apps in the background, and the app can't check for it. In the app's settings, " +
                        "allow Autostart, Background activity and Show on lock screen if you see them.",
                    null, "Open app settings", actions.openMakerSettings,
                )
                null -> {}
            }

            SectionTitle("Try it", Modifier.padding(top = 12.dp))
            Text(
                "Rings once in 10 seconds. Lock the phone right after you tap.",
                style = MaterialTheme.typography.bodyLarge,
            )
            BigButton(if (testing) "Test set. Lock the phone now" else "Ring a test alarm", Modifier.fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }) { testing = true; actions.test() }

            if (rings.isNotEmpty()) {
                SectionTitle("Your last alarms", Modifier.padding(top = 12.dp))
                for (ring in rings) RingLine(ring)
            }

            SectionTitle("Good to know", Modifier.padding(top = 12.dp))
            for (line in listOf(
                "The phone has to be on. Alarms can't switch it on.",
                "Force stop in Android's app settings cancels every alarm until you open the app again.",
                "Keep your usual alarm as a backup for the first week.",
            )) Text(line, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun RingLine(ring: RingEntry) {
    val due = Instant.ofEpochMilli(ring.dueAt).atZone(ZoneId.systemDefault())
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(
            "${due.format(DateTimeFormatter.ofPattern("EEE d MMM"))}, ${timeText(due.toLocalTime())}",
            Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            lateText(ring.lateMs), style = MaterialTheme.typography.titleSmall,
            color = if (ring.lateMs != null && ring.lateMs < ON_TIME_MS) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
        )
    }
}

private const val ON_TIME_MS = 10_000L

fun lateText(ms: Long?): String = when {
    ms == null -> "Didn't ring"
    ms < ON_TIME_MS -> "On time"
    else -> "${untilText(ms).replaceFirstChar { it.uppercase() }} late"
}

/** [ok] is null when the app has no way to know. */
@Composable
private fun Step(title: String, detail: String, ok: Boolean?, action: String, onClick: () -> Unit) = Surface(
    Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            when (ok) {
                true -> AppIcon(R.drawable.ic_check, null)
                false -> AppIcon(R.drawable.ic_warning, null)
                null -> AppIcon(R.drawable.ic_phone, null)
            }
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (ok != true) QuietButton(action, onClick = onClick)
    }
}
