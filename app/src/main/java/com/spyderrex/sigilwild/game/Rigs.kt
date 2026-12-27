package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.game.Models.begin
import com.spyderrex.sigilwild.game.Models.box
import com.spyderrex.sigilwild.game.Models.fly
import com.spyderrex.sigilwild.game.Models.light
import com.spyderrex.sigilwild.game.Models.limb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The great machines: diggers, dredges, derricks and drills, wheels and flames, the wires between them, and the golems who don't mind any of it. */
object Rigs {
    private fun now() = (System.nanoTime() / 1_000_000L % 10_000_000L) / 1000f
    private inline fun lit(f: () -> Unit) { val l = light; light = 1f; f(); light = l }
    private const val STEEL = 0x8A94A4L; private const val DARK = 0x33383FL; private const val BRASS = 0xC89A38L; private const val WOOD = 0x8A6438L; private const val GLOW = 0x7AE8FFL; private const val YELLOW = 0xE0A830L; private const val RED = 0xB0402EL
    private var shine = 1f
    private fun at(x: Float, y: Float, z: Float, yaw: Float = 0f, s: Float = 1f) = begin(x, y, z, yaw, shine, 0f, 0f, s)
    /** A straight piece from here to there. */
    private fun beam(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, w: Float, col: Long, h: Float = w, em: Float = 0f) { val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0; val f = sqrt(dx * dx + dz * dz); val l = sqrt(f * f + dy * dy); fly((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, atan2(dz, dx), atan2(dy, f), 0f, if (em > 0f) 1f else shine, 1f); box(0f, 0f, 0f, l / 2, h, w, 0f, col, em) }
    /** A wheel standing up, facing along z, before the turn. */
    private fun wheel(r: Float, turn: Float, n: Int, w: Float, col: Long, spokes: Boolean = true) { for (k in 0 until n) { val a = turn + k * 6.2832f / n; box(cos(a) * r, sin(a) * r, 0f, 0.09f * r + 0.04f, r * 3.3f / n, w, a, col); if (spokes && k % 2 == 0) box(cos(a) * r / 2, sin(a) * r / 2, 0f, r / 2, 0.05f, w * 0.4f, a, col) } }
    private fun smoke(x: Float, y: Float, z: Float, t: Float, n: Int = 5, col: Long = 0x9A98A0L, s: Float = 1f) { for (k in 0 until n) { val u = (t * 0.22f + k / n.toFloat()) % 1f; val q = (0.18f + u * 0.6f) * s * (if (u > 0.8f) (1f - u) * 5f else 1f); begin(x + u * 2.2f * s + sin(t + k * 2f) * 0.2f, y + u * 4.4f * s, z + sin(t * 0.7f + k) * 0.35f, k * 1.3f, shine * (0.85f + u * 0.2f), 0f, 0f, 1f); box(0f, 0f, 0f, q, q * 0.8f, q, 0f, col) } }
    private fun flame(x: Float, y: Float, z: Float, t: Float, s: Float, blue: Boolean = false) = lit { begin(x, y, z, t * 2f, 1f, 0f, 0f, s); val f = sin(t * 13f) * 0.1f; box(0f, 0.25f, 0f, 0.26f, 0.3f + f, 0.26f, 0f, if (blue) 0x4A8AFFL else 0xFF7A20L, 1f); box(0.05f, 0.55f + f, 0f, 0.17f, 0.34f, 0.17f, 0.2f, if (blue) 0x8AC8FFL else 0xFFB040L, 1f); box(0f, 0.95f + f, 0.03f, 0.08f, 0.26f, 0.08f, -0.2f, if (blue) 0xE0F4FFL else 0xFFE890L, 1f) }

    fun draw(g: Game, camX: Float, camZ: Float, far: Float) {
        if (g.deep.active || g.underground || g.space.active) return; val w = g.works; val t = now(); shine = 0.3f + 0.78f * g.daylight; val lim = (far + 22f) * (far + 22f)
        for (e in g.envoys.all) g.envoys.cart(e)?.let { c -> if (g.dist2(c[0], c[2], camX, camZ) < lim) handcart(c, t, if (e.state == 2) e.got else emptyList()) }
        if (g.worlds.away) { for (l in listOf(g.buildings) + g.towns.others.map { it.buildings }) for (b in l) if (b.plan == Plan.GATHERWORKS && b.done && g.dist2(b.cx, b.cz, camX, camZ) < lim) drill(g, b, t); return }
        for (d in w.digs) { if (g.dist2(d.cx, d.cz, camX, camZ) > lim) continue; if (d.laid <= 0) { if (d.stage == 0) sign(g, d, t); continue }; rig(g, d, t) }
        for (d in w.dams) if (d.laid && g.dist2(d.cx, d.cz, camX, camZ) < lim) dam(d, t)
        fun town(l: List<Building>) { for (b in l) if (b.done && b.plan.ordinal > Plan.SHIELDSPIRE.ordinal && g.dist2(b.cx, b.cz, camX, camZ) < lim) works(g, b, t) }
        town(g.buildings); for (o in g.towns.others) if (g.dist2(o.cx, o.cz, camX, camZ) < 300f * 300f) town(o.buildings)
        roads(g, camX, camZ, far, t); if (w.golems > 0 && g.hasHome && !g.towns.stranger) stroll(g, camX, camZ, far, t)
    }

    // ------------------------------------------------------------------ what you'd see if nobody's found it yet
    private fun sign(g: Game, d: Dig, t: Float) {
        val y = d.y + 1f; val q = java.util.Random(d.id * 77L)
        if (d.ore.sea) { val c = d.ore.color; lit { for (k in 0..9) { val u = (t * 0.35f + k * 0.37f) % 1f; begin(d.cx + (q.nextFloat() - 0.5f) * 5f, y + 0.02f, d.cz + (q.nextFloat() - 0.5f) * 5f, t, 0.9f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.12f + u * 0.5f, 0.03f, 0.12f + u * 0.5f, k * 0.7f, if (d.ore == Ore.SEAOIL) (if (k % 3 == 0) 0x6A4A8AL else 0x1A1620L) else if (d.ore == Ore.FISHERY) 0xD8E8F0L else c, if (d.ore == Ore.SEAOIL) 0f else 0.4f * (1f - u)) } }; return }
        when (d.ore) {
            Ore.OIL -> { at(d.cx, y - 0.02f, d.cz, 0.4f); for (k in 0..5) box((q.nextFloat() - 0.5f) * 3f, 0.03f, (q.nextFloat() - 0.5f) * 3f, 0.7f + q.nextFloat(), 0.03f, 0.6f + q.nextFloat() * 0.7f, 0f, 0x141018L); for (k in 0..2) { val u = (t * 0.5f + k * 0.37f) % 1f; box(k * 0.7f - 0.7f, 0.05f, k * 0.4f - 0.5f, 0.12f + u * 0.12f, 0.12f * (1f - u) + 0.02f, 0.12f + u * 0.12f, 0f, 0x2A2438L) } }
            Ore.GAS -> { at(d.cx, y, d.cz); for (k in 0..4) box((q.nextFloat() - 0.5f) * 2.4f, 0.12f, (q.nextFloat() - 0.5f) * 2.4f, 0.4f, 0.16f, 0.35f, q.nextFloat() * 0.4f, 0x6A6660L); flame(d.cx, y + 0.1f, d.cz, t, 0.9f, true); flame(d.cx + 0.8f, y, d.cz + 0.5f, t + 1f, 0.5f, true) }
            Ore.AETHER -> { at(d.cx, y, d.cz); for (k in 0..6) { val a = k * 0.9f; val r = 0.6f + (k % 3) * 0.7f; box(cos(a) * r, 0.4f, sin(a) * r, 0.11f, 0.5f + (k % 3) * 0.25f, 0.11f, (k % 3 - 1) * 0.25f, GLOW, 0.7f + sin(t * 2f + k) * 0.3f) } }
            Ore.RIVER -> { lit { for (k in 0..6) { val u = (t * 0.6f + k * 0.29f) % 1f; if (u < 0.4f) { begin(d.cx + (q.nextFloat() - 0.5f) * 7f, y + 0.08f, d.cz + (q.nextFloat() - 0.5f) * 7f, t, 1f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.09f, 0.03f, 0.09f, 0f, 0xFFE070L, 1f) } else { q.nextFloat(); q.nextFloat() } } } }
            Ore.TIMBER -> {}
            else -> { at(d.cx, y, d.cz); val c = d.ore.color; for (k in 0..8) { val s = 0.25f + q.nextFloat() * 0.5f; box((q.nextFloat() - 0.5f) * 5f, s * 0.4f, (q.nextFloat() - 0.5f) * 5f, s, s * 0.7f, s * 0.9f, q.nextFloat() * 0.6f, if (k % 3 == 0) 0x8A8478L else c) } }
        }
    }

    // ------------------------------------------------------------------ the works
    private fun rig(g: Game, d: Dig, t: Float) {
        val s = min(d.stage, d.laid); val y = d.y + 1f; val x = d.cx; val z = d.cz; val go = if (s >= 2 && g.works.power < 1f && d.mine) t * 0.4f else t
        if (d.ore.sea) { SeaWorks.draw(d, t, go); return }
        when (d.ore) {
            Ore.STONE, Ore.COAL, Ore.COPPER -> { val R = d.ore.reach(s); val fl = y - intArrayOf(0, 3, 5, 8, 8)[s]; val paint = if (d.ore == Ore.COAL) YELLOW else if (d.ore == Ore.COPPER) 0x3E8A70L else 0xA84A34L
                when (s) { 1 -> { crane(x + R + 0.6f, y, z - R * 0.5f, go, 0.8f, d); barrow(x + sin(t * 0.3f) * 4f, z + cos(t * 0.3f) * 3f, fl, t, d) }
                    2 -> { shovel(x, fl, z, go, 1f, paint); belt(x - 4f, fl + 0.4f, z + 3f, x - R - 3f, y + 2.6f, z + 3f, go, d.ore.color) }
                    else -> { if (d.ore == Ore.STONE) { crane(x - R - 0.6f, y, z, go, 1.7f, d); shovel(x + 3f, fl, z + 2f, go, 1.25f, paint) } else giant(x, fl, z, go, paint, d.ore.color); belt(x + 1f, fl + 0.6f, z + 6f, x - R - 5f, y + 4.4f, z + 9f, go, d.ore.color); heap(x - R - 6.5f, y, z + 9.6f, d.ore.color, 1.5f); if (s >= 4) for (k in 0..2) { val a = t * 0.12f + k * 2.1f; val r = 7f + k * 2f; val gx = x + cos(a) * r; val gz = z + sin(a) * r; golem(gx, y - min(8, ((R - r) / 1.55f + 0.4f).toInt()).toFloat(), gz, a + 1.57f, t + k, k == 1) } } } }
            Ore.IRON -> { val top = y + intArrayOf(0, 6, 8, 11, 11)[s] + 0.9f; val r = 0.7f + s * 0.18f; for (k in 0..(if (s >= 3) 1 else 0)) { at(x, top + r * 0.4f, z + (if (s >= 3) (k - 0.5f) * 1.5f else 0f), 0f); wheel(r, go * (if (k == 0) 1.6f else -1.6f), 10, 0.07f, if (s >= 3) RED else DARK) }
                val u = (sin(go * 0.4f) * 0.5f + 0.5f); beam(x + r, y, z, x + r, top, z, 0.035f, DARK); beam(x - r, top + r * 0.4f, z, x - 6f, y + 3f, z - 3f, 0.035f, DARK); at(x, y + 0.1f + u * (top - y - 2.6f) * 0.5f, z); box(0f, 0.9f, 0f, 0.7f, 0.06f, 0.7f, 0f, DARK); box(0f, 0.05f, 0f, 0.7f, 0.06f, 0.7f, 0f, DARK); for (a in intArrayOf(-1, 1)) for (b in intArrayOf(-1, 1)) box(0.62f * a, 0.5f, 0.62f * b, 0.05f, 0.45f, 0.05f, 0f, STEEL)
                rail(x, y, z, t, d.ore.color, s); if (s >= 2) smoke(x - 6.5f, y + 9f, z - 3.5f, t); if (s >= 4) { golem(x + 4f + sin(t * 0.2f) * 2.5f, y, z - 6f, if (cos(t * 0.2f) > 0) 0f else 3.14f, t, true); lit { at(x, top + 1.8f, z, t); box(0f, sin(t) * 0.1f, 0f, 0.3f, 0.3f, 0.3f, 0.785f, GLOW, 1f) } } }
            Ore.TIMBER -> { at(x + 2f, y + 1f, z); wheel(0.75f + s * 0.12f, -go * 7f, 14, 0.03f, 0xC8CCD4L, false); box(0f, 0f, 0f, 0.7f, 0.7f, 0.025f, go * 3f, 0xB8BCC4L); val u = (go * 0.18f) % 1f; at(x - 5f + u * 9f, y + 0.9f, z + 0.3f); box(0f, 0f, 0f, 1.8f, 0.28f, 0.28f, 0f, WOOD); box(1.82f, 0f, 0f, 0.03f, 0.24f, 0.24f, 0f, 0xD8B47AL); at(x, y + 0.45f, z + 0.3f); box(0f, 0f, 0f, 5.6f, 0.12f, 0.45f, 0f, 0x5A4228L); if (s >= 2) smoke(x + 8.5f, y + 8f, z - 0.5f, t, 5, 0xD0D0D4L); if (s >= 3) { crane(x - 7.4f, y, z + 5f, go, 1.1f, d) }; if (s >= 4) golem(x - 3f + sin(t * 0.25f) * 4f, y, z - 5f, if (cos(t * 0.25f) > 0) 0f else 3.14f, t, true) }
            Ore.OIL -> { if (s == 1) { at(x, y + 3f, z); box(0f, 0f, 0f, 1.3f, 0.1f, 0.1f, sin(t) * 0.05f, WOOD); limb(0f, 0f, 0f, 1.4f + sin(t * 0.8f) * 0.7f, 0.03f, 0.03f, 0f, 0x4A3A28L) } else derrick(x, y, z, go, if (s >= 3) 1.25f else 1f)
                if (s >= 3) { jack(x + 5.5f, y, z + 3.5f, 0.5f, go, 0f); jack(x - 1f, y, z + 7f, 2.2f, go, 2f); if (s >= 4) { jack(x + 1f, y, z - 7f, -1.8f, go, 4f); golem(x + 7f, y, z - 1f + sin(t * 0.3f) * 3f, if (cos(t * 0.3f) > 0) 1.57f else -1.57f, t, false) } }
                if (s >= 2) { beam(x - 8f, y, z - 1f, x - 8f, y + 6f, z - 1f, 0.09f, STEEL); flame(x - 8f, y + 6f, z - 1f, t, 1.1f); beam(x, y + 0.25f, z, x + 6f, y + 0.25f, z - 4.4f, 0.1f, BRASS); beam(x - 1f, y + 0.2f, z, x - 8f, y + 0.2f, z - 1f, 0.07f, BRASS) } }
            Ore.GAS -> { at(x, y, z); box(0f, 0.5f, 0f, 0.3f, 0.5f, 0.3f, 0f, DARK); box(0f, 1.15f, 0f, 0.55f, 0.16f, 0.55f, 0f, RED); box(0f, 1.7f, 0f, 0.2f, 0.45f, 0.2f, 0f, BRASS); box(0f, 2.2f, 0f, 0.42f, 0.08f, 0.08f, t * 0.2f, RED); for (a in intArrayOf(-1, 1)) box(0.5f * a, 1.6f, 0f, 0.35f, 0.09f, 0.09f, 0f, BRASS)
                if (s >= 2) { ball(x + 5f, y + 1.7f, z, 1.5f, 0xE4E8ECL); beam(x, y + 1.2f, z, x + 4f, y + 1.2f, z, 0.1f, BRASS) } else { flame(x + 2f, y + 1.4f, z, t, 0.6f, true); beam(x + 2f, y, z, x + 2f, y + 1.4f, z, 0.07f, DARK) }; if (s >= 3) { ball(x + 1f, y + 2.1f, z + 6f, 1.9f, 0xE4E8ECL); ball(x + 1f, y + 2.1f, z - 6f, 1.9f, 0xD8E4F0L); derrick(x - 3.5f, y, z + 4.5f, go, 0.85f) }
                if (s >= 2) { beam(x - 4f, y, z - 6f, x - 4f, y + 6.5f, z - 6f, 0.09f, STEEL); flame(x - 4f, y + 6.5f, z - 6f, t, 0.9f, true) }; if (s >= 4) golem(x + 5f, y, z - 4f + sin(t * 0.3f) * 2f, if (cos(t * 0.3f) > 0) 1.57f else -1.57f, t, false) }
            Ore.AETHER -> lit { for (k in 0 until 2 + s * 2) { val a = go * (0.35f + (k % 3) * 0.08f) + k * 6.283f / (2 + s * 2); val r = 1.7f + (k % 2) * 1.1f; begin(x + cos(a) * r, y + 2.2f + sin(go * 0.9f + k) * 0.5f + (k % 3) * 0.6f, z + sin(a) * r, a * 2f, 1f, 0f, 0.4f, 1f); box(0f, 0f, 0f, 0.15f, 0.4f, 0.15f, 0.2f, if (k % 2 == 0) GLOW else 0xC8A8FFL, 0.9f) }
                val tall = if (s >= 3) 15f else 3f + s * 2f; begin(x, y, z, go * 0.5f, 1f, 0f, 0f, 1f); box(0f, tall / 2, 0f, 0.13f + s * 0.05f, tall / 2, 0.13f + s * 0.05f, 0f, 0xBFF6FFL, 0.8f)
                if (s >= 2) for (q in 0..(s - 2)) { begin(x, y + 3.4f + q * 2.4f, z, go * (if (q % 2 == 0) 0.6f else -0.5f), 1f, 0f, sin(go * 0.4f + q) * 0.2f, 1f); val r = 3.2f - q * 0.5f; for (k in 0 until 16) { val a = k * 0.3927f; box(cos(a) * r, 0f, sin(a) * r, 0.1f, 0.09f, r * 0.21f, 0f, if (k % 4 == 0) GLOW else BRASS, if (k % 4 == 0) 1f else 0.35f) } }; if (s >= 4) golem(x + cos(t * 0.1f) * 6.8f, y, z + sin(t * 0.1f) * 6.8f, t * 0.1f + 1.57f, t, false) }
            Ore.RIVER -> dredge(d, s, go)
            else -> {}
        }
    }
    private fun heap(x: Float, y: Float, z: Float, col: Long, s: Float) { at(x, y, z, 0.5f, s); for (k in 0..3) box(0f, 0.25f + k * 0.42f, 0f, 1.7f - k * 0.42f, 0.25f, 1.7f - k * 0.42f, 0f, col); box(0.8f, 0.3f, 0.9f, 0.7f, 0.3f, 0.7f, 0.3f, col) }
    /** Boxes in five layers, each turned twice: round enough. */
    private fun ball(x: Float, y: Float, z: Float, r: Float, col: Long) { for (k in 0..1) { at(x, y, z, k * 0.785f); for (l in -2..2) { val h = l * 0.38f; val w = sqrt(1f - h * h); box(0f, h * r, 0f, r * w * 0.76f, r * 0.2f, r * w * 0.76f, 0f, col) } }; at(x, y, z, 0.39f); for (k in 0..1) { at(x, y, z, 0.39f + k * 0.785f); box(0f, 0f, 0f, r * 0.79f, 0.07f, r * 0.79f, 0f, RED) }; at(x, y, z); for (a in intArrayOf(-1, 1)) for (b in intArrayOf(-1, 1)) box(r * 0.55f * a, -r * 0.72f, r * 0.55f * b, 0.09f, r * 0.45f, 0.09f, 0f, DARK) }
    private fun belt(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, t: Float, load: Long) {
        beam(x0, y0, z0, x1, y1, z1, 0.5f, DARK, 0.1f); beam(x0, y0 - 0.35f, z0, x1, y1 - 0.35f, z1, 0.35f, STEEL, 0.08f); val l = sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0)); val n = (l / 1.5f).toInt().coerceIn(3, 14)
        for (k in 0 until n) { val u = (k / n.toFloat() + t * 0.9f / l) % 1f; at(x0 + (x1 - x0) * u, y0 + (y1 - y0) * u + 0.26f, z0 + (z1 - z0) * u, k * 1.7f); val s = 0.2f + (k % 3) * 0.06f; box(0f, 0f, 0f, s, s * 0.8f, s, 0.3f, load) }
        for (k in 1..2) { val u = k / 2.4f + 0.12f; beam(x0 + (x1 - x0) * u, y0 + (y1 - y0) * u - 0.4f, z0 + (z1 - z0) * u, x0 + (x1 - x0) * u, y0 + (y1 - y0) * u - 4f, z0 + (z1 - z0) * u, 0.09f, STEEL) }
    }
    private fun barrow(x: Float, z: Float, y: Float, t: Float, d: Dig) { at(x, y + 0.45f, z, -t * 0.3f); box(0f, 0f, 0f, 0.45f, 0.2f, 0.3f, 0f, WOOD); box(0f, 0.24f, 0f, 0.36f, 0.14f, 0.24f, 0f, d.ore.color); box(0.5f, -0.22f, 0f, 0.16f, 0.16f, 0.05f, t * 3f, DARK) }
    private fun crane(x: Float, y: Float, z: Float, t: Float, s: Float, d: Dig) {
        val a = sin(t * 0.17f) * 1.5f + 3.14f; val c = cos(a); val n = sin(a); val tall = 6f * s; val arm = 6.5f * s; at(x, y, z, 0f, s); box(0f, 0.25f, 0f, 1.1f, 0.25f, 1.1f, 0f, DARK); for (p in intArrayOf(-1, 1)) for (q in intArrayOf(-1, 1)) box(0.45f * p, 3f, 0.45f * q, 0.08f, 2.9f, 0.08f, 0f, if (s > 1.2f) STEEL else WOOD); for (k in 1..4) box(0f, k * 1.2f, 0f, 0.5f, 0.05f, 0.5f, 0f, if (s > 1.2f) STEEL else WOOD)
        val hx = x + c * arm; val hz = z + n * arm; beam(x - c * arm * 0.4f, y + tall, z - n * arm * 0.4f, hx, y + tall, hz, 0.16f * s, if (s > 1.2f) YELLOW else WOOD); beam(x, y + tall + 1.4f * s, z, hx, y + tall, hz, 0.03f, DARK); beam(x, y + tall, z, x, y + tall + 1.4f * s, z, 0.09f * s, if (s > 1.2f) YELLOW else WOOD); at(x - c * arm * 0.4f, y + tall - 0.4f * s, z - n * arm * 0.4f, a, s); box(0f, 0f, 0f, 0.5f, 0.45f, 0.5f, 0f, DARK)
        val drop = 2.4f * s + sin(t * 0.5f) * 1.8f * s; beam(hx, y + tall, hz, hx, y + tall - drop, hz, 0.03f, DARK); at(hx, y + tall - drop - 0.5f * s, hz, a + t * 0.1f, s); box(0f, 0f, 0f, 0.6f, 0.4f, 0.45f, 0f, d.ore.color)
    }
    private fun shovel(x: Float, y: Float, z: Float, t: Float, s: Float, paint: Long) {
        val a = sin(t * 0.21f) * 1.7f; val dig = sin(t * 0.63f) * 0.5f; at(x, y, z, 0.3f, s); for (q in intArrayOf(-1, 1)) { box(0f, 0.38f, 1f * q, 1.6f, 0.38f, 0.32f, 0f, DARK); for (k in -1..1) box(k * 0.95f, 0.38f, 1.33f * q, 0.24f, 0.24f, 0.04f, t * 0.4f, STEEL) }; box(0f, 0.85f, 0f, 0.8f, 0.12f, 0.8f, 0f, STEEL)
        at(x, y, z, a, s); box(-0.4f, 1.9f, 0f, 1.6f, 0.95f, 1.15f, 0f, paint); box(-0.4f, 2.95f, 0f, 1.75f, 0.1f, 1.3f, 0f, DARK); box(1.24f, 2f, 0.55f, 0.03f, 0.5f, 0.45f, 0f, 0xBFE6F2L, 0.3f); box(-1.5f, 3.6f, 0.4f, 0.2f, 0.7f, 0.2f, 0f, DARK); box(-0.6f, 3.3f, -0.5f, 0.35f, 0.35f, 0.35f, 0f, BRASS)
        box(2.6f, 3f, 0f, 2.2f, 0.18f, 0.2f, 0.62f, STEEL); val ex = 4.2f; val ey = 4.2f; box(ex - 0.6f + dig, ey - 1.5f, 0f, 1.5f, 0.13f, 0.15f, -1.1f + dig * 0.5f, paint); box(ex + 0.1f + dig * 1.6f, ey - 3f + dig * 0.7f, 0f, 0.6f, 0.5f, 0.6f, dig, DARK); for (k in -1..1) box(ex + 0.72f + dig * 1.6f, ey - 3.3f + dig * 0.7f, k * 0.4f, 0.16f, 0.07f, 0.07f, 0f, STEEL)
        val c = cos(a); val n = sin(a); smoke(x + (-1.5f * c - 0.4f * n) * s, y + 4.4f * s, z + (-1.5f * n + 0.4f * c) * s, t, 4)
    }
    /** The bucket-wheel excavator: as long as a street, and slower than a cow. */
    private fun giant(x: Float, y: Float, z: Float, t: Float, paint: Long, load: Long) {
        val a = sin(t * 0.07f) * 2.4f; val c = cos(a); val n = sin(a); at(x, y, z, 0.2f); for (q in intArrayOf(-1, 1)) for (p in intArrayOf(-1, 1)) { box(1.9f * p, 0.55f, 1.8f * q, 1.5f, 0.55f, 0.6f, 0f, DARK); for (k in -1..1) box(1.9f * p + k * 0.85f, 0.5f, 2.42f * q, 0.3f, 0.3f, 0.04f, t * 0.3f, STEEL) }; box(0f, 1.5f, 0f, 2.6f, 0.4f, 2.4f, 0f, STEEL); box(0f, 2.1f, 0f, 1.8f, 0.3f, 1.8f, 0f, DARK)
        at(x, y, z, a); box(-0.6f, 3.7f, 0f, 2.6f, 1.3f, 1.7f, 0f, paint); box(-0.6f, 5.1f, 0f, 2.8f, 0.12f, 1.9f, 0f, DARK); for (k in -1..1) box(-0.6f + k * 1.4f, 4.1f, 1.72f, 0.4f, 0.35f, 0.03f, 0f, 0xFFE8A0L, if (light < 0.6f) 1f else 0.3f); for (q in intArrayOf(-1, 1)) { box(-0.4f, 8f, 1f * q, 0.16f, 3.2f, 0.16f, -0.12f, paint); box(-1.4f, 7.6f, 1f * q, 0.12f, 3f, 0.12f, 0.24f, paint) }; box(-0.7f, 11f, 0f, 0.5f, 0.2f, 1.3f, 0f, DARK)
        val rise = 0.42f + sin(t * 0.11f) * 0.07f; val tip = 11.6f; val bx = x + c * tip; val bz = z + n * tip; val by = y + 4f + tip * rise; for (q in intArrayOf(-1, 1)) beam(x + c * 1.5f - n * 0.9f * q, y + 4f, z + n * 1.5f + c * 0.9f * q, bx - n * 0.7f * q, by, bz + c * 0.7f * q, 0.15f, paint, 0.28f); for (k in 1..5) { val u = 1.5f + k * 1.9f; at(x + c * u, y + 4f + u * rise, z + n * u, a); box(0f, 0f, 0f, 0.09f, 0.09f, 0.95f, 0f, STEEL) }
        beam(x - c * 0.7f, y + 11f, z - n * 0.7f, bx, by + 0.3f, bz, 0.05f, DARK); beam(x - c * 0.7f, y + 11f, z - n * 0.7f, x - c * 9f, y + 5.6f, z - n * 9f, 0.05f, DARK); beam(x - c * 1f, y + 5f, z - n * 1f, x - c * 9f, y + 5.4f, z - n * 9f, 0.5f, paint, 0.22f); at(x - c * 9f, y + 5f, z - n * 9f, a); box(0f, 0f, 0f, 1f, 1f, 1.4f, 0f, DARK)
        // the wheel
        val spin = -t * 0.9f; at(bx + c * 0.8f, by, bz + n * 0.8f, a); wheel(2.1f, spin, 12, 0.32f, STEEL); for (k in 0 until 10) { val q = spin + k * 0.6283f; box(cos(q) * 2.45f, sin(q) * 2.45f, 0f, 0.36f, 0.34f, 0.5f, q, YELLOW); if (sin(q) > -0.2f && cos(q) > -0.4f) box(cos(q) * 2.6f, sin(q) * 2.6f, 0f, 0.24f, 0.24f, 0.4f, q, load) }; box(0f, 0f, 0f, 0.4f, 0.4f, 0.6f, 0f, DARK)
        for (k in 0..6) { val u = 1f - ((k / 7f + t * 0.08f) % 1f); val q = 1f + u * (tip - 2f); at(x + c * q, y + 4.35f + q * rise, z + n * q, k.toFloat()); box(0f, 0f, 0f, 0.26f, 0.2f, 0.26f, 0.2f, load) }
        // and where it all goes
        val o = 2.5f; beam(x, y + 3.4f, z, x + cos(o) * 11f, y + 8.6f, z + sin(o) * 11f, 0.45f, paint, 0.2f); lit { at(bx, by + 1.2f, bz); box(0f, 1.7f, 0f, 0.12f, 0.12f, 0.12f, 0f, if (sin(t * 4f) > 0) 0xFF5A3AL else 0x6A2418L, 1f) }
    }
    private fun rail(x: Float, y: Float, z: Float, t: Float, load: Long, s: Int) { for (q in intArrayOf(-1, 1)) beam(x - 1f, y + 0.06f, z + 3.4f + 0.35f * q, x + 8.4f, y + 0.06f, z + 3.4f + 0.35f * q, 0.05f, STEEL); val u = (sin(t * 0.35f) * 0.5f + 0.5f) * 6f; for (k in 0 until s) { at(x + 0.6f + u + k * -1.05f + 1f, y + 0.5f, z + 3.4f); box(0f, 0f, 0f, 0.45f, 0.28f, 0.36f, 0f, 0x6A4A34L); box(0f, 0.32f, 0f, 0.36f, 0.12f, 0.28f, 0f, load); for (p in intArrayOf(-1, 1)) box(0.25f * p, -0.32f, 0f, 0.12f, 0.12f, 0.38f, u, DARK) } }
    private fun derrick(x: Float, y: Float, z: Float, t: Float, s: Float) {
        val h = 10f * s; val b = 1.8f * s; for (p in intArrayOf(-1, 1)) for (q in intArrayOf(-1, 1)) beam(x + b * p, y, z + b * q, x + 0.35f * s * p, y + h, z + 0.35f * s * q, 0.1f * s, STEEL); for (k in 1..5) { val u = k / 5.6f; val w = b + (0.35f * s - b) * u; at(x, y + h * u, z); box(0f, 0f, w, w, 0.06f, 0.06f, 0f, STEEL); box(0f, 0f, -w, w, 0.06f, 0.06f, 0f, STEEL); box(w, 0f, 0f, 0.06f, 0.06f, w, 0f, STEEL); box(-w, 0f, 0f, 0.06f, 0.06f, w, 0f, STEEL) }
        at(x, y + h + 0.2f, z); box(0f, 0f, 0f, 0.6f * s, 0.12f, 0.6f * s, 0f, DARK); at(x, y, z, t * 2.4f); val u = sin(t * 0.5f) * 1.2f; box(0f, 3.4f * s + u, 0f, 0.09f, 3.4f * s, 0.09f, 0f, 0xB8C0CCL); box(0f, 6.6f * s + u, 0f, 0.35f, 0.3f, 0.35f, 0f, YELLOW); at(x, y + 0.4f, z); box(0f, 0f, 0f, 0.7f, 0.4f, 0.7f, 0f, RED); lit { at(x, y + h + 0.55f, z); box(0f, 0f, 0f, 0.13f, 0.13f, 0.13f, 0f, if (sin(t * 3f) > 0f) 0xFF5A3AL else 0x6A2418L, 1f) }
    }
    /** Nodding donkeys. */
    private fun jack(x: Float, y: Float, z: Float, yaw: Float, t: Float, off: Float) {
        val a = sin(t * 1.3f + off) * 0.26f; at(x, y, z, yaw); box(0f, 0.12f, 0f, 2.2f, 0.12f, 0.7f, 0f, DARK); for (q in intArrayOf(-1, 1)) { box(-0.1f, 1.2f, 0.35f * q, 0.09f, 1.15f, 0.07f, 0.18f, STEEL); box(0.35f, 1.2f, 0.35f * q, 0.09f, 1.15f, 0.07f, -0.18f, STEEL) }; box(0.12f, 2.4f, 0f, 1.75f, 0.16f, 0.16f, a, RED); val hx = 0.12f + cos(a) * 1.8f; val hy = 2.4f + sin(a) * 1.8f; box(hx, hy - 0.2f, 0f, 0.24f, 0.5f, 0.2f, a, RED); box(hx + 0.2f, (hy - 0.6f) / 2f, 0f, 0.03f, (hy - 0.6f) / 2f, 0.03f, 0f, 0xD0D4DAL)
        val c = t * 1.3f + off; val tx = 0.12f - cos(a) * 1.5f; val ty = 2.4f - sin(a) * 1.5f; box(tx, (ty + 0.8f) / 2f, 0.3f, 0.06f, (ty - 0.8f) / 2f + 0.1f, 0.05f, 0f, STEEL); box(tx + cos(c) * 0.4f, 0.85f + sin(c) * 0.4f, 0f, 0.42f, 0.24f, 0.26f, c, YELLOW); box(-1.7f, 0.5f, 0f, 0.4f, 0.35f, 0.4f, 0f, BRASS)
    }
    /** Buckets go down one end, and a very small amount of gold comes out of the other. */
    private fun dredge(d: Dig, s: Int, t: Float) {
        val y = d.y + 1f; if (s == 1) { at(d.cx + 2f, y - 0.05f, d.cz, d.axis); box(0f, 0.05f, 0f, 1.6f, 0.12f, 1.1f, 0f, WOOD); box(0f, 0.6f, 0f, 0.8f, 0.08f, 0.4f, sin(t * 3f) * 0.15f, WOOD); for (q in intArrayOf(-1, 1)) box(0.7f * q, 0.35f, 0f, 0.05f, 0.3f, 0.3f, 0f, WOOD); lit { box(0.2f, 0.72f, 0f, 0.07f, 0.04f, 0.07f, t, 0xFFD850L, 1f) }; return }
        val k0 = if (s == 2) 0.62f else if (s == 3) 1f else 1.18f; val run = if (s == 2) 5f else 3f; val o = sin(t * 0.045f) * run; val c = cos(d.axis); val n = sin(d.axis); val x = d.cx + c * o; val z = d.cz + n * o; val b = y - 0.1f + sin(t * 0.7f) * 0.04f
        at(x, b, z, d.axis, k0); box(0f, 0.3f, 0f, 6.2f, 0.55f, 2.3f, 0f, 0x7A3A2EL); box(0f, 0.9f, 0f, 6.3f, 0.08f, 2.4f, 0f, WOOD); box(-1.2f, 2.3f, 0f, 3.6f, 1.35f, 1.8f, 0f, 0xE0D8C4L); box(-1.6f, 4.5f, 0f, 2.6f, 0.9f, 1.5f, 0f, 0xE0D8C4L); box(-1.2f, 3.7f, 0f, 3.9f, 0.09f, 2.1f, 0f, RED); box(-1.6f, 5.45f, 0f, 2.9f, 0.09f, 1.8f, 0f, RED); for (q in intArrayOf(-1, 1)) for (k in -2..2) { box(-1.2f + k * 1.35f, 2.5f, 1.82f * q, 0.36f, 0.4f, 0.03f, 0f, 0xFFE8A0L, if (light < 0.6f) 1f else 0.25f); if (abs(k) < 2) box(-1.6f + k * 1.4f, 4.6f, 1.52f * q, 0.34f, 0.32f, 0.03f, 0f, 0xFFE8A0L, if (light < 0.6f) 1f else 0.25f) }
        for (k in 0..1) { box(-2.6f + k * 1.7f, 6.7f, 0f, 0.26f, 1.3f, 0.26f, 0f, DARK); box(-2.6f + k * 1.7f, 7.8f, 0f, 0.31f, 0.12f, 0.31f, 0f, BRASS) }; for (q in intArrayOf(-1, 1)) { box(3.2f, 3.1f, 1.1f * q, 0.13f, 2.3f, 0.13f, -0.1f, STEEL); box(4.4f, 2.8f, 1.1f * q, 0.13f, 2.2f, 0.13f, 0.25f, STEEL) }; box(3.6f, 5.3f, 0f, 0.4f, 0.16f, 1.3f, 0f, STEEL)
        // the ladder of buckets
        val lx0 = 2.2f; val ly0 = 3.6f; val lx1 = 8.4f; val ly1 = -1.6f; val sl = atan2(ly1 - ly0, lx1 - lx0); box((lx0 + lx1) / 2, (ly0 + ly1) / 2, 0f, 4.05f, 0.2f, 0.5f, sl, STEEL); for (k in 0 until 11) { val u = (k / 11f + t * 0.07f) % 1f; val up = u * 2f; val f = if (up < 1f) 1f - up else up - 1f; val side = if (up < 1f) 0.55f else -0.5f; val px = lx0 + (lx1 - lx0) * f - sin(sl) * side; val py = ly0 + (ly1 - ly0) * f + cos(sl) * side; box(px, py, 0f, 0.34f, 0.26f, 0.42f, sl, DARK); if (up < 1f) box(px, py + 0.24f, 0f, 0.24f, 0.12f, 0.34f, sl, 0xB89A60L) }; box(lx0, ly0, 0f, 0.6f, 0.6f, 0.55f, -t * 0.8f, BRASS)
        // the paddle wheel, and the arm that throws the gravel away
        val cw = cos(d.axis); val sw = sin(d.axis); at(x - cw * 6.7f * k0, b + 0.9f * k0, z - sw * 6.7f * k0, d.axis, k0); wheel(1.5f, -t * 1.1f, 10, 1.5f, RED); val a = d.axis + PI.toFloat() + sin(t * 0.1f) * 0.5f; val ax = x - cw * 3f * k0; val az = z - sw * 3f * k0; beam(ax, b + 3.4f * k0, az, ax + cos(a) * 9f * k0, b + 5f * k0, az + sin(a) * 9f * k0, 0.35f, STEEL, 0.12f); for (k in 0..3) { val u = (t * 0.8f + k * 0.25f) % 1f; at(ax + cos(a) * 9.2f * k0, b + 5f * k0 - u * u * 4.6f * k0, az + sin(a) * 9.2f * k0); box(0f, 0f, 0f, 0.16f, 0.16f, 0.16f, 0f, 0xA89878L) }
        smoke(x - cw * 2.6f * k0, b + 8f * k0, z - sw * 2.6f * k0, t, 5); if (s >= 4) lit { at(x + cw * 3.6f * k0, b + 6.4f * k0, z + sw * 3.6f * k0, t); box(0f, 0f, 0f, 0.35f, 0.35f, 0.35f, 0.785f, GLOW, 1f) }
    }
    /** Clay, mostly, and very willing. */
    fun golem(x: Float, y: Float, z: Float, yaw: Float, t: Float, load: Boolean, s: Float = 1f) {
        val w = sin(t * 3f) * 0.45f; at(x, y, z, yaw, s); val clay = 0xB08868L; val dk = 0x8A6448L; limb(0f, 0.95f, 0.26f, 0.95f, 0.17f, 0.17f, w, dk); limb(0f, 0.95f, -0.26f, 0.95f, 0.17f, 0.17f, -w, dk); box(0f, 1.5f, 0f, 0.36f, 0.58f, 0.56f, 0f, clay); box(0.02f, 1.95f, 0f, 0.4f, 0.2f, 0.66f, 0f, dk); box(0.1f, 2.35f, 0f, 0.28f, 0.25f, 0.3f, 0f, clay)
        if (load) { limb(0.05f, 1.95f, 0.72f, 1.05f, 0.16f, 0.16f, 1.35f, clay); limb(0.05f, 1.95f, -0.72f, 1.05f, 0.16f, 0.16f, 1.35f, clay); box(0.95f, 2f, 0f, 0.42f, 0.4f, 0.62f, 0f, 0x8A8478L) } else { limb(0f, 1.95f, 0.72f, 1.1f, 0.16f, 0.16f, -w, clay); limb(0f, 1.95f, -0.72f, 1.1f, 0.16f, 0.16f, w, clay) }
        lit { for (q in intArrayOf(-1, 1)) box(0.38f, 2.4f, 0.12f * q, 0.02f, 0.05f, 0.05f, 0f, GLOW, 1f); box(0.37f, 1.6f, 0f, 0.02f, 0.14f, 0.05f, 0f, GLOW, 1f); box(0.37f, 1.6f, 0f, 0.02f, 0.04f, 0.16f, 0f, GLOW, 1f) }
    }
    private fun dam(d: Dam, t: Float) {
        val ux = cos(d.axis); val uz = sin(d.axis); val vx = -uz; val vz = ux; val drop = d.pool - d.level; val x = d.cx - ux * 3.4f; val z = d.cz - uz * 3.4f
        lit { for (k in 0 until 14) { val u = (t * 0.9f + k * 0.37f) % 1f; val s = (k % 7 - 3) * 0.5f; at(x + vx * s - ux * (0.3f + u * 0.5f), d.pool + 0.8f - u * (drop + 0.6f), z + vz * s - uz * (0.3f + u * 0.5f), k.toFloat()); light = shine; box(0f, 0f, 0f, 0.16f, 0.4f, 0.16f, 0f, 0xE4F4FCL, 0.2f) }
            for (k in 0 until 8) { val u = (t * 0.5f + k * 0.13f) % 1f; val a = k * 0.8f; at(x - ux * (1f + u * 1.6f) + cos(a) * u * 1.6f, d.level + 0.9f + u * 0.7f, z - uz * (1f + u * 1.6f) + sin(a) * u * 1.6f, a); light = shine; val q = 0.4f * (1f - u) + 0.08f; box(0f, 0f, 0f, q, q * 0.6f, q, 0f, 0xF0FAFFL, 0.15f) } }
        // a wheel on either side of the water
        val r = 1.7f + drop * 0.25f; for (s in intArrayOf(-1, 1)) { at(d.cx - ux * 3.3f + vx * 4.6f * s, d.level + r * 0.75f + 0.6f, d.cz - uz * 3.3f + vz * 4.6f * s, d.axis + 1.5708f); wheel(r, t * 1.2f * s, 12, 0.45f, 0x6A4A2CL); box(0f, 0f, 0f, 0.35f, 0.35f, 0.8f, 0f, BRASS) }
    }

    // ------------------------------------------------------------------ in town
    private fun works(g: Game, b: Building, t: Float) {
        val x = b.cx; val z = b.cz; val y = b.y.toFloat(); fun spot(lx: Float, lz: Float): FloatArray { val (rx, rz) = turn(lx, lz, b); return floatArrayOf(b.x + rx, b.z + rz) }; val face = intArrayOf(1, 2, 3, 0)[b.rot and 3] * 1.5708f
        when (b.plan) {
            Plan.WINDTOWER -> { val p = spot(2.5f, 1.2f); at(p[0], y + 14.5f, p[1], face + 1.5708f); box(0f, 0f, 0f, 0.35f, 0.35f, 0.35f, 0f, BRASS); for (k in 0..2) { val a = t * 0.9f + k * 2.0944f; box(cos(a) * 3f, sin(a) * 3f, 0f, 2.8f, 0.26f, 0.05f, a, 0xF0F0ECL); box(cos(a) * 5.6f, sin(a) * 5.6f, 0f, 0.3f, 0.2f, 0.06f, a, RED) } }
            Plan.POWERHOUSE -> { for (c in floatArrayOf(2f, 10f)) { val p = spot(c, 2f); smoke(p[0], y + 13.2f, p[1], t + c, 6, 0x8A8890L, 1.3f) }; lit { val p = spot(5.5f, 4.5f); at(p[0], y + 7.4f, p[1], t * 0.4f); box(0f, sin(t * 2f) * 0.1f, 0f, 0.35f, 0.35f, 0.35f, 0.785f, 0xFFE070L, 1f) } }
            Plan.LEYWELL -> lit { begin(x, y, z, t * 0.6f, 1f, 0f, 0f, 1f); box(0f, 8f, 0f, 0.3f, 8f, 0.3f, 0f, 0xBFF6FFL, 0.75f); for (k in 0 until 9) { val u = (t * 0.25f + k / 9f) % 1f; val a = k * 2.4f + t; box(cos(a) * (0.5f + u), u * 9f, sin(a) * (0.5f + u), 0.07f, 0.16f, 0.07f, 0f, if (k % 3 == 0) 0xC8A8FFL else GLOW, 1f) } }
            Plan.ALCHEMY -> { val col = longArrayOf(0x8AE07AL, 0xC89AFFL, 0xFFB070L); smoke(x, y + 11.2f, z, t, 4, col[(t * 0.1f).toInt() % 3], 0.8f); lit { for (k in 0 until 5) { val u = (t * 0.4f + k * 0.2f) % 1f; at(x + sin(k * 3f + t) * 0.7f, y + 11f + u * 3f, z + cos(k * 2f + t) * 0.7f); box(0f, 0f, 0f, 0.1f, 0.1f, 0.1f, 0f, col[k % 3], 1f) } } }
            Plan.REFINERY -> { val p = spot(9.5f, 9.5f); flame(p[0], y + 12f, p[1], t, 1.7f); for (c in floatArrayOf(3f, 6f)) { val q = spot(c, 3f); smoke(q[0], y + (if (c < 4f) 11.4f else 9.4f), q[1], t + c, 3, 0xE8ECF0L, 0.8f) } }
            Plan.FACTORY -> { val p = spot(1.5f, 1.5f); smoke(p[0], y + 10.3f, p[1], t, 6); for (k in 0 until 8) { val u = ((t * 0.12f + k / 8f) % 1f); val q = spot(2f + u * 9f, 3.5f); at(q[0], y + 1.25f, q[1], face); box(0f, 0f, 0f, 0.24f, 0.24f, 0.24f, 0f, longArrayOf(STEEL, BRASS, 0x4AC87AL, RED)[k % 4]) }; for (k in 0..2) { val q = spot(3.5f + k * 3f, 2.6f); at(q[0], y + 3.6f, q[1], face); box(0f, 0f, 0f, 0.18f, 0.5f, 0.18f, 0f, DARK); limb(0f, -0.4f, 0f, 1.1f + sin(t * 2.4f + k) * 0.35f, 0.1f, 0.1f, sin(t * 1.2f + k * 2) * 0.4f, YELLOW) } }
            Plan.GOLEMWORKS -> { val p = spot(4.5f, 3.5f); val s = min(1f, 0.2f + (t * 0.03f) % 1.1f); golem(p[0], y, p[1], face, 0f, false, s); lit { for (k in 0..5) { val a = t * 1.4f + k; at(p[0] + cos(a) * 1.3f, y + 0.5f + k * 0.4f, p[1] + sin(a) * 1.3f); box(0f, 0f, 0f, 0.07f, 0.07f, 0.07f, 0f, GLOW, 1f) } }; val q = spot(4.5f, 10.5f); golem(q[0] + cos(face) * sin(t * 0.2f), y, q[1] + sin(face) * sin(t * 0.2f), face, t * 0.5f, false) }
            Plan.SIGNAL -> lit { val on = (t * 0.8f) % 1f < 0.5f; at(x, y + 24.2f, z, t); box(0f, 0f, 0f, 0.28f, 0.28f, 0.28f, 0f, if (on) 0xFF4A3AL else 0x5A1A14L, 1f); for (k in 0..2) { val u = (t * 0.5f + k / 3f) % 1f; val r = 0.6f + u * 5f; if (u < 0.75f) for (q in 0 until 10) { val a = q * 0.6283f; at(x + cos(a) * r, y + 23f, z + sin(a) * r, -a); box(0f, 0f, 0f, 0.03f, 0.03f, r * 0.28f * (1f - u), 0f, 0xFF9A7AL, 1f) } } }
            Plan.STADIUM -> if (g.day % 5 == 0 && !g.isNight) { val q = java.util.Random(b.x * 31L + g.day); for (k in 0 until 10) { val h = q.nextFloat() * 6f; val lx = 7.5f + sin(t * (0.4f + (k % 4) * 0.1f) + h) * 3.2f; val lz = 6.5f + cos(t * (0.5f + (k % 3) * 0.1f) + h) * 1.8f; val p = spot(lx, lz); at(p[0], y, p[1], t + h); val c = if (k % 2 == 0) RED else 0x3A6EB0L; box(0f, 1f, 0f, 0.16f, 0.32f, 0.22f, 0f, c); box(0f, 1.5f, 0f, 0.15f, 0.15f, 0.15f, 0f, 0xD8A880L); limb(0f, 0.7f, 0.1f, 0.7f, 0.07f, 0.07f, sin(t * 9f + k), DARK); limb(0f, 0.7f, -0.1f, 0.7f, 0.07f, 0.07f, -sin(t * 9f + k), DARK) }; val p = spot(7.5f + sin(t * 0.9f) * 3f, 6.5f + cos(t * 0.7f) * 1.5f); at(p[0], y + 0.2f + abs(sin(t * 3f)) * 1.6f, p[1], t); box(0f, 0f, 0f, 0.18f, 0.18f, 0.18f, 0f, 0xF8F0D8L) }
            Plan.WEATHERSPIRE -> { val c = if (g.weather == Weather.CLEAR) 0xFFFFFFL else 0x9AA4B4L; for (k in 0 until 9) { val a = k * 0.7f + t * 0.12f; val r = 1.2f + (k % 3) * 0.7f; at(x + cos(a) * r, y + 21.3f + (k % 2) * 0.5f + sin(t * 0.5f + k) * 0.12f, z + sin(a) * r, a); val s = 0.8f + (k % 3) * 0.3f; box(0f, 0f, 0f, s, s * 0.55f, s * 0.9f, 0f, c) }; if (g.weather == Weather.STORM && (t * 0.7f) % 1f < 0.08f) lit { beam(x, y + 21f, z, x + 0.8f, y + 19.4f, z + 0.3f, 0.07f, 0xFFFFC0L, 0.07f, 1f) }; for (k in 0 until 4) { val u = (t * 0.3f + k * 0.25f) % 1f; lit { at(x, y + 6f + u * 13f, z, t * 2f); box(0f, 0f, 0f, 0.75f * (1f - u) + 0.1f, 0.04f, 0.75f * (1f - u) + 0.1f, 0f, 0x9AD8F0L, 0.8f) } } }
            Plan.SKYISLE -> { lit { begin(x, y + 4.5f, z, t * 0.4f, 1f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.16f, 4.4f, 0.16f, 0f, 0xBFF6FFL, 0.6f); for (k in 0..3) { val u = (t * 0.2f + k * 0.25f) % 1f; for (q in 0 until 10) { val a = q * 0.6283f; val r = 1f + u * 3.6f; box(cos(a) * r, -4.2f + u * 8f, sin(a) * r, 0.05f, 0.05f, r * 0.3f, 0f, GLOW, 1f) } } }; val p = spot(3.2f, 3.2f); val q = spot(1.2f, 4.5f); for (k in 0 until 7) { val u = (t * 0.45f + k / 7f) % 1f; at(q[0], y + 14.6f - u * u * 14f, q[1], k.toFloat()); if (p[0] > 0 || true) box(0f, 0f, 0f, 0.14f, 0.5f, 0.14f, 0f, 0xBFE8FAL, 0.25f) }; for (k in 0..2) { val a = t * 0.15f + k * 2.1f; at(x + cos(a) * 8.6f, y + 12f + sin(t * 0.4f + k) * 1.2f, z + sin(a) * 8.6f, a); box(0f, 0f, 0f, 0.7f, 0.5f, 0.6f, 0.2f, 0x8A8478L); box(0f, 0.5f, 0f, 0.65f, 0.12f, 0.55f, 0.2f, 0x5A9A4AL) } }
            Plan.ELEVATOR -> { beam(x, y + 12f, z, x, y + 260f, z, 0.12f, 0xD8E0E8L); val on = !b.done || g.works.power >= 0.8f; if (on) for (k in 0..2) { val u = (t * 0.035f + k / 3f) % 1f; val h = if (k % 2 == 0) 12f + u * u * 190f else 12f + (1f - u) * (1f - u) * 190f; at(x, y + h, z, 0f); box(0f, 1.1f, 0f, 1f, 1.1f, 1f, 0f, 0xE8ECF2L); box(0f, 1.3f, 0f, 1.04f, 0.35f, 1.04f, 0f, 0x5AB8E0L, 0.6f); box(0f, 2.3f, 0f, 0.7f, 0.15f, 0.7f, 0f, BRASS); lit { box(0f, -0.1f, 0f, 0.5f, 0.08f, 0.5f, 0f, GLOW, 1f) } } }
            else -> {}
        }
    }
    /** Where a point in a plan ends up, once it's been turned to face the right way. */
    private fun turn(x: Float, z: Float, b: Building): Pair<Float, Float> = when (b.rot and 3) { 0 -> x to z; 1 -> (b.plan.d - z) to x; 2 -> (b.plan.w - x) to (b.plan.d - z); else -> z to (b.plan.w - x) }

    /** Golems have errands, too. */
    private fun stroll(g: Game, camX: Float, camZ: Float, far: Float, t: Float) {
        val l = g.buildings.filter { it.done && it.plan.w > 4 }; if (l.size < 4) return
        for (k in 0 until min(6, g.works.golems)) { val a = l[(k * 7 + g.day) % l.size]; val b = l[(k * 13 + 3 + g.day) % l.size]; if (a === b) continue; val per = 46f + k * 7; val u = (t / per + k * 0.31f) % 1f; val f = if (u < 0.5f) u * 2f else 2f - u * 2f; val dx = b.cx - a.cx; val dz = b.cz - a.cz; val n = sqrt(dx * dx + dz * dz); if (n < 12f) continue; val e = (a.plan.w * 0.5f + 2.2f) / n; val q = e + f * (1f - 2f * e).coerceAtLeast(0f); val x = a.cx + dx * q; val z = a.cz + dz * q; if (g.dist2(x, z, camX, camZ) > far * far * 0.6f || g.dist2(x, z, g.player.x, g.player.z) < 4f) continue
            if (l.any { abs(it.cx - x) < it.plan.footW(it.rot) / 2f + 0.7f && abs(it.cz - z) < it.plan.footD(it.rot) / 2f + 0.7f }) continue; val gx = floor(x).toInt(); val gz = floor(z).toInt(); if (!g.world.ready(gx, gz)) continue; golem(x, g.world.surfaceY(gx, gz) + 1f, z, atan2(dz, dx) + (if (u < 0.5f) 0f else PI.toFloat()), t + k, k % 2 == 0) }
    }
    /** Wagons on the mine roads, and the power line beside them. */
    private fun roads(g: Game, camX: Float, camZ: Float, far: Float, t: Float) {
        for (r in g.roads.all) { if (r.b < 8_000_000_000L || r.b >= 9_000_000_000L || r.laid < 30) continue; val d = g.works.digs.firstOrNull { it.key == r.b } ?: continue; if (!d.mine) continue; val m = r.laid - 4
            for (k in 0 until min(4, 1 + d.stage)) { val u = (t * 3.4f + k * 71f) % (m * 2f); val back = u > m; val s = (if (back) m * 2f - u else u) + 2f; val i = s.toInt().coerceIn(2, r.laid - 3); if (g.dist2(r.x(i).toFloat(), r.z(i).toFloat(), camX, camZ) > far * far) continue; val e = if (back) -1f else 1f; val yaw = atan2((r.z(i + 2) - r.z(i - 2)) * e, (r.x(i + 2) - r.x(i - 2)) * e); val f = s - i; val x = r.x(i) + (r.x(i + 1) - r.x(i)) * f + 0.5f - sin(yaw) * 0.55f; val z = r.z(i) + (r.z(i + 1) - r.z(i)) * f + 0.5f + cos(yaw) * 0.55f; if (g.dist2(x, z, g.player.x, g.player.z) < 5f) continue; val h = (r.h(i - 1) + r.h(i) + r.h(i + 1)) / 3f + 1f; truck(x, h, z, yaw, t, d, back, d.stage) }
            if (d.stage >= 2) { var px = 0f; var py = 0f; var pz = 0f; var had = false; var i = 12; while (i < r.laid - 3) { val dx = (r.x(i + 2) - r.x(i - 2)).toFloat(); val dz = (r.z(i + 2) - r.z(i - 2)).toFloat(); val l = max(0.1f, sqrt(dx * dx + dz * dz)); val x = r.x(i) + 0.5f + dz / l * 3.6f; val z = r.z(i) + 0.5f - dx / l * 3.6f; val near = g.dist2(x, z, camX, camZ) < (far + 10f) * (far + 10f); val y = r.h(i) + 1f
                if (near) { at(x, y, z, atan2(dz, dx)); box(0f, 2.6f, 0f, 0.09f, 3.4f, 0.09f, 0f, 0x5A4430L); box(0f, 5.6f, 0f, 0.06f, 0.06f, 0.95f, 0f, 0x5A4430L); for (q in intArrayOf(-1, 1)) box(0f, 5.76f, 0.8f * q, 0.06f, 0.12f, 0.06f, 0f, 0x9AD8D0L); if (had) beam(px, py + 5.75f, pz, x, y + 5.75f, z, 0.025f, 0x202020L) }; had = near; px = x; py = y; pz = z; i += 22 } } }
    }
    private val hues = java.util.concurrent.ConcurrentHashMap<Int, Long>()
    /** Roughly the color of something, for a heap of it seen from the other side of the road. */
    private fun tint(id: Int): Long = hues.getOrPut(id) { when (id) { B.PLANKS -> 0xB08850L; B.LOG -> 0x7A5230L; B.COBBLE, B.STONE_BRICK -> 0x8C8A86L; B.GLASS, B.SKYGLASS -> 0xA8D8E8L; B.ROOF_TILES -> 0xA04A3AL; I.BREAD -> 0xC08840L; I.IRON, I.STEEL -> 0xA8B0BCL; I.COAL -> 0x2A2A30L; I.CLOTH -> 0xD8D0C0L; I.BRASS_INGOT -> BRASS; I.AETHER -> GLOW; I.STAR_METAL -> 0x7A8AE0L; I.STARFUEL -> 0xFFB050L; I.GLIMMER, B.CRYSTAL -> 0xC8A8FFL; B.MUSHROOM -> 0xC04A6AL; I.COOKED_FISH -> 0x8AB0C8L; I.GAS -> 0xC8E8A0L; B.MARBLE -> 0xE8E8ECL; I.CIRCUIT -> 0x4AC87AL; else -> 0xB8A888L } }
    /** Two wheels, two handles, and whatever they were given. */
    private fun handcart(c: FloatArray, t: Float, load: List<Pair<Int, Int>>) {
        at(c[0], c[1], c[2], c[3]); box(-0.15f, 0.66f, 0f, 0.82f, 0.06f, 0.5f, 0f, WOOD); for (q in intArrayOf(-1, 1)) { box(-0.15f, 0.86f, 0.48f * q, 0.82f, 0.18f, 0.05f, 0f, 0x9C7446L); box(1.05f, 0.76f, 0.3f * q, 0.5f, 0.04f, 0.04f, 0f, 0x6A4A28L); for (k in 0..3) box(-0.2f, 0.45f, 0.58f * q, 0.44f, 0.05f, 0.05f, t * 2.6f * (if (load.isEmpty()) 1f else 0.8f) + k * 0.785f, 0x5A4028L); for (k in 0..7) { val a = t * 2.6f + k * 0.785f; box(-0.2f + cos(a) * 0.42f, 0.45f + sin(a) * 0.42f, 0.58f * q, 0.05f, 0.17f, 0.05f, a, 0x3A2A1AL) } }
        box(-0.95f, 0.86f, 0f, 0.05f, 0.18f, 0.5f, 0f, 0x9C7446L)
        for ((k, g) in load.take(4).withIndex()) { val x = -0.62f + (k % 2) * 0.72f; val z = if (k < 2) -0.22f else 0.22f; val h = 0.16f + min(0.3f, g.second * 0.004f); box(x, 0.74f + h, z, 0.3f, h, 0.19f, 0f, tint(g.first)) }
        if (load.isEmpty()) box(-0.5f, 0.8f, 0.1f, 0.2f, 0.09f, 0.16f, 0f, 0xB8A070L)
    }
    /** The drill of a Gathering Works, going down for whatever this world is made of. */
    private fun drill(g: Game, b: Building, t: Float) {
        val (rx, rz) = turn(4.5f, 3.5f, b); val x = b.x + rx; val z = b.z + rz; val y = b.y.toFloat(); val bob = sin(t * 1.3f) * 0.35f
        for (k in 0 until 5) { val q = 0.62f - k * 0.1f; at(x, y - 0.4f - k * 0.34f + bob, z, t * 5f + k * 0.7f); box(0f, 0f, 0f, q, 0.12f, q * 0.35f, 0f, if (k % 2 == 0) STEEL else BRASS) }
        lit { for (k in 0 until 6) { val u = (t * 0.7f + k / 6f) % 1f; val a = k * 2.1f + t * 0.4f; at(x + cos(a) * (0.5f + u * 1.4f), y - 0.6f + u * 1.9f - u * u * 1.5f, z + sin(a) * (0.5f + u * 1.4f), a); val s = 0.1f * (1f - u * 0.6f); box(0f, 0f, 0f, s, s, s, 0f, tint(g.frontier.lodeOf(g.worlds.planet?.kind ?: return)[0].first), 0.8f) } }
        val (cx, cz) = turn(4.5f, 7f, b); val u = (t * 0.5f) % 1f; at(b.x + cx, y + 2.2f - u * 0.5f, b.z + cz + (u - 0.5f) * 1.2f, 0f); box(0f, 0f, 0f, 0.16f, 0.14f, 0.16f, 0f, tint(g.frontier.lodeOf(g.worlds.planet?.kind ?: return)[0].first), 0.3f)
    }
    private fun truck(x: Float, y: Float, z: Float, yaw: Float, t: Float, d: Dig, full: Boolean, s: Int) {
        at(x, y, z, yaw); if (s < 2) { box(-0.2f, 0.75f, 0f, 0.8f, 0.3f, 0.5f, 0f, WOOD); if (full) box(-0.2f, 1.1f, 0f, 0.68f, 0.16f, 0.4f, 0f, d.ore.color); for (q in intArrayOf(-1, 1)) for (p in intArrayOf(-1, 1)) box(-0.2f + 0.5f * p, 0.38f, 0.56f * q, 0.32f, 0.32f, 0.05f, t * 3f, DARK); return }
        box(0f, 0.55f, 0f, 1.7f, 0.14f, 0.55f, 0f, DARK); box(1.15f, 1.15f, 0f, 0.5f, 0.5f, 0.6f, 0f, if (d.stage >= 4) 0x4A8AB0L else RED); box(1.5f, 1.35f, 0f, 0.17f, 0.24f, 0.5f, 0f, 0xBFE6F2L, 0.3f); if (d.ore == Ore.OIL || d.ore == Ore.GAS) { box(-0.5f, 1.2f, 0f, 1.1f, 0.5f, 0.42f, 0f, 0xD8DCE2L); box(-0.5f, 1.2f, 0f, 1.1f, 0.36f, 0.56f, 0f, 0xD8DCE2L) } else { box(-0.5f, 1.05f, 0f, 1.05f, 0.36f, 0.62f, 0f, STEEL); if (full) box(-0.5f, 1.5f, 0f, 0.9f, 0.2f, 0.5f, 0f, d.ore.color) }
        for (q in intArrayOf(-1, 1)) for (p in floatArrayOf(-1.1f, -0.3f, 1.1f)) box(p, 0.36f, 0.56f * q, 0.28f, 0.28f, 0.12f, t * 4f, 0x1E1E22L); if (light < 0.6f) lit { for (q in intArrayOf(-1, 1)) box(1.72f, 0.85f, 0.38f * q, 0.03f, 0.09f, 0.09f, 0f, 0xFFF0B0L, 1f) }
    }
}
