package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Hazard
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Mob
import com.spyderrex.sigilwild.game.MobType
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

fun demo35(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("ng_")) return false; val q = n.removePrefix("ng_").split("_")
    fun shut() { vm.closeWheel(); vm.closeMenu(); vm.closeChest(); vm.closeDialog(); vm.closeReading() }
    fun clean(g: Game) { g.dialog = null; g.reading = null; g.tipNow = null; g.tipsOn = false; g.graceT = 9999f; g.hp = g.maxHp.toFloat(); g.level = 14; g.weather = com.spyderrex.sigilwild.game.Weather.CLEAR; g.weatherAmt = 0f; g.hazards.clear(); g.paused = false }
    fun flat(g: Game) { val x0 = floor(g.player.x).toInt(); val z0 = floor(g.player.z).toInt(); val y0 = floor(g.player.y).toInt(); for (dz in -11..11) for (dx in -5..18) { for (y in y0..y0 + 9) if (g.world.get(x0 + dx, y, z0 + dz) > 0) g.world.set(x0 + dx, y, z0 + dz, B.AIR); if (g.world.get(x0 + dx, y0 - 1, z0 + dz).let { it <= 0 || !B.solid[it] }) g.world.set(x0 + dx, y0 - 1, z0 + dz, B.GRASS) } }
    when (q[0]) {
        "set" -> { shut(); g0.post { g -> clean(g); g.tutor.stop(); g.tipsOn = false; g.difficulty = 2; g.applyDifficulty(); flat(g); g.camYaw = 0f; g.camPitch = -0.22f; g.day = 8 } }
        "zoo" -> { shut(); g0.post { g -> clean(g); g.time = if (q.last() == "night") 0.6f else 0.18f; g.mobs.clear(); g.camYaw = 0f; g.camPitch = -0.16f; val l = q[1].split("-"); for ((i, s) in l.withIndex()) { val m = Mob(MobType.entries[s.toInt()], g.player.x + 6.5f + (i % 2) * 1.8f, g.player.y + (if (MobType.entries[s.toInt()] == MobType.GALESHRIEK) 1.6f else 0.05f), g.player.z + (i - (l.size - 1) / 2f) * 2.3f, 3); m.yaw = 3.14f; m.attackAnim = 0.4f; m.homeX = m.x; m.homeZ = m.z; if (m.type != MobType.GALESHRIEK) m.onGround = true; g.mobs.add(m) }; g.paused = true } }
        "haz" -> { shut(); g0.post { g -> clean(g); g.time = if (q.last() == "night") 0.6f else 0.18f; g.mobs.clear(); g.camPitch = -0.45f; val p = g.player; val h = g.hazards; h.burst(p.x + 6f, p.y, p.z - 6f, 2.4f, 4f, 0f, "x"); h.line(p.x + 3f, p.y, p.z - 1f, 0.2f, 9f, 0.9f, 4f, 0f, "x", 0xFFFF90C8); h.pool(p.x + 5f, p.y, p.z + 5f, 2.4f, 0f, 9f, 0f, "x", 0xFF9AD040, 0); h.ring(p.x + 11f, p.y, p.z + 1f, 8f, 1.4f, 0f, "x") } }
        "fight" -> { shut(); g0.post { g -> clean(g); g.time = if (q.last() == "night") 0.62f else 0.2f; g.mobs.clear(); g.camYaw = 0f; g.camPitch = -0.3f; val t = MobType.entries[q[1].toInt()]; if (t in com.spyderrex.sigilwild.game.Guardians.all) g.guardians.raise(t, g.player.x + 7f, g.player.y + 0.1f, g.player.z, 5).also { it.skillA = 0.2f; it.skillB = 0.6f } else g.mobs.add(Mob(t, g.player.x + 8f, g.player.y + 0.1f, g.player.z, 5).also { it.aggro = true; it.skillA = 0.4f; it.skillB = 0.8f }) } }
        "look" -> { shut(); g0.post { g -> clean(g); g.mobs.clear(); g.time = q[1].toFloat() / 100f; g.camYaw = q[2].toFloat() / 100f; g.camPitch = q[3].toFloat() / 100f; if (q.getOrNull(4) == "storm") { g.weather = 2; g.weatherAmt = 1f } } }
        // somewhere with water in front of you
        "sea" -> { shut(); g0.post { g -> clean(g); g.mobs.clear(); g.time = q[1].toFloat() / 100f; var best: IntArray? = null
            loop@ for (r in 30..900 step 12) for (k in 0 until 40) { val x = (cos(k * 0.157f) * r).toInt(); val z = (sin(k * 0.157f) * r).toInt(); val h = g.world.gen.height(x, z); if (h !in Chunk.SEA + 1..Chunk.SEA + 3 || g.world.gen.waterLevel(x, z) >= h) continue; for (a in 0 until 8) { val c = cos(a * 0.785f); val s = sin(a * 0.785f); if ((8..40 step 8).all { d -> g.world.gen.waterLevel((x + c * d).toInt(), (z + s * d).toInt()) > g.world.gen.height((x + c * d).toInt(), (z + s * d).toInt()) + 1 }) { best = intArrayOf(x, h, z, a); break@loop } } }
            val b = best; Log.i("SigilTest", "shore ${b?.toList()}"); if (b != null) { g.player.x = b[0] + 0.5f; g.player.y = b[1] + 2f; g.player.z = b[2] + 0.5f; g.started = false; g.camYaw = b[3] * 0.785f; g.camPitch = -0.12f } } }
        "die" -> { shut(); g0.post { g -> clean(g); g.graceT = 0f; g.difficulty = 1; g.applyDifficulty(); g.inv.add(I.GLIMMER, 9); g.inv.add(I.IRON, 22); g.inv.add(I.STEEL, 5); g.npcs.takeIf { it.isEmpty() }?.add(com.spyderrex.sigilwild.game.Npcs.make(g.rnd)); if (!g.hasHome) { g.hasHome = true; g.homeX = floor(g.player.x).toInt() - 40; g.homeZ = floor(g.player.z).toInt() - 20; g.homeY = g.world.gen.height(g.homeX, g.homeZ) + 1 }; g.wardT = 0f; g.hurt(99999f, "the Hollow", true) } }
        "bundle" -> { shut(); g0.post { g -> clean(g); g.falls.list.firstOrNull()?.let { b -> g.player.x = b.x - 5f; g.player.z = b.z; g.player.y = g.world.surfaceY(floor(b.x - 5f).toInt(), floor(b.z).toInt()) + 1.2f; g.camYaw = 0f; g.camPitch = -0.2f; Log.i("SigilTest", "bundle ${b.x} ${b.y} ${b.z} things ${b.things.size}") } } }
        "trial" -> { shut(); g0.post { g -> clean(g); g.trials.begin(q[1].toInt(), 12f); Log.i("SigilTest", "trial ${g.trials.kind} ${g.trials.x} ${g.trials.z}"); if (g.trials.open) { g.player.x = g.trials.x - 11f; g.player.z = g.trials.z + 0.5f; g.player.y = g.world.gen.height(g.trials.x - 11, g.trials.z) + 2f; g.started = false; g.camYaw = 0f; g.camPitch = -0.25f } } }
        "wave" -> { g0.post { g -> g.graceT = 9999f; g.player.x = g.trials.x - 1.5f; g.player.z = g.trials.z + 0.5f; g.trials.act()?.go?.invoke() } }
        "red" -> { shut(); g0.post { g -> clean(g); g.mobs.clear(); g.stats["red_next"] = g.day; g.time = 0.52f } }
        "deep" -> { shut(); g0.post { g -> clean(g); g.stats["deep_rx"] = g.player.x.toInt(); g.stats["deep_ry"] = g.player.y.toInt(); g.stats["deep_rz"] = g.player.z.toInt(); val e = com.spyderrex.sigilwild.game.Deep::class.java.getDeclaredMethod("enter", Int::class.java); e.isAccessible = true; e.invoke(g.deep, q[1].toInt()) } }
        "hall" -> g0.post { g -> val f = g.deep.floor; if (f != null) { g.player.x = f.cx(f.endI) - 3.5f; g.player.z = f.cz(f.endJ) + 0.5f; g.player.y = com.spyderrex.sigilwild.engine.DeepFloor.FY + 0.1f; g.camYaw = 0f; g.camPitch = -0.2f; g.graceT = 9999f } }
        "up" -> { shut(); g0.post { g -> g.dialog = null; g.deep.leave() } }
        "bare" -> vm.bare = q[1] == "1"
        "q" -> vm.changeQuality(q[1].toInt())
        "menu" -> { shut(); g0.post { it.dialog = null }; vm.openMenu(Menu.SETTINGS) }
        "fps" -> { val s = vm.settings; Log.i("SigilTest", "fps ${q.getOrNull(1)} ${s.fps} scale ${s.scaleNow} errors ${s.errors} mobs ${g0.mobs.size} parts ${g0.particles.size}") }
        "unpause" -> g0.post { it.paused = false }
    }
    return true
}
