package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Shape
import com.spyderrex.sigilwild.engine.WorldKind
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Going indoors. Step under somebody's roof and it lifts off, along with the floors above, and you look down into the room from over the
 * tops of the walls, like a doll's house; step out and it settles back. Doors open when you walk into them and close behind you, you're
 * steered through a doorway you've nearly lined up with, and you go round the furniture and not over it.
 */
class Indoors(private val g: Game) {
    /** Lift the roof off? (Settings.) Looking through your own eyes, it always stays on. */
    @Volatile var lifts = true
    /** Are you in a room? */
    @Volatile var on = false; private set
    /** How far the roof's come off: 0 on, 1 right off. */
    @Volatile var k = 0f; private set
    /** The part of the world that's opened up, and the height it's cut at. */
    @Volatile var x0 = 0f; private set
    @Volatile var z0 = 0f; private set
    @Volatile var x1 = 0f; private set
    @Volatile var z1 = 0f; private set
    @Volatile var cut = 1e6f; private set
    @Volatile var caps = IntArray(0); private set
    private var low = 0f; private var roof = 0f; private var base = 0; private var stood = 0f; private var timer = 0f; private var lx = 0; private var ly = 0; private var lz = 0; private var stale = 0f; private var size = 5f
    val room get() = size
    /** How wide a view's cleared through whatever's outside, between you and the room. */
    val clear get() = (1.8f + size * 0.45f) * k
    /** For looking into it when it gets it wrong. */
    var why = ""; private set

    /** With a little over, for the eaves. */
    fun holds(x: Float, z: Float) = x >= x0 - EAVE && x <= x1 + EAVE && z >= z0 - EAVE && z <= z1 + EAVE
    /** Which way you're looking, along the ground, and how much lower the walls on your side are. */
    @Volatile var ux = 1f; private set
    @Volatile var uz = 0f; private set
    @Volatile var drop = 0f; private set
    /** How high things are left standing on one square of the floor (see the shader, which does the same). */
    fun cutAt(x: Float, z: Float): Float { if (drop <= 0f) return cut; val s = (g.player.x - floor(x) - 0.5f) * ux + (g.player.z - floor(z) - 0.5f) * uz; val t = ((s + 0.95f) / 1.2f).coerceIn(0f, 1f); return cut - drop * t * t * (3 - 2 * t) }
    /** Is this out of the picture just now, lifted away with the roof? */
    fun gone(x: Float, y: Float, z: Float) = k > 0.02f && holds(x, z) && y > cutAt(x, z)

    fun step(dt: Float) {
        val p = g.player; timer -= dt; stale += dt
        if (timer <= 0f) { timer = 0.12f
            val x = floor(p.x).toInt(); val z = floor(p.z).toInt(); val y = floor(p.y + 0.1f).toInt()
            if (p.onGround && y != base) stood += 0.12f else stood = 0f
            if (x != lx || y != ly || z != lz || stale > 1.5f) { lx = x; ly = y; lz = z; stale = 0f; val was = on; on = may() && survey(x, y, z); if (on && (!was || abs(y - base) > 3)) base = y; if (on) { if (stood > 0.3f) { base = y; stood = 0f }; edges() } }
            else if (on && stood > 0.3f) { base = y; stood = 0f; edges() }
        }
        val want = if (on && lifts && !g.fpView) 1f else 0f
        k = if (want > k) min(want, k + dt * 2.6f) else max(want, k - dt * 3.4f)
        val e = k * k * (3 - 2 * k)
        // up a ladder, the cut goes up with you
        val to = (if (p.y > base + 1.3f) p.y else base.toFloat()) + 2.3f; low = if (k <= 0.02f || abs(low - to) > 12f) to else low + (to - low) * min(1f, dt * 7f)
        cut = if (k <= 0.001f) 1e6f else roof + (low - roof) * e; drop = max(0f, k - 0.4f) / 0.6f * 1.27f; val l = sqrt(g.camDir[0] * g.camDir[0] + g.camDir[2] * g.camDir[2]).coerceAtLeast(0.01f); ux = g.camDir[0] / l; uz = g.camDir[2] / l
        shut(dt)
    }
    fun reset() { on = false; k = 0f; cut = 1e6f; caps = IntArray(0); opened.clear(); lx = Int.MIN_VALUE }
    private fun may() = g.started && !g.aloft && !g.rail.riding && !g.rail.tunnel && g.sea.layer == 0 && !g.deep.active && !g.space.active && !g.voyage.landing && !g.voyage.lifting && g.riding == null && !g.skyline.rock()

    // ------------------------------------------------------------------ what's a room
    private val R = 17; private val W = R * 2 + 1
    private val seen = ByteArray(W * W); private val queue = IntArray(W * W)
    /** The first thing overhead, if there's anything built up there: how high it is, or -1. */
    private fun lid(x: Int, y: Int, z: Int): Int { val w = g.world
        for (h in y + 2..min(y + 24, com.spyderrex.sigilwild.engine.Chunk.H - 1)) { val id = w.get(x, h, z); if (id < 0) return -1; if (id == B.AIR || !B.solid[id]) continue; return if (id == B.LEAVES || id == B.VIOLET_LEAVES || id == B.BLOSSOM_LEAVES || id == B.CAP_RED || id == B.CAP_BLUE) -1 else h }; return -1 }
    private fun door(id: Int) = id == B.DOOR || id == B.DOOR_OPEN || id == B.GATE || id == B.GATE_OPEN
    /** Feels its way out from where you're standing, to the walls. A room has a roof over most of it and walls most of the way round. */
    private fun survey(px: Int, py: Int, pz: Int): Boolean {
        val w = g.world
        // the inside of a chimney, or a tower with nothing in it but the ladder
        fun tall(x: Int, z: Int) = (1..3).all { val id = w.get(x, py + it, z); id > 0 && B.solid[id] || door(id) }
        // a building of the town's may have the sky for a ceiling, and be a room all the same
        val own = g.city.around(px, pz); val bare = lid(px, py, pz) < 0
        if (bare && ((0 until 4).count { tall(px + DX[it], pz + DZ[it]) } == 4 || own == null)) { why = "no roof"; if ((0 until 4).count { tall(px + DX[it], pz + DZ[it]) } < 4) return false
            own?.let { b -> x0 = b[0].toFloat(); z0 = b[1].toFloat(); x1 = b[2].toFloat(); z1 = b[3].toFloat() } ?: run { x0 = px - 1f; z0 = pz - 1f; x1 = px + 2f; z1 = pz + 2f }
            var t = py + 3; for (z in z0.toInt() until z1.toInt()) for (x in x0.toInt() until x1.toInt()) t = max(t, min(w.surfaceY(x, z) + 1, py + 34)); roof = t.toFloat(); size = 2f; return true }
        seen.fill(0); var n = 0; var head = 0; var walls = 0; var gaps = 0
        fun c(x: Int, z: Int) = (z - pz + R) * W + x - px + R
        queue[n++] = c(px, pz); seen[queue[0]] = 1; var ax = px; var bx = px; var az = pz; var bz = pz; var ceil = py + 3
        while (head < n) { val q = queue[head++]; val x = q % W + px - R; val z = q / W + pz - R
            ax = min(ax, x); bx = max(bx, x); az = min(az, z); bz = max(bz, z); if (n > 640) { why = "too big"; return false }
            for (d in 0 until 4) { val nx = x + DX[d]; val nz = z + DZ[d]; if (abs(nx - px) >= R || abs(nz - pz) >= R) { gaps++; continue }
                val i = c(nx, nz); if (seen[i].toInt() != 0) continue; val id = w.get(nx, py + 1, nz); if (id < 0) return on
                val l = if (B.solid[id] && !door(id) || bare && own != null && nx > own[0] && nx < own[2] - 1 && nz > own[1] && nz < own[3] - 1) 0 else lid(nx, py, nz)
                if (door(id)) { if (l >= 0 && lid(nx + DX[d], py, nz + DZ[d]) >= 0) { seen[i] = 1; queue[n++] = i } else walls++; continue }
                if (B.solid[id]) { walls++; continue }
                if (l < 0) { gaps++; continue }
                ceil = max(ceil, l); seen[i] = 1; queue[n++] = i } }
        why = "$n cells, $walls walls, $gaps gaps"
        // under a roof of the town's own, a low one, walls or no walls: it'd be in the way
        val snug = own != null && !bare && lid(px, py, pz) < py + 6
        if (!snug) if (walls < (if (n <= 2) 4 else 7) || (if (own != null) gaps * 1.2f > walls || bare && gaps > max(3, walls / 3) else gaps * 4 > walls + 2)) return false
        // out to the outside of the walls, and to the eaves if there are any
        var wx0 = ax - 1; var wx1 = bx + 2; var wz0 = az - 1; var wz1 = bz + 2
        own?.let { b -> if (b[0] <= px && b[2] > px && b[1] <= pz && b[3] > pz) { wx0 = min(wx0, b[0]); wz0 = min(wz0, b[1]); wx1 = max(wx1, b[2]); wz1 = max(wz1, b[3]) } }
        fun eave(xs: IntRange, zs: IntRange): Boolean { var k = 0; for (z in zs) for (x in xs) { if (!B.solid[w.get(x, py + 1, z).coerceAtLeast(0)] && lid(x, py, z) >= 0) k++ }; return k * 2 > xs.count() * zs.count() }
        if (eave(wx0 - 1..wx0 - 1, wz0 until wz1)) wx0--; if (eave(wx1..wx1, wz0 until wz1)) wx1++; if (eave(wx0 until wx1, wz0 - 1..wz0 - 1)) wz0--; if (eave(wx0 until wx1, wz1..wz1)) wz1++
        var t = ceil + 1; for (z in wz0 until wz1) for (x in wx0 until wx1) t = max(t, min(w.surfaceY(x, z) + 1, py + 34))
        x0 = wx0.toFloat(); x1 = wx1.toFloat(); z0 = wz0.toFloat(); z1 = wz1.toFloat(); roof = t.toFloat(); size = max(bx - ax, bz - az) + 1f; return true
    }
    /** The walls: x, z, and what they're made of at the ankle, the waist and the head. */
    private fun edges() {
        val w = g.world; val l = ArrayList<Int>(); val y = base
        for (z in z0.toInt() until z1.toInt()) for (x in x0.toInt() until x1.toInt()) { val h = w.get(x, y + 2, z); if (h <= 0 || !B.solid[h] || B.def(h).shape != Shape.CUBE) continue; l += x; l += z; for (q in 0..2) l += w.get(x, y + q, z).let { if (it > 0 && B.solid[it] && B.def(it).shape == Shape.CUBE) it else 0 } }
        caps = l.toIntArray()
    }

    // ------------------------------------------------------------------ doors
    private class Opened(val x: Int, val y: Int, val z: Int, val gate: Boolean, /** The other half of a double door: how far along it is. */ val mx: Int, val mz: Int) { var t = 0f }
    private val opened = ArrayList<Opened>()
    /** Walk at a door and it opens. [dx], [dz]: which way you're trying to go. */
    fun push(dx: Float, dz: Float) {
        val p = g.player; val w = g.world; val l = sqrt(dx * dx + dz * dz); if (l < 0.05f || g.dead) return; val y = floor(p.y + 0.1f).toInt()
        val ux = dx / l; val uz = dz / l
        // straight ahead first, and then a little to either side
        for (o in floatArrayOf(0f, 0.35f, -0.35f, 0.66f, -0.66f)) for (r in floatArrayOf(0.55f, 0.95f)) { val x = floor(p.x + ux * r - uz * o).toInt(); val z = floor(p.z + uz * r + ux * o).toInt(); val id = w.get(x, y, z); if (id != B.DOOR && id != B.GATE) continue
            if (opened.any { it.x == x && it.y == y && it.z == z }) return
            var mx = 0; var mz = 0; for (d in 0 until 4) if (w.get(x + DX[d], y, z + DZ[d]) == id) { mx = DX[d]; mz = DZ[d] }
            swing(x, y, z, id == B.GATE, true); if (mx != 0 || mz != 0) swing(x + mx, y, z + mz, id == B.GATE, true, true); opened += Opened(x, y, z, id == B.GATE, mx, mz); return }
    }
    private fun swing(x: Int, y: Int, z: Int, gate: Boolean, open: Boolean, hush: Boolean = false) {
        val a = if (gate) B.GATE else B.DOOR; val b = if (gate) B.GATE_OPEN else B.DOOR_OPEN; val to = if (open) b else a; val from = if (open) a else b
        for (dy in -1..1) if (g.world.get(x, y + dy, z) == from) g.world.set(x, y + dy, z, to)
        if (!hush) g.sound(if (gate) Sfx.GATE else if (open) Sfx.DOOR else Sfx.DOOR_CLOSE, x + 0.5f, z + 0.5f)
    }
    /** And closes again, once everybody's through. */
    private fun shut(dt: Float) {
        if (opened.isEmpty()) return; val p = g.player
        for (o in opened.toList()) { o.t += dt; val id = g.world.get(o.x, o.y, o.z); if (id != (if (o.gate) B.GATE_OPEN else B.DOOR_OPEN)) { opened.remove(o); continue }
            if (o.t < 0.5f || g.dist2(p.x, p.z, o.x + 0.5f, o.z + 0.5f) < 1.9f * 1.9f && o.t < 60f) continue
            if (g.mobs.any { !it.dead && abs(it.x - o.x - 0.5f) < 0.5f + it.halfW && abs(it.z - o.z - 0.5f) < 0.5f + it.halfW && abs(it.y - o.y) < 2f }) continue
            if (abs(p.x - o.x - 0.5f) < 0.85f && abs(p.z - o.z - 0.5f) < 0.85f) continue
            swing(o.x, o.y, o.z, o.gate, false); if (o.mx != 0 || o.mz != 0) swing(o.x + o.mx, o.y, o.z + o.mz, o.gate, false, true); opened.remove(o) }
    }
    /**
     * Nearly lined up with the way through? Then you're eased across to it, and not left walking on the spot against the door frame.
     * Works for the end of a table, the corner of a house and the gap between two trees just as well.
     */
    fun ease(dt: Float, dx: Float, dz: Float) {
        val p = g.player; val w = g.world; val l = sqrt(dx * dx + dz * dz); if (l < 0.05f || !p.onGround) return; val ux = dx / l; val uz = dz / l; val along = abs(ux) >= abs(uz)
        val fx = if (along) (if (ux > 0) 0.3f else -0.3f) else 0f; val fz = if (along) 0f else (if (uz > 0) 0.3f else -0.3f)
        if (p.free(w, p.x + fx, p.y, p.z + fz)) return
        // the way you're leaning is tried first
        val lean = if (along) uz else ux; val s0 = if (lean >= 0f) 1f else -1f; var o = 0.08f
        while (o <= 0.74f) { for (s in floatArrayOf(s0, -s0)) { val sx = if (along) 0f else o * s; val sz = if (along) o * s else 0f
                if (p.free(w, p.x + sx, p.y, p.z + sz) && p.free(w, p.x + sx + fx, p.y, p.z + sz + fz)) { val m = min(o, dt * 3.4f) * s; if (along) { if (p.free(w, p.x, p.y, p.z + m)) p.z += m } else if (p.free(w, p.x + m, p.y, p.z)) p.x += m; return } }
            o += 0.09f }
    }
    /** Where the caps go on: the floor they stand on. */
    val floorY get() = base
    companion object {
        const val EAVE = 0.55f
        private val DX = intArrayOf(1, -1, 0, 0); private val DZ = intArrayOf(0, 0, 1, -1)
        /** What you'd walk around, and not over. */
        val furniture = BooleanArray(256) { val d = B.defs[it]; d != null && B.solid[it] && (d.interact || it == B.BOOKSHELF || it == B.COUNTER || d.shape == Shape.PROP) && it != B.STALAGMITE && it != B.DOOR && it != B.GATE && it != B.LADDER && it != B.FENCE }
    }
}
