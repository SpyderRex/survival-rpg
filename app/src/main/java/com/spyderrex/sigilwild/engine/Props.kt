package com.spyderrex.sigilwild.engine

/**
 * Things that have a shape of their own instead of being a painted cube: a loom with its cloth, a hide on
 * a tanning frame, a well with a roof. Each is a handful of boxes in sixteenths of a block; the front faces +z
 * and the mesher turns it toward the open side.
 */
object Props {
    class Box(val x0: Int, val y0: Int, val z0: Int, val x1: Int, val y1: Int, val z1: Int, val side: Int, val top: Int = side)
    private fun b(x0: Int, y0: Int, z0: Int, x1: Int, y1: Int, z1: Int, side: Int, top: Int = side) = Box(x0, y0, z0, x1, y1, z1, side, top)
    private val wood = T.LOG_SIDE; private val board = T.PLANKS; private val stone = T.COBBLE; private val steel = T.STEEL

    /** How a prop turns: 0 its front to the open side, 1 flat across a doorway, 2 flat against a wall. */
    val turn = IntArray(256).also { it[B.DOOR] = 1; it[B.DOOR_OPEN] = 1; it[B.GATE] = 1; it[B.GATE_OPEN] = 1; it[B.LADDER] = 2 }
    /** A standing flame drawn inside the prop, at this height (sixteenths), or -1. */
    val flame = IntArray(256) { -1 }.also { it[B.CAMPFIRE] = 1; it[B.HEARTH] = 9 }

    /** Things more than a block and a half tall: looking at their upper half still means them. */
    val tall = BooleanArray(256).also { for (id in intArrayOf(B.WELL, B.SMELTER, B.FURNACE, B.WAYSTONE, B.DEEP_GATE, B.OBELISK, B.OBELISK_LIT, B.HEART, B.TELESCOPE, B.POD, B.WAYGATE, B.STATION, B.THINKER, B.TIDE_BELL)) it[id] = true }

    val boxes = arrayOfNulls<Array<Box>>(256)
    init {
        boxes[B.STALAGMITE] = arrayOf(b(3, 0, 3, 13, 4, 13, T.DRIP), b(4, 4, 4, 12, 8, 12, T.DRIP), b(5, 8, 5, 10, 13, 10, T.DRIP), b(6, 13, 6, 9, 18, 9, T.DRIP), b(12, 0, 9, 15, 6, 12, T.DRIP), b(1, 0, 2, 4, 3, 5, T.DRIP))
        boxes[B.STALACTITE] = arrayOf(b(3, 12, 3, 13, 16, 13, T.DRIP), b(5, 7, 5, 11, 12, 11, T.DRIP), b(6, 1, 6, 9, 7, 9, T.DRIP), b(7, -5, 7, 8, 1, 8, T.DRIP), b(11, 8, 2, 14, 16, 5, T.DRIP), b(1, 10, 10, 4, 16, 13, T.DRIP))
        for ((id, t) in listOf(B.GEM_V to T.GEM_V, B.GEM_C to T.GEM_C)) boxes[id] = arrayOf(b(3, 0, 3, 13, 16, 13, t), b(1, 0, 5, 15, 16, 11, t), b(5, 0, 1, 11, 16, 15, t))
        for ((id, t) in listOf(B.GEM_V_TIP to T.GEM_V, B.GEM_C_TIP to T.GEM_C)) boxes[id] = arrayOf(b(3, 0, 3, 13, 4, 13, t), b(1, 0, 5, 15, 2, 11, t), b(5, 0, 1, 11, 2, 15, t), b(4, 4, 4, 12, 8, 12, t), b(5, 8, 5, 11, 12, 11, t), b(6, 12, 6, 9, 17, 9, t), b(12, 0, 2, 15, 7, 5, t), b(1, 0, 11, 4, 5, 14, t))
        boxes[B.TREASURE] = arrayOf(b(0, 0, 1, 16, 3, 15, T.TREASURE), b(2, 3, 3, 14, 6, 13, T.TREASURE), b(5, 6, 5, 11, 9, 11, T.TREASURE), b(10, 5, 3, 12, 12, 5, T.BRASS), b(9, 11, 2, 13, 14, 6, T.BRASS), b(1, 3, 10, 3, 9, 12, T.STEEL), b(3, 6, 9, 5, 8, 11, T.CRYSTAL))
        boxes[B.CLAM] = arrayOf(b(0, 0, 1, 16, 5, 15, T.CLAM), b(1, 5, 2, 15, 7, 14, T.FLESH), b(6, 7, 7, 10, 11, 11, T.MARBLE), b(0, 8, 0, 16, 14, 4, T.CLAM), b(1, 12, 3, 15, 16, 7, T.CLAM))
        boxes[B.HATCH] = arrayOf(b(0, 0, 0, 16, 3, 16, T.STEEL), b(1, 3, 1, 15, 5, 15, T.HATCH), b(7, 5, 3, 9, 7, 13, T.BRASS), b(3, 5, 7, 13, 7, 9, T.BRASS), b(6, 5, 6, 10, 9, 10, T.BRASS, T.AETHER_LAMP))
        boxes[B.TIDE_BELL] = arrayOf(b(0, 0, 0, 16, 3, 16, T.SUNKEN), b(1, 3, 6, 3, 28, 10, T.SUNKEN), b(13, 3, 6, 15, 28, 10, T.SUNKEN), b(0, 27, 5, 16, 31, 11, T.SUNKEN_LIT), b(4, 10, 4, 12, 13, 12, T.TIDE_BELL), b(5, 13, 5, 11, 21, 11, T.TIDE_BELL), b(6, 21, 6, 10, 24, 10, T.BRASS), b(7, 7, 7, 9, 10, 9, T.STEEL))
        boxes[B.BENCH] = arrayOf(
            b(1, 0, 2, 4, 11, 5, wood), b(12, 0, 2, 15, 11, 5, wood), b(1, 0, 11, 4, 11, 14, wood), b(12, 0, 11, 15, 11, 14, wood),
            b(2, 3, 3, 14, 4, 13, board), b(0, 11, 1, 16, 14, 15, board, T.BENCH_TOP),
            b(3, 14, 9, 11, 15, 10, wood), b(9, 14, 8, 12, 17, 11, steel),                                   // a hammer
            b(4, 14, 3, 12, 15, 6, steel), b(2, 14, 4, 4, 16, 6, wood),                                      // a saw
            b(12, 14, 3, 15, 18, 6, T.LOG_SIDE, T.LOG_TOP), b(4, 4, 5, 9, 8, 11, T.LOG_SIDE, T.LOG_TOP))     // timber waiting
        boxes[B.FURNACE] = arrayOf(
            b(0, 0, 0, 16, 13, 16, T.FURNACE_FRONT, T.FURNACE_SIDE), b(1, 13, 1, 15, 15, 15, stone), b(5, 15, 3, 11, 24, 9, T.STONE_BRICK), b(4, 24, 2, 12, 26, 10, stone))
        boxes[B.SMELTER] = arrayOf(
            b(0, 0, 0, 16, 10, 16, T.SMELTER, T.SMELTER_TOP), b(2, 10, 2, 14, 16, 14, T.BRICK), b(4, 16, 4, 12, 23, 12, T.BRICK), b(5, 23, 5, 11, 31, 11, T.BRICK, T.SMELTER_TOP),
            b(1, 9, 1, 15, 11, 15, steel), b(6, 0, 16, 10, 2, 20, stone), b(6, 2, 16, 10, 3, 20, T.EMBER_VENT))   // the pouring lip, glowing
        boxes[B.TANNING_RACK] = arrayOf(
            b(0, 0, 7, 2, 20, 9, wood), b(14, 0, 7, 16, 20, 9, wood), b(-1, 18, 7, 17, 20, 9, wood), b(0, 3, 7, 16, 5, 9, wood),
            b(3, 6, 7, 13, 17, 8, T.HIDE), b(2, 8, 7, 14, 14, 8, T.HIDE), b(5, 5, 7, 11, 18, 8, T.HIDE),             // a stretched hide
            b(1, 0, 11, 3, 10, 13, wood), b(13, 0, 11, 15, 10, 13, wood), b(9, 0, 11, 14, 4, 15, board, T.WATER))
        boxes[B.DRYING_RACK] = arrayOf(
            b(0, 0, 1, 2, 18, 3, wood), b(14, 0, 1, 16, 18, 3, wood), b(0, 0, 13, 2, 18, 15, wood), b(14, 0, 13, 16, 18, 15, wood),
            b(-1, 17, 1, 17, 19, 3, wood), b(-1, 17, 13, 17, 19, 15, wood), b(0, 18, 7, 16, 19, 8, wood),
            b(3, 8, 1, 5, 17, 2, T.JERKY), b(7, 6, 1, 9, 17, 2, T.JERKY), b(11, 9, 1, 13, 17, 2, T.JERKY),
            b(2, 9, 14, 4, 17, 15, T.JERKY), b(6, 7, 14, 8, 17, 15, T.JERKY), b(10, 8, 14, 12, 17, 15, T.JERKY), b(8, 10, 7, 10, 18, 8, T.JERKY))
        boxes[B.LOOM] = arrayOf(
            b(0, 0, 1, 2, 20, 4, wood), b(14, 0, 1, 16, 20, 4, wood), b(0, 0, 12, 2, 11, 15, wood), b(14, 0, 12, 16, 11, 15, wood),
            b(0, 8, 4, 2, 10, 12, wood), b(14, 8, 4, 16, 10, 12, wood), b(-1, 18, 1, 17, 20, 4, wood),
            b(2, 9, 2, 14, 18, 3, T.WARP), b(2, 7, 3, 14, 9, 13, T.WEAVE), b(1, 6, 11, 15, 10, 15, T.WEAVE), b(3, 0, 5, 13, 1, 11, board),   // threads, cloth and the roll
            b(3, 13, 3, 13, 14, 5, board))
        boxes[B.CHEST] = arrayOf(
            b(1, 0, 2, 15, 9, 14, T.CHEST_SIDE), b(0, 9, 1, 16, 14, 15, T.CHEST_SIDE), b(2, 14, 3, 14, 15, 13, T.CHEST_SIDE),
            b(3, 0, 1, 5, 15, 15, steel), b(11, 0, 1, 13, 15, 15, steel), b(7, 6, 14, 9, 11, 16, T.BRASS))
        boxes[B.BED] = arrayOf(b(1, 0, 0, 15, 4, 16, board), b(2, 4, 0, 14, 6, 16, T.CANVAS), b(1, 5, 5, 15, 7, 16, T.WEAVE), b(3, 6, 1, 13, 8, 4, T.CANVAS))
        boxes[B.WELL] = arrayOf(
            b(0, 0, 0, 16, 10, 3, T.WELL_SIDE, stone), b(0, 0, 13, 16, 10, 16, T.WELL_SIDE, stone), b(0, 0, 3, 3, 10, 13, T.WELL_SIDE, stone), b(13, 0, 3, 16, 10, 13, T.WELL_SIDE, stone),
            b(3, 0, 3, 13, 7, 13, T.WATER), b(0, 10, 7, 2, 26, 9, wood), b(14, 10, 7, 16, 26, 9, wood), b(2, 20, 7, 14, 22, 9, wood),
            b(-2, 25, 1, 18, 27, 15, T.THATCH), b(-1, 27, 4, 17, 29, 12, T.THATCH), b(7, 16, 7, 8, 20, 8, T.CANVAS), b(5, 11, 5, 11, 16, 11, board, T.WATER))
        boxes[B.CAMPFIRE] = arrayOf(
            b(2, 0, 7, 14, 3, 9, wood), b(7, 1, 2, 9, 4, 14, wood), b(0, 0, 5, 3, 3, 8, stone), b(13, 0, 8, 16, 3, 11, stone), b(5, 0, 0, 8, 3, 3, stone), b(9, 0, 13, 12, 3, 16, stone),
            b(1, 0, 11, 4, 2, 14, stone), b(12, 0, 2, 15, 2, 5, stone))
        boxes[B.HEARTH] = arrayOf(
            b(0, 0, 0, 16, 4, 16, stone), b(1, 4, 1, 15, 10, 15, T.HEARTH_SIDE, T.HEARTH_TOP), b(0, 4, 0, 3, 14, 3, T.POLISHED), b(13, 4, 0, 16, 14, 3, T.POLISHED), b(0, 4, 13, 3, 14, 16, T.POLISHED), b(13, 4, 13, 16, 14, 16, T.POLISHED))
        boxes[B.WAYSTONE] = arrayOf(
            b(1, 0, 1, 15, 3, 15, stone), b(3, 3, 3, 13, 6, 13, T.STONE_BRICK), b(4, 6, 5, 12, 26, 11, T.WAYSTONE, stone), b(5, 26, 6, 11, 29, 10, stone), b(6, 31, 6, 10, 35, 10, T.AETHER_LAMP))
        boxes[B.AETHER_FORGE] = arrayOf(
            b(1, 0, 1, 15, 4, 15, T.BRASS), b(3, 4, 3, 13, 9, 13, T.FORGE_SIDE, T.FORGE_TOP), b(-1, 9, 5, 17, 13, 11, steel), b(3, 13, 6, 13, 14, 10, T.FORGE_TOP),
            b(0, 4, 0, 2, 22, 2, T.BRASS), b(14, 4, 0, 16, 22, 2, T.BRASS), b(0, 20, 0, 16, 22, 2, T.BRASS), b(6, 15, 0, 10, 20, 2, T.AETHER_LAMP))
        boxes[B.DOOR] = arrayOf(b(0, 0, 6, 16, 16, 9, T.DOOR))
        boxes[B.DOOR_OPEN] = arrayOf(b(0, 0, 0, 3, 16, 16, T.DOOR))
        boxes[B.GATE] = arrayOf(b(0, 0, 6, 2, 15, 10, wood), b(14, 0, 6, 16, 15, 10, wood), b(2, 3, 7, 14, 5, 9, board), b(2, 10, 7, 14, 12, 9, board), b(4, 1, 7, 6, 14, 9, board), b(10, 1, 7, 12, 14, 9, board), b(7, 1, 7, 9, 14, 9, board))
        boxes[B.GATE_OPEN] = arrayOf(b(0, 0, 6, 2, 15, 10, wood), b(14, 0, 6, 16, 15, 10, wood), b(0, 3, 10, 2, 5, 18, board), b(0, 10, 10, 2, 12, 18, board), b(0, 1, 13, 2, 14, 15, board), b(14, 3, 10, 16, 5, 18, board), b(14, 10, 10, 16, 12, 18, board), b(14, 1, 13, 16, 14, 15, board))
        boxes[B.LADDER] = arrayOf(b(1, 0, 0, 3, 16, 2, wood), b(13, 0, 0, 15, 16, 2, wood), b(3, 2, 0, 13, 4, 2, board), b(3, 7, 0, 13, 9, 2, board), b(3, 12, 0, 13, 14, 2, board))
        boxes[B.DEEP_GATE] = arrayOf(
            b(-8, 0, 2, 24, 3, 14, T.STONE_BRICK, T.POLISHED), b(-8, 3, 5, -2, 34, 11, T.BASALT), b(18, 3, 5, 24, 34, 11, T.BASALT), b(-10, 34, 4, 26, 40, 12, T.STONE_BRICK, T.POLISHED),
            b(-2, 3, 7, 18, 34, 9, T.DEEP), b(5, 40, 6, 11, 46, 10, T.AETHER_LAMP), b(-6, 40, 6, -3, 43, 10, T.BASALT), b(19, 40, 6, 22, 43, 10, T.BASALT))
        for ((id, t) in listOf(B.OBELISK to T.OBELISK, B.OBELISK_LIT to T.OBELISK_LIT)) boxes[id] = arrayOf(b(-3, 0, -3, 19, 3, 19, T.POLISHED), b(0, 3, 0, 16, 6, 16, T.OBSIDIAN), b(2, 6, 2, 14, 32, 14, t), b(3, 32, 3, 13, 50, 13, t), b(5, 50, 5, 11, 58, 11, if (id == B.OBELISK_LIT) T.HEART else T.OBSIDIAN))
        boxes[B.HEART] = arrayOf(b(-4, 0, -4, 20, 3, 20, T.POLISHED), b(3, 3, 3, 13, 8, 13, T.OBSIDIAN), b(3, 14, 3, 13, 24, 13, T.HEART), b(5, 11, 5, 11, 27, 11, T.HEART), b(1, 17, 6, 15, 21, 10, T.HEART), b(6, 17, 1, 10, 21, 15, T.HEART))
        boxes[B.CONSOLE] = arrayOf(b(1, 0, 3, 15, 9, 13, T.HULL), b(0, 9, 2, 16, 12, 15, T.HULL, T.CONSOLE), b(2, 12, 2, 14, 21, 4, T.CONSOLE, T.HULL))
        boxes[B.TELESCOPE] = arrayOf(b(3, 0, 3, 13, 2, 13, T.PLANKS), b(7, 2, 7, 9, 14, 9, wood), b(5, 13, 1, 11, 19, 9, T.BRASS), b(4, 16, 7, 12, 24, 15, T.BRASS), b(5, 20, 13, 11, 26, 19, T.BRASS, T.LENS), b(6, 11, 0, 10, 15, 3, steel))
        boxes[B.POD] = arrayOf(b(-4, 0, 1, 20, 5, 15, T.HULL), b(-3, 5, 2, 19, 11, 14, T.LENS), b(-5, 0, 0, -3, 12, 16, T.HULL), b(19, 0, 0, 21, 12, 16, T.HULL), b(-3, 11, 5, 19, 12, 11, T.HULL))
        boxes[B.WAYGATE] = arrayOf(b(-8, 0, -3, 24, 1, 19, T.BRASS), b(-6, 1, -1, 22, 2, 17, T.POLISHED, T.LENS))
        boxes[B.STATION] = arrayOf(b(2, 0, 4, 14, 2, 12, T.HULL), b(6, 2, 6, 10, 14, 10, T.BRASS), b(-2, 14, 6, 18, 27, 10, T.CONSOLE, T.HULL), b(-3, 27, 5, 19, 29, 11, T.BRASS), b(5, 29, 6, 11, 33, 10, T.AETHER_LAMP))
        boxes[B.THINKER] = arrayOf(b(1, 0, 1, 15, 2, 15, T.POLISHED), b(3, 2, 4, 13, 21, 12, T.STONE), b(4, 5, 3, 12, 18, 13, T.OBELISK_LIT), b(4, 21, 5, 12, 25, 11, T.STONE), b(6, 27, 6, 10, 31, 10, T.AETHER_LAMP))
        boxes[B.COUNTER] = arrayOf(b(0, 0, 4, 16, 13, 12, board), b(-1, 13, 3, 17, 15, 13, wood, T.BENCH_TOP), b(3, 15, 6, 7, 17, 10, T.BRASS), b(4, 17, 7, 6, 18, 9, T.BRASS), b(10, 15, 5, 14, 16, 10, T.CANVAS), b(1, 1, 12, 15, 12, 13, T.TIMBER))
        boxes[B.LANTERN] = arrayOf(b(3, 0, 3, 13, 2, 13, steel), b(4, 2, 4, 12, 11, 12, T.LANTERN), b(3, 11, 3, 13, 13, 13, steel), b(6, 13, 6, 10, 15, 10, steel))
        boxes[B.URN] = arrayOf(b(5, 0, 5, 11, 2, 11, T.BRICK), b(3, 2, 3, 13, 9, 13, T.BRICK), b(5, 9, 5, 11, 11, 11, T.BRICK), b(4, 11, 4, 12, 13, 12, T.BRICK, T.BASALT))
        boxes[B.FENCE] = arrayOf(b(6, 0, 6, 10, 17, 10, wood, T.LOG_TOP))      // the rails reach out to neighbors in the mesher
    }
}
