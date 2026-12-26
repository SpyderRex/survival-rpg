package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Mob
import com.spyderrex.sigilwild.game.MobType
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

fun demo28(vm: GameVM, g0: Game, n: String): Boolean {
    fun ground(g: Game, x: Float, z: Float) = g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1.05f
    when (n) {
        "pset" -> g0.post { g -> g.tipNow = null; g.tipsOn = false; g.dialog = null; g.reading = null; g.difficulty = 1; g.level = 16; g.stats["town_level"] = 6; g.time = 0.25f; val v = g.voyage; g.stats["star_stage"] = 3; g.stats["launches"] = 2; v.tier = 2; v.fuel = 30; for (id in listOf(I.IRON, I.COAL, I.STEEL, I.SILVER, I.STAR_METAL, I.GLIMMER, I.STARFUEL, B.PLANKS, B.STONE_BRICK)) g.inv.add(id, 60) }
        "ppl" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 16; vm.openMenu(Menu.JOURNAL) }
        "jq" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 0; vm.openMenu(Menu.JOURNAL) }
        "lead" -> { vm.closeMenu(); g0.post { g -> g.dialog = null; g.reading = null; g.peoples.audience(g.worlds.planet!!) } }
        "teach" -> { vm.closeMenu(); g0.post { g -> g.dialog = null; g.reading = null; g.day++; val t0 = System.nanoTime(); g.peoples.teach(g.worlds.planet!!); Log.i("SigilTest", "taught in ${(System.nanoTime() - t0) / 1000000} ms, era ${g.peoples.era(g.worlds.planet!!)}") } }
        "clr" -> { vm.closeMenu(); vm.closeDialog(); vm.closeReading(); g0.post { g -> g.dialog = null; g.reading = null; g.tipNow = null; Log.i("SigilTest", "at ${g.worlds.planet?.name} ${g.player.x},${g.player.y},${g.player.z} mobs ${g.mobs.size} natives ${g.mobs.count { it.npc?.race != null }} settling ${g.world.settling} err ${g.world.lastError} fps ${vm.settings.fps} mood ${g.score.mood} ${g.score.theme} playing ${vm.audio.playing} obj ${g.worlds.objective()?.first}") } }
        "face1" -> g0.post { g -> val m = g.mobs.filter { it.npc?.race != null && !it.dead }.minByOrNull { it.distTo(g.player) }; if (m != null) { g.player.x = m.x + 2.6f; g.player.z = m.z + 0.6f; g.player.y = ground(g, g.player.x, g.player.z); m.attend = 8f; g.camYaw = atan2(m.z - g.player.z, m.x - g.player.x); g.camPitch = -0.1f } }
        "folk12" -> { vm.setZoom(0f); g0.post { g -> g.dialog = null; g.reading = null; g.mobs.clear(); for ((k, rc) in Race.entries.withIndex()) { val a = g.camYaw + ((k % 6) - 2.5f) * 0.24f; val d = if (k < 6) 5f else 7.6f; val x = g.player.x + cos(a) * d; val z = g.player.z + sin(a) * d; g.mobs.add(Mob(MobType.SURVIVOR, x, ground(g, x, z), z).also { m -> m.npc = g.worlds.native(rc, Random(k * 7 + 3)); m.homeX = x; m.homeZ = z; m.attend = 60f; m.coat = longArrayOf(0xC84A3AL, 0x3A7AC8L, 0x3A9A5AL, 0xC89A2AL)[k % 4]; m.yaw = a + 3.14f }) } } }
        "army6" -> { vm.setZoom(0f); g0.post { g -> g.dialog = null; g.reading = null; g.mobs.clear(); for ((k, rc) in listOf(Race.VASK, Race.SKARN, Race.KESH, Race.AUREL, Race.GRUMM, Race.THRENN).withIndex()) { val a = g.camYaw + (k - 2.5f) * 0.25f; val d = 6f; val x = g.player.x + cos(a) * d; val z = g.player.z + sin(a) * d; g.mobs.add(Mob(MobType.SOLDIER, x, ground(g, x, z), z, 1, champion = k == 1).also { m -> m.kin = rc; m.coat = 0xC84A3AL; m.helm = true; m.stun = 30f; m.yaw = a + 3.14f; m.archer = k % 3 == 2 }) } } }
        "folkA", "folkB" -> { vm.setZoom(0f); g0.post { g -> g.dialog = null; g.reading = null; g.mobs.clear(); for ((k, rc) in Race.entries.drop(if (n == "folkA") 0 else 6).take(6).withIndex()) { val a = g.camYaw + (k - 2.5f) * 0.2f; val d = 4.6f; val x = g.player.x + cos(a) * d; val z = g.player.z + sin(a) * d; g.mobs.add(Mob(MobType.SURVIVOR, x, ground(g, x, z), z).also { m -> m.npc = g.worlds.native(rc, Random(k * 7 + 3)); m.homeX = x; m.homeZ = z; m.attend = 60f; m.coat = longArrayOf(0xC84A3AL, 0x3A7AC8L, 0x3A9A5AL, 0xC89A2AL)[k % 4]; m.yaw = a + 3.14f }) } } }
        "base", "embassy" -> { vm.setZoom(0f); g0.post { g -> g.dialog = null; g.reading = null; g.mobs.clear(); val pl = if (n == "base") com.spyderrex.sigilwild.game.Plan.OUTPOST else com.spyderrex.sigilwild.game.Plan.EMBASSY; val x = floor(g.player.x + cos(g.camYaw) * 13f).toInt(); val z = floor(g.player.z + sin(g.camYaw) * 13f).toInt(); val b = g.folk.raise(pl, intArrayOf(x - 4, g.world.surfaceY(x, z) + 1, z - 4, 1)); g.player.x = b.cx + 11f; g.player.z = b.cz + 1f; g.player.y = ground(g, g.player.x, g.player.z); g.camYaw = 3.14f; g.camPitch = -0.12f } }
        "embdlg" -> { vm.closeMenu(); g0.post { g -> g.dialog = null; g.reading = null; g.peoples.embassy() } }
        "smap2" -> { vm.closeDialog(); vm.closeReading(); vm.openMenu(Menu.STARS) }
        "choose" -> { vm.closeMenu(); vm.openMenu(Menu.MUSIC) }
        else -> { val low = n.startsWith("in_"); if (!n.startsWith("to_") && !low) return false; vm.closeMenu(); vm.setZoom(if (low) 0.12f else 0.55f); g0.post { g -> val q = n.split('_'); g.dialog = null; g.reading = null; g.tipNow = null; g.graceT = 9999f; g.time = if (q.size > 3 && q[3] == "n") 0.75f else 0.25f
            val here = g.worlds.planet; val p = if (q[1] == "here") here!! else if (q[1].length <= 2) Cosmos.system(g.homeSeed, 0, 0, 0)!!.planets[q[1].toInt()] else (0..9).flatMap { r -> (-r..r).flatMap { y -> (-r..r).filter { x -> maxOf(abs(x), abs(y)) == r }.mapNotNull { x -> Cosmos.system(g.homeSeed, 0, x, y) } } }.flatMap { s -> s.planets }.first { w -> !w.isHome && (w.goal.name == q[1] || w.race?.name == q[1] || w.kind.name == q[1]) }
            if (here?.id != p.id) g.worlds.go(p.id); val w = g.worlds.planet!!; val t = when (q[2]) { "engine" -> Planet.ENGINE; "heart" -> Planet.HEART; "light" -> Planet.LIGHT; "grove" -> Planet.GROVE; "nest" -> Planet.NEST; "lair" -> Planet.LAIR; "key" -> Planet.KEY; "vault" -> Planet.VAULTS; "fallen" -> Planet.FALLEN; "lost" -> Planet.LOST; "fort" -> Planet.FORT; "table" -> Planet.TABLE; else -> Planet.CITY }
            val s = w.sites.firstOrNull { it.type == t } ?: w.sites.first(); val r = if (t == Planet.CITY) (s.plan?.rad(w.era) ?: 20) + 5f else s.r + 5f; val a = if (low) 0.02f else 0.35f; g.player.x = s.x + cos(a) * r; g.player.z = s.z + sin(a) * r; g.player.y = g.world.gen.height(floor(g.player.x).toInt(), floor(g.player.z).toInt()) + (if (low) 1.2f else if (t == Planet.CITY) 9f else 2f); g.player.fallSpeed = 0f; g.player.vy = 0f; g.camYaw = a + 3.14f; g.camPitch = if (low) 0.06f else if (t == Planet.CITY) -0.3f else -0.2f; Log.i("SigilTest", "to ${w.name} ${w.kind} ${w.goal} ${w.soc?.name} ${w.soc?.plot} era ${w.era}") } }
    }
    return true
}
