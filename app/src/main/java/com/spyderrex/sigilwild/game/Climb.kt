package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Getting out of holes under your own power. By hand: walk into any wall and hold Jump, and up you go. Or, in a cave you've
 * dropped into, one tap finds the nearest way to daylight and takes it: along the ledges, up the walls, and up a rope where there's only air.
 */
class Climb(private val g: Game) {
    // ------------------------------------------------------------------ hand over hand
    /** You have hold of a wall right now. */
    @Volatile var gripping = false; private set
    private var stepT = 0f
    private fun solid(x: Int, y: Int, z: Int): Boolean { val b = g.world.get(x, y, z); return b > 0 && B.solid[b] }
    /** Dungeons and Sanctums are built to be walked, not climbed over. */
    fun allowed(): Boolean {
        if (g.deep.active || g.space.active || g.voyage.lifting || g.voyage.landing || g.rail.riding || g.aloft || g.mount != null || g.riding != null || g.dead) return false
        val x = floor(g.player.x).toInt(); val z = floor(g.player.z).toInt()
        if (Sanctum.near(g.seed, x, z)?.let { g.player.y < Sanctum.FY + 6 } == true) return false
        return g.worlds.away || Dungeon.at(g.seed, x, z, g.world.gen)?.inside(g.player.x, g.player.y, g.player.z) != true
    }
    /** Pushing against a wall? `jump` climbs it; without, you hang on. True while you have hold of it. */
    fun hand(dt: Float, wantX: Float, wantZ: Float, mag: Float, jump: Boolean): Boolean {
        val p = g.player; val was = gripping; gripping = false
        if (mag < 0.25f || p.inWater || !jump && (!was || p.onGround) || !allowed()) return false
        val a = atan2(wantZ, wantX); val fx = floor(p.x + cos(a) * 0.62f).toInt(); val fz = floor(p.z + sin(a) * 0.62f).toInt()
        if (fx == floor(p.x).toInt() && fz == floor(p.z).toInt()) return false
        val y = floor(p.y + 0.05f).toInt(); val foot = solid(fx, y, fz); val chest = solid(fx, y + 1, fz)
        if (!foot && !chest) return false
        // a step or a ledge you can simply hop onto isn't a climb
        if (p.onGround && !chest && !solid(fx, y + 2, fz)) return false
        gripping = true; p.onGround = false; p.fallSpeed = 0f
        if (jump) { p.vy = if (!chest) p.vy.coerceIn(4.4f, 6.5f) else 3.5f; p.walkPhase += dt * 7f; stepT -= dt; if (stepT <= 0f) { stepT = 0.34f; g.sound(Sfx.STEP_HARD, pitch = 0.9f + g.rnd.nextFloat() * 0.3f); dust(fx, y, fz) } } else p.vy = max(-0.35f, p.vy)
        p.yaw = a
        if (jump && !was) g.tip("handhold", "You've got hold of the wall! Keep pushing toward it and hold Jump to climb. Let go of Jump to hang on, and let go of the stick to drop.")
        return true
    }
    private fun dust(x: Int, y: Int, z: Int) { for (k in 0 until 3) g.particles.add(Particle(x + g.rnd.nextFloat(), y + 1f + g.rnd.nextFloat(), z + g.rnd.nextFloat(), g.rnd.nextFloat() - 0.5f, -0.5f, g.rnd.nextFloat() - 0.5f, 0.6f, 0xFFA8A098.toInt(), 0.05f, 4f)) }

    // ------------------------------------------------------------------ the way out
    /** On your way up (or feeling about for one). */
    @Volatile var on = false; private set
    @Volatile var seeking = false; private set
    /** How far below the grass you are, by the shape of the land. */
    fun depth(): Float { val x = floor(g.player.x).toInt(); val z = floor(g.player.z).toInt(); return (if (g.worlds.away && g.world.ready(x, z)) max(g.world.gen.height(x, z), g.world.surfaceY(x, z)) else g.world.gen.height(x, z)) + 1 - g.player.y }
    private var offerT = 0f; private var offered = false
    /** Is this somewhere you might want to climb out of? */
    fun offer(): Boolean { val now = System.nanoTime() / 1e9f; if (abs(now - offerT) > 0.4f) { offerT = now; offered = !on && !seeking && g.player.onGround && depth() > 3.5f && g.caves.here == null && allowed() && !g.raiding }; return offered }

    private var hunt: Hunt? = null
    fun start() {
        if (on || seeking || !allowed()) return
        g.cancelAct(); seeking = true; hunt = Hunt(floor(g.player.x).toInt(), floor(g.player.y + 0.1f).toInt(), floor(g.player.z).toInt()); g.sound(Sfx.STEP_HARD, pitch = 0.8f)
    }

    /** Looks for the cheapest way from here to open ground, a little each frame. */
    private inner class Hunt(val x0: Int, val y0: Int, val z0: Int) {
        private val R = 63; private val cap = 1 shl 17
        private val key = IntArray(cap) { -1 }; private val cost = FloatArray(cap); private val from = IntArray(cap) { -1 }; private val shut = BooleanArray(cap)
        private var heap = IntArray(4096); private var rank = FloatArray(4096); private var n = 0; private var count = 0
        private val top = g.world.gen.height(x0, z0) + 1
        private fun code(x: Int, y: Int, z: Int) = ((x - x0 + R) shl 14) or ((z - z0 + R) shl 7) or y
        private fun slot(k: Int): Int { var i = (k * -1640531527) ushr 15; while (key[i] != -1 && key[i] != k) i = (i + 1) and (cap - 1); return i }
        private fun push(s: Int, f: Float) { if (n == heap.size) { heap = heap.copyOf(n * 2); rank = rank.copyOf(n * 2) }; var i = n++; while (i > 0) { val p = (i - 1) / 2; if (rank[p] <= f) break; heap[i] = heap[p]; rank[i] = rank[p]; i = p }; heap[i] = s; rank[i] = f }
        private fun pop(): Int { val r = heap[0]; val s = heap[--n]; val f = rank[n]; var i = 0; while (true) { var c = i * 2 + 1; if (c >= n) break; if (c + 1 < n && rank[c + 1] < rank[c]) c++; if (rank[c] >= f) break; heap[i] = heap[c]; rank[i] = rank[c]; i = c }; heap[i] = s; rank[i] = f; return r }
        private fun open(x: Int, y: Int, z: Int): Boolean { val b = g.world.get(x, y, z); return b >= 0 && !B.solid[b] && b != B.LAVA }
        private fun fits(x: Int, y: Int, z: Int) = open(x, y, z) && open(x, y + 1, z)
        private fun wall(x: Int, y: Int, z: Int) = solid(x + 1, y, z) || solid(x - 1, y, z) || solid(x, y, z + 1) || solid(x, y, z - 1) || solid(x + 1, y + 1, z) || solid(x - 1, y + 1, z) || solid(x, y + 1, z + 1) || solid(x, y + 1, z - 1)
        private fun hope(y: Int) = max(0, top - y) * 1.3f
        init { val s = slot(code(x0, y0, z0)); key[s] = code(x0, y0, z0); cost[s] = 0f; push(s, hope(y0)); count = 1 }
        var path: List<IntArray>? = null
        /** True once it's finished, one way or the other. */
        fun work(budget: Int): Boolean {
            var b = budget
            while (b-- > 0) {
                if (n == 0 || count > cap * 3 / 5) return true
                val s = pop(); if (shut[s]) continue; shut[s] = true; val k = key[s]; val x = (k shr 14) - R + x0; val z = ((k shr 7) and 127) - R + z0; val y = k and 127; val c = cost[s]
                val stands = solid(x, y - 1, z)
                // daylight, with ground underfoot, at the height the land was before anybody dug it
                if (stands && y >= g.world.gen.height(x, z) && y > g.world.surfaceY(x, z) && g.world.get(x, y, z).let { it >= 0 && it != B.WATER }) { val out = ArrayList<IntArray>(); var q = s; while (q >= 0) { val e = key[q]; out += intArrayOf((e shr 14) - R + x0, e and 127, ((e shr 7) and 127) - R + z0); q = from[q] }; path = out.reversed(); return true }
                val hold = wall(x, y, z)
                for (d in 0..5) { val nx = x + DX[d]; val ny = y + DY[d]; val nz = z + DZ[d]; if (abs(nx - x0) >= R || abs(nz - z0) >= R || ny < 1 || ny > Chunk.H - 3 || !fits(nx, ny, nz)) continue
                    val step = when (d) { 4 -> if (hold) 1.6f else 2.3f; 5 -> if (stands) continue else 0.9f; else -> if (stands || solid(nx, ny - 1, nz)) 1f else if (hold && wall(nx, ny, nz)) 1.7f else 7f }
                    val e = code(nx, ny, nz); val t = slot(e); val f = c + step; if (key[t] == -1) { key[t] = e; cost[t] = f; from[t] = s; count++; push(t, f + hope(ny)) } else if (!shut[t] && f < cost[t]) { cost[t] = f; from[t] = s; push(t, f + hope(ny)) } }
            }
            return false
        }
    }

    // ------------------------------------------------------------------ going
    private var way: List<IntArray> = emptyList(); private var at = 0; private var letGo = 0f
    /** The rope: where it's tied (x, y, z), while you're on it. */
    val rope = FloatArray(3); @Volatile var roped = false; private set
    private fun held(c: IntArray): Boolean { val (x, y, z) = c; return solid(x + 1, y, z) || solid(x - 1, y, z) || solid(x, y, z + 1) || solid(x, y, z - 1) || solid(x + 1, y + 1, z) || solid(x - 1, y + 1, z) || solid(x, y + 1, z + 1) || solid(x, y + 1, z - 1) }
    private fun go(p: List<IntArray>) {
        way = p; at = 1; on = true; letGo = 0f; roped = false; val pl = g.player; pl.vx = 0f; pl.vy = 0f; pl.vz = 0f
        g.tip("wayout", "You've found a way up. You'll climb it by yourself: hold Jump to hurry, or pull the stick back to let go.")
    }
    fun stop(fall: Boolean) { on = false; roped = false; way = emptyList(); g.player.vy = 0f; g.player.fallSpeed = 0f; if (!fall) { var k = 0; while (!g.player.free(g.world, g.player.x, g.player.y, g.player.z) && k++ < 6) g.player.y += 0.5f } }

    /** Feels for the way, then runs the climb. While it does, you only choose how fast, or to let go. */
    fun step(dt: Float, stickY: Float, jump: Boolean) {
        val h = hunt
        if (h != null) { if (!h.work(5000)) return; hunt = null; seeking = false; val p = h.path; if (p == null || p.size < 2) { g.say("No way up to the daylight from here that you can see. Climb the walls by hand (push into one and hold Jump), and dig upward."); return }; if (g.dist2(g.player.x, g.player.z, p[0][0] + 0.5f, p[0][2] + 0.5f) > 9f) return; go(p) }
        if (!on) return
        val p = g.player; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; p.onGround = true
        if (stickY < -0.6f) { letGo += dt; if (letGo > 0.35f) { g.say("You let go."); stop(true); return } } else letGo = 0f
        if (g.dead) { stop(true); return }
        var left = (if (jump) 9f else 5.4f) * dt
        while (left > 0f && at < way.size) {
            val c = way[at]; val b = way[at - 1]; val up = c[1] > b[1]; val tx = c[0] + 0.5f; val ty = c[1].toFloat(); val tz = c[2] + 0.5f
            val dx = tx - p.x; val dy = ty - p.y; val dz = tz - p.z; val l = sqrt(dx * dx + dy * dy + dz * dz)
            if (up && !held(b)) { if (!roped) tie(at) } else if (!up && c[1] == b[1]) roped = false
            val rate = if (c[1] != b[1]) 0.72f else 1f; val move = left * rate
            if (l <= move || l < 0.01f) { p.x = tx; p.y = ty; p.z = tz; at++; left -= l / rate } else { p.x += dx / l * move; p.y += dy / l * move; p.z += dz / l * move; left = 0f }
            // face where you're going, or the wall you're on
            val face = if (c[0] != b[0] || c[2] != b[2]) atan2((c[2] - b[2]).toFloat(), (c[0] - b[0]).toFloat()) else (0..3).firstOrNull { solid(b[0] + DX[it], b[1], b[2] + DZ[it]) || solid(b[0] + DX[it], b[1] + 1, b[2] + DZ[it]) }?.let { atan2(DZ[it].toFloat(), DX[it].toFloat()) }
            if (face != null) { var q = face - p.yaw; while (q > PI) q -= (2 * PI).toFloat(); while (q < -PI) q += (2 * PI).toFloat(); p.yaw += q * min(1f, dt * 10f) }
        }
        p.walkPhase += dt * 6f; stepT -= dt; if (stepT <= 0f) { stepT = if (jump) 0.22f else 0.36f; g.sound(if (roped) Sfx.STEP_SOFT else Sfx.STEP_HARD, pitch = 0.9f + g.rnd.nextFloat() * 0.3f) }
        if (at >= way.size) { stop(false); g.bump("climbed_out"); g.sound(Sfx.CHIME); g.say(listOf("You haul yourself over the edge, into the light.", "Up, and out. The sky's still there.", "You lie on the grass a moment. It's very good grass.")[g.stat("climbed_out") % 3]) }
    }
    /** Throws a line to the top of this stretch of open air. */
    private fun tie(i: Int) { var k = i; while (k + 1 < way.size && way[k + 1][1] > way[k][1]) k++; rope[0] = way[k][0] + 0.5f; rope[1] = way[k][1] + 1.6f; rope[2] = way[k][2] + 0.5f; if (!roped) { g.sound(Sfx.SWING, pitch = 0.7f) }; roped = true }

    companion object { private val DX = intArrayOf(1, -1, 0, 0, 0, 0); private val DY = intArrayOf(0, 0, 0, 0, 1, -1); private val DZ = intArrayOf(0, 0, 1, -1, 0, 0) }
}
