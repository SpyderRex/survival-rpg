package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Red nights: every week or so the sun comes up the wrong color, and everything that lives in the dark comes out at once. Stay by your Hearth and
 * nothing happens to you. Go out, and there's a great deal to be won. And somewhere in it there's a rider.
 */
class Nights(private val g: Game) {
    private val r get() = g.rnd
    @Volatile var on = false; private set
    /** How red the sky is, for the picture. */
    @Volatile var red = 0f; private set
    private var t = 0f; private var told = -1; private var out = 0f; private var felled = 0; private var start = 0; private var rode = false; private var hornT = 0f
    private var next get() = g.stat("red_next"); set(v) { g.stats["red_next"] = v }
    val count get() = felled

    fun step(dt: Float) {
        val want = if (on) 1f else if (next == g.day && g.rule.redNight > 0 && !g.worlds.away && g.time in 0.44f..0.5f) 0.4f else 0f; red += (want - red) * min(1f, dt * 0.5f)
        if (on && !g.underground && !g.worlds.away && !home()) { out += dt; val k = g.stat("slain_all") - start; if (k != felled) felled = k }
        t -= dt; if (t > 0f) return; t = 1f
        if (g.rule.redNight == 0 || g.tutor.on || g.tutor.calm) { on = false; return }
        if (g.day < 7) return
        if (next == 0) next = g.day + 1 + r.nextInt(2)
        if (next < g.day && !on) next = g.day + r.nextInt(2)
        if (!on && next == g.day && told != g.day && !g.isNight && g.time < 0.45f && !g.worlds.away) { told = g.day; g.say("The sun came up red this morning. Tonight won't be an ordinary night."); g.tip("rednight", "A red night is coming. Your Hearth keeps you safe, as always, and you can sleep through it if you like. But if you go out, everything is out there too, stronger and in greater numbers, and it carries more. See it through to dawn outside and there's a prize.") }
        if (!on && next == g.day && g.isNight && !g.worlds.away) { on = true; out = 0f; felled = 0; start = g.stat("slain_all"); rode = false; hornT = 0f; g.say("The moon comes up red."); g.sound(Sfx.DRUMS, pitch = 0.7f); g.sound(Sfx.WOLF, pitch = 0.7f) }
        if (on && !g.isNight) dawn()
        if (on && !rode && out > 45f && !g.underground && !home() && g.realms.field == null && g.mobs.none { it.type.boss && !it.dead } && g.dialog == null && (g.difficulty >= 2 || g.stat("rednights") >= 2)) { if (hornT == 0f) { hornT = 1f; g.sound(Sfx.ELK, pitch = 0.45f); g.sound(Sfx.HOWL, pitch = 0.6f); g.say("A horn, a long way off, and then not such a long way off.") } else if (++hornT > 9f) ride() }
    }
    private fun home() = g.atCamp() || g.towns.safe(g.player.x, g.player.z)
    private fun ride() {
        rode = true; val p = g.player
        for (k in 0 until 20) { val a = r.nextFloat() * 6.283f; val x = p.x + cos(a) * 26f; val z = p.z + sin(a) * 26f; val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (!g.world.ready(bx, bz) || g.world.waterY(bx, bz) > 0) continue
            val m = Mob(MobType.HUNTSMAN, x, g.foes.ground(x, z), z, g.levelHere() + 1); m.aggro = true; m.skillA = 2.5f; m.skillB = 4f; m.maxHp = (m.maxHp * (0.8f + g.level * 0.02f)).toInt(); m.hp = m.maxHp; g.mobs.add(m); g.sound(Sfx.ROAR_BIG, x, z, 1.2f); g.say("The Pale Huntsman has your trail."); g.tip("huntsman", "He rides in straight lines. Get something solid between you and he'll ride right into it. Roll aside from the charge, and don't stand in the snare."); return }
    }
    fun huntsman(m: Mob) {
        g.bump("boss"); g.gainXp(110 + m.level * 6); g.sound(Sfx.VICTORY); repeat(2) { k -> val (a, b) = Gear.loot(r, 4, 2, if (k == 0) 3 else 2); g.dropAt(m.x + k - 0.5f, m.y + 0.6f, m.z, a, 1, b) }; g.dropAt(m.x, m.y + 0.6f, m.z + 0.6f, I.AETHER, 5 + r.nextInt(3)); g.give(I.SILVER, 60 + g.level * 3); g.arcana.find(Where.BEAST, "It was round his neck, on a cord, with a great many others that weren't yours.", 4)
        if (g.stat("kill_HUNTSMAN") == 0) g.reading = "THE PALE HUNTSMAN\n\nThe stag goes on for a little way without him, and then it stops, and looks back, and is only a stag. It walks off into the trees.\n\nWhere he fell there's a horn, cracked right through. You leave it there. You have a feeling he'll want it."
        g.say("The Pale Huntsman is unhorsed, and the night lets out its breath.")
    }
    private fun dawn() {
        on = false; next = g.day + g.rule.redNight + r.nextInt(3); g.bump("rednights"); if (felled < 5 || out < 40f) { g.say("The red goes out of the sky."); return }
        val k = 1 + felled / 12; g.gainXp(20 + felled * 2); g.give(I.SILVER, 20 + felled * 3 + g.level); val (a, b) = Gear.loot(r, (g.level / 6 + 1).coerceIn(1, 4), 1, min(4, 1 + k)); g.dropAt(g.player.x + 0.8f, g.player.y + 0.7f, g.player.z, a, 1, b); if (felled >= 15 || g.difficulty >= 3) g.arcana.rune("It was lying in the grass, at first light, where the last of them had been.")
        g.sound(Sfx.VICTORY); g.say("Dawn. You stood out there all night, and $felled of them didn't.")
    }
    val line: String? get() = if (!on || g.worlds.away) null else if (home()) "Red night: safe by the Hearth" else "RED NIGHT  ·  $felled felled"
    /** How much busier the dark is. */
    val crowd get() = if (on) 1.5f else 1f
}

/**
 * Trials: fights you go looking for. A ring of stones that sends you wave after wave for as long as you can stand it, red hood strongholds with
 * somebody locked up inside, and places where somebody has lit three black candles and the air is coming undone. There's always one to be had.
 */
class Trials(private val g: Game) {
    companion object { const val NONE = 0; const val STONES = 1; const val HOLD = 2; const val RIFT = 3
        val names = listOf("", "The Ring of Stones", "A red hood stronghold", "The Undone Place") }
    var kind = NONE; private set
    var x = 0; private set; var z = 0; private set
    private var y = 0; private var stage = 0; private var wave = 0; private var level = 0; private var day = 0; private var rest = 0f; private var gone = 0f; private var beat = 0f; private var t = 0f; private var left = 0; private var pot = 0
    private val foes = ArrayList<Mob>()
    private val r get() = g.rnd
    private val p get() = g.player
    val open get() = kind != NONE
    fun holdOff(n: Int) { if (open) day += n }
    fun best() = g.stat("trial_best")

    private fun about(k: Int) = when (k) {
        STONES -> "Eight stones in a ring, older than the road that goes round them. Put your hand on the middle one and they'll send something to fight you, and then something else, for as long as you want to stay. The longer you last, the more they give." + (if (best() > 0) " Your best so far is wave ${best()}." else "")
        HOLD -> "Red hoods have put up a palisade and moved in. They've got a chest, and they've got somebody locked up. Clear them out and you can have both."
        else -> "Somebody has lit three black candles in a field, and the air between them is coming undone. Things are climbing out. Put out the candles and it'll close. There'll be something in the way." }

    /** From the Hearth: there's always something. */
    fun hearthOption(): Pair<String, (Game) -> Unit>? {
        if (g.difficulty == 0 || g.worlds.away || g.day < 3) return null
        if (open) return "About ${names[kind].replaceFirstChar { it.lowercase() }}" to { q: Game -> q.dialog = Dialog(names[kind], about(kind), listOf("Show me the way" to { w: Game -> w.dialog = null; w.guideTo(names[kind], x + 0.5f, z + 0.5f) }, "Forget about it" to { w: Game -> w.dialog = null; clear(); w.say("Somebody else's problem, then.") }, "Later" to { w: Game -> w.dialog = null }), 0xFFFF9A7A) }
        return "Is there anything out there worth fighting?" to { q: Game -> board() }
    }
    private fun board() {
        g.dialog = Dialog("Worth fighting", "They look at each other. There's always something.\n\nHow hard these are depends on how far out they are, how strong you are, and your difficulty (${g.rule.name}).", listOf(
            "The Ring of Stones: wave after wave" to { q: Game -> show(STONES) }, "A red hood stronghold: clear it out" to { q: Game -> show(HOLD) }, "The Undone Place: put out the candles" to { q: Game -> show(RIFT) }, "Not today" to { q: Game -> q.dialog = null }), 0xFFFF9A7A)
    }
    private fun show(k: Int) { g.dialog = Dialog(names[k], about(k), listOf("Take me there" to { q: Game -> q.dialog = null; if (!begin(k)) q.say("Nobody can remember quite where it was. Ask again somewhere else.") }, "Something else" to { q: Game -> board() }), 0xFFFF9A7A) }
    fun letter(): String = about(offer())
    /** Which one the raven has news of. */
    fun offer() = 1 + (g.day + g.stat("trials")) % 3

    fun begin(k: Int, dist: Float = 0f): Boolean {
        clear(); val near = if (dist > 0f) dist else 90f
        for (tries in 0 until 160) { val a = r.nextFloat() * 6.283f; val d = near + r.nextFloat() * (60f + tries); val sx = floor(p.x + cos(a) * d).toInt(); val sz = floor(p.z + sin(a) * d).toInt(); if (!flat(sx, sz)) continue
            kind = k; x = sx; z = sz; stage = 0; wave = 0; day = g.day; pot = 0; g.guideTo(names[k], x + 0.5f, z + 0.5f); return true }
        return false
    }
    private fun flat(sx: Int, sz: Int): Boolean {
        if (g.hasHome && g.dist2(sx.toFloat(), sz.toFloat(), g.homeX.toFloat(), g.homeZ.toFloat()) < (g.townRadius() + 30f).let { it * it } || g.towns.safe(sx.toFloat(), sz.toFloat())) return false; if (g.world.gen.grottos.hill(sx, sz, 14f)) return false; var lo = 999; var hi = 0
        for (dz in -10..10 step 5) for (dx in -10..10 step 5) { val h = g.world.gen.height(sx + dx, sz + dz); lo = min(lo, h); hi = max(hi, h); if (Sanctum.near(g.seed, sx + dx, sz + dz) != null || Dungeon.at(g.seed, sx + dx, sz + dz, g.world.gen) != null || g.world.gen.waterLevel(sx + dx, sz + dz) >= 0) return false }
        return lo > Chunk.SEA + 1 && hi - lo <= 4 && g.world.gen.biome(sx, sz) != Biome.PEAKS }
    fun clear() { if (g.hasPin && g.pinName == names[kind]) g.hasPin = false; for (m in foes) if (!m.dead) g.mobs.remove(m); foes.clear(); kind = NONE; stage = 0; wave = 0 }

    private fun ready() = listOf(-10 to -10, 10 to -10, -10 to 10, 10 to 10).all { (a, b) -> g.world.ready(x + a, z + b) }
    private fun ground(gx: Int, gz: Int) = floor(g.foes.ground(gx + 0.5f, gz + 0.5f)).toInt()
    fun step(dt: Float) {
        if (kind == NONE || g.worlds.away || g.deep.active || g.space.active) return
        t -= dt; if (rest > 0f) rest -= dt; if (t > 0f) return; t = 0.35f
        val d2 = g.dist2(p.x, p.z, x + 0.5f, z + 0.5f)
        if (stage == 0) { if (d2 < 44f * 44f && ready() && !g.underground) { raise(); stage = 1 } else if (g.day > day + 6) { g.say("Whatever was going on out there, it's over now."); clear() }; return }
        foes.removeAll { it.dead || !g.mobs.contains(it) }
        when (kind) { STONES -> stones(d2); HOLD -> hold(d2); RIFT -> rift(d2) }
    }

    /** What stands there. */
    private fun raise() {
        level = g.levelHere(); y = ground(x, z); val w = g.world; fun put(bx: Int, by: Int, bz: Int, id: Int) { if (w.get(bx, by, bz) != id) w.set(bx, by, bz, id) }
        for (dz in -7..7) for (dx in -7..7) if (dx * dx + dz * dz <= 56) { val gy = ground(x + dx, z + dz); for (yy in gy..gy + 5) if (w.get(x + dx, yy, z + dz) > 0) put(x + dx, yy, z + dz, B.AIR) }
        when (kind) {
            STONES -> { for (k in 0 until 8) { val a = k * 0.7854f; val bx = x + Math.round(cos(a) * 9f); val bz = z + Math.round(sin(a) * 9f); val gy = ground(bx, bz); for (yy in 0..(2 + k % 2)) put(bx, gy + yy, bz, if (yy == 2) B.OBELISK_LIT else B.POLISHED_STONE) }; put(x, y, z, B.POLISHED_STONE); put(x, y + 1, z, B.LANTERN); g.say("Eight stones, and one in the middle. It's humming."); g.tip("stones", "Touch the middle stone when you're ready, and the first wave comes. Between waves you can stop and take what you've won, or go on. Leave the ring and it's over. If you fall, what you'd won so far is lost.") }
            HOLD -> { val s = 7; for (k in -s..s) for ((bx, bz) in listOf(k to -s, k to s, -s to k, s to k)) { if (abs(k) <= 1 && bz == s) continue; val gy = ground(x + bx, z + bz); for (yy in 0..(if ((bx + bz) and 1 == 0) 2 else 1)) put(x + bx, gy + yy, z + bz, B.LOG) }
                put(x - 3, y, z - 2, B.CAMPFIRE); g.lights.add(Game.pack(x - 3, y, z - 2)); for (dx in 2..5) for (dz in -5..-2) { put(x + dx, y + 3, z + dz, B.THATCH); if ((dx == 2 || dx == 5) && (dz == -5 || dz == -2)) for (yy in 0..2) put(x + dx, y + yy, z + dz, B.TIMBER) }
                val key = Game.pack(x, y, z - 5); put(x, y, z - 5, B.CHEST); val c = Inventory(18); val q = kotlin.random.Random(g.seed + x * 31 + z); c.add(I.SILVER, 30 + q.nextInt(30) + level * 6); c.add(I.STEEL, 2 + q.nextInt(4)); c.add(I.HEAL_DRAUGHT, 2); c.add(I.GLIMMER, 4 + q.nextInt(4)); c.add(I.AETHER, 1 + q.nextInt(3)); c.add(I.GOLD, 1 + q.nextInt(3)); repeat(2) { val (a, b) = Gear.loot(q, (level / 2 + 1).coerceIn(1, 4), 1, 2); c.add(a, 1, b) }; g.opened.add(key); g.chests[key] = c
                val n = (4 + g.difficulty * 2 + min(4, level / 2)); for (k in 0 until n) { val a = k * 6.283f / n; foe(when { k == 0 -> MobType.BRUTE; k % 4 == 1 -> MobType.FIREBRAND; k % 4 == 2 && level >= 3 -> MobType.BRUTE; else -> MobType.CUTTER }, cos(a) * 3.8f, sin(a) * 3.8f, k == 0).also { if (it.type == MobType.CUTTER) it.archer = k % 2 == 1; if (k == 0) it.epithet = captain(); it.aggro = false } }
                g.say("Palings, smoke, and red hoods. ${captain()} is in there.") }
            RIFT -> { for (k in 0 until 3) { val a = k * 2.094f; foe(MobType.CANDLE, cos(a) * 6.5f, sin(a) * 6.5f) }; g.say("Three black candles, burning straight up in the wind."); g.sound(Sfx.GHOST, x + 0.5f, z + 0.5f, 0.6f) } }
    }
    private fun captain() = listOf("Captain Marrow", "Old Snips", "Red Hanna", "The Tallyman", "Ruddock", "Mistress Shears")[abs(x * 7 + z) % 6]
    private fun foe(type: MobType, dx: Float, dz: Float, champ: Boolean = false): Mob { var fx = x + 0.5f + dx; var fz = z + 0.5f + dz; val m = Mob(type, fx, g.foes.ground(fx, fz) + 0.1f, fz, level + wave / 3, champion = champ); for (k in 0 until 10) { if (m.free(g.world, m.x, m.y, m.z)) break; fx = x + 0.5f + dx * (1f - k * 0.08f); fz = z + 0.5f + dz * (1f - k * 0.08f); m.x = fx; m.z = fz; m.y = g.foes.ground(fx, fz) + 0.1f }
        m.homeX = x + 0.5f; m.homeZ = z + 0.5f; g.mobs.add(m); foes.add(m); return m }

    // ------------------------------------------------------------------ the ring
    fun act(): Game.WorldAct? { if (kind != STONES || stage != 1 || g.dist2(p.x, p.z, x + 0.5f, z + 0.5f) > 3f * 3f || abs(p.y - y) > 3f) return null; return Game.WorldAct("Touch\nthe stone") { stage = 2; wave = 0; pot = 0; level = g.levelHere(); rest = 2.5f; g.sound(Sfx.CHIME, pitch = 0.5f); g.say("The stones wake up, one after another, all the way round.") } }
    private fun pool(w: Int): MobType { val l = ArrayList<MobType>(); val day = g.daylight > 0.55f; l += listOf(MobType.CRAWLER, MobType.SKITTERLING, if (day) MobType.CUTTER else MobType.HOLLOW); if (w >= 2) l += listOf(MobType.BONEGUARD, MobType.CUTTER, MobType.FROSTWOLF); if (w >= 4) l += listOf(MobType.BLOATCAP, MobType.FIREBRAND, MobType.CINDER_HOUND, MobType.BRIARBACK); if (w >= 6) l += listOf(MobType.BRUTE, MobType.HEXER, MobType.RIMEWRAITH, MobType.GRAVECALLER); if (w >= 8) l += listOf(MobType.RUST_KNIGHT, MobType.SHADE, MobType.GAZER, MobType.GRAVEMAW); return l.random(r) }
    private fun stones(d2: Float) {
        if (stage != 2) return
        if (g.dead) { g.say("The stones go quiet. They'll be here."); stage = 1; for (m in foes) g.mobs.remove(m); foes.clear(); return }
        gone = if (d2 > 17f * 17f) gone + 0.35f else 0f; if (gone > 5f) { g.say("You leave the ring, and the stones go dark."); pay(); return }; if (gone > 0.3f && gone < 0.8f) g.say("Don't leave the ring, unless you mean to stop.")
        if (foes.isNotEmpty() || rest > 0f || g.dialog != null) return
        if (wave > 0 && beat != wave.toFloat()) { beat = wave.toFloat(); pot = wave; if (wave > best()) g.stats["trial_best"] = wave; g.bump("trial_waves"); g.gainXp(4 + wave * 2); g.hp = min(g.maxHp.toFloat(), g.hp + g.maxHp * 0.12f); g.sound(Sfx.QUEST); rest = 3f
            if (wave % 5 == 0) { g.dialog = Dialog("Wave $wave", "The stones wait. You've won ${prize(wave)}.\n\nWave ${wave + 1} will be worse." + (if ((wave + 5) % 10 == 0) " There's something bigger, a few waves on." else ""), listOf("Go on" to { q: Game -> q.dialog = null; rest = 2f }, "That's enough. I'll take it." to { q: Game -> q.dialog = null; pay() }), 0xFFFFD070, must = true); return }
            g.say("Wave $wave is done. Breathe."); return }
        wave++; val n = (2 + wave / 2 + g.difficulty).coerceAtMost(7 + g.difficulty)
        if (wave % 10 == 0) { val m = g.guardians.raise(Guardians.halls[(wave / 10 - 1 + g.stat("trials")) % Guardians.halls.size], x + 0.5f, g.foes.ground(x + 0.5f, z - 4.5f) + 0.1f, z - 4.5f, level + wave / 4); foes.add(m); g.mobs.filter { it.type == MobType.SEVER && !it.dead }.forEach { foes.add(it) }; g.say("Wave $wave. The ground shakes, once."); g.sound(Sfx.ROAR_BIG, x + 0.5f, z + 0.5f); return }
        val a0 = r.nextFloat() * 6.283f; val same = if (wave % 4 == 3) pool(wave) else null
        for (k in 0 until n) { val a = a0 + k * 6.283f / n; foe(same ?: pool(wave), cos(a) * 7.6f, sin(a) * 7.6f, wave % 5 == 0 && k == 0).also { it.aggro = true; g.nightfolk.puff(it.x, it.y + 0.8f, it.z, 8, 0xFFFFE0A0, 2f, 0.1f, true) } }
        g.sound(Sfx.DRUMS, x + 0.5f, z + 0.5f); g.say("Wave $wave" + (if (wave % 5 == 0) ", and something with a name." else "."))
    }
    private fun prize(w: Int) = listOfNotNull("${8 * w + w * w / 2} silver", "${1 + w / 2} glimmer", if (w >= 3) "${w / 3} aether" else null, if (w >= 5) "${w / 5} piece${if (w >= 10) "s" else ""} of gear" else null, if (w >= 15) "${w / 15 * 2} echoes" else null, if (w >= 10) "a sigil" else if (w >= 5) "a rune" else null).joinToString(", ")
    private fun pay() {
        val w = pot; for (m in foes) g.mobs.remove(m); foes.clear(); if (w == 0) { stage = 1; return }
        g.give(I.SILVER, 8 * w + w * w / 2); g.give(I.GLIMMER, 1 + w / 2); if (w >= 3) g.give(I.AETHER, w / 3); if (w >= 15) g.give(I.ECHO, w / 15 * 2); repeat(min(5, w / 5)) { k -> val (a, b) = Gear.loot(r, (1 + w / 5).coerceIn(1, 5), 1, min(4, 1 + w / 8)); g.dropAt(p.x + 0.8f - k * 0.4f, p.y + 0.7f, p.z + 0.4f, a, 1, b) }
        if (w >= 10) g.arcana.find(Where.BEAST, "It was cut into the middle stone. You're sure it wasn't there before.", min(5, 3 + w / 15)) else if (w >= 5) g.arcana.rune("The middle stone was holding it out to you.")
        g.sound(Sfx.VICTORY); g.say("The stones pay up: ${prize(w)}."); g.bump("trials"); clear()
    }

    // ------------------------------------------------------------------ the stronghold, and the candles
    private fun hold(d2: Float) {
        if (d2 > 80f * 80f) { if (foes.isEmpty()) return }
        if (g.mobs.none { it in foes } && d2 < 60f * 60f && foes.isEmpty()) {
            g.bump("trials"); g.gainXp(40 + level * 5); g.sound(Sfx.VICTORY); if (r.nextFloat() < 0.5f) g.arcana.rune("${captain()} had it sewn into a hood."); val n = Npcs.make(r); n.wantN = 0; val home = g.hasHome; val at = clearAfter()
            g.dialog = Dialog(n.name, "Behind the tent there's a cage, and in the cage there's ${n.name}, who has been listening to all of this with great interest.\n\n\"Are they gone? All of them? Oh, well *done*.\"\n\nThe chest at the back is yours too.", if (home) listOf("Come home with me" to { q: Game -> n.recruited = true; q.npcs.add(n); q.bump("recruit"); q.dialog = null; q.say("${n.name} the ${n.trade.title} sets off for ${q.townName()}.") }, "Travel safely" to { q: Game -> q.dialog = null }) else listOf("Travel safely" to { q: Game -> q.dialog = null }), 0xFF7AD86A); at() }
        else if (foes.any { it.aggro }) for (m in foes) if (!m.aggro && m.distTo(p) < 16f) m.aggro = true
    }
    private fun clearAfter(): () -> Unit = { kind = NONE; stage = 0; if (g.hasPin && g.pinName == names[HOLD]) g.hasPin = false }
    private fun rift(d2: Float) {
        val lit = foes.count { it.type == MobType.CANDLE }
        if (stage == 1) {
            if (lit > 0 && r.nextFloat() < 0.9f) g.nightfolk.puff(x + 0.5f, y + 1.8f, z + 0.5f, 3, 0xFFB080FF, 2.4f, 0.14f, true)
            if (d2 < 20f * 20f && lit > 0) { rest -= 0f; if (rest <= 0f && foes.size - lit < 3 + g.difficulty * 2) { rest = max(2.2f, 6.5f - g.difficulty - (3 - lit)); foe(listOf(MobType.SKITTERLING, MobType.SKITTERLING, MobType.SHADE, MobType.CRAWLER, MobType.BLOATCAP, MobType.GAZER, MobType.BONEGUARD).random(r), r.nextFloat() - 0.5f, r.nextFloat() - 0.5f).also { it.aggro = true; it.vy = 5f }; g.sound(Sfx.PORTAL, x + 0.5f, z + 0.5f, 0.8f) } }
            if (lit == 0 && g.mobs.none { it.type == MobType.CANDLE && !it.dead && g.dist2(it.x, it.z, x.toFloat(), z.toFloat()) < 400f }) { if (d2 > 50f * 50f) { clear(); return }; stage = 2; val b = listOf(MobType.TROLL, MobType.RUST_KNIGHT, MobType.GRAVEMAW, MobType.HEXER).filter { it != MobType.TROLL || g.isNight }.random(r); foe(b, 0f, 0f, true).also { it.aggro = true; it.level.let { } ; it.epithet = "The Last One Through" }; g.say("The candles are out. Something had already got its shoulders through."); g.sound(Sfx.ROAR_BIG, x + 0.5f, z + 0.5f, 1.2f); g.shake = max(g.shake, 0.4f) } }
        else if (stage == 2 && foes.isEmpty()) { if (d2 > 60f * 60f) { clear(); return }; g.bump("trials"); g.gainXp(35 + level * 5); g.sound(Sfx.VICTORY); g.give(I.GLIMMER, 5 + r.nextInt(5)); g.give(I.AETHER, 2 + r.nextInt(3)); if (r.nextFloat() < 0.45f) g.arcana.find(Where.CACHE, "It was in the air where the candles had been, folded very small.", 4) else g.arcana.rune("It was in the air where the candles had been."); val (a, b) = Gear.loot(r, (level / 2 + 1).coerceIn(1, 4), 1, 2); g.dropAt(x + 0.5f, y + 1f, z + 0.5f, a, 1, b); g.say("The air closes with a sound like a drawer. It's just a field."); clear() }
    }

    val line: String? get() = if (kind == NONE || stage == 0 || g.worlds.away || g.dist2(p.x, p.z, x + 0.5f, z + 0.5f) > 40f * 40f) null else when (kind) { STONES -> if (stage == 2) if (wave == 0) "Here they come" else "WAVE $wave  ·  ${foes.count { !it.dead }} left" else "The Ring of Stones: touch the middle one"; HOLD -> "${captain()}'s hold  ·  ${foes.count { !it.dead }} left"; else -> if (stage == 1) "Put out the candles: ${foes.count { it.type == MobType.CANDLE && !it.dead }} left" else "The last one through" }
    fun places(out: MutableList<Game.Place>) { if (open && !g.worlds.away) out.add(Game.Place(names[kind], "⚔", x + 0.5f, z + 0.5f, 0xFFFF9A7A, Game.PlaceKind.MARK, -1L)) }
    // it's a day's work, not a lifetime's: a fight that was going on when you left starts again from the beginning
    fun write(o: DataOutputStream) { o.writeInt(1); o.writeInt(kind); o.writeInt(x); o.writeInt(z); o.writeInt(day) }
    fun read(i: DataInputStream) { i.readInt(); kind = i.readInt(); x = i.readInt(); z = i.readInt(); day = i.readInt(); stage = 0; wave = 0; foes.clear() }
}
