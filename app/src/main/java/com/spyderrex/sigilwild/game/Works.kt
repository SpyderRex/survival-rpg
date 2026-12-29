package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import com.spyderrex.sigilwild.engine.WorldGen
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** What can lie under the ground (or grow on it, or roll along the bottom of a river): what it gives in a day, the town it takes to work it, and what the works are called as they grow. */
enum class Ore(val title: String, val give: List<Pair<Int, Int>>, val color: Long, val level: Int, val forms: List<String>, val sign: String) {
    STONE("good stone", listOf(B.COBBLE to 34, B.STONE_BRICK to 20, B.SAND to 14, B.GRAVEL to 5, B.CLAY to 5, I.FLINT to 3), 0xB8B4ACL, 2, listOf("Quarry", "Steam-shovel quarry", "Great quarry", "Golem quarry"), "The rock here splits in straight lines, as if it had been waiting to be asked."),
    TIMBER("timber", listOf(B.LOG to 20, B.PLANKS to 36, I.STICK to 14, B.TIMBER to 6), 0x9A6E3AL, 2, listOf("Sawpit", "Steam sawmill", "Great sawmill", "Singing sawmill"), "Tall, straight, and more of it than anyone could use. They'll plant two for every one."),
    COAL("coal", listOf(I.COAL to 24), 0x3A3A46L, 2, listOf("Coal diggings", "Steam-shovel pit", "Bucket-wheel pit", "Golem pit"), "Black dust in the grass, and black stone under that."),
    IRON("iron", listOf(I.IRON to 14), 0xB0603AL, 2, listOf("Iron shaft", "Steam-wound mine", "Deep mine", "Singing deep"), "The stream runs red here, and a compass won't make up its mind."),
    COPPER("copper and tin", listOf(I.BRASS_INGOT to 8), 0x4AA88AL, 3, listOf("Copper diggings", "Steam-shovel pit", "Bucket-wheel pit", "Golem pit"), "Green stains down the rock, and a taste of pennies in the air."),
    RIVER("river gold", listOf(I.GOLD to 2, I.SILVER to 22, B.SAND to 18, B.CLAY to 8, B.GRAVEL to 6), 0xFFD050L, 3, listOf("Gold pans", "Paddle dredge", "Bucket dredge", "Leviathan"), "Something in the shallows winked at the sun."),
    OIL("oil", listOf(I.CRUDE to 10), 0x2A2430L, 3, listOf("Hand-dug well", "Derrick", "Oil field", "Deep field"), "A black pool with a rainbow on it, and no birds."),
    GAS("natural gas", listOf(I.GAS to 10), 0x8AC8E8L, 4, listOf("Capped vent", "Gas well", "Gas field", "Deep field"), "A small blue flame, burning on bare stone. It's been lit since before there were people to light it."),
    AETHER("aether", listOf(I.AETHER to 5, I.GLIMMER to 4), 0x7AE8FFL, 3, listOf("Ley spring", "Ley tap", "Ley crown", "Ley cathedral"), "Your hair stands up. The stones hum one note, very low, all together."),
    FISHERY("fish", listOf(I.RAW_FISH to 22, I.KELP to 8, I.SHELL to 3), 0x7AB8D8L, 2, listOf("Fishing nets", "Fishing station", "Great fishery", "Singing fishery"), "The water's so full of fish here that it can't lie flat."),
    SEAOIL("oil under the sea", listOf(I.CRUDE to 20), 0x5A5068L, 4, listOf("Drilling barge", "Oil rig", "Great platform", "Golem platform"), "There's a rainbow on the water, and it isn't going anywhere."),
    SEAGAS("gas under the sea", listOf(I.GAS to 20), 0x8AC8E8L, 4, listOf("Tapping barge", "Gas rig", "Great platform", "Golem platform"), "Bubbles, coming up in a line, as if something down there were counting."),
    SEAMETAL("sea-floor metal", listOf(I.IRON to 10, I.BRASS_INGOT to 4, I.GOLD to 1, I.STAR_METAL to 1, I.PEARL to 1), 0xC8A070L, 4, listOf("Dredging barge", "Sea-floor harvester", "Great harvester", "Golem harvester"), "The floor's covered in black lumps like potatoes, and every one of them is metal.");
    /** Out on the water: it takes a harbor to get there. */
    val sea get() = this == FISHERY || this == SEAOIL || this == SEAGAS || this == SEAMETAL
    val pit get() = this == STONE || this == COAL || this == COPPER
    /** How far across the works are, from the middle out. */
    fun reach(stage: Int) = if (pit) intArrayOf(8, 9, 12, 15, 15)[stage] else if (this == RIVER) 6 else 9
}

/** One place with something in it. owner: 0 nobody's, 1 yours, 2 and up another realm's (its number, and two). stage: 0 not started, then 1 to 4. */
class Dig(val id: Int, val ore: Ore, val x: Int, val z: Int, val rich: Int, val y: Int, val axis: Float, val no: Int) {
    @Volatile var known = false; @Volatile var owner = 0; @Volatile var stage = 0; @Volatile var work = 0f; @Volatile var guard = 0
    /** Another realm has half of what comes out (its number, and one). */
    @Volatile var share = 0; @Volatile var laid = 0; var since = 0; var road = 0
    val cx get() = x + 0.5f; val cz get() = z + 0.5f; val mine get() = owner == 1; val key get() = 8_000_000_000L + id
    val name: String get() = Works.names[ore.ordinal].let { (when (no / it.size) { 0 -> ""; 1 -> "New "; 2 -> "Far "; 3 -> "Upper "; else -> "Little " }) + it[no % it.size].removePrefix(if (no >= it.size) "The " else "").removePrefix(if (no >= it.size) "Old " else "") }
    val form: String get() = ore.forms[(stage - 1).coerceIn(0, 3)]
    val yield get() = 0.8f + rich * 0.25f
}

/** A dam across a river, and the lake behind it. */
class Dam(val id: Int, val x: Int, val z: Int, val axis: Float, val level: Int, val pool: Int, val span: Int) {
    @Volatile var work = 0f; @Volatile var done = false; @Volatile var laid = false; var jobs: List<IntArray>? = null; @Volatile var cells: Set<Long> = emptySet(); var ends = 0
    val cx get() = x + 0.5f; val cz get() = z + 0.5f; val power get() = 26 + (pool - level) * 10 + span
    val name: String get() = listOf("The Long Step", "Otter's Despair", "The Big Quiet", "Lantern Dam", "The Patient Wall")[id % 5]
}

/** Someone's coming for a place of yours, at dusk. */
class Raid(val dig: Int, val realm: Int, val n: Int, val day: Int)

/**
 * What's in the ground, and who gets it out. Your people look for it, dig for it, and build bigger and bigger machines to do the digging;
 * they dam rivers, light the towns, and make things out of what comes up. It all goes to the Yard, which every town of yours can draw on.
 * Other realms want it too.
 */
class Works(private val g: Game) {
    companion object {
        val names = listOf(
            listOf("Plumb Hill", "The Square Mile", "Old Shoulder", "The Chessboard", "Gannet's Edge"), listOf("Kingswood", "The Tall Company", "Hobb's Stand", "The Whispering Mile", "Longshadow"),
            listOf("Old Soot", "Widow's Seam", "The Grumbler", "Little Dragon", "Blackapple", "Ember Hole"), listOf("Red Annie", "The Long Drop", "Hammerfall", "Rustwater", "Deep Martha", "The Patience"),
            listOf("Penny Bottom", "Green Kettle", "The Verdigris", "Kettle's End", "Bellmetal"), listOf("Winking Bend", "Fool's Elbow", "The Shallows", "Goldtooth", "Miller's Luck"),
            listOf("The Black Spring", "Greasy Tom", "Old Slow", "Midnight Pool", "Tarkettle"), listOf("The Blue Candle", "Whistling Jack", "The Long Breath", "Saint's Kettle", "Hush"),
            listOf("The Hum", "Seven Notes", "Starwell", "The Low Choir", "Morning Glass"),
            listOf("Silver Ground", "The Larder", "Gannet Bank", "Aunt's Purse", "The Boiling"), listOf("Black Tide", "Old Molasses", "The Slick", "Kraken's Inkwell"), listOf("The Kettle", "Bubble Row", "The Sneeze", "Whistle Deep"), listOf("Potato Field", "The Button Box", "Marble Run", "Pebble Bank"))
        val need = floatArrayOf(0.5f, 1.4f, 3f, 4.5f)
        val times = floatArrayOf(0f, 1f, 2f, 4f, 7f)
        /** What's near a first town, and how far off to start looking for it. */
        private val near = listOf(Ore.STONE to 205, Ore.COAL to 225, Ore.TIMBER to 210, Ore.IRON to 245, Ore.RIVER to 200, Ore.OIL to 290, Ore.COPPER to 280, Ore.AETHER to 310, Ore.GAS to 340, Ore.COAL to 420, Ore.IRON to 460, Ore.OIL to 480, Ore.RIVER to 400, Ore.GAS to 540, Ore.STONE to 520, Ore.COPPER to 560, Ore.AETHER to 580, Ore.TIMBER to 520, Ore.OIL to 700, Ore.COAL to 720)
        /** What the Yard will hold of any one thing. The rest is sold. */
        const val FULL = 3000
        private val worth = mapOf(I.COAL to 0.3f, I.IRON to 1.2f, I.BRASS_INGOT to 2f, I.CRUDE to 1.2f, I.GAS to 1.2f, I.FUEL to 2f, I.PLASTIC to 2f, I.STEEL to 3f, I.CIRCUIT to 9f, I.GOLD to 30f, I.AETHER to 6f, I.GLIMMER to 3f, I.STAR_METAL to 6f, I.STARFUEL to 4f)
        fun pack(x: Int, z: Int) = (x.toLong() shl 32) or (z.toLong() and 0xffffffffL)
    }
    val digs = CopyOnWriteArrayList<Dig>(); val dams = CopyOnWriteArrayList<Dam>()
    /** Everything that's come out of the ground and hasn't been used yet: one great heap, shared by every town of yours on this world. */
    val yard = Inventory(48)
    @Volatile var raid: Raid? = null
    private val letters = java.util.ArrayDeque<Dialog>(); fun news(): Dialog? = letters.poll()
    private val r get() = g.rnd
    val here get() = !g.worlds.away
    /** How far along your best town is. */
    val level get() = max(g.stat("town_level"), Settlement.level(g))
    val mine get() = digs.filter { it.mine && it.stage > 0 }
    fun dig(id: Int) = digs.firstOrNull { it.id == id }

    // ------------------------------------------------------------------ the Yard
    fun put(id: Int, n0: Int) {
        if (n0 <= 0) return; var n = n0; val had = yard.count(id); if (id != I.SILVER && had + n > FULL) { val over = had + n - FULL; n -= over; val s = (over * (worth[id] ?: 0.1f)).toInt(); if (s > 0) put(I.SILVER, s) }
        if (n <= 0) return; for (i in 0 until yard.size) if (yard.ids[i] == id && yard.counts[i] > 0) { yard.counts[i] += n; return }
        for (i in 0 until yard.size) if (yard.counts[i] <= 0) { yard.ids[i] = id; yard.counts[i] = n; yard.meta[i] = 0; yard.wear[i] = 0; return }
    }
    internal fun take(id: Int, n: Int): Int { val k = min(n, yard.count(id)); if (k > 0) yard.remove(id, k); return k }
    /** Can you get at it from where you are? */
    val open get() = (here && g.atCamp() || g.frontier.stores) && (0 until yard.size).any { yard.counts[it] > 0 }
    fun fetch(id: Int) {
        if (!open) { g.say("The Yard's gates are in your towns, and on your space stations. Go to one of them and you can take what you like."); return }
        val k = min(I.def(id).stack, yard.count(id)); if (k <= 0) return; val left = g.inv.add(id, k); if (left == k) { g.say("Your pack is full."); return }; yard.remove(id, k - left); g.sound(Sfx.PICKUP); g.say("+${k - left} ${I.name(id)}")
    }
    /** What a place gives in a day, as things stand. */
    fun daily(d: Dig): List<Pair<Int, Int>> {
        if (d.stage <= 0) return emptyList(); val p = if (d.stage >= 2) power.coerceIn(0.4f, 1f) else 1f; val m = (if (g.peoples.knows(com.spyderrex.sigilwild.engine.Art.ROCKSONG)) 1.34f else 1f) * times[d.stage] * d.yield * p * min(1.6f, 1f + golems * 0.03f) * (if (d.share > 0) 0.5f else 1f)
        return d.ore.give.map { it.first to max(1, (it.second * m).toInt()) }
    }
    fun makes(id: Int): Int = if (!here) 0 else mine.sumOf { d -> daily(d).filter { it.first == id }.sumOf { it.second } }
    /** Everything that comes in on an ordinary day, most first. */
    fun income(): List<Pair<Int, Int>> { val m = LinkedHashMap<Int, Int>(); for (d in mine) for ((id, n) in daily(d)) m.merge(id, n, Int::plus); return m.entries.sortedByDescending { it.value }.map { it.key to it.value } }

    // ------------------------------------------------------------------ light and power
    private fun all() = g.buildings + g.towns.others.flatMap { it.buildings }
    private fun n(p: Plan) = all().count { it.plan == p && it.done }
    @Volatile var made = 0; @Volatile var used = 0; private var countAt = 0L; @Volatile var golems = 0; private var fires = 0
    /** One when there's enough for everything, less when there isn't. */
    val power: Float get() { count(); return if (used <= 0) 1f else made / used.toFloat() }
    val short: Boolean get() { count(); return made < used + 8 }
    private fun count(now: Boolean = false) {
        val t = System.nanoTime(); if (!now && t - countAt < 1_500_000_000L) return; countAt = t; if (!here) return
        val a = HashMap<Plan, Int>(); for (b in all()) if (b.done) a.merge(b.plan, 1, Int::plus); fun k(p: Plan) = a[p] ?: 0
        val fuel = yard.count(I.COAL) / 8 + yard.count(I.GAS) / 4 + yard.count(I.CRUDE) / 4; fires = min(k(Plan.POWERHOUSE), fuel); golems = k(Plan.GOLEMWORKS) * 4
        made = k(Plan.WINDTOWER) * 8 + fires * 30 + k(Plan.LEYWELL) * 22 + k(Plan.REACTOR) * 60 + dams.filter { it.done }.sumOf { it.power } + g.frontier.power() + (if (g.peoples.knows(com.spyderrex.sigilwild.engine.Art.COLDFIRE)) 40 else 0)
        used = mine.sumOf { intArrayOf(0, 0, 4, 9, 14)[it.stage] } + k(Plan.FACTORY) * 8 + k(Plan.REFINERY) * 6 + k(Plan.ELEVATOR) * 30 + k(Plan.SKYTOWER) + k(Plan.ARCOLOGY) * 4 + k(Plan.MAGLEV) * 3 + k(Plan.UNDERTRAIN) * 2 + k(Plan.GOLEMWORKS) * 4 + k(Plan.WEATHERSPIRE) * 4 + k(Plan.SIGNAL) * 2 + k(Plan.STADIUM) * 2 + k(Plan.HOSPITAL) + k(Plan.SHOP) / 4
        if (made > g.stat("power_made")) g.stats["power_made"] = made
    }
    /** How much quicker everyone builds with the lights on and somebody to do the carrying. */
    val pace: Float get() = if (!here) 1f else (if (made > 0 && power >= 1f) 1.25f else 1f) * min(1.6f, 1f + golems * 0.03f)

    // ------------------------------------------------------------------ where things lie
    private var tick = 4f; private var tries = 0; private val placed = HashMap<Long, Int>()
    private fun flat(ore: Ore, x: Int, z: Int): FloatArray? {
        val gen = g.world.gen; fun d(a: Float, b: Float) = g.dist2(a, b, x.toFloat(), z.toFloat())
        // the quick questions first
        if (ore == Ore.RIVER) { if (gen.waterLevel(x, z) <= 0) return null } else { val h = gen.height(x, z); if (h < 34 || h > 74 || gen.waterLevel(x, z) > 0) return null }
        if (g.hasHome && d(g.homeX.toFloat(), g.homeZ.toFloat()) < 195f * 195f || g.towns.others.any { d(it.cx, it.cz) < 175f * 175f } || g.towns.free.values.any { d(it.town.cx, it.town.cz) < 110f * 110f } || g.realms.all.any { it.placed && d(it.x.toFloat(), it.z.toFloat()) < 125f * 125f } || g.realms.beasts.any { it.placed && d(it.x.toFloat(), it.z.toFloat()) < 75f * 75f } || digs.any { d(it.cx, it.cz) < 95f * 95f } || dams.any { d(it.cx, it.cz) < 80f * 80f }) return null
        if (gen.grottos.hill(x, z, 24f) || Sanctum.near(g.seed, x, z) != null || Dungeon.at(g.seed, x, z, gen) != null) return null
        if (ore == Ore.RIVER) {
            val wl = gen.waterLevel(x, z); if (wl <= 0) return null; for (k in 0 until 12) if (gen.waterLevel((x + cos(k * 0.5236f) * 4).roundToInt(), (z + sin(k * 0.5236f) * 4).roundToInt()) != wl) return null
            var ba = 0f; var bl = 0; for (k in 0 until 12) { val a = k * 0.2618f; var l = 0; for (s in intArrayOf(-1, 1)) { var q = 4; while (q < 26 && (-3..3 step 3).all { o -> gen.waterLevel((x + cos(a) * q * s - sin(a) * o).roundToInt(), (z + sin(a) * q * s + cos(a) * o).roundToInt()) == wl }) { q += 2; l += 2 } }; if (l > bl) { bl = l; ba = a } }
            return if (bl < 10) null else floatArrayOf(wl.toFloat(), ba) }
        val h = gen.height(x, z); if (h < 34 || h > 74 || gen.waterLevel(x, z) > 0) return null; val R = if (ore.pit) 18 else 11; val most = if (ore.pit) 6 else 3; var bad = 0
        for (dz in -R..R step 3) for (dx in -R..R step 3) { if (dx * dx + dz * dz > R * R) continue; val wl = gen.waterLevel(x + dx, z + dz); val q = gen.height(x + dx, z + dz); if (wl > 0 || q <= Chunk.SEA) return null; if (abs(q - h) > most && ++bad > (if (ore.pit) 14 else 4)) return null; if (g.roads.on(x + dx, z + dz) || g.folk.touched(x + dx, z + dz, q + 1)) return null }
        return if (bad > (if (ore.pit) 14 else 4)) null else floatArrayOf(h.toFloat(), 0f)
    }
    private fun lay(ore: Ore, x: Int, z: Int, s: FloatArray): Dig { val id = (digs.maxOfOrNull { it.id } ?: 0) + 1; val n = names[ore.ordinal].size; val have = digs.count { it.ore == ore }; return Dig(id, ore, x, z, r.nextInt(3), s[0].toInt(), s[1], have / n * n + (have % n + g.homeSeed.mod(n)) % n).also { digs.add(it) } }
    /** Puts things in the ground around your towns, and around everyone else's, a little at a time. True if it did any looking. */
    fun settle(): Boolean {
        val m = g.towns.main() ?: return false
        fun look(key: Long, hx: Float, hz: Float, ore: Ore, from: Int, claim: (Dig) -> Unit = {}): Boolean {
            val k = tries++; val a = (g.homeSeed % 628) / 100f + (key % 97) * 0.37f + (placed[key] ?: 0) * 2.4f + k * 0.7f; val d = from + k * 2.2f; val x = (hx + cos(a) * d).roundToInt(); val z = (hz + sin(a) * d).roundToInt()
            if (ore == Ore.TIMBER && k < 60 && g.world.gen.biome(x, z) != Biome.FOREST) return true
            if (!g.world.gen.grottos.known(x, z) && g.ahead.ask("dig $x $z") { g.world.gen.grottos.hill(x, z, 24f) } == null) { tries--; return true }
            val s = flat(ore, x, z); if (s != null) { claim(lay(ore, x, z, s)); placed.merge(key, 1, Int::plus); tries = 0 } else if (k > 260) { placed.merge(key, 1, Int::plus); tries = 0 }; return true }
        val got = placed[0L] ?: 0; if (got < near.size) return look(0L, m.cx, m.cz, near[got].first, near[got].second)
        for (q in g.realms.all) if (q.placed) { val c = placed[q.key] ?: 0; if (c < 2) return look(q.key, q.x + 0.5f, q.z + 0.5f, listOf(Ore.IRON, Ore.COAL, Ore.AETHER, Ore.OIL, Ore.STONE, Ore.COPPER)[(q.id * 2 + c * 3) % 6], 130) { if (!q.joined) { it.owner = q.id + 2; it.stage = 1 + c % 2 } else it.known = true } }
        for (t in g.towns.others) { val c = placed[t.key] ?: 0; if (c < 4) return look(t.key, t.cx, t.cz, Ore.entries[(((t.key ushr 7) + c * 2) % 9).toInt().let { if (it < 0) it + 9 else it }], 185) }
        return afloat(m)
    }
    /** And under the water, once there's a sea to look in: a few good places on its shelf, where the floor can still be reached by a leg. */
    private fun afloat(m: Towns.Seat): Boolean {
        val b = g.world.gen.seas.near ?: return false; val c = placed[SEA] ?: 0; val want = listOf(Ore.FISHERY, Ore.SEAOIL, Ore.SEAMETAL, Ore.SEAGAS, Ore.FISHERY, Ore.SEAOIL, Ore.SEAMETAL, Ore.SEAGAS); if (c >= want.size) return false; val k = tries++; val gen = g.world.gen
        val a0 = kotlin.math.atan2(m.cz - b.z, m.cx - b.x); val a = a0 + (if (k % 2 == 0) 1 else -1) * (k * 0.06f + (c % 3) * 0.5f); val d = b.r * (0.97f - (k % 9) * 0.05f); val x = (b.x + cos(a) * d).roundToInt(); val z = (b.z + sin(a) * d).roundToInt()
        fun deep(px: Int, pz: Int): Int { val w = gen.waterLevel(px, pz); return if (w <= 0) -1 else w - gen.bed(px, pz) }
        val ok = deep(x, z) in 9..26 && listOf(9 to 9, -9 to 9, 9 to -9, -9 to -9, 12 to 0, -12 to 0, 0 to 12, 0 to -12).all { (ox, oz) -> deep(x + ox, z + oz) in 5..28 } && digs.none { g.dist2(it.cx, it.cz, x.toFloat(), z.toFloat()) < 105f * 105f } && gen.seas.specials(b).none { g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat()) < 60f * 60f } && g.sea.port.mine.none { g.dist2(it.cx, it.cz, x.toFloat(), z.toFloat()) < 85f * 85f }
        if (ok) { lay(want[c], x, z, floatArrayOf(b.level.toFloat(), 0f)); placed.merge(SEA, 1, Int::plus); tries = 0 } else if (k > 240) { placed.merge(SEA, 1, Int::plus); tries = 0 }; return true
    }
    private val SEA = -77L

    // ------------------------------------------------------------------ finding it
    private fun found(d: Dig, how: String) {
        if (d.known) return; d.known = true; g.bump("fields_found"); g.gainXp(15); g.sound(Sfx.CHIME)
        val m = g.towns.main(); val where = if (m != null) ", ${sqrt(g.dist2(m.cx, m.cz, d.cx, d.cz)).toInt()} paces ${g.dirName(d.cx - m.cx, d.cz - m.cz)} of ${m.name}" else ""
        g.say("$how ${d.ore.title}, at ${d.name}$where."); g.kin.tell("${d.ore.title.replaceFirstChar { it.uppercase() }} has been found at ${d.name}.")
        g.tip("works", "There's something under the ground here, and your people will want it. Once your home is a village, they'll start digging by themselves, and their machines get bigger as the town does. Everything goes to the Yard, and you can craft and build with it from any of your towns. The Works page in the Journal shows it all."); g.saveRequested = true
    }
    /** The rod in your hand leans toward the nearest thing nobody's found. */
    fun seek() {
        if (!here) { g.say("The rod turns in a slow circle. It doesn't know this ground."); return }; if (g.underground) { g.say("It points at everything, down here."); return }
        val p = g.player; val d = digs.filter { !it.known }.minByOrNull { g.dist2(it.cx, it.cz, p.x, p.z) }; g.sound(Sfx.CHIME, pitch = 0.8f)
        if (d == null) { g.say("The rod lies still. Everything for a long way round has been found."); return }; val far = sqrt(g.dist2(d.cx, d.cz, p.x, p.z))
        for (k in 1..14) g.particles.add(Particle(p.x + (d.cx - p.x) / far * k * 0.5f, p.y + 1.3f, p.z + (d.cz - p.z) / far * k * 0.5f, 0f, 0.15f, 0f, 1.2f + k * 0.05f, 0xFFFFD870.toInt(), 0.09f, -0.1f, true))
        if (far < 60f) found(d, "The rod dives at the ground, and nearly takes you with it:") else { g.guideTo("whatever the rod can feel", d.cx, d.cz); g.say("The rod leans ${g.dirName(d.cx - p.x, d.cz - p.z)}, and pulls. Something's there, about ${far.toInt()} paces off.") }
    }
    /** What a town's own prospectors turn up in a day. */
    private fun prospect() {
        if (level < 2 || !g.folk.on) return; val far = 250f + level * 95f + (if (n(Plan.SIGNAL) > 0) 500f else 0f); val seats = g.towns.others.map { it.cx to it.cz } + (if (g.hasHome) listOf(g.homeX + 0.5f to g.homeZ + 0.5f) else emptyList())
        fun d(q: Dig) = seats.minOfOrNull { g.dist2(it.first, it.second, q.cx, q.cz) } ?: 1e12f
        val few = digs.count { it.known && it.owner <= 1 } < 2 + level * 2; if (!few && r.nextFloat() > 0.35f) return
        if (g.sea.port.best > 0 && r.nextFloat() < 0.6f) digs.filter { !it.known && it.ore.sea }.minByOrNull { d(it) }?.let { found(it, "The boats are in, and they've found"); return }
        digs.filter { !it.known && it.owner <= 1 && !it.ore.sea }.minByOrNull { d(it) }?.takeIf { d(it) < far * far }?.let { found(it, if (n(Plan.SIGNAL) > 0) "The Signal Tower has heard something under the ground:" else "Your prospectors are back, and very pleased with themselves. They've found") }
    }
    /** You pay, and somebody goes to look today. */
    fun send() {
        val cost = 40; if (digs.none { !it.known && it.owner <= 1 }) { g.say("There's nothing left to find for a long way round."); return }; if (g.stat("prospect") == g.day) { g.say("They're already out looking. Try again tomorrow."); return }
        if (g.craftHave(I.SILVER) < cost) { g.say("Prospectors want $cost silver, and sandwiches."); return }; g.takeForCraft(I.SILVER, cost); g.stats["prospect"] = g.day; val m = g.towns.main() ?: return
        digs.filter { !it.known && it.owner <= 1 && (!it.ore.sea || g.sea.port.best > 0) }.minByOrNull { g.dist2(it.cx, it.cz, m.cx, m.cz) }?.let { found(it, "It took them an hour. They've found") }
    }

    // ------------------------------------------------------------------ digging
    private val most get() = intArrayOf(0, 0, 2, 4, 7, 10, 14, 18, 22)[level.coerceIn(0, 8)] + (if (g.sea.port.best > 0) 2 + g.sea.port.best else 0)
    fun top(d: Dig): Int = if (level < d.ore.level || d.ore.sea && g.sea.port.best == 0) 0 else if (level < 3) 1 else if (level < 5) 2 else if (level < 6 || golems == 0) 3 else 4
    /** Why a place isn't getting any bigger. */
    fun waits(d: Dig): String? = if (d.stage >= 4) null else if (d.stage < top(d)) null else if (d.ore.sea && g.sea.port.best == 0) "It needs a harbor." else if (level < d.ore.level) "It needs a ${Settlement.levels[d.ore.level]}." else when (d.stage) { 1 -> "Bigger machines come with a Town."; 2 -> "The giant machines come with an Aether City."; else -> if (level < 6) "The next step comes with a Metropolis." else "The next step needs a Golem Works." }
    private fun crews() = 1 + min(4, g.towns.people() / 30)
    /** Which places are being worked on just now. */
    fun busy(): List<Dig> = digs.filter { it.mine && it.stage < top(it) }.sortedWith(compareBy({ it.stage }, { -it.work }, { it.ore.ordinal })).take(crews())
    /** So many days of it. */
    fun grow(days: Float) {
        if (!here || level < 2 || !g.folk.on) return
        if (digs.count { it.mine } < most) { val m = g.towns.main(); if (m != null) { val have = digs.filter { it.mine }.groupingBy { it.ore }.eachCount(); digs.filter { it.known && it.owner == 0 && it.ore.level <= level && (!it.ore.sea || g.sea.port.best > 0) }.minByOrNull { (have[it.ore] ?: 0) * 900f + sqrt(g.dist2(it.cx, it.cz, m.cx, m.cz)) }?.let { claim(it) } } }
        val pace = (0.8f + g.towns.people() / 70f) * this.pace
        for (d in busy()) { d.work += days * pace; if (d.work >= need[d.stage]) up(d) }
        for (q in dams) if (!q.done) { q.work += days * pace; if (q.work >= 3f) finished(q) }
        if (level >= 3 && dams.size < min(3, level - 2) && dams.all { it.done }) seekDam()
    }
    fun claim(d: Dig) { if (d.owner != 0) return; d.owner = 1; d.stage = 0; d.work = 0f; d.since = g.day; g.say("Your people have staked out ${d.name}. ${d.ore.forms[0]} to follow."); g.saveRequested = true }
    /** One size bigger. */
    fun up(d: Dig) {
        d.work = 0f; d.stage++; g.sound(Sfx.QUEST); g.gainXp(12 * d.stage); if (d.stage == 1) g.bump("works_open"); if (d.stage == 3) g.bump("works_giant"); if (d.ore == Ore.OIL && d.stage == 2) g.bump("oil_struck")
        val out = daily(d).take(2).joinToString(" and ") { "${it.second} ${I.name(it.first)}" }
        g.say(when (d.stage) { 1 -> "${d.name} is open: ${d.form.lowercase()}, $out a day."; 2 -> if (d.ore == Ore.OIL) "They've struck oil at ${d.name}! It took an hour to find everyone's hats." else "Machines at ${d.name}: ${g.towns.article(d.form.lowercase())} now, $out a day."; 3 -> "The great machine at ${d.name} is running. You can feel it from the road. $out a day."; else -> "Golems have come to work at ${d.name}. They wave. $out a day." })
        g.kin.tell("${d.name}: ${d.form.lowercase()}."); g.saveRequested = true
        if (d.stage == 1) g.tip("works2", "Your people are mining for you now. What they dig goes to the Yard, and counts as yours whenever you're in one of your towns: you can craft and build with it, or take it out on the Works page in the Journal. You needn't swing a pick again, unless you like to.")
        if (d.stage == 3) g.tip("giant", "One of your works has a giant machine now. It's worth going to see: it's on the map.")
    }
    fun price(d: Dig) = 60 + d.stage * 110
    /** Silver makes most things happen by lunchtime. */
    fun hurry(d: Dig) {
        if (!d.mine || d.stage >= top(d)) { waits(d)?.let { g.say(it) }; return }; val c = price(d); if (g.craftHave(I.SILVER) < c) { g.say("Extra crews would cost $c silver."); return }; g.takeForCraft(I.SILVER, c); g.sound(Sfx.COINS); up(d)
    }
    fun watch(d: Dig) { if (d.guard >= 3) { g.say("There's hardly room to dig for guards already."); return }; val c = 50 + d.guard * 50; if (g.craftHave(I.SILVER) < c) { g.say("A watch at ${d.name} would cost $c silver."); return }; g.takeForCraft(I.SILVER, c); d.guard++; g.sound(Sfx.COINS); g.say("There's a watch at ${d.name} now, and they've already got a fire going."); g.saveRequested = true }
    fun stop(d: Dig) { val q = g.realms.all.getOrNull(d.share - 1) ?: return; d.share = 0; g.realms.feel(q, -12); g.say("${q.name} has been told. They took it as you'd expect.") }

    // ------------------------------------------------------------------ dams
    @Volatile private var searching = false; private var tired = -9
    private fun seekDam() {
        if (searching || tired == g.day) return; val gen = g.world.gen; val world = g.world; val seats = (g.towns.others.map { it.cx to it.cz } + (if (g.hasHome) listOf(g.homeX + 0.5f to g.homeZ + 0.5f) else emptyList())); if (seats.isEmpty()) return
        searching = true; tired = g.day; val s = seats[dams.size % seats.size]; val old = dams.toList(); val stay = digs.map { it.cx to it.cz }
        val walls = HashSet<Long>(); for (b in g.towns.buildings()) for (z in b.z - 2..b.z + b.plan.footD(b.rot) + 1) for (x in b.x - 2..b.x + b.plan.footW(b.rot) + 1) walls += pack(x, z); for (k in g.marks.keys) { val (x, _, z) = Game.unpack(k); for (dz in -3..3) for (dx in -3..3) walls += pack(x + dx, z + dz) }
        val go = { val f = runCatching { Damming.find(g, world, gen, s.first.toInt(), s.second.toInt(), walls, stay, old) }.getOrNull()
            g.post { q -> searching = false; if (f != null && q.world === world) { val d = Dam((dams.maxOfOrNull { it.id } ?: -1) + 1, f.x, f.z, f.axis, f.level, f.pool, f.span); d.jobs = f.jobs; d.cells = f.cells; d.ends = f.ends; dams.add(d); g.say("Your people have found a place for a dam, and are arguing happily about it."); g.kin.tell("Work begins on a dam: ${d.name}."); g.saveRequested = true } } }
        if (g.roads.inline) go() else Thread({ go() }, "dams").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }
    private fun finished(q: Dam) { q.done = true; g.bump("dams"); g.sound(Sfx.FANFARE); g.gainXp(80); val m = g.towns.main(); g.say("${q.name} is finished! There's a lake behind it, and ${q.power} power coming off it."); g.kin.tell("${q.name} is finished. Everyone went to look at the lake."); g.tip("dam", "Your people have dammed a river. It makes power, day and night, for nothing. It's on your map" + (if (m != null) ", ${sqrt(g.dist2(m.cx, m.cz, q.cx, q.cz)).toInt()} paces ${g.dirName(q.cx - m.cx, q.cz - m.cz)} of ${m.name}" else "") + ". You can walk along the top."); g.saveRequested = true }
    /** For tests: a dam, now. */
    fun damNow(): Dam? { if (dams.none { !it.done }) { tired = -9; seekDam(); g.runPosted() }; return dams.lastOrNull()?.also { if (!it.done) finished(it) } }
    fun flooded(x: Int, z: Int): Boolean { for (d in dams) if (d.done && abs(d.x - x) < 64 && abs(d.z - z) < 64 && pack(x, z) in d.cells) return true; return false }
    /** No tree grows through a mine. */
    fun bare(x: Int, z: Int): Boolean { for (d in digs) if (d.stage > 0 && d.ore != Ore.RIVER) { val q = d.ore.reach(d.stage) + 4; val dx = d.x - x; val dz = d.z - z; if (dx * dx + dz * dz < q * q) return true }; for (d in dams) if (d.done && abs(d.x - x) < 64 && abs(d.z - z) < 64) for (oz in -3..3 step 3) for (ox in -3..3 step 3) if (pack(x + ox, z + oz) in d.cells) return true; return false }
    fun clearOf(x: Int, z: Int): Boolean { for (d in digs) if (d.stage > 0 && d.ore != Ore.RIVER) { val q = d.ore.reach(d.stage); val dx = d.x - x; val dz = d.z - z; if (dx * dx + dz * dz < q * q) return true }; return flooded(x, z) }

    // ------------------------------------------------------------------ a morning's work
    /** A day that went by while the game was shut: the digging and the building, and none of the quarrels. */
    fun pass() { if (!g.hasHome && g.towns.others.isEmpty()) return; count(true); produce(); if (here) { prospect(); grow(1f) } }
    fun holdOff(n: Int) { raid = raid?.let { Raid(it.dig, it.realm, it.n, it.day + n) }; quiet += n }
    fun dawn(days: Int = 1) {
        if (!g.hasHome && g.towns.others.isEmpty()) return
        val k = min(days, 40)
        for (q in 0 until k) { count(true); produce(); if (here) { prospect(); if (k > 1) grow(1f) } }
        if (here) { rivals(days); if (days == 1 && mine.isNotEmpty() && g.day % 4 == 0) { val b = income().take(3).joinToString(", ") { "${it.second} ${I.name(it.first)}" }; g.say("The Yard takes in $b, and more, every day.") } }
    }
    private fun produce() {
        for (d in mine) { for ((id, n) in daily(d)) put(id, n); if (d.share > 0) g.realms.all.getOrNull(d.share - 1)?.let { if (it.mood < 60 && g.day % 2 == 0) it.mood++ } }
        // what the fires ate
        var f = fires; while (f > 0) { f--; if (yard.count(I.GAS) >= 4) take(I.GAS, 4) else if (yard.count(I.COAL) >= 8) take(I.COAL, 8) else take(I.CRUDE, 4) }
        val p = power.coerceIn(0.3f, 1f); fun times(k: Int) = (k * p).toInt()
        repeat(n(Plan.REFINERY)) { val c = take(I.CRUDE, times(16)); put(I.FUEL, c * 9 / 16); put(I.PLASTIC, c * 7 / 16); val v = take(I.GAS, times(8)); put(I.STARFUEL, v / 4) }
        repeat(n(Plan.FACTORY)) { val i = min(times(12), min(yard.count(I.IRON), yard.count(I.COAL))); take(I.IRON, i); take(I.COAL, i); put(I.STEEL, i * 2 / 3); val s = take(B.SAND, times(12)); put(B.GLASS, s * 3 / 4)
            if (yard.count(I.BRASS_INGOT) < 20) { val k = min(times(6), min(yard.count(I.IRON), yard.count(I.COAL))); take(I.IRON, k); take(I.COAL, k); put(I.BRASS_INGOT, k) }
            val c = min(times(4), min(max(0, yard.count(I.PLASTIC) - 12) / 2, min(yard.count(I.BRASS_INGOT), yard.count(I.GLIMMER)))); if (c > 0) { take(I.PLASTIC, c * 2); take(I.BRASS_INGOT, c); take(I.GLIMMER, c); put(I.CIRCUIT, c) }; put(I.SILVER, times(60)) }
        repeat(n(Plan.ALCHEMY)) { put(I.HEAL_DRAUGHT, 2); put(I.MANA_TONIC, 2); put(I.BANDAGE, 3) }; repeat(n(Plan.SKYISLE)) { put(I.WHEAT, 24); put(I.DUSKBERRY, 12); put(I.HONEYCAKE, 1) }
        repeat(n(Plan.MUSEUM)) { put(I.SILVER, 30 + min(200, g.stat("beasts") * 15 + g.stat("dams") * 10 + g.stat("realms_met") * 5 + g.stat("world_new") * 10)) }; if (n(Plan.ELEVATOR) > 0 && power >= 0.8f) { put(I.STAR_METAL, 5); put(I.STARFUEL, 4); put(I.STARGLASS, 2) }
        if (n(Plan.STADIUM) > 0 && g.day % 5 == 0) match()
    }
    private fun match() {
        put(I.SILVER, 140); val l = g.realms.all.filter { it.met && !it.war && !it.joined }; val q = l.randomOrNull(r); val a = r.nextInt(5); val b = r.nextInt(5)
        if (q == null) { g.say("A full house at the stadium: the bakers beat the smiths, $a to ${min(a, b)}."); return }; q.mood = min(100, q.mood + 4); g.say("At the stadium: ${g.townName()} $a, ${q.seat} $b. " + (if (a > b) "They were very good about it." else if (a < b) "You were very good about it." else "They're calling it the best draw anyone's ever seen."))
    }

    // ------------------------------------------------------------------ other people want it too
    private var quiet = 0
    private fun realm(d: Dig) = g.realms.all.getOrNull(d.owner - 2)
    private fun col(q: Realm) = 0xFF000000 or q.color
    private fun rivals(days: Int) {
        val w = g.realms; if (level < 3 || w.all.any { !it.placed }) return; val open = w.all.filter { !it.joined }; if (open.isEmpty()) return
        for (d in digs) { val q = realm(d); if (q != null && q.joined) { d.owner = 1; d.known = true }; if (q != null && !q.joined && d.stage < 3 && r.nextFloat() < 0.04f * days) { d.stage++; q.might += 6 } }
        // somebody else gets there first
        if (g.day % 6 == 1) { val q = open.random(r); val seats = g.towns.others.map { it.cx to it.cz } + (if (g.hasHome) listOf(g.homeX + 0.5f to g.homeZ + 0.5f) else emptyList()); if (digs.count { it.owner == q.id + 2 } < 4) digs.filter { d -> d.owner == 0 && !d.ore.sea && seats.none { g.dist2(it.first, it.second, d.cx, d.cz) < 400f * 400f } }.minByOrNull { g.dist2(it.cx, it.cz, q.x.toFloat(), q.z.toFloat()) }?.takeIf { g.dist2(it.cx, it.cz, q.x.toFloat(), q.z.toFloat()) < 760f * 760f }?.let { d -> d.owner = q.id + 2; d.stage = 1; if (d.known && q.met) { g.say("${q.name} has put a fence around ${d.name}, and is digging the ${d.ore.title} there."); g.kin.tell("${q.name} has taken ${d.name}.") } } }
        // and they quarrel with each other over it
        if (r.nextFloat() < 0.07f) { val d = digs.filter { it.owner >= 2 && it.known }.randomOrNull(r); val q = d?.let { realm(it) }; val o = open.filter { it !== q && it.met }.randomOrNull(r); if (d != null && q != null && o != null && !o.ally) { val won = r.nextInt(q.might + o.might) < o.might; if (won) d.owner = o.id + 2; val s = "${o.name} and ${q.name} have fought over the ${d.ore.title} at ${d.name}. ${(if (won) o else q).short.replaceFirstChar { it.uppercase() }} ${if (won) "has it now" else "held on to it"}."; g.say(s); g.kin.tell(s) } }
        if (letters.isNotEmpty() || raid != null || g.day < quiet) return
        val foe = open.filter { it.war && it.calm <= g.day + 3 }.randomOrNull(r); val sites = mine.filter { it.stage >= 1 && !it.ore.sea }; if (sites.isEmpty()) return
        if (foe != null && w.peril && g.difficulty > 0 && r.nextFloat() < 0.4f) { quiet = g.day + 4; come(sites.random(r), foe, true); return }
        if (r.nextFloat() > 0.3f) return; val q = open.filter { it.met && !it.war }.randomOrNull(r) ?: return; quiet = g.day + 4 + r.nextInt(3)
        if (q.mood >= 30 || q.trade && r.nextBoolean() || !w.peril || g.difficulty == 0) order(q) else demand(sites.filter { it.share == 0 }.maxByOrNull { it.stage * 10 + r.nextInt(25) } ?: return, q)
    }
    /** An honest offer. */
    private fun order(q: Realm) {
        val (id, n) = listOf(I.COAL, I.IRON, I.CRUDE, I.GAS, I.FUEL, I.STEEL, B.STONE_BRICK, B.PLANKS, I.BRASS_INGOT, I.CIRCUIT).filter { yard.count(it) >= 30 }.randomOrNull(r)?.let { it to min(400, yard.count(it) / 3).coerceAtLeast(20) } ?: return
        val pay = max(30, (n * (worth[id] ?: 0.5f) * 1.6f).toInt())
        letters += Dialog("An order from ${q.seat}", "Three wagons, all empty, and a clerk with a list.\n\n\"${q.ruler} would like ${I.many(n, id)}, if you've any to spare. We'd give you $pay silver, and we'd remember it.\"\n\n(There are ${yard.count(id)} in the Yard.)", listOf("Load them up" to { z: Game -> z.dialog = null; if (take(id, n) == n) { put(I.SILVER, pay); w(q, 9); g.sound(Sfx.COINS); g.bump("orders"); g.say("The wagons go home low on their springs. $pay silver is in the Yard.") } }, "We need it ourselves" to { z: Game -> z.dialog = null; g.say("The clerk crosses something out, and goes home with three empty wagons.") }), col(q))
    }
    private fun w(q: Realm, n: Int) = g.realms.feel(q, n)
    /** A less honest one. */
    private fun demand(d: Dig, q: Realm) {
        val pay = 60 + d.stage * 50; val how = listOf("There's a map with it. On the map, ${d.name} has been colored in.", "They've sent a surveyor, a lawyer, and a very large man who isn't introduced.", "The letter begins \"As you must be aware\", which is never good.")[r.nextInt(3)]
        letters += Dialog("${q.name} wants ${d.name}", "$how\n\n\"The ${d.ore.title} at ${d.name} runs under our hills as well as yours,\" it says. \"We'd call half of it fair. We'd call all of it fairer.\"\n\n(Sharing halves what ${d.name} sends you, and makes a friend. If you refuse, they may come and take it.)", listOf(
            "Half each, then" to { z: Game -> z.dialog = null; d.share = q.id + 1; w(q, 20); g.bump("shared"); g.sound(Sfx.CHIME); g.say("There are two flags at ${d.name} now, and one very long table."); g.kin.tell("${d.name} is shared with ${q.name}.") },
            "Will $pay silver settle it?" to { z: Game -> z.dialog = null; if (g.craftHave(I.SILVER) >= pay) { g.takeForCraft(I.SILVER, pay); w(q, 8); g.sound(Sfx.COINS); g.say("It will, for now.") } else { g.say("You haven't $pay silver. They noticed you checking."); w(q, -6) } },
            "It's ours. All of it" to { z: Game -> z.dialog = null; w(q, -14); if (r.nextFloat() < 0.75f) come(d, q, false) else g.say("They roll the map up again. You haven't heard the last of it.") }), col(q))
    }
    private fun come(d: Dig, q: Realm, war: Boolean) {
        val day = if (war) g.day else g.day + 1; raid = Raid(d.id, q.id, (8 + d.stage * 4 + q.might / 14).coerceIn(10, 34), day); val s = "${q.name} is on the way to ${d.name}. They'll be there by dusk${if (day > g.day) " tomorrow" else ""}."; g.say(s); g.kin.tell(s); g.saveRequested = true
        letters += Dialog("Word from ${d.name}", "The foreman's boy has run the whole way.\n\n\"${q.name}! ${raid!!.n} of them, with wagons. The wagons are empty. They'll be at ${d.name} by dusk${if (day > g.day) " tomorrow" else ""}.\"\n\n(Be at ${d.name} at dusk, and you'll fight beside its watch. If you aren't there, they'll hold it, or they won't. A watch can be hired on the Works page, and golems count.)", listOf("I'll be there" to { z: Game -> z.dialog = null; g.guideTo(d.name, d.cx, d.cz) }, "Call the banners" to { z: Game -> z.dialog = null; g.realms.call() }, "They'll manage" to { z: Game -> z.dialog = null }), col(q))
        g.tip("raid", "Somebody means to take one of your works. Nobody who works there is ever hurt. If it's lost, you can go and take it back.")
    }
    val coming: String? get() = raid?.takeIf { it.day <= g.day }?.let { q -> dig(q.dig)?.let { "${g.realms.all[q.realm].short.replaceFirstChar { c -> c.uppercase() }} reaches ${it.name} at dusk" } }
    private fun strength(d: Dig) = 40 + d.guard * 35 + d.stage * 8 + golems * 4 + g.realms.mine() / 4
    private fun dusk() {
        val q = raid ?: return; if (q.day > g.day || q.day == g.day && g.time < 0.68f || g.realms.field != null) return; val d = dig(q.dig); val w = g.realms.all[q.realm]; if (d == null || !d.mine) { raid = null; return }
        if (q.day == g.day && !g.underground && !g.dead && !g.aloft && g.dist2(d.cx, d.cz, g.player.x, g.player.z) < 80f * 80f) { if (g.dialog != null) return; raid = null; battle(d, w, q.n, true); return }
        raid = null; done(d, w, r.nextInt(strength(d) + q.n * 4) < strength(d), true)
    }
    private fun battle(d: Dig, q: Realm, n: Int, ours: Boolean) {
        val help = 2 + (if (ours) d.guard * 3 else 0) + min(4, golems) + (if (g.realms.called) min(10, g.realms.muster()) else 0); g.sound(Sfx.DRUMS); g.say(if (ours) "${q.name} has come for ${d.name}!" else "\"To arms!\" somebody shouts, from inside the shed.")
        g.realms.begin(Field("The fight for ${d.name}", d.cx, d.cz, q.color, n, help, g.levelHere() + 1, false, null, listOf(MobType.SOLDIER)) { won -> done(d, q, won, ours) }.also { val a = r.nextFloat() * 6.283f; it.dir[0] = cos(a); it.dir[1] = sin(a) })
    }
    private fun done(d: Dig, q: Realm, won: Boolean, ours: Boolean) {
        g.mobs.removeAll { it.npc?.town == -d.key }
        if (won) { g.bump("fields_won"); g.gainXp(50); g.sound(Sfx.VICTORY); q.might = max(25, q.might - 14); if (q.war) q.score = min(100, q.score + 18); if (ours) { put(I.SILVER, 40 + q.might / 2); g.say("${d.name} holds. ${q.name} goes home with its wagons as empty as they came."); g.kin.tell("${d.name} was held against ${q.name}.") } else { d.owner = 1; d.known = true; d.since = g.day; d.guard = 1; g.say("${d.name} is yours, and so is everything in it."); g.kin.tell("You took ${d.name} from ${q.name}.") } }
        else if (ours) { d.owner = q.id + 2; d.guard = 0; d.share = 0; if (q.war) q.score = max(-100, q.score - 12); g.sound(Sfx.HURT, pitch = 0.6f); g.say("${q.name} has taken ${d.name}. Your people walked home, and they're furious. Go and talk to whoever's in charge there now, and you can take it back."); g.kin.tell("${q.name} has taken ${d.name}.") }
        else g.say("You fall back from ${d.name}. The ${d.ore.title} isn't going anywhere.")
        g.saveRequested = true
    }

    // ------------------------------------------------------------------ who you'll meet there
    private val crew = HashMap<Int, List<Npc>>()
    private fun staff(d: Dig) = crew.getOrPut(d.id * 10 + d.owner) { val q = kotlin.random.Random(d.id * 91 + d.owner * 7 + g.homeSeed); List(2 + min(2, d.stage)) { k -> val e = Npcs.make(q); e.hutBuilt = true; e.town = -d.key; e.wantN = 0; e.trade = if (k == 0) Trade.MASON else e.trade; e } }
    private fun people(d: Dig, far: Float) {
        if (d.stage <= 0 || far > 52f * 52f || g.realms.field != null || g.underground) return; val q = realm(d); if (q != null && q.war) return
        for (n in staff(d)) if (g.mobs.none { it.npc === n && !it.dead }) { val a = (n.look % 628) / 100f; if (d.ore.sea) { if (d.laid < d.stage) continue; val y = d.y + 1.1f + SeaWorks.deck(d.stage); val x = d.cx + (if (d.stage == 1) 0f else 1.5f) + cos(a) * 1.6f + (if (d.stage == 1) 3f else 2.5f); val z = d.cz + (if (d.stage == 1) 2.8f else 4.5f) * (if (n.look % 2 == 0) 1f else 0.8f); if (g.world.ready(floor(x).toInt(), floor(z).toInt())) g.mobs.add(Mob(MobType.SURVIVOR, x, y, z).also { it.npc = n; it.homeX = x; it.homeZ = z; it.coat = d.ore.color; it.helm = true; it.sitting = true }); continue }; val rr = d.ore.reach(d.stage) + 2.5f + n.look % 3; val x = d.cx + cos(a) * rr; val z = d.cz + sin(a) * rr; if (!g.world.ready(floor(x).toInt(), floor(z).toInt())) continue
            val m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; it.homeX = d.cx; it.homeZ = d.cz; it.coat = q?.color ?: d.ore.color; it.helm = true }; if (!Sense.ground(g.world, x, z)) { val s = Sense.dry(g.world, m, x, m.y, z); m.x = s[0]; m.y = s[1]; m.z = s[2] }; g.mobs.add(m) }
        for (m in g.mobs) { if (m.npc?.town != -d.key || m.dead) continue; m.hp = m.maxHp; if (!d.ore.sea && r.nextFloat() < 0.14f) for (k in 0 until 5) { val a = r.nextFloat() * 6.283f; val rr = d.ore.reach(d.stage) + 1.5f + r.nextFloat() * 3f; val x = d.cx + cos(a) * rr; val z = d.cz + sin(a) * rr; if (Sense.ground(g.world, x, z)) { m.goalX = x; m.goalZ = z; m.goalR = 1.6f; m.hasGoal = true; break } } }
    }
    fun at(town: Long): Dig? = if (town > -8_000_000_000L) null else digs.firstOrNull { it.key == -town }
    fun talk(n: Npc) {
        val d = at(n.town) ?: return; val boss = staff(d).firstOrNull()?.name == n.name; val q = realm(d); val o = ArrayList<Pair<String, (Game) -> Unit>>(); val out = daily(d).joinToString(", ") { "${it.second} ${I.name(it.first)}" }
        if (!boss) { g.say("\"${listOf("Mind the edge. We don't, and look at us.", "You get used to the noise. What?", "My mother wanted me to be a poet. I said, have you seen the size of that machine?", "It's honest work, and there's a shed.", "They let me drive it on Tuesdays.", "Is it lunch? It feels like lunch.")[(n.look + n.talks) % 6]}\""); return }
        if (q != null) {
            val price = 300 + d.stage * 260
            if (q.mood >= 20) o += "Would ${q.name} sell it? ($price silver)" to { z: Game -> z.dialog = null; if (g.craftHave(I.SILVER) < price) g.say("They'd want $price silver, and they'd want to see it.") else { g.takeForCraft(I.SILVER, price); d.owner = 1; d.known = true; w(q, 4); g.mobs.removeAll { it.npc?.town == -d.key }; g.sound(Sfx.COINS); g.say("Hands are shaken, hats are swapped, and ${d.name} is yours."); g.saveRequested = true } }
            o += "This belongs to us now" to { z: Game -> z.dialog = Dialog("Take ${d.name}?", "About ${8 + d.stage * 4 + q.might / 16} of them would have something to say about it. ${q.name} won't forgive it quickly.\n\nWhoever's with you will fight. If you've called the banners, they'll come.", listOf("Take it" to { v: Game -> v.dialog = null; w(q, if (q.war) 0 else -30); g.mobs.removeAll { it.npc?.town == -d.key }; battle(d, q, 8 + d.stage * 4 + q.might / 16, false); if (!q.war && q.mood <= -60 && g.realms.peril) g.realms.war(q, false) }, "Perhaps not" to { v: Game -> v.dialog = null }), 0xFFFF7A6A) }
            o += "Good day to you" to { z: Game -> z.dialog = null }
            g.dialog = Dialog("${n.name}, foreman", "\"${d.name}? It's ${q.short.replaceFirstChar { it.uppercase() }}'s. Has been since the fence went up. ${d.form}. Don't lean on anything.\"\n\n(${q.name}: ${q.word}.)", o, col(q)); return }
        if (d.stage < top(d)) o += "Could it be bigger? (${price(d)} silver)" to { z: Game -> z.dialog = null; hurry(d) }
        if (d.guard < 3) o += "Keep a watch here (${50 + d.guard * 50} silver)" to { z: Game -> z.dialog = null; watch(d) }
        if (d.share > 0) o += "I want all of it back" to { z: Game -> z.dialog = null; stop(d) }
        o += "Carry on" to { z: Game -> z.dialog = null }
        g.dialog = Dialog("${n.name}, foreman of ${d.name}", "\"${listOf("She's running sweet today. Listen to that. No, that. That's the good noise.", "We found a boot at forty feet. Just the one. We've put it back.", "Everything you need's in the Yard already. We only come up for tea.", "You used to do this with a pick, they tell me. By yourself. In the dark. Why?")[n.talks % 4]}\"\n\n${d.form}. It sends $out to the Yard every day." + (waits(d)?.let { " $it" } ?: "") + (if (d.guard > 0) " There's a watch of ${d.guard * 3}." else "") + (if (d.share > 0) " Half goes to ${g.realms.all[d.share - 1].name}." else "") + (if (d.stage >= 2 && power < 1f) " It's short of power, and running slow." else ""), o, 0xFF000000 or d.ore.color.let { if (it == 0x3A3A46L || it == 0x2A2430L) 0xC8A060L else it })
    }
    /** The counter at the bottom of something your people have built. */
    fun desk(b: Building) {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); fun bye(s: String) { o += s to { z: Game -> z.dialog = null } }; count(true); val line = "\n\n(Power: $made made, $used wanted.)"
        when (b.plan) {
            Plan.WEATHERSPIRE -> { val today = g.stat("weather_ask") == g.day; if (!today) for ((t, k) in listOf("Sunshine, please" to Weather.CLEAR, "A good soft rain" to Weather.RAIN, "Snow, if you have it" to Weather.SNOW, "Something with thunder in it" to Weather.STORM, "A bit of mist" to Weather.FOG)) o += t to { z: Game -> z.dialog = null; z.stats["weather_ask"] = z.day; z.askWeather(k) }; bye("I'll take it as it comes"); g.dialog = Dialog("The weather desk", if (today) "\"One a day,\" says the clerk. \"It's in a very delicate state.\"" else "There's a form. Somebody has drawn a small cloud on it.\n\n\"What sort of afternoon would you like?\"", o, 0xFF9AD8F0) }
            Plan.MUSEUM -> { bye("Lovely"); val l = listOf("the Great Beasts you've beaten" to g.stat("beasts"), "worlds you've stood on" to g.stat("world_new"), "sanctums opened" to g.stat("sanctum"), "battles won" to g.stat("battles_won") + g.stat("fields_won"), "dams" to g.stat("dams"), "towns" to g.towns.allTowns()).filter { it.second > 0 }; g.dialog = Dialog("The museum", "It's cool in here, and it echoes.\n\n" + (if (l.isEmpty()) "Most of the cases are empty. \"We're optimistic,\" says the curator." else "In the cases: " + l.joinToString(", ") { "${it.first} (${it.second})" } + ".") + "\n\nThere's a whole room about you. In the painting you're riding a horse. You've never owned a horse.", o, 0xFFE8E0D0) }
            Plan.STADIUM -> { bye("Good luck to everybody"); g.dialog = Dialog("The stadium", "The next game is " + (if (g.day % 5 == 0) "today" else "in ${5 - g.day % 5} day${if (5 - g.day % 5 == 1) "" else "s"}") + ". Other realms send teams, and they like you a little better every time, whoever wins.\n\nSomebody is painting the lines again. They're not straight. They've never been straight.", o, 0xFF9AE08A) }
            Plan.ALCHEMY -> { if (g.stat("brew") != g.day) o += "May I have today's?" to { z: Game -> z.dialog = null; z.stats["brew"] = z.day; z.give(I.HEAL_DRAUGHT, 1); z.give(I.MANA_TONIC, 1); z.say("\"One's for the body and one's for the will. The green one's for the drains.\"") }; bye("I'll hold my breath"); g.dialog = Dialog("The Alchemists' Hall", "Something's boiling. Something else is boiling in a different direction.\n\n\"Don't touch that,\" they say, before you've decided to.\n\n(Two drafts, two tonics and three bandages go to the Yard every morning.)", o, 0xFFC8A8FF) }
            Plan.SIGNAL -> { o += "Is there anything out there?" to { z: Game -> z.dialog = null; digs.filter { !it.known && it.owner <= 1 }.minByOrNull { g.dist2(it.cx, it.cz, b.cx, b.cz) }?.takeIf { g.stat("listened") != g.day }?.let { g.stats["listened"] = g.day; found(it, "There, under the crackle:") } ?: g.say("Only weather, and somebody's radio play. Try tomorrow.") }; bye("Keep listening"); g.dialog = Dialog("The Signal Tower", "A person in very large headphones holds up one finger.\n\nYou wait. It might be about something under the ground. It might be about the cricket.", o, 0xFFFF9A8A) }
            else -> { bye("Carry on"); g.dialog = Dialog(b.plan.title, when (b.plan) { Plan.POWERHOUSE -> "It's hot, and it's loud, and the floor hums up through your boots.\n\nEach Power House burns 4 gas, or 8 coal, or 4 crude oil a day, whatever the Yard has most to spare of." + (if (fires < n(Plan.POWERHOUSE)) " There isn't enough to go round just now: ${n(Plan.POWERHOUSE) - fires} of them ${if (n(Plan.POWERHOUSE) - fires == 1) "is" else "are"} cold." else ""); Plan.REFINERY -> "\"Oil in there, fuel out here, and the lumpy bit goes round again until it's plastic.\"\n\nEvery day it takes up to 16 crude oil and 8 gas from the Yard, and puts back fuel, plastic and starfuel."; Plan.FACTORY -> "\"Mind the line! It doesn't stop. We've asked it.\"\n\nEvery day it turns iron and coal into steel, sand into glass, and plastic, brass and glimmer into Thinking Plates. You can use any of the workbenches yourself."; Plan.GOLEMWORKS -> "There's one on the slab, not quite finished. It opens an eye, sees you, and shuts it politely.\n\n(You have $golems golems. They make every mine and every building crew faster, and they'll stand their ground if anyone comes for your works.)"; Plan.ELEVATOR -> "The car goes up. You watch it until your neck hurts, and it's still going up.\n\n" + (if (power >= 0.8f) "Star metal, starfuel and starglass come down every morning." else "It isn't running: it needs more power than there is."); else -> "It goes down further than the bucket does. If you listen, somebody's singing, a long way under, very slowly." } + line, o, 0xFFE8C070) }
        }
    }
    /** For the ones worth a word when they're finished. */
    fun built(b: Building) {
        count(true); val t = when (b.plan) { Plan.WINDTOWER, Plan.POWERHOUSE, Plan.LEYWELL -> "Power! Your towns run on it now. When there's enough, everybody builds faster and the great machines run at full speed. When there isn't, the machines slow down, and your people will build more by themselves. The Works page in the Journal shows how much there is."
            Plan.GOLEMWORKS -> "Your golems are awake. There are four to each Golem Works: they make every mine and building crew faster, and they'll help defend your works."; Plan.WEATHERSPIRE -> "A Weather Spire! Go to the counter under it once a day, and choose the weather."; Plan.ELEVATOR -> "The Sky Elevator is finished. As long as it has power, star metal and starfuel come down it every morning."; Plan.SIGNAL -> "The Signal Tower can hear what's under the ground, a long way out. Ask at the bottom of it once a day."; Plan.SKYISLE -> "There's a hill floating over your town. The ladder's at the front."; else -> return }
        g.tip("built_${b.plan.name}", t)
    }

    // ------------------------------------------------------------------ putting it all into the world
    private val queue = java.util.ArrayDeque<IntArray>(); private var layAt = 0f; private var beat = 0f; private var grew = 0f; private var hum = 0f
    val laying get() = queue.isNotEmpty()
    private fun run(n: Int) { var k = n; var free = 3000; while (k-- > 0) { val j = queue.poll() ?: return; if (j[3] == B.AIR && free > 0 && g.world.ready(j[0], j[2]) && g.world.get(j[0], j[1], j[2]) == B.AIR) { free--; k++; continue }; when { j[3] == -3 -> for (y in j[1]..min(Chunk.H - 2, j[1] + 15)) if (g.world.ready(j[0], j[2])) g.roads.clear(j[0], y, j[2]); j[3] < 0 -> laidDone(j); j[3] == B.AIR -> g.roads.clear(j[0], j[1], j[2]); else -> g.folk.lay(j[0], j[1], j[2], j[3]) } } }
    private fun laidDone(j: IntArray) { if (j[3] == -1) dig(j[0])?.let { it.laid = j[1] } else dams.firstOrNull { it.id == j[0] }?.laid = true; g.saveRequested = true }
    fun flush() { while (queue.isNotEmpty()) run(5000) }
    /** Everything near you that's been built and isn't there yet. */
    fun raise(reach: Float = 170f) {
        if (queue.isNotEmpty()) return; val p = g.player
        for (d in digs) if (d.stage > d.laid && g.dist2(d.cx, d.cz, p.x, p.z) < reach * reach) { queue.addAll(Layout.dig(g, d, d.stage)); queue += intArrayOf(d.id, d.stage, 0, -1); return }
        for (d in dams) if (d.done && !d.laid && g.dist2(d.cx, d.cz, p.x, p.z) < reach * reach) { val j = d.jobs; if (j == null) { if (!busyDam) refill(d); return }; queue.addAll(j); queue += intArrayOf(d.id, 0, 0, -2); return }
    }
    fun step(dt: Float) {
        blasts(dt); if (!here || g.deep.active || g.space.active || !g.started) return
        layAt += dt; if (layAt > 0.1f) { layAt = 0f; if (queue.isNotEmpty() && g.realms.field == null) { val j = queue.peek(); val seen = j[3] >= 0 && g.dist2(j[0].toFloat(), j[2].toFloat(), g.player.x, g.player.z) < 75f * 75f; run(if (seen) 40 else 260); if (seen && r.nextFloat() < 0.35f) { g.sound(if (j[3] == B.AIR) Sfx.ROCK_BREAK else Sfx.HAMMER, j[0].toFloat(), j[2].toFloat()); dust(j[0] + 0.5f, j[1] + 0.6f, j[2] + 0.5f, 5) } } }
        beat -= dt; if (beat <= 0f) { beat = 0.8f; raise(); val p = g.player; if (raid != null) dusk()
            for (d in digs) { val q = g.dist2(d.cx, d.cz, p.x, p.z); if (!d.known && q < 40f * 40f && !g.underground && !g.flying) { found(d, if (d.owner >= 2) "${realm(d)?.name ?: "Somebody"} is digging here for" else "${d.ore.sign} You've found"); if (d.owner == 0) g.pop(d.cx, d.y + 3f, d.cz, d.name, 0xFFFFE0A0.toInt()) }; if (q < 60f * 60f) people(d, q) else if (q < 160f * 160f) g.mobs.removeAll { it.npc?.town == -d.key } }
 }
        grew += dt; if (grew > 4f) { grow(grew / (g.dayLength * g.dayMul())); roads(); grew = 0f; if (digs.size > 3 && digs.none { it.known }) prospect() }
        tick -= dt; if (tick <= 0f) { tick = if (level >= 1 && settle()) 0.2f else 6f }
        hum -= dt; if (hum <= 0f) { hum = 2.6f + g.rnd.nextFloat() * 2f; digs.filter { it.stage >= 2 }.minByOrNull { g.dist2(it.cx, it.cz, g.player.x, g.player.z) }?.takeIf { g.dist2(it.cx, it.cz, g.player.x, g.player.z) < 38f * 38f && !g.underground }?.let { g.sound(intArrayOf(Sfx.DRILL, Sfx.STEAM, Sfx.HAMMER, Sfx.MINE)[g.rnd.nextInt(4)], it.cx, it.cz, 0.55f + it.ore.ordinal * 0.03f) } }
    }
    @Volatile private var busyDam = false
    private fun refill(q: Dam) { busyDam = true; val gen = g.world.gen; val go = { val f = runCatching { Damming.again(gen, q) }.getOrNull(); if (f != null) { q.cells = f.cells; q.ends = f.ends; q.jobs = f.jobs } else q.jobs = emptyList(); busyDam = false }; if (g.roads.inline) go() else Thread({ go() }, "lake").apply { isDaemon = true }.start() }
    private fun dust(x: Float, y: Float, z: Float, n: Int) { for (k in 0 until n) g.particles.add(Particle(x + r.nextFloat() - 0.5f, y, z + r.nextFloat() - 0.5f, r.nextFloat() * 2 - 1f, 1f + r.nextFloat(), r.nextFloat() * 2 - 1f, 0.8f, 0xFFB8AC98.toInt(), 0.09f, 3f)) }
    /** A road to each of the works, laid by the same people who lay all the others. */
    private fun roads() {
        val d = digs.firstOrNull { it.mine && !it.ore.sea && it.stage >= 1 && it.road <= g.day && it.road >= 0 && g.roads.all.none { q -> q.b == it.key } } ?: return; val seats = g.towns.others.map { Triple(it.key, it.x, it.z) } + (if (g.hasHome) listOf(Triple(Game.pack(g.homeX, g.homeY, g.homeZ), g.homeX, g.homeZ)) else emptyList())
        val t = seats.minByOrNull { g.dist2(it.second.toFloat(), it.third.toFloat(), d.cx, d.cz) } ?: return; if (g.roads.spur(t.first, d.key, t.second, t.third, d.x, d.z, d.ore.reach(4) + 4, "the road to ${d.name}") { ok -> d.road = if (ok) 0 else g.day + 6 }) d.road = g.day + 1
    }

    // ------------------------------------------------------------------ blasting
    private class Charge(val x: Int, val y: Int, val z: Int) { var t = 3.2f; var tick = 0f }
    private val charges = ArrayList<Charge>()
    /** Sets one where you're aiming. */
    fun charge(x: Int, y: Int, z: Int): Boolean {
        if (g.deep.active || Sanctum.near(g.seed, x, z) != null && y < Sanctum.FY + 12) { g.say("Not in here. Something would mind."); return false }
        if (g.towns.buildings().any { x in it.x - 5..it.x + it.plan.footW(it.rot) + 4 && z in it.z - 5..it.z + it.plan.footD(it.rot) + 4 }) { g.say("That's much too close to a building."); return false }
        charges += Charge(x, y, z); g.sound(Sfx.FUSE); g.sound(Sfx.BUZZ); g.say("Three."); g.tip("charge", "Stand well back! It goes off in three seconds, breaks rock and earth for a few paces around, and drops it all in your pack."); return true
    }
    private fun blasts(dt: Float) {
        val i = charges.iterator(); while (i.hasNext()) { val c = i.next(); val w = c.t.toInt(); c.t -= dt; if (c.t.toInt() != w && c.t > 0f) g.say(if (w == 3) "Two." else if (w == 2) "One." else "Fingers in ears."); c.tick -= dt; if (c.tick <= 0f) { c.tick = 0.09f; g.particles.add(Particle(c.x + 0.5f, c.y + 1.2f, c.z + 0.5f, r.nextFloat() - 0.5f, 1.5f, r.nextFloat() - 0.5f, 0.5f, 0xFFFFC040.toInt(), 0.08f, 3f, true)) }
            if (c.t <= 0f) { i.remove(); boom(c) } }
    }
    private fun boom(c: Charge) {
        val got = HashMap<Int, Int>(); val trees = ArrayList<IntArray>(); val p = g.player; g.sound(Sfx.EXPLODE, c.x.toFloat(), c.z.toFloat()); g.sound(Sfx.BOOM, c.x.toFloat(), c.z.toFloat(), 1.3f); g.shake = max(g.shake, 0.7f * (1f - min(1f, sqrt(g.dist2(p.x, p.z, c.x + 0.5f, c.z + 0.5f)) / 40f)))
        for (dy in -3..3) for (dz in -3..3) for (dx in -3..3) { if (dx * dx + dy * dy + dz * dz > 10) continue; val x = c.x + dx; val y = c.y + dy; val z = c.z + dz; if (y <= 1) continue; val b = g.world.get(x, y, z); if (b <= 0 || b == B.WATER || b == B.LAVA) continue; val d = B.def(b); if (!d.breakable || g.isEdit(x, y, z) || g.keepsafe(x, y, z, b) || g.roads.on(x, z)) continue
            if (g.timber.timber(x, y, z, b)) trees += intArrayOf(x, y, z); g.world.set(x, y, z, B.AIR); val q = if (d.drop == 0) b else d.drop; if (q > 0) got.merge(q, 1, Int::plus) }
        for (k in 0 until 40) { val a = r.nextFloat() * 6.283f; val v = 2f + r.nextFloat() * 6f; g.particles.add(Particle(c.x + 0.5f, c.y + 0.8f, c.z + 0.5f, cos(a) * v, 2f + r.nextFloat() * 6f, sin(a) * v, 1f + r.nextFloat() * 0.5f, if (k % 3 == 0) 0xFFFFB040.toInt() else 0xFF8A8078.toInt(), 0.16f, if (k % 3 == 0) 2f else 9f, k % 3 == 0)) }
        for ((id, n) in got.entries.sortedByDescending { it.value }.take(5)) g.give(id, n); for (t in trees) g.timber.cut(t[0], t[1], t[2], c.x + 0.5f, c.z + 0.5f); g.bump("blasts")
        for (m in g.mobs) if (!m.dead && m.type.hostile && g.dist2(m.x, m.z, c.x + 0.5f, c.z + 0.5f) < 25f && abs(m.y - c.y) < 4f) { m.hp -= 45 + g.level * 2; m.hurt = 0.4f; if (m.hp <= 0) g.kill(m) }
        if (g.dist2(p.x, p.z, c.x + 0.5f, c.z + 0.5f) < 12f && abs(p.y - c.y) < 4f) { g.hp = max(1f, g.hp - 22f); g.hurtFlashAsk = true; g.sound(Sfx.HURT); g.say("You were told about standing back.") }
    }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) {
        o.writeInt(1); val l = digs.toList(); o.writeInt(l.size); for (d in l) { o.writeInt(d.id); o.writeUTF(d.ore.name); o.writeInt(d.x); o.writeInt(d.z); o.writeInt(d.rich); o.writeInt(d.y); o.writeFloat(d.axis); o.writeInt(d.no); o.writeBoolean(d.known); o.writeInt(d.owner); o.writeInt(d.stage); o.writeFloat(d.work); o.writeInt(d.guard); o.writeInt(d.share); o.writeInt(d.laid); o.writeInt(d.since) }
        val m = dams.toList(); o.writeInt(m.size); for (d in m) { o.writeInt(d.id); o.writeInt(d.x); o.writeInt(d.z); o.writeFloat(d.axis); o.writeInt(d.level); o.writeInt(d.pool); o.writeInt(d.span); o.writeFloat(d.work); o.writeBoolean(d.done); o.writeBoolean(d.laid); val c = d.cells.toList(); o.writeInt(c.size); for (k in c) { o.writeByte((k shr 32).toInt() - d.x); o.writeByte(k.toInt() - d.z) } }
        val y = (0 until yard.size).filter { yard.counts[it] > 0 }; o.writeInt(y.size); for (i in y) { o.writeInt(yard.ids[i]); o.writeInt(yard.counts[i]) }
        val p = placed.toMap(); o.writeInt(p.size); for ((k, v) in p) { o.writeLong(k); o.writeInt(v) }; val q = raid; o.writeBoolean(q != null); if (q != null) { o.writeInt(q.dig); o.writeInt(q.realm); o.writeInt(q.n); o.writeInt(q.day) }; o.writeInt(quiet)
    }
    fun read(i: DataInputStream) {
        clear(); i.readInt(); repeat(i.readInt()) { val id = i.readInt(); val k = i.readUTF(); val d = Dig(id, Ore.entries.firstOrNull { it.name == k } ?: Ore.STONE, i.readInt(), i.readInt(), i.readInt(), i.readInt(), i.readFloat(), i.readInt()); d.known = i.readBoolean(); d.owner = i.readInt(); d.stage = i.readInt().coerceIn(0, 4); d.work = i.readFloat(); d.guard = i.readInt(); d.share = i.readInt(); d.laid = i.readInt(); d.since = i.readInt(); digs.add(d) }
        repeat(i.readInt()) { val d = Dam(i.readInt(), i.readInt(), i.readInt(), i.readFloat(), i.readInt(), i.readInt(), i.readInt()); d.work = i.readFloat(); d.done = i.readBoolean(); d.laid = i.readBoolean(); val c = HashSet<Long>(); repeat(i.readInt()) { val x = d.x + i.readByte(); val z = d.z + i.readByte(); c += pack(x, z) }; d.cells = c; dams.add(d) }
        repeat(i.readInt()) { val id = i.readInt(); put(id, i.readInt()) }; repeat(i.readInt()) { placed[i.readLong()] = i.readInt() }; raid = if (i.readBoolean()) Raid(i.readInt(), i.readInt(), i.readInt(), i.readInt()) else null; quiet = i.readInt()
    }
    fun clear() { digs.clear(); dams.clear(); for (i in 0 until yard.size) { yard.counts[i] = 0; yard.ids[i] = 0 }; placed.clear(); raid = null; letters.clear(); queue.clear(); crew.clear(); charges.clear(); tries = 0; quiet = 0; tired = -9; countAt = 0L; made = 0; used = 0; golems = 0 }
}
