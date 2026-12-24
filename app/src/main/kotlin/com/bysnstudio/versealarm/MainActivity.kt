package com.bysnstudio.versealarm

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.RingService
import com.bysnstudio.versealarm.alarm.Scheduler
import com.bysnstudio.versealarm.data.Store
import com.bysnstudio.versealarm.ui.AlarmEditor
import com.bysnstudio.versealarm.ui.AlarmList
import com.bysnstudio.versealarm.ui.Fix
import com.bysnstudio.versealarm.ui.RingActivity
import com.bysnstudio.versealarm.ui.VerseAlarmTheme

private const val NEW = 0
private const val NONE = -1

class MainActivity : ComponentActivity() {
    /** Bumped to redraw after something outside Compose changes. */
    private var version by mutableIntStateOf(0)

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            // Android stops showing the dialog after two refusals.
            if (!granted && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            }
            version++
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        // A force stop or a refused permission can leave alarms unscheduled. Opening the app repairs them.
        Scheduler(this).rescheduleAll(clockChanged = false, ringingNow = RingService.ringing != null)
        if (RingService.ringing != null) startActivity(Intent(this, RingActivity::class.java))
        version++
    }

    @Composable
    private fun App() {
        var editing by rememberSaveable { mutableStateOf(NONE) }
        val ringing = RingService.ringing
        val store = remember { Store(this) }
        val scheduler = remember { Scheduler(this) }
        // Ringing moves alarms on, so reread when it starts or ends too.
        val alarms = remember(version, ringing) { store.alarms() }
        val snoozedUntil = remember(version, ringing) { store.session?.snoozedUntil }
        VerseAlarmTheme(isSystemInDarkTheme()) {
            val alarm = when (editing) {
                NONE -> null
                NEW -> Alarm(NEW, 6, 0)
                else -> alarms.firstOrNull { it.id == editing }
            }
            if (alarm == null) {
                AlarmList(
                    alarms = alarms,
                    snoozedUntil = snoozedUntil,
                    fixes = remember(version) { fixes() },
                    onAdd = { editing = NEW },
                    onEdit = { editing = it.id },
                    onToggle = { it, on ->
                        scheduler.save(it.copy(enabled = on))
                        version++
                    },
                    onCancelSnooze = {
                        scheduler.endSession()
                        version++
                    },
                )
            } else {
                key(alarm.id) {
                    AlarmEditor(
                        alarm = alarm,
                        isNew = editing == NEW,
                        onSave = {
                            scheduler.save(if (editing == NEW) it.copy(id = store.newId()) else it)
                            editing = NONE
                            version++
                        },
                        onDelete = {
                            scheduler.delete(alarm.id)
                            editing = NONE
                            version++
                        },
                        onCancel = { editing = NONE },
                    )
                }
            }
        }
    }

    private fun fixes(): List<Fix> = buildList {
        val notifications = getSystemService(NotificationManager::class.java)
        if (!notifications.areNotificationsEnabled()) {
            add(Fix(R.string.fix_notifications) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                }
            })
        }
        if (!Scheduler(this@MainActivity).canScheduleExact() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Fix(R.string.fix_exact) { openAppSetting(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) })
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !notifications.canUseFullScreenIntent()) {
            add(Fix(R.string.fix_full_screen) { openAppSetting(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT) })
        }
        if (!getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) {
            add(Fix(R.string.fix_battery) { openAppSetting(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) })
        }
    }

    private fun openAppSetting(action: String) =
        openSettings(Intent(action, Uri.fromParts("package", packageName, null)))

    private fun openSettings(intent: Intent) {
        // Some phones are missing a settings screen.
        runCatching { startActivity(intent) }
    }
}
