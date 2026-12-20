package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B

/** Who you are: how you look, and the calling that shapes how you survive. */
object Looks {
    val bodies = listOf("Masculine", "Feminine", "Broad", "Lithe")
    val skins = listOf(0xF0D2B8L, 0xE0B48CL, 0xC08A60L, 0x9A6844L, 0x6E4630L, 0x4A3022L, 0x9AA0A8L, 0x7A9A80L)
    val skinNames = listOf("Porcelain", "Peach", "Honey", "Bronze", "Umber", "Deep earth", "Ash-touched", "Moss-touched")
    val hairs = listOf("Short", "Long", "Braid", "Topknot", "Shaven", "Wild")
    val hairColors = listOf(0x1A1410L, 0x5A3A22L, 0xA06A3AL, 0xD8B070L, 0xE8E4DCL, 0xA8302AL, 0x5A7AB0L, 0x6A4A8AL)
    val hairColorNames = listOf("Black", "Brown", "Auburn", "Gold", "White", "Crimson", "Storm-blue", "Violet")
    val eyes = listOf(0x1A1A20L, 0x3A6AA0L, 0x5A8A3AL, 0x8A5A2AL, 0xE8A030L, 0x9AE0B0L)
    val eyeNames = listOf("Dark", "Blue", "Green", "Hazel", "Ember", "Ghost-green")
}

enum class Calling(val title: String, val tagline: String, val desc: String, val perks: List<String>, val cloak: Long, val tunic: Long, val accent: Long) {
    THORNWARDEN("Thornwarden", "Bark-skinned guardian of the old woods",
        "The forest grew into you. Your skin is part bark, and you heal in the sun. You stand in front so others can run.",
        listOf("+30 life, +2 armour", "Heal slowly in daylight", "Starts with a spear and a buckler"), 0x3A5A2AL, 0x5A4A30L, 0x8AB040L),
    EMBERSAGE("Ember Sage", "Keeper of a fire that never goes out",
        "A coal burns behind your eyes. Spells come easily and your will returns fast, but steel feels heavy in your hands.",
        listOf("+40 will, will returns 50% faster", "Spells cost 25% less", "Starts with an Ember Rod and tonics"), 0x7A2A22L, 0x4A2A2AL, 0xFFA040L),
    THREADRUNNER("Threadrunner", "Swift scout who walks between the threads",
        "You learned to move where the world's weave is thin. Fast, hard to see, and your arrows find the gaps.",
        listOf("+15% speed, +12% critical hits", "Hollows notice you from less far", "Starts with a bow, 30 arrows and a knife"), 0x3A4A50L, 0x4A5A5AL, 0x6AD0C8L),
    HEARTHWRIGHT("Hearthwright", "Builder of homes in a homeless world",
        "Where you rest, walls rise. You craft more from less, and anything you plan goes up fast.",
        listOf("Crafting sometimes makes one extra", "Your buildings rise twice as fast", "Starts with a Hearthstone, a hoe and seeds"), 0x7A5A2AL, 0x6A5A40L, 0xFFC060L),
    BONECHANTER("Bonechanter", "Speaker for the restless dead",
        "The Hollows were people once, and they remember you. Your blows drink a little life from what they strike.",
        listOf("Melee heals you (15% of damage)", "Hollows and bones hit you 25% softer", "Starts with a bone club and a bone charm"), 0x22201EL, 0x3A3630L, 0xD8D0B8L),
    TIDECALLER("Tidecaller", "Child of the rivers and the deep",
        "Water answers you. You swim like an otter, hold your breath for ages, and your boat flies.",
        listOf("Swim fast, breath lasts 4 times longer", "Thirst drains half as fast", "Starts with a boat, a fishing rod and a full waterskin"), 0x1E3A5AL, 0x2A4A5AL, 0x6AE0E0L),
}

class Hero {
    var name = "Wanderer"
    var body = 0; var skin = 1; var hair = 0; var hairColor = 1; var eye = 0
    var calling = Calling.THORNWARDEN

    fun copyFrom(o: Hero) { name = o.name; body = o.body; skin = o.skin; hair = o.hair; hairColor = o.hairColor; eye = o.eye; calling = o.calling }

    /** Starting gear for the calling, on top of the traveller's bundle. */
    fun kit(g: Game) {
        when (calling) {
            Calling.THORNWARDEN -> { g.give(I.SPEAR, 1, false, Gear.pack(1, 0, 0, 128)) }
            Calling.EMBERSAGE -> { g.give(I.EMBER_ROD, 1, false, Gear.pack(1, 0, 0, 128)); g.give(I.MANA_TONIC, 3); g.give(I.GLIMMER, 3) }
            Calling.THREADRUNNER -> { g.give(I.ARROW, 30); g.give(I.FLINT_KNIFE, 1, false, Gear.pack(1, 0, 0, 128)) }
            Calling.HEARTHWRIGHT -> { g.give(B.HEARTH, 1); g.give(I.HOE, 1); g.give(I.SEEDS, 8); g.give(B.PLANKS, 24); g.give(B.CHEST, 1) }
            Calling.BONECHANTER -> { g.give(I.BONE_CLUB, 1, false, Gear.pack(1, 0, 0, 128)); g.give(I.BONE_CHARM, 1, false, Gear.pack(1, 0, 0, 128)); g.give(I.BONE, 6) }
            Calling.TIDECALLER -> { g.give(I.BOAT, 1); g.give(I.ROD, 1); g.give(I.SKIN_FULL, 2) }
        }
    }

    /** What the calling adds to your gear's numbers, every frame. */
    fun stats(s: GearStats) {
        when (calling) {
            Calling.THORNWARDEN -> { s.maxHp += 30f; s.armor += 2f }
            Calling.EMBERSAGE -> { s.mana += 40f }
            Calling.THREADRUNNER -> { s.move += 0.15f; s.crit += 0.12f }
            Calling.BONECHANTER -> { s.lifesteal += 0.15f }
            else -> {}
        }
    }
}
