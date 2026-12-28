package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Paints every block texture in code: a 16x4 grid of 16x16 pixel tiles (256x64 ARGB).
 * No image files are needed; the look is hand-tuned pixel art made from noise.
 */
object Atlas {
    const val TILE = 16
    const val COLS = 16
    const val ROWS = 16
    const val W = TILE * COLS
    const val H = TILE * ROWS

    private lateinit var px: IntArray
    private var tx = 0; private var ty = 0

    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    private fun rgb(c: Int, mul: Float = 1f, a: Int = 255): Int =
        argb(a, (((c shr 16) and 255) * mul).toInt(), (((c shr 8) and 255) * mul).toInt(), ((c and 255) * mul).toInt())
    private fun mix(c1: Int, c2: Int, t: Float): Int {
        val tt = t.coerceIn(0f, 1f)
        fun ch(s: Int) = ((((c1 shr s) and 255) * (1 - tt)) + (((c2 shr s) and 255) * tt)).toInt()
        return argb(255, ch(16), ch(8), ch(0))
    }
    private fun set(x: Int, y: Int, c: Int) { if (x in 0..15 && y in 0..15) px[(ty * TILE + y) * W + tx * TILE + x] = c }
    private fun get(x: Int, y: Int) = px[(ty * TILE + y) * W + tx * TILE + x]
    private fun n(x: Int, y: Int, s: Int) = Noise.hash(x, y, 0, s)
    private fun sn(x: Float, y: Float, s: Int) = Noise.perlin(x, y, s) * 0.5f + 0.5f

    private fun tile(i: Int) { tx = i % COLS; ty = i / COLS }

    /** Base fill: color with per-pixel jitter and soft blotches. */
    private fun base(c: Int, jitter: Float, blot: Float, s: Int) {
        for (y in 0 until 16) for (x in 0 until 16) {
            val m = 1f + (n(x, y, s) - 0.5f) * jitter + (sn(x / 5f, y / 5f, s + 9) - 0.5f) * blot
            set(x, y, rgb(c, m))
        }
    }
    private fun speck(c: Int, density: Float, s: Int, size: Int = 1) {
        for (y in 0 until 16) for (x in 0 until 16) if (n(x, y, s) < density) {
            for (dy in 0 until size) for (dx in 0 until size) set(x + dx, y + dy, rgb(c, 0.85f + n(x + dx, y, s + 3) * 0.3f))
        }
    }
    private fun clear() { for (y in 0 until 16) for (x in 0 until 16) set(x, y, 0) }
    private fun ore(stone: Int, ore: Int, s: Int, glow: Boolean = false) {
        tile(stone); val copy = IntArray(256) { get(it % 16, it / 16) }
        tile(ore); for (i in 0 until 256) set(i % 16, i / 16, copy[i])
    }
    private fun blobs(c: Int, hi: Int, count: Int, s: Int) {
        for (k in 0 until count) {
            val cx = 2 + (n(k, 1, s) * 12).toInt(); val cy = 2 + (n(k, 2, s) * 12).toInt()
            val r = 1 + (n(k, 3, s) * 1.6f).toInt()
            for (y in -r..r) for (x in -r..r) if (x * x + y * y <= r * r + (n(x + cx, y + cy, s) * 2).toInt()) {
                set(cx + x, cy + y, if (x + y < 0) rgb(hi) else rgb(c, 0.85f + n(x, y, s + 5) * 0.3f))
            }
        }
    }
    private fun border(c: Int) { for (i in 0 until 16) { set(i, 0, c); set(i, 15, c); set(0, i, c); set(15, i, c) } }

    private var made: IntArray? = null
    /** Painted once, whoever asks first. */
    @Synchronized fun build(): IntArray = made ?: paint().also { made = it }
    private fun paint(): IntArray {
        px = IntArray(W * H)
        // ---- grass
        tile(T.GRASS_TOP); base(0x4E8A3A, 0.25f, 0.35f, 1); speck(0x6FB24A, 0.12f, 2); speck(0x3A6B2B, 0.1f, 3)
        tile(T.DIRT); base(0x7A5233, 0.25f, 0.3f, 4); speck(0x5C3C24, 0.12f, 5); speck(0x9A7050, 0.06f, 6)
        tile(T.GRASS_SIDE); base(0x7A5233, 0.25f, 0.3f, 4); speck(0x5C3C24, 0.12f, 5)
        for (x in 0 until 16) { val d = 3 + (n(x, 0, 7) * 3).toInt(); for (y in 0 until d) set(x, y, rgb(0x4E8A3A, 0.85f + n(x, y, 8) * 0.35f)) }
        // ---- stone family
        tile(T.STONE); base(0x7B7B80, 0.18f, 0.35f, 10); speck(0x66666B, 0.1f, 11); speck(0x929297, 0.05f, 12)
        for (k in 0 until 4) { var x = (n(k, 0, 13) * 16).toInt(); var y = (n(k, 1, 13) * 16).toInt(); for (i in 0 until 5) { set(x, y, rgb(0x5A5A5F)); x += if (n(k, i, 14) < 0.5f) 1 else 0; y++ } }
        tile(T.COBBLE); base(0x6E6E72, 0.15f, 0.2f, 15)
        for (y in 0 until 16) for (x in 0 until 16) {
            val cx = (x + (y / 4) * 2) % 5; val cy = y % 4
            if (cx == 0 || cy == 0) set(x, y, rgb(0x46464A)) else if (cx == 1 || cy == 1) set(x, y, rgb(0x8C8C91, 0.9f + n(x, y, 16) * 0.2f))
        }
        tile(T.BEDROCK); base(0x3A3A3E, 0.5f, 0.4f, 17); speck(0x1E1E22, 0.25f, 18, 2)
        tile(T.SANDSTONE); base(0xD8C28A, 0.1f, 0.2f, 19); for (x in 0 until 16) { set(x, 4, rgb(0xBDA46C)); set(x, 11, rgb(0xBDA46C)) }
        // ores: copy stone then add blobs
        for ((t, c, hi, s) in listOf(Quad(T.COAL_ORE, 0x222225, 0x3E3E44, 20), Quad(T.IRON_ORE, 0xC9926A, 0xE8B894, 21), Quad(T.AETHER_ORE, 0x7AE0FF, 0xE6FBFF, 22))) {
            ore(T.STONE, t, s); blobs(c, hi, 5, s)
        }
        // ---- sand / snow / ice / clay / mud
        tile(T.SAND); base(0xDCCB8E, 0.14f, 0.25f, 23); speck(0xC4B077, 0.12f, 24); speck(0xEFE2AE, 0.06f, 25)
        tile(T.SNOW); base(0xEEF3F8, 0.06f, 0.1f, 26); speck(0xD4DEEA, 0.08f, 27)
        tile(T.SNOW_SIDE); base(0x7A5233, 0.25f, 0.3f, 4); speck(0x5C3C24, 0.12f, 5)
        for (x in 0 until 16) { val d = 3 + (n(x, 0, 28) * 3).toInt(); for (y in 0 until d) set(x, y, rgb(0xEEF3F8, 0.92f + n(x, y, 29) * 0.08f)) }
        tile(T.ICE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x9CC8F0, 0.9f + n(x, y, 30) * 0.15f, 205))
        for (k in 0 until 3) for (i in 0 until 8) set((k * 5 + i) % 16, (i * 2 + k * 3) % 16, rgb(0xDDF0FF, 1f, 230))
        tile(T.CLAY); base(0x9AA0AE, 0.1f, 0.25f, 31)
        tile(T.MUD); base(0x4A3826, 0.25f, 0.4f, 32); speck(0x2E2216, 0.15f, 33)
        // ---- water (semi transparent)
        tile(T.WATER)
        for (y in 0 until 16) for (x in 0 until 16) {
            val w = sin((x + y * 0.5f) * 0.8f) * 0.5f + 0.5f
            set(x, y, rgb(mix(0x2A5CA8, 0x4A86D0, w * 0.6f + n(x, y, 34) * 0.2f), 1f, 175))
        }
        // ---- wood
        tile(T.LOG_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x6B4A2B, 0.8f + sn(x * 0.9f, y * 0.12f, 35) * 0.4f))
        tile(T.LOG_TOP); for (y in 0 until 16) for (x in 0 until 16) {
            val d = sqrt(((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)))
            set(x, y, if (d > 7) rgb(0x5A3E24) else rgb(0xB08A5A, 0.85f + 0.15f * sin(d * 1.9f)))
        }
        tile(T.PALE_LOG); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xD8D2E6, 0.78f + sn(x * 0.9f, y * 0.12f, 36) * 0.35f))
        for (k in 0 until 5) set((n(k, 0, 37) * 16).toInt(), (n(k, 1, 37) * 16).toInt(), rgb(0x2A2238))
        tile(T.PALE_LOG_TOP); for (y in 0 until 16) for (x in 0 until 16) {
            val d = sqrt(((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)))
            set(x, y, if (d > 7) rgb(0xBDB6CF) else rgb(0x9B7FD0, 0.85f + 0.2f * sin(d * 1.9f)))
        }
        tile(T.PLANKS); for (y in 0 until 16) for (x in 0 until 16) {
            val row = y / 4
            val c = rgb(0xA07A48, 0.82f + sn(x * 0.4f + row * 7, y * 0.2f, 38) * 0.3f)
            set(x, y, if (y % 4 == 3) rgb(0x6A4E2C) else if ((x + row * 5) % 16 == 0) rgb(0x7A5A34) else c)
        }
        // ---- leaves (cutout)
        tile(T.LEAVES); for (y in 0 until 16) for (x in 0 until 16) {
            val v = n(x, y, 39)
            set(x, y, if (v < 0.16f) 0 else rgb(0x3E7A30, 0.7f + n(x, y, 40) * 0.5f))
        }
        tile(T.VIOLET_LEAVES); for (y in 0 until 16) for (x in 0 until 16) {
            val v = n(x, y, 41)
            set(x, y, if (v < 0.18f) 0 else if (v > 0.95f) rgb(0xF4D2FF) else rgb(0x7A4AB0, 0.7f + n(x, y, 42) * 0.5f))
        }
        // ---- glass
        tile(T.GLASS); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xCFE8F2, 1f, 50))
        border(rgb(0xE8F6FF, 1f, 230)); set(3, 3, rgb(0xFFFFFF, 1f, 200)); set(4, 3, rgb(0xFFFFFF, 1f, 160)); set(3, 4, rgb(0xFFFFFF, 1f, 160))
        // ---- brick
        tile(T.BRICK); for (y in 0 until 16) for (x in 0 until 16) {
            val row = y / 4; val off = if (row % 2 == 0) 0 else 4
            val mortar = y % 4 == 3 || (x + off) % 8 == 7
            set(x, y, if (mortar) rgb(0xBDB2A4) else rgb(0x9A4A36, 0.85f + n(x / 2, y, 43) * 0.3f))
        }
        // ---- torch & lantern (cutout)
        tile(T.TORCH); clear()
        for (y in 6 until 16) { set(7, y, rgb(0x6B4A2B)); set(8, y, rgb(0x5A3E24)) }
        for ((x, y) in listOf(7 to 5, 8 to 5, 7 to 4, 8 to 4, 6 to 5, 9 to 5)) set(x, y, rgb(0xFFB040))
        for ((x, y) in listOf(7 to 3, 8 to 3, 7 to 2)) set(x, y, rgb(0xFFF0A0))
        tile(T.LANTERN); for (y in 0 until 16) for (x in 0 until 16) {
            val frame = x == 0 || x == 15 || y == 0 || y == 15 || x == 7 || x == 8 || y == 7 || y == 8
            set(x, y, if (frame) rgb(0x2A2A30) else rgb(0xFFD070, 0.85f + n(x, y, 44) * 0.25f))
        }
        // ---- crafting blocks
        tile(T.BENCH_TOP); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xA07A48, 0.85f + n(x / 3, y, 45) * 0.2f))
        border(rgb(0x5A3E24)); for (i in 3 until 13) { set(i, 8, rgb(0x5A3E24)); set(8, i, rgb(0x5A3E24)) }
        for (i in 4..6) { set(i, 3, rgb(0x9A9AA0)); set(11, i + 6, rgb(0x9A9AA0)) }
        tile(T.BENCH_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, if (y < 3) rgb(0x8A6438) else rgb(0x6E4E2C, 0.85f + n(x, y, 46) * 0.2f))
        for (y in 5 until 16) { set(2, y, rgb(0x4A3420)); set(13, y, rgb(0x4A3420)) }
        for (x in 5..10) set(x, 6, rgb(0x9A9AA0)); set(7, 7, rgb(0x9A9AA0)); set(8, 8, rgb(0x9A9AA0))
        tile(T.FURNACE_SIDE); base(0x6E6E72, 0.15f, 0.2f, 47); border(rgb(0x46464A))
        tile(T.FURNACE_FRONT); base(0x6E6E72, 0.15f, 0.2f, 47); border(rgb(0x46464A))
        for (y in 8 until 14) for (x in 4 until 12) set(x, y, if (y > 10) rgb(0xFF8A30, 0.8f + n(x, y, 48) * 0.4f) else rgb(0x1A1A1E))
        tile(T.CHEST_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x9A6A34, 0.85f + n(x / 4, y, 49) * 0.2f))
        border(rgb(0x4A3218)); for (x in 0 until 16) set(x, 6, rgb(0x4A3218))
        tile(T.CHEST_FRONT); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x9A6A34, 0.85f + n(x / 4, y, 49) * 0.2f))
        border(rgb(0x4A3218)); for (x in 0 until 16) set(x, 6, rgb(0x4A3218)); for (y in 5..8) for (x in 7..8) set(x, y, rgb(0xD8C060))
        tile(T.BED_TOP); for (y in 0 until 16) for (x in 0 until 16) set(x, y, if (y < 5) rgb(0xE8E0D0) else rgb(0x8A2E3A, 0.85f + n(x, y / 2, 50) * 0.2f))
        tile(T.BED_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x6A2230))
        // ---- ancient sanctum stone
        tile(T.ANCIENT); base(0x3C4250, 0.12f, 0.25f, 51)
        for (y in 0 until 16) for (x in 0 until 16) if (y % 8 == 0 || (x + (y / 8) * 8) % 16 == 0) set(x, y, rgb(0x262A34))
        for (k in 0 until 6) set((n(k, 0, 52) * 16).toInt(), (n(k, 1, 52) * 16).toInt(), rgb(0x5A6A8A))
        tile(T.MOSSY); base(0x3C4250, 0.12f, 0.25f, 51)
        for (y in 0 until 16) for (x in 0 until 16) {
            if (y % 8 == 0 || (x + (y / 8) * 8) % 16 == 0) set(x, y, rgb(0x262A34))
            if (sn(x / 4f, y / 4f, 53) > 0.6f) set(x, y, rgb(0x3E6A3A, 0.8f + n(x, y, 54) * 0.4f))
        }
        tile(T.ANCIENT_FLOOR); base(0x343A46, 0.1f, 0.2f, 55)
        for (y in 0 until 16) for (x in 0 until 16) if (x % 8 == 0 || y % 8 == 0) set(x, y, rgb(0x22262E))
        // glyph tiles: a circle sigil, dim and lit
        for ((t, line, fill) in listOf(Triple(T.GLYPH_OFF, 0x4A5878, 0x2C3240), Triple(T.GLYPH_ON, 0x9FF4FF, 0x2E5A70))) {
            tile(t)
            for (y in 0 until 16) for (x in 0 until 16) {
                val dx = x - 7.5f; val dy = y - 7.5f; val d = sqrt(dx * dx + dy * dy)
                val ring = abs(d - 5.5f) < 0.8f
                val cross = (abs(dx) < 0.8f || abs(dy) < 0.8f) && d < 5f
                val diag = abs(abs(dx) - abs(dy)) < 0.8f && d < 3.2f
                set(x, y, if (ring || cross || diag) rgb(line) else rgb(fill, 0.9f + n(x, y, 56) * 0.2f))
            }
            border(rgb(0x1A1E26))
        }
        // runes: six distinct marks carved into ancient stone
        val marks = listOf(
            listOf(7 to 2, 7 to 3, 7 to 4, 7 to 5, 7 to 6, 7 to 7, 7 to 8, 7 to 9, 7 to 10, 7 to 11, 7 to 12, 4 to 5, 5 to 4, 6 to 3, 8 to 3, 9 to 4, 10 to 5),   // ash: arrow up
            listOf(3 to 6, 4 to 5, 5 to 5, 6 to 6, 7 to 7, 8 to 7, 9 to 6, 10 to 5, 11 to 5, 12 to 6, 3 to 10, 4 to 9, 5 to 9, 6 to 10, 7 to 11, 8 to 11, 9 to 10, 10 to 9, 11 to 9, 12 to 10), // tide: waves
            listOf(7 to 2, 7 to 3, 7 to 4, 7 to 5, 7 to 6, 7 to 7, 7 to 8, 7 to 9, 7 to 10, 7 to 11, 7 to 12, 7 to 13, 5 to 5, 4 to 4, 9 to 7, 10 to 6, 5 to 9, 4 to 8, 9 to 11, 10 to 10), // thorn
            listOf(3 to 7, 4 to 7, 5 to 7, 6 to 7, 7 to 7, 8 to 7, 9 to 7, 10 to 7, 11 to 7, 12 to 7, 4 to 4, 5 to 4, 6 to 4, 7 to 4, 9 to 10, 10 to 10, 11 to 10, 12 to 10), // gale
            listOf(5 to 3, 10 to 3, 5 to 4, 10 to 4, 6 to 5, 9 to 5, 7 to 6, 8 to 6, 7 to 7, 8 to 7, 7 to 8, 8 to 8, 6 to 9, 9 to 9, 5 to 10, 10 to 10, 5 to 11, 10 to 11), // bone: crossed
            listOf(7 to 2, 7 to 3, 7 to 4, 7 to 10, 7 to 11, 7 to 12, 2 to 7, 3 to 7, 4 to 7, 10 to 7, 11 to 7, 12 to 7, 5 to 5, 9 to 5, 5 to 9, 9 to 9, 7 to 7), // star
        )
        for (i in 0 until 6) {
            tile(T.RUNE0 + i); base(0x3C4250, 0.12f, 0.25f, 57 + i)
            for ((x, y) in marks[i]) { set(x, y, rgb(0x8FA8D8)); set(x + 1, y, rgb(0x5C6E96)) }
            border(rgb(0x262A34))
        }
        tile(T.RUNE_LIT); base(0x3C4250, 0.12f, 0.25f, 63)
        for (y in 0 until 16) for (x in 0 until 16) {
            val d = sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f))
            if (d < 6.5f) set(x, y, mix(0xFFF6C8, 0xFFB040, d / 6.5f))
        }
        border(rgb(0x262A34))
        // altar
        tile(T.ALTAR_SIDE); base(0x4A4458, 0.1f, 0.2f, 64)
        for (x in 0 until 16) { set(x, 1, rgb(0xC8A850)); set(x, 14, rgb(0xC8A850)) }
        for (y in 4..11) { set(4, y, rgb(0x8A7AB0)); set(11, y, rgb(0x8A7AB0)) }
        tile(T.ALTAR_TOP); base(0x4A4458, 0.1f, 0.2f, 65); border(rgb(0xC8A850))
        for (y in 0 until 16) for (x in 0 until 16) { val d = sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)); if (d < 3.5f) set(x, y, mix(0xFFFFFF, 0xC89BFF, d / 3.5f)) }
        tile(T.ALTAR_USED); base(0x4A4458, 0.1f, 0.2f, 65); border(rgb(0x8A7A50))
        tile(T.SEAL); for (y in 0 until 16) for (x in 0 until 16) {
            val v = sin((x + y) * 0.9f) * 0.5f + 0.5f
            set(x, y, rgb(mix(0x6A3AC8, 0xC89BFF, v), 1f, 150 + (v * 60).toInt()))
        }
        tile(T.PEDESTAL); base(0x4A4458, 0.1f, 0.2f, 66); border(rgb(0xC8A850))
        for (y in 5..10) for (x in 5..10) set(x, y, mix(0xD8FFF4, 0x40C8A8, (abs(x - 7.5f) + abs(y - 7.5f)) / 5f))
        tile(T.PEDESTAL_EMPTY); base(0x4A4458, 0.1f, 0.2f, 66); border(rgb(0x8A7A50))
        tile(T.TABLET); base(0x3C4250, 0.12f, 0.25f, 67)
        for (y in 3..12) for (x in 3..12) set(x, y, rgb(0x8C8470, 0.9f + n(x, y, 68) * 0.15f))
        for (row in 0 until 4) for (x in 4..11) if (n(x, row, 69) > 0.35f) set(x, 4 + row * 2, rgb(0x3A3428))
        tile(T.PLATE); base(0x5A6070, 0.1f, 0.2f, 70); border(rgb(0x2A2E38))
        // ---- plants (cutout)
        tile(T.TALL_GRASS); clear()
        for (k in 0 until 7) { val x0 = 1 + k * 2; val h = 6 + (n(k, 0, 71) * 8).toInt(); for (y in 0 until h) set(x0 + (if (y > h / 2 && k % 2 == 0) 1 else 0), 15 - y, rgb(0x5A9A40, 0.75f + y * 0.03f)) }
        tile(T.REED); clear()
        for (k in 0 until 4) { val x0 = 2 + k * 4; for (y in 0 until 15) set(x0, 15 - y, rgb(0x8A9A50, 0.8f + y * 0.02f)); for (y in 0 until 3) set(x0, 2 + y, rgb(0x6A4A2A)) }
        for ((t, petal, center) in listOf(Triple(T.FLOWER_RED, 0xE04A30, 0xFFD050), Triple(T.MOONBLOOM, 0x8AD8FF, 0xFFFFFF))) {
            tile(t); clear()
            for (y in 7 until 16) set(7, y, rgb(0x3E7A30)); set(6, 11, rgb(0x3E7A30)); set(5, 10, rgb(0x3E7A30)); set(8, 12, rgb(0x3E7A30)); set(9, 11, rgb(0x3E7A30))
            for ((dx, dy) in listOf(0 to -2, 0 to 2, -2 to 0, 2 to 0, -1 to -1, 1 to -1, -1 to 1, 1 to 1)) set(7 + dx, 5 + dy, rgb(petal, 0.9f + n(dx, dy, 72) * 0.2f))
            set(7, 5, rgb(center))
        }
        tile(T.MUSHROOM); clear()
        for (y in 9 until 16) { set(7, y, rgb(0xE8E0C8)); set(8, y, rgb(0xD0C8B0)) }
        for (y in 4..8) for (x in 3..12) { val d = ((x - 7.5f) / 5f).let { it * it } + ((y - 8.5f) / 4.5f).let { it * it }; if (d < 1f) set(x, y, mix(0x40FFC8, 0x1A8A70, d)) }
        set(5, 6, rgb(0xE8FFF8)); set(9, 5, rgb(0xE8FFF8)); set(10, 7, rgb(0xE8FFF8))
        tile(T.BERRY); clear()
        for (y in 0 until 16) for (x in 0 until 16) { val d = ((x - 7.5f) / 7.5f).let { it * it } + ((y - 9f) / 7f).let { it * it }; if (d < 1f && n(x, y, 73) > 0.2f) set(x, y, rgb(0x2E6A2A, 0.7f + n(x, y, 74) * 0.4f)) }
        for (k in 0 until 7) { val x = 3 + (n(k, 0, 75) * 10).toInt(); val y = 5 + (n(k, 1, 75) * 9).toInt(); set(x, y, rgb(0x5A2AA0)); set(x + 1, y, rgb(0x8A5AE0)) }
        // ---- cactus
        tile(T.CACTUS_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, if (x == 0 || x == 15) 0 else rgb(0x3E8A3A, 0.8f + (if (x % 4 == 1) 0.25f else 0f) + n(x, y, 76) * 0.1f))
        for (k in 0 until 8) set(1 + (n(k, 0, 77) * 14).toInt(), (n(k, 1, 77) * 16).toInt(), rgb(0xE8E0B0))
        tile(T.CACTUS_TOP); base(0x4E9A44, 0.15f, 0.2f, 78); border(rgb(0x2E6A2A))
        // ---- survival builds
        tile(T.CAMPFIRE); clear()
        for (k in 0 until 4) { val y = 13 + (k % 2); for (x in 1..14) if ((x + k * 3) % 7 != 0) set(x, y - (if (k > 1) 1 else 0), rgb(0x6B4A2B, 0.8f + n(x, k, 79) * 0.3f)) }
        for (y in 4..12) for (x in 4..11) {
            val w = (12 - y) * 0.45f + 1f; val cx = 7.5f + sin(y * 0.9f) * 0.8f
            if (abs(x - cx) < w) set(x, y, mix(0xFFF0A0, 0xFF5A1A, ((cx - x).let { abs(it) } / w + (12 - y) / 16f).coerceIn(0f, 1f)))
        }
        for (x in 3..12) set(x, 15, rgb(0x3A3A3E))
        tile(T.DOOR); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x8A6438, 0.82f + n(x / 4, y, 80) * 0.22f))
        border(rgb(0x4A3218)); for (y in 0 until 16) set(7, y, rgb(0x5A3E24)); set(12, 8, rgb(0xC8A850)); set(12, 9, rgb(0xC8A850))
        for (x in 2..13) { set(x, 4, rgb(0x5A3E24)); set(x, 11, rgb(0x5A3E24)) }
        tile(T.DOOR_OPEN); clear(); for (y in 0 until 16) { set(0, y, rgb(0x5A3E24)); set(1, y, rgb(0x6B4A2B)); set(15, y, rgb(0x5A3E24)) }
        for (x in 0 until 16) set(x, 0, rgb(0x5A3E24))
        tile(T.LADDER); clear(); for (y in 0 until 16) { set(2, y, rgb(0x8A6438)); set(3, y, rgb(0x6B4A2B)); set(12, y, rgb(0x8A6438)); set(13, y, rgb(0x6B4A2B)) }
        for (r in 0 until 4) for (x in 2..13) set(x, 2 + r * 4, rgb(0x9A7448, 0.9f + n(x, r, 81) * 0.15f))
        tile(T.THATCH); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xC8A858, 0.72f + sn(x * 0.35f, y * 1.4f, 82) * 0.45f))
        tile(T.THATCH_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xB89848, 0.7f + sn(x * 1.4f, y * 0.3f, 83) * 0.45f + (if (y % 5 == 4) -0.2f else 0f)))
        tile(T.STONE_BRICK); for (y in 0 until 16) for (x in 0 until 16) {
            val row = y / 4; val off = if (row % 2 == 0) 0 else 4
            val mortar = y % 4 == 3 || (x + off) % 8 == 7
            set(x, y, if (mortar) rgb(0x4A4A50) else rgb(0x8A8A90, 0.85f + n(x / 2, y / 2, 84) * 0.25f))
        }
        tile(T.GRAVEL); base(0x8A8480, 0.3f, 0.2f, 85); speck(0x5A5450, 0.2f, 86, 2); speck(0xB0AAA4, 0.1f, 87)
        // a cairn: stacked round stones with a pale carved mark
        tile(T.CAIRN); for (y in 0 until 16) for (x in 0 until 16) {
            val row = y / 4; val off = (row * 5) % 7
            val cx = ((x + off) % 7) - 3; val cy = (y % 4) - 1.5f
            val stone = cx * cx * 0.35f + cy * cy * 0.9f < 2.6f
            set(x, y, if (stone) rgb(if (row % 2 == 0) 0x8A8A84 else 0x7A7E78, 0.8f + n(x, y, 88) * 0.3f) else rgb(0x3A3A36))
        }
        for (i in 4..11) { set(i, i, rgb(0xE8DCB0)); set(15 - i, i, rgb(0xE8DCB0)) }
        tile(T.CAIRN_TOP); base(0x7A7E78, 0.2f, 0.25f, 89); for (i in 4..11) { set(i, i, rgb(0xE8DCB0)); set(15 - i, i, rgb(0xE8DCB0)) }
        // old bricks, cracked and stained: something was built here and forgotten
        tile(T.CRACKED_BRICK); for (y in 0 until 16) for (x in 0 until 16) {
            val row = y / 4; val off = if (row % 2 == 0) 0 else 4
            val mortar = y % 4 == 3 || (x + off) % 8 == 7
            set(x, y, if (mortar) rgb(0x3A3430) else rgb(0x7A6E62, 0.75f + n(x / 2, y / 2, 90) * 0.3f))
        }
        run { var x = 3; var y = 1; while (y < 15) { set(x, y, rgb(0x241E1A)); y++; x += if (n(x, y, 91) > 0.5f) 1 else -1; x = x.coerceIn(1, 14) } }
        speck(0x4A6A34, 0.06f, 92)
        // an urn
        tile(T.URN); clear(); for (y in 3 until 16) for (x in 0 until 16) {
            val w = when { y < 5 -> 2.5f; y < 7 -> 2f; else -> 4.5f - kotlin.math.abs(y - 10.5f) * 0.45f }
            val dx = kotlin.math.abs(x - 7.5f)
            if (dx <= w) set(x, y, rgb(0xB0663C, 0.7f + (w - dx) / w * 0.35f + (if (y == 9 || y == 10) -0.25f else 0f)))
        }
        for (x in 5..10) set(x, 3, rgb(0x8A4A2A))
        // ---- homestead blocks
        tile(T.ROOF_TILES); for (y in 0 until 16) for (x in 0 until 16) {
            val row = y / 4; val off = if (row % 2 == 0) 0 else 2
            val edge = y % 4 == 3; val gap = (x + off) % 4 == 3
            set(x, y, rgb(0xA8503A, (if (edge) 0.6f else 0.85f + (3 - y % 4) * 0.06f) * (if (gap) 0.8f else 1f) + n(x / 4, row, 93) * 0.12f))
        }
        tile(T.PALE_PLANKS); for (y in 0 until 16) for (x in 0 until 16) {
            val seam = y % 4 == 3; val joint = ((x + (y / 4) * 5) % 16) == 0
            set(x, y, rgb(0xD8D0DC, if (seam || joint) 0.62f else 0.82f + sn(x * 0.5f, y * 2f, 94) * 0.22f))
        }
        tile(T.TIMBER); for (y in 0 until 16) for (x in 0 until 16) {
            val beam = x < 2 || x > 13 || y < 2 || y > 13 || kotlin.math.abs(x - y) < 2
            set(x, y, if (beam) rgb(0x5A3E24, 0.85f + n(x, y, 95) * 0.2f) else rgb(0xE8E0CC, 0.88f + n(x / 2, y / 2, 96) * 0.12f))
        }
        tile(T.POLISHED); for (y in 0 until 16) for (x in 0 until 16) {
            val edge = x == 0 || y == 0 || x == 15 || y == 15
            set(x, y, if (edge) rgb(0x6A6A70) else rgb(0xA8A8B0, 0.92f + sn(x * 0.2f, y * 0.2f, 97) * 0.12f + (if (x == 1 || y == 1) 0.1f else 0f)))
        }
        tile(T.BOOKSHELF); for (y in 0 until 16) for (x in 0 until 16) {
            val shelf = y == 0 || y == 7 || y == 8 || y == 15 || x == 0 || x == 15
            if (shelf) set(x, y, rgb(0x6B4A2B, 0.9f + n(x, y, 98) * 0.15f))
            else { val book = (x + (if (y < 8) 0 else 3)) / 2; val cols = intArrayOf(0x8A2E2E, 0x2E4A8A, 0x3E7A3E, 0x8A6A2E, 0x5A2E6A, 0x2E6A6A)
                set(x, y, rgb(cols[(book * 7 + y / 8) % 6], if ((x + (if (y < 8) 0 else 3)) % 2 == 0) 0.8f else 1f - (if (y == 1 || y == 9) 0.25f else 0f))) }
        }
        tile(T.HEARTH_SIDE); for (y in 0 until 16) for (x in 0 until 16) {
            val row = y / 4; val off = if (row % 2 == 0) 0 else 3
            val mortar = y % 4 == 3 || (x + off) % 6 == 5
            set(x, y, if (mortar) rgb(0x3A3430) else rgb(0x8A7A6A, 0.8f + n(x / 2, y / 2, 99) * 0.25f))
        }
        for (y in 5..13) for (x in 4..11) { val w = 4 - (13 - y) / 3; if (kotlin.math.abs(x - 7.5f) <= w) set(x, y, if (y > 10) rgb(0xFFB040) else rgb(0xFF6A20, 0.8f + n(x, y, 100) * 0.3f)) }
        tile(T.HEARTH_TOP); base(0x5A4A3A, 0.15f, 0.2f, 101); for (y in 3..12) for (x in 3..12) set(x, y, rgb(if ((x + y) % 3 == 0) 0xFFB040 else 0xE0501A, 0.8f + n(x, y, 102) * 0.3f))
        tile(T.ASH); base(0x4A4646, 0.25f, 0.3f, 106); speck(0x2A2828, 0.2f, 107); speck(0x8A3A20, 0.03f, 108)
        tile(T.BASALT); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x34323A, 0.75f + (if (x % 5 == 0) -0.2f else 0f) + n(x, y / 3, 109) * 0.3f))
        tile(T.BASALT_TOP); base(0x3A3840, 0.2f, 0.25f, 110); for (i in 0 until 16) { set(i, 7, rgb(0x24222A)); set(7, i, rgb(0x24222A)) }
        tile(T.EMBER_VENT); base(0x2A2830, 0.2f, 0.2f, 111); for (y in 0 until 16) for (x in 0 until 16) { val d = kotlin.math.abs(x - 7.5f) + kotlin.math.abs(y - 7.5f) * 0.5f + sn(x * 0.4f, y * 0.4f, 112) * 3f; if (d < 4f) set(x, y, rgb(if (d < 2f) 0xFFD060 else 0xFF6A20, 0.85f + n(x, y, 113) * 0.3f)) }
        tile(T.MYCEL_TOP); base(0x6A4A7A, 0.25f, 0.3f, 114); speck(0xB89ACA, 0.08f, 115); speck(0x3A2A4A, 0.1f, 116)
        tile(T.MYCEL_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, if (y < 3 + (n(x, 0, 117) * 2).toInt()) rgb(0x6A4A7A, 0.8f + n(x, y, 118) * 0.3f) else rgb(0x5A3E2A, 0.8f + n(x, y, 119) * 0.3f))
        tile(T.STEM); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xE8E0D0, 0.82f + sn(x * 0.3f, y * 1.5f, 120) * 0.2f))
        tile(T.CAP_RED); base(0xB0302A, 0.15f, 0.25f, 121); for (k in 0 until 6) { val cx = (n(k, 1, 122) * 14).toInt() + 1; val cy = (n(k, 2, 122) * 14).toInt() + 1; set(cx, cy, rgb(0xF0E8D8)); set(cx + 1, cy, rgb(0xF0E8D8)); set(cx, cy + 1, rgb(0xE0D8C8)) }
        tile(T.CAP_BLUE); base(0x3A7AB0, 0.2f, 0.3f, 123); speck(0x9AE0FF, 0.1f, 124); speck(0x1A3A6A, 0.06f, 125)
        tile(T.BLOSSOM); for (y in 0 until 16) for (x in 0 until 16) { val v = n(x, y, 126); set(x, y, if (v < 0.14f) 0 else if (v > 0.9f) rgb(0xFFFFFF) else rgb(if (n(x / 2, y / 2, 127) > 0.6f) 0xF0A8C8 else 0xE888B0, 0.85f + n(x, y, 128) * 0.25f)) }
        tile(T.FARMLAND); for (y in 0 until 16) for (x in 0 until 16) set(x, y, if (y % 4 == 0) rgb(0x3A2614) else rgb(0x5A3A20, 0.8f + n(x, y, 103) * 0.3f))
        tile(T.CROPS); clear(); for (k in 0 until 7) { val x0 = 1 + k * 2; val h = 9 + (n(k, 1, 104) * 5).toInt()
            for (y in 15 downTo 15 - h) set(x0, y, rgb(0x8A9A3A, 0.8f + (15 - y) * 0.02f))
            for (y in 15 - h - 3..15 - h) { set(x0, y, rgb(0xE8C060, 0.85f + n(x0, y, 105) * 0.2f)); set(x0 + 1, y, rgb(0xC8A040, 0.85f)) } }
        // ground scatter and the Aether Age
        tile(T.PEBBLES); clear()
        for (k in 0 until 7) { val cx = 2 + (n(k, 1, 160) * 12).toInt(); val cy = 2 + (n(k, 2, 161) * 12).toInt(); val r = 1.2f + n(k, 3, 162) * 1.6f
            for (y in 0 until 16) for (x in 0 until 16) { val d = kotlin.math.sqrt(((x - cx) * (x - cx) + (y - cy) * (y - cy)).toFloat()); if (d < r) set(x, y, rgb(0x8E8C86, 0.7f + (1f - d / r) * 0.35f + n(x, y, 163) * 0.1f)) } }
        tile(T.BRANCH); clear()
        for (x in 1..14) { val y = 7 + (x - 7) / 4; set(x, y, rgb(0x6B4A2B)); set(x, y + 1, rgb(0x4E3622)) }
        for (k in 0..3) { set(4 + k, 6 - k, rgb(0x6B4A2B)); set(10 + k, 9 + k, rgb(0x5A3E26)) }
        set(5, 3, rgb(0x4A7A2A)); set(6, 3, rgb(0x5A8A3A)); set(13, 12, rgb(0x4A7A2A))
        tile(T.AETHER_LAMP); for (y in 0 until 16) for (x in 0 until 16) { val edge = x < 2 || x > 13 || y < 2 || y > 13
            set(x, y, if (edge) rgb(0xB8902A, 0.8f + n(x, y, 164) * 0.3f) else { val d = kotlin.math.sqrt(((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f))); mix(0xEFFFFF, 0x3AB8E0, (d / 7f).coerceIn(0f, 1f)) }) }
        tile(T.BRASS); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xB8902A, 0.7f + n(x, y, 165) * 0.25f))
        for ((gx, gy, gr) in listOf(Triple(5, 5, 4), Triple(11, 11, 3))) for (y in 0 until 16) for (x in 0 until 16) { val d = kotlin.math.sqrt(((x - gx) * (x - gx) + (y - gy) * (y - gy)).toFloat()); val a = kotlin.math.atan2((y - gy).toFloat(), (x - gx).toFloat())
            if (d < gr + 1 && (d < gr || kotlin.math.sin(a * 8) > 0.2f)) set(x, y, rgb(if (d < 1.2f) 0x3A2A10 else 0xE0B84A, 0.75f + n(x, y, 166) * 0.2f)) }
        tile(T.SKYGLASS); for (y in 0 until 16) for (x in 0 until 16) { val edge = x == 0 || x == 15 || y == 0 || y == 15; set(x, y, if (edge) rgb(0xB8902A, 0.85f + n(x, y, 170) * 0.2f) else mix(0xE8FCFF, 0x5AB8E0, ((x + 15 - y) / 30f + n(x / 3, y / 3, 171) * 0.25f).coerceIn(0f, 1f)).let { c -> if ((x - y + 32) % 9 == 0) mix(c, 0xFFFFFF, 0.6f) else c }) }
        tile(T.FORGE_SIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xB8902A, 0.7f + n(x, y, 167) * 0.25f))
        for (y in 6..13) for (x in 3..12) set(x, y, mix(0xEFFFFF, 0x3A7AE0, (kotlin.math.abs(x - 7.5f) / 5f + (13 - y) / 10f).coerceIn(0f, 1f)))
        tile(T.FORGE_TOP); for (y in 0 until 16) for (x in 0 until 16) { val d = kotlin.math.abs(x - 7.5f) + kotlin.math.abs(y - 7.5f); set(x, y, if (d < 5f) mix(0xEFFFFF, 0x3AB8E0, d / 5f) else rgb(0xB8902A, 0.75f + n(x, y, 168) * 0.2f)) }
        tile(T.CLOCK); for (y in 0 until 16) for (x in 0 until 16) { val d = kotlin.math.sqrt(((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f))); set(x, y, if (d < 6.6f) rgb(0xF0E8D0, 0.9f + n(x, y, 169) * 0.1f) else rgb(0xB8902A, 0.8f)) }
        for (k in 0..4) { set(8, 8 - k, rgb(0x2A2A2A)); set(8 + k / 2, 8, rgb(0x2A2A2A)) }
        for (a in 0 until 12) { val ang = a * 0.5236f; set((7.5f + kotlin.math.cos(ang) * 5.5f).toInt(), (7.5f + kotlin.math.sin(ang) * 5.5f).toInt(), rgb(0x2A2A2A)) }

        tile(T.WAYSTONE); for (y in 0 until 16) for (x in 0 until 16) { val mortar = y % 5 == 4 || (x + (y / 5) * 4) % 8 == 0; set(x, y, if (mortar) rgb(0x4A4A52) else rgb(0x8A8A96, 0.75f + n(x, y, 172) * 0.3f)) }
        for (y in 3..12) { set(7, y, mix(0xEFFFFF, 0x5AE0F0, kotlin.math.abs(y - 7.5f) / 5f)); set(8, y, mix(0xEFFFFF, 0x5AE0F0, kotlin.math.abs(y - 7.5f) / 5f)) }
        for (x in 5..10) set(x, 7, rgb(0x9AF0FF))

        // camp stations and gardens
        tile(T.WELL_TOP); for (y in 0 until 16) for (x in 0 until 16) { val d = kotlin.math.sqrt(((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f))); set(x, y, if (d < 5.2f) rgb(0x2A5A8A, 0.7f + n(x, y, 140) * 0.4f) else rgb(0x8A8A86, 0.75f + n(x, y, 141) * 0.3f)) }
        tile(T.WELL_SIDE); for (y in 0 until 16) for (x in 0 until 16) { val mortar = y % 4 == 3 || (x + (y / 4) * 5) % 8 == 0; set(x, y, if (mortar) rgb(0x4A4A46) else rgb(0x8C8C88, 0.75f + n(x, y, 142) * 0.35f)) }
        for (x in 0 until 16) { set(x, 0, rgb(0x6B4A2B)); set(x, 1, rgb(0x8A6438)) }
        tile(T.SMELTER); for (y in 0 until 16) for (x in 0 until 16) { val mortar = y % 5 == 4 || (x + (y / 5) * 3) % 6 == 0; set(x, y, if (mortar) rgb(0x3A2A22) else rgb(0x9A5A3A, 0.7f + n(x, y, 143) * 0.35f)) }
        for (y in 9 until 15) for (x in 4 until 12) set(x, y, mix(0xFFE070, 0xC03A10, ((y - 9) / 6f + n(x, y, 144) * 0.3f).coerceIn(0f, 1f)))
        tile(T.SMELTER_TOP); for (y in 0 until 16) for (x in 0 until 16) { val d = kotlin.math.abs(x - 7.5f) + kotlin.math.abs(y - 7.5f); set(x, y, if (d < 4f) rgb(0xFF8A30, 0.7f + n(x, y, 145) * 0.5f) else rgb(0x8A5A3A, 0.7f + n(x, y, 146) * 0.3f)) }
        tile(T.TANNING); clear(); for (y in 0 until 16) { set(1, y, rgb(0x6B4A2B)); set(14, y, rgb(0x6B4A2B)) }
        for (x in 1..14) { set(x, 1, rgb(0x8A6438)); set(x, 14, rgb(0x8A6438)) }
        for (y in 3..12) for (x in 3..12) if (n(x, y, 147) > 0.04f) set(x, y, rgb(0xB08458, 0.8f + n(x / 2, y / 2, 148) * 0.3f))
        tile(T.DRYING); clear(); for (y in 0 until 16) { set(1, y, rgb(0x6B4A2B)); set(14, y, rgb(0x6B4A2B)) }
        for (x in 1..14) { set(x, 2, rgb(0x8A6438)); set(x, 8, rgb(0x8A6438)) }
        for (k in 0 until 4) { val x0 = 3 + k * 3; for (y in 3..6 + (k % 2) * 1) set(x0, y, rgb(0xA0403A, 0.8f + n(k, y, 149) * 0.3f)); for (y in 9..12) set(x0 + 1, y, rgb(0x8A3A30, 0.85f)) }
        tile(T.LOOM); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x8A6438, 0.8f + n(x, y, 150) * 0.2f))
        for (y in 2..13) for (x in 2..13) set(x, y, if (x % 2 == 0) rgb(0xE0D8C0, 0.9f) else rgb(0xB8A880, 0.9f))
        for (x in 2..13) { set(x, 7, rgb(0xC84A4A)); set(x, 8, rgb(0xC84A4A)) }
        // ---- other worlds. Ground and stone are painted pale, so each world's own colors can wash over them
        tile(T.LAVA); for (y in 0 until 16) for (x in 0 until 16) { val k = sn(x / 4f, y / 4f, 200) * 0.7f + n(x, y, 201) * 0.3f; set(x, y, mix(0x5A1408, if (k > 0.62f) 0xFFE070 else 0xFF7A1C, ((k - 0.25f) * 1.9f).coerceIn(0f, 1f))) }
        tile(T.CRYSTAL); for (y in 0 until 16) for (x in 0 until 16) { val f = ((x + y) / 3) % 3; set(x, y, rgb(if ((x * 3 + y) % 11 == 0) 0xFFFFFF else 0xBCD8F0, 0.72f + f * 0.14f + n(x / 3, y / 5, 202) * 0.14f)) }
        tile(T.DUST); base(0xBDB8B2, 0.12f, 0.28f, 203); speck(0x8E8A86, 0.05f, 204, 2); for (k in 0 until 3) { val cx = (n(k, 1, 205) * 13).toInt() + 1; val cy = (n(k, 2, 205) * 13).toInt() + 1; set(cx, cy, rgb(0x7E7A76)); set(cx + 1, cy + 1, rgb(0xD8D4CE)) }
        tile(T.CORAL); for (y in 0 until 16) for (x in 0 until 16) { val k = sn(x / 2.2f, y / 2.2f, 206); set(x, y, if (k > 0.55f) rgb(0xFF9AB0, 0.85f + n(x, y, 207) * 0.25f) else rgb(0xC84A78, 0.75f + n(x, y, 207) * 0.3f)) }
        tile(T.FROND); clear(); for (k in 0 until 5) { val x0 = 3 + k * 2.4f; val lean = (k - 2) * 0.32f; for (y in 2 + (k % 2) * 3 until 16) { val xx = (x0 + lean * (15 - y) * 0.55f).toInt(); set(xx, y, rgb(0x9AC0A0, 0.7f + (15 - y) * 0.035f)); if (y % 3 == k % 3) { set(xx - 1, y, rgb(0xC0E0C8)); set(xx + 1, y, rgb(0xC0E0C8)) } } }
        tile(T.BULB); clear(); for (y in 6 until 16) set(7, y, rgb(0x7AA088)); for (y in 9 until 16) set(4 + (y - 9) / 3, y, rgb(0x7AA088)); for (y in 1..6) for (x in 4..10) { val d = (x - 7) * (x - 7) + (y - 4) * (y - 4); if (d < 11) set(x, y, mix(0xFFFFF0, 0xFFC860, d / 11f)) }; for (y in 7..9) for (x in 2..5) if ((x - 3) * (x - 3) + (y - 8) * (y - 8) < 4) set(x, y, rgb(0xFFE8A0))
        tile(T.PODS); clear(); for (y in 4 until 16) { set(7 + (y % 5) / 3, y, rgb(0x6A9A70)) }; for ((cx, cy) in listOf(4 to 6, 10 to 5, 6 to 11, 11 to 11)) for (y in -2..2) for (x in -2..2) if (kotlin.math.abs(x) + kotlin.math.abs(y) < 3) set(cx + x, cy + y, mix(0xFFF0A0, 0xE85A9A, (kotlin.math.abs(x) + kotlin.math.abs(y)) / 3f))
        tile(T.GEAR); for (y in 0 until 16) for (x in 0 until 16) { val dx = x - 7.5f; val dy = y - 7.5f; val d = sqrt(dx * dx + dy * dy); val a = kotlin.math.atan2(dy, dx); val tooth = 6.1f + (if (sin(a * 8) > 0) 1.5f else 0f); set(x, y, if (d < 2f) rgb(0x3A2C1C) else if (d < tooth) rgb(0xC89A48, 0.75f + n(x, y, 208) * 0.25f + (if (d > tooth - 1.2f) 0.15f else 0f)) else rgb(0x4A3A28, 0.8f + n(x, y, 209) * 0.2f)) }
        tile(T.MARBLE); for (y in 0 until 16) for (x in 0 until 16) { val v = sn(x / 6f + sn(y / 4f, 1f, 210) * 1.6f, y / 7f, 211); set(x, y, rgb(if (v in 0.47f..0.52f) 0xC4C6CE else 0xF2F2F4, 0.95f + n(x, y, 212) * 0.05f)) }
        tile(T.OBSIDIAN); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(if ((x + y * 2 + (n(x / 4, y / 4, 213) * 9).toInt()) % 13 == 0) 0x5A5A78 else 0x1E1E28, 0.8f + n(x / 2, y / 2, 214) * 0.5f))
        tile(T.FLESH); base(0xD89A90, 0.1f, 0.35f, 215); for (y in 0 until 16) for (x in 0 until 16) if (sn(x / 3f, y / 3f, 216) in 0.48f..0.53f) set(x, y, rgb(0xA85A5E))
        tile(T.EYE); base(0xD89A90, 0.1f, 0.3f, 215); for (y in 0 until 16) for (x in 0 until 16) { val dx = (x - 7.5f) / 7f; val dy = (y - 7.5f) / 4.6f; val d = dx * dx + dy * dy; val r = sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)); if (d < 1f) set(x, y, if (r < 1.7f) rgb(0x0A0A0E) else if (r < 3.7f) mix(0xFFD060, 0x3A7A4A, (r - 1.7f) / 2f) else rgb(0xF6F0E6)) else if (d < 1.35f) set(x, y, rgb(0x7A2E38)) }
        tile(T.OBELISK); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x2A2E3E, 0.8f + n(x, y, 217) * 0.25f)); for (k in 0 until 4) for (x in 4..11) if (n(x, k, 218) > 0.45f) set(x, 2 + k * 4, rgb(0x5A6A9A))
        tile(T.OBELISK_LIT); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x2E3450, 0.85f + n(x, y, 217) * 0.25f)); for (k in 0 until 4) for (x in 4..11) if (n(x, k, 218) > 0.45f) { set(x, 2 + k * 4, rgb(0xC8FFFF)); set(x, 3 + k * 4, rgb(0x5AC8F0)) }
        tile(T.HEART); for (y in 0 until 16) for (x in 0 until 16) { val d = sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)); set(x, y, mix(0xFFFFF0, 0xFF6AB0, ((d - 1f) / 9f + n(x, y, 219) * 0.12f).coerceIn(0f, 1f))) }
        ore(T.STONE, T.STAR_ORE, 220); blobs(0xBFD8FF, rgb(0xFFFFFF), 6, 221)
        tile(T.HULL); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(if (y % 8 == 0 || x % 8 == 0) 0x6A7280 else 0xAEB6C2, 0.9f + n(x, y / 2, 222) * 0.14f)); for ((x, y) in listOf(2 to 2, 10 to 2, 2 to 10, 10 to 10)) set(x, y, rgb(0x5A6270))
        tile(T.CONSOLE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x2A3040, 0.9f + n(x, y, 223) * 0.15f)); for (y in 2..9) for (x in 2..13) set(x, y, mix(0x0A2A3A, 0x5AE0F0, if ((x + y * 3) % 7 == 0) 0.9f else 0.15f + n(x, y, 224) * 0.15f)); for (x in 3..12 step 3) set(x, 12, rgb(if (x % 2 == 0) 0xFF8A4A else 0x8AF07A))
        tile(T.CLOUD); base(0xF4F6FC, 0.03f, 0.1f, 225)
        tile(T.LENS); for (y in 0 until 16) for (x in 0 until 16) { val d = sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)); set(x, y, if (d < 6f) mix(0xEAFBFF, 0x3A8AC8, d / 6f) else rgb(0xB8902A, 0.85f)) }
        // ---- under the sea. Plants are painted pale enough for each world's sea to wash its own colors over them
        tile(T.KELP); clear(); for (y in 0 until 16) { val c = 7 + (sin(y * 0.785f) * 1.5f).toInt(); set(c, y, rgb(0x375029)); set(c + 1, y, rgb(0x4B6536)) }
        for ((y0, s) in listOf(2 to 1, 6 to -1, 10 to 1, 14 to -1)) for (q in 0..5) { val x = 7 + s * (q + 1); val yy = y0 - q / 2; val w = if (q in 1..3) 1 else 0; for (v in -w..w) set(x, yy + v, rgb(0x557036, 0.75f + q * 0.07f + n(x, yy, 301) * 0.15f)) }
        tile(T.KELP_TOP); clear(); for (y in 5 until 16) { set(7, y, rgb(0x415B2C)); set(8, y, rgb(0x557039)) }; for (k in 0 until 6) { val a = -2.8f + k * 0.5f; for (q in 1..6) { val x = (7.5f + cos(a) * q * 1.15f).toInt(); val y = (6f + sin(a) * q).toInt() + q / 3; set(x, y, rgb(0x688443, 0.8f + n(x, y, 302) * 0.25f)); set(x + 1, y, rgb(0x4B6531)) } }
        tile(T.SEAGRASS); clear(); for (k in 0 until 7) { val x0 = 1 + k * 2 + k % 2; val h = 6 + (n(k, 1, 303) * 9).toInt(); for (y in 15 downTo 15 - h) set((x0 + sin((15 - y) * 0.45f + k) * 1.1f).toInt(), y, rgb(0x5AB07A, 0.65f + (15 - y) * 0.035f)) }
        tile(T.SEA_FAN); clear(); for (y in 12 until 16) { set(7, y, rgb(0x8A3A6A)); set(8, y, rgb(0xA04A7A)) }; for (y in 0 until 13) for (x in 0 until 16) { val dx = x - 7.5f; val dy = y - 11f; val d = sqrt(dx * dx + dy * dy); val a = kotlin.math.atan2(dy, dx); if (d < 10.5f + n(x, y, 304) * 1.5f && dy < 1f && (abs(sin(a * 9f)) > 0.72f || d.toInt() % 3 == 0)) set(x, y, rgb(0xE070B0, 0.7f + d * 0.035f)) }
        tile(T.ANEMONE); clear(); for (y in 11 until 16) for (x in 4..11) set(x, y, rgb(0xB04A4A, 0.7f + n(x, y, 305) * 0.3f)); for (k in 0 until 8) { val x0 = 3 + k * 1.35f; val l = (k - 3.5f) * 0.28f; val h = 7 + (n(k, 2, 306) * 4).toInt(); for (q in 0..h) { val x = (x0 + l * q * 0.7f + sin(q * 0.9f + k) * 0.6f).toInt(); set(x, 11 - q, if (q > h - 2) rgb(0xFFF0B0) else rgb(0xF08A7A, 0.8f + q * 0.03f)) } }
        tile(T.GLOWWEED); clear(); for (k in 0 until 4) { val x0 = 3 + k * 3; val h = 8 + (n(k, 3, 307) * 6).toInt(); for (q in 0..h) { val x = (x0 + sin(q * 0.6f + k * 2) * 1.2f).toInt(); set(x, 15 - q, rgb(0x2A8A9A, 0.8f)); if (q % 4 == 3 || q == h) { set(x, 15 - q, rgb(0xE8FFFF)); set(x + 1, 15 - q, rgb(0x7AF0FF)); set(x - 1, 15 - q, rgb(0x7AF0FF)); set(x, 14 - q, rgb(0xAAFFFF)) } } }
        tile(T.TUBEWORM); clear(); for (k in 0 until 5) { val x0 = 1 + k * 3; val h = 5 + (n(k, 4, 308) * 8).toInt(); for (y in 15 downTo 15 - h) { set(x0, y, rgb(0xE8E4DA, 0.8f)); set(x0 + 1, y, rgb(0xC8C2B6, 0.8f)) }; for (y in 15 - h - 3..15 - h) { set(x0, y, rgb(0xF04030)); set(x0 + 1, y, rgb(0xC82A24)); if (y == 15 - h - 2) { set(x0 - 1, y, rgb(0xFF6A50)); set(x0 + 2, y, rgb(0xFF6A50)) } } }
        tile(T.BRAIN_CORAL); for (y in 0 until 16) for (x in 0 until 16) { val v = sin(x * 0.9f + sn(x / 4f, y / 4f, 309) * 7f) + sin(y * 0.9f + sn(y / 4f, x / 4f, 310) * 7f); set(x, y, rgb(if (v > 0.25f) 0xF0C878 else 0xA87838, 0.85f + n(x, y, 311) * 0.18f)) }
        tile(T.FIRE_CORAL); for (y in 0 until 16) for (x in 0 until 16) { val k = sn(x / 2f, y / 3f, 312); set(x, y, rgb(if (k > 0.56f) 0xFFB050 else 0xE0582A, 0.8f + n(x, y, 313) * 0.25f)) }; speck(0xFFE8A0, 0.05f, 314)
        tile(T.BLUE_CORAL); for (y in 0 until 16) for (x in 0 until 16) { val k = sn(x / 2.4f, y / 2.4f, 315); set(x, y, rgb(if (k > 0.55f) 0x8AC8FF else 0x3A62C8, 0.8f + n(x, y, 316) * 0.25f)) }
        tile(T.GLOW_CORAL); for (y in 0 until 16) for (x in 0 until 16) { val k = sn(x / 2.2f, y / 2.2f, 317); set(x, y, mix(0x2A7A8A, 0xE8FFF8, ((k - 0.4f) * 3.4f).coerceIn(0f, 1f))) }
        tile(T.SPONGE); base(0xD8A84A, 0.12f, 0.25f, 318); for (y in 0 until 16) for (x in 0 until 16) if (n(x / 2, y / 2, 319) < 0.26f) set(x, y, rgb(0x7A5420, 0.8f + n(x, y, 320) * 0.3f))
        tile(T.SMOKER); base(0x2E2A2C, 0.25f, 0.3f, 321); for (y in 0 until 16) for (x in 0 until 16) { val v = sn(x / 3f, y / 6f, 322); if (v in 0.47f..0.53f) set(x, y, rgb(if (n(x, y, 323) > 0.4f) 0xFF7A2A else 0xFFC050)) }
        tile(T.NODULES); clear(); for (k in 0 until 6) { val cx = 2 + (n(k, 1, 324) * 12).toInt(); val cy = 11 + (n(k, 2, 324) * 3).toInt(); val r = 1.4f + n(k, 3, 324) * 1.4f; for (y in 6 until 16) for (x in 0 until 16) { val d = sqrt(((x - cx) * (x - cx) + (y - cy) * (y - cy)).toFloat()); if (d < r) set(x, y, rgb(if (d < r * 0.4f) 0xC8C0E8 else 0x5A5468, 0.8f + n(x, y, 325) * 0.3f)) } }
        tile(T.CLAM); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(if (((x * 5 + y) / 6) % 2 == 0) 0xE0D4C4 else 0xB89CA8, 0.82f + n(x, y, 326) * 0.2f))
        tile(T.OOZE); base(0x5A564E, 0.12f, 0.35f, 327); speck(0x7A7468, 0.06f, 328); speck(0x3A3834, 0.05f, 329, 2)
        tile(T.PGLASS); for (y in 0 until 16) for (x in 0 until 16) { val e = x == 0 || x == 15 || y == 0 || y == 15; val shine = (x + y in 9..11) || (x + y == 20); set(x, y, if (e) rgb(0xB8902A, 0.85f + n(x, y, 330) * 0.2f, 255) else argb(if (shine) 110 else 42, 190, 235, 245)) }
        tile(T.SEA_LILY); clear(); for (y in 6 until 16) set(7 + (y % 6) / 4, y, rgb(0xC8C0A8)); for (k in 0 until 9) { val a = -3.14f + k * 0.3927f; for (q in 1..6) { val x = (7.5f + cos(a) * q).toInt(); val y = (6f + sin(a) * q * 0.9f).toInt(); set(x, y, rgb(if (q > 4) 0xFFF0C8 else 0xE8C878, 0.85f + n(x, y, 331) * 0.15f)) } }
        tile(T.OLD_BONE); base(0xDCD4BE, 0.08f, 0.2f, 332); for (y in 0 until 16) for (x in 0 until 16) if (sn(x / 2f, y / 7f, 333) in 0.48f..0.52f) set(x, y, rgb(0xA89C80))
        tile(T.HATCH); for (y in 0 until 16) for (x in 0 until 16) { val d = sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)); set(x, y, if (d < 6.6f) (if (d > 5.2f) rgb(0xE0B84A) else rgb(0x6A8290, 0.9f + n(x, y, 334) * 0.15f)) else rgb(0x4A5662)) }
        tile(T.SUNKEN); for (y in 0 until 16) for (x in 0 until 16) { val m = y % 8 == 7 || (x + (y / 8) * 8) % 16 == 0; val k = sn(x / 3f, y / 3f, 335); set(x, y, if (m) rgb(0x24403E) else if (k > 0.62f) rgb(0x5A8A5A, 0.75f + n(x, y, 336) * 0.25f) else rgb(0x5E8A88, 0.75f + n(x, y, 337) * 0.25f)) }
        tile(T.SUNKEN_LIT); for (y in 0 until 16) for (x in 0 until 16) { val dx = abs(x - 7.5f); val dy = abs(y - 7.5f); val r = dx + dy; set(x, y, if (r in 5f..6.6f || r < 2f) rgb(0xD8FFF4) else if (r < 5f) mix(0x5AE8D0, 0x2A6A6A, (r - 2f) / 3f) else rgb(0x4E7674, 0.8f + n(x, y, 338) * 0.2f)) }
        tile(T.TIDE_BELL); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(if (y % 5 == 1) 0xF0D890 else if (n(x / 2, y / 2, 339) > 0.72f) 0x4A9A8A else 0xB08A3A, 0.8f + n(x, y, 340) * 0.25f))
        // ---- in the caves
        tile(T.MOSS); base(0x74787C, 0.16f, 0.25f, 341); for (y in 0 until 16) for (x in 0 until 16) { val k = sn(x / 3.4f, y / 3.4f, 342); if (k > 0.44f) set(x, y, rgb(if (n(x, y, 343) > 0.7f) 0x7AA84A else 0x56843A, 0.75f + k * 0.4f)) }
        tile(T.GLOWWORMS); clear(); for (k in 0 until 6) { val x0 = 1 + k * 5 / 2 + k % 2; val h = 5 + (n(k, 1, 344) * 10).toInt(); for (y in 0..h) if (y % 3 != 2 || y == h) set(x0, y, rgb(0x4A7C8C, 0.8f + y * 0.02f)); set(x0, h, rgb(0xF0FFFF)); set(x0 + 1, h, rgb(0x8AF4FF)); set(x0 - 1, h, rgb(0x8AF4FF)); set(x0, min(15, h + 1), rgb(0x8AF4FF)); set(x0, h / 2, rgb(0x9AF0FF)) }
        tile(T.DRIP); for (y in 0 until 16) for (x in 0 until 16) { val v = sn(x / 2f, y / 9f, 345); set(x, y, rgb(if (v > 0.6f) 0xC8BEAC else if (v < 0.4f) 0x877E72 else 0xA89E90, 0.85f + n(x, y, 346) * 0.18f)) }
        tile(T.WEB); clear(); for (k in 0 until 8) { val a = k * 0.7854f + 0.2f; for (q in 0..10) set((7.5f + cos(a) * q).toInt(), (7.5f + sin(a) * q).toInt(), rgb(0xE4E8EC, 0.95f)) }; for (r in intArrayOf(3, 5, 7)) for (q in 0 until 40) { val a = q * 0.157f; val rr = r - abs(sin(a * 4f - 0.4f)) * 1.2f; set((7.5f + cos(a) * rr).toInt(), (7.5f + sin(a) * rr).toInt(), rgb(0xD4DAE0, 0.9f)) }
        tile(T.TREASURE); base(0xD8A02A, 0.3f, 0.3f, 347); for (y in 0 until 16) for (x in 0 until 16) { val v = n(x / 2, y / 2, 348); if (v > 0.72f) set(x, y, rgb(0xFFE07A, 0.9f + n(x, y, 349) * 0.1f)) else if (v < 0.05f) set(x, y, rgb(0xC83A5A)) else if (v < 0.09f) set(x, y, rgb(0x3AA0D8)) else if (v < 0.12f) set(x, y, rgb(0x4AC87A)) else if ((x + y) % 4 == 0) set(x, y, rgb(0x9A6A14)) }
        for ((t, c) in listOf(T.GEM_V to intArrayOf(0x7A3AD8, 0xB878FF, 0xF4DCFF), T.GEM_C to intArrayOf(0x1E8AC8, 0x5AD8FF, 0xE4FFFF))) { tile(t); for (y in 0 until 16) for (x in 0 until 16) { val face = ((x * 2 + y) / 9) % 3; val v = 0.86f + n(x / 3, y / 4, 355) * 0.22f; set(x, y, if ((x * 2 + y) % 9 == 0) rgb(c[2]) else if (n(x, y, 356) > 0.985f) rgb(c[2]) else rgb(c[if (face == 1) 1 else if (face == 0) 0 else 1], if (face == 2) v * 0.82f else v)) } }
        tile(T.GEM_ROCK); base(0x74787C, 0.16f, 0.25f, 357); for (k in 0 until 5) { val cx = 2 + (n(k, 1, 358) * 12).toInt(); val cy = 3 + (n(k, 2, 358) * 11).toInt(); val v = k % 2 == 0; for (q in -2..2) { set(cx, cy + q, rgb(if (q < 0) (if (v) 0xF4DCFF else 0xE4FFFF) else if (v) 0xB878FF else 0x5AD8FF)); if (q > -2 && q < 2) { set(cx + 1, cy + q, rgb(if (v) 0x8A4AE0 else 0x2E9AD8)); if (q == 0) set(cx - 1, cy, rgb(if (v) 0xD8A8FF else 0xA8F0FF)) } } }
        for (t in intArrayOf(T.PAINT_HUNT, T.PAINT_HANDS, T.PAINT_STARS)) { tile(t); base(0xB49A78, 0.12f, 0.25f, 350); speck(0x967C5C, 0.07f, 351) }
        run { val red = 0x9A3218; val dark = 0x3A221A; val ochre = 0xD88A2A
            tile(T.PAINT_HUNT); for ((x, y) in listOf(3 to 6, 4 to 5, 5 to 5, 6 to 5, 7 to 5, 8 to 5, 9 to 5, 4 to 6, 5 to 6, 6 to 6, 7 to 6, 8 to 6, 9 to 6, 10 to 5, 11 to 4, 12 to 4, 12 to 3, 11 to 2, 13 to 2, 4 to 7, 4 to 8, 6 to 7, 8 to 7, 9 to 7, 9 to 8, 6 to 8)) set(x, y, rgb(red, 0.9f + n(x, y, 352) * 0.25f)); for ((x, y) in listOf(3 to 10, 3 to 11, 3 to 12, 2 to 13, 4 to 13, 2 to 11, 4 to 11, 5 to 10, 6 to 9, 12 to 10, 12 to 11, 12 to 12, 11 to 13, 13 to 13, 11 to 11, 13 to 11, 10 to 10)) set(x, y, rgb(dark, 0.95f))
            tile(T.PAINT_HANDS); for ((ox, oy, c) in listOf(Triple(1, 1, red), Triple(9, 6, ochre), Triple(2, 9, dark))) { for (y in 3..5) for (x in 1..4) set(ox + x, oy + y, rgb(c, 0.85f + n(x + ox, y + oy, 353) * 0.3f)); for (k in 1..4) { set(ox + k, oy + 2, rgb(c)); if (k != 1 && k != 4 || n(k, ox, 354) > 0.3f) set(ox + k, oy + 1, rgb(c)); if (k == 2 || k == 3) set(ox + k, oy, rgb(c)) }; set(ox, oy + 4, rgb(c)); set(ox, oy + 3, rgb(c)) }
            tile(T.PAINT_STARS); for (q in 0 until 60) { val a = q * 0.2f; val r = 0.4f + q * 0.075f; set((8f + cos(a) * r).toInt(), (8f + sin(a) * r).toInt(), rgb(if (q % 9 < 5) ochre else red, 0.95f)) }; for ((x, y) in listOf(1 to 2, 13 to 1, 14 to 13, 2 to 13, 1 to 8, 14 to 7)) { set(x, y, rgb(0xF0E8D0)); set(x + 1, y, rgb(dark)); set(x - 1, y, rgb(dark)); set(x, y - 1, rgb(dark)); set(x, y + 1, rgb(dark)) } }
        // cloth, hides and metal for the camp's furniture
        tile(T.STEEL); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0x8E969E, 0.72f + n(x, y / 3, 180) * 0.35f)); for (x in 0 until 16) set(x, 0, rgb(0xC8D0D8))
        tile(T.HIDE); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xC09468, 0.82f + n(x / 3, y / 3, 181) * 0.3f)); for (k in 0 until 9) set((n(k, 1, 182) * 14).toInt() + 1, (n(k, 2, 182) * 14).toInt() + 1, rgb(0x8A6238))
        tile(T.JERKY); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(if (n(x, y / 2, 183) < 0.18f) 0xE0A890 else 0xA8402E, 0.8f + n(x, y, 184) * 0.3f))
        tile(T.WARP); for (y in 0 until 16) for (x in 0 until 16) set(x, y, if (x % 2 == 0) rgb(0xF2EAD2, 0.92f + n(x, y, 185) * 0.1f) else rgb(0x9A8A68, 0.85f))
        tile(T.WEAVE); for (y in 0 until 16) for (x in 0 until 16) { val band = (y / 2) % 6; val c = when (band) { 0 -> 0xC84A4A; 1, 5 -> 0xE8DCC0; 2, 4 -> 0x3A7A9A; else -> 0xE0A840 }; set(x, y, rgb(if (band == 3 && x % 4 < 2) 0xC84A4A else c, 0.88f + ((x + y) % 2) * 0.12f)) }
        tile(T.CANVAS); for (y in 0 until 16) for (x in 0 until 16) set(x, y, rgb(0xE6DCC4, 0.86f + n(x, y, 186) * 0.1f + ((x + y) % 2) * 0.05f))
        tile(T.DEEP); for (y in 0 until 16) for (x in 0 until 16) { val a = kotlin.math.atan2(y - 7.5f, x - 7.5f); val d = kotlin.math.sqrt((x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)); val k = kotlin.math.sin(a * 3f + d * 0.9f) * 0.5f + 0.5f; set(x, y, mix(0x1A0E3A, if (n(x, y, 187) > 0.93f) 0xFFFFFF else 0x9A5AE8, k * (1f - d / 14f))) }
        tile(T.GATE); clear(); for (y in 0 until 16) { set(0, y, rgb(0x6B4A2B)); set(1, y, rgb(0x8A6438)); set(14, y, rgb(0x8A6438)); set(15, y, rgb(0x6B4A2B)) }
        for (x in 0 until 16) { set(x, 2, rgb(0x9A7448)); set(x, 3, rgb(0x6B4A2B)); set(x, 12, rgb(0x9A7448)); set(x, 13, rgb(0x6B4A2B)) }
        for (k in 0 until 12) { set(2 + k, 3 + k * 9 / 12, rgb(0x9A7448)); set(3 + k, 3 + k * 9 / 12, rgb(0x6B4A2B)) }
        for (y in 0 until 16) for (x in 5..10) if (x % 3 == 0) set(x, y, rgb(0x8A6438))
        tile(T.GATE_OPEN); clear(); for (y in 0 until 16) { set(0, y, rgb(0x6B4A2B)); set(1, y, rgb(0x8A6438)); set(14, y, rgb(0x8A6438)); set(15, y, rgb(0x6B4A2B)) }
        tile(T.SPIKES); clear(); for (k in 0 until 5) { val x0 = 1 + k * 3; for (y in 6 until 16) { val w = (y - 6) / 4; for (dx in -w..w) set(x0 + dx, y, rgb(if (y < 9) 0xC8C8C0 else 0x7A5A38, 0.8f + n(k, y, 151) * 0.2f)) } }
        tile(T.SPROUT); clear(); for (k in 0 until 6) { val x0 = 1 + k * 2 + (k % 2); val h = 3 + (n(k, 3, 152) * 4).toInt(); for (y in 15 downTo 15 - h) set(x0, y, rgb(0x5AA040, 0.8f + (15 - y) * 0.04f)); set(x0 + 1, 15 - h, rgb(0x7AC050)) }
        tile(T.ROOTS); clear(); for (k in 0 until 5) { val x0 = 1 + k * 3; for (y in 6 until 13) { set(x0, y, rgb(0x4A9A3A, 0.8f + n(k, y, 153) * 0.2f)); set(x0 + 1, y - 2, rgb(0x6AB848)) }
            for (y in 12..15) { set(x0, y, rgb(0xE06A2A, 0.9f)); set(x0 + 1, y, rgb(0xC0501A, 0.9f)) } }
        tile(T.FENCE); clear(); for (y in 0 until 16) { set(1, y, rgb(0x8A6438)); set(2, y, rgb(0x6B4A2B)); set(13, y, rgb(0x8A6438)); set(14, y, rgb(0x6B4A2B)) }
        for (x in 0 until 16) { set(x, 4, rgb(0x9A7448)); set(x, 5, rgb(0x6B4A2B)); set(x, 10, rgb(0x9A7448)); set(x, 11, rgb(0x6B4A2B)) }
        return px
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)

    /**
     * A softer, painted version of the atlas at twice the size: each tile is doubled with Scale2x (which rounds
     * stair-step edges into smooth curves) and then gently blended, so textures read as brushwork rather than
     * pixels. Alpha stays crisp enough for leaves and plants to cut out cleanly.
     */
    /** One small picture for each tile, and smaller and smaller ones of it for seeing from far off. Holes stay as big as they were. */
    fun layers(px: IntArray, side: Int): List<IntArray> {
        val w = side * COLS; val n = COLS * ROWS; var cur = IntArray(n * side * side)
        for (t in 0 until n) for (y in 0 until side) for (x in 0 until side) cur[(t * side + y) * side + x] = px[((t / COLS) * side + y) * w + (t % COLS) * side + x]
        val out = ArrayList<IntArray>(); out += cur; var s = side
        val hole = FloatArray(n) { t -> var k = 0; for (i in 0 until side * side) if ((cur[t * side * side + i] ushr 24) >= 128) k++; k.toFloat() / (side * side) }
        while (s > 1) { val h = s / 2; val nx = IntArray(n * h * h)
            for (t in 0 until n) { for (y in 0 until h) for (x in 0 until h) { var a = 0; var r = 0; var g = 0; var b = 0; var wt = 0
                for (k in 0..3) { val c = cur[(t * s + y * 2 + (k shr 1)) * s + x * 2 + (k and 1)]; val q = (c ushr 24); val m = q + 1; a += q; r += ((c shr 16) and 255) * m; g += ((c shr 8) and 255) * m; b += (c and 255) * m; wt += m }
                nx[(t * h + y) * h + x] = ((a / 4) shl 24) or ((r / wt) shl 16) or ((g / wt) shl 8) or (b / wt) }
                // keep as much of a leaf as there was before
                val want = hole[t]; if (want > 0.02f && want < 0.98f) { val o = t * h * h; val v = IntArray(h * h) { nx[o + it] ushr 24 }; v.sort(); val cut = v[((1f - want) * (h * h)).toInt().coerceIn(0, h * h - 1)].coerceAtLeast(1); for (i in 0 until h * h) { val c = nx[o + i]; val q = (((c ushr 24) * 132) / cut).coerceAtMost(255); nx[o + i] = (q shl 24) or (c and 0xFFFFFF) } } }
            out += nx; cur = nx; s = h }
        return out
    }
    /** A cloudy little square that joins up with itself on every side. */
    fun noise(n: Int = 128): ByteArray { val f = FloatArray(n * n); var amp = 0.5f; var cell = 8
        for (o in 0 until 4) { for (y in 0 until n) for (x in 0 until n) { val u = x.toFloat() / n * cell; val v = y.toFloat() / n * cell; val i = u.toInt(); val j = v.toInt(); var a = u - i; var b = v - j; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b)
            fun h(p: Int, q: Int) = Noise.hash(Math.floorMod(p, cell), Math.floorMod(q, cell), 91 + o, 4242)
            f[y * n + x] += amp * ((h(i, j) * (1 - a) + h(i + 1, j) * a) * (1 - b) + (h(i, j + 1) * (1 - a) + h(i + 1, j + 1) * a) * b) }; amp *= 0.5f; cell *= 2 }
        val lo = f.min(); val hi = f.max(); return ByteArray(n * n) { ((f[it] - lo) / (hi - lo) * 255f).toInt().toByte() } }

    fun painted(src: IntArray): IntArray {
        val w2 = W * 2; val h2 = H * 2
        val out = IntArray(w2 * h2)
        fun at(x: Int, y: Int, tx0: Int, ty0: Int): Int { val cx = x.coerceIn(tx0, tx0 + TILE - 1); val cy = y.coerceIn(ty0, ty0 + TILE - 1); return src[cy * W + cx] }
        for (ty in 0 until ROWS) for (tx in 0 until COLS) {
            val x0 = tx * TILE; val y0 = ty * TILE
            for (y in y0 until y0 + TILE) for (x in x0 until x0 + TILE) {
                val p = src[y * W + x]
                val a = at(x, y - 1, x0, y0); val b = at(x + 1, y, x0, y0); val c = at(x - 1, y, x0, y0); val d = at(x, y + 1, x0, y0)
                val e0 = if (c == a && c != d && a != b) a else p
                val e1 = if (a == b && a != c && b != d) b else p
                val e2 = if (d == c && d != b && c != a) c else p
                val e3 = if (b == d && b != a && d != c) d else p
                val ox = x * 2; val oy = y * 2
                out[oy * w2 + ox] = e0; out[oy * w2 + ox + 1] = e1; out[(oy + 1) * w2 + ox] = e2; out[(oy + 1) * w2 + ox + 1] = e3
            }
        }
        // a light blend inside each tile: 60% the pixel, 40% its four neighbors (color only where opaque)
        val res = out.copyOf()
        val T2 = TILE * 2
        for (y in 0 until h2) for (x in 0 until w2) {
            val c = out[y * w2 + x]; if ((c ushr 24) < 128) continue
            val tx0 = (x / T2) * T2; val ty0 = (y / T2) * T2
            var r = 0; var g = 0; var bl = 0; var n = 0
            for ((dx, dy) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val nx = x + dx; val ny = y + dy
                if (nx < tx0 || nx >= tx0 + T2 || ny < ty0 || ny >= ty0 + T2) continue
                val o = out[ny * w2 + nx]; if ((o ushr 24) < 128) continue
                r += (o shr 16) and 255; g += (o shr 8) and 255; bl += o and 255; n++
            }
            if (n == 0) continue
            val cr = (c shr 16) and 255; val cg = (c shr 8) and 255; val cb = c and 255
            res[y * w2 + x] = (c and 0xFF000000.toInt()) or ((cr * 6 / 10 + r * 4 / 10 / n) shl 16) or ((cg * 6 / 10 + g * 4 / 10 / n) shl 8) or (cb * 6 / 10 + bl * 4 / 10 / n)
        }
        return res
    }

    /** Average color of a tile (for the map and particles). */
    fun average(atlas: IntArray, tileIndex: Int): Int {
        val x0 = (tileIndex % COLS) * TILE; val y0 = (tileIndex / COLS) * TILE
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (y in 0 until TILE) for (x in 0 until TILE) {
            val c = atlas[(y0 + y) * W + x0 + x]
            if ((c ushr 24) < 40) continue
            r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255; n++
        }
        if (n == 0) return 0xFF000000.toInt()
        return argb(255, (r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    @Suppress("unused") private fun unused() = max(min(cos(0f), 1f), 0f)
}
