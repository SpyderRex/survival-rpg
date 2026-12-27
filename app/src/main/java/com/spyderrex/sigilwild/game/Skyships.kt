package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Art
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.StarSystem
import com.spyderrex.sigilwild.engine.WorldKind
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What a ship your cities build is for. */
enum class ShipKind(val title: String, val plural: String, val desc: String, val cost: List<Pair<Int, Int>>, val color: Long) {
    HAULER("Hauler", "Haulers", "Carries whatever's wanted between your worlds, round and round, without being asked", listOf(B.HULL to 16, I.STEEL to 6, B.PLANKS to 40), 0xFFE0B060),
    PATHFINDER("Pathfinder", "Pathfinders", "Goes where nobody's been, and comes home with a story", listOf(B.HULL to 10, I.BRASS_INGOT to 6, I.STARGLASS to 2), 0xFF9AE8FF),
    ARK("Ark", "Arks", "Takes people to live on a new world, and comes back for more of them", listOf(B.HULL to 24, I.STEEL to 8, B.PLANKS to 60, I.CLOTH to 8), 0xFF9AE8B0),
    PROSPECTOR("Prospector", "Prospectors", "Digs in the asteroids and on empty worlds, and brings home what it finds", listOf(B.HULL to 14, I.STEEL to 8, I.BRASS_INGOT to 4), 0xFFE8905A),
    BUILDER("Builder", "Builders", "Puts up mines, stations, skyhooks and mirrors out there, and helps your colonies grow", listOf(B.HULL to 26, I.STEEL to 12, I.BRASS_INGOT to 6, B.PLANKS to 40), 0xFFFFD84A),
    WARSHIP("Warship", "Warships", "Hunts black ships, guards your worlds, and fights beside you", listOf(B.HULL to 26, I.STEEL to 14, I.STAR_METAL to 8), 0xFFFF7A6A),
}

/** A town of yours that ships come and go from. A landing pad lets them land; a Star Harbor builds them. */
class Slip(val world: Long, val key: Long, var name: String) {
    var level = 0; var pads: List<FloatArray> = emptyList(); var harbor = false
    /** How far along the next ship is, in days' work; what's been paid for, if anything; and when that's ready. */
    var work = 0f; var order = -1; var ready = 0f
}

/** One of their ships. `state`: 0 in port, 1 on the way out, 2 there, 3 on the way home. `since`, `until`: when that began and when it's over, in days. */
class Skyship(val id: Int, val kind: ShipKind, var name: String, var world: Long, var port: Long) {
    @Volatile var state = 0; @Volatile var since = 0f; @Volatile var until = 0f
    /** The world it's bound for (or the star, for a pathfinder), what's aboard, and how many times it's been out. */
    @Volatile var to = 0L; var goods: List<Pair<Int, Int>> = emptyList(); var trips = 0
    /** Lent for one trip; loaded with something you asked for; told where to go next. */
    var hired = false; var asked = false; var sent = 0L; var late = false; var souls = 0
    /** For ships that work: what it's gone to do; what it's been told to do next, and whether you were the one who told it. */
    var job = 0; var aim = 0L; var aimJob = 0; var fixed = false
    /** For ships that fight: whom it's gone to fight, what they're called, and when it's fit to go out again. */
    @Volatile var foe = ""; var word = ""; var mend = 0f
    /** Does it come down where it's going? Some only ever get as far as the star. */
    val lands get() = kind == ShipKind.HAULER || kind == ShipKind.ARK || kind == ShipKind.PROSPECTOR && job == Fleets.WORLD || kind == ShipKind.BUILDER && job == Fleets.HELP
    /** Is it bound for a star, and not for one of its worlds? */
    val adrift get() = !lands && kind != ShipKind.PATHFINDER && !(kind == ShipKind.BUILDER && job == Berth.HOOK.ordinal)
    val captain: Npc by lazy { Npcs.make(Random(id * 7919L + 17)) }
    val paint get() = PAINT[Math.floorMod(id * 5 + kind.ordinal * 3, PAINT.size)]
    companion object { private val PAINT = longArrayOf(0xB8483AL, 0x3F6F9CL, 0x4E8A5AL, 0xC89A38L, 0x7A5AA0L, 0x3A8A8AL, 0xD07A3AL) }
}
/** Something you've sent home for, until there's a ship to put it in. */
class Ask(val world: Long, val goods: List<Pair<Int, Int>>)

/**
 * The ships your cities build for themselves: haulers going round and round between your worlds with timber and bread and whatever's
 * under the ground out there; pathfinders, who go and look; and arks, who go and stay. They come down on the landing pads of any town
 * big enough to have one, and it all goes on whether you're watching or not.
 */
class Skyships(private val g: Game) {
    companion object {
        /** How long coming down or going up takes to look at, in seconds. */
        const val LIFT = 7f
        private const val LAID = 3f
        val CRATES = listOf(
            "A builder's crate" to listOf(B.PLANKS to 96, B.COBBLE to 96, B.LOG to 24, B.GLASS to 16, B.TORCH to 16),
            "Food" to listOf(I.BREAD to 16, I.COOKED_MEAT to 10, I.STEW to 4, I.SEEDS to 12),
            "Metal and coal" to listOf(I.IRON to 20, I.COAL to 24, I.BRASS_INGOT to 8, I.STEEL to 6),
            "Cloth, cord and leather" to listOf(I.CLOTH to 10, I.FIBER to 40, I.STICK to 40, I.LEATHER to 6))
        private val A = listOf("Patient", "Second", "Lucky", "Long", "Honest", "Early", "Quiet", "Bright", "Wandering", "Stubborn", "Cheerful", "Last", "Far", "Kind", "Sudden")
        private val B1 = listOf("Heron", "Kettle", "Lantern", "Otter", "Promise", "Thimble", "Magpie", "Morning", "Biscuit", "Swallow", "Bell", "Umbrella", "Hedgehog", "Letter", "Teapot")
    }
    val slips = CopyOnWriteArrayList<Slip>(); val all = CopyOnWriteArrayList<Skyship>(); val asks = CopyOnWriteArrayList<Ask>()
    /** Goods that have been left at a town of yours on another world, for when it next wakes. */
    private val crates = ConcurrentHashMap<Long, LinkedHashMap<Int, Int>>()
    /** Good places to live that a pathfinder has found, and which one found it. */
    val finds = CopyOnWriteArrayList<Long>(); val by = ConcurrentHashMap<Long, String>()
    private val letters = java.util.ArrayDeque<Dialog>(); fun news(): Dialog? = letters.poll()
    internal fun post(d: Dialog) { letters += d }
    /** The ones that dig, build and fight. */
    val crews = Fleets(g, this)
    private val r get() = g.rnd; private var next = 1; private var last = -1
    private val now get() = g.day + g.time
    private val ok = "Good" to { z: Game -> z.dialog = null }
    private fun flag(k: String) = g.stat(k) > 0
    /** Whether they go about it all by themselves. */
    var hauling: Boolean get() = !flag("ships_stay"); set(v) { g.stats["ships_stay"] = if (v) 0 else 1 }
    var roaming: Boolean get() = !flag("ships_wait"); set(v) { g.stats["ships_wait"] = if (v) 0 else 1 }
    var free: Boolean get() = flag("ships_free"); set(v) { g.stats["ships_free"] = if (v) 1 else 0 }

    val open get() = g.voyage.tier > 0 && g.stat("launches") > 0
    /** They can only build what somebody's shown them how to build. */
    val able get() = open && g.voyage.tier >= 2
    fun cap(s: Slip) = if (!s.harbor || !able) 0 else (2 + (s.level - 4) * 3 / 2).coerceIn(2, 8)
    fun at(s: Slip) = all.filter { !it.hired && it.world == s.world && it.port == s.key }
    fun of(k: ShipKind) = all.count { it.kind == k && !it.hired }
    fun slip(q: Skyship) = slips.firstOrNull { it.world == q.world && it.key == q.port }
    fun worldName(w: Long) = if (w == 0L) "home" else Cosmos.planet(g.homeSeed, w)?.name ?: "somewhere"
    fun townOn(w: Long): String = if (w == g.worlds.id && g.hasHome) g.townName() else g.colonies.at(w)?.name ?: g.worlds.notes[w]?.colony?.ifEmpty { null } ?: worldName(w)
    /** Every world with somebody of yours on it. */
    fun worlds(): List<Long> { val s = LinkedHashSet<Long>(); if (g.worlds.id == 0L && g.hasHome || (g.worlds.notes[0L]?.level ?: -1) >= 0) s += 0L; for (c in g.colonies.list) if (c.due == 0) s += c.world; return s.toList() }

    // ------------------------------------------------------------------ how far it is
    private fun star(w: Long): StarSystem? = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(w), Cosmos.sxOf(w), Cosmos.syOf(w))
    /** Days, one way. */
    fun leg(a: Long, b: Long): Float { val p = star(a); val q = star(b); if (p == null || q == null || p.key == q.key) return 0.2f; if (p.galaxy != q.galaxy) return 4f; return min(3f, (0.45f + sqrt((p.x - q.x) * (p.x - q.x) + (p.y - q.y) * (p.y - q.y)) / 3f) * (if (g.peoples.knows(Art.FOLDSAIL)) 0.6f else 1f)) }
    fun inTime(d: Float) = when { d < 0.03f -> "any moment"; d < 0.12f -> "within the hour"; d < 0.45f -> "in a few hours"; d < 1.1f -> "within a day"; else -> "in ${(d + 0.5f).toInt()} days" }

    // ------------------------------------------------------------------ the ports
    /** Takes a look round the towns on this world; the others are as you last saw them, or as they've grown since. */
    private fun look() {
        val w = g.worlds.id
        if (g.hasHome && !g.space.active && !Cosmos.isDeck(w)) {
            val keys = HashSet<Long>()
            fun see(key: Long, name: String, lv: Int, bl: List<Building>) {
                val pads = bl.filter { it.plan == Plan.PAD && it.done }.map { floatArrayOf(it.cx, it.y.toFloat(), it.cz) }; if (lv < 2 && pads.isEmpty()) return; keys += key
                val s = slips.firstOrNull { it.world == w && it.key == key } ?: Slip(w, key, name).also { slips += it }; s.name = name; s.level = lv; s.pads = pads; s.harbor = bl.any { it.plan == Plan.STARHARBOR && it.done }
            }
            see(Game.pack(g.homeX, g.homeY, g.homeZ), g.townName(), max(0, Settlement.level(g)), g.buildings); for (t in g.towns.others) see(t.key, t.name, t.level, t.buildings)
            for (s in slips) if (s.world == w && s.key !in keys) { slips.remove(s); val n = slips.firstOrNull { it.world == w } ?: slips.firstOrNull { it.world == 0L }; for (q in all) if (q.world == w && q.port == s.key && n != null) { q.world = n.world; q.port = n.key } }
        }
        for (c in g.colonies.list) { val k = -c.id.toLong(); val s = slips.firstOrNull { it.world == c.world && it.key == k }
            if (!c.real && c.due == 0 && !c.post && c.stage >= 4) { val q = s ?: Slip(c.world, k, c.name).also { slips += it; g.kin.tell("${c.name}, on ${worldName(c.world)}, has a landing pad and a yard of its own now.") }; q.name = c.name; q.level = c.stage; q.harbor = true; if (q.pads.isEmpty()) q.pads = listOf(floatArrayOf(0f, 0f, 0f)) }
            else if (s != null && c.real) { val n = slips.firstOrNull { it.world == c.world && it.key != k }; if (n != null) { for (q in all) if (q.world == c.world && q.port == k) q.port = n.key; slips.remove(s) } } }
    }
    /** What a town still wants before it can build ships, in a few words. */
    fun lacks(s: Slip): String? = when { !able -> "Nobody here knows how to build one yet. Your own starship comes first."; s.harbor && s.pads.isNotEmpty() -> null; s.level < 4 -> "It'll build ships once it's a City." + (if (s.pads.isEmpty()) " A landing pad comes once it's a Town." else ""); s.pads.isEmpty() -> "It needs a Landing Pad. They'll lay one out, or you can: Build, Landing Pad."; else -> "It needs a Star Harbor. They'll raise one themselves, or you can: Build, Star Harbor." }

    // ------------------------------------------------------------------ building them
    private fun christen(): String { val used = all.map { it.name }; repeat(40) { val n = "the ${A.random(r)} ${B1.random(r)}"; if (n !in used) return n }; return "Number ${next}" }
    /** What a town would build next, left to itself. */
    fun fancies(s: Slip): ShipKind {
        val w = worlds().size - 1; val war = g.stars.stage in 1..2 || g.stars.stage > 0 && g.difficulty > 0
        val want = listOf(ShipKind.HAULER to min(2, w), ShipKind.PATHFINDER to 1, ShipKind.PROSPECTOR to 1, ShipKind.WARSHIP to (if (war) 1 else 0), ShipKind.ARK to 1, ShipKind.BUILDER to 1, ShipKind.WARSHIP to 1, ShipKind.HAULER to w + w / 2, ShipKind.PROSPECTOR to 2, ShipKind.WARSHIP to 3,
            ShipKind.PATHFINDER to 2, ShipKind.ARK to 2, ShipKind.BUILDER to 2, ShipKind.PROSPECTOR to 4, ShipKind.WARSHIP to 6, ShipKind.PATHFINDER to 3, ShipKind.BUILDER to 4)
        return want.firstOrNull { of(it.first) < it.second }?.first ?: ShipKind.PROSPECTOR
    }
    fun order(s: Slip, k: ShipKind) {
        lacks(s)?.let { g.say(it); return }; if (s.order >= 0) { g.say("The yard at ${s.name} is busy with ${g.towns.article(ShipKind.entries[s.order].title.lowercase())} already."); return }
        if (at(s).size >= cap(s)) { g.say("${s.name} has all the ships it can look after. As it grows, it'll have room for more."); return }
        if (!g.frontier.pay(k.cost)) { g.say("Not enough to build it with yet: ${g.frontier.list(k.cost)}."); return }
        s.order = k.ordinal; s.ready = now + 0.4f; g.sound(Sfx.HAMMER); g.say("They've started on ${g.towns.article(k.title.lowercase())} at ${s.name}. It'll be ready ${inTime(0.4f)}."); g.saveRequested = true
    }
    private fun launch(s: Slip, k: ShipKind) {
        val q = Skyship(next++, k, christen(), s.world, s.key); q.since = now; q.until = now + 0.12f; all += q; s.work = 0f; s.order = -1; g.bump("skyships"); g.bump("sky_${k.name}"); g.gainXp(40); g.saveRequested = true
        g.kin.tell("${s.name} has built ${g.towns.article(k.title.lowercase())}, ${q.name}."); g.tip("kind_${k.name}", "${k.title}: ${k.desc.replaceFirstChar { it.lowercase() }}. They work by themselves. To tell this one what to do, tap its button on the Ships page in the Journal, or stand beside it and tap Hail ship."); val here = s.world == g.worlds.id && !g.space.active; if (here) g.sound(Sfx.FANFARE)
        if (g.stat("skyships") == 1) letters += Dialog("${cap(q.name)}", "They didn't tell you. They wanted it to be a surprise, and it's quite hard to hide a starship, so for a week now everybody in ${s.name} has been standing in front of it whenever you came by.\n\n\"She's ours,\" says ${q.captain.first}, who's going to be the captain, and hasn't stopped polishing. \"I mean, she's yours. But we built her. She's ${g.towns.article(k.title.lowercase())}. She's called ${q.name}. We voted.\"\n\n(Cities with a Landing Pad and a Star Harbor build ships of their own now. ${k.desc}. The Ships page in the Journal shows them all: where they are, what they're carrying, and what you could ask of them.)", listOf("She's beautiful" to { z: Game -> z.dialog = null }), k.color)
        else g.say("The yard at ${s.name} has launched ${g.towns.article(k.title.lowercase())}: ${q.name}.")
    }
    fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
    fun rename(q: Skyship, s: String) { val v = s.trim().take(24); if (v.isEmpty()) return; q.name = v; g.saveRequested = true }

    // ------------------------------------------------------------------ what you send home for
    /** Asking home for something, from a town of yours on another world (or for one, from home). */
    fun orderFor(w: Long) {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val town = townOn(w)
        for ((t, c) in CRATES) o += "$t: ${c.joinToString(", ") { "${it.second} ${I.name(it.first)}" }}" to { q: Game -> q.ships.ask(w, c, false) }
        if ((0 until g.works.yard.size).any { g.works.yard.counts[it] > 0 && g.works.yard.ids[it] != I.SILVER }) o += "Something out of the Yard" to { q: Game -> q.ships.yardFor(w) }
        o += "Nothing just now" to { q: Game -> q.dialog = null }
        val fleet = all.count { it.kind == ShipKind.HAULER && !it.hired }
        g.dialog = Dialog("Supplies for $town", (if (w == g.worlds.id) "You send a list home. It comes back with three things added to it, all of them cake." else "What should they take?") + "\n\n(It goes into ${town}'s stockpile, ${inTime(leg(0L, w) + 0.05f)}. ${if (fleet == 0) "You've no haulers yet, so they'll borrow a ship for it." else "You have $fleet ${if (fleet == 1) "hauler" else "haulers"}, and they take things without being asked, too."} What's in the crates comes from your towns at home, and costs you nothing.)", o, 0xFFE0B060)
    }
    private fun yardFor(w: Long) {
        val y = g.works.yard; val m = LinkedHashMap<Int, Int>(); for (i in 0 until y.size) if (y.counts[i] > 0 && y.ids[i] != I.SILVER) m.merge(y.ids[i], y.counts[i], Int::plus); val o = ArrayList<Pair<String, (Game) -> Unit>>()
        for ((id, n) in m.entries.sortedByDescending { it.value }.take(24)) { val k = min(n, if (n >= 128) 128 else 64); o += "$k ${I.name(id)} (of $n)" to { q: Game -> if (q.works.yard.count(id) >= k) { q.works.yard.remove(id, k); q.ships.ask(w, listOf(id to k), true) } else q.dialog = null } }
        o += "Never mind" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("Out of the Yard", "Everything your mines, mills and ships have brought in. Whatever you choose goes to ${townOn(w)}.", o, 0xFFE0B060)
    }
    fun ask(w: Long, goods: List<Pair<Int, Int>>, yard: Boolean) { g.dialog = null; asks += Ask(w, goods); g.bump("asks"); g.sound(Sfx.COINS); val s = dispatch(); g.say(if (s != null) "${cap(s.name)} has your list, and is loading. ${townOn(w)} will have it ${inTime(s.until - now)}." else "Your list has gone up on the board at home. The next ship out will take it."); g.saveRequested = true }
    /** A crate that nobody had to ask for. False if there's one on its way there already. */
    fun supply(w: Long, goods: List<Pair<Int, Int>>): Boolean { if (all.any { it.kind == ShipKind.HAULER && it.state in 1..2 && it.to == w } || asks.any { it.world == w }) return false; val q = all.firstOrNull { it.kind == ShipKind.HAULER && it.state == 0 && it.world == 0L && !it.hired } ?: lend(ShipKind.HAULER, 0L); q.goods = goods; depart(q, w, leg(0L, w)); return true }
    /** Finds a ship for whatever's been asked for, and borrows one if there isn't one. */
    private fun dispatch(): Skyship? {
        val a = asks.firstOrNull() ?: return null; val q = all.firstOrNull { it.kind == ShipKind.HAULER && it.state == 0 && it.world == 0L && !it.hired } ?: lend(ShipKind.HAULER, 0L)
        asks.remove(a); q.goods = a.goods; q.asked = true; depart(q, a.world, leg(0L, a.world)); return q
    }
    /** A ship borrowed for one trip. */
    fun lend(k: ShipKind, from: Long): Skyship { val s = slips.filter { it.world == from }.maxByOrNull { it.level }; val q = Skyship(next++, k, christen(), from, s?.key ?: 0L); q.hired = true; all += q; return q }
    /** People going out to live somewhere: something has to take them. */
    fun carry(from: Long, to: Long, until: Float, souls: Int) { val q = lend(ShipKind.ARK, from); q.souls = souls; depart(q, to, max(0.05f, until - now)) }
    private fun depart(q: Skyship, to: Long, days: Float) { q.state = 1; q.to = to; q.since = max(now, min(q.until, now)); q.until = q.since + days }

    // ------------------------------------------------------------------ round and round
    private fun advance(q: Skyship) {
        var guard = 0
        while (now >= q.until && guard++ < 30) { val t = max(q.until, now - 2f)
            when (q.kind) { ShipKind.HAULER -> haul(q, t); ShipKind.PATHFINDER -> roam(q, t); ShipKind.ARK -> settle(q, t); ShipKind.PROSPECTOR -> crews.dig(q, t); ShipKind.BUILDER -> crews.build(q, t); ShipKind.WARSHIP -> crews.wage(q, t) }
            if (q !in all || q.state == 0 && q.until > now) return; if (q.state == 0 && q.until <= now) q.until = now + 0.1f }
    }
    internal fun home(q: Skyship, t: Float, rest: Float) { if (q.hired) { all.remove(q); return }; q.state = 0; q.since = t; q.until = t + rest; q.trips++; q.asked = false; q.late = false; q.souls = 0; q.goods = emptyList() }
    private fun haul(q: Skyship, t: Float) { when (q.state) {
        0 -> { if (asks.isNotEmpty() && q.world == 0L) { val a = asks.removeAt(0); q.goods = a.goods; q.asked = true; q.state = 1; q.to = a.world; q.since = t; q.until = t + leg(q.world, a.world); return }
            if (!hauling) { q.until = now + 0.1f; return }
            val w = worlds().filter { it != q.world }; if (w.isEmpty()) { q.until = now + 0.2f; return }
            val busy = all.filter { it !== q && it.kind == ShipKind.HAULER && it.state in 1..2 }.map { it.to }; val to = (w.filter { it !in busy }.ifEmpty { w }).minByOrNull { g.stat("fed_$it") * 100 + (if (q.world != 0L && it == 0L) -500 else 0) + r.nextInt(60) }!!
            q.goods = load(q, to); q.to = to; q.state = 1; q.since = t; q.until = t + leg(q.world, to) }
        1 -> { q.state = 2; q.since = t; q.until = t + 0.08f; g.stats["fed_${q.to}"] = g.day; g.bump("supply_runs"); val c = g.colonies.at(q.to); deliver(q, q.to, q.goods)
            if (c != null) { c.heart = min(100f, c.heart + 3f); c.grown += 0.4f; val p = Cosmos.planet(g.homeSeed, q.to); if (p?.soc != null && !g.peoples.shut(p) && q.trips % 3 == 0) g.peoples.feel(p, 1) }
            q.goods = back(q.to); if (!g.meanwhile.on && !q.hired && !q.late && g.difficulty > 0 && q.trips > 2 && letters.isEmpty() && t > now - 0.3f && g.day >= g.stat("ship_quiet") && r.nextFloat() < 0.05f) overdue(q) }
        2 -> { q.state = 3; q.since = t; q.until = t + leg(q.to, q.world) }
        else -> { deliver(q, q.world, q.goods); home(q, t, 0.22f) }
    } }
    /** What goes aboard: first whatever would help them on, if there's plenty of it in the Yard, and then a bit of everything. */
    private fun load(q: Skyship, to: Long): List<Pair<Int, Int>> {
        if (q.world != 0L) return back(q.world)
        val out = ArrayList<Pair<Int, Int>>(); val c = g.colonies.at(to)
        if (c != null) for ((i, w) in g.colonies.wants(c).withIndex()) if (!g.colonies.has(c, i) && g.works.yard.count(w.first) >= w.second * 2) { g.works.yard.remove(w.first, w.second); c.sent = c.sent or (1 shl i); out += w; g.kin.tell("${cap(q.name)} is taking ${w.second} ${I.name(w.first)} out to ${c.name}: just what they were short of."); break }
        return out + listOf(B.PLANKS to 32, B.COBBLE to 24, I.BREAD to 4, B.TORCH to 6, B.GLASS to 4)
    }
    /** What a world sends in return. */
    private fun back(w: Long): List<Pair<Int, Int>> {
        if (w == 0L) return listOf(B.PLANKS to 32, B.COBBLE to 24, I.BREAD to 4, B.TORCH to 6); val p = Cosmos.planet(g.homeSeed, w) ?: return emptyList(); val c = g.colonies.at(w); val k = 0.8f + (c?.stage ?: 1) * 0.4f; if ((c?.folk ?: 1f) < 1f) return emptyList()
        return g.frontier.lodeOf(p.kind).map { it.first to max(1, (it.second * k).toInt()) } + (if (p.soc != null && !g.peoples.shut(p)) listOf(I.SILVER to 10 + g.peoples.era(p) * 4) else emptyList())
    }
    fun list(l: List<Pair<Int, Int>>) = l.joinToString(", ") { "${it.second} ${I.name(it.first)}" }
    /** Not every ship that comes in needs announcing. */
    private var toldAt = -9f
    private fun tell(q: Skyship, s: String) { if (!q.asked && now - toldAt < 0.22f && now >= toldAt) return; toldAt = now; g.say(s) }
    internal fun deliver(q: Skyship, w: Long, goods: List<Pair<Int, Int>>) {
        if (goods.isEmpty()) return; val here = w == g.worlds.id && !g.space.active && g.hasHome
        if (w == 0L) { for ((i, n) in goods) g.works.put(i, n); if (here && g.dist2(g.homeX.toFloat(), g.homeZ.toFloat(), g.player.x, g.player.z) < 130f * 130f) tell(q, "${cap(q.name)} is in from ${worldName(q.to)}: ${list(goods)}, to the Yard.") }
        else if (here) { stow(w, goods); tell(q, "${cap(q.name)} is down, from ${worldName(q.world)}: ${list(goods)}, for ${g.townName()}'s stockpile.") }
        else { val m = crates.getOrPut(w) { LinkedHashMap() }; synchronized(m) { for ((i, n) in goods) m[i] = min(400, (m[i] ?: 0) + n) }; if (q.asked) g.say("${cap(q.name)} has reached ${townOn(w)} with what you sent.") }
    }
    /** Into the stockpile; what won't fit waits by the pad. */
    private fun stow(w: Long, goods: List<Pair<Int, Int>>) { for ((i, n) in goods) { val left = g.stockpile.add(i, n); if (left > 0) { val m = crates.getOrPut(w) { LinkedHashMap() }; synchronized(m) { m[i] = min(400, (m[i] ?: 0) + left) } } } }
    private var stowed = 0L
    private fun unpack() {
        val w = g.worlds.id; if (w == 0L || !g.hasHome || g.space.active || !g.started || g.voyage.landing) return; val m = crates[w] ?: return; val l = synchronized(m) { m.entries.map { it.key to it.value } }; if (l.isEmpty()) return
        if (stowed == w && g.day == g.stat("crate_day")) return; stowed = w; g.stats["crate_day"] = g.day; crates.remove(w); stow(w, l); val left = crates[w]?.values?.sum() ?: 0; if (left < l.sumOf { it.second }) g.say("Crates were waiting by the landing pad: ${list(l.take(5))}${if (l.size > 5) ", and more" else ""}. They're in the stockpile.")
    }
    fun waiting(w: Long) = crates[w]?.let { m -> synchronized(m) { m.entries.map { it.key to it.value } } } ?: emptyList()

    private fun overdue(q: Skyship) {
        q.late = true; q.until += 1f; g.stats["ship_quiet"] = g.day + 5; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val at = worldName(q.to)
        if (g.frontier.fleet[2] > 0 || crews.idle().isNotEmpty()) o += "Send ${if (g.frontier.fleet[2] > 0) "the escorts" else "a warship"} to look" to { z: Game -> z.dialog = null; q.until = z.day + z.time + 0.15f; z.works.put(I.STAR_METAL, 4); z.gainXp(30); z.say("They found her behind a moon, with every light out and everybody aboard holding their breath. The black ships didn't stay to be introduced. 4 Star Metal, to the Yard.") }
        val p = all.firstOrNull { it.kind == ShipKind.PATHFINDER && it.state == 0 }; if (p != null) o += "Ask ${p.name} to go and see" to { z: Game -> z.dialog = null; q.until = z.day + z.time + 0.3f; z.gainXp(20); z.say("\"Found them,\" says ${p.captain.first}. \"They'd stopped to help somebody push. Nobody's sure what it was they were pushing.\"") }
        o += "Light the lamps, and wait" to { z: Game -> z.dialog = null; z.say(if (z.rnd.nextFloat() < 0.6f) "She came in a day late with a dent in her, and wouldn't say how she got it." else "She came in a day late, and three crates short. \"They looked hungry,\" says ${q.captain.first}, and won't say who."); if (q.goods.isNotEmpty()) q.goods = q.goods.map { it.first to max(1, it.second * 2 / 3) } }
        letters += Dialog("${cap(q.name)} is late", "She should have been over $at by now. She isn't.\n\n${q.captain.first}'s sister has come to stand by the landing pad. She says she was passing.", o, 0xFFFFB060)
    }

    // ------------------------------------------------------------------ going to look
    /** Stars nobody of yours has been to, near one of your ports. */
    fun places(q: Skyship): List<StarSystem> { val out = LinkedHashMap<Long, StarSystem>(); repeat(12) { g.frontier.fresh(q.world, 1 + it / 5, 3 + it / 3)?.let { s -> out[s.key] = s } }; return out.values.sortedBy { leg(q.world, it.key) }.take(5) }
    private fun roam(q: Skyship, t: Float) { when (q.state) {
        0 -> { if (q.sent == 0L && !roaming) { q.until = now + 0.1f; return }; val s = (if (q.sent != 0L) star(q.sent) else null) ?: g.frontier.fresh(q.world, 1, 5) ?: run { q.until = now + 0.5f; return }; q.sent = 0L; q.to = s.key; q.state = 1; q.since = t; q.until = t + max(0.35f, leg(q.world, s.key)) }
        1 -> { q.state = 2; q.since = t; q.until = t + 0.4f }
        2 -> { q.state = 3; q.since = t; q.until = t + max(0.35f, leg(q.world, q.to)); seen(q) }
        else -> { for ((i, n) in q.goods) g.works.put(i, n); if (q.goods.isNotEmpty() && q.world == g.worlds.id && !g.space.active) g.say("${cap(q.name)} is home, with ${list(q.goods)}."); g.bump("explored_stars"); home(q, t, 0.35f) }
    } }
    fun send(q: Skyship, key: Long) { q.sent = key; if (q.state == 0) q.until = min(q.until, now); g.sound(Sfx.THRUST, pitch = 1.2f); g.say("${cap(q.name)} is off to ${star(key)?.name ?: "see what's there"}."); g.saveRequested = true }
    private fun find(p: Planet, q: Skyship) { if (p.id in finds) return; finds.add(0, p.id); while (finds.size > 8) finds.removeAt(finds.size - 1); by[p.id] = q.name }
    /** They've had a look round. What they saw, and what you'd like done about it. */
    private fun seen(q: Skyship) {
        val s = star(q.to) ?: return; val new = g.stat("sys_${s.key}") == 0; g.stats["sys_${s.key}"] = max(1, g.stat("sys_${s.key}")); if (new) g.bump("charted"); val c = q.captain.first
        val good = s.planets.filter { g.colonies.why(it) == null && g.colonies.at(it.id) == null && g.colonies.ease(it) >= 0.8f }.maxByOrNull { g.colonies.ease(it) + (if (it.soc == null) 0.1f else 0f) }
        val folk = s.planets.firstOrNull { it.soc != null && !g.peoples.shut(it) && g.worlds.notes[it.id] == null }; val any = s.planets.randomOrNull(r)
        val l = ArrayList<Int>(); if (good != null) l += listOf(0, 0, 0); if (folk != null) l += listOf(1, 1); l += listOf(2, 3, 4, 5, 6, 8, 9, 10, 11); if (g.difficulty > 0) l += 7; l.removeAll { it > 1 && g.stat("tale_seen") shr it and 1 == 1 }; if (l.isEmpty()) { g.stats["tale_seen"] = 0; l += 9 }
        val k = l.random(r); if (k > 1) g.stats["tale_seen"] = g.stat("tale_seen") or (1 shl k); if (good != null) find(good, q)
        val d = tale(q, k, s, good, folk, any); g.kin.tell("${cap(q.name)} has been to ${s.name}: ${s.star.title.lowercase()}, ${s.planets.size} ${if (s.planets.size == 1) "world" else "worlds"}." + (if (good != null) " ${good.name} looks like a good place to live." else ""))
        if (letters.isEmpty() && now - q.since < 0.5f && g.day >= g.stat("tale_quiet")) { letters += d; g.stats["tale_quiet"] = g.day + 2 } else if (good != null) g.say("$c, of ${q.name}, has found a good place to live: ${good.name}, at ${s.name}.")
    }
    private fun ans(t: String, f: (Game) -> Unit) = t to { z: Game -> z.dialog = null; f(z) }
    fun tale(q: Skyship, k: Int, s: StarSystem, good: Planet?, folk: Planet?, any: Planet?): Dialog {
        val c = q.captain.first; val from = "Word from ${q.name}"; val end = "\n\n(${c}, at ${s.name}. The star's on your map now.)"; fun got(vararg p: Pair<Int, Int>) { q.goods = q.goods + p.toList() }
        fun d(t: String, vararg o: Pair<String, (Game) -> Unit>) = Dialog(from, t + end, o.toList(), q.kind.color)
        return when (k) {
            0 -> { val p = good!!; d("\"I've found somewhere,\" says $c. \"It's called ${p.name}. ${p.kind.blurb} There's ${g.frontier.rich(p)}, and it's ${g.colonies.easeSays(p)}.\"\n\nA pause. \"I took my boots off. I don't usually take my boots off.\"${if (p.soc != null) "\n\n\"There are people here already. ${cap(p.soc.name)}. They brought me a chair.\"" else ""}",
                ans("Let's send people there") { z -> z.stats["ark_quiet"] = 0; g.ships.finds.remove(p.id); g.ships.finds.add(0, p.id); if (!g.ships.offer(p)) z.say("${p.name} is at the top of the list, on the Colonies page. An ark will take people there as soon as there's one free and people to go.") }, ans("Mark it on the map, for later") { z -> z.gainXp(15); z.say("${p.name} is on the Colonies page, marked with a star.") }) }
            1 -> { val p = folk!!; val so = p.soc!!; d("\"There's somebody here,\" says $c, very quietly. \"${cap(so.name)}, of the ${so.race.folk}. ${so.custom} They'd like to know who's asking.\"",
                ans("Tell them we're friends") { z -> z.bump("hail_${p.id}", 12); z.gainXp(20); z.say("They've put ${q.name} in a song. When you meet them, they'll know who you are.") }, ans("Give them something from the hold") { z -> if (z.frontier.pay(listOf(I.SILVER to 40))) { z.bump("hail_${p.id}", 24); z.gainXp(30); got(z.frontier.lodeOf(p.kind)[0]); z.say("They gave something back, and then something else, and it nearly turned into a contest.") } else { z.bump("hail_${p.id}", 8); z.say("There wasn't much in the hold. They were very nice about it.") } }, ans("Come away, and don't disturb them") { z -> z.gainXp(10) }) }
            2 -> d("\"There's a ship,\" says $c. \"Dead in the water, only there isn't any water. It's older than anything. Every door on it's been left open, as if they all got up at once and went out.\"",
                ans("Bring back what you can carry") { z -> if (r.nextFloat() < 0.75f) { got(I.STAR_METAL to 6 + r.nextInt(6), I.CIRCUIT to 1 + r.nextInt(2)); z.say("\"We shut the doors after us,\" says $c. \"It seemed polite.\"") } else { q.until += 0.6f; z.say("\"It's all right,\" says $c. \"But something else had the same idea, and it's bigger than us. We're taking the long way home.\"") } }, ans("Leave a lamp burning in it") { z -> z.gainXp(40); z.bump("kindness"); z.say("The lamp's still lit. People have started using it to find their way.") })
            3 -> d("\"They were singing,\" says $c. \"Forty of them, each as long as a street. They swam round us twice, and then the big one opened an eye, and I don't know what I said. I think I said sorry.\"",
                ans("Follow them a while") { z -> val n = z.frontier.fresh(q.to, 1, 4); if (n != null) { z.stats["sys_${n.key}"] = 1; z.bump("charted"); z.say("They led ${q.name} to a star that isn't on any chart: ${n.name}. It's on yours now.") } else z.gainXp(40); q.until += 0.3f }, ans("Write the song down, and bring it home") { z -> got(I.ECHO to 1); z.say("Nobody at home can sing it. Everybody's humming it.") })
            4 -> d("\"We're one more than we were,\" says $c. \"In with the potatoes. She's about nine, and she's from ${worldName(q.world).let { if (it == "home") "home" else it }}, and she says she isn't sorry. She's asked if she can steer.\"",
                ans("Let her steer") { z -> z.gainXp(25); z.kin.tell("A girl of nine steered ${q.name} past ${s.name}, and only hit one thing."); z.say("\"She's better than I am,\" says $c, a day later, in a flat voice.") }, ans("Bring her home at once. Kindly") { z -> q.until = min(q.until, now + 0.35f); z.say("Her mother was waiting at the pad. There was shouting, and then there wasn't.") })
            5 -> d("\"There's a station here with one light on,\" says $c. \"So we knocked. There's a fellow lives in it by himself. He's kept it running for thirty years, in case anybody came. I didn't like to tell him nobody was going to.\"",
                ans("Ask him to come and live with us") { z -> val w = q.world; if (w == z.worlds.id && z.hasHome && !z.space.active) z.npcs.add(z.folk.newcomer()) else z.worlds.notes[w]?.let { it.newcomers++ }; z.bump("recruit"); z.gainXp(25); z.say("He's coming. He's bringing the light bulb.") }, ans("Leave him some company") { z -> got(I.STARGLASS to 3); z.bump("kindness"); z.say("They left him the ship's second-best cat. He's written twice already. It's all about the cat.") })
            6 -> d("\"I don't want to worry anybody,\" says $c, \"but that star's been on the wrong side of us since breakfast. We might have been holding the chart by the wrong end. There's a blue one ahead, and a very old lamp behind.\"",
                ans("Steer for the lamp") { z -> z.say("Somebody hung it there once for exactly this. They were home by supper."); q.until = min(q.until, now + 0.5f); z.gainXp(20) }, ans("Try the blue one") { z -> if (r.nextBoolean()) { got(I.AETHER to 5, I.GLIMMER to 6); z.say("It wasn't the way home. It was much better than that.") } else { q.until += 0.9f; z.say("It was the way to a different blue one.") } })
            7 -> d("\"Black ships,\" says $c. \"Three. They haven't seen us. We're behind a rock. It's not a very big rock.\"",
                ans("Stay behind the rock") { z -> q.until += 0.4f; z.gainXp(15); z.say("They stayed behind the rock for nine hours. Somebody knitted a hat.") }, ans("Run for it") { z -> if (r.nextFloat() < 0.7f) { q.until = min(q.until, now + 0.35f); z.say("\"Never seen her go like that,\" says $c. \"I'm not sure she liked it.\"") } else { q.until += 0.8f; z.say("They got away, minus a fin. They're coming home sideways.") } }, ans("Bang on the hull, and shout like thirty people") { z -> if (r.nextFloat() < 0.5f) { got(I.STAR_METAL to 9); z.gainXp(50); z.say("It worked! They left in such a hurry that bits came off.") } else { q.until += 1f; z.say("It did not work. Everybody's fine. There's a hole in the kettle.") } })
            8 -> d("\"There's a door,\" says $c. \"Standing by itself on ${any?.name ?: "a rock"}. No wall. It's got writing on it, and our Mystic says it says 'Pull'.\"",
                ans("Pull") { z -> got(listOf(I.WORLD_HEART to 1, I.ECHO to 2, I.STARGLASS to 8, I.GOLD to 5).random(r)); z.say("\"It opened,\" says $c. \"It's a cupboard. Whoever they were, they had a very good cupboard.\"") }, ans("Push") { z -> z.gainXp(35); z.say("\"It opened,\" says $c. \"It's the other side of the door. We've all been through it now. We feel better, and we don't know why.\"") })
            9 -> d("\"There's nobody here,\" says $c. \"There's nothing here. It's just ${s.star.title.lowercase()}, and quiet, and it comes up over the edge of things very slowly. We've been sitting on the roof.\"",
                ans("Stay as long as you like") { z -> q.until += 0.3f; z.gainXp(30); g.kin.tell("The crew of ${q.name} sat on the roof at ${s.name} and watched it come up. They say you'd have liked it."); z.say("They stayed for one more. They've brought you a drawing.") }, ans("Lovely. What's next?") { z -> q.until = min(q.until, now + 0.35f); z.gainXp(10) })
            10 -> { val i = listOf(Triple(I.BREAD, 12, I.STARGLASS to 4), Triple(I.CLOTH, 6, I.STAR_METAL to 8), Triple(I.IRON, 14, I.AETHER to 6)).random(r); d("\"We've met a trader,\" says $c. \"I say met. We hit him. Nobody's hurt, and he's being very nice about it, and he'd like ${i.second} ${I.name(i.first)}. He's offering ${i.third.second} ${I.name(i.third.first)}, and he says he won't mention the paint.\"",
                (if (g.frontier.can(listOf(i.first to i.second))) "Done" else "✗ Done") + ": ${g.frontier.list(listOf(i.first to i.second))}" to { z: Game -> if (z.frontier.pay(listOf(i.first to i.second))) { z.dialog = null; got(i.third); z.say("\"Pleasure doing business,\" says the trader. \"Mind how you go. No, really. Mind.\"") } else z.say("You haven't got enough to send.") }, ans("Apologize, and send him some paint") { z -> z.gainXp(15); z.say("He's painted a small ship on the side of his, with a line through it.") }) }
            else -> { val p = any; d("\"${p?.name ?: "This place"} hums,\" says $c. \"You can hear it through your feet. Our cook put a pan down on a rock, and the pan started humming too, and now we can't get it to stop.\"",
                ans("Bring some of the rock") { z -> got(if (p != null) z.frontier.lodeOf(p.kind)[0].let { it.first to it.second * 3 } else I.GLIMMER to 8); z.say("The pan has been given its own room.") }, ans("Hum back") { z -> z.gainXp(35); z.bump("kindness"); z.say("There was a silence. Then the whole world did the second verse.") }) }
        }
    }

    // ------------------------------------------------------------------ going to stay
    /** Where they'd most like to go: somewhere a pathfinder has found, or somewhere near and kind. */
    fun choices(from: Long): List<Planet> { val k = g.colonies; val l = finds.mapNotNull { Cosmos.planet(g.homeSeed, it) }.filter { k.why(it) == null && k.at(it.id) == null }; return (l + k.worlds().filter { k.why(it) == null && k.ease(it) >= 0.75f && leg(from, it.id) < 1.6f }.sortedBy { leg(from, it.id) * 2f - k.ease(it) }).distinctBy { it.id }.take(3) }
    private fun settle(q: Skyship, t: Float) { when (q.state) {
        0 -> { q.until = now + 0.15f; if (g.day < g.stat("ark_quiet") || g.colonies.list.size >= 24 || !letters.isEmpty()) return; val k = min(8, g.colonies.spare(q.world)); if (k < 4) return; val c = choices(q.world); if (c.isEmpty()) return
            if (free) { found(q, c[0], k); return }; invite(q, c, k) }
        1 -> { q.state = 2; q.since = t; q.until = t + 0.15f; q.souls = 0 }
        2 -> { q.state = 3; q.since = t; q.until = t + leg(q.to, q.world) }
        else -> home(q, t, 0.5f)
    } }
    private fun invite(q: Skyship, c: List<Planet>, k: Int) {
        g.stats["ark_quiet"] = g.day + 4; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val town = slip(q)?.name ?: townOn(q.world)
        for (p in c) o += "To ${p.name}: ${p.kind.title.lowercase()}, ${g.colonies.easeSays(p)}${by[p.id]?.let { ". Found by $it" } ?: ""}" to { z: Game -> z.dialog = null; if (!found(q, p, min(k, z.colonies.spare(q.world)))) z.say("They've changed their minds, for now.") }
        o += "Wherever you like. You needn't ask me again" to { z: Game -> z.dialog = null; free = true; if (!found(q, c[0], min(k, z.colonies.spare(q.world)))) z.say("They'll go as soon as they're ready.") }; o += "Not yet" to { z: Game -> z.dialog = null; z.stats["ark_quiet"] = z.day + 8; z.say("They'll ask again in a week or so. They've already packed.") }
        letters += Dialog("$k people from $town", "They've come together, in their good coats, and pushed somebody to the front.\n\n\"We've been talking,\" says ${q.captain.first}, who's captain of ${q.name}. \"There's $k of us. We've got a ship, and nobody's using all that sky. We'd like to go and see if we can't start somewhere of our own. We'd write.\"", o, q.kind.color)
    }
    /** Somewhere has just been found: go now, if there's an ark in port. */
    fun offer(p: Planet): Boolean { val q = all.firstOrNull { it.kind == ShipKind.ARK && it.state == 0 && !it.hired } ?: return false; val k = min(8, g.colonies.spare(q.world)); if (k < 4 || g.colonies.why(p) != null || g.colonies.at(p.id) != null) return false; return found(q, p, k) }
    private fun found(q: Skyship, p: Planet, k: Int): Boolean {
        if (k < 2) return false; val d = leg(q.world, p.id); val c = g.colonies.sail(p, k, q.world, d, q.captain.name) ?: return false; finds.remove(p.id); g.stats["ark_quiet"] = g.day + 7; q.state = 1; q.to = p.id; q.since = now; q.until = max(now + 0.05f, c.due.toFloat()); q.souls = k; g.bump("arks_out"); g.saveRequested = true
        if (q.world == g.worlds.id && !g.space.active) g.sound(Sfx.CHEER); g.say("${cap(q.name)} is away, with $k people and a great many boxes, for ${p.name}. They'll be there ${inTime(q.until - now)}."); return true
    }

    // ------------------------------------------------------------------ what you see
    /** A ship you can look at on this world: where it stands, whether its engines are lit, and whether there's cargo out beside it. */
    class Seen(val ship: Skyship, val x: Float, val y: Float, val z: Float, val yaw: Float, val hot: Boolean, val down: Boolean, val busy: Boolean)
    private fun secs(d: Float) = d * g.dayLength * g.dayMul()
    fun seen(): List<Seen> {
        if (all.isEmpty() || g.space.active || g.deep.active || !g.hasHome) return emptyList(); val w = g.worlds.id; val t = now; val out = ArrayList<Seen>(); val used = HashSet<Long>(); val v = g.voyage
        for (q in all) {
            val up = if (q.state == 1 && q.world == w) secs(t - q.since) else if (q.state == 3 && q.to == w && q.lands) secs(t - q.since) else 99f
            val dn = if (q.state == 1 && q.to == w && q.lands) secs(q.until - t) else if (q.state == 3 && q.world == w) secs(q.until - t) else 99f
            val on = q.state == 0 && q.world == w || q.state == 2 && q.to == w && q.lands; if (!on && up > LIFT && dn > LIFT) continue
            val s = slips.filter { it.world == w && it.pads.isNotEmpty() }.let { l -> l.firstOrNull { it.key == q.port && q.world == w } ?: l.maxByOrNull { it.level } }
            val pad = s?.pads?.firstOrNull { p -> val k = Game.pack(floor(p[0]).toInt(), 0, floor(p[2]).toInt()); k !in used && !(v.parkedHere && abs(v.x - p[0]) < 6f && abs(v.z - p[2]) < 6f || v.landing && abs(v.x - p[0]) < 6f && abs(v.z - p[2]) < 6f) }
            val yaw = q.id * 1.7f % 6.28f; val k = min(up, dn).coerceIn(0f, LIFT); val lift = if (on) 0f else k * k * 2.1f; val slide = if (on) 0f else k * k * 0.9f; val hot = !on
            if (pad != null) { used += Game.pack(floor(pad[0]).toInt(), 0, floor(pad[2]).toInt()); out += Seen(q, pad[0] + cos(yaw) * slide, pad[1] + 0.05f + lift, pad[2] + sin(yaw) * slide, yaw, hot, on, on && q.kind != ShipKind.PATHFINDER && q.kind != ShipKind.WARSHIP) }
            else { val p = s?.pads?.firstOrNull(); val n = out.count { !it.down && it.ship !== q }; if (n >= 3 && on) continue; val bx = p?.get(0) ?: (g.homeX + 0.5f); val bz = p?.get(2) ?: (g.homeZ + 0.5f); val by = (p?.get(1) ?: g.homeY.toFloat()) + (if (p == null) 34f else 19f) + n * 9f; out += Seen(q, bx + cos(yaw) * slide, by + lift + sin(t * 900f + q.id) * 0.2f, bz + sin(yaw) * slide, yaw, true, false, false) } }
        return out
    }
    private val lit = HashSet<Int>()
    private fun flames(dt: Float) {
        for (s in seen()) { val q = s.ship; val near = g.dist2(s.x, s.z, g.player.x, g.player.z) < 90f * 90f; val moving = q.state == 1 || q.state == 3
            if (moving && near && lit.add(q.id * 4 + q.state)) g.sound(if (q.state == 1 && q.world == g.worlds.id || q.state == 3 && q.lands && q.to == g.worlds.id) Sfx.LAUNCH else Sfx.THRUST, s.x, s.z, 0.9f)
            if (!moving) { if (lit.removeAll { it / 4 == q.id } && near && s.down) { g.sound(Sfx.THUD, s.x, s.z, 0.7f); g.sound(Sfx.STEAM, s.x, s.z, 0.8f) } }
            if (s.hot && near) for (i in 0 until (if (moving) 2 else 1)) if (moving || r.nextFloat() < dt * 8f) g.particles.add(Particle(s.x + r.nextFloat() * 1.8f - 0.9f, s.y - 0.1f, s.z + r.nextFloat() * 1.8f - 0.9f, r.nextFloat() * 3 - 1.5f, -4f - r.nextFloat() * 4, r.nextFloat() * 3 - 1.5f, 0.6f, if (i == 0) 0xFFFFFFE0.toInt() else 0xFFFFA040.toInt(), 0.15f, 0f, true)) }
    }
    /** Ships between here and there, seen from out in space: where each is, and which way it's pointing. */
    class Lane(val ship: Skyship, val x: Float, val y: Float, val z: Float, val yaw: Float, val pitch: Float)
    fun lanes(): List<Lane> {
        val sp = g.space; if (!sp.active || all.isEmpty()) return emptyList(); val out = ArrayList<Lane>()
        val here = sp.sys.key; fun off(q: Skyship): FloatArray { val b = sp.bodies.firstOrNull { it.fleet != null && it.fleet!!.key == q.foe } ?: if (q.kind == ShipKind.PROSPECTOR) sp.bodies.firstOrNull { it.kind == Orb.ROCKS } else null; if (b != null) return floatArrayOf(b.x, b.y + 30f, b.z); val a = q.id * 2.4f; return floatArrayOf(cos(a) * 900f, 40f, sin(a) * 900f) }
        for (q in all) { if (q.state == 2 && q.adrift && q.to == here) { val o = off(q); val a = now * 260f + q.id * 1.3f; out += Lane(q, o[0] + cos(a) * 95f, o[1] + sin(a * 0.7f) * 14f, o[2] + sin(a) * 95f, a + PI.toFloat() / 2f, 0f); continue }
            if (q.state != 1 && q.state != 3) continue; val fromW = if (q.state == 1) q.world else q.to; val toW = if (q.state == 1) q.to else q.world
            fun place(w: Long, o: FloatArray?): FloatArray? { val b = sp.bodies.firstOrNull { it.planet != null && it.planet.id == w }; if (b != null) return floatArrayOf(b.x, b.y, b.z); if (o == null) return null; val a = (w xor (w ushr 17)).toInt() % 628 / 100f; return floatArrayOf(o[0] + cos(a) * 1500f, o[1] + 60f, o[2] + sin(a) * 1500f) }
            val there = if (q.adrift && q.to == here) off(q) else null; var a = if (q.adrift && q.state == 3) there else place(fromW, null); var b = if (q.adrift && q.state == 1) there else place(toW, null); if (a == null && b == null) continue; if (a == null) a = place(fromW, b); if (b == null) b = place(toW, a); if (a == null || b == null) continue
            val u = ((now - q.since) / (q.until - q.since).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
            fun at(v: Float): FloatArray { val x = a[0] + (b[0] - a[0]) * v; val z = a[2] + (b[2] - a[2]) * v; val y = a[1] + (b[1] - a[1]) * v + sin(v * PI.toFloat()) * 46f; val l = sqrt(x * x + z * z).coerceAtLeast(1f); val k = sin(v * PI.toFloat()) * max(0f, 330f - l); return floatArrayOf(x + x / l * k, y, z + z / l * k) }
            val p = at(u); val f = at(min(1f, u + 0.01f)); val h = at(max(0f, u - 0.01f)); val dx = f[0] - h[0]; val dy = f[1] - h[1]; val dz = f[2] - h[2]
            // several going the same way go side by side
            val w = if (q.kind == ShipKind.WARSHIP) (q.id % 5 - 2) * 17f else 0f; val dl = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f); out += Lane(q, p[0] - dz / dl * w, p[1] + abs(w) * 0.2f, p[2] + dx / dl * w, atan2(dz, dx), atan2(dy, sqrt(dx * dx + dz * dz))) }
        return out
    }
    private fun wave() { if (!g.space.active || g.space.foes.isNotEmpty()) return; val s = g.space
        for (l in lanes()) if ((l.x - s.x) * (l.x - s.x) + (l.y - s.y) * (l.y - s.y) + (l.z - s.z) * (l.z - s.z) < 130f * 130f && g.stat("waved_${l.ship.id}") != g.day + 1) { g.stats["waved_${l.ship.id}"] = g.day + 1; g.sound(Sfx.CHIME); g.say(listOf("${cap(l.ship.name)} goes by, and waggles her fins at you.", "\"Is that you?\" says ${l.ship.captain.first}, on the radio, from ${l.ship.name}. \"It IS you! Everybody wave!\"", "${cap(l.ship.name)} blinks her lamps at you: three short, one long. It means the kettle's on.").random(r)); return } }

    // ------------------------------------------------------------------ on the pad
    fun act(): Game.WorldAct? { if (all.isEmpty() || !g.player.onGround) return null; val s = seen().filter { it.down && g.dist2(it.x, it.z, g.player.x, g.player.z) < 42f && abs(g.player.y - it.y) < 4f }.minByOrNull { g.dist2(it.x, it.z, g.player.x, g.player.z) } ?: return null; return Game.WorldAct("Hail\nship") { hail(s.ship) } }
    /** Where she's off to next, if anybody knows. */
    fun bound(q: Skyship): Long? = when { q.state == 2 && q.lands -> q.world; q.state == 0 && q.kind == ShipKind.HAULER -> worlds().filter { it != q.world }.minByOrNull { g.stat("fed_$it") }; else -> null }
    fun line(q: Skyship): String { if (q.kind > ShipKind.ARK) return crews.line(q); val w = worldName(q.to); val h = worldName(q.world); val d = q.until - now
        return when (q.kind) {
            ShipKind.PATHFINDER -> { val s = star(q.to)?.name ?: "somewhere"; when (q.state) { 0 -> if (q.sent != 0L) "Off to ${star(q.sent)?.name} any moment" else "In port${slip(q)?.let { ", at ${it.name}" } ?: ""}${if (roaming) ", choosing where to go" else ", waiting for you to say where"}"; 1 -> "On her way to $s: there ${inTime(d)}"; 2 -> "Having a look round $s"; else -> "Coming home from $s: back ${inTime(d)}" } }
            ShipKind.ARK -> when (q.state) { 0 -> "In port${slip(q)?.let { ", at ${it.name}" } ?: ""}" + (if (g.colonies.spare(q.world) < 4) ", until there are enough people to spare" else if (free) ", packing" else ", hoping you'll say yes"); 1 -> "On the way to $w with ${q.souls} ${if (q.souls == 1) "person" else "people"}: there ${inTime(d)}"; 2 -> "Down on $w, saying goodbye"; else -> "On her way home from $w: back ${inTime(d)}" }
            ShipKind.HAULER -> when (q.state) { 0 -> "In port${slip(q)?.let { ", at ${it.name}" } ?: ""}" + (if (!hauling) ", with nothing to do" else if (worlds().size < 2) ", until you've people on another world to fly to" else ", loading"); 1 -> "On the way to $w${if (q.goods.isEmpty()) "" else " with ${list(q.goods)}"}: there ${inTime(d)}"; 2 -> "Unloading on $w"; else -> "On her way back${if (q.world == 0L) " home" else " to $h"}${if (q.goods.isEmpty()) "" else " with ${list(q.goods)}"}: there ${inTime(d)}" }
            else -> crews.line(q) } }
    fun hail(q: Skyship) {
        val c = q.captain; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val to = bound(q)
        if (to != null && to != g.worlds.id && !q.hired) o += "Ride along to ${worldName(to)}" to { z: Game -> z.ships.ride(q, to) }
        if (q.kind == ShipKind.PATHFINDER && q.state == 0) o += "There's somewhere I'd like you to look" to { z: Game -> z.ships.point(q) }
        if (q.kind == ShipKind.PROSPECTOR) o += "There's something I'd like you to dig for" to { z: Game -> z.ships.crews.pickLode(q) }
        if (q.kind == ShipKind.BUILDER) o += "There's something I'd like you to build" to { z: Game -> z.ships.crews.pickSite(q) }
        if (q.kind == ShipKind.WARSHIP) o += "Show me the war table" to { z: Game -> z.ships.crews.table() }
        if (q.kind == ShipKind.ARK && q.state == 0 && !q.hired && able) o += "Would you take people somewhere?" to { z: Game -> val k = min(8, g.colonies.spare(q.world)); val l = choices(q.world); if (k < 4 || l.isEmpty()) z.dialog = Dialog(c.first, if (l.isEmpty()) "\"I would. But I don't know anywhere to take them. Send somebody to look first.\"" else "\"I would. But there aren't enough of them who want to go, just now. When the town's bigger, ask me again.\"", listOf("Fair enough" to { y: Game -> y.dialog = null }), q.kind.color) else { g.stats["ark_quiet"] = 0; invite(q, l, k); z.dialog = letters.pollLast() } }
        if (g.stars.canCall) o += "Have you seen my own ship?" to { z: Game -> z.voyage.callDialog() }
        o += (if (q.hired) "Safe journey" else "Carry on, captain") to { z: Game -> z.dialog = null }
        val says = listOf("Mind the paint. It's still thinking about drying.", "She pulls a bit to the left. We've stopped fighting it. We just start further right.", "Three days out there and you forget there's such a thing as rain. Then you land in it.", "The cook's from ${worldName(worlds().random(r)).let { if (it == "home") "here" else it }}. We eat very well, and very strangely.", "People ask if I'm ever frightened. I say no. The ship knows better.")
        g.dialog = Dialog(cap(q.name), "${q.kind.title}, captained by ${c.name}.${if (q.trips > 0) " ${q.trips} ${if (q.trips == 1) "trip" else "trips"} out and home." else " She's never been anywhere yet."}\n\n${line(q)}.\n\n\"${says[Math.floorMod(q.id + q.trips, says.size)]}\"", o, q.kind.color)
    }
    fun point(q: Skyship) {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); for (s in places(q)) o += "${s.name}: ${s.star.title.lowercase()}, ${s.planets.size} ${if (s.planets.size == 1) "world" else "worlds"}, ${inTime(leg(q.world, s.key)).removePrefix("in ").removePrefix("within ")} away" to { z: Game -> z.dialog = null; z.ships.send(q, s.key) }
        o += "Wherever you like" to { z: Game -> z.dialog = null; z.ships.roaming = true; q.until = min(q.until, now) }; o += "Nowhere yet" to { z: Game -> z.dialog = null }
        g.dialog = Dialog("Where to?", "${q.captain.first} unrolls a chart. It's mostly blank. That's what's so good about it.\n\n(Nobody of yours has been to any of these.)", o, q.kind.color)
    }
    /** A seat by the window. */
    fun ride(q: Skyship, to: Long) {
        if (g.raiding || g.deep.active) { g.say("Not just now."); return }; g.dialog = null; g.leaveMount(); g.cancelAct(); g.sound(Sfx.LAUNCH); g.flash = 1f; val d = min(0.5f, leg(g.worlds.id, to)); g.time += d; while (g.time >= 1f) { g.time -= 1f; g.day++ }
        val from = g.worlds.id; g.worlds.go(to); g.voyage.come(); if (g.hasHome) { val p = g.player; p.x = g.homeX + 1.5f; p.z = g.homeZ + 0.5f; p.y = g.homeY + 1f; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; g.started = false }
        if (q.state == 0) { q.to = to; q.goods = if (q.kind == ShipKind.HAULER) load(q, to) else emptyList(); q.state = 1; q.since = now - d; q.until = now } else { q.state = 3; q.since = now - d; q.until = now }
        g.graceT = max(g.graceT, 6f); g.bump("rides"); g.gainXp(10); g.saveRequested = true; g.say("You ride out with ${q.name}, in the seat by the window. ${if (to == 0L) "Home gets bigger, and bigger, and then it's all there is." else "${worldName(to)} comes up like a lamp somebody's carrying toward you."}"); if (from != to && g.voyage.tier > 0) g.tip("ride", "Your own ship has followed along, empty, and is waiting for you here.")
    }

    // ------------------------------------------------------------------ day by day
    private var tick = 0.5f; private var slow = 0f
    fun step(dt: Float) {
        if (!open) return; if (!g.space.active) flames(dt)
        tick -= dt; if (tick > 0f) return; tick = 0.5f; slow -= 0.5f; if (slow <= 0f) { slow = 2f; if (g.started || g.space.active) look(); wave() }
        if (last < 0) last = g.day; if (g.day > last) { val n = min(20, g.day - last); last = g.day; repeat(n) { dawn() } }
        for (s in slips) if (s.order >= 0 && now >= s.ready) launch(s, ShipKind.entries[s.order])
        for (q in all) if (now >= q.until) advance(q)
        if (asks.isNotEmpty() && all.none { it.kind == ShipKind.HAULER && it.state == 0 && it.world == 0L && !it.hired && it.until < now + 0.02f }) dispatch()
        unpack()
    }
    /** A quarter of a day, while the game was shut. */
    fun pass(morning: Boolean) {
        if (!open) return; if (morning) { last = g.day; if (!g.space.active && !g.deep.active) look(); dawn() }
        for (s in slips) if (s.order >= 0 && now >= s.ready) launch(s, ShipKind.entries[s.order]); for (q in all) if (now >= q.until) advance(q); if (asks.isNotEmpty()) dispatch()
    }
    private fun dawn() { if (!able || all.size >= 48) return; for (s in slips) { val n = at(s).size; if (s.order >= 0 || s.pads.isEmpty() || n >= cap(s) || all.count { !it.hired } >= 32) continue; s.work += 1f + (s.level - 4) * 0.2f; if (s.work >= LAID + n * 1.5f) launch(s, fancies(s)) } }
    /** One line about what's next. */
    fun next(): String { val v = g.voyage; val h = slips.filter { it.harbor && it.pads.isNotEmpty() }
        return when { !open -> "Once you have a ship that flies, your towns will want some too."; v.tier < 2 -> "Build a starship at a Star Harbor: the Longthread. After that, your cities will know how to build their own."
            all.none { !it.hired } -> (h.firstOrNull()?.let { s -> "The yard at ${s.name} is building its first ship: ${g.towns.article(fancies(s).title.lowercase())}, ready in ${max(1, kotlin.math.ceil((LAID - s.work) / (1f + (s.level - 4) * 0.2f)).toInt()).let { if (it == 1) "a day" else "$it days" }}." } ?: slips.maxByOrNull { it.level }?.let { "${it.name}: ${lacks(it)}" } ?: "A town lays out a Landing Pad once it's a Town, and builds ships once it's a City.")
            all.any { it.kind == ShipKind.HAULER && !it.hired } && worlds().size < 2 -> "You have a hauler, and nowhere for it to go. Send people to live on another world."
            else -> "${all.count { !it.hired }} ${if (all.count { !it.hired } == 1) "ship" else "ships"}, ${worlds().size} ${if (worlds().size == 1) "world" else "worlds"}, ${g.stat("supply_runs")} supply runs so far." } }

    // ------------------------------------------------------------------ kept
    private fun goods(o: DataOutputStream, l: List<Pair<Int, Int>>) { o.writeInt(l.size); for ((i, n) in l) { o.writeInt(i); o.writeInt(n) } }
    private fun goods(i: DataInputStream) = (0 until i.readInt()).map { i.readInt() to i.readInt() }
    fun write(o: DataOutputStream) {
        o.writeInt(2); o.writeInt(next); o.writeInt(last); val sl = slips.toList(); o.writeInt(sl.size)
        for (s in sl) { o.writeLong(s.world); o.writeLong(s.key); o.writeUTF(s.name); o.writeInt(s.level); o.writeBoolean(s.harbor); o.writeFloat(s.work); o.writeInt(s.order); o.writeFloat(s.ready); val p = s.pads; o.writeInt(p.size); for (q in p) for (v in q) o.writeFloat(v) }
        val l = all.toList(); o.writeInt(l.size); for (q in l) { o.writeInt(q.id); o.writeInt(q.kind.ordinal); o.writeUTF(q.name); o.writeLong(q.world); o.writeLong(q.port); o.writeInt(q.state); o.writeFloat(q.since); o.writeFloat(q.until); o.writeLong(q.to); goods(o, q.goods); o.writeInt(q.trips); o.writeBoolean(q.hired); o.writeBoolean(q.asked); o.writeLong(q.sent); o.writeBoolean(q.late); o.writeInt(q.souls) }
        val a = asks.toList(); o.writeInt(a.size); for (q in a) { o.writeLong(q.world); goods(o, q.goods) }; val c = crates.keys.toList(); o.writeInt(c.size); for (w in c) { o.writeLong(w); goods(o, waiting(w)) }
        val f = finds.toList(); o.writeInt(f.size); for (w in f) { o.writeLong(w); o.writeUTF(by[w] ?: "") }
        o.writeInt(l.size); for (q in l) { o.writeInt(q.id); o.writeInt(q.job); o.writeLong(q.aim); o.writeInt(q.aimJob); o.writeBoolean(q.fixed); o.writeUTF(q.foe); o.writeUTF(q.word); o.writeFloat(q.mend) }
    }
    fun read(i: DataInputStream) {
        val v = i.readInt(); next = i.readInt(); last = i.readInt(); slips.clear(); all.clear(); asks.clear(); crates.clear(); finds.clear(); by.clear()
        repeat(i.readInt()) { val s = Slip(i.readLong(), i.readLong(), i.readUTF()); s.level = i.readInt(); s.harbor = i.readBoolean(); s.work = i.readFloat(); s.order = i.readInt().coerceIn(-1, ShipKind.entries.size - 1); s.ready = i.readFloat(); s.pads = (0 until i.readInt()).map { floatArrayOf(i.readFloat(), i.readFloat(), i.readFloat()) }; slips += s }
        repeat(i.readInt()) { val q = Skyship(i.readInt(), ShipKind.entries[i.readInt().coerceIn(0, ShipKind.entries.size - 1)], i.readUTF(), i.readLong(), i.readLong()); q.state = i.readInt(); q.since = i.readFloat(); q.until = i.readFloat(); q.to = i.readLong(); q.goods = goods(i); q.trips = i.readInt(); q.hired = i.readBoolean(); q.asked = i.readBoolean(); q.sent = i.readLong(); q.late = i.readBoolean(); q.souls = i.readInt(); all += q }
        repeat(i.readInt()) { asks += Ask(i.readLong(), goods(i)) }; repeat(i.readInt()) { val w = i.readLong(); val m = LinkedHashMap<Int, Int>(); for ((a, n) in goods(i)) m[a] = n; crates[w] = m }
        repeat(i.readInt()) { val w = i.readLong(); val n = i.readUTF(); finds += w; if (n.isNotEmpty()) by[w] = n }
        if (v >= 2) repeat(i.readInt()) { val k = i.readInt(); val j = i.readInt(); val a = i.readLong(); val b = i.readInt(); val c = i.readBoolean(); val d = i.readUTF(); val e = i.readUTF(); val m = i.readFloat(); all.firstOrNull { it.id == k }?.let { it.job = j; it.aim = a; it.aimJob = b; it.fixed = c; it.foe = d; it.word = e; it.mend = m } }
    }
}
