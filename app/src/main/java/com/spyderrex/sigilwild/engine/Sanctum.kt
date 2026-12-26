package com.spyderrex.sigilwild.engine

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * A Sanctum: a buried labyrinth reached by a spiral stair, with a puzzle chamber at its heart.
 * Everything is derived from the world seed and its region, so it regenerates identically.
 */
class Sanctum(val seed: Int, val rx: Int, val rz: Int) {
    companion object {
        const val REGION = 128
        const val FY = 12                  // maze floor level (air starts here)
        const val WALL_H = 4
        const val P_LATTICE = 0; const val P_RUNES = 1; const val P_ECHOES = 2; const val P_CHIMES = 3; const val P_WHEELS = 4
        val puzzleNames = listOf("Picture Wall", "Rune Riddle", "Wandering Echoes", "Singing Stones", "Rune Wheels")

        private val cache = ConcurrentHashMap<Long, Any>()
        private val NONE = Any()

        /** The sanctum of a region, or null if that region has none. */
        fun of(seed: Int, rx: Int, rz: Int): Sanctum? {
            if (Cosmos.isAlien(seed)) return null
            val k = Chunk.key(rx, rz) xor (seed.toLong() shl 20)
            val v = cache.getOrPut(k) {
                val home = rx == 0 && rz == 0
                if (home || Noise.hash(rx, rz, 7, seed) < 0.72f) Sanctum(seed, rx, rz).let { s -> if (!home && Seas.of[seed]?.drowns(s.shaftX0 + 2, s.shaftZ0 + 2, 26f) == true) NONE else s } else NONE
            }
            return v as? Sanctum
        }

        fun forget() = cache.clear()
        fun regionOf(v: Int) = floor(v / REGION.toFloat()).toInt()

        fun near(seed: Int, x: Int, z: Int): Sanctum? {
            if (DeepFloor.isDeep(x, z) || Under.layer(x, z) > 0) return null
            // the first Sanctum lies across the line between two regions, so it's always checked by its own bounds
            if (x in 16..60 && z in -20..20) of(seed, 0, 0)?.let { if (it.containsXZ(x, z)) return it }
            val s = of(seed, regionOf(x), regionOf(z)) ?: return null
            return if (s.containsXZ(x, z)) s else null
        }
    }

    val rand = Random(Noise.hashInt(rx, rz, 99, seed))
    val tier: Int
    val n: Int                 // cells per side
    val size: Int              // blocks per side = n*3+1
    val ox: Int; val oz: Int   // maze corner
    val puzzle: Int
    // passages: east[cx][cz] true if open to (cx+1,cz); south[cx][cz] true if open to (cx,cz+1)
    private val east: Array<BooleanArray>
    private val south: Array<BooleanArray>
    val chamberC0: Int         // first chamber cell (chamber is 3x3 cells)
    val cx0: Int; val cz0: Int // chamber interior first block
    val altarX: Int; val altarZ: Int
    val chestX: Int; val chestZ: Int
    val tabletX: Int; val tabletY: Int; val tabletZ: Int
    // lattice panel on the chamber's north wall: 4x4 glyphs
    val panelX0: Int; val panelZ: Int
    val latticeStart = BooleanArray(16)
    // runes
    val runeX = IntArray(6); val runeZ = IntArray(6); val runeY = FY + 1
    val runeOrder: IntArray
    val riddle: String
    // echoes
    val pedestals = ArrayList<IntArray>()
    val plates = ArrayList<IntArray>()
    val lamps = HashSet<Long>()
    val shaftX0: Int; val shaftZ0: Int
    val loreIndex: Int
    // singing stones: a song to repeat; rune wheels: four dials to set
    val chimeOrder: IntArray
    val wheelStart = IntArray(4); val wheelTarget = IntArray(4)
    val wheelClue: String

    init {
        val home = rx == 0 && rz == 0
        val cxw = rx * REGION + REGION / 2; val czw = rz * REGION + REGION / 2
        val dist = sqrt((cxw * cxw + czw * czw).toFloat())
        tier = if (home) 0 else minOf(4, 1 + (dist / 420f).toInt())
        n = when (tier) { 0 -> 9; 1 -> 11; 2 -> 13; 3 -> 15; else -> 17 }
        size = n * 3 + 1
        if (home) { ox = 26; oz = -size / 2 } else {
            ox = rx * REGION + 12 + rand.nextInt(maxOf(1, REGION - size - 24))
            oz = rz * REGION + 12 + rand.nextInt(maxOf(1, REGION - size - 24))
        }
        val basePuzzle = rand.nextInt(3)
        // newer puzzles, chosen by a separate hash so older Sanctums keep their layouts
        puzzle = if (home) P_LATTICE else if (Noise.hash(rx, rz, 41, seed) < 0.4f) P_CHIMES + Noise.hashInt(rx, rz, 42, seed) % 2 else basePuzzle
        east = Array(n) { BooleanArray(n) }
        south = Array(n) { BooleanArray(n) }
        chamberC0 = n / 2 - 1
        carveMaze()
        cx0 = ox + chamberC0 * 3 + 1; cz0 = oz + chamberC0 * 3 + 1   // 8x8 interior
        altarX = cx0 + 4; altarZ = cz0 + 4
        chestX = altarX - 1; chestZ = altarZ
        panelX0 = cx0 + 2; panelZ = cz0 - 1
        tabletX = cx0 + 7; tabletY = FY + 1; tabletZ = cz0 - 1
        shaftX0 = ox - 7; shaftZ0 = oz - 1
        loreIndex = Noise.hashInt(rx, rz, 5, seed) % 1000

        // lattice: start solved (all lit) and press random tiles, so it is always solvable
        latticeStart.fill(true)
        val presses = 4 + tier * 2 + rand.nextInt(3)
        for (i in 0 until presses) press(latticeStart, rand.nextInt(16))
        if (latticeStart.all { it }) press(latticeStart, 5)
        latticeStart.fill(false)      // the wall is a picture to draw now (see Picture); it starts dark

        // runes: two on each of the east, west and south chamber walls
        val spots = listOf(
            intArrayOf(cx0 - 1, cz0 + 2), intArrayOf(cx0 - 1, cz0 + 5),
            intArrayOf(cx0 + 8, cz0 + 2), intArrayOf(cx0 + 8, cz0 + 5),
            intArrayOf(cx0 + 2, cz0 + 8), intArrayOf(cx0 + 5, cz0 + 8),
        ).shuffled(rand)
        for (i in 0 until 6) { runeX[i] = spots[i][0]; runeZ[i] = spots[i][1] }
        val len = minOf(6, 3 + tier)
        runeOrder = (0 until 6).shuffled(rand).take(len).toIntArray()
        riddle = Riddles.make(runeOrder, tier, rand)

        // dead ends far from the chamber hold echoes; some corridors hold warning plates
        val deadEnds = ArrayList<IntArray>()
        for (cz in 0 until n) for (cx in 0 until n) {
            if (inChamber(cx, cz)) continue
            var exits = 0
            if (cx < n - 1 && east[cx][cz]) exits++
            if (cx > 0 && east[cx - 1][cz]) exits++
            if (cz < n - 1 && south[cx][cz]) exits++
            if (cz > 0 && south[cx][cz - 1]) exits++
            if (exits == 1 && !(cx == 0 && cz == 0)) deadEnds.add(intArrayOf(cx, cz))
            else if (exits >= 3 && rand.nextFloat() < 0.12f + tier * 0.04f) plates.add(intArrayOf(ox + cx * 3 + 1 + rand.nextInt(2), oz + cz * 3 + 1 + rand.nextInt(2)))
        }
        // the roll of the dice inside the sort can, once in a long while, confuse it so badly that it gives up. Sanctums it
        // manages are kept just as they always were; the few it can't are put in order plainly, with each roll made only once
        val ends = deadEnds.toList()
        try { deadEnds.sortByDescending { abs(it[0] - n / 2) + abs(it[1] - n / 2) + rand.nextFloat() * 3 } } catch (_: IllegalArgumentException) {
            val rolls = ends.map { it to abs(it[0] - n / 2) + abs(it[1] - n / 2) + Noise.hash(it[0], it[1], 131, seed + rx * 31 + rz * 17) * 3 }
            deadEnds.clear(); rolls.sortedByDescending { it.second }.forEach { deadEnds.add(it.first) }
        }
        if (puzzle == P_ECHOES) for (d in deadEnds.take(3)) pedestals.add(intArrayOf(ox + d[0] * 3 + 1, oz + d[1] * 3 + 1))
        val r2 = Random(Noise.hashInt(rx, rz, 123, seed))
        val songLen = minOf(7, 3 + tier)
        chimeOrder = IntArray(songLen)
        for (i in 0 until songLen) { var v: Int; do { v = r2.nextInt(4) } while (i > 0 && v == chimeOrder[i - 1]); chimeOrder[i] = v }
        for (i in 0 until 4) { wheelTarget[i] = r2.nextInt(6); wheelStart[i] = (wheelTarget[i] + 1 + r2.nextInt(5)) % 6 }
        wheelClue = (0 until 4).joinToString(";\n") { "${listOf("first", "second", "third", "fourth")[it]}, ${Riddles.imageFor(wheelTarget[it], r2)}" }
        // lamps in some pillars
        for (pz in 0..n) for (px in 0..n) if (rand.nextFloat() < 0.16f) lamps.add(Chunk.key(ox + px * 3, oz + pz * 3))
    }

    private fun inChamber(cx: Int, cz: Int) = cx in chamberC0..chamberC0 + 2 && cz in chamberC0..chamberC0 + 2

    private fun carveMaze() {
        val seen = Array(n) { BooleanArray(n) }
        val stack = ArrayDeque<Int>()
        stack.addLast(0); seen[0][0] = true
        val dirs = intArrayOf(0, 1, 2, 3)
        while (stack.isNotEmpty()) {
            val cur = stack.last(); val cx = cur % n; val cz = cur / n
            dirs.shuffle(rand)
            var moved = false
            for (d in dirs) {
                val nx = cx + intArrayOf(1, 0, -1, 0)[d]; val nz = cz + intArrayOf(0, 1, 0, -1)[d]
                if (nx < 0 || nz < 0 || nx >= n || nz >= n || seen[nx][nz]) continue
                open(cx, cz, nx, nz); seen[nx][nz] = true; stack.addLast(nz * n + nx); moved = true; break
            }
            if (!moved) stack.removeLast()
        }
        // a few loops so it is a labyrinth, not a tree
        val loops = n * n / 9
        for (i in 0 until loops) {
            val cx = rand.nextInt(n - 1); val cz = rand.nextInt(n - 1)
            if (rand.nextBoolean()) east[cx][cz] = true else south[cx][cz] = true
        }
        // open the chamber into one room
        for (cz in chamberC0..chamberC0 + 2) for (cx in chamberC0..chamberC0 + 2) {
            if (cx < chamberC0 + 2) east[cx][cz] = true
            if (cz < chamberC0 + 2) south[cx][cz] = true
        }
        // the chamber's north wall holds the panel and tablet, so it stays shut
        if (chamberC0 > 0) for (cx in chamberC0..chamberC0 + 2) south[cx][chamberC0 - 1] = false
        reconnect()
    }

    /** Opens walls until every cell can be reached from the entrance. */
    private fun reconnect() {
        while (true) {
            val reach = Array(n) { BooleanArray(n) }
            val q = ArrayDeque<Int>(); q.add(0); reach[0][0] = true
            while (q.isNotEmpty()) {
                val c = q.removeFirst(); val x = c % n; val z = c / n
                fun go(nx: Int, nz: Int, open: Boolean) { if (open && !reach[nx][nz]) { reach[nx][nz] = true; q.add(nz * n + nx) } }
                if (x < n - 1) go(x + 1, z, east[x][z]); if (x > 0) go(x - 1, z, east[x - 1][z])
                if (z < n - 1) go(x, z + 1, south[x][z]); if (z > 0) go(x, z - 1, south[x][z - 1])
            }
            var fixed = false
            loop@ for (z in 0 until n) for (x in 0 until n) {
                if (reach[x][z]) continue
                // join to a reachable neighbor, never through the chamber's north wall
                val northOfChamber = z == chamberC0 - 1 && x in chamberC0..chamberC0 + 2
                if (x > 0 && reach[x - 1][z]) { east[x - 1][z] = true; fixed = true; break@loop }
                if (x < n - 1 && reach[x + 1][z]) { east[x][z] = true; fixed = true; break@loop }
                if (z > 0 && reach[x][z - 1]) { south[x][z - 1] = true; fixed = true; break@loop }
                if (z < n - 1 && reach[x][z + 1] && !northOfChamber) { south[x][z] = true; fixed = true; break@loop }
            }
            if (!fixed) return
        }
    }

    private fun open(ax: Int, az: Int, bx: Int, bz: Int) {
        when {
            bx == ax + 1 -> east[ax][az] = true
            bx == ax - 1 -> east[bx][bz] = true
            bz == az + 1 -> south[ax][az] = true
            else -> south[bx][bz] = true
        }
    }

    fun press(state: BooleanArray, i: Int) {
        val x = i % 4; val y = i / 4
        fun t(xx: Int, yy: Int) { if (xx in 0..3 && yy in 0..3) state[yy * 4 + xx] = !state[yy * 4 + xx] }
        t(x, y); t(x - 1, y); t(x + 1, y); t(x, y - 1); t(x, y + 1)
    }

    fun containsXZ(x: Int, z: Int): Boolean =
        (x in ox..ox + size - 1 && z in oz..oz + size - 1) || (x in shaftX0..shaftX0 + 4 && z in shaftZ0..shaftZ0 + 4) ||
            (x in ox - 2..ox - 1 && z in oz + 1..oz + 2)

    /** Bounds touching a chunk? (fast reject for the generator) */
    fun touchesChunk(ccx: Int, ccz: Int): Boolean {
        val x0 = ccx * 16; val z0 = ccz * 16
        return x0 + 15 >= shaftX0 - 3 && x0 <= ox + size + 1 && z0 + 15 >= minOf(oz, shaftZ0) - 3 && z0 <= oz + size + 1
    }

    /**
     * Block of the structure at a world position, or -1 to leave the terrain alone.
     * surfaceAt gives the terrain height of the shaft column (for the stair).
     */
    fun blockAt(x: Int, y: Int, z: Int, surface: Int): Int {
        // ---- spiral stair shaft
        if (x in shaftX0..shaftX0 + 4 && z in shaftZ0..shaftZ0 + 4) {
            val top = maxOf(surface, FY + 4)
            if (y < FY - 1 || y > top + 3) return -1
            val lx = x - shaftX0; val lz = z - shaftZ0
            val edge = lx == 0 || lz == 0 || lx == 4 || lz == 4
            if (edge) {
                // doorway east into the corridor
                if (lx == 4 && lz == 2 && y in FY..FY + 2) return B.AIR
                // lanterns up the walls, so you can always see the way up
                if (lx == 2 && (lz == 0 || lz == 4) && y in FY + 1 until top && (y - FY) % 4 == 1) return B.LANTERN
                if (y > top) return if ((lx == 0 || lx == 4) && (lz == 0 || lz == 4) && y <= top + 2) B.MOSSY else if ((lx == 0 || lx == 4) && (lz == 0 || lz == 4) && y == top + 3) B.LANTERN else -1
                return if (y == top && (lx + lz) % 2 == 0) B.MOSSY else B.ANCIENT
            }
            if (lx == 2 && lz == 2) return if (y <= top) B.ANCIENT else -1   // central pillar
            if (y == FY - 1) return B.ANCIENT_FLOOR
            // a ladder straight up the west side: the quick way out
            if (lx == 1 && lz == 2) return if (y <= top) B.LADDER else B.AIR
            val ring = ringIndex(lx, lz)
            // step k sits on ring cell k%8 at height FY-1+k
            var k = ring
            while (FY - 1 + k < y) k += 8
            if (FY - 1 + k == y && y <= top) return B.ANCIENT
            return B.AIR
        }
        // ---- corridor from shaft to maze
        if (x in ox - 2..ox - 1 && z in oz + 1..oz + 2) {
            if (y == FY - 1) return B.ANCIENT_FLOOR
            if (y in FY..FY + 2) return B.AIR
            if (y == FY + 3 || y == FY + 4) return B.ANCIENT
            return -1
        }
        if (x !in ox until ox + size || z !in oz until oz + size) return -1
        if (y < FY - 1 || y > FY + WALL_H) return -1
        if (y == FY - 1) {
            for (p in plates) if (p[0] == x && p[1] == z) return B.ANCIENT_FLOOR
            return B.ANCIENT_FLOOR
        }
        if (y == FY + WALL_H) return B.ANCIENT
        val lx = x - ox; val lz = z - oz
        // entrance in the west wall
        if (lx == 0 && (lz == 1 || lz == 2) && y <= FY + 2) return B.AIR
        val wx = lx % 3 == 0; val wz = lz % 3 == 0
        val cellX = lx / 3; val cellZ = lz / 3
        val wall: Boolean = when {
            wx && wz -> {
                // pillar; inside the chamber, pillars vanish
                val px = lx / 3; val pz = lz / 3
                !(px in chamberC0 + 1..chamberC0 + 2 && pz in chamberC0 + 1..chamberC0 + 2)
            }
            wx -> { val a = lx / 3 - 1; if (a < 0 || a >= n - 1) true else !east[a][cellZ] }
            wz -> { val a = lz / 3 - 1; if (a < 0 || a >= n - 1) true else !south[cellX][a] }
            else -> false
        }
        if (wall) {
            // chamber features set into the walls come first
            val f = chamberWall(x, y, z)
            if (f >= 0) return f
            if (wx && wz && y == FY + 2 && Chunk.key(x, z) in lamps && !nearChamber(x, z)) return B.GLYPH_ON
            val mossy = Noise.hash(x, y, z, seed + 3) < 0.18f
            return if (mossy) B.MOSSY else B.ANCIENT
        }
        // open floor space
        return chamberFloor(x, y, z) ?: run {
            if (y == FY) {
                for (p in plates) if (p[0] == x && p[1] == z) return B.PLATE
                for (p in pedestals) if (p[0] == x && p[1] == z) return B.PEDESTAL
            }
            B.AIR
        }
    }

    private fun nearChamber(x: Int, z: Int) = x in cx0 - 1..cx0 + 8 && z in cz0 - 1..cz0 + 8

    private fun chamberWall(x: Int, y: Int, z: Int): Int {
        if (x == tabletX && y == tabletY && z == tabletZ) return B.TABLET
        if (puzzle == P_LATTICE && z == panelZ && x in panelX0..panelX0 + 3 && y in FY..FY + 3) {
            val i = (FY + 3 - y) * 4 + (x - panelX0)
            return if (latticeStart[i]) B.GLYPH_ON else B.GLYPH_OFF
        }
        if (puzzle == P_RUNES && y == runeY) for (i in 0 until 6) if (runeX[i] == x && runeZ[i] == z) return B.RUNE0 + i
        if (puzzle == P_CHIMES && z == panelZ && x in panelX0..panelX0 + 3 && y == FY + 1) return B.GLYPH_OFF
        if (puzzle == P_WHEELS && z == panelZ && x in panelX0..panelX0 + 3 && y == FY + 1) return B.RUNE0 + wheelStart[x - panelX0]
        return -1
    }

    private fun chamberFloor(x: Int, y: Int, z: Int): Int? {
        if (x !in cx0..cx0 + 7 || z !in cz0..cz0 + 7) return null
        // seal cage around altar + chest
        val inCageX = x in altarX - 2..altarX + 1; val inCageZ = z in altarZ - 1..altarZ + 1
        if (inCageX && inCageZ && y <= FY + 2) {
            val interior = z == altarZ && x in altarX - 1..altarX && y < FY + 2
            if (!interior) return B.SEAL
            if (y == FY && x == altarX) return B.ALTAR
            if (y == FY && x == chestX) return B.CHEST
            return B.AIR
        }
        return B.AIR
    }

    /** True inside the stairwell's 5x5 footprint (or its corridor). */
    fun inShaft(x: Int, z: Int) = (x in shaftX0..shaftX0 + 4 && z in shaftZ0..shaftZ0 + 4)

    private fun ringIndex(lx: Int, lz: Int): Int {
        // inner ring of the 5x5 shaft, starting at the east-middle cell (next to the door) and going round
        val order = listOf(3 to 2, 3 to 3, 2 to 3, 1 to 3, 1 to 2, 1 to 1, 2 to 1, 3 to 1)
        return order.indexOf(lx to lz).coerceAtLeast(0)
    }

}

/** Builds rune riddles. Easy tiers speak in images; harder ones in relations you must reason out. */
object Riddles {
    fun imageFor(rune: Int, r: Random): String = images[rune][r.nextInt(images[rune].size)]
    private val images = listOf(
        listOf("what the fire leaves behind", "the gray that was once a forest", "the dust of a dead flame"),
        listOf("what the moon pulls and lets go", "the water that keeps returning", "the shore's slow breathing"),
        listOf("the rose's quiet teeth", "what guards the bramble", "the point that draws blood from the gentle hand"),
        listOf("the voice with no mouth", "what bends the grass and is never seen", "the traveler who never arrives"),
        listOf("what remains when the flesh forgets", "the white frame of every walker", "the last thing the grave keeps"),
        listOf("the eye that opens only at night", "the far fire that does not burn", "what the lost follow home"),
    )
    private val ordinals = listOf("first", "second", "third", "fourth", "fifth", "sixth")

    fun make(order: IntArray, tier: Int, r: Random): String {
        val len = order.size
        if (tier <= 1) {
            val lines = order.mapIndexed { i, rune -> "${ordinals[i].replaceFirstChar { it.uppercase() }}, wake ${images[rune].random(r)}." }
            return "The runes sleep in an order older than their names.\n\n" + lines.joinToString("\n") + "\n\nWake the wrong one and all fall back to sleep."
        }
        // relational clues: keep adding true statements until only one order fits
        val names = order.map { images[it].random(r) }
        val clues = ArrayList<String>()
        val facts = ArrayList<(IntArray) -> Boolean>()
        val candidates = ArrayList<IntArray>()
        permute(IntArray(len) { it }, 0, candidates)   // positions of slot i
        fun remaining() = candidates.count { p -> facts.all { it(p) } }
        var guard = 0
        while (remaining() > 1 && guard++ < 60) {
            when (r.nextInt(4)) {
                0 -> { val a = r.nextInt(len); clues += "${names[a].cap()} is woken ${ordinals[a]}."; facts += { p -> p[a] == a } }
                1 -> { val a = r.nextInt(len - 1); clues += "${names[a + 1].cap()} wakes immediately after ${names[a]}."; facts += { p -> p[a + 1] == p[a] + 1 } }
                2 -> { val a = r.nextInt(len); val b = r.nextInt(len); if (a != b) { val (lo, hi) = if (a < b) a to b else b to a; clues += "${names[lo].cap()} wakes before ${names[hi]}."; facts += { p -> p[lo] < p[hi] } } }
                else -> { if (r.nextBoolean()) { clues += "${names[len - 1].cap()} is the last to wake."; facts += { p -> p[len - 1] == len - 1 } } else { clues += "${names[0].cap()} wakes before all the others."; facts += { p -> p[0] == 0 } } }
            }
        }
        return "Six runes. Only $len will answer, and only in their true order.\n\n" + clues.distinct().shuffled(r).joinToString("\n") + "\n\nWake the wrong one and all fall back to sleep."
    }

    private fun String.cap() = replaceFirstChar { it.uppercase() }

    // candidates hold, for each named rune i (in true order), the slot it would occupy
    private fun permute(a: IntArray, k: Int, out: MutableList<IntArray>) {
        if (k == a.size) { out.add(a.copyOf()); return }
        for (i in k until a.size) {
            var t = a[k]; a[k] = a[i]; a[i] = t
            permute(a, k + 1, out)
            t = a[k]; a[k] = a[i]; a[i] = t
        }
    }
}
