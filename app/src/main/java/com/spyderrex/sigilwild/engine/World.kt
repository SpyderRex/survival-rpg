package com.spyderrex.sigilwild.engine

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.floor
import kotlin.math.min

/**
 * The endless world: chunks are generated and meshed on worker threads around the player.
 * Player edits are kept per chunk so the world remembers everything you change.
 */
class World(val seed: Int, val planet: Planet? = null) {
    val gen = WorldGen(seed, planet)
    private val chunks = ConcurrentHashMap<Long, Chunk>()
    /** The same chunks by place, for the thousands of lookups every frame makes: no hashing, and nothing thrown away afterwards. */
    private val near = java.util.concurrent.atomic.AtomicReferenceArray<Chunk?>(64 * 64)
    private fun slot(cx: Int, cz: Int) = (cz and 63) * 64 + (cx and 63)
    /** chunk key -> (local index -> block id) of every change ever made */
    val edits = ConcurrentHashMap<Long, Patch>()
    /** Finished meshes for the renderer to upload. */
    val meshOut = ConcurrentLinkedQueue<MeshData>()
    /** Chunk keys the renderer should drop. */
    val unloaded = ConcurrentLinkedQueue<Long>()

    @Volatile var radius = 4
    @Volatile var focusCx = 0; @Volatile var focusCz = 0
    /** Somewhere else that has to be ready too: the next stretch of water down, or up. Middle and reach, in chunks. */
    @Volatile var also: IntArray? = null
    private val pending = ConcurrentHashMap.newKeySet<Long>()
    private val seq = AtomicLong()

    private inner class Job(val key: Long, val mesh: Boolean, val urgent: Boolean, val look: Boolean = false, val again: Boolean = false) : Comparable<Job>, Runnable {
        val order = seq.incrementAndGet()
        fun dist(): Int { val dx = Chunk.keyX(key) - focusCx; val dz = Chunk.keyZ(key) - focusCz; val d = dx.toLong() * dx + dz.toLong() * dz; val a = also ?: return min(d, 1_000_000_000L).toInt(); val ex = Chunk.keyX(key) - a[0]; val ez = Chunk.keyZ(key) - a[1]; return min(min(d, ex.toLong() * ex + ez.toLong() * ez + 6), 1_000_000_000L).toInt() }
        override fun compareTo(other: Job): Int {
            if (look != other.look) return if (look) -1 else 1
            if (urgent != other.urgent) return if (urgent) -1 else 1
            if (again != other.again) return if (again) -1 else 1
            val d = dist().compareTo(other.dist())
            return if (d != 0) d else order.compareTo(other.order)
        }
        override fun run() {
            if (look) { try { val a = also; lookAround(focusCx, focusCz, radius); if (a != null) lookAround(a[0], a[1], a[2]); forget(a) } catch (e: Throwable) { lastError = e } finally { looking.set(false) }; return }
            if (again) { try { doAgain(key) } catch (e: Throwable) { lastError = e } finally { redoing.remove(key) }; return }
            try {
                if (mesh) doMesh(key) else doGenerate(key)
            } catch (e: Throwable) {
                lastError = e
            } finally { pending.remove(jobId(key, mesh)) }
        }
    }

    @Volatile var lastError: Throwable? = null
    private val workQueue = PriorityBlockingQueue<Runnable>()
    private val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 3)
    private val pool = java.util.concurrent.ThreadPoolExecutor(threads, threads, 30, java.util.concurrent.TimeUnit.SECONDS, workQueue) { r ->
        Thread(r, "world").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    }
    private val meshers = ThreadLocal.withInitial { Mesher(this) }

    private fun jobId(key: Long, mesh: Boolean) = if (mesh) key xor Long.MIN_VALUE else key

    fun chunk(cx: Int, cz: Int): Chunk? { val c = near.get(slot(cx, cz)); return if (c != null && c.cx == cx && c.cz == cz) c else null }
    fun chunkAt(x: Int, z: Int): Chunk? = chunk(x shr 4, z shr 4)
    fun loadedChunks(): Collection<Chunk> = chunks.values

    fun get(x: Int, y: Int, z: Int): Int {
        if (y < 0) return B.BEDROCK
        if (y >= Chunk.H) return B.AIR
        val c = chunkAt(x, z) ?: return -1
        if (!c.generated) return -1
        return c.get(x and 15, y, z and 15)
    }

    /** True if the column is generated (physics treats unloaded ground as solid). */
    fun ready(x: Int, z: Int): Boolean = chunkAt(x, z)?.generated == true

    /**
     * Set while somebody other than you is changing things: builders, road menders, doors swinging to. Nobody needs to see each block
     * the moment it lands, and drawing the land afresh is the dearest thing there is, so what they do is gathered up and drawn together.
     */
    @Volatile var calm = false
    inline fun <T> quietly(f: () -> T): T { val was = calm; calm = true; try { return f() } finally { calm = was } }
    private fun hold(c: Chunk, ms: Long) { val t = System.nanoTime() + ms * 1_000_000L; if (t < c.due) c.due = t }

    fun set(x: Int, y: Int, z: Int, id: Int): Boolean {
        if (y < 1 || y >= Chunk.H) return false
        val c = chunkAt(x, z) ?: return false
        if (!c.generated) return false
        val lx = x and 15; val lz = z and 15
        val old = c.get(lx, y, lz)
        if (old == id) return false
        c.setRaw(lx, y, lz, id)
        c.recomputeHeight(lx, lz)
        edits.getOrPut(c.cx.toLong() shl 32 or (c.cz.toLong() and 0xffffffffL)) { Patch() }[Chunk.idx(lx, y, lz)] = id.toByte()
        c.version++
        val quiet = calm; if (quiet) hold(c, 450L) else requestMesh(c, true)
        // neighbors: faces on the border, and light reaching across
        val lightChange = B.light[old] > 0 || B.light[id] > 0 || B.opaque[old] != B.opaque[id]
        val reach = if (lightChange) 15 else 1
        for (dz in -1..1) for (dx in -1..1) {
            if (dx == 0 && dz == 0) continue
            val near = (dx == -1 && lx < reach) || (dx == 1 && lx > 15 - reach) || dx == 0
            val nearZ = (dz == -1 && lz < reach) || (dz == 1 && lz > 15 - reach) || dz == 0
            if (!near || !nearZ) continue
            val n = chunk(c.cx + dx, c.cz + dz) ?: continue
            n.version++
            // a face on the border shows at once; light from further off can take its time
            val face = (dx == 0 || dx == -1 && lx == 0 || dx == 1 && lx == 15) && (dz == 0 || dz == -1 && lz == 0 || dz == 1 && lz == 15)
            if (quiet) hold(n, if (face) 450L else 2200L) else if (face) requestMesh(n, true) else hold(n, 160L)
        }
        return true
    }

    /** Rebuild every mesh (after a change to how the land is drawn). */
    fun remeshAll() { for (c in chunks.values) if (c.generated) { c.version++; requestMesh(c, false) } }

    private fun requestMesh(c: Chunk, urgent: Boolean) {
        val id = jobId(Chunk.key(c.cx, c.cz), true)
        if (pending.add(id)) pool.execute(Job(Chunk.key(c.cx, c.cz), true, urgent))
    }

    private fun left(key: Long): Boolean { val r = (radius + 3).toLong(); fun off(x: Int, z: Int, q: Long): Boolean { val dx = (Chunk.keyX(key) - x).toLong(); val dz = (Chunk.keyZ(key) - z).toLong(); return dx * dx + dz * dz > q * q }; val a = also; return off(focusCx, focusCz, r) && (a == null || off(a[0], a[1], a[2] + 3L)) }
    /** How many work on the land at once. */
    var hands = threads; set(v) { val k = v.coerceIn(1, threads); if (k == field) return; field = k; try { if (k < pool.corePoolSize) { pool.corePoolSize = k; pool.maximumPoolSize = k } else { pool.maximumPoolSize = k; pool.corePoolSize = k } } catch (_: Exception) {} }
    fun loaded(key: Long) = chunks.containsKey(key)
    private fun doGenerate(key: Long) {
        // made already, but something from far away took its place in the list for a moment: put it back
        chunks[key]?.let { if (it.generated) { near.set(slot(it.cx, it.cz), it); return } }
        if (left(key)) return      // you were on your way somewhere else before anybody got round to it
        val c = Chunk(Chunk.keyX(key), Chunk.keyZ(key))
        gen.generate(c)
        edits[key]?.let { m -> if (m.lay(c.blocks)) c.recomputeHeights() }
        c.generated = true
        chunks[key] = c; near.set(slot(c.cx, c.cz), c)
        // neighbors that were waiting on this one can now mesh
        for (dz in -1..1) for (dx in -1..1) chunk(c.cx + dx, c.cz + dz)?.let { if (it.generated) it.lightDirty++ }
    }

    private val redoing = ConcurrentHashMap.newKeySet<Long>()
    /** Something in the plan of this land has changed (a city has grown, a sea's come in): lays it out afresh, wherever it's loaded, and puts back everything you've done to it. */
    fun regen(x: Int, z: Int, r: Int) {
        for ((key, c) in chunks) { val ox = c.cx * 16 + 8 - x; val oz = c.cz * 16 + 8 - z; if (kotlin.math.abs(ox) > r + 8 || kotlin.math.abs(oz) > r + 8) continue
            if (redoing.add(key)) try { pool.execute(Job(key, false, false, false, true)) } catch (_: Exception) { redoing.remove(key) } }
    }
    val settling get() = redoing.isNotEmpty()
    private fun doAgain(key: Long) {
        val old = chunks[key] ?: return; if (!old.generated) return
        val c = Chunk(old.cx, old.cz); gen.generate(c)
        edits[key]?.let { m -> if (m.lay(c.blocks)) c.recomputeHeights() }
        c.version = old.version + 1; c.lightDirty = old.lightDirty; c.generated = true
        if (chunks[key] !== old) return
        chunks[key] = c; near.compareAndSet(slot(c.cx, c.cz), old, c)
        // anything done to the old one in the meantime
        edits[key]?.let { m -> if (m.lay(c.blocks)) { c.recomputeHeights(); c.version++ } }
        for (dz in -1..1) for (dx in -1..1) chunk(c.cx + dx, c.cz + dz)?.let { if (it.generated) it.lightDirty++ }
        requestMesh(c, false)
    }

    private fun doMesh(key: Long) {
        val c = chunks[key] ?: return
        if (!c.generated) return
        c.due = Long.MAX_VALUE
        val v = c.version
        val stamp = v * 1000 + (c.lightDirty and 0xff)
        if (c.meshedVersion == stamp || left(key)) return
        val m = meshers.get().build(c) ?: return
        c.meshedVersion = stamp
        meshOut.add(m)
    }

    private var scanAt = 0L; private var scanX = Int.MIN_VALUE; private var scanZ = 0; private var scanR = 0
    private fun surrounded(cx: Int, cz: Int): Boolean { for (dz in -1..1) for (dx in -1..1) if (chunk(cx + dx, cz + dz)?.generated != true) return false; return true }

    /** Call often with the player's position: queues generation/meshing near, drops chunks far away. */
    fun update(px: Float, pz: Float) {
        val pcx = floor(px / 16f).toInt(); val pcz = floor(pz / 16f).toInt()
        focusCx = pcx; focusCz = pcz
        val r = radius
        // a look around ten times a second is plenty (edits ask for their own redrawing)
        val now = System.nanoTime(); val moved = pcx != scanX || pcz != scanZ || r != scanR
        if (!moved && now - scanAt < 100_000_000L) return
        if (!looking.compareAndSet(false, true)) return
        scanAt = now; scanX = pcx; scanZ = pcz; scanR = r
        // the looking around is done by the same hands that do the work, never by the one drawing the picture
        try { pool.execute(Job(0L, false, false, true)) } catch (_: Exception) { looking.set(false) }
    }
    private val looking = java.util.concurrent.atomic.AtomicBoolean(false)
    private fun lookAround(pcx: Int, pcz: Int, r: Int) {
        val full = meshOut.size > 36      // there's no sense in drawing up more than anybody has time to hang
        for (dz in -(r + 1)..(r + 1)) for (dx in -(r + 1)..(r + 1)) {
            if (dx * dx + dz * dz > (r + 1) * (r + 1) + 1) continue
            val cx = pcx + dx; val cz = pcz + dz
            val key = Chunk.key(cx, cz)
            val c = chunk(cx, cz)
            if (c == null || !c.generated) {
                if (pending.add(jobId(key, false))) pool.execute(Job(key, false, false))
                continue
            }
            if (dx * dx + dz * dz > r * r + 1 || full) continue
            val stamp = c.version * 1000 + (c.lightDirty and 0xff)
            if (c.meshedVersion != stamp && (c.due == Long.MAX_VALUE || c.meshedVersion < 0 || System.nanoTime() >= c.due) && surrounded(cx, cz)) {
                val id = jobId(key, true)
                if (pending.add(id)) pool.execute(Job(key, true, false))
            }
        }
    }
    /** Unloads far chunks (edits are kept separately). */
    private fun forget(a: IntArray?) {
        val pcx = focusCx; val pcz = focusCz; val drop = radius + 3
        fun off(c: Chunk, x: Int, z: Int, r: Int): Boolean { val dx = (c.cx - x).toLong(); val dz = (c.cz - z).toLong(); return dx * dx + dz * dz > r.toLong() * r }
        for ((key, c) in chunks) {
            if (off(c, pcx, pcz, drop) && (a == null || off(c, a[0], a[1], a[2] + 3))) { chunks.remove(key); near.compareAndSet(slot(c.cx, c.cz), c, null); unloaded.add(key) }
        }
    }

    fun shutdown() { pool.shutdownNow() }

    /** Is there enough ground generated around the player to start? */
    fun readyAround(px: Float, pz: Float, r: Int = 1): Boolean {
        val pcx = floor(px / 16f).toInt(); val pcz = floor(pz / 16f).toInt()
        for (dz in -r..r) for (dx in -r..r) if (chunk(pcx + dx, pcz + dz)?.generated != true) return false
        return true
    }

    /** The top block of open water in this column, or -1 if it's dry (or frozen over). [surfaceY] is the ground under it. */
    fun waterY(x: Int, z: Int): Int {
        val c = chunkAt(x, z) ?: return -1; if (!c.generated) return -1
        val lx = x and 15; val lz = z and 15; var y = c.height[lz * 16 + lx] + 1
        if (!B.wet[c.get(lx, y, lz)]) return -1
        while (y < Chunk.H - 1 && B.wet[c.get(lx, y + 1, lz)]) y++
        return if (c.get(lx, y + 1, lz) == B.ICE) -1 else y
    }

    /** The ground (under any water). */
    fun surfaceY(x: Int, z: Int): Int {
        val c = chunkAt(x, z) ?: return gen.height(x, z)
        return c.height[(z and 15) * 16 + (x and 15)]
    }
}
