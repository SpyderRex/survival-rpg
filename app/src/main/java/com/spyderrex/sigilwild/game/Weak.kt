package com.spyderrex.sigilwild.game

import kotlin.math.max

/** What hurts what. Shown in the Bestiary once you've beaten a creature. */
object Weak {
    const val FIRE = 1; const val ICE = 2; const val HEAVY = 3; const val STORM = 4; const val LIFE = 5; const val LIGHT = 6; const val SHADOW = 7; const val THREAD = 8
    private val names = listOf("", "fire", "frost", "axes, maces and stone", "lightning", "poison", "light", "shadow", "thread")
    private fun weak(t: MobType) = when (t) {
        MobType.HOLLOW, MobType.CRAWLER, MobType.FROSTWOLF, MobType.SHAMBLER, MobType.THORN_MOTHER, MobType.BROODMOTHER, MobType.SHADE -> FIRE
        MobType.CINDER_HOUND, MobType.HOLLOW_KING, MobType.CUTTER, MobType.BEAR, MobType.NEWT, MobType.DRAKE, MobType.ASHWYRM, MobType.THUNDERHORN -> ICE
        MobType.BONEGUARD, MobType.BONE_MATRIARCH, MobType.WARDEN, MobType.CRAB, MobType.TURTLE, MobType.RUST_KNIGHT, MobType.COLOSSUS, MobType.WALKER, MobType.DRONE -> HEAVY
        else -> 0
    }
    private fun strong(t: MobType) = when (t) {
        MobType.CINDER_HOUND, MobType.NEWT, MobType.DRAKE, MobType.ASHWYRM -> FIRE
        MobType.FROSTWOLF, MobType.BONEGUARD, MobType.BONE_MATRIARCH -> ICE
        MobType.SHAMBLER -> HEAVY
        else -> 0
    }
    /** What magic finds in it, besides. */
    private fun soft(t: MobType) = when (t) {
        MobType.HOLLOW, MobType.CRAWLER, MobType.SHADE, MobType.HOLLOW_KING, MobType.BONEGUARD, MobType.BONE_MATRIARCH -> LIGHT
        MobType.RUST_KNIGHT, MobType.DRONE, MobType.TROOPER, MobType.WALKER, MobType.DRAKE, MobType.ASHWYRM, MobType.SEAHUNTER, MobType.DEEPKING, MobType.SEALIFE -> STORM
        MobType.BEAR, MobType.BOAR, MobType.GRAVEMAW, MobType.COLOSSUS, MobType.SOLDIER, MobType.CUTTER, MobType.THUNDERHORN, MobType.STALKER -> LIFE
        MobType.TITAN, MobType.FROSTWOLF, MobType.CINDER_HOUND, MobType.BROODMOTHER, MobType.SHAMBLER -> SHADOW
        MobType.WARDEN, MobType.HEXER, MobType.THORN_MOTHER -> THREAD
        else -> 0
    }
    private fun tough(t: MobType) = when (t) {
        MobType.HOLLOW, MobType.BONEGUARD, MobType.BONE_MATRIARCH, MobType.DRONE, MobType.WALKER, MobType.RUST_KNIGHT, MobType.WARDEN -> LIFE
        MobType.SHADE, MobType.HOLLOW_KING, MobType.HEXER -> SHADOW
        MobType.THUNDERHORN, MobType.COLOSSUS -> STORM
        else -> 0
    }
    fun mul(t: MobType, elem: Int): Float = if (elem != 0 && soft(t) == elem) 1.5f else if (elem != 0 && tough(t) == elem) 0.6f else if (weak(t) == elem) (if (elem == FIRE && t == MobType.HOLLOW) 1.8f else 1.5f) else if (strong(t) == elem) 0.6f else 1f
    fun note(t: MobType): String {
        val w = weak(t); val s = strong(t)
        val w2 = soft(t); val s2 = tough(t)
        return listOfNotNull(if (w != 0 && w2 != 0) "Weak to ${names[w]}, and to ${names[w2]}" else if (w != 0 || w2 != 0) "Weak to ${names[max(w, w2)]}" else null, if (s != 0 && s2 != 0) "resists ${names[s]} and ${names[s2]}" else if (s != 0 || s2 != 0) "resists ${names[max(s, s2)]}" else null).joinToString("; ").ifEmpty { "No special weakness" }
    }
    val lore = mapOf(
        MobType.HOLLOW to "A dropped thought wearing a body. Burns away in sunlight.", MobType.CRAWLER to "Low, quick, and never alone for long.", MobType.WARDEN to "Carved to guard Sanctums and never told to stop.",
        MobType.FROSTWOLF to "Hunts the white places by night.", MobType.CINDER_HOUND to "Its breath lights the ash behind it.", MobType.CUTTER to "Red hoods, sharp shears. They cut threads for silver.",
        MobType.BONEGUARD to "Still keeping watch over a door that fell centuries ago.", MobType.HOLLOW_KING to "It remembers being someone. That is what makes it dangerous.", MobType.BONE_MATRIARCH to "Every bone in the halls answers to her.",
        MobType.THORN_MOTHER to "A garden that learned to hate the gardener.", MobType.BEAR to "Leave her alone and she'll leave you alone.", MobType.BOAR to "Fights back, and tastes good.", MobType.FOX to "Hunts hares and duskfowl. Hates getting its feet wet.", MobType.CAT to "Goes where it likes, and never through water.", MobType.OTTER to "Always has a favorite stone.", MobType.SHAMBLER to "Slow, patient, mostly mushroom.",
        MobType.RUST_KNIGHT to "Its shield is always toward you. Be somewhere else.", MobType.GRAVEMAW to "It charges in a straight line. Stand in front of something solid, and then don't.", MobType.HEXER to "Won't stand still, and won't stand close.", MobType.SHADE to "What's left when the light goes. It drinks will.", MobType.DRAKE to "Has to land sometimes. So do you.",
        MobType.SOLDIER to "Somebody's son, in somebody's colors.", MobType.THUNDERHORN to "Runs through everything but rock.", MobType.BROODMOTHER to "She leaps where you're standing. Don't be.", MobType.ASHWYRM to "It tires. When it lands, everyone at once.", MobType.COLOSSUS to "Hurt it enough and it kneels.",
        MobType.DRONE to "Made by the hundred, and it shows.", MobType.TROOPER to "Red visor, long rifle, no conversation.", MobType.WALKER to "The Shear's answer to walls.")
}
