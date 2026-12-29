package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.World
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Thinks things through a little before they're wanted. Where a town might have stood, which way a rail should run, whether there's a
 * cave in the way: it's all quick to look at once it's been worked out, and slow the first time, and the one drawing the picture
 * mustn't be kept waiting for it. Ask, and if there's no answer yet, get on with something else and ask again in a moment.
 */
class Ahead(private val g: Game) {
    class Told(val v: Any?)
    private val told = ConcurrentHashMap<String, Told>(); private val asked = ConcurrentHashMap.newKeySet<String>(); private var world: World? = null
    /** For tests: do the thinking on the spot. */
    @Volatile var atOnce = false

    /** What [f] comes to, or null if that's still being thought about. (It mustn't change anything: it's done somewhere else, while the world goes on.) */
    fun ask(key: String, f: () -> Any?): Told? {
        if (atOnce || g.meanwhile.on) return Told(f())
        val w = g.world; if (w !== world) { world = w; told.clear(); asked.clear() }
        told.remove(key)?.let { asked.remove(key); return it }
        if (asked.size > 200) asked.clear()
        if (asked.add(key)) try { pool.execute { val r = try { f() } catch (_: Throwable) { null }; if (g.world === w) told[key] = Told(r) } } catch (_: Throwable) { asked.remove(key); return Told(f()) }
        return null
    }
    /** Walks a square of country, so that it's known when somebody comes to build on it. True once that's done. */
    fun walked(key: String, x: Int, z: Int, r: Int): Boolean { val w = g.world; return ask(key) { val q = r.coerceAtMost(120); for (b in z - q..z + q) for (a in x - q..x + q) { w.gen.height(a, b); w.gen.waterLevel(a, b) } } != null }

    private var cell = Long.MIN_VALUE; private var on: World? = null; private var t = 0f
    /** Knows about the caves for some way around you before you get there. */
    fun step(dt: Float) {
        t -= dt; if (t > 0f) return; t = 1f; if (g.deep.active || g.space.active || !g.started) return
        val c = com.spyderrex.sigilwild.engine.Grottos.CELL; val cx = Math.floorDiv(g.player.x.toInt(), c); val cz = Math.floorDiv(g.player.z.toInt(), c); val k = com.spyderrex.sigilwild.engine.Chunk.key(cx, cz); val w = g.world
        if (k == cell && on === w) return; if (ask("caves $k") { for (r in 0..4) for (dz in -r..r) for (dx in -r..r) if (kotlin.math.max(kotlin.math.abs(dx), kotlin.math.abs(dz)) == r) w.gen.grottos.of(cx + dx, cz + dz) } != null) { cell = k; on = w }
    }
    private companion object { val pool = ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, LinkedBlockingQueue()) { r -> Thread(r, "ahead").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }.also { it.allowCoreThreadTimeOut(true) } }
}
