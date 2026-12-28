package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.World
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Anything with a body that moves through the voxel world. Position is the center of the feet. */
open class Body(var x: Float, var y: Float, var z: Float, var halfW: Float, var height: Float) {
    var vx = 0f; var vy = 0f; var vz = 0f
    var yaw = 0f
    var onGround = false
    var inWater = false; var headInWater = false
    var fallSpeed = 0f
    var walkPhase = 0f
    var stepUp = 1.05f

    fun solidAt(w: World, bx: Int, by: Int, bz: Int): Boolean {
        val id = w.get(bx, by, bz)
        return id < 0 || B.solid[id] && !(doors && id == B.DOOR)
    }

    fun boxFree(w: World, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): Boolean {
        for (by in floor(y0).toInt()..floor(y1 - 0.001f).toInt()) for (bz in floor(z0).toInt()..floor(z1 - 0.001f).toInt()) for (bx in floor(x0).toInt()..floor(x1 - 0.001f).toInt())
            if (solidAt(w, bx, by, bz)) return false
        return true
    }

    /** Animals can't get over a fence (it stands half a block higher for them); you and your cats and dogs can. */
    var penned = false
    /** You walk round the furniture. (Jump, if you want to stand on the table.) */
    var rounds = false
    private fun clutter(w: World, px: Float, pz: Float): Boolean { val by = floor(y + 0.1f).toInt(); for (bz in floor(pz - halfW).toInt()..floor(pz + halfW - 0.001f).toInt()) for (bx in floor(px - halfW).toInt()..floor(px + halfW - 0.001f).toInt()) if (Indoors.furniture[w.get(bx, by, bz).coerceAtLeast(0) and 255]) return true; return false }
    /** People open doors. */
    var doors = false

    fun free(w: World, px: Float, py: Float, pz: Float): Boolean {
        if (!boxFree(w, px - halfW, py, pz - halfW, px + halfW, py + height, pz + halfW)) return false
        if (!penned) return true
        val by = floor(py + 0.001f).toInt() - 1; if (py - (by + 1) >= 0.5f) return true
        for (bz in floor(pz - halfW).toInt()..floor(pz + halfW - 0.001f).toInt()) for (bx in floor(px - halfW).toInt()..floor(px + halfW - 0.001f).toInt()) { val id = w.get(bx, by, bz); if (id == B.FENCE || id == B.GATE) return false }
        return true
    }

    /** Moves with collision. Returns true if blocked horizontally. */
    fun move(w: World, dt: Float): Boolean {
        val feet = w.get(floor(x).toInt(), floor(y + 0.1f).toInt(), floor(z).toInt())
        val mid = w.get(floor(x).toInt(), floor(y + height * 0.5f).toInt(), floor(z).toInt())
        inWater = feet >= 0 && B.wet[feet] || mid >= 0 && B.wet[mid]
        headInWater = w.get(floor(x).toInt(), floor(y + height - 0.15f).toInt(), floor(z).toInt()).let { it >= 0 && B.wet[it] }
        // vertical
        val ny = y + vy * dt
        if (free(w, x, ny, z)) { y = ny; onGround = false }
        else {
            if (vy < 0) {
                onGround = true; fallSpeed = -vy
                val snap = floor(ny) + 1f
                if (snap <= y + 0.001f && free(w, x, snap, z)) y = snap
            }
            vy = 0f
        }
        var blocked = false
        // horizontal, one axis at a time, with step-up
        val nx = x + vx * dt
        if (free(w, nx, y, z)) x = nx
        else if (onGround && vy <= 0 && !(rounds && clutter(w, nx, z)) && free(w, nx, y + stepUp, z) && free(w, x, y + stepUp, z)) { y += stepUp; x = nx }
        else { vx = 0f; blocked = true }
        val nz = z + vz * dt
        if (free(w, x, y, nz)) z = nz
        else if (onGround && vy <= 0 && !(rounds && clutter(w, x, nz)) && free(w, x, y + stepUp, nz) && free(w, x, y + stepUp, z)) { y += stepUp; z = nz }
        else { vz = 0f; blocked = true }
        return blocked
    }

    fun distTo(o: Body): Float { val dx = o.x - x; val dy = o.y - y; val dz = o.z - z; return sqrt(dx * dx + dy * dy + dz * dz) }
}

enum class MobType(val title: String, val hp: Int, val damage: Int, val speed: Float, val hostile: Boolean, val halfW: Float, val height: Float,
                   val neutral: Boolean = false, val skittish: Boolean = false, val flier: Boolean = false, val animal: Boolean = true, val person: Boolean = false, val boss: Boolean = false, val swimmer: Boolean = false) {
    MOSSBACK("Mossback", 22, 0, 2.6f, false, 0.45f, 1.1f, skittish = true),
    HOLLOW("Hollow", 30, 8, 3.1f, true, 0.3f, 1.9f, animal = false),
    CRAWLER("Crawler", 18, 6, 4.4f, true, 0.55f, 0.7f, animal = false),
    WARDEN("Sanctum Warden", 70, 13, 2.8f, true, 0.45f, 2.3f, animal = false),
    FROSTWOLF("Frostwolf", 26, 7, 4.6f, true, 0.4f, 0.9f),
    WISP("Wisp", 4, 0, 1.6f, false, 0.2f, 0.4f, flier = true, animal = false),
    RABBIT("Hare", 6, 0, 5.2f, false, 0.2f, 0.45f, skittish = true),
    BOAR("Boar", 30, 7, 4.0f, false, 0.4f, 0.85f, neutral = true),
    DUSKFOWL("Duskfowl", 8, 0, 3.0f, false, 0.22f, 0.6f, skittish = true),
    BEAR("Ashen Bear", 60, 12, 3.6f, false, 0.6f, 1.4f, neutral = true),
    ELK("Grayhorn Elk", 34, 0, 4.4f, false, 0.5f, 1.6f, skittish = true),
    SKINK("Duneskink", 10, 0, 4.8f, false, 0.28f, 0.35f, skittish = true),
    TOAD("Bog Toad", 8, 0, 2.2f, false, 0.25f, 0.4f),
    FOX("Ember Fox", 12, 0, 5.4f, false, 0.25f, 0.55f, skittish = true),
    MOTH("Lantern Moth", 6, 0, 2.0f, false, 0.25f, 0.4f, flier = true),
    RAM("Woolly Ram", 22, 6, 3.4f, false, 0.38f, 0.95f, neutral = true),
    CRAB("Shore Crab", 8, 3, 2.2f, false, 0.25f, 0.3f, neutral = true),
    OWL("Duskwing Owl", 8, 0, 3.2f, false, 0.2f, 0.45f, flier = true),
    NEWT("Ember Newt", 10, 0, 4.2f, false, 0.22f, 0.22f, skittish = true),
    SHAMBLER("Mirecap Shambler", 45, 9, 2.0f, false, 0.45f, 1.7f, neutral = true, animal = false),
    CINDER_HOUND("Cinder Hound", 34, 10, 5.0f, true, 0.35f, 0.8f, animal = false),
    SURVIVOR("Survivor", 80, 0, 3.4f, false, 0.3f, 1.8f, animal = false, person = true),
    PEDDLER("Peddler", 80, 0, 2.2f, false, 0.32f, 1.8f, animal = false, person = true),
    PILGRIM("Gray Pilgrim", 80, 0, 1.8f, false, 0.3f, 1.95f, animal = false, person = true),
    LAMPLIGHTER("The Lamplighter", 999, 0, 1.2f, false, 0.25f, 1.6f, flier = true, animal = false, person = true),
    CUTTER("Thread-Cutter", 42, 9, 3.9f, true, 0.3f, 1.8f, animal = false),
    BONEGUARD("Boneguard", 50, 10, 3.5f, true, 0.3f, 1.9f, animal = false),
    HOLLOW_KING("The Hollow King", 520, 16, 3.0f, true, 0.6f, 3.2f, animal = false, boss = true),
    BONE_MATRIARCH("Matriarch of Bone", 440, 13, 2.7f, true, 0.55f, 3.0f, animal = false, boss = true),
    THORN_MOTHER("The Thornmother", 480, 14, 2.4f, true, 0.7f, 2.6f, animal = false, boss = true),
    FISH("Silverfin", 4, 0, 2.6f, false, 0.25f, 0.25f, skittish = true, swimmer = true),
    TURTLE("Reed Turtle", 18, 0, 1.0f, false, 0.38f, 0.35f),
    HERON("Marsh Heron", 10, 0, 2.6f, false, 0.25f, 1.1f, skittish = true),
    CAT("Wild Cat", 16, 4, 5.0f, false, 0.22f, 0.45f, skittish = true),
    DOG("Stray Hound", 28, 6, 4.8f, false, 0.32f, 0.75f, neutral = true),
    STRIDER("Strider", 60, 0, 5.6f, false, 0.42f, 1.9f, skittish = true),
    RAVEN("Raven", 999, 0, 6f, false, 0.25f, 0.5f, flier = true, animal = false, person = true),
    // creatures of other worlds: their names and bodies come from the world itself
    GRAZER("Grazer", 26, 0, 3.0f, false, 0.4f, 1.0f, skittish = true),
    GLIDER("Glider", 8, 0, 2.4f, false, 0.25f, 0.4f, flier = true),
    STALKER("Stalker", 32, 8, 4.0f, true, 0.4f, 1.1f, animal = false),
    TITAN("Titan", 420, 13, 2.8f, true, 0.8f, 3.4f, animal = false, boss = true),
    OTTER("River Otter", 14, 0, 3.4f, false, 0.24f, 0.36f, skittish = true),
    // harder things, each with a trick to it
    RUST_KNIGHT("Rust Knight", 90, 13, 2.7f, true, 0.36f, 2.1f, animal = false),
    GRAVEMAW("Gravemaw", 140, 14, 3.6f, true, 0.6f, 1.5f, animal = false),
    HEXER("Loom Hexer", 58, 9, 3.0f, true, 0.3f, 1.9f, animal = false),
    SHADE("Shade", 46, 10, 4.9f, true, 0.3f, 1.9f, animal = false),
    DRAKE("Cinder Drake", 120, 11, 5f, true, 0.7f, 1.0f, animal = false),
    SOLDIER("Soldier", 80, 7, 3.7f, true, 0.3f, 1.8f, animal = false),
    COLOSSUS("Walking Hill", 7600, 18, 2.3f, true, 1.7f, 7.4f, animal = false, boss = true),
    ASHWYRM("Ashwyrm", 4600, 16, 6f, true, 1.5f, 2.2f, animal = false, boss = true),
    THUNDERHORN("Thunderhorn", 4200, 15, 3.4f, true, 1.5f, 3.6f, animal = false, boss = true),
    BROODMOTHER("Broodmother", 5000, 15, 3.6f, true, 1.7f, 2.9f, animal = false, boss = true),
    // what the Shear builds
    DRONE("Shear Drone", 34, 6, 7f, true, 0.35f, 0.6f, animal = false),
    TROOPER("Shear Trooper", 70, 8, 3.8f, true, 0.3f, 1.8f, animal = false),
    WALKER("Shear Walker", 4200, 17, 2.8f, true, 1.3f, 4.6f, animal = false, boss = true),
    // everything in the deep water, and there's a great deal of it: what each one is comes from its Fin
    SEALIFE("Something in the sea", 20, 0, 3f, false, 0.4f, 0.4f, swimmer = true),
    SEAHUNTER("Something with teeth", 90, 12, 5f, true, 0.6f, 0.8f, swimmer = true),
    DEEPKING("Something enormous", 3000, 18, 4f, true, 2f, 3f, animal = false, boss = true, swimmer = true),
    MERROW("Merrow", 400, 0, 2f, false, 0.4f, 1.8f, animal = false, person = true, swimmer = true),
    // every kind of place grows its own kind of trouble (see Nightfolk)
    SKITTERLING("Skitterling", 12, 5, 5.3f, true, 0.3f, 0.45f, animal = false),
    BLOATCAP("Bloatcap", 30, 14, 3.2f, true, 0.42f, 1.3f, animal = false),
    DROWNED("Drowned One", 54, 10, 3.7f, true, 0.32f, 1.8f, animal = false),
    DUNE_RIPPER("Dune Ripper", 74, 13, 6.4f, true, 0.6f, 1.5f, animal = false),
    RIMEWRAITH("Rimewraith", 56, 9, 2.9f, true, 0.32f, 2.0f, animal = false),
    GALESHRIEK("Galeshriek", 40, 9, 8f, true, 0.42f, 1.1f, animal = false),
    BRIARBACK("Briarback", 70, 10, 3.1f, true, 0.5f, 1.25f, animal = false),
    TROLL("Night Troll", 230, 19, 2.7f, true, 0.75f, 2.9f, animal = false),
    GRAVECALLER("Gravecaller", 50, 8, 2.9f, true, 0.3f, 1.95f, animal = false),
    BRUTE("Red Hood Brute", 120, 17, 3.1f, true, 0.45f, 2.2f, animal = false),
    FIREBRAND("Firebrand", 46, 9, 3.4f, true, 0.3f, 1.8f, animal = false),
    MIMIC("Mimic", 120, 16, 4.6f, true, 0.45f, 0.95f, animal = false),
    IMP("Magpie Imp", 44, 0, 6.4f, false, 0.26f, 0.85f, animal = false, skittish = true),
    GAZER("Lidless Eye", 66, 10, 2.6f, true, 0.45f, 1.1f, animal = false),
    // the ones with a name and a room of their own (see Guardians)
    CHANDLER("The Chandler", 520, 14, 2.6f, true, 0.5f, 2.8f, animal = false, boss = true),
    CANDLE("Black Candle", 34, 0, 0f, true, 0.3f, 1.5f, animal = false),
    TOLLER("The Tolling Knight", 620, 17, 2.4f, true, 0.6f, 3.0f, animal = false, boss = true),
    LOOMKEEPER("The Loomkeeper", 480, 13, 2.6f, true, 0.5f, 3.0f, animal = false, boss = true),
    SNIP("Snip", 300, 13, 4.4f, true, 0.4f, 2.3f, animal = false, boss = true),
    SEVER("Sever", 340, 16, 3.0f, true, 0.5f, 2.5f, animal = false, boss = true),
    UNRAVELED("The Unraveled", 720, 15, 4.2f, true, 0.35f, 1.8f, animal = false, boss = true),
    HUNTSMAN("The Pale Huntsman", 900, 19, 5.2f, true, 0.8f, 2.8f, animal = false, boss = true),
    SANDMAW("The Sandmaw", 3800, 19, 7f, true, 1.6f, 3.4f, animal = false, boss = true),
    GALLOWROOT("Gallowroot", 4400, 16, 2.4f, true, 1.5f, 7.2f, animal = false, boss = true),
    WINTER("Mother Winter", 4200, 15, 3.0f, true, 1.0f, 5.4f, animal = false, boss = true),
}

class Mob(val type: MobType, x: Float, y: Float, z: Float, val level: Int = 0, val champion: Boolean = false) : Body(x, y, z, type.halfW * (if (champion) 1.25f else 1f), type.height * (if (champion) 1.25f else 1f)) {
    val id = nextId++
    /** Somebody's army: they come in numbers, and it's the numbers that count. */
    private val ranks = type == MobType.SOLDIER || type == MobType.TROOPER || type == MobType.DRONE
    var maxHp = ((type.hp * (1f + level * (if (type.boss || ranks) 0.10f else 0.22f)) + level * 11) * (if (champion) 3 else 1) * (if (type.hostile) hpMul else 1f)).toInt().coerceAtLeast(1)
    init { doors = type.person }
    var npc: Npc? = null
    /** What kind of sea creature it is, how many of them are swimming as one, and how far it's leaning into a turn. */
    var fin: Fin? = null; var shoal = 1; var bank = 0f
    var little: Little? = null
    /** In a battle: 1 on your side, 2 against you, 3 on their way home. Whose colors, a helmet or not, and how hard they hit. */
    /** This one felled you once. */
    var grudge = false
    /** Winding up for a blow, whether it's this one's turn to come at you, and which way round it goes while it waits. */
    var windT = 0f; var turn = true; private var round = if (Random.nextBoolean()) 1f else -1f; private var roundT = 0f
    /** Down in the ground, or passing for a bush: nothing can be done to it, and there's nothing to see. */
    var hid = false
    /** How it goes about things, where there's more than one way; and two things it's keeping count of. */
    var way = 0; var memo = 0f; var memo2 = 0f
    private val swing = when (type) { MobType.SKITTERLING, MobType.CRAWLER, MobType.FROSTWOLF, MobType.CINDER_HOUND, MobType.SNIP, MobType.CRAB -> 0.34f; MobType.BEAR, MobType.WARDEN, MobType.RUST_KNIGHT, MobType.BRUTE, MobType.GRAVEMAW, MobType.TITAN, MobType.SEVER -> 0.66f; MobType.TROLL, MobType.TOLLER, MobType.COLOSSUS -> 0.8f; else -> 0.48f }
    var side = 0; var coat = -1L; var helm = false; var power = 0f
    /** Which of the peoples of the sky it's one of, when it's in arms. */
    var kin: com.spyderrex.sigilwild.engine.Race? = null
    /** Somebody other than you that it's fighting. */
    var target: Mob? = null; var pickT = 0f
    /** The big ones' tricks: what it's about to do, and for how long it's doing it. */
    var stun = 0f; var tele = 0f; var act = 0; var dashT = 0f; var dashA = 0f; var leap = 0f; var orbit = 0f; var mark = 0; var calls = 0; var shots = 0; var tramT = 0f
    /** Someone who has noticed you want to talk stands still for a moment. */
    var attend = 0f
    /** How long you've been looking at them without a word. After a while they get on with what they were doing, and stop noticing for a bit (below zero). */
    var heed = 0f
    var goalX = 0f; var goalZ = 0f; var hasGoal = false; var goalR = 1.6f; var allyCd = 0f
    var barkT = 0f
    var raider = false; var archer = false; var quarry = 0L
    var skillA = 3f; var skillB = 6f; var slamT = -1f
    var homeX = 0f; var homeZ = 0f
    // pets
    var tame = false; var sitting = false; var petName = ""; var petCd = 0f
    /** Riding along: on your shoulder (1) or in the boat (2 and up). */
    var perch = 0
    /** Staying where they are for a while (1 standing, 2 sitting), and facing where; and too busy, for so long, to be sent anywhere else. */
    var rest = 0; var restYaw = 0f; var busy = 0f
    /** What they've got in their hand (a hammer, an axe, a pick, a hoe), and what's on their shoulder (wood, stone, a bundle). */
    var tool = 0; var load = 0
    /** Which way you were going when they last fell in beside you. */
    var heel = 0f
    /** The leap up onto your shoulder: 1 as it starts, 0 when it lands. */
    var hop = 0f; var hopX = 0f; var hopY = 0f; var hopZ = 0f
    var young = false
    /** How tall for their kind: children grow. */
    var build = 1f
    /** Who it runs from (you, unless it's something with teeth), who it hunts, and who it keeps close to: a mother, or the head of the herd. */
    var scare: Mob? = null; var prey: Mob? = null; var fed = 0f; var leader: Mob? = null; var wasWet = false
    /** Set down somewhere new: forget the way it was going. */
    fun settle() { path = null; noWay = 0f; blind = false; pathT = 0f; lookT = 0f; stuckT = 0f; climbT = 0f; shoreP = null; shoreT = 0f; sip = null; hasGoal = false }
    /** Farm animals are yours but stay where you leave them, unless you lead them with food. */
    val herd get() = tame && (type == MobType.RAM || type == MobType.DUSKFOWL)

    // what it makes of the ground, and of you
    val wade = Sense.wade(type); val tallBody = type.height > 1f
    /** Watches its step: everything but a foe that has seen you. */
    val careful get() = !(type.hostile && aggro)
    var veer = if (Random.nextBoolean()) 1f else -1f
    private var steerT = 0f; private var steerWant = 0f; private var steerOut = 0f
    private var path: FloatArray? = null; private var pathI = 0; private var pathT = 0f; private var pathGX = 0f; private var pathGZ = 0f
    private var lookT = Random.nextFloat() * 0.3f; private var straight = true
    /** How long it has wanted to go somewhere and found no way. */
    var noWay = 0f; private var blind = false
    /** For your people: how many times in a row they couldn't get where they were going, and how long they've been under the ground. */
    var lost = 0; var below = 0f
    private var stuckT = 0f; private var climbT = 0f; private var caughtT = Random.nextFloat(); private var shoreT = 0f; private var shoreP: FloatArray? = null
    /** Holding its favorite food out to it? The game sets this. */
    var bait = false
    /** How interested it is in you (0 to 1), how much breath it has left to run (0 to 1), and how far it trusts you (tame at 1). */
    var lure = 0f; var wind = 1f; var spent = false; var trust = 0f
    /** A while after a meal nothing you do frightens it. */
    var calmT = 0f; var eatT = 0f
    private var lureP = 0f; private var sip: FloatArray? = null; private var sipT = 0f; private var graze = false
    /** Head down, drinking or grazing (0 to 1). */
    var dip = 0f
    val mood: String get() = when { flee > 0f && spent -> "tired out"; flee > 0f -> "running"; spent -> "out of breath"; calmT > 0f && trust > 0f -> "content"; lure > 0.35f -> "coming closer"; lure > 0.05f -> "curious"; type.skittish -> "wary"; else -> "watching you" }
    var burned = 0f; var slowT = 0f; var bleedT = 0f; var dotAcc = 0f
    /** What spells have left on it, if anything. */
    @JvmField var hex: Hex? = null
    var epithet: String? = null
    var genome: Genome? = null
    val title: String get() = epithet ?: npc?.name ?: (if (tame) petName else baseTitle)
    private val baseTitle: String = if (champion) CHAMPION_NAMES[Math.floorMod(id * 7 + level, CHAMPION_NAMES.size)] + " " + type.title else type.title
    var hp = maxHp
    var attackCd = 0f
    var hurt = 0f
    var dead = false
    var deathT = 0f
    var wanderYaw = 0f; var wanderT = 0f
    var flee = 0f
    var hoverPhase = Random.nextFloat() * 6f
    var aggro = false
    var attackAnim = 0f

    companion object {
        /** How hard this world pulls. */
        var grav = 1f
        var nextId = 1
        @Volatile var tracker = false
        @Volatile var hpMul = 1f
        @Volatile var dmgMul = 1f
        /** How long they take to swing, and how far they see: set by the difficulty. */
        @Volatile var tellMul = 1f
        @Volatile var eyeMul = 1f
        @Volatile var stealth = 1f
        private val GRAZES = BooleanArray(MobType.entries.size) { MobType.entries[it] in setOf(MobType.RAM, MobType.ELK, MobType.MOSSBACK, MobType.RABBIT, MobType.BOAR, MobType.STRIDER, MobType.GRAZER, MobType.DUSKFOWL) }
        val CHAMPION_NAMES = listOf("Dread", "Ancient", "Grim", "Blighted", "Ravenous", "Thrice-Woken", "Hollow-Crowned", "Feral", "Ashen", "Wailing")
    }

    /** Which way to go to get to a place: straight if nothing's in the way, else around. NaN when there's no way it would take. */
    private fun toward(w: World, gx: Float, gz: Float, dt: Float): Float {
        pathT -= dt; lookT -= dt
        val direct = atan2(gz - z, gx - x)
        path?.let { p ->
            if ((gx - pathGX) * (gx - pathGX) + (gz - pathGZ) * (gz - pathGZ) > 7f && pathT <= 0f) { path = null; lookT = 0f; return@let }
            while (pathI < p.size / 2) { val ax = p[pathI * 2] - x; val az = p[pathI * 2 + 1] - z; if (ax * ax + az * az < 0.3f) pathI++ else break }
            if (pathI >= p.size / 2) { path = null; lookT = 0f }
            else {
                if (lookT <= 0f) { lookT = 0.4f; if (Sense.open(w, this, gx, gz)) { path = null; straight = true; noWay = 0f; return direct } }
                return atan2(p[pathI * 2 + 1] - z, p[pathI * 2] - x)
            }
        }
        if (lookT <= 0f) { lookT = 0.25f + Random.nextFloat() * 0.1f; straight = Sense.open(w, this, gx, gz) }
        if (straight) { noWay = 0f; blind = false; return direct }
        if (pathT <= 0f && Sense.tokens > 0) {
            Sense.tokens--; pathT = if (blind) 2f else 1.1f
            val q = Sense.find(w, this, gx, gz)
            blind = !Sense.reached && Sense.gained < 1.5f
            if (q != null && !blind) { path = q; pathI = 0; pathGX = gx; pathGZ = gz; noWay = 0f; lookT = 0.4f; return atan2(q[1] - z, q[0] - x) }
        }
        noWay += dt
        return if (blind) Float.NaN else direct
    }

    /** One step of legs or paddling. [wantX], [wantZ]: which way and how keenly. [sure]: already on a path that avoids trouble. */
    private fun go(w: World, wx: Float, wz: Float, speed0: Float, dt: Float, purpose: Boolean, sure: Boolean, reach: Float, shy: Float = Float.NaN): Boolean {
        var wantX = wx; var wantZ = wz; var speed = speed0
        val mag = sqrt(wantX * wantX + wantZ * wantZ)
        if (mag > 0.01f && !sure && !inWater && climbT <= 0f) {
            val a0 = atan2(wantZ, wantX)
            steerT -= dt
            if (steerT <= 0f || abs(Sense.turn(steerWant, a0)) > 0.5f) { steerT = 0.1f + Random.nextFloat() * 0.06f; steerWant = a0; steerOut = Sense.steer(w, this, a0, reach, purpose, shy) }
            if (steerOut.isNaN()) { wantX = 0f; wantZ = 0f } else { val a = a0 + Sense.turn(steerWant, steerOut); wantX = cos(a) * mag; wantZ = sin(a) * mag }
        }
        if (inWater) speed *= when (wade) { Wade.LOVES -> if (type == MobType.TURTLE) 1.7f else 1.2f; Wade.SWIM -> if (onGround) 0.75f else 0.62f; else -> if (onGround && wade == Wade.SHALLOWS) 0.8f else 0.75f }
        val accel = if (onGround || climbT > 0f) 10f else if (inWater) 5f else 3f
        vx += (wantX * speed - vx) * (accel * dt).coerceAtMost(1f)
        vz += (wantZ * speed - vz) * (accel * dt).coerceAtMost(1f)
        // never a step too far: look at the very next bit of ground
        if (!inWater && careful && climbT <= 0f) {
            val sp = sqrt(vx * vx + vz * vz)
            if (sp > 0.3f) {
                val k = 0.22f + sp * 0.07f; val bx = floor(x + vx / sp * k).toInt(); val bz = floor(z + vz / sp * k).toInt()
                if (bx != floor(x).toInt() || bz != floor(z).toInt()) {
                    val g = Sense.probe(w, bx, bz, floor(y + 0.1f).toInt(), this)
                    if (g == Sense.BURN || g == Sense.DROP && onGround || (g == Sense.WET || g == Sense.SHALLOW) && (wade == Wade.AVOID || g == Sense.WET && wade == Wade.SHALLOWS || !purpose && wade == Wade.SWIM)) { vx = 0f; vz = 0f; steerT = 0f }
                }
            }
        }
        if (inWater && climbT > 0f && vy > 3.6f) vy -= 26f * dt * grav
        else if (inWater) {
            // ride at the surface
            var top = floor(y + 0.1f).toInt(); val bx = floor(x).toInt(); val bz = floor(z).toInt(); var k = 0
            while (k++ < 14 && w.get(bx, top, bz).let { it >= 0 && B.wet[it] }) top++
            val ride = top - height * Sense.draft(type)
            vy += (((ride - y) * 5f).coerceIn(-2.5f, 3.4f) - vy) * (dt * 7f).coerceAtMost(1f)
        } else vy -= 26f * dt * grav
        val blocked = move(w, dt)
        if (blocked && mag > 0.01f) {
            if (inWater) {
                // up and out: just enough of a leap for the bank in front
                climbT += dt; val a = atan2(wantZ, wantX); val bx = floor(x + cos(a) * (halfW + 0.35f)).toInt(); val bz = floor(z + sin(a) * (halfW + 0.35f)).toInt(); val top = Sense.level(w, this)
                var h = 0; while (h < 4 && solidAt(w, bx, top + h, bz)) h++
                vy = sqrt(52f * grav * (top + h.coerceAtLeast(1) + 0.3f - y).coerceIn(1.2f, 5f))
            }
            else if (onGround) vy = 8.5f
        }
        if (onGround && !inWater) climbT = 0f
        val sp = sqrt(vx * vx + vz * vz)
        if (mag > 0.2f && sp < speed * mag * 0.2f) stuckT += dt else stuckT = (stuckT - dt * 2f).coerceAtLeast(0f)
        if (stuckT > 1.3f) { stuckT = 0f; path = null; straight = false; lookT = 1.2f; pathT = 0f; veer = -veer; wanderT = 0f; steerT = 0f }
        walkPhase += (if (inWater && !onGround) max(sp, 1.2f) else sp) * dt * 3f
        return blocked
    }

    /** In water it doesn't belong in: which way to the nearest place to climb out. */
    private fun ashore(w: World, dt: Float): Float {
        shoreT -= dt
        val s0 = shoreP
        if (shoreT <= 0f || s0 == null) { shoreT = 2.5f; shoreP = Sense.shore(w, this) }
        val s = shoreP ?: return wanderYaw.let { if (it.isNaN()) yaw else it }
        return atan2(s[1] - z, s[0] - x)
    }

    /** A tame animal: follows you (or sits where you told it), and goes where the game sends it to fight. */
    private fun petThink(w: World, p: Body, dt: Float, dist: Float, dx: Float, dz: Float, speed0: Float): Int {
        var wantX = 0f; var wantZ = 0f; var speed = speed0; var sure = false; var purpose = true
        val dry = wade == Wade.AVOID || sitting && wade != Wade.LOVES
        if ((inWater || climbT > 0f) && (dry || !hasGoal && dist < 4f && wade != Wade.LOVES && !p.inWater)) { val a = ashore(w, dt); wantX = cos(a); wantZ = sin(a) }
        else if (hasGoal) {
            val gx = goalX - x; val gz = goalZ - z; val gd = sqrt(gx * gx + gz * gz)
            if (gd > 1.2f) { val a = toward(w, goalX, goalZ, dt); if (!a.isNaN()) { wantX = cos(a); wantZ = sin(a); speed *= 1.2f; sure = path != null } }
        } else if (!sitting && dist > 3.2f) {
            val a = toward(w, p.x, p.z, dt)
            if (!a.isNaN()) { wantX = cos(a); wantZ = sin(a); sure = path != null; if (dist > 7f) speed *= 1.5f }
        } else if (!sitting) {
            noWay = 0f; path = null; purpose = false
            wanderT -= dt
            if (wanderT <= 0) { wanderT = 2f + Random.nextFloat() * 3f; wanderYaw = if (Random.nextFloat() < 0.6f) Float.NaN else Random.nextFloat() * 6.283f }
            if (!wanderYaw.isNaN()) { wantX = cos(wanderYaw) * 0.3f; wantZ = sin(wanderYaw) * 0.3f }
        }
        go(w, wantX, wantZ, speed, dt, purpose, sure, 1.7f)
        dip += ((if (eatT > 0f) 1f else 0f) - dip) * (dt * 6f).coerceAtMost(1f)
        val sp = sqrt(vx * vx + vz * vz)
        if (sp > 0.25f) yaw = atan2(vz, vx) else if (sitting || dist < 3.2f || noWay > 0.5f) yaw = atan2(dz, dx)
        return 0
    }

    val damage get() = ((type.damage * (1f + level * (if (type.boss || ranks) 0.05f else 0.09f)) + level * (if (ranks) 0.8f else if (type.boss) 1.2f else 2f)) * (if (champion) 1.5f else 1f) * dmgMul).toInt().coerceAtLeast(1)

    /** One AI + physics step. Returns damage dealt to the player this step. */
    fun think(w: World, p: Body, dt: Float, daylight: Float, rnd: Random, wardActive: Boolean, wardX: Float, wardZ: Float, wardR: Float = 6f): Int {
        if (dead) { deathT += dt; return 0 }
        if (perch > 0) { hurt -= dt; petCd -= dt; return 0 }
        penned = type.animal && !(tame && !herd)
        // caught inside something (a wall raised around it, say): step out into the open
        caughtT -= dt
        if (caughtT <= 0f && !type.flier && !type.swimmer) {
            caughtT = 0.6f
            if (!free(w, x, y + 0.02f, z) && w.ready(floor(x).toInt(), floor(z).toInt())) { penned = false; if (!free(w, x, y + 0.02f, z)) { val s = Sense.dry(w, this, x, y, z); if (free(w, s[0], s[1], s[2])) { x = s[0]; y = s[1]; z = s[2]; vx = 0f; vy = 0f; vz = 0f; settle() } } }
        }
        if (penned && !free(w, x, y, z)) penned = false
        calmT -= dt; eatT -= dt
        attackCd -= dt; hurt -= dt; flee -= dt; attackAnim = (attackAnim - dt * 3f).coerceAtLeast(0f); slowT -= dt
        var dealt = 0
        val dx = p.x - x; val dz = p.z - z
        val dist = sqrt(dx * dx + dz * dz)
        var wantX = 0f; var wantZ = 0f; var speed = type.speed * (if (slowT > 0f) 0.45f else 1f) * (if (champion) 1.1f else 1f)
        if (type == MobType.RAVEN) {
            // it comes to you and waits, wingbeat by wingbeat, just out of arm's reach
            hoverPhase += dt
            val tx = p.x + cos(p.yaw + 0.5f) * 2.4f; val tz = p.z + sin(p.yaw + 0.5f) * 2.4f; val ty = p.y + 1.5f + sin(hoverPhase * 3f) * 0.15f
            val k = (dt * 1.6f).coerceAtMost(1f)
            x += (tx - x) * k; z += (tz - z) * k; y += (ty - y) * k
            yaw = atan2(dz, dx); return 0
        }
        if (type.flier) {
            // drift, bob, flee a little when the player is close
            wanderT -= dt
            if (wanderT <= 0) { wanderYaw = rnd.nextFloat() * 6.283f; wanderT = 2f + rnd.nextFloat() * 3f }
            val away = if (dist < 4f && type != MobType.LAMPLIGHTER) 1f else 0f
            if (type == MobType.LAMPLIGHTER && dist < 6f) { wantX = 0f; wanderYaw = atan2(dz, dx) }
            wantX = cos(wanderYaw) - dx / (dist + 0.01f) * away * 2f; wantZ = sin(wanderYaw) - dz / (dist + 0.01f) * away * 2f
            hoverPhase += dt
            val fx = floor(x).toInt(); val fz = floor(z).toInt(); var ground = maxOf(w.surfaceY(fx, fz), w.waterY(fx, fz))
            // under a roof, the ground's whatever is below it, not what's on top of the hill
            if (y < ground - 1f) { var q = floor(y).toInt(); while (q > 1 && !B.solid[w.get(fx, q, fz).coerceAtLeast(0)]) q--; ground = q }
            vy = ((ground + 2.2f + sin(hoverPhase * 1.3f) * 0.6f) - y) * 2f
            vx = wantX * speed; vz = wantZ * speed
            // fly: no collision with plants, simple solid test
            val nx = x + vx * dt; val nz = z + vz * dt; val ny = y + vy * dt
            if (free(w, nx, ny, nz)) { x = nx; y = ny; z = nz }
            yaw = atan2(vz, vx)
            return 0
        }
        if (type.swimmer) {
            // fish keep to the water: wander, dart away from you, never leave it
            val bx = floor(x).toInt(); val bz = floor(z).toInt()
            var top = -1
            for (dy in 2 downTo -4) { val yy = floor(y).toInt() + dy; if (w.get(bx, yy, bz) == B.WATER && w.get(bx, yy + 1, bz) != B.WATER) { top = yy; break } }
            wanderT -= dt
            if (wanderT <= 0) { wanderYaw = rnd.nextFloat() * 6.283f; wanderT = 1.5f + rnd.nextFloat() * 3f }
            var sp = speed * 0.5f
            if (dist < 3.5f) { wanderYaw = atan2(-dz, -dx); sp = speed * 1.5f }
            val nx = x + cos(wanderYaw) * sp * dt; val nz = z + sin(wanderYaw) * sp * dt
            if (w.get(floor(nx).toInt(), floor(y).toInt(), floor(nz).toInt()) == B.WATER) { x = nx; z = nz } else wanderT = 0f
            if (top >= 0) y += ((top + 0.35f + sin(hoverPhase) * 0.15f) - y) * (dt * 2f).coerceAtMost(1f)
            else { vy -= 20f * dt; y += vy * dt; hp -= if (rnd.nextFloat() < dt) 1 else 0; if (hp <= 0) dead = true }
            hoverPhase += dt * 2f
            yaw = wanderYaw; walkPhase += sp * dt * 6f
            return 0
        }
        if (tame && !herd) return petThink(w, p, dt, dist, dx, dz, speed)
        var sure = false; var shy = Float.NaN; var purpose = false; var face = Float.NaN
        // bears grow angry when you come too close
        if (type == MobType.BEAR && dist < 4.5f) aggro = true
        // skittish animals bolt when you rush them: slower, or with their food held out, you can get close
        val ps = p.vx * p.vx + p.vz * p.vz
        if (type.skittish && !tame && calmT <= 0f && dist < (if (bait) 4.4f else if (tracker) 4.5f else 7f) && ps > (if (bait) 28f else if (tracker) 22f else 12f)) { flee = maxOf(flee, if (bait) 1.5f else 2.5f); lure = 0f; scare = null }
        if (flee <= 0f) scare = null
        fed -= dt; prey?.let { q -> if (q.dead || q.tame || flee > 0f || lure > 0f || (q.x - x) * (q.x - x) + (q.z - z) * (q.z - z) > 400f || q.inWater) prey = null }
        // nothing can run forever
        if (flee > 0f && !tame) { wind = (wind - dt / (if (type == MobType.CAT || type == MobType.STRIDER || type == MobType.OTTER) 4.2f else 9f)).coerceAtLeast(0f); if (wind <= 0f) spent = true }
        else { wind = (wind + dt / 9f).coerceAtMost(1f); if (wind > 0.55f) spent = false }
        if (bait && flee <= 0f && !aggro && dist < 14f && abs(p.y - y) < 6f) lure = (lure + dt * (if (calmT > 0f || herd) 1.2f else if (ps < 1f) 0.45f else if (ps < 8f) 0.28f else 0.12f)).coerceAtMost(1f)
        else lure = (lure - dt * 0.2f).coerceAtLeast(0f)
        if (type.hostile || (type.neutral && aggro)) {
            val sees = type.hostile && target == null && dist < (if (daylight < 0.3f) 22f else 14f) * stealth * eyeMul && abs(p.y - y) < 8f
            if (sees) aggro = true
            if (dist > 40f) aggro = false
            if (wardActive) {
                val wdx = x - wardX; val wdz = z - wardZ
                val wd = sqrt(wdx * wdx + wdz * wdz)
                if (wd < wardR) { aggro = false; wantX = wdx / (wd + 0.01f); wantZ = wdz / (wd + 0.01f); speed *= 1.3f }
            }
            if (stun > 0f) { windT = 0f; wantX = 0.001f; speed = 0f }
            else if (aggro && wantX == 0f && wantZ == 0f) {
                val reach = 1.2f + halfW; val level = abs(p.y - y) < 1.8f + (if (champion) 0.5f else 0f); val ux = dx / (dist + 0.01f); val uz = dz / (dist + 0.01f)
                if (windT > 0f) {
                    // the arm goes back, and you've got that long to be somewhere else
                    val whole = swing * tellMul; windT -= dt; attackAnim = (1f - windT / whole).coerceIn(0f, 1f); wantX = 0.001f; speed = 0f; face = atan2(dz, dx)
                    if (windT <= 0f) { attackAnim = 1f; attackCd = 0.75f + 0.35f * tellMul; if (dist < reach + 0.5f && level) dealt = damage }
                } else if (!turn && dist < 4.6f) {
                    // not its turn: it goes round you, and waits for you to look the other way
                    roundT -= dt; if (roundT <= 0f) { roundT = 1.2f + rnd.nextFloat() * 1.8f; if (rnd.nextFloat() < 0.4f) round = -round }
                    val k = if (dist < 2.7f) -0.75f else if (dist > 3.8f) 0.55f else 0f; wantX = ux * k - uz * round * 0.62f; wantZ = uz * k + ux * round * 0.62f; face = atan2(dz, dx); speed *= 0.8f
                } else {
                    wantX = ux; wantZ = uz
                    if (dist < reach && level) { wantX = 0f; wantZ = 0f; face = atan2(dz, dx); if (attackCd <= 0f && type.damage > 0 && type != MobType.BLOATCAP && type != MobType.GAZER) windT = swing * tellMul }
                }
            } else windT = 0f
        } else if (flee > 0f) {
            val s = scare; val ex = if (s != null) s.x - x else dx; val ez = if (s != null) s.z - z else dz; val ed = sqrt(ex * ex + ez * ez) + 0.01f
            wantX = -ex / ed; wantZ = -ez / ed; speed *= if (spent) 0.72f else 1.6f; shy = atan2(ez, ex)
        } else if (eatT > 0f) face = if (tame || trust > 0f) atan2(dz, dx) else yaw
        else if (prey != null) {
            // the hunt
            val q = prey!!; val qx = q.x - x; val qz = q.z - z; val qd = sqrt(qx * qx + qz * qz)
            if (qd < 0.75f + halfW && abs(q.y - y) < 1.2f) { q.dead = true; q.hp = 0; prey = null; fed = 240f; eatT = 7f; attackAnim = 1f }
            else { val a = toward(w, q.x, q.z, dt); if (a.isNaN()) prey = null else { wantX = cos(a); wantZ = sin(a); sure = path != null; speed *= if (qd < 5f) 1.5f else 1.15f } }
        }
        else if (lure > 0f && bait) {
            // it watches you, then comes a few steps, and a few steps more
            face = atan2(dz, dx); lureP += dt
            val near = if (herd) 1.9f else 2.3f
            if (lure > 0.35f && dist > near && (dist > 6f && (herd || ps > 1f) || lureP % 2.4f < 1.5f)) {
                // to your side, where you can see it, not behind your back
                val a = toward(w, p.x - sin(p.yaw) * 1.1f, p.z + cos(p.yaw) * 1.1f, dt); purpose = false
                if (!a.isNaN()) { val k = if (dist > 5f && (herd || ps > 1f)) 1.15f else if (herd) 0.7f else 0.45f; wantX = cos(a) * k; wantZ = sin(a) * k; face = Float.NaN; sure = path != null }
            }
            if (herd) { homeX = x; homeZ = z }
        }
        // people with somewhere to be
        if (hasGoal && (!type.hostile || (raider && !aggro))) {
            val gx = goalX - x; val gz = goalZ - z; val gd = sqrt(gx * gx + gz * gz)
            purpose = true
            if (gd > goalR) {
                var a = toward(w, goalX, goalZ, dt); if (a.isNaN() && type.hostile) a = atan2(gz, gx)
                if (a.isNaN()) { wantX = 0f; wantZ = 0f } else { wantX = cos(a); wantZ = sin(a); sure = path != null; if (npc?.following == true) speed *= if (gd > 11f) 2.6f else if (gd > 4.5f) 2f else 1.25f else if (gd > 6f) speed *= 1.5f }
            } else { wantX = 0f; wantZ = 0f; noWay = 0f; lost = 0; path = null; if (inWater || climbT > 0f) hasGoal = false }      // there, but wet: out you come
        }
        if (attend > 0f) attend -= dt
        if (heed < 0f) heed = min(0f, heed + dt) else if (attend <= 0f && heed > 0f) heed = max(0f, heed - dt)
        val still = rest != 0 && !hasGoal && !inWater
        if (still && (rest == 2 || attend <= 0f)) { wantX = 0f; wantZ = 0f; yaw = restYaw }
        else if (type.person && (attend > 0f || !hasGoal) && (if (attend > 0f) 6.5f else 3.5f) > dist) { wantX = 0f; wantZ = 0f; yaw = atan2(dz, dx) }   // stop and face you when you come close
        val wetFeet = (inWater || climbT > 0f) && wade != Wade.LOVES && !(wade == Wade.SHALLOWS && onGround) && !(wade == Wade.SWIM && (aggro || hasGoal && (wantX != 0f || wantZ != 0f))) && !(type.hostile && aggro) && !(npc?.following == true && p.inWater)
        if (wetFeet) { val a = ashore(w, dt); wantX = cos(a); wantZ = sin(a); sip = null; purpose = true }
        else if (!still && wantX == 0f && wantZ == 0f && face.isNaN() && !aggro && !(type.person && (hasGoal || attend > 0f || dist < 3.5f))) {
            wanderT -= dt
            val sp0 = sip
            if (sipT > 0f) { sipT -= dt; sp0?.let { yaw = it[2] }; if (sipT <= 0f) { sip = null; wanderT = 0f } }
            else if (sp0 != null && wanderT > 0f) {
                // down to the water's edge for a drink
                if ((sp0[0] - x) * (sp0[0] - x) + (sp0[1] - z) * (sp0[1] - z) < 0.35f) sipT = if (wade == Wade.LOVES) 0.1f else 3f + rnd.nextFloat() * 3f
                else { val a = toward(w, sp0[0], sp0[1], dt); if (a.isNaN()) sip = null else { wantX = cos(a) * 0.5f; wantZ = sin(a) * 0.5f; sure = path != null } }
            } else {
                if (wanderT <= 0) {
                    wanderT = 2f + rnd.nextFloat() * 4f; wanderYaw = if (rnd.nextFloat() < 0.4f) Float.NaN else rnd.nextFloat() * 6.283f; sip = null; graze = rnd.nextFloat() < 0.6f
                    val l = leader?.takeIf { !it.dead }; if (l == null) leader = null
                    if (l != null && (l.x - x) * (l.x - x) + (l.z - z) * (l.z - z) > (if (young) 2.6f else 20f)) { wanderYaw = atan2(l.z - z, l.x - x) + (rnd.nextFloat() - 0.5f) * 0.5f; wanderT = if (young) 0.5f else 1.5f }
                    else if (herd && (x - homeX) * (x - homeX) + (z - homeZ) * (z - homeZ) > 64f) wanderYaw = atan2(homeZ - z, homeX - x)
                    else if (type.animal && !type.hostile && !inWater && rnd.nextFloat() < (if (wade == Wade.LOVES) 0.35f else 0.1f)) { val s = Sense.drink(w, this, rnd); if (s != null) { if (wade == Wade.LOVES) wanderYaw = s[2] else { sip = s; wanderT = 14f; path = null } } }
                }
                if (!wanderYaw.isNaN() && sip == null) { val k = if (young && leader != null) 0.8f else 0.5f; wantX = cos(wanderYaw) * k; wantZ = sin(wanderYaw) * k }
            }
        } else if (flee > 0f || aggro) { sip = null; sipT = 0f }
        val calm = !purpose && flee <= 0f
        go(w, wantX, wantZ, speed, dt, purpose || flee > 0f || aggro, sure, if (flee > 0f) 3.9f else if (calm) 1.7f else 2.3f, shy)
        if (calm && steerOut.isNaN() && sip == null && wantX != 0f) wanderT = 0f      // the edge of something: think again
        val sp = sqrt(vx * vx + vz * vz)
        if (sp > 0.25f) yaw = atan2(vz, vx) else if (!face.isNaN()) yaw = face
        val low = sipT > 0f && wade != Wade.LOVES || eatT > 0f || graze && sp < 0.2f && wanderYaw.isNaN() && GRAZES[type.ordinal] && flee <= 0f && lure <= 0f && !inWater
        dip += ((if (low) 1f else 0f) - dip) * (dt * 5f).coerceAtMost(1f)
        allyCd -= dt; barkT -= dt
        // hollows burn away in sunlight on the surface
        if (type == MobType.HOLLOW && quarry != Tutor.SMOKE && !champion && daylight > 0.6f && y >= w.surfaceY(floor(x).toInt(), floor(z).toInt())) { hp -= (dt * 12).toInt().coerceAtLeast(if (rnd.nextFloat() < dt * 12) 1 else 0) ; if (hp <= 0) dead = true }
        return dealt
    }
}
