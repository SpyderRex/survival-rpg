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
    val slot: Int = Slot.NONE, val wclass: Int = 0, val block: Float = 0f, val move: Float = 0f,
    val hpBonus: Int = 0, val manaBonus: Int = 0, val vsAnimal: Float = 0f, val vsHollow: Float = 0f, val gtier: Int = 0,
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
    // gear
    const val FLINT_KNIFE = 181; const val BONE_CLUB = 182; const val EMBER_ROD = 183; const val IRON_DAGGER = 184; const val IRON_MACE = 185
    const val IRON_BATTLEAXE = 186; const val IRON_SPEAR = 187; const val HORNBOW = 188; const val AETHER_DAGGER = 189; const val STARFALL_MAUL = 190
    const val AETHER_CLEAVER = 191; const val AETHER_GLAIVE = 192; const val AETHER_BOW = 193; const val HIDE_CAP = 194; const val FUR_HOOD = 195
    const val IRON_HELM = 196; const val AETHER_CIRCLET = 197; const val HIDE_BOOTS = 198; const val FLEET_BOOTS = 199; const val IRON_GREAVES = 200
    const val AETHER_ROBE = 201; const val BUCKLER = 202; const val IRON_SHIELD = 203; const val AETHER_AEGIS = 204; const val BONE_CHARM = 205
    const val HUNTER_TOTEM = 206; const val GLIMMER_RING = 207; const val ECHO_PENDANT = 208; const val HEARTH_TOKEN = 209; const val WHEAT = 210; const val BREAD = 211; const val WOOL = 212; const val WOOL_CLOAK = 213; const val BOAT = 214; const val EMBER_GLAND = 215
    const val LEATHER = 216; const val CLOTH = 217; const val JERKY = 218; const val HOE = 219; const val SEEDS = 220; const val EMBERROOT = 221; const val ROAST_ROOT = 222
    const val STEEL = 223; const val LEATHER_VEST = 224; const val LEATHER_HOOD = 225; const val CLOTH_TUNIC = 226; const val STEEL_SWORD = 227; const val DRIED_FISH = 228; const val LEATHER_BOOTS = 229; const val STEEL_HELM = 230
    const val SILVER = 231; const val BRASS_INGOT = 232; const val STORMBRAND = 233; const val AETHER_LENS = 234
    // from other worlds
    const val STARFUEL = 235; const val STAR_METAL = 236; const val STARGLASS = 237; const val STAR_HEART = 238; const val WORLD_HEART = 239; const val POD_FRUIT = 240; const val STRANGE_MEAT = 241
    const val STAR_JAM = 242;
    // small lovely things
    const val PROMISE_RING = 243; const val BOUQUET = 244; const val HONEYCAKE = 245; const val VERSES = 246; const val TOY = 247
    // what comes of taking the Shear's things apart
    const val SHEAR_CORE = 248; const val SPARK_PISTOL = 249; const val STORM_RIFLE = 250; const val THUNDER_TUBE = 251; const val PULSE_BLADE = 252; const val AEGIS_SUIT = 253; const val AEGIS_HELM = 254; const val JUMP_BOOTS = 255
    // out of the ground, and what's made of it
    const val CRUDE = 256; const val GAS = 257; const val FUEL = 258; const val PLASTIC = 259; const val GOLD = 260; const val CIRCUIT = 261
    const val CHARGE = 262; const val SEEKER = 263; const val DRILL = 264; const val CHAINSAW = 265
    // out of the sea, and what you need to go and get it
    const val PEARL = 266; const val KELP = 267; const val DRIED_KELP = 268; const val SHELL = 269; const val GEL = 270; const val CORAL = 271; const val SPONGE = 272; const val CHOWDER = 273
    const val DIVE_HELM = 274; const val DEEP_SUIT = 275; const val SUB = 276; const val SCALE = 277; const val TRIDENT = 278
    const val PGLASS = 280; const val GLOWCORAL = 281; const val SUNKEN = 282
    /** Things of the sea you can build with, and the block each one is. */
    val sets = mapOf(PGLASS to B.PGLASS, GLOWCORAL to B.GLOW_CORAL, SUNKEN to B.SUNKEN, CORAL to B.BRAIN_CORAL)
    fun block(id: Int): Int = if (id < 128) id else sets[id] ?: 0

    val defs = arrayOfNulls<ItemDef>(512)
    private fun d(i: ItemDef) { defs[i.id] = i }

    init {
        // every block becomes an item with its own texture as the icon
        for (b in B.defs) if (b != null && b.id != B.AIR && b.id < 128) d(ItemDef(b.id, b.name, Kind.BLOCK, icon = if (b.side != b.top && b.id != B.GRASS) b.side else b.top))
        d(ItemDef(STICK, "Stick", Kind.MATERIAL, "A straight length of wood.", glyph = "/", color = 0xFFB08A5A))
        d(ItemDef(COAL, "Coal", Kind.MATERIAL, "Burns long and hot. Fuel for torches and furnaces.", glyph = "●", color = 0xFF3A3A40))
        d(ItemDef(IRON, "Iron Ingot", Kind.MATERIAL, "Smelted from iron ore.", glyph = "▬", color = 0xFFD8D0C8))
        d(ItemDef(AETHER, "Aether Shard", Kind.MATERIAL, "A splinter of the old Weave. It hums against the teeth.", glyph = "◆", color = 0xFF7AE0FF))
        d(ItemDef(VIAL, "Glass Vial", Kind.MATERIAL, "Holds a draft.", glyph = "◊", color = 0xFFCFE8F2))
        d(ItemDef(FIBER, "Plant Fiber", Kind.MATERIAL, "Twisted from grasses and reeds.", glyph = "~", color = 0xFF9ACB6A))
        d(ItemDef(HIDE, "Hide", Kind.MATERIAL, "From a mossback.", glyph = "▤", color = 0xFFA07A50))
        d(ItemDef(BONE, "Bone", Kind.MATERIAL, "What a Hollow leaves when it forgets itself.", glyph = "†", color = 0xFFE8E0C8))
        d(ItemDef(RAW_MEAT, "Raw Meat", Kind.FOOD, "Better cooked.", glyph = "◖", color = 0xFFD06A6A, hunger = 12, heal = -2))
        d(ItemDef(COOKED_MEAT, "Roast Meat", Kind.FOOD, "Hot and filling.", glyph = "◖", color = 0xFF9A5A30, hunger = 38, heal = 4))
        d(ItemDef(GLIMMER, "Glimmer", Kind.MATERIAL, "A caught wisp of living light. The raw stuff of spellcraft.", glyph = "✦", color = 0xFFFFF0A0))
        d(ItemDef(ECHO, "Echo Shard", Kind.MATERIAL, "A memory, crystallized. It is warm, and sad.", glyph = "◈", color = 0xFF60E8C8, stack = 16))
        d(ItemDef(DUSKBERRY, "Duskberries", Kind.FOOD, "Tart, dark, and juicy.", glyph = "∴", color = 0xFF8A5AE0, hunger = 8, thirst = 6))
        d(ItemDef(SKIN_EMPTY, "Waterskin (empty)", Kind.VESSEL, "Use it on water to fill it.", glyph = "◇", color = 0xFFA07A50, stack = 1))
        d(ItemDef(SKIN_FULL, "Waterskin", Kind.FOOD, "Cool water.", glyph = "◆", color = 0xFF4A86D0, stack = 1, thirst = 45))
        d(ItemDef(ROAST_CAP, "Roasted Glowcap", Kind.FOOD, "Earthy, faintly luminous. Restores a little will.", glyph = "♣", color = 0xFF40FFC8, hunger = 16, mana = 10))
        d(ItemDef(HEAL_DRAUGHT, "Emberleaf Draft", Kind.POTION, "Warm and bitter. Closes wounds.", glyph = "♥", color = 0xFFE04A30, stack = 8, heal = 45, thirst = 10))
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
        d(ItemDef(WOOD_SWORD, "Wooden Club", Kind.WEAPON, "Better than fists.", stack = 1, glyph = "†", color = 0xFFB08A5A, damage = 7, durability = 90, slot = Slot.WEAPON, wclass = WClass.MACE))
        d(ItemDef(STONE_SWORD, "Stone Blade", Kind.WEAPON, "Crude, but it bites.", stack = 1, glyph = "†", color = 0xFF9A9AA0, damage = 8, durability = 180, slot = Slot.WEAPON, wclass = WClass.SWORD))
        d(ItemDef(IRON_SWORD, "Iron Sword", Kind.WEAPON, "Good steel for bad nights.", stack = 1, glyph = "†", color = 0xFFE8E0D8, damage = 13, durability = 500, slot = Slot.WEAPON, wclass = WClass.SWORD, gtier = 1))
        d(ItemDef(AETHER_BLADE, "Aether Blade", Kind.WEAPON, "It cuts the dark itself.", stack = 1, glyph = "†", color = 0xFF7AE0FF, damage = 21, durability = 1500, slot = Slot.WEAPON, wclass = WClass.SWORD, gtier = 2))
        d(ItemDef(ASH_WAND, "Paleheart Wand", Kind.WAND, "Shoots bolts of will. Spells are stronger and cost less.", stack = 1, glyph = "⚚", color = 0xFFD8D2E6, power = 1.35f, damage = 9, durability = 600, slot = Slot.WEAPON, wclass = WClass.WAND, gtier = 1))
        d(ItemDef(AETHER_STAFF, "Aether Staff", Kind.WAND, "A conductor of the Weave itself.", stack = 1, glyph = "⚚", color = 0xFF7AE0FF, power = 1.8f, damage = 16, durability = 1600, slot = Slot.WEAPON, wclass = WClass.WAND, gtier = 2))
        d(ItemDef(HIDE_ARMOR, "Hide Coat", Kind.ARMOR, "Warm and tough.", stack = 1, glyph = "♜", color = 0xFFA07A50, armor = 3, warmth = 3, slot = Slot.BODY))
        d(ItemDef(IRON_ARMOR, "Iron Mail", Kind.ARMOR, "Heavy, cold, and very welcome.", stack = 1, glyph = "♜", color = 0xFFD8D0C8, armor = 7, warmth = 0, move = -0.03f, slot = Slot.BODY, gtier = 1))
        d(ItemDef(FLINT, "Flint", Kind.MATERIAL, "Sharp, from gravel. For arrowheads and spears.", color = 0xFF4A4A55))
        d(ItemDef(FEATHER, "Feather", Kind.MATERIAL, "From a duskfowl. Fletches arrows.", color = 0xFFE8E0D0))
        d(ItemDef(ARROW, "Arrow", Kind.MATERIAL, "Shot from a bow. Carried in your pack.", color = 0xFFB08A5A))
        d(ItemDef(RAW_FISH, "Raw Fish", Kind.FOOD, "Cook it first if you can.", color = 0xFF8AB0C8, hunger = 10, heal = -1))
        d(ItemDef(COOKED_FISH, "Grilled Fish", Kind.FOOD, "Flaky and smoky.", color = 0xFFC89A60, hunger = 30, heal = 3))
        d(ItemDef(EGG, "Duskfowl Egg", Kind.FOOD, "Speckled gray. Better roasted.", color = 0xFFD8D0C0, hunger = 6, stack = 16))
        d(ItemDef(ROAST_EGG, "Roasted Egg", Kind.FOOD, "Warm and filling.", color = 0xFFF0D080, hunger = 18, heal = 2, stack = 16))
        d(ItemDef(FUR, "Thick Fur", Kind.MATERIAL, "From bears, foxes and frostwolves. Very warm.", color = 0xFF8A6A50))
        d(ItemDef(TUSK, "Boar Tusk", Kind.MATERIAL, "Curved ivory. Makes a fine spear tip.", color = 0xFFE8DCC0))
        d(ItemDef(BOW, "Hunting Bow", Kind.WEAPON, "Shoots arrows where you aim. Needs arrows in your pack.", stack = 1, color = 0xFF8A6438, damage = 10, durability = 300, slot = Slot.WEAPON, wclass = WClass.BOW))
        d(ItemDef(ROD, "Fishing Rod", Kind.TOOL, "Hold it, aim at water and tap Fish to cast. Wait for a bite.", stack = 1, color = 0xFFB08A5A, durability = 120))
        d(ItemDef(FUR_COAT, "Fur Coat", Kind.ARMOR, "Keeps the cold out entirely.", stack = 1, color = 0xFF8A6A50, armor = 4, warmth = 7, slot = Slot.BODY))
        d(ItemDef(SPEAR, "Tusk Spear", Kind.WEAPON, "Long reach. A hunter's weapon.", stack = 1, color = 0xFFE8DCC0, damage = 10, durability = 260, slot = Slot.WEAPON, wclass = WClass.SPEAR, vsAnimal = 0.15f))
        // ---- weapons
        d(ItemDef(FLINT_KNIFE, "Flint Knife", Kind.WEAPON, "Quick and nasty. Skins game cleanly.", stack = 1, color = 0xFF6A6A78, damage = 6, durability = 160, slot = Slot.WEAPON, wclass = WClass.DAGGER, vsAnimal = 0.2f))
        d(ItemDef(BONE_CLUB, "Bone Club", Kind.WEAPON, "Heavy, knobbled, and grim.", stack = 1, color = 0xFFE8E0C8, damage = 11, durability = 200, slot = Slot.WEAPON, wclass = WClass.MACE, vsHollow = 0.15f))
        d(ItemDef(EMBER_ROD, "Ember Rod", Kind.WAND, "A stick with a caught spark of glimmer. Shoots weak bolts of will.", stack = 1, color = 0xFFFFB060, damage = 5, power = 1.12f, durability = 250, slot = Slot.WEAPON, wclass = WClass.WAND))
        d(ItemDef(IRON_DAGGER, "Iron Dirk", Kind.WEAPON, "Fast as thought.", stack = 1, color = 0xFFE8E0D8, damage = 9, durability = 450, slot = Slot.WEAPON, wclass = WClass.DAGGER, gtier = 1))
        d(ItemDef(IRON_MACE, "Iron Mace", Kind.WEAPON, "Dents Warden plate. Knocks foes flying.", stack = 1, color = 0xFFC8C8D0, damage = 19, durability = 550, slot = Slot.WEAPON, wclass = WClass.MACE, gtier = 1))
        d(ItemDef(IRON_BATTLEAXE, "Iron Battleaxe", Kind.WEAPON, "A war-axe, not a woodsman's tool.", stack = 1, color = 0xFFD8D0C8, damage = 16, durability = 500, slot = Slot.WEAPON, wclass = WClass.AXE, gtier = 1))
        d(ItemDef(IRON_SPEAR, "Iron Pike", Kind.WEAPON, "Keeps death at arm's length and then some.", stack = 1, color = 0xFFE8E0D8, damage = 14, durability = 500, slot = Slot.WEAPON, wclass = WClass.SPEAR, gtier = 1))
        d(ItemDef(HORNBOW, "Grayhorn Bow", Kind.WEAPON, "Elk horn and sinew. Hits much harder.", stack = 1, color = 0xFFD8CCB0, damage = 15, durability = 600, slot = Slot.WEAPON, wclass = WClass.BOW, gtier = 1))
        d(ItemDef(AETHER_DAGGER, "Aether Fang", Kind.WEAPON, "It slips between moments.", stack = 1, color = 0xFF7AE0FF, damage = 15, durability = 1400, slot = Slot.WEAPON, wclass = WClass.DAGGER, gtier = 2))
        d(ItemDef(STARFALL_MAUL, "Starfall Maul", Kind.WEAPON, "A head of fallen star-iron. The ground remembers each blow.", stack = 1, color = 0xFF9A8AE0, damage = 31, durability = 1600, slot = Slot.WEAPON, wclass = WClass.MACE, gtier = 2))
        d(ItemDef(AETHER_CLEAVER, "Aether Cleaver", Kind.WEAPON, "It hums as it falls.", stack = 1, color = 0xFF7AE0FF, damage = 26, durability = 1500, slot = Slot.WEAPON, wclass = WClass.AXE, gtier = 2))
        d(ItemDef(AETHER_GLAIVE, "Aether Glaive", Kind.WEAPON, "A blade on a long shaft of paleheart.", stack = 1, color = 0xFF7AE0FF, damage = 23, durability = 1500, slot = Slot.WEAPON, wclass = WClass.SPEAR, gtier = 2))
        d(ItemDef(AETHER_BOW, "Aether Longbow", Kind.WEAPON, "Its string is a thread of the Loom.", stack = 1, color = 0xFF7AE0FF, damage = 22, durability = 1600, slot = Slot.WEAPON, wclass = WClass.BOW, gtier = 2))
        // ---- helmets, boots, armor
        d(ItemDef(HIDE_CAP, "Hide Cap", Kind.ARMOR, "Better than nothing between you and a claw.", stack = 1, color = 0xFFA07A50, armor = 1, warmth = 1, slot = Slot.HEAD))
        d(ItemDef(FUR_HOOD, "Fur Hood", Kind.ARMOR, "Warm ears.", stack = 1, color = 0xFF8A6A50, armor = 1, warmth = 3, slot = Slot.HEAD))
        d(ItemDef(IRON_HELM, "Iron Helm", Kind.ARMOR, "A bucket with ambitions.", stack = 1, color = 0xFFD8D0C8, armor = 3, slot = Slot.HEAD, gtier = 1))
        d(ItemDef(AETHER_CIRCLET, "Aether Circlet", Kind.ARMOR, "A thin band that sings against the skull.", stack = 1, color = 0xFF7AE0FF, armor = 2, power = 1.2f, manaBonus = 15, slot = Slot.HEAD, gtier = 2))
        d(ItemDef(HIDE_BOOTS, "Hide Boots", Kind.ARMOR, "Soft-soled. Quieter steps.", stack = 1, color = 0xFF8A6440, armor = 1, move = 0.03f, warmth = 1, slot = Slot.FEET))
        d(ItemDef(FLEET_BOOTS, "Windstep Boots", Kind.ARMOR, "Feathered at the heel. You run like a hare.", stack = 1, color = 0xFFD8D0C0, armor = 1, move = 0.12f, slot = Slot.FEET, gtier = 1))
        d(ItemDef(IRON_GREAVES, "Iron Greaves", Kind.ARMOR, "Shin-guards and boots of iron.", stack = 1, color = 0xFFC8C8D0, armor = 3, move = -0.02f, slot = Slot.FEET, gtier = 1))
        d(ItemDef(AETHER_ROBE, "Weaver's Robe", Kind.ARMOR, "Light as breath, threaded with aether.", stack = 1, color = 0xFF6A5AB0, armor = 5, warmth = 3, power = 1.3f, manaBonus = 20, slot = Slot.BODY, gtier = 2))
        // ---- shields
        d(ItemDef(BUCKLER, "Plank Buckler", Kind.ARMOR, "A small round shield. Blocks some blows outright.", stack = 1, color = 0xFF9A7448, armor = 1, block = 0.16f, slot = Slot.SHIELD))
        d(ItemDef(IRON_SHIELD, "Iron Shield", Kind.ARMOR, "Heavy and true.", stack = 1, color = 0xFFC8C8D0, armor = 2, block = 0.26f, slot = Slot.SHIELD, gtier = 1))
        d(ItemDef(AETHER_AEGIS, "Aether Aegis", Kind.ARMOR, "Blows slide off it like rain off glass.", stack = 1, color = 0xFF7AE0FF, armor = 3, block = 0.34f, slot = Slot.SHIELD, gtier = 2))
        // ---- charms
        d(ItemDef(BONE_CHARM, "Bone Charm", Kind.ARMOR, "Knucklebones on a cord. Hardier, somehow.", stack = 1, color = 0xFFE8E0C8, hpBonus = 12, slot = Slot.CHARM))
        d(ItemDef(HUNTER_TOTEM, "Hunter's Totem", Kind.ARMOR, "A carved fox. The wild seems to forgive you.", stack = 1, color = 0xFFD07040, vsAnimal = 0.25f, move = 0.03f, slot = Slot.CHARM))
        d(ItemDef(GLIMMER_RING, "Glimmer Ring", Kind.ARMOR, "A ring with a caught light in it.", stack = 1, color = 0xFFFFF0A0, power = 1.15f, manaBonus = 12, slot = Slot.CHARM, gtier = 1))
        d(ItemDef(ECHO_PENDANT, "Echo Pendant", Kind.ARMOR, "Someone's memory, worn close. It keeps you.", stack = 1, color = 0xFF60E8C8, hpBonus = 25, power = 1.15f, slot = Slot.CHARM, gtier = 2))
        d(ItemDef(HEARTH_TOKEN, "Hearth Token", Kind.POTION, "A warm stone with your Hearth's ember in it. Use it to return home in a breath.", stack = 8, color = 0xFFFF9A40))
        d(ItemDef(WHEAT, "Duskwheat", Kind.MATERIAL, "Grain from your farms. Bake it at a fire.", color = 0xFFE8C060))
        d(ItemDef(BREAD, "Dark Bread", Kind.FOOD, "Dense, nutty, and it keeps.", color = 0xFF9A6A3A, hunger = 30, heal = 2))
        d(ItemDef(WOOL, "Wool", Kind.MATERIAL, "Thick and warm, from a woolly ram.", color = 0xFFE8E0D0))
        d(ItemDef(WOOL_CLOAK, "Woolen Cloak", Kind.ARMOR, "Heavy wool against the winter.", stack = 1, color = 0xFFC8B8A0, armor = 2, warmth = 6, slot = Slot.BODY))
        d(ItemDef(BOAT, "Boat", Kind.TOOL, "Hold it, aim at water and tap Launch. Tap Board to climb in; steer with the stick; tap Ashore to step out.", stack = 1, color = 0xFF8A6438))
        d(ItemDef(EMBER_GLAND, "Ember Gland", Kind.MATERIAL, "Still warm. Burns for hours.", color = 0xFFFF7A30))
        d(ItemDef(LEATHER, "Leather", Kind.MATERIAL, "Tanned hide: supple and strong. Made at a Tanning Rack.", color = 0xFF8A5A30))
        d(ItemDef(CLOTH, "Cloth", Kind.MATERIAL, "Woven at a Loom from fiber or wool.", color = 0xFFE0D8C0))
        d(ItemDef(JERKY, "Jerky", Kind.FOOD, "Dried meat. Filling, and it keeps forever.", glyph = "≡", color = 0xFFA0503A, hunger = 22, heal = 3))
        d(ItemDef(DRIED_FISH, "Dried Fish", Kind.FOOD, "Salted and dried on a rack.", glyph = "≈", color = 0xFFC8A070, hunger = 18, heal = 2))
        d(ItemDef(HOE, "Hoe", Kind.TOOL, "Hold it, aim at grass or dirt and tap Till to turn it into farmland. Then plant seeds or emberroot on it.", stack = 1, glyph = "⌐", color = 0xFFA08A60, durability = 200))
        d(ItemDef(SEEDS, "Duskwheat Seeds", Kind.MATERIAL, "Hold them, aim at farmland and tap Plant. Shake them from tall grass, or thresh them from wheat.", glyph = "∴", color = 0xFFD8C070))
        d(ItemDef(EMBERROOT, "Emberroot", Kind.FOOD, "A hot orange root. Eat it, roast it, or plant it on farmland to grow more.", glyph = "♠", color = 0xFFE06A2A, hunger = 9, thirst = 2))
        d(ItemDef(ROAST_ROOT, "Roast Emberroot", Kind.FOOD, "Sweet and warming.", glyph = "♠", color = 0xFFC0501A, hunger = 16, heal = 3))
        d(ItemDef(STARFUEL, "Star Fuel", Kind.MATERIAL, "Bottled daylight. One cell lifts a ship off a world; more carry it between the stars.", stack = 32, glyph = "✹", color = 0xFFFFC04A))
        d(ItemDef(STAR_METAL, "Star Metal", Kind.MATERIAL, "Smelted from the ore of other worlds. Lighter than it should be, and always a little cold.", glyph = "▬", color = 0xFFBFD8FF))
        d(ItemDef(PEARL, "Pearl", Kind.MATERIAL, "A bit of grit that somebody was very patient with.", glyph = "●", color = 0xFFF4ECF4))
        d(ItemDef(KELP, "Kelp", Kind.FOOD, "Chewy, salty, and longer than it looks.", glyph = "≀", color = 0xFF5A8A3A, hunger = 6))
        d(ItemDef(DRIED_KELP, "Dried Kelp", Kind.FOOD, "Crisp. It keeps for ever, or until you find it.", glyph = "≀", color = 0xFF3A5A2A, hunger = 16, heal = 2))
        d(ItemDef(SHELL, "Shell", Kind.MATERIAL, "Hold it to your ear. It's still talking about the sea.", glyph = "◓", color = 0xFFE8C8A8))
        d(ItemDef(GEL, "Glow Jelly", Kind.MATERIAL, "It shines by itself, and wobbles when you're not looking.", glyph = "◍", color = 0xFF8AF0E8))
        d(ItemDef(CORAL, "Coral", Kind.MATERIAL, "A town, built by very small people, one room at a time. You can build with it, too.", glyph = "♣", color = 0xFFF08A8A))
        d(ItemDef(SPONGE, "Sponge", Kind.MATERIAL, "It was alive a minute ago, and hadn't mentioned it.", glyph = "▩", color = 0xFFE8C850))
        d(ItemDef(CHOWDER, "Chowder", Kind.FOOD, "Hot, thick, and the answer to most kinds of weather.", stack = 16, glyph = "◒", color = 0xFFF0DCB0, hunger = 60, thirst = 25, heal = 20))
        d(ItemDef(SCALE, "Leviathan Scale", Kind.MATERIAL, "As big as a dinner plate, and it won't hold a scratch.", glyph = "◈", color = 0xFF4AC8B0))
        d(ItemDef(PGLASS, "Pressure Glass", Kind.BLOCK, "Glass that's been told what to expect. The sea can lean on it as hard as it likes.", glyph = "▣", color = 0xFFA8E0F0))
        d(ItemDef(GLOWCORAL, "Glow Coral", Kind.BLOCK, "It lights up a room, and hums if you leave it in the bath.", glyph = "✺", color = 0xFF8AFFE0))
        d(ItemDef(SUNKEN, "Drowned Stone", Kind.BLOCK, "Green, cold, and carved by somebody who had all the time in the world.", glyph = "▦", color = 0xFF5A9A8A))
        d(ItemDef(SUB, "The Thimble", Kind.MATERIAL, "A brass diving bell for one, with a window, a lamp and an arm. Hold it, aim at the sea, and tap Launch. It goes down 32.", stack = 1, glyph = "◉", color = 0xFFD8A850))
        d(ItemDef(DIVE_HELM, "Diving Helmet", Kind.ARMOR, "Brass and glass. One breath lasts ten times as long, you can go down to 42, and you stay where you are instead of bobbing up.", stack = 1, glyph = "◉", color = 0xFFD8A850, armor = 3, durability = 400, slot = Slot.HEAD, warmth = 4, gtier = 2))
        d(ItemDef(DEEP_SUIT, "Deep Suit", Kind.ARMOR, "Gray as a seal, warm as toast, and made for going down in. With a Diving Helmet you can swim to 160.", stack = 1, glyph = "♜", color = 0xFF7A8A9A, armor = 8, durability = 700, slot = Slot.BODY, warmth = 30, gtier = 3))
        d(ItemDef(TRIDENT, "Tidecaller's Trident", Kind.WEAPON, "It points at the sea, wherever you're standing.", stack = 1, glyph = "Ψ", color = 0xFF5AE0D0, damage = 34, durability = 900, slot = Slot.WEAPON, wclass = WClass.SPEAR, vsAnimal = 0.2f, gtier = 3))
        d(ItemDef(STARGLASS, "Crystal Shard", Kind.MATERIAL, "A splinter of living crystal. It hums if you hum first.", glyph = "◆", color = 0xFFC8E8FF))
        d(ItemDef(STAR_HEART, "Star Heart", Kind.MATERIAL, "The engine-soul of a ship that fell. It wants to go back up.", stack = 1, glyph = "✺", color = 0xFFFF9A5A))
        d(ItemDef(WORLD_HEART, "World Heart", Kind.MATERIAL, "A thread from the heart of a world, freely given. It is warm, and it knows the way home.", stack = 32, glyph = "❤", color = 0xFFFF7AB0))
        d(ItemDef(POD_FRUIT, "Starfruit", Kind.FOOD, "Sweet, fizzy, faintly glowing. Grows on nearly every world, and nobody knows why.", glyph = "∴", color = 0xFFFF8AB0, hunger = 16, thirst = 14))
        d(ItemDef(STRANGE_MEAT, "Strange Meat", Kind.FOOD, "It's a color meat shouldn't be. Better cooked. Probably.", glyph = "◖", color = 0xFF7A9AE0, hunger = 12, heal = -2))
        d(ItemDef(PROMISE_RING, "Promise Ring", Kind.MATERIAL, "A plain band with a glimmer set in it. There's only one thing it's for.", stack = 4, glyph = "o", color = 0xFFF0D890))
        d(ItemDef(BOUQUET, "Bouquet", Kind.MATERIAL, "Tied with string by somebody who took it seriously. A present for someone.", stack = 8, glyph = "*", color = 0xFFF08AA8))
        d(ItemDef(HONEYCAKE, "Honeycake", Kind.FOOD, "Gold at the edges, and gone by the time you've sat down. Makes a good present, if it lasts that long.", stack = 16, glyph = "◒", color = 0xFFE8B048, hunger = 38, heal = 10))
        d(ItemDef(VERSES, "Book of Verses", Kind.MATERIAL, "Small enough for a pocket. Someone has underlined one word on every page. A present for someone.", stack = 8, glyph = "=", color = 0xFF7A4A8A))
        d(ItemDef(TOY, "Wooden Goose", Kind.MATERIAL, "It rolls. It wobbles. It looks at you. Children can't be parted from it.", stack = 8, glyph = "^", color = 0xFFE8E0CC))
        d(ItemDef(STAR_JAM, "Traveler's Jam", Kind.FOOD, "Starfruit boiled down thick. Keeps forever; tastes like leaving.", stack = 16, glyph = "◒", color = 0xFFE04A8A, hunger = 42, thirst = 20, heal = 15))
        d(ItemDef(STEEL, "Steel Ingot", Kind.MATERIAL, "Iron and charcoal, made at a Smelter. The best metal there is.", glyph = "▬", color = 0xFFB8C8D8))
        d(ItemDef(LEATHER_VEST, "Leather Jerkin", Kind.ARMOR, "Supple leather, tougher and warmer than raw hide.", stack = 1, color = 0xFF8A5A30, armor = 5, warmth = 4, slot = Slot.BODY))
        d(ItemDef(LEATHER_HOOD, "Leather Hood", Kind.ARMOR, "Keeps rain off your neck.", stack = 1, color = 0xFF8A5A30, armor = 2, warmth = 2, slot = Slot.HEAD))
        d(ItemDef(LEATHER_BOOTS, "Leather Boots", Kind.ARMOR, "Dry feet are warm feet.", stack = 1, color = 0xFF7A4A28, armor = 2, warmth = 2, slot = Slot.FEET))
        d(ItemDef(CLOTH_TUNIC, "Quilted Tunic", Kind.ARMOR, "Layers of cloth: very warm, light to wear.", stack = 1, color = 0xFFD8C8A8, armor = 2, warmth = 7, slot = Slot.BODY))
        d(ItemDef(STEEL_SWORD, "Steel Longsword", Kind.WEAPON, "Smelter steel, keen and true.", stack = 1, glyph = "†", color = 0xFFD8E4F0, damage = 17, durability = 700, slot = Slot.WEAPON, wclass = WClass.SWORD))
        d(ItemDef(STEEL_HELM, "Steel Helm", Kind.ARMOR, "A smith's finest helm.", stack = 1, color = 0xFFC8D4E0, armor = 6, slot = Slot.HEAD))
        d(ItemDef(SILVER, "Silver", Kind.MATERIAL, "Coin of the realm. Markets pay it for your goods and sell their best wares for it.", stack = 9999, glyph = "◎", color = 0xFFD8DCE4))
        d(ItemDef(BRASS_INGOT, "Brass Ingot", Kind.MATERIAL, "Iron, coal and a breath of glimmer, made at an Aether Forge. The metal of the Aether Age.", glyph = "▬", color = 0xFFE0B84A))
        d(ItemDef(AETHER_LENS, "Aether Lens", Kind.MATERIAL, "Skyglass ground to focus aether. Lamps, clocks and finer things need it.", glyph = "◉", color = 0xFF7AE0FF))
        d(ItemDef(STORMBRAND, "Stormbrand", Kind.WEAPON, "Steel and brass around a living spark. Crackles when it strikes.", stack = 1, glyph = "ϟ", color = 0xFF9AE0FF, damage = 24, durability = 1200, slot = Slot.WEAPON, wclass = WClass.SWORD))
        d(ItemDef(SHEAR_CORE, "Shear Core", Kind.MATERIAL, "The part of a Shear machine that does the deciding. It's still warm. The best weapons and armor need one.", glyph = "◈", color = 0xFFFF6A5A))
        d(ItemDef(SPARK_PISTOL, "Spark Pistol", Kind.WEAPON, "Quick, light, and never runs out: it charges itself. Hold Strike to keep firing.", stack = 1, glyph = "¬", color = 0xFFE0B84A, damage = 9, durability = 1800, slot = Slot.WEAPON, wclass = WClass.GUN))
        d(ItemDef(STORM_RIFLE, "Storm Rifle", Kind.WEAPON, "Six bolts of lightning a second, for as long as it stays cool. Hold Strike to keep firing.", stack = 1, glyph = "¬", color = 0xFF9AE0FF, damage = 9, durability = 5000, slot = Slot.WEAPON, wclass = WClass.GUN, gtier = 2))
        d(ItemDef(THUNDER_TUBE, "Thunder Tube", Kind.WEAPON, "Fires a rocket. Everything near where it lands goes somewhere else.", stack = 1, glyph = "¬", color = 0xFFFF8A4A, damage = 62, durability = 1200, slot = Slot.WEAPON, wclass = WClass.GUN, gtier = 2))
        d(ItemDef(PULSE_BLADE, "Pulse Blade", Kind.WEAPON, "A hilt, and a line of light where the sword should be. It hums when you move it.", stack = 1, glyph = "†", color = 0xFF7AF0FF, damage = 29, durability = 3000, slot = Slot.WEAPON, wclass = WClass.SWORD, gtier = 2))
        d(ItemDef(AEGIS_SUIT, "Aegis Suit", Kind.ARMOR, "Star metal over leather, with a small engine in the back. It's warm, and it does some of the walking for you.", stack = 1, color = 0xFFB8C8DC, armor = 13, warmth = 6, move = 0.05f, hpBonus = 25, slot = Slot.BODY, gtier = 2))
        d(ItemDef(AEGIS_HELM, "Aegis Helm", Kind.ARMOR, "It tells you things in a small calm voice. Mostly how much danger you're in.", stack = 1, color = 0xFFB8C8DC, armor = 8, manaBonus = 15, slot = Slot.HEAD, gtier = 2))
        d(ItemDef(JUMP_BOOTS, "Jump Boots", Kind.ARMOR, "Hold Jump in the air, and they hold you up for a while.", stack = 1, color = 0xFF9AD8E8, armor = 5, move = 0.08f, slot = Slot.FEET, gtier = 2))
        d(ItemDef(CRUDE, "Crude Oil", Kind.MATERIAL, "A barrel of it: black, slow, and older than anything with a name. A Refinery turns it into fuel and plastic, and a Power House burns it as it is.", glyph = "▮", color = 0xFF2A2430))
        d(ItemDef(GAS, "Natural Gas", Kind.MATERIAL, "Pressed into a steel bottle. You can't see it, and you oughtn't to try with a candle.", glyph = "▯", color = 0xFF8AC8E8))
        d(ItemDef(FUEL, "Refined Fuel", Kind.MATERIAL, "Clear, sharp-smelling, and in a hurry. For engines, blasting charges and drills.", glyph = "▮", color = 0xFFF0A040))
        d(ItemDef(PLASTIC, "Plastic", Kind.MATERIAL, "Warm, light, and any shape you like. Nobody's thought of what to do with most of it yet.", glyph = "▤", color = 0xFFF0E0D0))
        d(ItemDef(GOLD, "Gold Bar", Kind.MATERIAL, "Out of the riverbed, a spoonful at a time. Every market wants it.", glyph = "▬", color = 0xFFFFD050))
        d(ItemDef(CIRCUIT, "Thinking Plate", Kind.MATERIAL, "Brass lines on a green plate, with a grain of glimmer in the middle. It remembers what you tell it.", glyph = "▦", color = 0xFF4AC87A))
        d(ItemDef(CHARGE, "Blasting Charge", Kind.MATERIAL, "Aim at rock or earth and tap Set. Then walk away, quite quickly. Whatever it breaks lands in your pack, and it never harms anything built.", glyph = "✸", color = 0xFFD84A3A, stack = 16))
        d(ItemDef(SEEKER, "Seeker's Rod", Kind.TOOL, "A forked brass rod that leans toward whatever's under the ground. Hold it and tap Seek: it finds the nearest coal, ore, oil or gas that nobody's found yet.", stack = 1, glyph = "Y", color = 0xFFE0B040))
        d(ItemDef(DRILL, "Power Drill", Kind.TOOL, "Goes through anything, and you with it, if you don't lean back.", stack = 1, glyph = "⛏", color = 0xFFF0B030, tool = Tool.PICK, tier = 4, speed = 16f, damage = 9, durability = 3000))
        d(ItemDef(CHAINSAW, "Chainsaw", Kind.TOOL, "One pull, two pulls, and then everybody in the forest knows you're here.", stack = 1, glyph = "⚒", color = 0xFFE8603A, tool = Tool.AXE, tier = 3, speed = 14f, damage = 14, durability = 3000))
        d(ItemDef(CHART, "Wayfinder's Chart", Kind.MATERIAL, "Points toward the nearest unsolved Sanctum while carried.", stack = 1, glyph = "✧", color = 0xFFE8C46A))
    }

    fun def(id: Int): ItemDef = (if (id in 0..511) defs[id] else defs[id and 255]) ?: defs[B.DIRT]!!
    private val ONES = setOf("Ring", "Bouquet", "Honeycake", "Shard", "Log", "Stick", "Ingot", "Frame", "Plate", "Core", "Lamp", "Heart", "Egg", "Vial", "Feather", "Hide", "Bone", "Tusk", "Gland", "Ladder", "Lantern", "Moonbloom", "Glowcap", "Brick", "Arrow", "Bandage", "Draught", "Tonic", "Token", "Draft")
    /** "4 Aether Shards", "1 Log", "20 Planks". */
    fun many(n: Int, id: Int): String { val s = name(id); val last = s.substringAfterLast(' '); return "$n " + if (n == 1) s else if (last in ONES) s + "s" else if (last == "Torch" || last == "Lens") s + "es" else if (last == "Bookshelf") "Bookshelves" else s }
    fun name(id: Int) = def(id).name
    /** What goes beside what on a shelf: 1 food and drink, 2 things to wear and fight with, 3 tools, 4 blocks and furniture, 5 everything you make things from. */
    fun shelf(id: Int): Int { val d = def(id); return if (d.kind == Kind.FOOD || d.kind == Kind.POTION || d.kind == Kind.VESSEL || id == RAW_MEAT || id == RAW_FISH || id == WHEAT || id == EGG) 1 else if (d.slot != Slot.NONE || id == ARROW) 2 else if (d.kind == Kind.TOOL) 3 else if (d.kind == Kind.BLOCK) 4 else 5 }
    val shelves = listOf("All", "Food", "Gear", "Tools", "Blocks", "Materials")
    fun isPlaceable(id: Int) = id in 1 until 128 && def(id).kind == Kind.BLOCK || id in PGLASS..SUNKEN || id == CORAL
}

class Recipe(val out: Int, val count: Int, val inputs: List<Pair<Int, Int>>, val station: Int = 0, val needSigil: Int = -1)

object Recipes {
    const val HAND = 0; const val BENCH = 1; const val FURNACE = 2; const val ALTAR = 3; const val FIRE = 4
    const val SMELTER = 5; const val TANNING = 6; const val DRYING = 7; const val LOOM = 8; const val FORGE = 9
    val stationNames = listOf("By hand", "Workbench", "Furnace", "Altar", "Fire", "Smelter", "Tanning Rack", "Drying Rack", "Loom", "Aether Forge")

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
        Recipe(B.HEARTH, 1, listOf(B.COBBLE to 8, B.LOG to 2, I.FIBER to 4)),
        Recipe(I.HEARTH_TOKEN, 2, listOf(I.GLIMMER to 1, I.BONE to 1, B.COBBLE to 1)),
        Recipe(B.PALE_PLANKS, 4, listOf(B.PALE_LOG to 1)),
        Recipe(B.LADDER, 3, listOf(I.STICK to 7)),
        Recipe(I.BOW, 1, listOf(I.STICK to 3, I.FIBER to 3)),
        Recipe(I.ARROW, 4, listOf(I.STICK to 1, I.FLINT to 1, I.FEATHER to 1)),
        Recipe(I.ARROW, 2, listOf(I.STICK to 1, I.FLINT to 1)),
        Recipe(I.ROD, 1, listOf(I.STICK to 3, I.FIBER to 2)),
        Recipe(I.SKIN_EMPTY, 1, listOf(I.HIDE to 2, I.FIBER to 2)),
        Recipe(B.BED, 1, listOf(I.FIBER to 6, B.PLANKS to 3)),
        Recipe(B.CHEST, 1, listOf(B.PLANKS to 8)),
        Recipe(B.WAYSTONE, 1, listOf(B.COBBLE to 12, I.GLIMMER to 1, I.FLINT to 2), BENCH),
        Recipe(B.DOOR, 1, listOf(B.PLANKS to 6), BENCH),
        Recipe(B.STONE_BRICK, 4, listOf(B.COBBLE to 4), BENCH),
        Recipe(B.TIMBER, 4, listOf(B.PLANKS to 2, B.CLAY to 2), BENCH),
        Recipe(B.POLISHED_STONE, 4, listOf(B.COBBLE to 4, B.SAND to 1), BENCH),
        Recipe(B.BOOKSHELF, 1, listOf(B.PLANKS to 6, I.HIDE to 3), BENCH),
        Recipe(B.ROOF_TILES, 4, listOf(B.CLAY to 3), FURNACE),
        Recipe(I.SPEAR, 1, listOf(I.STICK to 2, I.TUSK to 1, I.FIBER to 2), BENCH),
        Recipe(I.FLINT_KNIFE, 1, listOf(I.FLINT to 2, I.STICK to 1, I.FIBER to 1)),
        Recipe(I.BONE_CLUB, 1, listOf(I.BONE to 4, I.STICK to 1, I.FIBER to 2), BENCH),
        Recipe(I.EMBER_ROD, 1, listOf(I.STICK to 2, I.GLIMMER to 2, I.FIBER to 1), BENCH),
        Recipe(I.HIDE_CAP, 1, listOf(I.HIDE to 2, I.FIBER to 2), BENCH),
        Recipe(I.HIDE_BOOTS, 1, listOf(I.HIDE to 2, I.FIBER to 2), BENCH),
        Recipe(I.FUR_HOOD, 1, listOf(I.FUR to 3, I.FIBER to 2), BENCH),
        Recipe(I.BUCKLER, 1, listOf(B.PLANKS to 5, I.HIDE to 1), BENCH),
        Recipe(I.BONE_CHARM, 1, listOf(I.BONE to 3, I.FIBER to 2), BENCH),
        Recipe(I.HUNTER_TOTEM, 1, listOf(I.FUR to 2, I.TUSK to 1, I.FEATHER to 3), BENCH),
        Recipe(I.IRON_DAGGER, 1, listOf(I.IRON to 2, I.HIDE to 1), BENCH),
        Recipe(I.IRON_MACE, 1, listOf(I.IRON to 4, I.STICK to 2), BENCH),
        Recipe(I.IRON_BATTLEAXE, 1, listOf(I.IRON to 4, I.STICK to 2, I.HIDE to 1), BENCH),
        Recipe(I.IRON_SPEAR, 1, listOf(I.IRON to 3, I.STICK to 3), BENCH),
        Recipe(I.HORNBOW, 1, listOf(I.BONE to 3, I.STICK to 2, I.FIBER to 4, I.IRON to 1), BENCH),
        Recipe(I.IRON_HELM, 1, listOf(I.IRON to 4), BENCH),
        Recipe(I.IRON_GREAVES, 1, listOf(I.IRON to 4, I.HIDE to 1), BENCH),
        Recipe(I.IRON_SHIELD, 1, listOf(I.IRON to 5, B.PLANKS to 2), BENCH),
        Recipe(I.GLIMMER_RING, 1, listOf(I.IRON to 1, I.GLIMMER to 4), BENCH),
        Recipe(I.FUR_COAT, 1, listOf(I.FUR to 6, I.FIBER to 3), BENCH),
        Recipe(I.COOKED_FISH, 1, listOf(I.RAW_FISH to 1), FIRE),
        Recipe(I.BREAD, 2, listOf(I.WHEAT to 3), FIRE),
        Recipe(B.FENCE, 4, listOf(I.STICK to 6), HAND),
        Recipe(I.WOOL_CLOAK, 1, listOf(I.WOOL to 6, I.FIBER to 2), BENCH),
        Recipe(I.BOAT, 1, listOf(B.PLANKS to 6, I.STICK to 2, I.FIBER to 2), BENCH),
        Recipe(B.TORCH, 8, listOf(I.EMBER_GLAND to 1, I.STICK to 4)),
        Recipe(I.STEW, 2, listOf(B.MUSHROOM to 3, I.WHEAT to 1), FIRE),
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
        Recipe(I.AETHER_DAGGER, 1, listOf(I.AETHER to 3, I.IRON to 1, I.HIDE to 1), ALTAR),
        Recipe(I.STARFALL_MAUL, 1, listOf(I.AETHER to 5, I.IRON to 4, B.PALE_LOG to 1), ALTAR),
        Recipe(I.AETHER_CLEAVER, 1, listOf(I.AETHER to 5, I.IRON to 2, B.PALE_LOG to 1), ALTAR),
        Recipe(I.AETHER_GLAIVE, 1, listOf(I.AETHER to 4, B.PALE_LOG to 2), ALTAR),
        Recipe(I.AETHER_BOW, 1, listOf(I.AETHER to 4, B.PALE_LOG to 2, I.FIBER to 6), ALTAR),
        Recipe(I.AETHER_CIRCLET, 1, listOf(I.AETHER to 3, I.GLIMMER to 4), ALTAR),
        Recipe(I.AETHER_ROBE, 1, listOf(I.AETHER to 4, I.FUR to 4, I.GLIMMER to 4), ALTAR),
        Recipe(I.AETHER_AEGIS, 1, listOf(I.AETHER to 5, I.IRON to 3), ALTAR),
        Recipe(I.ECHO_PENDANT, 1, listOf(I.ECHO to 1, I.GLIMMER to 3, I.IRON to 1), ALTAR),
        Recipe(I.CHART, 1, listOf(I.ECHO to 1, I.HIDE to 1, I.GLIMMER to 2), ALTAR),
        Recipe(B.MOONBLOOM, 1, listOf(I.GLIMMER to 2, B.FLOWER_RED to 1), ALTAR),
        // camp building
        Recipe(B.GATE, 1, listOf(I.STICK to 4, B.PLANKS to 2)),
        Recipe(B.DRYING_RACK, 1, listOf(I.STICK to 6, I.FIBER to 3)),
        Recipe(I.HOE, 1, listOf(I.STICK to 2, I.FLINT to 1, I.FIBER to 1)),
        Recipe(I.HOE, 1, listOf(I.STICK to 2, B.COBBLE to 2), BENCH),
        Recipe(I.SEEDS, 3, listOf(I.WHEAT to 1)),
        Recipe(B.WELL, 1, listOf(B.COBBLE to 12, B.PLANKS to 3, I.FIBER to 4), BENCH),
        Recipe(B.TANNING_RACK, 1, listOf(I.STICK to 6, I.FIBER to 4, B.PLANKS to 2), BENCH),
        Recipe(B.LOOM, 1, listOf(B.PLANKS to 6, I.STICK to 4, I.FIBER to 6), BENCH),
        Recipe(B.SMELTER, 1, listOf(B.COBBLE to 10, B.CLAY to 6, I.IRON to 2), BENCH),
        Recipe(B.SPIKES, 2, listOf(I.STICK to 4, I.FLINT to 1), BENCH),
        Recipe(B.SPIKES, 4, listOf(I.STICK to 2, I.IRON to 1), BENCH),
        Recipe(I.LEATHER, 1, listOf(I.HIDE to 2), TANNING),
        Recipe(I.LEATHER, 2, listOf(I.FUR to 2), TANNING),
        Recipe(I.LEATHER_VEST, 1, listOf(I.LEATHER to 5, I.FIBER to 2), TANNING),
        Recipe(I.LEATHER_HOOD, 1, listOf(I.LEATHER to 2, I.FIBER to 1), TANNING),
        Recipe(I.LEATHER_BOOTS, 1, listOf(I.LEATHER to 2, I.FIBER to 1), TANNING),
        Recipe(I.SKIN_EMPTY, 1, listOf(I.LEATHER to 1), TANNING),
        Recipe(I.JERKY, 2, listOf(I.RAW_MEAT to 2), DRYING),
        Recipe(I.DRIED_FISH, 2, listOf(I.RAW_FISH to 2), DRYING),
        Recipe(I.CLOTH, 1, listOf(I.FIBER to 4), LOOM),
        Recipe(I.CLOTH, 2, listOf(I.WOOL to 2), LOOM),
        Recipe(I.CLOTH_TUNIC, 1, listOf(I.CLOTH to 5), LOOM),
        Recipe(I.BANDAGE, 4, listOf(I.CLOTH to 1), LOOM),
        Recipe(B.BED, 1, listOf(I.CLOTH to 3, B.PLANKS to 3), LOOM),
        Recipe(I.IRON, 3, listOf(B.IRON_ORE to 2, I.COAL to 1), SMELTER),
        Recipe(I.STEEL, 1, listOf(I.IRON to 2, I.COAL to 2), SMELTER),
        Recipe(B.GLASS, 3, listOf(B.SAND to 2, I.COAL to 1), SMELTER),
        Recipe(B.BRICK, 6, listOf(B.CLAY to 4), SMELTER),
        Recipe(I.STEEL_SWORD, 1, listOf(I.STEEL to 3, I.LEATHER to 1), BENCH),
        Recipe(I.STEEL_HELM, 1, listOf(I.STEEL to 4, I.LEATHER to 1), BENCH),
        Recipe(I.ROAST_ROOT, 1, listOf(I.EMBERROOT to 1), FIRE),
        // the Aether Age
        Recipe(I.BRASS_INGOT, 2, listOf(I.IRON to 2, I.COAL to 1, I.GLIMMER to 1), FORGE),
        Recipe(B.BRASS, 4, listOf(I.BRASS_INGOT to 2), FORGE),
        Recipe(B.SKYGLASS, 4, listOf(B.GLASS to 4, I.GLIMMER to 1), FORGE),
        Recipe(I.AETHER_LENS, 1, listOf(B.SKYGLASS to 1, I.GLIMMER to 1), FORGE),
        Recipe(B.AETHER_LAMP, 2, listOf(I.BRASS_INGOT to 1, I.AETHER_LENS to 1), FORGE),
        Recipe(B.CLOCK, 1, listOf(I.BRASS_INGOT to 3, I.AETHER_LENS to 1), FORGE),
        Recipe(I.STARFUEL, 2, listOf(I.AETHER to 1, I.COAL to 2, I.GLIMMER to 1), BENCH),
        Recipe(I.STAR_METAL, 1, listOf(B.STAR_ORE to 1, I.COAL to 1), FURNACE),
        Recipe(I.PROMISE_RING, 1, listOf(I.IRON to 2, I.GLIMMER to 5, I.AETHER to 1), BENCH),
        Recipe(I.BOUQUET, 1, listOf(B.FLOWER_RED to 3, I.FIBER to 2), HAND),
        Recipe(I.HONEYCAKE, 2, listOf(I.WHEAT to 3, I.DUSKBERRY to 3), FIRE),
        Recipe(I.VERSES, 1, listOf(I.LEATHER to 1, I.FEATHER to 1, I.FIBER to 6), BENCH),
        Recipe(I.TOY, 1, listOf(B.PLANKS to 2, I.STICK to 2), BENCH),
        Recipe(I.STAR_JAM, 2, listOf(I.POD_FRUIT to 4), FIRE),
        Recipe(I.COOKED_MEAT, 1, listOf(I.STRANGE_MEAT to 1), FIRE),
        Recipe(B.HULL, 4, listOf(I.STEEL to 1, I.IRON to 1), SMELTER),
        Recipe(B.TELESCOPE, 1, listOf(I.BRASS_INGOT to 2, B.GLASS to 2, B.PLANKS to 4), BENCH),
        Recipe(I.SEEKER, 1, listOf(I.STICK to 2, I.IRON to 2, I.GLIMMER to 1), BENCH),
        Recipe(I.CHARGE, 4, listOf(I.COAL to 4, I.FLINT to 2, I.FIBER to 2), BENCH),
        Recipe(I.CHARGE, 8, listOf(I.FUEL to 1, I.COAL to 2, I.FIBER to 2), BENCH),
        Recipe(I.STARFUEL, 3, listOf(I.FUEL to 1, I.GLIMMER to 1), BENCH),
        Recipe(I.DRILL, 1, listOf(I.STEEL to 5, I.CIRCUIT to 2, I.FUEL to 4), FORGE),
        Recipe(I.CHAINSAW, 1, listOf(I.STEEL to 4, I.CIRCUIT to 1, I.FUEL to 4), FORGE),
        Recipe(I.SPARK_PISTOL, 1, listOf(I.STEEL to 3, I.BRASS_INGOT to 2, I.GLIMMER to 4), BENCH),
        Recipe(I.STORM_RIFLE, 1, listOf(I.STEEL to 4, I.STAR_METAL to 3, I.SHEAR_CORE to 2, I.AETHER_LENS to 1), FORGE),
        Recipe(I.THUNDER_TUBE, 1, listOf(I.STEEL to 6, I.BRASS_INGOT to 4, I.STAR_METAL to 4, I.SHEAR_CORE to 4), FORGE),
        Recipe(I.PULSE_BLADE, 1, listOf(I.STAR_METAL to 4, I.STARGLASS to 4, I.SHEAR_CORE to 3, I.AETHER to 4), FORGE),
        Recipe(I.AEGIS_SUIT, 1, listOf(I.STAR_METAL to 6, I.STEEL to 4, I.LEATHER to 4, I.SHEAR_CORE to 3), FORGE),
        Recipe(I.AEGIS_HELM, 1, listOf(I.STAR_METAL to 3, I.STARGLASS to 2, I.SHEAR_CORE to 1), FORGE),
        Recipe(I.JUMP_BOOTS, 1, listOf(I.STAR_METAL to 3, I.LEATHER to 4, I.AETHER to 2, I.SHEAR_CORE to 2), FORGE),
        Recipe(I.DRIED_KELP, 2, listOf(I.KELP to 2), DRYING),
        Recipe(I.CHOWDER, 2, listOf(I.RAW_FISH to 3, I.KELP to 2, I.EMBERROOT to 1), FIRE),
        Recipe(I.PGLASS, 4, listOf(B.GLASS to 4, I.IRON to 1), SMELTER),
        Recipe(I.SUB, 1, listOf(I.IRON to 10, I.PGLASS to 3, I.LEATHER to 4, I.BRASS_INGOT to 4), BENCH),
        Recipe(I.DIVE_HELM, 1, listOf(I.IRON to 6, I.PGLASS to 1, I.LEATHER to 2), BENCH),
        Recipe(I.DEEP_SUIT, 1, listOf(I.LEATHER to 8, I.SPONGE to 4, I.GEL to 6, I.PEARL to 2), BENCH),
        Recipe(I.TRIDENT, 1, listOf(I.STEEL to 4, I.SCALE to 2, I.PEARL to 3, I.CORAL to 4), FORGE),
        Recipe(B.LANTERN, 3, listOf(I.GEL to 2, B.GLASS to 1), BENCH),
        Recipe(I.BANDAGE, 4, listOf(I.KELP to 4, I.FIBER to 2), HAND),
        Recipe(I.STORMBRAND, 1, listOf(I.STEEL to 3, I.BRASS_INGOT to 2, I.AETHER to 2), FORGE),
        Recipe(B.AETHER_FORGE, 1, listOf(I.STEEL to 4, I.AETHER to 2, I.GLIMMER to 4, B.STONE_BRICK to 8), BENCH),
    ).filter { it.inputs.isNotEmpty() }
}
