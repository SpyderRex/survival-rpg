package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Npcs
import com.spyderrex.sigilwild.game.Plan
import kotlin.math.atan2
import kotlin.math.floor

fun demo33(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("sp_")) return false; val q = n.removePrefix("sp_").split("_")
    fun shut() { vm.closeMenu(); vm.closeChest(); vm.closeDialog(); vm.closeReading() }
    fun clean(g: Game) { g.graceT = 9999f; g.hp = 100f; g.weather = com.spyderrex.sigilwild.game.Weather.CLEAR; g.weatherAmt = 0f; g.time = 0.2f }
    when (q[0]) {
        "set" -> { shut(); g0.post { g -> clean(g); g.dialog = null; g.tutor.stop(); g.tipsOn = false; val v = g.voyage; g.stats["star_stage"] = 3; g.stats["launches"] = 3; v.promote(2); v.at = g.worlds.id; v.fuel = 9; v.x = g.player.x + 12f; v.z = g.player.z + 3f; v.y = g.world.surfaceY(floor(v.x).toInt(), floor(v.z).toInt()) + 1f
            if (!g.hasHome) { val x = floor(g.player.x).toInt() - 5; val z = floor(g.player.z).toInt() + 2; val y = g.world.surfaceY(x, z) + 1; g.world.set(x, y, z, B.HEARTH); g.towns.hearthPlaced(x, y, z); g.dialog = null }; repeat(4) { g.npcs.add(Npcs.make(g.rnd).also { p -> p.recruited = true; p.hutBuilt = true }) } } }
        "pick" -> vm.chooseDialog(q[1].toInt())
        "pad" -> { shut(); g0.post { g -> clean(g); g.dialog = null; val b = g.buildings.firstOrNull { it.plan == Plan.PAD } ?: return@post; g.player.x = b.cx - 6.5f; g.player.z = b.cz + 1.5f; g.player.y = b.y + 1.1f; g.player.vy = 0f; g.camYaw = atan2(b.cz - g.player.z, b.cx - g.player.x); g.camPitch = -0.25f } }
        "act" -> g0.post { g -> g.worldAct()?.go?.invoke() }
        "away" -> { shut(); g0.post { g -> clean(g); g.dialog = null; g.player.x += q[1].toFloat(); g.player.y = 90f; g.started = false } }
        "map" -> { shut(); vm.openMenu(Menu.MAP) }
        "ships" -> { shut(); g0.post { g -> g.dialog = null }; vm.journalTab = 19; vm.openMenu(Menu.JOURNAL) }
        "say" -> g0.post { g -> val v = g.voyage; Log.i("SigilTest", "ship ${v.whereabouts()} at ${v.x} ${v.y} ${v.z}, on a pad ${v.onPad()}, far ${v.far}, send ${v.sendable}; act ${g.worldAct()?.label}; dialog ${g.dialog?.title} ${g.dialog?.options?.map { it.first }}") }
    }
    return true
}
