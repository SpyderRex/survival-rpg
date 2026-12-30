package com.spyderrex.sigilwild.engine

/**
 * Turns a chunk into GPU geometry: one quad per visible face, with corner ambient occlusion and
 * baked light (sky + block light flooded across chunk borders).
 *
 * Vertex = 12 bytes: ushort x16, y16, z16, tile | ubyte fade*32+normal*4+corner, ao(0..3), sky(0..15), block(0..15)
 */
/** The faces go: plain ground, things with holes in them, then the same two the other way about for caves nobody can see into from outside ([litQuads] on; plain again from [darkFrom]).
 * [solidQuads]: how many of the opaque faces, from the start, have no holes in them and never fade. */
class MeshData(val key: Long, val version: Int, val opaque: ByteArray, val opaqueQuads: Int, val trans: ByteArray, val transQuads: Int, val solidQuads: Int = 0, val litQuads: Int = opaqueQuads, val darkFrom: Int = opaqueQuads)

class Mesher(private val world: World) {
    companion object {
        /** Rounded land: natural ground and leaves have their corners and edges softened. */
        @Volatile var smooth = true
        const val BIAS = 64                   // positions are stored +4 blocks so softened corners can reach past the chunk edge
        private val SMOOTH = BooleanArray(256).also { a ->
            for (id in intArrayOf(B.GRASS, B.DIRT, B.STONE, B.SAND, B.SNOW, B.SNOW_GRASS, B.GRAVEL, B.CLAY, B.MUD, B.SANDSTONE, B.ASH, B.BASALT, B.MYCEL,
                B.COAL_ORE, B.IRON_ORE, B.AETHER_ORE, B.ICE, B.LEAVES, B.VIOLET_LEAVES, B.BLOSSOM_LEAVES, B.FARMLAND, B.CAP_RED, B.CAP_BLUE, B.EMBER_VENT, B.LAVA, B.DUST, B.FLESH, B.CORAL, B.STAR_ORE, B.CLOUD, B.BRAIN_CORAL, B.FIRE_CORAL, B.BLUE_CORAL, B.GLOW_CORAL, B.SPONGE, B.OOZE, B.SMOKER, B.OLD_BONE)) a[id] = true
        }
        const val M = 15                      // light margin around the chunk
        const val RW = 16 + 2 * M             // region width
        const val VB = 12                     // bytes per vertex
        private val DX = intArrayOf(1, -1, 0, 0, 0, 0)
        private val DY = intArrayOf(0, 0, 1, -1, 0, 0)
        private val DZ = intArrayOf(0, 0, 0, 0, 1, -1)
        // corners (LB, RB, RT, LT) seen from outside, per face
        private val CORN = arrayOf(
            intArrayOf(1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1),
            intArrayOf(0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0),
            intArrayOf(0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0),
            intArrayOf(0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1),
            intArrayOf(0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1),
            intArrayOf(1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0),
        )
    }

    // reused per job (one Mesher per worker thread)
    private val rb = ByteArray(RW * Chunk.H * RW)      // region blocks
    private val sky = ByteArray(RW * Chunk.H * RW)
    private val blk = ByteArray(RW * Chunk.H * RW)
    private val queue = IntArray(RW * Chunk.H * RW)
    private var out = ByteArray(1 shl 18); private var outN = 0; private var outQuads = 0
    private var sout = ByteArray(1 shl 18); private var soutN = 0
    private var dout = ByteArray(1 shl 15); private var doutN = 0; private var dsout = ByteArray(1 shl 15); private var dsoutN = 0; private var dark = false; private val seen = BooleanArray(RW * Chunk.H * RW)
    private var tout = ByteArray(1 shl 15); private var toutN = 0; private var toutQuads = 0

    private var top = 0; private var lim = Chunk.H; private val high = IntArray(RW * RW)
    private val aos = IntArray(4); private val sks = IntArray(4); private val bls = IntArray(4)
    /** The highest layer with anything in it, or [least] if that's as high. */
    private fun tallest(b: ByteArray, least: Int): Int { var i = b.size - 1; val end = (least + 1) * 256; while (i >= end) { if (b[i].toInt() != 0) return i / 256; i-- }; return least }
    private fun ri(x: Int, y: Int, z: Int) = (y * RW + z) * RW + x

    /** Returns null if the neighbors are not all generated yet. */
    fun build(c: Chunk): MeshData? {
        val version = c.version
        // ---- gather the region (chunk + margin) from up to 9 chunks
        val neigh = arrayOfNulls<Chunk>(9)
        for (dz in -1..1) for (dx in -1..1) {
            val n = world.chunk(c.cx + dx, c.cz + dz) ?: return null
            if (!n.generated) return null
            neigh[(dz + 1) * 3 + dx + 1] = n
        }
        // nothing above the highest thing standing anywhere round here needs looking at: it's sky
        top = 1; for (n in neigh) top = maxOf(top, tallest(n!!.blocks, top)); val fill = minOf(Chunk.H, top + 4)
        for (y in 0 until fill) for (ncz in 0..2) { val z0 = if (ncz == 0) 0 else if (ncz == 1) M else M + 16; val z1 = if (ncz == 0) M else if (ncz == 1) M + 16 else RW
            for (z in z0 until z1) { val lz = z - M - (ncz - 1) * 16; val src = (y * 16 + lz) * 16; val dst = ri(0, y, z)
                System.arraycopy(neigh[ncz * 3]!!.blocks, src + 16 - M, rb, dst, M); System.arraycopy(neigh[ncz * 3 + 1]!!.blocks, src, rb, dst + M, 16); System.arraycopy(neigh[ncz * 3 + 2]!!.blocks, src, rb, dst + M + 16, M) } }
        // sky: full above the column's top opaque block
        for (z in 0 until RW) for (x in 0 until RW) { val wx = x - M; val wz = z - M; val n = neigh[(if (wz < 0) 0 else if (wz >= 16) 2 else 1) * 3 + (if (wx < 0) 0 else if (wx >= 16) 2 else 1)]!!; high[z * RW + x] = n.height[(wz and 15) * 16 + (wx and 15)] }
        for (y in 0 until fill) { val o = y * RW * RW; for (k in 0 until RW * RW) sky[o + k] = if (y > high[k]) 15 else 0 }
        lim = fill
        computeLight(); reach(); doutN = 0; dsoutN = 0
        // ---- faces
        outN = 0; outQuads = 0; toutN = 0; toutQuads = 0; soutN = 0
        for (y in 0..minOf(top, Chunk.H - 1)) for (z in 0 until 16) for (x in 0 until 16) {
            val id = rb[ri(x + M, y, z + M)].toInt() and 255
            if (id == B.AIR) continue
            val d = B.def(id); dark = shut(x, y, z)
            when (d.shape) {
                Shape.CROSS, Shape.TORCH -> cross(x, y, z, d)
                Shape.FLAT -> flat(x, y, z, d)
                Shape.PROP -> prop(x, y, z, id)
                else -> cube(x, y, z, id, d)
            }
        }
        // solid ground first, then everything with holes in it
        val all = ByteArray(soutN + outN + doutN + dsoutN); System.arraycopy(sout, 0, all, 0, soutN); System.arraycopy(out, 0, all, soutN, outN); System.arraycopy(dout, 0, all, soutN + outN, doutN); System.arraycopy(dsout, 0, all, soutN + outN + doutN, dsoutN)
        return MeshData(Chunk.key(c.cx, c.cz), version, all, outQuads, tout.copyOf(toutN), toutQuads, soutN / (VB * 4), (soutN + outN) / (VB * 4), (soutN + outN + doutN) / (VB * 4))
    }

    private fun computeLight() {
        java.util.Arrays.fill(blk, 0, lim * RW * RW, 0)
        var qh = 0; var qt = 0
        // block light sources
        for (i in 0 until minOf(top + 1, Chunk.H) * RW * RW) {
            val l = B.light[rb[i].toInt() and 255]
            if (l > 0) { blk[i] = l.toByte(); queue[qt++] = i }
        }
        qt = flood(blk, 0, qt)
        // sky light: spread sideways and down from lit cells into shaded open cells
        qh = 0; qt = 0
        for (y in 1 until minOf(top + 2, Chunk.H - 1)) for (z in 1 until RW - 1) for (x in 1 until RW - 1) {
            val i = ri(x, y, z)
            if (sky[i].toInt() != 15) continue
            // only frontier cells next to a shaded open cell need to spread
            if (shadedOpen(i - 1) || shadedOpen(i + 1) || shadedOpen(i - RW) || shadedOpen(i + RW) || shadedOpen(i - RW * RW)) queue[qt++] = i
        }
        flood(sky, qh, qt)
    }

    /** Follows every opening in from the daylight, as far as it goes. Any hollow it never gets to is shut away underground. */
    private fun reach() {
        val n = lim * RW * RW; var qt = 0; val up = RW * RW
        for (i in 0 until n) { val l = sky[i] > 0; seen[i] = l; if (l) queue[qt++] = i }
        var qh = 0; fun go(j: Int) { if (!seen[j] && !B.opaque[rb[j].toInt() and 255]) { seen[j] = true; queue[qt++] = j } }
        while (qh < qt) { val i = queue[qh++]; val r = i % up; val x = r % RW; val z = r / RW
            if (x > 0) go(i - 1); if (x < RW - 1) go(i + 1); if (z > 0) go(i - RW); if (z < RW - 1) go(i + RW); if (i >= up) go(i - up); if (i + up < n) go(i + up) }
    }
    private fun shut(x: Int, y: Int, z: Int) = y in 0 until lim && !seen[ri(x + M, y, z + M)]
    private fun shadedOpen(i: Int) = sky[i].toInt() < 14 && !B.opaque[rb[i].toInt() and 255]

    private fun flood(arr: ByteArray, h0: Int, t0: Int): Int {
        var qh = h0; var qt = t0
        val n = queue.size
        while (qh != qt) {
            val i = queue[qh]; qh = (qh + 1) % n
            val l = arr[i].toInt() - 1
            if (l <= 0) continue
            val y = i / (RW * RW); val rem = i - y * RW * RW; val z = rem / RW; val x = rem - z * RW
            fun go(j: Int) {
                if (arr[j] >= l) return
                val b = rb[j].toInt() and 255
                if (B.opaque[b]) return
                arr[j] = l.toByte()
                queue[qt] = j; qt = (qt + 1) % n
            }
            if (x > 0) go(i - 1); if (x < RW - 1) go(i + 1)
            if (z > 0) go(i - RW); if (z < RW - 1) go(i + RW)
            if (y > 0) go(i - RW * RW); if (y < lim - 1) go(i + RW * RW)
        }
        return qt
    }

    private fun idAt(x: Int, y: Int, z: Int): Int = if (y < 0) B.BEDROCK else if (y >= lim) B.AIR else rb[ri(x + M, y, z + M)].toInt() and 255
    private fun opq(x: Int, y: Int, z: Int) = if (y < 0) true else if (y >= lim) false else B.opaque[rb[ri(x + M, y, z + M)].toInt() and 255]
    private fun skyAt(x: Int, y: Int, z: Int) = if (y >= lim) 15 else if (y < 0) 0 else sky[ri(x + M, y, z + M)].toInt()
    private fun blkAt(x: Int, y: Int, z: Int) = if (y >= lim || y < 0) 0 else blk[ri(x + M, y, z + M)].toInt()

    private fun visible(id: Int, n: Int, d: BlockDef): Boolean {
        if (n == B.AIR) return true
        if (B.opaque[n]) return false
        if (n == id) return false          // water-water, glass-glass, leaves-leaves
        if (d.translucent && B.def(n).translucent) return false
        return true
    }

    private fun cube(x: Int, y: Int, z: Int, id: Int, d: BlockDef) {
        val liquid = d.shape == Shape.LIQUID
        for (f in 0 until 6) {
            val nx = x + DX[f]; val ny = y + DY[f]; val nz = z + DZ[f]
            val nid = idAt(nx, ny, nz)
            if (!visible(id, nid, d)) continue
            if (liquid && (f == 3 && nid != B.AIR || B.wet[nid] || ny >= Chunk.H)) continue
            val tile = when (f) { 2 -> d.top; 3 -> d.bottom; else -> d.side }
            dark = shut(nx, ny, nz); val topDrop = liquid && !B.wet[idAt(x, y + 1, z)]
            emitFace(x, y, z, f, tile, d.translucent, if (topDrop) 14 else 16)
        }
    }

    /** How far under water this open spot is, in twos (0: it's dry). */
    private fun sunk(x: Int, y: Int, z: Int): Int { if (y < 0 || y >= Chunk.H || !B.wet[idAt(x, y, z)]) return 0; var n = 1; while (n < 30 && y + n < Chunk.H && B.wet[idAt(x, y + n, z)]) n++; return (n + 1) / 2 shl 4 }
    private fun emitFace(x: Int, y: Int, z: Int, f: Int, tile: Int, trans: Boolean, topH: Int) {
        val c = CORN[f]
        val nx = x + DX[f]; val ny = y + DY[f]; val nz = z + DZ[f]; val dp = if (trans) 0 else sunk(nx, ny, nz)
        // tangent axes for AO
        for (k in 0 until 4) {
            val cx = c[k * 3]; val cy = c[k * 3 + 1]; val cz = c[k * 3 + 2]
            val ux: Int; val uy: Int; val uz: Int; val vx: Int; val vy: Int; val vz: Int
            when (f) {
                0, 1 -> { ux = 0; uy = if (cy == 1) 1 else -1; uz = 0; vx = 0; vy = 0; vz = if (cz == 1) 1 else -1 }
                2, 3 -> { ux = if (cx == 1) 1 else -1; uy = 0; uz = 0; vx = 0; vy = 0; vz = if (cz == 1) 1 else -1 }
                else -> { ux = if (cx == 1) 1 else -1; uy = 0; uz = 0; vx = 0; vy = if (cy == 1) 1 else -1; vz = 0 }
            }
            val s1 = opq(nx + ux, ny + uy, nz + uz); val s2 = opq(nx + vx, ny + vy, nz + vz)
            val cc = opq(nx + ux + vx, ny + uy + vy, nz + uz + vz)
            aos[k] = if (s1 && s2) 0 else 3 - ((if (s1) 1 else 0) + (if (s2) 1 else 0) + (if (cc) 1 else 0))
            // smooth light: average the open cells around this corner
            var sSum = skyAt(nx, ny, nz); var bSum = blkAt(nx, ny, nz); var cnt = 1
            if (!s1) { sSum += skyAt(nx + ux, ny + uy, nz + uz); bSum += blkAt(nx + ux, ny + uy, nz + uz); cnt++ }
            if (!s2) { sSum += skyAt(nx + vx, ny + vy, nz + vz); bSum += blkAt(nx + vx, ny + vy, nz + vz); cnt++ }
            if (!cc && !(s1 && s2)) { sSum += skyAt(nx + ux + vx, ny + uy + vy, nz + uz + vz); bSum += blkAt(nx + ux + vx, ny + uy + vy, nz + uz + vz); cnt++ }
            sks[k] = sSum / cnt; bls[k] = bSum / cnt
        }
        // flip the diagonal so AO shading doesn't crease
        val rot = if (aos[0] + aos[2] < aos[1] + aos[3]) 1 else 0
        for (j in 0 until 4) {
            val k = (j + rot) % 4
            val px = (x + c[k * 3]) * 16
            val py = y * 16 + (if (c[k * 3 + 1] == 1) topH else 0)
            val pz = (z + c[k * 3 + 2]) * 16
            put(trans, px, py, pz, tile, f * 4 + k, aos[k], sks[k] or dp, bls[k])
        }
        if (trans) toutQuads++ else outQuads++
    }

    private fun cross(x: Int, y: Int, z: Int, d: BlockDef) {
        val s = skyAt(x, y, z) or sunk(x, y, z); val b = blkAt(x, y, z)
        val lo = 2; val hi = 14
        val pts = arrayOf(intArrayOf(lo, lo, hi, hi), intArrayOf(lo, hi, hi, lo))
        for (p in pts) {
            for (side in 0..1) {
                // corners: LB, RB, RT, LT
                val xs = if (side == 0) intArrayOf(p[0], p[2], p[2], p[0]) else intArrayOf(p[2], p[0], p[0], p[2])
                val zs = if (side == 0) intArrayOf(p[1], p[3], p[3], p[1]) else intArrayOf(p[3], p[1], p[1], p[3])
                val ys = intArrayOf(0, 0, 16, 16)
                for (k in 0 until 4) put(false, x * 16 + xs[k], y * 16 + ys[k], z * 16 + zs[k], d.top, 6 * 4 + k, 3, s, b)
                outQuads++
            }
        }
    }

    private fun flat(x: Int, y: Int, z: Int, d: BlockDef) {
        val h = if (d.id == B.BED) 8 else 1
        val s = maxOf(skyAt(x, y, z), skyAt(x, y + 1, z)); val b = maxOf(blkAt(x, y, z), blkAt(x, y + 1, z))
        val c = CORN[2]
        for (k in 0 until 4) put(false, (x + c[k * 3]) * 16, y * 16 + h, (z + c[k * 3 + 2]) * 16, d.top, 2 * 4 + k, 3, s, b)
        outQuads++
        for (f in intArrayOf(0, 1, 4, 5)) {
            if (opq(x + DX[f], y, z + DZ[f])) continue
            val cf = CORN[f]
            for (k in 0 until 4) put(false, (x + cf[k * 3]) * 16, y * 16 + (if (cf[k * 3 + 1] == 1) h else 0), (z + cf[k * 3 + 2]) * 16, d.side, f * 4 + k, 3, s, b)
            outQuads++
        }
    }

    // ---- things with a shape of their own: a handful of boxes, turned to face the open side
    private fun solidAt(x: Int, y: Int, z: Int): Boolean { val i = idAt(x, y, z); return B.solid[i] }
    private fun propTurn(x: Int, y: Int, z: Int, id: Int): Int = when (Props.turn[id]) {
        1 -> { fun s(a: Int, b: Int): Int { val n = idAt(x + a, y, z + b); return if (n == id) 2 else if (B.opaque[n]) 3 else if (B.solid[n]) 2 else 0 }
            if (s(0, -1) + s(0, 1) > s(-1, 0) + s(1, 0)) 1 else 0 }
        2 -> if (opq(x, y, z - 1)) 0 else if (opq(x - 1, y, z)) 3 else if (opq(x, y, z + 1)) 2 else if (opq(x + 1, y, z)) 1 else 0
        else -> { var best = 0; var bs = -9
            // turn 0 faces +z, 1 faces -x, 2 faces -z, 3 faces +x
            for (t in 0..3) { val fx = if (t == 1) -1 else if (t == 3) 1 else 0; val fz = if (t == 0) 1 else if (t == 2) -1 else 0
                val k = (if (opq(x + fx, y, z + fz)) -4 else if (solidAt(x + fx, y, z + fz)) -1 else 0) + (if (opq(x - fx, y, z - fz)) 2 else 0) + (if (opq(x + fx * 2, y, z + fz * 2) && kotlin.math.abs(fx * 2) + kotlin.math.abs(fz * 2) <= 2) -1 else 0)
                if (k > bs) { bs = k; best = t } }
            best }
    }

    private fun prop(x: Int, y: Int, z: Int, id: Int) {
        val t = propTurn(x, y, z, id)
        val s = maxOf(skyAt(x, y, z), skyAt(x, y + 1, z)) or sunk(x, y + 1, z); val b = maxOf(blkAt(x, y, z), blkAt(x, y + 1, z))
        val fade = if (Fade.block[id]) 1 else 0
        Props.boxes[id]?.let { for (q in it) box(x, y, z, q, t, s, b, fade) }
        if (id == B.FENCE) {
            // rails reach out to whatever they can hold on to
            for (k in 0..3) { val dx = if (k == 0) 1 else if (k == 1) -1 else 0; val dz = if (k == 2) 1 else if (k == 3) -1 else 0
                val n = idAt(x + dx, y, z + dz); if (n != B.FENCE && n != B.GATE && n != B.GATE_OPEN && !B.opaque[n]) continue
                for (h in intArrayOf(5, 11)) box(x, y, z, Props.Box(if (dx > 0) 10 else if (dx < 0) 0 else 7, h, if (dz > 0) 10 else if (dz < 0) 0 else 7, if (dx > 0) 16 else if (dx < 0) 6 else 9, h + 2, if (dz > 0) 16 else if (dz < 0) 6 else 9, T.PLANKS), 0, s, b, fade) }
        }
        val fl = Props.flame[id]
        if (fl >= 0) {
            for (p in 0..1) for (side in 0..1) {
                val x0 = if (side == 0) 3 else 13; val x1 = 16 - x0
                val z0 = if (p == 0) x0 else 16 - x0; val z1 = 16 - z0
                for (k in 0 until 4) { val r = k == 1 || k == 2; val u = k >= 2
                    raw((x * 16) + (if (r) x1 else x0), y * 16 + fl + (if (u) 14 else 0), (z * 16) + (if (r) z1 else z0), T.CAMPFIRE, 6 * 4 + k, 3, s, 15, 0) }
                outQuads++
            }
        }
    }

    private fun box(x: Int, y: Int, z: Int, q: Props.Box, turn: Int, s: Int, b: Int, fade: Int) {
        var x0 = q.x0; var x1 = q.x1; var z0 = q.z0; var z1 = q.z1
        repeat(turn) { val a0 = 16 - z1; val a1 = 16 - z0; val c0 = x0; val c1 = x1; x0 = a0; x1 = a1; z0 = c0; z1 = c1 }
        val w = x1 - x0; val h = q.y1 - q.y0; val dp = z1 - z0
        for (f in 0 until 6) {
            if (f == 3 && q.y0 <= 0) continue        // never seen from below
            val c = CORN[f]
            val tile = if (f == 2) q.top else q.side
            val uw = if (f < 2) dp else w; val uh = if (f == 2 || f == 3) dp else h
            // texture keeps its grain: small boxes show a small piece of it
            val tl = tile or ((if (uw >= 16) 0 else uw) shl 8) or ((if (uh >= 16) 0 else uh) shl 12)
            for (k in 0 until 4) {
                val lo = c[k * 3 + 1] == 0
                raw(x * 16 + (if (c[k * 3] == 1) x1 else x0), y * 16 + (if (lo) q.y0 else q.y1), z * 16 + (if (c[k * 3 + 2] == 1) z1 else z0), tl, f * 4 + k, if (f != 2 && lo && q.y0 <= 1) 2 else 3, s, b, fade)
            }
            outQuads++
        }
    }

    private fun raw(px: Int, py: Int, pz: Int, tile: Int, info: Int, ao: Int, s: Int, b: Int, fade: Int) {
        if (dark) { if (doutN + VB > dout.size) dout = dout.copyOf(dout.size * 2); write(dout, doutN, px + BIAS, py + BIAS, pz + BIAS, tile, info, ao, s, b); dout[doutN + 8] = (info or (fade shl 5)).toByte(); doutN += VB; return }
        if (outN + VB > out.size) out = out.copyOf(out.size * 2)
        write(out, outN, px + BIAS, py + BIAS, pz + BIAS, tile, info, ao, s, b)
        out[outN + 8] = (info or (fade shl 5)).toByte(); outN += VB
    }

    /**
     * Where a corner of the voxel lattice really sits. Each corner looks at the 8 cells around it: on a flat
     * floor or wall it stays put; at an edge or corner of natural ground it is drawn toward the solid cells,
     * which rounds hills, softens cliffs and turns trees into round crowns. Next to anything built it never moves,
     * so walls and floors stay true. Every face sharing the corner gets the same answer, so there are no gaps.
     */
    private var offX = 0; private var offY = 0; private var offZ = 0
    private fun soften(lx: Int, ly: Int, lz: Int) {
        offX = 0; offY = 0; offZ = 0
        if (!smooth || ly <= 1 || ly >= Chunk.H - 1) return
        var n = 0; var sx = 0; var sy = 0; var sz = 0
        var allX = 0; var allY = 0; var allZ = 0
        for (dy in -1..0) for (dz in -1..0) for (dx in -1..0) {
            val id = idAt(lx + dx, ly + dy, lz + dz)
            if (id <= 0) continue
            if (SMOOTH[id]) { n++; val ux = dx * 2 + 1; val uy = dy * 2 + 1; val uz = dz * 2 + 1; sx += ux; sy += uy; sz += uz; allX = allX or (if (ux > 0) 1 else 2); allY = allY or (if (uy > 0) 1 else 2); allZ = allZ or (if (uz > 0) 1 else 2) }
            else if (B.opaque[id] || B.solid[id]) return
        }
        if (n == 0 || n == 8) return
        if (n == 4 && (allX != 3 || allY != 3 || allZ != 3)) return     // a flat floor, ceiling or wall stays flat
        // centroid of the solid cells, in half-blocks; pulled half way: 16ths = sx/n * 0.5 * 16 * 0.5
        offX = (sx * 7 / n); offY = (sy * 7 / n); offZ = (sz * 7 / n)
    }

    private fun put(trans: Boolean, px0: Int, py0: Int, pz0: Int, tile: Int, info: Int, ao: Int, s: Int, b: Int) {
        var px = px0; var py = py0; var pz = pz0
        if (smooth) { soften(Math.floorDiv(px + 8, 16), Math.floorDiv(py + 8, 16), Math.floorDiv(pz + 8, 16)); px += offX; py += offY; pz += offZ }
        px += BIAS; py += BIAS; pz += BIAS
        if (trans) {
            if (toutN + VB > tout.size) tout = tout.copyOf(tout.size * 2)
            write(tout, toutN, px, py, pz, tile, info, ao, s, b); toutN += VB
        } else if (Fade.whole[tile and 255] && (info shr 2) != 6) {
            if (dark) { if (dsoutN + VB > dsout.size) dsout = dsout.copyOf(dsout.size * 2); write(dsout, dsoutN, px, py, pz, tile, info, ao, s, b); dsoutN += VB; return }
            if (soutN + VB > sout.size) sout = sout.copyOf(sout.size * 2)
            write(sout, soutN, px, py, pz, tile, info, ao, s, b); soutN += VB
        } else {
            if (dark) { if (doutN + VB > dout.size) dout = dout.copyOf(dout.size * 2); write(dout, doutN, px, py, pz, tile, info, ao, s, b); doutN += VB; return }
            if (outN + VB > out.size) out = out.copyOf(out.size * 2)
            write(out, outN, px, py, pz, tile, info, ao, s, b); outN += VB
        }
    }

    private fun write(a: ByteArray, o: Int, px: Int, py: Int, pz: Int, tile: Int, info: Int, ao: Int, s: Int, b: Int) {
        a[o] = px.toByte(); a[o + 1] = (px shr 8).toByte()
        a[o + 2] = py.toByte(); a[o + 3] = (py shr 8).toByte()
        a[o + 4] = pz.toByte(); a[o + 5] = (pz shr 8).toByte()
        a[o + 6] = tile.toByte(); a[o + 7] = (tile shr 8).toByte()
        a[o + 8] = (info or (Fade.tile[tile and 255].toInt() shl 5)).toByte(); a[o + 9] = ao.toByte(); a[o + 10] = s.toByte(); a[o + 11] = b.toByte()
    }
}
