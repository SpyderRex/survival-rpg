package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.DeepFloor
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/** A gift of the Deep. It lasts until you come back up, and taking the same one again makes it stronger. */
enum class Boon(val title: String, val desc: String) {
    EMBER("Ember Heart", "You strike 15% harder"),
    STONE("Stone Skin", "+3 armor"),
    THREAD("Long Thread", "+25 life, and you are healed by 40"),
    SWIFT("Swift Step", "You move 7% faster"),
    EYE("Keen Eye", "+8% critical hits"),
    THIRST("Red Thirst", "Your blows heal you for 4% of their harm"),
    WELL("Deep Well", "+20 will, and spells 15% stronger"),
    ECHO("Quick Hands", "You strike 8% faster"),
    COIN("Lucky Thread", "Chests down here hold more"),
    BLESSING("Old Blessing", "Healed in full, and your Threadburst is ready"),
}

/** The dungeon that keeps going deeper: a new floor every time, a gift between floors, and a guardian every fifth. */
class Deep(private val g: Game) {
    @Volatile var floor: DeepFloor? = null
    val active get() = floor != null
    val depth get() = floor?.depth ?: 0
    var open = false
    private var found = 0
    private var bossOut = false
    private val woken = HashSet<Pair<Int, Int>>()
    private var hold = 0f
    val best get() = g.stat("deep_best")

    fun boon(b: Boon) = g.stat("deep_b_${b.name}")
    private fun put(k: String, v: Int) { g.stats["deep_$k"] = v }
    private fun get(k: String) = g.stat("deep_$k")

    // ------------------------------------------------------------------ in and out
    /** At a Deepgate on the surface. */
    fun gateDialog() {
        g.tip("deep", "Below every Deepgate is the same place: the Deep, which has no bottom. Each floor is new every time. Go as far as you dare, take a gift between floors, and leave whenever you like with everything you've found.")
        val starts = (listOf(1) + (6..(best + 1) step 5)).takeLast(4)
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        for (s in starts) opts += (if (s == 1) "Go down from the top" else "Begin at floor $s (with ${(s - 1) / 5 * 2} gifts)") to { it: Game -> it.dialog = null; begin(s) }
        opts += "Not today" to { it: Game -> it.dialog = null }
        g.dialog = Dialog("The Deep", (if (best > 0) "The deepest you have been is floor $best.\n\n" else "") + "The gate opens on a stair that shouldn't fit in the ground. Every floor is new each time. Something guards the way down, and every fifth floor has a guardian. You can come back up from any floor, and you lose nothing if you fall.", opts, 0xFFB08AFF)
    }

    private fun begin(at: Int) {
        for (b in Boon.entries) g.stats.remove("deep_b_${b.name}")
        put("rx", floor(g.player.x).toInt()); put("ry", floor(g.player.y).toInt()); put("rz", floor(g.player.z).toInt())
        put("run", get("run") + 1)
        g.bump("deep_enter")
        val gifts = (at - 1) / 5 * 2
        if (gifts > 0) offer(gifts, "Before you go down, the Deep offers a gift.") { enter(at) } else enter(at)
    }

    /** Three gifts to choose from; then on to whatever comes next. */
    private fun offer(times: Int, text: String, then: () -> Unit) {
        val picks = Boon.entries.shuffled(g.rnd).take(3)
        g.dialog = Dialog("A gift of the Deep" + (if (times > 1) "  ·  $times to choose" else ""), text, picks.map { b ->
            val have = boon(b)
            "${b.title}: ${b.desc.replaceFirstChar { it.lowercase() }}" + (if (have > 0) "  (you have $have)" else "") to { _: Game ->
                g.stats.merge("deep_b_${b.name}", 1, Int::plus)
                g.refreshGear()
                when (b) { Boon.THREAD -> g.hp = min(g.maxHp.toFloat(), g.hp + 40f); Boon.BLESSING -> { g.hp = g.maxHp.toFloat(); g.mana = g.maxMana.toFloat(); g.burst.add(100f) }; else -> {} }
                g.sound(Sfx.CHIME, pitch = 0.8f); g.say("${b.title}. ${b.desc}.")
                if (times > 1) offer(times - 1, text, then) else { g.dialog = null; then() }
            }
        }, 0xFFB08AFF, must = true)
    }

    private fun enter(d: Int) { g.arcana.clear()
        clear()
        put("slot", (get("slot") + 1) % (DeepFloor.SLOTS * DeepFloor.SLOTS)); put("depth", d); put("open", 0); put("found", 0)
        load(true)
        val f = floor ?: return
        g.travelDeep(f.startX, DeepFloor.FY + 0.1f, f.startZ)
        g.camYaw = if (f.n > 1) 0.785f else 0f
        if (d > best) { put("best", d); if (d % 5 == 1 && d > 1) g.say("A new depth. You can begin from here next time.") }
        g.bump("deep_floor")
        g.say("Floor $d. ${f.bandName}.")
        g.sound(Sfx.PORTAL, pitch = 0.7f)
    }

    /** Rebuilds the floor you were on (after entering it, or when a save is loaded). */
    fun load(fresh: Boolean = false) {
        val d = get("depth"); if (d <= 0) { floor = null; g.world.gen.deep = null; return }
        val f = DeepFloor(g.seed, get("run"), d, get("slot"))
        floor = f; g.world.gen.deep = f
        open = get("open") == 1; found = get("found"); bossOut = false; woken.clear(); woken += 0 to 0
    }

    /** Forgets everything about the floor behind you, so saves stay small. */
    private fun clear() {
        g.mobs.removeIf { DeepFloor.isDeep(floor(it.x).toInt(), floor(it.z).toInt()) && !it.tame && it.npc == null }
        g.drops.removeIf { DeepFloor.isDeep(floor(it.x).toInt(), floor(it.z).toInt()) }
        val c0 = (DeepFloor.FAR - 512) shr 4
        for (k in g.world.edits.keys) if (com.spyderrex.sigilwild.engine.Chunk.keyX(k) >= c0 && com.spyderrex.sigilwild.engine.Chunk.keyZ(k) >= c0) g.world.edits.remove(k)
        fun far(k: Long): Boolean { val (x, _, z) = Game.unpack(k); return DeepFloor.isDeep(x, z) }
        g.chests.keys.removeIf(::far); g.opened.removeIf(::far); g.lights.removeIf(::far); g.explored.clear()
    }

    /** Back to the surface, with everything you carry. */
    fun leave(home: Boolean = false) { g.arcana.clear()
        val f = floor ?: return
        clear()
        val d = f.depth
        floor = null; g.world.gen.deep = null; put("depth", 0)
        for (b in Boon.entries) g.stats.remove("deep_b_${b.name}")
        g.refreshGear(); g.hp = min(g.hp, g.maxHp.toFloat())
        if (!home) { g.travelDeep(get("rx") + 0.5f, get("ry").toFloat(), get("rz") + 0.5f); g.say("You climb back into daylight. You reached floor $d.") }
    }

    // ------------------------------------------------------------------ things on a floor
    /** Handles the Deep's own stones and gates. Returns true if it was one of them. */
    fun interact(x: Int, y: Int, z: Int, id: Int): Boolean {
        val f = floor ?: return false
        when (id) {
            B.DEEP_GATE -> {
                val u = f.upGate()
                if (x == u[0] && z == u[2]) { g.dialog = Dialog("The way back", "Return to the surface? You keep everything you've found. The gifts of the Deep stay behind.", listOf("Go up" to { it: Game -> it.dialog = null; leave() }, "Stay" to { it: Game -> it.dialog = null }), 0xFFB08AFF); return true }
                if (!open) { g.say("The gate is dark. " + task()); g.sound(Sfx.NO); return true }
                reward(f)
                offer(1, "Floor ${f.depth} is behind you. The Deep offers a gift. Choose one, and go down.") { enter(f.depth + 1) }
            }
            B.TABLET -> g.reading = "Cut into the stone:\n\n\"Three runes keep the way. Wake first ${B.RUNE_NAMES[f.order[0]]}, then ${B.RUNE_NAMES[f.order[1]]}, and last ${B.RUNE_NAMES[f.order[2]]}.\nWake them wrongly, and others wake instead.\""
            in B.RUNE0..B.RUNE0 + 5 -> {
                val r = id - B.RUNE0
                if (found < 3 && f.order[found] == r) {
                    found++; put("found", found); g.world.set(x, y, z, B.RUNE_LIT); g.sound(Sfx.CHIME, x + 0.5f, z + 0.5f, 0.8f + found * 0.15f)
                    if (found == 3) unseal() else g.say("The Rune of ${B.RUNE_NAMES[r]} wakes. ${3 - found} to go.")
                } else {
                    g.say("Wrong rune. The light goes out of the others, and something stirs.")
                    g.sound(Sfx.ROAR, pitch = 1.3f); found = 0; put("found", 0)
                    for (k in 0 until 3) { val m = f.markAt(k); if (g.world.get(m[0], m[1], m[2]) == B.RUNE_LIT) g.world.set(m[0], m[1], m[2], B.RUNE0 + f.stones[k]) }
                    repeat(2 + f.depth / 8) { spawn(f, pick(f), g.player.x + g.rnd.nextFloat() * 6 - 3, g.player.z + g.rnd.nextFloat() * 6 - 3, false)?.aggro = true }
                }
            }
            B.PEDESTAL -> {
                g.world.set(x, y, z, B.PEDESTAL_EMPTY); found++; put("found", found); g.sound(Sfx.CHIME, x + 0.5f, z + 0.5f, 0.9f + found * 0.12f)
                if (found >= 3) unseal() else g.say("A shard of the gate, cold and humming. ${3 - found} to go.")
            }
            else -> return false
        }
        g.delve.refresh()
        return true
    }

    private fun unseal() {
        open = true; put("open", 1); g.sound(Sfx.STONES, pitch = 0.7f); g.sound(Sfx.QUEST); g.say("Far off, a gate shudders awake. The way down is open.")
        g.pop(g.player.x, g.player.y + 2.4f, g.player.z, "The way down is open", 0xFFB08AFF.toInt()); g.delve.refresh()
    }

    /** What still keeps the gate shut. */
    fun task(): String = when (floor?.kind) {
        DeepFloor.WARDEN -> "A Warden holds it shut. Find it and bring it down."
        DeepFloor.RUNES -> "Three runes must be woken, in the order the tablet tells."
        DeepFloor.SHARDS -> "It is missing three shards. They lie somewhere on this floor."
        else -> "The guardian of this floor still stands."
    }

    private fun reward(f: DeepFloor) {
        g.gainXp(4 + f.depth)
        g.give(I.GLIMMER, 1 + f.depth / 3)
        if (f.kind == DeepFloor.GUARDIAN) { g.give(I.AETHER, 2 + f.depth / 5); g.give(I.HEAL_DRAUGHT, 1) }
        val mile = "deep_mile_${f.depth}"
        if (f.depth % 5 == 0 && g.stat(mile) == 0) {
            g.stats[mile] = 1
            val (id, m) = Gear.loot(g.rnd, 3, 2, min(4, 2 + f.depth / 10)); g.give(id, 1, false, m)
            if (f.depth % 10 == 0) g.arcana.find(Where.DEEP, "Floor ${f.depth}. It was scratched into the wall, by somebody who got this far.", min(5, 3 + f.depth / 20)) else g.arcana.rune("Floor ${f.depth}. It was lying in the dust, face up.")
            g.say("First time past floor ${f.depth}: the Deep gives up something fine.")
        }
    }

    fun loot(x: Int, y: Int, z: Int): Inventory {
        val f = floor ?: return Inventory(18)
        val c = Inventory(18); val r = java.util.Random(f.seed * 7L + f.run * 131L + x * 31L + z)
        val rk = kotlin.random.Random(r.nextLong()); val luck = boon(Boon.COIN)
        c.add(I.GLIMMER, 1 + rk.nextInt(3) + luck); c.add(I.ARROW, 6 + rk.nextInt(8))
        c.add(listOf(I.HEAL_DRAUGHT, I.MANA_TONIC, I.STEW, I.BANDAGE).random(rk), 1 + rk.nextInt(2))
        if (rk.nextFloat() < 0.4f + f.depth * 0.03f) c.add(I.AETHER, 1 + f.depth / 6)
        if (rk.nextFloat() < 0.5f) c.add(listOf(I.IRON, I.SILVER, I.STEEL).random(rk), 2 + rk.nextInt(3) + luck)
        repeat(1 + (if (rk.nextFloat() < 0.25f + luck * 0.25f) 1 else 0)) { val (id, m) = Gear.loot(rk, min(3, f.depth / 4), 1 + luck, min(3, f.depth / 6)); c.add(id, 1, m) }
        g.bump("deep_chest")
        return c
    }

    // ------------------------------------------------------------------ what lives here
    private fun pick(f: DeepFloor): MobType {
        val r = g.rnd.nextFloat()
        if (f.depth >= 3) g.nightfolk.hall(f.depth, f.band)?.let { return it }
        if (f.depth >= 5 && g.rnd.nextFloat() < min(0.28f, 0.08f + f.depth * 0.012f)) return when (g.rnd.nextInt(3)) { 0 -> MobType.RUST_KNIGHT; 1 -> MobType.HEXER; else -> MobType.SHADE }
        return when (f.band) {
            0 -> if (r < 0.5f) MobType.HOLLOW else if (r < 0.75f) MobType.CRAWLER else MobType.BONEGUARD
            1 -> if (r < 0.45f) MobType.CINDER_HOUND else if (r < 0.75f) MobType.BONEGUARD else MobType.HOLLOW
            2 -> if (r < 0.4f) MobType.SHAMBLER else if (r < 0.75f) MobType.CRAWLER else MobType.HOLLOW
            3 -> if (r < 0.5f) MobType.FROSTWOLF else if (r < 0.8f) MobType.BONEGUARD else MobType.HOLLOW
            else -> if (r < 0.35f) MobType.WARDEN else if (r < 0.7f) MobType.BONEGUARD else MobType.CUTTER
        }
    }
    fun mobLevel() = (depth * 0.7f).toInt() + ((g.level - 1) * g.rule.pace * 0.5f).toInt()

    private fun spawn(f: DeepFloor, t: MobType, x0: Float, z0: Float, champ: Boolean): Mob? {
        val m = Mob(t, x0, DeepFloor.FY.toFloat(), z0, mobLevel(), champion = champ)
        for (k in 0 until 24) {
            if (m.free(g.world, m.x, m.y, m.z)) { g.mobs.add(m); return m }
            m.x = x0 + cos(k * 0.785f) * (1f + k / 8); m.z = z0 + sin(k * 0.785f) * (1f + k / 8)
        }
        return null
    }

    fun step(dt: Float) {
        val f = floor ?: return
        // however you got out, the floor lets go of you
        if (!DeepFloor.isDeep(floor(g.player.x).toInt(), floor(g.player.z).toInt())) { leave(true); return }
        hold -= dt; if (hold > 0f) return
        hold = 0.4f
        // rooms wake as you come near, so the whole floor isn't on your heels at once
        for (i in 0 until f.n) for (j in 0 until f.n) {
            if ((i to j) in woken) continue
            val cx = f.cx(i) + 0.5f; val cz = f.cz(j) + 0.5f
            val d2 = g.dist2(cx, cz, g.player.x, g.player.z)
            if (d2 > 17f * 17f || !g.world.ready(f.cx(i), f.cz(j)) || !g.world.ready(f.cx(i) + 4, f.cz(j) + 4) || !g.world.ready(f.cx(i) - 4, f.cz(j) - 4)) continue
            woken += i to j
            val end = i == f.endI && j == f.endJ
            if (end) {
                if (open) continue
                if (f.kind == DeepFloor.GUARDIAN) {
                    val t = g.guardians.title(f.depth); val m = g.guardians.raise(t, cx, DeepFloor.FY.toFloat(), cz - 2.5f, mobLevel()); m.homeZ = cz; m.aggro = d2 < 100f
                    bossOut = true; g.say("${g.guardians.barTitle(m)} ${if (t == MobType.SNIP) "wait" else "waits"} in the last hall."); g.sound(Sfx.ROAR_BIG, cx, cz, 0.8f)
                    continue
                }
                if (f.kind == DeepFloor.WARDEN) { spawn(f, if (f.band == 1) MobType.CINDER_HOUND else if (f.band == 3) MobType.FROSTWOLF else MobType.WARDEN, cx, cz - 2.5f, true)?.let { it.raider = false; wardenId = it.id }; repeat(1 + f.depth / 7) { spawn(f, pick(f), cx + 2f, cz + 2f - it, false) }; continue }
            }
            var n = if (g.difficulty == 0) 0 else 1 + g.rnd.nextInt(2) + min(2, f.depth / 6)
            if (f.marks.contains(i to j) && g.difficulty > 0) n++
            if (g.difficulty >= 3) n++
            repeat(n) { spawn(f, pick(f), cx + g.rnd.nextFloat() * 5 - 2.5f, cz + g.rnd.nextFloat() * 5 - 2.5f, g.difficulty > 0 && g.rnd.nextFloat() < 0.04f + f.depth * 0.004f) }
        }
        // a floor whose keeper has slipped away somehow must never be a dead end
        if (!open && (f.kind == DeepFloor.WARDEN || f.kind == DeepFloor.GUARDIAN) && (f.endI to f.endJ) in woken && g.mobs.none { !it.dead && (it.type.boss || it.id == wardenId) }) {
            missing++; if (missing > 12) { missing = 0; woken -= f.endI to f.endJ }
        } else missing = 0
        // mushroom-folk are no friends of yours down here
        for (m in g.mobs) if (m.type == MobType.SHAMBLER && !m.dead && m.distTo(g.player) < 9f) m.aggro = true
    }
    private var wardenId = -1; private var missing = 0

    fun onKill(m: Mob) {
        val f = floor ?: return
        if (open) return
        if (f.kind == DeepFloor.GUARDIAN && m.type.boss && g.guardians.over(m) || f.kind == DeepFloor.WARDEN && m.id == wardenId) unseal()
    }

    /** The card and the thread of light: what to do on this floor. */
    fun steps(): Pair<List<Objective.Step>, IntArray?> {
        val f = floor ?: return emptyList<Objective.Step>() to null
        val out = ArrayList<Objective.Step>(); val fy = DeepFloor.FY
        val end = f.downGate()
        var t: IntArray? = null
        when (f.kind) {
            DeepFloor.RUNES -> {
                val now = f.order.getOrNull(found)
                out += Objective.Step("Wake the runes: ${f.order.joinToString(", ") { B.RUNE_NAMES[it] }}" + (if (!open && found > 0) " ($found of 3)" else ""), open)
                if (!open && now != null) { val m = f.markAt(f.stones.indexOf(now)); t = intArrayOf(m[0], fy, m[2]) }
            }
            DeepFloor.SHARDS -> {
                out += Objective.Step("Find the gate's three shards ($found of 3)", open)
                if (!open) t = (0 until 3).map { f.markAt(it) }.filter { g.world.get(it[0], it[1], it[2]) != B.PEDESTAL_EMPTY }.minByOrNull { g.dist2(it[0].toFloat(), it[2].toFloat(), g.player.x, g.player.z) }?.let { intArrayOf(it[0], fy, it[2]) }
            }
            DeepFloor.WARDEN -> { out += Objective.Step("Bring down the Warden", open); if (!open) t = end }
            else -> { out += Objective.Step("Defeat the guardian", open); if (!open) t = end }
        }
        out += Objective.Step("Step through the gate to floor ${f.depth + 1}", false)
        return out to (t ?: end)
    }
}
