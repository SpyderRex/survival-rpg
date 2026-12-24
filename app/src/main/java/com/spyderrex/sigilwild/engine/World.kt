package com.spyderrex.sigilwild.engine

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.floor

/**
 * The endless world: chunks are generated and meshed on worker threads around the player.
 * Player edits are kept per chunk so the world remembers everything you change.
 */
class World(val seed: Int, val planet: Planet? = null) {
    val gen = WorldGen(seed, planet)
    private val chunks = ConcurrentHashMap<Long, Chunk>()
    /** chunk key -> (local index -> block id) of every change ever made */
    val edits = ConcurrentHashMap<Long, ConcurrentHashMap<Int, Byte>>()
    /** Finished meshes for the renderer to upload. */
    val meshOut = ConcurrentLinkedQueue<MeshData>()
    /** Chunk keys the renderer should drop. */
    val unloaded = ConcurrentLinkedQueue<Long>()

    @Volatile var radius = 4
    @Volatile var focusCx = 0; @Volatile var focusCz = 0
    private val pending = ConcurrentHashMap.newKeySet<Long>()
    private val seq = AtomicLong()

    private inner class Job(val key: Long, val mesh: Boolean, val urgent: Boolean) : Comparable<Job>, Runnable {
        val order = seq.incrementAndGet()
        fun dist(): Int { val dx = Chunk.keyX(key) - focusCx; val dz = Chunk.keyZ(key) - focusCz; return dx * dx + dz * dz }
        override fun compareTo(other: Job): Int {
            if (urgent != other.urgent) return if (urgent) -1 else 1
            val d = dist().compareTo(other.dist())
            return if (d != 0) d else order.compareTo(other.order)
        }
        override fun run() {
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

    fun chunk(cx: Int, cz: Int): Chunk? = chunks[Chunk.key(cx, cz)]
    fun chunkAt(x: Int, z: Int): Chunk? = chunks[Chunk.key(x shr 4, z shr 4)]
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

    fun set(x: Int, y: Int, z: Int, id: Int): Boolean {
        if (y < 1 || y >= Chunk.H) return false
        val c = chunkAt(x, z) ?: return false
        if (!c.generated) return false
        val lx = x and 15; val lz = z and 15
        val old = c.get(lx, y, lz)
        if (old == id) return false
        c.setRaw(lx, y, lz, id)
        c.recomputeHeight(lx, lz)
        edits.getOrPut(c.cx.toLong() shl 32 or (c.cz.toLong() and 0xffffffffL)) { ConcurrentHashMap() }[Chunk.idx(lx, y, lz)] = id.toByte()
        c.version++
        requestMesh(c, true)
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
            requestMesh(n, true)
        }
        return true
    }

    /** Rebuild every mesh (after a change to how the land is drawn). */
    fun remeshAll() { for (c in chunks.values) if (c.generated) { c.version++; requestMesh(c, false) } }

    private fun requestMesh(c: Chunk, urgent: Boolean) {
        val id = jobId(Chunk.key(c.cx, c.cz), true)
        if (pending.add(id)) pool.execute(Job(Chunk.key(c.cx, c.cz), true, urgent))
    }

    private fun doGenerate(key: Long) {
        if (chunks[key]?.generated == true) return
        val c = Chunk(Chunk.keyX(key), Chunk.keyZ(key))
        gen.generate(c)
        edits[key]?.let { m -> for ((i, b) in m) c.blocks[i] = b; c.recomputeHeights() }
        c.generated = true
        chunks[key] = c
        // neighbors that were waiting on this one can now mesh
        for (dz in -1..1) for (dx in -1..1) chunk(c.cx + dx, c.cz + dz)?.let { if (it.generated) it.lightDirty++ }
    }

    private fun doMesh(key: Long) {
        val c = chunks[key] ?: return
        if (!c.generated) return
        val v = c.version
        val stamp = v * 1000 + (c.lightDirty and 0xff)
        if (c.meshedVersion == stamp) return
        val m = meshers.get().build(c) ?: return
        c.meshedVersion = stamp
        meshOut.add(m)
    }

    /** Call often with the player's position: queues generation/meshing near, drops chunks far away. */
    fun update(px: Float, pz: Float) {
        val pcx = floor(px / 16f).toInt(); val pcz = floor(pz / 16f).toInt()
        focusCx = pcx; focusCz = pcz
        val r = radius
        for (dz in -(r + 1)..(r + 1)) for (dx in -(r + 1)..(r + 1)) {
            if (dx * dx + dz * dz > (r + 1) * (r + 1) + 1) continue
            val cx = pcx + dx; val cz = pcz + dz
            val key = Chunk.key(cx, cz)
            val c = chunks[key]
            if (c == null || !c.generated) {
                if (pending.add(jobId(key, false))) pool.execute(Job(key, false, false))
                continue
            }
            if (dx * dx + dz * dz > r * r + 1) continue
            val stamp = c.version * 1000 + (c.lightDirty and 0xff)
            if (c.meshedVersion != stamp) {
                val id = jobId(key, true)
                if (pending.add(id)) pool.execute(Job(key, true, false))
            }
        }
        // unload far chunks (edits are kept separately)
        val drop = r + 3
        for ((key, c) in chunks) {
            val dx = c.cx - pcx; val dz = c.cz - pcz
            if (dx * dx + dz * dz > drop * drop) { chunks.remove(key); unloaded.add(key) }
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
        if (c.get(lx, y, lz) != B.WATER) return -1
        while (y < Chunk.H - 1 && c.get(lx, y + 1, lz) == B.WATER) y++
        return if (c.get(lx, y + 1, lz) == B.ICE) -1 else y
    }

    /** The ground (under any water). */
    fun surfaceY(x: Int, z: Int): Int {
        val c = chunkAt(x, z) ?: return gen.height(x, z)
        return c.height[(z and 15) * 16 + (x and 15)]
    }
}
