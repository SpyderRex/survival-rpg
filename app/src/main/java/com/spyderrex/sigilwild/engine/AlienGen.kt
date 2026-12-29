package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Shapes the land of other worlds. One recipe for each kind of world, bent by the world's own seed. */
class AlienGen(val p: Planet, private val gen: WorldGen) {
    private val s = p.seed
    val sea: Int = when (p.kind) { WorldKind.OCEAN -> 42; WorldKind.EMBER -> 27; WorldKind.CRYSTAL, WorldKind.FUNGAL -> 27; WorldKind.CLOCKWORK -> 25; WorldKind.ICE -> 26; WorldKind.WATCHER -> 26; else -> -1 }
    private fun fbm(x: Float, z: Float, d: Float, o: Int, k: Int) = Noise.fbm(x / d, z / d, o, s + k)
    private fun sm(t0: Float): Float { val t = t0.coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    fun zone(x: Int, z: Int): Int { if (p.kind == WorldKind.ORBIT) return Deck.zone(p, x, z); val v = fbm(x.toFloat(), z.toFloat(), 190f, 2, 5); return if (v < -0.1f) 0 else if (v < 0.14f) 1 else 2 }

    /** Where the new green has got to: thick around the places that were mended, thinner the farther out. */
    private fun lush(x: Int, z: Int): Boolean { var k = 0.12f; for (st in p.sites) if (st.type == Planet.ENGINE || st.type == Planet.GROVE || st.type == Planet.HEART) { val dx = (x - st.x).toFloat(); val dz = (z - st.z).toFloat(); val d = sqrt(dx * dx + dz * dz); if (d < 130f) k = max(k, 1.15f - d / 130f) }; return Noise.perlin(x / 13f, z / 13f, s + 91) * 0.5f + 0.5f < k }

    // ---- what's odd about the land here, besides the kind of world it is
    private val twist = p.twist
    private fun bend(x: Int, z: Int, h0: Float): Float { val fx = x.toFloat(); val fz = z.toFloat(); return when (twist) {
        1 -> { val v = fbm(fx, fz, 70f, 2, 201); if (v > 0.06f) floor((h0 + min(1f, (v - 0.06f) * 9f) * 15f) / 5f) * 5f else h0 }                          // table hills
        2 -> { val v = abs(fbm(fx, fz, 120f, 2, 202)); if (v < 0.05f) h0 - sm(1f - v / 0.05f) * min(20f, h0 - 12f).coerceAtLeast(0f) else h0 }                 // deep canyons
        4 -> h0 + max(0f, fbm(fx, fz, 210f, 3, 204)) * 38f                                                                                               // great slow mountains
        5 -> { var h = h0; val cell = 74; val gx = Math.floorDiv(x, cell); val gz = Math.floorDiv(z, cell); for (dz in -1..1) for (dx in -1..1) { val cx = gx + dx; val cz = gz + dz; if (Noise.hash(cx, cz, 55, s) > 0.5f) continue; val r = 9f + Noise.hash(cx, cz, 56, s) * 15f; val px = cx * cell + Noise.hash(cx, cz, 57, s) * cell; val pz = cz * cell + Noise.hash(cx, cz, 58, s) * cell; val d = sqrt((fx - px) * (fx - px) + (fz - pz) * (fz - pz)) / r; if (d < 1.3f) h += if (d < 1f) (d * d - 1f) * r * 0.4f else r * 0.12f * (1f - (d - 1f) / 0.3f) }; h }      // craters
        8 -> h0 * 0.35f + max(sea + 3f, 33f) * 0.65f                                                                                                      // flat as a table
        10 -> h0 + kotlin.math.sin((fx * 0.8f + fz * 0.6f + fbm(fx, fz, 90f, 2, 210) * 26f) / 8f) * 3.4f                                                    // ripples, like a shore
        else -> h0 } }
    private fun marvel(c: Chunk) {
        if (twist == 0 || p.kind == WorldKind.ISLES && twist != 9) return
        val cell = when (twist) { 3 -> 64; 6 -> 30; 7 -> 26; 9 -> 34; 11 -> 40; else -> return }; val m = 14; val x0 = c.cx * 16; val z0 = c.cz * 16
        for (gz in Math.floorDiv(z0 - m, cell)..Math.floorDiv(z0 + 15 + m, cell)) for (gx in Math.floorDiv(x0 - m, cell)..Math.floorDiv(x0 + 15 + m, cell)) {
            if (Noise.hash(gx, gz, 61, s) > 0.62f) continue; val x = gx * cell + Noise.hashInt(gx, gz, 62, s) % cell; val z = gz * cell + Noise.hashInt(gx, gz, 63, s) % cell; if (x * x + z * z < 900 || p.sites.any { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < (it.r + 16) * (it.r + 16) }) continue
            val h = height(x, z); if (gen.seas.any && gen.seas.drowns(x, z, 16f) || gen.grottos.hill(x, z, 9f)) continue; val k = Noise.hashInt(gx, gz, 64, s); if (sea > 0 && h <= sea && twist != 9) continue
            fun put(dx: Int, y: Int, dz: Int, id: Int) { val lx = x + dx - x0; val lz = z + dz - z0; if (lx in 0..15 && lz in 0..15 && y in 1 until Chunk.H - 1) c.setRaw(lx, y, lz, id) }
            val rock = when (p.kind) { WorldKind.EMBER -> B.BASALT; WorldKind.ICE -> B.ICE; WorldKind.CRYSTAL -> B.SANDSTONE; WorldKind.WATCHER -> B.FLESH; WorldKind.AXIOM -> B.MARBLE; WorldKind.CLOCKWORK -> B.BRASS; else -> B.STONE }
            when (twist) {
                3 -> { val r = 7 + k % 6; val ax = k % 2 == 0; for (q in 0..60) { val a = q * 0.05236f; val u = (kotlin.math.cos(a) * r).toInt(); val v = (kotlin.math.sin(a) * r * 1.2f).toInt(); for (e in -1..1) for (w in -1..1) if (ax) put(u + w, h + v, e, rock) else put(e, h + v, u + w, rock) } }       // stone arches
                6 -> { val t = 14 + k % 18; for (q in 0 until t) { val w = (3.2f * (1f - q / t.toFloat())).toInt(); for (dz in -w..w) for (dx in -w..w) if (dx * dx + dz * dz <= w * w + 1) put(dx + q * (k % 3 - 1) / 9, h + q, dz, rock) } }                                     // needles
                7 -> { val t = 9 + k % 9; val leaf = if (k % 2 == 0) B.VIOLET_LEAVES else B.BLOSSOM_LEAVES; for (q in 1..t) { val w = if (q < 3) 1 else 0; for (dz in -w..w) for (dx in -w..w) if (abs(dx) + abs(dz) <= 1) put(dx, h + q, dz, B.PALE_LOG) }; val r = 5; for (dy in -1..4) for (dz in -r..r) for (dx in -r..r) { val d = dx * dx + dz * dz + dy * dy * 4; if (d <= 27 && d > 11) put(dx, h + t + dy, dz, leaf) }; for (q in 0..3) { val (ax, az) = D4[q]; for (v in 1..2 + (k + q) % 4) put(ax * 5, h + t - v, az * 5, leaf) } }      // weeping giants
                9 -> { val y = (if (p.kind == WorldKind.ISLES) 30 else h + 13) + k % 12; val r = 3 + k % 4; for (dy in -r..0) for (dz in -r..r) for (dx in -r..r) { val w = r + dy * 0.8f; if (dx * dx + dz * dz <= w * w) put(dx, y + dy, dz, if (dy == 0) B.GRASS else rock) }; put(0, y + 1, 0, B.BULB); if (k % 3 == 0) put(1, y + 1, 0, B.CRYSTAL) }       // stones that never came down
                11 -> { val r = 4 + k % 4; for (q in 0..4) { val t = 5 + r - q; for (v in 0 until t) { val lean = (v * v) / 14; put(q * 3 - 6, h + v, r - lean, B.MARBLE); put(q * 3 - 6, h + v, -r + lean, B.MARBLE) } }; for (q in -7..7) put(q, h + 1, 0, B.MARBLE); for (dy in 0..3) for (dz in -2..2) for (dx in 0..4) if (dz * dz + (dy - 1) * (dy - 1) <= 5) put(9 + dx, h + 1 + dy, dz, if (abs(dz) == 1 && dy == 2 && dx == 4) B.AIR else B.MARBLE) }       // somebody's bones
            } }
    }

    /** The land before anything is set on it. */
    private fun raw(x: Int, z: Int): Float {
        val fx = x.toFloat(); val fz = z.toFloat()
        return when (p.kind) {
            WorldKind.DUST -> {
                var h = 34f + fbm(fx, fz, 160f, 3, 1) * 9f + fbm(fx, fz, 40f, 2, 2) * 2f
                for ((cell, big) in CR) { val gx = Math.floorDiv(x, cell); val gz = Math.floorDiv(z, cell)
                    for (dz in -1..1) for (dx in -1..1) { val cx = gx + dx; val cz = gz + dz; if (Noise.hash(cx, cz, cell, s) > 0.55f) continue
                        val r = big * (0.5f + Noise.hash(cx, cz, 2, s + cell) * 0.6f); val px = cx * cell + Noise.hash(cx, cz, 3, s + cell) * cell; val pz = cz * cell + Noise.hash(cx, cz, 4, s + cell) * cell
                        val d = sqrt((fx - px) * (fx - px) + (fz - pz) * (fz - pz)) / r
                        if (d < 1.35f) h += if (d < 1f) (d * d - 1f) * r * 0.36f + r * 0.1f else r * 0.1f * (1f - (d - 1f) / 0.35f) } }
                h
            }
            WorldKind.EMBER -> {
                var h = 31f + fbm(fx, fz, 110f, 3, 1) * 13f + abs(fbm(fx, fz, 34f, 2, 2)) * 5f
                val cell = 130; val gx = Math.floorDiv(x, cell); val gz = Math.floorDiv(z, cell)
                for (dz in -1..1) for (dx in -1..1) { val cx = gx + dx; val cz = gz + dz; if (Noise.hash(cx, cz, 9, s) > 0.6f) continue
                    val px = cx * cell + 20 + Noise.hash(cx, cz, 10, s) * 90; val pz = cz * cell + 20 + Noise.hash(cx, cz, 11, s) * 90; val r = 26f + Noise.hash(cx, cz, 12, s) * 14f
                    val d = sqrt((fx - px) * (fx - px) + (fz - pz) * (fz - pz)); if (d < r) { val k = 1f - d / r; h += if (d < 6f) k * r * 1.05f - (6f - d) * 1.6f else k * r * 1.05f } }
                h
            }
            WorldKind.CRYSTAL -> 33f + fbm(fx, fz, 120f, 3, 1) * 11f + (1f - abs(fbm(fx + fz * 0.4f, fz, 38f, 2, 2))) * 4f - 2f
            WorldKind.FUNGAL -> 32f + fbm(fx, fz, 90f, 3, 1) * 12f + fbm(fx, fz, 26f, 2, 2) * 3f
            WorldKind.ICE -> { val c = abs(fbm(fx, fz, 95f, 2, 3)); var h = 38f + fbm(fx, fz, 150f, 3, 1) * 8f; if (c < 0.035f) h -= sm(1f - c / 0.035f) * 22f; h }
            WorldKind.OCEAN -> { val v = fbm(fx, fz, 130f, 4, 1); var h = 27f + v * 22f; val a = fbm(fx, fz, 55f, 2, 2); if (a > 0.28f) h = max(h, 38f + (a - 0.28f) * 34f); h }
            WorldKind.CLOCKWORK -> 28f + floor((fbm(fx, fz, 85f, 2, 1) * 0.5f + 0.5f) * 6f) * 4f - (if (abs(fbm(fx, fz, 70f, 2, 3)) < 0.045f) 40f else 0f)
            WorldKind.AXIOM -> 33f
            WorldKind.WATCHER -> 34f + kotlin.math.sin(fx / 17f + fbm(fx, fz, 60f, 2, 2) * 3f) * kotlin.math.cos(fz / 19f) * 5f + fbm(fx, fz, 120f, 2, 1) * 9f
            else -> 34f
        }
    }

    private fun siteLevel(st: Planet.Site): Float = max(raw(st.x, st.z), sea + 2.6f).coerceIn(14f, 62f)
    /** How the land lies with its seas in it; [bed] can be far below nothing. */
    fun bed(x: Int, z: Int): Int { val h = height(x, z); if (!gen.seas.any) return h; val b = gen.seas.at(x, z) ?: return h
        if (b.kind == Basin.WIDE) { var d = (sea - h).toFloat()
            // a world as flat as a table is still an ocean underneath
            if (twist == 8 && d > 1f) { val hf = raw(x, z).coerceIn(6f, 78f) * 0.35f + max(sea + 3f, 33f) * 0.65f; if (abs(hf - h) < 1.05f) d = 1f + (sea - hf - 1f) * 4.9f }
            if (d <= 6f) return h; val k = gen.seas.leave(x, z); if (k <= 0f) return h; val v = abs(fbm(x.toFloat(), z.toFloat(), 230f, 2, 77)); val rift = if (v < 0.075f && d > 9) sm((1f - v / 0.075f) * 1.2f) * sm((d - 9f) / 8f) * 150f else 0f; return h - (((d - 6) * 3.9f + rift) * k).toInt() }
        val t = b.inside(x, z); if (t <= -Basin.BANK) return h
        if (t > 0f) { val d = b.depth(t, x, z); return if (d <= 0f) b.level + 1 + (-d).toInt() else b.level - max(1, floor(d + 0.5f).toInt()) }
        val k = (-t / Basin.BANK).let { it * it * (3 - 2 * it) }; val e = b.level + 1; return max(e, (e + (h - e) * k + 0.3f).toInt()) }
    fun height(x: Int, z: Int): Int {
        if (p.kind == WorldKind.ISLES) return isleTop(x, z); if (p.kind == WorldKind.ORBIT) return Deck.height(p, x, z)
        var h = raw(x, z).coerceIn(6f, 78f); val sites = p.sites; if (twist > 0) h = bend(x, z, h)
        if (p.kind == WorldKind.CLOCKWORK && h < 14f) h = 18f
        // the ground around important places is level, and dry
        for (st in sites) { val ix = x - st.x; val iz = z - st.z; val lim = st.r + 12; if (ix > lim || ix < -lim || iz > lim || iz < -lim) continue; val dx = ix.toFloat(); val dz = iz.toFloat(); val d = sqrt(dx * dx + dz * dz); if (d > st.r + 12f) continue
            val l = siteLevel(st); h = if (d <= st.r + 1f) l else l + (h - l) * sm((d - st.r - 1f) / 11f) }
        return floor(h).toInt().coerceIn(6, Chunk.H - 10)
    }
    fun waterLevel(x: Int, z: Int): Int { val h = bed(x, z); val b = if (gen.seas.any) gen.seas.at(x, z) else null; if (b != null && b.kind != Basin.WIDE && b.inside(x, z) > -Basin.BANK) return if (h < b.level) b.level else -1; return if (sea > 0 && h < sea) sea else -1 }

    // ---- floating islands
    private class Isle(val x: Float, val z: Float, val r: Float, val y: Float, val seed: Int, val flat: Boolean = false)
    private fun isles(x: Int, z: Int): List<Isle> {
        val out = ArrayList<Isle>(8); val cell = 25; val gx = Math.floorDiv(x, cell); val gz = Math.floorDiv(z, cell)
        for (st in p.sites) if (abs(st.x - x) < st.r + 8 && abs(st.z - z) < st.r + 8) out += Isle(st.x + 0.5f, st.z + 0.5f, st.r + 4f, 48f, st.x * 31 + st.z, st.type >= Planet.CITY && st.type != Planet.PLAIN)
        for (dz in -1..1) for (dx in -1..1) { val cx = gx + dx; val cz = gz + dz; if (Noise.hash(cx, cz, 21, s) > 0.86f) continue
            val y = 46f + fbm(cx * cell.toFloat(), cz * cell.toFloat(), 120f, 2, 6) * 26f + (Noise.hash(cx, cz, 22, s) - 0.5f) * 5f
            out += Isle(cx * cell + 5 + Noise.hash(cx, cz, 23, s) * 15f, cz * cell + 5 + Noise.hash(cx, cz, 24, s) * 15f, 7f + Noise.hash(cx, cz, 25, s) * 7.5f, y, cx * 73 + cz) }
        return out
    }
    private fun top(i: Isle, x: Int, z: Int): Int { val d = sqrt((x + 0.5f - i.x) * (x + 0.5f - i.x) + (z + 0.5f - i.z) * (z + 0.5f - i.z)); val r = i.r + Noise.perlin(x / 5f, z / 5f, i.seed + s) * 2.2f; return if (d > r) -1 else if (i.flat && d < r - 3f) i.y.toInt() else floor(i.y + (Noise.perlin(x / 9f, z / 9f, i.seed) * 1.6f)).toInt() }
    private fun isleTop(x: Int, z: Int): Int { var b = 6; for (i in isles(x, z)) b = max(b, top(i, x, z)); return b }

    // ------------------------------------------------------------------ filling a chunk
    fun generate(c: Chunk) {
        if (p.kind == WorldKind.ORBIT) { Deck.build(c, p); return }
        val x0 = c.cx * 16; val z0 = c.cz * 16
        val green = p.green; val hs = IntArray(18 * 18); for (z in -1..16) for (x in -1..16) hs[(z + 1) * 18 + x + 1] = gen.bed(x0 + x, z0 + z)
        val near = IntArray(256)
        for (z in 0 until 16) for (x in 0 until 16) {
            val wx = x0 + x; val wz = z0 + z; val h = hs[(z + 1) * 18 + x + 1]; val wl = waterLevel(wx, wz); near[z * 16 + x] = if (wl > 0) wl else if (sea > 0 && h < sea + 3) sea else -1
            if (p.kind == WorldKind.ISLES) { isleColumn(c, x, z, wx, wz); continue }
            val steep = max(abs(h - hs[(z + 1) * 18 + x]), abs(h - hs[z * 18 + x + 1])) + (if (gen.grottos.crag(wx, wz)) 2 else 0); val zn = zone(wx, wz)
            val (top, sub, rock) = ground(wx, wz, h, steep, zn)
            for (y in 0 until Chunk.H) {
                val id = if (y == 0 && h > 0) B.BEDROCK else if (y > h) (if (y <= wl) (if (gen.seas.any && p.kind == WorldKind.EMBER && gen.seas.drowns(wx, wz, Basin.BANK)) B.WATER else if (y == wl && p.kind == WorldKind.ICE && abs(fbm(wx.toFloat(), wz.toFloat(), 46f, 2, 78)) < 0.06f && gen.seas.drowns(wx, wz, 0f)) B.WATER else liquid(y, wl)) else B.AIR) else if (y == h) (if (wl > 0) bed() else if (green && lush(wx, wz)) B.GRASS else top) else if (h - y < 4) sub else rock
                if (id != B.AIR) c.setRaw(x, y, z, id)
            }
        }
        if (p.kind != WorldKind.ISLES && p.kind != WorldKind.AXIOM) gen.carveCaves(c, hs, near)
        ores(c)
        plants(c, hs)
        features(c); marvel(c)
        for (st in p.sites) if (abs(st.x - x0 - 8) < st.r + 14 && abs(st.z - z0 - 8) < st.r + 14) { site(c, st); if (st.type >= Planet.CITY || st.type == Planet.HEART && !p.stones) Cities(c, p, st, height(st.x, st.z)).draw() }
        ruins(c)
    }

    private fun liquid(y: Int, wl: Int) = when (p.kind) { WorldKind.EMBER -> B.LAVA; WorldKind.ICE -> if (y == wl) B.ICE else B.WATER; else -> B.WATER }
    private fun bed() = when (p.kind) { WorldKind.EMBER -> B.BASALT; WorldKind.CLOCKWORK -> B.STONE_BRICK; WorldKind.OCEAN, WorldKind.CRYSTAL -> B.SAND; WorldKind.FUNGAL -> B.MUD; else -> B.STONE }
    private fun ground(x: Int, z: Int, h: Int, steep: Int, zn: Int): Triple<Int, Int, Int> = when (p.kind) {
        WorldKind.DUST -> Triple(B.DUST, B.DUST, B.STONE)
        WorldKind.EMBER -> Triple(if (h >= 56) B.LAVA else if (steep >= 3) B.BASALT else if (zn == 1) B.BASALT else B.ASH, B.BASALT, B.STONE)
        WorldKind.CRYSTAL -> Triple(if (steep >= 4) B.STONE else B.SAND, B.SANDSTONE, B.STONE)
        WorldKind.FUNGAL -> Triple(if (h <= sea + 1) B.MUD else B.MYCEL, B.DIRT, B.STONE)
        WorldKind.ICE -> Triple(if (steep >= 3) B.ICE else B.SNOW, if (zn == 1) B.ICE else B.SNOW, B.STONE)
        WorldKind.OCEAN -> Triple(if (h <= sea + 1) B.SAND else B.GRASS, if (h <= sea + 1) B.SAND else B.DIRT, B.STONE)
        WorldKind.CLOCKWORK -> { val e = steep >= 3; val m = Math.floorMod(x, 9) == 0 || Math.floorMod(z, 9) == 0; Triple(if (e) B.BRASS else if (m) B.GEAR else if ((x / 9 + z / 9) % 3 == 0) B.STONE_BRICK else B.POLISHED_STONE, if (e) B.GEAR else B.STONE_BRICK, B.STONE) }
        WorldKind.AXIOM -> Triple(if ((Math.floorDiv(x, 6) + Math.floorDiv(z, 6)) and 1 == 0) B.MARBLE else B.OBSIDIAN, B.MARBLE, B.STONE)
        else -> Triple(B.FLESH, B.FLESH, B.STONE)
    }

    private fun isleColumn(c: Chunk, x: Int, z: Int, wx: Int, wz: Int) {
        c.setRaw(x, 0, z, B.BEDROCK); for (y in 1..2) c.setRaw(x, y, z, B.CLOUD); if (Noise.perlin(wx / 11f, wz / 11f, s + 8) > 0f) c.setRaw(x, 3, z, B.CLOUD)
        for (i in isles(wx, wz)) { val t = top(i, wx, wz); if (t < 0) continue
            val d = sqrt((wx + 0.5f - i.x) * (wx + 0.5f - i.x) + (wz + 0.5f - i.z) * (wz + 0.5f - i.z))
            val depth = max(2f, min(24f, (i.r - d) * 1.15f) + Noise.perlin(wx / 3f, wz / 3f, i.seed + 3) * 3f)
            for (y in max(4, (t - depth).toInt())..t) c.setRaw(x, y, z, if (y == t) B.GRASS else if (t - y < 3) B.DIRT else B.STONE) }
    }

    private fun ores(c: Chunk) {
        for (z in 0 until 16) for (x in 0 until 16) for (y in 1 until 60) { if (c.get(x, y, z) != B.STONE) continue
            val r = Noise.hash(c.cx * 16 + x, y, c.cz * 16 + z, s + 71)
            val o = when { r < 0.0035f -> B.STAR_ORE; r < 0.009f -> B.IRON_ORE; r < 0.0125f -> B.AETHER_ORE; r < 0.019f -> B.COAL_ORE; else -> continue }
            c.setRaw(x, y, z, o); if (x < 15 && c.get(x + 1, y, z) == B.STONE) c.setRaw(x + 1, y, z, o); if (c.get(x, y + 1, z) == B.STONE) c.setRaw(x, y + 1, z, o) }
    }

    private fun plants(c: Chunk, hs: IntArray) {
        for (z in 0 until 16) for (x in 0 until 16) { val h = hs[(z + 1) * 18 + x + 1]; if (h < 4 || h + 1 >= Chunk.H || c.get(x, h + 1, z) != B.AIR) continue
            val t = c.get(x, h, z); val wx = c.cx * 16 + x; val wz = c.cz * 16 + z; val r = Noise.hash(wx, 3, wz, s + 81); val zn = zone(wx, wz)
            if (t == B.GRASS && p.green && p.kind != WorldKind.OCEAN && p.kind != WorldKind.ISLES) { val q = if (r < 0.2f) B.TALL_GRASS else if (r < 0.23f) B.FLOWER_RED else if (r < 0.26f) B.MOONBLOOM else if (r < 0.28f) B.BULB else -1; if (q >= 0) c.setRaw(x, h + 1, z, q); continue }
            val id = when (p.kind) {
                WorldKind.DUST -> if (r < 0.004f) B.LOOSE_STONES else if (r < 0.0052f) B.BULB else -1
                WorldKind.EMBER -> if (t == B.LAVA) -1 else if (r < 0.01f) B.LOOSE_STONES else if (r < 0.014f) B.BULB else if (r < 0.017f) B.PODS else -1
                WorldKind.CRYSTAL -> if (r < 0.03f) B.FROND else if (r < 0.036f) B.PODS else if (r < 0.044f) B.BULB else if (r < 0.05f) B.LOOSE_STONES else -1
                WorldKind.FUNGAL -> if (r < 0.1f) B.MUSHROOM else if (r < 0.15f) B.FROND else if (r < 0.17f) B.BULB else if (r < 0.18f) B.PODS else -1
                WorldKind.ICE -> if (r < 0.006f) B.BULB else if (r < 0.011f) B.PODS else if (r < 0.016f) B.LOOSE_STONES else -1
                WorldKind.OCEAN, WorldKind.ISLES -> if (t != B.GRASS) -1 else if (r < 0.16f) B.TALL_GRASS else if (r < 0.2f) B.FROND else if (r < 0.215f) B.PODS else if (r < 0.225f) B.BULB else if (r < 0.235f) B.FALLEN_BRANCH else if (r < 0.245f) B.LOOSE_STONES else -1
                WorldKind.CLOCKWORK -> if (r < 0.004f) B.PODS else if (r < 0.007f) B.LOOSE_STONES else -1
                WorldKind.AXIOM -> if (r < 0.0015f) B.BULB else if (r < 0.0025f) B.PODS else -1
                else -> if (r < 0.05f + zn * 0.02f) B.FROND else if (r < 0.12f) B.PODS.takeIf { r < 0.075f } ?: -1 else if (r < 0.125f) B.BULB else -1
            }
            if (id >= 0) c.setRaw(x, h + 1, z, id) }
    }

    /** Things bigger than a block, decided per cell so they join up across chunks. */
    private fun features(c: Chunk) {
        val cell = when (p.kind) { WorldKind.FUNGAL -> 9; WorldKind.CRYSTAL -> 8; WorldKind.AXIOM -> 24; WorldKind.CLOCKWORK -> 22; WorldKind.OCEAN -> 13; WorldKind.WATCHER -> 11; WorldKind.DUST -> 17; WorldKind.EMBER -> 12; WorldKind.ICE -> 13; else -> 9 }
        val x0 = c.cx * 16; val z0 = c.cz * 16; val m = 9
        for (gz in Math.floorDiv(z0 - m, cell)..Math.floorDiv(z0 + 15 + m, cell)) for (gx in Math.floorDiv(x0 - m, cell)..Math.floorDiv(x0 + 15 + m, cell)) {
            val x = gx * cell + Noise.hashInt(gx, gz, 31, s) % cell; val z = gz * cell + Noise.hashInt(gx, gz, 32, s) % cell
            if (p.sites.any { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < (it.r + 5) * (it.r + 5) } || gen.grottos.hill(x, z, 7f)) continue
            val h = bed(x, z); if (gen.seas.any && h < 200 && gen.seas.drowns(x, z) || h < sea - 22) continue; val r = Noise.hash(gx, gz, 33, s); val k = Noise.hashInt(gx, gz, 34, s); val zn = zone(x, z)
            fun put(dx: Int, y: Int, dz: Int, id: Int, force: Boolean = true) { val lx = x + dx - x0; val lz = z + dz - z0; if (lx !in 0..15 || lz !in 0..15 || y !in 1 until Chunk.H - 1) return; if (force || c.get(lx, y, lz).let { it == B.AIR || B.def(it).replaceable && it != B.WATER }) c.setRaw(lx, y, lz, id) }
            fun ball(cy: Int, rad: Float, id: (Int, Int, Int) -> Int) { val n = rad.toInt() + 1; for (dy in -n..n) for (dz in -n..n) for (dx in -n..n) if (dx * dx + dy * dy + dz * dz <= rad * rad) put(dx, cy + dy, dz, id(dx, dy, dz)) }
            when (p.kind) {
                WorldKind.DUST -> if (r < 0.3f) { ball(h + 1, 1.2f + (k % 3) * 0.7f) { _, _, _ -> B.STONE } } else if (r < 0.36f) for (q in 0..2 + k % 3) put(0, h + 1 + q, 0, B.CRYSTAL)
                WorldKind.EMBER -> if (h in sea + 1..50) { if (r < 0.28f) { val t = 3 + k % 6; for (q in 0 until t) { put(0, h + 1 + q, 0, if (q == t - 1 && k % 3 == 0) B.EMBER_VENT else B.BASALT); if (q < t / 2) { put(1, h + 1 + q, 0, B.BASALT); put(0, h + 1 + q, 1, B.BASALT) } } } else if (r < 0.4f) put(0, h, 0, B.EMBER_VENT) else if (r < 0.46f) { for (q in 0..3 + k % 3) put(0, h + 1 + q, 0, B.OBSIDIAN) } }
                WorldKind.CRYSTAL -> if (h > sea && r < 0.2f + zn * 0.14f) { val t = 4 + k % (6 + zn * 5); val w = if (t > 9) 1 else 0; for (q in 0 until t) { for (dz in -w..w) for (dx in -w..w) if (abs(dx) + abs(dz) <= w && q < t - (abs(dx) + abs(dz)) * 3) put(dx, h + 1 + q, dz, B.CRYSTAL) }
                    if (k % 4 == 0) for (q in 1..2 + k % 3) { val (ax, az) = D4[k / 7 % 4]; put(ax * (w + (q + 1) / 2), h + q, az * (w + (q + 1) / 2), B.CRYSTAL) } }
                WorldKind.FUNGAL -> if (h > sea && r < 0.36f + (if (zn == 0) 0.2f else 0f)) { val t = 6 + k % 11; val cr = 2 + (t + k) % 4; val cap = if (k % 3 == 0) B.CAP_BLUE else if (k % 3 == 1) B.CAP_RED else B.VIOLET_LEAVES
                    for (q in 0 until t) { put(0, h + 1 + q, 0, B.STEM); if (t > 12 && q < t - 2) { put(1, h + 1 + q, 0, B.STEM); put(0, h + 1 + q, 1, B.STEM); put(1, h + 1 + q, 1, B.STEM) } }
                    for (dz in -cr..cr) for (dx in -cr..cr) { val d = dx * dx + dz * dz; if (d <= cr * cr + 1) put(dx, h + t + 1, dz, cap); if (d <= cr * cr + 1 && d > (cr - 1) * (cr - 1)) put(dx, h + t, dz, cap); if (d <= (cr - 1) * (cr - 1)) put(dx, h + t + 2, dz, cap) } }
                WorldKind.ICE -> if (h > sea && r < 0.16f + (if (zn == 2) 0.25f else 0f)) { val t = 4 + k % 12; for (q in 0 until t) { val w = if (q < t / 4) 1 else 0; for (dz in -w..w) for (dx in -w..w) if (abs(dx) + abs(dz) <= w) put(dx, h + 1 + q, dz, if (q > t * 2 / 3) B.CRYSTAL else B.ICE) } }
                WorldKind.OCEAN -> if (h < sea - 3) { if (r < 0.3f) { val cr = 2 + k % 4; for (dz in -cr..cr) for (dx in -cr..cr) { val d = dx * dx + dz * dz; if (d <= cr * cr + 1 && !(dx > 0 && abs(dz) < dx / 2)) put(dx, sea + 1, dz, B.LEAVES) }; if (k % 3 == 0) put(0, sea + 2, 0, B.BULB) }
                        else if (r < 0.75f) { val t = min(sea - h - 2, 2 + k % 7); for (q in 0 until t) { put(0, h + 1 + q, 0, B.CORAL); if (q % 2 == 1) { val (ax, az) = D4[(k + q) % 4]; put(ax, h + 1 + q, az, B.CORAL); if (k % 2 == 0) put(ax * 2, h + 2 + q, az * 2, B.CORAL) } } } }
                    else if (h > sea + 1 && r < 0.5f) palm(::put, h, k)
                WorldKind.ISLES -> if (h > 20 && r < 0.42f) { if (k % 3 == 0) { val t = 4 + k % 3; for (q in 0..t) put(0, h + 1 + q, 0, B.PALE_LOG); ball(h + t + 1, 2.5f) { _, _, _ -> B.BLOSSOM_LEAVES }; put(0, h + t, 0, B.PALE_LOG) } else palm(::put, h, k) }
                WorldKind.CLOCKWORK -> if (h > sea && r < 0.5f) { if (k % 3 == 0) { val t = 7 + k % 12; for (q in 0 until t) for (dz in -1..1) for (dx in -1..1) put(dx, h + 1 + q, dz, if (dx == 0 && dz == 0) B.GEAR else if (abs(dx) + abs(dz) == 2) B.BRASS else if (q % 4 == 2) B.GEAR else B.STONE_BRICK); put(0, h + t + 1, 0, B.AETHER_LAMP) }
                        else if (k % 3 == 1) { val cr = 3 + k % 3; val cy = h + cr; for (dy in -cr..cr) for (dx in -cr..cr) { val d = sqrt((dx * dx + dy * dy).toFloat()); if (d <= cr - 1.2f && d > 1.4f && (dx == 0 || dy == 0) || d > cr - 1.4f && d < cr + 0.45f) put(dx, cy + dy, 0, B.BRASS) }; put(0, cy, 0, B.GEAR) }
                        else { put(0, h + 1, 0, B.BRASS); for (q in 2..4) put(0, h + q, 0, B.FENCE); put(0, h + 5, 0, B.AETHER_LAMP) } }
                WorldKind.AXIOM -> if (r < 0.75f) { val n = 2 + k % 4; val a = if (k % 2 == 0) B.OBSIDIAN else B.MARBLE; val lift = if (k % 5 == 0) 7 + k % 9 else 0
                    when (k / 11 % 4) { 0 -> for (dy in 0..n * 2) for (dz in -n..n) for (dx in -n..n) { val e = (if (abs(dx) == n) 1 else 0) + (if (abs(dz) == n) 1 else 0) + (if (dy == 0 || dy == n * 2) 1 else 0); if (e >= (if (k % 3 == 0) 2 else 1)) put(dx, h + 1 + lift + dy, dz, a) }
                        1 -> ball(h + 1 + n + lift, n + 0.4f) { _, _, _ -> a }; 2 -> for (dy in 0..n) for (dz in -n..n) for (dx in -n..n) if (max(abs(dx), abs(dz)) == n - dy) put(dx, h + 1 + lift + dy, dz, a)
                        else -> for (dy in 0..n * 3) for (dz in -1..1) for (dx in -1..1) put(dx, h + 1 + dy, dz, if (dy % 3 == 0) B.AETHER_LAMP.takeIf { dx == 0 && dz == 0 } ?: a else a) } }
                WorldKind.WATCHER -> if (h > sea && r < 0.34f + zn * 0.08f) { val t = 3 + k % 7; for (q in 0 until t) put(0, h + 1 + q, 0, B.FLESH); val er = 1.6f + (k % 3) * 0.6f; ball(h + t + er.toInt() + 1, er) { dx, dy, dz -> if ((abs(dx) >= er.toInt() || abs(dz) >= er.toInt()) && abs(dy) <= 0 && (dx == 0 || dz == 0)) B.EYE else B.FLESH } }
                else -> {}
            }
        }
    }
    private fun palm(put: (Int, Int, Int, Int, Boolean) -> Unit, h: Int, k: Int) {
        val t = 4 + k % 4; val (bx, bz) = D4[k / 5 % 4]
        for (q in 0..t) put(if (q > t / 2) bx else 0, h + 1 + q, if (q > t / 2) bz else 0, B.LOG, true)
        for ((ax, az) in D4) for (q in 0..3) put(bx + ax * q, h + t + 2 - (if (q == 3) 1 else 0), bz + az * q, B.LEAVES, false)
        for ((ax, az) in listOf(1 to 1, -1 to 1, 1 to -1, -1 to -1)) for (q in 1..2) put(bx + ax * q, h + t + 2 - (if (q == 2) 1 else 0), bz + az * q, B.LEAVES, false)
    }

    // ------------------------------------------------------------------ places that matter
    private fun site(c: Chunk, st: Planet.Site) {
        val y = height(st.x, st.z)
        val put = { dx: Int, dy: Int, dz: Int, id: Int -> val lx = st.x + dx - c.cx * 16; val lz = st.z + dz - c.cz * 16; if (lx in 0..15 && lz in 0..15 && y + dy in 1 until Chunk.H - 1) c.setRaw(lx, y + dy, lz, id) }
        val wall = when (p.kind) { WorldKind.EMBER -> B.OBSIDIAN; WorldKind.CLOCKWORK -> B.BRASS; WorldKind.AXIOM -> B.MARBLE; WorldKind.ICE -> B.ICE; else -> B.POLISHED_STONE }
        when (st.type) {
            Planet.OBELISK -> { for (dz in -4..4) for (dx in -4..4) { val d = dx * dx + dz * dz; if (d > 18) continue; for (dy in 1..7) put(dx, dy, dz, B.AIR); put(dx, 0, dz, if (d > 10) wall else if ((dx + dz) and 1 == 0) B.OBSIDIAN else B.MARBLE) }
                put(0, 1, 0, B.OBELISK); for ((ax, az) in D4) { put(ax * 4, 1, az * 4, wall); put(ax * 4, 2, az * 4, B.AETHER_LAMP) } }
            Planet.HEART -> if (p.stones) { for (dz in -9..9) for (dx in -9..9) { val d = sqrt((dx * dx + dz * dz).toFloat()); if (d > 9.3f) continue; for (dy in 1..12) put(dx, dy, dz, B.AIR); put(dx, 0, dz, if (d > 8f) wall else if (d.toInt() % 2 == 0) B.OBSIDIAN else wall)
                    // ribs of a great broken dome
                    if (d > 8f) { val a = kotlin.math.atan2(dz.toFloat(), dx.toFloat()); if (abs(kotlin.math.sin(a * 4)) < 0.34f) for (dy in 1..9) { val inn = (dy * dy) / 14; val k = (d - inn) / d; put((dx * k).toInt(), dy, (dz * k).toInt(), wall) } } }
                put(0, 1, 0, B.HEART); for ((ax, az) in listOf(1 to 1, -1 to 1, 1 to -1, -1 to -1)) { put(ax * 4, 1, az * 4, wall); put(ax * 4, 2, az * 4, B.AETHER_LAMP) } }
        }
    }

    /** What else is out there, forever: broken walls with something left behind, one chance in every wide cell. */
    class Ruin(val x: Int, val z: Int, val type: Int)
    fun ruin(gx: Int, gz: Int): Ruin? {
        if (p.kind == WorldKind.ORBIT) return null
        if (Noise.hash(gx, gz, 41, s) > 0.62f) return null
        val x = gx * RC + 16 + Noise.hashInt(gx, gz, 42, s) % (RC - 32); val z = gz * RC + 16 + Noise.hashInt(gx, gz, 43, s) % (RC - 32)
        if (x.toLong() * x + z.toLong() * z < 40 * 40 || p.sites.any { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < (it.r + 12) * (it.r + 12) }) return null
        if (gen.grottos.hill(x, z, 7f)) return null; if (gen.seas.any && gen.seas.drowns(x, z, 14f)) return null; if (p.kind != WorldKind.ISLES && height(x, z) <= sea + 1) return null; if (p.kind == WorldKind.ISLES && height(x, z) < 20) return null
        return Ruin(x, z, Noise.hashInt(gx, gz, 44, s) % 3)
    }
    fun ruinChest(x: Int, y: Int, z: Int): Boolean = ruin(Math.floorDiv(x, RC), Math.floorDiv(z, RC))?.let { it.x == x && it.z == z && y == height(x, z) + 1 } == true
    private fun ruins(c: Chunk) {
        val x0 = c.cx * 16; val z0 = c.cz * 16
        for (gz in Math.floorDiv(z0 - 6, RC)..Math.floorDiv(z0 + 21, RC)) for (gx in Math.floorDiv(x0 - 6, RC)..Math.floorDiv(x0 + 21, RC)) { val q = ruin(gx, gz) ?: continue
            if (q.x + 5 < x0 || q.x - 5 > x0 + 15 || q.z + 5 < z0 || q.z - 5 > z0 + 15) continue
            val y = height(q.x, q.z); val w = when (p.kind) { WorldKind.CLOCKWORK -> B.BRASS; WorldKind.AXIOM -> B.OBSIDIAN; else -> B.CRACKED_BRICK }
            fun put(dx: Int, yy: Int, dz: Int, id: Int) { val lx = q.x + dx - x0; val lz = q.z + dz - z0; if (lx in 0..15 && lz in 0..15) c.setRaw(lx, yy, lz, id) }
            for (dz in -4..4) for (dx in -4..4) { for (dy in 1..5) put(dx, y + dy, dz, B.AIR); put(dx, y, dz, if (max(abs(dx), abs(dz)) <= 3) B.STONE_BRICK else B.CRACKED_BRICK); for (dy in 1..3) put(dx, y - dy, dz, B.STONE)
                if (max(abs(dx), abs(dz)) == 4) { val t = Noise.hashInt(q.x + dx, q.z + dz, 45, s) % 5; if (!(dx == 0 || dz == 0)) for (dy in 1..t) put(dx, y + dy, dz, if (dy == 2) w else B.STONE_BRICK) } }
            put(0, y + 1, 0, B.CHEST); put(3, y + 1, 3, B.URN); put(-3, y + 1, 3, if (q.type == 0) B.TABLET else B.URN); put(-3, y + 1, -3, B.AETHER_LAMP) }
    }

    companion object { const val RC = 104; private val CR = listOf(46 to 13f, 118 to 34f); private val D4 = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1) }
}
