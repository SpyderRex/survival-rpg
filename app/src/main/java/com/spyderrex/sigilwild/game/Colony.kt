package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Art
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Stance
import com.spyderrex.sigilwild.engine.WorldKind
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** People of yours on another world: a colony, or a trading post in somebody else's city. It grows whether you're looking or not, and it's really there when you go. */
class Colony(val id: Int, val world: Long, var name: String, val post: Boolean, val since: Int) {
    /** The day they get there (0: they have), how far along it is (1 to 5), how many days it's been at that, and how many live there. */
    var due = 0; var stage = 1; var grown = 0f; var folk = 2f
    /** How they're feeling about it (0 to 100); what you've asked them to put first; and how long till they've put something right. */
    var heart = 60f; var aim = 0; var hurt = -1
    /** Which of the things they could use next have been sent (bits), when they last wrote, and what they've sent home, in silver. */
    var sent = 0; var wrote = 0; var total = 0
    /** Has it been set down on the ground, house by house? That happens the first time you come. And how many have joined since you last looked. */
    var real = false; var extra = 0f
    var lead: Npc? = null; val first = CopyOnWriteArrayList<Npc>()
    val pop get() = folk.toInt()
    val form get() = (if (post) POSTS else FORMS)[stage]
    companion object {
        val FORMS = listOf("", "a landing camp", "an outpost", "a settlement", "a colony town", "a city")
        val POSTS = listOf("", "a stall under a sail", "a trading post", "an exchange", "a free port", "a great market")
        val AIMS = listOf("Growing", "Working", "Standing guard")
        val AIM_SAYS = listOf("They look after their own first: more people, sooner.", "They dig, make and pack: half as much again, every day.", "They watch the sky: black ships think twice, and storms do less.")
        const val GROW = 0; const val WORK = 1; const val GUARD = 2
    }
}

/** People on a ship, on their way to join a town of yours on another world. `at`: when they're down, in days. */
class Wave(val world: Long, val at: Float, val folk: List<Npc>)

/**
 * Settlers, and where they've settled. Take people aboard your ship and set them down wherever you like, or send a colony ship from
 * home; pick somebody to speak for them; and then read their letters.
 */
class Colonies(private val g: Game) {
    val list = CopyOnWriteArrayList<Colony>()
    /** Settlers aboard your ship, on their way to somewhere. */
    val aboard = CopyOnWriteArrayList<Npc>()
    /** Ships on their way with more people. */
    val waves = CopyOnWriteArrayList<Wave>()
    /** Who'd come from home if you sent word (kept from when you left it), and who has since gone: home finds out when you're back. */
    private val pool = CopyOnWriteArrayList<Npc>(); private val gone = CopyOnWriteArrayList<String>()
    private val letters = java.util.ArrayDeque<Dialog>()
    fun news(): Dialog? = letters.poll()
    private val r get() = g.rnd
    private var next = 1; private var last = -1
    private val ok = "Good" to { z: Game -> z.dialog = null }

    fun planet(c: Colony) = Cosmos.planet(g.homeSeed, c.world)
    fun at(world: Long) = list.firstOrNull { it.world == world }
    val open get() = g.frontier.open
    val room get() = intArrayOf(0, 4, 8, 14, 24)[g.voyage.tier.coerceIn(0, 4)]
    private fun star(w: Long) = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(w), Cosmos.sxOf(w), Cosmos.syOf(w))

    // ------------------------------------------------------------------ what a place is like, and what comes of it
    /** What living there is like: under 1 it's hard going. */
    fun ease(p: Planet) = (if (!p.breathable) 0.65f else 1f) * (if (p.heat >= 2 || p.heat <= -2) 0.8f else 1f) * (when (p.kind) { WorldKind.FUNGAL, WorldKind.OCEAN, WorldKind.ISLES -> 1.2f; WorldKind.CLOCKWORK, WorldKind.CRYSTAL -> 1.05f; else -> 1f })
    fun easeSays(p: Planet) = ease(p).let { if (it < 0.6f) "very hard living" else if (it < 0.85f) "hard living" else if (it < 1.1f) "good enough ground" else "easy living" }
    private val need = intArrayOf(0, 6, 12, 24, 44); private val most = intArrayOf(0, 10, 20, 38, 70, 140); private val wait = intArrayOf(0, 4, 8, 13, 20)
    fun needs(c: Colony) = if (c.post) (need[c.stage.coerceAtMost(4)] + 1) / 2 else need[c.stage.coerceAtMost(4)]
    /** What would get them to the next stage sooner, if you've got it to spare. */
    fun wants(c: Colony): List<Pair<Int, Int>> = when (c.stage) { 1 -> listOf(B.PLANKS to 24, B.TORCH to 8, I.BREAD to 6); 2 -> listOf(B.GLASS to 10, I.IRON to 10, I.HEAL_DRAUGHT to 2); 3 -> listOf(I.STEEL to 8, I.BRASS_INGOT to 4, I.CLOTH to 8); 4 -> listOf(I.CIRCUIT to 3, I.AETHER to 8, I.STAR_METAL to 6); else -> emptyList() }
    fun has(c: Colony, k: Int) = c.sent and (1 shl k) != 0
    fun daily(c: Colony): List<Pair<Int, Int>> {
        if (c.due > 0 || c.hurt >= g.day || c.folk < 1f) return emptyList(); val p = planet(c) ?: return emptyList(); val out = LinkedHashMap<Int, Int>()
        val m = min(6f, 0.25f + c.folk / 11f) * (if (c.aim == Colony.WORK) 1.5f else 1f) * (0.55f + c.heart / 150f) * (if (c.lead?.trade == Trade.SMITH || c.lead?.trade == Trade.HUNTER) 1.2f else 1f)
        if (c.post) { out[I.SILVER] = ((6f + c.folk * 2.2f + c.stage * 5f) * (0.6f + c.heart / 150f) * (if (c.aim == Colony.WORK) 1.4f else 1f)).toInt(); g.frontier.lodeOf(p.kind).last().let { (id, n) -> val k = (n * m * 0.5f).toInt(); if (k > 0) out[id] = k } }
        else for ((id, n) in g.frontier.lodeOf(p.kind)) { val k = (n * m * 0.8f).toInt(); if (k > 0) out[id] = k }
        if (c.real && !c.post) out.merge(I.SILVER, 4 * c.stage + (c.folk / 3f).toInt(), Int::plus); return out.entries.map { it.key to it.value }
    }
    fun income(): List<Pair<Int, Int>> { val m = LinkedHashMap<Int, Int>(); for (c in list) for ((i, n) in daily(c)) m.merge(i, n, Int::plus); return m.entries.sortedByDescending { it.value }.map { it.key to it.value } }
    /** How many worlds have a proper place of yours on them, whether you're there, or have ever been back, or not. */
    fun settled(): Int { val s = HashSet<Long>(); for (c in list) if (c.due == 0 && c.pop >= 5 && (c.stage >= 2 || c.post)) s += c.world; for (n in g.worlds.notes.values) if (n.id != 0L && n.level >= 1 && n.pop >= 5 && !Cosmos.isDeck(n.id)) s += n.id; if (g.worlds.away && g.hasHome && !g.space.active && !Cosmos.isDeck(g.worlds.id) && Settlement.level(g) >= 1 && g.pop() >= 5) s += g.worlds.id; return s.size }
    /** What's next, toward the first of them: it knows what you've done already. */
    fun toward(): Guide.Step {
        fun s(t: String, b: String? = null, k: Int = Guide.NONE) = Guide.Step(t, b, k)
        if (!open) return s("You need a ship that flies first. Your people will build one at a Star Harbor.")
        val c = list.filter { it.due == 0 }.maxByOrNull { it.folk }
        if (c == null) return if (list.isNotEmpty()) s("${list[0].pop} people are on the way to ${planet(list[0])?.name}. They'll write when they're down.") else s("Take a Hearthstone in your ship and place it on another world, or choose Send people on the Colonies page of the Journal.")
        val p = planet(c)?.name ?: "another world"; val more = waves.filter { it.world == c.world }.sumOf { it.folk.size }
        if (more > 0) return s("$more people are on their way to ${c.name}, on $p. They'll build when they get there.")
        if (c.pop < 5) return s("${c.name}, on $p, has ${if (c.pop < 1) "a Hearth and nobody living there" else if (c.pop == 1) "one person" else "${c.pop} people"}. Send ${5 - c.pop} more: Journal, Colonies, Send more people. (If home has people to spare, they'll go by themselves in a day or two.)")
        return s("${c.name}, on $p, has ${c.pop} people, and they're putting their first roofs up. It'll be done within a few days.")
    }
    fun people() = list.filter { it.due == 0 }.sumOf { it.pop }

    // ------------------------------------------------------------------ taking people aboard
    /** What the ship's own menu has to say about settlers. */
    fun aboardShip(): List<Pair<String, (Game) -> Unit>> {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); if (!open && g.voyage.tier < 1) return o; val here = g.worlds.planet; val deck = Cosmos.isDeck(g.worlds.id)
        if (g.hasHome && !deck && aboard.size < room) { val spare = g.towns.settlers(99).size; if (spare > 0) o += "Take settlers aboard (${aboard.size} of $room)" to { q: Game -> q.colonies.board() } else if (aboard.isEmpty() && g.pop() > 0) o += "(Settlers: ${g.townName()} needs a few more people first)" to { q: Game -> q.dialog = null; q.say("A town won't be left with fewer than two people in it. Give it time, and more roofs.") } }
        if (aboard.isNotEmpty() && !deck) {
            if (g.hasHome) o += "Let the settlers off here (${aboard.size})" to { q: Game -> q.dialog = null; q.colonies.off() }
            else if (here != null) o += "Found a settlement here (${aboard.size} settlers)" to { q: Game -> q.colonies.drop(here) } }
        return o
    }
    private fun board() {
        val spare = g.towns.settlers(99).size; val free = room - aboard.size; val o = ArrayList<Pair<String, (Game) -> Unit>>()
        for (k in listOf(2, 4, 6, 10, 16)) if (k <= spare && k <= free) o += "$k people" to { q: Game -> q.colonies.take(k); q.voyage.shipDialog() }
        if (o.isEmpty() && spare > 0 && free > 0) { val k = min(spare, free); o += "$k ${if (k == 1) "person" else "people"}" to { q: Game -> q.colonies.take(k); q.voyage.shipDialog() } }
        o += "Nobody, yet" to { q: Game -> q.voyage.shipDialog() }
        g.dialog = Dialog("Who'd like to go?", "Rather a lot of hands go up, and some of them come down again when they've thought about it.\n\n${g.townName()} could spare $spare. There's room aboard for $free more.\n\n(Fly to any world, and you can send them down from space, or land first and look for a good spot. They'll build a colony. Where somebody already lives, they could open a trading post instead.)", o, 0xFF9AE8B0)
    }
    /** Off the streets and into the ship. */
    fun take(k: Int): Int {
        val l = g.towns.settlers(min(k, room - aboard.size)); synchronized(g.saveLock) { g.npcs.removeAll(l.toSet()); g.mobs.removeAll { m -> m.npc in l }; for (n in l) { n.home = 0L; n.abroad = false }; aboard.addAll(l) }
        if (l.isNotEmpty()) { g.sound(Sfx.DOOR); g.say("${l.joinToString(", ") { it.first }} ${if (l.size == 1) "comes" else "come"} aboard, with rather more luggage than they said."); g.tip("settlers", "Settlers are aboard. Lift off, fly up to a world, and tap Send settlers down. Or land first, and choose Found a settlement here from the ship. The Colonies page in the Journal shows every world they could go to."); g.saveRequested = true }
        return l.size
    }
    private fun off() { val l = aboard.toList(); aboard.clear(); for (n in l) { n.hutBuilt = true; n.home = 0L; g.npcs.add(n) }; g.say("The settlers climb down, and decide that ${g.townName()} will do very nicely."); g.saveRequested = true }

    // ------------------------------------------------------------------ setting them down
    /** Why nobody can go there, or null. */
    fun why(p: Planet): String? = when { p.isHome -> "That's home."; Cosmos.isDeck(p.id) -> "That's a station."; g.peoples.shut(p) -> "${p.name}'s people don't want company: ${g.peoples.word(p)}."; else -> null }
    /** The world you could send them down to from where you are, out in space. */
    fun below(): Planet? = if (aboard.isEmpty() || !g.space.active || g.space.foes.isNotEmpty()) null else g.space.near?.planet?.takeIf { !it.isHome && !Cosmos.isDeck(it.id) }
    fun drop(p: Planet) {
        why(p)?.let { w -> g.dialog = Dialog(p.name, w, listOf("Somewhere else, then" to { q: Game -> q.dialog = null })); return }
        val c = at(p.id); if (c != null || (g.worlds.notes[p.id]?.level ?: -1) >= 0) { val nm = c?.name ?: g.worlds.notes[p.id]!!.colony; g.dialog = Dialog(nm, "You have people on ${p.name} already. ${aboard.size} more would be very welcome.", listOf("Down you go, then" to { q: Game -> q.dialog = null; q.colonies.join(p) }, "Not here" to { q: Game -> q.dialog = null }), 0xFF9AE8B0); return }
        kind(p, aboard.toList(), 0)
    }
    /** More hands, for somewhere that's already there. */
    private fun join(p: Planet) { val c = record(p); val l = aboard.toList(); aboard.clear(); c.first.addAll(l); c.folk += l.size; c.heart = min(100f, c.heart + 6f); lander(); g.say("${l.size} more for ${c.name}."); g.sound(Sfx.THRUST, pitch = 1.3f); g.saveRequested = true }
    private fun record(p: Planet): Colony = at(p.id) ?: Colony(next++, p.id, g.worlds.notes[p.id]?.colony?.ifEmpty { null } ?: p.name, false, g.worlds.notes[p.id]?.firstDay ?: g.day).also { it.real = true; it.folk = (g.worlds.notes[p.id]?.pop ?: 0).toFloat(); it.stage = level(g.worlds.notes[p.id]?.level ?: 0); it.wrote = g.day; list.add(it) }
    private fun level(l: Int) = when { l <= 0 -> 1; l == 1 -> 2; l == 2 -> 3; l in 3..4 -> 4; else -> 5 }

    /** A colony of their own, or a corner of somebody else's city? `trip` 0: they're here already. */
    private fun kind(p: Planet, who: List<Npc>, trip: Int) {
        val s = p.soc; if (s == null) { leader(p, who, false, trip); return }
        g.dialog = Dialog("Settling on ${p.name}", "Somebody lives here already: ${s.name}, of the ${s.race.folk}. ${if (s.stance == Stance.SHY) "They'd be polite about it. They'd be a little nervous." else "They'd be interested to see what you'd do."}\n\nA colony has land of its own, and digs and grows and makes things. A trading post is smaller, sits among them, and earns silver and goodwill.",
            listOf("A colony, a good way off" to { _: Game -> leader(p, who, false, trip) }, "A trading post, in ${s.city}" to { _: Game -> leader(p, who, true, trip) }, "Not here" to { q: Game -> q.dialog = null }), 0xFF9AE8B0)
    }
    /** Somebody has to answer the letters. */
    private fun leader(p: Planet, who: List<Npc>, post: Boolean, trip: Int) {
        val mine = if (g.space.active || !g.worlds.away || g.worlds.id == p.id) g.npcs.filter { it.following && !g.love.isDear(it) && it.name != "Ixa" && !it.small && it.race == null && g.army.of(it) == null } else emptyList()
        val o = ArrayList<Pair<String, (Game) -> Unit>>()
        for (n in mine.take(3)) o += "${n.first}, who's here with you (${n.trade.title.lowercase()}: ${gift(n.trade)})" to { _: Game -> found(p, who, n, post, trip) }
        for (n in who.distinctBy { it.trade }.take(4)) o += "${n.name} (${n.trade.title.lowercase()}: ${gift(n.trade)})" to { _: Game -> found(p, who, n, post, trip) }
        o += "Let me think about it" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("Who speaks for them?", "Somebody has to decide where the well goes, and write to you about it afterward.\n\n${p.name} is ${g.towns.article(p.kind.title.lowercase())}, rich in ${g.frontier.rich(p)}: ${easeSays(p)}.", o, 0xFF9AE8B0)
    }
    fun gift(t: Trade) = when (t) { Trade.FORAGER -> "more people, sooner"; Trade.COOK -> "keeps spirits up"; Trade.GUARD -> "keeps them safe"; Trade.MASON -> "builds faster"; Trade.MYSTIC -> "good with neighbors"; Trade.SMITH, Trade.HUNTER -> "brings in more" }
    private val names1 = listOf("Far", "New", "High", "Second", "Long", "Bright", "Quiet", "Star", "Wander", "Hope", "Lantern", "Thistle"); private val names2 = listOf("water", "hearth", "landing", "reach", "field", "haven", "rest", "light", "morrow", "acre", "well", "say")
    private fun call(p: Planet, post: Boolean): String { val used = list.map { it.name }; repeat(30) { val n = if (post && r.nextInt(3) == 0) "The " + listOf("Lucky Scale", "Honest Weight", "Two Moons", "Long Counter", "Blue Awning", "Open Door", "Last Biscuit").random(r) else names1.random(r) + names2.random(r); if (n !in used) return n }; return "New ${p.name}" }
    private fun found(p: Planet, who: List<Npc>, lead: Npc, post: Boolean, trip: Int) {
        if (trip > 0) { if (!g.frontier.pay(bill(p, who.size))) { g.dialog = null; g.say("There isn't enough left to send them with."); return }; g.stats["settle_kit"] = 1 }
        val c = Colony(next++, p.id, call(p, post), post, g.day); c.due = if (trip > 0) g.day + trip else 0; c.lead = lead; c.wrote = g.day; c.heart = if (g.stat("settle_kit") > 0) 70f else 58f; g.stats["settle_kit"] = 0
        synchronized(g.saveLock) { aboard.removeAll(who.toSet()); if (trip > 0) { g.npcs.removeAll(who.toSet()); g.mobs.removeAll { m -> m.npc in who } }; for (n in who) { n.home = 0L; n.abroad = false }; c.first.addAll(who); if (lead !in who) { lead.following = false; lead.wait = false; lead.abroad = false; lead.home = 0L; g.npcs.remove(lead); g.mobs.removeAll { it.npc === lead }; c.first.add(0, lead) }; c.folk = c.first.size.toFloat(); list.add(c) }
        if (trip > 0) g.ships.carry(g.worlds.id, p.id, c.due.toFloat(), c.pop)
        g.bump("colonies"); g.gainXp(60); g.sound(Sfx.FANFARE); g.kin.tell(if (post) "${lead.name} has gone to open a trading post on ${p.name}." else "${c.pop} settlers have gone to ${p.name}, with ${lead.name} to speak for them."); g.saveRequested = true
        if (trip == 0 && !g.space.active && g.worlds.id == p.id && !g.hasHome) { g.dialog = null; if (raise(c, p)) { g.tip("colony", TIP); return } }
        if (trip == 0) lander()
        g.dialog = Dialog(c.name, (if (trip > 0) "The colony ship goes up at noon, so that everyone can wave. ${lead.first} is the last aboard, and comes back twice for things.\n\nThey'll be there in ${if (trip == 1) "a day" else "$trip days"}." else if (post) "The lander goes down with an awning strapped to its side.\n\n\"We've arrived,\" says ${lead.first}, on the radio, some time later. \"We've put up the counter. Somebody's bought the counter.\" A pause. \"We're putting up another counter.\"" else "The lander gets smaller, and smaller, and then it's a spark, and then it's down.\n\n\"${p.name},\" says ${lead.first}, on the radio, after a very long minute. \"It's ${sight(p)}. We're going to put the kettle on.\"") +
            "\n\n(They'll build while you're gone, and send what they make to the Yard. Come and see it: it'll really be there. The Colonies page in the Journal has the rest.)", listOf((if (trip > 0) "Fair winds" else "Good luck, ${lead.first}") to { q: Game -> q.dialog = null }), 0xFF9AE8B0)
    }
    private val TIP = "A colony grows by itself, wherever you are, and sends what it makes to the Yard each day. Look at Journal, Colonies, to see how they are, send them what they could use, or ask them to put something first. Visit whenever you like."
    private fun sight(p: Planet) = when (p.kind) { WorldKind.DUST -> "gray. It's all gray. It's sort of lovely"; WorldKind.EMBER -> "a bit warm"; WorldKind.CRYSTAL -> "singing. Can you hear that"; WorldKind.FUNGAL -> "all mushroom"; WorldKind.ICE -> "cold enough to break a spoon"; WorldKind.OCEAN -> "wet"; WorldKind.ISLES -> "mostly edges"; WorldKind.CLOCKWORK -> "ticking"; WorldKind.AXIOM -> "extremely neat"; WorldKind.WATCHER -> "looking at us"; else -> "ours" }
    /** A spark going down. */
    private fun lander() { val s = g.space; if (!s.active) return; val b = s.near ?: return; val dx = b.x - s.x; val dy = b.y - s.y; val dz = b.z - s.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f); for (k in 0 until 46) { val v = 16f + k * 0.8f; s.dust.add(Particle(s.x + dx / l * 5f, s.y + dy / l * 5f - 1.2f, s.z + dz / l * 5f, dx / l * v, dy / l * v, dz / l * v, 1.4f + k * 0.03f, if (k % 3 == 0) 0xFFFFF4C0.toInt() else 0xFFFFA850.toInt(), 0.3f, 0f, true)) }; g.sound(Sfx.THRUST, pitch = 1.3f) }

    // ------------------------------------------------------------------ colony ships, from home
    /** How many days it would take from here. */
    fun trip(p: Planet): Int { val a = star(g.worlds.id); val b = star(p.id) ?: return 9; if (a == null || a.key == b.key) return 1; if (a.galaxy != b.galaxy) return 8; val d = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y)) * (if (g.peoples.knows(Art.FOLDSAIL)) 0.6f else 1f); return max(1, 1 + ceil(d / 2.2f).toInt() - (if (g.frontier.fleet[0] > 0) 1 else 0)) }
    fun bill(p: Planet, k: Int): List<Pair<Int, Int>> = listOf(B.PLANKS to 12 + k * 2, I.BREAD to k, I.STARFUEL to trip(p) + 1)
    /** Worlds you know of, or could, nearest first. */
    fun worlds(): List<Planet> {
        val out = LinkedHashMap<Long, Planet>(); val here = star(g.worlds.id); fun put(p: Planet) { if (!p.isHome && !Cosmos.isDeck(p.id) && p.kind != WorldKind.ORBIT && at(p.id) == null && (g.worlds.notes[p.id]?.level ?: -1) < 0) out[p.id] = p }
        for (w in g.ships.finds) Cosmos.planet(g.homeSeed, w)?.let { put(it) }; for (p in Cosmos.system(g.homeSeed, 0, 0, 0)?.planets ?: emptyList()) put(p); if (g.space.active) for (p in g.space.sys.planets) put(p)
        if (g.voyage.tier >= 2) { here?.planets?.forEach { put(it) }; for (k in g.stats.keys) if (k.startsWith("sys_")) k.substring(4).toLongOrNull()?.let { star(it)?.planets?.forEach { p -> put(p) } }; for (n in g.worlds.notes.keys) Cosmos.planet(g.homeSeed, n)?.let { put(it) } }
        return out.values.sortedBy { (if (it.id in g.ships.finds) 1 else trip(it)) * 10 - ease(it) * 6 + (if (why(it) != null) 1000 else 0) }
    }
    /** What stops a ship leaving from here, or null. */
    fun grounded(): String? = when { !open -> "You need a ship that flies before anybody else can follow you."; g.space.active -> "Colony ships leave from a town. Take settlers aboard your own ship instead: the ship's menu, when you're landed at one of yours."; !g.hasHome -> "Colony ships leave from a town. Go to one of yours."; g.towns.settlers(99).size < 2 -> "${g.townName()} can't spare anybody yet. It needs a few more people than it has."; else -> null }
    fun send(p: Planet) {
        grounded()?.let { g.say(it); return }; why(p)?.let { g.say(it); return }
        val spare = g.towns.settlers(99).size; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val t = trip(p)
        for (k in listOf(2, 4, 8, 14)) { if (k > spare) break; val b = bill(p, k); val can = g.frontier.can(b); o += (if (can) "" else "✗ ") + "$k settlers: ${g.frontier.list(b)}" to { q: Game -> if (!q.frontier.can(b)) q.say("There isn't enough to send them with. Star Fuel is brewed at a workbench; Planks and Dark Bread they'll need for the first week.") else kind(p, q.towns.settlers(k), t) } }
        o += "Not now" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("A ship for ${p.name}", "${p.kind.title}, rich in ${g.frontier.rich(p)}: ${easeSays(p)}. ${p.kind.blurb}\n\nIt's ${if (t == 1) "a day" else "$t days"} away. ${g.townName()} could spare $spare.", o, 0xFF9AE8B0)
    }
    // ------------------------------------------------------------------ more people, for somewhere that's already yours
    private val now get() = g.day + g.time
    /** How long a ship takes, in days: a few hours, under the same star. */
    fun hop(p: Planet) = trip(p).let { if (it <= 1) 0.2f else it - 0.5f }
    fun hopSays(p: Planet) = hop(p).let { if (it < 0.5f) "a few hours" else if (it < 1.6f) "about a day" else "about ${(it + 0.5f).toInt()} days" }
    private fun willing(): Int = if (!g.worlds.away && g.space.active) 0 else spare(0L)
    /** How many people a world of yours could spare for somewhere new. */
    fun spare(w: Long): Int = if (w == g.worlds.id) (if (g.hasHome) g.towns.settlers(99).size else 0) else if (w == 0L) (if (g.stat("pool") > 0) pool.size else max(0, (g.worlds.notes[0L]?.pop ?: 0) / 2 - 1).coerceAtMost(14)) else at(w)?.let { if (it.stage >= 4) (it.folk / 3f).toInt() else 0 } ?: 0
    /** So many people, out of wherever they live now. */
    private fun gather(w: Long, k: Int): List<Npc> {
        val l: List<Npc> = if (w == g.worlds.id) g.towns.settlers(k).also { l -> synchronized(g.saveLock) { g.npcs.removeAll(l.toSet()); g.mobs.removeAll { m -> m.npc in l } } }
            else if (w == 0L && g.stat("pool") > 0) pool.take(k).also { l -> pool.removeAll(l.toSet()); gone += l.map { it.name } }
            else (0 until k).map { Npcs.make(r).also { n -> n.recruited = true; n.wantN = 0 } }.also { if (w == 0L) { g.worlds.notes[0L]?.let { n -> n.pop = max(1, n.pop - k) }; g.stats["owed_home"] = g.stat("owed_home") + k } else at(w)?.let { c -> c.folk = max(1f, c.folk - k); g.worlds.notes[w]?.let { n -> n.pop = max(1, n.pop - k) } } }
        for (n in l) { n.home = 0L; n.abroad = false; n.following = false; n.hutBuilt = true }; return l
    }
    /** An ark goes, without you: `days` out, with so many people from one of your worlds. */
    fun sail(p: Planet, k: Int, from: Long, days: Float, captain: String): Colony? {
        if (why(p) != null || at(p.id) != null || (g.worlds.notes[p.id]?.level ?: -1) >= 0) return null; val who = gather(from, k); if (who.isEmpty()) return null
        val c = Colony(next++, p.id, call(p, false), false, g.day); c.due = max(g.day + 1, ceil(now + days).toInt()); c.lead = who[0]; c.wrote = g.day; c.heart = 64f; synchronized(g.saveLock) { c.first.addAll(who); c.folk = who.size.toFloat(); list.add(c) }
        g.bump("colonies"); g.bump("colonies_self"); g.gainXp(60); g.kin.tell("${who.size} people have gone to ${p.name} with Captain ${captain.substringBefore(' ')}, to start a town of their own. ${who[0].name} speaks for them."); g.tip("colony", TIP); return c
    }
    /** What stops people being sent there from home, or null. */
    fun cant(c: Colony): String? = when { !open -> "You need a ship that flies before anybody else can follow you."; c.due > 0 -> "They aren't down yet."; g.space.active -> "Send word from the ground: from home, or from the town itself."; g.worlds.away && g.worlds.id != c.world -> "Send word from home, or from the town itself."; willing() < 1 -> if (g.worlds.away) "Nobody else at home is free to come just now." else "${if (g.hasHome) g.townName() else "Home"} can't spare anybody yet. It needs a few more people than it has."; else -> null }
    /** Send for people from home (if you're there), or send people out (if you're at home). */
    fun more(c: Colony) {
        cant(c)?.let { g.dialog = Dialog(c.name, it, listOf(ok), 0xFF9AE8B0); return }; val p = planet(c) ?: return; val free = willing(); val there = g.worlds.away; val o = ArrayList<Pair<String, (Game) -> Unit>>()
        for (k in listOf(2, 4, 8, 14).filter { it <= free }.ifEmpty { listOf(1) }) { val b = fare(p, k); o += (if (g.frontier.can(b)) "" else "✗ ") + "$k ${if (k == 1) "person" else "people"}: ${g.frontier.list(b)}" to { q: Game -> if (!q.frontier.can(b)) q.say("There isn't enough to send them with. Star Fuel is brewed at a workbench.") else { q.frontier.pay(b); go(c, p, k) } } }
        o += "Not now" to { q: Game -> q.dialog = null }
        g.dialog = Dialog(if (there) "Send for people from home" else "People for ${c.name}", (if (there) "You put the word out on the ship's radio. There's a pause, and then the sound of a great many people all trying to stand near one microphone.\n\n$free at home would come." else "${g.townName()} could spare $free.") + " It's ${hopSays(p)} to ${p.name}.\n\n(They come to live in ${c.name} for good. They'll build, farm and dig there like people do at home. Supplies can come out of the Yard.)", o, 0xFF9AE8B0)
    }
    /** The first Hearth of yours on another world: who's going to live here? */
    fun kindled() {
        g.bump("far_hearths")
        val p = g.worlds.planet ?: return; if (!open || Cosmos.isDeck(p.id)) return; g.worlds.noteDown(); val c = record(p); val s = p.soc; val o = ArrayList<Pair<String, (Game) -> Unit>>()
        if (aboard.isNotEmpty()) o += "Let the settlers off here (${aboard.size})" to { q: Game -> q.dialog = null; q.colonies.off() }
        if (cant(c) == null) o += "Send for people from home" to { q: Game -> q.colonies.more(c) }
        o += "I'll bring them myself" to { q: Game -> q.dialog = null; q.say("At home, open your ship's menu and choose Take settlers aboard. Then land here, and let them off.") }
        g.dialog = Dialog("A fire on ${p.name}", "It catches on the first try, and burns a color you haven't got a word for.\n\nYou stand there a bit. Then it comes to you that this is a town, and that it has one person in it.${if (s != null) "\n\n(${s.name} live on this world too. ${if (g.peoples.shut(p)) "They don't want company, so build with care." else "Be a good neighbor, and they'll be good ones back."})" else ""}\n\nThey'd build in ${g.towns.style.title.lowercase()}, out of what's here; anything else can be sent for.\n\nWho's going to live here?", o, 0xFFFF9A40)
    }
    fun fare(p: Planet, k: Int): List<Pair<Int, Int>> = listOf(I.STARFUEL to trip(p), I.BREAD to (k + 1) / 2)
    private fun go(c: Colony, p: Planet, k: Int) {
        val l = gather(0L, k); if (l.isEmpty()) { g.dialog = null; return }; val w = Wave(p.id, now + hop(p), l); waves += w; g.ships.carry(0L, p.id, w.at, l.size)
        g.bump("waves"); g.sound(Sfx.THRUST, pitch = 1.2f); g.gainXp(15); g.saveRequested = true
        g.dialog = Dialog("On their way", (if (g.worlds.away) "\"${l[0].first} speaking,\" says the radio. \"We've locked the door, and gone back, and unlocked it, and got the cat, and locked it again. We're coming.\"" else "${l.joinToString(", ") { it.first }}. They go up on the noon ship, waving out of the wrong window.") + "\n\nThey'll be in ${c.name} in ${hopSays(p)}.", listOf("Safe journey" to { q: Game -> q.dialog = null }), 0xFF9AE8B0)
    }
    /** Ships come down when they come down, whether you're there or not. */
    private fun down() {
        for (w in waves) { if (now < w.at) continue; val c = at(w.world); val p = Cosmos.planet(g.homeSeed, w.world); if (c == null || p == null) { waves.remove(w); continue }
            val here = g.worlds.id == w.world && !g.space.active; if (here && !g.meanwhile.on && (g.voyage.landing || g.voyage.lifting || !g.started)) continue; waves.remove(w); val names = if (w.folk.size > 4) "${w.folk.size} people" else if (w.folk.size > 1) "${w.folk.dropLast(1).joinToString(", ") { it.first }} and ${w.folk.last().first}" else w.folk[0].first
            if (here && g.hasHome) { synchronized(g.saveLock) { g.npcs.addAll(w.folk) }; c.folk += w.folk.size; g.sound(Sfx.THRUST, pitch = 0.8f); g.sound(Sfx.CHEER); g.say("A ship from home has come down outside ${c.name}. $names ${if (w.folk.size > 1) "have" else "has"} come to stay.") }
            else { c.first.addAll(w.folk); c.folk += w.folk.size; g.say("$names ${if (w.folk.size > 1) "have" else "has"} reached ${c.name}, on ${p.name}.") }
            c.heart = min(100f, c.heart + 5f); g.kin.tell("$names went to live in ${c.name}, on ${p.name}."); g.bump("waves_down"); g.saveRequested = true }
    }
    /** You're leaving home: remember who'd come if they were asked. */
    fun leavingHome() { pool.clear(); pool.addAll(g.towns.settlers(24)); g.stats["pool"] = 1; gone.clear() }
    /** You're home again: the ones who went have gone. */
    private fun backHome() {
        if (gone.isNotEmpty()) { val s = gone.toMutableList(); fun out(l: MutableList<Npc>) { for (n in l.toList()) if (s.remove(n.name)) { l.remove(n); g.mobs.removeAll { it.npc === n } } }; out(g.npcs); for (t in g.towns.others) { val k = t.npcs.size; out(t.npcs); t.pop = max(0, t.pop - (k - t.npcs.size)) } }
        val owe = g.stat("owed_home"); if (owe > 0) { val l = g.towns.settlers(owe); g.npcs.removeAll(l.toSet()); g.stats["owed_home"] = 0 }; gone.clear(); pool.clear(); g.stats["pool"] = 0
    }

    // ------------------------------------------------------------------ when you go there
    /** You've come to a world: if there are people of yours on it, there's a street. True if it's only just been laid out. */
    fun arrive(): Boolean {
        if (g.worlds.id == 0L) backHome()
        val p = g.worlds.planet ?: return false; val c = at(p.id) ?: return false; if (c.due > 0) return false; val n = g.worlds.here
        if (!c.real) return raise(c, p)
        if (c.extra >= 1f) { n.newcomers = min(30, n.newcomers + c.extra.toInt()); c.extra = 0f }
        if (c.first.isNotEmpty() && g.hasHome) { for (q in c.first) if (g.npcs.none { it === q } && g.towns.others.none { q in it.npcs }) { q.hutBuilt = true; q.home = 0L; q.abroad = false; g.npcs.add(q) }; c.first.clear() }
        return false
    }
    /** They've come down while you were standing here. */
    private fun here() {
        if (open && g.worlds.away && !g.space.active && g.started && g.hasHome && !Cosmos.isDeck(g.worlds.id) && !g.voyage.landing) { val c = at(g.worlds.id) ?: run { g.worlds.noteDown(); record(g.worlds.planet!!) }; if (c.real) c.folk = (g.npcs.count { !it.following } + g.towns.others.sumOf { it.pop }).toFloat() }
        // the goodwill a trading post has earned, before you'd ever met them
        if (g.worlds.away && !g.space.active) at(g.worlds.id)?.let { c -> if (c.post && g.worlds.here.v[Peoples.MET] > 0 && g.stat("fond_${c.id}") == 0) { g.stats["fond_${c.id}"] = 1; g.peoples.feel(g.worlds.planet!!, min(30, 4 + (g.day - c.since) / 2)) } }
        if (!g.worlds.away || g.space.active || g.voyage.landing || g.voyage.lifting || !g.started || g.hasHome || g.dialog != null || g.raiding) return; val c = at(g.worlds.id) ?: return; if (!c.real && c.due == 0) raise(c, g.worlds.planet!!) }
    private fun site(p: Planet): IntArray? {
        val gen = g.world.gen; val ox = floor(g.player.x).toInt(); val oz = floor(g.player.z).toInt(); var best: IntArray? = null; var bs = 1e9f; val foot = !g.voyage.landing && g.started; val far = if (foot) 0.34f else 0.12f; var d = if (foot) 14 else 22
        while (d < 260) { if (bs < d * far + 3f) break
            for (k in 0 until 18) { val a = k * 0.349f + d; val x = ox + (kotlin.math.cos(a) * d).toInt(); val z = oz + (kotlin.math.sin(a) * d).toInt(); val y = gen.height(x, z); if (y !in 6..76 || gen.waterLevel(x, z) > 0) continue
                if (p.sites.any { g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat()) < (it.r + 44f) * (it.r + 44f) } || g.towns.tooNear(x, z) != null || gen.grottos.hill(x, z, 16f)) continue
                var bad = 0f; for (dz in -16..16 step 4) for (dx in -16..16 step 4) { val h = gen.height(x + dx, z + dz); bad += min(5, abs(h - y)) * 0.16f; if (gen.waterLevel(x + dx, z + dz) > 0) bad += 0.5f }
                val s = bad + d * far; if (s < bs) { bs = s; best = intArrayOf(x, y + 1, z) } }
            d += 8 }
        return best
    }
    /** All at once, everything they've done since they came. */
    private fun raise(c: Colony, p: Planet): Boolean {
        val s = site(p) ?: return false; val (x, y, z) = s; val days = (g.day - c.since).coerceIn(2, 40); val want = c.pop
        synchronized(g.saveLock) {
            for (dz in -2..2) for (dx in -2..2) for (dy in 0..3) g.folk.lay(x + dx, y + dy, z + dz, B.AIR); g.folk.lay(x, y, z, B.HEARTH)
            val t = Town(x, y, z); t.style = Style.at(g, x, z); t.name = c.name; t.since = c.since; t.camp = g.campLevels.size; t.effort = 1600; t.stock = Inventory(18); for ((id, n) in listOf(B.PLANKS to 48, B.COBBLE to 48, B.TORCH to 12, I.BREAD to 6)) t.stock.add(id, n)
            for (n in c.first) { n.hutBuilt = true; n.home = 0L; n.abroad = false }; t.npcs += c.first; c.first.clear()
            g.towns.others.add(t); g.marks[t.key] = B.HEARTH; if (!g.hasHome) g.towns.enter(t)
            g.towns.lived(t, days, max(0, want - g.pop())); c.real = true; c.extra = 0f; c.folk = max(1, if (g.hasHome && g.homeX == x && g.homeZ == z) g.pop() else t.pop).toFloat()
        }
        g.stats["colony_seen"] = c.id; g.spawnX = x + 1.5f; g.spawnY = y.toFloat(); g.spawnZ = z + 0.5f; g.saveRequested = true
        if (g.started && g.dist2(x + 0.5f, z + 0.5f, g.player.x, g.player.z) > 26f * 26f) g.guideTo(c.name, x + 0.5f, z + 0.5f)
        return true
    }
    /** The first thing they say to you, when you've come all that way. */
    private fun greet() {
        val id = g.stat("colony_seen"); if (id == 0 || !g.started || g.voyage.landing || g.dialog != null || g.reading != null || !g.player.onGround || !g.atCamp()) return; g.stats["colony_seen"] = 0; val c = list.firstOrNull { it.id == id } ?: return; val p = planet(c) ?: return; val l = c.lead
        val b = g.buildings.count { it.done }; g.sound(Sfx.CHEER); g.gainXp(40)
        g.reading = "${c.name.uppercase()}\n${c.form.replaceFirstChar { it.uppercase() }} on ${p.name}\n\n" + (if (g.day - c.since <= 1) "Everybody stands about for a moment, looking at the place where a town's going to be.\n\nThen somebody hammers in a peg." else "The last time anybody looked, there was nothing here. Now there's a street. It has ${if (b <= 1) "a roof" else "$b roofs"} on it, and smoke, and an argument going on about a goat.") +
            (if (l != null) "\n\n\"You came,\" says ${l.first}, wiping both hands on whatever's nearest. \"We weren't sure you'd... well. We've kept you a cup.\"" else "") + "\n\n(This is a town of yours like any other: you can build here, and store things, and settle in. It carries on when you go.)"
    }

    // ------------------------------------------------------------------ day by day
    private var tick = 1f
    fun step(dt: Float) {
        tick -= dt; if (tick > 0f) return; tick = 0.8f; here(); down(); greet()
        if (last < 0) last = g.day
        if (g.day > last) { val n = min(20, g.day - last); last = g.day; if (open) { mine(); repeat(n) { k -> dawn(g.day - (n - 1 - k)) } } }
    }
    /** A quarter of a day, while the game was shut. */
    fun pass(morning: Boolean) { down(); if (!morning) return; last = g.day; if (open) { mine(); dawn(g.day) } }
    /** Towns you've founded on other worlds with your own hands count too. */
    private fun mine() { for (n in g.worlds.notes.values) if (n.id != 0L && n.level >= 0 && !Cosmos.isDeck(n.id) && at(n.id) == null) Cosmos.planet(g.homeSeed, n.id)?.let { record(it) } }
    private fun dawn(day: Int) {
        for (c in list) { val p = planet(c) ?: continue; val here = g.worlds.id == c.world && !g.space.active; val note = g.worlds.notes[c.world]
            if (c.due > day) continue
            if (c.due > 0) { c.due = 0; c.grown = 0f; g.kin.tell("The settlers have reached ${p.name}. They've called it ${c.name}."); letters += Dialog("Word from ${c.name}", "\"We're down,\" says the letter. \"${p.name} is ${sight(p)}.\"\n\nThere's a drawing of ${if (c.post) "a stall, with a very large sign, and nobody in front of it yet" else "a tent, a kettle, and ${c.pop} people, one of whom has been drawn much taller than the rest and is pointing at it"}.\n\n\"${c.lead?.first ?: "Everyone"} says to say it's all in hand. It isn't. But it's going to be.\"", listOf("Good luck to them" to { z: Game -> z.dialog = null }), 0xFF9AE8B0) }
            if (c.real && note != null) { if (note.level >= 0) { c.stage = max(c.stage, level(note.level)); c.name = note.colony.ifEmpty { c.name } }; if (here) c.folk = (g.npcs.count { !it.following } + g.towns.others.sumOf { it.pop }).toFloat() }
            // what the rest of the game believes about a place keeps up with how it's really getting on
            if (c.real && !here && note != null && note.level >= 0) { note.pop = max(note.pop, c.pop); note.level = max(note.level, when (c.stage) { 1 -> 0; 2 -> 1; 3 -> 2; 4 -> 3; else -> 4 }) }
            if (c.folk < 1f) continue
            if (c.hurt >= day) continue
            for ((id, n) in daily(c)) { g.works.put(id, n); if (id == I.SILVER) c.total += n }
            val up = 0.2f * ease(p) * (0.4f + c.heart / 90f) * (if (c.aim == Colony.GROW) 1.7f else 1f) * (if (c.lead?.trade == Trade.FORAGER) 1.3f else 1f) * (1f + c.stage * 0.9f) * (if (c.post) 0.6f else 1f)
            if (!here) { val m = (if (c.post) most[c.stage] / 2 else most[c.stage]).toFloat(); if (c.folk < m) { c.folk = min(m, c.folk + up); if (c.real) c.extra += up } }
            c.grown += if (c.lead?.trade == Trade.MASON) 1.35f else 1f; c.heart += ((if (c.lead?.trade == Trade.COOK) 68f else 58f) - c.heart) * 0.04f
            if (c.post && day % 4 == 0) g.peoples.feel(p, if (c.lead?.trade == Trade.MYSTIC) 2 else 1)
            if (c.stage < 5 && c.folk >= needs(c) && (c.grown >= wait[c.stage] || c.grown >= 1f && wants(c).indices.all { has(c, it) })) { c.stage++; c.grown = 0f; c.sent = 0; c.heart = min(100f, c.heart + 8f); g.bump("colony_up"); g.gainXp(20 + c.stage * 15); g.kin.tell("${c.name}, on ${p.name}, is ${c.form} now."); if (letters.size < 2) letters += Dialog("${c.name} is ${c.form} now", proud(c, p), listOf("Well done" to { z: Game -> z.dialog = null }), 0xFF9AE8B0) else g.say("${c.name} is ${c.form} now.") }
            if (letters.isEmpty() && day - c.wrote >= 3 && day >= g.stat("colony_quiet") && r.nextFloat() < 0.24f) { c.wrote = day; g.stats["colony_quiet"] = day + 2; write(c, p)?.let { letters += it } }
        }
        shuttles(day); provisions(day)
    }

    // ------------------------------------------------------------------ nobody has to be told
    /** Whether people and supplies go out to your colonies by themselves. */
    var going: Boolean get() = g.stat("no_shuttles") == 0; set(v) { g.stats["no_shuttles"] = if (v) 0 else 1 }
    /** How many people a place of this size has room for, before it has to build. */
    private fun full(c: Colony) = (if (c.post) most[c.stage] / 2 else most[c.stage]) * 0.75f
    /** Every few days, a few people at home make up their minds, and there's a shuttle. */
    private fun shuttles(day: Int) {
        // word gets round at home, while you're off somewhere else
        if (g.worlds.away && g.stat("pool") > 0 && pool.size < 8 && day % 2 == 0) pool.add(Npcs.make(r).also { it.recruited = true; it.wantN = 0 })
        val folks = if (g.worlds.id == 0L) g.towns.people() else g.worlds.notes[0L]?.pop ?: 0; if (!going || !open || waves.size >= 4 || folks < 12) return; val free = willing() / 2; if (free < 2) return
        val c = list.filter { it.due == 0 && it.folk < full(it) && waves.none { w -> w.world == it.world } && day >= g.stat("shuttle_${it.id}") }.minByOrNull { it.folk } ?: return; val p = planet(c) ?: return; if (g.peoples.shut(p)) return
        val k = min(free, if (c.folk < 5f) 5 else 2 + r.nextInt(3)); val need = trip(p); val fast = g.works.yard.count(I.STARFUEL) >= need + 4; if (fast) g.works.yard.remove(I.STARFUEL, need)
        val l = gather(0L, k); if (l.isEmpty()) return; val w = Wave(p.id, now + hop(p) * (if (fast) 1f else 2f), l); waves += w; g.ships.carry(0L, p.id, w.at, l.size)
        g.stats["shuttle_${c.id}"] = day + (if (c.folk < 8f) 2 else 4) + r.nextInt(2); g.bump("shuttles"); val s = "${if (l.size == 1) "${l[0].first} has" else "${l.size} people have"} taken the shuttle to ${c.name}, on ${p.name}, to live there."; g.kin.tell(s); g.say(s)
        g.tip("shuttles", "People at home go out to your colonies by themselves now, a few at a time, whenever a place has room and home can spare them. Supplies go too. You can stop it, or send more yourself, on the Colonies page of the Journal.")
    }
    /** And every few days, a crate of whatever they're short of. */
    private fun provisions(day: Int) {
        if (!going || !open || (g.worlds.notes[0L]?.level ?: -1) < 0 && !(g.worlds.id == 0L && g.hasHome)) return
        for (c in list) { if (c.due > 0 || c.folk < 1f || day < g.stat("crate_${c.id}")) continue; val p = planet(c) ?: continue; g.stats["crate_${c.id}"] = day + 3 + r.nextInt(3)
            val i = wants(c).withIndex().firstOrNull { (k, w) -> !has(c, k) && g.works.yard.count(w.first) >= w.second * 3 / 2 }
            val load = ArrayList<Pair<Int, Int>>(); if (i != null) { g.works.yard.remove(i.value.first, i.value.second); c.sent = c.sent or (1 shl i.index); load += i.value }
            load += when { c.stage <= 1 -> listOf(B.PLANKS to 48, B.COBBLE to 48, B.TORCH to 8, I.BREAD to 8, I.SEEDS to 8); c.stage == 2 -> listOf(B.PLANKS to 64, B.GLASS to 12, I.IRON to 8, I.BREAD to 8); else -> listOf(B.STONE_BRICK to 64, B.GLASS to 16, I.IRON to 16, I.CLOTH to 4) }
            if (g.ships.supply(c.world, load)) { c.grown += 0.6f; c.heart = min(100f, c.heart + 2f); if (i != null) g.kin.tell("${I.many(i.value.second, i.value.first)} went out to ${c.name}, on ${p.name}: just what they were short of."); return } }
    }
    private fun proud(c: Colony, p: Planet) = when (c.stage) {
        2 -> if (c.post) "\"We have a roof,\" writes ${who(c)}. \"We have a door in it. People come through the door. Some of them come through the roof, but we're working on that.\"" else "\"We've stopped calling it the camp,\" writes ${who(c)}. \"Somebody put a sign up. Then somebody put up a better sign.\""
        3 -> "\"There was a wedding,\" writes ${who(c)}. \"I don't know if you get those on the list of what we make here. I put it down anyway.\""
        4 -> "\"We've got a street that goes round a corner,\" writes ${who(c)}. \"You can't see the end of it from the start of it. I went and stood there for quite a while.\""
        else -> "\"There are children here who think ${p.name} is the ordinary place, and that you're the one who lives in the sky,\" writes ${who(c)}. \"I've tried explaining. I'm not so sure they're wrong.\"" }
    private fun who(c: Colony) = c.lead?.first ?: "somebody"

    // ------------------------------------------------------------------ letters
    private fun answer(t: String, f: (Game) -> Unit) = t to { q: Game -> q.dialog = null; f(q) }
    private fun glad(c: Colony, k: Float) { c.heart = (c.heart + k).coerceIn(0f, 100f) }
    private fun got(id: Int, n: Int) { g.works.put(id, n); g.say("$n ${I.name(id)} to the Yard.") }
    private fun gives(c: List<Pair<Int, Int>>, yes: String, f: (Game) -> Unit): Pair<String, (Game) -> Unit> = (if (g.frontier.can(c)) yes else "✗ $yes") + ": ${g.frontier.list(c)}" to { q: Game -> if (q.frontier.pay(c)) { q.dialog = null; f(q) } else q.say("You haven't got enough to send.") }
    fun write(c: Colony, p: Planet, pick: Int = -1): Dialog? {
        val w = who(c); val s = p.soc; val from = "A letter from ${c.name}"; val end = "\n\n(${c.name}, on ${p.name}: ${c.pop} people.)"
        val l = ArrayList<Int>(); if (c.aim == 0 && g.stat("aim_${c.id}") == 0 && c.stage >= 2) l += 0 else { l += listOf(1, 2, 4, 5, 6, 7, 8, 9, 10, 12, 13); if (s != null) l += listOf(3, 3); if (c.post) l += listOf(14, 14, 15); if (g.difficulty > 0 && c.stage >= 2) l += 11; l.removeAll { g.stat("clet_${c.id}") shr it and 1 == 1 }; if (l.isEmpty()) { g.stats["clet_${c.id}"] = 0; l += 6 } }
        val k = if (pick >= 0) pick else l.random(r); if (k > 0) g.stats["clet_${c.id}"] = g.stat("clet_${c.id}") or (1 shl k); fun d(t: String, vararg o: Pair<String, (Game) -> Unit>) = Dialog(from, t + end, o.toList(), 0xFF9AE8B0)
        return when (k) {
            0 -> { g.stats["aim_${c.id}"] = 1; d("\"We've got the roofs on,\" writes $w, \"and now everybody's looking at me. What are we for? I said I'd ask.\"\n\n(You can change your mind whenever you like, in the Journal, under Colonies.)", answer("Look after each other, and make room for more") { c.aim = Colony.GROW; glad(c, 6f) }, answer("Dig, make, and send it home") { c.aim = Colony.WORK }, answer("Keep watch. It's a big sky") { c.aim = Colony.GUARD }) }
            1 -> d("\"It isn't anything,\" writes $w, in handwriting that slopes downhill. \"It's a cough. Everybody's got it. We've been told to drink something hot and stop writing letters.\"", gives(listOf(I.HEAL_DRAUGHT to 2), "Send medicine") { glad(c, 14f); it.say("By the end of the week, ${c.name} has stopped coughing and started complaining.") }, answer("Keep warm, and wait it out") { glad(c, -9f); c.hurt = it.day + 1 })
            2 -> { val lucky = r.nextFloat() < 0.65f; d("\"We were digging a cellar,\" writes $w, \"and there was already one there. It's got a door. The door's got a face on it. It doesn't look cross.\"", answer("Open it") { if (lucky) { glad(c, 8f); got(listOf(I.AETHER, I.ECHO, I.STARGLASS, I.GOLD).random(r), 3 + c.stage * 2); it.say("\"It was a pantry,\" writes $w. \"For somebody very old, with excellent taste.\"") } else { glad(c, -7f); it.say("\"It was asleep,\" writes $w. \"It isn't now. It's gone off up the hill, grumbling. We've moved the cellar.\"") } }, answer("Leave it be, and dig somewhere else") { glad(c, 4f); it.gainXp(15) }) }
            3 -> d("\"Some of ${s!!.name} came to the fence this morning,\" writes $w. \"They didn't want anything. They stood there. So we stood there. It's been about four hours. What do people usually do?\"", gives(listOf(I.BREAD to 4), "Take them some supper") { it.peoples.feel(p, 7); glad(c, 6f); it.say("They ate all of it, including the basket, and have asked for the recipe for the basket.") }, answer("See if they'd like to trade") { it.peoples.feel(p, 3); got(I.SILVER, 40 + c.stage * 20) }, answer("Wave, and go back to work") { glad(c, -2f) })
            4 -> { val a = "${c.lead?.first ?: "New"}'s Rest"; val b = names1.random(r) + names2.random(r); d("\"Nobody can agree what to call it,\" writes $w. \"${c.name} was only ever meant to be till we'd thought of something. There's been a vote. Everyone voted for their own.\"", answer("Keep ${c.name}. It suits you") { glad(c, 5f) }, answer("Call it $b") { rename(c, b); glad(c, 9f) }, answer("Call it $a") { rename(c, a); glad(c, 9f) }) }
            5 -> { val nm = (Love.girls + Love.boys).shuffled(r).take(3); d("\"There's one more of us than there was,\" writes $w. \"About so long. Very loud. Nobody was ever born on ${p.name} before, that we know of, and the mother says you're to choose the name, since all this was your idea.\"", *nm.map { n -> answer(n) { q -> glad(c, 15f); c.folk += 1f; if (c.real) c.extra += 1f; q.gainXp(25); q.bump("star_born"); q.kin.tell("$n was born in ${c.name}: the first child of ${p.name}."); q.say("\"$n,\" writes $w. \"There was a sneeze when we said it. We think that's a yes.\"") } }.toTypedArray()) }
            6 -> { val beast = Genome(p.seed, Genome.GRAZER).name.lowercase(); d("\"A $beast has moved in,\" writes $w. \"Into the hall. We put it out. It came back in and brought a chair. I don't know where it got a chair.\"", answer("Then it lives there now") { glad(c, 10f); it.say("The $beast has been given a blanket, a name, and, by general agreement, the hall.") }, answer("Lead it kindly back to the hills") { glad(c, 1f); it.gainXp(8) }) }
            7 -> d("\"It's nearly a year since we came, by this world's reckoning,\" writes $w. \"It's an eleven-day year. All the same, we'd like to do something. With lanterns. If there's any silver going.\"", gives(listOf(I.SILVER to 50), "Send them something for it") { glad(c, 18f); it.say("The lanterns went up at dusk, and one of them kept going. ${c.name} is very happy.") }, answer("Wait for the eleventh one") { glad(c, -3f) })
            8 -> { val n = 3 + c.stage; d("\"A ship came down in the night,\" writes $w. \"Not a black one. A tired one. $n people, no fuel, and a grandmother who wants to know who's in charge. I said it was you.\"", answer("Make room for them") { c.folk += n; if (c.real) c.extra += n; glad(c, 3f); it.say("$n more in ${c.name}. The grandmother has taken over the kitchen, and possibly everything.") }, gives(listOf(I.STARFUEL to 2), "Fill their tanks, and wish them well") { glad(c, 6f); got(I.SILVER, 90); it.bump("kindness") }, answer("There isn't room") { glad(c, -8f) }) }
            9 -> { val hard = c.aim == Colony.GUARD || c.lead?.trade == Trade.GUARD; if (hard) { glad(c, 4f); d("\"There was a storm,\" writes $w. \"We'd seen it coming, and everything was tied down, including, by mistake, me. No harm done.\"", ok) } else d("\"There was a storm,\" writes $w. \"It's all right. We've still got three walls, and some of the roofs have turned up, though not over the same people.\"", gives(listOf(B.PLANKS to 30), "Send timber") { glad(c, 13f); it.say("They had the roofs back on before the ground was dry.") }, answer("They'll manage. They always do") { c.hurt = it.day + 2; glad(c, -4f) }) }
            10 -> { val (id, n) = g.frontier.lodeOf(p.kind)[0]; d("\"We've found a lot of it,\" writes $w. \"${I.name(id)}. A great deal. We're standing on it. If we all went at it at once we'd have it up by Friday, and nobody'd speak to each other till spring.\"", answer("All hands to it") { got(id, n * (4 + c.stage * 2)); glad(c, -7f) }, answer("A bit at a time. It isn't going anywhere") { got(id, n * (2 + c.stage)); glad(c, 5f) }) }
            11 -> { val n = 3 + c.stage + r.nextInt(3); val safe = c.aim == Colony.GUARD || c.lead?.trade == Trade.GUARD; d("\"Black ships,\" writes $w. \"$n of them, up by the moon, not moving. " + (if (safe) "We've lit every lamp we have, and pointed them all the same way. They're looking at us, and we're looking at them.\"" else "We've put the lamps out. We're being very quiet. Even the baby's being quiet.\""),
                *(listOfNotNull(if (g.frontier.fleet[2] + g.ships.crews.idle().size > 0) answer("Send ${if (g.ships.crews.idle().isEmpty()) "the escorts" else "the warships"} (${g.frontier.fleet[2] + g.ships.crews.idle().size})") { q -> if (q.rnd.nextFloat() < 0.5f + q.frontier.fleet[2] * 0.15f + q.ships.crews.idle().size * 0.2f + (if (safe) 0.3f else 0f)) { glad(c, 14f); got(I.STAR_METAL, 2 + n / 2); q.bump("strikes_held"); q.kin.tell("Black ships were seen off from ${c.name}.") } else { c.hurt = q.day + 2; glad(c, -4f); q.say("They got there in time to make it a draw. ${c.name} will be mending roofs for two days.") } } else null,
                    answer(if (safe) "Hold on. You've got this" else "Into the hills, all of you, till they've gone") { q -> if (safe && q.rnd.nextFloat() < 0.8f) { glad(c, 12f); q.say("They blinked first. ${c.name} is insufferable about it."); q.kin.tell("${c.name} stared down $n black ships.") } else { c.hurt = q.day + 3; glad(c, -6f); q.say("Nobody's hurt. The black ships took the tools, the lamps and, for some reason, the soup. It'll be three days before they're working again.") } })).toTypedArray()) }
            12 -> { val well = r.nextFloat() < 0.6f; d("\"One of us has had an idea,\" writes $w. \"I won't say who. There are drawings. There's a wheel in it, and a fire, and an arrow labeled 'whoosh'. I said I'd ask you before it was built, and it's mostly built.\"", answer("Let them try it") { if (well) { c.grown += 5f; glad(c, 7f); it.say("It works! Nobody's sure what it's for, but it does it extremely well, and they're days ahead.") } else { c.hurt = it.day + 1; glad(c, 3f); it.say("Whoosh, writes $w. That's the whole letter.") } }, answer("Tell them it's a lovely drawing") { glad(c, -3f) }) }
            13 -> d("\"Nobody's unhappy,\" writes $w. \"It's only that the light's the wrong color, and there aren't any birds, and somebody said 'apples' at supper, and then nobody said anything for a bit.\"", gives(listOf(I.SEEDS to 6, B.FLOWER_RED to 4, I.BREAD to 4), "Send a crate of things from home") { glad(c, 22f); it.say("\"There's a garden,\" writes $w. \"It's about as big as a table. There's a queue to weed it.\"") }, answer("Write them a long letter back") { glad(c, 9f); it.say("You tell them about the weather, and the cat, and who's stopped speaking to whom. It gets read out three times.") })
            14 -> { val (id, n, pay) = listOf(Triple(I.BREAD, 10, 90), Triple(I.IRON, 12, 130), Triple(I.CLOTH, 6, 110), Triple(I.GLIMMER, 8, 170), Triple(I.HONEYCAKE, 3, 120), Triple(B.GLASS, 16, 120), Triple(I.STEEL, 6, 210), Triple(I.LEATHER, 8, 120)).random(r); val v = pay + c.stage * 15; d("\"There's a customer,\" writes $w. \"A real one, with a list. $n ${I.name(id)}, and $v silver for it, and they won't say what it's for. They giggled. I think it's a present.\"", gives(listOf(id to n), "Send it ($v silver)") { got(I.SILVER, v); c.total += v; it.peoples.feel(p, 4); glad(c, 5f); it.bump("star_orders") }, answer("We're out of stock") { glad(c, -1f) }) }
            else -> d("\"Somebody paid with a map,\" writes $w. \"I know you said silver. But look at it. There's a star on it nobody here has ever heard of, and it's got a little house drawn next to it.\"", answer("Pin it up on the big chart") { it.frontier.charted(p.id); it.gainXp(20) }, answer("Sell it on") { got(I.SILVER, 70 + c.stage * 15) })
        }
    }

    // ------------------------------------------------------------------ things you can do about it
    fun supply(c: Colony, k: Int) { val w = wants(c).getOrNull(k) ?: return; if (has(c, k)) return; if (!g.frontier.pay(listOf(w))) { g.say("You haven't got ${w.second} ${I.name(w.first)} to send."); return }; c.sent = c.sent or (1 shl k); c.heart = min(100f, c.heart + 5f); g.sound(Sfx.COINS); g.bump("colony_sent"); g.say("${w.second} ${I.name(w.first)}, on the next ship to ${c.name}."); g.saveRequested = true }
    fun rename(c: Colony, to: String) { val n = to.trim().take(20); if (n.isEmpty()) return; c.name = n; g.worlds.notes[c.world]?.let { if (c.real) it.colony = n }; if (g.worlds.id == c.world && c.real) g.towns.rename(null, n) else if (c.real) g.stats["cname_${c.id}"] = 1; g.saveRequested = true }
    /** One line about what's next. */
    fun next(): String = when {
        !open -> "Once you have a ship that flies, people can follow you out there."
        aboard.isNotEmpty() -> if (g.space.active) "Fly up to a world, and tap Send settlers down." else "The settlers are aboard. Lift off, and find them a world."
        list.isEmpty() -> grounded()?.let { if (g.space.active) it else it } ?: "Choose a world below, and send a ship. Or board your own, and take settlers with you."
        list.any { it.due == 0 && it.pop < 1 && waves.none { w -> w.world == it.world } } -> list.first { it.due == 0 && it.pop < 1 && waves.none { w -> w.world == it.world } }.let { "${it.name}, on ${planet(it)?.name}, has a Hearth and nobody to sit round it. Send people." }
        list.any { it.due > 0 } && list.size == 1 -> "They're on their way. They'll write when they're down."
        else -> list.filter { it.due == 0 && it.stage < 5 }.minByOrNull { it.stage }?.let { c -> if (wants(c).indices.any { !has(c, it) }) "${c.name} could use a few things: they'd be ${(if (c.post) Colony.POSTS else Colony.FORMS)[c.stage + 1]} sooner." else "${c.name} is getting on with it." } ?: "They're all thriving. There are always more worlds."
    }

    // ------------------------------------------------------------------ kept
    fun write(o: DataOutputStream) {
        o.writeInt(1); o.writeInt(next); o.writeInt(last); val a = aboard.toList(); o.writeInt(a.size); for (n in a) g.riders.person(o, n)
        val l = list.toList(); o.writeInt(l.size)
        for (c in l) { o.writeInt(c.id); o.writeLong(c.world); o.writeUTF(c.name); o.writeBoolean(c.post); o.writeInt(c.since); o.writeInt(c.due); o.writeInt(c.stage); o.writeFloat(c.grown); o.writeFloat(c.folk); o.writeFloat(c.heart); o.writeInt(c.aim); o.writeInt(c.hurt); o.writeInt(c.sent); o.writeInt(c.wrote); o.writeInt(c.total); o.writeBoolean(c.real); o.writeFloat(c.extra)
            val f = c.first.toList(); o.writeInt(f.size); for (n in f) g.riders.person(o, n); val ld = c.lead; o.writeInt(if (ld == null) -1 else f.indexOf(ld).let { if (it >= 0) it else -2 }); if (ld != null && ld !in f) g.riders.person(o, ld) }
        val ws = waves.toList(); o.writeInt(ws.size); for (w in ws) { o.writeLong(w.world); o.writeFloat(w.at); o.writeInt(w.folk.size); for (n in w.folk) g.riders.person(o, n) }; val pl = pool.toList(); o.writeInt(pl.size); for (n in pl) g.riders.person(o, n); val gn = gone.toList(); o.writeInt(gn.size); for (s in gn) o.writeUTF(s)
    }
    fun read(i: DataInputStream) {
        i.readInt(); next = i.readInt(); last = i.readInt(); aboard.clear(); list.clear(); repeat(i.readInt()) { aboard.add(g.riders.person(i)) }
        repeat(i.readInt()) { val c = Colony(i.readInt(), i.readLong(), i.readUTF(), i.readBoolean(), i.readInt()); c.due = i.readInt(); c.stage = i.readInt().coerceIn(1, 5); c.grown = i.readFloat(); c.folk = i.readFloat(); c.heart = i.readFloat(); c.aim = i.readInt().coerceIn(0, 2); c.hurt = i.readInt(); c.sent = i.readInt(); c.wrote = i.readInt(); c.total = i.readInt(); c.real = i.readBoolean(); c.extra = i.readFloat()
            repeat(i.readInt()) { c.first.add(g.riders.person(i)) }; val k = i.readInt(); if (k >= 0) c.lead = c.first.getOrNull(k) else if (k == -2) { val n = g.riders.person(i); c.lead = n }; list.add(c) }
        waves.clear(); pool.clear(); gone.clear(); repeat(i.readInt()) { val w = i.readLong(); val t = i.readFloat(); waves.add(Wave(w, t, (0 until i.readInt()).map { g.riders.person(i) })) }; repeat(i.readInt()) { pool.add(g.riders.person(i)) }; repeat(i.readInt()) { gone.add(i.readUTF()) }
    }
}
