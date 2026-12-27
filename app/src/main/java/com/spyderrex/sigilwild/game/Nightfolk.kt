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
 * Every kind of place grows its own kind of trouble: things that burst, things that wait under the sand, things that shouldn't be looked at.
 * Each has one idea, shows you what it's about to do, and can be beaten by anybody who has worked out what the idea is.
 */
class Nightfolk(private val g: Game) {
    companion object {
        /** These don't walk like everything else. */
        val own = setOf(MobType.DUNE_RIPPER, MobType.GALESHRIEK, MobType.CANDLE)
        /** These come close only when something has gone wrong. */
        private val shy = setOf(MobType.RIMEWRAITH, MobType.GRAVECALLER, MobType.FIREBRAND, MobType.GAZER)
        private val risen = setOf(MobType.HOLLOW, MobType.BONEGUARD, MobType.CUTTER, MobType.BRUTE, MobType.FIREBRAND, MobType.CRAWLER)
        const val POUNCE = 0; const val SPIT = 1; const val CHARGE = 2; const val BLINK = 3; const val SPINES = 4; const val HOWL = 5
    }
    private val r get() = g.rnd
    private val p get() = g.player
    private val tell get() = g.rule.tell
    private class Dead(val x: Float, val y: Float, val z: Float, val level: Int, val at: Float, val old: Boolean)
    private val fallen = ArrayDeque<Dead>(); private var clock = 0f
    fun tick(dt: Float) { clock += dt }

    internal fun puff(x: Float, y: Float, z: Float, n: Int, col: Long, v: Float, size: Float = 0.12f, glow: Boolean = false) { if (g.particles.size < 640) repeat(n) { val a = r.nextFloat() * 6.283f; g.particles.add(Particle(x, y, z, cos(a) * v * r.nextFloat(), v * 0.5f * r.nextFloat(), sin(a) * v * r.nextFloat(), 0.6f + r.nextFloat() * 0.5f, col.toInt(), size, if (glow) -0.5f else 5f, glow)) } }
    internal fun warn(m: Mob, s: String = "!", col: Long = 0xFFFFE0A0) = g.pop(m.x, m.y + m.height + 0.4f, m.z, s, col.toInt())
    internal fun bolt(m: Mob, turn: Float, v: Float, dmg: Float, col: Long, by: String, ty: Float = p.y + 1f) { val sy = m.y + m.height * 0.7f; val d = max(0.6f, m.distTo(p)); val vy = (ty - sy) / d * v; g.projectiles.add(Projectile(m.x + cos(turn) * (m.halfW + 0.2f), sy, m.z + sin(turn) * (m.halfW + 0.2f), cos(turn) * v, vy, sin(turn) * v, max(2, dmg.toInt()), col, gravity = 0f, hostile = true, by = by)); m.attackAnim = 1f }
    internal fun toward(m: Mob) = atan2(p.z - m.z, p.x - m.x)
    internal fun name(m: Mob) = m.title
    internal fun blink(m: Mob, dist: Float, col: Long) { puff(m.x, m.y + 1f, m.z, 14, col, 3f, 0.1f, true); val a = r.nextFloat() * 6.283f; val s = Sense.dry(g.world, m, p.x + cos(a) * dist, p.y, p.z + sin(a) * dist); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.settle(); puff(m.x, m.y + 1f, m.z, 14, col, 3f, 0.1f, true); g.sound(Sfx.PORTAL, m.x, m.z, 1.2f) }
    internal fun sees(m: Mob): Boolean { val dx = p.x - m.x; val dy = p.y + 1.4f - m.y - m.height * 0.7f; val dz = p.z - m.z; val n = max(2, (sqrt(dx * dx + dz * dz) * 1.6f).toInt()); for (i in 1 until n) { val k = i / n.toFloat(); val b = g.world.get(floor(m.x + dx * k).toInt(), floor(m.y + m.height * 0.7f + dy * k).toInt(), floor(m.z + dz * k).toInt()); if (b > 0 && B.solid[b]) return false }; return true }
    /** A jump at you, or away. True while it's in the air. */
    private fun dash(m: Mob, dt: Float, bite: Float): Boolean {
        if (m.dashT <= 0f) return false; m.dashT -= dt; m.vx = cos(m.dashA) * m.leap; m.vz = sin(m.dashA) * m.leap; m.move(g.world, dt)
        if (bite > 0f && m.attackCd <= 0f && m.distTo(p) < m.halfW + 0.95f && abs(p.y - m.y) < 1.8f) { m.attackCd = 1.1f; m.dashT = 0f; m.attackAnim = 1f; if (g.dodgeT > 0f) m.stun = max(m.stun, 1f); g.hurt(m.damage * bite, m.title, true) }
        return true
    }
    private fun spring(m: Mob, a: Float, v: Float, t: Float, up: Float) { m.dashA = a; m.leap = v; m.dashT = t; m.vy = up; m.yaw = a }
    private fun keepOff(m: Mob, d: Float, near: Float, dt: Float) { if (d < near) { val k = 8f * dt / max(0.5f, d); m.vx -= (p.x - m.x) * k; m.vz -= (p.z - m.z) * k } }
    private fun mend(m: Mob, share: Float, dt: Float) { m.memo -= dt; if (m.burned > 0f) m.memo = 4f; if (m.memo <= 0f && m.hp < m.maxHp && m.aggro) { m.memo2 += m.maxHp * share * dt; if (m.memo2 >= 1f) { val k = m.memo2.toInt(); m.memo2 -= k; m.hp = min(m.maxHp, m.hp + k); if (r.nextFloat() < 0.12f) puff(m.x, m.y + m.height * 0.6f, m.z, 1, 0xFF8AE07A, 1f, 0.09f, true) }; g.tip("mend_${m.type.name}", "${m.title}s knit themselves back together as fast as you cut them. Fire stops it.") } }

    // ------------------------------------------------------------------ waiting for you
    /** Not there, as far as you know. */
    fun lurk(m: Mob, dt: Float) {
        val d = m.distTo(p); m.hurt -= dt; m.skillA -= dt
        if (r.nextFloat() < dt * 0.7f && d < 16f && m.type == MobType.DROWNED) puff(m.x, m.y + 0.3f, m.z, 2, 0xFF9AC8D8, 0.6f, 0.07f)
        if (g.dead || g.graceT > 0f || d > (if (g.sneaking) 2.6f else 4.6f) * (0.8f + 0.2f * g.rule.eye) || abs(p.y - m.y) > 4f) return
        m.hid = false; m.aggro = true; m.skillA = 0.4f; m.attackCd = 0.8f * tell; warn(m)
        if (m.type == MobType.DROWNED) { puff(m.x, m.y + 0.6f, m.z, 20, 0xFF7AB0C8, 4f); g.sound(Sfx.SPLASH, m.x, m.z, 0.8f); m.vy = 5f } else { puff(m.x, m.y + 0.7f, m.z, 18, 0xFF5A8A3A, 3f); g.sound(Sfx.RUSTLE, m.x, m.z, 0.7f) }; g.score.say(m)
    }

    // ------------------------------------------------------------------ the ones that walk like everything else, with an idea each
    fun extras(m: Mob, dt: Float) {
        val d = m.distTo(p); m.skillA -= dt; m.skillB -= dt
        if (m.type == MobType.IMP) { imp(m, d, dt); return }
        if (m.stun > 0f) return
        val pace = 0.5f + 0.5f * tell
        when (m.type) {
            MobType.SKITTERLING, MobType.CRAWLER -> { if (dash(m, dt, 0.9f)) return
                if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; if (m.tele <= 0f) spring(m, toward(m), 10f, 0.36f, 5f); return }
                if (m.aggro && m.turn && m.onGround && m.skillA <= 0f && d in 2.2f..5f) { m.skillA = 2.6f + r.nextFloat() * 1.6f; m.tele = 0.32f * tell; warn(m) } }
            MobType.MIMIC -> { if (dash(m, dt, 1.2f)) return; if (m.aggro && m.onGround) { if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; if (m.tele <= 0f) { spring(m, toward(m), 11f, 0.45f, 6f); g.sound(Sfx.CHEST, m.x, m.z, 0.7f) }; return }; if (m.skillA <= 0f && d in 2f..7f) { m.skillA = 2.2f * pace; m.tele = 0.42f * tell; warn(m) } } }
            MobType.BLOATCAP -> {
                if (m.act == 1) { m.vx = 0f; m.vz = 0f; m.tele -= dt; if (r.nextFloat() < dt * 20f) puff(m.x, m.y + 1f, m.z, 1, 0xFFB0E050, 2f, 0.1f, true); if (m.tele <= 0f) { m.dead = true; m.hp = 0; m.deathT = 0.7f }; return }
                if (m.aggro && d < 2.5f && abs(p.y - m.y) < 2.5f) { m.act = 1; val h = g.hazards.burst(m.x, m.y, m.z, 3.2f, 1.05f, m.damage * 1.4f, m.title, 0xFFB0E050, Hazard.VENOM); h.wild = true; m.tele = h.wait; h.then = { q -> gas(q.x, q.y, q.z, 2.8f, m.damage * 0.35f) }; warn(m, "It's going to burst!", 0xFFC0F060); g.tip("bloat", "A Bloatcap swells up before it bursts. Step out of the mark on the ground, or better, burst it from a distance while its friends are standing round it.") } }
            MobType.DROWNED -> {
                if (m.aggro && m.skillA <= 0f && d in 2.4f..6.5f) { m.skillA = 5.5f * pace; val a = toward(m); m.tele = 0.75f * (0.55f + 0.45f * tell); m.yaw = a; warn(m)
                    val h = g.hazards.line(m.x, m.y, m.z, a, 7f, 0.65f, 0.75f, m.damage * 0.5f, m.title, 0xFF4AA0B8, Hazard.ROOT); h.then = { q -> if (g.dodgeT <= 0f && g.slowT > 1.2f && !m.dead && m.distTo(p) < 8f) { val k = m.distTo(p); p.vx += (m.x - p.x) / k * 13f; p.vz += (m.z - p.z) / k * 13f; p.vy = max(p.vy, 3f) } } }
                if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f } }
            MobType.RIMEWRAITH -> { if (!m.aggro) return; keepOff(m, d, 6f, dt); if (d < 5f) { g.warmth = max(0f, g.warmth - dt * 4f); if (r.nextFloat() < dt * 6f) puff(m.x, m.y + 1f, m.z, 1, 0xFFD8F0FF, 1f, 0.09f, true) }
                if (m.skillA <= 0f && d < 19f && sees(m)) { m.skillA = 2.9f * pace; val a = toward(m); for (k in -1..1) bolt(m, a + k * 0.16f, 15f, m.damage * 0.8f, 0xFFA8E0FF, "a Rimewraith's shard"); g.sound(Sfx.GLASS, m.x, m.z, 1.3f) }
                if (m.skillB <= 0f && d < 16f) { m.skillB = 7f * pace; g.hazards.burst(p.x, p.y, p.z, 2.3f, 1.15f, m.damage * 1.2f, "the cold", 0xFF9AD8FF, Hazard.CHILL).chase = 2.2f } }
            MobType.BRIARBACK -> { mend(m, 0.03f, dt)
                if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; if (m.tele <= 0f) { for (k in 0 until 9) bolt(m, k * 0.698f, 11f, m.damage * 0.55f, 0xFF8AB04A, "briar thorns", m.y + 1f); g.sound(Sfx.BOW, m.x, m.z, 0.7f) }; return }
                if (m.aggro && m.skillA <= 0f && d < 8f) { m.skillA = 5f * pace; m.tele = 0.65f * tell; warn(m) } }
            MobType.TROLL -> { if (g.daylight > 0.62f && !g.underground && !g.deep.active) { petrify(m); return }; mend(m, 0.02f, dt)
                if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; return }
                if (m.aggro && m.skillA <= 0f && d < 4.6f) { m.skillA = 4.4f * pace; val a = toward(m); m.yaw = a; val h = g.hazards.burst(m.x + cos(a) * 2f, m.y, m.z + sin(a) * 2f, 2.9f, 0.95f, m.damage * 1.3f, m.title, 0xFFFFA060, Hazard.TOSS); m.tele = h.wait + 0.25f; m.attackAnim = 1f; warn(m) }
                else if (m.aggro && m.skillB <= 0f && d in 8f..24f && sees(m)) { m.skillB = 6f * pace; m.attackAnim = 1f; boulder(m, d) } }
            MobType.GRAVECALLER -> caller(m, d, dt, pace)
            MobType.BRUTE -> { if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; return }
                if (m.aggro && m.skillA <= 0f && d < 5f && m.turn) { m.skillA = 4.2f * pace; val a = toward(m); m.yaw = a; val h = g.hazards.line(m.x, m.y, m.z, a, 5.4f, 1.0f, 0.9f, m.damage * 1.35f, m.title, 0xFFFF6A3A, Hazard.TOSS); m.tele = h.wait; warn(m); h.then = { if (!m.dead) { m.stun = 1.3f; m.attackAnim = 1f } } } }
            MobType.FIREBRAND -> { if (!m.aggro) return; keepOff(m, d, 5.5f, dt)
                if (m.skillA <= 0f && d in 3f..17f) { m.skillA = 3.4f * pace; m.attackAnim = 1f; pot(m, p.x + p.vx * 0.5f, p.z + p.vz * 0.5f, 2.0f, m.damage * 1.3f) } }
            MobType.GAZER -> gaze(m, d, dt)
            MobType.WARDEN -> { if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; return }
                if (m.aggro && m.skillA <= 0f && d < 4.4f) { m.skillA = 7f * pace; val a = toward(m); m.yaw = a; m.tele = g.hazards.line(m.x, m.y, m.z, a, 4.8f, 0.95f, 0.95f, m.damage * 1.05f, m.title, 0xFFC09AFF).wait; warn(m) } }
            MobType.CUTTER -> { if (dash(m, dt, 0f)) return; if (g.difficulty >= 2 && m.aggro && m.windT <= 0f && m.skillB <= 0f && d < 2.6f && g.input.attack && r.nextFloat() < 0.35f) { m.skillB = 4f; spring(m, toward(m) + PI.toFloat() + (r.nextFloat() - 0.5f), 9f, 0.22f, 2.5f) } }
            MobType.STALKER -> stranger(m, d, dt, pace)
            else -> {}
        }
    }
    internal fun gas(x: Float, y: Float, z: Float, rad: Float, dmg: Float) { g.hazards.pool(x, y, z, rad, 0f, 4.5f, dmg, "the spores", 0xFF9AD040, Hazard.VENOM).wild = true }
    /** A pot of fire, thrown high enough that you can see it coming. */
    internal fun pot(m: Mob, x: Float, z: Float, rad: Float, dmg: Float, wait: Float = 1.05f) { val h = g.hazards.burst(x, p.y, z, rad, wait, dmg, "${m.title}'s fire", 0xFFFF8030, Hazard.BURN); h.from = floatArrayOf(m.x, m.y + m.height * 0.8f, m.z); h.wild = true; h.then = { q -> g.hazards.pool(q.x, q.y, q.z, rad * 0.9f, 0f, 3.4f, dmg * 0.2f, "the fire", 0xFFFF7020, Hazard.BURN) }; g.sound(Sfx.SWING, m.x, m.z, 0.8f) }
    internal fun boulder(m: Mob, d: Float) { val sy = m.y + m.height * 0.85f; val tm = d / 16f; g.projectiles.add(Projectile(m.x, sy, m.z, (p.x - m.x) / tm, (p.y + 0.8f - sy) / tm + 4.5f * tm, (p.z - m.z) / tm, (m.damage * 0.9f).toInt(), 0xFF8A8478, arrow = true, gravity = 9f, hostile = true, by = "a boulder").also { it.big = true }); g.sound(Sfx.SWING, m.x, m.z, 0.5f); val h = g.hazards.burst(p.x, p.y, p.z, 1.5f, tm / (0.55f + 0.45f * tell), 0f, "a boulder", 0xFFC8B090); h.done = true }
    /** They don't do mornings. */
    private fun petrify(m: Mob) { m.dead = true; m.hp = 0; m.deathT = 0.2f; puff(m.x, m.y + 1.2f, m.z, 30, 0xFF9A9690, 4f, 0.16f); g.sound(Sfx.STONES, m.x, m.z, 0.6f); if (m.distTo(p) < 40f) { g.say("The sun touches the troll, and it stops, and it's a rock. There's something shiny in the rock."); g.dropAt(m.x, m.y + 0.8f, m.z, B.COBBLE, 8); g.dropAt(m.x + 0.4f, m.y + 0.8f, m.z, I.GLIMMER, 2 + r.nextInt(3)); g.dropAt(m.x - 0.4f, m.y + 0.8f, m.z, if (r.nextFloat() < 0.4f) I.GOLD else I.SILVER, 3 + r.nextInt(5)); g.bump("troll_stone"); g.gainXp(6 + m.level) } }

    private fun caller(m: Mob, d: Float, dt: Float, pace: Float) {
        if (!m.aggro) return; keepOff(m, d, 7f, dt); while (fallen.isNotEmpty() && clock - fallen.first().at > 45f) fallen.removeFirst()
        if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; if (r.nextFloat() < dt * 24f) puff(m.x, m.y + 1.6f, m.z, 1, 0xFF7AE0A0, 2f, 0.09f, true)
            if (m.hurt > 0.2f) { m.tele = 0f; m.skillA = 4f; m.stun = 1f; warn(m, "Broken off!", 0xFFFFE070); return }
            if (m.tele <= 0f) { val near = fallen.filter { g.dist2(it.x, it.z, m.x, m.z) < 16f * 16f }.takeLast(if (g.difficulty >= 3) 3 else 2); for (q in near) { fallen.remove(q); g.mobs.add(Mob(if (q.old) MobType.BONEGUARD else MobType.HOLLOW, q.x, q.y + 0.2f, q.z, max(0, q.level - 1)).also { it.aggro = true; it.hp = max(1, it.maxHp * 6 / 10) }); puff(q.x, q.y + 0.4f, q.z, 14, 0xFF7AE0A0, 3f, 0.11f, true) }
                if (near.isEmpty() && g.mobs.count { it.type == MobType.HOLLOW && !it.dead } < 4) { val s = Sense.dry(g.world, m, m.x + 1.5f, m.y, m.z + 1f); g.mobs.add(Mob(MobType.HOLLOW, s[0], s[1], s[2], max(0, m.level - 2)).also { it.aggro = true }) }; g.sound(Sfx.GHOST, m.x, m.z, 0.7f) }
            return }
        if (m.skillA <= 0f && d < 22f) { m.skillA = 8f * pace; m.tele = 1.7f * (0.6f + 0.4f * tell); warn(m, "Rise...", 0xFF9AF0B8); g.sound(Sfx.GHOST, m.x, m.z, 1.4f); g.tip("caller", "A Gravecaller can only raise the dead if nobody interrupts it. Hit it while it's chanting."); return }
        if (m.skillB <= 0f && d < 18f && sees(m)) { m.skillB = 2.6f * pace; bolt(m, toward(m), 13f, m.damage * 0.9f, 0xFF7AE0A0, "a Gravecaller's bolt"); g.sound(Sfx.FIRE, m.x, m.z, 0.8f) }
    }

    /** It only hurts if you look back. */
    private fun gaze(m: Mob, d: Float, dt: Float) {
        m.hoverPhase += dt; if (!m.aggro) return; keepOff(m, d, 5.5f, dt)
        val dx = m.x - p.x; val dy = m.y + 1.2f - p.y - 1.4f; val dz = m.z - p.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f); val c = g.camDir
        val meets = d < 15f && (c[0] * dx + c[1] * dy + c[2] * dz) / l > 0.8f && sees(m)
        m.memo = if (meets) m.memo + dt else max(0f, m.memo - dt * 1.4f); val full = 1.9f * tell; m.act = if (m.memo > 0.2f) 1 else 0
        if (m.memo > 0.2f) { m.vx = 0f; m.vz = 0f; g.tip("gazer", "Don't meet its eye! Turn away, or put something solid between you, and the stare breaks. It's half blind when it blinks: that's the time to hit it.")
            val k = r.nextFloat(); if (g.particles.size < 520) g.particles.add(Particle(m.x - dx * k, m.y + 1.2f - dy * k, m.z - dz * k, 0f, 0f, 0f, 0.18f, (if (m.memo > full * 0.6f) 0xFFFF5A7A else 0xFFE0B0FF).toInt(), 0.07f, 0f, true)) }
        if (m.memo >= full) { m.memo = 0f; m.skillA = 3f; m.stun = 1.6f; g.slowT = max(g.slowT, 2.4f); g.hurt(m.damage * 1.9f, "the Lidless Eye"); g.flash = max(g.flash, 0.5f); g.sound(Sfx.THUNDER, m.x, m.z, 1.6f); g.say("You met its eye. For a moment you're made of stone.") }
        else if (!meets && m.skillA <= 0f && d < 16f && sees(m)) { m.skillA = 3.2f * (0.5f + 0.5f * tell); bolt(m, toward(m), 12f, m.damage * 0.9f, 0xFFE0A0FF, "a Lidless Eye"); g.sound(Sfx.FIRE, m.x, m.z, 1.3f) }
    }

    /** It never wanted a fight: it wanted your silver, or somebody's. Catch it if you can. */
    private fun imp(m: Mob, d: Float, dt: Float) {
        if (m.memo <= 0f && m.memo2 == 0f) { m.memo2 = 1f; m.memo = 26f; m.wind = 1f }
        if (d < 13f || m.act == 1) { if (m.act == 0) { m.act = 1; g.say("A Magpie Imp, with a sack nearly as big as it is. It's seen you!"); g.tip("imp", "A Magpie Imp never fights. It runs, and after a while it's gone, sack and all. Every hit shakes something loose. Slow it, corner it, or shoot it."); g.sound(Sfx.GOBLIN, m.x, m.z, 1.6f) }; m.flee = 1f; m.wind = max(m.wind, 0.5f); m.spent = false; m.memo -= dt }
        if (m.hurt > 0.27f && m.skillA <= 0f) { m.skillA = 0.35f; val a = r.nextFloat() * 6.283f; g.dropAt(m.x + cos(a) * 0.4f, m.y + 0.6f, m.z + sin(a) * 0.4f, if (r.nextFloat() < 0.2f) I.GLIMMER else I.SILVER, 1 + r.nextInt(3)); g.sound(Sfx.PICKUP, m.x, m.z, 1.4f) }
        if (r.nextFloat() < dt * 5f) puff(m.x, m.y + 0.6f, m.z, 1, 0xFFFFE070, 0.8f, 0.06f, true)
        if (m.act == 1 && m.memo <= 0f) { m.dead = true; m.hp = 0; m.deathT = 0.7f; puff(m.x, m.y + 0.5f, m.z, 20, 0xFFC0A0FF, 3f, 0.11f, true); g.sound(Sfx.PORTAL, m.x, m.z, 1.8f); if (d < 40f) g.say("The imp blows you a kiss, and isn't there anymore.") }
    }

    /** What hunts on other worlds goes about it differently on every one of them. */
    private fun stranger(m: Mob, d: Float, dt: Float, pace: Float) {
        if (m.side != 0 || m.target != null) return
        if (dash(m, dt, 1.1f)) return
        if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; if (m.tele > 0f) return
            when (m.way) { POUNCE -> spring(m, toward(m), 11.5f, 0.42f, 5.5f); CHARGE -> spring(m, toward(m), 14f, 0.75f, 0f); SPINES -> { for (k in 0 until 8) bolt(m, m.yaw + k * 0.785f, 12f, m.damage * 0.55f, 0xFFF0D080, "${m.title} spines", m.y + 0.8f) }
                BLINK -> { blink(m, 1.8f, 0xFFB0A0FF); m.attackCd = 0.35f * tell; m.windT = 0f } }; return }
        if (!m.aggro || m.skillA > 0f || !m.onGround) return
        when (m.way) {
            POUNCE -> if (d in 2.4f..6.5f) { m.skillA = 3.4f * pace; m.tele = 0.45f * tell; warn(m) }
            SPIT -> if (d in 4f..16f && sees(m)) { m.skillA = 4f * pace; m.attackAnim = 1f; val h = g.hazards.burst(p.x + p.vx * 0.4f, p.y, p.z + p.vz * 0.4f, 1.7f, 0.95f, m.damage.toFloat(), "${m.title} spit", 0xFFA0F060, Hazard.VENOM); h.from = floatArrayOf(m.x, m.y + m.height, m.z); h.then = { q -> g.hazards.pool(q.x, q.y, q.z, 1.8f, 0f, 3.5f, m.damage * 0.3f, "${m.title} spit", 0xFF90E050, Hazard.VENOM) } }
            CHARGE -> if (d in 4f..12f) { m.skillA = 5f * pace; m.tele = 0.7f * tell; warn(m) }
            BLINK -> if (d in 4f..15f) { m.skillA = 5f * pace; m.tele = 0.5f * tell; warn(m); puff(m.x, m.y + 0.8f, m.z, 8, 0xFFB0A0FF, 2f, 0.1f, true) }
            SPINES -> if (d < 7f) { m.skillA = 5f * pace; m.tele = 0.6f * tell; warn(m) }
            else -> if (d < 20f) { m.skillA = 11f; g.score.say(m, 0.8f); warn(m, "It's calling the others", 0xFFFFB0A0); for (o in g.mobs) if (o.type == MobType.STALKER && !o.dead && o.distTo(m) < 40f) { o.aggro = true; o.skillB = 6f } }
        }
        if (m.skillB > 0f && m.way == HOWL) { m.vx *= 1f + dt; m.vz *= 1f + dt }
    }

    // ------------------------------------------------------------------ the ones with rules of their own
    fun move(m: Mob, dt: Float): Int {
        val d = m.distTo(p); if (!m.aggro && d < 26f) m.aggro = true
        return when (m.type) { MobType.DUNE_RIPPER -> ripper(m, d, dt); MobType.GALESHRIEK -> shriek(m, d, dt); else -> { m.vx = 0f; m.vz = 0f; 0 } }
    }
    /** Under the sand, and then not. */
    private fun ripper(m: Mob, d: Float, dt: Float): Int {
        val h = g.foes.ground(m.x, m.z)
        if (m.stun > 0f) { m.stun -= dt; m.y += (h - m.y) * min(1f, dt * 8f); return 0 }
        when (m.act) {
            0 -> { m.hid = true; m.y = h - 1.6f; if (!m.aggro || g.dead) return 0; val a = toward(m); val v = m.type.speed * (if (m.slowT > 0f) 0.5f else 1f); if (d > 0.5f) { m.x += cos(a) * v * dt; m.z += sin(a) * v * dt }; m.yaw = a
                if (r.nextFloat() < dt * 30f) puff(m.x, h + 0.1f, m.z, 1, 0xFFD8C08A, 2.5f, 0.16f)
                if (d < 2.4f && m.skillA <= 0f) { val q = g.hazards.burst(p.x, p.y, p.z, 1.9f, 0.85f, m.damage * 1.3f, m.title, 0xFFE8C070, Hazard.TOSS); q.chase = 2.6f; q.then = { z -> m.x = z.x; m.z = z.z; m.act = 1; m.hid = false; m.dashT = 3.4f * (0.6f + 0.4f * tell); m.y = g.foes.ground(m.x, m.z); g.sound(Sfx.MONSTER, m.x, m.z, 1.2f); m.attackCd = 0.8f }; m.act = 2; g.sound(Sfx.DIG, m.x, m.z, 0.6f); g.tip("ripper", "Something's under the sand. When the mark shows, that's where it's coming up. Get off it, then hit it hard before it goes down again. It can't be touched while it's under.") } }
            2 -> { m.y = h - 1.6f; m.hid = true; m.memo += dt; if (m.memo > 4f) { m.memo = 0f; m.act = 0 }; if (r.nextFloat() < dt * 24f) puff(m.x, h + 0.1f, m.z, 1, 0xFFD8C08A, 3f, 0.16f) }
            else -> { m.memo = 0f; m.dashT -= dt; m.y += (h - m.y) * min(1f, dt * 10f); m.onGround = true; var hit = 0; val a = toward(m); var q = a - m.yaw; while (q > PI) q -= (2 * PI).toFloat(); while (q < -PI) q += (2 * PI).toFloat(); m.yaw += q * min(1f, dt * 4f)
                if (m.windT > 0f) { m.windT -= dt; m.attackAnim = 1f - (m.windT / 0.5f).coerceIn(0f, 1f); if (m.windT <= 0f) { m.attackCd = 1.2f; m.attackAnim = 1f; if (d < m.halfW + 1.8f && abs(p.y - m.y) < 2.2f) hit = m.damage } } else if (d < m.halfW + 1.3f && m.attackCd <= 0f) m.windT = 0.5f * tell
                if (m.dashT <= 0f) { m.act = 0; m.skillA = 1.6f; m.windT = 0f; puff(m.x, h + 0.2f, m.z, 16, 0xFFD8C08A, 4f, 0.16f); g.sound(Sfx.DIG, m.x, m.z, 0.7f) }; return hit }
        }
        return 0
    }
    /** All wing and voice. */
    private fun shriek(m: Mob, d: Float, dt: Float): Int {
        m.walkPhase += dt * 11f; val h = g.foes.ground(m.x, m.z); m.memo -= dt
        if (m.stun > 0f) { m.stun -= dt; m.y += (h - m.y) * min(1f, dt * 4f); return 0 }
        fun fly(tx: Float, ty: Float, tz: Float, v: Float) { val dx = tx - m.x; val dy = ty - m.y; val dz = tz - m.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f); val k = min(1f, v * (if (m.slowT > 0f) 0.55f else 1f) * dt / l); m.x += dx * k; m.y = max(g.foes.ground(m.x, m.z) + 0.2f, m.y + dy * k); m.z += dz * k; if (abs(dx) + abs(dz) > 0.4f) m.yaw = atan2(dz, dx); m.onGround = false }
        when (m.act) {
            0 -> { m.orbit += dt * 0.95f; fly(p.x + cos(m.orbit + m.id) * 7f, max(g.foes.ground(p.x, p.z), p.y) + 5f + sin(m.hoverPhase * 2f) * 0.6f, p.z + sin(m.orbit + m.id) * 7f, 8f); if (!m.aggro) return 0
                if (m.skillB <= 0f && d < 13f) { m.skillB = 10f; g.sound(Sfx.GULL, m.x, m.z, 0.6f); warn(m, "SKREEE", 0xFFE0F0FF); g.shake = max(g.shake, 0.15f); g.slowT = max(g.slowT, 0.8f) }
                if (m.skillA <= 0f && (m.turn || r.nextFloat() < dt)) { m.act = 1; m.tele = 0.7f * tell; warn(m) } }
            1 -> { m.tele -= dt; m.yaw = toward(m); if (m.tele <= 0f) { m.act = 2; m.dashT = 1.1f; m.leap = p.x + (p.x - m.x) * 0.25f; m.memo2 = p.z + (p.z - m.z) * 0.25f; g.sound(Sfx.WINGS, m.x, m.z, 1.3f) } }
            2 -> { m.dashT -= dt; fly(m.leap, g.foes.ground(m.leap, m.memo2) + 0.7f, m.memo2, 17f); var hit = 0; if (m.attackCd <= 0f && d < 1.5f) { m.attackCd = 1.2f; hit = (m.damage * 1.15f).toInt(); m.attackAnim = 1f; m.act = 0; m.skillA = 3.6f * tell; if (g.dodgeT > 0f) { m.stun = 1.6f; warn(m, "Open!", 0xFFFFE070) } }
                else if (m.dashT <= 0f || g.dist2(m.x, m.z, m.leap, m.memo2) < 0.6f) { m.act = 3; m.dashT = 1.7f * tell }; return hit }
            else -> { m.dashT -= dt; m.y += (h - m.y) * min(1f, dt * 8f); m.onGround = true; if (m.dashT <= 0f) { m.act = 0; m.skillA = 3.2f * tell } }
        }
        return 0
    }

    // ------------------------------------------------------------------ what they leave
    fun fell(m: Mob) {
        if (m.type in risen) { fallen.addLast(Dead(m.x, m.y, m.z, m.level, clock, m.type == MobType.BONEGUARD)); while (fallen.size > 8) fallen.removeFirst() }
        if (m.type == MobType.BLOATCAP && m.act == 0) { val h = g.hazards.burst(m.x, m.y, m.z, 2.4f, 0.6f, m.damage * 0.9f, "the spores", 0xFFB0E050, Hazard.VENOM); h.wild = true }
        if (m.type == MobType.MIMIC) g.shut(m)
    }
    fun spoils(m: Mob) {
        fun some(id: Int, n: Int, chance: Float = 1f) { if (n > 0 && r.nextFloat() < chance) g.give(id, n) }
        when (m.type) {
            MobType.SKITTERLING -> { some(I.FIBER, 1, 0.5f); some(I.GLIMMER, 1, 0.12f); g.gainXp(1) }
            MobType.BLOATCAP -> { some(B.MUSHROOM, 2); some(I.GLIMMER, 1, 0.4f); g.gainXp(4) }
            MobType.DROWNED -> { some(I.KELP, 1 + r.nextInt(2), 0.5f); some(I.PEARL, 1, 0.12f); some(I.SILVER, 2 + r.nextInt(5), 0.6f); g.gainXp(6) }
            MobType.DUNE_RIPPER -> { some(I.HIDE, 2); some(I.TUSK, 1 + r.nextInt(2)); some(I.GOLD, 1, 0.15f); some(I.GLIMMER, 1 + r.nextInt(2), 0.6f); g.gainXp(10) }
            MobType.RIMEWRAITH -> { some(I.GLIMMER, 1 + r.nextInt(3)); some(I.AETHER, 1, 0.3f); g.gainXp(8) }
            MobType.GALESHRIEK -> { some(I.FEATHER, 3 + r.nextInt(4)); some(I.GLIMMER, 1, 0.4f); g.gainXp(6) }
            MobType.BRIARBACK -> { some(I.FIBER, 4); some(I.SEEDS, 2, 0.6f); some(I.HIDE, 2, 0.6f); g.gainXp(9) }
            MobType.TROLL -> { some(I.HIDE, 3); some(I.TUSK, 2); some(I.GOLD, 1 + r.nextInt(2), 0.4f); some(I.SILVER, 8 + r.nextInt(10)); g.gainXp(18) }
            MobType.GRAVECALLER -> { some(I.BONE, 2 + r.nextInt(3)); some(I.GLIMMER, 2, 0.7f); some(I.AETHER, 1, 0.3f); g.gainXp(9) }
            MobType.BRUTE -> { some(I.IRON, 2 + r.nextInt(3)); some(I.STEEL, 1, 0.3f); some(I.SILVER, 5 + r.nextInt(8)); g.bump("kill_cutter"); g.gainXp(11) }
            MobType.FIREBRAND -> { some(I.COAL, 2 + r.nextInt(3)); some(I.EMBER_GLAND, 1, 0.4f); some(I.SILVER, 3 + r.nextInt(5)); g.bump("kill_cutter"); g.gainXp(8) }
            MobType.MIMIC -> { some(I.GLIMMER, 3 + r.nextInt(3)); some(I.AETHER, 1 + r.nextInt(2), 0.6f); some(I.GOLD, 1 + r.nextInt(2), 0.5f); g.gainXp(14); g.say("The chest gives up. The real one was behind it all along.") }
            MobType.IMP -> { some(I.SILVER, 14 + r.nextInt(20) + g.level); some(I.GLIMMER, 3 + r.nextInt(4)); some(I.GOLD, 1 + r.nextInt(3), 0.6f); some(I.AETHER, 1 + r.nextInt(2), 0.5f); if (r.nextFloat() < 0.6f) { val (a, b) = Gear.loot(r, (g.level / 6).coerceIn(0, 3), 1, 1); g.dropAt(m.x, m.y + 0.5f, m.z, a, 1, b) }; g.bump("imps"); g.gainXp(15); g.sound(Sfx.VICTORY, pitch = 1.3f); g.say("Got it! The sack splits, and everything it ever stole rolls out.") }
            MobType.GAZER -> { some(I.GLIMMER, 2 + r.nextInt(3)); some(I.AETHER, 1, 0.5f); some(I.STARGLASS, 1, 0.1f); g.gainXp(11) }
            else -> {}
        }
    }

    // ------------------------------------------------------------------ where they turn up
    private fun put(t: MobType, x: Int, y: Int, z: Int, level: Int, f: (Mob) -> Unit = {}): Mob { val m = Mob(t, x + 0.5f, y.toFloat(), z + 0.5f, level, champion = r.nextFloat() < 0.04f * g.rule.champ && t != MobType.SKITTERLING && t != MobType.BLOATCAP && t !in own); f(m); g.mobs.add(m); return m }
    fun pack(t: MobType, n: Int, x: Int, y: Int, z: Int, level: Int) { repeat(n) { k -> val a = k * 6.283f / n; val fx = x + 0.5f + cos(a) * 1.4f; val fz = z + 0.5f + sin(a) * 1.4f; val m = Mob(t, fx, y + 0.3f, fz, level); if (!m.free(g.world, fx, y + 0.3f, fz)) { m.x = x + 0.5f; m.z = z + 0.5f }; g.mobs.add(m) } }
    /** Out on the land. True if something came. */
    fun wander(x: Int, y: Int, z: Int, bio: Int, level: Int, room: Int): Boolean {
        val k = g.rule; if (k.cap == 0 || g.day < 3 || room <= 0) return false; val night = g.isNight
        if (g.mobs.none { it.type == MobType.IMP } && r.nextFloat() < 0.0035f) { put(MobType.IMP, x, y, z, level).also { g.sound(Sfx.PICKUP, it.x, it.z, 1.6f) }; return true }
        if (r.nextFloat() > (if (night) 0.27f * g.nights.crowd * g.nights.crowd else 0.045f) * k.rate) return false
        fun has(t: MobType) = g.mobs.count { it.type == t && !it.dead }
        val q = r.nextFloat(); val near = g.dist2(x.toFloat(), z.toFloat(), 0f, 0f) < 170f * 170f && level < 3
        // each place has its own; and by night there are things that aren't particular
        when (bio) {
            Biome.DESERT -> if (q < 0.65f && has(MobType.DUNE_RIPPER) < (if (g.difficulty >= 2) 2 else 1)) { put(MobType.DUNE_RIPPER, x, y, z, level); return true }
            Biome.MARSH, Biome.SHORE -> if (q < 0.6f && has(MobType.DROWNED) < 3) { put(MobType.DROWNED, x, y, z, level) { it.hid = true }; return true }
            Biome.FUNGAL -> if (q < 0.6f && has(MobType.BLOATCAP) < 4) { repeat(min(room, 1 + r.nextInt(2))) { put(MobType.BLOATCAP, x, y, z, level) }; return true }
            Biome.TUNDRA -> if (night && q < 0.55f && has(MobType.RIMEWRAITH) < 2) { put(MobType.RIMEWRAITH, x, y, z, level); return true }
            Biome.PEAKS -> if (q < 0.55f && has(MobType.GALESHRIEK) < 2) { put(MobType.GALESHRIEK, x, y + 7, z, level); return true } else if (night && q < 0.75f && has(MobType.RIMEWRAITH) < 1) { put(MobType.RIMEWRAITH, x, y, z, level); return true }
            Biome.WEIRDWOOD -> if (night && q < 0.35f && level >= 2 && has(MobType.GAZER) < 1) { put(MobType.GAZER, x, y, z, level); return true } else if (q < 0.7f && has(MobType.BRIARBACK) < 2) { put(MobType.BRIARBACK, x, y, z, level) { it.hid = true }; return true }
            Biome.FOREST, Biome.BLOSSOM -> if (!near && q < 0.4f && has(MobType.BRIARBACK) < 1) { put(MobType.BRIARBACK, x, y, z, level) { it.hid = true }; return true }
            Biome.ASHLANDS -> if (q < 0.4f && has(MobType.FIREBRAND) < 2) { put(MobType.FIREBRAND, x, y, z, level); return true }
        }
        if (!night) { if (!near && q > 0.75f && has(MobType.BRUTE) < 1 && level >= 1) { hoods(x, y, z, level, room); return true }; return false }
        val w = r.nextFloat()
        when {
            w < 0.42f -> pack(MobType.SKITTERLING, min(room, 3 + r.nextInt(3)), x, y, z, level)
            w < 0.58f && level >= 1 && has(MobType.GRAVECALLER) == 0 -> { put(MobType.GRAVECALLER, x, y, z, level); if (room > 2) pack(MobType.HOLLOW, 2, x, y, z, level) }
            w < 0.74f && level >= 2 && has(MobType.TROLL) == 0 && g.time < 0.9f -> { put(MobType.TROLL, x, y, z, level); g.sound(Sfx.MONSTER, x.toFloat(), z.toFloat(), 0.45f) }
            w < 0.9f && !near -> hoods(x, y, z, level, room)
            else -> return false
        }
        return true
    }
    /** Red hoods who mean business: one to swing, one to throw, and some to fill in. */
    fun hoods(x: Int, y: Int, z: Int, level: Int, room: Int) { put(MobType.BRUTE, x, y, z, level); if (room > 1) put(MobType.FIREBRAND, x + 1, y, z, level); if (room > 2 && g.difficulty >= 2) put(MobType.CUTTER, x, y, z + 1, level) }
    /** Down in the dark. */
    fun below(x: Int, y: Int, z: Int, level: Int, room: Int): Boolean {
        if (g.day < 3 || room <= 0) return false; val q = r.nextFloat()
        if (q < 0.12f) pack(MobType.SKITTERLING, min(room, 3 + r.nextInt(2)), x, y, z, level) else if (q < 0.22f) put(MobType.BLOATCAP, x, y, z, level) else if (q < 0.28f && level >= 3 && g.mobs.none { it.type == MobType.GAZER && !it.dead }) put(MobType.GAZER, x, y, z, level) else return false; return true
    }
    /** For halls and deep places: something to go with the usual. */
    fun hall(depth: Int, band: Int): MobType? { val q = r.nextFloat(); if (q > 0.3f + min(0.2f, depth * 0.01f)) return null
        val t = when (band) { 0 -> if (q < 0.12f) MobType.GRAVECALLER else MobType.SKITTERLING; 1 -> if (q < 0.16f) MobType.FIREBRAND else MobType.BRUTE; 2 -> if (q < 0.14f) MobType.BRIARBACK else MobType.BLOATCAP; 3 -> if (q < 0.2f) MobType.RIMEWRAITH else MobType.SKITTERLING; else -> if (q < 0.18f) MobType.GAZER else MobType.GRAVECALLER }
        val most = when (t) { MobType.GRAVECALLER, MobType.GAZER, MobType.RIMEWRAITH -> 2; MobType.BRIARBACK, MobType.BRUTE, MobType.FIREBRAND -> 3; else -> 6 }; return if (g.mobs.count { it.type == t && !it.dead && it.distTo(p) < 30f } >= most) null else t }
}
