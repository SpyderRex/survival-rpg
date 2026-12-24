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
    private val trackRes = listOf("music_day", "music_night", "music_deep", "music_space", "music_strange").map { ctx.resources.getIdentifier(it, "raw", ctx.packageName) }
    var sfxVol = 0.8f
    var musicVol = 0.5f
    private var cur: MediaPlayer? = null; private var curTrack = -1; private var curV = 0f
    private var old: MediaPlayer? = null; private var oldV = 0f
    private var paused = false
    private val ambRes = listOf("ambient_rain", "ambient_wind").map { ctx.resources.getIdentifier(it, "raw", ctx.packageName) }
    private val amb = arrayOfNulls<MediaPlayer>(2)
    private val ambV = FloatArray(2)

    /** Weather ambience: rain and wind loops, faded to the volumes given (0..1). */
    private var ambT = 0f; private val ambSet = floatArrayOf(-1f, -1f); private val ambWas = arrayOfNulls<MediaPlayer>(2)
    fun ambience(rain: Float, wind: Float, dt: Float) {
        if (paused) return
        try {
            // telling the phone's sound service takes time, so only a few times a second and only when it changes
            if (ambT <= 0f) ambT = 0.12f; ambT -= dt
            for (k in 0..1) {
                val want = (if (k == 0) rain else wind).coerceIn(0f, 1f)
                ambV[k] += (want - ambV[k]) * minOf(1f, dt * 1.5f)
                if (ambV[k] > 0.01f && amb[k] == null && ambRes[k] != 0) amb[k] = MediaPlayer.create(ctx, ambRes[k])?.also { it.isLooping = true; it.setVolume(0f, 0f); it.start() }
                if (ambV[k] <= 0.005f && amb[k] != null) { amb[k]?.release(); amb[k] = null }
                val v = ambV[k] * sfxVol
                if (ambT <= 0f && kotlin.math.abs(v - ambSet[k]) > 0.004f || amb[k] !== ambWas[k]) { ambSet[k] = v; ambWas[k] = amb[k]; amb[k]?.setVolume(v, v) }
            }
        } catch (_: Exception) {}
    }

    fun play(e: SoundEvent) {
        if (paused || sfxVol <= 0f) return
        val id = ids.getOrNull(e.id) ?: return
        if (id == 0) return
        val v = (e.vol * sfxVol).coerceIn(0f, 1f)
        try { pool.play(id, v, v, 1, 0, e.pitch.coerceIn(0.5f, 2f)) } catch (_: Exception) {}
    }

    fun click() = play(SoundEvent(Sfx.CLICK, 0.6f, 1f))

    /** Call often (about 60 times a second) with the track wanted: 0 day, 1 night, 2 deep, 3 between the stars, 4 other worlds, -1 silence. */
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

    fun pause() { paused = true; try { cur?.pause(); old?.release(); old = null; amb.forEach { it?.pause() }; pool.autoPause() } catch (_: Exception) {} }
    fun resume() { paused = false; try { cur?.start(); amb.forEach { it?.start() }; pool.autoResume() } catch (_: Exception) {} }
    fun release() { try { cur?.release(); old?.release(); amb.forEach { it?.release() }; pool.release() } catch (_: Exception) {} }
}
