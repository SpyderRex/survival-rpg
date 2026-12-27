package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Stance
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * A town of yours on a world where somebody lives already. If they don't mind you, they come over the hill to see what you're
 * doing, and stay for supper; and after a while it's hard to say whose town it is.
 */
class Neighbors(private val g: Game) {
    companion object { const val TAG = -770077L }
    private val r get() = g.rnd
    private val letters = java.util.ArrayDeque<Dialog>(); fun news(): Dialog? = letters.poll()
    /** People who live on this world, and don't mind you being on it. */
    fun friendly(p: Planet?): Boolean = p?.soc != null && !g.peoples.shut(p) && g.peoples.mood(p) > -20
    /** With their help, everything goes up quicker. */
    val help: Float get() { val p = g.worlds.planet ?: return 1f; if (!friendly(p) || g.towns.stranger) return 1f; val m = g.peoples.mood(p); return if (m >= 60) 1.5f else if (m >= 30) 1.3f else if (m >= 5) 1.12f else 1f }
    /** How it stands between a town of yours and the people next door. */
    fun line(p: Planet): String? { val s = p.soc ?: return null; if (g.peoples.shut(p)) return "Neighbors: ${s.name}, who'd rather you weren't there."; val m = g.peoples.mood(p); return "Neighbors: ${s.name}. " + (if (m >= 60) "Nobody's sure any more where your town stops and theirs starts." else if (m >= 30) "They come over most evenings, and they've been helping with the roofs." else if (m >= 5) "They nod over the fence, and lend things." else "They're being polite about it.") }

    private var tick = 1f; private var last = -1
    fun step(dt: Float) {
        tick -= dt; if (tick > 0f) return; tick = 0.9f
        if (last < 0) last = g.day; val new = g.day > last; last = g.day
        val p = g.worlds.planet ?: return; if (g.space.active || g.deep.active || !g.started || !g.hasHome || Cosmos.isDeck(p.id) || g.voyage.landing || g.voyage.lifting) return
        if (!friendly(p) || g.raiding) { return }
        if (new) dawn(p); if (g.atCamp() && !g.underground) { visit(p); first(p) }
    }
    fun pass() { last = g.day; val p = g.worlds.planet ?: return; if (g.hasHome && !Cosmos.isDeck(p.id) && friendly(p)) dawn(p) }
    private fun visitors() = g.mobs.filter { it.quarry == TAG && !it.dead }
    /** They wander over during the day, and home again at dusk. */
    private fun visit(p: Planet) {
        val s = p.soc!!; val l = visitors(); if (g.isNight || g.weatherAmt > 0.7f) { for (m in l) if (m.distTo(g.player) > 14f && r.nextFloat() < 0.2f) { m.dead = true; m.deathT = 0.79f }; return }
        val lv = max(0, Settlement.level(g)); val fair = market(p); val want = min(9, 2 + lv + (if (g.peoples.mood(p) >= 30) 1 else 0) + (if (fair) 3 else 0)); if (l.size >= want || r.nextFloat() > 0.35f) return
        // somebody who isn't here already, and hasn't the same name as anybody who lives here
        val n = (0..7).firstNotNullOfOrNull { k -> g.worlds.native(s.race, Random(p.seed + 5000 + (g.day * 7 + l.size * 13 + k * 17) % 60)).takeIf { q -> l.none { it.npc?.name == q.name } && g.npcs.none { it.name == q.name } } } ?: return
        val rad = min(34f, max(12f, g.townRadius() * 0.45f)); val a = r.nextFloat() * 6.283f; val x = g.homeX + 0.5f + cos(a) * rad; val z = g.homeZ + 0.5f + sin(a) * rad; val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (!g.world.ready(bx, bz) || !Sense.ground(g.world, x, z) || g.dist2(x, z, g.player.x, g.player.z) < 64f) return
        val m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(bx, bz) + 1f, z); m.npc = n; m.quarry = TAG; m.coat = s.color; val b = r.nextFloat() * 6.283f; val d = 4f + r.nextFloat() * rad * 0.7f; m.homeX = g.homeX + 0.5f + cos(b) * d; m.homeZ = g.homeZ + 0.5f + sin(b) * d; if (!m.free(g.world, m.x, m.y, m.z)) return; g.mobs.add(m)
        if (r.nextFloat() < 0.25f) g.townlife.say(m, listOf("Oh! You've built another one.", "What does this bit do?", "It smells of bread. Why does it smell of bread?", "We could see your lamps from ours.", "Is it always this flat, a table?", "I've brought the ladder back.", "We told them you'd be nice.").random(r))
    }
    /** Every fifth day they bring something to sell. */
    fun market(p: Planet) = g.peoples.mood(p) >= 5 && (g.day + (p.id and 3).toInt()) % 5 == 0
    private fun first(p: Planet) {
        if (g.stat("nb_${p.id}") > 0 || g.dialog != null || g.reading != null || g.isNight || !g.player.onGround || g.aloft || visitors().none { it.distTo(g.player) < 16f }) return; g.stats["nb_${p.id}"] = 1; val s = p.soc!!; val nm = g.peoples.cap(s.name)
        fun a(t: String, f: () -> Unit) = t to { z: Game -> z.dialog = null; f() }
        g.sound(Sfx.CHIME)
        g.dialog = Dialog("The people next door", "They've come over the hill, five or six of them, and stopped where the garden's going to be. They're of the ${s.race.folk}. This is their world, and they'd like to see what you've done to it.\n\nNobody says anything. One of them is looking at your chimney, with their head on one side.\n\n\"${if (s.stance == Stance.SHY) "We don't want to be a bother." else if (s.stance == Stance.PROUD) "We were here first. We thought somebody should mention it." else "We heard hammering. We like hammering."}\"", listOf(
            a("Put the kettle on, and find some more chairs") { g.peoples.feel(p, 10); g.gainXp(20); g.bump("kindness"); g.say("They stayed till the lamps were lit, and washed up. $nm think well of you.") },
            a("Ask how they build here") { g.peoples.feel(p, 6); g.gainXp(30); for ((i, n) in g.towns.style.gives) g.stockpile.add(i, n * 6); g.say("They showed everybody, twice, and left what they'd used to do it: ${g.towns.style.gives.joinToString(", ") { "${it.second * 6} ${I.name(it.first)}" }}. It's in the stockpile.") },
            a("Show them round") { g.peoples.feel(p, 8); g.gainXp(20); g.say("They liked the well best. They've asked if they can come back and look at it again.") }), 0xFF000000 or s.color)
        g.tip("neighbors", "You share this world with ${s.name}. While you're on good terms they'll visit, lend a hand with the building, bring things to market every fifth day, and some of them will move in. Be kind to them, and it all goes quicker.")
    }
    private fun dawn(p: Planet) {
        val s = p.soc!!; val m = g.peoples.mood(p)
        if (market(p)) { val l = listOf(Tales.asks[s.race]!!, listOf(I.POD_FRUIT to 8, I.BREAD to 6)).flatten().shuffled(r).take(2) + g.frontier.lodeOf(p.kind).take(1).map { it.first to it.second * (2 + g.peoples.era(p) / 2) }; for ((i, n) in l) g.stockpile.add(i, n); g.stockpile.add(I.SILVER, 15 + g.pop() * 2); g.peoples.feel(p, 2); g.say("It's market day in ${g.townName()}: half of ${s.city} has walked over. ${l.joinToString(", ") { "${it.second} ${I.name(it.first)}" }} and ${15 + g.pop() * 2} silver, to the stockpile."); g.bump("neighbor_markets") }
        else if (m >= 5 && r.nextFloat() < 0.4f) { val (i, n) = (Tales.asks[s.race]!!).random(r); g.stockpile.add(i, n); g.peoples.feel(p, 1); g.say(listOf("Somebody's left $n ${I.name(i)} by the gate in the night. There's no note. There never is.", "$n ${I.name(i)}, on the step, from next door. They say they had too much.", "The neighbors have brought back your ladder, and $n ${I.name(i)} with it.").random(r)) }
        if (letters.isEmpty() && m >= 10 && g.day >= g.stat("nb_quiet") && r.nextFloat() < 0.22f) { g.stats["nb_quiet"] = g.day + 4; ask(p) }
    }
    private fun ask(p: Planet) {
        val s = p.soc!!; val nm = g.peoples.cap(s.name); fun a(t: String, f: () -> Unit) = t to { z: Game -> z.dialog = null; f() }
        val col = 0xFF000000 or s.color; val town = g.townName(); val k = (g.stat("nb_ask") % 5).also { g.stats["nb_ask"] = g.stat("nb_ask") + 1 }
        letters += when (k) {
            0 -> Dialog("A question from next door", "\"It's about the stream,\" says somebody from ${s.city}, turning a hat round and round. \"You've been drinking out of our end of it. We don't mind! It's only that the ducks have noticed.\"", listOf(a("We'll dig a well of our own") { g.peoples.feel(p, 8); g.say("The ducks have sent a duckling.") }, a("Couldn't we share it?") { g.peoples.feel(p, if (r.nextFloat() < 0.7f) 10 else -3); g.say("There's a committee now. It meets by the stream, with sandwiches.") }, a("Ducks will be ducks") { g.peoples.feel(p, -4) }), col)
            1 -> Dialog("A wedding, of a sort", "One of yours and one of theirs have been walking up and down the same bit of wall for a month, and it isn't a long wall.\n\n\"We don't know how you do it here,\" they say, both at once. \"We don't know how they do it there, either. Could we do both?\"", listOf(a("Both. On the same day") { g.peoples.feel(p, 14); g.gainXp(40); g.sound(Sfx.CHEER); g.npcs.add(g.worlds.native(s.race, r).also { it.recruited = true; it.hutBuilt = true; it.wantN = 0 }); g.kin.tell("There was a wedding in $town that took all day, because it was two weddings."); g.say("It took all day. Everybody cried twice. There's one more living in $town.") }, a("Ask their families first") { g.peoples.feel(p, 5); g.say("The families said: finally.") }), col)
            2 -> { val (i, n) = Tales.asks[s.race]!!.random(r); Dialog("Something they've run out of", "\"We'd never ask,\" says somebody from ${s.city}. \"We're not asking. We're only saying that there isn't any ${I.name(i).lowercase()} left at ours, and it's the festival on Thursday, and isn't it a nice day.\"", listOf((if (g.frontier.can(listOf(i to n))) "" else "✗ ") + "Here, take ours: $n ${I.name(i)} (${min(n, g.frontier.have(i))})" to { z: Game -> if (z.frontier.pay(listOf(i to n))) { z.dialog = null; z.peoples.feel(p, 14); z.gainXp(25); z.bump("kindness"); z.say("They've named a dance after you. It's mostly falling over.") } else z.say("There isn't enough of it here.") }, a("We're short ourselves") { g.peoples.feel(p, -1); g.say("\"We never asked,\" they say, and mean it kindly.") }), col) }
            3 -> Dialog("The children", "There's a hole in the fence. It's exactly the size of a child, and yours have been going out of it, and theirs have been coming in, and nobody can say for certain any more which ones are whose at bedtime.", listOf(a("Make the hole bigger") { g.peoples.feel(p, 12); g.gainXp(25); g.say("It's a gate now. It's got a bell on it, and it never stops ringing.") }, a("Count them, morning and night") { g.peoples.feel(p, 3); g.say("There's always one too many. Nobody's complained.") }), col)
            else -> Dialog("An offer", "\"We've been watching you do that wall,\" says a very old person from ${s.city}. \"I've been watching for three days. I can't stand it any more. Give me the hammer.\"", listOf(a("Hand over the hammer") { g.peoples.feel(p, 8); g.stats["folk_work"] = g.stat("folk_work") + 1600; g.say("It's the best wall in $town. The whole town's work is days further on.") }, a("We're managing, thank you") { g.peoples.feel(p, -2); g.say("They've gone to sit on the hill, where they can still see it.") }), col)
        }
    }
    fun write(o: DataOutputStream) { o.writeInt(1); o.writeInt(last) }
    fun read(i: DataInputStream) { i.readInt(); last = i.readInt() }
}
