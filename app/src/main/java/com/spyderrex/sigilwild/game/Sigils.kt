package com.spyderrex.sigilwild.game

/** What a sigil is made of. Every foe minds some of these more than others. */
enum class School(val title: String, val color: Long, val elem: Int, val says: String, val nodes: List<Pair<String, String>>) {
    FLAME("Flame", 0xFFFF8A3A, Weak.FIRE, "Burns, and goes on burning.", listOf("Kindling" to "Flame spells hit 15% harder.", "Slow Burn" to "What you set alight burns twice as long.", "Banked Coals" to "Flame spells cost a quarter less will.", "Catching" to "Anything that dies burning goes up, and sets fire to whatever's near it.", "Heart of the Forge" to "One Flame spell in three is ready again at once.")),
    FROST("Frost", 0xFF9ADCFF, Weak.ICE, "Chills. Three chills, and it freezes solid.", listOf("Sharp Edges" to "Frost spells hit 15% harder.", "Bitter" to "Foes freeze after two chills, not three.", "Cold Blood" to "Frost spells cost a quarter less will.", "Brittle" to "Frozen foes take half as much again from everything.", "Deep Winter" to "Every foe you freeze gives you back a little will and life.")),
    STORM("Storm", 0xFFFFE86A, Weak.STORM, "Shocks, and jumps from one to the next.", listOf("Charge" to "Storm spells hit 15% harder.", "Long Arm" to "Lightning jumps to two more foes.", "Tailwind" to "Storm spells cost a quarter less will.", "Static" to "You move 8% faster, and faster still just after a Storm spell.", "Eye of the Storm" to "One Storm spell in four strikes twice.")),
    STONE("Stone", 0xFFC8A070, Weak.HEAVY, "Knocks them off their feet.", listOf("Weight" to "Stone spells hit 15% harder.", "Thick Skin" to "You take 8% less harm, always.", "Patience" to "Stone spells cost a quarter less will.", "Aftershock" to "Stone spells leave foes reeling for a second longer.", "Bedrock" to "Below a third of your life, you take half as much harm.")),
    LIFE("Life", 0xFF8AE07A, Weak.LIFE, "Heals you, and poisons everything else.", listOf("Sap" to "Life spells heal and hurt 15% more.", "Strong Roots" to "Your snares and poisons last half as long again.", "Good Soil" to "Life spells cost a quarter less will.", "Rising" to "You heal slowly, all the time.", "Overgrown" to "Healing you don't need turns into a shield.")),
    LIGHT("Light", 0xFFFFF0A8, Weak.LIGHT, "Dazzles. Unraveled things can't bear it.", listOf("Bright" to "Light spells hit 15% harder.", "Long Day" to "Light spells that last, last half as long again.", "Clear Glass" to "Light spells cost a quarter less will.", "Warmth" to "Casting a Light spell heals you a little.", "Vigil" to "Unraveled things that come near you burn by themselves.")),
    SHADOW("Shadow", 0xFFA07AE0, Weak.SHADOW, "Curses. A cursed foe is hurt more by everything.", listOf("Depth" to "Shadow spells hit 15% harder.", "Thirst" to "Some of the harm your Shadow spells do comes back to you as life.", "Soft Steps" to "Shadow spells cost a quarter less will.", "Long Shadows" to "When a cursed foe falls, the curse moves on to the next one.", "What the Dark Keeps" to "Every foe that falls near you gives you back a little will.")),
    THREAD("Thread", 0xFFFF7AB8, Weak.THREAD, "Frays. Whatever comes next hits harder.", listOf("Fine Work" to "Thread spells hit 15% harder.", "Loose Ends" to "When two spells react, they do half as much again.", "Neat Stitches" to "Thread spells cost a quarter less will.", "Quick Fingers" to "Every spell of every school is ready 15% sooner.", "Two at Once" to "One spell in eight casts itself again, for nothing."));
    companion object { val COST = intArrayOf(1, 1, 2, 2, 3) }
}

/** Where a sigil has been waiting. */
enum class Where(val hint: String) {
    ALTAR("On the altar of a Sanctum."), MYSTIC("A Mystic in one of your towns can teach it."), CATACOMB("Kept by the guardians of the Catacombs."), DEEP("Far down in the Deep."), BEAST("Something enormous has it. Look at the Realms page."),
    WORLD("Another world will give it to you, once you've put that world right."), PEOPLE("The peoples of the sky teach it to their allies."), SEA("At the bottom of the sea, with something sitting on it."), RIDDLE("For somebody who answers a great many riddles."), SHEAR("The Shear took it. Free one of the worlds it's holding."), CACHE("Hidden: in vaults, and in what's been buried."),
}

/**
 * The Sigils. The first nine are the Weavers' own, in the order the Sanctums give them up. All the rest are what the Loom has dreamed since.
 * `k`: B it flies, A it covers ground, L it lasts, H it hurts, S it calls something.
 */
enum class Sigil(val title: String, val spell: String, val cost: Int, val cooldown: Float, val color: Long, val desc: String, val school: School, val tier: Int, val where: Where, val k: String) {
    LUMEN("Lumen", "Wisp-light", 12, 2f, 0xFFFFF0A0, "Calls a mote of light that follows you and holds back the dark.", School.LIGHT, 1, Where.ALTAR, "L"),
    KINDLE("Kindle", "Ember Bolt", 10, 0.6f, 0xFFFF8A3A, "Hurls a bolt of fire. Burns Hollows; lights the way.", School.FLAME, 1, Where.ALTAR, "BH"),
    MEND("Mend", "Mending", 22, 4f, 0xFF8AE07A, "Knits flesh. Heals, and eases hunger a little.", School.LIFE, 1, Where.ALTAR, ""),
    STRIDE("Stride", "Gale Step", 14, 1.5f, 0xFFB0E8FF, "A burst of wind carries you forward and up.", School.STORM, 1, Where.ALTAR, ""),
    ROOT("Root", "Rootbridge", 16, 1f, 0xFF9A7A50, "The ground rises where you point: a bridge, a stair, a wall.", School.STONE, 1, Where.ALTAR, ""),
    RIME("Rime", "Rime Nova", 20, 3f, 0xFFB8E8FF, "A ring of frost: slows and wounds foes, freezes water to walkable ice.", School.FROST, 2, Where.ALTAR, "AH"),
    SIGHT("Sight", "Far Sight", 18, 8f, 0xFFE8C46A, "For a while you sense the nearest Sanctum and the nearest aether vein.", School.THREAD, 2, Where.ALTAR, "L"),
    WARD("Ward", "Warding Circle", 30, 20f, 0xFFC89BFF, "A circle Hollows cannot cross. Wounds bite less inside it.", School.LIGHT, 3, Where.ALTAR, "L"),
    UNMAKE("Unmake", "Unmaking", 34, 2f, 0xFFFF5A8A, "Unweaves the blocks where you point. What breaks is yours.", School.THREAD, 3, Where.ALTAR, ""),

    CINDER("Cinder", "Cinder Spray", 9, 0.8f, 0xFFFFA24A, "A fan of sparks, wide and close. Sets fire to everything in front of you.", School.FLAME, 1, Where.ALTAR, "AH"),
    BLAZE("Blaze", "Fireball", 18, 1.8f, 0xFFFF6A2A, "A ball of fire that goes off where it lands.", School.FLAME, 2, Where.ALTAR, "BAH"),
    PYRE("Pyre", "Wall of Fire", 22, 7f, 0xFFFF7A1A, "A line of flame springs up where you look, and stands there. Foes burn going through it.", School.FLAME, 2, Where.ALTAR, "ALH"),
    BRAND("Brand", "Burning Blade", 20, 18f, 0xFFFFB04A, "For a while every blow you land is on fire, whatever you're holding.", School.FLAME, 2, Where.MYSTIC, "L"),
    EMBERLING("Emberling", "Salamander", 34, 26f, 0xFFFF9040, "A fire lizard climbs out of the nearest warm place, and spits at your foes.", School.FLAME, 3, Where.CATACOMB, "LSH"),
    COMET("Comet", "Falling Star", 50, 9f, 0xFFFFC070, "You point. A moment later, something arrives.", School.FLAME, 4, Where.BEAST, "AH"),
    NOON("Noon", "Little Sun", 64, 32f, 0xFFFFE070, "A small sun goes round your head, and burns everything that comes near you.", School.FLAME, 5, Where.WORLD, "ALH"),
    PHOENIX("Phoenix", "Second Morning", 90, 200f, 0xFFFF7A4A, "If you fall in the next few minutes, you get up again, and everything around you catches fire.", School.FLAME, 5, Where.DEEP, "L"),

    ICICLE("Icicle", "Ice Lance", 11, 0.8f, 0xFFBFEFFF, "A lance of ice that goes straight through one foe and on into the next.", School.FROST, 1, Where.ALTAR, "BH"),
    HOAR("Hoar", "Frost Armor", 22, 24f, 0xFFCFF4FF, "Ice grows over you. You're hurt less, and whoever hits you is chilled for it.", School.FROST, 2, Where.MYSTIC, "L"),
    SLEET("Sleet", "Hail", 24, 7f, 0xFF9AD0F0, "Hail the size of fists comes down where you look, and goes on coming down.", School.FROST, 2, Where.ALTAR, "ALH"),
    TOMB("Tomb", "Tomb of Ice", 30, 9f, 0xFF7ACFFF, "One foe, frozen solid. The next thing to hit it hits very hard.", School.FROST, 3, Where.ALTAR, "H"),
    GLASS("Glass", "Ice Mirror", 28, 18f, 0xFFE0F8FF, "Leaves you standing there, made of ice. Foes go for it. It breaks, all over them.", School.FROST, 3, Where.RIDDLE, "LSH"),
    BOREAL("Boreal", "Snow Bear", 38, 30f, 0xFFF0FAFF, "A bear made of snow comes to fight for you. Foes tend to notice it first.", School.FROST, 3, Where.WORLD, "LSH"),
    WINTER("Winter", "Blizzard", 55, 24f, 0xFFA8E4FF, "Winter goes with you, wherever you walk, for as long as you can hold it.", School.FROST, 4, Where.DEEP, "ALH"),
    STILL("Still", "The Long Quiet", 85, 45f, 0xFFD8F0FF, "Everything near you stops, and frost grows on it.", School.FROST, 5, Where.SEA, "ALH"),

    SPARK("Spark", "Spark", 8, 0.5f, 0xFFFFF27A, "A quick snap of lightning that jumps to a second foe.", School.STORM, 1, Where.ALTAR, "H"),
    GUST("Gust", "Gale", 10, 1.6f, 0xFFD8F4F0, "A wall of wind that throws everything in front of you back, and up.", School.STORM, 1, Where.ALTAR, "AH"),
    ARC("Arc", "Chain Lightning", 20, 2f, 0xFFFFEE50, "Lightning that goes from foe to foe to foe.", School.STORM, 2, Where.ALTAR, "H"),
    QUICKEN("Quicken", "Quickening", 20, 22f, 0xFFB8F0E0, "You move faster, and strike faster, for a while.", School.STORM, 2, Where.MYSTIC, "L"),
    CYCLONE("Cyclone", "Cyclone", 34, 10f, 0xFFC8E8E0, "A whirlwind wanders off ahead of you, picking things up.", School.STORM, 3, Where.ALTAR, "ALH"),
    BOLT("Bolt", "Thunderbolt", 32, 5f, 0xFFFFF8B0, "One great bolt, out of a clear sky, on the foe you're looking at.", School.STORM, 3, Where.CACHE, "AH"),
    WINGS("Wings", "Skywalk", 46, 30f, 0xFFE0F8FF, "For a while, you don't have to come down. Hold Jump to rise.", School.STORM, 4, Where.PEOPLE, "L"),
    CROWN("Crown", "Storm Crown", 80, 40f, 0xFFFFF060, "A thundercloud settles over your head. It picks its own targets.", School.STORM, 5, Where.BEAST, "ALH"),

    FLINT("Flint", "Flint Shards", 9, 0.8f, 0xFFB8A890, "Five sharp stones, all at once.", School.STONE, 1, Where.ALTAR, "BH"),
    LODE("Lode", "Lodestone", 8, 3f, 0xFFD8B070, "Everything lying on the ground nearby comes to your hand.", School.STONE, 1, Where.CACHE, "A"),
    SPIKE("Spike", "Earth Spikes", 18, 3f, 0xFFC09060, "A row of stone teeth runs away from you along the ground.", School.STONE, 2, Where.ALTAR, "AH"),
    HIDE("Hide", "Stoneskin", 24, 24f, 0xFFA89880, "Your skin turns to stone until something's broken it all off.", School.STONE, 2, Where.MYSTIC, "L"),
    QUAKE("Quake", "Earthquake", 34, 10f, 0xFFB08050, "The ground jumps. Everything standing on it falls over.", School.STONE, 3, Where.CATACOMB, "AH"),
    DELVE("Delve", "Way Through", 30, 4f, 0xFFE0A060, "Opens a tunnel, tall enough to walk down, straight ahead of you. What was in it is yours.", School.STONE, 3, Where.CACHE, ""),
    GOLEM("Golem", "Stone Golem", 55, 45f, 0xFF98A0A0, "The ground stands up, and is on your side.", School.STONE, 4, Where.DEEP, "LSH"),
    MOUNTAIN("Mountain", "Falling Hill", 85, 25f, 0xFFA07850, "A boulder the size of a house, rolling away from you.", School.STONE, 5, Where.BEAST, "AH"),

    THORN("Thorn", "Thorn Dart", 9, 0.6f, 0xFF9AD070, "A quick green dart, with something on the end of it.", School.LIFE, 1, Where.ALTAR, "BH"),
    BRAMBLE("Bramble", "Bramble Snare", 20, 8f, 0xFF6AB050, "Briars grow where you look, and hold on to whatever's there.", School.LIFE, 2, Where.ALTAR, "ALH"),
    GROVE("Grove", "Healing Grove", 28, 20f, 0xFF9AF09A, "A ring of flowers. You and yours get better, standing in it.", School.LIFE, 2, Where.MYSTIC, "AL"),
    HARVEST("Harvest", "Green Hand", 26, 12f, 0xFFB8E060, "Everything you've planted nearby is ready to pick.", School.LIFE, 2, Where.CACHE, "A"),
    VENOM("Venom", "Plague Cloud", 32, 11f, 0xFFA8C840, "A low green cloud that nobody wants to be in.", School.LIFE, 3, Where.CATACOMB, "ALH"),
    PACK("Pack", "Call the Pack", 38, 30f, 0xFFB8D8B0, "Three wolves made of leaves and moonlight.", School.LIFE, 3, Where.WORLD, "LSH"),
    KINSHIP("Kinship", "Kinship", 48, 30f, 0xFFFFB8D0, "One foe sees things your way, and fights for you until it wears off.", School.LIFE, 4, Where.PEOPLE, "L"),
    WILDHEART("Wildheart", "Heart of the Wild", 78, 60f, 0xFF6AE070, "You heal, and hit harder, and nothing makes you hungry, thirsty or cold.", School.LIFE, 5, Where.WORLD, "L"),

    DAWN("Dawn", "Sunlance", 11, 0.8f, 0xFFFFF8C0, "A straight line of daylight, through everything in the way. Hollows can't bear it.", School.LIGHT, 1, Where.ALTAR, "H"),
    HALO("Halo", "Halo", 22, 16f, 0xFFFFF0B0, "Three lights go round you, and hit whatever comes close.", School.LIGHT, 2, Where.ALTAR, "ALH"),
    MERCY("Mercy", "Mercy", 30, 14f, 0xFFFFE0D0, "Heals you, and heals you more the worse you're hurt. Warms you through, and frees your feet.", School.LIGHT, 2, Where.MYSTIC, ""),
    BEACON("Beacon", "Beacon", 34, 22f, 0xFFFFE890, "A lamp on a pillar. It mends you, and burns what shouldn't be there.", School.LIGHT, 3, Where.RIDDLE, "ALH"),
    AEGIS("Aegis", "Aegis", 32, 16f, 0xFFF8F0D0, "For a few moments nothing can touch you, and it goes back where it came from.", School.LIGHT, 3, Where.SHEAR, "L"),
    HERALD("Herald", "The Herald", 58, 45f, 0xFFFFF4D0, "Somebody tall, in white, with a very bright sword.", School.LIGHT, 4, Where.SHEAR, "LSH"),
    JUDGE("Judge", "Judgment", 85, 30f, 0xFFFFFAE0, "A pillar of light comes down on every foe you can see. All of them. At once.", School.LIGHT, 5, Where.DEEP, "AH"),

    DUSK("Dusk", "Shadow Bolt", 10, 0.7f, 0xFF9A70E0, "A cold black bolt. What it hits is hurt more by everything after.", School.SHADOW, 1, Where.ALTAR, "BH"),
    LEECH("Leech", "Drink Deep", 20, 2.5f, 0xFFC04A8A, "Draws the life out of one foe, and into you.", School.SHADOW, 2, Where.CATACOMB, "H"),
    VEIL("Veil", "Veil", 24, 22f, 0xFF7A6AA8, "Nobody can see you, until you do something about it.", School.SHADOW, 2, Where.ALTAR, "L"),
    DREAD("Dread", "Dread", 22, 12f, 0xFF6A4AA0, "Everything near you remembers it has to be somewhere else.", School.SHADOW, 2, Where.ALTAR, "AL"),
    HEX("Hex", "Curse", 26, 8f, 0xFF8A5AC0, "One foe, and everyone standing near it, cursed: weaker, slower, and hurt by it all the time.", School.SHADOW, 3, Where.CATACOMB, "ALH"),
    TWIN("Twin", "Shadow Twin", 38, 30f, 0xFF6A5A9A, "Your shadow gets up, and has a few ideas of its own.", School.SHADOW, 3, Where.RIDDLE, "LSH"),
    GRAVE("Grave", "Raise the Fallen", 46, 30f, 0xFFB0A8D0, "Whatever fell nearby gets up again, and it isn't angry with you.", School.SHADOW, 4, Where.CATACOMB, "LSH"),
    MAW("Maw", "The Maw", 58, 20f, 0xFF5A3A9A, "A hole in the air. Things fall into it from every side.", School.SHADOW, 4, Where.SEA, "ALH"),
    ECLIPSE("Eclipse", "Eclipse", 82, 60f, 0xFF7A50C0, "The light goes. Every harm you do comes back to you as life.", School.SHADOW, 5, Where.SHEAR, "L"),

    DART("Dart", "Thread Darts", 11, 0.8f, 0xFFFF9AC8, "Three bright needles, and none of them miss.", School.THREAD, 1, Where.ALTAR, "BH"),
    BLINK("Blink", "Blink", 16, 3f, 0xFFF0A0FF, "You're over there now.", School.THREAD, 2, Where.ALTAR, ""),
    KNOT("Knot", "Tie a Knot", 20, 3f, 0xFFE888C8, "Ties a knot in the world where you're standing. Cast it again, from anywhere on this world, and you're back.", School.THREAD, 2, Where.CACHE, ""),
    SLOW("Slow", "Slow Time", 42, 28f, 0xFFC8A0F0, "Everything goes slowly, except you.", School.THREAD, 3, Where.RIDDLE, "L"),
    UNSHAPE("Unshape", "Unshape", 34, 16f, 0xFFFFC0E8, "That was a monster. Now it's a hare. It'll remember, in a while.", School.THREAD, 3, Where.PEOPLE, "L"),
    REWIND("Rewind", "Take It Back", 50, 40f, 0xFFE8B0FF, "The last six seconds didn't happen: not to your life, nor your will, nor where you were standing.", School.THREAD, 4, Where.SEA, ""),
    TENTH("Tenth", "Wild Weave", 88, 25f, 0xFFFF80D0, "A tenth mark, that nobody carved. Six spells at once, and it doesn't ask which.", School.THREAD, 5, Where.DEEP, "AH");

    fun has(c: Char) = k.indexOf(c) >= 0
    /** One of the Weavers' own? */
    val first get() = ordinal < 9
    companion object { const val FIRST = 9; val all = entries.toTypedArray(); val bySchool = School.entries.associateWith { s -> entries.filter { it.school == s }.sortedBy { it.tier } } }
}

/** A mark you can set into a sigil, that changes how it behaves. Once you have one, you have it for all of them. */
enum class Rune(val title: String, val icon: String, val desc: String, val color: Long) {
    ECHO("Echo", "◎", "A moment later it happens again, at half strength.", 0xFFB8D8FF),
    FORK("Fork", "ψ", "Bolts split in three. Spells that call something call two.", 0xFF9AE8B0),
    VAST("Vast", "◯", "Covers 40% more ground.", 0xFFE8D090),
    LINGER("Linger", "∞", "Lasts 60% longer.", 0xFFD0B0F0),
    THRIFT("Thrift", "¢", "Costs a third less will.", 0xFF90D8D0),
    SWIFT("Swift", "»", "Ready again 40% sooner.", 0xFFF0F0A0),
    FURY("Fury", "▲", "40% stronger, and costs a quarter more.", 0xFFFF9080),
    THIRST("Thirst", "♥", "A tenth of the harm it does comes back to you as life.", 0xFFFF80A8),
    SEEK("Seeker", "➶", "Bolts turn to follow what you're aiming at.", 0xFFA8F0FF),
    EMBER("Ember", "♨", "Sets fire to whatever it hits, as well.", 0xFFFFA050),
    BITE("Frostbite", "❄", "Chills whatever it hits, as well.", 0xFFB0E8FF),
    VOLT("Volt", "ϟ", "Shocks whatever it hits, as well.", 0xFFFFF070);
    fun fits(s: Sigil) = when (this) { ECHO -> s.has('H') || s == Sigil.MEND || s == Sigil.MERCY; FORK -> s.has('B') || s.has('S'); VAST -> s.has('A'); LINGER -> s.has('L'); THRIFT, SWIFT -> true; FURY -> s.has('H') || s == Sigil.MEND || s == Sigil.MERCY || s == Sigil.GROVE; THIRST, EMBER, BITE, VOLT -> s.has('H'); SEEK -> s.has('B') && s != Sigil.DART }
}

/** What happens when one spell lands on what another has left behind. */
enum class Weft(val title: String, val how: String, val desc: String, val color: Long) {
    THAW("Thaw", "Flame on something chilled", "It cracks. Half as much harm again.", 0xFFFFB070),
    SHATTER("Shatter", "Stone on something frozen", "It breaks. Twice the harm, and the pieces hit everyone near it.", 0xFFD0F0FF),
    CONDUCT("Conduct", "Storm on something chilled or wet", "The lightning goes on to everyone near it.", 0xFFFFF080),
    FIRESTORM("Firestorm", "Storm on something burning", "The fire jumps to everyone near it.", 0xFFFFA040),
    STEAM("Steam", "Frost on something burning", "A great hiss. Nobody near it can see what they're doing.", 0xFFE8F0F0),
    WILDFIRE("Wildfire", "Flame on something poisoned", "It goes off like a firework.", 0xFFFFD050),
    WITHER("Wither", "Shadow on something poisoned", "All the poison at once, and what it takes comes to you.", 0xFFB070D0),
    TWILIGHT("Twilight", "Light on something cursed, or Shadow on something dazzled", "They can't both be there. A great deal more harm.", 0xFFFFC0F0),
    OVERGROW("Overgrow", "Life on something chilled or shocked", "Roots come up, and hold it where it is.", 0xFF90E070),
    MAGNET("Lodestone", "Stone on something shocked", "Everyone near it is dragged in, and knocked down.", 0xFFE0C080),
    UNRAVEL("Unravel", "Anything on something frayed", "A third more harm, and some of your will comes back.", 0xFFFF90D0),
    SUNBURN("Sunburn", "Flame on something dazzled", "It burns twice as hot.", 0xFFFFE890),
}
