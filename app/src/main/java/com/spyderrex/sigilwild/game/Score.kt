package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.DeepFloor
import com.spyderrex.sigilwild.engine.Sanctum
import com.spyderrex.sigilwild.engine.WorldKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Every kind of moment. Most of them belong to a place, and a place has one tune of its own (see [Score.theme]), played with [rest]
 * seconds or so of only wind and birds between; the others choose from their list. A change within the same [family] is gentle.
 */
enum class Mood(val family: Int, val rest: Float, tunes: String) {
    TITLE(0, 4f, "legend hope"),
    WORLD(0, 22f, "exploring grasslands grassland nature pastorale downriver day"),
    WORLDNIGHT(0, 24f, "whispers midnight moonlit risingmoon night sneaking"),
    TOWN(1, 14f, "hometown harvest towerinn sunshine hub mystictown growing towntheme bards busystreet university bazaar magicians merchants settlement flora feast peacevalley sprigs village2068 itemshop caravan snowday memories forestorch woodlands baubles flutenist"),
    TOWNNIGHT(1, 16f, "wooden calmtheme innocence quiet3 fireplace smallfire hotsprings peaceful nightdrive prairienight bluerain watchsand earlydawn winds"),
    CAVES(2, 18f, "cave1 cave3 cave5 intocaves deep"),
    SANCTUM(2, 12f, "darkshrine cathedral eviltemple refraction"),
    DUNGEON(2, 8f, "catacombs ruinedtemple vampire qetzyl labyrinth"),
    DEEP(2, 8f, "beyond deepcaverns evilawakes ruinedtemple"),
    BATTLE(3, 0f, "battleb medbattle hopebattle komikubattle sultan"),
    BOSS(3, 0f, "epicboss rpgboss pursuit titans"),
    WAR(3, 0f, "armies finalbattle prepare warhorns"),
    SPACE(4, 8f, "solarsail elevator synthwave4k navigation safespace magnificent space lostmoon mirage syfy frontier"),
    DOGFIGHT(3, 0f, "spaceboss spacebattle assault"),
    STATION(5, 10f, "spacegras strangemoon snowglobe"),
    DUST(6, 14f, "abandoned barren"), DUSTNIGHT(6, 14f, "alone strange"),
    EMBER(6, 14f, "hiddentemple unexplored"), EMBERNIGHT(6, 14f, "tragic fallenage"),
    CRYSTAL(6, 14f, "crystalcave glades"), CRYSTALNIGHT(6, 14f, "shimmer gem"),
    SPORES(6, 14f, "tiki mystery"), SPORESNIGHT(6, 14f, "sevenandeight dryads"),
    ICE(6, 14f, "firstsnow frost"), ICENIGHT(6, 14f, "frozenveil mevalian"),
    OCEAN(6, 14f, "trialsea throughsea"), OCEANNIGHT(6, 14f, "oceaneyes iridescent underwater2"),
    ISLES(6, 14f, "cinematic sunrisewater"), ISLESNIGHT(6, 14f, "utopian silvertower"),
    CLOCKWORK(6, 14f, "clocktower mystics"), CLOCKWORKNIGHT(6, 14f, "factory ruinedcity"),
    AXIOM(6, 14f, "spacearp glades"), AXIOMNIGHT(6, 14f, "strange sevenandeight"),
    WATCHER(6, 14f, "wastelands winged"), WATCHERNIGHT(6, 14f, "infection witchlair"),
    OPENSEA(8, 16f, "throughsea sunrisewater baubles trialsea"), OPENSEANIGHT(8, 16f, "oceaneyes iridescent winds"),
    UNDERSEA(8, 12f, "underwater2 iridescent shimmer"), ABYSS(8, 14f, "mirage refraction strange"), DROWNED(8, 10f, "utopian gem silvertower"),
    ALIENCITY(5, 12f, "frozenjungle cathedralwood storm"),
    ROMANCE(7, 2f, "inlove serenade"),
    WEDDING(7, 0f, "atlast"),
    FALLEN(7, 60f, "passing");
    val tunes = tunes.split(' ')
    val fight get() = family == 3
    /** Where that is, in words. */
    val place get() = when (this) {
        TITLE -> "The title"; WORLD -> "Your world, by day"; WORLDNIGHT -> "Your world, by night"; TOWN -> "Towns and cities, by day"; TOWNNIGHT -> "Towns and cities, by night"
        CAVES -> "Caves"; SANCTUM -> "Sanctums"; DUNGEON -> "Vaults and dungeons"; DEEP -> "The Deep"; BATTLE -> "Battles"; BOSS -> "Great beasts"; WAR -> "Raids and sieges"; SPACE -> "Space: each star has its own"; DOGFIGHT -> "Battles in space"; STATION -> "Space stations"
        DUST -> "Dust worlds"; EMBER -> "Ember worlds"; CRYSTAL -> "Crystal worlds"; SPORES -> "Fungal worlds"; ICE -> "Ice worlds"; OCEAN -> "Ocean worlds"; ISLES -> "Worlds of floating isles"; CLOCKWORK -> "Clockwork worlds"; AXIOM -> "Axiom worlds"; WATCHER -> "Watching worlds"
        DUSTNIGHT -> "Dust worlds, by night"; EMBERNIGHT -> "Ember worlds, by night"; CRYSTALNIGHT -> "Crystal worlds, by night"; SPORESNIGHT -> "Fungal worlds, by night"; ICENIGHT -> "Ice worlds, by night"; OCEANNIGHT -> "Ocean worlds, by night"; ISLESNIGHT -> "Floating isles, by night"; CLOCKWORKNIGHT -> "Clockwork worlds, by night"; AXIOMNIGHT -> "Axiom worlds, by night"; WATCHERNIGHT -> "Watching worlds, by night"
        OPENSEA -> "The open sea, by day"; OPENSEANIGHT -> "The open sea, by night"; UNDERSEA -> "Under the sea"; ABYSS -> "The deepest water"; DROWNED -> "The drowned city"
        ALIENCITY -> "Cities of other peoples"; ROMANCE -> "Out together"; WEDDING -> "Weddings"; FALLEN -> "When you fall"
    }
}

/** The sounds that are simply there: rain, crickets, a crowd, an engine. */
object Bed {
    const val RAIN = 0; const val STORM = 1; const val WIND = 2; const val GALE = 3; const val STREAM = 4; const val SEA = 5; const val FIRE = 6
    const val CRICKETS = 7; const val NIGHT = 8; const val MORNING = 9; const val BIRDS = 10; const val SWAMP = 11; const val CICADA = 12
    const val CAVE = 13; const val DRIPS = 14; const val EERIE = 15; const val TEMPLE = 16; const val CROWD = 17; const val CITY = 18; const val MACHINES = 19
    const val STATION = 20; const val ENGINE = 21; const val SKIM = 22; const val AIRSHIP = 23; const val SPACEWIND = 24; const val ALIEN = 25; const val UNDER = 26; const val TRAIN = 27
    val names = listOf("rain", "storm", "wind", "gale", "stream", "sea", "fire", "crickets", "night", "morning", "birds", "swamp", "cicada", "cave", "drips", "eerie", "temple", "crowd", "city", "machines",
        "station", "engine", "skim", "airship", "spacewind", "alien", "under", "train")
    val COUNT = names.size
}

/** What things sound like underfoot, under a pick, coming apart, and going down. */
object Foley {
    private const val STONE = 0; private const val WOOD = 1; private const val SOIL = 2; private const val LEAF = 3; private const val GLASS = 4; private const val METAL = 5; private const val SAND = 6; private const val SNOW = 7; private const val GRASS = 8; private const val CLOTH = 9
    private val made = IntArray(256).also { a ->
        fun put(k: Int, vararg ids: Int) { for (i in ids) a[i] = k }
        put(WOOD, B.LOG, B.PALE_LOG, B.PLANKS, B.PALE_PLANKS, B.TIMBER, B.BENCH, B.CHEST, B.DOOR, B.DOOR_OPEN, B.LADDER, B.BOOKSHELF, B.FENCE, B.GATE, B.GATE_OPEN, B.LOOM, B.TANNING_RACK, B.DRYING_RACK, B.STEM, B.FALLEN_BRANCH, B.COUNTER, B.SPIKES, B.ROOTS, B.TORCH)
        put(SOIL, B.DIRT, B.CLAY, B.MUD, B.FARMLAND, B.MYCEL, B.FLESH, B.GRAVEL)
        put(LEAF, B.GLOWWORMS, B.WEB, B.KELP, B.KELP_TOP, B.SEAGRASS, B.SEA_FAN, B.ANEMONE, B.GLOWWEED, B.TUBEWORM, B.SEA_LILY, B.SPONGE); put(SOIL, B.OOZE); put(GLASS, B.GEM_V, B.GEM_V_TIP, B.GEM_C, B.GEM_C_TIP, B.PGLASS, B.GLOW_CORAL); put(METAL, B.TREASURE, B.HATCH, B.TIDE_BELL)
        put(GRASS, B.GRASS); put(SAND, B.SAND, B.ASH, B.DUST); put(SNOW, B.SNOW, B.SNOW_GRASS, B.CLOUD); put(CLOTH, B.BED)
        put(LEAF, B.LEAVES, B.VIOLET_LEAVES, B.BLOSSOM_LEAVES, B.TALL_GRASS, B.FLOWER_RED, B.MOONBLOOM, B.MUSHROOM, B.BERRY_BUSH, B.CROPS, B.SPROUT_WHEAT, B.SPROUT_ROOT, B.REED, B.CACTUS, B.FROND, B.BULB, B.PODS, B.CAP_RED, B.CAP_BLUE, B.THATCH, B.CORAL)
        put(GLASS, B.GLASS, B.SKYGLASS, B.CRYSTAL, B.ICE, B.LANTERN, B.AETHER_LAMP, B.TELESCOPE)
        put(METAL, B.BRASS, B.GEAR, B.HULL, B.CONSOLE, B.POD, B.AETHER_FORGE, B.CLOCK)
    }
    private fun of(id: Int) = made.getOrElse(id) { STONE }
    fun step(id: Int) = when (of(id)) { GRASS, LEAF, CLOTH -> Sfx.STEP_SOFT; SOIL, SAND -> Sfx.STEP_SAND; SNOW -> Sfx.STEP_SNOW; WOOD -> Sfx.STEP_WOOD; METAL -> Sfx.STEP_METAL; else -> Sfx.STEP_HARD }
    /** While you're still at it. */
    fun strike(id: Int) = when (of(id)) { WOOD -> Sfx.CHOP; SOIL, SAND, GRASS, SNOW -> Sfx.DIG; LEAF, CLOTH -> Sfx.RUSTLE; METAL -> Sfx.METAL; else -> Sfx.MINE }
    fun broken(id: Int) = when (of(id)) { WOOD -> Sfx.WOOD_BREAK; SOIL, SAND, GRASS, SNOW -> Sfx.DIG; LEAF, CLOTH -> Sfx.RUSTLE; GLASS -> Sfx.GLASS; METAL -> Sfx.METAL; else -> Sfx.ROCK_BREAK }
    fun placed(id: Int) = when (of(id)) { WOOD -> Sfx.PLACE_WOOD; SOIL, SAND, GRASS, SNOW -> Sfx.DIG; LEAF, CLOTH -> Sfx.RUSTLE; GLASS -> Sfx.PLACE_GLASS; METAL -> Sfx.METAL; else -> Sfx.PLACE_STONE }

    /** A creature's voice: which, and how high. */
    fun voice(t: MobType): Pair<Int, Float>? = when (t) {
        MobType.MOSSBACK -> Sfx.ELK to 0.72f; MobType.ELK -> Sfx.ELK to 1.15f; MobType.BOAR -> Sfx.BOAR to 1f; MobType.DUSKFOWL -> Sfx.FOWL to 1f; MobType.BEAR -> Sfx.BEAR to 0.95f
        MobType.SKINK, MobType.NEWT -> Sfx.HISS to 1.3f; MobType.TOAD -> Sfx.FROG to 0.95f; MobType.FOX -> Sfx.DOG to 1.5f; MobType.RAM -> Sfx.SHEEP to 1f; MobType.OWL -> Sfx.OWL to 1f; MobType.HERON -> Sfx.GULL to 0.8f
        MobType.CAT -> Sfx.CAT to 1f; MobType.DOG -> Sfx.DOG to 1f; MobType.STRIDER -> Sfx.HORSE to 0.9f; MobType.OTTER -> Sfx.CUTE to 1.2f; MobType.RAVEN -> Sfx.CROW to 0.95f
        MobType.FROSTWOLF -> Sfx.WOLF to 1f; MobType.CINDER_HOUND -> Sfx.WOLF to 0.8f
        MobType.HOLLOW -> Sfx.HOLLOW to 1f; MobType.SHAMBLER -> Sfx.SLIME to 0.75f; MobType.CRAWLER -> Sfx.BUG to 1f; MobType.BROODMOTHER -> Sfx.BUG to 0.55f
        MobType.BONEGUARD, MobType.BONE_MATRIARCH -> Sfx.BONES to 0.95f; MobType.CUTTER -> Sfx.GOBLIN to 0.95f; MobType.HEXER -> Sfx.GHOST to 1.1f; MobType.SHADE -> Sfx.GHOST to 0.8f
        MobType.WARDEN, MobType.RUST_KNIGHT -> Sfx.MONSTER to 0.62f; MobType.GRAVEMAW, MobType.THORN_MOTHER -> Sfx.MONSTER to 0.75f; MobType.STALKER -> Sfx.MONSTER to 1.1f; MobType.HOLLOW_KING -> Sfx.HOLLOW to 0.62f
        MobType.DRAKE, MobType.ASHWYRM, MobType.THUNDERHORN, MobType.TITAN -> Sfx.ROAR_BIG to 1f; MobType.COLOSSUS -> Sfx.ROAR_BIG to 0.7f
        MobType.GRAZER -> Sfx.ALIEN to 0.9f; MobType.GLIDER -> Sfx.CUTE to 1.1f; MobType.DRONE -> Sfx.ROBOT to 1.2f; MobType.TROOPER -> Sfx.ROBOT to 0.85f; MobType.WALKER -> Sfx.ROBOT to 0.55f
        MobType.SKITTERLING -> Sfx.BUG to 1.5f; MobType.BLOATCAP -> Sfx.SLIME to 0.9f; MobType.DROWNED -> Sfx.HOLLOW to 0.8f; MobType.DUNE_RIPPER -> Sfx.MONSTER to 1.25f; MobType.SANDMAW -> Sfx.ROAR_BIG to 0.8f; MobType.RIMEWRAITH -> Sfx.GHOST to 1.5f; MobType.GALESHRIEK -> Sfx.GULL to 0.7f
        MobType.BRIARBACK -> Sfx.BOAR to 0.7f; MobType.TROLL -> Sfx.MONSTER to 0.5f; MobType.GRAVECALLER -> Sfx.GHOST to 0.95f; MobType.BRUTE -> Sfx.GOBLIN to 0.65f; MobType.FIREBRAND -> Sfx.GOBLIN to 1.15f; MobType.MIMIC -> Sfx.MONSTER to 1.4f; MobType.IMP -> Sfx.GOBLIN to 1.7f; MobType.GAZER -> Sfx.HUM to 1.3f
        MobType.CHANDLER -> Sfx.GHOST to 0.6f; MobType.TOLLER -> Sfx.MONSTER to 0.45f; MobType.LOOMKEEPER -> Sfx.GHOST to 1.25f; MobType.SNIP -> Sfx.GOBLIN to 1.4f; MobType.SEVER -> Sfx.GOBLIN to 0.55f; MobType.UNRAVELED -> Sfx.HOLLOW to 1.2f; MobType.HUNTSMAN -> Sfx.ELK to 0.55f; MobType.GALLOWROOT -> Sfx.CREAK to 0.6f; MobType.WINTER -> Sfx.GHOST to 0.7f
        else -> null
    }
}

/**
 * What you ought to be hearing. It looks around a few times a second and says which mood the music should be in and how loud
 * each of the sounds of the place should be; it also gives the creatures their voices. The player itself lives with the UI.
 */
class Score(private val g: Game) {
    @Volatile var mood = Mood.WORLD; private set
    /** How loud each [Bed] should be, and how fast it should run. */
    val beds = FloatArray(Bed.COUNT); val rates = FloatArray(Bed.COUNT) { 1f }
    private val want = FloatArray(Bed.COUNT)
    private var look = 0f; private var voiceT = 3f; private var farT = 8f; private var next = Mood.WORLD; private var held = 0f; private var fightT = 0f; private var calmT = 9f; private var fireT = 0f; private var fire = 0f
    private var wasLift = false; private var bellDay = -1; private var bellsLeft = 0; private var bellT = 0f
    var wetAll = 0f; private set; var wetFar = 0f; private set

    fun step(dt: Float) {
        look -= dt; if (look <= 0f) { val t = 0.33f - look; look = 0.33f; survey(); settle(t) }
        for (i in beds.indices) { val d = want[i] - beds[i]; if (d != 0f) beds[i] = if (abs(d) < 0.004f) want[i] else beds[i] + d * min(1f, dt * 1.6f) }
        if (g.paused || g.dead || g.space.active || !g.started) return
        voiceT -= dt; if (voiceT <= 0f) voiceT = speak()
        farT -= dt; if (farT <= 0f) { farT = 7f + g.rnd.nextFloat() * 15f; afar() }
        bells(dt)
    }

    // ------------------------------------------------------------------ the music
    /** The one tune that belongs to where you are, by day or by night; null where there's a list to choose from instead. */
    @Volatile var theme: String? = null; private set
    /** Which places have which tunes: settled the first time you hear them, kept with your game, and yours to change. */
    private val given = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** Tunes you've asked not to hear. */
    @Volatile var left: Set<String> = emptySet()
    private class Spot(val key: String, val name: String, val first: List<String>, val pool: List<String>)
    private var spot: Spot? = null; private var nextKey = ""; private var dark = false
    private fun words(s: String) = s.split(' ')

    /** A new mood has to last a moment before the music believes it, and a fight has to be over for a while. */
    private fun settle(dt: Float) {
        if (dark && g.daylight > 0.45f) dark = false else if (!dark && g.daylight < 0.28f) dark = true
        val f = feel(); val s = place(f); val k = s?.key ?: ""; if (f != next || k != nextKey) { next = f; nextKey = k; held = 0f } else held += dt
        val same = f == mood && k == (spot?.key ?: "")
        val patience = when { same -> 0f; f.family == 7 || mood.family == 7 -> 0.4f; f == Mood.BOSS || f == Mood.WAR -> 0.7f; f.fight -> if (mood.fight) 3f else 1.2f; mood.fight -> 5f; f.family == 2 || mood.family == 2 || f.family == 8 || mood.family == 8 -> 6f; f.family == 4 || mood.family == 4 || f.family == 5 || mood.family == 5 -> 1.5f; else -> 5f }
        if (!same && held >= patience) { mood = f; spot = s; theme = s?.let { tune(it) } } else if (same && s != null && theme.let { it == null || it in left }) theme = tune(s)
    }
    /** What this place plays: what it was given, or something nowhere else you know is using. */
    private fun tune(s: Spot): String {
        given[s.key]?.let { if (it !in left && Tunes.of(it) != null) return it }
        val all = (s.first + s.pool).distinct().filter { it !in left && Tunes.of(it) != null }; if (all.isEmpty()) return s.first.first()
        val used = given.filterKeys { it != s.key }.values; val free = all.filter { it !in used }
        // everything's in use somewhere: whichever's in use least
        val t = free.firstOrNull() ?: all.minByOrNull { q -> used.count { it == q } * 100 + Math.floorMod(s.key.hashCode() * 31 + q.hashCode(), 97) }!!
        given[s.key] = t; return t
    }
    /** Try something else here, from now on. */
    fun another() {
        val s = spot ?: return; val all = (s.first + s.pool).distinct().filter { it !in left && Tunes.of(it) != null }; if (all.size < 2) return; val now = tune(s); val used = given.values
        val i = all.indexOf(now); val t = (1 until all.size).map { all[Math.floorMod(i + it, all.size)] }.let { l -> l.firstOrNull { it !in used } ?: l.first() }; given[s.key] = t; theme = t; g.saveRequested = true
    }
    /** What you're hearing belongs to here, in words. */
    val spotName: String? get() = spot?.name
    fun chosen(key: String): String? = given[key]
    /** Your own choice, for your own world ("w:d", "w:n") or for wherever you're standing (""). */
    fun choose(key: String, id: String) { val k = key.ifEmpty { spot?.key ?: return }; given[k] = id; if (spot?.key == k) theme = id; g.saveRequested = true }
    fun write(o: java.io.DataOutputStream) { o.writeInt(1); val l = given.toList(); o.writeInt(l.size); for ((k, v) in l) { o.writeUTF(k); o.writeUTF(v) } }
    fun read(i: java.io.DataInputStream) { i.readInt(); given.clear(); repeat(i.readInt()) { val k = i.readUTF(); given[k] = i.readUTF() } }

    private val DAY = words("hometown harvest towerinn sunshine hub mystictown growing towntheme bards busystreet university bazaar magicians merchants settlement flora feast peacevalley sprigs village2068 itemshop caravan snowday memories forestorch woodlands baubles flutenist nature pastorale downriver grasslands")
    private val DUSK = words("wooden calmtheme innocence quiet3 fireplace smallfire hotsprings peaceful nightdrive prairienight bluerain watchsand earlydawn winds midnight moonlit risingmoon serenade cave1 cave3 cathedralwood dryads")
    private val FAR = words("unexplored hiddentemple ruinedcity mystics watchsand caravan sunrisewater storm cathedralwood trialsea winged peacevalley frontier winds cinematic abandoned")
    private val FARDARK = words("strange alone tragic mevalian intocaves infection dryads fallenage refraction oceaneyes sevenandeight darkshrine mirage beyond")
    private val CITYDAY = words("magicians settlement baubles frozenjungle university mystictown towntheme clocktower bazaar labyrinth caravan spacearp storm mystics harvest cathedral busystreet towerinn merchants sprigs feast village2068")
    private val CITYDARK = words("snowglobe gem moonlit cathedralwood strangemoon dryads risingmoon shimmer silvertower winds utopian midnight quiet3 spacegras hotsprings nightdrive")
    private val WARDAY = words("sultan qetzyl prepare armies labyrinth"); private val WARDARK = words("eviltemple witchlair catacombs darkshrine")

    private fun suits(st: Style, night: Boolean): List<String> = words(when (st) {
        Style.TIMBER -> if (night) "wooden fireplace" else "hometown harvest"; Style.LOGS -> if (night) "smallfire fireplace" else "woodlands forestorch"; Style.SANDSTONE -> if (night) "watchsand" else "settlement caravan bazaar"; Style.FROST, Style.RIMEHALL -> if (night) "calmtheme bluerain" else "snowday sprigs"
        Style.REED -> if (night) "winds quiet3" else "downriver merchants"; Style.STONE -> if (night) "midnight innocence" else "hub university"; Style.WEIRD, Style.HUSH -> if (night) "dryads risingmoon" else "mystictown magicians"; Style.HARBOR, Style.REEFSIDE -> if (night) "hotsprings peaceful" else "merchants baubles sunshine"
        Style.CINDER, Style.EMBERHOLD -> if (night) "prairienight" else "growing caravan"; Style.CAPS, Style.CAPWOOD -> if (night) "cathedralwood quiet3" else "magicians mystery"; Style.BLOSSOM, Style.WINDWARD -> if (night) "moonlit peaceful" else "peacevalley flora"; Style.MOONCUT, Style.BRASSWORK -> if (night) "nightdrive bluerain" else "village2068 itemshop"
        else -> if (night) "innocence calmtheme" else "towntheme busystreet" })
    private fun town(key: String, name: String, st: Style): Spot = Spot("$key:${if (dark) "n" else "d"}", name + (if (dark) ", by night" else ", by day"), suits(st, dark), if (dark) DUSK else DAY)

    /** Somewhere with a tune of its own? */
    private fun place(f: Mood): Spot? {
        val n = if (dark) "n" else "d"; val by = if (dark) ", by night" else ", by day"; val w = g.worlds
        return when {
            f == Mood.WORLD || f == Mood.WORLDNIGHT -> Spot("w:$n", "Your world$by", f.tunes, emptyList())
            f == Mood.TOWN || f == Mood.TOWNNIGHT -> cityHere()
            f == Mood.ALIENCITY -> { val p = w.planet ?: return null; val s = p.soc ?: return null; val c = alienHere() ?: return null; val foe = s.stance == com.spyderrex.sigilwild.engine.Stance.HOSTILE; val i = Math.floorMod(s.race.ordinal * 5 + c, CITYDAY.size); val a = if (dark) CITYDARK else CITYDAY; val k = i % a.size; Spot("c${p.id}_$c:$n", (if (c == 0) s.city else if (c == 1) s.city2 else "A village of ${p.name}") + by, if (foe && c == 0) (if (dark) WARDARK else WARDAY) else emptyList(), a.drop(k) + a.take(k)) }
            f == Mood.SPACE -> { val s = g.space.sys; Spot("s${s.key}", "The sky at ${s.name}", if (s.isHome) listOf("solarsail") else emptyList(), f.tunes.drop(1) + words("shimmer gem utopian silvertower")) }
            f.family == 8 -> Spot("sea${if (f == Mood.OPENSEA || f == Mood.OPENSEANIGHT) "" else "${w.id}"}:${f.name}", f.place, f.tunes, if (dark) FARDARK else FAR)
            f == Mood.STATION -> Spot("d${w.id}", w.planet?.name ?: "The station", f.tunes, words("spacearp itemshop safespace village2068"))
            f.family == 6 -> Spot("p${w.id}:$n", (w.planet?.name ?: "This world") + by, f.tunes, if (dark) FARDARK else FAR)
            else -> null
        }
    }
    /** The town you're standing in, if it's big enough to have a tune. A step outside it doesn't lose it. */
    private fun cityHere(): Spot? {
        val p = g.player; val slack = if (mood.family == 1) 14f else 0f
        if (g.hasHome && townHere(slack) >= 0) return town("t${g.worlds.id}_${g.homeX}_${g.homeZ}", g.townName(), g.towns.style)
        g.towns.hereFree()?.let { return town("t0_${it.town.x}_${it.town.z}", it.town.name, it.town.style) }
        g.realms.all.firstOrNull { it.town != null && !it.joined && g.dist2(it.x.toFloat(), it.z.toFloat(), p.x, p.z) < sq(46f + slack) }?.let { q -> val a = listOf(if (dark) "hotsprings" else "bazaar", if (dark) "risingmoon" else "magicians", if (dark) "midnight" else "towerinn", if (dark) "cathedralwood" else "sultan"); return Spot("r${q.id}:${if (dark) "n" else "d"}", q.seat + (if (dark) ", by night" else ", by day"), listOf(a[q.id % 4]), if (dark) DUSK else DAY) }
        return null
    }
    /** Which of this world's own cities you're in, or null: 0 the first, 1 the second, and its villages after that. */
    private fun alienHere(): Int? { val p = g.worlds.planet ?: return null; if (p.soc == null) return null; val q = g.player; val slack = if (mood == Mood.ALIENCITY) 10f else 0f
        for (s in p.sites) { if (s.type != com.spyderrex.sigilwild.engine.Planet.CITY && s.type != com.spyderrex.sigilwild.engine.Planet.HAMLET) continue; val r = (s.plan?.rad(p.era) ?: s.r) + 5f + slack; if (g.dist2(s.x.toFloat(), s.z.toFloat(), q.x, q.z) < r * r) return if (s.type == com.spyderrex.sigilwild.engine.Planet.CITY) s.k else 2 + s.k }; return null }

    private fun feel(): Mood {
        if (!g.started) return if (g.space.active) Mood.SPACE else mood
        if (g.dead) return Mood.FALLEN
        val s = g.space; val p = g.player
        if (s.active) return if (s.fight.fray != null || s.foes.size >= 4 || s.foes.isNotEmpty() && mood == Mood.DOGFIGHT) Mood.DOGFIGHT else Mood.SPACE
        if (g.love.wedding) return Mood.WEDDING
        fight()?.let { return it }
        if (g.love.date != null) return Mood.ROMANCE
        g.sea.let { q -> if (q.near && !g.deep.active) { val d = q.depth(p.y); val was = mood.family == 8 && mood != Mood.OPENSEA && mood != Mood.OPENSEANIGHT
            if (q.layer > 0 || (q.diving || p.inWater) && d > (if (was) 4f else 8f)) return if (q.inCity) Mood.DROWNED else if (d > (if (mood == Mood.ABYSS) 80f else 95f)) Mood.ABYSS else Mood.UNDERSEA
            if (g.worlds.planet == null && (q.sailing && q.out > (if (mood.family == 8) 25f else 60f) || q.diving && mood.family == 8)) return if (dark) Mood.OPENSEANIGHT else Mood.OPENSEA } }
        val k = g.worlds.planet?.kind
        if (g.deep.active) return Mood.DEEP
        if (g.dungeon != null) return Mood.DUNGEON
        val px = floor(p.x).toInt(); val pz = floor(p.z).toInt()
        if (k == null && p.y < Sanctum.FY + 6 && Sanctum.near(g.seed, px, pz) != null) return Mood.SANCTUM
        val up = g.aloft || g.rail.riding && !g.rail.tunnel
        g.caves.here?.let { return if (it.kind == com.spyderrex.sigilwild.engine.Grottos.CRYSTAL) Mood.CRYSTAL else Mood.CAVES }
        if (!up && p.y < g.world.surfaceY(px, pz) - 8) return Mood.CAVES
        if (k == WorldKind.ORBIT) return Mood.STATION
        if (!up && cityHere() != null) return if (dark) Mood.TOWNNIGHT else Mood.TOWN
        if (k != null) { if (!up && alienHere() != null) return Mood.ALIENCITY
            return when (k) { WorldKind.DUST -> if (dark) Mood.DUSTNIGHT else Mood.DUST; WorldKind.EMBER -> if (dark) Mood.EMBERNIGHT else Mood.EMBER; WorldKind.CRYSTAL -> if (dark) Mood.CRYSTALNIGHT else Mood.CRYSTAL; WorldKind.FUNGAL -> if (dark) Mood.SPORESNIGHT else Mood.SPORES; WorldKind.ICE -> if (dark) Mood.ICENIGHT else Mood.ICE
                WorldKind.OCEAN -> if (dark) Mood.OCEANNIGHT else Mood.OCEAN; WorldKind.ISLES -> if (dark) Mood.ISLESNIGHT else Mood.ISLES; WorldKind.CLOCKWORK -> if (dark) Mood.CLOCKWORKNIGHT else Mood.CLOCKWORK; WorldKind.AXIOM -> if (dark) Mood.AXIOMNIGHT else Mood.AXIOM; WorldKind.WATCHER -> if (dark) Mood.WATCHERNIGHT else Mood.WATCHER; else -> Mood.WORLD } }
        return if (dark) Mood.WORLDNIGHT else Mood.WORLD
    }

    /** Is this a fight worth stopping the music for? Raids, battles and the biggest beasts are; a few crawlers aren't. */
    private fun fight(): Mood? {
        val p = g.player; var boss = false
        for (m in g.mobs) { if (m.dead || !m.type.boss || !m.type.hostile || !m.aggro || m.side == 1 || m.side == 3) continue; if (m.distTo(p) < 60f) boss = true }
        val f = g.realms.field?.takeIf { g.dist2(it.x, it.z, p.x, p.z) < 90f * 90f }
        if (g.raidActive || f != null) return if (boss) Mood.BOSS else if (f != null && f.genome != null || f != null && f.foes + g.mobs.count { it.side == 2 } < 9) Mood.BATTLE else Mood.WAR
        return if (boss) Mood.BOSS else null
    }

    /** How big a town you're standing in, or -1. */
    private fun townHere(slack: Float = 0f): Int {
        val p = g.player
        if (g.hasHome && g.dist2(g.homeX.toFloat(), g.homeZ.toFloat(), p.x, p.z) < sq(min(g.townRadius(), 34f + 11f * Settlement.level(g)) + slack)) return Settlement.level(g).coerceAtLeast(0).let { if (it == 0 && g.pop() < 1) -1 else it }
        if (g.towns.hereFree() != null) return 2
        return -1
    }
    private fun sq(f: Float) = f * f
    private fun near(k: Plan, r: Float): Boolean { val p = g.player; return g.buildings.any { it.plan == k && it.done && abs(it.cx - p.x) < r && abs(it.cz - p.z) < r } }

    // ------------------------------------------------------------------ the place itself
    private fun survey() {
        java.util.Arrays.fill(want, 0f); if (!g.started && !g.space.active) return
        if (g.space.active) { val s = g.space; want[Bed.ENGINE] = 0.55f + min(0.3f, s.speed / 400f); rates[Bed.ENGINE] = (0.8f + s.speed / 260f).coerceIn(0.7f, 1.7f); return }
        if (g.dead) return
        val p = g.player; val px = floor(p.x).toInt(); val pz = floor(p.z).toInt(); val k = g.worlds.planet?.kind
        g.sea.let { q ->
            if (q.diving) { want[Bed.UNDER] = 0.55f; val v = q.pace; if (q.sub.skin == 0) { want[Bed.SKIM] = 0.12f + min(0.2f, v * 0.025f); rates[Bed.SKIM] = (0.42f + v * 0.02f).coerceIn(0.4f, 0.8f) }; if (q.depth(p.y) > 90f) want[Bed.EERIE] = 0.28f; return }
            if (q.sailing) { want[Bed.SEA] = 0.7f; want[Bed.WIND] = min(0.6f, 0.15f + q.pace * 0.025f); if (q.ship.mark == 2) { want[Bed.MACHINES] = 0.3f }; if (q.ship.mark == 3) { want[Bed.AIRSHIP] = 0.3f; rates[Bed.AIRSHIP] = 0.8f }; return }
            if (q.layer > 0 && !p.inWater) { want[Bed.DRIPS] = 0.45f; want[Bed.TEMPLE] = 0.35f; return } }
        if (g.aloft) { val c = if (g.sky.flying) g.sky.speed else g.skim.speed; val i = if (g.sky.flying) Bed.AIRSHIP else Bed.SKIM; want[i] = 0.7f; rates[i] = (0.8f + c * 0.022f).coerceIn(0.7f, 1.6f); want[Bed.WIND] = min(0.8f, c * 0.035f); return }
        if (g.rail.riding) { want[Bed.TRAIN] = 0.6f; rates[Bed.TRAIN] = if (g.rail.tunnel) 0.8f else 1f; want[Bed.WIND] = if (g.rail.tunnel) 0.15f else 0.35f; return }
        if (p.headInWater) { want[Bed.UNDER] = 0.7f; return }
        val surf = g.world.surfaceY(px, pz); val below = p.y < surf - 5; val inside = if (g.exposed) 1f else 0.35f; val dl = g.daylight
        // fires, near ones only
        fireT -= 1f; if (fireT <= 0f) { fireT = 3f; fire = 0f; for ((key, id) in g.marks) { if (id != B.CAMPFIRE && id != B.HEARTH) continue; val q = Game.unpack(key); val d = sqrt(g.dist2(q.first + 0.5f, q.third + 0.5f, p.x, p.z)); if (d < 9f && abs(q.second - p.y) < 5f) fire = max(fire, 1f - d / 9f) } }
        want[Bed.FIRE] = fire * 0.8f
        if (g.deep.active || DeepFloor.isDeep(px, pz)) { want[Bed.CAVE] = 0.55f; want[Bed.EERIE] = 0.4f; return }
        if (g.dungeon != null) { want[Bed.CAVE] = 0.6f; want[Bed.DRIPS] = 0.35f; return }
        if (k == null && below && Sanctum.near(g.seed, px, pz) != null) { want[Bed.TEMPLE] = 0.6f; want[Bed.DRIPS] = 0.25f; return }
        // a cave with people in it has a sort of hum to it, and one with water in it sounds of water
        g.caves.here?.let { q -> want[Bed.CAVE] = 0.35f; if (q.kind == com.spyderrex.sigilwild.engine.Grottos.FOLK) { want[Bed.CROWD] = 0.22f; want[Bed.DRIPS] = 0.2f } else if (q.kind == com.spyderrex.sigilwild.engine.Grottos.GLOW) { want[Bed.STREAM] = 0.3f; want[Bed.DRIPS] = 0.6f } else if (q.kind == com.spyderrex.sigilwild.engine.Grottos.NEST || q.kind == com.spyderrex.sigilwild.engine.Grottos.SLEEPER) want[Bed.EERIE] = 0.4f else want[Bed.DRIPS] = 0.5f; return }
        if (below) { want[Bed.CAVE] = 0.4f; want[Bed.DRIPS] = 0.55f; waters(px, pz, 0.8f); return }
        if (k != null) { when (k) {
            WorldKind.ORBIT -> { want[Bed.STATION] = 0.7f; if (crowd() > 3) want[Bed.CROWD] = 0.25f }
            WorldKind.DUST -> want[Bed.SPACEWIND] = 0.35f; WorldKind.EMBER -> { want[Bed.GALE] = 0.3f; want[Bed.FIRE] = max(fire * 0.8f, 0.35f) }; WorldKind.CRYSTAL -> { want[Bed.WIND] = 0.4f; want[Bed.ALIEN] = 0.4f }
            WorldKind.FUNGAL -> { want[Bed.SWAMP] = 0.45f; want[Bed.ALIEN] = 0.3f }; WorldKind.ICE -> want[Bed.GALE] = 0.6f; WorldKind.OCEAN -> want[Bed.SEA] = 0.7f; WorldKind.ISLES -> want[Bed.WIND] = 0.75f
            WorldKind.CLOCKWORK -> { want[Bed.MACHINES] = 0.35f; want[Bed.WIND] = 0.2f }; WorldKind.AXIOM -> want[Bed.ALIEN] = 0.45f; WorldKind.WATCHER -> want[Bed.EERIE] = 0.7f; else -> {} }
            waters(px, pz, 1f); return }
        // home: the weather first
        val lw = g.localWeather(); val amt = g.weatherAmt; val b = g.landHere(); val lv = townHere(); val winter = g.season == 3 || b == Biome.TUNDRA; val wet = lw == Weather.RAIN || lw == Weather.STORM
        if (lw == Weather.RAIN) want[Bed.RAIN] = 0.75f * amt * inside; if (lw == Weather.STORM) { want[Bed.STORM] = amt * inside; want[Bed.GALE] = 0.5f * amt * inside }
        if (lw == Weather.SNOW) want[Bed.GALE] = 0.4f * amt * inside
        val high = ((p.y - 52f) / 30f).coerceIn(0f, 1f); want[Bed.WIND] = max(0.16f, high * 0.8f + (if (b == Biome.DESERT || b == Biome.PEAKS || b == Biome.ASHLANDS || b == Biome.TUNDRA) 0.35f else 0f)).coerceAtMost(0.9f) * inside
        waters(px, pz, inside)
        val hush = (1f - (if (wet) amt * 0.8f else 0f)) * inside * (if (lv >= 5) 0.35f else if (lv >= 3) 0.6f else 1f)
        val green = b == Biome.PLAINS || b == Biome.FOREST || b == Biome.BLOSSOM || b == Biome.SHORE || b == Biome.PEAKS
        if (!winter) {
            if (dl > 0.4f) { if (green) { val early = g.time < 0.16f; want[if (early) Bed.MORNING else Bed.BIRDS] = (if (b == Biome.FOREST) 0.6f else 0.4f) * hush }; if (g.season == 1 && (b == Biome.PLAINS || b == Biome.DESERT)) want[Bed.CICADA] = 0.35f * hush }
            else if (green || b == Biome.MARSH) want[if (b == Biome.FOREST || b == Biome.MARSH) Bed.NIGHT else Bed.CRICKETS] = 0.55f * hush * (1f - dl)
        }
        if (b == Biome.MARSH || b == Biome.FUNGAL) want[Bed.SWAMP] = 0.6f * hush
        if (b == Biome.WEIRDWOOD) want[Bed.EERIE] = (if (dl < 0.4f) 0.5f else 0.25f) * hush
        // and the people
        val n = crowd(); if (n >= 4) want[Bed.CROWD] = min(0.6f, n * 0.04f) * (if (dl < 0.3f) 0.4f else 1f)
        if (lv >= 5) want[Bed.CITY] = min(0.55f, 0.25f + (lv - 5) * 0.12f)
        val d = g.works.digs.filter { it.stage >= 2 }.minOfOrNull { g.dist2(it.cx, it.cz, p.x, p.z) } ?: 1e9f
        var m = (1f - sqrt(d) / 44f).coerceIn(0f, 1f); for (q in g.buildings) if (q.done && (q.plan == Plan.FACTORY || q.plan == Plan.POWERHOUSE || q.plan == Plan.REFINERY)) m = max(m, 0.8f * (1f - sqrt(g.dist2(q.cx, q.cz, p.x, p.z)) / 26f))
        want[Bed.MACHINES] = max(0f, m) * 0.75f
    }
    private fun crowd(): Int { val p = g.player; return g.mobs.count { it.type.person && !it.dead && it.npc != null && abs(it.x - p.x) < 22f && abs(it.z - p.z) < 22f } }

    /** Water close by: a stream chatters, the sea breathes. */
    private fun waters(px: Int, pz: Int, k: Float) {
        var close = 0f; var far = 0; val y = floor(g.player.y).toInt()
        for (i in 0 until 12) { val a = i * 0.5236f + g.rnd.nextFloat() * 0.5f; for ((r, w) in RINGS) { val x = px + (cos(a) * r).toInt(); val z = pz + (sin(a) * r).toInt(); val s = g.world.surfaceY(x, z); var hit = false; for (q in intArrayOf(s, s + 1, y - 1, y)) if (g.world.get(x, q, z) == B.WATER) { hit = true; break }; if (hit) { if (w > 0f) close = max(close, w) else far++ } } }
        wetAll += (close - wetAll) * 0.35f; wetFar += (far / 24f - wetFar) * 0.25f
        if (wetAll < 0.03f) return
        val sea = ((wetFar - 0.3f) / 0.35f).coerceIn(0f, 1f); want[Bed.SEA] = max(want[Bed.SEA], wetAll * sea * 0.8f * k); want[Bed.STREAM] = wetAll * (1f - sea) * 0.7f * k
    }

    // ------------------------------------------------------------------ voices
    private var spoke: Mob? = null
    /** One of the creatures near you gives voice. Says how long until the next: often in a fight, now and then in a meadow. */
    private fun speak(): Float {
        val p = g.player; var best: Mob? = null; var bw = 0f
        for (m in g.mobs) { if (m.dead || m.little != null) continue; val d = m.distTo(p); if (d > 24f) continue; Foley.voice(m.type) ?: continue; val w = g.rnd.nextFloat() * (26f - d) * (if (m.aggro) 1.6f else if (m.tame) 0.35f else 1f) * (if (m === spoke) 0.3f else 1f); if (w > bw) { bw = w; best = m } }
        val m = best ?: return 1.2f; if (m.type.boss && !m.aggro) return 2f
        if (m.type == MobType.OWL && g.daylight > 0.5f) return 2f
        spoke = m
        // a cat that's fond of you, close by, says so
        if (m.type == MobType.CAT && m.tame && m.distTo(p) < 4f && g.rnd.nextBoolean()) g.sound(Sfx.PURR, m.x, m.z) else say(m)
        return if (m.aggro && m.type.hostile) 1.8f + g.rnd.nextFloat() * 3f else 5f + g.rnd.nextFloat() * 10f
    }
    /** That creature, making the noise it makes. */
    fun say(m: Mob, k: Float = 1f) { val v = Foley.voice(m.type) ?: return; g.sound(v.first, m.x, m.z, v.second * k * (if (m.champion) 0.8f else if (m.young) 1.35f else 1f)) }
    /** It has seen you. */
    fun alert(m: Mob) { if (g.rnd.nextFloat() < 0.7f) say(m) }
    fun hurt(m: Mob) { if (g.rnd.nextFloat() < 0.4f) say(m, 1.18f) }
    fun died(m: Mob) { if (Foley.voice(m.type) == null) g.sound(Sfx.MOB_DIE, m.x, m.z) else if (m.type == MobType.DRONE || m.type == MobType.TROOPER || m.type == MobType.WALKER) g.sound(Sfx.EXPLODE, m.x, m.z, 1.2f) else { say(m, 0.82f); g.sound(Sfx.THUD, m.x, m.z, 1.2f) } }

    /** Something you can hear but not see. */
    private fun afar() {
        if (g.worlds.away && !(g.sea.diving || g.sea.sailing)) { if (g.worlds.planet?.kind == WorldKind.ICE && g.rnd.nextFloat() < 0.4f) off(Sfx.HUM, 0.8f, 0.5f); if (g.worlds.planet?.kind == WorldKind.ORBIT) off(if (g.rnd.nextBoolean()) Sfx.COMPUTER else Sfx.SCI_DOOR, 1f, 0.35f); return }
        if (g.underground && g.sea.layer == 0) { if (g.rnd.nextFloat() < 0.5f) off(Sfx.STONES, 0.8f, 0.3f); return }
        if (g.sea.sailing) { if (g.daylight > 0.4f) off(Sfx.GULL, 1f, 0.35f); return }
        if (g.sea.diving || g.player.headInWater && g.sea.near) { val q = g.rnd.nextFloat(); if (q < 0.4f) off(Sfx.WHALE, 0.8f, 0.22f) else if (q < 0.75f) off(Sfx.BUBBLES, 0.8f, 0.3f) else off(Sfx.CREAK, 0.7f, 0.18f); return }
        if (g.aloft || g.rail.riding || g.player.headInWater) return
        val b = g.landHere(); val lv = townHere(); val day = g.daylight > 0.4f; val r = g.rnd.nextFloat(); val winter = g.season == 3
        if (lv >= 2 && day && r < 0.55f) {
            val pick = ArrayList<Int>(); if (near(Plan.WORKSHOP, 40f)) { pick += Sfx.HAMMER; pick += Sfx.SAW }; if (g.buildings.any { it.plan == Plan.FORGEHALL && it.done }) pick += Sfx.ANVIL; if (near(Plan.MAGLEV, 90f)) pick += Sfx.WHISTLE; if (g.love.kids.isNotEmpty() || lv >= 3) pick += Sfx.GIGGLE; if (near(Plan.FARM, 50f)) { pick += Sfx.FOWL; pick += Sfx.SHEEP }
            if (g.buildings.any { it.plan == Plan.FACTORY && it.done }) { pick += Sfx.STEAM; pick += Sfx.WHISTLE }
            if (pick.isNotEmpty()) { val s = pick[g.rnd.nextInt(pick.size)]; off(s, 1f, 0.28f); if (s == Sfx.HAMMER) for (i in 1..3) later(0.35f * i, s, 1f, 0.28f) }; return
        }
        when {
            !day && (b == Biome.TUNDRA || b == Biome.PEAKS || b == Biome.FOREST) && r < 0.3f -> off(Sfx.HOWL, 1f, 0.3f)
            !day && (b == Biome.FOREST || b == Biome.WEIRDWOOD || b == Biome.PLAINS) && r < 0.7f -> off(Sfx.OWL, 1f, 0.35f)
            !day && b == Biome.MARSH -> off(Sfx.FROG, 0.9f, 0.4f)
            day && (b == Biome.SHORE || g.riding != null) -> off(Sfx.GULL, 1f, 0.4f)
            day && b == Biome.MARSH && r < 0.6f -> off(Sfx.FROG, 1f, 0.4f)
            day && !winter && (b == Biome.PLAINS || b == Biome.FOREST || b == Biome.BLOSSOM) && r < 0.7f -> off(Sfx.BIRD, 1f, 0.45f)
            day && (b == Biome.ASHLANDS || b == Biome.DESERT || winter) && r < 0.4f -> off(Sfx.CROW, 1f, 0.35f)
            b == Biome.PEAKS && r < 0.3f -> off(Sfx.STONES, 0.8f, 0.3f)
        }
    }
    private fun off(id: Int, pitch: Float, vol: Float) { if (g.sounds.size < 32) g.sounds.add(SoundEvent(id, vol, pitch * (0.92f + g.rnd.nextFloat() * 0.16f), g.rnd.nextFloat() * 1.6f - 0.8f)) }
    private class Soon(var t: Float, val id: Int, val pitch: Float, val vol: Float)
    private val soon = ArrayList<Soon>()
    /** Something to be heard in a moment. */
    fun later(t: Float, id: Int, pitch: Float = 1f, vol: Float = 0.8f) { if (soon.size < 24 && !g.meanwhile.on) soon += Soon(t, id, pitch, vol) }

    /** A town with a Shrine or a Town Hall rings its bell at dawn and at noon. */
    private fun bells(dt: Float) {
        if (soon.isNotEmpty()) { val it = soon.iterator(); while (it.hasNext()) { val s = it.next(); s.t -= dt; if (s.t <= 0f) { it.remove(); off(s.id, s.pitch, s.vol) } } }
        val half = g.day * 2 + (if (g.time in 0.02f..0.23f) 0 else if (g.time in 0.25f..0.45f) 1 else -999)
        if (half >= 0 && half != bellDay) { val first = bellDay < 0; bellDay = half; if (!first && !g.worlds.away && townHere() >= 2 && (near(Plan.SHRINE, 80f) || near(Plan.TOWNHALL, 80f))) { val n = if (half % 2 == 0) 3 else 5; for (i in 0 until n) later(i * 1.5f, Sfx.BELL, 0.9f, 0.3f) } }
    }
    private companion object { val RINGS = arrayOf(2f to 1f, 5f to 0.7f, 9f to 0.35f, 18f to 0f, 30f to 0f) }
}
