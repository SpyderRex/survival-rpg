package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.CityPlan
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Use
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A plan of one town: every building in it, what it's called and what it's for, where its door is, whatever of yours is there, and who
 * lives in it. Made fresh whenever somebody unrolls it, from the town itself, so it's never out of date.
 */
class CityMap(private val g: Game) {
    /** What sort of place something is: what it's called in the list, its color, and the sign it's marked with. */
    enum class Sort(val title: String, val color: Long) {
        SHOPS("Shops", 0xFFFFC85A), SERVICES("Services", 0xFF7AD0FF), TRAVEL("Travel", 0xFFC8A8FF), WORK("Works", 0xFFFF9A6A), HOMES("Homes", 0xFFD8B890),
        GREEN("Gardens", 0xFF8AE07A), GUARD("Defenses", 0xFFFF7A7A), YOURS("Yours", 0xFFFFF0A8), PEOPLE("People", 0xFF9AE8B0)
    }
    /** One place on it: the ground it covers, and where you'd stand to use it. [rank]: what's named first when there isn't room for everything. */
    class Spot(val name: String, val about: String, val icon: String, val sort: Sort, val x: Float, val z: Float, val w: Float, val d: Float, val gx: Float, val gz: Float, val rank: Int, val done: Boolean = true, val npc: Npc? = null, val where: String = "") {
        val cx get() = x + w / 2f; val cz get() = z + d / 2f
        fun holds(px: Float, pz: Float, by: Float) = px >= x - by && px <= x + w + by && pz >= z - by && pz <= z + d + by }
    /** Which town, before anybody's gone to the trouble of drawing it. */
    class Ref(val key: Long, val name: String, val word: String, val cx: Float, val cz: Float, val r: Float, val mine: Boolean, val town: Town?, val site: Planet.Site? = null)
    class Quarterly(val name: String, val x: Float, val z: Float)
    class City(val ref: Ref, val spots: List<Spot>, val quarters: List<Quarterly>, val people: Int, val built: Int) { fun sorts() = Sort.entries.filter { s -> spots.any { it.sort == s } } }

    // ------------------------------------------------------------------ which town
    /** Every town there could be a plan of, on this world. */
    fun all(): List<Ref> {
        val out = ArrayList<Ref>(); if (g.deep.active || g.space.active) return out
        if (g.hasHome) out += Ref(Game.pack(g.homeX, g.homeY, g.homeZ), g.townName(), Settlement.levels[max(0, Settlement.level(g))], g.homeX + 0.5f, g.homeZ + 0.5f, max(48f, g.townRadius()), true, null)
        for (t in g.towns.others) out += Ref(t.key, t.name, Settlement.levels[t.level.coerceIn(0, Settlement.MAX)], t.cx, t.cz, max(48f, t.radius), true, t)
        for (f in g.towns.free.values) if (f.state >= 2) out += Ref(f.key, f.town.name, "Free town", f.town.cx, f.town.cz, wide(f.town), false, f.town)
        if (!g.worlds.away) for (q in g.realms.all) q.town?.let { t -> if (q.met && !q.joined && t.buildings.isNotEmpty()) out += Ref(q.key, q.seat, "Seat of ${q.name.replaceFirstChar { it.lowercase() }}", q.x + 0.5f, q.z + 0.5f, wide(t), false, t) }
        val p = g.worlds.planet; val s = p?.soc
        if (p != null && s != null) for (st in p.sites) if (st.plan != null && (st.type == Planet.CITY || st.type == Planet.HAMLET))
            out += Ref(Game.pack(st.x, 1, st.z), if (st.type == Planet.HAMLET) "The village" else if (st.k == 0) s.city else s.city2, if (st.type == Planet.HAMLET) "A village of the ${s.race.folk}" else "City of ${s.name}", st.x + 0.5f, st.z + 0.5f, st.r + 8f, false, null, st)
        return out
    }
    private fun wide(t: Town): Float { var m = 40f; for (b in t.buildings) m = max(m, sqrt(g.dist2(b.cx, b.cz, t.cx, t.cz)) + 10f); return min(m, 200f) }
    /** The town that a spot is in, if it's in one; the nearest, if two of them have grown together. */
    fun at(x: Float, z: Float, slack: Float = 0f): Ref? = all().filter { g.dist2(it.cx, it.cz, x, z) < (it.r + slack) * (it.r + slack) }.minByOrNull { g.dist2(it.cx, it.cz, x, z) / (it.r * it.r) }
    private var hereAt = 0L; @Volatile private var hereWas: Ref? = null
    /** The one you're standing in. Asked often, so it's only worked out now and then. */
    fun here(): Ref? { val now = System.nanoTime() / 1_000_000L; if (now - hereAt > 700L) { hereAt = now; hereWas = at(g.mapX, g.mapZ)?.takeIf { it.site != null || (it.town?.buildings ?: g.buildings).count { b -> b.plan !in plain } >= 2 } }; return hereWas }
    fun again() { hereAt = 0L }

    // ------------------------------------------------------------------ drawing it up
    fun draw(ref: Ref): City {
        val out = ArrayList<Spot>()
        if (ref.site != null) return alien(ref, out)
        val t = ref.town; val list = t?.buildings ?: g.buildings
        for (b in list.toList()) spot(b, ref)?.let { out += it }
        // the Hearth, or whatever they have in the middle
        out += Spot(if (ref.mine) "The Hearth" else "The middle of town", if (ref.mine) "Where the town keeps its stockpile, and where to ask for anything." else "Ask for whoever's in charge.", "⌂", if (ref.mine) Sort.YOURS else Sort.SERVICES, ref.cx - 1f, ref.cz - 1f, 2f, 2f, ref.cx + 1.6f, ref.cz + 0.4f, 100)
        if (ref.mine) mine(ref, list, out)
        rides(ref, out)
        val folk = if (t != null) t.npcs.toList() else g.npcs.filter { it.home == 0L && !it.following }
        if (ref.mine) for (n in folk) person(n, ref)?.let { out += it }
        val qs = g.roads.cities[ref.key]?.map { Quarterly(it.name, it.x + 0.5f, it.z + 0.5f) } ?: if (ref.mine && t == null) g.roads.quarters().map { Quarterly(it.name, it.x + 0.5f, it.z + 0.5f) } else emptyList()
        return City(ref, out, qs, if (t == null) g.pop() else max(t.pop, folk.size), list.count { it.done && it.plan !in plain })
    }

    /** The first thing anybody'd say about it; and the second, if the first was short. */
    private fun first(s: String): String { val l = s.split(". "); val a = l[0].trimEnd('.') + "."; return if (a.length < 30 && l.size > 1) a + " " + l[1].trimEnd('.') + "." else a }
    /** The quarter that a spot is in, if the town has any. */
    private fun quarter(x: Float, z: Float, key: Long): Quarter? { var b: Quarter? = null; var bd = 40f * 40f; for (q in g.roads.cities[key] ?: return null) { val d = g.dist2(q.x + 0.5f, q.z + 0.5f, x, z); if (d < bd) { bd = d; b = q } }; return b }
    /**
     * What a building's called. There's one Town Hall, so that's what it's called; but a city may have six taverns, and nobody ever said
     * "meet me at the tavern" there and met anybody.
     */
    fun nameOf(b: Building): String {
        val p = b.plan; val n = Math.floorMod(b.x * 73 + b.z * 151 + g.seed, 997)
        return when (p) {
            Plan.SHOP -> g.biz.at(b)?.title ?: "A shop, to let"
            Plan.HOMESTEAD -> "Home"
            Plan.TAVERN -> "The ${signA[n % signA.size]} ${signB[n / 7 % signB.size]}"
            Plan.PARK -> "${green[n % green.size]} Square"
            Plan.PLAZA -> "${green[(n + 5) % green.size]} Plaza"
            Plan.MARKET, Plan.SCHOOL, Plan.OBSERVATORY, Plan.HOSPITAL -> g.roads.cities.entries.firstOrNull { (_, l) -> l.any { g.dist2(it.x + 0.5f, it.z + 0.5f, b.cx, b.cz) < 34f * 34f } }?.value?.minByOrNull { g.dist2(it.x + 0.5f, it.z + 0.5f, b.cx, b.cz) }?.let { if (it.name.contains("Market") && p == Plan.MARKET) it.name else if (p == Plan.HOSPITAL) p.title else "${it.name.removePrefix("The ")} ${p.title}" } ?: p.title
            else -> p.title
        }
    }
    /** Just outside a building's own front door: wherever the door really is, if that can be seen from here. */
    fun door(b: Building): FloatArray { val s = sill(b) ?: return g.travel.front(b); return floatArrayOf(s[0] + 0.5f + s[2] * 1.15f, b.y.toFloat(), s[1] + 0.5f + s[3] * 1.15f) }
    /** The way in: which square it's in, and which way is out. */
    fun sill(b: Building): IntArray? {
        val w = g.world; val x1 = b.x + b.plan.footW(b.rot) - 1; val z1 = b.z + b.plan.footD(b.rot) - 1; if (!w.ready(b.x, b.z) || !w.ready(x1, z1)) return null
        val front = g.travel.front(b); var best: IntArray? = null; var bd = 1e9f
        for (z in b.z..z1) for (x in b.x..x1) { if (x != b.x && x != x1 && z != b.z && z != z1) continue; val id = w.get(x, b.y, z); val real = id == B.DOOR || id == B.DOOR_OPEN || id == B.GATE || id == B.GATE_OPEN
            // or just a way through, with something over the top of it
            if (!real && (id < 0 || B.solid[id] || B.solid[w.get(x, b.y + 1, z).coerceAtLeast(0)] || (2..4).none { B.solid[w.get(x, b.y + it, z).coerceAtLeast(0)] })) continue
            for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) { val ox = x + dx; val oz = z + dz; if (ox >= b.x && ox <= x1 && oz >= b.z && oz <= z1) continue; val a = w.get(ox, b.y, oz); if (a < 0 || B.solid[a] && !(earth(a) && !B.solid[w.get(ox, b.y + 1, oz).coerceAtLeast(0)])) continue; if (!real) { val i = w.get(x - dx, b.y, z - dz); if (i < 0 || B.solid[i]) continue }
                val d = g.dist2(x + 0.5f + dx, z + 0.5f + dz, front[0], front[2]) + (if (real) 0f else 60f); if (d < bd) { bd = d; best = intArrayOf(x, z, dx, dz) } } }
        return best
    }
    /** Plain ground: nothing anybody built. */
    private fun earth(id: Int) = id > 0 && B.solid[id] && !com.spyderrex.sigilwild.engine.Fade.block[id] && !B.def(id).interact
    private val swept = HashSet<Long>(); private var sweepT = 0f; private var sweptIn: Any? = null
    /** A door's no use if you can't get to it: a bank of earth in front is dug back a pace, and a drop gets a step or two. */
    fun sweep(dt: Float) {
        sweepT -= dt; if (sweepT > 0f) return; sweepT = 0.7f; val w = g.world; if (sweptIn !== w) { sweptIn = w; swept.clear() }
        val p = g.player; if (g.underground || g.sea.layer > 0) return
        for (b in g.towns.buildings()) { if (!b.done || b.plan in plain || b.plan in open || g.dist2(b.cx, b.cz, p.x, p.z) > 26f * 26f) continue; val k = Game.pack(b.x, b.y, b.z); if (k in swept || !w.ready(b.x, b.z)) continue; val s = sill(b); swept += k; if (s == null) continue
            val (x, z, dx, dz) = s; for (q in -1..1) { val ox = x + dx + (if (dx == 0) q else 0); val oz = z + dz + (if (dz == 0) q else 0); if (g.roads.on(ox, oz) && q != 0) continue
                if (earth(w.get(ox, b.y, oz)) && !B.solid[w.get(ox, b.y + 1, oz).coerceAtLeast(0)]) w.set(ox, b.y, oz, B.AIR) }
            for (n in 1..4) { val ox = x + dx * n; val oz = z + dz * n; val y = b.y - n; val a = w.get(ox, y, oz); if (a != B.AIR || w.get(ox, y - 1, oz) != B.AIR && n > 1 || w.get(ox, y + 1, oz).let { it < 0 || B.solid[it] }) break; if (n == 1 && w.get(ox, y - 1, oz).let { it > 0 && B.solid[it] }) break; w.set(ox, y, oz, B.COBBLE) }
            return }
    }
    private fun spot(b: Building, ref: Ref): Spot? {
        val p = b.plan; if (p in plain) return null
        val (sort, icon, rank) = looks[p] ?: Triple(Sort.SERVICES, "◆", 40)
        var name = nameOf(b); var about = first(p.desc); var rk = rank
        if (p == Plan.TAVERN) about = "A tavern. " + about
        if (p == Plan.SHOP) { val s = g.biz.at(b); if (s != null) { about = "Sells " + s.firm.goods.joinToString(", ") { I.name(it.first).lowercase() } + "." } else { name = "Empty shop"; about = "Somebody will take it on before long."; rk = 12 } }
        else if (p == Plan.HOMESTEAD) { if (ref.mine) name = "Your family's house" else name = p.title }
        if (!b.done) { about = "Still being built."; rk = min(rk, 30) }
        val w = p.footW(b.rot).toFloat(); val d = p.footD(b.rot).toFloat()
        // open ground has no door: you just walk onto it
        val at = if (p in open) floatArrayOf(b.cx, 0f, b.cz) else door(b)
        return Spot(name, about, icon, sort, b.x.toFloat(), b.z.toFloat(), w, d, at[0], at[2], rk, b.done, where = quarter(b.cx, b.cz, ref.key)?.name ?: "")
    }
    /** What you've put down yourself: chests with things in them, beds, benches. Several of the same, side by side, are one place. */
    private fun mine(ref: Ref, list: List<Building>, out: MutableList<Spot>) {
        val seen = ArrayList<Spot>()
        for ((k, id) in g.marks) { val (x, y, z) = Game.unpack(k); if (id == B.HEARTH || id == B.WELL || id == B.CAMPFIRE || g.dist2(x + 0.5f, z + 0.5f, ref.cx, ref.cz) > ref.r * ref.r) continue
            var name = g.markName(id); var about = "Something you use."
            if (id == B.CHEST) { val c = g.chests[k]; val n = c?.let { c1 -> (0 until c1.size).count { c1.counts[it] > 0 } } ?: 0; if (n == 0) continue
                val top = HashMap<Int, Int>(); for (i in 0 until c!!.size) if (c.counts[i] > 0) top[c.ids[i]] = (top[c.ids[i]] ?: 0) + c.counts[i]
                about = "Holds " + top.entries.sortedByDescending { it.value }.take(3).joinToString(", ") { I.name(it.key).lowercase() } + (if (top.size > 3) ", and more." else "."); name = "Chest" }
            else if (id == B.BED) about = "Sleep here, and wake here." else if (id == B.WAYSTONE) { name = g.waystoneName(x, z).ifEmpty { "Waystone" }; about = "Step from here to any other Waystone you've woken." }
            // what stands inside one of the town's own buildings belongs to the building
            else if (list.any { it.done && x >= it.x && z >= it.z && x < it.x + it.plan.footW(it.rot) && z < it.z + it.plan.footD(it.rot) }) continue
            if (seen.any { it.name == name && abs(it.cx - x - 0.5f) + abs(it.cz - z - 0.5f) < 4.5f }) continue
            seen += Spot(name, about, g.markIcon(id), Sort.YOURS, x.toFloat(), z.toFloat(), 1f, 1f, x + 0.5f, z + 1.6f, if (id == B.WAYSTONE) 50 else if (id == B.CHEST) 20 else 16) }
        out += seen
    }
    /** Whatever you could get into and leave by. */
    private fun rides(ref: Ref, out: MutableList<Spot>) {
        fun ride(name: String, about: String, icon: String, x: Float, z: Float) { if (g.dist2(x, z, ref.cx, ref.cz) < ref.r * ref.r) out += Spot(name, about, icon, Sort.TRAVEL, x - 1.5f, z - 1.5f, 3f, 3f, x, z, 72) }
        if (g.voyage.parkedHere) ride("Your ship", "Ready when you are.", "▲", g.voyage.x, g.voyage.z)
        if (g.sky.built && !g.aloft) ride("Your airship", "Tied up and waiting.", "✈", g.sky.x, g.sky.z)
        if (g.skim.built && !g.skim.flying) ride("Your skimmer", "Quick, and only a little frightening.", "➤", g.skim.x, g.skim.z)
        for (b in g.boats) if (b !== g.riding) ride("Your boat", "It floats.", "◡", b.x, b.z)
    }
    private fun person(n: Npc, ref: Ref): Spot? {
        val m = g.mobs.firstOrNull { it.npc === n && !it.dead }; val x = m?.x ?: ref.cx; val z = m?.z ?: ref.cz; val dear = g.love.close(n)
        return Spot(n.name, (g.army.of(n)?.title ?: n.trade.title) + (if (dear) ", and dear to you." else ".") + (if (m == null) " Indoors somewhere: they'll come to the door." else ""), if (dear) "♥" else "●", Sort.PEOPLE, x - 0.5f, z - 0.5f, 1f, 1f, x, z, if (dear) 48 else 4, m != null, n)
    }
    private fun alien(ref: Ref, out: MutableList<Spot>): City {
        val st = ref.site!!; val p = g.worlds.planet!!; val s = p.soc!!; val plan: CityPlan = st.plan!!; val era = g.peoples.era(p); var n = 0
        for (l in plan.lots) { if (l.from > era) continue; n++
            val (name, sort, icon, rank) = when (l.job) {
                Use.HALL -> A("The Hall", Sort.SERVICES, "♛", 95); Use.MARKET -> A("Market", Sort.SHOPS, "❖", 80); Use.TEMPLE -> A("Temple", Sort.SERVICES, "✦", 70); Use.FORGE -> A("Forge", Sort.WORK, "⚒", 60)
                Use.TOWER -> A("Watchtower", Sort.GUARD, "♜", 35); Use.GARDEN -> A("Garden", Sort.GREEN, "❀", 40); Use.FIELD -> A("Fields", Sort.GREEN, "❦", 15); Use.LENS -> A("Star glass", Sort.SERVICES, "☆", 65)
                Use.STATUE -> A("Statue", Sort.GREEN, "◆", 45); Use.INN -> A("Inn", Sort.SHOPS, "♨", 75); else -> A("House", Sort.HOMES, "⌂", 6) }
            val about = when (l.job) { Use.HALL -> "Where to find ${if (st.k == 0 && st.type == Planet.CITY) s.leader else "whoever's in charge"}."; Use.MARKET -> "Where they do their buying and selling."; Use.TEMPLE -> "Go in quietly."; Use.FORGE -> "Where they make things."; Use.TOWER -> "Somebody's always up there."; Use.LENS -> "For looking a very long way off."; Use.INN -> "Something to eat, and somebody to talk to."; Use.GARDEN, Use.STATUE -> "A good place to sit."; Use.FIELD -> "What they live on."; else -> "Somebody lives here." }
            val x = (st.x + l.x - l.half).toFloat(); val z = (st.z + l.z - l.half).toFloat(); val d = l.half + 2
            out += Spot(name, about, icon, sort, x, z, l.half * 2f + 1f, l.half * 2f + 1f, st.x + l.x + l.fx * d + 0.5f, st.z + l.z + l.fz * d + 0.5f, rank) }
        rides(ref, out); return City(ref, out, emptyList(), -1, n)
    }
    private data class A(val name: String, val sort: Sort, val icon: String, val rank: Int)

    /** Takes you there: along the streets if you're in the same town, and by the pillar of light if you aren't. */
    fun go(s: Spot) { if (s.npc != null) g.love.find(s.npc) else g.way.to(s.name, s.gx, s.gz) }

    /** The ground covered by whatever building stands on a spot, if one does: x0, z0, x1, z1. */
    fun around(x: Int, z: Int): IntArray? {
        for (b in g.towns.buildings()) { if (b.plan.w < 3 || x < b.x || z < b.z) continue; val w = b.plan.footW(b.rot); val d = b.plan.footD(b.rot); if (x < b.x + w && z < b.z + d) return intArrayOf(b.x, b.z, b.x + w, b.z + d) }
        val p = g.worlds.planet ?: return null; if (p.soc == null) return null; val era = g.peoples.era(p)
        for (st in p.sites) { val pl = st.plan ?: continue; if (abs(x - st.x) > st.r + 6 || abs(z - st.z) > st.r + 6) continue; for (l in pl.lots) if (l.from <= era && abs(x - st.x - l.x) <= l.half && abs(z - st.z - l.z) <= l.half) return intArrayOf(st.x + l.x - l.half, st.z + l.z - l.half, st.x + l.x + l.half + 1, st.z + l.z + l.half + 1) }
        return null
    }

    companion object {
        /** Not places: things between places. */
        private val signA = listOf("Copper", "Crooked", "Sleepy", "Laughing", "Lucky", "Drowned", "Second", "Golden", "Hungry", "Quiet", "Merry", "Last", "Painted")
        private val signB = listOf("Kettle", "Goose", "Lantern", "Badger", "Anchor", "Spoon", "Moon", "Candle", "Ram", "Barrel", "Raven")
        private val green = listOf("Lark", "Willow", "Lantern", "Fiddler's", "Apple", "Founders'", "Moonbloom", "Linden", "Sparrow", "Bell", "Weaver's", "Clover", "Kite", "Rowan")
        val plain = setOf(Plan.PATH, Plan.WALL, Plan.PALISADE, Plan.LAMP, Plan.SKYLAMP)
        private val open = setOf(Plan.PARK, Plan.PLAZA, Plan.PAD, Plan.MONUMENT, Plan.WAYGATE, Plan.STARGATE, Plan.CARAVAN, Plan.MARKET, Plan.WELL)
        val looks: Map<Plan, Triple<Sort, String, Int>> = HashMap<Plan, Triple<Sort, String, Int>>().apply {
            fun p(s: Sort, icon: String, rank: Int, vararg l: Plan) { for (q in l) put(q, Triple(s, icon, rank)) }
            p(Sort.SHOPS, "●", 58, Plan.SHOP); p(Sort.SHOPS, "❖", 88, Plan.MARKET); p(Sort.SHOPS, "♨", 86, Plan.TAVERN)
            p(Sort.SERVICES, "♛", 94, Plan.TOWNHALL); p(Sort.SERVICES, "✚", 90, Plan.HOSPITAL); p(Sort.SERVICES, "✎", 74, Plan.SCHOOL); p(Sort.SERVICES, "✎", 76, Plan.ACADEMY); p(Sort.SERVICES, "✦", 78, Plan.SHRINE)
            p(Sort.SERVICES, "?", 66, Plan.RIDDLEHALL); p(Sort.SERVICES, "▥", 64, Plan.MUSEUM); p(Sort.SERVICES, "◯", 64, Plan.STADIUM); p(Sort.SERVICES, "☆", 68, Plan.OBSERVATORY); p(Sort.SERVICES, "✉", 70, Plan.EMBASSY); p(Sort.SERVICES, "◎", 34, Plan.WELL)
            p(Sort.SERVICES, "◷", 56, Plan.CLOCKTOWER); p(Sort.SERVICES, "✦", 80, Plan.SPIRE); p(Sort.SERVICES, "▼", 82, Plan.DEEPGATE); p(Sort.SERVICES, "✦", 40, Plan.WEATHERSPIRE); p(Sort.SERVICES, "✉", 38, Plan.SIGNAL)
            p(Sort.TRAVEL, "❍", 84, Plan.WAYGATE); p(Sort.TRAVEL, "❍", 84, Plan.STARGATE); p(Sort.TRAVEL, "⇄", 83, Plan.UNDERTRAIN, Plan.MAGLEV); p(Sort.TRAVEL, "➤", 62, Plan.SKYPORT); p(Sort.TRAVEL, "✈", 63, Plan.SKYDOCK)
            p(Sort.TRAVEL, "▲", 60, Plan.PAD); p(Sort.TRAVEL, "✺", 73, Plan.STARHARBOR); p(Sort.TRAVEL, "▣", 67, Plan.CARAVAN); p(Sort.TRAVEL, "▲", 57, Plan.HANGAR); p(Sort.TRAVEL, "⇡", 61, Plan.ELEVATOR)
            p(Sort.WORK, "⚒", 72, Plan.WORKSHOP); p(Sort.WORK, "⚒", 71, Plan.FORGEHALL); p(Sort.WORK, "▣", 69, Plan.STOREHOUSE); p(Sort.WORK, "✱", 44, Plan.FACTORY, Plan.REFINERY, Plan.GOLEMWORKS, Plan.ALCHEMY, Plan.GATHERWORKS)
            p(Sort.WORK, "✱", 32, Plan.REACTOR, Plan.POWERHOUSE, Plan.WINDTOWER, Plan.LEYWELL)
            p(Sort.HOMES, "⌂", 8, Plan.CABIN, Plan.HOUSE, Plan.TENT); p(Sort.HOMES, "⌂", 9, Plan.TALLHOUSE); p(Sort.HOMES, "♥", 92, Plan.HOMESTEAD); p(Sort.HOMES, "▯", 26, Plan.SKYTOWER); p(Sort.HOMES, "▯", 42, Plan.ARCOLOGY)
            p(Sort.GREEN, "❀", 36, Plan.PARK); p(Sort.GREEN, "❀", 37, Plan.GLASSHOUSE); p(Sort.GREEN, "❀", 41, Plan.SKYISLE); p(Sort.GREEN, "◆", 35, Plan.PLAZA); p(Sort.GREEN, "★", 46, Plan.MONUMENT); p(Sort.GREEN, "❦", 14, Plan.FARM); p(Sort.GREEN, "❦", 18, Plan.PASTURE)
            p(Sort.GUARD, "♜", 22, Plan.WATCHTOWER); p(Sort.GUARD, "♜", 24, Plan.TURRET); p(Sort.GUARD, "✦", 43, Plan.SHIELDSPIRE); p(Sort.GUARD, "†", 75, Plan.ARMORY); p(Sort.GUARD, "▣", 50, Plan.OUTPOST)
        }
    }
}
