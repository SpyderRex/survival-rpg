package com.spyderrex.sigilwild.engine

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The land is ninety-six blocks thick, and the sea goes down three times as far as that. What lies below the first stretch of water
 * is kept in three far corners of the world, one under the other, each lined up exactly with the sea above it. Sink through the
 * bottom of one and you're at the top of the next, with the same walls around you, so it's all one descent.
 */
object Under {
    const val FAR = 59744; private const val EDGE = 30000
    /** (That far out, no two stretches ever want the same place in the list of loaded ground.) Leaving a stretch downward happens at LOW, and you come out at HIGH in the one beneath. */
    const val STEP = 88; const val LOW = 2; const val HIGH = 90; const val MOST = 3
    fun layer(x: Int, z: Int): Int = if (x < -EDGE) (if (z < -EDGE) 1 else if (z > EDGE) 2 else 0) else if (x > EDGE && z < -EDGE) 3 else 0
    fun layer(x: Float, z: Float): Int = layer(floor(x).toInt(), floor(z).toInt())
    fun ox(k: Int) = if (k == 0) 0 else if (k == 3) FAR else -FAR
    fun oz(k: Int) = if (k == 0) 0 else if (k == 2) FAR else -FAR
}

/** One body of deep water: where it is, how wide, how high it stands, and what it's called. */
class Basin(val x: Int, val z: Int, val r: Float, val level: Int, val kind: Int, val seed: Int, val name: String, val square: Boolean = false) {
    companion object { const val LAKE = 0; const val SEA = 1; const val OCEAN = 2; const val WIDE = 3; const val BANK = 34f }
    /** Past this, nothing about the land is any different for its being there. */
    val reach = if (kind == WIDE) 1e9f else r * 1.3f + BANK
    private fun sm(t0: Float): Float { val t = t0.coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

    /** How many paces in from the shore (less than nothing: that far inland). */
    fun inside(px: Int, pz: Int): Float {
        val dx = (px - x).toFloat(); val dz = (pz - z).toFloat(); if (abs(dx) > reach || abs(dz) > reach) return -999f
        if (square) return r - max(abs(dx), abs(dz))
        val d = sqrt(dx * dx + dz * dz); if (d > reach) return -999f
        val w = max(34f, r * 0.62f); val n = Noise.fbm(px / w, pz / w, 4, seed)
        return r * (1f + (n * 0.72f).coerceIn(-0.3f, 0.3f)) - d
    }
    /** How deep it is there. Less than nothing: an island, that high. */
    fun depth(t: Float, px: Int, pz: Int): Float {
        val fx = px.toFloat(); val fz = pz.toFloat()
        if (square) { val s = floor(t / 9f); return if (t < 0) -1f else min(3f + s * 9f, 236f) }
        if (kind == LAKE) { val most = min(level - 4f, 12f + r * 0.2f); val bump = Noise.fbm(fx / 22f, fz / 22f, 2, seed + 3) * 2.4f; return max(0.6f, most * (1f - kotlin.math.exp(-t / (most * 1.15f))) + bump * sm(t / 14f)) }
        val roll = Noise.fbm(fx / 31f, fz / 31f, 2, seed + 3)
        // sand you can paddle on, then a shelf in the sun, then the edge of it
        var d = if (t < 10f) t * 0.32f else if (t < 74f) 3.2f + (t - 10f) * 0.11f + roll * 3.2f * sm((t - 10f) / 18f) else 10.2f + (t - 74f) * 0.3f + roll * 3.2f
        if (t > 118f) { // and then the long slope down to where nobody's been
            val plain = 88f + Noise.fbm(fx / 150f, fz / 150f, 3, seed + 7) * 30f; val far = (t - 118f)
            d = min(23.4f + far * 1.05f + roll * 4f, plain + roll * 5f)
            if (t > 165f) { val v = abs(Noise.fbm(fx / 230f, fz / 230f, 2, seed + 9)); val wide = if (kind == OCEAN) 0.085f else 0.06f; if (v < wide) { val k = 1f - v / wide; d += sm(k * 1.25f) * sm((t - 165f) / 50f) * (if (kind == OCEAN) 150f else 100f) } }
        }
        // mountains that nearly made it, and islands that did
        if (t > 46f) { val v = Noise.fbm(fx / 74f, fz / 74f, 3, seed + 5); if (v > 0.24f) { val k = sm((v - 0.24f) / 0.15f) * sm((t - 46f) / 30f); d += (-6f - Noise.fbm(fx / 19f, fz / 19f, 2, seed + 6) * 5f - d) * k } }
        return if (d < 0f) d else max(0.8f, d)
    }
}

/** Somewhere worth going, down there. The y is the floor's, in its own stretch of the deep. */
class SeaSpot(val type: Int, val x: Int, val z: Int, val layer: Int, val y: Int, val deep: Int, val k: Int) {
    /** Where it really is, in the corner of the world that its stretch of water is kept in. */
    val wx get() = x + Under.ox(layer); val wz get() = z + Under.oz(layer)
    val key: Long get() = (x.toLong() shl 32) or (z.toLong() and 0xffffffffL)
    companion object {
        const val WRECK = 0; const val CLAMS = 1; const val RUIN = 2; const val FALL = 3; const val VENTS = 4; const val GARDEN = 5; const val GEODE = 6; const val CITY = 7; const val BELL = 8; const val LAIR = 9
        val names = listOf("Shipwreck", "Clam bed", "Drowned ruin", "Whale's rest", "Smoking vents", "Glowing garden", "Crystal hollow", "Drowned city", "Tide bell", "Something's lair")
    }
}

/** All the deep water of one world. */
class Seas(private val gen: WorldGen, private val p: Planet?) {
    private val seed = gen.seed
    private val kind = p?.kind ?: WorldKind.HOME
    /** Moons are dry, and islands in the sky have only the sky under them. */
    val any = kind != WorldKind.DUST && kind != WorldKind.ISLES && kind != WorldKind.ORBIT
    private val wide = if (kind == WorldKind.OCEAN) Basin(0, 0, 1e8f, 42, Basin.WIDE, seed + 500, seaName(seed, Basin.WIDE)) else null

    // ------------------------------------------------------------------ what was there first
    /** Squares of thirty-two paces that hold something of yours, or of anyone's, from before there were seas. No water comes near them, ever. */
    @Volatile var keep: LongArray = LongArray(0); private set
    @Volatile private var kept: HashSet<Long> = HashSet()
    fun spare(cells: Collection<Long>) { val s = HashSet(cells); keep = s.toLongArray(); kept = s; big.clear(); small.clear(); spotCells.clear(); special.clear(); lastBig = null; lastSmall = null; first = null; looked = false; Sanctum.forget(); Dungeon.forget(); Caches.forget() }
    private fun room(x: Float, z: Float): Float {
        var m = 1e9f; for (k in keep) { val cx = (k shr 32).toInt() * CELL; val cz = k.toInt() * CELL; val dx = max(0f, max(cx - x, x - cx - CELL)); val dz = max(0f, max(cz - z, z - cz - CELL)); val d = dx * dx + dz * dz; if (d < m) m = d }
        m = sqrt(m); p?.sites?.forEach { val d = sqrt((it.x - x) * (it.x - x) + (it.z - z) * (it.z - z)) - it.r - 14f; if (d < m) m = d }
        return m
    }
    /** On a world that's all sea: how much of its depth it may have here (0 beside anything of yours, 1 a little way off). */
    fun leave(x: Int, z: Int): Float {
        if (kept.isEmpty()) return 1f; val cx = Math.floorDiv(x, CELL); val cz = Math.floorDiv(z, CELL); var m = 40f
        for (dz in -1..1) for (dx in -1..1) if (cellKey(cx + dx, cz + dz) in kept) { val ax = (cx + dx) * CELL; val az = (cz + dz) * CELL; val ex = max(0, max(ax - x, x - ax - CELL + 1)).toFloat(); val ez = max(0, max(az - z, z - az - CELL + 1)).toFloat(); m = min(m, sqrt(ex * ex + ez * ez)) }
        val t = ((m - 6f) / 25f).coerceIn(0f, 1f); return t * t * (3 - 2 * t)
    }

    // ------------------------------------------------------------------ where the water is
    private val big = ConcurrentHashMap<Long, List<Basin>>(); private val small = ConcurrentHashMap<Long, List<Basin>>()
    private class Hit(val gx: Int, val gz: Int, val l: List<Basin>)
    @Volatile private var lastBig: Hit? = null; @Volatile private var lastSmall: Hit? = null
    @Volatile private var first: Basin? = null; @Volatile private var looked = false
    private val square = kind == WorldKind.AXIOM
    private fun level(): Int = when (kind) { WorldKind.HOME -> Chunk.SEA; WorldKind.AXIOM -> 31; else -> gen.alienSea }

    /** The one nearest where you came in: there's always one within a morning's walk. */
    val near: Basin? get() { if (looked) return first; synchronized(this) { if (!looked) { first = if (any && wide == null) seek() else wide; looked = true }; return first } }
    private fun seek(): Basin? {
        val a0 = Noise.hash(3, 9, 1, seed + 301) * 6.283f; val own = if (kind == WorldKind.HOME) 150f else 70f; var best: FloatArray? = null
        for (ring in 0 until 46) {
            val d = 330f + ring * 55f
            for (k in 0 until 24) { val a = a0 + (if (k % 2 == 0) 1 else -1) * ((k + 1) / 2) * 0.2618f; val x = cos(a) * d; val z = sin(a) * d; val r = min((min(room(x, z), d - own) - Basin.BANK - 12f) / 1.3f, 380f); if (r > (best?.get(2) ?: 0f)) best = floatArrayOf(x, z, r) }
            val b = best ?: continue; if (b[2] >= (if (ring < 9) 330f else if (ring < 18) 290f else 235f)) return Basin(b[0].toInt(), b[1].toInt(), b[2], level(), if (b[2] > 300f) Basin.OCEAN else Basin.SEA, seed + 311, seaName(seed + 311, Basin.SEA), square)
        }
        return null
    }
    private fun bigs(gx: Int, gz: Int): List<Basin> {
        lastBig?.let { if (it.gx == gx && it.gz == gz) return it.l }
        val l = big.getOrPut(cellKey(gx, gz)) { val out = ArrayList<Basin>(1); if (Noise.hash(gx, gz, 1, seed + 303) < 0.72f) for (q in 0 until 6) {
            val r0 = 330f + Noise.hash(gx, gz, 2 + q * 5, seed + 303) * 250f; val m = r0 * 1.3f + 40f; val x = gx * BIG + m + Noise.hash(gx, gz, 3 + q * 5, seed + 303) * (BIG - 2 * m); val z = gz * BIG + m + Noise.hash(gx, gz, 4 + q * 5, seed + 303) * (BIG - 2 * m)
            val r = min(r0, (min(room(x, z), sqrt(x * x + z * z) - 420f) - Basin.BANK - 12f) / 1.3f); if (r < 235f) continue
            val b = Basin(x.toInt(), z.toInt(), r, level(), if (r > 300f) Basin.OCEAN else Basin.SEA, seed + gx * 7919 + gz * 104729, near?.name.let { nn -> val q0 = seed + gx * 31 + gz * 77; val kd = if (r > 430f) Basin.OCEAN else Basin.SEA; (0..9).map { seaName(q0 + it * 1009, kd) }.firstOrNull { it.substringBeforeLast(' ') != nn?.substringBeforeLast(' ') } ?: seaName(q0, kd) }, square)
            val h = near; if (h != null && dist(h, b) < h.reach + b.reach + 30f) continue
            out += b; break }; out }
        lastBig = Hit(gx, gz, l); return l
    }
    private fun dist(a: Basin, b: Basin): Float { val dx = (a.x - b.x).toFloat(); val dz = (a.z - b.z).toFloat(); return sqrt(dx * dx + dz * dz) }
    private fun smalls(gx: Int, gz: Int): List<Basin> {
        lastSmall?.let { if (it.gx == gx && it.gz == gz) return it.l }
        val l = small.getOrPut(cellKey(gx, gz)) { val out = ArrayList<Basin>(1); if (Noise.hash(gx, gz, 1, seed + 305) < 0.46f && !square) for (q in 0 until 4) {
            val r0 = 46f + Noise.hash(gx, gz, 2 + q * 5, seed + 305) * 62f; val m = r0 * 1.3f + Basin.BANK + 4f; val x = gx * LAKES + m + Noise.hash(gx, gz, 3 + q * 5, seed + 305) * (LAKES - 2 * m); val z = gz * LAKES + m + Noise.hash(gx, gz, 4 + q * 5, seed + 305) * (LAKES - 2 * m)
            val r = min(r0, (min(room(x, z), sqrt(x * x + z * z) - 230f) - Basin.BANK - 8f) / 1.3f); if (r < 38f || gen.tooHigh(x.toInt(), z.toInt())) continue
            var lv = 99; for (k in 0 until 16) { val a = k * 0.3927f; lv = min(lv, gen.lie((x + cos(a) * r * 1.15f).toInt(), (z + sin(a) * r * 1.15f).toInt())) }
            val b = Basin(x.toInt(), z.toInt(), r, if (kind == WorldKind.HOME) (lv - 1).coerceIn(Chunk.SEA, 46) else level(), Basin.LAKE, seed + gx * 6007 + gz * 90001, seaName(seed + gx * 13 + gz * 59, Basin.LAKE))
            val h = near; if (h != null && dist(h, b) < h.reach + b.reach + 10f) continue
            val bx = Math.floorDiv(b.x, BIG); val bz = Math.floorDiv(b.z, BIG); if ((-1..1).any { dz -> (-1..1).any { dx -> bigs(bx + dx, bz + dz).any { dist(it, b) < it.reach + b.reach + 10f } } }) continue
            out += b; break }; out }
        lastSmall = Hit(gx, gz, l); return l
    }
    /** The water whose shores, or whose banks, this is in. */
    fun at(x: Int, z: Int): Basin? {
        if (!any) return null; wide?.let { return it }
        near?.let { if (abs(x - it.x) < it.reach && abs(z - it.z) < it.reach) return it }
        for (b in bigs(Math.floorDiv(x, BIG), Math.floorDiv(z, BIG))) if (abs(x - b.x) < b.reach && abs(z - b.z) < b.reach) return b
        for (b in smalls(Math.floorDiv(x, LAKES), Math.floorDiv(z, LAKES))) if (abs(x - b.x) < b.reach && abs(z - b.z) < b.reach) return b
        return null
    }
    /** Every sea and lake whose middle is within so far of here. */
    fun around(x: Float, z: Float, far: Float): List<Basin> {
        if (!any) return emptyList(); wide?.let { return listOf(it) }; val out = ArrayList<Basin>(); near?.let { out += it }
        for (gz in Math.floorDiv((z - far).toInt(), BIG)..Math.floorDiv((z + far).toInt(), BIG)) for (gx in Math.floorDiv((x - far).toInt(), BIG)..Math.floorDiv((x + far).toInt(), BIG)) out += bigs(gx, gz)
        for (gz in Math.floorDiv((z - far).toInt(), LAKES)..Math.floorDiv((z + far).toInt(), LAKES)) for (gx in Math.floorDiv((x - far).toInt(), LAKES)..Math.floorDiv((x + far).toInt(), LAKES)) out += smalls(gx, gz)
        return out.filter { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < far * far }
    }
    /** Is this out in one of the seas or lakes (or on the beach of one)? Nothing that belongs on land is put here. */
    fun drowns(x: Int, z: Int, by: Float = 4f): Boolean { if (wide != null) return false; val b = at(x, z) ?: return false; return b.inside(x, z) > -by }

    // ------------------------------------------------------------------ places
    private val spotCells = ConcurrentHashMap<Long, List<SeaSpot>>(); private val special = ConcurrentHashMap<Long, List<SeaSpot>>()
    /** Which stretch the floor is in when it lies so far down, and how high it is there. */
    private fun spot(type: Int, x: Int, z: Int, k: Int): SeaSpot? {
        val wl = gen.waterLevel(x, z); if (wl < 0) return null; val f = gen.bed(x, z); var l = 0; var y = f; while (y < 3 && l < Under.MOST) { l++; y += Under.STEP }; if (y < 3 || y > (if (l == 0) 90 else 70)) return null
        return SeaSpot(type, x, z, l, y, wl - f, k)
    }
    private fun cellSpots(gx: Int, gz: Int): List<SeaSpot> = spotCells.getOrPut(cellKey(gx, gz)) {
        val out = ArrayList<SeaSpot>(1); val x = gx * SPOTS + 22 + Noise.hashInt(gx, gz, 2, seed + 307) % (SPOTS - 44); val z = gz * SPOTS + 22 + Noise.hashInt(gx, gz, 3, seed + 307) % (SPOTS - 44)
        val b = at(x, z); if (b != null && (wide != null || b.inside(x, z) > 14f)) { val s0 = spot(0, x, z, 0); if (s0 != null && s0.deep >= 6 && specials(b).none { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < 62 * 62 } && (wide == null || leave(x, z) > 0.98f && p!!.sites.none { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < (it.r + 30) * (it.r + 30) })) {
            val r = Noise.hash(gx, gz, 4, seed + 307); val d = s0.deep; val t = if (b.kind == Basin.LAKE) (if (r < 0.3f) SeaSpot.RUIN else if (r < 0.55f) SeaSpot.CLAMS else if (r < 0.7f) SeaSpot.WRECK else -1)
                else if (d < 30) (if (r < 0.24f) SeaSpot.WRECK else if (r < 0.52f) SeaSpot.CLAMS else if (r < 0.66f) SeaSpot.RUIN else -1) else if (d < 135) (if (r < 0.2f) SeaSpot.WRECK else if (r < 0.34f) SeaSpot.FALL else if (r < 0.54f) SeaSpot.VENTS else if (r < 0.8f) SeaSpot.GARDEN else if (r < 0.88f) SeaSpot.RUIN else -1)
                else (if (r < 0.36f) SeaSpot.VENTS else if (r < 0.66f) SeaSpot.GEODE else if (r < 0.8f) SeaSpot.GARDEN else if (r < 0.9f) SeaSpot.LAIR else -1)
            if (t >= 0) spot(t, x, z, Noise.hashInt(gx, gz, 5, seed + 307))?.let { out += it } } }
        out }
    /** What each sea has one of: a drowned city on the plain, and three bells, each deeper than the last. */
    fun specials(b: Basin): List<SeaSpot> {
        if (b.kind == Basin.LAKE) return emptyList()
        return special.getOrPut((b.x.toLong() shl 32) or (b.z.toLong() and 0xffffffffL)) {
                val out = ArrayList<SeaSpot>(); val w = if (b.kind == Basin.WIDE) 620f else b.r
            /** Room round it: nothing much higher close by, to be hidden behind. */
            fun open(s: SeaSpot, far: Int, by: Int): Boolean { for (k in 0 until 8) if (s.deep - (gen.waterLevel(s.x, s.z) - gen.bed(s.x + (cos(k * 0.785f) * far).toInt(), s.z + (sin(k * 0.785f) * far).toInt())) > by) return false; return true }
            fun high(s: SeaSpot, far: Int): Int { var m = 0; for (k in 0 until 8) m = max(m, s.deep - (gen.waterLevel(s.x, s.z) - gen.bed(s.x + (cos(k * 0.785f) * far).toInt(), s.z + (sin(k * 0.785f) * far).toInt()))); return m }
            fun put(type: Int, k: Int, from: Int, to: Int, apart: Int) { var best: SeaSpot? = null; var bh = 999; for (q in 0 until 260) { val a = Noise.hash(q, k, type, b.seed + 41) * 6.283f; val d = (if (b.kind == Basin.WIDE) 190f else 0f) + sqrt(Noise.hash(q, k, type + 20, b.seed + 41)) * w; val x = b.x + (cos(a) * d).toInt(); val z = b.z + (sin(a) * d).toInt(); val s = spot(type, x, z, k) ?: continue
                if (s.deep !in from..to || s.y > (if (s.layer == 0) 90 else 58) || b.kind == Basin.WIDE && leave(x, z) < 0.98f || out.any { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < apart * apart }) continue; if (type == SeaSpot.CITY) { if (q < 200 && !(open(s, 19, 10) && open(s, 33, 18))) continue; out += s; return }
                // nowhere as flat as it should be? then the flattest there is
                val h = max(high(s, 5), high(s, 9) - 3); if (h <= 6) { out += s; return }; if (h < bh) { bh = h; best = s } }; best?.let { out += it } }
            put(SeaSpot.CITY, 0, if (square) 60 else 58, 128, 0)
            put(SeaSpot.BELL, 0, 8, 26, 90); if (out.none { it.type == SeaSpot.BELL }) put(SeaSpot.BELL, 0, 7, 30, 50); if (out.none { it.type == SeaSpot.BELL }) put(SeaSpot.BELL, 0, 7, 46, 40); put(SeaSpot.BELL, 1, 40, 125, 90); put(SeaSpot.BELL, 2, 138, 260, 60); if (out.none { it.type == SeaSpot.BELL && it.k == 2 }) put(SeaSpot.BELL, 2, 70, 260, 60)
            out }
    }
    /** Everything worth finding in a sea's cell, or within so far of a place. */
    fun spots(x: Int, z: Int, far: Int): List<SeaSpot> {
        if (!any) return emptyList(); val out = ArrayList<SeaSpot>()
        for (gz in Math.floorDiv(z - far, SPOTS)..Math.floorDiv(z + far, SPOTS)) for (gx in Math.floorDiv(x - far, SPOTS)..Math.floorDiv(x + far, SPOTS)) out += cellSpots(gx, gz)
        at(x, z)?.let { out += specials(it) }
        return out.filter { abs(it.x - x) <= far && abs(it.z - z) <= far }
    }

    init { if (p == null) of[seed] = this }
    companion object {
        /** The first world's seas, for the things that are worked out from its seed alone. */
        val of = ConcurrentHashMap<Int, Seas>()
        const val CELL = 32; const val BIG = 1900; const val LAKES = 520; const val SPOTS = 118
        fun cellKey(x: Int, z: Int) = (x.toLong() shl 32) or (z.toLong() and 0xffffffffL)
        private val who = listOf("Widow's", "Lantern", "Whale", "Glass", "Seven-Fathom", "Sleeping", "Gannet", "Old Mother", "Copper", "Moonless", "Drowned King's", "Patient", "Thistle", "Singing", "Far Lamp", "Silver", "Hollow", "Otter's", "Bellwether", "Saint's", "Long Look", "Ember", "Sorrow's", "Heron", "Blue Door", "Harrow", "Kettle", "Wandering", "Nightjar", "Salt Road", "Winter", "Marrow", "Candle", "Unfinished", "Tinker's", "Pale Horse", "Juniper", "Sixpenny", "Gallant", "Weaver's")
        fun seaName(s: Int, kind: Int): String { val a = who[Math.floorMod(Noise.hashInt(s, 3, 1, 77), who.size)]; return if (kind == Basin.LAKE) (if (s and 1 == 0) "$a Lake" else "Lake ${listOf("Amity", "Morrow", "Hush", "Verity", "Tarn", "Solace", "Winnow", "Bracken", "Ellery", "Fathom", "Perrin", "Isolde", "Quill", "Marigold", "Osric", "Nettle", "Halcyon", "Tansy", "Corbin", "Eventide", "Larch", "Philippa", "Dunnock", "Yarrow", "Temperance", "Oriel", "Sedge", "Clementine", "Merriment", "Vesper")[Math.floorMod(Noise.hashInt(s, 5, 2, 78), 30)]}") else if (kind == Basin.SEA) "the $a Sea" else "the $a ${if (s and 2 == 0) "Ocean" else "Deep"}" }
    }
}
