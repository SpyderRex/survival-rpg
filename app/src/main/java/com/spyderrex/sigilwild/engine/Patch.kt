package com.spyderrex.sigilwild.engine

/**
 * What's been changed in one sixteen by sixteen piece of the land: which block, and what it is now. Cities put down a great many
 * blocks, and every one of them has to be remembered for as long as the world lasts, so they're kept as bare numbers, at four or
 * five bytes each, rather than as things in a box each with a box of its own (which came to sixty). Safe to use from any thread.
 */
class Patch(expect: Int = 0) {
    private companion object { const val ALL = 16 * 16 * Chunk.H; const val DENSE = 5200 }
    // a small one is a table of places (one more than the place, so that nought means nobody's there) with what's in them beside it;
    // one that's mostly full is just every block there is, with a mark for the ones that count
    private var at = ShortArray(slots(expect)); private var id = ByteArray(at.size); private var mark: LongArray? = null; private var n = 0

    private fun slots(want: Int): Int { var s = 8; while (s * 3 < want * 4) s *= 2; return s }
    private fun first(i: Int, m: Int) = (i * -0x61c88647 ushr 16) and m
    private fun find(i: Int): Int { val m = at.size - 1; val k = (i + 1).toShort(); var p = first(i, m); while (true) { val q = at[p]; if (q == k) return p; if (q.toInt() == 0) return -1 - p; p = (p + 1) and m } }

    val size: Int get() = n
    fun isEmpty() = n == 0
    fun isNotEmpty() = n != 0
    @Synchronized operator fun get(i: Int): Byte? { if (i !in 0 until ALL) return null; mark?.let { return if (it[i shr 6] ushr i and 1L != 0L) id[i] else null }; val p = find(i); return if (p >= 0) id[p] else null }
    @Synchronized fun containsKey(i: Int): Boolean { if (i !in 0 until ALL) return false; mark?.let { return it[i shr 6] ushr i and 1L != 0L }; return find(i) >= 0 }
    @Synchronized operator fun set(i: Int, b: Byte) = put(i, b)
    /** [k] of them at once, as they're written down. */
    @Synchronized private fun fill(b: ByteArray, k: Int) { for (q in 0 until k) { val p = q * 5; put(((b[p].toInt() and 255) shl 24) or ((b[p + 1].toInt() and 255) shl 16) or ((b[p + 2].toInt() and 255) shl 8) or (b[p + 3].toInt() and 255), b[p + 4]) } }
    private fun put(i: Int, b: Byte) {
        if (i !in 0 until ALL) return
        mark?.let { if (it[i shr 6] ushr i and 1L == 0L) { it[i shr 6] = it[i shr 6] or (1L shl i); n++ }; id[i] = b; return }
        var p = find(i); if (p >= 0) { id[p] = b; return }
        if ((n + 1) * 4 > at.size * 3) { grow(); if (mark != null) { put(i, b); return }; p = find(i) }
        p = -1 - p; at[p] = (i + 1).toShort(); id[p] = b; n++
    }
    @Synchronized fun remove(i: Int) {
        if (i !in 0 until ALL) return
        mark?.let { if (it[i shr 6] ushr i and 1L != 0L) { it[i shr 6] = it[i shr 6] and (1L shl i).inv(); n-- }; return }
        var hole = find(i); if (hole < 0) return; val m = at.size - 1; n--
        // whoever's been pushed along by this one moves up into the gap
        var p = hole; while (true) { p = (p + 1) and m; val q = at[p].toInt(); if (q == 0) break; val h = first(q - 1, m); if ((p - h and m) >= (p - hole and m)) { at[hole] = at[p]; id[hole] = id[p]; hole = p } }
        at[hole] = 0
    }
    private fun grow() {
        val a = at; val b = id
        if (n >= DENSE) { val f = ByteArray(ALL); val k = LongArray(ALL / 64); for (p in a.indices) { val q = a[p].toInt() - 1; if (q >= 0) { f[q] = b[p]; k[q shr 6] = k[q shr 6] or (1L shl q) } }; id = f; mark = k; at = ShortArray(0); return }
        at = ShortArray(a.size * 2); id = ByteArray(at.size); for (p in a.indices) { val q = a[p].toInt() - 1; if (q >= 0) { val t = -1 - find(q); at[t] = a[p]; id[t] = b[p] } }
    }
    /** Everything in it as it stands, the place times 256 and the block. Whatever's changed while you go through it doesn't matter. */
    @Synchronized fun all(): IntArray { val o = IntArray(n); var c = 0; val k = mark
        if (k != null) { for (w in k.indices) { var bits = k[w]; while (bits != 0L) { val i = w * 64 + java.lang.Long.numberOfTrailingZeros(bits); bits = bits and (bits - 1); o[c++] = (i shl 8) or (id[i].toInt() and 255) } } }
        else for (p in at.indices) { val q = at[p].toInt() - 1; if (q >= 0) o[c++] = (q shl 8) or (id[p].toInt() and 255) }
        return o }
    inline fun each(f: (Int, Byte) -> Unit) { for (v in all()) f(v ushr 8, v.toByte()) }
    /** Puts it all into a piece of land. True if anything there was different. */
    @Synchronized fun lay(blocks: ByteArray): Boolean { var any = false; val k = mark
        if (k != null) { for (w in k.indices) { var bits = k[w]; while (bits != 0L) { val i = w * 64 + java.lang.Long.numberOfTrailingZeros(bits); bits = bits and (bits - 1); if (blocks[i] != id[i]) { blocks[i] = id[i]; any = true } } } }
        else for (p in at.indices) { val q = at[p].toInt() - 1; if (q >= 0 && blocks[q] != id[p]) { blocks[q] = id[p]; any = true } }
        return any }

    /** The way it's always been written down: how many, and then a place (four bytes) and a block for each. */
    fun write(o: java.io.DataOutputStream) { val l = all(); o.writeInt(l.size); val b = ByteArray(l.size * 5); var p = 0; for (v in l) { val i = v ushr 8; b[p] = (i ushr 24).toByte(); b[p + 1] = (i ushr 16).toByte(); b[p + 2] = (i ushr 8).toByte(); b[p + 3] = i.toByte(); b[p + 4] = v.toByte(); p += 5 }; o.write(b) }
    object Read { fun from(i: java.io.DataInputStream): Patch { val n = i.readInt(); val m = Patch(n); val b = ByteArray(5 * 2048); var left = n; while (left > 0) { val k = kotlin.math.min(left, 2048); i.readFully(b, 0, k * 5); m.fill(b, k); left -= k }; return m } }
}
