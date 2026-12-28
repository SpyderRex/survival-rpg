package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What somebody is like: what pleases them, where they'd rather be, and what they say when they've stopped being careful around you. */
class Heart(val title: String, val loves: List<Int>, val likes: List<Int>, val spot: Int, val dream: String, val early: List<String>, val warm: List<String>, val close: List<String>, val wed: List<String>, val vow: String)

/** How things stand between you and one person. */
class Bond(val name: String, val look: Int) {
    var hearts = 0; var stage = 0; var talked = -1; var gifted = -1; var walked = -1; var seen = 0; var known = 0; var since = 0; var wedDay = -1; var morning = -1
    val first get() = name.substringBefore(' ')
}

/** A child of yours. */
class Kid(val npc: Npc, val girl: Boolean, var born: Int, val taken: Boolean) { var fond = 0; var played = -1; var fed = -1; var lessons = 0; var grown = false; val name get() = npc.name; val first get() = npc.name.substringBefore(' ') }

/**
 * People who might come to matter to you, and the family you might make. Nobody is hurried: it takes days, and talk, and going to look
 * at things together. Only grown people are ever courted, never kin, and never anyone who's spoken for.
 */
class Love(private val g: Game) {
    companion object {
        const val FRIEND = 1; const val SWEET = 2; const val PROMISED = 3; const val WED = 4
        val stages = listOf("someone you know", "a friend", "your sweetheart", "your betrothed", "your ")
        val women = setOf("Ada", "Edda", "Fen", "Ilse", "Kestrel", "Marr", "Nell", "Rhea", "Sable", "Ulla", "Wren", "Yarrow", "Mabli", "Tamsin", "Briar", "Anwen", "Celandine", "Dara", "Elowen", "Freya", "Greta", "Hester", "Imogen", "Kerensa", "Lark", "Maud", "Nora", "Orla", "Petra", "Rosalind", "Signe", "Tilda", "Una", "Vera", "Winifred")
        val spots = listOf("under the stars, somewhere open, at night", "by the water", "among blossom or in a garden", "somewhere high, or up in the air", "in a tavern, or on a train going anywhere", "in the shade of the forest")
        val short = listOf("stars", "water", "blossom", "height", "company", "forest")
        val girls = listOf("Isa", "Mira", "Tansy", "Linnet", "Odile", "Pippa", "Sorrel", "Vela", "Hazel", "Juno", "Elsie", "Clover")
        val boys = listOf("Alder", "Finch", "Rowan", "Teo", "Ansel", "Perrin", "Linden", "Milo", "Hale", "Jasper", "Otis", "Sparrow")
        const val BABY = 4; const val CHILD = 12; const val YOUTH = 20
        val hearts = listOf(
            Heart("a watcher of the sky", listOf(B.MOONBLOOM, I.STARGLASS, I.GLIMMER), listOf(I.BOUQUET, I.VERSES, B.TORCH, I.HONEYCAKE), 0, "to see one of those lights up close, and find somebody standing on it, looking back",
                listOf("\"I count them, some nights. The stars. I always lose my place at the same one, and I think it's doing it on purpose.\"", "\"You look like someone who's been somewhere. Have you? Don't tell me yet. I like guessing.\"", "\"The second moon's late tonight. I'm not worried. I'm a little worried.\""),
                listOf("\"I saved you a spot on the roof. It's the good spot. Nobody else knows about the good spot.\"", "\"When you were away I told the stars about you. They were very interested. They're good listeners.\"", "\"I used to look up to get away from down here. I've been looking down more, lately.\""),
                listOf("\"I named one after you. It's not the brightest. It's the one that's always there.\"", "\"Stay a bit. The sky isn't going anywhere, and for once I'd like not to be either.\""),
                listOf("\"Good morning. I watched you sleep for a bit, and then I watched the sun come up. It was close, but you won.\"", "\"If you're flying off somewhere, wave. I always look.\""), "\"I've spent my life looking at things too far away to touch,\" {he} says, and takes your hand. \"I'm done with that.\""),
            Heart("a grower of things", listOf(I.BOUQUET, B.FLOWER_RED, I.SEEDS), listOf(B.MOONBLOOM, I.DUSKBERRY, I.HONEYCAKE, I.WHEAT), 2, "an orchard, planted by hand, that somebody else's grandchildren will steal from",
                listOf("\"Mind your feet. That's not a weed. Well. It's a weed, but it's my weed.\"", "\"You can tell everything about a person by how they water things. You water like you're putting out a fire.\"", "\"This soil's tired. I told it to have a lie down. We're letting it rest till spring.\""),
                listOf("\"I planted something for you. I won't say where. You'll know when it comes up.\"", "\"You've got dirt on your face. No, leave it. It suits you.\"", "\"I caught myself humming. I never hum. This is your doing.\""),
                listOf("\"Things grow where they're looked after. I didn't think that was true of people, till you kept coming back.\"", "\"Come and see the beans. It isn't about the beans. Come and see the beans.\""),
                listOf("\"I put flowers by your side of the bed. One of them had a bee in it. He's fine. He's living here now.\"", "\"Eat something before you go. I grew it. You're practically obliged.\""), "\"I don't know how to say this well,\" {he} says, \"so I'll say it the way I'd say it to a seed. Here's the ground. Here's the water. I'll be here every morning.\""),
            Heart("a wanderer at heart", listOf(I.CHART, I.FEATHER, I.JERKY), listOf(I.COOKED_FISH, I.LEATHER, I.HONEYCAKE, I.STAR_JAM), 3, "to walk until the map runs out, and then draw the next bit",
                listOf("\"I'm only here till my boots are mended. I've been saying that for a while. The boots are fine.\"", "\"What's over that hill? No, don't tell me, you'll spoil it. Is it another hill?\"", "\"I had a house once. It kept being in the same place.\""),
                listOf("\"I've started thinking of here as the place I come back to. It's a strange feeling. Like a stone in a shoe, but nice.\"", "\"Next time you go, take the long way round. I want to hear about it.\"", "\"I drew you on my map. Just a dot. It moves about, so I use pencil.\""),
                listOf("\"I always thought staying still would feel like stopping. It doesn't, with you. It feels like arriving.\"", "\"Let's go somewhere. Anywhere. Let's go to the end of the street and come back slowly.\""),
                listOf("\"I dreamed we were lost, and it was wonderful.\"", "\"Your pack's by the door. So's mine. I'm not saying anything. I'm just saying where mine is.\""), "\"I've left every place I ever loved,\" {he} says. \"I'd like to see how the other thing goes.\""),
            Heart("a mender and a maker", listOf(I.BRASS_INGOT, I.AETHER, I.STEEL), listOf(I.IRON, B.GLASS, I.GLIMMER, I.HONEYCAKE), 4, "to build something that runs for a hundred years, and never once be asked how",
                listOf("\"Hold this. No, the other end. Don't let go of it until I say. How are you with loud noises?\"", "\"It wasn't broken when I started. It's more broken now, but in a much more interesting way.\"", "\"People think it's about knowing how things work. It's about being annoyed that they don't.\""),
                listOf("\"I fixed your buckle while you weren't looking. And the other one. And I may have improved your hat.\"", "\"I made you something. It doesn't do anything. I kept adding parts so I'd have a reason to keep making it.\"", "\"You make me lose count of my screws. I have never lost count of my screws.\""),
                listOf("\"I took it all apart, this thing with you, to see why it works. Then I put it back exactly how it was.\"", "\"There's a tick in the clocktower that's a hair off. I could mend it. I like that it's a hair off. I think of you.\""),
                listOf("\"The kettle whistles in tune now. You're welcome. Good morning.\"", "\"I oiled the door so it wouldn't wake you. Then I dropped a hammer. But the door was silent.\""), "\"I've checked this from every side,\" {he} says, \"and I can't find the flaw in it. I'd like to keep it running. As long as there is.\""),
            Heart("a reader of old books", listOf(I.VERSES, I.ECHO, B.BOOKSHELF), listOf(I.BOUQUET, B.LANTERN, I.HONEYCAKE, I.FEATHER), 1, "to write one true page, and have it read aloud somewhere {he}'ll never see",
                listOf("\"Shh. It's the good part. All right, it isn't the good part, but it might be about to be.\"", "\"You walk like the third chapter of something.\"", "\"I had a whole library, once. I carry the parts I remember. I'm fairly sure I've improved them.\""),
                listOf("\"I read you a bit of this in my head today. You weren't there. You liked it.\"", "\"There's a word for the feeling when someone comes up the path and you hoped it was them. I've forgotten it. I've been too busy having it.\"", "\"I keep losing my place. It's the same sentence. It has your name in it. I put it there.\""),
                listOf("\"I always skip to the end of books, to see if it comes out all right. I don't want to, with this one.\"", "\"Read to me. Anything. Read me what it says on the flour.\""),
                listOf("\"You talk in your sleep. It's mostly building plans. The dialogue is strong, though.\"", "\"I marked my page when you woke up. That's love, you know. In some countries that's binding.\""), "\"Every book I ever loved, somebody had to close,\" {he} says. \"Let's not. Let's just go on to the next page, and the next.\""),
            Heart("a keeper of kitchens", listOf(I.HONEYCAKE, I.STEW, B.MUSHROOM), listOf(I.BREAD, I.WHEAT, I.DUSKBERRY, I.COOKED_FISH, I.BOUQUET), 5, "one long table with everybody at it, and nobody getting up to leave",
                listOf("\"You're too thin, or you're cold, or you've been arguing with something. Sit. It's soup.\"", "\"Don't touch that, it's thinking.\"", "\"I put a bit of everything in. That's not a recipe, that's just how I am.\""),
                listOf("\"I made too much again. I seem to be cooking for someone extra. I wonder who.\"", "\"You always scrape the bowl. I love that you always scrape the bowl.\"", "\"I tried your favorite with ginger in it. It was terrible. I'm telling you so you'll know how brave I am.\""),
                listOf("\"The kitchen's quieter when you're gone. It's a good kitchen. It shouldn't be that quiet.\"", "\"Taste this. Now this. Now stand there and just be here a minute.\""),
                listOf("\"There's something wrapped up for you by the door. There's always going to be something wrapped up for you by the door.\"", "\"Good morning. It's porridge. It's a very good morning, but it's porridge.\""), "\"I can't promise you it'll never burn,\" {he} says. \"I promise there'll always be something on the fire.\""))
        private val dates = listOf(
            listOf("You lie back in the grass. It takes a while for your eyes to come round to it, and then there's too much to look at.\n\n\"That one,\" says {n}, pointing. \"And that one. If you join them up it's a goose.\"\n\nIt isn't a goose. You agree that it's a goose.\n\nSomewhere in the third hour of not saying much, {his} head finds your shoulder, and stays there.", "A light falls, all the way across. Neither of you says anything.\n\n\"Did you wish?\" says {n}, at last.\n\n\"Did you?\"\n\n\"I asked first.\" And then, after a while: \"I didn't have to.\""),
            listOf("You skip stones. {n} is dreadful at it. The fourth one goes in with a noise like a dropped pudding, and {he} laughs until {he} has to sit down.\n\nYou show {him} how to hold it. It takes much longer than it needs to.", "You take your boots off and put your feet in. It's freezing. Nobody admits it.\n\n\"It goes all the way to the sea,\" says {n}. \"This bit. This exact bit we've got our feet in.\"\n\nYou watch it go."),
            listOf("Petals come down on both of you, in no hurry. {n} has one on {his} nose, and knows it, and is waiting to see how long it takes you to say so.\n\nIt takes you quite a long time.", "{n} tells you the names of things. You already know half of them. You don't say.\n\n\"You already know this one,\" says {n}.\n\n\"Tell me anyway.\""),
            listOf("From up here the town is a handful of lights somebody has put down for a moment, and meant to come back for.\n\n\"There's my window,\" says {n}. \"There's yours.\" A pause. \"They look closer, from here.\"", "The wind takes {his} hat. You both watch it go, for a long time. It's a very good view of a hat.\n\n\"I never liked it,\" says {n}, holding on to your arm. \"Go higher.\""),
            listOf("Somebody has a fiddle. Somebody else shouldn't have been given a drum. {n} says {he} doesn't dance, and then does, for an hour.\n\nWhen you sit down again, your chairs are nearer together than you left them.", "You share a plate, and a joke about the plate, and then a silence that doesn't need anything doing to it.\n\n\"This is nice,\" says {n}, as if it were a thing {he}'d found on the floor and was checking whether it belonged to anyone."),
            listOf("It's green in here, and quiet the way a held breath is quiet. A deer looks at you both, decides you're all right, and goes on with its day.\n\n\"We're all right,\" whispers {n}, delighted. \"Did you see? We've been passed.\"", "You get a little lost. Neither of you mentions it. You've both been a little lost for the last half a mile, and it's been the best half mile of the week."))
    }

    // ------------------------------------------------------------------ who, and whom
    /** 0 nobody's asked you yet, 1 women, 2 men, 3 anyone, 4 it isn't for you. */
    @Volatile var taste = 0
    private val bonds = java.util.concurrent.CopyOnWriteArrayList<Bond>()
    val kids = java.util.concurrent.CopyOnWriteArrayList<Kid>()
    fun she(n: Npc) = if (n.race != null || n.cave > 0) n.look and 1 == 0 else n.name.substringBefore(' ').let { f -> f in women || kids.firstOrNull { it.npc === n }?.girl ?: (f in girls || f in Kin.girls) }
    fun heart(b: Bond) = hearts[Math.floorMod(b.look / 13, hearts.size)]
    fun bondUp(n: Npc, k: Int) { val b = bondFor(n); b.hearts = k; b.stage = 1 }
    fun bond(n: Npc): Bond? = bonds.firstOrNull { it.look == n.look && it.name == n.name }
    /** The one you're with, if there is one. */
    val dear: Bond? get() = bonds.firstOrNull { it.stage >= SWEET }
    val spouse: Bond? get() = bonds.firstOrNull { it.stage == WED }
    fun friends() = bonds.filter { it.hearts > 0 }.sortedByDescending { it.stage * 1000 + it.hearts }
    fun isDear(n: Npc?) = n != null && dear?.let { it.look == n.look && it.name == n.name } == true
    fun isKid(n: Npc?) = n != null && kids.any { it.npc === n && !it.grown }
    fun kin(n: Npc) = kids.any { it.npc === n || it.npc.name == n.name && it.npc.look == n.look }
    fun grown(n: Npc) = !isKid(n)
    fun npc(b: Bond): Npc? = (g.npcs + g.towns.others.flatMap { it.npcs }).firstOrNull { it.look == b.look && it.name == b.name }
    /** Some people already have somebody. */
    private fun taken(n: Npc) = n.mate != null
    /** Somebody who matters to you, or came here to meet you: nobody else in town goes courting them. */
    fun spoken(n: Npc) = bond(n)?.let { it.stage >= FRIEND || it.hearts >= 8 } == true
    /** The few people you're closest to, or who came here to meet you: always out and about where you can find them, however crowded the town is. */
    @Volatile private var closest: Set<Long> = emptySet()
    private fun id(name: String, look: Int) = name.hashCode().toLong() * 1000003L xor look.toLong()
    fun close(n: Npc?) = n != null && closest.isNotEmpty() && id(n.name, n.look) in closest
    private fun gather() { closest = bonds.filter { it.hearts >= 4 || it.stage > 0 }.sortedByDescending { it.stage * 1000 + it.hearts }.take(5).map { id(it.name, it.look) }.toSet() }
    /** Might something come of it? Grown, not family, not of another people, and the sort of person you said you'd like to meet. */
    fun may(n: Npc): Boolean = taste in 1..3 && n.race == null && n.cave == 0 && n.town == 0L && n.recruited && grown(n) && !n.small && !n.homegrown && !kin(n) && n.name != "Ixa" && (taste == 3 || (taste == 1) == she(n))
    /** Words with the right he and she in them. */
    fun many(n: Int, s: String) = if (n == 1) "1 $s" else "$n ${s}s"
    fun say(s: String, n: String, she: Boolean) = s.replace("{n}", n).replace("{he}", if (she) "she" else "he").replace("{He}", if (she) "She" else "He").replace("{him}", if (she) "her" else "him").replace("{his}", if (she) "her" else "his")
    private fun say(s: String, b: Bond) = say(s, b.first, sheIs(b))
    fun sheIs(b: Bond) = b.name.substringBefore(' ') in women
    fun word(b: Bond) = if (b.stage == WED) "your " + (if (sheIs(b)) "wife" else "husband") else stages[b.stage]
    /** Something lovely has happened to the two of you. */
    fun warm(n: Npc, k: Int) { val b = bond(n) ?: return; add(b, k); body(n)?.let { hearts(it, 14) } }
    private fun add(b: Bond, k: Int) {
        val was = b.hearts; b.hearts = (b.hearts + k).coerceIn(0, 100)
        if (b.stage == 0 && b.hearts >= 20) { b.stage = FRIEND; g.say("You and ${b.first} are friends."); g.sound(Sfx.HEARTS) }
        if (was < 45 && b.hearts >= 45 && b.stage < SWEET) g.say("Something has changed between you and ${b.first}. You could say so.")
        if (was < 80 && b.hearts >= 80 && b.stage == SWEET) g.say("You've begun to think about rings.")
    }

    // ------------------------------------------------------------------ meeting somebody
    private var due = false; private var asked = -1
    /** Asked once, by the fire, when there's a fire and some people round it. */
    fun news(): Dialog? {
        if (taste == 0 && asked != g.day && Settlement.level(g) >= 1 && g.pop() >= 3) { asked = g.day; return ask(false) }
        naming?.let { return name(it) }
        val m = letter; if (m != null) { letter = null; return m }
        if (due && taste in 1..3) { due = false; return arrive() }
        return null
    }
    /** Somebody you've met, or are getting to know, who's still here and still free. */
    private fun someone() = bonds.any { b -> b.hearts >= 8 && npc(b)?.let { may(it) && it.mate == null } == true }
    /** Nobody in sight, and you'd said you'd like there to be: somebody turns up. */
    private fun look() { if (taste in 1..3 && !due && dear == null && naming == null && g.hasHome && !g.worlds.away && g.pop() >= 2 && !someone()) due = true }
    /** People in your towns you might get on with, and haven't sat down with yet. */
    fun prospects(): List<Npc> = if (taste !in 1..3 || dear != null) emptyList() else (g.npcs.filter { it.home == 0L } + g.towns.others.flatMap { it.npcs }).filter { may(it) && it.mate == null && (bond(it)?.hearts ?: 0) < 8 }.take(6)

    // ---- finding them
    private var seek: Npc? = null; private var seekT = 0f
    /** Takes you to somebody, wherever they've got to, and keeps up with them. */
    fun find(n: Npc) {
        val f = n.name.substringBefore(' '); if (n.following && !n.wait) { g.say("$f is right ${if (g.space.active) "here, aboard" else "behind you"}."); return }
        if (n.wait) { g.guideTo(f, n.wx, n.wz); return }
        if (g.worlds.away && n !in g.npcs) { g.say("$f is at home, on your own world."); return }
        seek = n; seekT = 0f; val t = g.towns.others.firstOrNull { n in it.npcs }; val m = body(n)
        if (m != null) g.guideTo(f, m.x, m.z) else if (t != null) g.guideTo("$f, in ${t.name}", t.cx, t.cz) else g.guideTo("$f, in ${g.townName()}", g.homeX + 0.5f, g.homeZ + 0.5f)
    }
    fun find(b: Bond) { val n = npc(b); if (n == null) g.say("${b.first} " + (g.riders.traveling(b.name, b.look)?.let { g.riders.wayOf(it) } ?: "isn't on this world") + ".") else find(n) }
    private fun body(n: Npc) = g.mobs.firstOrNull { it.npc === n && !it.dead }
    private fun seeking() {
        val n = seek ?: return; val f = n.name.substringBefore(' '); if (!g.hasPin || !g.pinName.startsWith(f)) { seek = null; return }
        val t = g.towns.others.firstOrNull { n in it.npcs }; if (t != null) { g.pinX = t.cx; g.pinZ = t.cz; return }; if (n !in g.npcs) { seek = null; g.hasPin = false; return }
        var m = body(n); val home = g.atCamp() && !g.underground && !g.aloft
        // not out of doors? then they come to the door
        if (m == null && home) { seekT += 0.6f; if (seekT > 1f) { val a = g.camYaw + 0.5f; for (k in 0 until 12) { val q = a + k * 0.52f; val x = g.player.x + cos(q) * 9f; val z = g.player.z + sin(q) * 9f; if (!g.world.ready(floor(x).toInt(), floor(z).toInt()) || !Sense.ground(g.world, x, z)) continue; m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; it.homeX = x; it.homeZ = z }; g.mobs.add(m); n.absent = false; break } } }
        if (m == null) { g.pinX = g.homeX + 0.5f; g.pinZ = g.homeZ + 0.5f; return }
        g.pinName = f; g.pinX = m.x; g.pinZ = m.z; val d = m.distTo(g.player); if (d < 12f) m.attend = max(m.attend, 1.5f); if (d < 4.5f) { seek = null; g.hasPin = false; g.say("There's $f.") }
    }
    /** Once a day, whoever you're getting to know comes looking for you. */
    private var visitDay = -1; private var visitT = 0f; private var visitor: Bond? = null
    private fun visit() {
        if (!g.atCamp() || g.isNight || g.aloft || g.underground || g.raiding || g.realms.field != null || with != null) { visitor = null; return }
        val v = visitor
        if (v == null) { if (visitDay == g.day) return; val b = dear ?: bonds.filter { b -> b.hearts >= 4 && npc(b)?.let { may(it) && it.mate == null } == true }.maxByOrNull { it.hearts + (if (it.talked < 0) 60 else 0) } ?: return
            if (b.talked == g.day) { visitDay = g.day; return }; val n = npc(b) ?: return; if (n.following || n !in g.npcs) return; if (body(n) == null) return; visitor = b; visitT = 0f; return }
        val n = npc(v); val m = n?.let { body(it) }; visitT += 0.6f; if (m == null || visitT > 50f || v.talked == g.day) { visitor = null; visitDay = g.day; return }
        val d = m.distTo(g.player); if (d > 3f && !(d < 8f && m.attend > 0f)) { m.goalX = g.player.x; m.goalZ = g.player.z; m.goalR = 2.2f; m.hasGoal = true; 
            // the long way round: she comes out from behind something, just out of sight
            if (d > 9f && (m.noWay > 3f || visitT > 16f && (visitT % 12f) < 0.6f)) { m.noWay = 0f; for (k in 0 until 14) { val q = g.camYaw + 3.1416f + (if (k % 2 == 0) k else -k) * 0.17f; val x = g.player.x + cos(q) * 8f; val z = g.player.z + sin(q) * 8f; if (!g.world.ready(floor(x).toInt(), floor(z).toInt()) || !Sense.ground(g.world, x, z)) continue; val y = g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f; if (kotlin.math.abs(y - g.player.y) > 2.5f) continue; m.x = x; m.y = y; m.z = z; m.vx = 0f; m.vz = 0f; m.settle(); break } } }
        else { visitor = null; visitDay = g.day; m.hasGoal = false; m.attend = 8f; m.yaw = atan2(g.player.z - m.z, g.player.x - m.x); hearts(m, 4); g.sound(Sfx.HEARTS, m.x, m.z)
            val f = v.first; g.say(if (v.stage >= SWEET) "$f has come to find you, and takes your hand." else if (v.talked < 0) "$f, who came to town a while ago, has come over to say hello. Tap to talk." else "$f waves, and comes over. Tap to talk.")
            if (v.stage < SWEET) g.tip("visit", "$f would like to get to know you. Tap to talk, and choose Sit with $f a while. Talk each day, give small presents, and go out together. The Family page in the Journal shows how it's going.") }
    }
    private var glow = 0f

    fun ask(again: Boolean): Dialog {
        fun pick(t: Int, s: String) = s to { q: Game -> q.dialog = null; taste = t; if (t in 1..3 && dear == null) { due = true; q.say("\"Hm,\" they say, and put another log on.") } else if (t == 4) q.say("\"Fair enough,\" they say, and pass you the bread. Nobody will bring it up again."); q.saveRequested = true }
        val l = arrayListOf(pick(1, "I'd like to meet a woman"), pick(2, "I'd like to meet a man"), pick(3, "Anyone, if we got on"), pick(4, "It isn't for me"))
        if (again) l += "Leave it as it is" to { q: Game -> q.dialog = null }
        return Dialog("By the fire", "The fire's low. Somebody clears their throat, and looks at the fire instead of at you.\n\n\"You build for everyone. You feed everyone. We were only wondering whether there's... well. Whether there's anybody. Or whether you'd like there to be.\"\n\n(If you'd like, you can get to know someone, court them, marry, and raise a family. You can change your mind at any time in the Journal, under Family.)", l, 0xFFFFA8B8, must = !again)
    }
    private fun arrive(): Dialog {
        val r = g.rnd; val woman = if (taste == 3) r.nextBoolean() else taste == 1; val names = if (woman) women else setOf("Bram", "Cael", "Dov", "Garrow", "Jory", "Orrin", "Tobin", "Corwin", "Lio", "Quill", "Zeph")
        val used = g.npcs.map { it.name.substringBefore(' ') }; val f = (names - used.toSet()).ifEmpty { names }.random(r); val last = Npcs.name(r).substringAfter(' ')
        val n = Npc("$f $last", Trade.entries.random(r), r.nextInt(1 shl 20), 0, 0, true); n.hutBuilt = true; g.npcs.add(n); g.bump("recruit"); val b = Bond(n.name, n.look); b.since = g.day; bonds += b; b.hearts = 8
        val a = g.camYaw + 0.4f; g.mobs.add(Mob(MobType.SURVIVOR, g.player.x + cos(a) * 5f, g.player.y + 0.3f, g.player.z + sin(a) * 5f).also { it.npc = n; val s = Sense.dry(g.world, it, it.x, it.y, it.z); it.x = s[0]; it.y = s[1]; it.z = s[2]; it.attend = 6f })
        g.sound(Sfx.HEARTS)
        val h = heart(b)
        return Dialog("Somebody new", say("There's a stranger at the well, filling a flask, and getting most of it on {his} boots.\n\n\"Sorry. Is this yours? The well. The town. All of it?\" {He} looks round, and then at you, a moment longer than people usually do. \"I'm ${n.name}. I was only going to stop for water.\"\n\n{He} hasn't left by evening.\n\n(${b.first} is ${h.title}. Talk to {him} each day, find out what {he} likes, and see what happens. The Journal's Family page keeps track.)".replace("{He}", if (woman) "She" else "He"), b.first, woman),
            listOf("Hello" to { q: Game -> q.dialog = null; q.mobs.firstOrNull { it.npc === n }?.let { _ -> q.love.find(n) } }), 0xFFFFA8B8)
    }

    // ------------------------------------------------------------------ talking
    /** What can be said to this person, over and above what anyone might say to them. */
    fun options(m: Mob, n: Npc): List<Pair<String, (Game) -> Unit>> {
        if (taste == 0 && n.recruited && !n.small && n.race == null && g.pop() >= 2 && !g.worlds.away) return listOf("Is there anyone here I might get to know?" to { q: Game -> q.dialog = q.love.ask(true) })
        if (!may(n) && !isDear(n)) return emptyList()
        val b = bond(n); val out = ArrayList<Pair<String, (Game) -> Unit>>(); val d = dear
        if (d != null && !isDear(n)) return emptyList()      // you're with someone
        if (b == null || b.stage < SWEET) { if (taken(n)) return listOf("Sit with ${n.name.substringBefore(' ')} a while" to { q: Game -> q.dialog = Dialog(n.name, say("\"You're kind to ask. There's someone, though. There's been someone for years. {He} snores.\" A smile, not at you exactly. \"You'll find yours.\"".replace("{He}", if (she(n)) "He" else "She"), n.name, she(n)), listOf("I hope so" to { z: Game -> z.dialog = null }), 0xFFFFA8B8) }) }
        out += (if (b?.talked == g.day) "(You've talked today)" else if ((b?.stage ?: 0) >= SWEET) "♥ Sit together a while" else "Sit with ${n.name.substringBefore(' ')} a while") to { q: Game -> if (b?.talked != q.day) talk(m, n) }
        out += (if (b?.gifted == g.day) "(You've given {him} something today)".replace("{him}", if (she(n)) "her" else "him") else "Give something") to { q: Game -> if (b?.gifted != q.day) gifts(m, n) }
        if (b != null && b.stage >= FRIEND) {
            if (out2 != null) out += "Another time, then" to { q: Game -> stopDate(); q.dialog = null } else out += (if (b.walked == g.day) "(You've been out together today)" else "Come out with me") to { q: Game -> if (b.walked != q.day) invite(m, n, b) }
            if (b.stage == FRIEND && b.hearts >= 45) out += "♥ Say how you feel" to { _: Game -> tell(m, n, b) }
            if (b.stage == SWEET && b.hearts >= 80) out += (if (g.inv.count(I.PROMISE_RING) > 0) "♥ Ask {him} to marry you" else "(A Promise Ring, first: craft one, or buy one from a jeweler)").replace("{him}", if (she(n)) "her" else "him") to { q: Game -> if (q.inv.count(I.PROMISE_RING) > 0) propose(n, b) }
            if (b.stage == PROMISED) out += (if (shrine() != null) "♥ Let's have the wedding" else "(The wedding needs a Shrine in ${g.townName()})") to { _: Game -> if (shrine() != null) wedding(n, b) }
            if (b.stage == WED) out += familyChoice(n, b)
        }
        return out
    }
    private fun bondFor(n: Npc) = bond(n) ?: Bond(n.name, n.look).also { it.since = g.day; bonds += it }
    private fun talk(m: Mob, n: Npc) {
        val b = bondFor(n); val h = heart(b); b.talked = g.day; val l = when { b.stage == WED -> h.wed + h.close; b.stage >= SWEET -> h.close + h.warm; b.stage == FRIEND || b.hearts >= 14 -> h.warm + h.early; else -> h.early }
        var line = l[Math.floorMod(g.day + b.look / 7, l.size)]; val know = b.known and 7
        // a little at a time, you find out what {he} likes
        var learn = ""
        if (know != 7) { val k = (0..2).first { know and (1 shl it) == 0 }; b.known = b.known or (1 shl k); learn = when (k) { 0 -> "\n\n(You've learned that ${b.first} loves ${I.name(h.loves[0]).lowercase()}.)"; 1 -> "\n\n(You've learned where ${b.first} would like to be: ${spots[h.spot]}.)"; else -> "\n\n(You've learned what ${b.first} dreams of: ${say(h.dream, b)}.)" } }
        else if (b.hearts > 60 && g.rnd.nextInt(4) == 0) line = "\"I told you what I wanted, once. ${say(h.dream, b).replaceFirstChar { it.uppercase() }}. I still do. I'd just want you in it, now.\""
        m.attend = 4f; add(b, if (b.stage >= SWEET) 4 else 6); hearts(m, 5); g.sound(Sfx.HEARTS, m.x, m.z)
        g.dialog = Dialog(b.name, line + learn, listOf("Back" to { q: Game -> q.dialog = null; q.talkTo(m) }, "See you soon" to { q: Game -> q.dialog = null }), 0xFFFFA8B8)
    }
    /** 2 loved, 1 liked, 0 politely received, -1 not that. */
    fun likes(b: Bond, id: Int): Int { val h = heart(b); return if (id in h.loves) 2 else if (id in h.likes || id == I.PROMISE_RING || id == I.BOUQUET || id == I.VERSES || id == I.HONEYCAKE) 1 else if (I.def(id).kind == Kind.FOOD && id != I.RAW_MEAT && id != I.RAW_FISH || id == I.CLOTH || id == I.FUR || id == I.GLIMMER_RING) 0 else -1 }
    private fun gifts(m: Mob, n: Npc) {
        val b = bondFor(n); val l = (0 until g.inv.size).filter { g.inv.counts[it] > 0 }.map { g.inv.ids[it] }.distinct().filter { likes(b, it) >= 0 && it != I.PROMISE_RING }.sortedByDescending { likes(b, it) * 10 + (if (it == I.BOUQUET || it == I.HONEYCAKE || it == I.VERSES) 5 else 0) }.take(9)
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val knows = b.known and 1 != 0
        for (id in l) opts += (I.name(id) + (if (knows && id == heart(b).loves[0]) "  ♥" else "")) to { q: Game -> give(m, n, id) }
        opts += "Not today" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("Something for ${b.first}", if (l.isEmpty()) "You go through your pack. It's mostly rocks.\n\n(Flowers, food and small lovely things make good presents. A florist, a baker or a bookshop will have something.)" else "You go through your pack, as if you'd only just thought of it.", opts, 0xFFFFA8B8)
    }
    private fun give(m: Mob, n: Npc, id: Int) {
        val b = bondFor(n); if (!g.inv.remove(id, 1)) { g.dialog = null; return }; b.gifted = g.day; val k = likes(b, id); val f = b.first; val she = sheIs(b)
        val t = when (k) { 2 -> listOf("{n} doesn't say anything at all, for once. {He} turns it over, and over again.\n\n\"How did you know?\"", "\"Oh,\" says {n}. And then, much later, in the middle of something else entirely: \"Oh.\"", "{n} laughs out loud, and looks round for somebody to show, and there's only you, and {he} shows you.").random(g.rnd)
            1 -> listOf("\"For me? Is it a day? It isn't a day. Thank you.\"", "{n} puts it somewhere safe at once, and then takes it out again to look at it.").random(g.rnd)
            else -> "\"That's... thank you. That's very practical.\" {He} means it kindly. {He} does use it." }.replace("{He}", if (she) "She" else "He")
        m.attend = 4f; hearts(m, 4 + k * 5); g.sound(if (k == 2) Sfx.QUEST else Sfx.HEARTS, m.x, m.z); add(b, when (k) { 2 -> 9; 1 -> 5; else -> 2 }); g.bump("love_gift")
        g.dialog = Dialog(f, say(t, b), listOf("You're welcome" to { q: Game -> q.dialog = null }), 0xFFFFA8B8)
    }
    private fun hearts(m: Mob, n: Int) { for (k in 0 until n) g.particles.add(Particle(m.x + g.rnd.nextFloat() * 0.8f - 0.4f, m.y + 1.5f + g.rnd.nextFloat() * 0.5f, m.z + g.rnd.nextFloat() * 0.8f - 0.4f, g.rnd.nextFloat() * 0.6f - 0.3f, 0.8f + g.rnd.nextFloat() * 0.6f, g.rnd.nextFloat() * 0.6f - 0.3f, 1.4f, if (k % 2 == 0) 0xFFFF7A9A.toInt() else 0xFFFFC0D0.toInt(), 0.075f, -0.3f, true)) }

    // ------------------------------------------------------------------ going out
    private var out2: Bond? = null; private var with: Npc? = null; private var still = 0f; private var before = false
    /** Out with somebody: who, for as long as it lasts. */
    val date: Npc? get() = with
    fun line(): String? { val b = out2 ?: return null; return if (b.known and 2 != 0) "♥ Out with ${b.first}, who'd like to be ${spots[heart(b).spot]}" else "♥ Out with ${b.first}. Try stars, water, blossom, a high place" }
    private fun invite(m: Mob, n: Npc, b: Bond) {
        val h = heart(b); val sure = b.known and 2 != 0
        g.dialog = Dialog(b.first, say(listOf("\"Now? All right. Wait. My other boots. No. These are fine. Now.\"", "\"I thought you'd never ask. I thought I was going to have to ask, and I'd practiced, and it was going very badly.\"", "\"Where to? No. Don't say. Just walk, and I'll keep up.\"")[Math.floorMod(g.day + b.look, 3)], b) + "\n\n(${b.first} comes along with you. Go somewhere lovely and stand still together for a moment. ${if (sure) "What ${if (sheIs(b)) "she" else "he"}'d like best is to be ${spots[h.spot]}." else "Under the stars, by the water, among blossom, somewhere high, in a tavern, in a forest: see what suits."} Flying counts. So does the train.)",
            listOf("Shall we?" to { q: Game -> q.dialog = null; out2 = b; with = n; before = n.following; n.following = true; b.walked = q.day; still = 0f }, "Some other time" to { q: Game -> q.dialog = null }), 0xFFFFA8B8)
    }
    private fun stopDate() { val n = with; if (n != null && !before) { if (n.home != 0L) g.towns.sendBack(n) else n.following = false }; out2 = null; with = null }
    /** What kind of place this is, for two people with nothing else to do: an index into [spots], or -1. */
    fun place(want: Int): Int {
        if (g.space.active) return if (want == 3) 3 else 0
        val p = g.player; val x = floor(p.x).toInt(); val z = floor(p.z).toInt(); val ok = HashSet<Int>()
        g.frontier.aboard?.let { ok += 0; if (it.has(Fitting.INN)) ok += 4; if (it.has(Fitting.GARDEN)) ok += 2 }; if (g.rail.riding) ok += 4; if (g.aloft && (g.craft.y - g.world.surfaceY(x, z) > 9f)) ok += 3
        if (g.underground || g.deep.active) return -1
        val open = g.world.surfaceY(x, z) <= p.y + 1f; if (g.isNight && open && g.weatherAmt < 0.4f) ok += 0
        if (p.y > 62f && open) ok += 3
        val bio = g.landHere(); if (bio == Biome.BLOSSOM) ok += 2; if (bio == Biome.FOREST && !g.atCamp()) ok += 5
        // other worlds have their own ideas about gardens, and forests
        when (g.worlds.planet?.kind) { com.spyderrex.sigilwild.engine.WorldKind.FUNGAL, com.spyderrex.sigilwild.engine.WorldKind.WATCHER -> ok += 5; com.spyderrex.sigilwild.engine.WorldKind.CRYSTAL -> ok += 2; com.spyderrex.sigilwild.engine.WorldKind.ISLES -> { ok += 3; ok += 2 }; com.spyderrex.sigilwild.engine.WorldKind.DUST -> ok += 0; else -> {} }
        if (g.sea.sailing) ok += 1
        val here = g.buildingAt(x, z)?.plan ?: g.buildings.firstOrNull { g.dist2(it.cx, it.cz, p.x, p.z) < 49f && (it.plan == Plan.TAVERN || it.plan == Plan.PARK) }?.plan
        if (here == Plan.TAVERN) ok += 4; if (here == Plan.PARK) ok += 2; if (here == Plan.CLOCKTOWER || here == Plan.OBSERVATORY && p.y > (g.homeY + 5)) ok += 3
        for (dz in -4..4 step 2) for (dx in -4..4 step 2) if (g.world.waterY(x + dx, z + dz) > 0 && g.world.waterY(x + dx * 2, z + dz * 2) > 0) { ok += 1; break }
        return if (want in ok) want else ok.firstOrNull() ?: -1
    }
    private var placeT = 0f; private var at = -1
    /** Out together, a very long way out. */
    fun adrift(dt: Float) { if (out2 != null && with != null) dating(dt) }
    private fun dating(dt: Float) {
        val b = out2 ?: return; val n = with ?: return
        if (!n.following || g.dead || n !in g.npcs) { stopDate(); return }
        val m = g.mobs.firstOrNull { it.npc === n && !it.dead }; val moving = g.riders.way != Riders.Way.FOOT; val near = moving || m != null && m.distTo(g.player) < 6f
        placeT -= dt; if (placeT <= 0f) { placeT = 0.5f; at = place(heart(b).spot) }
        val calm = moving || sqrt(g.player.vx * g.player.vx + g.player.vz * g.player.vz) < 0.6f
        still = if (at >= 0 && near && calm && g.dialog == null) still + dt else 0f
        if (still > 3f) { still = 0f; val best = at == heart(b).spot; val new = b.seen and (1 shl at) == 0; b.seen = b.seen or (1 shl at); if (best) b.known = b.known or 2
            add(b, (if (best) 14 else 9) + (if (new) 3 else 0)); g.bump("dates"); m?.let { hearts(it, 16) }; g.sound(Sfx.QUEST)
            g.dialog = Dialog("You and ${b.first}", say(dates[at][if (new) 0 else Math.floorMod(g.day, 2)], b) + (if (best) "\n\n(This is exactly where ${b.first} wanted to be.)" else ""), listOf("Walk home together" to { q: Game -> q.dialog = null; stopDate() }), 0xFFFFA8B8) }
    }

    // ------------------------------------------------------------------ saying so
    private fun tell(m: Mob, n: Npc, b: Bond) {
        b.stage = SWEET; hearts(m, 24); g.sound(Sfx.LEVEL); g.bump("sweetheart"); g.gainXp(20); g.saveRequested = true
        g.dialog = Dialog("You and ${b.first}", say("You'd worked out what to say. It had a beginning, and a middle. What comes out is mostly the end.\n\n{n} looks at you for a long moment.\n\n\"I've known since the ${listOf("business with the ladder", "day it rained", "soup", "time you got lost in your own town")[Math.floorMod(b.look, 4)]},\" {he} says. \"I was wondering when you'd catch up.\"\n\nAnd then {he} kisses you on the cheek, quite quickly, and goes the wrong way home, and has to come back past you, and neither of you mentions it.\n\n(You and {n} are together now.)", b), listOf("Goodnight, ${b.first}" to { q: Game -> q.dialog = null }), 0xFFFFA8B8)
    }
    private fun propose(n: Npc, b: Bond) {
        g.inv.remove(I.PROMISE_RING, 1); b.stage = PROMISED; g.sound(Sfx.LEVEL); g.gainXp(40); g.saveRequested = true; g.mobs.firstOrNull { it.npc === n }?.let { hearts(it, 30) }
        g.dialog = Dialog("The question", say("You'd meant to do it somewhere better. You'd meant to do it with cleaner hands. You hold out the ring, and the words go off somewhere without you.\n\n\"Is that,\" says {n}. \"Are you.\"\n\nYou nod. It seems to cover it.\n\n\"Yes,\" says {n}. \"Yes. Obviously yes. Give it here before you drop it.\"\n\n(You're going to be married. ${if (shrine() != null) "When you're both ready, tell {him} it's time for the wedding: it'll be at the Shrine." else "The wedding will be at the Shrine. ${g.townName()} doesn't have one yet: you'll find it in Build."})", b), listOf(say("{He} said yes!", b) to { q: Game -> q.dialog = null }), 0xFFFFA8B8)
    }
    private fun shrine() = g.buildings.firstOrNull { it.plan == Plan.SHRINE && it.done }
    private var petals = 0f; private var party = 0f
    /** The music plays on for a while after the vows. */
    val wedding get() = party > 0f
    private fun wedding(n: Npc, b: Bond) {
        val s = shrine() ?: return; val f = g.travel.front(s, 2.2f); val p = g.player; val yaw = atan2(s.cz - f[2], s.cx - f[0]); g.leaveMount(); p.x = f[0]; p.y = f[1]; p.z = f[2]; p.yaw = yaw; g.camYaw = yaw + 0.5f; g.camPitch = -0.15f; var k = 0; while (!p.free(g.world, p.x, p.y, p.z) && k++ < 12) p.y += 1f
        // everyone comes
        val c = cos(yaw); val d = sin(yaw); var i = 0
        for (q in g.mobs.toList()) { val o = q.npc ?: continue; if (q.dead || !o.recruited) continue
            if (o === n) { q.x = p.x - d * 1.1f; q.z = p.z + c * 1.1f; q.y = p.y; q.yaw = yaw } else { val row = i / 8; val col = i % 8 - 3.5f; q.x = p.x - c * (3f + row * 1.3f) - d * col * 1.2f; q.z = p.z - d * (3f + row * 1.3f) + c * col * 1.2f; q.y = p.y; q.yaw = yaw; i++ }
            q.y = g.world.surfaceY(floor(q.x).toInt(), floor(q.z).toInt()) + 1f; q.settle(); q.attend = 40f }
        b.stage = WED; b.wedDay = g.day; b.hearts = 100; petals = 14f; party = 100f; for (i in 0..5) g.score.later(i * 1.3f, Sfx.BELL, 1f + (i % 3) * 0.12f, 0.7f); g.score.later(1f, Sfx.CHEER, 1f, 0.8f); g.gainXp(100); g.bump("wed"); g.saveRequested = true; b.morning = g.day
        g.give(I.HONEYCAKE, 6); g.give(I.BOUQUET, 1); val h = heart(b)
        g.reading = say("THE WEDDING OF YOU AND ${b.first.uppercase()}\n\nIt's the whole town, and then some people nobody knows, who turn out to have heard there was cake.\n\nSomebody has hung lanterns. Somebody else has hung them again, higher. The mystic ties a thread around your two wrists, loosely, the way you'd tie a boat you trusted.\n\n${h.vow}\n\nYou say yours. It's shorter than you planned. It's enough.\n\nThe thread doesn't break when you let go. It just isn't a thing you can see any more.\n\nThere's dancing. There's a speech that goes on too long, and a dog, and an argument about whether the sun is coming up or going down. It's coming up.\n\n({n} is your ${if (sheIs(b)) "wife" else "husband"} now. ${if (home() == null) "Build a Family House, and it's where you'll live. " else ""}{n} can come with you anywhere without taking up a place in your party, and will have something for you each morning. When you'd both like children, talk to {him}.)", b)
    }

    // ------------------------------------------------------------------ a family
    fun home(): Building? = g.buildings.firstOrNull { it.plan == Plan.HOMESTEAD && it.done }
    /** Days until a cradle is filled, or a knock comes at the door: 0 nothing is on its way. */
    private var coming = 0; private var knock = false; private var naming: Kid? = null; private var letter: Dialog? = null
    val expecting get() = coming > 0
    private fun familyChoice(n: Npc, b: Bond): List<Pair<String, (Game) -> Unit>> {
        val f = b.first; if (coming > 0) return listOf("(${if (knock) "A child is on the way to you" else "The thread is in the cradle"}: ${coming} day${if (coming > 1) "s" else ""})" to { _: Game -> })
        if (kids.count { !it.grown } >= 4) return listOf("(Four children at home is a full table)" to { _: Game -> })
        return listOf("♥ Shall we have a child?" to { q: Game ->
            if (home() == null) q.dialog = Dialog(f, say("\"I'd like that. I'd like that very much. But not in here, with the draft, and the goose.\"\n\n(Build a Family House in ${q.townName()} first. It's in Build.)", b), listOf("I'll build it" to { z: Game -> z.dialog = null; z.buildFocus = Plan.HOMESTEAD; z.openBuild = true }, "Soon" to { z: Game -> z.dialog = null }), 0xFFFFA8B8)
            else q.dialog = Dialog(f, say("{n} is quiet for so long that you start to take it back.\n\n\"No,\" {he} says. \"Yes. I was just looking at them. All of them, at once. How many are there?\"\n\nThere are two ways it's done, here. You can braid a thread together at the Shrine, and leave it in a cradle, and wait. Or you can put a lamp in the window, and there will be a child somewhere who has been looking for one.", b),
                listOf("Braid a thread together" to { z: Game -> z.dialog = null; coming = 3; knock = false; z.sound(Sfx.QUEST); z.reading = say("You each bring a thread. {n}'s is from the hem of something {he}'s had since before you. Yours is from your pack strap, because you forgot until this morning.\n\nIt takes all evening to braid. You have to keep starting again. In the end it's a crooked, serious little thing, about as long as a hand, and you lay it in the cradle under a blanket, and neither of you can stop going to look at it.\n\n(Three days.)", b); z.saveRequested = true },
                    "Put a lamp in the window" to { z: Game -> z.dialog = null; coming = 2; knock = true; z.sound(Sfx.QUEST); z.reading = say("You trim the wick, and fill it, and set it on the sill where it can be seen from the road.\n\n\"Leave the door on the latch,\" says {n}.\n\nYou already have.\n\n(Two days.)", b); z.saveRequested = true },
                    "Let's wait a while" to { z: Game -> z.dialog = null }), 0xFFFFA8B8) })
    }
    fun age(k: Kid) = g.day - k.born
    fun stage(k: Kid) = age(k).let { if (it < BABY) 0 else if (it < CHILD) 1 else if (it < YOUTH) 2 else 3 }
    val stageName = listOf("a baby", "a child", "nearly grown", "grown")
    private fun born() {
        val girl = g.rnd.nextBoolean(); val b = spouse; val look = g.rnd.nextInt(1 shl 19); val skin = b?.look?.rem(5) ?: 0
        val n = Npc("Little one", Trade.FORAGER, look - look % 5 + skin, 0, 0, true); n.hutBuilt = true; n.home = 0L; val k = Kid(n, girl, g.day - (if (knock) BABY + 1 else 0), knock); naming = k; knock = false
    }
    private fun name(k: Kid): Dialog {
        val used = kids.map { it.first }; val l = (if (k.girl) girls else boys).filter { it !in used }.shuffled(Random(k.npc.look)).take(6); val she = k.girl; val f = spouse?.first ?: "Everyone"
        val opts = l.map { nm -> nm to { q: Game -> q.dialog = null; naming = null; val n = Npc(nm, k.npc.trade, k.npc.look, 0, 0, true); n.hutBuilt = true; val c = Kid(n, k.girl, k.born, k.taken); kids += c; q.sound(Sfx.LEVEL); q.score.later(2.4f, Sfx.BABY); q.gainXp(40); q.bump("children"); q.saveRequested = true; q.say("Welcome home, $nm.") } }
        return Dialog(if (k.taken) "A knock at the door" else "The cradle", say(if (k.taken) "It's very late, and it's hardly a knock at all. There's a ${if (she) "girl" else "boy"} on the step, with a bundle, and a look of having practiced something to say and lost it on the way.\n\n\"There was a light,\" {he} says.\n\n\"Yes,\" says {n}, and holds the door wider. \"It's yours.\"\n\n{He} never had a name that anybody used.".replace("{He}", if (she) "She" else "He").replace("{n}", f)
            else "You're both asleep when it happens, naturally, after three days of looking.\n\nWhat wakes you is a small, furious, entirely new noise. The blanket's moving. There's a hand. It's the size of a coin, and it has hold of the end of the thread, and it does not mean to let go.\n\n\"Oh,\" says {n}. \"It's a ${if (she) "girl" else "boy"}. Oh, hello. Hello. We've been waiting for you.\"".replace("{n}", f), f, she) + "\n\nWhat will you call ${if (she) "her" else "him"}?", opts, 0xFFFFC8A0, must = true)
    }

    // ------------------------------------------------------------------ days going by
    fun dawn() {
        if (coming > 0) { coming--; if (coming == 0) born() }
        val b = spouse; val n = b?.let { npc(it) }
        for (k in kids) if (!k.grown) { val a = age(k); if (g.buildings.any { it.plan == Plan.SCHOOL && it.done } && stage(k) in 1..2) k.lessons++
            if (a == BABY) letter = Dialog(k.first, "${k.first} got up this morning, looked at the far side of the room, and simply went there. On foot.\n\nNothing in the house is safe now. It's wonderful.", listOf("Look at you" to { q: Game -> q.dialog = null }), 0xFFFFC8A0)
            else if (a == CHILD) letter = Dialog(k.first, "${k.first} is as tall as the well. ${if (k.girl) "She" else "He"} has opinions now, and a favorite hat, and wants to know what's over that hill.", listOf("So did I" to { q: Game -> q.dialog = null }), 0xFFFFC8A0)
            else if (a >= YOUTH) grow(k) }
        if (b != null && b.wedDay >= 0 && g.day > b.wedDay && (g.day - b.wedDay) % 30 == 0) letter = Dialog("A year, near enough", "${b.first} has counted. It's been ${g.day - b.wedDay} days.\n\n\"I got you this. It's not much. It's a cake. It was a bigger cake.\"", listOf("Happy anniversary, ${b.first}" to { q: Game -> q.dialog = null; q.give(I.HONEYCAKE, 2); q.blessT = max(q.blessT, 300f) }), 0xFFFFA8B8)
    }
    private fun grow(k: Kid) {
        k.grown = true; val t = if (k.lessons >= 10) listOf(Trade.MYSTIC, Trade.SMITH, Trade.MASON).random(g.rnd) else Trade.entries.random(g.rnd); val n = k.npc; n.trade = t; n.home = 0L; g.mobs.removeAll { it.npc === n }; g.npcs.add(n); g.bump("grown"); g.gainXp(60); g.sound(Sfx.LEVEL)
        letter = Dialog("${k.first}, grown", "It happened while you were looking straight at ${if (k.girl) "her" else "him"}.\n\n${k.first} is ${g.towns.article(t.title.lowercase())} now${if (k.lessons >= 10) ", and a good one: all those mornings at school" else ""}. ${if (k.girl) "She" else "He"} has a door of ${if (k.girl) "her" else "his"} own, down the street, and a key to yours, and still comes for supper.\n\n(${k.first} lives and works in ${g.townName()} now, and can travel with you.)", listOf("I'm proud of you" to { q: Game -> q.dialog = null; q.give(I.HONEYCAKE, 1) }), 0xFFFFC8A0)
    }
    /** Something wrapped up, by the door. */
    private fun morning() {
        val b = spouse ?: return; if (b.morning == g.day || g.isNight || !g.atCamp()) return; val n = npc(b) ?: return; val m = g.mobs.firstOrNull { it.npc === n && !it.dead } ?: return; if (m.distTo(g.player) > 7f) return
        b.morning = g.day; val gift = listOf(I.HONEYCAKE to 1, I.STEW to 2, I.HEAL_DRAUGHT to 1, I.BREAD to 3, I.MANA_TONIC to 1)[Math.floorMod(g.day + b.look, 5)]; g.blessT = max(g.blessT, 120f); hearts(m, 6); m.attend = 3f
        g.say(say("{n} kisses you on the cheek and puts something warm in your pack.", b)); g.give(gift.first, gift.second)
    }

    // ------------------------------------------------------------------ children, underfoot
    private var tick = 1f; private var morn = -1
    fun step(dt: Float) {
        dating(dt); if (g.day != morn) { if (morn >= 0 || taste in 1..3) look(); morn = g.day }
        glow -= dt; if (glow <= 0f && closest.isNotEmpty()) { glow = 1.1f; for (m in g.mobs) if (m.type == MobType.SURVIVOR && !m.dead && close(m.npc) && m.distTo(g.player) < 26f) g.particles.add(Particle(m.x, m.y + 2.25f, m.z, 0f, 0.35f, 0f, 1.1f, 0xFFFF7A9A.toInt(), 0.085f, 0f, true)) }
        if (party > 0f) party -= dt
        if (petals > 0f) { petals -= dt; if (g.rnd.nextFloat() < dt * 30f) g.particles.add(Particle(g.player.x + g.rnd.nextFloat() * 10 - 5, g.player.y + 5f, g.player.z + g.rnd.nextFloat() * 10 - 5, g.rnd.nextFloat() - 0.5f, -0.6f, g.rnd.nextFloat() - 0.5f, 4f, if (g.rnd.nextBoolean()) 0xFFF2B4CC.toInt() else 0xFFFFF0F4.toInt(), 0.08f, 0.5f)) }
        tick -= dt; if (tick > 0f) return; tick = 0.6f; gather(); seeking()
        if (!g.hasHome || g.deep.active || g.underground) return
        visit()
        morning(); val h = home(); if (kids.isEmpty()) return
        val hx = h?.cx ?: (g.homeX + 0.5f); val hz = h?.cz ?: (g.homeZ + 0.5f); val near = g.atCamp() && g.dist2(hx, hz, g.player.x, g.player.z) < 80f * 80f && kidsLiveHere()
        for (k in kids) { if (k.grown) continue; val s = stage(k); var m = g.mobs.firstOrNull { it.npc === k.npc && !it.dead }
            if (s == 0 || !near) { if (m != null) { m.dead = true; m.deathT = 0.79f }; continue }
            if (m == null) { val a = g.rnd.nextFloat() * 6.28f; if (!g.world.ready(floor(hx).toInt(), floor(hz).toInt())) continue; m = Mob(MobType.SURVIVOR, hx + cos(a) * 5f, 0f, hz + sin(a) * 5f); m.y = g.world.surfaceY(floor(m.x).toInt(), floor(m.z).toInt()) + 1f; val q = Sense.dry(g.world, m, m.x, m.y, m.z); m.x = q[0]; m.y = q[1]; m.z = q[2]; m.npc = k.npc; g.mobs.add(m) }
            m.build = if (s == 1) 0.62f else 0.84f; m.hp = m.maxHp
            if (g.rnd.nextFloat() > 0.2f) continue
            // to school in the morning, underfoot in the afternoon, and in by dark
            val hr = g.time; val school = g.buildings.firstOrNull { it.plan == Plan.SCHOOL && it.done }; val park = g.buildings.firstOrNull { it.plan == Plan.PARK && it.done }; val a = g.rnd.nextFloat() * 6.28f
            val (tx, tz, r) = when { g.isNight -> Triple(hx, hz, 1f); hr < 0.22f && school != null -> Triple(school.cx, school.cz, 2f); m.distTo(g.player) < 14f && g.rnd.nextFloat() < 0.45f -> Triple(g.player.x, g.player.z, 2.5f); park != null && g.rnd.nextFloat() < 0.5f -> Triple(park.cx, park.cz, 4f); else -> Triple(hx, hz, 9f) }
            val gx = tx + cos(a) * r; val gz = tz + sin(a) * r; if (Sense.ground(g.world, gx, gz)) { m.goalX = gx; m.goalZ = gz; m.goalR = 1f; m.hasGoal = true }; if (m.noWay > 4f) { m.hasGoal = false; m.noWay = 0f } }
    }
    /** Your children live where your Family House is, or in your main town if there isn't one yet. */
    private fun kidsLiveHere() = home() != null || !g.worlds.away && g.towns.isMain(null) && g.towns.others.none { t -> t.buildings.any { it.plan == Plan.HOMESTEAD } }
    fun kid(n: Npc?) = if (n == null) null else kids.firstOrNull { it.npc === n && !it.grown }
    fun kidTalk(m: Mob, k: Kid) {
        val s = stage(k); val she = k.girl; val opts = ArrayList<Pair<String, (Game) -> Unit>>(); m.attend = 4f
        val lines = if (s == 1) listOf("\"I found a rock. It's the best one. You can hold it, but only for a bit.\"", "\"Did you know that if you spin round the whole world falls over? I've checked.\"", "\"I'm not muddy. This is what color I am now.\"", "\"When I'm big I'm going to have a skimmer, and a goose, and the goose will drive.\"", "\"Why is the sky up there? Who put it? Did they use a ladder?\"")
            else listOf("\"I can do it myself. I'm nearly done doing it myself. Could you hold this?\"", "\"I went as far as the last fence today. And a bit past. I'm only telling you because I came back.\"", "\"Everyone says I've got your walk. I don't know what's wrong with my walk.\"", "\"Do you ever think about the stars, and then get a sort of falling-up feeling? No? Fine. Me neither.\"")
        opts += (if (k.played == g.day) "(You've played today)" else if (s == 1) "Play a game" else "Spend an hour together") to { q: Game -> if (k.played != q.day) { k.played = q.day; k.fond = min(100, k.fond + 6); hearts(m, 8); q.sound(Sfx.GIGGLE, m.x, m.z); q.gainXp(4)
            q.dialog = Dialog(k.first, say((if (s == 1) listOf("You're a monster. Then you're a horse. Then you're a different monster, who is friends with the first one. {n} is very strict about the rules, and changes them every minute.", "Hide and seek. {n} hides in the same place every time, and you look everywhere else first.", "You build a tower out of kindling. {n} knocks it down. This, it turns out, was the game.") else listOf("You walk out along the wall and back, not talking about much. At the end {n} says, \"That was good,\" and goes in before you can answer.", "You show {him} how to sharpen a blade. {He} shows you three things you've been doing wrong with your boots.".replace("{He}", if (she) "She" else "He"))).random(q.rnd), k.first, she), listOf("Again tomorrow" to { z: Game -> z.dialog = null; keepsake(k) }), 0xFFFFC8A0) } }
        val treat = listOf(I.TOY, I.HONEYCAKE, I.BREAD, I.DUSKBERRY).firstOrNull { g.inv.count(it) > 0 }
        if (treat != null) opts += (if (k.fed == g.day) "(${if (she) "She" else "He"}'s had a treat today)" else "Give ${if (she) "her" else "him"} ${g.towns.article(I.name(treat).lowercase())}") to { q: Game -> if (k.fed != q.day && q.inv.remove(treat, 1)) { k.fed = q.day; k.fond = min(100, k.fond + (if (treat == I.TOY) 14 else 5)); hearts(m, 10); q.sound(Sfx.GIGGLE, m.x, m.z); q.dialog = Dialog(k.first, say(if (treat == I.TOY) "{n} doesn't say thank you. {He} holds it against {his} chest with both arms, and walks away very carefully, as if it might be asked for back.".replace("{He}", if (she) "She" else "He") else "It's gone before you've finished handing it over.\n\n\"What?\" says {n}, with {his} mouth full.", k.first, she), listOf("Off you go" to { z: Game -> z.dialog = null }), 0xFFFFC8A0) } }
        opts += "Be good" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("${k.first}, ${stageName[s]}", lines[Math.floorMod(g.day + k.npc.look, lines.size)] + "\n\n(${many(age(k), "day")} old. " + (if (s == 1) "In ${many(max(1, CHILD - age(k)), "day")} ${if (she) "she" else "he"}'ll be nearly grown." else "In ${many(max(1, YOUTH - age(k)), "day")} ${if (she) "she" else "he"}'ll be grown.") + (if (k.lessons > 0) " ${many(k.lessons, "morning")} at school." else if (g.buildings.none { it.plan == Plan.SCHOOL }) " There's no school here yet." else "") + ")", opts, 0xFFFFC8A0)
    }
    private fun keepsake(k: Kid) { if (g.rnd.nextFloat() > 0.45f) return; val (id, n, s) = listOf(Triple(I.GLIMMER, 1, "a glowing stone"), Triple(B.FLOWER_RED, 2, "some flowers, mostly stalks"), Triple(I.FEATHER, 2, "two very good feathers"), Triple(I.SEEDS, 3, "a fistful of seeds"), Triple(I.SILVER, 3, "three coins, and won't say from where")).random(g.rnd); g.say("${k.first} gives you $s."); g.give(id, n) }

    /** It doesn't always last. */
    fun part() { val b = dear ?: return; if (with != null) stopDate(); val was = b.stage; b.stage = FRIEND; b.hearts = 25; npc(b)?.let { if (it.following) { if (it.home != 0L) g.towns.sendBack(it) else it.following = false } }
        g.dialog = Dialog("You and ${b.first}", "It takes a long time to say, and you both say it badly, and nobody is angry.\n\n\"We'll be all right,\" says ${b.first}. \"Not today. But we'll be all right.\"" + (if (was == WED && kids.any { !it.grown }) "\n\nThe children will have two doors to run in and out of." else ""), listOf("I'm sorry" to { q: Game -> q.dialog = null }), 0xFFB8A8B0); g.saveRequested = true }
    /** Where the cradle stands, and whether there's anyone in it yet. */
    fun cradle(): FloatArray? { val h = home() ?: return null; val baby = kids.any { !it.grown && stage(it) == 0 }; if (!baby && !(coming > 0 && !knock) || g.worlds.away && !baby) return null; val q = h.plan.rotate(2, 2, h.rot); return floatArrayOf(h.x + q.first + 0.5f, h.y + 4f, h.z + q.second + 0.5f, if (baby) 1f else 0f) }
    /** What to do next, said plainly. */
    fun next(): String { val b = dear ?: friends().firstOrNull(); if (taste == 4) return "You've said it isn't for you. That's your business, and nobody will bring it up."; if (taste == 0) return "Say who you'd like to meet, below. Then somebody will come to town."
        if (b == null) return if (due) "Somebody's on the way. Go home, and be there when they arrive." else "Talk to people in your towns. Sit with someone a while, and see how you get on."; val him = if (sheIs(b)) "her" else "him"
        return when { b.stage < FRIEND -> "Sit with ${b.first} each day, and bring $him something ${if (b.known and 1 != 0) "($him loves ${I.name(heart(b).loves[0]).lowercase()})".replace("(her loves", "(she loves").replace("(him loves", "(he loves") else "small and lovely"}."; b.stage == FRIEND && b.hearts < 45 -> "Ask ${b.first} to come out with you: ${if (b.known and 2 != 0) spots[heart(b).spot] else "stars, water, blossom, a high place"}."; b.stage == FRIEND -> "You could tell ${b.first} how you feel."
            b.stage == SWEET && b.hearts < 80 -> "Keep going out together, and talking, and bringing $him things."; b.stage == SWEET -> if (g.inv.count(I.PROMISE_RING) > 0) "You have the ring. You could ask." else "A Promise Ring: craft one at a workbench, or buy one from a jeweler."; b.stage == PROMISED -> if (shrine() == null) "The wedding needs a Shrine." else "Tell ${b.first} it's time for the wedding."
            home() == null && g.towns.others.none { t -> t.buildings.any { it.plan == Plan.HOMESTEAD } } -> "Build a Family House. It's where you'll live."; coming > 0 -> "Someone is on the way. $coming day${if (coming > 1) "s" else ""}."; kids.isEmpty() -> "If you'd both like children, talk to ${b.first}."; else -> "They're all here. Go home for supper." } }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) {
        o.writeInt(1); o.writeInt(taste); o.writeInt(coming); o.writeBoolean(knock); o.writeBoolean(due); val l = bonds.toList(); o.writeInt(l.size)
        for (b in l) { o.writeUTF(b.name); for (v in intArrayOf(b.look, b.hearts, b.stage, b.talked, b.gifted, b.walked, b.seen, b.known, b.since, b.wedDay, b.morning)) o.writeInt(v) }
        val ks = kids.toList() + listOfNotNull(naming); o.writeInt(ks.size); for (k in ks) { o.writeBoolean(k === naming); o.writeUTF(k.npc.name); o.writeInt(k.npc.look); o.writeInt(k.npc.trade.ordinal); o.writeBoolean(k.girl); o.writeInt(k.born); o.writeBoolean(k.taken); for (v in intArrayOf(k.fond, k.played, k.fed, k.lessons)) o.writeInt(v); o.writeBoolean(k.grown) }
    }
    fun read(i: DataInputStream) {
        i.readInt(); taste = i.readInt(); coming = i.readInt(); knock = i.readBoolean(); due = i.readBoolean()
        repeat(i.readInt()) { val b = Bond(i.readUTF(), i.readInt()); b.hearts = i.readInt(); b.stage = i.readInt(); b.talked = i.readInt(); b.gifted = i.readInt(); b.walked = i.readInt(); b.seen = i.readInt(); b.known = i.readInt(); b.since = i.readInt(); b.wedDay = i.readInt(); b.morning = i.readInt(); bonds += b }
        repeat(i.readInt()) { val unnamed = i.readBoolean(); val nm = i.readUTF(); val lk = i.readInt(); val t = Trade.entries[i.readInt().coerceIn(0, Trade.entries.size - 1)]; val girl = i.readBoolean(); val born = i.readInt(); val tk = i.readBoolean(); val v = IntArray(4) { _ -> i.readInt() }; val gr = i.readBoolean()
            val n = (if (gr) (g.npcs + g.towns.others.flatMap { it.npcs }).firstOrNull { it.name == nm && it.look == lk } else null) ?: Npc(nm, t, lk, 0, 0, true).also { it.hutBuilt = true }; val k = Kid(n, girl, born, tk); k.fond = v[0]; k.played = v[1]; k.fed = v[2]; k.lessons = v[3]; k.grown = gr; if (unnamed) naming = k else kids += k }
    }
}
