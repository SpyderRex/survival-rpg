package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Tool
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/** Auto: your character gathers what's around, picks up what drops, and fights what attacks, until you take the stick. */
class Auto(private val g: Game) {
    @Volatile var on = false
    private var pause = 0f; private var t = 0f
    private val skip = HashMap<Long, Long>()     // targets that couldn't be reached, and until when
    var mine = false                              // the current act was chosen by Auto

    fun toggle() { on = !on; pause = 0f; t = 0f; if (!on && mine) g.cancelAct(); mine = false; g.say(if (on) "Auto: gathering and fighting on your own. Move the stick to steer; tap Auto to stop." else "Auto off."); if (on) g.tip("auto", "Auto gathers wood, stone, sticks, berries and fiber nearby, picks up drops and defends you. It uses the best tool you carry, leaves everything you've built alone, and stops if you're badly hurt.") }
    fun stop(why: String) { on = false; if (mine) g.cancelAct(); mine = false; g.say(why) }

    /** The current target can't be reached: leave it alone for a while. */
    fun failed() { skip[Game.pack(g.actX, g.actY, g.actZ)] = System.currentTimeMillis() + 40_000L; mine = false }

    fun step(dt: Float, stick: Boolean) {
        if (!on) return
        if (stick) { pause = 1f; mine = false; return }
        if (pause > 0f) { pause -= dt; return }
        if (g.dead || g.riding != null || g.sky.flying || g.planMode != null || g.delve.climbing || g.dialog != null) return
        if (g.actKind == Game.Act.NONE) mine = false
        if (g.actKind != Game.Act.NONE && !mine) return      // you tapped something: that comes first
        if (g.hp < g.maxHp * 0.25f) { stop("Auto stopped: you're badly hurt."); return }
        t -= dt
        if (t > 0f) return
        t = 0.25f
        // fight first
        val foe = g.mobs.filter { !it.dead && !it.tame && !it.type.person && (it.aggro || it.type.hostile) && (it.type.hostile || it.type.neutral) && abs(it.y - g.player.y) < 3.5f && it.distTo(g.player) < (if (it.aggro) 11f else 7f) }.minByOrNull { it.distTo(g.player) }
        if (foe != null) { if (g.actMob !== foe) { g.actOn(foe); mine = true }; return }
        if (g.actKind != Game.Act.NONE) return
        if (g.inv.free() == 0) {
            if (g.campStores().isNotEmpty()) g.stashInCamp()
            if (g.inv.free() == 0) { stop("Auto stopped: your pack is full."); return }
        }
        val drop = g.drops.filter { it.t > 0.6f && abs(it.y - g.player.y) < 3f }.minByOrNull { g.dist2(it.x, it.z, g.player.x, g.player.z) }
        if (drop != null && g.dist2(drop.x, drop.z, g.player.x, g.player.z) < 144f) {
            val k = Game.pack(floor(drop.x).toInt(), floor(drop.y).toInt(), floor(drop.z).toInt())
            if ((skip[k] ?: 0L) < System.currentTimeMillis()) { g.walkTo(drop.x, drop.y, drop.z, "Picking up ${I.name(drop.id).lowercase()}"); mine = true; return }
        }
        if (!g.underground) {
            val f = find()
            if (f != null) { g.gatherAt(f[0], f[1], f[2]); mine = true; idle = 0 }
            else if (++idle == 16) g.say("Auto: nothing more to gather close by. Walk on a little and I'll carry on.")
        }
    }

    private fun wants(id: Int): Int = when (id) {     // the item it gives, and how many are enough
        B.LOOSE_STONES -> if (g.inv.count(B.COBBLE) < 80) 1 else 0
        B.FALLEN_BRANCH -> if (g.inv.count(I.STICK) < 60) 1 else 0
        B.BERRY_BUSH -> if (g.inv.count(I.DUSKBERRY) < 24) 2 else 0
        B.TALL_GRASS, B.REED -> if (g.inv.count(I.FIBER) < 40) 5 else 0
        B.MUSHROOM -> if (g.inv.count(B.MUSHROOM) < 12) 4 else 0
        B.LOG -> if (g.inv.count(B.LOG) < 64) 3 else 0
        B.PALE_LOG -> if (g.inv.count(B.PALE_LOG) < 32) 4 else 0
        B.COAL_ORE -> if (pick >= 1 && g.inv.count(I.COAL) < 40) 1 else 0
        B.IRON_ORE -> if (pick >= 2) 1 else 0
        B.COBBLE -> if (pick >= 1 && g.inv.count(B.COBBLE) < 80) 3 else 0
        B.CROPS, B.ROOTS -> 1
        else -> 0
    }
    private var pick = 0; private var idle = 0

    private fun find(): IntArray? {
        pick = (0 until g.inv.size).maxOf { val d = I.def(g.inv.ids[it]); if (g.inv.counts[it] > 0 && d.tool == Tool.PICK) max(1, d.tier) else 0 }
        val p = g.player; val px = floor(p.x).toInt(); val py = floor(p.y).toInt(); val pz = floor(p.z).toInt()
        val now = System.currentTimeMillis(); if (skip.size > 200) skip.clear()
        val r = 16; var best: IntArray? = null; var bs = 1e9f
        for (dz in -r..r) for (dx in -r..r) {
            val d2 = dx * dx + dz * dz; if (d2 > r * r) continue
            val d = sqrt(d2.toFloat())
            if (d >= bs) continue
            for (dy in -3..3) {
                val x = px + dx; val y = py + dy; val z = pz + dz
                val id = g.world.get(x, y, z)
                if (id <= 0) continue
                val w = wants(id); if (w == 0) continue
                if (id != B.CROPS && id != B.ROOTS && g.isEdit(x, y, z)) continue        // never what you've built
                val score = d + w + abs(dy) * 1.2f
                if (score >= bs) continue
                if ((skip[Game.pack(x, y, z)] ?: 0L) > now) continue
                if (id == B.COBBLE && !open(x, y, z)) continue
                if (wetWay(px, pz, x, z)) continue
                bs = score; best = intArrayOf(x, y, z)
            }
        }
        return best
    }
    private fun open(x: Int, y: Int, z: Int) = g.world.get(x + 1, y, z) == B.AIR || g.world.get(x - 1, y, z) == B.AIR || g.world.get(x, y, z + 1) == B.AIR || g.world.get(x, y, z - 1) == B.AIR || g.world.get(x, y + 1, z) == B.AIR
    /** Don't wander into rivers. */
    private fun wetWay(ax: Int, az: Int, bx: Int, bz: Int): Boolean {
        val n = max(abs(bx - ax), abs(bz - az)); if (n == 0) return false
        for (k in 1..n) { val x = ax + (bx - ax) * k / n; val z = az + (bz - az) * k / n; if (g.world.get(x, g.world.surfaceY(x, z), z) == B.WATER) return true }
        return false
    }
}
