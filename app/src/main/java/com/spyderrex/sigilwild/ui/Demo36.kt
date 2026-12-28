package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Grottos
import com.spyderrex.sigilwild.engine.WorldKind
import com.spyderrex.sigilwild.game.Caves
import com.spyderrex.sigilwild.game.Envoy
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Npcs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Caves (cv_), and what goes on without you. */
fun demo36(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("cv_")) return false; val q = n.removePrefix("cv_").split("_")
    fun shut() { vm.closeWheel(); vm.closeMenu(); vm.closeChest(); vm.closeDialog(); vm.closeReading() }
    fun clean(g: Game) { g.dialog = null; g.reading = null; g.tipNow = null; g.tipsOn = false; g.graceT = 9999f; g.hp = g.maxHp.toFloat(); g.weather = com.spyderrex.sigilwild.game.Weather.CLEAR; g.weatherAmt = 0f; g.hazards.clear(); g.paused = false }
    fun at(g: Game, x: Float, y: Float, z: Float, yaw: Float, pit: Float) { g.player.x = x; g.player.y = y; g.player.z = z; g.player.vx = 0f; g.player.vz = 0f; g.player.vy = 0f; g.player.fallSpeed = 0f; g.started = false; g.camYaw = yaw; g.camPitch = pit }
    when (q[0]) {
        "set" -> { shut(); g0.post { g -> clean(g); g.tutor.stop(); g.difficulty = 1; g.applyDifficulty(); g.time = 0.2f } }
        // cv_go_kind_out | in | hall; a kind over 10 is one of the three peoples
        "go" -> { shut(); g0.post { g -> clean(g); g.time = 0.2f; val k = q[1].toInt(); val gr = g.world.gen.grottos; val c = gr.near(g.player.x, g.player.z, 12) { if (k > 10) it.kind == Grottos.FOLK && it.folk == k - 10 else it.kind == k }; Log.i("SigilTest", "cave ${c?.name} ${c?.mx} ${c?.mz}")
            if (c != null) { val ux = cos(c.ang); val uz = sin(c.ang); if (q[2] == "out") { val x = c.mx + 0.5f - ux * 14f; val z = c.mz + 0.5f - uz * 14f; at(g, x, g.world.gen.height(floor(x).toInt(), floor(z).toInt()) + 1.3f, z, c.ang + 0.2f, 0.04f) }
                else { val r = if (q[2] == "hall") c.hall else c.last; val e = if (r.from < 0) c.ang + 3.14159f else c.rooms[r.from].let { atan2(it.z - r.z, it.x - r.x) }; at(g, r.x + cos(e) * r.r * 0.6f, r.y + 1.3f, r.z + sin(e) * r.r * 0.6f, e + 3.14159f, -0.14f) } } } }
        "talk" -> g0.post { g -> g.mobs.firstOrNull { it.quarry == Caves.TAG && it.npc != null && it.build == 1f }?.let { g.talkTo(it) } }
        "paint" -> g0.post { g -> val c = g.caves.here; val p = c?.props?.firstOrNull { it[3] == B.PAINT_HANDS }; if (p != null) g.caves.look(p[0], p[1], p[2]) }
        "shut" -> { shut(); g0.post { clean(it) } }
        "zoom" -> g0.post { g -> g.camZoom = q[1].toFloat() / 100f; g.camPitch = -1.0f }
        "sleep" -> { shut(); g0.post { g -> clean(g); val c = g.caves.bed; if (c != null) { val a = c.ang + 2.2f; val l = c.last; at(g, l.x + cos(a) * 6.5f, l.y + 1.3f, l.z + sin(a) * 6.5f, a + 3.14159f, -0.1f) } } }
        "world" -> { shut(); g0.post { g -> clean(g); val kind = WorldKind.valueOf(q[1]); val pl = (-6..6).flatMap { a -> (-6..6).map { b -> a to b } }.firstNotNullOfOrNull { (a, b) -> Cosmos.system(g.homeSeed, 0, a, b)?.planets?.firstOrNull { it.kind == kind } }; Log.i("SigilTest", "world ${pl?.name}"); if (pl != null) { g.voyage.suit = 2; g.worlds.go(pl.id) } } }
        "cart" -> { shut(); g0.post { g -> clean(g); val x0 = floor(g.player.x).toInt(); val z0 = floor(g.player.z).toInt(); val out = ArrayList<Int>(); for (k in 0 until 60) { val x = x0 + 7; val z = z0 - 30 + k; out += x; out += z; out += g.world.surfaceY(x, z) + 1 }
            val e = Envoy(999, 1L, 2L, "Larkfield", "Thornhold", 0, listOf(Npcs.make(g.rnd), Npcs.make(g.rnd)), listOf(B.PLANKS to 48, B.GLASS to 8)); e.path = out.toIntArray(); e.state = 2; e.got = listOf(B.PLANKS to 48, B.STONE_BRICK to 64, B.GLASS to 16); e.since = g.day + g.time - 0.05f; e.until = e.since + 0.1f; g.envoys.all.clear(); g.envoys.all += e; g.camYaw = 0f; g.camPitch = -0.2f } }
        "nocart" -> g0.post { it.envoys.all.clear() }
        "away" -> { shut(); g0.post { g -> clean(g); g.meanwhile.pass(q[1].toInt(), q[1].toFloat()); Log.i("SigilTest", "away ${g.dialog?.title}") } }
        "colonies" -> { shut(); vm.journalTab = q[1].toInt(); vm.openMenu(Menu.JOURNAL) }
        "settings" -> { shut(); vm.openMenu(Menu.SETTINGS) }
        "map" -> { shut(); g0.post { g -> clean(g); g.caves.ask(); g.caves.ask() }; vm.openMenu(Menu.MAP) }
        "fps" -> { val s = vm.settings; Log.i("SigilTest", "fps ${q.getOrNull(1)} ${s.fps} scale ${s.scaleNow} errors ${s.errors} mobs ${g0.mobs.size} parts ${g0.particles.size}") }
    }
    return true
}
