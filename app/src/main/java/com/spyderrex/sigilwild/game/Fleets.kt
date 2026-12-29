package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.StarSystem
import kotlin.math.max
import kotlin.math.min

/** Somewhere worth digging: the asteroids round a star, or a world where nobody lives. */
class Lode(val job: Int, val key: Long, val name: String, val goods: List<Pair<Int, Int>>, val days: Float)
/** Something that could be put up out there. No berth: a colony that could do with a hand. */
class Undertaking(val kind: Berth?, val star: StarSystem, val p: Planet?, val name: String, val days: Float)
/** A fleet that isn't yours, somewhere you know about. */
class Trouble(val star: StarSystem, val a: Armada)

/**
 * The ships that go to work. Prospectors dig in the asteroids and on empty worlds, and bring it home. Builders put up mines, stations,
 * skyhooks and mirrors, and lend a hand where there's a town going up. Warships see to it that all of the others come home. Left to
 * themselves, they get on with it. Told what to do, they do that.
 */
class Fleets(private val g: Game, private val s: Skyships) {
    companion object {
        const val ROCKS = 0; const val WORLD = 1
        /** Helping a colony, for a builder. The rest are the numbers of what's being built. */
        const val HELP = 9
        private const val LOW = 0xFFL
    }
    private val r get() = g.rnd; private val now get() = g.day + g.time
    private fun flag(k: String) = g.stat(k) > 0
    var digging: Boolean get() = !flag("ships_nodig"); set(v) { g.stats["ships_nodig"] = if (v) 0 else 1 }
    var building: Boolean get() = !flag("ships_nobuild"); set(v) { g.stats["ships_nobuild"] = if (v) 0 else 1 }
    var guarding: Boolean get() = !flag("ships_noguard"); set(v) { g.stats["ships_noguard"] = if (v) 0 else 1 }

    fun starOf(w: Long) = w and LOW.inv()
    private fun star(k: Long): StarSystem? = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(k), Cosmos.sxOf(k), Cosmos.syOf(k))
    fun starName(k: Long) = star(k)?.let { if (it.isHome) "home" else it.name } ?: "somewhere"
    private fun held(id: Long) = g.stars.frontAt(id)?.let { g.stars.state(it) in 1..2 } == true
    /** Every star you know of within reach of a world of yours, nearest first. */
    private fun known(w: Long, reach: Float): List<StarSystem> {
        // everybody aboard every ship wants to know this, several times a day, and it's the same for all of them till something changes
        val n = ((g.day * 8L + (g.time * 8f).toLong()) * 31 + g.stats.size) * 31 + g.colonies.list.size * 7 + g.frontier.posts.size; if (n != knownAt) { knownAt = n; knew.clear() }
        return knew.getOrPut(w to reach) { ask(w, reach) }
    }
    private var knownAt = -1L; private val knew = HashMap<Pair<Long, Float>, List<StarSystem>>()
    private fun ask(w: Long, reach: Float): List<StarSystem> {
        val l = LinkedHashSet<Long>(); l += 0L; l += starOf(w); for (x in s.worlds()) l += starOf(x); for (p in g.frontier.posts) l += p.key
        for (k in g.stats.keys) if (k.startsWith("sys_") && g.stat(k) > 0) k.substring(4).toLongOrNull()?.let { l += it }
        return l.mapNotNull { star(it) }.map { it to s.leg(w, it.key) }.filter { it.second <= reach }.sortedBy { it.second }.take(40).map { it.first }
    }
    private fun ask(q: Skyship, title: String, text: String, o: List<Pair<String, (Game) -> Unit>>) { g.dialog = Dialog(title, text, o, q.kind.color) }
    private val close = { z: Game -> z.dialog = null }

    // ------------------------------------------------------------------ digging
    fun lodes(w: Long): List<Lode> {
        val out = ArrayList<Lode>()
        for (sys in known(w, 1.7f)) { val d = s.leg(w, sys.key)
            out += Lode(ROCKS, sys.key, if (sys.isHome) "the asteroids at home" else "the asteroids at ${sys.name}", listOf(I.IRON to 14, I.COAL to 12, I.STAR_METAL to 3) + (if (sys.isHome) emptyList() else listOf(I.GOLD to 1)), d)
            for (p in sys.planets) if (!p.isHome && p.race == null && g.colonies.at(p.id) == null && !held(p.id) && !Cosmos.isDeck(p.id)) out += Lode(WORLD, p.id, p.name, g.frontier.lodeOf(p.kind).map { it.first to it.second * 4 }, d) }
        return out
    }
    fun spot(q: Skyship) = if (q.job == WORLD) s.worldName(q.to) else if (q.to == 0L) "the asteroids at home" else "the asteroids at ${starName(q.to)}"
    fun dig(q: Skyship, t: Float) { when (q.state) {
        0 -> { val busy = s.all.filter { it !== q && it.kind == ShipKind.PROSPECTOR && it.state in 1..2 }.map { it.to to it.job }
            if (!q.fixed) { if (!digging) { q.until = now + 0.1f; return }; val l = lodes(q.world)
                // whatever there's least of, somewhere not too far, and not where somebody's already digging
                val c = (l.filter { (it.key to it.job) !in busy }.ifEmpty { l }).minByOrNull { v -> v.goods.minOf { min(400, g.works.yard.count(it.first)) } + v.days * 60f + r.nextInt(70) } ?: run { q.until = now + 0.4f; return }; q.aim = c.key; q.aimJob = c.job }
            q.to = q.aim; q.job = q.aimJob; q.state = 1; q.since = t; q.until = t + max(0.12f, s.leg(q.world, q.to)) }
        1 -> { q.state = 2; q.since = t; q.until = t + 0.45f }
        2 -> { q.state = 3; q.since = t; q.until = t + max(0.12f, s.leg(q.to, q.world)); val k = 1f + min(6, q.trips) * 0.08f; val l = lodes(q.world).firstOrNull { it.key == q.to && it.job == q.job }?.goods ?: listOf(I.IRON to 10, I.COAL to 10)
            q.goods = l.map { it.first to max(1, (it.second * k).toInt()) }; g.bump("sky_digs")
            if (r.nextFloat() < 0.08f) { val odd = listOf(I.STARGLASS to 4, I.GLIMMER to 6, I.ECHO to 1, I.GOLD to 3).random(r); q.goods = q.goods + odd; g.kin.tell("${s.cap(q.name)} dug up something nobody was looking for: ${s.list(listOf(odd))}.") } }
        else -> { s.deliver(q, q.world, q.goods); s.home(q, t, 0.25f) }
    } }
    fun pickLode(q: Skyship) {
        val l = lodes(q.world); val o = ArrayList<Pair<String, (Game) -> Unit>>(); val c = q.captain.first
        for (v in l.take(9)) o += "${s.cap(v.name)}: ${s.list(v.goods)}, ${s.inTime(v.days).removePrefix("in ").removePrefix("within ")} away" to { z: Game -> z.dialog = null; q.fixed = true; q.aim = v.key; q.aimJob = v.job; if (q.state == 0) q.until = min(q.until, z.day + z.time); z.sound(Sfx.QUEST); z.saveRequested = true
            z.say(if (q.state == 0) "${s.cap(q.name)} is off to ${v.name}, and will keep going back there until you say otherwise." else "${s.cap(q.name)} will dig at ${v.name} from her next trip on.") }
        o += "Wherever you think best" to { z: Game -> z.dialog = null; q.fixed = false; digging = true; if (q.state == 0) q.until = min(q.until, z.day + z.time); z.saveRequested = true; z.say("\"Right you are,\" says $c. \"I've a nose for it.\"") }
        o += "Carry on as you are" to close
        ask(q, "What shall we dig for?", "There's a jar of dirt on the table from everywhere this ship has ever been, all in a row, with labels.\n\n(What they dig goes to ${if (q.world == 0L) "the Yard at home" else "the stockpile on ${s.worldName(q.world)}"}, trip after trip.)", o)
    }

    // ------------------------------------------------------------------ building
    /** What could be put up, or helped along, from a world of yours. */
    fun sites(w: Long, reach: Float = 1.7f): List<Undertaking> {
        val out = ArrayList<Undertaking>(); val f = g.frontier
        for (c in g.colonies.list) if (c.due == 0 && c.stage < 5 && s.leg(w, c.world) <= reach) star(c.world)?.let { out += Undertaking(null, it, Cosmos.planet(g.homeSeed, c.world), c.name, s.leg(w, c.world)) }
        for (sys in known(w, reach)) for ((k, p) in f.sites(sys)) { if (p != null && (g.peoples.shut(p) || held(p.id))) continue; out += Undertaking(k, sys, p, if (p != null) p.name else if (sys.isHome) "home" else sys.name, s.leg(w, sys.key)) }
        return out
    }
    /** What they'd choose: near your own people first, and the useful things before the grand ones. */
    private fun fancy(q: Skyship): Undertaking? {
        val taken = s.all.filter { it !== q && it.kind == ShipKind.BUILDER && it.state in 1..2 }.map { it.to to it.job }; val mine = s.worlds().map { starOf(it) }.toSet(); val full = g.frontier.posts.size >= min(36, 4 + s.worlds().size * 3)
        val order = intArrayOf(2, 0, 3, 1); val l = sites(q.world, 1.4f).filter { v -> (key(v) to job(v)) !in taken && (v.kind == null || !full && v.star.key in mine) }
        return l.minByOrNull { v -> (if (v.kind == null) 45 + r.nextInt(40) else g.frontier.at(v.star.key).size * 18 + order[v.kind.ordinal] * 6) + v.days * 40f + r.nextInt(12) }
    }
    private fun key(v: Undertaking) = if (v.kind == null || v.kind == Berth.HOOK) v.p!!.id else v.star.key
    private fun job(v: Undertaking) = v.kind?.ordinal ?: HELP
    fun project(q: Skyship) = if (q.job == HELP) "to lend a hand in ${s.townOn(q.to)}" else Berth.entries.getOrNull(q.job)?.let { "to put up ${g.towns.article(it.title.lowercase())}" } ?: "to see what wants doing"
    fun build(q: Skyship, t: Float) { when (q.state) {
        0 -> { if (!q.fixed) { if (!building) { q.until = now + 0.1f; return }; val v = fancy(q) ?: run { q.until = now + 0.5f; return }; q.aim = key(v); q.aimJob = job(v) }
            q.fixed = false; q.to = q.aim; q.job = q.aimJob; q.state = 1; q.since = t; q.until = t + max(0.12f, s.leg(q.world, q.to)) }
        1 -> { q.state = 2; q.since = t; q.until = t + (if (q.job == HELP) 0.6f else if (q.job == Berth.STATION.ordinal) 1.4f else 0.9f) }
        2 -> { q.state = 3; q.since = t; q.until = t + max(0.12f, s.leg(q.to, q.world)); raised(q) }
        else -> s.home(q, t, 0.7f)
    } }
    private fun raised(q: Skyship) {
        if (q.job == HELP) { val c = g.colonies.at(q.to) ?: return; c.grown += 2.5f; c.heart = min(100f, c.heart + 6f); g.bump("sky_helped"); g.kin.tell("${s.cap(q.name)} has spent the day helping in ${c.name}: ${listOf("they've a new roof on the hall", "there's a second well now", "the road goes all the way round", "somebody's finally mended the gate").random(r)}."); return }
        val k = Berth.entries.getOrNull(q.job) ?: return; val sys = star(q.to) ?: return; val p = if (k == Berth.HOOK) Cosmos.planet(g.homeSeed, q.to) else null
        val b = g.frontier.raise(k, sys, p) ?: return; g.bump("sky_built"); val at = if (sys.isHome) "under your own suns" else "at ${sys.name}"; g.kin.tell("${s.cap(q.name)} has put up ${g.towns.article(k.title.lowercase())} $at: ${b.name}.")
        if (g.stat("sky_built") == 1 || q.asked) s.post(Dialog("${b.name} is open", "\"It's up,\" says ${q.captain.first}, on the radio, over the sound of a great many people hammering one last thing. \"It's straight, too. We checked it with a cup of tea.\"\n\n(${s.cap(q.name)} has put up ${g.towns.article(k.title.lowercase())} $at. ${k.blurb} You'll find it on the Space page in the Journal.)", listOf("Well done, all of you" to close), q.kind.color))
        else g.say("${s.cap(q.name)} has finished ${b.name}: ${g.towns.article(k.title.lowercase())}, $at.")
    }
    fun pickSite(q: Skyship) {
        val l = sites(q.world); val o = ArrayList<Pair<String, (Game) -> Unit>>(); val c = q.captain.first
        // something of everything, near first
        val pick = (l.filter { it.kind == null }.take(3) + Berth.entries.flatMap { k -> l.filter { it.kind == k }.take(if (k == Berth.HOOK) 3 else 2) }).sortedBy { it.days }
        for (v in pick) o += (if (v.kind == null) "Lend a hand in ${v.name}, on ${v.p?.name}" else "${v.kind.title}, ${if (v.p != null) "over ${v.p.name}" else if (v.star.isHome) "at home" else "at ${v.star.name}"}") + ", ${s.inTime(v.days).removePrefix("in ").removePrefix("within ")} away" to { z: Game -> z.dialog = null; q.fixed = true; q.aim = key(v); q.aimJob = job(v); q.asked = true; if (q.state == 0) q.until = min(q.until, z.day + z.time); z.sound(Sfx.HAMMER); z.saveRequested = true
            z.say(if (q.state == 0) "${s.cap(q.name)} is loading up, and will be off directly." else "${s.cap(q.name)} will see to that as soon as she's home.") }
        o += "Whatever you think wants doing" to { z: Game -> z.dialog = null; q.fixed = false; building = true; if (q.state == 0) q.until = min(q.until, z.day + z.time); z.saveRequested = true; z.say("\"There's always something,\" says $c, and goes to find a hammer.") }
        o += "Nothing just now" to close
        ask(q, "What shall we build?", (if (pick.isEmpty()) "\"There's nothing left to build,\" says $c, looking a bit lost. \"Not within reach. Find us some more sky.\"" else "$c takes the pencil from behind one ear, and finds there's another one behind the other.") + "\n\n(They bring everything they need with them. It costs you nothing but the time.)", o)
    }

    // ------------------------------------------------------------------ fighting
    fun ready(q: Skyship) = q.kind == ShipKind.WARSHIP && !q.hired && q.state == 0 && now >= q.mend
    fun idle() = s.all.filter { ready(it) }
    /** Warships in port on a world, with their lamps lit. */
    fun guns(w: Long) = s.all.count { ready(it) && it.world == w }
    /** Warships at a star, whatever they're doing there. */
    fun near(k: Long) = s.all.count { it.kind == ShipKind.WARSHIP && !it.hired && now >= it.mend && (it.state == 0 && starOf(it.world) == k || it.state == 2 && it.to == k) }
    fun power(q: Skyship) = 10f + min(8, q.trips)
    fun might(l: List<Skyship>) = l.sumOf { power(it).toDouble() }.toFloat() + g.frontier.fleet[2] * 5f
    fun need(a: Armada) = a.darts + a.guns * 2f + a.great * 8f + a.lvl
    fun odds(mine: Float, theirs: Float) = ((mine / max(1f, theirs) - 0.5f) / 0.95f).coerceIn(0.04f, 0.97f)
    fun words(o: Float) = when { o >= 0.9f -> "they'd win"; o >= 0.65f -> "they'd probably win"; o >= 0.4f -> "it could go either way"; o >= 0.15f -> "they'd probably be beaten back"; else -> "they'd be beaten back" }
    /** Everybody hostile that you know about. The flagship is yours to deal with. */
    fun troubles(reach: Float = 2.4f): List<Trouble> { val out = ArrayList<Trouble>(); for (sys in known(0L, reach)) for (a in g.stars.fleets(sys)) if (a.kind != Armada.FLAGSHIP) out += Trouble(sys, a); return out }
    fun send(l: List<Skyship>, v: Trouble, asked: Boolean) {
        if (l.isEmpty()) return; val d = max(0.12f, l.maxOf { s.leg(it.world, v.star.key) })
        for (q in l) { q.foe = v.a.key; q.word = v.a.title; q.asked = asked; q.to = v.star.key; q.job = 0; q.state = 1; q.since = now; q.until = now + d }
        g.bump("sorties"); g.saveRequested = true; if (asked) { g.sound(Sfx.LAUNCH); g.say("${names(l)} ${if (l.size == 1) "is" else "are"} on the way. They'll be there ${s.inTime(d)}.") } else g.kin.tell("${names(l)} went out after ${v.a.title.replaceFirstChar { it.lowercase() }}.")
    }
    private fun names(l: List<Skyship>) = when (l.size) { 1 -> s.cap(l[0].name); 2 -> "${s.cap(l[0].name)} and ${l[1].name}"; else -> "${s.cap(l[0].name)} and ${l.size - 1} others" }
    /** Left to themselves, they only go after black ships, and only when they can win. Whom you're at war with is your business. */
    private fun hunt(q: Skyship): Boolean {
        val l = s.all.filter { ready(it) && it.world == q.world }; val gone = s.all.filter { it.state in 1..2 }.map { it.foe }.toSet(); val mine = s.worlds().map { starOf(it) }.toSet() + g.frontier.posts.map { it.key }
        val v = troubles().filter { it.a.key !in gone && (it.a.kind == Armada.RAID || it.a.kind == Armada.LANDING || it.a.kind == Armada.REMNANT && it.star.key in mine) }.sortedBy { need(it.a) }
        for (t in v) { val k = ArrayList<Skyship>(); for (x in listOf(q) + l.filter { it !== q }.sortedByDescending { power(it) }) { k += x; if (odds(might(k), need(t.a)) >= 0.75f) { send(k, t, false); return true } } }
        return false
    }
    fun wage(q: Skyship, t: Float) { when (q.state) {
        0 -> { if (now < q.mend) { q.until = q.mend; return }; if (!guarding) { q.until = now + 0.1f; return }; if (hunt(q)) return
            // nobody to chase: once round the lamps, to be seen
            val l = (s.worlds().map { starOf(it) } + g.frontier.posts.map { it.key }).distinct().filter { s.leg(q.world, it) < 1.2f }
            if (l.isNotEmpty() && r.nextFloat() < 0.35f && s.all.count { it.kind == ShipKind.WARSHIP && it.world == q.world && it.state == 0 } > 1) { q.foe = ""; q.word = ""; q.to = l.random(r); q.job = 0; q.state = 1; q.since = t; q.until = t + max(0.12f, s.leg(q.world, q.to)) } else q.until = now + 0.25f }
        1 -> { q.state = 2; q.since = t; q.until = t + (if (q.foe.isEmpty()) 0.4f else 0.1f) }
        2 -> if (q.foe.isEmpty()) { q.state = 3; q.since = t; q.until = t + max(0.12f, s.leg(q.to, q.world)) } else fight(q, t)
        else -> { q.foe = ""; q.word = ""; s.home(q, t, 0.3f) }
    } }
    private fun fight(q: Skyship, t: Float) {
        val key = q.foe; val l = s.all.filter { it.kind == ShipKind.WARSHIP && it.foe == key && it.state in 1..2 }; val sys = star(q.to)
        // you're there, and it isn't over yet
        if (g.space.active && g.space.sys.key == q.to && g.space.fight.fray?.a?.key == key) { for (x in l) { x.state = 2; x.until = now + 0.05f }; return }
        val a = sys?.let { z -> g.stars.fleets(z).firstOrNull { it.key == key } }; val at = starName(q.to).let { if (it == "home") "over home" else "at $it" }; val asked = l.any { it.asked }
        fun back(hurt: Boolean) { for (x in l) { x.foe = ""; x.state = 3; x.since = t; x.until = t + max(0.12f, s.leg(x.to, x.world)); if (hurt) x.mend = x.until + 1.8f } }
        if (a == null) { back(false); if (asked) g.say("${names(l)} got there, and there was nobody left to fight."); return }
        val won = r.nextFloat() < odds(might(l), need(a)); back(!won)
        if (won) {
            val silver = 30 + a.lvl * 12 + a.darts * 4; val loot = arrayListOf(I.SILVER to silver, I.STAR_METAL to 2 + a.lvl / 3); if (a.kind == Armada.BLOCKADE || a.kind == Armada.REMNANT || a.kind == Armada.LANDING) loot += I.SHEAR_CORE to 1; for ((i, n) in loot) g.works.put(i, n)
            val then = g.stars.settled(a); g.bump("fleet_wins"); g.gainXp(20 + a.lvl * 4); g.kin.tell("${names(l)} saw off ${a.title.replaceFirstChar { it.lowercase() }}."); g.space.refresh()
            if (asked || a.kind == Armada.LANDING) s.post(Dialog("Won, $at", "\"That's them seen off,\" says ${l[0].captain.first}. There's singing in the background, and somebody is asking who's got the bandages, in the voice of somebody who's found the biscuits instead.\n\n$then\n\n(${names(l)} beat ${a.title.replaceFirstChar { it.lowercase() }}, and ${if (l.size == 1) "is" else "are"} on the way home. To the Yard: ${s.list(loot)}.)", listOf("Well fought" to close), 0xFF9AE8B0))
            else g.say("${names(l)} saw off ${a.title.replaceFirstChar { it.lowercase() }}, $at.")
        } else {
            g.bump("fleet_losses"); g.kin.tell("${names(l)} had to turn back from ${a.title.replaceFirstChar { it.lowercase() }}."); val say = "\"Everybody's here,\" says ${l[0].captain.first}. \"I've counted twice. The ship's got a new window, that's all, and it's not where I'd have put one.\""
            if (asked) s.post(Dialog("Beaten back, $at", "$say\n\n(There were too many of them. Nobody's lost, but ${if (l.size == 1) "the ship needs" else "the ships need"} two days in the yard. More warships would do it, or a hand from you: when you fly to a fight, any warships at that star fight beside you.)", listOf("Come home, and get mended" to close), 0xFFFF8A7A)) else g.say("${names(l)} had to turn back from ${a.title.replaceFirstChar { it.lowercase() }}. Nobody's lost.")
        }
        g.sound(if (won) Sfx.VICTORY else Sfx.HURT, pitch = if (won) 1f else 0.6f); g.saveRequested = true
    }
    /** Who's out there, and who'll go. */
    fun table() {
        val l = idle(); val v = troubles().sortedBy { need(it.a) }; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val all = s.all.count { it.kind == ShipKind.WARSHIP && !it.hired }
        for (t in v.take(9)) o += "${t.a.title}, ${if (t.star.isHome) "under your own suns" else "at ${t.star.name}"}" + (if (l.isEmpty()) "" else ": ${words(odds(might(l), need(t.a)))}") to { z: Game -> z.ships.crews.muster(t) }
        o += (if (v.isEmpty()) "Good" else "Nobody, for now") to close
        g.dialog = Dialog("The war table", (if (v.isEmpty()) "The map's laid out, with a cup at each corner, and there's nothing on it. Nobody anywhere is making trouble that you know of." else "The map's laid out, with a cup at each corner. Every black pin is somebody's fleet.") + "\n\n(${if (all == 0) "You have no warships yet. Your cities build them, or you can order one from the Ships page." else if (l.isEmpty()) "All $all of your warships are out, or being mended." else if (all == 1) "Your warship is ready to go." else if (l.size == all) "All $all of your warships are ready to go." else "${l.size} of your $all warships ${if (l.size == 1) "is" else "are"} ready to go."}${if (v.any { it.a.kind == Armada.NATION }) " Beating a people's fleet means they can't land more soldiers for a week." else ""})", o, ShipKind.WARSHIP.color)
    }
    fun muster(t: Trouble) {
        val l = idle().sortedByDescending { power(it) }; val o = ArrayList<Pair<String, (Game) -> Unit>>(); if (l.isEmpty()) { g.dialog = Dialog("Nobody to send", "They're all out, or in the yard with the kettle on. Ask again in a day.", listOf("All right" to close), ShipKind.WARSHIP.color); return }
        for (n in listOf(1, (l.size + 1) / 2, l.size).distinct()) { val k = l.take(n); o += "Send ${if (n == l.size && n > 1) "all $n" else if (n == 1) l[0].name else "$n"}: ${words(odds(might(k), need(t.a)))}" to { z: Game -> z.dialog = null; if (z.stars.fleets(t.star).none { it.key == t.a.key }) z.say("They've gone already.") else z.ships.crews.send(k.filter { ready(it) }, t, true) } }
        o += "Not this one" to { z: Game -> z.ships.crews.table() }
        g.dialog = Dialog(t.a.title, "${t.a.about}\n\n${t.a.darts} fighters, ${t.a.guns} ${if (t.a.guns == 1) "gunship" else "gunships"}${if (t.a.great > 0) ", and a carrier" else ""}, ${if (t.star.isHome) "under your own suns" else "at ${t.star.name}"}. They could be there ${s.inTime(max(0.12f, l.maxOf { s.leg(it.world, t.star.key) }))}.\n\n(Nobody's lost if it goes badly. The ships are two days in the yard, and that's all. You can fly there and fight beside them.)", o, ShipKind.WARSHIP.color)
    }

    // ------------------------------------------------------------------ in words
    fun line(q: Skyship): String { val d = s.inTime(q.until - now); val port = "In port${s.slip(q)?.let { ", at ${it.name}" } ?: ""}"
        return when (q.kind) {
            ShipKind.PROSPECTOR -> when (q.state) { 0 -> port + (if (!digging && !q.fixed) ", waiting to be told where to dig" else ", filling her flasks"); 1 -> "On her way to ${spot(q)}: there $d"; 2 -> "Digging: ${spot(q)}. Done $d"; else -> "On her way home with ${s.list(q.goods)}: there $d" }
            ShipKind.BUILDER -> when (q.state) { 0 -> port + (if (!building && !q.fixed) ", waiting to be told what to build" else ", loading timber"); 1 -> "On her way ${project(q)}${if (q.job == HELP) "" else if (q.job == Berth.HOOK.ordinal) " over ${s.worldName(q.to)}" else if (q.to == 0L) " at home" else " at ${starName(q.to)}"}: there $d"; 2 -> if (q.job == HELP) "Lending a hand in ${s.townOn(q.to)}. Done $d" else "Hammering. It'll be up $d"; else -> "On her way home, with sawdust in everything: there $d" }
            else -> when (q.state) { 0 -> if (now < q.mend) "Being mended: ready ${s.inTime(q.mend - now)}" else "$port, keeping watch"; 1 -> if (q.foe.isEmpty()) "Out on patrol" else "Off to fight ${q.word.replaceFirstChar { it.lowercase() }}: there $d"; 2 -> if (q.foe.isEmpty()) "On patrol, ${if (q.to == 0L) "round home" else "at ${starName(q.to)}"}" else "Fighting ${q.word.replaceFirstChar { it.lowercase() }}"; else -> "On her way home${if (now < q.mend) ", with a few new holes" else ""}: there $d" }
        } }
}
