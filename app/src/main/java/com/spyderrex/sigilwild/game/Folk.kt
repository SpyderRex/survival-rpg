package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.Sanctum
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Your people, with minds of their own: they decide what the town needs next, find a place for it, fetch what it takes and raise it,
 * whether you're watching or not. They never touch your stores or anything you've built by hand.
 */
class Folk(private val g: Game) {
    private var timer = 6f
    var on: Boolean get() = g.stat("folk_off") == 0; set(v) { g.stats["folk_off"] = if (v) 0 else 1 }
    /** Work saved up toward the next building. */
    private var effort: Float get() = g.stat("folk_work") / 10f; set(v) { g.stats["folk_work"] = (v * 10).toInt() }
    private fun workers() = g.npcs.count { !it.following }
    fun price(p: Plan) = p.cost.sumOf { it.second }.toFloat().coerceIn(12f, 220f)

    fun step(dt: Float) {
        if (!g.hasHome || !on || g.deep.active) return
        timer -= dt; if (timer > 0f) return
        timer = 5f
        val w = workers(); if (w < 1) return
        acc += w * PER_DAY * 5f / (g.dayLength * g.dayMul()); if (acc >= 1f) { effort = min(400f, effort + acc); acc = 0f }
        if (g.buildings.any { !it.done }) return
        val p = next() ?: return
        if (effort < price(p)) return
        if (g.dist2(g.player.x, g.player.z, g.homeX.toFloat(), g.homeZ.toFloat()) > 90f * 90f) { grown++; return }
        val s = site(p) ?: run { skip[p] = g.day; return }
        effort -= price(p)
        g.startBuilding(p, s[0], s[1], s[2], s[3])
        val who = g.npcs.filter { !it.following }.random(g.rnd)
        g.say("${who.name.substringBefore(' ')} and the others start on ${if (p.title[0] in "AEIOU") "an" else "a"} ${p.title.lowercase()}.")
        g.tip("folk", "Your people have started building on their own! They choose what the town needs, gather what it takes themselves, and never touch your stores or anything you've built by hand. You can ask them to stop at your Hearth.")
    }
    private var acc = 0f; private var grown = 0
    private val skip = HashMap<Plan, Int>()

    /** What the town wants most right now. */
    fun next(): Plan? {
        val pop = g.npcs.size; val lvl = Settlement.level(g); if (lvl < 0) return null
        fun n(p: Plan) = g.buildings.count { it.plan == p }
        fun ok(p: Plan) = p.minLevel <= lvl && skip[p] != g.day
        if (g.housing() - pop < 1) { val h = if (ok(Plan.HOUSE) && lvl >= 1) Plan.HOUSE else Plan.CABIN; if (ok(h)) return h }
        val want = ArrayList<Plan>()
        if (n(Plan.CABIN) + n(Plan.HOUSE) < 3) want += Plan.CABIN
        if (n(Plan.FARM) < 1 + pop / 7) want += Plan.FARM
        if (n(Plan.WELL) < 1) want += Plan.WELL
        if (n(Plan.PASTURE) < 1 && pop >= 3) want += Plan.PASTURE
        if (n(Plan.LAMP) < 2) want += Plan.LAMP
        if (n(Plan.WORKSHOP) < 1) want += Plan.WORKSHOP; if (n(Plan.STOREHOUSE) < 1) want += Plan.STOREHOUSE
        if (n(Plan.WATCHTOWER) < (if (lvl >= 3) 3 else 1)) want += Plan.WATCHTOWER; if (n(Plan.TAVERN) < 1) want += Plan.TAVERN
        for (p in listOf(Plan.OBSERVATORY, Plan.SHRINE, Plan.MARKET, Plan.TOWNHALL, Plan.FORGEHALL, Plan.ACADEMY, Plan.CLOCKTOWER, Plan.SPIRE)) if (n(p) < 1) want += p
        if (n(Plan.SKYLAMP) < 6) want += Plan.SKYLAMP
        if (n(Plan.LAMP) < 4 + pop / 3) want += Plan.LAMP
        if (g.buildings.size > 6 + pop * 2) return null
        return want.firstOrNull { ok(it) }
    }

    // ------------------------------------------------------------------ finding a place
    private fun groundAt(x: Int, z: Int): Int = if (g.world.ready(x, z)) g.world.surfaceY(x, z) else g.world.gen.height(x, z)
    /** Anything above ground here that somebody put there by hand? */
    private fun touched(x: Int, z: Int, y0: Int): Boolean {
        val m = g.world.edits[Chunk.key(x shr 4, z shr 4)] ?: return false; val lx = x and 15; val lz = z and 15
        for (y in y0 - 1..min(Chunk.H - 1, y0 + 8)) { val b = m[Chunk.idx(lx, y, lz)] ?: continue; if (b.toInt() != B.AIR) return true }
        return false
    }
    /** x, y, z and turn of a good spot near the Hearth: level, dry, and nobody's. */
    fun site(p: Plan): IntArray? {
        val limit = min(g.townRadius() - 6f, 90f).toInt(); val gen = g.world.gen
        val start = g.rnd.nextInt(24)
        for (r in (if (p == Plan.LAMP || p == Plan.SKYLAMP) 6 else 10)..limit step 3) for (k in 0 until 24) {
            val a = (start + k * 7) % 24 * 0.2618f; val cx = g.homeX + (cos(a) * r).toInt(); val cz = g.homeZ + (sin(a) * r).toInt()
            // the front looks toward the Hearth
            val back = atan2((cz - g.homeZ).toFloat(), (cx - g.homeX).toFloat()); val rot = if (abs(cos(back)) > abs(sin(back))) (if (cos(back) > 0) 1 else 3) else (if (sin(back) > 0) 2 else 0)
            val fw = p.footW(rot); val fd = p.footD(rot); val x0 = cx - fw / 2; val z0 = cz - fd / 2; val h0 = groundAt(cx, cz)
            var ok = true; var z = z0 - 1
            while (ok && z <= z0 + fd) { var x = x0 - 1; while (ok && x <= x0 + fw) {
                val h = groundAt(x, z)
                if (h < 5 || abs(h - h0) > 2 || gen.waterLevel(x, z) > 0 || g.world.ready(x, z) && g.world.get(x, h, z) == B.WATER || touched(x, z, h + 1)) ok = false
                x++ }; z++ }
            if (!ok) continue
            if (g.buildings.any { b -> x0 < b.x + b.plan.footW(b.rot) + 1 && x0 + fw + 1 > b.x && z0 < b.z + b.plan.footD(b.rot) + 1 && z0 + fd + 1 > b.z }) continue
            if (g.marks.keys.any { val (mx, _, mz) = Game.unpack(it); mx in x0 - 2..x0 + fw + 1 && mz in z0 - 2..z0 + fd + 1 }) continue
            if (Sanctum.near(g.seed, cx, cz) != null || Sanctum.near(g.seed, x0, z0) != null || Dungeon.at(g.seed, cx, cz, gen) != null) continue
            if (g.voyage.parkedHere && abs(g.voyage.x - cx) < 9 && abs(g.voyage.z - cz) < 9) continue
            if (g.worlds.planet?.sites?.any { (it.x - cx) * (it.x - cx) + (it.z - cz) * (it.z - cz) < (it.r + 8) * (it.r + 8) } == true) continue
            return intArrayOf(x0, h0 + 1, z0, rot)
        }
        return null
    }

    /** Puts a finished building straight into the world, for work done while nobody was looking. */
    private fun raise(p: Plan, s: IntArray) {
        val (x0, y0, z0, rot) = s; val fw = p.footW(rot); val fd = p.footD(rot)
        fun set(x: Int, y: Int, z: Int, id: Int) { if (y !in 1 until Chunk.H) return; if (g.world.ready(x, z)) g.world.set(x, y, z, id) else g.world.edits.getOrPut(Chunk.key(x shr 4, z shr 4)) { ConcurrentHashMap() }[Chunk.idx(x and 15, y, z and 15)] = id.toByte(); if (B.light[id] > 0) g.lights.add(Game.pack(x, y, z)) }
        for (dz in 0 until fd) for (dx in 0 until fw) { val h = groundAt(x0 + dx, z0 + dz); for (y in h + 1 until y0) set(x0 + dx, y, z0 + dz, B.DIRT); for (y in y0..y0 + p.h + 5) set(x0 + dx, y, z0 + dz, B.AIR) }
        for (b in p.blocks(rot).sortedBy { it[1] }) set(x0 + b[0], y0 + b[1], z0 + b[2], b[3])
        val b = Building(p, x0, y0, z0, rot); g.buildings.add(b); g.bump("built_${p.name}"); g.bump("buildings"); if (p == Plan.SKYDOCK) g.sky.moor(b)
    }

    // ------------------------------------------------------------------ while you were away
    /** Days pass here without you: work is done, people arrive, roofs go up. `asleep`: it was you who were gone from the game, not from the world. */
    fun whileAway(days: Int, note: WorldNote, asleep: Boolean = false) {
        if (!g.hasHome) return
        val d = min(days, 40); val pop0 = g.npcs.size; val built = ArrayList<Plan>(); val lvl0 = Settlement.level(g); val news = ArrayList<String>()
        for (b in g.buildings) if (!b.done) { b.remaining = 0; val rot = b.rot; g.buildings.remove(b); raise(b.plan, intArrayOf(b.x, b.y, b.z, rot)); built += b.plan }; g.clearJobs()
        for (k in 0 until d) {
            for (n in g.npcs) if (!n.following && (k < 12 || k % 3 == 0)) g.workOnce(n)
            if (!asleep) {
                val free = g.housing() - g.npcs.size; val lvl = Settlement.level(g)
                if (free > 0 && (note.newcomers > 0 || g.rnd.nextFloat() < (if (lvl >= 1) 0.45f else 0.2f) && g.npcs.isNotEmpty())) { if (note.newcomers > 0) note.newcomers--; val n = newcomer(); g.npcs.add(n); g.bump("recruit") }
            }
            if (on && built.size < 14) { effort = min(400f, effort + workers() * PER_DAY); var guard = 0
                while (guard++ < 3) { val p = next() ?: break; if (effort < price(p)) break; val s = site(p); if (s == null) { skip[p] = g.day; continue }; effort -= price(p); raise(p, s); built += p } }
        }
        g.needs.dawn(d)?.let { news += it }
        skip.clear(); for (n in g.npcs) n.lastWorkDay = g.day
        if (!asleep) g.wild.dawn(d.coerceAtLeast(1))
        note.newcomers = 0
        val came = g.npcs.size - pop0; val lvl1 = Settlement.level(g)
        if (built.isNotEmpty()) news += "They built " + built.groupingBy { it }.eachCount().entries.joinToString(", ") { (p, n) -> if (n > 1) "$n × ${p.title}" else (if (p.title[0] in "AEIOU") "an " else "a ") + p.title } + "."
        if (came > 0) news += "$came newcomer${if (came > 1) "s have" else " has"} moved in: " + g.npcs.takeLast(came).take(4).joinToString(", ") { it.name + (it.race?.let { r -> " (${r.one})" } ?: "") } + (if (came > 4) " and others." else ".")
        if (lvl1 > lvl0 && lvl1 >= 0) news += "${g.townName()} is a ${Settlement.levels[lvl1]} now."
        if (g.npcs.any { !it.following }) news += "The stockpile has been filling up."
        if (news.isEmpty()) { if (!asleep) g.say("Your Hearth on ${note.name} still burns."); return }
        val quiet = listOf("The well froze and thawed. Somebody named the frog.", "There was a dance. You were missed at it.", "Someone painted a door blue, and now everyone wants a blue door.", "A long argument about soup has been settled, peacefully, by more soup.", "The children have made up a song about you. It's mostly accurate.", "Someone kept your cup where you left it.")
        g.dialog = Dialog(if (asleep) "While you slept" else "Back in ${g.townName()}", (if (asleep) "Your people kept busy.\n\n" else "$days day${if (days > 1) "s have" else " has"} gone by on ${note.name}.\n\n") + news.joinToString("\n\n") + (if (came + built.size > 0 && !asleep) "\n\n${quiet[g.rnd.nextInt(quiet.size)]}" else ""), listOf("Good to be home" to { it: Game -> it.dialog = null }), 0xFFFFB060)
    }
    private fun newcomer(): Npc { val race = g.worlds.planet?.race; val n = if (race != null && g.rnd.nextFloat() < 0.6f) g.worlds.native(race, g.rnd) else if (g.worlds.away && g.rnd.nextFloat() < 0.3f) g.worlds.native(Race.entries.random(g.rnd), g.rnd) else Npcs.make(g.rnd); n.recruited = true; n.hutBuilt = true; n.wantN = 0; return n }

    /** At dawn, word comes from the places you've settled on other worlds. */
    fun dawn() {
        for (n in g.worlds.notes.values) { if (n.id == g.worlds.id || n.level < 0 || n.pop < 1 || g.rnd.nextFloat() > 0.3f) continue
            g.say("Word from ${n.colony} on ${n.name}: " + when (g.rnd.nextInt(5)) { 0 -> { n.newcomers++; "someone new has asked to stay." }; 1 -> "a good harvest, and too much soup."; 2 -> "they've started building again."; 3 -> "strange lights over the hill, and nobody minds."; else -> "all's well. They ask when you're coming back." }) }
    }
    companion object { const val PER_DAY = 9f }
}
