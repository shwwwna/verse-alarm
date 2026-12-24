package com.bysnstudio.versealarm.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.bysnstudio.versealarm.alarm.RingService

/** Shown over the lock screen while an alarm rings. */
class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val session = RingService.ringing
            LaunchedEffect(session == null) { if (session == null) finish() }
            // Back does nothing. Home and the power button work as usual.
            BackHandler {}
            if (session != null) {
                RingScreen(session.snoozesLeft, onSnooze = { send(RingService.SNOOZE) }, onStop = { send(RingService.STOP) })
            }
        }
    }

    private fun send(action: String) {
        startService(Intent(this, RingService::class.java).setAction(action))
    }
}
