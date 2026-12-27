package com.spyderrex.sigilwild.game

/**
 * How hard the world is, all in one place: what hunts you, how the land treats you, and what it costs to fall.
 * Everything in the game that gets harder or easier reads it from here, so a level means the same thing everywhere.
 */
class Challenge(
    val name: String, val short: String, val desc: String,
    /** The three lines shown in the menu. */
    val foesText: String, val landText: String, val fallText: String,
    // ---- what hunts you
    /** Their life, and how hard they hit. */
    val hp: Float, val dmg: Float,
    /** How many can be after you out in the open, and how quickly more turn up. */
    val cap: Int, val rate: Float,
    /** How far they keep pace with you: levels added for each of yours. */
    val pace: Float,
    /** How often one of them is a champion. */
    val champ: Float,
    /** How long they take to swing (longer is easier to dodge), how many come at you at once, and how far they see. */
    val tell: Float, val turns: Int, val eye: Float,
    // ---- raids on your home, and bad nights
    val raid: Float, val raiders: Float, val redNight: Int,
    // ---- the land
    /** Hunger and thirst, cold, and what running out of them does. */
    val drain: Float, val chill: Float, val starve: Float, val mortal: Boolean,
    /** Long drops, held breath, and wounds closing by themselves. */
    val fall: Float, val breath: Float, val mend: Float,
    // ---- falling
    /** What stays behind when you fall (see Falls), and how many such places are remembered. */
    val loses: Int, val bundles: Int, val share: Int,
    // ---- what it's worth
    val xp: Float, val luck: Float)

object Difficulty {
    const val NOTHING = 0; const val PACK = 1; const val CARRIED = 2; const val ALL = 3
    val levels = listOf(
        Challenge("Peaceful", "No monsters. Build, explore, live.",
            "Nothing hunts you, and nothing you carry is ever lost. For building, exploring and people.",
            "No monsters roam, anywhere. The guardians of deep places still wake if you go down to them, but weakly.",
            "Hunger, thirst and cold come slowly, and only ever make you tired.",
            "If you fall, you wake at home with everything.",
            hp = 0.5f, dmg = 0.35f, cap = 0, rate = 0f, pace = 0f, champ = 0f, tell = 1.7f, turns = 1, eye = 0.7f, raid = 0f, raiders = 0f, redNight = 0,
            drain = 0.4f, chill = 0.1f, starve = 0.4f, mortal = false, fall = 0.4f, breath = 1.8f, mend = 1.8f, loses = NOTHING, bundles = 9, share = 0, xp = 1f, luck = 0f),
        Challenge("Easy", "Some danger, plenty of forgiveness.",
            "There are monsters, but they come a few at a time and give you warning. Mistakes are forgiven.",
            "A few at a time, slow to strike. They mostly fight you one by one.",
            "Hunger, thirst and cold wear you down, but can't kill you.",
            "If you fall, your pack stays where you fell. You keep what you wear and your quick access, and your pack waits for you as long as it takes.",
            hp = 0.8f, dmg = 0.65f, cap = 5, rate = 0.8f, pace = 0.10f, champ = 0.8f, tell = 1.35f, turns = 1, eye = 0.85f, raid = 0.7f, raiders = 0.7f, redNight = 11,
            drain = 0.7f, chill = 0.3f, starve = 0.7f, mortal = false, fall = 0.75f, breath = 1.3f, mend = 1.5f, loses = PACK, bundles = 9, share = 0, xp = 1f, luck = 0f),
        Challenge("Normal", "The way it's meant to be: dangerous, and fair.",
            "Foes that keep up with you, nights to be careful of, and a land you have to respect.",
            "Packs of them, two at a time, stronger as you get stronger. Raids, champions and red nights.",
            "Hunger, thirst and cold can kill you if you ignore them.",
            "If you fall, everything you carry stays where you fell. You keep what you wear. The last three places are remembered.",
            hp = 1f, dmg = 1f, cap = 8, rate = 1.15f, pace = 0.17f, champ = 1f, tell = 1f, turns = 2, eye = 1f, raid = 1f, raiders = 1f, redNight = 8,
            drain = 1f, chill = 0.5f, starve = 1f, mortal = true, fall = 1f, breath = 1f, mend = 1f, loses = CARRIED, bundles = 3, share = 10, xp = 1.1f, luck = 0.12f),
        Challenge("Hard", "For when you're good at this.",
            "More of them, quicker, tougher and smarter. The spoils are better too.",
            "Bigger packs, three at a time, quick to strike. Whatever kills you remembers it.",
            "Hunger, thirst and cold come faster and bite harder. Wounds close slowly.",
            "If you fall, everything stays where you fell, even what you were wearing. Fall again before you get back to it, and it's gone.",
            hp = 1.35f, dmg = 1.45f, cap = 11, rate = 1.6f, pace = 0.24f, champ = 1.6f, tell = 0.78f, turns = 3, eye = 1.2f, raid = 1.3f, raiders = 1.5f, redNight = 6,
            drain = 1.25f, chill = 0.8f, starve = 1.4f, mortal = true, fall = 1.2f, breath = 0.85f, mend = 0.65f, loses = ALL, bundles = 1, share = 20, xp = 1.25f, luck = 0.3f))

    fun of(d: Int) = levels[d.coerceIn(0, 3)]
    val names = levels.map { it.name }
    val desc = levels.map { it.desc }
    val hp = FloatArray(4) { levels[it].hp }
    val dmg = FloatArray(4) { levels[it].dmg }
    val drain = FloatArray(4) { levels[it].drain }
    val chill = FloatArray(4) { levels[it].chill }
    val hostileCap = IntArray(4) { levels[it].cap }
}
