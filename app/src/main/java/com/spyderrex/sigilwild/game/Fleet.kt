package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.game.Models.begin
import com.spyderrex.sigilwild.game.Models.box
import com.spyderrex.sigilwild.game.Models.fly
import com.spyderrex.sigilwild.game.Models.light
import com.spyderrex.sigilwild.game.Models.limb
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What moves over, between and under your towns: skimmers, trains and their guideways, and the light in the Waygates. */
object Fleet {
    private fun now() = (System.nanoTime() / 1_000_000L % 10_000_000L) / 1000f
    private inline fun lit(f: () -> Unit) { val l = light; light = 1f; f(); light = l }
    private const val AETHER = 0x6AE8FFL
    private val paints = longArrayOf(0x3F6F9CL, 0xB8483AL, 0x4E8A5AL, 0xC89A38L, 0x7A5AA0L, 0xD8D2C4L)
    /** The paint on your own skimmer. */
    private fun coat(g: Game) = longArrayOf(0x2F6E9CL, 0xB03A2EL, 0x4E8A4AL, 0xD8A030L, 0x6A4A9AL, 0xE4DECEL, 0x1E2434L, 0xD87A98L)[g.stat("skim_paint").coerceIn(0, 7)]
    private fun day(g: Game) = 0.28f + 0.8f * g.daylight

    fun draw(g: Game, camX: Float, camZ: Float, far: Float) {
        if (g.rail.tunnel) { under(g); return }
        val k = g.skim
        if (k.built) { val dx = k.x - camX; val dz = k.z - camZ; if (dx * dx + dz * dz < (far + 6f) * (far + 6f)) { val up = sin(k.bob * 2.2f) * 0.05f + (if (k.flying) 0f else 0.02f); fly(k.x, k.y + up, k.z, k.yaw, 0f, k.bank, max(0.4f, Models.lightAt(g, k.x, min(94f, k.y + 1f), k.z)), 1f); skimmer(coat(g), k.speed)
            if (g.riders.sidecar && k.flying) sidecar(coat(g)) } }
        for (q in g.riders.wings) { if (g.dist2(q.x, q.z, camX, camZ) > (far + 6f) * (far + 6f)) continue; fly(q.x, q.y + sin(q.bob * 2.2f) * 0.05f, q.z, q.yaw, 0f, q.bank, max(0.4f, Models.lightAt(g, q.x, min(94f, q.y + 1f), q.z)), 1f); skimmer(paints[q.paint % paints.size], q.speed) }
        for (q in g.riders.tows) { fly(q.x, q.y - 0.18f + sin(q.bob * 2f) * 0.03f, q.z, q.yaw, 0f, sin(q.bob * 1.3f) * 0.04f, Models.lightAt(g, q.x, q.y + 0.5f, q.z), 1f); Models.boat() }
        g.love.cradle()?.let { c -> if (g.dist2(c[0], c[2], camX, camZ) < 40f * 40f) { val t = now(); begin(c[0], c[1], c[2], 0.4f, max(0.35f, Models.lightAt(g, c[0], c[1] + 0.5f, c[2])), 0f, sin(t * 1.3f) * 0.07f, 1f); val wood = 0x8A5E34L
            box(0f, 0.2f, 0f, 0.42f, 0.05f, 0.24f, 0f, wood); for (q in intArrayOf(-1, 1)) { box(0f, 0.36f, 0.24f * q, 0.42f, 0.13f, 0.03f, 0f, wood); box(0.42f * q, 0.4f, 0f, 0.03f, 0.2f, 0.24f, 0f, 0x6E4826L); box(0.3f * q, 0.07f, 0f, 0.05f, 0.05f, 0.32f, 0f, 0x6E4826L) }
            box(-0.05f, 0.33f, 0f, 0.33f, 0.07f, 0.19f, 0f, 0xE8DCC0L); if (c[3] > 0f) { box(-0.08f, 0.42f, 0f, 0.24f, 0.06f, 0.15f, 0f, 0xF2B4CCL); box(0.24f, 0.46f, 0f, 0.09f, 0.08f, 0.09f, 0f, 0xD8A880L); box(0.2f, 0.52f, 0f, 0.08f, 0.04f, 0.08f, 0f, 0x4A3020L) } else lit { for (k in 0 until 6) box(-0.25f + k * 0.1f, 0.43f, sin(k * 1.9f) * 0.05f, 0.05f, 0.02f, 0.02f, k * 0.7f, if (k % 2 == 0) 0xFFE8B0L else 0xFF9AB8L, 0.9f) } } }
        gates(g, camX, camZ, far); if (g.worlds.away) return
        Rigs.draw(g, camX, camZ, far)
        carts(g, camX, camZ, far); traffic(g, camX, camZ, far); for (t in g.rail.lines) track(g, t, camX, camZ, far)
        if (g.rail.riding) for (c in 0..2) { val p = g.rail.car(c); fly(p[0], p[1], p[2], p[3], p[4], 0f, day(g), 1f); car(g, c, 0x2F6E9CL) }
    }

    /** Long, low, and pleased with itself. */
    fun skimmer(paint: Long, speed: Float, small: Boolean = false) {
        val brass = 0xC89A38L; val dark = 0x2A3038L; val t = now()
        box(0f, 0.12f, 0f, 1.15f, 0.07f, 0.36f, 0f, paint); box(1.42f, 0.2f, 0f, 0.38f, 0.05f, 0.24f, 0.22f, paint); box(0f, 0.2f, 0f, 0.85f, 0.03f, 0.26f, 0f, dark)
        for (s in intArrayOf(-1, 1)) { box(-0.35f, 0.12f, 0.58f * s, 0.62f, 0.1f, 0.1f, 0f, brass); box(-0.1f, 0.12f, 0.46f * s, 0.1f, 0.03f, 0.1f, 0f, dark) }
        box(-1.2f, 0.42f, 0f, 0.26f, 0.3f, 0.035f, -0.45f, paint)
        // a long saddle, with room for two
        box(-0.32f, 0.38f, 0f, 0.6f, 0.17f, 0.12f, 0f, paint); box(-0.3f, 0.57f, 0f, 0.62f, 0.05f, 0.16f, 0f, 0x4A2E22L); box(-0.93f, 0.66f, 0f, 0.05f, 0.09f, 0.15f, -0.3f, 0x4A2E22L)
        if (!small) { box(0.62f, 0.62f, 0f, 0.035f, 0.44f, 0.035f, 0.18f, dark); box(0.55f, 1.04f, 0f, 0.035f, 0.035f, 0.34f, 0f, brass); box(0.98f, 0.62f, 0f, 0.025f, 0.32f, 0.27f, 0.5f, 0xBFE6F2L, 0.25f) }
        lit { val p = 0.8f + sin(t * 9f) * 0.12f + min(0.2f, speed * 0.01f); box(0f, 0.02f, 0f, 0.95f, 0.025f, 0.22f, 0f, AETHER, p); for (s in intArrayOf(-1, 1)) box(-1.02f, 0.12f, 0.58f * s, 0.06f + min(0.5f, speed * 0.018f), 0.07f, 0.07f, 0f, AETHER, 1f); box(1.72f, 0.22f, 0f, 0.05f, 0.05f, 0.12f, 0f, 0xFFE8B0L, 1f) }
    }
    /** For a hound with opinions about the wind. */
    private fun sidecar(paint: Long) {
        box(-0.2f, 0.12f, 0.98f, 0.62f, 0.07f, 0.28f, 0f, paint); for (s in intArrayOf(-1, 1)) box(-0.2f, 0.27f, 0.98f + 0.27f * s, 0.62f, 0.11f, 0.03f, 0f, paint); box(-0.84f, 0.3f, 0.98f, 0.04f, 0.16f, 0.28f, 0f, paint)
        box(0.5f, 0.24f, 0.98f, 0.18f, 0.1f, 0.22f, 0.3f, paint); box(-0.2f, 0.4f, 1.26f, 0.62f, 0.02f, 0.04f, 0f, 0xC89A38L); for (x in floatArrayOf(-0.6f, 0.2f)) box(x, 0.16f, 0.6f, 0.05f, 0.03f, 0.2f, 0f, 0x2A3038L)
        lit { box(-0.2f, 0.03f, 0.98f, 0.5f, 0.02f, 0.16f, 0f, AETHER, 0.8f) }
    }
    private fun rider(coat: Long, hair: Long) { limb(0.05f, 0.62f, 0.1f, 0.42f, 0.08f, 0.08f, 0.1f, 0x3A3A44L); limb(-0.05f, 0.62f, -0.1f, 0.42f, 0.08f, 0.08f, -0.1f, 0x3A3A44L); box(0.02f, 0.88f, 0f, 0.13f, 0.28f, 0.19f, -0.12f, coat); limb(0.1f, 1.08f, 0.22f, 0.46f, 0.055f, 0.055f, 1.1f, coat); limb(0.1f, 1.08f, -0.22f, 0.46f, 0.055f, 0.055f, 1.1f, coat); box(0.08f, 1.32f, 0f, 0.14f, 0.15f, 0.14f, 0f, 0xD8A880L); box(0.03f, 1.42f, 0f, 0.16f, 0.09f, 0.16f, 0f, hair); box(-0.32f, 1.1f, 0f, 0.26f, 0.03f, 0.07f, 0.25f, 0xC8503AL) }

    /** The townspeople have built their own by now. Some circle for the joy of it, and some have somewhere to be. */
    private fun traffic(g: Game, camX: Float, camZ: Float, far: Float) {
        if (g.deep.active || g.underground) return
        fun town(x: Float, y: Int, z: Float, level: Int, pop: Int, key: Long, to: FloatArray?) {
            if (level < 3 || g.dist2(x, z, camX, camZ) > 230f * 230f) return
            val n = min(6, level - 1 + pop / 14); val seed = (key * 0x9E3779B97F4A7C15uL.toLong() ushr 40).toInt(); val t = now(); val quiet = g.isNight
            for (k in 0 until n) { if (quiet && k > 1 || g.weatherAmt > 0.6f && k > 2) continue
                val h = (seed + k * 7919) and 0xFFFF; val out = k % 3 == 1; val per = if (out) 26f + h % 9 else 30f + h % 17
                fun at(q: Float): FloatArray { val u = (q / per + (h % 100) / 100f) % 1f
                    return if (out) { val a = if (to != null && k % 2 == 1) atan2(to[1] - z, to[0] - x) else (h % 628) / 100f; val d = (u * 2f - 1f) * 170f; val side = 9f + k * 4f; floatArrayOf(x + cos(a) * d - sin(a) * side, 17f + k * 2.5f + sin(q * 0.5f + k), z + sin(a) * d + cos(a) * side) }
                    else { val a = u * 2f * PI.toFloat() * (if (k % 2 == 0) 1f else -1f); val r = 17f + k * 8f + sin(a * 2f + k) * 5f; floatArrayOf(x + cos(a) * r, 15f + k * 3f + sin(q * 0.7f + k * 2f) * 1.6f, z + sin(a) * r * 0.8f) } }
                val p = at(t); if (g.dist2(p[0], p[2], camX, camZ) > (far + 4f) * (far + 4f)) continue; val f = at(t + 0.25f); val b = at(t - 0.25f)
                val yaw = atan2(f[2] - p[2], f[0] - p[0]); var turn = yaw - atan2(p[2] - b[2], p[0] - b[0]); while (turn > PI) turn -= (2 * PI).toFloat(); while (turn < -PI) turn += (2 * PI).toFloat()
                val yy = max(y + p[1], g.world.surfaceY(floor(p[0]).toInt(), floor(p[2]).toInt()) + 9f + k)
                fly(p[0], yy, p[2], yaw, 0f, (turn * 1.6f).coerceIn(-0.5f, 0.5f), day(g), 1f); skimmer(paints[(h / 3) % paints.size], 10f, true); rider(paints[(h / 7) % paints.size], longArrayOf(0x3A2A1EL, 0x8A5A2AL, 0xC8A060L, 0x222222L)[(h / 11) % 4]) }
        }
        val o = g.towns.others; val hx = g.homeX + 0.5f; val hz = g.homeZ + 0.5f
        if (g.hasHome) town(hx, g.homeY, hz, Settlement.level(g), g.npcs.size, Game.pack(g.homeX, g.homeY, g.homeZ), o.minByOrNull { g.dist2(it.cx, it.cz, hx, hz) }?.let { floatArrayOf(it.cx, it.cz) })
        for (t in o) town(t.cx, t.y, t.cz, t.level, t.pop, t.key, if (g.hasHome) floatArrayOf(hx, hz) else null)
    }

    // ------------------------------------------------------------------ the roads, and the small suns
    /** Carriages with nothing pulling them, back and forth along every finished road. */
    private fun carts(g: Game, camX: Float, camZ: Float, far: Float) {
        if (g.underground || g.deep.active) return; val t = now()
        for (r in g.roads.all) { if (r.street || !r.done || r.n < 40) continue; val n = min(7, r.n / 90 + 1)
            for (k in 0 until n) { val back = k % 2 == 1; val u = ((t * 4.6f + k * (r.n - 8f) / n * 1.0f + k * 37f) % (r.n - 8f)); val s = 4f + (if (back) r.n - 8f - u else u); val i = s.toInt().coerceIn(1, r.n - 3); if (g.dist2(r.x(i).toFloat(), r.z(i).toFloat(), camX, camZ) > far * far) continue
                val q = s - i; fun at(o: Float): FloatArray { val v = (s + o).coerceIn(0f, r.n - 1.01f); val j = v.toInt(); val w = v - j; return floatArrayOf(r.x(j) + (r.x(j + 1) - r.x(j)) * w, r.z(j) + (r.z(j + 1) - r.z(j)) * w, r.h(j) + (r.h(j + 1) - r.h(j)) * w) }
                val a = at(-3f); val b = at(3f); val p = at(0f); val dir = if (back) -1f else 1f; val yaw = atan2((b[1] - a[1]) * dir, (b[0] - a[0]) * dir); val y = (a[2] + b[2] + p[2]) / 3f + 1f
                // each keeps to its own side
                val x = p[0] + 0.5f - sin(yaw) * 1.05f; val z = p[1] + 0.5f + cos(yaw) * 1.05f; val near = g.dist2(x, z, g.player.x, g.player.z) < 5f && kotlin.math.abs(g.player.y - y) < 2f || g.dist2(x, z, g.camPos[0], g.camPos[2]) < 6f && kotlin.math.abs(g.camPos[1] - y) < 3f; if (near) continue
                fly(x, y + 0.12f + sin(t * 3f + k) * 0.03f, z, yaw, atan2((b[2] - a[2]) * dir, 6f), 0f, max(0.35f, Models.lightAt(g, x, y + 1f, z)), 1f); cart(paints[(k * 5 + r.n) % paints.size], k % 3, g.daylight < 0.45f) } }
        fun engine(b: Building) { if (b.plan != Plan.REACTOR || !b.done || g.dist2(b.cx, b.cz, camX, camZ) > (far + 6f) * (far + 6f)) return
            for (k in 0..2) { val tilt = 0.5f + k * 1.05f + t * (0.5f + k * 0.17f); begin(b.cx, b.y + 3.9f, b.cz, k * 1.05f + t * 0.3f, 1f, 0f, tilt, 1f); val rad = 2.1f + k * 0.55f; for (q in 0 until 18) { val a = q * 0.349f; box(cos(a) * rad, 0f, sin(a) * rad, 0.09f, 0.07f, rad * 0.19f, 0f, 0xD8A840L, 0.45f) } }
            begin(b.cx, b.y + 3.9f, b.cz, t * 0.7f, 1f, 0f, t * 0.4f, 1f); val z = 0.86f + sin(t * 2.2f) * 0.05f; box(0f, 0f, 0f, z, z, z, 0f, 0xFFE8A0L, 1f); box(0f, 0f, 0f, z * 0.92f, z * 0.92f, z * 0.92f, 0.785f, 0xFFD070L, 1f); box(0f, 0f, 0f, z * 1.18f, z * 0.42f, z * 0.42f, 0.4f, 0xFFF6D8L, 1f)
            begin(b.cx, b.y.toFloat(), b.cz, 0f, 1f, 0f, 0f, 1f); for (q in 0 until 10) { val u = (t * 0.35f + q * 0.1f) % 1f; val a = q * 2.1f; box(cos(a) * (0.6f + u), u * 7f, sin(a) * (0.6f + u), 0.05f, 0.09f, 0.05f, 0f, AETHER, 1f) } }
        for (b in g.buildings) arms(g, b, camX, camZ, far); for (o in g.towns.others) if (g.dist2(o.cx, o.cz, camX, camZ) < 260f * 260f) for (b in o.buildings) arms(g, b, camX, camZ, far)
        for (b in g.buildings) if (b.plan == Plan.REACTOR) engine(b); for (o in g.towns.others) if (g.dist2(o.cx, o.cz, camX, camZ) < 220f * 220f) for (b in o.buildings) if (b.plan == Plan.REACTOR) engine(b)
    }
    /** Guns, and fighters asleep in their hangar, and the rings around a shield. */
    private fun arms(g: Game, b: Building, camX: Float, camZ: Float, far: Float) {
        if (b.plan != Plan.TURRET && b.plan != Plan.HANGAR && b.plan != Plan.SHIELDSPIRE || !b.done || g.dist2(b.cx, b.cz, camX, camZ) > far * far) return; val t = now()
        when (b.plan) {
            Plan.TURRET -> { val a = g.stars.aimOf(b); val k = a[2]; fly(b.cx, b.y + 6.55f, b.cz, a[0], a[1], 0f, max(0.4f, Models.lightAt(g, b.cx, b.y + 6.5f, b.cz)), 1f); box(0f, 0f, 0f, 0.55f, 0.36f, 0.42f, 0f, 0xD0A048L); box(-0.5f, 0.05f, 0f, 0.2f, 0.26f, 0.3f, 0f, 0x4A5468L); for (s in intArrayOf(-1, 1)) { box(0.95f - k * 0.25f, 0.02f, 0.18f * s, 0.6f, 0.08f, 0.08f, 0f, 0x3A3E4AL); box(1.5f - k * 0.25f, 0.02f, 0.18f * s, 0.08f, 0.11f, 0.11f, 0f, 0xD0A048L) }
                lit { box(0.56f, 0.2f, 0f, 0.03f, 0.08f, 0.13f, 0f, if (k > 0f || a[3] > 0f) 0xFF7A5AL else 0x7AE8FFL, 1f); if (k > 0.5f) box(1.75f, 0.02f, 0f, 0.2f, 0.14f, 0.3f, t * 20f, 0xFFF0B0L, 1f) }; begin(b.cx, b.y + 6.05f, b.cz, 0f, 0.8f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.3f, 0.2f, 0.3f, 0f, 0x6A5A3AL) }
            Plan.HANGAR -> { val gone = g.space.active; if (!gone) for (s in intArrayOf(-1, 1)) { val out = b.rot and 3; val fx = intArrayOf(0, -1, 0, 1)[out]; val fz = intArrayOf(1, 0, -1, 0)[out]; val x = b.cx + (if (fx == 0) s * 2.7f else fx * 0.6f); val z = b.cz + (if (fz == 0) s * 2.7f else fz * 0.6f); fly(x, b.y + 0.85f, z, atan2(fz.toFloat(), fx.toFloat()), 0f, 0f, 0.95f, 0.9f); Strange.fighter(0x5AA8E8L, false, t) } }
            else -> { for (k in 0..2) { val y = b.y + 4.4f + k * 3.2f; val r = 1.9f - k * 0.35f; val a0 = t * (0.5f + k * 0.2f) * (if (k % 2 == 0) 1f else -1f); begin(b.cx, y + sin(t * 1.1f + k) * 0.12f, b.cz, a0, 1f, 0f, sin(t * 0.7f + k) * 0.12f, 1f); for (q in 0 until 12) { val a = q * 0.5236f; box(cos(a) * r, 0f, sin(a) * r, 0.1f, 0.05f, r * 0.24f, 0f, if (q % 3 == 0) 0xFFFFFFL else 0x7AE8FFL, 1f) } } }
        }
    }
    private fun cart(paint: Long, kind: Int, night: Boolean) {
        val brass = 0xC89A38L; val wood = 0x7A5230L; val dark = 0x2A3038L
        box(0f, 0.42f, 0f, 1.15f, 0.08f, 0.55f, 0f, wood); for (sx in floatArrayOf(-0.75f, 0.75f)) for (sz in floatArrayOf(-0.6f, 0.6f)) { box(sx, 0.32f, sz, 0.32f, 0.32f, 0.06f, 0f, dark); box(sx, 0.32f, sz, 0.23f, 0.23f, 0.07f, 0.785f, brass) }
        when (kind) { 0 -> { box(-0.1f, 0.95f, 0f, 0.95f, 0.46f, 0.5f, 0f, paint); box(-0.1f, 1.45f, 0f, 1.05f, 0.06f, 0.58f, 0f, brass); for (s in intArrayOf(-1, 1)) box(-0.1f, 1.08f, 0.505f * s, 0.6f, 0.2f, 0.02f, 0f, if (night) 0xFFE2A8L else 0x24384AL, if (night) 0.95f else 0.1f) }
            1 -> { box(-0.2f, 0.62f, 0f, 0.9f, 0.14f, 0.5f, 0f, wood); box(-0.5f, 0.92f, 0.1f, 0.3f, 0.2f, 0.3f, 0f, 0xC8A868L); box(0.15f, 0.88f, -0.12f, 0.26f, 0.16f, 0.28f, 0f, paint); box(-0.2f, 1.18f, 0f, 0.24f, 0.13f, 0.24f, 0.3f, 0x8A6A44L) }
            else -> { box(-0.2f, 0.7f, 0f, 0.95f, 0.22f, 0.52f, 0f, wood); for (k in 0..4) box(-0.8f + k * 0.3f, 1.0f, (k % 2) * 0.2f - 0.1f, 0.16f, 0.14f, 0.2f, k * 0.4f, longArrayOf(0xB83A2AL, 0x6A9A3AL, 0xE0A030L)[k % 3]) } }
        lit { box(1.18f, 0.62f, 0.32f, 0.05f, 0.07f, 0.07f, 0f, 0xFFF0B8L, 1f); box(1.18f, 0.62f, -0.32f, 0.05f, 0.07f, 0.07f, 0f, 0xFFF0B8L, 1f); box(0f, 0.16f, 0f, 0.9f, 0.025f, 0.3f, 0f, AETHER, 0.8f) }
    }

    // ------------------------------------------------------------------ gates
    private var gatesAt = 0L; private var gatesOf: Game? = null; private val gateHere = ArrayList<Building>(); private val gateThere = ArrayList<Building>(); private var openHere = false; private var openThere = false
    private fun gates(g: Game, camX: Float, camZ: Float, far: Float) {
        fun one(b: Building, open: Boolean) {
            val great = b.plan == Plan.STARGATE; if (b.plan != Plan.WAYGATE && !great || !b.done || g.dist2(b.cx, b.cz, camX, camZ) > far * far) return
            val t = now(); begin(b.cx, b.y + (if (great) 4.3f else 2.35f), b.cz, if (b.rot and 1 == 0) 0f else 1.5708f, 1f, 0f, 0f, if (great) 2.25f else 1f); val c = if (open) AETHER else 0x5A6A8AL; val v = if (open) 0xC8A8FFL else 0x4A5068L
            // seen from inside the light there'd be nothing else to see
            val even = b.rot and 1 == 0; val sc = if (great) 2.25f else 1f; val cn = if (even) g.camPos[2] - b.cz else g.camPos[0] - b.cx; val cu = if (even) g.camPos[0] - b.cx else g.camPos[2] - b.cz; val pn = if (even) g.player.z - b.cz else g.player.x - b.cx
            val inside = kotlin.math.abs(cu) < 1.9f * sc && kotlin.math.abs(g.camPos[1] - b.y - 2.35f * sc) < 2.6f * sc && (kotlin.math.abs(cn) < 0.9f || cn * pn < 0f && kotlin.math.abs(pn) < 9f)
            if (!inside) box(0f, 0f, 0f, 0.92f, 1.75f, 0.03f, 0f, if (open) 0x1E5A9AL else 0x1A2434L, 0.55f); if (!inside) box(0f, 0f, 0f, 1.3f, 1.3f, 0.028f, 0f, if (open) 0x1E5A9AL else 0x1A2434L, 0.55f)
            if (open && !inside) for (k in 0 until 4) { val q = 0.8f - k * 0.19f + sin(t * 1.7f + k) * 0.035f; box(0f, 0f, 0f, 1.12f * q, 1.6f * q, 0.036f + k * 0.007f, 0f, longArrayOf(0x2A72B8L, 0x3E90D0L, 0x5CB4E6L, 0x9ADCF6L)[k], 0.6f + k * 0.1f); box(0f, 0f, 0f, 1.45f * q, 1.12f * q, 0.035f + k * 0.007f, 0f, longArrayOf(0x2A72B8L, 0x3E90D0L, 0x5CB4E6L, 0x9ADCF6L)[k], 0.6f + k * 0.1f) }
            for (k in 0 until 14) { val a = k * 0.4488f + t * 0.5f; box(cos(a) * 1.42f, sin(a) * 1.95f, 0f, 0.1f, 0.1f, 0.07f, a, if (k % 2 == 0) c else v, 1f) }
            for (k in 0 until 15) { val u = ((t * 0.22f + k / 15f) % 1f); val r = 1f - u; val a = k * 2.4f + u * 5f; box(cos(a) * 1.3f * r, sin(a) * 1.8f * r, 0f, 0.05f + 0.13f * r, 0.03f + 0.05f * r, 0.05f, a + 1.57f, if (k % 3 == 0) v else 0xE8FCFFL, 1f) }
        }
        // which buildings have a gate in them is looked up now and then, and never for every picture: there can be thousands to look through
        val ms = System.currentTimeMillis(); if (ms - gatesAt > 1000L || ms < gatesAt || gatesOf !== g) { gatesAt = ms; gatesOf = g; gateHere.clear(); gateThere.clear(); var towns = 0; var home = false
            for (b in g.buildings) if (b.plan == Plan.WAYGATE || b.plan == Plan.STARGATE) { gateHere += b; if (b.done && b.plan == Plan.WAYGATE) home = true }
            for (t in g.towns.others) { var has = false; for (b in t.buildings) if (b.plan == Plan.WAYGATE || b.plan == Plan.STARGATE) { gateThere += b; if (b.done && b.plan == Plan.WAYGATE) has = true }; if (has) towns++ }
            openHere = towns > 0 || g.stars.gated; openThere = home || towns > 1 }
        if (g.stars.ringHere) { val r = g.stars.ring(); one(Building(Plan.WAYGATE, r[0], r[1], r[2], 0), true) }
        for (b in gateHere) one(b, openHere); for (b in gateThere) one(b, openThere)
    }

    // ------------------------------------------------------------------ the high line
    private fun track(g: Game, t: Guideway, camX: Float, camZ: Float, far0: Float) {
        val far = far0 + 8f; val rx = camX - t.a.x; val rz = camZ - t.a.z; val along = rx * t.ux + rz * t.uz; val off = rx * -t.uz + rz * t.ux
        val hull = 0xB8C2CCL; val dl = day(g)
        if (kotlin.math.abs(off) < far) { val half = sqrt(far * far - off * off); val s0 = max(0f, along - half); val s1 = min(t.len, along + half)
            var i = (s0 / 4f).toInt()
            while (i * 4f < s1) { val s = min(t.len, i * 4f + 2f); val y = t.y(s); val sl = t.slope(s); fly(t.x(s), y - 0.42f, t.z(s), t.yaw, sl, 0f, dl, 1f); val hl = 2.08f / cos(sl)
                box(0f, -0.14f, 0f, hl, 0.13f, 0.34f, 0f, hull); lit { for (q in intArrayOf(-1, 1)) box(0f, 0.03f, 0.3f * q, hl, 0.035f, 0.05f, 0f, AETHER, 0.9f) }
                if (i % 5 == 2) { val h = y - 0.6f - t.ground(s); if (h > 1f) { begin(t.x(s), y - 0.6f, t.z(s), t.yaw, dl, 0f, 0f, 1f); box(0f, -h / 2f - 0.5f, 0f, 0.26f, h / 2f + 0.5f, 0.2f, 0f, 0x8A96A2L); box(0f, -0.2f, 0f, 0.4f, 0.2f, 0.55f, 0f, 0xC89A38L) } }
                if (i % 9 == 4 && g.dist2(t.x(s), t.z(s), g.camPos[0], g.camPos[2]) > 64f) { fly(t.x(s), y + 0.7f, t.z(s), t.yaw, 0f, 0f, 1f, 1f); for (q in 0 until 10) { val a = q * 0.6283f; box(0f, cos(a) * 2.7f, sin(a) * 2.7f, 0.08f, 0.09f + kotlin.math.abs(sin(a)) * 0.46f, 0.09f + kotlin.math.abs(cos(a)) * 0.46f, 0f, if (q % 2 == 0) 0xB8C2CCL else AETHER, if (q % 2 == 0) 0.25f else 1f) } }
                i++ } }
        // the regular service
        val run = t.len / Guideway.CRUISE + 3f; val per = 2f * (run + Guideway.WAIT); val u = (now() + (t.a.key and 63L)) % per; val back = u > run + Guideway.WAIT; val w = if (back) u - run - Guideway.WAIT else u
        val f = (w / run).coerceIn(0f, 1f); val e = f * f * (3 - 2 * f) * 0.35f + f * 0.65f; val head = if (back) t.len * (1f - e) else t.len * e
        if (!(g.rail.riding && !g.rail.tunnel)) for (c in 0..2) { val s = (head + (if (back) 1 else -1) * c * 4.3f); if (s < -2f || s > t.len + 2f) continue; val x = t.x(s); val z = t.z(s); if (g.dist2(x, z, camX, camZ) > far * far) continue
            fly(x, t.y(s.coerceIn(0f, t.len)), z, if (back) t.yaw + PI.toFloat() else t.yaw, t.slope(s.coerceIn(0f, t.len)) * (if (back) -1f else 1f), 0f, dl, 1f); car(g, c, paints[((t.a.key xor t.b.key) and 0x7FFFL).toInt() % paints.size]) }
    }
    /** One car of a train; the first has the nose. */
    fun car(g: Game?, k: Int, paint: Long) {
        val white = 0xEEF2F4L; val glass = 0x24384AL; val night = g == null || g.daylight < 0.45f
        box(0f, 0.55f, 0f, 2.0f, 0.42f, 0.72f, 0f, white); box(0f, 1.05f, 0f, 1.9f, 0.14f, 0.58f, 0f, white); box(0f, 0.3f, 0f, 2.02f, 0.09f, 0.75f, 0f, paint); box(-2.1f, 0.6f, 0f, 0.14f, 0.3f, 0.5f, 0f, 0x3A424AL)
        val win = { for (s in intArrayOf(-1, 1)) box(0f, 0.72f, 0.715f * s, 1.65f, 0.13f, 0.02f, 0f, if (night) 0xFFE2A8L else glass, if (night) 0.95f else 0.15f) }; if (night) lit(win) else win()
        if (k == 0) { box(2.25f, 0.5f, 0f, 0.45f, 0.34f, 0.6f, 0f, white); box(2.72f, 0.4f, 0f, 0.3f, 0.2f, 0.42f, 0f, white); box(2.2f, 0.86f, 0f, 0.36f, 0.12f, 0.5f, -0.35f, glass, 0.15f); lit { box(3.0f, 0.36f, 0f, 0.05f, 0.05f, 0.3f, 0f, 0xFFF4D0L, 1f) } }
        lit { box(0f, 0.08f, 0f, 1.8f, 0.03f, 0.26f, 0f, AETHER, 0.9f) }
    }

    // ------------------------------------------------------------------ the low line
    /** The tunnel: rings of lamplight, and for a while in the middle, something nobody dug. */
    private fun under(g: Game) {
        val r = g.rail; val p = g.player; val yaw = r.yaw; val px = p.x; val py = p.y; val pz = p.z; val c = cos(yaw); val s = sin(yaw); val run = (r.time * 24f) % 1000f; val T = r.time
        val open = ((T - 3.6f) / 0.9f).coerceIn(0f, 1f) * ((8.4f - T) / 0.9f).coerceIn(0f, 1f)
        for (k in 0..2) { begin(px - c * k * 4.3f, py, pz - s * k * 4.3f, yaw, 0.55f, 0f, sin(T * 3f + k) * 0.012f, 1f); car(null, k, 0x7A5AA0L) }
        val stone = 0x5A5F6CL
        // the bed of the track
        begin(px, py, pz, yaw, 0.4f, 0f, 0f, 1f); box(20f, -0.75f, 0f, 40f, 0.16f, 1.9f, 0f, 0x3A3E48L); lit { for (q in intArrayOf(-1, 1)) box(20f, -0.5f, 0.36f * q, 40f, 0.03f, 0.05f, 0f, AETHER, 0.8f) }
        if (open < 1f) for (k in 0 until 10) { if (open > 0f && k % 2 == 0) continue; val a = k * 0.6283f; begin(px, py + 1.1f, pz, yaw, 0.32f, 0f, a, 1f); box(20f, -3.7f - open * 6f, 0f, 42f, 0.14f, 1.24f, 0f, stone) }
        for (i in -2..13) { val x = i * 4f - run % 4f; val n = (i + (run / 4f).toInt()); if (open < 0.9f) { begin(px + c * x, py + 1.1f, pz + s * x, yaw, 0.5f, 0f, 0f, 1f); for (k in 0 until 12) { val a = k * 0.5236f; box(0f, cos(a) * 3.45f, sin(a) * 3.45f, 0.16f, 0.14f + kotlin.math.abs(sin(a)) * 0.8f, 0.14f + kotlin.math.abs(cos(a)) * 0.8f, 0f, 0x7A7F8CL) } }
            if (n % 2 == 0) { begin(px + c * x, py + 1.1f, pz + s * x, yaw, 1f, 0f, 0f, 1f); for (q in intArrayOf(-1, 1)) box(0f, 1.6f, 2.75f * q, 0.3f, 0.1f, 0.1f, 0f, if (n % 6 == 0) AETHER else 0xFFD890L, 1f) } }
        if (open > 0f) { // a cavern: a lake that glows, and crystals as tall as houses
            begin(px, py - 4f - (1f - open) * 6f, pz, yaw, 1f, 0f, 0f, 1f); box(30f, 0f, 0f, 70f, 0.05f, 46f, 0f, 0x174A6EL, 0.5f)
            for (i in -3..15) { val n = i + (run / 5f).toInt(); val x = i * 5f - run % 5f; for (q in intArrayOf(-1, 1)) { val h = ((n * 7919 + q * 104729) * 31) and 0xFFFF; val z = q * (6f + h % 17); val tall = 1.6f + (h / 17) % 7; val w = 0.35f + (h % 5) * 0.13f; val col = longArrayOf(0x7AE8FFL, 0xC8A8FFL, 0xFF9AD0L, 0x9AF0C0L)[(h / 7) % 4]
                begin(px + c * x - s * z, py - 4.2f - (1f - open) * 8f, pz + s * x + c * z, h * 0.01f, 1f, 0f, ((h % 9) - 4) * 0.06f, 1f); box(0f, tall * 0.8f, 0f, w, tall * 0.8f, w, 0f, col, 0.45f); box(w * 1.4f, tall * 0.4f, w, w * 0.6f, tall * 0.4f, w * 0.6f, 0.2f, col, 0.35f)
                if (h % 3 == 0) { begin(px + c * x - s * z * 1.3f, py + 10f, pz + s * x + c * z * 1.3f, 0f, 1f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.9f, 2.5f + h % 3, 0.9f, 0f, 0x3A3E4CL, 0.12f) } } }
            for (k in 0 until 16) { val a = k * 1.7f + T * 0.4f; begin(px + c * (6f + (k * 3.1f) % 24f) - s * sin(a) * (4f + k % 9), py + 1f + sin(T + k) * 2.5f + k % 4, pz + s * (6f + (k * 3.1f) % 24f) + c * sin(a) * (4f + k % 9), 0f, 1f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.05f, 0.05f, 0.05f, 0.785f, 0xFFF4C0L, 1f) }
        }
    }
}
