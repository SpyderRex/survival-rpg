package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The soft dark patch under everything that stands on the ground, or flies over it: (x, y, z, turn, half length, half width, how dark, -).
 * It's what makes feet look as if they're touching something, and height look like height.
 */
object Shades {
    private const val FAR = 34f
    /** The top of whatever is under this point, or NaN when there's nothing within reach, or it's water. */
    private fun under(g: Game, x: Float, y: Float, z: Float, reach: Int): Float {
        val bx = floor(x).toInt(); val bz = floor(z).toInt(); var by = floor(y + 0.3f).toInt()
        for (k in 0..reach) { val id = g.world.get(bx, by, bz); if (id < 0) return Float.NaN; if (id != B.AIR) { if (B.wet[id] || id == B.LAVA) return Float.NaN; if (B.solid[id] || id == B.LEAVES || id == B.VIOLET_LEAVES || id == B.BLOSSOM_LEAVES) return by + 1f }; by-- }
        return Float.NaN
    }
    fun build(g: Game, o: FloatList, cx: Float, cz: Float) {
        o.clear(); if (g.rail.tunnel || g.sea.layer > 0 || g.space.active) return
        val dark = if (g.underground) 0.24f else 0.22f + 0.36f * g.daylight * (1f - 0.45f * g.weatherAmt)
        fun put(x: Float, y: Float, z: Float, turn: Float, long: Float, wide: Float, reach: Int, k: Float = 1f) {
            val dx = x - cx; val dz = z - cz; val d = sqrt(dx * dx + dz * dz); val far = FAR + g.camBack * 0.5f; if (d > far) return
            val top = under(g, x, y, z, reach); if (top.isNaN()) return; val up = max(0f, y - top)
            val a = dark * k * (1f - up / (reach + 1f)).coerceIn(0f, 1f) * min(1f, (far - d) / 8f); if (a < 0.03f) return; val soft = 1f + up * 0.05f
            o.add(x); o.add(top + 0.035f); o.add(z); o.add(turn); o.add(long * soft); o.add(wide * soft); o.add(a); o.add(0f)
        }
        val p = g.player; val how = g.riders.way
        if (!g.dead && (how == Riders.Way.FOOT || how == Riders.Way.MOUNT) && !p.inWater && !g.fpView) put(p.x, p.y, p.z, p.yaw, 0.46f, 0.42f, 7)
        for (m in g.mobs) {
            if (m.dead || m.hid || m.perch != 0 || m.inWater || m.fin != null || m.type == MobType.WISP || m.type == MobType.MOTH) continue
            val s = m.halfW * (if (m.type.person) 1.42f else 1.3f) * (if (m.young) 0.7f else 1f); put(m.x, m.y, m.z, m.yaw, s * (if (m.type.person) 1.08f else 1.35f), s, 7)
        }
        val k = g.skim; if (k.built) put(k.x, k.y, k.z, k.yaw, 1.5f, 0.68f, if (k.flying) 22 else 5)
        for (q in g.riders.wings) put(q.x, q.y, q.z, q.yaw, 1.5f, 0.68f, 22)
        val a = g.sky; if (a.built) put(a.x, a.y - 0.5f, a.z, a.yaw, 4.6f, 1.9f, 40, 0.9f)
        val v = g.voyage; if (v.parkedHere && (v.lifting || v.landing) && abs(v.x - cx) < 60f) put(v.x, max(v.y, p.y - 1f), v.z, v.yaw, if (v.tier >= 2) 4.4f else 2.6f, if (v.tier >= 2) 2.6f else 2f, 40)
        for (s in g.ships.seen()) if (abs(s.x - cx) < 60f && abs(s.z - cz) < 60f) put(s.x, s.y, s.z, s.yaw, if (s.ship.kind == ShipKind.PATHFINDER) 2.7f else 4.2f, if (s.ship.kind == ShipKind.PATHFINDER) 1.9f else 1.9f, 40)
    }
}
