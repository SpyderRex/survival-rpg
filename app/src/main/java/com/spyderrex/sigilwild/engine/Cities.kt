package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Draws the places that matter on other worlds: cities, each on its own plan and in its own people's way of building, and as far
 * along as its people are; and the odder things, engines and nests and lighthouses, as they stand now.
 */
internal class Cities(private val c: Chunk, private val p: Planet, private val st: Planet.Site, private val y: Int) {
    private val x0 = c.cx * 16; private val z0 = c.cz * 16
    private fun put(dx: Int, yy: Int, dz: Int, id: Int) { val lx = st.x + dx - x0; val lz = st.z + dz - z0; if (lx in 0..15 && lz in 0..15 && yy in 1 until Chunk.H - 1) c.setRaw(lx, yy, lz, id) }
    private inline fun columns(r: Int, f: (Int, Int) -> Unit) { for (lz in 0..15) for (lx in 0..15) { val dx = x0 + lx - st.x; val dz = z0 + lz - st.z; if (abs(dx) <= r && abs(dz) <= r) f(dx, dz) } }
    private fun touches(cx: Int, cz: Int, r: Int): Boolean { val ax = st.x + cx - x0; val az = st.z + cz - z0; return ax + r >= 0 && ax - r <= 15 && az + r >= 0 && az - r <= 15 }
    private val done get() = p.mask and (1 shl st.k) != 0

    fun draw() {
        val pl = st.plan
        when (st.type) {
            Planet.CITY -> if (pl != null) city(pl, p.era); Planet.HAMLET -> if (pl != null) city(pl, min(p.era, 4).let { if (p.era >= 5) 4 else it })
            Planet.ENGINE -> engine(); Planet.HEART -> if (p.goal == Goal.SKY) chimney() else if (p.goal == Goal.GARDEN) worldTree(); Planet.GROVE -> grove(); Planet.NEST -> nest(); Planet.LAIR -> lair(); Planet.KEY -> key(); Planet.VAULTS -> vault()
            Planet.LIGHT -> light(); Planet.FALLEN -> fallen(); Planet.LOST -> lost(); Planet.FORT -> fort(); Planet.TABLE -> table()
        }
    }

    // ------------------------------------------------------------------ a city
    private val soc = p.soc
    private lateinit var a: Arch
    private fun city(pl: CityPlan, era: Int) {
        a = pl.soc.arch; val r = pl.rad(era); val liquid = if (p.kind == WorldKind.ICE) B.ICE else B.WATER; val road = if (era == 0) B.DIRT.let { if (p.kind == WorldKind.DUST) B.SAND else it } else a.road
        columns(r + 3) { dx, dz ->
            if (pl.out(dx, dz) <= r + 2.5f) {
                val up = pl.lift(dx, dz, era); val w = pl.wall(dx, dz, era)
                for (q in 1..up) put(dx, y + q, dz, if (q == up) a.floor else a.wall)
                if (w != 0) { val hi = 3 + min(3, era / 2); if (w == 2) { val e = abs(dx) == 2 && abs(dz) > 2 || abs(dz) == 2 && abs(dx) > 2; for (q in 1..hi + 2) put(dx, y + up + q, dz, if (e || q > 4) a.trim else B.AIR); if (e) put(dx, y + up + hi + 3, dz, a.lamp); put(dx, y + up, dz, road) }
                    else { val t = if (w == 3) hi + 3 else hi; for (q in 1..t) put(dx, y + up + q, dz, if (q == t) a.trim else a.wall); if (w == 3) put(dx, y + up + t + 1, dz, a.lamp) else if ((dx + dz) and 1 == 0) put(dx, y + up + t + 1, dz, a.trim) } }
                else if (pl.water(dx, dz, era)) { put(dx, y, dz, liquid); put(dx, y - 1, dz, B.WATER); put(dx, y - 2, dz, a.floor); put(dx, y + 1, dz, B.AIR) }
                else if (pl.road(dx, dz, era)) { put(dx, y + up, dz, road); for (q in 1..3) put(dx, y + up + q, dz, B.AIR)
                    // lamps along the way, once they've learned to make them
                    if (era >= 1 && Noise.hashInt(dx, dz, 9, pl.seed) % 41 == 0 && !(dx == 0 && dz == 0) && pl.lots.none { abs(it.x - dx) <= it.half + 1 && abs(it.z - dz) <= it.half + 1 }) { put(dx, y + up + 1, dz, B.FENCE); if (era >= 3) put(dx, y + up + 2, dz, B.FENCE); put(dx, y + up + (if (era >= 3) 3 else 2), dz, a.lamp) } }
            }
        }
        for (l in pl.lots) if (l.from <= era && touches(l.x, l.z, l.half + 2)) lot(l, y + pl.lift(l.x, l.z, era), era, r)
        if (pl.plot == Plot.CLUSTERS) for (q in 0..5) { val b = q * 1.047f + 0.4f; val ox = (kotlin.math.cos(b) * 29f).toInt(); val oz = (kotlin.math.sin(b) * 29f).toInt(); if (pl.rad(era) > 26 && touches(ox, oz, 1)) { put(ox, y + 1, oz, B.CAMPFIRE) } }
    }

    private fun inside(dx: Int, dz: Int, h: Int, shape: Int) = when (shape) { 0 -> abs(dx) <= h && abs(dz) <= h; 1 -> dx * dx + dz * dz <= h * h + h * 0.7f; else -> abs(dx) <= h && abs(dz) <= h && abs(dx) + abs(dz) <= h + (h + 1) / 2 }
    private fun edge(dx: Int, dz: Int, h: Int, shape: Int) = inside(dx, dz, h, shape) && (!inside(dx + 1, dz, h, shape) || !inside(dx - 1, dz, h, shape) || !inside(dx, dz + 1, h, shape) || !inside(dx, dz - 1, h, shape))

    /** [n] floors of house, with a door toward the street, and whatever its people put on top. */
    private fun house(l: Lot, by: Int, h: Int, n: Int, shape: Int, top: Int, wall: Int, tallRoom: Int = 3, furnish: Boolean = true, open: Boolean = false) {
        val storey = tallRoom + 1
        for (dz in -h..h) for (dx in -h..h) { if (!inside(dx, dz, h, shape)) continue; val e = edge(dx, dz, h, shape); val x = l.x + dx; val z = l.z + dz; put(x, by, z, a.floor)
            val out = dx * l.fx + dz * l.fz; val side = if (l.fx != 0) dz else dx; val door = e && out > 0 && abs(side) <= (if (open) h - 1 else if (h >= 4) 1 else 0)
            for (q in 1..n * storey) { val lev = (q - 1) % storey; val f = (q - 1) / storey; val slab = lev == storey - 1
                put(x, by + q, z, if (slab) (if (e) a.trim else a.floor) else if (!e) B.AIR else if (door && f == 0 && lev < 2) B.AIR else if (door && f == 0 && lev == 2 && side == 0) a.lamp
                    else if (lev == 1 && (dx + dz + l.k) % 2 == 0 && !(abs(dx) == h && abs(dz) == h)) a.glass else if (abs(dx) == h && abs(dz) == h || lev == 0 && n > 1) a.trim else wall) } }
        // a way up, a bed, and something to sit on
        val bx = -l.fx; val bz = -l.fz; val sx = l.fz; val sz = -l.fx; val k = h - 1 - (if (shape == 1) (if (h > 2) 1 else 0) else 0)
        if (furnish && h >= 2) { for (f in 0 until n) { val fy = by + 1 + f * storey; put(l.x + bx * k, fy, l.z + bz * k, B.BED); if (h >= 3) { put(l.x + sx * k, fy, l.z + sz * k, if (f == 0) (if (l.k % 11 == 0) B.CHEST else B.BENCH) else B.BOOKSHELF); put(l.x - sx * k, fy, l.z - sz * k, a.lamp); if (f < n - 1) for (q in 0 until storey) put(l.x + bx * (k - 1) + sx, fy + q, l.z + bz * (k - 1) + sz, B.LADDER) } } }
        else if (n > 1) for (f in 0 until n - 1) for (q in 0 until storey) put(l.x + bx * (h - 1), by + 1 + f * storey + q, l.z + bz * (h - 1), B.LADDER)
        roof(l.x, by + n * storey, l.z, h, shape, top, l)
    }
    private fun roof(x: Int, ry: Int, z: Int, h: Int, shape: Int, top: Int, l: Lot) {
        when (top) {
            0 -> for (dz in -h..h) for (dx in -h..h) if (edge(dx, dz, h, shape) && (dx + dz) and 1 == 0) put(x + dx, ry + 1, z + dz, a.trim)
            1 -> for (q in 0..h) for (dz in -h..h) for (dx in -h..h) if (inside(dx, dz, h - q, shape)) put(x + dx, ry + 1 + q, z + dz, a.roof)
            2 -> { val rr = h + 0.4f; for (q in 1..h + 1) for (dz in -h..h) for (dx in -h..h) { val d = sqrt((dx * dx + dz * dz + q * q * 1.0f)); if (inside(dx, dz, h, shape) && d <= rr + 0.6f && d > rr - 0.7f) put(x + dx, ry + q, z + dz, a.roof) }; put(x, ry + h + 1, z, a.trim) }
            3 -> { var w = h; var q = 1; while (w >= 0) { for (dz in -w..w) for (dx in -w..w) if (inside(dx, dz, w, shape)) { put(x + dx, ry + q, z + dz, a.roof); put(x + dx, ry + q + 1, z + dz, a.roof) }; q += 2; w-- }; put(x, ry + q, z, a.lamp) }
            4 -> { val ax = l.fx != 0; for (q in 0..h) for (v in -h..h) for (w in intArrayOf(-h + q, h - q)) { if (ax) put(x + v, ry + 1 + q, z + w, a.roof) else put(x + w, ry + 1 + q, z + v, a.roof) }; for (q in 0 until h) for (w in -h + q + 1..h - q - 1) for (v in intArrayOf(-h, h)) if (ax) put(x + v, ry + 1 + q, z + w, a.wall) else put(x + w, ry + 1 + q, z + v, a.wall) }
            5 -> { val w = h + 1; for (dz in -w..w) for (dx in -w..w) { if (inside(dx, dz, w, 1)) put(x + dx, ry + 1, z + dz, a.roof); if (inside(dx, dz, w - 1, 1)) put(x + dx, ry + 2, z + dz, a.roof); if (w > 2 && inside(dx, dz, w - 2, 1)) put(x + dx, ry + 3, z + dz, a.roof) } }
            else -> { for (dz in -h..h) for (dx in -h..h) if (inside(dx, dz, h, shape)) { if (edge(dx, dz, h, shape)) put(x + dx, ry + 1, z + dz, B.FENCE) else { put(x + dx, ry, z + dz, B.GRASS); val q = Noise.hashInt(x + dx, z + dz, 4, p.seed) % 6; if (q < 3) put(x + dx, ry + 1, z + dz, if (q == 0) B.FROND else if (q == 1) B.FLOWER_RED else B.TALL_GRASS) } }; put(x, ry + 1, z, a.lamp) }
        }
    }
    private fun lot(l: Lot, by: Int, era: Int, r: Int) {
        val h = l.half; val near = 1f - sqrt((l.x * l.x + l.z * l.z).toFloat()) / 46f
        if (era == 0) { if (l.job == Use.HALL) fire(l, by) else hut(l, by); return }
        when (l.job) {
            Use.HALL -> hall(l, by, era)
            Use.MARKET -> market(l, by)
            Use.TEMPLE -> temple(l, by, era)
            Use.FORGE -> { house(l, by, h, 1, 0, 0, a.trim, open = true, furnish = false); val bx = l.x - l.fx * (h - 1); val bz = l.z - l.fz * (h - 1); put(bx, by + 1, bz, B.SMELTER); put(bx + l.fz, by + 1, bz - l.fx, B.FURNACE); put(bx - l.fz, by + 1, bz + l.fx, B.CRACKED_BRICK); for (q in 5..7 + era / 2) put(bx, by + q, bz, a.trim); put(bx, by + 8 + era / 2, bz, B.EMBER_VENT) }
            Use.TOWER -> tower(l.x, by, l.z, 5 + era * 2 + l.k % 3)
            Use.GARDEN -> garden(l, by)
            Use.FIELD -> field(l, by)
            Use.LENS -> if (era < 3) stones(l, by) else { house(l, by, min(h, 3), 1 + era / 4, 1, 2, a.wall); val ty = by + (1 + era / 4) * 4 + min(h, 3) + 2; put(l.x, ty, l.z, if (era >= 5) a.lamp else a.trim); put(l.x - l.fx, by + 1, l.z - l.fz, B.TELESCOPE) }
            Use.STATUE -> { for (dz in -1..1) for (dx in -1..1) { put(l.x + dx, by, l.z + dz, a.trim); put(l.x + dx, by + 1, l.z + dz, a.floor) }; for (q in 2..5) put(l.x, by + q, l.z, a.trim); put(l.x + l.fz, by + 4, l.z - l.fx, a.trim); put(l.x - l.fz, by + 5, l.z + l.fx, a.trim); put(l.x, by + 6, l.z, a.wall); put(l.x - l.fz, by + 6, l.z + l.fx, a.lamp) }
            Use.INN -> { house(l, by, h, min(2, 1 + era / 3), a.shape, a.top, a.wall); for (s in intArrayOf(-1, 1)) { val ox = l.x + l.fx * (h + 1) + l.fz * s * 2; val oz = l.z + l.fz * (h + 1) - l.fx * s * 2; put(ox, by + 1, oz, B.BENCH) } }
            else -> { val big = if (l.bold) h else h; val n = when (era) { 1, 2 -> 1; 3 -> if (l.bold) 2 else 1; 4 -> if (near > 0.45f) 2 + a.tall else 1 + a.tall.coerceAtMost(1); 5 -> 1 + a.tall + (near * 3f).toInt() + (if (l.bold) 1 else 0); else -> 2 + a.tall + (near * 4.5f).toInt() + (if (l.bold) 1 else 0) }
                house(l, by, if (era == 1) min(big, 2) else big, n.coerceIn(1, 6), a.shape, if (era >= 5 && l.k % 4 == 0) 6 else if (era == 1 && a.top == 0) 4 else a.top, if (era <= 1 && a.wall != B.STEM) soft() else a.wall) }
        }
    }
    /** What they'd use before they learned to use what they use. */
    private fun soft() = when (p.kind) { WorldKind.DUST -> B.CLAY; WorldKind.EMBER -> B.BRICK; WorldKind.ICE -> B.SNOW; WorldKind.CRYSTAL -> B.SANDSTONE; WorldKind.FUNGAL -> B.STEM; WorldKind.CLOCKWORK, WorldKind.AXIOM -> B.CRACKED_BRICK; WorldKind.WATCHER -> B.THATCH; else -> B.PALE_PLANKS }
    private fun hut(l: Lot, by: Int) { val h = 2; val m = if (p.kind == WorldKind.ICE) B.SNOW else if (p.kind == WorldKind.DUST || p.kind == WorldKind.EMBER) B.CLAY else B.THATCH
        for (q in 0..3) { val w = if (q < 2) h else h - q + 1; for (dz in -w..w) for (dx in -w..w) { if (dx * dx + dz * dz > w * w + 1) continue; val e = q == 3 || dx * dx + dz * dz > (w - 1) * (w - 1) + 0.5f; val door = q < 2 && dx * l.fx + dz * l.fz == h && (if (l.fx != 0) dz else dx) == 0; put(l.x + dx, by + 1 + q, l.z + dz, if (e && !door) m else B.AIR) } }; put(l.x - l.fx, by + 1, l.z - l.fz, B.BED); if (l.k % 3 == 0) put(l.x + l.fz * 3, by + 1, l.z - l.fx * 3, B.LOOSE_STONES) }
    private fun fire(l: Lot, by: Int) { for (dz in -4..4) for (dx in -4..4) { val d = dx * dx + dz * dz; if (d <= 18) { put(l.x + dx, by, l.z + dz, B.DIRT); put(l.x + dx, by + 1, l.z + dz, B.AIR) } }; put(l.x, by + 1, l.z, B.CAMPFIRE); for (q in 0 until 7) { val b = q * 0.897f; val x = l.x + (kotlin.math.cos(b) * 3.7f).toInt(); val z = l.z + (kotlin.math.sin(b) * 3.7f).toInt(); val t = 1 + (q * 5 + l.x) % 3; for (v in 1..t) put(x, by + v, z, B.LOG); if (t == 3) put(x, by + 4, z, B.LANTERN) } }
    private fun hall(l: Lot, by: Int, era: Int) {
        val h = l.half; val shape = if (a.shape == 1) 1 else 0
        if (era <= 2) { house(l, by, h, 1, shape, if (a.top == 0) 1 else a.top, a.wall, 4); return }
        if (era <= 4) { house(l, by, h, 2, shape, a.top, a.wall, 4); if (shape == 0) for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1)) { for (q in 1..12 + era) put(l.x + sx * h, by + q, l.z + sz * h, a.trim); put(l.x + sx * h, by + 13 + era, l.z + sz * h, a.lamp) }; return }
        // the tallest thing for a hundred miles, and they'd like you to notice
        val hi = era * 2
        when ((soc?.rule ?: 0) % 4) {
            1 -> { house(l, by, h, 2, 1, 2, a.wall, 4); val q = by + 10 + h; for (v in 0..hi) for (dz in -1..1) for (dx in -1..1) if (abs(dx) + abs(dz) <= 1) put(l.x + dx, q + v, l.z + dz, if (v % 3 == 2) a.lamp else a.glass); put(l.x, q + hi + 1, l.z, a.trim); put(l.x, q + hi + 2, l.z, a.lamp)
                for (k in 0 until 8) { val b = k * 0.7854f; val x = l.x + Math.round(kotlin.math.cos(b) * (h + 1)); val z = l.z + Math.round(kotlin.math.sin(b) * (h + 1)); for (v in 1..8) put(x, by + v, z, if (v < 3 && (x - l.x) * l.fx + (z - l.z) * l.fz > h) B.AIR else a.trim) }; return }
            2 -> { house(l, by, h, 2, 0, 0, a.wall, 4); for (s in intArrayOf(-1, 1)) { val x = l.x + (if (l.fx == 0) s * (h - 1) else 0); val z = l.z + (if (l.fx == 0) 0 else s * (h - 1)); val t = 12 + hi + (if (s > 0) 5 else 0); for (v in 11..by - by + t + 4) for (dz in -1..1) for (dx in -1..1) put(x + dx, by + v, z + dz, if (dx == 0 && dz == 0) a.lamp else if (v % 4 == 0) a.trim else if (dx == 0 || dz == 0) a.glass else a.wall); for (v in 0..4) put(x, by + t + 5 + v, z, if (v == 4) a.lamp else a.trim) }
                for (v in -h + 1 until h) { val x = l.x + (if (l.fx == 0) v else 0); val z = l.z + (if (l.fx == 0) 0 else v); for (w in -1..1) put(x + (if (l.fx == 0) 0 else w), by + 17, z + (if (l.fx == 0) w else 0), if (w == 0) a.floor else a.trim) }; return }
            3 -> { house(l, by, h, 1, shape, 0, a.wall, 4); for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1)) for (v in 1..10 + hi) { val q = h - (v * v * (h - 1)) / ((10 + hi) * (10 + hi)); put(l.x + sx * q, by + v, l.z + sz * q, a.trim); put(l.x + sx * q, by + v, l.z + sz * (q - 1), a.trim) }
                val cy = by + 13 + hi; for (dy in -2..2) for (dz in -2..2) for (dx in -2..2) if (abs(dx) + abs(dy) + abs(dz) <= 3) put(l.x + dx, cy + dy, l.z + dz, if (abs(dx) + abs(dy) + abs(dz) == 3) a.glass else a.lamp); for (v in 6..8 + era) { put(l.x, by + v, l.z, a.glass) }; return }
        }
        house(l, by, h, 2, shape, 0, a.wall, 4); var w = h - 1; var q = by + 11; val tiers = if (era >= 6) 4 else 3
        for (t in 0 until tiers) { val hi = 6 - t; for (v in 0 until hi) for (dz in -w..w) for (dx in -w..w) if (inside(dx, dz, w, shape)) { val e = edge(dx, dz, w, shape); put(l.x + dx, q + v, l.z + dz, if (!e) (if (v == 0) a.floor else B.AIR) else if (v == 0 || v == hi - 1) a.trim else if ((dx + dz + v) % 3 == 0) a.wall else a.glass) }; q += hi; if (w > 1) w-- }
        for (v in 0..3) put(l.x, q + v, l.z, a.trim); put(l.x, q + 4, l.z, a.lamp); for (s in intArrayOf(-1, 1)) { put(l.x + s, q + 2, l.z, a.lamp); put(l.x, q + 2, l.z + s, a.lamp) }
    }
    private fun market(l: Lot, by: Int) { val h = l.half; for (dz in -h..h) for (dx in -h..h) put(l.x + dx, by, l.z + dz, a.road)
        for (sx in intArrayOf(-1, 1)) for (sz in intArrayOf(-1, 1)) { val ox = l.x + sx * (h - 1); val oz = l.z + sz * (h - 1); val cloth = intArrayOf(a.roof, B.BRICK, B.PALE_PLANKS, a.trim)[(sx + 1) + (sz + 1) / 2]; for (dz in -1..1) for (dx in -1..1) { put(ox + dx, by + 4, oz + dz, cloth); if (dx != 0 && dz != 0) for (q in 1..3) put(ox + dx, by + q, oz + dz, B.FENCE) }; put(ox, by + 1, oz, B.COUNTER) }; put(l.x, by + 1, l.z, a.trim); put(l.x, by + 2, l.z, a.lamp) }
    private fun temple(l: Lot, by: Int, era: Int) { val h = l.half; for (dz in -h..h) for (dx in -h..h) if (inside(dx, dz, h, 1)) put(l.x + dx, by, l.z + dz, a.floor)
        for (q in 0 until 8) { val b = q * 0.7854f; val x = l.x + Math.round(kotlin.math.cos(b) * h); val z = l.z + Math.round(kotlin.math.sin(b) * h); for (v in 1..4 + era / 2) put(x, by + v, z, a.trim) }
        val ry = by + 5 + era / 2; for (dz in -h..h) for (dx in -h..h) if (edge(dx, dz, h, 1)) put(l.x + dx, ry, l.z + dz, a.wall); if (era >= 4) for (q in 1..h) for (dz in -h..h) for (dx in -h..h) { val d = sqrt((dx * dx + dz * dz + q * q).toFloat()); if (d <= h + 0.5f && d > h - 0.7f) put(l.x + dx, ry + q, l.z + dz, a.glass) }
        put(l.x, by + 1, l.z, a.trim); put(l.x, by + 2, l.z, a.trim); put(l.x, by + 3, l.z, a.lamp) }
    private fun tower(x: Int, by: Int, z: Int, t: Int) { for (q in 1..t) for (dz in -1..1) for (dx in -1..1) put(x + dx, by + q, z + dz, if (dx == 0 && dz == 0) (if (q < 3) B.AIR else a.wall) else if (dz == 1 && dx == 0 && q <= 2) B.AIR else if (q % 4 == 3 && (dx == 0 || dz == 0)) a.glass else a.wall); for (dz in -2..2) for (dx in -2..2) { put(x + dx, by + t + 1, z + dz, a.trim); if (max(abs(dx), abs(dz)) == 2 && (dx + dz) and 1 == 0) put(x + dx, by + t + 2, z + dz, a.trim) }; put(x, by + t + 2, z, a.lamp) }
    private fun garden(l: Lot, by: Int) { val h = l.half; val g = if (p.kind == WorldKind.FUNGAL) B.MYCEL else B.GRASS; val leaf = if (p.kind == WorldKind.OCEAN || p.kind == WorldKind.ISLES) B.BLOSSOM_LEAVES else B.VIOLET_LEAVES
        for (dz in -h..h) for (dx in -h..h) { if (!inside(dx, dz, h, 1)) continue; val x = l.x + dx; val z = l.z + dz; val d = dx * dx + dz * dz; put(x, by, z, if (d <= 1) B.WATER else if (dx == 0 || dz == 0) a.road else g); if (d <= 1) put(x, by - 1, z, a.floor); val q = Noise.hashInt(x, z, 6, p.seed) % 7; put(x, by + 1, z, if (d <= 1 || dx == 0 || dz == 0 || q > 4) B.AIR else intArrayOf(B.FLOWER_RED, B.MOONBLOOM, B.FROND, B.BULB, B.TALL_GRASS)[q]) }
        val tx = l.x + h - 1 - l.k % 2; val tz = l.z + h - 2; for (q in 1..4) put(tx, by + q, tz, B.PALE_LOG); for (dy in 3..6) for (dz in -2..2) for (dx in -2..2) if (dx * dx + dz * dz + (dy - 5) * (dy - 5) * 2 <= 5 && !(dx == 0 && dz == 0 && dy <= 4)) put(tx + dx, by + dy, tz + dz, leaf); put(l.x - h + 1, by + 1, l.z, B.BENCH) }
    private fun field(l: Lot, by: Int) { val h = l.half; val crop = when (p.kind) { WorldKind.FUNGAL -> B.MUSHROOM; WorldKind.CRYSTAL, WorldKind.DUST -> B.BULB; WorldKind.EMBER, WorldKind.WATCHER -> B.PODS; else -> B.CROPS }
        for (dz in -h..h) for (dx in -h..h) { val row = (if (l.fx != 0) dz else dx) and 1 == 0; put(l.x + dx, by, l.z + dz, if (dx == 0 && dz == 0) B.WATER else B.FARMLAND); put(l.x + dx, by + 1, l.z + dz, if (row && !(dx == 0 && dz == 0)) crop else B.AIR) } }
    private fun stones(l: Lot, by: Int) { for (q in 0 until 9) { val b = q * 0.698f; val x = l.x + (kotlin.math.cos(b) * 3.4f).toInt(); val z = l.z + (kotlin.math.sin(b) * 3.4f).toInt(); for (v in 1..2 + q % 3) put(x, by + v, z, a.trim); if (q % 3 == 0) put(x, by + 5, z, a.trim) }; put(l.x, by + 1, l.z, a.lamp) }

    // ------------------------------------------------------------------ the odder places
    private val hard = when (p.kind) { WorldKind.EMBER -> B.OBSIDIAN; WorldKind.CLOCKWORK -> B.BRASS; WorldKind.AXIOM -> B.MARBLE; WorldKind.ICE -> B.STONE_BRICK; else -> B.POLISHED_STONE }
    private fun disc(r: Int, tall: Int, f: (Int, Int, Int) -> Int) = columns(r) { dx, dz -> val d = dx * dx + dz * dz; if (d <= r * r + 1) { for (q in 1..tall) put(dx, y + q, dz, B.AIR); put(dx, y, dz, f(dx, dz, d)) } }
    private fun bar(x: Int, z: Int, from: Int, to: Int, id: Int) { for (q in from..to) put(x, y + q, z, id) }

    private fun engine() {
        disc(8, 10) { dx, dz, d -> if (d > 45) B.HULL else if ((dx + dz) and 1 == 0) B.STONE_BRICK else hard }; put(0, y + 1, 0, B.STATION)
        // the engine itself: a drum of plates, two pipes and a great wheel
        for (dz in -7..-3) for (dx in -3..3) for (q in 1..6) { val e = abs(dx) == 3 || dz == -7 || dz == -3 || q == 6; if (e) put(dx, y + q, dz, if (q == 3) B.BRASS else if (abs(dx) == 3 && dz == -5 && q < 6) B.GEAR else B.HULL) }
        for (dy in -2..2) for (dx in -2..2) if (dx * dx + dy * dy <= 5) put(dx, y + 4 + dy, -2, if (dx == 0 && dy == 0) (if (done) B.AETHER_LAMP else B.GEAR) else if (dx == 0 || dy == 0) B.GEAR else B.BRASS)
        for (s in intArrayOf(-1, 1)) { bar(s * 2, -5, 7, 11, B.HULL); put(s * 2, y + 12, -5, if (done) B.AETHER_LAMP else B.CRACKED_BRICK); bar(s * 6, 0, 1, 3, B.HULL); put(s * 6, y + 4, 0, if (done) B.AETHER_LAMP else B.CRACKED_BRICK) }
    }
    private fun chimney() {
        disc(12, 24) { dx, dz, d -> if (d > 110) B.HULL else if (d.toInt() % 5 < 2) hard else B.STONE_BRICK }; put(0, y + 1, 0, B.HEART); val on = p.phase >= 9
        for (q in 0 until 8) { val b = q * 0.7854f; for (v in 1..18) { val rr = 8.5f - v * 0.3f; put((kotlin.math.cos(b) * rr).toInt(), y + v, (kotlin.math.sin(b) * rr).toInt(), if (v % 6 == 0) B.BRASS else B.HULL) } }
        for (v in intArrayOf(6, 12, 18)) { val rr = 8.5f - v * 0.3f; for (q in 0 until 40) { val b = q * 0.157f; put((kotlin.math.cos(b) * rr).toInt(), y + v, (kotlin.math.sin(b) * rr).toInt(), if (q % 5 == 0 && on) B.AETHER_LAMP else B.HULL) } }
    }
    private val sap get() = p.kind != WorldKind.FUNGAL
    private fun grove() {
        disc(8, 12) { _, _, d -> if (d > 46) hard else if (done) (if (p.kind == WorldKind.FUNGAL) B.MYCEL else B.GRASS) else B.DIRT }; put(0, y + 1, 0, B.PEDESTAL)
        for (q in 0 until 5) { val b = q * 1.2566f + st.k; val x = (kotlin.math.cos(b) * 5.6f).toInt(); val z = (kotlin.math.sin(b) * 5.6f).toInt(); val t = 4 + (q * 3 + st.k) % 4; bar(x, z, 1, t, if (sap) B.PALE_LOG else B.STEM); put(x + 1, y + t - 1, z, if (sap) B.PALE_LOG else B.STEM); put(x, y + t - 2, z - 1, if (sap) B.PALE_LOG else B.STEM)
            if (done) for (dy in -1..3) for (dz in -2..2) for (dx in -2..2) if (dx * dx + dz * dz + (dy - 1) * (dy - 1) * 2 <= 6 && !(dx == 0 && dz == 0 && dy <= 0)) put(x + dx, y + t + dy, z + dz, if (q % 2 == 0) B.BLOSSOM_LEAVES else B.VIOLET_LEAVES) }
        columns(7) { dx, dz -> val d = dx * dx + dz * dz; if (d in 2..44 && done) { val q = Noise.hashInt(st.x + dx, st.z + dz, 7, p.seed) % 9; if (q < 5 && c.get(st.x + dx - x0, y + 1, st.z + dz - z0) == B.AIR) put(dx, y + 1, dz, intArrayOf(B.FLOWER_RED, B.MOONBLOOM, B.FROND, B.BULB, B.TALL_GRASS)[q]) } }
    }
    private fun worldTree() {
        val on = p.phase >= 9; val log = if (sap) B.PALE_LOG else B.STEM; disc(12, 30) { _, _, d -> if (d > 120) hard else if (on) B.GRASS else B.DIRT }
        val t = if (on) 19 else 5; for (q in 1..t) { val rr = if (q < 3) 4.6f else if (q < 6) 3.8f else 3.1f; columns(5) { dx, dz -> val d = sqrt((dx * dx + dz * dz).toFloat()); if (d <= rr && (d > rr - 1.4f || q > 6) && !(q <= 3 && dz > 0 && abs(dx) <= 1)) put(dx, y + q, dz, log) } }
        for (q in 0 until 6) { val b = q * 1.047f; for (v in 4..9) put((kotlin.math.cos(b) * v).toInt(), y + 1, (kotlin.math.sin(b) * v).toInt(), log) }; put(0, y + 1, 0, B.HEART); put(0, y + 1, 7, B.AIR); put(0, y + 1, 5, B.AIR); put(0, y + 1, 6, B.AIR)
        if (on) columns(13) { dx, dz -> for (dy in 0..9) { val d = dx * dx + dz * dz + (dy - 3) * (dy - 3) * 3; if (d <= 150 && d > 70 && (dx + dz + dy) % 7 != 0) put(dx, y + t - 3 + dy, dz, if ((dx * 7 + dz * 3 + dy) % 5 == 0) B.BLOSSOM_LEAVES else if ((dx + dy) % 9 == 0) B.CAP_BLUE else B.LEAVES) } }
    }
    private fun nest() { disc(9, 7) { _, _, d -> if (done) B.ASH else if (d.toInt() % 3 == 0) B.MUD else B.FLESH }
        for (q in 0 until 5) { val b = q * 1.2566f + st.k * 0.7f; val x = (kotlin.math.cos(b) * 6.2f).toInt(); val z = (kotlin.math.sin(b) * 6.2f).toInt(); val t = if (done) 1 else 3 + (q + st.k) % 3; for (v in 1..t) { val w = if (v == t) 0 else 1; for (dz in -w..w) for (dx in -w..w) if (abs(dx) + abs(dz) <= 1 + (if (v < 2) 1 else 0)) put(x + dx, y + v, z + dz, if (done) B.CRACKED_BRICK else if (v == t) B.EYE else B.FLESH) } }
        if (!done) { put(0, y + 1, 0, B.BULB); for ((x, z) in listOf(2 to 1, -1 to 2, 1 to -2)) put(x, y + 1, z, B.SPIKES) } }
    private fun lair() { disc(14, 14) { _, _, d -> if (d < 30) B.ASH else B.MUD }
        for (q in -3..3) for (s in intArrayOf(-1, 1)) for (v in 1..9) { val out = 8.5f - (v * v) / 13f; put(q * 3, y + v, (s * out).toInt(), B.MARBLE) }; for (q in -11..11) put(q, y + 9, 0, B.MARBLE); for ((x, z) in listOf(3 to 2, -4 to 3, 5 to -3, -2 to -4)) { put(x, y + 1, z, B.MARBLE); put(x + 1, y + 1, z, B.MARBLE) }; put(-12, y + 1, 0, B.CHEST) }
    private fun key() { put(0, y + 1, 0, B.ALTAR); columns(3) { dx, dz -> if (!(dx == 0 && dz == 0)) for (q in 1..4) put(dx, y + q, dz, B.AIR); if (abs(dx) <= 1 && abs(dz) <= 1) put(dx, y, dz, B.CRACKED_BRICK) }; for ((x, z, t) in listOf(Triple(3, 1, 2), Triple(-2, 2, 1), Triple(0, -3, 3))) bar(x, z, 1, t, B.MOSSY) }
    private fun vault() { val on = p.phase >= 9; disc(12, 10) { _, _, d -> if (d > 90) B.OBSIDIAN else if (d.toInt() % 4 == 0) B.OBSIDIAN else B.POLISHED_STONE }; put(0, y + 1, 0, B.ALTAR)
        columns(12) { dx, dz -> val d = sqrt((dx * dx + dz * dz).toFloat()); if (d in 9.6f..11.4f && abs(dx) > 1 && abs(dz) > 1) for (q in 1..5) put(dx, y + q, dz, if (q == 5) B.POLISHED_STONE else B.OBSIDIAN) }
        for ((k, q) in listOf(1 to 1, -1 to 1, -1 to -1, 1 to -1).withIndex()) { bar(q.first * 5, q.second * 5, 1, 5, B.OBSIDIAN); put(q.first * 5, y + 6, q.second * 5, if (p.mask and (1 shl k) != 0) B.AETHER_LAMP else B.CRACKED_BRICK); if (on) put(q.first * 3, y + 1, q.second * 3, B.CHEST) } }
    private fun light() { disc(6, 18) { _, _, d -> if (d > 26) hard else B.STONE_BRICK }; put(0, y + 1, 0, B.PEDESTAL)
        for (q in 1..14) { val w = if (q < 5) 2 else 1; for (dz in -w..w) for (dx in -w..w) if (dx * dx + dz * dz <= w * w + 1) put(dx, y + q, dz - 4, if (q % 5 == 0) hard else B.STONE_BRICK) }; for (q in 1..15) put(0, y + q, -2 - (if (q < 5) -1 else 0), if (q < 5) B.LADDER else B.LADDER)
        for (dz in -2..2) for (dx in -2..2) put(dx, y + 15, dz - 4, hard); for (dz in -1..1) for (dx in -1..1) for (q in 16..18) put(dx, y + q, dz - 4, if (q == 18) hard else if (dx != 0 && dz != 0) B.BRASS else if (done) B.AETHER_LAMP else B.AIR); put(0, y + 16, -4, if (done) B.AETHER_LAMP else B.COAL_ORE) }
    private fun fallen() { val up = p.phase >= 9; disc(14, 12) { _, _, d -> if (d < 80) B.ASH else B.GRAVEL }; if (up) { put(0, y + 1, 0, B.CAMPFIRE); return }
        for (i in -11..11) { val r = 3.4f - abs(i) * 0.13f - (if (i > 7) (i - 7) * 0.5f else 0f); for (dy in -3..4) for (dz in -4..4) { val d = sqrt((dy * dy + dz * dz).toFloat()); if (d <= r && d > r - 1.1f && !(i % 5 == 0 && dy > 1) && !(abs(i) < 3 && dz > 0 && dy < 2)) put(i, y + 2 + dy + (i + 11) / 9, dz - 5, if (i % 4 == 0) B.BRASS else if (dy == 0 && i % 3 == 1) B.SKYGLASS else B.HULL) } }
        for (s in intArrayOf(-1, 1)) for (i in 0..4) put(-9 - i / 2, y + 2 + i, -5 + s * (2 + i), B.HULL); put(0, y + 1, 0, B.POD); put(3, y + 1, 1, B.HULL); put(-4, y + 1, 2, B.BRASS); put(5, y + 1, 3, B.CHEST) }
    private fun lost() { columns(5) { dx, dz -> for (q in 1..4) put(dx, y + q, dz, B.AIR) }; put(0, y + 1, 0, B.CAMPFIRE); for (q in 0..2) { put(-3, y + 1 + (if (q == 2) 1 else 0), q - 1, B.THATCH); put(-2, y + 2, q - 1, B.THATCH) }; put(-2, y + 1, 0, B.BED); put(2, y + 1, 2, B.HULL); put(2, y + 1, -2, B.LOOSE_STONES) }
    private fun fort() {
        a = soc?.arch ?: return; val mine = p.forts and (1 shl st.k) != 0; disc(14, 14) { dx, dz, _ -> if (max(abs(dx), abs(dz)) > 9) a.floor else B.GRAVEL }
        columns(10) { dx, dz -> val m = max(abs(dx), abs(dz)); if (m == 10) { val gate = abs(dx) <= 1 || abs(dz) <= 1; val post = abs(dx) == 10 && abs(dz) == 10; for (q in 1..(if (post) 8 else 5)) if (!(gate && q <= 4)) put(dx, y + q, dz, if (q == 5 || post) a.trim else a.wall); if (post) put(dx, y + 9, dz, if (mine) B.AETHER_LAMP else B.EMBER_VENT) else if (!gate && (dx + dz) and 1 == 0) put(dx, y + 6, dz, a.trim) } }
        // the keep, the flag, and somewhere to sleep
        for (q in 1..9) for (dz in -2..2) for (dx in -2..2) { val e = max(abs(dx), abs(dz)) == 2; if (e) put(dx - 4, y + q, dz - 4, if (dz == 2 && dx == 0 && q <= 2) B.AIR else if (q % 4 == 3 && (dx == 0 || dz == 0)) a.glass else a.wall) else put(dx - 4, y + q, dz - 4, if (q == 5 || q == 9) a.floor else B.AIR) }
        bar(-4, -4, 10, 14, B.FENCE); for (dx in 1..3) for (q in 12..14) put(-4 + dx, y + q, -4, if (mine) B.SKYGLASS else B.BRICK)
        for (k in 0..2) { put(6, y + 1, -6 + k * 3, B.BED); put(7, y + 1, -6 + k * 3, B.LANTERN); for (dz in -1..1) for (dx in 5..8) put(dx, y + 4, -6 + k * 3 + dz, a.roof); put(5, y + 1, -7 + k * 3, B.FENCE); put(5, y + 2, -7 + k * 3, B.FENCE); put(5, y + 3, -7 + k * 3, B.FENCE) }
        put(6, y + 1, 5, if (mine) B.CHEST else B.BENCH); put(-6, y + 1, 5, a.trim); put(-6, y + 2, 5, a.lamp)
    }
    private fun table() { disc(7, 6) { _, _, d -> if (d > 36) hard else B.GRAVEL }; for (dx in -3..3) if (dx != 0) put(dx, y + 1, 0, B.PLANKS); put(0, y + 1, 0, B.COUNTER); for (dx in -3..3 step 2) for (s in intArrayOf(-1, 1)) put(dx, y + 1, s * 2, B.THATCH); for (s in intArrayOf(-1, 1)) { bar(s * 5, 0, 1, 4, B.FENCE); put(s * 5, y + 5, 0, if (p.phase >= 9) B.AETHER_LAMP else B.LANTERN); for (q in 3..4) put(s * 5, y + q, 1, if (s > 0) B.BRICK else B.SKYGLASS) } }
}
