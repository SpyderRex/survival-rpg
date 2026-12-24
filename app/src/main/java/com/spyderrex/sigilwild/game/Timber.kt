package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A tree on its way down: everything that stood above the cut, turning about the stump. */
class Falling(val x: Float, val y: Float, val z: Float, val yaw: Float, val logs: Array<IntArray>, val crown: Array<IntArray>, val stop: Float, val tall: Float) {
    /** How far over it has leaned; and once down, how long it has lain there. */
    var a = 0.02f; var w = 0.12f; var down = -1f
}

/**
 * What holds trees up. Cut through a trunk and all that stood above it comes down, away from you; leaves with no branch left to hang
 * from fall too. Only what grew here counts: walls and roofs of logs that somebody built stay exactly where they were put.
 */
class Timber(private val g: Game) {
    val falling = java.util.concurrent.CopyOnWriteArrayList<Falling>()
    companion object {
        val trunk = BooleanArray(128).also { for (i in intArrayOf(B.LOG, B.PALE_LOG, B.STEM, B.CACTUS)) it[i] = true }
        val crown = BooleanArray(128).also { for (i in intArrayOf(B.LEAVES, B.VIOLET_LEAVES, B.BLOSSOM_LEAVES, B.CAP_RED, B.CAP_BLUE)) it[i] = true }
        /** How many steps from the wood a leaf can hang. */
        private const val HANG = 5
        private val SIDES = arrayOf(intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 1, 0), intArrayOf(0, -1, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, -1))
    }
    private fun wild(x: Int, y: Int, z: Int) = !g.isEdit(x, y, z)
    private fun wood(x: Int, y: Int, z: Int): Boolean { val id = g.world.get(x, y, z); return id > 0 && trunk[id] && wild(x, y, z) }
    /** Does this piece of trunk reach the ground, straight down through itself? */
    private fun rooted(x: Int, y: Int, z: Int): Boolean { var yy = y; while (yy > 0) { val id = g.world.get(x, yy - 1, z); if (id < 0) return true; if (trunk[id] && wild(x, yy - 1, z)) { yy--; continue }; return B.solid[id] && !crown[id] }; return true }

    /** A piece of trunk is gone from here. `by`: who cut it, so it falls the other way. `keep`: the town has the wood. */
    fun cut(x: Int, y: Int, z: Int, bx: Float, bz: Float, keep: Boolean = false) {
        // everything above that no longer stands on anything
        val seen = HashSet<Long>(); val logs = ArrayList<IntArray>(); val q = ArrayDeque<IntArray>()
        for (d in SIDES) q += intArrayOf(x + d[0], y + d[1], z + d[2]); for (dz in -1..1) for (dx in -1..1) if (dx != 0 || dz != 0) q += intArrayOf(x + dx, y + 1, z + dz)
        while (q.isNotEmpty() && logs.size < 90) { val c = q.removeFirst(); if (!seen.add(Game.pack(c[0], c[1], c[2])) || abs(c[0] - x) > 6 || abs(c[2] - z) > 6 || !wood(c[0], c[1], c[2]) || rooted(c[0], c[1], c[2])) continue
            logs += intArrayOf(c[0], c[1], c[2], g.world.get(c[0], c[1], c[2])); for (d in SIDES) q += intArrayOf(c[0] + d[0], c[1] + d[1], c[2] + d[2]); for (dz in -1..1) for (dx in -1..1) q += intArrayOf(c[0] + dx, c[1] + 1, c[2] + dz) }
        val gone = HashSet<Long>(); for (l in logs) gone += Game.pack(l[0], l[1], l[2])
        val top = logs.maxOfOrNull { it[1] } ?: y; val leaves = loose(x, (y + top) / 2, z, (top - y) / 2 + 6, gone)
        if (logs.isEmpty() && leaves.isEmpty()) return
        fall(x, y, z, logs, leaves, bx, bz, keep)
    }
    /** Leaves around here that hang from nothing. */
    private fun loose(x: Int, y: Int, z: Int, up: Int, gone: Set<Long>): List<IntArray> {
        val r = 11; val h = min(16, up + HANG); val n = 2 * r + 1; val m = 2 * h + 1; val step = ByteArray(n * n * m) { -1 }; val q = ArrayDeque<Int>()
        fun at(dx: Int, dy: Int, dz: Int) = ((dy + h) * n + dz + r) * n + dx + r
        val id = ByteArray(n * n * m); var any = false
        for (dy in -h..h) for (dz in -r..r) for (dx in -r..r) { val b = g.world.get(x + dx, y + dy, z + dz); if (b <= 0) continue; val k = at(dx, dy, dz)
            if (trunk[b] && Game.pack(x + dx, y + dy, z + dz) !in gone) { step[k] = 0; q += k } else if (crown[b]) { id[k] = b.toByte(); any = true } }
        if (!any) return emptyList()
        while (q.isNotEmpty()) { val k = q.removeFirst(); val s = step[k]; if (s >= HANG) continue; val dx = k % n - r; val dz = k / n % n - r; val dy = k / (n * n) - h
            for (ey in -1..1) for (ez in -1..1) for (ex in -1..1) { val a = dx + ex; val b = dy + ey; val c = dz + ez; if (abs(a) > r || abs(b) > h || abs(c) > r) continue; val o = at(a, b, c); if (id[o].toInt() != 0 && step[o] < 0) { step[o] = (s + 1).toByte(); q += o } } }
        val out = ArrayList<IntArray>(); val e = r - HANG
        for (dy in -h..h) for (dz in -e..e) for (dx in -e..e) { val k = at(dx, dy, dz); if (id[k].toInt() != 0 && step[k] < 0 && wild(x + dx, y + dy, z + dz)) out += intArrayOf(x + dx, y + dy, z + dz, id[k].toInt()) }
        return out
    }
    private fun fall(x: Int, y: Int, z: Int, logs: List<IntArray>, leaves: List<IntArray>, bx: Float, bz: Float, keep: Boolean) {
        for (l in logs) g.world.set(l[0], l[1], l[2], B.AIR); for (l in leaves) g.world.set(l[0], l[1], l[2], B.AIR)
        val n = logs.groupBy { it[3] }.mapValues { it.value.size }
        if (keep) { for ((id, k) in n) g.stockpile.add(id, k) }
        val low = logs.minOfOrNull { it[1] } ?: y; val far = g.dist2(x + 0.5f, z + 0.5f, g.player.x, g.player.z) > 60f * 60f
        if (far) { if (!keep) spill(x + 0.5f, low.toFloat(), z + 0.5f, 0f, 0f, logs, leaves); return }
        // away from whoever cut it, along one of the four ways the grain of the world runs
        val ax = x + 0.5f - bx; val az = z + 0.5f - bz; var k = if (abs(ax) > abs(az)) (if (ax > 0) 0 else 2) else (if (az > 0) 1 else 3); val tall = (logs.maxOfOrNull { it[1] } ?: low) - low + 1f
        // it leans the way it's cut, unless something solid stands right there
        fun blocked(q: Int): Boolean { val dx = intArrayOf(1, 0, -1, 0)[q]; val dz = intArrayOf(0, 1, 0, -1)[q]; for (d in 1..2) for (h in 1..3) { val b = g.world.get(x + dx * d, low + h, z + dz * d); if (b > 0 && B.solid[b] && !crown[b]) return true }; return false }
        if (logs.isNotEmpty() && blocked(k)) k = listOf((k + 1) % 4, (k + 3) % 4).firstOrNull { !blocked(it) } ?: k
        val dx = intArrayOf(1, 0, -1, 0)[k]; val dz = intArrayOf(0, 1, 0, -1)[k]; var stop = 1.75f
        for (d in 1..max(1, tall.toInt())) { val s = g.world.surfaceY(x + dx * d, z + dz * d) + 1f - low; stop = min(stop, atan2(d + 0.2f, s + 0.35f)) }
        // so many boxes and no more, however big the crown was
        val cr = if (leaves.size <= 64) leaves else leaves.filterIndexed { i, _ -> i * 64 / leaves.size != (i - 1) * 64 / leaves.size || i == 0 }
        fun turn(l: IntArray): IntArray { val ox = l[0] - x; val oz = l[2] - z; return intArrayOf(ox * dx + oz * dz, l[1] - low, -ox * dz + oz * dx, l[3]) }
        falling += Falling(x + 0.5f, low.toFloat(), z + 0.5f, k * (PI / 2).toFloat(), logs.map(::turn).toTypedArray(), cr.map(::turn).toTypedArray(), if (logs.isEmpty()) -1f else max(0.5f, stop), tall)
        if (logs.isNotEmpty()) { g.sound(Sfx.BREAK, x + 0.5f, z + 0.5f, 0.55f); if (!keep) g.tip("timber", "Timber! Cut through a trunk and the whole tree comes down, away from you. Walk along it to gather the logs.") }
        if (keep) kept += falling.last()
        real[falling.last()] = logs to leaves
    }
    private val kept = HashSet<Falling>(); private val real = HashMap<Falling, Pair<List<IntArray>, List<IntArray>>>()
    /** What's left once it's down: wood along the length of it, a few sticks, and whatever the crown was hiding. */
    private fun spill(x: Float, y: Float, z: Float, dx: Float, dz: Float, logs: List<IntArray>, leaves: List<IntArray>) {
        for ((id, l) in logs.groupBy { it[3] }) { val heaps = min(4, (l.size + 1) / 2).coerceAtLeast(1); var left = l.size
            for (h in 0 until heaps) { val n = if (h == heaps - 1) left else l.size / heaps; left -= n; if (n <= 0) continue; val d = (h + 0.6f) * l.size / heaps; lay(x + dx * d, y, z + dz * d, id, n) } }
        val f = leaves.size; val tall = logs.size.toFloat(); if (f == 0) return; val caps = leaves[0][3] == B.CAP_RED || leaves[0][3] == B.CAP_BLUE
        if (caps) lay(x + dx * tall, y, z + dz * tall, leaves[0][3], max(1, f / 3)) else { val s = f / 14 + (if (g.rnd.nextFloat() < 0.5f) 1 else 0); if (s > 0) lay(x + dx * tall * 0.9f, y, z + dz * tall * 0.9f, I.STICK, s) }
        if (leaves[0][3] == B.VIOLET_LEAVES && g.rnd.nextFloat() < 0.35f) lay(x + dx * tall, y, z + dz * tall, I.GLIMMER, 1)
    }
    private fun lay(x: Float, y: Float, z: Float, id: Int, n: Int) {
        var px = x; var pz = z; if (!g.world.ready(floor(px).toInt(), floor(pz).toInt())) { px = g.player.x; pz = g.player.z }
        g.drops.add(Drop(px, g.world.surfaceY(floor(px).toInt(), floor(pz).toInt()) + 1.3f, pz, id, n, 0).also { it.vy = 2.5f; it.found = true })
    }

    fun step(dt: Float) {
        for (f in falling) {
            if (f.down < 0f) {
                if (f.stop < 0f) { f.w += 9f * dt; f.a += f.w * dt; if (f.a > 5f || g.world.get(floor(f.x).toInt(), floor(f.y - f.a).toInt(), floor(f.z).toInt()) > 0 && f.a > 0.6f) crash(f) }      // only leaves: they come straight down
                else { f.w += (0.35f + sin(f.a) * 2.6f) * 7f / max(3.5f, f.tall) * dt * 1.35f; f.a += f.w * dt; if (f.a >= f.stop) { f.a = f.stop; crash(f) }
                    if (g.rnd.nextFloat() < dt * 22f && f.crown.isNotEmpty()) leaf(f, 0.6f) }
            } else { f.down += dt; if (f.down > 0.9f) falling.remove(f) }
        }
        sweep(dt)
    }
    /** Where a piece of it is now. */
    fun at(f: Falling, l: IntArray): FloatArray {
        val c = cos(f.yaw); val s = sin(f.yaw); if (f.stop < 0f) return floatArrayOf(f.x + l[0] * c - l[2] * s, f.y + l[1] + 0.5f - f.a, f.z + l[0] * s + l[2] * c)
        val h = l[1] + 0.5f; val u = l[0] * cos(f.a) + h * sin(f.a); val v = h * cos(f.a) - l[0] * sin(f.a); return floatArrayOf(f.x + u * c - l[2] * s, f.y + v, f.z + u * s + l[2] * c)
    }
    private fun tone(id: Int): Int = when (id) { B.LEAVES -> { val t = g.seasonTints; (0xFF shl 24) or ((0x4E * t[0]).toInt().coerceAtMost(255) shl 16) or ((0x86 * t[1]).toInt().coerceAtMost(255) shl 8) or (0x34 * t[2]).toInt().coerceAtMost(255) }; B.VIOLET_LEAVES -> 0xFF8A5AC8.toInt(); B.BLOSSOM_LEAVES -> 0xFFF2B4CC.toInt(); B.CAP_RED -> 0xFFC8483A.toInt(); B.CAP_BLUE -> 0xFF4A6AC8.toInt(); B.PALE_LOG -> 0xFFD8D0C0.toInt(); B.STEM -> 0xFFE0D4BC.toInt(); B.CACTUS -> 0xFF4E8A4A.toInt(); else -> 0xFF6E4E30.toInt() }
    fun color(id: Int): Long = tone(id).toLong() and 0xFFFFFFL
    private fun leaf(f: Falling, k: Float) { val l = f.crown[g.rnd.nextInt(f.crown.size)]; val p = at(f, l); g.particles.add(Particle(p[0] + g.rnd.nextFloat() - 0.5f, p[1], p[2] + g.rnd.nextFloat() - 0.5f, g.rnd.nextFloat() * 2 - 1, g.rnd.nextFloat() * 1.5f * k, g.rnd.nextFloat() * 2 - 1, 1.1f + g.rnd.nextFloat() * 0.9f, tone(l[3]), 0.09f, 2.6f)) }
    private fun crash(f: Falling) {
        f.down = 0f; val dx = cos(f.yaw); val dz = sin(f.yaw); val (logs, leaves) = real.remove(f) ?: (emptyList<IntArray>() to emptyList())
        val near = sqrt(g.dist2(f.x, f.z, g.player.x, g.player.z))
        if (g.particles.size < 500) repeat(min(46, f.crown.size)) { leaf(f, 1.8f) }
        if (logs.isNotEmpty()) {
            g.sound(Sfx.BREAK, f.x + dx * f.tall * 0.6f, f.z + dz * f.tall * 0.6f, 0.42f); g.sound(Sfx.BLOCK, f.x, f.z, 0.5f)
            for (k in 0 until min(14, f.logs.size * 2)) { val l = f.logs[k % f.logs.size]; val p = at(f, l); g.particles.add(Particle(p[0], p[1], p[2], g.rnd.nextFloat() * 3 - 1.5f, 1f + g.rnd.nextFloat() * 2, g.rnd.nextFloat() * 3 - 1.5f, 0.7f, 0xFFB8A88A.toInt(), 0.09f, 5f)) }
            // whatever was under it and ought to have known better
            for (m in g.mobs) { if (!m.type.hostile || m.dead) continue; val ex = m.x - f.x; val ez = m.z - f.z; val u = ex * dx + ez * dz; val v = abs(-ex * dz + ez * dx); if (u in 0.5f..f.tall + 1.5f && v < 1.3f && abs(m.y - f.y) < 3f) { val k = (8 + f.tall * 2).toInt(); m.hp -= k; m.hurt = 0.3f; g.pop(m.x, m.y + m.height + 0.2f, m.z, "$k timber!", 0xFFFFC070.toInt()); if (m.hp <= 0) g.kill(m) } }
            if (near < 14f) g.shake = max(g.shake, 0.35f)
        } else g.sound(Sfx.BLOCK, f.x, f.z, 1.5f)
        if (kept.remove(f)) return
        spill(f.x, f.y, f.z, dx, dz, logs, leaves)
    }

    // ------------------------------------------------------------------ trees somebody left hanging, before there was anything to bring them down
    private var tick = 3f; private val done = HashSet<Long>(); private var todo = ArrayDeque<IntArray>(); private var lastWorld: Any? = null
    private fun sweep(dt: Float) {
        tick -= dt; if (tick > 0f || falling.size > 2) return; tick = 0.4f
        if (lastWorld !== g.world) { lastWorld = g.world; done.clear(); todo.clear() }
        if (g.underground || g.deep.active) return
        if (todo.isNotEmpty()) { val c = todo.removeFirst(); if (g.world.ready(c[0] - 12, c[2] - 12) && g.world.ready(c[0] + 12, c[2] + 12) && g.world.ready(c[0] + 12, c[2] - 12) && g.world.ready(c[0] - 12, c[2] + 12) && g.world.get(c[0], c[1], c[2]) == B.AIR) cut(c[0], c[1], c[2], g.player.x, g.player.z); return }
        val px = floor(g.player.x / 16f).toInt(); val pz = floor(g.player.z / 16f).toInt()
        for (dz in -1..1) for (dx in -1..1) { val k = Chunk.key(px + dx, pz + dz); if (k in done || g.world.chunk(px + dx, pz + dz)?.generated != true) continue; done += k
            val e = g.world.edits[k] ?: continue
            for ((i, b) in e) { if (b.toInt() != B.AIR) continue; val x = (px + dx) * 16 + (i and 15); val z = (pz + dz) * 16 + ((i shr 4) and 15); val y = i shr 8; if (Chunk.idx(x and 15, y, z and 15) != i) continue
                val u = g.world.get(x, y + 1, z); if (u > 0 && (trunk[u] || crown[u]) && wild(x, y + 1, z) && (crown[u] || !rooted(x, y + 1, z)) && todo.size < 40 && todo.none { abs(it[0] - x) < 3 && abs(it[2] - z) < 3 }) todo += intArrayOf(x, y, z) }
            return }
    }
}
