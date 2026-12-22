package com.spyderrex.sigilwild.engine

/** Which blocks fade out of the way when they stand between the camera and you: trees, plants, walls and roofs, but never the land itself. */
object Fade {
    private val land = intArrayOf(B.AIR, B.GRASS, B.DIRT, B.STONE, B.SAND, B.WATER, B.COAL_ORE, B.IRON_ORE, B.AETHER_ORE, B.SNOW, B.ICE, B.CLAY, B.ANCIENT, B.ANCIENT_FLOOR, B.GLYPH_OFF, B.GLYPH_ON,
        B.RUNE0, B.RUNE0 + 1, B.RUNE0 + 2, B.RUNE0 + 3, B.RUNE0 + 4, B.RUNE0 + 5, B.RUNE_LIT, B.ALTAR, B.SEAL, B.BEDROCK, B.MOSSY, B.PEDESTAL, B.PEDESTAL_EMPTY, B.TABLET, B.ALTAR_USED, B.SANDSTONE, B.MUD,
        B.SNOW_GRASS, B.GRAVEL, B.FARMLAND, B.ASH, B.BASALT, B.EMBER_VENT, B.MYCEL, B.PLATE, B.HEARTH, B.CHEST, B.WAYSTONE)
    val block = BooleanArray(128) { B.defs[it] != null && it !in land }
    /** Blocks the close camera slides straight through (they fade) instead of being pushed in by. */
    val passes = BooleanArray(128) { it == B.LEAVES || it == B.VIOLET_LEAVES || it == B.BLOSSOM_LEAVES || it == B.LOG || it == B.PALE_LOG || it == B.STEM || it == B.CAP_RED || it == B.CAP_BLUE || it == B.CACTUS || B.shape[it] == Shape.CROSS }
    /** The same choice by texture tile, as four 32-bit masks for the shader. */
    val masks: IntArray by lazy {
        val m = IntArray(4)
        fun tiles(id: Int) = B.defs[id]?.let { intArrayOf(it.top, it.side, it.bottom) } ?: IntArray(0)
        for (id in 0 until 128) if (block[id]) for (t in tiles(id)) m[t shr 5] = m[t shr 5] or (1 shl (t and 31))
        for (id in land) if (id != B.AIR) for (t in tiles(id)) m[t shr 5] = m[t shr 5] and (1 shl (t and 31)).inv()
        m
    }
}
