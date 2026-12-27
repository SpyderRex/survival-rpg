package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Sanctum
import kotlin.random.Random

/** One step of the main questline. progress() returns how far along it is, out of target. */
class QuestDef(
    val title: String,
    val text: String,
    val goal: String,
    val target: Int,
    val progress: (Game) -> Int,
    val reward: List<Pair<Int, Int>> = emptyList(),
    val xp: Int = 4,
    val pointer: ((Game) -> FloatArray?)? = null,
)

/** A daily Hearth task, measured from the moment it was given. */
class Task(val title: String, val key: String, val target: Int, val start: Int, val xp: Int, val rewardId: Int, val rewardN: Int) {
    var done = false
}

object Quests {
    private fun homeShaft(g: Game): FloatArray? = Sanctum.of(g.seed, 0, 0)?.let { floatArrayOf(it.shaftX0 + 2.5f, it.shaftZ0 + 2.5f) }

    private fun nearestUnsolved(g: Game): FloatArray? {
        val rx = Sanctum.regionOf(g.player.x.toInt()); val rz = Sanctum.regionOf(g.player.z.toInt())
        var best: FloatArray? = null; var bd = Float.MAX_VALUE
        for (dz in -3..3) for (dx in -3..3) {
            val s = Sanctum.of(g.seed, rx + dx, rz + dz) ?: continue
            if (g.solved.contains(com.spyderrex.sigilwild.engine.Chunk.key(s.rx, s.rz))) continue
            val x = s.shaftX0 + 2.5f; val z = s.shaftZ0 + 2.5f
            val d = (x - g.player.x) * (x - g.player.x) + (z - g.player.z) * (z - g.player.z)
            if (d < bd) { bd = d; best = floatArrayOf(x, z) }
        }
        return best
    }

    private fun nearestCache(g: Game): FloatArray? =
        com.spyderrex.sigilwild.engine.Caches.near(g.world.gen, g.player.x, g.player.z, 2) { it.key in g.cachesKnown && !g.opened.contains(Game.pack(it.x, it.y, it.z)) }?.let { floatArrayOf(it.x + 0.5f, it.z + 0.5f) }

    val main: List<QuestDef> = listOf(
        QuestDef("The First Thread", "You have nothing but your hands. Trees give wood, and wood gives everything else.", "Gather logs: aim at a trunk and hold Strike", 4,
            { it.stat("gather_${B.LOG}") + it.stat("gather_${B.PALE_LOG}") }, listOf(I.DUSKBERRY to 3), 3),
        QuestDef("Hands of a Maker", "Open Craft. A log makes four planks; four planks make a Workbench. Place it with Use and stand near it to craft more.", "Craft a Workbench", 1,
            { minOf(1, it.stat("craft_${B.BENCH}") + it.stat("place_${B.BENCH}") + it.marks.values.count { b -> b == B.BENCH }) }, listOf(I.STICK to 4), 3),
        QuestDef("A Better Grip", "Stone cannot be broken by hand. Make a pick.", "Craft a Wooden Pick", 1,
            { g -> minOf(1, intArrayOf(I.WOOD_PICK, I.STONE_PICK, I.IRON_PICK).sumOf { g.stat("craft_$it") + g.inv.count(it) }) }, listOf(I.BANDAGE to 2), 3),
        QuestDef("Bones of the Earth", "Stone lies under the soil and in every cliff. Mine it with your pick.", "Gather cobblestone", 8,
            { it.stat("gather_${B.COBBLE}") }, listOf(B.TORCH to 4), 3),
        QuestDef("Stone and Edge", "At your Workbench, make a stone pick and a stone axe. Axes fell trees fast; stone picks break iron ore.", "Craft a Stone Pick and a Stone Axe", 2,
            { minOf(1, it.stat("craft_${I.STONE_PICK}") + it.stat("craft_${I.IRON_PICK}")) + minOf(1, it.stat("craft_${I.STONE_AXE}") + it.stat("craft_${I.IRON_AXE}")) }, listOf(I.BOW to 1, I.ARROW to 10), 5),
        QuestDef("A Fire Against the Dark", "Fire keeps you warm, cooks your food, and the Hollows hate its light. Sticks and cobblestone make a campfire.", "Build and place a Campfire", 1,
            { minOf(1, it.stat("place_${B.CAMPFIRE}") + it.marks.values.count { b -> b == B.CAMPFIRE }) }, listOf(I.RAW_MEAT to 1), 4),
        QuestDef("A Place to Call Home", "Choose a good spot: near water, near trees, with room to build. Craft a Hearthstone (cobblestone, logs, fiber) and place it. Nothing unraveled will come within thirty paces of a Hearth, and you will wake there.", "Kindle a Hearth", 1,
            { it.stat("hearth") }, listOf(I.HEARTH_TOKEN to 2, B.TORCH to 6), 6),
        QuestDef("The Hunt", "Hares, fowl, elk, boar and stranger things roam the wild. A bow from your last task helps: hold Strike with it in hand to shoot.", "Hunt an animal", 1,
            { it.stat("kill_animal") }, listOf(I.FIBER to 6), 4),
        QuestDef("Cooked, Not Raw", "Raw meat sickens. Stand by your campfire, open Craft, and cook.", "Cook food at a fire", 1,
            { it.stat("cook") }, listOf(I.FEATHER to 4, I.FLINT to 2), 4),
        QuestDef("Somewhere to Sleep", "A bedroll of fiber and planks. Where it lies, you wake if you fall, and you can sleep through the night.", "Craft and place a Bedroll", 1,
            { it.stat("place_${B.BED}") }, listOf(B.THATCH to 8), 4),
        QuestDef("Walls and a Roof", "Build a shelter: planks, logs, cobblestone, thatch or bricks. Make a Door at your Workbench.", "Place building blocks", 24,
            { it.stat("build") }, listOf(B.CHEST to 1, B.DOOR to 1), 6),
        QuestDef("Water Carrier", "Hide from a hunt and fiber make a waterskin. Hold it, aim at water and tap Fill.", "Fill a Waterskin", 1,
            { it.stat("fill_skin") }, listOf(I.HEAL_DRAUGHT to 1), 4),
        QuestDef("The Mossy Pillars", "Near where you woke stands a ring of mossy pillars. A spiral stair goes down into the dark. Bring torches.", "Enter the Sanctum below the pillars", 1,
            { it.stat("enter_sanctum") }, listOf(I.GLIMMER to 2), 5, ::homeShaft),
        QuestDef("Words in Stone", "At the labyrinth's heart, a tablet tells how the seal can be broken.", "Read the tablet in the heart chamber", 1,
            { it.tablets.size }, listOf(I.MANA_TONIC to 1), 4, ::homeShaft),
        QuestDef("The First Sigil", "Solve the chamber's puzzle. The seal will unweave, and the altar will give you a Sigil.", "Claim a Sigil from the altar", 1,
            { it.ranks.count { r -> r > 0 } }, listOf(I.GLIMMER to 3), 8, ::homeShaft),
        QuestDef("Speak the Weave", "Choose your spell in the Spellbook, then tap the spell button. Spells cost will.", "Cast a spell", 1,
            { it.stat("cast") }, listOf(I.AETHER to 1), 4),
        QuestDef("Iron Will", "Iron ore (orange flecks in stone) needs a stone pick. Smelt it with coal at a Furnace, made from eight cobblestone.", "Smelt an Iron Ingot", 1,
            { it.stat("craft_${I.IRON}") }, listOf(I.IRON to 3), 6),
        QuestDef("Tempered", "Iron tools break aether veins and last far longer.", "Craft an iron pick or iron sword", 1,
            { minOf(1, it.stat("craft_${I.IRON_PICK}") + it.stat("craft_${I.IRON_SWORD}")) }, listOf(I.STEW to 2), 6),
        QuestDef("Kindred", "You are not the only one who woke alone. Others are camped out in the wild, and you can see the smoke of their fires from a long way off. Ask at your Hearth where people have been seen, go there, and talk to one (tap them, or aim at them and tap Talk) and ask them to live at your Hearth. They will build a hut, work, and fight beside you.", "Bring a survivor home", 1,
            { it.stat("recruit") }, listOf(I.STEW to 2), 8),
        QuestDef("Raise a Roof", "Open Build and choose a plan: a cabin is a good start. Aim at the ground near your Hearth; when the outline turns green, tap Build here. Your people will raise it.", "Finish a building", 1,
            { it.stat("buildings") }, listOf(B.PLANKS to 16, B.GLASS to 4), 8),
        QuestDef("Arms and Armor", "Open Hero to see what you wear. Craft or find a weapon, a shield and a helm, and tap them in your Pack to equip them. Creatures and caches carry better.", "Equip gear in three slots", 3,
            { g -> g.equip.count { it != 0 } }, listOf(I.HIDE_BOOTS to 1), 6),
        QuestDef("Three Nights", "The nights are long. Survive them.", "Live to see the fourth day", 4,
            { it.day.coerceAtMost(4) }, listOf(I.HEAL_DRAUGHT to 2), 6),
        QuestDef("Buried Things", "Old travelers hid their hoards: abandoned camps, broken watchtowers, and waycairns of stacked stone with something buried beneath. Far Sight reveals the nearest.", "Open hidden caches", 2,
            { it.stat("cache") }, listOf(I.CHART to 1), 8, ::nearestCache),
        QuestDef("The Smith's Art", "At a Workbench, open Hero, choose a piece of gear and Reinforce it. Every level makes it stronger, and repairs it.", "Reinforce a piece of gear", 1,
            { it.stat("reinforce") }, listOf(I.IRON to 4), 6),
        QuestDef("Deeper Halls", "Every region may hide a Sanctum. Far Sight, or a Wayfinder's Chart, points the way.", "Solve Sanctums", 3,
            { it.solved.size }, listOf(I.AETHER to 3), 12, ::nearestUnsolved),
        QuestDef("The Strange Wood", "Somewhere the trees grow pale and the leaves turn violet. Wisps gather there at night.", "Walk in the Weirdwood", 1,
            { if (it.biomesSeen.contains(Biome.WEIRDWOOD)) 1 else 0 }, listOf(I.GLIMMER to 4), 6),
        QuestDef("Hunter's Respect", "Learn the wild by its creatures.", "Hunt different kinds of animal", 5,
            { g -> MobType.entries.count { t -> t.animal && g.stat("kill_${t.name}") > 0 } }, listOf(I.FUR_COAT to 1), 8),
        QuestDef("Five Sigils", "Half the Loom remembers you now.", "Know five Sigils", 5,
            { it.ranks.count { r -> r > 0 } }, listOf(I.AETHER to 5), 12, ::nearestUnsolved),
        QuestDef("A Conductor", "Paleheart wood and aether, focused into a wand. Spells grow stronger and cheaper.", "Craft a Paleheart Wand or Aether Staff", 1,
            { minOf(1, it.stat("craft_${I.ASH_WAND}") + it.stat("craft_${I.AETHER_STAFF}")) }, listOf(I.ECHO to 1), 8),
        QuestDef("A Hamlet", "A home becomes a hamlet when two people live there and there's a proper cabin or house. Then new folk start to arrive on their own when there's room.", "Grow your home into a Hamlet", 2,
            { if (it.stat("town_level") >= 1) 2 else Settlement.wants(it, 1).count { w -> w.ok }.coerceAtMost(1) }, listOf(I.HEARTH_TOKEN to 2), 10),
        QuestDef("A Village", "Five people, three homes, a farm and a well. Check Build, then Settlement, to see what's still needed.", "Grow your home into a Village", 4,
            { if (it.stat("town_level") >= 2) 4 else Settlement.wants(it, 2).count { w -> w.ok }.coerceAtMost(3) }, listOf(I.AETHER to 2, B.LANTERN to 4), 14),
        QuestDef("A Name Worth Fearing", "Some of the unraveled remember who they were, and hate it. Champions glow with violet fire, hit hard and carry fine things. They walk from the second night on.", "Slay a champion", 1,
            { it.stat("champion") }, listOf(I.HEAL_DRAUGHT to 3), 14),
        QuestDef("All Nine", "Gather every Sigil the Weavers made, and decide what kind of thread you are.", "Know the Weavers' own nine Sigils", 9,
            { it.ranks.take(9).count { r -> r > 0 } }, listOf(I.GLIMMER to 10), 20, ::nearestUnsolved),
        QuestDef("No Bottom", "Under every Deepgate is the same place, and it has no bottom. Raise a Deepgate from the Build menu, or find one behind a Catacomb's guardian. Every floor is new each time.", "Reach floor 5 of the Deep", 5,
            { it.stat("deep_best") }, listOf(I.AETHER to 4, I.HEAL_DRAUGHT to 2), 16),
        QuestDef("Wings", "Your people have been sewing something enormous. Raise a Skydock once your home is a village, and take the airship up.", "Fly your airship", 1,
            { it.stat("fly") }, listOf(I.GLIMMER to 8), 16),
        QuestDef("Deeper Still", "The guardians below remember every name but yours. Teach them.", "Reach floor 15 of the Deep", 15,
            { it.stat("deep_best") }, listOf(I.ECHO to 4, I.AETHER to 8), 30),
        QuestDef("Not Alone Out There", "It's a very large sky to look at by yourself. Ask somebody to come with you, and board your ship. Whoever's with you comes along.", "Land on another world with somebody at your side", 1,
            { minOf(1, it.stat("crew_world")) }, listOf(I.STAR_JAM to 4, I.STARFUEL to 4), 24),
        QuestDef("A Light on Another World", "There are people in your towns who look up at night, and don't look down again for a while. They'd go, if somebody showed them how.", "Found a colony or a trading post on another world", 1,
            { minOf(1, it.stat("colonies")) }, listOf(I.CIRCUIT to 2, I.STAR_METAL to 6), 30),
        QuestDef("More Than One Sky", "One lamp out there is a long way from the next one. Three lamps are a road.", "Have people of yours on three other worlds", 3,
            { it.colonies.list.count { c -> c.due == 0 } }, listOf(I.WORLD_HEART to 1, I.AETHER to 12), 40),
        QuestDef("Hers, Not Yours", "One of these days a city of yours is going to build something in its Star Harbor, and go very quiet when you walk past.", "Have a city build a ship of its own: it needs a Landing Pad and a Star Harbor", 1,
            { minOf(1, it.stat("skyships")) }, listOf(I.STARFUEL to 10, I.CIRCUIT to 3), 36),
        QuestDef("The Long Haul", "There's a crate on another world with your handwriting on it, and somebody opening it, and saying 'Oh, good.'", "Have five supply runs flown between your worlds", 5,
            { it.stat("supply_runs") }, listOf(I.STAR_METAL to 10, I.HONEYCAKE to 4), 40),
    )

    const val FINALE = "The Loom goes on weaving, and so do you. The land is endless; so are its Sanctums, and every one deepens your Sigils. Build, wander, and remember."

    private val huntable = listOf(MobType.RABBIT, MobType.DUSKFOWL, MobType.MOSSBACK, MobType.BOAR, MobType.ELK, MobType.FOX, MobType.SKINK, MobType.TOAD)

    fun dailyTasks(g: Game, r: Random): List<Task> {
        val out = ArrayList<Task>()
        // only what can be done where you are: no hares on the moon, no Hollows where nothing hunts
        val can = if (g.worlds.away) listOf(4, 5, 6, 9, 10) else (0 until 9) + (if (g.towns.count > 1) listOf(11) else emptyList())
        val kinds = can.filter { it != 3 && it != 10 || Difficulty.hostileCap[g.difficulty] > 0 }.shuffled(r).take(3)
        for (k in kinds) {
            val (title, key, target) = when (k) {
                0 -> { val t = huntable.random(r); val n = 2 + r.nextInt(3); Triple("Hunt $n ${t.title}${if (n > 1) "s" else ""}", "kill_${t.name}", n) }
                1 -> { val (id, n) = listOf(B.LOG to 16, B.COBBLE to 24, I.FIBER to 12, I.DUSKBERRY to 8, I.COAL to 8, B.IRON_ORE to 6, B.MOONBLOOM to 3, I.FLINT to 4, B.SAND to 16).random(r); Triple("Gather $n ${I.name(id)}", "gather_$id", n) }
                2 -> { val n = 2 + r.nextInt(3); Triple("Catch $n fish", "fish", n) }
                3 -> { val n = 3 + r.nextInt(4); Triple("Slay $n Hollows", "kill_${MobType.HOLLOW.name}", n) }
                4 -> { val n = 20 + r.nextInt(3) * 10; Triple("Place $n building blocks", "build", n) }
                5 -> { val n = 4 + r.nextInt(5); Triple("Light $n torches", "place_${B.TORCH}", n) }
                7 -> Triple("Open a hidden cache", "cache", 1)
                9 -> { val n = 2 + r.nextInt(2); Triple("Hunt $n grazing creatures", "kill_${MobType.GRAZER.name}", n) }
                10 -> { val n = 2 + r.nextInt(3); Triple("Slay $n stalkers", "kill_${MobType.STALKER.name}", n) }
                11 -> Triple("Look in on another of your towns", "town_visit", 1)
                8 -> { val n = 3 + r.nextInt(3); Triple("Break $n old urns", "urn", n) }
                else -> { val n = 2 + r.nextInt(3); Triple("Cook $n meals", "cook", n) }
            }
            val reward = listOf(I.HEAL_DRAUGHT to 1, I.GLIMMER to 2, I.IRON to 3, I.ARROW to 12, I.STEW to 1, I.AETHER to 1, B.TORCH to 8, I.MANA_TONIC to 1, I.COAL to 6).random(r)
            out += Task(title, key, target, g.stat(key), 5 + r.nextInt(6), reward.first, reward.second)
        }
        return out
    }
}
