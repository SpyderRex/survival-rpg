package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What you can fly here: the great slow ship, and the quick little one. */
enum class Craft(val pre: String, val title: String, val speed: Float, val push: Float, val turn: Float, val climb: Float, val clear: Float, val rest: Float, val seat: Float, val seatY: Float, val cam: Float, val eye: Float) {
    AIRSHIP("ship", "airship", 15f, 1.6f, 2f, 9f, 3f, 4.6f, -1.6f, 0.62f, 13f, 2.6f),
    SKIMMER("skim", "skimmer", 27f, 2.3f, 3.6f, 13f, 2.2f, 0.55f, -0.15f, 0.2f, 5.5f, 0.9f),
}

/**
 * The airship your people build at a Skydock. It keeps itself above whatever is below, so you can't crash it:
 * the stick steers, Rise and Sink change height, and Land lowers it until you can climb down the rope ladder.
 */
class Sky(private val g: Game, val kind: Craft = Craft.AIRSHIP) {
    private val ship get() = kind == Craft.AIRSHIP
    @Volatile var built = false
    var x = 0f; var y = 0f; var z = 0f; var yaw = 0f
    var speed = 0f; var bank = 0f; var bob = 0f
    @Volatile var flying = false
    @Volatile var landing = false
    /** Flying itself, to your pin, or home. Where it's going is settled when it sets out: a pin that's gone because you've arrived doesn't turn it round. */
    @Volatile var auto = false
        set(v) { if (v && !field) aim(); field = v && to != null }
    private var to: FloatArray? = null
    @Volatile var toName = ""; private set
    private fun aim() { if (g.hasPin) { to = floatArrayOf(g.pinX, g.pinZ); toName = g.pinName } else { val h = g.towns.main(); to = h?.let { floatArrayOf(it.cx, it.cz) }; toName = h?.name ?: "home" } }
    private var coming = false
    val onWay get() = coming
    private var alt = 0f; private var vx = 0f; private var vz = 0f; private var groundT = 0f; private var ground = 0f; private var hum = 0f
    var sink = false
    private var hover = 3f

    fun load() { val k = kind.pre; if (g.stat(k) == 1) { built = true; x = g.stat("${k}_x") + 0.5f; y = g.stat("${k}_y").toFloat(); z = g.stat("${k}_z") + 0.5f; yaw = g.stat("${k}_yaw") / 100f; if (g.stat("${k}_fly") == 1) { flying = true; alt = y } } }
    fun store() { val k = kind.pre; g.stats[k] = if (built) 1 else 0; if (!built) return; g.stats["${k}_x"] = floor(x).toInt(); g.stats["${k}_y"] = y.toInt(); g.stats["${k}_z"] = floor(z).toInt(); g.stats["${k}_yaw"] = (yaw * 100).toInt(); g.stats["${k}_fly"] = if (flying) 1 else 0 }
    /** Out of the air at once, wherever it was: you've gone somewhere else by other means. */
    fun drop() { if (!flying) return; flying = false; landing = false; auto = false; spot = null; vx = 0f; vz = 0f; speed = 0f; bank = 0f; store() }
    /** Folded into the ship's hold, and set down beside it on whatever world you've come to. */
    fun unpack(px: Float, py: Float, pz: Float) { if (!built) return; x = px + 5f; z = pz + 5f; y = py + 1f; coming = false; flying = false; store() }

    /** A Skydock is finished: the ship is waiting at the top. */
    fun moor(b: Building) {
        if (built) return
        if (!ship) {
            built = true; x = b.cx; z = b.cz; y = b.y + 1f; yaw = 0f; coming = false; store()
            g.say("The ${kind.title} hums, lifts a hand's width off the deck, and waits for you."); g.sound(Sfx.FANFARE); return
        }
        val dx = intArrayOf(1, 0, -1, 0)[b.rot and 3]; val dz = intArrayOf(0, 1, 0, -1)[b.rot and 3]      // the open side of the platform
        built = true; x = b.cx + dx * 6.3f; z = b.cz + dz * 6.3f; y = b.y + 9.7f; yaw = atan2(dz.toFloat(), dx.toFloat())
        g.say("The mooring lines go taut. Your airship is ready!"); g.sound(Sfx.FANFARE)
        g.tip("ship", "Your city has an airship! Climb the Skydock or stand beneath the ship and tap Board, or tap Call ship anywhere and it comes to you. The stick steers; hold Rise or Sink to change height; tap Land to come down. It can fly itself to a pin on your map.")
    }

    private fun horiz(): Float = sqrt(g.dist2(x, z, g.player.x, g.player.z))
    fun canBoard() = built && !flying && !g.aloft && !g.underground && !coming && horiz() < (if (ship) 7f else 3.2f) && y - g.player.y in -4f..9f
    val callable get() = built && !g.aloft && !coming && !g.underground && !g.deep.active && !g.space.active && !g.voyage.lifting && !g.voyage.landing && !g.rail.riding && !(ship && canBoard())

    fun board() {
        if (!built || g.aloft) return
        g.leaveMount(); g.cancelAct()
        flying = true; landing = false; auto = bound && g.hasPin; bound = false; coming = false; alt = max(y, top(x, z) + (if (ship) 9f else 3f)); hover = 3f; ground = max(1f, top(x, z)); vx = 0f; vz = 0f; speed = 0f
        if (ship) { g.sound(Sfx.DOOR, pitch = 0.7f); g.bump("fly"); g.say("You climb aboard. The ship lifts.") }
        else { g.sound(Sfx.CHIME, pitch = 0.7f); g.bump("skim"); g.tip("skimfly", "The stick steers, and it's quick. It follows the ground by itself and rises over trees and roofs; hold Rise or Sink to fly higher or lower. Tap Land to step off. Set a pin on the map, or tap Show me on anything, and it can fly itself there.") }
        carry()
    }

    /** Once you're aboard, it knows where you're going. */
    private var bound = false
    fun call(away: Boolean = false) {
        if (!callable) return
        bound = away; if (canBoard()) { board(); return }
        g.sound(Sfx.CHIME, pitch = 1.2f)
        // it comes out of the sky behind you rather than all the way from wherever you left it
        if (horiz() > (if (ship) 60f else 36f)) { x = g.player.x - kotlin.math.cos(g.camYaw) * -34f; z = g.player.z - sin(g.camYaw) * -34f; y = max(g.player.y, top(x, z)) + 18f }
        coming = true; g.say(if (ship) "You raise a hand, and somewhere above, propellers answer." else "You whistle. Something hums back.")
    }

    private var spot: FloatArray? = null
    /** Somewhere to stand in this column, or null: not water, treetops or anything that burns. */
    private fun footing(bx: Int, bz: Int): Float? {
        val t = top(bx + 0.5f, bz + 0.5f); if (t < 0f) return null
        val id = g.world.get(bx, t.toInt() - 1, bz); if (id == B.WATER || id == B.LEAVES || id == B.VIOLET_LEAVES || id == B.BLOSSOM_LEAVES || id == B.CACTUS || id == B.EMBER_VENT) return null
        return t.takeIf { g.player.free(g.world, bx + 0.5f, t, bz + 0.5f) }
    }
    fun land() {
        if (landing) { landing = false; spot = null; g.say("You level off."); return }
        // over water or treetops, glide to the nearest open ground
        val cx = floor(x).toInt(); val cz = floor(z).toInt(); var best: FloatArray? = null; var bd = 1e9f
        for (r in 0..28) { if (best != null && r * r > bd) break
            for (dz in -r..r) for (dx in -r..r) { if (max(abs(dx), abs(dz)) != r) continue; val d = (dx * dx + dz * dz).toFloat(); if (d < bd && footing(cx + dx, cz + dz) != null) { bd = d; best = floatArrayOf(cx + dx + 0.5f, cz + dz + 0.5f) } } }
        if (best == null) { g.say("Nothing but water below. Fly on until you see land."); return }
        landing = true; auto = false; spot = best
        if (bd > 30f) g.say("The ${if (ship) "ship" else "skimmer"} glides toward open ground.")
    }

    /** The highest solid thing in a column (roofs and treetops count). */
    private fun top(px: Float, pz: Float): Float {
        val bx = floor(px).toInt(); val bz = floor(pz).toInt()
        for (yy in Chunk.H - 1 downTo 1) { val id = g.world.get(bx, yy, bz); if (id < 0) return -1f; if (id != B.AIR && (B.solid[id] || id == B.WATER || id == B.LEAVES)) return yy + 1f }
        return 1f
    }
    private fun clearance(): Float {
        var m = top(x, z); val c = kotlin.math.cos(yaw); val s = sin(yaw)
        for (k in intArrayOf(-3, 3, 7)) m = max(m, top(x + c * k, z + s * k))
        if (speed > 3f) m = max(m, top(x + vx * 0.9f, z + vz * 0.9f))
        if (speed > 9f && !ship) for (t in floatArrayOf(0.35f, 0.6f, 1.25f)) m = max(m, top(x + vx * t, z + vz * t))
        return m
    }

    fun fly(dt: Float, wantX: Float, wantZ: Float, mag: Float, rise: Boolean) {
        bob += dt
        var dx = 0f; var dz = 0f; var m = mag
        if (mag > 0.1f) { auto = false; if (landing && mag > 0.3f) landing = false; val l = sqrt(wantX * wantX + wantZ * wantZ).coerceAtLeast(0.01f); dx = wantX / l; dz = wantZ / l }
        else if (auto) {
            if (g.hasPin && to.let { it == null || it[0] != g.pinX || it[1] != g.pinZ }) aim()
            val t = to ?: floatArrayOf(x, z); val ex = t[0] - x; val ez = t[1] - z; val d = sqrt(ex * ex + ez * ez)
            if (d < 5f) { auto = false; val n = toName; land(); g.say(if (landing) "Here's $n. Setting you down." else "You're above $n.") } else { dx = ex / d; dz = ez / d; m = min(1f, d / (if (ship) 14f else 26f) + (if (ship) 0f else 0.06f)) }
        } else if (landing && spot != null) { val s = spot!!; val ex = s[0] - x; val ez = s[1] - z; val d = sqrt(ex * ex + ez * ez); if (d < 1.2f) m = 0f else { dx = ex / d; dz = ez / d; m = min(0.8f, d / 12f + 0.08f) } }
        else m = 0f
        val sp = kind.speed * m
        // the land has to be there before you fly over it
        val ahead = sqrt(vx * vx + vz * vz)
        var limit = 1f
        if (ahead > 0.5f || m > 0f) { val ux = if (ahead > 0.5f) vx / ahead else dx; val uz = if (ahead > 0.5f) vz / ahead else dz
            if (!g.world.ready(floor(x + ux * 14f).toInt(), floor(z + uz * 14f).toInt())) limit = 0.1f else if (!g.world.ready(floor(x + ux * 30f).toInt(), floor(z + uz * 30f).toInt())) limit = if (ship) 0.55f else 0.32f
            else if (!ship && !g.world.ready(floor(x + ux * 46f).toInt(), floor(z + uz * 46f).toInt())) limit = 0.62f
            if (!ship && ground + kind.clear - y > 2.5f) limit = min(limit, 0.3f) }      // up and over first
        vx += (dx * sp * limit - vx) * min(1f, dt * kind.push); vz += (dz * sp * limit - vz) * min(1f, dt * kind.push)
        x += vx * dt; z += vz * dt
        if (x > EDGE && z > EDGE) { if (x < z) x = EDGE else z = EDGE; vx = 0f; vz = 0f }      // the far corner of the sky belongs to the Deep
        speed = sqrt(vx * vx + vz * vz)
        if (speed > 0.6f) { val want = atan2(vz, vx); var da = want - yaw; while (da > PI_F) da -= 2 * PI_F; while (da < -PI_F) da += 2 * PI_F; yaw += da * min(1f, dt * kind.turn); bank += ((da * (if (ship) 0.5f else 0.8f)).coerceIn(if (ship) -0.22f else -0.5f, if (ship) 0.22f else 0.5f) - bank) * min(1f, dt * 3f) } else bank *= 1f - min(1f, dt * 3f)
        // height: yours to choose, but never into anything
        groundT -= dt; if (groundT <= 0f) { groundT = 0.12f; val c = clearance(); if (c > 0f) ground = c }
        val floorY: Float
        if (ship) {
            if (rise) { alt = min(Chunk.H + 18f, max(alt, y - 1f) + 9f * dt); landing = false }
            if (sink) alt = max(ground + 3f, min(alt, y + 1f) - 9f * dt)
            if (landing) alt = ground + (if (spot?.let { g.dist2(it[0], it[1], x, z) > 25f } == true) 8f else 4f)
            floorY = ground + (if (landing) 4f else 3f)
            val target = max(alt, floorY)
            y += (target - y).coerceIn(-7f * dt, (if (floorY > y) 14f else 8f) * dt)
        } else {
            // it follows the land, as high above it as you like
            if (rise) { hover = min(Chunk.H + 24f - ground, hover + kind.climb * dt); landing = false }
            if (sink) hover = max(kind.clear, hover - kind.climb * dt)
            floorY = ground + (if (landing) kind.rest else kind.clear)
            val target = min(Chunk.H + 24f, if (landing) ground + (if (spot?.let { g.dist2(it[0], it[1], x, z) > 9f } == true) 3f else kind.rest) else ground + max(hover, kind.clear))
            val gap = target - y; y += (gap * min(1f, dt * 4.5f)).coerceIn(-13f * dt, (if (floorY > y) 30f else 15f) * dt)
        }
        if (landing && y < floorY + (if (ship) 0.4f else 0.8f) && speed < (if (ship) 2.5f else 4f) && spot?.let { g.dist2(it[0], it[1], x, z) < 16f } != false) { disembark(); return }
        carry()
        if (!ship && speed > 6f && g.rnd.nextFloat() < dt * 26f) { val c = kotlin.math.cos(yaw); val s = sin(yaw); val w = if (g.rnd.nextBoolean()) 0.6f else -0.6f; g.particles.add(Particle(x - c * 1.3f - s * w, y + 0.12f, z - s * 1.3f + c * w, -vx * 0.1f, -0.4f, -vz * 0.1f, 0.5f, 0xFF6AE8FF.toInt(), 0.07f, 0f, true)) }
    }

    /** You stand at the wheel. */
    private fun carry() {
        val p = g.player; val c = kotlin.math.cos(yaw); val s = sin(yaw)
        p.x = x + c * kind.seat; p.z = z + s * kind.seat; p.y = y + kind.seatY + sin(bob * (if (ship) 0.9f else 2.2f)) * (if (ship) 0.12f else 0.05f)
        p.vx = vx; p.vz = vz; p.vy = 0f; p.onGround = true; p.inWater = false; p.headInWater = false; p.fallSpeed = 0f
        if (speed > 0.6f || !g.fpView) p.yaw = yaw
    }

    private fun disembark() {
        val cx = floor(x).toInt(); val cz = floor(z).toInt()
        var best: FloatArray? = null; var bd = 1e9f
        for (dz in -5..5) for (dx in -5..5) {
            if (dx * dx + dz * dz > 34 || !ship && dx * dx + dz * dz < 4) continue
            val t = footing(cx + dx, cz + dz) ?: continue
            val d = dx * dx + dz * dz + abs(t - ground) * 1.5f
            if (d < bd) { bd = d; best = floatArrayOf(cx + dx + 0.5f, t, cz + dz + 0.5f) }
        }
        val b = best
        if (b == null) { landing = false; alt = y + 3f; g.say("Nowhere to set foot here. Find some open ground."); return }
        flying = false; landing = false; spot = null; vx = 0f; vz = 0f; speed = 0f; bank = 0f
        val p = g.player; p.x = b[0]; p.y = b[1] + 0.05f; p.z = b[2]; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f
        g.sound(Sfx.PLACE); if (ship) g.say("You climb down the rope ladder. The ship waits here for you.") else { y = footing(floor(x).toInt(), floor(z).toInt())?.plus(kind.rest) ?: (b[1] + kind.rest); g.say("You step off.") }
        store()
    }

    /** When nobody is aboard: hang in the air, or answer a call. */
    fun idle(dt: Float) {
        if (!built || flying) return
        bob += dt
        if (!coming) return
        val dx = g.player.x - x; val dz = g.player.z - z; val d = sqrt(dx * dx + dz * dz)
        val t = max(top(x, z), g.player.y) + (if (d > 10f) (if (ship) 12f else 5f) else kind.rest)
        y += (t - y).coerceIn((if (ship) -8f else -14f) * dt, 12f * dt)
        if (d > 2.5f) { val sp = min(if (ship) 17f else 24f, d * (if (ship) 1.3f else 2.2f) + 2f); x += dx / d * sp * dt; z += dz / d * sp * dt; val want = atan2(dz, dx); var da = want - yaw; while (da > PI_F) da -= 2 * PI_F; while (da < -PI_F) da += 2 * PI_F; yaw += da * min(1f, dt * 2.5f); speed = sp }
        else { speed = 0f; if (abs(t - y) < 0.6f) { coming = false; store(); if (ship) g.say("The airship hangs overhead. Tap Board.") else if (g.dialog == null && !g.dead && !g.raiding && g.mount == null) board() } }
    }
    private val PI_F = Math.PI.toFloat()
    private val EDGE = com.spyderrex.sigilwild.engine.DeepFloor.FAR - 700f
}
