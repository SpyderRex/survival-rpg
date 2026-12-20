package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Atlas
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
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
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Touch input, written by the UI thread and read by the game thread. */
class Input {
    @Volatile var moveX = 0f
    @Volatile var moveY = 0f
    @Volatile var jump = false
    @Volatile var attack = false
    private var lx = 0f; private var ly = 0f
    @Synchronized fun look(dx: Float, dy: Float) { lx += dx; ly += dy }
    @Synchronized fun takeLook(): Pair<Float, Float> { val r = lx to ly; lx = 0f; ly = 0f; return r }
    val taps = ConcurrentLinkedQueue<String>()
}

class Projectile(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val damage: Int, val color: Long, val arrow: Boolean = false) { var life = 2.5f; var dead = false }
class Particle(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, var life: Float, val color: Int, val size: Float, val gravity: Float = 9f, val glow: Boolean = false) { val maxLife = life }
class Glow(val x: Float, val y: Float, val z: Float, var life: Float, val r: Float, val g: Float, val b: Float, val radius: Float)
class Message(val text: String, val at: Long)

/** Everything the HUD needs, captured once per frame. */
class Hud(
    val hp: Int, val maxHp: Int, val hunger: Int, val thirst: Int, val warmth: Int, val mana: Int, val maxMana: Int, val air: Float,
    val timeText: String, val place: String, val target: String, val mining: Float,
    val selected: Int, val spell: Sigil?, val spellReady: Float, val dead: Boolean, val loading: Boolean,
    val sight: String?, val chart: String?, val level: Int, val xpFrac: Float, val underwater: Boolean, val daylight: Float,
    val messages: List<String>, val coords: String,
    val quest: String?, val questGoal: String?, val questPointer: String?, val tasks: List<String>,
)

class Game(val seed: Int) {
    val world = World(seed)
    val rnd = Random(seed * 31 + 7)
    val input = Input()
    private val actions = ConcurrentLinkedQueue<(Game) -> Unit>()
    fun post(a: (Game) -> Unit) { actions.add(a) }

    // ---- player
    val player = Body(0.5f, 60f, 0.5f, 0.3f, 1.8f)
    var hp = 100f; var hunger = 100f; var thirst = 100f; var warmth = 100f; var mana = 40f; var air = 10f
    var level = 1; var xp = 0
    val maxHp get() = 100 + (level - 1) * 5
    val maxMana get() = 40 + (level - 1) * 8
    val inv = Inventory(32)
    var armor = 0                  // item id worn
    @Volatile var selected = 0
    var spawnX = 0f; var spawnY = 60f; var spawnZ = 0f
    @Volatile var dead = false
    var deathTimer = 0f
    val ranks = IntArray(Sigil.entries.size)       // 0 = unknown
    @Volatile var spell = -1
    var spellCd = 0f
    var wispT = 0f; var wardT = 0f; var wardX = 0f; var wardZ = 0f; var sightT = 0f
    var sightText: String? = null
    var slowT = 0f
    var eatCd = 0f

    // ---- camera
    var camYaw = 0f; var camPitch = -0.25f
    @Volatile var camDist = 4.2f
    @Volatile var firstPerson = false
    @Volatile var lookSpeed = 1f
    val camPos = FloatArray(3); val camDir = FloatArray(3)

    // ---- world state
    var time = 0.04f               // 0 sunrise, .25 noon, .5 sunset, .75 midnight
    var day = 1
    val dayLength = 720f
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
    val lights = ConcurrentHashMap.newKeySet<Long>()     // player-placed light sources
    val biomesSeen = ConcurrentHashMap.newKeySet<Int>()
    val messages = CopyOnWriteArrayList<Message>()
    val mapColors = ConcurrentHashMap<Long, IntArray>()
    @Volatile var openChest: Long = Long.MIN_VALUE
    @Volatile var paused = false
    @Volatile var started = false
    @Volatile var hud: Hud? = null
    @Volatile var saveRequested = false
    @Volatile var introSeen = false

    // quests and counters
    val stats = ConcurrentHashMap<String, Int>()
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
    var mineX = 0; var mineY = -999; var mineZ = 0; var mineT = 0f
    var attackCd = 0f
    private var spawnTimer = 0f
    private var mapTimer = 0f
    private var autosave = 0f
    private var regen = 0f
    private var blockColors: IntArray = IntArray(128)

    init {
        val atlas = Atlas.build()
        for (b in B.defs) if (b != null) blockColors[b.id] = Atlas.average(atlas, b.top)
    }

    fun newGame() {
        val sp = world.gen.spawnPoint()
        player.x = sp[0] + 0.5f; player.y = sp[1].toFloat() + 0.5f; player.z = sp[2] + 0.5f
        spawnX = player.x; spawnY = player.y; spawnZ = player.z
        // face the home sanctum's stair
        val s = Sanctum.of(seed, 0, 0)!!
        camYaw = atan2((s.shaftZ0 + 2.5f) - player.z, (s.shaftX0 + 2.5f) - player.x)
        player.yaw = camYaw
        inv.add(I.SKIN_FULL, 1); inv.add(I.DUSKBERRY, 4)
        say("You wake by a cold hearth. Your chest holds a single thread of light.")
        say("Something old waits beneath the mossy pillars ahead.")
    }

    fun say(t: String) { messages.add(Message(t, System.currentTimeMillis())); while (messages.size > 6) messages.removeAt(0) }

    val daylight: Float get() { val s = sin((time * 2 * PI).toFloat()); return ((s + 0.12f) / 0.4f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) } }
    val isNight get() = daylight < 0.25f

    fun hotbarItem() = inv.ids[selected].takeIf { inv.counts[selected] > 0 } ?: 0
    fun wandPower(): Float { var p = 1f; for (i in 0 until inv.size) if (inv.counts[i] > 0) p = max(p, I.def(inv.ids[i]).power); return p }

    // ================================================================= frame
    fun update(dtIn: Float) {
        val dt = dtIn.coerceAtMost(0.05f)
        while (true) { val a = actions.poll() ?: break; try { a(this) } catch (e: Exception) { say("(${e.javaClass.simpleName})") } }
        world.update(player.x, player.z)
        if (!started) {
            if (world.readyAround(player.x, player.z, 1)) {
                started = true
                // if we start inside blocks, climb to the first open space above
                var guard = 0
                while (!player.free(world, player.x, player.y, player.z) && guard++ < Chunk.H) player.y = floor(player.y) + 1f
            }
            publishHud(dt); return
        }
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
        time += dt / dayLength
        if (time >= 1f) { time -= 1f; day++; say("Day $day.") }
        if (!oldNight && isNight) say("Night falls. The unravelled are walking.")

        // ---- movement
        val mx = input.moveX; val my = input.moveY
        val mag = sqrt(mx * mx + my * my).coerceAtMost(1f)
        val sprint = mag > 0.93f && hunger > 10f
        var speed = (if (sprint) 6.4f else 4.3f) * mag
        if (slowT > 0f) speed *= 0.5f
        if (player.inWater) speed *= 0.55f
        val fwX = cos(camYaw); val fwZ = sin(camYaw)
        val rtX = -sin(camYaw); val rtZ = cos(camYaw)
        val wantX = (fwX * my + rtX * mx) / max(mag, 0.001f) * speed
        val wantZ = (fwZ * my + rtZ * mx) / max(mag, 0.001f) * speed
        val accel = if (player.onGround) 14f else 4f
        player.vx += ((if (mag > 0.05f) wantX else 0f) - player.vx) * (accel * dt).coerceAtMost(1f)
        player.vz += ((if (mag > 0.05f) wantZ else 0f) - player.vz) * (accel * dt).coerceAtMost(1f)
        val onLadder = world.get(floor(player.x).toInt(), floor(player.y + 0.2f).toInt(), floor(player.z).toInt()) == B.LADDER ||
            world.get(floor(player.x).toInt(), floor(player.y + 1.2f).toInt(), floor(player.z).toInt()) == B.LADDER
        if (onLadder) {
            player.vy = if (input.jump || my > 0.3f) 3.2f else if (my < -0.3f) -2.5f else -0.6f
        } else if (player.inWater) {
            player.vy += ((if (input.jump) 3.5f else -1.5f) - player.vy) * (dt * 4f).coerceAtMost(1f)
        } else {
            player.vy -= 28f * dt
            if (input.jump && player.onGround) player.vy = 9.2f
        }
        player.vy = player.vy.coerceAtLeast(-40f)
        val wasAir = !player.onGround
        player.move(world, dt)
        if (wasAir && player.onGround && player.fallSpeed > 15f && !player.inWater) {
            val dmg = ((player.fallSpeed - 15f) * 4.5f).toInt()
            if (dmg > 0) { hurt(dmg.toFloat(), "the fall") }
        }
        if (mag > 0.05f) {
            player.walkPhase += sqrt(player.vx * player.vx + player.vz * player.vz) * dt * 2.6f
            if (!firstPerson) player.yaw = turnToward(player.yaw, atan2(player.vz, player.vx), dt * 12f)
        }
        if (firstPerson) player.yaw = camYaw
        if (player.y < -10) { player.y = world.surfaceY(floor(player.x).toInt(), floor(player.z).toInt()) + 2f; player.vy = 0f }

        updateCamera()
        // ---- survival
        survival(dt, sprint, mag)
        // ---- targeting / actions
        aim()
        attackCd -= dt; spellCd -= dt; eatCd -= dt
        if (input.attack) attackOrMine(dt) else { mineT = 0f }
        while (true) {
            val t = input.taps.poll() ?: break
            when (t) { "use" -> use(); "cast" -> cast(); "drop" -> {} }
        }
        // ---- magic timers
        if (wispT > 0) wispT -= dt
        if (wardT > 0) { wardT -= dt; if (rnd.nextFloat() < dt * 30) { val a = rnd.nextFloat() * 6.283f; particles.add(Particle(wardX + cos(a) * 6f, player.y + 0.1f, wardZ + sin(a) * 6f, 0f, 1.2f, 0f, 1f, 0xFFC89BFF.toInt(), 0.12f, -0.5f, true)) } }
        if (sightT > 0) { sightT -= dt; if (sightT <= 0) sightText = null else if ((sightT * 4).toInt() % 4 == 0) sightText = computeSight() }
        if (slowT > 0) slowT -= dt
        // ---- creatures
        spawning(dt)
        for (m in mobs) {
            val d = m.think(world, player, dt, daylight, rnd, wardT > 0, wardX, wardZ)
            if (d > 0) hurt(d.toFloat() * (if (wardT > 0 && dist2(m.x, m.z, wardX, wardZ) < 36) 0.5f else 1f), m.type.title)
            if (m.dead && m.deathT > 0.8f) mobs.remove(m)
            else if (dist2(m.x, m.z, player.x, player.z) > 80f * 80f) mobs.remove(m)
        }
        // ---- projectiles, particles, glows
        stepProjectiles(dt)
        stepParticles(dt)
        // ---- quests, fishing, campfire embers, sanctum discovery
        questTimer -= dt
        if (questTimer <= 0f) { questTimer = 0.5f; checkQuests() }
        if (fishT > 0f) {
            fishT -= dt
            if (rnd.nextFloat() < dt * 3) particles.add(Particle(fishX, fishY + 0.95f, fishZ, 0f, 0.6f, 0f, 0.5f, 0xFFE8F4FF.toInt(), 0.05f, 0f))
            if (dist2(player.x, player.z, fishX, fishZ) > 100f) { fishT = 0f; say("You reel in your line.") }
            else if (fishT <= 0f) landFish()
        }
        emberTimer -= dt
        if (emberTimer <= 0f) {
            emberTimer = 0.12f
            for (k in lights) {
                val (lx, ly, lz) = unpack(k)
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
        val bio = world.gen.biome(floor(player.x).toInt(), floor(player.z).toInt())
        if (biomesSeen.add(bio)) { if (biomesSeen.size > 1) say("You enter the ${Biome.names[bio]}."); gainXp(2) }
        mapTimer -= dt
        if (mapTimer <= 0) { mapTimer = 1.5f; updateMap() }
        autosave += dt
        if (autosave > 90f) { autosave = 0f; saveRequested = true }
        publishHud(dt)
    }

    private fun turnToward(a: Float, b: Float, k: Float): Float {
        var d = b - a
        while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat()
        return a + d * k.coerceAtMost(1f)
    }

    private fun dist2(ax: Float, az: Float, bx: Float, bz: Float) = (ax - bx) * (ax - bx) + (az - bz) * (az - bz)

    fun updateCamera() {
        val cp = cos(camPitch)
        camDir[0] = cos(camYaw) * cp; camDir[1] = sin(camPitch); camDir[2] = sin(camYaw) * cp
        val ex = player.x; val ey = player.y + 1.62f; val ez = player.z
        if (firstPerson) { camPos[0] = ex; camPos[1] = ey; camPos[2] = ez; return }
        // over the right shoulder, pulled in by walls
        val rx = -sin(camYaw) * 0.55f; val rz = cos(camYaw) * 0.55f
        val tx = ex + rx; val ty = ey + 0.15f; val tz = ez + rz
        var d = 0.3f
        val maxD = camDist
        while (d < maxD) {
            val px = tx - camDir[0] * d; val py = ty - camDir[1] * d; val pz = tz - camDir[2] * d
            val id = world.get(floor(px).toInt(), floor(py).toInt(), floor(pz).toInt())
            if (id < 0 || B.opaque[id] || B.solid[id]) { d -= 0.25f; break }
            d += 0.2f
        }
        d = d.coerceIn(0.3f, maxD)
        camPos[0] = tx - camDir[0] * d; camPos[1] = ty - camDir[1] * d; camPos[2] = tz - camDir[2] * d
    }

    // ================================================================= survival
    private fun survival(dt: Float, sprint: Boolean, mag: Float) {
        val drain = if (sprint) 1.8f else if (mag > 0.05f) 1.15f else 1f
        hunger = (hunger - dt / 13f * drain).coerceAtLeast(0f)
        thirst = (thirst - dt / 9.5f * drain * (if (world.gen.biome(floor(player.x).toInt(), floor(player.z).toInt()) == Biome.DESERT) 1.6f else 1f)).coerceAtLeast(0f)
        // warmth: cold biomes, night, water; warmed by lights, the sun and a coat
        val bx = floor(player.x).toInt(); val bz = floor(player.z).toInt()
        val bio = world.gen.biome(bx, bz)
        val cold = (if (bio == Biome.TUNDRA) 1.2f else 0f) + (if (bio == Biome.PEAKS && player.y > 60) 1f else 0f) + (if (isNight) 0.5f else 0f) + (if (player.inWater) 1.2f else 0f)
        val nearFire = nearLight(5)
        val coat = I.def(armor).warmth * 0.15f
        val delta = if (nearFire) 3f else if (cold > 0f) -cold * 0.9f + coat else 0.6f
        warmth = (warmth + delta * dt).coerceIn(0f, 100f)
        // breath
        if (player.headInWater) { air -= dt; if (air < 0f) { air = 0f; regen += dt; if (regen > 1f) { regen = 0f; hurt(6f, "the water") } } } else air = min(10f, air + dt * 3)
        // starving, parched, freezing
        var starve = 0f
        if (hunger <= 0f) starve += 0.6f; if (thirst <= 0f) starve += 0.8f; if (warmth <= 0f) starve += 0.7f
        if (starve > 0f) hurtQuiet(starve * dt, if (thirst <= 0f) "thirst" else if (hunger <= 0f) "hunger" else "the cold")
        else if (hunger > 55f && thirst > 55f && hp < maxHp) hp = min(maxHp.toFloat(), hp + dt * 0.55f)
        mana = min(maxMana.toFloat(), mana + dt * (1.1f + level * 0.08f))
    }

    private fun nearLight(r: Int): Boolean {
        val px = floor(player.x).toInt(); val py = floor(player.y).toInt(); val pz = floor(player.z).toInt()
        if (wispT > 0) return true
        for (k in lights) {
            val (x, y, z) = unpack(k)
            if (abs(x - px) <= r && abs(y - py) <= r && abs(z - pz) <= r) return true
        }
        return false
    }

    fun hurt(d: Float, by: String) {
        if (dead) return
        val armorV = I.def(armor).armor
        val dmg = d * (1f - armorV * 0.06f)
        hp -= dmg
        if (dmg >= 1f) for (i in 0 until 6) particles.add(Particle(player.x, player.y + 1f, player.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 0.5f, 0xFFD04040.toInt(), 0.08f))
        if (hp <= 0f) die(by)
    }
    private fun hurtQuiet(d: Float, by: String) { hp -= d; if (hp <= 0f) die(by) }

    private fun die(by: String) {
        hp = 0f; dead = true; deathTimer = 4f
        say("You were undone by $by. The thread in your chest pulls you back...")
    }

    private fun respawn() {
        dead = false
        hp = maxHp * 0.6f; hunger = max(hunger, 50f); thirst = max(thirst, 50f); warmth = max(warmth, 60f); air = 10f
        player.x = spawnX; player.y = spawnY; player.z = spawnZ; player.vx = 0f; player.vy = 0f; player.vz = 0f
        mobs.removeIf { it.type.hostile && dist2(it.x, it.z, spawnX, spawnZ) < 30f * 30f }
        say("You wake again by the hearth.")
    }

    fun gainXp(n: Int) {
        xp += n
        while (xp >= level * 12) { xp -= level * 12; level++; say("Attunement deepens. Level $level: more health and will."); hp = maxHp.toFloat(); mana = maxMana.toFloat() }
    }

    // ================================================================= aiming, mining, combat
    private fun aim() {
        Raycast.cast(world, camPos[0], camPos[1], camPos[2], camDir[0], camDir[1], camDir[2], (if (firstPerson) 0f else camDist) + 5.5f, ray)
        if (ray.hit) {
            val ex = player.x - (ray.x + 0.5f); val ey = player.y + 1.6f - (ray.y + 0.5f); val ez = player.z - (ray.z + 0.5f)
            if (ex * ex + ey * ey + ez * ez > 6.2f * 6.2f) ray.hit = false
        }
        // creatures along the same ray
        targetMob = null
        var best = if (ray.hit) ray.dist else (if (firstPerson) 0f else camDist) + 4.5f
        for (m in mobs) {
            if (m.dead) continue
            val t = rayBox(m.x - m.halfW, m.y, m.z - m.halfW, m.x + m.halfW, m.y + m.height, m.z + m.halfW)
            if (t in 0f..best && m.distTo(player) < (if (hotbarItem() == I.SPEAR) 6.5f else 5f)) { best = t; targetMob = m }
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
        // a bow shoots where you aim
        if (hotbarItem() == I.BOW) {
            mineT = 0f
            if (attackCd <= 0f) {
                attackCd = 0.75f
                if (!inv.remove(I.ARROW, 1)) { say("You have no arrows. Make them from sticks and flint."); attackCd = 1.5f; return }
                val sx = player.x - sin(camYaw) * 0.3f; val sy = player.y + 1.5f; val sz = player.z + cos(camYaw) * 0.3f
                // aim at the point the crosshair looks at
                val aimD = if (ray.hit) ray.dist else 30f
                val tx = camPos[0] + camDir[0] * aimD; val ty = camPos[1] + camDir[1] * aimD; val tz = camPos[2] + camDir[2] * aimD
                var dx = tx - sx; var dy = ty - sy; var dz = tz - sz
                val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f); dx /= l; dy /= l; dz /= l
                projectiles.add(Projectile(sx, sy, sz, dx * 32f, dy * 32f + 1.2f, dz * 32f, 10 + level, 0xFFB08A5A, arrow = true))
                wearTool(1)
            }
            return
        }
        val m = targetMob
        if (m != null) {
            mineT = 0f
            if (attackCd <= 0f) {
                attackCd = 0.45f
                val held = I.def(hotbarItem())
                val dmg = max(2, held.damage)
                m.hp -= dmg; m.hurt = 0.3f
                val kx = m.x - player.x; val kz = m.z - player.z; val kl = sqrt(kx * kx + kz * kz) + 0.01f
                m.vx += kx / kl * 6f; m.vz += kz / kl * 6f; m.vy = 4f
                m.aggro = m.type.hostile || m.type.neutral; m.flee = 4f
                for (i in 0 until 5) particles.add(Particle(m.x, m.y + m.height * 0.6f, m.z, rnd.nextFloat() * 3 - 1.5f, rnd.nextFloat() * 3, rnd.nextFloat() * 3 - 1.5f, 0.4f, if (m.type == MobType.HOLLOW) 0xFF6A5A8A.toInt() else 0xFFD04040.toInt(), 0.08f))
                wearTool(1)
                if (m.hp <= 0) kill(m)
            }
            return
        }
        if (!ray.hit) { mineT = 0f; return }
        if (ray.x != mineX || ray.y != mineY || ray.z != mineZ) { mineX = ray.x; mineY = ray.y; mineZ = ray.z; mineT = 0f }
        val d = B.def(ray.block)
        if (!d.breakable) { mineT = 0f; return }
        val held = I.def(hotbarItem())
        var time = d.hardness * 1.5f
        if (d.tool != Tool.NONE && held.tool == d.tool) time /= held.speed
        val tierOk = d.tier == 0 || (held.tool == Tool.PICK && held.tier >= d.tier)
        if (!tierOk) time *= 3.5f
        mineT += dt / max(0.05f, time)
        if (rnd.nextFloat() < dt * 10) chips(ray.x + 0.5f, ray.y + 0.5f, ray.z + 0.5f, ray.block, 1)
        if (mineT >= 1f) {
            mineT = 0f
            breakBlock(ray.x, ray.y, ray.z, tierOk)
            if (held.tool != Tool.NONE) wearTool(1)
        }
    }

    private fun wearTool(n: Int) {
        val s = selected
        val d = I.def(inv.ids[s])
        if (d.durability <= 0 || inv.counts[s] <= 0) return
        inv.wear[s] += n
        if (inv.wear[s] >= d.durability) { say("Your ${d.name} breaks."); inv.takeFrom(s, inv.counts[s]) }
    }

    fun breakBlock(x: Int, y: Int, z: Int, drop: Boolean) {
        val id = world.get(x, y, z)
        if (id <= 0) return
        if (!world.set(x, y, z, B.AIR)) return
        lights.remove(pack(x, y, z))
        chips(x + 0.5f, y + 0.5f, z + 0.5f, id, 10)
        // a chest spills its contents
        chests.remove(pack(x, y, z))?.let { c -> for (i in 0 until c.size) if (c.counts[i] > 0) give(c.ids[i], c.counts[i]) }
        if (!drop) { say("Too hard. You need a better pick."); return }
        val d = B.def(id)
        // the other half of a door comes away too
        if (id == B.DOOR || id == B.DOOR_OPEN) for (dy in intArrayOf(-1, 1)) { val o = world.get(x, y + dy, z); if (o == B.DOOR || o == B.DOOR_OPEN) world.set(x, y + dy, z, B.AIR) }
        when (id) {
            B.GRAVEL -> if (rnd.nextFloat() < 0.3f) give(I.FLINT, 1, true) else give(B.GRAVEL, 1, true)
            B.LEAVES, B.VIOLET_LEAVES -> { if (rnd.nextFloat() < 0.12f) give(I.STICK, 1); if (id == B.VIOLET_LEAVES && rnd.nextFloat() < 0.05f) give(I.GLIMMER, 1) }
            B.TALL_GRASS, B.REED -> if (rnd.nextFloat() < 0.6f) give(I.FIBER, 1, true)
            B.BERRY_BUSH -> give(I.DUSKBERRY, 2 + rnd.nextInt(2), true)
            B.MOONBLOOM -> { give(B.MOONBLOOM, 1, true); if (rnd.nextFloat() < 0.3f) give(I.GLIMMER, 1) }
            B.AETHER_ORE -> give(I.AETHER, 1 + if (rnd.nextFloat() < 0.3f) 1 else 0, true)
            else -> if (d.drop >= 0) give(d.drop, 1, true)
        }
        // water flows into the hole from beside or above
        for ((dx, dy, dz) in listOf(Triple(1, 0, 0), Triple(-1, 0, 0), Triple(0, 0, 1), Triple(0, 0, -1), Triple(0, 1, 0))) if (world.get(x + dx, y + dy, z + dz) == B.WATER) { world.set(x, y, z, B.WATER); break }
    }

    fun give(id: Int, n: Int, gathered: Boolean = false) {
        if (gathered) bump("gather_$id", n)
        val left = inv.add(id, n)
        if (left < n) say("+${n - left} ${I.name(id)}")
        if (left > 0) say("Your pack is full.")
    }

    private fun kill(m: Mob) {
        m.dead = true; m.hp = 0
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
            MobType.MOTH -> { give(I.GLIMMER, 1 + rnd.nextInt(2)); gainXp(1) }
        }
        bump("kill_${m.type.name}")
        if (m.type.animal) bump("kill_animal")
        for (i in 0 until 14) particles.add(Particle(m.x, m.y + m.height * 0.5f, m.z, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 0.9f, if (m.type == MobType.WISP) 0xFFFFF0A0.toInt() else 0xFF8A7AA0.toInt(), 0.1f, 2f, m.type == MobType.WISP))
    }

    private fun chips(x: Float, y: Float, z: Float, id: Int, n: Int) {
        val col = blockColors[id and 127]
        for (i in 0 until n) particles.add(Particle(x + rnd.nextFloat() - 0.5f, y + rnd.nextFloat() - 0.5f, z + rnd.nextFloat() - 0.5f, rnd.nextFloat() * 4 - 2, rnd.nextFloat() * 4, rnd.nextFloat() * 4 - 2, 0.6f + rnd.nextFloat() * 0.4f, col, 0.07f))
    }

    // ================================================================= use
    fun use() {
        val held = hotbarItem()
        val hd = I.def(held)
        // interactive blocks first
        if (ray.hit && B.def(ray.block).interact) { interact(ray.x, ray.y, ray.z, ray.block); return }
        // drinking or filling from water
        if (ray.water && (!ray.hit || ray.dist > 0f)) {
            if (held == I.SKIN_EMPTY) { inv.takeFrom(selected); inv.add(I.SKIN_FULL, 1); bump("fill_skin"); say("You fill the waterskin."); return }
            if (held == I.ROD) {
                if (fishT > 0f) { fishT = 0f; say("You reel in your line."); return }
                fishX = ray.wx + 0.5f; fishY = ray.wy.toFloat(); fishZ = ray.wz + 0.5f
                fishT = 3f + rnd.nextFloat() * 6f
                say("You cast your line. Wait for a bite...")
                return
            }
            if (hd.kind != Kind.BLOCK) { thirst = min(100f, thirst + 25f); say("You drink. Cold, and a little sweet."); return }
        }
        // consumables
        if ((hd.kind == Kind.FOOD || hd.kind == Kind.POTION) && eatCd <= 0f) {
            eatCd = 0.6f
            hunger = min(100f, hunger + hd.hunger); thirst = min(100f, thirst + hd.thirst)
            hp = (hp + hd.heal).coerceIn(1f, maxHp.toFloat()); mana = min(maxMana.toFloat(), mana + hd.mana)
            inv.takeFrom(selected)
            if (held == I.SKIN_FULL) inv.add(I.SKIN_EMPTY, 1)
            say("You ${if (hd.kind == Kind.POTION) "drink" else "eat"} the ${hd.name.lowercase()}.")
            return
        }
        if (hd.kind == Kind.ARMOR) { val old = armor; armor = held; inv.takeFrom(selected); if (old != 0) inv.add(old, 1); say("You put on the ${hd.name}."); return }
        // placing
        if (I.isPlaceable(held) && ray.hit) {
            var px = ray.x + ray.nx; var py = ray.y + ray.ny; var pz = ray.z + ray.nz
            if (B.def(ray.block).replaceable && ray.block != B.WATER) { px = ray.x; py = ray.y; pz = ray.z }
            val cur = world.get(px, py, pz)
            if (cur < 0 || !B.def(cur).replaceable) return
            if (B.solid[held]) {
                // not inside the player or a creature
                if (overlaps(player, px, py, pz)) return
                for (m in mobs) if (!m.dead && overlaps(m, px, py, pz)) return
            }
            if (held == B.TORCH || held == B.BED) { val below = world.get(px, py - 1, pz); if (below < 0 || !B.solid[below]) { say("It needs solid ground beneath."); return } }
            if (held == B.DOOR) {
                val up = world.get(px, py + 1, pz)
                if (up < 0 || !B.def(up).replaceable) { say("A door needs two blocks of space."); return }
                world.set(px, py + 1, pz, B.DOOR)
            }
            if (world.set(px, py, pz, held)) {
                bump("place_$held")
                if (held in BUILD_BLOCKS) bump("build")
                inv.takeFrom(selected)
                if (B.light[held] > 0) lights.add(pack(px, py, pz))
                chips(px + 0.5f, py + 0.5f, pz + 0.5f, held, 4)
            }
        }
    }

    private fun overlaps(b: Body, bx: Int, by: Int, bz: Int): Boolean =
        b.x + b.halfW > bx && b.x - b.halfW < bx + 1 && b.y + b.height > by && b.y < by + 1 && b.z + b.halfW > bz && b.z - b.halfW < bz + 1

    private fun interact(x: Int, y: Int, z: Int, id: Int) {
        val s = Sanctum.near(seed, x, z)
        when (id) {
            B.BENCH, B.FURNACE, B.CAMPFIRE -> post { openCraft = true }
            B.DOOR, B.DOOR_OPEN -> {
                val to = if (id == B.DOOR) B.DOOR_OPEN else B.DOOR
                if (to == B.DOOR && overlaps(player, x, y, z)) return
                world.set(x, y, z, to)
                for (dy in intArrayOf(-1, 1)) { val o = world.get(x, y + dy, z); if (o == B.DOOR || o == B.DOOR_OPEN) world.set(x, y + dy, z, to) }
            }
            B.CHEST -> {
                val k = pack(x, y, z)
                if (!chests.containsKey(k)) chests[k] = if (s != null) loot(s, x, y, z) else Inventory(18)
                openChest = k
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
            B.GLYPH_OFF, B.GLYPH_ON -> if (s != null && s.puzzle == Sanctum.P_LATTICE) pressGlyph(s, x, y, z)
            in B.RUNE0..B.RUNE0 + 5 -> if (s != null && s.puzzle == Sanctum.P_RUNES) pressRune(s, x, y, z, id - B.RUNE0)
            B.RUNE_LIT -> say("This rune is already awake.")
            B.PEDESTAL -> {
                world.set(x, y, z, B.PEDESTAL_EMPTY); give(I.ECHO, 1)
                say("You lift an echo from the pedestal. It whispers a name you almost know.")
                if (inv.count(I.ECHO) >= 3) say("You carry three echoes. The seal at the heart should answer them.")
            }
            B.SEAL -> {
                if (s != null && s.puzzle == Sanctum.P_ECHOES && !solved.contains(skey(s))) {
                    if (inv.count(I.ECHO) >= 3) { inv.remove(I.ECHO, 3); solve(s) }
                    else say("The seal hums. Three echoes wander these halls; bring them here. (${inv.count(I.ECHO)}/3)")
                } else if (s != null && !solved.contains(skey(s))) say(when (s.puzzle) { Sanctum.P_LATTICE -> "The seal is bound to the glyph panel. Light every glyph."; else -> "The seal is bound to the runes. Read the tablet." })
            }
            B.TABLET -> readTablet(s)
            B.ALTAR -> claimAltar(s, x, y, z)
            B.ALTAR_USED -> post { openCraft = true }
        }
    }

    @Volatile var openCraft = false
    @Volatile var reading: String? = null

    private fun skey(s: Sanctum) = Chunk.key(s.rx, s.rz)

    private fun pressGlyph(s: Sanctum, x: Int, y: Int, z: Int) {
        if (z != s.panelZ || x !in s.panelX0..s.panelX0 + 3 || y !in Sanctum.FY..Sanctum.FY + 3) return
        if (solved.contains(skey(s))) { say("The glyphs are quiet now."); return }
        val col = x - s.panelX0; val row = Sanctum.FY + 3 - y
        fun toggle(c: Int, r: Int) {
            if (c !in 0..3 || r !in 0..3) return
            val bx = s.panelX0 + c; val by = Sanctum.FY + 3 - r
            val cur = world.get(bx, by, s.panelZ)
            world.set(bx, by, s.panelZ, if (cur == B.GLYPH_ON) B.GLYPH_OFF else B.GLYPH_ON)
        }
        toggle(col, row); toggle(col - 1, row); toggle(col + 1, row); toggle(col, row - 1); toggle(col, row + 1)
        glows.add(Glow(x + 0.5f, y + 0.5f, z + 0.5f, 0.5f, 0.6f, 0.95f, 1f, 4f))
        var all = true
        for (r in 0..3) for (c in 0..3) if (world.get(s.panelX0 + c, Sanctum.FY + 3 - r, s.panelZ) != B.GLYPH_ON) all = false
        if (all) solve(s)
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

    private fun solve(s: Sanctum) {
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
        val next = Sigil.entries.firstOrNull { ranks[it.ordinal] == 0 }
        if (next != null) {
            ranks[next.ordinal] = 1
            if (spell < 0) spell = next.ordinal
            say("A Sigil burns into your palm: ${next.title}. You can cast ${next.spell}.")
            reading = "THE SIGIL OF ${next.title.uppercase()}\n\n${next.desc}\n\nOpen the Spellbook to choose it, then tap the spell button. Spells cost will."
        } else {
            val pick = Sigil.entries[rnd.nextInt(Sigil.entries.size)]
            ranks[pick.ordinal]++
            say("Your mastery of ${pick.title} deepens (rank ${ranks[pick.ordinal]}).")
        }
        mana = maxMana.toFloat(); hp = maxHp.toFloat()
        gainXp(8)
        saveRequested = true
    }

    private fun readTablet(s: Sanctum?) {
        if (s == null) return
        val k = skey(s)
        val idx = tabletBySanctum.getOrPut(k) { val i = tablets.size; tablets.add(i); gainXp(1); i }
        val hint = when (s.puzzle) {
            Sanctum.P_LATTICE -> "Beneath the carving, a smaller line:\n\"Touch a glyph and it wakes, or sleeps, with its four neighbours. Wake them all.\"\n\n"
            Sanctum.P_RUNES -> { riddlesRead[k] = s.riddle; s.riddle + "\n\n" }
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
        return c
    }

    private fun triggerPlate(x: Int, y: Int, z: Int) {
        world.set(x, y, z, B.AIR)
        val s = Sanctum.near(seed, x, z)
        say("A plate sinks underfoot. Somewhere in the dark, something wakes.")
        spawnNear(MobType.WARDEN, s?.tier ?: 1, 7f, 12f)
    }

    // ================================================================= magic
    fun cast() {
        if (spell < 0) { say("You know no sigils yet. Find a Sanctum."); return }
        val sg = Sigil.entries[spell]
        val rank = ranks[spell]
        if (rank <= 0) return
        if (spellCd > 0) return
        val power = wandPower()
        val cost = sg.cost / power.coerceAtLeast(1f) * 1.15f
        if (mana < cost) { say("Not enough will."); return }
        val col = sg.color.toInt()
        val p = power * (1f + (rank - 1) * 0.25f)
        when (sg) {
            Sigil.LUMEN -> { wispT = 120f + 60f * rank; say("A wisp of light kindles at your shoulder.") }
            Sigil.KINDLE -> projectiles.add(Projectile(camPos[0] + camDir[0] * (if (firstPerson) 0.6f else camDist), camPos[1] + camDir[1] * (if (firstPerson) 0.6f else camDist), camPos[2] + camDir[2] * (if (firstPerson) 0.6f else camDist), camDir[0] * 24f, camDir[1] * 24f, camDir[2] * 24f, (12 * p).toInt(), sg.color))
            Sigil.MEND -> { hp = min(maxHp.toFloat(), hp + 25f * p); hunger = min(100f, hunger + 6f) }
            Sigil.STRIDE -> { player.vx = camDir[0] * 15f * min(p, 1.6f); player.vz = camDir[2] * 15f * min(p, 1.6f); player.vy = 7.5f; player.onGround = false }
            Sigil.ROOT -> if (!rootBridge(rank)) { say("Point at the ground or a wall."); return }
            Sigil.RIME -> rime(p, rank)
            Sigil.SIGHT -> { sightT = 60f * rank; sightText = computeSight() }
            Sigil.WARD -> { wardT = 30f + 15f * rank * min(power, 2f); wardX = player.x; wardZ = player.z; say("A circle of violet light. The unravelled cannot cross it.") }
            Sigil.UNMAKE -> if (!unmake(rank)) { say("Point at something to unmake."); return }
        }
        mana -= cost
        bump("cast")
        spellCd = sg.cooldown
        for (i in 0 until 14) { val a = rnd.nextFloat() * 6.283f; particles.add(Particle(player.x + cos(a) * 0.5f, player.y + 1.2f, player.z + sin(a) * 0.5f, cos(a) * 1.5f, rnd.nextFloat() * 2f, sin(a) * 1.5f, 0.8f, col, 0.09f, -1f, true)) }
    }

    private fun rootBridge(rank: Int): Boolean {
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
        return placed > 0
    }

    private fun rime(p: Float, rank: Int) {
        val r = 4 + rank
        val px = floor(player.x).toInt(); val py = floor(player.y).toInt(); val pz = floor(player.z).toInt()
        for (dz in -r..r) for (dx in -r..r) {
            if (dx * dx + dz * dz > r * r) continue
            for (dy in -3..1) {
                val x = px + dx; val y = py + dy; val z = pz + dz
                if (world.get(x, y, z) == B.WATER && world.get(x, y + 1, z) == B.AIR) world.set(x, y, z, B.ICE)
            }
        }
        for (m in mobs) if (!m.dead && m.distTo(player) < r + 1) { m.hp -= (10 * p).toInt(); m.vx = 0f; m.vz = 0f; m.attackCd = 2f; m.aggro = true; if (m.hp <= 0) kill(m) }
        for (i in 0 until 50) { val a = rnd.nextFloat() * 6.283f; val d = rnd.nextFloat() * r; particles.add(Particle(player.x + cos(a) * d, player.y + 0.3f, player.z + sin(a) * d, 0f, 1.5f, 0f, 1.2f, 0xFFE0F4FF.toInt(), 0.1f, -0.3f, true)) }
    }

    private fun unmake(rank: Int): Boolean {
        if (!ray.hit) return false
        val r = 1.3f + rank * 0.5f
        val ri = r.toInt() + 1
        var n = 0
        for (dz in -ri..ri) for (dy in -ri..ri) for (dx in -ri..ri) {
            if (dx * dx + dy * dy + dz * dz > r * r) continue
            val x = ray.x + dx; val y = ray.y + dy; val z = ray.z + dz
            val id = world.get(x, y, z)
            if (id > 0 && id != B.WATER && B.def(id).breakable) { breakBlock(x, y, z, true); n++ }
        }
        return n > 0
    }

    private fun computeSight(): String {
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
        val hostiles = mobs.count { it.type.hostile }
        val calm = mobs.size - hostiles
        val px = floor(player.x).toInt(); val pz = floor(player.z).toInt()
        val a = rnd.nextFloat() * 6.283f; val d = 18f + rnd.nextFloat() * 18f
        val x = floor(player.x + cos(a) * d).toInt(); val z = floor(player.z + sin(a) * d).toInt()
        if (!world.ready(x, z)) return
        if (wardT > 0 && dist2(x.toFloat(), z.toFloat(), wardX, wardZ) < 100f) return
        val surf = world.surfaceY(x, z)
        val bio = world.gen.biome(x, z)
        val inSanctum = Sanctum.near(seed, px, pz) != null && player.y < Sanctum.FY + 6
        val underground = player.y < surf - 6 || inSanctum
        if (underground) {
            if (hostiles >= 6) return
            // find a cave floor near the player's depth
            val py = floor(player.y).toInt()
            for (dy in -6..6) {
                val y = py + dy
                if (world.get(x, y, z) == B.AIR && world.get(x, y + 1, z) == B.AIR && world.get(x, y - 1, z).let { it > 0 && B.solid[it] }) {
                    if (lightNear(x, y, z, 8)) return
                    val t = if (inSanctum) MobType.HOLLOW else if (rnd.nextFloat() < 0.55f) MobType.CRAWLER else MobType.HOLLOW
                    mobs.add(Mob(t, x + 0.5f, y.toFloat(), z + 0.5f, levelHere()))
                    return
                }
            }
            return
        }
        val y = surf + 1
        if (world.get(x, y, z) != B.AIR || world.get(x, surf, z) == B.WATER) return
        if (isNight) {
            if (hostiles >= 7 || lightNear(x, y, z, 10)) return
            val t = if (bio == Biome.TUNDRA && rnd.nextFloat() < 0.5f) MobType.FROSTWOLF else MobType.HOLLOW
            mobs.add(Mob(t, x + 0.5f, y.toFloat(), z + 0.5f, levelHere()))
            if (bio == Biome.WEIRDWOOD || rnd.nextFloat() < 0.15f) if (calm < 8) mobs.add(Mob(MobType.WISP, x + 0.5f, y + 2f, z + 0.5f))
            if (rnd.nextFloat() < 0.2f && calm < 8) mobs.add(Mob(MobType.MOTH, x + 0.5f, y + 2f, z + 0.5f))
        } else {
            if (calm >= 9) return
            val r = rnd.nextFloat()
            val t = when (bio) {
                Biome.TUNDRA -> when { r < 0.2f -> MobType.FROSTWOLF; r < 0.45f -> MobType.ELK; r < 0.7f -> MobType.RABBIT; r < 0.82f -> MobType.BEAR; else -> MobType.FOX }
                Biome.DESERT -> if (r < 0.8f) MobType.SKINK else MobType.RABBIT
                Biome.PEAKS -> if (r < 0.6f) MobType.ELK else MobType.RABBIT
                Biome.SHORE -> if (r < 0.6f) MobType.DUSKFOWL else MobType.TOAD
                Biome.MARSH -> when { r < 0.45f -> MobType.TOAD; r < 0.8f -> MobType.DUSKFOWL; else -> MobType.BOAR }
                Biome.WEIRDWOOD -> when { r < 0.3f -> MobType.WISP; r < 0.55f -> MobType.MOSSBACK; r < 0.75f -> MobType.FOX; else -> MobType.MOTH }
                Biome.FOREST -> when { r < 0.25f -> MobType.MOSSBACK; r < 0.45f -> MobType.BOAR; r < 0.6f -> MobType.FOX; r < 0.78f -> MobType.RABBIT; r < 0.9f -> MobType.DUSKFOWL; else -> MobType.BEAR }
                else -> when { r < 0.3f -> MobType.RABBIT; r < 0.55f -> MobType.DUSKFOWL; r < 0.75f -> MobType.MOSSBACK; r < 0.9f -> MobType.ELK; else -> MobType.BOAR }
            }
            if (t.hostile && hostiles >= 4) return
            mobs.add(Mob(t, x + 0.5f, y.toFloat() + (if (t.flier) 2f else 0f), z + 0.5f))
            // herds and flocks
            if (t == MobType.ELK || t == MobType.DUSKFOWL || t == MobType.RABBIT) repeat(rnd.nextInt(3)) { mobs.add(Mob(t, x + 0.5f + rnd.nextFloat() * 3 - 1.5f, y.toFloat() + 0.5f, z + 0.5f + rnd.nextFloat() * 3 - 1.5f)) }
        }
    }

    private fun levelHere(): Int {
        val d = sqrt(player.x * player.x + player.z * player.z)
        return (d / 500f).toInt().coerceAtMost(6) + (if (day > 6) 1 else 0)
    }

    private fun lightNear(x: Int, y: Int, z: Int, r: Int): Boolean {
        for (k in lights) { val (lx, ly, lz) = unpack(k); if (abs(lx - x) <= r && abs(ly - y) <= r && abs(lz - z) <= r) return true }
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
                    mobs.add(Mob(t, x + 0.5f, y.toFloat(), z + 0.5f, level).also { it.aggro = true }); return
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
            if (p.arrow) p.vy -= 9f * dt
            val steps = 4
            for (s in 0 until steps) {
                p.x += p.vx * dt / steps; p.y += p.vy * dt / steps; p.z += p.vz * dt / steps
                val id = world.get(floor(p.x).toInt(), floor(p.y).toInt(), floor(p.z).toInt())
                if (id < 0 || B.solid[id]) { p.dead = true; break }
                for (m in mobs) if (!m.dead && abs(m.x - p.x) < m.halfW + 0.3f && p.y > m.y && p.y < m.y + m.height && abs(m.z - p.z) < m.halfW + 0.3f) {
                    m.hp -= p.damage * (if (m.type == MobType.HOLLOW && !p.arrow) 2 else 1); m.hurt = 0.3f; m.aggro = m.type.hostile || m.type.neutral; m.flee = 3f
                    if (p.arrow) { m.vx += p.vx * 0.12f; m.vz += p.vz * 0.12f }
                    if (m.hp <= 0) kill(m)
                    p.dead = true; break
                }
                if (p.dead) break
            }
            if (!p.arrow && rnd.nextFloat() < 0.9f) particles.add(Particle(p.x, p.y, p.z, rnd.nextFloat() - 0.5f, rnd.nextFloat(), rnd.nextFloat() - 0.5f, 0.35f, p.color.toInt(), 0.08f, -1f, true))
            if (p.arrow && (p.dead || p.life <= 0)) { chips(p.x, p.y, p.z, B.PLANKS, 3); it.remove(); continue }
            if (p.dead || p.life <= 0) {
                glows.add(Glow(p.x, p.y, p.z, 6f, 1f, 0.55f, 0.2f, 7f))
                for (i in 0 until 12) particles.add(Particle(p.x, p.y, p.z, rnd.nextFloat() * 6 - 3, rnd.nextFloat() * 5, rnd.nextFloat() * 6 - 3, 0.6f, 0xFFFFB050.toInt(), 0.1f, 4f, true))
                it.remove()
            }
        }
    }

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
        while (particles.size > 600) particles.removeAt(0)
        val g = glows.iterator()
        while (g.hasNext()) { val x = g.next(); x.life -= dt; if (x.life <= 0) g.remove() }
    }

    // ================================================================= map
    private fun updateMap() {
        for (c in world.loadedChunks()) {
            if (!c.generated) continue
            val k = Chunk.key(c.cx, c.cz)
            if (mapColors.containsKey(k) && c.version == 0) continue
            val cols = IntArray(256)
            for (z in 0 until 16) for (x in 0 until 16) {
                var y = Chunk.H - 1
                while (y > 0 && c.get(x, y, z).let { it == B.AIR || B.def(it).shape == com.spyderrex.sigilwild.engine.Shape.CROSS }) y--
                val id = c.get(x, y, z)
                val base = blockColors[id]
                val shade = (0.75f + (y - Chunk.SEA) * 0.012f).coerceIn(0.55f, 1.25f)
                val r = (((base shr 16) and 255) * shade).toInt().coerceIn(0, 255); val gg = (((base shr 8) and 255) * shade).toInt().coerceIn(0, 255); val b = ((base and 255) * shade).toInt().coerceIn(0, 255)
                cols[z * 16 + x] = (0xFF shl 24) or (r shl 16) or (gg shl 8) or b
            }
            mapColors[k] = cols
        }
    }

    // ================================================================= pack & chest helpers (called from the UI via post)
    fun useFromPack(slot: Int) {
        val id = inv.ids[slot]; if (inv.counts[slot] <= 0) return
        val d = I.def(id)
        when (d.kind) {
            Kind.ARMOR -> { val old = armor; armor = id; inv.takeFrom(slot); if (old != 0) inv.add(old, 1); say("You put on the ${d.name}.") }
            Kind.FOOD, Kind.POTION -> {
                hunger = min(100f, hunger + d.hunger); thirst = min(100f, thirst + d.thirst)
                hp = (hp + d.heal).coerceIn(1f, maxHp.toFloat()); mana = min(maxMana.toFloat(), mana + d.mana)
                inv.takeFrom(slot); if (id == I.SKIN_FULL) inv.add(I.SKIN_EMPTY, 1)
                say("You ${if (d.kind == Kind.POTION) "drink" else "eat"} the ${d.name.lowercase()}.")
            }
            else -> {}
        }
    }

    fun unequip() { if (armor != 0 && inv.add(armor, 1) == 0) { say("You take off the ${I.name(armor)}."); armor = 0 } }

    fun dropSlot(slot: Int) { if (inv.counts[slot] > 0) { say("You discard the ${I.name(inv.ids[slot]).lowercase()}."); inv.takeFrom(slot, inv.counts[slot]) } }

    /** Moves a whole stack between the open chest and the pack. */
    fun chestMove(fromChest: Boolean, slot: Int) {
        val c = chests[openChest] ?: return
        val src = if (fromChest) c else inv; val dst = if (fromChest) inv else c
        if (src.counts[slot] <= 0) return
        val id = src.ids[slot]; val n = src.counts[slot]; val w = src.wear[slot]
        val left = dst.add(id, n)
        val moved = n - left
        if (moved > 0) { src.counts[slot] -= moved; if (src.counts[slot] <= 0) { src.ids[slot] = 0; src.counts[slot] = 0; src.wear[slot] = 0 } }
        if (moved > 0 && I.def(id).durability > 0) for (i in 0 until dst.size) if (dst.ids[i] == id && dst.wear[i] == 0) { dst.wear[i] = w; break }
    }

    // ================================================================= crafting
    fun stationsNear(): Set<Int> {
        val out = HashSet<Int>(); out.add(Recipes.HAND)
        val px = floor(player.x).toInt(); val py = floor(player.y).toInt(); val pz = floor(player.z).toInt()
        for (dy in -2..3) for (dz in -4..4) for (dx in -4..4) when (world.get(px + dx, py + dy, pz + dz)) {
            B.BENCH -> out.add(Recipes.BENCH); B.FURNACE -> { out.add(Recipes.FURNACE); out.add(Recipes.FIRE) }; B.CAMPFIRE -> out.add(Recipes.FIRE); B.ALTAR_USED, B.ALTAR -> out.add(Recipes.ALTAR)
        }
        return out
    }

    fun canCraft(r: Recipe, stations: Set<Int>) = r.station in stations && r.inputs.all { inv.count(it.first) >= it.second }

    fun craft(r: Recipe) {
        val st = stationsNear()
        if (!canCraft(r, st)) return
        for ((id, n) in r.inputs) inv.remove(id, n)
        give(r.out, r.count)
        bump("craft_${r.out}", r.count)
        if (r.station == Recipes.FIRE) bump("cook")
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
            questIndex++
            currentQuest()?.let { say("New quest: ${it.title}. ${it.goal}.") } ?: say(Quests.FINALE)
            saveRequested = true
        }
        if (taskDay != day) {
            taskDay = day
            tasks.clear(); tasks.addAll(Quests.dailyTasks(this, rnd))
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
            r < 0.72f -> { give(I.RAW_FISH, 1); bump("fish"); say("A fish! Silver and thrashing.") }
            r < 0.82f -> { give(listOf(I.FIBER, I.BONE, I.STICK).random(rnd), 1); say("You reel in something that is not a fish.") }
            r < 0.9f -> { give(listOf(I.GLIMMER, I.AETHER, I.FLINT).random(rnd), 1); say("Something glints on the hook!") }
            else -> say("It got away.")
        }
        wearTool(1)
        for (i in 0 until 10) particles.add(Particle(fishX, fishY + 0.9f, fishZ, rnd.nextFloat() * 2 - 1, rnd.nextFloat() * 3, rnd.nextFloat() * 2 - 1, 0.6f, 0xFFB8D8FF.toInt(), 0.06f))
    }

    // ================================================================= hud
    private fun publishHud(dt: Float) {
        val target = targetMob?.let { "${it.type.title}  ${it.hp}/${it.maxHp}" }
            ?: if (ray.hit) B.def(ray.block).name else if (ray.water) "Water" else ""
        val t = time
        val hours = ((t * 24 + 6) % 24); val hh = hours.toInt(); val mm = ((hours - hh) * 60).toInt()
        val place = Sanctum.near(seed, floor(player.x).toInt(), floor(player.z).toInt())?.let { if (player.y < Sanctum.FY + 8) "Sanctum, tier ${it.tier + 1}" else null }
            ?: Biome.names[world.gen.biome(floor(player.x).toInt(), floor(player.z).toInt())]
        val chart = if (inv.count(I.CHART) > 0 && sightT <= 0f) chartText() else null
        val now = System.currentTimeMillis()
        hud = Hud(
            hp.toInt().coerceAtLeast(0), maxHp, hunger.toInt(), thirst.toInt(), warmth.toInt(), mana.toInt(), maxMana, air,
            "Day $day, %02d:%02d".format(hh, mm), place, target, mineT, selected, if (spell >= 0) Sigil.entries[spell] else null,
            if (spell >= 0) (1f - spellCd / Sigil.entries[spell].cooldown).coerceIn(0f, 1f) else 0f, dead, !started,
            if (sightT > 0) sightText else null, chart, level, xp / (level * 12f), player.headInWater, daylight,
            messages.filter { now - it.at < 9000 }.map { it.text }, "${floor(player.x).toInt()}, ${floor(player.y).toInt()}, ${floor(player.z).toInt()}",
            currentQuest()?.title, currentQuest()?.let { q -> "${q.goal} (${q.progress(this).coerceAtMost(q.target)}/${q.target})" } ?: Quests.FINALE.takeIf { questIndex >= Quests.main.size }?.let { "Explore the endless weave." },
            currentQuest()?.pointer?.invoke(this)?.let { pt -> "${sqrt(dist2(player.x, player.z, pt[0], pt[1])).toInt()}m ${dirName(pt[0] - player.x, pt[1] - player.z)}" },
            tasks.filter { !it.done }.map { t -> "${t.title} (${(stat(t.key) - t.start).coerceIn(0, t.target)}/${t.target})" },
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
        val BUILD_BLOCKS = setOf(B.PLANKS, B.LOG, B.PALE_LOG, B.COBBLE, B.STONE_BRICK, B.BRICK, B.THATCH, B.GLASS, B.SANDSTONE, B.DOOR, B.STONE, B.DIRT, B.CLAY, B.LANTERN, B.LADDER)
        fun pack(x: Int, y: Int, z: Int): Long = ((x.toLong() and 0x3FFFFFF) shl 38) or ((y.toLong() and 0xFFF) shl 26) or (z.toLong() and 0x3FFFFFF)
        fun unpack(k: Long): Triple<Int, Int, Int> {
            var x = ((k shr 38) and 0x3FFFFFF).toInt(); if (x and 0x2000000 != 0) x = x or 0xFC000000.toInt()
            val y = ((k shr 26) and 0xFFF).toInt()
            var z = (k and 0x3FFFFFF).toInt(); if (z and 0x2000000 != 0) z = z or 0xFC000000.toInt()
            return Triple(x, y, z)
        }
    }
}
