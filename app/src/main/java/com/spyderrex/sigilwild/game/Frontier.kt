package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Deck
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.StarKind
import com.spyderrex.sigilwild.engine.StarSystem
import com.spyderrex.sigilwild.engine.WorldKind
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What your people can build between the worlds, and what it grows into. */
enum class Berth(val title: String, val blurb: String, val forms: List<String>, val cost: List<Pair<Int, Int>>, val color: Long) {
    STATION("Space station", "A town in the sky: somewhere to dock, trade, live, and build ships. You can walk about in it.", listOf("Outpost", "Ring station", "Great ring", "Orbital city", "Star citadel"), listOf(B.HULL to 24, I.STEEL to 8, B.GLASS to 12, B.AETHER_LAMP to 2), 0x9AE8FF),
    ROCKS("Asteroid mine", "Drills in the asteroid field: iron, coal and star metal, and later gold.", listOf("Prospector's rig", "Drill platform", "Asteroid works", "Ore city", "Moon-eater"), listOf(B.HULL to 16, I.STEEL to 6, I.BRASS_INGOT to 4), 0xE0A860),
    HOOK("Skyhook", "A cable let down onto a world, that lifts what it's rich in straight up into orbit.", listOf("Tether", "Twin tether", "Skyhook works", "Cargo crown", "World lift"), listOf(B.HULL to 18, I.STEEL to 10, I.CLOTH to 6), 0x9AE08A),
    SUN("Sun harvester", "Mirrors round a star, catching what it throws away: star fuel, and at home, power.", listOf("Mirror", "String of mirrors", "Sun harp", "Crown of mirrors", "Cradle of the sun"), listOf(B.HULL to 20, B.GLASS to 20, I.BRASS_INGOT to 6, I.AETHER to 4), 0xFFD070),
}
/** What a station can have added to it. In the order they stand on its deck. */
enum class Fitting(val title: String, val desc: String, val least: Int, val cost: List<Pair<Int, Int>>) {
    DEPOT("Fuel depot", "Fills your tanks for nothing, and brews star fuel every day", 1, listOf(B.HULL to 8, I.BRASS_INGOT to 6, I.STARFUEL to 4)),
    HOMES("Quarters", "Room for twice as many people", 1, listOf(B.HULL to 12, B.PLANKS to 30, I.CLOTH to 6)),
    GARDEN("Hanging garden", "Bread and jam every day, and something green to look at", 1, listOf(B.DIRT to 20, I.SEEDS to 6, B.GLASS to 12)),
    MARKET("Market deck", "Ships of every people stop to trade: twice the silver", 1, listOf(B.PLANKS to 24, I.CLOTH to 8, I.SILVER to 200)),
    SHIPYARD("Shipyard", "Builds bigger ships for you, and freighters, surveyors and escorts", 2, listOf(B.HULL to 30, I.STEEL to 14, I.BRASS_INGOT to 10)),
    GUNS("Lamp batteries", "Looks after everything of yours around this star", 2, listOf(B.HULL to 16, I.STEEL to 10, I.AETHER_LENS to 4)),
    SCOPE("Observatory", "Charts another star every few days, and tells you what's there", 2, listOf(B.HULL to 10, B.SKYGLASS to 12, I.STARGLASS to 4)),
    INN("The Long Window", "A tavern with a view. People come from other stars just to sit in it", 2, listOf(B.PLANKS to 30, B.SKYGLASS to 8, I.HONEYCAKE to 4)),
    GATE("Star road gate", "Step from here to any other station of yours that has one, however far", 3, listOf(B.HULL to 20, I.STARGLASS to 12, I.AETHER to 12, I.WORLD_HEART to 1)),
    LAB("Workshops", "Thinking Plates, star glass and aether, every day", 3, listOf(B.HULL to 16, I.CIRCUIT to 4, I.BRASS_INGOT to 12)),
}
/** Ships that go about their own business for you. */
enum class Vessel(val title: String, val plural: String, val desc: String, val cost: List<Pair<Int, Int>>) {
    FREIGHTER("Freighter", "Freighters", "Everything you have out there gives a fifth more", listOf(B.HULL to 20, I.STEEL to 8, B.PLANKS to 20, I.SILVER to 150)),
    SURVEYOR("Surveyor", "Surveyors", "Goes from star to star and sends word of what it finds", listOf(B.HULL to 12, I.STARGLASS to 4, I.BRASS_INGOT to 4, I.SILVER to 120)),
    ESCORT("Escort", "Escorts", "Guards your works, and flies beside you in a fight", listOf(B.HULL to 16, I.STAR_METAL to 6, I.STEEL to 6, I.SILVER to 200)),
}
/** Something of yours, hanging in the dark. `key`: which star. `world`: which world it hangs over, for those that do. */
class Post(val id: Int, val kind: Berth, val key: Long, val world: Long, val since: Int) {
    @Volatile var stage = 1; @Volatile var work = 0f; @Volatile var fits = 0; @Volatile var name = ""; var hurt = -1; var total = 0
    val form get() = kind.forms[(stage - 1).coerceIn(0, 4)]
    val deck get() = Cosmos.deckId(key)
    fun has(f: Fitting) = fits and (1 shl f.ordinal) != 0
    val fitted get() = Integer.bitCount(fits)
}
/** Somebody wants something done out there. */
class Job(val kind: Int, val key: Long, val item: Int, val n: Int, val start: Int, val silver: Int, val gift: Int, val gifts: Int, val title: String, val text: String)
class Strike(val post: Int, val day: Int, val n: Int)

/**
 * Everything of yours between the worlds and among the stars: stations you can walk about in, mines in the asteroids, cables let down
 * onto worlds, mirrors round suns, and the ships that go between them. It all goes on by itself, wherever you are; there's no end of
 * stars to do it at, and always somebody out there with a favor to ask.
 */
class Frontier(private val g: Game) {
    companion object {
        const val TOWN = -777777L
        const val CHART = 0; const val HUNT = 1; const val DRILL = 2; const val HAUL = 3; const val SING = 4; const val FIRST = 5; const val LOST = 6
        val days = floatArrayOf(0f, 2f, 4f, 6f, 9f, 1e9f)
        /** How much has to have been added to a station before it's worth its growing. */
        val wants = intArrayOf(0, 1, 3, 5, 8, 99)
        private val folk = intArrayOf(0, 6, 18, 45, 110, 260)
        /** The ships you can have, after the first two. */
        val HULLS = listOf(
            Triple("the Lodestar", "Three decks, a hangar with two fighters in it, and a drive that can see a good deal farther than you can. The Longthread rides in her hold: that's what you'll go down to worlds in.", listOf(listOf(B.HULL to 48, I.STEEL to 20, I.STAR_METAL to 16), listOf(I.STARGLASS to 14, I.CIRCUIT to 6, I.WORLD_HEART to 2))),
            Triple("the Everhome", "Not a ship so much as a place that goes. There's a garden under the glass, four fighters, a bed that's yours, and a door down to all your stores, wherever you are.", listOf(listOf(B.HULL to 120, I.STEEL to 60, I.STAR_METAL to 40), listOf(I.CIRCUIT to 24, I.STARGLASS to 40, I.AETHER to 30), listOf(I.WORLD_HEART to 4, I.GOLD to 12, I.SILVER to 3000))))
    }
    val posts = CopyOnWriteArrayList<Post>()
    val fleet = IntArray(3)
    /** What you've called your ship, if you've called it anything. */
    @Volatile var called = ""
    @Volatile var job: Job? = null; @Volatile var offers: List<Job> = emptyList()
    @Volatile var strike: Strike? = null
    private val letters = java.util.ArrayDeque<Dialog>(); fun news(): Dialog? = letters.poll()
    private val r get() = g.rnd
    private val ok = "Right" to { z: Game -> z.dialog = null }
    private var next = 1; private var last = -1

    // ------------------------------------------------------------------ what's yours
    fun sys(key: Long): StarSystem? = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(key), Cosmos.sxOf(key), Cosmos.syOf(key))
    fun at(key: Long) = posts.filter { it.key == key }
    fun station(key: Long) = posts.firstOrNull { it.key == key && it.kind == Berth.STATION }
    fun post(id: Int) = posts.firstOrNull { it.id == id }
    /** The star you're at: out in space, or standing on one of its worlds. */
    val here: StarSystem get() = if (g.space.active) g.space.sys else sys(Cosmos.pack(Cosmos.galaxyOf(g.worlds.id), Cosmos.sxOf(g.worlds.id), Cosmos.syOf(g.worlds.id), 0))!!
    /** The station whose deck you're standing on. */
    val aboard: Post? get() = if (!g.space.active && Cosmos.isDeck(g.worlds.id)) posts.firstOrNull { it.kind == Berth.STATION && it.deck == g.worlds.id } else null
    /** Every star with a station of yours at it belongs to you, as far as anybody's asking. */
    val stars get() = posts.filter { it.kind == Berth.STATION }.map { it.key }.distinct()
    fun people(p: Post) = if (p.kind == Berth.STATION) folk[p.stage] * (if (p.has(Fitting.HOMES)) 2 else 1) else p.stage * 4
    val crew get() = posts.sumOf { people(it) }
    val open get() = g.voyage.tier > 0 && g.stat("launches") > 0
    fun yards() = posts.count { it.has(Fitting.SHIPYARD) }
    fun room(v: Vessel) = yards() * 3 - fleet[v.ordinal]
    /** Power sent home from the mirrors round your own suns. */
    fun power() = posts.filter { it.kind == Berth.SUN && it.key == 0L && it.hurt < g.day }.sumOf { it.stage * 30 }
    /** Can you get at your stores from here? The big ship has a door to them; so has every station. */
    val stores get() = aboard != null || g.space.active && (g.voyage.tier >= 4 || g.space.alongside != null)

    /** What can be laid hands on from where you are: what you carry, the hold, the Yard, and at home the stockpiles too. */
    fun have(id: Int) = g.inv.count(id) + g.voyage.hold.count(id) + g.works.yard.count(id) + (if (!g.worlds.away && g.hasHome) g.stockpile.count(id) + g.towns.others.sumOf { it.stock.count(id) } else 0)
    fun can(c: List<Pair<Int, Int>>) = c.all { have(it.first) >= it.second }
    fun pay(c: List<Pair<Int, Int>>): Boolean {
        if (!can(c)) return false; val from = ArrayList<Inventory>(); from += g.works.yard; if (!g.worlds.away && g.hasHome) { from += g.stockpile; for (t in g.towns.others) from += t.stock }; from += g.voyage.hold; from += g.inv
        for ((id, n) in c) { var k = n; for (i in from) { val q = min(k, i.count(id)); if (q > 0) { i.remove(id, q); k -= q }; if (k <= 0) break } }; g.needs.stale(); return true
    }
    fun list(c: List<Pair<Int, Int>>) = c.joinToString(", ") { "${it.second} ${I.name(it.first)} (${min(have(it.first), it.second)})" }
    /** Something you can't afford yet goes on the list in the Journal. */
    private fun want(key: String, title: String) { if (g.needs.has(key)) g.say("$title is on your list already: Journal, Needs.") else g.needs.pin(key, 1, title) }
    /** What the list in the Journal should say about one of those. */
    fun project(key: String): Pair<String, List<Pair<Int, Int>>>? { val a = key.split("|"); return when (a[0]) {
        "berth" -> Berth.entries.getOrNull(a[1].toIntOrNull() ?: -1)?.let { "Build out there: ${it.title.lowercase()}" to it.cost }
        "fitting" -> Fitting.entries.getOrNull(a.getOrNull(2)?.toIntOrNull() ?: -1)?.let { f -> post(a[1].toIntOrNull() ?: -1)?.takeIf { !it.has(f) }?.let { "${it.name}: ${f.title.lowercase()}" to f.cost } }
        "vessel" -> Vessel.entries.getOrNull(a[1].toIntOrNull() ?: -1)?.let { "Shipyard: ${it.title.lowercase()}" to it.cost }
        "hull" -> nextHull()?.let { (n, c) -> "Shipyard: $n, part ${g.stat("yard_parts") + 1}" to c }
        else -> null } }

    // ------------------------------------------------------------------ building
    /** What could be started at a star, that hasn't been. */
    fun sites(s: StarSystem): List<Pair<Berth, Planet?>> {
        val l = at(s.key); val out = ArrayList<Pair<Berth, Planet?>>(); if (l.none { it.kind == Berth.STATION }) out += Berth.STATION to null; if (l.none { it.kind == Berth.ROCKS }) out += Berth.ROCKS to null
        for (p in s.planets) if (!p.isHome && l.none { it.kind == Berth.HOOK && it.world == p.id }) out += Berth.HOOK to p
        if (s.star != StarKind.HOLE && l.none { it.kind == Berth.SUN }) out += Berth.SUN to null; return out
    }
    /** One more of them, wherever it is and whoever's put it up. */
    fun raise(k: Berth, s: StarSystem, p: Planet?): Post? {
        if (sites(s).none { it.first == k && it.second?.id == p?.id }) return null
        val q = Post(next++, k, s.key, p?.id ?: 0L, g.day); q.name = when (k) { Berth.STATION -> names(s); Berth.ROCKS -> "${star(s)} Rocks"; Berth.HOOK -> "${p!!.name} Skyhook"; Berth.SUN -> "${star(s)} Mirrors" }; posts += q; sync(); g.space.posted()
        g.bump("posts"); g.bump("post_${k.name}"); g.stats["sys_${s.key}"] = max(1, g.stat("sys_${s.key}")); g.saveRequested = true; return q
    }
    fun found(k: Berth, p: Planet?) {
        val s = here; if (!open) { g.say("You'd need a ship that flies, first."); return }; if (sites(s).none { it.first == k && it.second?.id == p?.id }) return
        if (!pay(k.cost)) { want("berth|${k.ordinal}", k.title); return }
        g.needs.finished("berth|${k.ordinal}"); val q = raise(k, s, p) ?: return; g.gainXp(60); g.sound(Sfx.FANFARE); g.saveRequested = true; g.kin.tell("${q.name} is open: ${g.towns.article(k.title.lowercase())}, ${if (s.isHome) "under your own suns" else "at ${s.name}"}."); g.stats["sys_${s.key}"] = max(1, g.stat("sys_${s.key}"))
        val t = when (k) { Berth.STATION -> "It starts as a lamp, a lock and a kettle, in that order.\n\nBy evening there are ${people(q)} people aboard, and somebody has already hung up a sign that says MIND YOUR HEAD, at a height that shows they learned it the hard way.\n\n(Dock with it to fill up, rest, trade, find work, or walk about. Add to it, and it'll grow by itself.)"
            Berth.ROCKS -> "The first drill bites, and slips, and bites again. You can't hear it, of course. You can see them all cheering, though, with nothing coming out.\n\n(What it digs up goes to the Yard at home, every day, wherever you are.)"
            Berth.HOOK -> "They let the cable down for most of an hour. Then, a very long way below, a very small voice on the radio says: \"Got it.\"\n\n(What ${p!!.name} is rich in goes up the cable and home to the Yard, every day.)"
            Berth.SUN -> "It unfolds like a flower that has been told about flowers. For a moment the whole ship is full of somebody else's morning.\n\n(It brews star fuel out of sunlight every day" + (if (s.isHome) ", and sends power home for your works" else "") + ".)" }
        g.dialog = Dialog(q.name, t, listOf(ok), 0xFF000000 or k.color); g.tip("frontier", "Everything you build out there works and grows by itself, at any star, wherever you are. The Space page in the Journal shows it all, and what you could build where you are now.")
    }
    private fun star(s: StarSystem) = if (s.isHome) "Homeward" else s.name
    private fun names(s: StarSystem): String { val l = listOf("Lantern Rest", "High Hope", "The Kettle", "Farlight", "Threadneedle", "Second Breakfast", "Evenfall", "The Long Porch", "Starling", "Halfway There", "Weathervane", "The Bright Room", "Tidewatch", "Candlewick", "The Landing", "Sparrow's Reach"); val used = posts.map { it.name }; return if (s.isHome && "Lantern Rest" !in used) "Lantern Rest" else l.filter { it !in used }.randomOrNull(r) ?: "${s.name} Station" }
    fun rename(p: Post, s: String) { val v = s.trim().take(20); if (v.isEmpty()) return; p.name = v; sync(); g.space.posted(); g.saveRequested = true }
    fun rename(s: String) { called = s.trim().take(20); g.saveRequested = true }

    /** As big as it can get, as things stand. */
    fun top(p: Post): Int = if (p.kind == Berth.STATION) (1..4).firstOrNull { p.stage <= it && p.fitted < wants[it] } ?: 5 else station(p.key)?.let { min(5, it.stage + 1) } ?: 2
    fun waits(p: Post): String? = if (p.stage >= 5) null else if (p.hurt >= g.day) "Being mended." else if (p.stage < top(p)) null else if (p.kind == Berth.STATION) "It'll grow again when it has ${wants[p.stage]} thing${if (wants[p.stage] > 1) "s" else ""} added to it (it has ${p.fitted})." else if (station(p.key) == null) "To grow any bigger it needs a station at this star." else "It'll grow again when the station does."
    private fun pace() = 1f + 0.12f * fleet[0] + (if (g.stat("built_ELEVATOR") > 0) 0.25f else 0f)
    fun price(p: Post) = 80 + p.stage * p.stage * 90
    fun hurry(p: Post) { if (p.stage >= top(p) || p.hurt >= g.day) return; if (!pay(listOf(I.SILVER to price(p)))) { g.say("That would take ${price(p)} silver."); return }; g.sound(Sfx.COINS); up(p) }
    private fun up(p: Post) {
        p.stage++; p.work = 0f; sync(); g.space.posted(); g.bump("post_up"); g.gainXp(20 * p.stage); g.kin.tell("${p.name} has grown: it's ${g.towns.article(p.form.lowercase())} now."); g.say("${p.name} is ${g.towns.article(p.form.lowercase())} now."); g.saveRequested = true
        if (p.stage == 5) letters += Dialog(p.form, when (p.kind) { Berth.STATION -> "There are ${people(p)} people on ${p.name} now. There's a choir. There's a rival choir. Some of the children have never once stood on the ground, and are polite about it when you bring it up.\n\n\"Is it true it just stops?\" one of them asks. \"The outside? At night?\""; Berth.SUN -> "From here the star has a crown on. From far enough off, they say, it looks as though somebody has put a lampshade on it, and is reading."; Berth.ROCKS -> "${p.name} finished a whole asteroid on Tuesday. They kept the last pebble, and put it in a case, and it has a name."; Berth.HOOK -> "There are forty cars on the cable now, going up full and coming down singing. You can see it from the ground: a line drawn on the sky by somebody with a very steady hand." }, listOf(ok), 0xFF000000 or p.kind.color)
    }
    fun add(p: Post, f: Fitting) {
        if (p.has(f) || p.stage < f.least) return; val k = "fitting|${p.id}|${f.ordinal}"; if (!pay(f.cost)) { want(k, f.title); return }
        g.needs.finished(k); p.fits = p.fits or (1 shl f.ordinal); sync(); g.bump("fittings"); g.bump("fit_${f.name}"); g.gainXp(40); g.sound(Sfx.QUEST); g.say("${p.name} has ${if (f == Fitting.INN) "a tavern: the Long Window" else if (f == Fitting.HOMES || f == Fitting.GUNS || f == Fitting.LAB) f.title.lowercase() else g.towns.article(f.title.lowercase())} now."); g.saveRequested = true
    }
    fun build(v: Vessel) { if (room(v) <= 0) return; if (!pay(v.cost)) { want("vessel|${v.ordinal}", v.title); return }; g.needs.finished("vessel|${v.ordinal}"); fleet[v.ordinal]++; g.bump("vessels"); g.gainXp(30); g.sound(Sfx.QUEST); g.say("A new ${v.title.lowercase()} slides out of the yard, and waggles its fins at you."); g.saveRequested = true }
    fun nextHull(): Pair<String, List<Pair<Int, Int>>>? { val t = g.voyage.tier; if (t !in 2..3) return null; val h = HULLS[t - 2]; return h.first to h.third[g.stat("yard_parts").coerceIn(0, h.third.size - 1)] }
    fun lay() {
        val (n, c) = nextHull() ?: return; val t = g.voyage.tier; val h = HULLS[t - 2]; if (!pay(c)) { want("hull|$t", "Part ${g.stat("yard_parts") + 1} of $n"); return }; g.needs.finished("hull|$t"); g.bump("yard_parts"); g.sound(Sfx.QUEST); g.gainXp(60)
        if (g.stat("yard_parts") < h.third.size) { g.say("Part ${g.stat("yard_parts")} of ${h.third.size} is in. She's beginning to look like something."); return }
        g.stats["yard_parts"] = 0; g.voyage.promote(t + 1); g.sound(Sfx.FANFARE); g.gainXp(200); g.bump("flagships"); g.kin.tell("${n.replaceFirstChar { it.uppercase() }} has been launched."); g.dialog = Dialog(n.replaceFirstChar { it.uppercase() }, "${h.second}\n\n(She'll be waiting for you out in the dark. When you land somewhere, you'll go down in the Longthread, and she'll stay up in orbit. You can call her whatever you like: the Space page in the Journal.)", listOf("To the stars" to { z: Game -> z.dialog = null }), 0xFFFFE8A0); g.saveRequested = true
    }

    /** So that the insides match the outsides. */
    fun sync() {
        val was = aboard?.let { Deck.plans[it.deck] }; Deck.plans.clear(); Cosmos.deckNames.clear(); for (p in posts) if (p.kind == Berth.STATION) { Deck.plans[p.deck] = intArrayOf(p.stage, p.fits); Cosmos.deckNames[p.deck] = p.name }
        val a = aboard ?: return; if (was != null && was.contentEquals(Deck.plans[a.deck] ?: was)) return; val w = g.world; val e = w.edits.toMap(); g.worlds.become(Cosmos.planet(g.homeSeed, a.deck)); g.world.edits.putAll(e); g.started = false
    }

    // ------------------------------------------------------------------ what comes of it
    private fun lode(w: WorldKind) = when (w) { WorldKind.DUST -> listOf(I.IRON to 5, I.STARGLASS to 1); WorldKind.EMBER -> listOf(I.STAR_METAL to 2, I.COAL to 5); WorldKind.CRYSTAL -> listOf(B.CRYSTAL to 3, I.GLIMMER to 3); WorldKind.FUNGAL -> listOf(B.MUSHROOM to 6, I.HEAL_DRAUGHT to 1); WorldKind.ICE -> listOf(I.STARFUEL to 1, I.AETHER to 1); WorldKind.OCEAN -> listOf(I.COOKED_FISH to 5, I.STARGLASS to 1); WorldKind.ISLES -> listOf(I.GAS to 6, I.FEATHER to 3)
        WorldKind.CLOCKWORK -> listOf(I.BRASS_INGOT to 4, I.CIRCUIT to 1); WorldKind.AXIOM -> listOf(B.MARBLE to 8, I.CIRCUIT to 1); WorldKind.WATCHER -> listOf(I.AETHER to 2, I.LEATHER to 3); else -> listOf(I.SILVER to 20) }
    /** What it's rich in, for saying so beforehand. */
    fun lodeOf(k: WorldKind) = lode(k)
    fun rich(p: Planet) = lode(p.kind).joinToString(" and ") { I.name(it.first).lowercase() }
    fun daily(p: Post, stage: Int = p.stage): List<Pair<Int, Int>> {
        if (p.hurt >= g.day) return emptyList(); val m = 1f + 0.2f * min(6, fleet[0]); val out = LinkedHashMap<Int, Int>(); fun put(id: Int, n: Float) { val k = (n * m).toInt(); if (k > 0) out.merge(id, k, Int::plus) }
        when (p.kind) {
            Berth.STATION -> { put(I.SILVER, (stage * 14f + folk[stage] * 0.6f) * (if (p.has(Fitting.MARKET)) 2f else 1f) + (if (p.has(Fitting.INN)) 15f * stage else 0f)); if (p.has(Fitting.DEPOT)) put(I.STARFUEL, 1f + stage); if (p.has(Fitting.GARDEN)) { put(I.BREAD, 2f * stage); put(I.STAR_JAM, 1f * stage) }; if (p.has(Fitting.LAB)) { put(I.CIRCUIT, 0.7f * stage); put(I.STARGLASS, 0.7f * stage); put(I.AETHER, 0.7f * stage) } }
            Berth.ROCKS -> { put(I.IRON, 8f * stage); put(I.COAL, 6f * stage); put(I.STAR_METAL, 1.5f * stage + 0.5f); if (stage >= 3) { put(I.GOLD, 0.5f * (stage - 1)); put(I.STARGLASS, 0.6f * stage) } }
            Berth.HOOK -> Cosmos.planet(g.homeSeed, p.world)?.let { w -> for ((id, n) in lode(w.kind)) put(id, n * stage * 1.3f) }
            Berth.SUN -> { val k = when (sys(p.key)?.star) { StarKind.RED -> 0.7f; StarKind.BLUE -> 1.8f; StarKind.TWIN -> 1.5f; StarKind.WHITE -> 1.2f; else -> 1f }; put(I.STARFUEL, 1.2f * stage * k + 0.6f); if (sys(p.key)?.star == StarKind.PULSAR) put(I.AETHER, 1.6f * stage); if (stage >= 3) put(I.CHARGE, 0.5f * stage) }
        }
        return out.entries.map { it.key to it.value }
    }
    fun income(): List<Pair<Int, Int>> { val m = LinkedHashMap<Int, Int>(); for (p in posts) for ((i, n) in daily(p)) m.merge(i, n, Int::plus); return m.entries.sortedByDescending { it.value }.map { it.key to it.value } }
    fun pass() { last = g.day; if (open || posts.isNotEmpty()) dawn() }
    fun holdOff(n: Int) { strike = strike?.let { Strike(it.post, it.day + n, it.n) }; if (g.stat("fr_quiet") > 0) g.bump("fr_quiet", n) }
    private fun dawn() {
        for (p in posts) { for ((id, n) in daily(p)) { g.works.put(id, n); if (id == I.SILVER) p.total += n }; if (p.hurt in 0 until g.day) p.hurt = -1; if (p.stage < top(p) && p.hurt < 0) { p.work += pace(); if (p.work >= days[p.stage]) up(p) } }
        if (posts.isNotEmpty()) { chart(); if (!g.meanwhile.on) raids() }; if (!g.meanwhile.on || offers.isEmpty()) deal()
    }

    // ------------------------------------------------------------------ word from the surveyors
    private fun chart() {
        val scopes = posts.count { it.has(Fitting.SCOPE) }; val c = fleet[1] * 0.3f + scopes * 0.25f; if (c <= 0f || r.nextFloat() > min(0.9f, c)) return
        val from = (posts.map { it.key }.distinct() + 0L).random(r); val s = fresh(from, 1, 7) ?: return; g.stats["sys_${s.key}"] = 1; g.bump("charted")
        val w = s.planets.filter { it.race != null }.randomOrNull(r); val q = s.planets.randomOrNull(r)
        val (t, id, n) = listOf(
            Triple(if (w != null) "The ${w.race!!.folk} have a city there, on ${w.name}. They'd like to know who's asking." else "Nobody lives there. It's very beautiful, and nobody has ever been told.", 0, 0),
            Triple("There's a wreck there, older than anybody. They've brought back what they could carry.", I.STAR_METAL, 6 + r.nextInt(8)), Triple(if (q != null) "${q.name} is ${g.towns.article(q.kind.title.lowercase())}, rich in ${rich(q)}. They've sent a sample." else "There's only the star. They sat and watched it a while.", if (q != null) lode(q.kind)[0].first else 0, 6),
            Triple("They met somebody going the other way. Neither side could understand a word, so they had lunch.", I.STAR_JAM, 4), Triple("Whales. Forty of them. The surveyor has written three pages about it, and only the first is legible.", I.STARFUEL, 4)).random(r)
        if (id != 0) g.works.put(id, n); val line = "${if (fleet[1] > 0) "A surveyor" else "The observatory"} has charted ${s.name}: ${s.star.title.lowercase()}, ${s.planets.size} worlds. $t" + (if (id != 0) " ($n ${I.name(id)}, to the Yard.)" else ""); g.kin.tell(line); if (g.space.active || aboard != null) g.say(line)
    }
    /** Somebody has given you a map with a star on it. */
    fun charted(w: Long) { val s = fresh(Cosmos.pack(Cosmos.galaxyOf(w), Cosmos.sxOf(w), Cosmos.syOf(w), 0), 1, 7); if (s == null) { g.say("It's a drawing of a house, with a star next to it. It's a nice drawing."); return }; g.stats["sys_${s.key}"] = 1; g.bump("charted"); g.say("${s.name} is on your star map now: ${s.star.title.lowercase()}, ${s.planets.size} ${if (s.planets.size == 1) "world" else "worlds"}.") }
    /** A star near this one that nobody of yours has been to. */
    fun fresh(from: Long, near: Int, far: Int): StarSystem? { val gx = Cosmos.galaxyOf(from); val sx = Cosmos.sxOf(from); val sy = Cosmos.syOf(from); for (d in near..far) { val l = ArrayList<StarSystem>(); for (y in -d..d) for (x in -d..d) if (max(abs(x), abs(y)) == d) Cosmos.system(g.homeSeed, gx, sx + x, sy + y)?.let { if (!it.isHome && g.stat("sys_${it.key}") == 0) l += it }; if (l.isNotEmpty()) return l.random(r) }; return null }

    // ------------------------------------------------------------------ trouble
    fun guard(key: Long) = fleet[2] * 16 + g.ships.crews.near(key) * 16 + g.stars.wing() * 5 + at(key).sumOf { (if (it.has(Fitting.GUNS)) 26 else 0) + it.stage * 4 }
    private fun raids() {
        strike?.let { s -> val p = post(s.post); if (p == null) { strike = null; return }; if (g.day <= s.day + 1) return; strike = null; g.space.refresh(); val won = guard(p.key) + r.nextInt(30) >= s.n * 6
            if (won) { g.bump("strikes_held"); g.works.put(I.STAR_METAL, 2 + s.n / 4); g.kin.tell("${p.name} saw off the black ships by itself."); letters += Dialog("${p.name} held", "The report is one line long. It says: \"Black ships. Not any more.\"\n\nUnderneath, in different handwriting: \"We've kept some of the bits. They're shiny.\"", listOf(ok), 0xFF9AE8B0) }
            else { p.hurt = g.day + 3; g.kin.tell("${p.name} was knocked about by black ships."); letters += Dialog("${p.name} is hurt", "Nobody's lost. Everybody was in the lifeboats before the first shot, and somebody even brought the cat.\n\nBut it'll be three days before anything there works again.\n\n(Escorts, a Hangar at home, and Lamp Batteries on the station at that star would all help next time. So would you.)", listOf(ok), 0xFFFF8A7A) }; return }
        if (g.difficulty == 0 || posts.size < 2 || g.day < g.stat("fr_quiet") || r.nextFloat() > 0.3f) return
        val p = posts.random(r); val n = min(20, 4 + posts.size / 2 + p.stage + r.nextInt(3)); strike = Strike(p.id, g.day, n); g.stats["fr_quiet"] = g.day + 8 + r.nextInt(6); g.space.refresh(); val s = sys(p.key)
        letters += Dialog("Black ships at ${p.name}", "\"$n of them,\" says the voice on the radio, \"sitting just outside the lamplight. They're not doing anything. I don't like how they're not doing it.\"\n\n(${p.name} is ${if (p.key == 0L) "under your own suns" else "at ${s?.name}"}. Go there and see them off before tomorrow night, or trust to the guns and the escorts.)", listOf("I'm on my way" to { z: Game -> z.dialog = null; if (z.space.active && z.space.sys.key == p.key) z.space.bodies.firstOrNull { it.fleet?.kind == Armada.RAID }?.let { z.space.flyTo(it) } else z.say(if (p.key == 0L) "Lift off: they're near ${p.name}." else "${s?.name} is on the star map.") }, "They can look after themselves" to { z: Game -> z.dialog = null }), 0xFFFF8A9A)
    }
    fun raiders(s: StarSystem): Armada? { val k = strike ?: return null; val p = post(k.post)?.takeIf { it.key == s.key } ?: return null; return Armada("s${k.day}", Armada.RAID, "Raiders at ${p.name}", -p.id.toLong(), k.n, k.n / 4, if (k.n >= 14) 1 else 0, 0xFF3A6AL, min(12, 2 + p.stage + (abs(Cosmos.sxOf(s.key)) + abs(Cosmos.syOf(s.key))) / 2), "Black ships, sizing up something that belongs to you.") }
    /** Somebody else has seen them off. */
    fun routed() { strike = null; g.bump("strikes_held") }
    fun beaten() { val k = strike ?: return; val p = post(k.post); strike = null; g.bump("strikes_won"); g.gainXp(60 + k.n * 6); g.give(I.SILVER, 80 + k.n * 20); g.give(I.STAR_METAL, 2 + k.n / 5); g.kin.tell("You saw the black ships off from ${p?.name ?: "your works"} yourself."); g.dialog = Dialog("All clear", "Every window on ${p?.name ?: "the place"} has somebody in it, waving. One of them has a saucepan, for reasons that must have made sense at the time.\n\n\"Same again next week?\" says the radio.", listOf(ok), 0xFF9AE8B0) }

    // ------------------------------------------------------------------ work going
    private fun deal() { offers = (0 until 3).map { make(Random(g.homeSeed * 31L + g.day * 977L + g.stat("jobs") * 131L + it * 7919L), it) }.distinctBy { it.kind } }
    private fun make(q: Random, i: Int): Job {
        val d = g.stat("jobs"); val far = g.voyage.tier >= 2; val from = here; val pay = 70 + 14 * min(60, d); val kinds = (if (far) listOf(CHART, HUNT, DRILL, HAUL, SING, FIRST, LOST, CHART) else listOf(DRILL, HAUL, HUNT, FIRST, SING)).let { it[(q.nextInt(it.size) + i) % it.size] }
        val gift = listOf(I.STARGLASS to 3, I.STAR_METAL to 4, I.AETHER to 3, I.STARFUEL to 6, I.CIRCUIT to 2, I.GLIMMER to 8).random(q); fun done(k: Int, key: Long, id: Int, n: Int, start: Int, m: Float, t: String, s: String) = Job(k, key, id, n, start, (pay * m).toInt(), gift.first, gift.second, t, s)
        val target = if (far && kinds in listOf(CHART, LOST)) (1..3).firstNotNullOfOrNull { e -> val l = ArrayList<StarSystem>(); for (y in -e..e) for (x in -e..e) Cosmos.system(g.homeSeed, from.galaxy, from.sx + x, from.sy + y)?.let { s -> if (s.key != from.key && !s.isHome && (kinds == LOST || g.stat("sys_${s.key}") == 0)) l += s }; l.randomOrNull(q) } else null
        return when (kinds) {
            CHART -> if (target == null) make(Random(q.nextInt()), i + 2) else done(CHART, target.key, 0, 1, 0, 1.3f, "Go and look at ${target.name}", "\"There's a light there called ${target.name}. We've been steering by it for years. It'd be nice to know what it is.\"")
            LOST -> if (target == null) make(Random(q.nextInt()), i + 2) else done(LOST, target.key, 0, 1, 0, 1.8f, "A distress lamp at ${target.name}", "\"It's been blinking for two days. Long, short, short. That's nobody's code for anything, so it's probably a real person.\"")
            HUNT -> { val n = 3 + min(12, d / 3); done(HUNT, 0, 0, n, g.stat("shears"), 1.4f, "Thin out the black ships", "\"$n fewer of them would let us sleep. We're not particular about which.\"") }
            DRILL -> { val n = 5 + min(15, d / 3); done(DRILL, 0, 0, n, g.stat("rocks"), 1f, "Break up some rocks", "\"The lane's full of them again. Knock $n to bits, would you? Keep whatever falls out.\"") }
            HAUL -> { val (id, n) = listOf(I.IRON to 20, I.BREAD to 10, B.GLASS to 16, I.CLOTH to 6, B.PLANKS to 40, I.COAL to 30, I.HONEYCAKE to 3, I.STEEL to 8).random(q); done(HAUL, 0, id, n, 0, 1.5f, "Bring ${I.many(n, id)}", "\"We're out. We've been out since Thursday. Bring it to any station, ours or anybody's, and we'll see it gets here.\"") }
            SING -> done(SING, 0, 0, 1, g.stat("whales"), 1.1f, "Find the whales", "\"Somebody ought to go and listen to them. We'd go, but we've got a leak. Just tell us they're all right.\"")
            else -> done(FIRST, 0, 0, 1, g.stat("world_new"), 1.6f, "Set foot somewhere new", "\"Any world nobody from home has stood on. Then stand on it. We've got a map with a hole in it and it's keeping us up at night.\"")
        }
    }
    fun accept(j: Job) { job = j; g.sound(Sfx.OK); g.say("${j.title}: it's on the Space page of your Journal."); g.saveRequested = true }
    fun giveUp() { job = null; g.say("You let them know. They say they understand, in a voice that doesn't."); g.saveRequested = true }
    fun progress(j: Job): Pair<Int, Int> = when (j.kind) { HUNT -> min(j.n, g.stat("shears") - j.start) to j.n; DRILL -> min(j.n, g.stat("rocks") - j.start) to j.n; SING -> min(1, g.stat("whales") - j.start) to 1; FIRST -> min(1, g.stat("world_new") - j.start) to 1; HAUL -> min(j.n, have(j.item)) to j.n; else -> 0 to 1 }
    fun how(j: Job): String = when (j.kind) { CHART -> sys(j.key)!!.let { "Jump to ${it.name} (it's on the star map)." }; LOST -> sys(j.key)!!.let { "Jump to ${it.name}, and look for the lamp." }; HUNT -> "${progress(j).first} of ${j.n} black ships"; DRILL -> "${progress(j).first} of ${j.n} rocks. There's an asteroid field at every star."; SING -> "Fly up to star whales and tap Listen. They're at about half the stars."; FIRST -> "Land on any world you've never been to."; else -> "Take ${I.many(j.n, j.item)} to any station (you have ${have(j.item)}), and tap Work." }
    private fun paid(j: Job) {
        job = null; g.bump("jobs"); g.gainXp(40 + min(60, g.stat("jobs") * 2)); g.give(I.SILVER, j.silver); g.give(j.gift, j.gifts); g.sound(Sfx.QUEST); deal(); g.saveRequested = true
        g.dialog = Dialog("Done: ${j.title.replaceFirstChar { it.lowercase() }}", listOf("\"Well, look at that,\" says the radio. \"Somebody actually did it.\"", "There's a cheer on the other end, and then a crash, and then somebody saying it's fine, it was only the good plates.", "\"We've put your name up on the board,\" they tell you. \"Under 'Reliable'. It's a short list. It was an empty list.\"", "\"I'd shake your hand,\" says the voice, \"but I'm four light-years away and in the bath.\"").random(r) + "\n\n(${j.silver} silver and ${I.many(j.gifts, j.gift)}. Jobs done: ${g.stat("jobs")}.)", listOf(ok), 0xFF9AE8FF)
    }
    /** The one with the lamp. */
    fun answer() { val j = job?.takeIf { it.kind == LOST } ?: return; val n = Npcs.make(r); n.recruited = true; n.hutBuilt = true; n.wantN = 0; val k = r.nextInt(3)
        g.dialog = Dialog("Somebody's lamp", listOf("A very small ship, very badly mended, with a very tidy cabin.\n\n\"I'm ${n.name},\" says the person in it. \"I've been out here nine days. I've named all the rivets. Would you like to hear them?\"", "The lock opens before you've knocked.\n\n\"${n.name},\" they say, and shake your hand, and go on shaking it. \"I'd have come to you, only the engine's in the kitchen.\"", "\"I did see you coming,\" says ${n.name}, \"but I'd just made tea, and I didn't want to seem desperate.\"")[k],
            listOf("Come home with me" to { z: Game -> if (z.hasHome) z.npcs.add(n) else z.worlds.here.newcomers++; z.bump("recruit"); z.bump("rescued"); z.kin.tell("${n.name} was found drifting, and has come to stay."); paid(j) }, "I'll see you safe to a station" to { z: Game -> z.bump("rescued"); paid(j) }), 0xFFFFE0A0) }

    // ------------------------------------------------------------------ alongside
    private fun back(p: Post) = "Back" to { _: Game -> dock(p) }
    fun dock(p: Post) {
        val v = g.voyage; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val c = 0xFF000000 or p.kind.color; val out = daily(p).joinToString(", ") { "${it.second} ${I.name(it.first).lowercase()}" }; val on = aboard != null
        if (p.kind != Berth.STATION) {
            if (p.stage < top(p)) o += "Make it bigger now: ${price(p)} silver" to { _: Game -> hurry(p); dock(p) }
            if (v.hull < v.hullMax) o += "Mend the hull" to { _: Game -> v.hull = v.hullMax; g.sound(Sfx.HAMMER); dock(p) }
            if (p.kind == Berth.SUN && v.fuel < v.tank) o += "Fill the tanks" to { _: Game -> v.fuel = v.tank; g.sound(Sfx.POUR); dock(p) }
            o += "Cast off" to { z: Game -> z.dialog = null }
            val say = when (p.kind) { Berth.ROCKS -> listOf("\"Mind the big one,\" says the foreman. \"We've named it Gerald. We've got him down for Thursday.\"", "Somebody's playing a mouth organ on an open channel. It's coming through forty feet of rock, and improved by it."); Berth.HOOK -> listOf("A car comes up, all frost, and a man gets out of it, all frost, and says it's lovely down there.", "\"It goes all the way down,\" the winchwoman tells you, proudly, as if there'd been some doubt."); else -> listOf("Everyone here wears dark glasses, indoors, at night. There isn't a night.", "\"Don't look straight at it,\" they tell you, all of them looking straight at it.") }
            g.dialog = Dialog("${p.name}, ${p.form.lowercase()}", say[(g.day + p.id) % 2] + "\n\n(" + (if (p.hurt >= g.day) "It's being mended: nothing till day ${p.hurt + 1}." else "$out a day, to the Yard.") + (waits(p)?.let { " $it" } ?: " It's growing: ${(p.work / days[p.stage] * 100).toInt().coerceIn(0, 99)}%.") + ")", o, c); return
        }
        if (!on) o += "Go aboard, and walk about" to { z: Game -> z.dialog = null; z.space.board(p) }
        val free = p.has(Fitting.DEPOT) || p.stage >= 3; val need = v.tank - v.fuel; val got = if (free) need else min(need, have(I.STARFUEL))
        if (need > 0) o += (if (got > 0) "Fill the tanks" + (if (free) "" else " ($got from your stores)") else "✗ Fill the tanks (a Fuel Depot would do it for nothing)") to { _: Game -> if (got > 0) { if (!free) pay(listOf(I.STARFUEL to got)); v.fuel += got; g.sound(Sfx.POUR) }; dock(p) }
        if (v.hull < v.hullMax) o += "Mend the hull" to { _: Game -> v.hull = v.hullMax; g.sound(Sfx.HAMMER); dock(p) }
        o += "Work going" + (job?.let { "  ·  ${it.title}" } ?: "") to { _: Game -> board { dock(p) } }
        if (p.fitted < Fitting.entries.size) o += "Add something to the station" to { _: Game -> fit(p) }
        if (p.has(Fitting.SHIPYARD)) o += "The Shipyard" to { _: Game -> yard(p) }
        if (p.has(Fitting.MARKET)) o += "The market" to { z: Game -> z.worlds.trade(null, sys(p.key)?.station ?: Race.COGNI) }
        if (p.has(Fitting.GATE)) o += "The star road" to { _: Game -> road(p) }
        if (p.stage < top(p)) o += "Build it bigger now: ${price(p)} silver" to { _: Game -> hurry(p); dock(p) }
        o += "Something hot, and an hour's rest" to { z: Game -> z.hunger = 100f; z.thirst = 100f; z.hp = z.maxHp.toFloat(); z.mana = z.maxMana.toFloat(); z.say("You have two helpings, and nobody will hear of you paying."); dock(p) }
        if (g.isNight) o += "Sleep until morning" to { z: Game -> z.dialog = null; z.time = 0.02f; z.day++; z.hp = z.maxHp.toFloat(); z.say("You sleep in a bed with a window in it, and the window has everything in it.") }
        o += (if (on) "That's all" else "Cast off") to { z: Game -> z.dialog = null }
        val hello = listOf("\"Shoes off if you're going on the grass,\" says the woman at the lock. \"It's the only grass we've got.\"", "Somebody takes your coat, somebody else hands you a cup, and a third person asks you to settle an argument about soup.", "\"You're the one it's all because of,\" says a boy of about nine, and then, having thought about it: \"You're shorter.\"", "The whole place hums, very slightly, a little flat. They've got used to it. They've started singing in that key.")
        g.dialog = Dialog("${p.name}, ${p.form.lowercase()}", hello[Math.floorMod(g.day + p.id, hello.size)] + "\n\n(${people(p)} people. $out a day." + (waits(p)?.let { " $it" } ?: " It's growing: ${(p.work / days[p.stage] * 100).toInt().coerceIn(0, 99)}%.") + " Everything in the Yard at home can be had here: Journal, Works.)", o, c)
    }
    private fun fit(p: Post) {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); for (f in Fitting.entries) { if (p.has(f)) continue; if (p.stage < f.least) { o += "(${f.title}: once it's ${g.towns.article(Berth.STATION.forms[f.least - 1].lowercase())})" to { _: Game -> fit(p) }; continue }; o += "${if (can(f.cost)) "" else "✗ "}${f.title}: ${f.desc.replaceFirstChar { it.lowercase() }}. ${list(f.cost)}" to { _: Game -> add(p, f); if (g.dialog != null) fit(p) } }; o += back(p)
        g.dialog = Dialog("What shall we add?", "They've got a list. They've had a list since the first night.\n\n(In brackets: how much of each you have, counting the Yard" + (if (!g.worlds.away) " and your towns' stockpiles" else "") + " and what's in your hold. Tap one you can't afford yet to put it on your list.)", o, 0xFF9AE8FF)
    }
    private fun yard(p: Post) {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val v = g.voyage
        if (v.tier < 2) o += "Build the Longthread, a starship" to { _: Game -> v.harborDialog() } else nextHull()?.let { (n, c) -> val t = HULLS[v.tier - 2].third.size; o += "${if (can(c)) "" else "✗ "}Build $n, part ${g.stat("yard_parts") + 1} of $t: ${list(c)}" to { _: Game -> g.dialog = null; lay(); if (g.dialog == null) yard(p) } }
        if (v.tier >= 2) o += "Improve your ship" to { _: Game -> v.harborDialog() }
        for (k in Vessel.entries) o += (if (room(k) <= 0) "(${k.title}: ${fleet[k.ordinal]}. Another Shipyard could look after more)" else "${if (can(k.cost)) "" else "✗ "}${k.title} (you have ${fleet[k.ordinal]}): ${k.desc.replaceFirstChar { it.lowercase() }}. ${list(k.cost)}") to { _: Game -> if (room(k) > 0) build(k); yard(p) }
        o += back(p); g.dialog = Dialog("The Shipyard at ${p.name}", "It smells of hot metal and somebody's lunch. " + (nextHull()?.let { (n, _) -> "On the wall there's a drawing of ${n}, as long as the wall, and a chair in front of it, worn." } ?: if (v.tier >= 4) "There's nothing bigger to build. The foreman has started drawing something anyway." else "The slip's empty, and everyone keeps looking at it."), o, 0xFFFFE8A0)
    }
    fun board(done: () -> Unit) {
        if (offers.isEmpty()) deal(); val o = ArrayList<Pair<String, (Game) -> Unit>>(); val j = job; val b = "Back" to { _: Game -> done() }
        if (j != null) { val (a, n) = progress(j); if (j.kind == HAUL && a >= n) o += "Here: ${I.many(j.n, j.item)}" to { _: Game -> if (pay(listOf(j.item to j.n))) paid(j) }; o += "I'll have to let that one go" to { _: Game -> giveUp(); board(done) }; o += b; g.dialog = Dialog(j.title, "${j.text}\n\n${how(j)}\n\nPays ${j.silver} silver and ${I.many(j.gifts, j.gift)}.", o, 0xFF9AE8FF); return }
        for (q in offers) o += "${q.title}  ·  ${q.silver} silver, ${I.many(q.gifts, q.gift)}" to { _: Game -> g.dialog = Dialog(q.title, "${q.text}\n\n(${how(q)})\n\nPays ${q.silver} silver and ${I.many(q.gifts, q.gift)}.", listOf("I'll do it" to { z: Game -> z.dialog = null; accept(q) }, "Let me see the others" to { _: Game -> board(done) }), 0xFF9AE8FF) }
        o += b; g.dialog = Dialog("Work going", "A board, with cards pinned to it. Some have been there so long that they've been answered in pencil by strangers.\n\n(One job at a time. There are new ones every day.)", o, 0xFF9AE8FF)
    }
    /** Other stations with a gate. */
    fun roads(p: Post) = posts.filter { it !== p && it.has(Fitting.GATE) }
    private fun road(p: Post) {
        val l = roads(p); g.dialog = Dialog("The star road", if (l.isEmpty()) "The ring is full of a sort of gray quiet, like a room with the lamp out.\n\n(It needs somewhere to go. Put a Star Road Gate on another station of yours, at another star.)" else "Each of them shows a different window, and somebody walking past it.\n\n(It costs nothing, and it doesn't matter how far.)", l.map { q -> "${q.name}, at ${sys(q.key)?.name ?: "a star"}" to { z: Game -> z.dialog = null; go(q) } } + (if (g.space.active || aboard != null) listOf(back(p)) else listOf(ok)), 0xFFC8A8FF)
    }
    private fun go(q: Post) { g.bump("star_roads"); if (g.space.active) { g.space.road(sys(q.key) ?: return); return }; g.sound(Sfx.WARP); g.flash = 1f; g.worlds.go(q.deck); g.voyage.come(); val s = Deck.plots[Fitting.GATE.ordinal]; val l = sqrt((s.x * s.x + s.z * s.z).toFloat()); g.player.x = s.x * (l - 5f) / l + 0.5f; g.player.z = s.z * (l - 5f) / l + 0.5f; g.player.y = Deck.Y + 1.1f; g.say("${q.name}, at ${sys(q.key)?.name}. Your ship comes round to meet you.") }
    /** A counter, a desk or a gate, on the deck of a station: whichever it stands nearest to. */
    fun touch(x: Int, z: Int, id: Int) {
        val p = aboard ?: return; val i = Deck.plots.take(10).withIndex().filter { p.fits and (1 shl it.index) != 0 }.minByOrNull { (it.value.x - x) * (it.value.x - x) + (it.value.z - z) * (it.value.z - z) }?.takeIf { abs(it.value.x - x) < 6 && abs(it.value.z - z) < 6 }?.let { Fitting.entries[it.index] }
        if (id == B.WAYGATE) { road(p); return }
        when (i) { Fitting.SHIPYARD -> yard(p); Fitting.MARKET -> g.worlds.trade(null, listOf(Race.COGNI, Race.SELENAI, Race.VESHI, Race.GRUMM, Race.LUMEN, Race.MYCELLE)[Math.floorMod(g.day + x, 6)]); Fitting.INN -> inn(p); else -> dock(p) }
    }
    private fun inn(p: Post) { val o = ArrayList<Pair<String, (Game) -> Unit>>(); o += "Something hot" to { z: Game -> z.dialog = null; z.hunger = 100f; z.thirst = 100f; z.hp = z.maxHp.toFloat(); z.blessT = max(z.blessT, 240f); z.say("It's stew. It's always stew. It's very good stew, with a galaxy in the window.") }; o += "Work going" to { _: Game -> board { inn(p) } }
        o += "What do people say?" to { _: Game -> g.dialog = Dialog("The Long Window", listOf("\"There's a station out past the Knot,\" says someone, \"where they've never heard of Tuesdays.\"", "\"The whales come by here in the autumn. We haven't got an autumn. They come by, and we call it that.\"", "\"My sister runs a skyhook. She says the hard part isn't the cable. It's the elevator music.\"", "\"Somebody built all this,\" says a man, to nobody, waving his spoon at the window. \"Somebody just went and built it.\" He hasn't recognized you.").random(r), listOf("Back" to { _: Game -> inn(p) }), 0xFFFFC890) }; o += ok; g.dialog = Dialog("The Long Window", "One wall isn't a wall. People come in talking and sit down and stop.\n\n(If there's somebody you're fond of, this would be a very good place to bring them.)", o, 0xFFFFC890) }

    // ------------------------------------------------------------------ the people aboard
    private val crewed = ArrayList<Npc>(); private var crewOf = 0L
    private val chat = listOf("\"I was born on the ground. I don't miss it. I miss the smell of it, after rain. I don't miss the rain.\"", "\"You get used to the stars. Then one night you look up from your soup, and you aren't used to them at all.\"", "\"They're putting in another ring. They're always putting in another ring. My cousin's never not carried a plank.\"", "\"If you drop something off the edge, it goes round and comes back. I dropped a spoon in spring. I'm expecting it.\"", "\"We've got a football team. We've got one ball. We used to have six.\"", "\"Listen. Hear that? That's the air. If you can't hear that, run.\" A pause. \"I'm joking. If you can't hear that, it's Sunday.\"", "\"I came up for a week. That was the week they were putting the garden in, and I'd brought a trowel.\"", "\"My little one asked me what 'down' was. I've been thinking about it ever since.\"", "\"Best view there is. Shame about the rent.\" There isn't any rent. She just likes saying it.")
    fun talk(m: Mob, n: Npc) { val p = aboard; m.attend = 4f; if (p != null && n === crewed.firstOrNull()) { dock(p); return }; g.dialog = Dialog("${n.name}, of ${p?.name ?: "the station"}", chat[Math.floorMod(n.look + g.day + n.talks++, chat.size)], listOf("What's to do here?" to { z: Game -> z.dialog = Dialog(n.name, "\"There's the desk, by the landing circle: that's where it's all run from." + (if (p != null && p.has(Fitting.INN)) " There's the Long Window." else "") + (if (p != null && p.has(Fitting.MARKET)) " There's the market." else "") + (if (p != null && p.has(Fitting.SHIPYARD)) " You can watch them building in the yard." else "") + " Or you could do what everyone does, and walk round the rim till you feel better.\"", listOf(ok), 0xFF9AE8FF) }, "Mind how you go" to { z: Game -> z.dialog = null }), 0xFF9AE8FF) }
    private fun crowd(p: Post) {
        if (crewOf != g.worlds.id) { crewed.clear(); crewOf = g.worlds.id; val q = Random(p.id * 7919 + g.homeSeed); repeat(min(12, 4 + p.stage * 2)) { i -> val rc = if (i > 0 && q.nextFloat() < 0.3f) Race.entries.random(q) else null; val n = if (rc != null) g.worlds.native(rc, q) else Npcs.make(q); n.town = TOWN; n.wantN = 0; crewed += n } }
        val rad = Deck.radius(p.stage)
        for ((i, n) in crewed.withIndex()) { var m = g.mobs.firstOrNull { it.npc === n && !it.dead }
            if (m == null) { val near = Deck.plots.filter { it.ring < p.stage && g.dist2(it.x.toFloat(), it.z.toFloat(), g.player.x, g.player.z) < 46f * 46f }; val s = near.randomOrNull(r); val x = if (i == 0) 2.5f else (s?.x ?: 0) * 0.72f + 0.5f; val z = if (i == 0) -8.5f else (s?.z ?: 11) * 0.72f + 0.5f; if (!g.world.ready(floor(x).toInt(), floor(z).toInt()) || !Sense.ground(g.world, x, z)) continue; m = Mob(MobType.SURVIVOR, x, Deck.Y + 1f, z).also { it.npc = n; it.homeX = x; it.homeZ = z }; g.mobs.add(m) }
            m.hp = m.maxHp; if (m.attend > 0f || i == 0) continue; if (m.noWay > 4f) { m.hasGoal = false; m.noWay = 0f }
            if (r.nextFloat() < 0.1f) { val a = atan2(m.z, m.x) + (r.nextFloat() - 0.5f) * 1.2f; val d = 9f + r.nextInt(p.stage) * 10f + r.nextFloat() * 1.5f; if (d < rad - 2) { val x = cos(a) * d; val z = sin(a) * d; if (Sense.ground(g.world, x, z)) { m.goalX = x; m.goalZ = z; m.goalR = 1.5f; m.hasGoal = true } } } }
    }

    // ------------------------------------------------------------------ day by day
    private var tick = 1f
    fun step(dt: Float) {
        tick -= dt; if (tick > 0f) return; tick = 0.7f
        if (last < 0) { last = g.day; if (offers.isEmpty()) deal() }
        if (g.day > last) { val n = min(20, g.day - last); last = g.day; if (open || posts.isNotEmpty()) repeat(n) { dawn() } }
        val on = aboard; if (on != null) crowd(on)
        val quiet = g.dialog == null && g.reading == null && !g.dead
        if (quiet && (g.space.active && g.space.foes.isEmpty() && g.space.warpT <= 0f || on != null && g.player.onGround)) (news() ?: g.colonies.news() ?: g.ships.news())?.let { g.dialog = it; return }
        val j = job ?: return; if (!quiet) return
        val fin = when (j.kind) { CHART -> g.space.active && g.space.sys.key == j.key && g.space.warpT <= 0f; HAUL, LOST -> false; else -> progress(j).let { it.first >= it.second } }; if (fin && g.space.foes.isEmpty()) paid(j)
    }
    /** One line about what's next, said plainly. */
    fun next(): String {
        val v = g.voyage; val h = station(0L)
        return when { v.tier == 0 -> if (v.stage == 0) "One of these nights something is going to fall out of the sky. Go and see what it is." else if (v.stage <= 2) "Mend the fallen ship. Its pilot will show you the rest." else "Board the Wren."; g.stat("launches") == 0 -> "Board the Wren and lift off."
            strike != null -> post(strike!!.post)!!.let { "Black ships are closing in on ${it.name}. Go and see them off, or trust to its guns." }
            h == null -> "Build a space station. You can start it from here: your own suns are as good a place as any."; posts.none { it.kind == Berth.ROCKS } -> "Start an asteroid mine. What it digs goes home to the Yard every day."; h.fitted == 0 -> "Add something to ${h.name}, and it'll grow."
            v.tier == 1 -> if (g.worlds.healedCount == 0) "Win the Heart of a world out there: a starship needs one. Do what the world needs, and it's yours. Any world of your own suns will do." else if (yards() > 0) "Build the Longthread, a starship, at your Shipyard. Then every star there is can be reached." else "Build a Star Harbor in a town, or a Shipyard on ${h.name}, and then a starship. Then every star there is can be reached."
            posts.none { it.kind == Berth.HOOK } -> "Let down a Skyhook onto a world. Each kind of world is rich in something different."; g.stat("jumps") == 0 -> "Jump to another star: lift off, open the star map, tap The stars, and choose one inside the blue ring."; stars.size < 2 -> "Build a station at another star, and it's yours."; yards() == 0 -> "Add a Shipyard to a station: bigger ships, freighters, surveyors, escorts."; v.tier == 2 -> "Build the Lodestar at a Shipyard."; posts.none { it.kind == Berth.SUN } -> "Put mirrors round a sun."; posts.count { it.has(Fitting.GATE) } < 2 -> "Put a Star Road Gate on two stations, and step from one star to another."; v.tier == 3 -> "Build the Everhome at a Shipyard."; else -> "Every light you can see is somewhere to go. ${stars.size} of them are yours." }
    }

    // ------------------------------------------------------------------ kept in the save
    private fun put(o: DataOutputStream, j: Job?) { o.writeBoolean(j != null); if (j == null) return; o.writeInt(j.kind); o.writeLong(j.key); for (v in intArrayOf(j.item, j.n, j.start, j.silver, j.gift, j.gifts)) o.writeInt(v); o.writeUTF(j.title); o.writeUTF(j.text) }
    private fun get(i: DataInputStream): Job? { if (!i.readBoolean()) return null; val k = i.readInt(); val key = i.readLong(); val v = IntArray(6) { i.readInt() }; return Job(k, key, v[0], v[1], v[2], v[3], v[4], v[5], i.readUTF(), i.readUTF()) }
    fun write(o: DataOutputStream) {
        o.writeInt(1); o.writeInt(next); o.writeInt(last); val l = posts.toList(); o.writeInt(l.size)
        for (p in l) { o.writeInt(p.id); o.writeUTF(p.kind.name); o.writeLong(p.key); o.writeLong(p.world); o.writeInt(p.since); o.writeInt(p.stage); o.writeFloat(p.work); o.writeInt(p.fits); o.writeUTF(p.name); o.writeInt(p.hurt); o.writeInt(p.total) }
        o.writeInt(fleet.size); for (v in fleet) o.writeInt(v); o.writeUTF(called); put(o, job); val s = strike; o.writeBoolean(s != null); if (s != null) { o.writeInt(s.post); o.writeInt(s.day); o.writeInt(s.n) }
    }
    fun read(i: DataInputStream) {
        posts.clear(); i.readInt(); next = i.readInt(); last = i.readInt()
        repeat(i.readInt()) { val id = i.readInt(); val k = i.readUTF(); val p = Post(id, Berth.entries.firstOrNull { it.name == k } ?: Berth.ROCKS, i.readLong(), i.readLong(), i.readInt()); p.stage = i.readInt().coerceIn(1, 5); p.work = i.readFloat(); p.fits = i.readInt(); p.name = i.readUTF(); p.hurt = i.readInt(); p.total = i.readInt(); posts += p }
        repeat(i.readInt()) { k -> val v = i.readInt(); if (k < fleet.size) fleet[k] = v }; called = i.readUTF(); job = get(i); if (i.readBoolean()) strike = Strike(i.readInt(), i.readInt(), i.readInt()); sync(); deal(); g.space.posted()
    }
    /** A game with nothing of the kind in it: whatever the last one built isn't out there any more. */
    init { Deck.plans.clear(); Cosmos.deckNames.clear() }
}
