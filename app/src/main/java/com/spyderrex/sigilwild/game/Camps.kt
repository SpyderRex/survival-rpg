package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Caches
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** A few people round a fire, somewhere out in the wild. */
class Camp(val id: Int, val x: Int, val z: Int, val kind: Int, val day: Int) {
    /** 0 nobody's told you, 1 you've seen the smoke or heard of it, 2 you've sat at the fire, 3 they've gone. */
    @Volatile var state = 0
    var y = 0; var built = false
    val people = CopyOnWriteArrayList<Npc>()
    /** What they can't leave without, if anything: see [Camps]. */
    var trouble = 0; var item = 0; var n = 0
    var asked = false; var sat = -1; var foes = false
    /** The town they've packed up and set out for (0: they're staying put), where they've got to, and how long till they're off. */
    @Volatile var to = 0L; @Volatile var wx = x + 0.5f; @Volatile var wz = z + 0.5f; var wait = 0f
    val cx get() = x + 0.5f; val cz get() = z + 0.5f
    val title get() = Camps.kinds[kind].title
}

/**
 * Other people who woke up out there, and found each other. Their fires burn all over the wild: you see the smoke from a long way off,
 * and word of them gets round. Most will come home with you if you ask. Some need something first. When one lot has gone, others come.
 */
class Camps(private val g: Game) {
    class Kind(val title: String, val low: Int, val high: Int, val trades: List<Trade>, val hello: List<String>, val go: String)
    companion object {
        const val NONE = 0; const val HUNGRY = 1; const val HURT = 2; const val COLD = 3; const val BESET = 4
        const val CELL = 140
        /** How far off a new fire is seen from: anybody camped nearer than this comes to it. A bigger town is seen from farther. */
        const val REACH = 220f
        val kinds = listOf(
            Kind("A small fire", 2, 3, emptyList(), listOf("\"There's room. There's not much else, but there's room.\"", "\"We thought you were a bear. We'd just agreed on what to do about it. The plan was mostly shouting.\"", "\"Sit, if you like. It's only smoke and turnips, but the company's improved.\""), "\"A town,\" says one of them, trying the word out. \"With doors?\"\n\nThey've packed before you've finished answering. There wasn't much to pack."),
            Kind("A family on the road", 2, 2, listOf(Trade.FORAGER, Trade.COOK, Trade.FORAGER, Trade.MASON), listOf("\"Mind the little one, she bites. She doesn't mean anything by it. She's just thorough.\"", "\"We've been walking since the spring. We tell the children it's a very long picnic.\"", "\"Is it far, wherever you're from? Is there a bed in it?\""), "They look at each other the way people do when they've already had the conversation, many times, at night.\n\n\"Yes,\" they say, both at once. And then, to the children: \"Shoes.\""),
            Kind("A broken-down wagon", 3, 4, listOf(Trade.SMITH, Trade.MASON, Trade.COOK, Trade.GUARD), listOf("\"It's the axle. It was the wheel, and we fixed the wheel, and that annoyed the axle.\"", "\"We're merchants. We've nothing left to sell, but it's an attitude more than a trade.\"", "\"If anybody asks, we stopped here on purpose.\""), "\"Leave the wagon,\" somebody says at last, and everybody else pretends not to be relieved."),
            Kind("A hunters' camp", 2, 4, listOf(Trade.HUNTER, Trade.HUNTER, Trade.FORAGER, Trade.GUARD), listOf("\"Keep your voice down. No, there's nothing about. It's just how we talk now.\"", "\"We follow the deer. I've begun to think the deer are following us.\"", "\"Good boots, those. You can tell a lot from boots. You've been somewhere.\""), "\"Four walls,\" says the eldest. \"I'll never sleep.\" But she's already putting out the fire."),
            Kind("Three scholars and a map", 3, 3, listOf(Trade.MYSTIC, Trade.MYSTIC, Trade.SMITH), listOf("\"According to the map, this is a lake. We've sent it a letter.\"", "\"We're not lost. We know precisely where we are. We don't know where anything else is.\"", "\"Do you have a library? Do you have a room that could be told it's a library?\""), "\"Is there a school?\" they ask. \"Could there be a school?\" They argue about the quickest way there until you point at it."),
            Kind("A traveling band", 3, 5, listOf(Trade.COOK, Trade.MYSTIC, Trade.FORAGER, Trade.HUNTER), listOf("\"We had a drum. It's soup now. No, the drum's in it. It was a hard week.\"", "\"We know four songs. Two of them are the same song.\"", "\"You've got the look of somebody who claps on the wrong beat. It's all right. We're used to it.\""), "They play you down the road as far as the first bend, and argue about the ending all the way out of sight."),
        )
        private val beset = listOf("\"Don't stand there! Behind you!\"", "\"They come every night. Tonight they didn't wait for it to be night.\"")
        val TROUBLES = listOf("", "They haven't eaten in days", "One of them is hurt", "They've nothing warm to travel in", "Something is hunting them")
    }

    val all = CopyOnWriteArrayList<Camp>()
    /** When each stretch of country was last looked over for somebody new. */
    private val rolled = ConcurrentHashMap<Long, Int>()
    private var next = 1
    private val r get() = g.rnd
    /** Fires you know about, nearest first. */
    fun known() = all.filter { it.state in 1..2 && it.to == 0L }.sortedBy { g.dist2(it.cx, it.cz, g.player.x, g.player.z) }
    fun of(n: Npc?): Camp? = if (n == null) null else all.firstOrNull { it.state < 3 && n in it.people }
    private fun ok(s: String = "Farewell") = s to { q: Game -> q.dialog = null }
    fun many(c: Camp): String { val k = c.people.sumOf { it.little?.size ?: 0 }; return "${c.people.size} people" + (if (k == 1) " and a child" else if (k > 1) " and $k children" else "") }
    fun far(c: Camp) = "${sqrt(g.dist2(c.cx, c.cz, g.player.x, g.player.z)).toInt()} paces to the ${g.dirName(c.cx - g.player.x, c.cz - g.player.z)}"

    // ------------------------------------------------------------------ where they are
    private fun cell(v: Float) = Math.floorDiv(floor(v).toInt(), CELL)
    private fun site(cx: Int, cz: Int, q: Random): IntArray? {
        val gen = g.world.gen
        for (t in 0 until 14) {
            val x = cx * CELL + 12 + q.nextInt(CELL - 24); val z = cz * CELL + 12 + q.nextInt(CELL - 24); val h = gen.height(x, z)
            if (h <= Chunk.SEA + 1 || gen.waterLevel(x, z) >= 0) continue
            var lo = h; var hi = h; var bad = false
            for (dz in -5..5 step 5) for (dx in -5..5 step 5) { val k = gen.height(x + dx, z + dz); lo = min(lo, k); hi = max(hi, k); if (gen.waterLevel(x + dx, z + dz) >= 0) bad = true }
            if (bad || hi - lo > 2 || gen.biome(x, z) == Biome.PEAKS) continue
            if (gen.grottos.hill(x, z, 8f) || Sanctum.near(g.seed, x, z) != null || Dungeon.at(g.seed, x, z, gen) != null || !clear(x, z)) continue
            return intArrayOf(x, z)
        }
        return null
    }
    /** Away from everybody's houses, works and roads, and from each other. */
    private fun clear(x: Int, z: Int): Boolean {
        val fx = x + 0.5f; val fz = z + 0.5f; fun off(ox: Float, oz: Float, d: Float) = g.dist2(fx, fz, ox, oz) > d * d
        if (g.hasHome && !off(g.homeX + 0.5f, g.homeZ + 0.5f, g.townRadius() + 34f)) return false
        if (g.towns.others.any { !off(it.cx, it.cz, it.radius + 34f) } || g.towns.freeNear(fx, fz, 80f) || g.realms.all.any { !off(it.x + 0.5f, it.z + 0.5f, 90f) } || g.works.digs.any { !off(it.cx, it.cz, 34f) }) return false
        if (all.any { it.state < 3 && !off(it.cx, it.cz, 60f) }) return false
        if (g.voyage.stage in 1..2 && !off(g.voyage.wx + 0.5f, g.voyage.wz + 0.5f, 30f)) return false
        for (d in -6..6 step 6) if (g.roads.on(x + d, z) || g.roads.on(x, z + d)) return false
        val c = Caches.near(g.world.gen, fx, fz, 1); return c == null || off(c.x.toFloat(), c.z.toFloat(), 14f)
    }
    private fun roll(cx: Int, cz: Int, sure: Boolean): Camp? {
        val s = site(cx, cz, Random(r.nextInt())) ?: return null
        return pitch(s[0], s[1], if (sure) 0 else -1)
    }
    /** Somebody has lit a fire here. */
    fun pitch(x: Int, z: Int, kind: Int = -1): Camp {
        val k = if (kind >= 0) kind else r.nextInt(kinds.size); val q = kinds[k]; val c = Camp(next++, x, z, k, g.day); val t = g.love.taste; val want = t in 1..3 && g.love.dear == null && r.nextFloat() < 0.6f
        repeat(q.low + r.nextInt(q.high - q.low + 1)) { i ->
            var n = Npcs.make(r); var tries = 0
            while (tries++ < 20 && (c.people.any { it.first == n.first } || g.npcs.any { it.first == n.first } || want && i == 0 && t != 3 && g.love.she(n) != (t == 1))) n = Npcs.make(r)
            n.wantN = 0; if (q.trades.isNotEmpty()) n.trade = q.trades.random(r); c.people += n
        }
        if (k == 1) { val a = c.people[0]; val b = c.people[1]; a.mate = b; b.mate = a; a.wed = g.day - 30; b.wed = a.wed; val l = CopyOnWriteArrayList<Little>(); val fam = a.name.substringAfter(' ', "")
            repeat(1 + r.nextInt(2)) { i -> val girl = r.nextBoolean(); val nm = (if (girl) Kin.girls else Kin.boys).filter { v -> l.none { it.first == v } }.random(r); l.add(Little("$nm $fam", girl, r.nextInt(1 shl 20), g.day - 4 - i * 4 - r.nextInt(3))) }; a.little = l }
        val u = r.nextFloat(); c.trouble = if (g.difficulty == 0 || u < 0.5f) NONE else if (u < 0.68f) HUNGRY else if (u < 0.8f) HURT else if (u < 0.9f) COLD else BESET
        when (c.trouble) { HUNGRY -> { val (i, m) = listOf(I.COOKED_MEAT to 1, I.BREAD to 1, I.COOKED_FISH to 1, I.STEW to 1).random(r); c.item = i; c.n = m * c.people.size }; HURT -> { val (i, m) = listOf(I.BANDAGE to 3, I.HEAL_DRAUGHT to 1).random(r); c.item = i; c.n = m }; COLD -> { val (i, m) = listOf(I.HIDE to 5, I.CLOTH to 3, B.TORCH to 8).random(r); c.item = i; c.n = m } }
        all += c; return c
    }

    // ------------------------------------------------------------------ coming by themselves
    /** Whoever's on the road to one of your towns. */
    fun coming() = all.filter { it.state < 3 && it.to != 0L }
    private class Spot(val key: Long, val x: Float, val z: Float, val name: String, val town: Town?)
    private fun mine(): List<Spot> = (if (g.hasHome) listOf(Spot(Game.pack(g.homeX, g.homeY, g.homeZ), g.homeX + 0.5f, g.homeZ + 0.5f, g.townName(), null)) else emptyList()) + g.towns.others.map { Spot(it.key, it.cx, it.cz, it.name, it) }
    /** Where this lot are bound, if it's still there; and if it isn't, whichever town is nearest. */
    private fun bound(c: Camp): Spot? { val l = mine(); return l.firstOrNull { it.key == c.to } ?: l.minByOrNull { g.dist2(it.x, it.z, c.wx, c.wz) }?.also { c.to = it.key } }
    fun boundFor(c: Camp) = bound(c)?.name ?: "town"
    /** The camps that would see a fire lit here. Country nobody's looked over yet is looked over now. */
    fun about(x: Float, z: Float, reach: Float = REACH): List<Camp> {
        if (g.worlds.away) return emptyList(); val era = g.day / 9
        for (cz in cell(z - reach)..cell(z + reach)) for (cx in cell(x - reach)..cell(x + reach)) { val k = Chunk.key(cx, cz); if (rolled.containsKey(k)) continue; rolled[k] = era; if (r.nextFloat() < 0.66f) roll(cx, cz, false) }
        return all.filter { it.state < 3 && it.to == 0L && g.dist2(it.cx, it.cz, x, z) < reach * reach }.sortedBy { g.dist2(it.cx, it.cz, x, z) }
    }
    /** You've lit a Hearth. Everybody near enough to see the smoke packs up and comes. How many people that is. */
    fun lit(x: Int, z: Int, key: Long): Int {
        val l = about(x + 0.5f, z + 0.5f); var n = 0
        // the very first fire you light, the nearest of them come; the rest follow, a camp at a time, as word gets round
        val first = g.stat("towns_founded") == 0 && g.stat("town_level") == 0; var k = 0
        for (c in l) { if (c.trouble == BESET) { c.state = max(c.state, 1); continue }; if (first && k >= 1) break; off(c, key, 6f + max(0, k - 2) * 45f + r.nextFloat() * 10f); k++; n += c.people.size }
        val stuck = l.filter { it.trouble == BESET }
        if (n > 0) { g.sound(Sfx.CHIME); g.say("Smoke goes up from your new Hearth, and out in the wild, somebody's seen it. $n ${if (n == 1) "person is" else "people are"} packing up to come here."); g.kin.tell("$n ${if (n == 1) "person" else "people"} camped nearby saw the smoke of a new Hearth, and set out for it."); g.tip("lit", "Anyone camped within ${REACH.toInt()} paces of a new Hearth sees its smoke, and walks to it by themselves. You can see them coming on your map. Light your Hearths near camps, and the town fills itself. Bigger towns are seen from farther away.") }
        if (stuck.isNotEmpty()) g.say("One camp has seen your fire and can't come: something is hunting them. It's on your map.")
        return n
    }
    private fun off(c: Camp, key: Long, after: Float) { c.to = key; c.wait = after; c.wx = c.cx; c.wz = c.cz; c.state = max(c.state, 1) }
    /** On the road, whether or not there's anybody to see them. */
    private fun road(c: Camp, dt: Float) {
        val s = bound(c) ?: run { c.to = 0L; return }; if (c.wait > 0f) { c.wait -= dt; return }
        val p = g.player; val dx = s.x - c.wx; val dz = s.z - c.wz; val d = sqrt(dx * dx + dz * dz); val near = !g.underground && g.sea.layer == 0 && g.dist2(c.wx, c.wz, p.x, p.z) < 56f * 56f
        if (d < 11f) { here(c, s); return }
        val bx = floor(c.wx).toInt(); val bz = floor(c.wz).toInt()
        if (!near || !g.world.ready(bx, bz)) { val k = min(d, 3.4f * dt); c.wx += dx / d * k; c.wz += dz / d * k; return }
        // you can see them: so they really are walking
        var sx = 0f; var sz = 0f; var n = 0; val all = c.people.toList() + c.people.flatMap { q -> (q.little ?: emptyList<Little>()).map { it.npc } }
        for ((i, q) in all.withIndex()) {
            val m = g.mobs.firstOrNull { it.npc === q && !it.dead } ?: run { val a = i * 2.4f; val x = c.wx + cos(a) * 1.7f; val z = c.wz + sin(a) * 1.7f; Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = q; if (!Sense.ground(g.world, x, z)) { val w = Sense.dry(g.world, it, x, it.y, z); it.x = w[0]; it.y = w[1]; it.z = w[2] }; if (i >= c.people.size) it.build = 0.62f; g.mobs.add(it) } }
            m.hp = m.maxHp; m.homeX = s.x; m.homeZ = s.z; val ex = s.x - m.x; val ez = s.z - m.z; val e = sqrt(ex * ex + ez * ez).coerceAtLeast(0.1f); if (m.attend > 0f) { sx += m.x; sz += m.z; n++; continue }
            // whoever's fallen behind, or can't find a way over, turns up a little farther along when you're not looking too closely
            if (m.noWay > 3.5f || g.dist2(m.x, m.z, c.wx, c.wz) > 22f * 22f) { val a = atan2(ez, ex) + (r.nextFloat() - 0.5f); val x = m.x + cos(a) * 8f; val z = m.z + sin(a) * 8f; if (g.world.ready(floor(x).toInt(), floor(z).toInt())) { val w = Sense.dry(g.world, m, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z); m.x = w[0]; m.y = w[1]; m.z = w[2] }; m.noWay = 0f; m.settle() }
            val far = min(e, 20f); val side = (i % 3 - 1) * 1.3f; m.goalX = m.x + ex / e * far - ez / e * side; m.goalZ = m.z + ez / e * far + ex / e * side; m.goalR = 1.5f; m.hasGoal = true; m.rest = 0; sx += m.x; sz += m.z; n++
        }
        if (n > 0) { c.wx = sx / n; c.wz = sz / n }
        if (r.nextFloat() < 0.03f) all.randomOrNull(r)?.let { q -> g.mobs.firstOrNull { it.npc === q && !it.dead }?.let { g.townlife.say(it, listOf("There! Do you see it?", "Is it far?", "My feet hurt.", "I can smell bread. Can you smell bread?", "Keep up!", "Do you think they'll have us?", "A real fire.", "Is that a roof?").random(r)) } }
    }
    /** They've walked in out of the wild. */
    private fun here(c: Camp, s: Spot) {
        val who = c.people.toList(); if (who.isEmpty()) { c.state = 3; return }
        for (n in who) { n.recruited = true; n.wantN = 0; n.lastWorkDay = g.day; n.home = 0L; g.bump("recruit"); val t = s.town; n.hutBuilt = t != null || g.pop() > 12; if (t == null) g.npcs.add(n) else { t.npcs.add(n); t.pop++; t.came += n.name; g.mobs.removeAll { it.npc === n } }; for (k in n.little ?: emptyList<Little>()) if (t != null) g.mobs.removeAll { it.npc === k.npc } }
        c.people.clear(); c.state = 3; c.to = 0L; c.trouble = NONE; g.bump("camps_home"); g.bump("camps_came"); g.gainXp(6 * who.size); g.saveRequested = true
        val names = if (who.size > 1) "${who.dropLast(1).joinToString(", ") { it.first }} and ${who.last().first}" else who[0].first; g.kin.tell("$names saw the smoke, and walked to ${s.name} to live there.")
        if (s.town != null || g.dist2(s.x, s.z, g.player.x, g.player.z) > 70f * 70f) { g.say("$names ${if (who.size > 1) "have" else "has"} walked in to ${s.name}, and ${if (who.size > 1) "are" else "is"} staying."); return }
        g.sound(Sfx.QUEST); g.score.later(0.6f, Sfx.CHEER, 1f, 0.6f); g.say("$names ${if (who.size > 1) "have" else "has"} come out of the wild to live in ${s.name}: ${who.joinToString(", ") { it.trade.title.lowercase() }}.")
        g.mobs.firstOrNull { it.npc === who[0] }?.let { m -> m.attend = 4f; g.townlife.say(m, listOf("We saw your smoke.", "Is this it? It's lovely.", "Is there room?", "We've walked all day.").random(r)) }
        if (g.stat("camps_came") == 1 && g.dialog == null) g.dialog = Dialog("At the edge of the firelight", "They stop a little way off, the way people do when they aren't sure. ${many2(who)}, with everything they own on their backs.\n\n\"We saw the smoke,\" says ${who[0].first}. \"We thought, that's not a campfire. That's somebody staying.\"\n\nNobody says anything for a moment. Then somebody puts a pack down, and that's that.\n\n(${who.joinToString(", ") { "${it.first}, ${g.towns.article(it.trade.title.lowercase())}" }}: going to live in ${s.name}. Anyone camped near a new Hearth will come to it by themselves.)", listOf("You're home" to { q: Game -> q.dialog = null }), 0xFF7AD86A)
    }
    private fun many2(l: List<Npc>) = if (l.size == 1) "One of them" else listOf("", "", "Two of them", "Three of them", "Four of them", "Five of them").getOrElse(l.size) { "${l.size} of them" }
    /** Each morning, somebody camped within sight of one of your towns makes up their mind. */
    private fun drift() {
        for (s in mine()) { val t = s.town; val lv = t?.level ?: max(0, Settlement.level(g)); val pop = t?.pop ?: g.pop(); val beds = t?.beds ?: g.housing(); if (pop >= beds + 4 && pop > 12) continue
            val reach = min(460f, REACH + 34f * lv); val c = all.filter { it.state < 3 && it.to == 0L && it.trouble != BESET && g.dist2(it.cx, it.cz, s.x, s.z) < reach * reach }.minByOrNull { g.dist2(it.cx, it.cz, s.x, s.z) } ?: continue
            if (r.nextFloat() > (if (pop < 6) 0.8f else 0.45f)) continue; off(c, s.key, 10f + r.nextFloat() * 50f); g.say("Somebody camped to the ${g.dirName(c.cx - s.x, c.cz - s.z)} of ${s.name} has seen its lights: ${many(c)}, on their way in.") }
    }

    // ------------------------------------------------------------------ hearing of them
    /** The nearest fire you haven't heard of. If there's truly nobody about, somebody arrives. */
    private fun nearest(reach: Float): Camp? {
        val p = g.player; val l = all.filter { it.state == 0 && g.dist2(it.cx, it.cz, p.x, p.z) < reach * reach }.minByOrNull { g.dist2(it.cx, it.cz, p.x, p.z) }; if (l != null) return l
        val cx = cell(p.x); val cz = cell(p.z); for (d in listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1, 1 to 1, -1 to 1, 1 to -1, -1 to -1, 0 to 0).shuffled(r)) roll(cx + d.first, cz + d.second, false)?.let { return it }
        for (k in 0 until 16) { val a = k * 0.393f; roll(cx + (cos(a) * 2.6f).toInt(), cz + (sin(a) * 2.6f).toInt(), false)?.let { return it } }
        return null
    }
    /** Asking after people: names a fire and points the way, always. Once a day it's a new one. */
    fun ask() {
        g.dialog = null
        if (g.worlds.away) { g.say("There's nobody to ask, out here. Fires like that burn on your own world."); return }
        val new = g.stat("camp_ask") != g.day || known().isEmpty(); val c = (if (new) nearest(420f) else null)?.also { g.stats["camp_ask"] = g.day; it.state = 1 } ?: known().firstOrNull()
        if (c == null) { g.say("Nobody's seen anyone out there today. Try again from somewhere else."); return }
        g.sound(Sfx.CHIME); g.guideTo(if (c.state == 1) "Smoke" else c.title, c.cx, c.cz); g.say("There's a fire burning ${far(c)}: ${many(c)}, by the look of it.")
    }
    fun dawn() {
        // people move on, in the end, and others come
        if (!g.worlds.away) drift()
        for (c in all) { if (c.to != 0L) continue; val d = g.dist2(c.cx, c.cz, g.player.x, g.player.z); if (c.state < 3 && g.day - c.day > (if (c.state == 0) 14 else 24) && d > 120f * 120f || c.state == 3 && g.day - c.day > 30) { all.remove(c); if (g.hasPin && abs(g.pinX - c.cx) < 1f && abs(g.pinZ - c.cz) < 1f) g.hasPin = false } }
        if (!g.worlds.away && g.hasHome && known().none { g.dist2(it.cx, it.cz, g.homeX.toFloat(), g.homeZ.toFloat()) < 420f * 420f } && r.nextFloat() < 0.6f) { val c = nearest(420f) ?: return; c.state = 1; g.say("Someone in ${g.townName()} has seen smoke in the distance, ${far(c)}. It's on your map."); g.kin.tell("Smoke has been seen to the ${g.dirName(c.cx - g.homeX, c.cz - g.homeZ)}: people, camping."); tip() }
    }
    private fun tip() = g.tip("camps", "Other people are out there, camped in twos and threes and fives. Their fires are marked with a tent on your map. Go and talk to any of them: most will come and live in your town if you ask. In the Journal, under Cities, you can always ask where people have been seen.")

    // ------------------------------------------------------------------ out there
    /** The stretch of country somebody's looking over just now, and the roll of the dice for it. */
    private var looking: Triple<Int, Int, Int>? = null
    private var tick = 2f; private var today = -1; private val leaving = HashMap<Mob, Float>(); private var smokeT = 0f
    fun step(dt: Float) {
        if (leaving.isNotEmpty()) for ((m, t) in leaving.toList()) { val k = t - dt; if (k <= 0f || m.dead || !g.mobs.contains(m)) { leaving.remove(m); if (!m.dead) { m.dead = true; m.deathT = 0.79f } } else leaving[m] = k }
        smokeT -= dt; if (smokeT <= 0f) { smokeT = 0.22f; smoke() }
        tick -= dt; if (tick > 0f) return; tick = 0.7f
        if (g.worlds.away || g.deep.active || g.space.active || !g.started) return
        if (g.day != today) { if (today >= 0) dawn(); today = g.day }
        val p = g.player
        // one stretch of country at a time
        val ax = cell(p.x); val az = cell(p.z); val era = g.day / 9
        val was0 = looking; if (was0 != null) { val (a, b, s) = was0; g.ahead.ask("camp $a $b $s") { site(a, b, Random(s)) }?.let { looking = null; (it.v as IntArray?)?.let { q -> pitch(q[0], q[1], -1) } } }
        else look@ for (dz in -1..1) for (dx in -1..1) { val k = Chunk.key(ax + dx, az + dz); val was = rolled[k]; if (was != null && was >= era) continue; rolled[k] = era
            if (was != null && all.any { it.state < 3 && cell(it.cx) == ax + dx && cell(it.cz) == az + dz }) continue
            if (r.nextFloat() < (if (was == null) 0.66f else 0.5f)) looking = Triple(ax + dx, az + dz, r.nextInt()); break@look }
        for (c in all) if (c.to != 0L && c.state < 3) road(c, 0.7f)
        if (g.underground) return
        for (c in all) { val d = g.dist2(c.cx, c.cz, p.x, p.z)
            if (c.to != 0L && c.wait <= 0f) continue
            if (c.state == 0 && d < 135f * 135f && !g.isNight || c.state == 0 && d < 90f * 90f) { c.state = 1; if (d > 26f * 26f) { g.say((if (g.isNight) "Firelight" else "Smoke") + ", ${far(c)}. Somebody's camped there."); g.sound(Sfx.CHIME, pitch = 0.8f) }; tip() }
            if (d < 62f * 62f && !c.built && g.world.ready(c.x - 8, c.z - 8) && g.world.ready(c.x + 8, c.z + 8) && g.world.ready(c.x - 8, c.z + 8) && g.world.ready(c.x + 8, c.z - 8)) build(c)
            if (c.state < 3 && c.built && d < 58f * 58f) people(c)
            if (c.state == 1 && d < 13f * 13f) { c.state = 2; g.bump("camps_found"); g.gainXp(8); if (g.hasPin && abs(g.pinX - c.cx) < 1f && abs(g.pinZ - c.cz) < 1f) g.hasPin = false; g.say("${c.title}: ${many(c)}. Talk to any of them.") }
            if (c.trouble == BESET && c.state in 1..2 && d < 34f * 34f) beset(c) }
    }
    private fun people(c: Camp) {
        for ((i, n) in c.people.withIndex()) {
            val m = g.mobs.firstOrNull { it.npc === n && !it.dead } ?: run { val a = i * 6.283f / c.people.size + c.id; val x = c.cx + cos(a) * 2.6f; val z = c.cz + sin(a) * 2.6f
                val q = Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; it.homeX = c.cx; it.homeZ = c.cz; it.yaw = a + 3.1416f }; if (!Sense.ground(g.world, x, z)) { val s = Sense.dry(g.world, q, x, q.y, z); q.x = s[0]; q.y = s[1]; q.z = s[2] }; g.mobs.add(q); q }
            m.hp = m.maxHp; if (m.attend > 0f) continue
            if (m.noWay > 4f) { m.hasGoal = false; m.noWay = 0f }
            if (!m.hasGoal) { val a = atan2(c.cz - m.z, c.cx - m.x); if (g.dist2(m.x, m.z, c.cx, c.cz) < 20f) m.yaw = a }
            if (r.nextFloat() < 0.06f) { val a = r.nextFloat() * 6.283f; val d = if (r.nextFloat() < 0.7f) 2.4f + r.nextFloat() else 5f + r.nextFloat() * 3f; val x = c.cx + cos(a) * d; val z = c.cz + sin(a) * d; if (Sense.ground(g.world, x, z)) { m.goalX = x; m.goalZ = z; m.goalR = 0.9f; m.hasGoal = true } }
        }
        // the children are never where they were a moment ago
        for (k in c.people.flatMap { it.little ?: emptyList() }) { val m = g.mobs.firstOrNull { it.npc === k.npc && !it.dead } ?: Mob(MobType.SURVIVOR, c.cx + 1.6f, g.world.surfaceY(c.x + 1, c.z) + 1f, c.cz + 2f).also { it.npc = k.npc; it.homeX = c.cx; it.homeZ = c.cz; g.mobs.add(it) }; m.build = 0.62f; m.hp = m.maxHp; if (r.nextFloat() < 0.25f) { val a = r.nextFloat() * 6.283f; val x = c.cx + cos(a) * 6f; val z = c.cz + sin(a) * 6f; if (Sense.ground(g.world, x, z)) { m.goalX = x; m.goalZ = z; m.goalR = 1f; m.hasGoal = true } } }
    }
    /** What's been following them. */
    private fun beset(c: Camp) {
        if (!c.foes) { c.foes = true; g.say("Someone's shouting. The camp's under attack!"); g.sound(Sfx.ROAR, c.cx, c.cz); val t = if (g.world.gen.biome(c.x, c.z) == Biome.TUNDRA) MobType.FROSTWOLF else MobType.HOLLOW
            repeat(2 + g.difficulty.coerceAtMost(2)) { k -> val a = k * 1.7f + c.id; val x = c.cx + cos(a) * 9f; val z = c.cz + sin(a) * 9f; val m = Mob(t, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z, g.levelHere()); val s = Sense.dry(g.world, m, m.x, m.y, m.z); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.quarry = -c.id.toLong() - 100000L; m.homeX = c.cx; m.homeZ = c.cz; g.mobs.add(m) }; return }
        if (g.mobs.none { it.quarry == -c.id.toLong() - 100000L && !it.dead }) { c.trouble = NONE; g.bump("camps_saved"); g.gainXp(20); g.sound(Sfx.QUEST); g.say("That's the last of them. Everyone at the fire breathes out."); g.give(I.SILVER, 10 + g.level) }
    }

    /** A thread of smoke, straight up, that you can see over the trees. */
    private fun smoke() {
        if (g.worlds.away || g.underground || g.deep.active || g.space.active || g.particles.size > 380) return
        val p = g.player; for (c in all) { if (c.state !in 1..2 || !c.built || c.to != 0L && c.wait <= 0f) continue; val d = g.dist2(c.cx, c.cz, p.x, p.z); if (d > 74f * 74f) continue
            g.particles.add(Particle(c.cx + r.nextFloat() * 0.4f - 0.2f, c.y + 1f, c.cz + r.nextFloat() * 0.4f - 0.2f, 0.25f, 2.2f + r.nextFloat() * 0.5f, 0.1f, 6.5f, 0xFFB8B4B0.toInt(), 0.3f + r.nextFloat() * 0.14f, -0.04f))
            if (d < 30f * 30f && r.nextFloat() < 0.5f) g.particles.add(Particle(c.cx, c.y + 0.5f, c.cz, r.nextFloat() - 0.5f, 1.4f, r.nextFloat() - 0.5f, 0.8f, 0xFFFFA040.toInt(), 0.07f, -0.3f, true)) }
    }

    /** A fire, somewhere to sleep, and whatever they had with them. */
    private fun build(c: Camp) {
        c.built = true; val y = g.world.gen.height(c.x, c.z) + 1; c.y = y; val f = g.folk; val turf = g.world.get(c.x, y - 1, c.z).let { if (it in intArrayOf(B.GRASS, B.SNOW_GRASS, B.SAND, B.SNOW, B.MYCEL, B.ASH, B.MUD)) it else B.DIRT }
        for (dz in -7..7) for (dx in -7..7) { if (dx * dx + dz * dz > 50) continue; val x = c.x + dx; val z = c.z + dz; val h = g.world.gen.height(x, z)
            for (yy in h + 1..y + 9) { val b = g.world.get(x, yy, z); if (b > 0) { val t = g.timber.timber(x, yy, z, b); f.lay(x, yy, z, B.AIR); if (t) g.timber.cut(x, yy, z, c.cx, c.cz, keep = true) } }
            if (h < y - 1) for (yy in h + 1 until y) f.lay(x, yy, z, if (yy == y - 1) turf else B.DIRT); if (h >= y) { for (yy in y..h) f.lay(x, yy, z, B.AIR); f.lay(x, y - 1, z, turf) }; if (h < y - 1 && g.world.get(x, h, z) == B.GRASS) f.lay(x, h, z, B.DIRT)
            if (dx * dx + dz * dz <= 5 || (dx * 5 + dz * 3 + c.id) % 7 == 0 && dx * dx + dz * dz < 26) f.lay(x, y - 1, z, B.GRAVEL) }
        fun put(dx: Int, dy: Int, dz: Int, id: Int) = f.lay(c.x + dx, y + dy, c.z + dz, id)
        put(0, 0, 0, B.CAMPFIRE)
        for ((dx, dz) in listOf(2 to -2, -2 to 2)) put(dx, 0, dz, B.LOG)
        val wool = listOf(B.THATCH, B.THATCH, B.SNOW, B.THATCH, B.PALE_PLANKS, B.CAP_RED)[c.kind]
        // a tent, open at the front, with a bed in it
        fun tent(ox: Int, oz: Int, s: Int) { for (d in 0..2) { put(ox + d * s, 0, oz - 2, wool); put(ox + d * s, 0, oz + 2, wool); put(ox + d * s, 1, oz - 1, wool); put(ox + d * s, 1, oz + 1, wool); put(ox + d * s, 2, oz, wool) }; put(ox + 2 * s, 0, oz - 1, wool); put(ox + 2 * s, 0, oz, wool); put(ox + 2 * s, 0, oz + 1, wool); put(ox + 2 * s, 1, oz, wool); put(ox + s, 0, oz, B.BED) }
        tent(4, 0, 1); if (c.people.size > 2 || c.kind == 1) tent(-4, 0, -1)
        when (c.kind) {
            2 -> { for (dx in -2..2) { put(dx, 1, -5, B.PLANKS); put(dx, 1, -4, B.PLANKS); if (dx % 2 == 0) { put(dx, 2, -5, B.FENCE); put(dx, 2, -4, B.FENCE) }; put(dx, 3, -5, B.SNOW); put(dx, 3, -4, B.SNOW) }; put(-2, 0, -5, B.TIMBER); put(2, 0, -5, B.TIMBER); put(-2, 0, -4, B.TIMBER); put(0, 2, -5, B.URN); put(1, 2, -4, B.URN) }
            3 -> { put(0, 0, -5, B.TANNING_RACK); put(2, 0, -5, B.DRYING_RACK); put(-2, 0, -5, B.FENCE); put(-2, 1, -5, B.LANTERN) }
            4 -> { put(-1, 0, -5, B.BOOKSHELF); put(0, 0, -5, B.BOOKSHELF); put(1, 0, -5, B.TELESCOPE); put(0, 1, -5, B.LANTERN) }
            5 -> { for (dx in -2..2) for (dz in -6..-5) put(dx, 0, dz, B.PLANKS); put(-2, 1, -6, B.FENCE); put(2, 1, -6, B.FENCE); put(-2, 2, -6, B.LANTERN); put(2, 2, -6, B.LANTERN); put(0, 1, -6, B.URN) }
            else -> { put(1, 0, -4, B.URN); put(-1, 0, -4, B.FENCE); put(-1, 1, -4, B.LANTERN) }
        }
    }

    // ------------------------------------------------------------------ talking
    fun talk(m: Mob, n: Npc) {
        val c = of(n) ?: return; val k = kinds[c.kind]; val o = ArrayList<Pair<String, (Game) -> Unit>>(); m.attend = 5f; if (c.state < 2) c.state = 2
        if (c.to != 0L) { val s = bound(c); val d = if (s == null) 0 else sqrt(g.dist2(s.x, s.z, m.x, m.z)).toInt()
            g.dialog = Dialog("${n.name}, ${n.trade.title.lowercase()}", "\"${listOf("We saw the smoke. We thought we'd come and see whose it was.", "Is it true there's a town? With a roof? More than one?", "We didn't wait to be asked. I hope that's all right.")[Math.floorMod(n.look, 3)]}\"\n\n(${many(c)}, on the way to ${s?.name ?: "town"}: $d paces to go.)", listOf("Not far now. I'll see you there" to { q: Game -> q.dialog = null; m.attend = 0f }), 0xFFFFB060); return }
        val need = c.trouble in HUNGRY..COLD; val have = if (need) g.inv.count(c.item) else 0
        if (need) { if (have >= c.n) o += "Here: ${I.many(c.n, c.item)}" to { q: Game -> if (q.inv.remove(c.item, c.n)) { c.trouble = NONE; q.gainXp(12); q.sound(Sfx.QUEST); q.bump("camps_saved"); q.needs.stale(); talk(m, n) } }
            else o += "I'll find ${I.many(c.n, c.item)}" to { q: Game -> q.dialog = null; q.needs.stale(); q.say("It's on your list. They'll be here.") } }
        else if (c.trouble == NONE) {
            o += (if (c.people.size > 1) "Come and live in my town, all of you" else "Come and live in my town") to { _: Game -> home(c, c.people.toList(), n) }
            if (c.people.size > 1 && n.mate == null) o += "Would you come, just you?" to { _: Game -> home(c, listOf(n), n) }
        }
        if (!c.asked) o += "Have you seen anyone else out here?" to { q: Game -> c.asked = true; val d = nearest(420f); if (d == null) q.dialog = Dialog(n.name, "\"Not for weeks. It's a big place to be the only ones in.\"", listOf(ok("I see"))) else { d.state = 1; q.sound(Sfx.CHIME); q.dialog = Dialog(n.name, "\"There was smoke, ${far(d)}. We thought about going over. We've been thinking about it for days.\"\n\n(It's on your map.)", listOf("Point me that way" to { z: Game -> z.dialog = null; z.guideTo("Smoke", d.cx, d.cz) }, ok("Good to know"))) } }
        if (c.sat != g.day) o += "Sit by the fire a while" to { q: Game -> c.sat = q.day; q.hp = q.maxHp.toFloat(); q.mana = q.maxMana.toFloat(); q.warmth = 100f; q.hunger = max(q.hunger, 55f); q.thirst = max(q.thirst, 55f); q.sound(Sfx.CHIME); q.dialog = Dialog(c.title, "Somebody passes you a cup of something. Somebody else has a story, and tells it badly, and nobody minds.\n\nYou feel a good deal better.", listOf(ok("Thank you")), 0xFFFFB060) }
        o += "Tell me about yourself" to { q: Game -> q.dialog = Dialog(n.name, "\"${n.backstory}\"\n\n\"These days I'm ${q.towns.article(n.trade.title.lowercase())}. ${n.trade.desc}\"" + (q.kin.line(n)?.let { "\n\n$it" } ?: ""), listOf("Back" to { _: Game -> talk(m, n) })) }
        o += ok()
        g.dialog = Dialog("${n.name}, ${n.trade.title.lowercase()}", (if (c.trouble == BESET) beset[n.look and 1] else k.hello[Math.floorMod(n.look + n.talks, k.hello.size)]) + (if (need) "\n\n${TROUBLES[c.trouble]}. ${I.many(c.n, c.item).replaceFirstChar { it.uppercase() }} would see them right. (You have $have.)" else "") + "\n\n(${c.title}: ${many(c)}.)", o, 0xFFFFB060)
    }
    /** Where they'll go: straight there if there's only the one, or you say which. */
    private fun home(c: Camp, who: List<Npc>, n: Npc) {
        if (!g.hasHome) { g.dialog = Dialog(n.name, "\"We would. But where? You haven't got one either.\"\n\n(Craft a Hearthstone from cobblestone, logs and fiber, set it down somewhere good, and ask again. They'll wait.)", listOf(ok("I will"))); return }
        val l = g.towns.others.sortedBy { g.dist2(it.cx, it.cz, c.cx, c.cz) }.take(4); if (l.isEmpty()) { join(c, who, null); return }
        g.dialog = Dialog("Which town?", "\"Which way?\" they ask.", listOf<Pair<String, (Game) -> Unit>>("${g.townName()}  (${g.pop()} people, beds for ${g.housing()})" to { _: Game -> join(c, who, null) }) + l.map { t -> "${t.name}  (${t.pop} people, beds for ${t.beds})" to { _: Game -> join(c, who, t) } } + ok("Let me think"), 0xFFFFB060)
    }
    fun join(c: Camp, who: List<Npc>, t: Town?) {
        g.dialog = null; val tx = t?.cx ?: (g.homeX + 0.5f); val tz = t?.cz ?: (g.homeZ + 0.5f); val name = t?.name ?: g.townName()
        for (n in who) {
            val m = g.mobs.firstOrNull { it.npc === n && !it.dead }; n.recruited = true; n.wantN = 0; n.hutBuilt = t != null || g.pop() > 12; n.lastWorkDay = g.day; g.bump("recruit"); c.people.remove(n); if (t == null) g.npcs.add(n) else { t.npcs.add(n); t.pop++ }
            // whoever's left on the road for a moment is only their likeness; they're already on their way
            if (m != null) walk(m, Npc(n.name, n.trade, n.look, 0, 0), tx, tz)
            for (k in n.little ?: emptyList<Little>()) g.mobs.firstOrNull { it.npc === k.npc && !it.dead }?.let { walk(it, Npc(k.name, Trade.FORAGER, k.look, 0, 0).also { q -> q.small = true }, tx, tz) }
        }
        val all = c.people.isEmpty(); if (all) { c.state = 3; g.bump("camps_home") }; g.gainXp(8 * who.size); g.sound(Sfx.QUEST); g.saveRequested = true
        g.kin.tell(if (who.size > 1) "${who.dropLast(1).joinToString(", ") { it.first }} and ${who.last().first} have come to live in $name." else "${who[0].first} has come to live in $name.")
        g.dialog = Dialog(if (all) "On their way" else who[0].name, (if (all && who.size > 1) kinds[c.kind].go else "\"Then I'm with you. I'll find the way.\"") + "\n\n(${who.joinToString(", ") { "${it.first}, ${g.towns.article(it.trade.title.lowercase())}" }}: going to live in $name.${if (all) " The fire's yours to use, and the beds." else ""})", listOf(ok("Safe travels")), 0xFF7AD86A)
    }
    private fun walk(m: Mob, like: Npc, tx: Float, tz: Float) { m.npc = like; val a = atan2(tz - m.z, tx - m.x); m.goalX = m.x + cos(a) * 45f; m.goalZ = m.z + sin(a) * 45f; m.goalR = 1f; m.hasGoal = true; m.attend = 0f; leaving[m] = 11f }
    fun going(m: Mob) = m in leaving
    /** Somebody small, by one of the fires. */
    fun child(n: Npc) = all.any { c -> c.state < 3 && c.people.any { p -> p.little?.any { it.npc === n } == true } }
    private val small = listOf("\"Are you a bear? Mama said there might be bears. You can be one if you like.\"", "\"I've got a stick. It's the best one. I looked at all of them.\"", "\"Is it true there's towns? With stairs? Can you go up them as many times as you want?\"", "\"We counted all the way here. We got to a hundred and then we started again.\"")
    fun childTalk(n: Npc) { g.dialog = Dialog(n.first, small[Math.floorMod(n.look + n.talks++, small.size)], listOf(ok("Quite right")), 0xFFFFC890) }

    fun markers(out: ArrayList<Game.Place>) { if (g.worlds.away) return; for (c in all) if (c.to != 0L && c.state < 3) out += Game.Place("${many(c)}, on the way to ${boundFor(c)}", "⛺", c.wx, c.wz, 0xFF9AE08A, Game.PlaceKind.CACHE) else if (c.state in 1..2) out += Game.Place(if (c.state == 1) "Smoke: somebody's camped here" else "${c.title} (${many(c)})", "⛺", c.cx, c.cz, 0xFFFFC890, Game.PlaceKind.CACHE) }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) {
        o.writeInt(2); o.writeInt(next); val m = rolled.toMap(); o.writeInt(m.size); for ((k, v) in m) { o.writeLong(k); o.writeInt(v) }
        val l = all.toList(); o.writeInt(l.size)
        for (c in l) { for (v in intArrayOf(c.id, c.x, c.z, c.kind, c.day, c.state, c.y, c.trouble, c.item, c.n, c.sat)) o.writeInt(v); o.writeBoolean(c.built); o.writeBoolean(c.asked); o.writeBoolean(c.foes); val p = c.people.toList(); o.writeInt(p.size)
            for (n in p) { o.writeUTF(n.name); o.writeInt(n.trade.ordinal); o.writeInt(n.look); o.writeInt(n.talks); o.writeInt(n.mate?.let { p.indexOf(it) } ?: -1); val k = (n.little ?: emptyList<Little>()).toList(); o.writeInt(if (n.little == null) -1 else k.size); for (q in k) { o.writeUTF(q.name); o.writeBoolean(q.girl); o.writeInt(q.look); o.writeInt(q.born) } }
            o.writeLong(c.to); o.writeFloat(c.wx); o.writeFloat(c.wz) }
    }
    fun read(i: DataInputStream) {
        all.clear(); rolled.clear(); val ver = i.readInt(); next = i.readInt(); repeat(i.readInt()) { val k = i.readLong(); rolled[k] = i.readInt() }
        repeat(i.readInt()) { val v = IntArray(11) { i.readInt() }; val c = Camp(v[0], v[1], v[2], v[3].coerceIn(0, kinds.size - 1), v[4]); c.state = v[5]; c.y = v[6]; c.trouble = v[7]; c.item = v[8]; c.n = v[9]; c.sat = v[10]; c.built = i.readBoolean(); c.asked = i.readBoolean(); c.foes = i.readBoolean(); val mates = ArrayList<Int>()
            repeat(i.readInt()) { val n = Npc(i.readUTF(), Trade.entries[i.readInt().coerceIn(0, Trade.entries.size - 1)], i.readInt(), 0, 0); n.talks = i.readInt(); mates += i.readInt(); val k = i.readInt(); if (k >= 0) { n.little = CopyOnWriteArrayList(); repeat(k) { n.little!!.add(Little(i.readUTF(), i.readBoolean(), i.readInt(), i.readInt())) } }; c.people += n }
            for ((k, q) in mates.withIndex()) c.people.getOrNull(q)?.let { c.people[k].mate = it }; if (ver >= 2) { c.to = i.readLong(); c.wx = i.readFloat(); c.wz = i.readFloat() }; all += c }
    }
}
