package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.RayHit
import com.spyderrex.sigilwild.engine.Raycast
import com.spyderrex.sigilwild.engine.WorldGen
import com.spyderrex.sigilwild.engine.WorldKind
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What's between you and the sky. The land's own shape is known long before it's been built and drawn, so the line of the far hills
 * is worked out from that, all the way round, and nothing in the sky is painted below it: a moon behind a mountain is behind it
 * whether or not the mountain has arrived. Below ground there's no sky at all, unless you're looking out at it.
 */
class Skyline(private val g: Game) {
    companion object {
        const val N = 256                 // directions, all the way round
        const val NONE = -9f              // nothing in the way at all: a world with no ground to it
        private const val NEAR = 190f; private const val FAR = 640f
        private val pool = ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, LinkedBlockingQueue()) { r -> Thread(r, "skyline").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }.also { it.allowCoreThreadTimeOut(true) }
        /** Something else that can be thought about quietly, in its own time. */
        fun later(f: () -> Unit): Boolean = try { pool.execute { f() }; true } catch (_: Throwable) { false }
    }
    /** How steeply you'd have to look up, in each direction, to see over the land. */
    val ring = FloatArray(N) { NONE }
    /** The steepest of them: anything higher is certainly sky. */
    var top = NONE; private set
    /** Has this world any ground to see, away in the distance? */
    val land: Boolean get() = top > -8f
    /** Goes up whenever the ring's changed. */
    var stamp = 0; private set
    /** How much of the open sky could be seen from here: all of it outdoors, none of it below ground, and something between while your eyes get used to it. */
    @Volatile var light = 1f; private set

    // ---- the line of the hills
    /** Heights of the land, remembered at the corners of a coarse net. */
    private class Net(val cell: Int) {
        val key = LongArray(4096) { Long.MIN_VALUE }; val h = FloatArray(4096)
        fun corner(gen: WorldGen, i: Int, k: Int): Float { val s = (k and 63) * 64 + (i and 63); val q = (i.toLong() shl 32) or (k.toLong() and 0xFFFFFFFFL)
            if (key[s] != q) { h[s] = tall(gen, i * cell, k * cell); key[s] = q }; return h[s] }
        fun at(gen: WorldGen, x: Float, z: Float): Float { val u = x / cell; val v = z / cell; val i = floor(u).toInt(); val k = floor(v).toInt(); val a = u - i; val b = v - k
            return (corner(gen, i, k) * (1 - a) + corner(gen, i + 1, k) * a) * (1 - b) + (corner(gen, i, k + 1) * (1 - a) + corner(gen, i + 1, k + 1) * a) * b }
        /** The top of whatever stands there: the ground, the water, and the trees where there's a wood. */
        private fun tall(gen: WorldGen, x: Int, z: Int): Float { val h = gen.height(x, z); val w = gen.waterLevel(x, z); val y = max(max(h, w), gen.alienSea) + 1f
            if (gen.away || max(w, gen.alienSea) >= h) return y
            return y + when (gen.biome(x, z, h)) { Biome.FOREST, Biome.WEIRDWOOD, Biome.FUNGAL -> 4.5f; Biome.BLOSSOM -> 3.5f; Biome.MARSH -> 2f; else -> 0f } }
    }
    private var near = Net(8); private var far = Net(24); private var netFor: WorldGen? = null
    @Volatile private var fresh: FloatArray? = null
    @Volatile private var busy = false
    private val aim = FloatArray(N) { NONE }
    private var forGen: WorldGen? = null; private var settled = false
    private var timer = 0f; private var ax = 0f; private var ay = 0f; private var az = 0f; private var mark = 0L

    private fun grounded(): Boolean { val k = g.worlds.planet?.kind; return !(k == WorldKind.ISLES || k == WorldKind.ORBIT) && !g.deep.active && g.sea.layer == 0 && !g.rail.tunnel }

    /** Every frame: [drawn] says which chunks (x and z, both modulo 64, one bit each) are there to be seen already and can hide things for themselves. */
    fun step(dt: Float, cam: FloatArray, drawn: () -> LongArray) {
        val gen = g.world.gen
        if (!grounded()) { if (top != NONE || forGen != null) { ring.fill(NONE); aim.fill(NONE); top = NONE; stamp++; forGen = null; settled = false; fresh = null }; return }
        if (forGen !== gen || abs(cam[0] - ax) + abs(cam[2] - az) > 160f && settled) { forGen = gen; settled = false; timer = 0f; mark = 0L; fresh = null }
        timer -= dt
        if (timer <= 0f && !busy) {
            timer = 0.18f
            val m = drawn(); var s = 17L; for (q in m) s = s * 31 + q
            if (!settled || s != mark || abs(cam[0] - ax) + abs(cam[1] - ay) + abs(cam[2] - az) > 1.5f) {
                mark = s; ax = cam[0]; ay = cam[1]; az = cam[2]; busy = true; val x = ax; val y = ay; val z = az
                try { pool.execute { try { val o = trace(gen, x, y, z, m); if (forGen === gen) fresh = o } catch (_: Throwable) { } finally { busy = false } } } catch (_: Throwable) { busy = false }
            }
        }
        fresh?.let { fresh = null; it.copyInto(aim); if (!settled) { it.copyInto(ring); settled = true; crest(); stamp++; return } }
        if (!settled) return
        val k = min(1f, dt * 7f); var moved = false
        for (i in 0 until N) { val d = aim[i] - ring[i]; if (abs(d) > 0.0004f) { ring[i] += d * k; moved = true } }
        if (moved) { crest(); stamp++ }
    }
    private fun crest() { var t = NONE; for (v in ring) if (v > t) t = v; top = t + 0.02f }

    /** Round the whole horizon, from here to as far as anyone can see. */
    fun trace(gen: WorldGen, cx: Float, cy: Float, cz: Float, drawn: LongArray): FloatArray {
        if (netFor !== gen) { near = Net(8); far = Net(24); netFor = gen }
        val out = FloatArray(N); val flat = -max(0f, cy - 31f) / 4000f      // the horizon itself
        for (i in 0 until N) {
            val a = (i + 0.5f) / N * 2f * PI.toFloat(); val c = cos(a); val s = sin(a); var best = flat; var r = 28f
            while (r < FAR) {
                val x = cx + c * r; val z = cz + s * r
                val qx = floor(x / 16f).toInt() and 63; val qz = floor(z / 16f).toInt() and 63
                if (r > 400f || (drawn[qz] ushr qx) and 1L == 0L) { val h = if (r < NEAR) near.at(gen, x, z) else far.at(gen, x, z); val t = (h - cy) / r; if (t > best) best = t }
                r += max(4f, r * 0.06f)
            }
            out[i] = best
        }
        return out
    }
    /** Is anything up there, in that direction, clear of the land? */
    fun clear(dx: Float, dy: Float, dz: Float): Boolean { val l = sqrt(dx * dx + dz * dz); if (l < 1e-3f) return dy > 0; var a = kotlin.math.atan2(dz, dx) / (2f * PI.toFloat()); if (a < 0) a += 1f; return dy / l > ring[(a * N).toInt().coerceIn(0, N - 1)] }

    // ---- under a roof
    private val hit = RayHit(); private var n = 0; private var openT = 0f; private var first = true
    /** Is there still rock overhead, as there always was? (Not where somebody's cut the hill back to put a house there.) */
    fun rock(): Boolean {
        val p = g.player; val x = floor(p.x).toInt(); val z = floor(p.z).toInt(); if (g.worlds.planet?.kind == WorldKind.ISLES || g.worlds.planet?.kind == WorldKind.ORBIT) return false
        val h = g.world.gen.height(x, z); if (p.y >= h - 2f) return false; return (0..2).any { val id = g.world.get(x, h - it, z); id < 0 || B.solid[id] && !com.spyderrex.sigilwild.engine.Fade.block[id] }
    }
    /** Below the land itself, and not only indoors? */
    fun under(): Boolean {
        if (g.rail.tunnel || g.deep.active) return true
        if (!g.underground || g.sea.layer > 0) return false
        val p = g.player; val x = floor(p.x).toInt(); val z = floor(p.z).toInt()
        if (g.worlds.planet?.kind == WorldKind.ISLES) return p.y < g.world.surfaceY(x, z) - 60
        return p.y < g.world.gen.height(x, z) - 2f
    }
    /** Every frame, with how wide the view is: works out whether there's daylight to be seen from where you're looking. */
    fun look(dt: Float, cam: FloatArray, dir: FloatArray, tanX: Float, tanY: Float) {
        val sky = if (!under()) true else if (g.rail.tunnel || g.deep.active || g.cutY < 1000f) false else { peer(cam, dir, tanX, tanY); openT -= dt; openT > 0f }
        val want = if (sky) 1f else 0f
        light = if (first) want else if (want > light) min(want, light + dt * 2.2f) else max(want, light - dt * 3f)
        first = false
    }
    /** A few glances a frame, never quite in the same place twice: does any of them get out? */
    private fun peer(c: FloatArray, d: FloatArray, tx: Float, ty: Float) {
        val l = sqrt(d[0] * d[0] + d[2] * d[2]).coerceAtLeast(0.05f); val rx = -d[2] / l; val rz = d[0] / l      // to the right, level
        val ux = -rz * d[1]; val uy = rz * d[0] - rx * d[2]; val uz = rx * d[1]
        for (q in 0 until 4) { n = (n + 1) and 1023
            val a = (halton(n, 2) * 2f - 1f) * tx * 0.97f; val b = (halton(n, 3) * 2f - 1f) * ty * 0.97f
            var vx = d[0] + rx * a + ux * b; var vy = d[1] + uy * b; var vz = d[2] + rz * a + uz * b; val k = sqrt(vx * vx + vy * vy + vz * vz); vx /= k; vy /= k; vz /= k
            if (out(c[0], c[1], c[2], vx, vy, vz)) { openT = 1.3f; return } }
    }
    private fun halton(i0: Int, b: Int): Float { var i = i0; var f = 1f; var r = 0f; while (i > 0) { f /= b; r += f * (i % b); i /= b }; return r }
    /** Does looking that way take you out from under everything? */
    private fun out(x: Float, y: Float, z: Float, dx: Float, dy: Float, dz: Float): Boolean {
        val w = g.world; val far = 72f
        Raycast.cast(w, x, y, z, dx, dy, dz, far, hit) { _, _, _, id, _ -> !B.opaque[id and 255] }
        val t = if (hit.hit) hit.dist - 0.4f else far
        // walk back along what was seen: was any of it under nothing but air?
        var s = 1f; while (s < t) { val px = x + dx * s; val py = y + dy * s; val pz = z + dz * s; val ix = floor(px).toInt(); val iz = floor(pz).toInt(); val ch = w.chunkAt(ix, iz) ?: return false
            if (py > ch.height[(iz and 15) * 16 + (ix and 15)] + 1f) return true; s += 1.5f }
        return false
    }
}
