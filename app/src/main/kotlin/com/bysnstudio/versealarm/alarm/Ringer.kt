package com.bysnstudio.versealarm.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import com.bysnstudio.versealarm.R
import com.bysnstudio.versealarm.data.Store
import kotlin.math.roundToInt

private const val RAMP_SECONDS = 30
private const val QUIETEST = 0.1f

/** Sound and vibration. Call [tick] once a second while ringing. */
class Ringer(private val context: Context, private val volume: Int) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val store = Store(context)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .build()

    private var player: MediaPlayer? = null
    private var seconds = 0

    fun start() {
        vibrate()
        raiseAlarmVolume()
        if (inCall()) return
        audio.requestAudioFocus(focus)
        play()
    }

    fun tick() {
        seconds++
        if (inCall()) {
            player?.let { if (it.isPlaying) it.pause() }
            return
        }
        val current = player
        when {
            current == null -> play()
            !current.isPlaying -> {
                runCatching { current.start() }
                // Still silent: something is wrong with that sound, so use ours.
                if (!current.isPlaying) play(bundledOnly = true)
            }
        }
        applyRamp()
    }

    fun stop() {
        vibrator.cancel()
        release()
        audio.abandonAudioFocusRequest(focus)
        store.volumeBefore?.let { setAlarmVolume(it) }
        store.volumeBefore = null
    }

    private fun inCall() = audio.mode != AudioManager.MODE_NORMAL

    /** The phone's own alarm sound, or ours if that can't be read (as before the first unlock). */
    private fun play(bundledOnly: Boolean = false) {
        release()
        val system = if (bundledOnly) null else runCatching {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
        }.getOrNull()
        player = system?.let { uri -> open { setDataSource(context, uri) } }
            ?: open {
                context.resources.openRawResourceFd(R.raw.fallback_alarm).use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            }
        applyRamp()
        runCatching { player?.start() }.onFailure { Log.e("VerseAlarm", "Could not play", it) }
    }

    private fun open(source: MediaPlayer.() -> Unit): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(attributes)
            player.source()
            player.isLooping = true
            player.setOnErrorListener { _, what, extra ->
                Log.e("VerseAlarm", "Player error $what $extra")
                play(bundledOnly = true)
                true
            }
            player.prepare()
            player
        } catch (e: Exception) {
            Log.e("VerseAlarm", "Could not open the alarm sound", e)
            player.release()
            null
        }
    }

    private fun release() {
        player?.release()
        player = null
    }

    private fun applyRamp() {
        val level = QUIETEST + (1 - QUIETEST) * (seconds.toFloat() / RAMP_SECONDS).coerceAtMost(1f)
        player?.setVolume(level, level)
    }

    private fun raiseAlarmVolume() {
        if (store.volumeBefore == null) store.volumeBefore = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        setAlarmVolume((max * volume / 100f).roundToInt().coerceAtLeast(1))
    }

    private fun setAlarmVolume(level: Int) {
        // Some phones refuse this during Do Not Disturb.
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, level, 0) }
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 500, 700), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            vibrator.vibrate(effect, attributes)
        }
    }
}
