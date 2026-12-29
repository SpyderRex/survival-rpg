package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** One of your towns, or somebody else's, kept whole while you're somewhere else. */
class Town(val x: Int, val y: Int, val z: Int) {
    var name = ""; var style = Style.TIMBER
    val npcs = ArrayList<Npc>(); val buildings = ArrayList<Building>(); var stock = Inventory(18)
    var camp = 0; var effort = 0; var off = 0; var since = 0
    /** As it was when last looked at. */
    var level = 0; var best = 0; var pop = 0; var beds = 2; var radius = 48f; var yard = false; var next = ""
    /** Days it has lived through without anyone keeping count yet, and what has happened there since you left. */
    var owed = 0; var levelWas = 0; /** When you were last here, in days. */ var last = -1f; val built = LinkedHashMap<Plan, Int>(); val came = ArrayList<String>()
    val key get() = Game.pack(x, y, z)
    val cx get() = x + 0.5f; val cz get() = z + 0.5f
}

/** A town that was here before you, with a trouble of its own. state: 0 nobody has been near, 1 going up roof by roof as you come toward it, 2 standing, 3 seen, 4 asked, 5 helped. */
class FreeTown(val key: Long, val town: Town, val trouble: Int) { var state = 0; var heard = false; val todo = java.util.ArrayDeque<Plan>(); var elder = ""; val item get() = Towns.troubles[trouble].item; val n get() = Towns.troubles[trouble].n; val t get() = Towns.troubles[trouble] }

/**
 * Every town of yours on this world. The one you're nearest to is the one your Hearth, your people, your stockpile and your Build menu
 * belong to; the others carry on without you, day by day, and are waiting as you left them, or better.
 */
class Towns(private val g: Game) {
    val others = CopyOnWriteArrayList<Town>()
    val free = ConcurrentHashMap<Long, FreeTown>()
    /** True while something is being done in a town you aren't in, and while that town isn't yours at all. */
    var elsewhere = false; private set
    var stranger = false; private set
    /** The town you're in: the name you gave it, how it's built, and when it began. */
    @Volatile var name = ""; @Volatile var style = Style.TIMBER; var since = 0
    val count get() = others.size + (if (g.hasHome) 1 else 0)
    fun freeNear(x: Float, z: Float, r: Float) = free.values.any { g.dist2(it.town.cx, it.town.cz, x, z) < r * r }
    fun yard() = g.buildings.any { it.plan == Plan.CARAVAN && it.done }
    /** Stockpiles your wagons can reach from here. */
    fun linked(): List<Town> = if (others.isEmpty() || !g.hasHome) emptyList() else { val y = yard(); val r = g.rail.has(null); others.filter { y && it.yard || r && g.rail.joined(it) || g.roads.joined(it) } }
    fun people() = (if (g.hasHome) g.pop() else 0) + others.sumOf { it.pop } + g.npcs.count { it.home != 0L }
    /** Everywhere, other worlds too. */
    fun allPeople() = people() + g.worlds.notes.values.filter { it.id != g.worlds.id }.sumOf { max(0, it.pop) }
    fun allTowns() = count + g.worlds.notes.values.filter { it.id != g.worlds.id && it.level >= 0 }.sumOf { max(1, g.stat("towns_${it.id}")) }
    fun atLeast(level: Int) = others.count { it.level >= level } + (if (Settlement.level(g) >= level) 1 else 0) + g.worlds.notes.values.count { it.id != g.worlds.id && it.level >= level }
    fun buildings(): List<Building> = if (others.isEmpty() && free.isEmpty()) g.buildings + g.realms.buildings() else g.buildings + others.flatMap { it.buildings } + free.values.flatMap { it.town.buildings } + g.realms.buildings()

    // ------------------------------------------------------------------ the one that's home
    /** A town of yours as a place to go: null town means the one you're in. */
    class Seat(val name: String, val x: Int, val y: Int, val z: Int, val town: Town?) { val cx get() = x + 0.5f; val cz get() = z + 0.5f }
    private var mainX = 0; private var mainZ = 0; private var mainSet = false
    @Volatile private var seat: Seat? = null
    /** Your main town: where Home takes you, however near another may be. The first and biggest, until you say otherwise. */
    fun main(): Seat? = seat
    /** Looks up where the main town is now. Only ever while the world is standing still around it. */
    fun tidy() {
        if (swapping) return
        val here = g.hasHome && mainSet && g.homeX == mainX && g.homeZ == mainZ
        if (!g.hasHome && others.isEmpty()) { seat = null; return }
        if (!here && !(mainSet && others.any { it.x == mainX && it.z == mainZ })) {
            val t = others.maxByOrNull { it.level * 1000 + it.pop }
            // a Hearth that's packed up is still the main one, until it's set down again
            if (mainSet && !g.hasHome) { seat = t?.let { Seat(it.name, it.x, it.y, it.z, it) }; return }
            if (g.hasHome && (t == null || Settlement.level(g) * 1000 + g.pop() >= t.level * 1000 + t.pop)) { mainX = g.homeX; mainZ = g.homeZ } else if (t != null) { mainX = t.x; mainZ = t.z }
            mainSet = true
        }
        val s = if (g.hasHome && g.homeX == mainX && g.homeZ == mainZ) Seat(g.townName(), g.homeX, g.homeY, g.homeZ, null) else others.firstOrNull { it.x == mainX && it.z == mainZ }?.let { Seat(it.name, it.x, it.y, it.z, it) }
        val o = seat; if (s == null || o == null || s.name != o.name || s.x != o.x || s.y != o.y || s.z != o.z || s.town !== o.town) seat = s
    }
    private var swapping = false
    fun isMain(t: Town?): Boolean { val m = main() ?: return false; return if (t == null) m.town == null else m.town === t }
    fun makeMain(t: Town?) { if (t == null && !g.hasHome) return; mainX = t?.x ?: g.homeX; mainZ = t?.z ?: g.homeZ; mainSet = true; tidy(); g.say("${main()?.name} is your main town now. Home always takes you there."); g.sound(Sfx.CHIME); g.saveRequested = true }
    /** The Hearth you're in charge of has been moved, or set down again. */
    fun hearthMoved(wasMain: Boolean) { if (wasMain || mainSet && others.none { it.x == mainX && it.z == mainZ }) { mainX = g.homeX; mainZ = g.homeZ; mainSet = true }; tidy() }

    // ------------------------------------------------------------------ one in hand, the rest put by
    private fun keep(): Town {
        val t = Town(g.homeX, g.homeY, g.homeZ); t.name = g.townName(); t.style = style; t.since = since
        t.npcs += g.npcs.filter { !it.following && it.home == 0L }; t.buildings += g.buildings; t.stock = g.stockpile
        t.camp = g.campLevel; t.effort = g.stat("folk_work"); t.off = g.stat("folk_off"); look(t); return t
    }
    /** The furthest this town has come. It doesn't go back to being a village because somebody moved out. */
    @Volatile var best = 0
    private fun look(t: Town) { t.level = max(0, Settlement.level(g)); t.best = max(best, t.level); t.pop = g.npcs.count { !it.following && it.home == 0L }; t.beds = g.housing(); t.radius = g.townRadius(); t.yard = yard(); t.next = if (t.level >= Settlement.MAX) "" else Settlement.lacking(g, t.level + 1) }
    private fun put(t: Town) {
        g.hasHome = true; g.homeX = t.x; g.homeY = t.y; g.homeZ = t.z; name = t.name; style = t.style; since = t.since; best = t.best
        g.npcs.clear(); g.npcs.addAll(t.npcs); g.buildings.clear(); g.buildings.addAll(t.buildings); g.chests[Game.HOME_KEY] = t.stock
        g.campLevel = t.camp; g.stats["folk_work"] = t.effort; g.stats["folk_off"] = t.off; g.townMoved()
    }
    /** Does something in another town as if you were there, then comes straight back. */
    private fun <T> within(t: Town, f: () -> T): T = synchronized(g.saveLock) {
        val had = g.hasHome; val party = g.npcs.filter { it.following || it.home != 0L }; val rest = if (had) emptyList() else g.npcs.filter { !it.following && it.home == 0L }; val works = if (had) emptyList() else g.buildings.toList()
        val stay = intArrayOf(g.homeX, g.homeY, g.homeZ, g.campLevel, g.stat("folk_work"), g.stat("folk_off"), since); val nm = name; val st = style; val bst = best; val store = g.chests[Game.HOME_KEY]; val now = if (had) keep() else null
        val nested = swapping; swapping = true; elsewhere = true; put(t)
        try { f() } finally {
            val k = keep(); t.npcs.clear(); t.npcs += k.npcs; t.buildings.clear(); t.buildings += k.buildings; t.stock = k.stock; t.effort = k.effort; t.level = k.level; t.best = k.best; t.pop = k.pop; t.beds = k.beds; t.radius = k.radius; t.yard = k.yard
            t.next = k.next; elsewhere = false
            if (now != null) put(now) else { g.hasHome = false; g.homeX = stay[0]; g.homeY = stay[1]; g.homeZ = stay[2]; g.campLevel = stay[3]; g.stats["folk_work"] = stay[4]; g.stats["folk_off"] = stay[5]; since = stay[6]; name = nm; style = st; best = bst
                g.npcs.clear(); g.npcs.addAll(rest); g.buildings.clear(); g.buildings.addAll(works); if (store != null) g.chests[Game.HOME_KEY] = store else g.chests.remove(Game.HOME_KEY); g.townMoved() }
            g.npcs.addAll(party); swapping = nested
        }
    }
    /** A quick errand in another town of yours. */
    fun <T> visit(t: Town, f: () -> T): T = within(t, f)
    /** You've come to another of your towns: this is the one under your hands now. */
    fun enter(t: Town) = synchronized(g.saveLock) {
        swapping = true
        val party = g.npcs.filter { it.following }
        if (g.hasHome || g.homeY > 0 && g.buildings.isNotEmpty()) {
            // a town whose Hearth you're carrying about is still a town: they light another
            if (!g.hasHome) { g.folk.lay(g.homeX, g.homeY, g.homeZ, B.HEARTH); g.marks[Game.pack(g.homeX, g.homeY, g.homeZ)] = B.HEARTH }
            val old = keep(); old.levelWas = old.level; old.last = g.day + g.time; for (n in party) if (n.home == 0L) n.home = old.key; g.mobs.removeAll { m -> m.npc != null && m.npc in old.npcs }; others.add(old)
        } else {
            // nobody had a roof yet: everyone, and everything, moves in here
            val left = g.npcs.filter { !it.following }; if (left.isNotEmpty()) { t.npcs += left; g.mobs.removeAll { m -> m.npc in left } }
            val s = g.chests[Game.HOME_KEY]; if (s != null && (0 until s.size).any { s.counts[it] > 0 }) { val both = Inventory(s.size + t.stock.size); for (c in listOf(t.stock, s)) for (i in 0 until c.size) if (c.counts[i] > 0) both.add(c.ids[i], c.counts[i], c.meta[i], c.wear[i]); t.stock = both }
        }
        g.clearJobs(); others.remove(t); settle(t); put(t)
        for (n in party) if (n.home == t.key) n.home = 0L
        // part of a day has gone by here since: they've been getting on with things
        if (t.last >= 0f) g.folk.catchUp((g.day + g.time - t.last).coerceIn(0f, 1f)); t.last = -1f
        g.npcs.addAll(party); for (i in g.buildings.indices) if (!g.buildings[i].done) g.resumeBuilding(i)
        g.spawnX = t.x + 1.5f; g.spawnY = t.y.toFloat(); g.spawnZ = t.z + 0.5f; g.needs.stale(); t.beds = g.housing()
        g.bump("town_visit"); g.say("You come to ${g.townName()}, ${article(Settlement.levels[max(0, Settlement.level(g))])} of ${g.pop()}.")
        news = tell(t); t.built.clear(); t.came.clear(); swapping = false; tidy()
    }
    private fun settle(t: Town) { if (t.owed > 0) { val d = t.owed; t.owed = 0; live(t, d) } }
    fun article(s: String) = (if (s[0] in "AEIOUaeiou") "an " else "a ") + s
    private var news: Dialog? = null
    private fun tell(t: Town): Dialog? {
        if (t.built.isEmpty() && t.came.isEmpty()) return null
        val p = ArrayList<String>()
        if (t.built.isNotEmpty()) p += "They've built " + t.built.entries.joinToString(", ") { (b, n) -> if (n > 1) "$n × ${b.title}" else article(b.title) } + "."
        if (t.came.isNotEmpty()) p += "${t.came.size} newcomer${if (t.came.size > 1) "s have" else " has"} moved in: " + t.came.takeLast(4).joinToString(", ") + (if (t.came.size > 4) " and others." else ".")
        if (t.level > t.levelWas) p += "It's ${article(Settlement.levels[t.level])} now."
        return Dialog("Back in ${t.name}", "While you were away, life went on here.\n\n" + p.joinToString("\n\n"), listOf("Good to see it" to { q: Game -> q.dialog = null }), 0xFFFFB060)
    }

    // ------------------------------------------------------------------ time goes by everywhere
    private var tick = 0f
    fun step(dt: Float) {
        tick -= dt; if (tick > 0f) return; tick = 0.6f
        if (g.deep.active || g.space.active || g.voyage.lifting || g.voyage.landing || !g.started) return
        val p = g.player
        if (others.isNotEmpty()) {
            val n = others.minByOrNull { g.dist2(it.cx, it.cz, p.x, p.z) }!!; val d = sqrt(g.dist2(n.cx, n.cz, p.x, p.z)); val h = if (g.hasHome) sqrt(g.dist2(g.homeX + 0.5f, g.homeZ + 0.5f, p.x, p.z)) else 1e9f
            if (d < max(140f, n.radius + 20f) && d + 24f < h && !g.raiding) enter(n)
        }
        tidy()
        others.firstOrNull { it.owed > 0 }?.let { if (g.ahead.walked("live ${it.key}", it.x, it.z, it.radius.toInt() + 24)) { val d = min(it.owed, 4); it.owed -= d; live(it, d) } }
        checkRealm()
        news?.let { if (g.dialog == null && g.reading == null && !g.aloft && !g.rail.riding && g.atCamp() && g.player.onGround && g.mobs.none { m -> m.type.hostile && m.aggro && !m.dead && m.distTo(p) < 20f }) { g.dialog = it; news = null } } ?: calm { g.love.news() ?: g.travel.news() ?: g.rail.news() ?: g.realms.news() ?: g.works.news() ?: g.stars.news() ?: g.frontier.news() ?: g.peoples.news() ?: g.colonies.news() ?: g.ships.news() ?: g.neighbors.news() }
        if (!g.worlds.away) freeStep()
    }
    /** Good news, when your hands are free to hear it. */
    private fun calm(f: () -> Dialog?) { if (g.meanwhile.hold > 0f) { g.meanwhile.hold -= 0.6f; return }; if (g.dialog == null && !g.tutor.on && !g.skim.onWay && g.love.date == null && g.planMode == null && g.reading == null && !g.aloft && !g.rail.riding && g.atCamp() && g.player.onGround && !g.dead && g.mobs.none { m -> m.type.hostile && m.aggro && !m.dead && m.distTo(g.player) < 20f }) f()?.let { g.dialog = it; g.meanwhile.hold = 6f } }
    fun dawn(days: Int = 1) { for (t in others) t.owed = min(40, t.owed + days); g.stats["towns_${g.worlds.id}"] = count; if (days == 1 && !g.meanwhile.on && g.rnd.nextFloat() < 0.5f) rumor() }
    /** Everything that's owed to every town, at once. */
    fun settleAll() { for (t in others) if (t.owed > 0) { val d = t.owed; t.owed = 0; live(t, d) } }
    private fun live(t: Town, days: Int) {
        val lv = t.level; val r = within(t) { g.folk.simulate(min(days, 40)) }; if (t.last >= 0f) t.last = g.day + g.time
        for (b in r.built) t.built.merge(b, 1, Int::plus); t.came += r.came.map { it.name }
        if (t.level > lv) g.say("Word from ${t.name}: it's ${article(Settlement.levels[t.level])} now, ${t.pop} strong.")
    }

    /** A whole stretch of a town's life at once, with so many people on their way to it. */
    fun lived(t: Town, days: Int, guests: Int) {
        val run = { val r = g.folk.simulate(min(days, 40), guests); var left = guests - r.came.size; while (left-- > 0) g.npcs.add(g.folk.newcomer()) }
        if (g.hasHome && g.homeX == t.x && g.homeZ == t.z) { run(); g.clearJobs(); g.townMoved() } else within(t) { run() }
    }

    // ------------------------------------------------------------------ a new one
    /** How far apart towns have to stand to be two towns. */
    fun apart(r: Float) = 110f + r
    fun tooNear(x: Int, z: Int): Pair<String, Int>? {
        val all = ArrayList<Triple<String, Float, Float>>()
        if (g.hasHome) all += Triple(g.townName(), sqrt(g.dist2(g.homeX.toFloat(), g.homeZ.toFloat(), x.toFloat(), z.toFloat())), apart(g.townRadius()))
        for (t in others) all += Triple(t.name, sqrt(g.dist2(t.x.toFloat(), t.z.toFloat(), x.toFloat(), z.toFloat())), apart(t.radius))
        for (f in free.values) all += Triple(f.town.name, sqrt(g.dist2(f.town.x.toFloat(), f.town.z.toFloat(), x.toFloat(), z.toFloat())), apart(48f))
        return all.firstOrNull { it.second < it.third }?.let { it.first to (it.third - it.second).toInt().coerceAtLeast(1) }
    }
    /** A Hearthstone has been set down (or touched) somewhere that isn't home. */
    fun hearthPlaced(x: Int, y: Int, z: Int) {
        if (!g.hasHome) { g.setHome(x, y, z); if (g.buildings.isEmpty()) { style = Style.at(g, x, z); since = g.day; if (g.worlds.away || g.stat("town_level") >= 2) g.campLevel = max(g.campLevel, g.campLevels.size); g.camps.lit(x, z, Game.pack(x, y, z)) }; if (g.worlds.away && g.dialog == null) g.colonies.kindled(); return }
        others.firstOrNull { it.x == x && it.y == y && it.z == z }?.let { t -> if (g.raiding) g.say("Not now.") else enter(t); return }
        free.values.firstOrNull { it.town.x == x && it.town.z == z }?.let { f -> g.dialog = Dialog("The Hearth of ${f.town.name}", "It's an old fire, and a well-kept one. It isn't yours to move.", listOf("Warm your hands" to { q: Game -> q.warmth = 100f; q.dialog = null }), 0xFFFF9A40); return }
        val near = tooNear(x, z); val st = Style.at(g, x, z)
        val move = "Move ${g.townName()}'s Hearth here instead" to { q: Game -> q.dialog = null; val ox = q.homeX; val oy = q.homeY; val oz = q.homeZ; q.setHome(x, y, z); if (q.world.ready(ox, oz) && q.world.get(ox, oy, oz) == B.HEARTH) { q.world.set(ox, oy, oz, B.AIR); q.lights.remove(Game.pack(ox, oy, oz)); q.marks.remove(Game.pack(ox, oy, oz)) } }
        val other = free.values.firstOrNull { it.town.name == near?.first && !it.heard && it.state < 3 }?.also { it.heard = true }
        if (near != null) { g.dialog = Dialog("A Hearthstone", (if (other != null) "There's smoke on the wind, ${sqrt(g.dist2(other.town.cx, other.town.cz, x + 0.5f, z + 0.5f)).toInt()} paces to the ${g.dirName(other.town.cx - x, other.town.cz - z)}. A town was here before you: ${near.first}. It's on your map now.\n\n" else "") + "This is too close to ${near.first} to be a town of its own. About ${near.second} paces farther out would do it.\n\n(Pick the stone up again and carry it on, or leave it as a warm place to stop.)", (if (near.first == g.townName()) listOf(move) else emptyList<Pair<String, (Game) -> Unit>>()) + ("Leave it for now" to { q: Game -> q.dialog = null }), 0xFFFF9A40); return }
        val fires = g.camps.about(x + 0.5f, z + 0.5f); val folk = fires.filter { it.trouble != Camps.BESET }.sumOf { it.people.size }
        val spare = settlers(99).size; val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        for (k in listOf(3, 6)) if (spare >= k) opts += "Found a town, and send for $k settlers from ${g.townName()}" to { q: Game -> q.dialog = null; found(x, y, z, k) }
        if (spare in 1..2) opts += "Found a town, with $spare settler${if (spare > 1) "s" else ""} from ${g.townName()}" to { q: Game -> q.dialog = null; found(x, y, z, spare) }
        opts += "Found a town, just you for now" to { q: Game -> q.dialog = null; found(x, y, z, 0) }
        opts += move; opts += "Not yet" to { q: Game -> q.dialog = null; q.say("The stone stays cold. Tap it when you've decided.") }
        g.dialog = Dialog("A place for a new town", "You're in ${st.land}. A town here would be built in ${st.title.lowercase()}, and it would be known for ${st.good}.\n\nIt will have its own people, its own stockpile and its own streets. ${g.townName()} carries on without you, and you can come and go between them. Settlers bring a wagon of supplies from home." + (if (folk > 0) "\n\nThere are $folk people camped near enough to see this fire, if you light it. They'd come." else if (!g.worlds.away) "\n\n(Nobody's camped near here. Light a Hearth within ${Camps.REACH.toInt()} paces of a camp, and whoever's there will come to it.)" else ""), opts, 0xFFFF9A40)
    }
    /** Who'd go: a few of each trade, and never so many that home stands empty. */
    fun settlers(k: Int): List<Npc> {
        val home = g.npcs.filter { !it.following && it.home == 0L && !g.love.isDear(it) && !g.love.spoken(it) && !it.small && g.army.of(it) == null && it.name != "Ixa" }.sortedBy { if (it.mate == null) 1 else 0 }; val n = min(k, max(0, home.size - 2)); if (n == 0) return emptyList()
        val out = ArrayList<Npc>(); val by = home.groupBy { it.trade }.mapValues { it.value.toMutableList() }; val order = listOf(Trade.FORAGER, Trade.MASON, Trade.HUNTER, Trade.COOK, Trade.SMITH, Trade.GUARD, Trade.MYSTIC)
        while (out.size < n) for (t in order) { if (out.size >= n) break; by[t]?.removeLastOrNull()?.let { out += it } }
        return out
    }
    fun found(x: Int, y: Int, z: Int, k: Int) {
        val go = settlers(k); val from = g.stockpile; val stock = Inventory(18); val old = g.townName()
        if (go.isNotEmpty()) for ((id, n) in listOf(B.PLANKS to 64, B.LOG to 24, B.COBBLE to 64, I.STICK to 24, I.FIBER to 40, B.THATCH to 30, I.IRON to 8, B.TORCH to 12, I.BREAD to 6, I.COOKED_MEAT to 6, I.SEEDS to 8, I.COAL to 8)) { val c = min(n, from.count(id) / 2); if (c > 0) { val left = stock.add(id, c); from.remove(id, c - left) } }
        synchronized(g.saveLock) {
            g.npcs.removeAll(go.toSet()); g.mobs.removeAll { m -> m.npc in go }
            val t = Town(x, y, z); t.style = Style.at(g, x, z); t.name = freshName(x, z); t.since = g.day; t.stock = stock; t.camp = g.campLevels.size; t.effort = if (go.isEmpty()) 0 else 1200
            for (n in go) { n.hutBuilt = true; n.home = 0L }; t.npcs += go
            // whoever walked here with you can stay, if you ask them
            others.add(t); enter(t); g.marks[t.key] = B.HEARTH
        }
        val seen = g.camps.lit(x, z, Game.pack(x, y, z))
        g.bump("hearth"); g.bump("towns_founded"); g.sound(Sfx.FANFARE); g.gainXp(40); g.saveRequested = true
        g.reading = "${g.townName().uppercase()}\n\nYou set the stone down, and the fire takes at the first spark, as if it had been waiting for somewhere to be.\n\n" +
            (if (go.isEmpty() && seen > 0) "Nobody lives here yet but you. But it's a clear evening, and smoke carries, and out there in the wild $seen ${if (seen == 1) "person has" else "people have"} stood up from ${if (seen == 1) "a small fire" else "their own small fires"} to look at it. They're coming." else if (go.isEmpty()) "Nobody lives here yet but you. Survivors you meet will come if you ask them, and so will anyone traveling with you." else "The first wagon comes over the rise before the kettle boils. ${go.joinToString(", ") { it.name.substringBefore(' ') }} climb down, look around, and start arguing about where the well should go.") +
            "\n\nThis is ${style.land}: they'll build in ${style.title.lowercase()}, and it will be known for ${style.good}.\n\n$old is still yours, and so is this. Your Build menu, stockpile and people are always those of the town you're nearest to. A Caravan Yard in each lets them share what they have.\n\n(You can give it a name of your own: Journal, then Cities.)"
    }
    private fun freshName(x: Int, z: Int): String { val used = others.map { it.name } + free.values.map { it.town.name } + g.townName(); for (k in 0 until 40) { val n = Settlement.name(abs(g.seed + x * 31 + z + k * 97)); if (n !in used) return n }; return "Newhold" }
    fun rename(t: Town?, to: String) { val n = to.trim().take(18); if (n.isEmpty()) return; if (t == null) name = n else t.name = n; g.saveRequested = true }

    /** Someone who was traveling with you, and belongs to another town: they set off home. */
    fun homeOf(n: Npc) = others.firstOrNull { it.key == n.home }?.name
    fun sendBack(n: Npc) { n.wait = false; if (g.riders.abroad(n)) { g.riders.goHome(n); return }; n.following = false; val t = others.firstOrNull { it.key == n.home }; if (t == null) { n.home = 0L; return }; g.npcs.remove(n); g.mobs.removeAll { it.npc === n }; n.home = 0L; t.npcs.add(n); t.pop++; g.say("${n.name.substringBefore(' ')} sets off for ${t.name}.") }

    // ------------------------------------------------------------------ towns that were here before you
    class Trouble(val short: String, val hint: String, val ask: String, val item: Int, val n: Int, val thanks: String)
    companion object {
        const val CELL = 560; private const val TRIES = 14
        const val BEASTS = 4
        val troubles = listOf(
            Trouble("They're out of bread", "The mill's been stopped since the thaw. We're down to turnips, and I've started dreaming about toast.", "The wheat failed twice running. If you could spare some bread, it would see us to the harvest.", I.BREAD, 8, "Half of it is gone before the basket touches the table. Nobody apologizes."),
            Trouble("There's a fever", "Keep back a bit. It's not a bad fever, but it's a fever.", "It came in with the fog. We've nothing for it but wet cloths. Healing draughts would stop it.", I.HEAL_DRAUGHT, 3, "By evening the shutters are open again, all down the street."),
            Trouble("Their tools are worn through", "You see this axe? This was my grandmother's axe. It's mostly handle now.", "Our smith died in the winter, and iron doesn't come this way. A few ingots and we could mend what we have.", I.IRON, 8, "All night there's hammering. It's a happy sort of hammering."),
            Trouble("They're afraid of the dark", "We go in at dusk. All of us. You should too.", "Things come up to the doors at night. If we had light in the streets, they'd stay in the trees.", B.TORCH, 16, "They light them all at once. Somebody starts to clap, and is embarrassed, and then everybody does."),
            Trouble("Something hunts them", "Don't go past the last fence. Just don't.", "There's a thing in the hollow past the last fence. It's taken the goats, and it's stopped being satisfied with goats. Somebody has to go out there.", 0, 1, "They don't believe it at first. A few of the children go out past the last fence, just to stand there."),
            Trouble("Winter is coming in through the walls", "I've got three blankets, and I'm wearing them.", "We came here with what we could carry. Cloth would keep the little ones warm.", I.CLOTH, 6, "The smallest one falls asleep standing up, wrapped to the nose."))
    }
    private fun h(cx: Int, cz: Int, k: Int) = com.spyderrex.sigilwild.engine.Noise.hashInt(cx, k, cz, g.homeSeed + 7717)
    private val none = ConcurrentHashMap<Long, Boolean>()
    /** The free town of one stretch of country, if there is one. Always the same for the same world. */
    fun freeAt(cx: Int, cz: Int): FreeTown? {
        val key = Chunk.key(cx, cz); free[key]?.let { return it }; if (none.containsKey(key)) return null
        if (g.stat("freed_$cx,$cz") > 0 || (h(cx, cz, 1) and 0xFF) > 185 || abs(cx) + abs(cz) == 0) { none[key] = true; return null }
        for (k in 0 until TRIES) tryAt(cx, cz, k)?.let { return it }
        none[key] = true; return null
    }
    /** One place in a stretch of country where a town might have stood. */
    private fun tryAt(cx: Int, cz: Int, k: Int): FreeTown? = foundAt(cx, cz, k, spotAt(cx, cz, k))
    /** The lie of the land there: x, ground, z, if it would do. */
    private fun spotAt(cx: Int, cz: Int, k: Int): IntArray? {
        val gen = g.world.gen
            val x = cx * CELL + 90 + (h(cx, cz, 10 + k) ushr 4) % (CELL - 180); val z = cz * CELL + 90 + (h(cx, cz, 40 + k) ushr 4) % (CELL - 180)
            val y = gen.height(x, z); if (y <= 33 || gen.waterLevel(x, z) > 0) return null
            var bad = 0; for (dz in -24..24 step 8) for (dx in -24..24 step 8) { val q = gen.height(x + dx, z + dz); if (abs(q - y) > 4 || gen.waterLevel(x + dx, z + dz) > 0) bad++; if (bad > 7) return null }
            if (gen.grottos.hill(x, z, 34f) || Sanctum.near(g.seed, x, z) != null || Dungeon.nearest(g.seed, x.toFloat(), z.toFloat(), gen, 1)?.let { g.dist2(it.ex.toFloat(), it.ez.toFloat(), x.toFloat(), z.toFloat()) < 60f * 60f } == true) return null
            if (com.spyderrex.sigilwild.engine.Caches.near(gen, x.toFloat(), z.toFloat(), 1) { g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat()) < 34f * 34f } != null) return null
            return intArrayOf(x, y, z)
    }
    private fun foundAt(cx: Int, cz: Int, k: Int, s: IntArray?): FreeTown? {
            val (x, y, z) = s ?: return null; val key = Chunk.key(cx, cz)
            if (tooNear(x, z) != null || g.dist2(x.toFloat(), z.toFloat(), 0f, 0f) < 240f * 240f || g.voyage.stage in 1..2 && g.dist2(x.toFloat(), z.toFloat(), g.voyage.wx.toFloat(), g.voyage.wz.toFloat()) < 90f * 90f) return null
            // nothing of yours stands here already
            var mine = false; for (dz in -2..2) for (dx in -2..2) if (g.world.edits[Chunk.key((x shr 4) + dx, (z shr 4) + dz)]?.size ?: 0 > 6) mine = true
            if (mine) return null
            val t = Town(x, y + 1, z); t.name = freshName(cx * 7 + 3, cz * 13 + k); t.style = Style.at(g, x, z); t.since = 0
            val f = FreeTown(key, t, (h(cx, cz, 5) ushr 3) % troubles.size); free[key] = f; return f
    }
    /** The same, a place at a time, for when nobody's in a hurry. True while there's more to look at. */
    private val tried = HashMap<Long, Int>()
    private fun glance(cx: Int, cz: Int): Boolean {
        val key = Chunk.key(cx, cz); if (free.containsKey(key) || none.containsKey(key)) return false; val k = tried[key] ?: 0
        if (k == 0 && (g.stat("freed_$cx,$cz") > 0 || (h(cx, cz, 1) and 0xFF) > 185 || abs(cx) + abs(cz) == 0)) { none[key] = true; return false }
        val s = g.ahead.ask("town $key $k") { spotAt(cx, cz, k) } ?: return true
        if (foundAt(cx, cz, k, s.v as IntArray?) != null) { tried.remove(key); return false }; if (k + 1 >= TRIES) { none[key] = true; tried.remove(key); return false }; tried[key] = k + 1; return true
    }
    fun cellOf(v: Float) = Math.floorDiv(floor(v).toInt(), CELL)
    /** The nearest free towns you've heard of. */
    fun heard(): List<FreeTown> = free.values.filter { it.heard || it.state >= 3 }.sortedBy { g.dist2(it.town.cx, it.town.cz, g.player.x, g.player.z) }
    /** The free town you're standing in, if any. */
    fun hereFree(): FreeTown? = free.values.firstOrNull { it.state >= 2 && g.dist2(it.town.cx, it.town.cz, g.player.x, g.player.z) < 44f * 44f }

    /** Raises the houses, the well and the Hearth of a free town, a little before you come over the hill. */
    private fun raiseFree(f: FreeTown) { stranger = true; try { raiseIt(f) } finally { stranger = false } }
    private fun raiseIt(f: FreeTown) {
        val t = f.town; val r = Random(f.key.hashCode() * 31 + g.homeSeed); val n = 5 + r.nextInt(4)
        t.camp = g.campLevels.size; t.off = 0
        repeat(n) { val p = Npcs.make(r); p.recruited = false; p.hutBuilt = true; p.wantN = 0; p.town = f.key; t.npcs += p }; f.elder = t.npcs[0].name
        val y = if (g.world.ready(t.x, t.z)) g.world.surfaceY(t.x, t.z) else g.world.gen.height(t.x, t.z)
        val extra = listOf(Plan.TAVERN, Plan.WORKSHOP, Plan.SHRINE, Plan.WATCHTOWER, Plan.STOREHOUSE, Plan.MARKET)[r.nextInt(6)]
        val real = Town(t.x, y + 1, t.z); real.name = t.name; real.style = t.style; real.npcs += t.npcs; real.camp = t.camp; real.effort = 0; real.stock.add(I.WHEAT, 10); real.stock.add(B.PLANKS, 20); real.stock.add(I.SILVER, 20 + r.nextInt(40))
        g.folk.lay(t.x, y + 1, t.z, B.HEARTH)
        val nf = FreeTown(f.key, real, f.trouble); nf.elder = f.elder; nf.heard = f.heard; nf.state = 1; nf.todo += listOf(Plan.WELL, Plan.HOUSE, Plan.CABIN, Plan.CABIN, extra, Plan.FARM, Plan.LAMP, Plan.LAMP, Plan.LAMP); free[f.key] = nf
    }
    /** One roof at a time, so your step never falters. */
    private fun raiseMore(f: FreeTown) { stranger = true; try { val p = f.todo.poll(); if (p == null) f.state = 2 else within(f.town) { g.folk.site(p)?.let { g.folk.raise(p, it) } } } finally { stranger = false } }
    /** The same, for a capital that isn't yours. */
    fun raiseFor(t: Town, p: Plan) { stranger = true; try { within(t) { g.folk.site(p)?.let { g.folk.raise(p, it) } } } finally { stranger = false } }
    /** A town that has become one of yours, with everyone in it. */
    fun annex(t: Town) { t.pop = t.npcs.size; t.since = g.day; t.camp = g.campLevels.size; t.best = max(t.best, 4); g.marks[t.key] = B.HEARTH; others.add(t); tidy() }
    fun pack(o: DataOutputStream, t: Town) = one(o, t)
    fun unpack(i: DataInputStream) = one(i)
    private var first = 40
    /** Somebody has heard of a town out there. The nearest one you don't know of. */
    fun rumor() {
        if (g.worlds.away || !g.hasHome || g.stat("town_level") < 2 || free.values.count { it.heard && it.state < 3 } >= 2) return
        val hx = cellOf(g.homeX.toFloat()); val hz = cellOf(g.homeZ.toFloat()); val all = ArrayList<FreeTown>(); var looked = 0
        for (r in 0..3) { for (dz in -r..r) for (dx in -r..r) { if (max(abs(dx), abs(dz)) != r || looked > 5) continue; val k = Chunk.key(hx + dx, hz + dz); if (!free.containsKey(k) && !none.containsKey(k)) looked++; freeAt(hx + dx, hz + dz)?.takeIf { !it.heard && it.state < 3 }?.let { all += it } }; if (all.isNotEmpty()) break }
        val f = all.minByOrNull { g.dist2(it.town.cx, it.town.cz, g.homeX.toFloat(), g.homeZ.toFloat()) } ?: return
        f.heard = true; g.sound(Sfx.CHIME); g.say("Travelers speak of ${f.town.name}, a town ${sqrt(g.dist2(f.town.cx, f.town.cz, g.player.x, g.player.z)).toInt()} paces to the ${g.dirName(f.town.cx - g.player.x, f.town.cz - g.player.z)}. It's on your map.")
        g.tip("rumor", "There are other towns out there. Word of one has reached you: it's on your map, and in the Journal under Cities. Go and see it. Help its people, and they may join you.")
    }
    private fun freeStep() {
        val p = g.player; val cx = cellOf(p.x); val cz = cellOf(p.z)
        for (dz in -1..1) for (dx in -1..1) { val k = Chunk.key(cx + dx, cz + dz); val fresh = !free.containsKey(k) && !none.containsKey(k); if (fresh && glance(cx + dx, cz + dz)) { tick = 0.15f; return }
            val f = freeAt(cx + dx, cz + dz); if (f != null && f.state == 1) { raiseMore(f); if (f.state == 1) tick = 0.12f; return }; if (f != null && f.state < 1 && g.dist2(f.town.cx, f.town.cz, p.x, p.z) < 190f * 190f) { if (g.ahead.walked("free ${f.key}", f.town.x, f.town.z, 60)) raiseFree(f); tick = 0.12f; return }; if (fresh) return }      // one stretch of country at a time
        if (first > 0) { first--; if (first == 0 && heard().isEmpty()) rumor() }
        val f = hereFree() ?: return
        if (g.underground) return
        if (f.state == 2) { f.state = 3; g.bump("free_found"); g.gainXp(15); g.sound(Sfx.CHIME); g.say("${f.town.name}. There are people here."); g.tip("freetown", "You've found a town that was here before you. Its people have a trouble of their own. Talk to ${f.elder}, or to anyone. If you help them, they may ask to join you, and the whole town becomes one of yours.") }
        // its people, about their day
        val t = f.town; for (n in t.npcs) if (g.mobs.none { it.npc === n && !it.dead }) { val a = (n.look % 628) / 100f; val r = 3f + n.look % 5; val x = t.cx + cos(a) * r; val z = t.cz + sin(a) * r; if (!g.world.ready(floor(x).toInt(), floor(z).toInt())) continue
            val m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; it.homeX = t.cx; it.homeZ = t.cz }; if (!Sense.ground(g.world, x, z)) { val s = Sense.dry(g.world, m, x, m.y, z); m.x = s[0]; m.y = s[1]; m.z = s[2] }; g.mobs.add(m) }
        for (m in g.mobs) { if (m.npc?.town != f.key || m.dead) continue; m.hp = m.maxHp; if (g.rnd.nextFloat() < 0.12f) for (k in 0 until 5) { val a = g.rnd.nextFloat() * 6.283f; val b = t.buildings.randomOrNull(g.rnd); val q = if (b != null && g.rnd.nextFloat() < 0.5f && b.plan.housing == 0) floatArrayOf(b.cx + cos(a) * 5f, b.cz + sin(a) * 5f) else floatArrayOf(t.cx + cos(a) * (3f + g.rnd.nextFloat() * 9f), t.cz + sin(a) * (3f + g.rnd.nextFloat() * 9f)); if (Sense.ground(g.world, q[0], q[1])) { m.goalX = q[0]; m.goalZ = q[1]; m.goalR = 1.6f; m.hasGoal = true; break } } }
        // the thing past the last fence
        if (f.trouble == BEASTS && f.state == 4 && g.mobs.none { it.quarry == f.key }) { val a = (f.key.hashCode() and 0xFF) / 40f; for (k in 0 until 12) { val x = t.cx + cos(a + k * 0.5f) * 40f; val z = t.cz + sin(a + k * 0.5f) * 40f; if (!Sense.ground(g.world, x, z)) continue
            val y = g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f; for (q in 0 until 3) g.mobs.add(Mob(if (q == 0) MobType.HOLLOW else MobType.CRAWLER, x + q, y, z + q, g.levelHere(), champion = q == 0).also { it.homeX = x; it.homeZ = z; if (q == 0) it.quarry = f.key; it.hasGoal = false }); lairX = x; lairZ = z; break } }
    }
    var lairX = 0f; var lairZ = 0f
    /** Something fell: was it what a town was afraid of? */
    fun slain(m: Mob) { if (m.quarry == 0L) return; val f = free[m.quarry] ?: return; if (f.state == 4) { g.say("That was it. ${f.town.name} can sleep tonight. Go and tell ${f.elder.substringBefore(' ')}."); g.stats["slain_${f.key}"] = 1; g.needs.stale() } }

    /** Talking to somebody who lives in a free town. */
    fun freeTalk(m: Mob, n: Npc) {
        val f = free[n.town] ?: run { n.town = 0L; return }; val t = f.town; val tr = f.t; val elder = n.name == f.elder; val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val bye = "Farewell" to { q: Game -> q.dialog = null }
        if (f.state < 3) f.state = 3
        if (f.state >= 5) {
            opts += "Join with us: one realm, many hearths" to { q: Game -> q.dialog = null; join(f) }
            opts += "Stay as you are, friends" to { q: Game -> q.dialog = null; q.say("\"The door's open, either way,\" says ${n.name.substringBefore(' ')}.") }
            g.dialog = Dialog("${n.name}, of ${t.name}", "\"You know, we've been talking. All of us, for once, and nobody threw anything.\"\n\n\"There's strength in more lamps than one. If you'd have us, we'd have you.\"\n\n(${t.name} would become one of your towns: its people, its buildings and its stockpile. It keeps its name.)", opts, 0xFFFFB060); return
        }
        val have = if (f.trouble == BEASTS) g.stat("slain_${f.key}") else g.craftHave(f.item)
        if (f.state == 4 && have >= f.n) opts += (if (f.trouble == BEASTS) "It's dead. You can go past the last fence." else "Here: ${I.many(f.n, f.item)}") to { q: Game -> help(f, n) }
        if (f.state < 4) opts += "What's wrong here?" to { q: Game -> f.state = 4; q.needs.stale(); q.sound(Sfx.CHIME)
            if (f.trouble != BEASTS) q.needs.show("free|${f.key}")
            q.dialog = Dialog("${f.elder}, of ${t.name}", "\"${tr.ask}\"\n\n" + (if (f.trouble == BEASTS) "(Find the thing that hunts near ${t.name}, and end it.)" else "(Bring ${I.many(f.n, f.item)}. It's on your list in the Journal, under Needs.)"), listOf("I'll see to it" to { z: Game -> z.dialog = null }), 0xFFFFB060) }
        opts += "Tell me about this place" to { q: Game -> q.dialog = Dialog("${n.name}, of ${t.name}", "\"${t.name}? ${listOf("My grandmother dug the well. She said the water told her where.", "It's quiet. You get to like quiet.", "We've been here since before the sky went wrong. Longer, some say.", "Nobody comes this way on purpose. No offense.")[Math.floorMod(n.look, 4)]}\"\n\n\"${n.backstory}\"", listOf("Back" to { _: Game -> freeTalk(m, n) }), 0xFFFFB060) }
        opts += bye
        g.dialog = Dialog("${n.name}, ${if (elder) "elder" else "a ${n.trade.title.lowercase()}"} of ${t.name}", (if (f.state == 4) "\"${tr.hint}\"\n\nThey still need: ${if (f.trouble == BEASTS) "the thing past the last fence, gone" else "${I.many(f.n, f.item)} (you have ${g.craftHave(f.item)})"}." else "\"${tr.hint}\"") , opts, 0xFFFFB060)
    }
    private fun help(f: FreeTown, n: Npc) {
        if (f.trouble != BEASTS) { if (g.craftHave(f.item) < f.n) return; g.takeForCraft(f.item, f.n) }
        f.state = 5; g.bump("free_helped"); g.gainXp(40); g.sound(Sfx.CHEER); g.needs.stale(); g.saveRequested = true
        val gift = listOf(I.SILVER to 60, I.AETHER to 3, I.GLIMMER to 6, I.ECHO to 1)[Math.floorMod(f.key.hashCode(), 4)]; g.give(gift.first, gift.second)
        g.dialog = Dialog(f.town.name, "${f.t.thanks}\n\n${n.name} puts something in your hand and closes your fingers over it. \"We don't have much. Take this, or I'll follow you until you do.\"", listOf("Thank you" to { q: Game -> freeTalkAgain(f, n) }), 0xFFFFB060)
    }
    private fun freeTalkAgain(f: FreeTown, n: Npc) { val m = g.mobs.firstOrNull { it.npc === n }; g.dialog = null; if (m != null) freeTalk(m, n) }
    private fun join(f: FreeTown) {
        val t = f.town; free.remove(f.key); none[f.key] = true; val cx = Math.floorDiv(t.x, CELL); val cz = Math.floorDiv(t.z, CELL); g.stats["freed_$cx,$cz"] = 1
        g.stats.remove("slain_${f.key}"); g.mobs.removeAll { it.npc?.town == f.key }; for (n in t.npcs) { n.town = 0L; n.recruited = true; n.home = 0L }
        t.pop = t.npcs.size; t.since = g.day; t.camp = g.campLevels.size; g.marks[t.key] = B.HEARTH; others.add(t); enter(t); news = null
        g.bump("towns_joined"); g.sound(Sfx.FANFARE); g.score.later(1.5f, Sfx.CHEER); g.gainXp(60); g.saveRequested = true
        g.reading = "${t.name.uppercase()}\n\nThey carry the tables out into the street. There's more food than anybody admits to having had. Somebody's uncle sings, for a long time.\n\nAt midnight ${f.elder} takes a brand from your fire, the one you carry with you without knowing it, and lights their Hearth with it.\n\n\"There,\" they say. \"Now it's the same fire.\"\n\n${t.name} is one of your towns now: ${t.npcs.size} people, and ${t.buildings.size} buildings in ${t.style.title.lowercase()}. It's known for ${t.style.good}."
    }

    // ------------------------------------------------------------------ kept in the save
    private fun inv(o: DataOutputStream, i: Inventory) { o.writeInt(i.size); for (k in 0 until i.size) { o.writeShort(i.ids[k]); o.writeShort(i.counts[k]); o.writeShort(i.wear[k]); o.writeInt(i.meta[k]) } }
    private fun inv(i: DataInputStream): Inventory { val n = i.readInt(); val v = Inventory(n); for (k in 0 until n) { v.ids[k] = i.readShort().toInt(); v.counts[k] = i.readShort().toInt(); v.wear[k] = i.readShort().toInt(); v.meta[k] = i.readInt() }; return v }
    private fun one(o: DataOutputStream, t: Town) {
        o.writeInt(t.x); o.writeInt(t.y); o.writeInt(t.z); o.writeUTF(t.name); o.writeUTF(t.style.name); for (v in intArrayOf(t.camp, t.effort, t.off, t.since, t.level, t.pop, t.beds, t.owed, t.levelWas, t.best)) o.writeInt(v); o.writeFloat(t.radius); o.writeBoolean(t.yard); o.writeUTF(t.next)
        val np = t.npcs.toList(); o.writeInt(np.size); for (n in np) { o.writeUTF(n.name); o.writeInt(n.trade.ordinal); o.writeInt(n.look); o.writeBoolean(n.recruited); o.writeInt(n.lastWorkDay); o.writeInt(n.lastServiceDay); o.writeInt(n.talks); o.writeLong(n.town) }
        val bs = t.buildings.toList(); o.writeInt(bs.size); for (b in bs) { o.writeUTF(b.plan.name); o.writeInt(b.x); o.writeInt(b.y); o.writeInt(b.z); o.writeInt(b.rot); o.writeInt(b.remaining) }
        inv(o, t.stock); val bl = t.built.toMap(); o.writeInt(bl.size); for ((p, n) in bl) { o.writeUTF(p.name); o.writeInt(n) }; val cm = t.came.toList(); o.writeInt(cm.size); for (c in cm) o.writeUTF(c)
    }
    private fun one(i: DataInputStream): Town {
        val t = Town(i.readInt(), i.readInt(), i.readInt()); t.name = i.readUTF(); t.style = runCatching { Style.valueOf(i.readUTF()) }.getOrDefault(Style.TIMBER); t.camp = i.readInt(); t.effort = i.readInt(); t.off = i.readInt(); t.since = i.readInt(); t.level = i.readInt(); t.pop = i.readInt(); t.beds = i.readInt(); t.owed = i.readInt(); t.levelWas = i.readInt(); t.best = i.readInt(); t.radius = i.readFloat(); t.yard = i.readBoolean(); t.next = i.readUTF()
        repeat(i.readInt()) { val n = Npc(i.readUTF(), Trade.entries[i.readInt().coerceIn(0, Trade.entries.size - 1)], i.readInt(), 0, 0, i.readBoolean()); n.hutBuilt = true; n.lastWorkDay = i.readInt(); n.lastServiceDay = i.readInt(); n.talks = i.readInt(); n.town = i.readLong(); t.npcs += n }
        repeat(i.readInt()) { val pl = i.readUTF(); val b = Building(Plan.valueOf(pl), i.readInt(), i.readInt(), i.readInt(), i.readInt()); b.remaining = i.readInt(); t.buildings += b }
        t.stock = inv(i); repeat(i.readInt()) { val p = i.readUTF(); t.built[Plan.valueOf(p)] = i.readInt() }; repeat(i.readInt()) { t.came += i.readUTF() }
        return t
    }
    fun write(o: DataOutputStream) {
        o.writeInt(2); o.writeUTF(name); o.writeUTF(style.name); o.writeInt(since); o.writeInt(best)
        o.writeBoolean(mainSet); o.writeInt(mainX); o.writeInt(mainZ)
        val l = others.toList(); o.writeInt(l.size); for (t in l) one(o, t)
        val f = free.values.filter { it.heard || it.state >= 1 }; o.writeInt(f.size); for (q in f) { o.writeLong(q.key); o.writeInt(q.trouble); o.writeInt((if (q.state == 1) 2 else q.state) or (if (q.heard) 256 else 0)); o.writeUTF(q.elder); one(o, q.town) }
        // whose party members are whose
        val h = g.npcs.filter { it.home != 0L }; o.writeInt(h.size); for (n in h) { o.writeUTF(n.name); o.writeInt(n.look); o.writeLong(n.home) }
    }
    fun read(i: DataInputStream) {
        val ver = i.readInt(); name = i.readUTF(); style = runCatching { Style.valueOf(i.readUTF()) }.getOrDefault(Style.TIMBER); since = i.readInt(); best = i.readInt()
        if (ver >= 2) { mainSet = i.readBoolean(); mainX = i.readInt(); mainZ = i.readInt() }
        repeat(i.readInt()) { others.add(one(i)) }
        repeat(i.readInt()) { val k = i.readLong(); val tr = i.readInt(); val s = i.readInt(); val e = i.readUTF(); val f = FreeTown(k, one(i), tr.coerceIn(0, troubles.size - 1)); f.state = s and 255; f.heard = s and 256 != 0; f.elder = e; free[k] = f }
        repeat(i.readInt()) { val nm = i.readUTF(); val lk = i.readInt(); val hm = i.readLong(); g.npcs.firstOrNull { it.name == nm && it.look == lk }?.home = hm }
    }
    fun clear() { others.clear(); free.clear(); none.clear(); name = ""; style = Style.TIMBER; since = 0; best = 0; news = null; first = 40; mainSet = false; mainX = 0; mainZ = 0; seat = null }

    // ------------------------------------------------------------------ getting about between them
    /** Standing on a landing pad (or in the air just above it)? */
    fun onPad(x: Int, y: Int, z: Int) = buildings().any { it.plan == Plan.PAD && x in it.x until it.x + it.plan.w && z in it.z until it.z + it.plan.d && y in it.y..it.y + 14 }
    fun canRide(t: Town) = g.atCamp() && !g.underground && yard() && t.yard
    fun ride(t: Town) {
        if (!canRide(t)) { g.say(if (!yard() || !t.yard) "It takes a Caravan Yard in both towns." else "The wagons leave from ${g.townName()}."); return }
        g.sound(Sfx.DOOR, pitch = 0.8f); g.bump("wagon"); g.travelTo(t.x + 1.5f, t.y.toFloat(), t.z + 0.5f, "${t.name}, stiff from the wagon"); enter(t)
        for (m in g.mobs) if (m.npc?.following == true) { m.x = g.player.x - 1f; m.z = g.player.z + 1f; m.y = g.player.y; m.settle() }
    }
    fun flyTo(name: String, x: Float, z: Float) {
        g.guideTo(name, x, z); val s = if (g.skim.built) g.skim else g.sky; s.auto = false
        if (s.canBoard()) { s.board(); s.auto = true } else if (s.callable) { s.call(true); if (s === g.sky) g.say("Your airship is on its way. Board it and it will take you to $name.") } else g.say("Your ${s.kind.title} can't reach you here.")
    }
    /** The nearest of your Hearths to a place, by name. */
    fun list(): List<Triple<String, Int, Town?>> = (if (g.hasHome) listOf(Triple(g.townName(), 0, null as Town?)) else emptyList()) + others.sortedBy { g.dist2(it.cx, it.cz, g.player.x, g.player.z) }.map { Triple(it.name, sqrt(g.dist2(it.cx, it.cz, g.player.x, g.player.z)).toInt(), it) }

    /** A town has grown: the furthest any of them has come is what opens doors elsewhere. */
    fun checkIn(l: Int) { best = max(best, l); g.stats["town_level"] = max(g.stat("town_level"), l) }
    /** Lamps are lit and somebody's always up: nothing unraveled steps out of the dark in a free town. */
    fun safe(x: Float, z: Float) = free.values.any { it.state >= 2 && g.dist2(it.town.cx, it.town.cz, x, z) < 34f * 34f } || g.realms.safe(x, z) || others.any { g.dist2(it.cx, it.cz, x, z) < 34f * 34f }

    // ------------------------------------------------------------------ the realm: something to work toward once one town is a town
    class Aim(val title: String, val text: String, val target: Int, val reward: List<Pair<Int, Int>>, val xp: Int, val goal: Guide.Goal, val progress: (Game) -> Int) { /** Never changes, so that a goal once reached stays reached. */ var no = 0 }
    val aims: List<Aim> = listOf(
        Aim("A Second Hearth", "Found another town, or bring a free one in.", 2, listOf(I.SILVER to 100, I.HEARTH_TOKEN to 3, B.HEARTH to 1), 40, Guide.Goal.Found) { it.towns.allTowns() },
        Aim("The Road Between", "One Caravan Yard in each of two towns. They'll share what they have, and you can ride between them.", 2, listOf(I.SILVER to 80, I.FLEET_BOOTS to 1), 40, Guide.Goal.Road) { it.towns.yards() },
        Aim("Doors of Light", "A Waygate in each of two towns: a step between them, however far. (Towns raise their own once they're villages.)", 2, listOf(I.AETHER to 4, I.GLIMMER to 6), 40, Guide.Goal.Ask { q -> Guide.pair(q, Plan.WAYGATE, { t -> q.travel.gateOf(t) != null }) { t -> (t?.level ?: Settlement.level(q)) >= 2 } }) { q -> q.towns.others.count { t -> q.travel.gateOf(t) != null } + (if (q.travel.gateOf(null) != null) 1 else 0) },
        Aim("Good Neighbors", "Help a free town with its trouble.", 1, listOf(I.GLIMMER to 8, I.AETHER to 2), 40, Guide.Goal.Neighbor) { it.stat("free_helped") },
        Aim("Into the Hillside", "Walk into a cave in the side of a hill, and see who's home.", 1, listOf(I.GLIMMER to 6, I.HEAL_DRAUGHT to 3), 40, Guide.Goal.Text("There are caves in the hills, with a way in you can walk through. Ask at your Hearth, and somebody will know of one.")) { it.stat("caves_found") },
        Aim("The Neighbors Below", "Be made welcome by one of the peoples who live under the hills.", 1, listOf(I.AETHER to 5, I.SILVER to 200), 80, Guide.Goal.Text("The Lanternfolk, the Slow and the Harken live in the bigger caves. Bring them what they ask for, and they'll trade with you, and come and live in your towns.")) { it.stat("cave_peoples") },
        Aim("Three Fires", "Three towns under one name. (A third friend can travel with you from now on.)", 3, listOf(I.SILVER to 200, I.AETHER to 4), 60, Guide.Goal.Found) { it.towns.allTowns() },
        Aim("Sixty Souls", "Sixty people across all your towns.", 60, listOf(I.SILVER to 300, I.ECHO to 2), 80, Guide.Goal.Text("People come at dawn to any town with empty beds. Every town grows, even the ones you aren't in, and free towns bring their own.")) { it.towns.allPeople() },
        Aim("Many Lands", "Towns in four different kinds of country. Each is built its own way, and is known for something of its own.", 4, listOf(I.AETHER to 6, I.GLIMMER to 10), 80, Guide.Goal.Found) { it.towns.lands() },
        Aim("Two Cities", "Two of your towns grown into cities.", 2, listOf(I.SILVER to 500, I.ECHO to 3), 120, Guide.Goal.Raise(4)) { it.towns.atLeast(4) },
        Aim("Lines of Light", "Two towns joined by train: a Maglev Station in each, or an Undertrain Station in each.", 1, listOf(I.SILVER to 400, I.STEEL to 10), 100, Guide.Goal.Ask { q -> val p = if (Plan.MAGLEV.open(q)) Plan.MAGLEV else Plan.UNDERTRAIN; Guide.pair(q, p, { t -> (t?.buildings ?: q.buildings).any { it.plan == p && it.done } }) { t -> p.open(q, t?.level ?: Settlement.level(q)) } }) { q -> if (listOf(Plan.MAGLEV, Plan.UNDERTRAIN).any { p -> q.towns.others.count { t -> t.buildings.any { it.plan == p && it.done } } + (if (q.buildings.any { it.plan == p && it.done }) 1 else 0) >= 2 }) 1 else 0 },
        Aim("A Going Concern", "Five shops open for business, across all your towns.", 5, listOf(I.SILVER to 250, I.HONEYCAKE to 4), 60, Guide.Goal.Ask { q -> if (Settlement.level(q) < Plan.SHOP.minLevel) Guide.step(q, Guide.Goal.Settle(Plan.SHOP.minLevel)) else Guide.step(q, Guide.Goal.Build(Plan.SHOP)) }) { q -> (listOf<Town?>(null) + q.towns.others).sumOf { t -> q.biz.of(t).size } },
        Aim("One Realm", "Three free towns have asked to join you.", 3, listOf(I.ECHO to 4, I.AETHER to 8), 120, Guide.Goal.Neighbor) { it.stat("towns_joined") },
        Aim("Under Other Skies", "Five of your people living on another world, with a roof over them.", 1, listOf(I.STAR_METAL to 10, I.STARGLASS to 6), 120, Guide.Goal.Ask { q -> q.colonies.toward() }) { q -> q.colonies.settled() },
        Aim("Three Crowns", "Three Aether Cities.", 3, listOf(I.SILVER to 1500, I.ECHO to 8, I.STAR_METAL to 12), 250, Guide.Goal.Raise(5)) { it.towns.atLeast(5) },
        Aim("All Roads", "Two of your towns joined by a road. Your people lay it themselves, once two of your towns are villages or bigger.", 1, listOf(I.SILVER to 300, I.HONEYCAKE to 4), 80, Guide.Goal.Text("Your people lay roads between your towns by themselves: one town has to be a Town, and the other at least a Village. The Cities page shows how far along they are.")) { it.stat("roads_built") },
        Aim("Nobody Has to Dig", "Three mines, mills or quarries, worked by your own people.", 3, listOf(I.SILVER to 200, I.CHARGE to 12), 60, Guide.Goal.Text("Once your home is a village, your people look for what's in the ground and dig it up by themselves. The Works page in the Journal shows what they've found, and you can pay to have things started sooner.")) { it.stat("works_open") },
        Aim("Let There Be More Light", "A hundred power, made in your towns and on your rivers.", 100, listOf(I.SILVER to 300, I.CIRCUIT to 4), 80, Guide.Goal.Text("Wind Towers, Ley Wells, Power Houses, Star Engines and dams all make power. Your people build them by themselves as the town grows, or you can, from the Build menu.")) { it.stat("power_made") },
        Aim("Black Gold", "A derrick over an oil field of your own.", 1, listOf(I.SILVER to 400, I.FUEL to 12), 100, Guide.Goal.Text("Oil shows as a black pool on the ground. A Seeker's Rod will lead you to one, or your prospectors will find it. Your people drill for it once your home is a town.")) { it.stat("oil_struck") },
        Aim("The Lake That Wasn't There", "A dam across a river.", 1, listOf(I.SILVER to 500, I.AETHER to 6), 120, Guide.Goal.Text("Your people build a dam by themselves once your home is a town, wherever there's a river near enough. It'll be on your map, and on the Works page.")) { it.stat("dams") },
        Aim("The Great Machine", "One of your works, grown big enough for a giant machine.", 1, listOf(I.SILVER to 600, I.STEEL to 20), 140, Guide.Goal.Text("The giant machines come when one of your towns is an Aether City. Go and see one: it's worth the walk.")) { it.stat("works_giant") },
        Aim("What's Ours", "A battle won over what's in the ground.", 1, listOf(I.SILVER to 500, I.ECHO to 3), 120, Guide.Goal.Text("Other realms dig, too, and they may want what you've found. Hold one of your works against them, or go and take one of theirs: talk to the foreman there.")) { it.stat("fields_won") },
        Aim("A Metropolis", "One of your towns grown into a Metropolis, with quarters, streets and towers.", 1, listOf(I.SILVER to 1000, I.ECHO to 5), 200, Guide.Goal.Raise(6)) { it.towns.atLeast(6) },
        Aim("Generations", "Ten children of your towns, grown up and living in them.", 10, listOf(I.SILVER to 600, I.AETHER to 8), 150, Guide.Goal.Text("Your people marry and have children by themselves. A child is grown after ${Kin.GROWN} days, and takes a trade.")) { it.stat("grown") },
        Aim("The Capital of Everything", "A World City: a hundred and thirty people, three arcologies, and lamps as far as you can see.", 1, listOf(I.SILVER to 3000, I.ECHO to 12, I.STAR_METAL to 20), 400, Guide.Goal.Raise(8)) { it.towns.atLeast(8) },
        Aim("Eight O'Clock Whistle", "A Factory, a Refinery and a Golem Works.", 3, listOf(I.CIRCUIT to 10, I.PLASTIC to 20), 150, Guide.Goal.Text("Cities build these by themselves, once there's iron, and oil or gas, coming in. You can build them yourself, too.")) { q -> listOf(Plan.FACTORY, Plan.REFINERY, Plan.GOLEMWORKS).count { p -> q.stat("built_${p.name}") > 0 } },
        Aim("A Cable to the Sky", "A Sky Elevator, with enough power to run it.", 1, listOf(I.SILVER to 2000, I.STAR_METAL to 20, I.ECHO to 6), 300, Guide.Goal.Build(Plan.ELEVATOR)) { q -> if (q.stat("built_ELEVATOR") > 0) 1 else 0 },
        Aim("Ground Control", "A Hangar, so that you never have to fly alone.", 1, listOf(I.STARFUEL to 8, I.SILVER to 200), 60, Guide.Goal.Raise(4)) { it.stat("hangars") },
        Aim("A Step Between Worlds", "A Star Gate at home.", 1, listOf(I.STARGLASS to 6, I.ECHO to 4), 150, Guide.Goal.Text("Build a Star Gate in a City of yours, at home. Then any gate of yours can open onto any world that's free, or where you have a town.")) { it.stat("star_gates") },
        Aim("Every Light Back On", "All five worlds of your own sun, free of the Shear.", 5, listOf(I.SILVER to 2000, I.STAR_METAL to 20, I.SHEAR_CORE to 6), 400, Guide.Goal.Text("The Stars page in the Journal shows which worlds the Shear holds. Beat the fleet above each one, then the spire on the ground.")) { it.stars.free },
        Aim("The Severance", "The Shear's flagship, in pieces.", 1, listOf(I.SILVER to 5000, I.ECHO to 20), 600, Guide.Goal.Text("Free all five worlds, and it will come to you. Put out its shield lamps first.")) { if (it.stars.stage == 3) 1 else 0 },
        Aim("A Chair at the Table", "A trade pact with two of the other realms.", 2, listOf(I.SILVER to 300, I.HONEYCAKE to 4), 80, Guide.Goal.Text("Envoys come once your home is a town. Gifts bring a realm round: at 10 they'll trade. It's all on the Realms page in the Journal.")) { q -> q.realms.all.count { it.trade || it.joined } },
        Aim("Bigger Than It Looked", "A Great Beast beaten.", 1, listOf(I.AETHER to 8, I.ECHO to 4), 150, Guide.Goal.Text("The Realms page in the Journal shows any Great Beast you've heard of. Call the banners there first, and then go to it.")) { it.stat("beasts") },
        Aim("The Four", "All four of the Great Beasts, each beaten at least once.", 4, listOf(I.SILVER to 1500, I.ECHO to 10, I.STAR_METAL to 10), 300, Guide.Goal.Text("Thunderhorn, the Broodmother, the Ashwyrm, the Walking Hill. The bigger they are, the more fighters you'll want.")) { q -> q.realms.beasts.count { it.fallen > 0 } },
        Aim("Peace in Our Time", "Every other realm is your ally, or part of your own.", 4, listOf(I.SILVER to 2500, I.ECHO to 12), 350, Guide.Goal.Text("Friends or family: either will do. At 55 a realm will be your ally. A capital that has lost a war may join you.")) { q -> q.realms.all.count { it.ally || it.joined } },
        Aim("Room by the Fire", "Three whole camps of people brought home from the wild.", 3, listOf(I.STEW to 6, I.SILVER to 150), 60, Guide.Goal.Text("People are camped out in the wild. Ask at your Hearth where they've been seen, or look for smoke. Then bring everyone at the fire home.")) { it.stat("camps_home") },
        Aim("A Lamp, a Lock and a Kettle", "A space station of your own.", 1, listOf(I.STARFUEL to 10, I.SILVER to 300), 120, Guide.Goal.Text("Fly the Wren once, and then see the Space page in the Journal. Your people will build a station under your own suns.")) { it.stat("post_STATION") },
        Aim("Rocks for Breakfast", "A mine in the asteroids, a Skyhook, and mirrors round a sun.", 3, listOf(I.STAR_METAL to 12, I.STARGLASS to 6), 150, Guide.Goal.Text("The Space page in the Journal shows what can be built wherever you are.")) { q -> listOf("ROCKS", "HOOK", "SUN").count { q.stat("post_$it") > 0 } },
        Aim("Somebody Else's Sky", "Stations of yours at three different stars.", 3, listOf(I.SILVER to 1500, I.ECHO to 8), 300, Guide.Goal.Text("Jump to another star, and build there from the Space page. You'll need a starship: the Longthread, or something bigger.")) { it.frontier.stars.size },
        Aim("The Star Road", "Two stations joined by a Star Road.", 2, listOf(I.WORLD_HEART to 1, I.STARGLASS to 10), 200, Guide.Goal.Text("Add a Star Road Gate to a station at each of two stars, once each is a Great Ring.")) { it.stat("fit_GATE") },
        Aim("Reliable", "Ten jobs done for people out there.", 10, listOf(I.SILVER to 800, I.CIRCUIT to 6), 200, Guide.Goal.Text("There's always work going at a space station. Dock, and tap Work going.")) { it.stat("jobs") },
        Aim("Second Home", "The Everhome, a ship with a garden in it.", 1, listOf(I.ECHO to 12, I.STAR_JAM to 10), 400, Guide.Goal.Text("Add a Shipyard to a station. They'll build the Lodestar first, and then the Everhome.")) { if (it.voyage.tier >= 4) 1 else 0 },
        Aim("The Cradle of the Sun", "Mirrors round a star, as many as it will take.", 1, listOf(I.SILVER to 4000, I.ECHO to 15), 400, Guide.Goal.Text("A Sun Harvester grows with the station at its star. Grow the station to a Star Citadel, and the mirrors will follow.")) { q -> if (q.frontier.posts.any { it.kind == Berth.SUN && it.stage >= 5 }) 1 else 0 },
        Aim("Wings of Their Own", "A ship built by a city of yours, without being asked.", 1, listOf(I.STARFUEL to 8, I.SILVER to 300), 120, Guide.Goal.Text("Once you have a starship, your Cities build ships too: they need a Landing Pad and a Star Harbor, and they'll raise both by themselves.")) { it.stat("skyships") },
        Aim("Round and Round", "Twenty supply runs between your worlds.", 20, listOf(I.STAR_METAL to 12, I.HONEYCAKE to 6), 200, Guide.Goal.Text("Haulers fly between your worlds by themselves, once you've people on more than one. The Ships page in the Journal shows them.")) { it.stat("supply_runs") },
        Aim("Without Being Told", "Three towns on other worlds, founded by people who went by themselves.", 3, listOf(I.WORLD_HEART to 1, I.ECHO to 8), 400, Guide.Goal.Text("An ark takes people wherever a pathfinder has found a good place. They'll ask you first, unless you tell them they needn't.")) { it.stat("colonies_self") },
        Aim("All the Way In", "Fifteen caves explored, on any worlds you like.", 15, listOf(I.ECHO to 6, I.GOLD to 12), 250, Guide.Goal.Text("Ask at any Hearth whether anybody has found a cave. Every world with hills has them, and no two are alike.")) { it.stat("caves_found") },
        Aim("Ten Stars", "Stations of yours at ten different stars.", 10, listOf(I.SILVER to 8000, I.ECHO to 30, I.WORLD_HEART to 2), 800, Guide.Goal.Text("They needn't be close together. Nothing out there is.")) { it.frontier.stars.size },
    ).also { l -> var k = 0; for (a in l) a.no = when (a.title) { "Room by the Fire" -> 43; "A Lamp, a Lock and a Kettle" -> 44; "Rocks for Breakfast" -> 45; "Somebody Else's Sky" -> 46; "The Star Road" -> 47; "Reliable" -> 48; "Second Home" -> 49; "The Cradle of the Sun" -> 50; "Wings of Their Own" -> 52; "Round and Round" -> 53; "Without Being Told" -> 54; "Ten Stars" -> 51; "Into the Hillside" -> 55; "The Neighbors Below" -> 56; "All the Way In" -> 57; "Nobody Has to Dig" -> 35; "Let There Be More Light" -> 36; "Black Gold" -> 37; "The Lake That Wasn't There" -> 38; "The Great Machine" -> 39; "What's Ours" -> 40; "Eight O'Clock Whistle" -> 41; "A Cable to the Sky" -> 42; "Ground Control" -> 31; "A Step Between Worlds" -> 32; "Every Light Back On" -> 33; "The Severance" -> 34; "A Chair at the Table" -> 27; "Bigger Than It Looked" -> 28; "The Four" -> 29; "Peace in Our Time" -> 30; "All Roads" -> 23; "A Metropolis" -> 24; "Generations" -> 25; "The Capital of Everything" -> 26; "Doors of Light" -> 20; "Lines of Light" -> 21; "A Going Concern" -> 22; else -> k++ } }
    fun yards() = others.count { it.yard } + (if (yard()) 1 else 0)
    fun lands() = (others.map { it.style } + (if (g.hasHome) listOf(style) else emptyList())).toSet().size + (if (!g.worlds.away && g.worlds.notes.values.any { it.id != 0L && it.level >= 0 }) 1 else 0)
    fun met(i: Int) = g.stat("realm_${aims[i].no}") > 0
    /** The one after the last never ends: more people, and a bigger feast each time. */
    fun crown() = 100 * (g.stat("realm_crown") + 1)
    val open get() = g.stat("town_level") >= 2 || count >= 2 || allTowns() >= 2
    fun aim(): Pair<Int, Aim>? = aims.withIndex().firstOrNull { !met(it.index) }?.let { it.index to it.value }
    fun line(): String? {
        if (g.hasHome) { val l = Settlement.level(g); if (l < Settlement.MAX) return "${g.townName()}, toward ${Settlement.levels[l + 1]}: ${Settlement.lacking(g, l + 1)}" }
        if (!open) return null
        val (_, a) = aim() ?: return "Realm: a feast when ${crown()} people live in your towns (${allPeople()} so far)"
        // what it asks for next, in the town that still needs it
        val say = if (a.goal is Guide.Goal.Road && yards() == 1) (if (!yard() || others.isEmpty()) null else others.firstOrNull { !it.yard })?.let { "${townNameNow()} has its Caravan Yard. Build the second one in ${it.name}, or another town of yours." } else null
        return "Realm: ${a.title}. ${say ?: if (a.title == "Under Other Skies") g.colonies.toward().text else a.text} (${min(a.progress(g), a.target)}/${a.target})"
    }
    private fun townNameNow() = g.townName()
    private var realmT = 0
    private fun checkRealm() {
        if (++realmT % 3 != 0 || !open) return
        for ((i, a) in aims.withIndex()) if (!met(i) && a.progress(g) >= a.target) {
            g.stats["realm_${a.no}"] = 1; for ((id, n) in a.reward) if (Gear.isGear(id)) g.give(id, 1, false, Gear.rollCrafted(g.rnd, id, 15)) else g.give(id, n); g.gainXp(a.xp); g.sound(Sfx.LEVEL); g.saveRequested = true
            g.say("Realm goal reached: ${a.title}!"); g.tip("realm", "Your towns together are a realm now. Realm goals are in the Journal, under Cities, with every town of yours and how it's getting on."); return }
        if (aims.indices.all { met(it) } && allPeople() >= crown()) { val k = crown(); g.bump("realm_crown"); g.give(I.SILVER, k * 3); g.give(I.ECHO, 2); g.give(I.AETHER, 6); g.gainXp(100); g.sound(Sfx.LEVEL); g.say("$k people live in your towns. They hold a feast, in every one of them, on the same night.") }
    }
}
