package com.spaila.ourhope.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

// Plays her own song if she chose one, otherwise a music-box tune made in code
object Music {
    private const val RATE = 22050
    var playing by mutableStateOf(false)
        private set
    private lateinit var app: Context
    private var box: AudioTrack? = null
    private var song: MediaPlayer? = null
    private var chimeTrack: AudioTrack? = null
    private var visible = false

    private val prefs get() = app.getSharedPreferences("music", Context.MODE_PRIVATE)
    private val songFile get() = File(app.filesDir, "her_song")

    fun start(context: Context) {
        app = context.applicationContext
        visible = true
        refresh()
    }

    fun stop() {
        visible = false
        refresh()
    }

    fun toggle() {
        playing = !playing
        refresh()
    }

    // Copies the chosen song into the app, so it still plays if the original is moved
    fun choose(context: Context, uri: Uri) {
        app = context.applicationContext
        Thread {
            val temp = File(app.filesDir, "her_song.tmp")
            val ok = runCatching {
                app.contentResolver.openInputStream(uri)!!.use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                MediaPlayer().apply { setDataSource(temp.path); prepare(); release() }
            }.isSuccess
            android.os.Handler(app.mainLooper).post {
                if (ok) {
                    release()
                    temp.renameTo(songFile)
                    if (!playing) toggle() else refresh()
                } else {
                    temp.delete()
                    Toast.makeText(app, "That song couldn't be played", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    fun useMusicBox() {
        release()
        songFile.delete()
        refresh()
    }

    private fun release() {
        song?.release(); song = null
        box?.release(); box = null
    }

    private fun refresh() {
        val on = playing && visible
        if (songFile.exists()) {
            if (on && song == null) song = runCatching {
                MediaPlayer().apply { setDataSource(songFile.path); isLooping = true; prepare() }
            }.getOrNull()
            if (on) song?.start() else if (song?.isPlaying == true) song?.pause()
        } else {
            if (on && box == null) box = track(tune()).apply { setLoopPoints(0, bufferSizeInFrames, -1) }
            if (on) box?.play() else box?.pause()
        }
    }

    fun chime() {
        val t = chimeTrack ?: track(ShortArray(RATE).also {
            note(it, 0, 1568.0, 0.25); note(it, RATE / 8, 2093.0, 0.2); note(it, RATE / 4, 2637.0, 0.15)
        }).also { chimeTrack = it }
        t.stop(); t.reloadStaticData(); t.play()
    }

    private fun note(out: ShortArray, from: Int, hz: Double, volume: Double) {
        for (i in 0 until minOf(RATE, out.size - from)) {
            val s = i / RATE.toDouble()
            val wave = sin(2 * PI * hz * s) + 0.25 * sin(4 * PI * hz * s)
            val fade = exp(-4.0 * s) * minOf(1.0, s * 200)
            val v = out[from + i] + wave * fade * volume * Short.MAX_VALUE
            out[from + i] = v.toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun tune(): ShortArray {
        val melody = intArrayOf(
            72, 76, 79, 76, 81, 79, 76, 72, 74, 77, 81, 77, 79, 76, 74, 0,
            72, 76, 79, 84, 83, 79, 76, 79, 81, 77, 74, 77, 76, 74, 72, 0
        )
        val bass = intArrayOf(48, 57, 50, 55, 48, 52, 53, 48)
        val step = (RATE * 0.45).toInt()
        val out = ShortArray(step * melody.size + RATE / 2)
        fun hz(midi: Int) = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
        melody.forEachIndexed { i, m -> if (m > 0) note(out, i * step, hz(m), 0.12) }
        bass.forEachIndexed { i, m -> note(out, i * step * 4, hz(m), 0.08) }
        return out
    }

    private fun track(data: ShortArray): AudioTrack {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(data.size * 2)
            .build()
        t.write(data, 0, data.size)
        return t
    }
}
