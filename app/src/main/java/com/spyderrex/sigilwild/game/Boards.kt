package com.spyderrex.sigilwild.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** One square of a puzzle: what's written on it, its color, whether it glows, and (for threads) which sides it's open to: 1 up, 2 right, 4 down, 8 left. */
class Tile(val text: String = "", val color: Long = 0xFF2A3040, val ink: Long = 0xFFE8DCC0, val glow: Boolean = false, val pipe: Int = 0, val mark: Long = 0L)
/** A button beside the board. */
class Pad(val text: String, val color: Long, val on: Boolean = true)

/**
 * A puzzle you solve with your fingers. Each is made fresh from a number, so there's no end of them, and every one can be solved.
 * The screen only draws squares and buttons: everything about the rules is here.
 */
abstract class Board(val title: String, val how: String, val tier: Int) {
    abstract val w: Int; abstract val h: Int
    @Volatile var solved = false; @Volatile var lost = false; @Volatile var stamp = 0
    abstract fun tile(i: Int): Tile
    abstract fun tap(i: Int)
    open fun pads(): List<Pad> = emptyList()
    open fun press(i: Int) {}
    open fun status(): String = ""
    open fun tick(dt: Float) {}
    /** One step toward the answer, done for you. False if it has nothing to say. */
    open fun hint(): Boolean = false
    /** What it was, when you've given up. */
    open fun answer(): String = ""
    protected fun moved() { stamp++ }

    companion object {
        const val KINDS = 10
        val names = listOf("Lamps", "The Loose Tiles", "The Four Runes", "The Thread", "The Even Square", "Listening Stones", "Four by Four", "Shaken Letters", "The Last Ember", "Pairs")
        fun make(kind: Int, tier: Int, r: Random): Board = when (kind) { 0 -> Lamps(tier, r); 1 -> Slide(tier, r); 2 -> Code(tier, r); 3 -> Weave(tier, r); 4 -> Square(tier, r); 5 -> Echoes(tier, r); 6 -> Four(tier, r); 7 -> Letters(tier, r); 8 -> Ember(tier, r); else -> Pairs(tier, r) }
        const val DARK = 0xFF2A3040L; const val GOLD = 0xFFE8C46AL; const val AETHER = 0xFF6AE8FFL; const val GREEN = 0xFF8AD86AL; const val ROSE = 0xFFFF9AB0L
        val hues = longArrayOf(0xFFE86A5A, 0xFF6AB0F0, 0xFF8AD86A, 0xFFE8C46A, 0xFFC08AF0, 0xFFF0A050, 0xFF6AE0D0, 0xFFF0A0C8, 0xFFB0B8C8)
        val runes = listOf("✺", "☾", "✦", "✚", "♆", "▲", "◆", "●")
    }
}

/** Touch a lamp and it turns over, and so do the ones beside it. Light them all. */
class Lamps(tier: Int, r: Random) : Board("Lamps", "Touch a lamp and it changes, and so do the lamps above, below and beside it. Light every one.", tier) {
    override val w = if (tier <= 1) 3 else if (tier <= 3) 4 else 5; override val h = w
    private val on = BooleanArray(w * h) { true }; private val key = BooleanArray(w * h); private var n = 0
    init { var k = 0; while (k < 2 + tier) { val i = r.nextInt(w * h); if (!key[i]) { flip(i); key[i] = true; k++ } }; if (on.all { it }) { flip(w * h / 2); key[w * h / 2] = !key[w * h / 2] } }
    private fun flip(i: Int) { val x = i % w; val y = i / w; for ((dx, dy) in listOf(0 to 0, 1 to 0, -1 to 0, 0 to 1, 0 to -1)) { val a = x + dx; val b = y + dy; if (a in 0 until w && b in 0 until h) on[b * w + a] = !on[b * w + a] } }
    override fun tile(i: Int) = if (on[i]) Tile("✺", 0xFFE8B84A, 0xFF5A3A10, true) else Tile("", DARK)
    override fun tap(i: Int) { if (solved) return; flip(i); key[i] = !key[i]; n++; solved = on.all { it }; moved() }
    override fun status() = "${on.count { it }} of ${w * h} lit  ·  $n touch${if (n == 1) "" else "es"}"
    override fun hint(): Boolean { val i = key.indexOfFirst { it }; if (i < 0) return false; tap(i); return true }
}

/** Fifteen, eight, however many: slide them back into order. */
class Slide(tier: Int, r: Random) : Board("The Loose Tiles", "Touch a tile beside the gap and it slides in. Put them back in order, with the gap at the end.", tier) {
    override val w = if (tier <= 3) 3 else 4; override val h = w
    private val t = IntArray(w * h) { (it + 1) % (w * h) }; private var n = 0; private val back = ArrayList<Int>()
    init { var gap = w * h - 1; var last = -1; repeat(if (tier <= 1) 10 else if (tier == 2) 22 else if (tier == 3) 60 else 90) { val o = around(gap).filter { it != last }.random(r); back += gap; t[gap] = t[o]; t[o] = 0; last = gap; gap = o }; if (done()) { val o = around(gap).random(r); back += gap; t[gap] = t[o]; t[o] = 0 } }
    private fun around(i: Int) = listOfNotNull(if (i % w > 0) i - 1 else null, if (i % w < w - 1) i + 1 else null, if (i >= w) i - w else null, if (i < w * (h - 1)) i + w else null)
    private fun done() = t.indices.all { t[it] == (it + 1) % (w * h) }
    override fun tile(i: Int) = if (t[i] == 0) Tile("", 0xFF12161E) else Tile("${t[i]}", if (t[i] == i + 1) 0xFF4A6A4A else 0xFF5A5040)
    override fun tap(i: Int) { if (solved || t[i] == 0) return; val gap = t.indexOf(0); if (i !in around(gap)) return; if (back.isNotEmpty() && back.last() == i) back.removeAt(back.size - 1) else back += gap; t[gap] = t[i]; t[i] = 0; n++; solved = done(); moved() }
    override fun status() = "${t.indices.count { t[it] == it + 1 }} of ${w * h - 1} home  ·  $n move${if (n == 1) "" else "s"}"
    override fun hint(): Boolean { if (back.isEmpty()) return false; tap(back.last()); return true }
}

/** Somebody has thought of some runes. Each guess tells you how close you are. */
class Code(tier: Int, r: Random) : Board("The Four Runes", "A row of runes is hidden. Choose runes below, then Try. Gold: right rune, right place. White: right rune, wrong place.", tier) {
    private val n = 4; private val kinds = min(8, 4 + tier); private val tries = 9 - tier / 3; override val w = 5; override val h = min(6, tries)
    private val secret = IntArray(n) { r.nextInt(kinds) }.also { if (tier <= 2) { val l = (0 until kinds).shuffled(r); for (k in 0 until n) it[k] = l[k] } }
    private val rows = ArrayList<Pair<IntArray, Pair<Int, Int>>>(); private val now = ArrayList<Int>()
    private fun judge(a: IntArray): Pair<Int, Int> { val g = a.indices.count { a[it] == secret[it] }; val m = (0 until kinds).sumOf { k -> min(a.count { it == k }, secret.count { it == k }) }; return g to m - g }
    private fun first() = max(0, rows.size + 1 - h)
    override fun tile(i: Int): Tile { val y = i / w + first(); val x = i % w
        if (y < rows.size) { val (a, j) = rows[y]; return if (x < n) rune(a[x]) else Tile("●".repeat(j.first) + "○".repeat(j.second) + (if (j.first + j.second == 0) "–" else ""), 0xFF1A1E28, GOLD) }
        if (y == rows.size && !solved && !lost) return if (x < n) now.getOrNull(x)?.let { rune(it) } ?: Tile("", 0xFF3A4254) else Tile("${tries - rows.size}", 0xFF1A1E28, 0xFF8A90A0)
        return Tile("", 0xFF1A1E28) }
    private fun rune(k: Int) = Tile(runes[k], hues[k], 0xFF1A1420)
    override fun tap(i: Int) { val x = i % w; if (i / w + first() == rows.size && x < now.size) { now.removeAt(x); moved() } }
    override fun pads() = (0 until kinds).map { Pad(runes[it], hues[it], now.size < n) } + Pad("Try", GREEN, now.size == n) + Pad("⌫", 0xFF8A90A0, now.isNotEmpty())
    override fun press(i: Int) { if (solved || lost) return
        if (i < kinds) { if (now.size < n) now += i } else if (i == kinds) { if (now.size < n) return; val a = now.toIntArray(); val j = judge(a); rows += a to j; now.clear(); if (j.first == n) solved = true else if (rows.size >= tries) lost = true } else if (now.isNotEmpty()) now.removeAt(now.size - 1)
        moved() }
    override fun status() = if (lost) "It was ${secret.joinToString(" ") { runes[it] }}" else "${tries - rows.size} tries left" + (if (tier <= 2) "  ·  no rune twice" else "  ·  runes can repeat")
    override fun hint(): Boolean { if (now.size >= n) { if ((0 until n).all { now[it] == secret[it] }) { press(kinds); return true }; now.clear() }; val k = now.size; for (q in 0 until k) if (now[q] != secret[q]) { now.subList(q, now.size).clear(); break }; now += secret[now.size]; moved(); return true }
    override fun answer() = "The runes were ${secret.joinToString(" ") { runes[it] }}."
}

/** A thread cut into squares: turn them till the light runs from one side to the other, and into every end. */
class Weave(tier: Int, r: Random) : Board("The Thread", "Touch a square to turn it. Join every piece of the thread to the source, the bright square, with no loose ends.", tier) {
    override val w = min(7, 3 + (tier + 1) / 2 + 1); override val h = min(5, 3 + tier / 3)
    private val goal = IntArray(w * h); private val turn = IntArray(w * h); private val src = (h / 2) * w; private var lit = BooleanArray(w * h); private var n = 0
    init { // a tree that reaches every square, grown at random
        val seen = BooleanArray(w * h); seen[src] = true; val edge = arrayListOf(src)
        while (edge.isNotEmpty()) { val i = if (r.nextFloat() < 0.6f) edge.last() else edge.random(r); val o = (0..3).filter { d -> step(i, d).let { it >= 0 && !seen[it] } && Integer.bitCount(goal[i]) < 3 }; if (o.isEmpty()) { edge.remove(i); continue }; val d = o.random(r); val j = step(i, d); goal[i] = goal[i] or (1 shl d); goal[j] = goal[j] or (1 shl ((d + 2) % 4)); seen[j] = true; edge += j }
        for (i in turn.indices) turn[i] = r.nextInt(4); if (flow()) { turn[src] = (turn[src] + 1) % 4; flow() } }
    private fun step(i: Int, d: Int): Int { val x = i % w; val y = i / w; return when (d) { 0 -> if (y > 0) i - w else -1; 1 -> if (x < w - 1) i + 1 else -1; 2 -> if (y < h - 1) i + w else -1; else -> if (x > 0) i - 1 else -1 } }
    private fun at(i: Int): Int { val m = goal[i]; val t = turn[i]; return ((m shl t) or (m shr (4 - t))) and 15 }
    private fun flow(): Boolean { lit = BooleanArray(w * h); lit[src] = true; val q = ArrayDeque(listOf(src)); while (q.isNotEmpty()) { val i = q.removeFirst(); for (d in 0..3) if (at(i) and (1 shl d) != 0) { val j = step(i, d); if (j >= 0 && at(j) and (1 shl ((d + 2) % 4)) != 0 && !lit[j]) { lit[j] = true; q += j } } }; return lit.indices.all { lit[it] || goal[it] == 0 } }
    override fun tile(i: Int) = Tile("", if (i == src) 0xFF4A4420 else 0xFF1E2430, if (lit[i]) AETHER else 0xFF6A7080, lit[i], at(i))
    override fun tap(i: Int) { if (solved) return; turn[i] = (turn[i] + 1) % 4; n++; solved = flow(); moved() }
    override fun status() = "${lit.count { it }} of ${w * h} lit  ·  $n turn${if (n == 1) "" else "s"}"
    override fun hint(): Boolean { val i = turn.indices.firstOrNull { at(it) != goal[it] } ?: return false; while (at(i) != goal[i]) turn[i] = (turn[i] + 1) % 4; solved = flow(); moved(); return true }
}

/** Three by three, and every line adds up the same. */
class Square(tier: Int, r: Random) : Board("The Even Square", "", tier) {
    override val w = 4; override val h = 4
    private val add = if (tier <= 2) 0 else r.nextInt(1, 4 + tier * 2); private val mul = if (tier >= 5) 2 else 1
    private val full: IntArray = run { var a = intArrayOf(2, 7, 6, 9, 5, 1, 4, 3, 8); repeat(r.nextInt(4)) { a = IntArray(9) { a[(2 - it % 3) * 3 + it / 3] } }; if (r.nextBoolean()) a = IntArray(9) { a[it / 3 * 3 + 2 - it % 3] }; IntArray(9) { a[it] * mul + add } }
    private val sum = full[0] + full[1] + full[2]; private val fixed = BooleanArray(9) { true }.also { f -> for (i in (0..8).shuffled(r).take(min(6, 3 + tier / 2))) f[i] = false }
    private val now = IntArray(9) { if (fixed[it]) full[it] else 0 }; private var pick = fixed.indexOfFirst { !it }; private val left get() = full.filter { v -> now.none { it == v } }.sorted()
    override fun tile(i: Int): Tile { val x = i % 4; val y = i / 4; if (x == 3 && y == 3) return Tile("$sum", 0xFF1A1E28, GOLD)
        if (x == 3 || y == 3) { val l = if (x == 3) listOf(y * 3, y * 3 + 1, y * 3 + 2) else listOf(x, x + 3, x + 6); val s = l.sumOf { now[it] }; val ok = l.all { now[it] != 0 } && s == sum; return Tile("$s", 0xFF1A1E28, if (ok) GREEN else 0xFF7A8090) }
        val k = y * 3 + x; return Tile(if (now[k] == 0) "" else "${now[k]}", if (fixed[k]) 0xFF5A5040 else if (k == pick) 0xFF4A6A9A else 0xFF2E3A52, if (fixed[k]) 0xFFE8DCC0 else 0xFFFFFFFF) }
    override fun tap(i: Int) { val x = i % 4; val y = i / 4; if (solved || x == 3 || y == 3 || fixed[y * 3 + x]) return; val k = y * 3 + x; if (k == pick && now[k] != 0) now[k] = 0; pick = k; moved() }
    override fun pads() = left.map { Pad("$it", 0xFF6A9AD0) } + Pad("⌫", 0xFF8A90A0, pick >= 0 && now[pick] != 0)
    override fun press(i: Int) { if (solved || pick < 0) return; val l = left; if (i < l.size) { now[pick] = l[i]; pick = (0..8).firstOrNull { now[it] == 0 } ?: pick } else now[pick] = 0; solved = check(); moved() }
    private fun check(): Boolean = now.all { it != 0 } && listOf(listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), listOf(0, 4, 8), listOf(2, 4, 6)).all { l -> l.sumOf { now[it] } == sum }
    override fun status() = "Every row, every column, and both diagonals add up to $sum. Use each number once."
    override fun hint(): Boolean { val k = (0..8).firstOrNull { now[it] != full[it] } ?: return false; val o = now.indexOfFirst { it == full[k] }; if (o >= 0) now[o] = 0; now[k] = full[k]; pick = (0..8).firstOrNull { now[it] == 0 } ?: k; solved = check(); moved(); return true }
}

/** They sing, and you sing it back. */
class Echoes(tier: Int, r: Random) : Board("Listening Stones", "Watch the stones light up, then touch them in the same order.", tier) {
    override val w = if (tier <= 2) 2 else 3; override val h = if (tier <= 2) 2 else if (tier <= 4) 2 else 3
    private val song = IntArray(4 + tier).also { var l = -1; for (k in it.indices) { var q = r.nextInt(w * h); if (q == l) q = (q + 1) % (w * h); it[k] = q; l = q } }
    private var round = 2; private var at = 0; private var t = -0.6f; private var show = true; private var flash = -1; private var flashT = 0f; private var slips = 0
    private val beat = if (tier <= 2) 0.7f else 0.52f
    override fun tick(dt: Float) { if (solved || lost) return; if (flashT > 0f) { flashT -= dt; if (flashT <= 0f) { flash = -1; moved() } }
        if (show) { val was = flash; t += dt; val k = (t / beat).toInt(); if (t >= 0f && k < round) { val f = if (t % beat < beat * 0.75f) song[k] else -1; if (f != was) { flash = f; moved() } } else if (t > 0f) { show = false; flash = -1; at = 0; moved() } } }
    override fun tile(i: Int) = Tile(runes[i % 8], if (i == flash) hues[i] else (hues[i] and 0xFFFFFF) / 1 or 0x48000000, if (i == flash) 0xFFFFFFFF else 0xFFB8B0A0, i == flash)
    override fun tap(i: Int) { if (solved || lost || show) return; flash = i; flashT = 0.25f
        if (song[at] == i) { at++; if (at >= round) { if (round >= song.size) solved = true else { round++; again(0.7f) } } } else { slips++; if (slips >= 3) lost = true else again(0.9f) }; moved() }
    private fun again(wait: Float) { show = true; t = -wait; at = 0 }
    override fun pads() = listOf(Pad("Again", 0xFF8A90A0, !show))
    override fun press(i: Int) { if (!show && !solved && !lost) { again(0.4f); moved() } }
    override fun status() = if (show) "Listen… ($round of ${song.size})" else "Now you: ${at} of $round" + (if (slips > 0) "  ·  ${3 - slips} chance${if (slips == 2) "" else "s"} left" else "")
    override fun hint(): Boolean { if (show) return false; tap(song[at]); return true }
}

/** Four runes, each once in every row, column and corner. */
class Four(tier: Int, r: Random) : Board("Four by Four", "Each of the four runes goes once in every row, once in every column, and once in each corner block of four. Choose a square, then a rune.", tier) {
    override val w = 4; override val h = 4
    private val full: IntArray = run { val a = intArrayOf(0, 1, 2, 3, 2, 3, 0, 1, 1, 0, 3, 2, 3, 2, 1, 0); val p = (0..3).shuffled(r); var g = IntArray(16) { p[a[it]] }; if (r.nextBoolean()) g = IntArray(16) { g[(it % 4) * 4 + it / 4] }; if (r.nextBoolean()) g = IntArray(16) { g[(it / 4 xor 1) * 4 + it % 4] }; if (r.nextBoolean()) g = IntArray(16) { g[it / 4 * 4 + (it % 4 xor 2)] }; g }
    private val fixed = BooleanArray(16) { true }; private val now: IntArray; private var pick = -1
    init { // take away as much as can be taken while there's still only one answer
        var left = 5 + tier.coerceAtMost(6); for (i in (0..15).shuffled(r)) { if (left == 0) break; fixed[i] = false; if (ways(IntArray(16) { if (fixed[it]) full[it] else -1 }) == 1) left-- else fixed[i] = true }; now = IntArray(16) { if (fixed[it]) full[it] else -1 }; pick = now.indexOf(-1) }
    private fun fits(a: IntArray, i: Int, v: Int): Boolean { val x = i % 4; val y = i / 4; for (k in 0..3) { if (a[y * 4 + k] == v && k != x) return false; if (a[k * 4 + x] == v && k != y) return false; val b = (y / 2 * 2 + k / 2) * 4 + x / 2 * 2 + k % 2; if (b != i && a[b] == v) return false }; return true }
    private fun ways(a: IntArray): Int { val i = a.indexOf(-1); if (i < 0) return 1; var n = 0; for (v in 0..3) if (fits(a, i, v)) { a[i] = v; n += ways(a); a[i] = -1; if (n > 1) return n }; return n }
    override fun tile(i: Int): Tile { val v = now[i]; val bad = v >= 0 && !fixed[i] && !fits(now, i, v); val dark = (i % 4 / 2 + i / 4 / 2) % 2 == 0; return Tile(if (v < 0) "" else runes[v], if (i == pick && !solved) 0xFF4A6A9A else if (bad) 0xFF7A2E2E else if (dark) 0xFF343C4E else 0xFF242A38, if (v < 0) GOLD else hues[v]) }
    override fun tap(i: Int) { if (solved || fixed[i]) return; if (pick == i) now[i] = -1; pick = i; moved() }
    override fun pads() = (0..3).map { Pad(runes[it], hues[it], pick >= 0) } + Pad("⌫", 0xFF8A90A0, pick >= 0 && now[pick] >= 0)
    override fun press(i: Int) { if (solved || pick < 0) return; now[pick] = if (i < 4) i else -1; solved = now.indices.all { now[it] >= 0 && fits(now, it, now[it]) }; if (i < 4 && !solved && fits(now, pick, i)) now.indexOf(-1).let { if (it >= 0) pick = it }; moved() }
    override fun status() = "${now.count { it >= 0 }} of 16"
    override fun hint(): Boolean { val i = now.indices.firstOrNull { now[it] != full[it] } ?: return false; now[i] = full[i]; pick = now.indexOf(-1).let { if (it < 0) i else it }; solved = now.contentEquals(full); moved(); return true }
}

/** A word that's been dropped and picked up again. */
class Letters(tier: Int, r: Random) : Board("Shaken Letters", "Somebody dropped a word. Touch the letters in the right order to put it back together.", tier) {
    private val pickd = Trivia.words.lines().map { it.split("|") }.filter { it[0].toInt() == (if (tier <= 1) 1 else if (tier <= 4) 2 else 3) }.random(r); val word = pickd[1]; private val nudge = pickd[2]
    override val w = max(5, (word.length + 1) / 2); override val h = 4
    private val mix: List<Int> = run { var l = word.indices.shuffled(r); while (l.map { word[it] } == word.toList()) l = word.indices.shuffled(r); l }
    private val got = ArrayList<Int>(); private var slips = 0
    override fun tile(i: Int): Tile { if (i < w * 2) { val c = got.getOrNull(i); return if (i >= word.length) Tile("", 0xFF12161E) else if (c != null) Tile("${word[mix[c]]}", 0xFF4A6A4A, 0xFFFFFFFF) else Tile("", 0xFF3A4254) }
        val k = i - w * 2; if (k >= word.length) return Tile("", 0xFF12161E); return if (k in got) Tile("", 0xFF1A1E28) else Tile("${word[mix[k]]}", 0xFF6A5838, 0xFFFFF0D0) }
    override fun tap(i: Int) { if (solved) return; if (i < w * 2) { if (i < got.size) { while (got.size > i) got.removeAt(got.size - 1); moved() }; return }; val k = i - w * 2; if (k >= word.length || k in got) return; got += k; if (got.size == word.length) { if (got.map { word[mix[it]] }.joinToString("") == word) solved = true else { slips++; got.clear() } }; moved() }
    override fun pads() = listOf(Pad("Clear", 0xFF8A90A0, got.isNotEmpty()))
    override fun press(i: Int) { got.clear(); moved() }
    override fun status() = "\"$nudge.\"" + (if (slips > 0) "  Not quite that." else "")
    override fun hint(): Boolean { while (got.isNotEmpty() && got.map { word[mix[it]] }.joinToString("") != word.take(got.size)) got.removeAt(got.size - 1); if (got.size >= word.length) return false; val c = word[got.size]; tap(w * 2 + mix.indices.first { it !in got && word[mix[it]] == c }); return true }
    override fun answer() = "The word was ${word.lowercase()}."
}

/** You, a heap of embers, and somebody who has played this before. */
class Ember(tier: Int, r: Random) : Board("The Last Ember", "You and the spirit take turns. Each turn, take one, two or three embers. Whoever takes the last one wins.", tier) {
    override val w = 7; override val h = 3
    private val sharp = min(0.98f, 0.3f + tier * 0.13f); private var n = (13 + r.nextInt(8)).let { if (it % 4 == 0) it - 1 else it }; private var wait = -1f; private var last = "You go first."; private val rr = Random(r.nextInt())
    override fun tile(i: Int) = if (i < n) Tile("✹", 0xFF5A2A18, 0xFFFFB050, true) else Tile("", 0xFF161A22)
    override fun tap(i: Int) { if (i in 0 until n) press(min(3, n - i) - 1) }
    override fun pads() = (1..3).map { Pad("Take $it", 0xFFE8A050, wait < 0f && it <= n && !solved && !lost) }
    override fun press(i: Int) { if (wait >= 0f || solved || lost || i + 1 > n || i < 0) return; n -= i + 1; if (n == 0) { solved = true; last = "You took the last one." } else { wait = 0.9f; last = "It's thinking." }; moved() }
    override fun tick(dt: Float) { if (wait < 0f || solved || lost) return; wait -= dt; if (wait < 0f) { val best = n % 4; val k = min(n, if (best != 0 && rr.nextFloat() < sharp) best else 1 + rr.nextInt(3)); n -= k; if (n == 0) { lost = true; last = "It took the last one, and is trying not to look pleased." } else last = "It took $k. Your turn."; moved() } }
    override fun status() = "$n left.  $last"
    override fun hint(): Boolean { if (wait >= 0f) return false; press((if (n % 4 == 0) 1 else n % 4) - 1); return true }
    override fun answer() = "The trick of it: always leave a number that four goes into."
}

/** Two of everything, face down. */
class Pairs(tier: Int, r: Random) : Board("Pairs", "Turn over two at a time. Find every pair.", tier) {
    override val w = if (tier <= 1) 4 else if (tier <= 3) 5 else 6; override val h = if (tier <= 1) 3 else 4
    private val c = ((0 until w * h / 2) + (0 until w * h / 2)).shuffled(r).toIntArray(); private val found = BooleanArray(w * h); private var a = -1; private var b = -1; private var t = 0f; private var n = 0
    private val faces = listOf("✺", "☾", "✦", "✚", "♆", "▲", "◆", "●", "♪", "■", "✿", "◐")
    private val most = w * h / 2 * 3 + 2
    override fun tile(i: Int) = if (found[i] || i == a || i == b) Tile(faces[c[i] % faces.size], if (found[i]) 0xFF33503A else 0xFF3E4A66, hues[c[i] % hues.size]) else Tile("", 0xFF5A4A38)
    override fun tap(i: Int) { if (solved || lost || found[i] || i == a) return; if (b >= 0) { a = -1; b = -1; t = 0f }; if (a < 0) a = i else { b = i; n++; if (c[a] == c[b]) { found[a] = true; found[b] = true; a = -1; b = -1; if (found.all { it }) solved = true } else { t = 0.9f; if (n >= most) lost = true } }; moved() }
    override fun tick(dt: Float) { if (t > 0f) { t -= dt; if (t <= 0f) { a = -1; b = -1; moved() } } }
    override fun status() = "${found.count { it } / 2} of ${w * h / 2} pairs  ·  ${most - n} turns left"
    override fun hint(): Boolean { if (t > 0f) return false; val i = if (a >= 0) a else found.indexOfFirst { !it }; if (a < 0) tap(i); val j = c.indices.first { it != i && c[it] == c[i] }; tap(j); return true }
}
