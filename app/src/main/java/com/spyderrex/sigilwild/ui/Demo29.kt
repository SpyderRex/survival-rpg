package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.SeaSpot
import com.spyderrex.sigilwild.engine.WorldKind
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Npcs
import com.spyderrex.sigilwild.game.Ore
import com.spyderrex.sigilwild.game.Sail
import kotlin.math.atan2
import kotlin.math.floor

fun demo29(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("sea_")) return false
    val q = n.removePrefix("sea_").split("_")
    fun clean(g: Game) { g.dialog = null; g.reading = null; g.tipNow = null; g.graceT = 9999f; g.hp = 100f }
    /** The submersible over a place: it sinks by itself while the picture's waited for. */
    fun over(g: Game, x: Int, z: Int, mark: Int, sink: Boolean) { clean(g); if (g.sea.aboard) g.sea.drop(); val s = g.sea.sub; s.mark = 0; g.player.x = x + 0.5f; g.player.z = z + 0.5f; g.player.y = 31f; g.sea.build(mark, g.player.x, g.player.z); s.at = g.worlds.id; s.x = x + 0.5f; s.z = z + 0.5f; s.y = g.world.gen.waterLevel(x, z) - 1.5f; s.charge = 100f; s.lamps = true; g.sea.board(); g.input.sink = sink }
    when (q[0]) {
        "set" -> g0.post { g -> clean(g); g.roads.inline = true; val hx = floor(g.player.x).toInt() + 3; val hz = floor(g.player.z).toInt(); val hy = g.world.surfaceY(hx, hz) + 1; g.world.set(hx, hy, hz, B.HEARTH); g.marks[Game.pack(hx, hy, hz)] = B.HEARTH; g.towns.hearthPlaced(hx, hy, hz); clean(g); g.campLevel = g.campLevels.size; g.tipsOn = false; g.difficulty = 1; g.level = 16; g.time = 0.2f; repeat(26) { val p = Npcs.make(g.rnd); p.recruited = true; p.hutBuilt = true; g.npcs += p }; g.stats["town_level"] = 6; for (i in listOf(I.SUB, I.PEARL, I.KELP, I.DRIED_KELP, I.SHELL, I.GEL, I.CORAL, I.SPONGE, I.CHOWDER, I.DIVE_HELM, I.DEEP_SUIT, I.SCALE, I.TRIDENT, I.PGLASS, I.GLOWCORAL, I.SUNKEN)) g.inv.add(i, 1) }
        "shore" -> { vm.closeMenu(); vm.setZoom(0.2f); g0.post { g -> clean(g); val b = g.world.gen.seas.near!!; val s = g.sea.shore(b); g.player.x = s[0]; g.player.z = s[1]; g.player.y = 60f; g.camYaw = atan2(b.z - s[1], b.x - s[0]); g.camPitch = -0.2f } }
        "swim" -> { vm.closeMenu(); vm.setZoom(0f); g0.post { g -> clean(g); g.equip[com.spyderrex.sigilwild.game.Slot.HEAD] = I.DIVE_HELM; val b = g.world.gen.seas.near!!; val c = g.world.gen.seas.specials(b).first { it.type == SeaSpot.BELL }; if (g.sea.aboard) g.sea.drop(); g.player.x = c.x + 6f; g.player.z = c.z + 0.5f; g.player.y = 29f; g.camYaw = atan2(c.z - g.player.z, c.x - g.player.x); g.camPitch = -0.25f; g.input.sink = true } }
        "sub" -> { vm.closeMenu(); vm.setZoom(0f); g0.post { g -> val b = g.world.gen.seas.near!!; val sp = g.world.gen.seas.specials(b); val c = when (q[1]) { "bell" -> sp.first { it.type == SeaSpot.BELL && it.k == 0 }; "city" -> sp.first { it.type == SeaSpot.CITY }; "deep" -> sp.first { it.type == SeaSpot.BELL && it.k == 2 }; else -> sp.first { it.type == SeaSpot.BELL && it.k == 1 } }; val off = if (c.type == SeaSpot.CITY) 24 else 6; g.time = 0.2f; over(g, c.x - off, c.z, if (q[1] == "bell") 1 else if (q[1] == "deep") 3 else 2, true); g.camYaw = 0f; g.camPitch = -0.12f; Log.i("SigilTest", "sub to ${q[1]} at ${c.x},${c.z} deep ${c.deep}") } }
        "stop" -> g0.post { g -> g.input.sink = false; clean(g); g.sea.life.let { l -> Log.i("SigilTest", "at depth ${g.sea.depth(g.sea.sub.y)} layer ${g.sea.layer} mobs ${g.mobs.size}: ${g.mobs.mapNotNull { it.fin?.name }}; also ${g.world.also?.toList()}") } }
        "whale" -> { vm.setZoom(0f); g0.post { g -> g.input.sink = false; clean(g); val b = g.world.gen.seas.near!!; over(g, b.x, b.z, 2, false); g.sea.sub.y = 14f; g.time = 0.2f; g.camYaw = 0f; g.camPitch = 0f; val f = g.sea.life.here.first { it.name.startsWith("Hearthback") }; val m = g.sea.life.make(f, g.sea.sub.x + 17f, g.sea.sub.y + 1f, g.sea.sub.z); m.yaw = 1.57f; g.mobs.add(m); for ((k, sm) in g.sea.life.here.filter { it.len < 1.5f && it.from < 40 }.take(6).withIndex()) repeat(3) { g.mobs.add(g.sea.life.make(sm, g.sea.sub.x + 6f + it, g.sea.sub.y + k * 0.6f - 1f, g.sea.sub.z - 4f + k * 1.6f)) } } }
        "port" -> { vm.closeMenu(); vm.setZoom(0.55f); g0.post { g -> clean(g); if (g.sea.aboard) g.sea.drop(); g.input.sink = false; if (g.sea.port.mine.isEmpty()) { g.sea.port.begin(true); Log.i("SigilTest", "asked: home ${g.hasHome} ${g.messages.takeLast(2)}") }; val p = g.sea.port.mine.firstOrNull(); if (p == null) Log.i("SigilTest", "no harbor") else { while (p.stage < 4) { g.inv.add(I.SILVER, 2000); val st = p.stage; g.sea.port.hurry(p); if (p.stage == st) break }; clean(g); g.player.x = p.wx(20, 0) + 0.5f; g.player.z = p.wz(20, 0) + 0.5f; g.player.y = p.level + 6f; g.time = if (q.size > 1) 0.72f else 0.2f; g.sea.port.ship.mark = 2; g.sea.port.ship.hull = g.sea.port.ship.hullMax; g.sea.port.bring(p.wx(37, 0) + 0.5f, p.wz(37, 0) + 0.5f, true); Log.i("SigilTest", "harbor ${p.name} stage ${p.stage} at ${p.cx},${p.cz}") } } }
        "desk" -> { vm.closeMenu(); g0.post { g -> clean(g); g.sea.port.desk() } }
        "ship" -> { vm.closeMenu(); vm.setZoom(0.12f); g0.post { g -> clean(g); if (g.sea.aboard) g.sea.drop(); val b = g.world.gen.seas.near!!; g.player.x = b.x + 0.5f; g.player.z = b.z + 0.5f; g.player.y = 34f; g.time = if (q.size > 2) 0.72f else 0.2f; g.sea.port.ship.mark = q[1].toInt(); g.sea.port.ship.hull = g.sea.port.ship.hullMax } }
        "aboard" -> g0.post { g -> clean(g); g.sea.port.bring(g.player.x, g.player.z, true); g.sea.port.board(); g.camYaw = g.sea.port.ship.yaw + 0.5f; g.camPitch = -0.25f; val v = g.sea.port.ship; g.sea.port.sails.clear(); for (k in 0..3) g.sea.port.sails.add(Sail(k, v.x + 40f, v.z - 34f + k * 20f, 1.1f, "x", 3 + k)); g.guideTo("Test", v.x + 200f, v.z); Log.i("SigilTest", "aboard ${g.sea.sailing}") }
        "rig" -> { vm.closeMenu(); vm.setZoom(0.5f); g0.post { g -> clean(g); if (g.sea.aboard) g.sea.drop(); g.roads.inline = false; for (k in 0 until 4000) if (!g.works.settle()) break; val o = Ore.valueOf(q[1]); val d = g.works.digs.firstOrNull { it.ore == o }; if (d == null) Log.i("SigilTest", "no $o") else { d.known = true; d.owner = 1; while (d.stage < 3) g.works.up(d); g.player.x = d.cx + 5.5f; g.player.z = d.cz + 5.5f; g.player.y = 64f; g.time = 0.2f; g.hp = 100f; g.camPitch = -0.35f; Log.i("SigilTest", "$o stage ${d.stage} laid ${d.laid} at ${d.cx},${d.cz}") } } }
        "page" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 17; vm.openMenu(Menu.JOURNAL) }
        "pack" -> { vm.closeDialog(); vm.closeReading(); vm.openMenu(Menu.PACK) }
        "map" -> { vm.closeDialog(); vm.closeReading(); vm.openMenu(Menu.MAP) }
        "go" -> { vm.closeMenu(); g0.post { g -> clean(g); g.input.sink = false; if (g.sea.aboard) g.sea.drop(); val k = WorldKind.valueOf(q[1]); val p = (0..6).flatMap { r -> (-r..r).flatMap { y -> (-r..r).mapNotNull { x -> Cosmos.system(g.homeSeed, 0, x, y) } } }.flatMap { it.planets }.first { it.kind == k && it.id != 0L }; g.worlds.go(p.id); clean(g); Log.i("SigilTest", "to ${p.name} ${p.kind} sea ${g.world.gen.seas.near?.name}") } }
    }
    return true
}
