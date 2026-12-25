package com.spyderrex.sigilwild.engine

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The inside of a space station of yours: a round deck under the open stars, as big as the station has grown, with a landing circle in
 * the middle, streets, a rim of glass, and a place for everything that's been added to it. Worked out afresh whenever it's walked on.
 */
object Deck {
    const val Y = 40
    /** What a station of each size and fittings looks like from here: by the id of the place, its size (1 to 5) and which fittings it has (bits). */
    val plans = ConcurrentHashMap<Long, IntArray>()
    fun radius(stage: Int) = if (stage <= 0) 0 else 9 + stage * 10
    class Plot(val x: Int, val z: Int, val ring: Int)
    /** Where things stand: four near the middle, eight round those, and so on outward. The first ten are kept for the fittings. */
    val plots: List<Plot> = (0 until 5).flatMap { r -> val n = 4 + r * 4; (0 until n).map { i -> val a = (i + 0.5f) * 6.2832f / n; Plot(Math.round(cos(a) * (13 + r * 10)), Math.round(sin(a) * (13 + r * 10)), r) } }
    fun plan(p: Planet) = plans[p.id] ?: intArrayOf(1, 0)
    fun height(p: Planet, x: Int, z: Int): Int { val r = radius(plan(p)[0]); return if (x * x + z * z <= r * r) Y else 6 }
    fun zone(p: Planet, x: Int, z: Int): Int { val d = x * x + z * z; val r = radius(plan(p)[0]); return if (d < 100) 0 else if (d > (r - 8) * (r - 8)) 2 else 1 }

    fun build(c: Chunk, p: Planet) {
        val (stage, mods) = plan(p); val rad = radius(stage); val x0 = c.cx * 16; val z0 = c.cz * 16; val s = p.seed
        fun set(x: Int, y: Int, z: Int, id: Int) { val lx = x - x0; val lz = z - z0; if (lx in 0..15 && lz in 0..15 && y in 1 until Chunk.H - 1) c.setRaw(lx, y, lz, id) }
        for (lz in 0 until 16) for (lx in 0 until 16) {
            val x = x0 + lx; val z = z0 + lz; val d = sqrt((x * x + z * z).toFloat()); if (d > rad) continue
            val ave = abs(x) <= 1 || abs(z) <= 1; val ring = abs((d - 8f) % 10f).let { it < 1.1f || it > 8.9f } && d > 9f; val rim = d > rad - 1f
            val top = when { rim -> B.HULL; d <= 7.6f -> if (d in 5.2f..6.2f) B.BRASS else if ((x + z) and 1 == 0) B.HULL else B.POLISHED_STONE; ave || ring -> B.POLISHED_STONE
                d < 10.5f -> B.GRASS; Noise.hash(floor(x / 5f).toInt(), floor(z / 5f).toInt(), 3, s) < 0.12f -> B.GRASS; Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0 -> B.STONE_BRICK; else -> B.HULL }
            set(x, Y, z, top); set(x, Y - 1, z, B.HULL); if (d < rad - 2) set(x, Y - 2, z, if ((x + z) % 5 == 0) B.BRASS else B.HULL)
            for (k in 3..(if (d < 4f) 22 else if (d < rad * 0.3f) 9 else if (d < rad * 0.6f) 5 else 0)) set(x, Y - k, z, if (k % 4 == 0 && d > 2f) B.BRASS else B.HULL)
            if (top == B.GRASS) { val r = Noise.hash(x, 5, z, s); val f = if (r < 0.16f) B.FLOWER_RED else if (r < 0.3f) B.MOONBLOOM else if (r < 0.62f) B.TALL_GRASS else -1; if (f > 0) set(x, Y + 1, z, f) }
            // the window all the way round
            if (rim) { val a = kotlin.math.atan2(z.toFloat(), x.toFloat()); val post = abs(sin(a * (rad / 2))) < 0.3f; set(x, Y + 1, z, if (post) B.HULL else B.SKYGLASS); set(x, Y + 2, z, if (post) B.HULL else B.SKYGLASS); if (post) { set(x, Y + 3, z, B.HULL); set(x, Y + 4, z, if (ave) B.AETHER_LAMP else B.BRASS) } }
            // lamps along the streets
            if (!rim && d > 10f && (abs(x) == 2 && Math.floorMod(z, 8) == 4 || abs(z) == 2 && Math.floorMod(x, 8) == 4)) { set(x, Y, z, B.STONE_BRICK); set(x, Y + 1, z, B.FENCE); set(x, Y + 2, z, B.FENCE); set(x, Y + 3, z, B.AETHER_LAMP) }
        }
        for (k in 0 until 8) { val a = (k + 0.5f) * 0.7854f; set(Math.round(cos(a) * 7.6f), Y, Math.round(sin(a) * 7.6f), B.AETHER_LAMP) }
        // the desk, where everything's run from
        for ((x, id) in listOf(-1 to B.HULL, 0 to B.CONSOLE, 1 to B.HULL)) set(x, Y + 1, -9, id); set(-1, Y + 2, -9, B.LANTERN); set(1, Y + 2, -9, B.LANTERN)
        for ((i, q) in plots.withIndex()) {
            if (q.ring >= stage) break; if (q.x + 4 < x0 || q.x - 4 > x0 + 15 || q.z + 4 < z0 || q.z - 4 > z0 + 15) continue
            val h = Noise.hashInt(i, 7, 11, s)
            // each faces the middle
            val rot = if (abs(q.x) > abs(q.z)) (if (q.x > 0) 1 else 3) else (if (q.z > 0) 2 else 0)
            val put = { dx: Int, dy: Int, dz: Int, id: Int -> val (ax, az) = when (rot) { 0 -> dx to dz; 1 -> -dz to dx; 2 -> -dx to -dz; else -> dz to -dx }; set(q.x + ax, Y + 1 + dy, q.z + az, id) }
            for (dz in -3..3) for (dx in -3..3) { put(dx, -1, dz, B.POLISHED_STONE); for (dy in 0..12) put(dx, dy, dz, B.AIR) }
            if (i < 10) { if (mods and (1 shl i) != 0) fitting(put, i, h) else empty(put) } else filler(put, h)
        }
    }

    private fun empty(put: (Int, Int, Int, Int) -> Unit) { for ((x, z) in listOf(-3 to -3, 3 to -3, -3 to 3, 3 to 3)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.LANTERN) }; for (z in -1..1) for (x in -1..1) { put(x, -1, z, B.GRASS); if ((x + z) and 1 == 0) put(x, 0, z, B.FLOWER_RED) } }
    private fun room(put: (Int, Int, Int, Int) -> Unit, w: Int, h: Int, wall: Int, roof: Int, y: Int = 0) {
        for (z in -w..w) for (x in -w..w) { val e = max(abs(x), abs(z)) == w; for (k in 0 until h) if (e) put(x, y + k, z, if (abs(x) == w && abs(z) == w) B.BRASS else if (k == 1 && (x + z) and 1 == 0) B.SKYGLASS else wall); put(x, y + h, z, roof) }
        if (y == 0) { put(0, 0, w, B.AIR); put(0, 1, w, B.AIR) }
    }
    private fun fitting(put: (Int, Int, Int, Int) -> Unit, i: Int, h: Int) { when (i) {
        0 -> { for (t in listOf(-2, 2)) for (y in 0..6) for (z in -1..1) for (x in -1..1) if (abs(x) + abs(z) < 2 || y in 1..5) put(t + x, y, z - 1, if (y == 3) B.HULL else B.BRASS); put(-2, 7, -1, B.AETHER_LAMP); put(2, 7, -1, B.AETHER_LAMP); for (x in -1..1) put(x, 5, -1, B.HULL); for (x in listOf(-2, 0, 2)) { put(x, 0, 2, B.FENCE); put(x, 1, 2, B.LANTERN) } }
        1 -> { for (f in 0..2) { room(put, 3, 3, B.HULL, B.HULL, f * 4); put(-1, f * 4, -2, B.BED); put(2, f * 4, -2, B.BED); put(0, f * 4 + 2, 0, B.LANTERN); for (y in 0..3) put(2, f * 4 + y, 2, B.LADDER) }; put(2, 12, 2, B.AIR); put(-1, 0, 0, B.BOOKSHELF) }
        2 -> { for (z in -3..3) for (x in -3..3) { val e = max(abs(x), abs(z)) == 3; put(x, -1, z, if (abs(x) + abs(z) < 2) B.WATER else B.GRASS); if (e && (x + z) and 1 == 0) put(x, 0, z, B.MOONBLOOM) }; for ((x, z) in listOf(-2 to -2, 2 to 2)) { for (y in 0..4) put(x, y, z, B.LOG); for (dy in 3..6) for (dz in -1..1) for (dx in -1..1) if (dy < 6 || dx == 0 && dz == 0) if (dx != 0 || dz != 0 || dy > 4) put(x + dx, dy, z + dz, B.BLOSSOM_LEAVES) }
            for ((x, z) in listOf(2 to -2, 1 to -2, 2 to -1)) { put(x, -1, z, B.FARMLAND); put(x, 0, z, B.CROPS) }; put(-2, 0, 2, B.LANTERN) }
        3 -> { for (t in listOf(-2, 2)) { for (x in -1..1) { put(t + x, 3, -1, if (t < 0) B.CAP_RED else B.CAP_BLUE); put(t + x, 3, 0, if (t < 0) B.CAP_RED else B.CAP_BLUE) }; for (x in listOf(-1, 1)) for (y in 0..2) put(t + x, y, -1, B.FENCE); put(t, 0, 0, B.COUNTER); put(t - 1, 0, 0, B.PLANKS); put(t + 1, 0, 0, B.PLANKS); put(t, 0, -2, B.URN) }; put(0, 0, 2, B.WELL); put(0, 3, -2, B.LANTERN); for (y in 0..2) put(0, y, -2, B.FENCE) }
        4 -> { for (x in listOf(-3, 3)) for (z in listOf(-3, 3)) for (y in 0..8) put(x, y, z, B.HULL); for (k in -3..3) { put(k, 9, -3, B.BRASS); put(k, 9, 3, B.BRASS); put(-3, 9, k, B.BRASS); put(3, 9, k, B.BRASS) }; put(0, 9, 0, B.AETHER_LAMP); for (k in -3..3) put(0, 9, k, B.BRASS); put(0, 9, 0, B.AETHER_LAMP)
            for (z in -2..2) { val w = if (abs(z) == 2) 0 else 1; for (x in -w..w) { put(x, 3, z, B.HULL); if (z < 1) put(x, 5, z, B.HULL) }; put(-w - 1, 4, z, if (z < 0) B.HULL else B.FENCE); put(w + 1, 4, z, if (z < 1) B.HULL else B.FENCE) }; for ((x, z) in listOf(-1 to -1, 1 to 1)) for (y in 0..2) put(x, y, z, B.FENCE); put(2, 0, 3, B.CONSOLE); put(-2, 0, 3, B.BENCH) }
        5 -> { for (z in -2..2) for (x in -2..2) for (y in 0..1) if (abs(x) + abs(z) < 4) put(x, y, z, B.OBSIDIAN); for (y in 2..4) for (z in -1..1) for (x in -1..1) put(x, y, z, if (y == 3) B.HULL else B.BRASS); for (k in 2..5) { put(-1, 4, k - 1, B.HULL); put(1, 4, k - 1, B.HULL) }; put(0, 5, 0, B.AETHER_LAMP); put(-1, 4, 5, B.EMBER_VENT); put(1, 4, 5, B.EMBER_VENT) }
        6 -> { room(put, 3, 3, B.HULL, B.HULL); for (y in 0..3) { val r = 3 - y; for (z in -r..r) for (x in -r..r) if (max(abs(x), abs(z)) == r) put(x, 4 + y, z, B.SKYGLASS) }; put(0, 0, -1, B.TELESCOPE); put(-2, 0, -2, B.BOOKSHELF); put(2, 0, -2, B.BOOKSHELF); put(-2, 1, -2, B.LANTERN) }
        7 -> { room(put, 3, 3, B.PLANKS, B.HULL); for (x in -1..1) { put(x, 0, -3, B.SKYGLASS); put(x, 1, -3, B.SKYGLASS); put(x, 2, -3, B.SKYGLASS) }; put(-2, 0, 0, B.COUNTER); put(-2, 0, -1, B.PLANKS); put(-2, 1, -1, B.LANTERN); put(1, 0, -1, B.FENCE); put(2, 0, 1, B.FENCE); put(0, 2, 0, B.LANTERN); put(0, 4, 3, B.LANTERN) }
        8 -> { for (k in 0 until 16) { val a = k * 0.3927f; val x = Math.round(cos(a) * 3f); val y = Math.round(sin(a) * 3f) + 3; put(x, y, -1, if (k % 4 == 0) B.AETHER_LAMP else B.BRASS) }; for (x in -1..1) for (y in 1..4) put(x, y, -1, B.CRYSTAL); put(0, 0, 0, B.WAYGATE); put(-1, 0, -1, B.BRASS); put(1, 0, -1, B.BRASS); put(0, 0, -1, B.BRASS) }
        else -> { room(put, 3, 4, B.SKYGLASS, B.HULL); put(-2, 0, -2, B.AETHER_FORGE); put(0, 0, -2, B.BENCH); put(2, 0, -2, B.FURNACE); put(-2, 0, 0, B.BOOKSHELF); put(2, 0, 0, B.CLOCK); put(0, 3, 0, B.AETHER_LAMP); put(0, 5, 0, B.BRASS); put(0, 6, 0, B.BRASS); put(0, 7, 0, B.AETHER_LAMP) }
    } }
    /** The rest of a town in the sky: homes, towers, gardens, crates, masts. */
    private fun filler(put: (Int, Int, Int, Int) -> Unit, h: Int) { when (h % 6) {
        0, 1 -> { val n = 1 + h / 7 % 3; for (f in 0 until n) { room(put, 2 + h / 5 % 2, 3, if (h % 2 == 0) B.HULL else B.MARBLE, B.HULL, f * 4); put(0, f * 4 + 2, 0, B.LANTERN); put(-1, f * 4, -1, B.BED) }; put(0, n * 4, 0, B.AETHER_LAMP) }
        2 -> { val t = 7 + h / 7 % 5; for (y in 0 until t) for (z in -1..1) for (x in -1..1) if (max(abs(x), abs(z)) == 1) put(x, y, z, if (y % 3 == 1) B.SKYGLASS else B.HULL); for (z in -1..1) for (x in -1..1) put(x, t.coerceAtMost(11), z, B.BRASS); put(0, 1, 0, B.AETHER_LAMP); put(0, t.coerceAtMost(11) + 1, 0, B.AETHER_LAMP) }
        3 -> { for (z in -2..2) for (x in -2..2) put(x, -1, z, B.GRASS); for (y in 0..3) put(0, y, 0, B.LOG); for (dy in 2..5) for (dz in -2..2) for (dx in -2..2) if (dx * dx + dz * dz + (dy - 3) * (dy - 3) * 2 <= 5 && (dx != 0 || dz != 0 || dy > 3)) put(dx, dy, dz, if (h / 11 % 2 == 0) B.BLOSSOM_LEAVES else B.LEAVES); for ((x, z) in listOf(-2 to 2, 2 to -2, 2 to 2)) put(x, 0, z, B.FLOWER_RED); put(-2, 0, -2, B.LANTERN) }
        4 -> { for ((x, z) in listOf(-2 to -2, -1 to -2, -2 to -1, 2 to 1, 2 to 2, 1 to 2, 2 to -2)) { put(x, 0, z, if ((x + z) % 2 == 0) B.TIMBER else B.HULL); if (h / (x + 5) % 3 == 0) put(x, 1, z, B.TIMBER) }; put(0, 0, 0, B.FENCE); put(0, 1, 0, B.LANTERN) }
        else -> { for (y in 0..8) put(0, y, 0, B.HULL); for (k in 1..3) for (y in listOf(4, 5, 7, 8)) { put(k, y, 0, B.SKYGLASS); put(-k, y, 0, B.SKYGLASS) }; put(0, 9, 0, B.AETHER_LAMP) }
    } }
}
