package com.spyderrex.sigilwild.game

/** Fixed-size slots (arrays, so the UI can read them from another thread without crashing). */
class Inventory(val size: Int) {
    val ids = IntArray(size)
    val counts = IntArray(size)
    val wear = IntArray(size)       // durability used, for tools

    fun count(id: Int): Int { var n = 0; for (i in 0 until size) if (ids[i] == id && counts[i] > 0) n += counts[i]; return n }

    /** Adds as many as fit; returns how many did not fit. */
    fun add(id: Int, n: Int): Int {
        if (n <= 0) return 0
        var left = n
        val max = I.def(id).stack
        for (i in 0 until size) if (left > 0 && ids[i] == id && counts[i] in 1 until max) { val k = minOf(left, max - counts[i]); counts[i] += k; left -= k }
        for (i in 0 until size) if (left > 0 && counts[i] <= 0) { val k = minOf(left, max); ids[i] = id; counts[i] = k; wear[i] = 0; left -= k }
        return left
    }

    fun remove(id: Int, n: Int): Boolean {
        if (count(id) < n) return false
        var left = n
        for (i in size - 1 downTo 0) if (left > 0 && ids[i] == id && counts[i] > 0) { val k = minOf(left, counts[i]); counts[i] -= k; left -= k; if (counts[i] == 0) { ids[i] = 0; wear[i] = 0 } }
        return true
    }

    fun takeFrom(slot: Int, n: Int = 1): Int {
        if (slot !in 0 until size || counts[slot] <= 0) return 0
        val id = ids[slot]
        counts[slot] -= n
        if (counts[slot] <= 0) { counts[slot] = 0; ids[slot] = 0; wear[slot] = 0 }
        return id
    }

    fun swap(a: Int, b: Int) {
        if (a !in 0 until size || b !in 0 until size) return
        var t = ids[a]; ids[a] = ids[b]; ids[b] = t
        t = counts[a]; counts[a] = counts[b]; counts[b] = t
        t = wear[a]; wear[a] = wear[b]; wear[b] = t
    }

    fun clear() { ids.fill(0); counts.fill(0); wear.fill(0) }
}
