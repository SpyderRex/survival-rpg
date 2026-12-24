package com.spyderrex.sigilwild

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.spyderrex.sigilwild.ui.App
import com.spyderrex.sigilwild.ui.CrashLog
import com.spyderrex.sigilwild.ui.GameVM
import com.spyderrex.sigilwild.ui.Menu
import com.spyderrex.sigilwild.ui.Screen
import com.spyderrex.sigilwild.ui.SigilTheme

class MainActivity : ComponentActivity() {
    private val vm: GameVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashLog.install(applicationContext)
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // immersive full screen
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let {
            it.hide(WindowInsetsCompat.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            SigilTheme {
                BackHandler(enabled = vm.screen != Screen.TITLE || vm.menu != Menu.NONE) {
                    when {
                        vm.reading != null -> vm.closeReading()
                        vm.dialog != null -> vm.leaveDialog()
                        vm.chestOpen -> vm.closeChest()
                        vm.menu == Menu.HELP && vm.game == null -> vm.closeMenu()
                        vm.menu != Menu.NONE -> vm.closeMenu()
                        vm.screen == Screen.PLAY -> vm.openMenu(Menu.SETTINGS)
                        else -> {}
                    }
                }
                App(vm)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); intent.getStringExtra("scene")?.let { scene(it) } }
    private fun scene(n: String) {
        val B = com.spyderrex.sigilwild.engine.B; val I = com.spyderrex.sigilwild.game.I
        if (n == "start") { vm.newGame(); return }
        if (n == "play") { vm.nextIntro(1); return }
        val g = vm.game ?: return
        vm.closeMenu(); vm.closeChest()
        when (n) {
            "notips" -> vm.changeTips(false)
            "need0" -> g.post { it.stats["star_stage"] = 2; it.stats["star_x"] = it.player.x.toInt() + 180; it.stats["star_z"] = it.player.z.toInt() + 60; it.graceT = 900f; it.difficulty = 0; it.time = 0.2f; it.hunger = 100f; it.thirst = 100f
                val x = it.player.x.toInt() + 3; val z = it.player.z.toInt() + 3; val y = it.world.surfaceY(x, z) + 1; it.world.set(x, y, z, B.HEARTH); it.setHome(x, y, z); it.stockpile.add(B.PLANKS, 34); it.stockpile.add(I.IRON, 5)
                val cx = x + 2; val cy = it.world.surfaceY(cx, z) + 1; val k = com.spyderrex.sigilwild.game.Game.pack(cx, cy, z); it.world.set(cx, cy, z, B.CHEST); it.marks[k] = B.CHEST; it.chests[k] = com.spyderrex.sigilwild.game.Inventory(18).also { c -> c.add(I.CLOTH, 3); c.add(B.GLASS, 7); c.add(I.COAL, 12) }
                for (q in 0 until 4) it.npcs.add(com.spyderrex.sigilwild.game.Npcs.make(kotlin.random.Random(q)).also { n -> n.recruited = true; n.hutBuilt = true }) }
            "need1" -> { g.post { it.give(I.IRON, 3) } }
            "needs" -> vm.openNeeds()
            "pins" -> g.post { it.needs.pin("make|${I.STEEL_SWORD}", 1, "Steel Longsword"); it.needs.pin("plan|${com.spyderrex.sigilwild.game.Plan.HOUSE.ordinal}", 1, "House"); it.needs.show("wren") }
            "craft" -> { vm.openMenu(Menu.CRAFT); vm.craftTab = 2 }
            "build" -> vm.openMenu(Menu.BUILD)
            "box" -> g.post { it.openChest = it.chests.keys.first { k -> it.marks.containsKey(k) } }
            "take" -> g.post { it.needs.takeAlong(it.needs.list().first()) }
            "send" -> g.post { it.needs.send(it.needs.list().first()) }
            "logs" -> g.post { it.give(B.LOG, 12); it.give(B.COBBLE, 14); it.give(I.FIBER, 20); val x = it.player.x.toInt(); val z = it.player.z.toInt(); val y = it.world.surfaceY(x + 1, z + 1) + 1; it.world.set(x + 1, y, z + 1, B.BENCH); it.marks[com.spyderrex.sigilwild.game.Game.pack(x + 1, y, z + 1)] = B.BENCH; it.world.set(x, y, z + 1, B.LOOM); it.marks[com.spyderrex.sigilwild.game.Game.pack(x, y, z + 1)] = B.LOOM }
            "tools" -> { vm.openMenu(Menu.CRAFT); vm.craftTab = 3 }
            "make" -> g.post { val c = it.making.chain(com.spyderrex.sigilwild.game.Recipes.all.first { r -> r.out == I.STONE_PICK }, 1, it.stationsNear()); android.util.Log.i("SigilTest", "chain ${c?.before()}"); if (c != null) it.making.make(c) }
            "roof" -> g.post { val x = it.player.x.toInt(); val z = it.player.z.toInt(); val y = it.player.y.toInt(); for (dz in -2..2) for (dx in -3..1) it.world.set(x + dx, y + 4, z + dz, B.PLANKS); it.camPitch = -0.1f }
            "log" -> { vm.journalTab = 8; vm.openMenu(Menu.JOURNAL) }
            "rain" -> g.post { it.weather = com.spyderrex.sigilwild.game.Weather.RAIN; it.weatherAmt = 1f; it.camPitch = -0.25f }
            "storm" -> g.post { it.weather = com.spyderrex.sigilwild.game.Weather.STORM; it.weatherAmt = 1f; it.camPitch = -0.05f }
            "snow" -> g.post { it.day = 32; it.weather = com.spyderrex.sigilwild.game.Weather.SNOW; it.weatherAmt = 1f; it.camPitch = -0.2f }
            "clear" -> g.post { it.weather = com.spyderrex.sigilwild.game.Weather.CLEAR; it.weatherAmt = 0f }
            "bow" -> g.post { it.rain.begin(); it.camYaw = it.rain.bowYaw; it.camPitch = 0.12f }
            "walk" -> g.post { it.input.moveY = 0.8f }
            "fps" -> android.util.Log.i("SigilTest", "fps ${vm.settings.fps} scale ${vm.settings.scaleNow} errors ${vm.settings.errors} rain ${g.rain.count} weather ${g.weather} ${g.weatherAmt} hud=${g.hud?.need?.title} pin=${g.needs.trackKey}")
            "camp" -> g.post { val x = it.player.x.toInt(); val z = it.player.z.toInt(); val y = it.world.surfaceY(x, z) + 1
                for (dz in -12..12) for (dx in -14..14) { for (dy in 0..24) it.world.set(x + dx, y + dy, z + dz, B.AIR); for (k in 1..3) it.world.set(x + dx, y - k, z + dz, if (k == 1) B.GRASS else B.DIRT) }
                for ((i, id) in listOf(B.BENCH, B.FURNACE, B.SMELTER, B.TANNING_RACK, B.DRYING_RACK, B.LOOM, B.CHEST).withIndex()) it.world.set(x - 6 + i * 2, y, z - 5, id)
                for ((i, id) in listOf(B.WELL, B.CAMPFIRE, B.BED, B.WAYSTONE, B.AETHER_FORGE).withIndex()) it.world.set(x - 9 + i * 2, y, z - 8, id)
                for (dx in 3..9) it.world.set(x + dx, y, z - 8, B.FENCE); it.world.set(x + 6, y, z - 8, B.GATE)
                val m = com.spyderrex.sigilwild.game.Mob(com.spyderrex.sigilwild.game.MobType.SURVIVOR, x + 2.5f, y.toFloat(), z - 2.5f); m.npc = com.spyderrex.sigilwild.game.Npc("Mira Ashby", com.spyderrex.sigilwild.game.Trade.COOK, 3, 0, 0, true); it.mobs.add(m)
                it.player.y = y.toFloat(); it.player.x = x + 0.5f; it.player.z = z + 0.5f; it.camYaw = -1.57f; it.camPitch = -0.2f; it.time = 0.3f; it.inv.add(B.PLANKS, 30); it.inv.add(I.IRON, 4) }
            "shore" -> g.post { val q = it; val x = q.player.x.toInt(); val z = q.player.z.toInt(); val y = 60; fun set(a: Int, b: Int, c: Int, d: Int) { q.world.set(a, b, c, d) }
                for (dz in -20..20) for (dx in -20..20) { for (yy in y - 4..y) set(x + dx, yy, z + dz, if (yy == y) B.GRASS else B.DIRT); for (yy in y + 1..95) set(x + dx, yy, z + dz, B.AIR) }
                for (dz in -20..20) for (dx in 4..9) { set(x + dx, y, z + dz, B.WATER); set(x + dx, y - 1, z + dz, B.WATER); set(x + dx, y - 2, z + dz, B.SAND) }
                q.player.x = x - 4.5f; q.player.y = y + 1.1f; q.player.z = z + 0.5f; q.mobs.clear(); q.time = 0.3f; q.camYaw = 0f; q.camPitch = -0.28f; q.hunger = 100f; q.thirst = 100f; q.graceT = 600f; q.difficulty = 0
                fun add(t: com.spyderrex.sigilwild.game.MobType, a: Float, b: Float) = com.spyderrex.sigilwild.game.Mob(t, x + a, y + 1f, z + b).also { m -> q.mobs.add(m) }
                add(com.spyderrex.sigilwild.game.MobType.CAT, 2.5f, 0.5f); val d = add(com.spyderrex.sigilwild.game.MobType.DUSKFOWL, 6f, -2f); for (k in 1..3) add(com.spyderrex.sigilwild.game.MobType.DUSKFOWL, 6f, -2f - k * 0.5f).also { m -> m.young = true; m.leader = d }; add(com.spyderrex.sigilwild.game.MobType.OTTER, 5.5f, 3f); add(com.spyderrex.sigilwild.game.MobType.RAM, 2f, -5f); add(com.spyderrex.sigilwild.game.MobType.HERON, 2.5f, 5f)
                q.inv.add(I.COOKED_FISH, 9); q.inv.add(I.WHEAT, 9); q.holdItem(I.COOKED_FISH) }
            "dry" -> g.post { it.player.x -= 3f; it.input.moveY = 0f }
            "feed" -> g.post { it.wild.near()?.go?.invoke() }
            "swim" -> g.post { it.camYaw = 0.9f; it.input.moveY = 0.8f; it.player.x += 6f }
            "stop" -> g.post { it.input.moveY = 0f }
            "pasture" -> g.post { val x = it.player.x.toInt(); val z = it.player.z.toInt(); val b = com.spyderrex.sigilwild.game.Building(com.spyderrex.sigilwild.game.Plan.PASTURE, x + 2, 61, z - 10, 1); b.remaining = 0; it.setHome(x - 3, 61, z + 4); it.world.set(x - 3, 61, z + 4, B.HEARTH); it.buildings.add(b); for (q in com.spyderrex.sigilwild.game.Plan.PASTURE.blocks(1)) it.world.set(b.x + q[0], b.y + q[1], b.z + q[2], q[3]); repeat(6) { _ -> it.day++; it.wild.dawn() }; it.camYaw = -0.9f; it.camPitch = -0.35f }
            "picture" -> g.post { val s = com.spyderrex.sigilwild.engine.Sanctum.of(it.seed, 0, 0)!!; it.player.x = s.cx0 + 1.2f; it.player.z = s.cz0 + 2.6f; it.player.y = 12f; it.started = false; it.camYaw = -1.1f; it.camPitch = -0.05f }
            "tap3" -> g.post { val p = it.picture; p.wall?.let { w -> val m = com.spyderrex.sigilwild.game.Picture.of(w).mask; (0 until 16).filter { i -> m and (1 shl i) != 0 }.take(4).forEach { i -> p.touch(w, i) } } }
            "wrong" -> g.post { val p = it.picture; p.wall?.let { w -> val m = com.spyderrex.sigilwild.game.Picture.of(w).mask; p.touch(w, (0 until 16).first { i -> m and (1 shl i) == 0 }) } }
            "quick" -> vm.quickOpen = true
            "hold" -> g.post { it.holdItem(B.PLANKS); it.camPitch = -0.35f }
            "talk" -> g.post { it.putAway(); val m = it.mobs.first { q -> q.type.person }; it.camYaw = kotlin.math.atan2(m.z - it.player.z, m.x - it.player.x) - 0.02f; it.camPitch = -0.12f }
            "ship" -> g.post { val x = it.player.x.toInt(); val z = it.player.z.toInt(); val y = it.player.y.toInt(); val b = com.spyderrex.sigilwild.game.Building(com.spyderrex.sigilwild.game.Plan.SKYDOCK, x - 7, y, z - 12, 0); it.buildings.add(b); for (q in b.plan.blocks(0)) it.world.set(b.x + q[0], b.y + q[1], b.z + q[2], q[3])
                for (q in com.spyderrex.sigilwild.game.Plan.DEEPGATE.blocks(0)) it.world.set(x + 5 + q[0], y + q[1], z - 6 + q[2], q[3]); it.sky.moor(b); it.camYaw = -1.57f; it.camPitch = 0.1f }
            "fly" -> g.post { it.sky.board(); it.sky.y += 12f; it.hasPin = true; it.pinX = it.player.x + 400f; it.pinZ = it.player.z - 100f; it.sky.auto = true; it.camYaw = -0.4f; it.camPitch = -0.3f }
            "deep" -> g.post { it.sky.flying = false; it.stats["deep_best"] = 11; it.deep.gateDialog() }
            "deepgo" -> g.post { it.dialog!!.options[1].second(it) }
            "deeplook" -> g.post { val f = it.deep.floor!!; it.camYaw = kotlin.math.atan2(f.startZ - it.player.z + 1f, 1f); it.camPitch = -0.15f }
            "deepend" -> g.post { val f = it.deep.floor!!; it.graceT = 60f; val e = f.downGate(); it.player.x = e[0] + 0.5f; it.player.z = e[2] + 4.3f; it.player.y = 20.1f; it.camYaw = -1.57f; it.camPitch = -0.2f }
            "closed" -> { vm.closeDialog(); vm.closeReading() }
            "wren" -> g.post { val v = it.voyage; it.stats["star_stage"] = 3; it.stats["star_built"] = 1; v.tier = 1; v.fuel = 12; v.at = it.worlds.id; v.x = it.player.x + 1f; v.z = it.player.z - 5f; v.y = it.player.y; v.yaw = 0.7f; it.camYaw = -1.57f; it.camPitch = -0.15f; it.time = 0.3f; it.hunger = 100f; it.thirst = 100f; it.graceT = 9999f }
            "board" -> g.post { it.voyage.shipDialog() }
            "lift" -> g.post { it.voyage.launch() }
            "starship" -> g.post { it.voyage.tier = 2; it.voyage.fit[0] = 3; it.voyage.fuel = 60; it.voyage.hull = 140f }
            "flyto1" -> g.post { it.space.flyTo(it.space.bodies.first { b -> b.name == "Palemoon" }) }
            "flyto2" -> g.post { it.space.flyTo(it.space.bodies.first { b -> b.name == "Oroth" }) }
            "land" -> g.post { val b = it.space.bodies.filter { q -> q.planet != null }.minByOrNull { q -> (q.x - it.space.x) * (q.x - it.space.x) + (q.z - it.space.z) * (q.z - it.space.z) }!!; it.space.land(b.planet!!) }
            "landon" -> g.post { it.space.land(it.space.sys.planets.last()) }
            "foes" -> g.post { val q = it.space; val f = q.fwd(); q.foes.add(com.spyderrex.sigilwild.game.Foe(q.x + f[0] * 40, q.y + 4, q.z + f[2] * 40, false)); q.foes.add(com.spyderrex.sigilwild.game.Foe(q.x + f[0] * 50 + 14, q.y, q.z + f[2] * 50, true)); it.input.attack = true }
            "calm" -> g.post { it.space.foes.clear(); it.input.attack = false }
            "hole" -> g.post { val q = it.space; q.foes.clear(); val t = (-6..6).flatMap { a -> (-6..6).map { b -> a to b } }.mapNotNull { (a, b) -> com.spyderrex.sigilwild.engine.Cosmos.system(it.homeSeed, 0, a, b) }.filter { s -> s.star == com.spyderrex.sigilwild.engine.StarKind.HOLE }.minByOrNull { s -> q.distance(s) }!!; it.voyage.fuel = 60; q.jump(t) }
            "tohole" -> g.post { it.space.flyTo(it.space.bodies.first { b -> b.kind == com.spyderrex.sigilwild.game.Orb.HOLE }) }
            "knot" -> g.post { it.space.act()!!.second(); it.dialog!!.options[0].second(it) }
            "village" -> g.post { val q = it.worlds.planet!!.sites.firstOrNull { q -> q.type == com.spyderrex.sigilwild.engine.Planet.VILLAGE } ?: it.worlds.planet!!.sites[1]; it.player.x = q.x + 0.5f; it.player.z = q.z + 12.5f; it.player.y = 93f; it.started = false; it.camYaw = -1.57f; it.camPitch = -0.12f }
            "talkto" -> g.post { it.mobs.firstOrNull { m -> m.npc?.race != null }?.let { m -> it.worlds.nativeDialog(m, m.npc!!) } }
            "stars" -> vm.openMenu(Menu.STARS)
            "journal" -> vm.openMenu(Menu.JOURNAL)
            "settle" -> g.post { val x = it.player.x.toInt() + 3; val z = it.player.z.toInt() + 3; val y = it.world.surfaceY(x, z) + 1; it.world.set(x, y, z, B.HEARTH); it.setHome(x, y, z); for (k in 0 until 6) it.npcs.add((if (k % 2 == 0) it.worlds.native(com.spyderrex.sigilwild.engine.Race.entries[k], it.rnd) else com.spyderrex.sigilwild.game.Npcs.make(it.rnd)).also { n -> n.recruited = true; n.hutBuilt = true }); it.stats["folk_work"] = 4000 }
            "days" -> g.post { it.day += 8; it.folk.whileAway(8, it.worlds.here) }
            "deepdown" -> g.post { it.graceT = 60f; it.deep.open = true; val e = it.deep.floor!!.downGate(); it.deep.interact(e[0], e[1], e[2], B.DEEP_GATE) }
            "gift" -> g.post { it.dialog?.options?.get(0)?.second?.invoke(it) }
            "high" -> vm.setZoom(0.4f)
            "pack" -> vm.openMenu(Menu.PACK); "craft" -> vm.openMenu(Menu.CRAFT); "build" -> vm.openMenu(Menu.BUILD); "settings" -> vm.openMenu(Menu.SETTINGS)
            "log" -> g.post { android.util.Log.i("SigilTest", "at ${it.player.x},${it.player.y},${it.player.z} fps ${vm.settings.fps} act ${it.worldAct()?.label} item ${it.itemAct()?.label} dialog ${it.dialog?.title} planks ${it.inv.count(B.PLANKS)} torches ${it.inv.count(B.TORCH)} deep ${it.deep.depth} paused ${it.paused} started ${it.started} world ${it.worlds.id} kind ${it.worlds.planet?.kind} space ${it.space.active} ${it.space.hud().target} ${it.space.hud().act} errors ${vm.settings.errors}") }
        }
    }

    override fun onPause() {
        super.onPause()
        if (vm.screen == Screen.PLAY) vm.saveNow()
        vm.audio.pause()
    }

    override fun onResume() {
        super.onResume()
        vm.audio.resume()
    }
}
