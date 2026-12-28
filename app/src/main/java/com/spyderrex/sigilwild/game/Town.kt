package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import kotlin.math.max
import kotlin.math.min

/**
 * Buildings you can raise, from a lean-to tent to a town hall. Each plan draws itself into
 * local coordinates: x across (0 until w), z deep (0 until d, the front is z = d-1),
 * y up from the ground (y = -1 is the floor layer, set into the ground).
 */
enum class Plan(
    val title: String, val desc: String, val w: Int, val d: Int, val h: Int,
    val cost: List<Pair<Int, Int>>, val minLevel: Int, val housing: Int = 0, val needsHearth: Boolean = true,
) {
    TENT("Lean-to Tent", "The smallest shelter: thatch over a bedroll. Can be pitched anywhere, even far from home.", 3, 3, 3,
        listOf(I.FIBER to 10, I.STICK to 6), 0, 0, false),
    CABIN("Cabin", "A snug plank cabin with a door, windows, a bed and a chest. Houses two people.", 5, 5, 5,
        listOf(B.PLANKS to 24, B.LOG to 6, B.THATCH to 12), 0, 2),
    FARM("Farm Plot", "Fenced fields of duskwheat around a water channel. Brings grain to the stockpile each day; more with a forager or cook.", 7, 7, 2,
        listOf(I.STICK to 12, I.DUSKBERRY to 2, I.FIBER to 4), 0),
    WELL("Well", "Clean water. At home you never go thirsty near a well, and it fills waterskins.", 3, 3, 4,
        listOf(B.COBBLE to 10, B.PLANKS to 6), 0),
    LAMP("Lamp Post", "Light for the paths at night.", 1, 1, 4,
        listOf(I.STICK to 4, B.TORCH to 2, I.IRON to 1), 0),
    WALL("Wall Section", "Seven blocks of stone wall with battlements.", 7, 1, 4,
        listOf(B.COBBLE to 24), 0),
    HOUSE("Timber House", "A proper house with a tiled roof. Houses three.", 7, 5, 6,
        listOf(B.PLANKS to 30, B.TIMBER to 16, B.ROOF_TILES to 24, B.GLASS to 4), 1, 3),
    WORKSHOP("Workshop", "A forge, a workbench and a smith's tools. Counts as a Workbench and a Furnace for the whole town, and in a village or bigger as a Smelter, Loom, Tanning Rack and Drying Rack too. Your smiths and masons make more here.", 7, 5, 5,
        listOf(B.COBBLE to 24, B.PLANKS to 16, I.IRON to 4), 1),
    STOREHOUSE("Storehouse", "Shelves and chests: the Hearth stockpile holds 18 more stacks.", 5, 5, 5,
        listOf(B.PLANKS to 30, B.LOG to 8), 1),
    WATCHTOWER("Watchtower", "A stone tower with a lookout. Pushes the safe ground around your home 12 paces further.", 3, 3, 9,
        listOf(B.COBBLE to 30, B.PLANKS to 10, B.LADDER to 6), 1),
    TAVERN("Tavern", "Food, drink and talk. Travelers hear of it: new people arrive more often, and the cook makes more.", 7, 7, 6,
        listOf(B.PLANKS to 40, B.LOG to 10, B.ROOF_TILES to 24, B.GLASS to 4), 2),
    SHRINE("Shrine", "An altar of the Weavers. You can enchant here, and your mystics bless more strongly.", 5, 5, 5,
        listOf(B.POLISHED_STONE to 20, I.GLIMMER to 6, I.AETHER to 2), 2),
    MARKET("Market", "Stalls under awnings. A peddler keeps a stall here and trades every day.", 7, 7, 4,
        listOf(B.PLANKS to 20, B.LOG to 8, B.THATCH to 20), 2),
    TOWNHALL("Town Hall", "The seat of a true town. Doubles new arrivals, and is needed for a city.", 9, 7, 7,
        listOf(B.STONE_BRICK to 40, B.POLISHED_STONE to 20, B.ROOF_TILES to 30, B.GLASS to 6), 3),
    PATH("Road", "Seven paces of gravel road, three wide, with a lamp at one end. Join them up to link your buildings.", 3, 7, 4,
        listOf(B.GRAVEL to 14, I.STICK to 3), 0),
    PALISADE("Palisade", "A wall of sharpened logs, cheap and quick.", 5, 1, 3,
        listOf(B.LOG to 10), 0),
    SKYLAMP("Aether Streetlamp", "A brass post crowned with a lamp of living aether. Bright as day, and the Hollows hate it.", 1, 1, 5,
        listOf(I.BRASS_INGOT to 2, B.AETHER_LAMP to 1), 4),
    ACADEMY("Academy", "Scholars of thread and aether. Everyone in town learns faster: you gain more experience, and your mystics study the Weave.", 9, 7, 8,
        listOf(B.STONE_BRICK to 50, B.BOOKSHELF to 8, B.SKYGLASS to 12, B.ROOF_TILES to 30), 4),
    CLOCKTOWER("Clocktower", "A tower of brass and stone with an aether clock. Markets and traders come on time: the market earns twice as much.", 5, 5, 14,
        listOf(B.STONE_BRICK to 60, B.BRASS to 12, B.CLOCK to 4, B.AETHER_LAMP to 2), 4),
    FORGEHALL("Aether Forge Hall", "A hall around an Aether Forge: brass, skyglass, aether lamps and stormbrands are made here.", 7, 7, 6,
        listOf(B.STONE_BRICK to 40, B.BRASS to 8, B.SKYGLASS to 8, I.STEEL to 4, I.AETHER to 2), 3),
    SPIRE("Aether Spire", "A needle of skyglass and brass that drinks the sky. The heart of an Aether City: the whole town glows, and nothing hostile walks within its light.", 5, 5, 22,
        listOf(B.STONE_BRICK to 80, B.BRASS to 30, B.SKYGLASS to 40, B.AETHER_LAMP to 6, I.AETHER to 8), 5),
    SKYDOCK("Skydock", "A tower with a mooring at the top, and the airship that ties up to it. Fly anywhere, over anything. Your people sew the envelope themselves.", 5, 5, 12,
        listOf(B.PLANKS to 60, B.LOG to 16, I.CLOTH to 8, I.IRON to 8, I.AETHER to 3), 2),
    DEEPGATE("Deepgate", "A gate onto the Deep, the dungeon that has no bottom: a new floor every time, gifts between them, and a guardian every fifth. Leave whenever you like.", 5, 3, 5,
        listOf(B.COBBLE to 24, I.GLIMMER to 4), 0),
    OBSERVATORY("Observatory", "A tower with a glass eye. Look up from here to see the worlds around your sun, the stars beyond them, and the galaxies beyond those.", 5, 5, 12,
        listOf(B.STONE_BRICK to 40, B.PLANKS to 20, B.GLASS to 8, I.IRON to 4), 1),
    STARHARBOR("Star Harbor", "A cradle as long as a street. Here your people build a ship that can cross between the stars, and make it better every time you come home.", 9, 9, 9,
        listOf(B.STONE_BRICK to 60, I.STEEL to 10, B.PLANKS to 60, I.IRON to 12, B.LANTERN to 4), 2),
    PASTURE("Pasture", "A fenced yard with a trough, hay and a roof against the rain. Lead animals here with wheat or seeds in your hand; if you have people, they'll find some of their own. Rams give wool, duskfowl give eggs, and your people gather both.", 9, 9, 4,
        listOf(I.STICK to 20, B.LOG to 6, B.THATCH to 8), 0),
    PAD("Landing Pad", "Fifteen paces of level stone ringed with lamps, kept clear of everything. Your ship always comes down here, and nothing can be built on it.", 15, 15, 4,
        listOf(B.COBBLE to 50, B.TORCH to 8), 0),
    CARAVAN("Caravan Yard", "A yard for wagons. Two of your towns with a yard each share their stockpiles, trade brings silver every dawn, and you can ride between them.", 9, 7, 5,
        listOf(B.PLANKS to 24, B.LOG to 8, I.FIBER to 8), 0),
    TALLHOUSE("Tall House", "Three floors under one roof, for a town that's running out of ground. Houses eight.", 7, 7, 15,
        listOf(B.STONE_BRICK to 40, B.PLANKS to 50, B.TIMBER to 24, B.ROOF_TILES to 30, B.GLASS to 8), 3, 8),
    WAYGATE("Waygate", "A ring of light that folds the world. Any two of your towns with a Waygate are one step apart. A town raises its own once it's a village, but you can build it sooner than they get round to it.", 7, 5, 8,
        listOf(B.STONE_BRICK to 30, I.GLIMMER to 6, I.AETHER to 2), 2),
    SKYPORT("Skyport", "A deck for skimmers, the quick little flyers your people build for themselves once a town is big enough to be late for things. The first one is yours.", 7, 7, 5,
        listOf(B.STONE_BRICK to 30, I.IRON to 6, I.AETHER to 2, B.LANTERN to 2), 3),
    UNDERTRAIN("Undertrain Station", "Stairs down to a train that runs beneath everything. Two of your towns with one each share their stockpiles, and you can ride between them. Once one of your towns is a town, any village of yours can have a station.", 5, 7, 5,
        listOf(B.STONE_BRICK to 50, I.IRON to 12, I.COAL to 10, B.LANTERN to 4), 3),
    MAGLEV("Maglev Station", "A platform in the air, for trains that never touch the ground. A line of light strings itself across the hills to the nearest of your towns that has one too. They share their stockpiles, and the view is worth the trip. Once one of your towns is a city, any village of yours can have a station.", 7, 7, 12,
        listOf(B.STONE_BRICK to 60, I.STEEL to 8, I.AETHER to 4, B.LANTERN to 4), 4),
    ARMORY("Armory", "A strong house with racks for a hundred and fifty weapons and pieces of armor, and a yard to practice in. Stash all sends your spare gear here. Train your people as soldiers: they arm themselves from the racks, drill every day, keep the town, and a squad of them can march with you.", 9, 7, 6,
        listOf(B.STONE_BRICK to 30, B.PLANKS to 16, I.IRON to 4), 1),
    SHOP("Shop", "A shopfront with a counter and a room above. Somebody in town opens a business in it: a bakery, a tailor, a toyshop, a jeweler, whatever isn't there yet. It earns silver every day, and the town keeps a share. Build as many as you like. Sleeps one.", 5, 6, 7,
        listOf(B.PLANKS to 24, B.STONE_BRICK to 10, B.GLASS to 4, B.ROOF_TILES to 12), 1, 1),
    SCHOOL("School", "A long room with a bell on top. The more mornings a town has had of it, the more its shops earn. Children of yours come here, and you can teach a lesson yourself.", 9, 7, 8,
        listOf(B.PLANKS to 40, B.STONE_BRICK to 20, B.BOOKSHELF to 4, B.GLASS to 6, B.ROOF_TILES to 24), 2),
    PARK("Garden Square", "Paths, blossom trees, benches and a pool in the middle. It doesn't do anything, and everyone goes there. A good place to take somebody.", 11, 11, 7,
        listOf(B.COBBLE to 24, B.PLANKS to 8, B.FLOWER_RED to 6, B.LANTERN to 4), 2),
    HOMESTEAD("Family House", "Your own house: two floors, a big kitchen, beds under the eaves, and a small garden with a fence. It's where you'll live with the one you marry, and where children grow up. Sleeps two.", 9, 9, 9,
        listOf(B.PLANKS to 50, B.TIMBER to 20, B.ROOF_TILES to 30, B.GLASS to 8, B.STONE_BRICK to 16), 1, 2),
    SKYTOWER("Skytower", "Six floors of glass and brass with a light on top, for a city with its eye on the clouds. Houses sixteen.", 7, 7, 27,
        listOf(B.STONE_BRICK to 80, B.BRASS to 12, B.SKYGLASS to 40, I.STEEL to 8, B.AETHER_LAMP to 2), 4, 16),
    PLAZA("Plaza", "A paved square with a fountain that somebody has taught to glow. Every quarter of a city grows up around one.", 9, 9, 4,
        listOf(B.COBBLE to 30, B.STONE_BRICK to 8, B.LANTERN to 4), 3),
    RIDDLEHALL("Hall of Riddles", "A round room under a glass dome, where somebody very old asks questions: sums, stars, histories, riddles, and puzzles that move. There's always another, and always a prize.", 9, 9, 8,
        listOf(B.STONE_BRICK to 40, B.SKYGLASS to 12, B.BOOKSHELF to 6, B.BRASS to 4), 2),
    HOSPITAL("House of Healing", "White walls, clean sheets, and people who know which herb is which. They'll mend you for nothing, any time, and nobody in town stays ill for long.", 9, 7, 6,
        listOf(B.PLANKS to 30, B.STONE_BRICK to 20, B.GLASS to 8, I.CLOTH to 6, I.HEAL_DRAUGHT to 2), 3),
    GLASSHOUSE("Sky Garden", "Four floors of glass with a field on each. It feeds as many as three farms, on the ground of one, and the bees take the stairs.", 7, 7, 17,
        listOf(B.SKYGLASS to 30, B.STONE_BRICK to 24, B.BRASS to 6, I.SEEDS to 12), 4),
    REACTOR("Star Engine", "A small sun, held very politely in three rings of brass. It lights the whole city, and turns out aether and silver every day.", 9, 9, 10,
        listOf(B.BASALT to 30, B.BRASS to 20, B.SKYGLASS to 8, I.AETHER to 8, I.STEEL to 6), 5),
    ARCOLOGY("Arcology", "A whole neighborhood stood on its end: eleven floors, terraces of trees, and a lamp at the top that ships steer by. Houses forty.", 11, 11, 46,
        listOf(B.STONE_BRICK to 90, B.SKYGLASS to 70, B.BRASS to 24, I.STEEL to 16, B.AETHER_LAMP to 6), 6, 40),
    MONUMENT("Monument", "It's you. They've made the nose too big, and they won't hear a word about it.", 5, 5, 14,
        listOf(B.POLISHED_STONE to 40, B.BRASS to 4, B.AETHER_LAMP to 1), 5),
    TURRET("Lamp Cannon", "A brass gun on a stone tower, with a lamp for an eye. It shoots at anything within 26 paces that means harm, and it helps a town hold when you aren't there.", 3, 3, 8,
        listOf(B.STONE_BRICK to 20, I.STEEL to 4, I.BRASS_INGOT to 4), 3),
    HANGAR("Hangar", "Two star-fighters, their pilots, and a cat who isn't allowed in. They fly beside your ship whenever there's trouble out there.", 11, 9, 7,
        listOf(B.HULL to 24, B.STONE_BRICK to 30, I.STEEL to 8, I.STAR_METAL to 2), 4),
    STARGATE("Star Gate", "A ring as tall as a house. Once one stands in any of your towns at home, every gate you have can open onto other worlds: any that's free of the Shear, and any where you have a town.", 11, 5, 12,
        listOf(B.POLISHED_STONE to 40, B.BRASS to 10, I.STAR_METAL to 6, I.STARGLASS to 4, I.AETHER to 8), 4),
    SHIELDSPIRE("Shield Spire", "Three rings of light around a needle of star metal. Nothing anyone shoots at your town gets through while it's lit.", 5, 5, 15,
        listOf(B.HULL to 20, B.SKYGLASS to 12, I.STAR_METAL to 6, I.STARGLASS to 4, B.AETHER_LAMP to 2), 5),
    // ---- a modern town, and the kind of magic that keeps office hours
    WINDTOWER("Wind Tower", "Three long blades on a white mast, turning over the roofs. Makes 8 power, and asks for nothing.", 5, 5, 17,
        listOf(B.STONE_BRICK to 12, B.PLANKS to 20, I.IRON to 8, I.CLOTH to 4), 2),
    POWERHOUSE("Power House", "A brick hall with two chimneys and a very large wheel. Burns coal, gas or oil out of the Yard, and makes 30 power.", 11, 9, 13,
        listOf(B.BRICK to 40, B.STONE_BRICK to 20, I.IRON to 14, I.STEEL to 4, B.GLASS to 6), 3),
    LEYWELL("Ley Well", "There's a river under the world that isn't water. This is a well dug down to it. Makes 22 power out of nothing anyone can explain.", 7, 7, 7,
        listOf(B.POLISHED_STONE to 24, I.GLIMMER to 12, I.AETHER to 6, B.BRASS to 4), 3),
    ALCHEMY("Alchemists' Hall", "Round, tall, and never the same smell twice. Drafts and tonics go to the stockpile every morning, and nobody in town catches cold.", 7, 7, 11,
        listOf(B.STONE_BRICK to 36, B.BOOKSHELF to 6, B.SKYGLASS to 8, I.GLIMMER to 6), 3),
    REFINERY("Refinery", "Silver columns, more pipes than anyone's counted, and a flame at the top that never goes out. Turns crude oil into fuel and plastic, and gas into starfuel.", 11, 11, 13,
        listOf(B.STONE_BRICK to 30, I.STEEL to 14, I.BRASS_INGOT to 6, B.GLASS to 4), 4),
    FACTORY("Factory", "A saw-toothed roof, a whistle at eight, and a line that never quite stops. Makes steel, glass and Thinking Plates out of what's in the Yard, and sells the rest. Every kind of workbench is in here somewhere.", 13, 11, 10,
        listOf(B.STONE_BRICK to 60, I.STEEL to 10, B.GLASS to 16, I.BRASS_INGOT to 6), 4),
    GOLEMWORKS("Golem Works", "Clay goes in at one end. Something with good manners walks out of the other. Every works brings four golems: they dig, carry, build, and stand in front of people who need standing in front of.", 9, 9, 9,
        listOf(B.POLISHED_STONE to 40, B.CLAY to 24, I.GLIMMER to 8, I.AETHER to 6, B.BRASS to 6), 4),
    SIGNAL("Signal Tower", "A lattice of brass with a red light on top. It hears things: what's under the ground for a long way round, and who's on the road, a day before they arrive.", 5, 5, 24,
        listOf(I.STEEL to 10, I.BRASS_INGOT to 8, I.AETHER to 3, B.STONE_BRICK to 12), 4),
    MUSEUM("Museum", "Pillars, echoes, and a whale. Everything you've done is in here behind glass, with a small card that gets one detail wrong. Visitors pay at the door.", 11, 9, 9,
        listOf(B.POLISHED_STONE to 50, B.MARBLE to 10, B.SKYGLASS to 8, B.BOOKSHELF to 4), 4),
    STADIUM("Stadium", "Rows of benches around a field of good grass. There's a game every fifth day, and other realms send teams. It's hard to go to war with somebody you've just beaten at hoops.", 15, 13, 7,
        listOf(B.STONE_BRICK to 70, B.PLANKS to 50, B.LANTERN to 6, I.CLOTH to 4), 5),
    WEATHERSPIRE("Weather Spire", "A brass needle with a cloud tied to it. Go to the counter at the bottom, and tell it what sort of afternoon you'd like.", 5, 5, 20,
        listOf(B.STONE_BRICK to 40, B.BRASS to 16, B.SKYGLASS to 12, I.AETHER to 10, I.GLIMMER to 10), 5),
    SKYISLE("Floating Garden", "Somebody asked whether a hill could be persuaded to let go of the ground. It has a tree, a pond, and a ladder, and it feeds forty.", 13, 13, 24,
        listOf(B.STONE_BRICK to 30, B.DIRT to 40, I.AETHER to 14, I.GLIMMER to 14, B.LADDER to 16), 5),
    ELEVATOR("Sky Elevator", "A cable goes up from here, and doesn't come down. Cars climb it all day to the mines among the falling stars, and send home star metal and starfuel. Needs 30 power.", 11, 11, 13,
        listOf(B.HULL to 40, I.STEEL to 24, I.STAR_METAL to 10, I.CIRCUIT to 6, B.AETHER_LAMP to 6), 6),
    OUTPOST("Field Base", "A palisade, four bunks, a fire and a flag. It can be built anywhere, on any world, far from any Hearth. You'll wake there if you fall, wounds close by its fire, and its guards join any battle on that world.", 9, 9, 7,
        listOf(B.LOG to 24, B.PLANKS to 24, B.THATCH to 12, I.IRON to 3), 0, 0, false),
    EMBASSY("Embassy", "A room for every people you've met, and a lamp that reaches between the stars. Speak with any of them from its counter: gifts, trade, alliances and peace.", 11, 9, 9,
        listOf(B.POLISHED_STONE to 40, B.PLANKS to 24, B.SKYGLASS to 6, I.CLOTH to 4, I.GLIMMER to 6), 3),
    GATHERWORKS("Gathering Works", "A tall brass drill over a pit, for whatever this world has that no other has. It fills the stockpile here every morning, and sends the rest home. Only for towns on other worlds; your people build their own.", 9, 9, 11,
        listOf(B.STONE_BRICK to 20, I.IRON to 12, B.PLANKS to 16, B.TORCH to 6), 1);

    /** Is this town far enough along? Railways need one great town, and then any village can be the other end. */
    fun open(g: Game, lvl: Int = Settlement.level(g)): Boolean = if (this == GATHERWORKS && !g.worlds.away) false else lvl >= minLevel || !needsHearth || lvl >= 2 && (this == MAGLEV || this == UNDERTRAIN) && g.towns.atLeast(minLevel) >= 1
    /** One of these is all a town will ever need. */
    val once get() = this in ONCE

    fun draw(put: (Int, Int, Int, Int) -> Unit) {
        val W = w - 1; val D = d - 1
        fun box(x0: Int, x1: Int, y0: Int, y1: Int, z0: Int, z1: Int, id: Int) { for (y in y0..y1) for (z in z0..z1) for (x in x0..x1) put(x, y, z, id) }
        fun walls(y0: Int, y1: Int, wall: Int, corner: Int, door: Boolean = true, windows: Int = B.GLASS) {
            for (y in y0..y1) for (z in 0..D) for (x in 0..W) {
                val edge = x == 0 || x == W || z == 0 || z == D
                if (!edge) { put(x, y, z, B.AIR); continue }
                val isCorner = (x == 0 || x == W) && (z == 0 || z == D)
                if (door && z == D && x == W / 2 && y <= y0 + 1) { put(x, y, z, B.AIR); continue }
                val win = y == y0 + 1 && !isCorner && ((z == 0 || z == D) && x % 3 == 1 && x != W / 2 || (x == 0 || x == W) && z % 3 == 2)
                put(x, y, z, if (isCorner) corner else if (win) windows else wall)
            }
            if (door) { put(W / 2, y0, D, B.DOOR); put(W / 2, y0 + 1, D, B.DOOR) }
        }
        fun hipRoof(y: Int, id: Int) {
            var k = 0
            while (k <= minOf(W, D) / 2) { box(k, W - k, y + k, y + k, k, D - k, id); k++ }
        }
        when (this) {
            TENT -> {
                box(0, W, 0, 2, 0, D, B.AIR)
                for (z in 0..D) { put(0, 0, z, B.THATCH); put(W, 0, z, B.THATCH); put(0, 1, z, B.THATCH); put(W, 1, z, B.THATCH); put(1, 2, z, B.THATCH) }
                put(1, 0, 1, B.BED)
            }
            CABIN -> {
                box(0, W, -1, -1, 0, D, B.PLANKS)
                walls(0, 2, B.PLANKS, B.LOG)
                hipRoof(3, B.THATCH)
                put(1, 0, 1, B.BED); put(3, 0, 1, B.CHEST); put(1, 0, 3, B.LANTERN)
            }
            HOUSE -> {
                box(0, W, -1, -1, 0, D, B.PLANKS)
                walls(0, 2, B.TIMBER, B.LOG)
                hipRoof(3, B.ROOF_TILES)
                put(1, 0, 1, B.BED); put(2, 0, 1, B.BED); put(5, 0, 1, B.BOOKSHELF); put(4, 0, 1, B.CHEST); put(5, 0, 3, B.LANTERN)
            }
            FARM -> {
                box(0, W, 0, 1, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) {
                    val edge = x == 0 || x == W || z == 0 || z == D
                    if (edge) { if (!(z == D && x == W / 2)) put(x, 0, z, B.FENCE); put(x, -1, z, B.DIRT); continue }
                    if (x == W / 2) { put(x, -1, z, B.WATER); continue }
                    put(x, -1, z, B.FARMLAND); put(x, 0, z, B.CROPS)
                }
            }
            WELL -> {
                box(0, W, 0, 3, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) { if (x == 1 && z == 1) { put(x, -1, z, B.WATER); put(x, -2, z, B.WATER); put(x, -3, z, B.COBBLE) } else { put(x, -1, z, B.COBBLE); put(x, 0, z, B.COBBLE) } }
                for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) { put(x, 1, z, B.FENCE); put(x, 2, z, B.FENCE) }
                box(0, W, 3, 3, 0, D, B.PLANKS)
            }
            WAYGATE -> {
                box(0, W, 0, 7, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) put(x, -1, z, if (z == 2 || x == 3) B.BASALT else B.POLISHED_STONE)
                for (y in 0..4) { put(1, y, 2, B.STONE_BRICK); put(5, y, 2, B.STONE_BRICK) }
                box(1, 5, 5, 5, 2, 2, B.STONE_BRICK); put(2, 4, 2, B.STONE_BRICK); put(4, 4, 2, B.STONE_BRICK); put(3, 6, 2, B.AETHER_LAMP); put(0, 0, 2, B.STONE_BRICK); put(6, 0, 2, B.STONE_BRICK)
                put(3, 0, 2, B.WAYGATE); for (x in listOf(0, W)) { put(x, 0, D, B.STONE_BRICK); put(x, 1, D, B.LANTERN) }
            }
            SKYPORT -> {
                box(0, W, 0, 4, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) { val q = (x - 3) * (x - 3) + (z - 3) * (z - 3); put(x, -1, z, if ((x == 0 || x == W) && (z == 0 || z == D)) B.AETHER_LAMP else if (q in 4..5) B.BASALT else if (x == 0 || x == W || z == 0 || z == D) B.STONE_BRICK else B.POLISHED_STONE) }
                for (x in listOf(0, W)) { for (y in 0..2) put(x, y, 0, B.LOG); for (y in 0..2) put(x, y, 1, if (y == 2) B.LOG else B.AIR) }; box(0, W, 3, 3, 0, 1, B.PLANKS); put(1, 0, 0, B.CHEST); put(W - 1, 0, 0, B.BENCH); put(3, 2, 0, B.LANTERN)
                for ((x, z) in listOf(0 to D, W to D)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.LANTERN) }
            }
            UNDERTRAIN -> {
                box(0, W, 0, 4, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) put(x, -1, z, B.POLISHED_STONE)
                // steps going down, under a little roof
                for (z in 1..4) { val deep = 5 - z; for (x in 1..3) { for (y in 1..deep) put(x, -y, z, B.AIR); put(x, -deep - 1, z, if (z == 1) B.BASALT else B.STONE_BRICK) }; for (y in 1..deep + 1) { put(0, -y, z, B.STONE_BRICK); put(W, -y, z, B.STONE_BRICK) } }
                for (x in 0..W) for (y in 1..5) put(x, -y, 0, B.STONE_BRICK); put(1, -4, 1, B.LANTERN); put(3, -4, 1, B.LANTERN); put(2, -4, 1, B.STATION)
                for (z in 1..4) for (x in listOf(0, W)) put(x, 0, z, B.STONE_BRICK); box(0, W, 0, 2, 0, 0, B.STONE_BRICK); for (x in listOf(0, W)) for (y in 1..2) put(x, y, 4, B.STONE_BRICK)
                box(0, W, 3, 3, 0, 4, B.ROOF_TILES); put(2, 2, 1, B.LANTERN); put(W, 0, D, B.STATION); put(0, 0, D, B.FENCE); put(0, 1, D, B.LANTERN)
            }
            MAGLEV -> {
                box(0, W, 0, 11, 0, D, B.AIR); box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) for (y in 0..9) put(x, y, z, if (y % 4 == 3) B.BRASS else B.STONE_BRICK)
                box(0, W, 9, 9, 0, D, B.POLISHED_STONE); for (z in 0..D) for (x in 0..W) if (x == 0 || x == W || z == 0 || z == D) put(x, 9, z, if (x % 3 == 0 && z % 3 == 0) B.AETHER_LAMP else B.STONE_BRICK)
                for (y in 0..8) { put(3, y, 0, B.STONE_BRICK); put(3, y, 1, B.LADDER) }; put(3, 9, 1, B.LADDER); put(3, 9, 0, B.STONE_BRICK)
                put(3, 0, 4, B.STATION); put(1, 0, 1, B.LANTERN); put(W - 1, 0, 1, B.LANTERN); put(1, 0, 3, B.PLANKS); put(W - 1, 0, 3, B.PLANKS)
            }
            ARMORY -> {
                box(0, W, 0, 5, 0, D, B.AIR); box(0, W, -1, -1, 0, 3, B.STONE_BRICK); box(0, W, -1, -1, 4, D, B.GRAVEL)
                for (y in 0..2) for (z in 0..3) for (x in 0..W) { val edge = x == 0 || x == W || z == 0 || z == 3; if (!edge || z == 3 && x in 3..5 && y < 2) continue; put(x, y, z, if ((x == 0 || x == W) && (z == 0 || z == 3)) B.LOG else if (y == 1 && z == 0 && x % 3 == 1) B.GLASS else B.STONE_BRICK) }
                box(0, W, 3, 3, 0, 3, B.STONE_BRICK); for (x in 0..W) for (z in 0..3) if ((x == 0 || x == W || z == 0 || z == 3) && (x + z) % 2 == 0) put(x, 4, z, B.STONE_BRICK)
                put(4, 0, 1, B.COUNTER); put(1, 0, 1, B.CHEST); put(W - 1, 0, 1, B.CHEST); put(1, 0, 2, B.BENCH); put(2, 2, 1, B.LANTERN); put(W - 2, 2, 1, B.LANTERN)
                // three straw men, waiting for somebody to be angry at them
                for (x in listOf(1, 4, 7)) { put(x, 0, D, B.FENCE); put(x, 1, D, B.THATCH) }; for (x in listOf(0, W)) { put(x, 0, 4, B.FENCE); put(x, 0, 5, B.FENCE); put(x, 0, D, B.FENCE) }; put(0, 1, D, B.LANTERN); put(W, 1, D, B.LANTERN)
            }
            SHOP -> {
                box(0, W, -1, -1, 0, D, B.STONE_BRICK); walls(0, 2, B.STONE_BRICK, B.LOG, door = false)
                // a wide window to the street, a door beside it, and an awning over both
                for (y in 0..1) put(1, y, D, B.AIR); put(1, 0, D, B.DOOR); put(1, 1, D, B.DOOR); put(3, 1, D, B.GLASS); put(2, 1, D, B.GLASS); put(3, 0, D, B.PLANKS); put(2, 0, D, B.PLANKS)
                box(0, W, 3, 3, 0, D, B.PLANKS); for (y in 4..5) for (z in 0..D) for (x in 0..W) { val e = x == 0 || x == W || z == 0 || z == D; put(x, y, z, if (!e) B.AIR else if ((x == 0 || x == W) && (z == 0 || z == D)) B.LOG else if (y == 4 && (z == D && x == 2 || x == 0 && z == 2 || x == W && z == 3)) B.GLASS else B.TIMBER) }
                for (k in 0..2) box(k, W - k, 6 + k, 6 + k, 0, D, B.ROOF_TILES)
                put(3, 0, 2, B.COUNTER); put(2, 0, 2, B.PLANKS); put(1, 0, 1, B.CHEST); put(3, 0, 1, B.BOOKSHELF); put(3, 1, 1, B.LANTERN); for (y in 0..3) put(1, y, 1, if (y == 0) B.LADDER else B.LADDER); put(3, 4, 1, B.BED); put(3, 4, 3, B.LANTERN)
            }
            SCHOOL -> {
                box(0, W, -1, -1, 0, D, B.PLANKS); walls(0, 3, B.TIMBER, B.STONE_BRICK); hipRoof(4, B.ROOF_TILES)
                box(4, 4, 7, 8, 3, 3, B.STONE_BRICK); put(4, 9, 3, B.BRASS); put(4, 0, 1, B.COUNTER); put(1, 0, 1, B.BOOKSHELF); put(2, 0, 1, B.BOOKSHELF); put(W - 1, 0, 1, B.BOOKSHELF); put(1, 1, 1, B.LANTERN); put(W - 1, 1, 1, B.LANTERN)
                for (x in listOf(2, 6)) for (z in listOf(3, 4)) put(x, 0, z, B.PLANKS)
            }
            PARK -> {
                box(0, W, 0, 6, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) { val q = (x - 5) * (x - 5) + (z - 5) * (z - 5); put(x, -1, z, if (q <= 2) B.WATER else if (q <= 8) B.POLISHED_STONE else if (x == 5 || z == 5) B.GRAVEL else B.GRASS); if (q <= 2) put(x, -2, z, B.COBBLE) }
                for ((x, z) in listOf(2 to 2, 8 to 2, 2 to 8, 8 to 8)) { for (dy in 3..5) for (dz in -2..2) for (dx in -2..2) if (dx * dx + dz * dz + (dy - 4) * (dy - 4) * 2 <= 5) put(x + dx, dy, z + dz, B.BLOSSOM_LEAVES); for (y in 0..4) put(x, y, z, B.LOG) }
                for ((x, z) in listOf(3 to 5, 7 to 5)) put(x, 0, z, B.PLANKS); for ((x, z) in listOf(0 to 4, W to 6, 4 to 0, 6 to D)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.LANTERN) }
                for ((x, z) in listOf(1 to 4, 9 to 6, 4 to 9, 6 to 1, 0 to 1, W to 9, 3 to 1, 7 to 9)) put(x, 0, z, B.FLOWER_RED); for ((x, z) in listOf(4 to 1, 6 to 9, 1 to 6, 9 to 4)) put(x, 0, z, B.MOONBLOOM)
            }
            HOMESTEAD -> {
                box(0, W, 0, 8, 0, D, B.AIR); box(0, W, -1, -1, 0, D, B.GRASS); box(0, W, -1, -1, 0, 5, B.PLANKS)
                fun floor(y0: Int, wall: Int) { for (y in y0..y0 + 2) for (z in 0..5) for (x in 0..W) { val e = x == 0 || x == W || z == 0 || z == 5; if (!e) continue; val c = (x == 0 || x == W) && (z == 0 || z == 5); put(x, y, z, if (c) B.LOG else if (y == y0 + 1 && (z == 0 || z == 5) && (x == 2 || x == 6) || y == y0 + 1 && z == 2 && !c) B.GLASS else wall) } }
                floor(0, B.STONE_BRICK); put(4, 0, 5, B.DOOR); put(4, 1, 5, B.DOOR); box(0, W, 3, 3, 0, 5, B.PLANKS); floor(4, B.TIMBER)
                for (k in 0..2) box(0, W, 7 + k, 7 + k, k, 5 - k, B.ROOF_TILES); put(7, 7, 1, B.BRICK); put(7, 8, 1, B.BRICK); put(7, 9, 1, B.BRICK)
                put(7, 0, 1, B.FURNACE); put(6, 0, 1, B.BENCH); put(5, 0, 1, B.CHEST); put(3, 0, 3, B.PLANKS); put(1, 0, 4, B.LANTERN); put(7, 0, 4, B.BOOKSHELF); for (y in 0..3) put(1, y, 1, B.LADDER); put(4, 4, 1, B.BED); put(5, 4, 1, B.BED); put(7, 4, 3, B.BED); put(7, 4, 4, B.BED); put(2, 4, 4, B.LANTERN); put(4, 4, 4, B.BOOKSHELF)
                // the garden
                for (z in 6..D) { put(0, 0, z, B.FENCE); put(W, 0, z, B.FENCE) }; for (x in 0..W) put(x, 0, D, if (x == 4) B.GATE else B.FENCE); for (z in 6..D) put(4, -1, z, B.GRAVEL); for ((x, z) in listOf(1 to 6, 2 to 7, 6 to 6, 7 to 7)) put(x, 0, z, B.FLOWER_RED); put(1, 0, 7, B.BERRY_BUSH); put(6, 0, 7, B.MOONBLOOM); put(W, 1, D, B.LANTERN)
            }
            SKYTOWER -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                for (f in 0..5) { val y0 = f * 4; for (y in y0..y0 + 2) for (z in 0..D) for (x in 0..W) { val e = x == 0 || x == W || z == 0 || z == D; val c = (x == 0 || x == W) && (z == 0 || z == D)
                        if (!e) { put(x, y, z, B.AIR); continue }; if (f == 0 && z == D && x == 3 && y <= 1) { put(x, y, z, B.DOOR); continue }
                        put(x, y, z, if (c) B.BRASS else if (f == 0) (if (y == 1) B.SKYGLASS else B.STONE_BRICK) else if (y == y0 && (x + z) % 3 == 0) B.STONE_BRICK else B.SKYGLASS) }
                    box(0, W, y0 + 3, y0 + 3, 0, D, if (f % 2 == 0) B.STONE_BRICK else B.POLISHED_STONE); for (y in y0..y0 + 3) if (f < 5) put(1, y, 1, B.LADDER); put(5, y0, 1, B.BED); put(5, y0, 5, B.BED); put(1, y0, 5, if (f == 0) B.CHEST else B.BED); put(3, y0, 1, B.LANTERN) }
                box(2, 4, 24, 24, 2, 4, B.BRASS); put(3, 25, 3, B.BRASS); put(3, 26, 3, B.AETHER_LAMP); for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) put(x, 24, z, B.LANTERN)
            }
            PLAZA -> {
                box(0, W, 0, 3, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) { val q = (x - 4) * (x - 4) + (z - 4) * (z - 4); put(x, -1, z, if (q in 1..2) B.WATER else if (q == 0) B.STONE_BRICK else if (q in 4..5) B.STONE_BRICK else if (x == 4 || z == 4 || q in 13..18) B.STONE_BRICK else B.POLISHED_STONE); if (q <= 2) put(x, -2, z, B.COBBLE); if (q in 4..5 && x != 4 && z != 4) put(x, 0, z, B.STONE_BRICK) }
                put(4, 0, 4, B.STONE_BRICK); put(4, 1, 4, B.BRASS); put(4, 2, 4, B.AETHER_LAMP); for ((x, z) in listOf(1 to 1, W - 1 to 1, 1 to D - 1, W - 1 to D - 1)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.LANTERN) }; for ((x, z) in listOf(0 to 4, W to 4)) put(x, 0, z, B.PLANKS)
            }
            RIDDLEHALL -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                for (y in 0..7) for (z in 0..D) for (x in 0..W) { val dx = x - 4; val dz = z - 4; val r2 = dx * dx + dz * dz; val out = if (y < 4) 17 else intArrayOf(17, 13, 8, 2)[y - 4]; val inn = if (y < 4) 10 else intArrayOf(10, 6, 2, -1)[y - 4]; if (r2 > out) { put(x, y, z, B.AIR); continue }
                    if (r2 <= inn) { put(x, y, z, B.AIR); continue }; put(x, y, z, if (y >= 4) B.SKYGLASS else if (z == D && x == 4 && y < 2) B.DOOR else if (y == 1 && (dx == 0 || dz == 0)) B.SKYGLASS else if ((x + z) % 4 == 0) B.BRASS else B.STONE_BRICK) }
                put(4, -1, 4, B.AETHER_LAMP); put(4, 0, 2, B.COUNTER); for ((x, z) in listOf(2 to 3, 2 to 5, 6 to 3, 6 to 5)) { put(x, 0, z, B.BOOKSHELF); put(x, 1, z, if (z == 3) B.BOOKSHELF else B.LANTERN) }
            }
            HOSPITAL -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE); walls(0, 3, B.PALE_PLANKS, B.POLISHED_STONE); box(0, W, 4, 4, 0, D, B.POLISHED_STONE); box(1, W - 1, 5, 5, 1, D - 1, B.SKYGLASS)
                put(4, 0, 2, B.COUNTER); for (x in listOf(1, 3, 5, 7)) put(x, 0, 1, if (x == 3 || x == 5) B.CHEST else B.BED); for (x in listOf(1, 7)) put(x, 0, 4, B.BED); put(2, 0, 5, B.MOONBLOOM); put(6, 0, 5, B.MOONBLOOM); put(1, 2, 3, B.LANTERN); put(W - 1, 2, 3, B.LANTERN); put(2, 3, D, B.BRICK); put(6, 3, D, B.BRICK)
            }
            GLASSHOUSE -> {
                box(0, W, -1, -1, 0, D, B.STONE_BRICK)
                for (f in 0..3) { val y0 = f * 4; for (y in y0..y0 + 2) for (z in 0..D) for (x in 0..W) { val e0 = x == 0 || x == W || z == 0 || z == D; val c = (x == 0 || x == W) && (z == 0 || z == D); if (!e0) { put(x, y, z, B.AIR); continue }; if (f == 0 && z == D && x == 3 && y <= 1) { put(x, y, z, B.DOOR); continue }; put(x, y, z, if (c) B.BRASS else B.SKYGLASS) }
                    box(0, W, y0 + 3, y0 + 3, 0, D, if (f == 3) B.SKYGLASS else B.STONE_BRICK); for (z in 1 until D) for (x in 1 until W) if (!(x == 1 && z == 1) && !(x == 3 && z > 3)) { if (x == 3) put(x, y0 - 1, z, B.WATER) else { put(x, y0 - 1, z, B.FARMLAND); put(x, y0, z, if (f == 1) B.FLOWER_RED else if (f == 3 && z == 2) B.MOONBLOOM else B.CROPS) } }
                    for (y in y0..y0 + 3) if (f < 3) put(1, y, 1, B.LADDER); if (f > 0) for (z in 1 until D) for (x in 1 until W) if (!(x == 1 && z == 1)) put(x, y0 - 2, z, if (x == 3 && z <= 3) B.STONE_BRICK else B.AIR); put(5, y0 + 2, 5, B.LANTERN) }
                put(3, 16, 3, B.AETHER_LAMP)
            }
            REACTOR -> {
                box(0, W, 0, 9, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) { val q = (x - 4) * (x - 4) + (z - 4) * (z - 4); put(x, -1, z, if (q <= 1) B.AETHER_LAMP else if (q in 6..10) B.BRASS else if (q <= 20) B.BASALT else B.POLISHED_STONE) }
                for ((x, z) in listOf(1 to 1, W - 1 to 1, 1 to D - 1, W - 1 to D - 1)) { for (y in 0..5) put(x, y, z, if (y % 3 == 2) B.BRASS else B.POLISHED_STONE); put(x, 6, z, B.AETHER_LAMP) }; for ((x, z) in listOf(4 to 0, 0 to 4, W to 4)) { put(x, 0, z, B.BASALT); put(x, 1, z, B.LANTERN) }; put(3, 0, D, B.CHEST); put(5, 0, D, B.BENCH)
            }
            ARCOLOGY -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                for (f in 0..10) { val y0 = f * 4; val i0 = if (f < 4) 0 else if (f < 8) 1 else 2; val a = i0; val b = W - i0; val prev = if (f == 0) 0 else if (f - 1 < 4) 0 else if (f - 1 < 8) 1 else 2
                    for (y in y0..y0 + 2) for (z in a..b) for (x in a..b) { val e0 = x == a || x == b || z == a || z == b; if (!e0) continue; val c = (x == a || x == b) && (z == a || z == b); if (f == 0 && z == b && x in 4..6 && y <= 1) { put(x, y, z, if (x == 5) B.DOOR else B.SKYGLASS); continue }; put(x, y, z, if (c) B.BRASS else if (f == 0 && y == 0) B.STONE_BRICK else if ((x + z + f) % 5 == 0) B.STONE_BRICK else B.SKYGLASS) }
                    box(a, b, y0 + 3, y0 + 3, a, b, if (f % 2 == 0) B.STONE_BRICK else B.POLISHED_STONE); for (y in y0..y0 + 3) if (f < 10) put(3, y, 3, B.LADDER); put(7, y0, 3, B.BED); put(7, y0, 7, B.BED); put(3, y0, 7, if (f == 0) B.CHEST else B.BED); put(5, y0, 5, B.LANTERN)
                    // a step back, and trees along the edge of it
                    if (i0 > prev) { val o = prev; for (z in o..W - o) for (x in o..W - o) if (x == o || x == W - o || z == o || z == W - o) { val c = (x == o || x == W - o) && (z == o || z == W - o); put(x, y0, z, if (c) B.LOG else if ((x + z) % 3 == 0) B.LEAVES else B.FENCE); if (c) { put(x, y0 + 1, z, B.LOG); put(x, y0 + 2, z, B.BLOSSOM_LEAVES); put(x, y0 + 3, z, B.BLOSSOM_LEAVES) } } } }
                box(4, 6, 44, 44, 4, 6, B.BRASS); put(5, 45, 5, B.AETHER_LAMP); for ((x, z) in listOf(2 to 2, 8 to 2, 2 to 8, 8 to 8)) put(x, 44, z, B.AETHER_LAMP)
            }
            OUTPOST -> {
                box(0, W, 0, 6, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if (x == 0 || z == 0 || x == W || z == D) B.DIRT else B.GRAVEL)
                for (q in 0..W) for ((x, z) in listOf(q to 0, q to D, 0 to q, W to q)) if (!(z == D && x in 3..5)) { put(x, 0, z, B.LOG); put(x, 1, z, B.LOG); if ((x + z) % 2 == 0) put(x, 2, z, B.FENCE) }
                for (x in listOf(0, W)) for (z in listOf(0, D)) { for (y in 0..3) put(x, y, z, B.LOG); put(x, 4, z, B.LANTERN) }
                box(1, W - 1, 3, 3, 1, 3, B.THATCH); for (x in listOf(1, 4, 7)) for (y in 0..2) put(x, y, 3, B.FENCE); for (x in listOf(2, 3, 5, 6)) put(x, 0, 1, B.BED); put(1, 0, 1, B.CHEST); put(7, 0, 1, B.BENCH)
                put(4, 0, 5, B.CAMPFIRE); for (y in 0..5) put(1, y, 6, B.FENCE); for (x in 2..4) for (y in 4..5) put(x, y, 6, if (x == 3) B.PALE_PLANKS else B.BRICK)
            }
            EMBASSY -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE); for (z in 0..D) for (x in 0..W) if ((x + z) % 2 == 0) put(x, -1, z, B.MARBLE); walls(0, 3, B.PLANKS, B.POLISHED_STONE, windows = B.SKYGLASS); box(0, W, 4, 4, 0, D, B.POLISHED_STONE); box(1, W - 1, 5, 5, 1, D - 1, B.ROOF_TILES); box(3, W - 3, 6, 6, 3, D - 3, B.SKYGLASS); put(5, 7, 4, B.AETHER_LAMP)
                put(5, 0, 3, B.COUNTER); put(4, 0, 3, B.PLANKS); put(6, 0, 3, B.PLANKS); for (x in listOf(1, 3, 7, 9)) { put(x, 0, 1, B.BENCH); put(x, 3, 1, B.LANTERN) }; put(1, 0, 6, B.BOOKSHELF); put(9, 0, 6, B.BOOKSHELF); put(5, 3, 4, B.AETHER_LAMP)
                for ((k, x) in listOf(0, 3, 7, W).withIndex()) { put(x, 5, D, B.FENCE); put(x, 6, D, B.FENCE); put(x, 7, D, listOf(B.BRICK, B.SKYGLASS, B.CAP_BLUE, B.THATCH)[k]) }
            }
            GATHERWORKS -> {
                box(0, W, 0, 10, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if (x in 2..6 && z in 1..5) B.STONE_BRICK else B.POLISHED_STONE)
                // the pit, and what's in it: every world builds this out of whatever it has most of
                for (z in 2..4) for (x in 3..5) { put(x, -1, z, B.AIR); put(x, -2, z, if (x == 4 && z == 3) B.STAR_ORE else B.THATCH); put(x, -3, z, B.THATCH) }
                // four legs, leaning in, and the drill hung between them
                for ((x, z) in listOf(2 to 1, 6 to 1, 2 to 5, 6 to 5)) for (y in 0..5) put(x, y, z, if (y % 3 == 2) B.GEAR else B.BRASS)
                for (q in 2..6) { put(q, 5, 1, B.BRASS); put(q, 5, 5, B.BRASS) }; for (q in 1..5) { put(2, 5, q, B.BRASS); put(6, 5, q, B.BRASS) }
                for ((x, z) in listOf(3 to 2, 5 to 2, 3 to 4, 5 to 4)) for (y in 6..7) put(x, y, z, B.BRASS); for (z in 2..4) for (x in 3..5) put(x, 8, z, if (x == 4 && z == 3) B.GEAR else B.BRASS); put(4, 9, 3, B.AETHER_LAMP)
                for (y in 0..7) put(4, y, 3, if (y < 2) B.HULL else if (y % 2 == 0) B.GEAR else B.BRASS)
                // a chute out to the bins, and the bins
                for (z in 6..7) put(4, 1, z, B.PLANKS); for ((x, k) in listOf(1 to B.THATCH, 4 to B.STAR_ORE, 7 to B.THATCH)) { put(x, 0, D, k); put(x - 1, 0, D, B.PLANKS); put(x + 1, 0, D, B.PLANKS); put(x, 0, D - 1, B.PLANKS) }
                put(0, 0, 0, B.CHEST); put(W, 0, 0, B.BENCH); for (z in listOf(3, 5)) for (x in listOf(0, W)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.LANTERN) }
            }
            TURRET -> {
                box(0, W, 0, 7, 0, D, B.AIR); box(0, W, -1, 4, 0, D, B.STONE_BRICK); put(1, 1, D, B.LANTERN); for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) put(x, 5, z, B.BRASS); put(1, 5, 1, B.BASALT)
            }
            HANGAR -> {
                box(0, W, 0, 6, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if (x == 0 || x == W || z == 0) B.STONE_BRICK else if (x == 5) B.POLISHED_STONE else if ((x == 2 || x == 8) && z % 3 == 1) B.AETHER_LAMP else B.BASALT)
                for (z in 0..D) { for (y in 0..3) { put(0, y, z, if (y == 0) B.STONE_BRICK else B.HULL); put(W, y, z, if (y == 0) B.STONE_BRICK else B.HULL) }; put(1, 4, z, B.HULL); put(W - 1, 4, z, B.HULL); for (x in 2..W - 2) put(x, 5, z, if (x == 5) B.SKYGLASS else B.HULL) }
                for (y in 0..4) for (x in 1 until W) put(x, y, 0, if (y in 2..3 && x % 3 == 2) B.SKYGLASS else B.HULL); for (x in listOf(0, W)) { put(x, 4, D, B.AETHER_LAMP); put(x, 4, 0, B.LANTERN) }; put(5, 0, 1, B.BENCH); put(5, 4, 1, B.LANTERN); put(1, 0, 1, B.CHEST)
            }
            STARGATE -> {
                box(0, W, 0, 11, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if (z == 2 && x in 3..7 || x == 5) B.BASALT else B.POLISHED_STONE)
                for (y in 0..9) for (x in 0..W) { val q = (x - 5) * (x - 5) + (y - 4) * (y - 4); if (q in 19..29) put(x, y, 2, if ((x * 3 + y * 5) % 4 == 0) B.BRASS else B.POLISHED_STONE) }
                for (y in 0..1) { put(0, y, 2, B.POLISHED_STONE); put(W, y, 2, B.POLISHED_STONE) }; put(5, 10, 2, B.AETHER_LAMP); for (x in 4..6) put(x, 0, 2, B.WAYGATE); for (x in listOf(1, W - 1)) { put(x, 0, D, B.STONE_BRICK); put(x, 1, D, B.LANTERN) }
            }
            WINDTOWER -> {
                box(0, W, 0, 16, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if ((x == 0 || x == W) && (z == 0 || z == D)) B.GRASS else B.POLISHED_STONE); box(1, 3, 0, 1, 1, 3, B.STONE_BRICK); put(2, 0, 3, B.DOOR); put(2, 1, 3, B.DOOR); put(2, 0, 2, B.LANTERN); put(2, 1, 2, B.AIR)
                for (y in 2..13) put(2, y, 2, if (y < 5) B.STONE_BRICK else B.HULL); for ((x, z) in listOf(1 to 2, 3 to 2, 2 to 1, 2 to 3)) { put(x, 2, z, B.STONE_BRICK); put(x, 3, z, B.STONE_BRICK) }; put(2, 14, 2, B.BRASS); put(2, 14, 1, B.BRASS)
            }
            POWERHOUSE -> {
                box(0, W, -1, -1, 0, D, B.STONE_BRICK); walls(0, 4, B.BRICK, B.STONE_BRICK); box(0, W, 5, 5, 0, D, B.STONE_BRICK); box(1, W - 1, 6, 6, 2, D - 2, B.SKYGLASS); box(2, W - 2, 5, 5, 3, D - 3, B.AIR); for (x in 1 until W) if (x % 2 == 1) for (y in 2..3) { put(x, y, D, B.GLASS); put(x, y, 0, B.GLASS) }
                for (c in listOf(1, W - 2)) for (y in 5..12) for (zz in 1..2) for (xx in c..c + 1) put(xx, y, zz, if (y == 12 || y == 9) B.STONE_BRICK else B.BRICK); for (c in listOf(1, W - 2)) box(c, c + 1, 12, 12, 1, 2, B.BASALT)
                box(3, 4, 0, 1, 1, 2, B.BRASS); box(6, 7, 0, 1, 1, 2, B.BRASS); put(5, 0, 1, B.EMBER_VENT); put(1, 0, 4, B.GEAR); put(W - 1, 0, 4, B.GEAR); put(5, 0, 4, B.COUNTER); put(1, 3, 6, B.LANTERN); put(W - 1, 3, 6, B.LANTERN); put(1, 0, 6, B.CHEST)
            }
            LEYWELL -> {
                box(0, W, 0, 6, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) { val q = (x - 3) * (x - 3) + (z - 3) * (z - 3); if (q <= 13) put(x, -1, z, if (q == 0) B.AETHER_LAMP else if (q <= 2) B.CRYSTAL else if (q in 8..10) B.BRASS else B.POLISHED_STONE) }
                for (z in 2..4) for (x in 2..4) if (x != 3 || z != 3) put(x, 0, z, if ((x + z) % 2 == 0) B.POLISHED_STONE else B.STONE_BRICK); for ((x, z) in listOf(1 to 1, 5 to 1, 1 to 5, 5 to 5)) { for (y in 0..3) put(x, y, z, if (y == 3) B.CRYSTAL else B.OBSIDIAN) }; put(3, 0, 6, B.LANTERN); put(3, 0, 0, B.COUNTER)
            }
            ALCHEMY -> {
                fun ring(x: Int, z: Int) = (x - 3) * (x - 3) + (z - 3) * (z - 3)
                for (z in 0..D) for (x in 0..W) { val q = ring(x, z); if (q <= 13) { put(x, -1, z, if ((x + z) % 2 == 0) B.POLISHED_STONE else B.STONE_BRICK); for (y in 0..7) put(x, y, z, if (q < 8) B.AIR else if (y % 4 == 3) B.POLISHED_STONE else if (y % 4 == 1 && (x == 3 || z == 3)) B.SKYGLASS else B.STONE_BRICK); if (q < 8) put(x, 3, z, B.PLANKS); if (q in 4..13) put(x, 8, z, B.ROOF_TILES); if (q < 6) put(x, 9, z, if (q < 2) B.AIR else B.ROOF_TILES); if (q < 2) put(x, 10, z, B.SKYGLASS) } }
                put(3, 0, D, B.DOOR); put(3, 1, D, B.DOOR); for (y in 0..3) put(1, y, 3, B.LADDER); put(3, 0, 1, B.COUNTER); put(5, 0, 3, B.CAMPFIRE); put(2, 0, 1, B.BOOKSHELF); put(4, 0, 1, B.BOOKSHELF); put(2, 1, 1, B.MOONBLOOM); put(4, 1, 1, B.MUSHROOM); for (x in 2..4) put(x, 4, 1, B.BOOKSHELF); put(4, 4, 4, B.ALTAR_USED); put(3, 6, 3, B.LANTERN); put(3, 2, 3, B.LANTERN)
            }
            REFINERY -> {
                box(0, W, 0, 12, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if (x == 0 || x == W || z == 0 || z == D) B.STONE_BRICK else B.BASALT); for (x in 0..W) if (x !in 4..6) { put(x, 0, D, B.FENCE) }; for (z in 0..D) { put(0, 0, z, B.FENCE); put(W, 0, z, B.FENCE) }; for (x in 0..W) put(x, 0, 0, B.FENCE)
                for ((c, t) in listOf(intArrayOf(2, 2) to 10, intArrayOf(5, 2) to 8, intArrayOf(8, 2) to 6)) for (y in 0..t) for (dz in 0..1) for (dx in 0..1) put(c[0] + dx, y, c[1] + dz, if (y % 4 == 3) B.BRASS else B.HULL)
                for (x in 4..7) { put(x, 3, 2, B.BRASS); put(x, 5, 3, B.BRASS) }; for (z in 4..7) put(3, 2, z, B.BRASS); for ((x, z) in listOf(2 to 7, 7 to 6)) for (y in 0..2) for (dz in 0..2) for (dx in 0..2) if (y < 2 || dx == 1 || dz == 1) put(x + dx, y, z + dz, if (y == 1) B.POLISHED_STONE else B.HULL)
                put(5, 0, 5, B.COUNTER); put(5, 0, 6, B.LANTERN); put(W - 1, 0, 4, B.LANTERN); for (y in 0..11) put(9, y, 9, if (y < 11) B.FENCE else B.BRASS)
            }
            FACTORY -> {
                box(0, W, -1, -1, 0, D, B.STONE_BRICK); walls(0, 4, B.BRICK, B.STONE_BRICK, false); for (x in 1 until W) for (y in 2..3) { if (x % 3 != 0) { put(x, y, 0, B.GLASS); if (x !in 4..8) put(x, y, D, B.GLASS) } }; for (z in 1 until D) if (z % 3 != 0) { put(0, 3, z, B.GLASS); put(W, 3, z, B.GLASS) }
                box(5, 7, 0, 2, D, D, B.AIR); box(4, 4, 0, 3, D, D, B.BRASS); box(8, 8, 0, 3, D, D, B.BRASS); box(4, 8, 3, 3, D, D, B.BRASS)
                box(0, W, 5, 5, 0, D, B.STONE_BRICK); box(1, W - 1, 5, 5, 1, D - 1, B.AIR); for (s in 0..2) { val x0 = s * 4 + (if (s == 0) 0 else 1); for (k in 0..3) for (z in 0..D) { put(x0 + k, 5 + (if (k == 0) 0 else k), z, if (z == 0 || z == D) B.BRICK else B.ROOF_TILES); if (z == 0 || z == D) for (y in 5..5 + k) put(x0 + k, y, z, B.BRICK) }; for (z in 1 until D) for (y in 5..8) put(minOf(W, x0 + 3), y, z, if (y == 8) B.STONE_BRICK else B.SKYGLASS) }
                for (y in 5..9) put(1, y, 1, B.BRICK); put(1, 9, 1, B.BASALT); for (x in 2..10) put(x, 0, 3, B.POLISHED_STONE); put(1, 0, 6, B.AETHER_FORGE); put(1, 0, 7, B.BENCH); put(W - 1, 0, 6, B.SMELTER); put(W - 1, 0, 7, B.FURNACE); put(6, 0, 6, B.COUNTER); put(3, 0, 1, B.GEAR); put(9, 0, 1, B.GEAR); put(6, 4, 5, B.LANTERN); put(2, 3, 8, B.LANTERN); put(10, 3, 8, B.LANTERN); put(W - 1, 0, 9, B.CHEST)
            }
            GOLEMWORKS -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE); walls(0, 5, B.STONE_BRICK, B.OBSIDIAN, false); box(3, 5, 0, 4, D, D, B.AIR); box(2, 2, 0, 5, D, D, B.BRASS); box(6, 6, 0, 5, D, D, B.BRASS); box(3, 5, 5, 5, D, D, B.CRYSTAL); box(0, W, 6, 6, 0, D, B.POLISHED_STONE); box(2, W - 2, 6, 6, 2, D - 2, B.SKYGLASS); for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) { put(x, 7, z, B.OBSIDIAN); put(x, 8, z, B.AETHER_LAMP) }
                box(3, 5, -1, -1, 2, 4, B.CLAY); put(1, 0, 1, B.CLAY); put(1, 1, 1, B.CLAY); put(2, 0, 1, B.CLAY); put(W - 1, 0, 1, B.OBELISK_LIT); put(W - 1, 0, 6, B.BENCH); put(1, 0, 6, B.COUNTER); put(1, 3, 4, B.LANTERN); put(W - 1, 3, 4, B.LANTERN)
            }
            SIGNAL -> {
                box(0, W, 0, 23, 0, D, B.AIR); box(0, W, -1, -1, 0, D, B.STONE_BRICK); for (y in 0..21) { val i = if (y < 8) 0 else if (y < 15) 1 else 2; if (i < 2) for ((x, z) in listOf(i to i, W - i to i, i to D - i, W - i to D - i)) put(x, y, z, if (y % 4 == 3) B.BRASS else B.FENCE) else put(2, y, 2, B.BRASS); if (y == 7 || y == 14) for (z in i..D - i) for (x in i..W - i) put(x, y, z, if (x == i || z == i || x == W - i || z == D - i) B.BRASS else B.STONE_BRICK) }
                put(2, 22, 2, B.AETHER_LAMP); put(2, 0, 2, B.THINKER); put(2, 0, 3, B.COUNTER); put(1, 8, 2, B.LANTERN); for (y in 0..7) put(2, y, 1, B.LADDER)
            }
            MUSEUM -> {
                box(0, W, -1, -1, 0, D, B.MARBLE); for (y in 0..4) for (z in 0 until D) for (x in 0..W) { val e0 = x == 0 || x == W || z == 0 || z == D - 2; if (z > D - 2) continue; put(x, y, z, if (!e0) B.AIR else if (z == D - 2 && x in 4..6 && y <= 2) B.AIR else if (y in 2..3 && (x % 4 == 2) && z == 0) B.SKYGLASS else B.POLISHED_STONE) }
                for (x in 0..W step 2) for (y in 0..4) put(x, y, D, B.MARBLE); box(0, W, 5, 5, 0, D, B.MARBLE); for (k in 0..2) for (x in 1 + k * 2..W - 1 - k * 2) put(x, 6 + k, D, B.MARBLE); box(1, W - 1, 6, 6, 1, D - 2, B.SKYGLASS); put(5, 6, D, B.BRASS)
                put(5, 0, 1, B.COUNTER); for ((x, id) in listOf(1 to B.PEDESTAL, 3 to B.OBELISK, 7 to B.PEDESTAL_EMPTY, 9 to B.ANCIENT)) put(x, 0, 2, id); put(1, 0, 4, B.CLOCK); put(9, 0, 4, B.TELESCOPE); put(1, 3, 3, B.LANTERN); put(9, 3, 3, B.LANTERN); put(1, 0, 6, B.CRYSTAL); put(9, 0, 6, B.URN)
            }
            STADIUM -> {
                box(0, W, 0, 6, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) { val r = minOf(x, W - x, z, D - z); put(x, -1, z, if (r < 3) B.STONE_BRICK else if (r == 3) B.SAND else B.GRASS); val gate = x in 6..8 && z > D - 3; if (r < 3 && !gate) for (y in 0..(2 - r)) put(x, y, z, if (y == 2 - r) B.PLANKS else B.STONE_BRICK); if (r == 0 && !gate) put(x, 3, z, B.FENCE) }
                for (z in 4..D - 4) put(7, -1, z, B.POLISHED_STONE); for (x in listOf(4, W - 4)) { put(x, 0, D / 2, B.FENCE); put(x, 1, D / 2, B.FENCE); put(x, 2, D / 2, B.GEAR) }; for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) { for (y in 3..5) put(x, y, z, B.BRASS); put(x, 6, z, B.AETHER_LAMP) }; put(7, 0, 3, B.COUNTER)
            }
            WEATHERSPIRE -> {
                box(0, W, 0, 19, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if ((x + z) % 2 == 0) B.MARBLE else B.BASALT); for (y in 0..3) for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) put(x, y, z, B.MARBLE); box(0, W, 4, 4, 0, D, B.POLISHED_STONE); box(1, 3, 5, 5, 1, 3, B.BRASS)
                for (y in 6..17) put(2, y, 2, if (y % 3 == 0) B.BRASS else B.SKYGLASS); for ((x, z) in listOf(1 to 2, 3 to 2, 2 to 1, 2 to 3)) { put(x, 6, z, B.BRASS); put(x, 11, z, B.BRASS) }; put(2, 18, 2, B.AETHER_LAMP); put(2, 0, 2, B.COUNTER); put(2, 3, 2, B.LANTERN); put(0, 5, 0, B.LANTERN); put(W, 5, D, B.LANTERN)
            }
            SKYISLE -> {
                box(0, W, 0, 23, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) { val q = (x - 6) * (x - 6) + (z - 6) * (z - 6); if (q <= 5) put(x, -1, z, if (q == 0) B.AETHER_LAMP else B.POLISHED_STONE) else if (q in 26..36) put(x, -1, z, B.POLISHED_STONE); if (q <= 38) { val deep = ((38 - q) * 0.13f).toInt(); for (y in 14 - deep..14) put(x, y, z, if (y == 14) B.GRASS else if (y > 11) B.DIRT else if ((x * 3 + z + y) % 7 == 0) B.CRYSTAL else B.STONE) } }
                for (y in 0..15) put(6, y, 11, if (y < 15) B.LADDER else B.AIR); for (z in 3..5) for (x in 3..5) put(x, 14, z, B.WATER); for (y in 15..18) put(8, y, 5, B.LOG); for (y in 17..20) for (dz in -2..2) for (dx in -2..2) if (dx * dx + dz * dz <= (if (y == 20) 1 else if (y == 17) 5 else 6) && !(dx == 0 && dz == 0 && y < 19)) put(8 + dx, y, 5 + dz, B.BLOSSOM_LEAVES)
                for ((x, z) in listOf(3 to 8, 4 to 8, 5 to 8, 3 to 9, 4 to 9, 5 to 9)) { put(x, 14, z, B.FARMLAND); put(x, 15, z, B.CROPS) }; put(9, 15, 9, B.FLOWER_RED); put(10, 15, 7, B.MOONBLOOM); put(2, 15, 6, B.FLOWER_RED); put(8, 15, 8, B.LANTERN); for ((x, z) in listOf(1 to 1, 11 to 1, 1 to 11, 11 to 11)) { put(x, -1, z, B.POLISHED_STONE); put(x, 0, z, B.CRYSTAL) }
            }
            ELEVATOR -> {
                box(0, W, 0, 12, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) { val q = (x - 5) * (x - 5) + (z - 5) * (z - 5); put(x, -1, z, if (q in 14..22) B.AETHER_LAMP.takeIf { (x + z) % 4 == 0 } ?: B.BASALT else B.HULL); if (q in 23..29 && !(x in 4..6 && z > 5)) for (y in 0..2) put(x, y, z, if (y == 1) B.SKYGLASS else B.HULL) }
                for (y in 0..11) { val r = if (y < 3) 2 else if (y < 7) 1 else 1; for ((sx, sz) in listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1)) put(5 + sx * r, y, 5 + sz * r, if (y % 4 == 3) B.BRASS else B.HULL) }; for (z in 4..6) for (x in 4..6) if (x != 5 || z != 5) put(x, 12, z, B.BRASS); for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) { for (y in 0..4) put(x, y, z, B.HULL); put(x, 5, z, B.AETHER_LAMP) }; put(5, 0, 8, B.COUNTER)
            }
            SHIELDSPIRE -> {
                box(0, W, 0, 14, 0, D, B.AIR); for (z in 0..D) for (x in 0..W) put(x, -1, z, if ((x + z) % 2 == 0) B.POLISHED_STONE else B.BASALT); box(1, 3, 0, 0, 1, 3, B.BRASS); box(1, 3, 1, 1, 1, 3, B.STONE_BRICK)
                for (y in 2..12) put(2, y, 2, if (y % 4 == 2) B.BRASS else B.HULL); for ((x, z) in listOf(1 to 2, 3 to 2, 2 to 1, 2 to 3)) { put(x, 2, z, B.HULL); put(x, 6, z, B.SKYGLASS); put(x, 10, z, B.SKYGLASS) }; put(2, 13, 2, B.AETHER_LAMP); for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) put(x, 0, z, B.LANTERN)
            }
            MONUMENT -> {
                box(0, W, 0, 2, 0, D, B.AIR); box(0, W, -1, -1, 0, D, B.STONE_BRICK); box(1, 3, 0, 1, 1, 3, B.STONE_BRICK); put(2, 1, 3, B.BRASS)
                for (y in 2..4) { put(1, y, 2, B.POLISHED_STONE); put(3, y, 2, B.POLISHED_STONE) }; box(1, 3, 5, 7, 2, 2, B.POLISHED_STONE); put(0, 7, 2, B.POLISHED_STONE); put(0, 6, 2, B.POLISHED_STONE); put(0, 5, 2, B.POLISHED_STONE); for (y in 7..10) put(4, y, 2, B.POLISHED_STONE); put(4, 11, 2, B.AETHER_LAMP); box(2, 2, 8, 9, 2, 2, B.POLISHED_STONE); put(2, 9, 3, B.POLISHED_STONE); put(1, 9, 2, B.POLISHED_STONE); put(3, 9, 2, B.POLISHED_STONE); put(2, 10, 2, B.POLISHED_STONE); for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) put(x, 0, z, B.LANTERN)
            }
            LAMP -> { put(0, 0, 0, B.FENCE); put(0, 1, 0, B.FENCE); put(0, 2, 0, B.FENCE); put(0, 3, 0, B.LANTERN) }
            WALL -> { for (x in 0..W) { put(x, -1, 0, B.COBBLE); for (y in 0..2) put(x, y, 0, B.STONE_BRICK); if (x % 2 == 0) put(x, 3, 0, B.STONE_BRICK) } }
            WORKSHOP -> {
                box(0, W, -1, -1, 0, D, B.COBBLE)
                walls(0, 2, B.STONE_BRICK, B.LOG, door = false)
                for (x in 2..4) for (y in 0..1) put(x, y, D, B.AIR)
                hipRoof(3, B.PLANKS)
                put(1, 0, 1, B.FURNACE); put(2, 0, 1, B.FURNACE); put(4, 0, 1, B.BENCH); put(5, 0, 1, B.CHEST); put(5, 0, 2, B.LANTERN)
            }
            STOREHOUSE -> {
                box(0, W, -1, -1, 0, D, B.PLANKS)
                walls(0, 2, B.PLANKS, B.LOG, windows = B.PLANKS)
                hipRoof(3, B.THATCH)
                put(1, 0, 1, B.CHEST); put(2, 0, 1, B.CHEST); put(3, 0, 1, B.CHEST); put(1, 1, 1, B.LANTERN)
            }
            WATCHTOWER -> {
                box(0, W, -1, -1, 0, D, B.COBBLE)
                for (y in 0..5) for (z in 0..D) for (x in 0..W) {
                    val edge = x == 0 || x == W || z == 0 || z == D
                    put(x, y, z, if (!edge) B.AIR else if (z == D && x == 1 && y <= 1) B.AIR else B.COBBLE)
                }
                for (y in 0..6) put(1, y, 1, B.LADDER)
                for (z in 0..D) for (x in 0..W) if (!(x == 1 && z == 1)) put(x, 6, z, B.PLANKS)
                for (z in 0..D) for (x in 0..W) if ((x == 0 || x == W || z == 0 || z == D) && (x + z) % 2 == 0) put(x, 7, z, B.COBBLE)
                put(0, 8, 0, B.LANTERN)
            }
            TAVERN -> {
                box(0, W, -1, -1, 0, D, B.PLANKS)
                walls(0, 2, B.TIMBER, B.LOG)
                hipRoof(3, B.ROOF_TILES)
                put(1, 0, 1, B.BOOKSHELF); put(5, 0, 1, B.BOOKSHELF); put(3, 0, 1, B.FURNACE)
                put(2, 0, 3, B.PLANKS); put(4, 0, 3, B.PLANKS); put(2, 0, 4, B.CHEST); put(1, 0, 5, B.LANTERN); put(5, 0, 5, B.LANTERN)
            }
            SHRINE -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                box(0, W, 0, 3, 0, D, B.AIR)
                for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) for (y in 0..2) put(x, y, z, B.POLISHED_STONE)
                box(0, W, 3, 3, 0, D, B.POLISHED_STONE)
                put(2, 4, 2, B.POLISHED_STONE)
                put(2, 0, 2, B.ALTAR_USED); put(1, 0, 1, B.LANTERN); put(3, 0, 3, B.LANTERN)
            }
            PAD -> {
                box(0, W, 0, 8, 0, D, B.AIR)
                for (z in 0..D) for (x in 0..W) { val q = (x - 7) * (x - 7) + (z - 7) * (z - 7)
                    put(x, -1, z, if (x == 0 || x == W || z == 0 || z == D) (if (x % 7 == 0 && z % 7 == 0) B.AETHER_LAMP else B.STONE_BRICK) else if (q in 26..38) B.BASALT else if ((x == 7 || z == 7) && q in 1..8) B.BASALT else B.POLISHED_STONE) }
            }
            CARAVAN -> {
                box(0, W, 0, 4, 0, D, B.AIR); box(0, W, -1, -1, 0, D, B.GRAVEL)
                for (z in 0..D) for (x in 0..W) if ((x == 0 || x == W || z == 0 || z == D) && !(z == D && x in 3..5)) put(x, 0, z, B.FENCE)
                for ((x, z) in listOf(0 to 0, 4 to 0, 0 to 2, 4 to 2)) for (y in 0..2) put(x, y, z, B.LOG)
                box(0, 4, 3, 3, 0, 3, B.THATCH); put(1, 0, 1, B.THATCH); put(1, 1, 1, B.THATCH); put(2, 0, 1, B.THATCH); put(3, 0, 1, B.CHEST); put(3, 2, 2, B.LANTERN)
                // the wagon
                for (z in 2..4) for (x in 6..7) put(x, 0, z, if (z == 3) B.PLANKS else B.LOG); box(6, 7, 1, 1, 2, 4, B.PLANKS); put(6, 2, 2, B.THATCH); put(7, 2, 3, B.THATCH); put(6, 2, 4, B.CHEST)
                put(3, 1, D, B.FENCE); put(3, 2, D, B.LANTERN)
            }
            TALLHOUSE -> {
                box(0, W, -1, -1, 0, D, B.PLANKS)
                walls(0, 2, B.STONE_BRICK, B.LOG); box(0, W, 3, 3, 0, D, B.PLANKS)
                walls(4, 6, B.TIMBER, B.LOG, door = false); box(0, W, 7, 7, 0, D, B.PLANKS)
                walls(8, 10, B.TIMBER, B.LOG, door = false); hipRoof(11, B.ROOF_TILES)
                for (y in 0..8) put(1, y, 1, B.LADDER)
                put(5, 0, 1, B.CHEST); put(5, 0, 2, B.BOOKSHELF); put(5, 0, 4, B.LANTERN); put(2, 0, 5, B.BENCH)
                for (y in intArrayOf(4, 8)) { put(5, y, 1, B.BED); put(5, y, 3, B.BED); put(1, y, 5, B.BED); put(3, y, 1, B.LANTERN) }
            }
            MARKET -> {
                box(0, W, 0, 3, 0, D, B.AIR)
                box(0, W, -1, -1, 0, D, B.COBBLE)
                for ((sx, sz) in listOf(0 to 0, 4 to 0, 0 to 4, 4 to 4)) {
                    for ((x, z) in listOf(sx to sz, sx + 2 to sz, sx to sz + 2, sx + 2 to sz + 2)) { put(x, 0, z, B.FENCE); put(x, 1, z, B.FENCE) }
                    box(sx, sx + 2, 2, 2, sz, sz + 2, B.THATCH)
                    put(sx + 1, 0, sz + 1, B.CHEST)
                }
                put(3, 0, 3, B.LANTERN)
            }
            PATH -> { for (z in 0..D) for (x in 0..W) { put(x, -1, z, B.GRAVEL); put(x, 0, z, B.AIR); put(x, 1, z, B.AIR) }; put(0, 0, 0, B.FENCE); put(0, 1, 0, B.FENCE); put(0, 2, 0, B.LANTERN) }
            PALISADE -> { for (x in 0..W) { put(x, -1, 0, B.DIRT); put(x, 0, 0, B.LOG); put(x, 1, 0, B.LOG); if (x % 2 == 0) put(x, 2, 0, B.FENCE) } }
            SKYLAMP -> { put(0, 0, 0, B.BRASS); for (y in 1..3) put(0, y, 0, B.FENCE); put(0, 4, 0, B.AETHER_LAMP) }
            ACADEMY -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                walls(0, 4, B.STONE_BRICK, B.POLISHED_STONE, windows = B.SKYGLASS)
                hipRoof(5, B.ROOF_TILES)
                for (x in 1 until W) if (x % 2 == 1) { put(x, 0, 1, B.BOOKSHELF); put(x, 1, 1, B.BOOKSHELF) }
                put(W / 2, 0, 3, B.BENCH); put(1, 3, 3, B.AETHER_LAMP); put(W - 1, 3, 3, B.AETHER_LAMP)
            }
            CLOCKTOWER -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                for (y in 0..10) for (z in 0..D) for (x in 0..W) {
                    val edge = x == 0 || x == W || z == 0 || z == D
                    val corner = (x == 0 || x == W) && (z == 0 || z == D)
                    put(x, y, z, if (!edge) (if (x == W / 2 && z == W / 2) B.LADDER else B.AIR) else if (z == D && x == W / 2 && y <= 1) B.AIR else if (corner) B.BRASS else B.STONE_BRICK)
                }
                for ((x, z) in listOf(W / 2 to 0, W / 2 to D, 0 to D / 2, W to D / 2)) { put(x, 8, z, B.CLOCK) }
                put(W / 2, 0, D, B.DOOR); put(W / 2, 1, D, B.DOOR)
                box(0, W, 11, 11, 0, D, B.BRASS)
                hipRoof(12, B.ROOF_TILES)
                put(W / 2, 11, D / 2, B.AETHER_LAMP)
            }
            FORGEHALL -> {
                box(0, W, -1, -1, 0, D, B.STONE_BRICK)
                walls(0, 3, B.STONE_BRICK, B.BRASS, door = false, windows = B.SKYGLASS)
                for (x in 2..4) for (y in 0..1) put(x, y, D, B.AIR)
                hipRoof(4, B.BRASS)
                put(W / 2, 0, 2, B.AETHER_FORGE); put(1, 0, 1, B.BENCH); put(W - 1, 0, 1, B.CHEST); put(1, 2, 1, B.AETHER_LAMP); put(W - 1, 2, 1, B.AETHER_LAMP)
            }
            SKYDOCK -> {
                box(0, W, 0, 11, 0, D, B.AIR)
                box(0, W, -1, -1, 0, D, B.COBBLE)
                for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) for (y in 0..8) put(x, y, z, B.LOG)
                for (y in 0..8) { put(2, y, 1, B.LOG); put(2, y, 2, B.LADDER) }
                box(0, W, 9, 9, 0, D, B.PLANKS); put(2, 9, 2, B.LADDER); put(2, 9, 1, B.LOG)
                for (z in 0..D) for (x in 0..W) if ((x == 0 || z == 0 || z == D) && !(x == 0 && z == 0) && !(x == 0 && z == D)) put(x, 10, z, B.FENCE)
                for ((x, z) in listOf(0 to 0, 0 to D)) { put(x, 10, z, B.LOG); put(x, 11, z, B.LANTERN) }
                put(1, 0, 3, B.LANTERN); box(1, 1, 4, 4, 0, 0, B.LOG); box(3, 3, 4, 4, D, D, B.LOG)
            }
            OBSERVATORY -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                walls(0, 6, B.STONE_BRICK, B.TIMBER)
                for (y in 0..7) put(2, y, 1, B.LADDER); for (y in 0..7) put(2, y, 0, B.STONE_BRICK)
                box(0, W, 7, 7, 0, D, B.PLANKS); put(2, 7, 1, B.LADDER)
                for (z in 0..D) for (x in 0..W) if (x == 0 || z == 0 || x == W || z == D) put(x, 8, z, if ((x + z) % 2 == 0) B.STONE_BRICK else B.FENCE)
                put(2, 8, 3, B.TELESCOPE); put(0, 9, 0, B.LANTERN); put(W, 9, D, B.LANTERN); put(1, 0, 3, B.BOOKSHELF); put(3, 0, 3, B.LANTERN)
            }
            PASTURE -> {
                box(0, W, 0, 3, 0, D, B.AIR); box(0, W, -1, -1, 0, D, B.GRASS)
                for (z in 0..D) for (x in 0..W) if (x == 0 || x == W || z == 0 || z == D) put(x, 0, z, if (z == D && x == W / 2) B.GATE else B.FENCE)
                put(1, -1, 2, B.WATER); put(1, -1, 3, B.WATER)                                       // the trough
                for ((x, z) in listOf(5 to 1, 7 to 1, 5 to 3, 7 to 3)) { put(x, 0, z, B.LOG); put(x, 1, z, B.LOG) }
                box(4, 8, 2, 2, 0, 4, B.THATCH); put(6, 0, 2, B.THATCH); put(0, 1, D, B.LANTERN)
            }
            STARHARBOR -> {
                box(0, W, 0, 8, 0, D, B.AIR); box(0, W, -1, -1, 0, D, B.STONE_BRICK); box(2, 6, -1, -1, 0, D, B.POLISHED_STONE)
                for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) { for (y in 0..6) put(x, y, z, if (y % 3 == 2) B.BRASS else B.STONE_BRICK); put(x, 7, z, B.LANTERN) }
                box(0, 0, 5, 5, 1, D - 1, B.TIMBER); box(W, W, 5, 5, 1, D - 1, B.TIMBER); for (x in 1 until W) { put(x, 6, 4, B.TIMBER) }; put(0, 6, 4, B.TIMBER); put(W, 6, 4, B.TIMBER)
                for (z in listOf(2, 6)) { put(2, 0, z, B.LOG); put(6, 0, z, B.LOG) }
                put(0, 0, 4, B.CONSOLE); put(W, 0, 3, B.BENCH); put(W, 0, 5, B.CHEST)
            }
            DEEPGATE -> {
                box(0, W, 0, 4, 0, D, B.AIR)
                box(0, W, -1, -1, 0, D, B.STONE_BRICK)
                put(2, 0, 1, B.DEEP_GATE)
                for (x in listOf(0, W)) { put(x, 0, D, B.POLISHED_STONE); put(x, 1, D, B.LANTERN) }
            }
            SPIRE -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                for (y in 0..20) for (z in 0..D) for (x in 0..W) {
                    val r = maxOf(kotlin.math.abs(x - W / 2), kotlin.math.abs(z - D / 2))
                    val rad = if (y < 6) 2 else if (y < 14) 1 else 0
                    val id = if (r > rad) B.AIR else if (r == rad) (if (y % 4 == 3) B.BRASS else B.SKYGLASS) else if (y < 6 && x == W / 2 && z == D / 2) B.LADDER else B.AIR
                    put(x, y, z, id)
                }
                put(W / 2, 0, D, B.AIR); put(W / 2, 1, D, B.AIR)
                put(W / 2, 21, D / 2, B.AETHER_LAMP)
                for ((x, z) in listOf(0 to 0, W to 0, 0 to D, W to D)) { put(x, 0, z, B.BRASS); put(x, 1, z, B.AETHER_LAMP) }
            }
            TOWNHALL -> {
                box(0, W, -1, -1, 0, D, B.POLISHED_STONE)
                walls(0, 3, B.STONE_BRICK, B.POLISHED_STONE)
                put(W / 2 - 1, 0, D, B.DOOR); put(W / 2 - 1, 1, D, B.DOOR)
                hipRoof(4, B.ROOF_TILES)
                for (x in 1 until W) if (x % 2 == 1) put(x, 0, 1, B.BOOKSHELF)
                put(W / 2, 0, 3, B.CHEST); put(1, 2, 3, B.LANTERN); put(W - 1, 2, 3, B.LANTERN); put(W / 2, 2, 1, B.LANTERN)
            }
        }
    }

    /** Rotated world blocks: (x, y, z, id) relative to the footprint's corner. rot turns it by quarter turns. */
    fun blocks(rot: Int, style: Style = Style.TIMBER): List<IntArray> {
        val out = ArrayList<IntArray>(); val fixed = this == PAD || this == SPIRE || this == STARHARBOR || this == ARCOLOGY || this == REACTOR || this == GLASSHOUSE || this == RIDDLEHALL || this == HOSPITAL || this == MONUMENT || this == TURRET || this == HANGAR || this == STARGATE || this == SHIELDSPIRE || ordinal > SHIELDSPIRE.ordinal
        draw { x, y, z, id0 -> val id = if (fixed) id0 else style.of(id0); out += rotate(x, z, rot).let { intArrayOf(it.first, y, it.second, id) } }
        return out
    }

    fun rotate(x: Int, z: Int, rot: Int): Pair<Int, Int> = when (rot and 3) {
        0 -> x to z
        1 -> (d - 1 - z) to x
        2 -> (w - 1 - x) to (d - 1 - z)
        else -> z to (w - 1 - x)
    }
    fun footW(rot: Int) = if (rot and 1 == 0) w else d
    fun footD(rot: Int) = if (rot and 1 == 0) d else w
    companion object { val ONCE by lazy { setOf(WELL, STOREHOUSE, CARAVAN, PAD, WAYGATE, SKYPORT, UNDERTRAIN, MAGLEV, SKYDOCK, STARHARBOR, OBSERVATORY, DEEPGATE, ARMORY, SCHOOL, HOMESTEAD, FORGEHALL, ACADEMY, CLOCKTOWER, TOWNHALL, SPIRE, RIDDLEHALL, HOSPITAL, MONUMENT, STARGATE, SHIELDSPIRE, ALCHEMY, SIGNAL, MUSEUM, STADIUM, WEATHERSPIRE, SKYISLE, ELEVATOR, EMBASSY) - STOREHOUSE - WELL } }
}

class Building(val plan: Plan, val x: Int, val y: Int, val z: Int, val rot: Int) {
    var remaining = 0
    val done get() = remaining <= 0
    val cx get() = x + plan.footW(rot) / 2f
    val cz get() = z + plan.footD(rot) / 2f
}

object Settlement {
    val levels = listOf("Camp", "Hamlet", "Village", "Town", "City", "Aether City", "Metropolis", "Grand Metropolis", "World City")
    val MAX get() = levels.size - 1
    private val names1 = listOf("Ember", "Ash", "Thorn", "Lantern", "Hollow", "Stone", "Mist", "Raven", "Gloam", "Bright", "Wolf", "Willow")
    private val names2 = listOf("hold", "ford", "stead", "wick", "haven", "fall", "mere", "rest", "watch", "gate", "dale", "barrow")
    fun name(seed: Int) = names1[Math.floorMod(seed, names1.size)] + names2[Math.floorMod(seed / 7, names2.size)]

    /** One thing a town must have to grow: how many there are, how many it takes, and what to build for it (null: people). */
    class Want(private val what: String, val have: Int, val need: Int, val plan: Plan?) {
        val ok get() = have >= need
        val text get() = what + (if (need > 1) ": ${min(have, need)} of $need" else "")
        /** What's missing, in a few words. */
        val short get() = if (plan == null) "${need - have} more ${if (need - have == 1) "person" else "people"} ($have of $need)" else if (need > 1) "${need - have} more ${(if (need - have == 1) what.removeSuffix("s").replace("Cabins or house", "cabin or house") else what).lowercase()} ($have of $need)" else what.replaceFirstChar { it.lowercase() }
        private fun min(a: Int, b: Int) = if (plan == null) a else kotlin.math.min(a, b)
    }
    fun wants(g: Game, level: Int): List<Want> {
        val pop = g.pop()
        val c = g.census(); fun n(p: Plan) = c.done[p.ordinal]
        fun one(t: String, p: Plan) = Want(t, n(p), 1, p)
        val homes = n(Plan.CABIN) + n(Plan.HOUSE) + n(Plan.TALLHOUSE) + n(Plan.HOMESTEAD) + n(Plan.SKYTOWER) + n(Plan.ARCOLOGY)
        return when (level) {
            1 -> listOf(Want("People living here", pop, 2, null), Want("A cabin or house", homes, 1, Plan.CABIN))
            2 -> listOf(Want("People living here", pop, 5, null), Want("Cabins or houses", homes, 3, Plan.CABIN), one("A farm plot", Plan.FARM), one("A well", Plan.WELL))
            3 -> listOf(Want("People living here", pop, 10, null), one("A workshop", Plan.WORKSHOP), one("A storehouse", Plan.STOREHOUSE), one("A tavern", Plan.TAVERN), one("A watchtower", Plan.WATCHTOWER))
            4 -> listOf(Want("People living here", pop, 18, null), one("A town hall", Plan.TOWNHALL), one("A shrine", Plan.SHRINE), one("A market", Plan.MARKET), Want("Watchtowers", n(Plan.WATCHTOWER), 3, Plan.WATCHTOWER))
            5 -> listOf(Want("People living here", pop, 28, null), one("An Aether Forge Hall", Plan.FORGEHALL), one("An academy", Plan.ACADEMY), one("A clocktower", Plan.CLOCKTOWER), Want("Aether streetlamps", n(Plan.SKYLAMP), 6, Plan.SKYLAMP))
            6 -> listOf(Want("People living here", pop, 45, null), one("A star engine", Plan.REACTOR), one("A house of healing", Plan.HOSPITAL), one("A school", Plan.SCHOOL), Want("Skytowers", n(Plan.SKYTOWER), 3, Plan.SKYTOWER), Want("Shops", n(Plan.SHOP), 6, Plan.SHOP))
            7 -> listOf(Want("People living here", pop, 80, null), one("An arcology", Plan.ARCOLOGY), Want("Sky gardens", n(Plan.GLASSHOUSE), 2, Plan.GLASSHOUSE), Want("Garden squares", n(Plan.PARK), 2, Plan.PARK), Want("Skytowers", n(Plan.SKYTOWER), 6, Plan.SKYTOWER), Want("Shops", n(Plan.SHOP), 10, Plan.SHOP))
            8 -> listOf(Want("People living here", pop, 130, null), Want("Arcologies", n(Plan.ARCOLOGY), 3, Plan.ARCOLOGY), Want("Star engines", n(Plan.REACTOR), 2, Plan.REACTOR), one("A hall of riddles", Plan.RIDDLEHALL), one("A monument", Plan.MONUMENT), Want("Shops", n(Plan.SHOP), 16, Plan.SHOP))
            else -> emptyList()
        }
    }
    /** What the next level needs, as (text, met) lines. */
    fun requirements(g: Game, level: Int): List<Pair<String, Boolean>> = wants(g, level).map { it.text to it.ok }
    /** All that's still missing for a level, in a few words. */
    fun lacking(g: Game, level: Int): String { val m = wants(g, level).filter { !it.ok }.map { it.short }; return if (m.isEmpty()) "everything is ready" else "still needs " + (if (m.size == 1) m[0] else m.dropLast(1).joinToString(", ") + " and " + m.last()) }
    /** What to see to next on the way to a level (lower levels first): what you can build now, and then the people, who take their time. */
    fun missing(g: Game, level: Int): Want? { for (l in max(1, level(g) + 1)..min(MAX, level)) { val m = wants(g, l).filter { !it.ok }; (m.firstOrNull { it.plan != null } ?: m.firstOrNull())?.let { return it } }; return null }

    fun level(g: Game): Int {
        if (!g.hasHome) return -1
        val c = g.census(); if (c.level >= 0) return c.level
        var l = 0
        while (l < MAX && wants(g, l + 1).all { it.ok }) l++
        return max(l, min(MAX, g.towns.best)).also { c.level = it }
    }
}

/** How a town looks, and what it's good at, by the land it stands on. */
enum class Style(val title: String, val land: String, val good: String, private val swap: Map<Int, Int>, val gives: List<Pair<Int, Int>>) {
    TIMBER("Timber and thatch", "the meadows", "grain and wool", emptyMap(), listOf(I.WHEAT to 8, I.WOOL to 2, I.DUSKBERRY to 6)),
    LOGS("Log halls", "the forest", "timber", mapOf(B.PLANKS to B.LOG, B.TIMBER to B.PLANKS, B.ROOF_TILES to B.THATCH), listOf(B.LOG to 12, B.PLANKS to 12, I.HIDE to 2)),
    SANDSTONE("Sandstone", "the desert", "glass", mapOf(B.PLANKS to B.SANDSTONE, B.TIMBER to B.SANDSTONE, B.LOG to B.PALE_LOG, B.STONE_BRICK to B.SANDSTONE, B.ROOF_TILES to B.BRICK), listOf(B.GLASS to 6, B.SAND to 10, I.FLINT to 3)),
    FROST("Pale wood and slate", "the snowfields", "furs", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.PALE_PLANKS, B.THATCH to B.POLISHED_STONE, B.ROOF_TILES to B.POLISHED_STONE), listOf(I.FUR to 2, I.HIDE to 3, I.LEATHER to 1)),
    REED("Reed and clay", "the marsh", "clay and healing herbs", mapOf(B.PLANKS to B.TIMBER, B.ROOF_TILES to B.THATCH, B.STONE_BRICK to B.BRICK), listOf(B.CLAY to 10, B.FLOWER_RED to 3, I.FIBER to 8, B.MUSHROOM to 3)),
    STONE("Cut stone", "the high peaks", "iron and coal", mapOf(B.PLANKS to B.STONE_BRICK, B.TIMBER to B.STONE_BRICK, B.LOG to B.POLISHED_STONE, B.THATCH to B.ROOF_TILES), listOf(I.IRON to 4, I.COAL to 8, B.COBBLE to 10)),
    WEIRD("Paleheart", "the Weirdwood", "glimmer", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.PALE_PLANKS, B.LOG to B.PALE_LOG, B.THATCH to B.CAP_BLUE, B.ROOF_TILES to B.CAP_BLUE), listOf(I.GLIMMER to 3, B.PALE_LOG to 6, B.MUSHROOM to 3)),
    HARBOR("Whitewashed boards", "the shore", "fish and cloth", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.PALE_PLANKS, B.THATCH to B.ROOF_TILES), listOf(I.COOKED_FISH to 4, I.CLOTH to 2, B.SAND to 6)),
    CINDER("Brick and basalt", "the Ashlands", "coal and embers", mapOf(B.PLANKS to B.BRICK, B.TIMBER to B.BRICK, B.THATCH to B.BASALT, B.ROOF_TILES to B.BASALT, B.STONE_BRICK to B.BASALT), listOf(I.COAL to 10, I.EMBER_GLAND to 1, I.IRON to 2)),
    CAPS("Stems and caps", "the mushroom hollows", "strange suppers", mapOf(B.PLANKS to B.STEM, B.TIMBER to B.STEM, B.THATCH to B.CAP_RED, B.ROOF_TILES to B.CAP_RED), listOf(B.MUSHROOM to 6, I.STEW to 2, I.GLIMMER to 1)),
    BLOSSOM("Marble and cherry", "the Blossom Vale", "cloth and silver", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.PALE_PLANKS, B.STONE_BRICK to B.MARBLE, B.POLISHED_STONE to B.MARBLE, B.THATCH to B.BRICK, B.ROOF_TILES to B.BRICK), listOf(I.CLOTH to 2, I.SILVER to 12, B.MOONBLOOM to 1)),
    ALIEN("Whatever was to hand", "another world", "things nobody has named yet", emptyMap(), listOf(I.POD_FRUIT to 4, I.GLIMMER to 1)),
    MOONCUT("Hull plate and glass", "the gray dust", "iron and starglass", mapOf(B.PLANKS to B.HULL, B.TIMBER to B.HULL, B.LOG to B.POLISHED_STONE, B.THATCH to B.POLISHED_STONE, B.ROOF_TILES to B.HULL, B.STONE_BRICK to B.POLISHED_STONE), listOf(I.IRON to 5, I.STARGLASS to 1, I.GLIMMER to 1)),
    EMBERHOLD("Basalt and brick", "the black rock", "star metal and coal", mapOf(B.PLANKS to B.BASALT, B.TIMBER to B.BRICK, B.LOG to B.OBSIDIAN, B.THATCH to B.BRICK, B.ROOF_TILES to B.BASALT, B.STONE_BRICK to B.BASALT), listOf(I.COAL to 8, I.STAR_METAL to 1, I.IRON to 3)),
    CHOIR("Marble and crystal", "the singing sands", "crystal and glimmer", mapOf(B.PLANKS to B.SANDSTONE, B.TIMBER to B.MARBLE, B.LOG to B.MARBLE, B.THATCH to B.CRYSTAL, B.ROOF_TILES to B.CRYSTAL, B.STONE_BRICK to B.MARBLE), listOf(I.GLIMMER to 4, B.CRYSTAL to 3, I.STARGLASS to 1)),
    CAPWOOD("Stems and blue caps", "the great mushroom", "suppers and healing drafts", mapOf(B.PLANKS to B.STEM, B.TIMBER to B.STEM, B.LOG to B.STEM, B.THATCH to B.CAP_BLUE, B.ROOF_TILES to B.CAP_RED), listOf(B.MUSHROOM to 8, I.STEW to 2, I.HEAL_DRAUGHT to 1)),
    RIMEHALL("Ice and pale wood", "the long ice", "starfuel and furs", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.ICE, B.LOG to B.PALE_LOG, B.THATCH to B.SNOW, B.ROOF_TILES to B.SNOW, B.STONE_BRICK to B.POLISHED_STONE), listOf(I.STARFUEL to 1, I.FUR to 2, I.COOKED_FISH to 3)),
    REEFSIDE("Coral and whitewash", "the one sea", "fish and pearls", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.CORAL, B.THATCH to B.CORAL, B.ROOF_TILES to B.SKYGLASS, B.STONE_BRICK to B.SANDSTONE), listOf(I.COOKED_FISH to 6, I.STARGLASS to 1, B.SAND to 6)),
    WINDWARD("Pale boards and blossom", "the high islands", "feathers and cloth", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.PALE_PLANKS, B.LOG to B.PALE_LOG, B.THATCH to B.BLOSSOM_LEAVES, B.ROOF_TILES to B.BLOSSOM_LEAVES), listOf(I.FEATHER to 5, I.CLOTH to 2, I.POD_FRUIT to 3)),
    BRASSWORK("Brass and cut stone", "the Works", "brass and gears", mapOf(B.PLANKS to B.STONE_BRICK, B.TIMBER to B.POLISHED_STONE, B.LOG to B.BRASS, B.THATCH to B.BRASS, B.ROOF_TILES to B.GEAR), listOf(I.BRASS_INGOT to 3, B.GEAR to 2, I.COAL to 4)),
    LEMMA("Marble and obsidian", "the endless plain", "exactness", mapOf(B.PLANKS to B.MARBLE, B.TIMBER to B.MARBLE, B.LOG to B.OBSIDIAN, B.THATCH to B.OBSIDIAN, B.ROOF_TILES to B.OBSIDIAN, B.STONE_BRICK to B.MARBLE), listOf(I.GLIMMER to 3, B.MARBLE to 10, B.GLASS to 6)),
    HUSH("Bark and violet", "the soft hills", "strange fruit", mapOf(B.PLANKS to B.PALE_PLANKS, B.TIMBER to B.STEM, B.LOG to B.PALE_LOG, B.THATCH to B.VIOLET_LEAVES, B.ROOF_TILES to B.VIOLET_LEAVES), listOf(I.POD_FRUIT to 8, I.GLIMMER to 2, I.FIBER to 6));
    fun of(id: Int) = swap[id] ?: id
    companion object {
        fun at(g: Game, x: Int, z: Int): Style = if (g.worlds.away) (when (g.worlds.planet?.kind) { com.spyderrex.sigilwild.engine.WorldKind.DUST -> MOONCUT; com.spyderrex.sigilwild.engine.WorldKind.EMBER -> EMBERHOLD; com.spyderrex.sigilwild.engine.WorldKind.CRYSTAL -> CHOIR; com.spyderrex.sigilwild.engine.WorldKind.FUNGAL -> CAPWOOD; com.spyderrex.sigilwild.engine.WorldKind.ICE -> RIMEHALL; com.spyderrex.sigilwild.engine.WorldKind.OCEAN -> REEFSIDE; com.spyderrex.sigilwild.engine.WorldKind.ISLES -> WINDWARD; com.spyderrex.sigilwild.engine.WorldKind.CLOCKWORK -> BRASSWORK; com.spyderrex.sigilwild.engine.WorldKind.AXIOM -> LEMMA; com.spyderrex.sigilwild.engine.WorldKind.WATCHER -> HUSH; else -> ALIEN }) else when (g.world.gen.biome(x, z)) {
            Biome.FOREST -> LOGS; Biome.DESERT -> SANDSTONE; Biome.TUNDRA -> FROST; Biome.MARSH -> REED; Biome.PEAKS -> STONE; Biome.WEIRDWOOD -> WEIRD; Biome.SHORE -> HARBOR; Biome.ASHLANDS -> CINDER; Biome.FUNGAL -> CAPS; Biome.BLOSSOM -> BLOSSOM; else -> TIMBER }
    }
}
