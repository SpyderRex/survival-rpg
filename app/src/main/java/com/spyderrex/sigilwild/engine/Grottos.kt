package com.spyderrex.sigilwild.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A cave in the side of a hill, with a mouth you can walk into: a crag of rock standing out of the land, a passage in under it, and rooms
 * going down and back, each with something in it. What lives there, and what it's all for, is the business of the game (see Caves).
 */
class Grotto(val key: Long, val mx: Int, val my: Int, val mz: Int, val ang: Float, val cx: Float, val cz: Float, val R: Float, val H: Float, val kind: Int, val tier: Int, val seed: Int) {
    /** `y` is the floor itself: you stand on y + 1. */
    class Room(val x: Float, val z: Float, val y: Int, val r: Float, val h: Float, val from: Int) { val fx get() = floor(x).toInt(); val fz get() = floor(z).toInt() }
    class Way(val x0: Float, val y0: Float, val z0: Float, val x1: Float, val y1: Float, val z1: Float, val r: Float, val out: Boolean = false)
    val rooms = ArrayList<Room>(); val ways = ArrayList<Way>()
    /** Things set down in it: x, y, z and what. */
    val props = ArrayList<IntArray>(); val chests = ArrayList<IntArray>()
    /** Where somebody's shut up, if anybody is. */
    var cage: IntArray? = null
    var x0 = 0; var x1 = 0; var z0 = 0; var z1 = 0; var y0 = 0; var y1 = 0
    val last get() = rooms.last(); val hall get() = rooms[0]
    /** Which people live here, if any do (1 to 3), and anything else that has to be decided once. */
    val folk get() = 1 + Math.floorMod(seed ushr 5, 3); val odd get() = seed ushr 9 and 0xFFFF
    val name: String by lazy { Grottos.christen(this) }
    fun near(x: Float, z: Float, d: Float) = x > x0 - d && x < x1 + d && z > z0 - d && z < z1 + d
    private fun wob(x: Int, z: Int) = 1f + Noise.perlin(x / 5.3f, z / 5.3f, seed) * 0.2f
    /** Every stretch of open air in this column, as floor and ceiling pairs; and how close it is to a wall. */
    fun spans(x: Int, z: Int, grow: Float, f: (Int, Int, Float, Int) -> Unit) {
        val px = x + 0.5f; val pz = z + 0.5f; val w = wob(x, z)
        for ((i, q) in rooms.withIndex()) { val dx = px - q.x; val dz = pz - q.z; val rr = q.r * w + grow; val d2 = dx * dx + dz * dz; if (d2 >= rr * rr) continue; val k = sqrt(1f - d2 / (rr * rr)); val c = (q.y + 1 + (q.h + grow) * min(1f, k * 1.25f) + (w - 1f) * 9f * k).toInt().coerceAtMost((q.y + q.h + grow + 2.5f).toInt()); if (c - q.y >= 2) f(q.y, c, sqrt(d2) / rr, i) }
        for (q in ways) { val vx = q.x1 - q.x0; val vz = q.z1 - q.z0; val l2 = max(0.01f, vx * vx + vz * vz); val t = (((px - q.x0) * vx + (pz - q.z0) * vz) / l2).coerceIn(0f, 1f); val dx = px - q.x0 - vx * t; val dz = pz - q.z0 - vz * t; val rr = q.r * (0.5f + w * 0.5f) + grow; val d2 = dx * dx + dz * dz; if (d2 >= rr * rr) continue
            val k = sqrt(1f - d2 / (rr * rr)); val fl = floor(q.y0 + (q.y1 - q.y0) * t + 0.5f).toInt(); val c = (fl + 1 + (q.r * 1.45f + 1.4f + grow) * min(1f, k * 1.55f)).toInt(); if (c - fl >= 2) f(fl, c, sqrt(d2) / rr, if (q.out) -2 else -1) }
    }
    fun inside(x: Float, y: Float, z: Float): Boolean { if (y < y0 - 1 || y > y1 + 2 || !near(x, z, 0f)) return false; var hit = false; spans(floor(x).toInt(), floor(z).toInt(), 0.4f) { a, b, _, i -> if (i != -2 && y > a - 0.5f && y < b + 1f) hit = true }; return hit }
    /** The room you're in, or -1. */
    fun room(x: Float, y: Float, z: Float): Int { for ((i, q) in rooms.withIndex()) if (y > q.y - 1 && y < q.y + q.h + 2 && (x - q.x) * (x - q.x) + (z - q.z) * (z - q.z) < q.r * q.r * 1.1f) return i; return -1 }
}

/** Where the caves are. Everything is decided from the seed, one chance to a stretch of country, and nowhere that anybody has already built. */
class Grottos(private val gen: WorldGen) {
    companion object {
        const val CELL = 176
        const val DEN = 0; const val GLOW = 1; const val HERMIT = 2; const val FOLK = 3; const val HIDEOUT = 4; const val NEST = 5; const val PAINTED = 6; const val CRYSTAL = 7; const val SLEEPER = 8; const val WRECK = 9
        private val first = listOf(listOf("Bear", "Bramble", "Shaggy", "Old Paw", "Hollow"), listOf("Glowworm", "Lantern", "Starlit", "Dripping", "Moonmilk"), listOf("Hermit's", "Whisker", "Kettle", "Candle", "Nobody's"), listOf("Under", "Hidden", "Humming", "Deephome", "Warm"), listOf("Cutthroat", "Robbers'", "Red", "Broken Lock", "Smugglers'"), listOf("Skitter", "Webbed", "Eggshell", "Whispering", "Crawling"), listOf("Painted", "Handprint", "Ochre", "Story", "First Fire"), listOf("Singing", "Glass", "Bright", "Needle", "Chiming"), listOf("Snoring", "Goldbed", "Tiptoe", "Greedy", "Hush"), listOf("Fallen", "Wrecker's", "Lost Pilot", "Iron", "Last Signal"))
        private val second = listOf("Cave", "Hollow", "Grotto", "Cavern", "Hole", "Den", "Halls", "Deeps")
        fun christen(q: Grotto): String { val a = first[q.kind]; return a[q.odd % a.size] + " " + (if (q.kind == DEN) "Den" else if (q.kind == FOLK) "Halls" else second[q.odd / 7 % 5]) }
    }
    private object None
    private val cache = java.util.concurrent.ConcurrentHashMap<Long, Any>()
    /** The last few looked at: this is asked for every column of land there is. */
    private class Slot(val k: Long, val g: Grotto?); private val fast = arrayOfNulls<Slot>(256)
    private val busy = ThreadLocal.withInitial { false }
    /** Stretches of land (chunks) that were lived in or built on before there were caves: they stay as they were. */
    @Volatile var calm: Set<Long> = emptySet(); private set
    @Volatile var on = gen.planet?.kind.let { it != WorldKind.ORBIT && it != WorldKind.ISLES && it != WorldKind.AXIOM }
    fun keep(c: Collection<Long>) { calm = HashSet(c); cache.clear(); fast.fill(null) }

    /** Has it been worked out yet what's about here? (If it hasn't, asking takes a while.) */
    fun known(x: Int, z: Int): Boolean { if (!on) return true; val gx = Math.floorDiv(x, CELL); val gz = Math.floorDiv(z, CELL); for (dz in -1..1) for (dx in -1..1) if (!cache.containsKey(Chunk.key(gx + dx, gz + dz))) return false; return true }
    /** Forgets what can be worked out again. */
    fun lighten() { cache.clear(); fast.fill(null) }
    fun of(cx: Int, cz: Int): Grotto? {
        if (!on) return null; val k = Chunk.key(cx, cz); val i = ((cx * 31 + cz) and 255); fast[i]?.let { if (it.k == k) return it.g }
        val hit = cache[k]; if (hit != null) { val g = hit as? Grotto; fast[i] = Slot(k, g); return g }
        if (busy.get()) return null
        busy.set(true); val g = try { compute(cx, cz) } finally { busy.set(false) }
        if (cache.size > 2048) cache.clear(); val was = cache.putIfAbsent(k, g ?: None); val r = if (was != null) was as? Grotto else g; fast[i] = Slot(k, r); return r
    }
    /** How much higher the land is for having a crag on it. */
    fun bump(x: Int, z: Int): Int {
        if (!on) return 0; val g = of(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL)) ?: return 0; return rise(g.cx, g.cz, g.R, g.H, g.seed, x, z) }
    private fun rise(cx: Float, cz: Float, R: Float, H: Float, s: Int, x: Int, z: Int): Int { val dx = x + 0.5f - cx; val dz = z + 0.5f - cz; val d2 = dx * dx + dz * dz; if (d2 >= R * R) return 0; val t = min(1f, (1f - sqrt(d2) / R) * 2.4f); val n = Noise.perlin(x / 6.5f, z / 6.5f, s + 3); val k = t * t * (3 - 2 * t); val c = Noise.perlin(x / 2.9f, z / 2.9f, s + 4) * 3.4f + Noise.perlin(x / 11f, z / 11f, s + 6) * 2.4f; return floor(H * k * (0.94f + n * 0.3f) + c * min(1f, k * 2.2f) + 0.4f).toInt().coerceAtLeast(0) }
    fun near(x: Float, z: Float, cells: Int, ok: (Grotto) -> Boolean = { true }): Grotto? { if (!on || DeepFloor.isDeep(x.toInt(), z.toInt()) || Under.layer(x, z) > 0) return null; val gx = Math.floorDiv(floor(x).toInt(), CELL); val gz = Math.floorDiv(floor(z).toInt(), CELL); var best: Grotto? = null; var bd = 1e18f
        for (dz in -cells..cells) for (dx in -cells..cells) { val g = of(gx + dx, gz + dz) ?: continue; if (!ok(g)) continue; val d = (g.mx - x) * (g.mx - x) + (g.mz - z) * (g.mz - z); if (d < bd) { bd = d; best = g } }; return best }
    /** The one this spot is inside, or right in front of. */
    fun at(x: Float, y: Float, z: Float): Grotto? = near(x, z, 1) { it.inside(x, y, z) }
    fun chest(x: Int, y: Int, z: Int): Grotto? = near(x + 0.5f, z + 0.5f, 1) { g -> g.chests.any { it[0] == x && it[1] == y && it[2] == z } }
    /** On the rock itself. */
    fun crag(x: Int, z: Int): Boolean { if (!on) return false; val g = of(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL)) ?: return false; val dx = x + 0.5f - g.cx; val dz = z + 0.5f - g.cz; return dx * dx + dz * dz < g.R * g.R }
    /** Within so many paces of a crag, or of the way into one. */
    fun hill(x: Int, z: Int, by: Float): Boolean = near(x + 0.5f, z + 0.5f, 1) { g -> val dx = x + 0.5f - g.cx; val dz = z + 0.5f - g.cz; dx * dx + dz * dz < (g.R + by) * (g.R + by) || (x - g.mx) * (x - g.mx) + (z - g.mz) * (z - g.mz) < (9f + by) * (9f + by) } != null
    /** Kept clear of trees, and of anybody's house: the mouth, and a few paces in front of it. */
    fun door(x: Int, z: Int, d: Int = 9): Boolean { val g = of(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL)) ?: return false; val dx = x - g.mx; val dz = z - g.mz; return dx * dx + dz * dz < d * d }

    // ------------------------------------------------------------------ choosing a place
    private fun nat(x: Int, z: Int) = gen.plain(x, z)
    private fun dry(x: Int, z: Int) = gen.waterLevel(x, z) < 0
    private fun quiet(x: Float, z: Float, r: Float): Boolean { if (calm.isEmpty()) return true; for (gz in floor((z - r) / 16f).toInt()..floor((z + r) / 16f).toInt()) for (gx in floor((x - r) / 16f).toInt()..floor((x + r) / 16f).toInt()) if (Chunk.key(gx, gz) in calm) return false; return true }
    private fun free(x: Int, z: Int): Boolean = Sanctum.near(gen.seed, x, z) == null && (gen.planet != null || Dungeon.at(gen.seed, x, z, gen) == null) && gen.planet?.sites?.any { val r = it.r + 14; (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < r * r } != true
    private fun compute(gx: Int, gz: Int): Grotto? {
        val s = gen.seed + 9173; if (Noise.hash(gx, gz, 1, s) > 0.72f) return null; val q = java.util.Random(Noise.hashInt(gx, gz, 2, s).toLong() * 7919L + s); val R = 23f + q.nextFloat() * 6f; val m = R + 12f
        val alien = gen.planet; val found = ArrayList<FloatArray>()
        // the foot of the steepest slopes there are about here, where it's dry and nobody else's
        for (t in 0 until 64) {
            if (found.size >= 7) break; val x = gx * CELL + m + q.nextFloat() * (CELL - 2 * m); val z = gz * CELL + m + q.nextFloat() * (CELL - 2 * m); if (x * x + z * z < 95f * 95f) continue; val ix = floor(x).toInt(); val iz = floor(z).toInt()
            if (!dry(ix, iz) || !quiet(x, z, R + 6f) || !free(ix, iz)) continue; var lo = 999; var hi = 0; var ok = true
            for (k in 0 until 14) { val a = k * 0.4488f; val e = if (k % 2 == 0) 1.04f else 0.62f; val px = floor(x + cos(a) * R * e).toInt(); val pz = floor(z + sin(a) * R * e).toInt(); if (!dry(px, pz) || k % 4 == 0 && !free(px, pz)) { ok = false; break }; val h = nat(px, pz); lo = min(lo, h); hi = max(hi, h) }
            if (!ok || hi - lo > 34 || hi > 84 || gen.seas.any && gen.seas.drowns(ix, iz, R + 10f)) continue
            if (alien == null && Caches.near(gen, x, z, 1) { it.kind != Caches.VAULT && (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < (R + 8f) * (R + 8f) } != null) continue
            var bs = 0f; var best: FloatArray? = null
            for (d in 0 until 8) { val a = d * 0.7854f; val ux = cos(a); val uz = sin(a); val mx = floor(x - ux * R * 0.86f).toInt(); val mz = floor(z - uz * R * 0.86f).toInt(); val h = nat(mx, mz); if (h < Chunk.SEA + 2 && alien == null || h < 12 || h > 66 || !dry(mx, mz)) continue
                val fx = floor(mx - ux * 9).toInt(); val fz = floor(mz - uz * 9).toInt(); val up = min(16, nat(floor(x + ux * 8).toInt(), floor(z + uz * 8).toInt()) - h); val before = h - nat(fx, fz); if (before > 4 || before < -4 || up < -5 || !dry(fx, fz)) continue
                val v = 6f + up + min(3, before) * 0.5f + q.nextFloat(); if (v > bs && free(mx, mz) && quiet(mx.toFloat(), mz.toFloat(), 14f)) { bs = v; best = floatArrayOf(x, z, a, h.toFloat(), mx.toFloat(), mz.toFloat(), v) } }
            best?.let { found += it }
        }
        found.sortByDescending { it[6] }; val s2 = q.nextInt(); for (b in found.take(4)) dig(gx, gz, b, R, java.util.Random(s2.toLong()))?.let { return it }; return null
    }
    private fun dig(gx: Int, gz: Int, b: FloatArray, R: Float, q: java.util.Random): Grotto? {
        val alien = gen.planet; val cx = b[0]; val cz = b[1]; val ang = b[2]; val my = b[3].toInt(); val mx = b[4].toInt(); val mz = b[5].toInt()
        val dist = sqrt(cx * cx + cz * cz); val tier = (dist / 480f).toInt().coerceAtMost(3); val kind = if (alien != null) strange(q.nextFloat()) else plainKind(q.nextFloat(), dist, gen.biome(mx, mz)); val r0 = 6.6f + q.nextFloat() * 1.8f; val h0 = 5.4f + q.nextFloat()
        val under = nat(floor(cx).toInt(), floor(cz).toInt()); val H = max(12.5f, my - under + h0 + 7.5f).coerceAtMost(21f) + q.nextFloat() * 2f; if (under + H > Chunk.H - 8) return null
        val g = Grotto(Chunk.key(gx, gz), mx, my, mz, ang, cx, cz, R, H, kind, tier, q.nextInt()); fun top(x: Float, z: Float): Int { val ix = floor(x).toInt(); val iz = floor(z).toInt(); return nat(ix, iz) + rise(cx, cz, R, H, g.seed, ix, iz) }
        g.rooms += Grotto.Room(cx, cz, my, r0, h0, -1); val ux = cos(ang); val uz = sin(ang)
        if (top(cx, cz) < my + h0 + 5f) return null; for (k in 0 until 8) { val a = k * 0.785f; if (top(cx + cos(a) * r0 * 0.5f, cz + sin(a) * r0 * 0.5f) < my + h0 + 4f || top(cx + cos(a) * r0 * 0.9f, cz + sin(a) * r0 * 0.9f) < my + h0 * 0.7f + 3f) return null }
        val yard = nat(floor(mx - ux * 10f).toInt(), floor(mz - uz * 10f).toInt()).coerceIn(my - 4, my + 4); g.ways += Grotto.Way(mx - ux * 9.5f + 0.5f, yard.toFloat(), mz - uz * 9.5f + 0.5f, mx + 0.5f, my.toFloat(), mz + 0.5f, 3.2f, true); g.ways += Grotto.Way(mx + 0.5f, my.toFloat(), mz + 0.5f, cx, my.toFloat(), cz, 2.7f)
        // and then on, and down
        val want = when (kind) { DEN -> 1 + q.nextInt(2); HERMIT, PAINTED, SLEEPER, WRECK -> 2; GLOW, FOLK, HIDEOUT, NEST, CRYSTAL -> 2 + q.nextInt(2); else -> 2 } + (if (tier > 1 && kind != HERMIT && q.nextInt(3) == 0) 1 else 0)
        for (i in 1..want) { val big = i == want && (kind == FOLK || kind == SLEEPER || kind == GLOW || kind == CRYSTAL); val from = if (i > 2 && q.nextInt(3) == 0) i - 2 else i - 1; val p = g.rooms.getOrNull(from) ?: break; var done = false
            for (t in 0 until 60) { val r = if (big) 10.5f + q.nextFloat() * 2.5f else 6f + q.nextFloat() * 2.4f; val h = if (big) 7.5f + q.nextFloat() * 1.6f else 5f + q.nextFloat() * 1.2f; val a = ang + (q.nextFloat() - 0.5f) * (if (t < 12) 1.7f else 5.2f); val len = p.r + r + 5f + q.nextFloat() * 12f + (if (t > 20) 6f else 0f); val x = p.x + cos(a) * len; val z = p.z + sin(a) * len
                // no farther than its own stretch of country: next door may have a cave of its own
                if (x - r - 4f < gx * CELL || x + r + 4f > (gx + 1) * CELL || z - r - 4f < gz * CELL || z + r + 4f > (gz + 1) * CELL) continue
                if (g.rooms.any { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < (it.r + r + 3f).let { d -> d * d } } || (x - mx) * (x - mx) + (z - mz) * (z - mz) < (r + 13f) * (r + 13f) || !quiet(x, z, r + 4f)) continue
                var ms = top(x, z); var wet = false; for (k in 0 until 10) { val u = k * 0.6283f; val sx = x + cos(u) * (r + 1.5f); val sz = z + sin(u) * (r + 1.5f); ms = min(ms, top(sx, sz)); val wl = gen.waterLevel(floor(sx).toInt(), floor(sz).toInt()); if (wl >= 0) { wet = true; ms = min(ms, wl - 6) } }
                val y = min(p.y - 1 - q.nextInt(3), floor(ms - h - 5f).toInt()); val drop = p.y - y; if (y < 7 || drop > (len - p.r * 0.95f - r) * 0.66f || wet && y > ms - h - 6) continue
                if (!free(floor(x).toInt(), floor(z).toInt()) || !free(floor(x + r).toInt(), floor(z).toInt()) || !free(floor(x - r).toInt(), floor(z).toInt()) || !free(floor(x).toInt(), floor(z + r).toInt()) || !free(floor(x).toInt(), floor(z - r).toInt())) continue
                if (alien == null && Caches.near(gen, x, z, 1) { it.kind == Caches.VAULT && (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < (r + 6f) * (r + 6f) } != null) continue
                // the way between them, with a bend in it, sloping from the edge of the one floor to the edge of the other
                val ca = cos(a); val sa = sin(a); val ax = p.x + ca * p.r * 0.95f; val az = p.z + sa * p.r * 0.95f; val bx = x - ca * r; val bz = z - sa * r; val off = (q.nextFloat() - 0.5f) * 6f; val nx = (ax + bx) / 2 - sa * off; val nz = (az + bz) / 2 + ca * off; val ny = (p.y + y) / 2f; if (top(nx, nz) < ny + 8 || top((ax + nx) / 2, (az + nz) / 2) < (p.y + ny) / 2 + 8 || top((bx + nx) / 2, (bz + nz) / 2) < (y + ny) / 2 + 8 || !free(floor(nx).toInt(), floor(nz).toInt()) || !quiet(nx, nz, 4f)) continue
                if (g.rooms.any { o -> o !== p && (1..7).any { k -> val u = k / 8f; val sx = if (u < 0.5f) ax + (nx - ax) * u * 2 else nx + (bx - nx) * (u * 2 - 1); val sz = if (u < 0.5f) az + (nz - az) * u * 2 else nz + (bz - nz) * (u * 2 - 1); (sx - o.x) * (sx - o.x) + (sz - o.z) * (sz - o.z) < (o.r * 1.15f + 4.5f).let { it * it } } }) continue
                val wr = 2.1f + q.nextFloat() * 0.5f; g.ways += Grotto.Way(p.x + ca * p.r * 0.4f, p.y.toFloat(), p.z + sa * p.r * 0.4f, ax, p.y.toFloat(), az, wr); g.ways += Grotto.Way(x - ca * r * 0.4f, y.toFloat(), z - sa * r * 0.4f, bx, y.toFloat(), bz, wr); g.ways += Grotto.Way(ax, p.y.toFloat(), az, nx, ny, nz, wr); g.ways += Grotto.Way(nx, ny, nz, bx, y.toFloat(), bz, wr); g.rooms += Grotto.Room(x, z, y, r, h, from); done = true; break }
            if (!done) break }
        if (g.rooms.size < (if (kind == DEN) 1 else 2)) return null
        g.x0 = floor(min(g.rooms.minOf { it.x - it.r }, mx - 9f)).toInt() - 3; g.x1 = floor(max(g.rooms.maxOf { it.x + it.r }, mx + 9f)).toInt() + 3; g.z0 = floor(min(g.rooms.minOf { it.z - it.r }, mz - 9f)).toInt() - 3; g.z1 = floor(max(g.rooms.maxOf { it.z + it.r }, mz + 9f)).toInt() + 3; g.y0 = g.rooms.minOf { it.y }; g.y1 = g.rooms.maxOf { it.y + it.h.toInt() + 3 }
        Furnish(g, gen).all(); return g
    }
    private fun plainKind(r: Float, dist: Float, bio: Int): Int = if (dist < 260f) (if (r < 0.3f) DEN else if (r < 0.52f) GLOW else if (r < 0.76f) HERMIT else if (r < 0.9f) PAINTED else FOLK)
        else if (r < 0.1f) DEN else if (r < 0.22f) GLOW else if (r < 0.32f) HERMIT else if (r < 0.52f) FOLK else if (r < 0.64f) HIDEOUT else if (r < 0.74f) NEST else if (r < 0.82f) PAINTED else if (r < 0.92f) CRYSTAL else SLEEPER
    private fun strange(r: Float): Int = if (r < 0.13f) DEN else if (r < 0.3f) GLOW else if (r < 0.52f) FOLK else if (r < 0.72f) CRYSTAL else if (r < 0.88f) WRECK else SLEEPER

    // ------------------------------------------------------------------ cutting it out of the rock
    val rock: Int = when (gen.planet?.kind) { WorldKind.EMBER -> B.BASALT; WorldKind.ICE -> B.ICE; WorldKind.CRYSTAL -> B.SANDSTONE; WorldKind.CLOCKWORK -> B.STONE_BRICK; else -> B.STONE }
    fun build(c: Chunk) {
        if (!on) return; val bx = c.cx * 16; val bz = c.cz * 16; val gx = Math.floorDiv(bx + 8, CELL); val gz = Math.floorDiv(bz + 8, CELL)
        for (dz in -1..1) for (dx in -1..1) { val g = of(gx + dx, gz + dz) ?: continue; if (bx + 15 < g.x0 || bx > g.x1 || bz + 15 < g.z0 || bz > g.z1) continue; carve(c, g, bx, bz) }
    }
    private fun carve(c: Chunk, g: Grotto, bx: Int, bz: Int) {
        val open = BooleanArray(Chunk.H); val shell = BooleanArray(Chunk.H); val floors = IntArray(12); val tops = IntArray(12); val rims = FloatArray(12); val ids = IntArray(12)
        for (lz in 0 until 16) for (lx in 0 until 16) { val x = bx + lx; val z = bz + lz; if (x < g.x0 || x > g.x1 || z < g.z0 || z > g.z1) continue
            var n = 0; var any = false; g.spans(x, z, 1.7f) { a, b, _, i -> if (i != -2) { any = true; for (y in max(2, a - 1)..min(Chunk.H - 1, b + 2)) shell[y] = true } }
            g.spans(x, z, 0f) { a, b, d, i -> if (n < 12) { floors[n] = a; tops[n] = b; rims[n] = d; ids[n] = i; n++ }; for (y in max(2, a + 1)..min(Chunk.H - 1, b)) open[y] = true }
            if (!any && n == 0) continue
            val land = gen.height(x, z); val md = (x - g.mx) * (x - g.mx) + (z - g.mz) * (z - g.mz)
            // nothing else's hollows, or puddles, or loose gravel, open into it
            if (any) for (y in 2 until min(land - 1, Chunk.H - 2)) if (shell[y] && !open[y]) { val was = c.get(lx, y, lz); if (was == B.AIR || !B.solid[was] || was == B.GRAVEL || was == B.SAND || was == B.DIRT && y < land - 4) c.setRaw(lx, y, lz, rock); val h = Noise.hash(x, y, z, g.seed); val t = wall(g, h); if (t >= 0 && (md > 60 || h < 0.02f)) c.setRaw(lx, y, lz, t) }
            for (y in 2 until Chunk.H) if (open[y]) { val was = c.get(lx, y, lz); if (was != B.BEDROCK) c.setRaw(lx, y, lz, B.AIR) }
            for (k in 0 until n) { val f = floors[k]; if (f < 2 || open[f]) continue; if (ids[k] == -2) { if (md < 160 && f - land < 5) { val top = if (Noise.perlin(x / 3.3f, z / 3.3f, g.seed + 5) > -0.16f) B.GRAVEL else B.DIRT; c.setRaw(lx, f, lz, top); for (y in max(2, land)..f - 1) if (!B.solid[c.get(lx, y, lz)]) c.setRaw(lx, y, lz, B.DIRT) }; continue }
                c.setRaw(lx, f, lz, ground(g, x, z, ids[k])); if (c.get(lx, f - 1, lz).let { it == B.AIR || !B.solid[it] }) c.setRaw(lx, f - 1, lz, rock)
                if (ids[k] >= 0) dress(c, g, lx, lz, x, z, f, tops[k], rims[k], ids[k], open, (0 until n).any { ids[it] == -1 }) else if (Noise.hash(x, 11, z, g.seed) < 0.05f && tops[k] - f > 3 && md > 90) hang(c, lx, lz, tops[k], open, B.GLOWWORMS) }
            open.fill(false); shell.fill(false)
        }
        for (p in g.props) { val lx = p[0] - bx; val lz = p[2] - bz; if (lx in 0..15 && lz in 0..15 && p[1] in 2 until Chunk.H - 1) c.setRaw(lx, p[1], lz, p[3]) }
    }
    private fun hang(c: Chunk, lx: Int, lz: Int, top: Int, open: BooleanArray, id: Int) { var y = min(Chunk.H - 3, top); while (y > 3 && open[y + 1]) y++; if (open[y] && !open[y + 1] && c.get(lx, y, lz) == B.AIR) c.setRaw(lx, y, lz, id) }
    private fun wall(g: Grotto, h: Float): Int = when (g.kind) {
        GLOW -> if (h < 0.2f) B.MOSS else -1; FOLK -> if (h < 0.1f) B.MOSS else if (h < 0.125f) B.GEM_ROCK else -1
        CRYSTAL -> if (h < 0.012f) (if (gen.planet != null) B.STAR_ORE else B.AETHER_ORE) else if (h < 0.19f) B.GEM_ROCK else if (h < 0.25f) B.IRON_ORE else if (h < 0.3f) B.COAL_ORE else -1
        PAINTED -> if (h < 0.12f) B.SANDSTONE else -1; NEST -> if (h < 0.1f) B.BASALT else -1; SLEEPER -> if (h < 0.05f) B.IRON_ORE else if (h < 0.058f) B.AETHER_ORE else -1; WRECK -> if (h < 0.015f) B.STAR_ORE else -1
        else -> if (h < 0.05f) B.COAL_ORE else if (h < 0.09f) B.IRON_ORE else if (h < 0.15f) B.MOSS else -1 }
    private fun ground(g: Grotto, x: Int, z: Int, i: Int): Int { val h = Noise.hash(x, 5, z, g.seed); val soft = Noise.perlin(x / 4.5f, z / 4.5f, g.seed + 8)
        return when (g.kind) { DEN -> if (soft > 0f) B.DIRT else B.GRAVEL; GLOW -> if (soft > -0.12f) B.MOSS else B.MUD; HERMIT -> if (soft > 0.05f) B.DIRT else rock; FOLK -> if (i < 0) B.GRAVEL else if (soft > 0.1f) B.MOSS else if (g.folk == 2) rock else B.POLISHED_STONE; HIDEOUT -> if (soft > 0f) B.GRAVEL else B.DIRT; NEST -> if (soft > 0.1f) B.BASALT else B.GRAVEL
            PAINTED -> B.SAND; CRYSTAL -> if (h < 0.05f) B.GEM_ROCK else if (soft > 0.1f) B.MARBLE else rock; SLEEPER -> if (soft > 0f) B.GRAVEL else rock; else -> if (h < 0.1f) B.HULL else if (soft > 0f) B.GRAVEL else rock } }
    /** Whatever grows, drips and stands about in it. The middle of a room is kept clear enough to walk through. */
    private fun dress(c: Chunk, g: Grotto, lx: Int, lz: Int, x: Int, z: Int, f: Int, top: Int, rim: Float, i: Int, open: BooleanArray, way: Boolean) {
        val h = Noise.hash(x, 7, z, g.seed); val u = Noise.hash(x, 9, z, g.seed); val y = f + 1; if (y >= Chunk.H - 2 || !open[y]) return
        val up = when (g.kind) { GLOW -> if (h < 0.09f) B.MUSHROOM else if (h < 0.13f) B.MOONBLOOM else if (h < 0.15f) B.BULB else if (h < 0.26f) (if (gen.planet != null) B.FROND else B.TALL_GRASS) else -1; FOLK -> if (h < 0.05f) B.MUSHROOM else if (h < 0.075f) B.BULB else -1; CRYSTAL -> if (h < 0.05f) (if (h < 0.025f) B.GEM_V_TIP else B.GEM_C_TIP) else if (h < 0.08f) B.LOOSE_STONES else -1; NEST -> if (h < 0.05f) B.WEB else if (h < 0.09f) B.LOOSE_STONES else -1
            HERMIT -> if (h < 0.04f && rim > 0.5f) B.MUSHROOM else -1; DEN -> if (h < 0.05f) B.LOOSE_STONES else if (h < 0.07f) B.FALLEN_BRANCH else if (h < 0.09f) B.MUSHROOM else -1; else -> if (h < 0.04f) B.LOOSE_STONES else if (h < 0.05f) B.MUSHROOM else -1 }
        if (rim > 0.62f && u < 0.09f && g.kind != PAINTED && !way) { c.setRaw(lx, y, lz, B.STALAGMITE) } else if (up >= 0 && rim > 0.2f && !(way && B.solid[up])) c.setRaw(lx, y, lz, up)
        if (top - f > 4) { if (u > 0.93f) hang(c, lx, lz, top, open, B.STALACTITE) else if (u > (if (g.kind == GLOW) 0.74f else if (g.kind == FOLK) 0.86f else 0.905f)) hang(c, lx, lz, top, open, B.GLOWWORMS) else if (g.kind == NEST && u > 0.8f) hang(c, lx, lz, top, open, B.WEB) }
    }
}

/** Sets out a cave: who lives there decides what's in it. */
private class Furnish(val g: Grotto, val gen: WorldGen) {
    val q = java.util.Random(g.seed * 31L + 5); private val alien = gen.planet != null
    private fun put(x: Int, y: Int, z: Int, id: Int) { g.props += intArrayOf(x, y, z, id); if (id == B.CHEST) g.chests += intArrayOf(x, y, z) }
    /** A spot in a room, at so much of the way from its middle to its wall, in a given direction. */
    private fun spot(r: Grotto.Room, a: Float, k: Float): IntArray = intArrayOf(floor(r.x + cos(a) * r.r * k).toInt(), r.y + 1, floor(r.z + sin(a) * r.r * k).toInt())
    /** Which way you come in. */
    private fun entry(r: Grotto.Room): Float = if (r.from < 0) (g.ang + PI.toFloat()) else g.rooms[r.from].let { atan2(it.z - r.z, it.x - r.x) }
    private fun set(r: Grotto.Room, a: Float, k: Float, id: Int, up: Int = 0) { val s = spot(r, a, k); put(s[0], s[1] + up, s[2], id) }
    private fun lamp(r: Grotto.Room, a: Float, k: Float) { set(r, a, k, B.FENCE); set(r, a, k, if (alien) B.AETHER_LAMP else B.LANTERN, 1) }
    private fun pool(r: Grotto.Room, a: Float, k: Float, rad: Float) { val s = spot(r, a, k); val n = rad.toInt() + 1; for (dz in -n..n) for (dx in -n..n) { val d = dx * dx + dz * dz; if (d > rad * rad) { if (d < (rad + 1.3f) * (rad + 1.3f)) put(s[0] + dx, r.y, s[2] + dz, B.SAND); continue }; put(s[0] + dx, r.y, s[2] + dz, B.WATER); put(s[0] + dx, r.y + 1, s[2] + dz, B.AIR); val deep = d < rad * rad * 0.45f; put(s[0] + dx, r.y - 1, s[2] + dz, if (deep) B.WATER else B.CLAY); if (deep) put(s[0] + dx, r.y - 2, s[2] + dz, B.CLAY) } }
    /** The nearest bit of wall in some direction, and something painted or set into it. */
    private fun onWall(r: Grotto.Room, a: Float, up: Int, id: Int) { var k = 0.5f; while (k < 1.6f) { val x = floor(r.x + cos(a) * r.r * k).toInt(); val z = floor(r.z + sin(a) * r.r * k).toInt(); var air = false; g.spans(x, z, 0f) { f, t, _, _ -> if (r.y + 1 + up in f + 1..t) air = true }; if (!air) { put(x, r.y + 1 + up, z, id); return }; k += 0.06f } }
    /** In the way of anybody coming in, or going on. */
    private fun blocks(r: Grotto.Room, a: Float): Boolean { val me = g.rooms.indexOf(r); fun off(b: Float): Boolean { var d = (a - b) % 6.2832f; if (d > 3.1416f) d -= 6.2832f; if (d < -3.1416f) d += 6.2832f; return abs(d) < 0.55f }; return off(entry(r)) || g.rooms.any { it.from == me && off(atan2(it.z - r.z, it.x - r.x)) } }
    /** A crystal as tall as a person, or a good deal taller. */
    private fun shard(r: Grotto.Room, a: Float, k: Float, tall: Int) { if (blocks(r, a)) return; val s = spot(r, a, k); val body = if (q.nextInt(3) > 0) B.GEM_V else B.GEM_C; val tip = body + 1; fun spire(x: Int, z: Int, t: Int) { for (v in 0 until t) put(x, s[1] + v, z, if (v == t - 1) tip else body) }; spire(s[0], s[2], tall); if (tall > 2) { spire(s[0] + 1, s[2], 1 + tall / 4); spire(s[0], s[2] + 1, 1 + tall / 3); if (tall > 4) spire(s[0] - 1, s[2], tall / 2) } }

    fun all() {
        val e = entry(g.last); val b = e + PI.toFloat(); val l = g.last; val h = g.hall; val eh = entry(h)
        // a cave that somebody lives in looks like it, from outside
        val sx = -sin(g.ang); val sz = cos(g.ang); for (s in intArrayOf(-1, 1)) { val x = floor(g.mx + 0.5f + sx * 4.4f * s - cos(g.ang) * 1.5f).toInt(); val z = floor(g.mz + 0.5f + sz * 4.4f * s - sin(g.ang) * 1.5f).toInt(); val y = gen.height(x, z) + 1
            when (g.kind) { Grottos.HERMIT -> if (s > 0) { put(x, y, z, B.FENCE); put(x, y + 1, z, B.LANTERN) }; Grottos.FOLK -> { put(x, y, z, if (g.folk == 2) B.CAIRN else B.STEM); put(x, y + 1, z, if (alien) B.AETHER_LAMP else B.LANTERN) }; Grottos.HIDEOUT -> { put(x, y, z, B.FENCE); put(x, y + 1, z, if (s > 0) B.TORCH else B.FENCE) }; Grottos.PAINTED -> put(x, y, z, B.CAIRN); Grottos.CRYSTAL -> put(x, y, z, if (s > 0) B.GEM_V_TIP else B.GEM_C_TIP); Grottos.WRECK -> { put(x, y, z, B.HULL); if (s > 0) put(x, y + 1, z, B.HULL) }; Grottos.NEST -> put(x, y, z, B.WEB); else -> put(x, y, z, B.LOOSE_STONES) } }
        when (g.kind) {
            Grottos.DEN -> { for (k in 0 until 7) set(l, b + (q.nextFloat() - 0.5f) * 2.2f, 0.45f + q.nextFloat() * 0.3f, if (k % 3 == 0) B.URN else B.OLD_BONE); set(l, b, 0.62f, B.THATCH); set(l, b + 0.45f, 0.62f, B.THATCH); set(l, b - 0.45f, 0.62f, B.THATCH); set(l, b + 1.1f, 0.7f, B.CHEST) }
            Grottos.GLOW -> { pool(l, b, 0.3f, 3.6f); if (g.rooms.size > 2) pool(g.rooms[1], entry(g.rooms[1]) + 2.4f, 0.4f, 2f); set(l, b, 0.8f, B.CHEST); for (k in 0 until 5) { val a = b + (k - 2) * 0.62f + 0.3f; val s = spot(l, a, 0.74f); val t = 2 + q.nextInt(3); for (v in 0 until t) put(s[0], s[1] + v, s[2], B.STEM); for (dz in -1..1) for (dx in -1..1) if (abs(dx) + abs(dz) < 2) put(s[0] + dx, s[1] + t, s[2] + dz, if (k % 2 == 0) B.CAP_BLUE else B.CAP_RED) } }
            Grottos.HERMIT -> { set(l, b + 0.75f, 0.62f, B.BED); set(l, b + 0.3f, 0.66f, B.BOOKSHELF); set(l, b, 0.7f, B.BOOKSHELF); set(l, b, 0.7f, B.LANTERN, 1); set(l, b - 0.35f, 0.66f, B.URN); set(l, b - 0.75f, 0.6f, B.BENCH); set(l, b, 0.12f, B.CAMPFIRE); set(l, b - 1.2f, 0.62f, B.URN); lamp(h, eh + 2.6f, 0.62f); for (k in 0..4) set(h, eh - 1.4f - k * 0.28f, 0.66f, B.MUSHROOM); for (k in 0..2) set(l, e + 1f + k * 0.3f, 0.66f, B.MUSHROOM) }
            Grottos.FOLK -> village(l, b)
            Grottos.HIDEOUT -> { val m = g.rooms[1]; set(m, 0f, 0.05f, B.CAMPFIRE); for (k in 0..2) { val a = entry(m) + 1.5f + k * 1.55f; set(m, a, 0.62f, B.BED); set(m, a + 0.42f, 0.66f, B.URN) }; lamp(h, eh + 2.2f, 0.62f); lamp(h, eh - 2.2f, 0.62f); if (l !== m) { set(l, b, 0.68f, B.CHEST); set(l, b + 0.5f, 0.66f, B.URN); set(l, b - 0.5f, 0.66f, B.URN); set(l, b + 1.1f, 0.6f, B.PLANKS); set(l, b + 1.1f, 0.6f, B.LANTERN, 1); cage(l, b - 1.35f) } else { set(m, b + 0.2f, 0.72f, B.CHEST); cage(m, b - 0.8f) } }
            Grottos.NEST -> { for (r in g.rooms.drop(1)) { for (k in 0 until 9) set(r, q.nextFloat() * 6.28f, 0.35f + q.nextFloat() * 0.45f, if (k % 2 == 0) B.URN else B.WEB); for (k in 0 until 10) set(r, k * 0.628f, 0.74f, B.WEB, k % 3) }; set(l, b, 0.72f, B.CHEST); set(l, b + 0.35f, 0.7f, B.OLD_BONE); set(l, b - 0.35f, 0.7f, B.OLD_BONE) }
            Grottos.PAINTED -> { val pics = intArrayOf(B.PAINT_HUNT, B.PAINT_HANDS, B.PAINT_STARS); for (r in g.rooms) for (k in 0 until 9) { val a = entry(r) + 0.7f + k * 0.61f; onWall(r, a, 1, pics[(k + g.odd) % 3]); if (k % 2 == 0) onWall(r, a, 2, pics[(k + g.odd + 1) % 3]) }; set(l, b, 0.2f, B.THINKER); for (k in 0..3) { val a = b + 0.785f + k * 1.571f; set(l, a, 0.42f, B.FENCE); set(l, a, 0.42f, B.TORCH, 1) }; set(h, eh + PI.toFloat() + 0.9f, 0.4f, B.CAMPFIRE) }
            Grottos.CRYSTAL -> { for (r in g.rooms) { val n = (r.r * 1.1f).toInt(); for (k in 0 until n) shard(r, q.nextFloat() * 6.28f, 0.58f + q.nextFloat() * 0.26f, 1 + q.nextInt(if (r === l) 6 else 3)) }; shard(l, b, 0.3f, 6); shard(l, b + 0.6f, 0.36f, 4); set(l, b, 0.78f, B.CHEST) }
            Grottos.SLEEPER -> { for (k in 0 until 6) set(l, b + (k - 2.5f) * 0.42f, 0.5f + (k % 2) * 0.2f, B.TREASURE); for (k in 0 until 5) set(l, b + (k - 2f) * 0.6f + 0.2f, 0.78f, if (k % 2 == 0) B.OLD_BONE else B.URN); set(l, b, 0.8f, B.CHEST) }
            else -> { // a ship that came down a very long time ago, and went on into the hill
                val ca = cos(b); val sa = sin(b); for (v in -4..4) for (w in -2..2) { val x = floor(l.x + ca * v - sa * w).toInt(); val z = floor(l.z + sa * v + ca * w).toInt(); if (abs(w) == 2 && v % 3 != 0) { put(x, l.y + 1, z, B.HULL); if (v < 3) put(x, l.y + 2, z, B.HULL) }; if (v < 2 && v > -4) put(x, l.y + 4, z, if (abs(w) < 2 && v % 2 == 0) B.AIR else B.HULL); if (abs(w) == 2 && v < 2 && v % 2 == 0) put(x, l.y + 3, z, B.HULL) }
                set(l, b, 0.42f, B.CHEST); set(l, b, 0.1f, B.GEAR); set(l, b + 0.9f, 0.62f, B.AETHER_LAMP); set(l, b - 0.9f, 0.62f, B.URN); set(l, b - 1.3f, 0.6f, B.URN); set(l, e + 0.9f, 0.6f, B.BRASS); set(l, e - 0.8f, 0.6f, B.HULL) }
        }
        // a second thing to find, off to the side, in the bigger ones
        if (g.rooms.size > 3 && g.kind !in intArrayOf(Grottos.FOLK, Grottos.HERMIT)) { val r = g.rooms[2]; set(r, entry(r) + PI.toFloat() + 0.4f, 0.7f, if (g.kind == Grottos.HIDEOUT) B.URN else B.CHEST) }
    }
    private fun cage(r: Grotto.Room, a: Float) { val s = spot(r, a, 0.6f); for (dz in -1..1) for (dx in -1..1) if (dx != 0 || dz != 0) { put(s[0] + dx, s[1], s[2] + dz, B.FENCE) } else put(s[0], s[1], s[2], B.AIR); g.cage = intArrayOf(s[0], s[1], s[2]) }
    /** Houses of their own, each kind of people building after its own fashion, round a fire or a pool. */
    private fun village(l: Grotto.Room, b: Float) {
        when (g.folk) {
            // the Lanternfolk: mushroom roofs, and lights on everything
            1 -> { pool(l, b, 0.1f, 1.8f); for (k in 0 until 4) { val a = b + (k - 1.5f) * 1.05f; val s = spot(l, a, 0.66f); for (dz in -1..1) for (dx in -1..1) { val edge = dx != 0 || dz != 0; for (v in 0..1) put(s[0] + dx, s[1] + v, s[2] + dz, if (!edge) B.AIR else if (dx != 0 && dz != 0) B.STEM else B.AIR); put(s[0] + dx, s[1] + 2, s[2] + dz, if (k % 2 == 0) B.CAP_BLUE else B.CAP_RED) }; put(s[0], s[1] + 3, s[2], if (k % 2 == 0) B.CAP_BLUE else B.CAP_RED); put(s[0], s[1], s[2], if (k == 0) B.CHEST else B.BED) }; for (k in 0 until 6) set(l, b + k * 1.047f + 0.5f, 0.4f, B.BULB) }
            // the Slow: rings of standing stones, and moss to sit on
            2 -> { set(l, b, 0f, B.OBELISK_LIT.let { B.EMBER_VENT }); for (k in 0 until 9) { val a = b + k * 0.698f; if (cos(a - b - PI.toFloat()) > 0.8f) continue; val s = spot(l, a, 0.6f); val t = 1 + (k + g.odd) % 3; for (v in 0 until t) put(s[0], s[1] + v, s[2], if (v == t - 1) B.MOSS else B.STONE); if (k % 3 == 0) put(s[0], s[1] + t, s[2], if (k == 3) B.GEM_V_TIP else B.GEM_C_TIP) }; set(l, b, 0.76f, B.CHEST); for (k in 0 until 5) { val s = spot(l, b + 0.5f + k * 1.25f, 0.3f); put(s[0], s[1] - 1, s[2], B.MOSS) } }
            // the Flitters: platforms and baskets up under the roof, and washing lines
            else -> { set(l, b, 0f, B.CAMPFIRE); for (k in 0 until 5) { val a = b + (k - 2f) * 0.95f; val s = spot(l, a, 0.64f); val t = 2 + k % 3; for (v in 0 until t) put(s[0], s[1] + v, s[2], B.FENCE); for (dz in -1..1) for (dx in -1..1) put(s[0] + dx, s[1] + t, s[2] + dz, if (dx == 0 && dz == 0) B.PLANKS else B.THATCH); put(s[0], s[1] + t + 1, s[2], if (k % 2 == 0) B.BED else B.LANTERN) }; set(l, b, 0.8f, B.CHEST) }
        }
        for (r in g.rooms.dropLast(1)) lamp(r, entry(r) + 2.3f, 0.62f)
    }
}
