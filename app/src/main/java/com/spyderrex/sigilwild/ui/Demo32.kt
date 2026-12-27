package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Npcs
import com.spyderrex.sigilwild.game.Plan
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

fun demo32(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("tu_")) return false; val q = n.removePrefix("tu_").split("_")
    fun shut() { vm.closeMenu(); vm.closeChest(); vm.closeDialog(); vm.closeReading() }
    fun clean(g: Game) { g.graceT = 9999f; g.hp = 100f; g.weather = com.spyderrex.sigilwild.game.Weather.CLEAR; g.weatherAmt = 0f }
    when (q[0]) {
        "say" -> g0.post { g -> val c = g.tutor.card; Log.i("SigilTest", "lesson ${g.tutor.key} state ${g.tutor.state} on ${g.tutor.on}: ${c?.n}/${c?.of} ${c?.praise ?: c?.view?.text} [${c?.view?.spot}] got ${c?.view?.got} off ${g.tutor.off()} ui ${g.tutor.ui} dialog ${g.dialog?.title} hand ${g.hotbarItem()} msgs ${g.messages.takeLast(2).map { it.text }} fps ${"%.1f".format(vm.settings.fps)}") }
        "to" -> { shut(); g0.post { g -> clean(g); g.dialog = null; if (!g.tutor.on) g.tutor.start(); var k = 0; while (g.tutor.on && g.tutor.key != q[1] && k++ < 30) g.tutor.skip() } }
        "yes" -> vm.chooseDialog(0)
        "stand" -> g0.post { g -> val a = g.tutor.card?.view?.at; if (a != null) { val x = a[0] + 2.6f; val z = a[2] + 1.2f; g.player.x = x; g.player.z = z; g.player.y = g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1.2f; g.camYaw = atan2(a[2] - z, a[0] - x); g.camPitch = -0.45f } }
        "down" -> g0.post { g -> g.camPitch = -0.6f }
        "home" -> { shut(); g0.post { g -> clean(g); g.dialog = null; if (!g.hasHome) { var x = floor(g.player.x).toInt() + 4; val z = floor(g.player.z).toInt() + 2; val y = g.world.surfaceY(x, z) + 1; g.world.set(x, y, z, B.HEARTH); g.towns.hearthPlaced(x, y, z) } } }
        "folk" -> { shut(); g0.post { g -> clean(g); g.dialog = null; g.tutor.stop(); g.time = 0.12f; repeat(q[1].toInt()) { g.npcs.add(Npcs.make(g.rnd).also { p -> p.recruited = true; p.hutBuilt = true }) } } }
        "look" -> { shut(); g0.post { g -> clean(g); g.dialog = null; val k = q[1].toInt(); val m = g.mobs.filter { it.npc != null && (if (k == 9) it.load != 0 else it.tool == k && it.rest == 1) }.minByOrNull { it.distTo(g.player) } ?: g.mobs.filter { it.tool != 0 }.minByOrNull { it.distTo(g.player) }
            Log.i("SigilTest", "looking at ${m?.npc?.name} tool ${m?.tool} load ${m?.load}; doing ${g.chores.tally()} hands ${g.chores.hands} of ${g.npcs.size}; buildings ${g.buildings.map { it.plan.title + (if (it.done) "" else "*") }} fps ${"%.1f".format(vm.settings.fps)}")
            if (m != null) { val a = m.yaw + 1.1f; val x = m.x + cos(a) * 3.4f; val z = m.z + sin(a) * 3.4f; g.player.x = x; g.player.z = z; g.player.y = g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1.2f; g.camYaw = atan2(m.z - z, m.x - x) + 0.2f; g.camPitch = -0.12f } } }
        "wide" -> { shut(); g0.post { g -> clean(g); g.dialog = null; val b = g.buildings.lastOrNull(); val cx = b?.cx ?: (g.homeX + 0.5f); val cz = b?.cz ?: (g.homeZ + 0.5f); val a = q.getOrNull(1)?.toFloat() ?: 0.6f; val x = cx + cos(a) * 13f; val z = cz + sin(a) * 13f; g.player.x = x; g.player.z = z; g.player.y = g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1.2f; g.camYaw = a + PI.toFloat(); g.camPitch = -0.25f } }
        "plans" -> g0.post { g -> g.folk.plans() }
        "hearth" -> { shut(); g0.post { g -> clean(g); g.dialog = null; g.player.x = g.homeX + 3f; g.player.z = g.homeZ + 0.5f; g.player.y = g.homeY + 1.1f; g.camYaw = PI.toFloat(); g.camPitch = -0.35f } }
    }
    return true
}
