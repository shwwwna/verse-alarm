package com.bysnstudio.versealarm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.bysnstudio.versealarm.alarm.Alarm
import com.bysnstudio.versealarm.alarm.RingActivity
import com.bysnstudio.versealarm.data.Check
import com.bysnstudio.versealarm.data.PhoneCheck
import com.bysnstudio.versealarm.data.Sounds
import com.bysnstudio.versealarm.data.Verse
import com.bysnstudio.versealarm.ui.AlarmListActions
import com.bysnstudio.versealarm.ui.AlarmListScreen
import com.bysnstudio.versealarm.ui.AppIcon
import com.bysnstudio.versealarm.ui.EditActions
import com.bysnstudio.versealarm.ui.EditAlarmScreen
import com.bysnstudio.versealarm.ui.SetupActions
import com.bysnstudio.versealarm.ui.SetupScreen
import com.bysnstudio.versealarm.ui.PracticeScreen
import com.bysnstudio.versealarm.ui.VerseAlarmTheme
import com.bysnstudio.versealarm.ui.VerseScreen
import com.bysnstudio.versealarm.ui.VersesScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

private enum class Tab(val label: String, val icon: Int) {
    ALARMS("Alarms", R.drawable.ic_alarm),
    VERSES("Verses", R.drawable.ic_book),
    PHONE("Phone check", R.drawable.ic_phone),
}

private const val NOTHING = -1
private const val NEW = 0

class MainActivity : ComponentActivity() {
    private var checks by mutableStateOf(emptyMap<Check, Boolean>())
    private var onSound: ((String, String) -> Unit)? = null

    private val askNotifications = registerForActivityResult(RequestPermission()) { checks = PhoneCheck.run(this) }
    private val soundPicker = registerForActivityResult(StartActivityForResult()) { result ->
        val uri = result.data?.let {
            IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } ?: return@registerForActivityResult
        lifecycleScope.launch {
            val copy = withContext(Dispatchers.IO) { Sounds.import(applicationContext, uri) }
            if (copy != null) onSound?.invoke(copy.first, copy.second)
            else Toast.makeText(this@MainActivity, "Can't read that sound. Pick another one.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { VerseAlarmTheme { Surface(Modifier.fillMaxSize()) { Main() } } }
    }

    override fun onResume() {
        super.onResume()
        checks = PhoneCheck.run(this)
        // Also brings alarms back after a force stop.
        app.scheduler.scheduleAll()
        if (app.ringer.active) startActivity(RingActivity.intent(this))
    }

    @Composable
    private fun Main() {
        var tab by rememberSaveable { mutableStateOf(Tab.ALARMS) }
        var editing by rememberSaveable { mutableStateOf(NOTHING) }
        var fullScreen by remember { mutableStateOf(false) }
        var now by remember { mutableStateOf(ZonedDateTime.now()) }
        LaunchedEffect(Unit) { while (true) { delay(1_000); now = ZonedDateTime.now() } }

        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.weight(1f)) {
                when {
                    editing != NOTHING -> {
                        BackHandler { editing = NOTHING }
                        key(editing) { Editor(editing, now) { editing = NOTHING } }
                    }
                    tab == Tab.ALARMS -> AlarmListScreen(
                        app.alarms.alarms, now, checks.count { !it.value },
                        AlarmListActions(
                            add = { editing = NEW },
                            edit = { editing = it.id },
                            switch = { alarm, on ->
                                app.scheduler.put(if (on) alarm.turnedOn(ZonedDateTime.now()) else alarm.turnedOff())
                                if (on) askForNotifications()
                            },
                            finishNow = { app.ringer.launch(it.id) },
                            skip = { alarm, on -> app.scheduler.put(if (on) alarm.skippingNext(ZonedDateTime.now()) else alarm.copy(skips = emptySet())) },
                            openSetup = { tab = Tab.PHONE },
                        ),
                    )
                    tab == Tab.VERSES -> Verses(back = { tab = Tab.ALARMS }, onFullScreen = { fullScreen = it })
                    else -> {
                        BackHandler { tab = Tab.ALARMS }
                        SetupScreen(
                            checks, PhoneCheck.strictMaker, app.ringLog.entries,
                            SetupActions(
                                fix = { if (it != Check.NOTIFICATIONS || !askForNotifications()) PhoneCheck.openFix(this@MainActivity, it) },
                                openMakerSettings = { PhoneCheck.openMakerSettings(this@MainActivity) },
                                test = { app.scheduler.test() },
                            ),
                        )
                    }
                }
            }
            if (editing == NOTHING && !fullScreen) NavigationBar {
                for (t in Tab.entries) NavigationBarItem(
                    tab == t, { tab = t }, icon = { AppIcon(t.icon, null) }, label = { Text(t.label) },
                )
            }
        }
    }

    @Composable
    private fun Verses(back: () -> Unit, onFullScreen: (Boolean) -> Unit) {
        val verses by produceState(emptyList<Verse>()) { value = withContext(Dispatchers.IO) { app.verses } }
        var open by rememberSaveable { mutableStateOf<String?>(null) }
        var practising by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(open) { onFullScreen(open != null) }
        DisposableEffect(Unit) { onDispose { onFullScreen(false) } }
        BackHandler { if (practising) practising = false else if (open != null) open = null else back() }
        if (verses.isEmpty()) return

        val store = app.progress
        val learning = store.learning(verses)
        // A review can be due on the day of the next alarm but not yet today.
        val nextDay = app.alarms.alarms.filter { it.verse }.mapNotNull { it.dueAt }.minOrNull()
            ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() } ?: LocalDate.now().plusDays(1)
        val next = store.forDay(nextDay, verses)
        val verse = verses.find { it.ref == open }
        val list = rememberSaveableStateHolder()
        when {
            // Keeps the search and scroll position while a verse is open.
            verse == null -> list.SaveableStateProvider("list") {
                VersesScreen(verses, learning, next, store.progress, store.translation, store::use) { open = it.ref }
            }
            practising -> PracticeScreen(verse, store.translation, store.of(verse.ref).level, verses) { practising = false }
            else -> VerseScreen(
                verse, store.translation, store.of(verse.ref), isLearning = verse == learning, next,
                onLearn = { store.choose(verse.ref) }, onPractice = { practising = true }, onBack = { open = null },
            )
        }
    }

    @Composable
    private fun Editor(id: Int, now: ZonedDateTime, close: () -> Unit) {
        val existing = remember { app.alarms.find(id) }
        val start = remember { existing ?: Alarm(app.alarms.newId(), LocalTime.of(6, 0)) }
        EditAlarmScreen(
            start, isNew = existing == null, now,
            EditActions(
                save = {
                    app.scheduler.put(it.savedOver(existing, ZonedDateTime.now()))
                    Sounds.deleteUnused(this, app.alarms.alarms.mapNotNull { a -> a.soundFile }.toSet())
                    close()
                    askForNotifications()
                },
                delete = existing?.let { { app.scheduler.remove(it.id); close() } },
                back = close,
                pickSound = { onPicked ->
                    onSound = onPicked
                    val picker = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                    runCatching { soundPicker.launch(picker) }
                        .onFailure { Toast.makeText(this, "This phone has no sound picker.", Toast.LENGTH_LONG).show() }
                },
            ),
        )
    }

    /** Shows Android's own question, once. After that Android ignores it, so false means: open the settings instead. */
    private fun askForNotifications(): Boolean {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return false
        val prefs = getPreferences(MODE_PRIVATE)
        if (prefs.getBoolean("asked", false) && !shouldShowRequestPermissionRationale(permission)) return false
        prefs.edit { putBoolean("asked", true) }
        askNotifications.launch(permission)
        return true
    }
}
