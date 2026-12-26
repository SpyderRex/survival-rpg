package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** What stands out on the water: barges, then rigs on legs, then platforms like small steel towns. */
object SeaWorks {
    /** How high the deck you'd walk on stands over the water, at each size. */
    fun deck(stage: Int) = intArrayOf(1, 1, 7, 9, 9)[stage]
    fun rig(g: Game, d: Dig, stage: Int): List<IntArray> {
        val gen = g.world.gen; val L = d.y; val l = ArrayList<IntArray>(); fun put(x: Int, y: Int, z: Int, id: Int) { if (L + y in 1..Chunk.H - 2) l += intArrayOf(d.x + x, L + y, d.z + z, id) }
        fun bed(x: Int, z: Int) = gen.bed(d.x + x, d.z + z)
        val fish = d.ore == Ore.FISHERY; val metal = d.ore == Ore.SEAMETAL; val R = intArrayOf(0, 5, 6, 8, 8)[stage]; val lamp = if (stage >= 3) B.AETHER_LAMP else B.LANTERN
        // what stood here before comes down first, top to bottom
        if (stage in 2..3 && d.laid in 1 until stage) rig(g, d, d.laid).filter { it[3] != B.AIR && it[1] > gen.bed(it[0], it[2]) }.sortedByDescending { it[1] }.forEach { l += intArrayOf(it[0], it[1], it[2], if (it[1] <= gen.waterLevel(it[0], it[2])) B.WATER else B.AIR) }
        fun leg(x: Int, z: Int, w: Int, top: Int, id: Int) { for (y in max(1, bed(x, z)) - L..top) for (a in 0 until w) for (b in 0 until w) put(x + a, y, z + b, if (y % 5 == 0 && id == B.HULL) B.BRASS else id) }
        fun rail(R0: Int, y: Int) { for (k in -R0..R0) for (s in intArrayOf(-R0, R0)) { if (abs(k) > 1 || s < 0) { put(k, y, s, B.FENCE); put(s, y, k, B.FENCE) } } }
        if (stage == 1) {
            for (z in -4..4) for (x in -5..5) { if (fish && abs(x) <= 2 && abs(z) <= 2) continue; put(x, 1, z, if (abs(x) == 5 || abs(z) == 4) B.LOG else B.PLANKS) }
            for ((x, z) in listOf(-5 to -4, 5 to -4, -5 to 4, 5 to 4)) { for (y in max(1, bed(x, z)) - L..3) put(x, y, z, B.LOG); put(x, 4, z, B.LANTERN) }
            for (y in 2..4) for (z in -3..0) for (x in -5..-3) { val e = x == -5 || x == -3 || z == -3 || z == 0; if (e) put(x, y, z, if (x == -3 && z == -1 && y < 4) B.AIR else if (y == 3 && (z == -2 || x == -4)) B.GLASS else B.PLANKS) }; for (z in -4..1) for (x in -6..-2) put(x, 5, z, B.THATCH)
            if (!fish) for (k in 0..3) for ((x, z) in listOf(1 to -1, 3 to -1, 1 to 1, 3 to 1)) put(x, 2 + k, z, B.FENCE) else for (k in listOf(-3, 3)) { put(k, 2, k, B.FENCE); put(k, 2, -k, B.FENCE) }
            return l
        }
        val H = deck(stage); val legs = if (stage >= 3) 2 else 1; val c = R - 1
        for ((x, z) in listOf(-c to -c, c - legs + 1 to -c, -c to c - legs + 1, c - legs + 1 to c - legs + 1)) leg(x, z, legs, H - 1, B.HULL)
        for (k in -c..c) for (y in intArrayOf(3, H - 2)) { put(k, y, -c, if (k % 3 == 0) B.BRASS else B.HULL); put(k, y, c, if (k % 3 == 0) B.BRASS else B.HULL); put(-c, y, k, B.HULL); put(c, y, k, B.HULL) }
        // the landing at the waterline, and the way up
        for (z in -2..2) for (x in R + 1..R + 3) put(x, 1, z, B.PLANKS); for (z in intArrayOf(-2, 2)) { for (y in -2..2) put(R + 3, y, z, B.LOG); put(R + 3, 3, z, lamp) }; for (y in 2..H) { put(R, y, 0, B.HULL); put(R + 1, y, 0, B.LADDER) }
        for (z in -R..R) for (x in -R..R) { if (abs(x) == R && abs(z) == R) continue; val hole = !fish && abs(x) <= 1 && abs(z) <= 1; if (hole) continue; put(x, H, z, if (abs(x) == R || abs(z) == R) B.HULL else if ((x + z) and 1 == 0) B.STONE_BRICK else B.POLISHED_STONE) }
        rail(R, H + 1); put(R, H + 1, 0, B.AIR); put(R, H + 1, 1, B.AIR); put(R, H + 1, -1, B.AIR); for ((x, z) in listOf(-R to -R + 1, R to -R + 1, -R to R - 1, R to R - 1)) { put(x, H + 1, z, B.HULL); put(x, H + 2, z, lamp) }
        fun house(x0: Int, z0: Int, w: Int, h: Int, wall: Int, stripe: Int) { for (y in 1..h) for (z in 0 until w) for (x in 0 until w) { val e = x == 0 || z == 0 || x == w - 1 || z == w - 1; put(x0 + x, H + y, z0 + z, if (e) (if (y == 1 && x == w / 2 && z == w - 1 || y == 2 && x == w / 2 && z == w - 1) B.AIR else if (y % 4 == 2 && (x + z) % 2 == 0) B.PGLASS else if (y % 4 == 0) stripe else wall) else if (y % 4 == 0) B.POLISHED_STONE else B.AIR) }; for (z in 0 until w) for (x in 0 until w) put(x0 + x, H + h + 1, z0 + z, B.HULL); put(x0 + w / 2, H + h + 2, z0 + w / 2, lamp) }
        house(-R + 1, -R + 1, if (stage >= 3) 5 else 4, if (stage >= 3) 8 else 4, B.MARBLE, B.BRICK)
        if (fish) { // pens under the deck, and somewhere to smoke what's in them
            for (y in H + 1..H + 5) for ((x, z) in listOf(R - 3 to -R + 2, R - 2 to -R + 2, R - 3 to -R + 3, R - 2 to -R + 3)) put(x, y, z, B.BRICK); for (k in -3..3) { put(k, H + 1, 2, B.BRASS); if (k % 2 == 0) put(k, H + 2, 2, B.GLASS) }; for (x in intArrayOf(-R - 3, R - 2)) for (z in -2..2) {}; for (k in -c..c step 2) { for (y in -4..2) { put(k, y, -c, B.FENCE); put(k, y, c, B.FENCE) } }; return l }
        // the derrick, over the hole in the deck
        val tall = if (stage >= 3) 17 else 11; for (y in 1..tall) { val w = if (y < tall / 3) 3 else if (y < tall * 2 / 3) 2 else 1; for ((x, z) in listOf(-w to -w, w to -w, -w to w, w to w)) put(x, H + y, z, if (y % 4 == 0) B.BRASS else B.HULL); if (y % 4 == 0) for (k in -w..w) { put(k, H + y, -w, B.FENCE); put(k, H + y, w, B.FENCE); put(-w, H + y, k, B.FENCE); put(w, H + y, k, B.FENCE) } }; put(0, H + tall + 1, 0, lamp)
        fun tank(x0: Int, z0: Int, h: Int) { for (y in 1..h) for (z in 0..2) for (x in 0..2) if (!(x != 1 && z != 1 && y == h)) put(x0 + x, H + y, z0 + z, if (y == h / 2 + 1) B.BRASS else if (metal) B.STONE_BRICK else B.HULL) }
        tank(R - 4, -R + 1, 4); if (stage >= 3) { tank(R - 4, R - 4, 5); house(-R + 1, R - 5, 4, 4, B.BRICK, B.STONE_BRICK)
            for (z in -3..3) for (x in -3..3) if (x * x + z * z <= 10) put(-R - 3 + x, H + 5, z, if (x * x + z * z in 4..6) B.MARBLE else B.HULL); for (y in 0..4) put(-R - 1, H + y, 0, B.HULL); for (k in 1..7) put(R + k, H + 3 + k / 2, -R + 3, B.HULL); put(R + 7, H + 7, -R + 3, B.BRASS) }
        return l
    }

    private const val YEL = 0xE0A830L; private const val DARK = 0x33383FL; private const val RED = 0xB0402EL
    /** What moves. */
    fun draw(d: Dig, t: Float, go: Float) {
        val M = Models; val x = d.cx; val z = d.cz; val s = d.stage; val top = d.y + 1f + deck(s); fun at(px: Float, py: Float, pz: Float, yaw: Float = 0f) = M.begin(px, py, pz, yaw, 0.9f, 0f, 0f, 1f)
        if (d.ore == Ore.FISHERY) { for (k in 0 until 2 + s) { val a = t * 0.4f + k * 1.3f; val r = 3f + s * 1.6f + sin(t * 0.3f + k) * 1.5f; at(x + cos(a) * r, top + 7f + sin(t * 0.9f + k * 2f) * 1.6f, z + sin(a) * r, a + 1.57f); val f = sin(t * 7f + k) * 0.3f; M.box(0f, 0f, 0f, 0.22f, 0.07f, 0.08f, 0f, 0xFFFFFFL); for (q in intArrayOf(-1, 1)) M.box(0f, 0.05f + f * 0.4f, 0.25f * q, 0.1f, 0.02f, 0.24f, 0f, 0xE4E8ECL) }
            val u = sin(go * 0.3f); for (q in intArrayOf(-1, 1)) { at(x + q * (if (s == 1) 0f else 4f), top + 2.5f, z + (if (s == 1) 0f else 6.5f), 0f); M.box(0f, 0.6f, 0f, 0.08f, 2.4f, 0.08f, 0f, DARK); M.box(0f, 1f + u * 1.2f - 2.5f, 0f, 1.1f, 0.04f, 1.1f, 0f, 0x9A8A6AL); if (u > 0f) for (k in 0..3) M.box(k * 0.4f - 0.6f, 1.15f + u * 1.2f - 2.5f, sin(k * 2f) * 0.4f, 0.2f, 0.09f, 0.07f, t * 6f + k, 0xB8C8D8L) }; return }
        val tall = if (s >= 3) 17f else if (s == 2) 11f else 3.4f; val dx = if (s == 1) 2f else 0f; val drop = (sin(go * 0.5f) * 0.5f + 0.5f); at(x + dx, top, z, go * 2f); M.box(0f, tall * (0.35f + 0.5f * drop), 0f, 0.55f, 0.3f, 0.35f, 0f, YEL); M.box(0f, tall * (0.35f + 0.5f * drop) * 0.5f - 3f, 0f, 0.09f, tall * (0.35f + 0.5f * drop) * 0.5f + 3f, 0.09f, 0f, 0x8A94A4L); M.box(0f, tall - 0.4f, 0f, 0.5f, 0.3f, 0.12f, 0f, DARK)
        if (s >= 2) { val R = if (s >= 3) 8f else 6f; val a = sin(go * 0.16f) * 1.2f + 0.9f; at(x + R - 2f, top, z + (if (s >= 3) 1f else 3f), a); M.box(0f, 1.8f, 0f, 0.4f, 1.8f, 0.4f, 0f, YEL); M.box(0f, 3.8f, 0f, 0.7f, 0.5f, 0.6f, 0f, YEL); M.box(3f, 5.4f, 0f, 3.6f, 0.13f, 0.13f, 0.45f, YEL); val h = 4f + sin(go * 0.4f) * 2.4f; M.box(6.1f, 6.8f - h / 2f, 0f, 0.03f, h / 2f, 0.03f, 0f, DARK); M.box(6.1f, 6.6f - h, 0f, 0.55f, 0.4f, 0.55f, 0.1f, RED) }
        if (s >= 3 && d.ore != Ore.SEAMETAL) { val fx = x + 15f; val fy = top + 7.6f; val fz = z - 4.5f; val wl = M.light; for (k in 0..4) { val u = (t * 1.3f + k * 0.2f) % 1f; M.begin(fx, fy + u * 2.6f, fz, t * 2f + k, 1f, 0f, 0f, 1f); val q = 0.55f * (1f - u * 0.7f); M.box(sin(t * 3f + k) * 0.2f, 0f, 0f, q, q, q, u * 2f, if (d.ore == Ore.SEAGAS) (if (k % 2 == 0) 0x7AD0FFL else 0xD0F4FFL) else if (k % 2 == 0) 0xFF8A2AL else 0xFFD060L, 1f) }; M.light = wl }
        if (s >= 4) { at(x - 4f + sin(t * 0.2f) * 3f, top, z + 5f, if (cos(t * 0.2f) > 0f) 0f else PI.toFloat()); val w = sin(t * 3f) * 0.4f; M.box(0f, 1.7f, 0f, 0.45f, 0.6f, 0.6f, 0f, 0xC89A38L); M.box(0.1f, 2.6f, 0f, 0.3f, 0.28f, 0.3f, 0f, 0xC89A38L); M.box(0.36f, 2.65f, 0f, 0.06f, 0.08f, 0.2f, 0f, 0x9AF0FFL, 1f); for (q in intArrayOf(-1, 1)) { M.limb(0f, 1.1f, 0.3f * q, 1.1f, 0.18f, 0.18f, w * q, 0x9A7428L); M.limb(0f, 2.1f, 0.78f * q, 1.3f, 0.16f, 0.16f, -w * q, 0x9A7428L) } }
        if (d.ore == Ore.SEAMETAL) for (k in 0 until 5) { val u = (go * 0.1f + k * 0.2f) % 1f; at(x + 4f - u * 8f, top + 1f + u * 2.4f, z + 3.4f, 0f); M.box(0f, 0f, 0f, 0.28f, 0.2f, 0.28f, u, 0x3A3438L) }
    }
}
