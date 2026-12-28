package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Growable float list for per-frame instance data. */
class FloatList(cap: Int = 4096) {
    var a = FloatArray(cap); var n = 0
    fun clear() { n = 0 }
    fun add(v: Float) { if (n == a.size) a = a.copyOf(a.size * 2); a[n++] = v }
}

/**
 * Builds box instances for every body in view: 16 floats each
 * (center xyz + yaw, half size xyz + swing, rgb + light, emissive, roll, scale, 0).
 * Local space: +x is forward, +y up, +z to the body's right.
 */
object Models {
    private var bx = 0f; private var by = 0f; private var bz = 0f; private var byaw = 0f; internal var pit = 0f
    internal var light = 1f; private var hurtT = 0f; private var roll = 0f; private var scale = 1f
    internal lateinit var out: FloatList
    private var armyOf: Army? = null; private var loveOf: Love? = null
    /** How whoever's being drawn is sitting: 0 they aren't, 1 astride, 2 on a bench with their legs out in front. */
    private var sat = 0
    /** One bent leg, on whichever side `z` is. */
    private fun knee(z: Float, w: Float, col: Long, boot: Long) {
        val q = if (z < 0f) -1f else 1f
        if (sat == 1) { limb(0f, 0.78f, z + q * 0.05f, 0.42f, w, w * 0.95f, 1.15f, col); limb(0.38f, 0.63f, z + q * 0.08f, 0.38f, w * 0.85f, w * 0.85f, -0.12f, col); box(0.37f, 0.24f, z + q * 0.08f, 0.13f, 0.055f, 0.1f, 0f, boot) }
        else { limb(0f, 0.78f, z, 0.42f, w, w * 0.95f, 1.42f, col); limb(0.4f, 0.74f, z, 0.38f, w * 0.85f, w * 0.85f, 0.9f, col); box(0.74f, 0.52f, z, 0.06f, 0.12f, 0.1f, 0.25f, boot) }
    }
    /** While set, everything drawn is a ghost of light in this color (the Aspects). */
    private var ghost = -1L

    private val mixed = FloatArray(3); private val ghostly = FloatArray(3)
    private fun rgb(c: Long, m: Float = 1f): FloatArray {
        val r = ((c shr 16) and 255) / 255f; val g = ((c shr 8) and 255) / 255f; val b = (c and 255) / 255f
        val o = if (m < 0f) ghostly else mixed; val q = abs(m)
        if (hurtT > 0f) { o[0] = min(1f, r * q + 0.5f); o[1] = g * q * 0.5f; o[2] = b * q * 0.5f } else if (hurtT < -8f) { o[0] = min(1f, r * q + 0.09f); o[1] = g * q * 0.88f; o[2] = b * q * 0.88f } else { o[0] = r * q; o[1] = g * q; o[2] = b * q }
        return o
    }

    /** A box whose top hangs from a pivot (lx,ly,lz) in body space, swung by `swing` about the side axis. */
    internal fun limb(px: Float, py: Float, pz: Float, len: Float, hx: Float, hz: Float, swing: Float, col: Long, emis: Float = 0f) {
        val ox = len / 2 * sin(swing); val oy = -len / 2 * cos(swing)
        box(px + ox, py + oy, pz, hx, len / 2, hz, swing, col, emis)
    }

    internal fun box(lx: Float, ly: Float, lz: Float, hx: Float, hy: Float, hz: Float, swing: Float, col: Long, emis: Float = 0f) {
        // roll (death tip-over) turns the whole body about its forward axis
        var yy = ly * scale; var zz = lz * scale; var xx = lx * scale
        if (pit != 0f) { val cp = cos(pit); val sp = sin(pit); val nx = xx * cp - yy * sp; yy = xx * sp + yy * cp; xx = nx }
        if (roll != 0f) { val cr = cos(roll); val sr = sin(roll); val ny = yy * cr - zz * sr; val nz = yy * sr + zz * cr; yy = ny; zz = nz }
        val c = cos(byaw); val s = sin(byaw)
        val wx = bx + xx * c - zz * s; val wz = bz + xx * s + zz * c
        val k = rgb(col); if (ghost >= 0L) { val gc = rgb(ghost, -1f); for (q in 0..2) k[q] = k[q] * 0.25f + gc[q] * 0.75f }
        out.add(wx); out.add(by + yy); out.add(wz); out.add(byaw)
        out.add(hx); out.add(hy); out.add(hz); out.add(swing + pit)
        out.add(k[0]); out.add(k[1]); out.add(k[2]); out.add(light)
        out.add(if (ghost >= 0L) max(0.5f, emis * 0.8f) else emis); out.add(roll); out.add(scale); out.add(0f)
    }

    fun build(g: Game, o: FloatList, camX: Float, camZ: Float, maxDist: Float) {
        out = o
        o.clear(); armyOf = g.army; loveOf = g.love
        // below ground there's the train, the tunnel, and nothing else
        if (g.rail.tunnel) { Fleet.draw(g, camX, camZ, maxDist); return }
        val p = g.player
        if (!g.fpView && !g.dead && !g.voyage.lifting && !g.voyage.landing && !g.rail.riding && !(g.sea.diving && g.sea.sub.skin == 0)) {
            val how = g.riders.way; sat = when (how) { Riders.Way.SKIM, Riders.Way.MOUNT, Riders.Way.WHALE -> 1; Riders.Way.BOAT -> 2; else -> if (g.townlife.sitting) 2 else 0 }
            val lift = (if (g.mount != null) 0.92f else 0f) + (if (sat != 0) (if (g.townlife.sitting) -0.56f else g.riders.low) else 0f)
            // a dodge is a low, quick tumble
            val low = if (g.dodgeT > 0f) 0.72f else if (g.sneaking) 0.88f else 1f
            val rl = if (g.dodgeT > 0f) (0.3f - g.dodgeT) / 0.3f * 6.283f else 0f
            val pv = if (rl != 0f) 0.62f else 0f      // turn about the waist, not the feet
            begin(p.x + pv * sin(rl) * sin(p.yaw), p.y + lift + pv * (1f - cos(rl)), p.z - pv * sin(rl) * cos(p.yaw), p.yaw, lightAt(g, p.x, p.y + 1f, p.z), 0f, if (how == Riders.Way.SKIM) g.skim.bank else rl, low)
            player(g); sat = 0
            if (g.burst.shield > 0f) { val t = System.nanoTime() / 1e9f; val wl = light; light = 1f; for (k in 0 until 6) { val a = t * 1.6f + k * 1.047f; box(cos(a) * 0.75f, 0.9f + sin(t * 2f + k) * 0.35f, sin(a) * 0.75f, 0.05f, 0.16f, 0.05f, a, 0xCFEFFFL, 0.8f) }; light = wl }
            // from high up, a bright marker shows where you are
            if (g.camZoom > 0.5f) {
                val k = (g.camZoom - 0.5f) * 3.6f; val wl = light; light = 1f
                box(0f, 2.4f + k, 0f, 0.18f * k, 0.18f * k, 0.18f * k, 0.785f, 0xFFE8A0L, 1f)
                box(0f, 2.4f + k, 0f, 0.42f * k, 0.03f, 0.42f * k, 0f, 0xFFFFFFL, 1f)
                light = wl
            }
        }
        drops(g, camX, camZ)
        // what you left behind, tied up in a bundle, with a thread of light standing over it
        if (g.sea.layer == 0) g.falls.near(camX, camZ, maxDist) { b -> val t = System.nanoTime() / 1e9f; begin(b.x, b.y, b.z, b.day * 0.7f, max(0.45f, lightAt(g, b.x, b.y + 0.6f, b.z)), 0f, 0f, 1f)
            box(0f, 0.22f, 0f, 0.34f, 0.22f, 0.27f, 0f, 0x8A6A44L); box(0.02f, 0.47f, 0f, 0.2f, 0.07f, 0.16f, 0f, 0x7A5C3AL); box(0f, 0.3f, 0f, 0.36f, 0.035f, 0.29f, 0f, 0xD8B060L); box(-0.3f, 0.5f, 0.2f, 0.03f, 0.5f, 0.03f, 0.25f, 0xB8C0C8L); box(-0.33f, 0.86f, 0.2f, 0.12f, 0.03f, 0.04f, 0.25f, 0x6A4A2AL)
            val wl = light; light = 1f; val s = 0.6f + 0.15f * sin(t * 2f); box(0f, 1.0f + sin(t * 1.7f) * 0.06f, 0f, 0.07f, 0.07f, 0.07f, t, 0xFFF0B0L, 1f); if (!g.plain) box(0f, 14f, 0f, 0.03f * s, 13f, 0.03f * s, 0f, 0xFFE0A0L, 1f); light = wl }
        // whatever's in the air: arrows, bolts, and now and then a boulder
        for (q in g.projectiles) { val dx = q.x - camX; val dz = q.z - camZ; if (dx * dx + dz * dz > maxDist * maxDist) continue
            val hv = sqrt(q.vx * q.vx + q.vz * q.vz); val tilt = kotlin.math.atan2(q.vy, hv); val yaw = kotlin.math.atan2(q.vz, q.vx)
            if (q.big) { val t = q.life * 5f; begin(q.x, q.y, q.z, yaw + t * 0.3f, lightAt(g, q.x, q.y, q.z), 0f, 0f, 1f); box(0f, 0f, 0f, 0.55f, 0.5f, 0.52f, t, 0x7E7A70L); box(0.1f, 0.12f, 0.05f, 0.42f, 0.5f, 0.46f, t + 0.7f, 0x6E6A62L) }
            else if (q.arrow) { begin(q.x, q.y, q.z, yaw, max(0.5f, lightAt(g, q.x, q.y, q.z)), 0f, 0f, 1f); box(0f, 0f, 0f, 0.34f, 0.018f, 0.018f, tilt, 0x9A7448L); val c = cos(tilt); val s = sin(tilt); box(c * 0.36f, s * 0.36f, 0f, 0.06f, 0.035f, 0.035f, tilt, 0xD0D4DCL); box(-c * 0.28f, -s * 0.28f, 0f, 0.08f, 0.055f, 0.012f, tilt, 0xE8E0D0L); box(-c * 0.28f, -s * 0.28f, 0f, 0.08f, 0.012f, 0.055f, tilt, 0xE8E0D0L) }
            else { begin(q.x, q.y, q.z, yaw, 1f, 0f, 0f, 1f); val w = q.color and 0xFFFFFF; box(0f, 0f, 0f, 0.26f, 0.07f, 0.07f, tilt, w, 1f); box(0f, 0f, 0f, 0.16f, 0.1f, 0.1f, tilt, 0xFFFFFFL, 1f) } }
        // the rope you're on
        g.climb.let { c -> if (c.on && c.roped) { val h = c.rope[1] - (p.y - 1.4f); if (h > 0.5f) { begin(c.rope[0], p.y - 1.4f + h / 2f, c.rope[2], p.yaw, max(0.35f, lightAt(g, p.x, p.y + 1f, p.z)), 0f, 0f, 1f); box(0.24f, 0f, 0f, 0.035f, h / 2f, 0.035f, 0f, 0xC8A870L); box(0.24f, h / 2f, 0f, 0.09f, 0.09f, 0.3f, 0f, 0x8A8E98L); for (k in 0 until min(14, (h / 1.2f).toInt())) box(0.24f, h / 2f - 0.8f - k * 1.2f, 0f, 0.06f, 0.05f, 0.06f, 0f, 0x9A7A48L) } } }
        // pillars of light over the place you're heading for, and over your Hearth
        fun beam(x: Float, z: Float, col: Long, w: Float) {
            if (g.plain) return
            // the map's idea of where that is, and where it really is from down here
            val rx = x + p.x - g.mapX; val rz = z + p.z - g.mapZ; val dx = rx - camX; val dz = rz - camZ
            val d2 = dx * dx + dz * dz
            if (d2 > 150f * 150f || d2 < 9f) return
            begin(rx, p.y - 12f, rz, 0f, 1f, 0f, 0f, 1f)
            box(0f, 30f, 0f, w, 30f, w, 0f, col, 1f)
        }
        if (g.hasPin) beam(g.pinX, g.pinZ, 0x5AE0F0L, 0.12f)
        // where the walls have been cut across, so you're looking at the tops of them and not down inside
        g.indoors.let { r -> if (r.k > 0.8f) { val c = r.caps; val fl = r.floorY; var i = 0; while (i < min(c.size, 1500)) { val x = c[i] + 0.5f; val z = c[i + 1] + 0.5f; val y = r.cutAt(x, z); val lv = kotlin.math.floor(y - fl - 0.001f).toInt(); val id = if (lv in 0..2) c[i + 2 + lv] else if (lv > 2) c[i + 4] else 0; i += 5
            if (id == 0 || !B.opaque[id and 255]) continue; val col = g.blockColors[id and 255]; val d = ((((col shr 16) and 255) * 0.42f).toInt() shl 16) or ((((col shr 8) and 255) * 0.40f).toInt() shl 8) or ((col and 255) * 0.42f).toInt()
            // solid right down to where the lowest of them is, so the ends of the higher ones don't look hollow
            var lo = lv.coerceAtMost(2); while (lo > 0 && c[i - 5 + 1 + lo] != 0 && B.opaque[c[i - 5 + 1 + lo] and 255]) lo--
            val h = max(0.012f, (y - max(r.cut - r.drop, fl + lo.toFloat())) / 2f); begin(x, y + 0.004f - h, z, 0f, 0.95f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.494f, h, 0.494f, 0f, d.toLong(), 0.35f) } } }
        // the thread of light: beads that run along the floor toward what comes next
        val d0 = g.delve
        if (d0.threadOn) {
            val path = d0.path; val n = path.size / 3
            if (n > 1) {
                val t = (System.nanoTime() / 1e9f * 2.6f) % 1.5f
                var s = t
                while (s < min(n - 1f, 30f)) {
                    val i = s.toInt(); val f = s - i
                    val x = path[i * 3] + (path[i * 3 + 3] - path[i * 3]) * f; val z = path[i * 3 + 2] + (path[i * 3 + 5] - path[i * 3 + 2]) * f
                    begin(x, path[1] + 0.22f + sin(s * 1.3f) * 0.06f, z, 0f, 1f, 0f, 0f, 1f)
                    val k = 1f - s / 42f
                    box(0f, 0f, 0f, 0.055f * k, 0.055f * k, 0.055f * k, 0.785f, 0xFFF0B8L, 1f)
                    s += 1.5f
                }
            }
        }
        // and above it, along the street to wherever you're being taken
        if (d0.threadOn && !g.plain) { val path = g.way.path; val n = path.size / 3
            if (n > 1) { var s = (System.nanoTime() / 1e9f * 2.4f) % 1.7f + 0.6f; val sky = if (g.isNight) 1f else 1.25f
                while (s < min(n - 1f, 34f)) { val i = s.toInt(); val f = s - i; val k = (1f - s / 46f) * sky
                    val x = path[i * 3] + (path[i * 3 + 3] - path[i * 3]) * f; val z = path[i * 3 + 2] + (path[i * 3 + 5] - path[i * 3 + 2]) * f; val y = path[i * 3 + 1] + (path[i * 3 + 4] - path[i * 3 + 1]) * f
                    begin(x, y + 0.2f + sin(s * 1.3f) * 0.05f, z, 0f, 1f, 0f, 0f, 1f); box(0f, 0f, 0f, 0.07f * k, 0.07f * k, 0.07f * k, 0.785f, 0x7AE8FFL, 1f); s += 1.7f } } }
        if (d0.threadOn) {
            d0.goal?.let { gl ->
                val t = System.nanoTime() / 1e9f
                begin(gl[0] + 0.5f, gl[1] + 1.55f + sin(t * 3f) * 0.12f, gl[2] + 0.5f, t * 1.5f, 1f, 0f, 0f, 1f)
                val nearCam = (gl[0] + 0.5f - g.camPos[0]).let { it * it } + (gl[1] + 1.5f - g.camPos[1]).let { it * it } + (gl[2] + 0.5f - g.camPos[2]).let { it * it } < 6f
                if (d0.hintBlock == null && !nearCam) box(0f, 0f, 0f, 0.12f, 0.12f, 0.12f, 0.785f, 0xFFE070L, 1f)
            }
        }
        // the picture wall: gold light over the stones of the picture, an outline to trace, red over a wrong touch
        g.picture.wall?.let { s ->
            val pic = g.picture; val t = System.nanoTime() / 1e9f
            for (i in 0 until 16) {
                val o = pic.over(s, i); if (o == 0) continue
                begin(s.panelX0 + i % 4 + 0.5f, com.spyderrex.sigilwild.engine.Sanctum.FY + 3 - i / 4 + 0.5f, s.panelZ + 1.13f, 0f, 1f, 0f, 0f, 1f)
                val k = if (o == Picture.GOLD) min(1f, pic.showT * 2f) else 1f
                if (o == Picture.FAINT) { val w = 0.4f; val c = 0xE8C46AL; box(0f, w, 0f, w, 0.025f, 0.02f, 0f, c, 0.9f); box(0f, -w, 0f, w, 0.025f, 0.02f, 0f, c, 0.9f); box(w, 0f, 0f, 0.025f, w, 0.02f, 0f, c, 0.9f); box(-w, 0f, 0f, 0.025f, w, 0.02f, 0f, c, 0.9f) }
                else { val w = (0.4f + sin(t * 4f + i) * 0.015f) * k; box(0f, 0f, 0f, w, w, 0.025f, 0f, if (o == Picture.RED) 0xFF5A4AL else 0xFFC840L, 1f); box(0f, 0f, 0.02f, w * 0.55f, w * 0.55f, 0.025f, 0f, if (o == Picture.RED) 0xFFB0A0L else 0xFFF2B0L, 1f) }
            }
        }
        d0.hintBlock?.let { hb ->
            // a ring of light in front of the block, on whichever side is open
            val t = System.nanoTime() / 1e9f; val pul = 0.42f + sin(t * 5f) * 0.05f
            for ((nx, nz) in listOf(0 to 1, 0 to -1, 1 to 0, -1 to 0)) {
                val o0 = g.world.get(hb[0] + nx, hb[1], hb[2] + nz); if (o0 != B.AIR) continue
                begin(hb[0] + 0.5f + nx * 0.56f, hb[1] + 0.5f, hb[2] + 0.5f + nz * 0.56f, 0f, 1f, 0f, 0f, 1f)
                val ax = if (nx == 0) 1f else 0f; val az = 1f - ax
                box(0f, pul, 0f, 0.03f + ax * pul, 0.035f, 0.03f + az * pul, 0f, 0xFFE070L, 1f); box(0f, -pul, 0f, 0.03f + ax * pul, 0.035f, 0.03f + az * pul, 0f, 0xFFE070L, 1f)
                box(ax * pul, 0f, az * pul, 0.035f, pul, 0.035f, 0f, 0xFFE070L, 1f); box(-ax * pul, 0f, -az * pul, 0.035f, pul, 0.035f, 0f, 0xFFE070L, 1f)
                break
            }
        }
        // an Aspect, answering your call
        g.burst.show?.let { a ->
            val b = g.burst; val k = min(1f, b.showT * 3f) * (if (b.showT > 2f) max(0.05f, (2.4f - b.showT) * 2.5f) else 1f)
            ghost = a.color and 0xFFFFFFL
            begin(b.sx, b.sy, b.sz, b.syaw, 1f, 0f, 0f, (if (a == Aspect.STAG) 2.3f else 2.7f) * k)
            val fake = aspectMob; fake.walkPhase = b.showT * 6f; fake.vx = if (a == Aspect.STAG) 6f else 0f; fake.vz = 0f
            fake.attackAnim = (1f - kotlin.math.abs(b.showT - 0.9f) * 1.6f).coerceIn(0f, 1f)
            when (a) {
                Aspect.KING -> { hollow(fake); for (c in 0 until 5) { val an = c * 1.256f; box(cos(an) * 0.16f, 1.98f, sin(an) * 0.16f, 0.035f, 0.1f, 0.035f, 0f, 0xFFFFFFL, 1f) } }
                Aspect.MATRIARCH -> skeleton(fake, true)
                Aspect.THORN -> { mossback(fake); for (c in 0 until 8) { val an = c * 0.785f; box(cos(an) * 0.5f, 1.0f + (c % 2) * 0.2f, sin(an) * 0.5f, 0.03f, 0.3f, 0.03f, an, 0xFFFFFFL, 1f) } }
                else -> elk(fake)
            }
            ghost = -1L
        }
        // what you tapped: a soft marker over it until you get there
        if (g.actKind != Game.Act.NONE) {
            val am = g.actMob
            val mx = am?.x ?: (g.actX + 0.5f); val mz = am?.z ?: (g.actZ + 0.5f)
            val my = am?.let { it.y + it.height + 0.45f } ?: (g.actY + 1.35f)
            val t = System.nanoTime() / 1e9f
            begin(mx, my + sin(t * 4f) * 0.08f, mz, t * 2f, 1f, 0f, 0f, 1f)
            val col = if (g.actKind == Game.Act.STRIKE && am != null && am.type.hostile) 0xFF6A5AL else 0x5AE0F0L
            box(0f, 0f, 0f, 0.13f, 0.13f, 0.13f, 0.785f, col, 1f)
        }
        g.towns.main()?.takeIf { !g.skyline.under() }?.let { h -> if (g.dist2(h.cx, h.cz, g.player.x, g.player.z) > 13f * 13f && !(g.hasPin && kotlin.math.abs(g.pinX - h.cx) < 1f && kotlin.math.abs(g.pinZ - h.cz) < 1f)) beam(h.cx, h.cz, 0xFF9A40L, 0.07f) }
        for (b in g.boats) {
            val dx = b.x - camX; val dz = b.z - camZ
            if (dx * dx + dz * dz > maxDist * maxDist) continue
            begin(b.x, b.y - 0.18f + sin(b.bob * 2f) * 0.03f, b.z, b.yaw, lightAt(g, b.x, b.y + 0.5f, b.z), 0f, sin(b.bob * 1.3f) * 0.04f, 1f)
            boat()
        }
        if (g.sky.built) { val k = g.sky; val dx = k.x - camX; val dz = k.z - camZ
            if (dx * dx + dz * dz < (maxDist + 12f) * (maxDist + 12f)) { begin(k.x, k.y + sin(k.bob * 0.9f) * 0.12f, k.z, k.yaw, max(0.35f, lightAt(g, k.x, min(94f, k.y + 1f), k.z)), 0f, k.bank, 1f); airship(k) } }
        Fleet.draw(g, camX, camZ, maxDist); trees(g, camX, camZ, maxDist)
        Strange.glim(g); Strange.ships(g, camX, camZ, maxDist); ArcanaModels.all(g, camX, camZ, maxDist); SeaModels.all(g, camX, camZ, maxDist); CaveModels.all(g, camX, camZ, maxDist)
        for (m in g.mobs) {
            val dx = m.x - camX; val dz = m.z - camZ
            if (m.hid && m.type != MobType.BRIARBACK) continue
            if (dx * dx + dz * dz > maxDist * maxDist || m.perch == 1 && g.fpView || m.perch == Riders.INSIDE && m.hop <= 0f) continue
            val down = m.rest == 2 && m.type == MobType.SURVIVOR && m.perch == 0 && m.vx * m.vx + m.vz * m.vz < 0.1f && !m.dead
            sat = if (down) 2 else if (m.perch < Riders.BEHIND || m.hop > 0f) 0 else if (m.perch == Riders.BEHIND || m.perch == Riders.OWN) 1 else if (m.perch == Riders.BENCH) 2 else 0
            val dieRoll = if (m.dead) min(1.5f, m.deathT * 3f) else 0f
            val sc = (if (m.dead) max(0.05f, 1f - m.deathT * 0.9f) else 1f) * (if (m.young) 0.6f else 1f) * m.build * (if (m.champion) 1.25f else 1f) * when (m.type) { MobType.HOLLOW_KING -> 1.75f; MobType.BONE_MATRIARCH -> 1.6f; MobType.THORN_MOTHER -> 1.9f; else -> 1f }
            begin(m.x, m.y - (if (down) (if (m.npc?.race == null && m.npc?.cave == 0) 0.56f else 0.3f) else 0f), m.z, m.yaw, lightAt(g, m.x, m.y + 1f, m.z), if (m.type in Foes.big) (if (m.hurt > 0f) -9f else 0f) else max(0f, m.hurt), if (m.perch >= Riders.BEHIND) m.bank else dieRoll, sc)
            if (m.fin != null) { val fn = m.fin!!; begin(m.x, m.y, m.z, m.yaw, if (g.sea.layer > 0) 1f else lightAt(g, m.x, min(94f, m.y + 1f), m.z).coerceAtLeast(0.6f), if (fn.giant) (if (m.hurt > 0f) -9f else 0f) else max(0f, m.hurt), if (m.dead) min(1.6f, m.deathT * 2.4f) else m.bank, fn.len * (if (m.dead) max(0.2f, 1f - m.deathT * 0.5f) else 1f)); SeaModels.draw(m); continue }
            // head down to drink or graze; nose up a little when swimming
            if (m.dip > 0.02f) pit = -(if (m.type == MobType.HERON || m.type == MobType.STRIDER) 0.42f else 0.24f) * m.dip else if (m.inWater && !m.onGround && !m.type.person && !m.type.swimmer) pit = 0.14f
            if ((m.hex?.hare ?: 0f) > 0f) hare(m) else if (m.type == MobType.UNRAVELED) { val was = ghost; ghost = if (m.hurt > 0f) 0x9A5AC0L else 0x2E1C48L; player(g); ghost = was } else if (NightModels.draw(m) || FoeModels.draw(m)) { } else when (m.type) {
                MobType.MOSSBACK -> mossback(m)
                MobType.HOLLOW -> hollow(m)
                MobType.HOLLOW_KING -> { hollow(m); val wl = light; light = 1f; for (k in 0 until 5) { val a = k * 1.256f; box(cos(a) * 0.16f, 1.98f, sin(a) * 0.16f, 0.035f, 0.08f, 0.035f, 0f, 0xD8B040L, 0.6f) }; light = wl }
                MobType.BONEGUARD -> skeleton(m, false)
                MobType.BONE_MATRIARCH -> skeleton(m, true)
                MobType.THORN_MOTHER -> { mossback(m); val wl = light; light = 1f; for (k in 0 until 6) { val a = k * 1.047f; box(cos(a) * 0.5f, 1.0f + (k % 2) * 0.15f, sin(a) * 0.5f, 0.03f, 0.22f, 0.03f, a, 0x9A2A3AL, 0.5f) }; light = wl }
                MobType.CRAWLER -> crawler(m)
                MobType.WARDEN -> warden(m)
                MobType.FROSTWOLF -> wolf(m)
                MobType.WISP -> wisp(g, m)
                MobType.RABBIT -> hare(m)
                MobType.BOAR -> boar(m)
                MobType.DUSKFOWL -> fowl(m)
                MobType.BEAR -> bear(m)
                MobType.ELK -> elk(m)
                MobType.SKINK -> skink(m)
                MobType.TOAD -> toad(m)
                MobType.FOX -> fox(m)
                MobType.RAM -> ram(m)
                MobType.CRAB -> crab(m)
                MobType.OWL -> owl(m)
                MobType.NEWT -> newt(m)
                MobType.SHAMBLER -> shambler(m)
                MobType.CINDER_HOUND -> hound(m)
                MobType.MOTH -> moth(g, m)
                MobType.FISH -> fish(m)
                MobType.TURTLE -> turtle(m)
                MobType.HERON -> heron(m)
                MobType.CAT -> cat(m)
                MobType.DOG -> dog(m)
                MobType.OTTER -> otter(m)
                MobType.STRIDER -> strider(m, m === g.mount || m.tame)
                MobType.RAVEN -> raven(m)
                MobType.GRAZER, MobType.GLIDER, MobType.STALKER -> Strange.critter(m)
                MobType.TITAN -> Strange.titan(m)
                else -> { val rc = m.npc?.race; val cv = m.npc?.cave ?: 0; if (cv > 0 && m.type == MobType.SURVIVOR) CaveModels.people(m, cv) else if (rc != null && m.type == MobType.SURVIVOR) Strange.people(m, rc) else person(m) }
            }
            if (m.type.hostile || m.stun > 0f) NightModels.over(m)
            if (m.champion && !m.dead) {
                // a crown of violet sparks marks a champion
                val t = System.nanoTime() / 1e9f
                val wl = light; light = 1f
                for (k in 0 until 4) { val a = t * 1.8f + k * 1.571f; box(cos(a) * m.type.halfW * 0.9f, m.type.height + 0.18f + sin(t * 3f + k) * 0.05f, sin(a) * m.type.halfW * 0.9f, 0.045f, 0.045f, 0.045f, a, 0xE05AFFL, 1f) }
                light = wl
            }
        }
    }

    private val aspectMob by lazy { Mob(MobType.HOLLOW, 0f, 0f, 0f) }

    /** Trees on their way down. */
    private fun trees(g: Game, camX: Float, camZ: Float, maxDist: Float) {
        for (f in g.timber.falling) {
            if ((f.x - camX) * (f.x - camX) + (f.z - camZ) * (f.z - camZ) > maxDist * maxDist) continue
            val drop = f.stop < 0f; val k = if (f.down < 0f) 1f else max(0f, 1f - f.down / 0.9f)
            begin(f.x, f.y - (if (drop) f.a else 0f), f.z, f.yaw, lightAt(g, f.x, f.y + 2f, f.z), 0f, 0f, 1f); if (!drop) pit = -f.a
            if (f.down < 0f || f.down < 0.35f) for (l in f.logs) { val c = g.timber.color(l[3]); box(l[0].toFloat(), l[1] + 0.5f, l[2].toFloat(), 0.43f, 0.5f, 0.43f, 0f, c) }
            if (f.down < 0f && !(drop && f.a > 4.5f)) for (l in f.crown) { val c = g.timber.color(l[3]); val v = 0.82f + ((l[0] * 7 + l[1] * 13 + l[2] * 5) and 7) * 0.045f; val s = 0.5f * k; val q = ((((c shr 16) and 255) * v).toLong().coerceAtMost(255L) shl 16) or ((((c shr 8) and 255) * v).toLong().coerceAtMost(255L) shl 8) or ((c and 255) * v).toLong().coerceAtMost(255L); box(l[0].toFloat(), l[1] + 0.5f, l[2].toFloat(), s, s, s, 0f, q) }
        }
    }
    private fun drops(g: Game, camX: Float, camZ: Float) {
        val t = System.nanoTime() / 1e9f
        for (d in g.drops) {
            val dx = d.x - camX; val dz = d.z - camZ
            if (dx * dx + dz * dz > 50f * 50f) continue
            val gear = Gear.isGear(d.id)
            val col = if (gear) Rarity.colors[Gear.rarity(d.meta)] and 0xFFFFFF else if (d.id < 128) 0xB0A080L else I.def(d.id).color and 0xFFFFFF
            val r = if (gear) Gear.rarity(d.meta) else 0
            begin(d.x, d.y + 0.25f + sin(t * 2.5f + d.x) * 0.08f, d.z, t * 1.6f + d.z, lightAt(g, d.x, d.y + 0.5f, d.z), 0f, 0f, 1f)
            if (d.id < 128 && Timber.trunk[d.id]) { for (q in 0 until min(3, d.n)) box(0f, q * 0.2f - 0.1f, (q - 1) * 0.12f, 0.34f, 0.1f, 0.1f, 0f, g.timber.color(d.id)); continue }
            box(0f, 0f, 0f, 0.14f, 0.14f, 0.14f, 0.4f, col, if (r >= 1) 0.35f + r * 0.15f else 0.1f)
            // rarer things send up a beam of light
            if (r >= 2) { val wl = light; light = 1f; box(0f, 0.9f, 0f, 0.025f, 0.75f, 0.025f, 0f, col, 1f); light = wl }
        }
    }

    internal fun begin(x: Float, y: Float, z: Float, yaw: Float, l: Float, hurt: Float, r: Float, s: Float) {
        bx = x; by = y; bz = z; byaw = yaw; light = l; hurtT = hurt; roll = r; scale = s; pit = 0f
    }
    /** Like [begin], for things that fly: heading, then nose up or down, then bank. */
    internal fun fly(x: Float, y: Float, z: Float, yaw: Float, pitch: Float, bank: Float, l: Float, s: Float) {
        val cy = cos(yaw); val sy = sin(yaw); val cp = cos(pitch); val sp = sin(pitch); val cr = cos(bank); val sr = sin(bank)
        begin(x, y, z, kotlin.math.atan2(-(cy * sp * sr - sy * cr), sy * sp * sr + cy * cr), l, 0f, kotlin.math.asin((cp * sr).coerceIn(-1f, 1f)), s)
        pit = kotlin.math.atan2(sp, cp * cr)
    }

    fun lightAt(g: Game, x: Float, y: Float, z: Float): Float {
        val surf = g.world.surfaceY(floor(x).toInt(), floor(z).toInt())
        var l = if (y >= surf) 0.32f + 0.78f * g.daylight else 0.18f * g.daylight + 0.05f
        // under a tree or a roof with open sides, daylight still reaches in from the edge
        if (y < surf && g.daylight > 0.1f) {
            val bx = floor(x).toInt(); val by = floor(y).toInt(); val bz = floor(z).toInt(); val full = 0.32f + 0.78f * g.daylight
            for (d in 0 until 4) for (k in 1..7) {
                val qx = bx + (if (d == 0) k else if (d == 1) -k else 0); val qz = bz + (if (d == 2) k else if (d == 3) -k else 0)
                val id = g.world.get(qx, by, qz); if (id < 0 || B.opaque[id]) break
                if (g.world.surfaceY(qx, qz) <= by) { l = max(l, full * (1f - k * 0.1f)); break }
            }
        }
        if (g.caves.here != null) l = max(l, g.caves.shine(x, y, z))
        if (g.wispT > 0f) { val d = sqrt((x - g.player.x) * (x - g.player.x) + (z - g.player.z) * (z - g.player.z)); l = max(l, (1f - d / 10f) * 0.95f) }
        val held = g.hotbarItem()
        if (held == B.TORCH || held == B.LANTERN) { val d = sqrt((x - g.player.x) * (x - g.player.x) + (z - g.player.z) * (z - g.player.z)); l = max(l, (1f - d / 9f) * 0.9f) }
        else if (g.underground) { val d = sqrt((x - g.player.x) * (x - g.player.x) + (z - g.player.z) * (z - g.player.z)); l = max(l, (1f - d / 11f) * 0.65f) }
        val ln = g.litNear
        for (q in 0 until g.litCount) {
            if (q * 3 + 2 >= ln.size) break
            val lx = ln[q * 3]; val ly = ln[q * 3 + 1]; val lz = ln[q * 3 + 2]
            val far = (x - lx) * (x - lx) + (y - ly) * (y - ly) + (z - lz) * (z - lz)
            if (far < 144f) l = max(l, 1f - sqrt(far) / 12f)
        }
        // lanterns and fires the world was built with (Catacombs, Sanctums, towns): looked up nearby, remembered briefly
        if (y < surf + 3) l = max(l, worldLight(g, floor(x).toInt(), floor(y).toInt(), floor(z).toInt()))
        return l.coerceIn(0.12f, 1.15f)
    }

    private val lightCache = HashMap<Long, Float>()
    private var lightCacheAt = 0L
    private fun worldLight(g: Game, x: Int, y: Int, z: Int): Float {
        val now = System.nanoTime()
        if (now - lightCacheAt > 1_000_000_000L) { lightCache.clear(); lightCacheAt = now }
        val key = Game.pack(x shr 1, y shr 1, z shr 1)
        lightCache[key]?.let { return it }
        var best = 0f
        for (dy in -2..3) for (dz in -6..6) for (dx in -6..6) {
            val id = g.world.get(x + dx, y + dy, z + dz)
            if (id <= 0 || B.light[id] == 0) continue
            val d = sqrt((dx * dx + dy * dy + dz * dz).toFloat())
            best = max(best, (B.light[id] / 15f) * (1.1f - d / 11f))
        }
        lightCache[key] = best
        return best
    }

    private fun player(g: Game) {
        val p = g.player
        val sp = sqrt(p.vx * p.vx + p.vz * p.vz)
        val sw = sin(p.walkPhase * 2.2f) * min(0.8f, sp * 0.18f)
        val atk = if (g.input.attack || (g.actKind == Game.Act.STRIKE && sp < 1f)) sin(System.nanoTime() / 1e9f * 14f) * 0.9f else 0f
        val h = g.hero; val cl = h.calling
        val cloak = cl.cloak; val skin = Looks.skins[h.skin.coerceIn(0, Looks.skins.size - 1)]; val trousers = shadeL(cl.tunic, 0.6f)
        val hairC = Looks.hairColors[h.hairColor.coerceIn(0, Looks.hairColors.size - 1)]
        val armor = g.armor
        val torso = if (armor != 0) (I.def(armor).color and 0xFFFFFF).let { if (armor == I.IRON_ARMOR) 0x9A9CA4L else it } else cl.tunic
        val feet = g.equip[Slot.FEET]; val boots = if (feet != 0) I.def(feet).color and 0xFFFFFF else 0x2A2018L
        val head = g.equip[Slot.HEAD]
        // body shape
        val shZ = when (h.body) { 1 -> 0.2f; 2 -> 0.29f; 3 -> 0.19f; else -> 0.24f }
        val shX = when (h.body) { 2 -> 0.17f; 3 -> 0.12f; else -> 0.14f }
        val legZ = when (h.body) { 1, 3 -> 0.1f; 2 -> 0.14f; else -> 0.12f }
        val limbW = when (h.body) { 2 -> 0.115f; 1, 3 -> 0.085f; else -> 0.1f }
        val hipZ = when (h.body) { 1 -> 0.25f; 2 -> 0.28f; 3 -> 0.2f; else -> 0.25f }
        // legs
        val seated = sat != 0
        if (seated) { knee(-legZ, limbW, trousers, boots); knee(legZ, limbW, trousers, boots) } else {
        limb(0f, 0.78f, -legZ, 0.78f, limbW, limbW, sw, trousers)
        limb(0f, 0.78f, legZ, 0.78f, limbW, limbW, -sw, trousers)
        box(sin(sw) * 0.35f, 0.06f, -legZ, 0.13f, 0.06f, 0.11f, 0f, boots)
        box(-sin(sw) * 0.35f, 0.06f, legZ, 0.13f, 0.06f, 0.11f, 0f, boots)
        }
        // body
        box(0f, 1.1f, 0f, shX, 0.32f, shZ, 0f, torso)
        if (h.body == 1) box(0.1f, 1.2f, 0f, 0.06f, 0.08f, shZ * 0.75f, 0f, shadeL(torso, 1.06f))
        box(0f, 0.84f, 0f, shX + 0.01f, 0.05f, hipZ, 0f, cl.accent)                // belt
        // cloak flows behind
        if (seated) box(-shX - 0.05f, 1.2f, 0f, 0.04f, 0.24f, shZ + 0.02f, if (g.riders.pillion) 0f else -min(0.6f, sp * 0.05f), cloak)
        else box(-shX - 0.05f, 1.02f, 0f, 0.04f, 0.42f, shZ + 0.03f, -min(0.5f, sp * 0.08f), cloak)
        // a mark of the calling on the shoulder
        when (cl) {
            Calling.THORNWARDEN -> { box(0f, 1.44f, -shZ - 0.02f, 0.12f, 0.05f, 0.08f, 0f, 0x4A7A2AL); box(0f, 1.44f, shZ + 0.02f, 0.12f, 0.05f, 0.08f, 0f, 0x4A7A2AL); box(0.02f, 1.52f, -shZ, 0.02f, 0.06f, 0.02f, 0.4f, 0x8AB040L) }
            Calling.EMBERSAGE -> { val t = System.nanoTime() / 1e9f; val wl = light; light = 1f; box(0.05f, 1.95f + sin(t * 2f) * 0.05f, -0.32f, 0.04f, 0.04f, 0.04f, t, 0xFFA040L, 1f); light = wl }
            Calling.THREADRUNNER -> { box(-0.02f, 1.3f, 0f, shX + 0.02f, 0.02f, shZ + 0.01f, 0.6f, 0x6AD0C8L) }
            Calling.HEARTHWRIGHT -> { box(0.15f, 0.98f, shZ - 0.04f, 0.03f, 0.08f, 0.06f, 0f, 0x8A6438L); box(0.15f, 1.06f, shZ - 0.04f, 0.05f, 0.02f, 0.08f, 0f, 0x9A9AA0L) }
            Calling.BONECHANTER -> { box(0f, 1.45f, -shZ - 0.02f, 0.1f, 0.06f, 0.09f, 0f, 0xE0D8C0L); box(0.1f, 1.45f, -shZ - 0.02f, 0.03f, 0.03f, 0.03f, 0f, 0x1A1A1AL) }
            Calling.TIDECALLER -> { box(0f, 1.44f, shZ + 0.02f, 0.1f, 0.05f, 0.08f, 0f, 0x6AE0E0L); box(0.08f, 1.36f, shZ + 0.04f, 0.03f, 0.06f, 0.03f, 0.3f, 0xE8D0B0L) }
        }
        // arms
        if (seated && !g.input.attack) { // hands on the bars, on the reins, or on the oars
            val how = g.riders.way; val row = if (how == Riders.Way.BOAT) sin(System.nanoTime() / 1e9f * 3.4f) * min(0.5f, sp * 0.14f) else 0f; val a = when (how) { Riders.Way.SKIM -> 1.16f; Riders.Way.BOAT -> 0.95f + row; Riders.Way.WHALE -> 0.55f; Riders.Way.FOOT -> 0.6f; else -> 0.85f }
            limb(0f, 1.38f, -shZ - 0.07f, 0.66f, limbW * 0.8f, limbW * 0.8f, a, torso); limb(0f, 1.38f, shZ + 0.07f, 0.66f, limbW * 0.8f, limbW * 0.8f, a, torso)
        } else {
        limb(0f, 1.38f, -shZ - 0.09f, 0.66f, limbW * 0.8f, limbW * 0.8f, -sw * 0.8f, torso)
        limb(0f, 1.38f, shZ + 0.09f, 0.66f, limbW * 0.8f, limbW * 0.8f, sw * 0.8f - atk - (if (g.input.attack) 0.6f else 0f), torso)
        }
        // head
        box(0.02f, 1.62f, 0f, 0.19f, 0.19f, 0.19f, 0f, skin)
        val eyeC = Looks.eyes[h.eye.coerceIn(0, Looks.eyes.size - 1)]
        val eyeGlow = if (cl == Calling.EMBERSAGE || h.eye >= 4) 0.8f else 0f
        box(0.21f, 1.66f, -0.07f, 0.01f, 0.03f, 0.03f, 0f, if (cl == Calling.EMBERSAGE) 0xFFA040L else eyeC, eyeGlow)
        box(0.21f, 1.66f, 0.07f, 0.01f, 0.03f, 0.03f, 0f, if (cl == Calling.EMBERSAGE) 0xFFA040L else eyeC, eyeGlow)
        if (head == 0) {
            // hair
            when (h.hair) {
                0 -> { box(-0.03f, 1.79f, 0f, 0.19f, 0.05f, 0.2f, 0f, hairC); box(-0.12f, 1.66f, 0f, 0.1f, 0.12f, 0.2f, 0f, hairC) }
                1 -> { box(-0.03f, 1.79f, 0f, 0.19f, 0.05f, 0.205f, 0f, hairC); box(-0.13f, 1.56f, 0f, 0.1f, 0.24f, 0.21f, 0f, hairC); box(-0.17f, 1.3f, 0f, 0.05f, 0.14f, 0.17f, 0.15f, hairC) }
                2 -> { box(-0.03f, 1.79f, 0f, 0.19f, 0.05f, 0.2f, 0f, hairC); box(-0.12f, 1.66f, 0f, 0.1f, 0.12f, 0.2f, 0f, hairC); box(-0.22f, 1.3f, 0f, 0.04f, 0.26f, 0.045f, 0.12f, hairC); box(-0.25f, 1.03f, 0f, 0.035f, 0.035f, 0.035f, 0f, cl.accent) }
                3 -> { box(-0.03f, 1.79f, 0f, 0.19f, 0.04f, 0.2f, 0f, hairC); box(-0.12f, 1.66f, 0f, 0.09f, 0.1f, 0.19f, 0f, hairC); box(-0.04f, 1.92f, 0f, 0.07f, 0.07f, 0.07f, 0f, hairC) }
                4 -> {}
                else -> { box(-0.02f, 1.8f, 0f, 0.21f, 0.07f, 0.22f, 0f, hairC); box(-0.13f, 1.64f, 0f, 0.11f, 0.16f, 0.22f, 0f, hairC); for (k in 0 until 4) box(-0.06f + (k % 2) * 0.08f, 1.9f, -0.14f + k * 0.09f, 0.04f, 0.06f, 0.04f, 0.5f * (k - 1.5f), hairC) }
            }
        } else {
            val hc = I.def(head).color and 0xFFFFFF
            val glow = if (head == I.AETHER_CIRCLET) 0.7f else 0f
            if (head == I.AETHER_CIRCLET) { box(0f, 1.74f, 0f, 0.205f, 0.03f, 0.205f, 0f, hc, glow); box(-0.03f, 1.79f, 0f, 0.19f, 0.05f, 0.2f, 0f, hairC) }
            else { box(-0.02f, 1.74f, 0f, 0.215f, 0.13f, 0.22f, 0f, hc); box(-0.02f, 1.88f, 0f, 0.19f, 0.03f, 0.2f, 0f, hc); if (head == I.IRON_HELM || head == I.STEEL_HELM) box(0.21f, 1.7f, 0f, 0.01f, 0.08f, 0.02f, 0f, 0x6A6A70L) }
        }
        // shield on the left forearm, or on your back when your hands are full
        val sh = g.equip[Slot.SHIELD]
        if (sh != 0 && !seated) {
            val sc = I.def(sh).color and 0xFFFFFF
            val a = -sw * 0.8f
            val ax = 0.5f * sin(a); val ay = 1.38f - 0.5f * cos(a)
            box(ax + 0.12f, ay, -0.44f, 0.18f, 0.2f, 0.03f, a * 0.3f, sc, if (sh == I.AETHER_AEGIS) 0.4f else 0f)
            box(ax + 0.12f, ay, -0.475f, 0.05f, 0.05f, 0.01f, 0f, 0xC8A850L)
        }
        // held item glints in the right hand; with nothing useful in hand, the weapon shows
        var held = g.hotbarItem()
        if (g.shownTool != 0 && (g.input.attack || g.actKind == Game.Act.STRIKE)) held = g.shownTool
        val hdk = I.def(held).kind
        if (held == 0 || (hdk != Kind.TOOL && held != B.TORCH && held != B.LANTERN && I.def(held).slot != Slot.WEAPON)) held = g.weaponId().takeIf { it != 0 } ?: held
        if (seated && !g.input.attack) held = 0
        if (held != 0 && I.def(held).slot == Slot.WEAPON) {
            val d = I.def(held)
            val col = d.color and 0xFFFFFF
            val swing = sw * 0.8f - atk - (if (g.input.attack) 0.6f else 0f)
            val hx = 0.66f * sin(swing); val hy = 1.38f - 0.66f * cos(swing)
            val a = swing - 0.6f
            val ca = cos(a); val sa = sin(a)
            // positions along the weapon's length, from the grip outwards
            fun along(t: Float, hxs: Float, hys: Float, hzs: Float, c: Long, e: Float = 0f) = box(hx + 0.08f - sa * t, hy + 0.05f + ca * t, 0.33f, hxs, hys, hzs, a, c, e)
            val wood = 0x6B4A2BL
            when (d.wclass) {
                WClass.DAGGER -> { along(0f, 0.03f, 0.06f, 0.03f, wood); along(0.17f, 0.02f, 0.12f, 0.035f, col) }
                WClass.SWORD -> { along(0f, 0.03f, 0.07f, 0.03f, wood); along(0.08f, 0.03f, 0.02f, 0.09f, 0xC8A850L); along(0.36f, 0.02f, 0.26f, 0.04f, col, if (held == I.AETHER_BLADE) 0.5f else 0f) }
                WClass.AXE -> { along(0.12f, 0.03f, 0.26f, 0.03f, wood); along(0.34f, 0.03f, 0.08f, 0.13f, col) }
                WClass.MACE -> { along(0.1f, 0.03f, 0.22f, 0.03f, wood); along(0.36f, 0.08f, 0.09f, 0.08f, col, if (held == I.STARFALL_MAUL) 0.4f else 0f) }
                WClass.SPEAR -> { along(0.2f, 0.025f, 0.55f, 0.025f, wood); along(0.8f, 0.02f, 0.1f, 0.04f, col) }
                WClass.GUN -> { val gy = hy + 0.12f; when (held) {
                    I.SPARK_PISTOL -> { box(hx + 0.24f, gy + 0.06f, 0.33f, 0.2f, 0.05f, 0.045f, 0f, 0xE0B84AL); box(hx + 0.1f, gy - 0.05f, 0.33f, 0.045f, 0.09f, 0.04f, 0.2f, wood); box(hx + 0.45f, gy + 0.06f, 0.33f, 0.02f, 0.025f, 0.025f, 0f, 0x9AF0FFL, 1f) }
                    I.THUNDER_TUBE -> { box(hx + 0.12f, gy + 0.24f, 0.33f, 0.62f, 0.11f, 0.11f, 0f, 0x7A6850L); for (q in floatArrayOf(-0.35f, 0.1f, 0.5f)) box(hx + 0.12f + q, gy + 0.24f, 0.33f, 0.03f, 0.125f, 0.125f, 0f, 0xFF8A4AL, 0.3f); box(hx + 0.75f, gy + 0.24f, 0.33f, 0.03f, 0.08f, 0.08f, 0f, 0x201814L); box(hx + 0.12f, gy + 0.06f, 0.33f, 0.04f, 0.1f, 0.035f, 0f, 0x2A2A30L) }
                    else -> { box(hx + 0.22f, gy + 0.08f, 0.33f, 0.46f, 0.055f, 0.05f, 0f, 0x4A5468L); box(hx + 0.34f, gy + 0.09f, 0.33f, 0.26f, 0.025f, 0.055f, 0f, 0x9AE0FFL, 1f); box(hx - 0.22f, gy + 0.03f, 0.33f, 0.14f, 0.075f, 0.04f, 0.15f, 0x2E3440L); box(hx + 0.12f, gy - 0.06f, 0.33f, 0.035f, 0.1f, 0.035f, 0.15f, 0x2E3440L); box(hx + 0.16f, gy + 0.17f, 0.33f, 0.12f, 0.025f, 0.025f, 0f, 0x2E3440L) } } }
                WClass.BOW -> { box(hx + 0.1f, hy + 0.1f, 0.33f, 0.03f, 0.42f, 0.03f, 0f, col); box(hx + 0.06f, hy + 0.1f, 0.33f, 0.005f, 0.4f, 0.005f, 0f, 0xE8E0D0L) }
                else -> { along(0.14f, 0.025f, 0.3f, 0.025f, if (held == I.EMBER_ROD) wood else col); along(0.47f, 0.05f, 0.05f, 0.05f, if (held == I.ASH_WAND) 0xFFF0A0L else if (held == I.EMBER_ROD) 0xFFB060L else 0x7AE0FFL, 1f) }
            }
        } else if (held != 0) {
            val d = I.def(held)
            val col = if (held < 128) 0xB0A080L else d.color and 0xFFFFFF
            val emis = if (held == B.TORCH || held == B.LANTERN || held == I.GLIMMER) 0.8f else 0f
            val swing = sw * 0.8f - atk - (if (g.input.attack) 0.6f else 0f)
            val hx = 0.66f * sin(swing); val hy = 1.38f - 0.66f * cos(swing)
            box(hx + 0.08f, hy + 0.05f, 0.33f, 0.06f, if (d.kind == Kind.TOOL || d.kind == Kind.WEAPON || d.kind == Kind.WAND) 0.22f else 0.09f, 0.06f, swing - 0.6f, col, emis)
        }
        // the wisp of light
        if (g.wispT > 0f) {
            val t = System.nanoTime() / 1e9f
            val wl = light; light = 1f
            box(-0.3f + cos(t * 1.7f) * 0.2f, 2.05f + sin(t * 2.3f) * 0.12f, -0.45f, 0.07f, 0.07f, 0.07f, t * 3f, 0xFFF4C0L, 1f)
            light = wl
        }
    }

    /** The walking dead of the Catacombs; the Matriarch is the same frame, grown huge and crowned in light. */
    /** A wooden hull under a striped envelope, with fins, a wheel, lamps and a propeller. */
    private fun airship(k: Sky) {
        val wood = 0x8A5E34L; val dark = 0x563A22L; val brass = 0xC89A38L; val cream = 0xEADFC4L; val stripe = 0x2F6E86L; val wl = light
        // hull
        box(0f, -0.35f, 0f, 2.7f, 0.12f, 0.7f, 0f, dark); box(0f, 0.02f, 0f, 3.0f, 0.3f, 0.98f, 0f, wood); box(0f, 0.38f, 0f, 3.1f, 0.07f, 1.1f, 0f, dark)
        for (s in intArrayOf(-1, 1)) { box(0f, 0.68f, 1.06f * s, 3.1f, 0.24f, 0.05f, 0f, wood); box(0f, 0.94f, 1.06f * s, 3.15f, 0.04f, 0.08f, 0f, brass) }
        box(3.35f, 0.3f, 0f, 0.45f, 0.36f, 0.7f, 0.25f, wood); box(3.8f, 0.55f, 0f, 0.4f, 0.12f, 0.3f, 0.45f, brass); box(-3.1f, 0.55f, 0f, 0.12f, 0.5f, 1.05f, 0f, wood)
        box(-1.0f, 0.85f, 0f, 0.06f, 0.42f, 0.06f, 0f, dark); box(-0.96f, 1.2f, 0f, 0.04f, 0.3f, 0.3f, 0f, brass)       // the wheel
        // envelope: slices of a long, soft shape
        for (i in -5..5) {
            val x = i * 0.86f; val r = 1.95f * sqrt((1f - (i / 5.9f) * (i / 5.9f)).coerceAtLeast(0.02f)); val col = if (i % 2 == 0) cream else stripe
            box(x, 4.7f, 0f, 0.44f, r, r * 0.52f, 0f, col); box(x, 4.7f, 0f, 0.44f, r * 0.52f, r, 0f, col); box(x, 4.7f, 0f, 0.44f, r * 0.82f, r * 0.82f, 0f, col)
        }
        box(5.0f, 4.7f, 0f, 0.3f, 0.35f, 0.35f, 0f, brass); box(0f, 2.7f, 0f, 3.6f, 0.06f, 0.1f, 0f, dark)
        // fins, and ropes down to the hull
        box(-4.7f, 6.0f, 0f, 0.8f, 0.75f, 0.06f, 0.35f, 0xC8503AL); box(-4.7f, 3.5f, 0f, 0.7f, 0.6f, 0.06f, -0.35f, 0xC8503AL); box(-4.7f, 4.7f, 1.3f, 0.75f, 0.06f, 0.8f, 0f, 0xC8503AL); box(-4.7f, 4.7f, -1.3f, 0.75f, 0.06f, 0.8f, 0f, 0xC8503AL)
        for (s in intArrayOf(-1, 1)) for (x in floatArrayOf(-2.6f, -0.9f, 0.9f, 2.6f)) box(x, 1.95f, 1.02f * s, 0.03f, 1.05f, 0.03f, 0f, 0xD8C8A0L)
        // propeller at the stern
        val a = k.bob * (3f + k.speed * 2.2f)
        box(-3.5f, 0.5f, 0f, 0.35f, 0.08f, 0.08f, 0f, brass)
        for (q in 0..1) { val t = a + q * 1.571f; val s = sin(t); val c = cos(t); box(-3.85f, 0.5f + s * 0.45f, c * 0.45f, 0.04f, 0.1f + kotlin.math.abs(s) * 0.42f, 0.1f + kotlin.math.abs(c) * 0.42f, 0f, dark); box(-3.85f, 0.5f - s * 0.45f, -c * 0.45f, 0.04f, 0.1f + kotlin.math.abs(s) * 0.42f, 0.1f + kotlin.math.abs(c) * 0.42f, 0f, dark) }
        light = 1f
        box(3.0f, 1.25f, 0.95f, 0.12f, 0.16f, 0.12f, 0f, 0xFFD890L, 1f); box(3.0f, 1.25f, -0.95f, 0.12f, 0.16f, 0.12f, 0f, 0xFFD890L, 1f); box(-2.9f, 1.25f, 0f, 0.12f, 0.16f, 0.12f, 0f, 0xFFD890L, 1f)
        light = wl
        // a rope ladder when it waits for you
        if (!k.flying || k.landing) for (i in 0 until 9) { box(0.9f, 0.1f - i * 0.5f, 1.2f, 0.26f, 0.03f, 0.03f, 0f, wood); box(0.66f, -0.15f - i * 0.5f, 1.2f, 0.02f, 0.25f, 0.02f, 0f, 0xD8C8A0L); box(1.14f, -0.15f - i * 0.5f, 1.2f, 0.02f, 0.25f, 0.02f, 0f, 0xD8C8A0L) }
    }

    internal fun boat() {
        val wood = 0x7A5634L; val dark = 0x4E3622L
        box(0f, 0.06f, 0f, 1.0f, 0.06f, 0.42f, 0f, dark)                      // hull floor
        box(0f, 0.24f, 0.44f, 0.95f, 0.18f, 0.05f, 0f, wood)                  // sides
        box(0f, 0.24f, -0.44f, 0.95f, 0.18f, 0.05f, 0f, wood)
        box(1.0f, 0.26f, 0f, 0.12f, 0.2f, 0.38f, 0f, wood)                    // bow
        box(1.18f, 0.32f, 0f, 0.08f, 0.14f, 0.2f, 0f, dark)
        box(-1.0f, 0.24f, 0f, 0.06f, 0.18f, 0.42f, 0f, wood)                  // stern
        box(0.15f, 0.26f, 0f, 0.14f, 0.04f, 0.4f, 0f, dark)                   // thwart
        box(-0.35f, 0.42f, 0.55f, 0.6f, 0.025f, 0.025f, 0.35f, 0xA08060L)     // oar
    }

    private fun skeleton(m: Mob, queen: Boolean) {
        val sw = sin(m.walkPhase * 2.2f) * min(0.7f, sqrt(m.vx * m.vx + m.vz * m.vz) * 0.2f)
        val bone = 0xE0D8C4L; val dark = 0x5A5448L
        val reach = m.attackAnim * 1.4f
        limb(0f, 0.8f, -0.11f, 0.8f, 0.05f, 0.05f, sw, bone)
        limb(0f, 0.8f, 0.11f, 0.8f, 0.05f, 0.05f, -sw, bone)
        box(0f, 0.85f, 0f, 0.08f, 0.06f, 0.16f, 0f, bone)                                   // hips
        box(0f, 1.15f, 0f, 0.04f, 0.28f, 0.04f, 0f, bone)                                   // spine
        for (k in 0 until 3) box(0.02f, 1.08f + k * 0.12f, 0f, 0.1f, 0.025f, 0.2f, 0f, bone) // ribs
        if (!queen) box(-0.02f, 1.2f, 0f, 0.12f, 0.2f, 0.22f, 0f, 0x4A3A2AL)               // rotted tabard
        limb(0f, 1.42f, -0.28f, 0.68f, 0.04f, 0.04f, -sw * 0.8f, bone)
        limb(0f, 1.42f, 0.28f, 0.68f, 0.04f, 0.04f, sw * 0.8f - reach, bone)
        box(0.02f, 1.66f, 0f, 0.15f, 0.16f, 0.15f, 0f, bone)
        val wl = light; light = 1f
        box(0.17f, 1.68f, -0.06f, 0.01f, 0.03f, 0.03f, 0f, if (queen) 0xC07AFFL else 0x7AE0FFL, 1f)
        box(0.17f, 1.68f, 0.06f, 0.01f, 0.03f, 0.03f, 0f, if (queen) 0xC07AFFL else 0x7AE0FFL, 1f)
        if (queen) for (k in 0 until 5) { val a = k * 1.256f; box(cos(a) * 0.14f, 1.88f, sin(a) * 0.14f, 0.025f, 0.09f, 0.025f, 0f, 0xC07AFFL, 0.8f) }
        light = wl
        box(0.16f, 1.58f, 0f, 0.01f, 0.03f, 0.08f, 0f, dark)
        // a rusted blade
        val a = sw * 0.8f - reach - 0.5f; val hx = 0.66f * sin(a); val hyy = 1.38f - 0.66f * cos(a)
        if (!queen) box(hx + 0.1f, hyy + 0.15f, 0.33f, 0.02f, 0.3f, 0.045f, a - 0.6f, 0x8A6A50L)
    }

    private fun mossback(m: Mob) {
        val sw = sin(m.walkPhase * 2.4f) * 0.6f
        val body = 0x6A5A40L; val moss = 0x4A7A34L
        for ((fx, fz, ph) in listOf(Triple(0.3f, -0.2f, 1f), Triple(0.3f, 0.2f, -1f), Triple(-0.3f, -0.2f, -1f), Triple(-0.3f, 0.2f, 1f))) limb(fx, 0.55f, fz, 0.55f, 0.07f, 0.07f, sw * ph, 0x4A3E2CL)
        box(0f, 0.72f, 0f, 0.48f, 0.22f, 0.26f, 0f, body)
        box(-0.02f, 0.97f, 0f, 0.42f, 0.07f, 0.24f, 0f, moss)
        box(0.15f, 1.02f, 0.05f, 0.08f, 0.05f, 0.08f, 0f, 0x8AD8FFL, 0.4f)   // a moonbloom growing in its moss
        box(0.58f, 0.86f, 0f, 0.14f, 0.13f, 0.13f, 0f, body)
        box(0.66f, 1.06f, -0.1f, 0.03f, 0.12f, 0.02f, -0.3f, 0xE8E0C8L)       // antlers
        box(0.66f, 1.06f, 0.1f, 0.03f, 0.12f, 0.02f, -0.3f, 0xE8E0C8L)
        box(0.72f, 0.9f, -0.07f, 0.01f, 0.02f, 0.02f, 0f, 0x101010L)
        box(0.72f, 0.9f, 0.07f, 0.01f, 0.02f, 0.02f, 0f, 0x101010L)
    }

    /** Survivors, peddlers, pilgrims, the Lamplighter and Thread-Cutters: people, more or less. */
    private fun person(m: Mob) {
        val look = m.npc?.look ?: (m.id * 7919)
        val sw = sin(m.walkPhase * 2.2f) * min(0.7f, sqrt(m.vx * m.vx + m.vz * m.vz) * 0.2f)
        val skins = longArrayOf(0xD8B090L, 0xB08060L, 0x8A5A3AL, 0xE8C8A8L, 0x6A4A30L)
        val skin = skins[look % skins.size]
        val reach = m.attackAnim * 1.3f
        when (m.type) {
            MobType.LAMPLIGHTER -> {
                val t = System.nanoTime() / 1e9f
                val wl = light; light = 1f
                box(0f, 0.9f, 0f, 0.2f, 0.75f, 0.22f, 0f, 0xD8D4E8L, 0.35f)      // a long pale robe
                box(0f, 1.78f, 0f, 0.17f, 0.17f, 0.17f, 0f, 0xE8E4F4L, 0.5f)
                box(0.17f, 1.8f, -0.06f, 0.01f, 0.02f, 0.03f, 0f, 0x3A3A60L); box(0.17f, 1.8f, 0.06f, 0.01f, 0.02f, 0.03f, 0f, 0x3A3A60L)
                limb(0f, 1.5f, 0.28f, 0.6f, 0.05f, 0.05f, -1.1f, 0xD8D4E8L, 0.3f)
                box(0.6f, 1.35f + sin(t * 2f) * 0.03f, 0.28f, 0.09f, 0.12f, 0.09f, t * 0.5f, 0xFFE8A0L, 1f)   // the lantern
                light = wl
                return
            }
            else -> {}
        }
        val cloth = if (m.coat >= 0) m.coat else when (m.type) {
            MobType.CUTTER -> 0x7A1E1EL
            MobType.PILGRIM -> 0x8A8A90L
            MobType.PEDDLER -> longArrayOf(0x6A4A2AL, 0x4A5A3AL, 0x5A3A5AL)[look % 3]
            else -> longArrayOf(0x4A5A6AL, 0x6A5A3AL, 0x3A5A4AL, 0x6A3A3AL, 0x5A5A5AL, 0x4A3A6AL)[look % 6]
        }
        val trousers = if (m.type == MobType.PILGRIM) cloth else longArrayOf(0x3A3028L, 0x2A2A30L, 0x4A3A2AL)[(look / 7) % 3]
        val tall = if (m.type == MobType.PILGRIM) 1.08f else 1f
        val she = m.type == MobType.SURVIVOR && m.npc?.let { loveOf?.she(it) } == true
        if (sat != 0) { knee(-0.12f, 0.1f, trousers, 0x2A2018L); knee(0.12f, 0.1f, trousers, 0x2A2018L) } else {
        limb(0f, 0.78f * tall, -0.12f, 0.78f * tall, 0.1f, 0.1f, sw, trousers)
        limb(0f, 0.78f * tall, 0.12f, 0.78f * tall, 0.1f, 0.1f, -sw, trousers) }
        if (she) { // a narrower waist, and a skirt or a long coat for most
            box(0f, 1.24f, 0f, 0.13f, 0.19f, 0.215f, 0f, cloth); box(0f, 0.98f, 0f, 0.12f, 0.1f, 0.18f, 0f, longArrayOf(0xC8A860L, 0x3A2A20L, 0xB8483AL)[(look / 11) % 3])
            box(0f, 0.84f, 0f, 0.135f, 0.08f, 0.205f, 0f, trousers)
            if (sat != 0) { if ((look / 5) % 3 != 0) box(0.17f, 0.76f, 0f, 0.24f, 0.11f, 0.25f, 0.12f, cloth) }
            else if ((look / 5) % 3 != 0) { box(0f, 0.78f, 0f, 0.16f, 0.13f, 0.22f, 0f, cloth); box(0f, 0.6f, 0f, 0.19f, 0.09f, 0.25f, 0f, cloth) }
        } else box(0f, 1.1f * tall, 0f, 0.14f, 0.32f * tall, 0.24f, 0f, cloth)
        if (m.type == MobType.PILGRIM) box(0f, 0.6f, 0f, 0.16f, 0.5f, 0.26f, 0f, cloth)     // the robe's skirt
        if (sat != 0) { // round your waist; on the bars of their own; or in their lap
            val a = if (m.perch == Riders.BEHIND) 1.42f else if (m.perch == Riders.OWN) 1.16f else 0.62f; val z = if (m.perch == Riders.BENCH) 0.3f else 0.28f; limb(0f, 1.38f, -z, 0.62f, 0.075f, 0.075f, a, cloth); limb(0f, 1.38f, z, 0.62f, 0.075f, 0.075f, a, cloth)
            for (q in intArrayOf(-1, 1)) box(0.64f * sin(a), 1.38f - 0.64f * cos(a), z * q, 0.055f, 0.055f, 0.055f, 0f, skin)
        } else {
        if (m.load != 0) { // both arms round it
            for (q in intArrayOf(-1, 1)) { limb(0f, 1.38f * tall, 0.3f * q, 0.6f, 0.08f, 0.08f, 1.12f, cloth); box(0.55f, 1.12f, 0.27f * q, 0.055f, 0.055f, 0.055f, 0f, skin) }
            when (m.load) { 1 -> { for (q in 0..2) box(0.42f, 1.25f + (if (q == 2) 0.15f else 0f), if (q == 2) 0f else q * 0.17f - 0.085f, 0.46f, 0.085f, 0.085f, 0f, 0x7A5230L); for (q in 0..1) box(0.89f, 1.25f, q * 0.17f - 0.085f, 0.006f, 0.065f, 0.065f, 0f, 0xC8A468L) }
                2 -> { box(0.42f, 1.27f, 0f, 0.17f, 0.13f, 0.21f, 0.1f, 0x8A8A88L); box(0.4f, 1.45f, 0.05f, 0.1f, 0.08f, 0.11f, 0.4f, 0x9A9A96L) }
                else -> { box(0.42f, 1.27f, 0f, 0.15f, 0.12f, 0.34f, 0f, 0x9AA850L); box(0.42f, 1.27f, 0f, 0.16f, 0.13f, 0.05f, 0f, 0x6A5030L) } }
        } else if (m.tool != 0) {
            limb(0f, 1.38f * tall, -0.33f, 0.66f, 0.08f, 0.08f, -sw * 0.8f, cloth)
            // up over the shoulder, and down
            val work = m.rest == 1; val a = if (work) 0.8f + 1.5f * m.attackAnim else 0.25f + sw * 0.5f; limb(0f, 1.38f * tall, 0.33f, 0.66f, 0.08f, 0.08f, a, cloth); val hx = 0.66f * sin(a); val hy = 1.38f * tall - 0.66f * cos(a)
            box(hx, hy, 0.33f, 0.055f, 0.055f, 0.055f, 0f, skin); val u = a - 1.5708f + 0.95f; val cu = cos(u); val su = sin(u); fun on(d: Float, e: Float, hx2: Float, hy2: Float, hz2: Float, c: Long) = box(hx + cu * d - su * e, hy + su * d + cu * e, 0.33f, hx2, hy2, hz2, u, c)
            on(0.2f, 0f, 0.3f, 0.02f, 0.022f, 0x8A6438L)
            when (m.tool) { 1 -> on(0.48f, 0f, 0.05f, 0.11f, 0.055f, 0x9AA0A8L); 2 -> { on(0.44f, -0.09f, 0.085f, 0.09f, 0.018f, 0xB8C0C8L); on(0.44f, 0.02f, 0.04f, 0.04f, 0.03f, 0x7A8088L) }; 3 -> { on(0.48f, 0f, 0.03f, 0.23f, 0.025f, 0x9AA0A8L) }; else -> { on(0.49f, -0.1f, 0.02f, 0.12f, 0.06f, 0x9AA0A8L) } }
        } else {
        limb(0f, 1.38f * tall, -0.33f, 0.66f, 0.08f, 0.08f, -sw * 0.8f, cloth)
        limb(0f, 1.38f * tall, 0.33f, 0.66f, 0.08f, 0.08f, sw * 0.8f - reach, cloth) } }
        val hy = 1.62f * tall
        box(0.02f, hy, 0f, 0.19f, 0.19f, 0.19f, 0f, skin)
        box(0.21f, hy + 0.04f, -0.07f, 0.01f, 0.03f, 0.03f, 0f, if (m.type == MobType.CUTTER) 0xE04A3AL else 0x1A1A20L, if (m.type == MobType.CUTTER) 0.8f else 0f)
        box(0.21f, hy + 0.04f, 0.07f, 0.01f, 0.03f, 0.03f, 0f, if (m.type == MobType.CUTTER) 0xE04A3AL else 0x1A1A20L, if (m.type == MobType.CUTTER) 0.8f else 0f)
        when (m.type) {
            MobType.CUTTER -> { box(-0.04f, hy + 0.07f, 0f, 0.2f, 0.17f, 0.215f, 0f, cloth); box(0.06f, hy + 0.25f, 0f, 0.1f, 0.06f, 0.1f, -0.3f, cloth)
                val a = sw * 0.8f - reach - 0.5f; val hx = 0.66f * sin(a); val hyy = 1.38f - 0.66f * cos(a)
                box(hx + 0.1f, hyy + 0.15f, 0.33f, 0.02f, 0.28f, 0.04f, a - 0.6f, 0xC8C8D0L) }
            MobType.PILGRIM -> { box(-0.04f, hy + 0.06f, 0f, 0.21f, 0.18f, 0.22f, 0f, cloth); box(0.1f, hy + 0.2f, 0f, 0.12f, 0.08f, 0.12f, -0.4f, cloth)
                box(0.35f, 1.0f, 0.4f, 0.03f, 1.0f, 0.03f, 0f, 0x8A6438L) }
            MobType.PEDDLER -> { box(-0.36f, 1.25f, 0f, 0.2f, 0.42f, 0.28f, 0f, 0x8A6438L); box(-0.36f, 1.7f, 0f, 0.16f, 0.06f, 0.24f, 0f, 0x6B4A2BL)
                box(-0.36f, 1.0f, 0.3f, 0.06f, 0.08f, 0.06f, 0f, 0xB0B0B8L); box(-0.12f, hy + 0.2f, 0f, 0.24f, 0.03f, 0.26f, 0f, 0x6A4A2AL); box(-0.02f, hy + 0.27f, 0f, 0.15f, 0.06f, 0.15f, 0f, 0x6A4A2AL) }
            else -> {
                // hair, and a hood for some
                val hair = longArrayOf(0x2A1E14L, 0x6A4A2AL, 0xC8A860L, 0x1A1A1AL, 0x8A8A8AL, 0x8A3A1AL)[(look / 3) % 6]
                if (she) {
                    box(-0.05f, hy + 0.1f, 0f, 0.17f, 0.12f, 0.205f, 0f, hair); box(0.02f, hy + 0.2f, 0f, 0.195f, 0.03f, 0.205f, 0f, hair)
                    when ((look / 17) % 3) { 0 -> { box(-0.17f, hy - 0.12f, 0f, 0.05f, 0.24f, 0.19f, 0f, hair); for (q in intArrayOf(-1, 1)) box(-0.03f, hy - 0.06f, 0.2f * q, 0.12f, 0.16f, 0.025f, 0f, hair) }      // worn long
                        1 -> { box(-0.2f, hy - 0.02f, 0f, 0.05f, 0.1f, 0.07f, 0f, hair); limb(-0.2f, hy - 0.08f, 0f, 0.42f, 0.045f, 0.045f, -0.12f - kotlin.math.abs(sw) * 0.3f, hair); box(-0.24f, hy - 0.5f, 0f, 0.035f, 0.03f, 0.05f, 0f, 0xE05A6AL) }      // in a braid
                        else -> { box(-0.16f, hy + 0.24f, 0f, 0.09f, 0.08f, 0.09f, 0f, hair); for (q in intArrayOf(-1, 1)) box(0.02f, hy - 0.02f, 0.2f * q, 0.05f, 0.1f, 0.02f, 0f, hair) } }      // up, with a pin
                } else if (look % 4 == 0) box(-0.04f, hy + 0.07f, 0f, 0.2f, 0.17f, 0.215f, 0f, cloth)
                else { box(-0.05f, hy + 0.1f, 0f, 0.17f, 0.12f, 0.2f, 0f, hair); box(0.02f, hy + 0.2f, 0f, 0.19f, 0.03f, 0.2f, 0f, hair) }
                val arms = armyOf?.of(m.npc)
                if (arms != null) {      // a soldier: whatever the racks had for them
                    val steel = if (arms.rank >= 3) 0xE0C060L else if (arms.rank >= 1) 0xB8C0C8L else 0x8A8E94L
                    if (arms.ids[2] != 0) { box(-0.01f, hy + 0.13f, 0f, 0.215f, 0.11f, 0.215f, 0f, steel); box(0f, hy + 0.27f, 0f, 0.12f, 0.05f, 0.03f, 0f, 0xB8483AL) }
                    if (arms.ids[1] != 0) { box(0f, 1.14f, 0f, 0.165f, 0.27f, 0.262f, 0f, steel); box(0.17f, 1.12f, 0f, 0.01f, 0.2f, 0.1f, 0f, 0x2F6E9CL) }
                    val b = -sw * 0.8f - 0.35f; if (arms.ids[3] != 0 && sat == 0) box(0.66f * sin(b) + 0.12f, 1.38f - 0.6f * cos(b), -0.4f, 0.24f, 0.28f, 0.035f, 0f, 0x2F6E9CL)
                    val a = sw * 0.8f - reach - 0.4f; val hx = 0.66f * sin(a); val hyy = 1.38f - 0.66f * cos(a)
                    if (arms.ids[0] != 0 && sat == 0) { val c = I.def(arms.ids[0]).color and 0xFFFFFF; when (I.def(arms.ids[0]).wclass) { WClass.SPEAR -> box(hx + 0.08f, hyy + 0.25f, 0.33f, 0.022f, 0.85f, 0.022f, 0f, 0x8A6438L).also { box(hx + 0.08f, hyy + 1.15f, 0.33f, 0.02f, 0.12f, 0.05f, 0f, c) }; WClass.BOW -> { box(hx + 0.1f, hyy + 0.05f, 0.33f, 0.02f, 0.34f, 0.02f, 0f, 0x8A6438L); box(hx + 0.02f, hyy + 0.05f, 0.33f, 0.006f, 0.3f, 0.006f, 0f, 0xE8E4DCL) }; WClass.AXE, WClass.MACE -> { box(hx + 0.1f, hyy + 0.18f, 0.33f, 0.022f, 0.36f, 0.022f, a - 0.6f, 0x8A6438L); box(hx + 0.28f, hyy + 0.42f, 0.33f, 0.11f, 0.09f, 0.05f, a - 0.6f, c) }; else -> box(hx + 0.12f, hyy + 0.18f, 0.33f, 0.02f, 0.34f, 0.045f, a - 0.6f, c) } }
                } else if (m.npc?.following == true && m.perch == 0 && !m.npc!!.wait) { val a = sw * 0.8f - reach - 0.5f; val hx = 0.66f * sin(a); val hyy = 1.38f - 0.66f * cos(a); box(hx + 0.1f, hyy + 0.15f, 0.33f, 0.02f, 0.3f, 0.04f, a - 0.6f, 0xD8D0C8L) }
            }
        }
    }

    private fun hollow(m: Mob) {
        val sw = sin(m.walkPhase * 2f) * 0.5f
        val body = 0x2A2433L; val rag = 0x3E3450L
        limb(0f, 0.95f, -0.11f, 0.95f, 0.07f, 0.07f, sw, body)
        limb(0f, 0.95f, 0.11f, 0.95f, 0.07f, 0.07f, -sw, body)
        box(0f, 1.3f, 0f, 0.12f, 0.36f, 0.2f, 0.1f, rag)
        val reach = m.attackAnim * 1.4f
        limb(0f, 1.62f, -0.27f, 0.95f, 0.055f, 0.055f, -sw * 0.5f - 0.3f - reach, body)
        limb(0f, 1.62f, 0.27f, 0.95f, 0.055f, 0.055f, sw * 0.5f - 0.3f - reach, body)
        box(0.03f, 1.84f, 0f, 0.15f, 0.17f, 0.15f, 0.15f, 0x1A1622L)
        box(0.18f, 1.86f, -0.06f, 0.01f, 0.025f, 0.03f, 0f, 0x9FF4FFL, 1f)
        box(0.18f, 1.86f, 0.06f, 0.01f, 0.025f, 0.03f, 0f, 0x9FF4FFL, 1f)
    }

    private fun crawler(m: Mob) {
        val t = m.walkPhase * 3f
        val body = 0x3A2A2AL
        box(0f, 0.32f, 0f, 0.42f, 0.14f, 0.3f, 0f, body)
        box(0.42f, 0.34f, 0f, 0.16f, 0.12f, 0.2f, 0f, 0x2A1E1EL)
        box(0.58f, 0.38f, -0.08f, 0.01f, 0.03f, 0.03f, 0f, 0xFF4A3AL, 1f)
        box(0.58f, 0.38f, 0.08f, 0.01f, 0.03f, 0.03f, 0f, 0xFF4A3AL, 1f)
        for (i in 0 until 4) for (side in listOf(-1f, 1f)) {
            val fx = 0.3f - i * 0.2f
            val lift = sin(t + i * 1.3f + (if (side > 0) 1.5f else 0f)) * 0.1f
            box(fx, 0.25f + lift, side * 0.5f, 0.04f, 0.04f, 0.24f, 0f, 0x2A1E1EL)
            box(fx, 0.12f + lift * 0.5f, side * 0.72f, 0.04f, 0.13f, 0.04f, 0f, 0x2A1E1EL)
        }
    }

    private fun warden(m: Mob) {
        val sw = sin(m.walkPhase * 1.6f) * 0.45f
        val stone = 0x4A5468L; val dark = 0x2A3040L
        limb(0f, 1.05f, -0.16f, 1.05f, 0.13f, 0.13f, sw, dark)
        limb(0f, 1.05f, 0.16f, 1.05f, 0.13f, 0.13f, -sw, dark)
        box(0f, 1.55f, 0f, 0.24f, 0.5f, 0.36f, 0f, stone)
        box(0.25f, 1.62f, 0f, 0.01f, 0.12f, 0.12f, 0f, 0xC89BFFL, 1f)       // chest rune
        val smash = m.attackAnim * 1.8f
        limb(0f, 1.98f, -0.47f, 1.1f, 0.12f, 0.12f, -sw * 0.6f - smash, stone)
        limb(0f, 1.98f, 0.47f, 1.1f, 0.12f, 0.12f, sw * 0.6f - smash, stone)
        box(0.02f, 2.24f, 0f, 0.18f, 0.16f, 0.18f, 0f, dark)
        box(0.2f, 2.25f, 0f, 0.01f, 0.03f, 0.12f, 0f, 0xC89BFFL, 1f)
    }

    private fun wolf(m: Mob) {
        val sw = sin(m.walkPhase * 2.8f) * 0.6f
        val fur = 0xD8E4F0L
        for ((fx, fz, ph) in listOf(Triple(0.28f, -0.13f, 1f), Triple(0.28f, 0.13f, -1f), Triple(-0.28f, -0.13f, -1f), Triple(-0.28f, 0.13f, 1f))) limb(fx, 0.5f, fz, 0.5f, 0.06f, 0.06f, sw * ph, 0xB8C8D8L)
        box(0f, 0.62f, 0f, 0.42f, 0.17f, 0.18f, 0f, fur)
        box(0.5f, 0.74f, 0f, 0.15f, 0.13f, 0.12f, 0f, fur)
        box(0.66f, 0.7f, 0f, 0.07f, 0.06f, 0.07f, 0f, 0xA8B8C8L)
        box(0.55f, 0.9f, -0.07f, 0.03f, 0.06f, 0.03f, 0f, fur)
        box(0.55f, 0.9f, 0.07f, 0.03f, 0.06f, 0.03f, 0f, fur)
        box(0.64f, 0.78f, -0.06f, 0.01f, 0.02f, 0.02f, 0f, 0x6AC8FFL, 1f)
        box(0.64f, 0.78f, 0.06f, 0.01f, 0.02f, 0.02f, 0f, 0x6AC8FFL, 1f)
        box(-0.5f, 0.7f, 0f, 0.18f, 0.04f, 0.04f, -0.5f + sw * 0.2f, fur)
    }

    private fun quad(m: Mob, legLen: Float, fx: Float, fz: Float, legW: Float, legCol: Long, rate: Float = 2.6f, amp: Float = 0.6f) {
        val sw = sin(m.walkPhase * rate) * amp
        for ((x, z, ph) in listOf(Triple(fx, -fz, 1f), Triple(fx, fz, -1f), Triple(-fx, -fz, -1f), Triple(-fx, fz, 1f))) limb(x, legLen, z, legLen, legW, legW, sw * ph, legCol)
    }

    private fun hare(m: Mob) {
        val hop = abs(sin(m.walkPhase * 3f)) * 0.15f
        val fur = 0xA89070L
        box(0f, 0.22f + hop, 0f, 0.2f, 0.12f, 0.12f, 0f, fur)
        box(0.2f, 0.33f + hop, 0f, 0.08f, 0.08f, 0.08f, 0f, fur)
        box(0.17f, 0.48f + hop, -0.04f, 0.02f, 0.1f, 0.025f, -0.2f, 0xC8B090L)
        box(0.17f, 0.48f + hop, 0.04f, 0.02f, 0.1f, 0.025f, -0.2f, 0xC8B090L)
        box(-0.21f, 0.26f + hop, 0f, 0.04f, 0.04f, 0.04f, 0f, 0xF0E8E0L)
        box(0.1f, 0.06f + hop * 0.5f, -0.07f, 0.06f, 0.06f, 0.03f, 0f, fur); box(0.1f, 0.06f + hop * 0.5f, 0.07f, 0.06f, 0.06f, 0.03f, 0f, fur)
        box(-0.12f, 0.08f, -0.08f, 0.09f, 0.07f, 0.04f, 0f, fur); box(-0.12f, 0.08f, 0.08f, 0.09f, 0.07f, 0.04f, 0f, fur)
        box(0.28f, 0.36f + hop, -0.04f, 0.005f, 0.015f, 0.015f, 0f, 0x101010L); box(0.28f, 0.36f + hop, 0.04f, 0.005f, 0.015f, 0.015f, 0f, 0x101010L)
    }

    private fun boar(m: Mob) {
        val hide = 0x4A3A30L
        quad(m, 0.42f, 0.25f, 0.15f, 0.06f, 0x3A2E26L, 3f)
        box(0f, 0.55f, 0f, 0.42f, 0.18f, 0.2f, 0f, hide)
        box(-0.05f, 0.74f, 0f, 0.36f, 0.04f, 0.05f, 0f, 0x2A201AL)        // bristles
        box(0.45f, 0.5f, 0f, 0.14f, 0.13f, 0.14f, 0f, hide)
        box(0.6f, 0.45f, 0f, 0.05f, 0.07f, 0.08f, 0f, 0x8A6A5AL)
        box(0.58f, 0.4f, -0.1f, 0.03f, 0.06f, 0.015f, 0.6f, 0xE8DCC0L); box(0.58f, 0.4f, 0.1f, 0.03f, 0.06f, 0.015f, 0.6f, 0xE8DCC0L)
        box(0.55f, 0.58f, -0.07f, 0.005f, 0.02f, 0.02f, 0f, if (m.aggro) 0xFF3A2AL else 0x101010L, if (m.aggro) 1f else 0f)
        box(0.55f, 0.58f, 0.07f, 0.005f, 0.02f, 0.02f, 0f, if (m.aggro) 0xFF3A2AL else 0x101010L, if (m.aggro) 1f else 0f)
    }

    private fun fowl(m: Mob) {
        val sw = sin(m.walkPhase * 4f) * 0.6f
        val body = 0x5A5068L
        limb(0f, 0.25f, -0.06f, 0.25f, 0.02f, 0.02f, sw, 0xD8A040L); limb(0f, 0.25f, 0.06f, 0.25f, 0.02f, 0.02f, -sw, 0xD8A040L)
        box(0f, 0.35f, 0f, 0.17f, 0.12f, 0.12f, 0f, body)
        box(-0.2f, 0.43f, 0f, 0.06f, 0.1f, 0.08f, -0.6f, 0x3A3448L)      // tail
        box(0.15f, 0.52f, 0f, 0.07f, 0.07f, 0.06f, 0f, body)
        box(0.24f, 0.5f, 0f, 0.04f, 0.02f, 0.02f, 0f, 0xE8B040L)
        box(0.15f, 0.61f, 0f, 0.04f, 0.03f, 0.015f, 0f, 0xD04040L)        // comb
        box(0.2f, 0.54f, -0.05f, 0.005f, 0.012f, 0.012f, 0f, 0x101010L); box(0.2f, 0.54f, 0.05f, 0.005f, 0.012f, 0.012f, 0f, 0x101010L)
    }

    private fun bear(m: Mob) {
        val fur = 0x5A4A42L
        quad(m, 0.55f, 0.35f, 0.24f, 0.11f, 0x4A3C34L, 2f, 0.5f)
        box(0f, 0.85f, 0f, 0.6f, 0.33f, 0.36f, 0f, fur)
        box(-0.05f, 1.15f, 0f, 0.35f, 0.08f, 0.3f, 0f, 0x6A5A50L)        // ashen hump
        box(0.65f, 0.95f, 0f, 0.22f, 0.21f, 0.22f, 0f, fur)
        box(0.86f, 0.88f, 0f, 0.08f, 0.09f, 0.1f, 0f, 0x8A7A6AL)
        box(0.6f, 1.18f, -0.15f, 0.05f, 0.05f, 0.04f, 0f, fur); box(0.6f, 1.18f, 0.15f, 0.05f, 0.05f, 0.04f, 0f, fur)
        box(0.86f, 1.02f, -0.09f, 0.005f, 0.02f, 0.02f, 0f, if (m.aggro) 0xFF6A2AL else 0x101010L, if (m.aggro) 1f else 0f)
        box(0.86f, 1.02f, 0.09f, 0.005f, 0.02f, 0.02f, 0f, if (m.aggro) 0xFF6A2AL else 0x101010L, if (m.aggro) 1f else 0f)
    }

    private fun elk(m: Mob) {
        val hide = 0x8A8478L
        quad(m, 0.85f, 0.32f, 0.16f, 0.06f, 0x5A564EL, 2.4f, 0.55f)
        box(0f, 1.05f, 0f, 0.5f, 0.22f, 0.22f, 0f, hide)
        box(0.42f, 1.3f, 0f, 0.1f, 0.25f, 0.1f, -0.5f, hide)              // neck
        box(0.62f, 1.5f, 0f, 0.17f, 0.1f, 0.1f, 0f, hide)
        for (side in listOf(-1f, 1f)) {
            box(0.55f, 1.75f, side * 0.15f, 0.025f, 0.18f, 0.025f, -0.3f, 0xD8CCB0L)
            box(0.5f, 1.88f, side * 0.28f, 0.12f, 0.02f, 0.025f, 0f, 0xD8CCB0L)
            box(0.65f, 1.85f, side * 0.25f, 0.02f, 0.07f, 0.02f, 0f, 0xD8CCB0L)
        }
        box(0.75f, 1.55f, -0.07f, 0.005f, 0.02f, 0.02f, 0f, 0x101010L); box(0.75f, 1.55f, 0.07f, 0.005f, 0.02f, 0.02f, 0f, 0x101010L)
        box(-0.5f, 1.12f, 0f, 0.04f, 0.07f, 0.04f, 0f, 0xE8E0D0L)
    }

    private fun skink(m: Mob) {
        val t = m.walkPhase * 4f
        val scale = 0xC8A060L
        box(0f, 0.14f, 0f, 0.26f, 0.07f, 0.1f, 0f, scale)
        box(0.3f, 0.15f, 0f, 0.09f, 0.06f, 0.07f, 0f, 0xB89050L)
        box(-0.38f, 0.12f, sin(t) * 0.05f, 0.16f, 0.03f, 0.03f, 0f, scale)
        for ((x, z) in listOf(0.15f to -0.13f, 0.15f to 0.13f, -0.15f to -0.13f, -0.15f to 0.13f)) box(x + sin(t + x * 10) * 0.03f, 0.06f, z, 0.03f, 0.05f, 0.05f, 0f, 0xA88040L)
        box(0.38f, 0.18f, -0.05f, 0.005f, 0.012f, 0.012f, 0f, 0x101010L); box(0.38f, 0.18f, 0.05f, 0.005f, 0.012f, 0.012f, 0f, 0x101010L)
        box(-0.05f, 0.21f, 0f, 0.2f, 0.01f, 0.03f, 0f, 0x8A5A30L)
    }

    private fun toad(m: Mob) {
        val hop = abs(sin(m.walkPhase * 2.5f)) * 0.12f
        val skin = 0x4A6A3AL
        box(0f, 0.16f + hop, 0f, 0.2f, 0.12f, 0.2f, 0f, skin)
        box(0.06f, 0.26f + hop, 0f, 0.1f, 0.03f, 0.16f, 0f, 0x6A8A4AL)
        box(0.12f, 0.3f + hop, -0.1f, 0.04f, 0.04f, 0.04f, 0f, 0xE8D040L); box(0.12f, 0.3f + hop, 0.1f, 0.04f, 0.04f, 0.04f, 0f, 0xE8D040L)
        box(0.15f, 0.31f + hop, -0.1f, 0.01f, 0.02f, 0.02f, 0f, 0x101010L); box(0.15f, 0.31f + hop, 0.1f, 0.01f, 0.02f, 0.02f, 0f, 0x101010L)
        box(-0.1f, 0.05f, -0.2f, 0.12f, 0.05f, 0.05f, 0f, skin); box(-0.1f, 0.05f, 0.2f, 0.12f, 0.05f, 0.05f, 0f, skin)
        box(0.13f, 0.05f, -0.15f, 0.05f, 0.05f, 0.04f, 0f, skin); box(0.13f, 0.05f, 0.15f, 0.05f, 0.05f, 0.04f, 0f, skin)
        if (sin(m.hoverPhase + System.nanoTime() / 4e8f) > 0.9f) box(0.15f, 0.1f + hop, 0f, 0.05f, 0.05f, 0.08f, 0f, 0x8AAA6AL)  // throat sac
    }

    private fun ram(m: Mob) {
        val wool = 0xE0D8C8L
        quad(m, 0.36f, 0.28f, 0.12f, 0.05f, 0x3A3028L, 2.8f)
        box(0f, 0.62f, 0f, 0.42f, 0.24f, 0.26f, 0f, wool)
        box(0.45f, 0.68f, 0f, 0.13f, 0.13f, 0.12f, 0f, 0x4A3A30L)
        for (side in listOf(-1f, 1f)) { box(0.42f, 0.8f, side * 0.14f, 0.07f, 0.07f, 0.04f, 0.4f, 0xB8A888L); box(0.48f, 0.7f, side * 0.18f, 0.05f, 0.06f, 0.03f, -0.4f, 0xB8A888L) }
        box(0.58f, 0.72f, -0.06f, 0.005f, 0.015f, 0.015f, 0f, 0x101010L); box(0.58f, 0.72f, 0.06f, 0.005f, 0.015f, 0.015f, 0f, 0x101010L)
    }

    private fun crab(m: Mob) {
        val t = m.walkPhase * 5f
        val shell = 0xC8503AL
        box(0f, 0.14f, 0f, 0.16f, 0.07f, 0.22f, 0f, shell)
        for (k in -1..1) for (side in listOf(-1f, 1f)) box(k * 0.08f, 0.06f, side * (0.26f + sin(t + k) * 0.02f), 0.02f, 0.05f, 0.06f, 0f, 0xA8402AL)
        for (side in listOf(-1f, 1f)) { box(0.2f, 0.16f, side * 0.18f, 0.08f, 0.05f, 0.05f, 0f, shell); box(0.28f, 0.17f + (if (m.aggro) sin(t * 2f) * 0.03f else 0f), side * 0.2f, 0.05f, 0.04f, 0.04f, 0f, 0xE06A4AL) }
        box(0.14f, 0.24f, -0.05f, 0.015f, 0.03f, 0.015f, 0f, 0x101010L); box(0.14f, 0.24f, 0.05f, 0.015f, 0.03f, 0.015f, 0f, 0x101010L)
    }

    private fun owl(m: Mob) {
        val t = System.nanoTime() / 1e9f + m.hoverPhase
        val flap = sin(t * 10f) * 0.6f
        val body = 0x6A5A48L
        box(0f, 0.2f, 0f, 0.13f, 0.17f, 0.13f, 0f, body)
        box(0.05f, 0.42f, 0f, 0.12f, 0.1f, 0.12f, 0f, 0x7A6A58L)
        box(0.16f, 0.44f, -0.05f, 0.01f, 0.035f, 0.035f, 0f, 0xF0C040L, 0.6f); box(0.16f, 0.44f, 0.05f, 0.01f, 0.035f, 0.035f, 0f, 0xF0C040L, 0.6f)
        box(0.17f, 0.4f, 0f, 0.02f, 0.02f, 0.015f, 0f, 0x3A3028L)
        for (side in listOf(-1f, 1f)) box(-0.02f, 0.28f + flap * 0.12f * side * side, side * 0.28f, 0.1f, 0.02f, 0.18f, side * flap * 0.4f, 0x5A4A3AL)
    }

    private fun newt(m: Mob) {
        val t = m.walkPhase * 5f
        val skin = 0x2A2228L
        box(0f, 0.08f, 0f, 0.2f, 0.05f, 0.07f, 0f, skin)
        box(0.24f, 0.09f, 0f, 0.07f, 0.04f, 0.05f, 0f, skin)
        box(-0.3f, 0.07f, sin(t) * 0.05f, 0.14f, 0.025f, 0.025f, 0f, skin)
        val wl = light; light = 1f
        for (k in 0 until 4) box(0.15f - k * 0.1f, 0.135f, 0f, 0.03f, 0.01f, 0.03f, 0f, 0xFF7A30L, 1f)
        light = wl
        for ((x, z) in listOf(0.12f to -0.1f, 0.12f to 0.1f, -0.12f to -0.1f, -0.12f to 0.1f)) box(x + sin(t + x * 10) * 0.02f, 0.03f, z, 0.025f, 0.03f, 0.04f, 0f, skin)
    }

    private fun shambler(m: Mob) {
        val sw = sin(m.walkPhase * 1.8f) * min(0.5f, sqrt(m.vx * m.vx + m.vz * m.vz) * 0.25f)
        val stalk = 0xD8D0C0L; val cap = 0x6A3A7AL
        limb(0f, 0.6f, -0.14f, 0.6f, 0.08f, 0.08f, sw, stalk); limb(0f, 0.6f, 0.14f, 0.6f, 0.08f, 0.08f, -sw, stalk)
        box(0f, 0.95f, 0f, 0.18f, 0.35f, 0.2f, 0f, stalk)
        limb(0f, 1.15f, -0.3f, 0.6f, 0.06f, 0.06f, -sw - m.attackAnim * 1.2f, stalk); limb(0f, 1.15f, 0.3f, 0.6f, 0.06f, 0.06f, sw - m.attackAnim * 1.2f, stalk)
        box(0f, 1.45f, 0f, 0.42f, 0.14f, 0.42f, 0f, cap)
        box(0f, 1.6f, 0f, 0.28f, 0.06f, 0.28f, 0f, cap)
        val wl = light; light = 1f
        for (k in 0 until 5) { val a = k * 1.256f; box(cos(a) * 0.3f, 1.5f, sin(a) * 0.3f, 0.03f, 0.02f, 0.03f, 0f, 0xC0FF8AL, 0.8f) }
        box(0.2f, 1.2f, -0.06f, 0.005f, 0.02f, 0.02f, 0f, if (m.aggro) 0xFF6A6AL else 0xC0FF8AL, 1f); box(0.2f, 1.2f, 0.06f, 0.005f, 0.02f, 0.02f, 0f, if (m.aggro) 0xFF6A6AL else 0xC0FF8AL, 1f)
        light = wl
    }

    private fun hound(m: Mob) {
        val hide = 0x2A2222L
        quad(m, 0.36f, 0.28f, 0.1f, 0.05f, 0x1A1616L, 3.5f)
        box(0f, 0.55f, 0f, 0.36f, 0.14f, 0.14f, 0f, hide)
        box(0.42f, 0.62f, 0f, 0.14f, 0.12f, 0.11f, 0f, hide)
        box(0.58f, 0.58f, 0f, 0.07f, 0.05f, 0.06f, 0f, 0x1A1414L)
        box(0.4f, 0.78f, -0.07f, 0.03f, 0.06f, 0.025f, 0f, hide); box(0.4f, 0.78f, 0.07f, 0.03f, 0.06f, 0.025f, 0f, hide)
        val wl = light; light = 1f
        box(0.55f, 0.66f, -0.055f, 0.005f, 0.02f, 0.02f, 0f, 0xFF7A20L, 1f); box(0.55f, 0.66f, 0.055f, 0.005f, 0.02f, 0.02f, 0f, 0xFF7A20L, 1f)
        for (k in 0 until 4) box(0.25f - k * 0.16f, 0.7f, 0f, 0.05f, 0.03f, 0.03f, 0f, 0xFF5A1AL, 0.9f)
        box(-0.45f, 0.62f, 0f, 0.14f, 0.03f, 0.03f, 0.5f, 0xFF5A1AL, 0.8f)
        light = wl
    }

    private fun fox(m: Mob) {
        val fur = 0xD8743AL
        quad(m, 0.3f, 0.2f, 0.1f, 0.04f, 0x3A2A22L, 3.2f)
        box(0f, 0.4f, 0f, 0.28f, 0.11f, 0.11f, 0f, fur)
        box(0.32f, 0.47f, 0f, 0.1f, 0.09f, 0.09f, 0f, fur)
        box(0.45f, 0.43f, 0f, 0.06f, 0.04f, 0.04f, 0f, 0xE8E0D0L)
        box(0.3f, 0.6f, -0.05f, 0.025f, 0.05f, 0.025f, 0f, fur); box(0.3f, 0.6f, 0.05f, 0.025f, 0.05f, 0.025f, 0f, fur)
        box(-0.42f, 0.45f, 0f, 0.18f, 0.07f, 0.07f, 0.35f, fur)
        box(-0.58f, 0.52f, 0f, 0.05f, 0.05f, 0.05f, 0f, 0xF0E8E0L)
        box(0.42f, 0.5f, -0.045f, 0.005f, 0.014f, 0.014f, 0f, 0x101010L); box(0.42f, 0.5f, 0.045f, 0.005f, 0.014f, 0.014f, 0f, 0x101010L)
    }

    private fun fish(m: Mob) {
        val col = longArrayOf(0xB8C8D8L, 0xD8A060L, 0x8AA870L)[m.id % 3]
        val wag = sin(m.walkPhase * 2f) * 0.5f
        box(0f, 0.12f, 0f, 0.2f, 0.07f, 0.05f, 0f, col)
        box(0.18f, 0.13f, 0f, 0.06f, 0.05f, 0.04f, 0f, col)
        box(-0.24f, 0.12f, 0f, 0.07f, 0.06f, 0.012f, wag, shadeL(col, 0.75f))
        box(0f, 0.21f, 0f, 0.08f, 0.03f, 0.01f, 0f, shadeL(col, 0.8f))
        box(0.2f, 0.15f, -0.035f, 0.01f, 0.012f, 0.012f, 0f, 0x101010L); box(0.2f, 0.15f, 0.035f, 0.01f, 0.012f, 0.012f, 0f, 0x101010L)
    }

    private fun turtle(m: Mob) {
        quad(m, 0.1f, 0.18f, 0.16f, 0.05f, 0x5A7A3AL, 2f, 0.5f)
        box(0f, 0.2f, 0f, 0.3f, 0.1f, 0.26f, 0f, 0x4A6A2AL)
        box(0f, 0.28f, 0f, 0.22f, 0.06f, 0.18f, 0f, 0x6A8A3AL)
        box(0.36f, 0.16f, 0f, 0.09f, 0.06f, 0.07f, 0f, 0x7A9A4AL)
        box(0.42f, 0.19f, -0.04f, 0.01f, 0.012f, 0.012f, 0f, 0x101010L); box(0.42f, 0.19f, 0.04f, 0.01f, 0.012f, 0.012f, 0f, 0x101010L)
    }

    private fun heron(m: Mob) {
        val sw = sin(m.walkPhase * 2.4f) * 0.4f
        limb(0f, 0.55f, -0.06f, 0.55f, 0.02f, 0.02f, sw, 0x9A8A5AL); limb(0f, 0.55f, 0.06f, 0.55f, 0.02f, 0.02f, -sw, 0x9A8A5AL)
        box(0f, 0.72f, 0f, 0.22f, 0.13f, 0.12f, 0f, 0x9AA8B8L)
        box(-0.24f, 0.7f, 0f, 0.1f, 0.05f, 0.1f, 0f, 0x6A7888L)
        box(0.2f, 0.92f, 0f, 0.04f, 0.18f, 0.04f, 0.3f, 0xC8D0D8L)
        box(0.28f, 1.08f, 0f, 0.07f, 0.06f, 0.06f, 0f, 0xC8D0D8L)
        box(0.42f, 1.07f, 0f, 0.1f, 0.015f, 0.015f, 0f, 0xD8B040L)
        box(0.32f, 1.11f, 0f, 0.06f, 0.012f, 0.065f, 0f, 0x2A2A30L)
    }

    /** A tall, slate-feathered runner with a swept coral crest. Tame ones wear a saddle blanket. */
    private fun strider(m: Mob, saddle: Boolean) {
        val sp = min(1f, sqrt(m.vx * m.vx + m.vz * m.vz) * 0.14f); val sw = sin(m.walkPhase * 2.2f) * 0.85f * sp; val bob = kotlin.math.abs(cos(m.walkPhase * 2.2f)) * 0.06f * sp
        val slate = 0x4E6A7CL; val dark = 0x36495AL; val cream = 0xE6D8BCL; val coral = 0xE0705AL; val shin = 0xB89A6AL
        limb(0f, 0.95f, -0.16f, 0.5f, 0.09f, 0.08f, sw * 0.7f, slate); limb(0f, 0.95f, 0.16f, 0.5f, 0.09f, 0.08f, -sw * 0.7f, slate)
        limb(0.25f * sin(sw), 0.5f, -0.16f, 0.5f, 0.035f, 0.035f, sw * 1.1f - 0.12f, shin); limb(-0.25f * sin(sw), 0.5f, 0.16f, 0.5f, 0.035f, 0.035f, -sw * 1.1f - 0.12f, shin)
        box(0.1f + 0.5f * sin(sw), 0.03f, -0.16f, 0.13f, 0.03f, 0.08f, 0f, shin); box(0.1f - 0.5f * sin(sw), 0.03f, 0.16f, 0.13f, 0.03f, 0.08f, 0f, shin)
        box(0f, 1.12f + bob, 0f, 0.42f, 0.24f, 0.25f, 0.08f, slate); box(0.18f, 1.06f + bob, 0f, 0.26f, 0.2f, 0.22f, 0f, cream)
        box(-0.08f, 1.16f + bob, -0.27f, 0.32f, 0.16f, 0.05f, 0.15f, dark); box(-0.08f, 1.16f + bob, 0.27f, 0.32f, 0.16f, 0.05f, 0.15f, dark)
        for (k in -1..1) box(-0.56f, 1.24f + bob + kotlin.math.abs(k) * -0.04f, k * 0.12f, 0.22f, 0.03f, 0.05f, -0.35f, if (k == 0) coral else dark)
        box(0.46f, 1.45f + bob, 0f, 0.08f, 0.3f, 0.08f, -0.3f, slate); box(0.56f, 1.74f + bob, 0f, 0.07f, 0.2f, 0.07f, -0.1f, slate)
        box(0.64f, 1.96f + bob, 0f, 0.14f, 0.1f, 0.095f, 0f, slate); box(0.82f, 1.93f + bob, 0f, 0.1f, 0.035f, 0.045f, -0.15f, 0x2E2A26L)
        box(0.68f, 1.98f + bob, -0.1f, 0.025f, 0.028f, 0.01f, 0f, 0xF4E090L, 0.4f); box(0.68f, 1.98f + bob, 0.1f, 0.025f, 0.028f, 0.01f, 0f, 0xF4E090L, 0.4f)
        for (k in 0 until 3) box(0.5f - k * 0.09f, 2.08f + bob + k * 0.03f, 0f, 0.12f, 0.022f, 0.025f, -0.5f - k * 0.15f, coral)
        if (saddle) { box(-0.04f, 1.37f + bob, 0f, 0.2f, 0.03f, 0.27f, 0f, 0x8A3A4AL); box(-0.04f, 1.2f + bob, 0f, 0.12f, 0.16f, 0.3f, 0f, 0x6A2A38L); box(-0.2f, 1.44f + bob, 0f, 0.03f, 0.06f, 0.12f, 0f, 0xC8A850L) }
    }

    private fun raven(m: Mob) {
        val flap = sin((System.nanoTime() / 1e9f + m.hoverPhase) * 9f); val ink = 0x1E2028L
        box(0f, 0.25f, 0f, 0.2f, 0.09f, 0.09f, 0.15f, ink); box(-0.26f, 0.24f, 0f, 0.1f, 0.02f, 0.07f, 0f, 0x16181EL)
        box(0.21f, 0.35f, 0f, 0.08f, 0.075f, 0.07f, 0f, 0x262832L); box(0.33f, 0.33f, 0f, 0.07f, 0.02f, 0.025f, -0.1f, 0x3A3A40L)
        box(0.25f, 0.38f, -0.07f, 0.012f, 0.015f, 0.008f, 0f, 0xF0F0FFL, 0.8f); box(0.25f, 0.38f, 0.07f, 0.012f, 0.015f, 0.008f, 0f, 0xF0F0FFL, 0.8f)
        for (side in listOf(-1f, 1f)) { box(-0.02f, 0.3f + flap * 0.09f, side * 0.2f, 0.13f, 0.015f, 0.13f, 0f, ink); box(-0.05f, 0.3f + flap * 0.24f, side * 0.42f, 0.1f, 0.012f, 0.12f, 0f, 0x16181EL) }
        box(0.36f, 0.27f, 0f, 0.05f, 0.035f, 0.07f, 0.2f, 0xF0E8D0L, 0.35f)      // the letter
    }

    private fun otter(m: Mob) {
        val fur = longArrayOf(0x5A4030L, 0x6A4A34L, 0x4A3A30L)[m.id % 3]; val pale = 0xC8AE8CL; val t = System.nanoTime() / 1e9f
        val sit = m.tame && m.sitting && !m.inWater; val swim = m.inWater && !m.onGround
        val run = min(1f, sqrt(m.vx * m.vx + m.vz * m.vz) * 0.4f); val lope = sin(m.walkPhase * 2.6f) * 0.05f * run
        if (sit) {
            box(-0.06f, 0.2f, 0f, 0.09f, 0.2f, 0.09f, 0.12f, fur); box(0.03f, 0.22f, 0f, 0.03f, 0.15f, 0.06f, 0.12f, pale)
            box(0.0f, 0.46f, 0f, 0.09f, 0.07f, 0.075f, 0f, fur); box(0.1f, 0.44f, 0f, 0.04f, 0.035f, 0.05f, 0f, pale); box(0.145f, 0.455f, 0f, 0.01f, 0.014f, 0.016f, 0f, 0x1A1210L)
            for (z in listOf(-0.05f, 0.05f)) { box(0.08f, 0.28f + sin(t * 3f) * 0.01f, z, 0.05f, 0.022f, 0.022f, 0.3f, fur); box(0.085f, 0.49f, z * 0.9f, 0.006f, 0.014f, 0.014f, 0f, 0x101010L); box(-0.03f, 0.52f, z * 1.4f, 0.015f, 0.018f, 0.012f, 0f, fur); box(0.04f, 0.03f, z * 1.4f, 0.06f, 0.025f, 0.03f, 0f, fur) }
            box(-0.25f, 0.05f, 0f, 0.17f, 0.03f, 0.04f, 0.1f, fur)
        } else {
            val y = if (swim) 0.2f else 0.17f
            if (!swim) for ((x, z, p) in listOf(Triple(0.17f, -0.07f, 0f), Triple(0.17f, 0.07f, 0.5f), Triple(-0.17f, -0.07f, 3.1f), Triple(-0.17f, 0.07f, 3.6f))) limb(x, 0.12f, z, 0.12f, 0.028f, 0.03f, sin(m.walkPhase * 2.6f + p) * 0.8f * run, fur)
            box(0.12f, y + lope, 0f, 0.14f, 0.075f, 0.08f, 0.08f, fur); box(-0.12f, y - lope * 0.6f + 0.01f, 0f, 0.15f, 0.08f, 0.085f, -0.06f, fur)
            box(0.16f, y - 0.05f + lope, 0f, 0.12f, 0.03f, 0.06f, 0f, pale)
            box(0.32f, y + 0.07f + lope, 0f, 0.085f, 0.06f, 0.07f, 0f, fur); box(0.41f, y + 0.05f + lope, 0f, 0.035f, 0.032f, 0.05f, 0f, pale); box(0.45f, y + 0.065f + lope, 0f, 0.01f, 0.013f, 0.016f, 0f, 0x1A1210L)
            for (z in listOf(-0.05f, 0.05f)) { box(0.395f, y + 0.1f + lope, z * 0.9f, 0.006f, 0.013f, 0.013f, 0f, 0x101010L); box(0.28f, y + 0.13f + lope, z * 1.3f, 0.015f, 0.016f, 0.012f, 0f, fur) }
            val w = sin(t * (if (swim) 6f else 2.5f) + m.id) * 0.05f
            box(-0.38f, y + (if (swim) 0f else -0.03f), w, 0.15f, 0.028f, 0.04f, 0.12f, fur)
        }
        if (m.tame) box(if (sit) -0.03f else 0.23f, if (sit) 0.385f else 0.21f + lope, 0f, 0.02f, 0.028f, 0.082f, 0f, 0x3A7AC0L)
    }

    private fun cat(m: Mob) {
        val fur = longArrayOf(0x8A7A6AL, 0x2A2A2AL, 0xD8904AL, 0xC8C0B0L)[m.id % 4]
        val sit = m.tame && (m.sitting || m.perch > 0 && m.hop <= 0f)
        if (!sit) quad(m, 0.17f, 0.15f, 0.07f, 0.03f, shadeL(fur, 0.8f), 3.4f) else { box(0.12f, 0.08f, -0.05f, 0.03f, 0.08f, 0.03f, 0f, fur); box(0.12f, 0.08f, 0.05f, 0.03f, 0.08f, 0.03f, 0f, fur) }
        val by = if (sit) 0.18f else 0.26f
        box(if (sit) -0.04f else 0f, by, 0f, 0.2f, 0.08f, 0.08f, if (sit) 0.5f else 0f, fur)
        box(0.24f, by + 0.1f, 0f, 0.08f, 0.07f, 0.07f, 0f, fur)
        box(0.25f, by + 0.19f, -0.045f, 0.02f, 0.04f, 0.02f, 0f, fur); box(0.25f, by + 0.19f, 0.045f, 0.02f, 0.04f, 0.02f, 0f, fur)
        box(0.32f, by + 0.12f, -0.035f, 0.005f, 0.014f, 0.014f, 0f, 0x9ADA4AL); box(0.32f, by + 0.12f, 0.035f, 0.005f, 0.014f, 0.014f, 0f, 0x9ADA4AL)
        box(-0.28f, by + 0.12f + sin(System.nanoTime() / 1e9f * 2f + m.id) * 0.03f, 0f, 0.02f, 0.14f, 0.02f, -0.6f, fur)
        if (m.tame) box(0.18f, by + 0.04f, 0f, 0.02f, 0.03f, 0.085f, 0f, 0xC03A3AL)
    }

    private fun dog(m: Mob) {
        val fur = longArrayOf(0x8A6A4AL, 0x5A4A3AL, 0xC8B090L, 0x3A3A3AL)[m.id % 4]
        val sit = m.tame && (m.sitting || m.perch > 0)
        if (!sit) quad(m, 0.28f, 0.22f, 0.1f, 0.045f, shadeL(fur, 0.8f), 3f) else { box(0.18f, 0.14f, -0.07f, 0.04f, 0.14f, 0.04f, 0f, fur); box(0.18f, 0.14f, 0.07f, 0.04f, 0.14f, 0.04f, 0f, fur) }
        val by = if (sit) 0.32f else 0.42f
        box(if (sit) -0.05f else 0f, by, 0f, 0.3f, 0.12f, 0.12f, if (sit) 0.45f else 0f, fur)
        box(0.36f, by + 0.13f, 0f, 0.12f, 0.1f, 0.1f, 0f, fur)
        box(0.5f, by + 0.09f, 0f, 0.07f, 0.05f, 0.06f, 0f, shadeL(fur, 1.15f))
        box(0.57f, by + 0.12f, 0f, 0.02f, 0.02f, 0.025f, 0f, 0x101010L)
        box(0.33f, by + 0.24f, -0.07f, 0.03f, 0.06f, 0.025f, 0f, shadeL(fur, 0.8f)); box(0.33f, by + 0.24f, 0.07f, 0.03f, 0.06f, 0.025f, 0f, shadeL(fur, 0.8f))
        box(0.46f, by + 0.17f, -0.05f, 0.005f, 0.015f, 0.015f, 0f, 0x101010L); box(0.46f, by + 0.17f, 0.05f, 0.005f, 0.015f, 0.015f, 0f, 0x101010L)
        box(-0.36f, by + 0.1f, 0f, 0.03f, 0.13f, 0.03f, -0.7f + (if (m.tame) sin(System.nanoTime() / 1e9f * 8f + m.id) * 0.4f else 0f), fur)
        if (m.tame) box(0.26f, by + 0.06f, 0f, 0.025f, 0.035f, 0.12f, 0f, 0xC03A3AL)
    }

    private fun shadeL(c: Long, k: Float): Long {
        val r = (((c shr 16) and 255) * k).toInt().coerceIn(0, 255); val g = (((c shr 8) and 255) * k).toInt().coerceIn(0, 255); val b = ((c and 255) * k).toInt().coerceIn(0, 255)
        return ((r shl 16) or (g shl 8) or b).toLong()
    }

    private fun moth(g: Game, m: Mob) {
        val t = System.nanoTime() / 1e9f + m.hoverPhase
        val flap = sin(t * 18f) * 0.7f
        val l = light; light = max(light, 0.6f)
        box(0f, 0.2f, 0f, 0.12f, 0.05f, 0.05f, 0f, 0x8A7A6AL)
        val wr = 0.2f
        // wings rise and fall as two plates either side
        box(0.02f, 0.2f + sin(flap) * 0.1f, -wr, 0.12f, 0.01f, 0.18f, 0f, 0xD8C8A0L)
        box(0.02f, 0.2f + sin(flap) * 0.1f, wr, 0.12f, 0.01f, 0.18f, 0f, 0xD8C8A0L)
        box(-0.1f, 0.2f, 0f, 0.04f, 0.04f, 0.04f, 0f, 0xFFE080L, 1f)      // the lantern glow on its tail
        light = l
        if (sin(t * 5f) > 0.97f && g.particles.size < 500) g.particles.add(Particle(m.x, m.y + 0.2f, m.z, 0f, -0.3f, 0f, 0.9f, 0xFFFFE080.toInt(), 0.04f, 0.2f, true))
    }

    private fun wisp(g: Game, m: Mob) {
        val t = System.nanoTime() / 1e9f + m.hoverPhase
        val l = light; light = 1f
        box(0f, 0.2f, 0f, 0.1f, 0.1f, 0.1f, t * 2f, 0xFFF0A0L, 1f)
        box(0f, 0.2f, 0f, 0.05f, 0.16f, 0.05f, t * 3f, 0xFFFFFFL, 1f)
        light = l
        if (abs(sin(t * 7f)) > 0.9f && g.particles.size < 500) g.particles.add(Particle(m.x, m.y + 0.2f, m.z, 0f, 0.4f, 0f, 0.8f, 0xFFFFF0A0.toInt(), 0.05f, -0.2f, true))
    }
}
