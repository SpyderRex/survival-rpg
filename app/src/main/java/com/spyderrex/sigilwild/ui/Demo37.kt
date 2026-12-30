package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.game.Firm
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Plan
import kotlin.math.atan2

/** The town's plan, going indoors, and shopping (ci_). */
fun demo37(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("ci_")) return false; val q = n.removePrefix("ci_").split("_")
    fun shut() { vm.closeWheel(); vm.closeMenu(); vm.closeChest(); vm.closeDialog(); vm.closeReading() }
    fun clean(g: Game) { g.dialog = null; g.reading = null; g.tipNow = null; g.tipsOn = false; g.graceT = 9999f; g.hp = g.maxHp.toFloat(); g.weather = 0; g.weatherAmt = 0f; g.hazards.clear(); g.paused = false }
    when (q[0]) {
        "set" -> { shut(); g0.post { g -> clean(g); g.tutor.stop(); g.difficulty = 0; g.applyDifficulty(); g.time = 0.2f; g.inv.add(I.SILVER, 900) } }
        "shut" -> { shut(); g0.post { clean(it) } }
        "perf" -> vm.changePerf(q[1].toInt())
        "page" -> { vm.openMenu(Menu.SETTINGS) }
        "report" -> { for (l in vm.paceReport().lines()) Log.i("SigilTest", "R " + l) }
        "heap" -> heap38(q.getOrNull(1) ?: "")
        "zoom" -> { vm.mapZoom = q[1].toInt() / 100f }
        "away" -> { shut(); val f = GameVM::class.java.getDeclaredField("leftAt"); f.isAccessible = true; vm.putDown(); f.setLong(vm, System.currentTimeMillis() - 9 * 3_600_000L); watch38(vm); vm.pickedUp() }
        "world" -> { shut(); vm.showCity(false); vm.openMenu(Menu.MAP) }
        "city" -> { shut(); vm.cityZoom = q[1].toInt() / 10f; vm.showCity(true); vm.openMenu(Menu.MAP) }
        "home" -> g0.post { g -> g.player.x = g.homeX + 3.5f; g.player.z = g.homeZ + 3.5f; g.player.y = g.homeY + 0.2f; g.camYaw = 0.6f; g.camPitch = -0.2f; g.time = 0.2f }
        "go" -> { shut(); g0.post { g -> clean(g); val c = g.city.here(); if (c != null) { val s = g.city.draw(c).spots.filter { it.name.contains(q[1]) }.maxByOrNull { g.dist2(it.gx, it.gz, g.player.x, g.player.z).let { d -> if (d > 60f * 60f) 0f else d } }; Log.i("SigilTest", "go ${s?.name}"); if (s != null) g.city.go(s) } } }
        "face" -> g0.post { g -> val p = g.way.path; if (p.size > 15) { g.camYaw = atan2(p[14] - g.player.z, p[12] - g.player.x); g.camPitch = -0.3f }; Log.i("SigilTest", "way ${p.size / 3} whole ${g.way.whole}") }
        // ci_door_PLAN: outside, looking at the door; ci_in_PLAN_DEPTH: inside
        "door", "in" -> { shut(); g0.post { g -> clean(g); g.camZoom = 0f; g.time = 0.2f; val b = g.buildings.firstOrNull { it.plan.name == q[1] && it.done && (q[1] != "SHOP" || g.biz.at(it)?.firm == Firm.JEWELER) } ?: g.buildings.first { it.plan.name == q[1] }
            val s = g.city.sill(b); val d = g.city.door(b); val dx = s?.get(2) ?: 0; val dz = s?.get(3) ?: 1; val k = if (q[0] == "door") 1.6f else -q[2].toInt() / 10f; g.player.x = d[0] + dx * k; g.player.z = d[2] + dz * k; g.player.y = b.y + 0.15f; g.player.vy = 0f; g.player.yaw = atan2(-dz.toFloat(), -dx.toFloat()); g.camYaw = g.player.yaw + (if (q[0] == "in") 0.35f else 0f); g.camPitch = -0.25f; Log.i("SigilTest", "${q[1]} ${g.indoors.why}") } }
        "walk" -> { vm.game?.input?.moveY = 1f; android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ vm.game?.input?.moveY = 0f }, q[1].toLong() * 100) }
        "counter" -> { shut(); g0.post { g -> clean(g); val b = g.buildings.firstOrNull { it.plan == Plan.SHOP && g.biz.at(it)?.firm == Firm.JEWELER } ?: g.buildings.first { it.plan == Plan.SHOP }; g.biz.counter(b); g.paused = true } }
        "market" -> { shut(); vm.openMenu(Menu.SHOP) }
        "fps" -> { val s = vm.settings; Log.i("SigilTest", "fps ${q.getOrNull(1)} ${s.fps} scale ${s.scaleNow} errors ${s.errors} in ${g0.indoors.on} k ${g0.indoors.k} ${g0.indoors.why}") }
    }
    return true
}

fun heap38(tag: String) { val r = Runtime.getRuntime(); Log.i("SigilTest", "heap $tag ${(r.totalMemory() - r.freeMemory()) shr 20} of ${r.maxMemory() shr 20} MB") }
/** Writes down what's on the loading screen, how long it's been, and how much memory's in use. */
fun watch38(vm: GameVM) { val t0 = System.currentTimeMillis(); Thread { var last = "?"; var peak = 0L; var done = false; var after = 0
    while (System.currentTimeMillis() - t0 < 150_000L) { val s = if (vm.loading) vm.catching.replace("\n", " ") else "(playing)"; val r = Runtime.getRuntime(); peak = maxOf(peak, r.totalMemory() - r.freeMemory())
        if (s != last) { last = s; Log.i("SigilTest", "at ${System.currentTimeMillis() - t0} ms: $s, heap ${(r.totalMemory() - r.freeMemory()) shr 20} peak ${peak shr 20} of ${r.maxMemory() shr 20}"); if (!vm.loading && t0 > 0 && System.currentTimeMillis() - t0 > 1500) done = true }
        if (done && after++ % 50 == 0 && after < 1000) Log.i("SigilTest", "  +${after / 10}s fps ${vm.settings.fps} heap ${(r.totalMemory() - r.freeMemory()) shr 20}")
        if (after >= 1000) break; Thread.sleep(40) } }.start() }
