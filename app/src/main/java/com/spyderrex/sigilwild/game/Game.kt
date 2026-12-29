package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Atlas
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Cache
import com.spyderrex.sigilwild.engine.Caches
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.RayHit
import com.spyderrex.sigilwild.engine.Raycast
import com.spyderrex.sigilwild.engine.Sanctum
import com.spyderrex.sigilwild.engine.Tool
import com.spyderrex.sigilwild.engine.World
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Touch input, written by the UI thread and read by the game thread. */
class Input {
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f
    @Volatile var jump = false
    @Volatile var attack = false
    @Volatile var sink = false
    private var lx = 0f; private var ly = 0f
    @Synchronized fun look(dx: Float, dy: Float) { lx += dx; ly += dy }
    @Synchronized fun takeLook(): Pair<Float, Float> { val r = lx to ly; lx = 0f; ly = 0f; return r }
    val taps = ConcurrentLinkedQueue<String>()
}

class Projectile(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val damage: Int, val color: Long, val arrow: Boolean = false, val src: Int = -1, val gravity: Float = 9f, val hostile: Boolean = false, val by: String = "") { var big = false; /** How far it reaches when it goes off. */ var boom = 0f; companion object { /** Fired by a town, not by a person. */ const val TOWER = -2 }; var life = 2.5f; var dead = false; /** For one that's a spell. */ var flight: Flight? = null }
/** Something lying on the ground, waiting to be picked up. */
class Drop(var x: Float, var y: Float, var z: Float, val id: Int, val n: Int, val meta: Int) { var vy = 4f; var life = 900f; var t = 0f; /** Gathered, not bought or won: it counts toward what you've gathered. */ var found = false }
class Particle(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, var life: Float, val color: Int, val size: Float, val gravity: Float = 9f, val glow: Boolean = false) { val maxLife = life }
class Glow(val x: Float, val y: Float, val z: Float, var life: Float, val r: Float, val g: Float, val b: Float, val radius: Float)
class Message(val text: String, val at: Long)
/** A floating number or word above something. */
class Pop(val x: Float, var y: Float, val z: Float, val text: String, val color: Int) { var t = 0f }
/** [pan]: from -1, all in your left ear, to 1. */
class SoundEvent(val id: Int, val vol: Float, val pitch: Float, val pan: Float = 0f)

object Weather {
    const val CLEAR = 0; const val RAIN = 1; const val STORM = 2; const val SNOW = 3; const val FOG = 4
    val names = listOf("Clear", "Rain", "Storm", "Snow", "Fog")
}
object Seasons {
    val names = listOf("Spring", "Summer", "Autumn", "Winter")
    const val DAYS = 10
}
class SignScreen(val fx: Float, val fy: Float, val text: String, val color: Int, val alpha: Float, val scale: Float, val plaque: Boolean)
class PopScreen(val fx: Float, val fy: Float, val text: String, val color: Int, val alpha: Float)

object Sfx {
    const val HIT = 0; const val CRIT = 1; const val SWING = 2; const val BOW = 3; const val BOLT = 4; const val HURT = 5; const val MOB_DIE = 6
    const val PICKUP = 7; const val BREAK = 8; const val PLACE = 9; const val CHEST = 10; const val CAST = 11; const val LEVEL = 12; const val EAT = 13
    const val SPLASH = 14; const val DOOR = 15; const val URN = 16; const val ROAR = 17; const val STEP_SOFT = 18; const val STEP_HARD = 19; const val BLOCK = 20
    const val CLICK = 21; const val HOLLOW = 22; const val QUEST = 23; const val TALK = 24; const val COINS = 25; const val LOOT = 26
    const val THUNDER = 27; const val CHIME = 28; const val BUZZ = 29; const val PADDLE = 30
    const val SLASH = 31; const val CLANG = 32; const val METAL = 33; const val PLACE_WOOD = 34; const val PLACE_STONE = 35; const val PLACE_GLASS = 36; const val CHEST_CLOSE = 37; const val FANFARE = 38
    const val VICTORY = 39; const val DRINK = 40; const val POUR = 41; const val DOOR_CLOSE = 42; const val GATE = 43; const val GLASS = 44; const val ROAR_BIG = 45; const val STEP_SAND = 46
    const val STEP_SNOW = 47; const val STEP_WOOD = 48; const val STEP_METAL = 49; const val STEP_WET = 50; const val EQUIP = 51; const val DRAW = 52; const val CHOP = 53; const val MINE = 54
    const val DIG = 55; const val RUSTLE = 56; const val WOOD_BREAK = 57; const val ROCK_BREAK = 58; const val TIMBER = 59; const val TREEFALL = 60; const val THUD = 61; const val STONES = 62
    const val FIRE = 63; const val ICE = 64; const val HEAL = 65; const val PORTAL = 66; const val WARD = 67; const val WARP = 68; const val LAUNCH = 69; const val THRUST = 70
    const val LASER = 71; const val LASER_BIG = 72; const val LASER_FOE = 73; const val EXPLODE = 74; const val BOOM = 75; const val CANNON = 76; const val SCI_DOOR = 77; const val COMPUTER = 78
    const val ALARM = 79; const val PAGE = 80; const val BOOK = 81; const val MAP = 82; const val MENU_OPEN = 83; const val MENU_CLOSE = 84; const val OK = 85; const val NO = 86
    const val HAMMER = 87; const val ANVIL = 88; const val SAW = 89; const val STEAM = 90; const val DRILL = 91; const val WHISTLE = 92; const val BELL = 93; const val GONG = 94
    const val DRUMS = 95; const val CHEER = 96; const val HEARTS = 97; const val BABY = 98; const val GIGGLE = 99; const val CAT = 100; const val PURR = 101; const val DOG = 102
    const val WHINE = 103; const val WOLF = 104; const val HOWL = 105; const val BOAR = 106; const val BEAR = 107; const val SHEEP = 108; const val FOWL = 109; const val FROG = 110
    const val OWL = 111; const val CROW = 112; const val BIRD = 113; const val GULL = 114; const val ELK = 115; const val HORSE = 116; const val HISS = 117; const val BUG = 118
    const val WINGS = 119; const val GHOST = 120; const val GOBLIN = 121; const val BONES = 122; const val MONSTER = 123; const val SLIME = 124; const val ROBOT = 125; const val ALIEN = 126
    const val CUTE = 127; const val STOMP = 128; const val HUM = 129; const val CLOCK = 130; const val LAMP = 131; const val FUSE = 132; const val SONAR = 133; const val WHALE = 134; const val BUBBLES = 135; const val CREAK = 136
    /** The sound files are named after these, with a number for each of the ways it can sound. */
    val names = listOf("hit", "crit", "swing", "bow", "bolt", "hurt", "mob_die", "pickup", "break", "place", "chest", "cast", "level", "eat",
        "splash", "door", "urn", "roar", "step_soft", "step_hard", "block", "click", "zombie", "quest", "talk", "coins", "loot", "thunder", "chime", "buzz", "paddle",
        "slash", "clang", "metal", "place_wood", "place_stone", "place_glass", "chest_close", "fanfare", "victory", "drink", "pour", "door_close", "gate", "glass", "roar_big", "step_sand",
        "step_snow", "step_wood", "step_metal", "step_wet", "equip", "draw", "chop", "mine", "dig", "rustle", "wood_break", "rock_break", "timber", "treefall", "thud", "stones",
        "fire", "ice", "heal", "portal", "ward", "warp", "launch", "thrust", "laser", "laser_big", "laser_foe", "explode", "boom", "cannon", "sci_door", "computer",
        "alarm", "page", "book", "map", "menu_open", "menu_close", "ok", "no", "hammer", "anvil", "saw", "steam", "drill", "whistle", "bell", "gong",
        "drums", "cheer", "hearts", "baby", "giggle", "cat", "purr", "dog", "whine", "wolf", "howl", "boar", "bear", "sheep", "fowl", "frog",
        "owl", "crow", "bird", "gull", "elk", "horse", "hiss", "bug", "wings", "ghost", "goblin", "bones", "monster", "slime", "robot", "alien",
        "cute", "stomp", "hum", "clock", "lamp", "fuse", "sonar", "whale", "bubbles", "creak")
}

/** Everything the HUD needs, captured once per frame. */
class Hud(
    val hp: Int, val maxHp: Int, val hunger: Int, val thirst: Int, val warmth: Int, val mana: Int, val maxMana: Int, val air: Float,
    val timeText: String, val place: String, val target: String, val mining: Float,
    val selected: Int, val spell: Sigil?, val spellReady: Float, val dead: Boolean, val loading: Boolean,
    val sight: String?, val chart: String?, val level: Int, val xpFrac: Float, val underwater: Boolean, val daylight: Float,
    val messages: List<String>, val coords: String,
    val quest: String?, val questGoal: String?, val questPointer: String?, val tasks: List<String>,
    val attackLabel: String, val targetChampion: Boolean, val skillUps: Int,
    val talk: String?, val homeText: String?, val targetFrac: Float,
    val useLabel: String?, val item: Game.ItemAct?, val planTitle: String?, val planOk: Boolean, val planWhy: String, val townText: String?,
    val bossName: String?, val bossFrac: Float, val tip: String?, val areaText: String?, val camp: String? = null, val guide: Guide.Step? = null, val act: String? = null,
    val objective: Objective? = null, val sneaking: Boolean = false, val burst: Float = 0f, val burstName: String = "", val event: String? = null,
    val callName: String? = null, val dodgeReady: Boolean = true, val climbing: Boolean = false, val shield: Int = 0, val party: List<String> = emptyList(), val hidden: Boolean = true, val below: Boolean = false, val flying: Boolean = false, val shipCall: Boolean = false, val autopilot: String? = null, val gifts: String? = null,
    val space: SpaceHud? = null, val need: Track? = null, val skyQuest: String? = null, val breath: Float = -1f, val riding: Boolean = false, val skimCall: Boolean = false, val train: String? = null,
    val sea: SeaHud? = null, val subCall: Boolean = false, val sailCall: Boolean = false,
    /** The spells on your buttons, and how close each is to being ready; and what's on you at the moment, with the seconds left. */
    val spells: List<Pair<Sigil?, Float>> = emptyList(), val boons: List<Triple<String, Int, Long>> = emptyList(),
)

class Game(val homeSeed: Int) {
    /** The seed and the land of the world you're standing on. The first world's seed is [homeSeed]. */
    @Volatile var seed = homeSeed
    @Volatile var world = World(homeSeed)
    /** Where this game is kept; other worlds are kept beside it. */
    @Volatile var saveBase: java.io.File? = null
    val saveLock = Any(); /** One writer at a time. */ val fileLock = Any()
    /** Counts what's been added to the map, so that it's only written out when there's something new on it. */
    var mapWritten = -1; var mapFile = ""
    /** Every town of yours on this world but the one you're in, and the towns that were here before you. */
    val towns = Towns(this)
    val climb = Climb(this)
    /** Quarters, streets and highways; the families of your towns; and everything that wants an answer. */
    val roads = Roads(this)
    val kin = Kin(this)
    val wits = Wits(this)
    /** The worse things out there, and the other powers of the land. */
    val foes = Foes(this)
    val realms = Realms(this); val peoples = Peoples(this)
    /** The war for the sky, and the gates between worlds. */
    val stars = StarWar(this)
    /** What your people dig up, dam, burn and build with; and who else wants it. */
    val works = Works(this)
    val camps = Camps(this)
    /** Someone to show you how it's all done. */
    val tutor = Tutor(this)
    /** What your people do all day. */
    val chores = Chores(this)
    /** The deep water, what lives in it, and what you go out on it in. */
    val sea = Marine(this)
    /** Where you are on a map, wherever you really are. */
    val mapX get() = sea.mx; val mapZ get() = sea.mz
    val frontier = Frontier(this)
    val raiding get() = raidT >= 0f || raidActive || realms.field != null
    @Volatile var wantStars = false
    @Volatile var hurtFlashAsk = false
    val rnd = Random(seed * 31 + 7)
    val input = Input()
    private val actions = ConcurrentLinkedQueue<(Game) -> Unit>()
    fun post(a: (Game) -> Unit) { actions.add(a) }
    /** Everything that's been asked for, now rather than next time round. */
    internal fun runPosted() { while (true) (actions.poll() ?: break)(this) }

    /** Below-ground guidance, ladders, Threadburst and the ravens' letters. */
    val delve = Delve(this); val burst = Burst(this); val events = Events(this)

    // ---- player
    val player = Body(0.5f, 60f, 0.5f, 0.3f, 1.8f).also { it.rounds = true }
    var hp = 100f; var hunger = 100f; var thirst = 100f; var warmth = 100f; var mana = 40f; var air = 10f
    var level = 1; var xp = 0
    val maxHp get() = 100 + (level - 1) * 5 + gs.maxHp.toInt() + (if (perk(Skill.GUARD, 5)) 15 else 0)
    val maxMana get() = 40 + (level - 1) * 8 + gs.mana.toInt() + (if (perk(Skill.SORCERY, 5)) 10 else 0)
    val inv = Inventory(32, 8)
    // ---- equipment and skills
    val equip = IntArray(Slot.COUNT); val equipMeta = IntArray(Slot.COUNT); val equipWear = IntArray(Slot.COUNT)
    val armor get() = equip[Slot.BODY]
    @Volatile var gs = GearStats()
    val skillXp = IntArray(Skill.entries.size)
    @Volatile var skillUps = 0                 // skill levels gained, for the HUD badge
    private var secondWindCd = 0f
    val opened = ConcurrentHashMap.newKeySet<Long>()        // chests whose loot has been decided
    val cachesKnown = ConcurrentHashMap.newKeySet<Long>()   // caches seen or revealed
    val drops = CopyOnWriteArrayList<Drop>()
    private var discoverTimer = 0f
    // ---- home, people, difficulty
    @Volatile var difficulty = 1
    var hasHome = false; var homeX = 0; var homeY = 0; var homeZ = 0
    val npcs = CopyOnWriteArrayList<Npc>()          // people who live at your Hearth
    @Volatile var dialog: Dialog? = null
    var talkMob: Mob? = null
    private val buildJobs = java.util.ArrayDeque<IntArray>()
    private var buildTimer = 0f
    private var crowd = 0
    private var peopleTimer = 0f
    var blessT = 0f
    var lampNight = -1
    val pops = CopyOnWriteArrayList<Pop>()
    @Volatile var popScreen: List<PopScreen> = emptyList()
    @Volatile var signScreen: List<SignScreen> = emptyList()
    val sounds = ConcurrentLinkedQueue<SoundEvent>()
    private var stepAcc = 0f
    private var scrambleT = 0f
    private var wasInWater = false
    val stockpile: Inventory get() {
        val want = 18 + 18 * buildings.count { it.plan == Plan.STOREHOUSE && it.done }
        val cur = chests[HOME_KEY]
        if (cur != null && cur.size >= want) return cur
        val inv = Inventory(want)
        if (cur != null) for (i in 0 until cur.size) { inv.ids[i] = cur.ids[i]; inv.counts[i] = cur.counts[i]; inv.wear[i] = cur.wear[i]; inv.meta[i] = cur.meta[i] }
        chests[HOME_KEY] = inv
        return inv
    }
    // ---- settlement
    val buildings = CopyOnWriteArrayList<Building>()
    @Volatile var planMode: Plan? = null
    @Volatile var planRot = 0
    var planX = 0; var planY = 0; var planZ = 0; var planOk = false; var planWhy = ""
    var ghostX = 0; var ghostY = -999; var ghostZ = 0
    private var lastLevel = -1
    // ---- dungeons, raids, tips
    val bossesDown = ConcurrentHashMap.newKeySet<Long>()
    var dungeon: com.spyderrex.sigilwild.engine.Dungeon? = null
    private var dungeonTimer = 0f
    var graceT = 0f
    /** The ground jumping under you: seconds of it left. */
    var shake = 0f
    var raidT = -1f; var raidActive = false; private var raidDay = -1; var raidsWon = 0
    val tipsShown = ConcurrentHashMap.newKeySet<String>()
    @Volatile var tipNow: String? = null
    @Volatile var tipsOn = true
    @Volatile var craftStation = -1
    private var lastDeathX = 0f; private var lastDeathZ = 0f; private var deathsHere = 0
    // ---- the underground map and pins
    val explored = ConcurrentHashMap.newKeySet<Long>()
    @Volatile var underground = false
    private var underT = 0f
    @Volatile var exitX = 0f; @Volatile var exitZ = 0f; @Volatile var exitName: String? = null
    @Volatile var questTarget: FloatArray? = null
    // ---- seasons and weather
    val season get() = (day / Seasons.DAYS) % 4
    @Volatile var weather = Weather.CLEAR
    @Volatile var weatherAmt = 0f
    @Volatile var flash = 0f
    @Volatile var seasonTints = floatArrayOf(1f, 1f, 1f, 1f, 1f, 1f, 0f)
    private var weatherT = 90f
    /** The Weather Spire obliges. */
    fun askWeather(w: Int) { weather = w; weatherT = if (w == Weather.CLEAR) 1400f else 420f; for (k in 0 until 24) particles.add(Particle(player.x + rnd.nextFloat() * 4 - 2, player.y + rnd.nextFloat() * 2, player.z + rnd.nextFloat() * 4 - 2, 0f, 4f + rnd.nextFloat() * 5f, 0f, 1.6f, 0xFFBFE8FF.toInt(), 0.1f, -1f, true)); sound(if (w == Weather.STORM) Sfx.THUNDER else Sfx.CHIME); say(when (w) { Weather.CLEAR -> "The clouds step back, one at a time, and apologize."; Weather.RAIN -> "It begins to rain, politely."; Weather.SNOW -> "One flake, and then all of them."; Weather.STORM -> "Somewhere above you, something large clears its throat."; else -> "The edges of everything go soft." }) }
    private var thunderT = 8f; private var thunderDelay = -1f
    var exposed = false
    private var bioX = Int.MIN_VALUE; private var bioZ = 0; private var bioOf = 0; @Volatile private var bioIs = 0
    /** The kind of land you stand on, looked up only when you step onto another block. */
    fun landHere(): Int {
        val x = floor(player.x).toInt(); val z = floor(player.z).toInt(); val w = System.identityHashCode(world.gen)
        if (x != bioX || z != bioZ || w != bioOf) { bioIs = world.gen.biome(x, z); bioX = x; bioZ = z; bioOf = w }
        return bioIs
    }
    /** Weather where you stand: deserts stay dry, cold places get snow instead of rain. */
    fun localWeather(): Int {
        val bio = landHere()
        return when {
            weather == Weather.CLEAR || weather == Weather.FOG -> if (weather == Weather.FOG && bio == Biome.DESERT) Weather.CLEAR else weather
            bio == Biome.DESERT || bio == Biome.ASHLANDS -> Weather.CLEAR
            (bio == Biome.TUNDRA || (bio == Biome.PEAKS && player.y > 58) || season == 3) && weather == Weather.RAIN -> Weather.SNOW
            weather == Weather.SNOW && season != 3 && bio != Biome.TUNDRA && bio != Biome.PEAKS -> Weather.RAIN
            else -> weather
        }
    }

    private fun stepWeather(dt: Float) {
        if (worlds.away) { weather = Weather.CLEAR; weatherAmt = 0f; rain.step(dt, Weather.CLEAR, 0f); exposed = world.surfaceY(floor(player.x).toInt(), floor(player.z).toInt()) <= floor(player.y).toInt(); worlds.planet?.let { w -> seasonTints = floatArrayOf(w.leaf[0], w.leaf[1], w.leaf[2], w.plant[0], w.plant[1], w.plant[2], 0f) }; return }
        weatherT -= dt
        if (weatherT <= 0f) {
            val r = rnd.nextFloat()
            val was = weather
            weather = if (was != Weather.CLEAR && rnd.nextFloat() < 0.85f) Weather.CLEAR else when (season) {
                0 -> when { r < 0.62f -> Weather.CLEAR; r < 0.85f -> Weather.RAIN; r < 0.92f -> Weather.STORM; else -> Weather.FOG }
                1 -> when { r < 0.78f -> Weather.CLEAR; r < 0.88f -> Weather.RAIN; r < 0.96f -> Weather.STORM; else -> Weather.FOG }
                2 -> when { r < 0.6f -> Weather.CLEAR; r < 0.8f -> Weather.RAIN; r < 0.86f -> Weather.STORM; else -> Weather.FOG }
                else -> when { r < 0.6f -> Weather.CLEAR; r < 0.88f -> Weather.SNOW; else -> Weather.FOG }
            }
            // long, settled spells: fair weather lasts most of a day, a shower or storm a few minutes
            weatherT = if (weather == Weather.CLEAR) 900f + rnd.nextFloat() * 1200f else 240f + rnd.nextFloat() * 300f
            val local = localWeather()
            if (local != Weather.CLEAR) say(when (local) { Weather.RAIN -> "Rain begins to fall."; Weather.STORM -> "A storm rolls in. Thunder mutters in the hills."; Weather.SNOW -> "Snow drifts down."; else -> "A fog creeps over the land." })
        }
        val local = localWeather()
        val target = if (local == Weather.CLEAR) 0f else 1f
        weatherAmt += (target - weatherAmt) * min(1f, dt / 6f)
        val px = floor(player.x).toInt(); val pz = floor(player.z).toInt()
        exposed = world.surfaceY(px, pz) <= floor(player.y).toInt()
        rain.step(dt, local, weatherAmt)
        // thunder and lightning
        if (flash > 0f) flash -= dt * 3f
        if (local == Weather.STORM && weatherAmt > 0.5f) {
            thunderT -= dt
            if (thunderT <= 0f) {
                thunderT = 7f + rnd.nextFloat() * 14f
                flash = 1f
                val a = rnd.nextFloat() * 6.283f; val d = 18f + rnd.nextFloat() * 30f
                val lx = player.x + cos(a) * d; val lz = player.z + sin(a) * d; val ly = world.surfaceY(floor(lx).toInt(), floor(lz).toInt()) + 1f
                for (k in 0 until 40) particles.add(Particle(lx + rnd.nextFloat() * 0.6f - 0.3f, ly + k * 0.6f, lz + rnd.nextFloat() * 0.6f - 0.3f, 0f, 0f, 0f, 0.35f, 0xFFF0F4FF.toInt(), 0.12f, 0f, true))
                glows.add(Glow(lx, ly + 2f, lz, 1.4f, 1.4f, 1.6f, 1f, 14f))
                thunderDelay = d / 60f
            }
        }
        if (thunderDelay >= 0f) { thunderDelay -= dt; if (thunderDelay < 0f) sounds.add(SoundEvent(Sfx.THUNDER, 0.9f, 0.85f + rnd.nextFloat() * 0.3f)) }
        // seasonal color
        val sn = season; val f = ((day % Seasons.DAYS) + time) / Seasons.DAYS   // progress through the season
        val leaf = when (sn) { 0 -> floatArrayOf(0.95f, 1.08f, 0.9f); 1 -> floatArrayOf(1f, 1f, 1f); 2 -> lerp3(floatArrayOf(1f, 1f, 1f), floatArrayOf(1.55f, 0.82f, 0.38f), min(1f, f * 2f)); else -> floatArrayOf(0.8f, 0.82f, 0.85f) }
        val grass = when (sn) { 0 -> floatArrayOf(0.95f, 1.08f, 0.92f); 1 -> floatArrayOf(1.05f, 1.02f, 0.85f); 2 -> floatArrayOf(1.12f, 0.95f, 0.66f); else -> floatArrayOf(0.88f, 0.9f, 0.88f) }
        val snowCover = if (sn == 3) min(1f, f * 3f) * 0.85f else 0f
        seasonTints = floatArrayOf(leaf[0], leaf[1], leaf[2], grass[0], grass[1], grass[2], snowCover)
    }
    private fun lerp3(a: FloatArray, b: FloatArray, t: Float) = floatArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)
    @Volatile var hasPin = false; @Volatile var pinX = 0f; @Volatile var pinZ = 0f
    private var exploreTimer = 0f
    fun exploredKey(x: Int, y: Int, z: Int) = pack(x shr 1, y shr 2, z shr 1)
    fun isExplored(x: Int, y: Int, z: Int) = explored.contains(exploredKey(x, y, z))

    /** Below the land itself, not just under a roof, an arch or a bridge somebody built. */
    fun buried(x: Int, z: Int, by: Float) = worlds.away || player.y < world.gen.height(x, z) + 1 - by
    /** Remembers the passages around you underground, and where the way out is. */
    private fun explore(dt: Float) {
        exploreTimer -= dt
        if (exploreTimer > 0f) return
        exploreTimer = 0.25f
        val px = floor(player.x).toInt(); val py = floor(player.y + 0.1f).toInt(); val pz = floor(player.z).toInt()
        val dg = com.spyderrex.sigilwild.engine.Dungeon.at(seed, px, pz, world.gen)?.takeIf { it.inside(player.x, player.y, player.z) || (player.y < it.surface - 3 && abs(px - it.ex) <= 3 && abs(pz - it.ez) <= 3) }
        val sn = Sanctum.near(seed, px, pz)?.takeIf { player.y < Sanctum.FY + 6 }
        // passing under a hole in the roof doesn't make it the open air: it takes a moment, or daylight at the height of the grass
        val under = !indoors.on && player.y < world.surfaceY(px, pz) - 4 && buried(px, pz, 1f)
        if (under) underT = 2f else if (indoors.on) underT = 0f else underT -= 0.25f
        underground = dg != null || sn != null || under || underT > 0f && (if (worlds.away) player.y < world.surfaceY(px, pz) - 1 else player.y < world.gen.height(px, pz) - 3)
        when {
            sea.layer > 0 -> { underground = true; exitName = null; return }
            deep.active -> { val u = deep.floor!!.upGate(); underground = true; exitX = u[0] + 0.5f; exitZ = u[2] + 0.5f; exitName = "Way up" }
            dg != null -> { exitX = dg.ex + 0.5f; exitZ = dg.ez + 0.5f; exitName = "Exit ladder" }
            sn != null -> { exitX = sn.shaftX0 + 1.5f; exitZ = sn.shaftZ0 + 2.5f; exitName = "Ladder up" }
            else -> { val q = caves.here; if (q != null) { exitX = q.mx + 0.5f; exitZ = q.mz + 0.5f; exitName = "Way out" } else exitName = null }
        }
        if (!underground) return
        if (explored.size > 400_000) explored.clear()
        for (dz in -7..7) for (dx in -7..7) if (dx * dx + dz * dz <= 49) {
            explored.add(exploredKey(px + dx, py, pz + dz))
        }
    }
    fun tip(key: String, text: String) { if (meanwhile.on) return; if (tipsOn && !tutor.on && tipsShown.add(key)) { if (fighting) say(text) else tipNow = text } }
    /** Something's coming at you: this is no time for a card in the middle of the screen. */
    @Volatile var fighting = false; private set
    private var foughtT = 0f
    fun townName() = towns.name.ifEmpty { Settlement.name(seed + homeX * 31 + homeZ) }
    /** Who lives in this town (friends on the road with you count; friends from your other towns don't). */
    /** What's standing here and who lives here: counted once, and good until something changes. */
    class Census(val frame: Int, val stir: Int, val built: Int, val folk: Int, val x: Int, val z: Int, val home: Boolean, val best: Int, val done: IntArray, val pop: Int, val beds: Int) { var level = -9 }
    @Volatile private var counted: Census? = null; private var frameNo = 0
    /** Bumped when a building is finished, or a different town is in hand. */
    @Volatile var stir = 0
    fun census(): Census {
        val c = counted; if (c != null && c.frame == frameNo && c.stir == stir && c.built == buildings.size && c.folk == npcs.size && c.x == homeX && c.z == homeZ && c.home == hasHome && c.best == towns.best) return c
        val d = IntArray(Plan.entries.size); var beds = 2; for (b in buildings) if (b.done) { d[b.plan.ordinal]++; beds += b.plan.housing }; var k = 0; for (n in npcs) if (n.home == 0L) k++
        return Census(frameNo, stir, buildings.size, npcs.size, homeX, homeZ, hasHome, towns.best, d, k, beds).also { counted = it }
    }
    fun standing(p: Plan) = census().done[p.ordinal]
    fun pop() = census().pop
    /** A different town is in hand now: nothing remembered about the last one holds. */
    fun townMoved() { stir++; storesAt = 0L; lastLevel = Settlement.level(this) }
    fun safeRadius() = 30f + 12f * standing(Plan.WATCHTOWER) + (if (standing(Plan.SPIRE) > 0) 60f else 0f)
    fun townRadius() = min(190f, 48f + 16f * max(0, Settlement.level(this)) + 12f * standing(Plan.WATCHTOWER))
    fun housing() = census().beds
    /** In camp (near your Hearth), or beside a chest anywhere: storage you can craft and build from without carrying it. */
    fun atCamp() = hasHome && dist2(player.x, player.z, homeX + 0.5f, homeZ + 0.5f) < max(48f, townRadius()).let { it * it }
    private var storesCache: List<Inventory> = emptyList(); private var storesAt = 0L; private var storesN = -1
    fun campStores(): List<Inventory> {
        val now = System.nanoTime()
        if (now - storesAt < 300_000_000L && storesN == chests.size + marks.size) return storesCache
        storesN = chests.size + marks.size
        val out = ArrayList<Inventory>()
        val home = atCamp()
        if (hasHome && home) out.add(stockpile)
        val r = max(48f, townRadius())
        for ((k, c) in chests) {
            if (k == HOME_KEY || k == HOLD_KEY || k == ARMORY_KEY) continue
            val (x, _, z) = unpack(k)
            if (opened.contains(k) && Caches.at(world.gen, x, unpack(k).second, z) != null && !marks.containsKey(k)) continue   // a looted cache out in the wild isn't yours
            val near = dist2(x + 0.5f, z + 0.5f, player.x, player.z) < 100f
            val inCamp = home && dist2(x + 0.5f, z + 0.5f, homeX + 0.5f, homeZ + 0.5f) < r * r && marks.containsKey(k)
            if (near || inCamp) out.add(c)
        }
        // the ship's hold counts when it stands beside you, or in your camp
        if (voyage.parkedHere && (dist2(voyage.x, voyage.z, player.x, player.z) < 144f || home && (dist2(voyage.x, voyage.z, homeX + 0.5f, homeZ + 0.5f) < r * r || voyage.onPad()))) out.add(voyage.hold)
        if (home && army.built()) out.add(army.racks)
        // and the Yard, where everything from the mines goes
        if (home && works.here) out.add(works.yard)
        // towns joined by wagon road share what they have
        if (home) for (t in towns.linked()) out.add(t.stock)
        storesCache = out; storesAt = now
        return out
    }
    /** The stores you can put things into from here (not the ones a wagon ride away). */
    fun localStores(): List<Inventory> { val far = towns.linked().map { it.stock }; return campStores().filter { c -> c !== works.yard && far.none { it === c } } }
    /** Everything you can use right now: your pack plus camp storage. */
    fun craftHave(id: Int) = inv.count(id) + campStores().sumOf { it.count(id) }
    fun have(id: Int) = inv.count(id) + (if (hasHome) stockpile.count(id) else 0) + campStores().filter { it !== stockpile }.sumOf { it.count(id) }
    fun canAfford(cost: List<Pair<Int, Int>>) = cost.all { have(it.first) >= it.second }
    private fun payFromAll(cost: List<Pair<Int, Int>>) {
        for ((id, n0) in cost) {
            var n = n0
            val fromPack = min(inv.count(id), n); inv.remove(id, fromPack); n -= fromPack
            if (n > 0 && hasHome) { val k = min(stockpile.count(id), n); stockpile.remove(id, k); n -= k }
            for (c in campStores()) { if (n <= 0) break; if (c === stockpile) continue; val k = min(c.count(id), n); c.remove(id, k); n -= k }
        }
    }
    /** Take n of an item for crafting: pack first, then camp storage. */
    fun takeForCraft(id: Int, n0: Int) {
        var n = n0
        val k0 = min(inv.count(id), n); inv.remove(id, k0); n -= k0
        for (c in campStores()) { if (n <= 0) break; val k = min(c.count(id), n); c.remove(id, k); n -= k }
    }

    /** The music, the sounds of the place, and everybody's voices. */
    val score = Score(this)

    fun applyDifficulty() { val k = rule; Mob.hpMul = k.hp; Mob.dmgMul = k.dmg; Mob.tellMul = k.tell; Mob.eyeMul = k.eye }
    /** Changed your mind? It takes hold at once: go gentler, and whatever was after you thinks better of it. */
    fun turnTo(d: Int) { val was = difficulty; difficulty = d.coerceIn(0, 3); applyDifficulty(); if (difficulty == 0) mobs.removeIf { it.type.hostile && !it.type.boss && it.side == 0 && it.fin == null && it.quarry == 0L } else if (difficulty < was) for (m in mobs) if (m.type.hostile && !m.dead && m.fin == null) m.hp = min(m.hp, max(1, (m.maxHp * rule.hp / Difficulty.of(was).hp).toInt()))
        say("Difficulty: ${rule.name}. ${rule.short}") }

    fun pop(x: Float, y: Float, z: Float, text: String, color: Int) { pops.add(Pop(x, y, z, text, color)); while (pops.size > 24) pops.removeAt(0) }
    fun sound(id: Int, x: Float = player.x, z: Float = player.z, pitch: Float = 1f, loud: Float = 1f) {
        if (meanwhile.on) return
        val d = sqrt(dist2(x, z, player.x, player.z))
        val v = (1f - d / 28f).coerceIn(0f, 1f) * loud
        // off to one side of you, it's in that ear
        val pan = if (d < 1.2f) 0f else ((x - player.x) * -sin(camYaw) + (z - player.z) * cos(camYaw)) / d * min(1f, d / 6f) * 0.75f
        if (v > 0.02f && sounds.size < 32) sounds.add(SoundEvent(id, v, pitch * (0.94f + rnd.nextFloat() * 0.12f), pan))
    }
    /** Which slot of the pack your hand holds, or -1 for an empty hand. It follows the item, not the slot. */
    var selected: Int
        get() = handSlot
        set(v) { handSlot = if (v in 0 until inv.size && inv.counts[v] > 0) v else -1; handId = if (handSlot >= 0) inv.ids[handSlot] else 0 }
    @Volatile private var handSlot = -1
    @Volatile private var handId = 0
    var spawnX = 0f; var spawnY = 60f; var spawnZ = 0f
    @Volatile var dead = false
    var deathTimer = 0f
    val ranks = IntArray(Sigil.entries.size)       // 0 = unknown
    @Volatile var spell = -1
    val arcana = Arcana(this); @Volatile var wantSpells = false
    var wispT = 0f; var wardT = 0f; var wardX = 0f; var wardZ = 0f; var sightT = 0f
    var sightText: String? = null
    var slowT = 0f
    var eatCd = 0f

    // ---- camera
    var camYaw = 0f; var camPitch = -0.25f
    @Volatile var camDist = 4.2f
    @Volatile var firstPerson = false
    /** 0 = your chosen view; up to 1 = pulled far back, looking down on the land. Pinch to change. */
    @Volatile var camZoom = 0f
    /** How far the camera actually sits behind you this frame (for fog and the far plane). */
    @Volatile var camBack = 0f
    val fpView get() = firstPerson && camZoom < 0.02f
    /** Underground and pulled back, everything above your head is cut away so you can see the rooms around you. */
    val cutY: Float get() = if (indoors.k > 0.02f) indoors.cut else if (underground && camZoom > 0.1f && sea.layer == 0) player.y + 2.7f else 1e6f
    /** The view's been lifted over the roof of what you're diving in, so there's no need to leave her out of it. */
    @Volatile var overRoof = false
    val zoomDist get() = camDist + camZoom * camZoom * 42f + (if (sea.diving) Craft3.cam[sea.sub.k] else if (sea.sailing) Ship3.cam[sea.ship.mark] else if (aloft) craft.kind.cam else if (rail.riding) rail.cam else 0f)
    @Volatile var lookSpeed = 1f
    val camPos = FloatArray(3); val camDir = FloatArray(3)
    private var camD = -1f; private var camMax = 0f

    // ---- world state
    var time = 0.04f               // 0 sunrise, .25 noon, .5 sunset, .75 midnight
    var day = 1
    val dayLength = 1200f
    val mobs = CopyOnWriteArrayList<Mob>()
    val projectiles = ArrayList<Projectile>()
    val particles = ArrayList<Particle>()
    val glows = ArrayList<Glow>()
    val solved = ConcurrentHashMap.newKeySet<Long>()
    val runeProgress = HashMap<Long, Int>()
    val tablets = CopyOnWriteArrayList<Int>()            // fragment indices in the order read
    val tabletBySanctum = ConcurrentHashMap<Long, Int>()
    val riddlesRead = ConcurrentHashMap<Long, String>()
    val chests = ConcurrentHashMap<Long, Inventory>()
    private var gearPity = 0
    val lights = ConcurrentHashMap.newKeySet<Long>()     // player-placed light sources
    /** The ones near you, unpacked as x, y, z: looked up again a few times a second rather than for every creature and spark. */
    var litNear = IntArray(0); private set
    var litCount = 0; private set
    private var litT = 0f; private var litSize = -1
    fun gatherLights(dt: Float) {
        litT -= dt; val sz = lights.size; if (litT > 0f && sz == litSize) return
        litT = 0.3f; litSize = sz; var n = 0; val px = floor(player.x).toInt(); val pz = floor(player.z).toInt()
        for (k in lights) {
            val x = upX(k); val z = upZ(k); if (abs(x - px) > 44 || abs(z - pz) > 44) continue
            if (n * 3 + 3 > litNear.size) litNear = litNear.copyOf(maxOf(48, litNear.size * 2))
            litNear[n * 3] = x; litNear[n * 3 + 1] = upY(k); litNear[n * 3 + 2] = z; n++
        }
        litCount = n
    }
    val biomesSeen = ConcurrentHashMap.newKeySet<Int>()
    val messages = CopyOnWriteArrayList<Message>()
    /** The map of everywhere you've been on this world. */
    val chart = com.spyderrex.sigilwild.engine.Chart()
    @Volatile var openChest: Long = Long.MIN_VALUE
    /** What's inside whatever is open: a chest, the stockpile, or your ship's hold. */
    fun openBox(): Inventory? = if (openChest == HOLD_KEY) voyage.hold else chests[openChest]
    @Volatile var paused = false
    @Volatile var started = false
    @Volatile var hud: Hud? = null
    @Volatile var saveRequested = false
    @Volatile var introSeen = false

    // quests and counters
    val stats = ConcurrentHashMap<String, Int>()
    /** What goes on while the game is shut. */
    val meanwhile = Meanwhile(this)
    val ahead = Ahead(this)
    /** Everything stops, and nothing's drawn, while the days you missed go by. */
    @Volatile var held = false
    /** Carts on the road between your towns. */
    val envoys = Envoys(this)
    val caves = Caves(this)
    val falls = Falls(this); val hazards = Hazards(this); val nightfolk = Nightfolk(this); val guardians = Guardians(this); val nights = Nights(this); val trials = Trials(this)
    val rule get() = Difficulty.of(difficulty)
    val deep = Deep(this); val sky = Sky(this); val skim = Sky(this, Craft.SKIMMER); val travel = Travel(this); val timber = Timber(this); val army = Army(this); val love = Love(this); val riders = Riders(this); val together = Together(this); val colonies = Colonies(this); val ships = Skyships(this); val neighbors = Neighbors(this); val townlife = Townlife(this); val biz = Business(this); val rail = Rail(this)
    /** In the air, on whichever of them. */
    val flying get() = sky.flying || skim.flying
    /** At the wheel of something: in the air, on the sea, or a long way under it. */
    val aloft get() = flying || sea.aboard
    val craft get() = if (skim.flying) skim else sky
    private fun ground() { sky.drop(); skim.drop(); rail.stop(); sea.drop() }
     val signs = Signs(this)
    /** The far hills against the sky, and whether there's any sky to see. */
    val skyline = Skyline(this)
    /** The plan of whichever town you're in, and the way through its streets. */
    val city = CityMap(this); val way = Way(this)
    /** What happens to the view, and to doors, when you go indoors. */
    val indoors = Indoors(this)
    /** Says what you've bought and sold. */
    val deals = Deals(this)
    val voyage = Voyage(this); val worlds = Worlds(this); val space = Space(this); val folk = Folk(this); val wild = Wild(this); val picture = Picture(this); val rain = Rain(this); val needs = Needs(this); val making = Making(this)
    fun dayMul() = worlds.planet?.dayMul ?: 1f
    /** Blessings of the worlds whose Hearts you've woken. */
    fun gift(k: com.spyderrex.sigilwild.engine.WorldKind) = min(3, stat("gift_${k.name}"))
    fun clearJobs() = buildJobs.clear()
    /** Every unfinished building here is picked up again, in the style of its town. */
    fun reworkAll() { buildJobs.clear(); for (i in buildings.indices) if (!buildings[i].done) resumeBuilding(i) }
    @Volatile var questIndex = 0
    val tasks = CopyOnWriteArrayList<Task>()
    var taskDay = 0
    var tasksDone = 0
    fun stat(k: String) = stats[k] ?: 0
    fun bump(k: String, n: Int = 1) { stats.merge(k, n, Int::plus) }
    private var questTimer = 0f
    // fishing
    var fishT = 0f; var fishX = 0f; var fishY = 0f; var fishZ = 0f
    private var emberTimer = 0f

    // targeting
    val ray = RayHit()
    var targetMob: Mob? = null
    var rangedMob: Mob? = null
    var mineX = 0; var mineY = -999; var mineZ = 0; var mineT = 0f; private var strikeT = 0f
    var attackCd = 0f
    private var spawnTimer = 0f
    private var mapTimer = 0f
    private var autosave = 0f
    private var regen = 0f
    internal var blockColors: IntArray = IntArray(256)

    init {
        roads.mind(world); caves.mind(world)
        val atlas = Atlas.build()
        for (b in B.defs) if (b != null) blockColors[b.id] = Atlas.average(atlas, b.top)
    }

    fun newGame() {
        val sp = world.gen.spawnPoint()
        player.x = sp[0] + 0.5f; player.y = sp[1].toFloat() + 0.5f; player.z = sp[2] + 0.5f
        spawnX = player.x; spawnY = player.y; spawnZ = player.z
        stats["peoples"] = 1; com.spyderrex.sigilwild.engine.Cosmos.remember(emptySet())
        sea.settle(false)      // the seas here are where they'll always be, whatever gets built beside them
        // face the home sanctum's stair
        val s = Sanctum.of(seed, 0, 0)!!
        camYaw = atan2((s.shaftZ0 + 2.5f) - player.z, (s.shaftX0 + 2.5f) - player.x)
        player.yaw = camYaw
        inv.add(I.SKIN_FULL, 1); inv.add(I.DUSKBERRY, 4)
        giveStarterKit()
        hero.kit(this)
        stockQuick()
        say("You wake by a cold hearth. Your chest holds a single thread of light.")
        say("Something old waits beneath the mossy pillars ahead.")
    }

    /** A traveler's bundle: enough to survive the first nights. Old saves get one too. */
    fun giveStarterKit() {
        val sr = Random(seed)
        if (equip[Slot.WEAPON] == 0) { equip[Slot.WEAPON] = I.STONE_SWORD; equipMeta[Slot.WEAPON] = Gear.pack(0, 0, 0, sr.nextInt(256)) } else inv.add(I.STONE_SWORD, 1, Gear.pack(0, 0, 0, sr.nextInt(256)))
        if (equip[Slot.HEAD] == 0) { equip[Slot.HEAD] = I.HIDE_CAP; equipMeta[Slot.HEAD] = Gear.pack(0, 0, 0, sr.nextInt(256)) } else inv.add(I.HIDE_CAP, 1, Gear.pack(0, 0, 0, sr.nextInt(256)))
        if (equip[Slot.BODY] == 0) { equip[Slot.BODY] = I.HIDE_ARMOR; equipMeta[Slot.BODY] = Gear.pack(0, 0, 0, sr.nextInt(256)) } else inv.add(I.HIDE_ARMOR, 1, Gear.pack(0, 0, 0, sr.nextInt(256)))
        if (equip[Slot.FEET] == 0) { equip[Slot.FEET] = I.HIDE_BOOTS; equipMeta[Slot.FEET] = Gear.pack(0, 0, 0, sr.nextInt(256)) } else inv.add(I.HIDE_BOOTS, 1, Gear.pack(0, 0, 0, sr.nextInt(256)))
        if (equip[Slot.SHIELD] == 0) { equip[Slot.SHIELD] = I.BUCKLER; equipMeta[Slot.SHIELD] = Gear.pack(0, 0, 0, sr.nextInt(256)) } else inv.add(I.BUCKLER, 1, Gear.pack(0, 0, 0, sr.nextInt(256)))
        inv.add(I.BOW, 1, Gear.pack(0, 0, 0, sr.nextInt(256))); inv.add(I.ARROW, 16); inv.add(I.FLINT_KNIFE, 1, Gear.pack(0, 0, 0, sr.nextInt(256)))
        inv.add(B.TORCH, 8); inv.add(B.CAMPFIRE, 1); inv.add(I.COOKED_FISH, 3)
        refreshGear()
        say("Beside you lies a traveler's bundle: a stone blade, hide gear, a bow, torches and a campfire. Open Pack and Character to see it.")
    }

    /** What's been said and read lately, to look over again. */
    class Line(val day: Int, val at: String, val text: String, val read: Boolean)
    val log = java.util.concurrent.ConcurrentLinkedDeque<Line>(); private var logN = 0
    private fun clock(): String { val h = (time * 24 + 6) % 24; return "%02d:%02d".format(h.toInt(), ((h - h.toInt()) * 60).toInt()) }
    fun remember(t: String, read: Boolean = false) { if (t.isBlank() || log.peekLast()?.text == t) return; log.addLast(Line(day, clock(), t, read)); if (++logN > 160) { log.pollFirst(); logN-- } }
    var hush = false
    fun say(t: String) { if (meanwhile.on) { meanwhile.hear(t); return }; if (hush && t.startsWith("+")) return; if (!t.startsWith("+")) remember(t)
         messages.add(Message(t, System.currentTimeMillis())); while (messages.size > 6) messages.removeAt(0) }

    val daylight: Float get() { val s = sin((time * 2 * PI).toFloat()); return ((s + 0.12f) / 0.4f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) } }
    val isNight get() = daylight < 0.25f

    /** What is in your hand (0: nothing). When a stack runs out or moves, the hand finds the next one of the same thing. */
    fun hotbarItem(): Int {
        val id = handId; if (id == 0) return 0
        val s = handSlot
        if (s in 0 until inv.size && inv.counts[s] > 0 && inv.ids[s] == id) return id
        val o = (0 until inv.size).firstOrNull { inv.counts[it] > 0 && inv.ids[it] == id } ?: -1
        handSlot = o; if (o < 0) handId = 0
        return if (o < 0) 0 else id
    }
    fun wandPower(): Float = 1f + gs.power + skillLv(Skill.SORCERY) * 0.025f

    // ---- skills
    fun skillLv(s: Skill) = Skill.level(skillXp[s.ordinal])
    fun perk(s: Skill, lv: Int) = skillLv(s) >= lv
    fun train(s: Skill, n: Int) {
        val before = skillLv(s)
        skillXp[s.ordinal] += n
        val after = skillLv(s)
        if (after > before) {
            skillUps++
            say("${s.title} rises to ${after}.")
            s.perks.firstOrNull { it.first in (before + 1)..after }?.let { say("New perk: ${it.second}.") }
        }
    }

    /** The weapon you fight with: what you have equipped, or a weapon held in your hand. */
    fun weaponId(): Int = if (equip[Slot.WEAPON] != 0) equip[Slot.WEAPON] else hotbarItem().takeIf { I.def(it).slot == Slot.WEAPON } ?: 0
    private fun weaponMeta(): Int = if (equip[Slot.WEAPON] != 0) equipMeta[Slot.WEAPON] else inv.meta[selected.coerceAtLeast(0)]

    val hero = Hero()
    /** An older save: ask who they are when it loads. */
    @Volatile var needsHero = false
    val calling get() = hero.calling

    fun refreshGear() {
        val s = GearStats()
        hero.stats(s)
        for (k in 0 until Slot.COUNT) if (k != Slot.WEAPON && equip[k] != 0) Gear.addStats(equip[k], equipMeta[k], s)
        val w = weaponId()
        if (w != 0) Gear.addStats(w, weaponMeta(), s) else { s.damage = 3f; s.wclass = WClass.NONE; s.interval = WClass.interval[0]; s.reach = WClass.reach[0]; s.crit += WClass.critBase[0] }
        // every great thing you've put down has left its mark
        s.maxHp += 5f * guardians.marked; s.mana += 2f * guardians.marked
        // what the woken worlds have given you
        s.maxHp += 8f * worlds.healedCount
        s.damage *= 1f + 0.06f * gift(com.spyderrex.sigilwild.engine.WorldKind.EMBER); s.mana += 20f * gift(com.spyderrex.sigilwild.engine.WorldKind.CRYSTAL); s.crit += 0.04f * gift(com.spyderrex.sigilwild.engine.WorldKind.AXIOM)
        if (peoples.arts.isNotEmpty()) { if (peoples.knows(com.spyderrex.sigilwild.engine.Art.STONEBLOOD)) s.maxHp += 20f; if (peoples.knows(com.spyderrex.sigilwild.engine.Art.WIDEMIND)) s.mana += 25f; if (peoples.knows(com.spyderrex.sigilwild.engine.Art.LANCE) && (s.wclass == WClass.GUN || s.wclass == WClass.BOW || s.wclass == WClass.WAND)) s.damage *= 1.25f }
        if (deep.active) {
            // the Deep's gifts
            s.damage *= 1f + 0.15f * deep.boon(Boon.EMBER); s.armor += 3f * deep.boon(Boon.STONE); s.maxHp += 25f * deep.boon(Boon.THREAD); s.move += 0.07f * deep.boon(Boon.SWIFT)
            s.crit += 0.08f * deep.boon(Boon.EYE); s.lifesteal += 0.04f * deep.boon(Boon.THIRST); s.mana += 20f * deep.boon(Boon.WELL); s.power += 0.15f * deep.boon(Boon.WELL)
            repeat(deep.boon(Boon.ECHO)) { s.interval *= 0.92f }
        }
        gs = s
        Mob.tracker = perk(Skill.SURVIVAL, 10)
        Mob.stealth = (if (hero.calling == Calling.THREADRUNNER) 0.65f else 1f) * (if (sneaking) 0.4f else 1f) * (1f - 0.12f * gift(com.spyderrex.sigilwild.engine.WorldKind.WATCHER)) * arcana.unseen
    }

    // ================================================================= frame
    fun update(dtIn: Float) {
        var dt = dtIn.coerceAtMost(0.05f)
        // a breath of slow motion when a Threadburst goes off
        if (burst.cinema > 0f && !paused) { burst.cinema -= dt; dt *= 0.35f }
        while (!held) { val a = actions.poll() ?: break; try { a(this) } catch (e: Exception) { say("(${e.javaClass.simpleName})") } }
        if (held) return
        world.update(player.x, player.z); ahead.step(dt)
        frameDt = dt; frameNo++
        refreshGear()
        applyDifficulty()
        score.step(dt)
        if (space.active) {
            // between worlds: the land below waits
            if (!paused) { space.step(dt); if (space.active) riders.adrift(dt); frontier.step(dt); colonies.step(dt); ships.step(dt); time += dt / dayLength; if (time >= 1f) { time -= 1f; day++; say("Day $day.") }; questTimer -= dt; if (questTimer <= 0f) { questTimer = 0.5f; checkQuests() }; autosave += dt; if (autosave > 90f) { autosave = 0f; saveRequested = true } }
            if (space.active) { publishHud(dt); return }
        }
        if (!started) {
            if (world.readyAround(player.x, player.z, 1)) {
                started = true
                // if we start inside blocks, climb to the first open space above
                var guard = 0
                while (!player.free(world, player.x, player.y, player.z) && guard++ < Chunk.H) player.y = floor(player.y) + 1f
            }
            publishHud(dt); return
        }
        tutor.think(dt)
        if (paused) { publishHud(dt); return }
        // ---- look
        val (ldx, ldy) = input.takeLook()
        camYaw += ldx * 0.0055f * lookSpeed
        camPitch = (camPitch - ldy * 0.0045f * lookSpeed).coerceIn(-1.35f, 1.25f)

        if (dead) {
            deathTimer -= dt
            while (true) { input.taps.poll() ?: break }
            if (deathTimer <= 0f) respawn()
            updateCamera(); publishHud(dt); return
        }

        // ---- time
        val oldNight = isNight
        time += dt / (dayLength * dayMul()) * tutor.sun()
        if (time >= 1f) { time -= 1f; day++; say("Day $day.") }
        if (!oldNight && isNight) say("Night falls. The unraveled are walking.")

        // ---- movement
        var mx = input.moveX; var my = input.moveY
        // touching the stick takes back control from tap-to-act
        if (actKind != Act.NONE && mx * mx + my * my > 0.06f) cancelAct()
        actSteer(dt)?.let { mx = it[0]; my = it[1] }
        val mag = sqrt(mx * mx + my * my).coerceAtMost(1f)
        val sprint = mag > 0.93f && hunger > 10f
        var speed = (if (sprint) 6.4f else 4.3f) * mag
        speed *= (1f + gs.move).coerceIn(0.6f, 1.6f)
        // a good road under your feet
        if (player.onGround && roads.on(floor(player.x).toInt(), floor(player.z).toInt())) speed *= 1.18f
        // a light touch on the stick is a sneak: foes notice you from far less far away
        sneaking = mag in 0.06f..0.55f && player.onGround && mount == null && !aloft && actKind == Act.NONE && !player.inWater
        if (mount != null) speed *= 1.6f
        if (slowT > 0f) speed *= 0.5f
        speed *= arcana.haste
        if (player.inWater) speed *= if (hero.calling == Calling.TIDECALLER) 1.15f else if (sea.fins) 0.85f else 0.55f
        val fwX = cos(camYaw); val fwZ = sin(camYaw)
        val rtX = -sin(camYaw); val rtZ = cos(camYaw)
        val wantX = (fwX * my + rtX * mx) / max(mag, 0.001f) * speed
        val wantZ = (fwZ * my + rtZ * mx) / max(mag, 0.001f) * speed
        val accel = if (player.onGround) 14f else 4f
        player.vx += ((if (mag > 0.05f) wantX else 0f) - player.vx) * (accel * dt).coerceAtMost(1f)
        player.vz += ((if (mag > 0.05f) wantZ else 0f) - player.vz) * (accel * dt).coerceAtMost(1f)
        if (dodgeCd > 0f) dodgeCd -= dt
        if (dodgeT > 0f) { dodgeT -= dt; player.vx = dodgeX; player.vz = dodgeZ }
        if (delve.climbing) delve.stepClimb(dt, my, input.jump)
        else if (climb.on || climb.seeking) climb.step(dt, my, input.jump)
        else if (rail.riding) rail.ride(dt)
        else if (sea.diving) sea.drive(dt, wantX, wantZ, mag, input.jump, input.sink)
        else if (sea.sailing) sea.port.sail(dt, wantX, wantZ, mag)
        else if (aloft) { val k = craft; k.sink = input.sink; k.fly(dt, wantX, wantZ, mag, input.jump) }
        else if (riding == null) {
        val onLadder = world.get(floor(player.x).toInt(), floor(player.y + 0.2f).toInt(), floor(player.z).toInt()) == B.LADDER ||
            world.get(floor(player.x).toInt(), floor(player.y + 1.2f).toInt(), floor(player.z).toInt()) == B.LADDER
        if (climb.hand(dt, wantX, wantZ, mag, input.jump) && !onLadder) {
        } else if (onLadder) {
            player.vy = if (input.jump || my > 0.3f) 3.2f else if (my < -0.3f) -2.5f else -0.6f
        } else if (player.inWater) {
            // swimming floats you up; stand still to sink
            player.vy += ((if (input.sink) (if (sea.fins) -5f else -3.6f) else if (input.jump) (if (sea.fins) 5f else 3.5f) else if (sea.fins) (if (player.headInWater) 0f else -0.4f) else if (mag > 0.1f) (if (player.headInWater) 2f else 0.3f) else -1.2f) - player.vy) * (dt * 4f).coerceAtMost(1f)
        } else {
            player.vy -= 28f * dt * worlds.gravity()
            // boots that hold you up for a while
            if (player.onGround) jetT = min(0.85f, jetT + dt * 2f) else if (input.jump && player.vy < 3f && jetT > 0f && equip[Slot.FEET] == I.JUMP_BOOTS && mount == null) { jetT -= dt; player.vy = min(5.2f, player.vy + 62f * dt); player.fallSpeed = 0f; if (rnd.nextFloat() < dt * 40f) particles.add(Particle(player.x + rnd.nextFloat() * 0.4f - 0.2f, player.y, player.z + rnd.nextFloat() * 0.4f - 0.2f, 0f, -4f, 0f, 0.35f, 0xFFFFC060.toInt(), 0.09f, 0f, true)) } else if (input.jump && player.vy < -4.5f && equip[Slot.FEET] == I.JUMP_BOOTS && mount == null) { player.vy = -4.5f; player.fallSpeed = 0f }
            if ((input.jump || autoJump) && player.onGround) player.vy = (if (mount != null) 10.6f else 9.2f) * (1f + 0.07f * gift(com.spyderrex.sigilwild.engine.WorldKind.ISLES)) * (if (peoples.knows(com.spyderrex.sigilwild.engine.Art.FEATHERSTEP)) 1.09f else 1f)
        }
        player.vy = player.vy.coerceAtLeast(-40f)
        val wasAir = !player.onGround
        if (mag > 0.2f) indoors.push(wantX, wantZ)
        val blockedH = player.move(world, dt)
        if (blockedH && mag > 0.3f && !onLadder) indoors.ease(dt, wantX, wantZ)
        // at the water's edge you pull yourself ashore
        if (blockedH && player.inWater && mag > 0.2f && !player.headInWater) player.vy = max(player.vy, 8.8f)
        // scramble up ledges: jump into a wall and you pull yourself up, if there's room above
        if (blockedH && (input.jump || autoJump) && mag > 0.2f && !player.inWater) {
            val fx = player.x + cos(atan2(wantZ, wantX)) * 0.55f; val fz = player.z + sin(atan2(wantZ, wantX)) * 0.55f
            val bx = floor(fx).toInt(); val bz = floor(fz).toInt(); val by = floor(player.y + 0.1f).toInt()
            var top = -1
            for (dy in 0..3) { val id = world.get(bx, by + dy, bz); if (id < 0) break; if (!B.solid[id]) { top = dy; break } }
            if (top in 1..3 && player.free(world, player.x, player.y + 0.5f, player.z)) {
                val clear = (0..1).all { k -> world.get(bx, by + top + k, bz).let { it >= 0 && !B.solid[it] } }
                if (clear) { player.vy = max(player.vy, 6.8f); scrambleT = 0.25f }
            }
        }
        if (wasAir && player.onGround && player.fallSpeed > 15f && !player.inWater) {
            val dmg = ((player.fallSpeed - 15f) * (if (peoples.knows(com.spyderrex.sigilwild.engine.Art.FEATHERSTEP)) 2.2f else 4.5f) * rule.fall).toInt()
            if (dmg > 0) { hurt(dmg.toFloat(), "the fall") }
        }
        } else rideBoat(dt, wantX, wantZ, mag)
        if (mag > 0.05f) {
            player.walkPhase += sqrt(player.vx * player.vx + player.vz * player.vz) * dt * 2.6f
            if (!fpView) player.yaw = turnToward(player.yaw, atan2(player.vz, player.vx), dt * 12f)
        }
        if (fpView) player.yaw = camYaw
        mount?.let { mt ->
            if (mt.dead || !mobs.contains(mt)) mount = null
            else { mt.x = player.x; mt.y = player.y; mt.z = player.z; mt.yaw = player.yaw; mt.vx = player.vx; mt.vz = player.vz; mt.walkPhase += sqrt(player.vx * player.vx + player.vz * player.vz) * dt * 1.7f }
        }
        if (player.y < -10) { player.y = world.surfaceY(floor(player.x).toInt(), floor(player.z).toInt()) + 2f; player.vy = 0f }

        indoors.step(dt); city.sweep(dt)
        updateCamera()
        gatherLights(dt)
        // ---- survival
        survival(dt, sprint, mag)
        // ---- targeting / actions
        aim()
        attackCd -= dt; eatCd -= dt; if (hotT > 0f) { hotT -= dt; heat = max(0f, hotT / 1.7f) } else if (attackCd < -0.05f) heat = max(0f, heat - dt * 0.55f)
        if (input.attack && sea.aboard) sea.fire()
        else if (input.attack) {
            // nothing under the crosshair? swing at the nearest thing in front of you
            if (targetMob == null) autoFoe()?.takeIf { f -> !ray.hit || ray.dist > camBack + 3f || f.aggro && f.type.hostile && dist2(f.x, f.z, player.x, player.z) < (f.halfW + 1.2f).let { it * it } }?.let { f -> targetMob = f; rangedMob = rangedMob ?: f; player.yaw = turnToward(player.yaw, atan2(f.z - player.z, f.x - player.x), dt * 14f) }
            attackOrMine(dt)
        } else { mineLatch = 0; if (actKind != Act.STRIKE) { mineT = 0f; shownTool = 0 } }
        actPerform(dt)
        delve.step(dt)
        picture.step(dt)
        burst.step(dt); arcana.step(dt)
        sky.idle(dt); skim.idle(dt); travel.step(dt); rail.step(dt); timber.step(dt); love.step(dt); roads.step(dt); kin.step(dt); wits.step(dt); realms.step(dt); stars.step(dt); works.step(dt); if (inWay) makeWay(); camps.step(dt); envoys.step(dt); caves.step(dt); frontier.step(dt); colonies.step(dt); ships.step(dt); neighbors.step(dt); sea.step(dt); if (shake > 0f) shake = max(0f, shake - dt)
        deep.step(dt); falls.step(dt); nights.step(dt); trials.step(dt)
        worlds.step(dt); peoples.step(dt)
        voyage.step(dt); needs.step(dt)
        if (space.active) { publishHud(dt); return }
        folk.step(dt)
        signs.step(dt); way.step(dt)
        events.step(dt)
        if (markT > 0f) markT -= dt
        while (true) {
            val t = input.taps.poll() ?: break
            when (t) { "use" -> useWorld(); "item" -> useItem(); "cast" -> cast(); "cast1" -> arcana.castSlot(1); "cast2" -> arcana.castSlot(2); "dodge" -> dodge(); "burst" -> burst.unleash(); "drop" -> {} }
        }
        // ---- magic timers
        if (wispT > 0) wispT -= dt
        if (wardT > 0) { wardT -= dt; if (rnd.nextFloat() < dt * 30) { val a = rnd.nextFloat() * 6.283f; particles.add(Particle(wardX + cos(a) * 6f, player.y + 0.1f, wardZ + sin(a) * 6f, 0f, 1.2f, 0f, 1f, 0xFFC89BFF.toInt(), 0.12f, -0.5f, true)) } }
        if (sightT > 0) { sightT -= dt; if (sightT <= 0) sightText = null else if ((sightT * 4).toInt() % 4 == 0) sightText = computeSight() }
        if (slowT > 0) slowT -= dt
        // ---- creatures
        spawning(dt)
        Sense.tokens = 1
        val inHand = hotbarItem()
        val quick = dt; val slow = dt * arcana.pace
        turns(dt); nightfolk.tick(dt); guardians.tick(dt); hazards.step(slow)
        for (m in mobs) {
            if (m === mount) continue
            // slow time is slow for everything but you and yours
            val dt = if (m.tame || m.type.person || m.side == 1) quick else slow
            if (m.fin != null) {
                val d = if (m.hex != null && arcana.hold(m, dt)) 0 else sea.life.swim(m, dt); if (d > 0) sea.struck(m, d); if (!m.dead && (m.burned > 0f || m.bleedT > 0f)) tickDots(m, dt)
                if (m.dead && m.deathT > 0.8f || dist2(m.x, m.z, player.x, player.z) > (if (m.fin!!.giant) 105f * 105f else 66f * 66f) || abs(m.y - player.y) > 70f) mobs.remove(m); continue
            }
            if (m.type == MobType.RAVEN && underground) continue      // ravens wait for you up in the light
            m.bait = wild.baits(m, inHand)
            if (m.tame && dist2(m.x, m.z, player.x, player.z) > 60f * 60f) continue
            if (m.type.hostile && !m.dead && world.get(floor(m.x).toInt(), floor(m.y + 0.1f).toInt(), floor(m.z).toInt()) == B.SPIKES) {
                m.dotAcc += dt * 9f; m.slowT = maxOf(m.slowT, 0.5f)
                if (m.dotAcc >= 1f) { val k = m.dotAcc.toInt(); m.dotAcc -= k; m.hp -= k; m.hurt = 0.15f; if (m.hp <= 0) { kill(m); continue } }
            }
            if (m.hex != null && !m.dead && arcana.hold(m, dt)) { if (!m.dead && (m.burned > 0f || m.bleedT > 0f)) tickDots(m, dt); if (!m.tame && dist2(m.x, m.z, player.x, player.z) > 80f * 80f) mobs.remove(m); continue }
            if (m.hid && !m.dead && !foes.moves(m)) { nightfolk.lurk(m, dt); if (dist2(m.x, m.z, player.x, player.z) > 70f * 70f) mobs.remove(m); continue }
            val prey = if (m.type.hostile || m.aggro) arcana.prey(m) else player
            val sr = safeRadius()
            val atHome = hasHome && m.type.hostile && !m.raider && dist2(m.x, m.z, homeX + 0.5f, homeZ + 0.5f) < sr * sr
            val wasAggro = m.aggro
            // nothing in the Deep follows you into the first room: a place to catch your breath
            val haven = deep.floor?.takeIf { m.type.hostile && !m.type.boss }
            if (m.side == 3) realms.straggle(m)
            val d = if (foes.moves(m)) foes.move(m, dt) else if (haven != null) m.think(world, prey, dt, daylight, rnd, true, haven.startX, haven.startZ, 6.4f) else if (atHome) m.think(world, prey, dt, daylight, rnd, true, homeX + 0.5f, homeZ + 0.5f, sr) else m.think(world, prey, dt, daylight, rnd, wardT > 0, wardX, wardZ)
            if (!wasAggro && m.aggro && m.type.hostile) {
                if (m.champion) { sound(Sfx.ROAR, m.x, m.z); say("${m.title} has seen you!") }
                else if (m.type == MobType.CUTTER) { if (m.barkT <= 0f) { m.barkT = 20f; pop(m.x, m.y + 2.1f, m.z, Npcs.cutterBarks.random(rnd), 0xFFE06A6A.toInt()) } }
                else score.alert(m)
            }
            // rolled clean under it? It's off balance, and that's your chance
            if (d > 0 && prey === player && dodgeT > 0f && !m.type.boss && !foes.moves(m)) { m.stun = max(m.stun, 1.0f); pop(m.x, m.y + m.height + 0.6f, m.z, "Open!", 0xFFFFE070.toInt()); tip("open", "Roll out of the way just as something swings, and it's thrown off balance. Hit it while there are stars over its head: it hurts a great deal more.") }
            if (d > 0 && prey is Spirit) arcana.bitten(prey, m, d) else if (d > 0 && graceT <= 0f) hurt(d.toFloat() * (if (hero.calling == Calling.BONECHANTER && (m.type == MobType.HOLLOW || m.type == MobType.BONEGUARD || m.type == MobType.HOLLOW_KING || m.type == MobType.BONE_MATRIARCH)) 0.75f else 1f) * (if (wardT > 0 && dist2(m.x, m.z, wardX, wardZ) < 36) 0.5f else 1f), m.title, true)
            if (!m.dead && (m.burned > 0f || m.bleedT > 0f)) tickDots(m, dt)
            if (!m.dead && (m.archer || m.type.boss) && !foes.moves(m)) specialAttacks(m, dt)
            if (!m.dead && (m.type.hostile || m.type == MobType.IMP)) foes.extras(m, dt)
            if (m.champion && !m.dead && rnd.nextFloat() < dt * 12) particles.add(Particle(m.x + rnd.nextFloat() - 0.5f, m.y + rnd.nextFloat() * m.height, m.z + rnd.nextFloat() - 0.5f, 0f, 1.2f, 0f, 0.7f, 0xFFE05AFF.toInt(), 0.07f, -1f, true))
            if (m.inWater != m.wasWet) { m.wasWet = m.inWater; if (!m.type.swimmer && dist2(m.x, m.z, player.x, player.z) < 500f) splash(m) }
            else if (m.inWater && !m.onGround && !m.type.swimmer && rnd.nextFloat() < dt * 7 && m.vx * m.vx + m.vz * m.vz > 0.5f && particles.size < 500) particles.add(Particle(m.x - m.vx * 0.12f, m.y + m.height * Sense.draft(m.type) + 0.03f, m.z - m.vz * 0.12f, -m.vx * 0.15f + rnd.nextFloat() - 0.5f, 0.5f, -m.vz * 0.15f + rnd.nextFloat() - 0.5f, 0.5f, 0xFFD0E8F4.toInt(), 0.05f, 3f))
            if (m.dead && m.deathT > 0.8f) mobs.remove(m)
            else if (!m.tame && dist2(m.x, m.z, player.x, player.z) > (if (m.type in Foes.big) 110f * 110f else 80f * 80f)) { if (m.type == MobType.MIMIC) shut(m); mobs.remove(m) }
        }
        // ---- projectiles, particles, glows
        stepProjectiles(dt)
        stepParticles(dt)
        stepDrops(dt)
        for (pp in pops) { pp.t += dt; pp.y += dt * 0.9f; if (pp.t > 1.1f) pops.remove(pp) }
        people(dt); townlife.step(dt)
        stepWeather(dt)
        stepChimes(dt)
        stepGarden(dt)
        ambientLife(dt)
        wild.step(dt)
        towns.step(dt)
        if (needsMarkScan) scanMarks()
        explore(dt)
        dungeons(dt)
        raids(dt)
        if (graceT > 0f) graceT -= dt
        // footsteps and splashes
        if (player.onGround && mag > 0.05f) {
            stepAcc += sqrt(player.vx * player.vx + player.vz * player.vz) * dt
            if (stepAcc > 2.1f) { stepAcc = 0f; val under = world.get(floor(player.x).toInt(), floor(player.y - 0.2f).toInt(), floor(player.z).toInt()); sound(if (player.inWater) Sfx.STEP_WET else Foley.step(under)) }
        }
        if (player.inWater && !wasInWater && player.fallSpeed > 3f) sound(Sfx.SPLASH)
        wasInWater = player.inWater
        if (secondWindCd > 0f) secondWindCd -= dt
        discoverTimer -= dt
        if (discoverTimer <= 0f) { discoverTimer = 1f; discoverCaches() }
        // ---- quests, fishing, campfire embers, sanctum discovery
        questTimer -= dt
        if (questTimer <= 0f) { questTimer = 0.5f; checkQuests(); checkCamp(); checkTown(); hints(); seasonNews(); guideT -= 1; if (guideT <= 0) { guideT = 3; guideNow = guideStep() } }
        if (fishT > 0f) {
            fishT -= dt
            if (rnd.nextFloat() < dt * 3) particles.add(Particle(fishX, fishY + 0.95f, fishZ, 0f, 0.6f, 0f, 0.5f, 0xFFE8F4FF.toInt(), 0.05f, 0f))
            if (dist2(player.x, player.z, fishX, fishZ) > 100f) { fishT = 0f; say("You reel in your line.") }
            else if (fishT <= 0f) landFish()
        }
        emberTimer -= dt
        if (emberTimer <= 0f) {
            emberTimer = 0.12f
            for (q in 0 until litCount) {
                val lx = litNear[q * 3]; val ly = litNear[q * 3 + 1]; val lz = litNear[q * 3 + 2]
                if (abs(lx - player.x) > 24 || abs(lz - player.z) > 24) continue
                if (world.get(lx, ly, lz) != B.CAMPFIRE) continue
                particles.add(Particle(lx + 0.3f + rnd.nextFloat() * 0.4f, ly + 0.5f, lz + 0.3f + rnd.nextFloat() * 0.4f, rnd.nextFloat() * 0.4f - 0.2f, 1.5f + rnd.nextFloat(), rnd.nextFloat() * 0.4f - 0.2f, 1.2f, if (rnd.nextBoolean()) 0xFFFFB040.toInt() else 0xFFFF6A20.toInt(), 0.06f, -0.4f, true))
            }
        }
        if (stat("enter_sanctum") == 0) Sanctum.near(seed, floor(player.x).toInt(), floor(player.z).toInt())?.let { if (player.y < Sanctum.FY + 6) { bump("enter_sanctum"); say("You step into the labyrinth. The air smells of old stone and older magic.") } }
        // ---- plates in labyrinths
        val feet = world.get(floor(player.x).toInt(), floor(player.y + 0.05f).toInt(), floor(player.z).toInt())
        if (feet == B.PLATE) triggerPlate(floor(player.x).toInt(), floor(player.y + 0.05f).toInt(), floor(player.z).toInt())
        // ---- discovery + map
        val bio = landHere()
        if (!deep.active && biomesSeen.add(bio)) { if (biomesSeen.size > 1) say(Biome.nameOf(bio).let { if (it.startsWith("The ")) "You enter t${it.drop(1)}." else "You enter the $it." }); gainXp(2) }
        mapTimer -= dt
        if (mapTimer <= 0) { mapTimer = 0.3f; updateMap() }
        autosave += dt
        if (autosave > 90f) { autosave = 0f; saveRequested = true }
        publishHud(dt)
    }

    private fun splash(m: Mob) {
        val y = m.y + m.height * Sense.draft(m.type); val n = if (m.height > 1f) 9 else 5
        for (k in 0 until n) particles.add(Particle(m.x + rnd.nextFloat() * 0.5f - 0.25f, y, m.z + rnd.nextFloat() * 0.5f - 0.25f, rnd.nextFloat() * 2f - 1f, 1.6f + rnd.nextFloat() * 1.6f, rnd.nextFloat() * 2f - 1f, 0.55f, 0xFFC8E4F0.toInt(), 0.055f, 9f))
        if (m.inWater && rnd.nextFloat() < 0.6f) sound(Sfx.SPLASH, m.x, m.z, if (m.height > 1f) 1f else 1.5f)
    }
    private fun turnToward(a: Float, b: Float, k: Float): Float {
        var d = b - a
        while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat()
        return a + d * k.coerceAtMost(1f)
    }

    fun hasPick() = (0 until inv.size).any { I.def(inv.ids[it]).tool == com.spyderrex.sigilwild.engine.Tool.PICK }
    fun dist2(ax: Float, az: Float, bx: Float, bz: Float) = (ax - bx) * (ax - bx) + (az - bz) * (az - bz)

    private var bossPull = 0f
    fun updateCamera() {
        // pulled back, the view tips down toward the land below
        val zk = camZoom.coerceIn(0f, 1f); val tilt = (zk * 1.6f).coerceAtMost(1f).let { it * it * (3 - 2 * it) }
        // far out you still tilt the view: drag up and down to lean between straight down and a low angle
        val out = camPitch + ((-1.15f + camPitch * 0.5f).coerceIn(-1.5f, -0.35f) - camPitch) * tilt
        // indoors you look down into the room, over the tops of the walls
        val room = if (fpView) 0f else indoors.k.let { it * it * (3 - 2 * it) } * (1f - tilt)
        val pitch = out + ((-0.9f + camPitch * 0.5f).coerceIn(-1.48f, -0.6f) - out) * room
        val cp = cos(pitch)
        camDir[0] = cos(camYaw) * cp; camDir[1] = sin(pitch); camDir[2] = sin(camYaw) * cp
        val ex = player.x; val ey = player.y + 1.62f + (if (mount != null) 0.8f else if (sea.diving) 0.3f else if (sea.sailing && !fpView) 1.6f else if (aloft && !fpView) craft.kind.eye else 0f); val ez = player.z
        if (rail.tunnel) { val c = cos(rail.yaw); val s = sin(rail.yaw); camPos[0] = ex - c * 9.5f; camPos[1] = player.y + 2.5f; camPos[2] = ez - s * 9.5f; camBack = 9.5f; return }
        if (rail.riding) { camPos[0] = ex - camDir[0] * 9f; camPos[1] = ey + 0.4f - camDir[1] * 9f; camPos[2] = ez - camDir[2] * 9f; camBack = 9f; return }
        if (fpView) { camPos[0] = ex; camPos[1] = ey; camPos[2] = ez; camBack = 0f; return }
        // over the right shoulder, pulled in by walls
        val sh = if (sky.flying || sea.aboard) 0f else 0.55f * (1f - tilt) * (1f - room)
        val rx = -sin(camYaw) * sh; val rz = cos(camYaw) * sh
        val tx = ex + rx; val ty = ey + 0.15f - 0.55f * room; val tz = ez + rz
        var d = 0.3f
        // something very large is in front of you: stand back a little, so that there's room for all of it
        val huge = realms.field?.boss?.takeIf { !it.dead && it.type in Foes.big && it.distTo(player) < 30f }; bossPull += ((if (huge != null) (huge.height * 0.75f).coerceAtMost(5.5f) else 0f) - bossPull) * min(1f, frameDt * 1.2f)
        val maxD = (zoomDist + (if (zk < 0.4f) bossPull else 0f)).let { it + (max(it, (5.4f + indoors.room * 0.36f).coerceAtMost(11f)) - it) * room }
        // the roof is cut away and the camera sits above the cut: no wall down there is in its way, however close you stand to one
        val over = underground && zk > 0.1f && ty - camDir[1] * maxD > cutY + 0.4f
        if (over) d = maxD else while (d < maxD) {
            val px = tx - camDir[0] * d; val py = ty - camDir[1] * d; val pz = tz - camDir[2] * d
            val id = world.get(floor(px).toInt(), floor(py).toInt(), floor(pz).toInt())
            // far out, leaves and roofs don't pull the camera in (they'd hide everything)
            if (id >= 0 && (zk < 0.3f || underground) && (B.opaque[id] || B.solid[id]) && !com.spyderrex.sigilwild.engine.Fade.passes[id] && !cutAway(px, py, pz) && !(room > 0.3f && com.spyderrex.sigilwild.engine.Fade.block[id])) { d -= 0.25f; break }
            d += if (d > 8f) 0.6f else 0.2f
        }
        d = d.coerceIn(0.3f, maxD)
        // it glides: quickly in when something's in the way, gently back out again. A pinch moves it at once.
        if (camD < 0f || abs(camD - d) > 70f) camD = d else { if (camD > camMax - 0.3f) camD += maxD - camMax; camD = if (d < camD) max(d, camD - (camD - d) * min(1f, frameDt * 13f) - frameDt * 2f) else min(d, camD + (d - camD) * min(1f, frameDt * 4.5f) + frameDt * 1.5f) }
        camMax = maxD; d = camD.coerceIn(0.3f, maxD)
        camPos[0] = tx - camDir[0] * d; camPos[1] = ty - camDir[1] * d; camPos[2] = tz - camDir[2] * d
        camBack = d; overRoof = false
        // in a submersible with a wall close behind: up and over her roof, rather than inside her
        if (sea.diving) { val near = Craft3.hides[sea.sub.k]; if (d < near) { val up = (near - d).coerceAtMost(1.6f) / 1.6f * (Craft3.roof[sea.sub.k] - (camPos[1] - sea.sub.y)).coerceAtLeast(0f)
            fun clear(y: Float): Boolean { for (dx in intArrayOf(-1, 1)) for (dz in intArrayOf(-1, 1)) { val id = world.get(floor(camPos[0] + camDir[0] * 0.4f + dx * 0.2f).toInt(), floor(y).toInt(), floor(camPos[2] + camDir[2] * 0.4f + dz * 0.2f).toInt()); if (id < 0 || B.solid[id] && !com.spyderrex.sigilwild.engine.Fade.passes[id]) return false }; return true }
            var y = 0f; var ok = true; while (y < up && ok) { y = min(up, y + 0.5f); ok = clear(camPos[1] + y + 0.2f) }; if (ok) { camPos[0] += camDir[0] * 0.4f; camPos[2] += camDir[2] * 0.4f; camPos[1] += up; overRoof = up < 0.05f || camPos[1] - sea.sub.y > Craft3.roof[sea.sub.k] - 0.4f || d > near * 0.68f } } }
        if (shake > 0f) camPos[1] += sin(shake * 70f) * shake * 0.22f
    }

    /** Is this cut away: the roof over your head, or the rock above the level you're on? */
    fun cutAway(x: Float, y: Float, z: Float) = if (indoors.k > 0.02f) indoors.gone(x, y, z) else y > cutY

    /** Trees and roofs between the camera and you fade away inside this radius (none underground). */
    val seeRadius: Float get() = if (underground && sea.layer == 0 || fpView) 0f else (1.7f + camBack * 0.2f + (if (!exposed && camZoom > 0.05f) 1.5f else 0f)).coerceAtMost(9f).let { it + (1.15f - it) * indoors.k }
    /** Is this block faded out of the view right now? Mirrors the shader, so taps go through what you can't see. */
    fun faded(x: Int, y: Int, z: Int, id: Int): Boolean {
        var rad = seeRadius
        if (rad <= 0f || !com.spyderrex.sigilwild.engine.Fade.block[id and 255] || y + 0.5f < player.y - 0.1f) return false
        if (indoors.k > 0.02f && !indoors.holds(x + 0.5f, z + 0.5f)) rad = indoors.clear else if (id == B.LOG || id == B.PALE_LOG || id == B.STEM) rad = 0.9f
        val ax = player.x - camPos[0]; val ay = player.y + 1.1f - camPos[1]; val az = player.z - camPos[2]
        val l = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(0.01f)
        val vx = x + 0.5f - camPos[0]; val vy = y + 0.5f - camPos[1]; val vz = z + 0.5f - camPos[2]
        if (sqrt(vx * vx + vy * vy + vz * vz) < 1.6f) return true
        val t = (vx * ax + vy * ay + vz * az) / l
        if (t < 0f || t > l - 0.6f) return false
        val px = vx - ax / l * t; val py = vy - ay / l * t; val pz = vz - az / l * t
        return sqrt(px * px + py * py + pz * pz) < rad * (0.6f + 0.4f * t / l) * 0.95f
    }

    // ================================================================= dodge, sneak, ride
    @Volatile var sneaking = false
    var dodgeT = 0f; var dodgeCd = 0f; private var dodgeX = 0f; private var dodgeZ = 0f; private var dodged = false
    /** A quick roll: nothing can touch you for a moment. */
    fun dodge() {
        if (dodgeCd > 0f || dead || riding != null || aloft || rail.riding || delve.climbing || climb.on) return
        val mx = input.moveX; val my = input.moveY
        val a = if (mx * mx + my * my > 0.04f) atan2(sin(camYaw) * my + cos(camYaw) * mx, cos(camYaw) * my - sin(camYaw) * mx) else (if (fpView) camYaw else player.yaw) + PI.toFloat()
        dodgeX = cos(a) * 12.5f; dodgeZ = sin(a) * 12.5f; dodgeT = 0.3f; dodgeCd = 0.75f; dodged = false
        if (player.onGround) player.vy = 2.5f
        if (actKind != Act.STRIKE) cancelAct()
        sound(Sfx.SWING, pitch = 1.5f)
        for (k in 0 until 8) particles.add(Particle(player.x, player.y + 0.2f, player.z, rnd.nextFloat() * 2 - 1, rnd.nextFloat(), rnd.nextFloat() * 2 - 1, 0.5f, 0xFFC8C0B0.toInt(), 0.08f, 2f))
        bump("dodge"); tutor.rolled()
    }
    /** The Strider you're riding. */
    @Volatile var mount: Mob? = null
    fun leaveMount() { val m = mount ?: return; mount = null; m.sitting = true; say("${m.petName} waits here. Tap Call to bring them to you.") }
    fun strider(): Mob? = mobs.firstOrNull { it.type == MobType.STRIDER && it.tame && !it.dead }
    fun callStrider() {
        val m = strider() ?: return
        if (m === mount) return
        if (underground) { say("${m.petName} won't come underground."); return }
        m.sitting = false; sound(Sfx.CHIME, pitch = 1.8f)
        if (dist2(m.x, m.z, player.x, player.z) > 14f * 14f || abs(m.y - player.y) > 6f) { val s = Sense.dry(world, m, player.x - cos(camYaw) * 3f, player.y, player.z - sin(camYaw) * 3f); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.settle(); var gd = 0; while (!m.free(world, m.x, m.y, m.z) && gd++ < 12) m.y += 1f }
        say("You whistle, and ${m.petName} comes running.")
    }

    // ================================================================= your party
    val party: List<Npc> get() = npcs.filter { it.following }
    /** Friends on the road with you; a squad marches as one, and doesn't count. */
    fun friends() = party.count { !army.marching(it) && !love.isDear(it) }
    fun partyMax() = (if (stat("town_level") >= 3) 3 else 2) + (if (towns.met(3)) 1 else 0)
    private fun inParty(t: Trade) = npcs.any { it.following && it.trade == t }

    /** Eats and drinks for you when you're running low (you can turn this off). */
    @Volatile var autoEat = true
    private var eatT = 0f
    fun lookAfterYourself(dt: Float) {
        eatT -= dt; if (eatT > 0f || !autoEat || dead) return
        eatT = 2f
        if (hunger < 30f) (0 until inv.size).filter { inv.counts[it] > 0 && I.def(inv.ids[it]).let { d -> d.kind == Kind.FOOD && d.hunger > 0 && d.heal >= 0 } && inv.ids[it] !in RAW }.minByOrNull { I.def(inv.ids[it]).hunger }?.let { useFromPack(it); sound(Sfx.EAT) }
        if (thirst < 30f) (0 until inv.size).firstOrNull { inv.counts[it] > 0 && inv.ids[it] == I.SKIN_FULL }?.let { useFromPack(it); sound(Sfx.EAT) }
    }
    private val RAW = intArrayOf(I.RAW_MEAT, I.RAW_FISH, I.EGG)

    // ================================================================= survival
    private fun survival(dt: Float, sprint: Boolean, mag: Float) {
        lookAfterYourself(dt)
        val drain = rule.drain * (if (sprint) 1.8f else if (mag > 0.05f) 1.15f else 1f) * (1f - skillLv(Skill.SURVIVAL) * 0.006f) * (if (perk(Skill.SURVIVAL, 20)) 0.8f else 1f)
        hunger = (hunger - dt / 13f * drain).coerceAtLeast(0f)
        thirst = (thirst - dt / 9.5f * drain * (if (hero.calling == Calling.TIDECALLER) 0.5f else 1f) * (if (landHere() == Biome.DESERT) 1.6f else 1f)).coerceAtLeast(0f)
        // warmth: cold biomes, night, water; warmed by lights, the sun and a coat
        val bx = floor(player.x).toInt(); val bz = floor(player.z).toInt()
        val bio = world.gen.biome(bx, bz)
        val lw = localWeather()
        val wet = exposed && weatherAmt > 0.3f
        var cold = (if (bio == Biome.TUNDRA) 1.2f else 0f) + (if (bio == Biome.PEAKS && player.y > 60) 1f else 0f) + (if (isNight) 0.5f else 0f) + (if (player.inWater) (if (sea.fins) 0.4f else 1.2f) else 0f) +
            (if (season == 3 && bio != Biome.DESERT && bio != Biome.ASHLANDS) 0.7f else 0f) + (if (wet && (lw == Weather.RAIN || lw == Weather.STORM)) 0.5f else 0f) + (if (wet && lw == Weather.SNOW) 0.8f else 0f) - (if (season == 1) 0.3f else 0f)
        if (bio == Biome.ASHLANDS) cold = -1f
        worlds.planet?.let { w -> cold = if (w.heat < 0) 0.75f * -w.heat * (1f - 0.25f * gift(com.spyderrex.sigilwild.engine.WorldKind.ICE)) + (if (isNight) 0.4f else 0f) else if (w.heat > 0) -1f else if (isNight) 0.3f else 0f; if (w.heat > 1) thirst = (thirst - dt / 24f * drain).coerceAtLeast(0f) }
        // shelter cuts the chill; the land is gentler in the first days
        val harsh = bio == Biome.TUNDRA || (bio == Biome.PEAKS && player.y > 60) || season == 3 || player.inWater && !sea.fins
        if (cold > 0f) cold *= rule.chill * (if (!exposed) 0.35f else 1f) * (if (day <= 3) 0.6f else 1f)
        val floor = when { harsh -> 0f; day <= 3 || !rule.mortal -> 45f; else -> 25f }   // rain and night only make you chilly
        if (wet && (lw == Weather.RAIN || lw == Weather.STORM)) thirst = min(100f, thirst + dt * 0.25f)
        val nearFire = nearLight(5) || blessT > 0f
        val coat = gs.warmth * 0.15f
        val delta = if (nearFire) 4f else if (cold > 0f) -cold * 0.9f + coat else if (cold < 0f) 1.5f else 1.2f
        val w0 = warmth
        warmth = (warmth + delta * dt).coerceAtMost(100f)
        if (warmth < floor && delta < 0f) warmth = minOf(w0, warmth.coerceAtLeast(floor))
        warmth = warmth.coerceIn(if (perk(Skill.SURVIVAL, 30)) 1f else 0f, 100f)
        // breath
        if (hero.calling == Calling.THORNWARDEN && daylight > 0.5f && exposed && hp < maxHp) hp = min(maxHp.toFloat(), hp + dt * 0.5f)
        if (player.headInWater) { air -= dt * 10f / (sea.breath * rule.breath) * (if (hero.calling == Calling.TIDECALLER) 0.35f else 1f); if (air < 0f) { air = 0f; regen += dt; if (regen > 1f) { regen = 0f; hurt(6f, "the water") } } } else air = min(10f, air + dt * 3)
        // starving, parched, freezing
        var starve = 0f
        if (hunger <= 0f) starve += 0.6f; if (thirst <= 0f) starve += 0.8f; if (warmth <= 0f) starve += 0.35f
        // on Peaceful and Easy, hunger, thirst and cold wear you down but never kill you
        starve *= rule.starve
        if (starve > 0f) { if (!rule.mortal && hp - starve * dt < maxHp * 0.15f) { if (hp > maxHp * 0.15f) hp = maxHp * 0.15f; tip("lowhp", "You are weak from hunger, thirst or cold. Eat, drink, and get warm by a fire or torch.") } else hurtQuiet(starve * dt, if (thirst <= 0f) "thirst" else if (hunger <= 0f) "hunger" else "the cold") }
        else if (hunger > 55f && thirst > 55f && hp < maxHp) hp = min(maxHp.toFloat(), hp + dt * 0.6f * rule.mend * (if (peoples.knows(com.spyderrex.sigilwild.engine.Art.QUICKMEND)) 2f else 1f))
        if (hasHome && thirst < 100f) for (b in buildings) if (b.plan == Plan.WELL && b.done && dist2(player.x, player.z, b.cx, b.cz) < 30f * 30f) { thirst = min(100f, thirst + dt * 2f); break }
        val mend = gift(com.spyderrex.sigilwild.engine.WorldKind.FUNGAL); if (mend > 0 && hunger > 25f && hp < maxHp) hp = min(maxHp.toFloat(), hp + dt * 0.35f * mend)
        if (blessT > 0f) { blessT -= dt; hp = min(maxHp.toFloat(), hp + dt * 1.2f) }
        mana = min(maxMana.toFloat(), mana + dt * (1.1f + level * 0.08f) * (if (perk(Skill.SORCERY, 10)) 1.3f else 1f) * (if (hero.calling == Calling.EMBERSAGE) 1.5f else 1f))
    }

    private fun nearLight(r: Int): Boolean {
        val px = floor(player.x).toInt(); val py = floor(player.y).toInt(); val pz = floor(player.z).toInt()
        if (wispT > 0) return true
        for (q in 0 until litCount) {
            val x = litNear[q * 3]; val y = litNear[q * 3 + 1]; val z = litNear[q * 3 + 2]
            if (abs(x - px) <= r && abs(y - py) <= r && abs(z - pz) <= r) return true
        }
        return false
    }

    /** How much of a blow your armor takes, here. */
    fun armorHolds(): Float { val a = gs.armor; return if (a <= 0f) 0f else a / (a + 14f + 1.3f * levelHere()) }
    fun hurt(d: Float, by: String, melee: Boolean = false) {
        if (dead || graceT > 0f) return
        if (dodgeT > 0f) { if (!dodged) { dodged = true; pop(player.x, player.y + 2f, player.z, "Dodged!", 0xFF9AE0FF.toInt()); burst.add(8f) }; return }
        val guard = skillLv(Skill.GUARD)
        // armor is always worth having more of, and the further out you go the more of it you'll want
        var dmg = d * (1f - armorHolds()) * (1f - (guard * 0.008f).coerceAtMost(0.3f))
        if (perk(Skill.HEAVY, 30)) dmg *= 0.9f
        if (perk(Skill.GUARD, 30)) dmg *= 0.9f
        if (peoples.knows(com.spyderrex.sigilwild.engine.Art.WARPLATE)) dmg *= 0.9f
        if (melee && equip[Slot.SHIELD] != 0) {
            val chance = gs.block + guard * 0.005f + (if (perk(Skill.GUARD, 10)) 0.1f else 0f)
            if (rnd.nextFloat() < chance) {
                dmg *= 0.2f
                for (i in 0 until 8) particles.add(Particle(player.x + cos(camYaw) * 0.5f, player.y + 1.1f, player.z + sin(camYaw) * 0.5f, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 3, rnd.nextFloat() * 4 - 2, 0.4f, 0xFFF0E8C0.toInt(), 0.07f, 6f, true))
                if (rnd.nextFloat() < 0.3f) say("Blocked!")
                sound(Sfx.CLANG)
                train(Skill.GUARD, 3)
            }
        }
        if (melee && gs.armor > 0f) train(Skill.GUARD, 1)
        if (inParty(Trade.GUARD)) dmg *= 0.82f
        if (inParty(Trade.MASON)) dmg *= 0.9f
        dmg = arcana.shield(dmg, by)
        if (burst.shield > 0f) { val k = min(dmg, burst.shield); burst.shield -= k; dmg -= k }
        burst.add(dmg * 0.6f)
        hp -= dmg
        if (dmg >= 1f) sound(Sfx.HURT)
        if (dmg >= 1f) for (i in 0 until 6) particles.add(Particle(player.x, player.y + 1f, player.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 0.5f, 0xFFD04040.toInt(), 0.08f))
        if (hp <= 0f && arcana.saved()) return
        if (hp <= 0f && perk(Skill.GUARD, 20) && secondWindCd <= 0f) { hp = maxHp * 0.25f; secondWindCd = 240f; say("Second Wind! You refuse to fall.") }
        if (hp <= 0f) die(by)
    }
    private fun hurtQuiet(d: Float, by: String) { hp -= d; if (hp <= 0f && !arcana.saved()) die(by) }

    private fun die(by: String) {
        ground(); riding = null; mount?.let { it.sitting = false }; mount = null; delve.climbing = false; climb.stop(true); cancelAct()
        hp = 0f; dead = true; deathTimer = if (rule.loses == 0) 3.5f else 5f
        sound(Sfx.MOB_DIE, pitch = 0.7f)
        if (dist2(player.x, player.z, lastDeathX, lastDeathZ) < 20f * 20f) deathsHere++ else deathsHere = 1
        lastDeathX = player.x; lastDeathZ = player.z
        falls.fell(by)
        say("You were undone by $by. The thread in your chest pulls you back...")
    }

    private fun respawn() {
        riding = null
        if (worlds.away && !hasHome && voyage.parkedHere) { spawnX = voyage.x + 3.5f; spawnY = voyage.y; spawnZ = voyage.z }
        if (deep.active) { val d = deep.depth; deep.leave(true); say("The Deep lets go of you. You reached floor $d.") }
        dead = false
        hp = maxHp * 0.75f; hunger = max(hunger, 50f); thirst = max(thirst, 50f); warmth = max(warmth, 60f); air = 10f
        var x = if (hasHome) homeX + 1.5f else spawnX; var z = if (hasHome) homeZ + 0.5f else spawnZ
        // never wake somewhere you just died, or underground, or in a pit
        if (dist2(x, z, lastDeathX, lastDeathZ) < 12f * 12f && deathsHere >= 2) { x += 14f; z += 6f }
        var y = if (hasHome) homeY.toFloat() else spawnY
        // on another world, a base of yours nearer than home (or the ship) is where you'll wake
        if (worlds.away) peoples.refuge(lastDeathX, lastDeathZ)?.let { b -> if (dist2(b[0], b[2], lastDeathX, lastDeathZ) < dist2(x, z, lastDeathX, lastDeathZ)) { x = b[0]; y = b[1]; z = b[2] } }
        val ix = floor(x).toInt(); val iz = floor(z).toInt()
        if (world.ready(ix, iz) && (y < world.surfaceY(ix, iz) - 1 || Sanctum.near(seed, ix, iz)?.inShaft(ix, iz) == true)) {
            loop@ for (r in 0..12 step 2) for (a in 0 until 8) {
                val tx = x + cos(a * 0.785f) * r; val tz = z + sin(a * 0.785f) * r
                val jx = floor(tx).toInt(); val jz = floor(tz).toInt(); val ty = world.surfaceY(jx, jz)
                if (Sanctum.near(seed, jx, jz)?.inShaft(jx, jz) != true && world.get(jx, ty, jz) != B.WATER) { x = tx; z = tz; y = ty + 1f; break@loop }
            }
        }
        player.x = x; player.y = y; player.z = z; player.vx = 0f; player.vy = 0f; player.vz = 0f
        if (world.ready(floor(x).toInt(), floor(z).toInt())) { var guard = 0; while (!player.free(world, player.x, player.y, player.z) && guard++ < 40) player.y += 1f }
        else started = false     // wait for the land to load, then stand on it
        mobs.removeIf { it.type.hostile && !it.type.boss && (dist2(it.x, it.z, x, z) < 40f * 40f || dist2(it.x, it.z, lastDeathX, lastDeathZ) < 25f * 25f) }
        graceT = 8f; wardT = max(wardT, 8f); wardX = x; wardZ = z
        say(if (hasHome) "You wake by your Hearth. For a little while, nothing will touch you." else "You wake again. For a little while, nothing will touch you.")
        falls.woke()
    }

    fun gainXp(n1: Int) {
        if (meanwhile.on) { meanwhile.learn(n1); return }
        val n0 = if (n1 > 0) (n1 * wits.lift * rule.xp + rnd.nextFloat() * 0.5f).toInt().coerceAtLeast(n1) else n1
        val n = if (buildings.any { it.plan == Plan.ACADEMY && it.done }) (n0 * 1.25f).toInt().coerceAtLeast(n0) else n0
        xp += n
        while (xp >= level * 12) { xp -= level * 12; level++; say("Attunement deepens. Level $level: more health and will."); hp = maxHp.toFloat(); mana = maxMana.toFloat(); sound(Sfx.LEVEL) }
    }

    // ================================================================= aiming, mining, combat
    private fun aim() {
        // nothing between the camera and you counts: you look past it
        val near = if (fpView) 0f else camBack - 0.7f; val c0 = cutY < 1000f
        // looking down into a room, it's what you're facing that counts, not what's in the middle of the picture
        if (indoors.k > 0.5f && !fpView) Raycast.cast(world, player.x, player.y + 1.45f, player.z, cos(player.yaw) * 0.8f, -0.6f, sin(player.yaw) * 0.8f, 3.4f, ray)
        else Raycast.cast(world, camPos[0], camPos[1], camPos[2], camDir[0], camDir[1], camDir[2], (if (fpView) 0f else camBack) + 5.5f, ray) { x, y, z, id, t -> t < near && (faded(x, y, z, id) || com.spyderrex.sigilwild.engine.Fade.passes[id and 255]) || c0 && cutAway(x + 0.5f, y + 0.5f, z + 0.5f) }
        if (ray.hit) {
            val ex = player.x - (ray.x + 0.5f); val ey = player.y + 1.6f - (ray.y + 0.5f); val ez = player.z - (ray.z + 0.5f)
            if (ex * ex + ey * ey + ez * ez > 6.2f * 6.2f) ray.hit = false
        }
        // creatures along the same ray
        targetMob = null
        var best = if (ray.hit) ray.dist else (if (fpView) 0f else camBack) + 4.5f
        talkMob = null
        if (lastTalkT > 0f) lastTalkT -= frameDt
        for (m in mobs) {
            if (m.dead || m.hid || m.perch == 1 || m.perch >= Riders.BEHIND) continue
            val t = rayBox(m.x - m.halfW, m.y, m.z - m.halfW, m.x + m.halfW, m.y + m.height, m.z + m.halfW)
            if (m.type.person) { if (t in 0f..best + 1f && m.distTo(player) < 5.5f) { talkMob = m; lastTalk = m; lastTalkT = 1.3f; if (m.heed >= 0f && (m.npc?.following != true || player.vx * player.vx + player.vz * player.vz < 1f)) { m.attend = 1.6f; m.heed += frameDt; if (m.heed > (if (m.tool != 0 || m.load != 0) 2.5f else 5f) && m.npc?.recruited == true) { m.heed = -12f; m.attend = 0f } } }; continue }
            if (t in 0f..best && m.distTo(player) - m.halfW < gs.reach.coerceAtMost(7f) + 0.4f) { best = t; targetMob = m }
        }
        // where a held block would land
        ghostY = -999
        val held = hotbarItem()
        if (planMode == null && !aloft && I.isPlaceable(held) && ray.hit && targetMob == null && talkMob == null && !B.def(ray.block).interact) {
            var px = ray.x + ray.nx; var py = ray.y + ray.ny; var pz = ray.z + ray.nz
            if (B.def(ray.block).replaceable && !B.wet[ray.block]) { px = ray.x; py = ray.y; pz = ray.z }
            val cur = world.get(px, py, pz)
            if (cur >= 0 && B.def(cur).replaceable && !(B.solid[I.block(held)] && overlaps(player, px, py, pz))) { ghostX = px; ghostY = py; ghostZ = pz }
        }
        planMode?.let { computePlan(it) }
        // anything along the crosshair for bows and wands
        rangedMob = null
        if (WClass.shoots(gs.wclass)) {
            var rb = if (ray.hit) ray.dist else 60f
            for (m in mobs) {
                if (m.dead || m.hid || m.type.person || m.tame || m.distTo(player) > 45f) continue
                val t = rayBox(m.x - m.halfW - 0.2f, m.y, m.z - m.halfW - 0.2f, m.x + m.halfW + 0.2f, m.y + m.height, m.z + m.halfW + 0.2f)
                if (t in 0f..rb) { rb = t; rangedMob = m }
            }
        }
    }

    private fun rayBox(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): Float {
        var tmin = -1e9f; var tmax = 1e9f
        val o = camPos; val d = camDir
        val lo = floatArrayOf(x0, y0, z0); val hi = floatArrayOf(x1, y1, z1)
        for (a in 0 until 3) {
            if (abs(d[a]) < 1e-6f) { if (o[a] < lo[a] || o[a] > hi[a]) return -1f; continue }
            var t1 = (lo[a] - o[a]) / d[a]; var t2 = (hi[a] - o[a]) / d[a]
            if (t1 > t2) { val t = t1; t1 = t2; t2 = t }
            tmin = max(tmin, t1); tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }
        return if (tmax < 0) -1f else max(0f, tmin)
    }

    private fun attackOrMine(dt: Float) {
        val wc = gs.wclass
        val ranged = WClass.shoots(wc)
        // bows and wands shoot at anything under the crosshair, or into the open air; up close to a block, you mine
        if (ranged && (rangedMob != null || targetMob != null || !ray.hit)) {
            mineT = 0f
            if (attackCd <= 0f) shoot(wc)
            return
        }
        val m = targetMob?.takeIf { !it.tame }
        if (m == null && attackCd <= 0f && tryPickBoat()) { attackCd = 0.4f; return }
        if (m != null) {
            mineT = 0f
            if (attackCd <= 0f) {
                attackCd = gs.interval * (if (WClass.isBlade(wc) && perk(Skill.BLADES, 10)) 0.9f else 1f)
                sound(Sfx.SWING)
                strike(m, gs.damage, wc, true)
                if (perk(Skill.HEAVY, 20) && WClass.isHeavy(wc)) for (o in mobs) if (o !== m && !o.dead && o.distTo(m) < 2.2f && o.distTo(player) < 5f) strike(o, gs.damage * 0.5f, wc, false)
                wearWeapon(1)
            }
            return
        }
        if (!ray.hit) { mineT = 0f; return }
        if (ray.x != mineX || ray.y != mineY || ray.z != mineZ) { mineX = ray.x; mineY = ray.y; mineZ = ray.z; mineT = 0f }
        // reaching for a stone or stick lying in the grass means the stone or stick
        if (mineLatch <= 1 && mineGroup(ray.block) == 2) looseNear(ray.x, ray.y, ray.z)?.let { ray.x = it[0]; ray.y = it[1]; ray.z = it[2]; ray.block = world.get(it[0], it[1], it[2]) }
        // one hold does one kind of thing: picking up a stone won't go on to cut the grass behind it
        val grp = mineGroup(ray.block)
        if (mineLatch == 0) mineLatch = grp else if (mineLatch != grp) { mineT = 0f; return }
        val d = B.def(if (timber.odd(ray.block) && timber.timber(ray.x, ray.y, ray.z, ray.block)) B.LOG else ray.block)
        if (!d.breakable) { mineT = 0f; return }
        if (keepsafe(ray.x, ray.y, ray.z, ray.block)) { mineT = 0f; return }
        // the best tool you carry does the work, whatever is in your hand
        val ts = toolSlot(d.tool)
        val held = if (ts >= 0) I.def(inv.ids[ts]) else I.def(hotbarItem())
        shownTool = if (ts >= 0) inv.ids[ts] else 0
        var time = d.hardness * 1.5f / (1f + skillLv(Skill.SURVIVAL) * 0.02f)
        if (d.tool != Tool.NONE && held.tool == d.tool) time /= held.speed
        val tierOk = d.tier == 0 || (held.tool == Tool.PICK && held.tier >= d.tier)
        if (!tierOk) time *= 3.5f
        if (peoples.knows(com.spyderrex.sigilwild.engine.Art.QUICKHANDS)) time *= 0.8f
        mineT += dt / max(0.05f, time)
        if (rnd.nextFloat() < dt * 10) chips(ray.x + 0.5f, ray.y + 0.5f, ray.z + 0.5f, ray.block, 1)
        strikeT -= dt; if (strikeT <= 0f && time > 0.3f) { strikeT = 0.32f; sound(Foley.strike(d.id), ray.x + 0.5f, ray.z + 0.5f, 0.95f) }
        if (mineT >= 1f) {
            mineT = 0f
            breakBlock(ray.x, ray.y, ray.z, tierOk)
            if (held.tool != Tool.NONE && (ts >= 0 || selected >= 0)) wearTool(1, if (ts >= 0) ts else selected)
        }
    }

    private var mineLatch = 0
    /** The tool your character shows while working (picked for you). */
    @Volatile var shownTool = 0
    private var warnT = 0L
    private var pickAt = 0L; private var pickX = 0; private var pickZ = 0
    private fun mineGroup(id: Int) = when { id == B.LOOSE_STONES || id == B.FALLEN_BRANCH -> 1; id == B.URN -> 4; B.shape[id and 255] == com.spyderrex.sigilwild.engine.Shape.CROSS && !B.solid[id and 255] -> 2; else -> 3 }
    private fun looseNear(x: Int, y: Int, z: Int): IntArray? {
        for ((dx, dz) in listOf(0 to 0, 1 to 0, -1 to 0, 0 to 1, 0 to -1)) for (dy in intArrayOf(0, 1, -1)) { val id = world.get(x + dx, y + dy, z + dz); if (id == B.LOOSE_STONES || id == B.FALLEN_BRANCH) return intArrayOf(x + dx, y + dy, z + dz) }
        return null
    }
    /** The best tool of a kind in your pack, or -1. */
    fun toolSlot(tool: Int): Int {
        if (tool == Tool.NONE) return -1
        var best = -1; var bs = 0f
        for (i in 0 until inv.size) { if (inv.counts[i] <= 0) continue; val d = I.def(inv.ids[i]); if (d.tool != tool) continue; val k = d.tier * 10f + d.speed + (if (i == selected) 0.5f else 0f); if (k > bs) { bs = k; best = i } }
        return best
    }
    /** Has this block been changed from how the world made it? (Then it's probably yours.) */
    fun isEdit(x: Int, y: Int, z: Int) = world.edits[(x shr 4).toLong() shl 32 or ((z shr 4).toLong() and 0xffffffffL)]?.containsKey(Chunk.idx(x and 15, y, z and 15)) == true
    /** Things that can't be broken by a stray blow. Says why. */
    fun keepsafe(x: Int, y: Int, z: Int, id: Int): Boolean {
        val why = when {
            delve.essential(x, y, z, id) -> "That holds this place together. It can't be broken."
            id == B.HEARTH && hasHome && x == homeX && y == homeY && z == homeZ -> "Your Hearth is the heart of your home. To move it, tap it and choose Pack up the Hearth."
            id == B.CHEST && (chests[pack(x, y, z)]?.let { c -> (0 until c.size).any { c.counts[it] > 0 } } ?: !marks.containsKey(pack(x, y, z))) -> "This chest isn't empty. Open it and take what's inside first."
            else -> return false
        }
        val now = System.currentTimeMillis(); if (now - warnT > 2500) { warnT = now; say(why); sound(Sfx.BLOCK, x + 0.5f, z + 0.5f, 0.8f) }
        return true
    }

    private fun shoot(wc: Int) {
        val sx = player.x - sin(camYaw) * 0.3f; val sy = player.y + 1.5f; val sz = player.z + cos(camYaw) * 0.3f
        // aim at the point the crosshair looks at
        val tgt = rangedMob ?: targetMob
        val aimD = if (tgt != null) { val cx = tgt.x - camPos[0]; val cy = tgt.y + tgt.height * 0.5f - camPos[1]; val cz = tgt.z - camPos[2]; max(camBack + 1f, sqrt(cx * cx + cy * cy + cz * cz)) } else if (ray.hit) ray.dist else 30f + camBack
        val am = actMob?.takeIf { actKind == Act.STRIKE } ?: (if (tgt != null && (ray.dist > aimD + 2f || !ray.hit) && tgt === targetMob) tgt else null)
        val tx = am?.x ?: (camPos[0] + camDir[0] * aimD); val ty = am?.let { it.y + it.height * 0.6f } ?: (camPos[1] + camDir[1] * aimD); val tz = am?.z ?: (camPos[2] + camDir[2] * aimD)
        var dx = tx - sx; var dy = ty - sy; var dz = tz - sz
        val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f); dx /= l; dy /= l; dz /= l
        if (wc == WClass.GUN) {
            if (hotT > 0f) { attackCd = 0.1f; return }
            val id = weaponId(); attackCd = gs.interval; val rocket = id == I.THUNDER_TUBE; val sp = if (rocket) 34f else 58f; val wild = if (rocket) 0f else heat * 0.03f
            projectiles.add(Projectile(sx, sy, sz, (dx + (rnd.nextFloat() - 0.5f) * wild) * sp, (dy + (rnd.nextFloat() - 0.5f) * wild) * sp, (dz + (rnd.nextFloat() - 0.5f) * wild) * sp, gs.damage.toInt().coerceAtLeast(1), if (rocket) 0xFFFF8A4A else if (id == I.STORM_RIFLE) 0xFF9AE0FF else 0xFFFFE08A, src = WClass.GUN, gravity = 0f).also { if (rocket) it.boom = 3.8f })
            if (rocket) { sound(Sfx.CANNON, pitch = 1.1f); sound(Sfx.THRUST, pitch = 1.3f); shake = max(shake, 0.12f) } else sound(Sfx.LASER, pitch = if (id == I.STORM_RIFLE) 1.2f else 1f)
            heat += if (rocket) 0f else if (id == I.STORM_RIFLE) 0.036f else 0.045f
            if (heat >= 1f) { heat = 1f; hotT = 1.7f; sound(Sfx.STEAM, pitch = 1.2f); tip("heat", "Your gun is too hot, and needs a couple of seconds. Fire in bursts and it never stops.") }
        } else if (wc == WClass.BOW) {
            attackCd = gs.interval * (if (perk(Skill.ARCHERY, 10)) 0.8f else 1f)
            if (!inv.remove(I.ARROW, 1)) { say("You have no arrows. Make them from sticks and flint."); attackCd = 1.5f; return }
            val steady = perk(Skill.ARCHERY, 5)
            val sp = if (steady) 40f else 32f; val grav = if (steady) 6f else 9f
            val lift = aimD * grav / (2f * sp) * 0.9f
            projectiles.add(Projectile(sx, sy, sz, dx * sp, dy * sp + lift, dz * sp, gs.damage.toInt(), 0xFFB08A5A, arrow = true, src = WClass.BOW, gravity = grav))
            sound(Sfx.BOW)
            if (perk(Skill.ARCHERY, 20) && rnd.nextFloat() < 0.25f) projectiles.add(Projectile(sx, sy + 0.1f, sz, (dx + 0.03f) * sp, dy * sp + lift, (dz - 0.03f) * sp, gs.damage.toInt(), 0xFFB08A5A, arrow = true, src = WClass.BOW, gravity = grav))
        } else {
            attackCd = gs.interval
            val cost = 2f * (if (perk(Skill.SORCERY, 20)) 0.85f else 1f) * (if (hero.calling == Calling.EMBERSAGE) 0.75f else 1f)
            if (mana < cost) { say("Not enough will for a bolt."); attackCd = 1f; return }
            mana -= cost
            projectiles.add(Projectile(sx, sy, sz, dx * 26f, dy * 26f, dz * 26f, gs.damage.toInt(), 0xFFC89BFF, src = WClass.WAND))
            sound(Sfx.BOLT)
            train(Skill.SORCERY, 1)
        }
        wearWeapon(1)
    }

    /** One blow (or arrow, or bolt) landing on a creature. */
    fun strike(m: Mob, base: Float, src: Int, main: Boolean) {
        if (m.tame || m.hid) return      // never your own
        arcana.struck(m)
        var dmg = base
        val skill = when { WClass.isBlade(src) -> Skill.BLADES; WClass.isHeavy(src) -> Skill.HEAVY; src == WClass.BOW || src == WClass.GUN -> Skill.ARCHERY; src == WClass.WAND || src < 0 -> Skill.SORCERY; else -> null }
        val lv = if (skill != null) skillLv(skill) else 0
        dmg *= when (skill) { Skill.SORCERY -> 1f + lv * 0.025f; null -> 1f; else -> 1f + lv * 0.03f }
        if (skill == Skill.HEAVY && perk(Skill.HEAVY, 5)) dmg *= 1.1f
        if (m.type.animal) dmg *= 1f + gs.vsAnimal
        if (!m.type.animal && m.type.hostile) dmg *= 1f + gs.vsHollow
        if (src >= 0 && gs.fire > 0f) { dmg *= 1f + gs.fire; m.burned = 3f }
        if (src >= 0 && gs.slow > 0f) m.slowT = max(m.slowT, gs.slow)
        // Warden plate turns light blows; heavy weapons smash through
        dmg *= foes.soften(m, WClass.isHeavy(src) || src < 0 || src == WClass.WAND)
        if (m.type == MobType.WARDEN) dmg *= if (WClass.isHeavy(src)) (if (perk(Skill.HEAVY, 10)) 1.35f else 1.2f) else 0.7f
        var crit = gs.crit + (if (skill == Skill.BLADES) lv * 0.005f + (if (perk(Skill.BLADES, 5)) 0.05f else 0f) else 0f) + (if (src == WClass.BOW && perk(Skill.ARCHERY, 30)) 0.2f else 0f)
        if (src < 0) crit = 0f
        val isCrit = rnd.nextFloat() < crit
        if (isCrit) {
            dmg *= if (skill == Skill.BLADES && perk(Skill.BLADES, 30)) 2.3f else 1.8f
            if (skill == Skill.BLADES && perk(Skill.BLADES, 20)) m.bleedT = 4f
            for (i in 0 until 8) particles.add(Particle(m.x, m.y + m.height * 0.7f, m.z, rnd.nextFloat() * 5 - 2.5f, rnd.nextFloat() * 4, rnd.nextFloat() * 5 - 2.5f, 0.5f, 0xFFFFD040.toInt(), 0.09f, 4f, true))
        }
        // weaknesses: fire, frost and heavy blows each bite some foes harder
        val elem = if (src >= 0 && gs.fire > 0f) Weak.FIRE else if (src >= 0 && gs.slow > 0f) Weak.ICE else if (skill == Skill.HEAVY) Weak.HEAVY else 0
        val wk = if (elem != 0) Weak.mul(m.type, elem) else 1f
        dmg *= wk
        if (inParty(Trade.SMITH)) dmg *= 1.1f
        if (src >= 0 && main) dmg *= arcana.blade(m)
        // a foe that hasn't noticed you takes the full weight of the blow
        val sneak = main && src >= 0 && !m.aggro && m.type.hostile && !m.type.boss
        if (sneak) dmg *= if (WClass.shoots(src)) 2f else 3f
        val dealt = max(1, dmg.toInt())
        burst.add((dealt * 0.22f).coerceIn(1f, 7f))
        if (sneak) { pop(m.x, m.y + m.height + 0.7f, m.z, "Sneak attack!", 0xFFB8A8FF.toInt()); bump("sneak") }
        else if (wk > 1f) pop(m.x, m.y + m.height + 0.7f, m.z, "Weak!", 0xFFFF9A40.toInt()) else if (wk < 1f) pop(m.x, m.y + m.height + 0.7f, m.z, "Resists", 0xFF9AA8B8.toInt())
        m.hp -= dealt; m.hurt = 0.3f
        if (gs.lifesteal > 0f && src >= 0) hp = min(maxHp.toFloat(), hp + dealt * gs.lifesteal)
        val kx = m.x - player.x; val kz = m.z - player.z; val kl = sqrt(kx * kx + kz * kz) + 0.01f
        val kb = (when (src) { WClass.MACE -> 8f; WClass.AXE -> 5f; WClass.SPEAR -> 5f; WClass.SWORD -> 3.5f; WClass.DAGGER, WClass.NONE -> 2f; WClass.GUN -> 0.6f; else -> 2f }) * (if (m.champion) 0.4f else 1f)
        if (!foes.moves(m)) { m.vx += kx / kl * kb; m.vz += kz / kl * kb }; if (!foes.moves(m) && main && src != WClass.BOW && src != WClass.GUN && src != WClass.DAGGER) m.vy = 3f
        // a solid hit staggers them for a moment
        if (src != WClass.GUN) { if (m.windT > 0f && (isCrit || sneak || WClass.isHeavy(src) && !m.champion)) { m.windT = 0f; m.attackCd = max(m.attackCd, 0.7f) } else if (m.windT <= 0f) m.attackCd = max(m.attackCd, 0.3f) }
        pop(m.x, m.y + m.height + 0.2f, m.z, if (isCrit) "$dealt!" else "$dealt", if (isCrit) 0xFFFFD040.toInt() else 0xFFFFFFFF.toInt())
        sound(if (isCrit) Sfx.CRIT else if (src == WClass.SWORD || src == WClass.DAGGER || src == WClass.AXE) Sfx.SLASH else Sfx.HIT, m.x, m.z); score.hurt(m)
        m.aggro = m.type.hostile || m.type.neutral; m.flee = 4f
        if (src >= 0 && main && m.hp > 0) arcana.struck(m, dealt)
        if (m.dead) return
        for (i in 0 until 5) particles.add(Particle(m.x, m.y + m.height * 0.6f, m.z, rnd.nextFloat() * 3 - 1.5f, rnd.nextFloat() * 3, rnd.nextFloat() * 3 - 1.5f, 0.4f, if (m.type == MobType.HOLLOW) 0xFF6A5A8A.toInt() else 0xFFD04040.toInt(), 0.08f))
        if (gs.fire > 0f && src >= 0) for (i in 0 until 4) particles.add(Particle(m.x, m.y + m.height * 0.5f, m.z, rnd.nextFloat() * 2 - 1, rnd.nextFloat() * 3, rnd.nextFloat() * 2 - 1, 0.5f, 0xFFFF8030.toInt(), 0.08f, -1f, true))
        if (skill != null && main) train(skill, if (skill == Skill.SORCERY) 1 else 3)
        if (m.hp <= 0) { kill(m); if (skill != null) train(skill, 3 + m.level + (if (m.champion) 15 else 0)) }
    }

    /** Burning and bleeding. */
    private fun tickDots(m: Mob, dt: Float) {
        m.burned -= dt; m.bleedT -= dt
        m.dotAcc += dt * ((if (m.burned > 0f) 4f else 0f) + (if (m.bleedT > 0f) 3f else 0f))
        if (m.burned > 0f && rnd.nextFloat() < dt * 10) particles.add(Particle(m.x, m.y + m.height * 0.6f, m.z, rnd.nextFloat() - 0.5f, 1.5f, rnd.nextFloat() - 0.5f, 0.5f, 0xFFFF7020.toInt(), 0.07f, -1f, true))
        if (m.dotAcc >= 1f) { val k = m.dotAcc.toInt(); m.dotAcc -= k; m.hp -= k; m.hurt = 0.1f; if (m.hp <= 0) kill(m) }
    }

    private fun wearTool(n: Int, s: Int = selected) {
        val d = I.def(inv.ids[s])
        if (d.durability <= 0 || inv.counts[s] <= 0) return
        inv.wear[s] += n
        if (inv.wear[s] >= Gear.durability(inv.ids[s], inv.meta[s])) { say("Your ${Gear.name(inv.ids[s], inv.meta[s])} breaks."); inv.takeFrom(s, inv.counts[s]) }
    }

    private fun wearWeapon(n: Int) {
        if (equip[Slot.WEAPON] == 0) { if (weaponId() != 0) wearTool(n); return }
        equipWear[Slot.WEAPON] += n
        val dur = Gear.durability(equip[Slot.WEAPON], equipMeta[Slot.WEAPON])
        if (equipWear[Slot.WEAPON] == dur - 40) say("Your ${I.name(equip[Slot.WEAPON])} is badly worn. Repair it at a Workbench.")
        if (equipWear[Slot.WEAPON] >= dur) {
            say("Your ${Gear.name(equip[Slot.WEAPON], equipMeta[Slot.WEAPON])} breaks!")
            equip[Slot.WEAPON] = 0; equipMeta[Slot.WEAPON] = 0; equipWear[Slot.WEAPON] = 0
        }
    }

    fun breakBlock(x: Int, y: Int, z: Int, drop: Boolean) {
        val id = world.get(x, y, z)
        if (id <= 0) return
        if (id == B.LOOSE_STONES || id == B.FALLEN_BRANCH) { pickAt = System.currentTimeMillis(); pickX = x; pickZ = z }
        val set = timber.planted(x, y, z); val grew = !set && timber.grew(x, y, z, id); val wood = grew && timber.timber(x, y, z, id)
        if (!world.set(x, y, z, B.AIR)) return
        if (grew) timber.cut(x, y, z, player.x, player.z, whole = wood) else if (set) timber.cutPlanted(x, y, z, player.x, player.z)
        lights.remove(pack(x, y, z)); marks.remove(pack(x, y, z))
        sound(if (id == B.URN) Sfx.URN else Foley.broken(if (wood) B.LOG else id), x + 0.5f, z + 0.5f)
        if (id == B.HEARTH && hasHome && x == homeX && y == homeY && z == homeZ) { hasHome = false; say("Your Hearth goes cold. Your people will wait for a new one.") }
        chips(x + 0.5f, y + 0.5f, z + 0.5f, id, 10)
        // a chest spills its contents
        if (id == B.CHEST) chestAt(x, y, z)
        chests.remove(pack(x, y, z))?.let { c -> for (i in 0 until c.size) if (c.counts[i] > 0) give(c.ids[i], c.counts[i], false, c.meta[i], c.wear[i]) }
        if (wood && timber.odd(id)) { give(B.LOG, 1, true); return }
        if (!drop) { say("Too hard. You need a better pick."); return }
        val d = B.def(id)
        // the other half of a door comes away too
        if (id == B.DOOR || id == B.DOOR_OPEN) for (dy in intArrayOf(-1, 1)) { val o = world.get(x, y + dy, z); if (o == B.DOOR || o == B.DOOR_OPEN) world.set(x, y + dy, z, B.AIR) }
        // crops on farmland come away when the soil is broken
        if (id == B.FARMLAND) { val up = world.get(x, y + 1, z); if (up == B.CROPS || up == B.ROOTS || up == B.SPROUT_WHEAT || up == B.SPROUT_ROOT) { world.set(x, y + 1, z, B.AIR); planted.remove(pack(x, y + 1, z)) } }
        when (id) {
            B.GRAVEL -> if (rnd.nextFloat() < 0.3f) give(I.FLINT, 1, true) else give(B.GRAVEL, 1, true)
            B.LEAVES, B.VIOLET_LEAVES -> { if (rnd.nextFloat() < 0.12f) give(I.STICK, 1, true); if (id == B.VIOLET_LEAVES && rnd.nextFloat() < 0.05f) give(I.GLIMMER, 1) }
            B.TALL_GRASS, B.REED -> { if (rnd.nextFloat() < 0.6f) give(I.FIBER, 1 + (if (perk(Skill.SURVIVAL, 5) && rnd.nextBoolean()) 1 else 0), true); if (id == B.TALL_GRASS && rnd.nextFloat() < 0.12f) give(I.SEEDS, 1) }
            B.BERRY_BUSH -> give(I.DUSKBERRY, 2 + rnd.nextInt(2) + (if (perk(Skill.SURVIVAL, 5)) 1 else 0), true)
            B.URN -> breakUrn(x, y, z)
            B.CROPS -> { give(I.WHEAT, 1 + rnd.nextInt(2), true); give(I.SEEDS, 1 + rnd.nextInt(2)); bump("harvest") }
            B.LOOSE_STONES -> { give(B.COBBLE, 1 + (if (rnd.nextFloat() < 0.5f) 1 else 0), true); if (rnd.nextFloat() < 0.25f) give(I.FLINT, 1, true); bump("stones") }
            B.FALLEN_BRANCH -> { give(I.STICK, 2 + rnd.nextInt(2), true); if (rnd.nextFloat() < 0.3f) give(I.FIBER, 1, true) }
            B.ROOTS -> { give(I.EMBERROOT, 2 + rnd.nextInt(2), true); bump("harvest") }
            B.SPROUT_WHEAT -> give(I.SEEDS, 1)
            B.SPROUT_ROOT -> give(I.EMBERROOT, 1)
            B.MOONBLOOM -> { give(B.MOONBLOOM, 1, true); if (rnd.nextFloat() < 0.3f) give(I.GLIMMER, 1) }
            B.GEM_ROCK -> { give(B.COBBLE, 1, true); if (rnd.nextFloat() < 0.14f) { give(I.GLIMMER, 1, true); sound(Sfx.CHIME, pitch = 1.3f) } }
            B.GEM_V, B.GEM_C -> if (rnd.nextFloat() < 0.35f) give(I.GLIMMER, 1, true)
            B.AETHER_ORE -> give(I.AETHER, 1 + if (rnd.nextFloat() < 0.3f) 1 else 0, true)
            B.CLAM -> { give(I.SHELL, 2, true); if (rnd.nextFloat() < 0.5f) { give(I.PEARL, 1, true); sound(Sfx.CHIME); if (stat("gather_${I.PEARL}") <= 1) tip("pearl", "A pearl! The harbor wants them for building things that go deep, traders pay well for them, and there are people down there who like them too.") } else say("Nobody's home, and nobody's left a pearl.") }
            B.NODULES -> { give(I.IRON, 2 + rnd.nextInt(3), true); val q = rnd.nextFloat(); if (q < 0.25f) give(I.GOLD, 1) else if (q < 0.55f) give(I.BRASS_INGOT, 1) else if (q < 0.65f) give(I.STAR_METAL, 1) }
            B.KELP, B.KELP_TOP -> { var up = y + 1; var n = 1; while (up < Chunk.H && world.get(x, up, z).let { it == B.KELP || it == B.KELP_TOP }) { world.set(x, up, z, B.WATER); up++; n++ }; give(I.KELP, 1 + n / 3, true) }
            else -> if (d.drop >= 0) give(d.drop, 1, true)
        }
        // water flows into the hole from beside or above
        for ((dx, dy, dz) in listOf(Triple(1, 0, 0), Triple(-1, 0, 0), Triple(0, 0, 1), Triple(0, 0, -1), Triple(0, 1, 0))) if (world.get(x + dx, y + dy, z + dz).let { it >= 0 && B.wet[it] }) { world.set(x, y, z, B.WATER); break }
    }

    fun give(id: Int, n: Int, gathered: Boolean = false, meta: Int = 0, wear: Int = 0) {
        if (gathered) { bump("gather_$id", n); if (rnd.nextFloat() < 0.5f) train(Skill.SURVIVAL, 1) }
        val n = if (gathered && inParty(Trade.FORAGER) && rnd.nextFloat() < 0.3f) n + 1 else n
        val left = inv.add(id, n, meta, wear)
        if (left < n) say(if (Gear.isGear(id)) "+ ${Gear.name(id, meta)} (${Rarity.names[Gear.rarity(meta)]})" else "+${n - left} ${I.name(id)}${needs.note(id)}")
        if (left > 0) {
            say("Your pack is full. It falls at your feet.")
            drops.add(Drop(player.x, player.y + 1f, player.z, id, left, meta))
        }
    }

    /** Drops something on the ground near a point; gear glows by its rarity. */
    fun dropAt(x: Float, y: Float, z: Float, id: Int, n: Int, meta: Int = 0) {
        drops.add(Drop(x, y + 0.5f, z, id, n, meta).also { it.vy = 5f })
    }

    private fun stepDrops(dt: Float) {
        for (d in drops) {
            d.t += dt; d.life -= dt
            if (d.life <= 0f) { drops.remove(d); continue }
            d.vy -= 18f * dt * worlds.gravity()
            val ny = d.y + d.vy * dt
            val below = world.get(floor(d.x).toInt(), floor(ny).toInt(), floor(d.z).toInt())
            if (below < 0 || B.solid[below] || B.wet[below]) { d.vy = 0f; if (below < 0 || !B.wet[below]) d.y = floor(ny) + 1f else d.y = ny + 0.02f } else d.y = ny
            val dx = d.x - player.x; val dy = d.y - (player.y + 0.6f); val dz = d.z - player.z
            if (d.t > 0.6f && dx * dx + dy * dy + dz * dz < 2.2f && !dead) {
                val left = inv.add(d.id, d.n, d.meta)
                if (left < d.n) {
                    drops.remove(d); if (d.found) bump("gather_${d.id}", d.n - left)
                    sound(if (Gear.isGear(d.id)) Sfx.LOOT else Sfx.PICKUP)
                    say(if (Gear.isGear(d.id)) "You pick up the ${Gear.name(d.id, d.meta)} (${Rarity.names[Gear.rarity(d.meta)]})." else "+${d.n} ${I.name(d.id)}${needs.note(d.id)}")
                    if (left > 0) drops.add(Drop(d.x, d.y, d.z, d.id, left, d.meta).also { it.found = d.found })
                    if (Gear.isGear(d.id)) bump("loot_gear")
                } else if (rnd.nextFloat() < dt) say("Your pack is full.")
            }
            if (Gear.isGear(d.id) && Gear.rarity(d.meta) >= 2 && rnd.nextFloat() < dt * 6) particles.add(Particle(d.x, d.y + 0.2f, d.z, 0f, 1.4f, 0f, 0.8f, Rarity.colors[Gear.rarity(d.meta)].toInt(), 0.06f, -0.5f, true))
        }
    }

    private fun breakUrn(x: Int, y: Int, z: Int) {
        bump("urn")
        val r = Random(Noise.hashInt(x, y, z, seed + 5))
        val tier = (sqrt(x.toFloat() * x + z.toFloat() * z) / 420f).toInt().coerceAtMost(3)
        when (r.nextInt(10)) {
            0, 1 -> give(I.ARROW, 3 + r.nextInt(5))
            2 -> give(I.GLIMMER, 1 + r.nextInt(2))
            3 -> give(I.IRON, 1 + r.nextInt(2))
            4 -> give(I.COAL, 2 + r.nextInt(3))
            5 -> give(I.BONE, 2)
            6 -> give(I.BANDAGE, 2)
            7 -> give(if (tier >= 2) I.AETHER else I.FLINT, 1 + r.nextInt(2))
            8 -> give(I.HEAL_DRAUGHT, 1)
            else -> say("The urn holds only dust.")
        }
        if (r.nextFloat() < 0.07f) { val (gid, gm) = Gear.loot(r, tier); dropAt(x + 0.5f, y.toFloat(), z + 0.5f, gid, 1, gm) }
        for (i in 0 until 10) particles.add(Particle(x + 0.5f, y + 0.4f, z + 0.5f, rnd.nextFloat() * 3 - 1.5f, rnd.nextFloat() * 3, rnd.nextFloat() * 3 - 1.5f, 0.7f, 0xFFB0663C.toInt(), 0.08f))
    }

    fun kill(m: Mob) {
        m.dead = true; m.hp = 0; m.deathT = 0f
        if (m.type.hostile) { burst.add(5f); bump("slain_all") }
        if (m.grudge) falls.avenged(m)
        if (m.quarry == Caves.TAG) caves.killed(m)
        when (m.type) {
            MobType.MOSSBACK -> { give(I.RAW_MEAT, 1 + rnd.nextInt(2)); give(I.HIDE, 1) }
            MobType.HOLLOW -> { give(I.BONE, 1); if (rnd.nextFloat() < 0.35f) give(I.GLIMMER, 1); gainXp(2) }
            MobType.CRAWLER -> { give(I.FIBER, 2); if (rnd.nextFloat() < 0.25f) give(I.GLIMMER, 1); gainXp(2) }
            MobType.WARDEN -> { give(I.GLIMMER, 2); give(I.AETHER, 1 + rnd.nextInt(2)); gainXp(6); say("The Warden comes apart like old cloth.") }
            MobType.FROSTWOLF -> { give(I.FUR, 1); give(I.RAW_MEAT, 1); gainXp(2) }
            MobType.WISP -> { give(I.GLIMMER, 1); gainXp(1) }
            MobType.RABBIT -> { give(I.RAW_MEAT, 1); if (rnd.nextFloat() < 0.5f) give(I.FUR, 1); gainXp(1) }
            MobType.BOAR -> { give(I.RAW_MEAT, 2); give(I.HIDE, 1); if (rnd.nextFloat() < 0.6f) give(I.TUSK, 1); gainXp(3) }
            MobType.DUSKFOWL -> { give(I.RAW_MEAT, 1); give(I.FEATHER, 2 + rnd.nextInt(2)); if (rnd.nextFloat() < 0.4f) give(I.EGG, 1); gainXp(1) }
            MobType.BEAR -> { give(I.RAW_MEAT, 3); give(I.FUR, 2 + rnd.nextInt(2)); give(I.BONE, 1); gainXp(6); say("The great bear falls. You will eat well.") }
            MobType.ELK -> { give(I.RAW_MEAT, 3); give(I.HIDE, 2); give(I.BONE, 1); gainXp(3) }
            MobType.SKINK -> { give(I.RAW_MEAT, 1); give(I.HIDE, 1); gainXp(1) }
            MobType.TOAD -> { give(I.RAW_MEAT, 1); if (rnd.nextFloat() < 0.3f) give(I.GLIMMER, 1); gainXp(1) }
            MobType.FOX -> { give(I.FUR, 1 + rnd.nextInt(2)); gainXp(2) }
            MobType.RAM -> { give(I.RAW_MEAT, 2); give(I.WOOL, 2 + rnd.nextInt(2)); if (rnd.nextFloat() < 0.4f) give(I.HIDE, 1); gainXp(2) }
            MobType.CRAB -> { give(I.RAW_FISH, 1); gainXp(1) }
            MobType.FISH -> { bump("fish"); give(I.RAW_FISH, 1 + (if (rnd.nextFloat() < 0.3f) 1 else 0)); gainXp(1) }
            MobType.TURTLE -> { give(I.RAW_MEAT, 1); give(B.REED, 2); gainXp(2) }
            MobType.HERON -> { give(I.FEATHER, 2 + rnd.nextInt(2)); give(I.RAW_MEAT, 1); gainXp(1) }
            MobType.CAT, MobType.DOG, MobType.OTTER -> { give(I.FUR, 1); gainXp(1) }
            MobType.OWL -> { give(I.FEATHER, 2 + rnd.nextInt(3)); gainXp(1) }
            MobType.NEWT -> { give(I.EMBER_GLAND, 1); gainXp(2) }
            MobType.SHAMBLER -> { give(B.MUSHROOM, 3 + rnd.nextInt(3)); if (rnd.nextFloat() < 0.4f) give(I.GLIMMER, 1); gainXp(4) }
            MobType.CINDER_HOUND -> { give(I.HIDE, 1); give(I.EMBER_GLAND, 1); gainXp(5) }
            MobType.MOTH -> { give(I.GLIMMER, 1 + rnd.nextInt(2)); gainXp(1) }
            MobType.CUTTER -> { if (rnd.nextBoolean()) give(I.ARROW, 4 + rnd.nextInt(6)); if (rnd.nextFloat() < 0.5f) give(I.IRON, 1 + rnd.nextInt(2)); if (rnd.nextFloat() < 0.4f) give(I.BANDAGE, 2); gainXp(4); bump("kill_cutter") }
            MobType.SURVIVOR, MobType.PEDDLER, MobType.PILGRIM, MobType.LAMPLIGHTER, MobType.RAVEN, MobType.GRAZER, MobType.GLIDER, MobType.STALKER, MobType.TITAN -> {}
            MobType.RUST_KNIGHT -> { give(I.IRON, 2 + rnd.nextInt(3)); if (rnd.nextFloat() < 0.25f) give(I.STEEL, 1); gainXp(9) }
            MobType.GRAVEMAW -> { give(I.HIDE, 3); give(I.TUSK, 1 + rnd.nextInt(2)); give(I.RAW_MEAT, 3); gainXp(12) }
            MobType.HEXER -> { give(I.GLIMMER, 2 + rnd.nextInt(3)); if (rnd.nextFloat() < 0.4f) give(I.AETHER, 1); gainXp(9) }
            MobType.SHADE -> { give(I.GLIMMER, 1 + rnd.nextInt(2)); gainXp(7) }
            MobType.DRAKE -> { give(I.EMBER_GLAND, 2); give(I.HIDE, 2); if (rnd.nextFloat() < 0.35f) give(I.AETHER, 1); gainXp(14) }
            MobType.SOLDIER -> { if (rnd.nextFloat() < 0.4f) give(I.SILVER, 3 + rnd.nextInt(6)); if (rnd.nextFloat() < 0.12f) give(I.IRON, 1); gainXp(4) }
            MobType.DRONE -> { if (rnd.nextFloat() < 0.5f) give(I.BRASS_INGOT, 1); if (rnd.nextFloat() < 0.08f) give(I.SHEAR_CORE, 1); gainXp(5) }
            MobType.TROOPER -> { if (rnd.nextFloat() < 0.12f) give(I.SHEAR_CORE, 1); if (rnd.nextFloat() < 0.35f) give(I.STAR_METAL, 1); if (rnd.nextFloat() < 0.3f) give(I.SILVER, 8); gainXp(8) }
            MobType.COLOSSUS, MobType.ASHWYRM, MobType.THUNDERHORN, MobType.BROODMOTHER, MobType.WALKER, MobType.SANDMAW, MobType.GALLOWROOT, MobType.WINTER -> { if (m.type == MobType.WALKER) { give(I.SHEAR_CORE, 2); give(I.STAR_METAL, 3) }; bump("boss"); sound(Sfx.ROAR, m.x, m.z, 0.45f); shake = max(shake, 0.6f) }
            MobType.SEALIFE, MobType.SEAHUNTER, MobType.DEEPKING -> sea.life.caught(m)
            MobType.MERROW -> {}
            MobType.STRIDER -> { give(I.FEATHER, 4); give(I.RAW_MEAT, 2); gainXp(2) }
            MobType.BONEGUARD -> { give(I.BONE, 2 + rnd.nextInt(3)); if (rnd.nextFloat() < 0.3f) give(I.ARROW, 4); gainXp(4) }
            MobType.DUNE_RIPPER, MobType.GALESHRIEK, MobType.CANDLE, MobType.SKITTERLING, MobType.BLOATCAP, MobType.DROWNED, MobType.RIMEWRAITH, MobType.BRIARBACK, MobType.TROLL, MobType.GRAVECALLER, MobType.BRUTE, MobType.FIREBRAND, MobType.MIMIC, MobType.IMP, MobType.GAZER -> nightfolk.spoils(m)
            MobType.CHANDLER, MobType.TOLLER, MobType.LOOMKEEPER, MobType.SNIP, MobType.SEVER, MobType.UNRAVELED -> { if (guardians.over(m)) { (dungeon ?: com.spyderrex.sigilwild.engine.Dungeon.at(seed, floor(m.x).toInt(), floor(m.z).toInt(), world.gen))?.let { bossesDown.add(it.key) }; say("${guardians.barTitle(m)} ${if (m.type == MobType.SNIP || m.type == MobType.SEVER) "are" else "is"} no more!" + (if (deep.active) "" else " The chest is unbound.")) }; guardians.spoils(m) }
            MobType.HUNTSMAN -> nights.huntsman(m)
            MobType.HOLLOW_KING, MobType.BONE_MATRIARCH, MobType.THORN_MOTHER -> {
                (dungeon ?: com.spyderrex.sigilwild.engine.Dungeon.at(seed, floor(m.x).toInt(), floor(m.z).toInt(), world.gen))?.let { bossesDown.add(it.key) }
                bump("boss"); gainXp(60 + m.level * 5)
                repeat(2) { k -> val (gid, gm) = Gear.loot(rnd, 3, 1, 3); dropAt(m.x + k - 0.5f, m.y + 0.5f, m.z, gid, 1, gm) }
                dropAt(m.x, m.y + 0.5f, m.z + 0.6f, I.AETHER, 4 + rnd.nextInt(3)); dropAt(m.x, m.y + 0.5f, m.z - 0.6f, I.ECHO, 1)
                say("${m.title} is destroyed!" + (if (deep.active) "" else " Its chest is unbound.")); sound(Sfx.VICTORY)
                val asp = when (m.type) { MobType.HOLLOW_KING -> Aspect.KING; MobType.BONE_MATRIARCH -> Aspect.MATRIARCH; else -> Aspect.THORN }
                if (stat("kill_${m.type.name}") == 0 || rnd.nextFloat() < 0.4f) arcana.find(Where.CATACOMB, "It was in the guardian's keeping, and the guardian isn't keeping anything now.") else arcana.rune("It was set in the floor, under where the guardian stood.")
                if (stat("kill_${m.type.name}") == 0) reading = "${asp.title.uppercase()}\n\nThe guardian comes apart into threads of light, and the threads don't fade. They wind around your wrist and stay.\n\nYou can now call this Aspect: ${asp.move}. ${asp.desc}\n\nWhen your Threadburst gauge is full, it answers. Choose it in Spells."
                mobs.filter { !it.dead && it.type.hostile && it.distTo(m) < 14f }.forEach { it.dead = true; it.deathT = 0f }
            }
        }
        bump("kill_${m.type.name}"); arcana.fell(m); nightfolk.fell(m)
        deep.onKill(m); worlds.onKill(m); towns.slain(m)
        score.died(m)
        if (m.type.animal) { bump("kill_animal"); train(Skill.SURVIVAL, 2) }
        // creatures carry weapons, armor and trinkets
        val tier = (m.level / 2).coerceIn(0, 3)
        val gearChance = when {
            m.fin != null -> if (m.type.boss) 1f else 0f
            m.champion -> 1f
            m.type == MobType.WARDEN || m.type == MobType.MIMIC || m.type == MobType.TROLL -> 0.4f
            m.type == MobType.SKITTERLING -> 0.02f; m.type == MobType.CANDLE -> 0f
            m.type == MobType.CUTTER -> 0.25f
            m.type == MobType.BONEGUARD -> 0.15f
            m.raider -> 0.12f
            m.type.hostile -> 0.14f + m.level * 0.012f + rule.luck * 0.3f
            m.type == MobType.BEAR -> 0.12f
            m.type == MobType.BOAR || m.type == MobType.FROSTWOLF -> 0.04f
            else -> 0f
        }
        if (gearChance > 0.05f && m.type.hostile) gearPity++
        val lucky = if (rnd.nextFloat() < rule.luck) 1 else 0
        if (rnd.nextFloat() < gearChance || (gearChance > 0.05f && m.type.hostile && gearPity >= 5)) {
            gearPity = 0
            val (gid, gm) = Gear.loot(rnd, tier + (if (m.champion) 1 else 0), (if (m.champion) 1 else 0) + lucky, if (m.champion) 2 else 0)
            if (m.fin != null) give(gid, 1, false, gm) else dropAt(m.x, m.y + 0.5f, m.z, gid, 1, gm)
        }
        if (m.champion) {
            bump("champion")
            gainXp(10 + m.level * 2)
            if (rnd.nextFloat() < 0.5f) { val (gid, gm) = Gear.loot(rnd, tier + 1); dropAt(m.x + 0.4f, m.y + 0.5f, m.z, gid, 1, gm) }
            dropAt(m.x, m.y + 0.5f, m.z - 0.4f, I.GLIMMER, 3 + rnd.nextInt(3))
            if (tier >= 1) dropAt(m.x - 0.4f, m.y + 0.5f, m.z, I.AETHER, 1 + rnd.nextInt(2))
            say("${m.title} falls! Its hoard spills across the ground.")
        }
        for (i in 0 until 14) particles.add(Particle(m.x, m.y + m.height * 0.5f, m.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 0.9f, if (m.type == MobType.WISP) 0xFFFFF0A0.toInt() else 0xFF8A7AA0.toInt(), 0.1f, 2f, m.type == MobType.WISP))
    }

    internal fun chips(x: Float, y: Float, z: Float, id: Int, n: Int) {
        val col = blockColors[id and 255]
        for (i in 0 until n) particles.add(Particle(x + rnd.nextFloat() - 0.5f, y + rnd.nextFloat() - 0.5f, z + rnd.nextFloat() - 0.5f, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 0.6f + rnd.nextFloat() * 0.4f, col, 0.07f))
    }

    // ================================================================= the big button and the thing in your hand
    /**
     * What the big button does right now, and its label. It only ever acts on the world around you (talk, open, climb,
     * board, drink from a lake): it never eats, wears or places what you carry, whatever it happens to be pointing at.
     */
    class WorldAct(val label: String, val go: () -> Unit)
    /** What the thing in your hand can do: its own button, shown only while you hold something. */
    class ItemAct(val id: Int, val n: Int, val label: String, val ready: Boolean)

    private var lastTalk: Mob? = null
    private var lastTalkT = 0f
    private var frameDt = 0f
    /** They come at you a few at a time, and the rest wait their turn. How many depends on the difficulty. */
    private var turnT = 0f; private val closing = ArrayList<Mob>()
    private fun turns(dt: Float) {
        turnT -= dt; if (turnT > 0f) return; turnT = 0.25f; closing.clear()
        for (m in mobs) { if (!m.type.hostile || m.dead || !m.aggro || m.type.boss || m.target != null || m.side != 0 || m.hid) { m.turn = true; continue }; if (m.distTo(player) < 7f) closing.add(m) else m.turn = true }
        foughtT = if (closing.isNotEmpty() || mobs.any { it.type.boss && !it.dead && it.side != 1 && it.distTo(player) < 26f }) 3f else foughtT - 0.25f; fighting = foughtT > 0f
        if (closing.isEmpty()) return
        closing.sortBy { (if (it.windT > 0f) -100f else 0f) + (if (it.champion) -2f else 0f) + (if (it.attackCd > 0.4f) 3f else 0f) + it.distTo(player) }
        val n = rule.turns + (if (closing.size > 6) 1 else 0); for ((i, m) in closing.withIndex()) m.turn = i < n
    }
    private var actItem = false
    /** Who you'd talk to: under the crosshair, or who was there a moment ago (people move; your thumb is slower). */
    private fun talkTarget(): Mob? = talkMob ?: lastTalk?.takeIf { lastTalkT > 0f && !it.dead && it.distTo(player) < 7.5f && mobs.contains(it) }

    private fun blockLabel(id: Int): String? = when (id) {
        B.CHEST -> "Open"; B.BED -> "Sleep"; B.DOOR, B.DOOR_OPEN -> "Door"; B.GATE, B.GATE_OPEN -> "Gate"; B.WELL -> "Draw\nwater"; B.WAYSTONE -> "Travel"; B.HEARTH -> "Hearth"
        B.BENCH, B.FURNACE, B.CAMPFIRE, B.SMELTER, B.TANNING_RACK, B.DRYING_RACK, B.LOOM, B.AETHER_FORGE -> "Craft"
        B.ALTAR -> "Claim"; B.TABLET -> "Read"; B.PEDESTAL -> "Take"; B.DEEP_GATE -> "Enter"; B.OBELISK, B.OBELISK_LIT -> "Read"; B.HEART -> "Touch"; B.POD -> "Open"; B.CONSOLE -> if (frontier.aboard != null) "Desk" else "Harbor"; B.WAYGATE -> "Step\nthrough"; B.STATION -> "Trains"; B.HATCH -> "Hatch"; B.TIDE_BELL -> "Ring"; B.COUNTER -> "Counter"; B.THINKER -> "Think"; B.TELESCOPE -> "Look up"; B.TREASURE -> "Take"; B.SEAL, B.ALTAR_USED, B.PAINT_HUNT, B.PAINT_HANDS, B.PAINT_STARS -> "Look"; else -> "Touch"
    }

    private fun gateLabel(x: Int, z: Int, id: Int): String? { if (id != B.DEEP_GATE) return null; val u = deep.floor?.upGate() ?: return null; return if (x == u[0] && z == u[2]) "Go up" else "Go\ndown" }

    fun worldAct(near: Boolean = true): WorldAct? {
        if (dead) return null
        if (planMode != null) return WorldAct("Build") { placePlan() }
        if (delve.climbing) return WorldAct("...") {}
        if (climb.on || climb.seeking) return WorldAct("Let go") { climb.stop(true) }
        if (voyage.lifting || voyage.landing) return WorldAct("...") {}
        if (rail.riding) return WorldAct("...") {}
        if (sea.aboard) return sea.act()
        if (aloft) return WorldAct(if (craft.landing) "Stay\nup" else "Land") { craft.land() }
        val person = talkTarget()
        val block = ray.hit && B.def(ray.block).interact
        if (mount != null && person == null && !block) return WorldAct("Get\ndown") { getDown() }
        if (riding != null) return WorldAct("Ashore") { dismount() }
        if (person != null) return WorldAct(if (person.type == MobType.RAVEN) "Letter" else "Talk") { lastTalkT = 0f; talk(person) }
        targetMob?.let { m -> wild.act(m)?.let { return it } }
        falls.act()?.let { return it }
        trials.act()?.let { return it }
        if (block) { val x = ray.x; val y = ray.y; val z = ray.z; val id = ray.block; return WorldAct(peoples.errands.label(x, z, id) ?: gateLabel(x, z, id) ?: blockLabel(id) ?: "Touch") { interact(x, y, z, id) } }
        voyage.act()?.let { return it }
        ships.act()?.let { return it }
        voyage.callAct()?.let { return it }
        if (skim.canBoard() && !(ray.hit && ray.block == B.LADDER)) return WorldAct("Fly") { skim.board() }
        if (sky.canBoard() && !(ray.hit && ray.block == B.LADDER)) return WorldAct("Board") { sky.board() }
        // ladders: one tap climbs all the way
        if (ray.hit && ray.block == B.LADDER) { val l = intArrayOf(ray.x, ray.y, ray.z); return WorldAct(delve.climbLabel(l)) { delve.startClimb(l) } }
        delve.nearLadder()?.let { l -> return WorldAct(delve.climbLabel(l)) { delve.startClimb(l) } }
        nearestBoat(2.2f)?.let { b -> return WorldAct("Board") { board(b) } }
        sea.act()?.let { return it }
        if (near) {
            // nothing under the crosshair: whoever or whatever is right beside you
            mobs.filter { !it.dead && it.type.person && it.perch == 0 && it.distTo(player) < 3.5f }.minByOrNull { it.distTo(player) }?.let { m -> return WorldAct(if (m.type == MobType.RAVEN) "Letter" else "Talk") { talk(m) } }
            rain.act()?.let { return it }
            wild.near()?.let { return it }
            nearBlock()?.let { q -> return WorldAct(peoples.errands.label(q[0], q[2], q[3]) ?: gateLabel(q[0], q[2], q[3]) ?: blockLabel(q[3]) ?: "Touch") { interact(q[0], q[1], q[2], q[3]) } }
            strider()?.let { m -> if (m.distTo(player) < 3f) return WorldAct("Ride") { ride(m) } }
            if (climb.offer()) return WorldAct("Climb\nout") { climb.start() }
        }
        if (ray.water && (!ray.hit || ray.dist > 0f) && !(sea.eyeWet && sea.near && sea.depth(player.y) > 3f)) return WorldAct("Drink") {
            var filled = 0
            for (i in 0 until inv.size) if (inv.counts[i] > 0 && inv.ids[i] == I.SKIN_EMPTY) { filled += inv.counts[i]; inv.ids[i] = I.SKIN_FULL; bump("fill_skin") }
            thirst = min(100f, thirst + 25f); sound(Sfx.DRINK)
            say(if (filled > 0) "You drink, and fill your waterskin${if (filled > 1) "s" else ""}." else "You drink. Cold, and a little sweet.")
        }
        return null
    }

    fun useWorld(): Boolean { val a = worldAct() ?: return false; a.go(); return true }

    /** One button for both, for keys and controllers: the world first, then what you hold. */
    fun use() { (worldAct(false) ?: run { if (useItem()) return; worldAct() })?.go?.invoke() }

    private fun getDown() {
        val m = mount ?: return
        mount = null; m.sitting = false; m.x += cos(player.yaw + 1.57f) * 1.2f; m.z += sin(player.yaw + 1.57f) * 1.2f
        if (!m.free(world, m.x, m.y, m.z)) { m.x = player.x; m.z = player.z }
        say("You slide down from ${m.petName}'s back.")
    }

    private var nearAt = 0L; private var nearWas: IntArray? = null
    /** The closest thing you could use within arm's reach. */
    private fun nearBlock(): IntArray? {
        val now = System.nanoTime(); if (now - nearAt < 120_000_000L) return nearWas?.takeIf { world.get(it[0], it[1], it[2]) == it[3] }
        nearAt = now
        val px = floor(player.x).toInt(); val py = floor(player.y).toInt(); val pz = floor(player.z).toInt()
        var best: IntArray? = null; var bd = 1e9f
        for (dy in -1..2) for (dz in -2..2) for (dx in -2..2) {
            val id = world.get(px + dx, py + dy, pz + dz)
            if (id <= 0 || !B.def(id).interact) continue
            // prefer what you're facing
            val a = atan2(dz.toFloat(), dx.toFloat()) - player.yaw
            val d = (dx * dx + dz * dz + dy * dy * 0.5f) + (1f - cos(a)) * 1.5f
            if (d < bd) { bd = d; best = intArrayOf(px + dx, py + dy, pz + dz, id) }
        }
        nearWas = best; return best
    }

    fun itemAct(): ItemAct? {
        val held = hotbarItem(); if (held == 0) return null
        val d = I.def(held); val n = inv.counts[selected]
        fun a(label: String, ready: Boolean = true) = ItemAct(held, n, label, ready)
        val up = if (ray.hit) world.get(ray.x, ray.y + 1, ray.z) else -1
        val soil = ray.hit && ray.block == B.FARMLAND && up == B.AIR
        return when {
            held == I.BOAT || held == I.SUB -> a("Launch", ray.water)
            held == I.SEEKER -> a("Seek"); held == I.CHARGE -> a("Set", ray.hit)
            held == I.HOE -> a("Till", ray.hit && ray.block in intArrayOf(B.GRASS, B.DIRT, B.SNOW_GRASS, B.MYCEL, B.MUD) && (up == B.AIR || up == B.TALL_GRASS || up == B.FLOWER_RED))
            held == I.SEEDS -> a("Plant", soil)
            held == I.EMBERROOT && soil -> a("Plant")
            held == I.SKIN_EMPTY -> a("Fill", ray.water)
            held == I.ROD -> a(if (fishT > 0f) "Reel in" else "Fish", ray.water || fishT > 0f)
            held == I.HEARTH_TOKEN -> a("Go home")
            d.slot != Slot.NONE -> a("Equip")
            d.kind == Kind.FOOD -> a(if (d.thirst > 0 && d.hunger == 0) "Drink" else "Eat")
            d.kind == Kind.POTION -> a("Drink")
            I.isPlaceable(held) -> a("Place", ghostY > -999)
            else -> a("In hand", false)
        }
    }

    /** Uses what you hold. Returns false if there was nothing to do with it. */
    fun useItem(): Boolean {
        val held = hotbarItem(); if (held == 0 || dead || planMode != null || delve.climbing || climb.on) return false
        if (deep.active && held in intArrayOf(B.CHEST, B.BED, B.HEARTH, B.WAYSTONE, B.DEEP_GATE)) { say("Nothing you set down here would still be here tomorrow. Keep it for the surface."); return true }
        val hd = I.def(held)
        if (gardenUse(held)) return true
        if (held == I.SUB) { if (!ray.water || sea.basin == null) { say(if (ray.water) "This wants deeper water than that. Take it to a sea, or a big lake." else "Aim at deep water to launch it."); return true }; if (sea.sub.mark > 0) { say("You've a better one already."); return true }; if (sea.berth(player.x, player.z, 4, 40, 1) == null) { say("It's too shallow here. Go along the shore a little."); return true }; inv.takeFrom(selected); sea.build(1, player.x, player.z); say("The Thimble goes in with a splash, thinks about it, and floats."); sea.board(); return true }
        if (held == I.BOAT) { if (ray.water) return placeBoat(); say("Aim at open water to launch the boat."); return false }
        if (held == I.ROD && fishT > 0f) { fishT = 0f; say("You reel in your line."); return true }
        if (ray.water && (!ray.hit || ray.dist > 0f)) {
            if (held == I.SKIN_EMPTY) { inv.takeFrom(selected); inv.add(I.SKIN_FULL, 1); bump("fill_skin"); sound(Sfx.POUR); say("You fill the waterskin."); return true }
            if (held == I.ROD) {
                fishX = ray.wx + 0.5f; fishY = ray.wy.toFloat(); fishZ = ray.wz + 0.5f
                val wet = rain.count > 0 && !rain.snow      // fish rise in the rain
                fishT = (3f + rnd.nextFloat() * 6f) * (if (wet) 0.55f else 1f)
                if (wet) tip("rainfish", "Fish rise to the rain. They bite nearly twice as fast while it lasts.")
                say("You cast your line. Wait for a bite...")
                return true
            }
        }
        if (held == I.HEARTH_TOKEN) { tokenHome(); return true }
        if (held == I.SEEKER) { works.seek(); return true }
        if (held == I.CHARGE) { if (!ray.hit) { say("Aim at the rock you want to be rid of."); return false }; if (works.charge(ray.x, ray.y, ray.z)) inv.takeFrom(selected); return true }
        if (hd.kind == Kind.FOOD || hd.kind == Kind.POTION) { if (eatCd <= 0f) useFromPack(selected); return true }
        if (hd.slot != Slot.NONE) { equipFrom(selected); hotbarItem(); return true }
        // placing
        if (!I.isPlaceable(held) || !ray.hit) return false
        var px = ray.x + ray.nx; var py = ray.y + ray.ny; var pz = ray.z + ray.nz
        if (B.def(ray.block).replaceable && !B.wet[ray.block]) { px = ray.x; py = ray.y; pz = ray.z }
        val cur = world.get(px, py, pz)
        if (cur < 0 || !B.def(cur).replaceable) return false
        if (towns.onPad(px, py, pz)) { say("Your ship comes down here. The landing pad has to stay clear."); return true }
        val blk = I.block(held)
        if (B.solid[blk]) {
            // not inside the player or a creature
            if (overlaps(player, px, py, pz)) return false
            for (m in mobs) if (!m.dead && overlaps(m, px, py, pz)) return false
        }
        if (held == B.TORCH || held == B.BED) { val below = world.get(px, py - 1, pz); if (below < 0 || !B.solid[below]) { say("It needs solid ground beneath."); return true } }
        if (held == B.DOOR) {
            val up = world.get(px, py + 1, pz)
            if (up < 0 || !B.def(up).replaceable) { say("A door needs two blocks of space."); return true }
            world.set(px, py + 1, pz, B.DOOR)
        }
        if (!world.set(px, py, pz, blk)) return false
        trackPlaced(px, py, pz, blk)
        bump("place_$held")
        sound(Foley.placed(blk), px + 0.5f, pz + 0.5f)
        if (held == B.HEARTH) towns.hearthPlaced(px, py, pz)
        if (held in BUILD_BLOCKS) bump("build")
        inv.takeFrom(selected)
        if (B.light[blk] > 0) lights.add(pack(px, py, pz))
        chips(px + 0.5f, py + 0.5f, pz + 0.5f, blk, 4)
        return true
    }

    // ---- quick access: eight slots you choose, tucked away until you open them
    /** Tapping something in quick access: food and drink are used at once, gear is worn, and the rest goes in your hand (tap it again to put it away). */
    fun quickTap(i: Int) {
        if (i !in 0 until inv.size || inv.counts[i] <= 0) return
        val id = inv.ids[i]; val d = I.def(id)
        val plant = id == I.EMBERROOT && ray.hit && ray.block == B.FARMLAND
        if ((d.kind == Kind.FOOD || d.kind == Kind.POTION) && !plant) { if (eatCd <= 0f) useFromPack(i); return }
        if (d.slot != Slot.NONE) { equipFrom(i); sound(if (d.slot == Slot.WEAPON) Sfx.DRAW else Sfx.EQUIP); return }
        if (hotbarItem() == id) putAway() else selected = i
    }
    /** An empty hand: nothing to place, eat or wear by accident. */
    fun putAway() { selected = -1 }

    /** Pack item to a quick access slot: a free one, or `to` to trade places with what's there. Returns false when all eight are taken. */
    fun toQuick(slot: Int, to: Int = -1): Boolean {
        if (slot !in 8 until inv.size || inv.counts[slot] <= 0) return true
        val j = if (to in 0..7) to else (0..7).firstOrNull { inv.counts[it] <= 0 } ?: return false
        inv.swap(slot, j); sound(Sfx.PICKUP)
        return true
    }
    /** Quick access item back into the pack. */
    fun fromQuick(slot: Int) {
        if (slot !in 0..7 || inv.counts[slot] <= 0) return
        val j = (8 until inv.size).firstOrNull { inv.counts[it] <= 0 } ?: run { say("Your pack is full: trade it with something instead."); return }
        inv.swap(slot, j); sound(Sfx.PICKUP)
    }
    /** What a new traveler finds ready to hand. */
    private fun stockQuick() {
        for (id in intArrayOf(I.SKIN_FULL, I.COOKED_FISH, I.DUSKBERRY, B.TORCH, B.CAMPFIRE, I.BOAT, I.HOE, B.HEARTH)) (8 until inv.size).firstOrNull { inv.ids[it] == id && inv.counts[it] > 0 }?.let { toQuick(it) }
    }

    /** Take something in hand, wherever in the pack it is. */
    fun holdItem(id: Int) { val s = (0 until inv.size).firstOrNull { inv.ids[it] == id && inv.counts[it] > 0 } ?: return; selected = s; say("You take the ${I.name(id).lowercase()} in hand.") }
    fun holdInHand(slot: Int) { if (slot !in 0 until inv.size || inv.counts[slot] <= 0) return; selected = slot; say("In hand: ${I.name(inv.ids[slot])}.") }

    private fun overlaps(b: Body, bx: Int, by: Int, bz: Int): Boolean =
        b.x + b.halfW > bx && b.x - b.halfW < bx + 1 && b.y + b.height > by && b.y < by + 1 && b.z + b.halfW > bz && b.z - b.halfW < bz + 1

    /** What's kept in the save beyond the old order of things: a name, how to write it, how to read it. */
    fun pages(): List<Triple<String, (java.io.DataOutputStream) -> Unit, (java.io.DataInputStream) -> Unit>> = listOf(Triple("caves", caves::write, caves::read), Triple("envoys", envoys::write, envoys::read), Triple("army", army::write, army::read), Triple("love", love::write, love::read), Triple("riders", riders::write, riders::read), Triple("together", together::write, together::read), Triple("colonies", colonies::write, colonies::read), Triple("skyships", ships::write, ships::read), Triple("arcana", arcana::write, arcana::read), Triple("falls", falls::write, falls::read), Triple("trials", trials::write, trials::read), Triple("neighbors", neighbors::write, neighbors::read), Triple("tutor", tutor::write, tutor::read), Triple("business", biz::write, biz::read), Triple("roads", roads::write, roads::read), Triple("kin", kin::write, kin::read), Triple("wits", wits::write, wits::read), Triple("realms", realms::write, realms::read), Triple("stars", stars::write, stars::read), Triple("works", works::write, works::read), Triple("sea", sea::write, sea::read), Triple("camps", camps::write, camps::read), Triple("frontier", frontier::write, frontier::read), Triple("peoples", peoples::write, peoples::read), Triple("score", score::write, score::read))
    /** Which building of yours this spot belongs to. */
    fun buildingAt(x: Int, z: Int): Building? = buildings.firstOrNull { x in it.x until it.x + it.plan.footW(it.rot) && z in it.z until it.z + it.plan.footD(it.rot) }
    /** A counter: who's behind it depends on whose it is. */
    private fun desk(x: Int, z: Int) {
        if (frontier.aboard != null && buildingAt(x, z) == null) { frontier.touch(x, z, B.COUNTER); return }
        if (buildingAt(x, z) == null && sea.port.at(x, z) != null) { sea.port.desk(); return }
        val b = buildingAt(x, z)
        when (b?.plan) { null -> say("Nobody's behind the counter."); Plan.ARMORY, Plan.SHOP, Plan.SCHOOL, Plan.RIDDLEHALL, Plan.HOSPITAL, Plan.EMBASSY -> if (!b.done) say("They haven't finished building it.") else if (b.plan == Plan.RIDDLEHALL) wits.hall() else if (b.plan == Plan.EMBASSY) peoples.embassy() else if (b.plan == Plan.HOSPITAL) healers() else if (b.plan == Plan.ARMORY) army.dialog() else if (b.plan == Plan.SHOP) biz.counter(b) else biz.school(); Plan.WINDTOWER, Plan.POWERHOUSE, Plan.LEYWELL, Plan.ALCHEMY, Plan.REFINERY, Plan.FACTORY, Plan.GOLEMWORKS, Plan.SIGNAL, Plan.MUSEUM, Plan.STADIUM, Plan.WEATHERSPIRE, Plan.SKYISLE, Plan.ELEVATOR -> if (!b.done) say("They haven't finished building it.") else works.desk(b); else -> say("Nobody's behind the counter.") }
    }
    /** The House of Healing: no charge, no questions, one biscuit. */
    private fun healers() {
        val hurt = hp < maxHp - 1f; val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        opts += (if (hurt) "Would you look at this?" else "I'm all right, really") to { q: Game -> q.dialog = null; if (hurt) { q.hp = q.maxHp.toFloat(); q.sound(Sfx.CHIME); q.say("They clean it, stitch it, and tell you off. You feel like new."); for (k in 0 until 16) q.particles.add(Particle(q.player.x + q.rnd.nextFloat() - 0.5f, q.player.y + q.rnd.nextFloat() * 1.6f, q.player.z + q.rnd.nextFloat() - 0.5f, 0f, 1.2f, 0f, 0.9f, 0xFF8AE07A.toInt(), 0.08f, -0.4f, true)) }; q.warmth = 100f }
        if (stat("clinic") != day) opts += "Something for the road?" to { q: Game -> q.dialog = null; q.stats["clinic"] = q.day; q.give(I.HEAL_DRAUGHT, 2); q.give(I.BANDAGE, 2); q.say("\"Two of these, and don't mix them with the green one. What green one? Good.\"") }
        opts += "Thank you" to { q: Game -> q.dialog = null }
        dialog = Dialog("House of Healing", "It smells of soap and lavender. Someone looks you over, from the door, before you've said a word.\n\n" + (if (hurt) "\"Sit. No, there. Where the light is. What was it this time?\"" else "\"Nothing broken. That's new.\""), opts, 0xFFB8F0C8)
    }
    /** The same as tapping it, for something with a longer arm than yours. */
    internal fun touch(x: Int, y: Int, z: Int, id: Int) = if (id == B.URN) breakBlock(x, y, z, true) else interact(x, y, z, id)
    private fun interact(x: Int, y: Int, z: Int, id: Int) {
        if (deep.interact(x, y, z, id) || worlds.interact(x, y, z, id)) return
        val s = Sanctum.near(seed, x, z)
        when (id) {
            B.THINKER -> if (!caves.stone(x, y, z)) wits.touch(x, y, z)
            B.TREASURE -> caves.treasure(x, y, z)
            B.PAINT_HUNT, B.PAINT_HANDS, B.PAINT_STARS -> caves.look(x, y, z)
            B.HATCH -> sea.dock(x, y, z)
            B.TIDE_BELL -> sea.ring(x, z)
            B.BENCH, B.FURNACE, B.CAMPFIRE -> { craftStation = when (id) { B.BENCH -> Recipes.BENCH; B.FURNACE -> Recipes.FURNACE; else -> Recipes.FIRE }; post { openCraft = true }; tip("station", "This is a crafting station. Its recipes are listed first; tap Craft (or ×5). Things you can place go straight into your hand.") }
            B.HEARTH -> hearthDialog(x, y, z)
            B.POD -> voyage.wakePilot()
            B.CONSOLE -> if (frontier.aboard != null) frontier.touch(x, z, id) else voyage.harborDialog()
            B.WAYGATE -> if (frontier.aboard != null) frontier.touch(x, z, id) else travel.gateDialog()
            B.COUNTER -> desk(x, z)
            B.STATION -> rail.stationDialog(towns.buildings().firstOrNull { (it.plan == Plan.MAGLEV || it.plan == Plan.UNDERTRAIN) && x in it.x until it.x + it.plan.footW(it.rot) && z in it.z until it.z + it.plan.footD(it.rot) })
            B.TELESCOPE -> { wantStars = true; bump("telescope") }
            B.DEEP_GATE -> {
                val dgn = com.spyderrex.sigilwild.engine.Dungeon.at(seed, x, z, world.gen)
                if (dgn != null && y < com.spyderrex.sigilwild.engine.Dungeon.FY + 3 && dgn.key !in bossesDown) { say("The gate is dark. The guardian of this hall holds it shut."); return }
                deep.gateDialog()
            }
            B.WELL -> useWell()
            B.WAYSTONE -> waystoneDialog(x, y, z)
            B.GATE, B.GATE_OPEN -> toggleGate(x, y, z, id)
            B.SMELTER, B.TANNING_RACK, B.DRYING_RACK, B.LOOM, B.AETHER_FORGE -> { craftStation = when (id) { B.SMELTER -> Recipes.SMELTER; B.TANNING_RACK -> Recipes.TANNING; B.DRYING_RACK -> Recipes.DRYING; B.AETHER_FORGE -> Recipes.FORGE; else -> Recipes.LOOM }; post { openCraft = true } }
            B.DOOR, B.DOOR_OPEN -> {
                val to = if (id == B.DOOR) B.DOOR_OPEN else B.DOOR
                if (to == B.DOOR && overlaps(player, x, y, z)) return
                world.set(x, y, z, to)
                for (dy in intArrayOf(-1, 1)) { val o = world.get(x, y + dy, z); if (o == B.DOOR || o == B.DOOR_OPEN) world.set(x, y + dy, z, to) }
                sound(if (to == B.DOOR) Sfx.DOOR_CLOSE else Sfx.DOOR, x + 0.5f, z + 0.5f)
            }
            B.CHEST -> {
                val k = pack(x, y, z)
                val dgn = com.spyderrex.sigilwild.engine.Dungeon.at(seed, x, z, world.gen)
                if (dgn != null && dgn.bossChest().let { it.first == x && it.second == y && it.third == z } && dgn.key !in bossesDown) { say("The chest is bound shut. Its guardian still stands."); return }
                if (dgn != null && k !in opened && dgn.bossChest().let { it.first != x || it.third != z } || deep.active && k !in opened) { if (mimic(x, y, z, k)) return }
                chestAt(x, y, z)
                tip("chest", "Tap a stack to move it into your pack, or tap Take all. Things you take flash gold in your pack.")
                openChest = k
                sound(Sfx.CHEST, x + 0.5f, z + 0.5f)
            }
            B.BED -> {
                spawnX = x + 0.5f; spawnY = y + 0.2f; spawnZ = z + 0.5f
                if (isNight) {
                    time = 0.02f; day++
                    hp = min(maxHp.toFloat(), hp + 25f)
                    mobs.removeIf { it.type.hostile && it.distTo(player) < 30f }
                    say("You sleep. Dreams of thread and fire. Morning comes.")
                    saveRequested = true
                } else say("Your bedroll will hold you here if you fall. You can only sleep at night.")
            }
            B.GLYPH_OFF, B.GLYPH_ON -> if (s != null && s.puzzle == Sanctum.P_LATTICE) pressGlyph(s, x, y, z) else if (s != null && s.puzzle == Sanctum.P_CHIMES && z == s.panelZ && x in s.panelX0..s.panelX0 + 3) pressChime(s, x - s.panelX0)
            in B.RUNE0..B.RUNE0 + 5 -> if (s != null && s.puzzle == Sanctum.P_RUNES) pressRune(s, x, y, z, id - B.RUNE0) else if (s != null && s.puzzle == Sanctum.P_WHEELS) turnWheel(s, x, y, z, id - B.RUNE0)
            B.RUNE_LIT -> say("This rune is already awake.")
            B.PEDESTAL -> if (!events.takeStar(x, y, z)) {
                world.set(x, y, z, B.PEDESTAL_EMPTY); give(I.ECHO, 1)
                say("You lift an echo from the pedestal. It whispers a name you almost know.")
                if (s != null && s.puzzle == Sanctum.P_ECHOES) { val left = s.pedestals.size - delve.echoesFound(s); say(if (left > 0) "$left more echo${if (left > 1) "es" else ""} in these halls. Follow the thread of light." else "That was the last echo. Far off, something heavy unlocks.") }
                delve.refresh()
            }
            B.SEAL -> {
                if (s != null && s.puzzle == Sanctum.P_ECHOES && !solved.contains(skey(s))) {
                    val got = delve.echoesFound(s)
                    if (got >= s.pedestals.size || inv.count(I.ECHO) >= 3) { inv.remove(I.ECHO, min(3, inv.count(I.ECHO))); solve(s) }
                    else say("The seal hums. It will open when all three echoes have been lifted from their pedestals ($got/${s.pedestals.size}). Follow the thread of light.")
                } else if (s != null && !solved.contains(skey(s))) say(when (s.puzzle) { Sanctum.P_LATTICE -> "The seal is bound to the picture wall. Touch the stones that shine gold, and the picture opens it."; Sanctum.P_CHIMES -> "The seal is bound to the singing stones on the north wall. Touch one to hear their song."; Sanctum.P_WHEELS -> "The seal is bound to the rune wheels on the north wall. Read the tablet."; else -> "The seal is bound to the runes. Read the tablet." })
            }
            B.TABLET -> readTablet(s)
            B.ALTAR -> claimAltar(s, x, y, z)
            B.ALTAR_USED -> { craftStation = Recipes.ALTAR; post { openCraft = true } }
        }
    }

    @Volatile var openCraft = false
    @Volatile var reading: String? = null

    fun skey(s: Sanctum) = Chunk.key(s.rx, s.rz)

    private fun pressGlyph(s: Sanctum, x: Int, y: Int, z: Int) {
        if (z != s.panelZ || x !in s.panelX0..s.panelX0 + 3 || y !in Sanctum.FY..Sanctum.FY + 3) return
        if (solved.contains(skey(s))) { say("The picture glows quietly."); return }
        picture.touch(s, (Sanctum.FY + 3 - y) * 4 + x - s.panelX0)
    }

    private fun pressRune(s: Sanctum, x: Int, y: Int, z: Int, rune: Int) {
        if (solved.contains(skey(s))) return
        val k = skey(s)
        val p = runeProgress[k] ?: 0
        if (s.runeOrder.getOrNull(p) == rune) {
            world.set(x, y, z, B.RUNE_LIT)
            runeProgress[k] = p + 1
            say("The Rune of ${B.RUNE_NAMES[rune]} wakes.")
            glows.add(Glow(x + 0.5f, y + 0.5f, z + 0.5f, 0.8f, 1f, 0.7f, 0.3f, 6f))
            if (p + 1 >= s.runeOrder.size) solve(s)
        } else {
            runeProgress[k] = 0
            for (i in 0 until 6) if (world.get(s.runeX[i], s.runeY, s.runeZ[i]) == B.RUNE_LIT) world.set(s.runeX[i], s.runeY, s.runeZ[i], B.RUNE0 + i)
            say("Wrong. The runes fall back asleep, and something stirs in the halls.")
            if (rnd.nextFloat() < 0.5f) spawnNear(MobType.HOLLOW, s.tier, 6f, 10f)
        }
    }

    fun solve(s: Sanctum) {
        if (!solved.add(skey(s))) return
        for (yy in Sanctum.FY..Sanctum.FY + 2) for (zz in s.altarZ - 1..s.altarZ + 1) for (xx in s.altarX - 2..s.altarX + 1)
            if (world.get(xx, yy, zz) == B.SEAL) world.set(xx, yy, zz, B.AIR)
        for (i in 0 until 40) { val a = rnd.nextFloat() * 6.283f; particles.add(Particle(s.altarX + 0.5f, Sanctum.FY + 1f, s.altarZ + 0.5f, cos(a) * 3f, rnd.nextFloat() * 3f, sin(a) * 3f, 1.4f, 0xFFC89BFF.toInt(), 0.12f, 1f, true)) }
        glows.add(Glow(s.altarX + 0.5f, Sanctum.FY + 1.5f, s.altarZ + 0.5f, 3f, 0.8f, 0.6f, 1f, 9f))
        say("The seal unweaves itself. The altar is open.")
        gainXp(5)
    }

    private fun claimAltar(s: Sanctum?, x: Int, y: Int, z: Int) {
        world.set(x, y, z, B.ALTAR_USED)
        // the Weavers' own nine come first, in order; after that, you're shown three, and choose
        val next = Sigil.all.firstOrNull { it.first && ranks[it.ordinal] == 0 }
        if (next != null) { say("A Sigil burns into your palm: ${next.title}. You can cast ${next.spell}."); arcana.learn(next) } else arcana.altar(s?.tier ?: 1)
        mana = maxMana.toFloat(); hp = maxHp.toFloat()
        gainXp(8)
        saveRequested = true
    }

    // ---- singing stones
    /** They've sung this song to you and are waiting for you to answer. */
    fun chimeReady(k: Long) = chimeKey == k && chimeHeard
    private var chimeKey = Long.MIN_VALUE; private var chimeStep = -1; private var chimeTimer = 0f; var chimeInput = 0; private var chimeHeard = false
    private var chimeLitX = 0; private var chimeLitY = 0; private var chimeLitZ = 0; private var chimeLitT = -1f
    private val chimePitch = floatArrayOf(0.75f, 0.95f, 1.2f, 1.5f)

    private fun lightChime(s: Sanctum, i: Int) {
        if (chimeLitT >= 0f) world.set(chimeLitX, chimeLitY, chimeLitZ, B.GLYPH_OFF)
        chimeLitX = s.panelX0 + i; chimeLitY = Sanctum.FY + 1; chimeLitZ = s.panelZ; chimeLitT = 0.45f
        world.set(chimeLitX, chimeLitY, chimeLitZ, B.GLYPH_ON)
        sound(Sfx.CHIME, chimeLitX + 0.5f, chimeLitZ + 0.5f, chimePitch[i])
        for (k in 0 until 8) particles.add(Particle(chimeLitX + 0.5f, chimeLitY + 0.5f, chimeLitZ + 1.1f, rnd.nextFloat() * 2 - 1, rnd.nextFloat() * 2, rnd.nextFloat() * 2, 0.6f, 0xFF8AE0FF.toInt(), 0.07f, 0f, true))
    }

    private fun pressChime(s: Sanctum, i: Int) {
        val k = skey(s)
        if (solved.contains(k)) { say("The stones hum, content."); return }
        if (chimeKey == k && chimeStep >= 0) return
        if (chimeKey != k || !chimeHeard) {
            chimeKey = k; chimeStep = 0; chimeTimer = 0.5f; chimeInput = 0; chimeHeard = false
            say("The stones begin to sing. Listen...")
            return
        }
        lightChime(s, i)
        if (s.chimeOrder[chimeInput] == i) {
            chimeInput++
            if (chimeInput >= s.chimeOrder.size) { say("The last note rings true. The song is whole."); chimeHeard = false; solve(s) }
        } else {
            sound(Sfx.BUZZ, s.panelX0 + 2f, s.panelZ + 0.5f)
            say("A wrong note. The stones fall silent. Touch one to hear the song again (${s.chimeOrder.size} notes).")
            chimeInput = 0; chimeHeard = false
        }
    }

    private fun stepChimes(dt: Float) {
        if (chimeLitT >= 0f) { chimeLitT -= dt; if (chimeLitT < 0f) world.set(chimeLitX, chimeLitY, chimeLitZ, B.GLYPH_OFF) }
        if (chimeStep < 0) return
        val s = Sanctum.near(seed, floor(player.x).toInt(), floor(player.z).toInt())
        if (s == null || skey(s) != chimeKey) { chimeStep = -1; return }
        chimeTimer -= dt
        if (chimeTimer > 0f) return
        if (chimeStep < s.chimeOrder.size) { lightChime(s, s.chimeOrder[chimeStep]); chimeStep++; chimeTimer = 0.75f }
        else { chimeStep = -1; chimeHeard = true; chimeInput = 0; say("Now sing it back: touch the stones in the same order.") }
    }

    private fun turnWheel(s: Sanctum, x: Int, y: Int, z: Int, cur: Int) {
        if (solved.contains(skey(s))) { say("The wheels are locked in place."); return }
        if (z != s.panelZ || x !in s.panelX0..s.panelX0 + 3) return
        val next = (cur + 1) % 6
        world.set(x, y, z, B.RUNE0 + next)
        sound(Sfx.CLICK, x + 0.5f, z + 0.5f, 0.8f + next * 0.08f)
        say("The wheel turns to ${B.RUNE_NAMES[next]}.")
        val ok = (0 until 4).all { world.get(s.panelX0 + it, Sanctum.FY + 1, s.panelZ) == B.RUNE0 + s.wheelTarget[it] }
        if (ok) { say("The wheels lock with a deep click."); solve(s) }
    }

    // ---- boats
    class Boat(var x: Float, var y: Float, var z: Float, var yaw: Float) { var bob = 0f; var speed = 0f }
    val boats = CopyOnWriteArrayList<Boat>()
    var riding: Boat? = null
    private var paddleT = 0f

    /** The y of the water's surface in this column, near `nearY`, or NaN if there is no open water. */
    fun waterTop(x: Float, z: Float, nearY: Float): Float {
        val bx = floor(x).toInt(); val bz = floor(z).toInt()
        for (dy in 2 downTo -3) {
            val y = floor(nearY).toInt() + dy
            if (world.get(bx, y, bz).let { it >= 0 && B.wet[it] } && world.get(bx, y + 1, bz).let { it >= 0 && !B.wet[it] && !B.solid[it] }) return y + 1f
        }
        return Float.NaN
    }

    fun nearestBoat(r: Float): Boat? = boats.minByOrNull { dist2(it.x, it.z, player.x, player.z) + (it.y - player.y).let { d -> d * d } }?.takeIf { dist2(it.x, it.z, player.x, player.z) < r * r && abs(it.y - player.y) < 2.5f }

    private fun placeBoat(): Boolean {
        val top = waterTop(ray.wx + 0.5f, ray.wz + 0.5f, ray.wy.toFloat())
        if (top.isNaN()) { say("A boat needs open water: aim at the surface of a lake or the sea."); return true }
        if (dist2(ray.wx + 0.5f, ray.wz + 0.5f, player.x, player.z) > 36f) { say("Get a little closer to the water."); return true }
        inv.takeFrom(selected)
        val b = Boat(ray.wx + 0.5f, top, ray.wz + 0.5f, camYaw)
        boats.add(b)
        sound(Sfx.SPLASH, b.x, b.z)
        tip("boat", "Your boat floats. Tap Board near it to climb in, steer with the stick, and tap Ashore to step onto land. Strike an empty boat to carry it away.")
        say("You set the boat on the water.")
        board(b)
        return true
    }

    private fun board(b: Boat) {
        riding = b; fishT = 0f
        player.x = b.x; player.z = b.z; player.y = b.y - 0.15f
        player.vx = 0f; player.vy = 0f; player.vz = 0f
        say("You climb into the boat. Steer with the stick; tap Ashore to step onto land.")
    }

    private fun dismount() {
        val b = riding ?: return
        // find the nearest dry footing around the boat
        var best: Triple<Int, Int, Int>? = null; var bd = 1e9f
        val cx = floor(b.x).toInt(); val cz = floor(b.z).toInt(); val cy = floor(b.y).toInt()
        for (r in 1..4) {
            for (dx in -r..r) for (dz in -r..r) {
                if (maxOf(abs(dx), abs(dz)) != r) continue
                for (dy in -1..3) {
                    val x = cx + dx; val z = cz + dz; val y = cy + dy
                    val below = world.get(x, y - 1, z)
                    if (below < 0 || !B.solid[below] || below == B.WATER) continue
                    if (!player.free(world, x + 0.5f, y.toFloat(), z + 0.5f)) continue
                    if (world.get(x, y, z) == B.WATER) continue
                    val d = (dx * dx + dz * dz).toFloat() + abs(dy) * 0.5f
                    if (d < bd) { bd = d; best = Triple(x, y, z) }
                }
            }
            if (best != null) break
        }
        val t = best
        if (t == null) { say("No shore close enough to step onto. Paddle nearer to land."); return }
        riding = null
        player.x = t.first + 0.5f; player.y = t.second.toFloat(); player.z = t.third + 0.5f
        player.vx = 0f; player.vy = 0f; player.vz = 0f; player.fallSpeed = 0f
        say("You step ashore. The boat waits where you left it.")
    }

    private fun rideBoat(dt: Float, wantX: Float, wantZ: Float, mag: Float) {
        val b = riding ?: return
        val sp = if (hero.calling == Calling.TIDECALLER) 9.5f else 7f
        val tx = if (mag > 0.05f) wantX / max(0.01f, sqrt(wantX * wantX + wantZ * wantZ)) * sp * mag else 0f
        val tz = if (mag > 0.05f) wantZ / max(0.01f, sqrt(wantX * wantX + wantZ * wantZ)) * sp * mag else 0f
        player.vx += (tx - player.vx) * (dt * 2.2f).coerceAtMost(1f)
        player.vz += (tz - player.vz) * (dt * 2.2f).coerceAtMost(1f)
        // move axis by axis, only over water
        val nx = b.x + player.vx * dt
        if (!waterTop(nx, b.z, b.y - 0.5f).isNaN() && !waterTop(nx + sign(player.vx) * 0.6f, b.z, b.y - 0.5f).isNaN()) b.x = nx else player.vx *= -0.2f
        val nz = b.z + player.vz * dt
        if (!waterTop(b.x, nz, b.y - 0.5f).isNaN() && !waterTop(b.x, nz + sign(player.vz) * 0.6f, b.y - 0.5f).isNaN()) b.z = nz else player.vz *= -0.2f
        val top = waterTop(b.x, b.z, b.y - 0.5f)
        if (!top.isNaN()) b.y += (top - b.y) * (dt * 4f).coerceAtMost(1f)
        b.speed = sqrt(player.vx * player.vx + player.vz * player.vz)
        if (b.speed > 0.4f) b.yaw = turnToward(b.yaw, atan2(player.vz, player.vx), dt * 3f)
        b.bob += dt
        player.x = b.x; player.z = b.z; player.y = b.y - 0.15f + sin(b.bob * 2f) * 0.03f
        player.vy = 0f; player.onGround = true; player.inWater = false; player.headInWater = false; player.fallSpeed = 0f
        player.yaw = b.yaw
        if (b.speed > 1.5f) {
            paddleT -= dt
            if (paddleT <= 0f) { paddleT = 0.9f; sound(Sfx.PADDLE, b.x, b.z, 0.9f + rnd.nextFloat() * 0.2f)
                for (k in 0 until 4) particles.add(Particle(b.x - cos(b.yaw) * 0.9f, b.y + 0.05f, b.z - sin(b.yaw) * 0.9f, rnd.nextFloat() - 0.5f, 1f + rnd.nextFloat(), rnd.nextFloat() - 0.5f, 0.5f, 0xFFB8D8E8.toInt(), 0.05f, 9f, false)) }
        }
    }

    /** Strike an empty boat to lift it back into your pack. */
    private fun tryPickBoat(): Boolean {
        if (riding != null) return false
        val b = nearestBoat(2.6f) ?: return false
        val ang = atan2(b.z - player.z, b.x - player.x)
        var d = abs(ang - camYaw) % (2f * PI.toFloat()); if (d > PI) d = 2f * PI.toFloat() - d
        if (d > 0.9f) return false
        boats.remove(b)
        if (inv.add(I.BOAT, 1) > 0) drops.add(Drop(b.x, b.y + 0.3f, b.z, I.BOAT, 1, 0))
        sound(Sfx.PICKUP)
        say("You haul the boat out of the water and carry it.")
        return true
    }

    // ---- places: what you have built and found, for the maps and for finding your way
    class Place(val name: String, val icon: String, val x: Float, val z: Float, val color: Long, val kind: Int, val ref: Long = 0L)
    class Waypoint(var name: String, val x: Float, val y: Float, val z: Float)
    object PlaceKind { const val HOME = 0; const val STATION = 1; const val BUILDING = 2; const val BOAT = 3; const val SANCTUM = 4; const val CATACOMB = 5; const val CACHE = 6; const val MARK = 7 }
    /** Things you placed that are worth finding again: beds, benches, furnaces, chests, campfires, hearths. */
    val marks = ConcurrentHashMap<Long, Int>()
    val waypoints = CopyOnWriteArrayList<Waypoint>()
    @Volatile var pinName = "Pin"
    var needsMarkScan = false
    private val MARKED = intArrayOf(B.BED, B.BENCH, B.FURNACE, B.CHEST, B.CAMPFIRE, B.HEARTH, B.WELL, B.SMELTER, B.TANNING_RACK, B.DRYING_RACK, B.LOOM, B.AETHER_FORGE, B.WAYSTONE)

    fun markName(id: Int) = when (id) { B.BED -> "Bedroll"; B.BENCH -> "Workbench"; B.FURNACE -> "Furnace"; B.CHEST -> "Chest"; B.CAMPFIRE -> "Campfire"; B.HEARTH -> "Hearthstone"; else -> B.def(id).name }
    fun markIcon(id: Int) = when (id) { B.BED -> "▬"; B.BENCH -> "⚒"; B.FURNACE -> "▲"; B.CHEST -> "▣"; B.CAMPFIRE -> "✶"; B.HEARTH -> "⌂"; B.WELL -> "◎"; B.SMELTER -> "♨"; B.WAYSTONE -> "◈"; else -> "⚒" }

    fun places(): List<Place> {
        val out = ArrayList<Place>()
        if (hasHome) out.add(if (towns.others.isEmpty()) Place("Your Hearth" + (if (buildings.isNotEmpty()) " (${townName()})" else ""), "⌂", homeX + 0.5f, homeZ + 0.5f, 0xFFFF9A40, PlaceKind.HOME)
            else Place(townName() + (if (towns.isMain(null)) " (your main town)" else " (your ${Settlement.levels[max(0, Settlement.level(this))].lowercase()})"), if (towns.isMain(null)) "★" else "⌂", homeX + 0.5f, homeZ + 0.5f, if (towns.isMain(null)) 0xFFFF9A40 else 0xFFFFC070, PlaceKind.HOME))
        for (t in towns.others) { val m = towns.isMain(t); out.add(Place(t.name + (if (m) " (your main town)" else " (your ${Settlement.levels[t.level].lowercase()})"), if (m) "★" else "⌂", t.cx, t.cz, if (m) 0xFFFF9A40 else 0xFFFFC070, PlaceKind.HOME)) }
        for (q in towns.heard()) { out.add(Place(q.town.name + (if (q.state >= 5) " (would join you)" else if (q.state >= 3) " (free town)" else " (a town you've heard of)"), "⌂", q.town.cx, q.town.cz, 0xFF9AE0B0, PlaceKind.CACHE)); if (q.state == 4 && q.trouble == Towns.BEASTS && towns.lairX != 0f && stat("slain_${q.key}") == 0) out.add(Place("The thing that hunts ${q.town.name}", "☠", towns.lairX, towns.lairZ, 0xFFE05A5A, PlaceKind.CACHE)) }
        if (!worlds.away) { for (q in realms.all) if (q.met && !q.joined) out.add(Place(q.seat + (if (q.war) " (at war with you)" else if (q.ally) " (your allies)" else ""), "♜", q.x + 0.5f, q.z + 0.5f, if (q.war) 0xFFFF7A6A else 0xFF9AC0F0, PlaceKind.CACHE)); for (b in realms.beasts) if (b.known && b.back <= day) out.add(Place(b.name, "☠", b.x + 0.5f, b.z + 0.5f, 0xFFFFC070, PlaceKind.CACHE)) }
        // what's in the ground, once somebody's found it
        if (!worlds.away) { for (d in works.digs) if (d.known) { val q = realms.all.getOrNull(d.owner - 2); out.add(Place("${d.name} (${d.ore.title}" + (if (d.mine && d.stage > 0) ", yours)" else if (d.mine) ", staked out)" else if (q != null) ", ${q.short})" else ")"), "⛏", d.cx, d.cz, if (d.mine) 0xFFFFD070 else if (q != null) 0xFFB8A0D8 else 0xFFB8B0A0, PlaceKind.CACHE)) }; for (d in works.dams) if (d.done) out.add(Place("${d.name} (a dam)", "≋", d.cx, d.cz, 0xFF7AC8F0, PlaceKind.CACHE)) }
        for (w in waypoints) out.add(Place(w.name, "◆", w.x, w.z, 0xFF5AE0F0, PlaceKind.MARK, waypoints.indexOf(w).toLong()))
        // inside a town only the town itself is marked; far from any, the few things you'd want to find again
        for ((k, id) in marks) {
            if (id != B.HEARTH && id != B.WAYSTONE && id != B.CHEST && id != B.BED) continue
            val (x, _, z) = unpack(k)
            if (id != B.WAYSTONE && (hasHome && dist2(x + 0.5f, z + 0.5f, homeX + 0.5f, homeZ + 0.5f) < max(48f, townRadius()).let { it * it } || towns.others.any { dist2(x + 0.5f, z + 0.5f, it.cx, it.cz) < max(48f, it.radius).let { r -> r * r } })) continue
            if (id == B.HEARTH && (hasHome && x == homeX && z == homeZ || towns.others.any { it.x == x && it.z == z })) continue
            out.add(Place(markName(id), markIcon(id), x + 0.5f, z + 0.5f, 0xFFE8D2A0, PlaceKind.STATION, k))
        }
        camps.markers(out); caves.markers(out); envoys.markers(out); falls.places(out); trials.places(out)
        if (events.known() && events.kind != Events.BOUNTY) out.add(Place(events.title(), "✉", events.x + 0.5f, events.z + 0.5f, 0xFFFFD070, PlaceKind.MARK, -1L))
        if (rain.foot) out.add(Place("Rainbow's end", "◠", rain.footX, rain.footZ, 0xFFFFB0D0, PlaceKind.MARK, -1L))
        out.addAll(worlds.markers()); out.addAll(stars.markers())
        for (k in wits.knownStones()) { val (x, _, z) = unpack(k); out.add(Place("Thinking Stone" + (if (wits.rested(k)) "" else " (asleep)"), "?", x + 0.5f, z + 0.5f, if (wits.rested(k)) 0xFFC8A8FF else 0xFF7A7488, PlaceKind.CACHE)) }
        if (!worlds.away) { if (voyage.stage in 1..2) out.add(Place(if (voyage.stage == 1) "Something fell here" else "The fallen ship", "✺", stat("star_x") + 0.5f, stat("star_z") + 0.5f, 0xFF9EC8E8, PlaceKind.CACHE)); if (voyage.parkedHere) out.add(Place("Your ship", "▲", voyage.x, voyage.z, 0xFFFFE8A0, PlaceKind.BOAT)) }
        if (sky.built && !aloft) out.add(Place("Your airship", "✈", sky.x, sky.z, 0xFFE8D8A0, PlaceKind.BOAT))
        if (skim.built && !skim.flying) out.add(Place("Your skimmer", "➤", skim.x, skim.z, 0xFF9AE8F0, PlaceKind.BOAT))
        sea.places(out)
        for (b in boats) if (b !== riding) out.add(Place("Your boat", "⛵", b.x, b.z, 0xFF9AC8E8, PlaceKind.BOAT))
        val rx = Sanctum.regionOf(player.x.toInt()); val rz = Sanctum.regionOf(player.z.toInt())
        for (dz in -8..8) for (dx in -8..8) {
            val s = Sanctum.of(seed, rx + dx, rz + dz) ?: continue
            if (!chart.knowsAt(s.shaftX0, s.shaftZ0)) continue
            val done = solved.contains(Chunk.key(s.rx, s.rz))
            out.add(Place("Sanctum" + (if (done) " (solved)" else ": " + Sanctum.puzzleNames[s.puzzle]), "✦", s.shaftX0 + 2.5f, s.shaftZ0 + 2.5f, if (done) 0xFFE8C46A else 0xFFB07AE0, PlaceKind.SANCTUM))
        }
        val drx = com.spyderrex.sigilwild.engine.Dungeon.regionOf(player.x.toInt()); val drz = com.spyderrex.sigilwild.engine.Dungeon.regionOf(player.z.toInt())
        for (dz in -6..6) for (dx in -6..6) {
            val d = com.spyderrex.sigilwild.engine.Dungeon.of(seed, drx + dx, drz + dz, world.gen) ?: continue
            if (!chart.knowsAt(d.ex.toInt(), d.ez.toInt())) continue
            val down = d.key in bossesDown
            out.add(Place("Catacomb" + (if (down) " (cleared)" else " of ${d.bossName}"), "☗", d.ex + 0.5f, d.ez + 0.5f, if (down) 0xFF9A9AA0 else 0xFFE05A5A, PlaceKind.CATACOMB))
        }
        val ccx = Math.floorDiv(player.x.toInt(), Caches.CELL); val ccz = Math.floorDiv(player.z.toInt(), Caches.CELL)
        for (dz in -20..20) for (dx in -20..20) { val c = Caches.of(world.gen, ccx + dx, ccz + dz) ?: continue; if (c.key in cachesKnown && !opened.contains(pack(c.x, c.y, c.z))) out.add(Place(c.name + " (unopened)", "✚", c.x + 0.5f, c.z + 0.5f, 0xFFE08A3A, PlaceKind.CACHE)) }
        return out
    }

    fun guideTo(name: String, x: Float, z: Float) {
        hasPin = true; pinX = x; pinZ = z; pinName = name
        say("Guiding you to $name. Follow the blue arrow by the minimap and the pillar of light.")
        tip("guide", "A blue pillar of light now stands over $name, and the line under the minimap tells you how far and which way. Open the map and tap Stop guiding to clear it.")
    }

    fun markHere(): Waypoint {
        val w = Waypoint("Marker ${waypoints.size + 1}", player.x, player.y, player.z)
        waypoints.add(w); say("You mark this spot on your map as ${w.name}.")
        return w
    }

    private fun trackPlaced(x: Int, y: Int, z: Int, id: Int) { if (id in MARKED) marks[pack(x, y, z)] = id }

    /** Old saves didn't keep a list of placed things: look around the Hearth once and find them. */
    private fun scanMarks() {
        if (!needsMarkScan || !hasHome) { needsMarkScan = false; return }
        if (!world.readyAround(homeX + 0.5f, homeZ + 0.5f, 2)) return
        needsMarkScan = false
        for (z in homeZ - 48..homeZ + 48) for (x in homeX - 48..homeX + 48) for (y in homeY - 16..homeY + 24) {
            val id = world.get(x, y, z)
            if (id in MARKED && !(id == B.CHEST && Caches.at(world.gen, x, y, z) != null)) marks[pack(x, y, z)] = id
        }
    }

    // ======== gardens: hoe the soil, plant seeds or emberroot, wait, harvest ========
    /** Planted crops: block position -> the moment they went in (in days). */
    val planted = ConcurrentHashMap<Long, Float>()
    private var gardenT = 0f
    val now: Float get() = day + time

    private fun gardenUse(held: Int): Boolean {
        if (!ray.hit) return false
        val top = world.get(ray.x, ray.y + 1, ray.z)
        if (held == I.HOE && ray.block in intArrayOf(B.GRASS, B.DIRT, B.SNOW_GRASS, B.MYCEL, B.MUD) && (top == B.AIR || top == B.TALL_GRASS || top == B.FLOWER_RED)) {
            if (top != B.AIR) world.set(ray.x, ray.y + 1, ray.z, B.AIR)
            world.set(ray.x, ray.y, ray.z, B.FARMLAND)
            sound(Sfx.DIG, ray.x + 0.5f, ray.z + 0.5f, 0.8f)
            bump("till"); wearTool()
            tip("garden", "Farmland! Hold Duskwheat Seeds or an Emberroot, aim at it and tap Plant. Crops grow in about half a day, faster in rain or near water, slowly in winter. Strike them when they are ripe.")
            return true
        }
        if ((held == I.SEEDS || held == I.EMBERROOT) && ray.block == B.FARMLAND && top == B.AIR) {
            val sprout = if (held == I.SEEDS) B.SPROUT_WHEAT else B.SPROUT_ROOT
            world.set(ray.x, ray.y + 1, ray.z, sprout)
            planted[pack(ray.x, ray.y + 1, ray.z)] = now
            inv.takeFrom(selected)
            sound(Sfx.DIG, ray.x + 0.5f, ray.z + 0.5f, 1.2f)
            bump("plant")
            return true
        }
        return false
    }

    private fun wearTool() {
        val slot = selected
        if (slot < 0) return
        if (I.def(inv.ids[slot]).durability <= 0) return
        inv.wear[slot] = inv.wear[slot] + 1
        if (inv.wear[slot] >= I.def(inv.ids[slot]).durability) { say("Your ${I.name(inv.ids[slot]).lowercase()} breaks."); inv.takeFrom(slot) }
    }

    /** How long a crop takes, in days, here and now. */
    private fun growDays(x: Int, y: Int, z: Int): Float {
        var t = 0.5f
        if (season == 3) t *= 3f else if (season == 0) t *= 0.85f
        if (localWeather() == Weather.RAIN || localWeather() == Weather.STORM) t *= 0.7f
        var water = false
        loop@ for (dz in -4..4) for (dx in -4..4) for (dy in -2..0) { val id = world.get(x + dx, y + dy, z + dz); if (id == B.WATER || id == B.WELL) { water = true; break@loop } }
        if (water) t *= 0.65f
        return t
    }

    private fun stepGarden(dt: Float) {
        gardenT -= dt
        if (gardenT > 0f) return
        gardenT = 1f
        for ((k, t0) in planted) {
            val (x, y, z) = unpack(k)
            if (!world.ready(x, z)) continue
            val id = world.get(x, y, z)
            if (id != B.SPROUT_WHEAT && id != B.SPROUT_ROOT) { planted.remove(k); continue }
            if (now - t0 >= growDays(x, y, z)) {
                world.set(x, y, z, if (id == B.SPROUT_WHEAT) B.CROPS else B.ROOTS)
                planted.remove(k)
                if (dist2(x.toFloat(), z.toFloat(), player.x, player.z) < 400f) for (i in 0 until 6) particles.add(Particle(x + rnd.nextFloat(), y + 0.6f, z + rnd.nextFloat(), 0f, 1f, 0f, 0.8f, 0xFFE8D870.toInt(), 0.06f, 0f, true))
            }
        }
    }

    // ======== wells, stations, gates ========
    private fun useWell() {
        var filled = 0
        for (i in 0 until inv.size) if (inv.ids[i] == I.SKIN_EMPTY) { val n = inv.counts[i]; inv.ids[i] = I.SKIN_FULL; filled += n }
        thirst = 100f
        sound(Sfx.SPLASH)
        bump("well_drink")
        say(if (filled > 0) "You draw cold water, drink deep, and fill $filled waterskin${if (filled > 1) "s" else ""}." else "You draw cold water from the well and drink deep.")
    }

    private fun toggleGate(x: Int, y: Int, z: Int, id: Int) {
        val to = if (id == B.GATE) B.GATE_OPEN else B.GATE
        if (to == B.GATE && overlaps(player, x, y, z)) return
        world.set(x, y, z, to)
        for (dy in intArrayOf(-1, 1)) { val o = world.get(x, y + dy, z); if (o == B.GATE || o == B.GATE_OPEN) world.set(x, y + dy, z, to) }
        sound(Sfx.GATE, x + 0.5f, z + 0.5f)
    }

    // ======== pets (see Wild) ========
    val pets: List<Mob> get() = mobs.filter { it.tame && !it.dead }
    fun ride(m: Mob): Boolean {
        if (riding != null || dead) return true
        mount = m; m.sitting = false; m.hasGoal = false; player.x = m.x; player.z = m.z; player.y = m.y; cancelAct(); bump("ride")
        say("You swing up onto ${m.petName}'s back.")
        tip("ride", "You're riding! A Strider runs much faster than you can, jumps higher, and you can fight from the saddle. Tap Get down to dismount, and Call (by the minimap) to whistle for your Strider from anywhere above ground.")
        return true
    }

    // ======== camp: building tasks, level by level ========
    class CampTask(val text: String, val target: Int, val goal: Guide.Goal, val progress: (Game) -> Int)
    class CampLevel(val title: String, val intro: String, val tasks: List<CampTask>, val reward: List<Pair<Int, Int>>, val xp: Int)
    @Volatile var campLevel = 0
    private fun placedOrHas(id: Int) = minOf(1, stat("place_$id") + marks.values.count { it == id })
    private fun built(p: Plan) = standing(p)
    private fun lvl() = Settlement.level(this)
    val campLevels: List<CampLevel> = listOf(
        CampLevel("A Roof Over Your Head", "Night comes fast. Gather loose stones and fallen branches, light a fire, pitch a lean-to and set up a bench to work at.", listOf(
            CampTask("Gather stone (loose stones on the ground)", 5, Guide.Goal.Have(B.COBBLE, 5)) { maxOf(it.stat("stones"), it.inv.count(B.COBBLE)) },
            CampTask("Build and place a Campfire", 1, Guide.Goal.Place(B.CAMPFIRE)) { it.placedOrHas(B.CAMPFIRE) },
            CampTask("Pitch a Lean-to Tent (Build menu)", 1, Guide.Goal.Build(Plan.TENT)) { minOf(1, it.built(Plan.TENT) + it.stat("built_TENT")) },
            CampTask("Place a Workbench", 1, Guide.Goal.Place(B.BENCH)) { it.placedOrHas(B.BENCH) },
        ), listOf(I.COOKED_MEAT to 3, B.TORCH to 6, I.WOOD_PICK to 1), 10),
        CampLevel("Hearth and Home", "A Hearth turns a camp into a home: it keeps your stockpile, draws people to you, and lets you build real buildings.", listOf(
            CampTask("Kindle a Hearth", 1, Guide.Goal.Hearth) { if (it.hasHome) 1 else 0 },
            CampTask("Place a Chest", 1, Guide.Goal.Place(B.CHEST)) { it.placedOrHas(B.CHEST) },
            CampTask("Build a Cabin (Build menu)", 1, Guide.Goal.Build(Plan.CABIN)) { minOf(1, it.built(Plan.CABIN) + it.built(Plan.HOUSE)) },
            CampTask("Dig a Well", 1, Guide.Goal.Build(Plan.WELL)) { minOf(1, it.built(Plan.WELL) + it.placedOrHas(B.WELL)) },
        ), listOf(I.HOE to 1, I.SEEDS to 8, I.EMBERROOT to 4, B.GLASS to 4), 15),
        CampLevel("The Garden", "Hunting feeds you today; a garden feeds you every day. Fence it, or the beasts will trample it.", listOf(
            CampTask("Till farmland with a Hoe", 6, Guide.Goal.Till) { it.stat("till") },
            CampTask("Plant seeds or emberroot", 6, Guide.Goal.Plant) { it.stat("plant") },
            CampTask("Harvest ripe crops", 6, Guide.Goal.Harvest) { it.stat("harvest") },
            CampTask("Place Fences", 12, Guide.Goal.Place(B.FENCE)) { it.stat("place_${B.FENCE}") },
        ), listOf(B.GATE to 2, I.BREAD to 4), 15),
        CampLevel("Neighbors", "You are not the last. Survivors wander the land; welcome them, give them homes and work, and your camp becomes a hamlet.", listOf(
            CampTask("Welcome a survivor (talk to one)", 1, Guide.Goal.Text("Survivors (people in plain clothes) wander the land, and new people come to a Hearth that has room. Talk to one and invite them home.")) { minOf(1, it.npcs.size + it.stat("recruit")) },
            CampTask("Reach Hamlet", 1, Guide.Goal.Settle(1)) { if (it.lvl() >= 1) 1 else 0 },
            CampTask("Build a Farm Plot", 1, Guide.Goal.Build(Plan.FARM)) { it.built(Plan.FARM) },
            CampTask("Place a Door or Gate", 1, Guide.Goal.Place(B.GATE)) { minOf(1, it.stat("place_${B.DOOR}") + it.stat("place_${B.GATE}")) },
        ), listOf(I.HEAL_DRAUGHT to 2, B.LANTERN to 2), 20),
        CampLevel("The Craftsman's Yard", "Raw hide rots and fiber frays. Build a tanning rack, a drying rack and a loom, and turn them into something better.", listOf(
            CampTask("Place a Tanning Rack", 1, Guide.Goal.Place(B.TANNING_RACK)) { it.placedOrHas(B.TANNING_RACK) },
            CampTask("Place a Drying Rack", 1, Guide.Goal.Place(B.DRYING_RACK)) { it.placedOrHas(B.DRYING_RACK) },
            CampTask("Place a Loom", 1, Guide.Goal.Place(B.LOOM)) { it.placedOrHas(B.LOOM) },
            CampTask("Make leather armor or a quilted tunic", 1, Guide.Goal.Have(I.LEATHER_VEST, 1)) { g -> minOf(1, intArrayOf(I.LEATHER_VEST, I.LEATHER_HOOD, I.LEATHER_BOOTS, I.CLOTH_TUNIC).sumOf { id -> g.stat("craft_$id") + g.craftHave(id) + g.equip.count { it == id } }) },
        ), listOf(I.LEATHER to 4, I.CLOTH to 4, I.HEAL_DRAUGHT to 1), 20),
        CampLevel("Fire and Iron", "With a smelter you can make steel, and with steel no Hollow will trouble you. Guard the walls with spikes, and find a companion.", listOf(
            CampTask("Build a Smelter", 1, Guide.Goal.Place(B.SMELTER)) { it.placedOrHas(B.SMELTER) },
            CampTask("Make Steel Ingots", 2, Guide.Goal.Have(I.STEEL, 2)) { maxOf(it.stat("craft_${I.STEEL}"), it.craftHave(I.STEEL)) },
            CampTask("Lay Spike Traps", 4, Guide.Goal.Place(B.SPIKES)) { it.stat("place_${B.SPIKES}") },
            CampTask("Tame a cat or hound", 1, Guide.Goal.Tame) { minOf(1, it.stat("tame")) },
        ), listOf(I.STEEL to 2, I.IRON to 4, I.GLIMMER to 3), 30),
        CampLevel("Village and Market", "With five people, homes, a farm and a well, your hamlet becomes a village. Then raise a market: a peddler will keep a shop there.", listOf(
            CampTask("Reach Village", 1, Guide.Goal.Settle(2)) { if (it.lvl() >= 2) 1 else 0 },
            CampTask("Build a Market", 1, Guide.Goal.Build(Plan.MARKET)) { it.built(Plan.MARKET) },
            CampTask("Sell goods at the market shop", 10, Guide.Goal.Text("Talk to the peddler at your market and choose Browse the shop. Sell what you don't need for silver.")) { it.stat("sold") },
            CampTask("Lay roads", 3, Guide.Goal.Build(Plan.PATH)) { it.built(Plan.PATH) },
        ), listOf(I.SILVER to 50, B.STONE_BRICK to 32), 40),
        CampLevel("A Town", "Workshops, a tavern and a watchtower: a village becomes a town, and the shop sells steel.", listOf(
            CampTask("Build a Workshop", 1, Guide.Goal.Build(Plan.WORKSHOP)) { it.built(Plan.WORKSHOP) },
            CampTask("Build a Tavern", 1, Guide.Goal.Build(Plan.TAVERN)) { it.built(Plan.TAVERN) },
            CampTask("Build a Watchtower", 1, Guide.Goal.Build(Plan.WATCHTOWER)) { it.built(Plan.WATCHTOWER) },
            CampTask("Reach Town", 1, Guide.Goal.Settle(3)) { if (it.lvl() >= 3) 1 else 0 },
        ), listOf(I.SILVER to 120, I.AETHER to 2), 60),
        CampLevel("A City", "A town hall, a shrine and walls with towers: the town becomes a city, and the market fills with wonders.", listOf(
            CampTask("Build a Town Hall", 1, Guide.Goal.Build(Plan.TOWNHALL)) { it.built(Plan.TOWNHALL) },
            CampTask("Build a Shrine", 1, Guide.Goal.Build(Plan.SHRINE)) { it.built(Plan.SHRINE) },
            CampTask("Build 3 Watchtowers", 3, Guide.Goal.Build(Plan.WATCHTOWER)) { it.built(Plan.WATCHTOWER) },
            CampTask("Reach City", 1, Guide.Goal.Settle(4)) { if (it.lvl() >= 4) 1 else 0 },
        ), listOf(I.SILVER to 250, I.AETHER to 4, I.GLIMMER to 8), 80),
        CampLevel("The Aether Age", "Brass and skyglass, lamps of living aether: the old magic and new craft become one. Build a Forge Hall and light the streets.", listOf(
            CampTask("Build an Aether Forge Hall", 1, Guide.Goal.Build(Plan.FORGEHALL)) { it.built(Plan.FORGEHALL) },
            CampTask("Make Brass Ingots", 4, Guide.Goal.Have(I.BRASS_INGOT, 4)) { maxOf(it.stat("craft_${I.BRASS_INGOT}"), it.craftHave(I.BRASS_INGOT)) },
            CampTask("Raise Aether Streetlamps", 6, Guide.Goal.Build(Plan.SKYLAMP)) { it.built(Plan.SKYLAMP) },
            CampTask("Build a Clocktower", 1, Guide.Goal.Build(Plan.CLOCKTOWER)) { it.built(Plan.CLOCKTOWER) },
            CampTask("Build an Academy", 1, Guide.Goal.Build(Plan.ACADEMY)) { it.built(Plan.ACADEMY) },
        ), listOf(I.SILVER to 400, I.STORMBRAND to 1), 120),
        CampLevel("Aether City", "Twenty-eight souls and a Spire of skyglass that drinks the sky. After this, the world is yours: build on.", listOf(
            CampTask("Reach Aether City", 1, Guide.Goal.Settle(5)) { if (it.lvl() >= 5) 1 else 0 },
            CampTask("Raise the Aether Spire", 1, Guide.Goal.Build(Plan.SPIRE)) { it.built(Plan.SPIRE) },
        ), listOf(I.SILVER to 1000, I.AETHER to 10), 200),
    )
    fun campCurrent(): CampLevel? = campLevels.getOrNull(campLevel)

    /** How far along a camp task is. Once done it stays done, whatever you use up or pull down afterward. */
    fun campDone(c: CampLevel, t: CampTask): Int {
        val k = "camp_${campLevels.indexOf(c)}_${c.tasks.indexOf(t)}"; if (stat(k) > 0) return t.target
        val p = t.progress(this); if (p >= t.target) { stats[k] = 1; return t.target }
        return p.coerceAtLeast(0)
    }
    /** What a camp task says, with what's really missing when it's the whole town that has to grow. */
    fun campText(c: CampLevel, t: CampTask): String { val g = t.goal; return if (g is Guide.Goal.Settle && campDone(c, t) < t.target) { val w = Settlement.missing(this, g.level); if (w == null) t.text else "${t.text}: ${Settlement.lacking(this, min(g.level, max(1, Settlement.level(this) + 1)))}" } else t.text }

    private fun checkCamp() {
        val c = campCurrent() ?: return
        if (c.tasks.count { campDone(c, it) >= it.target } == c.tasks.size) {
            for ((id, n) in c.reward) give(id, n)
            gainXp(c.xp)
            campLevel++
            sound(Sfx.LEVEL)
            say("Camp level ${campLevel}: \"${c.title}\" complete!" + (campCurrent()?.let { " Next: ${it.title}." } ?: " Your camp is complete. The world is yours to build."))
        }
    }

    /** The next concrete step toward the first unfinished camp task. */
    fun guideStep(): Guide.Step? {
        val c = campCurrent() ?: return runCatching { if (hasHome && Settlement.level(this) < Settlement.MAX) Guide.step(this, Guide.Goal.Settle(Settlement.level(this) + 1)) else if (towns.open) towns.aim()?.let { Guide.step(this, it.second.goal) } else null }.getOrNull()
        val t = c.tasks.firstOrNull { campDone(c, it) < it.target } ?: return null
        return runCatching { Guide.step(this, t.goal) }.getOrNull()
    }

    /** Do what a guide step's button says. */
    fun doGuide(st: Guide.Step) {
        guideT = 0
        when (st.kind) {
            Guide.GO -> guideTo(st.name.ifEmpty { "there" }, st.x, st.z)
            Guide.ASK -> camps.ask()
            Guide.HOLD -> holdItem(st.item)
            Guide.CRAFT -> { craftStation = st.station.coerceAtLeast(0); craftFocus = st.item; openCraft = true }
            Guide.BUILD -> { buildFocus = st.plan; openBuild = true }
        }
    }
    @Volatile var openBuild = false
    @Volatile var guideNow: Guide.Step? = null
    private var guideT = 0
    @Volatile var craftFocus = 0
    @Volatile var buildFocus: Plan? = null

    // ---- the market shop
    @Volatile var openShop = false
    fun shopLevel() = max(2, Settlement.level(this))
    fun buy(w: Shop.Ware): Boolean {
        if (inv.count(I.SILVER) < w.price) { say("You need ${w.price} silver."); return false }
        inv.remove(I.SILVER, w.price)
        if (Gear.isGear(w.id)) give(w.id, 1, false, Gear.rollCrafted(rnd, w.id, 15)) else give(w.id, w.count)
        sound(Sfx.COINS); bump("bought")
        return true
    }
    fun sell(slot: Int, all: Boolean) {
        val id = inv.ids[slot]; if (id == 0 || id == I.SILVER) return
        val p = Shop.sellPrice(id, inv.meta[slot]); if (p <= 0) { say("The shop won't buy that."); return }
        val n = if (all) inv.counts[slot] else 1
        repeat(n) { inv.takeFrom(slot) }
        give(I.SILVER, p * n)
        sound(Sfx.COINS); bump("sold", n)
    }

    /** One line for the tracker: the first unfinished camp task. */
    fun campLine(): String? {
        val c = campCurrent() ?: return towns.line()
        val t = c.tasks.firstOrNull { campDone(c, it) < it.target } ?: return null
        val done = c.tasks.count { campDone(c, it) >= it.target }
        return "Camp ${campLevel + 1}: ${campText(c, t)}" + (if (t.goal is Guide.Goal.Settle) "" else " (${campDone(c, t)}/${t.target})") + "  ·  $done/${c.tasks.size}"
    }

    // ======== tap to act: tap anything in the world and your character walks over and deals with it
    object Act { const val NONE = 0; const val WALK = 1; const val STRIKE = 2; const val USE = 3 }
    /** The renderer's inverse view-projection, for turning a tap on the screen into a ray. */
    @Volatile var invVP = FloatArray(16)
    @Volatile var actKind = Act.NONE
    @Volatile var actMob: Mob? = null
    var actX = 0; var actY = 0; var actZ = 0; var actNx = 0; var actNy = 0; var actNz = 0
    var actWater = false
    var actWalkX = 0f; var actWalkZ = 0f
    private var actStuckT = 0f; private var actLastD = 0f; private var actAge = 0f
    @Volatile var actLabel: String? = null
    var autoJump = false
    var markX = 0f; var markY = 0f; var markZ = 0f; var markT = 0f      // where you tapped, for a little ripple
    private val GROUND = intArrayOf(B.GRASS, B.DIRT, B.SAND, B.SNOW_GRASS, B.SNOW, B.MYCEL, B.ASH, B.MUD, B.FARMLAND, B.GRAVEL, B.CLAY, B.BASALT)

    fun cancelAct() { actKind = Act.NONE; actMob = null; actLabel = null; autoJump = false }

    /** A tap at normalized screen position (-1..1, y up). */
    fun tap(nx: Float, ny: Float) {
        if (aloft || rail.riding || space.active || voyage.lifting || voyage.landing) return
        val m = invVP
        fun un(z: Float): FloatArray { val x = m[0] * nx + m[4] * ny + m[8] * z + m[12]; val y = m[1] * nx + m[5] * ny + m[9] * z + m[13]; val zz = m[2] * nx + m[6] * ny + m[10] * z + m[14]; val w = m[3] * nx + m[7] * ny + m[11] * z + m[15]; return floatArrayOf(x / w, y / w, zz / w) }
        val a = un(-1f); val b = un(1f)
        var dx = b[0] - a[0]; var dy = b[1] - a[1]; var dz = b[2] - a[2]
        val l = sqrt(dx * dx + dy * dy + dz * dz); if (l < 1e-6f || l.isNaN()) return
        dx /= l; dy /= l; dz /= l
        val ox = camPos[0]; val oy = camPos[1]; val oz = camPos[2]
        val hit = RayHit()
        Raycast.cast(world, ox, oy, oz, dx, dy, dz, camBack + 60f, hit) { x, y, z, id, _ -> faded(x, y, z, id) || cutAway(x + 0.5f, y + 0.5f, z + 0.5f) }
        mineLatch = 0
        if (hit.hit) {
            // tapping near a stone or stick in the grass means the stone or stick
            val gp = mineGroup(hit.block)
            if (gp != 1 && (gp == 2 || hit.block in GROUND)) looseNear(hit.x, hit.y, hit.z)?.let { hit.x = it[0]; hit.y = it[1]; hit.z = it[2]; hit.block = world.get(it[0], it[1], it[2]) }
            // extra taps right after picking something up don't cut the grass around it
            if (mineGroup(hit.block) == 2 && hit.block != B.BERRY_BUSH && System.currentTimeMillis() - pickAt < 1300 && abs(hit.x - pickX) <= 2 && abs(hit.z - pickZ) <= 2) return
        }
        // creatures along the ray (a little generous: they're small on a phone)
        var bestM: Mob? = null; var bt = if (hit.hit) hit.dist else camBack + 60f
        for (mb in mobs) {
            if (mb.dead || mb === mount || mb.perch == 1 || mb.perch == Riders.BEHIND || mb.perch == Riders.INSIDE) continue
            val pad = 0.35f
            val t = rayBoxD(ox, oy, oz, dx, dy, dz, mb.x - mb.halfW - pad, mb.y - 0.2f, mb.z - mb.halfW - pad, mb.x + mb.halfW + pad, mb.y + mb.height + 0.3f, mb.z + mb.halfW + pad)
            if (t in 0f..bt) { bt = t; bestM = mb }
        }
        val held = hotbarItem()
        // somebody aboard with you: no need to get up
        if (bestM != null && bestM.perch >= Riders.BEHIND) { if (bestM.type.person) talk(bestM); return }
        if (bestM != null) {
            val mb = bestM
            actMob = mb; actStuckT = 0f; actAge = 0f
            markX = mb.x; markY = mb.y + mb.height + 0.4f; markZ = mb.z; markT = 0.6f
            val pet = wild.friend(mb.type) || wild.herdKind(mb.type) && held in wild.food(mb.type)
            // going up to a wild one: its food in your hand, and a soft step
            if (pet && !mb.tame && !mb.aggro && held !in wild.food(mb.type)) (0 until inv.size).firstOrNull { inv.counts[it] > 0 && inv.ids[it] in wild.food(mb.type) }?.let { selected = it; say("You hold out the ${I.name(inv.ids[it]).lowercase()}, and go gently.") }
            actItem = false
            actKind = if (mb.type.person || mb.tame || (pet && !mb.aggro)) Act.USE else Act.STRIKE
            actLabel = when { mb.type.person -> "Going to talk to ${mb.title}"; actKind == Act.USE -> "Going to ${mb.title}"; mb.type.hostile -> "Fighting the ${mb.title.lowercase()}"; else -> "Hunting the ${mb.title.lowercase()}" }
            return
        }
        if (!hit.hit && !hit.water) return
        val bx: Int; val by: Int; val bz: Int
        if (hit.water && (!hit.hit || hit.dist > 0f) && (held == I.ROD || held == I.BOAT || held == I.SKIN_EMPTY || !hit.hit)) {
            actItem = true; actWater = true; bx = hit.wx; by = hit.wy; bz = hit.wz
            actX = bx; actY = by; actZ = bz; actNx = 0; actNy = 1; actNz = 0
            actKind = if (held == I.ROD || held == I.BOAT || held == I.SKIN_EMPTY) Act.USE else Act.WALK
        } else {
            actWater = false; bx = hit.x; by = hit.y; bz = hit.z
            actX = bx; actY = by; actZ = bz; actNx = hit.nx; actNy = hit.ny; actNz = hit.nz
            val id = hit.block; val d = B.def(id); val hd = I.def(held)
            actItem = planMode == null && !d.interact && id != B.LADDER && (I.isPlaceable(held) || held == I.HOE || held == I.SEEDS || held == I.EMBERROOT)
            actKind = when {
                planMode != null -> Act.USE
                d.interact -> Act.USE
                id == B.LADDER && held != B.LADDER -> { while (actY > player.y + 1.5f && world.get(bx, actY - 1, bz) == B.LADDER) actY--; Act.USE }
                I.isPlaceable(held) -> Act.USE
                held == I.HOE && id in GROUND -> Act.USE
                (held == I.SEEDS || held == I.EMBERROOT) && id == B.FARMLAND -> Act.USE
                id in GROUND && hd.tool != Tool.SHOVEL -> Act.WALK
                // what you've built is safe from taps: to take it down, aim and hold Strike
                d.breakable && mineGroup(id) == 3 && isEdit(bx, by, bz) -> Act.WALK
                d.breakable -> Act.STRIKE
                else -> Act.WALK
            }
        }
        actMob = null; actStuckT = 0f; actAge = 0f
        actWalkX = bx + 0.5f; actWalkZ = bz + 0.5f
        markX = bx + 0.5f; markY = by + 1.05f; markZ = bz + 0.5f; markT = 0.6f
        val nm = B.def(world.get(bx, by, bz)).name.lowercase()
        actLabel = when (actKind) {
            Act.WALK -> "Walking there"
            Act.STRIKE -> when { world.get(bx, by, bz) == B.LOG || world.get(bx, by, bz) == B.PALE_LOG -> "Chopping the tree"; else -> "Gathering $nm" }
            else -> if (world.get(bx, by, bz) == B.LADDER && held != B.LADDER) "Going to climb" else if (planMode != null) "Building here" else if (I.isPlaceable(held)) "Placing ${I.name(held).lowercase()}" else "Going to the $nm"
        }
        for (k in 0 until 8) { val an = k * 0.785f; particles.add(Particle(markX + cos(an) * 0.4f, markY - 0.9f, markZ + sin(an) * 0.4f, cos(an) * 1.2f, 0.6f, sin(an) * 1.2f, 0.45f, 0xFF5AE0F0.toInt(), 0.06f, 0f, true)) }
    }

    private fun rayBoxD(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): Float {
        var tmin = -1e9f; var tmax = 1e9f
        val o = floatArrayOf(ox, oy, oz); val d = floatArrayOf(dx, dy, dz); val lo = floatArrayOf(x0, y0, z0); val hi = floatArrayOf(x1, y1, z1)
        for (k in 0..2) {
            if (abs(d[k]) < 1e-6f) { if (o[k] < lo[k] || o[k] > hi[k]) return -1f; continue }
            var t1 = (lo[k] - o[k]) / d[k]; var t2 = (hi[k] - o[k]) / d[k]
            if (t1 > t2) { val s = t1; t1 = t2; t2 = s }
            tmin = max(tmin, t1); tmax = min(tmax, t2)
            if (tmin > tmax) return -1f
        }
        return if (tmax < 0f) -1f else max(tmin, 0f)
    }

    /** How close you must stand to act on the current target. */
    private fun actReach(): Float = when {
        actKind == Act.WALK -> 0.9f
        actMob != null && actKind == Act.STRIKE -> if (WClass.shoots(gs.wclass)) 22f else (gs.reach.coerceAtMost(4f) + (actMob?.halfW ?: 0f) - 0.2f).coerceAtLeast(1.6f)
        actMob != null -> if (actMob?.tame == false && actMob?.type?.person == false) 3.9f else 2.6f
        else -> 3.4f
    }

    /** Before movement: if acting and not yet close enough, steer toward the target. Returns (mx, my) or null. */
    private fun actSteer(dt: Float): FloatArray? {
        autoJump = false
        if (actKind == Act.NONE) return null
        actAge += dt
        val mb = actMob
        if (mb != null && (mb.dead || !mobs.contains(mb))) { cancelAct(); return null }
        val tx = mb?.x ?: actWalkX; val tz = mb?.z ?: actWalkZ
        val dx = tx - player.x; val dz = tz - player.z
        val d = sqrt(dx * dx + dz * dz)
        if (d > 70f || actAge > 60f) { cancelAct(); return null }
        // close enough horizontally (and vertically, for blocks)?
        val dyOk = mb != null || abs(actY + 0.5f - (player.y + 1f)) < 4.2f
        if (d <= actReach() && dyOk) return null
        // stuck?
        if (d < actLastD - 0.02f) actStuckT = 0f else actStuckT += dt
        actLastD = d
        if (actStuckT > 2.2f) { say("Can't find a way there."); cancelAct(); return null }
        val wx = dx / d; val wz = dz / d
        val fwX = cos(camYaw); val fwZ = sin(camYaw); val rtX = -sin(camYaw); val rtZ = cos(camYaw)
        val gentle = mb != null && !mb.tame && !mb.type.person && actKind == Act.USE && d < 13f
        val k = if (gentle) 0.5f else if (d > 6f) 1f else 0.75f
        if (actStuckT > 0.35f && player.onGround) autoJump = true
        return floatArrayOf((wx * rtX + wz * rtZ) * k, (wx * fwX + wz * fwZ) * k)
    }

    /** After aiming: if close enough, point everything at the target and do the thing. */
    private fun actPerform(dt: Float) {
        if (actKind == Act.NONE) return
        val mb = actMob
        val tx = mb?.x ?: (actX + 0.5f); val tz = mb?.z ?: (actZ + 0.5f)
        val dx = tx - player.x; val dz = tz - player.z
        val d = sqrt(dx * dx + dz * dz)
        val dyOk = mb != null || abs(actY + 0.5f - (player.y + 1f)) < 4.2f
        if (d > actReach() || !dyOk) return
        // face it
        val face = atan2(dz, dx)
        player.yaw = turnToward(player.yaw, face, dt * 14f)
        if (fpView) camYaw = turnToward(camYaw, face, dt * 8f)
        when (actKind) {
            Act.WALK -> { cancelAct(); return }
            Act.STRIKE -> {
                if (mb != null) { targetMob = mb; rangedMob = mb; attackOrMine(dt); if (mb.dead) cancelAct(); return }
                val id = world.get(actX, actY, actZ)
                if (id <= 0 || id == B.WATER) { cancelAct(); return }
                ray.hit = true; ray.x = actX; ray.y = actY; ray.z = actZ; ray.nx = actNx; ray.ny = actNy; ray.nz = actNz; ray.block = id; ray.dist = 2f
                targetMob = null
                attackOrMine(dt)
                if (world.get(actX, actY, actZ) != id) cancelAct()
            }
            Act.USE -> {
                talkMob = null; targetMob = null
                if (mb != null) { ray.hit = false; if (mb.type.person) talkMob = mb else targetMob = mb }
                else if (actWater) { ray.hit = false; ray.water = true; ray.wx = actX; ray.wy = actY; ray.wz = actZ; ray.dist = 2f }
                else { val id = world.get(actX, actY, actZ); ray.hit = id > 0; ray.x = actX; ray.y = actY; ray.z = actZ; ray.nx = actNx; ray.ny = actNy; ray.nz = actNz; ray.block = id; ray.dist = 2f; ray.water = false }
                planMode?.let { computePlan(it) }
                val thing = actItem
                cancelAct()
                if (thing) useItem() else useWorld()
            }
        }
    }

    /** With nothing under the crosshair, Strike swings at the nearest creature in front of you. */
    private fun autoFoe(): Mob? {
        val fy = if (fpView) camYaw else player.yaw
        var best: Mob? = null; var bd = 1e9f
        for (m in mobs) {
            if (m.dead || m.type.person || m.tame || m.bait || m.trust > 0f) continue
            val dx = m.x - player.x; val dz = m.z - player.z; val d = sqrt(dx * dx + dz * dz)
            if (d - m.halfW > gs.reach.coerceAtMost(4f) + 0.8f || abs(m.y - player.y) > 2.5f) continue
            var da = abs(atan2(dz, dx) - fy) % 6.2832f; if (da > 3.1416f) da = 6.2832f - da
            if (da > 1.4f && d > 1.6f) continue
            val score = d + da * 1.5f
            if (score < bd) { bd = score; best = m }
        }
        return best
    }

    private fun readTablet(s: Sanctum?) {
        if (s == null) return
        val k = skey(s)
        val idx = tabletBySanctum.getOrPut(k) { val i = tablets.size; tablets.add(i); gainXp(1); i }
        val hint = when (s.puzzle) {
            Sanctum.P_LATTICE -> "Beneath the carving, a smaller line:\n\"The wall remembers a picture. Watch it shine, then draw it again with your hand.\"\n\n"
            Sanctum.P_RUNES -> { riddlesRead[k] = s.riddle; s.riddle + "\n\n" }
            Sanctum.P_CHIMES -> "Beneath the carving:\n\"Four stones remember a song. Touch one, and listen. Then sing it back to them, stone by stone. A wrong note, and they forget you.\"\n\n"
            Sanctum.P_WHEELS -> { val t = "Beneath the carving:\n\"Four wheels of runes on the north wall. Tap a wheel to turn it. Set them, left to right, so the\n" + s.wheelClue + ".\"\n\n"; riddlesRead[k] = t; t }
            else -> "Beneath the carving:\n\"Three echoes of me wander these halls. Bring them home to the seal.\"\n\n"
        }
        reading = hint + Lore.fragment(idx)
    }

    private fun loot(s: Sanctum, x: Int, y: Int, z: Int): Inventory {
        val c = Inventory(18)
        val r = Random(Noise.hashInt(x, y, z, seed))
        val t = s.tier
        c.add(I.GLIMMER, 2 + r.nextInt(2) + t)
        c.add(I.IRON, 2 + r.nextInt(3) + t)
        if (t >= 1 || r.nextBoolean()) c.add(I.AETHER, 1 + r.nextInt(2) + t / 2)
        c.add(I.HEAL_DRAUGHT, 1 + t / 2)
        if (r.nextFloat() < 0.5f) c.add(I.MANA_TONIC, 1)
        c.add(listOf(I.COOKED_MEAT, I.STEW, I.ROAST_CAP)[r.nextInt(3)], 2)
        if (t >= 2 && r.nextFloat() < 0.5f) c.add(listOf(I.IRON_PICK, I.IRON_SWORD, I.IRON_ARMOR)[r.nextInt(3)], 1)
        if (t >= 3 && r.nextFloat() < 0.4f) c.add(listOf(I.AETHER_BLADE, I.AETHER_PICK)[r.nextInt(2)], 1)
        if (r.nextFloat() < 0.35f) c.add(I.CHART, 1)
        c.add(B.TORCH, 6)
        repeat(1 + (if (r.nextFloat() < 0.4f) 1 else 0)) { val (gid, gm) = Gear.loot(r, t, 1, 1); c.add(gid, 1, gm) }
        return c
    }

    /** Decides a chest's contents the first time anyone opens (or breaks) it. */
    fun chestAt(x: Int, y: Int, z: Int): Inventory {
        val k = pack(x, y, z)
        chests[k]?.let { return it }
        val inv18 = if (opened.add(k)) {
            val s = Sanctum.near(seed, x, z)
            val cache = Caches.at(world.gen, x, y, z)
            val drowned = sea.chest(x, y, z)
            val hollow = if (isEdit(x, y, z)) null else world.gen.grottos.chest(x, y, z)
            when {
                hollow != null -> caves.loot(hollow, x, y, z)
                drowned != null -> drowned
                worlds.away && !isEdit(x, y, z) -> worlds.loot(x, y, z) ?: Inventory(18)
                deep.active && com.spyderrex.sigilwild.engine.DeepFloor.isDeep(x, z) -> deep.loot(x, y, z)
                s != null && y < Sanctum.FY + 6 -> loot(s, x, y, z)
                com.spyderrex.sigilwild.engine.Dungeon.at(seed, x, z, world.gen) != null && y < com.spyderrex.sigilwild.engine.Dungeon.FY + 3 -> dungeonLoot(com.spyderrex.sigilwild.engine.Dungeon.at(seed, x, z, world.gen)!!, x, y, z)
                cache != null -> { bump("cache"); cachesKnown.add(cache.key); say("${cache.name}! Someone hid this long ago."); cacheLoot(cache, x, y, z) }
                else -> Inventory(18)
            }
        } else Inventory(18)
        chests[k] = inv18
        return inv18
    }

    private fun dungeonLoot(d: com.spyderrex.sigilwild.engine.Dungeon, x: Int, y: Int, z: Int): Inventory {
        val inv18 = Inventory(18)
        val r = Random(Noise.hashInt(x, y, z, seed + 91))
        val boss = d.bossChest().let { it.first == x && it.third == z }
        inv18.add(I.GLIMMER, 2 + r.nextInt(4)); inv18.add(I.IRON, 2 + r.nextInt(4)); inv18.add(I.ARROW, 6 + r.nextInt(10))
        if (r.nextBoolean()) inv18.add(listOf(I.HEAL_DRAUGHT, I.MANA_TONIC).random(r), 1 + r.nextInt(2))
        if (d.tier >= 1 || r.nextBoolean()) inv18.add(I.AETHER, 1 + d.tier)
        repeat(if (boss) 3 else 1 + r.nextInt(2)) { val (g, m) = Gear.loot(r, d.tier + (if (boss) 2 else 1), if (boss) 2 else 1, if (boss) 3 else 1); inv18.add(g, 1, m) }
        if (boss) { inv18.add(I.ECHO, 1); inv18.add(I.HEARTH_TOKEN, 3); bump("boss_chest") }
        bump("dungeon_chest")
        return inv18
    }

    private fun cacheLoot(c: Cache, x: Int, y: Int, z: Int): Inventory {
        val inv18 = Inventory(18)
        val r = Random(Noise.hashInt(x, y, z, seed + 77))
        val t = c.tier
        when (c.kind) {
            Caches.CAMP -> {
                inv18.add(I.ARROW, 6 + r.nextInt(8)); inv18.add(listOf(I.COOKED_MEAT, I.COOKED_FISH, I.ROAST_EGG).random(r), 2 + r.nextInt(2))
                inv18.add(I.BANDAGE, 2); inv18.add(B.TORCH, 4); if (r.nextFloat() < 0.5f) inv18.add(I.IRON, 1 + r.nextInt(2) + t)
                val (g, m) = Gear.loot(r, t); inv18.add(g, 1, m)
            }
            Caches.BURIED -> {
                if (arcana.known > 0 && rnd.nextFloat() < 0.3f) arcana.find(Where.CACHE, "It was at the bottom, wrapped in a letter to somebody else.", 3)
                inv18.add(I.GLIMMER, 2 + r.nextInt(3)); inv18.add(I.IRON, 2 + r.nextInt(3) + t); if (t >= 1 || r.nextBoolean()) inv18.add(I.AETHER, 1 + t / 2)
                inv18.add(I.HEAL_DRAUGHT, 1); if (r.nextFloat() < 0.3f) inv18.add(I.CHART, 1)
                repeat(1 + r.nextInt(2)) { val (g, m) = Gear.loot(r, t, if (r.nextFloat() < 0.4f) 1 else 0); inv18.add(g, 1, m) }
            }
            Caches.VAULT -> {
                if (arcana.known > 0) { if (rnd.nextFloat() < 0.65f) arcana.find(Where.CACHE, "Whoever built the vault built it for this. The rest is just what they had in their pockets.") else arcana.rune("It was set into the lid.") }
                inv18.add(I.AETHER, 1 + r.nextInt(2) + t); inv18.add(I.GLIMMER, 3 + r.nextInt(3)); inv18.add(I.IRON, 2 + r.nextInt(4))
                inv18.add(listOf(I.HEAL_DRAUGHT, I.MANA_TONIC).random(r), 1 + r.nextInt(2)); if (r.nextFloat() < 0.25f) inv18.add(I.ECHO, 1)
                repeat(1 + r.nextInt(2)) { val (g, m) = Gear.loot(r, t + 1, 1, 1); inv18.add(g, 1, m) }
            }
            else -> {
                inv18.add(I.ARROW, 8 + r.nextInt(10)); inv18.add(I.IRON, 2 + r.nextInt(3)); inv18.add(I.COAL, 3 + r.nextInt(4))
                if (r.nextFloat() < 0.4f) inv18.add(I.GLIMMER, 2)
                repeat(1 + r.nextInt(2)) { val (g, m) = Gear.loot(r, t, 0); inv18.add(g, 1, m) }
            }
        }
        return inv18
    }

    private fun discoverCaches() {
        val near = Caches.near(world.gen, player.x, player.z, 1) { it.kind != Caches.VAULT && it.key !in cachesKnown } ?: return
        val dx = near.x - player.x; val dz = near.z - player.z
        if (dx * dx + dz * dz < 22f * 22f) {
            if (near.kind == Caches.CAMP && Noise.hash(near.x, near.z, 3, seed) < 0.8f && mobs.none { it.type.person && it.distTo(player) < 30f }) {
                mobs.add(Mob(MobType.SURVIVOR, near.x + 2.5f, near.y.toFloat(), near.z + 1.5f).also { it.npc = Npcs.make(Random(near.x * 31 + near.z + seed)) })
                say("Someone is sitting by the cold hearth. A survivor.")
            }
            cachesKnown.add(near.key); say(when (near.kind) { Caches.CAMP -> "You spot an old camp. Someone left in a hurry."; Caches.BURIED -> "A waycairn. Old travelers marked their hoards this way: dig below it."; else -> "The stump of a watchtower rises from the grass." }) }
    }

    private fun triggerPlate(x: Int, y: Int, z: Int) {
        world.set(x, y, z, B.AIR)
        val s = Sanctum.near(seed, x, z)
        say("A plate sinks underfoot. Somewhere in the dark, something wakes.")
        spawnNear(MobType.WARDEN, s?.tier ?: 1, 7f, 12f)
    }

    // ================================================================= magic
    fun cast() { if (spell < 0) { say("You know no sigils yet. Find a Sanctum."); return }; if (arcana.slots[0] != spell) arcana.slots[0] = spell; arcana.cast(Sigil.all[spell]) }

    /** Water near you turns to ice you can walk on. */
    internal fun iceOver(r: Int) {
        val px = floor(player.x).toInt(); val py = floor(player.y).toInt(); val pz = floor(player.z).toInt()
        for (dz in -r..r) for (dx in -r..r) { if (dx * dx + dz * dz > r * r) continue; for (dy in -3..1) { val x = px + dx; val y = py + dy; val z = pz + dz; if (world.get(x, y, z) == B.WATER && world.get(x, y + 1, z) == B.AIR) world.set(x, y, z, B.ICE) } }
        for (i in 0 until 40) { val a = rnd.nextFloat() * 6.283f; val d = rnd.nextFloat() * r; particles.add(Particle(player.x + cos(a) * d, player.y + 0.3f, player.z + sin(a) * d, 0f, 1.5f, 0f, 1.2f, 0xFFE0F4FF.toInt(), 0.1f, -0.3f, true)) }
    }
    /** Everything you've planted within so many paces is ready. How many that was. */
    internal fun ripen(r: Int): Int { var n = 0; for ((k, _) in planted) { val (x, y, z) = unpack(k); if (dist2(x + 0.5f, z + 0.5f, player.x, player.z) > r * r || !world.ready(x, z)) continue; val id = world.get(x, y, z); if (id != B.SPROUT_WHEAT && id != B.SPROUT_ROOT) continue; world.set(x, y, z, if (id == B.SPROUT_WHEAT) B.CROPS else B.ROOTS); planted.remove(k); n++; for (i in 0 until 5) particles.add(Particle(x + rnd.nextFloat(), y + 0.6f, z + rnd.nextFloat(), 0f, 1.2f, 0f, 0.9f, 0xFFB8E860.toInt(), 0.07f, 0f, true)) }; return n }

    internal fun rootBridge(rank: Int): Boolean {
        if (!ray.hit) return false
        var x = ray.x + ray.nx; var y = ray.y + ray.ny; var z = ray.z + ray.nz
        val len = 4 + rank * 2
        // grow forward along where you look; up the wall if you pointed at a side
        val fx = if (abs(camDir[0]) > abs(camDir[2])) (if (camDir[0] > 0) 1 else -1) else 0
        val fz = if (fx == 0) (if (camDir[2] > 0) 1 else -1) else 0
        val upward = ray.ny == 0
        if (ray.ny == 1) y -= 1
        var placed = 0
        for (i in 0 until len) {
            val cur = world.get(x, y, z)
            if (cur >= 0 && B.def(cur).replaceable && !overlaps(player, x, y, z)) { world.set(x, y, z, B.COBBLE); placed++; chips(x + 0.5f, y + 0.5f, z + 0.5f, B.COBBLE, 3) }
            if (upward) y++ else { x += fx; z += fz }
        }
        // flat ground, with nothing to bridge: a wall comes up instead
        if (placed == 0 && ray.ny == 1) for (w in -1..1) for (h in 1..2) { val wx = ray.x + (if (fx == 0) w else 0); val wz = ray.z + (if (fz == 0) w else 0); val wy = ray.y + h; val cur = world.get(wx, wy, wz); if (cur >= 0 && B.def(cur).replaceable && !overlaps(player, wx, wy, wz)) { world.set(wx, wy, wz, B.COBBLE); placed++; chips(wx + 0.5f, wy + 0.5f, wz + 0.5f, B.COBBLE, 3) } }
        return placed > 0
    }

    internal fun unmake(rank: Int): Boolean {
        if (!ray.hit) return false
        val r = 1.3f + rank * 0.5f
        val ri = r.toInt() + 1
        var n = 0
        for (dz in -ri..ri) for (dy in -ri..ri) for (dx in -ri..ri) {
            if (dx * dx + dy * dy + dz * dz > r * r) continue
            val x = ray.x + dx; val y = ray.y + dy; val z = ray.z + dz
            val id = world.get(x, y, z)
            if (id > 0 && id != B.WATER && B.def(id).breakable && !keepsafe(x, y, z, id)) { breakBlock(x, y, z, true); n++ }
        }
        return n > 0
    }

    internal fun computeSight(): String {
        val px = floor(player.x).toInt(); val pz = floor(player.z).toInt()
        var best: Sanctum? = null; var bd = Float.MAX_VALUE
        val rx = Sanctum.regionOf(px); val rz = Sanctum.regionOf(pz)
        for (dz in -3..3) for (dx in -3..3) {
            val s = Sanctum.of(seed, rx + dx, rz + dz) ?: continue
            if (solved.contains(skey(s))) continue
            val d = sqrt(dist2(px.toFloat(), pz.toFloat(), s.shaftX0 + 2f, s.shaftZ0 + 2f))
            if (d < bd) { bd = d; best = s }
        }
        val parts = ArrayList<String>()
        best?.let { parts += "Sanctum ${bd.toInt()}m ${dirName(it.shaftX0 + 2f - player.x, it.shaftZ0 + 2f - player.z)}" }
        if (sightT > 0f) {
            Caches.near(world.gen, player.x, player.z, 2) { !opened.contains(pack(it.x, it.y, it.z)) }?.let { c ->
                cachesKnown.add(c.key)
                parts += "${c.name} ${sqrt(dist2(player.x, player.z, c.x + 0.5f, c.z + 0.5f)).toInt()}m ${dirName(c.x - player.x, c.z - player.z)}" + (if (c.kind == Caches.VAULT) ", deep" else if (c.kind == Caches.BURIED) ", buried" else "")
            }
            // nearest aether vein within the loaded world
            var ad = Float.MAX_VALUE; var ax = 0; var ay = 0; var az = 0
            val py = floor(player.y).toInt()
            for (dz in -24..24) for (dx in -24..24) {
                val c = world.chunkAt(px + dx, pz + dz) ?: continue
                for (y in maxOf(1, py - 30) until minOf(30, py + 10)) {
                    if (c.get((px + dx) and 15, y, (pz + dz) and 15) == B.AETHER_ORE) {
                        val d = (dx * dx + dz * dz + (y - py) * (y - py)).toFloat()
                        if (d < ad) { ad = d; ax = dx; ay = y; az = dz }
                    }
                }
            }
            if (ad < Float.MAX_VALUE) parts += "Aether ${sqrt(ad).toInt()}m ${dirName(ax.toFloat(), az.toFloat())}, depth ${ay}"
        }
        return parts.joinToString("  ·  ").ifEmpty { "Nothing calls to you here." }
    }

    fun dirName(dx: Float, dz: Float): String {
        // world: -z is north, +x east
        val a = (atan2(dx, -dz) * 180 / PI + 360) % 360
        return listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[(((a + 22.5) % 360) / 45).toInt()]
    }

    // ================================================================= creatures
    private fun spawning(dt: Float) {
        spawnTimer -= dt
        if (spawnTimer > 0) return
        spawnTimer = 1.2f
        if (deep.active || aloft || rail.riding || worlds.away || sea.layer > 0) return
        val hostiles = mobs.count { it.type.hostile }
        val people = mobs.count { it.type.person && it.npc?.recruited != true }
        val calm = mobs.size - hostiles - mobs.count { it.type.person || it.type == MobType.FISH || it.tame }
        val cap = if (tutor.calm) 0 else (Difficulty.hostileCap[difficulty] * nights.crowd).toInt()
        val px = floor(player.x).toInt(); val pz = floor(player.z).toInt()
        val a = rnd.nextFloat() * 6.283f; val d = 18f + rnd.nextFloat() * 18f
        val x = floor(player.x + cos(a) * d).toInt(); val z = floor(player.z + sin(a) * d).toInt()
        if (!world.ready(x, z)) return
        if (wardT > 0 && dist2(x.toFloat(), z.toFloat(), wardX, wardZ) < 100f) return
        val nearHome = hasHome && dist2(x.toFloat(), z.toFloat(), homeX.toFloat(), homeZ.toFloat()) < (safeRadius() + 4f).let { it * it } || towns.safe(x.toFloat(), z.toFloat()) || roads.lit(x.toFloat(), z.toFloat())
        val surf = world.surfaceY(x, z)
        val bio = world.gen.biome(x, z)
        val inSanctum = Sanctum.near(seed, px, pz) != null && player.y < Sanctum.FY + 6
        val underground = player.y < surf - 6 && buried(floor(player.x).toInt(), floor(player.z).toInt(), 2f) || inSanctum
        if (underground) {
            if (hostiles >= min(6, cap) || nearHome || caves.here != null) return
            // find a cave floor near the player's depth
            val py = floor(player.y).toInt()
            for (dy in -6..6) {
                val y = py + dy
                if (world.get(x, y, z) == B.AIR && world.get(x, y + 1, z) == B.AIR && world.get(x, y - 1, z).let { it > 0 && B.solid[it] }) {
                    if (lightNear(x, y, z, 8)) return
                    if (!inSanctum && nightfolk.below(x, y, z, levelHere(), min(6, cap) - hostiles)) return
                    val t = if (inSanctum) MobType.HOLLOW else if (rnd.nextFloat() < 0.55f) MobType.CRAWLER else MobType.HOLLOW
                    mobs.add(Mob(t, x + 0.5f, y.toFloat(), z + 0.5f, levelHere(), champion = rollChampion()))
                    return
                }
            }
            return
        }
        val y = surf + 1
        // fish in rivers, ponds, lakes and the sea
        val wy = world.waterY(x, z)
        if (wy > 0) {
            if (sea.near && wy - surf > 4) return      // the sea has fish of its own
            if (mobs.count { it.type == MobType.FISH } < 7) repeat(if (wy - surf > 1) 1 + rnd.nextInt(3) else 1) { mobs.add(Mob(MobType.FISH, x + 0.3f + rnd.nextFloat() * 0.4f, wy + 0.3f, z + 0.3f + rnd.nextFloat() * 0.4f)) }
            return
        }
        if (world.get(x, y, z) != B.AIR) return
        // other people: survivors, peddlers, pilgrims; the Lamplighter by night; Thread-Cutters far from home
        val far = sqrt(player.x * player.x + player.z * player.z)
        if (!nearHome && hostiles < cap && (nightfolk.wander(x, y, z, bio, levelHere(), cap - hostiles) || foes.wander(x, y, z, bio, levelHere()))) return
        if (people < 3 && !nearHome && rnd.nextFloat() < 0.14f) {
            if (isNight) {
                if (lampNight != day && mobs.none { it.type == MobType.LAMPLIGHTER } && rnd.nextFloat() < 0.5f) { mobs.add(Mob(MobType.LAMPLIGHTER, x + 0.5f, y + 1f, z + 0.5f).also { it.npc = Npc("The Lamplighter", Trade.MYSTIC, 0, 0, 0) }); return }
            } else {
                val t = when (rnd.nextInt(10)) { in 0..5 -> MobType.SURVIVOR; in 6..7 -> MobType.PEDDLER; else -> MobType.PILGRIM }
                val npc = if (t == MobType.SURVIVOR) Npcs.make(rnd) else Npc(Npcs.name(rnd), Trade.FORAGER, rnd.nextInt(1 shl 20), 0, 0)
                mobs.add(Mob(t, x + 0.5f, y.toFloat(), z + 0.5f).also { it.npc = npc })
                if (t == MobType.SURVIVOR) { say("Someone's out there on their own, to the ${dirName(x - player.x, z - player.z)}: a survivor."); tip("lone", "A survivor, walking alone. They show as a gold dot on the little map. Go over and talk to them, and ask them to come and live at your Hearth.") }
                return
            }
        }
        if (cap > 0 && far > 140f && !nearHome && hostiles < cap && rnd.nextFloat() < (if (isNight) 0.05f else 0.03f) * rule.rate) {
            val n = 1 + rnd.nextInt(if (difficulty >= 2) 3 else 2)
            repeat(n) { k -> mobs.add(Mob(MobType.CUTTER, x + 0.5f + k, y.toFloat(), z + 0.5f, levelHere(), champion = k == 0 && rollChampion()).also { it.archer = k > 0 && rnd.nextFloat() < 0.5f }) }
            return
        }
        if (isNight) {
            if (hostiles >= cap || nearHome || lightNear(x, y, z, 10)) return
            val t = if (bio == Biome.TUNDRA && rnd.nextFloat() < 0.5f) MobType.FROSTWOLF else if (bio == Biome.ASHLANDS && rnd.nextFloat() < 0.6f) MobType.CINDER_HOUND else if (bio == Biome.FUNGAL && rnd.nextFloat() < 0.3f) MobType.CRAWLER else MobType.HOLLOW
            mobs.add(Mob(t, x + 0.5f, y.toFloat(), z + 0.5f, levelHere(), champion = rollChampion()))
            if (bio == Biome.WEIRDWOOD || rnd.nextFloat() < 0.15f) if (calm < 8) mobs.add(Mob(MobType.WISP, x + 0.5f, y + 2f, z + 0.5f))
            if (rnd.nextFloat() < 0.2f && calm < 8) mobs.add(Mob(MobType.MOTH, x + 0.5f, y + 2f, z + 0.5f))
        } else {
            if (calm >= 9) return
            // wild cats and stray hounds, to tame
            if ((bio == Biome.PLAINS || bio == Biome.FOREST || bio == Biome.BLOSSOM || bio == Biome.SHORE) && rnd.nextFloat() < 0.08f && mobs.count { !it.tame && (it.type == MobType.CAT || it.type == MobType.DOG) } < 2) {
                mobs.add(Mob(if (rnd.nextBoolean()) MobType.CAT else MobType.DOG, x + 0.5f, y.toFloat(), z + 0.5f)); return
            }
            // striders on open ground, once you've found your feet
            if ((bio == Biome.PLAINS || bio == Biome.BLOSSOM || bio == Biome.SHORE || bio == Biome.DESERT) && day >= 2 && rnd.nextFloat() < 0.07f && mobs.none { it.type == MobType.STRIDER }) {
                mobs.add(Mob(MobType.STRIDER, x + 0.5f, y.toFloat(), z + 0.5f)); tip("strider", "That tall crested bird is a Strider. Hold out duskberries, wheat or bread and wait: it will come to you, a few steps at a time. Feed it two or three times and you can ride it."); return
            }
            // turtles and herons by fresh water
            if (rnd.nextFloat() < 0.25f) {
                var wet = false
                loop@ for (dz in -5..5 step 2) for (dx in -5..5 step 2) if (world.waterY(x + dx, z + dz) > 0) { wet = true; break@loop }
                if (wet) {
                    val q = rnd.nextFloat()
                    val t = if (q < 0.3f && mobs.none { it.type == MobType.OTTER && !it.tame }) MobType.OTTER else if (q < 0.55f) MobType.TURTLE else if (q < 0.8f) MobType.HERON else MobType.DUSKFOWL
                    val m = Mob(t, x + 0.5f, y.toFloat(), z + 0.5f); mobs.add(m); wild.family(m); return
                }
            }
            val r = rnd.nextFloat()
            val t = when (bio) {
                Biome.TUNDRA -> when { r < 0.2f -> MobType.FROSTWOLF; r < 0.45f -> MobType.ELK; r < 0.7f -> MobType.RABBIT; r < 0.82f -> MobType.BEAR; else -> MobType.FOX }
                Biome.DESERT -> if (r < 0.8f) MobType.SKINK else MobType.RABBIT
                Biome.PEAKS -> when { r < 0.45f -> MobType.ELK; r < 0.8f -> MobType.RAM; else -> MobType.RABBIT }
                Biome.SHORE -> when { r < 0.4f -> MobType.CRAB; r < 0.75f -> MobType.DUSKFOWL; else -> MobType.TOAD }
                Biome.ASHLANDS -> when { r < 0.6f -> MobType.NEWT; r < 0.85f -> MobType.SKINK; else -> MobType.CINDER_HOUND }
                Biome.FUNGAL -> when { r < 0.35f -> MobType.SHAMBLER; r < 0.6f -> MobType.TOAD; r < 0.8f -> MobType.MOTH; else -> MobType.RABBIT }
                Biome.BLOSSOM -> when { r < 0.35f -> MobType.RAM; r < 0.6f -> MobType.RABBIT; r < 0.8f -> MobType.FOX; else -> MobType.DUSKFOWL }
                Biome.MARSH -> when { r < 0.45f -> MobType.TOAD; r < 0.8f -> MobType.DUSKFOWL; else -> MobType.BOAR }
                Biome.WEIRDWOOD -> when { r < 0.3f -> MobType.WISP; r < 0.55f -> MobType.MOSSBACK; r < 0.75f -> MobType.FOX; else -> MobType.MOTH }
                Biome.FOREST -> if (isNight && r < 0.15f) MobType.OWL else when { r < 0.25f -> MobType.MOSSBACK; r < 0.45f -> MobType.BOAR; r < 0.6f -> MobType.FOX; r < 0.78f -> MobType.RABBIT; r < 0.9f -> MobType.DUSKFOWL; else -> MobType.BEAR }
                else -> when { r < 0.3f -> MobType.RABBIT; r < 0.55f -> MobType.DUSKFOWL; r < 0.75f -> MobType.MOSSBACK; r < 0.9f -> MobType.ELK; else -> MobType.BOAR }
            }
            if (t.hostile && (hostiles >= min(4, cap) || nearHome)) return
            val head = Mob(t, x + 0.5f, y.toFloat() + (if (t.flier) 2f else 0f), z + 0.5f); mobs.add(head)
            // herds and flocks keep together, and some have little ones at their heels
            if (t == MobType.ELK || t == MobType.DUSKFOWL || t == MobType.RABBIT || t == MobType.RAM) repeat(rnd.nextInt(3)) { mobs.add(Mob(t, x + 0.5f + rnd.nextFloat() * 3 - 1.5f, y.toFloat() + 0.5f, z + 0.5f + rnd.nextFloat() * 3 - 1.5f).also { it.leader = head }) }
            wild.family(head)
        }
    }

    private fun rollChampion(): Boolean = difficulty > 0 && day >= 2 && mobs.none { it.champion && !it.dead } && rnd.nextFloat() < (0.05f + levelHere() * 0.01f) * rule.champ * nights.crowd * nights.crowd

    fun levelHere(): Int {
        if (deep.active) return deep.mobLevel()
        val d = sqrt(player.x * player.x + player.z * player.z)
        return (d / 450f).toInt().coerceAtMost(7) + (if (day > 6) 1 else 0) + ((level - 1) * rule.pace).toInt()
    }

    private fun lightNear(x: Int, y: Int, z: Int, r: Int): Boolean {
        for (q in 0 until litCount) { val lx = litNear[q * 3]; val ly = litNear[q * 3 + 1]; val lz = litNear[q * 3 + 2]; if (abs(lx - x) <= r && abs(ly - y) <= r && abs(lz - z) <= r) return true }
        return false
    }

    private fun spawnNear(t: MobType, level: Int, dMin: Float, dMax: Float) {
        for (tries in 0 until 30) {
            val a = rnd.nextFloat() * 6.283f; val d = dMin + rnd.nextFloat() * (dMax - dMin)
            val x = floor(player.x + cos(a) * d).toInt(); val z = floor(player.z + sin(a) * d).toInt()
            val y0 = floor(player.y).toInt()
            for (dy in -2..2) {
                val y = y0 + dy
                if (world.get(x, y, z) == B.AIR && world.get(x, y + 1, z) == B.AIR && world.get(x, y + 2, z).let { it == B.AIR || t.height < 2f } && world.get(x, y - 1, z).let { it > 0 && B.solid[it] }) {
                    mobs.add(Mob(t, x + 0.5f, y.toFloat(), z + 0.5f, level, champion = t == MobType.WARDEN && level >= 2 && rnd.nextFloat() < 0.25f).also { it.aggro = true }); return
                }
            }
        }
    }

    // ================================================================= projectiles & particles
    private fun stepProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.arrow) p.vy -= p.gravity * dt
            if (p.flight != null) arcana.steer(p, dt)
            val steps = 4
            for (s in 0 until steps) {
                p.x += p.vx * dt / steps; p.y += p.vy * dt / steps; p.z += p.vz * dt / steps
                val id = world.get(floor(p.x).toInt(), floor(p.y).toInt(), floor(p.z).toInt())
                if (id < 0 || B.solid[id]) { p.dead = true; break }
                if (p.hostile) {
                    if (!dead && abs(player.x - p.x) < 0.45f && p.y > player.y && p.y < player.y + 1.85f && abs(player.z - p.z) < 0.45f) { if (graceT <= 0f) hurt(p.damage.toFloat(), p.by, true); p.dead = true; break }
                    continue
                }
                for (m in mobs) if (!m.dead && !m.hid && !m.type.person && !m.tame && abs(m.x - p.x) < m.halfW + 0.3f && p.y > m.y && p.y < m.y + m.height && abs(m.z - p.z) < m.halfW + 0.3f) {
                    if (p.flight != null) { if (arcana.met(p, m)) { p.dead = true; break } else continue }
                    if (p.src < 0) { val wk = if (p.arrow || p.src == Projectile.TOWER) 1f else Weak.mul(m.type, Weak.FIRE); val dd = (p.damage * wk).toInt(); m.hp -= dd; pop(m.x, m.y + m.height + 0.2f, m.z, if (wk > 1f) "$dd weak!" else "$dd", if (wk > 1f) 0xFFFF9A40.toInt() else 0xFFFFFFFF.toInt()); m.hurt = 0.3f; m.aggro = m.type.hostile || m.type.neutral; m.flee = 3f; if (m.hp <= 0) kill(m) }
                    else strike(m, p.damage.toFloat(), p.src, true)
                    if (p.arrow) { m.vx += p.vx * 0.08f; m.vz += p.vz * 0.08f }
                    p.dead = true; break
                }
                if (p.dead) break
            }
            if (!p.arrow && rnd.nextFloat() < 0.9f) particles.add(Particle(p.x, p.y, p.z, rnd.nextFloat() - 0.5f, rnd.nextFloat(), rnd.nextFloat() - 0.5f, 0.35f, p.color.toInt(), 0.08f, -1f, true))
            if (p.flight != null && (p.dead || p.life <= 0)) { arcana.spent(p); it.remove(); continue }
            if (p.boom > 0f && (p.dead || p.life <= 0)) { explode(p); it.remove(); continue }
            if ((p.src == WClass.GUN || p.src == Projectile.TOWER) && (p.dead || p.life <= 0)) { if (particles.size < 600) for (i in 0 until 4) particles.add(Particle(p.x, p.y, p.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 3, rnd.nextFloat() * 4 - 2, 0.35f, p.color.toInt(), 0.07f, 3f, true)); it.remove(); continue }
            if (p.big && (p.dead || p.life <= 0)) { chips(p.x, p.y, p.z, B.COBBLE, 14); sound(Sfx.STONES, p.x, p.z, 0.9f); sound(Sfx.THUD, p.x, p.z, 0.8f); if (dist2(p.x, p.z, player.x, player.z) < 400f) shake = max(shake, 0.2f); if (p.hostile && !dead && graceT <= 0f && dodgeT <= 0f && dist2(p.x, p.z, player.x, player.z) < 4f && abs(p.y - player.y) < 2.5f) hurt(p.damage * 0.5f, p.by); it.remove(); continue }
            if (p.arrow && (p.dead || p.life <= 0)) { chips(p.x, p.y, p.z, B.PLANKS, 3); it.remove(); continue }
            if ((p.dead || p.life <= 0) && p.src == WClass.WAND) {
                glows.add(Glow(p.x, p.y, p.z, 1.5f, 0.8f, 0.6f, 1f, 4f))
                for (i in 0 until 8) particles.add(Particle(p.x, p.y, p.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 3, rnd.nextFloat() * 4 - 2, 0.5f, 0xFFC89BFF.toInt(), 0.08f, 3f, true))
                it.remove(); continue
            }
            if (p.dead || p.life <= 0) {
                glows.add(Glow(p.x, p.y, p.z, 6f, 1f, 0.55f, 0.2f, 7f))
                for (i in 0 until 12) particles.add(Particle(p.x, p.y, p.z, rnd.nextFloat() * 6 - 3, rnd.nextFloat() * 5, rnd.nextFloat() * 6 - 3, 0.6f, 0xFFFFB050.toInt(), 0.1f, 4f, true))
                it.remove()
            }
        }
    }

    /** A rocket, at the end of its career. */
    private fun explode(p: Projectile) {
        val r = p.boom; glows.add(Glow(p.x, p.y, p.z, 9f, 1f, 0.6f, 0.25f, 5f)); sound(Sfx.EXPLODE, p.x, p.z, 0.9f); sound(Sfx.BOOM, p.x, p.z, 1f); val pd = dist2(p.x, p.z, player.x, player.z); if (pd < 400f) shake = max(shake, 0.35f)
        for (k in 0 until 26) { val a = rnd.nextFloat() * 6.283f; val v = 2f + rnd.nextFloat() * 6f; particles.add(Particle(p.x, p.y + 0.2f, p.z, cos(a) * v, rnd.nextFloat() * 6f, sin(a) * v, 0.5f + rnd.nextFloat() * 0.4f, if (k % 3 == 0) 0xFFFFF0C0.toInt() else if (k % 3 == 1) 0xFFFF8A30.toInt() else 0xFF6A6058.toInt(), 0.16f, 3f, k % 3 != 2)) }
        for (m in mobs) { if (m.dead || m.tame || m.type.person) continue; val d = sqrt(dist2(p.x, p.z, m.x, m.z)) - m.halfW; if (d > r || abs(m.y + m.height * 0.4f - p.y) > r + m.height * 0.5f) continue; strike(m, p.damage * (1f - max(0f, d) / r * 0.55f), WClass.GUN, true); if (!foes.moves(m)) { m.vy = 6f; m.vx += (m.x - p.x) * 2.5f; m.vz += (m.z - p.z) * 2.5f } }
    }
    /** How hot your gun is, and how long until it's fit to fire. */
    @Volatile var heat = 0f; @Volatile var hotT = 0f; private var jetT = 1.3f
    private fun stepParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) { it.remove(); continue }
            p.vy -= p.gravity * dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
            val id = world.get(floor(p.x).toInt(), floor(p.y).toInt(), floor(p.z).toInt())
            if (id > 0 && B.solid[id]) { p.vx *= 0.3f; p.vz *= 0.3f; p.vy = 0f; p.y = floor(p.y) + 1.01f }
        }
        if (particles.size > 900) particles.subList(0, particles.size - 900).clear()
        val g = glows.iterator()
        while (g.hasNext()) { val x = g.next(); x.life -= dt; if (x.life <= 0) g.remove() }
    }

    // ================================================================= map
    private fun updateMap() {
        if (deep.active) return
        var map = 0
        for (c in world.loadedChunks()) {
            if (!c.generated || com.spyderrex.sigilwild.engine.Under.layer(c.cx * 16 + 8, c.cz * 16 + 8) > 0) continue
            val k = Chunk.key(c.cx, c.cz)
            // only what's changed since it was last drawn
            val v = c.version; if ((c.mapped == v || v == 0) && chart.knows(c.cx, c.cz)) continue
            if (map++ >= 3) break
            c.mapped = v
            val cols = ShortArray(256)
            for (z in 0 until 16) for (x in 0 until 16) {
                var y = Chunk.H - 1; var i = Chunk.idx(x, y, z); val l = c.blocks
                while (y > 0) { val b = l[i].toInt() and 255; if (b != B.AIR && B.shape[b] != com.spyderrex.sigilwild.engine.Shape.CROSS) break; y--; i -= 256 }
                val id = c.get(x, y, z)
                val base = blockColors[if (B.wet[id]) B.WATER else id]
                if (B.wet[id]) { cols[z * 16 + x] = com.spyderrex.sigilwild.engine.Chart.pack(sea.tint(base, (y - c.height[z * 16 + x]).let { d -> if (d > 24) 60 else d })); continue }
                val shade = (0.75f + (y - Chunk.SEA) * 0.012f).coerceIn(0.55f, 1.25f)
                val r = (((base shr 16) and 255) * shade).toInt().coerceIn(0, 255); val gg = (((base shr 8) and 255) * shade).toInt().coerceIn(0, 255); val b = ((base and 255) * shade).toInt().coerceIn(0, 255)
                cols[z * 16 + x] = com.spyderrex.sigilwild.engine.Chart.pack((r shl 16) or (gg shl 8) or b)
            }
            chart.put(c.cx, c.cz, cols)
        }
    }

    // ================================================================= pack & chest helpers (called from the UI via post)
    fun useFromPack(slot: Int) {
        val id = inv.ids[slot]; if (inv.counts[slot] <= 0) return
        val d = I.def(id)
        if (d.slot != Slot.NONE) { equipFrom(slot); return }
        when (d.kind) {
            Kind.FOOD, Kind.POTION -> {
                eatCd = 0.6f; sound(Sfx.EAT); tutor.eaten()
                hunger = min(100f, hunger + d.hunger); thirst = min(100f, thirst + d.thirst)
                hp = (hp + d.heal).coerceIn(1f, maxHp.toFloat()); mana = min(maxMana.toFloat(), mana + d.mana)
                inv.takeFrom(slot); if (id == I.SKIN_FULL) inv.add(I.SKIN_EMPTY, 1)
                say("You ${if (d.kind == Kind.POTION) "drink" else "eat"} the ${d.name.lowercase()}.")
            }
            else -> {}
        }
    }

    /** Puts on (or wields) the gear in a pack slot; whatever was there goes back into that slot. */
    fun equipFrom(slot: Int) {
        if (inv.counts[slot] <= 0) return
        val id = inv.ids[slot]; val d = I.def(id)
        val k = d.slot; if (k == Slot.NONE) return
        val oid = equip[k]; val om = equipMeta[k]; val ow = equipWear[k]
        equip[k] = id; equipMeta[k] = inv.meta[slot]; equipWear[k] = inv.wear[slot]
        inv.clearSlot(slot)
        if (oid != 0) { inv.ids[slot] = oid; inv.counts[slot] = 1; inv.meta[slot] = om; inv.wear[slot] = ow }
        bump("equip_$k")
        say(if (k == Slot.WEAPON) "You take up the ${Gear.name(id, equipMeta[k])}." else "You put on the ${Gear.name(id, equipMeta[k])}.")
        refreshGear(); hp = min(hp, maxHp.toFloat())
    }

    fun unequip(k: Int = Slot.BODY) {
        if (equip[k] == 0) return
        if (inv.add(equip[k], 1, equipMeta[k], equipWear[k]) == 0) {
            say("You take off the ${I.name(equip[k])}.")
            equip[k] = 0; equipMeta[k] = 0; equipWear[k] = 0
            refreshGear(); hp = min(hp, maxHp.toFloat())
        } else say("Your pack is full.")
    }

    fun dropSlot(slot: Int) { if (inv.counts[slot] > 0) { say("You discard the ${I.name(inv.ids[slot]).lowercase()}."); inv.takeFrom(slot, inv.counts[slot]) } }

    // ---- the smith's work: gear is addressed as (equipped?, index)
    fun gearId(eq: Boolean, i: Int) = if (eq) equip[i] else inv.ids[i].takeIf { inv.counts[i] > 0 } ?: 0
    fun gearMeta(eq: Boolean, i: Int) = if (eq) equipMeta[i] else inv.meta[i]
    fun gearWear(eq: Boolean, i: Int) = if (eq) equipWear[i] else inv.wear[i]
    private fun setGear(eq: Boolean, i: Int, meta: Int, wear: Int) { if (eq) { equipMeta[i] = meta; equipWear[i] = wear } else { inv.meta[i] = meta; inv.wear[i] = wear }; refreshGear() }

    /** Where the smith's work on this piece can be done. */
    fun forgeStation(id: Int) = if (I.def(id).gtier >= 2) Recipes.ALTAR else Recipes.BENCH

    fun canPay(cost: List<Pair<Int, Int>>) = cost.all { craftHave(it.first) >= it.second }
    private fun pay(cost: List<Pair<Int, Int>>) { for ((id, n) in cost) takeForCraft(id, n); storesAt = 0L }

    fun reinforce(eq: Boolean, i: Int) {
        val id = gearId(eq, i); if (id == 0 || !Gear.isGear(id)) return
        val m = gearMeta(eq, i)
        if (Gear.upgrade(m) >= Gear.MAX_UPGRADE) { say("It cannot be made any finer."); return }
        if (forgeStation(id) !in stationsNear()) { say("You need to be near a ${Recipes.stationNames[forgeStation(id)]}."); return }
        val cost = Gear.upgradeCost(id, m)
        if (!canPay(cost)) { say("You lack the materials."); return }
        pay(cost)
        val nm = Gear.withUpgrade(m, Gear.upgrade(m) + 1)
        setGear(eq, i, nm, 0)
        bump("reinforce"); if (eq) needs.finished("up|$i")
        say("Reinforced: ${Gear.name(id, nm)}.")
        for (k in 0 until 16) particles.add(Particle(player.x, player.y + 1.2f, player.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 0.6f, 0xFFFFC060.toInt(), 0.07f, 6f, true))
    }

    fun repair(eq: Boolean, i: Int) {
        val id = gearId(eq, i); if (id == 0 || gearWear(eq, i) <= 0) return
        if (forgeStation(id) !in stationsNear()) { say("You need to be near a ${Recipes.stationNames[forgeStation(id)]}."); return }
        val cost = Gear.repairCost(id)
        if (!canPay(cost)) { say("You lack the materials."); return }
        pay(cost); setGear(eq, i, gearMeta(eq, i), 0)
        say("Repaired: ${I.name(id)}.")
    }

    fun enchant(eq: Boolean, i: Int) {
        val id = gearId(eq, i); if (id == 0 || !Gear.isGear(id)) return
        if (Recipes.ALTAR !in stationsNear()) { say("Enchanting needs an altar's light. Find a Sanctum's altar."); return }
        if (!canPay(Gear.enchantCost)) { say("You need 3 glimmer and an aether shard."); return }
        pay(Gear.enchantCost)
        val m = gearMeta(eq, i)
        val nm = Gear.enchant(rnd, id, m)
        setGear(eq, i, nm, gearWear(eq, i))
        bump("enchant")
        say("The altar flares. ${Gear.name(id, nm)}: ${Affix.desc[Gear.affix(nm)]}.")
        glows.add(Glow(player.x, player.y + 1.5f, player.z, 1.5f, 0.8f, 0.6f, 1f, 6f))
    }

    fun salvage(slot: Int) {
        val id = gearId(false, slot); if (id == 0 || !Gear.isGear(id)) return
        if (Recipes.BENCH !in stationsNear()) { say("You need a Workbench to break gear down."); return }
        val back = Gear.salvage(id, inv.meta[slot])
        say("You break down the ${Gear.name(id, inv.meta[slot])}.")
        inv.clearSlot(slot)
        for ((rid, n) in back) give(rid, n)
    }

    fun sortPack() { inv.sortPack(8) }

    /** Moves a whole stack between the open chest and the pack. */
    fun chestMove(fromChest: Boolean, slot: Int) {
        val c = openBox() ?: return
        val src = if (fromChest) c else inv; val dst = if (fromChest) inv else c
        if (src.counts[slot] <= 0) return
        val id = src.ids[slot]
        if (!fromChest && openChest == ARMORY_KEY && !Gear.isGear(id)) { say("Only weapons and armor go on the racks."); return }
        val n0 = src.counts[slot]; val meta0 = src.meta[slot]
        val left = dst.add(id, src.counts[slot], src.meta[slot], src.wear[slot])
        if (left == 0) src.clearSlot(slot) else src.counts[slot] = left
        if (left < n0) { sound(if (Gear.isGear(id)) Sfx.LOOT else Sfx.PICKUP); if (fromChest) say(if (Gear.isGear(id)) "+ ${Gear.name(id, meta0)}" else "+${n0 - left} ${I.name(id)}") }
        else say(if (fromChest) "Your pack is full." else "The chest is full.")
        if (fromChest && left == 0 && Gear.isGear(id)) bump("loot_gear")
    }

    /** Drag and drop. Places: 0 your pack, 1 the open chest, 2 what you wear. */
    fun moveStack(from: Int, i: Int, to: Int, j: Int) {
        if (from == to && i == j) return
        val c = openBox()
        if (from == 2 && to == 2) return
        if (from == 2) {
            val d = (if (to == 0) inv else c) ?: return
            if (j !in 0 until d.size || equip[i] == 0) return
            if (d.counts[j] > 0) { if (to == 0 && I.def(inv.ids[j]).slot == i) equipFrom(j) else say("Drop it on an empty space."); return }
            d.ids[j] = equip[i]; d.counts[j] = 1; d.meta[j] = equipMeta[i]; d.wear[j] = equipWear[i]
            equip[i] = 0; equipMeta[i] = 0; equipWear[i] = 0; refreshGear(); hp = min(hp, maxHp.toFloat()); sound(Sfx.EQUIP); return
        }
        val a = (if (from == 0) inv else c) ?: return
        if (i !in 0 until a.size || a.counts[i] <= 0) return
        if (to == 2) {
            if (I.def(a.ids[i]).slot != j) { say("That doesn't go there."); return }
            if (from == 0) equipFrom(i)
            else { val oid = equip[j]; val om = equipMeta[j]; val ow = equipWear[j]; equip[j] = a.ids[i]; equipMeta[j] = a.meta[i]; equipWear[j] = a.wear[i]; a.clearSlot(i); if (oid != 0) { a.ids[i] = oid; a.counts[i] = 1; a.meta[i] = om; a.wear[i] = ow }; refreshGear(); hp = min(hp, maxHp.toFloat()) }
            sound(Sfx.PICKUP); return
        }
        val b = (if (to == 0) inv else c) ?: return
        if (j !in 0 until b.size) return
        val id = a.ids[i]; val mx = I.def(id).stack
        if (from == 1 && to == 0 && Gear.isGear(id)) bump("loot_gear")
        if (b.counts[j] > 0 && b.ids[j] == id && b.meta[j] == a.meta[i] && b.counts[j] < mx) {
            val k = min(a.counts[i], mx - b.counts[j]); b.counts[j] += k; a.counts[i] -= k; if (a.counts[i] <= 0) a.clearSlot(i)
        } else {
            val ti = a.ids[i]; val tc = a.counts[i]; val tm = a.meta[i]; val tw = a.wear[i]
            a.ids[i] = b.ids[j]; a.counts[i] = b.counts[j]; a.meta[i] = b.meta[j]; a.wear[i] = b.wear[j]
            b.ids[j] = ti; b.counts[j] = tc; b.meta[j] = tm; b.wear[j] = tw
            if (a.counts[i] <= 0) a.clearSlot(i)
        }
        storesAt = 0L; sound(Sfx.PICKUP)
    }
    /** Splits a stack in two: the half goes to the other side if a chest is open, or to an empty pack slot. */
    fun splitStack(from: Int, i: Int) {
        val c = openBox(); val a = (if (from == 0) inv else c) ?: return
        val n = a.counts[i] / 2; if (n <= 0) return
        val b = if (from == 1) inv else c ?: inv
        val j = (if (b === inv) (8 until b.size) + (0 until 8) else (0 until b.size).toList()).firstOrNull { b.counts[it] <= 0 } ?: run { say("No empty space for the other half."); return }
        b.ids[j] = a.ids[i]; b.counts[j] = n; b.meta[j] = a.meta[i]; b.wear[j] = a.wear[i]; a.counts[i] -= n
        storesAt = 0L; sound(Sfx.PICKUP)
    }

    /** Takes everything from the open chest that fits. */
    fun chestTakeAll() { val c = openBox() ?: return; for (i in 0 until c.size) if (c.counts[i] > 0) chestMove(true, i) }

    /** Puts everything from the pack (not the hotbar) into the open chest. */
    fun chestStoreAll() { if (openBox() == null) return; if (openChest == ARMORY_KEY) { val n = army.storeSpare(); say(if (n > 0) "$n pieces go up on the racks." else "You have no spare weapons or armor."); sound(Sfx.CHEST); return }; for (i in 8 until inv.size) if (inv.counts[i] > 0) chestMove(false, i) }

    // ================================================================= crafting
    fun stationsNear(): Set<Int> {
        val out = HashSet<Int>(); out.add(Recipes.HAND)
        val px = floor(player.x).toInt(); val py = floor(player.y).toInt(); val pz = floor(player.z).toInt()
        for (dy in -2..3) for (dz in -4..4) for (dx in -4..4) when (world.get(px + dx, py + dy, pz + dz)) {
            B.BENCH -> out.add(Recipes.BENCH); B.FURNACE -> { out.add(Recipes.FURNACE); out.add(Recipes.FIRE) }; B.CAMPFIRE -> out.add(Recipes.FIRE); B.ALTAR_USED, B.ALTAR -> out.add(Recipes.ALTAR)
            B.SMELTER -> { out.add(Recipes.SMELTER); out.add(Recipes.FURNACE); out.add(Recipes.FIRE) }; B.AETHER_FORGE -> { out.add(Recipes.FORGE); out.add(Recipes.SMELTER); out.add(Recipes.FURNACE) }; B.TANNING_RACK -> out.add(Recipes.TANNING); B.DRYING_RACK -> out.add(Recipes.DRYING); B.LOOM -> out.add(Recipes.LOOM)
        }
        // in camp, every station you've built counts, wherever it stands
        if (atCamp()) for ((k, id) in marks) {
            val (x, _, z) = unpack(k)
            if (dist2(x + 0.5f, z + 0.5f, homeX + 0.5f, homeZ + 0.5f) > max(48f, townRadius()).let { it * it }) continue
            when (id) { B.BENCH -> out.add(Recipes.BENCH); B.FURNACE -> { out.add(Recipes.FURNACE); out.add(Recipes.FIRE) }; B.CAMPFIRE -> out.add(Recipes.FIRE)
                B.SMELTER -> { out.add(Recipes.SMELTER); out.add(Recipes.FURNACE) }; B.AETHER_FORGE -> out.add(Recipes.FORGE); B.TANNING_RACK -> out.add(Recipes.TANNING); B.DRYING_RACK -> out.add(Recipes.DRYING); B.LOOM -> out.add(Recipes.LOOM) }
        }
        // and so does everything in the workshops your people put up, whether or not you were there to see it
        if (atCamp()) { val lvl = Settlement.level(this); for (b in buildings) if (b.done) out.addAll(townStations(b.plan, lvl)) }
        return out
    }
    /** What you can make at a building of this kind, in a town of this size. */
    fun townStations(p: Plan, lvl: Int): List<Int> = when (p) {
        Plan.WORKSHOP -> if (lvl >= 2) listOf(Recipes.BENCH, Recipes.FURNACE, Recipes.FIRE, Recipes.SMELTER, Recipes.TANNING, Recipes.DRYING, Recipes.LOOM) else listOf(Recipes.BENCH, Recipes.FURNACE, Recipes.FIRE)
        Plan.FORGEHALL -> listOf(Recipes.FORGE, Recipes.SMELTER, Recipes.FURNACE, Recipes.FIRE); Plan.HOMESTEAD -> listOf(Recipes.BENCH, Recipes.FURNACE, Recipes.FIRE); Plan.SHRINE -> listOf(Recipes.ALTAR); Plan.TAVERN -> listOf(Recipes.FIRE)
        Plan.REACTOR -> listOf(Recipes.BENCH); Plan.FACTORY -> listOf(Recipes.BENCH, Recipes.FURNACE, Recipes.SMELTER, Recipes.LOOM, Recipes.FORGE); Plan.ALCHEMY -> listOf(Recipes.FIRE, Recipes.ALTAR)
        else -> emptyList()
    }
    /** The nearest place on this world where you can make a thing: one you set down yourself, or a building in any town of yours. */
    fun nearestStation(station: Int, block: Int): Pair<String, FloatArray>? {
        var best: Pair<String, FloatArray>? = null; var bd = 1e12f
        fun see(name: String, x: Float, z: Float) { val d = dist2(x, z, player.x, player.z); if (d < bd) { bd = d; best = name to floatArrayOf(x, z, sqrt(d)) } }
        for ((k, id) in marks) if (id == block) { val (x, _, z) = unpack(k); see("your " + Recipes.stationNames[station], x + 0.5f, z + 0.5f) }
        if (hasHome) { val l = Settlement.level(this); for (b in buildings) if (b.done && station in townStations(b.plan, l)) see("the ${b.plan.title} in ${townName()}", b.cx, b.cz) }
        for (t in towns.others) for (b in t.buildings) if (b.done && station in townStations(b.plan, t.level)) see("the ${b.plan.title} in ${t.name}", b.cx, b.cz)
        return best
    }

    fun canCraft(r: Recipe, stations: Set<Int>) = r.station in stations && r.inputs.all { craftHave(it.first) >= it.second }

    fun craft(r: Recipe) {
        val st = stationsNear()
        if (!canCraft(r, st)) return
        for ((id, n) in r.inputs) takeForCraft(id, n)
        storesAt = 0L
        val beforeSlots = IntArray(inv.size) { if (inv.ids[it] == r.out) inv.counts[it] else 0 }
        if (Gear.isGear(r.out)) give(r.out, 1, false, Gear.rollCrafted(rnd, r.out, skillLv(Skill.SURVIVAL))) else give(r.out, r.count + (if (hero.calling == Calling.HEARTHWRIGHT && rnd.nextFloat() < 0.3f) 1 else 0))
        // what you make goes into your hand, ready to use
        val slot = (0 until inv.size).firstOrNull { inv.ids[it] == r.out && inv.counts[it] > beforeSlots[it] }
        if (slot != null && (I.isPlaceable(r.out) || r.out == I.BOAT || r.out == I.HOE || r.out == I.ROD)) selected = slot
        bump("craft_${r.out}", r.count); needs.finished("make|${r.out}")
        if (r.station == Recipes.FIRE) { bump("cook"); train(Skill.SURVIVAL, 2) }
        gainXp(if (r.station == Recipes.HAND) 0 else 1)
    }

    // ================================================================= quests & fishing
    fun currentQuest(): QuestDef? = Quests.main.getOrNull(questIndex)

    private fun checkQuests() {
        val q = currentQuest()
        if (q != null && q.progress(this) >= q.target) {
            for ((id, n) in q.reward) give(id, n)
            gainXp(q.xp)
            say("Quest complete: ${q.title}.")
            sound(Sfx.QUEST)
            questIndex++
            currentQuest()?.let { say("New quest: ${it.title}. ${it.goal}.") } ?: say(Quests.FINALE)
            saveRequested = true
        }
        if (taskDay != day) {
            taskDay = day
            tasks.clear(); tasks.addAll(Quests.dailyTasks(this, rnd))
            dailyWork()
            if (day > 1 || questIndex > 2) say("New Hearth tasks for day $day. See the Journal.")
        }
        for (t in tasks) if (!t.done && stat(t.key) - t.start >= t.target) {
            t.done = true; tasksDone++
            give(t.rewardId, t.rewardN); gainXp(t.xp)
            say("Task done: ${t.title}.")
        }
    }

    private fun landFish() {
        val r = rnd.nextFloat()
        when {
            r < 0.72f -> { give(I.RAW_FISH, 1); bump("fish"); train(Skill.SURVIVAL, 3); say("A fish! Silver and thrashing.") }
            r < 0.82f -> { give(listOf(I.FIBER, I.BONE, I.STICK).random(rnd), 1); say("You reel in something that is not a fish.") }
            r < 0.9f -> { give(listOf(I.GLIMMER, I.AETHER, I.FLINT).random(rnd), 1); say("Something glints on the hook!") }
            else -> say("It got away.")
        }
        wearTool(1)
        for (i in 0 until 10) particles.add(Particle(fishX, fishY + 0.9f, fishZ, rnd.nextFloat() * 2 - 1, rnd.nextFloat() * 3, rnd.nextFloat() * 2 - 1, 0.6f, 0xFFB8D8FF.toInt(), 0.06f))
    }

    // ================================================================= home and people
    fun setHome(x: Int, y: Int, z: Int) {
        val moved = hasHome; val main = moved && towns.isMain(null)
        hasHome = true; homeX = x; homeY = y; homeZ = z; towns.hearthMoved(main)
        spawnX = x + 1.5f; spawnY = y.toFloat(); spawnZ = z + 0.5f
        bump("hearth")
        say(if (moved) "Your home moves to the new Hearth. Your people will follow." else "You kindle a Hearth. This is home now: you wake here, and nothing unraveled will come within thirty paces.")
        for (n in npcs) n.hutBuilt = false
        needs.stale(); townMoved()
    }

    // ---- waystones: build them anywhere, then step from one to any other (or home) in an instant
    fun waystoneName(x: Int, z: Int): String {
        val b = world.gen.biome(x, z)
        val bn = com.spyderrex.sigilwild.engine.Biome.nameOf(b)
        val d = if (hasHome) sqrt(dist2(x.toFloat(), z.toFloat(), homeX.toFloat(), homeZ.toFloat())).toInt() else -1
        return "Waystone in the $bn" + (if (d >= 0) " (${d}m ${dirName((x - homeX).toFloat(), (z - homeZ).toFloat())} of home)" else "")
    }
    private fun waystoneDialog(x: Int, y: Int, z: Int) {
        tip("waystone", "Waystones link up: step from any waystone to any other, or to your Hearth. Build more as you explore.")
        val others = marks.entries.filter { it.value == B.WAYSTONE }.map { unpack(it.key) }.filter { (ox, oy, oz) -> !(ox == x && oy == y && oz == z) }
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        if (hasHome) opts += (if (towns.others.isEmpty()) "Your Hearth" else "${townName()}, by the Hearth") to { g -> g.dialog = null; g.travelTo(g.homeX + 1.5f, g.homeY.toFloat(), g.homeZ + 0.5f, "your Hearth") }
        for (t in towns.others) opts += "${t.name}, by the Hearth" to { g -> g.dialog = null; g.travelTo(t.x + 1.5f, t.y.toFloat(), t.z + 0.5f, t.name) }
        for ((ox, oy, oz) in others.sortedBy { (a, _, b) -> dist2(a.toFloat(), b.toFloat(), x.toFloat(), z.toFloat()) }.take(8)) {
            val nm = waystoneName(ox, oz)
            opts += nm to { g -> g.dialog = null; g.travelTo(ox + 1.5f, oy.toFloat(), oz + 0.5f, nm) }
        }
        opts += "Stay" to { g -> g.dialog = null }
        dialog = Dialog("Waystone", if (others.isEmpty() && !hasHome) "The stone hums, waiting for a partner. Build another waystone somewhere else, or kindle a Hearth, and you can step between them." else "The stone hums. Where do you want to go?", opts, 0xFF5AE0F0)
    }
    /** In or out of the Deep: you, your pets and your party. */
    fun travelDeep(x: Float, y: Float, z: Float) {
        riding = null; mount?.let { it.sitting = true }; mount = null; delve.climbing = false; climb.stop(true); cancelAct(); planMode = null
        player.x = x; player.y = y; player.z = z; player.vx = 0f; player.vy = 0f; player.vz = 0f; player.fallSpeed = 0f
        for (m in mobs) if (m.tame && !m.herd && !m.sitting || m.npc?.following == true) { m.x = x - 0.8f; m.z = z + 0.6f; m.y = y; m.perch = 0; m.settle() }
        started = false; graceT = max(graceT, 3f); openChest = Long.MIN_VALUE
        burst.cinema = 0f
    }
    fun travelTo(x: Float, y: Float, z: Float, name: String) {
        riding = null; delve.climbing = false; climb.stop(true); cancelAct()
        player.x = x; player.z = z; player.y = y; player.vx = 0f; player.vy = 0f; player.vz = 0f
        var guard = 0; while (!player.free(world, player.x, player.y, player.z) && guard++ < 20) player.y += 1f
        for (m in mobs) if (m.tame && !m.herd && !m.sitting) { val s = Sense.dry(world, m, x - 1f, player.y, z); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.perch = 0; m.settle() }
        for (i in 0 until 30) particles.add(Particle(player.x, player.y + 1f, player.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 1f, 0xFF5AE0F0.toInt(), 0.1f, 1f, true))
        if (!world.ready(floor(x).toInt(), floor(z).toInt())) started = false
        graceT = max(graceT, 3f)
        sound(Sfx.CAST); bump("travel")
        say("The world folds, and you step out at $name.")
    }

    /** Where in your stores a thing belongs: with more of the same, then among its own kind, then wherever there's room. */
    private fun shelfFor(stores: List<Inventory>, id: Int, n: Int, meta: Int): Inventory? {
        // weapons and armor to the racks, if there are any, and nothing else ever
        val racks = if (army.built()) army.racks else null; if (racks != null && Gear.isGear(id) && stores.any { it === racks } && racks.canFit(id, n, meta)) return racks
        val fit = stores.filter { it !== racks && it.canFit(id, n, meta) }
        fit.filter { it.count(id) > 0 }.maxByOrNull { it.count(id) }?.let { return it }
        val kind = I.shelf(id)
        fun alike(c: Inventory): Float { var same = 0; var all = 0; for (i in 0 until c.size) if (c.counts[i] > 0) { all++; if (I.shelf(c.ids[i]) == kind) same++ }; return if (all == 0) 0f else same.toFloat() / all }
        return fit.filter { it !== voyage.hold }.maxByOrNull { alike(it) }?.takeIf { alike(it) >= 0.34f } ?: fit.firstOrNull { it !== voyage.hold } ?: fit.firstOrNull()
    }
    /** What to call one of your stores. */
    fun storeName(c: Inventory): String {
        if (hasHome && c === stockpile) return "the stockpile"
        if (c === voyage.hold) return "the ship's hold"
        if (c === chests[ARMORY_KEY]) return "the Armory"
        towns.others.firstOrNull { it.stock === c }?.let { return "${it.name}'s stockpile" }
        val k = chests.entries.firstOrNull { it.value === c }?.key ?: return "a chest"; val (x, _, z) = unpack(k); val d = sqrt(dist2(x + 0.5f, z + 0.5f, player.x, player.z)).toInt()
        return if (d < 3) "the chest beside you" else "the chest ${d}m ${dirName(x - player.x, z - player.z)}"
    }
    private fun stash(i: Int): Pair<Int, Inventory?> {
        val id = inv.ids[i]; val n = inv.counts[i]; if (id == 0 || n <= 0) return 0 to null
        val c = shelfFor(localStores(), id, n, inv.meta[i]) ?: return 0 to null
        val left = c.add(id, n, inv.meta[i], inv.wear[i]); if (left == 0) inv.clearSlot(i) else inv.counts[i] = left
        return n - left to c
    }
    /** Put everything in your pack (not your hotbar) into camp storage, like beside like. */
    fun stashInCamp() {
        if (localStores().isEmpty()) { say("No chests or stockpile nearby. Stand in your camp or beside a chest."); return }
        var moved = 0; var kept = 0; var gear = 0; val racked = army.storeSpare(); moved += racked
        for (i in 8 until inv.size) {
            val id = inv.ids[i]; if (id == 0 || inv.counts[i] <= 0) continue
            if (needs.keep(id)) { kept++; continue }     // it's meant to come with you
            val k = stash(i).first; moved += k; if (k == 0 && Gear.isGear(id)) gear++
        }
        storesAt = 0L; needs.stale()
        sound(Sfx.PICKUP)
        if (gear > 0) { say("$gear weapon${if (gear > 1) "s and pieces of armor" else " or piece of armor"} wouldn't fit: each one takes a space of its own. ${if (army.built()) "Melt some down at the Armory." else "An Armory (in Build) has racks for 150."}"); tip("armory", "Weapons and armor don't stack, so they fill up chests fast. Build an Armory: Stash all sends your spare gear there, your soldiers wear the best of it, and the rest can be melted down.") }
        say(if (moved > 0) "You stash $moved things in camp storage. They still count for crafting and building here." + (if (kept > 0) " What you're gathering for ${needs.now.firstOrNull { it.carry }?.short ?: "a job"} stays with you." else "") + (if (racked > 0) " $racked of them went up on the Armory's racks." else "") else if (gear > 0) "Your chests are full." else "Nothing to stash, or camp storage is full.")
    }
    /** Just these, wherever in the pack they are. */
    fun stashThese(slots: List<Int>) {
        if (localStores().isEmpty()) { say("No chests or stockpile nearby. Stand in your camp or beside a chest."); return }
        var moved = 0; var last: Inventory? = null; var name = ""; var full = 0
        for (i in slots) { if (i !in 0 until inv.size || inv.counts[i] <= 0) continue; val nm = I.name(inv.ids[i]); val (k, c) = stash(i); if (k > 0) { moved += k; last = c; name = nm } else full++ }
        storesAt = 0L; needs.stale(); sound(Sfx.PICKUP)
        val c = last
        say(if (moved == 0 || c == null) "There's no room for that in camp. Another chest would help." else if (slots.size == 1) "$moved $name: put in ${storeName(c)}." else "You put away $moved things." + (if (full > 0) " There wasn't room for the rest." else ""))
    }
    /** Takes something out of whichever of your stores holds it, without having to walk over and look. */
    fun fetch(id: Int, n0: Int) {
        var n = n0; var from: Inventory? = null
        for (c in campStores()) { for (i in 0 until c.size) { if (n <= 0) break; if (c.ids[i] != id || c.counts[i] <= 0) continue
            val k = min(n, c.counts[i]); val left = inv.add(id, k, c.meta[i], c.wear[i]); if (k - left > 0) { c.takeFrom(i, k - left); n -= k - left; from = c }; if (left > 0) { storesAt = 0L; say(if (n < n0) "You take ${n0 - n} ${I.name(id)}. Your pack is full." else "Your pack is full."); return } } }
        storesAt = 0L; needs.stale(); sound(Sfx.PICKUP)
        val c = from; say(if (c == null) "None of that is within reach." else "You take ${n0 - n} ${I.name(id)} from ${storeName(c)}.")
    }

    /** Small living touches: fireflies on warm nights, falling leaves in autumn, petals in the Blossom Vale, embers in the Ashlands. */
    private fun ambientLife(dt: Float) {
        if (worlds.away) return
        if (underground || particles.size > 700) return
        val bio = landHere()
        val night = daylight < 0.35f
        fun spawnNear(n: Float, make: (Float, Float, Float) -> Particle) {
            if (rnd.nextFloat() > dt * n) return
            val a = rnd.nextFloat() * 6.283f; val r = 3f + rnd.nextFloat() * 12f
            val x = player.x + cos(a) * r; val z = player.z + sin(a) * r
            val y = world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f
            if (abs(y - player.y) < 10f) particles.add(make(x, y, z))
        }
        if (night && season != 3 && (bio == Biome.PLAINS || bio == Biome.FOREST || bio == Biome.MARSH || bio == Biome.BLOSSOM || bio == Biome.WEIRDWOOD) && localWeather() == Weather.CLEAR)
            spawnNear(6f) { x, y, z -> Particle(x, y + 0.4f + rnd.nextFloat() * 1.6f, z, rnd.nextFloat() * 0.6f - 0.3f, rnd.nextFloat() * 0.3f, rnd.nextFloat() * 0.6f - 0.3f, 3f + rnd.nextFloat() * 3f, if (rnd.nextBoolean()) 0xFFD8F070.toInt() else 0xFFB8F0A0.toInt(), 0.05f, -0.02f, true) }
        if (season == 2 && (bio == Biome.FOREST || bio == Biome.PLAINS || bio == Biome.WEIRDWOOD))
            spawnNear(4f) { x, y, z -> Particle(x, y + 5f + rnd.nextFloat() * 3f, z, rnd.nextFloat() - 0.5f, -0.4f, rnd.nextFloat() - 0.5f, 6f, intArrayOf(0xFFC8702A.toInt(), 0xFFD8A030.toInt(), 0xFFA03A2A.toInt())[rnd.nextInt(3)], 0.07f, 0.15f, false) }
        if (bio == Biome.BLOSSOM)
            spawnNear(5f) { x, y, z -> Particle(x, y + 4f + rnd.nextFloat() * 3f, z, rnd.nextFloat() - 0.5f, -0.3f, rnd.nextFloat() - 0.5f, 6f, 0xFFF0B8D0.toInt(), 0.06f, 0.1f, false) }
        if (bio == Biome.ASHLANDS)
            spawnNear(5f) { x, y, z -> Particle(x, y + 0.2f, z, rnd.nextFloat() * 0.4f - 0.2f, 0.8f + rnd.nextFloat(), rnd.nextFloat() * 0.4f - 0.2f, 2.5f, 0xFFFF8A30.toInt(), 0.05f, -0.1f, true) }
    }

    /** A Hearth token: with more than one town, it asks which fire you mean. */
    private fun tokenHome() {
        if (!hasHome) { say("You have no Hearth to return to. Build a Hearthstone."); return }
        fun spend(g: Game): Boolean { val s = (0 until g.inv.size).firstOrNull { g.inv.ids[it] == I.HEARTH_TOKEN && g.inv.counts[it] > 0 } ?: return false; g.inv.takeFrom(s); return true }
        if (towns.others.isEmpty()) { spend(this); goHome(); return }
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        towns.main()?.let { m -> opts += "★ ${m.name}, your main town" to { g: Game -> g.dialog = null; if (spend(g)) g.goHome() } }
        for ((nm, _, t) in towns.list()) { if (towns.isMain(t)) continue; val x = (t?.x ?: homeX); val z = t?.z ?: homeZ; opts += "$nm  ·  ${sqrt(dist2(x + 0.5f, z + 0.5f, player.x, player.z)).toInt()}m" to { g: Game -> g.dialog = null; if (spend(g)) g.goTo(Towns.Seat(nm, x, t?.y ?: g.homeY, z, t), true) } }
        opts += "Not now" to { g: Game -> g.dialog = null }
        dialog = Dialog("Hearth token", "The ember in the token stirs. It knows more than one fire now.\n\nWhich one?", opts, 0xFFFF9A40)
    }

    /** Home is your main town, even when another of yours is nearer. */
    fun goHome() { goTo(towns.main() ?: run { say("You have no Hearth to return to. Build a Hearthstone."); return }, true) }
    fun goTo(s: Towns.Seat, note: Boolean = false) {
        riding = null; mount?.let { it.sitting = true }; mount = null; delve.climbing = false; climb.stop(true); cancelAct()
        ground(); if (deep.active) deep.leave(true)
        player.x = s.x + 1.5f; player.z = s.z + 0.5f; player.y = s.y + 1f; player.vx = 0f; player.vy = 0f; player.vz = 0f
        s.town?.let { if (!raiding && it in towns.others) towns.enter(it) }
        for (m in mobs) if (m.npc?.let { it.following && !it.wait } == true || m.tame && !m.herd && !m.sitting) { m.x = player.x - 0.8f; m.z = player.z + 0.8f; m.y = player.y; m.perch = 0; m.settle() }
        var guard = 0; while (!player.free(world, player.x, player.y, player.z) && guard++ < 20) player.y += 1f
        if (!world.ready(floor(player.x).toInt(), floor(player.z).toInt())) started = false      // wait for the land
        for (i in 0 until 30) particles.add(Particle(player.x, player.y + 1f, player.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 1f, 0xFFFF9A40.toInt(), 0.1f, 1f, true))
        graceT = max(graceT, 3f)
        if (note) say(if (towns.others.isEmpty()) "An ember flares, and you are home." else if (towns.isMain(null)) "An ember flares, and you are home, in ${townName()}." else "An ember flares, and you are in ${townName()}.")
        sound(Sfx.CAST)
    }

    private fun hearthDialog(x: Int, y: Int, z: Int) {
        if (!hasHome || x != homeX || y != homeY || z != homeZ) {
            towns.hearthPlaced(x, y, z)
            return
        }
        val more = pop() - 10
        val folk = if (npcs.isEmpty()) "No one lives here yet but you. Others are camped out in the wild. Ask here where they've been seen, find their fire, and bring them home."
            else "Living here: " + npcs.filter { it.home == 0L }.take(10).joinToString(", ") { "${it.name} (${it.trade.title})" } + (if (more > 0) ", and $more more." else ".")
        val stock = (0 until stockpile.size).count { stockpile.counts[it] > 0 }
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        opts += "Open the stockpile ($stock)" to { g -> g.dialog = null; g.openChest = HOME_KEY; g.sound(Sfx.CHEST) }
        opts += "Rest here: wake at the Hearth" to { g -> g.spawnX = x + 1.5f; g.spawnY = y.toFloat(); g.spawnZ = z + 0.5f; g.say("You will wake by the Hearth."); g.dialog = null }
        if (townlife.evening || party.isNotEmpty()) opts += (if (townlife.evening) "Sit down by the fire" else "Sit down for a while") to { g -> g.townlife.sit() }
        if (npcs.any { it.following }) opts += "Send your party home" to { g -> for (n in g.party) g.towns.sendBack(n); g.say("Your party heads home."); g.dialog = null }
        if (!towns.stranger) opts += "What should everybody work on?" to { g -> g.folk.plans() }
        if (npcs.isNotEmpty()) opts += (if (this.folk.on) "Ask your people to stop building on their own" else "Let your people build on their own again") to { g -> g.folk.on = !g.folk.on; g.say(if (g.folk.on) "\"Leave it to us,\" they say." else "They put down their hammers. You'll do the planning."); g.dialog = null }
        if (!worlds.away) opts += "Has anyone seen people out there?" to { g -> g.camps.ask() }
        if (world.gen.grottos.on) opts += "Has anyone found a cave?" to { g -> g.caves.ask() }
        else if (colonies.open) colonies.at(worlds.id)?.let { c -> opts.add(min(2, opts.size), "Send for people from home" to { g -> g.colonies.more(c) }); opts.add(min(3, opts.size), "Ask home for supplies" to { g -> g.ships.orderFor(c.world) }) }
        opts += "How do I found another town?" to { g -> g.dialog = Dialog("Another town", "Craft another Hearthstone (cobblestone, logs and fiber) and carry it well away from here: ${g.towns.apart(g.townRadius()).toInt()} paces or more. Set it down where you'd like a town to be.\n\nYou can send settlers and a wagon of supplies from ${g.townName()}. The new town gets its own people, stockpile and streets, built in the style of the land it stands on, and this one carries on without you.\n\nThere are free towns out in the world, too. Help one, and it may ask to join you.\n\n(All your towns are in the Journal, under Cities.)", listOf("Good to know" to { gg: Game -> gg.dialog = null }), 0xFFFF9A40) }
        if (towns.others.isEmpty()) opts += "Pack up the Hearth (to move your home)" to { g -> g.dialog = Dialog("Pack up the Hearth?", "The fire will go out and you'll carry the Hearthstone. Your buildings, chests and stockpile stay. Your people wait for you to place it again.", listOf(
            "Yes, pack it up" to { gg: Game -> gg.dialog = null; if (gg.inv.free() == 0 && gg.inv.count(B.HEARTH) == 0) gg.say("Make room in your pack first.") else { gg.world.set(x, y, z, B.AIR); gg.lights.remove(pack(x, y, z)); gg.marks.remove(pack(x, y, z)); gg.hasHome = false; gg.give(B.HEARTH, 1); gg.say("Your Hearth goes cold. Place it where you want your home to be.") } },
            "No, stay here" to { gg: Game -> gg.dialog = null })) }
        trials.hearthOption()?.let { opts.add(min(2, opts.size), it) }
        falls.hearthOption()?.let { opts.add(min(1, opts.size), it) }
        opts += "Warm yourself and leave" to { g -> g.warmth = 100f; g.dialog = null }
        dialog = Dialog(if (buildings.isEmpty()) "Your Hearth" else "The Hearth of ${townName()}", "The fire is warm and the stones hold the heat. $folk\n\nEach dawn, those who live here leave their work in the stockpile.", opts, 0xFFFF9A40)
    }

    fun talkTo(m: Mob) { talk(m) }
    fun talk(m: Mob) {
        if (m.fin != null) { sea.speak(m); return }
        val n = m.npc ?: return
        if (m.little != null) { m.yaw = atan2(player.z - m.z, player.x - m.x); sound(Sfx.TALK, m.x, m.z, 1.4f); kin.talk(m); return }
        love.kid(n)?.let { m.yaw = atan2(player.z - m.z, player.x - m.x); sound(Sfx.TALK, m.x, m.z); love.kidTalk(m, it); return }
        if (camps.going(m)) { sound(Sfx.TALK, m.x, m.z); say("\"We'll see you there!\""); return }
        if (m.quarry == Envoys.TAG) { m.yaw = atan2(player.z - m.z, player.x - m.x); sound(Sfx.TALK, m.x, m.z); envoys.talk(m, n); return }
        if (m.quarry == Caves.TAG) { m.yaw = atan2(player.z - m.z, player.x - m.x); sound(Sfx.TALK, m.x, m.z, if (n.cave == Caves.SLOW) 0.6f else if (n.cave > 0) 1.35f else 1f); caves.talk(m, n); return }
        if (camps.child(n)) { m.yaw = atan2(player.z - m.z, player.x - m.x); sound(Sfx.TALK, m.x, m.z, 1.4f); camps.childTalk(n); return }
        n.talks++; tutor.talkedTo(m)
        sound(Sfx.TALK, m.x, m.z)
        m.yaw = atan2(player.z - m.z, player.x - m.x)
        when (m.type) {
            MobType.SURVIVOR -> if (n.town == Frontier.TOWN) frontier.talk(m, n) else if (n.town != 0L) (if (realms.of(n.town) != null) realms.talk(m, n) else if (works.at(n.town) != null) works.talk(n) else towns.freeTalk(m, n)) else if (m.side == 1 || m.side == 3) say("\"${listOf("Right behind you.", "Where do you want us?", "I've got a good feeling about this. I always have a good feeling. It's a problem.", "After you.")[n.talks % 4]}\"") else if (camps.of(n) != null) camps.talk(m, n) else if (n.recruited) homeDialog(m, n) else if (n.race != null) peoples.talk(m, n) else survivorDialog(m, n)
            MobType.PEDDLER -> peddlerDialog(m, n)
            MobType.RAVEN -> events.letter(m)
            MobType.PILGRIM -> {
                val line = Npcs.pilgrimLines[(n.look + n.talks) % Npcs.pilgrimLines.size]
                dialog = Dialog("${n.name}, a Gray Pilgrim", "The pilgrim does not stop walking for long.\n\n\"$line\"", listOf(
                    "Ask the way" to { g ->
                        val c = Caches.near(g.world.gen, g.player.x, g.player.z, 3) { !g.opened.contains(pack(it.x, it.y, it.z)) }
                        if (c != null) { g.cachesKnown.add(c.key); g.dialog = Dialog(n.name, "The pilgrim points with a long gray finger.\n\n\"${c.name}. ${sqrt(g.dist2(g.player.x, g.player.z, c.x.toFloat(), c.z.toFloat())).toInt()} paces, ${g.dirName(c.x - g.player.x, c.z - g.player.z)}. Take what was left there. The dead do not need it.\"\n\nIt is marked on your map.", listOf("Thank you" to { gg: Game -> gg.dialog = null })) }
                        else g.dialog = null
                    },
                    "Walk on" to { g -> g.dialog = null }), 0xFFB8B8C8)
            }
            MobType.LAMPLIGHTER -> {
                dialog = Dialog("The Lamplighter", "A tall pale shape holds a lantern that burns with no wick.\n\n\"${Npcs.lampLines[n.talks % Npcs.lampLines.size]}\"", listOf(
                    "Sit by the light" to { g ->
                        g.hp = g.maxHp.toFloat(); g.mana = g.maxMana.toFloat(); g.warmth = 100f; g.hunger = max(g.hunger, 60f); g.thirst = max(g.thirst, 60f)
                        g.blessT = 240f; g.lampNight = g.day
                        g.say("Warmth fills you. The lamplight goes with you for a while.")
                        g.dialog = null
                        m.dead = true; m.deathT = 0.5f
                        for (i in 0 until 30) g.particles.add(Particle(m.x, m.y + 1f, m.z, g.rnd.nextFloat() * 2 - 1, g.rnd.nextFloat() * 2, g.rnd.nextFloat() * 2 - 1, 1.6f, 0xFFFFE8A0.toInt(), 0.1f, -0.6f, true))
                    },
                    "Let it go" to { g -> g.dialog = null }), 0xFFFFE8A0)
            }
            else -> {}
        }
    }

    private fun survivorDialog(m: Mob, n: Npc) {
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        val wantText = if (n.wantN > 0) " First, though: I need ${n.wantN} ${I.name(n.wantId)}. I haven't had any in days." else ""
        opts += "Come and live at my Hearth" to { g ->
            when {
                !g.hasHome -> g.dialog = Dialog(n.name, "\"Home? You don't have one. Kindle a Hearthstone somewhere good, and ask me again. I'll wait around here.\"\n\n(Craft a Hearthstone from cobblestone, logs and fiber, and place it.)", listOf("I will" to { gg: Game -> gg.dialog = null }))
                n.wantN > 0 && g.inv.count(n.wantId) < n.wantN -> g.dialog = Dialog(n.name, "\"I'd like that.$wantText\"\n\nYou have ${g.inv.count(n.wantId)}.", listOf("I'll find some" to { gg: Game -> gg.dialog = null; gg.needs.asked(n, m) }))
                else -> {
                    if (n.wantN > 0) g.inv.remove(n.wantId, n.wantN)
                    g.needs.answered(n.name)
                    n.recruited = true; g.npcs.add(n); g.bump("recruit")
                    m.dead = true; m.deathT = 0.79f
                    g.dialog = Dialog(n.name, "\"Then I'm with you. I'll find my way to your Hearth and put up a roof of my own.\"\n\n${n.name} the ${n.trade.title} will live at your home. ${n.trade.desc}", listOf("Welcome" to { gg: Game -> gg.dialog = null }), 0xFF7AD86A)
                    g.sound(Sfx.QUEST)
                }
            }
        }
        opts += "Tell me about yourself" to { g -> g.dialog = Dialog(n.name, "\"${n.backstory}\"\n\n\"These days I'm a ${n.trade.title.lowercase()}. ${n.trade.desc}\"", listOf("Back" to { gg: Game -> gg.survivorDialog(m, n) })) }
        opts += "Farewell" to { g -> g.dialog = null }
        dialog = Dialog("${n.name}, a survivor", "A wary face, tired eyes, and a hand never far from a knife.\n\n\"Another one who woke by a cold hearth? Then we're kin, of a sort.\"$wantText", opts, 0xFF7AD86A)
    }

    private fun homeDialog(m: Mob, n: Npc) {
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        if (!n.following && friends() >= partyMax()) opts += "(Your party is full: ${party.joinToString(" and ") { it.name }})" to { g -> g.dialog = null }
        else if (!n.following) opts += "Come with me" to { g -> n.following = true; g.tip("party", "Your party: up to two people can travel with you (three once your home is a town), and they'll ride along in anything you do. Tap their names, under your health, to talk to them or ask them to wait. Each trade helps in its own way: Wardens and Masons soften blows, Hunters shoot, Mystics heal, Cooks feed you, Smiths sharpen your strikes, Foragers find extra."); g.say("${n.name} picks up a weapon and falls in beside you."); g.dialog = null }
        else opts.addAll(riders.orders(n))
        opts.addAll(love.options(m, n))
        wits.fromNeighbor(n)?.let { opts += it }
        val served = n.lastServiceDay == day
        when (n.trade) {
            Trade.SMITH -> opts += (if (served) "(Repairs done for today)" else "Repair my gear") to { g -> if (!served) { n.lastServiceDay = g.day; for (k in 0 until Slot.COUNT) g.equipWear[k] = 0; for (i in 0 until g.inv.size) if (Gear.isGear(g.inv.ids[i])) g.inv.wear[i] = 0; g.say("${n.name} hammers your gear true. Everything is repaired.") }; g.dialog = null }
            Trade.MYSTIC -> { if (arcana.known > 0 && arcana.lesson() != null) opts += "Teach me something" to { g -> g.arcana.teach(n.first) }; opts += (if (served) "(Blessed today)" else "Bless me") to { g -> if (!served) { n.lastServiceDay = g.day; g.blessT = 180f; g.mana = g.maxMana.toFloat(); g.say("${n.name} draws a sigil on your brow. You feel the Loom's warmth.") }; g.dialog = null } }
            Trade.COOK -> opts += (if (served) "(Fed today)" else "Anything hot?") to { g -> if (!served) { n.lastServiceDay = g.day; g.give(I.STEW, 2) }; g.dialog = null }
            else -> {}
        }
        opts += "Farewell" to { g -> g.dialog = null }
        val mood = if (n.following) (if (n.wait) "\"Still here. Nothing to report. A beetle.\"" else if (space.active) "\"I keep looking for the ground. It's a hard habit to break.\"" else if (n.abroad) "\"I'd like to see somebody at home believe this.\"" else "\"Lead on. I've got your back.\"") else listOf("\"It's good to have a roof.\"", "\"Quiet day. I like quiet days.\"", "\"The fire's warm. Thank you for that.\"", "\"I heard something in the night. It didn't come close. The Hearth keeps them off.\"")[n.talks % 4]
        dialog = Dialog("${n.name}, ${n.trade.title}", "$mood\n\n${n.trade.desc}\n\nOn the road: ${n.trade.road}" + (kin.line(n)?.let { "\n\n$it" } ?: "") + (if (n.homegrown) "\n\nBorn and raised in your towns." else ""), opts, 0xFF7AD86A)
    }

    private fun peddlerDialog(m: Mob, n: Npc) {
        val trades = Npcs.peddlerTrades(Random(m.id * 31 + seed), levelHere() / 2)
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        for ((give, get) in trades) {
            val ok = give.all { (id, k) -> inv.count(id) >= k }
            opts += ((if (ok) "" else "✗ ") + give.joinToString(" + ") { (id, k) -> "$k ${I.name(id)}" } + "  →  ${get.second} ${I.name(get.first)}") to { g ->
                if (give.all { (id, k) -> g.inv.count(id) >= k }) {
                    for ((id, k) in give) g.inv.remove(id, k)
                    if (Gear.isGear(get.first)) g.give(get.first, 1, false, Gear.rollCrafted(g.rnd, get.first, 10)) else g.give(get.first, get.second)
                    g.sound(Sfx.COINS); g.bump("trade")
                }
                g.peddlerDialog(m, n)
            }
        }
        if (buildings.any { it.plan == Plan.MARKET && it.done && dist2(it.cx, it.cz, m.x, m.z) < 400f }) opts.add(0, "Browse the shop" to { g -> g.dialog = null; g.openShop = true })
        opts += "That's all" to { g -> g.dialog = null }
        dialog = Dialog("${n.name}, a peddler", "A pack taller than they are, hung with pots and charms.\n\n\"Trade, friend? Fair prices, and no questions about where anything came from.\"", opts, 0xFFE8C46A)
    }

    /** Doors your people opened, and how long until they pull them shut behind them. */
    private val ajar = HashMap<Long, Float>(); private var doorT = 0f
    private fun swingDoors(dt: Float) {
        doorT -= dt; if (doorT > 0f) return
        doorT = 0.12f
        fun swing(x: Int, y: Int, z: Int, to: Int) = world.quietly { world.set(x, y, z, to); for (dy in intArrayOf(-1, 1)) { val o = world.get(x, y + dy, z); if (o == B.DOOR || o == B.DOOR_OPEN) world.set(x, y + dy, z, to) }; if (dist2(x + 0.5f, z + 0.5f, player.x, player.z) < 200f) sound(if (to == B.DOOR) Sfx.DOOR_CLOSE else Sfx.DOOR, x + 0.5f, z + 0.5f, 1.1f) }
        for (m in mobs) {
            if (!m.type.person || m.dead || m.perch > 0 || m.vx * m.vx + m.vz * m.vz < 0.2f || dist2(m.x, m.z, player.x, player.z) > 24f * 24f) continue
            val sp = sqrt(m.vx * m.vx + m.vz * m.vz); val x = floor(m.x + m.vx / sp * 0.7f).toInt(); val z = floor(m.z + m.vz / sp * 0.7f).toInt(); val y = floor(m.y + 0.1f).toInt()
            for ((a, b) in listOf(x to z, floor(m.x).toInt() to floor(m.z).toInt())) { val id = world.get(a, y, b); val k = pack(a, y, b); if (id == B.DOOR) { swing(a, y, b, B.DOOR_OPEN); ajar[k] = 1.4f } else if (id == B.DOOR_OPEN && ajar.containsKey(k)) ajar[k] = 1.4f }
        }
        if (ajar.isEmpty()) return
        for (k in ajar.keys.toList()) {
            val left = ajar[k]!! - 0.12f; val (x, y, z) = unpack(k)
            if (left > 0f) { ajar[k] = left; continue }
            if (world.get(x, y, z) != B.DOOR_OPEN) { ajar.remove(k); continue }
            if (overlaps(player, x, y, z) || mobs.any { dist2(it.x, it.z, x + 0.5f, z + 0.5f) < 1.1f && abs(it.y - y) < 2f }) { ajar[k] = 0.6f; continue }
            swing(x, y, z, B.DOOR); ajar.remove(k)
        }
    }

    /** Where whoever's with you walks, round from straight behind you. */
    private val HEEL = floatArrayOf(1.35f, -0.5f, 0.5f, -1.15f, 1.0f, -0.25f, 0.25f, -0.8f, 0.8f)
    /** Your people: following you, keeping the Hearth, building, fighting. */
    private fun people(dt: Float) {
        chores.begin(dt)
        // build huts, one block at a time
        var budget = 3; var glance = 90
        world.quietly { while (buildTimer <= 0f && buildJobs.isNotEmpty() && budget > 0 && glance-- > 0) {
            val j = buildJobs.peekFirst()!!
            if (!world.ready(j[0], j[2]) || j.size > 4 && buildings.getOrNull(j[4])?.let { chores.waiting(it) } == true) break
            buildJobs.pollFirst()
            if (j.size > 4) buildings.getOrNull(j[4])?.let { b -> b.remaining--; if (b.done) { stir++; say("${b.plan.title} is finished."); sound(Sfx.QUEST, b.cx, b.cz); travel.built(b); bump("built_${b.plan.name}"); bump("buildings") } }
            val cur = world.get(j[0], j[1], j[2])
            if (cur == j[3]) continue      // already as it should be: no work, no time
            budget--
            val force = j.size > 4 && (j[3] != B.AIR || (cur > 0 && B.def(cur).breakable && !B.def(cur).interact && cur != B.HEARTH))
            if (cur >= 0 && (force || B.def(cur).replaceable || cur == B.AIR || cur == B.LEAVES || cur == B.VIOLET_LEAVES || (j[3] == B.AIR && !B.def(cur).interact && cur != B.HEARTH && B.def(cur).breakable))) {
                if (force && cur > 0 && B.def(cur).interact) continue
                val grew = timber.grew(j[0], j[1], j[2], cur); val wood = grew && timber.timber(j[0], j[1], j[2], cur)
                world.set(j[0], j[1], j[2], j[3]); if (grew) timber.cut(j[0], j[1], j[2], j[0] + 0.5f - rnd.nextInt(-1, 2), j[2] + 0.2f, true, wood); buildTimer = if (j[3] == B.AIR) 0f else chores.pace(0.09f / (1f + npcs.size * 0.25f)) * (if (hero.calling == Calling.HEARTHWRIGHT) 0.5f else 1f)
                if (B.light[j[3]] > 0) lights.add(pack(j[0], j[1], j[2]))
                if (j[3] != B.AIR && rnd.nextFloat() < 0.3f) sound(if (rnd.nextFloat() < 0.6f) Sfx.HAMMER else Foley.placed(j[3]), j[0].toFloat(), j[2].toFloat())
            }
        } }
        if (buildTimer > 0f) buildTimer -= dt
        swingDoors(dt)
        peopleTimer -= dt
        val tick = peopleTimer <= 0f
        if (tick) peopleTimer = 0.5f
        val wide = max(70f, townRadius() + 10f); val nearHome = hasHome && dist2(player.x, player.z, homeX.toFloat(), homeZ.toFloat()) < wide * wide
        // in a big city only some of them are out and about near you; the rest are indoors, or streets away
        if (tick) crowd = mobs.count { !it.dead && it.type == MobType.SURVIVOR && it.npc?.let { q -> q.recruited && !q.following && !q.small && q.home == 0L } == true }
        var beside = 1; val pace = sqrt(player.vx * player.vx + player.vz * player.vz)
        for (n in npcs) {
            if (!tick && n.absent) continue
            val m = mobs.firstOrNull { it.npc === n && !it.dead }
            val rank = if (n.following && !n.wait) (if (riders.closest === n) 0 else beside++) else 0
            n.absent = m == null
            if (m != null && tick && crowd > CROWD - 3 && npcs.size > CROWD && !n.following && !love.close(n) && (m.distTo(player) > 46f || m.distTo(player) > 24f && rnd.nextFloat() < 0.01f)) { mobs.remove(m); n.absent = true; crowd--; continue }
            if (m == null) {
                if (!tick) continue
                val duty = raiding && army.of(n) != null && !n.following; val close = love.close(n)
                if (!n.following && nearHome && crowd >= CROWD + (if (duty) 6 else 0) && !close) continue
                if (!n.following && nearHome && npcs.size > CROWD) {
                    if (rnd.nextFloat() > (if (duty) 1f else if (raiding) 0f else 0.25f) && !close) continue
                    // out of a doorway somewhere near you
                    val b = buildings.filter { it.done && it.plan.w > 2 && dist2(it.cx, it.cz, player.x, player.z).let { d -> d > 14f * 14f && d < 42f * 42f } }.randomOrNull(rnd) ?: continue
                    val a = rnd.nextFloat() * 6.283f; val x = b.cx + cos(a) * (b.plan.w / 2f + 2f); val z = b.cz + sin(a) * (b.plan.d / 2f + 2f)
                    if (!world.ready(floor(x).toInt(), floor(z).toInt()) || !Sense.ground(world, x, z)) continue
                    mobs.add(Mob(MobType.SURVIVOR, x, world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; it.homeX = b.cx; it.homeZ = b.cz }); n.absent = false; crowd++; continue
                }
                if (n.following && n.wait) { if (dist2(n.wx, n.wz, player.x, player.z) < 60f * 60f && world.ready(floor(n.wx).toInt(), floor(n.wz).toInt())) mobs.add(Mob(MobType.SURVIVOR, n.wx, n.wy + 0.1f, n.wz).also { it.npc = n; it.sitting = true }) }
                else if (n.following) mobs.add(Mob(MobType.SURVIVOR, player.x - cos(camYaw) * 2f, player.y + 0.5f, player.z - sin(camYaw) * 2f).also { it.npc = n })
                else if (nearHome && world.ready(homeX + 3, homeZ + 3)) {
                    val a = (n.look % 628) / 100f
                    val x = homeX + 0.5f + cos(a) * 4f; val z = homeZ + 0.5f + sin(a) * 4f
                    mobs.add(Mob(MobType.SURVIVOR, x, world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; if (!Sense.ground(world, x, z)) { val s = Sense.dry(world, it, x, it.y, z); it.x = s[0]; it.y = s[1]; it.z = s[2] } })
                    n.absent = false; crowd++
                    if (!n.hutBuilt) { n.hutBuilt = true; planHut(n) }
                }
                continue
            }
            if (m.perch > 0) continue
            if (m.busy > 0f && !n.following && !raiding) { m.busy -= dt; m.hp = m.maxHp; continue }
            if (m.rest != 0 && !n.following && m.busy <= 0f) m.rest = 0
            // on the road, each trade helps in its own way
            if (n.following && !dead) {
                m.skillA -= dt
                if (n.trade == Trade.MYSTIC && m.skillA <= 0f && hp < maxHp * 0.7f && m.distTo(player) < 16f) { m.skillA = 9f; val k = 18 + level * 2; hp = min(maxHp.toFloat(), hp + k); pop(player.x, player.y + 2.1f, player.z, "+$k", 0xFF8AE07A.toInt()); sound(Sfx.CHIME, m.x, m.z); for (q in 0 until 12) particles.add(Particle(player.x + rnd.nextFloat() - 0.5f, player.y + rnd.nextFloat() * 1.6f, player.z + rnd.nextFloat() - 0.5f, 0f, 1.3f, 0f, 0.9f, 0xFF8AE07A.toInt(), 0.08f, -0.4f, true)) }
                if (n.trade == Trade.COOK && hunger < 45f && n.lastServiceDay != day) { n.lastServiceDay = day; hunger = min(100f, hunger + 45f); say("${n.name} hands you something hot, wrapped in a leaf.") }
                if (n.trade == Trade.HUNTER && m.skillA <= 0f) mobs.filter { !it.dead && !it.hid && it.type.hostile && (it.aggro || it.distTo(player) < 9f) && it.distTo(m) in 2.5f..14f }.minByOrNull { it.distTo(m) }?.let { f ->
                    m.skillA = 1.5f; m.yaw = atan2(f.z - m.z, f.x - m.x); m.attackAnim = 1f
                    val dx = f.x - m.x; val dy = f.y + f.height * 0.6f - m.y - 1.4f; val dz = f.z - m.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
                    projectiles.add(Projectile(m.x + dx / l * 0.5f, m.y + 1.4f, m.z + dz / l * 0.5f, dx / l * 28f, dy / l * 28f, dz / l * 28f, 9 + level * 2, 0xFFB08A5A, arrow = true, gravity = 0f)); sound(Sfx.BOW, m.x, m.z)
                }
            }
            // what they're doing
            val arms = army.of(n)
            val foe = if (n.following || arms != null || n.trade == Trade.GUARD || n.trade == Trade.HUNTER) mobs.firstOrNull { it.type.hostile && !it.dead && !it.hid && it.distTo(m) < (if (n.following) (if (n.trade == Trade.HUNTER) 4f else 10f) else if (arms != null) 30f else 16f) && (n.following || (hasHome && dist2(it.x, it.z, homeX.toFloat(), homeZ.toFloat()) < (safeRadius() + 2f).let { r -> r * r })) } else null
            if (foe != null) {
                m.hasGoal = true; m.goalX = foe.x; m.goalZ = foe.z; m.goalR = 1.6f
                if (m.distTo(foe) < 1.8f + foe.halfW && m.allyCd <= 0f) {
                    m.allyCd = 0.9f; m.attackAnim = 1f
                    val dmg = (8 + level * 1.5f + (if (n.trade == Trade.GUARD) 6 else 0) + army.power(n)).toInt(); if (arms != null) army.learned(n, 0.25f)
                    foe.hp -= dmg; foe.hurt = 0.3f; foe.vx += (foe.x - m.x) * 2f; foe.vz += (foe.z - m.z) * 2f
                    pop(foe.x, foe.y + foe.height + 0.2f, foe.z, "$dmg", 0xFF9AE08A.toInt())
                    sound(Sfx.HIT, foe.x, foe.z, 0.9f)
                    if (foe.hp <= 0) kill(foe)
                }
            } else if (n.following && n.wait) {
                if (m.rest != 0 && dist2(m.x, m.z, n.wx, n.wz) < 4f) { m.hasGoal = false; continue }
                m.goalR = 0.8f; m.goalX = n.wx; m.goalZ = n.wz; m.hasGoal = dist2(m.x, m.z, n.wx, n.wz) > 2.6f; if (m.distTo(player) < 6f) m.attend = max(m.attend, 0.4f)
            } else if (n.following) {
                val d = sqrt(dist2(m.x, m.z, player.x, player.z))
                if ((d > 30f || abs(m.y - player.y) > 12f || m.noWay > 5f && d > 6f) && (player.onGround || player.inWater) && !aloft && sea.layer == 0 && !(sea.near && sea.deepHere > 5)) { val s = Sense.dry(world, m, player.x - cos(camYaw) * 2f, player.y + 0.2f, player.z - sin(camYaw) * 2f); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.vx = 0f; m.vz = 0f; m.settle() }
                if (m.rest != 0) { m.hasGoal = false; continue }
                // each in a place of their own: somebody you love at your side, the rest spread out behind
                val dir = if (pace > 1f) atan2(player.vz, player.vx) else m.heel; m.heel = dir; val a = dir + 3.1416f + HEEL[rank % HEEL.size]; val r = if (rank == 0) 1.5f else 2.2f + (rank - 1) / 4 * 1.2f
                m.goalX = player.x + cos(a) * r; m.goalZ = player.z + sin(a) * r; val gd = dist2(m.x, m.z, m.goalX, m.goalZ)
                m.goalR = 0.5f; m.hasGoal = d > 3.4f + rank * 0.25f || gd > 0.45f && (pace > 2f || mobs.any { o -> o !== m && o.npc?.following == true && dist2(o.x, o.z, m.x, m.z) < 0.7f })
            } else if (hasHome && chores.step(n, m, dt)) {
                m.hp = m.maxHp; continue
            } else if (hasHome) {
                if (tick && rnd.nextFloat() < 0.05f) {
                    val wet = rain.count > 0 && !rain.snow && weatherAmt > 0.6f && !exposedWork(n)
                    val work = if (isNight || wet) null else workplace(n)
                    // at night they go in to bed, except the wardens
                    // and when it pours they wait it out under a roof
                    val beds = if ((isNight || wet) && n.trade != Trade.GUARD) buildings.filter { it.done && it.plan.housing > 0 && (npcs.size <= CROWD || dist2(it.cx, it.cz, m.x, m.z) < 40f * 40f) } else emptyList()
                    if (beds.isNotEmpty()) { val h = beds[Math.floorMod(npcs.indexOf(n) / 2, beds.size)]; m.goalX = h.cx + rnd.nextFloat() * 0.8f - 0.4f; m.goalZ = h.cz + rnd.nextFloat() * 0.8f - 0.4f; m.goalR = 0.6f; m.hasGoal = true; continue }
                    val far = npcs.size > CROWD && m.homeX != 0f
                    val cx = if (far) m.homeX else work?.cx ?: (homeX + 0.5f); val cz = if (far) m.homeZ else work?.cz ?: (homeZ + 0.5f)
                    // somewhere dry to stroll to
                    for (tr in 0 until 6) {
                        val a = rnd.nextFloat() * 6.283f; val r = if (work != null) 1f + rnd.nextFloat() * 3f else if (isNight) 3f else 3f + rnd.nextFloat() * 8f
                        val gx = cx + cos(a) * r; val gz = cz + sin(a) * r
                        if (Sense.ground(world, gx, gz)) { m.goalX = gx; m.goalZ = gz; m.goalR = 1.6f; m.hasGoal = true; break }
                    }
                }
                if (m.noWay > 4f) { m.hasGoal = false; m.noWay = 0f; m.lost++ }
                // fallen down a stairwell, or shut in somewhere: they find their own way back to the Hearth
                val under = world.ready(floor(m.x).toInt(), floor(m.z).toInt()) && m.y < world.surfaceY(floor(m.x).toInt(), floor(m.z).toInt()) - 7
                m.below = if (under && m.y < homeY - 7) m.below + dt else 0f
                if ((m.below > 3f || m.lost >= 3) && world.ready(homeX, homeZ)) {
                    val fell = m.below > 3f; val a = rnd.nextFloat() * 6.283f; val s = Sense.dry(world, m, homeX + 0.5f + cos(a) * 3f, homeY.toFloat(), homeZ + 0.5f + sin(a) * 3f)
                    m.x = s[0]; m.y = s[1]; m.z = s[2]; m.vx = 0f; m.vy = 0f; m.vz = 0f; m.settle(); m.lost = 0; m.below = 0f
                    if (fell) say("${n.name} has climbed out of the old stairs, dusty, and would rather not talk about it.")
                }
                if (sqrt(dist2(m.x, m.z, homeX.toFloat(), homeZ.toFloat())) > townRadius() + 20f) { m.dead = true; m.deathT = 0.79f }
            } else m.hasGoal = false
            m.hp = m.maxHp     // your people do not fall
        }
    }

    /** Wardens keep their rounds whatever the sky does. */
    private fun exposedWork(n: Npc) = n.trade == Trade.GUARD

    /** A small hut of planks and thatch near the Hearth, built by a new arrival. */
    private fun planHut(n: Npc) {
        for (tries in 0 until 24) {
            val a = (n.look % 1000) / 159f + tries * 0.9f; val r = 8f + (tries % 4) * 2f
            val cx = homeX + (cos(a) * r).toInt(); val cz = homeZ + (sin(a) * r).toInt()
            if (!world.ready(cx - 3, cz - 3) || !world.ready(cx + 3, cz + 3)) continue
            val gy = world.surfaceY(cx, cz)
            var ok = true
            for (dz in -2..2) for (dx in -2..2) {
                val h = world.surfaceY(cx + dx, cz + dz)
                if (abs(h - gy) > 1 || world.waterY(cx + dx, cz + dz) > 0 || world.get(cx + dx, h, cz + dz).let { it < 0 || it == B.WATER || it == B.HEARTH || !B.solid[it] && it != B.AIR }) ok = false
                for (dy in 1..4) { val b = world.get(cx + dx, gy + dy, cz + dz); if (b < 0 || !(b == B.AIR || B.def(b).replaceable || b == B.LEAVES)) ok = false }
            }
            if (!ok) continue
            val y = gy + 1
            val wall = if (n.look % 3 == 0) B.TIMBER else if (n.look % 3 == 1) B.PLANKS else B.LOG
            // floor, walls with a doorway facing the Hearth, a window, a thatch roof, a bedroll and a lantern
            val doorSide = if (abs(homeX - cx) > abs(homeZ - cz)) (if (homeX > cx) 0 else 1) else (if (homeZ > cz) 2 else 3)
            for (dz in -2..2) for (dx in -2..2) buildJobs.add(intArrayOf(cx + dx, y - 1, cz + dz, B.PLANKS))
            for (dy in 0..2) for (dz in -2..2) for (dx in -2..2) {
                if (abs(dx) != 2 && abs(dz) != 2) { buildJobs.add(intArrayOf(cx + dx, y + dy, cz + dz, B.AIR)); continue }
                val door = when (doorSide) { 0 -> dx == 2 && dz == 0; 1 -> dx == -2 && dz == 0; 2 -> dz == 2 && dx == 0; else -> dz == -2 && dx == 0 } && dy <= 1
                val window = dy == 1 && ((dx == 0 && abs(dz) == 2) || (dz == 0 && abs(dx) == 2)) && !door
                if (door) continue
                buildJobs.add(intArrayOf(cx + dx, y + dy, cz + dz, if (window) B.GLASS else if (abs(dx) == 2 && abs(dz) == 2) B.LOG else wall))
            }
            for (dz in -2..2) for (dx in -2..2) buildJobs.add(intArrayOf(cx + dx, y + 3, cz + dz, B.THATCH))
            for (dz in -1..1) for (dx in -1..1) buildJobs.add(intArrayOf(cx + dx, y + 4, cz + dz, B.THATCH))
            buildJobs.add(intArrayOf(cx - 1, y, cz - 1, B.BED)); buildJobs.add(intArrayOf(cx + 1, y + 2, cz + 1, B.LANTERN))
            say("${n.name} starts building a hut by your Hearth.")
            return
        }
    }

    /** A morning that came and went while the game was shut: everything but the work of the town in hand, which is done several days at a time. */
    internal fun overnight() {
        towns.dawn(); army.dawn(); love.dawn(); biz.dawn(); realms.dawn(); if (!worlds.away) { works.pass(); roads.pass() }; if (hasHome) wild.dawn(); sea.port.dawn(1)
    }
    /** Each dawn, your people leave their work in the stockpile. */
    private fun dailyWork() {
        towns.dawn(); army.dawn(); love.dawn(); biz.dawn(); wits.dawn(); realms.dawn()
        if (!worlds.away) { roads.dawn(); works.dawn() }
        if (!hasHome) return
        kin.live(npcs.filter { !it.following && it.home == 0L }, 1, townName()); roads.grow()
        townDaily()
        wild.dawn()
        if (npcs.isEmpty()) return
        var any = false
        for (n in npcs) {
            if (n.lastWorkDay == day) continue
            n.lastWorkDay = day
            workOnce(n)
            any = true
        }
        folk.dawn()
        if (any) say("Your people have been at work. See the stockpile by the Hearth.")
        if (any) needs.dawn()?.let { say(it) }
    }

    /** The stockpile, as your people fill it: a good store of everything, and then they turn to something there's less of. */
    private inner class Shelf(val c: Inventory) {
        private val most = min(3, 1 + buildings.count { it.plan == Plan.STOREHOUSE && it.done })
        fun add(id: Int, n: Int, meta: Int = 0) { if (id == I.SILVER || Gear.isGear(id)) { c.add(id, n, meta); return }; val room = I.def(id).stack * most - c.count(id); if (room > 0) c.add(id, min(n, room), meta) }
    }
    /** Something carried in, if there's room for it. */
    fun stock(id: Int, n: Int) { val room = I.def(id).stack * (if (folk.focus == Folk.STORES) 5 else 2) - stockpile.count(id); if (room > 0) stockpile.add(id, min(room, n)) }
    /** One person's day of work, left in the stockpile. */
    fun workOnce(n: Npc) = work(n, Shelf(stockpile))
    /** Everybody's. */
    fun workAll() { val st = Shelf(stockpile); for (n in npcs) if (!n.following) work(n, st) }
    private fun work(n: Npc, st: Shelf) {
            when (n.trade) {
                Trade.FORAGER -> { st.add(I.FIBER, 6); st.add(I.DUSKBERRY, 5); st.add(B.LOG, 6); if (rnd.nextBoolean()) st.add(B.MUSHROOM, 3) }
                Trade.HUNTER -> { st.add(I.RAW_MEAT, 3); st.add(I.HIDE, 2); st.add(I.FEATHER, 3); if (rnd.nextFloat() < 0.4f) st.add(I.FUR, 2) }
                Trade.SMITH -> { val ws = if (buildings.any { it.plan == Plan.WORKSHOP && it.done }) 2 else 1; st.add(I.IRON, 2 * ws); st.add(I.ARROW, 12 * ws) }
                Trade.COOK -> { st.add(I.STEW, 2 + buildings.count { it.plan == Plan.TAVERN && it.done }); st.add(I.COOKED_MEAT, 2); st.add(I.COOKED_FISH, 2); if (buildings.any { it.plan == Plan.FARM && it.done }) st.add(I.BREAD, 3) }
                Trade.GUARD -> { st.add(I.BONE, 2); st.add(B.TORCH, 6); if (rnd.nextFloat() < 0.15f) { val (gid, gm) = Gear.loot(rnd, levelHere() / 2); st.add(gid, 1, gm) } }
                Trade.MYSTIC -> { st.add(I.GLIMMER, 2); st.add(listOf(I.HEAL_DRAUGHT, I.MANA_TONIC).random(rnd), 1) }
                Trade.MASON -> { val ws = if (buildings.any { it.plan == Plan.WORKSHOP && it.done }) 2 else 1; st.add(B.COBBLE, 16 * ws); st.add(B.STONE_BRICK, 8 * ws); st.add(B.ROOF_TILES, 4 * ws); st.add(B.TIMBER, 4 * ws) }
            }
    }

    // ================================================================= building plans
    private fun workplace(n: Npc): Building? {
        val want = when (n.trade) {
            Trade.FORAGER, Trade.HUNTER -> if (worlds.away) listOf(Plan.GATHERWORKS, Plan.FARM) else listOf(Plan.FARM)
            Trade.COOK -> listOf(Plan.TAVERN, Plan.FARM)
            Trade.SMITH, Trade.MASON -> if (worlds.away) listOf(Plan.WORKSHOP, Plan.GATHERWORKS) else listOf(Plan.WORKSHOP)
            Trade.MYSTIC -> listOf(Plan.SHRINE)
            Trade.GUARD -> listOf(Plan.WATCHTOWER, Plan.WALL)
        }
        val opts = buildings.filter { it.done && it.plan in want }
        return if (opts.isEmpty()) null else opts[Math.floorMod(n.look, opts.size)]
    }

    private fun computePlan(p: Plan) {
        planOk = false
        if (!ray.hit) { planWhy = "Aim at the ground where it should stand."; return }
        val fw = p.footW(planRot); val fd = p.footD(planRot)
        val ax = ray.x; val az = ray.z
        val x0 = ax - fw / 2; val z0 = az - fd / 2
        val base = world.surfaceY(ax, az) + 1
        planX = x0; planY = base; planZ = z0
        if (!p.open(this)) { planWhy = "Needs a ${Settlement.levels[p.minLevel]} (your home is a ${Settlement.levels[max(0, Settlement.level(this))]})."; return }
        if (p.needsHearth) {
            if (!hasHome) { planWhy = "Kindle a Hearth first: buildings belong to a home."; return }
            val d = sqrt(dist2(ax.toFloat(), az.toFloat(), homeX.toFloat(), homeZ.toFloat()))
            if (d > townRadius()) { planWhy = "Too far from your Hearth (${d.toInt()} of ${townRadius().toInt()} paces)."; return }
        }
        var lo = 999; var hi = -999
        for (dz in 0 until fd) for (dx in 0 until fw) {
            val x = x0 + dx; val z = z0 + dz
            if (!world.ready(x, z)) { planWhy = "The land there is still forming."; return }
            val h = world.surfaceY(x, z); lo = min(lo, h); hi = max(hi, h)
            if (world.waterY(x, z) > 0 && p != Plan.WELL) { planWhy = "Not on water."; return }
            for (y in base - 1..base + p.h) { val id = world.get(x, y, z); if (id > 0 && (B.def(id).interact || !B.def(id).breakable) && id != B.BED && id != B.DOOR && id != B.DOOR_OPEN) { planWhy = "Something is in the way (${B.def(id).name})."; return } }
        }
        if (base - 1 - lo > 4 || hi - (base - 1) > 4) { planWhy = "The ground is too steep."; return }
        for (b in towns.buildings()) {
            val bw = b.plan.footW(b.rot); val bd = b.plan.footD(b.rot)
            if (x0 < b.x + bw && x0 + fw > b.x && z0 < b.z + bd && z0 + fd > b.z && abs(b.y - base) < 8) { planWhy = if (b.plan == Plan.PAD) "That's the landing pad. It has to stay clear." else "It overlaps your ${b.plan.title.lowercase()}."; return }
        }
        if (!canAfford(p.cost)) { planWhy = "Not enough materials: " + p.cost.filter { have(it.first) < it.second }.joinToString(", ") { "${it.second - have(it.first)} more ${I.name(it.first)}" } + "."; return }
        val twin = p.once && buildings.any { it.plan == p }
        planOk = true; planWhy = if (twin) "${townName()} already has ${towns.article(p.title)}, and one is all a town needs. You can still build it." else if (p == Plan.TENT) "Tap Build here. It goes up in moments." else "Tap Build here. Your people will raise it."
    }

    fun placePlan() {
        val p = planMode ?: return
        if (deep.active) { say("Nothing you build here would still be here tomorrow."); return }
        computePlan(p)
        if (!planOk) { say(planWhy); return }
        payFromAll(p.cost)
        startBuilding(p, planX, planY, planZ, planRot)
        bump("plan_${p.name}"); needs.finished("plan|${p.ordinal}")
        say("Work begins on the ${p.title.lowercase()}.")
        sound(Sfx.PLACE)
        if ((p == Plan.TENT || p == Plan.OUTPOST) && !hasHome) { spawnX = planX + 1.5f; spawnY = planY.toFloat(); spawnZ = planZ + 1.5f }
        planMode = null
    }

    /** Levels the ground and sets your people to work. */
    fun startBuilding(p: Plan, planX: Int, planY: Int, planZ: Int, planRot: Int): Building {
        val fw = p.footW(planRot); val fd = p.footD(planRot)
        val b = Building(p, planX, planY, planZ, planRot)
        val idx = buildings.size
        buildings.add(b)
        val jobs = ArrayList<IntArray>()
        // level the ground: fill hollows, clear hummocks
        for (dz in 0 until fd) for (dx in 0 until fw) {
            val x = planX + dx; val z = planZ + dz; val h = world.surfaceY(x, z)
            for (y in h + 1 until planY - 1) jobs += intArrayOf(x, y, z, B.DIRT, idx)
            if (h < planY - 1) jobs += intArrayOf(x, planY - 1, z, if (world.get(x, h, z) == B.GRASS) B.GRASS else B.DIRT, idx)
            for (y in planY until min(h + 1, planY + p.h)) jobs += intArrayOf(x, y, z, B.AIR, idx)
        }
        for (bl in p.blocks(planRot, towns.style).sortedBy { it[1] }) jobs += intArrayOf(planX + bl[0], planY + bl[1], planZ + bl[2], bl[3], idx)
        b.remaining = jobs.size
        buildJobs.addAll(jobs)
        return b
    }

    /** Picks up work on a building that was interrupted (blocks already in place are skipped). */
    fun resumeBuilding(idx: Int) {
        val b = buildings.getOrNull(idx) ?: return
        val jobs = b.plan.blocks(b.rot, towns.style).sortedBy { it[1] }.map { intArrayOf(b.x + it[0], b.y + it[1], b.z + it[2], it[3], idx) }
        b.remaining = jobs.size
        buildJobs.addAll(jobs)
    }

    private fun townDaily() {
        val lvl = Settlement.level(this)
        val silver = townYield()
        // replanting what was picked
        for (b in buildings) if (b.plan == Plan.FARM && b.done) for (bl in b.plan.blocks(b.rot)) if (bl[3] == B.CROPS) buildJobs.add(intArrayOf(b.x + bl[0], b.y + bl[1], b.z + bl[2], B.CROPS))
        if (silver > 0) say("Trade brings $silver silver into the stockpile.")
        // a peddler keeps a stall at the market
        buildings.firstOrNull { it.plan == Plan.MARKET && it.done }?.let { mk ->
            if (mobs.none { it.type == MobType.PEDDLER && dist2(it.x, it.z, mk.cx, mk.cz) < 400f } && world.ready(mk.cx.toInt(), mk.cz.toInt()))
                mobs.add(Mob(MobType.PEDDLER, mk.cx, world.surfaceY(mk.cx.toInt(), mk.cz.toInt()) + 1f, mk.cz).also { it.npc = Npc(Npcs.name(rnd), Trade.FORAGER, rnd.nextInt(1 shl 20), 0, 0); it.goalX = mk.cx; it.goalZ = mk.cz; it.hasGoal = true })
        }
        // new arrivals when there's room
        val free = housing() - pop()
        if (lvl >= 1 && free > 0) {
            val tries = (if (buildings.any { it.plan == Plan.TOWNHALL && it.done }) 2 else 1) + (if (lvl >= 5) 1 else 0); val came = ArrayList<Npc>()
            repeat(min(tries, free)) {
                val chance = 0.55f + 0.25f * min(2, buildings.count { it.plan == Plan.TAVERN && it.done }) + 0.05f * lvl
                if (rnd.nextFloat() < chance * folk.thin(pop())) {
                    val n = Npcs.make(rnd); n.recruited = true; n.hutBuilt = true; n.wantN = 0
                    npcs.add(n); bump("recruit"); came += n
                }
            }
            if (came.size == 1) say("${came[0].name}, a ${came[0].trade.title.lowercase()}, arrives at ${townName()} looking for a home.") else if (came.size > 1) say("${came.size} people arrive at ${townName()} looking for a home: ${came.take(3).joinToString(", ") { it.first }}${if (came.size > 3) " and others" else ""}.")
        }
    }

    /** What a town makes in a day, besides what its people bring: grain, glimmer, what the land is known for, and silver from trade. */
    fun townYield(): Int {
        val lvl = Settlement.level(this); val st = Shelf(stockpile); val hands = npcs.count { it.trade == Trade.FORAGER || it.trade == Trade.COOK }
        fun n(p: Plan) = buildings.count { it.plan == p && it.done }
        repeat(n(Plan.FARM)) {
            val mul = when (season) { 0 -> 1.2f; 1 -> 1f; 2 -> 1.4f; else -> 0.4f } * (if (weather == Weather.RAIN) 1.25f else 1f) * (if (peoples.knows(com.spyderrex.sigilwild.engine.Art.GREENHAND)) 1.5f else 1f)
            st.add(I.WHEAT, ((5 + min(hands, 3) * 2) * mul).toInt().coerceAtLeast(1)); if (season != 3 && rnd.nextBoolean()) st.add(I.DUSKBERRY, 3)
        }
        if (n(Plan.SHRINE) > 0) st.add(I.GLIMMER, 1)
        repeat(n(Plan.GLASSHOUSE)) { st.add(I.WHEAT, 22); st.add(I.DUSKBERRY, 8); st.add(B.FLOWER_RED, 2) }
        repeat(n(Plan.REACTOR)) { st.add(I.AETHER, 3); st.add(I.BRASS_INGOT, 2) }
        // whatever's native to this world, and to no other: some by hand from the first day, and a good deal more once there's a drill
        worlds.planet?.let { p -> if (!towns.stranger && !com.spyderrex.sigilwild.engine.Cosmos.isDeck(p.id)) for ((id, k) in frontier.lodeOf(p.kind)) st.add(id, k + k * 2 * n(Plan.GATHERWORKS)) }
        if (lvl >= 1) for ((id, k) in towns.style.gives) st.add(id, k + k * (lvl - 1) / 3)
        // markets bring in silver every day, and a clocktower keeps the traders coming; so do wagons from your other towns
        val clock = if (n(Plan.CLOCKTOWER) > 0) 2 else 1; val markets = n(Plan.MARKET); var s = if (markets > 0) (pop() * 2 + markets * 8) * clock else 0
        val roads = if (towns.elsewhere) (if (towns.yard()) towns.others.count { it.yard } else 0) else towns.linked().size; if (roads > 0) s += roads * (8 + 4 * max(0, lvl))
        s += biz.day { id, n -> st.add(id, n) }; s += 40 * n(Plan.REACTOR)
        if (s > 0) st.add(I.SILVER, s)
        return s
    }

    private fun checkTown() {
        val l = Settlement.level(this)
        if (lastLevel in 0 until l) { say("${townName()} has grown into a ${Settlement.levels[l]}!"); sound(Sfx.FANFARE); score.later(1.6f, Sfx.CHEER); gainXp(10 * l); }
        lastLevel = l; towns.checkIn(l)
    }

    /** Gets you out of anywhere. */
    /** Somebody's just put a wall or a post where you're standing. */
    @Volatile var inWay = false
    /** They notice, and move you out of it: to the nearest place there's room, or up on top of whatever it was. */
    private fun makeWay() {
        inWay = false; if (aloft || riding != null || dead || player.free(world, player.x, player.y, player.z)) return
        val bx = floor(player.x) + 0.5f; val by = floor(player.y); val bz = floor(player.z) + 0.5f; var best = 1e9f; var tx = 0f; var ty = 0f; var tz = 0f
        for (dy in -2..44) for (dz in -7..7) for (dx in -7..7) { val q = dx * dx + dz * dz + dy * dy * 0.8f; if (q >= best || by + dy < 1f || !world.ready((bx + dx).toInt(), (bz + dz).toInt())) continue
            val x = bx + dx; val y = by + dy + 0.02f; val z = bz + dz; if (!player.free(world, x, y, z)) continue
            // somewhere to stand, or water to swim in
            val under = world.get(floor(x).toInt(), floor(y).toInt() - 1, floor(z).toInt()); val here = world.get(floor(x).toInt(), floor(y).toInt(), floor(z).toInt()); if (!(under > 0 && B.solid[under]) && !(here > 0 && B.wet[here])) continue
            best = q; tx = x; ty = y; tz = z }
        if (best < 1e8f) { player.x = tx; player.y = ty; player.z = tz; player.vx = 0f; player.vy = 0f; player.vz = 0f; player.fallSpeed = 0f; say("\"Mind yourself!\" They wait while you step out of the way.") }
    }
    fun unstuck() {
        riding = null; ground()
        if (deep.active) { deep.leave(); return }
        if (towns.main() != null) goHome() else { player.x = spawnX; player.y = spawnY; player.z = spawnZ; player.vx = 0f; player.vy = 0f; player.vz = 0f; var guard = 0; while (!player.free(world, player.x, player.y, player.z) && guard++ < 40) player.y += 1f; say("You find your way back to where you woke.") }
    }

    private var lastSeason = -1
    private fun seasonNews() {
        val s = season
        if (lastSeason >= 0 && s != lastSeason) {
            say(when (s) { 0 -> "Spring comes. The land greens and the rains return."; 1 -> "Summer. Long warm days."; 2 -> "Autumn. The leaves turn, and the harvest is rich."; else -> "Winter. Snow and cold: wear warm clothes, keep a fire, and store food. Farms yield little." })
            tip("seasons", "The seasons turn every ${Seasons.DAYS} days. Winter is cold and farms yield little; autumn brings the best harvest. Rain soaks and chills you if you're out in it, but you can drink it.")
        }
        lastSeason = s
    }

    /** First-time tips, so nothing is a mystery. */
    private fun hints() {
        if (!tipsOn || tipNow != null || dead) return
        if (day > 0 || time > 0.02f) tip("hands15", "Your hands are free. Open Quick at the bottom to eat, drink, wear or hold something. What you hold gets its own button, so Talk and Open never use it by accident. Choose what goes in Quick from your Pack.")
        if (Settlement.level(this) >= 2 && !sky.built) tip("skydock", "Your home is big enough to raise a Skydock (in Build). Your people will sew you an airship.")
        if (daylight < 0.3f && day >= 1) tip("night", "Night falls and the unraveled walk. Stay near light, build a shelter, or kindle a Hearth: nothing hostile comes within thirty paces of one.")
        if (hunger < 30f) tip("hungry", "You're hungry. Tap food in your quick access or your Pack to eat it. Cook raw meat and fish at a campfire: tap the campfire to craft there.")
        if (thirst < 30f) tip("thirsty", "You're thirsty. Aim at water and tap Drink. A waterskin carries water with you.")
        if (warmth < 30f) tip("cold", "You're getting cold. Stand by a fire or torch, sleep in a shelter, or wear a fur coat or hood.")
        if (talkMob != null) tip("people", "Someone to talk to. Tap them, or tap the Talk button: they stop and wait for you.")
        if (mobs.any { it.champion && it.aggro && !it.dead }) tip("champion", "A champion: glowing violet and far stronger than its kind. Fight it with your best gear, or run. It always carries fine loot.")
        if (inv.ids.any { Gear.isGear(it) } && stat("loot_gear") > 0) tip("gear", "You found gear! Open Pack and tap it to Equip, or open Hero to see everything you wear and compare.")
        if (inv.free() == 0) tip("full", "Your pack is full. Store things in a chest, or discard what you don't need from the Pack.")
        val sn = Sanctum.near(seed, floor(player.x).toInt(), floor(player.z).toInt())
        if (sn != null && dist2(player.x, player.z, sn.shaftX0 + 2.5f, sn.shaftZ0 + 2.5f) < 18f * 18f) tip("sanctum", "A Sanctum: a buried labyrinth with a puzzle at its heart. Go down the stairwell; a lit ladder runs straight up its west side for the way back.")
        if (stat("cast") == 0 && ranks.any { it > 0 }) tip("sigil", "You know a sigil! Open Spells to choose one, then tap Cast. Casting uses will (the blue bar).")
        if (hasHome && npcs.isEmpty() && day >= 2) tip("survivors", "Survivors wander the wild and sit by old camps. Bring one home: they'll build, work, and fight beside you.")
        if (hasHome && buildings.isEmpty() && stat("hearth") > 0) tip("build", "Open Build to raise a cabin, farm or well near your Hearth. Your home grows into a hamlet, a village, a town, a city.")
    }

    /** Crafts up to n of a recipe; returns how many were made. */
    fun craftMany(r: Recipe, n: Int): Int {
        var k = 0
        while (k < n && canCraft(r, stationsNear())) { craft(r); k++ }
        if (k > 0) { sound(Sfx.PICKUP); pop(player.x, player.y + 2.1f, player.z, "+${k * r.count} ${I.name(r.out)}", 0xFF9AE08A.toInt()) }
        return k
    }

    // ================================================================= dungeons and raids
    /** Not every chest is one. */
    private val mimics = HashMap<Int, IntArray>()
    private fun mimic(x: Int, y: Int, z: Int, k: Long): Boolean {
        if (difficulty == 0 || mobs.any { it.type == MobType.MIMIC }) return false; val h = abs(com.spyderrex.sigilwild.engine.Noise.hash(x, z, y, seed + 5150)); if (h > 0.06f + 0.03f * difficulty) return false
        chestAt(x, y, z); world.set(x, y, z, B.AIR); val m = Mob(MobType.MIMIC, x + 0.5f, y.toFloat(), z + 0.5f, levelHere() + 1); m.aggro = true; m.skillA = 1.1f; m.attackCd = 1f; mobs.add(m); mimics[m.id] = intArrayOf(x, y, z)
        for (i in 0 until 16) particles.add(Particle(x + 0.5f, y + 0.6f, z + 0.5f, rnd.nextFloat() * 5 - 2.5f, rnd.nextFloat() * 4, rnd.nextFloat() * 5 - 2.5f, 0.6f, 0xFF8A5A30.toInt(), 0.12f)); sound(Sfx.MONSTER, x + 0.5f, z + 0.5f, 1.3f); shake = max(shake, 0.25f); say("The chest has teeth!"); return true
    }
    /** It was sitting on the real one. */
    internal fun shut(m: Mob) { val q = mimics.remove(m.id) ?: return; if (world.get(q[0], q[1], q[2]) == B.AIR) world.set(q[0], q[1], q[2], B.CHEST) }

    private fun dungeons(dt: Float) {
        dungeonTimer -= dt
        if (dungeonTimer > 0f) return
        dungeonTimer = 1f
        val px = floor(player.x).toInt(); val pz = floor(player.z).toInt()
        val d = com.spyderrex.sigilwild.engine.Dungeon.at(seed, px, pz, world.gen)
        com.spyderrex.sigilwild.engine.Dungeon.nearest(seed, player.x, player.z, world.gen, 1)?.let { n ->
            if (dist2(player.x, player.z, n.ex.toFloat(), n.ez.toFloat()) < 24f * 24f) tip("dungeon_seen", "A ruined arch over a shaft: the way into a Catacomb. A ladder leads down to halls of old brick, full of the dead and their treasures, with a guardian in the deepest hall. The walls can be dug through if you ever need a way out.")
        }
        dungeon = if (d != null && d.inside(player.x, player.y, player.z)) d else null
        val dg = dungeon ?: return
        tip("dungeon_in", "You are in a Catacomb. Rooms with chests hold loot. The guardian waits in the deepest hall; defeat it to open its chest. Climb the ladder to leave, or dig up through the bricks.")
        val inside = mobs.count { it.type.hostile && !it.dead && !it.type.boss && dg.contains(floor(it.x).toInt(), floor(it.z).toInt()) }
        val cap = if (difficulty == 0) 0 else rule.cap / 2 + 2 + dg.tier
        if (inside < cap) {
            val i = rnd.nextInt(dg.n); val j = rnd.nextInt(dg.n)
            val (cx, cz) = dg.roomCentre(i, j)
            if (dist2(cx, cz, player.x, player.z) > 10f * 10f && !(i == dg.bossI && j == dg.bossJ) && !(i == 0 && j == 0)) {
                val t = nightfolk.hall(dg.tier * 4, if (rnd.nextInt(4) == 0) 2 else 0)?.takeIf { day > 3 } ?: when (rnd.nextInt(5)) { 0, 1 -> MobType.BONEGUARD; 2 -> MobType.CRAWLER; else -> MobType.HOLLOW }
                mobs.add(Mob(t, cx + rnd.nextFloat() * 4 - 2, com.spyderrex.sigilwild.engine.Dungeon.FY.toFloat(), cz + rnd.nextFloat() * 4 - 2, levelHere() + dg.tier, champion = difficulty > 0 && rnd.nextFloat() < 0.06f))
            }
        }
        if (dg.isBossRoom(px, pz) && dg.key !in bossesDown && mobs.none { it.type.boss && !it.dead }) {
            val (cx, cz) = dg.roomCentre(dg.bossI, dg.bossJ)
            guardians.raise(Guardians.halls[dg.bossKind], cx, com.spyderrex.sigilwild.engine.Dungeon.FY.toFloat(), cz - 2f, dg.tier * 2 + levelHere()).also { it.homeZ = cz }
            say("${dg.bossName} rises from the dark!"); sound(Sfx.ROAR_BIG, cx, cz, 0.8f)
            tip("boss", "A guardian. Keep moving, step out of the ring of light before it slams, and strike when it pauses. Its health is shown at the top of the screen.")
        }
    }

    /** What the guardians and archers do beyond plain chasing. */
    private fun specialAttacks(m: Mob, dt: Float) {
        val d = m.distTo(player)
        if (m.archer && m.aggro && d in 4f..20f) {
            m.skillA -= dt
            if (m.skillA <= 0f) { m.skillA = 2.2f + rnd.nextFloat(); shootAt(m, 0xFFB08A5A, max(4, m.damage - 2), true, "a Thread-Cutter's arrow") }
            if (d < 7f) { m.vx -= (player.x - m.x) / d * 6f * dt; m.vz -= (player.z - m.z) / d * 6f * dt }
        }
        if (m.type.boss) guardians.step(m, dt)
    }

    private fun shootAt(m: Mob, color: Long, dmg: Int, arrow: Boolean, by: String, spread: Float = 0f) {
        val sx = m.x; val sy = m.y + m.height * 0.75f; val sz = m.z
        var dx = player.x - sx; val dy = player.y + 1.1f - sy; var dz = player.z - sz
        val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
        val a = atan2(dz, dx) + spread; val hd = sqrt(dx * dx + dz * dz)
        dx = cos(a) * hd; dz = sin(a) * hd
        val sp = if (arrow) 22f else 15f
        projectiles.add(Projectile(sx, sy, sz, dx / l * sp, dy / l * sp + (if (arrow) l * 0.2f else 0f), dz / l * sp, dmg, color, arrow = arrow, gravity = if (arrow) 9f else 0f, hostile = true, by = by))
        m.attackAnim = 1f
        sound(if (arrow) Sfx.BOW else if (m.type == MobType.DRONE || m.type == MobType.TROOPER || m.type == MobType.WALKER) Sfx.LASER_FOE else Sfx.FIRE, m.x, m.z, 0.9f)
    }

    private fun raids(dt: Float) {
        if (worlds.away) return
        if (!hasHome || difficulty == 0 || tutor.calm) return
        val atHome = sqrt(dist2(player.x, player.z, homeX.toFloat(), homeZ.toFloat())) < townRadius()
        if (raidT < 0f && !raidActive && realms.field == null && realms.coming == null && raidDay != day && day >= 4 && Settlement.level(this) >= 1 && atHome && time in 0.70f..0.74f) {
            raidDay = day
            if (rnd.nextFloat() < (0.3f + 0.06f * min(5, Settlement.level(this))) * rule.raid) {
                raidT = 25f
                say("Drums in the dark. Something is coming for ${townName()}!"); sound(Sfx.DRUMS)
                tip("raid", "A raid! Enemies will march on your Hearth. Your wardens and companion fight beside you. Defeat every raider to win their spoils.")
            }
        }
        if (raidT >= 0f) {
            raidT -= dt
            if (raidT < 0f) {
                raidActive = true
                val n = ((4 + min(5, Settlement.level(this)) * 2) * rule.raiders).toInt().coerceAtLeast(3)
                val a0 = rnd.nextFloat() * 6.283f
                for (k in 0 until n) {
                    val a = a0 + (k % 3) * 0.25f; val r = safeRadius() + 6f + k
                    val x = homeX + cos(a) * r; val z = homeZ + sin(a) * r
                    if (!world.ready(floor(x).toInt(), floor(z).toInt())) continue
                    val t = when (rnd.nextInt(if (Settlement.level(this) >= 4 && difficulty >= 1) 9 else 5)) { 0 -> MobType.CUTTER; 1 -> MobType.BONEGUARD; 4 -> MobType.SKITTERLING; 5 -> MobType.RUST_KNIGHT; 6 -> if (k % 3 == 0) MobType.GRAVEMAW else MobType.BONEGUARD; 7 -> if (k % 2 == 0) MobType.BRUTE else MobType.FIREBRAND; 8 -> if (k % 4 == 0 && isNight) MobType.TROLL else MobType.CUTTER; else -> MobType.HOLLOW }
                    mobs.add(Mob(t, x, world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z, levelHere(), champion = k == 0 && Settlement.level(this) >= 2).also { it.raider = true; it.hasGoal = true; it.goalX = homeX + 0.5f; it.goalZ = homeZ + 0.5f; it.archer = t == MobType.CUTTER && rnd.nextBoolean() })
                }
                say("The raiders come! $n of them, from the ${dirName(cos(a0), sin(a0))}.")
            }
        }
        if (raidActive && mobs.none { it.raider && !it.dead }) {
            raidActive = false; raidsWon++; bump("raid")
            val st = stockpile
            st.add(I.IRON, 4 + raidsWon); st.add(I.ARROW, 20); st.add(I.GLIMMER, 3)
            val (gid, gm) = Gear.loot(rnd, levelHere() / 2 + 1, 1, 1); st.add(gid, 1, gm)
            say("The raid is broken! The raiders' spoils are in the stockpile."); sound(Sfx.VICTORY); score.later(1.2f, Sfx.CHEER); gainXp(15)
        }
    }

    // ================================================================= hud
    private fun skyLine(): String? = (voyage.quest() ?: sea.quest())?.let { (t, p) -> t + (p?.let { "  ·  ${sqrt(dist2(mapX, mapZ, it[0], it[1])).toInt()}m ${dirName(it[0] - mapX, it[1] - mapZ)}" } ?: "") }
    /** Nothing but the world, for a picture: no beams, no words over anything. */
    @Volatile var plain = false
    /** For checks that look at the screen after every single step. */
    var hudNow = false
    private var hudT = 0f; private var hudKey = 0
    private fun publishHud(dt: Float) {
        // the screen is only read ten times a second: a little more often than that is plenty
        hudT -= frameDt; val key = (if (dead) 1 else 0) + (if (started) 2 else 0) + (if (space.active) 4 else 0) + (if (paused) 8 else 0) + (if (underground) 16 else 0) + (if (flying) 32 else 0) + (if (sea.aboard) 64 else 0)
        if (hudT > 0f && key == hudKey && !hudNow) return; hudT = 0.05f; hudKey = key
        val tm = targetMob ?: rangedMob
        val target = if (sea.aboard && tm == null) "" else tm?.let { wild.label(it) ?: "${if (it.champion) "★ " else ""}${it.title}${if (it.level > 0) "  lv ${it.level + 1}" else ""}  ${max(0, it.hp)}/${it.maxHp}" }
            ?: if (ray.hit) (if (timber.odd(ray.block) && timber.timber(ray.x, ray.y, ray.z, ray.block)) (if (ray.block == B.BASALT) "Burnt tree" else "Watching tree") else B.def(ray.block).name) else if (ray.water && !sea.eyeWet) "Water" else ""
        val t = time
        val hours = ((t * 24 + 6) % 24); val hh = hours.toInt(); val mm = ((hours - hh) * 60).toInt()
        val place = (if (sea.layer > 0 || sea.aboard || player.inWater && sea.near) sea.basin?.name?.replaceFirstChar { it.uppercase() } else null) ?: deep.floor?.let { "The Deep, floor ${it.depth}" } ?: worlds.placeName() ?: Sanctum.near(seed, floor(mapX).toInt(), floor(mapZ).toInt())?.let { if (player.y < Sanctum.FY + 8) "Sanctum, tier ${it.tier + 1}" else null }
            ?: Biome.nameOf(landHere())
        val chart = if (inv.count(I.CHART) > 0 && sightT <= 0f) chartText() else null
        val now = System.currentTimeMillis()
        hud = Hud(
            hp.toInt().coerceAtLeast(0), maxHp, hunger.toInt(), thirst.toInt(), warmth.toInt(), mana.toInt(), maxMana, air,
            "Day $day" + (if (worlds.away || space.active) "" else " · ${Seasons.names[season]}") + (if (weatherAmt > 0.3f) " · ${Weather.names[localWeather()]}" else "") + " · %02d:%02d".format(hh, mm), place, target, mineT, selected, if (spell >= 0) Sigil.all[spell] else null,
            if (spell >= 0) arcana.ready(Sigil.all[spell]) else 0f, dead, !started,
            if (sightT > 0) sightText else null, chart, level, xp / (level * 12f), player.headInWater, daylight,
            messages.filter { now - it.at < 9000 }.map { it.text },  "${floor(mapX).toInt()}, ${floor(player.y - sea.layer * com.spyderrex.sigilwild.engine.Under.STEP).toInt()}, ${floor(mapZ).toInt()}",
            if (worlds.away) worlds.tale?.title ?: worlds.planet?.takeIf { peoples.errands.on(it) }?.goal?.title else currentQuest()?.title, if (worlds.away) worlds.objective()?.let { o -> o.first + (o.second?.let { questTarget = it; "  ·  ${sqrt(dist2(mapX, mapZ, it[0], it[1])).toInt()}m ${dirName(it[0] - mapX, it[1] - mapZ)}" } ?: "") } ?: worlds.planet?.takeIf { peoples.errands.on(it) }?.let { "Done. " + peoples.errands.after(it) } ?: (if (worlds.planet?.kind == com.spyderrex.sigilwild.engine.WorldKind.ORBIT) "" else "Its Heart is awake. Stay, build, or fly on.") else currentQuest()?.let { q -> "${q.goal} (${q.progress(this).coerceAtMost(q.target)}/${q.target})" } ?: Quests.FINALE.takeIf { questIndex >= Quests.main.size }?.let { "Explore the endless weave." },
            if (worlds.away) null.also { if (worlds.objective()?.second == null) questTarget = null } else currentQuest()?.pointer?.invoke(this)?.let { pt -> questTarget = pt; "${sqrt(dist2(mapX, mapZ, pt[0], pt[1])).toInt()}m ${dirName(pt[0] - mapX, pt[1] - mapZ)}" } ?: run { questTarget = null; null },
            tasks.filter { !it.done }.map { t -> "${t.title} (${(stat(t.key) - t.start).coerceIn(0, t.target)}/${t.target})" },
            if (sea.aboard) (if (sea.sailing) "Fire" else if (sea.sub.k == 1) "Arm" else if (sea.sub.k == 2) "Harpoon" else if (sea.sub.k == 3) "Fire" else "Sing") else when (gs.wclass) { WClass.BOW -> "Shoot\nMine"; WClass.WAND -> "Bolt\nMine"; WClass.GUN -> if (hotT > 0f) "Cooling" else "Fire\nMine"; else -> "Strike\nMine" }, tm?.champion == true, skillUps,
            talkTarget()?.let { if (it.type == MobType.RAVEN) "A letter for you" else it.title },
            if (underground && exitName != null) { val d = sqrt(dist2(player.x, player.z, exitX, exitZ)); if (d < 2.5f) "$exitName: here" + (if (deep.active || caves.here != null) "" else ", climb!") else "$exitName ${d.toInt()}m ${dirName(exitX - player.x, exitZ - player.z)}" }
            else if (towns.main() != null) { val m = towns.main()!!; val d = sqrt(dist2(mapX, mapZ, m.cx, m.cz)); (if (d < 30f) "Home" + (if (blessT > 0f) " · blessed" else "") else "${if (towns.others.isEmpty()) "Home" else m.name} ${d.toInt()}m ${dirName(m.cx - mapX, m.cz - mapZ)}") + (if (hasPin) "  ◆ $pinName ${sqrt(dist2(mapX, mapZ, pinX, pinZ)).toInt()}m ${dirName(pinX - mapX, pinZ - mapZ)}" else "") }
            else if (hasPin) "◆ $pinName ${sqrt(dist2(mapX, mapZ, pinX, pinZ)).toInt()}m ${dirName(pinX - mapX, pinZ - mapZ)}" else if (blessT > 0f) "Blessed by lamplight" else null,
            tm?.let { (it.hp.toFloat() / it.maxHp).coerceIn(0f, 1f) } ?: -1f,
            worldAct()?.label, hotbarItem().takeIf { it != 0 && planMode == null }?.let { itemAct() }, planMode?.let { "${it.title}" + (if (planRot != 0) "  (turned ${planRot * 90}°)" else "") }, planOk, planWhy,
            if (dungeon == null && hasHome && sqrt(dist2(mapX, mapZ, homeX.toFloat(), homeZ.toFloat())) < townRadius()) "${townName()} · ${(if (worlds.away) null else roads.quarterAt(mapX, mapZ))?.name ?: Settlement.levels[max(0, Settlement.level(this))]}" + (buildings.firstOrNull { !it.done }?.let { b -> "\nbuilding: ${b.plan.title.lowercase()}" } ?: "") else if (dungeon == null && !underground && !worlds.away) towns.hereFree()?.let { "${it.town.name} · a free town" } else null,
            mobs.firstOrNull { it.type.boss && !it.dead }?.let { guardians.barTitle(it) }, mobs.firstOrNull { it.type.boss && !it.dead }?.let { guardians.barFrac(it) } ?: -1f,
            if (picture.wall != null || fighting || dead) null else tipNow,      // nothing in front of the picture
            realms.line ?: trials.line ?: nights.line ?: deep.floor?.let { it.bandName } ?: dungeon?.let { "Catacomb" + (if (it.key in bossesDown) " (guardian slain)" else " · ${it.bossName} waits below") } ?: (if (raidActive) "RAID: ${mobs.count { it.raider && !it.dead }} raiders left" else if (raidT >= 0f) "A raid is coming..." else stars.alert),
            if (worlds.away && !hasHome) null else campLine(), if (worlds.away) null else guideNow, actLabel,
            delve.objective, sneaking, burst.gauge, burst.chosen.let { if (it == Aspect.WEAPON) "Burst" else it.title.substringAfterLast(' ') }, love.line() ?: rain.line() ?: events.line(),
            strider()?.takeIf { it !== mount && !underground }?.petName, dodgeCd <= 0f, delve.climbing || climb.on, burst.shield.toInt(), party.filter { !army.marching(it) }.sortedBy { if (love.isDear(it)) 0 else 1 }.map { it.first + (if (it.wait) " (waiting)" else if (love.isDear(it)) "" else " (${it.trade.title.substringBefore(' ')})") } + army.squad().size.let { if (it > 0) listOf("Squad of $it") else emptyList() },
            mobs.none { it.type.hostile && it.aggro && !it.dead && it.distTo(player) < 24f }, delve.objective != null,
            flying, sky.callable, if (!flying) null else if (craft.auto) "Flying to ${craft.toName} ✕" else if (hasPin) "Fly to $pinName" else if (towns.main() != null) "Fly home" else null,
            if (deep.active) Boon.entries.filter { deep.boon(it) > 0 && it != Boon.BLESSING }.joinToString("  ") { it.title + (if (deep.boon(it) > 1) " ×${deep.boon(it)}" else "") }.ifEmpty { null } else null,
            if (space.active) space.hud() else null, if (space.active || deep.active) null else needs.track, if (space.active || needs.trackKey == "wren") null else skyLine(), if (worlds.airless && !space.active) worlds.breath else -1f, voyage.lifting || voyage.landing || rail.riding, skim.callable, rail.line(), sea.hud(), sea.callable, sea.port.callable,
            List(3) { i -> val k = arcana.slots[i]; if (k < 0) null to 0f else Sigil.all[k].let { it to arcana.ready(it) } }, arcana.status(),
        )
    }

    private var chartCache: String? = null
    private var chartAt = 0L
    private fun chartText(): String? {
        val now = System.currentTimeMillis()
        if (now - chartAt > 1000) { chartAt = now; val save = sightT; sightT = 0f; chartCache = computeSight().split("  ·  ").firstOrNull(); sightT = save }
        return chartCache
    }

    companion object {
        const val HOME_KEY = Long.MIN_VALUE + 7
        /** The ship's hold, opened like a chest wherever the ship is. */
        const val HOLD_KEY = Long.MIN_VALUE + 9
        /** The racks of the Armory. */
        const val ARMORY_KEY = Long.MIN_VALUE + 11
        val BUILD_BLOCKS = setOf(B.HEARTH, B.ROOF_TILES, B.PALE_PLANKS, B.TIMBER, B.POLISHED_STONE, B.BOOKSHELF, B.PLANKS, B.LOG, B.PALE_LOG, B.COBBLE, B.STONE_BRICK, B.BRICK, B.THATCH, B.GLASS, B.SANDSTONE, B.DOOR, B.STONE, B.DIRT, B.CLAY, B.LANTERN, B.LADDER)
        /** How many townspeople can be out in the street at once. */
        const val CROWD = 20
        fun pack(x: Int, y: Int, z: Int): Long = ((x.toLong() and 0x3FFFFFF) shl 38) or ((y.toLong() and 0xFFF) shl 26) or (z.toLong() and 0x3FFFFFF)
        fun upX(k: Long): Int { val x = ((k shr 38) and 0x3FFFFFF).toInt(); return if (x and 0x2000000 != 0) x or 0xFC000000.toInt() else x }
        fun upY(k: Long): Int = ((k shr 26) and 0xFFF).toInt()
        fun upZ(k: Long): Int { val z = (k and 0x3FFFFFF).toInt(); return if (z and 0x2000000 != 0) z or 0xFC000000.toInt() else z }
        fun unpack(k: Long): Triple<Int, Int, Int> {
            var x = ((k shr 38) and 0x3FFFFFF).toInt(); if (x and 0x2000000 != 0) x = x or 0xFC000000.toInt()
            val y = ((k shr 26) and 0xFFF).toInt()
            var z = (k and 0x3FFFFFF).toInt(); if (z and 0x2000000 != 0) z = z or 0xFC000000.toInt()
            return Triple(x, y, z)
        }
    }
}
