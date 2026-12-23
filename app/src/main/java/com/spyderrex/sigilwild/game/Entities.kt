package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.World
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Anything with a body that moves through the voxel world. Position is the center of the feet. */
open class Body(var x: Float, var y: Float, var z: Float, val halfW: Float, val height: Float) {
    var vx = 0f; var vy = 0f; var vz = 0f
    var yaw = 0f
    var onGround = false
    var inWater = false; var headInWater = false
    var fallSpeed = 0f
    var walkPhase = 0f
    var stepUp = 1.05f

    fun solidAt(w: World, bx: Int, by: Int, bz: Int): Boolean {
        val id = w.get(bx, by, bz)
        return id < 0 || B.solid[id]
    }

    fun boxFree(w: World, x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): Boolean {
        for (by in floor(y0).toInt()..floor(y1 - 0.001f).toInt()) for (bz in floor(z0).toInt()..floor(z1 - 0.001f).toInt()) for (bx in floor(x0).toInt()..floor(x1 - 0.001f).toInt())
            if (solidAt(w, bx, by, bz)) return false
        return true
    }

    fun free(w: World, px: Float, py: Float, pz: Float) = boxFree(w, px - halfW, py, pz - halfW, px + halfW, py + height, pz + halfW)

    /** Moves with collision. Returns true if blocked horizontally. */
    fun move(w: World, dt: Float): Boolean {
        val feet = w.get(floor(x).toInt(), floor(y + 0.1f).toInt(), floor(z).toInt())
        val mid = w.get(floor(x).toInt(), floor(y + height * 0.5f).toInt(), floor(z).toInt())
        inWater = feet == B.WATER || mid == B.WATER
        headInWater = w.get(floor(x).toInt(), floor(y + height - 0.15f).toInt(), floor(z).toInt()) == B.WATER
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
        else if (onGround && vy <= 0 && free(w, nx, y + stepUp, z) && free(w, x, y + stepUp, z)) { y += stepUp; x = nx }
        else { vx = 0f; blocked = true }
        val nz = z + vz * dt
        if (free(w, x, y, nz)) z = nz
        else if (onGround && vy <= 0 && free(w, x, y + stepUp, nz) && free(w, x, y + stepUp, z)) { y += stepUp; z = nz }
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
}

class Mob(val type: MobType, x: Float, y: Float, z: Float, val level: Int = 0, val champion: Boolean = false) : Body(x, y, z, type.halfW * (if (champion) 1.25f else 1f), type.height * (if (champion) 1.25f else 1f)) {
    val id = nextId++
    val maxHp = ((type.hp + level * 10) * (if (champion) 3 else 1) * (if (type.hostile) hpMul else 1f)).toInt().coerceAtLeast(1)
    var npc: Npc? = null
    /** Someone who has noticed you want to talk stands still for a moment. */
    var attend = 0f
    var goalX = 0f; var goalZ = 0f; var hasGoal = false; var allyCd = 0f
    var barkT = 0f
    var raider = false; var archer = false
    var skillA = 3f; var skillB = 6f; var slamT = -1f
    var homeX = 0f; var homeZ = 0f
    // pets
    var tame = false; var sitting = false; var petName = ""; var petCd = 0f
    var burned = 0f; var slowT = 0f; var bleedT = 0f; var dotAcc = 0f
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
        @Volatile var stealth = 1f
        val CHAMPION_NAMES = listOf("Dread", "Ancient", "Grim", "Blighted", "Ravenous", "Thrice-Woken", "Hollow-Crowned", "Feral", "Ashen", "Wailing")
    }

    /** A tame animal: follows you (or sits where you told it), and goes where the game sends it to fight. */
    private fun petThink(w: World, p: Body, dt: Float, dist: Float, dx: Float, dz: Float, speed0: Float): Int {
        var wantX = 0f; var wantZ = 0f; var speed = speed0
        if (hasGoal) {
            val gx = goalX - x; val gz = goalZ - z; val gd = sqrt(gx * gx + gz * gz)
            if (gd > 1.2f) { wantX = gx / gd; wantZ = gz / gd; speed *= 1.2f }
        } else if (!sitting && dist > 3.2f) {
            wantX = dx / dist; wantZ = dz / dist; if (dist > 9f) speed *= 1.5f
        } else if (!sitting) {
            wanderT -= dt
            if (wanderT <= 0) { wanderT = 2f + Random.nextFloat() * 3f; wanderYaw = if (Random.nextFloat() < 0.6f) Float.NaN else Random.nextFloat() * 6.283f }
            if (!wanderYaw.isNaN()) { wantX = cos(wanderYaw) * 0.3f; wantZ = sin(wanderYaw) * 0.3f }
        }
        val accel = if (onGround) 10f else 3f
        vx += (wantX * speed - vx) * (accel * dt).coerceAtMost(1f)
        vz += (wantZ * speed - vz) * (accel * dt).coerceAtMost(1f)
        if (inWater) { vy += (2.5f - vy) * dt * 3f } else vy -= 26f * dt * grav
        val blocked = move(w, dt)
        if (blocked && onGround && (wantX != 0f || wantZ != 0f)) vy = 8.5f
        val sp = sqrt(vx * vx + vz * vz)
        if (sp > 0.2f) yaw = atan2(vz, vx) else if (sitting || dist < 3.2f) yaw = atan2(dz, dx)
        walkPhase += sp * dt * 3f
        return 0
    }

    val damage get() = ((type.damage + level * 2) * (if (champion) 1.5f else 1f) * dmgMul).toInt().coerceAtLeast(1)

    /** One AI + physics step. Returns damage dealt to the player this step. */
    fun think(w: World, p: Body, dt: Float, daylight: Float, rnd: Random, wardActive: Boolean, wardX: Float, wardZ: Float, wardR: Float = 6f): Int {
        if (dead) { deathT += dt; return 0 }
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
            val ground = w.surfaceY(floor(x).toInt(), floor(z).toInt())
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
        if (tame) return petThink(w, p, dt, dist, dx, dz, speed)
        // bears grow angry when you come too close
        if (type == MobType.BEAR && dist < 4.5f) aggro = true
        // skittish animals bolt when you run at them
        if (type.skittish && dist < (if (tracker) 4.5f else 7f) && (p.vx * p.vx + p.vz * p.vz) > (if (tracker) 22f else 12f)) flee = maxOf(flee, 2.5f)
        if (type.hostile || (type.neutral && aggro)) {
            val sees = type.hostile && dist < (if (daylight < 0.3f) 22f else 14f) * stealth && abs(p.y - y) < 8f
            if (sees) aggro = true
            if (dist > 40f) aggro = false
            if (wardActive) {
                val wdx = x - wardX; val wdz = z - wardZ
                val wd = sqrt(wdx * wdx + wdz * wdz)
                if (wd < wardR) { aggro = false; wantX = wdx / (wd + 0.01f); wantZ = wdz / (wd + 0.01f); speed *= 1.3f }
            }
            if (aggro && wantX == 0f && wantZ == 0f) {
                wantX = dx / (dist + 0.01f); wantZ = dz / (dist + 0.01f)
                if (dist < 1.2f + halfW && abs(p.y - y) < 1.8f + (if (champion) 0.5f else 0f)) {
                    wantX = 0f; wantZ = 0f
                    if (attackCd <= 0f) { attackCd = 1.1f; dealt = damage; attackAnim = 1f }
                }
            }
        } else if (flee > 0f) {
            wantX = -dx / (dist + 0.01f); wantZ = -dz / (dist + 0.01f); speed *= 1.6f
        }
        // people with somewhere to be
        if (hasGoal && (!type.hostile || (raider && !aggro))) {
            val gx = goalX - x; val gz = goalZ - z; val gd = sqrt(gx * gx + gz * gz)
            if (gd > 1.6f) { wantX = gx / gd; wantZ = gz / gd; if (gd > 6f) speed *= 1.5f } else { wantX = 0f; wantZ = 0f }
        }
        if (attend > 0f) attend -= dt
        if (type.person && (attend > 0f || !hasGoal) && (if (attend > 0f) 6.5f else 3.5f) > dist) { wantX = 0f; wantZ = 0f; yaw = atan2(dz, dx) }   // stop and face you when you come close
        if (wantX == 0f && wantZ == 0f && !aggro && !(type.person && (hasGoal || attend > 0f || dist < 3.5f))) {
            wanderT -= dt
            if (wanderT <= 0) { wanderT = 2f + rnd.nextFloat() * 4f; wanderYaw = if (rnd.nextFloat() < 0.4f) Float.NaN else rnd.nextFloat() * 6.283f }
            if (!wanderYaw.isNaN()) { wantX = cos(wanderYaw) * 0.5f; wantZ = sin(wanderYaw) * 0.5f }
        }
        val accel = if (onGround) 10f else 3f
        vx += (wantX * speed - vx) * (accel * dt).coerceAtMost(1f)
        vz += (wantZ * speed - vz) * (accel * dt).coerceAtMost(1f)
        if (inWater) { vy += (2.5f - vy) * dt * 3f } else vy -= 26f * dt * grav
        val blocked = move(w, dt)
        if (blocked && onGround && (wantX != 0f || wantZ != 0f)) vy = 8.5f
        val sp = sqrt(vx * vx + vz * vz)
        if (sp > 0.2f) yaw = atan2(vz, vx)
        allyCd -= dt; barkT -= dt
        walkPhase += sp * dt * 3f
        // hollows burn away in sunlight on the surface
        if (type == MobType.HOLLOW && !champion && daylight > 0.6f && y >= w.surfaceY(floor(x).toInt(), floor(z).toInt())) { hp -= (dt * 12).toInt().coerceAtLeast(if (rnd.nextFloat() < dt * 12) 1 else 0) ; if (hp <= 0) dead = true }
        return dealt
    }
}
