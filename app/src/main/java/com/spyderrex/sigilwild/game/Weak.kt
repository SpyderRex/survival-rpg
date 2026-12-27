package com.spyderrex.sigilwild.game

import kotlin.math.max

/** What hurts what. Shown in the Bestiary once you've beaten a creature. */
object Weak {
    const val FIRE = 1; const val ICE = 2; const val HEAVY = 3; const val STORM = 4; const val LIFE = 5; const val LIGHT = 6; const val SHADOW = 7; const val THREAD = 8
    private val names = listOf("", "fire", "frost", "axes, maces and stone", "lightning", "poison", "light", "shadow", "thread")
    private fun weak(t: MobType) = when (t) {
        MobType.HOLLOW, MobType.CRAWLER, MobType.FROSTWOLF, MobType.SHAMBLER, MobType.THORN_MOTHER, MobType.BROODMOTHER, MobType.SHADE, MobType.SKITTERLING, MobType.BRIARBACK, MobType.TROLL, MobType.RIMEWRAITH, MobType.WINTER, MobType.GALLOWROOT, MobType.GRAVECALLER, MobType.LOOMKEEPER, MobType.BLOATCAP -> FIRE
        MobType.CINDER_HOUND, MobType.HOLLOW_KING, MobType.CUTTER, MobType.BEAR, MobType.NEWT, MobType.DRAKE, MobType.ASHWYRM, MobType.THUNDERHORN, MobType.DROWNED, MobType.FIREBRAND, MobType.CHANDLER, MobType.CANDLE, MobType.GALESHRIEK, MobType.GAZER, MobType.IMP -> ICE
        MobType.BONEGUARD, MobType.BONE_MATRIARCH, MobType.WARDEN, MobType.CRAB, MobType.TURTLE, MobType.RUST_KNIGHT, MobType.COLOSSUS, MobType.WALKER, MobType.DRONE, MobType.MIMIC, MobType.DUNE_RIPPER, MobType.SANDMAW, MobType.TOLLER, MobType.HUNTSMAN, MobType.SEVER, MobType.SNIP -> HEAVY
        else -> 0
    }
    private fun strong(t: MobType) = when (t) {
        MobType.CINDER_HOUND, MobType.NEWT, MobType.DRAKE, MobType.ASHWYRM, MobType.FIREBRAND, MobType.CHANDLER, MobType.CANDLE -> FIRE
        MobType.FROSTWOLF, MobType.BONEGUARD, MobType.BONE_MATRIARCH, MobType.RIMEWRAITH, MobType.WINTER, MobType.HUNTSMAN -> ICE
        MobType.SHAMBLER -> HEAVY
        else -> 0
    }
    /** What magic finds in it, besides. */
    private fun soft(t: MobType) = when (t) {
        MobType.HOLLOW, MobType.CRAWLER, MobType.SHADE, MobType.HOLLOW_KING, MobType.BONEGUARD, MobType.BONE_MATRIARCH, MobType.GRAVECALLER, MobType.GAZER, MobType.HUNTSMAN, MobType.UNRAVELED, MobType.CANDLE -> LIGHT
        MobType.RUST_KNIGHT, MobType.DRONE, MobType.TROOPER, MobType.WALKER, MobType.DRAKE, MobType.ASHWYRM, MobType.SEAHUNTER, MobType.DEEPKING, MobType.SEALIFE, MobType.DROWNED, MobType.GALESHRIEK, MobType.TOLLER, MobType.SKITTERLING, MobType.WINTER -> STORM
        MobType.BEAR, MobType.BOAR, MobType.GRAVEMAW, MobType.COLOSSUS, MobType.SOLDIER, MobType.CUTTER, MobType.THUNDERHORN, MobType.STALKER, MobType.TROLL, MobType.BRUTE, MobType.FIREBRAND, MobType.DUNE_RIPPER, MobType.SANDMAW, MobType.SNIP, MobType.SEVER -> LIFE
        MobType.TITAN, MobType.FROSTWOLF, MobType.CINDER_HOUND, MobType.BROODMOTHER, MobType.SHAMBLER, MobType.RIMEWRAITH, MobType.CHANDLER, MobType.GALLOWROOT, MobType.BRIARBACK, MobType.IMP -> SHADOW
        MobType.WARDEN, MobType.HEXER, MobType.THORN_MOTHER, MobType.LOOMKEEPER, MobType.MIMIC -> THREAD
        else -> 0
    }
    private fun tough(t: MobType) = when (t) {
        MobType.HOLLOW, MobType.BONEGUARD, MobType.BONE_MATRIARCH, MobType.DRONE, MobType.WALKER, MobType.RUST_KNIGHT, MobType.WARDEN, MobType.MIMIC, MobType.TOLLER, MobType.CANDLE, MobType.DROWNED, MobType.GALLOWROOT -> LIFE
        MobType.SHADE, MobType.HOLLOW_KING, MobType.HEXER, MobType.GRAVECALLER, MobType.GAZER, MobType.UNRAVELED -> SHADOW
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
        MobType.DRONE to "Made by the hundred, and it shows.", MobType.TROOPER to "Red visor, long rifle, no conversation.", MobType.WALKER to "The Shear's answer to walls.",
        MobType.SKITTERLING to "There's never one. They wait behind it, and then they jump.", MobType.BLOATCAP to "It only wants to get close enough. Burst it while it's standing with its friends.", MobType.DROWNED to "Lies where the water's shallow, and takes hold of boots.",
        MobType.DUNE_RIPPER to "Can't be touched under the sand. Doesn't stay there.", MobType.RIMEWRAITH to "Keeps its distance and lets the cold do the work. Marks the ground before it freezes.", MobType.GALESHRIEK to "Circles, screams, dives. If it misses, it's on the ground for a moment.",
        MobType.BRIARBACK to "Looks just like a bush until it doesn't. Heals itself unless it's burning.", MobType.TROLL to "Slow, enormous, and a rock by morning. Fire stops it mending.", MobType.GRAVECALLER to "Leave it alone and nothing stays dead. Hit it while it's chanting.",
        MobType.BRUTE to "Swings once, very hard, and then has to get the hammer out of the ground.", MobType.FIREBRAND to "Throws what it's carrying. Doesn't care who's standing there.", MobType.MIMIC to "Too many teeth for a chest.",
        MobType.IMP to "Won't fight you. Won't wait for you either. Its sack is full.", MobType.GAZER to "Don't look at it. Don't look at it.", MobType.CANDLE to "It burns downward, as if something were drinking it.",
        MobType.CHANDLER to "While the black candles burn, he can't be hurt. So put them out.", MobType.TOLLER to "Each stroke rolls out across the floor in a ring. Jump.", MobType.LOOMKEEPER to "She pulls the threads tight. Stand between them, and wait for her to tangle.",
        MobType.SNIP to "Half of something sharp. Don't leave it alone with its grief.", MobType.SEVER to "The other half. The heavier one.", MobType.UNRAVELED to "You, as somebody else might have knitted you.", MobType.HUNTSMAN to "He rides on red nights, in straight lines.",
        MobType.SANDMAW to "You only ever see the end of it that eats.", MobType.GALLOWROOT to "An oak with a grudge. Heals as it stands, unless it's alight.", MobType.WINTER to "She isn't cruel. She's only cold.")
}
