package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Mob
import com.spyderrex.sigilwild.game.MobType
import com.spyderrex.sigilwild.game.Npcs
import com.spyderrex.sigilwild.game.Plan
import com.spyderrex.sigilwild.game.ShipKind
import com.spyderrex.sigilwild.game.Sigil
import com.spyderrex.sigilwild.game.Skyship
import kotlin.math.atan2
import kotlin.math.floor

fun demo34(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("mg_")) return false; val q = n.removePrefix("mg_").split("_")
    fun shut() { vm.closeWheel(); vm.closeMenu(); vm.closeChest(); vm.closeDialog(); vm.closeReading() }
    fun clean(g: Game) { g.graceT = 9999f; g.hp = 160f; g.mana = 500f; g.level = 24; g.weather = com.spyderrex.sigilwild.game.Weather.CLEAR; g.weatherAmt = 0f; g.time = if (g.time > 0.5f) 0.62f else 0.2f }
    when (q[0]) {
        "set" -> { shut(); g0.post { g -> clean(g); g.dialog = null; g.tutor.stop(); g.tipsOn = false; for (s in Sigil.entries) if (s.ordinal % 5 != 3) g.ranks[s.ordinal] = 1 + s.ordinal % 6; g.arcana.runes = 0b011110111011; for (i in 0..5) g.arcana.nodes[i % 8] = (1 shl (i % 4 + 1)) - 1; for ((i, s) in listOf(Sigil.BLAZE, Sigil.ARC, Sigil.SPIKE, Sigil.DAWN, Sigil.WINTER, Sigil.GOLEM, Sigil.VENOM, Sigil.MAW).withIndex()) { g.ranks[s.ordinal] = 3 + i % 4; g.arcana.place(s, i) }; for (k in listOf("THAW", "SHATTER", "CONDUCT", "TWILIGHT")) g.stats["weave_$k"] = 1 } }
        // foes in front of you, on open ground
        "foes" -> { shut(); g0.post { g -> clean(g); g.dialog = null; g.arcana.clear(); for (i in g.arcana.buffs.indices) g.arcana.buffs[i] = 0f; g.mobs.removeAll { it.type.hostile }; g.camYaw = 0f; g.camPitch = -0.22f; g.time = if (q.getOrNull(2) == "night") 0.7f else 0.2f
            val x0 = floor(g.player.x).toInt(); val z0 = floor(g.player.z).toInt(); val y0 = floor(g.player.y).toInt(); for (dz in -8..8) for (dx in -3..14) { for (y in y0..y0 + 9) if (g.world.get(x0 + dx, y, z0 + dz) > 0) g.world.set(x0 + dx, y, z0 + dz, B.AIR); if (g.world.get(x0 + dx, y0 - 1, z0 + dz) <= 0) g.world.set(x0 + dx, y0 - 1, z0 + dz, B.GRASS) }
            for (i in 0 until q[1].toInt()) g.mobs.add(Mob(if (i % 3 == 0) MobType.HOLLOW else if (i % 3 == 1) MobType.CUTTER else MobType.BONEGUARD, g.player.x + 6f + (i % 2) * 1.5f, g.player.y + 0.1f, g.player.z + (i - (q[1].toInt() - 1) / 2f) * 1.7f, 22).also { it.maxHp = 4000; it.hp = 4000; it.attackCd = 5f; it.aggro = true }) } }
        "cast" -> g0.post { g -> clean(g); for (s in q.drop(1)) { val f = com.spyderrex.sigilwild.game.Arcana::class.java.getDeclaredField("cds"); f.isAccessible = true; (f.get(g.arcana) as FloatArray).fill(0f); val e = com.spyderrex.sigilwild.game.Arcana::class.java.getDeclaredField("gcd"); e.isAccessible = true; e.setFloat(g.arcana, 0f); val z = Sigil.entries.first { it.name == s }; if (g.ranks[z.ordinal] == 0) g.ranks[z.ordinal] = 3; g.arcana.cast(z) } }
        "say" -> g0.post { g -> val a = g.arcana; Log.i("SigilTest", "magic: zones ${a.zones.map { it.kind }} spirits ${a.spirits.map { it.kind }} buffs ${a.status().map { it.first + it.second }} foes ${g.mobs.count { it.type.hostile }} hurt ${g.mobs.filter { it.type.hostile }.sumOf { it.maxHp - it.hp }}; known ${a.known}; slots ${a.slots.toList()}") }
        "book" -> { shut(); g0.post { g -> g.dialog = null }; vm.spellTab = q[1].toInt(); q.getOrNull(2)?.let { s -> vm.spellPick = Sigil.entries.first { it.name == s } }; vm.openMenu(Menu.SPELLS) }
        "wheel" -> { shut(); vm.openWheel() }
        "altar" -> { shut(); g0.post { g -> g.dialog = null; g.arcana.altar(2) } }
        // the new ships
        "ships" -> { shut(); g0.post { g -> clean(g); g.dialog = null; val v = g.voyage; g.stats["star_stage"] = 3; g.stats["launches"] = 3; v.promote(2); v.at = 77L; if (!g.hasHome) { val x = floor(g.player.x).toInt() - 5; val z = floor(g.player.z).toInt() + 2; val y = g.world.surfaceY(x, z) + 1; g.world.set(x, y, z, B.HEARTH); g.towns.hearthPlaced(x, y, z); g.dialog = null }
            for (k in 0 until 3) g.folk.site(Plan.PAD)?.let { g.folk.raise(Plan.PAD, it) }; if (g.buildings.none { it.plan == Plan.STARHARBOR }) g.folk.site(Plan.STARHARBOR)?.let { g.folk.raise(Plan.STARHARBOR, it) }; repeat(30) { g.npcs.add(Npcs.make(g.rnd).also { p -> p.recruited = true; p.hutBuilt = true }) }
            val key = Game.pack(g.homeX, g.homeY, g.homeZ); val now = g.day + g.time; for ((i, k) in listOf(ShipKind.PROSPECTOR, ShipKind.BUILDER, ShipKind.WARSHIP).withIndex()) g.ships.all += Skyship(60 + i, k, listOf("the Early Biscuit", "the Stubborn Kettle", "the Quiet Lantern")[i], 0L, key).also { it.since = now; it.until = now + 50f }; g.stats["sw_stage"] = 1; g.stats["sw_1"] = 1; g.stats["sw_2"] = 1
            Log.i("SigilTest", "pads ${g.buildings.count { it.plan == Plan.PAD }}, ships ${g.ships.all.map { it.kind }}") } }
        "ship" -> { shut(); vm.setZoom(0.05f); g0.post { g -> clean(g); g.dialog = null; val s = g.ships.seen().firstOrNull { it.ship.id == 60 + q[1].toInt() }; Log.i("SigilTest", "seen ${g.ships.seen().map { it.ship.kind.title + (if (it.down) " down" else " up") }}"); if (s != null) { val a = s.yaw + 0.8f; g.player.x = s.x + kotlin.math.cos(a) * 7.5f; g.player.z = s.z + kotlin.math.sin(a) * 7.5f; g.player.y = g.world.surfaceY(floor(g.player.x).toInt(), floor(g.player.z).toInt()) + 1.2f; g.camYaw = atan2(s.z - g.player.z, s.x - g.player.x); g.camPitch = -0.12f } } }
        "page" -> { shut(); g0.post { g -> g.dialog = null }; vm.journalTab = 19; vm.openMenu(Menu.JOURNAL) }
        "table" -> { shut(); g0.post { g -> g.dialog = null; g.ships.crews.table() } }
        "dig" -> { shut(); g0.post { g -> g.dialog = null; g.ships.all.firstOrNull { it.kind == ShipKind.PROSPECTOR }?.let { g.ships.crews.pickLode(it) } } }
    }
    return true
}
