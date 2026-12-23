package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.StarKind
import com.spyderrex.sigilwild.engine.WorldKind
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** What hangs over another world right now: the colors of its air, its sun, and whatever else is up there. Worked out once a frame, for whoever paints it. */
class Heavens(g: Game, val p: Planet) {
    val sys = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(p.id), Cosmos.sxOf(p.id), Cosmos.syOf(p.id))!!
    private val dl = g.daylight
    private val a = g.time * 6.2832f
    val sun = norm(floatArrayOf(cos(a), sin(a), 0.25f + (Noise.hash(p.seed, 3, 8) - 0.5f) * 0.7f))
    private val dusk = (1f - abs(sin(a)) * 3f).coerceIn(0f, 1f) * (if (sin(a) > -0.2f) 1f else 0f)
    private val night = floatArrayOf(p.zenith[0] * 0.07f + 0.008f, p.zenith[1] * 0.07f + 0.01f, p.zenith[2] * 0.09f + 0.025f)
    val zen = if (p.air) mix(night, p.zenith, dl) else p.zenith
    val hor = if (p.air) mix(mix(floatArrayOf(night[0] * 1.8f, night[1] * 1.8f, night[2] * 1.8f), p.horizon, dl), floatArrayOf(p.sun[0], p.sun[1] * 0.55f, p.sun[2] * 0.4f), dusk * 0.5f) else p.horizon
    val sunLight = mix(floatArrayOf(0.1f, 0.11f, 0.18f), if (p.air) floatArrayOf(p.sun[0], p.sun[1], p.sun[2]) else floatArrayOf(p.sun[0] * 1.08f, p.sun[1] * 1.08f, p.sun[2] * 1.08f), dl)
    val sunCol = Heavens.col(sys.star.color)
    val sunSize = 1f - 0.0016f * sys.star.size * sys.star.size * (900f / p.orbit.coerceIn(500f, 2600f)).let { if (p.parent >= 0) 0.8f else it.coerceIn(0.35f, 1.6f) }
    val twin = if (sys.star == StarKind.TWIN) 1f else 0f
    val stars = if (!p.air) 1f - 0.25f * dl else ((0.6f - dl) / 0.6f).coerceIn(0f, 1f)
    val big: FloatArray; val bigA: FloatArray; val bigB: FloatArray; val bigRing: Float
    val moon: FloatArray; val moon2: FloatArray; val moonCol: FloatArray
    val ring = if (p.ring) norm(floatArrayOf(0.3f, 0.25f, 0.9f)).let { floatArrayOf(it[0], it[1], it[2]) } else floatArrayOf(0f, 0f, 0f)
    val aurora = floatArrayOf(p.leaf[0] * 0.5f, p.leaf[1] * 0.6f, p.leaf[2] * 0.5f, if (p.kind == WorldKind.ICE || p.kind == WorldKind.CRYSTAL || p.kind == WorldKind.OCEAN) (0.9f - dl).coerceIn(0f, 0.9f) else 0f)

    init {
        fun h(k: Int) = Noise.hash(k, 4, 4, p.seed)
        fun at(az: Float, el: Float, r: Float) = norm(floatArrayOf(cos(az) * cos(el), sin(el), sin(az) * cos(el))).let { floatArrayOf(it[0], it[1], it[2], r) }
        val par = if (p.parent >= 0) sys.planets[p.parent] else null
        // the nearest big neighbor in the same system looms, if it's big enough
        val giant = sys.planets.filter { it !== p && it.radius > 70f && it.parent < 0 }.maxByOrNull { it.radius }
        if (par != null) { big = at(0.9f, 0.62f, 0.2f); bigA = par.colA; bigB = par.colB; bigRing = 0f }
        else if (giant != null) { big = at(h(1) * 6.28f, 0.35f + h(2) * 0.5f, 0.05f + giant.radius / 1500f); bigA = giant.colA; bigB = giant.colB; bigRing = if (giant.ring || giant.kind == WorldKind.ISLES) 1f else 0f }
        else { big = floatArrayOf(0f, 1f, 0f, 0f); bigA = p.colA; bigB = p.colB; bigRing = 0f }
        val t = (g.day + g.time) * 0.5f
        moon = if (p.moons >= 1) at(h(5) * 6.28f + t, 0.4f + h(6) * 0.7f, 0.03f + h(7) * 0.06f) else floatArrayOf(0f, 1f, 0f, 0f)
        moon2 = if (p.moons >= 2) at(h(8) * 6.28f - t * 1.4f, 0.25f + h(9) * 0.6f, 0.015f + h(10) * 0.025f) else floatArrayOf(0f, 1f, 0f, 0f)
        moonCol = floatArrayOf(0.7f + h(11) * 0.3f, 0.7f + h(12) * 0.3f, 0.7f + h(13) * 0.3f)
    }
    companion object {
        fun col(c: Long) = floatArrayOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)
        fun norm(v: FloatArray): FloatArray { val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-4f); return floatArrayOf(v[0] / l, v[1] / l, v[2] / l) }
        fun mix(a: FloatArray, b: FloatArray, t: Float) = floatArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)
        /** One world, sun or stranger thing as the space view paints it: what to paint, where, how big its card is, and its numbers. */
        const val GLOW = 1.32f
    }
}

/** A flat card facing you in space, with a world, a ring, a sun or a black hole painted on it. */
class Card(val type: Int, val x: Float, val y: Float, val z: Float, val r: Float, val half: Float, val right: FloatArray, val up: FloatArray, val a: FloatArray, val b: FloatArray, val atm: FloatArray, val kind: Float, val seed: Float, val spin: Float, val extra: Float, val dist: Float) {
    companion object {
        const val WORLD = 0; const val RING = 1; const val SUN = 2; const val HOLE = 3
        private val none = floatArrayOf(0f, 0f, 0f)
        private fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        /** Everything painted, farthest first. */
        fun all(s: Space, cam: FloatArray): List<Card> {
            val out = ArrayList<Card>(); val t = s.clock; val sc = Heavens.col(s.sys.star.color)
            for (b in s.bodies) {
                if (b.kind != Orb.STAR && b.kind != Orb.WORLD && b.kind != Orb.HOLE) continue
                val v = floatArrayOf(b.x - cam[0], b.y - cam[1], b.z - cam[2]); val d = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(b.r * 1.02f); val f = Heavens.norm(v)
                val rt = Heavens.norm(cross(f, floatArrayOf(0f, 1f, 0f))); val up = cross(rt, f)
                when (b.kind) {
                    Orb.STAR -> { val main = b.r * (if (s.sys.star == StarKind.TWIN) 0.86f else 1f)
                        if (s.sys.star == StarKind.TWIN) { val an = t * 0.03f; val ox = cos(an) * b.r * 2.1f; val oz = sin(an) * b.r * 2.1f; out += Card(SUN, b.x + ox, b.y + b.r * 0.25f, b.z + oz, b.r * 0.34f, b.r * 0.34f * 5f, rt, up, floatArrayOf(0.6f, 0.8f, 1f), none, none, 0f, 0f, 0f, 0f, d + ox * -f[0] * -1f + oz * f[2]) }
                        out += Card(SUN, b.x, b.y, b.z, main, main * 5f, rt, up, sc, none, none, 0f, 0f, 0f, if (s.sys.star == StarKind.PULSAR) 1f else 0f, d) }
                    Orb.HOLE -> out += Card(HOLE, b.x, b.y, b.z, b.r, b.r * 5f, rt, up, sc, none, none, 0f, 0f, 0f, 0f, d)
                    else -> { val p = b.planet!!; val q = b.r / d; val half = b.r / sqrt((1f - q * q).coerceAtLeast(0.03f)) * Heavens.GLOW + b.r * 0.05f
                        val atm = if (!p.air) none else if (p.isHome) floatArrayOf(0.35f, 0.6f, 1f) else floatArrayOf(p.horizon[0] * 0.75f, p.horizon[1] * 0.75f, p.horizon[2] * 0.8f)
                        val nk = p.kind.ordinal.toFloat(); val se = (p.seed and 1023) / 16f
                        val sun = floatArrayOf(0.62f + sc[0] * 0.38f, 0.62f + sc[1] * 0.38f, 0.62f + sc[2] * 0.38f)
                        out += Card(WORLD, b.x, b.y, b.z, b.r, half, rt, up, p.colA, p.colB, atm, nk, se, t * 0.012f + p.angle, if (p.race != null || p.isHome) 1f else 0f, d).also { it.sun = sun }
                        if (p.ring || p.kind == WorldKind.ISLES && p.radius > 90f) { val n = Heavens.norm(floatArrayOf(0.32f * cos(p.angle), 0.93f, 0.32f * sin(p.angle * 2f))); val r2 = Heavens.norm(cross(n, floatArrayOf(0f, 0f, 1f))); val u2 = cross(n, r2); out += Card(RING, b.x, b.y, b.z, b.r, b.r * 2.3f, r2, u2, p.colA, p.colB, none, 0f, se, 0f, 2.3f, d - 0.01f) } }
                }
            }
            out.sortByDescending { it.dist }; return out
        }
    }
    var sun = floatArrayOf(1f, 1f, 1f)
}

/** The deep background of a system: its nebula and the galaxy's bright river, painted once into a small picture that wraps all the way round. */
object Nebula {
    const val W = 256; const val H = 128
    private fun n(x: Float, y: Float, z: Float): Float { val xi = kotlin.math.floor(x).toInt(); val yi = kotlin.math.floor(y).toInt(); val zi = kotlin.math.floor(z).toInt()
        fun s(t: Float) = t * t * (3 - 2 * t)
        val u = s(x - xi); val v = s(y - yi); val w = s(z - zi)
        fun h(a: Int, b: Int, c: Int) = Noise.hash(xi + a, yi + b, zi + c, 911)
        fun l(a: Float, b: Float, t: Float) = a + (b - a) * t
        return l(l(l(h(0, 0, 0), h(1, 0, 0), u), l(h(0, 1, 0), h(1, 1, 0), u), v), l(l(h(0, 0, 1), h(1, 0, 1), u), l(h(0, 1, 1), h(1, 1, 1), u), v), w) }
    private fun st(a: Float, b: Float, t: Float): Float { val k = ((t - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3 - 2 * k) }
    fun paint(neb: FloatArray): IntArray {
        val px = IntArray(W * H)
        for (y in 0 until H) { val th = (y + 0.5f) / H * 3.14159f; val dy = cos(th); val r = sin(th)
            for (x in 0 until W) { val a = ((x + 0.5f) / W - 0.5f) * 6.28318f; val dx = cos(a) * r; val dz = sin(a) * r
                val q = (dx * 0.28f + dy * 0.83f - dz * 0.48f) * 2.6f; val band = kotlin.math.exp(-q * q)
                val n1 = n(dx * 3.1f + 2f, dy * 3.1f + 2f, dz * 3.1f + 2f) * 0.55f + n(dx * 7.5f, dy * 7.5f, dz * 7.5f) * 0.3f + n(dx * 17f, dy * 17f, dz * 17f) * 0.15f; val k1 = band * st(0.25f, 0.9f, n1) * 0.55f
                val ox = neb[0] * 9f; val oy = neb[1] * 9f; val oz = neb[2] * 9f
                val m = n(dx * 1.9f + ox, dy * 1.9f + oy, dz * 1.9f + oz) * 0.55f + n(dx * 5.2f + 11f, dy * 5.2f + 11f, dz * 5.2f + 11f) * 0.32f + n(dx * 13f, dy * 13f + 5f, dz * 13f) * 0.13f; val k2 = st(0.44f, 0.95f, m); val k3 = st(0.55f, 0.95f, n(dx * 2.6f + 21f, dy * 2.6f + 21f, dz * 2.6f + 21f)) * 0.35f
                fun c(i: Int, a0: Float, b0: Float, base: Float) = ((base + (a0 + (b0 - a0) * band) * k1 + neb[i] * k2 + neb[(i + 2) % 3] * k3) * 255f + ((x * 7 + y * 13) and 3) * 0.25f).toInt().coerceIn(0, 255)
                px[y * W + x] = (0xFF shl 24) or (c(0, 0.24f, 0.42f, 0.008f) shl 16) or (c(1, 0.18f, 0.34f, 0.009f) shl 8) or c(2, 0.3f, 0.26f, 0.02f) } }
        return px
    }
}
