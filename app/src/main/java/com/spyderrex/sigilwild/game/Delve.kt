package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import kotlin.math.abs
import kotlin.math.floor

/** What there is to do in the place you're in, shown on the objective card. */
class Objective(val title: String, val steps: List<Step>, val canHint: Boolean, val canLeave: Boolean) {
    class Step(val text: String, val done: Boolean)
    val now: Step? get() = steps.firstOrNull { !it.done }
}

/**
 * Finding your way below ground: what to do next, a thread of light that leads there, hints for the
 * puzzles, ladders you climb with one tap, and the parts of a place that must never be broken.
 */
class Delve(private val g: Game) {
    @Volatile var objective: Objective? = null
    /** Floor cells from you to the goal, as x,y,z triples (block centers). */
    @Volatile var path: FloatArray = FloatArray(0)
    /** A block to mark: the next thing to touch. */
    @Volatile var goal: IntArray? = null
    @Volatile var hintBlock: IntArray? = null
    @Volatile var hintT = 0f
    @Volatile var threadOn = true
    private var timer = 0f
    private var repairedAt = Long.MIN_VALUE
    private var wasSolved = false

    fun step(dt: Float) {
        if (hintT > 0f) { hintT -= dt; if (hintT <= 0f) hintBlock = null }
        timer -= dt
        if (timer > 0f) return
        timer = 0.35f
        refresh()
    }

    fun refresh() {
        g.deep.floor?.let { deepFloor(it); return }
        val px = floor(g.player.x).toInt(); val pz = floor(g.player.z).toInt()
        val s = Sanctum.near(g.seed, px, pz)
        val d = if (s == null) Dungeon.at(g.seed, px, pz, g.world.gen) else null
        repair(px, pz)
        when {
            s != null && (g.player.y < Sanctum.FY + 6 || s.inShaft(px, pz)) -> sanctum(s, px, pz)
            d != null && (d.inside(g.player.x, g.player.y, g.player.z) || (px in d.ex - 3..d.ex + 3 && pz in d.ez - 3..d.oz && g.player.y < d.surface - 1)) -> catacomb(d, px, pz)
            else -> { objective = null; path = FloatArray(0); goal = null; hintBlock = null }
        }
    }

    private fun deepFloor(f: com.spyderrex.sigilwild.engine.DeepFloor) {
        plan = { x, y, z -> f.blockAt(x, y, z) }
        val (steps, t) = g.deep.steps()
        objective = Objective("THE DEEP  ·  FLOOR ${f.depth}", steps, false, true)
        goal = t
        val px = floor(g.player.x).toInt(); val pz = floor(g.player.z).toInt()
        path = if (t != null && px in f.x0..f.x1 && pz in f.z0..f.z1) route(px, pz, t, com.spyderrex.sigilwild.engine.DeepFloor.FY, f.x0, f.z0, f.x1, f.z1) else FloatArray(0)
    }

    // ------------------------------------------------------------------ sanctums
    private fun chestEmptied(x: Int, y: Int, z: Int): Boolean { val c = g.chests[Game.pack(x, y, z)] ?: return false; return (0 until c.size).all { c.counts[it] <= 0 } }
    fun echoesFound(s: Sanctum) = s.pedestals.count { now(it[0], Sanctum.FY, it[1]) == B.PEDESTAL_EMPTY }

    /** What's in a place's floor plan right now, even where the land isn't loaded: your changes over the original plan. */
    private var plan: ((Int, Int, Int) -> Int)? = null
    private fun now(x: Int, y: Int, z: Int): Int {
        val id = g.world.get(x, y, z); if (id >= 0) return id
        g.world.edits[(x shr 4).toLong() shl 32 or ((z shr 4).toLong() and 0xffffffffL)]?.get(com.spyderrex.sigilwild.engine.Chunk.idx(x and 15, y, z and 15))?.let { return it.toInt() }
        return plan?.invoke(x, y, z) ?: -1
    }
    /** The echo you're being led to; it stays the same until you lift it. */
    private var echoAt: IntArray? = null

    private fun sanctum(s: Sanctum, px: Int, pz: Int) {
        val key = g.skey(s); val fy = Sanctum.FY
        plan = { x, y, z -> s.blockAt(x, y, z, 99) }
        val solved = key in g.solved
        val onFloor = g.player.y < fy + 1.6f
        val inChamber = px in s.cx0..s.cx0 + 7 && pz in s.cz0..s.cz0 + 7 && onFloor
        if (inChamber && !solved && g.started && !g.dead) explain(s)
        val steps = ArrayList<Objective.Step>()
        var target: IntArray? = null
        fun step(text: String, done: Boolean, at: IntArray?) { steps += Objective.Step(text, done); if (!done && target == null) target = at ?: intArrayOf(s.cx0 + 3, fy, s.cz0 + 1) }
        val read = g.tabletBySanctum.containsKey(key)
        val tablet = intArrayOf(s.tabletX, s.tabletY, s.tabletZ)
        when (s.puzzle) {
            Sanctum.P_ECHOES -> {
                val n = echoesFound(s); val rest = s.pedestals.filter { now(it[0], fy, it[1]) != B.PEDESTAL_EMPTY }
                // the nearest by walking, not by crow's flight
                val left = rest.firstOrNull { e -> echoAt?.let { it[0] == e[0] && it[1] == e[1] } == true }
                    ?: rest.minByOrNull { e -> (if (onFloor) paths(s, px, pz, intArrayOf(e[0], fy, e[1])).size else 0).let { if (it == 0) 99999 else it } }
                echoAt = left
                step("Take the echoes from their pedestals ($n/${s.pedestals.size})", solved || left == null, left?.let { intArrayOf(it[0], fy, it[1]) })
            }
            Sanctum.P_LATTICE -> {
                var lit = 0; for (r in 0..3) for (c in 0..3) if (g.world.get(s.panelX0 + c, fy + 3 - r, s.panelZ) == B.GLYPH_ON) lit++
                step("Find the heart of the maze", solved || inChamber || lit > 0 && read, null)
                step("Make all 16 glyphs glow ($lit/16). A touch flips a glyph and the ones above, below, left and right of it. About ${touchesLeft(s)} touch${if (touchesLeft(s) == 1) "" else "es"} to go" + (if (hintBlock == null) ". Hint shows you each one" else ": touch the marked one"), solved, intArrayOf(s.panelX0 + 1, fy + 1, s.panelZ))
            }
            Sanctum.P_RUNES -> {
                step("Read the tablet in the heart of the maze", solved || read, tablet)
                val n = g.runeProgress[key] ?: 0
                step("Touch the runes in the order the riddle names ($n/${s.runeOrder.size})", solved, null)
            }
            Sanctum.P_CHIMES -> {
                step("Find the four singing stones in the heart of the maze", solved || inChamber, intArrayOf(s.panelX0 + 1, fy + 1, s.panelZ))
                step(if (g.chimeReady(key)) "Sing it back: touch the stones in the same order (${g.chimeInput}/${s.chimeOrder.size})" else "Touch a stone, then watch and listen to their song", solved, intArrayOf(s.panelX0 + 1, fy + 1, s.panelZ))
            }
            else -> {
                step("Read the tablet in the heart of the maze", solved || read, tablet)
                step("Tap the four rune wheels until they match the tablet's clue", solved, intArrayOf(s.panelX0 + 1, fy + 1, s.panelZ))
            }
        }
        val claimed = solved && g.world.get(s.altarX, fy, s.altarZ).let { it >= 0 && it != B.ALTAR }
        val looted = solved && chestEmptied(s.chestX, fy, s.chestZ)
        step("Touch the altar and take its Sigil", claimed, intArrayOf(s.altarX, fy, s.altarZ))
        step("Open the chest beside the altar", looted, intArrayOf(s.chestX, fy, s.chestZ))
        val doneAll = claimed && looted
        if (doneAll) { steps += Objective.Step("All done here. Climb the ladder, or return to the surface", false); target = ladderFoot(s) }
        // on the stair or in the shaft: get to the bottom first (or out, when you're finished)
        if (!onFloor && !doneAll) { steps.add(0, Objective.Step("Go down into the maze: tap Climb, or walk the stairs", false)); target = null }
        // the echoes don't need carrying anywhere: when the last is lifted, the seal opens
        if (s.puzzle == Sanctum.P_ECHOES && !solved && s.pedestals.isNotEmpty() && echoesFound(s) == s.pedestals.size) { g.inv.remove(I.ECHO, minOf(3, g.inv.count(I.ECHO))); g.solve(s) }
        if (hintBlock != null && hintT > 0f && !solved) hintBlock = nextHint(s) ?: hintBlock
        if (solved && !wasSolved) hintBlock = null
        wasSolved = solved
        objective = Objective("SANCTUM  ·  ${Sanctum.puzzleNames[s.puzzle]}", steps, !solved && s.puzzle != Sanctum.P_ECHOES && inChamber, doneAll)
        goal = target
        path = if (target != null && onFloor) paths(s, px, pz, target!!) else FloatArray(0)
    }

    private fun paths(s: Sanctum, px: Int, pz: Int, t: IntArray) = route(px, pz, t, Sanctum.FY, s.shaftX0 + 1, minOf(s.oz, s.shaftZ0) + 1, s.ox + s.size, s.oz + s.size)
    private fun ladderFoot(s: Sanctum) = intArrayOf(s.shaftX0 + 1, Sanctum.FY, s.shaftZ0 + 2)

    // ------------------------------------------------------------------ catacombs
    private fun catacomb(d: Dungeon, px: Int, pz: Int) {
        plan = { x, y, z -> d.blockAt(x, y, z) }
        val fy = Dungeon.FY; val onFloor = g.player.y < fy + 1.6f
        val slain = d.key in g.bossesDown
        val (bx, by, bz) = d.bossChest()
        val looted = slain && chestEmptied(bx, by, bz)
        val inHall = d.isBossRoom(px, pz) && onFloor
        val steps = ArrayList<Objective.Step>()
        if (!onFloor && !looted) steps += Objective.Step("Climb down into the halls", false)
        steps += Objective.Step("Find the guardian's hall", slain || inHall)
        steps += Objective.Step("Defeat ${d.bossName}", slain)
        steps += Objective.Step("Open the guardian's chest", looted)
        var found = 0; var total = 0
        for (i in 0 until d.n) for (j in 0 until d.n) d.lootChest(i, j)?.let { (cx, cy, cz) -> total++; if (chestEmptied(cx, cy, cz)) found++ }
        if (looted) steps += Objective.Step("All done. Climb the ladder, or return to the surface" + (if (found < total) " (${total - found} smaller chest${if (total - found > 1) "s" else ""} still hidden)" else ""), false)
        val target = when { !onFloor -> null; looted -> intArrayOf(d.ex - 1, fy, d.ez); else -> intArrayOf(bx, by, bz) }
        objective = Objective("CATACOMB  ·  ${d.bossName}" + (if (total > 0) "  ·  chests $found/$total" else ""), steps, false, looted)
        goal = if (inHall && !slain) null else target
        path = if (target != null && !(inHall && !slain)) route(px, pz, target, fy, d.x0, d.z0, d.x1, d.z1) else FloatArray(0)
    }

    // ------------------------------------------------------------------ the thread of light
    /** Shortest walk across the floor to stand beside the target; keeps off pressure plates when it can. */
    private fun route(px: Int, pz: Int, t: IntArray, fy: Int, x0: Int, z0: Int, x1: Int, z1: Int): FloatArray = bfs(px, pz, t, fy, x0, z0, x1, z1, true) ?: bfs(px, pz, t, fy, x0, z0, x1, z1, false) ?: FloatArray(0)

    private fun bfs(px: Int, pz: Int, t: IntArray, fy: Int, x0: Int, z0: Int, x1: Int, z1: Int, avoidPlates: Boolean): FloatArray? {
        val w = x1 - x0 + 1; val h = z1 - z0 + 1
        if (px !in x0..x1 || pz !in z0..z1 || w <= 0 || h <= 0) return null
        val from = IntArray(w * h) { -2 }
        val q = IntArray(w * h); var a = 0; var b = 0
        val start = (pz - z0) * w + (px - x0)
        from[start] = -1; q[b++] = start
        var end = -1
        while (a < b) {
            val c = q[a++]; val x = c % w + x0; val z = c / w + z0
            if (abs(x - t[0]) + abs(z - t[2]) <= 1) { end = c; break }
            for (k in 0 until 4) {
                val nx = x + (if (k == 0) 1 else if (k == 1) -1 else 0); val nz = z + (if (k == 2) 1 else if (k == 3) -1 else 0)
                if (nx !in x0..x1 || nz !in z0..z1) continue
                val n = (nz - z0) * w + (nx - x0)
                if (from[n] != -2) continue
                val feet = now(nx, fy, nz); val head = now(nx, fy + 1, nz)
                if (feet < 0 || head < 0 || B.solid[feet] || B.solid[head]) continue
                if (avoidPlates && feet == B.PLATE) continue
                from[n] = c; q[b++] = n
            }
        }
        if (end < 0) return null
        val cells = ArrayList<Int>(); var c = end
        while (c >= 0) { cells += c; c = from[c] }
        cells.reverse()
        val out = FloatArray(cells.size * 3)
        for ((i, k) in cells.withIndex()) { out[i * 3] = k % w + x0 + 0.5f; out[i * 3 + 1] = fy.toFloat(); out[i * 3 + 2] = k / w + z0 + 0.5f }
        return out
    }

    // ------------------------------------------------------------------ hints
    fun hint() {
        val s = Sanctum.near(g.seed, floor(g.player.x).toInt(), floor(g.player.z).toInt()) ?: return
        val b = nextHint(s)
        if (b == null) { g.say("Nothing more to show you here."); return }
        hintBlock = b; hintT = 600f
        g.say(when (s.puzzle) {
            Sanctum.P_LATTICE -> "A light marks the glyph to touch. Touch it, and the light moves to the next, until they all glow."
            Sanctum.P_RUNES -> "Your thread marks the next rune."
            Sanctum.P_WHEELS -> { val i = b[0] - s.panelX0; "This wheel should show the Rune of ${B.RUNE_NAMES[s.wheelTarget[i]]}. Keep tapping it." }
            else -> if (g.chimeReady(g.skey(s))) "Your thread marks the next stone to touch." else "Touch any stone to hear the song. Then the thread will mark each stone in turn."
        })
    }

    private fun latticeState(s: Sanctum): Int { var state = 0; for (i in 0 until 16) if (g.world.get(s.panelX0 + i % 4, Sanctum.FY + 3 - i / 4, s.panelZ) == B.GLYPH_ON) state = state or (1 shl i); return state }
    /** How few touches would finish the glyph wall from here. */
    private fun touchesLeft(s: Sanctum) = Integer.bitCount(solveLattice(latticeState(s)))

    /** The first time you stand before each kind of puzzle, it is explained, and you can ask to be shown the way through it. */
    private fun explain(s: Sanctum) {
        if (g.dialog != null || g.reading != null || !g.tipsShown.add("puzzle_${s.puzzle}")) return
        val (title, text) = when (s.puzzle) {
            Sanctum.P_LATTICE -> "The wall of glyphs" to "Make all 16 glyphs glow.\n\nTouching a glyph flips five of them: the one you touch, and the ones right above, below, left and right of it. Dark ones light up, and lit ones go dark. Little lights show which ones before you touch.\n\nThe order doesn't matter, and touching the same glyph twice undoes it. This wall is ${touchesLeft(s)} touches from done."
            Sanctum.P_RUNES -> "The rune stones" to "Six runes stand around this room. Read the tablet: its riddle names some of them, in order. Touch those runes in that order. A wrong one starts you over, and that's all it does."
            Sanctum.P_CHIMES -> "The singing stones" to "Touch any of the four stones and they'll play a short song, one stone lighting at a time. Then play it back: touch the stones in the same order. If you miss one, just listen again."
            Sanctum.P_WHEELS -> "The rune wheels" to "Four wheels are set in the wall. Each tap turns a wheel to its next rune. The tablet tells you which rune belongs on each, from left to right."
            else -> "The three echoes" to "The seal opens when you've lifted three echoes from their pedestals out in the maze. The thread of light leads you to each one."
        }
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        if (s.puzzle != Sanctum.P_ECHOES) opts += "Guide me, one step at a time" to { it: Game -> it.dialog = null; hint() }
        opts += (if (s.puzzle == Sanctum.P_ECHOES) "I'll find them" else "Let me work it out") to { it: Game -> it.dialog = null; if (s.puzzle != Sanctum.P_ECHOES) it.say("Tap Hint on the card whenever you'd like to be shown the next step.") }
        g.dialog = Dialog(title, text, opts, 0xFFC89BFF)
    }

    private fun nextHint(s: Sanctum): IntArray? {
        val fy = Sanctum.FY; val key = g.skey(s)
        return when (s.puzzle) {
            Sanctum.P_LATTICE -> {
                val sol = solveLattice(latticeState(s))
                if (sol == 0) null else { val i = Integer.numberOfTrailingZeros(sol); intArrayOf(s.panelX0 + i % 4, fy + 3 - i / 4, s.panelZ) }
            }
            Sanctum.P_RUNES -> s.runeOrder.getOrNull(g.runeProgress[key] ?: 0)?.let { intArrayOf(s.runeX[it], s.runeY, s.runeZ[it]) }
            Sanctum.P_CHIMES -> if (g.chimeReady(key)) s.chimeOrder.getOrNull(g.chimeInput)?.let { intArrayOf(s.panelX0 + it, fy + 1, s.panelZ) } else intArrayOf(s.panelX0, fy + 1, s.panelZ)
            Sanctum.P_WHEELS -> (0 until 4).firstOrNull { g.world.get(s.panelX0 + it, fy + 1, s.panelZ) != B.RUNE0 + s.wheelTarget[it] }?.let { intArrayOf(s.panelX0 + it, fy + 1, s.panelZ) }
            else -> null
        }
    }

    // ------------------------------------------------------------------ things that must stay
    /** Parts of a place you need to get in, out or finish it. They can't be broken. */
    fun essential(x: Int, y: Int, z: Int, id: Int): Boolean {
        if (g.deep.active) return id == B.DEEP_GATE
        Sanctum.near(g.seed, x, z)?.let { s ->
            if (s.inShaft(x, z) && s.blockAt(x, y, z, g.world.gen.height(s.shaftX0 + 2, s.shaftZ0 + 2)) == id) return true
            if (y < Sanctum.FY + 6 && id == B.CHEST && x == s.chestX && z == s.chestZ) return true
        }
        Dungeon.at(g.seed, x, z, g.world.gen)?.let { d ->
            if (abs(x - d.ex) <= 3 && abs(z - d.ez) <= 3 && d.blockAt(x, y, z) == id) return true
            val (bx, by, bz) = d.bossChest(); if (x == bx && y == by && z == bz && id == B.CHEST) return true
            if (id == B.DEEP_GATE) return true
        }
        return false
    }

    /** Puts back rungs of the way out if they were ever broken (older versions let you do that). */
    private fun repair(px: Int, pz: Int) {
        val s = run { for (dz in intArrayOf(0, -24, 24)) for (dx in intArrayOf(0, 24, -24)) Sanctum.of(g.seed, Sanctum.regionOf(px + dx), Sanctum.regionOf(pz + dz))?.let { if (abs(it.shaftX0 - px) < 28 && abs(it.shaftZ0 - pz) < 28) return@run it }; null }
        if (s != null) {
            val k = g.skey(s); if (repairedAt == k || !g.world.ready(s.shaftX0 + 1, s.shaftZ0 + 2)) return
            repairedAt = k
            val top = maxOf(g.world.gen.height(s.shaftX0 + 2, s.shaftZ0 + 2), Sanctum.FY + 4)
            for (y in Sanctum.FY..top) if (g.world.get(s.shaftX0 + 1, y, s.shaftZ0 + 2) != B.LADDER) g.world.set(s.shaftX0 + 1, y, s.shaftZ0 + 2, B.LADDER)
            return
        }
        val d = Dungeon.nearest(g.seed, px.toFloat(), pz.toFloat(), g.world.gen, 1) ?: return
        if (abs(d.ex - px) > 28 || abs(d.ez - pz) > 28 || repairedAt == d.key + 7 || !g.world.ready(d.ex - 1, d.ez)) return
        repairedAt = d.key + 7
        for (y in Dungeon.FY..d.surface) if (g.world.get(d.ex - 1, y, d.ez) != B.LADDER) g.world.set(d.ex - 1, y, d.ez, B.LADDER)
    }

    // ------------------------------------------------------------------ ladders
    var climbing = false; private var lx = 0; private var lz = 0; private var bottom = 0; private var top = 0; private var dir = 1
    private var exitT = -1f; private val ex0 = FloatArray(3); private val ex1 = FloatArray(3)

    /** A ladder within reach: its column and a rung near your height. */
    fun nearLadder(r: Float = 2.6f): IntArray? {
        val px = floor(g.player.x).toInt(); val py = floor(g.player.y + 0.1f).toInt(); val pz = floor(g.player.z).toInt()
        // around a Sanctum's stairwell the ladder is always the thing to reach for
        val shaft = listOf(Sanctum.of(g.seed, Sanctum.regionOf(px), Sanctum.regionOf(pz)), Sanctum.of(g.seed, 0, 0)).any { it != null && px in it.shaftX0 - 2..it.shaftX0 + 6 && pz in it.shaftZ0 - 2..it.shaftZ0 + 6 && (py > Sanctum.FY + 5 || px < it.ox) }
        val rr = if (shaft) 5f else r; val ri = rr.toInt() + 1
        var best: IntArray? = null; var bd = rr * rr
        for (dz in -ri..ri) for (dx in -ri..ri) {
            val ddx = px + dx + 0.5f - g.player.x; val ddz = pz + dz + 0.5f - g.player.z; val d = ddx * ddx + ddz * ddz
            if (d >= bd) continue
            for (dy in (if (shaft) intArrayOf(0, -1, 1, -2, 2, -3) else intArrayOf(0, -1, 1, -2, 2))) if (g.world.get(px + dx, py + dy, pz + dz) == B.LADDER) { best = intArrayOf(px + dx, py + dy, pz + dz); bd = d; break }
        }
        return best
    }

    /** "Climb up" or "Climb down" for the ladder in reach. */
    fun climbLabel(l: IntArray): String { measure(l); return if (goingUp()) "Climb\nup" else "Climb\ndown" }
    private fun measure(l: IntArray) {
        lx = l[0]; lz = l[2]; top = l[1]; bottom = l[1]
        while (g.world.get(lx, top + 1, lz) == B.LADDER) top++
        while (g.world.get(lx, bottom - 1, lz) == B.LADDER) bottom--
    }
    private fun goingUp(): Boolean = when { g.player.y > top - 0.6f -> false; g.player.y < bottom + 1.6f -> true; else -> true }

    fun startClimb(l: IntArray) {
        measure(l)
        dir = if (goingUp()) 1 else -1
        climbing = true; exitT = -1f
        g.leaveMount()
        g.cancelAct()
        g.player.vx = 0f; g.player.vy = 0f; g.player.vz = 0f; g.player.fallSpeed = 0f
        if (dir > 0 && g.player.y < bottom) g.player.y = bottom.toFloat()
        g.sound(Sfx.STEP_HARD)
    }

    /** Runs the climb. While it does, the stick only chooses up or down. */
    fun stepClimb(dt: Float, stickY: Float, jump: Boolean) {
        val p = g.player
        p.vx = 0f; p.vy = 0f; p.vz = 0f; p.onGround = true; p.fallSpeed = 0f
        if (exitT >= 0f) {
            exitT += dt * 4f; val k = exitT.coerceAtMost(1f)
            p.x = ex0[0] + (ex1[0] - ex0[0]) * k; p.z = ex0[2] + (ex1[2] - ex0[2]) * k; p.y = maxOf(ex0[1], ex1[1]) + (if (k >= 1f) 0f else 0.05f)
            if (k >= 1f) { p.y = ex1[1]; climbing = false; exitT = -1f; var guard = 0; while (!p.free(g.world, p.x, p.y, p.z) && guard++ < 6) p.y += 0.5f }
            return
        }
        if (stickY > 0.5f) dir = 1 else if (stickY < -0.5f) dir = -1
        val k = (dt * 12f).coerceAtMost(1f)
        p.x += (lx + 0.5f - p.x) * k; p.z += (lz + 0.5f - p.z) * k
        p.y += dir * (if (jump) 8f else 5.6f) * dt
        p.walkPhase += dt * 4f
        if (((p.walkPhase * 0.5f) % 1f) < dt * 2f) g.sound(Sfx.STEP_HARD, pitch = 1.2f)
        if (dir > 0 && p.y >= top + 1f) { p.y = top + 1f; leave(true) }
        else if (dir < 0 && p.y <= bottom.toFloat()) { p.y = bottom.toFloat(); leave(false) }
    }

    private fun leave(up: Boolean) {
        val p = g.player; val y0 = floor(p.y + 0.01f).toInt()
        ex0[0] = p.x; ex0[1] = p.y; ex0[2] = p.z
        val s = Sanctum.near(g.seed, lx, lz)
        if (!up && s != null && s.inShaft(lx, lz)) { set(s.shaftX0 + 4.5f, Sanctum.FY.toFloat(), s.shaftZ0 + 2.5f); return }
        var best: FloatArray? = null; var bd = 1e9f
        for (dz in -2..2) for (dx in -2..2) {
            if (dx == 0 && dz == 0) continue
            for (dy in (if (up) intArrayOf(0, 1, -1, 2) else intArrayOf(0, 1, -1))) {
                val x = lx + dx; val y = y0 + dy; val z = lz + dz
                val below = g.world.get(x, y - 1, z)
                if (below <= 0 || !B.solid[below] || !p.free(g.world, x + 0.5f, y.toFloat(), z + 0.5f)) continue
                val d = (dx * dx + dz * dz) + abs(dy) * 1.5f
                if (d < bd) { bd = d; best = floatArrayOf(x + 0.5f, y.toFloat(), z + 0.5f) }
            }
        }
        val b = best
        if (b == null) { climbing = false; return }
        set(b[0], b[1], b[2])
    }
    private fun set(x: Float, y: Float, z: Float) { ex1[0] = x; ex1[1] = y; ex1[2] = z; exitT = 0f }

    /** Straight back up to the daylight, once a place is finished. */
    fun toSurface() {
        if (objective?.canLeave != true) return
        if (g.deep.active) { g.deep.leave(); return }
        val px = floor(g.player.x).toInt(); val pz = floor(g.player.z).toInt()
        val s = Sanctum.near(g.seed, px, pz)
        val (x, z) = if (s != null) (s.shaftX0 - 2) to (s.shaftZ0 + 2) else { val d = Dungeon.at(g.seed, px, pz, g.world.gen) ?: return; (d.ex - 5) to d.ez }
        val y = if (g.world.ready(x, z)) g.world.surfaceY(x, z) else g.world.gen.height(x, z)
        g.travelTo(x + 0.5f, y + 1f, z + 0.5f, "the surface")
    }

    companion object {
        private val press = IntArray(16) { i -> var m = 1 shl i; val x = i % 4; val y = i / 4; if (x > 0) m = m or (1 shl (i - 1)); if (x < 3) m = m or (1 shl (i + 1)); if (y > 0) m = m or (1 shl (i - 4)); if (y < 3) m = m or (1 shl (i + 4)); m }
        /** Which glyphs to touch to light all sixteen from this state (fewest touches), as a bit mask. */
        fun solveLattice(state: Int): Int {
            var best = 0; var bn = 99
            for (row in 0 until 16) {
                // choose the first row's touches; each later row is then forced
                var st = state; var sol = 0
                for (i in 0 until 4) if (row and (1 shl i) != 0) { st = st xor press[i]; sol = sol or (1 shl i) }
                for (i in 4 until 16) if (st and (1 shl (i - 4)) == 0) { st = st xor press[i]; sol = sol or (1 shl i) }
                if (st == 0xFFFF) { val n = Integer.bitCount(sol); if (n < bn) { bn = n; best = sol } }
            }
            return best
        }
    }
}
