package com.spyderrex.sigilwild.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.spyderrex.sigilwild.game.SoundEvent
import com.spyderrex.sigilwild.game.Sfx

/** Sound effects through a SoundPool, and looping music that crossfades between day, night and the deep. */
class Audio(private val ctx: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(10)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids = IntArray(Sfx.names.size) { i ->
        val r = ctx.resources.getIdentifier("sfx_" + Sfx.names[i], "raw", ctx.packageName)
        if (r != 0) pool.load(ctx, r, 1) else 0
    }
    private val trackRes = listOf("music_day", "music_night", "music_deep").map { ctx.resources.getIdentifier(it, "raw", ctx.packageName) }
    var sfxVol = 0.8f
    var musicVol = 0.5f
    private var cur: MediaPlayer? = null; private var curTrack = -1; private var curV = 0f
    private var old: MediaPlayer? = null; private var oldV = 0f
    private var paused = false

    fun play(e: SoundEvent) {
        if (paused || sfxVol <= 0f) return
        val id = ids.getOrNull(e.id) ?: return
        if (id == 0) return
        val v = (e.vol * sfxVol).coerceIn(0f, 1f)
        try { pool.play(id, v, v, 1, 0, e.pitch.coerceIn(0.5f, 2f)) } catch (_: Exception) {}
    }

    fun click() = play(SoundEvent(Sfx.CLICK, 0.6f, 1f))

    /** Call often (about 60 times a second) with the track wanted: 0 day, 1 night, 2 deep, -1 silence. */
    fun update(want: Int, dt: Float) {
        if (paused) return
        try {
            if (want != curTrack) {
                old?.release(); old = cur; oldV = curV
                cur = null; curV = 0f; curTrack = want
                val res = trackRes.getOrNull(want) ?: 0
                if (res != 0) cur = MediaPlayer.create(ctx, res)?.also { it.isLooping = true; it.setVolume(0f, 0f); it.start() }
            }
            val k = dt / 3f
            curV = (curV + k).coerceAtMost(1f)
            cur?.setVolume(curV * musicVol, curV * musicVol)
            if (old != null) {
                oldV -= k
                if (oldV <= 0f) { old?.release(); old = null } else old?.setVolume(oldV * musicVol, oldV * musicVol)
            }
        } catch (_: Exception) {}
    }

    fun pause() { paused = true; try { cur?.pause(); old?.release(); old = null; pool.autoPause() } catch (_: Exception) {} }
    fun resume() { paused = false; try { cur?.start(); pool.autoResume() } catch (_: Exception) {} }
    fun release() { try { cur?.release(); old?.release(); pool.release() } catch (_: Exception) {} }
}
