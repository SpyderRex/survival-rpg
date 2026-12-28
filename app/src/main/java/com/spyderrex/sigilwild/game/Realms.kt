package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.Sanctum
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Another power in the land: a capital, a ruler, soldiers in its colors, and opinions about you. */
class Realm(val id: Int, val name: String, val short: String, val ruler: String, val color: Long, val seat: String, val start: Int, val likes: Int, val about: String, val hello: String, val threat: String) {
    /** How they feel about you, -100 to 100; how strong they are; and how the war's going, if there is one (100: you've won it). */
    @Volatile var mood = start; @Volatile var might = 45 + id * 12; @Volatile var score = 0
    @Volatile var met = false; @Volatile var trade = false; @Volatile var ally = false; @Volatile var war = false; @Volatile var joined = false
    var gift = -9; var calm = 0; var since = 0; var x = 0; var z = 0; val placed get() = x != 0 || z != 0
    var town: Town? = null; val todo = java.util.ArrayDeque<Plan>()
    val key get() = 9_000_000_000L + id
    val word get() = when { joined -> "part of your realm"; war -> "at war with you"; ally -> "your allies"; mood >= 45 -> "good friends"; mood >= 15 -> "friendly"; mood > -15 -> "polite, for now"; mood > -45 -> "cold"; else -> "hostile" }
}
/** One of the Great Beasts, and where it sleeps. */
class Beast(val id: Int, val type: MobType, val name: String, val need: Int, val about: String, val warn: String) { @Volatile var x = 0; @Volatile var z = 0; @Volatile var known = false; @Volatile var fallen = 0; @Volatile var back = 0; val placed get() = x != 0 || z != 0 }

/** A battle, while it lasts: how many are still to come on each side, and what happens after. */
class Field(val title: String, val x: Float, val z: Float, val color: Long, var foes: Int, var allies: Int, val level: Int, val siege: Boolean, val boss: Mob?, val kinds: List<MobType>, var done: (Boolean) -> Unit = {}) { var t = 0f; var gone = 0f; var lost = 0; var sum = 0; var idle = 0f; var stale = 0; val dir = FloatArray(2)
    /** Whose soldiers they are, if they're from another world; or what sort of creature, if they aren't anybody's (and then, who's come to help). */
    var race: Race? = null; var genome: Genome? = null }

/**
 * The other powers of the land, the Great Beasts, and the battles that come of both. Wars only begin once you've met somebody and
 * been given a day's warning, and a switch in the Journal keeps them from starting at all.
 */
class Realms(private val g: Game) {
    val all = listOf(
        Realm(0, "The Sunward League", "the League", "Speaker Amadi", 0xD8A030L, "Goldenmere", 20, I.SILVER, "Merchants, mostly, and the children of merchants. They'd rather count than fight, and they're very good at counting.", "\"We've heard of your town. Everyone who comes through has shoes. We take that as a sign.\"", "\"This gives me no pleasure. It gives my accountants a great deal.\""),
        Realm(1, "The Veiled Court", "the Court", "Lady Ysolde", 0x7A4AA8L, "Hushwater", 5, I.GLIMMER, "Scholars and seers behind gray curtains. They answer every question with a better one.", "\"You needn't tell us who you are. We know who you are. We wondered whether you did.\"", "\"The cards were laid out this morning. I'm sorry. I did shuffle them twice.\""),
        Realm(2, "The Iron Compact", "the Compact", "Marshal Voss", 0x4A6E9AL, "Hammerfast", -5, I.IRON, "Smiths and soldiers, bound by an oath nobody will let you read. They respect one thing, and it isn't flowers.", "\"So you're the one who's been building. Good walls. A bit low.\"", "\"You had fair warning. You're having it now.\""),
        Realm(3, "The Ashen Crown", "the Crown", "King Morrow", 0x8A2A2AL, "Cindergate", -35, I.AETHER, "A king who lost his country to the Loom, and means to have somebody else's.", "\"I had a city once, as fine as yours. I find I've started thinking of yours as mine.\"", "\"Open your gates, and we'll be civil about it. No? I hoped you'd say no.\""))
    val beasts = listOf(
        Beast(0, MobType.THUNDERHORN, "Thunderhorn", 4, "It's been running since before there were roads, and it doesn't turn for anything. Get it to run into something harder than it is.", "The ground is shaking in even steps."),
        Beast(1, MobType.BROODMOTHER, "The Broodmother", 6, "Eight legs, each as long as a street, and more children than she can name. She leaps.", "There's silk between the trees, and the trees are leaning."),
        Beast(2, MobType.ASHWYRM, "The Ashwyrm", 8, "It burned a country and has been asleep on what was left. It lands when it's tired. That's your chance, and it's a short one.", "Every bird has stopped at once."),
        Beast(3, MobType.COLOSSUS, "The Walking Hill", 10, "A hill that got up. There are still trees on it. Bring everybody.", "One of the hills on the horizon isn't where it was yesterday."),
        Beast(4, MobType.SANDMAW, "The Sandmaw", 12, "Nobody has seen all of it. It comes up under whatever is walking, and it's not particular. Move when the ground marks, and hit it before it goes back down.", "The well has gone dry overnight, and there's a furrow in the field as wide as a barn."),
        Beast(5, MobType.GALLOWROOT, "Gallowroot", 14, "The oldest tree in the wood, and it isn't in the wood any more. It mends as fast as you cut it, unless it's burning.", "The forest has moved a little closer to the road."),
        Beast(6, MobType.WINTER, "Mother Winter", 16, "She's tall, and quite polite, and nothing near her is alive. Dress warmly. Jump when she breathes out.", "There's frost on the inside of the windows, and it's in the shape of a hand."))
    /** Whether anyone is allowed to pick a fight with you. */
    var peril: Boolean get() = g.stat("peril_off") == 0; set(v) { g.stats["peril_off"] = if (v) 0 else 1; g.saveRequested = true }
    private val r get() = g.rnd
    @Volatile var field: Field? = null

    // ------------------------------------------------------------------ how strong you are
    private fun men(l: List<Npc>) = l.count { g.army.of(it) != null }
    /** Everyone of yours who's been taught which end to hold. */
    fun soldiers() = men(g.npcs) + g.towns.others.sumOf { men(it.npcs) }
    private fun strength(l: List<Npc>) = l.sumOf { n -> if (g.army.of(n) == null) 0.0 else 6.0 + g.army.power(n) * 0.55 + g.army.guard(n) * 0.25 }.toInt()
    fun mine() = strength(g.npcs) + g.towns.others.sumOf { strength(it.npcs) } + g.level * 2
    private fun friends() = all.filter { it.met && !it.war && !it.joined && (it.ally || it.mood >= 45) }
    /** Who'd come if you sent for them: your own soldiers, and a company from each good friend. */
    fun muster(): Int = min(14, soldiers()) + g.stars.free * 2 + friends().sumOf { if (it.ally) 6 else 3 as Int }
    val called get() = g.stat("banners") >= g.day
    fun call() { g.stats["banners"] = g.day + 1; g.sound(Sfx.DRUMS); g.sound(Sfx.FANFARE); g.say("Riders go out to every town. Until tomorrow night, ${muster()} fighters will come wherever you call them to stand."); g.saveRequested = true }

    // ------------------------------------------------------------------ where they live
    private var tick = 5f; private var spot = 0
    private fun flat(x: Int, z: Int, wide: Int, most: Int): Boolean {
        val gen = g.world.gen; val y = gen.height(x, z); if (y <= 33 || gen.waterLevel(x, z) > 0 || gen.grottos.hill(x, z, wide + 8f) || Sanctum.near(g.seed, x, z) != null || Dungeon.at(g.seed, x, z, gen) != null) return false
        var bad = 0; for (dz in -wide..wide step 8) for (dx in -wide..wide step 8) { val q = gen.height(x + dx, z + dz); if (abs(q - y) > 4 || gen.waterLevel(x + dx, z + dz) > 0) bad++ }; if (bad > most) return false
        fun d(a: Float, b: Float) = g.dist2(a, b, x.toFloat(), z.toFloat())
        return !(g.hasHome && d(g.homeX.toFloat(), g.homeZ.toFloat()) < 330f * 330f) && g.towns.others.none { d(it.cx, it.cz) < 300f * 300f } && g.towns.free.values.none { d(it.town.cx, it.town.cz) < 190f * 190f } && all.none { it.placed && d(it.x.toFloat(), it.z.toFloat()) < 300f * 300f }
    }
    /** Finds one of them a place in the world, a little at a time. Always where nothing of yours stands. */
    private fun settle(): Boolean {
        val hx = g.towns.main()?.cx ?: return false; val hz = g.towns.main()!!.cz; val a0 = (g.homeSeed % 628) / 100f
        all.firstOrNull { !it.placed }?.let { q -> val k = spot++; val a = a0 + q.id * 1.571f + (k % 9 - 4) * 0.13f; val d = 620f + k * 14f; val x = (hx + cos(a) * d).roundToInt(); val z = (hz + sin(a) * d).roundToInt(); if (flat(x, z, 24, 8)) { q.x = x; q.z = z; spot = 0 }; return true }
        beasts.firstOrNull { !it.placed }?.let { b -> val k = spot++; val a = a0 + 0.785f + b.id * 1.571f + (k % 9 - 4) * 0.12f; val d = 380f + b.id * 110f + k * 9f; val x = (hx + cos(a) * d).roundToInt(); val z = (hz + sin(a) * d).roundToInt(); if (flat(x, z, 16, if (k > 30) 14 else 8)) { b.x = x; b.z = z; spot = 0 }; return true }
        return false
    }
    fun step(dt: Float) {
        field?.let { fight(it, dt) }; if (gateT > 0f && field == null) gateT -= dt
        tick -= dt; if (tick > 0f) return; tick = 0.7f
        if (g.worlds.away || g.deep.active || g.space.active || !g.started) return
        if (g.stat("town_level") >= 2 && settle()) { tick = 0.15f; return }
        val p = g.player
        for (q in all) { if (!q.placed || q.joined) continue; val d = g.dist2(q.x.toFloat(), q.z.toFloat(), p.x, p.z); if (d > 200f * 200f) continue
            if (q.town == null) { found(q); tick = 0.12f; return }; if (q.todo.isNotEmpty()) { g.towns.raiseFor(q.town!!, q.todo.poll()!!); tick = 0.12f; return }
            if (d < 60f * 60f && !g.underground) street(q, d) }
        if (field == null && !g.underground && !g.aloft && !g.dead) for (b in beasts) if (b.placed && b.back <= g.day && g.dist2(b.x.toFloat(), b.z.toFloat(), p.x, p.z) < 42f * 42f && g.dialog == null) { wake(b); break }
        march()
    }
    private fun found(q: Realm) {
        val y = if (g.world.ready(q.x, q.z)) g.world.surfaceY(q.x, q.z) else g.world.gen.height(q.x, q.z); val t = Town(q.x, y + 1, q.z); t.name = q.seat; t.style = Style.at(g, q.x, q.z); t.camp = g.campLevels.size; t.best = 4; t.level = 4; t.radius = 90f
        val rr = kotlin.random.Random(g.homeSeed * 31 + q.id); repeat(9) { k -> val n = Npcs.make(rr); val e = if (k == 0) Npc(q.ruler, Trade.GUARD, 5000 + q.id * 77, 0, 0) else n; e.hutBuilt = true; e.town = q.key; if (k in 1..3) e.trade = Trade.GUARD; t.npcs += e }; t.pop = 40
        g.folk.lay(q.x, y + 1, q.z, B.HEARTH); q.town = t
        q.todo += listOf(Plan.TOWNHALL, Plan.WATCHTOWER, Plan.HOUSE, Plan.TAVERN, Plan.WATCHTOWER, Plan.HOUSE, Plan.MARKET, Plan.ARMORY, Plan.WATCHTOWER, Plan.HOUSE, if (q.id == 1) Plan.ACADEMY else if (q.id == 2) Plan.FORGEHALL else if (q.id == 0) Plan.SHOP else Plan.SPIRE, Plan.WATCHTOWER, Plan.HOUSE, Plan.TALLHOUSE, Plan.SHRINE, Plan.LAMP, Plan.LAMP, Plan.LAMP, Plan.LAMP)
    }
    /** Its people, going about their business; or its gates, shut. */
    private fun street(q: Realm, d: Float) {
        val t = q.town!!; if (!q.met) { q.met = true; g.bump("realms_met"); g.gainXp(20); g.sound(Sfx.FANFARE); g.say("${q.seat}, seat of ${q.name}."); g.tip("realm2", "You've found another power in the land. Talk to anyone here to speak with ${q.ruler}. Gifts and trade make friends; the Realms page in the Journal keeps track of how everybody feels.") }
        if (q.war) { if (field == null && d < 48f * 48f && g.dialog == null && !g.aloft && !g.dead && gateT <= 0f) { gateT = 20f; gates(q) }; return }
        if (field != null) return
        for (n in t.npcs) if (g.mobs.none { it.npc === n && !it.dead }) { val a = (n.look % 628) / 100f; val rr = 3f + n.look % 7; val x = t.cx + cos(a) * rr; val z = t.cz + sin(a) * rr; if (!g.world.ready(floor(x).toInt(), floor(z).toInt())) continue
            val m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = n; it.homeX = t.cx; it.homeZ = t.cz; it.coat = q.color; it.helm = n.trade == Trade.GUARD }; if (!Sense.ground(g.world, x, z)) { val s = Sense.dry(g.world, m, x, m.y, z); m.x = s[0]; m.y = s[1]; m.z = s[2] }; g.mobs.add(m) }
        for (m in g.mobs) { if (m.npc?.town != q.key || m.dead) continue; m.hp = m.maxHp; if (r.nextFloat() < 0.12f) for (k in 0 until 5) { val a = r.nextFloat() * 6.283f; val b = t.buildings.randomOrNull(r); val o = if (b != null && r.nextFloat() < 0.5f && b.plan.housing == 0) floatArrayOf(b.cx + cos(a) * 6f, b.cz + sin(a) * 6f) else floatArrayOf(t.cx + cos(a) * (3f + r.nextFloat() * 14f), t.cz + sin(a) * (3f + r.nextFloat() * 14f)); if (Sense.ground(g.world, o[0], o[1])) { m.goalX = o[0]; m.goalZ = o[1]; m.goalR = 1.6f; m.hasGoal = true; break } } }
    }
    private var gateT = 0f
    fun of(key: Long) = all.firstOrNull { it.key == key }
    fun safe(x: Float, z: Float) = all.any { it.town != null && g.dist2(it.x.toFloat(), it.z.toFloat(), x, z) < 60f * 60f }
    fun buildings(): List<Building> = all.flatMap { it.town?.buildings ?: emptyList() }

    // ------------------------------------------------------------------ talking
    fun feel(q: Realm, by: Int) { val was = q.word; q.mood = (q.mood + by).coerceIn(-100, 100); if (q.ally && q.mood < 30) { q.ally = false; g.say("${q.name} will not call you an ally any more.") }; if (q.word != was && q.met) g.say("${q.name}: ${q.word}.") }
    fun talk(m: Mob, n: Npc) { val q = of(n.town) ?: return; audience(q, if (n.name == q.ruler) null else n.first) }
    fun audience(q: Realm, by: String?) {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val rich = g.craftHave(I.SILVER)
        if (!q.war) {
            o += (if (q.gift == g.day) "(They've had a gift from you today)" else if (rich < 100) "(A gift would take 100 silver)" else "Give a gift: 100 silver") to { _: Game -> gift(q); audience(q, by) }
            if (q.likes != I.SILVER) o += (if (q.gift == g.day || g.craftHave(q.likes) < 5) "(They're fond of ${I.name(q.likes)}: bring 5)" else "Give 5 ${I.name(q.likes)}") to { _: Game -> if (q.gift != g.day && g.craftHave(q.likes) >= 5) { g.takeForCraft(q.likes, 5); q.gift = g.day; feel(q, 16); g.sound(Sfx.CHIME) }; audience(q, by) }
            o += (if (q.trade) "✓ You trade with them" else if (q.mood < 10) "(Trade: they'd have to like you better)" else "Let's trade") to { _: Game -> trade(q); audience(q, by) }
            o += (if (q.ally) "✓ You're allies" else if (q.mood < 55) "(An alliance: they'd have to trust you)" else "Stand with us, and we'll stand with you") to { _: Game -> ally(q); audience(q, by) }
            o += "What are you people like?" to { _: Game -> g.dialog = Dialog(q.name, "${q.about}\n\nThey can field about ${q.might / 4} soldiers. You have ${soldiers()}.", listOf("Back" to { _: Game -> audience(q, by) }), 0xFF000000 or q.color) }
        }
        o += "Farewell" to { z: Game -> z.dialog = null }
        g.dialog = Dialog(if (by == null) q.ruler else "$by, of ${q.seat}", (if (by == null) q.hello else "\"You'll want ${q.ruler}. I'll see you're announced. Wipe your feet.\"\n\n${q.hello}") + "\n\n(${q.name}: ${q.word}, ${q.mood} of 100.)", o, 0xFF000000 or q.color)
    }
    fun gift(q: Realm) { if (q.gift == g.day || q.war) return; if (g.craftHave(I.SILVER) < 100) { g.say("A gift worth sending is 100 silver."); return }; g.takeForCraft(I.SILVER, 100); q.gift = g.day; feel(q, if (q.likes == I.SILVER) 16 else 10); g.sound(Sfx.COINS) }
    fun trade(q: Realm) { if (q.trade || q.war) return; if (q.mood < 10) { g.say("They'd have to like you better first."); return }; q.trade = true; feel(q, 5); g.bump("pacts"); g.sound(Sfx.COINS); g.say("You and ${q.name} are trading. It's worth silver every day, and friendship slowly."); g.kin.tell("A trade pact with ${q.name}.") }
    fun ally(q: Realm) { if (q.ally || q.war) return; if (q.mood < 55) { g.say("They'd have to trust you more first."); return }; q.ally = true; feel(q, 5); g.bump("alliances"); g.sound(Sfx.VICTORY); g.say("${q.name} will stand with you. If you call the banners, they'll come."); g.kin.tell("You and ${q.name} are allies.") }
    fun askWar(q: Realm) { g.dialog = Dialog("War with ${q.name}?", "They have about ${q.might / 4} soldiers. You have ${soldiers()}, and ${friends().size} ${if (friends().size == 1) "friend" else "friends"} who'd come.\n\nTrade stops. They'll march on your towns, always with a day's warning, and you can march on ${q.seat}. Their friends won't thank you for it.", listOf("Declare war" to { z: Game -> z.dialog = null; war(q, true) }, "Think again" to { z: Game -> z.dialog = null }), 0xFFFF7A6A) }
    fun war(q: Realm, mine: Boolean) { if (q.war || q.joined) return; q.war = true; q.trade = false; q.ally = false; q.score = 0; q.since = g.day; q.calm = g.day + 2; q.mood = min(q.mood, -50); q.met = true; for (o in all) if (o !== q && o.met && mine) feel(o, if (o.id == 2) 4 else -8); g.mobs.removeAll { it.npc?.town == q.key }; g.sound(Sfx.DRUMS); g.kin.tell(if (mine) "You're at war with ${q.name}." else "${q.name} has declared war on you."); g.saveRequested = true; if (mine) g.say("You are at war with ${q.name}.") }
    /** What peace would cost: less if you're winning, nothing if you've won. */
    fun price(q: Realm) = max(0, 300 - q.score * 6)
    fun peace(q: Realm) { if (!q.war) return; val c = price(q); if (g.craftHave(I.SILVER) < c) { g.say("They want $c silver before they'll put it in writing."); return }; if (c > 0) g.takeForCraft(I.SILVER, c); end(q, -10); g.say("Peace with ${q.name}. Everybody signs, and nobody shakes hands.") }
    private fun end(q: Realm, mood: Int) { q.war = false; q.score = 0; q.mood = mood; q.calm = g.day + 8; plan = plan?.takeIf { it.who !== q }; g.kin.tell("Peace with ${q.name}."); g.sound(Sfx.QUEST); g.saveRequested = true }

    // ------------------------------------------------------------------ news, at the fire
    private val letters = java.util.ArrayDeque<Dialog>()
    fun news(): Dialog? = letters.poll()
    private fun col(q: Realm) = 0xFF000000 or q.color
    private fun envoy(q: Realm) {
        q.met = true; g.bump("realms_met")
        letters += Dialog("An envoy", "Somebody in good boots is standing in the road, being looked at by a goat. They're wearing the colors of ${q.name}, and they bow as if they'd practiced it on the way.\n\n${q.hello}\n\n\"${q.ruler} sends greetings, from ${q.seat}. We'd like to know what sort of neighbor you mean to be.\"\n\n(${q.about})",
            listOf("A good one. Take this home with you (100 silver)" to { z: Game -> z.dialog = null; if (g.craftHave(I.SILVER) >= 100) gift(q) else { g.say("You haven't 100 silver to send. They say it's the thought, and go home to report that it was the thought."); feel(q, 3) } }, "You're welcome here" to { z: Game -> z.dialog = null; feel(q, 5) }, "Mind your own business" to { z: Game -> z.dialog = null; feel(q, if (q.id == 2) -4 else -14) }), col(q))
        g.tip("realms", "There are other powers in the land, and one has sent word. The Realms page in the Journal shows how each of them feels about you, and what you can do about it. If you'd rather nobody ever started a war with you, there's a switch for that on the same page.")
    }
    /** They've had enough, and somebody's standing outside with a white flag until you see them. */
    private fun beaten(q: Realm) { if (letters.none { it.title == "They've had enough" }) letters += Dialog("They've had enough", "A white flag, and under it somebody you've only seen from the other side of a field.\n\n\"${q.ruler} asks for terms.\"", terms(q), col(q), true) }
    /** The same, from the Journal. */
    fun settleUp(q: Realm) { if (q.war && q.score >= 100) g.dialog = Dialog("They've had enough", "\"${q.ruler} asks for terms.\"", terms(q), col(q)) }
    fun dawn() {
        if (g.worlds.away || !g.hasHome) return; for (q in all) if (q.war && q.score >= 100) beaten(q); val lvl = g.stat("town_level"); if (lvl < 3 || all.any { !it.placed }) return
        val open = all.filter { !it.joined }
        // one new face every few days
        if (g.day % 3 == 0 || g.stat("realms_met") == 0) open.filter { !it.met }.minByOrNull { it.id }?.let { if (letters.isEmpty()) envoy(it) }
        for (q in open) { if (!q.met) continue; q.might = min(420, q.might + 1 + r.nextInt(3))
            if (q.trade) { val s = 25 + lvl * 8; g.stockpile.add(I.SILVER, s); if (q.mood < 60 && g.day % 2 == 0) q.mood++ } else if (!q.war && g.day % 3 == 0) q.mood += if (q.mood > q.start) -1 else if (q.mood < q.start) 1 else 0 }
        // they have quarrels of their own
        if (r.nextFloat() < 0.1f) { val two = open.filter { it.met }.shuffled(r).take(2); if (two.size == 2) { val (a, b) = two; val win = if (r.nextInt(a.might + b.might) < a.might) a else b; val lose = if (win === a) b else a; lose.might = max(30, lose.might - 12); win.might += 4; val s = "${win.name} and ${lose.name} have fought over ${listOf("a bridge", "a salt road", "a well", "an insult nobody will repeat", "a hill with a view")[r.nextInt(5)]}. ${win.short.replaceFirstChar { it.uppercase() }} won."; g.kin.tell(s); g.say(s) } }
        // and sometimes one with you
        val mad = open.firstOrNull { it.met && !it.war && it.mood <= -40 && it.calm <= g.day }
        val still = g.meanwhile.on
        if (mad != null && !still && peril && lvl >= 4 && open.none { it.war } && g.difficulty > 0 && letters.isEmpty()) {
            mad.calm = g.day + 4; val ask = 150 + lvl * 50
            letters += Dialog("A letter from ${mad.ruler}", "It's on good paper, and it's sealed with a thumbprint in soot.\n\n${mad.threat}\n\nHe'd take $ask silver to forget the whole matter.".replace("He'd", if (mad.id == 1) "She'd" else "They'd"), listOf("Send the silver" to { z: Game -> z.dialog = null; if (g.craftHave(I.SILVER) >= ask) { g.takeForCraft(I.SILVER, ask); feel(mad, 25); g.sound(Sfx.COINS) } else { g.say("You haven't that much. The rider writes that down."); feel(mad, -4) } }, "Send back a rude drawing" to { z: Game -> z.dialog = null; if (mad.mood <= -55 || r.nextFloat() < 0.6f) { war(mad, false); g.reading = "WAR\n\n${mad.name} has marched.\n\nIt will be a day or two before anyone sees them. When they come for a town of yours, you'll have a day's warning. Be there, and you'll fight beside your soldiers. If you aren't, they'll do what they can without you.\n\nTrain soldiers at the Armory, and give them your spare gear. When you're ready, go to ${mad.seat} and end it. Or ask for peace: it's all on the Realms page in the Journal." } else feel(mad, -10) }), col(mad)) }
        // a war goes on
        for (q in open) if (q.war && q.score < 100 && plan == null && g.stars.landing == null && q.calm <= g.day && peril && !still) { q.calm = g.day + 4; val t = (g.towns.others.map { it.name to it.key } + (g.townName() to 0L)).random(r); plan = March(q, t.first, t.second, g.day, (q.might / 4).coerceIn(10, 40)); letters += Dialog("A rider", "She's off the horse before it's stopped.\n\n\"${q.name}! ${plan!!.n} of them, on the road to ${t.first}. They'll be there by dusk.\"\n\n(If you're in ${t.first} at dusk, you'll fight beside its soldiers. If you're not, they'll hold it or they won't.)", listOf("We'll be ready" to { z: Game -> z.dialog = null }, "Call the banners" to { z: Game -> z.dialog = null; call() }), col(q)); g.kin.tell("${q.name} is marching on ${t.first}."); g.say("${q.name} is marching on ${t.first}. They'll be there by dusk.") }
        // word of a Beast
        if (r.nextFloat() < 0.22f || lvl >= 4 && beasts.none { it.known }) beasts.filter { it.placed && !it.known }.minByOrNull { it.need }?.let { b -> b.known = true; g.sound(Sfx.ROAR, pitch = 0.5f); val hx = g.towns.main()?.cx ?: g.player.x; val hz = g.towns.main()?.cz ?: g.player.z
            letters += Dialog("Something on the horizon", "${b.warn}\n\nA shepherd comes in without his sheep, and sits down, and asks for something strong.\n\n\"${b.name},\" he says. \"I thought it was a story.\"\n\n${b.about}\n\n(It sleeps ${sqrt(g.dist2(hx, hz, b.x.toFloat(), b.z.toFloat())).toInt()} paces ${g.dirName(b.x - hx, b.z - hz)} of ${g.towns.main()?.name ?: "here"}, and won't stir unless you go to it. You'll want about ${b.need} fighters beside you: call the banners from the Realms page in the Journal.)", listOf("I'll think about it" to { z: Game -> z.dialog = null }), 0xFFFFC070); g.kin.tell("${b.name} has been seen.") }
        for (b in beasts) if (b.fallen > 0 && b.back == g.day) { g.say("${b.warn} ${b.name} is back, and bigger."); g.kin.tell("${b.name} has come back.") }
    }

    // ------------------------------------------------------------------ an army on the road
    private class March(val who: Realm, val name: String, val key: Long, val day: Int, val n: Int)
    private var plan: March? = null
    /** Nobody marches on anybody while you're not there to see it: it all waits. */
    fun holdOff(n: Int) { plan = plan?.let { March(it.who, it.name, it.key, it.day + n, it.n) }; for (q in all) if (q.war || q.calm > g.day) q.calm += n }
    val coming: String? get() = plan?.let { "${it.who.name}: ${it.n} soldiers reach ${it.name} at dusk" }
    private fun march() {
        val m = plan ?: return; if (g.time < 0.68f && g.day == m.day) return; if (field != null) return
        val here = g.hasHome && (if (m.key == 0L) g.townName() == m.name else Game.pack(g.homeX, g.homeY, g.homeZ) == m.key || g.townName() == m.name)
        if (here && g.atCamp() && !g.underground && !g.dead && g.day == m.day) { if (g.dialog != null || g.aloft) return; plan = null; val men = g.npcs.filter { g.army.of(it) != null && !it.following }.size
            val a = r.nextFloat() * 6.283f; begin(Field("${m.who.name} at the gates of ${m.name}", g.homeX + cos(a) * 26f, g.homeZ + sin(a) * 26f, m.who.color, min(44, m.n), friends().sumOf { if (it.ally) 5 else 2 as Int } + (if (called) min(8, soldiers() - men) else 0), g.levelHere() + 1, false, null, listOf(MobType.SOLDIER)) { won -> after(m.who, m.name, won, null) }.also { it.dir[0] = cos(a); it.dir[1] = sin(a) })
            g.say("Drums. ${m.who.name} is here!"); g.sound(Sfx.DRUMS); return }
        // nobody waited for you
        plan = null; val t = g.towns.others.firstOrNull { it.key == m.key || it.name == m.name }; after(m.who, m.name, holds(t, m.n * 5), t)
    }
    /** Does a town keep its gates shut without you? Null: the one you live in. */
    fun holds(t: Town?, theirs: Int): Boolean { val b = t?.buildings ?: g.buildings; val mine = strength(t?.npcs ?: g.npcs) + (t?.pop ?: g.pop()) / 2 + b.count { it.plan == Plan.WATCHTOWER } * 14 + g.stars.guard(b) + g.ships.crews.guns(g.worlds.id) * 18 + (if (g.peoples.knows(com.spyderrex.sigilwild.engine.Art.LIVINGWALL)) 60 else 0) + 12; return r.nextInt(mine + theirs) < mine }
    /** A quarter of whatever's in the stockpile, gone over the hill. */
    fun plunder(t: Town?) { val st = t?.stock ?: g.stockpile; for (i in 0 until st.size) if (st.counts[i] > 3) st.counts[i] -= st.counts[i] / 4 }
    /** There's something worse overhead: everyone puts down what they were holding. */
    fun truce() { plan = null; for (q in all) if (q.met && !q.joined) { q.war = false; q.score = 0; q.mood = max(q.mood, 0) + 5; q.calm = g.day + 12 } }
    private fun after(q: Realm, name: String, won: Boolean, t: Town?) {
        if (won) { q.score = min(100, q.score + 30); q.might = max(25, q.might - 24); val s = 60 + q.might; g.stockpile.add(I.SILVER, s); g.stockpile.add(I.IRON, 8); g.bump("battles_won"); for (o in all) if (o !== q && o.met && !o.war) feel(o, 4); g.say("$name holds! ${q.name} falls back. $s silver of theirs is in the stockpile."); g.kin.tell("$name held against ${q.name}."); g.gainXp(40); g.sound(Sfx.VICTORY) }
        else { q.score = max(-100, q.score - 25); plunder(t); g.say("$name couldn't be held. ${q.name} took what it could carry from the stockpile, and went home. Nobody was killed."); g.kin.tell("${q.name} plundered $name."); g.sound(Sfx.HURT, pitch = 0.6f) }
        g.saveRequested = true
        if (q.war && q.score >= 100) beaten(q)
    }
    private fun terms(q: Realm) = listOf<Pair<String, (Game) -> Unit>>("Go home, and be good neighbors" to { z: Game -> z.dialog = null; end(q, 30); q.trade = true; g.say("They look surprised, and then relieved. ${q.name} will trade with you.") },
        "Pay for what you broke (800 silver)" to { z: Game -> z.dialog = null; end(q, -15); g.stockpile.add(I.SILVER, 800); val (id, m) = Gear.loot(r, 4, 1, 3); g.give(id, 1, false, m); g.say("Eight hundred silver, counted twice, and a sword nobody wanted to hand over.") },
        "${q.seat} is one of my towns now" to { z: Game -> z.dialog = null; join(q) })
    private fun join(q: Realm) {
        end(q, 40); val t = q.town ?: run { found(q); q.town!! }; while (q.todo.isNotEmpty()) g.towns.raiseFor(t, q.todo.poll()!!)
        q.joined = true; g.mobs.removeAll { it.npc?.town == q.key }; for (n in t.npcs) { n.town = 0L; n.recruited = true; n.home = 0L }; repeat(14) { val n = Npcs.make(r); n.recruited = true; n.hutBuilt = true; n.wantN = 0; t.npcs += n }
        g.towns.annex(t); g.bump("realms_joined"); g.bump("towns_joined"); g.gainXp(200); g.sound(Sfx.VICTORY); g.kin.tell("${q.seat} is one of your towns now.")
        g.reading = "${q.seat.uppercase()}\n\n${q.ruler} gives you the keys himself, one at a time, and tells you what each of them is for. It takes most of the afternoon.\n\n\"The third step's loose,\" he says at the end. \"On the hall stairs. I always meant to see to it.\"\n\n${q.seat} is one of your towns now, with everyone in it, and it will grow like the others. It's on the Cities page in your Journal.".let { if (q.id == 1 || q.id == 0) it.replace(" himself", " herself").replace("he says", "she says") else it }
    }

    // ------------------------------------------------------------------ going to them
    private fun gates(q: Realm) {
        val n = (q.might / 4).coerceIn(16, 60); val have = if (called) muster() else g.army.squad().size
        g.dialog = Dialog("The gates of ${q.seat}", "They're shut. There are helmets all along the wall, and nobody under them is talking.\n\nAbout $n soldiers, and a captain. You have $have with you" + (if (!called) ". You could call the banners: ${muster()} would come." else "."), listOf("Sound the attack" to { z: Game -> z.dialog = null; siege(q, n) }) + (if (!called) listOf<Pair<String, (Game) -> Unit>>("Call the banners" to { z: Game -> z.dialog = null; call(); gateT = 0.5f }) else emptyList()) + ("Not today" to { z: Game -> z.dialog = null; g.say("You walk away. Somebody on the wall says something, and somebody else laughs.") }), col(q))
    }
    private fun siege(q: Realm, n: Int) {
        val t = q.town ?: return; val a = atan2(g.player.z - t.cz, g.player.x - t.cx); val x = t.cx + cos(a) * 14f; val z = t.cz + sin(a) * 14f
        val cap = Mob(MobType.SOLDIER, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z, g.levelHere() + 2, champion = true).also { it.side = 2; it.coat = q.color; it.helm = true; it.epithet = "Captain of ${q.seat}"; it.aggro = true }; g.mobs.add(cap)
        begin(Field("The battle of ${q.seat}", t.cx, t.cz, q.color, n, if (called) muster() else 0, g.levelHere() + 1, true, cap, listOf(MobType.SOLDIER)) { won -> if (won) { q.score = 100; q.might = max(25, q.might / 2); g.bump("battles_won"); g.bump("sieges"); for (o in all) if (o !== q && o.met) feel(o, if (o.id == 2) 14 else 4); g.gainXp(120); g.kin.tell("You've taken the field at ${q.seat}."); g.dialog = Dialog("${q.seat} surrenders", "The gate opens from the inside, slowly, because the hinges want oil.\n\n${q.ruler} comes out alone, without a sword.\n\n\"Well,\" they say. \"What happens now is up to you.\"", terms(q), col(q)) } else { q.score = max(-100, q.score - 15); g.say("You fall back from ${q.seat}. It'll still be there tomorrow.") } })
    }
    /** Your army goes, and you don't. */
    fun send(q: Realm) {
        if (!q.war || soldiers() < 4 || g.stat("sent") == g.day) { g.say(if (soldiers() < 4) "You need at least four soldiers to send." else "They're still out."); return }; g.stats["sent"] = g.day; val m = mine() + (if (called) friends().sumOf { if (it.ally) 40 else 18 as Int } else 0); val won = r.nextInt(m + q.might * 2) < m
        if (won) { q.score = min(100, q.score + 25); q.might = max(25, q.might - 20); g.stockpile.add(I.SILVER, 120); g.say("Your soldiers come home singing. They won."); g.kin.tell("Your soldiers beat ${q.name} in the field."); g.gainXp(25); if (q.score >= 100) beaten(q) } else { q.score = max(-100, q.score - 12); g.say("Your soldiers come home quiet. It went the other way."); g.kin.tell("Your soldiers were driven back by ${q.name}.") }
        for (n in g.npcs + g.towns.others.flatMap { it.npcs }) if (g.army.of(n) != null) g.army.learned(n, 2f)
    }

    // ------------------------------------------------------------------ the Great Beasts
    private fun wake(b: Beast) {
        b.known = true; b.back = g.day; val a = atan2(b.z + 0.5f - g.player.z, b.x + 0.5f - g.player.x); val lv = g.levelHere() + 1 + b.fallen * 2; val m = Mob(b.type, b.x + 0.5f, 0f, b.z + 0.5f, lv).also { it.epithet = b.name; it.side = 2; it.aggro = true; it.homeX = b.x + 0.5f; it.homeZ = b.z + 0.5f; it.y = g.world.gen.height(b.x, b.z) + 1f; it.yaw = a + PI.toFloat(); it.skillA = 3f; it.skillB = 5f; it.maxHp = (it.maxHp * (0.55f + g.level * 0.045f) * (1f + b.fallen * 0.3f)).toInt(); it.hp = it.maxHp }
        g.mobs.add(m); val n = if (called) muster() else 0; g.sound(Sfx.ROAR_BIG, m.x, m.z, 0.8f); g.shake = max(g.shake, 0.6f)
        g.say("${b.warn} ${b.name} is awake!"); if (n == 0) g.tip("beast", "A Great Beast! Hurt it enough and it goes down for a moment: that's when to hit it hardest. Roll out of the way when a ! appears above it. Fighters help: call the banners from the Realms page in the Journal, then come back. You can always walk away.")
        begin(Field(b.name, b.x + 0.5f, b.z + 0.5f, 0xFFC070L, 0, n, lv, false, m, emptyList()) { won -> if (won) slain(b, m) else { b.back = g.day + 1; g.mobs.remove(m); g.say("${b.name} loses interest in you, and goes back to sleep.") } })
    }
    private fun slain(b: Beast, m: Mob) {
        g.arcana.find(Where.BEAST, "It was under the skin, just behind the ear, and it's still warm.")
        b.fallen++; b.back = g.day + 14; g.bump("beasts"); g.gainXp(220 + b.need * 25); g.sound(Sfx.VICTORY)
        repeat(2 + b.id / 2) { k -> val (id, mt) = Gear.loot(r, 5, 2, if (k == 0) 4 else 3); g.dropAt(m.x + k - 1f, m.y + 1f, m.z, id, 1, mt) }; g.dropAt(m.x, m.y + 1f, m.z + 1f, I.AETHER, 8 + b.id * 3); g.dropAt(m.x, m.y + 1f, m.z - 1f, I.ECHO, 3 + b.id); g.give(I.SILVER, 300 + b.id * 150)
        for (q in all) if (q.met && !q.war) feel(q, 12); g.kin.tell("${b.name} is dead. You were there.")
        g.reading = "${b.name.uppercase()}\n\nIt takes a long time to finish falling. When it has, nobody says anything, and then somebody laughs, and then everybody does.\n\nBy the time you're home there's a song about it. The song is wrong in several places, and you come out of it very well.\n\n(Every realm that isn't at war with you thinks better of you. In a couple of weeks there'll be another, and it will be bigger.)"
        g.saveRequested = true
    }

    // ------------------------------------------------------------------ the fight itself
    internal fun begin(f: Field) { field = f; if (g.mount != null) g.leaveMount(); if (f.allies > 0) g.tip("field", "Fighters are with you. They'll pick their own targets and keep near you. Anyone who's hurt too badly is carried off, and mends in a few days.") }
    val line: String? get() = this.field?.let { f -> val left = f.foes + g.mobs.count { it.side == 2 && !it.dead && it !== f.boss }; val ours = f.allies + g.mobs.count { it.side == 1 && !it.dead }; val l = listOfNotNull(if (left > 0) "$left to beat" else null, if (ours > 0) "$ours beside you" else null).joinToString("  ·  "); if (f.boss != null && !f.siege) l.ifEmpty { null } else if (l.isEmpty()) f.title else f.title + "\n" + l }
    private fun put(f: Field, side: Int) {
        val p = g.player; var x = 0f; var z = 0f; var ok = false
        for (k in 0 until 14) { val a = if (side == 2) atan2(f.z - p.z, f.x - p.x) + (r.nextFloat() - 0.5f) * 1.6f else g.camYaw + PI.toFloat() + (r.nextFloat() - 0.5f) * 2f; val d = if (side == 2) 13f + r.nextFloat() * 9f else 5f + r.nextFloat() * 5f
            val ox = if (side == 2 && !f.siege) p.x else if (side == 2) f.x + (r.nextFloat() - 0.5f) * 14f else p.x; val oz = if (side == 2 && !f.siege) p.z else if (side == 2) f.z + (r.nextFloat() - 0.5f) * 14f else p.z; val e = if (side == 2 && f.siege) d * 0.4f else d
            x = ox + cos(a) * e; z = oz + sin(a) * e; if (g.world.ready(floor(x).toInt(), floor(z).toInt()) && Sense.ground(g.world, x, z)) { ok = true; break } }
        if (!ok) return; val y = g.foes.ground(x, z); val bx = floor(x).toInt(); val bz = floor(z).toInt(); for (k in 0..1) g.world.get(bx, floor(y).toInt() + k, bz).let { b -> if (b < 0 || B.solid[b]) return }
        if (side == 2) { f.foes--; g.mobs.add(Mob(f.kinds.random(r), x, y, z, f.level).also { it.side = 2; it.coat = f.color; it.helm = true; it.raider = true; it.archer = it.type == MobType.SOLDIER && r.nextFloat() < 0.28f; if (f.genome != null) { it.genome = f.genome; it.epithet = f.genome!!.name } else if (it.type != MobType.DRONE) { it.kin = f.race; f.race?.let { q -> it.epithet = "${q.one} soldier" } }; it.aggro = true; it.goalX = p.x; it.goalZ = p.z; it.hasGoal = true }) }
        else { f.allies--; val q = friends().randomOrNull(r)?.takeIf { !g.worlds.away && r.nextFloat() < 0.4f }; val own = (g.towns.others.flatMap { it.npcs } + g.npcs.filter { !it.following }).filter { n -> g.army.of(n) != null && g.mobs.none { it.npc?.name == n.name } }.randomOrNull(r); val kin = if (g.stars.free > 0 && r.nextFloat() < 0.15f + g.stars.free * 0.06f) g.stars.fronts.filter { g.stars.state(it) == 3 }.mapNotNull { g.stars.race(it) }.randomOrNull(r) else (if (f.genome != null && f.race != null && r.nextFloat() < 0.8f) f.race else if (r.nextFloat() < 0.35f) g.peoples.comrade() else null); val from = if (q == null && kin == null) own else null; val n = Npc(from?.name ?: Npcs.name(r), from?.trade ?: Trade.GUARD, from?.look ?: (r.nextInt(1 shl 20) or (if (kin != null) (kin.ordinal + 1) shl 24 else 0)), 0, 0, false)
            g.mobs.add(Mob(MobType.SURVIVOR, x, y, z).also { it.npc = n; it.side = 1; it.coat = q?.color ?: 0x3E7A4AL; it.helm = true; it.power = 11f + g.level * 1.3f + (if (from != null) g.army.power(from) * 0.8f else (q?.might ?: 60) / 12f); it.hp = 90 + g.level * 6 }) }
    }
    /** Somebody on your side has been hit. */
    fun wound(m: Mob, dmg: Int) { if (m.side != 1 || m.dead) return; m.hp -= dmg; m.hurt = 0.3f; if (m.hp <= 0) { m.dead = true; m.deathT = 0f; field?.let { it.lost++ }; g.pop(m.x, m.y + 2.2f, m.z, "down", 0xFFFF9A8A.toInt()) } }
    private var beat = 0f
    private fun fight(f: Field, dt: Float) {
        f.t += dt; val p = g.player; val foes = g.mobs.filter { it.side == 2 && !it.dead }; val ours = g.mobs.filter { it.side == 1 && !it.dead }
        beat -= dt; if (beat <= 0f) { beat = 0.55f; if (f.foes > 0 && foes.size < 10 && !g.dead) put(f, 2); if (f.allies > 0 && ours.size < 8 && !g.dead && !g.aloft) put(f, 1) }
        for (m in foes) { // each picks whoever's nearest, and you're a little nearer than you are
            if (g.foes.moves(m) && m.pickT > 0f) { m.pickT -= dt } else { m.pickT = 1.2f; val o = ours.minByOrNull { it.distTo(m) }; val od = o?.distTo(m) ?: 1e9f; m.target = if (o != null && (od < m.distTo(p) * 0.85f || g.dead)) o else null }
            val o = m.target; if (o == null || g.foes.moves(m)) { if (o == null && !g.foes.moves(m)) { if (m.distTo(p) < 40f) m.aggro = true; m.goalX = p.x; m.goalZ = p.z }; continue }
            m.aggro = false; m.hasGoal = true; m.goalX = o.x; m.goalZ = o.z; m.goalR = 1.1f + m.halfW; if (m.stun <= 0f && m.allyCd <= 0f && m.distTo(o) < 1.7f + m.halfW) { m.allyCd = 1.2f; m.attackAnim = 1f; wound(o, (m.damage * 0.9f).toInt()) } }
        for ((k, m) in ours.withIndex()) { val e = foes.minByOrNull { it.distTo(m) - (if (it === f.boss) 3f else 0f) }
            if (e != null && e.distTo(m) < 34f) { m.hasGoal = true; m.goalX = e.x; m.goalZ = e.z; m.goalR = if (g.stars.modern && m.id % 2 == 0) 9f else 1.1f + e.halfW; val low = e.y - m.y < 3.2f
                if (low && m.allyCd <= 0f && sqrt(g.dist2(e.x, e.z, m.x, m.z)) < 1.8f + e.halfW) { m.allyCd = 1f; m.attackAnim = 1f; strike(m, e) } else if ((!low || g.stars.modern && m.id % 2 == 0) && m.allyCd <= 0f && m.distTo(e) < 20f) { m.allyCd = 1.8f; m.attackAnim = 1f; val dx = e.x - m.x; val dy = e.y + e.height * 0.5f - m.y - 1.4f; val dz = e.z - m.z; val l = sqrt(dx * dx + dy * dy + dz * dz); g.projectiles.add(Projectile(m.x + dx / l * 0.6f, m.y + 1.5f, m.z + dz / l * 0.6f, dx / l * 28f, dy / l * 28f, dz / l * (if (g.stars.modern) 40f else 28f), (m.power * (if (g.foes.moves(e)) 0.35f else 0.4f)).toInt(), if (g.stars.modern) 0xFF7AE8FF else 0xFFB08A5A, arrow = !g.stars.modern, src = if (g.stars.modern) Projectile.TOWER else -1, gravity = 0f)); g.sound(if (g.stars.modern) Sfx.LASER else Sfx.BOW, m.x, m.z, 1.1f) } }
            else { val a = g.camYaw + PI.toFloat() + (k - ours.size / 2f) * 0.5f; m.goalX = p.x + cos(a) * 3.5f; m.goalZ = p.z + sin(a) * 3.5f; m.goalR = 1.6f; m.hasGoal = m.distTo(p) > 4f }
            if (m.distTo(p) > 48f) { m.dead = true; m.deathT = 0.79f; f.allies++ } }
        // anyone stuck down a hole is helped out of it; and if nobody can get at anybody, they go home
        val sum = foes.sumOf { it.hp } + f.foes * 1000; if (sum != f.sum) { f.sum = sum; f.idle = 0f; f.stale = 0 } else if (!g.dead) f.idle += dt
        if (f.idle > 14f && foes.isNotEmpty()) { f.idle = 0f; if (++f.stale > 4 && f.boss == null) { over(f, true); return }
            for (m in foes) if (!g.foes.moves(m)) { val a = r.nextFloat() * 6.283f; val s = Sense.dry(g.world, m, p.x + cos(a) * 6f, p.y, p.z + sin(a) * 6f); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.settle() } else if (f.stale >= 2 && !m.dead && (m.distTo(p) > m.halfW + 6f || kotlin.math.abs(m.y - p.y) > 5f)) { val a = r.nextFloat() * 6.283f; for (k in 0 until 12) { val b = a + k * 0.5236f; val x = p.x + cos(b) * (m.halfW + 5f); val z = p.z + sin(b) * (m.halfW + 5f); if (!Sense.ground(g.world, x, z)) continue; m.x = x; m.z = z; m.y = g.foes.ground(x, z) + 0.1f; m.vx = 0f; m.vz = 0f; m.settle(); break } } }
        // is it over?
        if (f.foes <= 0 && foes.isEmpty() && (f.boss == null || f.boss.dead)) { over(f, true); return }
        if (f.boss != null && !f.boss.dead && f.boss !in g.mobs) { if (g.dist2(f.boss.x, f.boss.z, p.x, p.z) < 75f * 75f) g.mobs.add(f.boss) }
        val far = g.dist2(p.x, p.z, f.x, f.z) > 85f * 85f || g.dead; f.gone = if (far) f.gone + dt else 0f; if (f.gone > (if (g.dead) 1.5f else 9f)) over(f, false)
    }
    private fun strike(m: Mob, e: Mob) { val d = (m.power * (if (g.foes.moves(e)) 0.4f else 0.5f) * (0.8f + r.nextFloat() * 0.4f) * (if (e.stun > 0f) 1.5f else 1f)).toInt().coerceAtLeast(1); e.hp -= d; e.hurt = 0.25f; if (r.nextFloat() < 0.6f) g.pop(e.x, e.y + min(e.height, 3f) + 0.2f, e.z, "$d", 0xFF9AE08A.toInt()); g.sound(if (g.rnd.nextBoolean()) Sfx.CLANG else Sfx.HIT, e.x, e.z, 0.95f); if (!g.foes.moves(e)) { e.vx += (e.x - m.x) * 1.5f; e.vz += (e.z - m.z) * 1.5f }; if (e.hp <= 0 && !e.dead) g.kill(e) }
    private fun over(f: Field, won: Boolean) {
        field = null; for (m in g.mobs) { if (m.side == 2 && !m.dead && (m !== f.boss || !won)) { m.dead = true; m.deathT = if (won) 0f else 0.79f }; m.target = null }
        // they see you off, and go home
        for (m in g.mobs) if (m.side == 1 && !m.dead) { m.side = 3; m.hasGoal = false; m.attend = 4f; if (won && r.nextFloat() < 0.6f) g.pop(m.x, m.y + 2.2f, m.z, listOf("Ha!", "We did it!", "Did you see that?", "My hat!", "Home!").random(r), 0xFFFFE070.toInt()) }
        if (won) { g.sound(Sfx.VICTORY); g.score.later(1.2f, Sfx.CHEER); if (f.lost > 0) g.say("${f.lost} ${if (f.lost == 1) "fighter was" else "fighters were"} carried off the field. They'll mend."); for (n in g.npcs + g.towns.others.flatMap { it.npcs }) if (g.army.of(n) != null && (called || n.following)) g.army.learned(n, 4f) }
        f.done(won)
    }
    /** You've gone somewhere a battle can't follow. */
    fun quit() { val f = field ?: return; field = null; for (m in g.mobs) if (m.side != 0) { m.dead = true; m.deathT = 0.79f }; f.done(false) }
    /** The ones who came to help, on their way home. */
    fun straggle(m: Mob) { if (m.side == 3 && (m.distTo(g.player) > 26f || r.nextFloat() < 0.004f)) { m.dead = true; m.deathT = 0.79f } }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) {
        o.writeInt(1); o.writeInt(all.size); for (q in all) { for (v in intArrayOf(q.mood, q.might, q.score, q.gift, q.calm, q.since, q.x, q.z)) o.writeInt(v); for (v in booleanArrayOf(q.met, q.trade, q.ally, q.war, q.joined)) o.writeBoolean(v); val t = q.town?.takeIf { !q.joined }; o.writeBoolean(t != null); if (t != null) { o.writeInt(q.todo.size); for (p in q.todo) o.writeUTF(p.name); g.towns.pack(o, t) } }
        o.writeInt(beasts.size); for (b in beasts) { for (v in intArrayOf(b.x, b.z, b.fallen, b.back)) o.writeInt(v); o.writeBoolean(b.known) }
        val p = plan; o.writeBoolean(p != null); if (p != null) { o.writeInt(p.who.id); o.writeUTF(p.name); o.writeLong(p.key); o.writeInt(p.day); o.writeInt(p.n) }
    }
    fun read(i: DataInputStream) {
        i.readInt(); repeat(i.readInt()) { k -> val v = IntArray(8) { i.readInt() }; val f = BooleanArray(5) { i.readBoolean() }; val q = all.getOrNull(k); val has = i.readBoolean(); val todo = ArrayList<Plan>(); var t: Town? = null; if (has) { repeat(i.readInt()) { todo += Plan.valueOf(i.readUTF()) }; t = g.towns.unpack(i) }
            if (q != null) { q.mood = v[0]; q.might = v[1]; q.score = v[2]; q.gift = v[3]; q.calm = v[4]; q.since = v[5]; q.x = v[6]; q.z = v[7]; q.met = f[0]; q.trade = f[1]; q.ally = f[2]; q.war = f[3]; q.joined = f[4]; q.town = t; q.todo.clear(); q.todo += todo } }
        repeat(i.readInt()) { k -> val v = IntArray(4) { i.readInt() }; val kn = i.readBoolean(); beasts.getOrNull(k)?.let { it.x = v[0]; it.z = v[1]; it.fallen = v[2]; it.back = v[3]; it.known = kn } }
        if (i.readBoolean()) { val q = all[i.readInt().coerceIn(0, all.size - 1)]; plan = March(q, i.readUTF(), i.readLong(), i.readInt(), i.readInt()) }
    }
}
