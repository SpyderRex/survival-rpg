package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.Sanctum
import com.spyderrex.sigilwild.engine.World
import com.spyderrex.sigilwild.engine.WorldGen
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** What the works look like on the ground: every block, in the order it's dug or laid. The big moving things are drawn by [Rigs]. A job is x, y, z and a block; -3 for a block fells whatever's growing there. */
object Layout {
    fun dig(g: Game, d: Dig, stage: Int): List<IntArray> {
        if (d.ore.sea) return SeaWorks.rig(g, d, stage)
        val gen = g.world.gen; val gy = d.y; val dug = ArrayList<IntArray>(); val laid = ArrayList<IntArray>(); val fell = ArrayList<IntArray>()
        fun put(dx: Int, dy: Int, dz: Int, id: Int) { laid += intArrayOf(d.x + dx, gy + 1 + dy, d.z + dz, id) }
        fun h(dx: Int, dz: Int) = gen.height(d.x + dx, d.z + dz)
        fun roll(dx: Int, dz: Int) = Noise.hash(d.x + dx, d.z + dz, d.id, 991)
        /** Level ground, so many paces across. */
        fun pad(R: Int, top: (Int, Int) -> Int) { for (dz in -R..R) for (dx in -R..R) { if (dx * dx + dz * dz > R * R + 2) continue; val q = h(dx, dz); fell += intArrayOf(d.x + dx, max(q, gy) + 1, d.z + dz, -3); for (y in q downTo gy + 1) dug += intArrayOf(d.x + dx, y, d.z + dz, B.AIR); for (y in q + 1 until gy) laid += intArrayOf(d.x + dx, y, d.z + dz, B.COBBLE); laid += intArrayOf(d.x + dx, gy, d.z + dz, top(dx, dz)) } }
        fun post(dx: Int, dz: Int, tall: Int, lamp: Int) { val q = h(dx, dz); for (y in 1..tall) laid += intArrayOf(d.x + dx, q + y, d.z + dz, B.FENCE); laid += intArrayOf(d.x + dx, q + tall + 1, d.z + dz, lamp) }
        fun shed(ox: Int, oz: Int, wall: Int, roof: Int) { val b = (0..4).maxOf { x -> (0..3).maxOf { z -> h(ox + x, oz + z) } }; if ((0..4).any { x -> (0..3).any { z -> b - h(ox + x, oz + z) > 4 || gen.waterLevel(d.x + ox + x, d.z + oz + z) > 0 } }) return
            for (z in 0..3) for (x in 0..4) { fell += intArrayOf(d.x + ox + x, b + 1, d.z + oz + z, -3); for (y in h(ox + x, oz + z)..b) laid += intArrayOf(d.x + ox + x, y, d.z + oz + z, B.PLANKS); for (y in 0..2) { val e = x == 0 || x == 4 || z == 0 || z == 3; val door = x == 0 && z == 1 && y < 2; laid += intArrayOf(d.x + ox + x, b + 1 + y, d.z + oz + z, if (door) (B.DOOR) else if (!e) B.AIR else if (y == 1 && (x == 2 || z == 2 && x == 4)) B.GLASS else wall) }; laid += intArrayOf(d.x + ox + x, b + 4, d.z + oz + z, roof) }
            laid += intArrayOf(d.x + ox + 3, b + 3, d.z + oz + 1, B.LANTERN); laid += intArrayOf(d.x + ox + 3, b + 1, d.z + oz + 2, B.BENCH); laid += intArrayOf(d.x + ox + 2, b + 1, d.z + oz + 2, B.BED) }
        val lamp = if (stage >= 3) B.AETHER_LAMP else B.LANTERN; val R = d.ore.reach(stage)
        when (d.ore) {
            Ore.STONE, Ore.COAL, Ore.COPPER -> {
                val deep = intArrayOf(0, 3, 5, 8, 8)[stage]
                for (dz in -R - 1..R + 1) for (dx in -R - 1..R + 1) { val far = sqrt((dx * dx + dz * dz).toFloat()); if (far > R + 0.7f) continue; val k = min(deep, ((R - far) / 1.55f + 0.4f).toInt().coerceAtLeast(0)); val q = h(dx, dz); val top = gy - k; fell += intArrayOf(d.x + dx, q + 1, d.z + dz, -3); val w = roll(dx, dz)
                    if (k == 0) { if (w < 0.75f) laid += intArrayOf(d.x + dx, q, d.z + dz, if (w < 0.5f) B.GRAVEL else B.COBBLE); continue }
                    for (y in q downTo top + 1) dug += intArrayOf(d.x + dx, y, d.z + dz, B.AIR); if (q < top - 1) continue
                    laid += intArrayOf(d.x + dx, min(q, top), d.z + dz, when (d.ore) { Ore.COAL -> if (w < 0.42f) B.COAL_ORE else if (w < 0.7f) B.BASALT else B.STONE; Ore.COPPER -> if (w < 0.34f) B.MOSSY else if (w < 0.5f) B.IRON_ORE else if (w < 0.64f) B.CLAY else B.STONE; else -> if (w < 0.6f) B.STONE else if (w < 0.8f) B.POLISHED_STONE else B.COBBLE }) }
                val c = ((R + 2) * 0.72f).roundToInt(); for ((sx, sz) in listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1)) post(c * sx, c * sz, 2, lamp); shed(R + 3, -2, if (stage >= 3) B.BRICK else B.PLANKS, if (stage >= 3) B.ROOF_TILES else B.THATCH)
            }
            Ore.IRON -> {
                pad(9) { x, z -> if (abs(x) <= 1 && abs(z) <= 1) B.BASALT else if (abs(x) <= 2 && abs(z) <= 2) B.STONE_BRICK else if (roll(x, z) < 0.6f) B.GRAVEL else B.COBBLE }
                val tall = intArrayOf(0, 6, 8, 11, 11)[stage]; val leg = if (stage >= 3) B.HULL else B.TIMBER; for ((x, z) in listOf(-2 to -2, 2 to -2, -2 to 2, 2 to 2)) for (y in 0 until tall) put(x, y, z, if (stage >= 3 && y % 4 == 3) B.BRASS else leg)
                for (k in -2..2) for (s in listOf(-2, 2)) { put(k, tall, s, if (stage >= 3) B.BRASS else B.LOG); put(s, tall, k, if (stage >= 3) B.BRASS else B.LOG); if (tall > 7 && abs(k) < 2) { put(k, tall / 2, s, B.FENCE); put(s, tall / 2, k, B.FENCE) } }
                if (stage >= 2) { for (z in -5..-1) for (x in -8..-5) { if (x * x + z * z > 84) continue; for (y in 0..3) put(x, y, z, if (x == -8 || x == -5 || z == -5 || z == -1) (if (y == 2 && (x == -6 || z == -3)) B.GLASS else B.BRICK) else B.AIR); put(x, 4, z, B.ROOF_TILES) }; for (y in 4..8) put(-7, y, -4, B.BRICK); put(-6, 2, -2, B.LANTERN) }
                if (stage >= 3) for (z in 2..8) for (x in 2..8) { val q = 3.6f - sqrt(((x - 5) * (x - 5) + (z - 5) * (z - 5)).toFloat()); if (q > 0f && x * x + z * z < 84) for (y in 0..q.toInt()) put(x, y, z, if (roll(x, z) < 0.5f) B.GRAVEL else B.COBBLE) }
                for ((x, z) in listOf(-4 to 6, 6 to -4)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.FENCE); put(x, 2, z, lamp) }; shed(10, -2, if (stage >= 3) B.BRICK else B.PLANKS, if (stage >= 3) B.ROOF_TILES else B.THATCH)
            }
            Ore.TIMBER -> {
                pad(9) { x, z -> if (abs(x) <= 6 && abs(z) <= 3) B.PLANKS else if (roll(x, z) < 0.3f) B.DIRT else B.GRASS }; val roof = if (stage >= 2) B.ROOF_TILES else B.THATCH
                for ((x, z) in listOf(-5 to -3, 0 to -3, 5 to -3, -5 to 3, 0 to 3, 5 to 3)) for (y in 0..3) put(x, y, z, B.LOG); for (z in -3..3) for (x in -6..6) if (abs(z) < 4) { put(x, 4 + (if (abs(z) <= 1) 1 else 0), z, roof); if (abs(z) == 1) put(x, 4, z, roof) }
                for (k in 0..2) for (x in -4..4) for (y in 0..2 - k) if (stage >= 2 || y == 0) put(x, y, 5 + k, B.LOG); for (y in 0..stage.coerceAtMost(3)) for (z in -7..-5) for (x in 1..4) put(x, y, z, if (y % 2 == 0) B.PLANKS else B.TIMBER); put(-3, 3, 0, B.LANTERN); put(3, 3, 0, B.LANTERN)
                if (stage >= 2) { for (z in -1..1) for (x in 7..8) for (y in 0..2) put(x, y, z, B.BRICK); for (y in 3..7) put(8, y, -1, B.BRICK) }; if (stage >= 3) for (k in 0 until 5) { val x = -8 + k * 3; val z = -7; if (x * x + z * z > 90) continue; if (x in 0..5) continue; put(x, 0, z, B.LOG); put(x, 1, z, B.LEAVES); put(x, 2, z, B.LEAVES) }; shed(10, -2, if (stage >= 3) B.TIMBER else B.PLANKS, roof)
            }
            Ore.OIL -> {
                pad(9) { x, z -> val q = x * x + z * z; if (q <= 2) B.OBSIDIAN else if (roll(x, z) < 0.45f) B.GRAVEL else if (roll(x, z) < 0.7f) B.BASALT else B.DUST.let { B.COBBLE } }
                fun tank(cx: Int, cz: Int, tall: Int) { for (z in -1..1) for (x in -1..1) for (y in 0 until tall) put(cx + x, y, cz + z, if (y == tall / 2) B.BRASS else B.HULL); put(cx, tall, cz, B.LANTERN) }
                if (stage >= 2) tank(6, -5, 3); if (stage >= 3) { tank(-6, -5, 4); tank(-6, 5, 3) }; if (stage == 1) for ((x, z) in listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1)) for (y in 0..2) put(x, y, z, B.FENCE); for ((x, z) in listOf(0 to 8, -8 to 0)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.FENCE); put(x, 2, z, lamp) }; shed(10, -2, if (stage >= 3) B.BRICK else B.PLANKS, if (stage >= 3) B.ROOF_TILES else B.THATCH)
            }
            Ore.GAS -> {
                pad(9) { x, z -> val q = x * x + z * z; if (q <= 2) B.BRASS else if (abs(z) <= 1 && x < 0) B.POLISHED_STONE else if (roll(x, z) < 0.5f) B.GRAVEL else B.POLISHED_STONE }
                if (stage >= 2) { for (z in -2..2) for (x in -8..-6) { if (x * x + z * z > 84) continue; for (y in 0..2) put(x, y, z, if (y == 1 && z == 0) B.GLASS else B.BRICK); put(x, 3, z, B.ROOF_TILES) }; for (x in -5..-1) put(x, 0, 0, B.BRASS) }; if (stage >= 3) { for (z in 1..5) put(0, 0, z, B.BRASS); for (z in -5..-1) put(0, 0, z, B.BRASS) }
                for ((x, z) in listOf(6 to 6, 6 to -6)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.FENCE); put(x, 2, z, lamp) }; shed(10, -2, if (stage >= 3) B.BRICK else B.PLANKS, if (stage >= 3) B.ROOF_TILES else B.THATCH)
            }
            Ore.AETHER -> {
                pad(9) { x, z -> val q = x * x + z * z; if (q <= 1) B.AETHER_LAMP else if (stage >= 3 && q in 8..13) B.BRASS else if (q in 30..42) B.MARBLE else if (roll(x, z) < 0.12f && stage < 3) B.CRYSTAL else B.POLISHED_STONE }
                for (k in 0 until 6) { val a = k * 1.047f + 0.4f; val x = (cos(a) * 5f).roundToInt(); val z = (sin(a) * 5f).roundToInt(); for (y in 0..(if (stage >= 2) 1 + k % 3 else k % 2)) put(x, y, z, B.CRYSTAL) }
                if (stage >= 2) for (k in 0 until 4) { val a = k * 1.571f; val x = (cos(a) * 8f).roundToInt(); val z = (sin(a) * 8f).roundToInt(); for (y in 0..2 + stage) put(x, y, z, if (y == 2 + stage) B.AETHER_LAMP else if (stage >= 3 && y % 2 == 1) B.BRASS else B.OBSIDIAN) }; shed(10, -2, if (stage >= 3) B.MARBLE else B.PALE_PLANKS, if (stage >= 3) B.ROOF_TILES else B.CAP_BLUE)
            }
            Ore.RIVER -> {
                val wl = gy; look@ for (far in 5..17) for (k in 0 until 16) { val a = k * 0.3927f; val x = (cos(a) * far).roundToInt(); val z = (sin(a) * far).roundToInt(); val q = h(x, z); if (gen.waterLevel(d.x + x, d.z + z) > 0 || q !in wl..wl + 2) continue
                    for (o in 1..4) for (s in -1..1) { val px = (cos(a) * (far - o) - sin(a) * s).roundToInt(); val pz = (sin(a) * (far - o) + cos(a) * s).roundToInt(); if (gen.waterLevel(d.x + px, d.z + pz) > 0) { laid += intArrayOf(d.x + px, wl, d.z + pz, B.PLANKS); if (o == 4 && s != 0) laid += intArrayOf(d.x + px, wl + 1, d.z + pz, B.FENCE) } }
                    post(x, z, 2, lamp); val bx = (cos(a) * (far + 2)).roundToInt(); val bz = (sin(a) * (far + 2)).roundToInt(); if (gen.waterLevel(d.x + bx, d.z + bz) <= 0) { laid += intArrayOf(d.x + bx, h(bx, bz) + 1, d.z + bz, B.URN); laid += intArrayOf(d.x + bx + 1, h(bx + 1, bz) + 1, d.z + bz, B.CHEST.let { B.URN }) }; break@look }
            }
            else -> {}
        }
        dug.sortByDescending { it[1] }; laid.sortBy { it[1] }; return fell + dug + laid
    }
}

/** Finding a place for a dam, and working out every block of it and of the lake. */
object Damming {
    class Found(val x: Int, val z: Int, val axis: Float, val level: Int, val pool: Int, val span: Int, val jobs: List<IntArray>, val cells: Set<Long>, val ends: Int, val score: Float)
    private const val FAR = 38f
    fun again(gen: WorldGen, d: Dam) = plan(gen, d.x, d.z, d.axis, d.level, d.pool, d.span) { _, _ -> false }

    fun find(g: Game, w: World, gen: WorldGen, hx: Int, hz: Int, walls: Set<Long>, digs: List<Pair<Float, Float>>, old: List<Dam>): Found? {
        class Spot(val x: Int, val z: Int, val axis: Float, val level: Int, val span: Int, val score: Float)
        val spots = ArrayList<Spot>(); var r = 95
        while (r < 520) { val n = r / 6; for (k in 0 until n) { val a = k * 6.2832f / n; val x = hx + (cos(a) * r).roundToInt(); val z = hz + (sin(a) * r).roundToInt(); val wl = gen.waterLevel(x, z); if (wl <= 0 || gen.waterLevel(x + 2, z) <= 0 || gen.waterLevel(x, z + 2) <= 0) continue
                if (old.any { g.dist2(it.cx, it.cz, x.toFloat(), z.toFloat()) < 110f * 110f } || digs.any { g.dist2(it.first, it.second, x.toFloat(), z.toFloat()) < 66f * 66f } || spots.any { g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat()) < 14f * 14f }) continue
                var best = 99; var bv = 0f; var mid = 0f
                for (q in 0 until 8) { val v = q * 0.3927f; fun run(s: Int): Int { var l = 1; while (l < 15 && gen.waterLevel((x + cos(v) * l * s).roundToInt(), (z + sin(v) * l * s).roundToInt()) > 0) l++; return l }; val i = run(1); val j = run(-1); if (i < 15 && j < 15 && i + j - 1 < best) { best = i + j - 1; bv = v; mid = (i - j) / 2f } }
                if (best !in 5..22) continue; val cx = (x + cos(bv) * mid).roundToInt(); val cz = (z + sin(bv) * mid).roundToInt(); val l = gen.waterLevel(cx, cz); if (l <= 0 || l > 60) continue
                for (s in intArrayOf(-1, 1)) { val ax = bv + 1.5708f * s; var up = l; for (o in intArrayOf(12, 20, 28, 36)) up = max(up, gen.waterLevel((cx + cos(ax) * o).roundToInt(), (cz + sin(ax) * o).roundToInt())); spots += Spot(cx, cz, ax, l, best, (up - l) * 12f - best - r * 0.035f) } }; r += 9 }
        var best: Found? = null; var top = 0f
        for (s in spots.sortedByDescending { it.score }.take(22)) for (rise in intArrayOf(4, 3, 2)) {
            val f = plan(gen, s.x, s.z, s.axis, s.level, s.level + rise, s.span) { x, z -> walls.contains(Works.pack(x, z)) || g.roads.on(x, z) || (x - hx) * (x - hx) + (z - hz) * (z - hz) < 72 * 72 } ?: continue
            if (Sanctum.near(w.seed, s.x, s.z) != null || Dungeon.at(w.seed, s.x, s.z, gen) != null || f.cells.any { val x = (it shr 32).toInt(); val z = it.toInt(); (x and 15) == 0 && (z and 15) == 0 && (Sanctum.near(w.seed, x, z) != null || Dungeon.at(w.seed, x, z, gen) != null) }) break
            val q = f.score + f.span * 9f - sqrt(((s.x - hx) * (s.x - hx) + (s.z - hz) * (s.z - hz)).toFloat()) * 0.7f; if (q > top) { top = q; best = f } }
        return best
    }

    private fun plan(gen: WorldGen, x0: Int, z0: Int, axis: Float, level: Int, pool: Int, span: Int, no: (Int, Int) -> Boolean): Found? {
        val ux = cos(axis); val uz = sin(axis); val vx = -uz; val vz = ux; val crest = pool + 2; val cells = HashSet<Long>(); val cut = HashSet<Long>(); val q = ArrayDeque<Long>(); var lo = -span / 2f; var hi = span / 2f
        fun key(x: Int, z: Int): Long { return Works.pack(x, z) }; fun start(x: Int, z: Int) { val k = key(x, z); if (cells.add(k)) q += k }
        start((x0 + ux * 4f).roundToInt(), (z0 + uz * 4f).roundToInt()); var raised = 0; val wet = HashMap<Long, Int>(); val ground = HashMap<Long, Int>()
        fun wl(x: Int, z: Int): Int { return wet.getOrPut(key(x, z)) { gen.waterLevel(x, z) } }; fun h(x: Int, z: Int): Int { return ground.getOrPut(key(x, z)) { gen.height(x, z) } }
        while (q.isNotEmpty()) { val c = q.removeFirst(); val x = (c shr 32).toInt(); val z = c.toInt(); if (cells.size > 3400 || no(x, z)) return null; if (wl(x, z) < pool) raised++
            for (k in 0..3) { val nx = x + (if (k == 0) 1 else if (k == 1) -1 else 0); val nz = z + (if (k == 2) 1 else if (k == 3) -1 else 0); val n = key(nx, nz); if (n in cells) continue; val dx = nx - x0; val dz = nz - z0; val u = dx * ux + dz * uz; val w = wl(nx, nz); val s = if (w > 0) w else h(nx, nz); if (s >= pool) continue
                if (u < 2.7f) { val v = dx * vx + dz * vz; lo = min(lo, v); hi = max(hi, v); continue }; if (dx * dx + dz * dz > FAR * FAR) { cut += n; continue }; cells += n; q += n } }
        lo -= 3f; hi += 3f; if (hi - lo > 58f || raised < 160) return null; val river = cut.count { wl((it shr 32).toInt(), it.toInt()) > 0 }
        val jobs = ArrayList<IntArray>(); val done = HashSet<Long>(); val wall = ArrayList<IntArray>(); val water = ArrayList<IntArray>(); val trim = ArrayList<IntArray>()
        // the wall itself, five paces thick, with a way along the top and a gap for the water
        var v = lo; while (v <= hi) { var t = -2f; while (t <= 2f) { val x = (x0 + vx * v + ux * t).roundToInt(); val z = (z0 + vz * v + uz * t).roundToInt(); if (done.add(key(x, z))) { if (no(x, z)) return null
                    val dx = x - x0; val dz = z - z0; val rv = dx * vx + dz * vz; val ru = dx * ux + dz * uz; val b = h(x, z); val gap = abs(rv) < 1.6f; trim += intArrayOf(x, max(b, crest) + 1, z, -3)
                    if (b < crest) for (y in max(2, b - 1)..crest) wall += intArrayOf(x, y, z, if (y == crest) (if (abs(ru) > 1.4f) B.STONE_BRICK else B.POLISHED_STONE) else if (gap && y == pool + 1) B.AIR else if (gap && y == pool) B.WATER else if ((y - level) % 4 == 0 && !gap) B.POLISHED_STONE else B.STONE_BRICK)
                    val top = max(b, crest); if (abs(ru) > 1.55f && b <= crest) wall += intArrayOf(x, top + 1, z, if (abs(abs(rv) - 3f) < 0.6f || abs(abs(rv) % 7f - 3.5f) < 0.5f && abs(rv) > 5f) B.BRASS else B.FENCE); if (abs(ru) > 1.55f && b <= crest && abs(abs(rv) % 7f - 3.5f) < 0.5f && abs(rv) > 5f) wall += intArrayOf(x, top + 2, z, B.AETHER_LAMP); if (abs(ru) > 1.55f && abs(abs(rv) - 3f) < 0.6f && b < crest) { for (y in 2..4) wall += intArrayOf(x, crest + y, z, if (y == 4) B.AETHER_LAMP else B.STONE_BRICK) } } ; t += 0.5f }; v += 0.4f }
        // water over the spillway
        var s = -1.4f; while (s <= 1.4f) { for (t in floatArrayOf(-3f, -3.6f)) { val x = (x0 + vx * s + ux * t).roundToInt(); val z = (z0 + vz * s + uz * t).roundToInt(); if (key(x, z) !in done && wl(x, z) > 0 && done.add(key(x, z))) for (y in wl(x, z) + 1..pool) water += intArrayOf(x, y, z, B.WATER) }; s += 0.5f }
        // a bank round the edge of the lake, where the land's too low to hold it
        for (c in cut) { val x = (c shr 32).toInt(); val z = c.toInt(); if (no(x, z)) return null; val b = h(x, z); val w = wl(x, z) > 0; trim += intArrayOf(x, pool + 2, z, -3); for (y in b + 1..pool + 1) wall += intArrayOf(x, y, z, if (w) B.STONE_BRICK else if (y == pool + 1) B.GRASS else B.DIRT) }
        for (c in cells) { val x = (c shr 32).toInt(); val z = c.toInt(); if (key(x, z) in done) continue; val w = wl(x, z); trim += intArrayOf(x, pool + 1, z, -3); for (y in (if (w > 0) w + 1 else h(x, z) + 1)..pool) water += intArrayOf(x, y, z, B.WATER) }
        wall.sortBy { it[1] }; water.sortBy { it[1] }; jobs += trim; jobs += wall; jobs += water
        val score = 900f + (pool - level) * 220f + min(raised, 1400) * 0.35f - river * 26f - cut.size * 5f - (hi - lo) * 6f
        return Found(x0, z0, axis, level, pool, span, jobs, cells, (lo.toInt() + 100) * 1000 + hi.toInt() + 100, score)
    }
}
