package com.spyderrex.sigilwild.gl

import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.Looper

/**
 * How much the game asks of the phone. From the bottom: a phone that struggles, up to one that doesn't notice.
 * [lo]..[hi]: how sharp the picture is; [cap]: pictures a second, at most (a small phone that runs flat out gets hot, and a hot phone slows itself down);
 * [lite]: the simpler light; [far]: how far off people and animals are drawn; [hud]: how often the buttons and bars are gone over; [hands]: how many build the land.
 */
class Level(val name: String, val says: String, val radius: Int, val lo: Float, val hi: Float, val cap: Int, val glow: Boolean, val lite: Boolean, val lights: Int, val far: Float, val hud: Long, val hands: Int) {
    companion object {
        val ALL = listOf(
            Level("Lightest", "For phones that struggle: a softer picture, simple light, and land that's close by.", 3, 0.36f, 0.45f, 30, false, true, 1, 34f, 200L, 1),
            Level("Light", "For small phones: smooth and steady comes first.", 3, 0.45f, 0.6f, 30, false, true, 2, 44f, 160L, 2),
            Level("Balanced", "For most phones: the full light, and a fair way to see.", 4, 0.5f, 0.75f, 60, true, false, 4, 64f, 120L, 2),
            Level("High", "For quick phones: sharper, and you can see further.", 5, 0.65f, 0.9f, 60, true, false, 4, 80f, 100L, 3),
            Level("Best", "For the quickest: everything there is.", 7, 0.85f, 1f, 120, true, false, 4, 112f, 100L, 3))
        const val AUTO = -1; const val OWN = 5
        /** A first guess, from what kind of phone it is. It's put right by how the game really runs. */
        fun guess(ctx: android.content.Context): Int { val am = ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return 1; val m = android.app.ActivityManager.MemoryInfo(); am.getMemoryInfo(m); val gb = m.totalMem / 1.0e9
            val ghz = try { (0 until Runtime.getRuntime().availableProcessors()).maxOf { java.io.File("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq").readText().trim().toLong() } / 1.0e6 } catch (_: Exception) { 0.0 }
            return if (am.isLowRamDevice || gb < 2.2) 0 else if (gb < 4.2 || ghz in 0.1..2.1) 1 else if (gb < 7.2 || ghz in 0.1..2.6) 2 else 3 }
    }
}

/** Keeps note of how the game's running, so that if it's running badly somebody can find out why. */
object Pace {
    @Volatile var frameAt = 0L; @Volatile private var artist: Thread? = null
    @Volatile var update = 0f; @Volatile var models = 0f; @Volatile var whole = 0f; @Volatile var gap = 0f
    private class Minute(val at: Long, val fps: Float, val worst: Int, val level: String, val mb: Long, val gc: Long, val note: String)
    private val minutes = ArrayDeque<Minute>(); private val stuck = LinkedHashMap<String, IntArray>()
    private var n = 0; private var t0 = 0L; private var worst = 0L; private var gcWas = 0L; private var started = false
    private fun gc(): Long = try { Debug.getRuntimeStat("art.gc.gc-time").toLong() } catch (_: Exception) { 0L }
    /** Called at the start of every picture, with how long the last one was on the screen. */
    fun frame(ns: Long, s: RenderSettings, note: () -> String) {
        val now = System.nanoTime(); if (!started) { started = true; artist = Thread.currentThread(); watch() }
        if (t0 == 0L) { t0 = now; gcWas = gc() }; n++; if (ns > worst) worst = ns
        if (now - t0 > 30_000_000_000L) { val r = Runtime.getRuntime(); val g = gc(); synchronized(minutes) { minutes.addLast(Minute(System.currentTimeMillis(), n / ((now - t0) / 1e9f), (worst / 1_000_000L).toInt(), s.level.name + " " + (s.scaleNow * 100).toInt() + "%", (r.totalMemory() - r.freeMemory()) shr 20, g - gcWas, note())); while (minutes.size > 24) minutes.removeFirst() }; gcWas = g; n = 0; t0 = now; worst = 0L }
    }
    private fun held(who: String, st: Array<StackTraceElement>, ms: Int) { val l = st.filter { it.className.startsWith("com.spyderrex") }.take(4).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName }.ifEmpty { st.take(2).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName } }
        synchronized(stuck) { val a = stuck.getOrPut("$who: $l") { IntArray(2) }; a[0]++; if (ms > a[1]) a[1] = ms; if (stuck.size > 60) stuck.keys.firstOrNull()?.let { stuck.remove(it) } } }
    /** Looks in now and then on whoever's drawing, and on whoever minds the buttons; if either has been at one thing too long, it writes down what. */
    private fun watch() { val main = Handler(Looper.getMainLooper()); var asked = 0L; val told = java.util.concurrent.atomic.AtomicLong(-1L)
        Thread { while (true) { try { Thread.sleep(60); val now = System.nanoTime(); val f = frameAt
            if (f != 0L && now - f > 180_000_000L && now - f < 20_000_000_000L) artist?.let { held("drawing", it.stackTrace, ((now - f) / 1_000_000L).toInt()) }
            if (asked == 0L || told.get() == asked) { asked = now; val a = now; main.post { told.set(a) } } else if (now - asked in 250_000_000L..20_000_000_000L) held("buttons", Looper.getMainLooper().thread.stackTrace, ((now - asked) / 1_000_000L).toInt())
        } catch (_: Throwable) {} } }.apply { isDaemon = true; name = "pace"; priority = Thread.MIN_PRIORITY; start() } }
    fun report(version: String, about: String): String { val s = StringBuilder("Sigilwild $version, how it's running\n${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Runtime.getRuntime().availableProcessors()} cores\n$about\n")
        s.append("now, ms a picture: %.0f in all; world %.1f, people and things %.1f, everything here %.1f\n".format(gap, update, models, whole)); val f = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
        synchronized(minutes) { for (m in minutes) s.append("${f.format(java.util.Date(m.at))}  ${"%.0f".format(m.fps)} fps, longest ${m.worst} ms, ${m.level}, ${m.mb} MB, tidying ${m.gc} ms, ${m.note}\n") }
        synchronized(stuck) { if (stuck.isNotEmpty()) s.append("held up by:\n"); for ((k, a) in stuck.entries.sortedByDescending { it.value[0] }.take(18)) s.append("${a[0]}x, up to ${a[1]} ms, $k\n") }; return s.toString() }
}
