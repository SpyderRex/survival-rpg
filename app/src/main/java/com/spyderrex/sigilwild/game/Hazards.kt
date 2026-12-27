package com.spyderrex.sigilwild.game

import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Danger, drawn on the ground before it arrives. A mark fills, and when it's full, that's when it lands: a burst, a line, a ring that
 * rolls outward (jump it), or a pool that stays. Everything big that anything does to you is one of these, so there's always a way out.
 */
class Hazard(val kind: Int, var x: Float, var y: Float, var z: Float, val r: Float, val wait: Float, val dmg: Float, val by: String, val color: Long) {
    var t = 0f; var turn = 0f; var long = 0f
    /** How long a pool lies there, how fast a ring goes, and what it does to you besides hurt. */
    var last = 0f; var speed = 7f; var effect = 0; var done = false; var hit = false; var tick = 0f
    /** Follows you until it's nearly full; hurts your enemies too; stays with something as it moves. */
    var chase = 0f; var wild = false; var of: Mob? = null
    var then: ((Hazard) -> Unit)? = null
    /** Thrown from here, or falling out of the sky. */
    var from: FloatArray? = null; var sky = false
    val live get() = t >= wait
    val full get() = if (wait <= 0f) 1f else min(1f, t / wait)
    val end get() = when (kind) { POOL -> wait + last; RING -> wait + r / speed; else -> wait + 0.22f }
    companion object { const val BURST = 0; const val RING = 1; const val LINE = 2; const val POOL = 3
        const val PLAIN = 0; const val CHILL = 1; const val BURN = 2; const val ROOT = 3; const val VENOM = 4; const val TOSS = 5; const val DRAIN = 6 }
}

class Hazards(private val g: Game) {
    val list = CopyOnWriteArrayList<Hazard>()
    private val r get() = g.rnd
    private var lastBy = ""; private var lastAt = -9f; private var clock = 0f
    private fun y(x: Float, z: Float, near: Float): Float { // the floor under it, close to where it was asked for
        val bx = floor(x).toInt(); val bz = floor(z).toInt(); val y0 = floor(near + 0.6f).toInt()
        for (d in intArrayOf(0, -1, 1, -2, 2, -3)) { val yy = y0 + d; val b = g.world.get(bx, yy - 1, bz); val a = g.world.get(bx, yy, bz); if (b > 0 && com.spyderrex.sigilwild.engine.B.solid[b] && (a <= 0 || !com.spyderrex.sigilwild.engine.B.solid[a])) return yy.toFloat() }
        return near
    }
    fun burst(x: Float, yy: Float, z: Float, rad: Float, wait: Float, dmg: Float, by: String, color: Long = 0xFFFF6A3A, effect: Int = 0): Hazard = Hazard(Hazard.BURST, x, y(x, z, yy), z, rad, wait * soft(), dmg, by, color).also { it.effect = effect; list.add(it) }
    fun ring(x: Float, yy: Float, z: Float, rad: Float, wait: Float, dmg: Float, by: String, color: Long = 0xFFFFD070, speed: Float = 7f): Hazard = Hazard(Hazard.RING, x, y(x, z, yy), z, rad, wait * soft(), dmg, by, color).also { it.speed = speed; it.effect = Hazard.TOSS; list.add(it) }
    fun line(x: Float, yy: Float, z: Float, turn: Float, long: Float, wide: Float, wait: Float, dmg: Float, by: String, color: Long = 0xFFFF6A3A, effect: Int = 0): Hazard = Hazard(Hazard.LINE, x, y(x, z, yy), z, wide, wait * soft(), dmg, by, color).also { it.turn = turn; it.long = long; it.effect = effect; list.add(it) }
    fun pool(x: Float, yy: Float, z: Float, rad: Float, wait: Float, last: Float, dmg: Float, by: String, color: Long, effect: Int): Hazard = Hazard(Hazard.POOL, x, y(x, z, yy), z, rad, wait * soft(), dmg, by, color).also { it.last = last; it.effect = effect; list.add(it) }
    private fun soft() = 0.55f + 0.45f * g.rule.tell

    private fun inside(h: Hazard, x: Float, z: Float, pad: Float): Boolean { val dx = x - h.x; val dz = z - h.z
        if (h.kind != Hazard.LINE) return dx * dx + dz * dz < (h.r + pad) * (h.r + pad)
        val c = cos(h.turn); val s = sin(h.turn); val u = dx * c + dz * s; val v = -dx * s + dz * c; return u > -pad && u < h.long + pad && abs(v) < h.r + pad }

    fun step(dt: Float) {
        clock += dt; if (list.isEmpty()) return; val p = g.player
        for (h in list) {
            h.t += dt; val o = h.of; if (o != null) { if (o.dead) { if (!h.live) { list.remove(h); continue } } else if (h.chase <= 0f) { h.x = o.x; h.z = o.z; h.y = o.y } }
            if (h.chase > 0f && !h.live && h.full < 0.72f) { val k = min(1f, dt * h.chase); h.x += (p.x - h.x) * k; h.z += (p.z - h.z) * k; h.y = y(h.x, h.z, p.y) }
            if (!h.live && g.particles.size < 560) { val q = h.from; if (q != null) { val k = h.full; val up = 3.5f * 4f * k * (1f - k); g.particles.add(Particle(q[0] + (h.x - q[0]) * k, q[1] + (h.y - q[1]) * k + up, q[2] + (h.z - q[2]) * k, 0f, 0f, 0f, 0.28f, h.color.toInt(), 0.2f, 0f, true)) } else if (h.sky && h.full > 0.55f) g.particles.add(Particle(h.x, h.y + (1f - h.full) * 22f, h.z, 0f, 0f, 0f, 0.2f, h.color.toInt(), 0.17f, 0f, true)) }
            if (h.live) land(h, dt)
            if (h.t > h.end) list.remove(h)
        }
    }
    private fun land(h: Hazard, dt: Float) {
        val p = g.player; val level = p.y - h.y; val near = level > -1.6f && level < (if (h.kind == Hazard.POOL) 1.2f else if (h.kind == Hazard.RING) 0.75f else 3.2f)
        when (h.kind) {
            Hazard.RING -> { val was = (h.t - h.wait - dt) * h.speed; val now = (h.t - h.wait) * h.speed
                if (!h.done) { h.done = true; g.sound(Sfx.THUD, h.x, h.z, 0.7f); if (g.dist2(p.x, p.z, h.x, h.z) < 400f) g.shake = max(g.shake, 0.22f) }
                val d = sqrt(g.dist2(p.x, p.z, h.x, h.z)); if (!h.hit && near && d < now + 0.45f && d > was - 0.35f && now < h.r + 0.5f) { h.hit = true; if (g.dodgeT <= 0f) bite(h, 1f) else g.hurt(1f, h.by) }
                if (g.particles.size < 520) repeat(3) { val a = r.nextFloat() * 6.283f; g.particles.add(Particle(h.x + cos(a) * now, h.y + 0.15f, h.z + sin(a) * now, cos(a) * 2f, 1.6f, sin(a) * 2f, 0.35f, h.color.toInt(), 0.1f, 4f, true)) } }
            Hazard.POOL -> { h.tick -= dt; if (h.tick <= 0f) { h.tick = 0.5f; if (near && inside(h, p.x, p.z, 0f)) bite(h, 0.5f); if (h.wild) others(h, 0.5f) }
                if (r.nextFloat() < dt * 14f && g.particles.size < 520) { val a = r.nextFloat() * 6.283f; val q = r.nextFloat() * h.r; g.particles.add(Particle(h.x + cos(a) * q, h.y + 0.1f, h.z + sin(a) * q, 0f, 1.1f, 0f, 0.7f, h.color.toInt(), 0.09f, -0.6f, true)) } }
            else -> if (!h.done) { h.done = true; boom(h); if (near && inside(h, p.x, p.z, 0.15f)) { if (g.dodgeT <= 0f) bite(h, 1f) else g.hurt(1f, h.by) }; if (h.wild) others(h, 1f); for (o in g.mobs) if (o.side == 1 && !o.dead && abs(o.y - h.y) < 3f && inside(h, o.x, o.z, o.halfW)) g.realms.wound(o, (h.dmg * 0.7f).toInt()); h.then?.invoke(h) }
        }
    }
    private fun others(h: Hazard, k: Float) { for (o in g.mobs) if (!o.dead && !o.hid && !o.tame && !o.type.person && !o.type.boss && o !== h.of && abs(o.y - h.y) < 3f && inside(h, o.x, o.z, o.halfW)) { o.hp -= max(1, (h.dmg * k * 0.8f).toInt()); o.hurt = 0.3f; if (h.effect == Hazard.BURN) o.burned = max(o.burned, 3f); if (o.hp <= 0) g.kill(o) } }
    private fun bite(h: Hazard, k: Float) {
        if (g.graceT > 0f || g.dead) return
        // several of the same thing landing at once is still only one blow
        if (h.kind != Hazard.POOL) { if (h.by == lastBy && clock - lastAt < 0.45f) return; lastBy = h.by; lastAt = clock }
        if (h.dmg > 0f) g.hurt(h.dmg * k, h.by)
        val p = g.player; when (h.effect) { Hazard.CHILL -> { g.slowT = max(g.slowT, 1.2f); g.warmth = max(0f, g.warmth - 9f * k) }; Hazard.ROOT -> { if (g.slowT < 0.5f) g.say("Something has hold of your boots."); g.slowT = max(g.slowT, 1.8f) }; Hazard.VENOM -> g.slowT = max(g.slowT, 0.6f); Hazard.TOSS -> { val a = kotlin.math.atan2(p.z - h.z, p.x - h.x); p.vx += cos(a) * 7f; p.vz += sin(a) * 7f; p.vy = max(p.vy, 5.5f) }; Hazard.DRAIN -> g.mana = max(0f, g.mana - 14f * k) }
    }
    private fun boom(h: Hazard) {
        val n = if (h.kind == Hazard.LINE) (h.long * 3f).toInt() else (10 + h.r * 7f).toInt(); val c = cos(h.turn); val s = sin(h.turn); val room = (560 - g.particles.size).coerceIn(0, n)
        repeat(room) { val a = r.nextFloat() * 6.283f; val q = r.nextFloat(); val x: Float; val z: Float; if (h.kind == Hazard.LINE) { val v = (r.nextFloat() * 2 - 1) * h.r; x = h.x + c * h.long * q - s * v; z = h.z + s * h.long * q + c * v } else { x = h.x + cos(a) * h.r * q; z = h.z + sin(a) * h.r * q }
            g.particles.add(Particle(x, h.y + 0.15f, z, cos(a) * 1.5f, 2.5f + r.nextFloat() * 4f, sin(a) * 1.5f, 0.4f + r.nextFloat() * 0.35f, if (it % 3 == 0) 0xFFC8B8A0.toInt() else h.color.toInt(), 0.12f, 5f, it % 3 != 0)) }
        if (h.effect == Hazard.BURN) { g.glows.add(Glow(h.x, h.y + 0.6f, h.z, 1.2f, 1f, 0.55f, 0.2f, 6f)); g.sound(Sfx.EXPLODE, h.x, h.z, 1.1f) } else if (h.effect == Hazard.CHILL) g.sound(Sfx.GLASS, h.x, h.z, 0.8f) else g.sound(Sfx.THUD, h.x, h.z, 0.9f)
        if (h.r > 2f && g.dist2(g.player.x, g.player.z, h.x, h.z) < 200f) g.shake = max(g.shake, 0.18f)
    }
    fun clear() = list.clear()
}
