package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/** What somebody might open a shop to sell, once a town is big enough to want it. */
enum class Firm(val title: String, val owner: String, val level: Int, val earns: Int, val makes: Pair<Int, Int>?, val goods: List<Triple<Int, Int, Int>>, val sign: String, val lines: List<String>) {
    BAKERY("Bakery", "baker", 2, 7, I.BREAD to 3, listOf(Triple(I.BREAD, 3, 5), Triple(I.HONEYCAKE, 1, 8), Triple(I.STEW, 2, 7)), "It smells of everything good that ever happened to flour.", listOf("\"The burnt ones are half price. I like the burnt ones. I'm not selling the burnt ones.\"", "\"Up at three, every day. The bread doesn't care. The bread has never once said thank you.\"")),
    FLORIST("Florist", "florist", 2, 6, B.FLOWER_RED to 2, listOf(Triple(I.BOUQUET, 1, 9), Triple(B.MOONBLOOM, 1, 7), Triple(I.SEEDS, 6, 4)), "You have to turn sideways to get in, and something with petals still gets you.", listOf("\"Who's it for? No, don't tell me. Tell me what they're like, and I'll tell you what it is.\"", "\"Cut the stems, change the water, and say something nice to them. That's true of most things.\"")),
    TAILOR("Tailor", "tailor", 2, 7, I.CLOTH to 2, listOf(Triple(I.CLOTH, 2, 8), Triple(I.WOOL_CLOAK, 1, 36), Triple(I.CLOTH_TUNIC, 1, 50)), "Bolts of cloth to the ceiling, and a cat asleep on the most expensive one.", listOf("\"Arms out. Hm. You've been carrying rocks.\"", "\"Everyone wants pockets. Nobody ever says how many till I've finished.\"")),
    APOTHECARY("Apothecary", "apothecary", 2, 7, I.HEAL_DRAUGHT to 1, listOf(Triple(I.HEAL_DRAUGHT, 1, 13), Triple(I.MANA_TONIC, 1, 13), Triple(I.BANDAGE, 3, 4)), "A hundred little drawers, and a smell like a wet hedge.", listOf("\"Take one when it hurts. If it tastes nice, bring it back. I've given you the wrong one.\"", "\"That? That's for coughs. That's for warts. That one's just jam.\"")),
    TOYSHOP("Toyshop", "toymaker", 3, 8, null, listOf(Triple(I.TOY, 1, 10), Triple(B.LANTERN, 1, 9)), "Everything in here is looking at you, hopefully.", listOf("\"I test every one myself. It takes most of the day. It's very serious work.\"", "\"The goose is the best seller. I don't understand it. It bites.\"")),
    BOOKSHOP("Bookshop", "bookseller", 3, 8, null, listOf(Triple(I.VERSES, 1, 12), Triple(I.CHART, 1, 26), Triple(B.BOOKSHELF, 2, 14)), "Books on the shelves, books on the stairs, and somewhere behind them a person.", listOf("\"You can read it here if you like. People do. One of them's been here since spring.\"", "\"That one's sad. That one's sad too. That one's got a dog in it. It's sad.\"")),
    TEAHOUSE("Teahouse", "host", 3, 9, null, listOf(Triple(I.HONEYCAKE, 2, 14), Triple(I.STEW, 3, 9), Triple(I.STAR_JAM, 1, 16)), "Six small tables, and a kettle that's never once been allowed to go cold.", listOf("\"Sit anywhere. Not there. There's fine. That's the table where people decide things.\"", "\"I hear everything in here. I don't repeat it. I hum it, sometimes.\"")),
    JEWELER("Jeweler", "jeweler", 3, 11, null, listOf(Triple(I.PROMISE_RING, 1, 90), Triple(I.GLIMMER, 1, 12), Triple(I.GLIMMER_RING, 1, 150)), "Black velvet, small lights, and somebody watching your hands, very politely.", listOf("\"You don't choose the stone. You stand here looking lost till one of them catches your eye.\"", "\"Everybody who buys a ring asks me the same thing. I say yes. I've no idea. But I say yes.\"")),
    SKIMWORKS("Skimworks", "wright", 3, 12, I.IRON to 2, listOf(Triple(I.AETHER_LENS, 1, 30), Triple(I.BRASS_INGOT, 2, 26)), "Something's hanging from the ceiling with its insides out, humming to itself.", listOf("\"It'll go faster if you take the brakes off. I'm legally not allowed to say that. There aren't any laws yet. I'm getting ahead of it.\"", "\"Bring her in and I'll paint her. Any color. Not beige. I've a reputation.\"")),
    CLOCKMAKER("Clockmaker", "clockmaker", 4, 13, null, listOf(Triple(B.CLOCK, 1, 52), Triple(B.AETHER_LAMP, 1, 26), Triple(I.STEEL, 1, 19)), "Forty clocks, and forty slightly different opinions.", listOf("\"They were all right this morning. Then they got talking.\"", "\"Time's free. It's knowing about it that costs.\"")),
    CURIOS("Curios", "collector", 4, 14, null, listOf(Triple(I.ECHO, 1, 60), Triple(I.STARGLASS, 1, 34), Triple(I.AETHER, 1, 34), Triple(I.STARFUEL, 1, 30)), "It's all from somewhere else. Some of it wishes it wasn't.", listOf("\"That fell off a moon. I didn't ask which. It didn't say.\"", "\"If it starts to whisper, put the lid back on. If it doesn't have a lid, whisper back.\""));
}

/** A shop with somebody's name over the door. */
class Shopfront(val at: Long, val firm: Firm, val owner: String, val since: Int, val town: Long) { var stake = 0; var paid = 0; var last = 0
    val first get() = owner.substringBefore(' '); val title get() = "$first's ${firm.title}" }

/**
 * Business. Give a town a shopfront and somebody opens something in it. It earns more as the town grows, the town keeps part of that,
 * and if you put silver into it, you get a share of every good day.
 */
class Business(private val g: Game) {
    val shops = ConcurrentHashMap<Long, Shopfront>()
    /** How much a town has learned at its school: town key to mornings taught. */
    val learned = ConcurrentHashMap<Long, Int>()
    private fun wid(k: Long) = k xor (g.worlds.id * 1_000_003L)
    private fun townKey() = Game.pack(g.homeX, g.homeY, g.homeZ)
    fun at(b: Building): Shopfront? = shops[wid(Game.pack(b.x, b.y, b.z))]
    fun here(): List<Shopfront> = g.buildings.filter { it.plan == Plan.SHOP && it.done }.mapNotNull { at(it) }
    fun of(t: Town?): List<Shopfront> = (t?.buildings ?: g.buildings).filter { it.plan == Plan.SHOP && it.done }.mapNotNull { at(it) }
    fun has(f: Firm) = (listOf<Town?>(null) + g.towns.others).any { t -> of(t).any { it.firm == f } }

    /** An empty shop doesn't stay empty. Runs in whichever town is in hand. */
    fun open(quiet: Boolean = false) {
        val lvl = Settlement.level(g); if (lvl < 1) return
        for (b in g.buildings) { if (b.plan != Plan.SHOP || !b.done || at(b) != null) continue
            val mine = here(); val f = Firm.entries.filter { it.level <= max(2, lvl) && mine.none { s -> s.firm == it } }.let { l -> if (l.isEmpty()) Firm.entries.filter { it.level <= max(2, lvl) }.random(g.rnd) else { val low = l.minOf { it.level }; l.filter { it.level <= low + 1 }.random(g.rnd) } }
            val busy = mine.map { it.owner }.toSet(); val who = g.npcs.filter { !it.following && it.home == 0L && it.name !in busy && g.army.of(it) == null && !g.love.isDear(it) }.ifEmpty { g.npcs }.randomOrNull(g.rnd)?.name ?: Npcs.name(g.rnd)
            val k = wid(Game.pack(b.x, b.y, b.z)); val s = Shopfront(k, f, who, g.day, townKey()); shops[k] = s; if (!g.towns.stranger) g.bump("shops")
            if (!quiet && !g.towns.elsewhere) { g.say("${s.first} has opened a ${f.title.lowercase()}."); g.sound(Sfx.COINS); g.tip("firm", "A shop has opened! Step up to its counter to see what it sells. Each shop earns silver every day and the town keeps a share of it. You can put silver of your own into one, and get a part of what it makes. All of them are in the Journal, under Business.") }
            return }
    }
    fun grade(s: Shopfront, pop: Int) = 1 + (if (g.day - s.since >= 6 && pop >= 12) 1 else 0) + (if (g.day - s.since >= 16 && pop >= 24) 1 else 0) + (if (s.stake >= 400) 1 else 0)
    /** What a shop takes on an ordinary day. */
    fun daily(s: Shopfront, pop: Int, lvl: Int): Int { val roads = min(3, (if (g.towns.elsewhere) 0 else g.towns.linked().size)); return ((s.firm.earns + pop / 5f) * (0.7f + 0.3f * grade(s, pop)) * (1f + min(40, learned[s.town] ?: 0) / 100f) * (1f + roads * 0.12f)).toInt().coerceAtLeast(1) + (if (lvl >= 5) 3 else 0) }
    /** Of every hundred silver put in, so many come back each day: more from a shop that's doing well. */
    fun rate(s: Shopfront, pop: Int) = 3 + grade(s, pop)
    /** A day's trade in the town in hand: silver for the town, goods for the stockpile. Returns the town's share. */
    fun day(st: (Int, Int) -> Unit): Int {
        val l = here(); val pop = g.pop(); val lvl = Settlement.level(g); if (g.buildings.any { it.plan == Plan.SCHOOL && it.done }) learned.merge(townKey(), 1) { a, b -> min(60, a + b) }
        var sum = 0; for (s in l) { val d = daily(s, pop, lvl); s.last = d; sum += d / 2; s.firm.makes?.let { st(it.first, it.second) }; if (s.stake > 0) { val p = max(1, s.stake * rate(s, pop) / 100); s.paid += p; purse += p } }
        return sum
    }
    /** Your share of the takings, waiting to be handed over. */
    @Volatile var purse = 0; private set
    fun dawn() { open(); if (purse > 0) { val p = purse; purse = 0; g.give(I.SILVER, p); g.bump("dividends", p); g.sound(Sfx.COINS); g.say("Your shops paid you $p silver.") } }

    // ------------------------------------------------------------------ at the counter
    fun counter(b: Building) {
        val s = at(b) ?: run { open(); at(b) } ?: run { g.say("The shop's still empty. Somebody will take it on by morning."); return }
        val f = s.firm; val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val cash = g.craftHave(I.SILVER)
        for ((id, n, p) in f.goods) { val ok = cash >= p; opts += "${if (ok) "" else "✗ "}${if (n > 1) I.many(n, id) else I.name(id)}  ·  $p silver${if (g.craftHave(id) > 0 && !Gear.isGear(id)) "  ·  you have ${g.craftHave(id)}" else ""}" to { q: Game -> if (q.craftHave(I.SILVER) >= p) { q.takeForCraft(I.SILVER, p); if (Gear.isGear(id)) q.give(id, 1, false, Gear.rollCrafted(q.rnd, id, 8)) else q.give(id, n); q.sound(Sfx.COINS); q.bump("shop_buy") } else q.say("You need $p silver."); counter(b) } }
        if (f == Firm.SKIMWORKS && g.skim.built) opts += "Paint my skimmer" to { q: Game -> paint(b) }
        opts += "Put silver into the business" to { _: Game -> invest(s) { counter(b) } }
        opts += "Good day" to { q: Game -> q.dialog = null }
        g.dialog = Dialog(s.title, "${f.sign}\n\n${f.lines[Math.floorMod(g.day, f.lines.size)]}\n\nYou have $cash silver here." + (if (s.stake > 0) "\nYou have ${s.stake} silver in the business." else ""), opts, 0xFFE8D0A0)
    }
    fun invest(s: Shopfront, back: () -> Unit) {
        val cash = g.craftHave(I.SILVER); val pop = g.pop(); val r = rate(s, pop); val room = 1000 - s.stake; val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        for (k in listOf(50, 200, 500)) if (k <= room) opts += "${if (cash >= k) "" else "✗ "}Put in $k silver (about ${k * r / 100} back each day)" to { q: Game -> if (q.craftHave(I.SILVER) >= k) { q.takeForCraft(I.SILVER, k); s.stake += k; q.sound(Sfx.COINS); q.bump("invest"); q.saveRequested = true }; invest(s, back) }
        if (s.stake > 0) opts += "Take it all out (${s.stake})" to { q: Game -> val k = s.stake; s.stake = 0; q.give(I.SILVER, k); q.sound(Sfx.COINS); invest(s, back) }
        opts += "Done" to { q: Game -> q.dialog = null; back() }
        g.dialog = Dialog(s.title, "\"You'd be a partner,\" says ${s.first}. \"You wouldn't have to do anything. Please don't do anything.\"\n\nYou have ${s.stake} silver in the business, and it has paid you ${s.paid} so far.\n\nEach day it pays about $r silver for every 100 you've put in, more as it does better. You can take your silver out whenever you like.", opts, 0xFFE8D0A0)
    }
    private fun paint(b: Building) {
        val c = listOf("Harbor blue", "Barn red", "Meadow green", "Honey gold", "Dusk violet", "Bone white", "Midnight", "Rose")
        g.dialog = Dialog("A new coat", "\"Now we're talking,\" says the wright, and gets out all the pots at once.", c.mapIndexed { i, n -> n to { q: Game -> q.stats["skim_paint"] = i; q.sound(Sfx.OK); q.say("Your skimmer is ${n.lowercase()} now."); q.dialog = null } } + listOf("Leave her as she is" to { _: Game -> counter(b) }), 0xFF9AE8F0)
    }
    /** The teacher's desk. */
    fun school() {
        val n = learned[townKey()] ?: 0; val done = g.stat("taught") == g.day + 1; val pupils = g.love.kids.count { !it.grown && g.love.stage(it) in 1..2 }
        g.dialog = Dialog("The School of ${g.townName()}", "Twenty small coats on twenty small hooks, and one on the floor.\n\nThe town has had $n morning${if (n == 1) "" else "s"} of lessons. Its shops earn ${min(40, n)}% more for it." + (if (pupils > 0) "\n\n${if (pupils == 1) "One of the pupils is yours" else "$pupils of the pupils are yours"}, and waving." else ""),
            listOf((if (done) "(You've taught today)" else "Teach this morning's lesson") to { q: Game -> if (!done) { q.stats["taught"] = q.day + 1; learned.merge(townKey(), 2) { a, b -> min(60, a + b) }; q.gainXp(12); q.sound(Sfx.BOOK)
                q.dialog = Dialog("The lesson", listOf("You draw a map of everywhere you've been. It takes up the whole wall. Somebody asks what's in the empty part, and you say that's the best question anyone's asked all year.", "You explain how a sigil works. Forty minutes later somebody at the back lights their own pencil, and is very proud, and slightly on fire.", "You tell them about the first night: the cold hearth, and nothing in your hands. Nobody fidgets. \"And then what?\" says someone. And then this, you say. Look out of the window.").random(q.rnd) + "\n\n(The town learns, and so do you.)", listOf("Class dismissed" to { z: Game -> z.dialog = null }), 0xFFC8E0A0) } }, "Leave them to it" to { q: Game -> q.dialog = null }), 0xFFC8E0A0)
    }

    fun write(o: DataOutputStream) { val l = shops.values.toList(); o.writeInt(1); o.writeInt(purse); o.writeInt(l.size); for (s in l) { o.writeLong(s.at); o.writeUTF(s.firm.name); o.writeUTF(s.owner); o.writeInt(s.since); o.writeLong(s.town); o.writeInt(s.stake); o.writeInt(s.paid); o.writeInt(s.last) }; val m = learned.toMap(); o.writeInt(m.size); for ((k, v) in m) { o.writeLong(k); o.writeInt(v) } }
    fun read(i: DataInputStream) { i.readInt(); purse = i.readInt(); repeat(i.readInt()) { val a = i.readLong(); val f = runCatching { Firm.valueOf(i.readUTF()) }.getOrDefault(Firm.BAKERY); val s = Shopfront(a, f, i.readUTF(), i.readInt(), i.readLong()); s.stake = i.readInt(); s.paid = i.readInt(); s.last = i.readInt(); shops[a] = s }; repeat(i.readInt()) { val k = i.readLong(); learned[k] = i.readInt() } }
}
