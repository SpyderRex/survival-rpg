package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Hidden caches scattered through the world: abandoned camps, buried hoards under waycairns,
 * forgotten vaults deep underground, and broken watchtowers. One may sit in each 48x48 cell.
 * Everything is decided from the seed, so any thread can ask where they are.
 */
class Cache(val kind: Int, val cellX: Int, val cellZ: Int, val x: Int, val y: Int, val z: Int, val tier: Int, val ground: Int) {
    val key: Long get() = Chunk.key(cellX, cellZ)
    /** The second chest in a vault. */
    val x2 get() = x + 2
    val name get() = Caches.names[kind]
}

object Caches {
    const val CELL = 48
    const val CAMP = 0; const val BURIED = 1; const val VAULT = 2; const val RUIN = 3
    val names = listOf("Abandoned camp", "Buried hoard", "Forgotten vault", "Broken watchtower")

    private val cache = java.util.concurrent.ConcurrentHashMap<Long, Any>()
    private object None

    fun of(gen: WorldGen, cx: Int, cz: Int): Cache? {
        if (gen.planet != null) return null
        val k = Chunk.key(cx, cz) xor (gen.seed.toLong() shl 20)
        val hit = cache[k]
        if (hit != null) return hit as? Cache
        val c = compute(gen, cx, cz)
        if (cache.size > 4096) cache.clear()
        cache[k] = c ?: None
        return c
    }

    fun forget() = cache.clear()
    private fun compute(gen: WorldGen, cx: Int, cz: Int): Cache? {
        val s = gen.seed + 401
        if (Noise.hash(cx, cz, 1, s) > 0.42f) return null
        val x = cx * CELL + 8 + Noise.hashInt(cx, cz, 2, s) % (CELL - 16)
        val z = cz * CELL + 8 + Noise.hashInt(cx, cz, 3, s) % (CELL - 16)
        if (x.toLong() * x + z.toLong() * z < 40 * 40 || gen.seas.drowns(x, z, 14f)) return null
        // stay clear of the labyrinths
        for ((dx, dz) in listOf(0 to 0, 8 to 0, -8 to 0, 0 to 8, 0 to -8)) if (Sanctum.near(gen.seed, x + dx, z + dz) != null) return null
        val h = gen.plain(x, z)
        val r = Noise.hash(cx, cz, 4, s)
        var kind = when { r < 0.34f -> CAMP; r < 0.62f -> BURIED; r < 0.82f -> VAULT; else -> RUIN }
        val dist = sqrt(x.toFloat() * x + z.toFloat() * z)
        val tier = (dist / 420f).toInt().coerceAtMost(3)
        if (h <= Chunk.SEA + 1) { if (kind != VAULT) return null }
        // a flat-enough site for anything built on the surface
        if (kind != VAULT) {
            var lo = h; var hi = h
            for (dz in -3..3 step 3) for (dx in -3..3 step 3) { val hh = gen.plain(x + dx, z + dz); lo = minOf(lo, hh); hi = maxOf(hi, hh) }
            if (hi - lo > 3) kind = BURIED
        }
        val y = when (kind) {
            BURIED -> h - 3
            VAULT -> (h - 16).coerceIn(5, 26)
            else -> h + 1
        }
        if (kind == VAULT && h - y < 7) return null
        return Cache(kind, cx, cz, x, y, z, tier, h)
    }

    /** The cache whose chest stands at this block, if any. */
    fun at(gen: WorldGen, x: Int, y: Int, z: Int): Cache? {
        if (DeepFloor.isDeep(x, z) || Under.layer(x, z) > 0) return null
        val c = of(gen, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL)) ?: return null
        if (z != c.z || y != c.y) return null
        return if (x == c.x || (c.kind == VAULT && x == c.x2)) c else null
    }

    /** The cache nearest to a point, within a few cells. */
    fun near(gen: WorldGen, px: Float, pz: Float, cells: Int, filter: (Cache) -> Boolean = { true }): Cache? {
        if (DeepFloor.isDeep(px.toInt(), pz.toInt()) || Under.layer(px, pz) > 0) return null
        val cx = Math.floorDiv(px.toInt(), CELL); val cz = Math.floorDiv(pz.toInt(), CELL)
        var best: Cache? = null; var bd = Float.MAX_VALUE
        for (dz in -cells..cells) for (dx in -cells..cells) {
            val c = of(gen, cx + dx, cz + dz) ?: continue
            if (!filter(c)) continue
            val d = (c.x - px) * (c.x - px) + (c.z - pz) * (c.z - pz)
            if (d < bd) { bd = d; best = c }
        }
        return best
    }

    /** Writes a cache's blocks through `put(x, y, z, id)`. */
    fun build(gen: WorldGen, c: Cache, put: (Int, Int, Int, Int) -> Unit) {
        val x = c.x; val y = c.y; val z = c.z; val s = gen.seed + 409
        fun hash(a: Int, b: Int, k: Int) = Noise.hash(x + a, z + b, k, s)
        when (c.kind) {
            CAMP -> {
                // a cold hearth ringed with stones
                val hx = x + 3; val hz = z
                put(hx, y - 1, hz, B.GRAVEL)
                for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) put(hx + dx, y, hz + dz, B.COBBLE)
                put(hx, y, hz, B.AIR)
                // a sagging lean-to of thatch on log posts
                for (dz in -2..2 step 4) { put(x - 1, y, z + dz, B.LOG); put(x - 1, y + 1, z + dz, B.LOG) }
                for (dz in -2..2) { put(x - 1, y + 2, z + dz, B.THATCH); if (hash(0, dz, 5) < 0.7f) put(x, y + 2, z + dz, B.THATCH) }
                for (dz in -1..1) for (dx in 0..1) { put(x + dx, y, z + dz, B.AIR); put(x + dx, y + 1, z + dz, B.AIR) }
                put(x, y, z, B.CHEST)
                put(x + 1, y, z + 2, B.URN)
                if (hash(1, 1, 6) < 0.5f) put(x + 2, y, z - 2, B.URN)
                put(x + 4, y, z + 2, B.LOG)
            }
            BURIED -> {
                // a cairn marks the place; the hoard lies three blocks down
                put(x, c.ground + 1, z, B.CAIRN)
                put(x, c.ground + 2, z, B.CAIRN)
                put(x, y, z, B.CHEST)
                put(x + 1, y, z, B.URN)
                put(x, y - 1, z, B.COBBLE); put(x + 1, y - 1, z, B.COBBLE)
            }
            VAULT -> {
                // a sealed room of cracked brick, lit by a lantern that never went out
                for (dy in -1..4) for (dz in -3..3) for (dx in -3..5) {
                    val shell = dy == -1 || dy == 4 || abs(dz) == 3 || dx == -3 || dx == 5
                    put(x + dx, y + dy, z + dz, if (!shell) B.AIR else if (dy == -1) B.STONE_BRICK else B.CRACKED_BRICK)
                }
                put(x, y, z, B.CHEST); put(x + 2, y, z, B.CHEST)
                put(x - 2, y, z - 2, B.URN); put(x + 4, y, z + 2, B.URN); put(x - 2, y, z + 2, B.URN)
                if (hash(2, 2, 7) < 0.5f) put(x + 4, y, z - 2, B.URN)
                put(x + 1, y + 3, z, B.LANTERN)
                for (dz in -2..2 step 4) for (dx in -2..4 step 6) put(x + dx, y + 1, z + dz, B.STONE_BRICK)
                // a cairn on the surface above
                put(x + 1, c.ground + 1, z, B.CAIRN)
            }
            RUIN -> {
                // the stump of a watchtower: broken walls of mossy stone and brick
                for (dz in -3..3) for (dx in -3..3) {
                    val edge = abs(dx) == 3 || abs(dz) == 3
                    put(x + dx, y - 1, z + dz, B.STONE_BRICK)
                    if (!edge) { for (dy in 0..3) put(x + dx, y + dy, z + dz, B.AIR); continue }
                    if (dx == 0 && dz == 3) continue   // the doorway
                    val hgt = 1 + (hash(dx, dz, 8) * 4.5f).toInt()
                    for (dy in 0 until hgt) put(x + dx, y + dy, z + dz, if (hash(dx, dz + dy * 7, 9) < 0.3f) B.COBBLE else if (hash(dx, dz, 10 + dy) < 0.2f) B.CRACKED_BRICK else B.STONE_BRICK)
                }
                put(x, y, z, B.CHEST)
                put(x - 2, y, z - 2, B.URN); put(x + 2, y, z - 2, B.URN)
                if (hash(3, 3, 11) < 0.6f) put(x - 2, y, z + 2, B.URN)
            }
        }
    }
}
