package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Art
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Goal
import com.spyderrex.sigilwild.engine.Lot
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.Society
import com.spyderrex.sigilwild.engine.Stance
import com.spyderrex.sigilwild.engine.StarSystem
import com.spyderrex.sigilwild.engine.WorldKind
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What their next step up would take: what it's called, what to bring, and what happens when they've got it. */
class Lesson(val title: String, val items: List<Pair<Int, Int>>, val ask: String, val after: String)

/**
 * The peoples of other worlds. Each has a city, a temper, and an age of its own. The ones behind you can be taught, and their
 * cities grow while you watch; the ones ahead can teach you; most will trade, and stand with you, if you give them reason to;
 * and some have to be stopped. What a world itself needs doing is in [Quests of other worlds][Errands].
 */
class Peoples(private val g: Game) {
    companion object {
        // what's kept about a world, by number
        const val ERA = 0; const val MASK = 1; const val PHASE = 2; const val FORTS = 3; const val MOOD = 4; const val MET = 5; const val TRADE = 6; const val ALLY = 7; const val WAR = 8; const val MIGHT = 9; const val LESSON = 10
        const val GIFT = 11; const val TAUGHT = 12; const val TRIAL = 13; const val JOINED = 14; const val MISC = 15; const val RAID = 16; const val FLEET = 17; const val DONE = 18; const val STONES = 19; const val TROOPS = 20; const val SINCE = 21; const val LEN = 24
        val LESSONS = listOf(
            Lesson("Timber, thatch and a roof that stays up", listOf(B.PLANKS to 24, I.STICK to 20, I.FIBER to 12), "They sleep in heaps, and when it rains they all get up and apologize to each other. You could show them what a wall's for.", "You show them once. Somebody holds a plank up to the light, and turns it over, and holds it up again. By evening there's a street."),
            Lesson("Cutting stone", listOf(B.STONE_BRICK to 24, B.COBBLE to 20, I.SEEDS to 4), "Their houses are good houses, until somebody leans on one. They'd like to know how you get stone to sit still.", "It's all in the edges. They get that at once, and argue about it all afternoon, and then they build a bathhouse."),
            Lesson("Iron, and what to do with it", listOf(I.IRON to 14, I.COAL to 10), "They've got a black rock that gets hot, and a red rock nobody can break. You know something about both of those.", "The first nail they make is passed from hand to hand for an hour. It's a terrible nail. They've framed it."),
            Lesson("Engines, and medicine", listOf(I.STEEL to 8, I.BRASS_INGOT to 6, I.HEAL_DRAUGHT to 2), "They can hammer anything into anything. What they'd like is something that hammers by itself, and somebody who knows why people cough.", "The engine starts on the ninth try, and then can't be stopped, and by the time it has been there's a queue to see it."),
            Lesson("Lamps that drink the sky", listOf(I.AETHER to 6, I.GLIMMER to 10, B.SKYGLASS to 6), "They've followed the wires as far as wires go. They've seen your lamps. They've been very polite about it.", "When the first one lights, nobody says anything. Then every shutter in the city opens at once."),
            Lesson("The road between the stars", listOf(I.STAR_METAL to 8, I.CIRCUIT to 3, I.STARFUEL to 10), "They've been looking up. They've drawn it, even: a ship, with a very large kettle in it. They only want to know whether it would work.", "It would. It does. It comes down on the wrong side of the hill with everyone inside it singing."))
    }
    private val r get() = g.rnd
    /** What you've been taught, by those who knew. */
    val arts: MutableSet<Art> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    fun knows(a: Art) = a in arts
    val errands = Errands(g, this)
    /** How hard things hit, on this world. */
    val level get() = max(1, g.worlds.danger())

    // ------------------------------------------------------------------ a world, and what's known of it
    fun note(p: Planet): WorldNote? = g.worlds.notes[p.id]
    fun era(p: Planet): Int { val s = p.soc ?: return 0; val e = note(p)?.v?.get(ERA) ?: 0; return if (e > 0) e - 1 else s.era0 }
    fun mood(p: Planet): Int { val n = note(p); return if (n == null || n.v[MET] == 0) base(p.soc ?: return 0) else n.v[MOOD] }
    private fun base(s: Society) = when (s.stance) { Stance.OPEN -> 20; Stance.SHY -> 5; Stance.PROUD -> -5; Stance.HOSTILE -> -60 }
    fun word(p: Planet): String { val n = note(p); val m = mood(p); return when { n != null && n.v[JOINED] > 0 -> "under your flag"; n != null && n.v[WAR] > 0 -> "at war with you"; n != null && n.v[ALLY] > 0 -> "your allies"; m >= 45 -> "good friends"; m >= 15 -> "friendly"; m > -15 -> "wary"; m > -45 -> "cold"; else -> "hostile" } }
    /** Shut gates: they won't talk to you, whatever you say. */
    fun shut(p: Planet): Boolean { val n = note(p); return p.soc != null && (n == null && p.soc.stance == Stance.HOSTILE || n != null && (n.v[WAR] > 0 || n.v[MET] == 0 && p.soc.stance == Stance.HOSTILE || n.v[MOOD] <= -45)) }
    val warring: Boolean get() = g.worlds.notes.values.any { it.v[WAR] > 0 }
    /** Every people you've met, nearest thing to friends first. */
    fun known(): List<Pair<Planet, WorldNote>> = g.worlds.notes.values.filter { it.id != 0L && it.v[MET] > 0 && !Cosmos.isDeck(it.id) }.mapNotNull { n -> Cosmos.planet(g.homeSeed, n.id)?.takeIf { it.soc != null }?.let { it to n } }.sortedByDescending { it.second.v[MOOD] }
    val allies: Int get() = g.worlds.notes.values.count { it.v[ALLY] > 0 || it.v[JOINED] > 0 }

    /** Puts a world the way you left it, before any of its land is drawn. */
    fun dress(p: Planet, n: WorldNote) {
        p.era = era(p); p.mask = n.v[MASK]; p.phase = n.v[PHASE]; p.forts = n.v[FORTS]; p.stones = p.goal == Goal.STONES || n.v[STONES] == 1; p.keep = n.keep; p.relay()
    }
    /** The first time you're back on a world you knew before its people had a city: nothing is built over what's yours. */
    fun settle(p: Planet, n: WorldNote) {
        if (n.laid) return; n.laid = true
        val old = g.stat("old_${n.id}") > 0
        if (old) {
            n.v[STONES] = if (n.step in 1..3) 1 else 0
            val keep = ArrayList<IntArray>()
            if (g.hasHome) keep += intArrayOf(g.homeX, g.homeZ, 40); for (t in g.towns.others) keep += intArrayOf(t.x, t.z, 40)
            for (b in g.towns.buildings()) if (keep.none { val d = max(b.plan.w, b.plan.d); abs(it[0] - b.cx) + d < it[2] * 0.7f && abs(it[1] - b.cz) + d < it[2] * 0.7f }) keep += intArrayOf(b.cx.toInt(), b.cz.toInt(), 14)
            if (g.voyage.at == p.id && g.voyage.tier > 0) keep += intArrayOf(g.voyage.x.toInt(), g.voyage.z.toInt(), 10)
            g.stars.frontAt(p.id)?.let { f -> if (g.stars.sx(f) != 0 || g.stars.sz(f) != 0) keep += intArrayOf(g.stars.sx(f), g.stars.sz(f), 18) }
            // anywhere you've done more than a little digging or building
            for ((k, m) in g.world.edits) if (m.size > 26) { val x = Chunk.keyX(k) * 16 + 8; val z = Chunk.keyZ(k) * 16 + 8; if (keep.none { val dx = it[0] - x; val dz = it[1] - z; dx * dx + dz * dz < (it[2] - 6) * (it[2] - 6) }) keep += intArrayOf(x, z, 13) }
            n.keep = keep.take(60); dress(p, n)
            // the old stones are gone from places that have a new story, and so are the holes somebody once dug where a city stands now
            for ((k, m) in g.world.edits) { val cx = Chunk.keyX(k) * 16; val cz = Chunk.keyZ(k) * 16; val near = p.sites.filter { it.type >= Planet.CITY && it.x + it.r > cx - 2 && it.x - it.r < cx + 18 && it.z + it.r > cz - 2 && it.z - it.r < cz + 18 }
                val it = m.entries.iterator(); while (it.hasNext()) { val e = it.next(); val b = e.value.toInt() and 255; val x = cx + (e.key and 15); val z = cz + (e.key shr 4 and 15)
                    if (!p.stones && (b == B.OBELISK || b == B.OBELISK_LIT || b == B.HEART) || near.any { s -> (x - s.x) * (x - s.x) + (z - s.z) * (z - s.z) <= (s.r + 1) * (s.r + 1) }) it.remove() } }
        } else dress(p, n)
    }
    /** Called at every arrival, and when a saved game wakes on another world. */
    fun arrive() { val p = g.worlds.planet ?: return; if (p.kind == WorldKind.ORBIT) return; val n = g.worlds.here; settle(p, n); dress(p, n); folkT = 0f; freeT = 8f; gateT = 0f; errands.fresh() }
    /** Draws part of a world again, as it stands now. */
    fun redraw(p: Planet, x: Int, z: Int, r: Int) { val n = g.worlds.here; p.era = era(p); p.mask = n.v[MASK]; p.phase = n.v[PHASE]; p.forts = n.v[FORTS]; g.world.regen(x, z, r); freeT = 6f }
    /** Something may have been built where you were standing. */
    private var freeT = 0f
    private fun room(dt: Float) { if (freeT <= 0f) return; freeT -= dt; val q = g.player; val x = floor(q.x).toInt(); val z = floor(q.z).toInt(); if (!g.world.ready(x, z)) return
        fun up(px: Float, py: Float, pz: Float): Float? { val bx = floor(px).toInt(); val bz = floor(pz).toInt(); val by = floor(py + 0.1f).toInt(); val a = g.world.get(bx, by, bz); val b = g.world.get(bx, by + 1, bz); if (a < 0 || !(B.solid[a] || b > 0 && B.solid[b])) return null; for (y in by..Chunk.H - 3) if (!B.solid[max(0, g.world.get(bx, y, bz))] && !B.solid[max(0, g.world.get(bx, y + 1, bz))]) return y.toFloat(); return null }
        if (!g.aloft) up(q.x, q.y, q.z)?.let { q.y = it + 0.05f; q.vy = 0f; q.fallSpeed = 0f }; for (m in g.mobs) if (m.npc != null) up(m.x, m.y, m.z)?.let { m.y = it + 0.05f; m.settle() } }

    // ------------------------------------------------------------------ how they feel
    fun feel(p: Planet, by0: Int) { val s = p.soc ?: return; val n = note(p) ?: return; val was = word(p); val by = if (by0 > 0 && knows(Art.STARTONGUE)) by0 + (by0 + 2) / 3 else by0; n.v[MOOD] = (n.v[MOOD] + by).coerceIn(-100, 100); if (by0 > 0 && by0 >= 5) g.worlds.befriend(s.race, 1)
        if (n.v[ALLY] > 0 && n.v[MOOD] < 25) { n.v[ALLY] = 0; g.say("${cap(s.name)} won't call you an ally any more.") }; if (word(p) != was) g.say("${cap(s.name)}: ${word(p)}."); g.saveRequested = true }
    fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
    private val ok = "Right" to { z: Game -> z.dialog = null }
    private fun meet(p: Planet) { val s = p.soc ?: return; val n = g.worlds.here; if (n.v[MET] > 0) return; n.v[MET] = 1; n.v[MOOD] = base(s) + (if (s.stance == Stance.HOSTILE) 0 else min(30, g.stat("hail_${p.id}"))); n.v[MIGHT] = 40 + s.era0 * 14 + p.danger * 8; n.v[SINCE] = g.day; g.bump("peoples_met"); g.gainXp(25)
        if (s.stance != Stance.HOSTILE) g.tip("peoples", "You've met a people of another world. Talk to anyone in their city to speak with whoever's in charge. If they're behind you, teach them, and watch the city change. If they're ahead, they might teach you. Gifts, trade and help make friends, and friends make allies. They're all on the Peoples page of your Journal.") }

    // ------------------------------------------------------------------ talking
    fun talk(m: Mob, n: Npc) {
        val p = g.worlds.planet ?: return; val s = p.soc; val race = n.race ?: return
        if (s != null) meet(p); if (errands.talk(p, m, n)) return
        if (s == null || race != s.race) { g.worlds.nativeDialog(m, n); return }
        if (n.name == s.leader || n.name.startsWith("the Mayor")) { audience(p, n.look); return }
        g.worlds.nativeDialog(m, n)
    }
    private fun hello(p: Planet, s: Society): String { val n = note(p)!!; return when { n.v[JOINED] > 0 -> "\"We kept the old flag, for the birds. Yours is on the pole.\""; n.v[ALLY] > 0 -> "\"You don't have to knock. You never had to knock.\""; mood(p) >= 30 -> "\"There you are. We were only just saying.\""; s.stance == Stance.PROUD && mood(p) < 15 -> "\"You may speak. We don't promise to listen, but we'll look as if we are.\""; s.stance == Stance.SHY && mood(p) < 15 -> "\"Oh. You're looking right at us. Hello. That's quite all right. Hello.\""; s.stance == Stance.HOSTILE -> "\"You've got a nerve,\" and then, after a while, \"Sit down, then.\""; else -> "\"Come in, mind the step. You've come a long way, and I expect you want something. Everybody does. It's no shame.\"" } }
    /** Before whoever's in charge. */
    fun audience(p: Planet, look: Int = 0) {
        val s = p.soc ?: return; val n = note(p) ?: return; val there = g.worlds.id == p.id; val e = era(p); val o = ArrayList<Pair<String, (Game) -> Unit>>(); val back = { _: Game -> audience(p, look) }
        if (there) errands.offers(p, o)
        if (!there && e < 6 && ahead() > e) o += "(You could teach them ${LESSONS[e].title.lowercase()}, if you went there)" to back
        if (there && e < 6 && ahead() > e) { val t = LESSONS[e]; o += (if (n.v[LESSON] == g.day) "(They're still trying out what you showed them. Come back tomorrow)" else "Teach them: ${t.title.lowercase()}") to { _: Game -> if (n.v[LESSON] != g.day) lesson(p, look) else audience(p, look) } }
        if (there && e >= 5 && !knows(s.art)) o += (if (n.v[MOOD] < 25) "(They know things you don't. They'd have to like you better)" else "What could you teach us?") to { _: Game -> if (n.v[MOOD] >= 25) learn(p, look) else audience(p, look) }
        val rich = g.craftHave(I.SILVER); val likes = Tales.asks[s.race]!!.first()
        o += (if (n.v[GIFT] == g.day) "(They've had a gift from you today)" else if (rich < 100) "(A gift would be 100 silver)" else "Give a gift: 100 silver") to { _: Game -> if (n.v[GIFT] != g.day && g.craftHave(I.SILVER) >= 100) { g.takeForCraft(I.SILVER, 100); gave(p, 10) }; audience(p, look) }
        if (n.v[GIFT] != g.day && g.craftHave(likes.first) >= likes.second) o += "Give ${likes.second} ${I.name(likes.first)}: they're very fond of it" to { _: Game -> g.takeForCraft(likes.first, likes.second); gave(p, 14); audience(p, look) }
        if (n.v[JOINED] == 0) {
            o += (if (n.v[TRADE] > 0) "✓ You trade with them" else if (n.v[MOOD] < 10) "(Trade: they'd have to like you better)" else "Let's trade") to { _: Game -> trade(p); audience(p, look) }
            o += (if (n.v[ALLY] > 0) "✓ You're allies" else if (n.v[MOOD] < 50) "(An alliance: they'd have to trust you)" else "Stand with us, and we'll stand with you") to { _: Game -> ally(p); audience(p, look) }
        }
        o += "Buy and sell" to { _: Game -> g.worlds.trade(null, s.race) }
        o += "What are you people like?" to { _: Game -> g.dialog = Dialog(cap(s.name), about(p), listOf("Back" to back), 0xFF000000 or s.race.skin) }
        if (n.v[WAR] == 0 && n.v[JOINED] == 0 && n.v[MOOD] < 0) o += "Prepare yourselves. This is war" to { _: Game -> g.dialog = Dialog("War with ${s.name}?", "They have ${if (p.goal == Goal.WAR) "three forts, a city" else "a city"} and a fleet. Trade stops, and nobody there will speak to you until it's over.\n\n(You can ask for peace at any time, for silver.)", listOf("Declare war" to { z: Game -> z.dialog = null; war(p) }, "Think again" to back), 0xFFFF7A6A) }
        o += "Farewell" to { z: Game -> z.dialog = null }
        g.dialog = Dialog("${cap(s.leader)} of ${s.city}" + (if (there) "" else ", by lamp-signal"), hello(p, s) + "\n\n(${cap(s.name)}: ${Society.ERAS[e].lowercase()}; ${word(p)}, ${n.v[MOOD]} of 100.)", o, 0xFF000000 or s.race.skin)
    }
    /** A room with a flag for everybody in it, and a lamp that reaches a very long way. */
    fun embassy() {
        val l = known().filter { it.second.v[WAR] == 0 }; g.tip("embassy", "An Embassy! From here you can speak with any people you've met, wherever they are: send gifts, open trade, and make alliances. Friends grow fonder of you by themselves while it stands.")
        g.dialog = Dialog("The Embassy", if (known().isEmpty()) "There are twelve flagpoles, and no flags. The ambassador is asleep in a chair with a hat over his face.\n\n(Meet a people of another world, and you'll be able to speak with them from here.)" else "There's a small room for each of them, with a chair that suits. The big lamp in the middle clicks, and somebody a very long way off clicks back.\n\nWho would you like to speak with?", l.take(9).map { (p, _) -> "${cap(p.soc!!.name)} of ${p.name}: ${word(p)}" to { _: Game -> audience(p) } } + known().filter { it.second.v[WAR] > 0 }.map { (p, _) -> "Ask ${p.soc!!.name} for peace (${peacePrice(p)} silver)" to { z: Game -> z.dialog = null; peace(p) } } + ("Thank you" to { z: Game -> z.dialog = null }), 0xFFB8D0F0) }
    val embassies: Boolean get() = g.stat("embassies") > 0
    fun about(p: Planet): String { val s = p.soc!!; val e = era(p); val n = note(p); return "${cap(s.name)}, a people of the ${s.race.folk}. ${Society.ERA_WORDS[e]}\n\n${s.government} ${s.custom}\n\nTheir city is ${s.city}, laid out ${s.plot.words}." + (if (e >= 5) "\n\nThey know the secret of ${s.art.title.lowercase()}." else "") + (if ((n?.v?.get(TAUGHT) ?: 0) > 0) "\n\nYou've taught them ${n!!.v[TAUGHT]} ${if (n.v[TAUGHT] == 1) "thing" else "things"}. They've named a bridge after you." else "") }
    private fun gave(p: Planet, k: Int) { note(p)?.v?.set(GIFT, g.day); feel(p, k); g.sound(Sfx.COINS) }
    fun trade(p: Planet) { val s = p.soc ?: return; val n = note(p) ?: return; if (n.v[TRADE] > 0 || n.v[MOOD] < 10) return; n.v[TRADE] = 1; feel(p, 5); g.bump("pacts"); g.bump("star_trade"); g.sound(Sfx.COINS); g.say("You and ${s.name} are trading. Every morning, a ship brings ${goods(p).joinToString(", ") { "${it.second} ${I.name(it.first).lowercase()}" }} to your Yard at home."); g.kin.tell("A trade pact with ${s.name}, of ${p.name}.") }
    fun ally(p: Planet) { val s = p.soc ?: return; val n = note(p) ?: return; if (n.v[ALLY] > 0 || n.v[MOOD] < 50) return; n.v[ALLY] = 1; g.arcana.find(Where.PEOPLE, "${cap(s.name)} have something they only show to friends."); feel(p, 5); g.bump("alliances"); g.bump("star_allies"); g.sound(Sfx.VICTORY); g.say("${cap(s.name)} will stand with you: in the sky, and wherever your people have to fight."); g.kin.tell("You and ${s.name}, of ${p.name}, are allies."); if (g.worlds.id == p.id) errands.won(p) else if (p.goal == Goal.WAR) g.say("Go and see them, on ${p.name}. They'll want to shake your hand.") }

    // ------------------------------------------------------------------ teaching
    /** How far along your own people are, on the same ladder. */
    fun ahead(): Int { val l = g.stat("town_level"); return if (g.voyage.tier >= 2 || l >= 6) 6 else if (g.voyage.tier >= 1 || l >= 5) max(5, l) else max(1, l + 1) }
    private fun lesson(p: Planet, look: Int) {
        val e = era(p); val t = LESSONS.getOrNull(e) ?: return; val have = t.items.all { g.craftHave(it.first) >= it.second }; val s = p.soc!!
        g.dialog = Dialog(t.title, "${t.ask}\n\nBring: ${t.items.joinToString(", ") { "${it.second} ${I.name(it.first)} (you have ${g.craftHave(it.first)})" }}.\n\n(${s.city} will become ${listOf("a village of wood", "a town of stone", "a town that works iron", "a city with engines in it", "a city of lamps", "a city that sails between the stars")[e]}, in front of you.)",
            listOf(if (have) "Show them" to { z: Game -> z.dialog = null; for ((i, n) in t.items) g.takeForCraft(i, n); teach(p) } else "I'll bring it" to { z: Game -> z.dialog = null; g.say("They need ${t.items.filter { g.craftHave(it.first) < it.second }.joinToString(", ") { "${it.second} ${I.name(it.first)}" }}. It's on your Needs list.") }, "Back" to { _: Game -> audience(p, look) }), 0xFF000000 or s.race.skin)
        if (!have) want = p.id
    }
    /** The world whose lesson you've promised to bring things for. */
    var want = 0L
    /** The lesson you've promised, for the list of things to gather. */
    fun wanted(): Project? { if (want == 0L) return null; val p = Cosmos.planet(g.homeSeed, want) ?: return null; val s = p.soc ?: return null; val e = era(p); val t = LESSONS.getOrNull(e) ?: return null; val c = p.site(Planet.CITY); val here = g.worlds.id == want; return Project("lesson", "To teach ${s.name}: ${t.title.lowercase()}", "the lesson", "Take it to ${s.leader}, in ${s.city}, on ${p.name}.", t.items.map { Need(it.first, it.second) }, false, false, if (here && c != null) c.x + 0.5f else Float.NaN, c?.let { it.z + 0.5f } ?: 0f, "${s.city}, on ${p.name}") }
    fun teach(p: Planet) {
        val s = p.soc ?: return; val n = g.worlds.here; val e = era(p); if (e >= 6) return; val t = LESSONS[e]; n.v[ERA] = e + 2; n.v[LESSON] = g.day; n.v[TAUGHT]++; n.v[MIGHT] += 14; if (want == p.id) want = 0L
        g.bump("lessons"); g.gainXp(50 + e * 20); g.sound(Sfx.FANFARE); g.score.later(1f, Sfx.HAMMER); g.score.later(1.4f, Sfx.HAMMER); g.score.later(1.9f, Sfx.CHEER); g.flash = max(g.flash, 0.35f)
        val c = p.site(Planet.CITY); if (c != null) redraw(p, c.x, c.z, c.r + 2); for (h in p.sites) if (h.type == Planet.HAMLET || h.type == Planet.CITY && h.k > 0) g.world.regen(h.x, h.z, h.r + 2)
        feel(p, 16); g.kin.tell("${cap(s.name)} have learned ${t.title.lowercase()} from you.")
        g.reading = "${t.title.uppercase()}\n\n${t.after}\n\n${cap(s.name)} are ${Society.ERAS[e + 1].lowercase()} now.\n\n(Look at ${s.city}: it has changed. Tomorrow they'll be ready for more.)"; errands.taught(p); g.saveRequested = true
    }

    // ------------------------------------------------------------------ being taught
    private fun price(p: Planet): List<Pair<Int, Int>> { val a = Tales.asks[p.soc!!.race]!!; return listOf(I.SILVER to 300, a[0].first to a[0].second * 3, listOf(I.STAR_METAL, I.STARGLASS, I.AETHER, I.CIRCUIT)[p.soc.art.ordinal % 4] to 5) }
    private fun learn(p: Planet, look: Int) {
        val s = p.soc!!; val c = price(p); val can = c.all { g.craftHave(it.first) >= it.second }
        g.dialog = Dialog(s.art.title, "\"It isn't hard,\" they say. \"It only takes four hundred years to notice.\"\n\n${s.art.desc}\n\nThey'd want ${c.joinToString(", ") { "${it.second} ${I.name(it.first)} (${g.craftHave(it.first)})" }} for it. And before that, they'd like to be sure you were listening.",
            listOf(if (can) "I'm listening" to { _: Game -> exam(p, 0, 0) { for ((i, n) in c) g.takeForCraft(i, n); taught(p, s.art) } } else "I'll be back" to { z: Game -> z.dialog = null }, "Back" to { _: Game -> audience(p, look) }), 0xFF000000 or s.race.skin)
    }
    /** Three questions; two right will do. */
    fun exam(p: Planet, k: Int, right: Int, then: () -> Unit) {
        val col = 0xFF000000 or (p.soc?.race?.skin ?: 0x9AD0FFL)
        if (k >= 3 || right >= 2) { if (right >= 2) { g.dialog = null; then() } else g.dialog = Dialog("Not today", "\"No,\" they say, quite kindly. \"But you got nearer than most. Go for a walk, and come back, and we'll ask you something else.\"", listOf("I'll do that" to { z: Game -> z.dialog = null }), col); return }
        val q = g.wits.make(1 + r.nextInt(6), 1 + r.nextInt(3)); g.dialog = Dialog("Question ${k + 1} of 3", q.ask, q.answers.mapIndexed { i, a -> a to { _: Game -> val yes = i == q.right; g.sound(if (yes) Sfx.OK else Sfx.NO); g.dialog = Dialog(if (yes) "Just so" else "Ah. No", (if (yes) "They nod, all of them, one after another." else "It was: ${q.answers[q.right]}.") + (if (q.why.isEmpty()) "" else "\n\n${q.why}"), listOf("Go on" to { _: Game -> exam(p, k + 1, right + (if (yes) 1 else 0), then) }), col) } }, col)
    }
    fun taught(p: Planet, a: Art) { if (!arts.add(a)) return; g.bump("arts"); g.gainXp(200); g.sound(Sfx.FANFARE); g.flash = max(g.flash, 0.5f); g.refreshGear(); g.kin.tell("You've learned ${a.title.lowercase()} on ${p.name}."); g.reading = "${a.title.uppercase()}\n\nThey show you with their hands, and then with yours, and then they make you do it with your eyes shut.\n\nIt was there the whole time. That's the annoying thing.\n\n${a.desc}\n\n(What you've been taught is on the Peoples page of your Journal.)"; g.saveRequested = true }

    // ------------------------------------------------------------------ a city, going about its business
    private var folkT = 0f
    private fun stand(st: Planet.Site, l: Lot): FloatArray { val d = l.half + 2; return floatArrayOf(st.x + l.x + l.fx * d + 0.5f, st.z + l.z + l.fz * d + 0.5f) }
    private fun crowd(p: Planet) {
        val s = p.soc ?: return; val pl = g.player; if (g.underground || g.realms.field != null) return
        for (st in p.sites) { val plan = st.plan ?: continue; val d = g.dist2(st.x.toFloat(), st.z.toFloat(), pl.x, pl.z); val reach = st.r + 22f; if (d > reach * reach || !g.world.ready(st.x, st.z)) continue
            if (st.type == Planet.CITY && st.k == 0 && shut(p)) { gate(p, st, d); continue }
            meet(p); val e = era(p); val want = if (st.type == Planet.HAMLET) 4 else 7 + e / 2; val tag = st.x.toLong() * 100000 + st.z; val mine = g.mobs.filter { it.quarry == tag && !it.dead }
            if (st.type == Planet.CITY && mine.none { it.npc?.name == s.leader || it.npc?.name == "the Mayor of ${s.city2}" }) { val h = plan.lots[0]; val at = stand(st, h); if (g.world.ready(floor(at[0]).toInt(), floor(at[1]).toInt())) { val n = Npc(if (st.k == 0) s.leader else "the Mayor of ${s.city2}", Trade.GUARD, ((s.race.ordinal + 1) shl 24) or (s.rule * 977 + 5 + st.k), 0, 0); put(p, n, at, tag, 2.5f)?.helm = false; return } }
            if (mine.size < want) { val live = plan.lots.filter { it.from <= e }; val near = live.shuffled(r).take(8).minByOrNull { l -> val a = stand(st, l); val q = g.dist2(a[0], a[1], pl.x, pl.z); if (q < 60f) 1e9f else q } ?: continue; val at = stand(st, near); if (!g.world.ready(floor(at[0]).toInt(), floor(at[1]).toInt())) continue
                val n = g.worlds.native(s.race, Random(p.seed + (near.k * 31 + mine.size) % 40 + st.k * 7)); if (mine.any { it.npc?.name == n.name }) continue; put(p, n, at, tag, 9f); return } }
        // on a world that's at war with you, nobody's out for a walk
        if (g.worlds.here.v[WAR] > 0 && g.difficulty > 0 && g.dialog == null && !g.aloft && r.nextFloat() < 0.02f) { val f = p.sites.firstOrNull { it.type == Planet.FORT && p.forts and (1 shl it.k) == 0 && g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) < 90f * 90f } ?: return; if (g.mobs.count { it.type == MobType.SOLDIER && !it.dead } < 3) { val a = r.nextFloat() * 6.283f; val x = pl.x + cos(a) * 24f; val z = pl.z + sin(a) * 24f; if (g.world.ready(floor(x).toInt(), floor(z).toInt()) && Sense.ground(g.world, x, z)) g.mobs.add(Mob(MobType.SOLDIER, x, g.foes.ground(x, z), z, level).also { it.coat = s.color; it.helm = true; it.kin = s.race; it.aggro = true; it.epithet = "${s.race.one} scout"; it.archer = r.nextFloat() < 0.4f }) } }
    }
    private fun put(p: Planet, n: Npc, at: FloatArray, tag: Long, roam: Float): Mob? { val x = at[0]; val z = at[1]; val m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; it.homeX = x; it.homeZ = z; it.quarry = tag; it.coat = p.soc!!.color }; if (!Sense.ground(g.world, x, z)) { val s = Sense.dry(g.world, m, x, m.y, z); m.x = s[0]; m.y = s[1]; m.z = s[2] }; g.mobs.add(m); return m }

    // ------------------------------------------------------------------ gates that are shut
    private var gateT = 0f
    private fun tint(s: Society) = 0xFF000000 or s.color
    private fun gate(p: Planet, st: Planet.Site, d: Float) {
        if (d > (st.r + 8f) * (st.r + 8f) || g.dialog != null || g.reading != null || g.aloft || g.dead || gateT > 0f || g.voyage.landing) return; gateT = 25f; val s = p.soc!!; meet(p); val n = g.worlds.here
        if (n.v[WAR] == 0) { g.sound(Sfx.DRUMS); val fee = 250 + p.danger * 50
            g.dialog = Dialog("The gates of ${s.city}", "They're shut, and there's a row of spears along the top.\n\n\"That's far enough,\" says a voice. \"This is the world of ${s.name}. We didn't ask you here. Everything you can see is ours, and we've been meaning to see about yours.\"", listOf(
                "We've come in peace, and we've brought $fee silver" to { z: Game -> z.dialog = null; if (g.craftHave(I.SILVER) < fee) g.say("You haven't got $fee silver. They can count.") else { g.takeForCraft(I.SILVER, fee); n.v[MOOD] = -12; g.sound(Sfx.COINS); g.bump("gates_opened"); g.say("There's a long silence, and then a lot of bolts. You may come in, one at a time."); g.saveRequested = true } },
                "We'll be back, and we won't be alone" to { z: Game -> z.dialog = null; war(p) }, "Walk away" to { z: Game -> z.dialog = null; g.say("Nobody follows you. Somebody throws a turnip.") }), tint(s)); return }
        siege(p, st)
    }
    fun war(p: Planet) { val s = p.soc ?: return; val n = note(p) ?: return; if (n.v[WAR] > 0) return; n.v[WAR] = 1; n.v[TRADE] = 0; n.v[ALLY] = 0; n.v[MOOD] = -80; n.v[RAID] = g.day + 4; gateT = 15f; g.sound(Sfx.DRUMS); g.space.refresh(); g.kin.tell("You're at war with ${s.name}, of ${p.name}."); g.mobs.removeAll { it.npc?.race == s.race && it.npc?.recruited == false && it.quarry != 0L }
        g.dialog = Dialog("War with ${s.name}", "${if (held(p) > 0) "They hold ${p.name} from ${s.city}, and from three forts around it. They've a fleet overhead as well.\n\nTake the forts first: each one you hold is a base of your own, with beds and a fire, and fighters who'll come when you need them. Beat the fleet, and nobody can reinforce the city. Then the city." else "They hold ${p.name} from ${s.city}, and they've a fleet overhead.\n\nBeat the fleet, and nobody can reinforce the city. A Field Base of your own nearby gives you somewhere to wake up, and more fighters. Then the city."}\n\nA Hearth of your own on this world helps too: your soldiers there will march with you. And friends on other worlds have ships.\n\n(You can also stop. It costs silver, and they'll be insufferable about it.)", listOf("Let's begin" to { z: Game -> z.dialog = null }), tint(s)); g.saveRequested = true }
    /** How many forts of theirs are still in the way: not every people has built any. */
    private fun held(p: Planet) = p.sites.count { it.type == Planet.FORT && note(p)!!.v[FORTS] and (1 shl it.k) == 0 }
    fun peacePrice(p: Planet) = max(0, 500 - Integer.bitCount(note(p)!!.v[FORTS]) * 150 - (if (note(p)!!.v[FLEET] > 0) 100 else 0))
    fun peace(p: Planet) { val s = p.soc ?: return; val n = note(p) ?: return; val c = peacePrice(p); if (g.craftHave(I.SILVER) < c) { g.say("They want $c silver before they'll put it in writing."); return }; g.takeForCraft(I.SILVER, c); n.v[WAR] = 0; n.v[MOOD] = -10; g.space.refresh(); g.sound(Sfx.QUEST); g.say("Peace with ${s.name}. Everybody signs. They've spelled your name wrong, on purpose."); g.kin.tell("Peace with ${s.name}."); g.saveRequested = true }

    /** Who'd fight beside you on this world, besides whoever's with you already. */
    fun support(): Int { val n = g.worlds.here; var k = min(6, g.army.soldiers().count { !it.following }) + Integer.bitCount(n.v[FORTS]) * 2 + min(6, allies * 2) + (if (n.v[FLEET] > 0) 2 else 0) + (if (g.stars.free > 0) 2 else 0); if (n.v[TROOPS] == g.day) k += min(12, max(4, g.stat("men_home"))); if (g.buildings.any { it.plan == Plan.OUTPOST && it.done }) k += 4; return min(22, k) }
    /** Somebody from a friendly world, for a battle. */
    fun comrade(): Race? = known().filter { it.second.v[ALLY] > 0 || it.second.v[JOINED] > 0 }.randomOrNull(r)?.first?.soc?.race
    private fun send(p: Planet, again: () -> Unit): Pair<String, (Game) -> Unit>? { val n = g.worlds.here; if (n.v[TROOPS] == g.day) return null; val men = min(12, max(4, g.stat("men_home"))); return "Send for your soldiers at home ($men of them; 3 star fuel)" to { z: Game -> z.dialog = null; val v = g.voyage; if (v.fuel + g.inv.count(I.STARFUEL) < 4) g.say("There isn't the fuel for it.") else { var c = 3; val k = min(c, g.inv.count(I.STARFUEL)); if (k > 0) g.inv.remove(I.STARFUEL, k); c -= k; v.fuel -= c; n.v[TROOPS] = g.day; g.sound(Sfx.THRUST); g.sound(Sfx.FANFARE); g.say("A troopship comes down behind the hill. Until tonight, $men of your own will fight wherever you do.") }; again() } }
    private fun makes(p: Planet) = if (era(p) >= 5) listOf(MobType.SOLDIER, MobType.TROOPER, MobType.SOLDIER, MobType.DRONE) else listOf(MobType.SOLDIER)
    private fun captain(p: Planet, x: Float, z: Float, title: String, k: Float): Mob = Mob(MobType.SOLDIER, x, g.foes.ground(x, z), z, level + 1, champion = true).also { it.side = 2; it.coat = p.soc!!.color; it.helm = true; it.kin = p.soc.race; it.epithet = title; it.aggro = true; it.maxHp = (it.maxHp * k).toInt(); it.hp = it.maxHp }
    fun fort(p: Planet, st: Planet.Site) {
        val s = p.soc!!; val n = g.worlds.here; val nm = "the ${listOf("North", "Hill", "Black")[st.k % 3]} Fort"; val foes = 7 + era(p) * 2 + min(6, p.danger); val sup = support(); if (g.dialog != null) return
        g.dialog = Dialog(cap(nm), "Four walls, a keep, and a flag with too many points on it. They've seen you.\n\nAbout $foes of them, and a captain. ${if (sup > 0) "$sup fighters would come with you" else "Nobody's here but you"}${g.army.squad().size.let { if (it > 0) ", and $it of your own beside you" else "" }}.", listOfNotNull("Attack" to { z: Game -> z.dialog = null
            val cap = captain(p, st.x - 1f, st.z + 2f, "Captain of $nm", 1f); g.mobs.add(cap); g.sound(Sfx.DRUMS)
            g.realms.begin(Field("The fight for $nm", st.x + 0.5f, st.z + 0.5f, s.color, foes, sup, level, true, cap, makes(p)).also { it.race = s.race }.also { f -> f.done = { won -> if (won) taken(p, st, nm) else { gateT = 20f; errands.rest(20f); g.say("You fall back from $nm. It'll still be there tomorrow.") } } }) },
            send(p) { errands.rest(1f) }, "Not yet" to { z: Game -> z.dialog = null; errands.rest(25f) }), tint(s))
    }
    private fun taken(p: Planet, st: Planet.Site, nm: String) { val n = g.worlds.here; errands.rest(3f); gateT = 0f; n.v[FORTS] = n.v[FORTS] or (1 shl st.k); n.v[MIGHT] = max(20, n.v[MIGHT] - 15); g.bump("forts"); g.bump("battles_won"); g.gainXp(70 + p.danger * 8); g.give(I.SILVER, 80 + p.danger * 15); g.give(I.STAR_METAL, 2); g.hp = g.maxHp.toFloat(); redraw(p, st.x, st.z, st.r + 1); if (!g.hasHome) { g.spawnX = st.x + 3.5f; g.spawnZ = st.z + 3.5f; g.spawnY = g.world.gen.height(st.x, st.z) + 1.1f }
        val c = Integer.bitCount(n.v[FORTS]); g.kin.tell("You've taken $nm, on ${p.name}."); g.say("$nm is yours! There are beds, a fire and a chest. ${if (c < 3) "$c of 3 forts." else "All three. Only the city's left."}".replaceFirstChar { it.uppercase() }); g.saveRequested = true }
    private fun siege(p: Planet, st: Planet.Site) {
        val s = p.soc!!; val n = g.worlds.here; val left = held(p); val foes = 12 + era(p) * 3 + min(10, p.danger * 2) + left * 9 + (if (n.v[FLEET] > 0) 0 else 6); val sup = support()
        g.dialog = Dialog("The gates of ${s.city}", "Shut, and barred, and somebody's put a cart behind them.\n\nAbout $foes soldiers" + (if (left > 0) ", counting the ones who'd come from the $left ${if (left == 1) "fort" else "forts"} they still hold" else "") + (if (n.v[FLEET] > 0) "" else ", and the ones their fleet would land") + ". You'd have $sup with you${g.army.squad().size.let { if (it > 0) ", and your squad" else "" }}.", listOfNotNull("Sound the attack" to { z: Game -> z.dialog = null; storm(p, st, foes, sup) }, send(p) { gateT = 1f },
            "Offer peace (${peacePrice(p)} silver)" to { z: Game -> z.dialog = null; peace(p) }, "Not today" to { z: Game -> z.dialog = null }), tint(s))
    }
    private fun storm(p: Planet, st: Planet.Site, foes: Int, sup: Int) {
        val s = p.soc!!; val a = atan2(g.player.z - st.z, g.player.x - st.x); val x = st.x + cos(a) * (st.r - 8f); val z = st.z + sin(a) * (st.r - 8f); val cap = captain(p, x, z, cap(s.leader), 2.2f + p.danger * 0.12f); g.mobs.add(cap); g.sound(Sfx.DRUMS); g.sound(Sfx.FANFARE)
        g.realms.begin(Field("The battle of ${s.city}", x, z, s.color, foes, sup, level, true, cap, makes(p)).also { it.race = s.race }.also { f -> f.done = { won -> if (won) fell(p) else { gateT = 30f; g.say("You fall back from ${s.city}. They ring every bell they have.") } } })
    }
    private fun fell(p: Planet) { val s = p.soc!!; val n = g.worlds.here; n.v[WAR] = 0; n.v[MIGHT] = 20; n.v[FORTS] = 7; g.bump("sieges"); g.bump("star_wars"); g.bump("battles_won"); g.gainXp(300 + p.danger * 30); g.give(I.STAR_METAL, 8); g.space.refresh(); g.kin.tell("${s.city} has fallen. You were there.")
        g.dialog = Dialog("${s.city} surrenders", "The gate opens from the inside. ${cap(s.leader)} comes out alone, takes off a helmet, and turns out to be about the age of somebody's aunt.\n\n\"Well,\" says ${s.leader}. \"We were always told it would be us doing this.\"", listOf(
            "Go home, and be good neighbors" to { z: Game -> z.dialog = null; n.v[MOOD] = 35; n.v[TRADE] = 1; g.say("Nobody seems to know what to do. Then somebody brings out chairs. ${cap(s.name)} will trade with you."); errands.won(p) },
            "Fly our flag" to { z: Game -> z.dialog = null; n.v[MOOD] = 25; n.v[JOINED] = 1; n.v[TRADE] = 1; g.bump("worlds_joined"); g.say("It goes up slowly, because the rope's new. ${p.name} is under your flag. What it makes, it'll share."); errands.won(p) },
            "You'll pay for this (1,500 silver)" to { z: Game -> z.dialog = null; n.v[MOOD] = -25; g.give(I.SILVER, 1500); val (i, m) = Gear.loot(r, 6, 2, 3); g.give(i, 1, false, m); g.say("They count it out in the square, twice, and nobody looks at anybody."); errands.won(p) }), tint(s)); g.saveRequested = true }

    // ------------------------------------------------------------------ in the sky, and every morning
    fun fleets(sys: StarSystem): List<Armada> { val out = ArrayList<Armada>(); for (p in sys.planets) { val n = note(p) ?: continue; val s = p.soc ?: continue; if (n.v[WAR] == 0 || n.v[FLEET] > 0 && n.v[FLEET] + 8 > g.day) continue; val e = era(p); out += Armada("n${p.id}_${n.v[FLEET]}", Armada.NATION, "The fleet of ${s.name}", p.id, 4 + e + min(5, p.danger), max(0, e / 2 - 1 + p.danger / 3), if (e >= 6) 1 else 0, s.color, 2 + p.danger, if (e < 4) "They've bought them secondhand, and painted them." else "Every one of them has been polished.") }; return out }
    /** Their fleet's been seen off by yours, without you. */
    fun routed(a: Armada): String { val p = Cosmos.planet(g.homeSeed, a.near) ?: return ""; val n = note(p) ?: return ""; n.v[FLEET] = max(1, g.day); n.v[MIGHT] = max(20, n.v[MIGHT] - 15); return "The sky over ${p.name} is yours. ${p.soc?.name ?: "They"} can't land more soldiers there for a week, and they're not as strong as they were." }
    fun beaten(a: Armada) { val p = Cosmos.planet(g.homeSeed, a.near) ?: return; val n = note(p) ?: return; n.v[FLEET] = max(1, g.day); n.v[MIGHT] = max(20, n.v[MIGHT] - 15); g.gainXp(70 + a.lvl * 12); g.bump("fleets"); g.give(I.SILVER, 90 + a.lvl * 25); g.give(I.STAR_METAL, 3); g.space.refresh(); g.say("The sky over ${p.name} is yours. Nobody can land more soldiers there for a week."); g.saveRequested = true }
    /** What they send, every day. */
    fun goods(p: Planet): List<Pair<Int, Int>> { val e = era(p); val n = note(p); val m = (0.6f + e * 0.25f) * (if ((n?.v?.get(JOINED) ?: 0) > 0) 2f else if ((n?.v?.get(ALLY) ?: 0) > 0) 1.4f else 1f); return listOf(I.SILVER to (22 + e * 10) * (if ((n?.v?.get(JOINED) ?: 0) > 0) 2 else 1)) + g.frontier.lodeOf(p.kind).map { it.first to max(1, (it.second * m).toInt()) } }
    private var today = -1; private val letters = java.util.ArrayDeque<Dialog>(); fun news(): Dialog? = letters.poll()
    fun pass() { today = g.day; dawn() }
    fun holdOff(n: Int) { for (q in g.worlds.notes.values) { if (q.v[WAR] > 0) q.v[RAID] += n; if (q.v[FLEET] > 0) q.v[FLEET] += n } }
    private fun dawn() {
        val sum = LinkedHashMap<Int, Int>(); var from = 0
        for ((p, n) in known()) { val s = p.soc!!; if (n.v[TRADE] > 0 && n.v[WAR] == 0) { from++; for ((i, k) in goods(p)) { g.works.put(i, k); sum.merge(i, k, Int::plus) }; if (n.v[MOOD] < 60 && (g.day % 2 == 0 || embassies)) n.v[MOOD]++ } else if (n.v[WAR] == 0 && n.v[ALLY] == 0 && g.day % 4 == 0) { val b = max(base(s), -10); n.v[MOOD] += Integer.signum(b - n.v[MOOD]) }
            // what a war does when you're not looking
            if (g.meanwhile.on) continue
            if (n.v[WAR] > 0 && g.realms.peril && g.difficulty > 0 && n.v[RAID] <= g.day && p.id == g.worlds.id && g.hasHome) { if (n.v[RAID] == g.day) g.say("Scouts: ${s.name} are on the move. They'll be at ${g.townName()} by dusk.") }
            else if (n.v[WAR] > 0 && g.realms.peril && g.difficulty > 0 && n.v[RAID] <= g.day) { n.v[RAID] = g.day + 5; val held = (0..2).filter { n.v[FORTS] and (1 shl it) != 0 }; val men = (if (n.level >= 0) 3 + n.pop / 4 else 0) + allies * 2 + (if (n.v[FLEET] > 0 && n.v[FLEET] + 8 > g.day) 6 else 0)
                if (held.isNotEmpty() && p.id != g.worlds.id) { if (r.nextInt(10 + men) < 4) { val k = held.random(r); n.v[FORTS] = n.v[FORTS] and (1 shl k).inv(); g.say("Word from ${p.name}: ${s.name} have taken back one of the forts.") } else { n.v[MIGHT] = max(20, n.v[MIGHT] - 6); g.say("Word from ${p.name}: ${s.name} came for the forts in the night, and went home without them.") } } } }
        var towns = 0; for (n in g.worlds.notes.values) if (n.id != 0L && n.id != g.worlds.id && n.level >= 1 && !Cosmos.isDeck(n.id) && g.colonies.at(n.id) == null) Cosmos.planet(g.homeSeed, n.id)?.let { p -> towns++; for ((i, k) in g.frontier.lodeOf(p.kind)) { val q = max(1, (k * n.level * 0.8f).toInt()); g.works.put(i, q); sum.merge(i, q, Int::plus) }; g.works.put(I.SILVER, 8 * n.level + n.pop); sum.merge(I.SILVER, 8 * n.level + n.pop, Int::plus) }; from += towns
        if (from > 0) g.say("Ships from ${if (from == 1) "another world" else "$from worlds"}: " + sum.entries.sortedByDescending { it.value }.take(5).joinToString(", ") { "+${it.value} ${I.name(it.key).lowercase()}" } + ", in the Yard.")
        // an ally with something to say
        if (from + allies > 0 && r.nextFloat() < 0.16f && letters.isEmpty() && !g.worlds.away) known().filter { it.second.v[MOOD] >= 30 }.randomOrNull(r)?.let { (p, n) -> val s = p.soc!!; val (i, k) = listOf(I.STARGLASS to 3, I.STAR_METAL to 3, I.STARFUEL to 5, I.AETHER to 2, I.GLIMMER to 6).random(r)
            letters += Dialog("A letter from ${p.name}", listOf("It's written on something that might be bark, and might be a very flat fish.\n\n\"All well here. ${s.custom} You'd have laughed.\"", "\"We've put up a statue of you. It's facing the wrong way, but the likeness is very good from behind.\"", "\"The children have asked whether your world is the one with the soup. We said yes. Please don't make liars of us.\"", "\"We had an argument, and settled it by asking what you'd have done. Nobody could agree on that either.\"").random(r) + "\n\nThere's a parcel with it: $k ${I.name(i).lowercase()}.\n\n(From ${s.name}, of ${p.name}.)", listOf("How kind" to { z: Game -> z.dialog = null; g.give(i, k); n.v[MOOD] = min(100, n.v[MOOD] + 2) }), 0xFF000000 or s.race.skin) }
    }
    fun step(dt: Float) {
        if (g.day != today) { val first = today < 0; today = g.day; if (!first) dawn() }
        if (g.space.active || !g.started) return
        val p = g.worlds.planet ?: return; if (p.kind == WorldKind.ORBIT || g.deep.active) return
        if (!g.dead && g.hp < g.maxHp && base(g.player.x, g.player.z)) { g.hp = min(g.maxHp.toFloat(), g.hp + dt * 2.5f); g.warmth = min(100f, g.warmth + dt * 3f) }
        room(dt); if (gateT > 0f && g.dialog == null) gateT -= dt; folkT -= dt; if (folkT <= 0f) { folkT = 0.5f; if (!g.voyage.landing && !g.voyage.lifting) crowd(p) }
        if (p.goal == Goal.WAR && g.worlds.here.v[ALLY] > 0 && !errands.over(p) && errands.on(p) && g.dialog == null && g.reading == null && g.player.onGround) errands.won(p)
        raid(p); errands.step(dt, p)
    }
    /** A line or two about a world you've been to: who's there, and what's left to do. */
    fun card(p: Planet): List<String> { val n = note(p) ?: return emptyList(); val out = ArrayList<String>(); val old = p.goal == Goal.STONES || n.v[STONES] == 1 || n.laid && !errands.on(p) && p.id == g.worlds.id
        out += if (old) (if (n.healed) "✓ Its Heart is awake, and knows you." else "Obelisks awake: ${Integer.bitCount(n.obelisks)} of 3.") else if (errands.over(p)) "✓ ${p.goal.title}: done." else "${p.goal.title}. ${errands.gist(p)}"
        p.soc?.let { s -> if (n.v[MET] > 0) out += "${cap(s.name)}: ${Society.ERAS[era(p)].lowercase()}, ${word(p)}." }; return out }
    /** What you can make out from up there. */
    fun below(p: Planet): String { val s = p.soc ?: return "No lights below"; val met = (note(p)?.v?.get(MET) ?: 0) > 0; return (when (era(p)) { 0 -> "A few fires below"; 1, 2 -> "Smoke below"; 3, 4 -> "Lights below"; else -> "Bright cities below" }) + ": " + (if (met) "${s.name}, ${word(p)}" else "the ${s.race.folk} live here" + (if (s.stance == Stance.HOSTILE) ", behind high walls" else "")) }
    fun brief(p: Planet): String { val n = note(p) ?: return ""; return if (p.goal == Goal.STONES || n.v[STONES] == 1) (if (n.healed) "✓ Its Heart is awake." else "Obelisks ${Integer.bitCount(n.obelisks)}/3.") else (if (errands.over(p)) "✓ " else "") + p.goal.title + "." }
    /** Where the people are, for the map. */
    fun places(p: Planet, out: ArrayList<Game.Place>) { val s = p.soc; val far = knows(Art.LONGEYE); val n = g.worlds.here
        if (s != null) for (st in p.sites) if (st.type == Planet.CITY) out += Game.Place(if (st.k == 0) "${s.city}, city of ${s.name}" + (if (n.v[WAR] > 0) " (at war with you)" else "") else "${s.city2}, the other city", "♜", st.x + 0.5f, st.z + 0.5f, if (n.v[WAR] > 0) 0xFFFF7A6A else 0xFF000000 or s.race.skin, Game.PlaceKind.CACHE)
            else if (st.type == Planet.HAMLET && (far || n.v[MET] > 0)) out += Game.Place("A village of the ${s.race.folk}", "⌂", st.x + 0.5f, st.z + 0.5f, 0xFF000000 or s.race.skin, Game.PlaceKind.CACHE)
            else if (st.type == Planet.FORT && (n.v[WAR] > 0 || p.forts and (1 shl st.k) != 0)) out += Game.Place(if (p.forts and (1 shl st.k) != 0) "Your fort" else "A fort of ${s.name}", "▣", st.x + 0.5f, st.z + 0.5f, if (p.forts and (1 shl st.k) != 0) 0xFF9AE8B0 else 0xFFFF7A6A, Game.PlaceKind.CATACOMB)
        errands.places(p, out) }
    /** Sleeping, mending: is this one of the forts you hold? */
    fun base(x: Float, z: Float): Boolean { val p = g.worlds.planet ?: return false; return p.sites.any { it.type == Planet.FORT && p.forts and (1 shl it.k) != 0 && g.dist2(it.x.toFloat(), it.z.toFloat(), x, z) < 14f * 14f } || g.buildings.any { it.plan == Plan.OUTPOST && it.done && g.dist2(it.cx, it.cz, x, z) < 14f * 14f } }

    /** The nearest base of yours on this world to somewhere: a fort you hold, or one you built. */
    fun refuge(x: Float, z: Float): FloatArray? { val p = g.worlds.planet ?: return null; val l = p.sites.filter { it.type == Planet.FORT && p.forts and (1 shl it.k) != 0 }.map { floatArrayOf(it.x + 3.5f, g.world.gen.height(it.x, it.z) + 1.1f, it.z + 3.5f) } + g.buildings.filter { it.plan == Plan.OUTPOST && it.done }.map { floatArrayOf(it.cx, it.y + 0.1f, it.cz) }; return l.minByOrNull { g.dist2(it[0], it[2], x, z) } }

    /** At war, and at home on their world: some evenings they come to you. */
    private fun raid(p: Planet) { val n = g.worlds.here; if (n.v[WAR] == 0 || n.v[RAID] > g.day || !g.realms.peril || g.difficulty == 0 || !g.hasHome || g.time < 0.68f || !g.atCamp() || g.underground || g.dead || g.aloft || g.dialog != null || g.reading != null || g.realms.field != null) return
        n.v[RAID] = g.day + 5; val s = p.soc ?: return; val a = r.nextFloat() * 6.283f; val nm = g.townName(); g.sound(Sfx.DRUMS); g.say("Drums. ${cap(s.name)} are at the gates of $nm!")
        g.realms.begin(Field("${cap(s.name)} at the gates of $nm", g.homeX + cos(a) * 26f, g.homeZ + sin(a) * 26f, s.color, 7 + era(p) + p.danger.coerceAtMost(6), max(3, support() / 2), level, false, null, makes(p)).also { it.race = s.race }.also { f -> f.done = { won -> if (won) { n.v[MIGHT] = max(20, n.v[MIGHT] - 10); g.bump("battles_won"); g.gainXp(50); g.give(I.SILVER, 70); g.say("$nm holds! They go home a good deal quieter than they came.") } else { g.realms.plunder(null); g.say("They took what they could carry from the stockpile, and went. Nobody was killed.") } } }) }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) { o.writeInt(1); val l = arts.toList(); o.writeInt(l.size); for (a in l) o.writeUTF(a.name); o.writeLong(want); val ns = g.worlds.notes.values.filter { it.laid || it.v.any { q -> q != 0 } }; o.writeInt(ns.size); for (n in ns) { o.writeLong(n.id); o.writeBoolean(n.laid); o.writeInt(n.v.size); for (q in n.v) o.writeInt(q); o.writeInt(n.keep.size); for (k in n.keep) for (i in 0..2) o.writeInt(k[i]) } }
    fun read(i: DataInputStream) { i.readInt(); arts.clear(); repeat(i.readInt()) { val a = i.readUTF(); Art.entries.firstOrNull { it.name == a }?.let { arts += it } }; want = i.readLong(); repeat(i.readInt()) { val id = i.readLong(); val laid = i.readBoolean(); val v = IntArray(i.readInt()) { i.readInt() }; val keep = List(i.readInt()) { intArrayOf(i.readInt(), i.readInt(), i.readInt()) }; g.worlds.notes[id]?.let { n -> n.laid = laid; n.keep = keep; for (k in 0 until min(v.size, n.v.size)) n.v[k] = v[k] } } }
}
