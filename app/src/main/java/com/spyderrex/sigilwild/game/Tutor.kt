package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Learning the game by playing it. A small light called Glim goes with you, says one thing at a time, lights up the button or the
 * thing it means, and waits until you've done it. Nothing here is pretend: what you make in the lessons is yours, and it's where
 * your first town begins.
 */
class Tutor(private val g: Game) {
    companion object {
        const val NEVER = 0; const val ON = 1; const val DONE = 2; const val REFUSED = 3
        /** The one you practice on. */
        const val SMOKE = -880088L
        /** How long the sun will wait for somebody who's still learning, in seconds, all told. */
        private const val PATIENCE = 1500f
    }

    /** What Glim says right now, which part of the screen it lights up, and which thing in the world it's floating over. */
    class View(val text: String, val spot: String? = null, val at: FloatArray? = null, val label: String? = null,
               val want: Int = 0, val plan: Plan? = null, val got: Int = 0, val of: Int = 0, val opt: String? = null)
    private class Lesson(val key: String, val title: String, val begin: Tutor.() -> Unit = {}, val pages: Set<String> = emptySet(), val well: String, val done: Tutor.() -> Boolean, val view: Tutor.() -> View)
    /** What the screen shows: a lesson, and what to do about it. */
    class Card(val n: Int, val of: Int, val title: String, val view: View, val praise: String?)

    @Volatile var state = NEVER; private set
    @Volatile var card: Card? = null; private set
    /** Told by the screen: which page is open. "PLAY" is the world itself. */
    @Volatile var ui = "PLAY"
    /** Whether tapping things makes you go and do them (it can be turned off). */
    @Volatile var taps = true
    val on get() = state == ON
    /** While you're learning, the night and everything in it keeps its distance. */
    val calm get() = on && at < list.size && list[at].key != "fight"
    /** What the crafting page should have at the top. */
    val want get() = if (on) card?.view?.want ?: 0 else 0
    val plan get() = if (on) card?.view?.plan else null

    // where Glim is
    var x = 0f; var y = 0f; var z = 0f; var seen = false; var t = 0f

    private var at = 0; private var begun = false; private var praiseT = 0f; private var praise: String? = null; private var held = 0f; private var lookT = 0f; private var age = 0f; private var ask = 0f; private var sparkT = 0f
    private val base = HashMap<String, Int>()
    private var turned = 0f; private var lastYaw = 0f; private var walked = 0f; private var lx = 0f; private var lz = 0f; private var jumped = false; private var rolled = false; private var ate = false; private var talked = false; private var opened = false; private var mapped = false
    private var aim: FloatArray? = null; private var foe: Mob? = null; private var guest: Mob? = null

    // ------------------------------------------------------------------ little helpers
    private fun since(k: String) = g.stat(k) - (base[k] ?: 0)
    private fun mark(vararg k: String) { for (s in k) base[s] = g.stat(s) }
    private fun made(id: Int) = since("craft_$id")
    private fun has(id: Int) = g.inv.count(id)
    private fun wood() = has(B.LOG) + has(B.PALE_LOG)
    /** What's missing gets found, somehow. Nobody's ever stuck for the want of a stick. */
    private fun need(vararg w: Pair<Int, Int>): Boolean { var gave = false; for ((id, n) in w) { val k = n - (if (id == B.LOG) wood() else has(id)); if (k > 0) { g.give(id, k); gave = true } }; return gave }
    private fun near(b: IntArray, r: Int, up: Float): FloatArray? = Guide.find(g, b, r)?.let { h -> val bx = floor(h.first).toInt(); val bz = floor(h.second).toInt(); val py = floor(g.player.y).toInt()
        // the one that was found, at the height it's really at
        val y = (0..14).flatMap { listOf(py + it, py - it) }.firstOrNull { g.world.get(bx, it, bz) in b } ?: g.world.surfaceY(bx, bz); floatArrayOf(h.first, y + up, h.second) }
    private fun spotNear(id: Int, r: Int): FloatArray? { val p = g.player; val px = floor(p.x).toInt(); val py = floor(p.y).toInt(); val pz = floor(p.z).toInt(); var best: FloatArray? = null; var bd = 1e9f
        for (dy in -3..4) for (dz in -r..r) for (dx in -r..r) if (g.world.get(px + dx, py + dy, pz + dz) == id) { val d = (dx * dx + dz * dz + dy * dy).toFloat(); if (d < bd) { bd = d; best = floatArrayOf(px + dx + 0.5f, py + dy + 1.25f, pz + dz + 0.5f) } }
        return best }
    /** A dry, level spot a few steps ahead: somewhere to walk to. */
    private fun ahead(d: Float): FloatArray { val p = g.player
        for (k in 0..15) { val a = g.camYaw + (if (k % 2 == 0) 1 else -1) * ((k + 1) / 2) * 0.4f; for (r in floatArrayOf(d, d * 0.7f)) { val x = p.x + cos(a) * r; val z = p.z + sin(a) * r; val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (!g.world.ready(bx, bz) || g.world.waterY(bx, bz) > 0) continue
            val y = g.world.surfaceY(bx, bz); if (abs(y + 1 - p.y) < 2.5f && B.solid[g.world.get(bx, y, bz).coerceAtLeast(0)] && g.world.get(bx, y + 1, bz) == B.AIR) return floatArrayOf(x, y + 2.1f, z) } }
        return floatArrayOf(p.x + cos(g.camYaw) * d, p.y + 1.3f, p.z + sin(g.camYaw) * d) }
    private fun hold(id: Int) { if (has(id) > 0 && g.hotbarItem() != id) g.holdItem(id) }
    private fun quick(id: Int) { val s = (8 until g.inv.size).firstOrNull { g.inv.ids[it] == id && g.inv.counts[it] > 0 }; if ((0..7).none { g.inv.ids[it] == id && g.inv.counts[it] > 0 } && s != null) if (!g.toQuick(s)) g.toQuick(s, 7) }
    private fun folk() = g.mobs.filter { !it.dead && it.type == MobType.SURVIVOR && it.npc != null && it.little == null && it.quarry == 0L && !g.camps.going(it) }
    /** The way to put down whatever's in your hand, wherever you've got to with it. */
    private fun place(id: Int, how: String): View = when {
        g.hotbarItem() == id -> if (g.itemAct()?.ready == true) View(if (taps) "$how Tap the ground where you'd like it, or look at the spot and tap the gold button." else "$how Look down at the ground where you'd like it, and tap the gold button.", "hand", want = id)
            else View("$how Look at an open bit of ground, a few steps in front of you. The gold button lights up when there's room.", null, want = id)
        ui == "PACK" -> View("Tap the ${I.name(id)}, then choose Hold.", null)
        else -> View("Tap Quick, down at the bottom, and then the ${I.name(id)}. That takes it in your hand.", "quick:$id")
    }

    // ------------------------------------------------------------------ the lessons
    private val list: List<Lesson> = listOf(
        Lesson("look", "Look around", { turned = 0f }, well = "That's it. That's the world.", done = { turned > 1.5f }) { View("Hello! I'm Glim. Put your thumb anywhere on the open part of the screen, and drag. That's how you look around.", "look") },
        Lesson("walk", "Walk", { walked = 0f; aim = ahead(9f) }, well = "Push it all the way to run, or only a little to creep.", done = { walked > 5f && (aim?.let { g.dist2(it[0], it[2], g.player.x, g.player.z) < 6f } ?: true) || walked > 24f }) { View("The ring at the bottom left is your feet. Push it the way you want to go, and come over here to me.", "stick", aim) },
        Lesson("jump", "Jump", { jumped = false }, well = "It'll get you up a step, and out of most holes.", done = { jumped }) { View("Now jump. It gets you up onto things. Keep walking into a ledge while you do it, and you'll pull yourself up.", "jump") },
        Lesson("stones", "Pick things up", { mark("gather_${B.COBBLE}") }, well = "They're in your pack. So is everything else you find.", done = { since("gather_${B.COBBLE}") >= 3 }) { val n = min(3, since("gather_${B.COBBLE}")); val s = near(intArrayOf(B.LOOSE_STONES), 40, 1.1f)
            if (s == null && age > 25f) { need(B.COBBLE to has(B.COBBLE) + 3 - n); base["gather_${B.COBBLE}"] = g.stat("gather_${B.COBBLE}") - 3 }
            View(if (taps) "Loose stones lie about in the grass. I'm over some now. Tap them, and you'll walk across and pick them up." else "Loose stones lie about in the grass. I'm over some now. Walk up, aim the little cross at them, and hold Strike.", if (taps) null else "strike", s, "Stones", got = n, of = 3) },
        Lesson("tree", "Cut down a tree", { mark("gather_${B.LOG}", "gather_${B.PALE_LOG}") }, well = "Timber! Wood is the start of nearly everything.", done = { since("gather_${B.LOG}") + since("gather_${B.PALE_LOG}") >= 4 }) { val n = min(4, since("gather_${B.LOG}") + since("gather_${B.PALE_LOG}")); val s = near(intArrayOf(B.LOG, B.PALE_LOG), 48, 1.2f)
            if (s == null && age > 30f) { g.give(B.LOG, 4 - n); base["gather_${B.LOG}"] = g.stat("gather_${B.LOG}") - 4 }
            View("Now a tree. Tap the trunk and you'll go and chop it. Or walk up, aim the little cross at it, and hold Strike.", if (s != null && g.dist2(s[0], s[2], g.player.x, g.player.z) < 16f) "strike" else null, s, "This one", got = n, of = 4) },
        Lesson("bench", "Make something", { need(B.LOG to 1); mark("craft_${B.BENCH}") }, setOf("CRAFT"), "You made that, out of a tree.", { made(B.BENCH) > 0 }) { if (ui == "CRAFT") View("Everything you can make is on this page. The Workbench is at the top of it: tap Craft beside it. The planks for it get made on the way.", "make", want = B.BENCH) else View("Four logs will make a lot of things. Tap Craft, up at the top.", "craft", want = B.BENCH) },
        Lesson("put", "Put it down", { need(B.BENCH to 1); mark("place_${B.BENCH}"); hold(B.BENCH) }, setOf("PACK"), "There. Things you put down stay where they are. Strike one to pick it up again.", { since("place_${B.BENCH}") > 0 }) { place(B.BENCH, "The Workbench is in your hand.") },
        Lesson("tools", "Better tools", { need(B.COBBLE to 6, I.STICK to 4); mark("craft_${I.STONE_AXE}", "craft_${I.STONE_PICK}") }, setOf("CRAFT"), "The axe is for trees, and the pick's for stone. You'll use whichever's right without having to choose.", { (made(I.STONE_AXE) > 0 || has(I.STONE_AXE) > 0 || has(I.IRON_AXE) > 0) && (made(I.STONE_PICK) > 0 || has(I.STONE_PICK) > 0 || has(I.IRON_PICK) > 0) }) {
            val w = if (made(I.STONE_AXE) > 0 || has(I.STONE_AXE) > 0 || has(I.IRON_AXE) > 0) I.STONE_PICK else I.STONE_AXE; val s = spotNear(B.BENCH, 9)
            if (ui == "CRAFT") { if (Recipes.BENCH in g.stationsNear()) View(if (w == I.STONE_AXE) "Make a Stone Axe first." else "And now a Stone Pick.", "make", want = w) else View("The Workbench is too far off to reach. Tap Close, and stand next to it.", "close", want = w) }
            else if (s == null) View("Go back to your Workbench. Better things can only be made beside one.", null, near(intArrayOf(B.BENCH), 48, 1.2f), "Workbench", want = w)
            else View("Better things need a Workbench. I've put some more stones and sticks in your pack. Tap the bench to open it.", "use=Craft", s, "Workbench", want = w) },
        Lesson("eat", "Food and water", { g.hunger = min(g.hunger, 72f); if (has(I.COOKED_FISH) == 0) g.give(I.COOKED_FISH, 1); quick(I.COOKED_FISH); ate = false }, setOf("PACK"), "Better. When you're thirsty, a waterskin works the same way, or look down at a river and tap Drink.", { ate }) { View("At the top left is how you're doing: FOOD, WATER and WARM. You could do with a bite. Tap Quick, then the fish.", "quick:${I.COOKED_FISH}") },
        Lesson("fire", "Light a fire", { need(B.CAMPFIRE to 1); quick(B.CAMPFIRE); mark("place_${B.CAMPFIRE}") }, setOf("PACK"), "It keeps you warm, and what comes out at night doesn't like it. Tap it when you've something to cook.", { since("place_${B.CAMPFIRE}") > 0 }) { place(B.CAMPFIRE, "Now the campfire.") },
        Lesson("grass", "Gather fiber", { mark("gather_${I.FIBER}") }, well = "That's string, and thatch, and rope, once you know how.", done = { since("gather_${I.FIBER}") >= 3 }) { val n = min(3, since("gather_${I.FIBER}")); val s = near(intArrayOf(B.TALL_GRASS, B.REED), 32, 1.2f)
            if (s == null && age > 25f) { g.give(I.FIBER, 3 - n); base["gather_${I.FIBER}"] = g.stat("gather_${I.FIBER}") - 3 }
            View((if (taps) "Tap some tall grass." else "Aim at some tall grass, and hold Strike.") + " It comes apart into fiber, and we'll need it for the next thing.", if (taps) null else "strike", s, "Tall grass", got = n, of = 3) },
        Lesson("hearth", "A place to call home", { if (has(B.HEARTH) == 0) need(B.COBBLE to 8, B.LOG to 2, I.FIBER to 4); mark("hearth") }, setOf("CRAFT", "PACK"), "That's home. You'll wake here if anything happens to you, and nothing nasty will come within thirty paces.", { g.hasHome }) {
            if (has(B.HEARTH) == 0) { if (ui == "CRAFT") View("A Hearthstone. It's the heart of a town, even when the town is only you. I found the last few things for it.", "make", want = B.HEARTH) else View("Now for the big one. Tap Craft, and make a Hearthstone.", "craft", want = B.HEARTH) }
            else place(B.HEARTH, "Your town will grow round this, so find somewhere flat, with room.") },
        Lesson("store", "The stockpile", { need(B.LOG to 2); opened = false }, setOf("CHEST", "DIALOG"), "Your people build from the stockpile, and put what they gather into it.", { opened && ui == "PLAY" }) { val s = floatArrayOf(g.homeX + 0.5f, g.homeY + 1.5f, g.homeZ + 0.5f)
            if (ui == "CHEST") View("This belongs to the whole town. Tap Store all to put away what you don't need to carry, then Close.", "store")
            else if (ui == "DIALOG") View("Choose Open the stockpile.", "opt", opt = "Open the stockpile")
            else View("Tap the Hearth. It keeps the town's stockpile.", "use=Hearth", s, "Hearth") },
        Lesson("cabin", "Build a cabin", { val p = Plan.CABIN; for ((i, n) in p.cost) { val k = n - g.have(i); if (k > 0) g.stockpile.add(i, k) }; mark("plan_CABIN") }, setOf("BUILD"), "Watch it go up! Stay near, and it builds itself. Later on, your people will do it.", { since("plan_CABIN") > 0 }) {
            if (g.planMode != null) { if (g.planOk) View("It fits here. Tap Build here. Rotate turns it, if you'd like the door on another side.", "here", plan = Plan.CABIN) else View("That's the shape of it, on the ground. Look at a flat, empty bit of grass until it turns green, or walk a little.", "look", plan = Plan.CABIN) }
            else if (ui == "BUILD") View("Tap Plan beside the Cabin. Everything it needs is in the stockpile: I saw to that, just this once.", "plan", plan = Plan.CABIN)
            else View("Your chests and benches are made in Craft. Whole buildings are in here. Tap Build.", "build", plan = Plan.CABIN) },
        Lesson("meet", "Somebody's coming", { talked = false; guest = null }, setOf("DIALOG"), "People have trades, and troubles, and opinions. Ask them home, and find out.", { talked && ui == "PLAY" }) {
            val p = g.player; val f = folk().minByOrNull { it.distTo(p) }; if (f == null && age > 45f && guest == null) visitor()
            if (ui == "DIALOG") View("Tap what you'd like to say. Nobody minds which.", null)
            else if (f == null) View("There are others out there, and a new Hearth makes smoke. Somebody will have seen it. Give them a minute to walk over.", null, floatArrayOf(g.homeX + 0.5f, g.homeY + 2.3f, g.homeZ + 0.5f))
            else View("There's someone now! Tap them, and you'll walk over and talk. Or go up to them, and tap Talk.", "use=Talk", floatArrayOf(f.x, f.y + f.height + 0.75f, f.z), f.npc?.name) },
        Lesson("fight", "If it comes to a fight", { rolled = false; foe = null; mark("kill_HOLLOW") }, well = "Well struck. The real ones hit back, so keep out of the way of their arms. Better weapons are out there.", done = { foe?.dead == true && rolled }) { val f = foe
            if (f == null || f.dead && !rolled || !f.dead && !g.mobs.contains(f)) { if (age > 1f) smoke(); View("Not everything out there wants to talk. I'll make you one out of smoke. It can't hurt you.", null) }
            else if (!rolled) View("When something comes at you, tap Dodge while you're moving. For a moment, nothing can touch you.", "dodge", floatArrayOf(f.x, f.y + 2.6f, f.z), "Made of smoke")
            else View("Now walk up to it and hold Strike. You'll turn to face it by yourself.", "strike", floatArrayOf(f.x, f.y + 2.6f, f.z), "Made of smoke") },
        Lesson("hero", "Yourself", { opened = false }, setOf("HERO"), "Every time you gain a level, come back here and get better at something.", { opened && ui == "PLAY" }) { if (ui == "HERO") View("What you're wearing is here, and under Skills is what you've learned. Better gear goes on with a tap. Close it when you've looked.", "close") else View("Tap Hero.", "hero") },
        Lesson("map", "The map", { opened = false }, setOf("MAP"), "It's an endless world. The map gets bigger as you do.", { opened && ui == "PLAY" }) { if (ui == "MAP") View("Everywhere you've been, and what's worth going back to. Tap a place and choose Guide me, and a light will stand over it. Then close it.", "close") else View("Tap the little map to open the big one.", "map") },
        Lesson("quests", "What next?", { opened = false }, setOf("JOURNAL"), "That's all I know. The rest is out there.", { opened && ui == "PLAY" }) { if (ui == "JOURNAL") View("Your story, your town's work, and what everybody's waiting for. If you ever don't know what to do, look here. Close it when you're ready.", "close") else View("One more. Tap Quests, whenever you wonder what to do next.", "quests") },
    )

    // ------------------------------------------------------------------ starting and stopping
    /** For every new game: do you want to be shown? */
    fun offer() { if (state == NEVER) ask = 1.4f }
    private fun invite() {
        if (g.dialog != null || g.reading != null) { ask = 1f; return }
        g.sound(Sfx.CHIME); seen = true; x = g.player.x + cos(g.camYaw) * 3f; y = g.player.y + 1.5f; z = g.player.z + sin(g.camYaw) * 3f
        g.dialog = Dialog("A light in the ashes", "The hearth beside you has been cold for years. Something in it is still lit: a spark, no bigger than a firefly. It floats up, and looks you over.\n\n\"You're awake! Nobody's ever awake. I'm Glim. Have you done this before? I can show you how it all works, one thing at a time, and we'll have a roof over your head by the end of it.\"",
            listOf<Pair<String, (Game) -> Unit>>("Yes, show me how it all works" to { q: Game -> q.dialog = null; start() }, "No, thank you. I know my way around" to { q: Game -> q.dialog = null; state = REFUSED; seen = false; q.say("\"Suit yourself. If you change your mind, look in Settings.\" The spark goes back to sleep.") }), 0xFFFFD27AL, must = true)
    }
    /** Can they be done here? They need trees and grass, and open sky. */
    fun why(): String? = when { g.worlds.away || g.space.active -> "Glim only knows its way around your home world."; g.deep.active || g.underground -> "Come up into the daylight first."; g.dead -> "Not just now."; else -> null }
    /** From the beginning. What you've already done for good (a Hearth, a town) is passed over. */
    fun start() { why()?.let { g.say(it); return }; state = ON; at = 0; begun = false; praiseT = 0f; praise = null; held = 0f; g.tipNow = null; settle() }
    /** Where you left off, if you stopped part of the way through. */
    val left get() = at in 1 until list.size && state != DONE
    fun resume() { why()?.let { g.say(it); return }; state = ON; begun = false; praiseT = 0f; praise = null; settle() }
    fun skip() { if (!on) return; tidy(); at++; begun = false; praiseT = 0f; praise = null; if (at >= list.size) finish() else settle() }
    fun stop() { if (!on) return; tidy(); state = REFUSED; card = null; seen = false; g.say("\"All right. I'll be in the ashes, if you want me.\" (Settings, then Lessons, to carry on.)") }
    private fun tidy() { foe?.let { if (!it.dead) { it.dead = true; it.deathT = 0.79f } }; foe = null; guest = null }
    /** Nobody with a town needs telling where to put one. */
    private fun over(l: Lesson) = when (l.key) { "hearth" -> g.hasHome; "store" -> !g.hasHome; "cabin" -> !g.hasHome || g.buildings.size > 2; else -> false }
    private fun settle() { while (at < list.size && over(list[at])) at++; if (at >= list.size) finish() }
    private fun finish() {
        tidy(); state = DONE; card = null; at = list.size
        val first = g.stat("lessons") == 0; g.stats["lessons"] = g.stat("lessons") + 1; g.sound(Sfx.FANFARE)
        val gifts = listOf(B.TORCH to 8, I.BREAD to 4, I.HEAL_DRAUGHT to 2, I.HEARTH_TOKEN to 1, I.SILVER to 25)
        g.dialog = Dialog("Glim", (if (g.hasHome && g.buildings.isNotEmpty() && g.npcs.isNotEmpty()) "\"Well, you've got a fire and a roof, and somebody to share them with. That's further than most people get." else "\"Well, that's everything I know.") + "\n\nFrom here it's yours. The orange card on the left always has the next thing in it, and its blue button will show you how. When you've settled in, there's a stair under the mossy pillars that nobody's gone down in a long time.\n\nI'll be in the Hearth. I like it there.\"" + (if (first) "\n\nIt's left you a few things: ${gifts.joinToString(", ") { I.many(it.second, it.first) }}." else ""),
            listOf("Thank you, Glim" to { q: Game -> q.dialog = null; if (first) { for ((i, n) in gifts) q.give(i, n); q.gainXp(25) }; seen = false; q.say("The spark drops into the fire, and the fire looks pleased about it.") }), 0xFFFFD27AL)
    }

    // ------------------------------------------------------------------ those who help with the teaching
    /** Someone out for a walk, when nobody camped near enough to come. */
    private fun visitor() {
        for (k in 0 until 24) { val a = g.rnd.nextFloat() * 6.283f; val d = 15f + g.rnd.nextFloat() * 6f; val x = g.player.x + cos(a) * d; val z = g.player.z + sin(a) * d; val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (!g.world.ready(bx, bz) || g.world.waterY(bx, bz) > 0 || !Sense.ground(g.world, x, z)) continue
            val m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(bx, bz) + 1f, z); m.npc = Npcs.make(g.rnd).also { it.wantN = 0 }; m.homeX = g.player.x; m.homeZ = g.player.z; g.mobs.add(m); guest = m; g.sound(Sfx.CHIME); return }
    }
    /** A thing of smoke in the shape of a Hollow. It comes at you, and it can't do any harm. */
    private fun smoke() {
        for (k in 0 until 24) { val a = if (k < 8) g.camYaw + (if (k % 2 == 0) 1 else -1) * k * 0.13f else g.rnd.nextFloat() * 6.283f; val d = 5f + g.rnd.nextFloat() * 5f; val x = g.player.x + cos(a) * d; val z = g.player.z + sin(a) * d; val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (!g.world.ready(bx, bz) || g.world.waterY(bx, bz) > 0 || !Sense.ground(g.world, x, z)) continue
            val y = g.world.surfaceY(bx, bz) + 1f; if (abs(y - g.player.y) > 3f) continue
            val m = Mob(MobType.HOLLOW, x, y, z); m.hp = 14; m.maxHp = 14; m.raider = true; m.quarry = SMOKE; g.mobs.add(m); foe = m; g.sound(Sfx.HOLLOW, x, z)
            for (i in 0 until 26) g.particles.add(Particle(x + g.rnd.nextFloat() * 1.2f - 0.6f, y + g.rnd.nextFloat() * 1.9f, z + g.rnd.nextFloat() * 1.2f - 0.6f, 0f, 0.7f, 0f, 1.1f, 0xFFB8A8D8.toInt(), 0.12f, -0.4f)); return }
    }

    // ------------------------------------------------------------------ what it notices
    fun talkedTo(m: Mob) { if (m.type == MobType.SURVIVOR) talked = true }
    fun eaten() { ate = true }
    fun rolled() { rolled = true }
    /** How fast the day goes by: not at all, late in the afternoon, for somebody who hasn't got a roof yet. */
    fun sun(): Float = if (calm && g.time > 0.33f && g.time < 0.5f && held < PATIENCE) 0f else 1f
    private fun open() = ui != "PLAY"
    private fun wait() = g.worlds.away || g.space.active || g.deep.active || g.underground || g.aloft || g.rail.riding || g.sea.layer > 0 || g.dead

    /** Every frame, whether or not the world is moving: pages stop the world, and half the lessons are about pages. */
    fun think(dt: Float) {
        if (ask > 0f && g.started) { ask -= dt; if (ask <= 0f) { ask = 0f; invite() } }
        if (!on) return
        t += dt; val p = g.player
        if (wait()) { card = null; seen = false; begun = false; return }
        val l = list.getOrNull(at) ?: return finish()
        if (!begun) { begun = true; age = 0f; base.clear(); lastYaw = g.camYaw; lx = p.x; lz = p.z; opened = false; l.begin(this) }
        if (!g.paused) { age += dt; if (g.time > 0.33f && g.time < 0.5f) held += dt; walked += sqrt(g.dist2(p.x, p.z, lx, lz)).let { if (it < 3f) it else 0f }; lx = p.x; lz = p.z; if (g.input.jump) jumped = true
            var d = g.camYaw - lastYaw; while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat(); turned += abs(d); lastYaw = g.camYaw }
        if (ui in l.pages && ui != "DIALOG") opened = true
        foe?.let { if (!it.dead) g.graceT = max(g.graceT, 0.6f) }
        if (praiseT > 0f) { praiseT -= dt; if (praiseT <= 0f) { praise = null; at++; begun = false; tidy(); lookT = 0f; card = null; if (at >= list.size) finish() else settle(); if (on) think(0f); return } }
        lookT -= dt
        if (praise == null && (lookT <= 0f || card == null)) { lookT = 0.12f
            if (l.done(this)) { praise = l.well; praiseT = 1.6f + l.well.length * 0.028f; g.sound(Sfx.OK); burst(); card = Card(at + 1, list.size, l.title, View(l.well), l.well) }
            else { val v = if (open() && ui !in l.pages) (if (ui == "DIALOG" || ui == "READ" || ui == "PUZZLE") null else View("Tap Close when you've finished here, and we'll go on.", "close")) else l.view(this)
                card = v?.let { Card(at + 1, list.size, l.title, it, null) } } }
        if (!g.paused) fly(dt)
    }
    private fun burst() { for (i in 0 until 18) g.particles.add(Particle(x, y, z, g.rnd.nextFloat() * 3f - 1.5f, g.rnd.nextFloat() * 2.4f, g.rnd.nextFloat() * 3f - 1.5f, 0.8f, 0xFFFFD27A.toInt(), 0.07f, 2.5f, true)) }
    /** It keeps you company at your shoulder, and goes ahead to whatever it's talking about. */
    private fun fly(dt: Float) {
        val p = g.player; val a = card?.view?.at?.takeIf { praise == null && g.dist2(it[0], it[2], p.x, p.z) < 60f * 60f }
        val s = g.camYaw + 0.75f; val tx = a?.get(0) ?: (p.x + cos(s) * 1.5f); val ty = (a?.get(1) ?: (p.y + 1.75f)) + 0.13f * sin(t * 2.3f); val tz = a?.get(2) ?: (p.z + sin(s) * 1.5f)
        if (!seen || g.dist2(x, z, p.x, p.z) > 70f * 70f) { seen = true; x = p.x + cos(s) * 1.5f; y = p.y + 1.7f; z = p.z + sin(s) * 1.5f }
        val k = (dt * 3.2f).coerceAtMost(1f); x += (tx - x) * k; y += (ty - y) * k; z += (tz - z) * k
        sparkT -= dt; if (sparkT <= 0f) { sparkT = 0.14f; g.particles.add(Particle(x, y, z, g.rnd.nextFloat() * 0.5f - 0.25f, -0.25f, g.rnd.nextFloat() * 0.5f - 0.25f, 0.8f, 0xFFFFC860.toInt(), 0.045f, 0.3f, true))
            // a thread of sparks going up over what it means, so you can find it from across a field
            if (a != null) g.particles.add(Particle(a[0] + g.rnd.nextFloat() * 0.3f - 0.15f, a[1] + 0.4f, a[2] + g.rnd.nextFloat() * 0.3f - 0.15f, 0f, 2.6f, 0f, 1.5f, 0xFFFFE8A0.toInt(), 0.06f, -0.2f, true)) }
        if (g.isNight || g.underground) g.glows.add(Glow(x, y, z, 0.12f, 1f, 0.78f, 0.36f, 6f))
    }
    /** Which way to turn to see what it's talking about: how far round, in radians, or null when you're already facing it. */
    fun off(): Float? { val a = card?.takeIf { it.praise == null }?.view?.at ?: return null; val p = g.player; if (g.dist2(a[0], a[2], p.x, p.z) < 4f) return null; var d = atan2(a[2] - p.z, a[0] - p.x) - g.camYaw; while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat(); return if (abs(d) > 0.86f) d else null }
    fun away(): Int = card?.view?.at?.let { sqrt(g.dist2(it[0], it[2], g.player.x, g.player.z)).toInt() } ?: 0

    // ------------------------------------------------------------------ kept
    fun write(o: DataOutputStream) { o.writeInt(1); o.writeInt(state); o.writeUTF(list.getOrNull(if (praise != null) at + 1 else at)?.key ?: ""); o.writeFloat(held); o.writeBoolean(ask > 0f) }
    fun read(i: DataInputStream) { i.readInt(); state = i.readInt(); val k = i.readUTF(); at = list.indexOfFirst { it.key == k }.let { if (it >= 0) it else if (state == DONE || k.isEmpty() && state == ON) list.size else 0 }; held = i.readFloat(); if (i.readBoolean()) ask = 1.4f; begun = false }
    // for looking over: where the lessons have got to, and what there are
    val step get() = at; val count get() = list.size; val key get() = list.getOrNull(at)?.key; val titles get() = list.map { it.title }
}
