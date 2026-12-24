package com.bysnstudio.versealarm.alarm

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.bysnstudio.versealarm.R
import com.bysnstudio.versealarm.data.Sounds

/** Loops the chosen sound. If it's missing, broken or slow to start, loops the built-in bell instead. */
class SoundPlayer(private val context: Context, private val file: String?) {
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var volume = 1f
    private var playing = false

    fun start(volume: Float) {
        this.volume = volume
        val chosen = file?.let { Sounds.file(context, it) }?.takeIf { it.length() > 0 }
        if (chosen == null) return bell()
        main.postDelayed(giveUp, 3_000)
        play({ setDataSource(chosen.path) }, onFail = ::bell)
    }

    fun volume(v: Float) {
        volume = v
        runCatching { player?.setVolume(v, v) }
    }

    fun stop() {
        main.removeCallbacks(giveUp)
        player?.runCatching { release() }
        player = null
    }

    private val giveUp = Runnable { if (!playing) bell() }

    private fun bell() {
        stop()
        val uri = Uri.parse("android.resource://${context.packageName}/${R.raw.bell}")
        play({ setDataSource(context, uri) }, onFail = { Log.e("SoundPlayer", "Even the built-in bell failed") })
    }

    private fun play(source: MediaPlayer.() -> Unit, onFail: () -> Unit) {
        val p = MediaPlayer()
        player = p
        try {
            p.setAudioAttributes(ALARM_AUDIO)
            p.source()
            p.isLooping = true
            p.setVolume(volume, volume)
            p.setOnPreparedListener { if (player === p) { p.setVolume(volume, volume); p.start(); playing = true } }
            p.setOnErrorListener { _, what, extra ->
                Log.e("SoundPlayer", "Playback error $what/$extra")
                if (player === p) onFail()
                true
            }
            p.prepareAsync()
        } catch (e: Exception) {
            Log.e("SoundPlayer", "Can't play", e)
            onFail()
        }
    }
}
