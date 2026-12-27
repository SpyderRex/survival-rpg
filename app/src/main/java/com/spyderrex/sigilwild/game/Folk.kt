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
    /** The bigger a place is, the fewer turn up at its gates: from then on it grows mostly from within. */
    fun thin(pop: Int) = if (pop < 40) 1f else (1f - (pop - 40) / 220f).coerceIn(0f, 1f)
    private fun store() = if (g.npcs.size > 40) 900f else 400f
    fun price(p: Plan) = p.cost.sumOf { it.second }.toFloat().coerceIn(12f, 220f)

    fun step(dt: Float) {
        if (!g.hasHome || !on || g.deep.active) return
        timer -= dt; if (timer > 0f) return
        timer = 5f
        val w = workers(); if (w < 1) return
        acc += w * PER_DAY * g.works.pace * g.neighbors.help * 5f / (g.dayLength * g.dayMul()); if (acc >= 1f) { effort = min(store(), effort + acc); acc = 0f }
        if (g.buildings.any { !it.done }) return
        val p = next() ?: return
        if (effort < price(p)) return
        if (g.dist2(g.player.x, g.player.z, g.homeX.toFloat(), g.homeZ.toFloat()) > max(90f, g.townRadius()).let { it * it }) { grown++; return }
        val s = site(p) ?: run { skip[key(p)] = g.day; return }
        effort -= price(p)
        g.startBuilding(p, s[0], s[1], s[2], s[3])
        val who = g.npcs.filter { !it.following }.random(g.rnd)
        g.say("${who.name.substringBefore(' ')} and the others start on ${if (p.title[0] in "AEIOU") "an" else "a"} ${p.title.lowercase()}.")
        g.tip("folk", "Your people have started building on their own! They choose what the town needs, gather what it takes themselves, and never touch your stores or anything you've built by hand. You can ask them to stop at your Hearth.")
    }
    private var acc = 0f; private var grown = 0
    /** Plans no place could be found for today, town by town. */
    private val skip = HashMap<Long, Int>()
    private fun key(p: Plan) = Game.pack(g.homeX, g.homeY, g.homeZ) * 64 + p.ordinal
    /** Things that dress a town rather than crowd it. */
    private val decor = setOf(Plan.PLAZA, Plan.MONUMENT, Plan.LAMP, Plan.SKYLAMP, Plan.PATH, Plan.WALL, Plan.PALISADE, Plan.TENT, Plan.OUTPOST, Plan.PAD, Plan.WAYGATE, Plan.SKYPORT, Plan.TURRET, Plan.STARGATE, Plan.SHIELDSPIRE, Plan.WINDTOWER)

    /** What the town wants most right now. */
    fun next(): Plan? {
        val pop = g.pop(); val lvl = Settlement.level(g); if (lvl < 0) return null
        fun n(p: Plan) = g.buildings.count { it.plan == p }
        fun ok(p: Plan) = p.open(g, lvl) && skip[key(p)] != g.day
        if (g.housing() - pop < (if (lvl >= 6) 8 else if (lvl >= 3) 3 else 1)) { if (lvl >= 6 && ok(Plan.ARCOLOGY) && n(Plan.SKYTOWER) >= 3 + n(Plan.ARCOLOGY) * 2) return Plan.ARCOLOGY; if (lvl >= 4 && ok(Plan.SKYTOWER) && n(Plan.TALLHOUSE) >= 1) return Plan.SKYTOWER; if (lvl >= 3 && ok(Plan.TALLHOUSE)) return Plan.TALLHOUSE; val h = if (ok(Plan.HOUSE) && lvl >= 1) Plan.HOUSE else Plan.CABIN; if (ok(h)) return h }
        val want = ArrayList<Plan>()
        // first of all, whatever stands between this town and the next size up
        if (lvl >= 3 && lvl < Settlement.MAX) for (w in Settlement.wants(g, lvl + 1)) if (!w.ok && w.plan != null) want += w.plan
        // a wedding present, if there's somebody to give it to
        if (g.love.spouse != null && !g.towns.elsewhere && g.towns.isMain(null) && n(Plan.HOMESTEAD) < 1 && g.towns.others.none { t -> t.buildings.any { it.plan == Plan.HOMESTEAD } }) want += Plan.HOMESTEAD
        if (n(Plan.CABIN) + n(Plan.HOUSE) + n(Plan.TALLHOUSE) < 3) want += Plan.CABIN
        if (n(Plan.FARM) < 1 + min(7, pop / 7)) want += Plan.FARM
        if (n(Plan.WELL) < 1) want += Plan.WELL
        if (n(Plan.PASTURE) < 1 && pop >= 3) want += Plan.PASTURE
        if (n(Plan.LAMP) < 2) want += Plan.LAMP
        if (n(Plan.CARAVAN) < 1 && pop >= 3 && g.towns.count >= 2 && !g.towns.stranger) want += Plan.CARAVAN
        if (n(Plan.WORKSHOP) < 1) want += Plan.WORKSHOP; if (n(Plan.STOREHOUSE) < 1) want += Plan.STOREHOUSE
        if (n(Plan.WATCHTOWER) < (if (lvl >= 3) 3 else 1)) want += Plan.WATCHTOWER; if (n(Plan.TAVERN) < 1) want += Plan.TAVERN
        if (n(Plan.ARMORY) < 1 && pop >= 6) want += Plan.ARMORY
        if (n(Plan.SHOP) < 1 && lvl >= 2) want += Plan.SHOP; if (n(Plan.SCHOOL) < 1 && pop >= 8) want += Plan.SCHOOL
        if (n(Plan.SHOP) < min(10, pop / 6)) want += Plan.SHOP; if (n(Plan.PARK) < 1 && lvl >= 3) want += Plan.PARK
        for (p in listOf(Plan.OBSERVATORY, Plan.SHRINE, Plan.MARKET, Plan.TOWNHALL, Plan.FORGEHALL, Plan.ACADEMY, Plan.CLOCKTOWER, Plan.SPIRE)) if (n(p) < 1) want += p
        if (n(Plan.EMBASSY) < 1 && !g.towns.stranger && g.peoples.known().size >= 2 && (g.worlds.away || g.towns.isMain(null))) want += Plan.EMBASSY
        if (n(Plan.SKYLAMP) < 6) want += Plan.SKYLAMP
        if (g.towns.count >= 2 && !g.towns.stranger && !g.worlds.away) { if (n(Plan.MAGLEV) < 1) want += Plan.MAGLEV; if (n(Plan.UNDERTRAIN) < 1) want += Plan.UNDERTRAIN }
        if (n(Plan.LAMP) < 4 + min(20, pop / 3)) want += Plan.LAMP
        // somewhere for ships to land, and then a yard to build them in
        if (g.ships.open && !g.towns.stranger && lvl >= 3 && n(Plan.PAD) < 1 + (if (n(Plan.STARHARBOR) > 0) 1 else 0) + (if (lvl >= 6) 1 else 0)) want.add(min(2, want.size), Plan.PAD)
        if (g.ships.able && !g.towns.stranger && lvl >= 4 && n(Plan.STARHARBOR) < 1) want.add(min(3, want.size), Plan.STARHARBOR)
        // light and power, and what a modern town does with them
        if (!g.towns.stranger && !g.worlds.away) { val w = g.works
            if (lvl >= 2 && (n(Plan.WINDTOWER) < 1 || w.short && n(Plan.WINDTOWER) < lvl)) want += Plan.WINDTOWER
            if (lvl >= 3 && w.short) { if (n(Plan.LEYWELL) < lvl - 1) want += Plan.LEYWELL; if (n(Plan.POWERHOUSE) < lvl - 1 && (w.makes(I.COAL) > 0 || w.makes(I.GAS) > 0 || w.makes(I.CRUDE) > 0)) want += Plan.POWERHOUSE }
            if (lvl >= 3 && n(Plan.ALCHEMY) < 1) want += Plan.ALCHEMY
            if (lvl >= 4) { if (n(Plan.GOLEMWORKS) < 1 + (if (lvl >= 6) pop / 90 else 0)) want += Plan.GOLEMWORKS; if (n(Plan.FACTORY) < 1 + (if (lvl >= 6) pop / 100 else 0) && w.makes(I.IRON) > 0) want += Plan.FACTORY; if (n(Plan.REFINERY) < 1 && (w.makes(I.CRUDE) > 0 || w.makes(I.GAS) > 0)) want += Plan.REFINERY; if (n(Plan.SIGNAL) < 1) want += Plan.SIGNAL; if (n(Plan.MUSEUM) < 1 && !g.towns.elsewhere) want += Plan.MUSEUM }
            if (lvl >= 5) for (p in listOf(Plan.WEATHERSPIRE, Plan.STADIUM, Plan.SKYISLE)) if (n(p) < 1) want += p
            if (lvl >= 6 && n(Plan.ELEVATOR) < 1 && !g.towns.elsewhere) want += Plan.ELEVATOR }
        // what the next size of city asks for, and then more of everything a city is made of
        if (lvl >= 3) { if (n(Plan.HOSPITAL) < 1) want += Plan.HOSPITAL; if (n(Plan.RIDDLEHALL) < 1) want += Plan.RIDDLEHALL }
        if (lvl >= 4) { if (n(Plan.GLASSHOUSE) < pop / 22) want += Plan.GLASSHOUSE; if (n(Plan.SKYTOWER) < min(8, pop / 14)) want += Plan.SKYTOWER; if (n(Plan.PARK) < 1 + pop / 40) want += Plan.PARK }
        if (lvl >= 5) { if (n(Plan.REACTOR) < 1 + pop / 90) want += Plan.REACTOR; if (n(Plan.MONUMENT) < 1 && !g.towns.elsewhere && g.towns.isMain(null)) want += Plan.MONUMENT; if (n(Plan.SHOP) < min(24, pop / 6)) want += Plan.SHOP; if (n(Plan.TAVERN) < 1 + pop / 45) want += Plan.TAVERN; if (n(Plan.MARKET) < 1 + pop / 60) want += Plan.MARKET; if (n(Plan.SKYLAMP) < 6 + g.roads.quarters().size * 4) want += Plan.SKYLAMP }
        // and with trouble about, something to meet it with
        if (g.stars.uneasy && !g.towns.stranger) { if (lvl >= 3 && n(Plan.TURRET) < min(5, lvl - 1)) want.add(0, Plan.TURRET); if (lvl >= 4 && n(Plan.HANGAR) < 1 && g.stars.stage > 0) want += Plan.HANGAR; if (lvl >= 5 && n(Plan.SHIELDSPIRE) < 1 && g.stars.stage > 0) want += Plan.SHIELDSPIRE; if (lvl >= 5 && !g.worlds.away && g.stars.stage > 0 && !g.stars.gated && !g.towns.elsewhere) want += Plan.STARGATE }
        if (lvl >= 6 && n(Plan.ARCOLOGY) < 1 + pop / 60) want += Plan.ARCOLOGY
        if (lvl >= 7) { if (n(Plan.MONUMENT) < 1) want += Plan.MONUMENT; if (n(Plan.OBSERVATORY) < 2) want += Plan.OBSERVATORY }
        if (g.buildings.count { it.plan !in decor } > 6 + pop * 2) return null
        return want.firstOrNull { ok(it) }
    }

    // ------------------------------------------------------------------ finding a place
    internal fun groundAt(x: Int, z: Int): Int = if (g.world.ready(x, z)) g.world.surfaceY(x, z) else g.world.gen.height(x, z)
    /** Anything above ground here that somebody put there by hand? */
    fun touched(x: Int, z: Int, y0: Int): Boolean {
        val m = g.world.edits[Chunk.key(x shr 4, z shr 4)] ?: return false; val lx = x and 15; val lz = z and 15
        for (y in y0 - 1..min(Chunk.H - 1, y0 + 8)) { val b = m[Chunk.idx(lx, y, lz)] ?: continue; if (b.toInt() != B.AIR) return true }
        return false
    }
    /** Things that belong in the middle of town, however far it spreads. */
    private val middle = setOf(Plan.TOWNHALL, Plan.SHRINE, Plan.WAYGATE, Plan.SKYPORT, Plan.CARAVAN, Plan.HOMESTEAD, Plan.SPIRE, Plan.MONUMENT, Plan.WELL, Plan.LAMP, Plan.SKYDOCK, Plan.STARHARBOR, Plan.DEEPGATE)
    /** x, y, z and turn of a good spot: near the Hearth, or in the part of the city it suits. Level, dry, and nobody's. */
    fun site(p: Plan): IntArray? {
        if (p !in middle && p != Plan.PAD) for (q in g.roads.quarterFor(p)) near(p, q.x, q.z, if (p.w > 9) 44 else 34)?.let { return it }
        val pad = p == Plan.PAD; val limit = (if (pad) min(g.townRadius() + 30f, 130f) else min(g.townRadius() - 6f, 120f)).toInt()
        return seek(p, g.homeX, g.homeZ, if (p == Plan.LAMP || p == Plan.SKYLAMP) 6 else if (pad) 18 else 10, limit, if (pad) 3 else 2)
    }
    /** The nearest good spot to a place. */
    fun near(p: Plan, ox: Int, oz: Int, limit: Int): IntArray? = seek(p, ox, oz, if (p == Plan.PLAZA) 0 else if (p.w == 1) 5 else 6 + p.w / 2, limit, if (p == Plan.PLAZA || p.w > 9) 3 else 2)
    private fun seek(p: Plan, ox: Int, oz: Int, from: Int, limit: Int, slope: Int): IntArray? {
        val gen = g.world.gen; val start = g.rnd.nextInt(24); val all = g.towns.buildings().filter { abs(it.cx - ox) < limit + 40 && abs(it.cz - oz) < limit + 40 }
        val marks = g.marks.keys.map { Game.unpack(it) }.filter { (x, _, z) -> abs(x - ox) < limit + 40 && abs(z - oz) < limit + 40 }
        for (r in from..limit step 3) for (k in 0 until 24) {
            val a = (start + k * 7) % 24 * 0.2618f; val cx = ox + (cos(a) * r).toInt(); val cz = oz + (sin(a) * r).toInt()
            // the front looks toward the middle
            val back = atan2((cz - oz).toFloat(), (cx - ox).toFloat()); val rot = if (abs(cos(back)) > abs(sin(back))) (if (cos(back) > 0) 1 else 3) else (if (sin(back) > 0) 2 else 0)
            val fw = p.footW(rot); val fd = p.footD(rot); val x0 = cx - fw / 2; val z0 = cz - fd / 2
            if (all.any { b -> x0 < b.x + b.plan.footW(b.rot) + 1 && x0 + fw + 1 > b.x && z0 < b.z + b.plan.footD(b.rot) + 1 && z0 + fd + 1 > b.z }) continue
            if (p.w == 1 && all.any { it.plan.w == 1 && g.dist2(it.cx, it.cz, cx.toFloat(), cz.toFloat()) < 90f }) continue
            val h0 = groundAt(cx, cz); if (h0 + p.h > Chunk.H - 3) continue
            var ok = true; var z = z0 - 1
            while (ok && z <= z0 + fd) { var x = x0 - 1; while (ok && x <= x0 + fw) {
                val h = groundAt(x, z)
                if (h < 5 || abs(h - h0) > slope || gen.waterLevel(x, z) > 0 || g.world.ready(x, z) && g.world.get(x, h, z) == B.WATER || g.roads.on(x, z) || touched(x, z, h + 1)) ok = false
                x++ }; z++ }
            if (!ok) continue
            if (marks.any { (mx, _, mz) -> mx in x0 - 2..x0 + fw + 1 && mz in z0 - 2..z0 + fd + 1 }) continue
            if (Sanctum.near(g.seed, cx, cz) != null || Sanctum.near(g.seed, x0, z0) != null || Dungeon.at(g.seed, cx, cz, gen) != null) continue
            if (g.voyage.parkedHere && abs(g.voyage.x - cx) < 9 && abs(g.voyage.z - cz) < 9) continue
            if (g.worlds.planet?.sites?.any { val rr = min(it.r, if (it.type == com.spyderrex.sigilwild.engine.Planet.START) 9 else 99) + 8; (it.x - cx) * (it.x - cx) + (it.z - cz) * (it.z - cz) < rr * rr } == true) continue
            return intArrayOf(x0, h0 + 1, z0, rot)
        }
        return null
    }

    /** Puts a finished building straight into the world, for work done while nobody was looking. */
    fun raise(p: Plan, s: IntArray): Building {
        val (x0, y0, z0, rot) = s; val fw = p.footW(rot); val fd = p.footD(rot); val set = ::lay
        for (dz in 0 until fd) for (dx in 0 until fw) { val h = groundAt(x0 + dx, z0 + dz); for (y in h + 1 until y0) set(x0 + dx, y, z0 + dz, B.DIRT); for (y in y0..y0 + (if (p == Plan.PAD) 14 else p.h + 5)) set(x0 + dx, y, z0 + dz, B.AIR) }
        for (b in p.blocks(rot, g.towns.style).sortedBy { it[1] }) set(x0 + b[0], y0 + b[1], z0 + b[2], b[3])
        val b = Building(p, x0, y0, z0, rot); g.buildings.add(b); g.stir++; if (!g.towns.stranger) { g.bump("built_${p.name}"); g.bump("buildings") }; if (!g.towns.stranger) g.travel.built(b)
        return b
    }
    /** One block, whether or not that stretch of land is awake. */
    fun lay(x: Int, y: Int, z: Int, id: Int) {
        if (y !in 1 until Chunk.H) return
        if (g.world.ready(x, z)) { if (g.world.get(x, y, z) != id) g.world.set(x, y, z, id) } else g.world.edits.getOrPut(Chunk.key(x shr 4, z shr 4)) { ConcurrentHashMap() }[Chunk.idx(x and 15, y, z and 15)] = id.toByte()
        val k = Game.pack(x, y, z); if (B.light[id] > 0) g.lights.add(k) else g.lights.remove(k)
        val p = g.player; if (B.solid[id] && y < p.y + 1.9f && y + 1f > p.y && kotlin.math.abs(x + 0.5f - p.x) < 1f && kotlin.math.abs(z + 0.5f - p.z) < 1f) g.inWay = true
    }

    // ------------------------------------------------------------------ while you were away
    /** Days pass here without you: work is done, people arrive, roofs go up. `asleep`: it was you who were gone from the game, not from the world. */
    fun whileAway(days: Int, note: WorldNote, asleep: Boolean = false) {
        if (!g.hasHome) return
        val d = min(days, 40); val news = ArrayList<String>()
        val r = simulate(d, note.newcomers, asleep); g.clearJobs()
        g.needs.dawn(d)?.let { news += it }
        for (n in g.npcs) n.lastWorkDay = g.day
        if (!asleep) g.wild.dawn(d.coerceAtLeast(1))
        note.newcomers = 0
        val built = r.built; val came = r.came.size
        if (built.isNotEmpty()) news += "They built " + built.groupingBy { it }.eachCount().entries.joinToString(", ") { (p, n) -> if (n > 1) "$n × ${p.title}" else (if (p.title[0] in "AEIOU") "an " else "a ") + p.title } + "."
        if (came > 0) news += "$came newcomer${if (came > 1) "s have" else " has"} moved in: " + r.came.take(4).joinToString(", ") { it.name + (it.race?.let { q -> " (${q.one})" } ?: "") } + (if (came > 4) " and others." else ".")
        if (r.to > r.from && r.to >= 0) news += "${g.townName()} is a ${Settlement.levels[r.to]} now."
        if (g.npcs.any { !it.following }) news += "The stockpile has been filling up."
        if (news.isEmpty()) { if (!asleep) g.say("Your Hearth on ${note.name} still burns."); return }
        val quiet = listOf("The well froze and thawed. Somebody named the frog.", "There was a dance. You were missed at it.", "Someone painted a door blue, and now everyone wants a blue door.", "A long argument about soup has been settled, peacefully, by more soup.", "The children have made up a song about you. It's mostly accurate.", "Someone kept your cup where you left it.")
        g.dialog = Dialog(if (asleep) "While you slept" else "Back in ${g.townName()}", (if (asleep) "Your people kept busy.\n\n" else "$days day${if (days > 1) "s have" else " has"} gone by on ${note.name}.\n\n") + news.joinToString("\n\n") + (if (came + built.size > 0 && !asleep) "\n\n${quiet[g.rnd.nextInt(quiet.size)]}" else ""), listOf("Good to be home" to { it: Game -> it.dialog = null }), 0xFFFFB060)
    }
    class Lived(val built: List<Plan>, val came: List<Npc>, val from: Int, val to: Int)
    /** So many days of a town's life, all at once: work, arrivals, new roofs. */
    fun simulate(days: Int, guests: Int = 0, asleep: Boolean = false): Lived {
        val built = ArrayList<Plan>(); val came = ArrayList<Npc>(); val lvl0 = Settlement.level(g); var due = guests
        for (b in g.buildings.toList()) if (!b.done) { g.buildings.remove(b); raise(b.plan, intArrayOf(b.x, b.y, b.z, b.rot)); built += b.plan }
        for (k in 0 until days) {
            if (k < 12 || k % 3 == 0) { for (n in g.npcs) if (!n.following) g.workOnce(n); g.townYield() }
            if (!asleep) {
                val free = g.housing() - g.pop(); val lvl = Settlement.level(g)
                repeat(min(free, if (lvl >= 5) 2 else 1)) { if (due > 0 || g.rnd.nextFloat() < (if (lvl >= 1) 0.55f else 0.25f) * thin(g.pop()) && g.npcs.isNotEmpty()) { if (due > 0) due--; val n = newcomer(); g.npcs.add(n); came += n; g.bump("recruit") } }
            }
            if (on && built.size < 14) { effort = min(store(), effort + workers() * PER_DAY * g.neighbors.help); var guard = 0
                while (guard++ < 3) { val p = next() ?: break; if (effort < price(p)) break; val s = site(p); if (s == null) { skip[key(p)] = g.day; continue }; effort -= price(p); raise(p, s); built += p } }
            if (!asleep) g.roads.grow()
        }
        if (!asleep) g.kin.live(g.npcs.filter { !it.following && it.home == 0L }, days, g.townName(), true)
        if (!g.towns.stranger) repeat(4) { g.biz.open(true) }
        return Lived(built, came, lvl0, Settlement.level(g))
    }
    fun newcomer(): Npc { val race = g.worlds.planet?.race; val n = if (race != null && g.rnd.nextFloat() < 0.6f) g.worlds.native(race, g.rnd) else if (g.worlds.away && g.rnd.nextFloat() < 0.3f) g.worlds.native(Race.entries.random(g.rnd), g.rnd) else Npcs.make(g.rnd); n.recruited = true; n.hutBuilt = true; n.wantN = 0; return n }

    /** At dawn, word comes from the places you've settled on other worlds. */
    fun dawn() {
        for (n in g.worlds.notes.values) { if (n.id == g.worlds.id || n.level < 0 || n.pop < 1 || g.rnd.nextFloat() > 0.3f) continue
            g.say("Word from ${n.colony} on ${n.name}: " + when (g.rnd.nextInt(5)) { 0 -> { n.newcomers++; "someone new has asked to stay." }; 1 -> "a good harvest, and too much soup."; 2 -> "they've started building again."; 3 -> "strange lights over the hill, and nobody minds."; else -> "all's well. They ask when you're coming back." }) }
    }
    companion object { const val PER_DAY = 9f }
}
