package com.spyderrex.sigilwild.game

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A fleet hanging in the dark somewhere: whose it is, what's in it, and where. */
class Armada(val key: String, val kind: Int, val title: String, val near: Long, val darts: Int, val guns: Int, val great: Int, val col: Long, val lvl: Int, val about: String) {
    companion object { const val BLOCKADE = 0; const val FLAGSHIP = 1; const val LANDING = 2; const val QUARREL = 3; const val REMNANT = 4; const val RAID = 5; const val NATION = 6 }
}
/** A battle out there, while it lasts: how many are still to come. */
class Fray(val a: Armada, val orb: Orb) { var darts = a.darts; var guns = a.guns; var boss: Foe? = null; var t = 0f; var gone = 0f; var beat = 1.5f; var made = 0; var called = false }

/** Everything that shoots at everything else between the worlds: black ships, your own wing, and the very large things they fight around. */
class Dogfight(private val g: Game, private val s: Space) {
    @Volatile var fray: Fray? = null
    val wing = java.util.concurrent.CopyOnWriteArrayList<Foe>()
    /** Seconds until another torpedo is ready. */
    @Volatile var torpT = 0f
    private var foeT = 60f; private var fireCd = 0f; private var ringT = 4f
    private val r get() = g.rnd
    private fun d2(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float) = (ax - bx) * (ax - bx) + (ay - by) * (ay - by) + (az - bz) * (az - bz)
    fun clear() { fray?.let { f -> val b = f.boss; f.orb.worn = intArrayOf(f.darts + s.foes.count { it.kind == 0 }, f.guns + s.foes.count { it.kind == 1 }, b?.hp ?: 0) + (b?.nodes ?: IntArray(0)) }; fray = null; s.foes.clear(); wing.clear(); s.shots.clear() }
    fun fresh() { clear(); foeT = 45f + r.nextFloat() * 50f; torpT = 0f }

    // ------------------------------------------------------------------ a fleet, and what it does when you come near
    /** Close enough to a fleet to be noticed by it? */
    private fun meet() {
        if (fray != null || g.dialog != null) return
        for (b in s.bodies) { val a = b.fleet ?: continue; if (b.used || d2(b.x, b.y, b.z, s.x, s.y, s.z) > 330f * 330f) continue
            for (e in s.foes) s.foes.remove(e); val f = Fray(a, b); b.worn?.let { w -> f.darts = w[0]; f.guns = w[1] }; fray = f; s.auto = false; s.target = null
            g.sound(Sfx.ALARM, pitch = 0.9f); g.say("${a.title}! ${a.about}")
            repeat(g.stars.wing()) { k -> wing.add(Foe(s.x - cos(s.yaw) * (14f + k * 5f) - sin(s.yaw) * (if (k % 2 == 0) 9f + k * 3 else -9f - k * 3), s.y + 2f, s.z - sin(s.yaw) * (14f + k * 5f) + cos(s.yaw) * (if (k % 2 == 0) 9f + k * 3 else -9f - k * 3), false, k, 0, g.stars.wingColor(k)).also { it.hp = 70 + g.level * 3; it.max = it.hp; it.vx = cos(s.yaw) * 30f; it.vz = sin(s.yaw) * 30f }) }
            if (wing.isNotEmpty()) g.say("${wing.size} fighters of yours fall in beside you.")
            if (a.great > 0) { val e = Foe(b.x, b.y, b.z, true, 0, 1 + a.great, a.col, IntArray(if (a.great == 2) 6 else 4) { 150 + a.lvl * 35 }); e.hp = (if (a.great == 2) 3600 else 1500) + a.lvl * 150; e.max = e.hp; b.worn?.let { w -> e.hp = max(e.max / 4, min(e.max, w[2] + e.max / 5)); for (k in e.nodes.indices) e.nodes[k] = min(e.nodes[k], w.getOrElse(3 + k) { 0 }) }; f.boss = e; s.foes.add(e); g.tip("capital", "That's no ordinary ship. The blue lamps along it hold up its shield: put them all out first, and then nothing's protecting the ship itself. Your torpedoes hit very hard; use them whenever they're ready.") }
            else g.tip("fray", "A battle in space! Hold Fire, and your ship turns toward the nearest enemy by itself. Tap Torpedo for something heavier. Your fighters pick their own targets. If you fly well away, they'll let you go.")
            return }
    }
    private fun battle(f: Fray, dt: Float) {
        f.t += dt; f.beat -= dt; val out = s.foes.count { it.kind < 2 }; val cap = if (f.boss != null) 6 else 7
        if (f.beat <= 0f && out < cap && (f.darts > 0 || f.guns > 0)) { f.beat = 0.9f; val gun = f.guns > 0 && (f.darts == 0 || f.made % 4 == 3); if (gun) f.guns-- else f.darts--; val b = f.boss?.takeIf { it.hp > 0 }; val a = r.nextFloat() * 6.283f
            val ox = b?.x ?: (s.x + cos(a) * 150f); val oy = b?.y ?: (s.y + r.nextFloat() * 40f - 20f); val oz = b?.z ?: (s.z + sin(a) * 150f)
            s.foes.add(Foe(ox, oy, oz, gun, f.made++ % 7, if (gun) 1 else 0, f.a.col).also { it.hp += f.a.lvl * (if (gun) 22 else 9); it.max = it.hp }) }
        // is it over?
        if (f.darts <= 0 && f.guns <= 0 && s.foes.isEmpty()) { f.orb.used = true; fray = null; for (w in wing) w.t = 999f; g.sound(Sfx.VICTORY); g.stars.beaten(f.a); return }
        val far = d2(f.orb.x, f.orb.y, f.orb.z, s.x, s.y, s.z) > 640f * 640f; f.gone = if (far) f.gone + dt else 0f
        if (f.gone > 3f) { clear(); s.auto = false; g.say("You leave them behind. What's left of them will still be there.") }
    }
    /** What's left of it, for the top of the screen. */
    fun line(): String? { val f = fray; val n = s.foes.count { it.kind < 2 } + (f?.let { it.darts + it.guns } ?: 0); if (f == null) return if (n > 0) "The Shear: $n black ship${if (n > 1) "s" else ""}" else null
        return f.a.title + (if (n > 0) "  ·  $n to beat" else "") + (if (wing.isNotEmpty()) "  ·  ${wing.size} with you" else "") }
    /** The big one: how much is left of it, and how many of its shield lamps still burn. */
    fun big(): Triple<Float, Int, Int>? = fray?.boss?.takeIf { it.hp > 0 }?.let { e -> Triple(e.hp.toFloat() / e.max, e.nodes.count { it > 0 }, e.nodes.size) }

    fun step(dt: Float) {
        meet(); fray?.let { battle(it, dt) }
        val sys = s.sys; val danger = (sys.planets.firstOrNull { !it.isHome }?.danger ?: 1); val foes = s.foes
        if (fray == null && (g.difficulty > 0 && foes.isEmpty() && !sys.isHome || g.difficulty > 1 && foes.isEmpty())) { foeT -= dt * (if (sys.isHome) 0.35f else 1f); if (foeT <= 0f && !s.docking) { foeT = 110f + r.nextFloat() * 120f; val n = 1 + r.nextInt(min(3, 1 + danger / 2)); val a = r.nextFloat() * 6.283f
            repeat(n) { foes.add(Foe(s.x + cos(a) * 150f + it * 12f, s.y + r.nextFloat() * 40f - 20f, s.z + sin(a) * 150f + it * 9f, it == 0 && danger >= 3, it).also { e -> e.hp += danger * (if (e.big) 14 else 6); e.max = e.hp }) }; s.auto = false; s.stir(); g.sound(Sfx.ALARM); g.say(if (n > 1) "Shears! $n black ships fold out of the dark." else "A Shear! A black ship folds out of the dark."); g.tip("shears", "The Shear's ships cut whatever ties worlds together. Hold Fire: the ship turns toward the nearest one, and your lances lean the same way. Or hold Boost and outrun them.") } }
        torpT = max(0f, torpT - dt); fireCd -= dt; val f = s.fwd(); if (g.input.attack && fireCd <= 0f) lances(f)
        for (e in foes) if (e.kind >= 2) capital(e, dt) else dart(e, f, dt)
        for (w in wing) mate(w, f, dt)
        shots(dt, danger)
    }
    private fun power() = 6 + g.level / 4 + s.v.fit[Fit.GUNS.ordinal] * 4
    /** What you're pointing at, or near enough: a place, and what's there. */
    private fun aimed(f: FloatArray, reach: Float, wide: Float): Pair<FloatArray, Any?> {
        var best = wide; val out = floatArrayOf(f[0], f[1], f[2]); var aim: Any? = null
        fun consider(ox: Float, oy: Float, oz: Float, o: Any, bias: Float, far: Float) { val l = sqrt(d2(ox, oy, oz, s.x, s.y, s.z)); if (l > far || l < 1f) return; val c = ((ox - s.x) * f[0] + (oy - s.y) * f[1] + (oz - s.z) * f[2]) / l + bias; if (c > best) { best = c; aim = o; out[0] = (ox - s.x) / l; out[1] = (oy - s.y) / l; out[2] = (oz - s.z) / l } }
        for (e in s.foes) if (e.kind < 2) consider(e.x + e.vx * 0.3f, e.y + e.vy * 0.3f, e.z + e.vz * 0.3f, e, 0.06f, reach) else { val up = e.nodes.any { it > 0 }; if (up) for (k in e.nodes.indices) { if (e.nodes[k] <= 0) continue; val q = Space.nodeAt(e, k); consider(q[0], q[1], q[2], Lamp(e, k), 0.05f, reach * 1.7f) } else consider(e.x, e.y, e.z, e, 0.04f, reach * 1.7f) }
        for (k in s.rocks) consider(k.x, k.y, k.z, k, 0f, reach)
        return out to aim
    }
    private fun lances(f: FloatArray) {
        fireCd = 0.24f; val gl = s.v.fit[Fit.GUNS.ordinal]; val (d, aim) = aimed(f, 170f, 0.86f)
        for (o in if (gl >= 2) listOf(-1.4f, -0.7f, 0.7f, 1.4f) else listOf(-0.9f, 0.9f)) s.shots.add(Shot(s.x - sin(s.yaw) * o + f[0] * 2f, s.y + f[1] * 2f - 0.2f, s.z + cos(s.yaw) * o + f[2] * 2f, d[0] * 190f, d[1] * 190f, d[2] * 190f, power(), true).also { it.aim = if (gl >= 3) aim else null })
        g.sound(Sfx.LASER)
    }
    fun torpedo() {
        if (torpT > 0f) return; val f = s.fwd(); val (d, a0) = aimed(f, 260f, 0.55f); val aim = a0 ?: s.nearFoe(); torpT = 5f
        s.shots.add(Shot(s.x + f[0] * 3f, s.y + f[1] * 3f - 0.6f, s.z + f[2] * 3f, d[0] * 60f, d[1] * 60f, d[2] * 60f, power() * 12, true).also { it.boom = 15f; it.aim = aim; it.life = 5f }); g.sound(Sfx.THRUST, pitch = 1.1f); g.sound(Sfx.LASER_BIG, pitch = 0.8f)
    }

    // ------------------------------------------------------------------ how they fly
    private fun dart(e: Foe, pf: FloatArray, dt: Float) {
        e.t += dt; e.cd -= dt; e.hurt -= dt; val ex = s.x - e.x; val ey = s.y - e.y; val ez = s.z - e.z; val l = sqrt(ex * ex + ey * ey + ez * ez).coerceAtLeast(1f)
        if (l > 420f && fray == null) { s.foes.remove(e); if (s.foes.isEmpty()) g.say("You leave the black ships behind."); return }
        // some of them would sooner chase your friends
        if (e.aim?.let { it.hp <= 0 || it !in wing } == true) e.aim = null
        if (wing.isNotEmpty() && e.aim == null && r.nextFloat() < dt * 0.25f && e.seed % 2 == 1) e.aim = wing.random(r) else if (e.aim != null && r.nextFloat() < dt * 0.08f) e.aim = null
        val a = e.aim; val bx = a?.x ?: s.x; val by = a?.y ?: s.y; val bz = a?.z ?: s.z; val f = if (a == null) pf else { val q = sqrt(a.vx * a.vx + a.vy * a.vy + a.vz * a.vz).coerceAtLeast(1f); floatArrayOf(a.vx / q, a.vy / q, a.vz / q) }; val sy = if (a == null) s.yaw else atan2(f[2], f[0])
        // they dance ahead of you, where you can see them, and now and then dive past
        val w = e.seed * 2.1f; val dive = (e.t + w) % 9f > 7.2f; val sway = sin(e.t * 0.75f + w) * 24f; val lift = cos(e.t * 1.1f + w) * 9f; val ahead = if (dive) -30f else 52f + e.seed * 7f
        var hx = bx + f[0] * ahead - sin(sy) * sway - e.x; var hy = by + f[1] * ahead + lift - e.y; var hz = bz + f[2] * ahead + cos(sy) * sway - e.z; val hl = sqrt(hx * hx + hy * hy + hz * hz).coerceAtLeast(0.5f)
        val sp = min(if (dive) 80f else 66f, hl * 1.4f + 8f) + s.speed * 0.7f; hx = hx / hl * sp; hy = hy / hl * sp; hz = hz / hl * sp
        go(e, hx, hy, hz, 1.5f, dt); val tx = bx - e.x; val ty = by - e.y; val tz = bz - e.z; val tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1f); e.yaw = atan2(tz, tx)
        val danger = max(s.sys.planets.firstOrNull { !it.isHome }?.danger ?: 1, fray?.a?.lvl ?: 0)
        if (e.cd <= 0f && tl < 130f) { e.cd = (if (e.big) 1.3f else 2.2f) + r.nextFloat(); spit(e.x, e.y, e.z, tx / tl, ty / tl, tz / tl, 62f, 2.5f, (4 + danger).coerceAtMost(14)) }
    }
    private fun go(e: Foe, hx: Float, hy: Float, hz: Float, k: Float, dt: Float) { e.vx += (hx - e.vx) * min(1f, dt * k); e.vy += (hy - e.vy) * min(1f, dt * k); e.vz += (hz - e.vz) * min(1f, dt * k); e.x += e.vx * dt; e.y += e.vy * dt; e.z += e.vz * dt }
    private fun spit(x: Float, y: Float, z: Float, dx: Float, dy: Float, dz: Float, v: Float, wild: Float, dmg: Int) = s.shots.add(Shot(x, y, z, dx * v + (r.nextFloat() - 0.5f) * 2 * wild, dy * v + (r.nextFloat() - 0.5f) * wild, dz * v + (r.nextFloat() - 0.5f) * 2 * wild, dmg, false).also { it.life = 3.6f })
    /** One of yours. */
    private fun mate(w: Foe, f: FloatArray, dt: Float) {
        w.t += dt; w.cd -= dt; w.hurt -= dt
        if (fray == null && s.foes.isEmpty() || w.t > 990f) { // home, with a waggle of the wings
            if (w.t < 990f) w.t = 999f; val v = 90f + (w.t - 999f) * 40f; go(w, f[0] * v - sin(s.yaw) * (if (w.seed % 2 == 0) 40f else -40f), 12f, f[2] * v + cos(s.yaw) * (if (w.seed % 2 == 0) 40f else -40f), 1.2f, dt); if (w.t > 1004f) wing.remove(w); return }
        if (w.aim?.let { it.hp <= 0 || it !in s.foes } != false) w.aim = s.foes.filter { it.kind < 2 }.minByOrNull { d2(it.x, it.y, it.z, w.x, w.y, w.z) + (if (it.seed % max(1, wing.size) == w.seed) 0f else 1600f) } ?: s.foes.firstOrNull()
        val e = w.aim ?: return; val spot = if (e.kind >= 2) (e.nodes.indices.firstOrNull { e.nodes[(it + w.seed) % e.nodes.size] > 0 }?.let { Space.nodeAt(e, (it + w.seed) % e.nodes.size) } ?: floatArrayOf(e.x, e.y, e.z)) else floatArrayOf(e.x, e.y, e.z)
        val dx = spot[0] - w.x; val dy = spot[1] - w.y; val dz = spot[2] - w.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f)
        // in, past, round, and in again
        val pass = (w.t + w.seed * 1.7f) % 7f; val keep = if (e.kind >= 2) 46f else 20f; val sp = 62f + s.speed * 0.4f
        if (pass > 5f || l < keep) { val a = w.t * 0.9f + w.seed; go(w, cos(a) * sp, sin(a * 0.7f) * 24f, sin(a) * sp, 1.8f, dt) } else go(w, dx / l * sp, dy / l * sp + sin(w.t * 1.3f + w.seed) * 8f, dz / l * sp, 1.6f, dt)
        if (w.cd <= 0f && l < 140f && pass <= 5.4f) { w.cd = 0.55f + r.nextFloat() * 0.3f; val v = 170f; s.shots.add(Shot(w.x, w.y, w.z, dx / l * v + e.vx * 0.4f, dy / l * v, dz / l * v + e.vz * 0.4f, 6 + g.level / 4, true).also { it.friend = true; it.life = 1.4f }) }
    }
    private fun capital(e: Foe, dt: Float) {
        e.t += dt; e.cd -= dt; e.hurt -= dt; val o = fray?.orb; val cx = o?.x ?: e.x; val cy = o?.y ?: e.y; val cz = o?.z ?: e.z; val a = e.t * 0.05f; val rad = 46f
        val nx = cx + cos(a) * rad; val nz = cz + sin(a) * rad; e.vx = (nx - e.x) / dt.coerceAtLeast(0.001f) * 0f; e.x += (nx - e.x) * min(1f, dt * 0.8f); e.y += (cy + sin(e.t * 0.2f) * 6f - e.y) * min(1f, dt); e.z += (nz - e.z) * min(1f, dt * 0.8f); e.yaw = a + 1.5708f
        // you can't fly through it
        val k = Space.size(e); for (q in -2..3) { val px = e.x + cos(e.yaw) * q * 10f * k; val pz = e.z + sin(e.yaw) * q * 10f * k; val dx = s.x - px; val dy = s.y - e.y; val dz = s.z - pz; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f); val m = 13f * k; if (l < m) s.shove(dx / l * (m - l), dy / l * (m - l), dz / l * (m - l)) }
        val f = fray ?: return; val hot = if (e.hp < e.max / 2) 1.5f else 1f; val lvl = f.a.lvl
        if (e.cd <= 0f) { e.cd = 1.5f / hot; val t = if (wing.isNotEmpty() && r.nextFloat() < 0.4f) wing.random(r) else null; val side = if (r.nextBoolean()) 1f else -1f; val sx = e.x - sin(e.yaw) * 10f * side * k; val sz = e.z + cos(e.yaw) * 10f * side * k; val dx = (t?.x ?: s.x) - sx; val dy = (t?.y ?: s.y) - e.y; val dz = (t?.z ?: s.z) - sz; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f); if (l < 280f) repeat(3) { spit(sx, e.y, sz, dx / l, dy / l, dz / l, 78f, 7f, 6 + lvl) } }
        // every so often, everything at once
        if (e.kind == 3) { ringT -= dt; if (ringT <= 0f) { ringT = 8f / hot; val dx = s.x - e.x; val dy = s.y - e.y; val dz = s.z - e.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f); g.sound(Sfx.LASER_BIG, pitch = 0.6f); for (q in 0 until 14) { val b = q * 0.4488f; val wx = -dz / l; val wz = dx / l; spit(e.x, e.y, e.z, dx / l + wx * cos(b) * 0.22f, dy / l + sin(b) * 0.22f, dz / l + wz * cos(b) * 0.22f, 58f, 0f, 8 + lvl) } } }
    }

    // ------------------------------------------------------------------ what they shoot
    private class Lamp(val e: Foe, val k: Int)
    private fun where(a: Any?): FloatArray? = when (a) { is Foe -> if (a.hp > 0) floatArrayOf(a.x, a.y, a.z) else null; is Rock -> floatArrayOf(a.x, a.y, a.z); is Lamp -> if (a.e.hp > 0 && a.e.nodes[a.k] > 0) Space.nodeAt(a.e, a.k) else null; else -> null }
    private fun hit(q: Shot, ox: Float, oy: Float, oz: Float, w: Float) = d2(q.x, q.y, q.z, ox, oy, oz) < w * w
    private fun shots(dt: Float, danger: Int) {
        for (q in s.shots) {
            q.life -= dt; if (q.life <= 0f) { if (q.boom > 0f) blast(q); s.shots.remove(q); continue }
            q.aim?.let { a -> val p = where(a); if (p == null) { if (q.boom > 0f) q.aim = s.nearFoe(); return@let }; val top = if (q.boom > 0f) 130f else 190f; val l = sqrt(d2(p[0], p[1], p[2], q.x, q.y, q.z)).coerceAtLeast(1f); val k = min(1f, dt * (if (q.boom > 0f) 3.4f else 6f)); q.vx += ((p[0] - q.x) / l * top - q.vx) * k; q.vy += ((p[1] - q.y) / l * top - q.vy) * k; q.vz += ((p[2] - q.z) / l * top - q.vz) * k }
            var gone = false
            for (i in 0 until 3) { if (gone) break; q.x += q.vx * dt / 3; q.y += q.vy * dt / 3; q.z += q.vz * dt / 3
                if (q.mine) { for (e in s.foes) { if (e.kind < 2) { if (hit(q, e.x, e.y, e.z, if (e.big) 5f else 3.4f)) { gone = true; if (q.boom <= 0f) hurt(e, q.dmg, q); break } } else if (big(e, q)) { gone = true; break } }
                    if (!gone && !q.friend) for (k in s.rocks) if (hit(q, k.x, k.y, k.z, k.r + 0.6f)) { gone = true; if (q.boom <= 0f) { k.hp -= q.dmg; s.sparks(q, 0xFFB0A898.toInt(), 4); if (k.hp <= 0) s.crack(k) }; break } }
                else { if (hit(q, s.x, s.y, s.z, 2f)) { gone = true; s.harm(q.dmg.toFloat() * Difficulty.dmg[g.difficulty]); s.sparks(q, 0xFFE05AFF.toInt(), 8) } else for (w in wing) if (hit(q, w.x, w.y, w.z, 2.4f)) { gone = true; w.hp -= q.dmg; w.hurt = 0.15f; s.sparks(q, 0xFF9AE8FF.toInt(), 5); if (w.hp <= 0) { wing.remove(w); s.burst(w.x, w.y, w.z, 0xFF9AE8FF.toInt(), 20, 16f); g.say("One of your fighters is out of it. A lifeboat blinks: they're all right.") }; break } } }
            if (gone) { if (q.boom > 0f) blast(q); s.shots.remove(q) }
        }
    }
    private fun hurt(e: Foe, dmg: Int, q: Shot?) { e.hp -= dmg; e.hurt = 0.15f; if (q != null) s.sparks(q, 0xFFFFC070.toInt(), 5); if (e.hp <= 0) s.down(e) }
    /** Did it land on the big one, and on what? */
    private fun big(e: Foe, q: Shot): Boolean {
        if (d2(q.x, q.y, q.z, e.x, e.y, e.z) > 90f * 90f) return false; val k = Space.size(e); val up = e.nodes.any { it > 0 }
        for (i in e.nodes.indices) if (e.nodes[i] > 0) { val p = Space.nodeAt(e, i); if (hit(q, p[0], p[1], p[2], 3.4f * k)) { if (q.boom <= 0f) lamp(e, i, q.dmg); s.sparks(q, 0xFF9AF0FF.toInt(), 6); return true } }
        for (i in -2..4) { val px = e.x + cos(e.yaw) * i * 9f * k; val pz = e.z + sin(e.yaw) * i * 9f * k; if (!hit(q, px, e.y, pz, 6f * k)) continue
            if (up) { s.sparks(q, 0xFF6A8AFF.toInt(), 3) } else if (q.boom <= 0f) { hurt(e, q.dmg, q) }; return true }
        return false
    }
    private fun lamp(e: Foe, i: Int, dmg: Int) { e.nodes[i] -= dmg; e.hurt = 0.1f; if (e.nodes[i] <= 0) { e.nodes[i] = 0; val p = Space.nodeAt(e, i); s.burst(p[0], p[1], p[2], 0xFF9AF0FF.toInt(), 26, 20f); g.sound(Sfx.EXPLODE, pitch = 1.1f); val left = e.nodes.count { it > 0 }; g.say(if (left > 0) "A shield lamp goes out. $left to go." else "Its shield is down! Hit the ship itself!") } }
    /** A torpedo, going off among whatever's there. */
    private fun blast(q: Shot) {
        s.burst(q.x, q.y, q.z, 0xFFFFB050.toInt(), 40, 26f); g.sound(Sfx.EXPLODE); g.sound(Sfx.BOOM)
        for (e in s.foes) { if (e.kind < 2) { val l = sqrt(d2(e.x, e.y, e.z, q.x, q.y, q.z)); if (l < q.boom) hurt(e, (q.dmg * (1f - l / q.boom * 0.5f)).toInt(), null); continue }
            var done = false; for (i in e.nodes.indices) if (e.nodes[i] > 0) { val p = Space.nodeAt(e, i); if (hit(q, p[0], p[1], p[2], q.boom * 0.8f)) { lamp(e, i, q.dmg); done = true } }
            if (!done && e.nodes.none { it > 0 } && d2(q.x, q.y, q.z, e.x, e.y, e.z) < 60f * 60f) hurt(e, q.dmg, null) }
        for (k in s.rocks) if (hit(q, k.x, k.y, k.z, k.r + q.boom * 0.6f)) { k.hp = 0; s.crack(k) }
    }
}
