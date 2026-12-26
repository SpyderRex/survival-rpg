package com.spyderrex.sigilwild.game

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.max
import kotlin.math.min

/** Somebody who has been taught which end to hold: how well they've learned it, and what the Armory has given them to hold. */
class Soldier { var drill = 0f; val ids = IntArray(4); val metas = IntArray(4)
    val rank get() = when { drill >= 75f -> 3; drill >= 40f -> 2; drill >= 12f -> 1; else -> 0 }
    val title get() = Army.ranks[rank] }

/**
 * The Armory and the people it arms. Whatever you find and don't wear goes on its racks, soldiers take the best of it, and they
 * drill every day. They keep their town, and a squad of them will march with you.
 */
class Army(private val g: Game) {
    companion object { val ranks = listOf("Recruit", "Soldier", "Veteran", "Champion"); val slots = intArrayOf(Slot.WEAPON, Slot.BODY, Slot.HEAD, Slot.SHIELD); const val RACKS = 150; const val SQUAD = 4 }
    private val all = HashMap<Long, Soldier>()
    private fun key(n: Npc) = (n.name.hashCode().toLong() shl 32) xor (n.look.toLong() and 0xFFFFFFFFL)
    fun of(n: Npc?): Soldier? = if (n == null || all.isEmpty()) null else synchronized(all) { all[key(n)] }

    // ------------------------------------------------------------------ the racks
    fun built() = g.buildings.any { it.plan == Plan.ARMORY && it.done }
    /** Everything on the racks. One Armory's racks are every Armory's: the wagons see to that. */
    val racks: Inventory get() = g.chests.getOrPut(Game.ARMORY_KEY) { Inventory(RACKS) }
    fun near() = built() && g.atCamp()
    private fun pieces(c: Inventory = racks) = (0 until c.size).filter { c.counts[it] > 0 }
    fun count() = if (g.chests.containsKey(Game.ARMORY_KEY)) pieces().size else 0
    /** Gear in the pack that isn't in quick access. */
    private fun spare() = (8 until g.inv.size).filter { g.inv.counts[it] > 0 && Gear.isGear(g.inv.ids[it]) }
    fun storeSpare(): Int {
        if (!near()) return 0; var n = 0; val c = racks
        for (i in spare()) { if (c.free() == 0 && melt(12) == 0) break; if (c.add(g.inv.ids[i], 1, g.inv.meta[i], g.inv.wear[i]) == 0) { g.inv.clearSlot(i); n++ } }
        if (n > 0) arm(); return n
    }
    private fun Inventory.free() = (0 until size).count { counts[it] <= 0 }
    /** The plainest pieces on the racks, back to iron and leather. */
    fun melt(k: Int): Int {
        val c = racks; val w = pieces().filter { Gear.rarity(c.meta[it]) <= 1 && Gear.upgrade(c.meta[it]) == 0 }.sortedBy { Gear.score(c.ids[it], c.meta[it]) }.take(k)
        for (i in w) { for ((id, n) in Gear.salvage(c.ids[i], c.meta[i])) g.stockpile.add(id, n); c.clearSlot(i) }; return w.size
    }
    /** Hands out the best of what's there, the best to those who've learned the most. What they had before goes back on the racks. */
    fun arm(): Int {
        if (!built()) return 0; val c = racks; var better = 0
        val men = soldiers().sortedByDescending { of(it)!!.drill }
        for ((k, slot) in slots.withIndex()) for (n in men) { val s = of(n)!!; val bow = n.trade == Trade.HUNTER
            fun worth(id: Int, m: Int): Float { val d = I.def(id); var v = Gear.score(id, m); if (slot == Slot.WEAPON) { if (d.wclass == WClass.WAND && n.trade != Trade.MYSTIC) v *= 0.3f; if ((d.wclass == WClass.BOW) != bow) v *= 0.5f }; return v }
            if (slot == Slot.SHIELD && bow) continue
            val had = if (s.ids[k] == 0) 0f else worth(s.ids[k], s.metas[k]); var best = -1; var bv = had + 0.5f
            for (i in 0 until c.size) if (c.counts[i] > 0 && I.def(c.ids[i]).slot == slot) { val v = worth(c.ids[i], c.meta[i]); if (v > bv) { bv = v; best = i } }
            if (best < 0) continue
            val oi = s.ids[k]; val om = s.metas[k]; s.ids[k] = c.ids[best]; s.metas[k] = c.meta[best]; c.clearSlot(best); if (oi != 0) c.add(oi, 1, om); better++ }
        return better
    }

    // ------------------------------------------------------------------ the people
    /** Soldiers of the town you're in (those marching with you too). */
    fun soldiers(): List<Npc> = g.npcs.filter { of(it) != null }
    fun squad(): List<Npc> = g.npcs.filter { it.following && of(it) != null }
    fun marching(n: Npc) = n.following && of(n) != null
    /** One in three can be spared from the fields. */
    fun most() = max(2, g.pop() / 3)
    fun enlist(n: Npc) { synchronized(all) { all.getOrPut(key(n)) { Soldier().also { it.drill = if (n.trade == Trade.GUARD) 14f else if (n.trade == Trade.HUNTER) 8f else 0f } } }; g.bump("soldiers"); arm() }
    fun dismiss(n: Npc) { val s = synchronized(all) { all.remove(key(n)) } ?: return; for (k in slots.indices) if (s.ids[k] != 0 && racks.add(s.ids[k], 1, s.metas[k]) > 0) g.stockpile.add(s.ids[k], 1, s.metas[k]) }
    private fun recruit(k: Int): List<Npc> {
        val order = listOf(Trade.GUARD, Trade.HUNTER, Trade.MASON, Trade.SMITH, Trade.FORAGER, Trade.COOK, Trade.MYSTIC)
        val l = g.npcs.filter { !it.following && it.home == 0L && of(it) == null && !g.love.isDear(it) }.sortedBy { order.indexOf(it.trade) }.take(k); for (n in l) enlist(n); return l
    }
    /** How hard a blow of theirs lands, and how much of one they turn aside. */
    fun power(n: Npc): Float { val s = of(n) ?: return 0f; val w = GearStats(); if (s.ids[0] != 0) Gear.addStats(s.ids[0], s.metas[0], w); return (3f + w.damage * 0.55f) * (1f + s.drill / 100f) }
    fun guard(n: Npc): Float { val s = of(n) ?: return 0f; val w = GearStats(); for (k in 1 until 4) if (s.ids[k] != 0) Gear.addStats(s.ids[k], s.metas[k], w); return w.armor + w.block * 10f }
    fun learned(n: Npc, by: Float) { of(n)?.let { val r = it.rank; it.drill = min(100f, it.drill + by); if (it.rank > r && n.home == 0L) g.say("${n.name} is ${g.towns.article(it.title)} now.") } }
    fun dawn() { if (built()) { for (n in soldiers()) if (!n.following) learned(n, 5f); arm() } }
    fun strength() = soldiers().sumOf { (power(it) + guard(it)).toDouble() }.toInt()

    // ------------------------------------------------------------------ the desk
    fun dialog() {
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val sp = spare().size; val men = soldiers().filter { it.home == 0L || !it.following }; val sq = squad(); val room = most() - men.size
        if (sp > 0) opts += "Put my spare gear on the racks ($sp)" to { q: Game -> val n = storeSpare(); q.sound(Sfx.CHEST); q.say("$n pieces go up on the racks."); dialog() }
        opts += "Look through the racks (${count()} of $RACKS)" to { q: Game -> racks; q.dialog = null; q.openChest = Game.ARMORY_KEY; q.sound(Sfx.CHEST) }
        opts += (if (room > 0) "Train ${min(room, 3)} more soldiers" else "(${g.townName()} can spare no more: ${men.size} of ${most()})") to { q: Game -> if (room > 0) { val l = recruit(3); q.sound(Sfx.CHEER); if (l.isEmpty()) q.say("There's nobody free to train.") else q.say("${l.joinToString(", ") { it.name.substringBefore(' ') }} will learn to fight.") }; dialog() }
        if (men.isNotEmpty()) opts += "See the soldiers" to { _: Game -> roll() }
        if (sq.isNotEmpty()) opts += "Send the squad home (${sq.size})" to { q: Game -> for (n in sq) { q.towns.sendBack(n); n.following = false }; q.say("Your squad stands down."); q.dialog = null }
        else if (men.isNotEmpty()) opts += "March with me (${min(SQUAD, men.size)})" to { q: Game -> for (n in men.filter { !it.following }.sortedByDescending { power(it) }.take(SQUAD)) n.following = true; q.sound(Sfx.FANFARE); q.say("They fall in behind you."); q.dialog = null }
        val plain = pieces().count { Gear.rarity(racks.meta[it]) <= 1 && Gear.upgrade(racks.meta[it]) == 0 }; if (plain > 8) opts += "Melt down the ${plain / 2} plainest pieces" to { q: Game -> val n = melt(plain / 2); q.sound(Sfx.ANVIL); q.say("$n pieces melted down. The metal and the rest are in the stockpile."); dialog() }
        opts += "Carry on" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("The Armory of ${g.townName()}", (if (men.isEmpty()) "Racks along every wall, and a yard behind with three straw men in it, waiting for somebody to be angry at them.\n\nWhatever you put here, your soldiers will wear. Train some, and they'll arm themselves with the best of it, drill every day, and keep the town. A squad of them can march with you."
            else "Somebody is counting swords. Somebody else is counting them again.\n\n${men.size} soldier${if (men.size > 1) "s" else ""} (${ranks.indices.reversed().mapNotNull { r -> val k = men.count { of(it)!!.rank == r }; if (k > 0) "$k ${ranks[r].lowercase()}${if (k > 1) "s" else ""}" else null }.joinToString(", ")}).\nStrength of the town: ${strength()}.\n\nThey take what's best from the racks by themselves, and learn a little every day.") , opts, 0xFFE8C46A)
    }
    private fun roll() {
        val men = soldiers().filter { it.home == 0L }.sortedByDescending { of(it)!!.drill }; val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        for (n in men.take(14)) opts += "${n.name}, ${of(n)!!.title.lowercase()}" to { _: Game -> one(n) }
        opts += "Back" to { _: Game -> dialog() }
        g.dialog = Dialog("Soldiers of ${g.townName()}", men.take(14).joinToString("\n") { n -> val s = of(n)!!; "${n.name.substringBefore(' ')}: " + (if (s.ids[0] == 0) "unarmed" else Gear.name(s.ids[0], s.metas[0])) } + (if (men.size > 14) "\n…and ${men.size - 14} more." else ""), opts, 0xFFE8C46A)
    }
    private fun one(n: Npc) {
        val s = of(n) ?: return dialog(); val names = listOf("Weapon", "Armor", "Helm", "Shield")
        g.dialog = Dialog("${n.name}, ${s.title.lowercase()}", names.indices.joinToString("\n") { k -> "${names[k]}: " + (if (s.ids[k] == 0) "none yet" else Gear.name(s.ids[k], s.metas[k])) } + "\n\nTraining: ${s.drill.toInt()} of 100\nEach blow: about ${(8 + g.level * 1.5f + power(n)).toInt()}",
            listOf((if (n.following) "Send home" else "March with me") to { q: Game -> if (n.following) { q.towns.sendBack(n); n.following = false } else if (squad().size >= SQUAD) q.say("Four is a squad. Send someone home first.") else n.following = true; q.dialog = null },
                "Let them go back to their old life" to { q: Game -> n.following = false; dismiss(n); q.say("${n.name} hands back the sword, and looks relieved."); roll() }, "Back" to { _: Game -> roll() }), 0xFFE8C46A)
    }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) { val l = synchronized(all) { all.toMap() }; o.writeInt(1); o.writeInt(l.size); for ((k, s) in l) { o.writeLong(k); o.writeFloat(s.drill); for (i in 0 until 4) { o.writeShort(s.ids[i]); o.writeInt(s.metas[i]) } } }
    fun read(i: DataInputStream) { i.readInt(); repeat(i.readInt()) { val k = i.readLong(); val s = Soldier(); s.drill = i.readFloat(); for (q in 0 until 4) { s.ids[q] = i.readShort().toInt(); s.metas[q] = i.readInt() }; all[k] = s } }
}
