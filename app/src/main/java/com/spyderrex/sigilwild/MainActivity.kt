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
                BackHandler(enabled = vm.screen != Screen.TITLE || vm.menu != Menu.NONE || vm.titlePage > 0) {
                    when {
                        vm.reading != null -> vm.closeReading()
                        vm.dialog != null -> vm.leaveDialog()
                        vm.board != null -> vm.post { it.wits.close() }
                        vm.chestOpen -> vm.closeChest()
                        vm.menu == Menu.HELP && vm.game == null -> vm.closeMenu()
                        vm.menu != Menu.NONE -> vm.closeMenu()
                        vm.wheel -> vm.closeWheel()
                        vm.unfolded != null -> vm.unfolded = null
                        vm.screen == Screen.PLAY -> vm.openMenu(Menu.SETTINGS)
                        vm.screen == Screen.CREATE && !vm.createForExisting -> vm.screen = Screen.TITLE
                        vm.screen == Screen.TITLE -> vm.titlePage = 0
                        else -> {}
                    }
                }
                App(vm)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); intent.getStringExtra("scene")?.let { scene(it) } }
    private fun scene(n: String) {
        if (n == "nowp") { android.util.Log.i("SigilTest", "NOW ${vm.audio.playing} listening ${vm.audio.listening} mood ${vm.game?.score?.mood} left out ${vm.skipTunes}"); return }
        if (n == "music") { vm.openMenu(Menu.MUSIC); return }; if (n == "shut") { vm.closeMenu(); return }; if (n == "listen") { vm.audio.listen("bazaar"); return }; if (n == "leaveout") { vm.toggleTune("legend"); return }
        val B = com.spyderrex.sigilwild.engine.B; val I = com.spyderrex.sigilwild.game.I
        if (n == "start") { vm.newGame(); return }
        if (n == "play") { vm.nextIntro(1); return }
        if (n == "metro") { assets.open("metro.sav").use { i -> java.io.File(filesDir, "world3.sav").outputStream().use { i.copyTo(it) } }; assets.open("metro.map").use { i -> java.io.File(filesDir, "world3.sav.map").outputStream().use { i.copyTo(it) } }; com.spyderrex.sigilwild.ui.watch38(vm); vm.playSlot(3); return }
        if (com.spyderrex.sigilwild.ui.demo31t(vm, n)) return
        val g = vm.game ?: return
        if (com.spyderrex.sigilwild.ui.demo31(vm, g, n)) return
        if (com.spyderrex.sigilwild.ui.demo32(vm, g, n)) return
        if (com.spyderrex.sigilwild.ui.demo33(vm, g, n)) return
        if (com.spyderrex.sigilwild.ui.demo35(vm, g, n)) return
        if (com.spyderrex.sigilwild.ui.demo36(vm, g, n)) return
        if (com.spyderrex.sigilwild.ui.demo37(vm, g, n)) return
        if (com.spyderrex.sigilwild.ui.demo34(vm, g, n)) return
        if (n == "warn") { android.util.Log.i("SigilTest", "spell ${g.spell} chosen ${g.burst.chosen} menu ${vm.menu}"); return }
        if (com.spyderrex.sigilwild.ui.demo29(vm, g, n)) return; if (com.spyderrex.sigilwild.ui.demo30(vm, g, n)) return
        if (com.spyderrex.sigilwild.ui.demo28(vm, g, n)) return
        vm.closeMenu(); vm.closeChest()
        when (n) {
            "notips" -> vm.changeTips(false)
            "need0" -> g.post { it.stats["star_stage"] = 2; it.stats["star_x"] = it.player.x.toInt() + 180; it.stats["star_z"] = it.player.z.toInt() + 60; it.graceT = 900f; it.difficulty = 0; it.time = 0.2f; it.hunger = 100f; it.thirst = 100f
                val x = it.player.x.toInt() + 3; val z = it.player.z.toInt() + 3; val y = it.world.surfaceY(x, z) + 1; it.world.set(x, y, z, B.HEARTH); it.setHome(x, y, z); it.stockpile.add(B.PLANKS, 34); it.stockpile.add(I.IRON, 5)
                val cx = x + 2; val cy = it.world.surfaceY(cx, z) + 1; val k = com.spyderrex.sigilwild.game.Game.pack(cx, cy, z); it.world.set(cx, cy, z, B.CHEST); it.marks[k] = B.CHEST; it.chests[k] = com.spyderrex.sigilwild.game.Inventory(18).also { c -> c.add(I.CLOTH, 3); c.add(B.GLASS, 7); c.add(I.COAL, 12) }
                for (q in 0 until 4) it.npcs.add(com.spyderrex.sigilwild.game.Npcs.make(kotlin.random.Random(q)).also { n -> n.recruited = true; n.hutBuilt = true }) }
            "city" -> g.post { it.graceT = 9999f; it.difficulty = 0; it.time = 0.25f; it.hunger = 100f; it.thirst = 100f; it.folk.on = false
                val x = it.player.x.toInt() + 3; val z = it.player.z.toInt() + 3; val y = it.world.surfaceY(x, z) + 1; it.world.set(x, y, z, B.HEARTH); it.marks[com.spyderrex.sigilwild.game.Game.pack(x, y, z)] = B.HEARTH; it.towns.hearthPlaced(x, y, z); it.campLevel = 10; it.folk.on = false
                for (q in 0 until 19) it.npcs.add(com.spyderrex.sigilwild.game.Npcs.make(kotlin.random.Random(q)).also { n -> n.recruited = true; n.hutBuilt = true })
                for (nm in "CABIN CABIN CABIN HOUSE HOUSE HOUSE FARM WELL WORKSHOP STOREHOUSE TAVERN WATCHTOWER WATCHTOWER WATCHTOWER TOWNHALL SHRINE MARKET FORGEHALL ACADEMY CLOCKTOWER SKYLAMP SKYLAMP SKYLAMP SKYLAMP SKYLAMP SKYLAMP SKYLAMP SKYLAMP".split(' ')) { val pl = com.spyderrex.sigilwild.game.Plan.valueOf(nm); it.folk.site(pl)?.let { s -> it.folk.raise(pl, s) } }
                it.stockpile.add(B.PLANKS, 120); it.stockpile.add(I.IRON, 40); it.stockpile.add(I.RAW_MEAT, 22); it.stockpile.add(I.SILVER, 300); it.stockpile.add(B.STONE_BRICK, 60)
                fun chest(dx: Int, dz: Int, f: com.spyderrex.sigilwild.game.Inventory.() -> Unit) { val cx = x + dx; val cz = z + dz; val cy = it.world.surfaceY(cx, cz) + 1; it.world.set(cx, cy, cz, B.CHEST); val k = com.spyderrex.sigilwild.game.Game.pack(cx, cy, cz); it.marks[k] = B.CHEST; it.chests[k] = com.spyderrex.sigilwild.game.Inventory(18).also { c -> c.f() } }
                chest(-3, 1) { add(I.RAW_MEAT, 14); add(I.BREAD, 6); add(I.COOKED_FISH, 5) }; chest(-4, -3) { add(I.COAL, 30); add(I.GLIMMER, 12); add(I.AETHER, 6) }; chest(2, -4) { add(I.IRON_SWORD, 1, 2); add(I.LEATHER_VEST, 1) }
                it.inv.add(I.RAW_MEAT, 9); it.inv.add(B.COBBLE, 40); it.inv.add(I.HIDE, 7); it.inv.add(I.FEATHER, 11); it.inv.add(I.STEEL, 3); it.inv.add(B.HEARTH, 1); it.stats["star_stage"] = 3; it.stats["star_built"] = 1; it.stats["town_level"] = 4 }
            "ontheroof" -> g.post { val v = it.voyage; v.tier = 1; v.fuel = 9; v.at = 0L; it.stats["launches"] = 2; val b = it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.HOUSE }; v.x = b.x.toFloat(); v.z = b.cz; v.y = b.y + 5f }
            "atpad" -> g.post { val b = it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.PAD }; it.player.x = b.cx; it.player.z = b.cz + 13f; it.player.y = it.world.surfaceY(it.player.x.toInt(), it.player.z.toInt()) + 1.2f; it.camYaw = -1.57f; it.camPitch = -0.3f }
            "camp" -> { vm.journalTab = 2; vm.openMenu(Menu.JOURNAL) }
            "lines" -> g.post { for (t in listOf<com.spyderrex.sigilwild.game.Town?>(null) + it.towns.others) { val f = { for (nm in "WAYGATE SKYPORT MAGLEV UNDERTRAIN ARMORY".split(' ')) { val pl = com.spyderrex.sigilwild.game.Plan.valueOf(nm); if (it.buildings.none { b -> b.plan == pl }) it.folk.site(pl)?.let { s -> it.folk.raise(pl, s) } } }; if (t == null) f() else it.towns.visit(t) { f() } }; it.rail.stale(); val r = kotlin.random.Random(3); repeat(30) { q -> val (i, m) = com.spyderrex.sigilwild.game.Gear.loot(r, 3, 1, 1); if (q < 18) it.army.racks.add(i, 1, m) else it.inv.add(i, 1, m) } }
            "tohome" -> g.post { it.dialog = null; it.reading = null; it.goHome() }
            "gate" -> g.post { val b = it.travel.gateOf(null)!!; val f = it.travel.front(b, 7f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(b.cz - f[2], b.cx - f[0]); it.camPitch = -0.12f; it.time = 0.25f; it.dialog = null; it.reading = null }
            "gate2" -> g.post { it.travel.gateDialog() }
            "warp" -> g.post { val b = it.travel.gateOf(null)!!; it.player.x = b.cx; it.player.z = b.cz + 3f; it.dialog = null; it.travel.warp(it.towns.others[0]) }
            "newtown" -> g.post { for (nm in "SHOP SHOP SHOP SCHOOL PARK HOMESTEAD SKYTOWER SHRINE".split(' ')) { val pl = com.spyderrex.sigilwild.game.Plan.valueOf(nm); it.folk.site(pl)?.let { s -> it.folk.raise(pl, s) } }; repeat(4) { q -> it.biz.open() }; it.stockpile.add(I.SILVER, 900); it.tipNow = null; it.love.taste = 1
                val n = it.npcs.first { q -> it.love.may(q) }; val b = com.spyderrex.sigilwild.game.Bond(n.name, n.look); b.hearts = 88; b.stage = 2; b.known = 7; b.since = 1; com.spyderrex.sigilwild.game.Love::class.java.getDeclaredField("bonds").let { f -> f.isAccessible = true; @Suppress("UNCHECKED_CAST") (f.get(it.love) as MutableList<com.spyderrex.sigilwild.game.Bond>).add(b) }
                val o = it.npcs.filter { q -> it.love.may(q) }[1]; val b2 = com.spyderrex.sigilwild.game.Bond(o.name, o.look); b2.hearts = 24; b2.stage = 1; b2.known = 1; b2.since = 1; com.spyderrex.sigilwild.game.Love::class.java.getDeclaredField("bonds").let { f -> f.isAccessible = true; @Suppress("UNCHECKED_CAST") (f.get(it.love) as MutableList<com.spyderrex.sigilwild.game.Bond>).add(b2) }
                it.inv.add(I.PROMISE_RING, 1); it.inv.add(I.BOUQUET, 2); it.inv.add(I.HONEYCAKE, 3); it.inv.add(I.VERSES, 1); it.inv.add(I.TOY, 1)
                val k = com.spyderrex.sigilwild.game.Npc("Tansy", com.spyderrex.sigilwild.game.Trade.FORAGER, 4242, 0, 0, true); it.love.kids.add(com.spyderrex.sigilwild.game.Kid(k, true, it.day - 6, false)) }
            "family" -> { vm.journalTab = 10; vm.openMenu(Menu.JOURNAL) }
            "business" -> { vm.journalTab = 11; vm.openMenu(Menu.JOURNAL) }
            "ask" -> g.post { it.dialog = it.love.ask(false) }
            "her" -> g.post { val b = it.love.dear!!; val n = it.love.npc(b)!!; it.dialog = null; it.reading = null; val m = it.mobs.first { q -> q.npc === n }; it.player.x = m.x + 2f; it.player.z = m.z; it.player.y = m.y + 0.2f; it.camYaw = 3.14f; it.camPitch = -0.1f; it.talkTo(m) }
            "marry" -> g.post { it.dialog!!.options.first { o -> o.first.contains("marry") }.second(it) }
            "wed" -> g.post { val b = it.love.dear!!; val n = it.love.npc(b)!!; it.dialog = null; it.talkTo(it.mobs.first { q -> q.npc === n }); it.dialog!!.options.first { o -> o.first.contains("wedding") }.second(it) }
            "tower" -> g.post { it.dialog = null; it.reading = null; val b = it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.SKYTOWER }; val f = it.travel.front(b, 16f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(b.cz - f[2], b.cx - f[0]); it.camPitch = 0.35f }
            "school" -> g.post { it.dialog = null; it.reading = null; val b = it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.SCHOOL }; val f = it.travel.front(b, 9f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(b.cz - f[2], b.cx - f[0]); it.camPitch = 0.1f }
            "child" -> g.post { it.dialog = null; it.reading = null; it.mobs.firstOrNull { q -> it.love.kid(q.npc) != null }?.let { m -> it.player.x = m.x + 3f; it.player.z = m.z; it.player.y = m.y + 0.2f; it.camYaw = 3.14f; it.camPitch = -0.1f } }
            "metro" -> g.post { it.tipNow = null; it.love.taste = 4; for (nm in "HOSPITAL RIDDLEHALL PLAZA REACTOR GLASSHOUSE ARCOLOGY MONUMENT".split(' ')) { val pl = com.spyderrex.sigilwild.game.Plan.valueOf(nm); it.folk.site(pl)?.let { s -> it.folk.raise(pl, s) } }; repeat(40) { _ -> val n = com.spyderrex.sigilwild.game.Npcs.make(it.rnd); n.recruited = true; n.hutBuilt = true; it.npcs.add(n) }; repeat(12) { _ -> it.day++; it.kin.live(it.npcs.toList(), 1, it.townName(), true); it.roads.grow() }; it.stockpile.add(I.SILVER, 900); Unit }
            "hall" -> g.post { it.wits.hall() }
            "pick0" -> g.post { it.dialog?.options?.getOrNull(0)?.second?.invoke(it) }
            "pick1" -> g.post { it.dialog?.options?.getOrNull(1)?.second?.invoke(it) }
            "pz0" -> g.post { it.dialog = null; it.wits.open(0, 3, 0L) }
            "pz2" -> g.post { it.wits.open(2, 2, 0L); it.wits.press(0); it.wits.press(1); it.wits.press(2); it.wits.press(3); it.wits.press(6); it.wits.press(1); it.wits.press(4) }
            "pz3" -> g.post { it.wits.open(3, 4, 0L); repeat(9) { _ -> it.wits.hint() } }
            "pz4" -> g.post { it.wits.open(4, 3, 0L); it.wits.hint() }
            "pz5" -> g.post { it.wits.open(5, 3, 0L) }
            "pz7" -> g.post { it.wits.open(7, 4, 0L); it.wits.hint(); it.wits.hint() }
            "pz9" -> g.post { it.wits.open(9, 3, 0L); it.wits.hint(); it.wits.hint(); it.wits.tap(3) }
            "pzwin" -> g.post { it.wits.open(1, 1, 0L); repeat(60) { _ -> it.wits.board?.hint() }; it.wits.tap(0); it.wits.hint() }
            "pzx" -> g.post { it.wits.close() }
            "pit" -> g.post { it.dialog = null; it.reading = null; val x = it.homeX + 60; val z = it.homeZ; it.player.x = x + 0.5f; it.player.z = z + 0.5f; val y = it.world.surfaceY(x, z); for (yy in y - 12..y + 4) for (dz in -1..2) for (dx in -1..2) it.world.set(x + dx, yy, z + dz, 0); it.player.y = y - 12f + 0.1f; it.player.vy = 0f; it.camPitch = 0.5f }
            "climbout" -> g.post { it.climb.start() }
            "street" -> g.post { it.dialog = null; it.reading = null; val r = it.roads.all.firstOrNull { q -> q.laid > 12 }; if (r != null) { val i = r.laid / 2; it.player.x = r.x(i) + 0.5f; it.player.z = r.z(i) + 0.5f; it.player.y = it.world.surfaceY(r.x(i), r.z(i)) + 1.2f; it.camPitch = -0.12f; val j = minOf(r.laid - 1, i + 6); it.camYaw = kotlin.math.atan2((r.z(j) - r.z(i)).toFloat(), (r.x(j) - r.x(i)).toFloat()) } }
            "stone" -> g.post { val x = kotlin.math.floor(it.player.x).toInt() + 3; val z = kotlin.math.floor(it.player.z).toInt() + 1; it.world.set(x, it.world.surfaceY(x, z) + 1, z, com.spyderrex.sigilwild.engine.B.THINKER); it.camYaw = 0.3f; it.camPitch = -0.2f }
            "realmset" -> g.post { it.tipNow = null; it.difficulty = 1; it.stats["town_level"] = 5; var k = 0; while (k++ < 900 && (it.realms.all.any { q -> !q.placed } || it.realms.beasts.any { q -> !q.placed })) it.realms.step(0.7f); val m = intArrayOf(62, 24, -58, -20); for ((j, q) in it.realms.all.withIndex()) { q.met = j < 3; q.mood = m[j] }; it.realms.all[0].trade = true; it.realms.all[0].ally = true; it.realms.war(it.realms.all[2], false); for (b in it.realms.beasts) b.known = true; for (n in it.npcs.take(8)) it.army.enlist(n); android.util.Log.i("SigilTest", "realms ${it.realms.all.map { q -> "${q.x},${q.z}" }} beasts ${it.realms.beasts.map { q -> "${q.x},${q.z}" }}"); Unit }
            "realms" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 12; vm.openMenu(Menu.JOURNAL) }
            "audience" -> g.post { it.dialog = null; it.realms.audience(it.realms.all[1], null) }
            "capital" -> g.post { it.tipNow = null; it.dialog = null; it.time = 0.35f; val q = it.realms.all[1]; it.player.x = q.x + 1.5f; it.player.z = q.z + 3.5f; it.player.y = 70f; it.camYaw = -1.9f; it.camPitch = -0.25f; it.camZoom = 0.45f; it.graceT = 8f }
            "gates" -> g.post { it.tipNow = null; it.dialog = null; it.time = 0.35f; val q = it.realms.all[2]; it.realms.call(); it.player.x = q.x + 30f; it.player.z = q.z + 0.5f; it.player.y = 70f; it.camYaw = 3.14f; it.camPitch = -0.1f; it.level = 14; it.hp = 160f; it.graceT = 30f }
            "attack" -> g.post { it.graceT = 60f; it.dialog?.options?.firstOrNull { o -> o.first.startsWith("Sound") }?.second?.invoke(it); Unit }
            "beast0", "beast1", "beast2", "beast3" -> { val bi = n.last() - '0'; g.post { it.tipNow = null; it.dialog = null; it.reading = null; it.time = 0.35f; it.realms.call(); val b = it.realms.beasts[bi]; b.back = 0; it.player.x = b.x + 24f; it.player.z = b.z + 0.5f; it.player.y = 70f; it.camYaw = 3.14f; it.camPitch = 0.02f; it.camZoom = 0.25f; it.level = 14; it.graceT = 60f } }
            "face" -> g.post { val m = it.mobs.filter { q -> q.side == 2 && !q.dead }.maxByOrNull { q -> q.type.hp }; if (m != null) { it.camYaw = kotlin.math.atan2(m.z - it.player.z, m.x - it.player.x); it.camPitch = 0.02f }; android.util.Log.i("SigilTest", "field ${it.realms.field?.title} line ${it.realms.line} boss ${m?.title} ${m?.hp} mobs ${it.mobs.size}"); Unit }
            "leave" -> g.post { it.realms.field = null; it.mobs.clear(); it.dialog = null; it.reading = null; it.player.x = it.homeX + 3f; it.player.z = it.homeZ + 3f; it.player.y = 75f }
            "turn" -> g.post { it.camYaw += 1.57f }
            "lineup" -> g.post { val T = com.spyderrex.sigilwild.game.MobType.entries; it.mobs.clear(); for ((k, n) in listOf("RUST_KNIGHT", "GRAVEMAW", "HEXER", "SHADE", "SOLDIER", "TROOPER").withIndex()) { val a = it.camYaw + (k - 2.5f) * 0.22f; val x = it.player.x + kotlin.math.cos(a) * 8f; val z = it.player.z + kotlin.math.sin(a) * 8f; it.mobs.add(com.spyderrex.sigilwild.game.Mob(T.first { q -> q.name == n }, x, it.world.surfaceY(x.toInt(), z.toInt()) + 1.2f, z, 2).also { m -> m.yaw = a + 3f; m.coat = 0x4A6E9AL; m.stun = 9f }) }; it.graceT = 20f }
            "starset" -> g.post { it.tipNow = null; it.dialog = null; it.reading = null; it.difficulty = 1; it.level = 16; it.stats["town_level"] = 5; it.stats["star_stage"] = 3; it.stats["launches"] = 2; val v = it.voyage; v.tier = 2; v.at = 0L; v.x = it.homeX + 30f; v.z = it.homeZ + 30f; v.y = 40f; v.fuel = 20; v.hull = 150f; it.stats["sw_stage"] = 1; for ((k, w) in listOf(3, 2, 1, 1, 0).withIndex()) it.stats["sw_${k + 1}"] = w; for (nm in "STARGATE HANGAR TURRET TURRET SHIELDSPIRE".split(' ')) { val pl = com.spyderrex.sigilwild.game.Plan.valueOf(nm); it.folk.site(pl)?.let { s -> it.folk.raise(pl, s) } }; it.stats["sgate"] = 1; it.stats["hangars"] = 2; it.stars.landing = com.spyderrex.sigilwild.game.Landing(it.townName(), 0L, it.day, 16); android.util.Log.i("SigilTest", "stars ${it.stars.stage} ${it.stars.doors()} buildings ${it.buildings.filter { b -> b.plan.ordinal >= com.spyderrex.sigilwild.game.Plan.TURRET.ordinal }.map { b -> "${b.plan} ${b.x},${b.z}" }}"); Unit }
            "stars" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 13; vm.openMenu(Menu.JOURNAL) }
            "atgate", "athangar", "atgun", "atspire" -> { val pl = when (n) { "atgate" -> "STARGATE"; "athangar" -> "HANGAR"; "atgun" -> "TURRET"; else -> "SHIELDSPIRE" }; g.post { it.stars.landing = null; it.tipNow = null; it.dialog = null; it.time = 0.35f; val b = it.buildings.first { q -> q.plan.name == pl }; val f = it.travel.front(b, if (pl == "TURRET") 5f else 7f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(b.cz - f[2], b.cx - f[0]); it.camPitch = 0.12f } }
            "gatedlg" -> g.post { it.travel.gateDialog() }
            "crossmoon" -> g.post { it.dialog = null; it.stars.cross(it.stars.fronts[0].id) }
            "crosshome" -> g.post { it.dialog = null; it.stars.cross(0L) }
            "fleet3", "fleet4" -> { val k = n.last() - '0'; g.post { it.dialog = null; it.tipNow = null; it.input.attack = false; it.stars.landing = null; it.space.enter(0L); it.space.refresh(); it.space.step(0.02f); val b = it.space.bodies.first { q -> q.fleet?.key == "b$k" }; it.space.x = b.x - 210f; it.space.y = b.y + 8f; it.space.z = b.z - 40f; it.space.yaw = kotlin.math.atan2(b.z - it.space.z, b.x - it.space.x); it.space.camYaw = it.space.yaw; it.voyage.hull = 150f } }
            "shootsp" -> g.post { it.input.attack = true; it.input.taps.add("torp"); it.voyage.hull = 150f; android.util.Log.i("SigilTest", "fray ${it.space.fight.line()} big ${it.space.fight.big()} wing ${it.space.wing.size} hull ${it.voyage.hull}"); Unit }
            "closeup" -> g.post { val e = it.space.fight.fray?.boss; if (e != null) { val s = it.space; s.x = e.x - 85f; s.z = e.z - 55f; s.y = e.y + 12f; s.yaw = kotlin.math.atan2(e.z - s.z, e.x - s.x); s.camYaw = s.yaw; s.speed = 0f; it.input.sink = true }; it.voyage.hull = 150f }
            "tospire" -> g.post { it.input.attack = false; it.input.sink = false; it.dialog = null; it.reading = null; it.tipNow = null; val f = it.stars.fronts[1]; val pl = com.spyderrex.sigilwild.engine.Cosmos.planet(it.homeSeed, f.id)!!; it.space.land(pl); it.graceT = 60f }
            "atspire2" -> g.post { it.dialog = null; it.reading = null; it.tipNow = null; val f = it.stars.fronts[1]; val x = it.stars.sx(f); val z = it.stars.sz(f); val l = kotlin.math.sqrt((x * x + z * z).toFloat()); it.player.x = x - x / l * 32f; it.player.z = z - z / l * 32f; it.player.y = it.world.gen.height(0, 0) + 1.2f; it.camYaw = kotlin.math.atan2(z.toFloat(), x.toFloat()); it.camPitch = 0.15f; it.realms.call(); it.graceT = 60f; it.equip[com.spyderrex.sigilwild.game.Slot.WEAPON] = I.STORM_RIFLE; it.equip[com.spyderrex.sigilwild.game.Slot.BODY] = I.AEGIS_SUIT; it.equip[com.spyderrex.sigilwild.game.Slot.HEAD] = I.AEGIS_HELM; it.refreshGear(); android.util.Log.i("SigilTest", "spire $x,$z r ${it.stat("sw_r2")} world ${it.worlds.id}"); Unit }
            "in" -> g.post { val f = it.stars.fronts[1]; val x = it.stars.sx(f); val z = it.stars.sz(f); val l = kotlin.math.sqrt((x * x + z * z).toFloat()); it.player.x = x - x / l * 20f; it.player.z = z - z / l * 20f; it.graceT = 60f }
            "gunon" -> g.post { it.input.attack = true; it.graceT = 60f }
            "gunoff" -> g.post { it.input.attack = false }
            "wset" -> g.post { it.tipNow = null; it.dialog = null; it.reading = null; it.difficulty = 1; it.level = 14; it.stats["town_level"] = 7; it.time = 0.2f; val w = it.works; var k = 0; while (w.settle() && k++ < 20000) {}; for (d in w.digs.take(12)) { d.known = true; if (d.id != 9 && d.id != 7) { w.claim(d); repeat(if (d.id < 4) 3 else 2) { w.up(d) } } }; w.digs[11].owner = 4; repeat(8) { w.dawn(1) }; w.digs[1].guard = 1; w.digs[3].share = 2; w.damNow(); while (w.news() != null) {}; it.dialog = null; it.reading = null; it.tipNow = null; android.util.Log.i("SigilTest", "digs ${w.digs.size} mine ${w.mine.size} dams ${w.dams.size} power ${w.made}/${w.used}"); Unit }
            "works" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 14; vm.openMenu(Menu.JOURNAL) }
            "unfold" -> { vm.unfolded = "camp" }
            "unfoldq" -> { vm.unfolded = "quest" }
            "folded" -> { vm.unfolded = null }
            "at_COAL", "at_RIVER", "at_OIL", "at_IRON", "at_AETHER", "at_TIMBER" -> g.post { it.dialog = null; it.reading = null; it.tipNow = null; it.graceT = 60f; val d = it.works.digs.first { q -> q.ore.name == n.drop(3) }; val r = if (n == "at_COAL") 17f else 15f; it.player.x = d.cx + r * 0.7f; it.player.z = d.cz + r * 0.7f; it.player.y = 80f; it.player.fallSpeed = 0f; it.camYaw = -2.356f; it.camPitch = -0.35f; it.hp = 100f }
            "at_DAM" -> g.post { it.dialog = null; it.graceT = 60f; val d = it.works.dams.first(); it.player.x = d.cx - kotlin.math.cos(d.axis + 0.6f) * 22f; it.player.z = d.cz - kotlin.math.sin(d.axis + 0.6f) * 22f; it.player.y = 80f; it.camYaw = d.axis + 0.6f; it.camPitch = -0.2f }
            "down" -> g.post { it.tipNow = null; it.dialog = null; it.works.raise(); it.works.flush(); val x = kotlin.math.floor(it.player.x).toInt(); val z = kotlin.math.floor(it.player.z).toInt(); it.player.y = it.world.surfaceY(x, z) + 9.1f; it.world.set(x, it.world.surfaceY(x, z) + 8, z, com.spyderrex.sigilwild.engine.B.GLASS); it.player.vy = 0f; it.player.fallSpeed = 0f; android.util.Log.i("SigilTest", "laid ${it.works.digs.count { d -> d.laid > 0 }} at $x,$z y ${it.player.y}"); Unit }
            "fman" -> g.post { val m = it.mobs.filter { q -> q.npc != null && it.works.at(q.npc!!.town) != null }; for (q in m) { it.talk(q); if (it.dialog != null) break } }
            "letter" -> g.post { it.dialog = null; for (q in it.realms.all) q.met = true; it.dialog = null; val r = java.util.Random(3); var k = 0; while (k++ < 400) { it.day++; it.works.dawn(1); val l = it.works.news(); if (l != null) { it.dialog = l; break } }; Unit }
            "spset" -> g.post { it.tipNow = null; it.dialog = null; it.reading = null; it.difficulty = 1; it.level = 20; it.stats["town_level"] = 6; it.time = 0.2f; val v = it.voyage; it.stats["star_stage"] = 3; it.stats["launches"] = 2; v.tier = 2; v.at = 0L; v.fuel = 30; v.hull = v.hullMax; v.x = it.player.x + 7f; v.z = it.player.z; v.y = it.player.y; val f = it.frontier
                for (id in listOf(com.spyderrex.sigilwild.engine.B.HULL, com.spyderrex.sigilwild.game.I.STEEL, com.spyderrex.sigilwild.engine.B.GLASS, com.spyderrex.sigilwild.engine.B.AETHER_LAMP, com.spyderrex.sigilwild.game.I.BRASS_INGOT, com.spyderrex.sigilwild.game.I.CLOTH, com.spyderrex.sigilwild.game.I.AETHER, com.spyderrex.sigilwild.engine.B.PLANKS, com.spyderrex.sigilwild.engine.B.DIRT, com.spyderrex.sigilwild.game.I.SEEDS, com.spyderrex.sigilwild.game.I.SILVER, com.spyderrex.sigilwild.game.I.STARGLASS, com.spyderrex.sigilwild.engine.B.SKYGLASS, com.spyderrex.sigilwild.game.I.HONEYCAKE, com.spyderrex.sigilwild.game.I.STAR_METAL)) it.works.put(id, 900)
                f.found(com.spyderrex.sigilwild.game.Berth.STATION, null); f.found(com.spyderrex.sigilwild.game.Berth.ROCKS, null); f.found(com.spyderrex.sigilwild.game.Berth.HOOK, f.here.planets[1]); val s = f.posts[0]; s.stage = 3; for (q in listOf(0, 1, 2, 3, 4, 7)) f.add(s, com.spyderrex.sigilwild.game.Fitting.entries[q]); for (k in com.spyderrex.sigilwild.game.Vessel.entries) { f.build(k); f.build(k) }; it.love.taste = 1; it.dialog = null; it.reading = null; android.util.Log.i("SigilTest", "posts ${f.posts.map { q -> q.name + q.stage }} fleet ${f.fleet.toList()} camps ${it.camps.all.size}"); Unit }
            "sppage" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 15; vm.openMenu(Menu.JOURNAL) }
            "family" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 10; vm.openMenu(Menu.JOURNAL) }
            "cities" -> { vm.closeDialog(); vm.closeReading(); vm.journalTab = 9; vm.openMenu(Menu.JOURNAL) }
            "smap" -> { vm.closeDialog(); vm.closeReading(); vm.openMenu(Menu.STARS) }
            "smoke" -> g.post { it.dialog = null; it.reading = null; it.graceT = 60f; it.camps.ask(); val c = it.camps.known().first(); it.player.x = c.cx + 9f; it.player.z = c.cz + 6f; it.player.y = 84f; it.player.fallSpeed = 0f; it.hp = 100f; it.camYaw = kotlin.math.atan2(-6f, -9f); it.camPitch = -0.12f; Unit }
            "fell" -> g.post { it.dialog = null; val px = it.player.x.toInt(); val pz = it.player.z.toInt(); var best: IntArray? = null; var bd = 1e9f; for (dz in -30..30) for (dx in -30..30) { val x = px + dx; val z = pz + dz; val h = it.world.gen.height(x, z); val id = it.world.get(x, h + 1, z); if (id > 0 && it.timber.timber(x, h + 1, z, id)) { val d = (dx * dx + dz * dz).toFloat(); if (d < bd) { bd = d; best = intArrayOf(x, h + 1, z) } } }; val q = best; if (q != null) { it.player.x = q[0] - 4.5f; it.player.z = q[2] + 0.5f; it.player.y = it.world.surfaceY(q[0] - 5, q[2]) + 1.2f; it.camYaw = 0.35f; it.camPitch = -0.05f; it.breakBlock(q[0], q[1] + 1, q[2], true) }; android.util.Log.i("SigilTest", "tree ${q?.toList()} falling ${it.timber.falling.size}"); Unit }
            "addto" -> g.post { it.dialog = null; it.frontier.dock(it.frontier.posts[0]); it.dialog?.options?.firstOrNull { o -> o.first.startsWith("Add something") }?.second?.invoke(it); Unit }
            "jobs" -> g.post { it.dialog = null; it.frontier.board { } }
            "crew" -> g.post { it.dialog = null; it.reading = null; it.mobs.firstOrNull { m -> m.npc?.town == com.spyderrex.sigilwild.game.Frontier.TOWN && m.npc?.race != null }?.let { m -> it.talk(m) } }
            "camptalk" -> g.post { val c = it.camps.all.firstOrNull { q -> q.state == 2 } ?: it.camps.known().firstOrNull(); val m = it.mobs.firstOrNull { q -> c != null && q.npc in c.people }; android.util.Log.i("SigilTest", "camp ${c?.title} ${c?.people?.size} bodies ${it.mobs.count { q -> c != null && q.npc in c.people }}"); if (m != null) it.talk(m) }
            "lift" -> g.post { it.dialog = null; it.reading = null; val v = it.voyage; v.at = it.worlds.id; v.x = it.player.x + 6f; v.z = it.player.z; v.y = it.player.y; v.fuel = v.tank; v.launch() }
            "near" -> g.post { it.dialog = null; it.reading = null; val s = it.space; s.foes.clear(); val b = s.bodies.first { q -> q.post?.kind == com.spyderrex.sigilwild.game.Berth.STATION }; s.x = b.x + b.r * 1.5f + 34f; s.y = b.y + 26f; s.z = b.z + b.r * 0.9f; s.yaw = kotlin.math.atan2(b.z - s.z, b.x - s.x); s.camYaw = s.yaw; s.pitch = -0.32f; s.camPitch = -0.32f; s.target = b; s.speed = 0f; Unit }
            "big" -> g.post { it.voyage.promote(4); Unit }
            "dock" -> g.post { it.dialog = null; it.frontier.dock(it.frontier.posts[0]) }
            "board" -> g.post { it.dialog = null; it.space.board(it.frontier.posts[0]) }
            "stroll" -> g.post { it.dialog = null; it.reading = null; it.player.x = 2.5f; it.player.z = -21.5f; it.player.y = 41.1f; it.camYaw = 1.65f; it.camPitch = -0.08f; android.util.Log.i("SigilTest", "deck ${it.frontier.aboard?.name} mobs ${it.mobs.size} y ${it.player.y}"); Unit }
            "somebody" -> g.post { it.dialog = null; it.reading = null; var k = 0; it.stats.remove("x"); it.day++; Unit }
            "shopfront" -> g.post { it.reading = null; it.dialog = null; val b = it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.SHOP }; val f = it.travel.front(b, 6f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(b.cz - f[2], b.cx - f[0]); it.camPitch = 0f }
            "counter" -> g.post { it.biz.counter(it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.SHOP }) }
            "square" -> g.post { it.dialog = null; val b = it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.PARK }; val f = it.travel.front(b, 5f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(b.cz - f[2], b.cx - f[0]); it.camPitch = -0.1f }
            "kid" -> g.post { val h = it.love.home()!!; val f = it.travel.front(h, 6f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(h.cz - f[2], h.cx - f[0]); it.camPitch = -0.1f; it.dialog = null }
            "kid2" -> g.post { it.mobs.firstOrNull { q -> it.love.kid(q.npc) != null }?.let { m -> it.talkTo(m) } }
            "map" -> vm.openMenu(Menu.MAP)
            "skipride" -> g.post { it.dialog = null; it.reading = null; it.rail.skip() }
            "wild" -> g.post { it.dialog = null; it.reading = null; it.player.x += 260f; it.player.z -= 200f; it.player.y = 90f; it.started = false }
            "wild2" -> g.post { it.player.y = it.world.surfaceY(it.player.x.toInt(), it.player.z.toInt()) + 1.3f; it.time = 0.25f }
            "skim" -> g.post { it.dialog = null; it.reading = null; it.skim.call() }
            "up" -> g.post { it.input.moveY = 0.9f; it.camPitch = -0.3f }
            "stop" -> g.post { it.input.moveY = 0f }
            "land" -> g.post { it.craft.land() }
            "armory" -> g.post { it.goHome(); it.dialog = null; it.army.dialog() }
            "train" -> g.post { it.dialog!!.options.first { o -> o.first.startsWith("Train") }.second(it) }
            "racks" -> g.post { it.dialog!!.options.first { o -> o.first.startsWith("Look") }.second(it) }
            "ride" -> g.post { it.dialog = null; it.reading = null; it.rail.go(it.towns.others[0], com.spyderrex.sigilwild.game.Plan.MAGLEV) }
            "tube" -> g.post { it.dialog = null; it.reading = null; it.rail.go(it.towns.others[0], com.spyderrex.sigilwild.game.Plan.UNDERTRAIN) }
            "station" -> g.post { val b = it.buildings.first { q -> q.plan == com.spyderrex.sigilwild.game.Plan.MAGLEV }; val f = it.travel.front(b, 14f); it.player.x = f[0]; it.player.z = f[2]; it.player.y = it.world.surfaceY(f[0].toInt(), f[2].toInt()) + 1.2f; it.camYaw = kotlin.math.atan2(b.cz - f[2], b.cx - f[0]); it.camPitch = 0.15f; it.dialog = null; it.reading = null }
            "tree" -> g.post { it.dialog = null; it.reading = null; val px = it.player.x.toInt(); val pz = it.player.z.toInt(); var best: IntArray? = null; for (r in 0..60) for (dz in -r..r) for (dx in -r..r) if (best == null && (kotlin.math.abs(dx) == r || kotlin.math.abs(dz) == r)) for (y in 34..70) { val i = it.world.get(px + dx, y, pz + dz); if (i > 0 && com.spyderrex.sigilwild.game.Timber.trunk[i] && it.world.get(px + dx, y - 1, pz + dz).let { b -> b > 0 && !com.spyderrex.sigilwild.game.Timber.trunk[b] } && !it.isEdit(px + dx, y, pz + dz)) best = intArrayOf(px + dx, y, pz + dz) }
                best?.let { b -> it.player.x = b[0] + 0.5f; it.player.z = b[2] + 7.5f; it.player.y = it.world.surfaceY(b[0], b[2] + 7) + 1.2f; it.camYaw = -1.57f; it.camPitch = 0f; it.breakBlock(b[0], b[1] + 1, b[2], true) } }
            "cities" -> { vm.journalTab = 9; vm.openMenu(Menu.JOURNAL) }
            "market" -> g.post { it.inv.add(I.SILVER, 40); it.worlds.trade(null, com.spyderrex.sigilwild.engine.Race.COGNI) }
            "backout" -> vm.leaveDialog()
            "stores" -> { vm.openMenu(Menu.PACK); vm.packTab = 1 }
            "meat" -> { vm.openMenu(Menu.PACK); vm.packTab = 1; vm.storeSearch = "meat" }
            "say" -> android.util.Log.i("SigilTest", "dialog ${g.dialog?.title} menu ${vm.menu} paused ${g.paused} town ${g.townName()} pop ${g.pop()} towns ${g.towns.count} pad ${g.voyage.onPad()} camp ${g.campLine()} fps ${vm.settings.fps} errors ${vm.settings.errors}")
            "found" -> g.post { val w = it.world.gen; val want = listOf(com.spyderrex.sigilwild.engine.Biome.DESERT, com.spyderrex.sigilwild.engine.Biome.FOREST, com.spyderrex.sigilwild.engine.Biome.TUNDRA, com.spyderrex.sigilwild.engine.Biome.BLOSSOM); val b = want[it.towns.others.size % 4]; var at: IntArray? = null
                loop@ for (r in 240..3000 step 24) for (k in 0 until 24) { val x = it.homeX + (kotlin.math.cos(k * 0.2618f) * r).toInt(); val z = it.homeZ + (kotlin.math.sin(k * 0.2618f) * r).toInt(); if (w.biome(x, z) != b) continue; val h = w.height(x, z); if (h > 33 && w.waterLevel(x, z) <= 0 && (-24..24 step 8).all { d -> kotlin.math.abs(w.height(x + d, z) - h) < 3 && kotlin.math.abs(w.height(x, z + d) - h) < 3 } && it.towns.tooNear(x, z) == null && (-1..1).all { a -> (-1..1).all { c -> it.towns.freeAt(it.towns.cellOf(x.toFloat()) + a, it.towns.cellOf(z.toFloat()) + c); true } } && it.towns.tooNear(x, z) == null) { at = intArrayOf(x, h + 1, z); break@loop } }
                at?.let { a -> it.player.x = a[0] + 9.5f; it.player.z = a[2] + 9.5f; it.player.y = 90f; it.started = false; it.pinX = a[0].toFloat(); it.pinZ = a[2].toFloat() } }
            "found2" -> g.post { val x = it.player.x.toInt() - 9; val z = it.player.z.toInt() - 9; val y = it.world.surfaceY(x, z) + 1; it.world.set(x, y, z, B.HEARTH); it.marks[com.spyderrex.sigilwild.game.Game.pack(x, y, z)] = B.HEARTH; it.towns.hearthPlaced(x, y, z) }
            "found3" -> vm.dialog?.options?.indexOfFirst { o -> o.first.contains("3 settlers") }?.let { k -> vm.chooseDialog(k) }
            "sigils" -> { g.post { for (k in 0 until 9) it.ranks[k] = 1 + k % 2; it.spell = 0 }; vm.openMenu(Menu.SPELLS) }
            "warn" -> android.util.Log.i("SigilTest", "spell ${g.spell} chosen ${g.burst.chosen}")
            "found4" -> g.post { it.reading = null; for (nm in "CABIN HOUSE WELL CARAVAN TAVERN CABIN LAMP LAMP".split(' ')) { val pl = com.spyderrex.sigilwild.game.Plan.valueOf(nm); it.folk.site(pl)?.let { s -> it.folk.raise(pl, s) } }; it.player.y = it.world.surfaceY(it.player.x.toInt(), it.player.z.toInt()) + 1.5f; it.camYaw = kotlin.math.atan2(it.homeZ - it.player.z, it.homeX - it.player.x); it.camPitch = -0.55f; it.time = 0.25f; it.dialog = null }
            "overview" -> { vm.setZoom(0.45f) }
            "eyes" -> vm.setZoom(0f)
            "free" -> g.post { it.towns.rumor(); it.towns.rumor(); val f = it.towns.heard().first(); it.player.x = f.town.cx + 150f; it.player.z = f.town.cz; it.player.y = 90f; it.started = false }
            "free2" -> g.post { val f = it.towns.heard().first { q -> q.state >= 2 }; it.player.x = f.town.cx + 14f; it.player.z = f.town.cz + 9f; it.player.y = 90f; it.started = false; it.camYaw = kotlin.math.atan2(-9f, -14f); it.camPitch = -0.2f; it.time = 0.25f }
            "free3" -> g.post { it.mobs.firstOrNull { m -> m.npc?.town != 0L && m.npc != null }?.let { m -> it.talk(m) } }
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
            "village" -> g.post { val q = it.worlds.planet!!.sites.firstOrNull { q -> q.type == com.spyderrex.sigilwild.engine.Planet.CITY } ?: it.worlds.planet!!.sites[1]; it.player.x = q.x + 0.5f; it.player.z = q.z + 12.5f; it.player.y = 93f; it.started = false; it.camYaw = -1.57f; it.camPitch = -0.12f }
            "talkto" -> g.post { it.mobs.firstOrNull { m -> m.npc?.race != null }?.let { m -> it.worlds.nativeDialog(m, m.npc!!) } }
            "stars" -> vm.openMenu(Menu.STARS)
            "music" -> vm.openMenu(Menu.MUSIC); "settings" -> vm.openMenu(Menu.SETTINGS); "help" -> vm.openMenu(Menu.HELP); "shut" -> vm.closeMenu()
            "listen" -> vm.audio.listen("bazaar"); "nexttune" -> vm.audio.skipNow(); "leaveout" -> vm.toggleTune("legend")
            "nowp" -> android.util.Log.i("SigilTest", "NOW ${vm.audio.playing} listening ${vm.audio.listening} mood ${vm.game?.score?.mood} beds ${vm.game?.score?.let { s -> s.beds.withIndex().filter { it.value > 0.02f }.joinToString(" ") { com.spyderrex.sigilwild.game.Bed.names[it.index] + " %.2f".format(it.value) } }} fps ${vm.settings.fps}")
            "mob3" -> g.post { for (q in 0..3) it.mobs += com.spyderrex.sigilwild.game.Mob(com.spyderrex.sigilwild.game.MobType.CRAWLER, it.player.x + 5 + q, it.player.y, it.player.z + 4).also { m -> m.aggro = true } }
            "audiotest" -> Thread { android.os.Looper.prepare(); val fs = com.spyderrex.sigilwild.R.raw::class.java.fields; var ok = 0; var bad = 0; var secs = 0; val t0 = System.currentTimeMillis()
                for (f in fs) if (f.name.startsWith("m_")) { try { val m = android.media.MediaPlayer.create(this, f.getInt(null)); if (m == null || m.duration < 20000) { bad++; android.util.Log.i("SigilTest", "AUDIO bad tune ${f.name} ${m?.duration}") } else { ok++; secs += m.duration / 1000 }; m?.release() } catch (e: Exception) { bad++; android.util.Log.i("SigilTest", "AUDIO bad tune ${f.name} $e") } }
                android.util.Log.i("SigilTest", "AUDIO tunes ok $ok bad $bad minutes ${secs / 60} in ${System.currentTimeMillis() - t0} ms"); val sp = android.media.SoundPool.Builder().setMaxStreams(4).build(); val nm = HashMap<Int, String>(); var good = 0; var err = 0
                sp.setOnLoadCompleteListener { _, id, st -> synchronized(nm) { if (st == 0) { val r = sp.play(id, 0.5f, 0.5f, 1, 0, 1f); if (r == 0) { err++; android.util.Log.i("SigilTest", "AUDIO won't play ${nm[id]}") } else { good++; sp.stop(r) } } else { err++; android.util.Log.i("SigilTest", "AUDIO bad sound ${nm[id]} $st") }; sp.unload(id) } }
                val h = android.os.Handler(android.os.Looper.myLooper()!!); var n = 0; for (f in fs) if (f.name[1] == '_' && f.name[0] != 'm') { n++; synchronized(nm) { nm[sp.load(this, f.getInt(null), 1)] = f.name } }
                h.postDelayed({ android.util.Log.i("SigilTest", "AUDIO sounds ok $good bad $err of $n"); sp.release(); android.os.Looper.myLooper()!!.quit() }, 20000); android.os.Looper.loop() }.start()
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
        vm.putDown()
        vm.audio.pause()
    }

    override fun onResume() {
        super.onResume()
        vm.audio.resume()
        vm.pickedUp()
    }
}
