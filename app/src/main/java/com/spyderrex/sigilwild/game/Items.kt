package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.T
import com.spyderrex.sigilwild.engine.Tool

enum class Kind { BLOCK, MATERIAL, FOOD, TOOL, WEAPON, WAND, ARMOR, POTION, VESSEL }

class ItemDef(
    val id: Int,
    val name: String,
    val kind: Kind,
    val desc: String = "",
    val stack: Int = 64,
    val icon: Int = 0,            // atlas tile used as the icon (blocks); -1 = drawn glyph
    val glyph: String = "",       // short symbol for non-block icons
    val color: Long = 0xFFE6DCC6,
    val hunger: Int = 0, val thirst: Int = 0, val heal: Int = 0, val mana: Int = 0,
    val tool: Int = Tool.NONE, val tier: Int = 0, val speed: Float = 1f,
    val damage: Int = 0, val durability: Int = 0, val power: Float = 1f, val armor: Int = 0, val warmth: Int = 0,
)

object I {
    const val STICK = 128; const val COAL = 129; const val IRON = 130; const val AETHER = 131; const val VIAL = 132
    const val FIBER = 133; const val HIDE = 134; const val BONE = 135; const val RAW_MEAT = 136; const val COOKED_MEAT = 137
    const val GLIMMER = 138; const val ECHO = 139; const val DUSKBERRY = 140; const val SKIN_EMPTY = 141; const val SKIN_FULL = 142
    const val ROAST_CAP = 143; const val HEAL_DRAUGHT = 144; const val MANA_TONIC = 145; const val BANDAGE = 146; const val STEW = 147
    const val WOOD_PICK = 160; const val STONE_PICK = 161; const val IRON_PICK = 162; const val AETHER_PICK = 163
    const val STONE_AXE = 164; const val IRON_AXE = 165; const val STONE_SHOVEL = 166; const val IRON_SHOVEL = 167
    const val STONE_SWORD = 168; const val IRON_SWORD = 169; const val AETHER_BLADE = 170
    const val ASH_WAND = 171; const val AETHER_STAFF = 172; const val HIDE_ARMOR = 173; const val IRON_ARMOR = 174; const val WOOD_SWORD = 175
    const val CHART = 176
    const val FLINT = 148; const val FEATHER = 149; const val ARROW = 150; const val RAW_FISH = 151; const val COOKED_FISH = 152
    const val EGG = 153; const val FUR = 154; const val ROAST_EGG = 155; const val TUSK = 156
    const val BOW = 177; const val ROD = 178; const val FUR_COAT = 179; const val SPEAR = 180

    val defs = arrayOfNulls<ItemDef>(256)
    private fun d(i: ItemDef) { defs[i.id] = i }

    init {
        // every block becomes an item with its own texture as the icon
        for (b in B.defs) if (b != null && b.id != B.AIR) d(ItemDef(b.id, b.name, Kind.BLOCK, icon = if (b.side != b.top && b.id != B.GRASS) b.side else b.top))
        d(ItemDef(STICK, "Stick", Kind.MATERIAL, "A straight length of wood.", glyph = "/", color = 0xFFB08A5A))
        d(ItemDef(COAL, "Coal", Kind.MATERIAL, "Burns long and hot. Fuel for torches and furnaces.", glyph = "●", color = 0xFF3A3A40))
        d(ItemDef(IRON, "Iron Ingot", Kind.MATERIAL, "Smelted from iron ore.", glyph = "▬", color = 0xFFD8D0C8))
        d(ItemDef(AETHER, "Aether Shard", Kind.MATERIAL, "A splinter of the old Weave. It hums against the teeth.", glyph = "◆", color = 0xFF7AE0FF))
        d(ItemDef(VIAL, "Glass Vial", Kind.MATERIAL, "Holds a draught.", glyph = "◊", color = 0xFFCFE8F2))
        d(ItemDef(FIBER, "Plant Fiber", Kind.MATERIAL, "Twisted from grasses and reeds.", glyph = "~", color = 0xFF9ACB6A))
        d(ItemDef(HIDE, "Hide", Kind.MATERIAL, "From a mossback.", glyph = "▤", color = 0xFFA07A50))
        d(ItemDef(BONE, "Bone", Kind.MATERIAL, "What a Hollow leaves when it forgets itself.", glyph = "†", color = 0xFFE8E0C8))
        d(ItemDef(RAW_MEAT, "Raw Meat", Kind.FOOD, "Better cooked.", glyph = "◖", color = 0xFFD06A6A, hunger = 12, heal = -2))
        d(ItemDef(COOKED_MEAT, "Roast Meat", Kind.FOOD, "Hot and filling.", glyph = "◖", color = 0xFF9A5A30, hunger = 38, heal = 4))
        d(ItemDef(GLIMMER, "Glimmer", Kind.MATERIAL, "A caught wisp of living light. The raw stuff of spellcraft.", glyph = "✦", color = 0xFFFFF0A0))
        d(ItemDef(ECHO, "Echo Shard", Kind.MATERIAL, "A memory, crystallised. It is warm, and sad.", glyph = "◈", color = 0xFF60E8C8, stack = 16))
        d(ItemDef(DUSKBERRY, "Duskberries", Kind.FOOD, "Tart, dark, and juicy.", glyph = "∴", color = 0xFF8A5AE0, hunger = 8, thirst = 6))
        d(ItemDef(SKIN_EMPTY, "Waterskin (empty)", Kind.VESSEL, "Use it on water to fill it.", glyph = "◇", color = 0xFFA07A50, stack = 1))
        d(ItemDef(SKIN_FULL, "Waterskin", Kind.FOOD, "Cool water.", glyph = "◆", color = 0xFF4A86D0, stack = 1, thirst = 45))
        d(ItemDef(ROAST_CAP, "Roasted Glowcap", Kind.FOOD, "Earthy, faintly luminous. Restores a little will.", glyph = "♣", color = 0xFF40FFC8, hunger = 16, mana = 10))
        d(ItemDef(HEAL_DRAUGHT, "Emberleaf Draught", Kind.POTION, "Warm and bitter. Closes wounds.", glyph = "♥", color = 0xFFE04A30, stack = 8, heal = 45, thirst = 10))
        d(ItemDef(MANA_TONIC, "Moonbloom Tonic", Kind.POTION, "Tastes of cold light. Restores will.", glyph = "☾", color = 0xFF8AD8FF, stack = 8, mana = 60, thirst = 10))
        d(ItemDef(BANDAGE, "Fiber Bandage", Kind.POTION, "Stops the bleeding.", glyph = "+", color = 0xFFE8E0D0, stack = 16, heal = 18))
        d(ItemDef(STEW, "Forager's Stew", Kind.FOOD, "Meat, berries and glowcap. The best meal in the wild.", glyph = "◒", color = 0xFFC88A40, stack = 8, hunger = 60, thirst = 15, heal = 10, mana = 10))
        d(ItemDef(WOOD_PICK, "Wooden Pick", Kind.TOOL, "Breaks stone.", stack = 1, glyph = "⛏", color = 0xFFB08A5A, tool = Tool.PICK, tier = 1, speed = 2f, damage = 3, durability = 60))
        d(ItemDef(STONE_PICK, "Stone Pick", Kind.TOOL, "Breaks iron ore.", stack = 1, glyph = "⛏", color = 0xFF9A9AA0, tool = Tool.PICK, tier = 2, speed = 3.5f, damage = 4, durability = 140))
        d(ItemDef(IRON_PICK, "Iron Pick", Kind.TOOL, "Breaks aether veins.", stack = 1, glyph = "⛏", color = 0xFFE8E0D8, tool = Tool.PICK, tier = 3, speed = 5.5f, damage = 5, durability = 400))
        d(ItemDef(AETHER_PICK, "Aether Pick", Kind.TOOL, "Light as thought.", stack = 1, glyph = "⛏", color = 0xFF7AE0FF, tool = Tool.PICK, tier = 4, speed = 9f, damage = 6, durability = 1200))
        d(ItemDef(STONE_AXE, "Stone Axe", Kind.TOOL, "Fells trees.", stack = 1, glyph = "⚒", color = 0xFF9A9AA0, tool = Tool.AXE, tier = 1, speed = 3.5f, damage = 6, durability = 140))
        d(ItemDef(IRON_AXE, "Iron Axe", Kind.TOOL, "Fells trees quickly.", stack = 1, glyph = "⚒", color = 0xFFE8E0D8, tool = Tool.AXE, tier = 2, speed = 5.5f, damage = 8, durability = 400))
        d(ItemDef(STONE_SHOVEL, "Stone Shovel", Kind.TOOL, "Digs soil and sand.", stack = 1, glyph = "♠", color = 0xFF9A9AA0, tool = Tool.SHOVEL, tier = 1, speed = 3.5f, damage = 3, durability = 140))
        d(ItemDef(IRON_SHOVEL, "Iron Shovel", Kind.TOOL, "Digs soil and sand quickly.", stack = 1, glyph = "♠", color = 0xFFE8E0D8, tool = Tool.SHOVEL, tier = 2, speed = 5.5f, damage = 4, durability = 400))
        d(ItemDef(WOOD_SWORD, "Wooden Club", Kind.WEAPON, "Better than fists.", stack = 1, glyph = "†", color = 0xFFB08A5A, damage = 6, durability = 60))
        d(ItemDef(STONE_SWORD, "Stone Blade", Kind.WEAPON, "Crude, but it bites.", stack = 1, glyph = "†", color = 0xFF9A9AA0, damage = 9, durability = 140))
        d(ItemDef(IRON_SWORD, "Iron Sword", Kind.WEAPON, "Good steel for bad nights.", stack = 1, glyph = "†", color = 0xFFE8E0D8, damage = 14, durability = 400))
        d(ItemDef(AETHER_BLADE, "Aether Blade", Kind.WEAPON, "It cuts the dark itself.", stack = 1, glyph = "†", color = 0xFF7AE0FF, damage = 22, durability = 1200))
        d(ItemDef(ASH_WAND, "Paleheart Wand", Kind.WAND, "Focuses the sigils. Spells are stronger and cost less.", stack = 1, glyph = "⚚", color = 0xFFD8D2E6, power = 1.35f))
        d(ItemDef(AETHER_STAFF, "Aether Staff", Kind.WAND, "A conductor of the Weave itself.", stack = 1, glyph = "⚚", color = 0xFF7AE0FF, power = 1.8f))
        d(ItemDef(HIDE_ARMOR, "Hide Coat", Kind.ARMOR, "Warm and tough.", stack = 1, glyph = "♜", color = 0xFFA07A50, armor = 3, warmth = 3))
        d(ItemDef(IRON_ARMOR, "Iron Mail", Kind.ARMOR, "Heavy, cold, and very welcome.", stack = 1, glyph = "♜", color = 0xFFD8D0C8, armor = 7, warmth = 0))
        d(ItemDef(FLINT, "Flint", Kind.MATERIAL, "Sharp, from gravel. For arrowheads and spears.", color = 0xFF4A4A55))
        d(ItemDef(FEATHER, "Feather", Kind.MATERIAL, "From a duskfowl. Fletches arrows.", color = 0xFFE8E0D0))
        d(ItemDef(ARROW, "Arrow", Kind.MATERIAL, "Shot from a bow. Carried in your pack.", color = 0xFFB08A5A))
        d(ItemDef(RAW_FISH, "Raw Fish", Kind.FOOD, "Cook it first if you can.", color = 0xFF8AB0C8, hunger = 10, heal = -1))
        d(ItemDef(COOKED_FISH, "Grilled Fish", Kind.FOOD, "Flaky and smoky.", color = 0xFFC89A60, hunger = 30, heal = 3))
        d(ItemDef(EGG, "Duskfowl Egg", Kind.FOOD, "Speckled grey. Better roasted.", color = 0xFFD8D0C0, hunger = 6, stack = 16))
        d(ItemDef(ROAST_EGG, "Roasted Egg", Kind.FOOD, "Warm and filling.", color = 0xFFF0D080, hunger = 18, heal = 2, stack = 16))
        d(ItemDef(FUR, "Thick Fur", Kind.MATERIAL, "From bears, foxes and frostwolves. Very warm.", color = 0xFF8A6A50))
        d(ItemDef(TUSK, "Boar Tusk", Kind.MATERIAL, "Curved ivory. Makes a fine spear tip.", color = 0xFFE8DCC0))
        d(ItemDef(BOW, "Hunting Bow", Kind.WEAPON, "Hold Strike to shoot arrows at where you aim.", stack = 1, color = 0xFF8A6438, damage = 2, durability = 250))
        d(ItemDef(ROD, "Fishing Rod", Kind.TOOL, "Aim at water and tap Use to cast. Wait for a bite.", stack = 1, color = 0xFFB08A5A, durability = 120))
        d(ItemDef(FUR_COAT, "Fur Coat", Kind.ARMOR, "Keeps the cold out entirely.", stack = 1, color = 0xFF8A6A50, armor = 4, warmth = 7))
        d(ItemDef(SPEAR, "Tusk Spear", Kind.WEAPON, "Long reach, hits hard. A hunter's weapon.", stack = 1, color = 0xFFE8DCC0, damage = 11, durability = 220))
        d(ItemDef(CHART, "Wayfinder's Chart", Kind.MATERIAL, "Points toward the nearest unsolved Sanctum while carried.", stack = 1, glyph = "✧", color = 0xFFE8C46A))
    }

    fun def(id: Int): ItemDef = defs[id and 255] ?: defs[B.DIRT]!!
    fun name(id: Int) = def(id).name
    fun isPlaceable(id: Int) = id in 1 until 128 && def(id).kind == Kind.BLOCK
}

class Recipe(val out: Int, val count: Int, val inputs: List<Pair<Int, Int>>, val station: Int = 0, val needSigil: Int = -1)

object Recipes {
    const val HAND = 0; const val BENCH = 1; const val FURNACE = 2; const val ALTAR = 3; const val FIRE = 4
    val stationNames = listOf("By hand", "Workbench", "Furnace", "Altar", "Fire")

    val all = listOf(
        Recipe(B.PLANKS, 4, listOf(B.LOG to 1)),
        Recipe(B.PLANKS, 4, listOf(B.PALE_LOG to 1)),
        Recipe(I.STICK, 4, listOf(B.PLANKS to 2)),
        Recipe(B.BENCH, 1, listOf(B.PLANKS to 4)),
        Recipe(B.TORCH, 4, listOf(I.STICK to 1, I.COAL to 1)),
        Recipe(B.TORCH, 2, listOf(I.STICK to 1, B.MUSHROOM to 1)),
        Recipe(I.WOOD_PICK, 1, listOf(B.PLANKS to 3, I.STICK to 2)),
        Recipe(I.WOOD_SWORD, 1, listOf(B.PLANKS to 2, I.STICK to 1)),
        Recipe(I.BANDAGE, 2, listOf(I.FIBER to 3)),
        Recipe(B.CAMPFIRE, 1, listOf(I.STICK to 3, B.COBBLE to 3)),
        Recipe(B.CAMPFIRE, 1, listOf(B.LOG to 2, I.STICK to 2)),
        Recipe(B.THATCH, 2, listOf(I.FIBER to 4)),
        Recipe(B.LADDER, 3, listOf(I.STICK to 7)),
        Recipe(I.BOW, 1, listOf(I.STICK to 3, I.FIBER to 3)),
        Recipe(I.ARROW, 4, listOf(I.STICK to 1, I.FLINT to 1, I.FEATHER to 1)),
        Recipe(I.ARROW, 2, listOf(I.STICK to 1, I.FLINT to 1)),
        Recipe(I.ROD, 1, listOf(I.STICK to 3, I.FIBER to 2)),
        Recipe(I.SKIN_EMPTY, 1, listOf(I.HIDE to 2, I.FIBER to 2)),
        Recipe(B.BED, 1, listOf(I.FIBER to 6, B.PLANKS to 3)),
        Recipe(B.CHEST, 1, listOf(B.PLANKS to 8), BENCH),
        Recipe(B.DOOR, 1, listOf(B.PLANKS to 6), BENCH),
        Recipe(B.STONE_BRICK, 4, listOf(B.COBBLE to 4), BENCH),
        Recipe(I.SPEAR, 1, listOf(I.STICK to 2, I.TUSK to 1, I.FIBER to 2), BENCH),
        Recipe(I.FUR_COAT, 1, listOf(I.FUR to 6, I.FIBER to 3), BENCH),
        Recipe(I.COOKED_FISH, 1, listOf(I.RAW_FISH to 1), FIRE),
        Recipe(I.ROAST_EGG, 1, listOf(I.EGG to 1), FIRE),
        Recipe(B.FURNACE, 1, listOf(B.COBBLE to 8), BENCH),
        Recipe(I.STONE_PICK, 1, listOf(B.COBBLE to 3, I.STICK to 2), BENCH),
        Recipe(I.STONE_AXE, 1, listOf(B.COBBLE to 3, I.STICK to 2), BENCH),
        Recipe(I.STONE_SHOVEL, 1, listOf(B.COBBLE to 1, I.STICK to 2), BENCH),
        Recipe(I.STONE_SWORD, 1, listOf(B.COBBLE to 2, I.STICK to 1), BENCH),
        Recipe(I.IRON_PICK, 1, listOf(I.IRON to 3, I.STICK to 2), BENCH),
        Recipe(I.IRON_AXE, 1, listOf(I.IRON to 3, I.STICK to 2), BENCH),
        Recipe(I.IRON_SHOVEL, 1, listOf(I.IRON to 1, I.STICK to 2), BENCH),
        Recipe(I.IRON_SWORD, 1, listOf(I.IRON to 2, I.STICK to 1), BENCH),
        Recipe(I.HIDE_ARMOR, 1, listOf(I.HIDE to 6, I.FIBER to 2), BENCH),
        Recipe(I.IRON_ARMOR, 1, listOf(I.IRON to 8), BENCH),
        Recipe(B.LANTERN, 1, listOf(I.IRON to 1, B.TORCH to 1, B.GLASS to 1), BENCH),
        Recipe(B.BRICK, 4, listOf(B.CLAY to 4), FURNACE),
        Recipe(B.SANDSTONE, 4, listOf(B.SAND to 4), BENCH),
        Recipe(B.COBBLE, 1, listOf(B.STONE to 1), BENCH),
        Recipe(I.IRON, 2, listOf(B.IRON_ORE to 2, I.COAL to 1), FURNACE),
        Recipe(B.GLASS, 2, listOf(B.SAND to 2, I.COAL to 1), FURNACE),
        Recipe(I.VIAL, 3, listOf(B.GLASS to 1), FURNACE),
        Recipe(I.COOKED_MEAT, 1, listOf(I.RAW_MEAT to 1), FIRE),
        Recipe(I.ROAST_CAP, 1, listOf(B.MUSHROOM to 2), FIRE),
        Recipe(I.STEW, 1, listOf(I.COOKED_MEAT to 1, I.DUSKBERRY to 2, B.MUSHROOM to 1), FIRE),
        Recipe(I.HEAL_DRAUGHT, 1, listOf(B.FLOWER_RED to 2, I.DUSKBERRY to 2, I.VIAL to 1), BENCH),
        Recipe(I.MANA_TONIC, 1, listOf(B.MOONBLOOM to 2, I.GLIMMER to 1, I.VIAL to 1), BENCH),
        Recipe(I.ASH_WAND, 1, listOf(B.PALE_LOG to 1, I.GLIMMER to 2, I.AETHER to 1), BENCH),
        Recipe(I.AETHER_PICK, 1, listOf(I.AETHER to 3, I.IRON to 2, I.STICK to 2), BENCH),
        Recipe(I.AETHER_BLADE, 1, listOf(I.AETHER to 4, I.IRON to 1, I.STICK to 1), BENCH),
        Recipe(I.AETHER_STAFF, 1, listOf(B.PALE_LOG to 2, I.AETHER to 5, I.GLIMMER to 4, I.ECHO to 1), ALTAR),
        Recipe(I.CHART, 1, listOf(I.ECHO to 1, I.HIDE to 1, I.GLIMMER to 2), ALTAR),
        Recipe(B.MOONBLOOM, 1, listOf(I.GLIMMER to 2, B.FLOWER_RED to 1), ALTAR),
    ).filter { it.inputs.isNotEmpty() }
}
