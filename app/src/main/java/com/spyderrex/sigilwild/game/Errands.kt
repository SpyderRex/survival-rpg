package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Goal
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Society
import com.spyderrex.sigilwild.engine.Stance
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * What each world needs doing. No two worlds of one sun ask for the same thing: one wants a sky, one a garden, one wants its lost
 * people found, one its lamps lit, one wants two old friends to speak to each other, and one wants stopping.
 */
class Errands(private val g: Game, private val pp: Peoples) {
    private companion object { const val END = 9 }
    private val r get() = g.rnd
    private val n get() = g.worlds.here
    private var hold = 0f
    fun rest(t: Float) { hold = t }
    fun fresh() { hold = 0f; clock = 0f; val p = g.worlds.planet ?: return; if (p.goal == Goal.LAMPS && !over(p) && n.v[Peoples.MASK] != 0) { n.v[Peoples.MASK] = 0; p.mask = 0 } }

    /** Does this world have one of these to do, rather than three old stones and a Heart? */
    fun on(p: Planet) = !p.stones && p.goal != Goal.STONES
    fun over(p: Planet) = (g.worlds.notes[p.id]?.v?.get(Peoples.PHASE) ?: 0) >= END
    private fun has(k: Int) = n.v[Peoples.MASK] and (1 shl k) != 0
    private fun count(m: Int = 31) = Integer.bitCount(n.v[Peoples.MASK] and m)
    private fun mark(p: Planet, k: Int, st: Planet.Site?) { n.v[Peoples.MASK] = n.v[Peoples.MASK] or (1 shl k); if (st != null) pp.redraw(p, st.x, st.z, st.r + 2) else p.mask = n.v[Peoples.MASK]; g.saveRequested = true }
    private fun phase(v: Int) { n.v[Peoples.PHASE] = v; g.worlds.planet?.phase = v; g.saveRequested = true }
    private fun col(p: Planet) = 0xFF000000 or (p.soc?.race?.skin ?: 0xC8B8E8L)
    private fun box(title: String, text: String, p: Planet, vararg o: Pair<String, (Game) -> Unit>) { g.dialog = Dialog(title, text, o.toList(), col(p)) }
    private fun shut(z: Game) { z.dialog = null }
    private fun list(l: List<Pair<Int, Int>>) = l.joinToString(", ") { "${it.second} ${I.name(it.first)}" }
    private fun mine(l: List<Pair<Int, Int>>) = l.joinToString(", ") { "${it.second} ${I.name(it.first)} (you have ${g.craftHave(it.first)})" }
    private fun rich(l: List<Pair<Int, Int>>) = l.all { g.craftHave(it.first) >= it.second }
    private fun spend(l: List<Pair<Int, Int>>) { for ((i, k) in l) g.takeForCraft(i, k) }
    private fun spark(x: Int, y: Int, z: Int, c: Long, k: Int = 40) { for (i in 0 until k) g.particles.add(Particle(x + 0.5f, y + 1f + r.nextFloat() * 2, z + 0.5f, r.nextFloat() * 4 - 2f, 1f + r.nextFloat() * 3, r.nextFloat() * 4 - 2f, 1.5f, c.toInt(), 0.09f, -0.3f, true)) }
    private fun seeded(p: Planet, k: Int) = Random(p.seed * 31L + k * 977L)

    // ------------------------------------------------------------------ what it's all about
    /** Said the first time you set foot there. */
    fun intro(p: Planet): String { val s = p.soc; return when (p.goal) {
        Goal.SKY -> "Somebody meant this place to have a sky. Four great engines stand about, and a tower to join them, and none of it has turned in a thousand years.\n\nIf the engines ran, and the tower was lit, there'd be air here. There'd be weather. There might even be grass."
        Goal.GARDEN -> "There's a stump here as wide as a house, and five dead groves around it. Under your boots, very slowly, something is still breathing.\n\nIt was a garden once: the whole world. It isn't dead. It's asleep, and it's forgotten what it was dreaming about."
        Goal.HUNT -> (if (s != null) "The people of ${s.city} shut their doors at dusk, and don't say why.\n\n" else "The ground here has been dug from below.\n\n") + "Something lives under this world and has been having children. There are four nests. Clear them, and she'll come up to see who did it."
        Goal.VAULT -> "There's a vault here that nobody has opened, and four key stones that would open it, hidden, and humming.\n\nWhoever built it wasn't afraid of thieves. They were afraid of people who don't listen."
        Goal.LAMPS -> "Five lighthouses, and not one of them lit. They used to burn in a chain, each one's keeper watching for the last.\n\nLight one and it burns only a while, waiting for the others. Light all five before the first goes out, and they'll hold each other up forever."
        Goal.WRECK -> "There's a ship lying on its side out there, a big one, with one light still on.\n\nFour of its crew walked off to find help, in four directions. Nobody's come back. The ship would very much like them to."
        Goal.PEACE -> "There are two cities here, ${s?.city} and ${s?.city2}, on the same road, and nobody's walked along it for forty years.\n\nNeither will tell a stranger why. They might tell a guest."
        Goal.RAISE -> "There are people here: ${s?.name}. They keep a fire, and take turns.\n\nThey've seen the lights go over. They'd like to know how it's done. Talk to ${s?.leader}, in ${s?.city}: whatever you know, you could teach."
        Goal.LEARN -> "There's a city here, ${s?.city}, older than your whole world and better lit. ${pp.cap(s?.name ?: "They")} know the secret of ${s?.art?.title?.lowercase()}.\n\nThey don't sell it. They'll teach it, to anyone who can satisfy three masters: one who asks, one who makes, and one who fights."
        Goal.WAR -> "There are fires on the hills, and somebody has been watching you since you landed.\n\nThis is the world of ${s?.name}. They hold it from ${s?.city} and three forts, and they've been looking at your world, too, and not in a friendly way. You could pay for peace. You could bring an army."
        Goal.COLONY -> "Nobody has ever lived here. Nobody's ever been cross here, or late, or in love.\n\nIt's good ground. All it needs is a Hearth, and some people to sit around it."
        Goal.STONES -> "Three obelisks stand somewhere on this world, and a Heart that's asleep."
    } }
    /** The gist of it, for lists. */
    fun gist(p: Planet): String = when (p.goal) { Goal.SKY -> "Mend four engines and light the tower, and there'll be a sky."; Goal.GARDEN -> "Wake five groves, and then the World Tree."; Goal.HUNT -> "Clear four nests, and face what comes up."; Goal.VAULT -> "Find four hidden key stones, and open the vault."
        Goal.LAMPS -> "Light five lighthouses before the first goes out."; Goal.WRECK -> "Find the four lost crew, and mend their ship."; Goal.PEACE -> "Two cities have fallen out. Find out why."; Goal.RAISE -> "Teach its people three things they don't know."; Goal.LEARN -> "Satisfy three masters, and learn what they know."
        Goal.WAR -> "Hostile. Win them round, or beat them."; Goal.COLONY -> "Nobody lives here. Found a town."; Goal.STONES -> "Wake three obelisks, and then the Heart." }
    private fun outro(p: Planet): String { val s = p.soc; return when (p.goal) {
        Goal.SKY -> "All four engines take a breath at once.\n\nIt starts as a haze along the edge of things. Then there's a color overhead that wasn't there before, and then, very quietly, a sound you haven't heard since you landed: wind.\n\nYou can take your helmet off. Go on.\n\n(${p.name} has a sky. There's air everywhere now, and things have begun to grow.)"
        Goal.GARDEN -> "The stump shivers. There's a creak that goes on for a full minute, and when you look up again it isn't a stump.\n\nEvery leaf it opens, something opens somewhere else: a hill, a valley, a whole coast. The world yawns, and stretches, and remembers what it was dreaming about. It was this.\n\n(${p.name} is green again.)"
        Goal.HUNT -> "She goes down like a building.\n\nIn the quiet, one after another, " + (if (s != null) "the doors of ${s.city} open. Somebody puts a lamp in a window. It's the first one after dark in eleven years." else "small things come out of the grass, and look about, and begin to sing.") + "\n\n(Nothing hunts here now that didn't always.)"
        Goal.VAULT -> "The door doesn't open. It listens, and then it stops having been a door.\n\nThere's treasure, and it's good treasure. But the thing they'd actually hidden is on the wall at the back, where you'd only see it if you'd stayed: a drawing, by a child, of everybody holding hands. Under it, in a grown-up's writing: KEEP THIS SAFE.\n\n(There are four chests. Help yourself.)"
        Goal.LAMPS -> "The fifth one catches, and all five go from orange to white.\n\nYou can see them from the ground, curving away over the edge of the world, each just in sight of the next. " + (if (s != null) "In ${s.city} they've come out onto the roofs. Somebody's grandmother is telling somebody that she always said so." else "From space it'll look like a necklace. From here it looks like company.") + "\n\n(The lamps of ${p.name} will never go out.)"
        Goal.WRECK -> "It coughs twice, and shakes off a hundred years of dust, and stands up.\n\nThe four of them are all talking at once. The one with the cat is crying, and says it's the cat. They want to give you everything on the ship. You take a reasonable amount.\n\nAnd then it goes, straight up, much too fast, with somebody leaning out to wave.\n\n(They'll tell people about you. A great many people, as it turns out.)"
        Goal.PEACE -> "They hang the bell halfway, on the road, where it belongs to nobody and both of them can hear it.\n\n${pp.cap(s?.leader ?: "The one")} rings it once. From the other side somebody rings it back. Then there's a pause, and then forty years' worth of people start walking toward each other, slowly at first.\n\n(${s?.city} and ${s?.city2} are one people again.)"
        Goal.RAISE -> "They hold a feast for you, and it's a terrible feast, because they've only just invented the oven.\n\n${pp.cap(s?.leader ?: "The oldest")} stands up at the end. \"When I was small,\" they say, \"we thought you lot were stars.\" They think about it. \"I don't see that we were wrong.\"\n\n(You can go on teaching ${s?.name} for as long as there's something they don't know.)"
        Goal.LEARN -> "Three masters, in a row, and not one of them can find anything wrong. You can tell it's bothering them.\n\n\"You'll want to be told that you've finished,\" says ${s?.leader}. \"You haven't. But you've started, and we don't say that to everyone.\"\n\n(${pp.cap(s?.name ?: "They")} count you as one of theirs.)"
        Goal.WAR -> "It's over. It's odd how quiet it is.\n\nOn the wall of ${s?.city}, somebody is taking down the spears, one at a time, and handing them to somebody else who's making them into a fence.\n\n(${p.name} is at peace.)"
        Goal.COLONY -> "There's washing on a line. There's an argument about whose turn it is. A child you've never met runs past, and it takes you a moment to see why you've stopped: she was born here. To her this is just what the world looks like.\n\n(${p.name} is lived in.)"
        Goal.STONES -> "" } }
    /** Something for your trouble: the same thread that a waking Heart gives. */
    fun finish(p: Planet) {
        if (over(p)) return; val first = !n.healed; if (first) g.arcana.find(Where.WORLD, "${p.name} won't forget it. It's given you something, so that you won't either."); phase(END); n.healed = true; n.v[Peoples.DONE] = max(1, g.day); g.bump("heart"); g.bump("goal_${p.goal.name}"); g.bump("goals"); g.give(I.WORLD_HEART, 1); g.give(I.STARFUEL, 6); g.give(I.SILVER, 80 + p.danger * 15); g.gainXp(100 + p.danger * 12); g.sound(Sfx.LEVEL); g.sound(Sfx.VICTORY)
        val (i, m) = Gear.loot(r, min(6, 3 + p.danger / 3), 2, 3); g.give(i, 1, false, m); if (first) g.stats.merge("gift_${p.kind.name}", 1, Int::plus); g.refreshGear(); g.hp = g.maxHp.toFloat(); g.flash = max(g.flash, 0.8f)
        if (p.soc != null) pp.feel(p, 40) ; if (p.goal == Goal.SKY || p.goal == Goal.GARDEN) pp.redraw(p, floor(g.player.x).toInt(), floor(g.player.z).toInt(), 9999) else if (p.goal != Goal.RAISE) for (st in p.sites) if (st.type == Planet.FALLEN || st.type == Planet.VAULTS || st.type == Planet.TABLE) pp.redraw(p, st.x, st.z, st.r + 2)
        g.dialog = null; g.reading = "${p.goal.title.uppercase()}\n\n${outro(p)}\n\n" + (if (first) "${p.name} gives you a thread of its Heart. +8 life.\n${Tales.of(p.kind)?.gift ?: ""}." else "${p.name} gives you a thread of its Heart."); g.kin.tell("${p.goal.title}: done, on ${p.name}."); g.saveRequested = true
    }

    // ------------------------------------------------------------------ what to do next
    fun objective(p: Planet): Pair<String, FloatArray?>? {
        if (over(p)) return null; val s = p.soc; val pl = g.player; val c = p.site(Planet.CITY); fun at(q: Planet.Site?) = q?.let { floatArrayOf(it.x + 0.5f, it.z + 0.5f) }
        fun next(t: Int) = at(p.sites.filter { it.type == t && !has(it.k) }.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) })
        return when (p.goal) {
            Goal.SKY -> if (count(15) < 4) "Mend the wind engines (${count(15)}/4)" to next(Planet.ENGINE) else "Light the tower" to at(p.site(Planet.HEART))
            Goal.GARDEN -> if (count() < 5) "Wake the dead groves (${count()}/5)" to next(Planet.GROVE) else "Wake the World Tree" to at(p.site(Planet.HEART))
            Goal.HUNT -> if (count(15) < 4) "Clear the nests (${count(15)}/4)" to next(Planet.NEST) else "Face the Brood Queen" to at(p.site(Planet.LAIR))
            Goal.VAULT -> if (count(15) < 4) "Find the key stones (${count(15)}/4): ${hum(p)}" to null else "Open the vault" to at(p.site(Planet.VAULTS))
            Goal.LAMPS -> (if (count() == 0) "Light the five lighthouses" else "Light the rest before the first goes out (${count()}/5)  ·  ${clock.toInt()}s") to next(Planet.LIGHT)
            Goal.WRECK -> if (count(15) < 4) "Find the lost crew (${count(15)}/4)" to next(Planet.LOST) else "Mend the fallen ship" to at(p.site(Planet.FALLEN))
            Goal.PEACE -> when (n.v[Peoples.PHASE]) { 0 -> "Hear ${s?.leader}, in ${s?.city}" to at(c); 1 -> "Hear the Mayor of ${s?.city2}" to at(p.site(Planet.CITY, 1)); 2 -> "Ask after the bell in the village" to at(p.sites.firstOrNull { it.type == Planet.HAMLET }); else -> "Take the bell to the table on the road" to at(p.site(Planet.TABLE)) }
            Goal.RAISE -> "Teach ${s?.name} (${min(3, n.v[Peoples.TAUGHT])}/3): talk to ${s?.leader}" to at(c)
            Goal.LEARN -> "${if (n.v[Peoples.MET] == 0) "Find ${s?.city}, and ask" else "Satisfy the three masters (${count(7)}/3): ask"} ${s?.leader}" to at(c)
            Goal.WAR -> if (n.v[Peoples.WAR] == 0) (if (pp.shut(p)) "Go to the gates of ${s?.city}" else "Make friends of ${s?.name} (${n.v[Peoples.MOOD]}/50)") to at(c) else { val f = p.sites.filter { it.type == Planet.FORT && n.v[Peoples.FORTS] and (1 shl it.k) == 0 }.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) }; if (f != null) "Take the forts (${Integer.bitCount(n.v[Peoples.FORTS])}/3)" to at(f) else "Take ${s?.city}" to at(c) }
            Goal.COLONY -> if (!g.hasHome) "Kindle a Hearth, and found a town" to null else { val b = g.buildings.count { it.done } + g.towns.others.sumOf { t -> t.buildings.count { it.done } }; val k = g.towns.people(); "Raise a town here: ${min(k, 8)}/8 people, ${min(b, 6)}/6 buildings" to null }
            Goal.STONES -> null
        }
    }
    /** Is that the end of it, for now? What there is still to do here, for people who've finished. */
    fun after(p: Planet): String { val s = p.soc; val e = pp.era(p); return if (s == null) (if (g.hasHome) "It's yours to build on." else "Kindle a Hearth here, and it's yours to build on.") else if (e < 6 && pp.ahead() > e) "${pp.cap(s.name)} could still learn from you." else if (!g.hasHome) "You could found a town here, beside ${s.name}." else "${pp.cap(s.name)} are ${pp.word(p)}." }
    fun places(p: Planet, out: ArrayList<Game.Place>) {
        val done = over(p); val far = pp.knows(com.spyderrex.sigilwild.engine.Art.LONGEYE); fun add(st: Planet.Site, name: String, icon: String, c: Long) { out += Game.Place(name, icon, st.x + 0.5f, st.z + 0.5f, c, Game.PlaceKind.SANCTUM) }
        if (!on(p)) return
        for (st in p.sites) when (st.type) {
            Planet.ENGINE -> add(st, if (done || has(st.k)) "Wind engine (running)" else "Wind engine", "✺", 0xFF9AD0FF); Planet.GROVE -> add(st, if (done || has(st.k)) "Grove (awake)" else "Dead grove", "♣", if (done || has(st.k)) 0xFF8AE07A else 0xFFB0A080)
            Planet.HEART -> add(st, if (p.goal == Goal.SKY) "The tower" else "The World Tree", if (p.goal == Goal.SKY) "▲" else "♣", 0xFFFFD070); Planet.NEST -> if (!done && !has(st.k)) add(st, "Nest", "✹", 0xFFFF7A6A); Planet.LAIR -> if (!done && count(15) >= 4 || far) add(st, "The lair", "☠", 0xFFFF7A6A)
            Planet.KEY -> if (far && !done && !has(st.k)) add(st, "Key stone", "◆", 0xFFD0B0FF); Planet.VAULTS -> add(st, "The vault", "◈", 0xFFD0B0FF); Planet.LIGHT -> add(st, if (done || has(st.k)) "Lighthouse (lit)" else "Lighthouse", "♜", if (done || has(st.k)) 0xFFFFF0A0 else 0xFFA0A8B8)
            Planet.FALLEN -> if (!done) add(st, "The fallen ship", "▲", 0xFFFFC070); Planet.LOST -> if (!done && !has(st.k)) add(st, "Smoke", "✶", 0xFFFFC070); Planet.TABLE -> add(st, "The table on the road", "▬", 0xFFFFE0A0); else -> {} }
    }
    /** For the list of things you need, wherever you are on it. */
    fun needs(p: Planet): List<Project> { if (!on(p) || over(p)) return emptyList(); val out = ArrayList<Project>(); fun add(key: String, title: String, short: String, l: List<Pair<Int, Int>>, st: Planet.Site?, place: String) { out += Project(key, title, short, "Take it to $place.", l.map { Need(it.first, it.second) }, false, false, st?.let { it.x + 0.5f } ?: Float.NaN, st?.let { it.z + 0.5f } ?: 0f, place) }
        when (p.goal) { Goal.SKY -> if (count(15) < 4) for (st in p.sites) { if (st.type == Planet.ENGINE && !has(st.k)) add("engine${st.k}", "Mend a wind engine: ${PARTS[st.k].first}", "a wind engine", PARTS[st.k].second, st, "the wind engine") } else add("tower", "Light the tower", "the tower", TOWER, p.site(Planet.HEART), "the tower")
            Goal.GARDEN -> if (count() >= 5) add("tree", "Wake the World Tree", "the World Tree", TREE, p.site(Planet.HEART), "the World Tree"); Goal.WRECK -> if (count(15) >= 4) add("fallen", "Mend the fallen ship", "the fallen ship", SHIP, p.site(Planet.FALLEN), "the fallen ship"); Goal.PEACE -> if (n.v[Peoples.PHASE] == 2) add("bell", "Something to hold the roof up", "the village", BEAM, p.sites.firstOrNull { it.type == Planet.HAMLET }, "the village")
            Goal.LEARN -> if (n.v[Peoples.MET] > 0 && !has(1)) add("made", "Something made, for the second master", "the second master", MADE[p.seed.and(0x7fffffff) % MADE.size], p.site(Planet.CITY), p.soc?.city ?: "the city"); else -> {} }
        return out }

    // ------------------------------------------------------------------ things you put your hand on
    private val PARTS = listOf("blades for the wheel" to listOf(I.IRON to 8, I.COAL to 6), "sails and a bearing" to listOf(I.BRASS_INGOT to 4, I.CLOTH to 2), "a new boiler" to listOf(I.STEEL to 4, B.GLASS to 6), "a spark to start it" to listOf(I.STAR_METAL to 3, I.GLIMMER to 4))
    private val TOWER = listOf(I.STARFUEL to 6, I.GLIMMER to 6); private val TREE = listOf(I.SEEDS to 12, I.AETHER to 3, I.HEAL_DRAUGHT to 2); private val SHIP = listOf(I.STAR_METAL to 5, I.STEEL to 5, I.STARFUEL to 6); private val BEAM = listOf(B.PLANKS to 16, I.IRON to 3)
    private val MADE = listOf(listOf(I.CLOTH to 4, I.BRASS_INGOT to 4), listOf(I.HONEYCAKE to 2, I.STEW to 3), listOf(I.STEEL to 5, B.SKYGLASS to 4), listOf(I.HEAL_DRAUGHT to 3, I.MANA_TONIC to 3))
    private class Plant(val id: Int, val clue: String)
    private val PLANTS = listOf(Plant(B.FLOWER_RED, "Red, and good for a fever. It grows where the grass is, and doesn't mind being picked."), Plant(B.MOONBLOOM, "It keeps its eyes shut all day, and won't say why."), Plant(B.MUSHROOM, "Up before anyone this morning, and it still hasn't taken off its hat."), Plant(I.SEEDS, "Smaller than a crumb, and on its way to being a loaf."),
        Plant(I.POD_FRUIT, "It never grew on your world. It grows on the others, glowing, and tastes of the inside of a star."), Plant(I.DUSKBERRY, "Bears like it. So do children. You can always tell: look at their tongues."))
    private fun plant(p: Planet, k: Int) = PLANTS.shuffled(seeded(p, 5))[k % PLANTS.size]
    /** Four people, and what's keeping each of them. */
    private val WOES = listOf("hurt", "hunted", "lost", "cat")

    fun label(x: Int, z: Int, id: Int): String? { val p = g.worlds.planet ?: return null; if (!on(p)) return null; val st = p.siteAt(x, z) ?: return null; return when (st.type) { Planet.ENGINE -> if (has(st.k)) "Look" else "Mend"; Planet.GROVE -> if (has(st.k)) "Look" else "Plant"; Planet.LIGHT -> if (has(st.k)) "Look" else "Light"; Planet.KEY, Planet.VAULTS -> "Listen"; Planet.FALLEN -> "Look"; Planet.TABLE -> "Sit\ndown"; Planet.HEART -> "Touch"; else -> null } }
    /** True if it was one of the things that matter here. */
    fun interact(x: Int, y: Int, z: Int): Boolean {
        val p = g.worlds.planet ?: return false; if (!on(p)) return false; val st = p.siteAt(x, z) ?: return false; val end = over(p)
        when (st.type) {
            Planet.ENGINE -> { val (what, c) = PARTS[st.k]
                if (end || has(st.k)) g.say("It hums under your hand, like something that's been fed.")
                else box("A wind engine", "A drum of plates as big as a house, and a wheel that ought to be turning. Somebody's chalked a list on it, in a hand you can nearly read.\n\nIt wants $what: ${mine(c)}.", p, if (rich(c)) "Put it right" to { q: Game -> shut(q); spend(c); mark(p, st.k, st); spark(x, y, z, 0xFF9AE8FF); g.sound(Sfx.HAMMER, x + 0.5f, z + 0.5f); g.score.later(0.8f, Sfx.STEAM); g.gainXp(35); g.bump("engines"); val k = count(15); g.say(if (k < 4) "It shudders, and turns, and there's a breath on your face that wasn't there before. $k of 4." else "All four are turning. Now the tower.") } else "I'll be back" to ::shut) }
            Planet.HEART -> if (end) g.say(if (p.goal == Goal.SKY) "The whole tower's humming, very low, like someone happy in the next room." else "The bark's warm.") else if (p.goal == Goal.SKY) {
                val k = count(15); if (k < 4) g.reading = "THE TOWER\n\nEight legs of black iron, leaning together, and nothing inside them but cold.\n\nFour pipes run out from it over the hills. All of them go to engines, and the engines are still. ($k of 4 running.)"
                else box("The tower", "Four winds come in along four pipes, and go round and round in here with nowhere to go. All it wants is a light.\n\nIt wants ${mine(TOWER)}.", p, if (rich(TOWER)) "Light it" to { q: Game -> shut(q); spend(TOWER); spark(x, y, z, 0xFFFFE8A0, 90); finish(p) } else "I'll be back" to ::shut) }
            else if (p.goal == Goal.GARDEN) { val k = count(); if (k < 5) g.reading = "THE WORLD TREE\n\nIt was cut, a long time ago, by someone with a very big pair of shears.\n\nPut your ear to it and there's something there, slow as tides. It's waiting for its five groves. ($k of 5 awake.)"
                else box("The World Tree", "All five groves are awake, and leaning this way. You can hear them from here.\n\nIt wants ${mine(TREE)}: something to grow, something to grow by, and something for the pain.", p, if (rich(TREE)) "Give it all of that" to { q: Game -> shut(q); spend(TREE); spark(x, y, z, 0xFF9AF08A, 90); finish(p) } else "I'll be back" to ::shut) }
            Planet.GROVE -> if (end || has(st.k)) g.say("Something here has started humming, slightly off-key.") else { val want = plant(p, st.k); val have = PLANTS.filter { g.inv.count(it.id) > 0 }
                g.dialog = Dialog("A dead grove", "Five trees, bare as coat stands, and a stone basin between them with writing around the rim:\n\n\"${want.clue}\"\n\nIt wants planting. " + (if (have.isEmpty()) "You haven't got anything with you that grows." else "What will you try?"), have.map { q -> I.name(q.id) to { z0: Game -> g.dialog = null; g.inv.remove(q.id, 1); if (q === want) { mark(p, st.k, st); spark(x, y, z, 0xFF9AF08A); g.sound(Sfx.CHIME, x + 0.5f, z + 0.5f, 0.9f + st.k * 0.1f); g.gainXp(30); g.bump("groves"); val k = count(); g.say(if (k < 5) "It takes. All five trees shake themselves, and come into flower. $k of 5." else "That's all five. The World Tree is listening.") } else { g.sound(Sfx.NO); g.say("It lies there politely, and doesn't grow. That wasn't it.") } } } + ("Not now" to { q: Game -> shut(q) }), col(p)) }
            Planet.KEY -> if (end || has(st.k)) g.say("It's quiet now. It said what it had to say.") else { val q = seeded(p, 40 + st.k + g.day).let { s -> g.wits.make(1 + s.nextInt(6), min(4, 1 + p.danger / 2), s) }
                g.dialog = Dialog("A key stone", "It stops humming the moment you touch it. Then, not quite aloud:\n\n\"${q.ask}\"", q.answers.mapIndexed { i, a -> a to { z0: Game -> g.dialog = null; if (i == q.right) { mark(p, st.k, null); p.site(Planet.VAULTS)?.let { pp.redraw(p, it.x, it.z, it.r) }; spark(x, y, z, 0xFFD0B0FF); g.sound(Sfx.CHIME, pitch = 0.6f + st.k * 0.15f); g.gainXp(35); g.bump("keystones"); val k = count(15); g.say(if (k < 4) "\"Yes.\" Far off, one lamp comes on at the vault. $k of 4." else "\"Yes.\" All four lamps are lit at the vault.") } else { g.sound(Sfx.NO); g.say("\"No.\" It was: ${q.answers[q.right]}. It'll think of something else to ask by tomorrow. Or now, if you like.") } } } + ("I need to think" to { z0: Game -> shut(z0) }), col(p)) }
            Planet.VAULTS -> if (end) g.say("It isn't a vault any more. It's just somewhere quiet.") else if (count(15) < 4) g.reading = "THE VAULT\n\nBlack stone, without a seam. There are four posts, and four lamps, and ${count(15)} of them ${if (count(15) == 1) "is" else "are"} lit.\n\nThe key stones aren't on any map. They hum, if you're near: louder the nearer you get. Listen for them.\n\n(The top of the screen says which way the humming comes from.)" else { spark(x, y, z, 0xFFD0B0FF, 90); finish(p) }
            Planet.LIGHT -> if (end || has(st.k)) g.say("It's burning well.") else box("A lighthouse", "The lamp room's at the top, but the feed is down here: a basin, a wick as thick as your arm, and a grate.\n\nIt wants 2 coal (you have ${g.craftHave(I.COAL)}). " + (if (count() == 0) "Once the first is lit, the others have to follow before it burns down: about ${span().toInt()} seconds. Know which way you're going before you start." else "${clock.toInt()} seconds left."), p, if (g.craftHave(I.COAL) >= 2) "Light it" to { q: Game -> shut(q); g.takeForCraft(I.COAL, 2); if (count() == 0) clock = span(); mark(p, st.k, st); spark(x, y, z, 0xFFFFE070); g.sound(Sfx.FIRE, x + 0.5f, z + 0.5f); g.gainXp(20); val k = count(); if (k >= 5) finish(p) else { clock += 20f; g.say("$k of 5. The nearest one still dark is marked. ${clock.toInt()} seconds.") } } else "I'll be back" to ::shut)
            Planet.FALLEN -> if (end) return false else if (count(15) < 4) g.reading = "THE FALLEN SHIP\n\nA round door, and one lamp. When you knock, something inside clears its throat.\n\n\"Crew?\" it says. \"No. You're the wrong shape. There are four of them, out there. They went to look for help. I told them to stay together. ${if (count(15) == 0) "I haven't had a word since." else "You've found ${count(15)}. They told me. Thank you."}\"\n\n(Their camp fires are marked on your map.)"
                else box("The fallen ship", "All four of them are aboard, and all four of them have opinions.\n\nIt'd fly, they say, if somebody would only give it ${mine(SHIP)}.", p, if (rich(SHIP)) "Here. Go home" to { q: Game -> shut(q); spend(SHIP); spark(x, y, z, 0xFFFFC070, 90); g.sound(Sfx.THRUST); finish(p) } else "I'll be back" to ::shut)
            Planet.TABLE -> table(p)
            else -> return false
        }
        return true
    }

    // ------------------------------------------------------------------ listening for stones
    private fun hum(p: Planet): String { val pl = g.player; val st = p.sites.filter { it.type == Planet.KEY && !has(it.k) }.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) } ?: return "listen"; val d = sqrt(g.dist2(st.x + 0.5f, st.z + 0.5f, pl.x, pl.z)); val w = g.dirName(st.x - pl.x, st.z - pl.z)
        return when { d < 9f -> "right here"; d < 24f -> "very loud, $w"; d < 55f -> "loud, $w"; d < 110f -> "a hum, $w"; d < 220f -> "a faint hum, $w"; else -> "you can only just hear one, $w" } }
    private var humT = 0f

    // ------------------------------------------------------------------ lamps
    var clock = 0f; private set
    private fun span() = 240f + min(8, n.v[Peoples.TRIAL]) * 60f

    // ------------------------------------------------------------------ every moment
    fun step(dt: Float, p: Planet) {
        if (hold > 0f && g.dialog == null) hold -= dt
        val pl = g.player; val quiet = g.dialog == null && g.reading == null && !g.dead && !g.aloft && !g.underground && !g.voyage.landing && !g.voyage.lifting && g.realms.field == null
        // the forts belong to a war, wherever it's fought
        if (quiet && hold <= 0f && n.v[Peoples.WAR] > 0) p.sites.firstOrNull { it.type == Planet.FORT && n.v[Peoples.FORTS] and (1 shl it.k) == 0 && g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) < 26f * 26f }?.let { hold = 25f; pp.fort(p, it); return }
        if (!on(p) || over(p)) return
        when (p.goal) {
            Goal.HUNT -> if (quiet && hold <= 0f) { if (count(15) < 4) p.sites.firstOrNull { it.type == Planet.NEST && !has(it.k) && g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) < 17f * 17f }?.let { nest(p, it) } else p.site(Planet.LAIR)?.let { if (g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) < 20f * 20f) lair(p, it) } }
            Goal.VAULT -> { humT -= dt; if (humT <= 0f) { val st = p.sites.filter { it.type == Planet.KEY && !has(it.k) }.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), pl.x, pl.z) }; val d = if (st == null) 999f else sqrt(g.dist2(st.x.toFloat(), st.z.toFloat(), pl.x, pl.z)); humT = if (d < 24f) 2.5f else 6f; if (st != null && d < 60f && !g.aloft) g.sound(Sfx.CHIME, st.x + 0.5f, st.z + 0.5f, 0.5f) } }
            Goal.LAMPS -> if (count() > 0 && g.dialog == null) { clock -= dt; if (clock <= 0f) { clock = 0f; n.v[Peoples.TRIAL]++; n.v[Peoples.MASK] = 0; p.mask = 0; for (st in p.sites) if (st.type == Planet.LIGHT) g.world.regen(st.x, st.z, st.r + 1); g.sound(Sfx.STEAM); g.say("The first one gutters, and goes out, and the rest follow it, one by one. You found more oil on the way, though: next time you'll have ${span().toInt()} seconds.") } }
            Goal.WRECK -> crew(p, dt)
            Goal.PEACE -> if (quiet && hold <= 0f && n.v[Peoples.PHASE] == 3) p.site(Planet.TABLE)?.let { if (g.dist2(it.x + 0.5f, it.z + 0.5f, pl.x, pl.z) < 4f * 4f) { hold = 12f; table(p) } }
            Goal.COLONY -> { look -= dt; if (look <= 0f) { look = 2f; if (g.hasHome && g.dialog == null && g.reading == null && g.towns.people() >= 8 && g.buildings.count { it.done } + g.towns.others.sumOf { t -> t.buildings.count { it.done } } >= 6) finish(p) } }
            else -> {}
        }
    }
    private var look = 0f

    // ------------------------------------------------------------------ what lives underneath
    private fun genome(p: Planet, k: Int) = Genome(p.seed + 700 + k, Genome.HUNTER)
    private fun nest(p: Planet, st: Planet.Site) {
        hold = 20f; val foes = 5 + p.danger.coerceAtMost(6) + count(15) * 2; val sup = if (p.soc != null && n.v[Peoples.MOOD] >= 15) 3 + count(15) else 0
        box("A nest", "The ground's soft, and warm, and it moves when you stop. Things as tall as you are standing up out of it, one after another, turning their heads.\n\nAbout $foes of them." + (if (sup > 0) " $sup people from ${p.soc!!.city} have come after you with torches. They look terrified. They've come anyway." else ""), p, "Clear it out" to { q: Game -> shut(q); g.sound(Sfx.ROAR, st.x + 0.5f, st.z + 0.5f, 1.2f)
            g.realms.begin(Field("A nest", st.x + 0.5f, st.z + 0.5f, 0x8A3A4AL, foes, sup, pp.level, true, null, listOf(MobType.STALKER)).also { it.genome = genome(p, 0); it.race = p.race }.also { f -> f.done = { won -> if (won) { hold = 3f; mark(p, st.k, st); g.bump("nests"); g.gainXp(50); g.give(I.STRANGE_MEAT, 2); g.give(I.STARFUEL, 2); if (p.soc != null) pp.feel(p, 8); val k = count(15); g.say(if (k < 4) "It's quiet. $k of 4." else "That's all four. And now, somewhere under your feet, something very large turns over.") } else { hold = 25f; g.say("You back away. They don't follow far.") } } }) }, "Not yet" to { q: Game -> shut(q); hold = 25f })
    }
    private fun lair(p: Planet, st: Planet.Site) {
        hold = 20f; val sup = (if (p.soc != null) 6 else 0) + (if (g.realms.called) 4 else 0) + min(6, pp.allies * 2)
        box("The lair", "Ribs, in two rows, like a church. In between them the ground goes up and down, slowly.\n\nShe's awake. She's been waiting to see who it was." + (if (sup > 0) "\n\n($sup fighters are with you.)" else ""), p, "Wake her properly" to { q: Game -> shut(q)
            val m = Mob(MobType.TITAN, st.x + 0.5f, g.foes.ground(st.x + 0.5f, st.z + 4.5f), st.z + 4.5f, g.worlds.danger() + 1).also { it.epithet = "The Brood Queen"; it.genome = genome(p, 1); it.homeX = st.x + 0.5f; it.homeZ = st.z + 0.5f; it.aggro = true; it.side = 2; it.maxHp = (it.maxHp * 1.35f).toInt(); it.hp = it.maxHp }; g.mobs.add(m); g.sound(Sfx.ROAR_BIG, m.x, m.z, 0.75f); g.shake = max(g.shake, 0.7f)
            g.realms.begin(Field("The Brood Queen", st.x + 0.5f, st.z + 0.5f, 0x8A3A4AL, 6 + p.danger.coerceAtMost(6), sup, pp.level, true, m, listOf(MobType.STALKER)).also { it.genome = genome(p, 0); it.race = p.race }.also { f -> f.done = { won -> if (won) finish(p) else { g.mobs.remove(m); hold = 25f; g.say("You run. She lets you, this time.") } } }) }, "Not yet" to { q: Game -> shut(q); hold = 25f })
    }

    // ------------------------------------------------------------------ four people, lost
    private var crewT = 0f
    private fun who(p: Planet, k: Int): Npc { val s = seeded(p, 60 + k); val race = com.spyderrex.sigilwild.engine.Race.entries[(p.seed.and(0xffff) + k * 5) % 12]; return g.worlds.native(race, s).also { it.wantN = 0 } }
    private fun crew(p: Planet, dt: Float) { crewT -= dt; if (crewT > 0f) return; crewT = 0.6f; val pl = g.player
        for (st in p.sites) { if (st.type != Planet.LOST || has(st.k)) continue; val d = g.dist2(st.x.toFloat(), st.z.toFloat(), pl.x, pl.z); if (d > 60f * 60f || !g.world.ready(st.x, st.z)) continue; val tag = -77000L - st.k; if (g.mobs.any { it.quarry == tag && !it.dead }) continue
            val x = st.x + 0.5f; val z = st.z + 2.5f; g.mobs.add(Mob(MobType.SURVIVOR, x, g.world.surfaceY(st.x, st.z + 2) + 1f, z).also { it.npc = who(p, st.k); it.homeX = x; it.homeZ = z; it.quarry = tag; it.coat = 0xE08A3AL }) } }
    private fun crewTalk(p: Planet, m: Mob, k: Int) {
        val nm = m.npc!!.name; val st = p.site(Planet.LOST, k) ?: return
        fun found(say: String) { m.dead = true; m.deathT = 0.79f; mark(p, k, null); g.sound(Sfx.QUEST); g.gainXp(40); g.bump("crew_found"); val c = count(15); g.say("$say ${if (c < 4) "$c of 4 found." else "That's everybody. The ship will want mending."}") }
        when (WOES[k]) {
            "hurt" -> { val med = listOf(I.HEAL_DRAUGHT, I.BANDAGE).firstOrNull { g.inv.count(it) > 0 }; box("$nm, of the fallen ship", "Sitting very still, with one leg out in front.\n\n\"It's only broken,\" $nm says. \"I've been telling it so for a week. You wouldn't have something for it?\"", p, if (med != null) "Here (1 ${I.name(med)})" to { q: Game -> shut(q); g.inv.remove(med, 1); found("$nm tries the leg, and says a word you haven't got, and hops off toward the ship.") } else "I'll find something (a healing draft or a bandage)" to ::shut) }
            "hunted" -> { val foes = 4 + p.danger.coerceAtMost(5); box("$nm, of the fallen ship", "\"Get DOWN,\" says $nm, from behind a rock. \"They come when it's quiet. It's been very quiet.\"\n\nThere are about $foes of something, going round and round the fire, just out of the light.", p, "Stay behind me" to { q: Game -> shut(q); g.realms.begin(Field("The things in the dark", st.x + 0.5f, st.z + 0.5f, 0x8A3A4AL, foes, 0, pp.level, false, null, listOf(MobType.STALKER)).also { it.genome = genome(p, 2) }.also { f -> f.done = { won -> if (won) found("$nm comes out from behind the rock, and shakes your hand for a long time.") else g.say("You're driven off. $nm is still behind that rock.") } }) }, "I'll come back with a bigger stick" to ::shut) }
            "lost" -> { val fs = p.site(Planet.FALLEN) ?: return; val all = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"); val right = all[listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW").indexOf(g.dirName((fs.x - st.x).toFloat(), (fs.z - st.z).toFloat())).coerceAtLeast(0)]; val a = (all.filter { it != right }.shuffled(r).take(3) + right).shuffled(r)
                g.dialog = Dialog("$nm, of the fallen ship", "\"I'm not lost,\" says $nm. \"I know exactly where I am. I'm here. It's the ship that's lost.\"\n\nThere's a map, held upside down, and drawn on both sides.\n\n\"Just point. Which way is it?\"\n\n(The fallen ship is marked on your map.)", a.map { w -> w.replaceFirstChar { it.uppercase() } to { q: Game -> shut(q); if (w == right) found("\"Ha! I was going to say that.\" $nm sets off $right.") else { g.sound(Sfx.NO); g.say("$nm walks off, and a minute later walks back. \"There's a cliff that way.\"") } } } + ("Let me check" to { q: Game -> shut(q) }), col(p)) }
            else -> { val fish = listOf(I.COOKED_FISH, I.RAW_FISH, I.COOKED_MEAT, I.RAW_MEAT, I.STRANGE_MEAT).firstOrNull { g.inv.count(it) > 0 }; box("$nm, of the fallen ship", "$nm is lying flat, with one arm down a hole.\n\n\"I can't go without him,\" says $nm. \"I know. I KNOW. But I can't. He's only frightened. If I had anything he liked...\"\n\nTwo green lights look out at you from the hole, and are not impressed.", p, if (fish != null) "Would he like some ${I.name(fish).lowercase()}?" to { q: Game -> shut(q); g.inv.remove(fish, 1); g.sound(Sfx.CAT); found("He would. $nm walks away with a very large cat over one shoulder, looking back at you.") } else "I'll find him something (meat or fish)" to ::shut) }
        }
    }

    // ------------------------------------------------------------------ two towns, not speaking
    private fun table(p: Planet) {
        val s = p.soc ?: return; if (over(p)) { g.say("Somebody's left two cups on it."); return }; val ph = n.v[Peoples.PHASE]
        if (ph < 3) { g.reading = "THE TABLE ON THE ROAD\n\nIt's exactly halfway. There are eight chairs, four on each side, and grass growing up through all of them.\n\nThere's a hook overhead, on a beam, worn bright by something heavy that used to hang there."; return }
        val a = listOf("Hang it in ${s.city}: they made it", "Hang it in ${s.city2}: they paid for it", "Hang it here, on the hook, where both can hear it", "Melt it down, and give each of them half")
        g.dialog = Dialog("The table on the road", "They've come. Four from ${s.city}, and four from ${s.city2}. Nobody's sat down.\n\nYou put the bell on the table. It's smaller than any of them remembered.\n\n\"Well?\" says ${s.leader}. \"You found it. You say.\"", a.mapIndexed { i, t -> t to { q: Game -> shut(q); if (i == 2) { g.sound(Sfx.BELL); finish(p) } else { g.sound(Sfx.NO); hold = 15f; g.say(if (i == 3) "There's a terrible silence. \"It's a BELL,\" somebody says. Think again." else "Half of them cheer, and the other half get up and go home. They'll be back tomorrow. Think again.") } } }, col(p))
    }

    // ------------------------------------------------------------------ what people have to say about it
    /** Somebody who matters to the story. True if they've had their say. */
    fun talk(p: Planet, m: Mob, npc: Npc): Boolean {
        if (!on(p) || over(p)) return false; val s = p.soc
        if (m.quarry in -77003L..-77000L) { crewTalk(p, m, (-77000L - m.quarry).toInt()); return true }
        if (s == null || p.goal != Goal.PEACE) return false; val ph = n.v[Peoples.PHASE]; val st = p.sites.filter { it.type == Planet.CITY || it.type == Planet.HAMLET }.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), m.x, m.z) } ?: return false
        if (st.type == Planet.CITY && st.k == 1 && ph == 1 && npc.name.startsWith("the Mayor")) { box(pp.cap(npc.name), "\"OUR bell? They told you it was THEIR bell? Forty years I've been waiting for somebody to come down that road and say sorry, and they send me a stranger with a satchel.\"\n\nA long breath.\n\n\"We paid for it. In plums. Then one morning the hook was empty. They took it. Who else would've? ...You could ask at the village, I suppose. They were always up early, that lot.\"", p, "I'll ask" to { q: Game -> shut(q); phase(2); g.sound(Sfx.QUEST); g.say("Somebody took a bell. Ask in the village.") }); return true }
        if (st.type == Planet.HAMLET && ph == 2) { box("${npc.name}, of the village", "\"The bell? Oh! Yes. We've got the bell.\"\n\n${npc.name} looks embarrassed, and leads you around the back. It's holding up the roof.\n\n\"There was a storm. We only borrowed it. We meant to say. And then everyone was so ANGRY, and it seemed like a bad time, and then it had been ten years. You can have it, only... we'd need something else for the roof.\"\n\n(${mine(BEAM)})", p, if (rich(BEAM)) "Let's see to that roof" to { q: Game -> shut(q); spend(BEAM); phase(3); g.sound(Sfx.HAMMER); g.score.later(1.2f, Sfx.BELL); g.gainXp(50); g.reading = "THE BELL\n\nIt comes loose with a noise like a very old person sitting down.\n\n${npc.name} has polished it, you notice. It's been polished every week for forty years.\n\nYou send word to ${s.city} and to ${s.city2}: the table on the road, today. There's a stool there with your name on it.\n\n(Take the bell to the table on the road. It's marked on your map.)" } else "I'll find you something" to ::shut); return true }
        return false
    }
    /** What whoever's in charge would add to the usual. */
    fun offers(p: Planet, o: ArrayList<Pair<String, (Game) -> Unit>>) {
        if (!on(p) || over(p)) return; val s = p.soc!!
        when (p.goal) {
            Goal.PEACE -> if (n.v[Peoples.PHASE] == 0) o += "Why does nobody use the road?" to { _: Game -> box(pp.cap(s.leader), "It goes very quiet.\n\n\"There was a bell,\" says ${s.leader} at last. \"It hung halfway to ${s.city2}. We rang it for births, and they rang back. Then one morning it was gone, and they said we'd taken it.\"\n\n\"We MADE that bell.\"\n\n\"I had a brother over there,\" says ${s.leader}, to nobody. \"Go and ask them where our bell is, if you're so interested.\"", p, "I will" to { q: Game -> shut(q); phase(1); g.sound(Sfx.QUEST); g.say("Two cities, one bell. Go and hear the other side, in ${s.city2}.") }) }
            Goal.LEARN -> { if (!has(0)) o += "I've come to be asked" to { _: Game -> pp.exam(p, 0, 0) { mark(p, 0, null); master(p, "\"Hm,\" says the first master. It's the nicest thing they've said this year.") } }
                val c = MADE[p.seed.and(0x7fffffff) % MADE.size]; if (!has(1)) o += (if (rich(c)) "I've made these (${list(c)})" else "(The second master would like to see what you can make: ${mine(c)})") to { q: Game -> if (rich(c)) { shut(q); spend(c); mark(p, 1, null); master(p, "The second master turns it all over, twice, and finds the place where you got it wrong and put it right again. \"That's the bit I like,\" they say.") } else pp.audience(p) }
                if (!has(2)) o += "I've come to fight the third" to { q: Game -> shut(q); duel(p) } }
            else -> {}
        }
        if (p.goal == Goal.HUNT || p.goal == Goal.GARDEN || p.goal == Goal.VAULT || p.goal == Goal.LAMPS || p.goal == Goal.WRECK) o += "Is there anything we can do for you?" to { _: Game -> box(pp.cap(s.leader), "\"Well,\" says ${s.leader}, and looks out of the window. \"There is one thing.\"\n\n${intro(p)}", p, "Leave it with me" to ::shut) }
    }
    private fun master(p: Planet, t: String) { g.sound(Sfx.QUEST); g.gainXp(60); pp.feel(p, 14); g.say(t); if (count(7) >= 3) { val a = p.soc!!.art; finish(p); if (!pp.knows(a)) { val story = g.reading; pp.taught(p, a); g.reading = story + "\n\nAnd you've been taught ${a.title.lowercase()}. ${a.desc}" } } }
    private fun duel(p: Planet) {
        val s = p.soc!!; val pl = g.player; var x = pl.x + 5f; var z = pl.z; for (k in 0 until 12) { val a = k * 0.5236f; val ox = pl.x + cos(a) * 6f; val oz = pl.z + sin(a) * 6f; if (g.world.ready(floor(ox).toInt(), floor(oz).toInt()) && Sense.ground(g.world, ox, oz)) { x = ox; z = oz; break } }
        val m = Mob(MobType.SOLDIER, x, g.foes.ground(x, z), z, pp.level + 1, champion = true).also { it.side = 2; it.coat = s.color; it.helm = true; it.kin = s.race; it.epithet = "The third master"; it.aggro = true; it.maxHp = (it.maxHp * 1.5f).toInt(); it.hp = it.maxHp }; g.mobs.add(m); g.sound(Sfx.DRUMS); g.say("\"Whenever you like,\" says the third master, and is suddenly much nearer.")
        g.realms.begin(Field("The third master", x, z, s.color, 0, 0, pp.level, false, m, emptyList()).also { it.race = s.race }.also { f -> f.done = { won -> if (won) { mark(p, 2, null); master(p, "The third master sits down on the ground, and laughs until somebody brings water.") } else { g.mobs.remove(m); g.say("\"Again tomorrow,\" says the third master, not even breathing hard. \"Or now. I'm not busy.\"") } } })
    }

    // ------------------------------------------------------------------ told by others
    fun taught(p: Planet) { if (on(p) && p.goal == Goal.RAISE && !over(p) && n.v[Peoples.TAUGHT] >= 3) { val first = g.reading; finish(p); if (first != null) g.reading = first.substringBefore("\n\n(Look") + "\n\n" + (g.reading ?: "") } }
    fun won(p: Planet) { if (on(p) && p.goal == Goal.WAR && !over(p)) finish(p) }
}
