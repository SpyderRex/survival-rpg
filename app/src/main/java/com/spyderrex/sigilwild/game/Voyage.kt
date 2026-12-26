package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.Sanctum
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Something on your ship that can be made better, and what each step costs. */
enum class Fit(val title: String, val desc: List<String>, val cost: List<List<Pair<Int, Int>>>) {
    DRIVE("Loomdrive", listOf("Jump farther between stars", "Farther still", "The whole sky is your neighborhood"), listOf(listOf(I.STAR_METAL to 6, I.AETHER to 4, I.WORLD_HEART to 1), listOf(I.STAR_METAL to 12, I.AETHER to 8, I.WORLD_HEART to 2), listOf(I.STAR_METAL to 20, I.AETHER to 14, I.WORLD_HEART to 4))),
    HULL("Hull", listOf("+50 hull", "+50 hull", "+50 hull, and it mends itself quickly"), listOf(listOf(B.HULL to 12, I.STEEL to 4), listOf(B.HULL to 24, I.STAR_METAL to 6), listOf(B.HULL to 36, I.STAR_METAL to 14))),
    GUNS("Lamplances", listOf("Hit harder", "A second pair", "They seek what they're fired at"), listOf(listOf(I.STEEL to 6, I.AETHER_LENS to 2), listOf(I.STAR_METAL to 6, I.AETHER_LENS to 4), listOf(I.STAR_METAL to 12, I.AETHER_LENS to 6, I.STARGLASS to 8))),
    SUIT("Suit", listOf("Twice the breath on airless worlds", "Three times the breath, and heat hardly hurts", "Breathe anywhere, always"), listOf(listOf(I.CLOTH to 6, B.GLASS to 4, I.GLIMMER to 4), listOf(I.LEATHER to 6, I.STARGLASS to 6, I.GLIMMER to 6), listOf(I.STAR_METAL to 6, I.STARGLASS to 10, I.WORLD_HEART to 1))),
    HOLD("Hold and tanks", listOf("9 more spaces, 10 more fuel", "9 more spaces, 10 more fuel", "9 more spaces, 20 more fuel"), listOf(listOf(B.PLANKS to 40, I.IRON to 8), listOf(B.HULL to 12, I.STEEL to 6), listOf(B.HULL to 24, I.STAR_METAL to 8))),
}

/** Your ship: how you come by it, what it can do, and where it's waiting. */
class Voyage(private val g: Game) {
    /** 0 none, 1 the Wren (the worlds of your own sun), 2 a starship (everywhere else). */
    @Volatile var tier = 0
    val fit = IntArray(Fit.entries.size)
    var fuel = 0; var hull = 100f
    var hold = Inventory(18)
    var at = 0L; var x = 0f; var y = 0f; var z = 0f; var yaw = 0f
    val suit get() = fit[Fit.SUIT.ordinal]
    private fun of(v: IntArray) = v[tier.coerceIn(0, 4)]
    val hullMax get() = of(intArrayOf(100, 100, 140, 260, 420)) + 50f * fit[Fit.HULL.ordinal]
    val tank get() = of(intArrayOf(12, 12, 30, 55, 100)) + intArrayOf(0, 10, 20, 40)[fit[Fit.HOLD.ordinal]]
    val range get() = if (tier < 2) 0f else floatArrayOf(1.7f, 2.8f, 4.5f, 8f)[fit[Fit.DRIVE.ordinal]] + of(intArrayOf(0, 0, 0, 2, 5))
    /** How much she can carry, as she is now. */
    private fun roomy() = of(intArrayOf(18, 18, 27, 45, 63)) + 9 * fit[Fit.HOLD.ordinal]
    private fun refit() { val n = roomy(); if (hold.size >= n) return; val keep = hold; hold = Inventory(n); for (i in 0 until keep.size) if (keep.counts[i] > 0) hold.add(keep.ids[i], keep.counts[i], keep.meta[i], keep.wear[i]) }
    fun promote(t: Int) { tier = max(tier, t); refit(); hull = hullMax; fuel = tank }
    val shipName: String get() = if (tier >= 2 && g.frontier.called.isNotEmpty()) g.frontier.called else when (tier) { 4 -> "the Everhome"; 3 -> "the Lodestar"; 2 -> "the Longthread"; else -> "the Wren" }
    val parkedHere get() = tier > 0 && at == g.worlds.id && !g.space.active
    /** Rising off a world, or coming down onto one: seconds into it. */
    @Volatile var lifting = false; private var liftT = 0f
    @Volatile var landing = false; var landT = 0f; private var settle = false
    var bob = 0f

    // ------------------------------------------------------------------ the fallen star
    /** 0 nothing yet, 1 something fell, 2 found and its pilot woken, 3 flying again. */
    val stage get() = g.stat("star_stage")
    val wx get() = g.stat("star_x"); val wz get() = g.stat("star_z")
    private fun fall() {
        val b0 = (g.seed and 1023) / 163f
        for (k in 0 until 40) {
            val a = b0 + k * 0.7f; val d = 170f + (k % 8) * 26f; val x0 = (g.player.x + cos(a) * d).toInt(); val z0 = (g.player.z + sin(a) * d).toInt(); val gen = g.world.gen
            val h = gen.height(x0, z0); if (h <= 32 || gen.waterLevel(x0, z0) > 0 || abs(gen.height(x0 + 7, z0) - h) > 4 || abs(gen.height(x0, z0 + 7) - h) > 4 || abs(gen.height(x0 - 7, z0) - h) > 4) continue
            if (Sanctum.near(g.seed, x0, z0) != null || g.hasHome && g.dist2(x0.toFloat(), z0.toFloat(), g.homeX.toFloat(), g.homeZ.toFloat()) < 90f * 90f) continue
            if (g.marks.keys.any { val (mx, _, mz) = Game.unpack(it); abs(mx - x0) < 24 && abs(mz - z0) < 24 }) continue
            g.stats["star_x"] = x0; g.stats["star_z"] = z0; g.stats["star_stage"] = 1; g.flash = 1.2f; g.sound(Sfx.BOOM, pitch = 0.8f); g.sound(Sfx.THUNDER, pitch = 0.7f)
            g.reading = "A light goes over, low and fast, throwing your shadow the wrong way round. A long moment later the ground jumps.\n\nSomething has fallen out of the sky, ${d.toInt()} paces to the ${g.dirName(x0 - g.player.x, z0 - g.player.z)}.\n\nIt wasn't a star. Stars don't try to pull up."
            return
        }
    }
    private fun crater() {
        val y0 = g.world.surfaceY(wx, wz); g.stats["star_built"] = 1; g.stats["star_y"] = y0 - 2
        for (dz in -9..9) for (dx in -9..9) { val d = sqrt((dx * dx + dz * dz).toFloat()); if (d > 9f) continue; val fy = y0 - 2 + (if (d > 6f) ((d - 6f) * 0.9f).toInt() else 0)
            for (y in fy + 1..y0 + 9) g.world.set(wx + dx, y, wz + dz, B.AIR); g.world.set(wx + dx, fy, wz + dz, if (d < 3f) B.OBSIDIAN else if ((dx * 7 + dz * 3) % 5 == 0) B.BASALT else B.DIRT); if (d < 6f) g.world.set(wx + dx, fy - 1, wz + dz, B.BASALT) }
        g.world.set(wx + 4, y0 - 1, wz + 3, B.POD); for ((dx, dz) in listOf(-5 to 2, 3 to -5, -3 to -4, 5 to -1)) g.world.set(wx + dx, y0 - 1, wz + dz, B.HULL)
        g.world.set(wx - 5, y0 - 1, wz - 2, B.EMBER_VENT); g.lights.add(Game.pack(wx + 4, y0 - 1, wz + 3))
    }
    /** Something of the sky to do next, and where. */
    fun quest(): Pair<String, FloatArray?>? {
        if (g.worlds.away) return null
        val here = floatArrayOf(wx + 0.5f, wz + 0.5f)
        return when (stage) { 1 -> "Find what fell from the sky" to here; 2 -> "Mend the fallen ship (${mended()}/${MEND.size} parts)" to here
            3 -> if (g.stat("launches") == 0) "Board the Wren and fly" to floatArrayOf(x, z) else if (tier == 1 && g.worlds.healedCount == 0) "Do what a world out there needs, and win its Heart" to null else if (tier == 1) (if (g.buildings.any { it.plan == Plan.STARHARBOR && it.done }) "Build a starship at your Star Harbor (${g.stat("star_parts")}/3)" else "Raise a Star Harbor at a village of yours") to null else if (g.frontier.posts.isEmpty()) "Build a space station (Journal, Space)" to null else null
            else -> null }
    }
    private val MEND = listOf(I.IRON to 8, B.PLANKS to 20, I.CLOTH to 4, B.GLASS to 4, I.GLIMMER to 4, I.AETHER to 2)
    private fun gave(i: Int) = g.stat("mend_$i"); fun mending() = MEND.mapIndexed { i, (id, n) -> Need(id, n, min(n, gave(i))) }; fun nextPart() = PARTS[g.stat("star_parts").coerceIn(0, PARTS.size - 1)]; private fun mended() = MEND.indices.count { gave(it) >= MEND[it].second }

    /** The one who fell. */
    fun wakePilot() {
        if (stage != 1) { g.say("The pod is empty now, and already growing moss."); return }
        g.stats["star_stage"] = 2; g.sound(Sfx.CHIME, pitch = 0.7f); g.gainXp(20)
        val n = Npc("Ixa", Trade.MYSTIC, ((Race.SELENAI.ordinal + 1) shl 24) or 7, 0, 0, true); n.hutBuilt = true; n.following = g.party.size < g.partyMax(); g.npcs.add(n); g.bump("recruit")
        g.dialog = Dialog("The sleeper", "The lid lifts with a sigh. Whoever is inside is taller than you, and pale blue, and has been asleep for what the frost says is a very long time.\n\nShe looks at the sky, then at you, then at the sky again.\n\n\"Oh, no,\" she says, in a voice like a wet finger on a glass. \"I missed.\"", listOf("Are you hurt?" to { _: Game ->
            g.dialog = Dialog("Ixa", "\"Only in the ship.\" She pats the hull. \"I'm Ixa, of the Selenai. We used to go from world to world the way you go from house to house. Then something began cutting the threads between them. The Shear. World after world, gone quiet, each one thinking it was alone.\"\n\n\"I was coming to see if yours still had anyone in it.\"\n\nShe smiles, a bit crookedly. \"It does.\"", listOf("What do you need?" to { _: Game ->
                g.dialog = Dialog("Ixa", "\"The Wren is small, but she's stubborn. She can reach the worlds around your own sun: your three moons, the sea-world, the big one with the rings. For other stars you'd need a real ship, and a town that could build one.\"\n\n\"Help me mend her. Iron and planks for the hull, cloth, glass, glimmer, a little aether. Put it in as you find it. Then we'll go and knock on some doors.\"", listOf("Let's mend her" to { _: Game -> g.dialog = null; g.say(if (n.following) "Ixa travels with you." else "Ixa will wait at your home.") }), Race.SELENAI.skin) }), Race.SELENAI.skin) }), Race.SELENAI.skin)
    }
    private fun nearWreck() = !g.worlds.away && stage in 1..2 && g.stat("star_built") == 1 && g.dist2(wx + 0.5f, wz + 0.5f, g.player.x, g.player.z) < 22f && abs(g.player.y - g.stat("star_y")) < 5f
    private fun mendDialog() {
        if (stage == 1) { g.dialog = Dialog("A fallen ship", "It's about the size of a hay cart, and shaped like something that would rather be moving. One wing is under it. A pod has been thrown clear, and there's a light on inside.", listOf("Look closer" to { it: Game -> it.dialog = null }), 0xFF9EC8E8); return }
        if (mended() == MEND.size) { mendDone(); return }
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        val can = MEND.indices.filter { gave(it) < MEND[it].second && have(MEND[it].first) > 0 }
        if (can.isNotEmpty()) opts += "Put in what I have" to { _ -> for (i in can) { val (id, n) = MEND[i]; val k = min(n - gave(i), have(id)); take(id, k); g.bump("mend_$i", k) }; g.needs.stale(); g.sound(Sfx.HAMMER); if (mended() == MEND.size) mendDone() else mendDialog() }
        opts += "Not yet" to { _ -> g.dialog = null }
        g.dialog = Dialog("Mending the Wren", MEND.indices.joinToString("\n") { i -> (if (gave(i) >= MEND[i].second) "✓ " else "· ") + "${I.name(MEND[i].first)}: ${gave(i)} of ${MEND[i].second}" + (if (gave(i) < MEND[i].second && have(MEND[i].first) > 0) "   (you have ${have(MEND[i].first)})" else "") } + "\n\nYou can look at this list anywhere: Journal, then Needs.", opts, 0xFF9EC8E8)
    }
    private fun mendDone() {
        g.stats["star_stage"] = 3; tier = 1; at = 0L; x = wx + 0.5f; z = wz + 0.5f; y = g.stat("star_y") + 1f; yaw = 0.6f; fuel = 6; hull = hullMax; g.sound(Sfx.LEVEL); g.gainXp(40); g.saveRequested = true
        g.dialog = Dialog("The Wren", "Something under the deck catches, coughs, and begins to hum. The hull lifts a hand's width off the ground and hangs there, pleased with itself.\n\n\"There you are,\" says Ixa, to the ship.\n\nThen, to you: \"She has six cells of star fuel. It takes one to leave a world. You can brew more at a workbench: aether, coal and a bit of glimmer. Pack some food and water. And bring something to fight with. Most worlds are kind. Not all of them, and not all night.\"\n\nStand beside the Wren and tap Board.", listOf("Let's fly" to { it: Game -> it.dialog = null }), 0xFF9EC8E8)
    }
    private fun have(id: Int) = g.craftHave(id); private fun take(id: Int, n: Int) = g.takeForCraft(id, n)

    // ------------------------------------------------------------------ aboard
    fun act(): Game.WorldAct? {
        if (lifting || landing) return Game.WorldAct("...") {}
        if (nearWreck() && !(g.ray.hit && g.ray.block == B.POD)) return Game.WorldAct(if (stage == 1) "Look" else "Mend") { mendDialog() }
        if (parkedHere && g.dist2(x, z, g.player.x, g.player.z) < (if (tier >= 2) 72f else 27f) && abs(g.player.y - y) < 4f) return Game.WorldAct("Board\nship") { shipDialog() }
        return null
    }
    fun shipDialog() {
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val inPack = g.inv.count(I.STARFUEL)
        opts += (if (fuel > 0) "Lift off" else "✗ Lift off (needs 1 star fuel)") to { _ -> if (fuel > 0) launch() else g.dialog = Dialog("Dry tanks", "The ship hums, and doesn't move.\n\nStar fuel is brewed at a workbench from 1 aether shard, 2 coal and 1 glimmer. Every people out there sells it, too." + (if (g.worlds.away) "\n\nIf you're truly stranded, there's always the old thread home: it's slow, but it never breaks." else ""), listOf("All right" to { _: Game -> g.dialog = null }) + (if (g.worlds.away) listOf("Follow the thread home" to { _: Game -> g.dialog = null; g.time = 0.02f; g.day++; g.worlds.go(0L); arrive() }) else emptyList()), 0xFFFFC04A) }
        if (inPack > 0 && fuel < tank) opts += "Fill the tanks (+${min(inPack, tank - fuel)})" to { _ -> val k = min(inPack, tank - fuel); g.inv.remove(I.STARFUEL, k); fuel += k; g.sound(Sfx.POUR); shipDialog() }
        opts += "Open the hold" to { _ -> g.dialog = null; g.openChest = Game.HOLD_KEY; g.sound(Sfx.CHEST) }
        opts += "Look at the star map" to { _ -> g.dialog = null; g.wantStars = true }
        opts += g.colonies.aboardShip()
        if (g.isNight) opts += "Sleep aboard until morning" to { _ -> g.dialog = null; g.time = 0.02f; g.day++; g.hp = min(g.maxHp.toFloat(), g.hp + 40f); g.say("You sleep to the small sounds of the ship. Morning comes.") }
        opts += "Step away" to { _ -> g.dialog = null }
        g.dialog = Dialog(shipName.replaceFirstChar { it.uppercase() }, "Star fuel: $fuel of $tank\nHull: ${hull.toInt()} of ${hullMax.toInt()}" + (if (range > 0) "\nReach: ${"%.1f".format(range)} light-years" else "\nReach: the worlds of your own sun") + "\n\nFood aboard: ${g.inv.count(I.STAR_JAM) + g.inv.count(I.STEW) + g.inv.count(I.BREAD) + g.inv.count(I.COOKED_MEAT)} meals. Waterskins: ${g.inv.count(I.SKIN_FULL)}." + (if (g.party.isNotEmpty()) "\nWith you: ${g.party.joinToString(", ") { it.name }}." else "") + (if (g.colonies.aboard.isNotEmpty()) "\nSettlers aboard: ${g.colonies.aboard.size} of ${g.colonies.room}." else ""), opts, 0xFFFFE8A0)
    }
    fun launch() { g.dialog = null; fuel--; lifting = true; liftT = 0f; g.leaveMount(); g.cancelAct(); g.bump("launches"); g.sound(Sfx.LAUNCH); if (g.deep.active) g.deep.leave(true) }

    // ------------------------------------------------------------------ coming down
    /** This town's landing pad, if it's finished. */
    private fun pad() = g.buildings.firstOrNull { it.plan == Plan.PAD && it.done }
    fun onPad() = parkedHere && g.buildings.any { it.plan == Plan.PAD && it.done && abs(it.cx - x) < 5f && abs(it.cz - z) < 5f }
    /** A town without one lays one out: level ground, clear of every roof, tree and stream. */
    private fun layPad(): Building? {
        if (g.buildings.any { it.plan == Plan.PAD && !it.done }) return null
        val s = g.folk.site(Plan.PAD) ?: return null
        return g.folk.raise(Plan.PAD, s)
    }
    /** Down onto the world you've chosen: on your town's landing pad if you have a town there. With more than one, you say which. */
    fun arrive() {
        at = g.worlds.id; settle = true; landing = true; landT = 3.4f; aim()
        val t = g.towns.others.toList(); if (!g.hasHome || t.isEmpty()) return
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); opts += "${g.townName()}, ${g.towns.article(Settlement.levels[max(0, Settlement.level(g))])}" to { q: Game -> q.dialog = null }
        for (o in t.sortedByDescending { it.pop }) opts += "${o.name}, ${g.towns.article(Settlement.levels[o.level])} of ${o.pop}" to { q: Game -> q.dialog = null; if (o in q.towns.others) { q.towns.enter(o); aim() } }
        g.dialog = Dialog("Where will you land?", "The lights of your towns come up through the cloud, one by one.", opts, 0xFFFFE8A0)
    }
    private fun aim() {
        val p = g.player
        if (g.hasHome) { val b = pad() ?: layPad()?.also { g.say("${g.townName()} has marked out a landing pad for you.") }; x = b?.cx ?: (g.homeX + 0.5f); z = b?.cz ?: (g.homeZ + 0.5f) } else { x = p.x; z = p.z }
        // the land has to be there before you come down on it
        p.x = x; p.z = z; p.y = max(p.y, 40f); p.vx = 0f; p.vy = 0f; p.vz = 0f; g.started = false; settle = true
    }
    /** Sent for, from another world. */
    fun come() { at = g.worlds.id; val p = g.player; x = p.x; z = p.z; if (g.hasHome) pad()?.let { x = it.cx; z = it.cz } ?: run { x = g.homeX + 0.5f; z = g.homeZ + 0.5f }; val s = ground(x, z); x = s[0]; y = s[1]; z = s[2]; g.saveRequested = true }
    /** A ship left somewhere awkward, from before there was a pad to land on, is walked over to one. */
    private var berthT = 3f
    private fun berth(dt: Float) {
        berthT -= dt; if (berthT > 0f) return; berthT = 4f
        if (!parkedHere || lifting || landing || !g.hasHome || g.deep.active || g.raiding || g.stat("launches") == 0 || onPad()) return
        if (g.dist2(x, z, g.homeX + 0.5f, g.homeZ + 0.5f) > (g.townRadius() + 40f).let { it * it } || g.dist2(x, z, g.player.x, g.player.z) < 36f) return
        val b = pad() ?: layPad() ?: run { berthT = 120f; return }
        x = b.cx; z = b.cz; y = b.y.toFloat(); g.saveRequested = true
        g.say("Your people have laid out a landing pad, clear of the houses, and moved your ship onto it."); g.tip("pad", "Your ship has a landing pad of its own now. It always comes down there, and nothing can be built on it. You'll find it on the map: \"Your ship\".")
    }

    /** Where exactly to touch down: the pad, or the most open ground near here. */
    private fun ground(cx: Float, cz: Float): FloatArray {
        pad()?.let { b -> if (g.hasHome && abs(b.cx - cx) < 2f && abs(b.cz - cz) < 2f) {
            // anything that has grown or blown over it is swept away
            for (dz in 0 until b.plan.d) for (dx in 0 until b.plan.w) for (dy in 0..13) if (g.world.get(b.x + dx, b.y + dy, b.z + dz) > 0) g.world.set(b.x + dx, b.y + dy, b.z + dz, B.AIR)
            return floatArrayOf(b.cx, b.y.toFloat(), b.cz) } }
        val bx = floor(cx).toInt(); val bz = floor(cz).toInt(); var best = floatArrayOf(cx, solidTop(bx, bz) + 1f, cz); var bs = 1e9f; val wide = if (tier >= 2) 4 else 3; val gen = g.world.gen; val roofs = g.towns.buildings()
        for (r in 0..44 step 2) { if (bs < 0.7f + r * 0.05f) break
            for (k in 0 until (if (r < 8) 8 else 16)) { val a = k * 6.283f / (if (r < 8) 8 else 16); val x0 = bx + (cos(a) * r).toInt(); val z0 = bz + (sin(a) * r).toInt(); if (!g.world.ready(x0 - wide, z0 - wide) || !g.world.ready(x0 + wide, z0 + wide) || !g.world.ready(x0 - wide, z0 + wide) || !g.world.ready(x0 + wide, z0 - wide)) continue; var lo = 999; var hi = -1; var bad = 0f
                for (dz in -wide..wide) for (dx in -wide..wide) { val h = solidTop(x0 + dx, z0 + dz); lo = min(lo, h); hi = max(hi, h); val id = g.world.get(x0 + dx, h, z0 + dz)
                    if (id == B.WATER || id == B.LAVA) bad += 1.5f
                    // higher than the bare land: a roof, a tree, a wall
                    if (h > gen.height(x0 + dx, z0 + dz)) bad += 1f; if (g.folk.touched(x0 + dx, z0 + dz, h + 1)) bad += 1f }
                if (roofs.any { x0 + wide >= it.x - 1 && x0 - wide <= it.x + it.plan.footW(it.rot) && z0 + wide >= it.z - 1 && z0 - wide <= it.z + it.plan.footD(it.rot) }) bad += 12f
                val s = max(0, hi - lo - 1) * 1f + bad * 3f + r * 0.05f + (if (lo < 7) 20f else 0f); if (s < bs) { bs = s; best = floatArrayOf(x0 + 0.5f, hi + 1f, z0 + 0.5f) } } }
        return best
    }
    private fun solidTop(x0: Int, z0: Int): Int { for (yy in 92 downTo 1) { val b = g.world.get(x0, yy, z0); if (b > 0 && (B.solid[b] || b == B.WATER)) return yy }; return 0 }

    fun step(dt: Float) {
        bob += dt; val p = g.player; berth(dt)
        // the sky has something for you, once you've found your feet
        if (stage == 0 && !g.worlds.away && !g.underground && !g.aloft && !g.rail.riding && g.dialog == null && g.reading == null && g.day >= 2 && g.stat("place_${B.TORCH}") + g.level >= 2) { fallT -= dt; if (fallT <= 0f) { fallT = 30f; fall() } }
        if (stage >= 1 && g.stat("star_built") == 0 && !g.worlds.away && g.dist2(wx.toFloat(), wz.toFloat(), p.x, p.z) < 48f * 48f && g.world.ready(wx - 10, wz - 10) && g.world.ready(wx + 10, wz + 10)) crater()
        if (lifting) {
            liftT += dt; val up = liftT * liftT * liftT * 2.2f; p.x = x; p.z = z; p.y = y + 0.6f + up; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; p.onGround = true
            flames(p.y - 0.8f, dt); if (liftT > 3.3f) { lifting = false; g.space.enter(g.worlds.id) }
        } else if (landing) {
            if (settle) { val s = ground(x, z); x = s[0]; y = s[1]; z = s[2]; yaw = g.camYaw + 1.2f; settle = false }
            landT -= dt; val up = max(0f, landT) * max(0f, landT) * 5.5f; p.x = x; p.z = z; p.y = y + 0.6f + up; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; p.onGround = true; flames(p.y - 0.8f, dt)
            if (landT <= 0f) { landing = false; step0(); g.skim.unpack(x, y, z); g.sound(Sfx.THUD, pitch = 0.7f); g.sound(Sfx.STEAM, pitch = 0.8f); g.saveRequested = true
                val n = g.worlds.here; val t = g.worlds.tale; if (g.worlds.away && !Cosmos.isDeck(g.worlds.id) && !(n.healed && t != null) && !g.peoples.errands.over(g.worlds.planet!!) && g.stat("seen_${g.worlds.id}") < (if (t == null) 2 else 1)) { g.stats["seen_${g.worlds.id}"] = 2; val pl = g.worlds.planet!!; g.reading = "${pl.name.uppercase()}\n${pl.kind.title}\n\n${pl.kind.blurb}\n\n" + (if (!pl.breathable) "There is no air here.  " else "") + (if (pl.gravity < 0.75f) "You feel light on your feet.  " else "") + (if (pl.heat > 1) "It's very hot.  " else if (pl.heat < -1) "It's bitterly cold.  " else "") + (if (t != null) (if (pl.race != null) "Smoke rises from a city not far off." else "Nobody has walked here for a long time.") + "\n\nThree obelisks stand somewhere on this world. This is its story: ${t.title}." else "\n\n" + pl.goal.title.uppercase() + "\n\n" + g.peoples.errands.intro(pl)) } }
        }
    }
    private var fallT = 12f
    private fun step0() { val p = g.player; for (k in 0 until 16) { val a = yaw + 1.57f + k * 0.4f; val far = if (tier >= 2) 5.6f else 3.9f; val px = x + cos(a) * far; val pz = z + sin(a) * far; val py = solidTop(floor(px).toInt(), floor(pz).toInt()) + 1f; if (abs(py - y) < 2.5f && p.free(g.world, px, py, pz)) { p.x = px; p.y = py; p.z = pz; g.camYaw = atan2(z - pz, x - px) + 0.75f; g.player.yaw = g.camYaw; for (m in g.mobs) if (m.tame && !m.sitting) { m.x = px + 1f; m.z = pz; m.y = py }; return } }; p.y = y + 1.6f }
    private fun flames(py: Float, dt: Float) { for (i in 0 until 3) g.particles.add(Particle(x + g.rnd.nextFloat() * 1.6f - 0.8f, py, z + g.rnd.nextFloat() * 1.6f - 0.8f, g.rnd.nextFloat() * 3 - 1.5f, -5f - g.rnd.nextFloat() * 4, g.rnd.nextFloat() * 3 - 1.5f, 0.7f, if (i == 0) 0xFFFFFFE0.toInt() else 0xFFFFA040.toInt(), 0.16f, 0f, true)) }

    // ------------------------------------------------------------------ the Star Harbor
    private val PARTS = listOf("Hull" to listOf(B.HULL to 16, I.STEEL to 6, B.PLANKS to 40), "Loomdrive" to listOf(I.STAR_METAL to 6, I.BRASS_INGOT to 4, I.WORLD_HEART to 1), "Glass and sails" to listOf(I.STARGLASS to 8, B.SKYGLASS to 6, I.CLOTH to 8))
    fun harborDialog() {
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val k = g.stat("star_parts")
        fun line(c: List<Pair<Int, Int>>) = c.joinToString(", ") { "${it.second} ${I.name(it.first)} (${min(have(it.first), it.second)})" }
        if (tier == 0) { g.dialog = Dialog("Star Harbor", "The cradle stands empty, and everyone is looking up. Nobody here knows how to begin.\n\n(Find the ship that fell from the sky first. Its pilot will know.)", listOf("Soon" to { _: Game -> g.dialog = null }), 0xFFFFE8A0); return }
        if (tier == 1) {
            val (nm, c) = PARTS[k]; val ok = c.all { have(it.first) >= it.second }
            if (!ok) g.stats["harbor_up"] = 1
            opts += (if (ok) "Build it" else "✗ Build it (what's missing is in your Journal, under Needs)") to { _ -> if (ok) { for ((id, n) in c) take(id, n); g.bump("star_parts"); g.sound(Sfx.QUEST); g.gainXp(30); if (k + 1 >= PARTS.size) { tier = 2; hull = hullMax; val keep = hold; hold = Inventory(27); for (i in 0 until keep.size) if (keep.counts[i] > 0) hold.add(keep.ids[i], keep.counts[i], keep.meta[i], keep.wear[i]); g.bump("starship"); g.saveRequested = true
                g.dialog = Dialog("The Longthread", "They launch her at dusk, because that's when you can see where she's going.\n\nShe's as long as a street, with room for a crew and a hold and a kettle. The Wren's old heart beats in the middle of her.\n\n\"Every star you can see,\" says Ixa. \"And then the ones behind those.\"\n\nYour ship can now jump between the stars. Open the star map, choose a star within reach, and go. Black holes are knots in the thread: fly into one, and you'll come out in another galaxy.", listOf("To the stars" to { _: Game -> g.dialog = null }), 0xFFFFE8A0) } else harborDialog() } else harborDialog() }
            opts += "Later" to { _ -> g.dialog = null }
            g.dialog = Dialog("Building a starship  ·  part ${k + 1} of 3", "$nm\n\nNeeds: ${line(c)}.\n\n(What's in your pack and your camp's stores is counted. World Hearts come from other worlds: do what one of them needs, and it gives you one. Star metal is smelted from the ore out there. Hull plates are made at a Smelter. The Cogni sell brass, and the Lumen sell skyglass.)", opts, 0xFFFFE8A0); return
        }
        for (f in Fit.entries) { val l = fit[f.ordinal]; if (l >= 3) { opts += "(${f.title}: as good as it gets)" to { _ -> harborDialog() }; continue }; val c = f.cost[l]; val ok = c.all { have(it.first) >= it.second }
            opts += "${if (ok) "" else "✗ "}${f.title} ${Cosmos.roman(l + 1)}: ${f.desc[l].replaceFirstChar { it.lowercase() }}. ${line(c)}${if (!ok && g.needs.has("fit|${f.ordinal}")) "  ·  on your list" else ""}" to { _ -> if (!ok) { if (!g.needs.has("fit|${f.ordinal}")) g.needs.pin("fit|${f.ordinal}", 1, "${f.title} ${Cosmos.roman(l + 1)}") } else { g.needs.finished("fit|${f.ordinal}")
                 for ((id, n) in c) take(id, n); fit[f.ordinal]++; hull = hullMax; if (f == Fit.HOLD) refit(); g.sound(Sfx.QUEST); g.bump("ship_fit"); g.say("${f.title} improved.") }; harborDialog() } }
        opts += "Done" to { _ -> g.dialog = null }
        g.dialog = Dialog("Star Harbor", "The yard is loud and cheerful. What should they work on?" + (if (Fit.entries.any { fit[it.ordinal] < 3 }) "\n\n(Tap something you can't afford yet to put it on your list in the Journal.)" else ""), opts, 0xFFFFE8A0)
    }

    fun write(o: DataOutputStream) { o.writeInt(tier); o.writeInt(fit.size); for (v in fit) o.writeInt(v); o.writeInt(fuel); o.writeFloat(hull); o.writeLong(at); o.writeFloat(x); o.writeFloat(y); o.writeFloat(z); o.writeFloat(yaw); o.writeInt(hold.size); for (k in 0 until hold.size) { o.writeShort(hold.ids[k]); o.writeShort(hold.counts[k]); o.writeShort(hold.wear[k]); o.writeInt(hold.meta[k]) } }
    fun read(i: DataInputStream) { tier = i.readInt(); repeat(i.readInt()) { k -> val v = i.readInt(); if (k < fit.size) fit[k] = v }; fuel = i.readInt(); hull = i.readFloat(); at = i.readLong(); x = i.readFloat(); y = i.readFloat(); z = i.readFloat(); yaw = i.readFloat(); val n = i.readInt(); hold = Inventory(n); for (k in 0 until n) { hold.ids[k] = i.readShort().toInt(); hold.counts[k] = i.readShort().toInt(); hold.wear[k] = i.readShort().toInt(); hold.meta[k] = i.readInt() } }
}
