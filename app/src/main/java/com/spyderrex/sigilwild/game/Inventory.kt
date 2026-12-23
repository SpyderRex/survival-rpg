package com.spyderrex.sigilwild.game

/** Fixed-size slots (arrays, so the UI can read them from another thread without crashing). */
class Inventory(val size: Int, private val quick: Int = 0) {
    val ids = IntArray(size)
    val counts = IntArray(size)
    val wear = IntArray(size)       // durability used, for tools and gear
    val meta = IntArray(size)       // rarity, upgrade level and trait, for gear

    fun count(id: Int): Int { var n = 0; for (i in 0 until size) if (ids[i] == id && counts[i] > 0) n += counts[i]; return n }

    /** Adds as many as fit; returns how many did not fit. */
    fun add(id: Int, n: Int, m: Int = 0, w: Int = 0): Int {
        if (n <= 0) return 0
        var left = n
        val max = I.def(id).stack
        for (i in 0 until size) if (left > 0 && ids[i] == id && meta[i] == m && counts[i] in 1 until max) { val k = minOf(left, max - counts[i]); counts[i] += k; left -= k }
        // new things go in the pack; the quick access slots are yours to fill, and only take overflow
        for (j in 0 until size) { val i = (j + quick) % size; if (left > 0 && counts[i] <= 0) { val k = minOf(left, max); ids[i] = id; counts[i] = k; wear[i] = w; meta[i] = m; left -= k } }
        return left
    }

    /** Room for at least some of these? */
    fun canFit(id: Int, n: Int, m: Int = 0): Boolean { val max = I.def(id).stack; for (i in 0 until size) { if (counts[i] <= 0) return true; if (ids[i] == id && meta[i] == m && counts[i] < max) return true }; return false }

    fun free(): Int { var n = 0; for (i in 0 until size) if (counts[i] <= 0) n++; return n }

    fun remove(id: Int, n: Int): Boolean {
        if (count(id) < n) return false
        var left = n
        for (i in size - 1 downTo 0) if (left > 0 && ids[i] == id && counts[i] > 0) { val k = minOf(left, counts[i]); counts[i] -= k; left -= k; if (counts[i] == 0) clearSlot(i) }
        return true
    }

    fun takeFrom(slot: Int, n: Int = 1): Int {
        if (slot !in 0 until size || counts[slot] <= 0) return 0
        val id = ids[slot]
        counts[slot] -= n
        if (counts[slot] <= 0) clearSlot(slot)
        return id
    }

    fun clearSlot(i: Int) { ids[i] = 0; counts[i] = 0; wear[i] = 0; meta[i] = 0 }

    fun swap(a: Int, b: Int) {
        if (a !in 0 until size || b !in 0 until size) return
        var t = ids[a]; ids[a] = ids[b]; ids[b] = t
        t = counts[a]; counts[a] = counts[b]; counts[b] = t
        t = wear[a]; wear[a] = wear[b]; wear[b] = t
        t = meta[a]; meta[a] = meta[b]; meta[b] = t
    }

    /** Sorts the pack (leaving the hotbar alone): gear first, best first, then everything else by kind. */
    fun sortPack(from: Int) {
        val items = (from until size).filter { counts[it] > 0 }.map { Slot4(ids[it], counts[it], wear[it], meta[it]) }
        for (i in from until size) clearSlot(i)
        val sorted = items.sortedWith(compareBy<Slot4>({ if (Gear.isGear(it.id)) 0 else 1 + I.def(it.id).kind.ordinal }, { -Gear.rarity(it.meta) }, { it.id }))
        var k = from
        for (s in sorted) {
            // merge stacks as we go
            if (k > from && ids[k - 1] == s.id && meta[k - 1] == s.meta && counts[k - 1] + s.n <= I.def(s.id).stack) { counts[k - 1] += s.n; continue }
            ids[k] = s.id; counts[k] = s.n; wear[k] = s.w; meta[k] = s.meta; k++
        }
    }
    private class Slot4(val id: Int, val n: Int, val w: Int, val meta: Int)

    fun clear() { ids.fill(0); counts.fill(0); wear.fill(0); meta.fill(0) }
}
