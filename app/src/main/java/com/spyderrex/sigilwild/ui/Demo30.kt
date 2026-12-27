package com.spyderrex.sigilwild.ui

import android.util.Log
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.game.Mob
import com.spyderrex.sigilwild.game.MobType
import com.spyderrex.sigilwild.game.Npc
import com.spyderrex.sigilwild.game.Npcs
import com.spyderrex.sigilwild.game.Plan
import com.spyderrex.sigilwild.game.Trade
import com.spyderrex.sigilwild.game.Weather
import kotlin.math.floor

fun demo30(vm: GameVM, g0: Game, n: String): Boolean {
    if (!n.startsWith("co_")) return false
    val q = n.removePrefix("co_").split("_")
    fun clean(g: Game) { g.dialog = null; g.reading = null; g.tipNow = null; g.graceT = 9999f; g.hp = 100f; g.hunger = 100f; g.thirst = 100f; g.weather = Weather.CLEAR; g.weatherAmt = 0f }
    fun shut() { vm.closeMenu(); vm.closeDialog(); vm.closeReading() }
    when (q[0]) {
        "set" -> g0.post { g -> clean(g); g.campLevel = g.campLevels.size; g.love.taste = 1; g.difficulty = 0; repeat(16) { g.npcs.add(Npcs.make(g.rnd).also { it.recruited = true; it.hutBuilt = true }) }
            for (p in listOf(Plan.CABIN, Plan.CABIN, Plan.HOUSE, Plan.HOUSE, Plan.FARM, Plan.WELL, Plan.TAVERN)) g.folk.site(p)?.let { g.folk.raise(p, it) }
            val l = listOf(Npc("Freya Marsh", Trade.SMITH, 1078, 0, 0, true), Npc("Bram Pike", Trade.HUNTER, 2034, 0, 0, true), Npc("Fen Vane", Trade.COOK, 3111, 0, 0, true)); for (x in l) { x.hutBuilt = true; x.following = true; g.npcs.add(0, x) }; g.love.bondUp(l[0], 60)
            g.mobs.add(Mob(MobType.DOG, g.player.x + 1f, g.player.y, g.player.z).also { it.tame = true; it.petName = "Pip" }); g.mobs.add(Mob(MobType.CAT, g.player.x + 1f, g.player.y, g.player.z + 1f).also { it.tame = true; it.petName = "Moth" })
            g.voyage.tier = 2; g.voyage.fuel = 20; g.voyage.at = 0L; g.voyage.x = g.player.x + 8f; g.voyage.z = g.player.z; g.voyage.y = g.player.y; g.stats["star_stage"] = 3; g.stats["launches"] = 1; g.inv.add(B.PLANKS, 64); g.inv.add(I.BREAD, 20); g.inv.add(I.STARFUEL, 20) }
        "skim" -> { shut(); vm.setZoom(0.06f); g0.post { g -> clean(g); g.time = 0.2f; if (!g.skim.flying) { g.skim.built = true; g.skim.x = g.player.x + 1f; g.skim.y = g.player.y + 0.5f; g.skim.z = g.player.z; g.skim.board() }; g.camYaw = g.skim.yaw + (q.getOrNull(1)?.toFloatOrNull() ?: 9f) / 10f; g.camPitch = -0.25f } }
        "go" -> g0.post { g -> clean(g); g.input.moveY = 1f }
        "stop" -> g0.post { g -> clean(g); g.input.moveY = 0f; Log.i("SigilTest", "riders ${g.riders.way} ${g.mobs.filter { it.npc?.following == true }.map { "${it.npc!!.first} perch ${it.perch}" }} wings ${g.riders.wings.size}") }
        "off" -> g0.post { g -> clean(g); g.input.moveY = 0f; g.skim.drop(); g.sky.drop() }
        "deck" -> { shut(); vm.setZoom(0.05f); g0.post { g -> clean(g); g.skim.drop(); g.sky.built = true; g.sky.x = g.player.x; g.sky.z = g.player.z; g.sky.y = g.player.y + 12f; g.sky.board(); g.camYaw = g.sky.yaw + 2.2f; g.camPitch = -0.12f } }
        "fire" -> { shut(); vm.setZoom(0.04f); g0.post { g -> clean(g); g.skim.drop(); g.sky.drop(); g.time = 0.47f; g.player.x = g.homeX - 2.4f; g.player.z = g.homeZ + 2.8f; g.player.y = g.world.surfaceY(floor(g.player.x).toInt(), floor(g.player.z).toInt()) + 1.1f; g.camYaw = -0.8f; g.camPitch = -0.3f } }
        "sit" -> g0.post { g -> clean(g); g.time = 0.488f; g.townlife.sit(); Log.i("SigilTest", "sitting ${g.mobs.count { it.rest == 2 }}, saying ${g.townlife.speech.map { it.text }}") }
        "bare" -> vm.bare = true
        "full" -> vm.bare = false
        "ship" -> { shut(); g0.post { g -> clean(g); g.player.x = g.voyage.x - 5f; g.player.z = g.voyage.z; g.voyage.shipDialog() } }
        "take" -> { shut(); g0.post { g -> clean(g); g.colonies.take(6); g.space.enter(0L) } }
        "near" -> { shut(); g0.post { g -> clean(g); val p = Cosmos.system(g.homeSeed, 0, 0, 0)!!.planets.filter { !it.isHome }[q[1].toInt()]; val b = g.space.bodies.first { it.planet?.id == p.id }; g.space.x = b.x + b.r + 45f; g.space.y = b.y + 6f; g.space.z = b.z; g.space.yaw = 3.1416f; g.space.aim(b); g.space.speed = 0f } }
        "drop" -> { shut(); g0.post { g -> clean(g); g.colonies.below()?.let { g.colonies.drop(it) } } }
        "pick" -> g0.post { g -> val o = g.dialog?.options?.getOrNull(q[1].toInt()); Log.i("SigilTest", "picks ${o?.first}"); o?.second?.invoke(g); Log.i("SigilTest", "colonies ${g.colonies.list.map { it.name }} then ${g.dialog?.title}") }
        "camp" -> { shut(); vm.setZoom(0.12f); g0.post { g -> clean(g); g.time = 0.2f; for (n in g.party) { n.following = false }; g.mobs.clear()
            val c = g.camps.about(g.homeX + 420f, g.homeZ + 0.5f, 300f).firstOrNull { it.trouble != 4 && g.world.gen.waterLevel(it.x + 34, it.z) <= 0 }; Log.i("SigilTest", "camp ${c?.x} ${c?.z} ${c?.people?.size}")
            if (c != null) { val y = g.world.gen.height(c.x + 34, c.z); g.player.x = c.x + 34.5f; g.player.z = c.z + 0.5f; g.player.y = y + 2.2f; g.player.vy = 0f; g.player.fallSpeed = 0f; g.camYaw = 3.1416f; g.camPitch = -0.2f } } }
        "light" -> g0.post { g -> clean(g); val x = floor(g.player.x).toInt() + 2; val z = floor(g.player.z).toInt(); val y = g.world.surfaceY(x, z) + 1; g.world.set(x, y, z, B.HEARTH); g.marks[Game.pack(x, y, z)] = B.HEARTH; g.towns.hearthPlaced(x, y, z) }
        "just" -> g0.post { g -> g.dialog?.options?.firstOrNull { it.first.contains("just you") }?.second?.invoke(g); Log.i("SigilTest", "coming ${g.camps.coming().map { "${it.people.size} at ${it.wx} ${it.wz} wait ${it.wait}" }}") }
        "watch" -> { shut(); g0.post { g -> clean(g); g.camps.coming().minByOrNull { g.dist2(it.wx, it.wz, g.player.x, g.player.z) }?.let { c -> g.camYaw = kotlin.math.atan2(c.wz - g.player.z, c.wx - g.player.x); g.camPitch = -0.22f; Log.i("SigilTest", "they're at ${c.wx} ${c.wz}, me ${g.player.x} ${g.player.z}, ${g.mobs.count { it.npc in c.people }} walking") } } }
        "crew" -> { shut(); g0.post { g -> clean(g); g.riders.dialog() } }
        "days" -> { shut(); g0.post { g -> clean(g); g.day += q[1].toInt() } }
        "page" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = q[1].toInt(); vm.openMenu(Menu.JOURNAL) }
        "stars" -> { vm.closeDialog(); vm.closeReading(); vm.openMenu(Menu.STARS) }
        "land" -> { shut(); g0.post { g -> clean(g); val c = g.colonies.list.first(); val t = System.nanoTime(); g.space.land(Cosmos.planet(g.homeSeed, c.world)!!); Log.i("SigilTest", "landing at ${c.name} took ${(System.nanoTime() - t) / 1000000} ms: ${g.townName()} ${g.pop()} people ${g.buildings.size} buildings") } }
        "look" -> { shut(); vm.setZoom((q.getOrNull(1)?.toFloatOrNull() ?: 3f) / 10f); g0.post { g -> clean(g); g.time = 0.2f; g.camPitch = -0.35f; g.camYaw = kotlin.math.atan2(g.homeZ - g.player.z, g.homeX - g.player.x) } }
    }
    return true
}
