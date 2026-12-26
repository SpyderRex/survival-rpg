package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.WorldKind
import com.spyderrex.sigilwild.engine.Race

/** The story each kind of world has to tell: what its three obelisks remember, what it asks of you, and what waits at its Heart. */
class Tale(val title: String, val lines: List<String>, val ask: String, val item: Int, val n: Int, val titan: String, val heart: String, val gift: String)

object Tales {
    private val all = mapOf(
        WorldKind.DUST to Tale("The Moon That Listened", listOf(
            "We put an ear against the sky, and this was the ear. No air, so nothing could drown out the listening.",
            "For nine hundred years the only sound was the Loom, humming. Then one night, a snip. Then nothing.",
            "If you can read this you are standing on a very old question. We asked it: who holds the scissors?"),
            "Chip living crystal from the crater floors, so the Heart can sing again", I.STARGLASS, 6, "The Deaf Colossus", "The dust lifts all at once, hangs, and settles. For the length of a breath you can hear every star you'll ever visit.", "You hear farther: your ship's scanner shows more"),
        WorldKind.EMBER to Tale("The Forge That Would Not Cool", listOf(
            "Every world was poured here first. Yours too. You can still see the thumbprint, if you know where to look.",
            "The smiths left the fire burning for the next shift. There was no next shift.",
            "Do not put it out. Do not let it spread. Those are the only two rules, and both have been broken."),
            "Bring star metal from the deep rock, to patch the crucible", I.STAR_METAL, 5, "The Unfinished", "The mountain draws one enormous breath, and the rivers of fire slow to a walk. The forge will keep. It has a keeper again.", "Your blows burn a little hotter"),
        WorldKind.CRYSTAL to Tale("The Choir Without a Conductor", listOf(
            "Each spire holds one note. A forest is a chord. The whole world, once, was a song with no wrong places in it.",
            "Someone took the middle note away. Listen: that is why it makes you want to weep.",
            "A note can't be destroyed. It can only be put somewhere no one would think to sing."),
            "Gather fallen crystal for the missing note", I.STARGLASS, 10, "The Shatterling", "One spire answers another, and another, over the horizon and round the world, until the note comes back to you from behind.", "Your will runs deeper"),
        WorldKind.FUNGAL to Tale("One Mind, Slightly Lost", listOf(
            "I am the wood and the floor of the wood. Hello. I have been meaning to say hello for eleven thousand years.",
            "Part of me went to sleep in the middle of a thought. I have been walking round and round the hole ever since.",
            "If you find the rest of the sentence, say it out loud. I'll be the one listening everywhere."),
            "Gather starfruit, so the sleeper can wake hungry", I.POD_FRUIT, 8, "The Dreaming Cap", "Every mushroom on the world opens at once. \"...and that,\" says the ground, contentedly, \"is why I came in here.\"", "You heal a little faster"),
        WorldKind.ICE to Tale("What Sings Beneath", listOf(
            "It fell asleep before there was winter. Winter is what it dreamed.",
            "We drilled down to wake it. We heard the song. We climbed back up and covered the hole, and none of us spoke for a year.",
            "It isn't a sad song. That was what frightened us."),
            "Bring coal for the lamps, so it has a light to wake to", I.COAL, 16, "The Rime Sentinel", "Miles down, something turns over. The ice rings like a glass. It is still asleep, but it's smiling.", "Cold troubles you less"),
        WorldKind.OCEAN to Tale("The Tide That Forgot to Turn", listOf(
            "There was land here once, and it was proud. The sea asked politely for eight ages.",
            "The Lumen are what's left of our lamps. We taught the light to wait up for us. It is still waiting.",
            "Tell it we got home safely. Even if you don't know. Especially if you don't know."),
            "Catch fish for the lamp-keepers' table", I.RAW_FISH, 8, "The Undertow", "The whole sea leans, very slightly, the other way. Out on the water the lights begin to dance.", "You swim and sail faster"),
        WorldKind.ISLES to Tale("The Ground Is a Rumor", listOf(
            "The first of us fell up. Nobody believed her until we all did it.",
            "Each island is tied to the next by a thread too thin to see. Someone has been cutting them. Mind the gaps.",
            "If the last one goes, we'll all just drift apart, waving. That's the worst thing we can imagine, and we've imagined a lot."),
            "Gather feathers to mark the threads that are left", I.FEATHER, 10, "The Gale Unbound", "You feel it in your knees: every island, all at once, holding hands again.", "You leap higher, wherever you are"),
        WorldKind.CLOCKWORK to Tale("The Clock That Counts Down", listOf(
            "We built a machine to tell us when the end would come. It worked. That was a bad morning.",
            "So we built a second machine, to keep the first one wrong. Please wind it. Please, please wind it.",
            "P.S. The brass people are not machines. We checked. We're so sorry we had to check."),
            "Bring brass to mend the winding gear", I.BRASS_INGOT, 6, "The Overseer", "Something the size of a city goes tick. The Cogni all look up, and one of them, very quietly, starts to laugh.", "You work, chop and mine faster"),
        WorldKind.AXIOM to Tale("Proof by Contradiction", listOf(
            "1. Suppose a perfect world. 2. Suppose someone in it.",
            "3. Then it is no longer perfect. 4. But it is, for the first time, interesting.",
            "5. Therefore: come in, wipe your feet, touch everything."),
            "Bring glimmer, to draw one crooked line", I.GLIMMER, 8, "The Remainder", "Somewhere on the endless plain, a single flower comes up through the marble. It's a bit lopsided. The world seems pleased.", "Your strikes find weak points more often"),
        WorldKind.WATCHER to Tale("Somebody's Watching", listOf(
            "Don't be afraid of the eyes. They were put here to see that you were all right.",
            "They saw everything. The making, the mending, and the one who came with the shears. They can't look away. Nobody gave them lids.",
            "Be kind. Give them something nice to look at."),
            "Bring lantern light: glimmer, for something nice to look at", I.GLIMMER, 10, "The Lidless", "All over the world, for the first time in an age, the eyes close. It's only a blink. They open again looking rested.", "Nothing hides from you: foes notice you later"),
    )
    fun of(k: WorldKind) = all[k]

    /** Found on tablets in the ruins of other worlds. */
    val ruins = listOf(
        "The threads between worlds were never made of light. They were made of people going back and forth.",
        "They call it the Shear. It doesn't hate us. It thinks everything would be tidier apart.",
        "At the center of every galaxy is a knot. We used to think they were holes. A hole is only what a knot looks like from inside the string.",
        "I met myself coming back through the Knot. She was older and she wouldn't say anything, but she hugged me for a long time.",
        "The first weaver was not a god. She was cold, and she had some string.",
        "We've counted ten thousand worlds and not found one that was finished.",
        "If you're reading this in a hurry: the water's good, the fruit's good, and the thing with the legs only wants salt.",
        "The Selenai say that every star is a lamp in a window. The Grumm say that every star is a furnace. They've been married, as peoples, for six hundred years.",
        "Cut one thread and nothing falls. Cut the last one and nothing does, either. That's how you know.",
        "There was a kingdom here. It had a very good soup. Somebody ought to write that down.",
        "You will be told that the sky is empty. Consider who is telling you, and what they're standing in front of.",
        "Home is the place that misses you. You can have more than one.",
    )
    val greetings = mapOf(
        Race.SELENAI to listOf("Your light left your star a long time ago. It's good to see the rest of you arrive.", "Sit. The night is long here, and we've been saving some of it for you."),
        Race.GRUMM to listOf("Hrm. Small. Warm. Acceptable.", "You walk quick. Is the mountain chasing you? It does that. It means well."),
        Race.MYCELLE to listOf("Hello! We were just talking about you. We're always just talking about everyone.", "Oh, you're only one person. That must be so quiet."),
        Race.COGNI to listOf("Visitor. Tick. We have kept the kettle at temperature for four hundred and six years. Tock. Tea?", "You are nine minutes early for something. We do not know what. It's very exciting."),
        Race.VESHI to listOf("You came from a place with a floor? The whole way across? Do you get dizzy?", "Look at your feet! Look at them just standing there!"),
        Race.LUMEN to listOf("(It brightens, and you understand it, the way you understand a warm room.) Stay as long as you like.", "(The light leans closer.) You remember the ones who left. You have the same outline."),
        Race.SKARN to listOf("HA! Look at the size of you! Sit, sit, before the wind has you.", "You fight? You look as if you've lost a few. Good! That's where all the learning is."),
        Race.KESH to listOf("We heard you yesterday. You hum when you think you're alone. It's a nice tune.", "Not so loud! Oh, you're whispering. That's you whispering. Goodness."),
        Race.AUREL to listOf("You have arrived. This is within tolerance.", "We estimated a person. Here is a person. How pleasing."),
        Race.THRENN to listOf("Mm. You walked here. Most do. We came up in the spring.", "Mind the small one by your foot. That's my nephew. He's only just decided to be a tree."),
        Race.VASK to listOf("State your business. All of it. In order.", "You're out of step. There is no step? There is always a step."),
        Race.ORRIN to listOf("Morning! Or whatever it is where you've come from. Mind the ropes.", "You've got a look of my cousin about you. She went up to see what the stars were. She said she'd be back for supper."),
    )
    val asks = mapOf(
        Race.SELENAI to listOf(I.STARGLASS to 4, I.GLIMMER to 5, B.MOONBLOOM to 3), Race.GRUMM to listOf(I.COAL to 10, I.IRON to 5, I.STEEL to 2), Race.MYCELLE to listOf(B.MUSHROOM to 8, I.POD_FRUIT to 4, I.BREAD to 3),
        Race.COGNI to listOf(I.BRASS_INGOT to 3, I.IRON to 6, I.GLIMMER to 4), Race.VESHI to listOf(I.FEATHER to 6, I.CLOTH to 3, I.POD_FRUIT to 4), Race.LUMEN to listOf(I.GLIMMER to 6, B.TORCH to 10, I.AETHER to 2),
        Race.SKARN to listOf(I.FUR to 4, I.COOKED_FISH to 5, I.HIDE to 6), Race.KESH to listOf(I.CLOTH to 3, I.SKIN_FULL to 1, I.SEEDS to 6), Race.AUREL to listOf(I.GLIMMER to 6, B.GLASS to 8, I.STARGLASS to 3),
        Race.THRENN to listOf(I.SEEDS to 8, B.DIRT to 20, B.FLOWER_RED to 4), Race.VASK to listOf(I.IRON to 6, I.LEATHER to 4, I.STEEL to 2), Race.ORRIN to listOf(I.RAW_FISH to 5, B.PLANKS to 16, I.BREAD to 3),
    )
}
