package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Deck
import com.spyderrex.sigilwild.game.Models.begin
import com.spyderrex.sigilwild.game.Models.box
import com.spyderrex.sigilwild.game.Models.fly
import com.spyderrex.sigilwild.game.Models.light
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What your people have built between the worlds, seen from outside, and the two great ships. */
object Orbital {
    private inline fun lit(f: () -> Unit) { val l = light; light = 1f; f(); light = l }
    private const val WHITE = 0xE4E8ECL; private const val GRAY = 0x8A94A4L; private const val DARK = 0x3A404CL; private const val BRASS = 0xD0A048L; private const val BLUE = 0x7AD0F4L; private const val GLOW = 0x9AF0FFL; private const val WARM = 0xFFE0A0L; private const val GOLD = 0xFFD070L; private const val DEEP = 0x2E5A7AL
    private fun line(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, w: Float, col: Long, em: Float) { val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0; val f = sqrt(dx * dx + dz * dz); val l = sqrt(f * f + dy * dy); fly((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, atan2(dz, dx), atan2(dy, f), 0f, 1f, 1f); box(0f, 0f, 0f, l / 2, w, w, 0f, col, em) }

    fun draw(s: Space, b: Orb, t: Float, hidden: (Float, Float, Float) -> Boolean) { val p = b.post ?: return; when (p.kind) { Berth.STATION -> station(s, b, p, t); Berth.ROCKS -> mine(s, b, p, t); Berth.HOOK -> hook(s, b, p, t); Berth.SUN -> mirrors(s, b, p, t, hidden) }
        if (p.hurt >= s.day()) for (k in 0 until 6) { val u = (t * 0.3f + k / 6f) % 1f; begin(b.x + sin(k * 2.1f) * b.r * 0.5f, b.y + 2f + u * 9f, b.z + cos(k * 1.7f) * b.r * 0.5f, t + k, 1f, 0f, 0f, 0.7f + u * 1.4f); box(0f, 0f, 0f, 0.8f, 0.8f, 0.8f, t, 0x3A3438L) } }

    /** A round deck under glass, with everything on it that you'd find if you walked there. */
    private fun station(s: Space, b: Orb, p: Post, t: Float) {
        val u = 0.52f; val rad = Deck.radius(p.stage) * u; val y0 = t * 0.02f + p.id
        for (k in 0 until 6) { begin(b.x, b.y, b.z, y0 + k * 0.5236f, 1f, 0f, 0f, 1f); box(0f, 0f, 0f, rad * 0.985f, 0.2f, rad * 0.262f, 0f, if (k % 2 == 0) WHITE else 0xC8D0D8L); box(0f, -0.55f, 0f, rad * 0.72f, 0.4f, rad * 0.19f, 0f, GRAY); if (p.stage >= 2) box(0f, -1.3f, 0f, rad * 0.42f, 0.45f, rad * 0.11f, 0f, DARK)
            for (e in intArrayOf(-1, 1)) { lit { box(rad * 0.975f * e, 0.55f, 0f, 0.07f, 0.38f, rad * 0.258f, 0f, BLUE, 0.55f); box(rad * 0.74f * e, -0.55f, 0f, 0.05f, 0.14f, rad * 0.15f, 0f, WARM, 1f) }; box(rad * 0.98f * e, 1.0f, 0f, 0.12f, 0.08f, rad * 0.262f, 0f, BRASS) } }
        begin(b.x, b.y, b.z, y0, 1f, 0f, 0f, 1f); box(0f, -rad * 0.45f - 0.6f, 0f, 0.5f, rad * 0.4f, 0.5f, 0f, GRAY); box(0f, -rad * 0.75f, 0f, 1.3f, 0.35f, 1.3f, t * 0.3f, BRASS); lit { box(0f, -rad * 0.86f - 0.6f, 0f, 0.35f, 0.5f, 0.35f, t, GLOW, 1f); box(0f, 0.22f, 0f, 1.7f, 0.04f, 1.7f, 0f, 0x4A5A6AL, 0.2f); for (k in 0 until 4) { val a = k * 1.5708f + 0.785f; box(cos(a) * 2.4f, 0.32f, sin(a) * 2.4f, 0.14f, 0.12f, 0.14f, 0f, if ((t * 1.5f).toInt() % 4 == k) 0xFFFFFFL else GLOW, 1f) } }
        for ((i, q) in Deck.plots.withIndex()) { if (q.ring >= p.stage) break; val yw = y0; val cx = q.x * u; val cz = q.z * u; begin(b.x + cx * cos(yw) - cz * sin(yw), b.y, b.z + cx * sin(yw) + cz * cos(yw), yw, 1f, 0f, 0f, 1.5f); val x = 0f; val z = 0f; if (i < 10) { if (p.fits and (1 shl i) != 0) fitting(i, x, z, t) else box(x, 0.24f, z, 0.6f, 0.05f, 0.6f, 0f, 0x5A8A4AL); continue }
            val h = (q.x * 73 + q.z * 179 + p.id * 31) and 1023; when (h % 6) { 3 -> { box(x, 0.26f, z, 0.9f, 0.07f, 0.9f, 0f, 0x4E8634L); box(x, 0.95f, z, 0.62f, 0.55f, 0.62f, 0f, if (h % 4 < 2) 0xF2A4C4L else 0x5A9A3AL) }; 5 -> { box(x, 1.5f, z, 0.1f, 1.5f, 0.1f, 0f, GRAY); box(x, 2.1f, z, 1.1f, 0.5f, 0.05f, 0f, DEEP) }
                else -> { val v = 0.6f + (h % 7) * 0.32f; box(x, v + 0.2f, z, 0.8f, v, 0.8f, 0f, if (h % 3 == 0) 0xE8DCC8L else WHITE); lit { box(x, v + 0.3f, z, 0.82f, v * 0.12f, 0.5f, 0f, WARM, 1f); box(x, v * 1.45f + 0.2f, z, 0.5f, v * 0.1f, 0.82f, 0f, WARM, 0.9f) }; box(x, v * 2 + 0.28f, z, 0.6f, 0.1f, 0.6f, 0f, BRASS) } } }
        // coming and going
        val f = s.fleet(); val n = min(5, 1 + f[0] + f[1]); for (k in 0 until n) { val a = t * (0.16f - k * 0.017f) * (if (k % 2 == 0) 1f else -1f) + k * 2.4f; val d = rad + 9f + k * 4.5f; val dir = if (k % 2 == 0) 1f else -1f; fly(b.x + cos(a) * d, b.y + sin(a * 1.7f + k) * 3.5f + 2f, b.z + sin(a) * d, a + 1.5708f * dir, 0f, 0.25f * dir, 1f, 0.8f); if (k < f[0] || f[1] == 0) hauler(t + k) else Strange.fighter(0xE8C46AL, true, t + k) }
        for (k in 0 until min(4, f[2])) { val a = t * 0.1f + k * 1.5708f; val d = rad + 16f; fly(b.x + cos(a) * d, b.y + 5f, b.z + sin(a) * d, a + 1.5708f, 0f, 0.2f, 1f, 1.05f); Strange.fighter(0x5AA8E8L, true, t + k) }
    }
    private fun fitting(i: Int, x: Float, z: Float, t: Float) { when (i) {
        0 -> for (e in intArrayOf(-1, 1)) { box(x + 0.6f * e, 1.2f, z, 0.42f, 1f, 0.42f, 0f, BRASS); box(x + 0.6f * e, 1.2f, z, 0.45f, 0.18f, 0.45f, 0f, WHITE); lit { box(x + 0.6f * e, 2.35f, z, 0.12f, 0.14f, 0.12f, 0f, GLOW, 1f) } }
        1 -> { box(x, 2f, z, 1f, 1.8f, 1f, 0f, WHITE); lit { for (k in 0..2) { box(x, 0.8f + k * 1.2f, z, 1.02f, 0.2f, 0.7f, 0f, WARM, 1f); box(x, 0.8f + k * 1.2f, z, 0.7f, 0.2f, 1.02f, 0f, WARM, 1f) } } }
        2 -> { box(x, 0.28f, z, 1.1f, 0.09f, 1.1f, 0f, 0x4E8634L); box(x - 0.45f, 1.1f, z - 0.4f, 0.55f, 0.6f, 0.55f, 0f, 0xF2A4C4L); box(x + 0.5f, 0.9f, z + 0.45f, 0.5f, 0.5f, 0.5f, 0f, 0x5A9A3AL); lit { box(x + 0.4f, 0.4f, z - 0.4f, 0.4f, 0.03f, 0.4f, 0f, 0x5AC0F0L, 0.6f) } }
        3 -> { box(x - 0.55f, 0.95f, z, 0.45f, 0.1f, 0.8f, 0f, 0xC03A3AL); box(x + 0.55f, 0.95f, z, 0.45f, 0.1f, 0.8f, 0f, 0x3A6AC0L); box(x, 0.45f, z, 0.95f, 0.22f, 0.55f, 0f, 0xA07848L); lit { box(x, 1.2f, z, 0.1f, 0.14f, 0.1f, 0f, WARM, 1f) } }
        4 -> { for (e in intArrayOf(-1, 1)) for (q in intArrayOf(-1, 1)) box(x + 1.1f * e, 1.9f, z + 1.1f * q, 0.1f, 1.7f, 0.1f, 0f, GRAY); box(x, 3.6f, z, 1.25f, 0.1f, 1.25f, 0f, BRASS); box(x, 1.8f, z, 0.95f, 0.4f, 0.42f, 0f, WHITE); lit { box(x + 0.6f, 2.3f, z + sin(t * 9f) * 0.3f, 0.08f, 0.08f, 0.08f, t * 9f, if ((t * 11f).toInt() % 3 == 0) 0xFFFFFFL else 0xFFC060L, 1f) } }
        5 -> { box(x, 0.7f, z, 0.8f, 0.5f, 0.8f, 0f, 0x3A3448L); box(x, 1.5f, z, 0.5f, 0.35f, 0.5f, 0f, BRASS); for (e in intArrayOf(-1, 1)) box(x + 0.9f, 1.6f, z + 0.25f * e, 0.8f, 0.1f, 0.1f, 0f, WHITE); lit { box(x, 2f, z, 0.16f, 0.2f, 0.16f, t, GLOW, 1f) } }
        6 -> { box(x, 0.8f, z, 1f, 0.6f, 1f, 0f, WHITE); lit { box(x, 1.7f, z, 0.75f, 0.35f, 0.75f, 0f, BLUE, 0.5f); box(x, 2.2f, z, 0.42f, 0.25f, 0.42f, 0f, BLUE, 0.5f) }; box(x + 0.3f, 2.3f, z, 0.9f, 0.16f, 0.16f, 0.6f, BRASS) }
        7 -> { box(x, 0.8f, z, 1f, 0.6f, 1f, 0f, 0x9A6A3AL); lit { box(x, 0.85f, z, 1.03f, 0.35f, 0.75f, 0f, WARM, 1f); box(x, 0.85f, z, 0.75f, 0.35f, 1.03f, 0f, WARM, 1f) }; box(x, 1.5f, z, 1.1f, 0.12f, 1.1f, 0f, 0x7A2E2AL) }
        8 -> { for (k in 0 until 10) { val a = k * 0.6283f + t * 0.3f; box(x + cos(a) * 1.15f, 1.5f + sin(a) * 1.15f, z, 0.16f, 0.16f, 0.16f, a, if (k % 2 == 0) BRASS else WHITE) }; lit { box(x, 1.5f, z, 0.72f, 0.72f, 0.04f, t * 0.5f, 0xC8A8FFL, 0.8f); box(x, 1.5f, z, 0.72f, 0.72f, 0.03f, -t * 0.7f, GLOW, 0.8f) } }
        else -> { lit { box(x, 1.1f, z, 0.95f, 0.85f, 0.95f, 0f, BLUE, 0.4f) }; box(x, 2.1f, z, 1.05f, 0.14f, 1.05f, 0f, WHITE); box(x, 2.8f, z, 0.08f, 0.6f, 0.08f, 0f, BRASS); lit { box(x, 3.5f, z, 0.2f, 0.2f, 0.2f, t, GLOW, 1f) } }
    } }
    /** A stubby thing, all hold, with a little light at the front so that people will stop hitting it. */
    private fun hauler(t: Float) { box(1.6f, 0f, 0f, 0.5f, 0.45f, 0.5f, 0f, WHITE); lit { box(2.05f, 0.12f, 0f, 0.1f, 0.18f, 0.36f, 0f, BLUE, 0.8f) }; for (k in 0..2) box(0.6f - k * 0.95f, 0f, 0f, 0.42f, 0.55f, 0.6f, 0f, longArrayOf(0xC8683AL, 0x4A8AC0L, 0xC8A040L)[k]); box(-0.3f, -0.62f, 0f, 2f, 0.08f, 0.2f, 0f, GRAY); box(-2.0f, 0f, 0f, 0.35f, 0.35f, 0.45f, 0f, DARK); lit { box(-2.45f - 0.1f * sin(t * 31f), 0f, 0f, 0.3f, 0.2f, 0.28f, 0f, 0xFFB050L, 1f) } }

    /** Rigs over the asteroid field, with their drills and lamps, taking it to pieces. */
    private fun mine(s: Space, b: Orb, p: Post, t: Float) {
        val n = p.stage; begin(b.x, b.y, b.z, p.id * 1.3f, 1f, 0f, 0f, 1f)
        box(0f, -2.2f, 0f, 5f + n, 2f, 4f + n * 0.7f, 0.2f, 0x8A7A62L); box(1.5f, -3.2f, 1f, 4f + n, 1.8f, 3.4f + n * 0.5f, -0.3f, 0x74664FL)
        box(0f, 0.2f, 0f, 3.6f + n * 0.8f, 0.25f, 2.6f + n * 0.5f, 0f, GRAY); box(-1.4f, 1.2f, 0f, 1.2f, 0.9f, 1.4f, 0f, WHITE); lit { box(-1.4f, 1.4f, 0f, 1.22f, 0.3f, 1f, 0f, WARM, 1f); box(-1.4f, 2.4f, 0f, 0.14f, 0.2f, 0.14f, t, 0xFF7A4AL, if ((t * 1.4f).toInt() % 2 == 0) 1f else 0.1f) }
        for (k in 0 until n) { val x = 1.6f + (k % 3) * 1.6f; val z = -1.8f + (k / 3) * 3.4f; box(x, 2.2f, z, 0.12f, 2f, 0.12f, 0f, BRASS); box(x + 0.5f, 2.2f, z, 0.12f, 2f, 0.12f, 0f, BRASS); box(x + 0.25f, 4.2f, z, 0.5f, 0.14f, 0.3f, 0f, BRASS); box(x + 0.25f, 1.6f + sin(t * 3f + k) * 0.8f, z, 0.16f, 0.7f, 0.16f, t * 6f, DARK) }
        if (n >= 3) for (k in 0 until n) { val a = k * 6.2832f / n; box(cos(a) * (6f + n), 0.6f, sin(a) * (5f + n), 0.9f, 0.9f, 0.9f, 0f, longArrayOf(0xC8683AL, 0x4A8AC0L, 0xC8A040L)[k % 3]) }
        // light, cutting
        val l = s.rocks; if (l.isNotEmpty()) for (k in 0 until min(n + 1, 5)) { val u = (t * 0.11f + k * 0.37f); val q = l[((u.toInt() * 7 + k * 5) and 0x7fffffff) % l.size]; if (u % 1f > 0.82f) continue; line(b.x + sin(k * 1.9f) * 3f, b.y - 1f, b.z + cos(k * 1.9f) * 3f, q.x, q.y, q.z, 0.09f, if (k % 2 == 0) 0xFFB050L else GLOW, 1f); begin(q.x, q.y, q.z, t * 5f + k, 1f, 0f, 0f, 1f); lit { box(0f, 0f, 0f, q.r * 0.35f + 0.4f, q.r * 0.35f + 0.4f, q.r * 0.35f + 0.4f, t * 7f, 0xFFF0C0L, 1f) } }
        for (k in 0 until min(4, 1 + n / 2 + s.fleet()[0])) { val u = (t * 0.05f + k * 0.29f) % 1f; val a = k * 1.7f + p.id; val d = u * 110f; fly(b.x + cos(a) * d, b.y + 3f + u * 14f, b.z + sin(a) * d, a, 0.12f, 0f, 1f, 0.8f); hauler(t + k) }
    }
    /** A cable, from here to the ground, and the cars on it. */
    private fun hook(s: Space, b: Orb, p: Post, t: Float) {
        val w = s.bodies.firstOrNull { it.planet?.id == p.world } ?: return; val n = p.stage; val yaw = atan2(w.z - b.z, w.x - b.x); val dx = w.x - b.x; val dy = w.y - b.y; val dz = w.z - b.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f); val k = (l - w.r) / l; val pitch = atan2(dy, sqrt(dx * dx + dz * dz))
        for (c in 0 until min(3, 1 + n / 2)) { val o = (c - (min(3, 1 + n / 2) - 1) / 2f) * 1.4f; val ox = -sin(yaw) * o; val oz = cos(yaw) * o; line(b.x + ox, b.y, b.z + oz, b.x + dx * k + ox * 0.6f, b.y + dy * k, b.z + dz * k + oz * 0.6f, 0.07f, 0xD8DCE4L, 0.5f)
            for (q in 0 until 1 + n) { val u = ((t * 0.045f * (if (q % 2 == 0) 1f else -1f) + q * 0.31f + c * 0.17f) % 1f + 1f) % 1f; fly(b.x + dx * k * u + ox, b.y + dy * k * u, b.z + dz * k * u + oz, yaw, pitch, 0f, 1f, 1f); box(0f, 0f, 0f, 0.6f, 0.36f, 0.36f, 0f, if (q % 2 == 0) 0xC8A040L else 0x4A8AC0L); lit { box(0.62f, 0f, 0f, 0.05f, 0.14f, 0.2f, 0f, WARM, 1f) } } }
        fly(b.x, b.y, b.z, yaw, pitch, 0f, 1f, 1f); box(0f, 0f, 0f, 0.9f, 1.6f + n * 0.3f, 1.6f + n * 0.3f, 0f, WHITE); box(-1.6f, 0f, 0f, 0.8f, 1.1f + n * 0.2f, 1.1f + n * 0.2f, 0f, GRAY); box(1.1f, 0f, 0f, 0.3f, 0.7f, 1.5f, 0f, BRASS)
        lit { box(-0.4f, 0f, 0f, 0.14f, 1.68f + n * 0.3f, 1.2f, 0f, WARM, 1f); box(-0.4f, 0f, 0f, 0.14f, 1.2f, 1.68f + n * 0.3f, 0f, WARM, 1f); box(-2.6f, 0f, 0f, 0.15f, 0.3f, 0.3f, t, GLOW, 1f) }
        if (n >= 3) for (c in 0 until 8) { fly(b.x, b.y, b.z, yaw, pitch, t * 0.2f + c * 0.785f, 1f, 1f); box(-0.4f, 3.4f + n * 0.7f, 0f, 0.4f, 0.3f, 1.5f + n * 0.26f, 0f, if (c % 2 == 0) WHITE else BRASS); lit { box(0.02f, 3.4f + n * 0.7f, 0f, 0.04f, 0.12f, 1f, 0f, GLOW, 1f) }; if (c % 2 == 0) box(-0.4f, 2f, 0f, 0.1f, 1.6f + n * 0.3f, 0.1f, 0f, GRAY) }
    }
    /** Mirrors, strung round a sun. */
    private fun mirrors(s: Space, b: Orb, p: Post, t: Float, hidden: (Float, Float, Float) -> Boolean) {
        val sun = s.bodies.first(); val n = p.stage * 9 + 3; val d = sun.r * 1.95f; val rows = if (p.stage >= 4) 2 else 1
        for (q in 0 until rows) for (k in 0 until n) { val a = k * 6.2832f / n + t * 0.012f * (if (q == 0) 1f else -1f); val tilt = 0.22f - q * 0.62f; val x = sun.x + cos(a) * d; val z = sun.z + sin(a) * d; val y = sun.y + sin(a + q * 1.3f) * d * tilt; if (hidden(x, y, z)) continue
            val g = 1f + p.stage * 0.14f; fly(x, y, z, a, sin(a + q * 1.3f) * tilt, 0f, 1f, g); lit { box(0.35f, 0f, 0f, 0.12f, 5.5f, 7.7f, 0f, 0x8A5A20L, 0.5f) }; lit { box(0f, 0f, 0f, 0.12f, 5f, 7.2f, 0f, if ((k + (t * 0.8f).toInt()) % 7 == 0) 0xFFFFFFL else GOLD, 0.85f) }; box(0.8f, 0f, 0f, 0.4f, 0.5f, 0.5f, 0f, BRASS) }
        begin(b.x, b.y, b.z, t * 0.05f, 1f, 0f, 0f, 1f); box(0f, 0f, 0f, 2.4f, 1.1f, 2.4f, 0f, WHITE); box(0f, 1.5f, 0f, 1.5f, 0.5f, 1.5f, 0f, BRASS); box(0f, -1.6f, 0f, 1.2f, 0.7f, 1.2f, 0f, GRAY); lit { box(0f, 0f, 0f, 2.45f, 0.35f, 1.8f, 0f, WARM, 1f); box(0f, 0f, 0f, 1.8f, 0.35f, 2.45f, 0f, WARM, 1f); box(0f, 2.8f, 0f, 0.8f, 0.8f, 0.8f, t, 0xFFF4C0L, 1f) }; for (e in intArrayOf(-1, 1)) { box(5.4f * e, 0f, 0f, 2.6f, 0.08f, 1.8f, 0f, DEEP); box(0f, 0f, 5.4f * e, 1.8f, 0.08f, 2.6f, 0f, DEEP) }
    }

    // ------------------------------------------------------------------ the great ships
    fun lodestar(hot: Boolean, t: Float) {
        box(0f, 0f, 0f, 9f, 1.15f, 1.9f, 0f, WHITE); box(0f, -1.1f, 0f, 7.6f, 0.4f, 1.4f, 0f, DEEP); box(10.4f, -0.1f, 0f, 1.9f, 0.75f, 1.2f, 0f, WHITE); box(12.8f, -0.2f, 0f, 0.8f, 0.4f, 0.65f, 0f, BRASS); box(-1.6f, 1.6f, 0f, 5.6f, 0.55f, 1.35f, 0f, 0xD0D8E0L); box(2.4f, 2.4f, 0f, 1.7f, 0.42f, 1f, 0f, WHITE); box(-4.6f, 2.6f, 0f, 1.5f, 0.6f, 0.5f, 0f, DEEP); box(-6f, 3.6f, 0f, 1.6f, 1.1f, 0.12f, -0.25f, DEEP)
        lit { box(3.6f, 2.5f, 0f, 0.55f, 0.24f, 0.86f, 0f, BLUE, 0.7f); box(1.5f, -1.54f, 0f, 3f, 0.06f, 0.9f, 0f, GLOW, 0.9f); box(13.7f, -0.2f, 0f, 0.14f, 0.16f, 0.16f, t, 0xFFFFFFL, 1f) }
        for (e in intArrayOf(-1, 1)) { box(-3f, -0.1f, 4.2f * e, 3.6f, 0.14f, 2.4f, 0f, DEEP); box(-4.4f, 0f, 6.9f * e, 3.2f, 0.4f, 0.24f, 0f, WHITE); box(-0.6f, 0f, 6.9f * e, 0.9f, 0.1f, 0.1f, 0f, BRASS); box(-9.6f, 0f, 1.15f * e, 1.2f, 0.85f, 0.75f, 0f, GRAY); for (k in 0 until 4) box(5f - k * 3.4f, 0f, 1.95f * e, 0.12f, 1.2f, 0.06f, 0f, BRASS)
            lit { for (k in 0 until 9) box(7f - k * 1.6f, 0.4f, 1.93f * e, 0.34f, 0.16f, 0.03f, 0f, WARM, 1f); for (k in 0 until 6) box(2.6f - k * 1.5f, 1.7f, 1.38f * e, 0.3f, 0.14f, 0.03f, 0f, WARM, 1f); box(-10.9f - (if (hot) 0.9f + 0.3f * sin(t * 31f + e) else 0f), 0f, 1.15f * e, 0.16f + (if (hot) 1f else 0f), 0.6f, 0.52f, 0f, if (hot) 0xFFC060L else GLOW, 1f); box(-4.4f, 0.46f, 6.9f * e, 2.8f, 0.05f, 0.1f, 0f, GLOW, 1f); box(-7.7f, 0f, 6.9f * e, 0.12f, 0.24f, 0.18f, 0f, if (e > 0) 0x7AFF9AL else 0xFF7A6AL, 1f) } }
        for (k in 0 until 12) { val a = k * 0.5236f + t * (if (hot) 4f else 0.6f); lit { box(-7f, sin(a) * 3.1f, cos(a) * 3.1f, 0.26f, 0.32f, 0.32f, 0f, if (k % 2 == 0) 0xFFE8A0L else 0xC08AFFL, 0.85f) } }
    }
    fun everhome(hot: Boolean, t: Float) {
        // the long hull, in five parts, each its own street
        for (k in -2..2) { box(k * 9f, 0f, 0f, 4.3f, 2.6f - abs(k) * 0.2f, 4f - abs(k) * 0.3f, 0f, if (k % 2 == 0) WHITE else 0xD4DCE4L); box(k * 9f + 4.5f, 0f, 0f, 0.5f, 2.2f, 3.4f, 0f, BRASS); box(k * 9f, -2.9f, 0f, 3.6f, 0.6f, 2.8f, 0f, DEEP); for (e in intArrayOf(-1, 1)) lit { for (r in 0..1) for (q in 0..3) box(k * 9f - 3f + q * 2f, 1.1f - r * 1.6f, (4.02f - abs(k) * 0.3f) * e, 0.55f, 0.24f, 0.05f, 0f, if ((q * 3 + k * 5 + r + (t * 0.2f).toInt()) % 7 == 0) 0x6A5A4AL else WARM, 1f) } }
        box(24.5f, -0.2f, 0f, 2.6f, 1.6f, 2.4f, 0f, WHITE); box(28f, -0.4f, 0f, 1.6f, 0.9f, 1.4f, 0f, BRASS); lit { box(26.6f, 0.9f, 0f, 0.9f, 0.5f, 1.6f, 0f, BLUE, 0.7f); box(30f, -0.4f, 0f, 0.3f, 0.4f, 0.4f, t, 0xFFFFFFL, 1f) }
        // the garden, under glass
        box(2f, 2.75f, 0f, 10f, 0.2f, 3.2f, 0f, 0x4E8634L); for (k in 0 until 7) { val x = -6f + k * 2.7f; val z = (if (k % 2 == 0) 1.3f else -1.2f); box(x, 3.4f, z, 0.14f, 0.6f, 0.14f, 0f, 0x7A5A38L); box(x, 4.1f, z, 0.85f, 0.6f, 0.8f, 0f, if (k % 3 == 0) 0xF2A4C4L else if (k % 3 == 1) 0x5A9A3AL else 0xE8B048L) }
        lit { box(2f, 2.98f, 0.2f, 8f, 0.03f, 0.35f, 0f, 0x5AC0F0L, 0.7f) }; for (k in 0..5) { val x = -8f + k * 4f; for (e in intArrayOf(-1, 1)) box(x, 4.2f, 3.1f * e, 0.12f, 1.5f, 0.1f, 0f, WHITE); box(x, 5.7f, 0f, 0.12f, 0.1f, 3.2f, 0f, WHITE) }; for (e in intArrayOf(-1, 1)) box(2f, 5.6f, 3.1f * e, 10f, 0.1f, 0.1f, 0f, WHITE)
        box(-12f, 4.4f, 0f, 2.4f, 2f, 2f, 0f, WHITE); box(-12.4f, 7f, 0f, 1.4f, 0.9f, 1.2f, 0f, BRASS); lit { box(-12f, 5f, 0f, 2.45f, 0.3f, 1.5f, 0f, WARM, 1f); box(-12f, 5f, 0f, 1.7f, 0.3f, 2.05f, 0f, WARM, 1f); box(-12.4f, 8.3f, 0f, 0.3f, 0.5f, 0.3f, t, GLOW, 1f) }
        for (e in intArrayOf(-1, 1)) { box(-9f, 0f, 9f * e, 7f, 0.25f, 4.6f, 0f, DEEP); box(-10f, 0f, 14f * e, 6f, 0.9f, 0.6f, 0f, WHITE); box(5f, -0.6f, 7f * e, 3.4f, 0.5f, 2.6f, 0f, GRAY); lit { box(5f, -0.05f, 7f * e, 2.8f, 0.05f, 1.9f, 0f, GLOW, 0.8f); box(-10f, 0.95f, 14f * e, 5.4f, 0.06f, 0.25f, 0f, GLOW, 1f); box(-16.3f, 0f, 14f * e, 0.3f, 0.5f, 0.4f, 0f, if (e > 0) 0x7AFF9AL else 0xFF7A6AL, 1f) }
            for (q in 0..1) { val y = 1.3f - q * 2.6f; box(-24f, y, 2.1f * e, 2f, 1f, 1.1f, 0f, GRAY); lit { box(-26.2f - (if (hot) 1.5f + 0.5f * sin(t * 29f + e + q) else 0f), y, 2.1f * e, 0.3f + (if (hot) 1.7f else 0f), 0.75f, 0.8f, 0f, if (hot) 0xFFC060L else GLOW, 1f) } } }
        for (r in 0..1) for (k in 0 until 16) { val a = k * 0.3927f + t * (if (hot) 2.6f else 0.35f) * (if (r == 0) 1f else -1f); lit { box(-17f + r * 34f, sin(a) * 7.4f, cos(a) * 7.4f, 0.4f, 0.55f, 0.55f, 0f, if (k % 2 == 0) 0xFFE8A0L else 0xC08AFFL, 0.85f) } }
    }
}
