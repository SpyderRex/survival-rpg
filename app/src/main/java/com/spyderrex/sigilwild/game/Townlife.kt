package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Something somebody's saying, over their head for as long as it takes to read. */
class Speech(val who: Mob, val text: String, val life: Float) { @Volatile var t = 0f; val a get() = min(1f, t / 0.2f) * ((life - t) / 0.5f).coerceIn(0f, 1f) }

/** What people do when nobody's asked them to do anything: talk over a fence, say good morning, and sit round the fire at the end of the day. */
class Townlife(private val g: Game) {
    companion object {
        private val chats = listOf(
            listOf("Have you seen my hammer?", "You're holding it.", "So I am."), listOf("It's going to rain.", "You always say that.", "And one day I'll be right."), listOf("Is that goat yours?", "I thought it was yours.", "Then whose goat is it?"),
            listOf("I had that dream again.", "The one with the stairs?", "There were more of them."), listOf("What do you put in that soup?", "Everything.", "That explains it."), listOf("I'm learning the fiddle.", "We know.", "Is it that obvious?"),
            listOf("My roof leaks.", "When it rains?", "That's when I notice."), listOf("Did you hear about the well?", "What about it?", "It's deep."), listOf("You owe me a loaf.", "I gave you a loaf.", "That was my loaf."),
            listOf("I'm going to paint the door.", "What color?", "Door color."), listOf("Nice evening.", "It's morning.", "I've had a long night."), listOf("You've got something on your face.", "Where?", "All over. It's your face."),
            listOf("I counted the stairs today.", "How many?", "It depends which way you're going."), listOf("Do you ever think about the sea?", "Only when I'm in it.", "Fair."), listOf("Somebody's moved my fence.", "By how much?", "About a fence."))
        private val skyChats = listOf(listOf("They say there's a town on another world now.", "What do they eat?", "Other things."), listOf("My cousin's gone to live in the sky.", "Is it nice?", "Drafty, she says."), listOf("Which star is it they've gone to?", "That one.", "That's a lamp."))
        private val stories = listOf(
            listOf("My grandmother met a Hollow once.", "It asked her the way.", "She told it.", "It said thank you.", "That's the story. People always want more."),
            listOf("There was a man who built a house with no doors.", "He said doors only let things in.", "He'd built it from the outside.", "He's living with his sister now."),
            listOf("The stars are holes in a blanket.", "Somebody's left the lamp on, on the other side.", "That's what my father said.", "He'd say anything to get us to sleep."),
            listOf("I was struck by lightning, once.", "What was it like?", "Quick."),
            listOf("The Loom wove the first cat by mistake.", "It had wool left over.", "And it was in a mood."),
            listOf("I knew a fisherman who caught the same fish for thirty years.", "He'd put it back. It'd come back.", "He never did find out which of them was fishing."),
            listOf("When I was small, I buried a coin under a tree.", "I went back last year.", "There was a bigger tree.", "I still think about that."))
    }
    val speech = CopyOnWriteArrayList<Speech>()
    fun say(m: Mob, text: String, life: Float = 1.6f + text.length * 0.055f) { for (s in speech) if (s.who === m) speech.remove(s); speech.add(Speech(m, text, life)); while (speech.size > 6) speech.removeAt(0) }

    // ------------------------------------------------------------------ sitting down
    /** You're sitting on the ground, or a log, or somebody's coat. */
    @Volatile var sitting = false; private set
    private var sat = 0f
    fun sit() { if (!g.player.onGround || g.riders.way != Riders.Way.FOOT || g.underground && g.raiding) return; g.cancelAct(); g.dialog = null; sitting = true; sat = 0f; g.player.vx = 0f; g.player.vz = 0f; hearth()?.let { h -> if (g.dist2(h[0], h[2], g.player.x, g.player.z) < 49f) g.player.yaw = atan2(h[2] - g.player.z, h[0] - g.player.x) }; g.say("You sit down. Move, and you're up again.") }
    private fun hearth(): FloatArray? = if (g.hasHome) floatArrayOf(g.homeX + 0.5f, g.homeY.toFloat(), g.homeZ + 0.5f) else null

    private var tick = 0f; private var greetT = 4f; private var chatT = 9f; private val said = HashMap<String, Int>()
    /** A conversation going on somewhere near you: who, which line, and how long till the next. */
    private var a: Mob? = null; private var b: Mob? = null; private var lines: List<String> = emptyList(); private var at = 0; private var lineT = 0f; private var walkT = 0f
    private var teller: List<Mob> = emptyList(); private var tale: List<String> = emptyList(); private var taleAt = 0; private var taleT = 10f; private var taleBy: Mob? = null
    fun step(dt: Float) {
        for (s in speech) { s.t += dt; if (s.t > s.life || s.who.dead) speech.remove(s) }
        if (sitting) { sat += dt; val p = g.player; val i = g.input; if (i.moveX * i.moveX + i.moveY * i.moveY > 0.05f || i.jump || i.attack || p.inWater || !p.onGround && sat > 0.5f || g.dead || g.raiding || g.riders.way != Riders.Way.FOOT || g.actKind != Game.Act.NONE) sitting = false
            else { p.vx = 0f; p.vz = 0f; g.hp = min(g.maxHp.toFloat(), g.hp + dt * 1.2f); g.warmth = min(100f, g.warmth + dt * (if (g.atCamp()) 3f else 0.6f)) } }
        tick -= dt; if (tick > 0f) return; tick = 0.4f
        if (g.dead || g.raiding || g.underground || g.space.active || g.deep.active || !g.started) { quiet(); return }
        fire(); if (g.dialog != null) return; story(); talk(); greet()
    }
    private fun quiet() { a = null; b = null; for (m in g.mobs) if (m.rest != 0) m.rest = 0 }

    // ------------------------------------------------------------------ the end of the day
    /** From when the light goes gold until well after dark. */
    val evening get() = g.time in 0.445f..0.61f && g.weatherAmt < 0.35f
    private fun fire() {
        val h = hearth(); val on = h != null && evening && !g.aloft && g.dist2(h[0], h[2], g.player.x, g.player.z) < 60f * 60f
        val seats = ArrayList<Mob>()
        for (m in g.mobs) { val n = m.npc ?: continue; if (m.dead || m.type != MobType.SURVIVOR) continue
            if (n.wait && n.following) { val there = !m.hasGoal && m.perch == 0 && abs(m.vx) + abs(m.vz) < 0.2f; if (there && m.rest == 0) { m.rest = 2; m.restYaw = atan2(g.player.z - m.z, g.player.x - m.x) } else if (!there) m.rest = 0; continue }
            // whoever's with you sits when you sit
            if (n.following) { if (sitting && sat > 0.6f && m.perch == 0 && m.distTo(g.player) < 6f) { if (m.rest == 0) { m.rest = 2; m.restYaw = if (h != null && g.dist2(h[0], h[2], m.x, m.z) < 49f) atan2(h[2] - m.z, h[0] - m.x) else g.player.yaw } } else m.rest = 0; continue }
            if (!n.recruited || n.home != 0L || n.town != 0L) continue
            val goes = on && n.trade != Trade.GUARD && Math.floorMod(n.look / 3 + g.day * 7, 5) < 2 && seats.size < 8
            if (goes) seats += m else if (m.rest != 0) { m.rest = 0; m.hasGoal = false } }
        if (h == null) return; teller = seats
        for ((i, m) in seats.withIndex()) {
            val q = (i * 0.785f) + 0.4f; val r = 2.75f; val x = h[0] + cos(q) * r; val z = h[2] + sin(q) * r; val bx = floor(x).toInt(); val bz = floor(z).toInt()
            if (!g.world.ready(bx, bz)) continue; val top = g.world.surfaceY(bx, bz); if (abs(top + 1 - g.homeY) > 1 || !Sense.ground(g.world, x, z)) { m.rest = 0; continue }
            val d = g.dist2(m.x, m.z, x, z); m.busy = 2f
            if (d < 0.5f) { m.hasGoal = false; m.rest = 2; m.restYaw = atan2(h[2] - m.z, h[0] - m.x) } else if (m.noWay > 3f || d > 26f * 26f && m.distTo(g.player) > 22f) { m.x = x; m.z = z; m.y = top + 1.02f; m.settle() } else { m.rest = 0; m.goalX = x; m.goalZ = z; m.goalR = 0.4f; m.hasGoal = true }
        }
    }
    private fun story() {
        val l = teller.filter { it.rest == 2 && !it.dead }; if (l.size < 2 || l[0].distTo(g.player) > 14f) { taleT = max(taleT, 3f); return }
        taleT -= 0.4f; if (taleT > 0f) return
        if (tale.isEmpty()) { tale = stories[Math.floorMod(g.day * 3 + g.rnd.nextInt(3), stories.size)]; taleAt = 0; taleBy = l.random(g.rnd); if (sitting) g.bump("stories") }
        val by = taleBy?.takeIf { it in l } ?: run { tale = emptyList(); taleT = 8f; return }
        // now and then somebody else puts in a word
        val m = if (tale[taleAt].endsWith("?") && l.size > 1) l.filter { it !== by }.random(g.rnd) else by
        say(m, tale[taleAt]); taleT = 2.2f + tale[taleAt].length * 0.055f; taleAt++
        if (taleAt >= tale.size) { tale = emptyList(); taleT = 14f + g.rnd.nextFloat() * 12f }
    }

    // ------------------------------------------------------------------ over the fence
    private fun free(m: Mob) = !m.dead && m.type == MobType.SURVIVOR && m.npc?.let { it.recruited && !it.following && it.home == 0L && it.town == 0L && !it.small && !g.love.isDear(it) } == true && m.perch == 0 && m.attend <= 0f && m.rest == 0 && !m.inWater
    private fun talk() {
        val x = a; val y = b
        if (x != null && y != null) {
            if (x.dead || y.dead || x.distTo(g.player) > 26f || x.attend > 0f || y.attend > 0f) { x.rest = 0; y.rest = 0; a = null; b = null; return }
            x.busy = 1.5f; y.busy = 1.5f; val d = g.dist2(x.x, x.z, y.x, y.z)
            if (d > 3.2f && at == 0) { walkT += 0.4f; if (walkT > 7f) { a = null; b = null; return }; x.goalX = y.x; x.goalZ = y.z; x.goalR = 1.4f; x.hasGoal = true; y.hasGoal = false; y.rest = 1; y.restYaw = atan2(x.z - y.z, x.x - y.x); return }
            x.hasGoal = false; y.hasGoal = false; x.rest = 1; y.rest = 1; x.restYaw = atan2(y.z - x.z, y.x - x.x); y.restYaw = atan2(x.z - y.z, x.x - y.x)
            lineT -= 0.4f; if (lineT > 0f) return
            if (at >= lines.size) { x.rest = 0; y.rest = 0; a = null; b = null; chatT = 16f + g.rnd.nextFloat() * 26f; return }
            say(if (at % 2 == 0) x else y, lines[at]); lineT = 1.5f + lines[at].length * 0.055f; at++; return
        }
        chatT -= 0.4f; if (chatT > 0f || g.isNight || !g.atCamp() || g.weatherAmt > 0.6f) return; chatT = 4f
        val l = g.mobs.filter { free(it) && it.distTo(g.player) in 3f..17f }; if (l.size < 2) return; val p = l.random(g.rnd); val q = l.filter { it !== p && g.dist2(it.x, it.z, p.x, p.z) < 81f }.minByOrNull { g.dist2(it.x, it.z, p.x, p.z) } ?: return
        a = p; b = q; at = 0; lineT = 0.4f; walkT = 0f; val sky = g.colonies.list.isNotEmpty() && g.rnd.nextInt(4) == 0; lines = if (sky) skyChats.random(g.rnd) else chats.random(g.rnd)
    }

    // ------------------------------------------------------------------ good morning
    private fun greet() {
        greetT -= 0.4f; if (greetT > 0f || g.actKind != Game.Act.NONE && g.actKind != Game.Act.WALK) return
        val m = g.mobs.filter { it !== a && it !== b && !it.dead && it.type == MobType.SURVIVOR && it.npc?.let { n -> n.recruited && !n.following && n.town == 0L && !n.small && said[n.name] != g.day } == true && it.distTo(g.player) < 4.8f && it.perch == 0 }.minByOrNull { it.distTo(g.player) } ?: return
        val n = m.npc!!; said[n.name] = g.day; greetT = 7f + g.rnd.nextFloat() * 6f; if (m.rest == 0) m.attend = max(m.attend, 1.6f); say(m, hello(n))
    }
    private fun hello(n: Npc): String {
        val r = g.rnd; val l = ArrayList<String>(); val dear = g.love.dear
        if (g.love.isDear(n)) return listOf("There you are.", "I was just thinking about you.", "Come here a minute. No reason.", "You've got a leaf in your hair. Leave it.", "Were you going to walk past?").random(r)
        if (n.cave > 0) return listOf("", listOf("Mmm-mm!", "It's so TALL out here.", "I hummed at a cow. It hummed back!", "Is that the sun again? It's very keen.", "I've got my hat. I'm being brave.").random(r), listOf("…Hello.", "The sky… is still there. Good.", "I sat down… and there was a… bird.", "You are all… so quick.").random(r), listOf("Heard you! Heard you two streets ago!", "That dog's lying to you, by the way.", "Somebody's stomach is rumbling. It's yours.", "I love it here. It never shuts up.").random(r))[n.cave]
        if (n.race != null) return listOf("Warm stones to you.", "You smell of weather today.", "I'm getting used to the one moon. Slowly.", "We don't have these at home. Mornings.").random(r)
        l += if (g.time < 0.14f || g.time > 0.97f) listOf("Morning.", "Morning! Kettle's on.", "You're up early.") else if (g.isNight) listOf("All's quiet.", "Can't sleep either?") else if (g.time > 0.4f) listOf("Long day.", "Come and sit by the fire, later.", "Nearly supper.") else listOf("Good to see you.", "Mind the paint.", "It's holding up. Mostly.", "Busy? You look busy.")
        if (g.weatherAmt > 0.4f && !g.worlds.away) l += if (g.rain.snow) listOf("My nose has gone.", "It's settling!") else listOf("Lovely weather, if you're a duck.", "Good for the beans, this.")
        l += when (n.trade) { Trade.FORAGER -> "Found a mushroom the size of a hat."; Trade.HUNTER -> "Something's been at the fence. We've had words."; Trade.SMITH -> "Bring me that blade some time. It's crying."; Trade.COOK -> "It's stew tonight. It's always stew."; Trade.GUARD -> "Nothing on the north side."; Trade.MYSTIC -> "The thread's humming. It's a good hum."; Trade.MASON -> "Found a better stone. Don't tell the old one." }
        if (n.mate != null) l += "${n.mate!!.first} says hello."; if (dear != null && g.party.none { g.love.isDear(it) }) l += "${dear.first} was asking where you'd got to."
        g.colonies.list.filter { it.due == 0 }.randomOrNull(r)?.let { l += "There's a letter from ${it.name} up in the hall." }; if (g.colonies.aboard.isNotEmpty()) l += "I nearly put my hand up, you know."
        val lv = Settlement.level(g); if (lv >= 5) l += "I got lost on my own street."; if (lv in 1..2) l += "It's starting to look like somewhere."; if (g.army.squad().isNotEmpty()) l += "They look very smart, your lot."
        return l.random(r)
    }
}
