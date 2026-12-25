package com.spyderrex.sigilwild.game

import kotlin.random.Random
import com.spyderrex.sigilwild.engine.B

/** Equipment slots. */
object Slot {
    const val NONE = -1; const val WEAPON = 0; const val SHIELD = 1; const val HEAD = 2; const val BODY = 3; const val FEET = 4; const val CHARM = 5
    const val COUNT = 6
    val names = listOf("Weapon", "Shield", "Head", "Body", "Feet", "Charm")
}

/** Weapon families: each attacks differently. */
object WClass {
    const val NONE = 0; const val DAGGER = 1; const val SWORD = 2; const val AXE = 3; const val MACE = 4; const val SPEAR = 5; const val BOW = 6; const val WAND = 7; const val GUN = 8
    val names = listOf("", "Dagger", "Sword", "Axe", "Mace", "Spear", "Bow", "Wand", "Gun")
    val interval = floatArrayOf(0.5f, 0.3f, 0.45f, 0.65f, 0.75f, 0.55f, 0.75f, 0.6f, 0.3f)   // seconds between attacks
    val reach = floatArrayOf(4.2f, 4.0f, 4.6f, 4.6f, 4.4f, 6.5f, 40f, 30f, 45f)
    val critBase = floatArrayOf(0.04f, 0.15f, 0.08f, 0.06f, 0.05f, 0.07f, 0.08f, 0.05f, 0.08f)
    val note = listOf("", "Very fast, frequent criticals.", "Balanced speed and damage.", "Slow, heavy blows. Strong against armored foes.", "Slowest, crushing. Strong against armored foes; knocks back.",
        "Long reach. Keep foes at a distance.", "Shoots arrows where you aim. Needs arrows.", "Shoots a bolt of will at range. Strengthens your spells.", "Shoots straight, and needs no arrows. Hold to keep firing; let it cool now and then. Trains Archery.")
    /** Some guns are quicker than others. */
    fun pace(id: Int) = when (id) { I.STORM_RIFLE -> 0.16f; I.THUNDER_TUBE -> 1.5f; I.SPARK_PISTOL -> 0.3f; else -> interval[I.def(id).wclass] }
    fun shoots(c: Int) = c == BOW || c == WAND || c == GUN
    fun isBlade(c: Int) = c == DAGGER || c == SWORD || c == SPEAR
    fun isHeavy(c: Int) = c == AXE || c == MACE
}

object Rarity {
    val names = listOf("Common", "Fine", "Rare", "Epic", "Legendary")
    val colors = longArrayOf(0xFFE8E2D4, 0xFF7AD86A, 0xFF5AA8FF, 0xFFC07AFF, 0xFFFFC040)
    val mult = floatArrayOf(1f, 1.12f, 1.26f, 1.42f, 1.62f)
}

/** Magical traits that can appear on gear. */
object Affix {
    const val NONE = 0; const val KEEN = 1; const val EMBERS = 2; const val FROST = 3; const val VAMPIRIC = 4; const val SWIFT = 5; const val WARDING = 6
    const val SAGE = 7; const val HUNTER = 8; const val BANE = 9; const val STURDY = 10; const val VIGOR = 11; const val FLEET = 12
    const val COUNT = 13
    val prefix = listOf("", "Keen", "", "", "Vampiric", "Swift", "Warding", "", "Hunter's", "Hollowbane", "Sturdy", "", "Fleet")
    val suffix = listOf("", "", "of Embers", "of Frost", "", "", "", "of the Sage", "", "", "", "of Vigor", "")
    val desc = listOf("", "+12% critical chance", "Fire: +20% damage, sets foes burning", "Frost: hits slow foes", "Heals you for 8% of damage dealt", "Attacks 15% faster",
        "+3 armor", "+25% spell power", "+35% damage to animals", "+40% damage to Hollows and Wardens", "Twice as durable, +2 armor", "+15 maximum life", "+8% movement speed")
    val weaponOnly = setOf(KEEN, EMBERS, FROST, VAMPIRIC, SWIFT, HUNTER, BANE)
    val armorOnly = setOf(WARDING, VIGOR, FLEET)
}

class GearStats {
    var damage = 0f; var interval = 0.5f; var reach = 4.2f; var crit = 0f; var armor = 0f; var block = 0f
    var power = 0f; var warmth = 0f; var maxHp = 0f; var mana = 0f; var move = 0f; var lifesteal = 0f
    var fire = 0f; var slow = 0f; var vsAnimal = 0f; var vsHollow = 0f; var wclass = 0
}

object Gear {
    // meta bits: rarity 0-2, upgrade 3-6, affix 7-10, roll 11-18
    fun rarity(m: Int) = m and 7
    fun upgrade(m: Int) = (m shr 3) and 15
    fun affix(m: Int) = (m shr 7) and 15
    fun roll(m: Int) = (m shr 11) and 255
    fun pack(rarity: Int, upgrade: Int, affix: Int, roll: Int) = (rarity and 7) or ((upgrade and 15) shl 3) or ((affix and 15) shl 7) or ((roll and 255) shl 11)
    fun withUpgrade(m: Int, u: Int) = pack(rarity(m), u, affix(m), roll(m))
    fun withAffix(m: Int, a: Int) = pack(rarity(m), upgrade(m), a, roll(m))

    fun isGear(id: Int) = I.def(id).slot != Slot.NONE

    fun name(id: Int, m: Int): String {
        val d = I.def(id)
        if (!isGear(id)) return d.name
        val a = affix(m)
        val sb = StringBuilder()
        if (rarity(m) == 4) sb.append("Ancient ")
        if (Affix.prefix[a].isNotEmpty()) sb.append(Affix.prefix[a]).append(' ')
        sb.append(d.name)
        if (upgrade(m) > 0) sb.append(" +").append(upgrade(m))
        if (Affix.suffix[a].isNotEmpty()) sb.append(' ').append(Affix.suffix[a])
        return sb.toString()
    }

    fun color(id: Int, m: Int): Long = if (isGear(id)) Rarity.colors[rarity(m)] else 0xFFE8E2D4

    /** Adds this item's contribution to a stats total. */
    fun addStats(id: Int, m: Int, s: GearStats) {
        val d = I.def(id)
        if (d.slot == Slot.NONE && d.kind != Kind.WEAPON) return
        val q = Rarity.mult[rarity(m)] * (1f + upgrade(m) * 0.1f) * (0.92f + roll(m) / 255f * 0.16f)
        val strong = if (rarity(m) >= 3) 1.5f else 1f
        if (d.slot == Slot.WEAPON || d.kind == Kind.WEAPON) {
            s.damage = d.damage * q
            s.wclass = d.wclass
            s.interval = WClass.pace(id)
            s.reach = WClass.reach[d.wclass]
            s.crit += WClass.critBase[d.wclass]
            if (d.wclass == WClass.WAND) s.power += (d.power - 1f) * q
        }
        s.armor += d.armor * q
        s.block += d.block * (if (d.slot == Slot.SHIELD) (0.9f + 0.1f * q) else 0f)
        s.warmth += d.warmth
        s.move += d.move
        s.maxHp += d.hpBonus
        s.mana += d.manaBonus
        s.vsAnimal += d.vsAnimal; s.vsHollow += d.vsHollow
        if (d.slot != Slot.WEAPON && d.power > 1f) s.power += (d.power - 1f) * q
        when (affix(m)) {
            Affix.KEEN -> s.crit += 0.12f * strong
            Affix.EMBERS -> s.fire += 0.2f * strong
            Affix.FROST -> s.slow += 1.5f * strong
            Affix.VAMPIRIC -> s.lifesteal += 0.08f * strong
            Affix.SWIFT -> s.interval *= 1f - 0.15f * strong
            Affix.WARDING -> s.armor += 3f * strong
            Affix.SAGE -> s.power += 0.25f * strong
            Affix.HUNTER -> s.vsAnimal += 0.35f * strong
            Affix.BANE -> s.vsHollow += 0.4f * strong
            Affix.STURDY -> s.armor += if (d.slot == Slot.SHIELD) 2f else 0f
            Affix.VIGOR -> s.maxHp += 15f * strong
            Affix.FLEET -> s.move += 0.08f * strong
        }
    }

    fun durability(id: Int, m: Int): Int {
        val base = I.def(id).durability
        return if (affix(m) == Affix.STURDY) base * 2 else base
    }

    /** A fresh piece of gear with rolled rarity and trait. */
    fun roll(r: Random, rarityBoost: Int = 0, minRarity: Int = 0, id: Int = 0): Int {
        var rar = 0
        val x = r.nextFloat()
        rar = when { x < 0.48f -> 0; x < 0.78f -> 1; x < 0.93f -> 2; x < 0.985f -> 3; else -> 4 }
        rar = (rar + rarityBoost).coerceIn(minRarity, 4)
        val d = I.def(id)
        val pool = (1 until Affix.COUNT).filter { a ->
            if (d.slot == Slot.WEAPON) a !in Affix.armorOnly else if (d.slot == Slot.CHARM) true else a !in Affix.weaponOnly
        }
        val affix = if (rar >= 2 || (rar == 1 && r.nextFloat() < 0.4f)) pool.random(r) else 0
        return pack(rar, 0, affix, r.nextInt(256))
    }

    /** What reinforcing to the next level costs. */
    fun upgradeCost(id: Int, m: Int): List<Pair<Int, Int>> {
        val u = upgrade(m)
        val t = I.def(id).gtier
        val out = ArrayList<Pair<Int, Int>>()
        when (t) {
            0 -> out += B.COBBLE to (2 + u * 2)
            1 -> out += I.IRON to (1 + u)
            else -> out += I.AETHER to (1 + u / 2)
        }
        if (u >= 4) out += I.GLIMMER to (u - 3)
        if (u >= 8) out += I.ECHO to 1
        return out
    }

    val enchantCost = listOf(I.GLIMMER to 3, I.AETHER to 1)
    const val MAX_UPGRADE = 10

    fun repairCost(id: Int): List<Pair<Int, Int>> = when (I.def(id).gtier) {
        0 -> listOf(I.FIBER to 2, I.STICK to 1)
        1 -> listOf(I.IRON to 1)
        else -> listOf(I.AETHER to 1)
    }

    /** A new trait from the altar; common gear becomes fine. */
    fun enchant(r: Random, id: Int, m: Int): Int {
        val d = I.def(id)
        val pool = (1 until Affix.COUNT).filter { a -> a != affix(m) && (if (d.slot == Slot.WEAPON) a !in Affix.armorOnly else if (d.slot == Slot.CHARM) true else a !in Affix.weaponOnly) }
        return pack(maxOf(1, rarity(m)), upgrade(m), pool.random(r), roll(m))
    }

    /** Gear you make yourself: mostly plain, sometimes fine; a practised hand does better. */
    fun rollCrafted(r: Random, id: Int, survival: Int): Int {
        val x = r.nextFloat() - survival * 0.004f
        val rar = when { x < 0.06f -> 2; x < 0.3f -> 1; else -> 0 }
        val d = I.def(id)
        val pool = (1 until Affix.COUNT).filter { a -> if (d.slot == Slot.WEAPON) a !in Affix.armorOnly else if (d.slot == Slot.CHARM) true else a !in Affix.weaponOnly }
        val affix = if (rar >= 2 || (rar == 1 && r.nextFloat() < 0.4f)) pool.random(r) else 0
        return pack(rar, 0, affix, r.nextInt(256))
    }

    /** Lines describing a piece of gear, for the pack and character screens. */
    fun describe(id: Int, m: Int): List<String> {
        val d = I.def(id)
        val s = GearStats(); addStats(id, m, s)
        val out = ArrayList<String>()
        if (d.slot == Slot.WEAPON) {
            out += "${WClass.names[d.wclass]}  ·  ${Rarity.names[rarity(m)]}"
            out += "Damage %.0f  ·  %.1f hits/s".format(s.damage, 1f / s.interval) + if (d.wclass == WClass.BOW || d.wclass == WClass.WAND) "  ·  ranged" else "  ·  reach %.1f".format(s.reach)
            out += WClass.note[d.wclass]
        } else out += "${Slot.names[d.slot]}  ·  ${Rarity.names[rarity(m)]}"
        if (s.armor > 0f) out += "Armor %.1f".format(s.armor)
        if (s.block > 0f) out += "Block chance %.0f%%".format(s.block * 100)
        if (s.power > 0f) out += "Spell power +%.0f%%".format(s.power * 100)
        if (s.maxHp > 0f) out += "Life +%.0f".format(s.maxHp)
        if (s.mana > 0f) out += "Will +%.0f".format(s.mana)
        if (d.warmth > 0) out += "Warmth +${d.warmth}"
        if (s.move != 0f) out += "Speed %+.0f%%".format(s.move * 100)
        if (d.vsAnimal > 0f) out += "+%.0f%% against animals".format(d.vsAnimal * 100)
        if (d.vsHollow > 0f) out += "+%.0f%% against the unraveled".format(d.vsHollow * 100)
        if (affix(m) != 0) out += "✦ " + Affix.desc[affix(m)]
        return out
    }

    /** A single number for comparing gear at a glance. */
    fun score(id: Int, m: Int): Float {
        val s = GearStats(); addStats(id, m, s)
        return s.damage / s.interval * 0.5f + s.armor * 3f + s.block * 40f + s.power * 30f + s.maxHp * 0.3f + s.mana * 0.3f + s.move * 60f + s.crit * 50f + s.fire * 20f + s.lifesteal * 60f + s.vsAnimal * 10f + s.vsHollow * 10f + I.def(id).warmth
    }

    /** What breaking an item down gives back. */
    fun salvage(id: Int, m: Int): List<Pair<Int, Int>> {
        val t = I.def(id).gtier
        val n = 1 + rarity(m) + upgrade(m) / 3
        return when (t) {
            0 -> listOf(I.STICK to n, B.COBBLE to n)
            1 -> listOf(I.IRON to n)
            else -> listOf(I.AETHER to n)
        } + (if (rarity(m) >= 2) listOf(I.GLIMMER to rarity(m)) else emptyList())
    }

    // ---- loot
    private val tier0 = listOf(I.FLINT_KNIFE, I.BONE_CLUB, I.STONE_SWORD, I.SPEAR, I.BOW, I.HIDE_CAP, I.HIDE_BOOTS, I.BUCKLER, I.HIDE_ARMOR, I.BONE_CHARM, I.HUNTER_TOTEM, I.FUR_HOOD, I.EMBER_ROD)
    private val tier1 = listOf(I.IRON_DAGGER, I.IRON_SWORD, I.IRON_MACE, I.IRON_BATTLEAXE, I.IRON_SPEAR, I.HORNBOW, I.IRON_HELM, I.IRON_GREAVES, I.IRON_SHIELD, I.IRON_ARMOR, I.FLEET_BOOTS, I.GLIMMER_RING, I.ASH_WAND, I.FUR_COAT)
    private val tier2 = listOf(I.AETHER_DAGGER, I.AETHER_BLADE, I.STARFALL_MAUL, I.AETHER_CLEAVER, I.AETHER_GLAIVE, I.AETHER_BOW, I.AETHER_CIRCLET, I.AETHER_ROBE, I.AETHER_AEGIS, I.ECHO_PENDANT, I.AETHER_STAFF)

    /** A random piece of gear for a given danger tier (0 near home, higher far away). */
    fun loot(r: Random, tier: Int, rarityBoost: Int = 0, minRarity: Int = 0): Pair<Int, Int> {
        val x = r.nextFloat()
        val pool = when {
            tier <= 0 -> if (x < 0.85f) tier0 else tier1
            tier == 1 -> if (x < 0.45f) tier0 else if (x < 0.95f) tier1 else tier2
            tier == 2 -> if (x < 0.15f) tier0 else if (x < 0.8f) tier1 else tier2
            else -> if (x < 0.5f) tier1 else tier2
        }
        val id = pool.random(r)
        return id to roll(r, rarityBoost + (if (tier >= 3) 1 else 0), minRarity, id)
    }
}

/** Skills grow as you use them. */
enum class Skill(val title: String, val desc: String, val perks: List<Pair<Int, String>>) {
    BLADES("Blades", "Daggers, swords and spears. +3% damage and +0.5% critical chance per level.",
        listOf(5 to "Keen Eye: +5% critical chance", 10 to "Flurry: blades strike 10% faster", 20 to "Bleeding Edge: critical hits set foes bleeding", 30 to "Duelist: critical hits deal more damage")),
    HEAVY("Heavy Arms", "Axes and maces. +3% damage per level.",
        listOf(5 to "Brute: +10% heavy damage", 10 to "Shatter: heavy hits ignore Warden armor", 20 to "Cleave: heavy hits strike foes beside your target", 30 to "Juggernaut: take 10% less damage")),
    ARCHERY("Archery", "Bows. +3% arrow damage per level.",
        listOf(5 to "Steady Hand: arrows fly flatter and faster", 10 to "Quickdraw: shoot 20% faster", 20 to "Twin Shot: a 25% chance to loose a second arrow", 30 to "Deadeye: +20% critical chance with bows")),
    SORCERY("Sorcery", "Spells and wands. +2.5% spell power and 1% cheaper spells per level.",
        listOf(5 to "Focus: +10 maximum will", 10 to "Channel: will returns 30% faster", 20 to "Overflow: spells cost 15% less", 30 to "Archmage: spell cooldowns are halved")),
    GUARD("Guard", "Armor and shields. +0.8% damage reduction and +0.5% block per level.",
        listOf(5 to "Tough: +15 maximum life", 10 to "Bulwark: +10% block chance", 20 to "Second Wind: once in a while, a deadly blow leaves you standing", 30 to "Unbroken: take 10% less damage")),
    SURVIVAL("Survival", "Gathering, hunting, cooking and fishing. +2% work speed per level; hunger and thirst fall slower.",
        listOf(5 to "Forager: plants give extra", 10 to "Tracker: animals are slower to flee", 20 to "Hardy: hunger and thirst fall 20% slower", 30 to "Wild Heart: the cold can never take your last warmth"));

    companion object {
        fun level(xp: Int): Int { var l = 1; while (l < 50 && xp >= need(l + 1)) l++; return l }
        fun need(l: Int): Int = 8 * (l - 1) * (l - 1) + 14 * (l - 1)
    }
}
