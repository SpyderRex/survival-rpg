package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What happens when you fall. The thread in your chest pulls you home, but it can only carry so much: some of what you had with you
 * stays where you fell, tied up in a bundle, until you (or somebody you send) come back for it. How much stays depends on the difficulty.
 */
class Falls(private val g: Game) {
    class Thing(val id: Int, var n: Int, val meta: Int, val wear: Int, val slot: Int)
    class Bundle(val world: Long, var x: Float, var y: Float, var z: Float, val day: Int, val by: String) {
        val things = ArrayList<Thing>()
        /** What did it, if it was something that can be made to regret it. */
        var foe = -1; var level = 0; var met = false
        /** The day somebody brings it home, and who went. */
        var fetch = 0; var who = ""
        val count get() = things.sumOf { it.n }
    }
    val list = CopyOnWriteArrayList<Bundle>()
    companion object { const val WORN = 100 }

    /** Things the thread will always carry: they can't be made again, or you'd be stuck without them. */
    private val dear = setOf(I.CHART, I.STAR_HEART, I.WORLD_HEART, I.PROMISE_RING, I.VERSES, I.TOY, I.BOUQUET, I.SUB, I.DIVE_HELM, I.DEEP_SUIT, I.HEARTH_TOKEN, B.HEARTH)
    private val rule get() = Difficulty.of(g.difficulty)

    // ---- the last good place you stood: nothing is ever left at the bottom of a lake, or halfway down a cliff
    private var sx = 0f; private var sy = 0f; private var sz = 0f; private var sw = -1L; private var st = 0f
    private fun solid(x: Float, y: Float, z: Float): Boolean { val b = g.world.get(floor(x).toInt(), floor(y - 0.3f).toInt(), floor(z).toInt()); return b > 0 && B.solid[b] && b != B.EMBER_VENT && b != B.SPIKES }
    fun step(dt: Float) {
        st -= dt; if (st > 0f) return; st = 0.4f
        if (fresh && g.started && g.dialog == null && g.reading == null && !g.dead && g.realms.field == null) tellNews()
        val p = g.player
        if (p.onGround && !p.inWater && !g.dead && g.sea.layer == 0 && !g.deep.active && !g.space.active && !g.aloft && !g.rail.riding && solid(p.x, p.y, p.z)) { sx = p.x; sy = p.y; sz = p.z; sw = g.worlds.id }
        if (list.isEmpty() || g.dead) return
        for (b in list) { if (b.world != g.worlds.id || b.fetch > 0 || g.sea.layer > 0) continue
            val d2 = g.dist2(p.x, p.z, b.x, b.z)
            // left hanging, or buried by something since: it settles onto whatever's there now
            val bx = floor(b.x).toInt(); val bz = floor(b.z).toInt()
            if (d2 < 30f * 30f && g.world.ready(bx, bz)) { var y = floor(b.y + 0.05f).toInt(); var n = 0; while (n++ < 40 && g.world.get(bx, y, bz).let { it > 0 && B.solid[it] }) y++; if (n <= 1) { var k = 0; while (k++ < 40 && y > 2 && !g.world.get(bx, y - 1, bz).let { it > 0 && B.solid[it] }) y-- }; b.y = y.toFloat() }
            if (d2 < 1.5f * 1.5f && abs(p.y - b.y) < 2.2f) { take(b); continue }
            if (!b.met && b.foe >= 0 && d2 < 34f * 34f && d2 > 9f * 9f && g.difficulty >= 2 && g.world.ready(bx, bz)) grudge(b) }
        for (b in list) if (b.fetch in 1..g.day && !g.worlds.away && g.hasHome) home(b)
    }

    /** The one that did it is still there, and rather pleased with itself. */
    private fun grudge(b: Bundle) {
        b.met = true; val t = MobType.entries.getOrNull(b.foe) ?: return
        val a = g.rnd.nextFloat() * 6.283f; val m = Mob(t, b.x + cos(a) * 2.5f, b.y + 0.2f, b.z + sin(a) * 2.5f, b.level + (if (g.difficulty >= 3) 1 else 0), champion = g.difficulty >= 3)
        for (k in 0 until 12) { if (m.free(g.world, m.x, m.y, m.z)) break; m.x = b.x + cos(k * 0.7f) * (1f + k * 0.2f); m.z = b.z + sin(k * 0.7f) * (1f + k * 0.2f); if (k == 11) return }
        m.epithet = "${t.title}, who felled you"; m.grudge = true; g.mobs.add(m)
        g.say("${m.epithet}, is still here, standing over your things.")
    }
    fun avenged(m: Mob) {
        g.bump("avenged"); g.gainXp(12 + m.level * 3); g.sound(Sfx.VICTORY, pitch = 1.1f); g.burst.add(40f)
        val (id, meta) = Gear.loot(g.rnd, (m.level / 2).coerceIn(0, 3), 1, 1); g.dropAt(m.x, m.y + 0.6f, m.z, id, 1, meta)
        g.say("That's the one that felled you, and now it's even.")
    }

    // ------------------------------------------------------------------ falling
    /** The words on the dark screen. */
    @Volatile var words = ""; @Volatile var after = ""
    private var last: Bundle? = null; private var gone: Bundle? = null

    fun fell(by: String) {
        last = null; gone = null; after = ""; words = "You were undone by $by."
        val how = if (g.tutor.on || g.space.active || g.frontier.aboard != null) Difficulty.NOTHING else rule.loses
        if (how == Difficulty.NOTHING) { after = "You'll wake with everything you had."; return }
        val at = where()
        if (at == null) { after = "Somehow, you'll wake with everything you had."; return }
        val b = Bundle(at.first, at.second[0], at.second[1], at.second[2], g.day, by)
        for (i in 0 until g.inv.size) { val id = g.inv.ids[i]; if (g.inv.counts[i] <= 0 || id == 0 || id in dear || how == Difficulty.PACK && i < 8) continue
            b.things += Thing(id, g.inv.counts[i], g.inv.meta[i], g.inv.wear[i], i); g.inv.clearSlot(i) }
        if (how == Difficulty.ALL) for (k in 0 until Slot.COUNT) { val id = g.equip[k]; if (id == 0 || id in dear) continue; b.things += Thing(id, 1, g.equipMeta[k], g.equipWear[k], WORN + k); g.equip[k] = 0; g.equipMeta[k] = 0; g.equipWear[k] = 0 }
        if (b.things.isEmpty()) { after = "You had nothing with you worth leaving behind."; return }
        g.mobs.filter { !it.dead && it.title == by && it.type.hostile && !it.type.boss && it.fin == null && it.side == 0 && it.distTo(g.player) < 30f }.minByOrNull { it.distTo(g.player) }?.let { if (!g.deep.active) { b.foe = it.type.ordinal; b.level = it.level } }
        // two bundles in the same place are one bundle
        list.firstOrNull { it.world == b.world && it.fetch == 0 && g.dist2(it.x, it.z, b.x, b.z) < 14f * 14f && abs(it.y - b.y) < 8f }?.let { o -> for (t in o.things) b.things += Thing(t.id, t.n, t.meta, t.wear, -1); list.remove(o) }
        list.add(b); last = b
        while (list.count { it.fetch == 0 } > rule.bundles) { val o = list.first { it.fetch == 0 }; list.remove(o); gone = o }
        after = when (how) { Difficulty.PACK -> "Your pack stays where you fell. You keep what you're wearing and your quick access."; Difficulty.CARRIED -> "What you carried stays where you fell. You keep what you're wearing."; else -> "Everything stays where you fell." } + (if (gone != null) " What you left on day ${gone!!.day} is lost for good." else "")
        g.refreshGear()
    }

    /** Somewhere you can get back to. */
    private fun where(): Pair<Long, FloatArray>? {
        val p = g.player; val w = g.worlds.id
        if (g.deep.active) return w to floatArrayOf(g.stat("deep_rx") + 0.5f, g.stat("deep_ry").toFloat(), g.stat("deep_rz") + 0.5f)      // the Deep gives back what it doesn't want, at its door
        if (g.sea.layer == 0 && !p.inWater && !g.aloft && solid(p.x, p.y, p.z)) return w to floatArrayOf(p.x, p.y, p.z)
        if (sw == w && g.dist2(sx, sz, p.x, p.z) < 160f * 160f) return w to floatArrayOf(sx, sy, sz)
        // out at sea, or off the edge of something: it washes up on the nearest dry land
        for (r in 4..220 step 6) for (k in 0 until 16) { val x = floor(p.x + cos(k * 0.3927f) * r).toInt(); val z = floor(p.z + sin(k * 0.3927f) * r).toInt(); val h = g.world.gen.height(x, z); if (h > max(Chunk.SEA, 3) && g.world.gen.waterLevel(x, z) < h) return w to floatArrayOf(x + 0.5f, h + 1f, z + 0.5f) }
        return if (g.hasHome) w to floatArrayOf(g.homeX + 2.5f, g.homeY.toFloat(), g.homeZ + 1.5f) else null
    }

    /** Awake again: what happened, what's out there, and what can be done about it. */
    fun woke() {
        val b = last ?: return; last = null
        basics()
        if (g.stat("falls_told") == 0) g.stats["falls_told"] = 1
        val here = b.world == g.worlds.id; val d = if (here) sqrt(g.dist2(g.player.x, g.player.z, b.x, b.z)).toInt() else -1
        if (here && d < 12) { g.say("Your things are right here, by you."); return }
        val best = b.things.filter { it.n > 0 }.sortedByDescending { value(it) }.take(4).joinToString(", ") { (if (it.n > 1) "${it.n} " else "") + Gear.name(it.id, it.meta) }
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        if (here) opts += "Show me the way back" to { q: Game -> q.dialog = null; q.guideTo("your things", b.x, b.z) }
        if (canSend(b)) opts += sendText(b) to { q: Game -> q.dialog = null; send(b) }
        opts += (if (here) "I'll go when I'm ready" else "All right") to { q: Game -> q.dialog = null }
        g.dialog = Dialog("You fell", "You were undone by ${b.by}, and the thread pulled you home. It couldn't carry everything.\n\nLeft behind: $best${if (b.things.size > 4) ", and more" else ""}." + (if (here) "\n\nIt's all tied up in a bundle, $d paces to the ${g.dirName(b.x - g.player.x, b.z - g.player.z)}. " else "\n\nIt's on ${worldName(b)}. ") +
            (when (g.difficulty) { 1 -> "It will wait for you as long as it takes."; 2 -> "It will wait, unless you fall three more times first."; else -> "Fall again before you reach it, and it's gone." }) + (if (gone != null) "\n\nWhat you left behind on day ${gone!!.day} is lost." else ""), opts, 0xFFB8A8FF)
        gone = null
    }
    private fun worldName(b: Bundle) = if (b.world == 0L) "your own world" else com.spyderrex.sigilwild.engine.Cosmos.planet(g.homeSeed, b.world)?.name ?: "another world"
    private fun value(t: Thing): Int = if (Gear.isGear(t.id)) 40 + Gear.rarity(t.meta) * 60 + Gear.upgrade(t.meta) * 20 + I.def(t.id).damage else when (t.id) { I.ECHO, I.STAR_METAL, I.GOLD, I.SHEAR_CORE -> 60; I.AETHER -> 30; I.GLIMMER, I.STEEL, I.CIRCUIT -> 15; I.SILVER -> 6; else -> 1 } * t.n.coerceAtMost(20)

    /** Never without the means to start again. */
    private fun basics() {
        val inv = g.inv; fun has(f: (Int) -> Boolean) = (0 until inv.size).any { inv.counts[it] > 0 && f(inv.ids[it]) }
        var gave = false; fun give(id: Int, n: Int, meta: Int = 0) { if (inv.add(id, n, meta) < n) gave = true }
        if (g.equip[Slot.WEAPON] == 0 && !has { I.def(it).slot == Slot.WEAPON }) { g.equip[Slot.WEAPON] = I.STONE_SWORD; g.equipMeta[Slot.WEAPON] = Gear.pack(0, 0, 0, 128); g.equipWear[Slot.WEAPON] = 0; gave = true }
        if (!has { I.def(it).tool == com.spyderrex.sigilwild.engine.Tool.PICK }) give(I.STONE_PICK, 1)
        if (!has { I.def(it).tool == com.spyderrex.sigilwild.engine.Tool.AXE }) give(I.STONE_AXE, 1)
        if (!has { it == B.TORCH || it == B.LANTERN }) give(B.TORCH, 4)
        if (!has { I.def(it).kind == Kind.FOOD && I.def(it).hunger > 0 }) give(I.DUSKBERRY, 5)
        if (!has { it == I.BANDAGE || it == I.HEAL_DRAUGHT }) give(I.BANDAGE, 2)
        g.refreshGear()
        if (gave) g.say("There's always a spare blade, a few tools and something to eat by the Hearth.")
    }

    // ------------------------------------------------------------------ getting it back
    private fun near() = if (g.sea.layer > 0) null else list.firstOrNull { it.world == g.worlds.id && it.fetch == 0 && g.dist2(it.x, it.z, g.player.x, g.player.z) < 3f * 3f && abs(it.y - g.player.y) < 3f }
    fun act(): Game.WorldAct? { val b = near() ?: return null; return Game.WorldAct("Take it\nback") { take(b) } }

    fun take(b: Bundle) {
        val inv = g.inv; val left = ArrayList<Thing>()
        // what you wore goes back on, what you carried goes back where it was, and the rest wherever there's room
        for (t in b.things) { val k = t.slot - WORN; if (k in 0 until Slot.COUNT) { val spare = g.equip[k] == I.STONE_SWORD && Gear.rarity(g.equipMeta[k]) == 0 && t.id != I.STONE_SWORD
            if (spare) { g.equip[k] = 0; g.equipMeta[k] = 0; g.equipWear[k] = 0 }; if (g.equip[k] == 0) { g.equip[k] = t.id; g.equipMeta[k] = t.meta; g.equipWear[k] = t.wear; t.n = 0 } } }
        for (t in b.things) if (t.n > 0 && t.slot in 0 until inv.size && inv.counts[t.slot] <= 0) { inv.ids[t.slot] = t.id; inv.counts[t.slot] = t.n; inv.meta[t.slot] = t.meta; inv.wear[t.slot] = t.wear; t.n = 0 }
        for (t in b.things) if (t.n > 0) { t.n = inv.add(t.id, t.n, t.meta, t.wear); if (t.n > 0) left += t }
        g.refreshGear(); g.sound(Sfx.PICKUP); g.sound(Sfx.CHIME, pitch = 0.8f)
        for (k in 0 until 16) { val a = k * 0.393f; g.particles.add(Particle(b.x, b.y + 0.4f, b.z, cos(a) * 2f, 2.5f, sin(a) * 2f, 0.9f, 0xFFFFE8A0.toInt(), 0.09f, 1f, true)) }
        if (left.isEmpty()) { list.remove(b); g.bump("fetched"); g.say("Everything's here, just as you left it."); if (g.hasPin && g.pinName == "your things") g.hasPin = false }
        else { b.things.clear(); b.things += left; if (told <= g.day * 1000 + (g.time * 40).toInt()) { told = g.day * 1000 + (g.time * 40).toInt() + 1; g.say("Your pack is full. The rest is still here (${left.size} kinds of thing).") } }
    }
    private var told = 0

    private fun hands() = g.npcs.filter { !it.following && g.army.of(it) == null }
    private fun canSend(b: Bundle) = g.hasHome && b.fetch == 0 && hands().isNotEmpty() && !g.worlds.away
    private fun days(b: Bundle) = if (b.world == g.worlds.id) 1 else 2
    private fun sendText(b: Bundle) = "Send somebody for it (back in ${if (days(b) == 1) "a day" else "two days"}${if (rule.share > 0) ", and they keep a little" else ""})"
    private fun send(b: Bundle) {
        val n = hands().randomOrNull(g.rnd) ?: return; b.fetch = g.day + days(b); b.who = n.name; b.foe = -1
        g.say("${n.name} shoulders a pack and sets off. \"Back by ${if (days(b) == 1) "tomorrow" else "the day after tomorrow"}.\"")
    }
    private fun home(b: Bundle) {
        b.fetch = 0; if (rule.share > 0) for (t in b.things) if (t.n > 4 && !Gear.isGear(t.id)) t.n -= t.n * rule.share / 100
        val m = Bundle(g.worlds.id, g.homeX + 2.5f, g.homeY.toFloat(), g.homeZ + 1.5f, b.day, b.by); m.things += b.things; m.met = true; list.remove(b); list.add(m)
        g.sound(Sfx.QUEST); g.say("${b.who} is back with your things. They're in a bundle by the Hearth.")
    }
    /** From the Hearth: is there anything still out there? */
    fun hearthOption(): Pair<String, (Game) -> Unit>? { val b = list.lastOrNull { it.fetch == 0 && g.dist2(it.x, it.z, g.homeX.toFloat(), g.homeZ.toFloat()) > 144f || it.world != g.worlds.id && it.fetch == 0 } ?: return null
        return "The things you left behind (day ${b.day})" to { q: Game -> val o = ArrayList<Pair<String, (Game) -> Unit>>()
            if (b.world == g.worlds.id) o += "Show me the way" to { w: Game -> w.dialog = null; w.guideTo("your things", b.x, b.z) }
            if (canSend(b)) o += sendText(b) to { w: Game -> w.dialog = null; send(b) }
            o += "Never mind" to { w: Game -> w.dialog = null }
            q.dialog = Dialog("What you left behind", "On day ${b.day}, when ${b.by} got the better of you: " + b.things.sortedByDescending { value(it) }.take(6).joinToString(", ") { (if (it.n > 1) "${it.n} " else "") + Gear.name(it.id, it.meta) } + (if (b.things.size > 6) ", and more." else "."), o, 0xFFB8A8FF) } }

    fun places(out: MutableList<Game.Place>) { for (b in list) if (b.world == g.worlds.id && b.fetch == 0) out.add(Game.Place("What you left behind (day ${b.day})", "✦", b.x, b.z, 0xFFFFE8A0, Game.PlaceKind.MARK, -1L)) }
    /** For the picture: whatever's lying near. */
    inline fun near(camX: Float, camZ: Float, r: Float, f: (Bundle) -> Unit) { for (b in list) if (b.fetch == 0 && (b.x - camX) * (b.x - camX) + (b.z - camZ) * (b.z - camZ) < r * r) f(b) }

    // ------------------------------------------------------------------ remembering it
    var loaded = false
    /** A world from before there was anything to lose: say so, once, and let them choose. */
    fun news() { if (loaded || g.day < 2) return; fresh = true }
    private var fresh = false
    private fun tellNews() {
        fresh = false; g.dialog = Dialog("The world has grown some teeth", "There are new things out there: fourteen new kinds of creature, seven new guardians, three more Great Beasts, and nights when the moon comes up red. Everything keeps pace with you now, and shows you what it's about to do before it does it.\n\nFalling means something too: some of what you carry stays where you fell, until you go back for it or send somebody. How much depends on the difficulty. Yours is ${rule.name}.\n\n" + Difficulty.levels.joinToString("\n") { "${it.name}: ${it.fallText}" },
            listOf(g.difficulty, 0, 1, 2, 3).distinct().map { d -> (if (d == g.difficulty) "Stay on ${Difficulty.names[d]}" else "${Difficulty.names[d]}: ${Difficulty.of(d).short.replaceFirstChar { it.lowercase() }}") to { q: Game -> q.dialog = null; if (d != q.difficulty) q.turnTo(d) else q.say("You can change it any time, in Settings.") } }, 0xFFFFC070)
    }
    fun write(o: DataOutputStream) {
        o.writeInt(1); o.writeInt(list.size)
        for (b in list) { o.writeLong(b.world); o.writeFloat(b.x); o.writeFloat(b.y); o.writeFloat(b.z); o.writeInt(b.day); o.writeUTF(b.by); o.writeInt(b.foe); o.writeInt(b.level); o.writeBoolean(b.met); o.writeInt(b.fetch); o.writeUTF(b.who)
            val th = b.things.toList(); o.writeInt(th.size); for (t in th) { o.writeInt(t.id); o.writeInt(t.n); o.writeInt(t.meta); o.writeInt(t.wear); o.writeInt(t.slot) } }
    }
    fun read(i: DataInputStream) {
        i.readInt(); list.clear(); loaded = true
        repeat(i.readInt()) { val b = Bundle(i.readLong(), i.readFloat(), i.readFloat(), i.readFloat(), i.readInt(), i.readUTF()); b.foe = i.readInt(); b.level = i.readInt(); b.met = i.readBoolean(); b.fetch = i.readInt(); b.who = i.readUTF()
            repeat(i.readInt()) { b.things += Thing(i.readInt(), i.readInt(), i.readInt(), i.readInt(), i.readInt()) }; list.add(b) }
    }
}
