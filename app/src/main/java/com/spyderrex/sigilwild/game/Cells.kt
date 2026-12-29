package com.spyderrex.sigilwild.game

/** A great many squares of ground, and whether they're in or out: bare numbers in one long row, eight bytes each and a few to spare. */
class Cells {
    private var a = LongArray(256); private var n = 0; private var nought = false
    val size get() = n + (if (nought) 1 else 0)
    private fun at(k: Long, m: Int): Int { var p = ((k * -0x61c8864680b583ebL) ushr 40).toInt() and m; while (true) { val q = a[p]; if (q == k || q == 0L) return p; p = (p + 1) and m } }
    fun contains(k: Long): Boolean = if (k == 0L) nought else a[at(k, a.size - 1)] == k
    fun add(k: Long) { if (k == 0L) { nought = true; return }; val p = at(k, a.size - 1); if (a[p] == k) return; a[p] = k; n++; if (n * 5 > a.size * 3) { val o = a; a = LongArray(o.size * 2); for (v in o) if (v != 0L) a[at(v, a.size - 1)] = v } }
    fun each(f: (Long) -> Unit) { if (nought) f(0L); for (v in a) if (v != 0L) f(v) }
}
