package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What everybody does all day. Whoever isn't talking, sleeping or on watch finds something that wants doing: they go to wherever a roof
 * is going up and hammer at it, or out to the trees and the stones and the long grass, and carry what they get back on their shoulders.
 * What they bring goes into the stockpile, and every load brings the next building a little nearer.
 */
class Chores(private val g: Game) {
    companion object {
        const val BUILD = 1; const val CHOP = 2; const val STONE = 3; const val FIBER = 4; const val TEND = 5
        const val HAMMER = 1; const val AXE = 2; const val PICK = 3; const val HOE = 4
        private val atWork = listOf("Left a bit. No, your left.", "Is this bit the door?", "Pass me the other hammer.", "That's straight. Ish.", "Who measured this?", "Mind your thumbs.", "It'll look better with a roof on.", "Up a bit. Down a bit. There.", "Whose idea was a window?", "That's holding the rest up. Don't touch that.")
        private val atWood = listOf("Stand clear!", "Timber!", "Mind your heads!", "There she goes!")
    }
    private class Job(val kind: Int, var x: Float, var z: Float) { var stage = 0; var t = 0f; var beat = 0.3f; var age = 0f; var id = 0; var n = 0; var bx = 0; var by = 0; var bz = 0; var b: Building? = null; var long = 7f; var way = 0f }
    private val jobs = WeakHashMap<Npc, Job>(); private val idle = WeakHashMap<Npc, Float>(); private val begun = WeakHashMap<Building, Float>()
    private val r get() = g.rnd
    /** How many are hammering this very moment. */
    @Volatile var hands = 0; private set
    private var count = 0; private var look = 0f; private var felled = 0; private var loads = 0; private var today = -1; private var word = 0f

    /** Once a frame, before anybody moves. */
    fun begin(dt: Float) {
        hands = count; count = 0; word -= dt; look -= dt
        if (today != g.day) { today = g.day; felled = 0; loads = 0 }
        for (b in g.buildings) if (!b.done) begun[b] = (begun[b] ?: 0f) + dt
    }
    /** Has it been started, but nobody's got there yet? They're given a moment to come over with their hammers. */
    fun waiting(b: Building): Boolean = (begun[b] ?: 0f).let { it < 10f && hands == 0 && jobs.values.any { j -> j.b === b } }
    /** How long one block takes. A town that's just starting is a few people and one ladder. */
    fun pace(old: Float): Float = if (g.folk.eager() > 1f) max(old, 0.13f / (1f + hands * 0.4f)) else old

    private fun clear(m: Mob) { m.tool = 0; m.load = 0; if (m.rest == 1) m.rest = 0 }
    fun drop(n: Npc, m: Mob, after: Float) { jobs.remove(n); clear(m); m.hasGoal = false; idle[n] = after }
    fun busy(n: Npc) = jobs.containsKey(n)
    val working get() = jobs.size
    /** For looking over: who's doing what. */
    fun tally(): Map<Int, Int> = jobs.values.groupingBy { it.kind }.eachCount()

    /** Finds something for this one to do, or goes on with it. False if they'd rather go for a stroll. */
    fun step(n: Npc, m: Mob, dt: Float): Boolean {
        val j = jobs[n]
        if (off(n, m)) { if (j != null) drop(n, m, 2f) else if (m.tool != 0 || m.load != 0) clear(m); return false }
        // somebody wants a word: down tools for a moment
        if (m.attend > 0f) { if (j != null) { m.hasGoal = false; if (m.rest == 1) m.rest = 0; return true }; return false }
        if (j == null) {
            val left = (idle[n] ?: (r.nextFloat() * 4f)) - dt; idle[n] = left; if (left > 0f || look > 0f) return false
            look = 0.12f; val q = find(n, m); if (q == null) { idle[n] = 2f + r.nextFloat() * 4f; return false }
            jobs[n] = q; idle.remove(n); return true
        }
        j.age += dt; if (j.age > 95f || m.noWay > 3.5f || m.lost >= 2) { m.noWay = 0f; m.lost = 0; drop(n, m, 1f + r.nextFloat() * 3f); return false }
        if (j.kind == BUILD) build(n, m, j, dt) else gather(n, m, j, dt)
        return true
    }
    private fun off(n: Npc, m: Mob): Boolean = !g.folk.on || n.following || n.small || g.love.isDear(n) && g.party.isNotEmpty() || g.raiding || g.camps.going(m) || m.inWater ||
        n.trade == Trade.GUARD && g.pop() > 5 || (g.isNight || g.weatherAmt > 0.75f) && g.housing() >= g.pop()

    // ------------------------------------------------------------------ what wants doing
    private fun find(n: Npc, m: Mob): Job? {
        val site = g.buildings.firstOrNull { !it.done && g.dist2(it.cx, it.cz, m.x, m.z) < 90f * 90f }
        if (site != null && jobs.values.count { it.b === site } < min(8, 3 + g.pop() / 3)) return Job(BUILD, 0f, 0f).also { it.b = site; it.way = r.nextFloat() * 6.283f; side(it, m) }
        // a big town has people for everything else; a small one hasn't
        if (r.nextFloat() > (if (g.folk.eager() > 1f) 0.92f else 0.55f)) return null
        val farm = if (n.trade == Trade.FORAGER || n.trade == Trade.COOK || r.nextFloat() < 0.15f) g.buildings.filter { it.done && it.plan == Plan.FARM }.randomOrNull(r) else null
        if (farm != null && r.nextFloat() < 0.5f) { val a = r.nextFloat() * 6.283f; return Job(TEND, farm.cx + cos(a) * 2.2f, farm.cz + sin(a) * 2.2f).also { it.long = 9f; it.id = I.WHEAT; it.n = 1 } }
        // another world has ground of its own to dig, and it's what they build with there
        if (g.worlds.away) { val give = g.towns.style.gives.randomOrNull(r) ?: return null; for (k in 0 until 12) { val a = r.nextFloat() * 6.283f; val d = 9f + r.nextFloat() * 26f; val x = floor(g.homeX + cos(a) * d).toInt(); val z = floor(g.homeZ + sin(a) * d).toInt(); if (!g.world.ready(x, z) || !Sense.ground(g.world, x + 0.5f, z + 0.5f) || g.buildingAt(x, z) != null) continue; val y = g.world.surfaceY(x, z); if (abs(y - m.y) > 7f) continue
            return Job(STONE, x + 0.5f, z + 0.5f).also { it.bx = x; it.by = y; it.bz = z; it.id = give.first; it.n = 2; it.long = 8f + r.nextFloat() * 3f } }; return null }
        val first = when (n.trade) { Trade.MASON, Trade.SMITH -> STONE; Trade.FORAGER, Trade.COOK, Trade.MYSTIC -> FIBER; else -> CHOP }
        return seek(first, m) ?: seek(if (first == CHOP) FIBER else CHOP, m)
    }
    /** Looks at a few dozen places round about, the way you'd look about you. */
    private fun seek(kind: Int, m: Mob): Job? {
        val reach = min(70f, g.townRadius() * 0.8f + 8f); var best: Job? = null; var bd = 1e9f
        for (k in 0 until 46) {
            val a = r.nextFloat() * 6.283f; val d = 7f + sqrt(r.nextFloat()) * reach; val x = floor(g.homeX + cos(a) * d).toInt(); val z = floor(g.homeZ + sin(a) * d).toInt(); if (!g.world.ready(x, z)) continue
            val top = g.world.surfaceY(x, z); var y = top; val hit = when (kind) {
                CHOP -> { while (y > top - 14 && g.world.get(x, y, z).let { it > 0 && Timber.crown[it] || it == B.AIR }) y--; if (y > 1 && g.world.get(x, y, z).let { it > 0 && Timber.trunk[it] } && !g.isEdit(x, y, z)) { while (y > 2 && g.world.get(x, y - 1, z).let { it > 0 && Timber.trunk[it] }) y--; g.world.get(x, y - 1, z) != B.AIR } else false }
                STONE -> { if (g.world.get(x, top + 1, z) == B.LOOSE_STONES) { y = top + 1; true } else g.world.get(x, top, z).let { it == B.STONE || it == B.GRAVEL } && !g.isEdit(x, top, z) }
                else -> { y = top + 1; g.world.get(x, y, z).let { it == B.TALL_GRASS || it == B.BERRY_BUSH || it == B.REED || it == B.FALLEN_BRANCH } && !g.isEdit(x, y, z) } }
            if (!hit || abs(y - m.y) > 9f) continue; val q = g.dist2(x + 0.5f, z + 0.5f, m.x, m.z) + r.nextFloat() * 120f; if (q >= bd || jobs.values.any { it.bx == x && it.bz == z }) continue
            bd = q; best = Job(kind, x + 0.5f, z + 0.5f).also { it.bx = x; it.by = y; it.bz = z }
        }
        return best?.also { val b = g.world.get(it.bx, it.by, it.bz); when (kind) { CHOP -> { it.id = B.LOG; it.n = 3; it.long = 8f + r.nextFloat() * 4f }; STONE -> { it.id = B.COBBLE; it.n = 3; it.long = if (b == B.LOOSE_STONES) 1.6f else 8f }; else -> { it.id = if (b == B.BERRY_BUSH) I.DUSKBERRY else if (b == B.FALLEN_BRANCH) I.STICK else I.FIBER; it.n = 3; it.long = 3.2f } } }
    }

    // ------------------------------------------------------------------ raising a roof
    /** Somewhere to stand, along the outside of the walls. */
    private fun side(j: Job, m: Mob) {
        val b = j.b ?: return; val w = b.plan.footW(b.rot) / 2f + 1.1f; val d = b.plan.footD(b.rot) / 2f + 1.1f
        for (k in 0 until 8) { val a = j.way + k * 0.785f; val s = min(w / max(0.01f, abs(cos(a))), d / max(0.01f, abs(sin(a)))); val x = b.cx + cos(a) * s; val z = b.cz + sin(a) * s; if (Sense.ground(g.world, x, z) && abs(g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1 - b.y) < 5) { j.way = a; j.x = x; j.z = z; return } }
        j.x = b.cx + w; j.z = b.cz
    }
    private fun build(n: Npc, m: Mob, j: Job, dt: Float) {
        val b = j.b!!; if (b.done) { if (m.distTo(g.player) < 16f && word <= 0f) { word = 14f; g.townlife.say(m, listOf("There. That's a ${b.plan.title.lowercase()}.", "Who's first in?", "It's even standing up.", "Not bad. Next!").random(r)) }; drop(n, m, 0.6f + r.nextFloat() * 2f); return }
        if (g.dist2(m.x, m.z, j.x, j.z) > 1.5f && j.stage == 0) { m.tool = HAMMER; m.goalX = j.x; m.goalZ = j.z; m.goalR = 0.9f; m.hasGoal = true; return }
        j.stage = 1; count++; m.hasGoal = false; m.tool = HAMMER; m.rest = 1; m.restYaw = atan2(b.cz - m.z, b.cx - m.x); j.t += dt; j.beat -= dt
        if (j.beat <= 0f) { j.beat = 0.62f + r.nextFloat() * 0.35f; m.attackAnim = 1f; val near = m.distTo(g.player); if (near < 24f) { if (r.nextFloat() < 0.6f) g.sound(Sfx.HAMMER, m.x, m.z, 0.9f + r.nextFloat() * 0.2f, 0.45f); chips(m, 0xFFC8A070.toInt()) }
            if (near < 15f && word <= 0f && r.nextFloat() < 0.06f) { word = 16f; g.townlife.say(m, atWork.random(r)) } }
        // along to the next bit of wall
        if (j.t > 8f + (n.look and 3)) { j.t = 0f; j.stage = 0; j.way += 1.1f + r.nextFloat(); j.age = min(j.age, 40f); m.rest = 0; side(j, m) }
    }
    private fun chips(m: Mob, c: Int) { if (g.particles.size > 380) return; for (k in 0 until 3) g.particles.add(Particle(m.x + cos(m.restYaw) * 0.7f, m.y + 1.1f, m.z + sin(m.restYaw) * 0.7f, r.nextFloat() * 1.6f - 0.8f, 1f + r.nextFloat(), r.nextFloat() * 1.6f - 0.8f, 0.45f, c, 0.05f, 6f)) }

    // ------------------------------------------------------------------ out, and back with something
    private fun gather(n: Npc, m: Mob, j: Job, dt: Float) {
        when (j.stage) {
            0 -> { m.tool = when (j.kind) { CHOP -> AXE; STONE -> PICK; else -> HOE }; val near = if (j.kind == TEND) 1.2f else 1.75f
                if (g.dist2(m.x, m.z, j.x, j.z) < near * near + 0.4f) { j.stage = 1; j.t = 0f } else { m.goalX = j.x; m.goalZ = j.z; m.goalR = near - 0.35f; m.hasGoal = true } }
            1 -> {
                m.hasGoal = false; m.rest = 1; m.restYaw = atan2(j.z - m.z, j.x - m.x); j.t += dt; j.beat -= dt; val near = m.distTo(g.player)
                if (j.beat <= 0f) { j.beat = 0.8f + r.nextFloat() * 0.3f; m.attackAnim = 1f; if (near < 22f) { g.sound(when (j.kind) { CHOP -> Sfx.CHOP; STONE -> Sfx.MINE; else -> Sfx.RUSTLE }, m.x, m.z, 0.9f + r.nextFloat() * 0.2f, 0.4f); chips(m, when (j.kind) { CHOP -> 0xFFB08850.toInt(); STONE -> 0xFF9A9A9A.toInt(); else -> 0xFF7AA850.toInt() }) } }
                if (j.t < j.long) return
                val b = g.world.get(j.bx, j.by, j.bz)
                if (j.kind == CHOP && b > 0 && Timber.trunk[b] && !g.isEdit(j.bx, j.by, j.bz) && felled < 5 + g.pop() / 3) { felled++; if (near < 26f && word <= 0f) { word = 8f; g.townlife.say(m, atWood.random(r)) }
                    // down it comes, and the town has the wood
                    g.world.quietly { g.world.set(j.bx, j.by, j.bz, B.AIR); g.timber.cut(j.bx, j.by, j.bz, m.x, m.z, true, true) }; j.n = 1 }
                else if (j.kind == STONE && b == B.LOOSE_STONES || j.kind == FIBER && (b == B.TALL_GRASS || b == B.FALLEN_BRANCH)) g.world.quietly { g.world.set(j.bx, j.by, j.bz, B.AIR) }
                m.rest = 0; m.tool = 0; m.load = when (j.kind) { CHOP -> 1; STONE -> 2; else -> 3 }; j.stage = 2; j.age = min(j.age, 30f)
                // to the work, if there is any; or home
                val site = g.buildings.firstOrNull { !it.done }; if (site != null) { j.b = site; j.way = atan2(m.z - site.cz, m.x - site.cx); side(j, m) } else { val a = atan2(m.z - g.homeZ - 0.5f, m.x - g.homeX - 0.5f) + r.nextFloat() * 0.8f - 0.4f; j.x = g.homeX + 0.5f + cos(a) * 2.6f; j.z = g.homeZ + 0.5f + sin(a) * 2.6f }
            }
            else -> {
                if (g.dist2(m.x, m.z, j.x, j.z) > 3.2f) { m.goalX = j.x; m.goalZ = j.z; m.goalR = 1.3f; m.hasGoal = true; return }
                loads++; val full = loads > 10 + g.pop() * 4; val k = if (full) 0 else j.n * (if (g.folk.focus == Folk.STORES) 2 else 1); if (k > 0) g.stock(j.id, k); g.folk.lend(if (full) 0.6f else 1.6f)
                if (m.distTo(g.player) < 18f) { if (k > 0) g.pop(m.x, m.y + 2.1f, m.z, "+$k ${I.name(j.id)}", 0xFFC8D8A8.toInt()); g.sound(if (j.kind == STONE) Sfx.STONES else if (j.kind == CHOP) Sfx.PLACE_WOOD else Sfx.RUSTLE, m.x, m.z, 1f, 0.4f) }
                drop(n, m, (if (g.folk.eager() > 1f) 0.8f else 4f) + r.nextFloat() * 5f)
            }
        }
    }
}
