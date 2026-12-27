package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.game.Models.box
import com.spyderrex.sigilwild.game.Models.light
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What the worst of them look like. Each is drawn at the size it stands. */
object FoeModels {
    /** An arm or a leg from where it joins: below zero reaches forward. */
    private fun limb(px: Float, py: Float, pz: Float, len: Float, hx: Float, hz: Float, swing: Float, col: Long, emis: Float = 0f) = Models.limb(px, py, pz, len, hx, hz, -swing, col, emis)
    private inline fun lit(f: () -> Unit) { val l = light; light = 1f; f(); light = l }
    private fun now() = (System.nanoTime() / 1_000_000L % 10_000_000L) / 1000f
    private fun swing(m: Mob, k: Float = 0.7f) = sin(m.walkPhase * 2.2f) * min(k, sqrt(m.vx * m.vx + m.vz * m.vz) * 0.2f)

    fun draw(m: Mob): Boolean {
        when (m.type) {
            MobType.RUST_KNIGHT -> knight(m); MobType.GRAVEMAW -> maw(m, 1f); MobType.HEXER -> hexer(m); MobType.SHADE -> shade(m); MobType.DRAKE -> wyrm(m, 0.42f, 0x5A3A2AL, 0xC86A2AL); MobType.SOLDIER -> soldier(m, false); MobType.TROOPER -> soldier(m, true)
            MobType.COLOSSUS -> hill(m); MobType.ASHWYRM -> wyrm(m, 1.25f, 0x3A3438L, 0xE0602AL); MobType.THUNDERHORN -> maw(m, 2.5f); MobType.BROODMOTHER -> brood(m); MobType.DRONE -> drone(m); MobType.WALKER -> walker(m); else -> return false }
        if (m.stun > 0f) lit { val t = now(); for (k in 0 until 5) { val a = t * 3f + k * 1.257f; val r = max(0.4f, m.type.halfW * 0.8f); box(cos(a) * r, m.type.height + 0.35f, sin(a) * r, 0.09f, 0.09f, 0.09f, a, 0xFFE070L, 1f) } }
        return true
    }

    private fun knight(m: Mob) {
        val s = swing(m); val rust = 0x7A5A48L; val dark = 0x4A3A34L; val r = m.attackAnim * 1.4f
        for (q in intArrayOf(-1, 1)) limb(0f, 0.9f, 0.15f * q, 0.9f, 0.13f, 0.13f, s * q, dark); box(0f, 1.32f, 0f, 0.2f, 0.36f, 0.31f, 0f, rust); box(0.12f, 1.4f, 0f, 0.1f, 0.24f, 0.24f, 0f, 0x8A6A54L)
        for (q in intArrayOf(-1, 1)) box(0f, 1.66f, 0.38f * q, 0.17f, 0.12f, 0.15f, 0f, dark); box(0f, 1.9f, 0f, 0.19f, 0.22f, 0.19f, 0f, rust); box(0.18f, 1.92f, 0f, 0.03f, 0.03f, 0.15f, 0f, 0x1A1410L); lit { for (q in intArrayOf(-1, 1)) box(0.21f, 1.92f, 0.07f * q, 0.01f, 0.02f, 0.03f, 0f, 0xFF8A3AL, 1f) }
        box(-0.05f, 2.2f, 0f, 0.14f, 0.09f, 0.03f, -0.3f, 0x6A1E1EL); limb(0f, 1.6f, 0.42f, 0.72f, 0.1f, 0.1f, -r - 0.3f, rust); limb(0.05f, 1.55f, -0.4f, 0.6f, 0.1f, 0.1f, -1f, rust)
        box(0.55f, 1.15f, -0.28f, 0.05f, 0.5f, 0.33f, 0f, dark); box(0.6f, 1.15f, -0.28f, 0.03f, 0.1f, 0.1f, 0f, 0xB08A50L); val a = -r - 0.9f; box(0.5f + sin(r) * 0.3f, 1.25f, 0.44f, 0.04f, 0.6f, 0.07f, a, 0xA0988CL)
    }
    /** Low, wide, mostly shoulders and horn. */
    private fun maw(m: Mob, k: Float) {
        val s = sin(m.walkPhase * 1.4f) * 0.5f * min(1f, abs(m.vx) + abs(m.vz) + (if (k > 1.5f) 1f else 0f)); val hide = if (k > 1.5f) 0x54504CL else 0x5A4438L; val dark = if (k > 1.5f) 0x35322FL else 0x3A2A22L; val low = if (m.tele > 0f) -0.16f else 0f
        for (x in floatArrayOf(-0.5f, 0.5f)) for (q in intArrayOf(-1, 1)) limb(x * k, 0.62f * k, 0.36f * q * k, 0.62f * k, 0.16f * k, 0.16f * k, s * q * (if (x > 0) 1f else -1f), dark)
        box(-0.15f * k, (0.95f + low) * k, 0f, 0.72f * k, 0.34f * k, 0.46f * k, 0f, hide); box(0.42f * k, (1.14f + low) * k, 0f, 0.4f * k, 0.38f * k, 0.52f * k, 0f, hide); for (i in 0 until 5) box((-0.6f + i * 0.26f) * k, (1.36f + low + i * 0.05f) * k, 0f, 0.07f * k, 0.13f * k, 0.05f * k, -0.35f, 0x8A8074L)
        val hx = 0.95f * k; val hy = (0.98f + low * 1.6f - m.attackAnim * 0.1f) * k; box(hx, hy, 0f, 0.34f * k, 0.28f * k, 0.32f * k, 0f, hide); box(hx + 0.3f * k, hy - 0.12f * k, 0f, 0.18f * k, 0.14f * k, 0.26f * k, 0f, dark)
        for (q in intArrayOf(-1, 1)) { box(hx + 0.16f * k, hy + 0.3f * k, 0.3f * q * k, 0.1f * k, 0.1f * k, 0.16f * k, 0f, 0xD8CCB0L); box(hx + 0.4f * k, hy + 0.42f * k, 0.44f * q * k, 0.3f * k, 0.07f * k, 0.07f * k, 0.45f, 0xD8CCB0L); lit { box(hx + 0.33f * k, hy + 0.08f * k, 0.18f * q * k, 0.02f * k, 0.035f * k, 0.05f * k, 0f, if (k > 1.5f) 0x9AE0FFL else 0xFFB040L, 1f) }; box(hx + 0.42f * k, hy - 0.22f * k, 0.12f * q * k, 0.04f * k, 0.08f * k, 0.03f * k, 0f, 0xE8E0C8L) }
        if (k > 1.5f) lit { val t = now(); for (i in 0 until 7) { val a = t * 9f + i * 2.1f; box((-0.5f + i * 0.2f) * k, 1.62f * k + sin(a) * 0.12f, cos(a) * 0.2f, 0.03f, 0.18f, 0.03f, a, 0xBFEFFFL, 1f) } }
    }
    private fun hexer(m: Mob) {
        val t = now(); val b = sin(t * 2f + m.id) * 0.05f; val robe = 0x2A2038L; val trim = 0x9A6AD0L; box(0f, 0.62f + b, 0f, 0.21f, 0.5f, 0.27f, 0f, robe); box(0f, 1.28f + b, 0f, 0.17f, 0.3f, 0.23f, 0f, robe); box(0.02f, 0.16f + b, 0f, 0.24f, 0.05f, 0.31f, 0f, trim)
        box(-0.02f, 1.72f + b, 0f, 0.2f, 0.2f, 0.2f, 0f, robe); box(-0.12f, 1.98f + b, 0f, 0.1f, 0.12f, 0.1f, -0.4f, robe); box(0.17f, 1.7f + b, 0f, 0.02f, 0.13f, 0.12f, 0f, 0x0A0810L); lit { for (q in intArrayOf(-1, 1)) box(0.2f, 1.74f + b, 0.05f * q, 0.01f, 0.025f, 0.025f, 0f, 0xE0A0FFL, 1f) }
        limb(0.05f, 1.5f + b, 0.27f, 0.55f, 0.07f, 0.07f, -1.2f - m.attackAnim * 0.6f, robe); limb(0.05f, 1.5f + b, -0.27f, 0.55f, 0.07f, 0.07f, -1.2f - m.attackAnim * 0.6f, robe)
        lit { for (k in 0 until 4) { val a = t * 2.6f + k * 1.571f; box(0.62f + cos(a) * 0.16f, 1.42f + b + sin(a) * 0.16f, 0f, 0.05f, 0.05f, 0.05f, a, 0xC08AF0L, 1f) }; box(0.62f, 1.42f + b, 0f, 0.07f, 0.07f, 0.07f, t * 2f, 0xF0D8FFL, 1f) }
    }
    private fun shade(m: Mob) { val t = now(); val b = sin(t * 1.7f + m.id) * 0.08f; val c = 0x120E1CL; box(0f, 1.2f + b, 0f, 0.13f, 0.42f, 0.2f, 0f, c); box(0f, 0.62f + b, 0f, 0.1f, 0.24f, 0.15f, 0f, c); box(0f, 0.26f + b, 0f, 0.06f, 0.16f, 0.08f, sin(t * 3f) * 0.3f, c); box(0.02f, 1.78f + b, 0f, 0.15f, 0.18f, 0.15f, 0f, c); val r = m.attackAnim * 1.2f
        for (q in intArrayOf(-1, 1)) { limb(0.03f, 1.55f + b, 0.24f * q, 0.85f, 0.045f, 0.045f, -0.5f - r, c); lit { box(0.17f, 1.8f + b, 0.06f * q, 0.01f, 0.03f, 0.02f, 0f, 0xE8F0FFL, 1f) } } }

    /** People in somebody else's colors: helm, tabard, and a spear, a bow, or a rifle. */
    private fun soldier(m: Mob, modern: Boolean) {
        m.kin?.let { Strange.people(m, it); Strange.arms(m, it, modern); return }
        val s = swing(m); val coat = if (m.coat >= 0) m.coat else 0x5A5A60L; val steel = if (modern) 0x2A2E38L else 0x9AA0A8L; val skin = longArrayOf(0xD8B090L, 0xB08060L, 0x8A5A3AL, 0xE8C8A8L, 0x6A4A30L)[m.id % 5]; val r = m.attackAnim * 1.3f
        for (q in intArrayOf(-1, 1)) limb(0f, 0.78f, 0.12f * q, 0.78f, 0.1f, 0.1f, s * q, 0x2E2A28L); box(0f, 1.1f, 0f, 0.15f, 0.32f, 0.25f, 0f, coat); box(0.03f, 1.26f, 0f, 0.15f, 0.14f, 0.22f, 0f, steel); box(0f, 0.72f, 0f, 0.16f, 0.12f, 0.24f, 0f, coat)
        box(0.02f, 1.62f, 0f, 0.18f, 0.18f, 0.18f, 0f, skin); helm(1.62f, steel, coat); for (q in intArrayOf(-1, 1)) box(0f, 1.42f, 0.31f * q, 0.13f, 0.08f, 0.1f, 0f, steel)
        if (modern) { limb(0.02f, 1.36f, 0.28f, 0.6f, 0.07f, 0.07f, -1.2f, coat); limb(0.02f, 1.36f, -0.28f, 0.62f, 0.07f, 0.07f, -1.35f, coat); box(0.55f, 1.28f, 0.1f, 0.42f, 0.045f, 0.045f, 0f, 0x1A1C22L); box(0.3f, 1.18f, 0.1f, 0.07f, 0.09f, 0.035f, 0f, 0x1A1C22L); lit { box(0.2f, 1.66f, 0f, 0.015f, 0.035f, 0.13f, 0f, 0xFF5A4AL, 1f); box(0.98f, 1.28f, 0.1f, 0.02f + r * 0.05f, 0.03f + r * 0.05f, 0.03f + r * 0.05f, 0f, 0xFF7A5AL, 1f) }; return }
        if (m.archer) { limb(0f, 1.38f, -0.33f, 0.66f, 0.08f, 0.08f, -1.4f, coat); limb(0f, 1.38f, 0.33f, 0.62f, 0.08f, 0.08f, -1.1f + r * 0.4f, coat); for (q in intArrayOf(-1, 1)) box(0.62f, 1.34f + 0.27f * q, -0.3f, 0.025f, 0.27f, 0.03f, 0.35f * q, 0x7A5230L) }
        else { limb(0f, 1.38f, -0.33f, 0.6f, 0.08f, 0.08f, -0.9f, coat); limb(0f, 1.38f, 0.33f, 0.66f, 0.08f, 0.08f, s * 0.8f - r, coat); box(0.42f, 1.05f, -0.3f, 0.04f, 0.3f, 0.24f, 0f, coat); box(0.46f, 1.05f, -0.3f, 0.02f, 0.08f, 0.08f, 0f, steel); box(0.35f + r * 0.4f, 1.0f + r * 0.2f, 0.36f, 0.85f, 0.025f, 0.025f, 0.9f - r * 0.9f, 0x7A5A38L); val a = 0.9f - r * 0.9f; box(0.35f + r * 0.4f + cos(a) * 0.95f, 1.0f + r * 0.2f + sin(a) * 0.95f, 0.36f, 0.14f, 0.045f, 0.02f, a, 0xD8DCE4L) }
        // the captain carries the colors
        if (m.champion) { box(-0.2f, 1.9f, 0f, 0.025f, 1.1f, 0.025f, 0f, 0x6A4A2AL); val t = now(); for (k in 0 until 4) box(-0.42f - k * 0.2f, 2.68f + sin(t * 4f - k * 0.8f) * 0.05f, 0f, 0.11f, 0.24f, 0.02f, 0f, coat); lit { box(-0.72f, 2.68f, 0f, 0.09f, 0.09f, 0.03f, 0.785f, 0xF0D890L, 0.8f) } }
    }
    fun helm(y: Float, steel: Long, plume: Long) { box(-0.01f, y + 0.09f, 0f, 0.21f, 0.13f, 0.21f, 0f, steel); box(0.17f, y + 0.02f, 0f, 0.03f, 0.1f, 0.03f, 0f, steel); box(-0.03f, y + 0.27f, 0f, 0.16f, 0.06f, 0.03f, 0f, plume) }

    /** A hill, with its trees still on. */
    private fun hill(m: Mob) {
        val stone = 0x6E6A62L; val moss = 0x5A7A3AL; val dark = 0x4E4A44L; val w = sin(m.walkPhase) * 0.45f; val kneel = if (m.stun > 0f) -1.3f else 0f; val up = if (m.tele > 0f) 1f else 0f; val r = m.attackAnim
        for (q in intArrayOf(-1, 1)) { limb(0f, 3.1f + kneel, 0.95f * q, 3.1f + kneel, 0.62f, 0.62f, w * q, dark); box(sin(w * q) * 2.6f + 0.2f, 0.3f, 0.95f * q, 0.8f, 0.3f, 0.7f, 0f, stone) }
        box(0f, 4.3f + kneel, 0f, 1.15f, 1.35f, 1.7f, 0f, stone); box(-0.1f, 5.75f + kneel, 0f, 1.25f, 0.45f, 1.95f, 0f, moss); box(0.95f, 4.2f + kneel, 0.4f, 0.3f, 0.5f, 0.6f, 0.2f, dark); box(0.9f, 4.9f + kneel, -0.6f, 0.35f, 0.4f, 0.5f, -0.2f, 0x7E7A70L)
        for (q in intArrayOf(-1, 1)) { val a = -w * q * 0.9f - up * 2.3f - r * 0.9f; limb(0f, 5.4f + kneel, 2.05f * q, 3.0f, 0.5f, 0.5f, a, stone); val hx = 3.0f * sin(a); val hy = 5.4f + kneel - 3.0f * cos(a); box(-hx, hy, 2.05f * q, 0.72f, 0.62f, 0.7f, 0.3f, dark) }
        box(0.55f, 6.5f + kneel, 0f, 0.72f, 0.62f, 0.78f, 0f, stone); box(0.4f, 7.15f + kneel, 0f, 0.8f, 0.16f, 0.85f, 0f, moss); box(1.22f, 6.2f + kneel, 0f, 0.12f, 0.12f, 0.5f, 0f, 0x2A2824L); lit { for (q in intArrayOf(-1, 1)) box(1.25f, 6.65f + kneel, 0.34f * q, 0.06f, 0.11f, 0.15f, 0f, if (m.stun > 0f) 0x8A7A50L else 0xFFC04AL, 1f) }
        for ((x, z, h) in listOf(Triple(-0.6f, 0.9f, 1.3f), Triple(-0.7f, -0.8f, 1.7f), Triple(0.1f, 1.4f, 0.9f))) { box(x, 6.2f + kneel + h / 2, z, 0.11f, h / 2 + 0.2f, 0.11f, 0f, 0x5A3E26L); box(x, 6.4f + kneel + h, z, 0.55f, 0.5f, 0.55f, 0.4f, 0x4E863EL); box(x, 6.9f + kneel + h, z, 0.32f, 0.3f, 0.32f, 0.2f, 0x5E964AL) }
    }
    /** Long, winged, and lit from the inside. */
    private fun wyrm(m: Mob, k: Float, hide: Long, glow: Long) {
        val t = now(); val air = !m.onGround; val flap = if (air) sin(m.walkPhase * 0.9f) * 0.75f else 0.95f + sin(t * 1.5f) * 0.05f; val bite = m.attackAnim * 0.25f; val y0 = if (air) 0.7f else 0.95f
        box(0f, y0 * k, 0f, 1.0f * k, 0.5f * k, 0.55f * k, 0f, hide); box(0.1f * k, (y0 - 0.32f) * k, 0f, 0.8f * k, 0.22f * k, 0.42f * k, 0f, 0x8A5A3AL); lit { for (i in 0 until 4) box((-0.6f + i * 0.4f) * k, (y0 - 0.1f) * k, 0f, 0.05f * k, 0.12f * k, 0.57f * k, 0f, glow, 0.8f) }
        // neck and head
        for (i in 0 until 4) { val u = i / 3f; box((1.1f + i * 0.38f) * k, (y0 + 0.15f + u * 0.55f + sin(t * 2f + i) * 0.04f) * k, 0f, 0.27f * k, (0.3f - u * 0.07f) * k, (0.3f - u * 0.07f) * k, 0.4f, hide) }
        val hx = (2.65f + bite) * k; val hy = (y0 + 0.78f) * k; box(hx, hy, 0f, 0.42f * k, 0.22f * k, 0.28f * k, 0f, hide); box(hx + 0.42f * k, hy - 0.02f * k, 0f, 0.26f * k, 0.12f * k, 0.18f * k, 0f, hide); box(hx + 0.32f * k, hy - (0.2f + bite * 0.6f) * k, 0f, 0.32f * k, 0.06f * k, 0.17f * k, -bite, 0x2A2020L)
        for (q in intArrayOf(-1, 1)) { box(hx - 0.4f * k, hy + 0.26f * k, 0.18f * q * k, 0.3f * k, 0.05f * k, 0.05f * k, -0.35f, 0xD8CCB0L); lit { box(hx + 0.2f * k, hy + 0.1f * k, 0.26f * q * k, 0.06f * k, 0.05f * k, 0.03f * k, 0f, glow, 1f) } }; lit { box(hx + 0.3f * k, hy - 0.12f * k, 0f, 0.3f * k, 0.03f * k, 0.12f * k, 0f, glow, 1f) }
        // tail
        for (i in 0 until 7) { val u = i / 6f; box((-1.1f - i * 0.42f) * k, (y0 - u * 0.25f + sin(t * 2.2f - i * 0.6f) * 0.08f * i * 0.4f) * k, sin(t * 1.6f - i * 0.5f) * 0.09f * i * k, 0.26f * k, (0.34f - u * 0.26f) * k, (0.34f - u * 0.26f) * k, 0f, hide) }; box(-4.05f * k, (y0 - 0.2f) * k, sin(t * 1.6f - 3.5f) * 0.6f * k, 0.2f * k, 0.05f * k, 0.25f * k, 0.785f, glow)
        for (i in 0 until 6) box((-0.8f + i * 0.34f) * k, (y0 + 0.62f) * k, 0f, 0.09f * k, 0.16f * k, 0.03f * k, -0.4f, 0x2A2224L)
        // wings: a few long bones with skin between them, folded when it's down
        for (q in intArrayOf(-1, 1)) { var was = 0f; val n = 6; val w = (if (air) 0.52f else 0.2f) * k
            for (i in 0 until n) { val u = (i + 1f) / n; val lift = sin(flap * (0.35f + u * 0.75f)) * u * (if (air) 2.0f else 1.0f) * k; val zz = (0.5f * k + (i + 0.5f) * w) * q; val hy = max(0.045f * k, abs(lift - was) / 2f + 0.02f * k); val y = (y0 + 0.4f) * k + (lift + was) / 2f; was = lift
                box((0.3f - i * 0.1f) * k, y, zz, (0.9f - i * 0.11f) * k, hy, w * 0.52f, 0f, if (i % 2 == 0) 0x6A3A2EL else 0x7A4432L); box((1.15f - i * 0.2f) * k, y + 0.03f * k, zz, 0.08f * k, hy + 0.03f * k, w * 0.53f, 0f, hide) } }
        for (q in intArrayOf(-1, 1)) for (x in floatArrayOf(-0.55f, 0.6f)) if (air) box(x * k, (y0 - 0.5f) * k, 0.36f * q * k, 0.25f * k, 0.09f * k, 0.1f * k, -0.4f, hide) else limb(x * k, (y0 - 0.1f) * k, 0.5f * q * k, (y0 - 0.1f) * k, 0.13f * k, 0.13f * k, 0f, hide)
    }
    private fun brood(m: Mob) {
        val t = now(); val c = 0x2A2430L; val pale = 0x6A5A70L; val b = sin(t * 1.4f) * 0.06f; val y = 1.55f + b; box(-1.5f, y + 0.45f, 0f, 1.35f, 0.95f, 1.15f, 0.12f, c); box(-1.7f, y + 1.3f, 0f, 0.85f, 0.28f, 0.75f, 0.12f, pale); lit { for (k in 0 until 6) box(-2.3f + k * 0.35f, y + 1.48f, sin(k * 2.4f) * 0.5f, 0.1f, 0.1f, 0.1f, k * 0.5f, 0xE04A8AL, 0.9f) }
        box(0.25f, y, 0f, 0.72f, 0.5f, 0.72f, 0f, c); box(1.05f, y - 0.05f - m.attackAnim * 0.2f, 0f, 0.42f, 0.34f, 0.45f, 0f, pale); lit { for (q in intArrayOf(-1, 1)) for (k in 0..2) box(1.46f, y + 0.12f + k * 0.12f, (0.12f + k * 0.09f) * q, 0.03f, 0.05f, 0.05f, 0f, 0xFF4A5AL, 1f) }; for (q in intArrayOf(-1, 1)) box(1.5f, y - 0.42f, 0.2f * q, 0.06f, 0.28f, 0.06f, 0.3f + m.attackAnim * 0.5f, 0xD8CCB0L)
        for (q in intArrayOf(-1, 1)) for (k in 0..3) { val a = sin(m.walkPhase * 1.6f + k * 1.571f + (if (q > 0) 1.571f else 0f)) * 0.25f; val x = -0.45f + k * 0.45f; val sx = x + (k - 1.5f) * 0.5f + a
            box((x + sx) / 2, y + 0.75f, 1.2f * q, 0.1f, 0.12f, 0.72f, 0f, c); box(sx, y + 0.85f, 1.95f * q, 0.12f, 0.12f, 0.12f, 0f, pale); box(sx + (k - 1.5f) * 0.2f, (y + 0.8f) / 2f, 2.35f * q, 0.075f, (y + 0.8f) / 2f, 0.09f, 0f, c) }
    }
    private fun drone(m: Mob) { val t = now(); box(0f, 0.3f, 0f, 0.26f, 0.12f, 0.26f, 0f, 0x2A2E38L); box(0f, 0.44f, 0f, 0.16f, 0.05f, 0.16f, 0.785f, 0x4A505CL); for (k in 0..3) { val a = k * 1.571f + 0.785f; box(cos(a) * 0.38f, 0.38f, sin(a) * 0.38f, 0.04f, 0.04f, 0.04f, 0f, 0x4A505CL); box(cos(a) * 0.38f, 0.44f, sin(a) * 0.38f, 0.2f, 0.01f, 0.03f, t * 40f + k, 0x8A929CL) }; lit { box(0.26f, 0.3f, 0f, 0.03f, 0.05f, 0.08f + m.attackAnim * 0.05f, 0f, 0xFF5A4AL, 1f); box(0f, 0.16f, 0f, 0.12f, 0.02f, 0.12f, 0f, 0xFF7A5AL, 0.8f) } }
    /** Two legs, two guns, and no opinion about anything. */
    private fun walker(m: Mob) {
        val hull = 0x3A3F4CL; val dark = 0x22252EL; val red = 0xFF5A4AL; val w = sin(m.walkPhase) * 0.5f; val down = if (m.stun > 0f) -1.1f else 0f; val t = now()
        for (q in intArrayOf(-1, 1)) { limb(-0.1f, 2.9f + down, 0.8f * q, 1.6f, 0.26f, 0.26f, w * q - 0.45f, dark); val a = w * q - 0.45f; val kx = -0.1f - sin(a) * 1.6f; val ky = 2.9f + down - cos(a) * 1.6f; box(kx, ky, 0.8f * q, 0.3f, 0.3f, 0.3f, 0f, hull); limb(kx, ky, 0.8f * q, max(0.4f, ky), 0.2f, 0.2f, 0.5f, dark); box(kx - 0.35f, 0.14f, 0.8f * q, 0.6f, 0.14f, 0.35f, 0f, hull) }
        box(0f, 3.5f + down, 0f, 1.05f, 0.62f, 0.85f, 0f, hull); box(0.2f, 4.22f + down, 0f, 0.62f, 0.28f, 0.6f, 0f, dark); box(-0.8f, 3.9f + down, 0f, 0.4f, 0.35f, 0.7f, 0.2f, dark); lit { box(0.84f, 4.24f + down, 0f, 0.03f, 0.06f, 0.42f, 0f, red, 1f); box(1.07f, 3.4f + down, 0f, 0.03f, 0.12f, 0.3f + sin(t * 3f) * 0.05f, 0f, red, 0.9f) }
        for (q in intArrayOf(-1, 1)) { box(0.35f, 3.5f + down, 1.12f * q, 0.35f, 0.3f, 0.24f, 0f, dark); for (k in 0..1) box(1.15f, 3.42f + k * 0.2f + down, 1.12f * q, 0.62f, 0.06f, 0.06f, 0f, 0x14161CL); if (m.shots > 0) lit { box(1.85f, 3.5f + down, 1.12f * q, 0.1f, 0.12f, 0.12f, t * 30f, 0xFFB070L, 1f) } }
    }
}
