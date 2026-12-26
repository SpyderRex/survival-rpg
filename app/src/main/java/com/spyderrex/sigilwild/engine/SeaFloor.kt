package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The bottom of the sea, and everything that grows, stands or has sunk there. Every world's is made of its own things. */
class SeaFloor(private val gen: WorldGen, private val p: Planet?) {
    private val s = gen.seed + 601
    private val kind = p?.kind ?: WorldKind.HOME

    /** What a world's sea bed is made of. */
    private class Stuff(val sand: Int, val slope: Int, val ooze: Int, val rock: Int, val reef: IntArray, val glow: Int, val stalk: Int, val cap: Int)
    private val m: Stuff = when (kind) {
        WorldKind.CRYSTAL -> Stuff(B.SAND, B.SANDSTONE, B.SAND, B.STONE, intArrayOf(B.CRYSTAL, B.BLUE_CORAL, B.MARBLE), B.GLOW_CORAL, B.CRYSTAL, B.CRYSTAL)
        WorldKind.FUNGAL -> Stuff(B.MUD, B.MUD, B.OOZE, B.STONE, intArrayOf(B.CAP_RED, B.CAP_BLUE, B.SPONGE), B.GLOW_CORAL, B.STEM, B.CAP_BLUE)
        WorldKind.ICE -> Stuff(B.GRAVEL, B.STONE, B.CLAY, B.STONE, intArrayOf(B.ICE, B.BLUE_CORAL, B.CRYSTAL), B.GLOW_CORAL, B.ICE, B.CRYSTAL)
        WorldKind.WATCHER -> Stuff(B.FLESH, B.FLESH, B.FLESH, B.STONE, intArrayOf(B.FLESH, B.FIRE_CORAL, B.EYE), B.GLOW_CORAL, B.FLESH, B.EYE)
        WorldKind.CLOCKWORK -> Stuff(B.STONE_BRICK, B.BRASS, B.HULL, B.STONE, intArrayOf(B.BRASS, B.GEAR, B.FIRE_CORAL), B.AETHER_LAMP, B.BRASS, B.GEAR)
        WorldKind.AXIOM -> Stuff(B.MARBLE, B.OBSIDIAN, B.MARBLE, B.STONE, intArrayOf(B.MARBLE, B.OBSIDIAN, B.BLUE_CORAL), B.GLOW_CORAL, B.OBSIDIAN, B.MARBLE)
        WorldKind.EMBER -> Stuff(B.ASH, B.BASALT, B.OBSIDIAN, B.STONE, intArrayOf(B.OBSIDIAN, B.FIRE_CORAL, B.BASALT), B.GLOW_CORAL, B.BASALT, B.EMBER_VENT)
        else -> Stuff(B.SAND, B.STONE, B.OOZE, B.STONE, intArrayOf(B.BRAIN_CORAL, B.FIRE_CORAL, B.BLUE_CORAL, B.CORAL), B.GLOW_CORAL, B.SPONGE, B.SPONGE)
    }

    private fun near(x: Int, z: Int): Basin? = gen.seas.at(x, z)
    /** The floor under the drowned city is level, so that its doors open. */
    private fun level(x: Int, z: Int, b: Basin?, f: Int): Int {
        val c = b?.let { gen.seas.specials(it).firstOrNull { q -> q.type == SeaSpot.CITY } } ?: return f; val dx = x - c.x; val dz = z - c.z; val d = sqrt((dx * dx + dz * dz).toFloat()); if (d > 50f) return f
        val want = c.y - c.layer * Under.STEP; if (d <= 36f) return want; val k = ((d - 36f) / 14f).let { it * it * (3 - 2 * it) }; return floor(want + (f - want) * k + 0.5f).toInt()
    }

    /** One chunk of the deeper water: walls where the sea's walls are, and the floor where it's near enough to have one. */
    fun fill(c: Chunk, k: Int) {
        val x0 = c.cx * 16 - Under.ox(k); val z0 = c.cz * 16 - Under.oz(k); val up = k * Under.STEP
        for (z in 0 until 16) for (x in 0 until 16) {
            val wx = x0 + x; val wz = z0 + z; val wl = gen.waterLevel(wx, wz)
            val f = if (wl < 0) Chunk.H - 1 else level(wx, wz, near(wx, wz), gen.bed(wx, wz)) + up
            for (y in 0 until Chunk.H) c.setRaw(x, y, z, if (y > f) B.WATER else if (y == 0) B.BEDROCK else if (f - y < 3) m.slope else m.rock)
        }
        for (z in 0 until 16) for (x in 0 until 16) for (y in 2 until 90) { if (c.get(x, y, z) != B.STONE) continue; val r = Noise.hash(x0 + x, y + k * 97, z0 + z, s + 71)
            if (r < 0.016f) { val o = if (r < 0.003f) B.AETHER_ORE else if (r < 0.007f) (if (p == null) B.IRON_ORE else B.STAR_ORE) else if (r < 0.012f) B.IRON_ORE else B.COAL_ORE; c.setRaw(x, y, z, o); if (x < 15 && c.get(x + 1, y, z) == B.STONE) c.setRaw(x + 1, y, z, o); if (c.get(x, y + 1, z) == B.STONE) c.setRaw(x, y + 1, z, o) } }
        dress(c, k)
    }

    /** What covers the floor and grows on it. */
    fun dress(c: Chunk, k: Int) {
        val x0 = c.cx * 16 - Under.ox(k); val z0 = c.cz * 16 - Under.oz(k); val up = k * Under.STEP
        // is any of this near the sea at all?
        val b = near(x0 + 8, z0 + 8) ?: near(x0, z0) ?: near(x0 + 15, z0 + 15) ?: near(x0 + 15, z0) ?: near(x0, z0 + 15) ?: return
        val f = IntArray(256); val d = IntArray(256); var wet = false
        for (z in 0 until 16) for (x in 0 until 16) { val i = z * 16 + x; val wx = x0 + x; val wz = z0 + z; val wl = gen.waterLevel(wx, wz); d[i] = -1; f[i] = -1
            if (wl < 0 || b.kind == Basin.WIDE && b.level - gen.bed(wx, wz) < 3) continue; if (b.kind != Basin.WIDE && b.inside(wx, wz) <= 0f) continue
            val h = level(wx, wz, if (k > 0) b else null, gen.bed(wx, wz)) + up; if (h < 1 || h > (if (k == 0) 90 else 93)) continue; f[i] = h; d[i] = wl + up - h; wet = true }
        if (!wet) return
        val top = if (k == 0) -1 else 93
        for (z in 0 until 16) for (x in 0 until 16) { val i = z * 16 + x; val h = f[i]; if (h < 1) continue; val dp = d[i]; val wx = x0 + x; val wz = z0 + z
            val e = max(max(if (x < 15 && f[i + 1] > 0) abs(f[i + 1] - h) else 0, if (x > 0 && f[i - 1] > 0) abs(f[i - 1] - h) else 0), max(if (z < 15 && f[i + 16] > 0) abs(f[i + 16] - h) else 0, if (z > 0 && f[i - 16] > 0) abs(f[i - 16] - h) else 0))
            val patch = Noise.perlin(wx / 9f, wz / 9f, s + 1); val r = Noise.hash(wx, 21, wz, s)
            // ---- the ground
            val ground = if (e >= 3) m.rock.let { if (r < 0.14f && dp > 20) m.reef[0].let { q -> if (B.solid[q] && r < 0.05f) q else B.STONE } else it } else if (dp < 26) (if (patch > 0.32f) B.GRAVEL.takeIf { kind == WorldKind.HOME || kind == WorldKind.OCEAN } ?: m.sand else m.sand) else if (dp < 62) (if (patch > 0.1f) m.slope else m.sand) else if (dp < 150) (if (patch > 0.42f) B.GRAVEL.takeIf { kind == WorldKind.HOME || kind == WorldKind.OCEAN } ?: m.slope else m.ooze) else (if (patch > 0.2f) B.BASALT else m.ooze)
            c.setRaw(x, h, z, ground); if (h > 2) c.setRaw(x, h - 1, z, if (e >= 3) m.rock else if (dp < 26) m.sand else m.slope)
            if (dp < 3 || e >= 4) continue
            val lim = if (k == 0) (h + dp - 1) else top; fun put(y: Int, id: Int) { if (y in 1 until Chunk.H && y <= lim && c.get(x, y, z) == B.WATER) c.setRaw(x, y, z, id) }
            // ---- what grows
            val wood = Noise.fbm(wx / 46f, wz / 46f, 2, s + 2); val reef = Noise.fbm(wx / 52f, wz / 52f, 2, s + 3); val q = Noise.hash(wx, 22, wz, s); val thick = if (patch > 0f) 0.3f else 0.06f
            if (dp < 32) {
                if (wood > 0.1f && dp > 5) { if (q < 0.06f + (wood - 0.1f) * 0.26f) { val t = min(dp - 1, 4 + (Noise.hash(wx, 23, wz, s) * 24f).toInt()); for (v in 1 until t) put(h + v, B.KELP); put(h + t, B.KELP_TOP) } else if (q > 0.93f) put(h + 1, B.SEAGRASS) }
                else if (reef > 0.06f) { if (q < 0.1f) put(h + 1, B.SEA_FAN) else if (q < 0.17f) put(h + 1, B.ANEMONE) else if (q < 0.24f) put(h + 1, m.reef[(r * 97).toInt() % m.reef.size]) else if (q < 0.27f) { put(h + 1, m.reef[(r * 53).toInt() % m.reef.size]); put(h + 2, m.reef[(r * 53).toInt() % m.reef.size]); put(h + 3, B.SEA_FAN) } else if (q < 0.33f) put(h + 1, B.SEAGRASS) }
                else if (q < thick) put(h + 1, B.SEAGRASS) else if (q > 0.985f) put(h + 1, B.SEA_FAN)
            } else if (dp < 66) { if (q < 0.035f) put(h + 1, B.SEA_FAN) else if (q < 0.06f) put(h + 1, B.SEA_LILY) else if (q < 0.075f) { put(h + 1, m.stalk); put(h + 2, m.stalk) } else if (q < 0.082f) put(h + 1, B.GLOWWEED) }
            else if (dp < 150) { if (q < 0.022f) put(h + 1, B.SEA_LILY) else if (q < 0.05f + max(0f, reef) * 0.35f) put(h + 1, B.GLOWWEED) else if (q > 0.978f) put(h + 1, B.NODULES) else if (q > 0.972f) put(h + 1, B.ANEMONE) }
            else { if (q < 0.045f + max(0f, reef) * 0.3f) put(h + 1, B.GLOWWEED) else if (q < 0.07f) put(h + 1, B.TUBEWORM) else if (q > 0.965f) put(h + 1, B.NODULES) else if (q > 0.958f) { val t = 2 + (r * 5).toInt(); for (v in 1..t) put(h + v, B.OBSIDIAN) } }
        }
        heads(c, k, b, x0, z0, up)
        for (q in gen.seas.spots(x0 + 8, z0 + 8, 52)) if (q.layer == k && abs(q.x - x0 - 8) < 56 && abs(q.z - z0 - 8) < 56) place(c, q, x0, z0)
    }

    // ------------------------------------------------------------------ bigger things, one to a cell, that join up across chunks
    private fun heads(c: Chunk, k: Int, b: Basin, x0: Int, z0: Int, up: Int) {
        val cell = 11; val mg = 6
        for (gz in Math.floorDiv(z0 - mg, cell)..Math.floorDiv(z0 + 15 + mg, cell)) for (gx in Math.floorDiv(x0 - mg, cell)..Math.floorDiv(x0 + 15 + mg, cell)) {
            val r = Noise.hash(gx, gz, 31, s); if (r > 0.62f) continue
            val x = gx * cell + Noise.hashInt(gx, gz, 32, s) % cell; val z = gz * cell + Noise.hashInt(gx, gz, 33, s) % cell; if (b.kind != Basin.WIDE && b.inside(x, z) < 12f) continue
            val wl = gen.waterLevel(x, z); if (wl < 0) continue; val h = level(x, z, if (k > 0) b else null, gen.bed(x, z)) + up; if (h < 3 || h > 78 && k > 0) continue; val dp = wl + up - h; if (dp < 5) continue; if (k > 0 && b.kind != Basin.LAKE && gen.seas.specials(b).any { it.type == SeaSpot.CITY && (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < 44 * 44 }) continue
            val n = Noise.hashInt(gx, gz, 34, s); val reef = Noise.fbm(x / 52f, z / 52f, 2, s + 3); val lim = if (k == 0) h + dp - 1 else 92
            fun put(dx: Int, y: Int, dz: Int, id: Int) { val lx = x + dx - x0; val lz = z + dz - z0; if (lx in 0..15 && lz in 0..15 && y in 1..lim && B.wet[c.get(lx, y, lz)]) c.setRaw(lx, y, lz, id) }
            fun ball(cy: Int, rad: Float, flat: Float, id: Int) { val v = rad.toInt() + 1; for (dy in -v..v) for (dz in -v..v) for (dx in -v..v) if (dx * dx + dz * dz + dy * dy * flat <= rad * rad) put(dx, cy + dy, dz, id) }
            val a = m.reef[n % m.reef.size]; val a2 = m.reef[(n / 5 + 1) % m.reef.size]
            if (dp < 34) {
                if (reef > -0.02f || r < 0.1f) when (n / 7 % 6) {
                    0 -> ball(h + 1, 1.6f + n % 3 * 0.8f, 1.2f, a)                                                                                                          // a head as round as a loaf
                    1 -> { val t = 2 + n % 4; for (v in 1..t) put(0, h + v, 0, a); val w = 2 + n % 3; for (dz in -w..w) for (dx in -w..w) if (dx * dx + dz * dz <= w * w + 1) put(dx, h + t + 1, dz, a2) }        // a table
                    2 -> for (q in 0..5) { val u = q * 1.047f + n; val t = 2 + (n + q * 3) % 5; for (v in 1..t) put((cos(u) * v * 0.55f).toInt(), h + v, (sin(u) * v * 0.55f).toInt(), a); put((cos(u) * t * 0.55f).toInt(), h + t + 1, (sin(u) * t * 0.55f).toInt(), B.SEA_FAN) }      // antlers
                    3 -> { val t = 3 + n % 4; for (v in 1..t) for ((dx, dz) in D8) put(dx, h + v, dz, B.SPONGE.takeIf { kind == WorldKind.HOME || kind == WorldKind.OCEAN } ?: m.stalk); put(0, h + 1, 0, B.ANEMONE) }           // a barrel with somebody living in it
                    4 -> { ball(h + 1, 2.2f, 1f, m.rock); put(0, h + 4, 0, a); for ((dx, dz) in D8) if ((dx + dz * 2 + n) % 3 == 0) put(dx * 2, h + 3, dz * 2, B.SEA_FAN) }
                    else -> { val t = 3 + n % 3; for (v in 1..t) { put(0, h + v, 0, a); if (v % 2 == 0) { put(1, h + v, 0, a2); put(-1, h + v, 0, a2); put(0, h + v, 1, a2); put(0, h + v, -1, a2) } } }
                } else if (r < 0.2f) ball(h, 1.6f + n % 3 * 0.6f, 1f, m.rock)
            } else if (dp < 66) { if (r < 0.3f) when (n % 3) { 0 -> ball(h, 2f + n % 4 * 0.7f, 0.8f, m.rock); 1 -> { val t = 4 + n % 6; for (v in 1..t) for ((dx, dz) in D8) put(dx, h + v, dz, m.stalk) }; else -> { val t = 5 + n % 7; for (v in 1..t) { put(0, h + v, 0, m.rock); if (v < t / 2) { put(1, h + v, 0, m.rock); put(0, h + v, 1, m.rock) } } } } }
            else if (dp < 150) { if (r < 0.14f + max(0f, reef) * 0.8f) when (n % 4) {
                    0 -> { val t = 4 + n % 7; for (v in 1..t) put(0, h + v, 0, m.stalk); ball(h + t + 1, 1.7f + n % 2, 1.6f, m.cap); put(0, h + t, 0, m.glow); for ((dx, dz) in D8) if (dx * dz == 0) put(dx, h + t - 1, dz, m.glow) }        // lantern trees
                    1 -> { val t = 5 + n % 6; for (v in 1..t) { put(0, h + v, 0, m.glow); if (v > 2 && v % 2 == 1) { val (dx, dz) = D8[(n + v) % 8]; put(dx, h + v, dz, m.glow); put(dx * 2, h + v + 1, dz * 2, m.glow) } } }
                    2 -> ball(h, 2.6f + n % 3, 1f, m.rock); else -> { val t = 7 + n % 9; for (v in 0..t) { val w = (2.6f * (1f - v / t.toFloat())).toInt(); for (dz in -w..w) for (dx in -w..w) if (dx * dx + dz * dz <= w * w + 1) put(dx, h + v, dz, m.rock) } } } }
            else if (r < 0.34f) when (n % 4) { 0 -> { val t = 6 + n % 12; for (v in 0..t) { val w = (3.2f * (1f - v / t.toFloat())).toInt(); for (dz in -w..w) for (dx in -w..w) if (dx * dx + dz * dz <= w * w + 1) put(dx, h + v, dz, B.OBSIDIAN) }; put(0, h + t + 1, 0, m.glow) }
                    1 -> for (q in 0..4) { val u = q * 1.256f + n; val t = 2 + (n + q) % 5; for (v in 0..t) put((cos(u) * (1 + v * 0.7f)).toInt(), h + v, (sin(u) * (1 + v * 0.7f)).toInt(), B.CRYSTAL) }; 2 -> ball(h + 1, 2f + n % 2, 1f, m.glow); else -> { val t = 5 + n % 5; for (v in 1..t) put(0, h + v, 0, m.stalk); ball(h + t + 2, 2.4f, 1.3f, m.cap); put(0, h + t + 2, 0, m.glow) } }
        }
    }

    // ------------------------------------------------------------------ places
    private fun place(c: Chunk, q: SeaSpot, x0: Int, z0: Int) {
        val y = q.y; val n = q.k; val turn = n % 4
        fun raw(dx: Int, dy: Int, dz: Int, id: Int) { val lx = q.x + dx - x0; val lz = q.z + dz - z0; if (lx in 0..15 && lz in 0..15 && y + dy in 1..(if (q.layer == 0) min(94, y + q.deep - 1) else 94)) c.setRaw(lx, y + dy, lz, id) }
        /** Turned to face whichever way it came to rest. */
        fun put(a: Int, dy: Int, b: Int, id: Int) = when (turn) { 0 -> raw(a, dy, b, id); 1 -> raw(-b, dy, a, id); 2 -> raw(-a, dy, -b, id); else -> raw(b, dy, -a, id) }
        fun h(a: Int, b: Int, w: Int) = Noise.hash(q.x + a, q.z + b, w, s + 5)
        when (q.type) {
            SeaSpot.WRECK -> { val L = 9 + n % 4; val old = n / 4 % 3 != 0; val plank = if (kind == WorldKind.HOME || kind == WorldKind.OCEAN) B.PLANKS else if (kind == WorldKind.CLOCKWORK) B.BRASS else B.HULL; val rib = if (plank == B.HULL || plank == B.BRASS) B.HULL else B.TIMBER
                for (a in -L..L) { val w = (3.6f * (1f - (a * a) / (L * L * 1.15f))).coerceAtLeast(0f); val lift = if (a > L - 4) a - L + 4 else 0
                    for (b in -4..4) { val e = abs(b) - w; if (e > 0.6f) continue; val gone = h(a, b, 1) < 0.2f; if (!gone) put(a, 1 + lift, b, if (old && plank == B.PLANKS && h(a, b, 13) < 0.3f) B.MOSSY else plank); if (e > -0.5f) for (v in 2..4) if (h(a, b, v) > 0.16f + v * 0.05f) put(a, v + lift, b, if (a % 4 == 0) rib else plank) else if (h(a, b, v + 9) < 0.3f) put(a, v + lift, b, B.SEA_FAN) }
                    if (a % 4 == 0 && h(a, 0, 7) > 0.3f) for (b in -2..2) if (abs(b) < w) put(a, 4 + lift, b, rib) }
                for (v in 2..7 + n % 4) put(-1, v, 0, B.LOG); for (v in 0..5) put(-1 - v, 7 - v / 2, 3 + v / 2, B.LOG); put(L - 5, 2, 0, B.CHEST); put(-L + 3, 2, 1, if (n % 2 == 0) B.URN else B.CHEST); put(2, 2, -1, B.GLOWWEED); put(4, 2, 2, B.ANEMONE) }
            SeaSpot.CLAMS -> { for (k in 0 until 5 + n % 4) { val a = k * 1.1f + n; val r = 2.2f + (k % 3) * 2.1f; val dx = (cos(a) * r).toInt(); val dz = (sin(a) * r).toInt(); raw(dx, 0, dz, m.sand); raw(dx, 1, dz, if (k < 3) B.CLAM else B.SEAGRASS); raw(dx, 2, dz, B.WATER) }; raw(0, 1, 0, B.BRAIN_CORAL); raw(0, 2, 0, B.SEA_FAN) }
            SeaSpot.RUIN -> { for (dz in -6..6) for (dx in -6..6) { val r = max(abs(dx), abs(dz)); if (h(dx, dz, 1) < 0.8f) raw(dx, 0, dz, if ((dx + dz) and 1 == 0) B.SUNKEN else B.MOSSY); if (r == 6 && (dx % 3 == 0 && dz % 3 == 0)) { val t = (h(dx, dz, 2) * 7).toInt(); for (v in 1..t) raw(dx, v, dz, B.SUNKEN); if (t >= 5) raw(dx, t + 1, dz, B.SUNKEN_LIT) } }
                for (v in 1..2) for ((dx, dz) in listOf(-2 to -2, 2 to -2, -2 to 2, 2 to 2)) raw(dx, v, dz, B.SUNKEN); raw(0, 1, 0, B.CHEST); raw(1, 1, -1, B.URN); raw(-1, 1, 2, B.TABLET); raw(-3, 1, 3, B.ANEMONE); raw(3, 1, 0, B.SEA_FAN) }
            SeaSpot.FALL -> { val L = 11; for (a in -L..L) { put(a, if (abs(a) < 4) 2 else 1, 0, B.OLD_BONE); if (a in -7..5 && a % 2 == 0) { val r = 4 - abs(a + 1) / 3; for (sd in intArrayOf(-1, 1)) for (v in 0..5) { val u = v * 0.55f; put(a, 1 + (sin(u) * r * 1.25f).toInt(), sd * (1 + ((1f - cos(u)) * r * 0.6f + v * 0.35f).toInt()), B.OLD_BONE) } } }
                for (v in 0..3) for (b in -2..2) for (a in 0..4) if (b * b + (v - 1) * (v - 1) <= 6 && !(v == 2 && abs(b) == 1 && a == 3)) put(L + a, 1 + v, b, B.OLD_BONE); for (k in 0 until 14) { val a = (h(k, 1, 3) * 20).toInt() - 10; val b = (h(k, 2, 3) * 10).toInt() - 5; put(a, 1, b, if (k % 3 == 0) B.TUBEWORM else if (k % 3 == 1) B.GLOWWEED else B.ANEMONE) } }
            SeaSpot.VENTS -> { for (k in 0 until 4 + n % 3) { val a = k * 1.35f + n; val r = 1.5f + k * 1.6f; val cx = (cos(a) * r).toInt(); val cz = (sin(a) * r).toInt(); val t = 3 + (n / 3 + k * 5) % 8; for (v in 0..t) { val w = if (v < t / 3) 1 else 0; for (dz in -w..w) for (dx in -w..w) if (abs(dx) + abs(dz) <= w) raw(cx + dx, v, cz + dz, if (v == t || h(cx + dx, v, cz) < 0.2f) B.SMOKER else B.BASALT) } }
                for (k in 0 until 26) { val a = k * 0.72f; val r = 3f + (k % 7); val dx = (cos(a) * r).toInt(); val dz = (sin(a) * r).toInt(); raw(dx, 1, dz, if (k % 4 == 3) B.NODULES else B.TUBEWORM) }; for (dz in -8..8) for (dx in -8..8) if (dx * dx + dz * dz < 60 && h(dx, dz, 4) < 0.55f) raw(dx, 0, dz, if (h(dx, dz, 6) < 0.1f) B.STAR_ORE.takeIf { p != null } ?: B.AETHER_ORE else B.BASALT) }
            SeaSpot.GARDEN -> { for (k in 0 until 11) { val a = k * 2.4f + n; val r = 1.5f + k * 0.9f; val cx = (cos(a) * r).toInt(); val cz = (sin(a) * r).toInt(); val t = 3 + (n / 7 + k * 3) % 8; for (v in 1..t) raw(cx, v, cz, if (v == t) m.glow else m.stalk); if (k % 2 == 0) for ((dx, dz) in D8) raw(cx + dx, t, cz + dz, m.glow) else { raw(cx + 1, t - 1, cz, m.glow); raw(cx, t - 1, cz + 1, m.glow) } }
                for (k in 0 until 40) { val a = k * 0.9f; val r = 2f + (k % 11); raw((cos(a) * r).toInt(), 1, (sin(a) * r).toInt(), if (k % 5 == 0) B.SEA_LILY else B.GLOWWEED) }; raw(0, 1, 0, B.CLAM) }
            SeaSpot.GEODE -> { val R = 7; for (dy in -1..R + 2) for (dz in -R..R) for (dx in -R..R) { val r = sqrt((dx * dx + dz * dz + (dy - 2) * (dy - 2)).toFloat()); if (r > R + 0.4f) continue; val door = dz > 1 && abs(dx) <= 2 && dy in 1..4; if (r > R - 1.6f) { if (!door) raw(dx, dy, dz, if (h(dx, dz, dy + 9) < 0.3f) m.glow else B.OBSIDIAN) } else raw(dx, dy, dz, if (dy <= 0) B.CRYSTAL else if (r > R - 2.8f && h(dx, dz, dy + 30) < 0.4f && !door) B.CRYSTAL else B.WATER) }; raw(0, 1, -2, B.CHEST); raw(1, 1, 0, B.NODULES); raw(-2, 1, 1, B.GLOWWEED) }
            SeaSpot.LAIR -> { for (dz in -10..10) for (dx in -10..10) { val r = dx * dx + dz * dz; if (r < 105 && h(dx, dz, 1) < 0.6f) raw(dx, 0, dz, if (h(dx, dz, 2) < 0.3f) B.OLD_BONE else B.OBSIDIAN); if (r in 70..104 && h(dx, dz, 3) < 0.16f) for (v in 1..(2 + h(dx, dz, 4) * 6).toInt()) raw(dx, v, dz, B.OLD_BONE) }; raw(0, 1, 0, B.CHEST); raw(2, 1, 1, B.CHEST) }
            SeaSpot.BELL -> { for (dz in -4..4) for (dx in -4..4) { val r = dx * dx + dz * dz; if (r > 20) continue; raw(dx, 0, dz, if (r > 12) B.SUNKEN else B.MARBLE); for (v in 1..6) raw(dx, v, dz, B.WATER) }; raw(0, 1, 0, B.TIDE_BELL); for ((dx, dz) in listOf(3 to 3, -3 to 3, 3 to -3, -3 to -3)) { for (v in 1..4 + q.k) raw(dx, v, dz, B.SUNKEN); raw(dx, 5 + q.k, dz, B.SUNKEN_LIT) } }
            SeaSpot.CITY -> city(q, ::raw)
        }
    }

    /** Green towers and glass, streets of pale stone, and one great dome in the middle with a door in it. */
    private fun city(q: SeaSpot, raw: (Int, Int, Int, Int) -> Unit) {
        val R = 33; val wall = when (kind) { WorldKind.CLOCKWORK -> B.BRASS; WorldKind.AXIOM -> B.MARBLE; WorldKind.EMBER -> B.OBSIDIAN; else -> B.SUNKEN }; val lit = B.SUNKEN_LIT
        for (dz in -R..R) for (dx in -R..R) { val r = sqrt((dx * dx + dz * dz).toFloat()); if (r > R) continue; for (v in 1..24) raw(dx, v, dz, B.WATER)
            val street = abs(dx) <= 1 || abs(dz) <= 1 || abs(r - 13f) < 1.2f || abs(r - 25f) < 1f; raw(dx, 0, dz, if (street) (if ((dx + dz) % 9 == 0) lit else B.MARBLE) else if (r > R - 1.5f) wall else B.MOSSY) }
        // the dome, and its air
        for (dy in 0..10) for (dz in -10..10) for (dx in -10..10) { val r = sqrt((dx * dx + dz * dz + dy * dy).toFloat()); if (r > 10.4f) continue; if (r > 9.3f) raw(dx, dy, dz, if (dy == 0 || (abs(dx) <= 1 && abs(dz) > 3) || (abs(dz) <= 1 && abs(dx) > 3)) wall else B.PGLASS) else raw(dx, dy, dz, if (dy == 0) (if ((dx + dz) and 1 == 0) B.MARBLE else B.SUNKEN) else B.AIR) }
        for (v in 1..5) raw(0, v, 0, lit); for ((dx, dz) in listOf(4 to 4, -4 to 4, 4 to -4, -4 to -4)) { raw(dx, 1, dz, B.SUNKEN); raw(dx, 2, dz, lit) }; for (v in 1..3) for (w in -1..1) { raw(w, v, 10, wall); raw(w, v, 9, B.AIR) }; raw(0, 1, 11, B.HATCH); raw(0, 2, 11, B.WATER); raw(-1, 1, 11, wall); raw(1, 1, 11, wall)
        // and everybody else's houses
        for (k in 0 until 22) { val ring = if (k < 8) 19f else 29f; val a = if (k < 8) k * 0.785f + 0.39f else (k - 8) * 0.449f + 0.2f; val cx = (cos(a) * ring).toInt(); val cz = (sin(a) * ring).toInt(); if (abs(cx) < 4 || abs(cz) < 4) continue; val n = Noise.hashInt(k, 3, 9, q.k + s); val t = 5 + n % (if (k < 8) 15 else 9); val w = 2 + n / 7 % 2
            for (v in 1..t) { val ww = if (v > t - 2) w - 1 else w; for (dz in -ww..ww) for (dx in -ww..ww) { if (dx * dx + dz * dz > ww * ww + 1) continue; val e = abs(dx) == ww || abs(dz) == ww || dx * dx + dz * dz >= ww * ww; if (e || v == t || v == 1) raw(cx + dx, v, cz + dz, if (v % 5 == 3 && (dx == 0 || dz == 0)) lit else if (v % 5 == 2 && (dx + dz) and 1 == 0) B.PGLASS else wall) } }; raw(cx, t + 1, cz, wall); raw(cx, t + 2, cz, lit); if (n % 3 == 0) raw(cx, t + 3, cz, B.SEA_FAN) }
        for (k in 0 until 60) { val a = k * 0.61f; val r = 12f + (k * 7 % 20); val dx = (cos(a) * r).toInt(); val dz = (sin(a) * r).toInt(); if (abs(dx) <= 2 || abs(dz) <= 2) continue; if (k % 3 == 0) for (v in 1..3 + k % 5) raw(dx, v, dz, B.KELP) else raw(dx, 1, dz, if (k % 3 == 1) B.GLOWWEED else B.SEA_LILY) }
    }
    companion object { private val D8 = listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1) }
}
