package com.spyderrex.sigilwild.game

import kotlin.math.abs

/**
 * What just happened when you tapped that. Whenever something's bought, sold, swapped, paid for or given, a slip comes up over whatever's
 * on the screen and says so: what it was, what it cost, and how many of them you've got now. It works it out by looking in your pack
 * before and after, so it's always the truth, whoever you're dealing with.
 */
class Deals(private val g: Game) {
    /** [n]: how many of these there have been in a row; [id]: a picture to go with it, or 0; [good]: did it go through? */
    class Slip(val title: String, val note: String, val id: Int, val meta: Int, val good: Boolean, val serial: Int, val at: Long = System.currentTimeMillis())
    @Volatile var slip: Slip? = null
    private var serial = 0
    private var last: Run? = null
    private class Run(val key: String, val at: Long, val got: HashMap<Long, Int>, val gone: HashMap<Long, Int>, val silver: Int)

    private fun key(id: Int, meta: Int) = (id.toLong() shl 32) or (if (Gear.isGear(id)) meta.toLong() and 0xFFFFFFFFL else 0L)
    private fun pack(): HashMap<Long, Int> {
        val m = HashMap<Long, Int>(); val v = g.inv; for (i in 0 until v.size) if (v.counts[i] > 0) m.merge(key(v.ids[i], v.meta[i]), v.counts[i], Int::plus)
        for (s in 0 until Slot.COUNT) if (g.equip[s] != 0) m.merge(key(g.equip[s], g.equipMeta[s]), 1, Int::plus); return m
    }
    private fun name(k: Long, n: Int): String { val id = (k ushr 32).toInt(); val meta = k.toInt(); return if (Gear.isGear(id)) (if (n > 1) "$n × " else "") + Gear.name(id, meta) else if (n > 1) I.many(n, id) else I.name(id) }
    private fun list(m: Map<Long, Int>) = m.entries.sortedByDescending { (k, n) -> Shop.sellPrice((k ushr 32).toInt(), k.toInt()) * n }.let { l -> l.take(3).joinToString(", ") { name(it.key, it.value) } + (if (l.size > 3) ", and more" else "") }

    /** Does it, and then says what came of it. [over]: there's a menu in the way of the ordinary messages. Things on the ground at your feet count as yours: a full pack doesn't lose you anything. */
    fun run(over: Boolean = false, f: () -> Unit) {
        val a = pack(); val s0 = g.craftHave(I.SILVER); val d0 = g.drops.size; val m0 = g.messages.lastOrNull(); f(); val b = pack(); val s1 = g.craftHave(I.SILVER); val coin = key(I.SILVER, 0)
        for (d in g.drops.drop(d0)) if (g.dist2(d.x, d.z, g.player.x, g.player.z) < 4f) b.merge(key(d.id, d.meta), d.n, Int::plus)
        val got = HashMap<Long, Int>(); val gone = HashMap<Long, Int>(); for (k in a.keys + b.keys) { if (k == coin) continue; val n = (b[k] ?: 0) - (a[k] ?: 0); if (n > 0) got[k] = n else if (n < 0) gone[k] = -n }
        val silver = s1 - s0; val full = g.drops.size > d0
        if (got.isEmpty() && gone.isEmpty() && silver == 0) { // nothing changed hands: but if somebody had something to say about it, it's said where you can see it
            val m = g.messages.lastOrNull(); if (m !== m0 && m != null && !m.text.startsWith("+") && (g.dialog != null || over)) put(m.text, "", 0, 0, false); return }
        // the same again, straight away: one slip, adding up
        val now = System.currentTimeMillis(); val what = "${got.keys.sorted()}|${gone.keys.sorted()}"; val r = last?.takeIf { it.key == what && now - it.at < 4000 }
        if (r != null) { for ((k, n) in r.got) got.merge(k, n, Int::plus); for ((k, n) in r.gone) gone.merge(k, n, Int::plus) }
        val coins = silver + (r?.silver ?: 0); last = Run(what, now, got, gone, coins)
        val title = when {
            got.isNotEmpty() && gone.isEmpty() && coins < 0 -> "Bought: ${list(got)}"
            gone.isNotEmpty() && got.isEmpty() && coins > 0 -> "Sold: ${list(gone)}"
            got.isNotEmpty() && gone.isNotEmpty() -> "Swapped ${list(gone)} for ${list(got)}"
            got.isNotEmpty() -> "You got ${list(got)}"
            gone.isNotEmpty() -> "Handed over: ${list(gone)}"
            coins < 0 -> "Paid ${-coins} silver"
            else -> "You got $coins silver" }
        val k = (got.keys.firstOrNull() ?: gone.keys.firstOrNull()) ?: coin; val id = (k ushr 32).toInt(); val note = ArrayList<String>()
        if (coins != 0 && (got.isNotEmpty() || gone.isNotEmpty())) note += (if (coins < 0) "−" else "+") + "${abs(coins)} silver"
        if (got.size + gone.size == 1) { val h = if (Gear.isGear(id)) 0 else g.craftHave(id); if (h > 0) note += "you have $h now" else if (gone.isNotEmpty()) note += "none left" }
        note += "%,d silver left".format(if (over) g.inv.count(I.SILVER) else s1); if (full) note += "your pack's full, so it's at your feet"
        put(title, note.joinToString("  ·  "), id, k.toInt(), true)
    }
    fun put(title: String, note: String, id: Int, meta: Int, good: Boolean) { slip = Slip(title, note, id, meta, good, ++serial) }
}
