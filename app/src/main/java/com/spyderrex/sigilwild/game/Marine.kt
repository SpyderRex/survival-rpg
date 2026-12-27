package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Basin
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.SeaSpot
import com.spyderrex.sigilwild.engine.Seas
import com.spyderrex.sigilwild.engine.Under
import com.spyderrex.sigilwild.engine.WorldKind
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What you go down in. Bigger, and deeper, each time it's rebuilt; and in the end, perhaps, something that was never built at all. */
class Craft3 {
    var mark = 0; var skin = 0
    var x = 0f; var y = 0f; var z = 0f; var yaw = 0f; var vx = 0f; var vy = 0f; var vz = 0f
    var spin = 0f; var arm = 0f; var pitch = 0f; var bank = 0f; var bob = 0f; var cd = 0f
    /** Which world it's on. */
    var at = 0L
    @Volatile var lamps = true; @Volatile var charge = 100f; @Volatile var hull = 100f; @Volatile var flat = false
    /** Which of them it is just now: the whale counts as the fourth. */
    val k get() = if (skin == 1) 4 else mark
    val name get() = names[k]; val deep get() = deeps[k]; val hullMax get() = hulls[k]
    companion object {
        val names = listOf("a submersible", "the Thimble", "the Lanternfish", "the Fathomer", "the Hearthback")
        val kinds = listOf("", "Diving bell", "Submersible", "Deep-sea submersible", "A whale, who doesn't mind")
        val deeps = intArrayOf(0, 32, 132, 330, 400); val hulls = floatArrayOf(100f, 100f, 200f, 360f, 600f)
        val speeds = floatArrayOf(0f, 5.8f, 8.6f, 11.5f, 13.5f); val lifts = floatArrayOf(0f, 3.4f, 5.4f, 7.6f, 8.5f); val hours = floatArrayOf(1f, 7f, 12f, 22f, 1e6f)
        val wide = floatArrayOf(0.9f, 0.95f, 1.0f, 1.25f, 1.7f); val tall = floatArrayOf(1.9f, 1.9f, 2.4f, 2.9f, 3.4f); val draft = floatArrayOf(1f, 1.25f, 1.7f, 2.2f, 2.6f); val seat = floatArrayOf(0.2f, 0.15f, 0.3f, 0.5f, 3.3f); val cam = floatArrayOf(0f, 3.2f, 5f, 7.5f, 9f)
        /** With a wall behind you the view comes in close; nearer than this, all you'd see is her own stern, so she isn't drawn. */
        val hides = floatArrayOf(0f, 2.8f, 4f, 5.8f, 6.8f); val roof = floatArrayOf(0f, 3.3f, 4.2f, 5.4f, 5f)
        val costs = listOf(emptyList(), listOf(I.IRON to 10, I.PGLASS to 3, I.LEATHER to 4, I.BRASS_INGOT to 4), listOf(I.STEEL to 14, I.PGLASS to 8, I.BRASS_INGOT to 10, I.GLIMMER to 10, I.PEARL to 2), listOf(I.STEEL to 30, I.PGLASS to 16, I.CIRCUIT to 4, I.AETHER to 12, I.PEARL to 8, I.GEL to 12))
    }
}

/** What the sea page and the gauges show. */
class SeaHud(val kind: Int, val depth: Int, val deepest: Int, val charge: Float, val hull: Float, val lamps: Boolean, val name: String, val warn: String?, val auto: String?, val guns: Boolean, val sonar: Boolean, val dive: Boolean)

/**
 * The deep water, and you in it. It keeps track of how far down you are and which stretch of the sea that is, carries you from one to the next
 * without your noticing, and looks after what you dive in, what you find, and who lives there.
 */
class Marine(private val g: Game) {
    val life = SeaLife(g); val sub = Craft3(); val port = Harbors(g); val ship get() = port.ship
    private val r get() = g.rnd; private val gen get() = g.world.gen

    // ------------------------------------------------------------------ where you are
    /** 0 at the top, and then one more for each stretch below. */
    @Volatile var layer = 0; private set
    @Volatile var basin: Basin? = null; private set
    /** How far out from the shore, and how deep the water is under you. */
    @Volatile var out = -999f; private set; @Volatile var deepHere = 0; private set
    @Volatile var near = false; private set
    val under get() = layer > 0
    /** Where you'd be on a map, however far down you are. */
    val mx get() = g.player.x - Under.ox(layer); val mz get() = g.player.z - Under.oz(layer)
    private val level get() = basin?.level ?: (if (g.worlds.away) gen.alienSea else Chunk.SEA)
    /** The surface, in this stretch's own measure (some way over your head, from the second one down). */
    val surface: Float get() = level + 1f + Under.STEP * layer
    val top: Float get() = if (layer == 0) level + 1f else Chunk.H.toFloat()
    fun depth(y: Float) = surface - y
    @Volatile var diving = false; private set
    val sailing get() = port.sailing
    /** In something, on the water or under it. */
    val aboard get() = diving || sailing
    val quiet get() = diving && !sub.lamps && pace < 3f
    val pace: Float get() = if (diving) sqrt(sub.vx * sub.vx + sub.vz * sub.vz) else if (sailing) ship.speed else sqrt(g.player.vx * g.player.vx + g.player.vz * g.player.vz)
    val heading: Float get() = if (diving) sub.yaw else if (sailing) ship.yaw else g.player.yaw
    /** For a little while nothing down here bothers with you. */
    var safeT = 0f
    private var tick = 0f; private var beat = 0f; private var ink = 0f; private var snowT = 0f; private var kindT = 0f

    private fun where() {
        val p = g.player; layer = if (g.deep.active || g.space.active) 0 else Under.layer(p.x, p.z)
        if (g.deep.active || g.space.active || !gen.seas.any) { basin = null; out = -999f; near = false; deepHere = 0; return }
        val x = floor(mx).toInt(); val z = floor(mz).toInt(); val b = gen.seas.at(x, z)
        if (b == null) { basin = null; out = -999f; near = false; deepHere = 0; return }
        val wl = gen.waterLevel(x, z); deepHere = if (wl > 0) wl - gen.bed(x, z) else 0
        out = if (b.kind != Basin.WIDE) b.inside(x, z) else if (deepHere > 0) 60f else if ((0 until 8).any { k -> gen.waterLevel(x + (cos(k * 0.785f) * 16).toInt(), z + (sin(k * 0.785f) * 16).toInt()) > 0 }) 0f else -999f
        near = layer > 0 || out > -16f || aboard; basin = if (near || out > -45f) b else null
    }

    // ------------------------------------------------------------------ how it looks
    private val kind get() = g.worlds.planet?.kind ?: WorldKind.HOME
    private fun clear() = when (kind) { WorldKind.HOME -> 46f; WorldKind.OCEAN -> 54f; WorldKind.EMBER -> 27f; WorldKind.CRYSTAL -> 60f; WorldKind.FUNGAL -> 33f; WorldKind.CLOCKWORK -> 36f; WorldKind.ICE -> 56f; WorldKind.WATCHER -> 30f; WorldKind.AXIOM -> 64f; else -> 44f }
    private val camDepth get() = max(0f, surface - g.camPos[1])
    /** Is the camera in the water? (What you see through, not where you are.) */
    val eyeWet: Boolean get() { if (g.space.active || g.deep.active) return false; val c = g.camPos; if (layer > 0) return true; val b = g.world.get(floor(c[0]).toInt(), floor(c[1]).toInt(), floor(c[2]).toInt()); return b >= 0 && B.wet[b] }
    val sight: Float get() { val d = camDepth; val a = clear(); val f = a + (31f - a) * (d / 110f).coerceIn(0f, 1f) + (if (diving && sub.lamps && d > 25f) 5f else 0f) + (if (inCity) 12f else 0f); return (if (ink > 0f) f + (6f - f) * min(1f, ink) else f) }
    private val mk = FloatArray(3)
    fun murk(dl: Float): FloatArray {
        val d = camDepth; val w = g.worlds.planet?.water; val day = 0.16f + 0.84f * dl
        val c = when (kind) { WorldKind.HOME, WorldKind.OCEAN -> floatArrayOf(0.07f, 0.4f, 0.56f); WorldKind.EMBER -> floatArrayOf(0.62f, 0.22f, 0.06f); else -> if (w == null) floatArrayOf(0.07f, 0.4f, 0.56f) else floatArrayOf(0.1f + 0.3f * w[0], 0.12f + 0.34f * w[1], 0.14f + 0.42f * w[2]) }
        val u = water; for (i in 0..2) { val floorK = when (kind) { WorldKind.EMBER -> floatArrayOf(0.2f, 0.05f, 0.015f)[i]; else -> (if (inCity) floatArrayOf(0.008f, 0.05f, 0.075f) else floatArrayOf(0.007f, 0.022f, 0.046f))[i] }; mk[i] = c[i] * day * exp(-u[4 + i] * d * 0.8f) + floorK }
        if (ink > 0f) for (i in 0..2) mk[i] *= 1f - 0.9f * min(1f, ink); return mk
    }
    private val bel = FloatArray(4)
    /** What you'd see looking down through deep water from above it: more water, and how sure of that you can be. */
    fun below(dl: Float): FloatArray { val c = when (kind) { WorldKind.HOME, WorldKind.OCEAN -> floatArrayOf(0.05f, 0.2f, 0.4f); WorldKind.EMBER -> floatArrayOf(0.7f, 0.22f, 0.05f); else -> g.worlds.planet?.water?.let { floatArrayOf(0.05f + 0.16f * it[0], 0.08f + 0.2f * it[1], 0.12f + 0.28f * it[2]) } ?: floatArrayOf(0.05f, 0.2f, 0.4f) }; val k = 0.14f + 0.86f * dl; for (i in 0..2) bel[i] = c[i] * k; bel[3] = if (near && basin != null && !g.deep.active) ((out + 16f) / 30f).coerceIn(0f, 1f) else 0f; return bel }
    private val wat = FloatArray(7)
    /** Where the surface is, whether this is one of the lower stretches, how the light ripples, what glows, and how quickly each color goes. */
    val water: FloatArray get() {
        wat[0] = surface; wat[1] = if (layer > 0) 1f else 0f; wat[2] = if (kind == WorldKind.EMBER) 0f else 1.5f; wat[3] = if (kind == WorldKind.EMBER) 0.3f else 0f
        when (kind) { WorldKind.EMBER -> { wat[4] = 0.012f; wat[5] = 0.05f; wat[6] = 0.09f }; WorldKind.FUNGAL, WorldKind.WATCHER -> { wat[4] = 0.05f; wat[5] = 0.045f; wat[6] = 0.026f }; WorldKind.CLOCKWORK -> { wat[4] = 0.03f; wat[5] = 0.03f; wat[6] = 0.05f }; WorldKind.CRYSTAL -> { wat[4] = 0.03f; wat[5] = 0.036f; wat[6] = 0.017f }; else -> { wat[4] = 0.075f; wat[5] = 0.03f; wat[6] = 0.019f } }; return wat
    }
    /** Weed and coral take after the world they grow on. */
    val flora: FloatArray? get() = g.worlds.planet?.let { p -> if (p.kind == WorldKind.OCEAN) null else FloatArray(3) { i -> 0.45f + 0.7f * p.leaf[i] } }
    fun lamps(f: (Float, Float, Float, Float, Float, Float, Float) -> Unit) {
        val s = sub; if (s.mark > 0 && s.lamps && !s.flat && (diving || g.dist2(s.x, s.z, g.player.x, g.player.z) < 40f * 40f && here) && (depth(s.y) > 6f || g.daylight < 0.4f)) { val c = cos(s.yaw); val n = sin(s.yaw); val y = s.y + 1f; val d = -sin(s.pitch); val o = Craft3.wide[s.k]; f(s.x + c * (o + 4.5f), y - 0.5f - d * 3f, s.z + n * (o + 4.5f), 13f, 1.15f, 1.1f, 0.92f); if (diving) f(s.x + c * (o + 13f), y - 1.5f - d * 9f, s.z + n * (o + 13f), 17f, 0.95f, 0.95f, 0.85f) }
        if (ship.mark > 0 && ship.here && g.daylight < 0.4f && layer == 0) { val v = ship; f(v.x + cos(v.yaw) * v.len * 0.8f, v.y + 3f, v.z + sin(v.yaw) * v.len * 0.8f, 15f, 1f, 0.8f, 0.5f) }
    }
    /** The submersible is on this world, somewhere. */
    val here get() = sub.mark > 0 && sub.at == g.worlds.id

    // ------------------------------------------------------------------ from one stretch to the next
    /** Which stretch to have ready, and draw a little of: [chunks east, chunks south, how much higher its ground lies than it should look]. Null when you're nowhere near the join. */
    @Volatile var beside: IntArray? = null; private set
    private fun ready(dt: Float) {
        val p = g.player; val y = if (diving) sub.y else p.y; var to = -1
        if (near && basin != null && (p.inWater || diving || layer > 0)) { if (layer < Under.MOST && y < 46f && deepBelow()) to = layer + 1 else if (layer > 0 && y > 46f) to = layer - 1 }
        if (to < 0) { if (g.world.also != null) g.world.also = null; beside = null; return }
        val dx = Under.ox(to) - Under.ox(layer); val dz = Under.oz(to) - Under.oz(layer); g.world.also = intArrayOf(floor((p.x + dx) / 16f).toInt(), floor((p.z + dz) / 16f).toInt(), min(3, g.world.radius)); beside = intArrayOf(dx / 16, dz / 16, (to - layer) * Under.STEP)
        if (y < Under.LOW && to > layer) step(to, dx, dz) else if (y > Under.HIGH + 1.5f && to < layer) step(to, dx, dz)
    }
    /** Is there anything under this stretch, hereabouts, but rock? */
    private fun deepBelow(): Boolean { val x = floor(mx).toInt(); val z = floor(mz).toInt(); val need = level - Under.STEP * layer; if (gen.waterLevel(x, z) > 0 && gen.bed(x, z) + Under.STEP * layer < 3) return true; for (k in 0 until 8) if (gen.bed(x + (cos(k * 0.785f) * 14).toInt(), z + (sin(k * 0.785f) * 14).toInt()) + Under.STEP * layer < 3 && need > -999) return true; return false }
    private fun step(to: Int, dx: Int, dz: Int) {
        val p = g.player; val dy = (to - layer) * Under.STEP.toFloat(); val fx = dx.toFloat(); val fz = dz.toFloat()
        val bx = floor(p.x + fx).toInt(); val bz = floor(p.z + fz).toInt(); if (!g.world.readyAround(p.x + fx, p.z + fz, 1)) { if (diving) { sub.y = sub.y.coerceIn(1f, Under.HIGH + 1.4f); sub.vy = 0f }; return }
        val y = (if (diving) sub.y else p.y) + dy; val b = g.world.get(bx, floor(y + 0.6f).toInt(), bz); if (b >= 0 && !B.wet[b]) return
        p.x += fx; p.z += fz; p.y += dy; if (diving) { sub.x += fx; sub.z += fz; sub.y += dy }; g.camPos[0] += fx; g.camPos[1] += dy; g.camPos[2] += fz
        for (m in g.mobs) if (m.fin != null || m.inWater && g.dist2(m.x + fx, m.z + fz, p.x, p.z) < 40f * 40f) { m.x += fx; m.z += fz; m.y += dy; m.homeX += fx; m.homeZ += fz }
        for (q in g.particles) { q.x += fx; q.z += fz; q.y += dy }; for (q in g.projectiles) { q.x += fx; q.z += fz; q.y += dy }; for (d in g.drops) if (g.dist2(d.x + fx, d.z + fz, p.x, p.z) < 900f) { d.x += fx; d.z += fz; d.y += dy }
        g.world.update(p.x, p.z); where(); ready(0f)
    }

    // ------------------------------------------------------------------ every moment
    fun step(dt: Float) {
        if (!g.started || g.deep.active) { if (near) where(); return }
        tick -= dt; if (tick <= 0f) { tick = 0.25f; where() }; safeT -= dt; if (ink > 0f) ink -= dt * 0.4f
        sub.bob += dt; if (sub.arm > 0f) { sub.arm += dt * 2.6f; if (sub.arm >= 1f) sub.arm = 0f }; if (sub.cd > 0f) sub.cd -= dt
        port.step(dt); ready(dt)
        if (near) { life.step(dt); adrift(dt); swimmer(dt) }
        rest(dt); beat -= dt; if (beat <= 0f) { beat = 0.5f; if (near) look(); if (diving) reach() ; lesson() }
    }
    private fun wet(x: Float, y: Float, z: Float): Boolean { val b = g.world.get(floor(x).toInt(), floor(y).toInt(), floor(z).toInt()); return b >= 0 && B.wet[b] }
    fun bubble(x: Float, y: Float, z: Float, n: Int) { if (g.particles.size < 700) for (k in 0 until n) g.particles.add(Particle(x + r.nextFloat() * 0.5f - 0.25f, y, z + r.nextFloat() * 0.5f - 0.25f, r.nextFloat() * 0.6f - 0.3f, 1.2f + r.nextFloat(), r.nextFloat() * 0.6f - 0.3f, 1.4f + r.nextFloat(), 0xFFCFF2FF.toInt(), 0.035f + r.nextFloat() * 0.04f, -0.6f)) }
    fun splash(x: Float, z: Float, k: Float) { if (layer > 0) return; g.sound(Sfx.SPLASH, x, z, (1.25f - k * 0.2f).coerceIn(0.55f, 1.3f)); val n = (8 * k).toInt().coerceIn(6, 34); for (q in 0 until n) { val a = r.nextFloat() * 6.283f; val v = 0.6f + r.nextFloat() * k * 1.4f; g.particles.add(Particle(x + cos(a) * k * 0.3f, top, z + sin(a) * k * 0.3f, cos(a) * v, 2f + r.nextFloat() * 2.6f * k, sin(a) * v, 0.9f, 0xFFDDEEF6.toInt(), 0.09f, 9f)) } }
    fun inky() { ink = 2.2f; g.sound(Sfx.SLIME, pitch = 0.6f) }
    fun shove(x: Float, y: Float, z: Float) { if (diving) { sub.vx += x; sub.vy += y; sub.vz += z } else { g.player.vx += x; g.player.vz += z } }
    /** What drifts down, and what rises: it never stops, and there's no wind to carry it off. */
    private fun adrift(dt: Float) {
        if (!eyeWet) return; val c = g.camPos; val d = camDepth; if (r.nextFloat() < dt * 14f && g.particles.size < 600) { val a = r.nextFloat() * 6.283f; val q = 2f + r.nextFloat() * 13f; val x = c[0] + g.camDir[0] * 6f + cos(a) * q; val z = c[2] + g.camDir[2] * 6f + sin(a) * q; val y = c[1] + r.nextFloat() * 9f - 3f
            if (wet(x, y, z)) g.particles.add(if (d > 50f && r.nextFloat() < 0.35f) Particle(x, y, z, r.nextFloat() * 0.3f - 0.15f, 0.05f, r.nextFloat() * 0.3f - 0.15f, 2.6f, (0xFF000000 or life.here[(floor(x).toInt() and 7) % life.here.size].glow).toInt(), 0.035f, 0f, true) else Particle(x, y, z, r.nextFloat() * 0.2f - 0.1f, -0.25f, r.nextFloat() * 0.2f - 0.1f, 4f, 0xFFC8D8DC.toInt(), 0.022f, 0f)) }
        kindT -= dt; if (kindT <= 0f) { kindT = 0.22f; vent?.let { v -> for (k in 0 until 3) g.particles.add(Particle(v[0] + 0.5f + r.nextFloat() * 0.4f - 0.2f, v[1] + 1f, v[2] + 0.5f + r.nextFloat() * 0.4f - 0.2f, r.nextFloat() * 0.5f - 0.25f, 2.4f + r.nextFloat(), r.nextFloat() * 0.5f - 0.25f, 2.2f, 0xFF2C2A30.toInt(), 0.2f, 0f)) } }
    }

    // ------------------------------------------------------------------ you, with nothing round you but water
    private fun gear(): Int = (if (g.equip[Slot.HEAD] == I.DIVE_HELM) 1 else 0) + (if (g.equip[Slot.BODY] == I.DEEP_SUIT) 2 else 0)
    /** How long a breath lasts, and how far down you can take it. */
    val breath: Float get() = floatArrayOf(14f, 100f, 60f, 330f)[gear()]; val swimDeep: Int get() = intArrayOf(18, 42, 60, 160)[gear()]
    val fins get() = gear() > 0
    private var squeeze = 0f
    private fun swimmer(dt: Float) {
        val p = g.player; if (aboard || !p.inWater) return; val d = depth(p.y + 1.6f)
        if (d > 3f) { if (r.nextFloat() < dt * 1.6f) bubble(p.x, p.y + 1.5f, p.z, 3); if (g.stat("dived") < d.toInt()) g.stats["dived"] = d.toInt() }
        if (d > swimDeep) { squeeze += dt; if (squeeze > 0.9f) { squeeze = 0f; g.hurt(3f + (d - swimDeep) * 0.25f, "the weight of the water"); g.tip("squeeze", "The water presses harder the deeper you go. ${if (gear() == 0) "A diving helmet lets you go deeper and stay longer. For the real deeps, you'll need a submersible." else "This is as deep as your suit goes. For the real deeps, you'll need a submersible."}") } } else squeeze = 0f
        if (d > 2f && g.air < 4f) g.tip("breath", "Your breath is running out. Hold Jump to swim up. A diving helmet holds a lot more, and in a submersible you needn't think about it at all.")
    }

    // ------------------------------------------------------------------ the submersible
    private val body = Body(0f, 0f, 0f, 1f, 2f)
    /** Sea ice gives way to anything heavy: whatever of it is in this box is water again. */
    fun thaw(x: Float, z: Float, w: Float, h: Float) {
        val wl = level; if (layer != 0 || wl <= 0) return; var n = 0
        for (bz in floor(z - w).toInt()..floor(z + w).toInt()) for (bx in floor(x - w).toInt()..floor(x + w).toInt()) for (y in wl..floor(wl + h).toInt()) if (g.world.get(bx, y, bz) == B.ICE && gen.waterLevel(bx, bz) == wl && gen.seas.at(bx, bz) != null) { g.world.set(bx, y, bz, if (y == wl) B.WATER else B.AIR); n++; if (g.particles.size < 600 && n % 2 == 0) g.particles.add(Particle(bx + 0.5f, y + 1f, bz + 0.5f, r.nextFloat() * 3f - 1.5f, 2f + r.nextFloat() * 2f, r.nextFloat() * 3f - 1.5f, 0.8f, 0xFFD8F0FF.toInt(), 0.16f, 9f)) }
        if (n > 0 && crack <= 0f) { crack = 0.7f; g.sound(Sfx.ICE, pitch = 0.75f + r.nextFloat() * 0.2f); g.tip("icebreak", "The ice gives way. It's good to have something heavy.") }
    }
    var crack = 0f; private var thawT = 0f
    /** Whether there's any ice about, to spare looking for it on every warm world. */
    val icy get() = kind == WorldKind.ICE || kind == WorldKind.HOME && g.world.gen.biome(mx.toInt(), mz.toInt()) == Biome.TUNDRA
    private fun fits(x: Float, y: Float, z: Float): Boolean {
        val s = sub; val w = Craft3.wide[s.k]; val h = Craft3.tall[s.k]; if (!body.boxFree(g.world, x - w, y + 0.05f, z - w, x + w, y + h, z + w)) return false
        val b = g.world.get(floor(x).toInt(), floor(y + 0.4f).toInt(), floor(z).toInt()); return b >= 0 && B.wet[b]
    }
    val canBoard get() = here && !aboard && !g.flying && g.mount == null && abs(sub.x - g.player.x) < 5.5f && abs(sub.z - g.player.z) < 5.5f && abs(sub.y - g.player.y) < 6f && g.dist2(sub.x, sub.z, g.player.x, g.player.z) < 30f
    val callable get() = sub.mark > 0 && !aboard && !g.flying && basin != null && out > -42f && !(g.underground && layer == 0) && !g.rail.riding && g.riding == null && !canBoard && !(layer > 0 && !g.player.inWater)
    fun board() {
        if (sub.mark <= 0 || aboard) return; sub.at = g.worlds.id; g.leaveMount(); g.cancelAct(); g.riding = null; diving = true; sub.vx = 0f; sub.vy = 0f; sub.vz = 0f; g.sound(Sfx.SCI_DOOR, pitch = 0.7f); g.sound(Sfx.BUBBLES); g.bump("sub_board"); seat()
        if (sub.skin == 1) g.say("You climb up behind the blowhole. The whale waits until you're comfortable.") else g.say("The hatch comes down, and the world goes quiet.")
        g.tip("sub", "The stick steers. Hold Sink to go down and Rise to come up. The round window shows how deep you are, how deep ${sub.name} can go, and how much charge is left. It charges at the surface, and beside smoking vents. If it ever runs out, you'll float up, quite safely.")
    }
    private fun seat() { val p = g.player; val s = sub; p.x = s.x; p.z = s.z; p.y = s.y + Craft3.seat[s.k] + sin(s.bob * 1.3f) * 0.05f; p.vx = s.vx; p.vz = s.vz; p.vy = 0f; p.onGround = true; p.inWater = false; p.headInWater = false; p.fallSpeed = 0f; if (!g.fpView) p.yaw = s.yaw }
    /** Water near a place that's deep enough to float in, or null. */
    fun berth(x: Float, z: Float, need: Int, far: Int, most: Int = 0): FloatArray? {
        val ox = Under.ox(layer); val oz = Under.oz(layer); var best: FloatArray? = null; var bd = 1e9f
        for (q in most..far step 2) for (k in 0 until max(1, q * 2)) { val a = k * PI.toFloat() / max(1, q); val bx = floor(x + cos(a) * q).toInt(); val bz = floor(z + sin(a) * q).toInt(); val d = (q * q).toFloat(); if (d >= bd) continue
            if (listOf(0 to 0, 2 to 0, -2 to 0, 0 to 2, 0 to -2).all { (ax, az) -> val wl = gen.waterLevel(bx + ax - ox, bz + az - oz); wl > 0 && wl - gen.bed(bx + ax - ox, bz + az - oz) >= need }) { bd = d; best = floatArrayOf(bx + 0.5f, bz + 0.5f) } ; if (best != null && q * q > bd) return best }
        return best
    }
    fun call() {
        if (!callable) return; val p = g.player; val s = sub; val q = berth(p.x, p.z, 4, 46, 2) ?: run { g.say("There isn't water enough here for ${s.name}."); return }
        s.at = g.worlds.id; s.x = q[0]; s.z = q[1]; s.vx = 0f; s.vy = 0f; s.vz = 0f; s.yaw = atan2(p.z - q[1], p.x - q[0]); s.y = if (layer > 0 || p.inWater && depth(p.y) > 6f) p.y else top - Craft3.draft[s.k]; if (layer == 0) splash(s.x, s.z, 2.4f); g.sound(Sfx.SONAR, s.x, s.z); if (s.skin == 1) g.sound(Sfx.WHALE, s.x, s.z)
        g.say(if (s.skin == 1) "You blow the horn. A long way out, somebody answers; and then, not so far." else "${s.name.replaceFirstChar { it.uppercase() }} comes up beside you, streaming.")
    }
    /** A new one, or the old one made over. */
    fun build(m: Int, x: Float, z: Float) { val s = sub; val first = s.mark == 0; s.mark = m; if (first) s.at = g.worlds.id; if (s.skin == 0) { s.hull = s.hullMax; s.charge = 100f }; s.flat = false; if (first) { val q = berth(x, z, 4, 46, 2); s.x = q?.get(0) ?: x; s.z = q?.get(1) ?: z; s.y = top - Craft3.draft[m]; s.yaw = g.camYaw }; g.bump("sub_built"); g.sound(Sfx.FANFARE); g.gainXp(30 * m); g.saveRequested = true }

    private var creak = 0f; private var hum = 0f; private var wall = 0f
    fun drive(dt: Float, wantX: Float, wantZ: Float, mag: Float, rise: Boolean, sink: Boolean) {
        val s = sub; val k = s.k; val l = sqrt(wantX * wantX + wantZ * wantZ).coerceAtLeast(0.01f); val on = if (mag > 0.06f) mag else 0f; val weak = s.flat || s.hull <= 0f; var v = Craft3.speeds[k] * on * (if (weak) 0.35f else 1f)
        val ax = if (on > 0f) wantX / l else 0f; val az = if (on > 0f) wantZ / l else 0f; val fast = sqrt(s.vx * s.vx + s.vz * s.vz)
        if (fast > 2f && !g.world.ready(floor(s.x + s.vx * 2f).toInt(), floor(s.z + s.vz * 2f).toInt())) v *= 0.15f
        s.vx += (ax * v - s.vx) * min(1f, dt * 1.7f); s.vz += (az * v - s.vz) * min(1f, dt * 1.7f)
        val roof = if (layer == 0) top - Craft3.draft[k] else 1e6f; val d = depth(s.y); val up = Craft3.lifts[k]
        if (layer == 0) { crack -= dt; thawT -= dt; if (thawT <= 0f) { thawT = 0.1f; if (d < Craft3.tall[k] + 1.6f + max(0f, s.vy) * 0.2f && icy) thaw(s.x + s.vx * 0.25f, s.z + s.vz * 0.25f, Craft3.wide[k] + 0.9f, 1f) } }
        val wy = if (weak) 5.5f else if (rise) up else if (sink) -up else 0f
        s.vy += (wy - s.vy) * min(1f, dt * (if (wy == 0f) 2.4f else 1.9f))
        // as deep as she'll go
        if (d >= s.deep && s.vy < 0f) { s.vy = 0f; creak -= dt; if (sink && creak <= 0f) { creak = 3.4f; g.sound(Sfx.CREAK); g.say("The hull groans. ${s.deep} is as deep as ${s.name} goes."); if (s.mark < 3 && s.skin == 0) g.tip("deeper${s.mark}", "To go deeper you'll need something stronger. A harbor can rebuild ${s.name}: it needs a ${if (s.mark == 1) "Harbor" else "Shipyard"}, and the parts. The Sea page in the Journal shows them.") } }
        val nx = s.x + s.vx * dt; val nz = s.z + s.vz * dt; var hit = false
        if (fits(nx, s.y, s.z)) s.x = nx else { hit = true; if (abs(s.vx) > 0.5f && s.y + 1f < roof && fits(nx, s.y + 1.1f, s.z) && fits(s.x, s.y + dt * 4f, s.z)) s.y += dt * 4f else s.vx *= -0.25f }
        if (fits(s.x, s.y, nz)) s.z = nz else { hit = true; if (abs(s.vz) > 0.5f && s.y + 1f < roof && fits(s.x, s.y + 1.1f, nz) && fits(s.x, s.y + dt * 4f, s.z)) s.y += dt * 4f else s.vz *= -0.25f }
        wall -= dt; if (hit && fast > 5f && wall <= 0f) { wall = 1.2f; g.sound(Sfx.THUD, pitch = 0.8f); bubble(s.x, s.y + 1f, s.z, 6) }
        var ny = s.y + s.vy * dt; if (ny > roof) { ny += (roof - ny) * min(1f, dt * 9f); if (s.vy > 0f) s.vy *= 0.6f; if (ny > roof + 0.4f) ny = roof + 0.4f }
        if (ny > 0.05f && fits(s.x, ny, s.z)) s.y = ny else if (!fits(s.x, s.y, s.z) && fits(s.x, s.y + 0.5f, s.z)) s.y += 0.5f else s.vy = 0f
        val sp = sqrt(s.vx * s.vx + s.vz * s.vz); if (sp > 0.5f) { var da = atan2(s.vz, s.vx) - s.yaw; while (da > PI) da -= (2 * PI).toFloat(); while (da < -PI) da += (2 * PI).toFloat(); s.yaw += da * min(1f, dt * 2.6f); s.bank += ((da * 0.4f).coerceIn(-0.35f, 0.35f) - s.bank) * min(1f, dt * 3f) } else s.bank *= 1f - min(1f, dt * 3f)
        s.pitch += ((s.vy / max(4f, up + sp) * 0.55f).coerceIn(-0.4f, 0.4f) - s.pitch) * min(1f, dt * 3f); s.spin += dt * (2f + sp * 2.2f + abs(s.vy)); if (sp > 1.5f && r.nextFloat() < dt * 9f && wet(s.x, s.y + 1f, s.z)) bubble(s.x - cos(s.yaw) * (1f + k * 0.8f), s.y + 1f, s.z - sin(s.yaw) * (1f + k * 0.8f), 1)
        power(dt, d, sp); seat(); if (sub.y > 0f && g.stat("dived") < d.toInt()) { g.stats["dived"] = d.toInt() }
        for ((m, t) in marks) if (d >= m && g.stat("deep_$m") == 0) { g.stats["deep_$m"] = 1; g.gainXp(10 + m / 4); g.say(t) }
    }
    private val marks = listOf(10 to "Ten down. The light's gone blue.", 40 to "Forty. You can't see the top any more.", 70 to "Seventy. This is where the last of the daylight gives up.", 100 to "A hundred. Whatever has a light down here is carrying it.", 150 to "A hundred and fifty. No one from your towns has ever been here.", 200 to "Two hundred. It's very quiet, and very large, and something in it knows you've come.", 240 to "Two hundred and forty. There isn't much more of it.")
    private fun power(dt: Float, d: Float, sp: Float) {
        val s = sub; if (s.skin == 1) { s.charge = 100f; s.flat = false; s.hull = min(s.hullMax, s.hull + dt * 4f); return }
        val up = layer == 0 && d < Craft3.draft[s.k] + 0.7f; val warm = vent != null && vent!!.let { g.dist2(it[0].toFloat(), it[2].toFloat(), s.x, s.z) < 100f && abs(it[1] - s.y) < 14f }
        if (up) { s.charge = min(100f, s.charge + dt * (if (port.docked(s.x, s.z)) 40f else 9f)); s.hull = min(s.hullMax, s.hull + dt * (if (port.docked(s.x, s.z)) 60f else 6f)); if (s.flat && s.charge > 15f) { s.flat = false; g.say("The lamps come back on.") } }
        else if (warm && !s.flat) { s.charge = min(100f, s.charge + dt * 7f); g.tip("ventwarm", "The heat from the vents is charging the cells. Stay near them as long as you like.") }
        else { val had = s.charge; s.charge = max(0f, s.charge - dt * 100f / (Craft3.hours[s.k] * 60f) * (if (s.lamps) 1f else 0.7f) * (if (sp > 2f) 1.1f else 0.7f)); if (had > 25f && s.charge <= 25f) { g.sound(Sfx.ALARM); g.say("A quarter of the charge left. Come up, or find some vents.") }; if (had > 0f && s.charge <= 0f) { s.flat = true; g.sound(Sfx.BOOM, pitch = 1.4f); g.say("The lamps go out. Something heavy drops away underneath, and ${s.name} starts to rise, all by herself.") } }
        hum -= dt
    }
    /** Something has had a go at you. */
    fun struck(m: Mob, d0: Int) {
        val d = d0 * Difficulty.dmg[g.difficulty]; if (g.graceT > 0f || safeT > 0f) return
        if (!diving) { if (!sailing) g.hurt(d, m.title, true); return }
        val s = sub; if (s.hull <= 0f) return; s.hull = max(0f, s.hull - d); g.shake = max(g.shake, 0.35f); g.hurtFlashAsk = true; g.sound(Sfx.CLANG, pitch = 0.6f); bubble(s.x, s.y + 1f, s.z, 12); shove((s.x - m.x) * 0.8f, 0.6f, (s.z - m.z) * 0.8f)
        if (s.hull <= 0f) { safeT = 45f; for (q in g.mobs) if (q.fin != null) q.aggro = false; g.sound(Sfx.ALARM); g.say("A seam goes. The weights drop, the bags fill, and ${s.name} goes up like a cork. She'll mend, at the top.") } else if (s.hull < s.hullMax * 0.35f) g.tip("hull", "The hull's taking a beating. Come up to the surface and it mends itself. You can put the lamps out, too, and go slowly: most things won't notice you.")
    }
    /** Nobody in it: it floats, and waits, and mends. */
    private fun rest(dt: Float) {
        val s = sub; if (diving || !here || Under.layer(s.x, s.z) != 0) return; val b = gen.waterLevel(floor(s.x).toInt(), floor(s.z).toInt()); if (b > 0) s.y += (b + 1f - Craft3.draft[s.k] + sin(s.bob * 1.1f) * 0.06f - s.y) * min(1f, dt * 1.5f); s.charge = min(100f, s.charge + dt * 4f); s.hull = min(s.hullMax, s.hull + dt * 4f); if (s.charge > 15f) s.flat = false
    }

    // ------------------------------------------------------------------ the arm
    /** What the arm could take hold of: where, and what. */
    @Volatile var held: IntArray? = null; private set
    private var vent: IntArray? = null
    private val take = BooleanArray(256).also { for (i in intArrayOf(B.KELP, B.KELP_TOP, B.SEAGRASS, B.SEA_FAN, B.ANEMONE, B.GLOWWEED, B.TUBEWORM, B.BRAIN_CORAL, B.FIRE_CORAL, B.BLUE_CORAL, B.SPONGE, B.NODULES, B.CLAM, B.GLOW_CORAL, B.SEA_LILY, B.OLD_BONE, B.STAR_ORE, B.AETHER_ORE, B.IRON_ORE, B.CRYSTAL)) it[i] = true }
    private fun worth(id: Int) = when (id) { B.TIDE_BELL -> 0f; B.HATCH -> 0f; B.CHEST -> 1f; B.TABLET, B.URN -> 2f; B.CLAM -> 4f; B.NODULES, B.STAR_ORE, B.AETHER_ORE, B.CRYSTAL -> 5f; B.TUBEWORM, B.GLOW_CORAL, B.SPONGE, B.IRON_ORE -> 7f; B.KELP, B.KELP_TOP -> 9f; B.SEAGRASS -> 12f; else -> if (take[id]) 8f else -1f }
    private fun reach() {
        val s = sub; val w = g.world; val cx = floor(s.x + cos(s.yaw) * 1.4f).toInt(); val cz = floor(s.z + sin(s.yaw) * 1.4f).toInt(); val cy = floor(s.y + 0.8f).toInt(); val q = 4 + s.k / 2; var best: IntArray? = null; var bd = 1e9f; var ven: IntArray? = null
        for (dy in -q - 1..q) for (dz in -q..q) for (dx in -q..q) { val id = w.get(cx + dx, cy + dy, cz + dz); if (id <= 0) continue; if (id == B.SMOKER) ven = intArrayOf(cx + dx, cy + dy, cz + dz); val v = worth(id); if (v < 0f) continue
            if (id == B.CHEST && g.chests[Game.pack(cx + dx, cy + dy, cz + dz)]?.let { c -> (0 until c.size).all { c.counts[it] <= 0 } } == true || id == B.TIDE_BELL && rung(bellAt(cx + dx, cz + dz))) continue
            val d = v * 4f + (dx * dx + dy * dy + dz * dz); if (d < bd) { bd = d; best = intArrayOf(cx + dx, cy + dy, cz + dz, id) } }
        held = best; if (ven == null) { val R = 9; loop@ for (dy in -8..3 step 1) for (dz in -R..R) for (dx in -R..R) if (w.get(floor(s.x).toInt() + dx, floor(s.y).toInt() + dy, floor(s.z).toInt() + dz) == B.SMOKER) { ven = intArrayOf(floor(s.x).toInt() + dx, floor(s.y).toInt() + dy, floor(s.z).toInt() + dz); break@loop } }; vent = ven
    }
    private fun gather() {
        val h = held ?: return; val s = sub; s.arm = 0.01f; if (g.world.get(h[0], h[1], h[2]) != h[3]) { reach(); return }; val was = g.hush; var n = 0
        // as much as the arm can hold at once
        val same = ArrayList<IntArray>(); same += h; val R = 1 + s.k; for (dy in -1..1) for (dz in -R..R) for (dx in -R..R) if (same.size < 1 + s.k * 2 && (dx != 0 || dy != 0 || dz != 0)) { val b = g.world.get(h[0] + dx, h[1] + dy, h[2] + dz); if (b == h[3] || b > 0 && b != B.CLAM && take[b] && worth(b) == worth(h[3])) same += intArrayOf(h[0] + dx, h[1] + dy, h[2] + dz, b) }
        for (q in same) { g.breakBlock(q[0], q[1], q[2], true); n++ }; g.hush = was; g.bump("sea_gather", n); g.sound(Sfx.RUSTLE, pitch = 0.7f); bubble(h[0] + 0.5f, h[1] + 0.5f, h[2] + 0.5f, 6); reach()
    }

    // ------------------------------------------------------------------ what the big buttons do
    fun act(): Game.WorldAct? {
        if (sailing) return port.act()
        if (diving) {
            val h = held; if (h != null) when (h[3]) { B.CHEST, B.URN, B.TABLET -> return Game.WorldAct(if (h[3] == B.CHEST) "Open" else if (h[3] == B.TABLET) "Read" else "Take") { sub.arm = 0.01f; g.touch(h[0], h[1], h[2], h[3]) }; B.TIDE_BELL -> return Game.WorldAct("Ring") { sub.arm = 0.01f; ring(h[0], h[2]) }; B.HATCH -> return Game.WorldAct("Dock") { dock(h[0], h[1], h[2]) } }
            val d = depth(sub.y); val afloat = layer == 0 && d < Craft3.draft[sub.k] + 1.2f
            if (afloat) { val f = ashore(sub.x, sub.z, 7 + sub.k); if (f != null) return Game.WorldAct("Ashore") { leave(f) }; if (port.docked(sub.x, sub.z)) return Game.WorldAct("Harbor") { port.desk() } }
            if (h != null) return Game.WorldAct("Gather") { gather() }
            if (afloat) { if (ship.mark > 0 && ship.here && g.dist2(ship.x, ship.z, sub.x, sub.z) < 26f * 26f) return Game.WorldAct("Aboard\nship") { leave(null); port.board() }; return Game.WorldAct("Swim\nout") { leave(null) } }
            return if (d < swimDeep - 2 && fins) Game.WorldAct("Swim\nout") { leave(null) } else null
        }
        if (canBoard) return Game.WorldAct(if (sub.skin == 1) "Climb\nup" else "Board\nsub") { board() }
        return port.near()
    }
    /** Dry ground to step out onto. */
    fun ashore(x: Float, z: Float, far: Int): FloatArray? {
        val cx = floor(x).toInt(); val cz = floor(z).toInt(); var best: FloatArray? = null; var bd = 1e9f; val lv = floor(top).toInt()
        for (dz in -far..far) for (dx in -far..far) { val d = (dx * dx + dz * dz).toFloat(); if (d > far * far || d >= bd) continue; for (y in lv - 1..lv + 4) { val b = g.world.get(cx + dx, y - 1, cz + dz); if (b <= 0 || !B.solid[b] || b == B.LEAVES) continue; if (g.world.get(cx + dx, y, cz + dz).let { it < 0 || B.wet[it] } || !g.player.free(g.world, cx + dx + 0.5f, y.toFloat(), cz + dz + 0.5f)) continue; bd = d; best = floatArrayOf(cx + dx + 0.5f, y + 0.02f, cz + dz + 0.5f); break } }
        return best
    }
    private fun leave(f: FloatArray?) {
        val p = g.player; diving = false; sub.vx = 0f; sub.vy = 0f; sub.vz = 0f; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; p.onGround = false; g.sound(Sfx.SCI_DOOR, pitch = 0.8f)
        if (f != null) { p.x = f[0]; p.y = f[1]; p.z = f[2]; g.say("You step ashore. ${sub.name.replaceFirstChar { it.uppercase() }} waits.") } else { val s = sub; for (k in 0 until 8) { val a = s.yaw + 1.571f + k * 0.785f; val x = s.x + cos(a) * (Craft3.wide[s.k] + 1f); val z = s.z + sin(a) * (Craft3.wide[s.k] + 1f); if (p.free(g.world, x, s.y + 0.4f, z)) { p.x = x; p.z = z; p.y = s.y + 0.4f; break } }; p.inWater = true; g.air = 10f; if (layer == 0) splash(p.x, p.z, 1f) }
        g.saveRequested = true
    }
    /** Out of it, whatever's going on: you've been taken somewhere else. */
    fun drop() { if (diving) { diving = false; if (layer > 0) { val s = sub; s.x -= Under.ox(layer); s.z -= Under.oz(layer); s.y = level + 1f - Craft3.draft[s.k] }; sub.vx = 0f; sub.vz = 0f; sub.vy = 0f } else if (here && Under.layer(sub.x, sub.z) != 0) { val k = Under.layer(sub.x, sub.z); sub.x -= Under.ox(k); sub.z -= Under.oz(k); sub.y = level + 1f }; port.drop(); g.world.also = null; beside = null }
    /** The gun, if there is one; the arm, if there isn't. */
    fun fire() {
        if (sailing) { port.fire(); return }; val s = sub; if (s.cd > 0f) return; if (s.k < 2) { s.cd = 0.45f; if (held != null && held!![3] != B.HATCH) act()?.go?.invoke() else g.tip("noguns", "The Thimble has only its arm. A Harbor can rebuild it into something with a harpoon."); return }
        val c = g.camDir; val eye = floatArrayOf(s.x + cos(s.yaw) * (Craft3.wide[s.k] + 0.9f), s.y + 0.9f, s.z + sin(s.yaw) * (Craft3.wide[s.k] + 0.9f)); var tg: Mob? = null; var bd = 1e9f
        for (m in g.mobs) { if (m.dead || m.fin == null || m.type.person) continue; val dx = m.x - s.x; val dy = m.y + m.height * 0.5f - s.y - 0.9f; val dz = m.z - s.z; val d = sqrt(dx * dx + dy * dy + dz * dz); if (d > 34f) continue; val dot = (dx * c[0] + dy * c[1] + dz * c[2]) / d; if (dot < 0.72f && !(m.type.hostile && m.aggro && dot > 0.3f)) continue; if (!m.type.hostile && !m.aggro && dot < 0.965f) continue; val q = d - (if (m.type.hostile || m.aggro) 40f else 0f) - dot * 20f; if (q < bd) { bd = q; tg = m } }
        val v = if (s.k == 2) 30f else 26f; var dx = c[0]; var dy = c[1]; var dz = c[2]; if (tg != null) { dx = tg.x + tg.vx * 0.3f - eye[0]; dy = tg.y + tg.height * 0.4f - eye[1]; dz = tg.z + tg.vz * 0.3f - eye[2]; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f); dx /= l; dy /= l; dz /= l }
        when (s.k) { 2 -> { s.cd = 0.9f; g.projectiles.add(Projectile(eye[0], eye[1], eye[2], dx * v, dy * v, dz * v, 34, 0xFFE8D8A0, arrow = true, src = WClass.GUN, gravity = 0f)); g.sound(Sfx.BOW, pitch = 0.7f) }
            3 -> { s.cd = 0.8f; g.projectiles.add(Projectile(eye[0], eye[1], eye[2], dx * v, dy * v, dz * v, 70, 0xFF9AF0FF, src = WClass.GUN, gravity = 0f).also { it.boom = 3.4f }); g.sound(Sfx.CANNON, pitch = 1.3f) }
            else -> { s.cd = 1.5f; g.sound(Sfx.WHALE, pitch = 1.3f); g.shake = max(g.shake, 0.2f); for (k in 0 until 40) { val a = k * 0.157f; g.particles.add(Particle(s.x + cos(a) * 2f, s.y + 1.5f, s.z + sin(a) * 2f, cos(a) * 15f, r.nextFloat() - 0.5f, sin(a) * 15f, 1f, 0xFFCFF4FF.toInt(), 0.12f, 0f, true)) }; for (m in g.mobs) if (!m.dead && m.fin != null && (m.type.hostile || m.aggro) && m.distTo(g.player) < 19f + m.halfW) { g.strike(m, 85f, WClass.GUN, true); m.slowT = 2f } } }
        bubble(eye[0], eye[1], eye[2], 5)
    }
    private var pingT = 0f
    /** One long note, and you listen for what comes back. */
    fun sonar() {
        val now = g.time + g.day; if (now - pingT < 0.004f && pingT > 0f) { g.say("Let the last one fade."); return }; pingT = now; g.sound(Sfx.SONAR); val x = floor(mx).toInt(); val z = floor(mz).toInt(); val far = intArrayOf(120, 150, 260, 420, 500)[sub.k]
        for (k in 0 until 40) { val a = k * 0.157f; g.particles.add(Particle(sub.x, sub.y + 1f, sub.z, cos(a) * 13f, 0f, sin(a) * 13f, 1.3f, 0xFF9AF4FF.toInt(), 0.09f, 0f, true)) }
        val l = gen.seas.spots(x, z, far).filter { it.key !in known && it.deep <= sub.deep + 6 && it.type != SeaSpot.LAIR }; val s = l.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), mx, mz) + abs(it.deep - depth(sub.y)).let { d -> d * d } }
        if (s == null) { g.say("Nothing answers. ${if (sub.mark < 3 && sub.skin == 0) "Whatever's left round here is deeper than ${sub.name} can go." else "You've found everything for a long way round."}"); return }
        val d = sqrt(g.dist2(s.x.toFloat(), s.z.toFloat(), mx, mz)).toInt(); g.guideTo("whatever that was", s.x + 0.5f, s.z + 0.5f); g.say("Something comes back: ${d}m ${g.dirName(s.x - mx, s.z - mz)}, and ${s.deep} down.")
        g.tip("sonar", "The sonar points you at the nearest place worth seeing that ${sub.name} can reach. Follow the blue light, and sink when you're over it.")
    }

    // ------------------------------------------------------------------ what there is to find
    /** Places you've been to, on this world. */
    val known: MutableSet<Long> get() = seen.getOrPut(g.worlds.id) { ConcurrentHashMap.newKeySet() }
    private val seen = ConcurrentHashMap<Long, MutableSet<Long>>(); private var bossAt = 0L
    private fun spotNear(far: Int): SeaSpot? { val x = floor(mx).toInt(); val z = floor(mz).toInt(); return gen.seas.spots(x, z, far).filter { it.layer == layer }.minByOrNull { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) } }
    /** Which place a chest or a bell down here belongs to. */
    fun spotAt(x: Int, z: Int): SeaSpot? { val k = Under.layer(x, z); val ax = x - Under.ox(k); val az = z - Under.oz(k); return gen.seas.spots(ax, az, 16).filter { it.layer == k }.minByOrNull { (it.x - ax) * (it.x - ax) + (it.z - az) * (it.z - az) } }
    private fun look() {
        val p = g.player; if (!(diving || p.inWater || layer > 0)) { inCity = false; return }; val s = spotNear(60) ?: run { inCity = false; return }; val d = sqrt((s.x - mx) * (s.x - mx) + (s.z - mz) * (s.z - mz)); val dy = abs(s.y - p.y)
        if (s.key !in known && d < (if (s.type == SeaSpot.CITY) 40f else 24f) && dy < 30f) { known.add(s.key); g.gainXp(18 + s.deep / 6); g.sound(Sfx.CHIME, pitch = 0.7f); g.bump("sea_places"); g.pop(p.x, p.y + 3f, p.z, SeaSpot.names[s.type], 0xFF9AF0FF.toInt()); g.say(tale(s)); g.saveRequested = true }
        if (s.type == SeaSpot.LAIR && d < 30f && dy < 26f && g.difficulty > 0 && g.stat("lair_${g.worlds.id}_${s.key}") <= g.day - 6 - (if (g.stat("lair_${g.worlds.id}_${s.key}") == 0) -999 else 0) && g.mobs.none { it.type == MobType.DEEPKING }) { val f = life.here.filter { it.mood == Fin.BOSS }.randomOrNull(r) ?: return; g.stats["lair_${g.worlds.id}_${s.key}"] = g.day; g.mobs.add(life.make(f, s.wx + 9f, min(88f, s.y + 13f), s.wz + 9f).also { it.maxHp = (it.maxHp * (1f + g.level * 0.02f)).toInt(); it.hp = it.maxHp }); g.sound(Sfx.ROAR_BIG, pitch = 0.5f); g.say("The bones on the floor are very large, and the thing that left them here is larger.") }
        inCity = s.type == SeaSpot.CITY && d < 46f
        if (s.type == SeaSpot.CITY && d < 60f && g.mobs.count { it.fin?.plan == Body3.MERROW } < 5) folk(s)
    }
    private fun tale(s: SeaSpot): String { val n = Math.floorMod(s.k, 3); return when (s.type) {
        SeaSpot.WRECK -> listOf("A wreck, lying on her side as if she'd just gone to sleep. There's a chest in the bows.", "A ship. Her name's gone, but somebody has kept the bell polished.", "A wreck. The masts still point at where the wind was.")[n]
        SeaSpot.CLAMS -> "A bed of giant clams, all slightly open, like people about to say something."; SeaSpot.RUIN -> "There was a floor here, and a roof, and somebody who swept."
        SeaSpot.FALL -> "The bones of a whale. Everything for a mile around has come to live in her."; SeaSpot.VENTS -> "Black smoke, pouring up out of the floor of the sea. It's warm. You can feel the cells charging."
        SeaSpot.GARDEN -> "A garden with its own light. Nobody planted it. You think nobody planted it."; SeaSpot.GEODE -> "A hollow stone the size of a chapel, and every inch of the inside is crystal."
        SeaSpot.CITY -> "Lamps. Streets. Towers, green and gold, and people moving between them as birds do. It's a city, at the bottom of the sea."; SeaSpot.BELL -> "A bell, hanging in the water with nothing to hold it up. It would like to be rung."; else -> "The floor is all bones. You turn the lamps down without meaning to." } }

    // ---- chests
    fun chest(x: Int, y: Int, z: Int): Inventory? {
        val k = Under.layer(x, z); val b = gen.seas.at(x - Under.ox(k), z - Under.oz(k)); if (b == null || k == 0 && y > b.level || g.isEdit(x, y, z)) return null; val s = spotAt(x, z) ?: return null; val v = Inventory(18); val q = kotlin.random.Random(s.key.toInt() * 31 + x * 7 + z); val t = min(3, s.deep / 45); g.bump("sea_chests")
        v.add(I.PEARL, 1 + q.nextInt(2 + t)); v.add(I.GOLD, 1 + q.nextInt(3 + t * 2)); v.add(I.SILVER, 20 + q.nextInt(40 + t * 60)); if (q.nextBoolean()) v.add(I.AETHER, 1 + q.nextInt(2 + t)); v.add(listOf(I.HEAL_DRAUGHT, I.MANA_TONIC, I.BANDAGE).random(q), 1 + q.nextInt(3))
        when (s.type) { SeaSpot.WRECK -> { v.add(listOf(I.BRASS_INGOT, I.STEEL, I.CLOTH, I.IRON).random(q), 4 + q.nextInt(6)); if (q.nextFloat() < 0.5f) v.add(I.STAR_JAM, 2) }; SeaSpot.GEODE -> { v.add(I.STARGLASS, 4 + q.nextInt(5)); v.add(I.GLIMMER, 8 + q.nextInt(8)) }; SeaSpot.LAIR -> { v.add(I.PEARL, 4); v.add(I.STAR_METAL, 6 + q.nextInt(8)); v.add(I.ECHO, 1) }; SeaSpot.RUIN -> v.add(I.PGLASS, 2 + q.nextInt(3)) }
        repeat(if (s.type == SeaSpot.LAIR) 2 else 1) { if (q.nextFloat() < 0.75f) { val (gi, gm) = Gear.loot(q, t, if (t >= 2) 1 else 0, if (s.type == SeaSpot.LAIR) 2 else 0); v.add(gi, 1, gm) } }; return v
    }

    // ---- the three bells
    private fun bellAt(x: Int, z: Int): SeaSpot? = spotAt(x, z)?.takeIf { it.type == SeaSpot.BELL }
    private fun rung(s: SeaSpot?) = s != null && g.stat("bell_${g.worlds.id}_${s.k}") > 0
    val bells: Int get() = (0..2).count { g.stat("bell_${g.worlds.id}_$it") > 0 }
    fun ring(x: Int, z: Int) {
        val s = bellAt(x, z) ?: return; g.sound(Sfx.BELL, pitch = 0.75f - s.k * 0.13f); g.sound(Sfx.GONG, pitch = 0.6f); g.shake = 0.25f; for (k in 0 until 60) { val a = k * 0.105f; g.particles.add(Particle(s.wx + 0.5f + cos(a), s.y + 1.6f, s.wz + 0.5f + sin(a), cos(a) * 9f, r.nextFloat() * 0.5f, sin(a) * 9f, 1.6f, 0xFFFFE8A0.toInt(), 0.1f, 0f, true)) }
        if (rung(s)) { g.say("It rings again, for the pleasure of it."); return }; g.stats["bell_${g.worlds.id}_${s.k}"] = 1; g.bump("bells"); g.gainXp(60 + 60 * s.k); g.give(I.PEARL, 2 + s.k * 2); g.give(I.AETHER, 4 + s.k * 4); g.saveRequested = true
        val n = bells; val txt = when { n >= 3 -> "The last note goes down through the floor of the sea, and stays there.\n\nThen, from every side, the answer: not bells. Voices. Something very large is singing the same three notes back to you, and it's coming to see who rang."; n == 2 -> "Two. The first is still sounding, somewhere over your head, and now this one joins it, a little lower.\n\nThere's a gap where the third should be. You can hear the shape of it."; else -> "It isn't loud. It goes through you, and through the rock, and on.\n\nFar below, something that has been asleep turns over; and very faintly, deeper than this, you hear another bell hum, as a glass does when you sing at it." }
        g.dialog = Dialog("The ${listOf("Shallow", "Twilight", "Midnight")[s.k]} Bell", txt, listOf("Listen" to { q: Game -> q.dialog = null; if (n >= 3) horn() else next() }), 0xFF9AF0FF)
    }
    private fun horn() {
        g.stats["horn"] = 1; g.bump("whale_friend"); g.sound(Sfx.WHALE); g.sound(Sfx.FANFARE); sub.skin = 1; sub.hull = sub.hullMax; g.dialog = Dialog("The Hearthback", "She's as long as a street, and she comes up under you as gently as a hand.\n\nOne eye, the size of a cartwheel, looks you over. Whatever she sees seems to do. A horn, grown over with coral, is caught in the barnacles behind her head. It comes away as if it had been waiting.\n\nBlow it at any shore, on any world that has a sea, and she'll come. Don't ask how. She'd only sing it to you.\n\n(You can ride her instead of ${Craft3.names[sub.mark]}. She goes as deep as there is, and never tires. Change between them on the Sea page.)", listOf("Thank you" to { q: Game -> q.dialog = null }), 0xFFCFE8FF)
    }
    /** What there is to do next, down there. */
    fun quest(): Pair<String, FloatArray?>? {
        if (g.worlds.away || !gen.seas.any) return null; val b = gen.seas.near ?: return null; val sh = shore(b)
        if (sub.mark == 0) return if (g.stat("sea_seen") == 0) "Go and look at ${b.name}" to sh else if (g.craftHave(I.SUB) > 0) null else "Build something to dive in" to null
        val s = gen.seas.specials(b).filter { it.type == SeaSpot.BELL && g.stat("bell_0_${it.k}") == 0 }.minByOrNull { it.k } ?: return null
        return (if (s.deep > sub.deep - 1) "Rebuild ${Craft3.names[sub.mark]} to go ${s.deep} down" else "Ring the ${listOf("Shallow", "Twilight", "Midnight")[s.k]} Bell, ${s.deep} down") to floatArrayOf(s.x + 0.5f, s.z + 0.5f)
    }
    private fun next() { quest()?.let { (t, p) -> if (p != null) g.guideTo(t.substringBefore(',').removePrefix("Ring "), p[0], p[1]) } }
    /** The nearest beach of a sea to where your main town is. */
    fun shore(b: Basin): FloatArray { val h = g.towns.main(); val hx = h?.cx ?: g.spawnX; val hz = h?.cz ?: g.spawnZ; if (b.kind == Basin.WIDE) return floatArrayOf(hx, hz); val a = atan2(hz - b.z, hx - b.x); var d = b.r * 1.35f; while (d > 10f) { val x = (b.x + cos(a) * d).toInt(); val z = (b.z + sin(a) * d).toInt(); if (b.inside(x, z) > -3f) return floatArrayOf(x + 0.5f, z + 0.5f); d -= 2f }; return floatArrayOf(b.x.toFloat(), b.z.toFloat()) }
    private fun lesson() {
        if (g.worlds.away || g.space.active) return
        if (g.stat("sea_seen") == 0 && out > -14f && basin != null && basin!!.kind != Basin.LAKE && !g.underground) { g.stats["sea_seen"] = 1; g.gainXp(25); g.sound(Sfx.GULL); val b = basin!!; g.say("${b.name.replaceFirstChar { it.uppercase() }}. It goes on until it's sky."); g.kin.tell("You've found ${b.name}.")
            g.tip("sea", "This is ${b.name}: far too deep to swim. At a workbench you can make the Thimble, a small brass thing for one person with a window in it. Hold it, aim at the water, and launch it. Your people will want a harbor here, too: see the Sea page in the Journal.") }
    }

    // ---- the drowned city
    private val names = listOf("Ondine", "Merrow Tam", "Isolde of the Lamps", "Old Finnan", "Coraline", "Nerys", "Small Thetis", "Morwenna", "Llyr", "Sabrina")
    private val merrow = Fin(900, "Merrow", Body3.MERROW, 1.9f, 0x8AC8C0, 0x2E7A8A, 0xFFF0A0, 0.2f, 2.4f, 200, 0, Fin.CALM, 0, 400, 1, 0f, "", emptyList())
    private fun folk(s: SeaSpot) {
        val inside = g.mobs.none { it.type == MobType.MERROW && it.sitting }; val k = g.mobs.count { it.type == MobType.MERROW }
        val m = if (inside) Mob(MobType.MERROW, s.wx - 2.5f, s.y + 1f, s.wz + 0.5f).also { it.sitting = true; it.epithet = "The Keeper of the Tide" } else { val a = r.nextFloat() * 6.283f; val d = 14f + r.nextFloat() * 12f; Mob(MobType.MERROW, s.wx + cos(a) * d, s.y + 6f + r.nextFloat() * 9f, s.wz + sin(a) * d).also { it.epithet = names[(k * 3 + s.k) % names.size] } }
        m.fin = merrow; m.homeX = s.wx.toFloat(); m.homeZ = s.wz.toFloat(); m.goalR = s.y.toFloat(); m.npc = Npc(m.epithet!!, Trade.MYSTIC, 7 + k, 0, 0, true); if (m.sitting || wet(m.x, m.y, m.z)) g.mobs.add(m)
    }
    fun idle(m: Mob, dt: Float) {
        val p = g.player; m.hoverPhase += dt; m.hp = m.maxHp; m.hurt = 0f; m.walkPhase += dt * 2.2f; m.inWater = true
        if (m.sitting) { m.y = m.goalR + 1f + 0.12f * sin(m.hoverPhase); val a = atan2(p.z - m.z, p.x - m.x); m.yaw += sin(a - m.yaw) * min(1f, dt * 3f); if (r.nextFloat() < dt * 4f) g.particles.add(Particle(m.x + r.nextFloat() - 0.5f, m.y, m.z + r.nextFloat() - 0.5f, 0f, 0.6f, 0f, 1f, 0xFF9AF0FF.toInt(), 0.05f, 0f, true)); return }
        m.orbit += dt * 0.12f * (if (m.id % 2 == 0) 1f else -1f); val R = 15f + (m.id % 5) * 3f; val gx = m.homeX + cos(m.orbit + m.id) * R; val gz = m.homeZ + sin(m.orbit + m.id) * R; val gy = m.goalR + 7f + (m.id % 4) * 3f + sin(m.hoverPhase * 0.4f) * 2f; val near = m.distTo(p) < 8f; val dx = gx - m.x; val dz = gz - m.z; val d = sqrt(dx * dx + dz * dz) + 0.01f; val v = if (near) 0f else 1.9f
        m.vx += (dx / d * v - m.vx) * min(1f, dt); m.vz += (dz / d * v - m.vz) * min(1f, dt); m.vy += (((gy - m.y) * 0.5f).coerceIn(-1f, 1f) - m.vy) * min(1f, dt); val nx = m.x + m.vx * dt; val nz = m.z + m.vz * dt; val ny = m.y + m.vy * dt; if (wet(nx, ny + 0.8f, nz)) { m.x = nx; m.y = ny; m.z = nz } else m.orbit += dt; val a = if (near) atan2(p.z - m.z, p.x - m.x) else atan2(m.vz, m.vx); m.yaw += sin(a - m.yaw) * min(1f, dt * 2f)
    }
    /** Through the hatch, one way or the other. */
    fun dock(x: Int, y: Int, z: Int) {
        val s = spotAt(x, z)?.takeIf { it.type == SeaSpot.CITY } ?: return; val p = g.player; g.sound(Sfx.SCI_DOOR); g.sound(Sfx.POUR)
        val inside = !p.inWater && !diving && p.z < z
        if (inside) { if (here && Under.layer(sub.x, sub.z) == layer && g.dist2(sub.x, sub.z, x.toFloat(), z.toFloat()) < 30f * 30f) { board(); g.say("The water closes over the glass again.") } else { p.x = x + 0.5f; p.z = z + 2.5f; p.y = y + 0.2f; p.inWater = true; g.air = 10f; g.say("You step out into the sea.") }; return }
        if (diving) { diving = false; sub.x = x + 0.5f; sub.z = z + 4.5f + Craft3.wide[sub.k]; sub.y = y.toFloat(); sub.vx = 0f; sub.vy = 0f; sub.vz = 0f }
        p.x = x + 0.5f; p.y = y + 0.05f; p.z = z - 3.5f; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.inWater = false; p.headInWater = false; g.air = 10f; g.camYaw = -PI.toFloat() / 2f; p.yaw = g.camYaw; if (g.stat("merrow") == 0) { g.stats["merrow"] = 1; g.gainXp(80); g.bump("drowned_city") }
        g.say("The door shuts, the water runs away through the floor, and there's air: cold, and very old, and it smells of rain."); g.saveRequested = true
    }
    /** Among the lamps of the drowned city. */
    @Volatile var inCity = false; private set
    val indoors get() = layer > 0 && !g.player.inWater && !diving
    fun speak(m: Mob) {
        g.sound(Sfx.TALK, m.x, m.z, 1.3f); val col = 0xFF9AF0E0; if (!m.sitting) { g.say("\"${listOf("You've come a long way to be wet.", "Is it true there's weather?", "Mind the lamps. They're older than the sea.", "We drowned on purpose, you know. It seemed quieter.", "My grandmother had feet. She showed me a drawing.", "The Keeper's in the dome. She likes the air. We don't ask.")[(m.id + g.day) % 6]}\""); return }
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val n = bells; val price = listOf(Triple("Eight gold", listOf(I.GOLD to 8), 2), Triple("Twelve aether shards", listOf(I.AETHER to 12), 3), Triple("A coil of star metal, eight", listOf(I.STAR_METAL to 8), 3))
        for ((t, l, c) in price) o += "$t for $c pearls" to { _: Game -> if (g.craftHave(I.PEARL) >= c) { g.takeForCraft(I.PEARL, c); for ((i, k) in l) g.give(i, k); g.sound(Sfx.COINS); speak(m) } else g.dialog = Dialog(m.title, "\"$c pearls. It's not that we need them. We just like to know that somebody opened the clam.\"\n\n(You have ${g.craftHave(I.PEARL)}.)", listOf("I'll find some" to { q: Game -> q.dialog = null }), col) }
        if (g.stat("merrow_gift") == 0) o += "Is there anything I should have?" to { _: Game -> g.stats["merrow_gift"] = 1; g.give(I.DEEP_SUIT, 1, meta = Gear.pack(2, 0, 0, 0)); g.dialog = Dialog(m.title, "\"Yes,\" she says at once, and gives you a folded thing, gray as a seal and much heavier than it looks.\n\n\"It was my husband's. He went up to see the weather.\"", listOf("Thank you" to { q: Game -> q.dialog = null }), col) }
        o += "What are the bells for?" to { _: Game -> g.dialog = Dialog(m.title, if (n >= 3) "\"For you, as it turned out. We'd rather hoped it would be somebody taller.\" She's smiling. \"She hasn't let anyone ride her in nine hundred years.\"" else "\"There are three, each deeper than the last. When the water came we hung them so that we'd remember which way was up.\n\n\"Ring all three, and she'll come. No, I shan't say who. She'd want to surprise you.\"\n\n(You've rung $n of 3.)", listOf("I'll find them" to { q: Game -> q.dialog = null; if (n < 3) next() }), col) }
        o += "Goodbye" to { q: Game -> q.dialog = null }
        g.dialog = Dialog(m.title, "She hangs in the air a hand's width off the floor, as though it were water, and her hair hasn't been told either.\n\n\"${if (g.stat("merrow_met") == 0) "Somebody from the dry! Sit, sit. Do you still have chairs?" else listOf("You again. Good. The clams have been talking about you.", "Tell me about Tuesday. We haven't had one down here for ages.", "Did you know the moon pulls at you, too? It does. You just don't notice.")[g.day % 3]}\"", o, col); g.stats["merrow_met"] = 1
    }

    // ------------------------------------------------------------------ what was there first
    /** Which squares hold something of yours or anyone's, from before the seas came in, on each world you'd already been to. */
    private val kept = ConcurrentHashMap<Long, LongArray>()
    /** Before any of this world's land is made: tells the seas what to keep away from. */
    fun settle(before: Boolean) {
        val id = g.worlds.id; var k = kept[id]; if (k == null) { k = if (before) dry().toLongArray() else LongArray(0); kept[id] = k; if (k.isNotEmpty()) recolor(g.world); gen.seas.spare(k.toList()); if (before && gen.seas.any) fillIn(); return }; if (k.isNotEmpty()) gen.seas.spare(k.toList())
    }
    /** A scrape somebody left in the wild, where there's sea now, has the sea in it: no pockets of air under the water. */
    private fun fillIn() { for ((k, m) in g.world.edits) { val x0 = Chunk.keyX(k) * 16; val z0 = Chunk.keyZ(k) * 16; if (abs(x0) > 29000 || abs(z0) > 29000 || (gen.seas.at(x0 + 8, z0 + 8)?.inside(x0 + 8, z0 + 8) ?: -99f) < -Basin.BANK - 12f) continue
        for ((i, b) in m) { val y = i / 256; val x = x0 + (i and 15); val z = z0 + ((i shr 4) and 15); if ((b.toInt() == B.AIR || b.toInt() and 255 == B.WATER) && y <= gen.waterLevel(x, z) && y > gen.bed(x, z)) m.remove(i) }; if (m.isEmpty()) g.world.edits.remove(k) } }
    fun forget(id: Long) { kept.remove(id) }
    /** Everything anyone has built, dug, planted, marked, laid, found or parked. */
    fun dry(): Set<Long> {
        val s = HashSet<Long>(); val C = Seas.CELL; fun add(x: Float, z: Float, rr: Float) { if (abs(x) > 29000f || abs(z) > 29000f || x.isNaN() || z.isNaN()) return; for (gz in Math.floorDiv(floor(z - rr).toInt(), C)..Math.floorDiv(floor(z + rr).toInt(), C)) for (gx in Math.floorDiv(floor(x - rr).toInt(), C)..Math.floorDiv(floor(x + rr).toInt(), C)) s.add(Seas.cellKey(gx, gz)) }
        fun at(k: Long, rr: Float) = add(Game.upX(k) + 0.5f, Game.upZ(k) + 0.5f, rr)
        for ((k, m) in g.world.edits) { var put = 0; var cut = 0; for (b in m.values) { val id = b.toInt() and 255; if (id == B.AIR) cut++ else if (id != B.ICE && id != B.WATER) put++ }; if (put > 0 || cut > 24) add(Chunk.keyX(k) * 16 + 8f, Chunk.keyZ(k) * 16 + 8f, 8f) }
        if (g.hasHome) add(g.homeX.toFloat(), g.homeZ.toFloat(), max(60f, g.townRadius() + 24f)); for (t in g.towns.others) add(t.cx, t.cz, max(60f, t.radius + 24f)); for (q in g.towns.free.values) add(q.town.cx, q.town.cz, max(50f, q.town.radius + 10f)); for (b in g.towns.buildings()) add(b.cx, b.cz, 20f)
        if (!g.worlds.away) { for (q in g.realms.all) if (q.placed) add(q.x.toFloat(), q.z.toFloat(), 72f); for (b in g.realms.beasts) if (b.placed) add(b.x.toFloat(), b.z.toFloat(), 30f); for (d in g.works.digs) add(d.cx, d.cz, 26f); for (d in g.works.dams) { add(d.cx, d.cz, 34f); for (c in d.cells) add((c shr 32).toInt().toFloat(), c.toInt().toFloat(), 4f) }; for (c in g.camps.all) if (c.state < 3) add(c.cx, c.cz, 14f); for (rd in g.roads.all) for (i in 0 until rd.n step 4) add(rd.x(i).toFloat(), rd.z(i).toFloat(), 5f); for (l in g.roads.cities.values) for (q in l) add(q.x.toFloat(), q.z.toFloat(), 34f); if (g.voyage.stage > 0) add(g.voyage.wx.toFloat(), g.voyage.wz.toFloat(), 24f); for (k in g.wits.knownStones()) at(k, 10f) }
        // a line of rail runs straight from one town to the next
        val seats = g.towns.others.map { it.cx to it.cz } + (if (g.hasHome) listOf(g.homeX + 0.5f to g.homeZ + 0.5f) else emptyList()); val lines = g.towns.buildings().count { it.plan == Plan.MAGLEV || it.plan == Plan.UNDERTRAIN }; if (lines > 1) for (i in seats.indices) for (j in 0 until i) { val (ax, az) = seats[i]; val (bx, bz) = seats[j]; val n = (sqrt(g.dist2(ax, az, bx, bz)) / 16f).toInt(); if (n in 1..220) for (q in 0..n) add(ax + (bx - ax) * q / n, az + (bz - az) * q / n, 6f) }
        for (l in listOf(g.chests.keys, g.marks.keys, g.lights, g.planted.keys, g.opened, g.cachesKnown)) for (k in l) if (k > Long.MIN_VALUE + 1000) at(k, 6f)
        for (w in g.waypoints) add(w.x, w.z, 10f); if (g.hasPin) add(g.pinX, g.pinZ, 8f); for (b in g.boats) add(b.x, b.z, 8f); add(g.spawnX, g.spawnZ, 40f); add(g.player.x, g.player.z, 44f); if (g.sky.built) add(g.sky.x, g.sky.z, 16f); if (g.skim.built) add(g.skim.x, g.skim.z, 12f); if (g.voyage.at == g.worlds.id) add(g.voyage.x, g.voyage.z, 26f); for (m in g.mobs) if (m.tame) add(m.x, m.z, 8f)
        return s
    }
    /** Where there's sea now, the map you'd already drawn says so. */
    private fun recolor(w: com.spyderrex.sigilwild.engine.World) {
        val go = { try { val seas = w.gen.seas; val col = g.blockColors[B.WATER]; for ((k, c) in g.mapColors) { val x0 = Chunk.keyX(k) * 16; val z0 = Chunk.keyZ(k) * 16; if (abs(x0) > 29000 || abs(z0) > 29000) continue; val b = seas.at(x0 + 8, z0 + 8) ?: continue; if (b.inside(x0 + 8, z0 + 8) < -Basin.BANK) continue; val n = c.copyOf(); var any = false
            for (z in 0 until 16) for (x in 0 until 16) { val wl = w.gen.waterLevel(x0 + x, z0 + z); if (wl > 0) { n[z * 16 + x] = tint(col, wl - w.gen.bed(x0 + x, z0 + z)); any = true } }; if (any) { g.mapColors[k] = n; g.mapStamp++ } } } catch (_: Exception) {} }
        if (g.roads.inline) go() else Thread({ go() }, "charts").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }
    /** The deeper, the darker, on a map. */
    fun tint(c: Int, d: Int): Int { val k = (1.06f - min(d, 60) * 0.011f).coerceAtLeast(0.4f); return (0xFF shl 24) or ((((c shr 16) and 255) * k * (if (d > 14) 0.75f else 1f)).toInt().coerceIn(0, 255) shl 16) or ((((c shr 8) and 255) * k).toInt().coerceIn(0, 255) shl 8) or ((c and 255) * (0.35f + k * 0.65f)).toInt().coerceIn(0, 255) }

    // ------------------------------------------------------------------ gauges, maps, and what's kept
    fun hud(): SeaHud? {
        val p = g.player; val s = sub
        if (diving) return SeaHud(1, max(0f, depth(s.y) - Craft3.draft[s.k]).toInt(), s.deep, s.charge / 100f, s.hull / s.hullMax, s.lamps, s.name, if (s.hull <= 0f) "Holed: going up" else if (s.flat) "Out of charge: going up" else if (s.charge < 20f) "Charge low" else if (s.hull < s.hullMax * 0.3f) "Hull weak" else null, null, s.k >= 2, true, false)
        if (sailing) return port.hud()
        return if (p.inWater && near && deepHere >= 4) SeaHud(0, max(0f, depth(p.y + 1.6f)).toInt(), swimDeep, 0f, 0f, false, "", if (depth(p.y + 1.6f) > swimDeep) "Too deep" else null, null, false, false, true) else null
    }
    fun places(o: MutableList<Game.Place>) {
        if (here && !diving) o.add(Game.Place(if (sub.skin == 1) "The Hearthback" else "${sub.name.removePrefix("the ").let { "The $it" }}, your submersible", "◉", sub.x - Under.ox(Under.layer(sub.x, sub.z)), sub.z - Under.oz(Under.layer(sub.x, sub.z)), 0xFF9AF0FF, Game.PlaceKind.BOAT)); port.places(o)
        if (!gen.seas.any) return; for (b in gen.seas.around(mx, mz, 3000f)) { if (b.kind == Basin.WIDE) { spec(b, o); continue }; if (b.kind == Basin.LAKE && g.stat("lake_${b.x}_${b.z}") == 0 && !g.mapColors.containsKey(Chunk.key(Math.floorDiv(b.x, 16), Math.floorDiv(b.z, 16)))) continue; val first = b === gen.seas.near; if (!first && !g.mapColors.containsKey(Chunk.key(Math.floorDiv(b.x, 16), Math.floorDiv(b.z, 16))) && gen.seas.specials(b).none { it.key in known }) continue; o.add(Game.Place(b.name.replaceFirstChar { it.uppercase() }, "≈", b.x.toFloat(), b.z.toFloat(), 0xFF7AC8F0, Game.PlaceKind.CACHE)); spec(b, o) }
    }
    private fun spec(b: Basin, o: MutableList<Game.Place>) { for (s in gen.seas.specials(b)) if (s.key in known) o.add(Game.Place(if (s.type == SeaSpot.CITY) "The drowned city" else "The ${listOf("Shallow", "Twilight", "Midnight")[s.k.coerceIn(0, 2)]} Bell" + (if (rung(s)) " (rung)" else ""), if (s.type == SeaSpot.CITY) "♆" else "♪", s.x + 0.5f, s.z + 0.5f, 0xFF9AF0E0, Game.PlaceKind.CACHE)) }

    fun write(o: DataOutputStream) {
        o.writeInt(1); val s = sub; o.writeInt(s.mark); o.writeInt(s.skin); for (v in floatArrayOf(s.x, s.y, s.z, s.yaw, s.charge, s.hull)) o.writeFloat(v); o.writeLong(s.at); o.writeBoolean(diving); o.writeBoolean(s.lamps)
        val k = kept.toMap(); o.writeInt(k.size); for ((id, l) in k) { o.writeLong(id); o.writeInt(l.size); for (c in l) o.writeLong(c) }; val q = seen.toMap(); o.writeInt(q.size); for ((id, l) in q) { o.writeLong(id); val a = l.toList(); o.writeInt(a.size); for (c in a) o.writeLong(c) }; port.write(o)
    }
    private var loaded = false
    fun read(i: DataInputStream) {
        i.readInt(); val s = sub; s.mark = i.readInt().coerceIn(0, 3); s.skin = i.readInt().coerceIn(0, 1); s.x = i.readFloat(); s.y = i.readFloat(); s.z = i.readFloat(); s.yaw = i.readFloat(); s.charge = i.readFloat(); s.hull = i.readFloat(); s.at = i.readLong(); diving = i.readBoolean() && s.mark > 0; s.lamps = i.readBoolean()
        repeat(i.readInt()) { val id = i.readLong(); kept[id] = LongArray(i.readInt()) { i.readLong() } }; repeat(i.readInt()) { val id = i.readLong(); val l = ConcurrentHashMap.newKeySet<Long>(); repeat(i.readInt()) { l.add(i.readLong()) }; seen[id] = l }; port.read(i); loaded = true
    }
    /** Once a saved game has been read: the first time since there were seas, everything in it is put out of their reach. */
    fun wake() { settle(!loaded); where() }
}
