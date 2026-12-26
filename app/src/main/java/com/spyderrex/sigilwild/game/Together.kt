package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.WorldKind
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList

/** Somewhere you've been with somebody you love: when, who with, and what it was. */
class Memory(val day: Int, val who: String, val key: String, val title: String)

/** The first time you do a thing with somebody you love is worth stopping for. Each of these happens once, wherever and whenever it does. */
class Together(private val g: Game) {
    val memories = CopyOnWriteArrayList<Memory>()
    fun with(name: String) = memories.filter { it.who == name }
    private fun once(n: Npc, key: String, title: String): Boolean { if (memories.any { it.key == key && it.who == n.name }) return false; memories.add(Memory(g.day, n.name, key, title)); g.saveRequested = true; return true }

    private val first = listOf(      // by what sort of person it is: see Love.hearts
        "{n} has both hands on the glass.\n\n\"They don't twinkle,\" {he} says, after a long time. \"Up here. They just stay on.\" And then, very quietly, not to you: \"Hello. Hello. Hello.\"\n\n{He}'s going round them one at a time.",
        "{n} looks for the town, and then for the country the town's in, and then gives up and looks at all of it.\n\n\"It's green,\" {he} says. \"Even from here. You can see that it's green.\"\n\n{He} sounds proud of it. Well, some of it's {his}.",
        "{n} has brought the map. {He} unrolls it, looks at it, looks out of the window, and turns it over to the side with nothing on it.\n\n\"Have you got a pencil?\" says {n}.",
        "{n} lasts nearly a minute at the window, and then you find {him} with a panel off.\n\n\"I only wanted to see,\" {he} says. \"It's one heart and a lot of thread. That's all that's holding us up. One heart, and a lot of thread.\"\n\n{He} puts the panel back, gently. \"I'm all right with that, actually.\"",
        "{n} opens {his} mouth, and shuts it again, and takes out a notebook, and writes for a while, and crosses it all out.\n\n\"What did you put?\"\n\n{He} shows you. There's one line left. It says: You should have been here. And under it, smaller: I was.",
        "{n} was very brave about the lift-off, and is now very busy with a saucepan.\n\n\"It won't stay in,\" {he} says.\n\nA ball of soup goes slowly past your ear. You both watch it.\n\n\"Well,\" says {n}, and goes to find two spoons.")
    private val worlds = mapOf(
        WorldKind.DUST to "You jump, because you can't not. Then {n} jumps. It takes {him} a very long time to come down, and {he} spends it laughing, which you can't hear, but you can see.\n\nAfterward there are two sets of footprints, and a place where they get mixed up.",
        WorldKind.EMBER to "\"It's like standing in front of the oven,\" says {n}, \"if the oven went all the way round.\"\n\nA river of fire goes by, minding its own business. {n} toasts a bit of bread at it, on a long stick, and gives you the half that isn't black.",
        WorldKind.CRYSTAL to "The wind gets up, and the whole forest starts to ring. {n} holds up one hand, the way you'd stop somebody talking.\n\nIt goes on for a long time. When it's over {he} still has {his} hand up, and then {he} notices, and puts it in yours.",
        WorldKind.FUNGAL to "A spore the size of a hat comes down, very slowly, and lands on {n}'s head, and stays there.\n\n\"How do I look?\"\n\nYou tell {him}. {He} wears it for the rest of the day.",
        WorldKind.ICE to "It's so cold that your breath falls down. {n} gets inside your coat with you, though it was never made for two, and from in there you both listen to the thing under the ice, singing.\n\n\"Do you think it knows we're here?\"\n\nIt stops. It starts again. It's a different song.",
        WorldKind.OCEAN to "There's no far side to it. {n} stands in up to the knees, looking out, holding {his} boots.\n\n\"I keep waiting to see something over there,\" {he} says. \"I think there's just more here.\"",
        WorldKind.ISLES to "You sit on the edge with your legs over. There's nothing under them but weather.\n\n\"Don't let go,\" says {n}.\n\n\"I'm not.\"\n\n\"I know. I just like saying it.\"",
        WorldKind.CLOCKWORK to "Somewhere under your feet, something enormous goes tick. A while later it goes tock. {n} has been counting on {his} fingers.\n\n\"Eleven seconds,\" {he} says. \"That's a long time, between a tick and a tock.\"\n\n{He} kisses you, and there's a good deal of it left over.",
        WorldKind.AXIOM to "Everything here is a cube, or a sphere, or a cone. {n} picks up a small cone, looks at it from every side, and puts it back exactly where it was.\n\n\"It's a nice place,\" {he} whispers. \"I feel as if I ought to have wiped my feet.\"\n\nYou look. {He} has wiped {his} feet.",
        WorldKind.WATCHER to "The trees all turn to look at you. Then, one by one, they look at {n}. Then they look at the two of you, standing there holding hands, and a sort of rustle goes over the hill.\n\n\"I think they approve,\" says {n}, without moving {his} lips.",
        WorldKind.ORBIT to "There's a window at the end of the street, and a bench in front of it, and you've never seen a bench more obviously meant for two people.\n\nThe world goes by underneath. It takes about an hour and a half. Neither of you suggests leaving.")

    private fun scene(n: Npc, title: String, text: String, warmth: Int) {
        val she = g.love.she(n); g.love.warm(n, warmth); g.sound(Sfx.HEARTS)
        g.dialog = Dialog(title, g.love.say(text, n.first, she), listOf("♥" to { q: Game -> q.dialog = null }), 0xFFFFA8B8)
    }
    /** Up among the stars for the first time. True if there was something to say about it. */
    fun space(n: Npc): Boolean { if (!once(n, "space", "Up between the worlds")) return false; scene(n, "You and ${n.first}", first[Math.floorMod(n.look / 13, first.size)], 10); return true }

    /** Whoever you're with, if there's something between you, or on the way to being. */
    fun who(): Npc? = g.riders.party().firstOrNull { n -> !n.wait && !n.small && (g.love.isDear(n) || g.love.dear == null && g.love.may(n) && (g.love.bond(n)?.let { it.stage >= Love.FRIEND || it.hearts >= 8 } == true)) }
    private var tick = 0f; private var there = 0f; private var where = ""
    fun step(dt: Float) {
        tick -= dt; if (tick > 0f) return; tick = 0.5f
        val n = who() ?: return; val sweet = g.love.isDear(n)
        if (g.dialog != null || g.reading != null || g.dead || g.raiding || g.realms.field != null || !g.started) { there = 0f; return }
        val m = g.mobs.firstOrNull { it.npc === n && !it.dead } ?: return; val p = g.player; val w = g.riders.way
        if (w == Riders.Way.FOOT && (m.distTo(p) > 9f || !p.onGround) || g.mobs.any { it.type.hostile && it.aggro && !it.dead && it.distTo(p) < 24f }) { there = 0f; return }
        val pl = g.worlds.planet
        val now = when {
            w == Riders.Way.AIRSHIP && g.sky.y > 58f -> "air"
            w == Riders.Way.SHIP && g.sea.deepHere > 12 -> "sea"
            w == Riders.Way.SUB && g.sea.layer > 0 -> "dive"
            w == Riders.Way.WHALE -> "whale"
            w == Riders.Way.FOOT && pl != null && pl.soc != null && pl.sites.any { it.type == com.spyderrex.sigilwild.engine.Planet.CITY && g.dist2(it.x + 0.5f, it.z + 0.5f, p.x, p.z) < (it.r + 4f) * (it.r + 4f) } && !g.peoples.shut(pl) -> "folk"
            w == Riders.Way.FOOT && pl != null && g.hasHome && g.atCamp() && g.pop() >= 4 && g.buildings.count { it.done } >= 3 && memories.none { it.key == "colony" && it.who == n.name } && memories.any { it.key == "w_${pl.kind.name}" && it.who == n.name } -> "colony"
            w == Riders.Way.FOOT && pl != null && !g.underground -> "w_${pl.kind.name}"
            else -> "" }
        if (now != where) { where = now; there = 0f }; if (now.isEmpty()) return; there += 0.5f; if (there < 4f) return
        val h = Math.floorMod(n.look / 13, 6)
        when (now) {
            "air" -> if (once(n, now, "Over the rooftops, by airship")) scene(n, "You and ${n.first}", "{n} has found the street, and then the house, and then the washing line.\n\n\"That's my washing,\" {he} says. \"I've been looking at that washing all week, and it never once looked like that.\"", 8)
            "sea" -> if (once(n, now, "Out of sight of land")) scene(n, "You and ${n.first}", "The land goes down behind you, like somebody sitting down. {n} watches till the last of it has gone.\n\n\"That's everyone we know,\" {he} says. \"Behind that line.\" {He} takes a good deep breath. \"It's roomy, isn't it?\"", 8)
            "dive" -> if (once(n, now, "Under the sea")) scene(n, "You and ${n.first}", "The light goes green, and then blue, and then it just goes. You turn the lamp on, and there's a face at the window: flat, whiskered, and deeply offended.\n\n\"Sorry,\" says {n}, to the fish.\n\n{He} says sorry to four more of them before you're anywhere near the bottom.", 8)
            "whale" -> if (once(n, now, "On a whale")) scene(n, "You and ${n.first}", "\"We're on a whale,\" says {n}.\n\n\"Yes.\"\n\n\"No, but we're on a whale.\"\n\nThere isn't really anything to add to that. {n} lies down flat, with {his} ear against it, and stays there a long time, listening to it think.", 10)
            "colony" -> if (once(n, now, "${g.townName()}, your town on ${pl!!.name}")) scene(n, "You and ${n.first}", "There's a bench outside the first house, and somebody very small is sitting on it who has never lived anywhere else.\n\n\"Are you from the old place?\" they ask {n}.\n\n\"I suppose I am,\" says {n}, and looks round at you, and you can see {him} trying it on, the idea that the two of you are from somewhere. \"It's a good old place.\"\n\n\"Is it true it's green?\"\n\n{He} sits down on the bench. This is going to take a while.", 12)
            "folk" -> { val e = g.worlds.planet!!; if (once(n, now, "The city on ${e.name}")) scene(n, "You and ${n.first}", "Somebody who isn't remotely a person, and is very obviously a person, gives {n} a cup of something. {n} gives them half a sandwich. Everybody looks at what they've got.\n\n\"Cheers,\" says {n}." + (if (h == 0) "\n\nAnd then, a good while later, on a wall, looking up at the wrong stars: \"I used to lie on the roof and look at this one. This exact one. I'd think, there's somebody up there, and they're looking back.\" {He} wipes {his} face on {his} sleeve. \"There was. There was all along.\"\n\n(This was {n}'s dream.)" else ""), if (h == 0) 24 else 10) }
            else -> { val e = pl!!; val t0 = worlds[e.kind] ?: return; val t = if (sweet) t0 else t0.replace("{He} kisses you, and there's a good deal of it left over.", "{He} looks at you for the whole of the next one.").replace("standing there holding hands", "standing there, not quite holding hands").replace("and puts it in yours", "and doesn't seem to know where to put it. You've got a hand. You offer it").replace("{n} gets inside your coat with you, though it was never made for two, and from in there you both listen", "You hold your coat open on one side, and after a moment {n} gets in under it, and you both listen"); if (once(n, now, "${e.name}, ${g.towns.article(e.kind.title.lowercase())}")) {
                val far = memories.count { it.who == n.name && it.key.startsWith("w_") } == 5 && h == 2
                scene(n, "You and ${n.first}", t + (if (far) "\n\nLater you find {him} with the map. It's covered on both sides, and up the margins, and there's a bit of somebody's shirt sewn on to the bottom, and that's full too.\n\n\"I ran out,\" says {n}. \"I ran right out of map.\" {He}'s never looked so happy. \"Hold the lamp. I'll draw the next bit.\"\n\n(This was {n}'s dream.)" else ""), if (far) 24 else 9) } }
        }
        there = -20f
    }

    fun write(o: DataOutputStream) { val l = memories.toList(); o.writeInt(l.size); for (m in l) { o.writeInt(m.day); o.writeUTF(m.who); o.writeUTF(m.key); o.writeUTF(m.title) } }
    fun read(i: DataInputStream) { memories.clear(); repeat(i.readInt()) { memories.add(Memory(i.readInt(), i.readUTF(), i.readUTF(), i.readUTF())) } }
}
