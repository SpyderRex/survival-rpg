package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B

/** The market's shop: wares grow with the settlement, and it buys almost anything for silver. */
object Shop {
    class Ware(val id: Int, val count: Int, val price: Int, val minLevel: Int)

    val wares = listOf(
        // a village market (level 2)
        Ware(I.SEEDS, 6, 3, 2), Ware(I.HOE, 1, 8, 2), Ware(B.TORCH, 6, 4, 2), Ware(I.COOKED_MEAT, 3, 5, 2), Ware(I.BREAD, 3, 5, 2),
        Ware(I.SKIN_EMPTY, 1, 5, 2), Ware(I.BANDAGE, 3, 4, 2), Ware(I.LEATHER, 2, 8, 2), Ware(B.GLASS, 4, 6, 2), Ware(B.LANTERN, 1, 10, 2),
        Ware(I.IRON, 2, 10, 2), Ware(I.COAL, 4, 4, 2), Ware(I.ARROW, 16, 8, 2), Ware(I.HEAL_DRAUGHT, 1, 15, 2), Ware(I.BOAT, 1, 25, 2),
        Ware(B.ROOF_TILES, 12, 10, 2), Ware(B.STONE_BRICK, 16, 12, 2), Ware(I.STONE_PICK, 1, 10, 2), Ware(I.LEATHER_VEST, 1, 45, 2),
        // a town (level 3)
        Ware(I.STEEL, 1, 22, 3), Ware(I.MANA_TONIC, 1, 15, 3), Ware(I.GLIMMER, 1, 14, 3), Ware(I.WOOL_CLOAK, 1, 40, 3), Ware(I.CLOTH_TUNIC, 1, 55, 3),
        Ware(I.HONEYCAKE, 1, 9, 3), Ware(I.BOUQUET, 1, 10, 3), Ware(I.CHART, 1, 30, 3), Ware(I.HEARTH_TOKEN, 1, 20, 3), Ware(I.IRON_SHIELD, 1, 70, 3), Ware(I.STEEL_SWORD, 1, 130, 3), Ware(I.STEEL_HELM, 1, 110, 3),
        Ware(B.POLISHED_STONE, 16, 14, 3), Ware(B.BOOKSHELF, 2, 16, 3),
        // a city (level 4)
        Ware(I.AETHER, 1, 40, 4), Ware(I.BRASS_INGOT, 2, 30, 4), Ware(B.AETHER_LAMP, 1, 30, 4), Ware(B.SKYGLASS, 8, 28, 4), Ware(I.AETHER_LENS, 1, 35, 4),
        Ware(I.GLIMMER_RING, 1, 160, 4), Ware(I.FLEET_BOOTS, 1, 160, 4),
        // an Aether City (level 5)
        Ware(I.STORMBRAND, 1, 420, 5), Ware(B.CLOCK, 1, 60, 5), Ware(B.BRASS, 16, 50, 5),
    )

    fun stock(level: Int) = wares.filter { it.minLevel <= level }

    private val prices = mapOf(
        I.HIDE to 2, I.FUR to 3, I.RAW_MEAT to 1, I.COOKED_MEAT to 2, I.RAW_FISH to 1, I.COOKED_FISH to 2, I.WHEAT to 1, I.BREAD to 3, I.EMBERROOT to 1,
        I.ROAST_ROOT to 2, I.JERKY to 3, I.DRIED_FISH to 3, I.LEATHER to 4, I.WOOL to 2, I.CLOTH to 3, I.IRON to 5, I.CRUDE to 3, I.GAS to 3, I.FUEL to 5, I.PLASTIC to 4, I.GOLD to 60, I.CIRCUIT to 24, I.CHARGE to 3, I.SEEKER to 12, I.DRILL to 160, I.CHAINSAW to 120, I.STEEL to 12, I.COAL to 1, I.GLIMMER to 7,
        I.AETHER to 20, I.BONE to 1, I.FEATHER to 1, I.TUSK to 8, I.EMBER_GLAND to 6, I.DUSKBERRY to 1, I.STEW to 4, B.LOG to 1, B.PLANKS to 1,
        B.COBBLE to 1, B.STONE_BRICK to 1, B.GLASS to 2, I.BRASS_INGOT to 14, I.ECHO to 25, I.HEAL_DRAUGHT to 6, I.MANA_TONIC to 6,
    )

    /** What the shop pays for one of these. */
    fun sellPrice(id: Int, meta: Int): Int {
        if (id == I.SILVER || id == 0) return 0
        prices[id]?.let { return it }
        if (Gear.isGear(id)) return 8 + Gear.rarity(meta) * 14 + I.def(id).damage / 2 + I.def(id).armor * 2
        val k = I.def(id).kind
        return if (k == Kind.FOOD || k == Kind.MATERIAL) 1 else if (id < 128) 0 else 2
    }
}
