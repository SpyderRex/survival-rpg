package com.spyderrex.sigilwild.engine

/** Texture tiles in the generated atlas (16 per row). */
object T {
    const val GRASS_TOP = 0; const val GRASS_SIDE = 1; const val DIRT = 2; const val STONE = 3
    const val SAND = 4; const val WATER = 5; const val LOG_TOP = 6; const val LOG_SIDE = 7
    const val LEAVES = 8; const val PLANKS = 9; const val COBBLE = 10; const val GLASS = 11
    const val COAL_ORE = 12; const val IRON_ORE = 13; const val AETHER_ORE = 14; const val SNOW = 15
    const val SNOW_SIDE = 16; const val ICE = 17; const val CLAY = 18; const val BRICK = 19
    const val TORCH = 20; const val BENCH_TOP = 21; const val BENCH_SIDE = 22; const val FURNACE_FRONT = 23
    const val FURNACE_SIDE = 24; const val CHEST_FRONT = 25; const val CHEST_SIDE = 26; const val ANCIENT = 27
    const val ANCIENT_FLOOR = 28; const val GLYPH_OFF = 29; const val GLYPH_ON = 30; const val RUNE0 = 31 // 31..36
    const val RUNE_LIT = 37; const val ALTAR_TOP = 38; const val ALTAR_SIDE = 39; const val SEAL = 40
    const val FLOWER_RED = 41; const val MOONBLOOM = 42; const val TALL_GRASS = 43; const val MUSHROOM = 44
    const val CACTUS_SIDE = 45; const val CACTUS_TOP = 46; const val BERRY = 47; const val BEDROCK = 48
    const val LANTERN = 49; const val MOSSY = 50; const val BED_TOP = 51; const val BED_SIDE = 52
    const val PLATE = 53; const val PALE_LOG = 54; const val PALE_LOG_TOP = 55; const val VIOLET_LEAVES = 56
    const val PEDESTAL = 57; const val PEDESTAL_EMPTY = 58; const val TABLET = 59; const val ALTAR_USED = 60
    const val SANDSTONE = 61; const val MUD = 62; const val REED = 63
    const val CAMPFIRE = 64; const val DOOR = 65; const val DOOR_OPEN = 66; const val LADDER = 67
    const val THATCH = 68; const val STONE_BRICK = 69; const val GRAVEL = 70; const val THATCH_SIDE = 71
    const val CAIRN = 72; const val CAIRN_TOP = 73; const val CRACKED_BRICK = 74; const val URN = 75
    const val ROOF_TILES = 76; const val PALE_PLANKS = 77; const val TIMBER = 78; const val POLISHED = 79; const val BOOKSHELF = 80; const val HEARTH_SIDE = 81; const val HEARTH_TOP = 82
    const val FARMLAND = 83; const val CROPS = 84; const val FENCE = 85
    const val ASH = 86; const val BASALT = 87; const val BASALT_TOP = 88; const val EMBER_VENT = 89; const val MYCEL_TOP = 90; const val MYCEL_SIDE = 91
    const val STEM = 92; const val CAP_RED = 93; const val CAP_BLUE = 94; const val BLOSSOM = 95
    const val WELL_TOP = 96; const val WELL_SIDE = 97; const val SMELTER = 98; const val SMELTER_TOP = 99; const val TANNING = 100; const val DRYING = 101
    const val LOOM = 102; const val GATE = 103; const val GATE_OPEN = 104; const val SPIKES = 105; const val SPROUT = 106; const val ROOTS = 107
    const val PEBBLES = 108; const val BRANCH = 109; const val AETHER_LAMP = 110; const val BRASS = 111; const val SKYGLASS = 112; const val FORGE_SIDE = 113; const val FORGE_TOP = 114; const val CLOCK = 115; const val WAYSTONE = 116
    const val STEEL = 117; const val HIDE = 118; const val JERKY = 119; const val WARP = 120; const val WEAVE = 121; const val CANVAS = 122; const val DEEP = 123
    // other worlds
    const val LAVA = 124; const val CRYSTAL = 125; const val DUST = 126; const val CORAL = 127; const val FROND = 128; const val BULB = 129; const val PODS = 130; const val GEAR = 131
    const val MARBLE = 132; const val OBSIDIAN = 133; const val FLESH = 134; const val EYE = 135; const val OBELISK = 136; const val OBELISK_LIT = 137; const val HEART = 138; const val STAR_ORE = 139
    const val HULL = 140; const val CONSOLE = 141; const val CLOUD = 142; const val LENS = 143
    // under the sea
    const val KELP = 144; const val KELP_TOP = 145; const val SEAGRASS = 146; const val SEA_FAN = 147; const val ANEMONE = 148; const val GLOWWEED = 149; const val TUBEWORM = 150
    const val BRAIN_CORAL = 151; const val FIRE_CORAL = 152; const val BLUE_CORAL = 153; const val SPONGE = 154; const val SMOKER = 155; const val NODULES = 156; const val CLAM = 157; const val OOZE = 158
    const val PGLASS = 159; const val GLOW_CORAL = 160; const val SEA_LILY = 161; const val OLD_BONE = 162; const val HATCH = 163; const val SUNKEN = 164; const val SUNKEN_LIT = 165; const val TIDE_BELL = 166
    // in the caves
    const val MOSS = 167; const val GLOWWORMS = 168; const val DRIP = 169; const val WEB = 170; const val TREASURE = 171; const val PAINT_HUNT = 172; const val PAINT_HANDS = 173; const val PAINT_STARS = 174; const val GEM_V = 175; const val GEM_C = 176; const val GEM_ROCK = 177
    const val COUNT = 178
}

object Shape { const val CUBE = 0; const val CROSS = 1; const val FLAT = 2; const val LIQUID = 3; const val TORCH = 4; const val PROP = 5 }
object Tool { const val NONE = 0; const val PICK = 1; const val AXE = 2; const val SHOVEL = 3 }

class BlockDef(
    val id: Int,
    val name: String,
    val shape: Int = Shape.CUBE,
    val solid: Boolean = true,
    val opaque: Boolean = true,
    val light: Int = 0,
    val hardness: Float = 1f,
    val tool: Int = Tool.NONE,
    val tier: Int = 0,          // pick tier needed for a drop
    val top: Int = 0,
    val side: Int = top,
    val bottom: Int = top,
    var drop: Int = id,
    val breakable: Boolean = true,
    val translucent: Boolean = false,
    val replaceable: Boolean = false,
    val interact: Boolean = false,
)

/** Every block. Ids are also the item ids of the block items. */
object B {
    const val AIR = 0; const val GRASS = 1; const val DIRT = 2; const val STONE = 3; const val SAND = 4; const val WATER = 5
    const val LOG = 6; const val LEAVES = 7; const val PLANKS = 8; const val COBBLE = 9; const val GLASS = 10
    const val COAL_ORE = 11; const val IRON_ORE = 12; const val AETHER_ORE = 13; const val SNOW = 14; const val ICE = 15
    const val CLAY = 16; const val BRICK = 17; const val TORCH = 18; const val BENCH = 19; const val FURNACE = 20
    const val CHEST = 21; const val ANCIENT = 22; const val ANCIENT_FLOOR = 23; const val GLYPH_OFF = 24; const val GLYPH_ON = 25
    const val RUNE0 = 26   // 26..31: six runes
    const val RUNE_LIT = 32; const val ALTAR = 33; const val SEAL = 34; const val FLOWER_RED = 35; const val MOONBLOOM = 36
    const val TALL_GRASS = 37; const val MUSHROOM = 38; const val CACTUS = 39; const val BERRY_BUSH = 40; const val BEDROCK = 41
    const val LANTERN = 42; const val MOSSY = 43; const val BED = 44; const val PLATE = 45; const val PALE_LOG = 46
    const val VIOLET_LEAVES = 47; const val PEDESTAL = 48; const val PEDESTAL_EMPTY = 49; const val TABLET = 50
    const val ALTAR_USED = 51; const val SANDSTONE = 52; const val MUD = 53; const val REED = 54; const val SNOW_GRASS = 55
    const val CAMPFIRE = 56; const val DOOR = 57; const val DOOR_OPEN = 58; const val LADDER = 59; const val THATCH = 60
    const val STONE_BRICK = 61; const val GRAVEL = 62; const val CAIRN = 63; const val CRACKED_BRICK = 64; const val URN = 65
    const val HEARTH = 66; const val ROOF_TILES = 67; const val PALE_PLANKS = 68; const val TIMBER = 69; const val POLISHED_STONE = 70; const val BOOKSHELF = 71; const val FARMLAND = 72; const val CROPS = 73; const val FENCE = 74
    const val ASH = 75; const val BASALT = 76; const val EMBER_VENT = 77; const val MYCEL = 78; const val STEM = 79; const val CAP_RED = 80; const val CAP_BLUE = 81; const val BLOSSOM_LEAVES = 82
    const val WELL = 83; const val SMELTER = 84; const val TANNING_RACK = 85; const val DRYING_RACK = 86; const val LOOM = 87
    const val GATE = 88; const val GATE_OPEN = 89; const val SPIKES = 90; const val SPROUT_WHEAT = 91; const val SPROUT_ROOT = 92; const val ROOTS = 93
    const val LOOSE_STONES = 94; const val FALLEN_BRANCH = 95; const val AETHER_LAMP = 96; const val BRASS = 97; const val SKYGLASS = 98; const val AETHER_FORGE = 99; const val CLOCK = 100; const val WAYSTONE = 101; const val DEEP_GATE = 102
    const val LAVA = 103; const val CRYSTAL = 104; const val DUST = 105; const val CORAL = 106; const val FROND = 107; const val BULB = 108; const val PODS = 109; const val GEAR = 110
    const val MARBLE = 111; const val OBSIDIAN = 112; const val FLESH = 113; const val EYE = 114; const val OBELISK = 115; const val OBELISK_LIT = 116; const val HEART = 117; const val STAR_ORE = 118
    const val HULL = 119; const val CONSOLE = 120; const val CLOUD = 121; const val TELESCOPE = 122; const val POD = 123; const val WAYGATE = 124; const val STATION = 125; const val COUNTER = 126; const val THINKER = 127
    // ---- under the sea. These have no item of the same number: what each one leaves you with is its drop
    const val KELP = 128; const val KELP_TOP = 129; const val SEAGRASS = 130; const val SEA_FAN = 131; const val ANEMONE = 132; const val GLOWWEED = 133; const val TUBEWORM = 134
    const val BRAIN_CORAL = 135; const val FIRE_CORAL = 136; const val BLUE_CORAL = 137; const val SPONGE = 138; const val SMOKER = 139; const val NODULES = 140; const val CLAM = 141; const val OOZE = 142
    const val PGLASS = 143; const val GLOW_CORAL = 144; const val SEA_LILY = 145; const val OLD_BONE = 146; const val HATCH = 147; const val SUNKEN = 148; const val SUNKEN_LIT = 149; const val TIDE_BELL = 150
    // ---- in the caves; no items of the same number here either
    const val MOSS = 151; const val GLOWWORMS = 152; const val STALAGMITE = 153; const val STALACTITE = 154; const val WEB = 155; const val TREASURE = 156; const val PAINT_HUNT = 157; const val PAINT_HANDS = 158; const val PAINT_STARS = 159
    const val GEM_V = 160; const val GEM_V_TIP = 161; const val GEM_C = 162; const val GEM_C_TIP = 163; const val GEM_ROCK = 164
    const val COUNT = 165
    /** Items for the sea's blocks (see I). */
    const val I_PEARL = 266; const val I_KELP = 267; const val I_SHELL = 269; const val I_GEL = 270; const val I_CORAL = 271; const val I_SPONGE = 272; const val I_PGLASS = 280; const val I_GLOWCORAL = 281; const val I_SUNKEN = 282

    val RUNE_NAMES = listOf("Ash", "Tide", "Thorn", "Gale", "Bone", "Star")
    val defs = arrayOfNulls<BlockDef>(256)
    private fun d(b: BlockDef) { defs[b.id] = b }

    init {
        d(BlockDef(AIR, "Air", solid = false, opaque = false, breakable = false, replaceable = true))
        d(BlockDef(GRASS, "Grass", hardness = 0.6f, tool = Tool.SHOVEL, top = T.GRASS_TOP, side = T.GRASS_SIDE, bottom = T.DIRT, drop = DIRT))
        d(BlockDef(DIRT, "Dirt", hardness = 0.5f, tool = Tool.SHOVEL, top = T.DIRT))
        d(BlockDef(STONE, "Stone", hardness = 1.6f, tool = Tool.PICK, tier = 1, top = T.STONE, drop = COBBLE))
        d(BlockDef(SAND, "Sand", hardness = 0.5f, tool = Tool.SHOVEL, top = T.SAND))
        d(BlockDef(WATER, "Water", shape = Shape.LIQUID, solid = false, opaque = false, breakable = false, top = T.WATER, translucent = true, replaceable = true))
        d(BlockDef(LOG, "Log", hardness = 1.4f, tool = Tool.AXE, top = T.LOG_TOP, side = T.LOG_SIDE))
        d(BlockDef(LEAVES, "Leaves", opaque = false, hardness = 0.25f, top = T.LEAVES, drop = -1))
        d(BlockDef(PLANKS, "Planks", hardness = 1.0f, tool = Tool.AXE, top = T.PLANKS))
        d(BlockDef(COBBLE, "Cobblestone", hardness = 1.8f, tool = Tool.PICK, tier = 1, top = T.COBBLE))
        d(BlockDef(GLASS, "Glass", opaque = false, hardness = 0.4f, top = T.GLASS, drop = -1))
        d(BlockDef(COAL_ORE, "Coal Ore", hardness = 2f, tool = Tool.PICK, tier = 1, top = T.COAL_ORE, drop = 129))
        d(BlockDef(IRON_ORE, "Iron Ore", hardness = 2.6f, tool = Tool.PICK, tier = 2, top = T.IRON_ORE))
        d(BlockDef(AETHER_ORE, "Aether Vein", hardness = 3.2f, tool = Tool.PICK, tier = 3, top = T.AETHER_ORE, light = 7, drop = 131))
        d(BlockDef(SNOW, "Snow", hardness = 0.3f, tool = Tool.SHOVEL, top = T.SNOW))
        d(BlockDef(ICE, "Ice", opaque = false, hardness = 0.6f, tool = Tool.PICK, top = T.ICE, translucent = true, drop = -1))
        d(BlockDef(CLAY, "Clay", hardness = 0.7f, tool = Tool.SHOVEL, top = T.CLAY))
        d(BlockDef(BRICK, "Brick", hardness = 2.2f, tool = Tool.PICK, tier = 1, top = T.BRICK))
        d(BlockDef(TORCH, "Torch", shape = Shape.TORCH, solid = false, opaque = false, light = 14, hardness = 0.05f, top = T.TORCH))
        d(BlockDef(BENCH, "Workbench", shape = Shape.PROP, opaque = false, hardness = 1.2f, tool = Tool.AXE, top = T.BENCH_TOP, side = T.BENCH_SIDE, bottom = T.PLANKS, interact = true))
        d(BlockDef(FURNACE, "Furnace", shape = Shape.PROP, opaque = false, hardness = 2.2f, tool = Tool.PICK, tier = 1, top = T.FURNACE_SIDE, side = T.FURNACE_FRONT, light = 6, interact = true))
        d(BlockDef(CHEST, "Chest", shape = Shape.PROP, opaque = false, hardness = 1.2f, tool = Tool.AXE, top = T.CHEST_SIDE, side = T.CHEST_FRONT, interact = true))
        d(BlockDef(ANCIENT, "Ancient Stone", hardness = 99f, top = T.ANCIENT, breakable = false))
        d(BlockDef(ANCIENT_FLOOR, "Ancient Floor", hardness = 99f, top = T.ANCIENT_FLOOR, breakable = false))
        d(BlockDef(GLYPH_OFF, "Dark Stone", hardness = 99f, top = T.GLYPH_OFF, breakable = false, interact = true))
        d(BlockDef(GLYPH_ON, "Glowing Stone", hardness = 99f, top = T.GLYPH_ON, light = 9, breakable = false, interact = true))
        for (i in 0 until 6) d(BlockDef(RUNE0 + i, "Rune of " + RUNE_NAMES[i], hardness = 99f, top = T.ANCIENT, side = T.RUNE0 + i, breakable = false, interact = true))
        d(BlockDef(RUNE_LIT, "Waking Rune", hardness = 99f, top = T.ANCIENT, side = T.RUNE_LIT, light = 10, breakable = false, interact = true))
        d(BlockDef(ALTAR, "Altar", hardness = 99f, top = T.ALTAR_TOP, side = T.ALTAR_SIDE, light = 8, breakable = false, interact = true))
        d(BlockDef(SEAL, "Seal", opaque = false, hardness = 99f, top = T.SEAL, light = 5, breakable = false, translucent = true, interact = true))
        d(BlockDef(FLOWER_RED, "Emberleaf", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.05f, top = T.FLOWER_RED, replaceable = true))
        d(BlockDef(MOONBLOOM, "Moonbloom", shape = Shape.CROSS, solid = false, opaque = false, light = 6, hardness = 0.05f, top = T.MOONBLOOM, replaceable = true))
        d(BlockDef(TALL_GRASS, "Tall Grass", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.02f, top = T.TALL_GRASS, drop = 133, replaceable = true))
        d(BlockDef(MUSHROOM, "Glowcap", shape = Shape.CROSS, solid = false, opaque = false, light = 5, hardness = 0.05f, top = T.MUSHROOM, replaceable = true))
        d(BlockDef(CACTUS, "Cactus", opaque = false, hardness = 0.5f, top = T.CACTUS_TOP, side = T.CACTUS_SIDE))
        d(BlockDef(BERRY_BUSH, "Duskberry Bush", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.1f, top = T.BERRY, drop = 140, replaceable = true))
        d(BlockDef(BEDROCK, "Bedrock", top = T.BEDROCK, breakable = false, hardness = 99f))
        d(BlockDef(LANTERN, "Lantern", shape = Shape.PROP, opaque = false, light = 15, hardness = 0.5f, top = T.LANTERN))
        d(BlockDef(MOSSY, "Mossy Ancient Stone", hardness = 99f, top = T.MOSSY, breakable = false))
        d(BlockDef(BED, "Bedroll", shape = Shape.PROP, opaque = false, solid = false, hardness = 0.3f, top = T.BED_TOP, side = T.BED_SIDE, interact = true))
        d(BlockDef(PLATE, "Pressure Plate", shape = Shape.FLAT, solid = false, opaque = false, hardness = 99f, top = T.PLATE, breakable = false))
        d(BlockDef(PALE_LOG, "Paleheart Log", hardness = 1.4f, tool = Tool.AXE, top = T.PALE_LOG_TOP, side = T.PALE_LOG))
        d(BlockDef(VIOLET_LEAVES, "Violet Leaves", opaque = false, light = 2, hardness = 0.25f, top = T.VIOLET_LEAVES, drop = -1))
        d(BlockDef(PEDESTAL, "Echo Pedestal", hardness = 99f, top = T.PEDESTAL, side = T.ALTAR_SIDE, light = 11, breakable = false, interact = true))
        d(BlockDef(PEDESTAL_EMPTY, "Empty Pedestal", hardness = 99f, top = T.PEDESTAL_EMPTY, side = T.ALTAR_SIDE, breakable = false))
        d(BlockDef(TABLET, "Inscribed Tablet", hardness = 99f, top = T.ANCIENT, side = T.TABLET, light = 4, breakable = false, interact = true))
        d(BlockDef(ALTAR_USED, "Quiet Altar", hardness = 99f, top = T.ALTAR_USED, side = T.ALTAR_SIDE, breakable = false, interact = true))
        d(BlockDef(SANDSTONE, "Sandstone", hardness = 1.2f, tool = Tool.PICK, tier = 1, top = T.SANDSTONE))
        d(BlockDef(MUD, "Mud", hardness = 0.5f, tool = Tool.SHOVEL, top = T.MUD))
        d(BlockDef(REED, "Reed", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.05f, top = T.REED, drop = 133, replaceable = true))
        d(BlockDef(CAMPFIRE, "Campfire", shape = Shape.PROP, opaque = false, solid = false, light = 13, hardness = 0.4f, top = T.CAMPFIRE, interact = true))
        d(BlockDef(DOOR, "Door", shape = Shape.PROP, opaque = false, hardness = 1.0f, tool = Tool.AXE, top = T.DOOR, interact = true))
        d(BlockDef(DOOR_OPEN, "Open Door", shape = Shape.PROP, opaque = false, solid = false, hardness = 1.0f, tool = Tool.AXE, top = T.DOOR_OPEN, drop = DOOR, interact = true))
        d(BlockDef(LADDER, "Ladder", shape = Shape.PROP, opaque = false, solid = false, hardness = 0.4f, tool = Tool.AXE, top = T.LADDER))
        d(BlockDef(THATCH, "Thatch", hardness = 0.4f, top = T.THATCH, side = T.THATCH_SIDE))
        d(BlockDef(STONE_BRICK, "Stone Bricks", hardness = 2.0f, tool = Tool.PICK, tier = 1, top = T.STONE_BRICK))
        d(BlockDef(GRAVEL, "Gravel", hardness = 0.6f, tool = Tool.SHOVEL, top = T.GRAVEL))
        d(BlockDef(CAIRN, "Waycairn", hardness = 1.8f, tool = Tool.PICK, tier = 1, top = T.CAIRN_TOP, side = T.CAIRN, drop = COBBLE))
        d(BlockDef(CRACKED_BRICK, "Cracked Bricks", hardness = 1.4f, tool = Tool.PICK, tier = 1, top = T.CRACKED_BRICK, drop = COBBLE))
        d(BlockDef(URN, "Old Urn", shape = Shape.PROP, opaque = false, solid = false, hardness = 0.15f, top = T.URN, drop = -1))
        d(BlockDef(HEARTH, "Hearthstone", shape = Shape.PROP, opaque = false, hardness = 2.0f, tool = Tool.PICK, light = 13, top = T.HEARTH_TOP, side = T.HEARTH_SIDE, interact = true))
        d(BlockDef(ROOF_TILES, "Roof Tiles", hardness = 1.4f, tool = Tool.PICK, top = T.ROOF_TILES))
        d(BlockDef(PALE_PLANKS, "Paleheart Planks", hardness = 1.0f, tool = Tool.AXE, top = T.PALE_PLANKS))
        d(BlockDef(TIMBER, "Timber Frame", hardness = 1.2f, tool = Tool.AXE, top = T.TIMBER))
        d(BlockDef(POLISHED_STONE, "Polished Stone", hardness = 2.0f, tool = Tool.PICK, tier = 1, top = T.POLISHED))
        d(BlockDef(BOOKSHELF, "Bookshelf", hardness = 1.0f, tool = Tool.AXE, top = T.PLANKS, side = T.BOOKSHELF))
        d(BlockDef(FARMLAND, "Farmland", hardness = 0.5f, tool = Tool.SHOVEL, top = T.FARMLAND, side = T.DIRT, drop = DIRT))
        d(BlockDef(CROPS, "Duskwheat", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.05f, top = T.CROPS, drop = -1))
        d(BlockDef(FENCE, "Fence", shape = Shape.PROP, opaque = false, solid = true, hardness = 0.8f, tool = Tool.AXE, top = T.FENCE))
        d(BlockDef(ASH, "Ash", hardness = 0.5f, tool = Tool.SHOVEL, top = T.ASH, drop = ASH))
        d(BlockDef(BASALT, "Basalt", hardness = 2.2f, tool = Tool.PICK, top = T.BASALT_TOP, side = T.BASALT, drop = BASALT))
        d(BlockDef(EMBER_VENT, "Ember Vent", hardness = 2.0f, tool = Tool.PICK, light = 11, top = T.EMBER_VENT, drop = BASALT))
        d(BlockDef(MYCEL, "Mycelium", hardness = 0.6f, tool = Tool.SHOVEL, top = T.MYCEL_TOP, side = T.MYCEL_SIDE, bottom = T.DIRT, drop = DIRT))
        d(BlockDef(STEM, "Mushroom Stem", hardness = 1.0f, tool = Tool.AXE, top = T.STEM, drop = STEM))
        d(BlockDef(CAP_RED, "Red Cap", hardness = 0.4f, top = T.CAP_RED, drop = CAP_RED))
        d(BlockDef(CAP_BLUE, "Glowcap Crown", hardness = 0.4f, light = 8, top = T.CAP_BLUE, drop = CAP_BLUE))
        d(BlockDef(BLOSSOM_LEAVES, "Blossom", opaque = false, hardness = 0.25f, top = T.BLOSSOM, drop = -1))
        d(BlockDef(WELL, "Well", shape = Shape.PROP, opaque = false, hardness = 2.0f, tool = Tool.PICK, top = T.WELL_TOP, side = T.WELL_SIDE, bottom = T.COBBLE, interact = true))
        d(BlockDef(SMELTER, "Smelter", shape = Shape.PROP, opaque = false, hardness = 2.2f, tool = Tool.PICK, light = 10, top = T.SMELTER_TOP, side = T.SMELTER, bottom = T.COBBLE, interact = true))
        d(BlockDef(TANNING_RACK, "Tanning Rack", shape = Shape.PROP, opaque = false, solid = true, hardness = 0.8f, tool = Tool.AXE, top = T.TANNING, interact = true))
        d(BlockDef(DRYING_RACK, "Drying Rack", shape = Shape.PROP, opaque = false, solid = true, hardness = 0.8f, tool = Tool.AXE, top = T.DRYING, interact = true))
        d(BlockDef(LOOM, "Loom", shape = Shape.PROP, opaque = false, hardness = 1.2f, tool = Tool.AXE, top = T.PLANKS, side = T.LOOM, interact = true))
        d(BlockDef(GATE, "Gate", shape = Shape.PROP, opaque = false, hardness = 0.9f, tool = Tool.AXE, top = T.GATE, interact = true))
        d(BlockDef(GATE_OPEN, "Open Gate", shape = Shape.PROP, opaque = false, solid = false, hardness = 0.9f, tool = Tool.AXE, top = T.GATE_OPEN, drop = GATE, interact = true))
        d(BlockDef(SPIKES, "Spike Trap", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.6f, tool = Tool.AXE, top = T.SPIKES))
        d(BlockDef(SPROUT_WHEAT, "Duskwheat Sprouts", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.05f, top = T.SPROUT, drop = -1))
        d(BlockDef(SPROUT_ROOT, "Emberroot Sprouts", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.05f, top = T.SPROUT, drop = -1))
        d(BlockDef(ROOTS, "Emberroot", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.05f, top = T.ROOTS, drop = -1))
        d(BlockDef(LOOSE_STONES, "Loose Stones", shape = Shape.FLAT, solid = false, opaque = false, hardness = 0.15f, top = T.PEBBLES, side = T.PEBBLES, drop = -1, replaceable = true))
        d(BlockDef(FALLEN_BRANCH, "Fallen Branch", shape = Shape.FLAT, solid = false, opaque = false, hardness = 0.15f, top = T.BRANCH, side = T.BRANCH, drop = -1, replaceable = true))
        d(BlockDef(AETHER_LAMP, "Aether Lamp", hardness = 1.0f, tool = Tool.PICK, light = 15, opaque = false, top = T.AETHER_LAMP))
        d(BlockDef(BRASS, "Brass Gearwork", hardness = 2.0f, tool = Tool.PICK, top = T.BRASS))
        d(BlockDef(SKYGLASS, "Skyglass", opaque = false, hardness = 0.5f, top = T.SKYGLASS))
        d(BlockDef(AETHER_FORGE, "Aether Forge", shape = Shape.PROP, opaque = false, hardness = 2.5f, tool = Tool.PICK, light = 12, top = T.FORGE_TOP, side = T.FORGE_SIDE, bottom = T.BRASS, interact = true))
        d(BlockDef(WAYSTONE, "Waystone", shape = Shape.PROP, opaque = false, hardness = 2.5f, tool = Tool.PICK, light = 8, top = T.WAYSTONE, side = T.WAYSTONE, bottom = T.COBBLE, interact = true))
        d(BlockDef(DEEP_GATE, "Deepgate", shape = Shape.PROP, opaque = false, hardness = 2.5f, tool = Tool.PICK, light = 11, top = T.DEEP, side = T.DEEP, interact = true))
        d(BlockDef(LAVA, "Molten Rock", hardness = 99f, light = 14, top = T.LAVA, breakable = false))
        d(BlockDef(CRYSTAL, "Living Crystal", opaque = false, hardness = 0.9f, tool = Tool.PICK, light = 8, top = T.CRYSTAL, drop = 237))
        d(BlockDef(DUST, "Moon Dust", hardness = 0.5f, tool = Tool.SHOVEL, top = T.DUST))
        d(BlockDef(CORAL, "Coral", hardness = 0.7f, tool = Tool.PICK, light = 4, top = T.CORAL))
        d(BlockDef(FROND, "Strange Frond", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.05f, top = T.FROND, drop = 133, replaceable = true))
        d(BlockDef(BULB, "Lantern Bulb", shape = Shape.CROSS, solid = false, opaque = false, light = 9, hardness = 0.05f, top = T.BULB, drop = 138, replaceable = true))
        d(BlockDef(PODS, "Starfruit", shape = Shape.CROSS, solid = false, opaque = false, light = 3, hardness = 0.1f, top = T.PODS, drop = 240, replaceable = true))
        d(BlockDef(GEAR, "Great Gear", hardness = 1.8f, tool = Tool.PICK, top = T.BRASS, side = T.GEAR))
        d(BlockDef(MARBLE, "White Marble", hardness = 1.6f, tool = Tool.PICK, top = T.MARBLE))
        d(BlockDef(OBSIDIAN, "Black Glass", hardness = 2.4f, tool = Tool.PICK, top = T.OBSIDIAN))
        d(BlockDef(FLESH, "Soft Ground", hardness = 0.6f, tool = Tool.SHOVEL, top = T.FLESH))
        d(BlockDef(EYE, "Watching Eye", hardness = 1.2f, light = 5, top = T.FLESH, side = T.EYE))
        d(BlockDef(OBELISK, "Silent Obelisk", shape = Shape.PROP, opaque = false, hardness = 99f, light = 5, top = T.OBELISK, breakable = false, interact = true))
        d(BlockDef(OBELISK_LIT, "Waking Obelisk", shape = Shape.PROP, opaque = false, hardness = 99f, light = 14, top = T.OBELISK_LIT, breakable = false, interact = true))
        d(BlockDef(HEART, "World's Heart", shape = Shape.PROP, opaque = false, hardness = 99f, light = 15, top = T.HEART, breakable = false, interact = true))
        d(BlockDef(STAR_ORE, "Star Metal Ore", hardness = 2.4f, tool = Tool.PICK, tier = 2, light = 4, top = T.STAR_ORE))
        d(BlockDef(HULL, "Hull Plate", hardness = 2.4f, tool = Tool.PICK, top = T.HULL))
        d(BlockDef(CONSOLE, "Harbor Console", shape = Shape.PROP, opaque = false, hardness = 2.4f, tool = Tool.PICK, light = 9, top = T.CONSOLE, interact = true))
        d(BlockDef(CLOUD, "Cloud", hardness = 0.2f, top = T.CLOUD))
        d(BlockDef(TELESCOPE, "Telescope", shape = Shape.PROP, opaque = false, hardness = 1.8f, tool = Tool.PICK, light = 4, top = T.BRASS, interact = true))
        d(BlockDef(POD, "Sleeper's Pod", shape = Shape.PROP, opaque = false, hardness = 99f, light = 10, top = T.HULL, breakable = false, interact = true))
        d(BlockDef(WAYGATE, "Waygate", shape = Shape.PROP, solid = false, opaque = false, hardness = 99f, light = 14, top = T.LENS, breakable = false, interact = true))
        d(BlockDef(STATION, "Station Board", shape = Shape.PROP, opaque = false, hardness = 99f, light = 11, top = T.CONSOLE, breakable = false, interact = true))
        d(BlockDef(THINKER, "Thinking Stone", shape = Shape.PROP, opaque = false, hardness = 99f, light = 9, top = T.OBELISK_LIT, breakable = false, interact = true))
        d(BlockDef(COUNTER, "Counter", shape = Shape.PROP, opaque = false, hardness = 1.4f, tool = Tool.AXE, light = 3, top = T.PLANKS, interact = true))
        d(BlockDef(CLOCK, "Clock Face", hardness = 1.5f, tool = Tool.PICK, light = 6, top = T.BRASS, side = T.CLOCK))
        fun weed(id: Int, name: String, tile: Int, light: Int = 0, drop: Int = I_KELP) = d(BlockDef(id, name, shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.1f, light = light, top = tile, drop = drop))
        weed(KELP, "Giant Kelp", T.KELP); weed(KELP_TOP, "Kelp Crown", T.KELP_TOP); weed(SEAGRASS, "Seagrass", T.SEAGRASS); weed(SEA_FAN, "Sea Fan", T.SEA_FAN, 0, I_CORAL); weed(ANEMONE, "Anemone", T.ANEMONE, 3, I_CORAL)
        weed(GLOWWEED, "Glowweed", T.GLOWWEED, 9, I_GEL); weed(TUBEWORM, "Tube Worms", T.TUBEWORM, 4, I_GEL); weed(SEA_LILY, "Sea Lily", T.SEA_LILY, 5, I_GEL); weed(NODULES, "Metal Nodules", T.NODULES, 2, -1)
        d(BlockDef(BRAIN_CORAL, "Brain Coral", hardness = 0.8f, tool = Tool.PICK, top = T.BRAIN_CORAL, drop = I_CORAL)); d(BlockDef(FIRE_CORAL, "Fire Coral", hardness = 0.8f, tool = Tool.PICK, top = T.FIRE_CORAL, drop = I_CORAL)); d(BlockDef(BLUE_CORAL, "Blue Coral", hardness = 0.8f, tool = Tool.PICK, top = T.BLUE_CORAL, drop = I_CORAL))
        d(BlockDef(GLOW_CORAL, "Glow Coral", hardness = 0.8f, tool = Tool.PICK, light = 11, top = T.GLOW_CORAL, drop = I_GLOWCORAL)); d(BlockDef(SPONGE, "Barrel Sponge", hardness = 0.4f, top = T.SPONGE, drop = I_SPONGE))
        d(BlockDef(SMOKER, "Black Smoker", hardness = 2f, tool = Tool.PICK, light = 9, top = T.SMOKER, drop = -1)); d(BlockDef(OOZE, "Ooze", hardness = 0.5f, tool = Tool.SHOVEL, top = T.OOZE, drop = CLAY)); d(BlockDef(OLD_BONE, "Old Bone", hardness = 1.4f, tool = Tool.PICK, top = T.OLD_BONE, drop = 135))
        d(BlockDef(CLAM, "Giant Clam", shape = Shape.PROP, opaque = false, hardness = 1.6f, tool = Tool.PICK, light = 4, top = T.CLAM, interact = true, drop = I_SHELL))
        d(BlockDef(PGLASS, "Pressure Glass", opaque = false, translucent = true, hardness = 2.4f, tool = Tool.PICK, top = T.PGLASS, drop = I_PGLASS))
        d(BlockDef(HATCH, "Sea Hatch", shape = Shape.PROP, opaque = false, hardness = 3f, tool = Tool.PICK, light = 9, top = T.HATCH, interact = true, breakable = false))
        d(BlockDef(SUNKEN, "Drowned Stone", hardness = 2f, tool = Tool.PICK, top = T.SUNKEN, drop = I_SUNKEN)); d(BlockDef(SUNKEN_LIT, "Drowned Lamp", hardness = 2f, tool = Tool.PICK, light = 12, top = T.SUNKEN_LIT, drop = I_SUNKEN))
        d(BlockDef(TIDE_BELL, "Tide Bell", shape = Shape.PROP, opaque = false, hardness = 99f, light = 12, top = T.TIDE_BELL, breakable = false, interact = true))
        d(BlockDef(MOSS, "Cave Moss", hardness = 1.2f, tool = Tool.PICK, top = T.MOSS, drop = COBBLE))
        d(BlockDef(GLOWWORMS, "Glowworms", shape = Shape.CROSS, solid = false, opaque = false, light = 8, hardness = 0.1f, top = T.GLOWWORMS, drop = I_GEL, replaceable = true))
        d(BlockDef(STALAGMITE, "Stalagmite", shape = Shape.PROP, opaque = false, hardness = 1.2f, tool = Tool.PICK, top = T.DRIP, drop = COBBLE))
        d(BlockDef(STALACTITE, "Stalactite", shape = Shape.PROP, solid = false, opaque = false, hardness = 0.8f, tool = Tool.PICK, top = T.DRIP, drop = COBBLE))
        d(BlockDef(WEB, "Thick Web", shape = Shape.CROSS, solid = false, opaque = false, hardness = 0.3f, top = T.WEB, drop = 133))
        d(BlockDef(TREASURE, "Heap of Treasure", shape = Shape.PROP, solid = false, opaque = false, light = 4, hardness = 99f, top = T.TREASURE, breakable = false, interact = true))
        for ((id, t) in listOf(GEM_V to T.GEM_V, GEM_V_TIP to T.GEM_V, GEM_C to T.GEM_C, GEM_C_TIP to T.GEM_C)) d(BlockDef(id, "Singing Crystal", shape = Shape.PROP, opaque = false, light = 10, hardness = 0.9f, tool = Tool.PICK, top = t, drop = 138))
        d(BlockDef(GEM_ROCK, "Glimmering Rock", hardness = 1.8f, tool = Tool.PICK, tier = 1, light = 6, top = T.GEM_ROCK, drop = 138))
        d(BlockDef(PAINT_HUNT, "Painted Rock", hardness = 1.6f, tool = Tool.PICK, tier = 1, light = 2, top = T.PAINT_HUNT, drop = COBBLE))
        d(BlockDef(PAINT_HANDS, "Painted Rock", hardness = 1.6f, tool = Tool.PICK, tier = 1, light = 2, top = T.PAINT_HANDS, drop = COBBLE))
        d(BlockDef(PAINT_STARS, "Painted Rock", hardness = 1.6f, tool = Tool.PICK, tier = 1, light = 2, top = T.PAINT_STARS, drop = COBBLE))
        d(BlockDef(SNOW_GRASS, "Snowy Grass", hardness = 0.6f, tool = Tool.SHOVEL, top = T.SNOW, side = T.SNOW_SIDE, bottom = T.DIRT, drop = DIRT))
    }

    fun def(id: Int): BlockDef = defs[id and 255] ?: defs[0]!!

    // fast lookup tables for the mesher and physics
    /** Water, and everything that grows in it: you swim through all of it alike. */
    val wet = BooleanArray(256).also { for (i in intArrayOf(WATER, KELP, KELP_TOP, SEAGRASS, SEA_FAN, ANEMONE, GLOWWEED, TUBEWORM, NODULES, SEA_LILY)) it[i] = true }
    val solid = BooleanArray(256) { defs[it]?.solid ?: false }
    val opaque = BooleanArray(256) { defs[it]?.opaque ?: false }
    val light = IntArray(256) { defs[it]?.light ?: 0 }
    val shape = IntArray(256) { defs[it]?.shape ?: Shape.CUBE }
}
