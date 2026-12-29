package com.spyderrex.sigilwild.engine

import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * The map of everywhere you've been. The world has no edge, and neither has this, so it can't all be lying open on the table: it's kept
 * in sheets of 256 blocks a side, folded up small, and only the few you're looking at or walking through are unfolded.
 * Colors are the sixteen-bit kind (565), and nought is somewhere you haven't been.
 */
class Chart {
    companion object {
        const val SIDE = 256; private const val OPEN = 14; const val MAGIC = 0x4D415032; private const val BLANK = 0x0862
        fun pack(c: Int): Short { val v = ((c shr 8) and 0xF800) or ((c shr 5) and 0x7E0) or ((c shr 3) and 0x1F); return (if (v == 0) 0x0841 else v).toShort() }
        fun argb(s: Short): Int { val v = s.toInt() and 0xFFFF; return if (v == 0) 0xFF0A0C10.toInt() else (0xFF shl 24) or (((v shr 11) and 31) * 255 / 31 shl 16) or (((v shr 5) and 63) * 255 / 63 shl 8) or ((v and 31) * 255 / 31) }
    }
    private class Sheet(val rx: Int, val rz: Int) {
        val has = LongArray(4); @Volatile var open: ShortArray? = null; var folded: ByteArray? = null; var small: ByteArray? = null; var fresh = false; var turn = 0; @Volatile var used = 0L
        fun knows(i: Int) = has[i shr 6] ushr i and 1L != 0L
    }
    private val sheets = ConcurrentHashMap<Long, Sheet>(); private val clock = java.util.concurrent.atomic.AtomicLong()
    /** How many pieces of land are on it. */
    @Volatile var size = 0; private set
    /** Goes up whenever anything's drawn on it. */
    @Volatile var stamp = 0
    fun clear() { sheets.clear(); size = 0; stamp++ }
    fun isEmpty() = size == 0

    private fun sheet(cx: Int, cz: Int) = sheets[Chunk.key(cx shr 4, cz shr 4)]
    private fun spot(cx: Int, cz: Int) = (cz and 15) * 16 + (cx and 15)
    fun knows(cx: Int, cz: Int): Boolean = sheet(cx, cz)?.knows(spot(cx, cz)) == true
    fun knowsAt(x: Int, z: Int) = knows(x shr 4, z shr 4)

    private fun squeeze(raw: ShortArray): ByteArray { val b = ByteArray(raw.size * 2); for (i in raw.indices) { b[i * 2] = raw[i].toByte(); b[i * 2 + 1] = (raw[i].toInt() shr 8).toByte() }
        val d = Deflater(3); try { d.setInput(b); d.finish(); var o = ByteArray(b.size / 6 + 256); var n = 0; while (!d.finished()) { if (n == o.size) o = o.copyOf(o.size * 2); n += d.deflate(o, n, o.size - n) }; return o.copyOf(n) } finally { d.end() } }
    private fun spread(z: ByteArray, count: Int): ShortArray { val b = ByteArray(count * 2); val i = Inflater(); try { i.setInput(z); var n = 0; while (n < b.size) { val k = i.inflate(b, n, b.size - n); if (k <= 0) break; n += k } } catch (_: Exception) {} finally { i.end() }
        return ShortArray(count) { k -> ((b[k * 2].toInt() and 255) or (b[k * 2 + 1].toInt() shl 8)).toShort() } }
    /** Every fourth block each way: what a sheet looks like from far off. */
    private fun lessen(raw: ShortArray) = ShortArray(64 * 64) { i -> raw[(i shr 6) * 4 * SIDE + (i and 63) * 4] }
    /** (Call holding the sheet.) */
    private fun unfold(s: Sheet): ShortArray { s.used = clock.incrementAndGet(); return s.open ?: (s.folded?.let { spread(it, SIDE * SIDE) } ?: ShortArray(SIDE * SIDE)).also { s.open = it } }

    /** Draws one piece of land, 256 colors, row by row. */
    fun put(cx: Int, cz: Int, cols: ShortArray, off: Int = 0) {
        val s = sheets.getOrPut(Chunk.key(cx shr 4, cz shr 4)) { Sheet(cx shr 4, cz shr 4) }; val i = spot(cx, cz)
        synchronized(s) { val o = unfold(s); val x0 = (cx and 15) * 16; val z0 = (cz and 15) * 16; for (z in 0 until 16) System.arraycopy(cols, off + z * 16, o, (z0 + z) * SIDE + x0, 16)
            s.fresh = true; s.turn++; if (!s.knows(i)) { s.has[i shr 6] = s.has[i shr 6] or (1L shl i); synchronized(this) { size++ } } }
        stamp++
    }
    /** One piece of land as it's drawn, or null. */
    fun take(cx: Int, cz: Int): ShortArray? { val s = sheet(cx, cz) ?: return null; if (!s.knows(spot(cx, cz))) return null; val r = ShortArray(256)
        synchronized(s) { val o = unfold(s); val x0 = (cx and 15) * 16; val z0 = (cz and 15) * 16; for (z in 0 until 16) System.arraycopy(o, (z0 + z) * SIDE + x0, r, z * 16, 16) }; return r }

    /**
     * A picture of part of it: [w] by [h] dots, a dot for every [step] blocks (a power of two), with the corner at x0, z0.
     * Somewhere you haven't been comes out nearly black.
     */
    fun picture(x0: Int, z0: Int, w: Int, h: Int, step: Int, out: ShortArray = ShortArray(w * h)): ShortArray {
        java.util.Arrays.fill(out, 0, w * h, BLANK.toShort()); val far = step >= 4; val rx1 = Math.floorDiv(x0 + w * step - 1, SIDE); val rz1 = Math.floorDiv(z0 + h * step - 1, SIDE)
        fun one(s: Sheet) {
            val bx = s.rx * SIDE; val bz = s.rz * SIDE; if (s.rx > rx1 || s.rz > rz1 || bx + SIDE <= x0 || bz + SIDE <= z0) return
            val src: ShortArray; val per: Int; val side: Int
            if (far) { per = 4; side = 64; src = synchronized(s) { s.open?.let { lessen(it) } ?: s.small?.let { spread(it, 64 * 64) } ?: lessen(unfold(s)) } } else { per = 1; side = SIDE; src = synchronized(s) { unfold(s) } }
            val i0 = kotlin.math.max(0, Math.floorDiv(bx - x0 + step - 1, step)); val j0 = kotlin.math.max(0, Math.floorDiv(bz - z0 + step - 1, step)); val i1 = kotlin.math.min(w - 1, Math.floorDiv(bx + SIDE - 1 - x0, step)); val j1 = kotlin.math.min(h - 1, Math.floorDiv(bz + SIDE - 1 - z0, step))
            for (j in j0..j1) { val row = ((z0 + j * step - bz) / per) * side; val d = j * w; for (i in i0..i1) { val c = src[row + (x0 + i * step - bx) / per]; if (c.toInt() != 0) out[d + i] = c } }
            if (!far) tidy(OPEN + 6)
        }
        val rx0 = Math.floorDiv(x0, SIDE); val rz0 = Math.floorDiv(z0, SIDE)
        if ((rx1 - rx0 + 1L) * (rz1 - rz0 + 1L) > sheets.size) for (s in sheets.values) one(s) else for (rz in rz0..rz1) for (rx in rx0..rx1) sheets[Chunk.key(rx, rz)]?.let { one(it) }
        return out
    }
    /** How far it reaches, in blocks: west, north, east and south edges; null if there's nothing on it. */
    fun bounds(): IntArray? { var a = Int.MAX_VALUE; var b = Int.MAX_VALUE; var c = Int.MIN_VALUE; var d = Int.MIN_VALUE
        for (s in sheets.values) { if (s.rx > a / 16 + 1 && s.rx < c / 16 - 1 && s.rz > b / 16 + 1 && s.rz < d / 16 - 1) continue
            for (i in 0 until 256) if (s.knows(i)) { val x = s.rx * 16 + (i and 15); val z = s.rz * 16 + (i shr 4); if (x < a) a = x; if (x > c) c = x; if (z < b) b = z; if (z > d) d = z } }
        return if (a > c) null else intArrayOf(a * 16, b * 16, c * 16 + 16, d * 16 + 16) }
    /** Every piece of land on it. */
    fun each(f: (Int, Int) -> Unit) { for (s in sheets.values) for (i in 0 until 256) if (s.knows(i)) f(s.rx * 16 + (i and 15), s.rz * 16 + (i shr 4)) }

    /** Folds up a sheet that's changed since it was last folded. The squeezing is done without holding anybody up. */
    private fun fold(s: Sheet) { val raw: ShortArray; val turn: Int; synchronized(s) { if (!s.fresh) return; raw = s.open?.copyOf() ?: return; turn = s.turn }
        val f = squeeze(raw); val m = squeeze(lessen(raw)); synchronized(s) { if (s.turn == turn) { s.folded = f; s.small = m; s.fresh = false } } }
    /** Puts away whatever hasn't been looked at lately, till only [keep] lie open. */
    fun tidy(keep: Int = OPEN) { var n = 0; for (s in sheets.values) if (s.open != null) n++; if (n <= keep) return
        for (s in sheets.values.filter { it.open != null }.map { it to it.used }.sortedBy { it.second }.take(n - keep)) { val q = s.first; fold(q); synchronized(q) { if (!q.fresh) q.open = null } } }

    fun write(o: DataOutputStream) {
        val l = sheets.values.toList(); o.writeInt(MAGIC); o.writeInt(l.size)
        for (s in l) { var t = 0; while (synchronized(s) { s.fresh } && t++ < 3) fold(s)
            val f: ByteArray; val m: ByteArray; val h: LongArray; synchronized(s) { if (s.fresh || s.folded == null || s.small == null) { val raw = unfold(s); s.folded = squeeze(raw); s.small = squeeze(lessen(raw)); s.fresh = false }; f = s.folded!!; m = s.small!!; h = s.has.copyOf() }
            o.writeInt(s.rx); o.writeInt(s.rz); for (v in h) o.writeLong(v); o.writeInt(m.size); o.write(m); o.writeInt(f.size); o.write(f) }
        tidy()
    }
    /** (After the magic number.) */
    fun read(i: DataInputStream) { clear(); var c = 0
        repeat(i.readInt()) { val s = Sheet(i.readInt(), i.readInt()); for (k in 0 until 4) { s.has[k] = i.readLong(); c += java.lang.Long.bitCount(s.has[k]) }; s.small = ByteArray(i.readInt()).also { b -> i.readFully(b) }; s.folded = ByteArray(i.readInt()).also { b -> i.readFully(b) }; sheets[Chunk.key(s.rx, s.rz)] = s }
        size = c; stamp++ }

    /**
     * Maps used to be written down piece by piece, in no order at all. This takes one in: [n] pieces from the stream, keeping only those
     * whose sheet falls to [part] of [parts], so that a very big one can be gone through several times with little of it open at once.
     */
    fun takeIn(i: DataInputStream, n: Int, part: Int = 0, parts: Int = 1) {
        val heaps = HashMap<Long, Array<ShortArray?>>(); val b = ByteArray(512)
        try { repeat(n) { val k = i.readLong(); i.readFully(b); val cx = Chunk.keyX(k); val cz = Chunk.keyZ(k)
            if (parts == 1 || Math.floorMod((cx shr 4) * 31 + (cz shr 4), parts) == part) { val c = ShortArray(256) { q -> val v = ((b[q * 2].toInt() and 255) shl 8) or (b[q * 2 + 1].toInt() and 255); (if (v == 0) 0x0841 else v).toShort() }; heaps.getOrPut(Chunk.key(cx shr 4, cz shr 4)) { arrayOfNulls(256) }[spot(cx, cz)] = c } } } catch (_: java.io.EOFException) {}
        val l = java.util.concurrent.ConcurrentLinkedQueue(heaps.entries.map { it.key to it.value }); heaps.clear(); var gone: Throwable? = null
        val job = { try { while (true) { val (k, a) = l.poll() ?: break; val s = Sheet(Chunk.keyX(k), Chunk.keyZ(k)); val o = ShortArray(SIDE * SIDE); var c = 0
            for (q in 0 until 256) { val p = a[q] ?: continue; a[q] = null; c++; s.has[q shr 6] = s.has[q shr 6] or (1L shl q); val x0 = (q and 15) * 16; val z0 = (q shr 4) * 16; for (z in 0 until 16) System.arraycopy(p, z * 16, o, (z0 + z) * SIDE + x0, 16) }
            s.folded = squeeze(o); s.small = squeeze(lessen(o)); sheets[k] = s; synchronized(this) { size += c } } } catch (t: Throwable) { gone = t } }
        // several hands: there can be hundreds of sheets
        val hands = List(if (l.size < 8) 0 else (Runtime.getRuntime().availableProcessors() - 1).coerceIn(0, 3)) { Thread { job() }.also { it.start() } }; job(); for (h in hands) h.join(); gone?.let { throw it }
        stamp++
    }
}
