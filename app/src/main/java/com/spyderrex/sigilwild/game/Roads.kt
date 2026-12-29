package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Caches
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import com.spyderrex.sigilwild.engine.World
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A part of a city with a name of its own, a square in the middle of it, and something it's for. */
class Quarter(val name: String, val kind: Int, val x: Int, val z: Int, val since: Int)

/** A road or a street: where it runs, how high it lies, and how much of it has been laid. `pts` is x, z, height, and 1 where it crosses water. */
class Road(val a: Long, val b: Long, val wide: Int, val pts: IntArray, val name: String) {
    @Volatile var laid = 0; val n = pts.size / 4; val done get() = laid >= n; val street get() = wide < 2
    fun x(i: Int) = pts[i * 4]; fun z(i: Int) = pts[i * 4 + 1]; fun h(i: Int) = pts[i * 4 + 2]; fun wet(i: Int) = pts[i * 4 + 3] != 0
}

/**
 * How cities spread: quarter by quarter, with streets out to each; and the highways your people lay between one town and the next, over
 * rivers and through hills, a few paces at a time. Nobody asks you for anything, and nothing you built by hand is ever in the way.
 */
class Roads(private val g: Game) {
    val all = CopyOnWriteArrayList<Road>()
    /** Quarters by town. */
    val cities = ConcurrentHashMap<Long, CopyOnWriteArrayList<Quarter>>()
    /** Every square of ground that a road covers, laid or planned. */
    private val cells = ConcurrentHashMap.newKeySet<Long>()
    /** The ones laid so far. */
    private val paved = ConcurrentHashMap.newKeySet<Long>()
    private fun cell(x: Int, z: Int) = (x.toLong() shl 32) or (z.toLong() and 0xffffffffL)
    fun on(x: Int, z: Int) = !g.worlds.away && cells.contains(cell(x, z))
    /** Near enough to a road that its lamps keep the dark off. */
    fun lit(x: Float, z: Float): Boolean { if (g.worlds.away || cells.isEmpty()) return false; val cx = floor(x).toInt(); val cz = floor(z).toInt(); for (dz in -8..8 step 2) for (dx in -8..8 step 2) if (cells.contains(cell(cx + dx, cz + dz))) return true; return false }
    /** No tree grows in the middle of a road, or close enough to lean over it. */
    fun bare(x: Int, z: Int): Boolean { if (g.works.bare(x, z)) return true; if (cells.isEmpty()) return false; for (l in cities.values) for (q in l) { val dx = q.x - x; val dz = q.z - z; if (dx * dx + dz * dz < 17 * 17) return true }; for (dz in -3..3) for (dx in -3..3) if (cells.contains(cell(x + dx, z + dz))) return true; return false }
    fun mind(w: World) { val h = w.planet == null; w.gen.bare = if (h) ::bare else null; w.gen.paved = if (h) { x, z -> cells.contains(cell(x, z)) || g.works.clearOf(x, z) } else null }

    companion object {
        /** What each kind of quarter is for. */
        val kinds = listOf("Market" to setOf(Plan.SHOP, Plan.MARKET, Plan.TAVERN, Plan.CARAVAN, Plan.RIDDLEHALL), "Works" to setOf(Plan.WORKSHOP, Plan.FORGEHALL, Plan.STOREHOUSE, Plan.REACTOR, Plan.ARMORY),
            "Gardens" to setOf(Plan.PARK, Plan.FARM, Plan.PASTURE, Plan.GLASSHOUSE, Plan.HOSPITAL, Plan.SCHOOL), "Heights" to setOf(Plan.SKYTOWER, Plan.ARCOLOGY, Plan.OBSERVATORY, Plan.CLOCKTOWER, Plan.MAGLEV, Plan.ACADEMY), "Homes" to setOf(Plan.HOUSE, Plan.TALLHOUSE, Plan.CABIN, Plan.SHOP, Plan.PARK))
        private val names = listOf(listOf("Penny Row", "Silverside", "Barrow Market", "The Stalls", "Copper Cross"), listOf("The Works", "Anvil End", "Sparkside", "Hammergate", "The Foundry"), listOf("The Gardens", "Larkfield", "Applegate", "Greenmantle", "Meadowside"), listOf("The Heights", "Skyward", "Cloudgate", "High Lantern", "Starreach"), listOf("Lanternside", "Willow Lanes", "Nine Chimneys", "Kettle Hill", "Featherbed", "Candlewick"))
        const val FAR = 1500f
        private const val BLOCKED = 1e6f
    }

    // ------------------------------------------------------------------ which town
    private fun here() = Game.pack(g.homeX, g.homeY, g.homeZ)
    /** The quarters of the town in hand (it may have moved its Hearth a little since they were laid out). */
    fun quarters(key: Long = here()): List<Quarter> {
        cities[key]?.let { return it }
        val (x, _, z) = Game.unpack(key); val old = cities.entries.firstOrNull { (k, _) -> val (ox, _, oz) = Game.unpack(k); hypot((ox - x).toFloat(), (oz - z).toFloat()) < 60f } ?: return emptyList()
        cities.remove(old.key); cities[key] = old.value; return old.value
    }
    fun quarterAt(x: Float, z: Float): Quarter? { for (l in cities.values) for (q in l) if (g.dist2(q.x + 0.5f, q.z + 0.5f, x, z) < 30f * 30f) return q; return null }
    /** Where something would best be built: the quarter it belongs to, or the one with the most room. */
    fun quarterFor(p: Plan): List<Quarter> {
        val l = quarters(); if (l.isEmpty()) return emptyList()
        fun full(q: Quarter) = g.buildings.count { g.dist2(it.cx, it.cz, q.x.toFloat(), q.z.toFloat()) < 34f * 34f && it.plan.w > 1 }
        return l.sortedBy { full(it) * 3 - (if (p in kinds[it.kind].second) 14 else 0) }.take(4)
    }

    // ------------------------------------------------------------------ growing
    /** One day in the life of the town in hand: is it time for another quarter? */
    fun grow() {
        if (g.worlds.away || g.towns.stranger || !g.folk.on) return
        val lvl = Settlement.level(g); if (lvl < 4) return; val key = here(); val l = quarters(key); val big = g.buildings.count { it.plan.w > 2 }
        if (l.size >= min(8, (lvl - 3) * 2) || big < 12 + l.size * 5) return
        val kind = listOf(4, 0, 2, 3, 1, 4, 3, 0)[l.size]; val spot = spot(l) ?: return
        val used = cities.values.flatMap { c -> c.map { it.name } }.toSet(); val nm = names[kind].firstOrNull { it !in used } ?: names.flatten().firstOrNull { it !in used } ?: "New ${names[kind][l.size % names[kind].size]}"
        val q = Quarter(nm, kind, spot[0], spot[1], g.day); cities.getOrPut(key) { CopyOnWriteArrayList() }.add(q)
        g.folk.near(Plan.PLAZA, q.x, q.z, 7)?.let { g.folk.raise(Plan.PLAZA, it) }
        // a street out to it, from the Hearth or from a quarter it's closer to
        val from = l.filter { it !== q }.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), q.x.toFloat(), q.z.toFloat()) }?.takeIf { g.dist2(it.x.toFloat(), it.z.toFloat(), q.x.toFloat(), q.z.toFloat()) < g.dist2(g.homeX.toFloat(), g.homeZ.toFloat(), q.x.toFloat(), q.z.toFloat()) * 0.7f }
        plan(key, q.x.toLong() * 100003L + q.z, from?.x ?: g.homeX, from?.z ?: g.homeZ, q.x, q.z, 1, "the street to $nm")
        g.kin.tell("${g.townName()} has a new quarter: $nm."); if (!g.towns.elsewhere) { g.say("${g.townName()} is spreading: a new quarter, $nm."); g.sound(Sfx.CHIME); g.tip("quarter", "Your city has outgrown its middle. It will spread quarter by quarter, each with a square, a street out to it, and something it's best at. Your people lay all of it out themselves.") }
    }
    fun spot(have: List<Quarter>): IntArray? {
        val gen = g.world.gen; val turn = g.homeSeed % 8 * 0.3f
        for (ring in listOf(60f, 72f, 108f, 124f)) { var best: IntArray? = null; var bs = 1e9f
            for (k in 0 until 12) { val a = turn + k * 0.5236f; val x = g.homeX + (cos(a) * ring).roundToInt(); val z = g.homeZ + (sin(a) * ring).roundToInt()
                if (have.any { g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat()) < 46f * 46f }) continue
                if (g.towns.others.any { g.dist2(it.cx, it.cz, x.toFloat(), z.toFloat()) < 90f * 90f } || g.towns.free.values.any { g.dist2(it.town.cx, it.town.cz, x.toFloat(), z.toFloat()) < 80f * 80f }) continue
                if (gen.grottos.hill(x, z, 18f) || Sanctum.near(g.seed, x, z) != null || Dungeon.at(g.seed, x, z, gen) != null) continue
                val h = gen.height(x, z); if (h < 30 || gen.waterLevel(x, z) > 0) continue; var s = 0f; var bad = 0; for (dz in -20..20 step 8) for (dx in -20..20 step 8) { val q = gen.height(x + dx, z + dz); s += min(8, abs(q - h)); if (abs(q - h) > 5 || gen.waterLevel(x + dx, z + dz) > 0) bad++ }
                if (bad > 12) continue; if (s < bs) { bs = s; best = intArrayOf(x, z) } }
            if (best != null) return best }
        return null
    }

    // ------------------------------------------------------------------ highways
    private var tick = 5f; private var lay = 0f; @Volatile private var busy = false; private val failed = HashMap<Long, Int>()
    private fun link(a: Long, b: Long) = all.firstOrNull { !it.street && (it.a == a && it.b == b || it.a == b && it.b == a) }
    /** Can a cart get from here to there by finished road, through whatever towns lie between? */
    fun joined(a: Long, b: Long): Boolean { val seen = hashSetOf(a); val q = ArrayDeque(listOf(a)); while (q.isNotEmpty()) { val c = q.removeFirst(); if (c == b) return true; for (r in all) if (!r.street && r.done) { val o = if (r.a == c) r.b else if (r.b == c) r.a else continue; if (seen.add(o)) q += o } }; return false }
    fun joined(t: Town) = g.hasHome && !g.worlds.away && joined(here(), t.key)
    private fun reach(a: Long): Set<Long> { val seen = hashSetOf(a); val q = ArrayDeque(listOf(a)); while (q.isNotEmpty()) { val c = q.removeFirst(); for (r in all) if (!r.street) { val o = if (r.a == c) r.b else if (r.b == c) r.a else continue; if (seen.add(o)) q += o } }; return seen }
    /** The next two towns that ought to be joined: the nearest pair with no road, however roundabout, between them. */
    private fun want(): Triple<Triple<Long, String, IntArray>, Triple<Long, String, IntArray>, Float>? {
        val t = ArrayList<Triple<Long, String, IntArray>>(); if (g.hasHome && Settlement.level(g) >= 2 && g.folk.on) t += Triple(here(), g.townName(), intArrayOf(g.homeX, g.homeZ)); for (o in g.towns.others) if (o.level >= 2 && o.off == 0) t += Triple(o.key, o.name, intArrayOf(o.x, o.z))
        if (t.size < 2 || g.towns.others.none { it.level >= 3 } && Settlement.level(g) < 3) return null
        var best: Triple<Triple<Long, String, IntArray>, Triple<Long, String, IntArray>, Float>? = null
        for (i in t.indices) { val r = reach(t[i].first); for (j in i + 1 until t.size) { if (t[j].first in r || (failed[t[i].first xor t[j].first] ?: -99) > g.day - 6) continue; val d = hypot((t[i].third[0] - t[j].third[0]).toFloat(), (t[i].third[1] - t[j].third[1]).toFloat()); if (d < FAR && d < (best?.third ?: 1e9f)) best = Triple(t[i], t[j], d) } }
        return best
    }

    fun step(dt: Float) {
        if (g.worlds.away || g.deep.active || g.space.active || !g.started) return
        lay += dt; if (lay > 0.2f) { lay = 0f; work(); if (owed > 0) { val n = min(owed, 8); owed -= n; overnight(n); if (all.all { it.done }) owed = 0 } }
        tick -= dt; if (tick > 0f) return; tick = 4f
        val fixed = all.firstOrNull { !it.street && !live(it) }; if (fixed != null) rekey(fixed)
        if (busy || all.any { !it.done && !it.street }) return
        val w = want() ?: return; val (a, b, _) = w
        plan(a.first, b.first, a.third[0], a.third[1], b.third[0], b.third[1], 2, "the ${a.second} road to ${b.second}") { ok -> if (!ok) failed[a.first xor b.first] = g.day else { g.say("People from ${a.second} and ${b.second} are laying a road to join them."); g.kin.tell("Work begins on a road between ${a.second} and ${b.second}."); g.tip("road", "Your towns are building a road between them, on their own. Once it's done they share what they have, carriages run along it, you walk faster on it, and its lamps keep the dark off.") } }
    }
    private fun keys() = g.towns.others.map { it.key } + (if (g.hasHome || g.homeY > 0) listOf(here()) else emptyList())
    private fun live(r: Road): Boolean { val k = keys(); return r.a in k && r.b in k }
    /** A Hearth at one end of a road has been moved: it's still the same road. */
    private fun rekey(r: Road) {
        val k = keys(); fun fix(o: Long, i: Int): Long = if (o in k) o else k.minByOrNull { val (x, _, z) = Game.unpack(it); g.dist2(x.toFloat(), z.toFloat(), r.x(i).toFloat(), r.z(i).toFloat()) }?.takeIf { val (x, _, z) = Game.unpack(it); g.dist2(x.toFloat(), z.toFloat(), r.x(i).toFloat(), r.z(i).toFloat()) < 90f * 90f } ?: o
        val a = fix(r.a, 0); val b = fix(r.b, r.n - 1); if (a == r.a && b == r.b || a == b) return; val q = Road(a, b, r.wide, r.pts, r.name); q.laid = r.laid; all.remove(r); all.add(q)
    }

    /** A narrow road from a town to somewhere outside it. False if the road-finders are busy with something else. */
    fun spur(town: Long, to: Long, x0: Int, z0: Int, x1: Int, z1: Int, stop: Int, name: String, then: (Boolean) -> Unit): Boolean {
        if (busy || all.any { it.b == to }) return false
        // it stops at the gate
        val d = hypot((x1 - x0).toFloat(), (z1 - z0).toFloat()); val k = (d - stop) / d; plan(town, to, x0, z0, x0 + ((x1 - x0) * k).roundToInt(), z0 + ((z1 - z0) * k).roundToInt(), 1, name, then); return true
    }
    /** Finds the way in the background, then hands it to the people who'll lay it. */
    private fun plan(a: Long, b: Long, x0: Int, z0: Int, x1: Int, z1: Int, wide: Int, name: String, then: (Boolean) -> Unit = {}) {
        if (all.any { it.a == a && it.b == b }) return
        busy = true; val world = g.world
        val there = g.towns.buildings().toList()
        val go = { val walls = Cells(); for (q in there) { if (g.dist2(q.cx, q.cz, (x0 + x1) / 2f, (z0 + z1) / 2f) > (hypot((x1 - x0).toFloat(), (z1 - z0).toFloat()) + 220f).let { it * it }) continue; for (z in q.z - 2..q.z + q.plan.footD(q.rot) + 1) for (x in q.x - 2..q.x + q.plan.footW(q.rot) + 1) walls.add(cell(x, z)) }
            val r = runCatching { find(world, x0, z0, x1, z1, wide, walls) }.onFailure { trouble = it }.getOrNull()?.let { Road(a, b, wide, it, name) }; if (r != null && g.world === world) claim(r)
            g.post { q -> busy = false; if (r != null && q.world === world) { all.add(r); then(true) } else then(false) } }
        if (inline) go() else Thread({ go() }, "roads").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }
    /** For tests: do the thinking on the spot. */
    var inline = false; var trouble: Throwable? = null
    private fun claim(r: Road) { for (i in 0 until r.n) around(r, i) { x, z, _ -> cells.add(cell(x, z)) } }
    private inline fun around(r: Road, i: Int, f: (Int, Int, Boolean) -> Unit) { val w = r.wide; val lim = (w + 0.45f) * (w + 0.45f); val cx = r.x(i); val cz = r.z(i); for (dz in -w..w) for (dx in -w..w) { val d = dx * dx + dz * dz; if (d <= lim) f(cx + dx, cz + dz, d > (w - 0.6f) * (w - 0.6f)) } }

    /** Something here that a road has to go round. */
    private fun solid(w: World, x: Int, z: Int, walls: Cells): Boolean {
        if (walls.contains(cell(x, z))) return true; if (cells.contains(cell(x, z))) return false
        val m = w.edits[Chunk.key(x shr 4, z shr 4)] ?: return false; if (m.isEmpty()) return false; val h = w.gen.height(x, z)
        for (y in h - 1..min(Chunk.H - 1, h + 8)) { val b = m[Chunk.idx(x and 15, y, z and 15)] ?: continue; if (b.toInt() != B.AIR) return true }
        return false
    }
    private fun find(w: World, x0: Int, z0: Int, x1: Int, z1: Int, wide: Int, walls: Cells): IntArray? {
        val long = hypot((x1 - x0).toFloat(), (z1 - z0).toFloat()) > 150f; val s = if (wide >= 2 || long) 6 else 3; val pad = if (wide >= 2) 90 else if (long) 70 else 36; val ax = min(x0, x1) - pad; val az = min(z0, z1) - pad; val nx = (abs(x1 - x0) + pad * 2) / s + 1; val nz = (abs(z1 - z0) + pad * 2) / s + 1
        val gen = w.gen; val hh = ShortArray(nx * nz) { Short.MIN_VALUE }; val toll = FloatArray(nx * nz); val cost = FloatArray(nx * nz) { 1e9f }; val from = IntArray(nx * nz) { -1 }; val shut = BooleanArray(nx * nz)
        fun look(i: Int) { if (hh[i] != Short.MIN_VALUE) return; val x = ax + i % nx * s; val z = az + i / nx * s; val h = gen.height(x, z); val wl = gen.waterLevel(x, z); hh[i] = max(h, wl).toShort()
            var t = 0f; if (wl > 0) t += 5f; if (g.dist2(x.toFloat(), z.toFloat(), x0.toFloat(), z0.toFloat()) > 36f && g.dist2(x.toFloat(), z.toFloat(), x1.toFloat(), z1.toFloat()) > 36f) {
                if (cells.contains(cell(x, z))) t -= 0.55f
                if (gen.grottos.hill(x, z, 3f) || Sanctum.near(w.seed, x, z) != null || Dungeon.at(w.seed, x, z, gen) != null) t = BLOCKED
                else if (Caches.near(gen, x.toFloat(), z.toFloat(), 1) { g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat()) < 100f } != null) t += 40f
                loop@ for (dz in -wide..wide) for (dx in -wide..wide) if (solid(w, x + dx, z + dz, walls)) { t = BLOCKED; break@loop } }
            toll[i] = t }
        // nor between two of the places it looks at, through the corner of somebody's house
        val built = Cells(); walls.each { c -> built.add(cell((c shr 32).toInt() shr 4, c.toInt() shr 4)) }
        fun cuts(i: Int, j: Int): Boolean { val x = ax + i % nx * s; val z = az + i / nx * s; val dx = ax + j % nx * s - x; val dz = az + j / nx * s - z; if (!built.contains(cell(x shr 4, z shr 4)) && !built.contains(cell((x + dx) shr 4, (z + dz) shr 4))) return false
            for (t in 1 until s) { val px = x + (dx * t / s.toFloat()).roundToInt(); val pz = z + (dz * t / s.toFloat()).roundToInt(); for (oz in -wide..wide) for (ox in -wide..wide) if (walls.contains(cell(px + ox, pz + oz))) return true }; return false }
        // it can set out from anywhere near the one place, and arrive anywhere near the other: the middle of an old town is full of houses
        val N = nx * nz; val bx = (x1 - ax) / s; val bz = (z1 - az) / s; val near = if (wide >= 2 || long) 72f else 44f; val nearB = if (wide >= 2) 72f else 14f; var arrive = 1e9f; var b = -1
        val q = java.util.PriorityQueue<LongArray>(1024) { p, o -> p[0].compareTo(o[0]) }
        fun hope(j: Int) = hypot((j % nx - bx).toFloat(), (j / nx - bz).toFloat()) * 0.7f
        for (j in 0 until N) { val d = hypot((ax + j % nx * s - x0).toFloat(), (az + j / nx * s - z0).toFloat()); if (d > near) continue; look(j); if (toll[j] >= BLOCKED) continue; cost[j] = d / s * 2.1f; q.add(longArrayOf(((cost[j] + hope(j)) * 1000).toLong(), j.toLong())) }
        while (q.isNotEmpty()) { val i = q.poll()!![1].toInt(); if (shut[i]) continue; shut[i] = true; if (cost[i] >= arrive) break; val ix = i % nx; val iz = i / nx
            val left = hypot((ax + ix * s - x1).toFloat(), (az + iz * s - z1).toFloat()); if (left <= nearB && cost[i] + left / s * 2.1f < arrive) { arrive = cost[i] + left / s * 2.1f; b = i }
            for (dz in -1..1) for (dx in -1..1) { if (dx == 0 && dz == 0) continue; val jx = ix + dx; val jz = iz + dz; if (jx !in 0 until nx || jz !in 0 until nz) continue; val j = jz * nx + jx; if (shut[j]) continue; look(j); if (toll[j] >= BLOCKED || cuts(i, j)) continue
                val l = if (dx != 0 && dz != 0) 1.414f else 1f; val rise = abs(hh[j] - hh[i]) / (l * s); val c = cost[i] + l * (1f + max(-0.6f, toll[j]) + rise * 2.2f + (if (rise > 0.8f) 5f else 0f)); if (c < cost[j]) { cost[j] = c; from[j] = i; q.add(longArrayOf(((c + hope(j)) * 1000).toLong(), j.toLong())) } } }
        if (b < 0) { trouble = IllegalStateException("no way from $x0,$z0 to $x1,$z1"); return null }
        val nodes = ArrayList<FloatArray>(); var i = b; while (i >= 0) { nodes += floatArrayOf((ax + i % nx * s).toFloat(), (az + i / nx * s).toFloat()); i = from[i] }; nodes.reverse()
        // round the corners off
        repeat(3) { for (k in 1 until nodes.size - 1) { val p = nodes[k]; val mx = (nodes[k - 1][0] + nodes[k + 1][0] + p[0] * 2) / 4; val mz = (nodes[k - 1][1] + nodes[k + 1][1] + p[1] * 2) / 4; if (!(-wide..wide).any { d -> (-wide..wide).any { e -> solid(w, mx.roundToInt() + d, mz.roundToInt() + e, walls) } } && !(1..5).any { q -> listOf(nodes[k - 1], nodes[k + 1]).any { o -> val fx = (mx + (o[0] - mx) * q / 6f).roundToInt(); val fz = (mz + (o[1] - mz) * q / 6f).roundToInt(); (-wide..wide).any { d -> (-wide..wide).any { e -> walls.contains(cell(fx + d, fz + e)) } } } }) { p[0] = mx; p[1] = mz } } }
        // one point for every pace
        val xs = ArrayList<Int>(); val zs = ArrayList<Int>()
        for (k in 0 until nodes.size - 1) { val p = nodes[k]; val o = nodes[k + 1]; val l = max(1, hypot(o[0] - p[0], o[1] - p[1]).roundToInt()); for (t in 0 until l) { val x = (p[0] + (o[0] - p[0]) * t / l).roundToInt(); val z = (p[1] + (o[1] - p[1]) * t / l).roundToInt(); if (xs.isEmpty() || xs.last() != x || zs.last() != z) { xs += x; zs += z } } }
        // nobody paves over the Hearth: it starts, and stops, a few paces off
        val keep = xs.indices.filter { g.dist2(xs[it].toFloat(), zs[it].toFloat(), x0.toFloat(), z0.toFloat()) > 25f && g.dist2(xs[it].toFloat(), zs[it].toFloat(), x1.toFloat(), z1.toFloat()) > 25f }; if (keep.size < 6) { trouble = IllegalStateException("too short: ${xs.size}"); return null }
        val n = keep.size; val ground = FloatArray(n) { val x = xs[keep[it]]; val z = zs[keep[it]]; val wl = gen.waterLevel(x, z); if (wl > 0) wl + 2f else gen.height(x, z).toFloat() }; val wet = BooleanArray(n) { gen.waterLevel(xs[keep[it]], zs[keep[it]]) > 0 }
        // an even grade: cut through the humps, and up over the hollows
        val h = FloatArray(n) { k -> var sum = 0f; var c = 0; for (d in -5..5) { val e = k + d; if (e in 0 until n) { sum += ground[e]; c++ } }; sum / c }
        for (k in 0 until n) if (wet[k]) h[k] = max(h[k], ground[k])
        repeat(2) { for (k in 1 until n) h[k] = h[k].coerceIn(h[k - 1] - 0.45f, h[k - 1] + 0.45f); for (k in n - 2 downTo 0) h[k] = h[k].coerceIn(h[k + 1] - 0.45f, h[k + 1] + 0.45f) }
        for (k in 0 until n) if (wet[k]) h[k] = max(h[k], ground[k] - 1f)
        return IntArray(n * 4) { q2 -> val k = q2 / 4; when (q2 % 4) { 0 -> xs[keep[k]]; 1 -> zs[keep[k]]; 2 -> h[k].roundToInt().coerceIn(4, Chunk.H - 8); else -> if (wet[k]) 1 else 0 } }
    }

    // ------------------------------------------------------------------ laying it
    /** The next few paces. Quicker when nobody's watching. */
    private fun work() {
        if (g.raiding) return
        val r = all.firstOrNull { !it.done && it.street } ?: all.firstOrNull { !it.done } ?: return
        val near = g.dist2(r.x(r.laid).toFloat(), r.z(r.laid).toFloat(), g.player.x, g.player.z) < 70f * 70f
        repeat(if (near) 1 else 2) { if (!r.done) { pave(r, r.laid); r.laid++ } }
        if (near && g.rnd.nextFloat() < 0.5f) { val i = r.laid - 1; g.sound(Sfx.HAMMER, r.x(i).toFloat(), r.z(i).toFloat()); for (k in 0 until 4) g.particles.add(Particle(r.x(i) + g.rnd.nextFloat() * 3 - 1f, r.h(i) + 1.2f, r.z(i) + g.rnd.nextFloat() * 3 - 1f, g.rnd.nextFloat() - 0.5f, 1.2f, g.rnd.nextFloat() - 0.5f, 0.7f, 0xFFB8AC98.toInt(), 0.07f, 4f)) }
        if (r.done) finished(r)
    }
    /** So many days of road-building at once. */
    fun dawn(days: Int = 1) { if (inline) overnight(days * 400) else owed = min(4000, owed + days * 400) }
    /** The same, with nobody there to be in the way of. */
    fun pass() { overnight(400) }
    /** Paces still to be laid of what was done while nobody was looking: a few at a time, so that morning doesn't arrive all at once. */
    private var owed = 0
    private fun overnight(n: Int) { var left = n; for (r in all) while (left > 0 && !r.done && g.dist2(r.x(r.laid).toFloat(), r.z(r.laid).toFloat(), g.player.x, g.player.z) > 70f * 70f) { pave(r, r.laid); r.laid++; left--; if (r.done) finished(r) } }
    private fun finished(r: Road) { g.saveRequested = true; if (r.street) return; g.bump("roads_built"); g.sound(Sfx.QUEST); g.say("${r.name.replaceFirstChar { it.uppercase() }} is finished: ${r.n} paces of it."); g.kin.tell("${r.name.replaceFirstChar { it.uppercase() }} is finished, all ${r.n} paces of it."); g.gainXp(30) }
    private val style get() = g.towns.style
    private fun pave(r: Road, i: Int) {
        val h = r.h(i); val wet = r.wet(i); val f = g.folk; val top = if (r.street) B.POLISHED_STONE else B.STONE_BRICK; val gen = g.world.gen
        around(r, i) { x, z, edge ->
            // laid already by the last pace, or somebody's own work: leave it
            val first = i == 0 || g.dist2(r.x(i - 1).toFloat(), r.z(i - 1).toFloat(), x.toFloat(), z.toFloat()) > (r.wide + 0.45f) * (r.wide + 0.45f)
            if (first && !mine(x, z, h)) {
                paved.add(cell(x, z))
                val land = if (g.world.ready(x, z)) { var y = min(Chunk.H - 2, h + 1); while (y > 1 && !B.solid[max(0, g.world.get(x, y, z))]) y--; y } else gen.height(x, z)
                // clear the way over it
                val roof = max(h + 5, min(Chunk.H - 2, gen.height(x, z) + (if (gen.height(x, z) - h > 7) 0 else 5)))
                for (y in h + 1..(if (roof - h > 12) h + 5 else roof)) clear(x, y, z)
                f.lay(x, h, z, if (wet) (if (edge) B.STONE_BRICK else B.PLANKS) else if (edge) (if (r.street) B.COBBLE else B.POLISHED_STONE) else if (!r.street && (x + z) % 7 == 0) B.COBBLE else top)
                if (!wet) for (y in h - 1 downTo max(land + 1, h - 7)) f.lay(x, y, z, B.COBBLE)
                if (wet && edge) f.lay(x, h + 1, z, B.FENCE)
                if ((wet || h - land > 7) && i % 9 == 4 && x == r.x(i) && z == r.z(i)) for (y in h - 1 downTo max(2, gen.height(x, z))) f.lay(x, y, z, B.STONE_BRICK)
            } }
        // the middle is always open, even where the edge of the pace before put up a rail
        around(r, i) { x, z, edge -> if (!edge && paved.contains(cell(x, z))) g.world.edits[Chunk.key(x shr 4, z shr 4)]?.let { m -> for (y in h..h + 2) if (m[Chunk.idx(x and 15, y, z and 15)]?.toInt() == B.FENCE) f.lay(x, y, z, B.AIR) } }
        if (i % 13 == 6 && i < r.n - 4) lamp(r, i)
    }
    private fun lamp(r: Road, i: Int) {
        val j = min(r.n - 1, i + 2); var dx = (r.x(j) - r.x(i - 2)).toFloat(); var dz = (r.z(j) - r.z(i - 2)).toFloat(); val l = hypot(dx, dz); if (l < 0.1f) return; dx /= l; dz /= l; val s = if (i / 13 % 2 == 0) 1f else -1f; val o = r.wide + 1.4f
        val x = (r.x(i) - dz * s * o).roundToInt(); val z = (r.z(i) + dx * s * o).roundToInt(); if (cells.contains(cell(x, z)) || r.wet(i)) return; val h = r.h(i); if (mine(x, z, h) || g.towns.buildings().any { x in it.x - 1..it.x + it.plan.footW(it.rot) && z in it.z - 1..it.z + it.plan.footD(it.rot) }) return
        val land = if (g.world.ready(x, z)) g.world.surfaceY(x, z) else g.world.gen.height(x, z); if (abs(land - h) > 3) return; val f = g.folk; val bright = !r.street && g.stat("town_level") >= 5
        for (y in land + 1..h + 4) clear(x, y, z); f.lay(x, h, z, B.STONE_BRICK); for (y in h - 1 downTo max(land + 1, h - 3)) f.lay(x, y, z, B.COBBLE); f.lay(x, h + 1, z, if (bright) B.BRASS else B.FENCE); f.lay(x, h + 2, z, B.FENCE); f.lay(x, h + 3, z, if (bright) B.AETHER_LAMP else B.LANTERN)
    }
    /** Something somebody put here by hand, that isn't road. */
    private fun mine(x: Int, z: Int, h: Int): Boolean {
        if (paved.contains(cell(x, z))) return false; val m = g.world.edits[Chunk.key(x shr 4, z shr 4)] ?: return false; var any = false; var lamp = false; var post = false
        for (y in h..min(Chunk.H - 1, h + 5)) { val b = m[Chunk.idx(x and 15, y, z and 15)]?.toInt() ?: continue; if (b == B.AIR) continue; any = true; if (b == B.LANTERN || b == B.AETHER_LAMP) lamp = true else if (b == B.FENCE) post = true else if (b != B.STONE_BRICK && b != B.COBBLE && b != B.BRASS) return true }
        return any && !(lamp && post)      // a street lamp can be moved
    }
    internal fun clear(x: Int, y: Int, z: Int) {
        if (!g.world.ready(x, z)) { if (y <= g.world.gen.height(x, z) || g.world.edits[Chunk.key(x shr 4, z shr 4)]?.containsKey(Chunk.idx(x and 15, y, z and 15)) == true) g.folk.lay(x, y, z, B.AIR); return }
        val b = g.world.get(x, y, z); if (b <= 0) return; val grew = g.timber.timber(x, y, z, b); g.folk.lay(x, y, z, B.AIR); if (grew) g.timber.cut(x, y, z, x + 0.5f - g.rnd.nextInt(-1, 2), z + 0.2f, true)
    }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) {
        o.writeInt(1); val c = cities.toMap(); o.writeInt(c.size); for ((k, l) in c) { o.writeLong(k); val q = l.toList(); o.writeInt(q.size); for (e in q) { o.writeUTF(e.name); o.writeInt(e.kind); o.writeInt(e.x); o.writeInt(e.z); o.writeInt(e.since) } }
        val r = all.toList(); o.writeInt(r.size); for (e in r) { o.writeLong(e.a); o.writeLong(e.b); o.writeInt(e.wide); o.writeUTF(e.name); o.writeInt(e.laid); o.writeInt(e.n); var px = 0; var pz = 0; for (i in 0 until e.n) { if (i == 0) { o.writeInt(e.x(0)); o.writeInt(e.z(0)) } else { o.writeByte(e.x(i) - px); o.writeByte(e.z(i) - pz) }; px = e.x(i); pz = e.z(i); o.writeByte(e.h(i)); o.writeBoolean(e.wet(i)) } }
    }
    fun read(i: DataInputStream) {
        clear(); i.readInt(); repeat(i.readInt()) { val k = i.readLong(); val l = CopyOnWriteArrayList<Quarter>(); repeat(i.readInt()) { l.add(Quarter(i.readUTF(), i.readInt().coerceIn(0, 4), i.readInt(), i.readInt(), i.readInt())) }; cities[k] = l }
        repeat(i.readInt()) { val a = i.readLong(); val b = i.readLong(); val w = i.readInt(); val nm = i.readUTF(); val laid = i.readInt(); val n = i.readInt(); val p = IntArray(n * 4); var x = 0; var z = 0; for (k in 0 until n) { if (k == 0) { x = i.readInt(); z = i.readInt() } else { x += i.readByte(); z += i.readByte() }; p[k * 4] = x; p[k * 4 + 1] = z; p[k * 4 + 2] = i.readByte().toInt(); p[k * 4 + 3] = if (i.readBoolean()) 1 else 0 }; val r = Road(a, b, w, p, nm); r.laid = laid; all.add(r); claim(r); for (k in 0 until laid) around(r, k) { px, pz, _ -> paved.add(cell(px, pz)) } }
    }
    fun clear() { all.clear(); cities.clear(); cells.clear(); paved.clear(); failed.clear(); busy = false }
}
