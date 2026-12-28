package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** A child of two of your people. */
class Little(val name: String, val girl: Boolean, val look: Int, val born: Int) { val first get() = name.substringBefore(' '); val npc = Npc(name, Trade.FORAGER, look, 0, 0, true).also { it.hutBuilt = true; it.small = true } }

/**
 * The people of your towns have lives of their own: they fall for each other, marry, have children, and the children grow up, take a
 * trade and move into a house down the street. It all happens whether you're looking or not, and word of it gets round.
 */
class Kin(private val g: Game) {
    companion object {
        /** Days old: walking about, helping out, and grown. */
        const val WALK = 3; const val HELP = 9; const val GROWN = 16
        val girls = listOf("Isa", "Mira", "Tansy", "Linnet", "Odile", "Pippa", "Sorrel", "Vela", "Hazel", "Juno", "Elsie", "Clover", "Marigold", "Nettie", "Posy", "Thea", "Wilda", "Ivy", "Opal", "Runa")
        val boys = listOf("Alder", "Finch", "Rowan", "Teo", "Ansel", "Perrin", "Linden", "Milo", "Hale", "Jasper", "Otis", "Sparrow", "Bertil", "Corin", "Emmet", "Gale", "Heath", "Moss", "Soren", "Tamas")
    }
    /** What's been happening, newest first. */
    val news = CopyOnWriteArrayList<Pair<Int, String>>()
    fun tell(s: String) { news.add(0, g.day to s); while (news.size > 40) news.removeAt(news.size - 1) }

    fun couples(l: List<Npc>) = l.count { it.little != null && it.mate != null }
    fun children(l: List<Npc>) = l.sumOf { it.little?.size ?: 0 }
    fun small(n: Npc?) = n != null && n.small
    /** Free to fall for somebody, and not for you. */
    private fun single(n: Npc) = n.mate == null && !n.small && !n.following && n.name != "Ixa" && !g.love.spoken(n)
    private fun last(n: Npc) = n.name.substringAfter(' ', "")

    /** So many days in the life of the people of one town. */
    fun live(people: List<Npc>, days: Int, town: String, quiet: Boolean = false) {
        if (g.towns.stranger) return; val r = g.rnd
        for (k in days - 1 downTo 0) { val day = g.day - k
            // somebody has noticed somebody
            val free = people.filter { single(it) }
            if (free.size >= 2 && r.nextFloat() < min(0.75f, 0.18f + free.size * 0.02f)) { val a = free.random(r); val she = g.love.she(a); val same = r.nextFloat() < 0.08f
                val b = free.filter { it !== a && it.first != a.first && it.race == a.race && it.cave == a.cave && (g.love.she(it) == she) == same && !(it.homegrown && a.homegrown && last(it) == last(a)) }.randomOrNull(r)
                if (b != null) { a.mate = b; b.mate = a; a.wed = day; b.wed = day; a.little = CopyOnWriteArrayList(); g.bump("weddings"); say(town, "${a.first} and ${b.first} were married" + (if (g.buildings.any { it.plan == Plan.SHRINE && it.done }) " at the Shrine" else "") + ".", quiet) } }
            // somebody new
            val all = children(people); if (all < 3 + min(24, people.size / 8)) for (a in people) { val l = a.little ?: continue; val b = a.mate ?: continue; if (day - a.wed < 2 || l.size >= 3 || l.any { day - it.born < 6 } || r.nextFloat() > 0.09f) continue
                val girl = r.nextBoolean(); val taken = l.map { it.first }; val nm = (if (girl) girls else boys).filter { it !in taken }.random(r); val c = Little("$nm ${last(a).ifEmpty { last(b) }}".trim(), girl, r.nextInt(1 shl 20) or (a.look and 0xFF000000.toInt()), day); l.add(c); g.bump("births")
                say(town, "${a.first} and ${b.first} have ${if (girl) "a daughter" else "a son"}: $nm.", quiet); break }
            // and somebody not so new any more
            for (a in people.toList()) { val l = a.little ?: continue; val c = l.firstOrNull { day - it.born >= GROWN } ?: continue; l.remove(c)
                // a full city sends its young out into the world, and has room for more of them
                if (people.size + up.size >= 250) { g.mobs.firstOrNull { it.npc === c.npc }?.let { it.dead = true; it.deathT = 0.79f }; g.bump("grown"); say(town, "${c.first}, ${a.first}'s ${if (c.girl) "girl" else "boy"}, is grown, and has set off to see the world.", quiet); continue }
                val t = if (r.nextFloat() < 0.5f) (if (r.nextBoolean()) a else a.mate ?: a).trade else Trade.entries.random(r); val n = Npc(c.name, t, c.look, 0, 0, true); n.hutBuilt = true; n.homegrown = true; n.lastWorkDay = g.day; up += n; g.mobs.firstOrNull { it.npc === c.npc }?.let { it.dead = true; it.deathT = 0.79f }
                g.bump("grown"); say(town, "${c.first}, ${a.first}'s ${if (c.girl) "girl" else "boy"}, is grown, and ${g.towns.article(t.title.lowercase())} now.", quiet) }
            if (up.isNotEmpty()) { g.npcs.addAll(up); up.clear() }
        }
    }
    private val up = ArrayList<Npc>()
    private fun say(town: String, s: String, quiet: Boolean) { tell("$town: $s"); if (!quiet && !g.towns.elsewhere) { g.say(s); g.tip("kin", "Two of your people have married! Your townspeople fall in love, start families and raise children, in every town of yours. The Cities page in the Journal keeps the news.") } }

    /** A line about somebody's family, for when you talk to them. */
    fun line(n: Npc): String? { val m = n.mate ?: return null; val l = n.little ?: m.little ?: return "Married to ${m.first}."; return "Married to ${m.first}." + (if (l.isEmpty()) "" else if (l.size == 1) " They have ${if (l[0].girl) "a girl" else "a boy"}, ${l[0].first}." else " Their children are ${l.dropLast(1).joinToString(", ") { it.first }} and ${l.last().first}.") }

    // ------------------------------------------------------------------ underfoot
    private var tick = 2f
    fun step(dt: Float) {
        tick -= dt; if (tick > 0f) return; tick = 0.8f
        if (!g.hasHome || g.deep.active || g.underground || g.space.active) return
        val here = g.atCamp(); val out = g.mobs.filter { it.npc?.small == true && !it.dead }
        for (m in out) { m.hp = m.maxHp; val c = m.little ?: continue; m.build = if (g.day - c.born < HELP) 0.6f else 0.8f; if (!here || g.isNight || m.distTo(g.player) > 60f || g.npcs.none { it.little?.contains(c) == true }) { m.dead = true; m.deathT = 0.79f; continue }
            if (g.rnd.nextFloat() > 0.3f) continue
            // games have rules, and the rules are mostly running
            val o = out.randomOrNull(g.rnd); val a = g.rnd.nextFloat() * 6.28f; val park = g.buildings.filter { (it.plan == Plan.PARK || it.plan == Plan.PLAZA || it.plan == Plan.SCHOOL) && it.done && g.dist2(it.cx, it.cz, m.x, m.z) < 60f * 60f }.randomOrNull(g.rnd)
            val (x, z) = if (o != null && o !== m && g.rnd.nextFloat() < 0.5f) o.x to o.z else if (park != null && g.rnd.nextFloat() < 0.6f) park.cx to park.cz else m.homeX to m.homeZ; val r = 1f + g.rnd.nextFloat() * 5f; val gx = x + cos(a) * r; val gz = z + sin(a) * r
            if (Sense.ground(g.world, gx, gz)) { m.goalX = gx; m.goalZ = gz; m.goalR = 1f; m.hasGoal = true }; if (m.noWay > 4f) { m.hasGoal = false; m.noWay = 0f } }
        if (!here || g.isNight || g.weatherAmt > 0.6f || out.size >= 5) return
        val c = g.npcs.flatMap { it.little ?: emptyList() }.filter { c -> g.day - c.born >= WALK && out.none { it.little === c } }.randomOrNull(g.rnd) ?: return
        val p = g.player; val b = g.buildings.filter { it.done && (it.plan.housing > 0 || it.plan == Plan.PARK || it.plan == Plan.PLAZA || it.plan == Plan.SCHOOL) && g.dist2(it.cx, it.cz, p.x, p.z).let { d -> d > 12f * 12f && d < 44f * 44f } }.randomOrNull(g.rnd) ?: return
        val a = g.rnd.nextFloat() * 6.28f; val x = b.cx + cos(a) * (b.plan.w / 2f + 2f); val z = b.cz + sin(a) * (b.plan.d / 2f + 2f); if (!g.world.ready(floor(x).toInt(), floor(z).toInt()) || !Sense.ground(g.world, x, z)) return
        g.mobs.add(Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = c.npc; it.little = c; it.homeX = b.cx; it.homeZ = b.cz; it.build = if (g.day - c.born < HELP) 0.6f else 0.8f })
    }
    /** Talking to a child of the town. */
    fun talk(m: Mob) {
        val c = m.little ?: return; val folks = g.npcs.firstOrNull { it.little?.contains(c) == true }; val r = Math.floorMod(c.look + g.day, 9)
        val say = listOf("\"Are you the one with the ship? I'm going to have a ship. Mine's going to be bigger, and it's going to have a slide.\"", "\"We're playing Hollows. You can be a Hollow. You just have to forget everything and go 'ooooh'.\"", "\"I counted all the lamps on our street. There's loads.\"", "\"My tooth came out! Look! No, I dropped it. Help me look.\"", "\"${folks?.first ?: "Mama"} says you built all this. Did you build the hill?\"",
            "\"If you go really fast on the train, do you get there before you left?\"", "\"I know a secret. There's a frog in the well. He's called Gerald.\"", "\"When it's dark I'm not scared. I'm just awake.\"", "\"Can I hold the sword? Can I hold it if you hold it too?\"")[r]
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        opts += "Ask me a riddle, then" to { q: Game -> q.wits.fromChild(c.first) }
        if (g.inv.count(I.TOY) > 0) opts += "Here, have a wooden goose" to { q: Game -> if (q.inv.remove(I.TOY, 1)) { q.dialog = Dialog(c.first, "${c.first} holds it very carefully, in both hands, and walks away without a word. From round the corner there's a shriek of joy, and then honking.", listOf("Heh" to { z: Game -> z.dialog = null }), 0xFFFFC890); q.gainXp(4); q.sound(Sfx.GIGGLE) } }
        opts += "Off you go" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("${c.first}, ${if (g.day - c.born < HELP) "a child" else "nearly grown"} of ${g.townName()}", say + (if (folks != null) "\n\n(${folks.first} and ${folks.mate?.first ?: "nobody"}'s ${if (c.girl) "girl" else "boy"}, ${g.love.many(g.day - c.born, "day")} old.)" else ""), opts, 0xFFFFC890)
    }

    // ------------------------------------------------------------------ kept in the save
    private fun everyone() = g.npcs + g.towns.others.flatMap { it.npcs }
    fun write(o: DataOutputStream) {
        o.writeInt(1); val l = everyone(); val here = HashSet(l); val w = l.filter { it.mate != null && (it.little != null || it.mate !in here) }; o.writeInt(w.size)
        for (n in w) { val m = n.mate!!; o.writeUTF(n.name); o.writeInt(n.look); o.writeUTF(m.name); o.writeInt(m.look); o.writeInt(n.wed); o.writeBoolean(n.little != null); val k = (n.little ?: emptyList<Little>()).toList(); o.writeInt(k.size); for (c in k) { o.writeUTF(c.name); o.writeBoolean(c.girl); o.writeInt(c.look); o.writeInt(c.born) } }
        val h = l.filter { it.homegrown }; o.writeInt(h.size); for (n in h) { o.writeUTF(n.name); o.writeInt(n.look) }
        val s = news.toList(); o.writeInt(s.size); for ((d, t) in s) { o.writeInt(d); o.writeUTF(t) }
    }
    fun read(i: DataInputStream) = read(i, true)
    /** `all`: the news too. Somebody whose other half is on another world is still married to them. */
    fun read(i: DataInputStream, all: Boolean) {
        i.readInt(); val by = everyone().associateBy { key(it) }
        repeat(i.readInt()) { val an = i.readUTF(); val al = i.readInt(); val bn = i.readUTF(); val bl = i.readInt(); val wed = i.readInt(); val keeps = i.readBoolean(); val l = CopyOnWriteArrayList<Little>(); repeat(i.readInt()) { l.add(Little(i.readUTF(), i.readBoolean(), i.readInt(), i.readInt())) }
            val a = by["$an|$al"] ?: return@repeat; val b = by["$bn|$bl"] ?: Npc(bn, Trade.FORAGER, bl, 0, 0, true); a.mate = b; b.mate = a; a.wed = wed; b.wed = wed; if (keeps) a.little = l else if (b.little == null) b.little = CopyOnWriteArrayList() }
        repeat(i.readInt()) { by[i.readUTF() + "|" + i.readInt()]?.homegrown = true }
        val old = ArrayList<Pair<Int, String>>(); repeat(i.readInt()) { old += i.readInt() to i.readUTF() }; if (all) { news.clear(); news.addAll(old) }
    }
    private fun key(n: Npc) = n.name + "|" + n.look
    /** Back together: whoever was away finds their own again. */
    fun relink() { val by = everyone().associateBy { key(it) }; for (n in by.values) { val m = n.mate ?: continue; val r = by[key(m)] ?: continue; if (r !== m) { if (r.little == null && n.little == null) r.little = m.little; n.mate = r }; if (r.mate !== n) r.mate = n } }
}
