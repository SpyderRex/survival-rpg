package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.floor

/** The kinds of world there are. Each is its own sort of strange; no two worlds of a kind share their colors, seas or creatures. */
enum class WorldKind(val title: String, val blurb: String, val gravity: Float, val air: Boolean, val heat: Int, val zones: List<String>) {
    HOME("Woven world", "Where you woke. Meadows, old forests and older stones.", 1f, true, 0, listOf("Meadowlands")),
    DUST("Barren moon", "Gray dust and craters under a black sky. No air at all, and every step is a leap.", 0.38f, false, -1, listOf("Quiet Plain", "Crater Field", "Shadowed Reach")),
    EMBER("Burning world", "Black rock, rivers of fire, and mountains that never finished being made.", 0.95f, true, 2, listOf("Cinder Flats", "The Anvil", "Firewater Shore")),
    CRYSTAL("Singing world", "Forests of living crystal that ring when the wind crosses them.", 0.7f, true, 0, listOf("Prism Dunes", "The Choir", "Mirror Pools")),
    FUNGAL("Spore world", "Everything here is one great mushroom, or one great mushroom's garden.", 0.85f, true, 0, listOf("Capwood", "Sporefall", "The Soft Marsh")),
    ICE("Hushed world", "Ice a mile deep, split by blue canyons. Something sings beneath it.", 0.9f, true, -2, listOf("White Silence", "The Cracks", "Spire Field")),
    OCEAN("Drowned world", "One sea without a far shore. Reefs, lily isles, and very old things in the deep.", 0.95f, true, 0, listOf("Lily Sea", "Coral Crown", "The Blue Below")),
    ISLES("Sky world", "No ground: only islands, floating over a sea of cloud.", 0.5f, true, 0, listOf("High Gardens", "The Stepping Isles", "Windward Edge")),
    CLOCKWORK("Made world", "Someone built this. Brass plateaus, turning gears, lamps still lit, and nobody home.", 1f, true, 0, listOf("The Works", "Gear Terraces", "Oilwater Canals")),
    AXIOM("Perfect world", "Cubes, spheres and cones on an endless checkered plain. It looks like someone's homework.", 0.8f, true, 0, listOf("The Proof", "Plain of Solids", "The Remainder")),
    WATCHER("Watching world", "The hills are soft. The trees have eyes. They turn as you walk by.", 0.9f, true, 1, listOf("The Lashes", "Soft Hills", "The Pupil")),
    ORBIT("Space station", "Your own: a town with the lid off, and the stars where the ceiling ought to be.", 0.9f, true, 0, listOf("The Landing Circle", "The Promenade", "The Rim")),
}

/** The peoples of the sky. */
enum class Race(val folk: String, val one: String, val blurb: String, val skin: Long, val trim: Long, val likes: Int, val home: WorldKind) {
    SELENAI("Selenai", "Selenai", "Tall, pale and patient. They read starlight the way you read a face.", 0x9EC8E8, 0xE8F4FF, 0, WorldKind.CRYSTAL),
    GRUMM("Grumm", "Grumm", "Slabs of living rock with a fire somewhere inside. They count in mountains.", 0x6A625C, 0xFF8A3A, 1, WorldKind.EMBER),
    MYCELLE("Mycelle", "Mycelle", "One mind in a thousand small bodies. Greet one and you've greeted them all.", 0xE8D8C0, 0xC05A9A, 2, WorldKind.FUNGAL),
    COGNI("Cogni", "Cogni", "Clockwork people who outlived their makers and keep the lamps lit, just in case.", 0xC8A048, 0x5AE0F0, 3, WorldKind.CLOCKWORK),
    VESHI("Veshi", "Veshi", "Feathered, quick and curious. They believe the ground is a rumor.", 0x3A9A8A, 0xFFC85A, 4, WorldKind.ISLES),
    LUMEN("Lumen", "Lumen", "Light that learned to hold still long enough to talk.", 0xB8A0FF, 0xFFFFFF, 5, WorldKind.OCEAN),
    SKARN("Skarn", "Skarn", "Big, white and tusked, and very fond of a fight. They laugh the whole way through it.", 0xD8DCE4, 0x7AB8E8, 6, WorldKind.ICE),
    KESH("Kesh", "Kesh", "Small sand-colored people with enormous ears. They heard you coming yesterday.", 0xD8B078, 0xC84A3A, 7, WorldKind.DUST),
    AUREL("Aurel", "Aurel", "Gold, many-sided and exact. They round everything down, including themselves.", 0xE8C050, 0xFFFFFF, 8, WorldKind.AXIOM),
    THRENN("Threnn", "Threnn", "Bark-skinned and antlered. Stand still long enough and they'll plant something near you.", 0x7A6A4A, 0x8AC85A, 9, WorldKind.WATCHER),
    VASK("Vask", "Vask", "Four arms, one helmet, and no sense of humor that anyone's found.", 0x8A3A32, 0xE8A040, 10, WorldKind.EMBER),
    ORRIN("Orrin", "Orrin", "People, just like you. They left home so long ago that they think they're from here.", 0xC89A78, 0x3A6A9A, 11, WorldKind.OCEAN),
}

/** One world: everything about it follows from its id, so the sky never has to be written down. */
class Planet(
    val id: Long, val name: String, val kind: WorldKind, val seed: Int,
    /** How big it looks from space, how far out it circles, and where on its circle it stands. */
    val radius: Float, val orbit: Float, val angle: Float,
    val gravity: Float, val air: Boolean, val heat: Int, val dayMul: Float,
    val rock: FloatArray, val soil: FloatArray, val plant: FloatArray, val leaf: FloatArray, val water: FloatArray,
    val zenith: FloatArray, val horizon: FloatArray, val sun: FloatArray,
    val ring: Boolean, val moons: Int, val race: Race?, val parent: Int = -1,
    /** What it needs doing; who lives there, and how; and what's odd about its land (0: nothing, or you knew it before anything was). */
    val goal: Goal = Goal.STONES, era: Int = 0, stance: Stance = Stance.OPEN, plot: Plot? = null, val twist: Int = 0,
) {
    val soc: Society? = race?.let { Society(this, it, era, stance, plot) }
    /** How far along its people are now, and what's been done here: which of the places that matter are awake (bits), and how the story stands. */
    @Volatile var era = era; @Volatile var mask = 0; @Volatile var phase = 0; @Volatile var forts = 0
    /** Is it an old friend, that still has its three obelisks? */
    @Volatile var stones = goal == Goal.STONES
    /** Ground of yours that nothing may be put on: x, z, how wide. */
    @Volatile var keep: List<IntArray> = emptyList()
    /** Has it been given a sky, or a garden? */
    val green get() = phase >= 9 && (goal == Goal.SKY || goal == Goal.GARDEN) && !stones
    val breathable get() = air || phase >= 9 && goal == Goal.SKY && !stones
    val isHome get() = id == 0L
    val danger: Int get() = if (isHome) 0 else 1 + Cosmos.galaxyOf(id) * 2 + (abs(Cosmos.sxOf(id)) + abs(Cosmos.syOf(id))).coerceAtMost(8) / 2
    /** Space colors, for painting it from outside. */
    val colA: FloatArray get() = if (kind == WorldKind.OCEAN) water3(0.7f) else if (kind == WorldKind.HOME) floatArrayOf(0.24f, 0.5f, 0.24f) else mul(baseCol(kind), soil)
    val colB: FloatArray get() = if (kind == WorldKind.HOME) floatArrayOf(0.12f, 0.3f, 0.6f) else if (kind == WorldKind.OCEAN) water3(0.35f) else mul(baseCol2(kind), if (kind == WorldKind.CRYSTAL || kind == WorldKind.FUNGAL || kind == WorldKind.ISLES) plant else rock)
    private fun water3(k: Float) = floatArrayOf(0.2f * water[0] * k * 2f, 0.5f * water[1] * k * 2f, 0.8f * water[2] * k * 1.6f)
    private fun mul(a: FloatArray, b: FloatArray) = floatArrayOf((a[0] * b[0]).coerceIn(0f, 1f), (a[1] * b[1]).coerceIn(0f, 1f), (a[2] * b[2]).coerceIn(0f, 1f))
    private fun baseCol(k: WorldKind) = when (k) { WorldKind.DUST -> f(0xB8B4B0); WorldKind.EMBER -> f(0x3A2E2C); WorldKind.CRYSTAL -> f(0xE0D0F0); WorldKind.FUNGAL -> f(0x8A5A9A); WorldKind.ICE -> f(0xE8F4FF); WorldKind.ISLES -> f(0xF0E8E0); WorldKind.CLOCKWORK -> f(0xB89048); WorldKind.AXIOM -> f(0xF0F0F0); WorldKind.WATCHER -> f(0xD08078); else -> f(0x808080) }
    private fun baseCol2(k: WorldKind) = when (k) { WorldKind.DUST -> f(0x6A6866); WorldKind.EMBER -> f(0xFF6A20); WorldKind.CRYSTAL -> f(0x7AE0F0); WorldKind.FUNGAL -> f(0x4ACBA0); WorldKind.ICE -> f(0x7AB0D8); WorldKind.ISLES -> f(0x9AC878); WorldKind.CLOCKWORK -> f(0x5A4A3A); WorldKind.AXIOM -> f(0x202028); WorldKind.WATCHER -> f(0x7A2A3A); else -> f(0x404040) }
    private fun f(c: Int) = floatArrayOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)

    // ---- places every world has: three obelisks, a Heart, and sometimes a village
    class Site(val type: Int, val x: Int, val z: Int, val r: Int, val k: Int = 0) { var plan: CityPlan? = null }
    @Volatile private var laid: List<Site>? = null
    val sites: List<Site> get() = laid ?: synchronized(this) { laid ?: layOut().also { laid = it } }
    /** Call when what's kept clear, or the story, has changed. */
    fun relay() { laid = null }
    fun site(type: Int, k: Int = 0) = sites.firstOrNull { it.type == type && it.k == k }
    /** A place of this kind that's exactly here. */
    fun siteAt(x: Int, z: Int) = sites.firstOrNull { it.x == x && it.z == z && it.type != START && it.type != PLAIN }
    private fun layOut(): List<Site> {
        if (isHome || kind == WorldKind.ORBIT) return emptyList()
        val out = ArrayList<Site>(); val a0 = Noise.hash(1, 7, 3, seed) * 6.283f
        fun at(a: Float, d: Float) = (kotlin.math.cos(a) * d).toInt() to (kotlin.math.sin(a) * d).toInt()
        out += Site(START, 0, 0, if (kind == WorldKind.OCEAN && twist != 0) 40 else 9)      // room for a town, even where it's nearly all sea
        // somewhere near the angle and distance asked for, and never on top of anything else, or of anything of yours
        fun free(x: Int, z: Int, r: Int) = out.none { (it.x - x).toLong() * (it.x - x) + (it.z - z).toLong() * (it.z - z) < (it.r + r + 12L) * (it.r + r + 12L) } && keep.none { (it[0] - x).toLong() * (it[0] - x) + (it[1] - z).toLong() * (it[1] - z) < (it[2] + r + 10L) * (it[2] + r + 10L) }
        fun put(type: Int, a: Float, d: Float, r: Int, k: Int = 0): Site? { for (q in 0 until 60) { val b = a + (if (q % 2 == 0) 1 else -1) * (q / 2 % 12) * 0.26f; val (x, z) = at(b, d + q / 24 * 34f + q % 5 * 3f); if (free(x, z, r)) return Site(type, x, z, r, k).also { out += it } }; return null }
        val s = soc; val g = goal
        // a world you built on before its people had cities: the ground that was level then stays level under your walls
        if (keep.isNotEmpty()) { val was = ArrayList<Site>(); if (!stones) { for (k in 0..2) { val (x, z) = at(a0 + k * 2.09f + Noise.hash(k, 8, 1, seed) * 0.6f, 88f + k * 34f); was += Site(PLAIN, x, z, 5) }; val (hx, hz) = at(a0 + 1.05f, 215f); was += Site(PLAIN, hx, hz, 10) }; if (race != null) { val (vx, vz) = at(a0 + 4.2f, 62f); was += Site(PLAIN, vx, vz, 17) }
            for (q in was) if (keep.any { val dx = (it[0] - q.x).toFloat(); val dz = (it[1] - q.z).toFloat(); kotlin.math.sqrt(dx * dx + dz * dz) < it[2] + q.r + 12f }) out += q }
        if (stones) { for (k in 0..2) { val (x, z) = at(a0 + k * 2.09f + Noise.hash(k, 8, 1, seed) * 0.6f, 88f + k * 34f); out += Site(OBELISK, x, z, 5, k) }; val (hx, hz) = at(a0 + 1.05f, 215f); out += Site(HEART, hx, hz, 10) }
        if (s != null) {
            val far = g == Goal.WAR && !stones
            put(CITY, a0 + 4.2f, if (far) 250f else 92f, 46)?.let { it.plan = CityPlan(s, s.plot, seed + 3) }
            if (g == Goal.PEACE && !stones) put(CITY, a0 + 1.1f, 150f, 36, 1)?.let { it.plan = CityPlan(s, Plot.entries[(s.plot.ordinal + 3) % Plot.entries.size].let { q -> if (q == Plot.WALLED || q == Plot.CANALS) Plot.CLUSTERS else q }, seed + 11, 33) }
            val n = 1 + Noise.hashInt(4, 9, 2, seed) % 3; for (k in 0 until n) put(HAMLET, a0 + 0.7f + k * 2.1f, 240f + k * 70f, 21, k)?.let { it.plan = CityPlan(s, listOf(Plot.CLUSTERS, Plot.RING, Plot.AVENUE, Plot.SPIRAL)[(k + s.plot.ordinal) % 4], seed + 20 + k, 18) }
        }
        if (!stones) when (g) {
            Goal.SKY -> { for (k in 0..3) put(ENGINE, a0 + k * 1.57f, 95f + k * 24f, 8, k); put(HEART, a0 + 0.8f, 200f, 12) }
            Goal.GARDEN -> { for (k in 0..4) put(GROVE, a0 + k * 1.256f, 80f + k * 22f, 8, k); put(HEART, a0 + 0.6f, 190f, 13) }
            Goal.HUNT -> { for (k in 0..3) put(NEST, a0 + k * 1.57f + 0.3f, 110f + k * 22f, 9, k); put(LAIR, a0 + 2.4f, 235f, 14) }
            Goal.VAULT -> { for (k in 0..3) put(KEY, a0 + k * 1.57f + 0.9f, 100f + k * 34f, 6, k); put(VAULTS, a0 + 0.3f, 150f, 12) }
            Goal.LAMPS -> for (k in 0..4) put(LIGHT, a0 + k * 1.256f, 85f + (k % 2) * 45f, 6, k)
            Goal.WRECK -> { put(FALLEN, a0 + 2.8f, 75f, 14); for (k in 0..3) put(LOST, a0 + k * 1.57f + 0.5f, 120f + k * 26f, 6, k) }
            Goal.WAR -> for (k in 0..2) put(FORT, a0 + 4.2f + (k - 1) * 1.0f, 125f + (k % 2) * 35f, 13, k)
            Goal.PEACE -> { val a = out.firstOrNull { it.type == CITY && it.k == 0 }; val b = out.firstOrNull { it.type == CITY && it.k == 1 }; if (a != null && b != null) { val mx = (a.x + b.x) / 2; val mz = (a.z + b.z) / 2; put(TABLE, kotlin.math.atan2(mz.toFloat(), mx.toFloat()), kotlin.math.sqrt((mx * mx + mz * mz).toFloat()), 7) } }
            else -> {}
        }
        return out
    }
    companion object { const val START = 0; const val OBELISK = 1; const val HEART = 2; const val VILLAGE = 3; const val RUIN = 4
        const val CITY = 5; const val HAMLET = 6; const val ENGINE = 7; const val GROVE = 8; const val NEST = 9; const val LAIR = 10; const val KEY = 11; const val VAULTS = 12; const val LIGHT = 13; const val FALLEN = 14; const val LOST = 15; const val FORT = 16; const val TABLE = 17; const val PLAIN = 18 }
}

enum class StarKind(val title: String, val color: Long, val size: Float) {
    RED("Red dwarf", 0xFF7A4A, 0.7f), GOLD("Golden star", 0xFFD88A, 1f), WHITE("White star", 0xF4F6FF, 1.15f), BLUE("Blue giant", 0x9AC0FF, 1.6f),
    TWIN("Twin suns", 0xFF8A5A, 1.2f), PULSAR("Pulsar", 0xB8F0FF, 0.5f), HOLE("Black hole", 0xFFB060, 1.4f)
}

class StarSystem(val galaxy: Int, val sx: Int, val sy: Int, val name: String, val x: Float, val y: Float, val star: StarKind, val planets: List<Planet>, val station: Race?, val wrecks: Boolean, val nebula: FloatArray) {
    val key get() = Cosmos.pack(galaxy, sx, sy, 0)
    val isHome get() = galaxy == 0 && sx == 0 && sy == 0
}

/** The universe: galaxies without number, each an endless field of stars. Nothing is stored; everything is worked out from where it is. */
object Cosmos {
    fun pack(g: Int, sx: Int, sy: Int, i: Int): Long = (g.toLong() and 0xFFFF shl 40) or (sx.toLong() and 0xFFFF shl 24) or (sy.toLong() and 0xFFFF shl 8) or i.toLong()
    fun galaxyOf(id: Long) = ((id shr 40) and 0xFFFF).toInt()
    fun sxOf(id: Long) = ((id shr 24) and 0xFFFF).toInt().toShort().toInt()
    fun syOf(id: Long) = ((id shr 8) and 0xFFFF).toInt().toShort().toInt()
    fun indexOf(id: Long) = (id and 0xFF).toInt()

    /** Seeds of worlds that aren't the first one: no Sanctums, Catacombs or caches of the old kind there. */
    private val alien = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    fun markAlien(seed: Int) { alien.add(seed) }
    fun isAlien(seed: Int) = alien.isNotEmpty() && seed in alien

    private val cache = java.util.concurrent.ConcurrentHashMap<Long, Any>()
    private object None
    @Volatile private var uni = 0
    private const val A = "ka ve lo thi ran or mi sha du el ys na qui zor ae bel ta oph ri un cae ix sol va mer do ul fen hy ru"
    private const val E = "ra th on is ar une ax ea or yn os ith a el ium ade us ora en"
    private val a = A.split(' '); private val e = E.split(' ')
    internal fun word(s: Int, k: Int): String { val n = 1 + Noise.hashInt(k, 1, 0, s) % 2; val sb = StringBuilder(); for (i in 0 until n) sb.append(a[Noise.hashInt(k, 2 + i, 0, s) % a.size]); sb.append(e[Noise.hashInt(k, 9, 0, s) % e.size]); return sb.toString().replaceFirstChar { it.uppercase() } }
    fun galaxyName(g: Int, seed: Int) = if (g == 0) "The Loom" else listOf("The ", "").let { (t, _) -> t + listOf("Lantern", "Broken Wheel", "Long Tide", "Ember Veil", "Sleeper", "Hollow Crown", "White Thorn", "Spindle", "Drowned Fire", "Last Garden")[(Noise.hashInt(3, 5, 1, seed) % 10 + g * 3) % 10] + (if (g > 10) " ${roman(g / 10 + 1)}" else "") }
    fun roman(n: Int): String { var k = n; val sb = StringBuilder(); for ((v, s) in listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")) while (k >= v) { sb.append(s); k -= v }; return sb.toString() }

    /** Worlds somebody already knew, before the peoples of the sky had cities: they keep who they had, and the lie of their land. */
    @Volatile private var known: Set<Long> = emptySet()
    fun remember(ids: Set<Long>) { if (ids != known) { known = ids; cache.clear() } }

    /** Which story suits a world, leaving out the ones its neighbors have. */
    private fun goalFor(ps: Int, kind: WorldKind, race: Race?, era: Int, st: Stance, used: MutableSet<Goal>): Goal {
        val l = when { race != null && st == Stance.HOSTILE -> listOf(Goal.WAR); race != null && era <= 1 -> listOf(Goal.RAISE); race != null && era >= 5 -> listOf(Goal.LEARN)
            race != null -> listOf(Goal.PEACE, Goal.HUNT, Goal.VAULT, Goal.GARDEN, Goal.LAMPS, Goal.WRECK, Goal.STONES, Goal.PEACE)
            !kind.air -> listOf(Goal.SKY, Goal.SKY, Goal.COLONY, Goal.WRECK, Goal.VAULT); else -> listOf(Goal.COLONY, Goal.HUNT, Goal.VAULT, Goal.GARDEN, Goal.LAMPS, Goal.WRECK, Goal.STONES, Goal.COLONY) }
        val k = Noise.hashInt(5, 66, 3, ps); for (i in l.indices) { val q = l[(k + i) % l.size]; if (used.add(q)) return q }
        val more = listOf(Goal.HUNT, Goal.VAULT, Goal.GARDEN, Goal.LAMPS, Goal.WRECK, Goal.STONES); for (i in more.indices) { val q = more[(k + i) % more.size]; if (used.add(q)) return q }; return l[k % l.size]
    }
    private fun stanceFor(ps: Int, race: Race): Stance { val r = Noise.hash(6, 66, 3, ps); val fierce = race == Race.VASK || race == Race.SKARN; val mild = race == Race.LUMEN || race == Race.MYCELLE || race == Race.THRENN
        return if (r < (if (fierce) 0.6f else if (mild) 0.05f else 0.2f)) Stance.HOSTILE else if (r < (if (fierce) 0.85f else 0.45f)) Stance.PROUD else if (r < (if (mild) 0.8f else 0.68f)) Stance.SHY else Stance.OPEN }
    private fun eraFor(ps: Int, st: Stance): Int { val r = Noise.hash(7, 66, 3, ps); return if (st == Stance.HOSTILE) 2 + (r * 5f).toInt().coerceAtMost(4) else if (r < 0.16f) 0 else if (r < 0.34f) 1 else if (r < 0.46f) 2 else if (r < 0.58f) 3 else if (r < 0.7f) 4 else if (r < 0.86f) 5 else 6 }

    fun system(seed: Int, g: Int, sx: Int, sy: Int): StarSystem? {
        if (uni != seed) { cache.clear(); uni = seed }
        val k = pack(g, sx, sy, 0)
        cache[k]?.let { return it as? StarSystem }
        val s = make(seed, g, sx, sy)
        if (cache.size > 4000) cache.clear()
        cache[k] = s ?: None
        return s
    }
    /** Not a world, but somewhere to stand: the deck of a station of yours, one to a star. */
    const val DECK = 200
    fun isDeck(id: Long) = indexOf(id) == DECK && id != 0L
    fun deckId(sysKey: Long) = sysKey or DECK.toLong()
    val deckNames = java.util.concurrent.ConcurrentHashMap<Long, String>()
    private fun deck(seed: Int, id: Long): Planet? { val s = system(seed, galaxyOf(id), sxOf(id), syOf(id)) ?: return null; val near = s.planets.indices.filter { s.planets[it].parent < 0 }.let { l -> if (s.isHome) 0 else l.firstOrNull() ?: -1 }; val sun = c(s.star.color.toInt())
        return Planet(id, deckNames[id] ?: "${s.name} Station", WorldKind.ORBIT, Noise.hashInt(galaxyOf(id) * 977 + sxOf(id), syOf(id), 77, seed) xor 0x1F2E3D4C, 22f, 900f, 0f, 0.92f, false, 0, 1f, ONE, ONE, ONE, ONE, ONE, c(0x02030A), c(0x070A16), floatArrayOf(0.62f + sun[0] * 0.38f, 0.62f + sun[1] * 0.38f, 0.62f + sun[2] * 0.38f), false, 0, null, near) }
    fun planet(seed: Int, id: Long): Planet? = if (isDeck(id)) deck(seed, id) else system(seed, galaxyOf(id), sxOf(id), syOf(id))?.planets?.firstOrNull { it.id == id }

    private fun hsv(h: Float, s: Float, v: Float): FloatArray {
        val hh = (h - floor(h)) * 6f; val i = hh.toInt(); val f = hh - i; val p = v * (1 - s); val q = v * (1 - s * f); val t = v * (1 - s * (1 - f))
        return when (i % 6) { 0 -> floatArrayOf(v, t, p); 1 -> floatArrayOf(q, v, p); 2 -> floatArrayOf(p, v, t); 3 -> floatArrayOf(p, q, v); 4 -> floatArrayOf(t, p, v); else -> floatArrayOf(v, p, q) }
    }
    private val ONE = floatArrayOf(1f, 1f, 1f)
    private fun c(v: Int) = floatArrayOf(((v shr 16) and 255) / 255f, ((v shr 8) and 255) / 255f, (v and 255) / 255f)

    private fun make(seed: Int, g: Int, sx: Int, sy: Int): StarSystem? {
        if (g == 0 && sx == 0 && sy == 0) return home(seed)
        val s = seed * 31 + g * 7919 + 17
        // the nearest cells around home always hold a star, so there's always somewhere to go
        val near = g == 0 && abs(sx) <= 1 && abs(sy) <= 1
        if (!near && !(sx == 0 && sy == 0) && Noise.hash(sx, sy, 1, s) > 0.62f) return null
        val x = sx + 0.18f + Noise.hash(sx, sy, 2, s) * 0.64f; val y = sy + 0.18f + Noise.hash(sx, sy, 3, s) * 0.64f
        // one black hole in every seven-by-seven patch of sky
        val hx = Math.floorDiv(sx + 3, 7); val hy = Math.floorDiv(sy + 3, 7)
        val hole = sx == hx * 7 - 3 + 1 + Noise.hashInt(hx, hy, 4, s) % 5 && sy == hy * 7 - 3 + 1 + Noise.hashInt(hx, hy, 5, s) % 5 && !near
        val r = Noise.hash(sx, sy, 6, s)
        val star = if (hole) StarKind.HOLE else if (r < 0.28f) StarKind.RED else if (r < 0.6f) StarKind.GOLD else if (r < 0.78f) StarKind.WHITE else if (r < 0.88f) StarKind.BLUE else if (r < 0.96f) StarKind.TWIN else StarKind.PULSAR
        val name = word(s, sx * 1009 + sy * 9176 + 5)
        val n = if (hole) Noise.hashInt(sx, sy, 7, s) % 2 else 2 + Noise.hashInt(sx, sy, 7, s) % 4
        val kinds = WorldKind.entries.filter { it != WorldKind.HOME && it != WorldKind.ORBIT }.shuffled(java.util.Random(s * 131L + sx * 7331L + sy * 1277L))
        val sunC = c(star.color.toInt())
        val used = HashSet<Goal>()
        val list = (0 until n).map { i ->
            val ps = Noise.hashInt(sx, sy, 20 + i, s) xor 0x2B3C4D5E
            fun h(k: Int) = Noise.hash(i, k, 77, ps)
            val kind = kinds[i % kinds.size]
            val cold = i == n - 1 && kind != WorldKind.EMBER
            val old = pack(g, sx, sy, i + 1) in known
            val race = if (old) (if (h(5) < (if (kind == WorldKind.DUST) 0.12f else 0.5f)) (if (h(6) < 0.55f) Race.entries.take(6).firstOrNull { it.home == kind } ?: Race.entries[(h(7) * 6).toInt().coerceAtMost(5)] else Race.entries[(h(7) * 6).toInt().coerceAtMost(5)]) else null)
                else if (h(5) < (if (kind == WorldKind.DUST) 0.3f else 0.64f)) (if (h(6) < 0.45f) Race.entries.firstOrNull { it.home == kind } else null) ?: Race.entries[(h(7) * Race.entries.size).toInt().coerceAtMost(Race.entries.size - 1)] else null
            val st0 = race?.let { stanceFor(ps, it) } ?: Stance.OPEN; val era = if (race == null) 0 else eraFor(ps, st0)
            planet(pack(g, sx, sy, i + 1), "$name ${roman(i + 1)}".let { if (h(1) < 0.4f) word(ps, 3) else it }, kind, ps, 34f + h(2) * 46f, 620f + i * 430f + h(3) * 120f, h(4) * 6.283f, sunC, if (cold && kind.heat == 0) -1 else kind.heat,
                race, -1, goalFor(ps, kind, race, era, st0, used).let { if (old && kind == WorldKind.OCEAN && it == Goal.COLONY) Goal.WRECK else it }, era, st0, null, if (old) 0 else 1 + Noise.hashInt(8, 66, 3, ps) % 11)
        }
        val st = if (Noise.hash(sx, sy, 8, s) < (if (near) 0.6f else 0.38f)) Race.entries[Noise.hashInt(sx, sy, 9, s) % 6] else null      // the six oldest peoples run the stations
        return StarSystem(g, sx, sy, name, x, y, star, list, st, Noise.hash(sx, sy, 10, s) < 0.4f, hsv(Noise.hash(sx, sy, 11, s), 0.7f, 0.5f))
    }

    private fun planet(id: Long, name: String, kind: WorldKind, ps: Int, radius: Float, orbit: Float, angle: Float, sunC: FloatArray, heat: Int, race: Race?, parent: Int = -1, goal: Goal = Goal.STONES, era: Int = 0, stance: Stance = Stance.OPEN, plot: Plot? = null, twist: Int = 0): Planet {
        fun h(k: Int) = Noise.hash(k, 3, 5, ps)
        val hue = h(1); val v = { sat: Float, k: Int -> hsv(hue + (h(k) - 0.5f) * 0.25f, sat, 1.15f) }
        val sky = hsv(hue + 0.35f + h(12) * 0.3f, 0.45f + h(13) * 0.35f, 0.95f)
        // each kind keeps its character; its colors are its own
        val (rock, soil) = when (kind) {
            WorldKind.DUST -> v(0.09f, 2) to v(0.07f, 3); WorldKind.EMBER -> hsv(h(2) * 0.12f, 0.25f, 1.1f) to hsv(h(3) * 0.15f, 0.2f, 1.1f); WorldKind.ICE -> hsv(0.5f + h(2) * 0.2f, 0.18f, 1.1f) to hsv(0.45f + h(3) * 0.3f, 0.15f, 1.08f)
            WorldKind.AXIOM -> ONE to v(0.12f, 3); else -> v(0.34f, 2) to v(0.38f, 3)
        }
        val plant = hsv(hue + 0.5f * h(4), 0.6f, 1.35f); val leaf = hsv(hue + 0.3f + 0.5f * h(5), 0.65f, 1.4f); val water = hsv(0.35f + h(6) * 0.75f, 0.5f, 1.3f)
        val zen = when (kind) { WorldKind.DUST -> c(0x020306); WorldKind.EMBER -> hsv(0.02f + h(12) * 0.06f, 0.6f, 0.34f); WorldKind.CLOCKWORK -> hsv(0.1f + h(12) * 0.06f, 0.35f, 0.62f); WorldKind.AXIOM -> hsv(hue, 0.08f, 0.95f); WorldKind.ICE -> hsv(0.5f + h(12) * 0.22f, 0.5f, 0.6f); else -> floatArrayOf(sky[0] * 0.55f, sky[1] * 0.55f, sky[2] * 0.7f) }
        val hor = when (kind) { WorldKind.DUST -> c(0x0A0B10); WorldKind.EMBER -> hsv(0.05f + h(12) * 0.05f, 0.75f, 0.75f); WorldKind.AXIOM -> hsv(hue, 0.05f, 1f); WorldKind.ICE -> hsv(0.5f + h(12) * 0.22f, 0.16f, 0.92f); else -> floatArrayOf(sky[0] * 0.6f + 0.38f, sky[1] * 0.6f + 0.36f, sky[2] * 0.55f + 0.36f) }
        val sk = when (kind) { WorldKind.ICE -> 0.12f; WorldKind.DUST -> 0.22f; else -> 0.42f }   // how much of its star's color its light keeps
        val cool = if (kind == WorldKind.ICE) floatArrayOf(0.86f, 0.94f, 1.04f) else ONE
        val sun = floatArrayOf((1f - sk + sunC[0] * sk) * cool[0], (1f - sk + sunC[1] * sk) * cool[1], (1f - sk + sunC[2] * sk) * cool[2])
        return Planet(id, name, kind, ps, radius, orbit, angle, (kind.gravity * (0.85f + h(8) * 0.3f)), kind.air, heat, 0.7f + h(9) * 0.9f, rock, soil, plant, leaf, water, zen, hor, sun, h(10) < 0.25f, (h(11) * 3.5f).toInt(), race, parent, goal, era, stance, plot, twist)
    }

    /** The sky you can see from your own fields: two suns, a ringed giant, a blue-green neighbor and three moons. */
    private fun home(seed: Int): StarSystem {
        val sun = c(0xFFB080); val s = seed * 17 + 41
        val w = Planet(0L, "Sigilwild", WorldKind.HOME, seed, 58f, 1300f, 0.4f, 1f, true, 0, 1f, ONE, ONE, ONE, ONE, ONE, c(0x4780DB), c(0xA8C7EB), ONE, false, 3, null)
        fun p(i: Int, name: String, k: WorldKind, r: Float, o: Float, a: Float, race: Race?, parent: Int, goal: Goal, era: Int, st: Stance, plot: Plot?, twist: Int) = planet(pack(0, 0, 0, i), name, k, Noise.hashInt(i, 3, 9, s) xor 0x2B3C4D5E, r, o, a, sun, k.heat, race, parent, goal, era, st, plot, if (pack(0, 0, 0, i) in known) 0 else twist)
        return StarSystem(0, 0, 0, "Home", 0.5f, 0.5f, StarKind.TWIN, listOf(w,
            p(1, "Palemoon", WorldKind.DUST, 20f, 270f, 0.9f, null, 0, Goal.SKY, 0, Stance.OPEN, null, 0), p(2, "Rustmoon", WorldKind.EMBER, 15f, 370f, 3.4f, Race.GRUMM, 0, Goal.LEARN, 5, Stance.PROUD, Plot.TERRACES, 6), p(3, "Glimmermoon", WorldKind.CRYSTAL, 13f, 470f, 5.2f, Race.SELENAI, 0, Goal.PEACE, 4, Stance.OPEN, Plot.STAR, 3),
            p(4, "Thalla", WorldKind.OCEAN, 52f, 2050f, 2.3f, Race.LUMEN, -1, Goal.RAISE, 0, Stance.SHY, Plot.CANALS, 12), p(5, "Oroth", WorldKind.ISLES, 120f, 3000f, 4.4f, Race.VESHI, -1, Goal.LAMPS, 3, Stance.OPEN, Plot.SPIRAL, 9)), Race.COGNI, true, c(0x5A2A7A))
    }

    /** Where a world stands in its system, in the same units the ship flies in. Moons circle their planet. */
    fun place(sys: StarSystem, p: Planet, t: Float): FloatArray {
        val base = if (p.parent >= 0) place(sys, sys.planets[p.parent], t) else floatArrayOf(0f, 0f, 0f)
        val a = p.angle + t * (if (p.parent >= 0) 0.6f else 0.05f) * (900f / p.orbit.coerceAtLeast(200f))
        val tilt = (Noise.hash(p.seed, 3, 3) - 0.5f) * 0.12f
        return floatArrayOf(base[0] + kotlin.math.cos(a) * p.orbit, base[1] + kotlin.math.sin(a * 1f + 1f) * p.orbit * tilt, base[2] + kotlin.math.sin(a) * p.orbit)
    }
}
