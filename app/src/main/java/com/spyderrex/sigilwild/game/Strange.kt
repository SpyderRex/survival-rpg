package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.game.Models.begin
import com.spyderrex.sigilwild.game.Models.box
import com.spyderrex.sigilwild.game.Models.fly
import com.spyderrex.sigilwild.game.Models.light
import com.spyderrex.sigilwild.game.Models.limb
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Bodies for everything that isn't from here: other peoples, other worlds' animals, ships, stations, and what swims between the stars. */
object Strange {
    private fun now() = System.nanoTime() / 1e9f
    private fun part(c: Long, sh: Int, k: Float): Long { val v = (((c shr sh) and 255L) * k).toLong().coerceIn(0L, 255L); return v shl sh }
    private fun shade(c: Long, k: Float): Long = part(c, 16, k) or part(c, 8, k) or part(c, 0, k)
    private inline fun lit(f: () -> Unit) { val l = light; light = 1f; f(); light = l }

    /** The spark that shows you how it's done. */
    fun glim(g: Game) { val u = g.tutor; if (!u.seen) return; val t = now(); val k = 1f + 0.18f * sin(t * 5f)
        lit { fly(u.x, u.y, u.z, t * 1.7f, 0f, 0f, 1f, 1f); box(0f, 0f, 0f, 0.055f * k, 0.055f * k, 0.055f * k, 0.785f, 0xFFF6D8L, 1f); box(0f, 0f, 0f, 0.085f, 0.022f, 0.085f, t * 2f, 0xFFD27AL, 1f)
            for (q in 0..2) { val a = t * 3.1f + q * 2.09f; box(cos(a) * 0.17f, sin(a * 1.3f) * 0.08f, sin(a) * 0.17f, 0.018f, 0.018f, 0.018f, a, 0xFFC04AL, 1f) } } }

    // ------------------------------------------------------------------ ships
    /** The ship on the ground (or on its way up or down), and the one that fell. */
    fun ships(g: Game, camX: Float, camZ: Float, maxDist: Float) {
        val v = g.voyage
        if (v.parkedHere && v.tier > 0 && !v.hovering) {
            val dx = v.x - camX; val dz = v.z - camZ
            // never from the inside: if the camera ends up in the hull, the hull steps aside
            val lx = -(dx * cos(v.yaw) + dz * sin(v.yaw)); val lz = -(-dx * sin(v.yaw) + dz * cos(v.yaw)); val ly = g.camPos[1] - v.y; val big = v.tier >= 2; val within = !v.lifting && !v.landing && abs(lx) < (if (big) 5.2f else 2.8f) && abs(lz) < (if (big) 1.7f else 1.2f) && ly < (if (big) 2.7f else 1.9f)
            if (!within && dx * dx + dz * dz < maxDist * maxDist) {
                val up = v.lifting || v.landing || v.dropT > 0f; val y = if (v.dropT > 0f) v.y + 0.12f + v.above() else if (up) g.player.y - 0.6f else v.y + 0.12f + sin(v.bob * 1.1f) * 0.05f
                begin(v.x, y, v.z, v.yaw, max(0.45f, Models.lightAt(g, v.x, min(94f, v.y + 1.5f), v.z)), 0f, 0f, 1f)
                if (v.tier == 1) wren(up, true) else longthread(up, true)
            }
        } else if (!g.worlds.away && v.stage in 1..2 && g.stat("star_built") == 1) {
            val x = g.stat("star_x") + 0.5f; val z = g.stat("star_z") + 0.5f; val dx = x - camX; val dz = z - camZ
            if (dx * dx + dz * dz < maxDist * maxDist) { fly(x, g.stat("star_y") + 0.9f, z, 0.6f, -0.24f, 0.32f, max(0.4f, Models.lightAt(g, x, g.stat("star_y") + 3f, z)), 1f); wren(false, false) }
        }
        for (s in g.ships.seen()) { val dx = s.x - camX; val dz = s.z - camZ; val far = maxDist + (if (s.down) 4f else 14f); if (dx * dx + dz * dz > far * far) continue
            val lx = -(dx * cos(s.yaw) + dz * sin(s.yaw)); val lz = -(-dx * sin(s.yaw) + dz * cos(s.yaw)); val ly = g.camPos[1] - s.y; if (s.down && abs(lx) < 4.4f && abs(lz) < 1.7f && ly < 2.8f && ly > -1f) continue
            val li = max(0.42f, Models.lightAt(g, s.x, min(94f, s.y + 1.5f), s.z)); fly(s.x, s.y + 0.1f, s.z, s.yaw, if (s.hot && !s.down && s.ship.state != 0) 0.12f else 0f, 0f, li, 1f); vessel(s.ship, s.hot, s.down)
            if (s.busy) { begin(s.x, s.y, s.z, s.yaw + 0.3f, li, 0f, 0f, 1f); cargo(s.ship.id) } }
    }
    /** One of the ships your cities build. */
    fun vessel(q: Skyship, hot: Boolean, down: Boolean) { when (q.kind) { ShipKind.HAULER -> hauler(q.paint, hot, down, q.goods.isNotEmpty() || down); ShipKind.PATHFINDER -> pathfinder(q.paint, hot, down); ShipKind.ARK -> ark(q.paint, hot, down)
        ShipKind.PROSPECTOR -> prospector(q.paint, hot, down, q.state == 2, q.state == 3 || down); ShipKind.BUILDER -> builder(q.paint, hot, down, q.state == 2); ShipKind.WARSHIP -> warship(q.paint, hot, down) } }
    /** Mostly drill, with a small cross cabin sat on top of it. */
    private fun prospector(paint: Long, hot: Boolean, down: Boolean, busy: Boolean, full: Boolean) {
        val iron = 0x5E626CL; val brass = 0xC89A40L; val t = now(); val dark = 0x3A3E48L; val spin = if (busy) t * 9f else 0.4f
        box(-0.2f, 1.0f, 0f, 1.9f, 0.42f, 0.8f, 0f, paint); box(-0.2f, 0.55f, 0f, 1.7f, 0.12f, 0.6f, 0f, iron); box(0.5f, 1.75f, 0f, 0.55f, 0.36f, 0.5f, 0f, paint); box(0.5f, 2.14f, 0f, 0.6f, 0.05f, 0.55f, 0f, brass); lit { box(0.95f, 1.8f, 0f, 0.14f, 0.2f, 0.4f, 0f, 0x7AD0F4L, 0.6f) }
        // the drill: rings that get smaller, and turn
        box(2.0f, 0.95f, 0f, 0.35f, 0.5f, 0.5f, 0f, iron); for (k in 0..4) { val w = 0.46f - k * 0.09f; val a = spin + k * 0.5f; for (j in 0..1) { val b = a + j * 1.571f; box(2.5f + k * 0.34f, 0.95f + sin(b) * w * 0.4f, cos(b) * w * 0.4f, 0.17f, w * 0.72f, w * 0.72f, 0f, if ((k + j) % 2 == 0) brass else 0xD8DCE2L) } }; if (busy) lit { box(4.3f, 0.95f, 0f, 0.12f + 0.06f * sin(t * 40f), 0.14f, 0.14f, t * 9f, 0xFFC060L, 1f) }
        // hoppers, and what's in them
        for (i in 0..1) { val x = -0.75f - i * 1.0f; box(x, 1.62f, 0f, 0.44f, 0.24f, 0.72f, 0f, dark); if (full) { box(x - 0.12f, 1.9f, 0.2f, 0.22f, 0.14f, 0.26f, 0.5f, 0x7A6A5AL); box(x + 0.14f, 1.9f, -0.22f, 0.2f, 0.16f, 0.24f, 1.1f, 0x8A8A92L); lit { box(x, 1.98f, 0.02f, 0.1f, 0.1f, 0.1f, 0.7f, if (i == 0) 0xFFB05AL else 0x9AF0FFL, 0.8f) } } }
        for (s in intArrayOf(-1, 1)) { box(-1.2f, 0.95f, 1.15f * s, 0.7f, 0.26f, 0.28f, 0f, brass); box(1.2f, 1.0f, 0.9f * s, 0.7f, 0.08f, 0.1f, 0f, iron); lit { box(1.95f, 1.5f, 0.5f * s, 0.08f, 0.1f, 0.1f, 0f, 0xFFF0B0L, 1f); box(-1.98f, 0.95f, 1.15f * s, 0.1f + (if (hot) 0.5f + 0.12f * sin(t * 34f + s) else 0f), 0.18f, 0.18f, 0f, if (hot) 0xFFB050L else 0x4A7A9AL, 1f) }
            if (down) for (x in floatArrayOf(-1.4f, 1.0f)) { box(x, 0.32f, 0.7f * s, 0.07f, 0.3f, 0.07f, 0f, iron); box(x, 0.04f, 0.74f * s, 0.26f, 0.05f, 0.2f, 0f, iron) } }
    }
    /** A crane that has learned to fly, with a shed on it. */
    private fun builder(paint: Long, hot: Boolean, down: Boolean, busy: Boolean) {
        val iron = 0x666A74L; val wood = 0x9A6A3AL; val yellow = 0xF0BE3AL; val t = now(); val swing = if (busy) sin(t * 0.8f) * 0.7f else 0.12f
        box(0f, 0.8f, 0f, 3.0f, 0.2f, 1.0f, 0f, yellow); box(0f, 0.5f, 0f, 2.6f, 0.12f, 0.7f, 0f, iron); for (i in 0..5) box(-2.5f + i * 1.0f, 0.8f, 0f, 0.16f, 0.21f, 1.01f, 0f, 0x2E2E34L)
        box(2.2f, 1.5f, 0f, 0.6f, 0.52f, 0.85f, 0f, paint); box(2.2f, 2.06f, 0f, 0.7f, 0.06f, 0.95f, 0f, wood); lit { box(2.72f, 1.6f, 0f, 0.12f, 0.24f, 0.7f, 0f, 0x7AD0F4L, 0.6f) }
        // timber, stone and glass, lashed down
        for (k in 0..2) box(0.55f, 1.12f + k * 0.2f, -0.45f, 0.95f, 0.09f, 0.4f, 0f, if (k == 1) 0xB07E48L else wood); box(0.6f, 1.2f, 0.5f, 0.5f, 0.2f, 0.36f, 0f, 0x9A9CA2L); box(0.9f, 1.5f, 0.45f, 0.26f, 0.12f, 0.26f, 0.3f, 0x9A9CA2L)
        // the crane
        box(-1.4f, 1.2f, 0f, 0.4f, 0.22f, 0.4f, 0f, iron); box(-1.4f, 2.3f, 0f, 0.12f, 0.95f, 0.12f, 0f, yellow); val cx = cos(swing); val cz = sin(swing); for (k in 0..5) { val d = -0.5f + k * 0.55f; box(-1.4f + cx * d, 3.25f, cz * d, 0.3f, 0.09f, 0.09f, -swing, if (k % 2 == 0) yellow else 0x2E2E34L) }; box(-1.4f - cx * 0.9f, 3.1f, -cz * 0.9f, 0.22f, 0.26f, 0.22f, -swing, iron)
        val hx = -1.4f + cx * 2.1f; val hz = cz * 2.1f; val dn = if (busy) 0.7f + 0.3f * sin(t * 0.6f) else 0.5f; box(hx, 3.2f - dn, hz, 0.02f, dn, 0.02f, 0f, 0x2E2E34L); box(hx, 3.15f - dn * 2f, hz, 0.34f, 0.05f, 0.12f, t * 0.4f, wood); lit { box(-1.4f, 3.42f, 0f, 0.09f, 0.09f, 0.09f, 0f, if ((t % 1.4f) < 0.7f) 0xFF7A5AL else 0x6A3A30L, 1f) }
        for (s in intArrayOf(-1, 1)) { box(-2.3f, 0.95f, 1.3f * s, 0.75f, 0.28f, 0.28f, 0f, paint); box(1.7f, 0.8f, 1.3f * s, 0.45f, 0.22f, 0.24f, 0f, paint); lit { box(-3.12f, 0.95f, 1.3f * s, 0.1f + (if (hot) 0.5f + 0.12f * sin(t * 32f + s) else 0f), 0.2f, 0.2f, 0f, if (hot) 0xFFB050L else 0x4A7A9AL, 1f); if (hot) for (x in floatArrayOf(-2.3f, 1.7f)) box(x, 0.35f - 0.1f * sin(t * 28f + x), 1.3f * s, 0.15f, 0.32f, 0.15f, 0f, 0xFFC060L, 1f) }
            if (down) for (x in floatArrayOf(-2.0f, 1.9f)) { box(x, 0.3f, 0.75f * s, 0.09f, 0.28f, 0.09f, 0f, iron); box(x, 0.04f, 0.8f * s, 0.32f, 0.05f, 0.24f, 0f, iron) } }
    }
    /** Lean, dark, and lit at both ends. */
    private fun warship(paint: Long, hot: Boolean, down: Boolean) {
        val steel = 0x4A5262L; val pale = 0xC8D0DAL; val brass = 0xD0A048L; val t = now()
        box(0f, 0.95f, 0f, 2.8f, 0.34f, 0.62f, 0f, steel); box(0f, 1.3f, 0f, 2.3f, 0.12f, 0.44f, 0f, pale); box(3.0f, 0.92f, 0f, 0.7f, 0.24f, 0.42f, 0f, steel); box(3.9f, 0.88f, 0f, 0.5f, 0.13f, 0.2f, 0f, paint); box(4.5f, 0.86f, 0f, 0.26f, 0.05f, 0.06f, 0f, brass)
        box(-0.5f, 1.65f, 0f, 0.7f, 0.28f, 0.34f, 0f, steel); lit { box(0.1f, 1.72f, 0f, 0.2f, 0.16f, 0.28f, 0f, 0xFFD890L, 0.8f) }; box(-0.7f, 2.0f, 0f, 0.4f, 0.1f, 0.26f, 0f, paint); box(-0.9f, 2.4f, 0f, 0.04f, 0.4f, 0.04f, 0f, brass)
        for (x in floatArrayOf(1.5f, -1.7f)) { box(x, 1.55f, 0f, 0.34f, 0.16f, 0.3f, 0f, pale); for (s in intArrayOf(-1, 1)) box(x + (if (x > 0) 0.6f else -0.55f), 1.6f, 0.14f * s, 0.45f, 0.05f, 0.05f, 0f, brass) }
        for (s in intArrayOf(-1, 1)) { box(-0.6f, 0.9f, 1.15f * s, 1.15f, 0.08f, 0.55f, 0f, paint); box(-1.2f, 0.92f, 1.95f * s, 0.75f, 0.07f, 0.35f, 0f, steel); box(-0.2f, 0.92f, 2.25f * s, 0.9f, 0.09f, 0.07f, 0f, brass); lit { box(0.78f, 0.92f, 2.25f * s, 0.1f, 0.1f, 0.1f, 0f, 0x7AE8FFL, 1f); for (k in 0..3) box(-1.6f + k * 0.9f, 1.0f, 0.63f * s, 0.1f, 0.07f, 0.02f, 0f, 0xFFE0A0L, 1f) }
            box(-2.7f, 0.95f, 0.42f * s, 0.5f, 0.24f, 0.22f, 0f, brass); box(-2.3f, 1.65f, 0.35f * s, 0.45f, 0.42f, 0.05f, 0.4f, paint); lit { box(-3.3f, 0.95f, 0.42f * s, 0.12f + (if (hot) 0.7f + 0.16f * sin(t * 39f + s) else 0f), 0.17f, 0.16f, 0f, if (hot) 0x9AF0FFL else 0x4A7A9AL, 1f) }
            if (down) for (x in floatArrayOf(-1.8f, 1.8f)) { box(x, 0.32f, 0.5f * s, 0.07f, 0.3f, 0.07f, 0f, steel); box(x, 0.04f, 0.55f * s, 0.26f, 0.05f, 0.18f, 0f, steel) } }
    }
    /** What's been taken off her, or is waiting to go on. */
    private fun cargo(k: Int) { val c = longArrayOf(0x9A6A3AL, 0x7A5230L, 0x6A7A8AL); box(0.6f, 0.42f, 2.9f, 0.44f, 0.42f, 0.44f, 0.2f, c[k % 3]); box(-0.4f, 0.42f, 3.1f, 0.42f, 0.42f, 0.42f, 0f, c[(k + 1) % 3]); box(0.15f, 1.2f, 3.0f, 0.36f, 0.34f, 0.36f, 0f, c[(k + 2) % 3]); box(-1.6f, 0.36f, 2.7f, 0.5f, 0.36f, 0.36f, 0f, 0x8A8A92L); box(1.8f, 0.3f, 3.2f, 0.3f, 0.3f, 0.3f, 0f, 0xB08A50L); for (i in 0..2) box(0.6f - i * 1.0f, 0.42f, (if (i == 0) 2.9f else 3.1f), 0.46f, 0.05f, 0.46f, 0f, 0xC89A40L) }
    /** All hold and no manners. */
    private fun hauler(paint: Long, hot: Boolean, down: Boolean, full: Boolean) {
        val iron = 0x5A5E68L; val brass = 0xC89A40L; val t = now(); val pale = 0xE6E0D0L
        box(0f, 0.72f, 0f, 3.2f, 0.16f, 0.9f, 0f, iron); box(2.9f, 1.25f, 0f, 0.75f, 0.6f, 0.92f, 0f, paint); box(3.7f, 1.05f, 0f, 0.3f, 0.36f, 0.7f, 0f, pale); box(2.9f, 1.92f, 0f, 0.6f, 0.08f, 0.75f, 0f, pale)
        lit { box(3.35f, 1.5f, 0f, 0.32f, 0.2f, 0.72f, 0f, 0x7AD0F4L, 0.6f) }
        for (i in 0..2) { val x = 1.55f - i * 1.25f; if (full) { box(x, 1.42f, 0f, 0.56f, 0.55f, 0.92f, 0f, longArrayOf(0xB85A3AL, 0x4A7AA8L, 0xB8923AL)[(i + (paint and 3).toInt()) % 3]); box(x, 1.42f, 0f, 0.07f, 0.58f, 0.95f, 0f, iron) } else box(x, 0.94f, 0f, 0.56f, 0.06f, 0.88f, 0f, iron); box(x + 0.62f, 1.3f, 0f, 0.05f, 0.62f, 0.95f, 0f, brass) }
        box(-2.75f, 1.2f, 0f, 0.55f, 0.55f, 0.85f, 0f, paint); box(-2.6f, 2.0f, 0f, 0.4f, 0.4f, 0.05f, 0.35f, paint)
        for (s in intArrayOf(-1, 1)) { box(-2.4f, 1.0f, 1.35f * s, 0.7f, 0.3f, 0.3f, 0f, brass); box(1.6f, 0.85f, 1.25f * s, 0.45f, 0.22f, 0.24f, 0f, brass); box(-0.4f, 0.78f, 1.1f * s, 2.6f, 0.05f, 0.18f, 0f, iron)
            lit { box(-3.2f, 1.0f, 1.35f * s, 0.12f + (if (hot) 0.5f + 0.12f * sin(t * 33f + s) else 0f), 0.2f, 0.2f, 0f, if (hot) 0xFFB050L else 0x4A7A9AL, 1f); if (hot) for (x in floatArrayOf(-2.4f, 1.6f)) box(x, 0.35f - 0.1f * sin(t * 29f + x), 1.3f * s, 0.16f, 0.35f, 0.16f, 0f, 0xFFC060L, 1f); box(2.9f, 1.3f, 0.93f * s, 0.3f, 0.16f, 0.02f, 0f, 0xFFE0A0L, 1f) }
            if (down) for (x in floatArrayOf(-2.1f, 2.0f)) { box(x, 0.36f, 0.75f * s, 0.08f, 0.32f, 0.08f, 0f, iron); box(x, 0.05f, 0.78f * s, 0.28f, 0.05f, 0.2f, 0f, iron) } }
    }
    /** All eyes, and a tail like a kite's. */
    private fun pathfinder(paint: Long, hot: Boolean, down: Boolean) {
        val pale = 0xE8ECEEL; val brass = 0xD0A048L; val t = now()
        box(0.2f, 0.95f, 0f, 1.9f, 0.3f, 0.44f, 0f, pale); box(2.4f, 0.92f, 0f, 0.5f, 0.2f, 0.3f, 0f, paint); box(3.05f, 0.9f, 0f, 0.3f, 0.09f, 0.12f, 0f, brass); lit { box(1.3f, 1.34f, 0f, 0.6f, 0.18f, 0.32f, 0f, 0x7AD8FFL, 0.6f) }; box(-0.3f, 1.32f, 0f, 0.8f, 0.1f, 0.36f, 0f, paint)
        box(-0.6f, 1.75f, 0f, 0.05f, 0.4f, 0.05f, 0f, brass); for (k in 0 until 6) { val a = k * 1.047f + t * 0.5f; box(-0.6f + cos(a) * 0.32f, 2.2f, sin(a) * 0.32f, 0.12f, 0.05f, 0.12f, a, pale) }; lit { box(-0.6f, 2.28f, 0f, 0.1f, 0.1f, 0.1f, t, 0xFFE8A0L, 1f) }
        for (s in intArrayOf(-1, 1)) { box(-0.5f, 0.92f, 1.1f * s, 0.85f, 0.05f, 0.75f, 0f, paint); box(-0.95f, 1.0f, 1.95f * s, 0.6f, 0.05f, 0.3f, 0f, pale); lit { box(-1.1f, 1.04f, 1.5f * s, 0.5f, 0.02f, 0.6f, 0f, 0x8AE8FFL, 0.5f + 0.1f * sin(t * 2f + s)); box(-2.05f, 0.95f, 0.34f * s, 0.1f + (if (hot) 0.5f + 0.15f * sin(t * 35f + s) else 0f), 0.14f, 0.13f, 0f, if (hot) 0x9AF0FFL else 0x4A7A9AL, 1f) }
            box(-1.6f, 1.6f, 0.3f * s, 0.5f, 0.5f, 0.04f, 0.45f, paint); if (down) { box(-0.9f, 0.4f, 0.6f * s, 0.05f, 0.4f, 0.05f, 0f, brass); box(-0.9f, 0.04f, 0.62f * s, 0.2f, 0.04f, 0.12f, 0f, brass) } }
        if (down) { box(1.7f, 0.38f, 0f, 0.05f, 0.4f, 0.05f, 0f, brass); box(1.7f, 0.04f, 0f, 0.2f, 0.04f, 0.12f, 0f, brass) }
    }
    /** Round, slow and full of windows, with somebody at every one of them. */
    private fun ark(paint: Long, hot: Boolean, down: Boolean) {
        val pale = 0xEEE6D4L; val brass = 0xD0A048L; val wood = 0x8A5E38L; val t = now()
        box(0f, 1.3f, 0f, 3.3f, 0.75f, 1.25f, 0f, pale); box(0f, 1.3f, 0f, 2.9f, 0.95f, 0.95f, 0f, pale); box(0f, 0.62f, 0f, 2.7f, 0.2f, 0.9f, 0f, wood); box(3.6f, 1.25f, 0f, 0.5f, 0.5f, 0.85f, 0f, paint); box(-3.5f, 1.3f, 0f, 0.4f, 0.6f, 0.9f, 0f, paint); box(0f, 1.3f, 0f, 3.36f, 0.12f, 1.3f, 0f, paint)
        lit { box(3.95f, 1.5f, 0f, 0.2f, 0.18f, 0.6f, 0f, 0x7AD0F4L, 0.7f); box(0.3f, 2.4f, 0f, 1.2f, 0.32f, 0.72f, 0f, 0x9AE8C8L, 0.35f) }; for (k in 0..3) box(-0.5f + k * 0.55f, 2.36f, 0.2f * (if (k % 2 == 0) 1f else -1f), 0.2f, 0.2f, 0.2f, k * 0.6f, 0x4E8A4AL); box(0.3f, 2.74f, 0f, 1.25f, 0.04f, 0.1f, 0f, brass)
        for (s in intArrayOf(-1, 1)) { for (k in 0..6) lit { box(-2.4f + k * 0.8f, 1.62f, 1.27f * s, 0.14f, 0.14f, 0.02f, 0f, if ((k + (t * 0.3f).toInt()) % 6 == 0) 0x8A7A5AL else 0xFFE0A0L, 1f); if (k % 2 == 0) box(-2.4f + k * 0.8f, 1.0f, 1.27f * s, 0.11f, 0.11f, 0.02f, 0f, 0xFFE0A0L, 1f) }
            box(-1.8f, 1.1f, 1.75f * s, 0.8f, 0.34f, 0.34f, 0f, brass); box(-0.4f, 1.25f, 1.6f * s, 0.9f, 0.05f, 0.4f, 0f, wood)
            lit { box(-2.75f, 1.1f, 1.75f * s, 0.14f + (if (hot) 0.6f + 0.14f * sin(t * 31f + s) else 0f), 0.24f, 0.24f, 0f, if (hot) 0xFFC060L else 0x7AD8FFL, 1f); if (hot) for (x in floatArrayOf(-1.8f, 1.8f)) box(x, 0.3f - 0.1f * sin(t * 27f + x), 1.1f * s, 0.2f, 0.4f, 0.2f, 0f, 0xFFC060L, 1f) }
            if (down) for (x in floatArrayOf(-2f, 2f)) { box(x, 0.3f, 0.8f * s, 0.1f, 0.28f, 0.1f, 0f, brass); box(x, 0.05f, 0.85f * s, 0.34f, 0.05f, 0.26f, 0f, brass) } }
        box(-2.9f, 2.4f, 0f, 0.5f, 0.55f, 0.06f, 0.4f, paint)
    }

    /** Small, stubborn, and shaped like something that would rather be moving. */
    fun wren(hot: Boolean, whole: Boolean) {
        val hull = 0xDDE6EAL; val deep = 0x3F6F8CL; val brass = 0xC89A40L; val t = now()
        box(0f, 0.62f, 0f, 1.75f, 0.3f, 0.52f, 0f, hull); box(0f, 0.36f, 0f, 1.5f, 0.12f, 0.36f, 0f, deep); box(1.98f, 0.58f, 0f, 0.42f, 0.2f, 0.36f, 0f, hull); box(2.42f, 0.54f, 0f, 0.2f, 0.1f, 0.18f, 0f, brass)
        lit { box(1.0f, 0.98f, 0f, 0.5f, 0.17f, 0.34f, 0f, 0x6AC8F0L, if (whole) 0.55f else 0.1f) }; box(0.35f, 1.0f, 0f, 0.24f, 0.18f, 0.38f, 0f, brass)
        for (s in intArrayOf(-1, 1)) {
            if (whole || s == 1) { box(-0.35f, 0.62f, 1.05f * s, 0.75f, 0.06f, 0.62f, 0f, deep); box(-0.6f, 0.64f, 1.85f * s, 0.5f, 0.05f, 0.3f, 0f, hull); box(-0.72f, 0.72f, 2.18f * s, 0.62f, 0.12f, 0.05f, 0f, brass) }
            else box(-1.1f, 0.3f, 1.5f * s, 0.6f, 0.05f, 0.5f, 0.5f, deep)
            box(-1.55f, 0.62f, 0.5f * s, 0.42f, 0.2f, 0.18f, 0f, brass)
            lit { box(-2.02f, 0.62f, 0.5f * s, 0.07f + (if (hot) 0.35f + 0.1f * sin(t * 40f + s) else 0f), 0.13f, 0.12f, 0f, if (hot) 0xFFB050L else 0x7AD8FFL, if (whole) 1f else 0f) }
            if (!hot && whole) box(0.2f, 0.12f, 0.45f * s, 0.9f, 0.05f, 0.07f, 0f, brass)
        }
        box(-1.4f, 1.12f, 0f, 0.38f, 0.32f, 0.05f, 0.45f, deep); lit { box(-1.68f, 1.42f, 0f, 0.05f, 0.05f, 0.05f, t, 0xFFE8A0L, if (whole) 1f else 0f) }
    }

    /** As long as a street: a timbered hull, brass ribs, and sails of light. */
    fun longthread(hot: Boolean, landed: Boolean) {
        val wood = 0x8A5E38L; val pale = 0xEDE6D6L; val brass = 0xD0A048L; val deep = 0x2E4A6AL; val t = now()
        box(0f, 0.8f, 0f, 3.4f, 0.42f, 0.95f, 0f, wood); box(0f, 1.3f, 0f, 3.1f, 0.14f, 1.02f, 0f, pale); box(0f, 0.34f, 0f, 2.7f, 0.16f, 0.6f, 0f, deep)
        box(3.7f, 0.95f, 0f, 0.55f, 0.32f, 0.66f, 0.14f, wood); box(4.35f, 1.1f, 0f, 0.35f, 0.18f, 0.36f, 0.3f, pale); box(4.8f, 1.25f, 0f, 0.28f, 0.07f, 0.1f, 0.4f, brass)
        lit { box(1.9f, 1.72f, 0f, 0.7f, 0.3f, 0.55f, 0f, 0x7AD0F4L, 0.5f) }; box(1.0f, 1.78f, 0f, 0.3f, 0.36f, 0.62f, 0f, wood); box(-0.6f, 1.66f, 0f, 1.2f, 0.24f, 0.7f, 0f, wood); box(-0.6f, 1.95f, 0f, 1.3f, 0.06f, 0.8f, 0f, 0x7A2E2AL)
        for (i in -3..3) box(i * 0.95f, 0.85f, 0f, 0.07f, 0.52f, 1.02f, 0f, brass)
        for (s in intArrayOf(-1, 1)) {
            for (i in 0..4) lit { box(-1.6f + i * 0.8f, 0.95f, 0.98f * s, 0.1f, 0.1f, 0.02f, 0f, 0xFFE0A0L, 1f) }
            // sails of light, furled on the ground
            val k = if (landed && !hot) 0.35f else 1f
            box(-0.2f, 1.0f, (1.0f + 0.9f * k) * s, 0.12f, 0.06f, 0.95f * k, 0f, brass); lit { box(-0.6f, 1.02f, (1.1f + 1.0f * k) * s, 0.75f * k + 0.1f, 0.025f, 1.0f * k, 0f, 0x8AE8FFL, 0.45f + 0.1f * sin(t * 2f + s)) }
            box(-3.3f, 0.85f, 0.75f * s, 0.6f, 0.3f, 0.28f, 0f, brass)
            lit { box(-3.98f, 0.85f, 0.75f * s, 0.1f + (if (hot) 0.6f + 0.15f * sin(t * 37f + s) else 0f), 0.2f, 0.18f, 0f, if (hot) 0xFFC060L else 0x7AD8FFL, 1f) }
            if (landed) box(0.3f, 0.09f, 0.7f * s, 2.0f, 0.09f, 0.1f, 0f, brass)
        }
        // the Loomdrive: a ring that never quite stops
        for (i in 0 until 8) { val a = i * 0.785f + t * (if (hot) 5f else 0.8f); lit { box(-2.3f, 1.05f + sin(a) * 1.25f, cos(a) * 1.25f, 0.12f, 0.16f, 0.16f, 0f, if (i % 2 == 0) 0xFFE8A0L else 0xC08AFFL, 0.8f) } }
        box(-3.0f, 2.0f, 0f, 0.5f, 0.55f, 0.06f, 0.4f, 0x7A2E2AL)
    }

    // ------------------------------------------------------------------ out in space
    /** Everything solid that floats: your ship, rocks, black ships, stations, wrecks, whales, sparks of light. */
    fun space(s: Space, o: FloatList, cam: FloatArray, hidden: (Float, Float, Float) -> Boolean) {
        Models.out = o; o.clear(); val t = now()
        val warp = s.warpT > 0f
        fly(s.x, s.y, s.z, s.yaw, s.pitch, s.roll, 1f, 1f); if (s.v.tier >= 4) Orbital.everhome(s.speed > 60f || warp, t) else if (s.v.tier == 3) Orbital.lodestar(s.speed > 60f || warp, t) else if (s.v.tier >= 2) { longthread(s.speed > 60f || warp, false) } else wren(s.speed > 60f || warp, true)
        if (warp) return
        for (k in s.rocks) { if (far(cam, k.x, k.y, k.z, 900f) || hidden(k.x, k.y, k.z)) continue
            begin(k.x, k.y, k.z, t * k.spin * 0.5f + k.r, 1f, 0f, t * k.spin * 0.3f + k.r * 3f, 1f); val c = when (k.ore) { 0 -> 0x9A7A62L; 1 -> 0x7A8AA0L; 2 -> 0x5A5452L; else -> 0x8A7AA0L }; val q = k.r * 0.62f
            box(0f, 0f, 0f, q, q * 0.82f, q * 0.9f, 0.3f, c); box(q * 0.4f, q * 0.3f, -q * 0.2f, q * 0.75f, q * 0.6f, q * 0.8f, 1.1f, shade(c, 0.86f)); box(-q * 0.45f, -q * 0.2f, q * 0.3f, q * 0.6f, q * 0.75f, q * 0.62f, 0.7f, shade(c, 1.1f))
            lit { val gc = when (k.ore) { 0 -> 0xFF9A5AL; 1 -> 0x9AF0FFL; 2 -> 0xFFD08AL; else -> 0xE08AFFL }; box(q * 0.75f, q * 0.62f, q * 0.3f, q * 0.13f, q * 0.13f, q * 0.13f, 0.6f, gc, 0.9f); box(-q * 0.6f, q * 0.5f, -q * 0.62f, q * 0.1f, q * 0.16f, q * 0.1f, 0.2f, gc, 0.9f) } }
        for (e in s.foes) { val ex = s.x - e.x; val ez = s.z - e.z; val ey = s.y - e.y; fly(e.x, e.y, e.z, e.yaw, atan2(ey, sqrt(ex * ex + ez * ez)), sin(e.t * 0.9f + e.seed) * 0.5f, 1f, if (e.big) 2.1f else 1.35f); if (e.kind >= 2) { fly(e.x, e.y, e.z, e.yaw, 0f, 0f, 1f, Space.size(e)); capital(e.col, e.nodes, e.hurt > 0f, e.kind == 3, t) } else if (e.col != 0xFF3A6AL) fighter(e.col, true, t) else shear(e.hurt > 0f, t + e.t) }
        for (e in s.wing) { val v = sqrt(e.vx * e.vx + e.vz * e.vz); fly(e.x, e.y, e.z, atan2(e.vz, e.vx), atan2(e.vy, v), sin(e.t * 0.8f + e.seed) * 0.4f, 1f, 0.95f); fighter(if (e.hurt > 0f) 0xFFFFFFL else e.col, true, t + e.t) }
        for (b in s.bodies) { if (far(cam, b.x, b.y, b.z, 2400f) || hidden(b.x, b.y, b.z)) continue
            when (b.kind) { Orb.STATION -> station(b, t); Orb.HULK -> hulk(b, t); Orb.POST -> Orbital.draw(s, b, t, hidden); Orb.LAMP -> { fly(b.x, b.y, b.z, 0.7f + sin(t * 0.3f) * 0.4f, sin(t * 0.21f) * 0.3f, t * 0.1f, 1f, 1.1f); wren(false, true); lit { box(0f, 2.4f, 0f, 0.4f, 0.4f, 0.4f, t, if ((t % 3f).let { it < 0.9f || it in 1.3f..1.6f || it in 2f..2.3f }) 0xFFF0A0L else 0x4A4030L, 1f) } }; Orb.WHALE -> for (k in 0 until 3) whale(b, k, t) } }
        for (l in s.traffic()) { if (far(cam, l.x, l.y, l.z, 1500f) || hidden(l.x, l.y, l.z)) continue; fly(l.x, l.y, l.z, l.yaw, l.pitch, sin(t * 0.6f + l.ship.id) * 0.06f, 1f, 1.5f); vessel(l.ship, true, false); lit { for (k in 1..5) box(-4f - k * 1.6f, 0.9f, 0f, 0.6f, 0.05f + 0.02f * k, 0.05f + 0.02f * k, 0f, l.ship.kind.color and 0xFFFFFF, 0.9f - k * 0.13f) } }
        for (h in s.shots) { val l = sqrt(h.vx * h.vx + h.vz * h.vz); fly(h.x, h.y, h.z, atan2(h.vz, h.vx), atan2(h.vy, l), 0f, 1f, 1f); if (h.boom > 0f) { box(0f, 0f, 0f, 1.1f, 0.26f, 0.26f, 0f, 0xE4E8ECL, 0.6f); box(-1.4f, 0f, 0f, 0.7f, 0.3f, 0.3f, t * 9f, 0xFFB050L, 1f) } else if (h.mine) box(0f, 0f, 0f, 1.7f, 0.09f, 0.09f, 0f, if (h.friend) 0x7AE8FFL else 0xFFE8A0L, 1f) else { box(0f, 0f, 0f, 0.55f, 0.34f, 0.34f, 0f, 0xE040FFL, 1f); box(0f, 0f, 0f, 0.3f, 0.18f, 0.18f, 0f, 0xFFFFFFL, 1f) } }
        for (l in s.loot) { begin(l.x, l.y, l.z, t * 2f, 1f, 0f, 0f, 1f); val c = if (l.id == I.SILVER) 0xFFE8A0L else I.def(l.id).color and 0xFFFFFF; box(0f, 0f, 0f, 0.38f, 0.38f, 0.38f, 0.785f, c, 0.7f) }
    }
    private fun far(c: FloatArray, x: Float, y: Float, z: Float, d: Float) = (x - c[0]) * (x - c[0]) + (y - c[1]) * (y - c[1]) + (z - c[2]) * (z - c[2]) > d * d

    /** Small, quick, and flown by somebody you know. */
    fun fighter(col: Long, hot: Boolean, t: Float) {
        box(0.2f, 0f, 0f, 1.5f, 0.26f, 0.34f, 0f, 0xE4E8ECL); box(1.95f, -0.03f, 0f, 0.42f, 0.15f, 0.2f, 0f, 0xE4E8ECL); box(2.45f, -0.05f, 0f, 0.2f, 0.07f, 0.09f, 0f, col); box(-0.2f, 0.27f, 0f, 0.9f, 0.05f, 0.36f, 0f, col); lit { box(0.75f, 0.32f, 0f, 0.42f, 0.17f, 0.22f, 0f, 0x7AD0F4L, 0.5f) }
        for (s in intArrayOf(-1, 1)) { box(-0.45f, -0.02f, 0.95f * s, 0.62f, 0.05f, 0.68f, 0f, col); box(-0.75f, 0.02f, 1.7f * s, 0.55f, 0.16f, 0.09f, 0f, 0xE4E8ECL); box(0.15f, -0.05f, 1.7f * s, 0.6f, 0.04f, 0.04f, 0f, 0x3A3E4AL); box(-1.0f, 0.55f, 0.28f * s, 0.35f, 0.34f, 0.04f, -0.3f, col); box(-1.35f, 0f, 0.3f * s, 0.28f, 0.2f, 0.18f, 0f, 0x4A4E5AL)
            lit { box(-1.68f, 0f, 0.3f * s, 0.07f + (if (hot) 0.5f + 0.15f * sin(t * 31f + s) else 0f), 0.14f, 0.13f, 0f, if (hot) 0x9AE8FFL else 0x4A7A9AL, 1f); box(-0.75f, 0.2f, 1.72f * s, 0.08f, 0.03f, 0.04f, 0f, if (s > 0) 0x7AFF9AL else 0xFF7A6AL, 1f) } }
    }
    /** The big ones. Length, engines, and a row of lights nobody's sitting behind. [on] says which of its shield lamps are still lit. */
    fun capital(col: Long, on: IntArray, hurt: Boolean, great: Boolean, t: Float) {
        val k = if (hurt) 0x5A5468L else 0x2E283EL; val m = if (hurt) 0x6A6478L else 0x443E5AL
        box(4f, 0f, 0f, 20f, 3f, 4f, 0f, k); box(27f, -0.4f, 0f, 5f, 1.9f, 2.6f, 0f, m); box(34f, -0.6f, 0f, 3.5f, 0.9f, 1.3f, 0f, k); box(-18f, 0.4f, 0f, 5f, 3.8f, 5.4f, 0f, m); box(-6f, 4.2f, 0f, 7f, 1.6f, 2.6f, 0f, m); box(-8f, 6.8f, 0f, 2.6f, 1.5f, 1.6f, 0f, k); box(2f, -3.8f, 0f, 14f, 1.1f, 2.2f, 0f, m)
        for (s in intArrayOf(-1, 1)) { for (i in 0..3) box(16f - i * 9f, 0f, 7.5f * s, 3.2f - i * 0.3f, 0.5f, 4f + i * 0.7f, 0f, if (i % 2 == 0) m else k); box(-4f, 0f, (if (great) 14.5f else 12f) * s, 15f, 0.8f, 0.8f, 0f, k); box(14f, 0f, (if (great) 14.5f else 12f) * s, 6f, 0.4f, 0.4f, 0f, m)
            lit { box(-23.4f, 0.6f, 2.8f * s, 0.7f, 2f, 1.8f, 0f, col, 1f); box(4f, 1.3f, 4.05f * s, 17f, 0.2f, 0.06f, 0f, col, 0.9f); box(4f, 3.05f, 3.9f * s, 19f, 0.08f, 0.12f, 0f, col, 0.7f); box(-4f, 0.85f, (if (great) 14.5f else 12f) * s, 14.5f, 0.06f, 0.3f, 0f, col, 0.8f); for (i in 0 until 6) box(-12f + i * 5f, 0.2f, 4.06f * s, 0.7f, 0.3f, 0.05f, 0f, if ((i + (t * 1.5f).toInt()) % 3 == 0) 0xFFE0A0L else col, 1f) } }
        lit { box(-5.4f, 6.9f, 0f, 0.1f, 0.5f, 1.2f, 0f, col, 1f); box(37.8f, -0.6f, 0f, 0.4f, 0.3f, 0.5f, t * 2f, 0xFFFFFFL, 1f) }
        for (i in on.indices) { val q = Space.node(i); val up = on[i] > 0; box(q[0], q[1] - 0.9f * (if (q[1] > 0) 1f else -1f), q[2], 0.9f, 1.2f, 0.9f, 0f, m); if (up) lit { val z = 1.25f + 0.12f * sin(t * 4f + i); box(q[0], q[1] + 0.9f * (if (q[1] > 0) 1f else -1f), q[2], z, z, z, t + i, 0x7AE8FFL, 1f); box(q[0], q[1] + 0.9f * (if (q[1] > 0) 1f else -1f), q[2], z * 0.8f, z * 1.3f, z * 0.8f, -t, 0xE0FAFFL, 1f) } else box(q[0], q[1] + 0.5f * (if (q[1] > 0) 1f else -1f), q[2], 0.7f, 0.5f, 0.7f, 0.4f, 0x14121AL) }
    }
    private fun shear(hurt: Boolean, t: Float) {
        val k = if (hurt) 0xFFFFFFL else 0x17141EL; val open = 0.24f + 0.12f * sin(t * 3f)
        for (s in intArrayOf(-1, 1)) { box(0.9f, 0f, s * open * 1.4f, 1.7f, 0.1f, 0.2f, 0f, k); box(2.7f, 0f, s * open * 0.7f, 0.55f, 0.07f, 0.1f, 0f, 0x4A4458L); box(-1.3f, 0f, s * 0.75f, 0.5f, 0.12f, 0.12f, 0f, k); box(-1.3f, 0f, s * 1.15f, 0.5f, 0.12f, 0.12f, 0f, k); box(-1.75f, 0f, s * 0.95f, 0.12f, 0.12f, 0.3f, 0f, k); box(-0.85f, 0f, s * 0.95f, 0.12f, 0.12f, 0.3f, 0f, k)
            lit { box(1.1f, 0.12f, s * open * 1.4f, 1.3f, 0.02f, 0.04f, 0f, 0xD03AFFL, 1f) } }
        lit { box(-0.35f, 0.1f, 0f, 0.26f, 0.2f, 0.26f, t, 0xFF3A6AL, 1f) }
    }

    /** A ring of lamps, turning slowly, painted in the colors of whoever keeps it. */
    private fun station(b: Orb, t: Float) {
        val r = b.race ?: Race.COGNI; val a0 = t * 0.12f
        begin(b.x, b.y, b.z, b.seed % 7 * 0.9f, 1f, 0f, a0, 1f)
        box(0f, 0f, 0f, 5.5f, 2.4f, 2.4f, 0f, shade(r.skin, 0.8f)); box(6.4f, 0f, 0f, 1.4f, 1.5f, 1.5f, 0f, 0x4A4A52L); box(-6.4f, 0f, 0f, 1.6f, 1.7f, 1.7f, 0f, shade(r.trim, 0.7f)); box(0f, 0f, 0f, 0.7f, 16f, 0.6f, 0f, 0x6A6A74L); box(0f, 0f, 0f, 0.7f, 0.6f, 16f, 0f, 0x6A6A74L)
        lit { box(7.9f, 0f, 0f, 0.2f, 1f, 1f, 0f, 0xFFE8A0L, 1f); for (k in -2..2) box(k * 2f, 2.45f, 0f, 0.4f, 0.1f, 1.2f, 0f, 0xFFE0A0L, 0.9f) }
        // the ring itself, plate by plate
        for (k in 0 until 20) { val a = a0 + k * 0.31416f; begin(b.x, b.y, b.z, b.seed % 7 * 0.9f, 1f, 0f, a, 1f); box(0f, 16.5f, 0f, 1.7f, 0.75f, 2.7f, 0f, if (k % 2 == 0) r.skin else shade(r.skin, 0.72f)); lit { box(1.75f, 16.5f, 0f, 0.05f, 0.28f, 1.5f, 0f, if (k % 5 == 0) r.trim else 0xFFE8B0L, 1f); box(-1.75f, 16.5f, 0f, 0.05f, 0.28f, 1.5f, 0f, r.trim, 1f) } }
    }
    private fun hulk(b: Orb, t: Float) {
        fly(b.x, b.y, b.z, b.seed % 6 + t * 0.02f, 0.35f, t * 0.05f, 1f, 1f); val c = 0x5A564EL
        box(0f, 0f, 0f, 9f, 2f, 2.6f, 0f, c); box(-4f, 2.6f, 0f, 2.6f, 1f, 1.8f, 0f, shade(c, 0.8f)); box(10f, 0.4f, 0.6f, 2f, 1.2f, 1.6f, 0.3f, shade(c, 0.9f)); for (k in -3..3) box(k * 2.4f, 0f, 0f, 0.25f, 2.3f, 2.9f, 0f, 0x7A6A4AL)
        box(3f, 0.6f, 4.4f, 2.6f, 0.15f, 2f, 0.2f, shade(c, 0.7f)); box(-2f, -1f, -5.6f, 1.6f, 0.15f, 1.4f, 0.9f, shade(c, 0.7f)); box(5f, 3.2f, -2f, 0.9f, 0.7f, 0.3f, 1f, shade(c, 0.75f))
        lit { box(-9.4f, 0f, 0f, 0.4f, 0.5f, 0.5f, 0f, 0x3A6A7AL, 0.35f + 0.25f * sin(t * 1.3f)) }
    }
    /** They're enormous. They're quiet, and then they aren't. */
    private fun whale(b: Orb, k: Int, t: Float) {
        val sc = floatArrayOf(1f, 0.72f, 0.34f)[k]; val ox = floatArrayOf(0f, -26f, 9f)[k]; val oz = floatArrayOf(0f, 22f, 15f)[k]; val oy = floatArrayOf(0f, 6f, -5f)[k] + sin(t * 0.35f + k) * 2.5f; val yw = b.seed % 6 + sin(t * 0.08f) * 0.3f
        fly(b.x + ox, b.y + oy, b.z + oz, yw, sin(t * 0.35f + k + 1f) * 0.12f, sin(t * 0.2f + k) * 0.15f, 1f, sc)
        val skin = 0x2C4A86L; val belly = 0x9AB8E8L; val w = t * 0.8f + k
        for (i in 0..8) { val x = 13f - i * 3.4f; val q = sin(3.0f * (i + 1.2f) / 10.4f); val y = sin(w - i * 0.55f) * i * 0.24f; val r = 4.6f * q + 0.5f; box(x, y, 0f, 1.95f, r * 0.8f, r, 0f, skin); box(x, y - r * 0.45f, 0f, 1.85f, r * 0.5f, r * 0.86f, 0f, belly)
            lit { if (i in 1..6) for (s in intArrayOf(-1, 1)) box(x, y + r * 0.35f, s * r * 1.0f, 0.42f, 0.34f, 0.12f, 0f, 0x9AF0FFL, 0.7f + 0.3f * sin(t * 1.4f - i * 0.7f)) } }
        val ty = sin(w - 9 * 0.55f) * 2.3f; for (s in intArrayOf(-1, 1)) { box(-17.6f, ty, s * 3.2f, 1.6f, 0.4f, 3.2f, 0f, skin); box(6f, -2.2f + sin(w + 1f) * 1.2f, s * 6.8f, 1.7f, 0.35f, 3.4f, 0f, skin); box(12.9f, 0.3f, s * 2.45f, 0.42f, 0.42f, 0.25f, 0f, 0x0A0A12L); lit { box(13.1f, 0.5f, s * 2.66f, 0.14f, 0.14f, 0.1f, 0f, 0xFFFFFFL, 1f) } }
    }

    // ------------------------------------------------------------------ peoples
    fun people(m: Mob, race: Race) {
        val t = now(); val look = m.npc?.look ?: m.id; val sp = sqrt(m.vx * m.vx + m.vz * m.vz); val sw = sin(m.walkPhase * 2.2f) * min(0.7f, sp * 0.2f); val idle = sin(t * 1.4f + look % 17) * 0.02f
        val tint = 0.86f + (look % 7) * 0.045f; val skin = shade(race.skin, tint); val trim = race.trim; val alt = if (m.coat >= 0 && look % 4 != 0) shade(m.coat, 0.8f + (look % 5) * 0.08f) else longArrayOf(0x4A4A86L, 0x7A3A5AL, 0x2E6A6AL, 0x8A6A2EL, 0x4A6A3AL)[(look shr 3) % 5]
        when (race) {
            Race.SELENAI -> {
                box(0f, 0.62f, 0f, 0.13f, 0.62f, 0.2f, sw * 0.12f, alt); box(0f, 0.12f, 0f, 0.18f, 0.12f, 0.26f, 0f, shade(alt, 0.8f)); box(0f, 1.42f, 0f, 0.1f, 0.3f, 0.19f, 0f, shade(alt, 1.2f))
                limb(0f, 1.66f, -0.25f, 0.85f, 0.045f, 0.045f, -sw * 0.8f, skin); limb(0f, 1.66f, 0.25f, 0.85f, 0.045f, 0.045f, sw * 0.8f, skin); box(0f, 1.8f, 0f, 0.05f, 0.1f, 0.05f, 0f, skin)
                box(0.02f, 2.08f + idle, 0f, 0.15f, 0.2f, 0.15f, 0f, skin); box(-0.12f, 2.24f + idle, 0f, 0.12f, 0.1f, 0.1f, -0.5f, skin); for (s in intArrayOf(-1, 1)) box(0.155f, 2.1f + idle, 0.07f * s, 0.02f, 0.05f, 0.045f, 0f, 0x10182AL)
                lit { for (k in 0 until 5) { val a = t * 0.6f + k * 1.257f; box(cos(a) * 0.27f - 0.02f, 2.38f + idle, sin(a) * 0.27f, 0.025f, 0.025f, 0.025f, a, trim, 1f) } }
            }
            Race.GRUMM -> {
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.55f, 0.2f * s, 0.55f, 0.16f, 0.15f, sw * s, shade(skin, 0.8f)); limb(0.02f, 1.25f, 0.52f * s, 0.85f, 0.14f, 0.14f, -sw * 0.7f * s, shade(skin, 0.9f)); box(0f, 1.32f, 0.42f * s, 0.2f, 0.18f, 0.18f, 0.2f, shade(skin, 1.15f)) }
                box(0f, 0.95f, 0f, 0.26f, 0.42f, 0.38f, 0f, skin); box(-0.05f, 1.35f, 0f, 0.24f, 0.14f, 0.34f, 0.1f, shade(skin, 1.1f)); box(0.12f, 1.52f + idle, 0f, 0.17f, 0.15f, 0.19f, 0f, shade(skin, 1.05f))
                lit { val k = 0.7f + 0.3f * sin(t * 2f + look); box(0.265f, 0.98f, 0.05f, 0.01f, 0.22f, 0.03f, 0.3f, trim, k); box(0.265f, 0.85f, -0.13f, 0.01f, 0.1f, 0.025f, -0.6f, trim, k); for (s in intArrayOf(-1, 1)) box(0.29f, 1.55f + idle, 0.08f * s, 0.01f, 0.025f, 0.035f, 0f, 0xFFC060L, 1f) }
                if (look % 3 == 0) box(-0.08f, 1.55f, 0f, 0.12f, 0.06f, 0.22f, 0f, 0x5A8A3AL)
            }
            Race.MYCELLE -> {
                val cap = longArrayOf(0xC05A9AL, 0xD87A3AL, 0x5A8AD0L, 0xC8485AL)[(look shr 2) % 4]
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.28f, 0.09f * s, 0.28f, 0.07f, 0.06f, sw * s, shade(skin, 0.85f)); limb(0f, 0.72f, 0.21f * s, 0.34f, 0.045f, 0.045f, -sw * s, skin) }
                box(0f, 0.52f, 0f, 0.15f, 0.28f, 0.17f, 0f, skin); box(0f, 0.9f + idle, 0f, 0.13f, 0.12f, 0.14f, 0f, skin)
                box(0f, 1.06f + idle, 0f, 0.36f, 0.07f, 0.36f, 0f, cap); box(0f, 1.17f + idle, 0f, 0.26f, 0.07f, 0.26f, 0f, cap); box(0f, 1.26f + idle, 0f, 0.13f, 0.04f, 0.13f, 0f, shade(cap, 1.1f)); for (k in 0 until 4) { val a = k * 1.57f + look; box(cos(a) * 0.23f, 1.15f + idle, sin(a) * 0.23f, 0.05f, 0.03f, 0.05f, 0f, 0xFFF4E0L) }
                for (s in intArrayOf(-1, 1)) box(0.13f, 0.93f + idle, 0.06f * s, 0.012f, 0.035f, 0.022f, 0f, 0x201018L)
            }
            Race.COGNI -> {
                val dark = 0x5A4224L
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.7f, 0.12f * s, 0.7f, 0.055f, 0.055f, sw * s, dark); box(0.04f, 0.04f, 0.12f * s, 0.13f, 0.04f, 0.08f, 0f, skin); limb(0f, 1.34f, 0.34f * s, 0.66f, 0.05f, 0.05f, -sw * 0.8f * s, dark); box(0f, 1.36f, 0.3f * s, 0.09f, 0.09f, 0.08f, 0f, skin) }
                box(0f, 1.05f, 0f, 0.17f, 0.32f, 0.23f, 0f, skin); box(0.175f, 1.1f, 0f, 0.01f, 0.14f, 0.13f, t * 0.4f, dark); lit { box(0.185f, 1.1f, 0f, 0.01f, 0.05f, 0.05f, t, trim, 0.9f) }
                for (k in 0 until 4) box(-0.24f, 1.12f, 0f, 0.03f, 0.24f, 0.05f, 0f, shade(skin, 0.7f)); box(-0.24f, 1.12f + 0.12f * sin(t), 0.12f * cos(t), 0.03f, 0.05f, 0.05f, 0f, trim)
                box(0f, 1.62f, 0f, 0.15f, 0.15f, 0.15f, 0f, shade(skin, 1.08f)); box(0f, 1.8f, 0f, 0.1f, 0.03f, 0.1f, 0f, dark); lit { box(0.155f, 1.63f, 0f, 0.012f, 0.035f, 0.1f, 0f, trim, if (sin(t * 0.7f + look) > 0.985f) 0f else 1f) }; box(0f, 1.9f, 0f, 0.015f, 0.08f, 0.015f, 0f, skin)
            }
            Race.VESHI -> {
                val wing = longArrayOf(0x3A9A8AL, 0xC05A3AL, 0x4A6AC8L, 0xD0A03AL)[(look shr 2) % 4]
                for (s in intArrayOf(-1, 1)) { limb(-0.05f, 0.7f, 0.1f * s, 0.4f, 0.05f, 0.05f, 0.5f + sw * s, shade(wing, 0.7f)); limb(-0.22f + sw * s * 0.2f, 0.36f, 0.1f * s, 0.38f, 0.03f, 0.03f, -0.4f, 0xE8B048L); box(0f, 0.02f, 0.1f * s, 0.12f, 0.02f, 0.07f, 0f, 0xE8B048L)
                    box(-0.12f, 1.02f, 0.25f * s, 0.28f, 0.3f, 0.04f, 0.5f - sw * 0.4f * s, wing); box(-0.32f, 0.8f, 0.26f * s, 0.2f, 0.12f, 0.03f, 0.8f, shade(wing, 0.75f)) }
                box(0f, 1.0f, 0f, 0.17f, 0.3f, 0.19f, -0.2f, wing); box(0.1f, 1.02f, 0f, 0.1f, 0.24f, 0.14f, -0.2f, 0xF4ECD8L); box(-0.42f, 0.72f, 0f, 0.3f, 0.03f, 0.13f, 0.5f, shade(wing, 0.85f))
                box(0.1f, 1.45f + idle, 0f, 0.13f, 0.14f, 0.13f, 0f, wing); box(0.3f, 1.41f + idle, 0f, 0.11f, 0.05f, 0.05f, -0.2f, trim); for (s in intArrayOf(-1, 1)) { box(0.18f, 1.49f + idle, 0.13f * s, 0.04f, 0.04f, 0.012f, 0f, 0xFFF0B0L); box(0.19f, 1.49f + idle, 0.143f * s, 0.02f, 0.02f, 0.01f, 0f, 0x101010L) }
                for (k in 0 until 3) box(-0.02f - k * 0.06f, 1.65f + idle - k * 0.02f, 0f, 0.025f, 0.12f, 0.015f, 0.4f + k * 0.35f, trim)
            }
            Race.LUMEN -> lit {
                val c = longArrayOf(0xB8A0FFL, 0x9AE8FFL, 0xFFD8A0L, 0xFFB0E0L)[(look shr 2) % 4]; val y = 1.05f + sin(t * 1.3f + look % 9) * 0.1f; val pul = 1f + 0.08f * sin(t * 2.2f + look % 5)
                box(0f, y, 0f, 0.1f * pul, 0.34f * pul, 0.1f * pul, 0f, 0xFFFFFFL, 1f); box(0f, y, 0f, 0.17f * pul, 0.22f * pul, 0.17f * pul, 0f, c, 0.85f); box(0f, y + 0.5f, 0f, 0.09f, 0.09f, 0.09f, t, 0xFFFFFFL, 1f)
                for (k in 0 until 6) { val a = t * 0.9f + k * 1.047f; val r = 0.36f + 0.05f * sin(t * 2f + k); box(cos(a) * r, y - 0.1f + sin(t * 1.1f + k * 2f) * 0.22f, sin(a) * r, 0.03f, 0.11f, 0.03f, 0.2f, c, 0.95f) }
                for (k in 0 until 3) box(sin(t * 1.5f + k) * 0.05f, y - 0.5f - k * 0.17f, 0f, 0.05f - k * 0.012f, 0.06f, 0.05f - k * 0.012f, 0f, c, 0.8f - k * 0.2f)
            }
            Race.SKARN -> {      // tall and heavy, white fur, tusks, and a coat with the collar up
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.8f, 0.17f * s, 0.8f, 0.14f, 0.13f, sw * s, 0x5A4A3CL); box(0.05f, 0.06f, 0.17f * s, 0.17f, 0.06f, 0.11f, 0f, 0x3A2E26L); limb(0f, 1.6f, 0.42f * s, 0.86f, 0.12f, 0.12f, -sw * 0.7f * s, skin); box(0f, 1.62f, 0.4f * s, 0.18f, 0.14f, 0.15f, 0.1f, shade(alt, 1.1f)) }
                box(0f, 1.22f, 0f, 0.24f, 0.46f, 0.34f, 0f, alt); box(0.05f, 1.05f, 0f, 0.21f, 0.07f, 0.345f, 0f, 0x3A2E26L); box(-0.05f, 1.72f, 0f, 0.25f, 0.11f, 0.32f, 0f, 0xF2F4F8L)
                box(0.04f, 1.95f + idle, 0f, 0.18f, 0.18f, 0.19f, 0f, skin); box(0.2f, 1.88f + idle, 0f, 0.09f, 0.08f, 0.13f, 0f, shade(skin, 0.86f)); for (s in intArrayOf(-1, 1)) { box(0.3f, 1.86f + idle, 0.1f * s, 0.035f, 0.1f, 0.03f, 0.35f, 0xF8F0DCL); box(0.225f, 2.02f + idle, 0.08f * s, 0.012f, 0.03f, 0.03f, 0f, 0x2A5A8AL); box(-0.02f, 2.12f + idle, 0.17f * s, 0.05f, 0.07f, 0.04f, 0f, shade(skin, 0.9f)) }
                if (look % 3 == 0) for (k in 0 until 3) box(0.12f + k * 0.01f, 1.72f - k * 0.1f + idle, 0f, 0.05f, 0.06f, 0.1f - k * 0.025f, 0.2f, 0xE8ECF2L)
            }
            Race.KESH -> {      // small, wrapped against the dust, and mostly ears
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.42f, 0.09f * s, 0.42f, 0.06f, 0.06f, sw * s, shade(skin, 0.75f)); limb(0f, 0.95f, 0.2f * s, 0.44f, 0.045f, 0.045f, -sw * s, skin) }
                box(0f, 0.68f, 0f, 0.16f, 0.32f, 0.19f, 0f, alt); box(-0.03f, 0.45f, 0f, 0.2f, 0.1f, 0.23f, 0f, shade(alt, 0.85f)); box(0.02f, 0.98f, 0f, 0.17f, 0.06f, 0.18f, 0f, trim); box(-0.17f, 0.85f, 0.1f, 0.03f, 0.22f, 0.05f, -0.15f + sin(t * 2f) * 0.1f, trim)
                box(0.02f, 1.18f + idle, 0f, 0.14f, 0.13f, 0.14f, 0f, skin); box(0.16f, 1.13f + idle, 0f, 0.06f, 0.05f, 0.06f, 0f, shade(skin, 1.1f)); box(0.22f, 1.14f + idle, 0f, 0.015f, 0.02f, 0.025f, 0f, 0x2A1A14L)
                for (s in intArrayOf(-1, 1)) { val tw = if (sin(t * 0.9f + look + s) > 0.93f) 0.25f else 0f; for (k in 0 until 3) box(-0.02f - k * 0.05f - tw * k * 0.2f, 1.34f + k * 0.13f + idle, (0.1f + k * 0.06f) * s, 0.025f, 0.09f, 0.075f - k * 0.018f, 0.25f, if (k == 1) 0xE8B8A0L else skin); box(0.155f, 1.22f + idle, 0.075f * s, 0.012f, 0.045f, 0.035f, 0f, 0x1A1210L); box(0.165f, 1.235f + idle, 0.07f * s, 0.008f, 0.014f, 0.012f, 0f, 0xFFFFFFL) }
            }
            Race.AUREL -> {      // gold, faceted, and never quite touching the floor
                val y = 0.08f + sin(t * 1.1f + look % 9) * 0.04f; val gold = shade(skin, 1.05f); val dark = shade(skin, 0.62f)
                box(0f, 0.5f + y, 0f, 0.12f, 0.3f, 0.12f, 0.785f, dark); box(0f, 0.2f + y, 0f, 0.06f, 0.14f, 0.06f, 0.785f, gold); box(0f, 1.02f + y, 0f, 0.2f, 0.3f, 0.2f, 0f, gold); box(0f, 1.02f + y, 0f, 0.15f, 0.36f, 0.24f, 0f, shade(alt, 1.05f)); box(0f, 1.38f + y, 0f, 0.24f, 0.05f, 0.3f, 0f, dark)
                for (s in intArrayOf(-1, 1)) { val a = -sw * 0.6f * s; limb(0f, 1.34f + y, 0.36f * s, 0.34f, 0.05f, 0.05f, a, gold); box(sin(a) * 0.2f + 0.05f, 0.82f + y, 0.38f * s, 0.05f, 0.14f, 0.05f, 0.3f, dark); box(0.08f, 0.62f + y, 0.38f * s, 0.05f, 0.05f, 0.05f, t * 0.6f, gold) }
                box(0f, 1.7f + y, 0f, 0.15f, 0.19f, 0.15f, 0f, gold); box(0f, 1.7f + y, 0f, 0.19f, 0.11f, 0.11f, 0f, shade(gold, 1.12f)); lit { box(0.195f, 1.72f + y, 0f, 0.01f, 0.025f, 0.09f, 0f, trim, 1f); for (k in 0 until 3) { val a = t * 0.7f + k * 2.094f; box(cos(a) * 0.3f, 2.02f + y + sin(t + k) * 0.03f, sin(a) * 0.3f, 0.035f, 0.035f, 0.035f, a, trim, 0.9f) } }
            }
            Race.THRENN -> {      // bark, moss and antlers
                val moss = 0x6A9A48L; for (s in intArrayOf(-1, 1)) { limb(0f, 0.95f, 0.13f * s, 0.95f, 0.07f, 0.07f, sw * s, shade(skin, 0.8f)); box(0.05f, 0.04f, 0.13f * s, 0.14f, 0.035f, 0.1f, 0f, shade(skin, 0.7f)); limb(0f, 1.62f, 0.3f * s, 1.0f, 0.05f, 0.05f, -sw * 0.8f * s, skin); box(0f, 1.62f, 0.27f * s, 0.12f, 0.08f, 0.1f, 0f, moss) }
                box(0f, 1.28f, 0f, 0.15f, 0.38f, 0.2f, 0f, skin); box(0.03f, 1.08f, 0f, 0.15f, 0.2f, 0.215f, 0f, alt); box(0.15f, 1.36f, 0.05f, 0.01f, 0.18f, 0.02f, 0.2f, shade(skin, 0.6f)); box(-0.1f, 1.42f, 0f, 0.09f, 0.2f, 0.19f, 0f, moss)
                box(0.02f, 1.86f + idle, 0f, 0.13f, 0.19f, 0.13f, 0f, skin); box(0.12f, 1.75f + idle, 0f, 0.03f, 0.13f, 0.07f, 0.1f, moss); lit { for (s in intArrayOf(-1, 1)) box(0.155f, 1.92f + idle, 0.055f * s, 0.01f, 0.025f, 0.03f, 0f, 0xD8F08AL, 0.9f) }
                for (s in intArrayOf(-1, 1)) { box(-0.02f, 2.14f + idle, 0.13f * s, 0.025f, 0.13f, 0.025f, -0.1f, 0xA08A60L); box(-0.05f, 2.3f + idle, 0.21f * s, 0.022f, 0.12f, 0.022f, -0.3f, 0xA08A60L); box(0.07f, 2.26f + idle, 0.17f * s, 0.09f, 0.02f, 0.02f, 0.5f, 0xA08A60L); if (look % 2 == 0) box(-0.08f, 2.43f + idle, 0.23f * s, 0.05f, 0.04f, 0.05f, 0f, if (look % 3 == 0) 0xE89AB8L else trim) }
            }
            Race.VASK -> {      // four arms and a helmet that's never been seen off
                val plate = shade(alt, 0.75f); for (s in intArrayOf(-1, 1)) { limb(0f, 0.86f, 0.14f * s, 0.86f, 0.1f, 0.1f, sw * s, 0x3A2420L); box(0.05f, 0.05f, 0.14f * s, 0.16f, 0.05f, 0.09f, 0f, 0x2A1C1AL); limb(0f, 1.5f, 0.32f * s, 0.7f, 0.075f, 0.075f, -sw * 0.8f * s, skin); limb(0.03f, 1.18f, 0.27f * s, 0.56f, 0.06f, 0.06f, sw * 0.6f * s - 0.35f, shade(skin, 0.88f)); box(0f, 1.56f, 0.32f * s, 0.14f, 0.09f, 0.12f, 0f, trim) }
                box(0f, 1.2f, 0f, 0.18f, 0.36f, 0.24f, 0f, plate); box(0.17f, 1.28f, 0f, 0.03f, 0.2f, 0.15f, 0f, trim); box(0f, 0.88f, 0f, 0.19f, 0.06f, 0.25f, 0f, 0x2A1C1AL)
                box(0f, 1.78f + idle, 0f, 0.17f, 0.17f, 0.16f, 0f, 0x4A4648L); box(0.15f, 1.7f + idle, 0f, 0.06f, 0.09f, 0.1f, 0f, 0x35323AL); box(-0.02f, 1.98f + idle, 0f, 0.15f, 0.07f, 0.035f, 0f, trim); lit { box(0.175f, 1.81f + idle, 0f, 0.01f, 0.022f, 0.11f, 0f, 0xFF7A3AL, 0.95f) }
            }
            Race.ORRIN -> {      // people, near enough: sea-boots, a long coat, and a knitted cap
                val face = shade(longArrayOf(0xE0B898L, 0xB88860L, 0x8A5E40L, 0xF0D0B4L, 0x6A4630L)[(look shr 4) % 5], 1f); val hair = longArrayOf(0x3A2A1EL, 0x8A5A2AL, 0xC8B8A0L, 0x1E1A1CL, 0x9A3A22L)[(look shr 6) % 5]
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.8f, 0.11f * s, 0.8f, 0.08f, 0.08f, sw * s, 0x3A4048L); box(0.03f, 0.16f, 0.11f * s, 0.11f, 0.16f, 0.09f, sw * 0.3f * s, 0x2A2622L); limb(0f, 1.42f, 0.27f * s, 0.62f, 0.065f, 0.065f, -sw * 0.9f * s, alt) }
                box(0f, 1.1f, 0f, 0.15f, 0.34f, 0.21f, 0f, alt); box(-0.03f, 0.74f, 0f, 0.16f, 0.12f, 0.22f, 0f, shade(alt, 0.85f)); box(0.15f, 1.12f, 0f, 0.01f, 0.28f, 0.03f, 0f, 0xE8D8A8L); box(0f, 1.42f, 0f, 0.13f, 0.05f, 0.14f, 0f, trim)
                box(0.01f, 1.62f + idle, 0f, 0.14f, 0.15f, 0.13f, 0f, face); box(-0.05f, 1.64f + idle, 0f, 0.11f, 0.15f, 0.145f, 0f, hair); box(0f, 1.78f + idle, 0f, 0.15f, 0.06f, 0.145f, 0f, if (look % 3 == 0) trim else shade(alt, 1.2f)); if (look % 5 == 1) box(0.1f, 1.52f + idle, 0f, 0.06f, 0.08f, 0.11f, 0f, hair)
                for (s in intArrayOf(-1, 1)) box(0.152f, 1.65f + idle, 0.055f * s, 0.008f, 0.022f, 0.018f, 0f, 0x1A1A20L)
            }
        }
        if (m.attend > 0f || m.npc?.following == true) return
    }

    /** What they carry when they've come to fight, whoever they are: something long, something flat, and the colors. */
    fun arms(m: Mob, race: Race, modern: Boolean) {
        val coat = if (m.coat >= 0) m.coat else race.trim; val r = m.attackAnim; val top = when (race) { Race.KESH, Race.MYCELLE -> 0.78f; Race.SKARN, Race.SELENAI, Race.THRENN -> 1.18f; else -> 1f }; val wide = if (race == Race.GRUMM || race == Race.SKARN) 0.62f else 0.4f
        if (modern || m.archer && race != Race.KESH) { box(0.42f, 1.18f * top, wide * 0.5f, 0.38f, 0.045f, 0.05f, 0f, 0x2A2E38L); lit { box(0.8f, 1.18f * top, wide * 0.5f, 0.03f, 0.03f, 0.03f, 0f, coat, 1f) } }
        else { val a = -0.15f - r * 0.9f; box(0.3f + r * 0.5f, 1.15f * top, wide, 0.03f, 1.0f * top, 0.03f, a, 0x6A4A2AL); box(0.3f + r * 1.2f + sin(-a) * 1.05f, (1.15f + cos(a) * 1.05f) * top, wide, 0.04f, 0.14f, 0.05f, a, 0xD8DCE0L); box(0.3f, 0.98f * top, -wide, 0.035f, 0.28f * top, 0.22f, 0f, coat); box(0.34f, 0.98f * top, -wide, 0.02f, 0.08f, 0.07f, 0f, race.trim) }
        if (m.champion) { box(-0.22f, 1.75f, 0f, 0.025f, 1.0f, 0.025f, 0f, 0x6A4A2AL); val t = now(); for (k in 0 until 4) box(-0.44f - k * 0.2f, 2.5f + sin(t * 4f - k * 0.8f) * 0.05f, 0f, 0.11f, 0.24f, 0.02f, 0f, if (k % 2 == 0) coat else race.trim) }
    }

    // ------------------------------------------------------------------ animals nobody has named yet (the game does it for you)
    fun critter(m: Mob) {
        val g = m.genome ?: return; val t = now() + m.hoverPhase
        if (g.role == Genome.FLYER) {
            val fl = sin(t * 7f) * 0.6f; box(0f, 0.2f, 0f, g.len * 0.55f, 0.07f, 0.08f, 0f, g.c1); box(g.len * 0.6f, 0.24f, 0f, 0.08f, 0.07f, 0.07f, 0f, g.c2)
            for (s in intArrayOf(-1, 1)) for (k in 0 until 1 + g.segs) { box(0.02f - k * 0.1f, 0.22f + sin(fl) * (0.09f + k * 0.12f), s * (0.18f + k * 0.2f), 0.16f - k * 0.02f, 0.012f, 0.11f, 0f, if (k % 2 == 0) g.c2 else g.c1, if (g.glow) 0.5f else 0f) }
            if (g.tail > 0.2f) box(-g.len * 0.7f - g.tail * 0.2f, 0.2f, 0f, g.tail * 0.3f, 0.015f, 0.05f, 0f, g.c1); lit { box(g.len * 0.6f + 0.075f, 0.26f, 0f, 0.012f, 0.02f, 0.05f, 0f, g.eye, 0.9f) }
            return
        }
        val hunter = g.role == Genome.HUNTER; val sw = sin(m.walkPhase * 2.4f) * 0.55f; val h = g.leg + g.tall * 0.5f; val rear = m.attackAnim * 0.25f
        // legs, in pairs down the body
        val pairs = max(1, g.legs / 2); for (i in 0 until pairs) { val fx = if (pairs == 1) 0f else g.len * (0.85f - 1.7f * i / (pairs - 1)); val ph = if (i % 2 == 0) 1f else -1f; for (s in intArrayOf(-1, 1)) limb(fx, g.leg + 0.05f, s * g.wide * (if (g.legs >= 6) 1.25f else 0.8f), g.leg + 0.05f, if (g.legs >= 6) 0.035f else 0.06f, if (g.legs >= 6) 0.035f else 0.06f, sw * ph * s, shade(g.c1, 0.72f)) }
        // body, one to three soft segments
        for (i in 0 until g.segs) { val x = if (g.segs == 1) 0f else g.len * (0.6f - 1.2f * i / (g.segs - 1)); val k = if (g.segs == 1) 1f else 0.95f - 0.12f * i; box(x, h + g.tall * 0.5f + sin(t * 2f + i) * 0.01f, 0f, g.len / g.segs * 1.12f, g.tall * k, g.wide * k, 0f, if (i % 2 == 0) g.c1 else shade(g.c1, 1.12f)); if (g.spots) lit { box(x, h + g.tall * (0.5f + k), g.wide * 0.35f, 0.06f, 0.015f, 0.05f, 0f, g.c2, if (g.glow) 0.9f else 0.25f); box(x - 0.09f, h + g.tall * (0.5f + k), -g.wide * 0.4f, 0.045f, 0.015f, 0.06f, 0f, g.c2, if (g.glow) 0.9f else 0.25f) } }
        for (i in 0 until g.fins) box(g.len * (0.3f - i * 0.45f), h + g.tall * 1.65f, 0f, 0.13f, g.tall * 0.55f, 0.025f, 0.5f, g.c2, if (g.glow) 0.5f else 0f)
        // neck, head, eyes, whatever's on top
        val nx = g.len + 0.03f; val ny = h + g.tall * 0.7f; if (g.neck > 0.1f) box(nx + g.neck * 0.25f, ny + g.neck * 0.5f, 0f, 0.07f, g.neck * 0.55f, 0.07f, -0.4f, shade(g.c1, 0.92f))
        val hx = nx + g.neck * 0.5f + g.head * 0.6f + rear; val hy = ny + g.neck + sin(t * 1.6f) * 0.015f
        box(hx, hy, 0f, g.head * 1.1f, g.head * 0.8f, g.head * 0.9f, 0f, shade(g.c1, 1.06f)); box(hx + g.head * 1.0f, hy - g.head * 0.35f, 0f, g.head * 0.5f, g.head * 0.35f, g.head * 0.6f, 0f, shade(g.c1, 0.85f))
        lit { val ex = hx + g.head * 1.12f; val e = if (hunter) 1f else 0.6f; when (g.eyes) { 1 -> box(ex, hy + g.head * 0.25f, 0f, 0.015f, g.head * 0.32f, g.head * 0.32f, 0f, g.eye, e); 2 -> for (s in intArrayOf(-1, 1)) box(ex, hy + g.head * 0.25f, s * g.head * 0.45f, 0.015f, 0.035f, 0.035f, 0f, g.eye, e); 3 -> for (s in -1..1) box(ex, hy + g.head * (if (s == 0) 0.55f else 0.2f), s * g.head * 0.5f, 0.015f, 0.03f, 0.03f, 0f, g.eye, e); else -> for (s in -2..2) box(ex, hy + g.head * (0.45f - abs(s) * 0.15f), s * g.head * 0.36f, 0.015f, 0.02f, 0.022f, 0f, g.eye, e) } }
        for (i in 0 until g.horns) { val z = if (g.horns == 1) 0f else g.head * 0.7f * (i - (g.horns - 1) / 2f) * 1.4f; box(hx - g.head * 0.1f, hy + g.head * 0.8f + 0.1f, z, 0.025f, 0.13f, 0.025f, if (hunter) -0.7f else 0.35f, 0xE8E0C8L) }
        if (hunter) for (s in intArrayOf(-1, 1)) box(hx + g.head * 1.35f, hy - g.head * 0.75f, s * g.head * 0.35f, 0.02f, 0.06f, 0.02f, 0.2f, 0xF4F0E0L)
        if (g.tail > 0.1f) for (k in 0 until 3) box(-g.len - g.tail * (0.18f + k * 0.3f), h + g.tall * 0.7f + sin(t * 3f + k) * 0.03f * k + k * 0.04f, sin(t * 2.4f - k * 0.8f) * 0.05f * k, g.tail * 0.2f, 0.05f - k * 0.012f, 0.05f - k * 0.012f, -0.15f, if (k == 2) g.c2 else shade(g.c1, 0.9f), if (k == 2 && g.glow) 0.8f else 0f)
    }

    /** What rises to stand between you and a world's Heart. */
    fun titan(m: Mob) {
        val g = m.genome ?: return; val t = now(); val sw = sin(m.walkPhase * 1.3f) * 0.5f; val c = shade(g.c1, 0.7f); val d = shade(g.c1, 0.45f); val gl = g.c2; val hit = m.attackAnim * 1.4f; val shape = (g.legs / 2) % 3; val br = sin(t * 1.2f) * 0.04f
        if (shape == 0) { for (s in intArrayOf(-1, 1)) { limb(0f, 1.35f, 0.42f * s, 1.35f, 0.26f, 0.24f, sw * s, d); box(0.1f, 0.12f, 0.42f * s, 0.38f, 0.12f, 0.3f, 0f, c) } }
        else for (i in 0 until 3) for (s in intArrayOf(-1, 1)) { limb(0.7f - i * 0.7f, 1.3f, 0.75f * s, 1.35f, 0.12f, 0.12f, sw * s * (if (i % 2 == 0) 1f else -1f), d); box(0.7f - i * 0.7f, 1.35f, 0.72f * s, 0.2f, 0.18f, 0.2f, 0.4f, c) }
        box(0f, 1.95f + br, 0f, 0.52f, 0.7f, 0.68f, 0f, c); box(-0.18f, 2.5f + br, 0f, 0.5f, 0.38f, 0.86f, 0.12f, shade(c, 1.15f)); if (shape == 2) box(-1.0f, 1.8f, 0f, 0.75f, 0.42f, 0.5f, -0.15f, d)
        lit { val k = 0.75f + 0.25f * sin(t * 3f); box(0.54f, 2.05f + br, 0f, 0.04f, 0.2f, 0.2f, t * 0.7f, gl, k); box(0.55f, 1.6f + br, 0.2f, 0.02f, 0.22f, 0.04f, 0.3f, gl, k); box(0.55f, 1.65f + br, -0.24f, 0.02f, 0.2f, 0.04f, -0.4f, gl, k) }
        for (s in intArrayOf(-1, 1)) { val a = sw * 0.8f * -s - hit; limb(0.05f, 2.65f + br, 1.02f * s, 1.55f, 0.2f, 0.2f, a, c); val hx = 0.05f + 1.6f * sin(a + 0f); val hy = 2.65f + br - 1.6f * cos(a); box(hx, hy, 1.02f * s, 0.3f, 0.3f, 0.28f, a, d); box(-0.1f, 2.85f + br, 0.95f * s, 0.32f, 0.26f, 0.3f, 0.3f * s, shade(c, 1.25f)); lit { box(-0.1f, 3.15f + br, 0.95f * s, 0.06f, 0.16f, 0.06f, 0.2f, gl, 0.9f) } }
        box(0.25f, 3.1f + br, 0f, 0.3f, 0.3f, 0.3f, 0f, shade(c, 1.2f)); lit { if (g.eyes % 2 == 1) box(0.56f, 3.14f + br, 0f, 0.02f, 0.1f, 0.16f, 0f, g.eye, 1f) else for (s in intArrayOf(-1, 1)) box(0.56f, 3.14f + br, 0.13f * s, 0.02f, 0.05f, 0.07f, 0f, g.eye, 1f) }
        for (i in 0 until 5) { val a = -1.2f + i * 0.6f; box(0.1f + abs(a) * -0.1f, 3.52f + br - abs(a) * 0.1f, sin(a) * 0.34f, 0.05f, 0.24f, 0.05f, -0.2f, if (i % 2 == 0) shade(c, 1.4f) else gl, if (i % 2 == 0) 0f else 0.7f) }
        lit { for (k in 0 until 6) { val a = t * 0.8f + k * 1.047f; box(cos(a) * 1.5f, 1.2f + sin(t * 1.3f + k * 1.7f) * 0.7f, sin(a) * 1.5f, 0.07f, 0.07f, 0.07f, a, gl, 1f) } }
    }
}
