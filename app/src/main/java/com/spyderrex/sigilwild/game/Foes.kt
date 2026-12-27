package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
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
 * The things out there that need more than a sword and a good attitude: knights that have to be got round, beasts that charge, casters
 * who won't stand still, and the Great Beasts, which walk through forests as if they were long grass.
 */
class Foes(private val g: Game) {
    companion object {
        val big = setOf(MobType.COLOSSUS, MobType.ASHWYRM, MobType.THUNDERHORN, MobType.BROODMOTHER, MobType.WALKER, MobType.SANDMAW, MobType.GALLOWROOT, MobType.WINTER)
        private val own = big + setOf(MobType.DRAKE, MobType.DRONE, MobType.HUNTSMAN) + Nightfolk.own
    }
    /** Does this one move by its own rules? */
    fun moves(m: Mob) = m.type in own
    private val r get() = g.rnd
    /** The ground under the trees. */
    internal fun ground(x: Float, z: Float): Float { val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (!g.world.ready(bx, bz)) return g.world.gen.height(bx, bz) + 1f; var y = g.world.surfaceY(bx, bz); while (y > 1) { val b = g.world.get(bx, y, bz); if (b > 0 && B.solid[b] && !Timber.trunk[b] && !Timber.crown[b]) break; y-- }; return max(y, g.world.waterY(bx, bz) - 2) + 1f }
    private fun face(m: Mob, a: Float, k: Float) { var d = a - m.yaw; while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat(); m.yaw += d * k.coerceAtMost(1f) }
    private fun puff(x: Float, y: Float, z: Float, n: Int, col: Int, v: Float, size: Float = 0.12f, glow: Boolean = false) { if (g.particles.size < 700) repeat(n) { val a = r.nextFloat() * 6.283f; g.particles.add(Particle(x, y, z, cos(a) * v * r.nextFloat(), v * 0.4f * r.nextFloat(), sin(a) * v * r.nextFloat(), 0.7f + r.nextFloat() * 0.4f, col, size, if (glow) -0.5f else 5f, glow)) } }
    /** Everything within reach of a blow that isn't aimed at anyone in particular. */
    private fun quake(m: Mob, rad: Float, dmg: Float): Int {
        for (o in g.mobs) if (o.side == 1 && !o.dead && g.dist2(o.x, o.z, m.x, m.z) < rad * rad) { g.realms.wound(o, (dmg * 0.8f).toInt()); o.vx += (o.x - m.x) * 1.5f; o.vz += (o.z - m.z) * 1.5f; o.vy = 5f }
        for (k in 0 until 36) { val a = k * 0.1745f; g.particles.add(Particle(m.x + cos(a) * rad * 0.4f, m.y + 0.2f, m.z + sin(a) * rad * 0.4f, cos(a) * rad * 1.3f, 1.4f, sin(a) * rad * 1.3f, 0.55f, 0xFFC8B8A0.toInt(), 0.13f)) }
        g.sound(Sfx.THUD, m.x, m.z, 0.7f); g.sound(Sfx.STONES, m.x, m.z, 0.8f); if (m.distTo(g.player) < 26f) g.shake = max(g.shake, 0.4f)
        return if (g.dist2(g.player.x, g.player.z, m.x, m.z) < rad * rad && abs(g.player.y - m.y) < 4f && g.dodgeT <= 0f) { g.player.vy = max(g.player.vy, 5f); dmg.toInt() } else 0
    }
    /** Trees that were in the way. */
    private fun trample(m: Mob, rad: Int) {
        m.tramT -= 1f; if (m.tramT > 0f) return; m.tramT = 5f; val bx = floor(m.x).toInt(); val bz = floor(m.z).toInt(); val y0 = floor(m.y).toInt(); var n = 0
        for (dz in -rad..rad) for (dx in -rad..rad) for (y in y0..y0 + 2) { val b = g.world.get(bx + dx, y, bz + dz); if (b <= 0 || g.isEdit(bx + dx, y, bz + dz)) continue; if (Timber.trunk[b]) { g.world.set(bx + dx, y, bz + dz, B.AIR); g.timber.cut(bx + dx, y, bz + dz, m.x, m.z); if (++n >= 2) return; break } else if (Timber.crown[b]) g.world.set(bx + dx, y, bz + dz, B.AIR) }
    }
    private fun wallAhead(x: Float, z: Float, y: Float): Boolean { val bx = floor(x).toInt(); val bz = floor(z).toInt(); val h = ground(x, z); return h - y > 3.5f || g.world.get(bx, floor(y + 1.5f).toInt(), bz).let { it > 0 && B.solid[it] && g.isEdit(bx, floor(y + 1.5f).toInt(), bz) } }

    /** One step for the ones with rules of their own. Returns what it did to you. */
    fun move(m: Mob, dt: Float): Int {
        if (m.dead) { m.deathT += dt * (if (m.type in big) 0.35f else 1f); if (m.type in big && r.nextFloat() < dt * 12f) puff(m.x + r.nextFloat() * 3 - 1.5f, m.y + r.nextFloat() * 4, m.z + r.nextFloat() * 3 - 1.5f, 4, 0xFFFFE0A0.toInt(), 2f, 0.12f, true); return 0 }
        m.hurt -= dt; m.attackAnim = (m.attackAnim - dt * 2f).coerceAtLeast(0f); m.skillA -= dt; m.skillB -= dt; m.attackCd -= dt; m.slowT -= dt; m.hoverPhase += dt; m.allyCd -= dt
        val t: Body = m.target?.takeIf { !it.dead } ?: g.player; val dx = t.x - m.x; val dz = t.z - m.z; val d = sqrt(dx * dx + dz * dz) + 0.01f; if (!m.aggro && m.distTo(g.player) < 34f) m.aggro = true
        if (!m.aggro && m.side == 0 && m.type !in Nightfolk.own) return 0
        return when (m.type) { MobType.ASHWYRM, MobType.DRAKE -> wing(m, t, d, dt); MobType.DRONE -> drone(m, t, d, dt); MobType.SANDMAW -> maw(m, t, d, dt); in Nightfolk.own -> g.nightfolk.move(m, dt); else -> giant(m, t, d, dt) }
    }

    // ------------------------------------------------------------------ on foot, and very large
    private fun giant(m: Mob, t: Body, d: Float, dt: Float): Int {
        val frac = m.hp.toFloat() / m.maxHp; val hot = if (frac < 0.4f) 1.35f else 1f; var hit = 0; val toward = atan2(t.z - m.z, t.x - m.x)
        // hurt it enough and it goes down on one knee
        if (m.mark == 0) m.mark = m.hp
        if (m.stun > 0f) { m.stun -= dt; m.mark = m.hp; if (r.nextFloat() < dt * 8f) puff(m.x, m.y + m.height * 0.9f, m.z, 1, 0xFFFFE070.toInt(), 1f, 0.1f, true); settle(m, dt); return 0 }
        if (m.mark - m.hp > m.maxHp * 0.2f) { m.stun = 5f; m.tele = 0f; m.dashT = 0f; m.slamT = -1f; g.sound(Sfx.ROAR, m.x, m.z, 0.7f); g.pop(m.x, m.y + m.height + 0.5f, m.z, "Down! Hit it now!", 0xFFFFE070.toInt()); return 0 }
        if (m.tele > 0f) { m.tele -= dt; face(m, toward, dt * 5f); if (r.nextFloat() < dt * 20f) puff(m.x - cos(m.yaw) * 1.5f, m.y + 0.2f, m.z - sin(m.yaw) * 1.5f, 1, 0xFFC8B8A0.toInt(), 3f)
            if (m.tele <= 0f) when (m.act) { 1 -> { m.dashT = 1.5f; m.dashA = toward; g.sound(Sfx.ROAR, m.x, m.z, 1.1f) }; 2 -> { m.dashT = 0.95f; m.dashA = toward; m.leap = min(16f, d); g.sound(Sfx.SWING, m.x, m.z, 0.5f) }; 5 -> {}; else -> { m.attackAnim = 1f; hit = quake(m, if (m.type == MobType.COLOSSUS) 6.4f else 4.6f, m.damage * 1.3f) } }
            settle(m, dt); return hit }
        if (m.dashT > 0f) { m.dashT -= dt
            if (m.act == 2) { val v = m.leap / 0.95f; m.x += cos(m.dashA) * v * dt; m.z += sin(m.dashA) * v * dt; val k = 1f - m.dashT / 0.95f; m.y = ground(m.x, m.z) + sin(k * PI.toFloat()) * 5f; if (m.dashT <= 0f) { m.y = ground(m.x, m.z); return quake(m, 4.2f, m.damage * 1.2f) }; return 0 }
            val v = 15f * hot; val nx = m.x + cos(m.dashA) * v * dt; val nz = m.z + sin(m.dashA) * v * dt; m.yaw = m.dashA
            if (wallAhead(nx + cos(m.dashA) * m.halfW, nz + sin(m.dashA) * m.halfW, m.y)) { m.dashT = 0f; m.stun = 4.5f; g.shake = max(g.shake, 0.5f); g.sound(Sfx.THUD, m.x, m.z, 0.6f); g.sound(Sfx.STONES, m.x, m.z, 0.9f); g.pop(m.x, m.y + m.height + 0.4f, m.z, "Stuck fast!", 0xFFFFE070.toInt()); return 0 }
            m.x = nx; m.z = nz; m.walkPhase += dt * 16f; trample(m, 2); puff(m.x, m.y + 0.2f, m.z, 1, 0xFFC8B8A0.toInt(), 3f); settle(m, dt)
            if (m.attackCd <= 0f && m.distTo(g.player) < m.halfW + 1.3f && g.dodgeT <= 0f) { m.attackCd = 1.4f; g.player.vx += cos(m.dashA) * 14f; g.player.vz += sin(m.dashA) * 14f; g.player.vy = 6f; hit = (m.damage * 1.4f).toInt() }
            for (o in g.mobs) if (o.side == 1 && !o.dead && o.allyCd <= 0f && g.dist2(o.x, o.z, m.x, m.z) < (m.halfW + 1f).let { it * it }) { g.realms.wound(o, m.damage); o.vy = 6f; o.allyCd = 0.6f }
            return hit }
        val reach = m.halfW + 2.6f; face(m, toward, dt * 3f * hot)
        when (m.type) {
            MobType.COLOSSUS -> {
                if (d < reach + 1.5f && m.skillA <= 0f) { m.skillA = 4.2f / hot; m.act = 0; m.tele = 1.0f; warn(m); return 0 }
                if (d in 9f..34f && m.skillB <= 0f) { m.skillB = 5.5f / hot; m.attackAnim = 1f; rock(m, t, d) }
                if (frac < 0.66f && m.calls == 0 || frac < 0.33f && m.calls == 1) { m.calls++; brood(m, MobType.CRAWLER, 3); g.say("Things that were living on it drop off, and look for you.") } }
            MobType.THUNDERHORN -> { if (d in 6f..26f && m.skillA <= 0f) { m.skillA = 6f / hot; m.act = 1; m.tele = 0.95f; warn(m); return 0 }; if (d < reach && m.skillB <= 0f) { m.skillB = 4f / hot; m.act = 0; m.tele = 0.8f; warn(m); return 0 } }
            MobType.WALKER -> { if (m.skillB <= 0f && d in 4f..32f) { m.shots = 8; m.skillB = 6f / hot; warn(m) }; if (m.shots > 0 && m.attackCd <= 0f) { m.attackCd = 0.16f; m.shots--; bolt(m, t, 30f, m.damage / 3, 0xFFFF5A4A, "a Shear walker's guns", 0.05f) }
                if (d < reach + 1f && m.skillA <= 0f) { m.skillA = 5f / hot; m.act = 0; m.tele = 0.8f; warn(m); return 0 }; if (frac < 0.5f && m.calls == 0) { m.calls = 1; brood(m, MobType.DRONE, 3); g.say("Its back opens, and drones come out.") } }
            MobType.HUNTSMAN -> { if (d in 6f..24f && m.skillA <= 0f) { m.skillA = 4.6f / hot; m.act = 1; m.tele = 0.75f * g.rule.tell; warn(m); return 0 }
                if (m.skillB <= 0f && t === g.player) { m.skillB = 7f / hot; m.attackAnim = 1f; val h = g.hazards.burst(g.player.x, g.player.y, g.player.z, 1.8f, 0.95f, m.damage * 0.6f, "the Huntsman's snare", 0xFFB0E8FF, Hazard.ROOT); h.chase = 2.6f; h.from = floatArrayOf(m.x, m.y + 2.4f, m.z); if (frac < 0.5f) for (k in -1..1) bolt(m, t, 20f, m.damage / 2, 0xFFB0E8FF, "a pale arrow", 0.16f) }
                if (frac < 0.6f && m.calls == 0) { m.calls = 1; brood(m, MobType.FROSTWOLF, 3); g.say("The Huntsman whistles, and his hounds come.") } }
            MobType.GALLOWROOT -> { if (m.burned > 0f) m.memo = 5f; m.memo -= dt; if (m.memo <= 0f && m.hp < m.maxHp) { m.memo2 += m.maxHp * 0.004f * dt; if (m.memo2 >= 1f) { m.hp += m.memo2.toInt(); m.memo2 = 0f }; g.tip("gallow", "Gallowroot heals itself while it stands. Set it alight and it can't.") }
                if (m.skillA <= 0f && d < 17f) { m.skillA = 6f / hot; m.attackAnim = 1f; warn(m); val n = if (frac < 0.5f) 3 else 2; for (k in -n..n) g.hazards.line(m.x, m.y, m.z, toward + k * 0.3f, 17f, 0.8f, 1.15f, m.damage * 0.95f, "Gallowroot's roots", 0xFF9AB04A, Hazard.ROOT); m.act = 5; m.tele = 1.1f; return 0 }
                if (d < reach + 1f && m.skillB <= 0f) { m.skillB = 5f / hot; m.act = 0; m.tele = 0.9f; warn(m); return 0 }
                if (frac < 0.66f && m.calls == 0 || frac < 0.33f && m.calls == 1) { m.calls++; brood(m, MobType.BRIARBACK, 2); g.say("Two of the bushes at its feet get up.") } }
            MobType.WINTER -> { if (t === g.player && d < 12f) { g.warmth = max(0f, g.warmth - dt * 3f) }; if (r.nextFloat() < dt * 14f) puff(m.x + r.nextFloat() * 3 - 1.5f, m.y + r.nextFloat() * 5f, m.z + r.nextFloat() * 3 - 1.5f, 1, 0xFFE8F4FF.toInt(), 1f, 0.1f, true)
                if (m.skillB <= 0f && t === g.player) { m.skillB = 6.5f / hot; m.attackAnim = 1f; warn(m); for (k in 0 until (if (frac < 0.5f) 8 else 5)) { val h = g.hazards.burst(g.player.x + r.nextFloat() * 9 - 4.5f, g.player.y, g.player.z + r.nextFloat() * 9 - 4.5f, 2.0f, 0.95f + k * 0.17f, m.damage * 0.8f, "Mother Winter's hail", 0xFFA8E0FF, Hazard.CHILL); h.sky = true } }
                if (m.skillA <= 0f && d < 15f) { m.skillA = 7f / hot; warn(m); for (k in 0 until (if (frac < 0.5f) 2 else 1)) g.hazards.ring(m.x, m.y, m.z, 16f, 1.0f + k, m.damage * 0.9f, "Mother Winter", 0xFFC8ECFF, 7f); m.act = 5; m.tele = 0.9f; return 0 }
                if (frac < 0.5f && m.calls == 0) { m.calls = 1; brood(m, MobType.RIMEWRAITH, 2); g.say("She breathes out, and two of her children step out of the breath.") } }
            else -> { if (d in 5f..18f && m.skillA <= 0f) { m.skillA = 6f / hot; m.act = 2; m.tele = 0.7f; warn(m); return 0 }
                if (m.skillB <= 0f) { m.skillB = 9f / hot; if (r.nextBoolean() && t === g.player && d < 22f) { g.slowT = 3f; g.say("Web! Your boots are stuck."); puff(g.player.x, g.player.y + 0.4f, g.player.z, 14, 0xFFF0F0F0.toInt(), 2f, 0.08f) } else brood(m, MobType.CRAWLER, 3) } }
        }
        val v = m.type.speed * (if (m.slowT > 0f) 0.6f else 1f) * hot
        if (d > reach) { val nx = m.x + cos(m.yaw) * v * dt; val nz = m.z + sin(m.yaw) * v * dt; if (!wallAhead(nx + cos(m.yaw) * m.halfW, nz + sin(m.yaw) * m.halfW, m.y)) { m.x = nx; m.z = nz } else for (o in if (m.id % 2 == 0) floatArrayOf(1.2f, -1.2f, 2.2f, -2.2f) else floatArrayOf(-1.2f, 1.2f, -2.2f, 2.2f)) { val a = m.yaw + o; val ax = m.x + cos(a) * v * dt; val az = m.z + sin(a) * v * dt; if (!wallAhead(ax + cos(a) * m.halfW, az + sin(a) * m.halfW, m.y)) { m.x = ax; m.z = az; break } }
            val was = (m.walkPhase / PI.toFloat()).toInt(); m.walkPhase += dt * v * 0.9f; if (m.type == MobType.COLOSSUS && (m.walkPhase / PI.toFloat()).toInt() != was) { g.sound(Sfx.STOMP, m.x, m.z, 0.6f); if (m.distTo(g.player) < 20f) g.shake = max(g.shake, 0.14f); puff(m.x, m.y + 0.2f, m.z, 5, 0xFFC8B8A0.toInt(), 3f) }; trample(m, if (m.type == MobType.COLOSSUS) 2 else 1) }
        else if (m.attackCd <= 0f) { m.attackCd = 1.5f; m.attackAnim = 1f; if (t === g.player) { if (g.dodgeT <= 0f && abs(g.player.y - m.y) < m.height) hit = m.damage } else (t as? Mob)?.let { g.realms.wound(it, m.damage) } }
        settle(m, dt); return hit
    }
    /** Mostly mouth, and all of it underneath you. */
    private fun maw(m: Mob, t: Body, d: Float, dt: Float): Int {
        val h = ground(m.x, m.z); val frac = m.hp.toFloat() / m.maxHp; val hot = if (frac < 0.45f) 1.35f else 1f; var hit = 0; val toward = atan2(t.z - m.z, t.x - m.x); if (m.mark == 0) m.mark = m.hp
        if (m.act == 0) { // under
            m.hid = true; m.y = h - 3.6f; m.dashT -= dt; val v = m.type.speed * hot; if (d > 1f) { m.x += cos(toward) * v * dt; m.z += sin(toward) * v * dt }; m.yaw = toward; if (r.nextFloat() < dt * 40f) puff(m.x + r.nextFloat() * 2 - 1f, h + 0.2f, m.z + r.nextFloat() * 2 - 1f, 1, 0xFFD8C08A.toInt(), 4f, 0.22f); if (m.distTo(g.player) < 22f) g.shake = max(g.shake, 0.08f)
            if (d < 6f && m.dashT <= 0f) { m.act = 1; val q = g.hazards.burst(t.x, t.y, t.z, 4.4f, 1.45f / hot, m.damage * 1.2f, m.title, 0xFFE8C070, Hazard.TOSS); q.chase = 2.0f; g.sound(Sfx.STONES, m.x, m.z, 0.5f)
                q.then = { z -> m.x = z.x; m.z = z.z; m.y = ground(m.x, m.z); m.hid = false; m.act = 2; m.dashT = 7.5f; m.mark = m.hp; m.skillA = 1.5f; g.sound(Sfx.ROAR_BIG, m.x, m.z, 0.7f); g.shake = max(g.shake, 0.5f); if (m.hp < m.maxHp / 2) { g.hazards.ring(m.x, m.y, m.z, 14f, 0.35f, m.damage * 0.8f, m.title, 0xFFE8C070, 7.5f) } } }
            return 0 }
        if (m.act == 1) { m.hid = true; m.y = h - 3.6f; m.memo += dt; if (m.memo > 5f) { m.memo = 0f; m.act = 0 }; return 0 }
        m.memo = 0f; m.y += (h - m.y) * min(1f, dt * 10f); m.onGround = true; m.dashT -= dt; if (m.stun > 0f) { m.stun -= dt; if (m.stun <= 0f) m.dashT = min(m.dashT, 1f); return 0 }
        if (m.mark - m.hp > m.maxHp * 0.14f) { m.stun = 4f; m.mark = m.hp; g.pop(m.x, m.y + m.height + 0.5f, m.z, "Down! Hit it now!", 0xFFFFE070.toInt()); g.sound(Sfx.ROAR, m.x, m.z, 0.6f); return 0 }
        face(m, toward, dt * 2.2f * hot)
        if (m.skillA <= 0f && d in 4f..22f) { m.skillA = 2.6f / hot; m.attackAnim = 1f; for (k in 0 until 3) { val q = g.hazards.burst(t.x + r.nextFloat() * 5 - 2.5f, t.y, t.z + r.nextFloat() * 5 - 2.5f, 1.7f, 0.95f + k * 0.15f, m.damage * 0.6f, "a mouthful of sand", 0xFFD8C08A); q.from = floatArrayOf(m.x, m.y + 2.6f, m.z) } }
        if (d < m.halfW + 2.6f && m.attackCd <= 0f) { m.attackCd = 1.8f; m.attackAnim = 1f; val a = m.yaw; val q = g.hazards.burst(m.x + cos(a) * 2.6f, m.y, m.z + sin(a) * 2.6f, 2.4f, 0.6f, m.damage.toFloat(), m.title); q.wild = false }
        if (frac < 0.5f && m.calls == 0) { m.calls = 1; brood(m, MobType.DUNE_RIPPER, 2); g.say("Two smaller furrows come racing in from the dark.") }
        if (m.dashT <= 0f) { m.act = 0; m.dashT = 2.6f / hot; m.hid = true; for (k in 0 until 24) puff(m.x, h + 0.3f, m.z, 1, 0xFFD8C08A.toInt(), 6f, 0.2f); g.sound(Sfx.DIG, m.x, m.z, 0.5f) }
        return hit
    }
    private fun warn(m: Mob) = g.pop(m.x, m.y + m.height + 0.4f, m.z, "!", 0xFFFFE0A0.toInt())
    private fun settle(m: Mob, dt: Float) { val h = ground(m.x, m.z); m.y += (h - m.y) * (dt * 7f).coerceAtMost(1f); m.onGround = true; m.vx = 0f; m.vz = 0f; m.vy = 0f }
    private fun rock(m: Mob, t: Body, d: Float) { val sy = m.y + m.height * 0.85f; val tm = d / 17f; g.projectiles.add(Projectile(m.x, sy, m.z, (t.x - m.x) / tm, (t.y + 0.8f - sy) / tm + 4.5f * tm, (t.z - m.z) / tm, m.damage, 0xFF8A8478, arrow = true, gravity = 9f, hostile = true, by = "a boulder").also { it.big = true }); g.sound(Sfx.SWING, m.x, m.z, 0.4f) }
    private fun bolt(m: Mob, t: Body, v: Float, dmg: Int, col: Long, by: String, wild: Float) { val sy = m.y + m.height * 0.7f; val dx = t.x - m.x; val dy = t.y + 1f - sy; val dz = t.z - m.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f); val a = atan2(dz, dx) + (r.nextFloat() - 0.5f) * wild * 2; val h = sqrt(dx * dx + dz * dz)
        g.projectiles.add(Projectile(m.x + cos(a) * m.halfW, sy, m.z + sin(a) * m.halfW, cos(a) * h / l * v, dy / l * v, sin(a) * h / l * v, max(3, dmg), col, gravity = 0f, hostile = true, by = by)); g.sound(Sfx.FIRE, m.x, m.z, 0.9f) }
    private fun brood(m: Mob, t: MobType, n: Int) { if (g.mobs.count { it.type == t && !it.dead } > 7) return; repeat(n) { val a = r.nextFloat() * 6.283f; val x = m.x + cos(a) * (m.halfW + 1.5f); val z = m.z + sin(a) * (m.halfW + 1.5f); g.mobs.add(Mob(t, x, ground(x, z) + 0.3f, z, m.level / 2).also { it.aggro = true; it.side = m.side }) } }

    // ------------------------------------------------------------------ on the wing
    private fun wing(m: Mob, t: Body, d: Float, dt: Float): Int {
        val great = m.type == MobType.ASHWYRM; val R = if (great) 17f else 9f; val H = if (great) 10f else 6f; val frac = m.hp.toFloat() / m.maxHp; val hot = if (frac < 0.35f) 1.4f else 1f; m.walkPhase += dt * (if (m.act == 3) 2f else 9f)
        val h = ground(m.x, m.z)
        when (m.act) {
            0 -> { // round and round, spitting
                m.orbit += dt * (if (great) 0.62f else 0.9f) * hot; val tx = t.x + cos(m.orbit) * R; val tz = t.z + sin(m.orbit) * R; val ty = max(ground(t.x, t.z), h) + H + sin(m.hoverPhase * 1.4f)
                fly(m, tx, ty, tz, (if (great) 13f else 9f) * hot, dt)
                if (m.skillA <= 0f && d < R * 1.8f) { m.skillA = (if (great) 1.5f else 2.4f) / hot; val dmg = if (great) m.damage / 2 else (m.damage * 0.6f).toInt(); for (k in 0 until (if (great) 3 else 1)) bolt(m, t, 17f, dmg, 0xFFFF8030, if (great) "the Ashwyrm's breath" else "drakefire", if (great) 0.09f else 0.04f); m.attackAnim = 1f }
                if (m.skillB <= 0f) { m.act = 1; m.tele = 0.9f; g.sound(Sfx.ROAR, m.x, m.z, if (great) 0.55f else 1.3f); warn(m) } }
            1 -> { m.tele -= dt; fly(m, m.x, m.y + 2f, m.z, 4f, dt); face(m, atan2(t.z - m.z, t.x - m.x), dt * 6f); if (m.tele <= 0f) { m.act = 2; m.dashA = atan2(t.z - m.z, t.x - m.x); val back = min(d * 0.5f, if (great) 3.8f else 1.4f); m.leap = t.x - cos(m.dashA) * back; m.orbit = t.z - sin(m.dashA) * back; m.dashT = 1.6f } }
            2 -> { m.dashT -= dt; val tx = m.leap; val tz = m.orbit; val ty = ground(tx, tz) + 0.4f; fly(m, tx, ty, tz, (if (great) 24f else 17f), dt); var hit = 0
                if (m.attackCd <= 0f && m.distTo(g.player) < m.halfW + 1.6f && g.dodgeT <= 0f) { m.attackCd = 1.2f; hit = (m.damage * 1.2f).toInt(); g.player.vy = 6f }
                for (o in g.mobs) if (o.side == 1 && !o.dead && o.allyCd <= 0f && g.dist2(o.x, o.z, m.x, m.z) < 6f) { g.realms.wound(o, m.damage); o.allyCd = 0.7f }
                if (m.dashT <= 0f || g.dist2(m.x, m.z, tx, tz) < 2f && m.y < ty + 1f) { m.act = 3; m.dashT = (if (great) 7f else 4f); if (great) hit = max(hit, quake(m, 4.5f, m.damage * 0.9f)); if (g.stat("tip_wyrm") == 0) { g.stats["tip_wyrm"] = 1; g.say("It's down! Get in close while it's on the ground.") } }; return hit }
            else -> { // on the ground, and within reach
                m.dashT -= dt; m.y += (h - m.y) * min(1f, dt * 8f); m.onGround = true; face(m, atan2(t.z - m.z, t.x - m.x), dt * 2.5f); if (great) trample(m, 1); var hit = 0
                if (d < m.halfW + 2.2f && m.attackCd <= 0f) { m.attackCd = 1.4f; m.attackAnim = 1f; if (t === g.player) { if (g.dodgeT <= 0f) hit = m.damage } else (t as? Mob)?.let { g.realms.wound(it, m.damage) } }
                if (m.dashT <= 0f) { m.act = 0; m.onGround = false; m.skillB = (if (great) 11f else 9f) / hot; m.orbit = atan2(m.z - t.z, m.x - t.x); puff(m.x, m.y + 0.3f, m.z, 12, 0xFFC8B8A0.toInt(), 5f) }; return hit }
        }
        return 0
    }
    private fun fly(m: Mob, tx: Float, ty: Float, tz: Float, v: Float, dt: Float) {
        val dx = tx - m.x; val dy = ty - m.y; val dz = tz - m.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f); val k = min(1f, v * dt / l); m.vx += (dx / l * v - m.vx) * min(1f, dt * 3f); m.vz += (dz / l * v - m.vz) * min(1f, dt * 3f)
        m.x += dx * k; m.y += dy * k; m.z += dz * k; m.onGround = false; if (abs(dx) + abs(dz) > 0.5f) face(m, atan2(dz, dx), dt * 5f); m.y = max(m.y, ground(m.x, m.z) + 0.2f)
    }
    /** Small, quick, and made in a factory somewhere. */
    private fun drone(m: Mob, t: Body, d: Float, dt: Float): Int {
        if (m.skillB <= 0f) { m.skillB = 2f + r.nextFloat() * 2f; m.orbit = r.nextFloat() * 6.283f }
        val R = 7f; fly(m, t.x + cos(m.orbit) * R, max(ground(t.x, t.z), t.y) + 2.6f + sin(m.hoverPhase * 2f + m.id) * 0.6f, t.z + sin(m.orbit) * R, m.type.speed * (if (m.slowT > 0f) 0.5f else 1f), dt); m.yaw = atan2(t.z - m.z, t.x - m.x)
        if (m.skillA <= 0f && d < 16f) { m.skillA = 1.7f + r.nextFloat(); bolt(m, t, 24f, m.damage, 0xFFFF5A4A, "a Shear drone", 0.07f); m.attackAnim = 1f }
        return 0
    }

    // ------------------------------------------------------------------ the ones that walk like everything else, with a trick each
    fun extras(m: Mob, dt: Float) {
        g.nightfolk.extras(m, dt)
        val p = g.player; val d = m.distTo(p); if (m.stun > 0f) { m.stun -= dt; m.vx *= 0.6f; m.vz *= 0.6f; return }
        when (m.type) {
            MobType.GRAVEMAW -> {
                if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; m.yaw = atan2(p.z - m.z, p.x - m.x); if (m.tele <= 0f) { m.dashT = 0.85f; m.dashA = m.yaw; g.sound(Sfx.ROAR, m.x, m.z, 1.5f) }; return }
                if (m.dashT > 0f) { m.dashT -= dt; val ox = m.x; val oz = m.z; m.vx = cos(m.dashA) * 15f; m.vz = sin(m.dashA) * 15f; m.yaw = m.dashA; val b = m.move(g.world, dt)
                    if (m.attackCd <= 0f && d < m.halfW + 1.2f && g.dodgeT <= 0f) { m.attackCd = 1.3f; g.hurt((m.damage * 1.3f), m.title, true); p.vx += cos(m.dashA) * 11f; p.vz += sin(m.dashA) * 11f; p.vy = 5f; m.dashT = 0f }
                    else if (b && g.dist2(ox, oz, m.x, m.z) < 0.01f) { m.dashT = 0f; m.stun = 2.8f; g.pop(m.x, m.y + m.height + 0.3f, m.z, "Dazed!", 0xFFFFE070.toInt()); g.sound(Sfx.THUD, m.x, m.z, 0.9f) }; return }
                m.skillA -= dt; if (m.aggro && m.skillA <= 0f && d in 4.5f..14f && m.onGround) { m.skillA = 6f; m.tele = 0.8f; warn(m) } }
            MobType.HEXER -> { m.skillA -= dt; m.skillB -= dt; if (!m.aggro) return
                if (d < 5f && m.skillB <= 0f) { m.skillB = 5f; puff(m.x, m.y + 1f, m.z, 14, 0xFFC08AF0.toInt(), 3f, 0.1f, true); val a = r.nextFloat() * 6.283f; val s = Sense.dry(g.world, m, p.x + cos(a) * 10f, p.y, p.z + sin(a) * 10f); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.settle(); puff(m.x, m.y + 1f, m.z, 14, 0xFFC08AF0.toInt(), 3f, 0.1f, true); g.sound(Sfx.PORTAL, m.x, m.z, 1.2f) }
                if (d < 9f) { m.vx -= (p.x - m.x) / d * 7f * dt; m.vz -= (p.z - m.z) / d * 7f * dt }
                if (m.skillA <= 0f && d < 20f) { m.skillA = 2.1f; m.attackAnim = 1f; bolt(m, p, 14f, m.damage, 0xFFC08AF0, "a Hexer's bolt", 0.03f); if (r.nextFloat() < 0.18f && g.mobs.count { it.type == MobType.HOLLOW && !it.dead } < 4) { brood(m, MobType.HOLLOW, 2); g.pop(m.x, m.y + 2.2f, m.z, "Rise", 0xFFC08AF0.toInt()) } } }
            MobType.SHADE -> { if (m.aggro && d < 1.6f && m.allyCd <= 0f) { m.allyCd = 1.2f; g.mana = max(0f, g.mana - 9f) }; if (r.nextFloat() < dt * 5f) g.particles.add(Particle(m.x, m.y + 1f, m.z, 0f, 0.5f, 0f, 0.8f, 0xFF1A1030.toInt(), 0.14f, -0.2f)) }
            MobType.TROOPER -> { m.skillA -= dt; if (m.aggro && m.target == null) { if (d < 6f) { m.vx -= (p.x - m.x) / d * 6f * dt; m.vz -= (p.z - m.z) / d * 6f * dt }; if (m.skillA <= 0f && d in 3f..24f) { m.skillA = 0.9f + r.nextFloat() * 0.8f; m.attackAnim = 1f; bolt(m, p, 30f, (m.damage * 0.7f).toInt(), 0xFFFF5A4A, "a Shear rifle", 0.05f) } } }
            else -> {}
        }
    }
    /** How a blow lands on the awkward ones. */
    fun soften(m: Mob, heavy: Boolean): Float {
        if (m.stun > 0f) return if (m.type in Guardians.all) 1.6f * g.guardians.soften(m, heavy).coerceAtLeast(0.1f).let { if (m.type == MobType.TOLLER) 1f else it } else 1.6f
        if (m.type.boss) { val k = g.guardians.soften(m, heavy); if (k != 1f) return k }
        if (m.type == MobType.RUST_KNIGHT && !heavy) { var a = atan2(g.player.z - m.z, g.player.x - m.x) - m.yaw; while (a > PI) a -= (2 * PI).toFloat(); while (a < -PI) a += (2 * PI).toFloat(); if (abs(a) < 1.1f) { g.pop(m.x, m.y + m.height + 0.5f, m.z, "Clang!", 0xFFC8D0D8.toInt()); g.sound(Sfx.CLANG, m.x, m.z); g.tip("knight", "Its shield turns blows from the front. Dodge past and strike from behind, or use an axe, a mace, an arrow it isn't expecting, or magic."); return 0.2f } }
        return 1f
    }

    // ------------------------------------------------------------------ where they turn up
    /** Now and then, something worse than usual. */
    fun wander(x: Int, y: Int, z: Int, bio: Int, level: Int): Boolean {
        if (g.difficulty < 1 || g.day < 4 || g.worlds.away) return false; val far = sqrt(g.dist2(x.toFloat(), z.toFloat(), 0f, 0f)); val worst = g.mobs.count { it.type in setOf(MobType.RUST_KNIGHT, MobType.GRAVEMAW, MobType.HEXER, MobType.SHADE, MobType.DRAKE) && !it.dead }; if (worst >= g.difficulty) return false
        val t = if (g.isNight) { val q = r.nextFloat(); if (q > 0.22f + level * 0.03f) return false; if (q < 0.08f) MobType.SHADE else if (q < 0.15f) MobType.RUST_KNIGHT else MobType.HEXER } else { if (far < 420f || r.nextFloat() > 0.025f + level * 0.004f) return false; if (bio == Biome.PEAKS || bio == Biome.ASHLANDS || r.nextFloat() < 0.35f) MobType.DRAKE else MobType.GRAVEMAW }
        g.mobs.add(Mob(t, x + 0.5f, y + (if (t == MobType.DRAKE) 8f else 0f), z + 0.5f, level)); return true
    }
}
