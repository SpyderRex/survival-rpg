package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

/**
 * "What do I do next?" Works out one concrete step toward the current camp task: what to gather and where,
 * what to craft and at which station, what to hold and where to place it, which blueprint to build.
 * Every step has a button that does the fiddly part for you: points the way, opens the right menu,
 * or puts the right thing in your hand.
 */
object Guide {
    const val NONE = 0; const val GO = 1; const val CRAFT = 2; const val HOLD = 3; const val BUILD = 4; const val MENU_HERO = 5; const val ASK = 6
    class Step(val text: String, val button: String?, val kind: Int, val x: Float = 0f, val z: Float = 0f, val item: Int = 0, val station: Int = -1, val plan: Plan? = null, val name: String = "")

    sealed class Goal {
        class Place(val id: Int) : Goal()
        class Have(val id: Int, val n: Int) : Goal()
        class Build(val plan: Plan) : Goal()
        object Hearth : Goal()
        object Till : Goal()
        object Plant : Goal()
        object Harvest : Goal()
        object Tame : Goal()
        class Text(val text: String) : Goal()
        /** Your town grown to a level: whatever is still missing for it. */
        class Settle(val level: Int) : Goal()
        /** Another town of yours, somewhere else. */
        object Found : Goal()
        /** A free town to go and see. */
        object Neighbor : Goal()
        /** A Caravan Yard in each of two towns: one is enough for any one of them. */
        object Road : Goal()
        /** So many towns grown to a level: the next one along, and what it lacks. */
        class Raise(val level: Int) : Goal()
        /** Anything that has to look around before it can say. */
        class Ask(val say: (Game) -> Step) : Goal()
    }

    /** What to do next for a goal. */
    fun step(g: Game, goal: Goal): Step = when (goal) {
        is Goal.Place -> place(g, goal.id)
        is Goal.Have -> have(g, goal.id, goal.n, 0) ?: Step("You have enough ${I.name(goal.id)}.", null, NONE)
        is Goal.Hearth -> if (g.hasHome) Step("Your Hearth burns.", null, NONE) else place(g, B.HEARTH, "A Hearth makes this place home: your people gather there and your stockpile lives there. Hold the Hearthstone, aim at flat ground where you want your town, and tap Place.")
        is Goal.Build -> build(g, goal.plan)
        is Goal.Till -> if (g.inv.count(I.HOE) == 0) have(g, I.HOE, 1, 0)!! else Step("Hold the Hoe, aim at grass or dirt and tap Till. Make a few rows.", "Hold the Hoe", HOLD, item = I.HOE)
        is Goal.Plant -> {
            val seed = if (g.inv.count(I.SEEDS) > 0) I.SEEDS else if (g.inv.count(I.EMBERROOT) > 0) I.EMBERROOT else 0
            if (seed == 0) have(g, I.SEEDS, 2, 0)!! else Step("Hold the ${I.name(seed)}, aim at your farmland and tap Plant.", "Hold ${I.name(seed)}", HOLD, item = seed)
        }
        is Goal.Harvest -> {
            val ripe = find(g, intArrayOf(B.CROPS, B.ROOTS), 48)
            if (ripe != null) Step("Ripe crops are waiting. Strike them to harvest; wheat gives seeds back.", "Show me", GO, ripe.first, ripe.second, name = "ripe crops")
            else Step("Your crops are still growing (about half a day; faster with rain or water close by). Plant more while you wait.", null, NONE)
        }
        is Goal.Tame -> {
            val m = g.mobs.filter { !it.tame && !it.dead && (it.type == MobType.CAT || it.type == MobType.DOG || it.type == MobType.OTTER) }.minByOrNull { g.dist2(it.x, it.z, g.player.x, g.player.z) }
            val food = if (m?.type == MobType.DOG) "meat" else "fish"
            if (m != null && !g.wild.has(m.type)) Step("A ${m.type.title.lowercase()} is nearby. Bring some $food and it will come to you.", "Show me", GO, m.x, m.z, name = m.type.title)
            else if (m != null && m.distTo(g.player) > 12f) Step("A ${m.type.title.lowercase()} is nearby. Go toward it gently; rushing at it scares it off.", "Show me", GO, m.x, m.z, name = m.type.title)
            else if (m != null && !m.bait) Step("Hold your $food in your hand, so the ${m.type.title.lowercase()} can see it.", "Hold it", HOLD, item = (0 until g.inv.size).firstOrNull { g.inv.counts[it] > 0 && g.inv.ids[it] in g.wild.food(m.type) }?.let { g.inv.ids[it] } ?: 0)
            else if (m != null) Step(if (m.distTo(g.player) < 4.2f) "It's close enough: tap Feed. Two or three meals and it's yours." else "Stand still and wait. It will come to you, a few steps at a time.", null, NONE)
            else Step("Wild cats and stray hounds roam meadows and forests, and otters play by the rivers. Carry fish (cats, otters) or meat (hounds) and look around.", null, NONE)
        }
        is Goal.Text -> Step(goal.text, null, NONE)
        is Goal.Settle -> settle(g, goal.level)
        is Goal.Found -> found(g)
        is Goal.Neighbor -> neighbor(g)
        is Goal.Road -> road(g)
        is Goal.Raise -> raise(g, goal.level)
        is Goal.Ask -> goal.say(g)
    }

    /** What a town still lacks, said plainly: people, or a building, and what to do about it. */
    private fun settle(g: Game, level: Int): Step {
        if (!g.hasHome) return step(g, Goal.Hearth)
        val w = Settlement.missing(g, level) ?: return Step("${g.townName()} has everything it needs.", null, NONE)
        if (w.plan != null) return build(g, w.plan)
        val lvl = Settlement.level(g); val beds = g.housing(); val say = "${g.townName()} has ${w.have} of the ${w.need} people it needs."
        if (beds < w.need) {
            val p = if (lvl >= 4 && g.canAfford(Plan.SKYTOWER.cost)) Plan.SKYTOWER else if (lvl >= 3) Plan.TALLHOUSE else if (lvl >= 1) Plan.HOUSE else Plan.CABIN; val s = build(g, p)
            return Step("$say There are beds for $beds, so build more homes. " + s.text, s.button, s.kind, s.x, s.z, s.item, s.station, s.plan, s.name)
        }
        if (!g.worlds.away) g.camps.known().firstOrNull()?.let { c -> return Step("$say There are people camped ${g.camps.far(c)}. Talk to any of them, and ask them to come and live here.${if (lvl >= 1) " Or wait: a few come by themselves, at dawn." else ""}", "Show me", GO, c.cx, c.cz, name = if (c.state == 1) "Smoke" else c.title) }
        if (!g.worlds.away) return Step("$say Other people are camped out in the wild. Ask where they've been seen, find their fire, and bring them home.${if (lvl >= 1) " Or wait: a few come by themselves, at dawn." else ""}", "Ask around", ASK)
        if (lvl < 1) return Step("$say Talk to survivors you meet in the wild, and ask them to live at your Hearth.", null, NONE)
        val away = g.towns.others.isEmpty() && g.buildings.none { it.plan == Plan.TAVERN && it.done }
        return Step("$say There's room for ${beds - w.have} more, and nothing left to build for this. New people come at dawn" + (if (away) "; a tavern brings them faster" else "") + ". Sleep in a bed to pass the night, or invite survivors you meet.", null, NONE)
    }
    private fun found(g: Game): Step {
        val near = g.towns.tooNear(floor(g.player.x).toInt(), floor(g.player.z).toInt())
        val how = if (near != null) "Carry the Hearthstone at least ${near.second} paces farther from ${near.first}, find a place you like, and set it down there." else "This is far enough from your other towns. Find a level spot near water and trees, and set the Hearthstone down."
        if (g.inv.count(B.HEARTH) > 0) return Step(how, if (near == null) "Hold it" else null, if (near == null) HOLD else NONE, item = B.HEARTH)
        val s = have(g, B.HEARTH, 1, 0) ?: return Step("You have a Hearthstone in store at home. Take it with you.", null, NONE)
        return Step("For another town you need another Hearthstone. " + s.text, s.button, s.kind, s.x, s.z, s.item, s.station, s.plan, s.name)
    }
    private fun neighbor(g: Game): Step {
        val f = g.towns.heard().firstOrNull() ?: return Step("There are free towns out in the world, each with a trouble of its own. Explore, or fly over the land. Travelers bring word of them to your Hearth, too.", null, NONE)
        val t = f.town; val what = if (f.state >= 5) "${t.name} would join you. Go and talk to anyone there." else if (f.state == 4) (if (f.trouble == Towns.BEASTS) "Find the thing that hunts near ${t.name}, and end it." else "Bring ${I.many(f.n, f.item)} to ${t.name}.") else "Go to ${t.name} and ask what's wrong."
        return Step(what, "Show me", GO, t.cx, t.cz, name = t.name)
    }

    /** The same plan in two different towns. Never asks for a second one where one already stands. */
    fun pair(g: Game, p: Plan, has: (Town?) -> Boolean, fit: (Town?) -> Boolean = { true }): Step {
        val w = g.towns; if (!g.hasHome) return step(g, Goal.Hearth)
        if (w.others.isEmpty()) return if (!has(null) && fit(null)) build(g, p) else found(g).let { s -> Step("${g.townName()} has its ${p.title}. It needs another town to go to. " + s.text, s.button, s.kind, s.x, s.z, s.item, s.station, s.plan, s.name) }
        if (!has(null) && fit(null) && g.atCamp()) return build(g, p).let { s -> Step("${g.townName()} has no ${p.title} yet. " + s.text, s.button, s.kind, s.x, s.z, s.item, s.station, s.plan, s.name) }
        val t = w.others.filter { !has(it) && fit(it) }.minByOrNull { g.dist2(it.cx, it.cz, g.player.x, g.player.z) }
        if (t != null) return Step((if (has(null)) "${g.townName()} has its ${p.title}, and one is all it needs. " else "") + "Now ${t.name} needs one: go there and build it. (Your Build menu is always for the town you're in.)", "Show me", GO, t.cx, t.cz, name = t.name)
        if (!has(null) && fit(null)) return Step("Go back to ${g.townName()} and build its ${p.title}.", "Show me", GO, g.homeX + 0.5f, g.homeZ + 0.5f, name = g.townName())
        val s = (w.others.filter { !has(it) }.maxByOrNull { it.level * 1000 + it.pop }); val lv = Settlement.levels[p.minLevel]
        return if (s != null) Step("${s.name} has to be ${w.article(lv)} before it can have a ${p.title}. It ${s.next}.", "Show me", GO, s.cx, s.cz, name = s.name) else if (!has(null)) step(g, Goal.Settle(p.minLevel)) else Step("Every town has one.", null, NONE)
    }
    private fun road(g: Game) = if (g.towns.yards() >= 2) Step("Both yards stand. The wagons are rolling.", null, NONE) else pair(g, Plan.CARAVAN, { t -> t?.yard ?: g.towns.yard() })
    private fun raise(g: Game, level: Int): Step {
        val w = g.towns; if (!g.hasHome) return step(g, Goal.Hearth)
        val here = Settlement.level(g); val t = w.others.filter { it.level < level }.maxByOrNull { it.level * 1000 + it.pop }
        if (here < level && (g.atCamp() || t == null || here * 1000 + g.pop() >= t.level * 1000 + t.pop)) return settle(g, level)
        if (t == null) return found(g)
        return Step("${t.name} is the furthest along: ${w.article(Settlement.levels[t.level])} of ${t.pop}. To become ${w.article(Settlement.levels[min(Settlement.MAX, t.level + 1)])}, it ${t.next.ifEmpty { "needs only time" }}.", "Show me", GO, t.cx, t.cz, name = t.name)
    }

    private fun place(g: Game, id: Int, how: String? = null): Step {
        if (g.inv.count(id) > 0) return Step(how ?: "Hold the ${I.name(id)}, aim at the ground where you want it and tap Place.", "Hold it", HOLD, item = id)
        return have(g, id, 1, 0) ?: Step("Hold the ${I.name(id)} and place it.", "Hold it", HOLD, item = id)
    }

    private fun build(g: Game, p: Plan): Step {
        if (p.needsHearth && !g.hasHome) return step(g, Goal.Hearth)
        if (g.buildings.any { it.plan == p && !it.done }) return Step("Your ${p.title} is going up. Stay close; it builds itself from your stockpile.", null, NONE)
        for ((id, n) in p.cost) { val st = have(g, id, n, 0, useStock = true); if (st != null) return Step("For ${g.towns.article(p.title)}: " + st.text.replaceFirstChar { it.lowercase() }, st.button, st.kind, st.x, st.z, st.item, st.station, st.plan, st.name) }
        return Step("You have everything for ${g.towns.article(p.title)}. Open Build, choose it, aim at flat ground and tap Build.", "Open Build", BUILD, plan = p)
    }

    /** null when you already have n; otherwise the next step toward having them. */
    fun have(g: Game, id: Int, n: Int, depth: Int, useStock: Boolean = false): Step? {
        val got = if (useStock) g.have(id) else g.craftHave(id)
        if (got >= n) return null
        val need = n - got
        // raw things are gathered, never crafted; sticks come from fallen branches when any lie near
        if (id in RAW || g.works.makes(id) > 0 || !g.atCamp() && g.works.here && g.works.yard.count(id) >= need) return gather(g, id, need)
        if (id == B.MOONBLOOM && find(g, intArrayOf(B.MOONBLOOM), 40) != null) return gather(g, id, need)
        if (id == I.STICK && find(g, intArrayOf(B.FALLEN_BRANCH), 24) != null) return gather(g, id, need)
        // can it be made?
        val r = Recipes.all.filter { it.out == id && it.needSigil < 0 }.minByOrNull { if (it.station == Recipes.HAND) 0 else 1 }
        if (r != null && depth < 4) {
            val times = (need + r.count - 1) / r.count
            for ((iid, k) in r.inputs) { val s = have(g, iid, k * times, depth + 1); if (s != null) return s }
            val near = g.stationsNear()
            if (r.station !in near) {
                val sb = stationBlock(r.station)
                if (sb != 0) {
                    // one that's near enough to walk to; otherwise it's quicker to have one here
                    g.nearestStation(r.station, sb)?.let { (who, at) -> if (at[2] < 160f || r.station == Recipes.FORGE || depth >= 3) return Step("${I.name(id)} is made at ${g.towns.article(Recipes.stationNames[r.station])}. The nearest is $who, ${at[2].toInt()} paces away.", "Show me", GO, at[0], at[1], name = who) }
                    return Step("${I.name(id)} is made at a ${Recipes.stationNames[r.station]}, and you need one nearby. ", null, NONE).let { place(g, sb).let { p -> Step("First, a ${Recipes.stationNames[r.station]}: " + p.text.replaceFirstChar { c -> c.lowercase() }, p.button, p.kind, p.x, p.z, p.item, p.station, p.plan, p.name) } }
                }
            }
            return Step("Craft ${if (times * r.count > 1) I.many(times * r.count, id) else "a ${I.name(id)}"}${if (r.station != Recipes.HAND) " at the ${Recipes.stationNames[r.station]}" else ""}: " + r.inputs.joinToString(", ") { (iid, k) -> I.many(k * times, iid) } + ".", "Open Craft", CRAFT, item = id, station = r.station)
        }
        // something to gather
        return gather(g, id, need)
    }

    private val RAW = setOf(B.COBBLE, B.LOG, B.PALE_LOG, I.FIBER, I.FLINT, B.SAND, B.CLAY, B.GRAVEL, B.DIRT, I.COAL, B.IRON_ORE, I.HIDE, I.RAW_MEAT, I.FUR, I.WOOL, I.FEATHER, I.BONE, I.RAW_FISH, I.DUSKBERRY, I.GLIMMER, I.AETHER)

    private fun stationBlock(st: Int) = when (st) { Recipes.BENCH -> B.BENCH; Recipes.FURNACE -> B.FURNACE; Recipes.FIRE -> B.CAMPFIRE; Recipes.SMELTER -> B.SMELTER; Recipes.TANNING -> B.TANNING_RACK; Recipes.DRYING -> B.DRYING_RACK; Recipes.LOOM -> B.LOOM; Recipes.FORGE -> B.AETHER_FORGE; else -> 0 }

    private class Source(val blocks: IntArray, val mobs: List<MobType>, val text: String)
    private fun sourceOf(g: Game, id: Int): Source = when (id) {
        B.COBBLE -> if (g.hasPick()) Source(intArrayOf(B.LOOSE_STONES, B.STONE), emptyList(), "Pick up loose stones lying on the ground, or mine gray stone with your pick")
                    else Source(intArrayOf(B.LOOSE_STONES), emptyList(), "Loose stones lie on the ground everywhere: walk up and strike them by hand. (A pickaxe lets you mine solid stone.)")
        B.LOG, B.PALE_LOG -> Source(intArrayOf(B.LOG, B.PALE_LOG), emptyList(), "Chop a tree trunk: hold strike on it. An axe is faster")
        I.STICK -> Source(intArrayOf(B.FALLEN_BRANCH), emptyList(), "Fallen branches lie under the trees: strike them for sticks. (Or craft sticks from planks.)")
        I.FIBER -> Source(intArrayOf(B.TALL_GRASS, B.REED), emptyList(), "Strike tall grass or reeds for fiber")
        I.FLINT -> Source(intArrayOf(B.LOOSE_STONES, B.GRAVEL), emptyList(), "Flint turns up in loose stones and gravel")
        B.SAND -> Source(intArrayOf(B.SAND), emptyList(), "Dig sand on beaches, riverbeds and deserts")
        B.CLAY -> Source(intArrayOf(B.CLAY), emptyList(), "Clay lies in riverbeds and marshes")
        B.GRAVEL -> Source(intArrayOf(B.GRAVEL), emptyList(), "Gravel lies in riverbeds and on hills")
        B.DIRT -> Source(intArrayOf(B.DIRT, B.GRASS), emptyList(), "Dig any grass or dirt")
        I.COAL -> Source(intArrayOf(B.COAL_ORE), emptyList(), "Coal shows as black-flecked stone in cliffs and caves. Mine it with a pick")
        B.IRON_ORE -> Source(intArrayOf(B.IRON_ORE), emptyList(), "Iron ore is rusty-flecked stone, deeper down. You need a stone pick")
        I.DUSKBERRY -> Source(intArrayOf(B.BERRY_BUSH), emptyList(), "Pick duskberries from bushes in the grass")
        I.WHEAT -> Source(intArrayOf(B.CROPS), emptyList(), "Harvest ripe duskwheat")
        I.HIDE, I.RAW_MEAT -> Source(intArrayOf(), listOf(MobType.BOAR, MobType.ELK, MobType.RABBIT, MobType.RAM), "Hunt animals for hide and meat")
        I.FUR -> Source(intArrayOf(), listOf(MobType.FOX, MobType.BEAR), "Foxes and bears give fur")
        I.WOOL -> Source(intArrayOf(), listOf(MobType.RAM), "Rams in the Blossom Vale and meadows give wool")
        I.FEATHER -> Source(intArrayOf(), listOf(MobType.DUSKFOWL, MobType.HERON), "Birds give feathers")
        I.BONE -> Source(intArrayOf(), listOf(MobType.HOLLOW), "Hollows drop bones (at night, or in Catacombs)")
        I.RAW_FISH -> Source(intArrayOf(), listOf(MobType.FISH), "Fish swim in rivers and ponds: use a rod, or strike them from the bank")
        I.GLIMMER, I.AETHER -> Source(intArrayOf(B.AETHER_ORE), emptyList(), "Found in Sanctums, Catacombs and caches, and as glowing ore deep down. Markets sell it too")
        I.TUSK -> Source(intArrayOf(), listOf(MobType.BOAR), "Boars have them, and don't give them up easily")
        I.EMBER_GLAND -> Source(intArrayOf(), listOf(MobType.NEWT, MobType.CINDER_HOUND), "Ember Newts and Cinder Hounds carry these. Look in the Ashlands")
        I.EGG -> Source(intArrayOf(), listOf(MobType.DUSKFOWL), "Duskfowl leave eggs. Keep a few in a Pasture and there are fresh ones most mornings")
        B.MUSHROOM -> Source(intArrayOf(B.MUSHROOM), emptyList(), "Glowcaps grow in dark, damp places: marshes, the Weirdwood and caves")
        B.STONE -> Source(intArrayOf(B.STONE), emptyList(), "Plain gray stone, mined with a pick")
        B.FLOWER_RED -> Source(intArrayOf(B.FLOWER_RED), emptyList(), "Emberleaf is the red flower in the meadows")
        B.MOONBLOOM -> Source(intArrayOf(B.MOONBLOOM), emptyList(), "Moonbloom glows softly in the grass at night")
        I.EMBERROOT -> Source(intArrayOf(B.ROOTS), emptyList(), "Grow emberroot on farmland, or find it in old gardens and caches")
        I.POD_FRUIT -> Source(intArrayOf(B.PODS), emptyList(), "Starfruit grows on nearly every other world")
        I.STRANGE_MEAT -> Source(intArrayOf(), listOf(MobType.GRAZER, MobType.GLIDER), "The grazing creatures of other worlds")
        B.STAR_ORE -> Source(intArrayOf(B.STAR_ORE), emptyList(), "Star ore glitters in the rock of other worlds, and in asteroids. Mine it with an iron pick or better")
        I.STARGLASS -> Source(intArrayOf(B.CRYSTAL), emptyList(), "Crystal Shards are chipped from Living Crystal on moons and strange worlds. The Selenai sell them")
        I.WORLD_HEART -> Source(intArrayOf(), emptyList(), "A world gives you a thread of its heart when you've done what it needs. Land on one, and follow what the top of the screen says")
        I.CRUDE -> Source(intArrayOf(), emptyList(), "Oil lies under the ground in a few places, and shows as a black pool. Your people drill for it once your home is a town. See the Works page in your Journal")
        I.GAS -> Source(intArrayOf(), emptyList(), "Natural gas burns with a small blue flame where it leaks out of the ground. Your people drill for it once your home is a city. See the Works page in your Journal")
        I.FUEL, I.PLASTIC -> Source(intArrayOf(), emptyList(), "A Refinery makes it out of crude oil. Build one in a city, and your people will see to the rest")
        I.CIRCUIT -> Source(intArrayOf(), emptyList(), "A Factory makes Thinking Plates out of plastic, brass and glimmer. Build one in a city")
        I.GOLD -> Source(intArrayOf(), emptyList(), "Gold comes out of riverbeds. Your people dredge for it once your home is a town")
        I.ECHO -> Source(intArrayOf(), emptyList(), "Echoes come from champions, guardians of Catacombs, and Sanctums. The Lumen sell them")
        I.SILVER -> Source(intArrayOf(), emptyList(), "Sell goods at a market for silver; markets also pay a little every day into your stockpile")
        else -> Source(intArrayOf(), emptyList(), "Find ${I.name(id)}: ${I.def(id).desc}")
    }

    private fun gather(g: Game, id: Int, need: Int): Step {
        val src = sourceOf(g, id)
        // no sense in swinging a pick at what somebody's already digging up by the wagonload
        val day = g.works.makes(id); val had = if (g.works.here) g.works.yard.count(id) else 0; if (day > 0 || had >= need && !g.atCamp()) { val t = g.towns.main()
            if (had > 0 && !g.atCamp() && t != null) return Step("There are ${I.many(had, id)} in the Yard already" + (if (day > 0) ", and your people bring in $day more a day" else "") + ". Go to any of your towns to use them.", "Show me", GO, t.cx, t.cz, name = t.name)
            return Step("You need ${I.many(need, id)} more. Your people bring in $day a day, so you can leave it to them" + (if (day * 3 >= need) ", and it won't be long." else ". Or: ${src.text.replaceFirstChar { it.lowercase() }.trimEnd('.')}."), null, NONE) }
        val label = "Gather ${I.many(need, id)}. ${src.text.trimEnd('.')}" + (if (src.text.endsWith(")")) "" else ".")
        if (src.blocks.isNotEmpty()) find(g, src.blocks, 40)?.let { return Step(label, "Show me", GO, it.first, it.second, name = I.name(id)) }
        if (src.mobs.isNotEmpty()) g.mobs.filter { !it.dead && !it.tame && it.type in src.mobs }.minByOrNull { g.dist2(it.x, it.z, g.player.x, g.player.z) }?.let { return Step(label, "Show me", GO, it.x, it.z, name = it.type.title) }
        return Step(label + (if (src.blocks.isNotEmpty() || src.mobs.isNotEmpty()) " None close by: explore a little." else ""), null, NONE)
    }

    /** One search for a kind of block: what it last found, and how far a fresh look has got. */
    private class Seek(val ids: IntArray, val r: Int) { var hit: Pair<Float, Float>? = null; var at = 0L; var x = 0; var z = 0; var world = 0; var ring = -1; var nx = 0; var nz = 0; var ny = 0 }
    private val seeks = java.util.concurrent.ConcurrentHashMap<String, Seek>()
    private const val STEP = 700

    private fun scan(g: Game, s: Seek, columns: Int): Boolean {
        var left = columns
        while (s.ring <= s.r) {
            val ring = s.ring
            for (dz in -ring..ring) {
                val step = if (kotlin.math.abs(dz) == ring || ring == 0) 1 else ring * 2
                for (dx in -ring..ring step step) {
                    val x = s.nx + dx; val z = s.nz + dz; left--
                    if (!g.world.ready(x, z)) continue
                    val top = g.world.surfaceY(x, z)
                    for (y in maxOf(1, minOf(s.ny, top) - 10)..minOf(maxOf(s.ny, top) + 6, 94)) if (g.world.get(x, y, z) in s.ids) { s.hit = (x + 0.5f) to (z + 0.5f); return true }
                }
            }
            s.ring++
            if (left <= 0) return false
        }
        s.hit = null; return true
    }

    /** The nearest of these blocks. The first look is taken at once; after that it's looked for again little by little as you walk, so your steps never wait for it. */
    fun find(g: Game, ids: IntArray, r: Int): Pair<Float, Float>? {
        val key = ids.joinToString(",") + "/" + r
        val s = seeks.getOrPut(key) { Seek(ids, r) }
        synchronized(s) {
            val now = System.currentTimeMillis(); val px = floor(g.player.x).toInt(); val pz = floor(g.player.z).toInt()
            val here = System.identityHashCode(g.world); val far = s.world != here || maxOf(kotlin.math.abs(px - s.x), kotlin.math.abs(pz - s.z)) > 28
            // still there? (you may have just picked it up)
            val gone = s.hit?.let { h -> val x = floor(h.first).toInt(); val z = floor(h.second).toInt(); val top = g.world.surfaceY(x, z); (top - 12..top + 6).none { y -> g.world.get(x, y, z) in ids } && (g.player.y.toInt() - 10..g.player.y.toInt() + 6).none { y -> g.world.get(x, y, z) in ids } } ?: false
            if (far) { s.ring = -1; s.hit = null; s.at = 0L; s.world = here }
            if (gone) s.hit = null
            if (s.ring < 0 && (s.at == 0L || gone || now - s.at > 4000 || maxOf(kotlin.math.abs(px - s.x), kotlin.math.abs(pz - s.z)) >= 8)) { s.x = px; s.z = pz; s.nx = px; s.nz = pz; s.ny = floor(g.player.y).toInt(); s.ring = 0 }
            if (s.ring >= 0) { if (scan(g, s, if (far) 2600 else if (gone) STEP * 4 else STEP)) { s.ring = -1; s.at = now } }
            return s.hit
        }
    }
}
