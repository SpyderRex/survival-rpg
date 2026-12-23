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

/**
 * The airship your people build at a Skydock. It keeps itself above whatever is below, so you can't crash it:
 * the stick steers, Rise and Sink change height, and Land lowers it until you can climb down the rope ladder.
 */
class Sky(private val g: Game) {
    @Volatile var built = false
    var x = 0f; var y = 0f; var z = 0f; var yaw = 0f
    var speed = 0f; var bank = 0f; var bob = 0f
    @Volatile var flying = false
    @Volatile var landing = false
    /** Flying itself to your pin, or home. */
    @Volatile var auto = false
    private var coming = false
    private var alt = 0f; private var vx = 0f; private var vz = 0f; private var groundT = 0f; private var ground = 0f; private var hum = 0f
    var sink = false

    fun load() { if (g.stat("ship") == 1) { built = true; x = g.stat("ship_x") + 0.5f; y = g.stat("ship_y").toFloat(); z = g.stat("ship_z") + 0.5f; yaw = g.stat("ship_yaw") / 100f; if (g.stat("ship_fly") == 1) { flying = true; alt = y } } }
    fun store() { g.stats["ship"] = if (built) 1 else 0; if (!built) return; g.stats["ship_x"] = floor(x).toInt(); g.stats["ship_y"] = y.toInt(); g.stats["ship_z"] = floor(z).toInt(); g.stats["ship_yaw"] = (yaw * 100).toInt(); g.stats["ship_fly"] = if (flying) 1 else 0 }

    /** A Skydock is finished: the ship is waiting at the top. */
    fun moor(b: Building) {
        if (built) return
        val dx = intArrayOf(1, 0, -1, 0)[b.rot and 3]; val dz = intArrayOf(0, 1, 0, -1)[b.rot and 3]      // the open side of the platform
        built = true; x = b.cx + dx * 6.3f; z = b.cz + dz * 6.3f; y = b.y + 9.7f; yaw = atan2(dz.toFloat(), dx.toFloat())
        g.say("The mooring lines go taut. Your airship is ready!"); g.sound(Sfx.LEVEL)
        g.tip("ship", "Your city has an airship! Climb the Skydock or stand beneath the ship and tap Board, or tap Call ship anywhere and it comes to you. The stick steers; hold Rise or Sink to change height; tap Land to come down. It can fly itself to a pin on your map.")
    }

    private fun horiz(): Float = sqrt(g.dist2(x, z, g.player.x, g.player.z))
    fun canBoard() = built && !flying && !g.underground && !coming && horiz() < 7f && y - g.player.y in -4f..9f
    val callable get() = built && !flying && !coming && !g.underground && !g.deep.active && !canBoard()

    fun board() {
        if (!built || flying) return
        g.leaveMount(); g.cancelAct()
        flying = true; landing = false; auto = false; coming = false; alt = max(y, top(x, z) + 9f); vx = 0f; vz = 0f; speed = 0f
        g.sound(Sfx.DOOR, pitch = 0.7f); g.bump("fly"); g.say("You climb aboard. The ship lifts.")
        carry()
    }

    fun call() {
        if (!callable) return
        g.sound(Sfx.CHIME, pitch = 1.2f)
        // it comes out of the sky behind you rather than all the way from wherever you left it
        if (horiz() > 60f) { x = g.player.x - kotlin.math.cos(g.camYaw) * -34f; z = g.player.z - sin(g.camYaw) * -34f; y = max(g.player.y, top(x, z)) + 18f }
        coming = true; g.say("You raise a hand, and somewhere above, propellers answer.")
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
        if (bd > 30f) g.say("The ship glides toward open ground.")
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
        return m
    }

    fun fly(dt: Float, wantX: Float, wantZ: Float, mag: Float, rise: Boolean) {
        bob += dt
        var dx = 0f; var dz = 0f; var m = mag
        if (mag > 0.1f) { auto = false; if (landing && mag > 0.3f) landing = false; val l = sqrt(wantX * wantX + wantZ * wantZ).coerceAtLeast(0.01f); dx = wantX / l; dz = wantZ / l }
        else if (auto) {
            val tx = if (g.hasPin) g.pinX else g.homeX + 0.5f; val tz = if (g.hasPin) g.pinZ else g.homeZ + 0.5f
            val ex = tx - x; val ez = tz - z; val d = sqrt(ex * ex + ez * ez)
            if (d < 5f) { auto = false; g.say("You're above ${if (g.hasPin) g.pinName else "home"}. Tap Land to come down.") } else { dx = ex / d; dz = ez / d; m = min(1f, d / 14f) }
        } else if (landing && spot != null) { val s = spot!!; val ex = s[0] - x; val ez = s[1] - z; val d = sqrt(ex * ex + ez * ez); if (d < 1.2f) m = 0f else { dx = ex / d; dz = ez / d; m = min(0.8f, d / 12f + 0.08f) } }
        else m = 0f
        val sp = 15f * m
        // the land has to be there before you fly over it
        val ahead = sqrt(vx * vx + vz * vz)
        var limit = 1f
        if (ahead > 0.5f || m > 0f) { val ux = if (ahead > 0.5f) vx / ahead else dx; val uz = if (ahead > 0.5f) vz / ahead else dz
            if (!g.world.ready(floor(x + ux * 14f).toInt(), floor(z + uz * 14f).toInt())) limit = 0.1f else if (!g.world.ready(floor(x + ux * 30f).toInt(), floor(z + uz * 30f).toInt())) limit = 0.55f }
        vx += (dx * sp * limit - vx) * min(1f, dt * 1.6f); vz += (dz * sp * limit - vz) * min(1f, dt * 1.6f)
        x += vx * dt; z += vz * dt
        if (x > EDGE && z > EDGE) { if (x < z) x = EDGE else z = EDGE; vx = 0f; vz = 0f }      // the far corner of the sky belongs to the Deep
        speed = sqrt(vx * vx + vz * vz)
        if (speed > 0.6f) { val want = atan2(vz, vx); var da = want - yaw; while (da > PI_F) da -= 2 * PI_F; while (da < -PI_F) da += 2 * PI_F; yaw += da * min(1f, dt * 2f); bank += ((da * 0.5f).coerceIn(-0.22f, 0.22f) - bank) * min(1f, dt * 3f) } else bank *= 1f - min(1f, dt * 3f)
        // height: yours to choose, but never into anything
        groundT -= dt; if (groundT <= 0f) { groundT = 0.12f; val c = clearance(); if (c > 0f) ground = c }
        if (rise) { alt = min(Chunk.H + 18f, max(alt, y - 1f) + 9f * dt); landing = false }
        if (sink) alt = max(ground + 3f, min(alt, y + 1f) - 9f * dt)
        if (landing) alt = ground + (if (spot?.let { g.dist2(it[0], it[1], x, z) > 25f } == true) 8f else 4f)
        val floorY = ground + (if (landing) 4f else 3f)
        val target = max(alt, floorY)
        y += (target - y).coerceIn(-7f * dt, (if (floorY > y) 14f else 8f) * dt)
        if (landing && y < floorY + 0.4f && speed < 2.5f && spot?.let { g.dist2(it[0], it[1], x, z) < 16f } != false) { disembark(); return }
        carry()
        hum -= dt; if (hum <= 0f) { hum = 1.1f; g.sound(Sfx.PADDLE, pitch = 0.45f + speed * 0.012f) }
    }

    /** You stand at the wheel. */
    private fun carry() {
        val p = g.player; val c = kotlin.math.cos(yaw); val s = sin(yaw)
        p.x = x - c * 1.6f; p.z = z - s * 1.6f; p.y = y + 0.62f + sin(bob * 0.9f) * 0.12f
        p.vx = vx; p.vz = vz; p.vy = 0f; p.onGround = true; p.inWater = false; p.headInWater = false; p.fallSpeed = 0f
        if (speed > 0.6f || !g.fpView) p.yaw = yaw
    }

    private fun disembark() {
        val cx = floor(x).toInt(); val cz = floor(z).toInt()
        var best: FloatArray? = null; var bd = 1e9f
        for (dz in -5..5) for (dx in -5..5) {
            if (dx * dx + dz * dz > 34) continue
            val t = footing(cx + dx, cz + dz) ?: continue
            val d = dx * dx + dz * dz + abs(t - ground) * 1.5f
            if (d < bd) { bd = d; best = floatArrayOf(cx + dx + 0.5f, t, cz + dz + 0.5f) }
        }
        val b = best
        if (b == null) { landing = false; alt = y + 3f; g.say("Nowhere to set foot here. Find some open ground."); return }
        flying = false; landing = false; spot = null; vx = 0f; vz = 0f; speed = 0f; bank = 0f
        val p = g.player; p.x = b[0]; p.y = b[1] + 0.05f; p.z = b[2]; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f
        g.sound(Sfx.PLACE); g.say("You climb down the rope ladder. The ship waits here for you.")
        store()
    }

    /** When nobody is aboard: hang in the air, or answer a call. */
    fun idle(dt: Float) {
        if (!built || flying) return
        bob += dt
        if (!coming) return
        val dx = g.player.x - x; val dz = g.player.z - z; val d = sqrt(dx * dx + dz * dz)
        val t = max(top(x, z), g.player.y) + (if (d > 10f) 12f else 4.6f)
        y += (t - y).coerceIn(-8f * dt, 12f * dt)
        if (d > 2.5f) { val sp = min(17f, d * 1.3f + 2f); x += dx / d * sp * dt; z += dz / d * sp * dt; val want = atan2(dz, dx); var da = want - yaw; while (da > PI_F) da -= 2 * PI_F; while (da < -PI_F) da += 2 * PI_F; yaw += da * min(1f, dt * 2.5f); speed = sp }
        else { speed = 0f; if (abs(t - y) < 0.6f) { coming = false; g.say("The airship hangs overhead. Tap Board."); store() } }
    }
    private val PI_F = Math.PI.toFloat()
    private val EDGE = com.spyderrex.sigilwild.engine.DeepFloor.FAR - 700f
}
