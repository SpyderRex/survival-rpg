package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What the ground shows you before something lands on it, and the soft light round lamps. Twelve numbers to a mark, eight to a halo. */
object Marks {
    fun build(g: Game, o: FloatList) {
        for (h in g.hazards.list) {
            if (o.n > 12 * 60) return; val line = h.kind == Hazard.LINE; val c = h.color.toInt()
            val x = if (line) h.x + cos(h.turn) * h.long / 2f else h.x; val z = if (line) h.z + sin(h.turn) * h.long / 2f else h.z
            val gone = if (h.live) max(0f, 1f - (h.t - h.wait) / max(0.05f, h.end - h.wait)) else 1f
            val a = when (h.kind) { Hazard.RING -> if (h.live) min(1f, gone * 3f) else 0.8f; Hazard.POOL -> min(1f, gone * 4f); else -> if (h.live) gone else 0.55f + 0.45f * h.full }
            o.add(x); o.add(h.y + 0.10f); o.add(z); o.add(h.turn)
            o.add(if (line) h.long / 2f else h.r); o.add(h.r); o.add(h.kind.toFloat()); o.add(if (h.kind == Hazard.RING && h.live) 1f + (h.t - h.wait) * h.speed / h.r else h.full)
            o.add(((c shr 16) and 255) / 255f); o.add(((c shr 8) and 255) / 255f); o.add((c and 255) / 255f); o.add(a)
        }
    }
    fun halos(g: Game, o: FloatList, cam: FloatArray, dim: Float, t: Float) {
        var n = 0
        for (q in 0 until g.litCount) {
            if (n >= 28) return; val x = g.litNear[q * 3] + 0.5f; val y = g.litNear[q * 3 + 1] + 0.62f; val z = g.litNear[q * 3 + 2] + 0.5f; val dx = x - cam[0]; val dy = y - cam[1]; val dz = z - cam[2]; val d2 = dx * dx + dy * dy + dz * dz; if (d2 > 44f * 44f || d2 < 2.5f) continue
            val id = g.world.get(g.litNear[q * 3], g.litNear[q * 3 + 1], g.litNear[q * 3 + 2]); if (id <= 0) continue; val big = id == B.CAMPFIRE || id == B.FURNACE || id == B.HEARTH; val cool = id != B.TORCH && id != B.LANTERN && !big && id != B.EMBER_VENT && id != B.LAVA
            val flick = if (cool) 1f else 0.9f + 0.1f * sin(t * 9f + x * 3f + z * 5f); val k = dim * flick * min(1f, (44f - sqrt(d2)) / 12f) * min(1f, (d2 - 2.5f) / 10f); n++
            o.add(x); o.add(y); o.add(z); o.add(-(if (big) 1.9f else 1.15f)); if (cool) { o.add(0.55f); o.add(0.62f); o.add(0.95f) } else { o.add(1f); o.add(0.62f); o.add(0.26f) }; o.add(0.30f * k)
        }
    }
}
