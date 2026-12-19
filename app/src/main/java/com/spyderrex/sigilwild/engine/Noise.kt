package com.spyderrex.sigilwild.engine

import kotlin.math.floor

/** Deterministic hashing and smooth noise. Pure Kotlin so the world generator can run on any thread. */
object Noise {
    fun hashInt(x: Int, y: Int, z: Int = 0, s: Int = 0): Int {
        var h = x * 374761393 + y * 668265263 + z * 1274126177 + s * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return h and 0x7fffffff
    }

    fun hash(x: Int, y: Int, z: Int = 0, s: Int = 0): Float = hashInt(x, y, z, s) / 2147483647f

    private fun fade(t: Float) = t * t * t * (t * (t * 6 - 15) + 10)
    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun grad2(h: Int, x: Float, y: Float): Float = when (h and 7) {
        0 -> x + y; 1 -> -x + y; 2 -> x - y; 3 -> -x - y
        4 -> x; 5 -> -x; 6 -> y; else -> -y
    }

    /** 2D gradient noise in about -1..1. */
    fun perlin(x: Float, y: Float, s: Int = 0): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        val xf = x - xi; val yf = y - yi
        val u = fade(xf); val v = fade(yf)
        val a = grad2(hashInt(xi, yi, 0, s), xf, yf)
        val b = grad2(hashInt(xi + 1, yi, 0, s), xf - 1, yf)
        val c = grad2(hashInt(xi, yi + 1, 0, s), xf, yf - 1)
        val d = grad2(hashInt(xi + 1, yi + 1, 0, s), xf - 1, yf - 1)
        return lerp(lerp(a, b, u), lerp(c, d, u), v) * 0.7f
    }

    fun fbm(x: Float, y: Float, oct: Int, s: Int = 0): Float {
        var sum = 0f; var amp = 1f; var f = 1f; var norm = 0f
        for (i in 0 until oct) {
            sum += amp * perlin(x * f, y * f, s + i * 31)
            norm += amp; f *= 2.03f; amp *= 0.5f
        }
        return sum / norm
    }

    private fun grad3(h: Int, x: Float, y: Float, z: Float): Float {
        val g = h % 12
        val u = if (g < 8) x else y
        val v = if (g < 4) y else if (g == 12 || g == 14) x else z
        return (if (g and 1 == 0) u else -u) + (if (g and 2 == 0) v else -v)
    }

    /** 3D gradient noise in about -1..1, used for caves. */
    fun perlin3(x: Float, y: Float, z: Float, s: Int = 0): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt(); val zi = floor(z).toInt()
        val xf = x - xi; val yf = y - yi; val zf = z - zi
        val u = fade(xf); val v = fade(yf); val w = fade(zf)
        fun g(dx: Int, dy: Int, dz: Int) = grad3(hashInt(xi + dx, yi + dy, zi + dz, s), xf - dx, yf - dy, zf - dz)
        val x00 = lerp(g(0, 0, 0), g(1, 0, 0), u); val x10 = lerp(g(0, 1, 0), g(1, 1, 0), u)
        val x01 = lerp(g(0, 0, 1), g(1, 0, 1), u); val x11 = lerp(g(0, 1, 1), g(1, 1, 1), u)
        return lerp(lerp(x00, x10, v), lerp(x01, x11, v), w) * 0.75f
    }
}
