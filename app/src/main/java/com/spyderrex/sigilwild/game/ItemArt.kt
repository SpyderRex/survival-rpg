package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Atlas
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Noise

/** 16x16 pixel-art icons for every item, painted from templates. Blocks reuse their atlas tile. */
object ItemArt {
    private fun c(rgb: Long, a: Int = 255): Int = ((a shl 24) or (rgb.toInt() and 0xFFFFFF))
    private fun shade(col: Int, m: Float): Int {
        val r = (((col shr 16) and 255) * m).toInt().coerceIn(0, 255); val g = (((col shr 8) and 255) * m).toInt().coerceIn(0, 255); val b = ((col and 255) * m).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private val WOOD = c(0x8A6438); private val DARK = c(0x2A2420)

    fun icon(id: Int, atlas: IntArray): IntArray {
        val px = IntArray(256)
        if (id in 1 until 128) {
            val tile = I.def(id).icon
            val x0 = (tile % Atlas.COLS) * 16; val y0 = (tile / Atlas.COLS) * 16
            for (y in 0 until 16) for (x in 0 until 16) px[y * 16 + x] = atlas[(y0 + y) * Atlas.W + x0 + x]
            return px
        }
        fun p(x: Int, y: Int, col: Int) { if (x in 0..15 && y in 0..15) px[y * 16 + x] = col }
        fun line(x0: Int, y0: Int, x1: Int, y1: Int, col: Int, w: Int = 1) {
            val n = maxOf(kotlin.math.abs(x1 - x0), kotlin.math.abs(y1 - y0), 1)
            for (i in 0..n) { val x = x0 + (x1 - x0) * i / n; val y = y0 + (y1 - y0) * i / n; for (k in 0 until w) p(x + k, y, col) }
        }
        fun disc(cx: Float, cy: Float, r: Float, col: Int, hi: Int? = null) {
            for (y in 0 until 16) for (x in 0 until 16) {
                val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                if (dx * dx + dy * dy <= r * r) p(x, y, if (hi != null && dx + dy < -r * 0.6f) hi else shade(col, 0.9f + Noise.hash(x, y, id) * 0.2f))
            }
        }
        val d = I.def(id)
        val main = c(d.color)
        fun handle() = line(3, 13, 9, 7, WOOD, 2)
        fun pick() { handle(); line(4, 3, 8, 3, main, 1); line(8, 3, 12, 7, main, 2); line(3, 4, 4, 3, main); line(11, 8, 12, 9, main); p(9, 4, shade(main, 1.2f)) }
        fun axe() { handle(); for (y in 3..8) for (x in 8..12) if (x - 8 + (y - 3) / 2 < 5) p(x, y, shade(main, 0.9f + (x - 8) * 0.06f)) }
        fun shovel() { handle(); for (y in 2..6) for (x in 9..13) if ((x - 11) * (x - 11) + (y - 4) * (y - 4) <= 5) p(x, y, main) }
        fun sword() { line(3, 13, 5, 11, WOOD, 2); line(3, 10, 7, 14, shade(main, 0.7f)); for (i in 0 until 8) { p(6 + i, 9 - i, main); p(7 + i, 9 - i, shade(main, 0.8f)) } ; p(13, 2, c(0xFFFFFF)) }
        fun bottle(liquid: Int) {
            for (y in 5..14) for (x in 4..11) { val r = if (y < 8) 2 else 4; if (kotlin.math.abs(x - 7.5f) <= r) p(x, y, if (y > 8) shade(liquid, 0.85f + (11 - x) * 0.03f) else c(0xCFE8F2, 140)) }
            for (x in 6..9) p(x, 3, c(0x8A6438)); p(5, 9, c(0xFFFFFF, 180))
        }
        when (id) {
            I.STICK -> line(4, 13, 11, 2, WOOD, 2)
            I.COAL -> { disc(8f, 9f, 5f, c(0x2A2A30), c(0x4A4A55)); p(6, 7, c(0x6A6A75)) }
            I.IRON -> { for (y in 6..11) for (x in 2..13) if (x - 2 >= (11 - y) / 2 && 13 - x >= (11 - y) / 2) p(x, y, shade(main, 0.8f + (11 - y) * 0.05f)) }
            I.AETHER -> { for (y in 2..14) for (x in 3..12) { val w = 5 - kotlin.math.abs(y - 8) * 5 / 6; if (kotlin.math.abs(x - 7.5f) <= w) p(x, y, if (x < 8) c(0xE6FBFF) else main) } }
            I.VIAL -> bottle(c(0xCFE8F2, 80))
            I.FIBER -> { for (k in 0..3) line(3 + k * 3, 14, 5 + k * 2, 2 + k, shade(main, 0.8f + k * 0.08f)) }
            I.HIDE -> { for (y in 3..13) for (x in 3..12) if (!((x == 3 || x == 12) && (y == 3 || y == 13))) p(x, y, shade(main, 0.85f + Noise.hash(x, y, 5) * 0.2f)) }
            I.BONE -> { line(4, 12, 11, 4, main, 2); disc(4f, 12.5f, 1.8f, main); disc(12f, 4f, 1.8f, main) }
            I.RAW_MEAT, I.COOKED_MEAT -> { disc(8f, 8f, 5f, main, shade(main, 1.25f)); line(11, 11, 14, 14, c(0xE8E0C8), 2) }
            I.GLIMMER -> { for (y in 0 until 16) for (x in 0 until 16) { val dx = kotlin.math.abs(x - 7.5f); val dy = kotlin.math.abs(y - 7.5f); if (dx * dy < 1.5f && dx + dy < 7f || dx + dy < 2.5f) p(x, y, if (dx + dy < 2.5f) c(0xFFFFFF) else main) } }
            I.ECHO -> { for (y in 2..13) for (x in 4..11) { val w = 4 - kotlin.math.abs(y - 7) / 2; if (kotlin.math.abs(x - 7.5f) <= w) p(x, y, if ((x + y) % 4 == 0) c(0xD8FFF4) else main) } }
            I.DUSKBERRY -> { disc(6f, 9f, 2.6f, main, c(0xB08AF0)); disc(10f, 10f, 2.6f, main, c(0xB08AF0)); disc(8f, 6f, 2.4f, main, c(0xB08AF0)); line(8, 2, 8, 4, c(0x3E7A30)) }
            I.SKIN_EMPTY, I.SKIN_FULL -> { disc(8f, 9.5f, 4.8f, c(0xA07A50), c(0xC09A70)); for (x in 6..9) p(x, 3, DARK); line(7, 4, 8, 4, c(0x6A4A2A)); if (id == I.SKIN_FULL) disc(8f, 10.5f, 2.5f, c(0x4A86D0)) }
            I.ROAST_CAP -> { for (y in 8..14) { p(7, y, c(0xC8B890)); p(8, y, c(0xB0A070)) }; for (y in 3..8) for (x in 3..12) if (((x - 7.5f) / 5).let { it * it } + ((y - 8f) / 5).let { it * it } < 1) p(x, y, shade(c(0x1A8A60), 0.9f + (8 - y) * 0.06f)) }
            I.HEAL_DRAUGHT -> bottle(c(0xE04A30))
            I.MANA_TONIC -> bottle(c(0x6AB8FF))
            I.BANDAGE -> { for (y in 5..10) for (x in 2..13) p(x, y, if (x % 3 == 0) c(0xD0C8B8) else c(0xF0E8D8)); for (y in 6..9) { p(7, y, c(0xD04040)); p(8, y, c(0xD04040)) }; for (x in 6..9) { p(x, 7, c(0xD04040)); p(x, 8, c(0xD04040)) } }
            I.STEW -> { for (y in 8..13) for (x in 2..13) if ((x - 7.5f) * (x - 7.5f) / 36 + (y - 8f) * (y - 8f) / 25 < 1) p(x, y, c(0x6A4A2A)); for (x in 3..12) p(x, 8, c(0xC88A40)); p(5, 7, c(0xE8E0C8)); p(9, 7, c(0x8A5AE0)) }
            I.WOOD_PICK, I.STONE_PICK, I.IRON_PICK, I.AETHER_PICK -> pick()
            I.STONE_AXE, I.IRON_AXE -> axe()
            I.STONE_SHOVEL, I.IRON_SHOVEL -> shovel()
            I.WOOD_SWORD, I.STONE_SWORD, I.IRON_SWORD, I.AETHER_BLADE -> sword()
            I.ASH_WAND, I.AETHER_STAFF -> { line(3, 14, 11, 4, if (id == I.ASH_WAND) c(0xD8D2E6) else c(0x9B7FD0), 2); disc(12f, 3.5f, 2.4f, if (id == I.ASH_WAND) c(0xFFF0A0) else c(0x7AE0FF), c(0xFFFFFF)) }
            I.HIDE_ARMOR, I.IRON_ARMOR -> { for (y in 2..14) for (x in 2..13) { val arm = y < 7 && (x < 5 || x > 10); val body = x in 4..11; if ((arm || body) && !(y < 4 && x in 6..9)) p(x, y, shade(main, 0.8f + Noise.hash(x, y, 9) * 0.25f)) } }
            I.CHART -> { for (y in 3..12) for (x in 2..13) p(x, y, c(0xE8DCB8)); line(4, 10, 8, 6, c(0x8A2E2E)); line(8, 6, 11, 8, c(0x8A2E2E)); disc(11.5f, 7.5f, 1.4f, c(0xD04040)); for (x in 2..13) { p(x, 3, c(0xB8A880)); p(x, 12, c(0xB8A880)) } }
            I.FLINT -> { for (y in 4..13) for (x in 4..12) if (x - 4 >= (13 - y) / 3 && 12 - x >= (y - 4) / 3) p(x, y, if (x + y < 14) c(0x7A7A88) else main) }
            I.FEATHER -> { line(4, 13, 11, 3, c(0xC8C0B0)); for (i in 0 until 8) { line(5 + i, 11 - i, 3 + i, 9 - i, main); line(6 + i, 12 - i, 8 + i, 12 - i, shade(main, 0.85f)) } }
            I.ARROW -> { line(3, 13, 12, 4, WOOD); p(12, 3, c(0x5A5A66)); p(13, 3, c(0x5A5A66)); p(12, 2, c(0x5A5A66)); p(13, 4, c(0x5A5A66)); line(2, 12, 4, 14, c(0xE8E0D0)); line(3, 11, 5, 13, c(0xE8E0D0)) }
            I.RAW_FISH, I.COOKED_FISH -> { for (y in 5..11) for (x in 2..11) { val dy = (y - 8f) / 3.2f; val dx = (x - 6.5f) / 5f; if (dx * dx + dy * dy < 1) p(x, y, shade(main, 0.85f + (11 - y) * 0.04f)) }; for (y in 5..11) if (kotlin.math.abs(y - 8) <= (13 - 11)) { p(12, y, main); p(13, y, main) }; p(4, 7, DARK) }
            I.EGG, I.ROAST_EGG -> { for (y in 3..13) for (x in 4..11) { val dx = (x - 7.5f) / 4f; val dy = (y - 8.5f) / 5.2f; if (dx * dx + dy * dy < 1) p(x, y, if (dx + dy < -0.6f) c(0xFFFFFF) else shade(main, 0.9f + Noise.hash(x, y, 3) * 0.15f)) } }
            I.FUR -> { for (y in 3..13) for (x in 2..13) if (Noise.hash(x, y, 11) > 0.1f && !((x == 2 || x == 13) && (y == 3 || y == 13))) p(x, y, shade(main, 0.75f + Noise.hash(x, y, 12) * 0.4f)) }
            I.TUSK -> { for (i in 0 until 10) { val x = 3 + i; val y = 12 - (i * i) / 10; p(x, y, main); p(x, y + 1, shade(main, 0.8f)) } }
            I.BOW -> { for (i in 0..12) { val y = 2 + i; val x = 5 + ((6 - kotlin.math.abs(i - 6)) * 5) / 6; p(x, y, main); p(x + 1, y, shade(main, 0.8f)) }; line(5, 2, 5, 14, c(0xE8E0D0)) }
            I.ROD -> { line(3, 14, 12, 2, WOOD, 1); line(12, 2, 13, 10, c(0xD8D8D8)); p(13, 11, c(0xD04040)) }
            I.FUR_COAT -> { for (y in 2..14) for (x in 2..13) { val arm = y < 7 && (x < 5 || x > 10); val body = x in 4..11; if ((arm || body) && !(y < 4 && x in 6..9)) p(x, y, shade(main, 0.7f + Noise.hash(x, y, 13) * 0.4f)) }; for (x in 3..12) p(x, 2, c(0xD8C8B0)) }
            I.SPEAR -> { line(3, 14, 11, 4, WOOD, 1); for ((dx, dy) in listOf(11 to 4, 12 to 3, 13 to 2, 12 to 2, 13 to 3, 11 to 3)) p(dx, dy, main); p(10, 6, c(0x9ACB6A)) }
            else -> disc(8f, 8f, 5f, main)
        }
        // dark outline for readability
        val out = px.copyOf()
        for (y in 0 until 16) for (x in 0 until 16) {
            if ((px[y * 16 + x] ushr 24) > 40) continue
            var near = false
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) { val xx = x + dx; val yy = y + dy; if (xx in 0..15 && yy in 0..15 && (px[yy * 16 + xx] ushr 24) > 200) near = true }
            if (near) out[y * 16 + x] = c(0x0A0808, 200)
        }
        return out
    }

    @Suppress("unused") private val keep = B.AIR
}
