package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.Sanctum
import kotlin.math.floor

/**
 * The picture wall: sixteen stones that shine a picture in gold, let it fade, and wait for you to draw it again by touching the same
 * stones. A wrong touch costs nothing: the wall just shows you once more, and after two of them it leaves the outline up to trace.
 */
class Picture(private val g: Game) {
    class Shape(val name: String, vararg rows: String) { val mask: Int = rows.joinToString("").foldIndexed(0) { i, m, c -> if (c == 'X') m or (1 shl i) else m }; val size = Integer.bitCount(mask) }
    companion object {
        val shapes = listOf(
            Shape("a house", ".XX.", "XXXX", "X..X", "X..X"), Shape("a ring", ".XX.", "X..X", "X..X", ".XX."), Shape("a stair", "X...", "XX..", ".XX.", "..XX"), Shape("a cup", "X..X", "X..X", "XXXX", ".XX."),
            Shape("a falling star", "X...", ".X..", "..XX", "..XX"), Shape("a crossing", "X..X", ".XX.", ".XX.", "X..X"), Shape("a hammer", "XXXX", "XXXX", ".X..", ".X.."), Shape("lightning", "..XX", ".XX.", "..X.", ".X.."),
            Shape("a crescent moon", ".XX.", "XX..", "XX..", ".XX."), Shape("a key", ".XX.", ".XX.", "..X.", ".XX."), Shape("a tree", ".XX.", "XXXX", ".XX.", ".XX."), Shape("a wave", "X...", "XX.X", ".XXX", "...X"),
            Shape("a boat", "..X.", ".XX.", "XXXX", ".XX."), Shape("a crown", "X..X", "X..X", "XXXX", "XXXX"), Shape("a doorway", "XXXX", "X..X", "X..X", "X..X"))
        fun of(s: Sanctum): Shape = if (s.tier == 0) shapes[0] else shapes[Noise.hashInt(s.rx, s.rz, 77, s.seed) % shapes.size]
        const val GOLD = 1; const val FAINT = 2; const val RED = 3
    }
    private var key = Long.MIN_VALUE
    /** How much longer the picture stays up. */
    @Volatile var showT = 0f; private set
    @Volatile var misses = 0; private set
    private var idle = 0f; private var badI = -1; private var badT = 0f
    /** The wall you're standing before, if you are. */
    @Volatile var wall: Sanctum? = null; private set

    fun lit(s: Sanctum): Int { var m = 0; for (i in 0 until 16) if (g.world.get(s.panelX0 + i % 4, Sanctum.FY + 3 - i / 4, s.panelZ) == B.GLYPH_ON) m = m or (1 shl i); return m }
    fun left(s: Sanctum) = Integer.bitCount(of(s).mask and lit(s).inv())
    private fun set(s: Sanctum, i: Int, on: Boolean) { g.world.set(s.panelX0 + i % 4, Sanctum.FY + 3 - i / 4, s.panelZ, if (on) B.GLYPH_ON else B.GLYPH_OFF) }

    fun step(dt: Float) {
        if (badT > 0f) badT -= dt
        val p = g.player; val px = floor(p.x).toInt(); val pz = floor(p.z).toInt()
        val s = if (p.y > Sanctum.FY + 3f || g.deep.active) null else Sanctum.near(g.seed, px, pz)?.takeIf { it.puzzle == Sanctum.P_LATTICE && px in it.cx0..it.cx0 + 7 && pz in it.cz0..it.cz0 + 7 && g.skey(it) !in g.solved && g.world.ready(it.panelX0, it.panelZ) }
        wall = s
        if (s == null) { showT = 0f; return }
        val k = g.skey(s)
        if (k != key) { key = k; misses = 0; idle = 9.5f; showT = 0f }
        // walls touched in older days start clean
        if (g.stats.putIfAbsent("pic_${s.rx}_${s.rz}", 1) == null) for (i in 0 until 16) set(s, i, false)
        if (g.dialog != null || g.reading != null) return
        if (showT > 0f) { showT -= dt; idle = 0f } else { idle += dt; if (idle > 11f) show(s) }
    }
    fun show(s: Sanctum) {
        showT = if (s.tier == 0) 5f else 3.8f; idle = 0f
        g.sound(Sfx.CHIME, s.panelX0 + 2f, s.panelZ + 1f, 1.1f)
    }

    fun touch(s: Sanctum, i: Int) {
        val m = of(s).mask; idle = 0f
        if (m and (1 shl i) == 0) {
            misses++; badI = i; badT = 0.7f; g.sound(Sfx.BUZZ, s.panelX0 + i % 4 + 0.5f, s.panelZ + 0.5f)
            g.say(if (misses < 2) "Not that one. Watch: the wall shows you again." else "Not that one. The wall leaves the outline up for you: touch the marked stones.")
            show(s); return
        }
        if (lit(s) and (1 shl i) != 0) return
        set(s, i, true); val left = left(s); val n = of(s).size
        g.sound(Sfx.CHIME, s.panelX0 + i % 4 + 0.5f, s.panelZ + 0.5f, 0.8f + 0.9f * (n - left) / n)
        g.glows.add(Glow(s.panelX0 + i % 4 + 0.5f, Sanctum.FY + 3 - i / 4 + 0.5f, s.panelZ + 1.2f, 0.5f, 1f, 0.85f, 0.4f, 4f))
        if (left == 0) { showT = 0f; g.say("The picture is whole: ${of(s).name}. The wall is pleased."); g.solve(s) }
    }

    /** What light lies over a stone right now: gold while the picture shows, a faint outline to trace, red for a wrong touch. */
    fun over(s: Sanctum, i: Int): Int = if (badT > 0f && badI == i) RED else if (of(s).mask and (1 shl i) == 0) 0 else if (showT > 0f) GOLD else if (misses >= 2) FAINT else 0
}
