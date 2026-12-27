package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.StarSystem
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** One of the worlds of your own sun. */
class Front(val idx: Int, val quiet: String, val loose: String) { val id = Cosmos.pack(0, 0, 0, idx) }
/** Something on its way down onto a town of yours. */
class Landing(val name: String, val key: Long, val day: Int, val n: Int)
/** Two worlds that aren't speaking, or worse. */
class Quarrel(val a: Race, val b: Race, val day: Int) { var side = -1 }

/**
 * The war for the sky. The Shear has been cutting worlds loose from each other for longer than anyone remembers; now it's come to your
 * own sun. Each world has to be freed twice, once above and once below. Freed worlds join you, a Star Gate ties them together, and
 * after that there's always somebody, somewhere, who could do with a hand.
 */
class StarWar(private val g: Game) {
    val fronts = listOf(
        Front(1, "The lamps on Palemoon have gone out. There were only ever two, and both of them were yours.", "Nobody lives on Palemoon, so nobody cheers. But that night the moon looks a shade brighter, and everyone at home says so without being asked."),
        Front(2, "Rustmoon has stopped answering. The Grumm never say much, but they always say it on time.", "The Grumm come up out of the ground one at a time, and stand, and look at the place where the spire was dark. \"Good,\" says one. From a Grumm it's practically an opera."),
        Front(3, "The Selenai of Glimmermoon used to sing at moonrise. Last night there was only the wind.", "They start singing before the spire has finished cooling. Ixa, wherever she is, will know about it by morning."),
        Front(4, "Thalla has gone dark from pole to pole: every light in that sea, put out in one night.", "Under the water, one after another, the lights come back on. From space it looks like somebody opening their eyes."),
        Front(5, "The Veshi say the ground is only a rumor. Now nobody can reach them to ask about the sky.", "They come out of the cloud in thousands, shouting, and most of what they're shouting is your name, and all of them have it slightly wrong."))
    /** 0 it hasn't reached you yet, 1 the worlds are falling, 2 all of them are free and the flagship has come, 3 it's broken. */
    val stage get() = g.stat("sw_stage")
    /** 0 as it always was, 1 a fleet overhead, 2 the sky's open and the spire still stands, 3 free. */
    fun state(f: Front) = g.stat("sw_${f.idx}")
    private fun set(f: Front, v: Int) { g.stats["sw_${f.idx}"] = v; g.saveRequested = true }
    fun frontAt(id: Long) = fronts.firstOrNull { it.id == id }
    fun name(f: Front) = Cosmos.planet(g.homeSeed, f.id)?.name ?: "a moon"
    fun race(f: Front): Race? = Cosmos.planet(g.homeSeed, f.id)?.race
    val free get() = fronts.count { state(it) == 3 }
    /** Does a Star Gate stand somewhere at home? */
    val gated get() = g.stat("sgate") > 0
    val uneasy get() = stage in 1..2 || landing != null || g.stat("remnants") > 0 || g.realms.all.any { it.war }
    /** Rifles instead of bows, for everyone who'd like one. */
    val modern get() = g.stat("town_level") >= 5 || stage > 0
    @Volatile var landing: Landing? = null; @Volatile var quarrel: Quarrel? = null
    private val letters = java.util.ArrayDeque<Dialog>()
    fun news(): Dialog? = letters.poll()
    private val r get() = g.rnd
    private val ok = "Right" to { z: Game -> z.dialog = null }

    // ------------------------------------------------------------------ who flies with you
    private fun all(): List<Building> = g.buildings + g.towns.others.flatMap { it.buildings }
    /** Fighters who'd come: two from each hangar, one from each free world, and a couple more if the banners are called. */
    fun wing() = min(9, min(4, g.stat("hangars") * 2) + min(3, free) + (if (g.realms.called) 1 else 0) + max(0, g.voyage.tier - 2) * 2 + min(4, g.frontier.fleet[2]) + min(4, g.ships.crews.near(g.frontier.here.key)) + min(3, g.peoples.allies))
    fun wingColor(k: Int): Long { g.peoples.comrade()?.let { if (k % 3 == 2) return if (it == Race.GRUMM) it.trim else it.skin }; val f = fronts.filter { state(it) == 3 && race(it) != null }; val own = min(4, g.stat("hangars") * 2); return if (k < own || f.isEmpty()) 0x5AA8E8L else race(f[(k - own) % f.size])!!.let { if (it == Race.GRUMM) it.trim else it.skin } }
    /** What the guns and the shield are worth to a town when you aren't there. */
    fun guard(b: List<Building>) = b.sumOf { if (!it.done) 0 else when (it.plan) { Plan.TURRET -> 22; Plan.SHIELDSPIRE -> 45; Plan.HANGAR -> 18; else -> 0 } as Int }

    // ------------------------------------------------------------------ what's out there
    fun fleets(sys: StarSystem): List<Armada> {
        val out = ArrayList<Armada>(); g.frontier.raiders(sys)?.let { out += it }; out += g.peoples.fleets(sys)
        if (sys.isHome) {
            for (f in fronts) if (state(f) == 1) out += Armada("b${f.idx}", Armada.BLOCKADE, "The blockade of ${name(f)}", f.id, 4 + f.idx * 2, 1 + f.idx / 2, if (f.idx >= 4) 1 else 0, 0xFF3A6AL, f.idx, if (f.idx >= 4) "A carrier, and everything that came with it." else "Black ships, hanging over it like flies.")
            if (stage == 2) out += Armada("flag", Armada.FLAGSHIP, "The Severance", 0L, 12, 4, 2, 0xFF3A6AL, 6, "The Shear's own flagship, as long as a town, and every black ship that's left.")
            landing?.let { out += Armada("land${it.day}", Armada.LANDING, "The landing fleet", 0L, 7, 3, 0, 0xFF3A6AL, 2 + free, "Barges full of troopers, bound for ${it.name}.") }
            quarrel?.let { q -> if (q.side >= 0) { val e = if (q.side == 0) q.b else q.a; val w = fronts.first { race(it) == e }; out += Armada("q${q.day}", Armada.QUARREL, "The ${e.folk} fleet", w.id, 8, 3, 0, if (e == Race.GRUMM) e.trim else e.skin, 4, "They're very polite about it. Then they start shooting.") } }
        } else if (stage == 3) for (p in sys.planets) if (Noise.hash(p.seed, 41, 7) < 0.4f && g.stat("rem_${p.id}").let { it == 0 || it + 12 <= g.day }) { out += Armada("r${p.id}", Armada.REMNANT, "What's left of the Shear", p.id, 5 + min(9, p.danger), 1 + min(4, p.danger / 2), if (p.danger >= 3) 1 else 0, 0xFF3A6AL, min(12, 3 + p.danger), "They're cutting ${p.name} loose from the rest of the sky."); break }
        return out
    }
    /** A line about a world, for the card you see from space. */
    fun word(id: Long): String? { val f = frontAt(id); if (f == null) return if (id == 0L && landing != null) "Troopers are coming down at dusk" else null; return when (state(f)) { 1 -> "The Shear holds it: a fleet above, a spire below"; 2 -> "The sky is open. The spire still stands"; 3 -> "Free, and tied to home"; else -> null } }
    fun beaten(a: Armada) {
        if (a.kind == Armada.NATION) { g.peoples.beaten(a); return }
        if (a.kind == Armada.RAID) { g.frontier.beaten(); g.space.refresh(); g.saveRequested = true; return }
        when (a.kind) {
            Armada.BLOCKADE -> { val f = fronts.first { it.id == a.near }; set(f, 2); g.space.target = g.space.bodies.firstOrNull { it.planet?.id == f.id }; g.gainXp(60 + f.idx * 15); g.bump("fleets"); g.give(I.SILVER, 60 + f.idx * 30); g.dialog = Dialog("The sky is open", "The last of them goes out like a coal.\n\nBelow, on ${name(f)}, something tall and black is still standing, with a red light at the top. That's what holds the world shut.\n\n\"One down,\" says somebody on the radio. \"Shall we do the other?\"\n\n(Land on ${name(f)}. The spire is on your map there. Bring soldiers if you can: call the banners from the Realms page.)", listOf(ok), 0xFF7AE8FF) }
            Armada.LANDING -> { val n = landing?.name ?: "home"; landing = null; g.gainXp(80); g.bump("fleets"); g.give(I.SILVER, 120); g.give(I.SHEAR_CORE, 2); g.kin.tell("The landing fleet never landed."); g.say("Not one of them gets as far as the air. $n will never know how close it was, until you tell them.") }
            Armada.FLAGSHIP -> { g.stats["sw_stage"] = 3; g.gainXp(600); g.sound(Sfx.VICTORY); g.give(I.SHEAR_CORE, 8); g.give(I.STAR_METAL, 20); g.give(I.SILVER, 2000); val (id, m) = Gear.loot(r, 6, 2, 4); g.give(id, 1, false, m); for (q in Race.entries) like(q, 10); g.kin.tell("The Severance is gone. The Shear is broken."); for (q in g.realms.all) if (q.met && !q.war) g.realms.feel(q, 20)
                g.reading = "THE SEVERANCE\n\nIt comes apart slowly, along a line, as if it had been two things all this time and had only just remembered.\n\nFor a while nobody says anything on any channel. Then the Selenai start to sing, and the Grumm join in, which you wouldn't have thought possible, and somewhere under the sea of Thalla ten thousand lights go on and off in time.\n\nThe Shear thought everything would be tidier apart. You've made a terrible mess of its work.\n\n(The worlds of your own sun are safe, and tied together. Out among the other stars there are worlds still being cut loose: when you jump, look for black ships. There's no end to them, and there's no end to what they leave behind.)" }
            Armada.QUARREL -> { val q = quarrel ?: return; quarrel = null; val (w, l) = if (q.side == 0) q.a to q.b else q.b to q.a; like(w, 15); like(l, -8); g.gainXp(90); g.bump("quarrels"); g.give(I.SILVER, 350); g.give(I.STAR_METAL, 6); g.kin.tell("The ${w.folk} have had the better of the ${l.folk}. You were there."); g.dialog = Dialog("It's settled", "Every one of their pilots got out: you counted the lifeboats.\n\nThe ${w.folk} send silver, and star metal, and a letter so grateful it's hard to follow. The ${l.folk} send a bill for the ships. It's quite a fair one. You decide to frame it.", listOf(ok), 0xFF000000 or w.skin) }
            else -> { g.stats["rem_${a.near}"] = g.day; g.bump("remnants"); g.gainXp(60 + a.lvl * 12); g.give(I.SILVER, 80 + a.lvl * 25); g.give(I.STAR_METAL, 2 + a.lvl / 3); if (r.nextFloat() < 0.5f) { val (id, m) = Gear.loot(r, 5, 1, 2); g.give(id, 1, false, m) }; Cosmos.planet(g.homeSeed, a.near)?.race?.let { like(it, 6) }; g.say("The last black ship folds up small and goes out. ${Cosmos.planet(g.homeSeed, a.near)?.name ?: "That world"} is still tied to the rest of the sky.") }
        }
        if (stage == 1) check(); g.space.refresh(); g.saveRequested = true
    }
    /** Your warships have seen to a fleet by themselves. Everything that follows from it does, and this says what. */
    fun settled(a: Armada): String {
        val s = when (a.kind) {
            Armada.NATION -> g.peoples.routed(a); Armada.RAID -> { g.frontier.routed(); "Everything of yours there is safe, and has sent a cake." }
            Armada.BLOCKADE -> { val f = fronts.first { it.id == a.near }; set(f, 2); "The sky over ${name(f)} is open. The spire's still standing on the ground: land there when you're ready, and finish it." }
            Armada.LANDING -> { val n = landing?.name ?: "home"; landing = null; "The landing fleet never landed. $n is having a quiet evening." }
            Armada.QUARREL -> quarrel?.let { q -> quarrel = null; val (w, l) = if (q.side == 0) q.a to q.b else q.b to q.a; like(w, 12); like(l, -6); g.bump("quarrels"); "The ${w.folk} have sent a letter so grateful it's hard to follow. The ${l.folk} have sent a bill." } ?: ""
            else -> { g.stats["rem_${a.near}"] = g.day; g.bump("remnants"); val p = Cosmos.planet(g.homeSeed, a.near); p?.race?.let { like(it, 5) }; "${p?.name ?: "That world"} is still tied to the rest of the sky." }
        }
        if (stage == 1) check(); g.saveRequested = true; return s
    }
    private fun like(q: Race, by: Int) { g.worlds.standing[q.name] = max(-20, (g.worlds.standing[q.name] ?: 0) + by) }

    // ------------------------------------------------------------------ morning
    private fun begin() {
        g.stats["sw_stage"] = 1; set(fronts[0], 1); set(fronts[1], 1); g.stats["sw_next"] = g.day + 6; g.realms.truce()
        letters += Dialog("The quiet moons", "Everyone's outside, looking up.\n\nThere are three moons, as there always are. But two of them have a kind of hair across them, thin and black, and if you watch for long enough it moves.\n\n\"The Shear,\" says somebody. It's gone very quiet. \"It's come here.\"\n\n${fronts[0].quiet}\n\n${fronts[1].quiet}\n\nBefore noon there are riders in from every realm there is, all being extremely civil to each other. Nobody has forgotten anything. But nobody wants to fight about a bridge just now.",
            listOf("Tell me what to do" to { z: Game -> z.dialog = Dialog("What to do", "Each world they take has a fleet over it, and a spire on the ground.\n\nFly up, and beat the fleet. Then land, find the spire, and beat what's guarding it. A world that's been freed joins you: its people will fight beside you, and a Star Gate can tie it to home.\n\nBuild a Hangar, and fighters will fly with you. Build Lamp Cannons, because sooner or later they'll come here. And take their machines apart when you beat them: the cores make better weapons than anyone has ever had.\n\n(It's all on the Stars page in the Journal. There's no hurry. Every world will wait for you.)", listOf(ok), 0xFFFF8A9A) }), 0xFFFF8A9A)
        g.kin.tell("The Shear has come to the moons.")
    }
    private fun check() {
        if (stage == 1 && fronts.all { state(it) == 3 }) { g.stats["sw_stage"] = 2; g.kin.tell("The Severance has come.")
            val d = Dialog("The Severance", "It arrives without any hurry at all.\n\nIt's as long as a town. It hangs in the evening sky a hand's width from the big sun, and it has turned its front toward you, and every black ship that got away from every world you've freed is going home to it like bees.\n\nThe radio clears its throat. It's the Grumm.\n\n\"We are coming,\" they say. \"All of us. Everyone. Do not start without us.\"\n\n(The Shear's flagship is waiting near home. Lift off when you're ready. Put out its shield lamps first.)", listOf(ok), 0xFFFF8A9A); if (g.worlds.away || g.space.active) g.dialog = d else letters += d }
    }
    private var today = -1
    fun pass() { today = g.day; dawn() }
    fun holdOff(n: Int) { landing = landing?.let { Landing(it.name, it.key, it.day + n, it.n) }; quarrel = quarrel?.let { q -> Quarrel(q.a, q.b, q.day + n).also { it.side = q.side } }; for (k in listOf("sw_next", "sw_words")) if (g.stat(k) > 0) g.bump(k, n) }
    private fun dawn() {
        val lvl = g.stat("town_level"); val home = !g.worlds.away && g.hasHome
        g.stats["hangars"] = if (home) all().count { it.plan == Plan.HANGAR && it.done } else g.stat("hangars")
        if (home && all().any { it.plan == Plan.STARGATE && it.done }) opened()
        val still = g.meanwhile.on
        if (stage == 0) { if (still) return; if (home && lvl >= 3 && g.voyage.stage >= 3 && g.stat("launches") > 0) begin(); return }
        // another world goes quiet
        if (stage == 1 && !still && g.day % 3 == 0) fronts.firstOrNull { state(it) == 0 }?.let { f -> set(f, 1); g.kin.tell("${name(f)} has gone quiet."); val d = Dialog("${name(f)} has gone quiet", "${f.quiet}\n\n(The Shear holds ${name(f)}: a fleet above it, and a spire below.)", listOf(ok), 0xFFFF8A9A); if (home) letters += d else g.say("${name(f)} has gone quiet."); g.space.refresh() }
        if (!home) return
        // what the free worlds send
        if (gated) { val n = free + g.worlds.notes.values.count { it.id != 0L && it.level >= 0 && frontAt(it.id)?.let { f -> state(f) == 3 } != true }; if (n > 0) { g.stockpile.add(I.SILVER, 30 * n); g.stockpile.add(if (g.day % 2 == 0) I.STAR_METAL else I.STARGLASS, max(1, n / 2)) } }
        // and what the Shear sends
        val peril = g.realms.peril && g.difficulty > 0 && !still
        if (peril && landing == null && g.realms.coming == null && lvl >= 4 && g.day >= g.stat("sw_next") && (stage < 3 || r.nextFloat() < 0.4f)) {
            g.stats["sw_next"] = g.day + (if (stage == 3) 12 else 7); val t = (g.towns.others.map { it.name to it.key } + (g.townName() to 0L)).random(r); val n = 9 + free * 2 + lvl; landing = Landing(t.first, t.second, g.day, n)
            letters += Dialog("Lights over ${t.first}", "They were there at breakfast, high up: a row of red ones, and they aren't blinking.\n\n\"Barges,\" says the woman from the Observatory, who hasn't been to bed. \"$n troopers, I make it. They'll be down by dusk.\"\n\n(Be in ${t.first} at dusk, and fight beside its people. Or lift off, and stop them before they land. If you do neither, the town will hold them or it won't: Lamp Cannons help.)", listOf("We'll be ready" to { z: Game -> z.dialog = null }, "Call the banners" to { z: Game -> z.dialog = null; z.realms.call() }), 0xFFFF8A9A); g.kin.tell("The Shear is coming down on ${t.first}."); g.say("The Shear is coming down on ${t.first} at dusk: $n troopers."); g.space.refresh() }
        // the free worlds have quarrels of their own
        quarrel?.let { if (g.day > it.day + 3) { val w = if (r.nextBoolean()) it.a else it.b; quarrel = null; g.kin.tell("The ${it.a.folk} and the ${it.b.folk} have settled it. The ${w.folk} say they won."); g.space.refresh() } }
        val l = fronts.filter { state(it) == 3 && race(it) != null }
        if (peril && quarrel == null && landing == null && l.size >= 2 && g.day >= g.stat("sw_words")) { g.stats["sw_words"] = g.day + 9 + r.nextInt(5); val (x, y) = l.shuffled(r).take(2); row(race(x)!!, race(y)!!) }
    }
    private fun row(a: Race, b: Race) {
        val why = listOf("The ${a.folk} say the ${b.folk} have been selling the wind twice.", "A ${a.one} barge has knocked the top off a ${b.one} lighthouse. The barge says the lighthouse moved.", "Somebody has named a comet, and somebody else had already named it.", "The ${b.folk} sent the ${a.folk} a present, and it was the present the ${a.folk} had sent them last year.").random(r); val q = Quarrel(a, b, g.day)
        letters += Dialog("Two worlds, not speaking", "$why\n\nBoth of them have fleets out. Both of them have written to you, on the same day, in the same tone.", listOf(
            "Sit them down together (4 star glass)" to { z: Game -> z.dialog = null; if (z.craftHave(I.STARGLASS) < 4) z.say("You haven't the star glass for the table. (It has to be star glass. Nobody will say why.)") else { z.takeForCraft(I.STARGLASS, 4); like(a, 6); like(b, 6); z.gainXp(50); z.bump("quarrels"); z.sound(Sfx.CHIME); z.say("It takes nine hours, and most of a cheese. By the end they're comparing grandchildren.") } },
            "Stand with the ${a.folk}" to { z: Game -> z.dialog = null; q.side = 0; quarrel = q; z.say("The ${b.folk} fleet is waiting near their world. You've three days.") }, "Stand with the ${b.folk}" to { z: Game -> z.dialog = null; q.side = 1; quarrel = q; z.say("The ${a.folk} fleet is waiting near their world. You've three days.") }, "It's none of our business" to { z: Game -> z.dialog = null; quarrel = q }), 0xFF000000 or a.skin)
    }

    // ------------------------------------------------------------------ while you're on the ground
    private var tick = 1f; private var patrol = 18f
    fun step(dt: Float) {
        arms(dt); if (g.day != today) { val first = today < 0; today = g.day; if (!first || stage == 0) dawn() }
        tick -= dt; if (tick > 0f) return; tick = 0.5f
        if (g.space.active || !g.started) return
        dusk(); if (g.deep.active || g.voyage.landing || g.voyage.lifting) return
        val f = frontAt(g.worlds.id) ?: return; when (state(f)) { 1, 2 -> { spire(f); if (!g.dead && !g.aloft) near(f) }; 3 -> ringUp(f) }
    }
    private fun dusk() {
        val m = landing ?: return; if (g.time < 0.7f && g.day == m.day) return; if (g.realms.field != null) return
        val here = !g.worlds.away && g.hasHome && (if (m.key == 0L) g.townName() == m.name else Game.pack(g.homeX, g.homeY, g.homeZ) == m.key || g.townName() == m.name)
        if (here && g.atCamp() && !g.underground && !g.dead && g.day == m.day) { if (g.dialog != null || g.aloft) return; landing = null; val a = r.nextFloat() * 6.283f; val x = g.homeX + cos(a) * 24f; val z = g.homeZ + sin(a) * 24f; val lv = g.levelHere() + 1 + free / 2
            val boss = if (Settlement.level(g) >= 5 && g.level >= 8) Mob(MobType.WALKER, x, g.foes.ground(x, z), z, lv).also { it.side = 2; it.aggro = true; it.epithet = "Shear Walker"; it.maxHp = (it.maxHp * (0.35f + g.level * 0.03f)).toInt(); it.hp = it.maxHp } else null; if (boss != null) g.mobs.add(boss)
            val up = g.ships.crews.guns(0L); if (up > 0) g.say("${if (up == 1) "Your warship is" else "Your warships are"} up there among them already. Not all of the barges are getting through.")
            g.realms.begin(Field("The Shear, in ${m.name}", x, z, 0x2E3440L, max(min(m.n, 5), min(30, m.n) - up * 3), g.realms.muster().let { if (g.realms.called) it else min(6, it) }, lv, false, null, listOf(MobType.TROOPER, MobType.TROOPER, MobType.DRONE)) { won -> after(m, won, null) }); g.say("Barges come down out of the evening, one after another, and their doors fall open."); g.sound(Sfx.ALARM); g.sound(Sfx.THRUST, pitch = 0.6f); return }
        landing = null; val t = g.towns.others.firstOrNull { it.key == m.key || it.name == m.name }; if (g.worlds.away) { after(m, r.nextInt(100) < 45 + (g.stat("sw_guard") + g.ships.crews.guns(0L) * 12).coerceAtMost(48), null); return }
        after(m, g.realms.holds(t, m.n * 6), t)
    }
    private fun after(m: Landing, won: Boolean, t: Town?) {
        if (won) { g.bump("battles_won"); if (!g.worlds.away) { g.stockpile.add(I.SILVER, 150); g.stockpile.add(I.SHEAR_CORE, 2 + free / 2) }; g.gainXp(60); g.sound(Sfx.VICTORY); g.say("${m.name} holds! The barges go up a good deal emptier than they came down."); g.kin.tell("${m.name} held against the Shear.") }
        else { if (!g.worlds.away) g.realms.plunder(t); g.sound(Sfx.HURT, pitch = 0.6f); g.say("${m.name} couldn't be held. They took a quarter of the stockpile, and left. Nobody was killed."); g.kin.tell("The Shear plundered ${m.name}.") }
        g.space.refresh(); g.saveRequested = true
    }

    // ------------------------------------------------------------------ the spire
    fun sx(f: Front) = g.stat("sw_x${f.idx}"); fun sz(f: Front) = g.stat("sw_z${f.idx}")
    private fun base() = g.world.gen.height(0, 0).coerceIn(6, 70)
    /** A place for it within a walk of where ships come down, away from anybody's houses. Always the same place. */
    private fun choose(f: Front) {
        val p = g.worlds.planet ?: return; val a0 = Noise.hash(1, 7, 3, p.seed) * 6.283f + 5.3f; val sites = p.sites; val roofs = g.towns.buildings(); var best = 0 to 0; var bs = -1e9f
        for (d in intArrayOf(50, 62)) for (k in 0 until 16) { val a = a0 + k * 0.393f; val x = (cos(a) * d).toInt(); val z = (sin(a) * d).toInt(); var s = -k * 0.3f - d * 0.05f
            for (q in sites) if (q.type != Planet.START) { val w = hypot((q.x - x).toFloat(), (q.z - z).toFloat()); if (w < q.r + 24f) s -= 60f }; for (b in roofs) if (hypot(b.cx - x, b.cz - z) < 32f) s -= 80f
            for (dz in -12..12 step 4) for (dx in -12..12 step 4) if (g.folk.touched(x + dx, z + dz, base())) s -= 40f; s -= abs(g.world.gen.height(x, z) - base()) * 0.4f; if (s > bs) { bs = s; best = x to z } }
        g.stats["sw_x${f.idx}"] = best.first; g.stats["sw_z${f.idx}"] = best.second; g.stats["sw_r${f.idx}"] = 0
    }
    /** A level way, from the edge of the landing ground out to somewhere, whatever's underneath. */
    private fun way(x: Int, z: Int, stop: Int, from: Int) {
        val y = base(); val l = hypot(x.toFloat(), z.toFloat()); val ux = x / l; val uz = z / l
        for (s in from..(l.toInt() - stop)) for (o in -1..1) { val bx = Math.round(ux * s - uz * o); val bz = Math.round(uz * s + ux * o); val h = g.world.gen.height(bx, bz); val wet = g.world.gen.waterLevel(bx, bz); if (h >= y - 1 && h <= y && wet <= h) continue; g.folk.lay(bx, y, bz, if (s % 7 == 0 && o != 0) B.OBSIDIAN else B.HULL); for (k in 1..5) if (h >= y + k) g.folk.lay(bx, y + k, bz, B.AIR) }
    }
    private var row = Int.MAX_VALUE
    private fun spire(f: Front) {
        if (g.stats["sw_x${f.idx}"] == null || sx(f) == 0 && sz(f) == 0) { choose(f); return }
        val rr = g.stat("sw_r${f.idx}"); if (rr > 26) return; val x = sx(f); val z = sz(f); val y = base(); tick = 0.06f; g.stats["sw_r${f.idx}"] = rr + 1
        if (rr == 26) { way(x, z, 12, 8); tower(x, y, z, true); g.saveRequested = true; return }
        val dz = rr - 13; for (dx in -13..13) { val q = dx * dx + dz * dz; if (q > 170) continue; val bx = x + dx; val bz = z + dz; g.folk.lay(bx, y, bz, if (q > 140) B.OBSIDIAN else if (q in 60..75) B.BASALT else B.HULL); g.folk.lay(bx, y - 1, bz, B.OBSIDIAN); val h = g.world.gen.height(bx, bz); for (k in 1..16) if (h >= y + k || g.world.gen.waterLevel(bx, bz) >= y + k) g.folk.lay(bx, y + k, bz, B.AIR) }
    }
    private fun tower(x: Int, y: Int, z: Int, lit: Boolean) {
        val lamp = if (lit) B.EMBER_VENT else B.AETHER_LAMP
        for (k in 1..24) { val w = if (k < 5) 2 else if (k < 15) 1 else 0; for (dz in -w..w) for (dx in -w..w) if (abs(dx) + abs(dz) <= w + (if (k < 3) 1 else 0)) g.folk.lay(x + dx, y + k, z + dz, if (w > 0 && k % 5 == 3 && (dx == 0) != (dz == 0)) lamp else B.OBSIDIAN) }
        g.folk.lay(x, y + 25, z, lamp); for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) for (k in 0..2) g.folk.lay(x + dx * (2 - k.coerceAtMost(1)), y + 16 + k * 2, z + dz * (2 - k.coerceAtMost(1)), if (k == 1) lamp else B.OBSIDIAN)
        for (k in 0 until 8) { val a = k * 0.785f + 0.39f; val px = Math.round(x + cos(a) * 11f); val pz = Math.round(z + sin(a) * 11f); for (h in 1..3) g.folk.lay(px, y + h, pz, B.OBSIDIAN); g.folk.lay(px, y + 4, pz, lamp) }
    }
    private fun near(f: Front) {
        val p = g.player; val x = sx(f) + 0.5f; val z = sz(f) + 0.5f; val d2 = g.dist2(x, z, p.x, p.z); if (g.realms.field != null || g.dialog != null || g.stat("sw_r${f.idx}") <= 26) return
        // they walk about in threes
        patrol -= 0.5f; if (patrol <= 0f && g.difficulty > 0) { patrol = 45f + r.nextFloat() * 40f; val sleepy = g.hasHome && g.dist2(g.homeX + 0.5f, g.homeZ + 0.5f, p.x, p.z) < 60f * 60f || g.worlds.planet?.sites?.any { it.type == Planet.CITY && g.dist2(it.x.toFloat(), it.z.toFloat(), p.x, p.z) < 50f * 50f } == true
            if (!sleepy && d2 > 45f * 45f && g.mobs.none { it.type == MobType.TROOPER && !it.dead }) { val a = r.nextFloat() * 6.283f; repeat(if (g.difficulty > 1) 3 else 2) { k -> val m = Mob(if (k == 1) MobType.DRONE else MobType.TROOPER, 0f, 0f, 0f, g.levelHere()); val s = Sense.dry(g.world, m, p.x + cos(a) * 24f + k * 1.6f, p.y, p.z + sin(a) * 24f); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.coat = 0x2E3440L; m.aggro = true; if (g.world.ready(floor(m.x).toInt(), floor(m.z).toInt()) && Sense.ground(g.world, m.x, m.z)) g.mobs.add(m) } } }
        if (d2 > 24f * 24f || abs(p.y - base()) > 9f) return
        if (state(f) == 1) { if (d2 < 15f * 15f && patrolSaid != g.day) { patrolSaid = g.day; g.say("The spire hums, and pushes you back. It's drinking from the ships overhead. Clear the sky first."); g.tip("spire1", "While a fleet hangs over a world, its spire can't be touched. Lift off, beat the blockade near ${name(f)}, and then come back down.") }; if (d2 < 11f * 11f) { val l = sqrt(d2).coerceAtLeast(0.5f); p.vx += (p.x - x) / l * 9f; p.vz += (p.z - z) / l * 9f }; return }
        val lv = g.levelHere() + 1 + f.idx / 2; val a = atan2(z - p.z, x - p.x); val bx = x - cos(a) * 5f; val bz = z - sin(a) * 5f
        val m = Mob(MobType.WALKER, bx, base() + 1f, bz, lv).also { it.side = 2; it.aggro = true; it.epithet = "The Warden of ${name(f)}"; it.homeX = x; it.homeZ = z; it.yaw = a + 3.14f; it.skillA = 3f; it.skillB = 4f; it.maxHp = (it.maxHp * (0.4f + g.level * 0.035f + f.idx * 0.08f)).toInt(); it.hp = it.maxHp }; g.mobs.add(m); g.sound(Sfx.ROBOT, m.x, m.z, 0.5f); g.sound(Sfx.THUD, m.x, m.z, 0.6f); g.shake = max(g.shake, 0.5f)
        g.say("The spire opens, and what's inside it stands up."); val n = if (g.realms.called) g.realms.muster() else 0
        g.realms.begin(Field("The spire of ${name(f)}", x, z, 0x2E3440L, 5 + f.idx * 2, n, lv, false, m, listOf(MobType.TROOPER, MobType.TROOPER, MobType.DRONE)) { won -> if (won) freed(f) else { g.mobs.remove(m); g.say("The spire closes again. It'll still be there.") } })
    }
    private var patrolSaid = -1
    private fun freed(f: Front) {
        set(f, 3); g.stats["sw_day${f.idx}"] = g.day; tower(sx(f), base(), sz(f), false); g.bump("worlds_freed"); g.arcana.find(Where.SHEAR, "It was inside the spire, behind the red light. They'd cut it out of somewhere."); g.gainXp(160 + f.idx * 40); g.sound(Sfx.VICTORY); g.flash = 1f; race(f)?.let { like(it, 20) }
        g.give(I.SHEAR_CORE, 3 + f.idx); g.give(I.STAR_METAL, 5 + f.idx * 2); g.give(I.SILVER, 150 + f.idx * 80); val (id, m) = Gear.loot(r, 5, 2, 3); g.give(id, 1, false, m); g.kin.tell("${name(f)} is free.")
        g.dialog = Dialog("${name(f)} is free", "The red light at the top goes out. A blue one comes on instead, of its own accord, and nobody can tell you why.\n\n${f.loose}\n\n(${name(f)} is with you now" + (race(f)?.let { ": the ${it.folk} will fight beside you, and one of them has a ship" } ?: "") + ". " + (if (gated) "Your Star Gate can open onto it." else "Build a Star Gate at home, and you can step across whenever you like.") + ")", listOf(ok), 0xFF7AE8FF); check()
    }

    // ------------------------------------------------------------------ gates between worlds
    private fun opened() { if (gated) return; g.stats["sgate"] = 1; g.bump("star_gates"); g.sound(Sfx.VICTORY); g.kin.tell("The Star Gate is open."); val l = doors(); letters += Dialog("The Star Gate", "They light it at noon, and for a moment nothing happens at all, and somebody coughs.\n\nThen the whole ring fills up from the bottom, like a glass, with somebody else's daylight.\n\n(Step into any gate of yours, and you can cross to " + (if (l.isEmpty()) "any world that's free of the Shear, or where you have a town." else l.joinToString(", ") { place(it) } + ".") + " Whatever the worlds have to spare comes through it every morning.)", listOf(ok), 0xFF7AE8FF) }
    fun built(b: Building) { when (b.plan) { Plan.STARGATE -> if (!g.worlds.away) opened(); Plan.HANGAR -> { g.stats["hangars"] = max(1, g.stat("hangars")); g.tip("hangar", "A Hangar! Two fighters will fly beside your ship in every battle out there. A second Hangar brings two more.") }; Plan.TURRET -> g.tip("turret", "A Lamp Cannon! It shoots at anything within 26 paces that means harm, by itself, for good."); Plan.SHIELDSPIRE -> g.tip("shield", "A Shield Spire! Arrows, bolts and rockets go out like matches when they get near your town."); else -> {} } }
    /** Every world a gate can open onto from here. */
    fun doors(): List<Long> { if (!gated) return emptyList(); val out = LinkedHashSet<Long>(); if (g.worlds.away) out += 0L; for (f in fronts) if (state(f) == 3) out += f.id; for (n in g.worlds.notes.values.sortedByDescending { it.pop }) if (n.id != 0L && n.level >= 0 && frontAt(n.id)?.let { state(it) in 1..2 } != true) out += n.id; out.remove(g.worlds.id); return out.toList() }
    /** Close enough to a gate to use it from the Journal? */
    val canStep get() = gated && !g.space.active && !g.aloft && !g.underground && !g.raiding && !g.dead && !g.rail.riding && (g.hasHome && g.atCamp() && g.buildings.any { (it.plan == Plan.WAYGATE || it.plan == Plan.STARGATE) && it.done } || ringHere && ring().let { g.dist2(it[0] + 3.5f, it[2] + 2.5f, g.player.x, g.player.z) < 60f * 60f })
    fun place(id: Long): String { val n = g.worlds.notes[id]; val w = if (id == 0L) "Home" else Cosmos.planet(g.homeSeed, id)?.name ?: "somewhere"; return if (n != null && n.level >= 0 && n.colony.isNotEmpty()) "$w (${n.colony})" else w }
    /** From one world to another, in a step. Your ship comes after you, the long way round. */
    fun cross(to: Long) {
        if (to !in doors()) return; if (g.raiding) { g.say("Not while there's fighting in the streets."); return }
        g.dialog = null; g.sound(Sfx.PORTAL, pitch = 0.8f); g.leaveMount(); g.cancelAct(); g.worlds.go(to); val p = g.player; g.flash = 1.8f; g.bump("crossings"); g.bump("travel"); val f = frontAt(to)
        val gate = if (g.hasHome) (g.buildings.firstOrNull { it.plan == Plan.STARGATE && it.done } ?: g.buildings.firstOrNull { it.plan == Plan.WAYGATE && it.done }) else null
        if (gate != null) { val s = g.travel.front(gate, 3f); p.x = s[0]; p.z = s[2]; p.y = s[1] + 0.1f; p.yaw = atan2(s[2] - gate.cz, s[0] - gate.cx) }
        else if (g.hasHome) { p.x = g.homeX + 2.5f; p.z = g.homeZ + 0.5f; p.y = g.homeY + 0.2f }
        else if (f != null) { while (g.stat("sw_ring${f.idx}") == 0) ringUp(f); val q = ring(); p.x = q[0] + 3.5f; p.z = q[2] + 7.5f; p.y = q[1] + 0.2f; p.yaw = 1.57f }
        g.camYaw = p.yaw; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; g.started = false; g.travel.hold(); g.graceT = max(g.graceT, 5f)
        for (m in g.mobs) if (m.npc?.let { it.following && !it.wait } == true || m.tame && !m.herd && !m.sitting) { m.x = p.x - cos(p.yaw); m.z = p.z - sin(p.yaw); m.y = p.y; m.settle() }
        val ship = g.voyage.tier > 0 && g.voyage.at != to; if (ship) g.voyage.come(true); g.say((if (to == 0L) "One step, and you're home." else "One step, and a different sky.") + (if (ship) " Your ship is on its way down after you." else "")); g.tip("cross", "You've crossed between worlds in one step! Your ship follows by itself, and comes down wherever you are: on the landing pad, in a town that has one. Step back through a gate to go home."); g.saveRequested = true
    }
    /** The corner of the small gate that stands by the landing ground of a world that's been freed. */
    fun ring(): IntArray { val f = frontAt(g.worlds.id); val a = if (f == null) 0f else atan2(sz(f).toFloat(), sx(f).toFloat()) + 3.14f; val y = base(); return intArrayOf(Math.round(cos(a) * 17f) - 3, y + 1, Math.round(sin(a) * 17f) - 2) }
    val ringHere get() = g.worlds.away && frontAt(g.worlds.id)?.let { state(it) == 3 && g.stat("sw_ring${it.idx}") > 0 } == true
    private fun ringUp(f: Front) {
        if (g.stat("sw_ring${f.idx}") > 0) return; if (sx(f) == 0 && sz(f) == 0) choose(f); g.stats["sw_ring${f.idx}"] = 1; val q = ring(); val y = base(); way(q[0] + 3, q[2] + 2, 4, 7)
        for (dz in -2..9) for (dx in -2..8) { g.folk.lay(q[0] + dx, y, q[2] + dz, if (dx in 0..6 && dz in 0..4) B.POLISHED_STONE else B.HULL); g.folk.lay(q[0] + dx, y - 1, q[2] + dz, B.HULL); val h = g.world.gen.height(q[0] + dx, q[2] + dz); for (k in 1..8) if (h >= y + k || g.world.gen.waterLevel(q[0] + dx, q[2] + dz) >= y + k) g.folk.lay(q[0] + dx, y + k, q[2] + dz, B.AIR) }
        for ((dx, dy, dz, id) in Plan.WAYGATE.blocks(0)) if (id != B.AIR) g.folk.lay(q[0] + dx, q[1] + dy, q[2] + dz, id); g.saveRequested = true
    }
    private operator fun IntArray.component4() = this[3]
    val canCall get() = g.voyage.far && g.started && !g.deep.active && !g.underground && !g.aloft && !g.rail.riding && !g.sea.aboard && g.riding == null && !g.raiding
    /** Your ship knows the way. */
    fun callShip() { if (!canCall) { if (g.voyage.far) g.say("Your ship can't come down here. Stand on open ground, under the sky."); return }; g.voyage.come(true); g.say("Somewhere, engines start by themselves. A few moments later there's a shadow, and then a ship.") }

    // ------------------------------------------------------------------ guns that look after themselves
    private class Gun(val b: Building) { var yaw = 0f; var pitch = 0f; var kick = 0f; var cd = 0f; var see = 0f; var m: Mob? = null; var look = 0f }
    private val guns = ConcurrentHashMap<Building, Gun>(); private var shields: List<Building> = emptyList(); private var scan = 0f
    fun aimOf(b: Building): FloatArray { val q = guns[b] ?: return floatArrayOf((System.nanoTime() / 1_000_000L % 100_000L) / 9000f + b.x, 0f, 0f, 0f); return floatArrayOf(q.yaw, q.pitch, max(0f, q.kick), q.see) }
    private fun arms(dt: Float) {
        if (g.space.active || g.deep.active) return; val p = g.player
        scan -= dt; if (scan <= 0f) { scan = 2f; val near = all().filter { it.done && (it.plan == Plan.TURRET || it.plan == Plan.SHIELDSPIRE) && g.dist2(it.cx, it.cz, p.x, p.z) < 75f * 75f }; guns.keys.removeAll { it !in near }; for (b in near) if (b.plan == Plan.TURRET) guns.getOrPut(b) { Gun(b) }; shields = near.filter { it.plan == Plan.SHIELDSPIRE }; if (!g.worlds.away && g.hasHome) g.stats["sw_guard"] = guard(all()) / 3 }
        for (q in guns.values) { q.cd -= dt; q.kick -= dt * 5f; q.see -= dt; q.look -= dt; val x = q.b.cx; val y = q.b.y + 6.6f; val z = q.b.cz
            if (q.look <= 0f) { q.look = 0.35f; q.m = g.mobs.filter { !it.dead && !it.hid && it.type.hostile && !it.tame && it.side != 1 && (it.aggro || it.raider || it.side == 2) && g.dist2(it.x, it.z, x, z) < 26f * 26f && clear(x, y, z, it) }.minByOrNull { g.dist2(it.x, it.z, x, z) } }
            val m = q.m?.takeIf { !it.dead }; if (m == null) { q.yaw += dt * 0.25f; q.pitch *= 1f - min(1f, dt * 2f); continue }
            q.see = 0.6f; val dx = m.x - x; val dz = m.z - z; val dy = m.y + m.height * 0.5f - y; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f); val want = atan2(dz, dx); var d = want - q.yaw; while (d > 3.1416f) d -= 6.2832f; while (d < -3.1416f) d += 6.2832f; q.yaw += d * min(1f, dt * 9f); q.pitch += (atan2(dy, hypot(dx, dz)) - q.pitch) * min(1f, dt * 9f)
            if (q.cd <= 0f && abs(d) < 0.25f) { q.cd = 0.85f; q.kick = 1f; val v = 44f; g.projectiles.add(Projectile(x + dx / l * 1.7f, y + dy / l * 1.7f, z + dz / l * 1.7f, dx / l * v, dy / l * v, dz / l * v, 14 + g.stat("town_level") * 4, 0xFFFFE08A, src = Projectile.TOWER, gravity = 0f)); g.sound(Sfx.LASER, x, z, 0.8f) } }
        if (shields.isNotEmpty()) for (q in g.projectiles) if (q.hostile && !q.dead) for (b in shields) if (g.dist2(q.x, q.z, b.cx, b.cz) < 32f * 32f) { q.dead = true; q.life = 0f; q.boom = 0f; g.glows.add(Glow(q.x, q.y, q.z, 2.5f, 0.4f, 0.8f, 1f, 5f)); for (k in 0 until 5) g.particles.add(Particle(q.x, q.y, q.z, r.nextFloat() * 3 - 1.5f, r.nextFloat() * 3 - 1.5f, r.nextFloat() * 3 - 1.5f, 0.5f, 0xFF7AE8FF.toInt(), 0.09f, 0f, true)); break }
    }
    private fun clear(x: Float, y: Float, z: Float, m: Mob): Boolean { val dx = m.x - x; val dy = m.y + m.height * 0.6f - y; val dz = m.z - z; val l = sqrt(dx * dx + dy * dy + dz * dz); var s = 1.8f; while (s < l - 0.8f) { val b = g.world.get(floor(x + dx / l * s).toInt(), floor(y + dy / l * s).toInt(), floor(z + dz / l * s).toInt()); if (b > 0 && B.solid[b] && !Timber.crown[b]) return false; s += 0.9f }; return true }

    /** For the top of the screen, on a day when somebody's coming. */
    val alert: String? get() = if (g.realms.field != null || g.worlds.away) null else landing?.let { "The Shear lands on ${it.name} at dusk" } ?: g.realms.coming ?: g.works.coming
    // ------------------------------------------------------------------ on the map, and in the save
    fun markers(): List<Game.Place> { val f = frontAt(g.worlds.id) ?: return emptyList(); if (sx(f) == 0 && sz(f) == 0) return emptyList(); return when (state(f)) { 1, 2 -> listOf(Game.Place("The Shear's spire" + (if (state(f) == 1) " (clear the sky first)" else ""), "▲", sx(f) + 0.5f, sz(f) + 0.5f, 0xFFFF7A6A, Game.PlaceKind.CACHE)); 3 -> if (ringHere) { val q = ring(); listOf(Game.Place("The gate home", "◎", q[0] + 3.5f, q[2] + 4.5f, 0xFF7AE8FF, Game.PlaceKind.CACHE)) } else emptyList(); else -> emptyList() } }
    fun write(o: DataOutputStream) { o.writeInt(1); val m = landing; o.writeBoolean(m != null); if (m != null) { o.writeUTF(m.name); o.writeLong(m.key); o.writeInt(m.day); o.writeInt(m.n) }; val q = quarrel; o.writeBoolean(q != null); if (q != null) { o.writeUTF(q.a.name); o.writeUTF(q.b.name); o.writeInt(q.day); o.writeInt(q.side) } }
    fun read(i: DataInputStream) { i.readInt(); if (i.readBoolean()) landing = Landing(i.readUTF(), i.readLong(), i.readInt(), i.readInt()); if (i.readBoolean()) quarrel = Quarrel(Race.valueOf(i.readUTF()), Race.valueOf(i.readUTF()), i.readInt()).also { it.side = i.readInt() } }
}
