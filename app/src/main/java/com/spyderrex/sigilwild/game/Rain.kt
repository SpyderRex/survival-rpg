package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Rain and snow around you. A fixed set of columns moves along with you; each knows how high the ground, the water or the roof is under
 * it, and the graphics chip does the falling. Nothing is made or thrown away while it rains, however hard.
 * Afterwards the ground stays wet for a while, and sometimes a rainbow stands over it.
 */
class Rain(private val g: Game) {
    companion object { const val N = 480; const val SPAN = 26f }
    /** x, z, height of what it lands on, and a number of its own, for each column. */
    val columns = FloatArray(N * 4)
    /** How many are falling now, and a count that changes whenever they do. */
    @Volatile var count = 0; private set
    @Volatile var stamp = 0; private set
    @Volatile var snow = false; private set
    private val bx = IntArray(N); private val bz = IntArray(N); private var turn = 0; private var ready = false
    /** How wet the ground is (0 to 1): it takes a little while to soak, and longer to dry. */
    @Volatile var wet = 0f

    private fun ground(i: Int) {
        val x = floor(columns[i * 4]).toInt(); val z = floor(columns[i * 4 + 1]).toInt()
        columns[i * 4 + 2] = max(g.world.surfaceY(x, z), g.world.waterY(x, z)) + 1f
    }

    fun step(dt: Float, kind: Int, amount: Float) {
        val falling = kind == Weather.RAIN || kind == Weather.STORM || kind == Weather.SNOW
        wet = if (kind == Weather.RAIN || kind == Weather.STORM) min(1f, wet + dt * amount / 14f) else max(0f, wet - dt / 75f)
        bow(dt)
        if (!falling || amount <= 0.05f || g.worlds.away || g.underground) { count = 0; return }
        snow = kind == Weather.SNOW
        val n = (N * amount * (if (kind == Weather.STORM) 1f else if (snow) 0.8f else 0.7f)).toInt().coerceIn(0, N)
        if (!ready) { ready = true; for (i in 0 until N) { val cell = i * 379 % 676; bx[i] = cell % 26; bz[i] = cell / 26; columns[i * 4 + 3] = ((i * 0.61803f) % 1f); columns[i * 4 + 2] = -99f } }
        var changed = n != count
        for (i in 0 until N) {
            val x = bx[i] + 0.5f + SPAN * round((g.player.x - bx[i]) / SPAN); val z = bz[i] + 0.5f + SPAN * round((g.player.z - bz[i]) / SPAN)
            if (x != columns[i * 4] || z != columns[i * 4 + 1]) { columns[i * 4] = x; columns[i * 4 + 1] = z; ground(i); changed = true }
        }
        // the land changes under it now and then: a tree comes down, a roof goes up
        for (k in 0 until 5) { turn = (turn + 1) % N; val was = columns[turn * 4 + 2]; ground(turn); if (columns[turn * 4 + 2] != was) changed = true }
        count = n; if (changed) stamp++
    }

    // ------------------------------------------------------------------ after the rain
    /** How bright the rainbow is just now, and which way it stands. */
    @Volatile var bow = 0f; private set
    @Volatile var bowYaw = 0f; private set
    private var bowT = 0f; private var hadRain = 0f; private var side = 0.645f
    /** Where it comes down, while it lasts. */
    var footX = 0f; private set; var footZ = 0f; private set; var foot = false; private set

    private fun bow(dt: Float) {
        val sky = g.localWeather(); val raining = sky == Weather.RAIN || sky == Weather.STORM; if (sky == Weather.SNOW) bowT = 0f
        if (raining) { hadRain = min(200f, hadRain + dt); bowT = 0f }
        else if (hadRain > 25f && g.weatherAmt < 0.45f && !g.worlds.away) {
            hadRain = 0f
            if (!g.underground && g.time in 0.05f..0.42f && !g.space.active) begin()
        }
        if (bowT > 0f) {
            // it comes down where it says it does, wherever you look from
            if (foot && g.dist2(footX, footZ, g.player.x, g.player.z) > 18f * 18f) { var d = atan2(footZ - g.player.z, footX - g.player.x) - side - bowYaw; while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat(); bowYaw += d * min(1f, dt * 2f) }
            bowT -= dt; if (g.worlds.away || g.daylight < 0.3f) bowT = 0f
            if (foot && g.dist2(footX, footZ, g.player.x, g.player.z) < 24f * 24f && g.rnd.nextFloat() < dt * 22f) {
                val y = g.world.surfaceY(floor(footX).toInt(), floor(footZ).toInt()) + 1f; val a = g.rnd.nextFloat() * 6.283f; val r = g.rnd.nextFloat() * 1.3f
                g.particles.add(Particle(footX + cos(a) * r, y + g.rnd.nextFloat() * 0.5f, footZ + sin(a) * r, 0f, 1.6f + g.rnd.nextFloat(), 0f, 2.2f, HUES[g.rnd.nextInt(HUES.size)], 0.07f, -0.2f, true))
            }
        } else if (foot) { foot = false; if (g.hasPin && abs(g.pinX - footX) < 1f && abs(g.pinZ - footZ) < 1f) g.hasPin = false }
        val want = if (bowT > 0f) min(1f, bowT / 20f) * g.daylight.coerceIn(0f, 1f) else 0f
        bow += (want - bow) * min(1f, dt / 3f)
    }
    private val HUES = intArrayOf(0xFFFF6A5A.toInt(), 0xFFFFB050.toInt(), 0xFFFFE870.toInt(), 0xFF80E890.toInt(), 0xFF70B8FF.toInt(), 0xFFC090FF.toInt())

    fun begin() {
        // it always stands across from the sun
        val a = (g.time * 2 * PI).toFloat(); bowYaw = atan2(-0.25f, -cos(a)); bowT = 260f; foot = false
        for (k in 0 until 24) {
            side = if (g.rnd.nextBoolean()) 0.645f else -0.645f; val d = 60f + g.rnd.nextFloat() * 45f + k
            val x = g.player.x + cos(bowYaw + side) * d; val z = g.player.z + sin(bowYaw + side) * d; val gx = floor(x).toInt(); val gz = floor(z).toInt()
            if (g.world.gen.waterLevel(gx, gz) >= 0 || g.world.gen.height(gx, gz) <= 31 || com.spyderrex.sigilwild.engine.Sanctum.near(g.seed, gx, gz) != null) continue
            footX = gx + 0.5f; footZ = gz + 0.5f; foot = true; break
        }
        g.say(if (foot) "The rain moves off, and a rainbow comes down ${g.dirName(footX - g.player.x, footZ - g.player.z)} of here. It won't stay long." else "The rain moves off. A rainbow stands over the land.")
        if (foot) g.tip("rainbow", "After rain, a rainbow sometimes touches the ground nearby. Reach the place where it comes down before it fades, and touch the light. It leaves something behind.")
    }
    /** One line for the screen while there's still time. */
    fun line(): String? = if (!foot || bowT <= 0f) null else { val d = sqrt(g.dist2(footX, footZ, g.player.x, g.player.z)).toInt(); "Rainbow's end: " + (if (d < 6) "touch the light" else "${d}m ${g.dirName(footX - g.player.x, footZ - g.player.z)}") + "  ${(bowT / 60).toInt()}:${"%02d".format((bowT % 60).toInt())}" }
    fun act(): Game.WorldAct? = if (!foot || g.dist2(footX, footZ, g.player.x, g.player.z) > 9f) null else Game.WorldAct("Touch\nlight") {
        foot = false; bowT = min(bowT, 14f); g.bump("rainbow"); g.gainXp(10); g.sound(Sfx.LEVEL)
        for (k in 0 until 50) { val a = k * 0.126f; g.particles.add(Particle(footX, g.player.y + 0.4f, footZ, cos(a) * 3f, 3f + g.rnd.nextFloat() * 3f, sin(a) * 3f, 1.4f, HUES[k % HUES.size], 0.09f, 5f, true)) }
        g.glows.add(Glow(footX, g.player.y + 1.5f, footZ, 1.6f, 1.2f, 1.1f, 1.3f, 12f))
        g.give(I.GLIMMER, 3 + g.rnd.nextInt(3)); g.give(I.SILVER, 10 + g.rnd.nextInt(12))
        val extra = when (g.rnd.nextInt(5)) { 0 -> I.AETHER to 2; 1 -> I.ECHO to 1; 2 -> I.HEAL_DRAUGHT to 2; 3 -> I.CLOTH to 3; else -> B.GLASS to 6 }; g.give(extra.first, extra.second)
        if (g.hasPin && abs(g.pinX - footX) < 1f && abs(g.pinZ - footZ) < 1f) g.hasPin = false
        g.say("The color runs through your fingers like water, and leaves its weight in your hands.")
    }
}
