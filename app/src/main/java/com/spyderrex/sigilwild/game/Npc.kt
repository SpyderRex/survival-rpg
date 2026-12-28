package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.random.Random

/** What a survivor does once they live at your Hearth. */
enum class Trade(val title: String, val desc: String, val road: String) {
    FORAGER("Forager", "Gathers fiber, berries, glowcaps and wood each day.", "finds extra when you gather."),
    HUNTER("Hunter", "Brings back meat, hide and feathers each day, and fights beside you.", "shoots arrows at whatever threatens you."),
    SMITH("Smith", "Repairs all your gear once a day, and smelts a little iron.", "keeps your edges keen: you hit 10% harder."),
    COOK("Cook", "Cooks hot meals each day: stew, roast meat, grilled fish.", "feeds you once a day when you go hungry."),
    GUARD("Warden of the Hearth", "Patrols your home and cuts down anything unraveled that comes near.", "stands between you and harm: blows land 18% softer."),
    MYSTIC("Mystic", "Gathers glimmer and brews drafts, and blesses you once a day.", "heals you when you're hurt."),
    MASON("Mason", "Quarries stone and fires bricks for your building each day.", "builds you up: blows land 10% softer."),
}

/** A person (or something like one) in the world, with a name and a mind of their own. */
class Npc(
    val name: String,
    var trade: Trade,
    val look: Int,
    var wantId: Int, var wantN: Int,
    var recruited: Boolean = false,
) {
    /** Which people they belong to, if not yours. */
    val race: com.spyderrex.sigilwild.engine.Race? get() = com.spyderrex.sigilwild.engine.Race.entries.getOrNull((look ushr 24) - 1)
    /** Or which of the peoples who live under the hills (see [Caves]). */
    val cave: Int get() = Caves.kindOf(look)
    var hutBuilt = false
    var following = false
    var lastWorkDay = 0
    var lastServiceDay = 0
    var talks = 0
    /** The town of yours they belong to, while they travel with you somewhere else (0: the one you're in). */
    var home = 0L
    /** The free town they live in, if they aren't yours. */
    var town = 0L
    val backstory: String get() = Npcs.backstory(look, trade)
    val first get() = name.substringBefore(' ')
    /** Who they're married to, since when, and (kept by one of the two) their children. */
    var mate: Npc? = null; var wed = 0; var little: java.util.concurrent.CopyOnWriteArrayList<Little>? = null
    /** A child; and someone who was a child here, and has grown up. */
    var small = false; var homegrown = false
    /** Indoors, or in another part of town, when last looked for. */
    var absent = false
    /** With you, but told to stay where they are; and far from home: the world they're from, and the town there. */
    var wait = false; var wx = 0f; var wy = 0f; var wz = 0f
    var abroad = false; var world = 0L; var seat = 0L
}

/** Dialogue shown in the talk window: a title, words, and choices. Choices run on the game thread. */
class Dialog(val title: String, val text: String, val options: List<Pair<String, (Game) -> Unit>>, val color: Long = 0xFFE8C46A,
    /** Something has to be chosen (a gift): there's no walking away from it, and every choice is good. */
    val must: Boolean = false)

object Npcs {
    private val first = listOf("Ada", "Bram", "Cael", "Dov", "Edda", "Fen", "Garrow", "Hesk", "Ilse", "Jory", "Kestrel", "Lio", "Marr", "Nell", "Orrin", "Pell", "Quill", "Rhea", "Sable", "Tobin", "Ulla", "Vesk", "Wren", "Yarrow", "Zeph", "Mabli", "Corwin", "Tamsin", "Osk", "Briar",
        "Anwen", "Celandine", "Dara", "Elowen", "Freya", "Greta", "Hester", "Imogen", "Kerensa", "Lark", "Maud", "Nora", "Orla", "Petra", "Rosalind", "Signe", "Tilda", "Una", "Vera", "Winifred",
        "Aldric", "Barnaby", "Caspian", "Dunstan", "Edmund", "Felix", "Gideon", "Hugo", "Ivor", "Kit", "Leopold", "Magnus", "Nico", "Oswin", "Percival", "Rufus", "Silas", "Theo", "Ulric", "Wystan")
    private val last = listOf("Ashby", "of the Fens", "Coldwater", "Thistle", "Underhill", "Graywick", "Hollin", "Marsh", "Pike", "Stonefield", "the Younger", "Rook", "Fallow", "Brightwater", "Vane", "Applegarth", "Fenwick", "Hawthorn", "Larkspur", "Merriweather", "Quickwater", "Redfern", "Saltmarsh", "Tanner", "Wainwright", "Yarborough", "of the Hill", "Copperpot")

    fun name(r: Random) = first.random(r) + " " + last.random(r)

    fun make(r: Random): Npc {
        val t = Trade.entries.random(r)
        val (want, n) = listOf(I.COOKED_MEAT to 3, I.BANDAGE to 2, I.HIDE to 4, B.TORCH to 6, I.COOKED_FISH to 3, I.STEW to 1, I.IRON to 2, I.HEAL_DRAUGHT to 1, I.DUSKBERRY to 8, I.FUR to 2).random(r)
        return Npc(name(r), t, r.nextInt(1 shl 20), want, n)
    }

    private val pasts = listOf(
        "I kept bees, once. The Loom wove the hives into stone one night, with the bees still inside. I could hear them for a week.",
        "We were a caravan of eleven. The Hollows came the third night. I'm what's left.",
        "I woke like you did, by a cold hearth, with nothing. I've been walking ever since.",
        "My village is somewhere east. The road to it keeps moving. I stopped trying to follow it.",
        "I was a soldier, in a war nobody remembers fighting. The Loom unwove the enemy. And then my company.",
        "I lived in the Weirdwood a while. The wisps sang to me. I left before I started singing back.",
        "I had a family. I have a name and a knife. I'm told that's a start.",
        "I dig for aether. It hums, if you listen. Lately it's been humming a song I almost know.",
    )
    fun backstory(look: Int, t: Trade) = pasts[look % pasts.size]

    val pilgrimLines = listOf(
        "We walk toward the place the Weavers slept. It moves. So we walk.",
        "The Loom does not hate you, traveler. It does not know you are there. That is worse, and better.",
        "Each Sanctum is a memory. Each memory is a door. Some doors should stay shut. Not yours, I think.",
        "Hollows were people who forgot themselves. Do not forget yourself.",
        "There are nine threads in your palm, waiting. I can see where they will burn.",
        "The cairns of stacked stone mark what travelers buried. Dig beneath them. They will not mind; they are long past minding.",
        "At night a lantern walks the Weirdwood with no one holding it. If it speaks to you, answer kindly.",
        "Do not follow the red hoods. They cut threads for the joy of the sound.",
    )

    val lampLines = listOf(
        "Little thread. You are cold, and tired, and very brave. Sit by my light a while.",
        "The dark is only the Loom resting its eyes. Here. Take a little of my light with you.",
        "I lit lamps for the Weavers once. Now I light them for whoever is lost. Tonight, that is you.",
    )

    val cutterBarks = listOf("Snip, snip, little thread!", "Your thread looks long. Let's fix that.", "Cut it! Cut it!", "Pretty gear. Mine now.")

    /** A peddler's wares: what they want, and what they give for it. */
    fun peddlerTrades(r: Random, tier: Int): List<Pair<List<Pair<Int, Int>>, Pair<Int, Int>>> {
        val pool = listOf(
            listOf(I.HIDE to 4) to (I.HEAL_DRAUGHT to 1),
            listOf(I.RAW_MEAT to 5) to (I.ARROW to 16),
            listOf(I.FUR to 3) to (I.IRON to 3),
            listOf(B.LOG to 16) to (I.GLIMMER to 2),
            listOf(I.BONE to 6) to (I.MANA_TONIC to 1),
            listOf(I.FEATHER to 8) to (I.HEARTH_TOKEN to 1),
            listOf(I.IRON to 4) to (I.CHART to 1),
            listOf(I.DUSKBERRY to 10) to (I.STEW to 2),
            listOf(I.GLIMMER to 4) to (I.AETHER to 1),
            listOf(I.COAL to 10) to (B.LANTERN to 2),
            listOf(I.TUSK to 2) to (I.FLEET_BOOTS to 1),
            listOf(I.AETHER to 2, I.GLIMMER to 3) to (I.GLIMMER_RING to 1),
            listOf(I.IRON to 6, I.HIDE to 2) to (I.IRON_SHIELD to 1),
            listOf(I.ECHO to 1) to (I.AETHER to 4),
        )
        return pool.shuffled(r).take(5)
    }
}
