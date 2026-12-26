package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** How a people meets you, the first time. */
enum class Stance(val word: String) { OPEN("welcoming"), SHY("shy"), PROUD("proud"), HOSTILE("hostile") }

/** What a world needs doing. No two worlds of one sun ask for the same thing. */
enum class Goal(val title: String) {
    STONES("The Three Obelisks"), SKY("A Moon Without a Sky"), RAISE("The First Lamp"), LEARN("Three Masters"), WAR("The Shut Gates"), PEACE("Two Towns, Not Speaking"),
    HUNT("What Lives Underneath"), VAULT("The Vault of Four Keys"), GARDEN("The Sleeping Garden"), LAMPS("The Chain of Lights"), COLONY("Room for Everybody"), WRECK("The Ship That Fell")
}

/** The plan a city was laid out on. */
enum class Plot(val words: String) {
    RING("in rings, around a green"), GRID("in square blocks"), AVENUE("along one very long avenue"), SPIRAL("on a single street that winds inward like a shell"), STAR("on five roads that meet in the middle"), CANALS("on square islands, with canals for streets"),
    CLUSTERS("in family circles, with open ground between"), CRESCENT("in half-moons around a pool"), TERRACES("in steps, each higher than the last"), HEX("in cells, like a honeycomb"), WALLED("in rows, inside four walls")
}

/** What a people builds with, and the shape it gives it. [shape]: 0 square, 1 round, 2 eight-sided. [top]: 0 flat, 1 hipped, 2 dome, 3 spire, 4 gable, 5 a wide cap, 6 a garden. */
class Arch(val wall: Int, val trim: Int, val roof: Int, val floor: Int, val glass: Int, val lamp: Int, val road: Int, val shape: Int, val top: Int, val tall: Int = 0)

/** Something a people far ahead of you can teach. */
enum class Art(val title: String, val desc: String) {
    ROCKSONG("Rock-listening", "Your mines and rigs bring up a third more, because now somebody asks the rock first."),
    COLDFIRE("Cold fire", "Forty power for your towns at home, out of a jar nobody's allowed to open."),
    FEATHERSTEP("The light step", "You jump higher, on every world, and long falls hurt half as much."),
    LANCE("Bent light", "Your guns and bolts hit a quarter harder."),
    STONEBLOOD("Stone in the blood", "Twenty more life."),
    LIVINGWALL("Living walls", "Your towns are much harder to take when you aren't there."),
    FOLDSAIL("The folded sail", "Jumping between stars costs a third less fuel."),
    GREENHAND("The green hand", "Your farms and gardens feed half as many again."),
    QUICKMEND("Quick mending", "Wounds close twice as fast."),
    STARTONGUE("The star tongue", "Every people sells to you more cheaply, and warms to you faster."),
    WIDEMIND("The wide mind", "Twenty-five more will."),
    LONGEYE("The long eye", "When you land, everything worth finding on that world is already on your map."),
    WARPLATE("Woven plate", "A tenth of every blow slides off."),
    QUICKHANDS("Quick hands", "You chop, mine and dig a quarter faster."),
}

/** The people of one world, as you find them. All of it follows from the world's own seed. */
class Society(val p: Planet, val race: Race, val era0: Int, val stance: Stance, plot: Plot?) {
    private val s = p.seed
    private fun h(k: Int) = Noise.hash(k, 61, 7, s)
    private fun pick(k: Int, n: Int) = Noise.hashInt(k, 62, 7, s) % n
    val plot: Plot = plot ?: if (stance == Stance.HOSTILE) (if (h(1) < 0.55f) Plot.WALLED else if (h(1) < 0.8f) Plot.TERRACES else Plot.RING) else run {
        val l = Plot.entries.filter { it != Plot.WALLED && !(it == Plot.CANALS && (p.kind == WorldKind.EMBER || p.kind == WorldKind.DUST || p.kind == WorldKind.ISLES)) }; l[pick(2, l.size)] }
    val arch: Arch = ARCHS[race]!!.let { it[pick(3, it.size)] }
    val walled get() = this.plot != Plot.AVENUE && (stance == Stance.HOSTILE || stance == Stance.PROUD && h(4) < 0.6f)
    val city: String = Cosmos.word(s, 71); val city2: String = Cosmos.word(s, 72)
    private val adj = ADJ[pick(5, ADJ.size)]; private val noun = (if (stance == Stance.HOSTILE) WAR else if (stance == Stance.PROUD) PROUD else NOUN).let { it[pick(6, it.size)] }
    /** What they call themselves. */
    val name = "the $adj $noun"
    val rule = pick(7, RULE.size); val leader: String get() = RULE[rule].first; val government: String get() = RULE[rule].second
    val custom: String = CUSTOMS[pick(8, CUSTOMS.size)]
    val color: Long = longArrayOf(0xC84A3AL, 0x3A7AC8L, 0x3A9A5AL, 0xC89A2AL, 0x8A4AB8L, 0x2AA0A0L, 0xC85A9AL, 0x5A5A6AL)[pick(9, 8)]
    /** What they could teach you, if they're far enough ahead and you ask nicely. */
    val art: Art = Art.entries[(race.ordinal * 5 + pick(10, 5)) % Art.entries.size]
    companion object {
        val ERAS = listOf("Fire-keepers", "Builders in wood", "Builders in stone", "Workers of iron", "Engine makers", "Lamplighters", "Star-farers")
        val ERA_WORDS = listOf("They keep a fire, and take turns.", "They build in wood and thatch.", "They've learned to cut stone.", "They work iron, and argue about it.", "They've got engines, and most of them run.", "Their lamps drink the sky. They've been at this longer than you have.", "They were crossing between stars before your oldest story was new.")
        private val ADJ = "Patient,Bright,Hidden,Hundred-Year,Quiet,Salt,Copper,Wandering,Second,Laughing,Long,Amber,Northern,Unhurried,Silver,Ninefold,Early,Lowland,Woven,Lantern".split(',')
        private val NOUN = "Table,Household,Choir,Orchard,Assembly,Kettle,Circle,Company,Harbor,Shelter,Kinfolk,Garden,Market,Doorway".split(',')
        private val PROUD = "Order,Academy,Crown,Ledger,Tribunal,College,Regency,Covenant".split(',')
        private val WAR = "Host,Dominion,Legion,Iron Hand,Mandate,Fang,Conquest,Black Banner".split(',')
        private val RULE = listOf("the Elder" to "The oldest of them decides, after a nap.", "the Speaker" to "Everybody votes on everything, twice.", "the Queen" to "There's a queen, who does her own washing.", "the Regent" to "The king is nine. There's a regent.", "the First Smith" to "Whoever makes the best thing this year is in charge of next year.", "the Keeper" to "One family keeps the lamp, and so keeps the peace.", "the Conductor" to "Nobody rules, exactly, but somebody keeps time.", "the Marshal" to "It's run like a ship, with bells.", "the Matriarch" to "The grandmothers meet on the first day of the week. Nobody else is told what's said.", "the Lot-holder" to "They draw lots. This year it's a baker, and it's going very well.")
        private val CUSTOMS = listOf("They never close a door behind them. It's rude to the door.", "They count birthdays backward from a hundred, and throw a second party if they run out.", "Everyone is given a stone when they're born, and gives it away when they're ready.", "They don't have a word for \"stranger\". The nearest is \"early\".", "On the longest night they all swap houses.", "They apologize to trees.",
            "Nobody may own a thing they can't lift, except a boat.", "They write letters to people who haven't been born yet, and somebody has to answer them.", "They settle arguments by singing. The worst singer wins, out of pity.", "Every meal has one chair too many.", "They bury their maps, and dig them up to see if the world's got it right.", "They bow to their own shadows at noon, when the shadows are too short to bow back.",
            "Whoever finishes a story has to sleep outside.", "They keep one lamp unlit, for whoever needs it to be dark.", "They paint their roofs for the birds.", "Nobody says goodbye. They say \"and then?\"")
        private fun a(wall: Int, trim: Int, roof: Int, floor: Int, glass: Int, lamp: Int, road: Int, shape: Int, top: Int, tall: Int = 0) = Arch(wall, trim, roof, floor, glass, lamp, road, shape, top, tall)
        val ARCHS: Map<Race, List<Arch>> = mapOf(
            Race.SELENAI to listOf(a(B.MARBLE, B.CRYSTAL, B.SKYGLASS, B.MARBLE, B.SKYGLASS, B.CRYSTAL, B.POLISHED_STONE, 1, 2), a(B.POLISHED_STONE, B.MARBLE, B.CRYSTAL, B.POLISHED_STONE, B.SKYGLASS, B.AETHER_LAMP, B.MARBLE, 2, 3, 1), a(B.MARBLE, B.SKYGLASS, B.MARBLE, B.MARBLE, B.CRYSTAL, B.CRYSTAL, B.SAND, 1, 3, 1)),
            Race.GRUMM to listOf(a(B.STONE_BRICK, B.BASALT, B.BASALT, B.BASALT, B.GLASS, B.EMBER_VENT, B.GRAVEL, 0, 0), a(B.BASALT, B.OBSIDIAN, B.STONE_BRICK, B.BASALT, B.GLASS, B.EMBER_VENT, B.STONE_BRICK, 0, 1), a(B.OBSIDIAN, B.BRASS, B.BASALT, B.STONE_BRICK, B.GLASS, B.EMBER_VENT, B.BASALT, 2, 0, 1)),
            Race.MYCELLE to listOf(a(B.STEM, B.STEM, B.CAP_RED, B.MYCEL, B.SKYGLASS, B.CAP_BLUE, B.DIRT, 1, 5), a(B.STEM, B.CAP_BLUE, B.CAP_BLUE, B.MYCEL, B.SKYGLASS, B.CAP_BLUE, B.MUD, 1, 5, 1), a(B.CAP_RED, B.STEM, B.VIOLET_LEAVES, B.MYCEL, B.STEM, B.CAP_BLUE, B.DIRT, 1, 2)),
            Race.COGNI to listOf(a(B.STONE_BRICK, B.BRASS, B.BRASS, B.POLISHED_STONE, B.GLASS, B.AETHER_LAMP, B.GEAR, 0, 0), a(B.BRASS, B.GEAR, B.GEAR, B.STONE_BRICK, B.SKYGLASS, B.AETHER_LAMP, B.STONE_BRICK, 0, 1, 1), a(B.POLISHED_STONE, B.BRASS, B.SKYGLASS, B.BRASS, B.SKYGLASS, B.AETHER_LAMP, B.BRASS, 2, 2)),
            Race.VESHI to listOf(a(B.PALE_PLANKS, B.PALE_LOG, B.THATCH, B.PALE_PLANKS, B.GLASS, B.LANTERN, B.GRAVEL, 1, 3), a(B.PALE_PLANKS, B.LOG, B.BLOSSOM_LEAVES, B.PLANKS, B.GLASS, B.LANTERN, B.PALE_PLANKS, 2, 5, 1), a(B.CLOUD, B.PALE_LOG, B.PALE_PLANKS, B.PALE_PLANKS, B.SKYGLASS, B.LANTERN, B.CLOUD, 1, 2, 1)),
            Race.LUMEN to listOf(a(B.SKYGLASS, B.MARBLE, B.SKYGLASS, B.MARBLE, B.SKYGLASS, B.AETHER_LAMP, B.MARBLE, 1, 2), a(B.CORAL, B.SKYGLASS, B.CORAL, B.SAND, B.SKYGLASS, B.AETHER_LAMP, B.SAND, 1, 3), a(B.SKYGLASS, B.CRYSTAL, B.AETHER_LAMP, B.POLISHED_STONE, B.SKYGLASS, B.AETHER_LAMP, B.SKYGLASS, 2, 0, 1)),
            Race.SKARN to listOf(a(B.ICE, B.LOG, B.SNOW, B.PLANKS, B.ICE, B.LANTERN, B.SNOW, 1, 2), a(B.LOG, B.LOG, B.THATCH, B.PLANKS, B.GLASS, B.LANTERN, B.GRAVEL, 0, 4), a(B.COBBLE, B.LOG, B.SNOW, B.COBBLE, B.ICE, B.LANTERN, B.COBBLE, 0, 4, 1)),
            Race.KESH to listOf(a(B.SANDSTONE, B.CLAY, B.CLAY, B.SANDSTONE, B.GLASS, B.LANTERN, B.SAND, 0, 0), a(B.CLAY, B.SANDSTONE, B.SANDSTONE, B.CLAY, B.GLASS, B.LANTERN, B.SANDSTONE, 1, 2), a(B.SANDSTONE, B.MARBLE, B.ROOF_TILES, B.SANDSTONE, B.GLASS, B.LANTERN, B.GRAVEL, 0, 6, 1)),
            Race.AUREL to listOf(a(B.MARBLE, B.OBSIDIAN, B.MARBLE, B.OBSIDIAN, B.SKYGLASS, B.AETHER_LAMP, B.OBSIDIAN, 2, 3), a(B.OBSIDIAN, B.BRASS, B.BRASS, B.MARBLE, B.SKYGLASS, B.AETHER_LAMP, B.MARBLE, 0, 1, 1), a(B.MARBLE, B.BRASS, B.SKYGLASS, B.MARBLE, B.SKYGLASS, B.AETHER_LAMP, B.BRASS, 0, 0, 1)),
            Race.THRENN to listOf(a(B.LOG, B.ROOTS.let { B.LOG }, B.LEAVES, B.GRASS, B.LEAVES, B.LANTERN, B.GRASS, 1, 5), a(B.PALE_LOG, B.PALE_LOG, B.VIOLET_LEAVES, B.MYCEL, B.VIOLET_LEAVES, B.LANTERN, B.DIRT, 1, 3), a(B.THATCH, B.LOG, B.THATCH, B.DIRT, B.THATCH, B.LANTERN, B.GRAVEL, 1, 2)),
            Race.VASK to listOf(a(B.BASALT, B.BRICK, B.BRICK, B.STONE_BRICK, B.GLASS, B.EMBER_VENT, B.STONE_BRICK, 0, 0), a(B.BRICK, B.OBSIDIAN, B.ROOF_TILES, B.BASALT, B.GLASS, B.EMBER_VENT, B.GRAVEL, 0, 4, 1), a(B.HULL, B.OBSIDIAN, B.HULL, B.STONE_BRICK, B.SKYGLASS, B.EMBER_VENT, B.HULL, 2, 0, 1)),
            Race.ORRIN to listOf(a(B.TIMBER, B.LOG, B.ROOF_TILES, B.PLANKS, B.GLASS, B.LANTERN, B.GRAVEL, 0, 4), a(B.HULL, B.STONE_BRICK, B.HULL, B.POLISHED_STONE, B.GLASS, B.LANTERN, B.POLISHED_STONE, 1, 2), a(B.BRICK, B.STONE_BRICK, B.ROOF_TILES, B.PLANKS, B.GLASS, B.LANTERN, B.COBBLE, 0, 6, 1)),
        )
    }
}

/** One building in a city: where it is, which way it looks, when they'd have got round to it, and what for. */
class Lot(val x: Int, val z: Int, val fx: Int, val fz: Int, val half: Int, val from: Int, var job: Int, val k: Int) { var bold = false }
object Use { const val HOME = 0; const val HALL = 1; const val MARKET = 2; const val TEMPLE = 3; const val FORGE = 4; const val TOWER = 5; const val GARDEN = 6; const val FIELD = 7; const val LENS = 8; const val STATUE = 9; const val INN = 10 }

/** Where everything in a city goes. The plan never changes: as its people learn, it fills in from the middle, and grows upward. */
class CityPlan(val soc: Society, val plot: Plot, val seed: Int, val reach: Int = 43) {
    val lots: List<Lot>
    private val sq = soc.walled && (plot == Plot.WALLED || plot == Plot.GRID || plot == Plot.TERRACES || plot == Plot.CANALS || plot == Plot.HEX)
    /** How far out a spot is: a square city has square edges. */
    fun out(x: Int, z: Int): Float = if (sq) max(abs(x), abs(z)) * 1.28f else sqrt((x * x + z * z).toFloat())
    /** How far out it's built, at each age. */
    fun rad(era: Int) = (floatArrayOf(0.36f, 0.48f, 0.62f, 0.74f, 0.85f, 0.94f, 1f)[era.coerceIn(0, 6)] * reach).toInt()
    private val five = FloatArray(5) { it * 1.2566f + 0.3f }
    private fun wrap(a: Float): Float { var q = a; while (q > 3.14159f) q -= 6.28318f; while (q < -3.14159f) q += 6.28318f; return q }

    init {
        val raw = ArrayList<IntArray>()       // x, z, facing x, facing z, half
        fun add(x: Int, z: Int, fx: Int, fz: Int, half: Int) { if (out(x, z) + half * (if (sq) 1.28f else 1f) <= reach) raw += intArrayOf(x, z, fx, fz, half) }
        fun toward(x: Int, z: Int, tx: Int, tz: Int): Pair<Int, Int> { val dx = tx - x; val dz = tz - z; return if (abs(dx) >= abs(dz)) Integer.signum(dx).let { if (it == 0) 1 else it } to 0 else 0 to Integer.signum(dz) }
        when (plot) {
            Plot.RING -> { add(0, 0, 0, 1, 5); for ((r, n) in listOf(18.5f to 11, 29.5f to 18, 39f to 24)) for (i in 0 until n) { val a = (i + 0.5f) * 6.2832f / n; val x = (cos(a) * r).toInt(); val z = (sin(a) * r).toInt(); if (abs(x) < 5 || abs(z) < 5) continue; val (fx, fz) = toward(x, z, 0, 0); add(x, z, fx, fz, 3) } }
            Plot.GRID, Plot.WALLED -> { val c = if (plot == Plot.GRID) 13 else 11; val o = if (plot == Plot.GRID) 6 else 5; for (i in -4..3) for (j in -4..3) { val x = i * c + o; val z = j * c + o; val centre = i in -1..0 && j in -1..0; val (fx, fz) = if (centre) (0 to (if (j == 0) -1 else 1)) else if (abs(x) > abs(z)) (0 to -Integer.signum(z).let { if (it == 0) 1 else it }) else (-Integer.signum(x).let { if (it == 0) 1 else it } to 0); add(x, z, fx, fz, if (plot == Plot.GRID) 4 else 3) } }
            Plot.AVENUE -> { add(-36, 0, 1, 0, 5); for (i in -4..5) for (s in intArrayOf(-1, 1)) { add(i * 8 - 1, s * 8, 0, -s, 3); add(i * 8 - 1, s * 17, 0, -s, 3) }; for (i in -2..2) for (s in intArrayOf(-1, 1)) add(i * 9, s * 27, 0, -s, 3) }
            Plot.SPIRAL -> { add(0, 0, 0, 1, 4); var t = 0.9f; while (t < 24f) { val r = 5f + 12f * t / 6.2832f + 6f; val x = (cos(t) * r).toInt(); val z = (sin(t) * r).toInt(); val (fx, fz) = toward(x, z, 0, 0); if (raw.none { max(abs(it[0] - x), abs(it[1] - z)) < it[4] + 4 }) add(x, z, fx, fz, 3); t += 5f / r } }
            Plot.STAR -> { add(0, 0, 0, 1, 5); for (a in five) for (d in listOf(14, 22, 30, 38)) for (s in intArrayOf(-1, 1)) { val x = (cos(a) * d - sin(a) * s * 6f).toInt(); val z = (sin(a) * d + cos(a) * s * 6f).toInt(); val fx: Int; val fz: Int; if (abs(sin(a)) > abs(cos(a))) { fx = if (sin(a) * s > 0) 1 else -1; fz = 0 } else { fz = if (cos(a) * s > 0) -1 else 1; fx = 0 }; if (raw.none { max(abs(it[0] - x), abs(it[1] - z)) < it[4] + 4 }) add(x, z, fx, fz, 3) } }
            Plot.CANALS -> for (i in -3..3) for (j in -3..3) { val x = i * 14; val z = j * 14; val (fx, fz) = if (i == 0 && j == 0) (0 to 1) else toward(x, z, 0, 0); add(x, z, fx, fz, if (i == 0 && j == 0) 4 else 3) }
            Plot.CLUSTERS -> { add(0, 0, 0, 1, 4); for (c in 0..5) { val a = c * 1.047f + 0.4f; val ox = (cos(a) * 29f).toInt(); val oz = (sin(a) * 29f).toInt(); for (q in 0 until 6) { val b = q * 1.047f + a; val x = ox + (cos(b) * 9.5f).toInt(); val z = oz + (sin(b) * 9.5f).toInt(); val (fx, fz) = toward(x, z, ox, oz); if (raw.none { max(abs(it[0] - x), abs(it[1] - z)) < it[4] + 3 }) add(x, z, fx, fz, 2) } }; for (q in 0 until 6) { val b = q * 1.047f - 0.1f; val x = (cos(b) * 13f).toInt(); val z = (sin(b) * 13f).toInt(); if (raw.none { max(abs(it[0] - x), abs(it[1] - z)) < it[4] + 3 }) { val (fx, fz) = toward(x, z, 0, 0); add(x, z, fx, fz, 2) } } }
            Plot.CRESCENT -> { add(9, 0, -1, 0, 5); for ((r, n) in listOf(22f to 9, 31f to 13, 39f to 17)) for (i in 0 until n) { val a = -1.9f + 3.8f * (i + 0.5f) / n; val x = (cos(a) * r).toInt(); val z = (sin(a) * r).toInt(); if (abs(z) < 5) continue; val (fx, fz) = toward(x, z, 0, 0); if (raw.none { max(abs(it[0] - x), abs(it[1] - z)) < it[4] + 4 }) add(x, z, fx, fz, 3) } }
            Plot.TERRACES -> { add(0, 0, 0, 1, 5); for ((m, n) in listOf(15 to 1, 25 to 2, 36 to 3)) for (i in -n..n) { val o = i * 9 + (if (i > 0) 0 else 0); if (abs(o) < 5) continue; add(o, m, 0, -1, 3); add(o, -m, 0, 1, 3); if (abs(o) < m - 6) { add(m, o, -1, 0, 3); add(-m, o, 1, 0, 3) } } }
            Plot.HEX -> for (q in -4..4) for (r in -4..4) { val x = (12.5f * (q + r * 0.5f)).toInt(); val z = (10.8f * r).toInt(); val (fx, fz) = if (q == 0 && r == 0) (0 to 1) else toward(x, z, 0, 0); add(x, z, fx, fz, if (q == 0 && r == 0) 4 else 3) }
        }
        fun d(q: IntArray) = out(q[0], q[1])
        val hall = if (plot == Plot.AVENUE) raw[0] else raw.minByOrNull { d(it) }!!
        val rest = raw.filter { it !== hall }.sortedBy { d(it) + Noise.hash(it[0], it[1], 3, seed) * 3f }
        val out = ArrayList<Lot>(); out += Lot(hall[0], hall[1], hall[2], hall[3], hall[4], 0, Use.HALL, 0)
        val first = if (soc.stance == Stance.HOSTILE) intArrayOf(Use.TOWER, Use.FORGE, Use.HOME, Use.TOWER, Use.MARKET, Use.HOME, Use.TEMPLE, Use.HOME, Use.TOWER) else intArrayOf(Use.MARKET, Use.TEMPLE, Use.HOME, Use.FORGE, Use.GARDEN, Use.HOME, Use.INN, Use.LENS, Use.HOME, Use.TOWER, Use.STATUE)
        rest.forEachIndexed { i, q -> val dist = d(q) + (if (plot == Plot.AVENUE) -4f else 0f); val from = (0..6).firstOrNull { rad(it) >= dist + q[4] - 2 } ?: 6; val k = Noise.hashInt(q[0], q[1], 5, seed) % 997
            val job = if (i < first.size) first[i] else when { k % 9 == 3 -> Use.GARDEN; k % 7 == 2 && dist > reach * 0.55f -> Use.FIELD; k % 13 == 5 -> if (soc.stance == Stance.HOSTILE) Use.TOWER else Use.MARKET; k % 17 == 6 -> Use.FORGE; k % 19 == 9 -> Use.TEMPLE; else -> Use.HOME }
            out += Lot(q[0], q[1], q[2], q[3], q[4], from, job, k + 1).also { it.bold = k % 5 == 0 } }
        lots = out
    }
    /** Is this a street? */
    fun road(x: Int, z: Int, era: Int): Boolean {
        val d = sqrt((x * x + z * z).toFloat()); if (out(x, z) > rad(era) + 1) return false
        return when (plot) {
            Plot.RING -> d in 11.5f..13.6f || d in 23.2f..25f || d in 33.6f..35.3f || (abs(x) <= 1 || abs(z) <= 1)
            Plot.GRID -> Math.floorMod(x + 1, 13) <= 2 || Math.floorMod(z + 1, 13) <= 2
            Plot.WALLED -> Math.floorMod(x + 1, 11) <= 2 || Math.floorMod(z + 1, 11) <= 2
            Plot.AVENUE -> abs(z) <= 3 && z != 0 || abs(z) in 12..12 || Math.floorMod(x + 5, 24) <= 1 && abs(z) < 24
            Plot.SPIRAL -> { if (d < 7f) return d > 5f; val t = (d - 5f) / 12f - (kotlin.math.atan2(z.toFloat(), x.toFloat()) / 6.2832f); val f = t - kotlin.math.floor(t); f < 0.1f || f > 0.9f }
            Plot.STAR -> { if (d in 6.5f..8.6f || d in 25.4f..27f) return true; for (a in five) { val l = x * cos(a) + z * sin(a); if (l > 0 && abs(-x * sin(a) + z * cos(a)) <= 1.4f) return true }; false }
            Plot.CANALS -> { val mx = Math.floorMod(x + 7, 14); val mz = Math.floorMod(z + 7, 14); !water(x, z, era) && (mx in 0..4 || mz in 0..4 || mx >= 13 || mz >= 13) }
            Plot.CLUSTERS -> { for (c in 0..5) { val a = c * 1.047f + 0.4f; val l = x * cos(a) + z * sin(a); if (l in 5f..27f && abs(-x * sin(a) + z * cos(a)) <= 1.2f) return true; val ox = x - cos(a) * 29f; val oz = z - sin(a) * 29f; if (ox * ox + oz * oz < 16f) return true }; false }
            Plot.CRESCENT -> { val a = abs(wrap(kotlin.math.atan2(z.toFloat(), x.toFloat()))); (d in 16.6f..18.4f || d in 26f..27.4f || d in 34.6f..36f) && a < 2.1f || abs(z) <= 1 && x > 14 }
            Plot.TERRACES -> abs(x) <= 1 || abs(z) <= 1 || max(abs(x), abs(z)).let { it == 10 || it == 20 || it == 31 }
            Plot.HEX -> { val r = Math.round(z / 10.8f); val q = Math.round(x / 12.5f - r * 0.5f); var b = 1e9f; for (dr in -1..1) for (dq in -1..1) { val hx = 12.5f * (q + dq + (r + dr) * 0.5f); val hz = 10.8f * (r + dr); b = minOf(b, (x - hx) * (x - hx) + (z - hz) * (z - hz)) }; b > 5.3f * 5.3f }
        }
    }
    /** Water where the streets would be, or a pool in the middle. */
    fun water(x: Int, z: Int, era: Int): Boolean = when (plot) {
        Plot.CANALS -> { val mx = Math.floorMod(x + 7, 14); val mz = Math.floorMod(z + 7, 14); max(abs(x), abs(z)) < rad(era) + 3 && (mx in 1..3 || mz in 1..3) && !(abs(Math.floorMod(x + 7, 14) - 7) <= 1 || abs(Math.floorMod(z + 7, 14) - 7) <= 1) }
        Plot.CRESCENT -> { val dx = (x + 13) / 9f; val dz = z / 12f; dx * dx + dz * dz < 1f }
        Plot.AVENUE -> z == 0 && era >= 4 && x in -26..36 && Math.floorMod(x, 8) in 2..5
        else -> false
    }
    /** How much higher the ground stands here. */
    fun lift(x: Int, z: Int, era: Int): Int {
        if (plot != Plot.TERRACES) return 0
        val m = max(abs(x), abs(z)); val lane = abs(x) <= 1 || abs(z) <= 1; val top = if (m <= 9) 6 else if (m <= 19) 4 else if (m <= 30) 2 else 0
        if (!lane) return top
        // steps between the levels, and a stair cut down to the open ground wherever the city ends today
        val edge = ((rad(era) + 2.5f) / (if (sq) 1.28f else 1f)).toInt(); val way = if (m == 10 || m == 20 || m == 31) top + 1 else top
        return min(way, max(0, edge + 1 - m))
    }
    /** The wall around it, if they've one: 0 none, 1 wall, 2 a gate, 3 a tower. */
    fun wall(x: Int, z: Int, era: Int): Int {
        if (!soc.walled || era < 1) return 0; val r = rad(era) + 2; if (r > reach + 1) return 0
        val d = if (sq) max(abs(x), abs(z)).toFloat() else sqrt((x * x + z * z).toFloat()); val rr = if (sq) (r / 1.28f).toInt() else r; if (d < rr - 0.5f || d >= rr + 0.8f) return 0
        if (abs(x) <= 2 || abs(z) <= 2) return 2
        return if (sq) (if (abs(x) == abs(z)) 3 else 1) else if (Math.floorMod((kotlin.math.atan2(z.toFloat(), x.toFloat()) * r).toInt(), 17) <= 1) 3 else 1
    }
}
