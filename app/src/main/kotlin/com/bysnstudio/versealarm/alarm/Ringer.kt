package com.bysnstudio.versealarm.alarm

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.bysnstudio.versealarm.App
import com.bysnstudio.versealarm.data.RingRecord
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.math.ceil

/** What the ring screen shows. */
data class RingSession(
    val alarm: Alarm,
    /** On the clock that never jumps, SystemClock.elapsedRealtime. */
    val startedAt: Long,
    val stage: Stage,
    val canSnooze: Boolean,
) {
    val isTest get() = alarm.id == TEST_ID
}

sealed interface Stage {
    /** A Stop button and nothing else. */
    data object Plain : Stage
}

private const val TICK_MS = 1_000L
private const val WATCHDOG_MS = MINUTE

/** One ring from start to finish: sound, vibration, volume, snooze, time limit. Main thread only. */
class Ringer(private val app: App) {
    var session: RingSession? by mutableStateOf(null)
        private set
    var active = false
        private set

    private val main = Handler(Looper.getMainLooper())
    private val audio = app.getSystemService(AudioManager::class.java)
    @Suppress("DEPRECATION") // The replacement needs Android 12.
    private val vibrator = app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    private val wakeLock = app.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VerseAlarm:ring").apply { setReferenceCounted(false) }
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(ALARM_AUDIO).build()
    private var player: SoundPlayer? = null
    private var lastTap: Long? = null
    private var ticks = 0

    fun alarmFor(id: Int): Alarm = app.alarms.find(id) ?: Alarm(TEST_ID, LocalTime.now(), label = "Test alarm")

    fun canSnooze(alarm: Alarm) = alarm.id != TEST_ID && alarm.snoozes < MAX_SNOOZES

    /** From a receiver: stay awake and hand over to the service, which is what may play sound in the background. */
    fun launch(id: Int) {
        wakeLock.acquire(RING_LIMIT_MS + MINUTE)
        val intent = Intent(app, RingService::class.java).setAction(RingService.START).putExtra(AlarmReceiver.ID, id)
        try {
            ContextCompat.startForegroundService(app, intent)
        } catch (e: Exception) {
            Log.e("Ringer", "No service, ringing without it", e)
            start(id)
        }
    }

    fun start(id: Int) {
        if (active) {
            // A second alarm while one is ringing: one verse answers both.
            if (id != session?.alarm?.id) markStarted(id)
            return
        }
        active = true
        val alarm = alarmFor(id)
        val now = System.currentTimeMillis()
        // Set if this ring was cut short and is being picked up again. An old leftover must not count against a new ring.
        val left = app.alarms.ring
        val record = left?.takeIf { it.alarmId == id && now - it.startedAt in 0 until RING_LIMIT_MS }
        val already = record?.let { now - it.startedAt } ?: 0

        // Sound first. Nothing that could fail comes before it.
        wakeLock.acquire(RING_LIMIT_MS + MINUTE)
        lastTap = null
        ticks = 0
        audio.requestAudioFocus(focus)
        player = SoundPlayer(app, alarm.soundFile).also { it.start(loudness(0, null, inCall())) }
        if (alarm.vibrate || inCall()) vibrate()

        val started = SystemClock.elapsedRealtime() - already
        app.alarms.ring = (record ?: RingRecord(id, now)).copy(restoreVolume = left?.restoreVolume ?: streamVolume())
        setStreamVolume(ceil(alarm.volume / 100f * audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)).toInt())
        app.scheduler.resumeRingIn(WATCHDOG_MS)
        markStarted(id)
        Notices.cancelSnoozed(app, id)

        session = RingSession(alarmFor(id), started, Stage.Plain, canSnooze(alarmFor(id)))
        main.postDelayed(tick, TICK_MS)
        // Works when the app is already on screen. Otherwise the notification opens it.
        runCatching { app.startActivity(RingActivity.intent(app)) }
    }

    private fun markStarted(id: Int) {
        val alarm = app.alarms.find(id) ?: return
        app.scheduler.put(started(alarm, ZonedDateTime.now()))
    }

    private val tick = object : Runnable {
        override fun run() {
            val s = session ?: return
            val elapsed = SystemClock.elapsedRealtime() - s.startedAt
            if (elapsed >= RING_LIMIT_MS) return timeOut(s)
            player?.volume(loudness(elapsed, lastTap?.let { SystemClock.elapsedRealtime() - it }, inCall()))
            if (++ticks % 20 == 0) app.scheduler.resumeRingIn(WATCHDOG_MS)
            main.postDelayed(this, TICK_MS)
        }
    }

    /** Someone is awake and working on it: turn it down for a while. */
    fun hush() {
        lastTap = SystemClock.elapsedRealtime()
        val s = session ?: return
        player?.volume(loudness(lastTap!! - s.startedAt, 0, inCall()))
    }

    fun stop() {
        silence()
        session = null
    }

    fun snooze() {
        val s = session?.takeIf { active && it.canSnooze } ?: return
        silence()
        session = null
        val alarm = app.alarms.find(s.alarm.id) ?: return
        val snoozed = alarm.copy(snoozeUntil = System.currentTimeMillis() + SNOOZE_MS, snoozes = alarm.snoozes + 1)
        app.scheduler.put(snoozed)
        Notices.snoozed(app, snoozed)
    }

    private fun timeOut(s: RingSession) {
        val at = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - s.startedAt)
        stop()
        Notices.missed(app, s.alarm, at, poweredOff = false)
    }

    private fun silence() {
        if (!active) return
        active = false
        main.removeCallbacks(tick)
        player?.stop()
        player = null
        vibrator.cancel()
        audio.abandonAudioFocusRequest(focus)
        app.scheduler.cancelResume()
        app.alarms.ring?.let(::putVolumeBack)
        app.alarms.ring = null
        app.stopService(Intent(app, RingService::class.java))
        if (wakeLock.isHeld) wakeLock.release()
    }

    /** The process is about to die. Any thread. */
    fun onCrash() {
        if (!active) return
        app.alarms.ring = app.alarms.ring?.copy(plain = true)
        app.scheduler.resumeRingIn(CATCH_UP_MS)
    }

    fun putVolumeBack(record: RingRecord) = record.restoreVolume?.let(::setStreamVolume) ?: Unit

    private fun streamVolume() = audio.getStreamVolume(AudioManager.STREAM_ALARM)

    // Refused in Do Not Disturb when alarms are silenced there too.
    private fun setStreamVolume(v: Int) {
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, v, 0) }
    }

    private fun inCall() = audio.mode.let {
        it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION || it == AudioManager.MODE_RINGTONE
    }

    private fun vibrate() {
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500, 1200), 0)
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION") vibrator.vibrate(effect, ALARM_AUDIO)
            }
        }
    }
}

val ALARM_AUDIO: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
