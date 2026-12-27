package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * A Catacomb: rooms and passages of old brick under the earth, reached by a ladder shaft
 * beneath a ruined arch, with a guardian waiting in its deepest hall. Its walls can be dug
 * through, so you can never be trapped.
 */
class Dungeon(val seed: Int, val rx: Int, val rz: Int, val ex: Int, val ez: Int, val surface: Int, val tier: Int) {
    companion object {
        const val REGION = 176
        const val CELL = 11            // room pitch: 9 inside + walls
        const val FY = 14              // floor height of the halls
        const val H = 5                // room height (boss hall is taller)
        private val cache = java.util.concurrent.ConcurrentHashMap<Long, Any>()
        private object None
        val bossNames = listOf("The Hollow King", "Matriarch of Bone", "The Thornmother", "The Chandler", "The Tolling Knight", "The Loomkeeper", "Snip and Sever")

        fun regionOf(v: Int) = Math.floorDiv(v, REGION)
        fun forget() = cache.clear()

        fun of(seed: Int, rx: Int, rz: Int, gen: WorldGen): Dungeon? {
            if (Cosmos.isAlien(seed)) return null
            val k = Chunk.key(rx, rz) xor (seed.toLong() shl 22)
            cache[k]?.let { return it as? Dungeon }
            val d = compute(seed, rx, rz, gen)
            if (cache.size > 2048) cache.clear()
            cache[k] = d ?: None
            return d
        }

        private fun compute(seed: Int, rx: Int, rz: Int, gen: WorldGen): Dungeon? {
            val s = seed + 733
            if (Noise.hash(rx, rz, 1, s) > 0.6f) return null
            val ex = rx * REGION + 24 + Noise.hashInt(rx, rz, 2, s) % (REGION - 90)
            val ez = rz * REGION + 24 + Noise.hashInt(rx, rz, 3, s) % (REGION - 90)
            if (ex * ex + ez * ez < 110 * 110) return null
            val size = 4 * CELL + 1
            for ((dx, dz) in listOf(0 to 0, size to 0, 0 to size, size to size, size / 2 to size / 2, -8 to -8)) if (Sanctum.near(seed, ex + dx, ez + dz) != null || gen.seas.drowns(ex + dx, ez + dz, 22f)) return null
            val h = gen.height(ex, ez)
            if (h < FY + 10 || h <= Chunk.SEA) return null
            val tier = (sqrt((ex * ex + ez * ez).toFloat()) / 500f).toInt().coerceAtMost(3)
            return Dungeon(seed, rx, rz, ex, ez, h, tier)
        }

        /** The dungeon whose bounds contain this column, if any. */
        fun at(seed: Int, x: Int, z: Int, gen: WorldGen): Dungeon? {
            if (DeepFloor.isDeep(x, z) || Under.layer(x, z) > 0) return null
            val rx = regionOf(x); val rz = regionOf(z)
            for (dz in -1..0) for (dx in -1..0) { val d = of(seed, rx + dx, rz + dz, gen) ?: continue; if (d.contains(x, z)) return d }
            return null
        }

        fun nearest(seed: Int, x: Float, z: Float, gen: WorldGen, r: Int = 2): Dungeon? {
            if (DeepFloor.isDeep(x.toInt(), z.toInt()) || Under.layer(x, z) > 0) return null
            val rx = regionOf(x.toInt()); val rz = regionOf(z.toInt())
            var best: Dungeon? = null; var bd = Float.MAX_VALUE
            for (dz in -r..r) for (dx in -r..r) { val d = of(seed, rx + dx, rz + dz, gen) ?: continue; val dd = (d.ex - x) * (d.ex - x) + (d.ez - z) * (d.ez - z); if (dd < bd) { bd = dd; best = d } }
            return best
        }
    }

    val n = 4
    // the halls start just past the entrance
    val ox = ex - 5; val oz = ez + 6
    val key: Long get() = Chunk.key(rx, rz)
    val bossKind = if (tier == 0 || Math.floorMod(Noise.hashInt(rx, rz, 10, seed + 733), 5) < 2) Math.floorMod(Noise.hashInt(rx, rz, 9, seed + 733), 3) else 3 + Math.floorMod(Noise.hashInt(rx, rz, 11, seed + 733), 4)
    val bossName get() = bossNames[bossKind]

    private val east = Array(n) { BooleanArray(n) }    // opening from (i,j) to (i+1,j)
    private val south = Array(n) { BooleanArray(n) }   // opening from (i,j) to (i,j+1)
    val bossI: Int; val bossJ: Int
    private val loot = Array(n) { BooleanArray(n) }

    init {
        // a spanning tree from the entrance room (0,0), plus a few loops
        val r = java.util.Random(seed * 31L + rx * 7919L + rz)
        val seen = Array(n) { BooleanArray(n) }
        val stack = ArrayList<IntArray>(); stack += intArrayOf(0, 0); seen[0][0] = true
        while (stack.isNotEmpty()) {
            val c = stack.last()
            val opts = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).map { (a, b) -> intArrayOf(c[0] + a, c[1] + b) }.filter { it[0] in 0 until n && it[1] in 0 until n && !seen[it[0]][it[1]] }
            if (opts.isEmpty()) { stack.removeAt(stack.size - 1); continue }
            val o = opts[r.nextInt(opts.size)]
            link(c[0], c[1], o[0], o[1]); seen[o[0]][o[1]] = true; stack += o
        }
        repeat(3) { val i = r.nextInt(n - 1); val j = r.nextInt(n); east[i][j] = true }
        // the guardian's hall is the room farthest from the entrance
        val dist = Array(n) { IntArray(n) { -1 } }; dist[0][0] = 0
        val q = ArrayDeque<IntArray>(); q += intArrayOf(0, 0)
        var far = intArrayOf(0, 0)
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            if (dist[c[0]][c[1]] > dist[far[0]][far[1]]) far = c
            for ((a, b) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val i = c[0] + a; val j = c[1] + b
                if (i !in 0 until n || j !in 0 until n || dist[i][j] >= 0 || !open(c[0], c[1], i, j)) continue
                dist[i][j] = dist[c[0]][c[1]] + 1; q += intArrayOf(i, j)
            }
        }
        bossI = far[0]; bossJ = far[1]
        for (i in 0 until n) for (j in 0 until n) loot[i][j] = (i != 0 || j != 0) && !(i == bossI && j == bossJ) && r.nextFloat() < 0.3f
    }

    private fun link(a: Int, b: Int, c: Int, d: Int) { if (a == c) south[a][minOf(b, d)] = true else east[minOf(a, c)][b] = true }
    private fun open(a: Int, b: Int, c: Int, d: Int) = if (a == c) south[a][minOf(b, d)] else east[minOf(a, c)][b]

    val x0 get() = ox; val z0 get() = ez - 3
    val x1 get() = ox + n * CELL; val z1 get() = oz + n * CELL
    fun contains(x: Int, z: Int) = x in x0..x1 && z in z0..z1
    fun touches(cx: Int, cz: Int) = cx * 16 + 15 >= x0 && cx * 16 <= x1 && cz * 16 + 15 >= z0 && cz * 16 <= z1
    fun inside(x: Float, y: Float, z: Float) = x >= ox && x <= x1 && z >= oz && z <= z1 && y < FY + H + 3 && y > FY - 3

    /** The room cell a point is in, or null. */
    fun cellOf(x: Int, z: Int): Pair<Int, Int>? { val i = Math.floorDiv(x - ox, CELL); val j = Math.floorDiv(z - oz, CELL); return if (i in 0 until n && j in 0 until n) i to j else null }
    fun roomCentre(i: Int, j: Int) = (ox + i * CELL + CELL / 2 + 0.5f) to (oz + j * CELL + CELL / 2 + 0.5f)
    fun isBossRoom(x: Int, z: Int) = cellOf(x, z) == (bossI to bossJ)
    fun bossChest(): Triple<Int, Int, Int> { val (cx, cz) = roomCentre(bossI, bossJ); return Triple(cx.toInt(), FY, cz.toInt() + 2) }
    /** Behind the guardian, a gate to the Deep, against a wall of its hall that has no door. */
    val deepGate: IntArray? by lazy {
        val (cx, cz) = roomCentre(bossI, bossJ); val x = cx.toInt(); val z = cz.toInt()
        when {
            bossJ == 0 || !open(bossI, bossJ - 1, bossI, bossJ) -> intArrayOf(x, FY, z - 4)
            bossI == 0 || !open(bossI - 1, bossJ, bossI, bossJ) -> intArrayOf(x - 4, FY, z)
            bossI == n - 1 || !open(bossI, bossJ, bossI + 1, bossJ) -> intArrayOf(x + 4, FY, z)
            else -> null
        }
    }
    fun lootChest(i: Int, j: Int): Triple<Int, Int, Int>? = if (loot[i][j]) Triple(ox + i * CELL + 2, FY, oz + j * CELL + 2) else null

    /** Block at a position, or -1 to leave the world as it is. */
    fun blockAt(x: Int, y: Int, z: Int): Int {
        // ---- the ruined arch and the ladder shaft down
        if (x in ex - 3..ex + 3 && z in ez - 3..ez + 3) {
            val lx = x - ex; val lz = z - ez
            val ring = abs(lx) == 3 || abs(lz) == 3
            if (y > surface) {
                if (y > surface + 5) return -1
                // four broken pillars with a lintel over the shaft
                if (abs(lx) == 3 && abs(lz) == 3) return if (y <= surface + 3 + (Noise.hashInt(x, z, 4, seed) % 2)) (if ((y + x) % 3 == 0) B.CRACKED_BRICK else B.STONE_BRICK) else -1
                if (y == surface + 4 && (abs(lx) <= 3 && lz == -3)) return B.STONE_BRICK
                if (y == surface + 1 && abs(lx) <= 1 && abs(lz) <= 1) return if (lx == 0 && lz == 0) B.AIR else -1
                return if (abs(lx) <= 1 && abs(lz) <= 1) B.AIR else -1
            }
            if (y < FY - 1) return -1
            if (abs(lx) <= 1 && abs(lz) <= 1) {
                if (y == FY - 1) return B.STONE_BRICK
                if (lx == -1 && lz == 0) return B.LADDER
                return B.AIR
            }
            if (abs(lx) == 2 || abs(lz) == 2) {
                if (lx == 0 && lz == -2 && (y - FY) % 4 == 2) return B.LANTERN
                // a passage from the shaft bottom into the first hall
                if (lz == 2 && lx in -1..1 && y in FY..FY + 2) return B.AIR
                return if (y >= surface - 1) -1 else B.STONE_BRICK
            }
            if (ring && y < surface - 1) return if (lz == 3 && lx in -1..1 && y in FY..FY + 2) B.AIR else B.STONE_BRICK
            return -1
        }
        // a short passage south from the shaft to the first hall's door
        if (x in ex - 1..ex + 1 && z in ez + 4 until oz) {
            if (y == FY - 1) return B.STONE_BRICK
            if (y in FY..FY + 2) return B.AIR
            if (y == FY + 3) return B.CRACKED_BRICK
            return -1
        }
        // ---- the halls
        if (x < ox || z < oz || x > x1 || z > z1) return -1
        val i = Math.floorDiv(x - ox, CELL).coerceAtMost(n - 1); val j = Math.floorDiv(z - oz, CELL).coerceAtMost(n - 1)
        val lx = x - ox - i * CELL; val lz = z - oz - j * CELL
        val boss = i == bossI && j == bossJ
        val top = FY + (if (boss) H + 2 else H)
        if (y < FY - 1 || y > top) return -1
        if (y == FY - 1) return if (boss) B.POLISHED_STONE else if (Noise.hashInt(x, z, 5, seed) % 9 == 0) B.CRACKED_BRICK else B.STONE_BRICK
        if (y == top) return B.CRACKED_BRICK
        val wallX = lx == 0 || x == x1; val wallZ = lz == 0 || z == z1
        // doors between rooms
        if (lx == 0 && i > 0 && lz in 4..6 && y < FY + 3 && open(i - 1, j, i, j)) return B.AIR
        if (lz == 0 && j > 0 && lx in 4..6 && y < FY + 3 && open(i, j - 1, i, j)) return B.AIR
        if (i == 0 && j == 0 && lz == 0 && x in ex - 1..ex + 1 && y < FY + 3) return B.AIR
        if (wallX || wallZ) {
            // lanterns on the walls, mid-height
            if (y == FY + 2 && ((lx == 0 && lz == 2) || (lz == 0 && lx == 2))) return B.LANTERN
            return if (Noise.hashInt(x, y * 31 + z, 6, seed) % 5 == 0) B.CRACKED_BRICK else B.STONE_BRICK
        }
        // room furnishings
        val h = Noise.hashInt(i, j, 7, seed)
        if (boss) {
            val (cx, cz) = roomCentre(i, j)
            val dx = x - cx.toInt(); val dz = z - cz.toInt()
            if (abs(dx) == 3 && abs(dz) == 3 && y < top) return B.POLISHED_STONE          // four great pillars
            if (abs(dx) == 3 && abs(dz) == 3 && y == top - 1) return B.LANTERN
            if (dx == 0 && dz == 2 && y == FY) return B.CHEST
            deepGate?.let { if (x == it[0] && y == it[1] && z == it[2]) return B.DEEP_GATE }
            if (dx == 0 && dz == 3 && y == FY) return B.ALTAR_USED
            return B.AIR
        }
        if (h % 3 == 0 && (lx == 3 || lx == 7) && (lz == 3 || lz == 7) && y < top) return B.STONE_BRICK   // pillars
        if (loot[i][j] && lx == 2 && lz == 2 && y == FY) return B.CHEST
        if (y == FY && (h shr 3) % 4 == 0 && lx == 8 && lz in 7..8) return B.URN
        if (y == FY && (h shr 5) % 3 == 0 && lx == 1 && lz == 8) return B.URN
        return B.AIR
    }
}
