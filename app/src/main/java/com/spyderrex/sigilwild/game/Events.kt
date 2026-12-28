package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Things that happen in the wild: every day or so a raven brings a letter about a wrecked caravan, a
 * fallen star, a named beast, a traveler in trouble, or a bounty. Kept in the game's counters, so
 * older saves need no change.
 */
class Events(private val g: Game) {
    companion object { const val NONE = 0; const val CARAVAN = 1; const val STAR = 2; const val BEAST = 3; const val RESCUE = 4; const val BOUNTY = 5; const val CALL = 6
        val names = listOf("", "Wrecked caravan", "Fallen star", "Named beast", "Traveler in trouble", "Bounty", "Worth fighting") }

    private fun get(k: String) = g.stat("ev_$k")
    private fun put(k: String, v: Int) { g.stats["ev_$k"] = v }
    val kind get() = get("kind")
    /** 0 the letter is on its way, 1 you know of it, 2 it's there in the world */
    val stage get() = get("stage")
    val x get() = get("x"); val z get() = get("z")
    private val seedNow get() = g.seed * 13 + get("day") * 977
    val raven: Mob? get() = g.mobs.firstOrNull { it.type == MobType.RAVEN && !it.dead }
    private var t = 0f; private var ravenT = 0f
    private var beast: Mob? = null; private var foes = ArrayList<Mob>(); private var victim: Mob? = null

    fun known() = kind != NONE && stage >= 1
    fun title(): String = when (kind) { BEAST -> beastName(); BOUNTY -> bountyText(); else -> names[kind.coerceIn(0, 6)] }
    private fun beastName() = listOf("Old Gnarltooth", "The Pale Sow", "Grandfather Ash", "Red Widow", "The Thing at the Ford", "Mother Mange")[abs(seedNow) % 6]
    private val bounties = listOf(Triple(MobType.HOLLOW, 6, "Hollows"), Triple(MobType.CRAWLER, 4, "Crawlers"), Triple(MobType.BOAR, 4, "Boars"), Triple(MobType.CUTTER, 3, "Thread-Cutters"), Triple(MobType.BONEGUARD, 4, "Boneguards"), Triple(MobType.SKITTERLING, 10, "Skitterlings"), Triple(MobType.BRUTE, 2, "Red Hood Brutes"), Triple(MobType.BLOATCAP, 3, "Bloatcaps"))
    private fun bounty() = bounties[get("a").coerceIn(0, bounties.size - 1)]
    private fun bountyDone() = (g.stat("kill_${bounty().first.name}") - get("start")).coerceIn(0, bounty().second)
    private fun bountyText() = "Bounty: ${bounty().third} (${bountyDone()}/${bounty().second})"

    /** One line for the screen. */
    fun line(): String? {
        if (!known()) return null
        if (kind == BOUNTY) return "✉ ${bountyText()}"
        val d = sqrt(g.dist2(g.player.x, g.player.z, x + 0.5f, z + 0.5f)).toInt()
        val what = when (kind) { CARAVAN -> "search the wreck"; STAR -> "touch the star"; BEAST -> "hunt it down"; else -> "save them" }
        return "✉ ${title()}: " + if (d < 14) what else "${d}m ${g.dirName(x - g.player.x, z - g.player.z)}"
    }

    fun step(dt: Float) {
        t -= dt; if (t > 0f) return; t = 0.5f
        if (kind == NONE) {
            // something new most mornings, once you've had a day to settle in
            if (g.day >= 2 && get("day") != g.day && g.time in 0.02f..0.45f && !g.underground && !g.worlds.away && g.riding == null) { put("day", g.day); if (g.rnd.nextFloat() < 0.75f) begin() }
            return
        }
        if (stage == 0) { ravenT += 0.5f
            if (raven == null && !g.underground && !g.dead) { val a = g.rnd.nextFloat() * 6.283f; g.mobs.add(Mob(MobType.RAVEN, g.player.x + cos(a) * 14f, g.player.y + 9f, g.player.z + sin(a) * 14f).also { it.npc = Npc("A raven", Trade.FORAGER, 0, 0, 0) }); g.sound(Sfx.CROW); g.sound(Sfx.WINGS); g.say("A raven circles down with a letter in its beak."); g.tip("raven", "A raven has a letter for you: news of something in the wild worth finding. Tap the raven (or Use when it's close) to read it.") }
            if (ravenT > 75f) { accept(false); g.say("The raven drops its letter at your feet: ${title()}.") }
            return
        }
        if (g.day > get("day") + 2) { g.say("The trail has gone cold: ${title().lowercase()}."); clear(); return }
        if (kind == BOUNTY) { if (bountyDone() >= bounty().second) finish("Your bounty is met. A raven drops a purse at your feet."); return }
        val d2 = g.dist2(g.player.x, g.player.z, x + 0.5f, z + 0.5f)
        if (stage == 1 && d2 < 46f * 46f && ready()) { spawn(); put("stage", 2) }
        if (stage != 2) return
        when (kind) {
            CARAVAN -> { val k = Game.pack(x + 1, get("y") + 1, z); val c = g.chests[k]; if (g.world.ready(x + 1, z) && (c != null && (0 until c.size).all { c.counts[it] == 0 } || g.world.get(x + 1, get("y") + 1, z) != B.CHEST)) finish("The caravan's goods are yours. Better you than the Cutters.") }
            STAR -> if (g.world.ready(x, z) && g.world.get(x, get("y"), z) != B.PEDESTAL) finish(null)
            BEAST -> { val b = beast
                if (b != null && b.dead) finish("${beastName()} is dead. They'll tell this story for years.")
                else if ((b == null || !g.mobs.contains(b)) && d2 < 40f * 40f && ready()) spawnBeast() }
            RESCUE -> {
                foes.removeAll { it.dead }
                if (foes.isEmpty() && victim != null) saved()
                else if (victim == null || !g.mobs.contains(victim!!)) { if (d2 < 40f * 40f && ready()) spawn() }
            }
        }
    }

    private fun ready() = g.world.ready(x - 5, z - 5) && g.world.ready(x + 5, z + 5) && g.world.ready(x - 5, z + 5) && g.world.ready(x + 5, z - 5)

    fun begin(force: Int = 0): Boolean {
        val r = Random(seedNow + g.level * 31 + g.stat("ev_count") * 7)
        val k = if (force > 0) force else { val opts = mutableListOf(CARAVAN, CARAVAN, STAR, RESCUE); if (g.difficulty > 0) { opts += BEAST; opts += BOUNTY; if (!g.trials.open && g.day >= 4) { opts += CALL; opts += CALL } }; if (g.stat("star") == 0 && g.stat("ev_count") >= 1) STAR else opts.random(r) }
        if (k == CALL) { put("x", floor(g.player.x).toInt()); put("z", floor(g.player.z).toInt()) }
        else if (k == BOUNTY) { put("a", if (g.day < 5) r.nextInt(3) else r.nextInt(bounties.size)); put("start", g.stat("kill_${bounty().first.name}")) }
        else {
            val spot = site(r) ?: return false
            put("x", spot.first); put("z", spot.second); put("y", 0)
        }
        put("kind", k); put("stage", 0); put("day", g.day); g.bump("ev_count"); ravenT = 0f
        beast = null; victim = null; foes.clear()
        return true
    }

    private fun site(r: Random): Pair<Int, Int>? {
        for (tries in 0 until 80) {
            val a = r.nextFloat() * 6.283f; val d = 80f + r.nextFloat() * 90f
            val sx = floor(g.player.x + cos(a) * d).toInt(); val sz = floor(g.player.z + sin(a) * d).toInt()
            if (g.hasHome && g.dist2(sx.toFloat(), sz.toFloat(), g.homeX.toFloat(), g.homeZ.toFloat()) < 70f * 70f) continue
            var lo = 999; var hi = 0; var ok = true
            for (dz in -6..6 step 3) for (dx in -6..6 step 3) {
                val h = g.world.gen.height(sx + dx, sz + dz); lo = minOf(lo, h); hi = max(hi, h)
                if (Sanctum.near(g.seed, sx + dx, sz + dz) != null || Dungeon.at(g.seed, sx + dx, sz + dz, g.world.gen) != null || g.world.gen.waterLevel(sx + dx, sz + dz) >= 0) ok = false
            }
            if (!ok || g.world.gen.grottos.hill(sx, sz, 8f) || lo <= Chunk.SEA + 1 || hi - lo > 3 || g.world.gen.biome(sx, sz) == Biome.PEAKS) continue
            return sx to sz
        }
        return null
    }

    // ------------------------------------------------------------------ the letter
    fun letter(m: Mob) {
        val text = when (kind) {
            CALL -> "\"To whoever is good at this sort of thing.\"\n\n${g.trials.letter()}"
            CARAVAN -> "\"Our wagon broke its axle and the red hoods found us before help did. We ran. Whatever they haven't carried off is yours, if you can take it from them.\"\n\n${far()}"
            STAR -> "\"A star came down in the night. I saw it from the tower: white, then gold, then a sound like a bell under the sea. Something is still singing in the hole it made.\"\n\n${far()}"
            BEAST -> "\"${beastName()} has taken three of our goats and one of our hunters. It is bigger than its kind and meaner than its years. Bring it down and you will not go home empty-handed.\"\n\n${far()}"
            RESCUE -> "\"If anyone reads this: they have me against the rocks and I don't have many arrows left. Please.\"\n\n${far()}"
            else -> "\"To whoever still holds a blade: ${bounty().second} ${bounty().third.lowercase()} fewer would let us sleep. We'll pay in silver.\""
        }
        g.dialog = Dialog("A letter: ${if (kind == BEAST) beastName() else names[kind]}", text, listOf(
            (if (kind == CALL) "I'll go" else if (kind == BOUNTY) "Take the bounty" else "Mark it and guide me there") to { gg: Game -> gg.dialog = null; gg.events.accept(true) },
            (if (kind == BOUNTY) "Take it (same thing, really)" else "Mark it on my map, I'll go later") to { gg: Game -> gg.dialog = null; gg.events.accept(false) },
            "Not this time" to { gg: Game -> gg.dialog = null; gg.events.clear(); gg.say("The raven croaks and flies off.") },
        ).filterNot { kind == BOUNTY && it.first.startsWith("Take it") || kind == CALL && it.first.startsWith("Mark it on") }, 0xFFB8B8C8)
        g.sound(Sfx.TALK, m.x, m.z)
    }
    private fun far() = "${sqrt(g.dist2(g.player.x, g.player.z, x.toFloat(), z.toFloat())).toInt()} paces, to the ${g.dirName(x - g.player.x, z - g.player.z)}. The trail will go cold in two days."

    fun accept(guide: Boolean) {
        put("stage", 1); raven?.let { it.dead = true; it.deathT = 0.5f }
        if (kind == CALL) { val k = g.trials.offer(); clear(); if (guide && !g.trials.begin(k)) g.say("The letter's directions don't make any sense from here."); return }
        if (kind != BOUNTY && guide) g.guideTo(title(), x + 0.5f, z + 0.5f)
    }

    fun clear() { put("kind", NONE); put("stage", 0); raven?.let { it.dead = true; it.deathT = 0.5f }; if (g.hasPin && abs(g.pinX - x - 0.5f) < 1f && abs(g.pinZ - z - 0.5f) < 1f) g.hasPin = false; beast = null; victim = null; foes.clear() }

    private fun finish(msg: String?) {
        val silver = 12 + g.rnd.nextInt(10) + g.level * 2
        msg?.let { g.say(it) }
        g.bump("events"); g.gainXp(12 + g.level); g.sound(Sfx.QUEST)
        g.give(I.SILVER, silver)
        if (kind == BEAST || kind == BOUNTY) { val (gid, gm) = Gear.loot(g.rnd, (g.level / 6).coerceIn(0, 3), 1, 1); g.dropAt(g.player.x + 0.8f, g.player.y + 0.6f, g.player.z, gid, 1, gm) }
        clear()
    }

    // ------------------------------------------------------------------ what's there
    private fun ground(gx: Int, gz: Int): Int { var y = g.world.surfaceY(gx, gz); while (y > 2) { val id = g.world.get(gx, y, gz); if (id > 0 && B.solid[id] && id != B.LEAVES && id != B.VIOLET_LEAVES && id != B.BLOSSOM_LEAVES && id != B.LOG && id != B.PALE_LOG) break; y-- }; return y }
    private fun foe(type: MobType, dx: Float, dz: Float, lvl: Int, champion: Boolean = false): Mob {
        val fx = x + 0.5f + dx; val fz = z + 0.5f + dz
        val m = Mob(type, fx, ground(floor(fx).toInt(), floor(fz).toInt()) + 1f, fz, lvl, champion = champion)
        g.mobs.add(m); return m
    }
    private fun clearAbove(y: Int, r: Int) { for (dz in -r..r) for (dx in -r..r) for (yy in y + 1..y + 5) if (g.world.get(x + dx, yy, z + dz) > 0) g.world.set(x + dx, yy, z + dz, B.AIR) }

    private fun spawn() {
        val lvl = g.levelHere()
        val first = get("y") == 0
        val y = if (first) ground(x, z).also { put("y", it) } else get("y")
        when (kind) {
            CARAVAN -> {
                if (first) {
                    clearAbove(y, 3)
                    for (dz in -1..1) for (dx in -2..2) g.world.set(x + dx, y, z + dz, if (dx == 0 && dz == 1) B.DIRT else B.PLANKS)       // the wagon bed, half sunk
                    for (dx in intArrayOf(-2, 2)) for (dz in intArrayOf(-2, 2)) g.world.set(x + dx, y + 1, z + dz, B.LOG)
                    g.world.set(x - 2, y + 1, z, B.TIMBER); g.world.set(x - 2, y + 2, z, B.TIMBER); g.world.set(x - 1, y + 2, z, B.THATCH); g.world.set(x - 2, y + 2, z + 1, B.THATCH)
                    g.world.set(x + 1, y + 1, z, B.CHEST); g.world.set(x, y + 1, z - 1, B.URN); g.world.set(x - 1, y + 1, z + 1, B.URN); g.world.set(x + 3, y + 1, z + 1, B.FALLEN_BRANCH)
                    val c = Inventory(18); val r = Random(seedNow); val key = Game.pack(x + 1, y + 1, z)
                    c.add(I.SILVER, 10 + r.nextInt(14)); c.add(I.CLOTH, 6); c.add(I.IRON, 3 + r.nextInt(4)); c.add(I.COOKED_MEAT, 3); c.add(I.BANDAGE, 2); c.add(I.GLIMMER, 2 + r.nextInt(3)); c.add(I.SEEDS, 6)
                    if (r.nextBoolean()) c.add(I.HEAL_DRAUGHT, 2) else c.add(I.MANA_TONIC, 2)
                    repeat(2) { val (gid, gm) = Gear.loot(r, (lvl / 2).coerceIn(0, 3), 1); c.add(gid, 1, gm) }
                    g.opened.add(key); g.chests[key] = c
                }
                if (g.difficulty > 0) { val n = if (g.difficulty >= 2) 4 else 2; for (k in 0 until n) { val a = k * 6.283f / n; foe(if (k == 0 && g.difficulty >= 2 && g.day > 5) MobType.BRUTE else MobType.CUTTER, cos(a) * 4f, sin(a) * 4f, lvl).archer = k % 2 == 1 } }
                g.say("A broken wagon, and red hoods around it.")
            }
            STAR -> {
                if (first) {
                    clearAbove(y - 1, 5)
                    for (dz in -5..5) for (dx in -5..5) { val d = sqrt((dx * dx + dz * dz).toFloat()); if (d > 5.2f) continue
                        val dep = ((5.2f - d) * 0.6f).toInt()
                        for (yy in y downTo y - dep + 1) g.world.set(x + dx, yy, z + dz, B.AIR)
                        g.world.set(x + dx, y - dep, z + dz, if (d < 1.5f) B.EMBER_VENT else if ((dx * 7 + dz * 3) % 4 == 0) B.BASALT else B.ASH) }
                    val dep = (5.2f * 0.6f).toInt(); put("y", y - dep + 1)
                    g.world.set(x, y - dep + 1, z, B.PEDESTAL)
                    for ((dx, dz) in listOf(2 to 1, -2 to -1, 1 to -3)) g.world.set(x + dx, y - ((5.2f - sqrt((dx * dx + dz * dz).toFloat())) * 0.6f).toInt() + 1, z + dz, B.AETHER_ORE)
                }
                if (g.difficulty > 0) repeat(if (g.difficulty >= 2) 3 else 1) { k -> foe(MobType.CINDER_HOUND, 6f + k, k * 2f - 2f, lvl) }
                repeat(3) { k -> g.mobs.add(Mob(MobType.WISP, x + k * 2f - 2f, y + 2f, z + 3f)) }
                g.say("A crater, still warm. Something at its heart is singing.")
            }
            BEAST -> { put("y", y); spawnBeast() }
            RESCUE -> {
                foes.clear()
                val n = Npcs.make(Random(seedNow)); n.wantN = 0
                victim = foe(MobType.SURVIVOR, 0f, 0f, 0).also { it.npc = n }
                if (g.difficulty == 0) foes.add(foe(MobType.CRAWLER, 3f, 0f, 0)) else { val c = 2 + g.difficulty; for (k in 0 until c) { val a = k * 6.283f / c; foes.add(foe(if (k % 2 == 0) MobType.CUTTER else MobType.CRAWLER, cos(a) * 3.5f, sin(a) * 3.5f, lvl)) } }
                g.say("Someone is fighting for their life up ahead!")
            }
        }
    }

    private fun spawnBeast() {
        val types = listOf(MobType.BEAR, MobType.BOAR, MobType.BEAR, MobType.CRAWLER, MobType.SHAMBLER, MobType.FROSTWOLF); val odd = listOf(MobType.BRIARBACK, MobType.GRAVEMAW, MobType.RUST_KNIGHT, MobType.DROWNED, MobType.MIMIC, MobType.BRUTE)
        beast = foe(if (g.level >= 8 && abs(seedNow / 6) % 5 < 3) odd[abs(seedNow / 30) % 6] else types[abs(seedNow) % 6], 0f, 0f, g.levelHere() + 1, champion = true).also { it.epithet = beastName(); it.aggro = false }
        g.say("${beastName()} is close. The birds have stopped.")
    }

    private fun saved() {
        val v = victim ?: return; val n = v.npc ?: return
        g.sound(Sfx.QUEST)
        val home = g.hasHome
        g.dialog = Dialog(n.name, "\"You came. I'd stopped thinking anyone would.\"\n\n${n.name} presses a purse into your hands. " + (if (home) "\"I'm a ${n.trade.title.lowercase()}, or I was. If you have a Hearth, I'd like to see it.\"" else "\"If you ever kindle a Hearth, I hope I find it.\""),
            if (home) listOf("Come home with me" to { gg: Game -> n.recruited = true; gg.npcs.add(n); gg.bump("recruit"); v.dead = true; v.deathT = 0.79f; gg.dialog = null; gg.say("${n.name} the ${n.trade.title} sets off for ${gg.townName()}.") }, "Travel safely" to { gg: Game -> gg.dialog = null })
            else listOf("Travel safely" to { gg: Game -> gg.dialog = null }), 0xFF7AD86A)
        finish(null)
    }

    /** You lift the fallen star. */
    fun takeStar(bx: Int, by: Int, bz: Int): Boolean {
        if (kind != STAR || bx != x || bz != z) return false
        g.world.set(bx, by, bz, B.AIR)
        val firstTime = g.stat("star") == 0
        g.bump("star"); g.give(I.AETHER, 4 + g.rnd.nextInt(3)); g.give(I.GLIMMER, 5)
        g.hp = g.maxHp.toFloat(); g.mana = g.maxMana.toFloat(); g.flash = 1f
        for (k in 0 until 60) { val a = k * 0.105f; g.particles.add(Particle(bx + 0.5f, by + 0.5f, bz + 0.5f, cos(a) * 5f, 4f, sin(a) * 5f, 1.4f, 0xFFFFE8A0.toInt(), 0.12f, 2f, true)) }
        if (firstTime) g.reading = "THE STARFALL STAG\n\nThe star is warm and weighs almost nothing. Inside it something lifts its head, all antlers and white fire, and looks at you as if it had been waiting for someone to come and see.\n\nYou can now call the Starfall Stag. When your Threadburst gauge is full, it answers. Choose what your burst does in Spells."
        g.say("The star's light runs up your arm and settles in your chest.")
        finish(null)
        return true
    }
}
