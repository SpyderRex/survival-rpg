package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.RayHit
import com.spyderrex.sigilwild.engine.Raycast
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Ghostly signs that hang over the things you build and use, so a loom is never mistaken for a tanning rack. They fade in as you
 * come near, brighten on whatever you're aiming at, and stay out of the way of everything else.
 */
class Signs(private val g: Game) {
    class Sign(val key: Long, val text: String, val x: Float, val y: Float, val z: Float, val far: Float, val color: Int, val block: IntArray?, val mob: Mob? = null) { @Volatile var a = 0f; var want = 0f }
    @Volatile var on = true
    @Volatile var list: List<Sign> = emptyList()
    private var timer = 0f
    private val hit = RayHit()

    private fun label(id: Int): String? = when (id) {
        B.BENCH -> "Workbench"; B.FURNACE -> "Furnace"; B.SMELTER -> "Smelter"; B.TANNING_RACK -> "Tanning Rack"; B.DRYING_RACK -> "Drying Rack"; B.LOOM -> "Loom"; B.AETHER_FORGE -> "Aether Forge"
        B.CHEST -> "Chest"; B.BED -> "Bed"; B.CAMPFIRE -> "Campfire"; B.WELL -> "Well"; B.HEARTH -> "Hearth"; B.WAYSTONE -> "Waystone"; B.DEEP_GATE -> "Deepgate"; B.STATION -> "Trains"; B.COUNTER -> "Counter"
        B.ALTAR, B.ALTAR_USED -> "Altar"; B.TABLET -> "Tablet"; B.PEDESTAL -> if (g.deep.active) "Shard" else "Echo"
        else -> null
    }
    private fun height(id: Int) = when (id) { B.BED, B.CAMPFIRE -> 0.95f; B.CHEST, B.BENCH, B.HEARTH, B.ALTAR, B.ALTAR_USED -> 1.3f; B.TANNING_RACK, B.DRYING_RACK, B.LOOM -> 1.55f; B.WELL, B.FURNACE, B.AETHER_FORGE -> 2.0f; B.SMELTER, B.WAYSTONE -> 2.4f; B.DEEP_GATE -> 3.2f; else -> 1.35f }

    /**
     * On the other side of the ground from you? What stands on the grass is nothing to somebody in a cavern underneath it, and what's
     * down in the dark is nothing to somebody walking over the top.
     */
    fun apart(x: Float, y: Float, z: Float): Boolean {
        if (g.sea.layer > 0 || g.deep.active) return false
        val k = g.worlds.planet?.kind; if (k == com.spyderrex.sigilwild.engine.WorldKind.ISLES || k == com.spyderrex.sigilwild.engine.WorldKind.ORBIT) return false
        if (g.cutAway(x, y - 0.5f, z)) return true
        val ix = floor(x).toInt(); val iz = floor(z).toInt(); val top = g.world.gen.height(ix, iz); val p = g.player
        return if (g.skyline.under()) y > p.y + 3f && y >= top - 1f else y < p.y - 1.5f && y < top - 2.5f && g.world.surfaceY(ix, iz) > y + 1f
    }

    fun step(dt: Float) {
        if (!on || g.rail.tunnel) { if (list.isNotEmpty()) list = emptyList(); return }
        for (s in list) s.a += (s.want - s.a) * minOf(1f, dt * 7f)
        timer -= dt; if (timer > 0f) return
        timer = 0.3f
        val old = list.associateBy { it.key }
        val out = ArrayList<Sign>()
        val p = g.player; val px = floor(p.x).toInt(); val py = floor(p.y).toInt(); val pz = floor(p.z).toInt()
        val aimed = if (g.ray.hit) Game.pack(g.ray.x, g.ray.y, g.ray.z) else 0L
        if (!g.aloft && !g.rail.riding) for (dz in -10..10) for (dx in -10..10) { if (dx * dx + dz * dz > 105) continue
            for (dy in -3..5) {
                val id = g.world.get(px + dx, py + dy, pz + dz)
                if (id <= 0 || !B.def(id).interact) continue
                val t = nameOf(id, px + dx, py + dy, pz + dz) ?: continue
                val k = Game.pack(px + dx, py + dy, pz + dz); if (k != aimed && apart(px + dx + 0.5f, (py + dy).toFloat(), pz + dz + 0.5f)) continue
                // a row of the same thing shares one sign, unless you're aiming at one of them
                val twin = out.firstOrNull { it.block != null && it.text == t && kotlin.math.abs(it.x - (px + dx + 0.5f)) + kotlin.math.abs(it.z - (pz + dz + 0.5f)) < 2.2f && kotlin.math.abs(it.block[1] - (py + dy)) < 2 }
                if (twin != null) { if (k == aimed) out.remove(twin) else continue }
                val s = old[k]?.takeIf { it.text == t } ?: Sign(k, t, px + dx + 0.5f, py + dy + height(id), pz + dz + 0.5f, 10f, if (id == B.DEEP_GATE) 0xFFC8A8FF.toInt() else 0xFFF2E6C8.toInt(), intArrayOf(px + dx, py + dy, pz + dz, id))
                val d = sqrt((s.x - p.x) * (s.x - p.x) + (s.z - p.z) * (s.z - p.z))
                s.want = if (k == aimed) 1f else (0.75f * (1f - ((d - 6f) / 4f).coerceIn(0f, 1f))) * (if (seen(s.block!!)) 1f else 0f)
                out.add(s)
            }
        }
        // your town's buildings, from further off
        val under = g.skyline.under()
        for ((n, b) in g.towns.buildings().withIndex()) {
            if (!b.done || b.plan in quiet) continue
            val d = sqrt(g.dist2(b.cx, b.cz, p.x, p.z)); if (d > 34f) continue
            if (under && b.y > g.world.gen.height(floor(b.cx).toInt(), floor(b.cz).toInt()) - 5) continue      // up there, where there's daylight
            if (g.indoors.k > 0.3f && g.indoors.holds(b.cx, b.cz)) continue      // you know where you are
            val k = -1000L - n
            val nm = g.city.nameOf(b)
            val s = old[k]?.takeIf { it.text == nm && it.x == b.cx && it.z == b.cz } ?: Sign(k, nm, b.cx, b.y + b.plan.h + 0.6f, b.cz, 34f, 0xFFFFD9A0.toInt(), null)
            s.want = 0.75f * (1f - ((d - 20f) / 14f).coerceIn(0f, 1f)) * ((d - 2.5f) / 3f).coerceIn(0f, 1f); out.add(s)
        }
        // whose ship that is
        for (s in g.ships.seen()) if (s.down && !under) { val d = sqrt(g.dist2(s.x, s.z, p.x, p.z)); if (d > 30f) continue; val k = -900000L - s.ship.id; val nm = g.ships.cap(s.ship.name); val q = old[k]?.takeIf { it.text == nm && it.x == s.x && it.z == s.z } ?: Sign(k, nm, s.x, s.y + 3.6f, s.z, 30f, s.ship.kind.color.toInt(), null); q.want = 0.75f * (1f - ((d - 18f) / 12f).coerceIn(0f, 1f)); out.add(q) }
        list = out
    }

    /** People carry their names over their heads, updated as they walk. */
    fun people(): List<Mob> = if (!on || g.rail.tunnel) emptyList() else g.mobs.filter { it.type.person && !it.dead && it.perch == 0 && it.distTo(g.player) < 9f && !apart(it.x, it.y, it.z) }
    fun personName(m: Mob): String { val n = m.npc; g.love.kid(n)?.let { return it.first }; if (g.love.isDear(n)) return "♥ ${n!!.name.substringBefore(' ')}"; return if (n == null || m.type == MobType.RAVEN) m.title else if (n.recruited) "${n.name.substringBefore(' ')}  ·  ${g.army.of(n)?.title ?: n.trade.title}" else m.title }

    /** A chest says what's in it: the two things it has most of. */
    private fun holds(c: Inventory): String {
        val m = HashMap<Int, Int>(); for (i in 0 until c.size) if (c.counts[i] > 0) m[c.ids[i]] = (m[c.ids[i]] ?: 0) + c.counts[i]
        val top = m.entries.sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key }).take(2).joinToString(", ") { I.name(it.key) }
        return "Chest: $top" + (if (m.size > 2) "…" else "")
    }
    private fun nameOf(id: Int, x: Int, y: Int, z: Int): String? {
        if (id == B.CHEST) { val c = g.chests[Game.pack(x, y, z)]; if (c != null) { if ((0 until c.size).all { c.counts[it] <= 0 }) return "Empty chest"; if (g.marks.containsKey(Game.pack(x, y, z))) return holds(c) } }
        if (id == B.WAYSTONE) return g.waystoneName(x, z).let { if (it.startsWith("Waystone")) "Waystone" else it }
        if (id == B.DEEP_GATE && g.deep.active) { val u = g.deep.floor!!.upGate(); return if (x == u[0] && z == u[2]) "Way up" else if (g.deep.open) "Way down" else "Sealed gate" }
        return label(id)
    }

    /** Can the camera see it? A wall in the way hides its sign too. */
    private fun seen(b: IntArray): Boolean {
        if (g.camZoom > 0.3f || g.indoors.k > 0.5f && g.indoors.holds(b[0] + 0.5f, b[2] + 0.5f)) return true
        val c = g.camPos; val dx = b[0] + 0.5f - c[0]; val dy = b[1] + 0.8f - c[1]; val dz = b[2] + 0.5f - c[2]
        val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        Raycast.cast(g.world, c[0], c[1], c[2], dx / l, dy / l, dz / l, l, hit) { x, y, z, id, _ -> !B.opaque[id and 255] || g.faded(x, y, z, id) }
        return !hit.hit || hit.dist > l - 1.2f
    }
    private val quiet = setOf(Plan.PATH, Plan.WALL, Plan.PALISADE, Plan.LAMP, Plan.SKYLAMP, Plan.TENT, Plan.DEEPGATE)
}
