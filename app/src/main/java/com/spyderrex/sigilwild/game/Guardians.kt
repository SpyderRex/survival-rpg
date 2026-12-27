package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The ones with a name and a room of their own. Each fight is a question, and the answer is never just "hit it more": put out the candles,
 * jump the bell, step between the threads, don't let one of them mourn the other. Everything they do is drawn on the ground first.
 */
class Guardians(private val g: Game) {
    companion object {
        /** Who can be found at the bottom of a Catacomb, or every fifth floor of the Deep. */
        val halls = listOf(MobType.HOLLOW_KING, MobType.BONE_MATRIARCH, MobType.THORN_MOTHER, MobType.CHANDLER, MobType.TOLLER, MobType.LOOMKEEPER, MobType.SNIP)
        val all = halls.toSet() + setOf(MobType.SEVER, MobType.UNRAVELED)
        /** Every great thing there is to beat: each leaves its mark on you the first time. */
        val marks = MobType.entries.filter { it.boss && it != MobType.SEVER }
        private val keys = marks.map { "kill_${it.name}" }
    }
    private val r get() = g.rnd
    private val p get() = g.player
    private val nf get() = g.nightfolk
    /** How many different great things you've put down. Each one leaves you a little harder to kill. */
    var marked = 0; private set
    private var markT = 0f
    fun tick(dt: Float) { markT -= dt; if (markT <= 0f) { markT = 2f; marked = keys.count { g.stat(it) > 0 } } }

    fun title(depth: Int): MobType = if (depth % 25 == 0) MobType.UNRAVELED else halls[(depth / 5 - 1) % halls.size]
    /** Into the room, with whatever it brings. */
    fun raise(t: MobType, x: Float, y: Float, z: Float, level: Int): Mob {
        val m = Mob(t, x, y, z, level); m.homeX = x; m.homeZ = z; m.aggro = true; m.skillA = 2.6f; m.skillB = 5f
        if (t == MobType.UNRAVELED) { m.maxHp = (m.maxHp * 0.6f + g.maxHp * 4f * g.rule.hp).toInt(); m.hp = m.maxHp; m.epithet = "${g.hero.name.ifBlank { "You" }}, Unraveled" }
        else { m.maxHp = (m.maxHp * (0.9f + g.level * 0.035f)).toInt(); m.hp = m.maxHp }
        g.mobs.add(m)
        if (t == MobType.SNIP) { val o = Mob(MobType.SEVER, x + 2.4f, y, z, level); o.maxHp = (o.maxHp * (0.9f + g.level * 0.035f)).toInt(); o.hp = o.maxHp; o.homeX = x; o.homeZ = z; o.aggro = true; o.skillA = 4f; o.skillB = 6.5f; g.mobs.add(o) }
        when (t) { MobType.CHANDLER -> g.tip("boss_chandler", "While his candles burn, almost nothing you do will hurt the Chandler. Put them out first."); MobType.TOLLER -> g.tip("boss_toller", "When the Tolling Knight strikes the floor, a ring rolls outward. Jump over it, or roll through. His shield turns blows from the front: get round him.")
            MobType.LOOMKEEPER -> g.tip("boss_loom", "The Loomkeeper lays threads across the floor, and then she pulls them tight. Stand between the lines. After three pulls she's tangled in her own work: that's when to hit her."); MobType.SNIP -> g.tip("boss_twins", "Snip and Sever are two halves of one thing. Bring them down close together: if one is left standing too long, it cuts the other loose."); MobType.UNRAVELED -> g.tip("boss_self", "It knows everything you know. It doesn't know when to stop: every time it overreaches, it needs a breath."); else -> {} }
        return m
    }
    private fun partner(m: Mob) = if (m.type == MobType.SNIP) MobType.SEVER else MobType.SNIP
    /** True once there's nobody left to beat. */
    fun over(m: Mob): Boolean = (m.type != MobType.SNIP && m.type != MobType.SEVER) || g.mobs.none { it.type == partner(m) && !it.dead }
    fun barTitle(m: Mob) = if (m.type == MobType.SNIP || m.type == MobType.SEVER) "Snip and Sever" else m.title
    fun barFrac(m: Mob): Float { if (m.type != MobType.SNIP && m.type != MobType.SEVER) return m.hp.toFloat() / m.maxHp; val o = g.mobs.firstOrNull { it.type == partner(m) && !it.dead }; return (max(0, m.hp).toFloat() / m.maxHp + (o?.let { max(0, it.hp).toFloat() / it.maxHp } ?: 0f)) / 2f }

    // ------------------------------------------------------------------ the fights
    fun step(m: Mob, dt: Float) {
        val d = m.distTo(p); val hurt = m.hp.toFloat() / m.maxHp; val low = hurt < 0.5f; val k = (if (low) 1.4f else 1f) / (0.4f + 0.6f * g.rule.tell)
        m.skillA -= dt * k; m.skillB -= dt * k; m.memo2 -= dt * k
        if (m.stun > 0f) { m.stun -= dt; m.vx *= 0.5f; m.vz *= 0.5f; return }
        val hx = m.homeX - m.x; val hz = m.homeZ - m.z; if (m.homeX != 0f && hx * hx + hz * hz > 9f * 9f) { m.vx += hx * dt * 4f; m.vz += hz * dt * 4f }
        if (low && m.calls and 256 == 0) { m.calls = m.calls or 256; g.sound(Sfx.ROAR_BIG, m.x, m.z, 1.1f); g.shake = max(g.shake, 0.3f); g.say(turning(m)) }
        // rooted to the spot while something big is on its way
        if (m.tele > 0f) { m.tele -= dt; m.vx = 0f; m.vz = 0f; m.windT = 0f; if (m.tele > 0f) return }
        when (m.type) {
            MobType.HOLLOW_KING -> king(m, d, low); MobType.BONE_MATRIARCH -> matriarch(m, d, low); MobType.THORN_MOTHER -> thorn(m, d, low); MobType.CHANDLER -> chandler(m, d, hurt, dt); MobType.TOLLER -> toller(m, d, low)
            MobType.LOOMKEEPER -> loom(m, d, hurt, low, dt); MobType.SNIP -> snip(m, d, dt); MobType.SEVER -> sever(m, d, dt); MobType.UNRAVELED -> self(m, d, low, dt); MobType.TITAN -> titan(m, d, low); else -> {}
        }
    }
    private fun turning(m: Mob) = when (m.type) { MobType.HOLLOW_KING -> "The Hollow King remembers his name, and wishes he hadn't."; MobType.BONE_MATRIARCH -> "Every bone in the room turns to look at you."; MobType.THORN_MOTHER -> "The floor of the hall begins to flower."; MobType.CHANDLER -> "\"Too bright,\" whispers the Chandler. \"Too bright in here.\""; MobType.TOLLER -> "The Tolling Knight begins to count."
        MobType.LOOMKEEPER -> "The Loomkeeper picks up the other shuttle."; MobType.SNIP -> "Snip laughs. It sounds like scissors."; MobType.SEVER -> "Sever stops humming."; MobType.UNRAVELED -> "\"We could stop,\" it says, in your voice. \"We never do, though.\""; else -> "${m.title} has stopped playing." }
    private fun slam(m: Mob, rad: Float, wait: Float, k: Float = 1.3f, col: Long = 0xFFFFC070): Hazard { nf.warn(m); val h = g.hazards.burst(m.x, m.y, m.z, rad, wait, m.damage * k, m.title, col, Hazard.TOSS); m.tele = h.wait + 0.1f; m.attackAnim = 1f; return h }
    private fun call(m: Mob, t: MobType, n: Int, most: Int) { if (g.mobs.count { it.type == t && !it.dead } >= most) return; repeat(n) { val a = r.nextFloat() * 6.283f; val s = Sense.dry(g.world, m, m.x + cos(a) * 2.4f, m.y + 0.3f, m.z + sin(a) * 2.4f); g.mobs.add(Mob(t, s[0], s[1], s[2], m.level / 2).also { it.aggro = true }); nf.puff(s[0], s[1] + 0.6f, s[2], 10, 0xFFB090F0, 3f, 0.1f, true) } }
    private fun many() = if (g.difficulty >= 3) 3 else if (g.difficulty == 2) 2 else 1

    private fun king(m: Mob, d: Float, low: Boolean) {
        if (m.skillA <= 0f && d < 4.6f) { m.skillA = 4.2f; slam(m, 4.6f, 0.95f) }
        else if (low && m.memo2 <= 0f) { m.memo2 = 6.5f; g.say("Hands come up out of the floor."); for (i in 0 until 4) { val h = g.hazards.burst(p.x, p.y, p.z, 1.6f, 0.9f + i * 0.45f, m.damage * 0.9f, "the King's court", 0xFFB090F0, Hazard.ROOT); h.chase = 3.2f - i * 0.4f } }
        if (m.skillB <= 0f) { m.skillB = 11f; call(m, MobType.HOLLOW, many() + 1, 5); g.say("The Hollow King calls his court!") }
    }
    private fun matriarch(m: Mob, d: Float, low: Boolean) {
        if (m.skillA <= 0f) { m.skillA = 2.8f; val a = nf.toward(m); for (i in (if (low) -2..2 else -1..1)) nf.bolt(m, a + i * 0.15f, 15f, m.damage * 0.55f, 0xFFE8E0C8, "a bone shard"); g.sound(Sfx.BONES, m.x, m.z) }
        if (d < 3.4f && m.memo2 <= 0f) { m.memo2 = 4.5f; slam(m, 4.2f, 0.85f) }
        else if (low && m.memo2 <= 0f && d > 4f) { m.memo2 = 7f; val a = nf.toward(m); nf.warn(m); for (i in -1..1) g.hazards.line(m.x, m.y, m.z, a + i * 0.42f, 13f, 0.75f, 1.0f, m.damage * 1.1f, "the Matriarch's ribs", 0xFFE8E0C8); m.tele = 0.8f }
        if (m.skillB <= 0f) { m.skillB = 13f; call(m, MobType.BONEGUARD, many(), 4); g.say("Bones knit themselves together around the Matriarch!") }
    }
    private fun thorn(m: Mob, d: Float, low: Boolean) {
        if (m.skillA <= 0f && d < 16f) { m.skillA = 6.5f; for (i in 0 until (if (low) 4 else 3)) { val h = g.hazards.burst(p.x, p.y, p.z, 1.5f, 0.85f + i * 0.4f, m.damage * 0.8f, "thorns", 0xFF6AB04A, Hazard.ROOT); h.chase = 3f } }
        if (low && m.memo2 <= 0f) { m.memo2 = 9f; for (i in 0 until 5) { val a = i * 1.257f + r.nextFloat(); val q = 3f + r.nextFloat() * 5f; g.hazards.pool(m.homeX + cos(a) * q, m.y, m.homeZ + sin(a) * q, 1.7f, 1.2f, 7f, m.damage * 0.35f, "the briars", 0xFF7AC05A, Hazard.VENOM) } }
        else if (d < 3.4f && m.memo2 <= 0f) { m.memo2 = 4.5f; slam(m, 4.2f, 0.9f, 1.2f, 0xFF9AD060) }
        if (m.skillB <= 0f) { m.skillB = 10f; call(m, MobType.CRAWLER, many(), 4) }
    }

    private fun candles() = g.mobs.count { it.type == MobType.CANDLE && !it.dead }
    private fun chandler(m: Mob, d: Float, hurt: Float, dt: Float) {
        val stage = if (hurt > 0.7f) 1 else if (hurt > 0.35f) 2 else 3
        if (m.calls and 255 < stage) { m.calls = (m.calls and 256) or stage; m.tele = 1.2f; g.sound(Sfx.FIRE, m.x, m.z, 0.6f); g.say(if (stage == 1) "The Chandler lights three black candles." else "The Chandler lights them again. All of them.")
            for (i in 0 until 3) { val a = i * 2.094f + stage * 0.7f; var q = 5.2f; val c = Mob(MobType.CANDLE, m.homeX + cos(a) * q, m.y, m.homeZ + sin(a) * q, m.level); while (q > 1.5f && !c.free(g.world, c.x, c.y, c.z)) { q -= 0.6f; c.x = m.homeX + cos(a) * q; c.z = m.homeZ + sin(a) * q }; c.homeX = m.homeX; c.homeZ = m.homeZ; g.mobs.add(c); nf.puff(c.x, c.y + 1.4f, c.z, 14, 0xFFC080FF, 2f, 0.1f, true) }; return }
        if (candles() > 0 && r.nextFloat() < dt * 12f) for (c in g.mobs) if (c.type == MobType.CANDLE && !c.dead) { val k = r.nextFloat(); g.particles.add(Particle(c.x + (m.x - c.x) * k, c.y + 1.5f, c.z + (m.z - c.z) * k, 0f, 0.4f, 0f, 0.5f, 0xFFC090FF.toInt(), 0.06f, -0.3f, true)) }
        if (m.skillA <= 0f && d < 18f) { m.skillA = 2.7f; m.attackAnim = 1f; nf.pot(m, p.x + p.vx * 0.4f, p.z + p.vz * 0.4f, 1.9f, m.damage * 0.8f) }
        if (m.skillB <= 0f) { m.skillB = 9f; nf.warn(m); m.tele = 1f; g.hazards.ring(m.x, m.y, m.z, 13f, 1.05f, m.damage * 0.8f, "hot wax", 0xFFFF9A40, 6.2f) }
    }

    private fun toller(m: Mob, d: Float, low: Boolean) {
        if (m.skillB <= 0f) { m.skillB = if (low) 9f else 7.5f; nf.warn(m); m.attackAnim = 1f; val n = if (low) (if (g.difficulty >= 3) 4 else 3) else 1; for (i in 0 until n) g.hazards.ring(m.x, m.y, m.z, 15f, 1.0f + i * 1.05f, m.damage * 1.05f, "the toll", 0xFFFFD070, 7.2f); m.tele = 1.0f + (n - 1) * 0.9f; g.sound(Sfx.BELL, m.x, m.z, 0.6f); return }
        if (m.skillA <= 0f && d < 6f) { m.skillA = 3.6f; val a = nf.toward(m); m.yaw = a; nf.warn(m); val h = g.hazards.line(m.x, m.y, m.z, a, 7f, 1.25f, 1.0f, m.damage * 1.4f, m.title, 0xFFFF8A4A, Hazard.TOSS); m.tele = h.wait + 0.15f; m.attackAnim = 1f; h.then = { if (!m.dead) m.stun = 1.5f } }
    }

    private fun loom(m: Mob, d: Float, hurt: Float, low: Boolean, dt: Float) {
        if (d < 5f) { val k = 9f * dt / max(0.5f, d); m.vx -= (p.x - m.x) * k; m.vz -= (p.z - m.z) * k }
        if (hurt < 0.68f && m.calls and 1 == 0 || hurt < 0.34f && m.calls and 2 == 0) { m.calls = m.calls or (if (m.calls and 1 == 0) 1 else 2); repeat(2 + g.difficulty.coerceAtMost(2)) { val a = r.nextFloat() * 6.283f; val s = Sense.dry(g.world, m, m.x + cos(a) * 2f, m.y + 0.3f, m.z + sin(a) * 2f); g.mobs.add(Mob(MobType.SKITTERLING, s[0], s[1], s[2], m.level / 2).also { it.aggro = true }) }; g.say("Something small runs down the threads.") }
        if (m.skillB <= 0f) {
            m.act++; val tired = m.act % 3 == 0; m.skillB = if (tired) 7.5f else 4.6f; nf.warn(m); m.attackAnim = 1f; val a = if (low) r.nextFloat() * 3.14f else nf.toward(m) + 1.571f; weave(m, a, 0f); if (low) weave(m, a + 1.571f, 0.55f); m.tele = 1.1f
            if (tired) { m.stun = 0f; m.memo = 2.0f } ; g.sound(Sfx.CHIME, m.x, m.z, 1.5f) }
        if (m.memo > 0f) { m.memo -= dt; if (m.memo <= 0f) { m.stun = 3.2f; nf.warn(m, "Tangled!", 0xFFFFE070) } }
        else if (m.skillA <= 0f && d < 20f) { m.skillA = 2.3f; nf.bolt(m, nf.toward(m), 14f, m.damage * 0.8f, 0xFFFF90C8, "a silver needle"); g.sound(Sfx.BOW, m.x, m.z, 1.5f); if (d < 3.2f && r.nextFloat() < 0.5f) nf.blink(m, 7f, 0xFFFF90C8) }
    }
    /** Lines across the whole floor, with room to stand between them. */
    private fun weave(m: Mob, a: Float, later: Float) { val c = cos(a); val s = sin(a); val off = r.nextFloat() * 1.2f - 0.6f; for (i in -3..3) { val u = i * 2.7f + off; g.hazards.line(m.homeX - s * u - c * 9f, m.y, m.homeZ + c * u - s * 9f, a, 18f, 0.6f, 1.25f + later, m.damage * 1.05f, "a drawn thread", 0xFFFF90C8) } }

    private fun mourn(m: Mob, dt: Float): Boolean {
        val o = g.mobs.firstOrNull { it.type == partner(m) && !it.dead }; if (o != null) { m.memo = -1f; return false }
        if (m.memo < 0f) { m.memo = 14f * (0.6f + 0.4f * g.rule.tell); g.say("${if (m.type == MobType.SNIP) "Sever" else "Snip"} is down. ${m.title} has stopped moving like something that wants to live. Finish it, quickly!"); nf.warn(m, "Rage!", 0xFFFF6A5A) }
        m.memo -= dt; if (m.memo <= 0f) { val t = partner(m); val s = Sense.dry(g.world, m, m.homeX, m.y + 0.2f, m.homeZ); g.mobs.add(Mob(t, s[0], s[1], s[2], m.level).also { it.homeX = m.homeX; it.homeZ = m.homeZ; it.aggro = true; it.hp = max(1, it.maxHp * 35 / 100); it.memo = -1f; it.calls = 256 }); nf.puff(s[0], s[1] + 1f, s[2], 26, 0xFFFFB0B0, 4f, 0.12f, true); g.sound(Sfx.PORTAL, m.x, m.z, 0.7f); g.say("One cut, and the thread that held it down is gone. They're both up again."); m.memo = -1f }
        m.skillA -= dt * 0.5f; m.skillB -= dt * 0.5f; return true
    }
    private fun snip(m: Mob, d: Float, dt: Float) {
        mourn(m, dt)
        if (m.dashT > 0f) { m.dashT -= dt; m.vx = cos(m.dashA) * 17f; m.vz = sin(m.dashA) * 17f; m.move(g.world, dt); if (m.attackCd <= 0f && d < 1.7f) { m.attackCd = 1f; g.hurt(m.damage * 1.15f, m.title, true) }; return }
        if (m.act == 1) { m.act = 0; m.dashT = 0.5f; g.sound(Sfx.SWING, m.x, m.z, 1.4f); return }
        if (m.skillA <= 0f && d in 3f..12f) { m.skillA = 3.8f; val a = nf.toward(m); m.dashA = a; m.yaw = a; nf.warn(m); val h = g.hazards.line(m.x, m.y, m.z, a, 8.5f, 0.75f, 0.62f, 0f, m.title, 0xFFFF7A8A); h.done = true; m.tele = h.wait; m.act = 1 }
        else if (m.skillB <= 0f && d < 14f) { m.skillB = 7f; for (i in -1..1) nf.bolt(m, nf.toward(m) + i * 0.3f, 18f, m.damage * 0.6f, 0xFFE8E8F0, "a thrown blade") }
    }
    private fun sever(m: Mob, d: Float, dt: Float) {
        mourn(m, dt)
        if (m.skillA <= 0f && d < 5.5f) { m.skillA = 4.6f; val a = nf.toward(m); m.yaw = a; nf.warn(m); val h = g.hazards.line(m.x, m.y, m.z, a, 5.8f, 1.3f, 0.95f, m.damage * 1.35f, m.title, 0xFFFF6A4A, Hazard.TOSS); m.tele = h.wait + 0.2f; m.attackAnim = 1f }
        else if (m.skillB <= 0f) { m.skillB = 9f; slam(m, 3.6f, 0.9f, 1.1f, 0xFFFF7A6A); g.hazards.ring(m.x, m.y, m.z, 11f, 1.1f, m.damage * 0.9f, m.title, 0xFFFF9A8A, 7f) }
    }

    /** It has your face, and it has been watching how you do it. */
    private fun self(m: Mob, d: Float, low: Boolean, dt: Float) {
        if (r.nextFloat() < dt * 8f) nf.puff(m.x, m.y + 1f, m.z, 1, 0xFF6A4AA0, 1.2f, 0.1f, true)
        if (m.skillB <= 0f) { m.act++; m.skillB = if (m.act % 4 == 0) 8f else 3.6f; m.attackAnim = 1f; if (m.act % 4 == 0) { nf.warn(m, "Out of breath", 0xFFFFE070); m.stun = 3f; return }
            when (r.nextInt(5)) {
                0 -> { nf.warn(m, "Cinder!"); for (i in 0 until 4) { val h = g.hazards.burst(p.x + r.nextFloat() * 5 - 2.5f, p.y, p.z + r.nextFloat() * 5 - 2.5f, 1.9f, 0.9f + i * 0.2f, m.damage * 1.1f, "your own fire", 0xFFFF8030, Hazard.BURN); h.from = floatArrayOf(m.x, m.y + 1.6f, m.z) } }
                1 -> { nf.warn(m, "Rime!"); val a = nf.toward(m); for (i in -1..1) g.hazards.line(m.x, m.y, m.z, a + i * 0.35f, 13f, 0.7f, 0.95f, m.damage * 1.1f, "your own frost", 0xFF9AD8FF, Hazard.CHILL) }
                2 -> { nf.warn(m, "Thunder!"); for (i in 0 until 5) { val h = g.hazards.burst(p.x, p.y, p.z, 1.3f, 0.7f + i * 0.35f, m.damage * 0.8f, "your own storm", 0xFFFFF070); h.chase = 4f; h.sky = true } }
                3 -> { nf.warn(m, "Unravel!"); g.hazards.ring(m.x, m.y, m.z, 14f, 0.9f, m.damage.toFloat(), "your own thread", 0xFFFF90C8, 7f); if (low) g.hazards.ring(m.x, m.y, m.z, 14f, 1.8f, m.damage.toFloat(), "your own thread", 0xFFFF90C8, 7f) }
                else -> { nf.warn(m, "Mend!", 0xFF9AF0A0); if (low) { m.hp = min(m.maxHp, m.hp + m.maxHp / 16); nf.puff(m.x, m.y + 1f, m.z, 16, 0xFF9AF0A0, 2f, 0.1f, true) } else g.hazards.burst(p.x, p.y, p.z, 2.4f, 1f, m.damage * 1.2f, "your own weight", 0xFFC8A8FF, Hazard.DRAIN).chase = 2f } } }
        else if (m.skillA <= 0f && d > 3f && d < 16f) { m.skillA = 5f; nf.blink(m, 1.7f, 0xFF8A6AD0); m.attackCd = 0.45f * g.rule.tell; m.windT = 0f }
    }

    /** The lords of other worlds, by whatever their world is made of. */
    private fun titan(m: Mob, d: Float, low: Boolean) {
        val way = abs((g.worlds.planet?.seed ?: 0) / 7) % 4; val col = when (way) { 0 -> 0xFFFF9A50; 1 -> 0xFF9AF070; 2 -> 0xFFA8C8FF; else -> 0xFFE0A0FF }
        if (m.skillA <= 0f && d < 5f) { m.skillA = 4.4f; slam(m, 4.8f, 1.0f, 1.3f, col) }
        else if (m.skillB <= 0f && d < 22f) { m.skillB = if (low) 5.5f else 7.5f; nf.warn(m); m.attackAnim = 1f
            when (way) { 0 -> { val n = if (low) 3 else 2; for (i in 0 until n) g.hazards.ring(m.x, m.y, m.z, 16f, 0.95f + i * 1.0f, m.damage * 1.05f, m.title, col, 7.5f); m.tele = 1f }
                1 -> for (i in 0 until (if (low) 6 else 4)) { val h = g.hazards.burst(p.x + r.nextFloat() * 7 - 3.5f, p.y, p.z + r.nextFloat() * 7 - 3.5f, 1.8f, 0.9f + i * 0.18f, m.damage * 0.9f, "${m.title} spit", col, Hazard.VENOM); h.from = floatArrayOf(m.x, m.y + m.height, m.z); if (i % 2 == 0) h.then = { q -> g.hazards.pool(q.x, q.y, q.z, 1.8f, 0f, 4f, m.damage * 0.25f, "${m.title} spit", col, Hazard.VENOM) } }
                2 -> { val a = nf.toward(m); for (i in (if (low) -2..2 else -1..1)) g.hazards.line(m.x, m.y, m.z, a + i * 0.33f, 16f, 0.85f, 1.05f, m.damage * 1.1f, m.title, col, Hazard.CHILL); m.tele = 0.9f }
                else -> { for (i in 0 until (if (low) 5 else 3)) { val h = g.hazards.burst(p.x, p.y, p.z, 1.7f, 0.85f + i * 0.42f, m.damage * 0.95f, m.title, col, Hazard.DRAIN); h.chase = 3.2f }; if (low) nf.blink(m, 5f, col) } } }
        if (low && m.calls and 1 == 0) { m.calls = m.calls or 1; for (k in 0 until 2 + g.difficulty.coerceAtMost(2)) { val a = r.nextFloat() * 6.283f; val x = m.x + cos(a) * 4f; val z = m.z + sin(a) * 4f; val ge = g.worlds.fauna.getOrNull(2) ?: break; g.mobs.add(Mob(MobType.STALKER, x, g.foes.ground(x, z), z, m.level).also { it.epithet = ge.name; it.genome = ge; it.way = g.worlds.wayOf(ge); it.aggro = true; it.side = m.side }) } }
    }

    /** How a blow lands on them. */
    fun soften(m: Mob, heavy: Boolean): Float = when (m.type) {
        MobType.CHANDLER -> if (candles() > 0) { if (r.nextFloat() < 0.4f) g.pop(m.x, m.y + m.height + 0.6f, m.z, "The candles!", 0xFFC090FF.toInt()); 0.1f } else 1.15f
        MobType.TOLLER -> { var a = atan2(p.z - m.z, p.x - m.x) - m.yaw; while (a > PI) a -= (2 * PI).toFloat(); while (a < -PI) a += (2 * PI).toFloat(); if (m.stun <= 0f && abs(a) < 0.9f) { if (r.nextFloat() < 0.5f) g.pop(m.x, m.y + m.height + 0.5f, m.z, "Clang!", 0xFFC8D0D8.toInt()); if (heavy) 0.7f else 0.4f } else 1.2f }
        else -> 1f }

    /** What's left when it's over. */
    fun spoils(m: Mob) {
        if (!over(m)) { g.gainXp(25); return }
        g.bump("boss"); g.gainXp(60 + m.level * 5); g.hazards.clear()
        val best = m.type == MobType.UNRAVELED
        repeat(if (best) 3 else 2) { k -> val (gid, gm) = Gear.loot(r, 3, if (best) 2 else 1, if (best && k == 0) 4 else 3); g.dropAt(m.x + k - 0.5f, m.y + 0.5f, m.z, gid, 1, gm) }
        g.dropAt(m.x, m.y + 0.5f, m.z + 0.6f, I.AETHER, (if (best) 8 else 4) + r.nextInt(3)); g.dropAt(m.x, m.y + 0.5f, m.z - 0.6f, I.ECHO, if (best) 3 else 1); g.sound(Sfx.VICTORY)
        val first = g.stat("kill_${m.type.name}") == 0
        if (first || r.nextFloat() < 0.4f) g.arcana.find(Where.CATACOMB, "It was in the guardian's keeping, and the guardian isn't keeping anything now.", if (best) 5 else 4) else g.arcana.rune("It was set in the floor, under where the guardian stood.")
        for (o in g.mobs) if (!o.dead && o.type.hostile && o !== m && o.distTo(m) < 16f && !o.type.boss) { o.dead = true; o.deathT = 0f }
        if (first) g.reading = "${barTitle(m).uppercase()}\n\n${epitaph(m.type)}\n\nEvery great thing you put down leaves its mark on you. You're a little harder to kill than you were."
    }
    private fun epitaph(t: MobType) = when (t) {
        MobType.CHANDLER -> "The last candle goes out by itself, politely, a moment after he does. In the dark there's a smell of honey, and it's not a bad smell, and it's a long time before you think to light a torch."
        MobType.TOLLER -> "He kneels, slowly, the way you'd set down something heavy. You wait for the next stroke. After a while you understand there isn't going to be one."
        MobType.SNIP, MobType.SEVER -> "They fall toward each other, and where they meet there's only one pair of shears, quite small, the kind you'd use for ribbon."
        MobType.LOOMKEEPER -> "The threads go slack all at once and settle on the floor like snow. On the loom there's a picture, nearly finished. It's this room. It's you, with your back to it, leaving."
        MobType.UNRAVELED -> "It looks more like you the closer it gets to the end, and then exactly like you, and then it isn't anybody. You check your hands. You check them again on the stairs."
        else -> "It comes apart into threads of light, and the threads don't fade." }
}
