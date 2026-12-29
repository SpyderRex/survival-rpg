package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.World
import com.spyderrex.sigilwild.engine.Chunk
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** How a creature feels about water: never, only up to the knees, when there's a reason to, or at home in it. */
enum class Wade { AVOID, SHALLOWS, SWIM, LOVES }

/**
 * What living things notice about the ground ahead of them: water, lava, long drops and walls. Every creature looks before it steps,
 * turns aside from what it doesn't like, and, when it has somewhere to be, works out a way around.
 * Runs on the game thread only.
 */
object Sense {
    fun wade(t: MobType): Wade = when (t) {
        MobType.CAT, MobType.MOSSBACK, MobType.RABBIT, MobType.SKINK, MobType.FOX, MobType.RAM, MobType.NEWT, MobType.CINDER_HOUND, MobType.CRAWLER, MobType.GRAZER -> Wade.AVOID
        MobType.HERON -> Wade.SHALLOWS
        MobType.TOAD, MobType.TURTLE, MobType.CRAB, MobType.DUSKFOWL, MobType.FISH, MobType.OTTER -> Wade.LOVES
        else -> Wade.SWIM
    }
    /** How much of the body rides under the surface. */
    fun draft(t: MobType): Float = when (t) { MobType.DUSKFOWL -> 0.2f; MobType.TURTLE -> 0.75f; MobType.OTTER -> 0.62f; MobType.STRIDER -> 0.5f; MobType.ELK -> 0.62f; else -> if (t.height > 1.3f) 0.74f else 0.55f }

    const val OK = 0; const val WALL = 1; const val DROP = 2; const val SHALLOW = 3; const val WET = 4; const val BURN = 5
    /** Where the feet would be at the last place probed. */
    var gy = 0; private set

    /** Stairwells and shafts down into old places: x0, z0, x1, z1. Nothing wanders into these on its own. The game keeps the list. */
    @Volatile var holes: List<IntArray> = emptyList()
    fun hole(x: Int, z: Int): Boolean { val l = holes; for (i in l.indices) { val h = l[i]; if (x >= h[0] && x <= h[2] && z >= h[1] && z <= h[3]) return true }; return false }

    private fun fence(id: Int) = id == B.FENCE || id == B.GATE

    /** What's in the next column for something whose feet are at height [fy]. */
    fun probe(w: World, bx: Int, bz: Int, fy: Int, m: Body): Int {
        val tall = m.height > 1f; val penned = m.penned; val doors = m.doors
        // one column, all the way down: found once, and then it's only a matter of reading it
        val c = w.chunkAt(bx, bz) ?: return WALL; if (!c.generated) return WALL; val l = c.blocks; val o = Chunk.idx(bx and 15, 0, bz and 15)
        fun at(y: Int) = if (y < 0) B.BEDROCK else if (y >= Chunk.H) B.AIR else l[o + y * 256].toInt() and 255
        val up = at(fy + 1)
        if (B.solid[up] && !(doors && up == B.DOOR)) return WALL
        if (fy > 20 && hole(bx, bz)) { gy = fy; return DROP }
        var y = fy + 1
        while (y >= fy - 6 && y > 0) {
            val id = if (y == fy + 1) up else at(y)
            if (id == B.LAVA || id == B.CAMPFIRE) { gy = y; return BURN }
            if (id > 0 && B.wet[id]) { gy = y; val b = at(y - 1); return if (b > 0 && B.solid[b]) SHALLOW else WET }
            if (B.solid[id] && !(doors && id == B.DOOR)) {
                gy = y + 1
                if (penned && y >= fy && fence(id)) return WALL
                if (tall) { val h = at(y + 2); if (B.solid[h] && !(doors && h == B.DOOR)) return WALL }
                return if (fy - gy >= 4) DROP else OK
            }
            y--
        }
        gy = y; return DROP
    }

    /** Would it go there? [purpose]: it has somewhere to be, so getting wet is worth it. */
    private fun passes(m: Mob, kind: Int, purpose: Boolean): Boolean = when (kind) {
        OK -> true
        SHALLOW -> m.wade != Wade.AVOID && (purpose || m.wade != Wade.SWIM || m.inWater)
        WET -> m.wade == Wade.LOVES || m.wade == Wade.SWIM && (purpose || m.inWater)
        WALL -> !m.careful
        DROP -> !m.careful
        else -> false
    }

    /** The height of the feet, or of the surface when afloat. */
    fun level(w: World, m: Body): Int {
        var y = floor(m.y + 0.1f).toInt()
        if (!m.inWater) return y
        val bx = floor(m.x).toInt(); val bz = floor(m.z).toInt()
        if (w.get(bx, y, bz) != B.WATER && w.get(bx, y - 1, bz) == B.WATER) return y
        var k = 0; while (k++ < 12 && w.get(bx, y, bz).let { it >= 0 && B.wet[it] }) y++
        return y
    }

    /** How far it could walk along [a] before meeting something it won't enter, up to [reach]. */
    private fun run(w: World, m: Mob, a: Float, reach: Float, fy0: Int, purpose: Boolean): Float {
        val ca = cos(a); val sa = sin(a); var fy = fy0
        var cx = floor(m.x).toInt(); var cz = floor(m.z).toInt(); var d = 0.55f
        while (d <= reach) {
            val bx = floor(m.x + ca * d).toInt(); val bz = floor(m.z + sa * d).toInt()
            if (bx != cx || bz != cz) {
                val k = probe(w, bx, bz, fy, m)
                if (!passes(m, k, purpose)) return d - 0.55f
                if (k == OK) fy = gy else if (k == WET || k == SHALLOW) fy = gy + 1
                cx = bx; cz = bz
            }
            d += 0.55f
        }
        return reach
    }

    private val TURNS = floatArrayOf(0f, 0.35f, 0.7f, 1.05f, 1.4f, 1.8f, 2.3f, 2.8f)
    /** The heading nearest to [want] that stays out of trouble, or NaN if it had better stand still. [shy]: a heading to stay away from (someone it's running from). */
    fun steer(w: World, m: Mob, want: Float, reach: Float, purpose: Boolean, shy: Float = Float.NaN): Float {
        val fy = level(w, m)
        if (run(w, m, want, reach, fy, purpose) >= reach) return want
        var best = Float.NaN; var bs = 0.3f
        for (i in TURNS.indices) for (s in 0..1) {
            if (i == 0 && s == 1) continue
            val side = if (s == 0) m.veer else -m.veer
            val a = want + TURNS[i] * side
            val r = run(w, m, a, reach, fy, purpose)
            if (r < 0.5f) continue
            var sc = r / reach * 1.6f - TURNS[i] * 0.42f - s * 0.12f + 0.6f
            if (!shy.isNaN()) sc -= max(0f, cos(a - shy) - 0.2f) * 1.1f
            if (sc > bs) { bs = sc; best = a }
        }
        if (!best.isNaN()) { val d = turn(want, best); if (abs(d) > 0.1f) m.veer = if (d > 0f) 1f else -1f }
        return best
    }
    /** Signed turn from [a] to [b]. */
    fun turn(a: Float, b: Float): Float { var d = (b - a) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU; return d }
    private val TAU = (2 * PI).toFloat()

    /** Is the straight way there clear (as far as it can see)? */
    fun open(w: World, m: Mob, gx: Float, gz: Float): Boolean {
        val dx = gx - m.x; val dz = gz - m.z; val d = min(10f, sqrt(dx * dx + dz * dz) - 0.8f); if (d <= 0.3f) return true
        val a = atan2(dz, dx); val ca = cos(a); val sa = sin(a); var fy = level(w, m); var cx = floor(m.x).toInt(); var cz = floor(m.z).toInt(); var s = 0.5f
        while (s <= d) {
            val bx = floor(m.x + ca * s).toInt(); val bz = floor(m.z + sa * s).toInt()
            if (bx != cx || bz != cz) {
                val k = probe(w, bx, bz, fy, m)
                if (k == WET || k == SHALLOW) { if (!(m.wade == Wade.LOVES || m.inWater && m.wade != Wade.AVOID)) return false; fy = gy + 1 }
                else if (k != OK) return false else fy = gy
                cx = bx; cz = bz
            }
            s += 0.5f
        }
        return true
    }

    // ------------------------------------------------------------------ a way around
    private const val R = 21; private const val N = R * 2 + 1
    private val cost = FloatArray(N * N); private val from = IntArray(N * N); private val lvl = IntArray(N * N); private val seen = IntArray(N * N); private val done = IntArray(N * N)
    private val hk = FloatArray(N * N * 8); private val hv = IntArray(N * N * 8); private var hn = 0; private var stamp = 0
    /** How many searches are left this tick, so a crowd can't slow the game down. */
    var tokens = 2
    /** Did the last search get all the way? How much nearer did it get? */
    var reached = false; private set
    var gained = 0f; private set

    private fun push(k: Float, v: Int) {
        if (hn >= hk.size) return
        var i = hn++
        while (i > 0) { val p = (i - 1) shr 1; if (hk[p] <= k) break; hk[i] = hk[p]; hv[i] = hv[p]; i = p }
        hk[i] = k; hv[i] = v
    }
    private fun pop(): Int {
        val r = hv[0]; hn--; if (hn > 0) { val k = hk[hn]; val v = hv[hn]; var i = 0
            while (true) { var c = i * 2 + 1; if (c >= hn) break; if (c + 1 < hn && hk[c + 1] < hk[c]) c++; if (hk[c] >= k) break; hk[i] = hk[c]; hv[i] = hv[c]; i = c }
            hk[i] = k; hv[i] = v }
        return r
    }

    /** A walkable way from [m] toward a place, as x, z pairs of turning points; as near as it can get if there's no way all the way. Null if it can't get nearer. */
    fun find(w: World, m: Mob, tx: Float, tz: Float, limit: Int = 800): FloatArray? {
        stamp++; hn = 0; reached = false; gained = 0f
        val ox = floor(m.x).toInt() - R; val oz = floor(m.z).toInt() - R
        val gx = floor(tx).toInt() - ox; val gz = floor(tz).toInt() - oz
        fun h(c: Int): Float { val dx = abs(c % N - gx).toFloat(); val dz = abs(c / N - gz).toFloat(); return max(dx, dz) + 0.414f * min(dx, dz) }
        val s = R * N + R; val h0 = h(s)
        cost[s] = 0f; from[s] = -1; lvl[s] = level(w, m); seen[s] = stamp; push(h0, s)
        var best = s; var bh = h0; var count = 0
        while (hn > 0 && count < limit) {
            val c = pop(); if (done[c] == stamp) continue
            done[c] = stamp; count++
            val hc = h(c); if (hc < bh - 0.01f) { bh = hc; best = c }
            if (hc < 1.5f) { best = c; bh = hc; reached = true; break }
            val x = c % N; val z = c / N; val fy = lvl[c]
            var open4 = 0
            for (d in 0 until 8) {
                val nx = x + DX[d]; val nz = z + DZ[d]
                if (nx < 0 || nz < 0 || nx >= N || nz >= N) continue
                if (d >= 4) { val a = DIAG[d - 4]; if (open4 and a != a) continue }      // no cutting corners
                val n = nz * N + nx
                if (done[n] == stamp && d >= 4) continue
                val k = probe(w, ox + nx, oz + nz, fy, m)
                val extra = when (k) { OK -> if (gy > fy) 0.35f else 0f; SHALLOW -> if (m.wade == Wade.AVOID) continue else if (m.wade == Wade.SWIM) 2f else 0f; WET -> if (m.wade == Wade.LOVES) 0f else if (m.wade == Wade.SWIM) 3f else continue; else -> continue }
                val y = if (k == OK) gy else gy + 1
                if (d < 4 && y == fy) open4 = open4 or (1 shl d)
                if (done[n] == stamp) continue
                val g = cost[c] + (if (d < 4) 1f else 1.414f) + extra
                if (seen[n] == stamp && cost[n] <= g) continue
                seen[n] = stamp; cost[n] = g; from[n] = c; lvl[n] = y; push(g + h(n) * 1.05f, n)
            }
        }
        gained = h0 - bh
        if (best == s) return null
        // walk it back, keeping only the turns
        var n = 0; var c = best; while (c >= 0) { n++; c = from[c] }
        val cells = IntArray(n); c = best; var i = n; while (c >= 0) { cells[--i] = c; c = from[c] }
        val out = FloatArray(n * 2); var o = 0
        for (q in 1 until n) {
            if (q < n - 1) { val a = cells[q] - cells[q - 1]; val b = cells[q + 1] - cells[q]; if (a == b && q % 5 != 0) continue }
            out[o++] = ox + cells[q] % N + 0.5f; out[o++] = oz + cells[q] / N + 0.5f
        }
        return out.copyOf(o)
    }
    private val DX = intArrayOf(1, -1, 0, 0, 1, 1, -1, -1); private val DZ = intArrayOf(0, 0, 1, -1, 1, -1, 1, -1)
    private val DIAG = intArrayOf(1 or 4, 1 or 8, 2 or 4, 2 or 8)

    // ------------------------------------------------------------------ out of the water, and back to it
    /** The easiest dry place to climb out at, as x and z, or null if there's none in sight. */
    fun shore(w: World, m: Body): FloatArray? {
        val fy = level(w, m); val cx = floor(m.x).toInt(); val cz = floor(m.z).toInt()
        var best = Float.MAX_VALUE; var bx = 0; var bz = 0
        var r = 1
        while (r <= 22 && r < best) {
            val step = if (r < 9) 1 else 2
            for (k in -r..r step step) for (e in 0 until 4) {
                val x = cx + (when (e) { 0 -> k; 1 -> k; 2 -> r; else -> -r }); val z = cz + (when (e) { 0 -> r; 1 -> -r; 2 -> k; else -> k })
                val top = w.get(x, fy - 1, z); if (top < 0 || top == B.WATER) continue
                var climb = 0; while (climb < 5 && w.get(x, fy + climb, z).let { it > 0 && B.solid[it] }) climb++
                if (climb >= 5) continue
                if (climb == 0) { var d = 0; while (d < 4 && w.get(x, fy - 1 - d, z).let { it >= 0 && !B.solid[it] && it != B.WATER && it != B.LAVA }) d++; val g = w.get(x, fy - 1 - d, z); if (g < 0 || !B.solid[g]) continue }
                val at = w.get(x, fy + climb, z); if (at == B.WATER || at == B.LAVA || at == B.CAMPFIRE) continue
                val c = sqrt((k * k + r * r).toFloat()) + (if (climb > 1) (climb - 1) * 5f else 0f)
                if (c < best) { best = c; bx = x; bz = z }
            }
            r += step
        }
        return if (best == Float.MAX_VALUE) null else floatArrayOf(bx + 0.5f, bz + 0.5f)
    }

    /** A dry spot at the water's edge within a few steps, and the way to face to drink: x, z, facing. */
    fun drink(w: World, m: Mob, rnd: kotlin.random.Random): FloatArray? {
        val fy = level(w, m); val cx = floor(m.x).toInt(); val cz = floor(m.z).toInt()
        for (t in 0 until 14) {
            val x = cx + rnd.nextInt(-9, 10); val z = cz + rnd.nextInt(-9, 10); val s = w.waterY(x, z)
            if (s < 0 || abs(s + 1 - fy) > 3) continue
            // from the water back toward the animal: the last dry block before it
            val a = atan2(m.z - z - 0.5f, m.x - x - 0.5f); var d = 0.5f
            while (d < 12f) { val px = x + 0.5f + cos(a) * d; val pz = z + 0.5f + sin(a) * d; val bx = floor(px).toInt(); val bz = floor(pz).toInt(); 
                if (w.waterY(bx, bz) < 0) { val g = w.surfaceY(bx, bz); return if (abs(g - s) <= 1) floatArrayOf(bx + 0.5f, bz + 0.5f, a + PI.toFloat()) else null }
                d += 0.5f }
        }
        return null
    }

    /** A free, dry place to stand close to a point: x, y, z. Falls back to the point itself. */
    fun dry(w: World, b: Body, x: Float, y: Float, z: Float, wetOk: Boolean = false): FloatArray {
        val cx = floor(x).toInt(); val cz = floor(z).toInt(); val cy = floor(y + 0.1f).toInt()
        for (r in 0..5) for (dz in -r..r) for (dx in -r..r) {
            if (max(abs(dx), abs(dz)) != r) continue
            for (k in 0 until 7) {
                val fy = cy + (if (k % 2 == 0) k / 2 else -(k + 1) / 2)
                if (fy > 20 && hole(cx + dx, cz + dz)) continue
                val under = w.get(cx + dx, fy - 1, cz + dz); if (under <= 0 || !B.solid[under] || under == B.FENCE || under == B.GATE) continue
                val at = w.get(cx + dx, fy, cz + dz); if (at < 0 || at == B.WATER || at == B.LAVA || at == B.CAMPFIRE) continue
                if (b.free(w, cx + dx + 0.5f, fy.toFloat(), cz + dz + 0.5f)) return floatArrayOf(cx + dx + 0.5f, fy.toFloat(), cz + dz + 0.5f)
            }
        }
        return floatArrayOf(x, y, z)
    }
    /** Is this open ground, not water? For choosing where to stroll. */
    fun ground(w: World, x: Float, z: Float): Boolean { val bx = floor(x).toInt(); val bz = floor(z).toInt(); return !w.ready(bx, bz) || !hole(bx, bz) && w.waterY(bx, bz) < 0 && w.get(bx, w.surfaceY(bx, bz), bz) != B.LAVA }
}
