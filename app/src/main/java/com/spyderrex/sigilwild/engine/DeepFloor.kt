package com.spyderrex.sigilwild.engine

import kotlin.math.abs

/**
 * One floor of the Deep: the dungeon that keeps going down. Floors aren't stacked in the ground (there would never be room);
 * each is woven somewhere far beyond the edge of the walkable world, and Deepgates carry you from one to the next.
 * Only the floor you stand on exists. Its shape comes from the world's seed, the run and the depth.
 */
class DeepFloor(val seed: Int, val run: Int, val depth: Int, val slot: Int) {
    companion object {
        /** Everything from here on out belongs to the Deep. */
        const val FAR = 60000
        const val PITCH = 256
        const val SLOTS = 64
        const val CELL = 11
        const val FY = 20
        const val H = 6
        const val WARDEN = 0; const val RUNES = 1; const val SHARDS = 2; const val GUARDIAN = 3
        fun isDeep(x: Int, z: Int) = x >= FAR - 512 && z >= FAR - 512
        val bands = listOf("The Upper Halls", "The Cinder Stair", "The Rotgarden", "The Cold Below", "The Loomworks")
    }

    val band get() = ((depth - 1) / 5) % bands.size
    val bandName get() = bands[band] + (if (depth > 25) ", deeper still" else "")
    val kind: Int
    val n = (3 + depth / 4).coerceAtMost(6)
    val x0 = FAR + (slot % SLOTS) * PITCH; val z0 = FAR + (slot / SLOTS % SLOTS) * PITCH
    val x1 = x0 + n * CELL; val z1 = z0 + n * CELL
    private val rs = seed * 31 + run * 7907 + depth * 131

    private val east = Array(n) { BooleanArray(n) }
    private val south = Array(n) { BooleanArray(n) }
    private val dist = Array(n) { IntArray(n) { -1 } }
    val endI: Int; val endJ: Int
    /** Rooms that hold something to find: three for runes or shards. */
    val marks = ArrayList<Pair<Int, Int>>()
    /** For a floor of runes: the order they must be woken in, as rune numbers, and which stone stands in which marked room. */
    val order: IntArray; val stones: IntArray
    private val chest = Array(n) { BooleanArray(n) }

    init {
        val r = java.util.Random(rs.toLong() * 2654435761L)
        kind = if (depth % 5 == 0) GUARDIAN else r.nextInt(3)
        val seen = Array(n) { BooleanArray(n) }
        val stack = ArrayList<IntArray>(); stack += intArrayOf(0, 0); seen[0][0] = true
        while (stack.isNotEmpty()) {
            val c = stack.last()
            val opts = SIDES.map { (a, b) -> intArrayOf(c[0] + a, c[1] + b) }.filter { it[0] in 0 until n && it[1] in 0 until n && !seen[it[0]][it[1]] }
            if (opts.isEmpty()) { stack.removeAt(stack.size - 1); continue }
            val o = opts[r.nextInt(opts.size)]
            link(c[0], c[1], o[0], o[1]); seen[o[0]][o[1]] = true; stack += o
        }
        repeat(n) { val i = r.nextInt(n - 1); val j = r.nextInt(n); if (r.nextBoolean()) east[i][j] = true else south[j][i] = true }
        dist[0][0] = 0
        val q = ArrayDeque<IntArray>(); q += intArrayOf(0, 0); var far = intArrayOf(0, 0)
        while (q.isNotEmpty()) {
            val c = q.removeFirst()
            if (dist[c[0]][c[1]] > dist[far[0]][far[1]]) far = c
            for ((a, b) in SIDES) { val i = c[0] + a; val j = c[1] + b
                if (i !in 0 until n || j !in 0 until n || dist[i][j] >= 0 || !open(c[0], c[1], i, j)) continue
                dist[i][j] = dist[c[0]][c[1]] + 1; q += intArrayOf(i, j) }
        }
        endI = far[0]; endJ = far[1]
        val rooms = ArrayList<Pair<Int, Int>>(); for (i in 0 until n) for (j in 0 until n) if ((i != 0 || j != 0) && !(i == endI && j == endJ)) rooms += i to j
        rooms.shuffle(r)
        if (kind == RUNES || kind == SHARDS) marks.addAll(rooms.take(3))
        val runes = (0 until 6).shuffled(r).take(3).toIntArray()
        stones = runes; order = runes.toList().shuffled(r).toIntArray()
        for ((i, j) in rooms) if ((i to j) !in marks) chest[i][j] = r.nextFloat() < 0.34f
        if (rooms.none { (i, j) -> chest[i][j] }) rooms.firstOrNull { it !in marks }?.let { (i, j) -> chest[i][j] = true }
    }

    private fun link(a: Int, b: Int, c: Int, d: Int) { if (a == c) south[a][minOf(b, d)] = true else east[minOf(a, c)][b] = true }
    private fun open(a: Int, b: Int, c: Int, d: Int) = if (a == c) south[a][minOf(b, d)] else east[minOf(a, c)][b]

    fun touches(cx: Int, cz: Int) = cx * 16 + 15 >= x0 - 1 && cx * 16 <= x1 + 1 && cz * 16 + 15 >= z0 - 1 && cz * 16 <= z1 + 1
    fun cellOf(x: Int, z: Int): Pair<Int, Int>? { val i = Math.floorDiv(x - x0, CELL); val j = Math.floorDiv(z - z0, CELL); return if (i in 0 until n && j in 0 until n) i to j else null }
    fun cx(i: Int) = x0 + i * CELL + CELL / 2
    fun cz(j: Int) = z0 + j * CELL + CELL / 2
    /** You arrive in the middle of the first room, facing in. The gate behind you leads back to the surface. */
    val startX get() = cx(0) + 0.5f; val startZ get() = cz(0) + 0.5f
    fun upGate() = intArrayOf(cx(0) - 3, FY, cz(0) - 3)
    fun downGate() = intArrayOf(cx(endI), FY, cz(endJ))
    fun tablet() = intArrayOf(cx(0) + 3, FY + 1, cz(0) - 4)
    fun markAt(k: Int) = intArrayOf(cx(marks[k].first), if (kind == RUNES) FY + 1 else FY, cz(marks[k].second))
    fun chestAt(i: Int, j: Int): IntArray? = if (chest[i][j]) intArrayOf(cx(i) + (if ((i + j) % 2 == 0) 3 else -3), FY, cz(j) + 3) else null

    private val wall: Int; private val wall2: Int; private val ground: Int; private val ground2: Int; private val lamp: Int; private val pillar: Int
    init {
        val p = when (band) {
            0 -> intArrayOf(B.STONE_BRICK, B.CRACKED_BRICK, B.STONE_BRICK, B.CRACKED_BRICK, B.LANTERN, B.POLISHED_STONE)
            1 -> intArrayOf(B.BASALT, B.BASALT, B.ASH, B.BASALT, B.EMBER_VENT, B.BASALT)
            2 -> intArrayOf(B.STEM, B.PALE_LOG, B.MYCEL, B.MUD, B.CAP_BLUE, B.STEM)
            3 -> intArrayOf(B.ICE, B.SNOW, B.SNOW, B.ICE, B.AETHER_LAMP, B.ICE)
            else -> intArrayOf(B.POLISHED_STONE, B.BRASS, B.POLISHED_STONE, B.STONE_BRICK, B.AETHER_LAMP, B.BRASS)
        }
        wall = p[0]; wall2 = p[1]; ground = p[2]; ground2 = p[3]; lamp = p[4]; pillar = p[5]
    }

    private fun h(x: Int, y: Int, z: Int, k: Int) = Noise.hashInt(x + y * 31, z, k, rs)

    fun blockAt(x: Int, y: Int, z: Int): Int {
        if (y <= 1) return B.BEDROCK
        val top0 = FY + H + 4
        if (y > top0) return B.AIR
        if (y == top0) return B.BEDROCK
        if (x < x0 || z < z0 || x > x1 || z > z1) return B.STONE
        val i = Math.floorDiv(x - x0, CELL).coerceAtMost(n - 1); val j = Math.floorDiv(z - z0, CELL).coerceAtMost(n - 1)
        val lx = x - x0 - i * CELL; val lz = z - z0 - j * CELL
        val end = i == endI && j == endJ; val start = i == 0 && j == 0
        val top = FY + (if (end) H + 2 else H)
        if (y < FY - 1 || y > top) return B.STONE
        if (y == FY - 1) {
            if (!start && !end && h(i, 0, j, 11) % 5 == 0 && lx in 7..9 && lz in 2..4) return if (band == 1) B.EMBER_VENT else if (band == 3) B.ICE else B.WATER      // a pool, or a vent of heat
            return if (end && abs(lx - 5) <= 2 && abs(lz - 5) <= 2) pillar else if (h(x, 0, z, 5) % 7 == 0) ground2 else ground
        }
        if (y == top) return if (h(x, 1, z, 6) % 4 == 0) wall2 else wall
        if (lx == 0 && i > 0 && lz in 4..6 && y < FY + 3 && open(i - 1, j, i, j)) return B.AIR
        if (lz == 0 && j > 0 && lx in 4..6 && y < FY + 3 && open(i, j - 1, i, j)) return B.AIR
        if (lx == 0 || x == x1 || lz == 0 || z == z1) {
            if (y == FY + 3 && ((lx == 0 && (lz == 2 || lz == 8)) || (lz == 0 && (lx == 2 || lx == 8)) || (x == x1 && lz == 5) || (z == z1 && lx == 5))) return lamp
            return if (h(x, y, z, 7) % 5 == 0) wall2 else wall
        }
        // ---- furnishings
        val dx = lx - 5; val dz = lz - 5; val f = y - FY
        if (start) {
            val u = upGate(); if (x == u[0] && y == u[1] && z == u[2]) return B.DEEP_GATE
            if (kind == RUNES) { val t = tablet(); if (x == t[0] && z == t[2]) return if (f == 0) pillar else if (f == 1) B.TABLET else B.AIR }
            return if (abs(dx) == 4 && abs(dz) == 4 && f == 0) B.LANTERN else B.AIR
        }
        if (end) {
            if (dx == 0 && dz == 0 && f == 0) return B.DEEP_GATE
            if (abs(dx) == 3 && abs(dz) == 3) return if (y == top - 1) lamp else if (f < H) pillar else B.AIR
            return B.AIR
        }
        val m = marks.indexOf(i to j)
        if (m >= 0) {
            if (dx == 0 && dz == 0) return if (kind == SHARDS) (if (f == 0) B.PEDESTAL else B.AIR) else if (f == 0) pillar else if (f == 1) B.RUNE0 + stones[m] else B.AIR
            if (abs(dx) == 2 && abs(dz) == 2 && f == 0 && band != 2) return B.LANTERN
            return B.AIR
        }
        chestAt(i, j)?.let { c -> if (x == c[0] && y == c[1] && z == c[2]) return B.CHEST }
        val room = h(i, 3, j, 8) % 6
        when (room) {
            0 -> if ((lx == 3 || lx == 7) && (lz == 3 || lz == 7)) return pillar
            1 -> if (dx == 0 && dz == 0) return pillar else if (abs(dx) + abs(dz) == 1 && f == 0) return if (band == 2) B.MUSHROOM else B.URN
            2 -> if (f == 0 && abs(dz) == 2 && abs(dx) <= 2 && h(x, 2, z, 9) % 3 != 0) return wall2          // broken walls to fight around
            3 -> if (f <= 1 && abs(dx) == 2 && abs(dz) <= 1) return if (band == 4) B.BOOKSHELF else wall2
            4 -> if (f == 0 && h(x, 2, z, 10) % 17 == 0) return if (band == 2) B.MUSHROOM else B.URN
        }
        return B.AIR
    }
}
private val SIDES = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
