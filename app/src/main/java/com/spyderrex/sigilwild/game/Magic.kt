package com.spyderrex.sigilwild.game

/** The nine Sigils of the Loom, in the order the sanctums give them up. */
enum class Sigil(val title: String, val spell: String, val cost: Int, val cooldown: Float, val color: Long, val desc: String) {
    LUMEN("Lumen", "Wisp-light", 12, 2f, 0xFFFFF0A0, "Calls a mote of light that follows you and holds back the dark."),
    KINDLE("Kindle", "Ember Bolt", 10, 0.6f, 0xFFFF8A3A, "Hurls a bolt of fire. Burns Hollows; lights the way."),
    MEND("Mend", "Mending", 22, 4f, 0xFF8AE07A, "Knits flesh. Heals, and eases hunger a little."),
    STRIDE("Stride", "Gale Step", 14, 1.5f, 0xFFB0E8FF, "A burst of wind carries you forward and up."),
    ROOT("Root", "Rootbridge", 16, 1f, 0xFF9A7A50, "The ground rises where you point: a bridge, a stair, a wall."),
    RIME("Rime", "Rime Nova", 20, 3f, 0xFFB8E8FF, "A ring of frost: slows and wounds foes, freezes water to walkable ice."),
    SIGHT("Sight", "Far Sight", 18, 8f, 0xFFE8C46A, "For a while you sense the nearest Sanctum and the nearest aether vein."),
    WARD("Ward", "Warding Circle", 30, 20f, 0xFFC89BFF, "A circle Hollows cannot cross. Wounds bite less inside it."),
    UNMAKE("Unmake", "Unmaking", 34, 2f, 0xFFFF5A8A, "Unweaves the blocks where you point. What breaks is yours."),
}

object Lore {
    val intro = listOf(
        "Once, the world was woven.\n\nNine Weavers held the Loom, and every hill and river was a thread they had chosen. Then the Weavers stopped. No one remembers why.",
        "The Loom did not stop. It goes on weaving without hands: endless land, unravelling at the edges into things that should not be. At night the unravelled walk. People call them Hollows.",
        "You wake by a cold hearth with no memory and a single thread of light in your chest. Somewhere beneath the ground, the Weavers left their memories locked in Sanctums.\n\nSurvive. Build. Go down into the dark, and remember.",
    )

    /** Fragments found on tablets, in the order you find them. The story of the Weavers comes together piece by piece. */
    val fragments = listOf(
        "TABLET OF THE FIRST HALL\n\nWe were nine, and we were tired. A world is heavy to hold. Lumen said: let the Loom weave itself a while, and we will rest. We did not know it could dream.",
        "TABLET OF KINDLING\n\nThe first night after we let go, the Loom wove fire into the trees and forgot to stop. Kindle walked into the burning wood to unpick it. She came back changed: warm all the way through, and quiet.",
        "TABLET OF MENDING\n\nMend counted the hurts the Loom made in its sleep. A deer with three hearts. A river that ran uphill and drowned the sky. She mended what she could. The rest she wrote down, so someone could finish.",
        "TABLET OF THE WIND\n\nStride went to find the edge of the world. There is no edge. The Loom keeps weaving ahead of the traveller, one step beyond them, always. Stride is walking still.",
        "TABLET OF ROOTS\n\nRoot buried her hands in the ground to hold the world still. The ground held her instead. If you dig deep enough, you can hear her: a slow heartbeat under the stone.",
        "TABLET OF FROST\n\nRime froze the rivers to stop them leaving. He froze the rain. He froze his own breath, and then his name. In the white places the cold still remembers being a man.",
        "TABLET OF SIGHT\n\nSight saw what we would not. The Hollows are not monsters. They are the things the Loom dreamed and then forgot. A dropped thought, wearing a body. They are looking for the one who dreamed them.",
        "TABLET OF WARDING\n\nWard drew circles around the last towns and told the Hollows: not here. It worked. It is still working. Every circle you draw is hers, remembered.",
        "TABLET OF UNMAKING\n\nUnmake was the youngest. She thought: if the dream is wrong, cut the thread. She cut, and cut, and found there was no wrong thread. There was only the weave, and herself, and a pair of shears.",
        "TABLET OF THE NINE\n\nWe did not vanish. We became the world. Every hill is one of us, sleeping. That is why the Loom cannot stop: we are the ones it is dreaming. If it stops, so do we.",
        "TABLET OF THE THREAD\n\nThe thread of light in your chest was spun from all nine of us. You are not a Weaver. You are what Weavers make when they hope someone will come after them.",
        "TABLET OF CHOICES\n\nYou could wake us. Gather every Sigil, master them, and call the Nine back out of the hills. The Loom would stop. The endless land would end. Think on what you would lose, and what you would save.",
        "TABLET OF THE HOLLOW KING\n\nFar out, past where the maps give up, the Loom has woven one Hollow that remembers. It wears a crown of forgotten names. It is building something. We do not know what.",
        "TABLET OF SMALL THINGS\n\nMend left a note here, under the dust: the duskberries are safe to eat. The glowcaps are better roasted. Drink often. You are not as tough as you think. Be kind to the mossbacks.",
        "TABLET OF THE DEEP\n\nBelow the deepest sanctum there is a door with no handle. The Loom wove it last, before it fell asleep. On the other side, something is weaving back.",
    )

    fun fragment(i: Int): String =
        if (i < fragments.size) fragments[i]
        else "TABLET, WORN SMOOTH\n\n" + listOf(
            "The carving is old. You make out: '...and still the land goes on, and still someone walks it...'",
            "Only a spiral remains, cut deep, and a single word: 'continue'.",
            "Nine marks, and a tenth, smaller, newer. As if someone added you.",
            "The tablet is warm. For a moment you remember a face you have never seen.",
        )[i % 4]
}
