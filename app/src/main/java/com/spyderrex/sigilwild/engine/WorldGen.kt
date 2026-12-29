package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

object Biome {
    const val PLAINS = 0; const val FOREST = 1; const val DESERT = 2; const val TUNDRA = 3
    const val MARSH = 4; const val PEAKS = 5; const val WEIRDWOOD = 6; const val SHORE = 7
    const val ASHLANDS = 8; const val FUNGAL = 9; const val BLOSSOM = 10
    /** Lands of other worlds are numbered from here: kind, then zone. */
    const val ALIEN = 64
    fun nameOf(b: Int): String = if (b >= ALIEN) WorldKind.entries.getOrNull((b - ALIEN) / 4)?.zones?.getOrNull((b - ALIEN) % 4) ?: "the wilds" else names.getOrElse(b) { "the wilds" }
    val names = listOf("Meadowlands", "Old Forest", "Glass Desert", "Whitefrost", "Drowned Marsh", "Spine Peaks", "Weirdwood", "Shore", "Ashlands", "Fungal Grove", "Blossom Vale")
}

/** Generates terrain from the seed. Stateless apart from the seed, so chunks can be built on any thread. */
class WorldGen(val seed: Int, val planet: Planet? = null) {
    private val alien: AlienGen? = planet?.let { Cosmos.markAlien(seed); AlienGen(it, this) }

    /** The seas, the great lakes, and everything under them. */
    val seas = Seas(this, planet)
    /** The caves in the hills, and the crags they're under. */
    val grottos = Grottos(this)
    internal val alienSea get() = alien?.sea ?: Chunk.SEA
    internal val away get() = alien != null
    internal fun tooHigh(x: Int, z: Int) = alien == null && peaks(x, z) > 0.32f
    /** How the land lies before any water comes into it. */
    internal fun lie(x: Int, z: Int): Int = if (alien != null) alien.height(x, z) else floor(baseShape(x, z, false)).toInt()

    private fun smooth(e0: Float, e1: Float, x: Float): Float { val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    fun temperature(x: Int, z: Int) = Noise.fbm(x / 520f, z / 520f, 3, seed + 11)
    fun moisture(x: Int, z: Int) = Noise.fbm(x / 440f, z / 440f, 3, seed + 23)
    private fun weird(x: Int, z: Int) = Noise.fbm(x / 700f, z / 700f, 2, seed + 37)
    private fun peaks(x: Int, z: Int) = smooth(0.12f, 0.42f, Noise.fbm(x / 340f, z / 340f, 3, seed + 51))

    /** Places kept as they were in older saves (no new rivers or ponds): x, z, radius. */
    val dryZones = java.util.concurrent.CopyOnWriteArrayList<FloatArray>()

    /** The broad shape of the land, without the small bumps. */
    private fun baseShape(x: Int, z: Int, withDetail: Boolean): Float { val h = rawShape(x, z, peaks(x, z)); return gentle(x, z, if (withDetail) h + bumps(x, z) else h) }
    private fun bumps(x: Int, z: Int) = Noise.fbm(x / 70f, z / 70f, 3, seed + 2) * 5f
    private fun rawShape(x: Int, z: Int, p: Float): Float {
        val cont = Noise.fbm(x / 380f, z / 380f, 4, seed + 1)
        val ridge = 1f - abs(Noise.fbm(x / 150f, z / 150f, 3, seed + 3))
        return 34f + cont * 16f + p * (18f + ridge * 22f)
    }
    /** Keeps the place where you first wake gentle, and above water. */
    private fun gentle(x: Int, z: Int, h0: Float): Float { var h = h0
        val d2 = x.toFloat() * x + z.toFloat() * z
        if (d2 < 90f * 90f) { val t = 1f - d2 / (90f * 90f); h = h * (1 - t) + max(h, 36f).coerceAtMost(44f) * t }
        return h
    }

    fun height(x: Int, z: Int): Int { val k = Under.layer(x, z); return max(1, if (k > 0) min(bed(x - Under.ox(k), z - Under.oz(k)) + k * Under.STEP, Chunk.H - 2) else bed(x, z)) }
    /** The ground, however far down: out at sea it can be hundreds of blocks below where the land's own rock ends. */
    fun bed(x: Int, z: Int): Int = plain(x, z) + grottos.bump(x, z)
    /** The same, before any crag stood on it. */
    fun plain(x: Int, z: Int): Int = alien?.bed(x, z) ?: ((water(x, z) and 0xFFFF).toInt() - 1000)

    /** The surface of a river, creek or pond in this column, or -1 if there is none. */
    fun waterLevel(x: Int, z: Int): Int { val k = Under.layer(x, z); if (k > 0) return Chunk.H - 1; return alien?.waterLevel(x, z) ?: ((water(x, z) shr 16).toInt() - 1000).let { if (it < 0) -1 else it } }

    /** The land, with a sea or a great lake let into it, and its rivers running down to meet it. */
    private fun water(x: Int, z: Int): Long {
        val b = seas.at(x, z) ?: return dryWater(x, z); val t = b.inside(x, z); if (t <= -Basin.BANK) return dryWater(x, z)
        fun out(wl: Int, h: Int) = ((wl + 1000).toLong() shl 16) or (h.coerceIn(-900, Chunk.H - 8) + 1000).toLong()
        if (t > 0f) { val d = b.depth(t, x, z); return if (d <= 0f) out(-1, b.level + 1 + (-d).toInt()) else out(b.level, b.level - max(1, floor(d + 0.5f).toInt())) }
        val w = dryWater(x, z); val h0 = (w and 0xFFFF).toInt() - 1000; val wl = (w shr 16).toInt() - 1000; val k = (-t / Basin.BANK).let { it * it * (3 - 2 * it) }; val edge = b.level + 1
        if (wl < 0) return out(-1, max(edge, (edge + (h0 - edge) * k + 0.3f).toInt()))
        val nl = max(b.level, (b.level + (wl - b.level) * k + 0.3f).toInt()); return out(nl, min(nl - 1, nl - (wl - h0)))
    }

    // The lie of the land gets asked after over and over for the same few places, and it takes some working out, so what was said last is
    // written down: 256 columns a side, each with the place it was for (the high part) and the answer (the low twenty-two bits).
    private class Memo(val zones: Int) { val at = java.util.concurrent.atomic.AtomicLongArray(1 shl 16) }
    @Volatile private var memo = Memo(0)
    private fun dryWater(x: Int, z: Int): Long {
        val n = dryZones.size; var m = memo; if (m.zones != n) { m = Memo(n); memo = m }
        val i = ((z and 255) shl 8) or (x and 255); val tag = (((x shr 7).toLong() and 0x1FFFFF) shl 43) or (((z shr 7).toLong() and 0x1FFFFF) shl 22); val was = m.at.get(i)
        if (was != 0L && (was and 0x3FFFFF.inv().toLong()) == tag) return (((was ushr 11) and 0x7FF) shl 16) or (was and 0x7FF)
        val v = workOut(x, z); m.at.lazySet(i, tag or (((v shr 16) and 0x7FF) shl 11) or (v and 0x7FF)); return v
    }
    /** Rivers, creeks and ponds shape the land. Packs (water level + 1000) shl 16 or (ground + 1000). */
    private fun workOut(x: Int, z: Int): Long {
        val p = peaks(x, z); val raw = rawShape(x, z, p); val full = gentle(x, z, raw + bumps(x, z))
        val h0 = floor(full).toInt().coerceIn(6, Chunk.H - 8)
        fun out(wl: Int, h: Int) = ((wl + 1000).toLong() shl 16) or (h.coerceIn(6, Chunk.H - 8) + 1000).toLong()
        // land near where you first wake, and around older homes, keeps its old shape
        var allow = 1f
        val od = kotlin.math.sqrt(x.toFloat() * x + z.toFloat() * z)
        if (od < 60f) allow = ((od - 40f) / 20f).coerceIn(0f, 1f)
        for (dz in dryZones) { val d = kotlin.math.sqrt((x - dz[0]) * (x - dz[0]) + (z - dz[1]) * (z - dz[1])); if (d < dz[2] + 16f) allow = min(allow, ((d - dz[2]) / 16f).coerceIn(0f, 1f)) }
        if (p > 0.45f) return out(-1, h0)
        val base = gentle(x, z, raw)
        val L = max(floor(base).toInt() - 1, Chunk.SEA)
        val mtn = (1f - p / 0.45f).coerceIn(0f, 1f)
        // a river, then a creek, then a pond: whichever this column falls in
        val rv = abs(Noise.fbm(x / 260f, z / 260f, 3, seed + 71))
        val rw = 0.017f * allow * mtn; val rb = 0.06f
        if (rv < rb) {
            if (rv < rw) { val depth = 1 + ((1f - rv / rw) * 2.6f).toInt(); return out(L, L - depth) }
            return out(-1, bank(h0, L, ((rv - rw) / (rb - rw)).coerceIn(0f, 1f)))
        }
        val cr = abs(Noise.fbm(x / 120f, z / 120f, 2, seed + 73))
        val cw = 0.008f * allow * mtn; val cb = 0.045f
        if (cr < cb && temperature(x, z) < 0.3f) {
            if (cr < cw) return out(L, L - 1 - (if (cr < cw * 0.4f) 1 else 0))
            return out(-1, bank(h0, L, ((cr - cw) / (cb - cw)).coerceIn(0f, 1f)))
        }
        // ponds: one chance in each 72-block cell
        val cell = 72
        val gx = Math.floorDiv(x, cell); val gz = Math.floorDiv(z, cell)
        for (oz in -1..1) for (ox in -1..1) {
            val cx = gx + ox; val cz = gz + oz
            if (Noise.hash(cx, cz, 5, seed + 77) > 0.28f) continue
            val px = cx * cell + 14 + (Noise.hash(cx, cz, 6, seed + 77) * 44).toInt(); val pz = cz * cell + 14 + (Noise.hash(cx, cz, 7, seed + 77) * 44).toInt()
            val pr = 3.5f + Noise.hash(cx, cz, 8, seed + 77) * 5f
            val d = kotlin.math.sqrt(((x - px) * (x - px) + (z - pz) * (z - pz)).toFloat())
            if (d > pr + 5f) continue
            var pa = 1f
            val pod = kotlin.math.sqrt(px.toFloat() * px + pz.toFloat() * pz); if (pod < 60f) continue
            for (dz in dryZones) { val dd = kotlin.math.sqrt((px - dz[0]) * (px - dz[0]) + (pz - dz[1]) * (pz - dz[1])); if (dd < dz[2] + pr + 6f) pa = 0f }
            if (pa == 0f || peaks(px, pz) > 0.3f) continue
            val pl = max(floor(baseShape(px, pz, false)).toInt() - 1, Chunk.SEA)
            if (d < pr) { val depth = 1 + ((1f - d / pr) * 2.6f).toInt(); return out(pl, pl - depth) }
            return out(-1, bank(h0, pl, ((d - pr) / 5f).coerceIn(0f, 1f)))
        }
        return out(-1, h0)
    }

    /** Ground beside water: never below the water's edge, sloping up into the land around. */
    private fun bank(h0: Int, L: Int, t: Float): Int {
        val edge = L + 1
        if (h0 <= edge) return edge
        val k = t * t * (3 - 2 * t)
        return (edge + (h0 - edge) * k).toInt()
    }

    fun biome(x: Int, z: Int, h: Int = height(x, z)): Int {
        alien?.let { return Biome.ALIEN + it.p.kind.ordinal * 4 + it.zone(x, z) }
        if (h <= Chunk.SEA + 1) return if (moisture(x, z) > 0.18f && h >= Chunk.SEA - 2) Biome.MARSH else Biome.SHORE
        if (peaks(x, z) > 0.55f && h > 56) return Biome.PEAKS
        val t = temperature(x, z); val m = moisture(x, z)
        if (weird(x, z) > 0.33f) return Biome.WEIRDWOOD
        // the newer lands lie well away from where you first woke
        val far = x.toLong() * x + z.toLong() * z > 300 * 300
        val special = if (far) Noise.fbm(x / 300f, z / 300f, 2, seed + 61) else -1f
        if (far && special > 0.2f) {
            if (t > 0.18f && m < 0.05f) return Biome.ASHLANDS
            if (m > 0.12f && t > -0.15f) return Biome.FUNGAL
            if (t in -0.15f..0.22f) return Biome.BLOSSOM
        }
        return when {
            t < -0.22f -> Biome.TUNDRA
            t > 0.25f && m < 0.0f -> Biome.DESERT
            m > 0.28f && h < Chunk.SEA + 6 -> Biome.MARSH
            m > 0.02f -> Biome.FOREST
            else -> Biome.PLAINS
        }
    }

    private val deepSea = SeaFloor(this, planet)
    /** Fills a chunk. Edits from the save are applied afterwards by the World. */
    /** The floor of the Deep you're on, if any. */
    @Volatile var deep: DeepFloor? = null
    private fun generateDeep(c: Chunk) {
        val f = deep?.takeIf { it.touches(c.cx, c.cz) }
        val x0 = c.cx * 16; val z0 = c.cz * 16
        for (z in 0 until 16) for (x in 0 until 16) for (y in 0 until Chunk.H)
            c.setRaw(x, y, z, f?.blockAt(x0 + x, y, z0 + z) ?: if (y <= 1 || y == DeepFloor.FY + DeepFloor.H + 4) B.BEDROCK else if (y < DeepFloor.FY + DeepFloor.H + 4) B.STONE else B.AIR)
        c.recomputeHeights()
    }

    fun generate(c: Chunk) {
        if (DeepFloor.isDeep(c.cx * 16, c.cz * 16)) { generateDeep(c); return }
        val under = Under.layer(c.cx * 16, c.cz * 16); if (under > 0) { deepSea.fill(c, under); c.recomputeHeights(); return }
        alien?.let { it.generate(c); grottos.build(c); if (seas.any) deepSea.dress(c, 0); c.recomputeHeights(); return }
        val x0 = c.cx * 16; val z0 = c.cz * 16
        val heights = IntArray(18 * 18)
        for (z in -1..16) for (x in -1..16) heights[(z + 1) * 18 + x + 1] = bed(x0 + x, z0 + z)
        val biomes = IntArray(256)
        val wls = IntArray(18 * 18)
        for (z in -1..16) for (x in -1..16) wls[(z + 1) * 18 + x + 1] = waterLevel(x0 + x, z0 + z)
        val nearWater = IntArray(256) { i -> val x = i % 16; val z = i / 16; var m = -1; for (dz in 0..2) for (dx in 0..2) m = max(m, wls[(z + dz) * 18 + x + dx]); m }
        for (z in 0 until 16) for (x in 0 until 16) {
            val wx = x0 + x; val wz = z0 + z
            val h = heights[(z + 1) * 18 + x + 1]
            val bio = biome(wx, wz, h); biomes[z * 16 + x] = bio
            val wl = wls[(z + 1) * 18 + x + 1]
            // steepness exposes stone on cliffs
            var steep = maxOf(abs(h - heights[(z + 1) * 18 + x]), abs(h - heights[(z + 1) * 18 + x + 2]), abs(h - heights[z * 18 + x + 1]), abs(h - heights[(z + 2) * 18 + x + 1]))
            if (grottos.crag(wx, wz)) steep += 2
            for (y in 0 until Chunk.H) {
                var id = B.AIR
                if (y == 0 && h > 0) id = B.BEDROCK
                else if (y <= h) {
                    val depth = h - y
                    id = when {
                        depth == 0 && wl > h -> if (Noise.hash(wx, 9, wz, seed + 79) < 0.25f) B.GRAVEL else if (bio == Biome.MARSH || Noise.hash(wx, 8, wz, seed + 79) < 0.3f) B.CLAY else B.SAND
                        depth == 0 && wl >= 0 -> B.SAND
                        depth == 0 -> surfaceTop(bio, h, steep)
                        depth < 4 -> subSurface(bio, steep)
                        else -> B.STONE
                    }
                } else if (y <= Chunk.SEA) id = if (bio == Biome.TUNDRA && y == Chunk.SEA) B.ICE else B.WATER
                else if (y <= wl) id = if (bio == Biome.TUNDRA && y == wl) B.ICE else B.WATER
                c.setRaw(x, y, z, id)
            }
        }
        carveCaves(c, heights, nearWater)
        placeOres(c, biomes)
        placeSanctums(c)
        placeFlora(c, heights, biomes)
        placeTrees(c)
        placeCaches(c)
        placeDungeons(c)
        grottos.build(c)
        deepSea.dress(c, 0)
        c.recomputeHeights()
    }

    private fun surfaceTop(bio: Int, h: Int, steep: Int): Int {
        if (steep >= 4 && bio != Biome.DESERT) return B.STONE
        return when (bio) {
            Biome.DESERT -> B.SAND
            Biome.SHORE -> if (h < Chunk.SEA - 3) (if ((h * 7 + steep) % 3 == 0) B.GRAVEL else B.CLAY) else B.SAND
            Biome.TUNDRA -> B.SNOW_GRASS
            Biome.PEAKS -> if (h > 70) B.SNOW else B.STONE
            Biome.MARSH -> if (h <= Chunk.SEA) B.MUD else B.GRASS
            Biome.ASHLANDS -> B.ASH
            Biome.FUNGAL -> B.MYCEL
            else -> B.GRASS
        }
    }

    private fun subSurface(bio: Int, steep: Int): Int = when {
        steep >= 4 && bio != Biome.DESERT -> B.STONE
        bio == Biome.DESERT -> B.SANDSTONE
        bio == Biome.SHORE -> B.SAND
        bio == Biome.PEAKS -> B.STONE
        bio == Biome.MARSH -> B.MUD
        bio == Biome.ASHLANDS -> B.BASALT
        else -> B.DIRT
    }

    internal fun carveCaves(c: Chunk, heights: IntArray, nearWater: IntArray) {
        val x0 = c.cx * 16; val z0 = c.cz * 16
        // sample the cave field every 4 blocks and interpolate, which is far cheaper than per block
        val gx = 5; val gy = Chunk.H / 4 + 1; val gz = 5
        val a = FloatArray(gx * gy * gz); val b = FloatArray(gx * gy * gz)
        for (iz in 0 until gz) for (iy in 0 until gy) for (ix in 0 until gx) {
            val wx = (x0 + ix * 4).toFloat(); val wy = (iy * 4).toFloat(); val wz = (z0 + iz * 4).toFloat()
            val i = (iz * gy + iy) * gx + ix
            a[i] = Noise.perlin3(wx / 38f, wy / 22f, wz / 38f, seed + 61)
            b[i] = Noise.perlin3(wx / 38f, wy / 22f, wz / 38f, seed + 67)
        }
        for (z in 0 until 16) for (x in 0 until 16) {
            val h = heights[(z + 1) * 18 + x + 1]
            for (y in 2 until min(h, Chunk.H - 1)) {
                // stay out of the sea floor so oceans don't drain into caves
                if (h <= Chunk.SEA && y > h - 4) continue
                val nw = nearWater[z * 16 + x]
                if (nw >= 0 && y > nw - 9) continue
                val fx = x / 4f; val fy = y / 4f; val fz = z / 4f
                val ix = fx.toInt(); val iy = fy.toInt(); val iz = fz.toInt()
                val tx = fx - ix; val ty = fy - iy; val tz = fz - iz
                fun s(arr: FloatArray): Float {
                    fun g(dx: Int, dy: Int, dz: Int) = arr[((iz + dz) * gy + iy + dy) * gx + ix + dx]
                    val c00 = g(0, 0, 0) + (g(1, 0, 0) - g(0, 0, 0)) * tx; val c10 = g(0, 1, 0) + (g(1, 1, 0) - g(0, 1, 0)) * tx
                    val c01 = g(0, 0, 1) + (g(1, 0, 1) - g(0, 0, 1)) * tx; val c11 = g(0, 1, 1) + (g(1, 1, 1) - g(0, 1, 1)) * tx
                    val c0 = c00 + (c10 - c00) * ty; val c1 = c01 + (c11 - c01) * ty
                    return c0 + (c1 - c0) * tz
                }
                val va = s(a); val vb = s(b)
                val width = 0.075f + (if (y < 20) 0.03f else 0f)
                if (abs(va) < width && abs(vb) < width * 1.6f) c.setRaw(x, y, z, B.AIR)
            }
        }
    }

    private fun placeOres(c: Chunk, biomes: IntArray) {
        val x0 = c.cx * 16; val z0 = c.cz * 16
        for (z in 0 until 16) for (x in 0 until 16) {
            val weird = biomes[z * 16 + x] == Biome.WEIRDWOOD
            for (y in 1 until 70) {
                if (c.get(x, y, z) != B.STONE) continue
                val wx = x0 + x; val wz = z0 + z
                val r = Noise.hash(wx, y, wz, seed + 71)
                if (r > 0.03f) continue
                // pick an ore by depth; clusters grow from seeds placed by the hash
                val ore = when {
                    y < 22 && r < (if (weird) 0.004f else 0.0016f) -> B.AETHER_ORE
                    y < 44 && r < 0.008f -> B.IRON_ORE
                    r < 0.02f -> B.COAL_ORE
                    y > 18 -> B.GRAVEL
                    else -> -1
                }
                if (ore < 0) continue
                val size = if (ore == B.GRAVEL) 7 else if (ore == B.COAL_ORE) 5 else if (ore == B.IRON_ORE) 4 else 3
                var px = x; var py = y; var pz = z
                for (k in 0 until size) {
                    if (px in 0..15 && pz in 0..15 && py in 1 until Chunk.H && c.get(px, py, pz) == B.STONE) c.setRaw(px, py, pz, ore)
                    when (Noise.hashInt(wx, y + k, wz, seed + 73) % 6) { 0 -> px++; 1 -> px--; 2 -> py++; 3 -> py--; 4 -> pz++; else -> pz-- }
                }
            }
        }
    }

    private fun placeSanctums(c: Chunk) {
        val x0 = c.cx * 16; val z0 = c.cz * 16
        val rx0 = Sanctum.regionOf(x0 - 24); val rx1 = Sanctum.regionOf(x0 + 40)
        val rz0 = Sanctum.regionOf(z0 - 24); val rz1 = Sanctum.regionOf(z0 + 40)
        for (rz in rz0..rz1) for (rx in rx0..rx1) {
            val s = Sanctum.of(seed, rx, rz) ?: continue; if (seas.drowns(s.shaftX0 + 2, s.shaftZ0 + 2, 26f)) continue
            if (!s.touchesChunk(c.cx, c.cz)) continue
            val surface = height(s.shaftX0 + 2, s.shaftZ0 + 2)
            for (z in 0 until 16) for (x in 0 until 16) {
                val wx = x0 + x; val wz = z0 + z
                if (!s.containsXZ(wx, wz)) continue
                for (y in Sanctum.FY - 1..minOf(Chunk.H - 1, surface + 4)) {
                    val id = s.blockAt(wx, y, wz, surface)
                    if (id >= 0) c.setRaw(x, y, z, id)
                }
            }
        }
    }

    private fun placeFlora(c: Chunk, heights: IntArray, biomes: IntArray) {
        val x0 = c.cx * 16; val z0 = c.cz * 16
        for (z in 0 until 16) for (x in 0 until 16) {
            val h = heights[(z + 1) * 18 + x + 1]
            if (h + 1 >= Chunk.H || h < 1) continue
            val top = c.get(x, h, z); val above = c.get(x, h + 1, z)
            if (above != B.AIR) continue
            val wx = x0 + x; val wz = z0 + z
            val r = Noise.hash(wx, 3, wz, seed + 81)
            if (r < 0.24f && paved?.invoke(wx, wz) == true) continue
            val bio = biomes[z * 16 + x]
            // loose stones, fallen branches and the odd boulder: something to build with from the first minute
            if (top == B.GRASS || top == B.SNOW_GRASS || top == B.DIRT || top == B.SAND || top == B.GRAVEL || top == B.ASH || top == B.MYCEL) {
                val r2 = Noise.hash(wx, 5, wz, seed + 85)
                val stoneRate = when (bio) { Biome.PEAKS, Biome.TUNDRA, Biome.ASHLANDS -> 0.03f; Biome.DESERT -> 0.012f; else -> 0.014f }
                if (r2 < stoneRate) { c.setRaw(x, h + 1, z, B.LOOSE_STONES); continue }
                val branchRate = when (bio) { Biome.FOREST, Biome.WEIRDWOOD, Biome.BLOSSOM, Biome.FUNGAL -> 0.02f; Biome.DESERT, Biome.ASHLANDS -> 0f; else -> 0.007f }
                if (r2 < stoneRate + branchRate) { c.setRaw(x, h + 1, z, B.FALLEN_BRANCH); continue }
                if (r2 > 0.9985f && x in 1..14 && z in 1..14 && top != B.SAND) {
                    // a little boulder of gray stone, softened by moss
                    c.setRaw(x, h + 1, z, B.STONE)
                    if (r > 0.5f) c.setRaw(x + 1, h + 1, z, B.STONE)
                    if (r > 0.3f) c.setRaw(x, h + 1, z + 1, B.STONE)
                    if (r > 0.75f) c.setRaw(x, h + 2, z, B.STONE)
                    continue
                }
            }
            val plant = when {
                top == B.SAND && bio == Biome.DESERT -> if (r < 0.006f) B.CACTUS else -1
                top == B.MUD || (bio == Biome.MARSH && top == B.GRASS) -> if (r < 0.16f) B.REED else if (r < 0.17f) B.MOONBLOOM else -1
                top == B.GRASS && bio == Biome.WEIRDWOOD -> when { r < 0.05f -> B.MOONBLOOM; r < 0.08f -> B.MUSHROOM; r < 0.2f -> B.TALL_GRASS; else -> -1 }
                top == B.GRASS -> when { r < 0.012f -> B.FLOWER_RED; r < 0.02f -> B.BERRY_BUSH; r < (if (bio == Biome.PLAINS) 0.22f else 0.12f) -> B.TALL_GRASS; r < 0.122f + 0.002f -> B.MOONBLOOM; else -> -1 }
                top == B.SNOW_GRASS -> if (r < 0.01f) B.BERRY_BUSH else -1
                top == B.ASH -> if (r < 0.012f) -2 else -1
                top == B.MYCEL -> when { r < 0.09f -> B.MUSHROOM; r < 0.12f -> B.MOONBLOOM; else -> -1 }
                else -> -1
            }
            if (plant == -2) { c.setRaw(x, h, z, B.EMBER_VENT); continue }
            if (top == B.GRASS && bio == Biome.BLOSSOM && plant == -1 && r < 0.06f) { c.setRaw(x, h + 1, z, if (r < 0.03f) B.FLOWER_RED else B.MOONBLOOM); continue }
            if (plant == B.CACTUS) { val tall = 2 + (r * 300).toInt() % 2; for (k in 1..tall) if (h + k < Chunk.H) c.setRaw(x, h + k, z, B.CACTUS) }
            else if (plant >= 0) c.setRaw(x, h + 1, z, plant)
        }
        // glowcaps on cave floors
        for (z in 0 until 16) for (x in 0 until 16) for (y in 3 until 40) {
            if (c.get(x, y, z) == B.AIR && c.get(x, y - 1, z) == B.STONE && Noise.hash(x0 + x, y, z0 + z, seed + 83) < 0.02f) c.setRaw(x, y, z, B.MUSHROOM)
        }
    }

    /** Places kept clear of trees: roads, and the ground beside them. */
    @Volatile var bare: ((Int, Int) -> Boolean)? = null
    /** Road surface: nothing grows through it. */
    @Volatile var paved: ((Int, Int) -> Boolean)? = null
    /** Trees are decided per 5x5 cell, so trees near chunk edges come out the same from both sides. */
    private fun placeTrees(c: Chunk) {
        val x0 = c.cx * 16; val z0 = c.cz * 16
        val cell = 5
        val cxa = floor((x0 - 4) / cell.toFloat()).toInt(); val cxb = floor((x0 + 20) / cell.toFloat()).toInt()
        val cza = floor((z0 - 4) / cell.toFloat()).toInt(); val czb = floor((z0 + 20) / cell.toFloat()).toInt()
        for (gz in cza..czb) for (gx in cxa..cxb) {
            val tx = gx * cell + Noise.hashInt(gx, gz, 1, seed + 91) % cell
            val tz = gz * cell + Noise.hashInt(gx, gz, 2, seed + 91) % cell
            val wpk = water(tx, tz); val h = (wpk and 0xFFFF).toInt() - 1000 + grottos.bump(tx, tz)
            if (h <= Chunk.SEA || (wpk shr 16) >= 1000) continue
            val bio = biome(tx, tz, h)
            val density = when (bio) { Biome.FOREST -> 0.62f; Biome.WEIRDWOOD -> 0.5f; Biome.PLAINS -> 0.06f; Biome.TUNDRA -> 0.25f; Biome.MARSH -> 0.12f; Biome.FUNGAL -> 0.4f; Biome.BLOSSOM -> 0.3f; Biome.ASHLANDS -> 0.1f; else -> 0f }
            if (Noise.hash(gx, gz, 3, seed + 91) > density) continue
            if (bare?.invoke(tx, tz) == true || grottos.door(tx, tz)) continue
            if (Sanctum.near(seed, tx, tz) != null) continue
            // the ground must be soil; steep columns get no tree
            if (abs(height(tx + 1, tz) - h) > 2 || abs(height(tx, tz + 1) - h) > 2) continue
            val kind = Noise.hashInt(gx, gz, 4, seed + 91)
            when (bio) {
                Biome.WEIRDWOOD -> paleTree(c, tx, h + 1, tz, kind)
                Biome.TUNDRA -> pineTree(c, tx, h + 1, tz, kind)
                Biome.FUNGAL -> giantMushroom(c, tx, h + 1, tz, kind)
                Biome.BLOSSOM -> blossomTree(c, tx, h + 1, tz, kind)
                Biome.ASHLANDS -> deadTree(c, tx, h + 1, tz, kind)
                else -> oakTree(c, tx, h + 1, tz, kind)
            }
        }
    }

    private fun placeDungeons(c: Chunk) {
        val rx = Dungeon.regionOf(c.cx * 16); val rz = Dungeon.regionOf(c.cz * 16)
        for (dz in -1..0) for (dx in -1..0) {
            val d = Dungeon.of(seed, rx + dx, rz + dz, this) ?: continue
            if (!d.touches(c.cx, c.cz)) continue
            for (lz in 0 until 16) for (lx in 0 until 16) {
                val x = c.cx * 16 + lx; val z = c.cz * 16 + lz
                if (!d.contains(x, z)) continue
                for (y in Dungeon.FY - 1..minOf(Chunk.H - 1, d.surface + 6)) { val id = d.blockAt(x, y, z); if (id >= 0) c.setRaw(lx, y, lz, id) }
            }
        }
    }

    private fun placeCaches(c: Chunk) {
        val x0 = c.cx * 16; val z0 = c.cz * 16
        for (gz in Math.floorDiv(z0 - 8, Caches.CELL)..Math.floorDiv(z0 + 24, Caches.CELL))
            for (gx in Math.floorDiv(x0 - 8, Caches.CELL)..Math.floorDiv(x0 + 24, Caches.CELL)) {
                val k = Caches.of(this, gx, gz) ?: continue
                if (k.x + 8 < x0 || k.x - 8 > x0 + 15 || k.z + 8 < z0 || k.z - 8 > z0 + 15) continue
                Caches.build(this, k) { x, y, z, id -> put(c, x, y, z, id, true) }
            }
    }

    private fun put(c: Chunk, wx: Int, y: Int, wz: Int, id: Int, force: Boolean) {
        val lx = wx - c.cx * 16; val lz = wz - c.cz * 16
        if (lx !in 0..15 || lz !in 0..15 || y !in 1 until Chunk.H) return
        val cur = c.get(lx, y, lz)
        if (force || cur == B.AIR || cur == B.TALL_GRASS || cur == B.FLOWER_RED || cur == B.REED) c.setRaw(lx, y, lz, id)
    }

    private fun oakTree(c: Chunk, x: Int, y: Int, z: Int, kind: Int) {
        val trunk = 4 + kind % 3
        for (dy in -2..2) for (dz in -2..2) for (dx in -2..2) {
            val yy = y + trunk - 1 + dy
            val r = abs(dx) + abs(dz) + (if (dy > 0) dy * 2 else 0)
            if (r <= 3 && !(abs(dx) == 2 && abs(dz) == 2 && Noise.hash(x + dx, yy, z + dz, seed) < 0.6f)) put(c, x + dx, yy, z + dz, B.LEAVES, false)
        }
        put(c, x, y + trunk + 1, z, B.LEAVES, false)
        for (k in 0 until trunk + 1) put(c, x, y + k, z, B.LOG, true)
    }

    private fun pineTree(c: Chunk, x: Int, y: Int, z: Int, kind: Int) {
        val trunk = 6 + kind % 3
        for (k in 2..trunk + 1) {
            val r = ((trunk + 2 - k) / 2).coerceAtMost(2)
            for (dz in -r..r) for (dx in -r..r) if (abs(dx) + abs(dz) <= r) put(c, x + dx, y + k, z + dz, B.LEAVES, false)
        }
        put(c, x, y + trunk + 2, z, B.LEAVES, false)
        for (k in 0 until trunk + 1) put(c, x, y + k, z, B.LOG, true)
    }

    private fun giantMushroom(c: Chunk, x: Int, y: Int, z: Int, kind: Int) {
        val stem = 4 + kind % 4
        val cap = if (kind % 3 == 0) B.CAP_BLUE else B.CAP_RED
        val r = 2 + kind % 2
        for (dz in -r..r) for (dx in -r..r) { val d = dx * dx + dz * dz; if (d <= r * r + 1) put(c, x + dx, y + stem, z + dz, cap, false); if (d in (r - 1) * (r - 1) + 1..r * r + 1) put(c, x + dx, y + stem - 1, z + dz, cap, false) }
        for (dz in -1..1) for (dx in -1..1) if (abs(dx) + abs(dz) <= 1) put(c, x + dx, y + stem + 1, z + dz, cap, false)
        for (k in 0 until stem) put(c, x, y + k, z, B.STEM, true)
    }

    private fun blossomTree(c: Chunk, x: Int, y: Int, z: Int, kind: Int) {
        val trunk = 4 + kind % 2
        for (dy in -2..2) for (dz in -3..3) for (dx in -3..3) {
            val yy = y + trunk - 1 + dy
            val r = dx * dx + dz * dz + (if (dy > 0) dy * dy * 3 else dy * dy)
            if (r <= 9 && Noise.hash(x + dx, yy, z + dz, seed + 5) < 0.85f) put(c, x + dx, yy, z + dz, B.BLOSSOM_LEAVES, false)
        }
        for (k in 0 until trunk + 1) put(c, x, y + k, z, B.LOG, true)
    }

    private fun deadTree(c: Chunk, x: Int, y: Int, z: Int, kind: Int) {
        val trunk = 3 + kind % 4
        for (k in 0 until trunk) put(c, x, y + k, z, B.BASALT, true)
        val dx = if (kind % 2 == 0) 1 else -1
        put(c, x + dx, y + trunk - 1, z, B.BASALT, true); put(c, x + dx * 2, y + trunk, z, B.BASALT, true)
    }

    private fun paleTree(c: Chunk, x: Int, y: Int, z: Int, kind: Int) {
        val trunk = 6 + kind % 4
        // a tall pale trunk with a drooping violet crown
        for (dy in -3..1) for (dz in -3..3) for (dx in -3..3) {
            val d = dx * dx + dz * dz + (if (dy > 0) dy * dy * 4 else 0)
            val yy = y + trunk + dy
            if (d <= 9 && (dy >= -1 || d >= 6)) put(c, x + dx, yy, z + dz, B.VIOLET_LEAVES, false)
        }
        for (k in 0 until trunk + 1) put(c, x, y + k, z, B.PALE_LOG, true)
    }

    /** A safe spawn point near the origin: on land, out of water. */
    fun spawnPoint(): IntArray {
        alien?.let { val h = it.height(3, 3); return intArrayOf(3, h + 1, 3) }
        for (r in 0..64 step 4) for (a in 0 until 8) {
            val x = (r * kotlin.math.cos(a * 0.785f)).toInt(); val z = (r * kotlin.math.sin(a * 0.785f)).toInt()
            val h = height(x, z)
            if (h > Chunk.SEA + 1 && waterLevel(x, z) < 0 && Sanctum.near(seed, x, z) == null) return intArrayOf(x, h + 1, z)
        }
        return intArrayOf(0, height(0, 0) + 1, 0)
    }
}
