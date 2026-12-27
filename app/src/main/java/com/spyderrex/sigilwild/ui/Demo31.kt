package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Plan
import com.spyderrex.sigilwild.game.ShipKind
import com.spyderrex.sigilwild.game.Skyship
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

fun demo31t(vm: GameVM, n: String): Boolean {
    when (n) {
        "ti_quit" -> { vm.closeDialog(); vm.closeReading(); vm.closeMenu(); vm.toTitle() }
        "ti_games" -> vm.titlePage = 1
        "ti_new2" -> { vm.startIn(2) }
        "ti_make" -> { vm.pendingHero.name = "Rowan"; vm.finishCreate() }
        "ti_play1" -> vm.playSlot(1)
        "ti_log" -> { val g = vm.game; Log.i("SigilTest", "slot ${vm.slot} file ${g?.saveBase?.name} day ${g?.day} home ${g?.hasHome} ${g?.townName()} pop ${g?.pop()} seed ${g?.homeSeed}; " + (1..4).map { vm.slotInfo(it).let { s -> "${s.n}:${s.used}:${s.title}:${s.where}" } }) }
        else -> return false
    }
    return true
}
fun demo31(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("sh_")) return false; val q = n.removePrefix("sh_").split("_")
    fun clean(g: Game) { g.dialog = null; g.reading = null; g.tipNow = null; g.graceT = 9999f; g.hp = 100f; g.hunger = 100f; g.thirst = 100f; g.weather = com.spyderrex.sigilwild.game.Weather.CLEAR; g.weatherAmt = 0f; g.difficulty = 0 }
    fun shut() { vm.closeMenu(); vm.closeDialog(); vm.closeReading() }
    when (q[0]) {
        "set" -> g0.post { g -> clean(g); g.time = 0.2f; repeat(3) { g.folk.site(Plan.PAD)?.let { s -> g.folk.raise(Plan.PAD, s) } }; g.folk.site(Plan.STARHARBOR)?.let { s -> g.folk.raise(Plan.STARHARBOR, s) }; g.stats["town_level"] = 5
            g.voyage.at = 0L; g.voyage.x = g.player.x + 60f; g.voyage.z = g.player.z + 60f
            val p = Cosmos.system(g.homeSeed, 0, 0, 0)!!.planets.first { !it.isHome && it.soc != null && g.colonies.why(it) == null }; g.colonies.sail(p, 6, 0L, 0f, "Test Pike")?.let { it.due = 0; it.stage = 3; it.folk = 18f }
            val now = g.day + g.time; for ((i, k) in ShipKind.entries.withIndex()) g.ships.all += Skyship(40 + i, k, listOf("the Patient Heron", "the Long Lantern", "the Honest Teapot")[i], 0L, Game.pack(g.homeX, g.homeY, g.homeZ)).also { it.since = now; it.until = now + 5f; it.trips = 4 - i }
            Log.i("SigilTest", "pads ${g.buildings.count { it.plan == Plan.PAD }} ships ${g.ships.all.size} colony ${g.colonies.list.map { it.name }}") }
        "solo" -> g0.post { g -> clean(g); for (n in g.party) n.following = false; g.mobs.clear() }
        "pad" -> { shut(); vm.setZoom(0.05f); g0.post { g -> clean(g); g.time = 0.2f; val s = g.ships.seen()[q[1].toInt()]; val a = s.yaw + 0.7f; g.player.x = s.x + cos(a) * 9f; g.player.z = s.z + sin(a) * 9f; g.player.y = s.y + 0.8f; g.camYaw = a + PI.toFloat() + 0.35f; g.camPitch = -0.14f } }
        "lift" -> g0.post { g -> clean(g); val s = g.ships.seen()[0].ship; s.state = 1; s.to = g.colonies.list[0].world; s.since = g.day + g.time; s.until = s.since + 0.2f; g.camPitch = 0.1f }
        "hail" -> { shut(); g0.post { g -> clean(g); g.ships.hail(g.ships.all[q[1].toInt()]) } }
        "order" -> { shut(); g0.post { g -> clean(g); g.ships.orderFor(g.colonies.list[0].world) } }
        "page" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = q[1].toInt(); vm.openMenu(Menu.JOURNAL) }
        "space" -> { shut(); g0.post { g -> clean(g); g.space.enter(0L); val s = g.ships.all[0]; s.state = 1; s.to = g.colonies.list[0].world; s.since = g.day + g.time - 0.05f; s.until = s.since + 0.2f; val l = g.ships.lanes().first { it.ship === s }; val sp = g.space; sp.x = l.x - cos(l.yaw) * 16f + 9f; sp.z = l.z - sin(l.yaw) * 16f + 9f; sp.y = l.y + 1f; sp.yaw = atan2(l.z - sp.z, l.x - sp.x); sp.camYaw = sp.yaw; sp.speed = 0f } }
        "stars" -> { vm.closeDialog(); vm.closeReading(); vm.openMenu(Menu.STARS) }
        "ride" -> { shut(); g0.post { g -> clean(g); g.space.active = false; val c = g.colonies.list[0]; val s = g.ships.all[0]; s.state = 0; s.world = 0L; val t = System.nanoTime(); g.ships.ride(s, c.world); Log.i("SigilTest", "rode to ${g.worlds.planet?.name} in ${(System.nanoTime() - t) / 1000000} ms: ${g.townName()} pop ${g.pop()}") } }
        "town" -> { shut(); vm.setZoom((q.getOrNull(1)?.toFloatOrNull() ?: 0f) / 10f); g0.post { g -> clean(g); g.time = 0.2f; g.player.x = g.homeX + 9.5f; g.player.z = g.homeZ + 5.5f; g.player.y = g.world.surfaceY(g.homeX + 9, g.homeZ + 5) + 1.2f; g.camPitch = -0.25f; g.camYaw = atan2(g.homeZ - g.player.z, g.homeX - g.player.x); Log.i("SigilTest", "visitors ${g.mobs.count { it.quarry == com.spyderrex.sigilwild.game.Neighbors.TAG }} ${g.neighbors.line(g.worlds.planet!!)} style ${g.towns.style.title}") } }
        "say" -> g0.post { g -> Log.i("SigilTest", "dialog ${g.dialog?.title} msgs ${g.messages.takeLast(3).map { it.text }}") }
    }
    return true
}
