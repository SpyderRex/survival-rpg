package com.spyderrex.sigilwild.engine

/** Which blocks fade out of the way when they stand between the camera and you: trees, plants, walls and roofs, but never the land itself. */
object Fade {
    private val land = intArrayOf(B.AIR, B.GRASS, B.DIRT, B.STONE, B.SAND, B.WATER, B.COAL_ORE, B.IRON_ORE, B.AETHER_ORE, B.SNOW, B.ICE, B.CLAY, B.ANCIENT, B.ANCIENT_FLOOR, B.GLYPH_OFF, B.GLYPH_ON,
        B.RUNE0, B.RUNE0 + 1, B.RUNE0 + 2, B.RUNE0 + 3, B.RUNE0 + 4, B.RUNE0 + 5, B.RUNE_LIT, B.ALTAR, B.SEAL, B.BEDROCK, B.MOSSY, B.PEDESTAL, B.PEDESTAL_EMPTY, B.TABLET, B.ALTAR_USED, B.SANDSTONE, B.MUD,
        B.SNOW_GRASS, B.GRAVEL, B.FARMLAND, B.ASH, B.BASALT, B.EMBER_VENT, B.MYCEL, B.PLATE, B.HEARTH, B.CHEST, B.WAYSTONE, B.DEEP_GATE, B.LAVA, B.DUST, B.MARBLE, B.OBSIDIAN, B.FLESH, B.OBELISK, B.OBELISK_LIT, B.HEART, B.STAR_ORE, B.CLOUD, B.POD, B.OOZE, B.MOSS, B.GEM_ROCK, B.PAINT_HUNT, B.PAINT_HANDS, B.PAINT_STARS, B.TREASURE, B.SMOKER, B.OLD_BONE, B.SUNKEN, B.SUNKEN_LIT, B.TIDE_BELL, B.HATCH, B.CLAM, B.CONSOLE, B.TELESCOPE, B.WAYGATE, B.STATION, B.COUNTER)
    val block = BooleanArray(256) { B.defs[it] != null && it !in land }
    /** Blocks the close camera slides straight through (they fade) instead of being pushed in by. */
    val passes = BooleanArray(256) { it == B.LEAVES || it == B.VIOLET_LEAVES || it == B.BLOSSOM_LEAVES || it == B.LOG || it == B.PALE_LOG || it == B.STEM || it == B.CAP_RED || it == B.CAP_BLUE || it == B.CACTUS || it == B.CRYSTAL || it in B.GEM_V..B.GEM_C_TIP || it == B.STALAGMITE || it == B.CORAL || B.shape[it] == Shape.CROSS || it == B.CAMPFIRE || it == B.FENCE || it == B.TANNING_RACK || it == B.DRYING_RACK || it == B.URN }
    /** The same choice by texture tile, baked into the mesh: 0 land, 1 fades, 2 trunks (fade only when right in the way). */
    val tile: ByteArray = ByteArray(256).also { t ->
        fun tiles(id: Int) = B.defs[id]?.let { intArrayOf(it.top, it.side, it.bottom) } ?: IntArray(0)
        for (id in 0 until 256) if (block[id]) for (k in tiles(id)) t[k] = 1
        for (id in land) if (id != B.AIR) for (k in tiles(id)) t[k] = 0
        for (k in intArrayOf(T.LOG_SIDE, T.LOG_TOP, T.PALE_LOG, T.PALE_LOG_TOP, T.STEM)) t[k] = 2
    }
    /** Tiles with no holes in them, on things that never fade: plain ground. */
    val whole: BooleanArray by lazy { val px = Atlas.build(); val n = Atlas.TILE; BooleanArray(256) { t -> tile[t].toInt() == 0 && run { val x0 = (t % Atlas.COLS) * n; val y0 = (t / Atlas.COLS) * n; (0 until n * n).all { (px[(y0 + it / n) * Atlas.W + x0 + it % n] ushr 24) == 255 } } } }
}
