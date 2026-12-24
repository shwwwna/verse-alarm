package com.bysnstudio.versealarm.alarm

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bysnstudio.versealarm.app
import com.bysnstudio.versealarm.ui.RingActions
import com.bysnstudio.versealarm.ui.RingScreen
import com.bysnstudio.versealarm.ui.VerseAlarmTheme
import kotlinx.coroutines.delay
import java.time.LocalTime

/** The ringing alarm, over the lock screen. Leaving it changes nothing: [Ringer] keeps ringing and the notification leads back. */
class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_ALARM
        if (Build.VERSION.SDK_INT < 27) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        val ringer = app.ringer
        setContent {
            val session = ringer.session
            // Over, from here or from the notification.
            LaunchedEffect(session == null) { if (session == null) finishAndRemoveTask() }
            LaunchedEffect(ringer.active, session?.stage is Stage.Finished) { keepScreenOn(ringer.active) }
            var time by remember { mutableStateOf(LocalTime.now()) }
            LaunchedEffect(Unit) { while (true) { time = LocalTime.now(); delay(1_000) } }
            // Too easy to press half asleep. Home still works.
            BackHandler(ringer.active) {}
            VerseAlarmTheme(dark = true) {
                if (session != null) RingScreen(session, time, RingActions(ringer::stop, ringer::snooze, ringer::tap, ringer::help, ringer::stop))
            }
        }
    }

    private fun keepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** The volume keys turn it down for 20 seconds, like tapping does. Muting it for good would be too easy half asleep. */
    @SuppressLint("RestrictedApi") // A false alarm: Activity.dispatchKeyEvent is public.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN && event.keyCode != KeyEvent.KEYCODE_VOLUME_UP) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) app.ringer.hush()
        return true
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, RingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
