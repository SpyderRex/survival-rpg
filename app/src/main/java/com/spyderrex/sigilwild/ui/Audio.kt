package com.spyderrex.sigilwild.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.spyderrex.sigilwild.game.Bed
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Levels
import com.spyderrex.sigilwild.game.Mood
import com.spyderrex.sigilwild.game.Sfx
import com.spyderrex.sigilwild.game.SoundEvent
import com.spyderrex.sigilwild.game.Tunes
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/**
 * Everything you hear. It works on two threads of its own, so neither the picture nor the menus ever wait for a sound:
 * one for effects and the sounds of the place (a SoundPool, with each sound loaded the first time it's wanted and let go when
 * it hasn't been for a while), and one for the music, which goes by the game's [Mood].
 */
class Audio(private val ctx: Context) {
    @Volatile var sfxVol = 0.8f
    @Volatile var musicVol = 0.5f
    @Volatile var bedVol = 0.7f
    /** The world being played, or null at the title. */
    @Volatile var game: Game? = null
    /** Tunes you'd rather not hear in the game. */
    @Volatile var skipped: Set<String> = emptySet()
    /** What's playing now: the id of a tune, or null in the quiet between two. */
    @Volatile var playing: String? = null; private set
    @Volatile private var paused = false
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    // ------------------------------------------------------------------ effects
    private val fxThread = HandlerThread("sigil-sound", Process.THREAD_PRIORITY_AUDIO).also { it.start() }
    private val fx = Handler(fxThread.looper)
    private val pool = SoundPool.Builder().setMaxStreams(20).setAudioAttributes(attrs).build()
    /** One sound file: not loaded (0), on its way, or ready. */
    private class Clip(val res: Int, val level: Float = 1f) { var id = 0; var ready = false; var used = 0L; var waiting: SoundEvent? = null; var since = 0L }
    private class Bank(val clips: List<Clip>) { var last = -1; var playedAt = 0L }
    private fun raw(name: String) = ctx.resources.getIdentifier(name, "raw", ctx.packageName)
    private val banks: Array<Bank> by lazy { Array(Sfx.names.size) { i -> val l = ArrayList<Clip>(); var k = 1; while (k < 9) { val r = raw("s_" + Sfx.names[i] + "_" + k); if (r == 0) break; l += Clip(r, Levels.of(i, k - 1)); k++ }; Bank(l) } }
    private val byId = HashMap<Int, Clip>()
    private val bedClips by lazy { Array(Bed.COUNT) { Clip(raw("b_" + Bed.names[it])) } }
    private val bedStream = IntArray(Bed.COUNT); private val bedNow = FloatArray(Bed.COUNT); private val bedSet = FloatArray(Bed.COUNT); private val bedRate = FloatArray(Bed.COUNT) { 1f }
    private var bedTick = 0; private var sweepAt = 0L

    private fun load(c: Clip) { if (c.id == 0 && c.res != 0) { c.ready = false; c.id = pool.load(ctx, c.res, 1); c.since = SystemClock.uptimeMillis(); if (c.id != 0) byId[c.id] = c } }
    private fun drop(c: Clip) { if (c.id != 0) { pool.unload(c.id); byId.remove(c.id); c.id = 0; c.ready = false } }

    private val fxLoop = object : Runnable {
        override fun run() {
            try {
                val g = game
                if (!paused) { if (g != null) while (true) { val e = g.sounds.poll() ?: break; ring(e) }; if (bedTick++ % 3 == 0) beds(g); sweep() }
            } catch (e: Exception) { Log.e("SigilAudio", "sound", e) }
            fx.postDelayed(this, 16)
        }
    }

    private fun ring(e: SoundEvent) {
        if (sfxVol <= 0f) return
        val b = banks.getOrNull(e.id) ?: return; if (b.clips.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        // the same sound from six places at once is only noise
        if (now - b.playedAt < 28) return
        b.playedAt = now
        var k = if (b.clips.size == 1) 0 else Random.nextInt(b.clips.size); if (k == b.last && b.clips.size > 1) k = (k + 1) % b.clips.size
        // while this one's still loading, one that's ready will do
        if (!b.clips[k].ready) { load(b.clips[k]); b.clips.indexOfFirst { it.ready }.let { if (it >= 0) k = it } }
        b.last = k; val c = b.clips[k]; c.used = now
        if (c.ready) strike(c, e) else c.waiting = e
    }
    private fun strike(c: Clip, e: SoundEvent) {
        if (e.id == Sfx.FANFARE || e.id == Sfx.VICTORY || e.id == Sfx.LEVEL || e.id == Sfx.QUEST) hushT = SystemClock.uptimeMillis() + 2400
        val v = (e.vol * sfxVol).coerceIn(0f, 1f) * c.level; val p = e.pan.coerceIn(-1f, 1f)
        pool.play(c.id, v * min(1f, 1f - p), v * min(1f, 1f + p), if (e.vol > 0.5f) 3 else 2, 0, e.pitch.coerceIn(0.5f, 2f))
    }

    /** The sounds of the place: each fades up when it's wanted, and is let go once it has faded away. */
    private fun beds(g: Game?) {
        for (i in 0 until Bed.COUNT) {
            val want = if (g == null) 0f else (g.score.beds[i] * bedVol).coerceIn(0f, 1f) * Levels.bed[i]; val d = want - bedNow[i]
            bedNow[i] = if (abs(d) < 0.004f) want else bedNow[i] + d.coerceIn(-0.035f, 0.035f)
            val v = bedNow[i]; val c = bedClips[i]
            if (v <= 0.004f) { if (bedStream[i] != 0) { pool.stop(bedStream[i]); bedStream[i] = 0; bedSet[i] = 0f }; continue }
            c.used = SystemClock.uptimeMillis(); if (!c.ready) { load(c); continue }
            val r = g!!.score.rates[i].coerceIn(0.5f, 2f)
            if (bedStream[i] == 0) { bedStream[i] = pool.play(c.id, v, v, 9, -1, r); bedSet[i] = v; bedRate[i] = r; continue }
            if (abs(v - bedSet[i]) > 0.006f) { bedSet[i] = v; pool.setVolume(bedStream[i], v, v) }
            if (abs(r - bedRate[i]) > 0.012f) { bedRate[i] = r; pool.setRate(bedStream[i], r) }
        }
    }

    /** Memory is short on a small phone: what hasn't been heard for three minutes is let go. */
    private fun sweep() {
        val now = SystemClock.uptimeMillis(); if (now < sweepAt) return; sweepAt = now + 10_000
        for (b in banks) for (c in b.clips) if (c.id != 0 && c.ready && now - c.used > 180_000) drop(c)
        for (i in 0 until Bed.COUNT) if (bedStream[i] == 0 && bedClips[i].let { it.id != 0 && it.ready && now - it.used > 60_000 }) drop(bedClips[i])
    }

    /** From anywhere: a sound of the menus themselves. */
    fun play(e: SoundEvent) { if (!paused) fx.post { try { ring(e) } catch (_: Exception) {} } }
    fun click() = play(SoundEvent(Sfx.CLICK, 0.7f, 1f))
    fun ui(id: Int, vol: Float = 0.6f) = play(SoundEvent(id, vol, 1f))

    // ------------------------------------------------------------------ music
    private val muThread = HandlerThread("sigil-music", Process.THREAD_PRIORITY_DEFAULT).also { it.start() }
    private val mu = Handler(muThread.looper)
    private val session by lazy { (ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).generateAudioSessionId().coerceAtLeast(0) }
    private class Playing(val id: String, val p: MediaPlayer) { val level = Levels.tune(id); var v = 0f; var target = 1f; var pace = 0.5f; var set = -1f; var done = false; var since = 0f }
    private var cur: Playing? = null; private val going = ArrayList<Playing>()
    private var mood = Mood.TITLE; private var rest = 0.6f; private var turned = 99f; private var asked: String? = null; private var stale = 0f
    /** The tune that belongs to this place; and how far into each one you'd got when something interrupted. */
    private var theme: String? = null; private val left = HashMap<String, Pair<Int, Long>>()
    private val bags = HashMap<Mood, ArrayDeque<String>>(); private val recent = ArrayDeque<String>(); private val broken = HashSet<String>()

    private val muLoop = object : Runnable {
        var last = SystemClock.uptimeMillis()
        override fun run() {
            val now = SystemClock.uptimeMillis(); val dt = ((now - last) / 1000f).coerceIn(0f, 0.25f); last = now
            try { if (!paused) music(dt) } catch (e: Exception) { Log.e("SigilAudio", "music", e) }
            mu.postDelayed(this, if (going.isNotEmpty() || cur?.let { it.v != it.target } == true || abs(duck - 1f) > 0.02f || SystemClock.uptimeMillis() < hushT) 33 else 100)
        }
    }

    private fun music(dt: Float) {
        // while the land's still loading (a step through a gate, a landing) nothing changes
        val g = game; val wait = g != null && !g.started && mood != Mood.TITLE; val m = if (wait) mood else if (g == null || !g.started) Mood.TITLE else g.score.mood; val th = if (wait) theme else if (m == Mood.TITLE) null else g?.score?.theme?.takeIf { it !in broken }
        turned += dt
        val c = cur
        // you asked for this one: it's played through, whatever else is going on
        asked?.let { id -> asked = null; begin(id, 0.4f, once = true); listening = id }
        if (listening != null) { if (cur?.done != false) { listening = null; close(); rest = 1.5f } }
        else {
            if (m != mood || th != theme) {
                // the same tune, by another name: let it play. Otherwise the old one makes way for the new
                if (th != null && c != null && c.id == th) { mood = m; theme = th; stale = 0f }
                else if (m.fight && mood.fight && c != null && c.id in m.tunes) mood = m
                else if (hurry) { hurry = false; fade(0.8f); rest = 0.2f; mood = m; theme = th; turned = 0f; stale = 0f }
                else { val calm = mood.fight && !m.fight; fade(if (m.fight) 0.8f else if (th == null || theme == null) 2.6f else 4f); rest = if (m.fight) 0f else if (calm) 3f else 1.4f; mood = m; theme = th; turned = 0f; stale = 0f }
            }
            // a tune that belongs to somewhere you've left is allowed to go on for a while
            val now = cur
            if (now != null) {
                if (now.done) { close(); rest = mood.rest * (0.5f + Random.nextFloat()) }
                else { now.since += dt; if (mood.fight && now.since > 200f) { fade(2f); rest = 0f } else if (theme == null && now.id !in mood.tunes) { stale += dt; if (stale > 40f && now.since > 60f) { fade(4f); rest = 2f; stale = 0f } } else stale = 0f }
            } else if (musicVol > 0.01f) { rest -= dt; if (rest <= 0f) (theme ?: next(mood))?.let { begin(it, if (mood.fight) 0.5f else 1.6f, once = false) } ?: run { rest = 5f } }
        }
        // fading in and out
        // the music steps back a little for a fanfare
        duck += ((if (SystemClock.uptimeMillis() < hushT) 0.6f else 1f) - duck) * min(1f, dt * 4f)
        fun ease(p: Playing) { if (p.v < p.target) p.v = min(p.target, p.v + dt * p.pace) else if (p.v > p.target) p.v = maxOf(p.target, p.v - dt * p.pace); val s = p.v * p.v * Levels.music(musicVol) * p.level * duck; if (abs(s - p.set) > 0.003f || s == 0f && p.set != 0f) { p.set = s; p.p.setVolume(s, s) } }
        cur?.let { ease(it) }
        val it = going.iterator(); while (it.hasNext()) { val p = it.next(); ease(p); if (p.v <= 0f) { p.p.release(); it.remove() } }
    }
    @Volatile var listening: String? = null; private set
    /** You asked for the change, so it doesn't dawdle. */
    @Volatile var hurry = false
    @Volatile private var hushT = 0L; private var duck = 1f

    /** The next tune for a mood: all of them once in some order before any comes round again. */
    private fun next(m: Mood): String? {
        val bag = bags.getOrPut(m) { ArrayDeque() }
        if (bag.none { it !in skipped && it !in broken }) { bag.clear(); bag.addAll(m.tunes.filter { it !in skipped && it !in broken }.shuffled()) }
        var id: String? = null; var n = bag.size
        while (n-- > 0) { val q = bag.removeFirst(); if (q in skipped || q in broken) continue; if (q in recent && n > 0) { bag.addLast(q); continue }; id = q; break }
        id?.let { recent.addLast(it); while (recent.size > 3) recent.removeFirst() }
        return id
    }
    private fun begin(id: String, secs: Float, once: Boolean) {
        close(1f); val r = raw("m_$id"); if (r == 0) { broken += id; return }
        val mp = try { MediaPlayer.create(ctx, r, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), session) } catch (e: Exception) { null }
        if (mp == null) { Log.e("SigilAudio", "can't play $id"); broken += id; rest = 0.5f; return }
        val p = Playing(id, mp); p.pace = 1f / secs; mp.setVolume(0f, 0f); mp.isLooping = !once && mood.fight
        mp.setOnCompletionListener { p.done = true }; mp.setOnErrorListener { _, a, b -> Log.e("SigilAudio", "$id stopped: $a $b"); broken += id; p.done = true; true }
        // back to where it was, if it was only interrupted
        if (!once) left.remove(id)?.let { (at, on) -> if (SystemClock.uptimeMillis() - on < 600_000L && at in 4000..(mp.duration - 15_000)) try { mp.seekTo(at) } catch (_: Exception) {} }
        mp.start(); cur = p; playing = id
    }
    private fun fade(secs: Float) { cur?.let { if (!it.done && !mood.fight) try { left[it.id] = it.p.currentPosition to SystemClock.uptimeMillis() } catch (_: Exception) {}; it.target = 0f; it.pace = 1f / secs; going += it }; cur = null; playing = null }
    private fun close(secs: Float = 0f) { val c = cur ?: return; if (c.done || secs == 0f) { c.p.release(); cur = null; playing = null } else fade(secs) }

    /** Plays one tune from the start, for listening to on the Music page; the same one again stops it. */
    fun listen(id: String) { mu.post { if (listening == id) { cur?.done = true } else asked = id } }
    /** This one won't do: on to another. */
    fun skipNow() { game?.let { g -> if (listening == null && g.score.theme != null) { hurry = true; g.post { it.score.another() }; mu.post { if (cur == null) rest = 0.4f }; return } }; mu.post { if (listening != null) cur?.done = true else if (cur != null) { fade(1f); rest = 0.8f } else rest = 0f } }

    // ------------------------------------------------------------------ the phone
    init {
        pool.setOnLoadCompleteListener { _, id, status -> fx.post {
            val c = byId[id]; if (c != null) { if (status != 0) { Log.e("SigilAudio", "sound $id: $status"); drop(c) } else { c.ready = true; c.waiting?.let { if (SystemClock.uptimeMillis() - c.since < 350 && !paused) strike(c, it) } }; c.waiting = null }
        } }
        // what you'll hear in the first minute, ready beforehand
        fx.post { try { for (n in intArrayOf(Sfx.CLICK, Sfx.MENU_OPEN, Sfx.MENU_CLOSE, Sfx.STEP_SOFT, Sfx.STEP_HARD, Sfx.STEP_SAND, Sfx.STEP_WOOD, Sfx.SWING, Sfx.HIT, Sfx.SLASH, Sfx.HURT, Sfx.CHOP, Sfx.MINE, Sfx.DIG, Sfx.PICKUP)) for (c in banks[n].clips) { c.used = SystemClock.uptimeMillis(); load(c) } } catch (e: Exception) { Log.e("SigilAudio", "loading", e) } }
        fx.post(fxLoop); mu.post(muLoop)
    }

    fun pause() { paused = true; fx.post { try { pool.autoPause() } catch (_: Exception) {} }; mu.post { try { cur?.let { if (!it.done) it.p.pause() }; going.forEach { it.p.release() }; going.clear() } catch (_: Exception) {} } }
    fun resume() { if (!paused) return; paused = false; fx.post { try { pool.autoResume() } catch (_: Exception) {} }; mu.post { try { cur?.let { if (!it.done) it.p.start() } } catch (_: Exception) {} } }
    fun release() {
        paused = true
        fx.post { fx.removeCallbacksAndMessages(null); pool.release(); fxThread.quitSafely() }
        mu.post { mu.removeCallbacksAndMessages(null); cur?.p?.release(); cur = null; going.forEach { it.p.release() }; going.clear(); muThread.quitSafely() }
    }
}
