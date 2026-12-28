package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.game.Models.begin
import com.spyderrex.sigilwild.game.Models.box
import com.spyderrex.sigilwild.game.Models.light
import com.spyderrex.sigilwild.game.Models.limb
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The peoples under the hills, and the thing that sleeps there. */
object CaveModels {
    private fun now() = System.nanoTime() / 1e9f
    private fun part(c: Long, sh: Int, k: Float): Long { val v = (((c shr sh) and 255L) * k).toLong().coerceIn(0L, 255L); return v shl sh }
    private fun shade(c: Long, k: Float): Long = part(c, 16, k) or part(c, 8, k) or part(c, 0, k)
    private inline fun lit(f: () -> Unit) { val l = light; light = 1f; f(); light = l }

    fun people(m: Mob, kind: Int) {
        val t = now(); val look = m.npc?.look ?: m.id; val l = look and 0xFFFFFF; val sp = sqrt(m.vx * m.vx + m.vz * m.vz); val sw = sin(m.walkPhase * 2.2f) * min(0.7f, sp * 0.2f); val idle = sin(t * 1.4f + l % 17) * 0.02f; val tint = 0.88f + (l % 7) * 0.04f
        when (kind) {
            Caves.LANTERN -> { // knee-high to a door, all eyes, with a light on a stalk
                val skin = shade(longArrayOf(0xC8BCE0L, 0xB4CCE0L, 0xD8C4D0L)[l % 3], tint); val cloak = if (m.coat >= 0) m.coat else longArrayOf(0x3A4A7AL, 0x5A3A6AL, 0x2E5A5AL, 0x6A4A3AL)[(l shr 3) % 4]; val glow = longArrayOf(0x9AF4FFL, 0xFFE08AL, 0xB0FFB8L, 0xFFB0E8L)[(l shr 5) % 4]
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.3f, 0.09f * s, 0.3f, 0.06f, 0.055f, sw * s, shade(skin, 0.8f)); box(0.05f, 0.03f, 0.09f * s, 0.1f, 0.03f, 0.06f, 0f, shade(skin, 0.7f)); limb(0f, 0.72f, 0.2f * s, 0.4f, 0.04f, 0.04f, -sw * s, skin) }
                box(0f, 0.5f, 0f, 0.15f, 0.24f, 0.19f, 0f, cloak); box(-0.02f, 0.32f, 0f, 0.18f, 0.08f, 0.23f, 0f, shade(cloak, 0.8f)); box(0f, 0.74f, 0f, 0.16f, 0.04f, 0.17f, 0f, shade(cloak, 1.35f))
                box(0f, 0.97f + idle, 0f, 0.2f, 0.19f, 0.22f, 0f, skin); box(-0.04f, 1.12f + idle, 0f, 0.15f, 0.08f, 0.17f, 0f, shade(skin, 1.05f)); for (s in intArrayOf(-1, 1)) { box(-0.02f, 0.98f + idle, 0.25f * s, 0.05f, 0.09f, 0.03f, 0f, shade(skin, 0.92f)); val shut = sin(t * 0.8f + l) > 0.985f
                    if (!shut) { box(0.195f, 0.98f + idle, 0.1f * s, 0.015f, 0.085f, 0.075f, 0f, 0x14182CL); lit { box(0.211f, 1.02f + idle, 0.12f * s, 0.006f, 0.025f, 0.022f, 0f, 0xFFFFFFL, 1f) } } else box(0.2f, 0.97f + idle, 0.1f * s, 0.01f, 0.012f, 0.07f, 0f, shade(skin, 0.6f)) }
                val bob = sin(t * 2.1f + l % 11) * 0.05f; for (k in 0 until 4) box(0.02f + k * 0.075f, 1.22f + idle + sin(k * 0.75f) * 0.18f + bob * k * 0.25f, 0f, 0.045f, 0.018f, 0.018f, 0.7f - k * 0.45f, shade(skin, 0.75f))
                lit { val p = 1f + 0.12f * sin(t * 2.7f + l); val y = 1.33f + idle + bob; box(0.34f, y, 0f, 0.065f * p, 0.075f * p, 0.065f * p, 0f, glow, 1f); box(0.34f, y, 0f, 0.09f * p, 0.04f * p, 0.09f * p, 0.785f, shade(glow, 0.9f), 0.9f) }
            }
            Caves.SLOW -> { // a piece of the hill, that got up
                val rock = shade(longArrayOf(0x8A8880L, 0x7A8488L, 0x9A8C78L)[l % 3], tint); val dark = shade(rock, 0.72f); val moss = longArrayOf(0x5A8A3AL, 0x7A9A44L, 0x4A7A54L)[(l shr 3) % 3]; val slow = sin(t * 0.5f + l % 9) * 0.025f
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.62f, 0.24f * s, 0.62f, 0.17f, 0.17f, sw * s * 0.7f, dark); box(0.05f, 0.08f, 0.24f * s, 0.24f, 0.08f, 0.19f, 0f, dark); limb(0.02f, 1.55f, 0.56f * s, 1.02f, 0.13f, 0.14f, -sw * 0.5f * s, rock); box(0.04f, 0.56f, 0.57f * s, 0.18f, 0.16f, 0.17f, 0f, dark); box(-0.02f, 1.62f + slow, 0.46f * s, 0.24f, 0.18f, 0.2f, 0.12f * s, rock); box(-0.03f, 1.81f + slow, 0.46f * s, 0.2f, 0.04f, 0.17f, 0.12f * s, moss) }
                box(0f, 1.02f, 0f, 0.3f, 0.42f, 0.4f, 0f, rock); box(0.06f, 1.35f + slow, 0f, 0.3f, 0.26f, 0.42f, 0.08f, shade(rock, 1.06f)); box(0.3f, 0.95f, -0.08f, 0.03f, 0.2f, 0.16f, 0f, dark); box(-0.12f, 1.66f + slow, 0f, 0.26f, 0.06f, 0.34f, 0f, moss)
                box(0.18f, 1.78f + slow, 0f, 0.2f, 0.19f, 0.21f, 0f, shade(rock, 1.1f)); box(0.36f, 1.86f + slow, 0f, 0.05f, 0.045f, 0.2f, 0f, dark); box(0.38f, 1.67f + slow, 0f, 0.05f, 0.06f, 0.16f, 0f, shade(rock, 0.95f)); box(0.14f, 1.98f + slow, 0f, 0.18f, 0.04f, 0.19f, 0f, moss)
                val a = t * 0.55f + l; lit { for (s in intArrayOf(-1, 1)) if (sin(a + s * 0.4f) < 0.97f) box(0.385f, 1.79f + slow, 0.09f * s, 0.008f, 0.022f, 0.035f, 0f, 0xFFD88AL, 1f) }
                when (l % 4) { 0 -> { box(-0.1f, 2.06f + slow, 0.1f, 0.03f, 0.08f, 0.03f, 0f, 0xE8E0D0L); box(-0.1f, 2.15f + slow, 0.1f, 0.08f, 0.03f, 0.08f, 0f, 0xD85A4AL) }; 1 -> lit { box(-0.2f, 1.78f + slow, -0.3f, 0.05f, 0.14f, 0.05f, 0.3f, 0xB0A0FFL, 0.9f); box(-0.14f, 1.74f + slow, -0.38f, 0.035f, 0.09f, 0.035f, -0.3f, 0xD0C0FFL, 0.9f) }; 2 -> for (k in 0 until 3) box(0.36f - k * 0.02f, 1.58f + slow - k * 0.09f, 0f, 0.05f, 0.05f, 0.13f - k * 0.03f, 0f, moss); else -> { box(-0.05f, 2.04f + slow, 0f, 0.09f, 0.03f, 0.09f, 0f, 0x8A6A44L); box(-0.05f, 2.09f + slow, 0f, 0.05f, 0.045f, 0.045f, 0f, 0x5A7AA8L); box(0.02f, 2.11f + slow, 0f, 0.03f, 0.015f, 0.015f, 0f, 0xE8B048L) } }
            }
            else -> { // mostly ears, and never still
                val fur = shade(longArrayOf(0x8A5A3AL, 0x6A5A6AL, 0xA88058L, 0x4E4650L)[l % 4], tint); val inner = 0xE8A8A0L; val vest = if (m.coat >= 0) m.coat else longArrayOf(0xB8482AL, 0x2E7A6AL, 0xC89030L, 0x5A5AA8L)[(l shr 3) % 4]; val hop = abs(sin(t * 5f + l)) * 0.02f
                for (s in intArrayOf(-1, 1)) { limb(0f, 0.44f, 0.1f * s, 0.44f, 0.05f, 0.05f, sw * s, shade(fur, 0.8f)); box(0.06f, 0.03f, 0.1f * s, 0.11f, 0.03f, 0.06f, 0f, shade(fur, 0.6f)); limb(0f, 1.0f, 0.23f * s, 0.55f, 0.04f, 0.04f, -sw * s + 0.25f, fur)
                    for (k in 0 until 3) box(-0.08f - k * 0.07f, 0.9f - k * 0.11f, (0.27f + k * 0.03f) * s, 0.07f, 0.13f, 0.012f, 0.3f - sw * 0.3f * s, shade(fur, 0.62f)) }          // folded wings
                box(0f, 0.74f + hop, 0f, 0.13f, 0.3f, 0.17f, 0f, vest); box(0.1f, 0.78f + hop, 0f, 0.05f, 0.2f, 0.09f, 0f, 0xF0E4CCL); box(0f, 0.5f, 0f, 0.14f, 0.08f, 0.18f, 0f, 0x4A3626L); box(0.02f, 1.02f + hop, 0f, 0.13f, 0.05f, 0.17f, 0f, shade(fur, 1.15f))
                box(0.02f, 1.2f + hop + idle, 0f, 0.14f, 0.14f, 0.15f, 0f, fur); box(0.17f, 1.14f + hop + idle, 0f, 0.06f, 0.055f, 0.075f, 0f, shade(fur, 1.2f)); box(0.23f, 1.17f + hop + idle, 0f, 0.02f, 0.03f, 0.04f, 0f, inner)
                for (s in intArrayOf(-1, 1)) { val tw = sin(t * 1.7f + l + s * 2f).let { if (it > 0.8f) (it - 0.8f) * 1.6f else 0f }; for (k in 0 until 4) { val z = (0.15f + k * 0.075f + tw * k * 0.12f) * s; val y = 1.36f + k * 0.12f + hop + idle; box(-0.02f, y, z, 0.03f, 0.1f, 0.1f - k * 0.02f, 0f, fur); if (k < 3) box(0.015f, y, z, 0.012f, 0.075f, 0.07f - k * 0.017f, 0f, inner) }
                    box(0.165f, 1.23f + hop + idle, 0.07f * s, 0.01f, 0.03f, 0.03f, 0f, 0x18100CL); lit { box(0.172f, 1.24f + hop + idle, 0.075f * s, 0.006f, 0.012f, 0.012f, 0f, 0xFFE8A0L, 1f) } }
                if (l % 3 == 0) box(0.03f, 1.0f + hop, 0f, 0.15f, 0.03f, 0.19f, 0f, 0xD8B048L); if (l % 5 == 0) box(0f, 1.36f + hop + idle, 0f, 0.1f, 0.05f, 0.1f, 0f, vest)
            }
        }
    }

    fun all(g: Game, camX: Float, camZ: Float, far: Float) { val q = g.caves.bed ?: return; val l = q.last; val dx = l.x - camX; val dz = l.z - camZ; if (dx * dx + dz * dz > far * far || !g.underground && g.caves.here == null) return
        val t = now(); val st = max(0f, g.caves.stirring); val br = sin(t * (if (st > 0.6f) 1.9f else 1.15f)) * 0.5f + 0.5f; begin(l.x, l.y + 1f, l.z, q.ang + 2.2f, max(0.34f, Models.lightAt(g, l.x, l.y + 2.5f, l.z)), 0f, 0f, 1.35f); sleeper(t, br, st) }
    /** Curled round its gold, nose to tail: fur, moss, and one very large ear. */
    private fun sleeper(t: Float, br: Float, st: Float) {
        val fur = 0x5E5648L; val back = 0x4A5A3CL; val hide = 0x8A7A66L; val b = br * 0.07f; val turn = st * 0.12f
        box(-0.2f, 0.62f + b * 0.5f, 0f, 0.95f, 0.62f + b * 0.5f, 0.86f, turn, fur); box(-0.35f, 1.12f + b, 0f, 0.72f, 0.3f, 0.66f, turn, shade(fur, 1.1f)); box(-0.45f, 1.42f + b, 0f, 0.5f, 0.1f, 0.44f, 0f, back); box(-0.75f, 0.9f + b * 0.6f, 0.1f, 0.44f, 0.4f, 0.62f, 0.2f, shade(fur, 0.9f))
        for (k in 0 until 5) box(-0.9f + k * 0.3f, 1.46f + b + (k % 2) * 0.06f, (k % 3 - 1) * 0.22f, 0.12f, 0.08f, 0.12f, 0.3f * k, back)
        // the arm it's lying on, and the hand that isn't letting go
        limb(0.5f, 0.75f, 0.72f, 0.95f, 0.2f, 0.2f, 1.25f, hide); box(1.35f, 0.24f, 0.62f, 0.26f, 0.18f, 0.24f, 0f, hide); for (k in 0 until 4) box(1.6f, 0.2f, 0.46f + k * 0.11f, 0.12f, 0.08f, 0.045f, -0.2f, shade(hide, 1.1f)); limb(-0.9f, 0.6f, -0.7f, 0.85f, 0.24f, 0.24f, 1.35f, shade(hide, 0.85f)); box(-0.1f, 0.2f, -0.82f, 0.3f, 0.18f, 0.2f, 0f, shade(hide, 0.8f))
        // its head
        val y = 0.62f + b * 0.4f + (if (st > 0.6f) 0.1f else 0f); box(1.0f, y, 0.02f, 0.44f, 0.36f, 0.42f, 0f, shade(hide, 1.05f)); box(0.86f, y + 0.36f, 0f, 0.34f, 0.12f, 0.36f, 0f, fur); box(1.46f, y - 0.02f, 0.02f, 0.16f, 0.15f, 0.16f, 0f, 0xA8806AL); box(1.4f, y - 0.24f, 0.02f, 0.14f, 0.06f, 0.3f, 0f, shade(hide, 0.7f))
        for (s in intArrayOf(-1, 1)) { box(1.5f, y - 0.1f, 0.22f * s, 0.06f, 0.16f, 0.05f, 0.2f, 0xF0E8D0L); box(0.8f, y + 0.12f, 0.5f * s, 0.2f, 0.26f, 0.06f, 0.4f, shade(hide, 0.95f)); box(1.42f, y + 0.14f, 0.2f * s, 0.05f, 0.05f, 0.1f, 0f, shade(hide, 0.75f)) }
        if (st > 0.82f) lit { box(1.475f, y + 0.12f, 0.2f, 0.012f, 0.05f, 0.075f, 0f, 0xFFE060L, 1f); box(1.488f, y + 0.13f, 0.2f, 0.006f, 0.03f, 0.02f, 0f, 0x201008L, 1f) }
for (k in 0 until 7) box(-0.1f - k * 0.17f, 1.02f + b + (k % 3) * 0.12f, (if (k % 2 == 0) 0.7f else -0.7f), 0.1f, 0.16f, 0.05f, 0.25f, shade(fur, 0.82f + k % 3 * 0.12f)); for (k in 0 until 3) box(1.12f + k * 0.12f, y + 0.47f, (k - 1) * 0.16f, 0.05f, 0.05f, 0.03f, 0.4f, shade(fur, 1.25f))
    }
}
