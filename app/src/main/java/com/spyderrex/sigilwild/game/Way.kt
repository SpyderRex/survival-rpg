package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.World
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The way there, on foot: a trail of light along the streets, from where you are to the door of wherever you're going, for as long as both
 * are in the same town. It keeps to the road where there's a road, goes round buildings and not through them, and is worked out again if
 * you wander off it.
 */
class Way(private val g: Game) {
    /** Where to walk, from near your feet to the end: x, y and z of each step. */
    @Volatile var path = FloatArray(0); private set
    /** Does it go all the way, or only as far as could be seen from here? */
    @Volatile var whole = false; private set
    private var name = ""; private var toX = 0f; private var toZ = 0f; private var arriving = false
    private var timer = 0f; private var age = 0f; private var forX = 0f; private var forZ = 0f; private var fromX = 0f; private var fromZ = 0f; private var none = 0f
    @Volatile private var busy = false; @Volatile private var fresh: Pair<FloatArray, Boolean>? = null

    /** To the door of somewhere in town; and when you're there, it says so, and stops. */
    fun to(what: String, x: Float, z: Float) {
        name = what; toX = x; toZ = z; arriving = true; g.hasPin = true; g.pinX = x; g.pinZ = z; g.pinName = what; timer = 0f; age = 99f; none = 0f
        g.say(if (here()) "This way to ${the(what)}. Follow the lights along the ground." else "Guiding you to ${the(what)}. Follow the blue arrow by the little map.")
    }
    private fun the(s: String) = if (s.startsWith("The ") || s.startsWith("Your ")) s.replaceFirstChar { it.lowercase() } else if (s.contains("'s ") || s.contains("Waystone")) s else "the ${s.replaceFirstChar { c -> if (s.drop(1).any { it.isUpperCase() }) c else c.lowercaseChar() }}"
    private fun afoot() = g.started && !g.dead && !g.space.active && !g.aloft && !g.rail.riding && !g.rail.tunnel && g.riding == null && g.sea.layer == 0 && !g.deep.active && !g.voyage.landing && !g.voyage.lifting && !g.skyline.under()
    /** Are you and it in the same town? */
    private fun here(): Boolean { if (!g.hasPin || !afoot()) return false; val c = g.city.here() ?: return false; val r = c.r + 14f; return g.dist2(g.pinX, g.pinZ, c.cx, c.cz) < r * r }

    fun step(dt: Float) {
        timer -= dt; age += dt; none -= dt; if (timer > 0f) return; timer = 0.2f
        if (arriving && (!g.hasPin || abs(g.pinX - toX) > 0.6f || abs(g.pinZ - toZ) > 0.6f)) arriving = false
        val p = g.player
        if (arriving && afoot() && g.dist2(p.x, p.z, toX, toZ) < 2.6f * 2.6f) { arriving = false; g.hasPin = false; path = NONE; g.sound(Sfx.CHIME); g.say("Here it is: ${the(name)}."); return }
        if (!here()) { if (path.isNotEmpty()) path = NONE; fresh = null; return }
        fresh?.let { fresh = null; path = it.first; whole = it.second; if (it.first.isEmpty()) none = 4f }
        // what's behind you isn't wanted any more
        val a = path; val n = a.size / 3; var off = 99f
        if (n > 0) { var k = 0; var bd = 1e9f; for (i in 0 until min(n, 40)) { val d = g.dist2(a[i * 3], a[i * 3 + 2], p.x, p.z); if (d < bd) { bd = d; k = i } }; off = sqrt(bd); if (k > 0) path = a.copyOfRange(k * 3, a.size) }
        val moved = abs(g.pinX - forX) + abs(g.pinZ - forZ) > 2.5f; val stray = off > 4.5f; val further = !whole && g.dist2(p.x, p.z, fromX, fromZ) > 14f * 14f
        if (busy || none > 0f || !(path.isEmpty() || moved && age > 1.2f || stray && age > 0.8f || further && age > 1.2f || age > 12f)) return
        busy = true; age = 0f; forX = g.pinX; forZ = g.pinZ; fromX = p.x; fromZ = p.z; val w = g.world; val x = p.x; val y = p.y; val z = p.z; val tx = forX; val tz = forZ
        if (!Skyline.later { try { fresh = search(w, x, y, z, tx, tz) } catch (_: Throwable) { } finally { busy = false } }) busy = false
    }

    private fun free(id: Int) = id >= 0 && (!B.solid[id] || id == B.DOOR || id == B.GATE)
    /** The easiest walk from one spot to another; or, if that's further than the land that's here, as near to it as you can get. */
    fun search(w: World, x0: Float, y0: Float, z0: Float, tx: Float, tz: Float): Pair<FloatArray, Boolean> {
        val sx = floor(x0).toInt(); val sz = floor(z0).toInt(); val gx = floor(tx).toInt(); val gz = floor(tz).toInt(); val m = 34
        val ox = min(sx, gx) - m; val oz = min(sz, gz) - m; val wd = max(sx, gx) + m - ox + 1; val hg = max(sz, gz) + m - oz + 1; if (wd.toLong() * hg > 260_000L) return NONE to false
        val cost = FloatArray(wd * hg) { 1e9f }; val from = IntArray(wd * hg) { -1 }; val hy = ShortArray(wd * hg); val shut = BooleanArray(wd * hg)
        var heap = IntArray(2048); var rank = FloatArray(2048); var n = 0
        fun push(c: Int, f: Float) { if (n + 1 >= heap.size) { heap = heap.copyOf(heap.size * 2); rank = rank.copyOf(rank.size * 2) }; var i = ++n; while (i > 1 && rank[i / 2] > f) { heap[i] = heap[i / 2]; rank[i] = rank[i / 2]; i /= 2 }; heap[i] = c; rank[i] = f }
        fun pop(): Int { val r = heap[1]; val c = heap[n]; val f = rank[n]; n--; var i = 1; while (true) { var k = i * 2; if (k > n) break; if (k < n && rank[k + 1] < rank[k]) k++; if (rank[k] >= f) break; heap[i] = heap[k]; rank[i] = rank[k]; i = k }; heap[i] = c; rank[i] = f; return r }
        fun far(x: Int, z: Int): Float { val a = abs(x - gx); val b = abs(z - gz); return max(a, b) + 0.41f * min(a, b) }
        /** Where your feet would be, stepping onto this square from that height; -1 if you can't. */
        fun foot(x: Int, y: Int, z: Int): Int {
            var t = y + 1
            while (t >= y - 3) { val id = w.get(x, t, z); val up = w.get(x, t + 1, z); if (id < 0 || up < 0) return -1
                if (free(id) && free(up)) { val under = w.get(x, t - 1, z); if (under >= 0 && B.solid[under] && !B.wet[under] && under != B.FENCE) return t; if (B.wet[id]) return t } else if (t <= y) return -1
                t-- }
            return -1
        }
        var y = floor(y0 + 0.2f).toInt(); if (!free(w.get(sx, y, sz))) y++
        val s = (sz - oz) * wd + sx - ox; cost[s] = 0f; hy[s] = y.toShort(); push(s, far(sx, sz)); var best = s; var bh = far(sx, sz); var pops = 0; var there = -1; var near = -1; var nearAt = 0
        while (n > 0 && pops++ < 60_000) {
            val c = pop(); if (shut[c]) continue; shut[c] = true; val x = c % wd + ox; val z = c / wd + oz; val cy = hy[c].toInt(); val h = far(x, z)
            if (x == gx && z == gz) { there = c; break }
            // near enough will do, out of doors: something may be standing on the very spot. But not on the far side of a wall
            if (h < bh || h < 2.5f) { if (w.surfaceY(x, z) <= cy + 1) { if (h < bh) { bh = h; best = c }; if (h < 2.5f && near < 0) { near = c; nearAt = pops } } }
            if (near >= 0 && pops > nearAt + 500) break
            for (dz in -1..1) for (dx in -1..1) { if (dx == 0 && dz == 0) continue; val nx = x + dx; val nz = z + dz; if (nx < ox || nz < oz || nx >= ox + wd || nz >= oz + hg) continue; val k = (nz - oz) * wd + nx - ox; if (shut[k]) continue
                val ny = foot(nx, cy, nz); if (ny < 1) continue; if (ny > cy && !free(w.get(x, cy + 2, z))) continue
                // no squeezing between two corners
                if (dx != 0 && dz != 0 && (ny != cy || foot(nx, cy, z) != cy || foot(x, cy, nz) != cy)) continue
                val on = w.get(nx, ny - 1, nz); val at = w.get(nx, ny, nz); var q = if (on in PAVED || g.roads.on(nx, nz)) 1f else 1.8f
                if (B.wet[at]) q += 6f else if (at == B.CAMPFIRE || on == B.LAVA) continue else if (w.surfaceY(nx, nz) > ny + 1) q += 4f
                if (at == B.DOOR || at == B.DOOR_OPEN) q += 8f      // nobody likes being walked through
                if (on == B.FARMLAND) q += 5f; if (ny > cy) q += 0.8f else if (ny < cy - 1) q += 1.5f
                val f = cost[c] + q * (if (dx != 0 && dz != 0) 1.41f else 1f); if (f < cost[k]) { cost[k] = f; from[k] = c; hy[k] = ny.toShort(); push(k, f + far(nx, nz) * 1.12f) } }
        }
        if (there < 0) there = near; val end = if (there >= 0) there else best; if (end == s) return NONE to false
        val l = ArrayList<Int>(); var c = end; while (c >= 0) { l += c; c = from[c] }; l.reverse(); val out = FloatArray(l.size * 3)
        for ((i, k) in l.withIndex()) { out[i * 3] = k % wd + ox + 0.5f; out[i * 3 + 1] = hy[k].toFloat(); out[i * 3 + 2] = k / wd + oz + 0.5f }
        // a walk, and not a staircase: each step eased toward its neighbors
        for (r in 0 until 2) for (i in 1 until l.size - 1) for (e in intArrayOf(0, 2)) out[i * 3 + e] = out[i * 3 + e] * 0.5f + (out[i * 3 - 3 + e] + out[i * 3 + 3 + e]) * 0.25f
        return out to (there >= 0)
    }
    companion object { private val NONE = FloatArray(0); private val PAVED = setOf(B.GRAVEL, B.STONE_BRICK, B.COBBLE, B.POLISHED_STONE, B.PLANKS, B.MARBLE, B.BRICK) }
}
