package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.max
import kotlin.math.min

/**
 * Making something when you have what it's made *from*: logs become planks, planks become sticks, and the pick comes out at the end, in one tap.
 * Only plain things are used up on the way; anything rare, and anything you'd wear or eat, is left for you to decide.
 */
class Making(private val g: Game) {
    /** What to make, in order; the last one is what you asked for. */
    class Chain(val steps: List<Pair<Recipe, Int>>) {
        val last get() = steps.last(); val made get() = last.first.count * last.second
        /** "4 Planks, 4 Sticks" */
        fun before(): String { val m = LinkedHashMap<Int, Int>(); for ((r, t) in steps.dropLast(1)) m[r.out] = (m[r.out] ?: 0) + r.count * t; return m.entries.joinToString(", ") { I.many(it.value, it.key) } }
    }
    companion object {
        private val RARE = setOf(I.GLIMMER, I.AETHER, I.ECHO, I.SILVER, I.WORLD_HEART, I.HEARTH_TOKEN)
        /** Ways of making each part, the thriftiest first. */
        private val ways: Map<Int, List<Recipe>> = Recipes.all.filter { r -> r.needSigil < 0 && !Gear.isGear(r.out) && I.def(r.out).kind != Kind.FOOD && r.inputs.none { it.first in RARE } }.groupBy { it.out }.mapValues { (_, v) -> v.sortedByDescending { it.count.toFloat() / it.inputs.sumOf { i -> i.second } } }
    }

    /** Everything within reach right now: your pack, and your camp's stores. */
    fun stock(): Map<Int, Int> {
        val m = HashMap<Int, Int>(); fun add(c: Inventory) { for (i in 0 until c.size) if (c.counts[i] > 0) m[c.ids[i]] = (m[c.ids[i]] ?: 0) + c.counts[i] }
        add(g.inv); for (c in g.campStores()) add(c); return m
    }

    fun chain(r: Recipe, times: Int, stations: Set<Int>, stock: Map<Int, Int> = stock()): Chain? {
        if (r.station !in stations || times < 1) return null
        var have = HashMap(stock); val steps = ArrayList<Pair<Recipe, Int>>(); val busy = HashSet<Int>(); var work = 0
        fun need(id: Int, n: Int, depth: Int): Boolean {
            val h = have[id] ?: 0; if (h >= n) { have[id] = h - n; return true }
            if (depth > 4 || id in busy || ++work > 120) return false
            busy.add(id); have[id] = 0
            for (q in ways[id] ?: emptyList()) {
                if (q.station !in stations) continue
                val t = (n - h + q.count - 1) / q.count; val keep = HashMap(have); val mark = steps.size
                if (q.inputs.all { need(it.first, it.second * t, depth + 1) }) { steps += q to t; have[id] = (have[id] ?: 0) + h + t * q.count - n; busy.remove(id); return true }
                have = keep; while (steps.size > mark) steps.removeAt(steps.size - 1)
            }
            busy.remove(id); have[id] = h; return false
        }
        busy.add(r.out)
        if (!r.inputs.all { need(it.first, it.second * times, 0) }) return null
        steps += r to times; return Chain(steps)
    }

    /** As many of `want` as what's here allows, or null if not even one. */
    fun most(id: Int, want: Int, stations: Set<Int>, stock: Map<Int, Int>): Chain? {
        if (want <= 0 || Gear.isGear(id)) return null
        for (r in Recipes.all.filter { it.out == id && it.needSigil < 0 && it.inputs.none { i -> i.first == id } }.sortedByDescending { it.count.toFloat() / it.inputs.sumOf { i -> i.second } }) {
            var t = (want + r.count - 1) / r.count
            while (t > 0) { chain(r, t, stations, stock)?.let { return it }; t -= max(1, t / 6) }
        }
        return null
    }

    fun make(c: Chain): Boolean {
        val held = g.selected; var ok = true; g.hush = true
        try {
            // looked over again: something may have been used since the button was drawn
            val now = chain(c.last.first, c.last.second, g.stationsNear()) ?: return false.also { g.hush = false; g.say("Something it needs isn't here anymore.") }
            for ((r, t) in now.steps) for (k in 0 until t) { if (!g.canCraft(r, g.stationsNear())) { ok = false; break }; g.craft(r) }
        } finally { g.hush = false }
        val id = c.last.first.out; if (!I.isPlaceable(id) && id != I.HOE && id != I.ROD && id != I.BOAT) g.selected = held
        if (ok) { val b = c.before(); g.sound(when { id in intArrayOf(I.IRON, I.STEEL, I.BRASS_INGOT, I.STAR_METAL) || Gear.isGear(id) -> Sfx.ANVIL; I.def(id).hunger > 0 -> Sfx.FIRE; I.isPlaceable(id) -> Sfx.HAMMER; else -> Sfx.EQUIP }); g.pop(g.player.x, g.player.y + 2.1f, g.player.z, "+${I.many(c.made, id)}", 0xFF9AE08A.toInt()); g.say("+${I.many(c.made, id)}${if (b.isEmpty()) "" else "  ·  made $b on the way"}${g.needs.note(id)}") }
        return ok
    }
}
