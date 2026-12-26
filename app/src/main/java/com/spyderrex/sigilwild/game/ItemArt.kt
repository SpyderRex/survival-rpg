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
        val laid = I.sets[id]?.takeIf { id != I.CORAL }
        if (id in 1 until 128 || laid != null) {
            val tile = if (laid != null) B.def(laid).side else I.def(id).icon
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
            I.FLINT_KNIFE, I.IRON_DAGGER, I.AETHER_DAGGER -> { line(3, 13, 5, 11, if (id == I.FLINT_KNIFE) WOOD else DARK, 2); line(4, 10, 7, 13, shade(main, 0.7f)); for (i in 0 until 5) { p(7 + i, 8 - i, main); p(8 + i, 8 - i, shade(main, 0.75f)) }; p(12, 3, c(0xFFFFFF)) }
            I.BONE_CLUB, I.IRON_MACE, I.STARFALL_MAUL -> { line(3, 14, 8, 8, if (id == I.BONE_CLUB) c(0xD8D0B8) else WOOD, 2); disc(10.5f, 5.5f, if (id == I.STARFALL_MAUL) 4.2f else 3.4f, main, shade(main, 1.3f)); if (id != I.BONE_CLUB) for ((dx, dy) in listOf(0 to -4, 4 to 0, -4 to 0, 0 to 4)) p(10 + dx / 1, 5 + dy / 1, shade(main, 0.6f)) }
            I.IRON_BATTLEAXE, I.AETHER_CLEAVER -> { line(3, 14, 11, 3, WOOD, 2); for (y in 1..9) for (x in 6..14) { val dx = x - 10; val dy = y - 5; if (kotlin.math.abs(dx) >= 1 && dx * dx / 16f + dy * dy / 18f < 1f && kotlin.math.abs(dx) <= 4) p(x, y, shade(main, 0.8f + kotlin.math.abs(dx) * 0.06f)) } }
            I.IRON_SPEAR, I.AETHER_GLAIVE -> { line(2, 15, 11, 5, WOOD, 1); for (i in 0 until 5) { p(11 + i / 2, 5 - i, main); p(12 + i / 2, 5 - i, shade(main, 0.8f)) }; p(10, 6, shade(main, 0.7f)); p(12, 7, shade(main, 0.7f)) }
            I.HORNBOW, I.AETHER_BOW -> { for (i in 0..12) { val y = 2 + i; val x = 5 + ((6 - kotlin.math.abs(i - 6)) * 6) / 6; p(x, y, main); p(x + 1, y, shade(main, 0.75f)) }; line(5, 2, 5, 14, if (id == I.AETHER_BOW) c(0xBFF4FF) else c(0xE8E0D0)); p(4, 2, main); p(4, 14, main) }
            I.EMBER_ROD -> { line(3, 14, 11, 5, WOOD, 2); disc(12f, 4f, 2.2f, c(0xFF9A40), c(0xFFF0A0)) }
            I.HIDE_CAP, I.FUR_HOOD, I.IRON_HELM -> { for (y in 3..12) for (x in 2..13) { val dx = (x - 7.5f) / 6f; val dy = (y - 10f) / 7f; if (dx * dx + dy * dy < 1f && y <= 11) p(x, y, shade(main, 0.78f + (11 - y) * 0.03f + Noise.hash(x, y, 21) * 0.12f)) }; if (id == I.IRON_HELM) { for (y in 7..11) p(7, y, DARK); for (x in 3..12) p(x, 8, DARK) } else for (x in 2..13) p(x, 11, shade(main, 1.2f)) }
            I.AETHER_CIRCLET -> { for (x in 2..13) { p(x, 8, main); p(x, 9, shade(main, 0.7f)) }; disc(7.5f, 6.5f, 2f, c(0xE6FBFF), c(0xFFFFFF)) }
            I.HIDE_BOOTS, I.FLEET_BOOTS, I.IRON_GREAVES -> { for ((ox, oy) in listOf(1 to 0, 7 to 1)) { for (y in 3..11) for (x in 1..4) p(ox + x, oy + y, shade(main, 0.8f + Noise.hash(x, y, 22 + ox) * 0.2f)); for (x in 1..6) { p(ox + x, oy + 12, shade(main, 0.7f)); p(ox + x, oy + 13, DARK) } }; if (id == I.FLEET_BOOTS) { p(1, 4, c(0xFFFFFF)); p(0, 5, c(0xFFFFFF)); p(7, 5, c(0xFFFFFF)); p(6, 6, c(0xFFFFFF)) } }
            I.AETHER_ROBE -> { for (y in 2..15) for (x in 2..13) { val arm = y < 8 && (x < 5 || x > 10); val w = 3 + (y - 2) / 3; val body = kotlin.math.abs(x - 7.5f) <= w; if ((arm || body) && !(y < 4 && x in 6..9)) p(x, y, shade(main, 0.75f + Noise.hash(x, y, 23) * 0.25f)) }; for (y in 4..15) p(7, y, c(0x7AE0FF)) }
            I.BUCKLER, I.IRON_SHIELD, I.AETHER_AEGIS -> { disc(8f, 8f, 6.2f, shade(main, 0.75f)); disc(8f, 8f, 5f, main, shade(main, 1.2f)); disc(8f, 8f, 1.6f, c(0xC8A850), c(0xF0E0A0)); if (id == I.BUCKLER) for (y in 3..13) p(5, y, shade(main, 0.6f)).also { p(10, y, shade(main, 0.6f)) } }
            I.BONE_CHARM, I.HUNTER_TOTEM, I.GLIMMER_RING, I.ECHO_PENDANT -> {
                if (id == I.GLIMMER_RING) { for (y in 0 until 16) for (x in 0 until 16) { val d2 = (x - 7.5f) * (x - 7.5f) + (y - 9f) * (y - 9f); if (d2 in 9f..20f) p(x, y, c(0xC8A850)) }; disc(7.5f, 4.5f, 2.2f, main, c(0xFFFFFF)) }
                else { line(4, 1, 7, 7, c(0x8A6438)); line(11, 1, 8, 7, c(0x8A6438)); when (id) { I.BONE_CHARM -> { line(6, 8, 9, 13, main, 2); disc(6f, 8f, 1.3f, main); disc(9.5f, 13.5f, 1.3f, main) }; I.HUNTER_TOTEM -> { disc(7.5f, 11f, 3.5f, main, c(0xF0A070)); p(5, 7, main); p(10, 7, main); p(6, 10, DARK); p(9, 10, DARK) }; else -> { for (y in 7..14) for (x in 4..11) { val w = 3.5f - kotlin.math.abs(y - 10.5f) * 0.8f; if (kotlin.math.abs(x - 7.5f) <= w) p(x, y, if ((x + y) % 3 == 0) c(0xD8FFF4) else main) } } } }
            }
            I.WHEAT -> { for (k in 0 until 3) { line(5 + k * 3, 14, 7 + k * 2, 4, c(0x9A8A3A)); for (y in 2..6) { p(6 + k * 2 + (y % 2), y, main); p(7 + k * 2, y + 1, shade(main, 0.8f)) } } }
            I.BREAD -> { for (y in 5..12) for (x in 2..13) { val dx = (x - 7.5f) / 6f; val dy = (y - 9f) / 4.2f; if (dx * dx + dy * dy < 1f) p(x, y, shade(main, 0.85f + (9 - y) * 0.05f)) }; for (k in 0..2) line(4 + k * 3, 7, 6 + k * 3, 9, shade(main, 1.3f)) }
            I.WOOL -> { disc(6f, 9f, 3.5f, main, c(0xFFFFFF)); disc(10f, 8f, 3.5f, main, c(0xFFFFFF)); disc(8f, 11f, 3f, shade(main, 0.9f)) }
            I.WOOL_CLOAK -> { for (y in 2..15) for (x in 2..13) { val w = 2 + (y - 2) / 2; if (kotlin.math.abs(x - 7.5f) <= w && !(y < 4 && x in 6..9)) p(x, y, shade(main, 0.8f + Noise.hash(x, y, 31) * 0.2f)) } }
            I.BOAT -> { for (x in 1..14) { val d = (kotlin.math.abs(x - 7.5f) / 7f); for (y in 8..(12 - (d * 3).toInt())) p(x, y, shade(main, 0.85f + (12 - y) * 0.04f)) }; line(2, 8, 13, 8, shade(main, 1.3f)); line(7, 2, 7, 8, c(0x6B4A2B)); for (y in 3..7) for (x in 8..(8 + (y - 2))) p(x, y, c(0xE8E0D0)) }
            I.EMBER_GLAND -> { disc(8f, 8.5f, 4.5f, c(0xC04A20), c(0xFFB060)); disc(8f, 8f, 1.8f, c(0xFFE0A0)) }
            I.HEARTH_TOKEN -> { disc(8f, 8.5f, 5.5f, c(0x8A7A6A), c(0xA89888)); disc(8f, 8.5f, 2.5f, c(0xFF7A20), c(0xFFD060)) }
            I.PROMISE_RING -> { for (y in 0 until 16) for (x in 0 until 16) { val q = (x - 7.5f) * (x - 7.5f) + (y - 9.5f) * (y - 9.5f); if (q in 12f..23f) p(x, y, shade(c(0xE8C860), 0.8f + (14 - y) * 0.03f)) }; disc(8f, 4f, 2.4f, c(0x9AF0FF), c(0xFFFFFF)) }
            I.BOUQUET -> { for (k in 0 until 4) line(6 + k, 14, 4 + k * 3, 6, c(0x4E8A3A)); for (y in 9..13) for (x in 5..10) if (kotlin.math.abs(x - 7.5f) < (14 - y) * 0.7f + 0.6f) p(x, y, c(0xE8DCC0)); for ((k, q) in listOf(0xE85A6A, 0xF2B4CC, 0xF0D060, 0xC89BFF, 0xFFFFFF).withIndex()) disc(3.5f + k * 2.3f, 5f + (k % 2) * 2f, 2f, c(q.toLong()), c(0xFFF4E0)) }
            I.HONEYCAKE -> { for (y in 6..12) for (x in 2..13) if (y > 6 || x in 4..11) p(x, y, if (y < 8) c(0xF4CE70) else if (y == 9) c(0xFFF0C0) else c(0xC88A34)); for (x in listOf(4, 8, 11)) { p(x, 8, c(0xF4CE70)); p(x, 5, c(0xC84A5A)) } }
            I.VERSES -> { for (y in 3..13) for (x in 3..12) p(x, y, if (x == 3) shade(main, 0.6f) else if (y == 13 || x == 12) c(0xE8DCC0) else shade(main, 0.9f + Noise.hash(x, y, 9) * 0.15f)); line(6, 6, 9, 6, c(0xE8C860)); line(6, 8, 9, 8, c(0xE8C860)) }
            I.TOY -> { disc(7f, 9f, 3.8f, main, c(0xFFFFFF)); for (y in 3..8) { p(10, y, main); p(11, y, shade(main, 0.9f)) }; disc(11f, 3.8f, 1.7f, main); p(13, 4, c(0xF0A030)); p(14, 4, c(0xF0A030)); p(11, 3, DARK); disc(5f, 13.2f, 1.5f, c(0xC8483A)); disc(9.5f, 13.2f, 1.5f, c(0xC8483A)) }
            I.SHEAR_CORE -> { for (y in 2..13) for (x in 2..13) { val q = kotlin.math.abs(x - 7.5f) + kotlin.math.abs(y - 7.5f); if (q < 6.5f) p(x, y, if (q < 2.5f) c(0xFFF0E0) else if (q < 4f) main else c(0x2A2630)) } }
            I.SPARK_PISTOL -> { for (x in 3..13) for (y in 5..7) p(x, y, if (y == 5) shade(main, 1.2f) else main); for (y in 8..12) for (x in 4..6) p(x - (y - 8) / 3, y, WOOD); p(14, 6, c(0x9AF0FF)); p(13, 6, c(0x9AF0FF)); p(8, 8, DARK); p(8, 9, DARK) }
            I.STORM_RIFLE -> { for (x in 1..13) for (y in 6..8) p(x, y, if (x < 5) c(0x3A3E4A) else if (y == 6) c(0xC8D4E0) else c(0x5A6478)); for (x in 5..12) p(x, 7, main); for (y in 9..12) for (x in 5..6) p(x, y, c(0x3A3E4A)); for (y in 9..11) p(9, y, c(0x3A3E4A)); for (x in 6..8) p(x, 4, c(0x3A3E4A)); p(14, 7, c(0xFFFFFF)); p(1, 9, c(0x3A3E4A)); p(2, 9, c(0x3A3E4A)) }
            I.THUNDER_TUBE -> { for (x in 1..14) for (y in 5..9) p(x, y, if (x > 11) c(0xD8DCE4) else shade(c(0x6A5A4A), 1.25f - (y - 5) * 0.12f)); for (x in listOf(3, 8)) for (y in 5..9) p(x, y, main); disc(13.5f, 7.5f, 1.8f, c(0xFF7A30), c(0xFFE0A0)); for (y in 10..13) p(6, y, DARK) }
            I.PULSE_BLADE -> { line(3, 13, 5, 11, c(0x5A6478), 2); line(3, 10, 7, 14, c(0xB8C8DC)); for (i in 0 until 9) { p(6 + i, 9 - i, c(0xFFFFFF)); p(7 + i, 9 - i, main); p(5 + i, 9 - i, main) } }
            I.AEGIS_SUIT -> { for (y in 2..13) for (x in 2..13) { val arm = x < 4 || x > 11; if (arm && y > 8 || y < 4 && x in 6..9) continue; p(x, y, shade(main, if (arm) 0.8f else 0.95f + (8 - y) * 0.02f)) }; for (y in 6..8) for (x in 6..9) p(x, y, c(0x7AF0FF)); for (x in 4..11) p(x, 11, c(0x5A6478)) }
            I.AEGIS_HELM -> { for (y in 3..12) for (x in 3..12) { val w = if (y < 5) 3 else 5; if (kotlin.math.abs(x - 7.5f) <= w) p(x, y, shade(main, 1.1f - y * 0.03f)) }; for (x in 4..11) for (y in 7..8) p(x, y, c(0x7AF0FF)) }
            I.JUMP_BOOTS -> { for (y in 3..11) { for (x in 3..5) p(x, y, main); for (x in 9..11) p(x, y, main) }; for (x in 3..7) for (y in 10..11) p(x, y, shade(main, 0.8f)); for (x in 9..13) for (y in 10..11) p(x, y, shade(main, 0.8f)); for (x in listOf(4, 5, 10, 11)) { p(x, 13, c(0xFFC060)); p(x, 14, c(0xFF7A30)) } }
            I.CRUDE, I.FUEL -> { for (y in 2..13) for (x in 3..12) p(x, y, shade(if (id == I.CRUDE) c(0x3A3440) else c(0xC84A34), 1.25f - kotlin.math.abs(x - 6) * 0.09f)); for (y in listOf(2, 6, 10, 13)) for (x in 3..12) p(x, y, shade(c(0x8A8A94), 1.2f - kotlin.math.abs(x - 6) * 0.09f)); if (id == I.CRUDE) { p(8, 8, c(0x0A080C)); p(7, 8, c(0x0A080C)); p(7, 9, c(0x0A080C)); p(8, 9, c(0x0A080C)); p(8, 7, c(0x0A080C)) } else for (q in 0..2) { p(7 + q % 2, 7 + q, c(0xFFD060)); p(8, 8, c(0xFFF0B0)) } }
            I.GAS -> { for (y in 4..14) for (x in 5..10) p(x, y, shade(main, 1.2f - (x - 5) * 0.1f)); for (x in 6..9) p(x, 3, shade(main, 0.9f)); p(7, 2, c(0xB0A050)); p(8, 2, c(0xB0A050)); for (x in 5..10) p(x, 1, c(0xD04030)); for (x in 5..10) p(x, 8, c(0xFFFFFF)) }
            I.PLASTIC -> { for (k in 0..2) for (y in 0..3) for (x in 0..8) p(2 + k * 2 + x, 10 - k * 3 + y, if (y == 0) c(0xFFFFFF) else shade(listOf(c(0xE8705A), c(0xF0C850), c(0x5AA8D8))[k], 1f - y * 0.07f)) }
            I.GOLD -> { for (y in 5..11) for (x in 1..14) if (x - 1 >= (11 - y) / 2 && 14 - x >= (11 - y) / 2) p(x, y, if (y == 5) c(0xFFF4C0) else shade(main, 0.75f + (11 - y) * 0.06f)); p(5, 7, c(0xFFFFFF)); p(6, 7, c(0xFFFFFF)) }
            I.CIRCUIT -> { for (y in 2..13) for (x in 2..13) p(x, y, c(0x1E6A44)); for (y in 6..9) for (x in 6..9) p(x, y, c(0x20242C)); p(7, 7, c(0xFFF0A0)); p(8, 8, c(0xFFF0A0)); for (k in listOf(3, 5, 10, 12)) { line(k, 2, k, 5, c(0xE0B040)); line(k, 10, k, 13, c(0xE0B040)) }; line(3, 7, 5, 7, c(0xE0B040)); line(10, 8, 12, 8, c(0xE0B040)) }
            I.CHARGE -> { for (k in 0..2) for (y in 5..14) for (x in 0..2) p(3 + k * 3 + x, y, shade(main, 1.15f - x * 0.15f)); for (x in 3..11) { p(x, 8, c(0x2A2420)); p(x, 11, c(0x2A2420)) }; line(7, 4, 11, 1, c(0xC8B890)); p(12, 1, c(0xFFE060)); p(12, 0, c(0xFFFFFF)); p(13, 1, c(0xFF9030)) }
            I.SEEKER -> { line(7, 9, 7, 14, main, 2); line(7, 9, 3, 2, main, 2); line(8, 9, 12, 2, main, 2); p(3, 1, c(0x7AF0FF)); p(4, 1, c(0x7AF0FF)); p(12, 1, c(0x7AF0FF)); p(13, 1, c(0x7AF0FF)); p(7, 7, c(0xFFF6D0)) }
            I.DRILL -> { for (y in 4..9) for (x in 1..8) p(x, y, shade(main, 1.1f - (y - 4) * 0.08f)); for (y in 10..14) for (x in 2..4) p(x, y, c(0x3A3A44)); for (x in 9..14) for (y in 4..9) if (kotlin.math.abs(y - 6.5f) < (15 - x) * 0.5f) p(x, y, if ((x + y) % 2 == 0) c(0xE8ECF4) else c(0x8A92A4)); p(3, 6, c(0x2A2A30)); p(4, 6, c(0x2A2A30)) }
            I.CHAINSAW -> { for (y in 5..11) for (x in 1..6) p(x, y, shade(main, 1.1f - (y - 5) * 0.06f)); line(2, 3, 5, 3, c(0x3A3A44)); line(2, 4, 2, 4, c(0x3A3A44)); line(5, 4, 5, 4, c(0x3A3A44)); for (y in 6..10) for (x in 7..14) p(x, y, if (y == 6 || y == 10 || x == 14) (if ((x + y) % 2 == 0) c(0x2A2A30) else c(0x9AA0AC)) else c(0xD8DCE4)) }
            I.PEARL -> { disc(8f, 8f, 5f, main, c(0xFFFFFF)); for (k in 0..3) { p(9 + k / 2, 11 - k / 2, c(0xF0B8D8)); p(6 + k, 12, c(0xB8D8F0)) }; p(6, 5, c(0xFFFFFF)); p(5, 6, c(0xFFFFFF)) }
            I.KELP, I.DRIED_KELP -> { for (k in 0..2) { var px0 = 4 + k * 3; for (y in 14 downTo 2 + k % 2 * 2) { val w = kotlin.math.sin(y * 0.9f + k * 1.7f); px0 = 4 + k * 3 + kotlin.math.round(w).toInt(); p(px0, y, shade(main, 0.8f + k * 0.14f)); p(px0 + 1, y, shade(main, 0.95f + k * 0.14f)); if (id == I.KELP && y % 4 == k) p(px0 + 2, y, c(0xC8D060)) } } }
            I.SHELL -> { for (y in 3..13) for (x in 1..14) { val dx = x - 7.5f; val dy = y - 13f; val rr = kotlin.math.sqrt(dx * dx + dy * dy); if (rr < 9.6f && dy <= 0f && kotlin.math.abs(dx) < 1.2f - dy * 0.85f) p(x, y, shade(main, if ((kotlin.math.atan2(dx, -dy) * 9f + 20f).toInt() % 2 == 0) 1.12f else 0.82f)) }; for (x in 6..9) p(x, 13, shade(main, 0.7f)) }
            I.GEL -> { disc(8f, 9f, 5f, c(d.color and 0xFFFFFF, 190), c(0xFFFFFF)); for ((x, y) in listOf(6 to 10, 9 to 8, 10 to 11)) p(x, y, c(0xFFFFFF, 200)) }
            I.CORAL -> { line(7, 14, 7, 7, main, 2); line(7, 9, 3, 5, main, 2); line(8, 8, 12, 4, main, 2); line(4, 6, 3, 2, shade(main, 1.15f)); line(12, 5, 13, 2, shade(main, 1.15f)); line(8, 7, 8, 2, shade(main, 1.1f)); for ((x, y) in listOf(3 to 2, 13 to 2, 8 to 1, 6 to 6)) p(x, y, c(0xFFE8F0)) }
            I.SPONGE -> { for (y in 4..12) for (x in 2..13) if (!((x == 2 || x == 13) && (y == 4 || y == 12))) p(x, y, shade(main, if (Noise.hash(x, y, 77) < 0.2f) 0.55f else 0.95f + Noise.hash(x, y, 78) * 0.12f)) }
            I.CHOWDER -> { for (y in 7..13) for (x in 1..14) { val w = if (y < 11) 6.6f else 5f - (y - 11) * 1.2f; if (kotlin.math.abs(x - 7.5f) <= w) p(x, y, shade(c(0x8A5A3A), 1.1f - (y - 7) * 0.06f)) }; for (x in 2..13) { p(x, 6, c(0xF4E8D0)); p(x, 7, c(0xE8D4B0)) }; p(4, 6, c(0xE88A5A)); p(7, 7, c(0x8AB05A)); p(10, 6, c(0xE88A5A)); p(12, 7, c(0x8AB05A)); for (k in 0..2) p(5 + k * 3, 3 + k % 2, c(0xFFFFFF, 150)) }
            I.DIVE_HELM -> { disc(8f, 7.5f, 6f, main, shade(main, 1.3f)); for (x in 2..13) for (y in 12..14) p(x, y, shade(main, if (y == 12) 1.15f else 0.8f)); disc(8f, 7.5f, 3.3f, shade(main, 0.6f)); disc(8f, 7.5f, 2.4f, c(0x8ADCF0), c(0xE8FCFF)); for ((x, y) in listOf(3 to 13, 6 to 13, 9 to 13, 12 to 13)) p(x, y, c(0x5A4020)) }
            I.DEEP_SUIT -> { for (y in 2..14) for (x in 2..13) { val arm = x < 4 || x > 11; if (arm && y > 9 || y < 4 && x in 6..9 || y > 10 && x in 7..8) continue; p(x, y, shade(main, if (arm) 0.8f else 1f + (8 - y) * 0.02f)) }; for (y in 4..10) p(7, y, c(0xE8C46A)); for (x in 4..11) p(x, 9, c(0xE8C46A)); p(5, 6, c(0x7AF0E0)); p(10, 6, c(0x7AF0E0)) }
            I.SUB -> { for (y in 6..13) for (x in 1..14) { val dx = (x - 7.5f) / 6.8f; val dy = (y - 9.5f) / 3.8f; if (dx * dx + dy * dy <= 1f) p(x, y, shade(c(0xD8A038), 1.2f - (y - 6) * 0.07f)) }; for (y in 3..5) for (x in 6..9) p(x, y, c(0xB07A2A)); line(9, 1, 9, 3, c(0x5A4020)); p(10, 1, c(0x5A4020)); for (x in listOf(4, 8)) { p(x, 9, c(0x9AF0FF)); p(x + 1, 9, c(0x5AC8E8)); p(x, 10, c(0x5AC8E8)); p(x + 1, 10, c(0x3A98C0)) }; p(14, 7, c(0x5A4020)); p(15, 8, c(0x5A4020)); p(15, 11, c(0x5A4020)); p(14, 12, c(0x5A4020)); p(1, 10, c(0xFFF6B0)) }
            I.SCALE -> { for (y in 2..13) for (x in 3..12) { val w = if (y < 8) 4.6f else 4.6f - (y - 8) * 0.8f; if (kotlin.math.abs(x - 7.5f) <= w) p(x, y, shade(main, 1.25f - (x + y) * 0.03f)) }; line(5, 4, 5, 8, c(0xFFFFFF)); for (y in 4..11 step 3) for (x in 5..10) if ((x + y) % 3 == 0) p(x, y, shade(main, 0.65f)) }
            I.TRIDENT -> { line(3, 13, 9, 7, c(0x3A5A6A), 2); line(7, 5, 11, 9, main, 2); line(7, 5, 9, 1, main); line(9, 7, 13, 2, main, 2); line(11, 9, 15, 6, main); p(9, 1, c(0xFFFFFF)); p(14, 1, c(0xFFFFFF)); p(15, 5, c(0xFFFFFF)); p(5, 11, c(0x7AF0E0)) }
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
