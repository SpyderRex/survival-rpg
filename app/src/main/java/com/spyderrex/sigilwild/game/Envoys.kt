package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Two people and a cart, from a young town to a big one and back. `state`: 0 on the way there, 1 loading, 2 on the way home. `since`, `until`: when that began and when it's over, in days. */
class Envoy(val id: Int, val from: Long, val to: Long, val name: String, val big: String, val way: Int, val who: List<Npc>, val want: List<Pair<Int, Int>>) {
    @Volatile var state = 0; @Volatile var since = 0f; @Volatile var until = 0f; @Volatile var got: List<Pair<Int, Int>> = emptyList(); var talked = false
    /** Where they go, as x, z and height, one for every pace or so. Worked out when somebody first wants to see them. */
    @Volatile var path: IntArray? = null
}

/**
 * A new town has nothing but what it can pick up. A great city has more than it knows what to do with. Once there's a road between them,
 * or rails, or a wagon yard at either end, the young town sends somebody to ask; and they come home with a full cart. You can meet them on the way.
 */
class Envoys(private val g: Game) {
    companion object { const val ROAD = 0; const val RAIL = 1; const val WAGON = 2; const val GATE = 3; const val TAG = -88001L; val HOW = listOf("by road", "by train", "by wagon", "through the Waygate") }
    val all = CopyOnWriteArrayList<Envoy>()
    private val r get() = g.rnd; private var next = 1; private var today = -1; private val now get() = g.day + g.time
    private class Seat(val key: Long, val name: String, val level: Int, val pop: Int, val stock: Inventory, val x: Float, val z: Float, val town: Town?, val main: Boolean)
    private fun seats(): List<Seat> { val l = ArrayList<Seat>(); if (g.hasHome && !g.towns.stranger) l += Seat(Game.pack(g.homeX, g.homeY, g.homeZ), g.townName(), max(0, Settlement.level(g)), g.pop(), g.stockpile, g.homeX + 0.5f, g.homeZ + 0.5f, null, g.towns.isMain(null)); for (t in g.towns.others) l += Seat(t.key, t.name, t.level, t.pop, t.stock, t.cx, t.cz, t, g.towns.isMain(t)); return l }

    // ------------------------------------------------------------------ who goes, and where
    /** How to get from one to the other, if there's any way at all: the one worth watching first. */
    private fun way(a: Seat, b: Seat): Int? {
        fun has(s: Seat, vararg p: Plan) = (s.town?.buildings ?: g.buildings).any { it.done && it.plan in p }
        if (!g.worlds.away && g.roads.joined(a.key, b.key)) return ROAD
        if (has(a, Plan.MAGLEV) && has(b, Plan.MAGLEV) || has(a, Plan.UNDERTRAIN) && has(b, Plan.UNDERTRAIN)) return RAIL
        if (has(a, Plan.CARAVAN) && has(b, Plan.CARAVAN)) return WAGON
        return if (has(a, Plan.WAYGATE) && has(b, Plan.WAYGATE)) GATE else null
    }
    /** What a town that size keeps running out of. */
    private fun needs(s: Seat): List<Pair<Int, Int>> = when (s.level) {
        0, 1 -> listOf(B.PLANKS to 48, B.COBBLE to 48, B.LOG to 24, B.GLASS to 8, I.BREAD to 8, I.IRON to 8)
        2 -> listOf(B.STONE_BRICK to 48, B.ROOF_TILES to 32, B.GLASS to 16, I.IRON to 16, B.PLANKS to 48, I.CLOTH to 4)
        3 -> listOf(B.STONE_BRICK to 64, I.STEEL to 8, B.GLASS to 24, I.BRASS_INGOT to 6, I.COAL to 24, I.CLOTH to 8)
        else -> listOf(I.STEEL to 16, I.BRASS_INGOT to 12, B.SKYGLASS to 16, I.AETHER to 4, I.COAL to 48, B.STONE_BRICK to 96)
    }.filter { (id, n) -> s.stock.count(id) < n }
    private fun has(s: Seat, id: Int) = s.stock.count(id) + (if (s.main && !g.worlds.away) g.works.yard.count(id) else 0)
    /** What a city would never miss. */
    private fun spare(s: Seat, id: Int, n: Int) = min(n, (has(s, id) - 8) / 2).coerceAtLeast(0)
    private fun match(a: Seat, l: List<Seat>): Triple<Seat, Int, List<Pair<Int, Int>>>? {
        val want = needs(a); if (want.isEmpty()) return null
        return l.filter { it.key != a.key && it.level > a.level && it.level >= 3 }.mapNotNull { b -> val w = way(a, b) ?: return@mapNotNull null; val q = want.filter { (id, n) -> spare(b, id, n) >= max(2, n / 4) }.take(4); if (q.isEmpty()) null else Triple(b, w, q) }
            .maxByOrNull { (b, _, q) -> q.size * 200f + b.level * 60f - sqrt(g.dist2(a.x, a.z, b.x, b.z)) * 0.2f }
    }
    private fun dawn() {
        if (g.towns.stranger) return; val l = seats(); if (l.size < 2) return
        for (a in l.sortedBy { it.level * 100 + it.pop }) { if (all.size >= 5) return; if (a.level > 4 || a.pop < 2 || all.any { it.from == a.key } || g.day < g.stat("envoy_${a.key}")) continue; go(a, l) }
    }
    private fun go(a: Seat, l: List<Seat>): Boolean {
        val (b, w, q) = match(a, l) ?: return false; val d = sqrt(g.dist2(a.x, a.z, b.x, b.z)); val pick = (a.town?.npcs ?: g.npcs).filter { !it.following && it.home == 0L && !it.small && !g.love.isDear(it) }.shuffled(r).take(2)
        // they're away from their work, but not from your books: it's their likeness that walks
        val who = pick.map { Npc(it.name, it.trade, it.look, 0, 0, true) }.ifEmpty { listOf(Npcs.make(r), Npcs.make(r)) }
        val e = Envoy(next++, a.key, b.key, a.name, b.name, w, who, q); e.since = now; e.until = now + trip(e, d); all += e; g.stats["envoy_${a.key}"] = g.day + (if (a.level < 2) 2 else 3) + r.nextInt(2)
        val s = "${who[0].first}${if (who.size > 1) " and ${who[1].first}" else ""} ${if (who.size > 1) "have" else "has"} set out from ${a.name} for ${b.name}, ${HOW[w]}, to ask for ${list(q)}."; g.kin.tell(s); if (all.size == 1 || r.nextFloat() < 0.4f) g.say(s); g.bump("envoys"); g.saveRequested = true
        g.tip("envoys", "Your younger towns send envoys to your big cities for whatever they're short of, once there's a road, a railway or a pair of wagon yards between them. You might meet them on the way. The Cities page in the Journal shows who's out, and what they've gone for."); return true
    }
    /** From the Journal: somebody could go now, couldn't they? */
    fun ask(t: Town?) {
        val l = seats(); val a = l.firstOrNull { it.town === t } ?: return
        if (all.any { it.from == a.key }) { g.say("There's somebody on the road from ${a.name} already."); return }
        if (l.none { it.key != a.key && it.level > a.level && it.level >= 3 }) { g.say("There's no town of yours big enough to have anything over. That takes a Town, at least, and one bigger than ${a.name}."); return }
        if (l.none { it.key != a.key && it.level > a.level && it.level >= 3 && way(a, it) != null }) { g.say("There's no way to get a cart from ${a.name} to a bigger town yet. It takes a road, a station in each, or a Caravan Yard in each."); return }
        if (needs(a).isEmpty()) { g.say("${a.name} has all it needs just now."); return }
        if (!go(a, l)) g.say("Nobody has enough to spare of what ${a.name} needs.")
    }
    fun list(l: List<Pair<Int, Int>>) = l.map { "${it.second} ${I.name(it.first)}" }.let { if (it.size < 2) it.firstOrNull() ?: "nothing" else it.dropLast(1).joinToString(", ") + " and " + it.last() }

    // ------------------------------------------------------------------ there and back
    private fun trip(e: Envoy, d: Float): Float = when (e.way) { ROAD -> max(0.06f, (route(e)?.let { it.size / 3 * 1f } ?: d) / 4000f); WAGON -> max(0.06f, d * 1.15f / 3600f); RAIL -> 0.05f + d / 24000f; else -> 0.04f }
    private fun advance(e: Envoy) {
        val l = seats(); val a = l.firstOrNull { it.key == e.from }; val b = l.firstOrNull { it.key == e.to }; if (a == null || b == null) { gone(e); return }
        var guard = 0; while (now >= e.until && guard++ < 4) { val t = e.until; when (e.state) {
            0 -> { e.state = 1; e.since = t; e.until = t + 0.05f }
            1 -> { val got = ArrayList<Pair<Int, Int>>(); for ((id, n) in e.want) { val k = spare(b, id, n); if (k <= 0) continue; val f = min(k, b.stock.count(id)); b.stock.remove(id, f); if (k > f && b.main && !g.worlds.away) g.works.take(id, k - f); got += id to k }
                e.got = got; e.state = 2; e.since = t; e.until = t + trip(e, sqrt(g.dist2(a.x, a.z, b.x, b.z))) }
            else -> { home(e, a, b); return } } }
    }
    private fun home(e: Envoy, a: Seat, b: Seat) {
        gone(e); if (e.got.isEmpty()) { g.kin.tell("${e.who[0].first} came home to ${a.name} with an empty cart. ${b.name} had nothing to spare."); return }
        for ((id, n) in e.got) a.stock.add(id, n); val load = e.got.sumOf { it.second }
        // a full cart is the better part of a building
        val v = min(120, 18 + load / 2) * 10; if (a.town == null) g.folk.lend(v / 10f) else a.town.effort = min(4000, a.town.effort + v); b.stock.add(I.SILVER, 4 + load / 10); g.bump("envoys_home"); g.gainXp(6); g.saveRequested = true
        val s = "${a.name}'s envoys are home from ${b.name} with ${list(e.got)}."; g.kin.tell(s); if (a.town == null && g.dist2(a.x, a.z, g.player.x, g.player.z) < 90f * 90f) { g.say(s); g.sound(Sfx.CHEER, a.x, a.z, 1f, 0.6f) }
    }
    private fun gone(e: Envoy) { all.remove(e); g.mobs.removeAll { it.quarry == TAG && it.npc in e.who } }

    private var tick = 1f
    fun step(dt: Float) {
        if (all.isNotEmpty() && g.started && !g.space.active && !g.deep.active) for (e in all) walk(e, dt)
        tick -= dt; if (tick > 0f) return; tick = 0.7f
        if (today < 0) today = g.day - 1; if (g.day != today) { today = g.day; dawn() }
        for (e in all) if (now >= e.until) advance(e)
    }
    /** A quarter of a day, while the game was shut. */
    fun pass(morning: Boolean) { if (morning) { today = g.day; dawn() }; for (e in all) if (now >= e.until) advance(e) }
    /** You're off to another world: they'll be home before you know it. */
    fun leaving() { for (e in all.toList()) { val l = seats(); val a = l.firstOrNull { it.key == e.from }; val b = l.firstOrNull { it.key == e.to }; if (a == null || b == null) { gone(e); continue }; if (e.state < 2) { e.state = 1; e.until = now; e.got = e.want.map { (id, n) -> id to spare(b, id, n).also { k -> b.stock.remove(id, min(k, b.stock.count(id))) } }.filter { it.second > 0 } }; home(e, a, b) }; clear() }
    fun clear() { all.clear(); today = -1 }

    // ------------------------------------------------------------------ on the road
    /** The way they go: along the road, from town to town, or straight over the hills. */
    private fun route(e: Envoy): IntArray? {
        e.path?.let { return it }; val out = ArrayList<Int>()
        if (e.way == ROAD) { val from = hashMapOf<Long, Pair<Long, Road>>(); val q = ArrayDeque(listOf(e.from)); val seen = hashSetOf(e.from)
            while (q.isNotEmpty() && e.to !in seen) { val c = q.removeFirst(); for (x in g.roads.all) if (!x.street && x.done) { val o = if (x.a == c) x.b else if (x.b == c) x.a else continue; if (seen.add(o)) { from[o] = c to x; q += o } } }
            if (e.to !in seen) return null; val legs = ArrayList<Pair<Road, Boolean>>(); var c = e.to; while (c != e.from) { val (p, x) = from[c] ?: return null; legs += x to (x.a == p); c = p }; legs.reverse()
            for ((x, fwd) in legs) for (k in 0 until x.n) { val i = if (fwd) k else x.n - 1 - k; out += x.x(i); out += x.z(i); out += x.h(i) + 1 } }
        else if (e.way == WAGON) { val l = seats(); val a = l.firstOrNull { it.key == e.from } ?: return null; val b = l.firstOrNull { it.key == e.to } ?: return null; val d = sqrt(g.dist2(a.x, a.z, b.x, b.z)); val n = max(2, d.toInt()); val gen = g.world.gen; for (k in 8..n - 8) { val x = floor(a.x + (b.x - a.x) * k / n).toInt(); val z = floor(a.z + (b.z - a.z) * k / n).toInt(); out += x; out += z; out += max(gen.height(x, z), gen.waterLevel(x, z)) + 1 } }
        else return null
        return if (out.size < 9) null else out.toIntArray().also { e.path = it }
    }
    /** Where the cart is this moment, and which way it's pointing; or null if there's nothing to see. */
    fun cart(e: Envoy): FloatArray? {
        if (e.state == 1 || e.way == RAIL || e.way == GATE) return null; val p = route(e) ?: return null; val n = p.size / 3; var u = ((now - e.since) / (e.until - e.since).coerceAtLeast(0.001f)).coerceIn(0f, 1f); if (e.state == 2) u = 1f - u
        val s = u * (n - 1); val i = s.toInt().coerceIn(0, n - 2); val f = s - i; val a = max(0, i - 2); val b = min(n - 1, i + 3); val back = if (e.state == 2) -1f else 1f
        val yaw = atan2((p[b * 3 + 1] - p[a * 3 + 1]) * back, (p[b * 3] - p[a * 3]) * back); return floatArrayOf(p[i * 3] + (p[i * 3 + 3] - p[i * 3]) * f + 0.5f, p[i * 3 + 2] + (p[i * 3 + 5] - p[i * 3 + 2]) * f, p[i * 3 + 1] + (p[i * 3 + 4] - p[i * 3 + 1]) * f + 0.5f, yaw)
    }
    private fun walk(e: Envoy, dt: Float) {
        val c = cart(e); val pl = g.player; val near = c != null && !g.underground && g.sea.layer == 0 && g.dist2(c[0], c[2], pl.x, pl.z) < 52f * 52f && g.world.ready(floor(c[0]).toInt(), floor(c[2]).toInt())
        if (!near) { if (e.talked || g.mobs.any { it.quarry == TAG && it.npc in e.who }) g.mobs.removeAll { it.quarry == TAG && it.npc in e.who }; return }
        for ((i, n) in e.who.withIndex()) { val side = if (i == 0) 1.25f else -1.25f; val lead = if (i == 0) 1.7f else 0.4f; val x = c!![0] + cos(c[3]) * lead - sin(c[3]) * side; val z = c[2] + sin(c[3]) * lead + cos(c[3]) * side
            val m = g.mobs.firstOrNull { it.npc === n && !it.dead } ?: Mob(MobType.SURVIVOR, x, c[1] + 0.1f, z).also { it.npc = n; it.quarry = TAG; it.homeX = x; it.homeZ = z; g.mobs.add(it) }
            m.hp = m.maxHp; if (m.attend > 0f) { m.hasGoal = false; continue }; val d = g.dist2(m.x, m.z, x, z); if (d > 9f * 9f || m.noWay > 2.5f) { m.x = x; m.z = z; m.y = c[1] + 0.1f; m.noWay = 0f; m.settle() }
            m.goalX = x + cos(c[3]) * 2f; m.goalZ = z + sin(c[3]) * 2f; m.goalR = 0.6f; m.hasGoal = true; m.rest = 0 }
        if (!e.talked && r.nextFloat() < dt * 0.12f) { e.talked = true; g.mobs.firstOrNull { it.npc === e.who[0] && !it.dead }?.let { g.townlife.say(it, (if (e.state == 2) listOf("They gave us more than we asked for!", "Mind that pothole. There's glass in here.", "Home by supper.") else listOf("How much farther is ${e.big}?", "Ask for the planks first. Then the glass.", "What do we say if they say no?")).random(r)) } }
    }
    fun talk(m: Mob, n: Npc) {
        val e = all.firstOrNull { n in it.who } ?: return; m.attend = 4f; val c = cart(e); val left = ((e.until - now) * g.dayLength * g.dayMul()).toInt().coerceAtLeast(0)
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val id = "envoy_help_${e.id}"
        if (e.state == 0) { val gift = e.want.firstOrNull { (i, k) -> g.inv.count(i) >= k }; if (gift != null) o += "Here, have these: ${I.many(gift.second, gift.first)}" to { q: Game -> if (q.inv.remove(gift.first, gift.second)) { e.got = e.got + gift; val l = seats(); l.firstOrNull { it.key == e.from }?.let { a -> a.stock.add(gift.first, gift.second); if (a.town == null) q.folk.lend(20f) else a.town.effort = min(4000, a.town.effort + 200) }; q.gainXp(12); q.bump("kindness"); q.sound(Sfx.QUEST); q.dialog = Dialog(n.name, "They look at it, and at each other, and at you.\n\n\"Well,\" says ${n.first}. \"That's half the day saved.\"\n\n(It's gone home to ${e.name}. They'll go on for the rest.)", listOf("Safe journey" to { z: Game -> z.dialog = null; m.attend = 0f }), 0xFF9AE08A) } } }
        else if (g.stat(id) == 0) o += "Let me walk with you a while" to { q: Game -> q.stats[id] = 1; q.dialog = null; m.attend = 0f; q.blessT = max(q.blessT, 240f); q.hunger = min(100f, q.hunger + 20f); q.say("They share their bread with you, and most of their opinions.") }
        o += "Safe journey" to { q: Game -> q.dialog = null; m.attend = 0f }
        g.dialog = Dialog("${n.name}, of ${e.name}", (if (e.state == 2) "\"Look at it all!\" says ${n.first}, patting the cart. \"${list(e.got).replaceFirstChar { it.uppercase() }}. ${e.big} never even asked what we wanted it for. They've got a room just for glass.\"" else "\"We're going to ${e.big},\" says ${n.first}, \"to ask if they've any ${I.name(e.want[0].first).lowercase()} to spare. You should see how much we need. You should see how much they've got.\"") + "\n\n(${if (e.state == 2) "They're taking it home to ${e.name}, where it'll go straight into the next roof." else "They've been sent from ${e.name} for ${list(e.want)}."} About ${if (left < 90) "a minute" else "${left / 60} minutes"} to go.)", o, 0xFF9AE08A)
        if (c == null) g.dialog = null
    }
    fun line(e: Envoy): String = when (e.state) { 0 -> "${e.name} → ${e.big}, ${HOW[e.way]}, for ${list(e.want)}"; 1 -> "In ${e.big}, loading up for ${e.name}"; else -> "${e.big} → ${e.name}, ${HOW[e.way]}, with ${list(e.got)}" }
    fun markers(out: ArrayList<Game.Place>) { for (e in all) cart(e)?.let { c -> out += Game.Place("Envoys: ${line(e)}", "➜", c[0], c[2], 0xFF9AE08A, Game.PlaceKind.CACHE) } }

    // ------------------------------------------------------------------ kept in the save
    private fun goods(o: DataOutputStream, l: List<Pair<Int, Int>>) { o.writeInt(l.size); for ((a, b) in l) { o.writeInt(a); o.writeInt(b) } }
    private fun goods(i: DataInputStream) = (0 until i.readInt()).map { i.readInt() to i.readInt() }
    fun write(o: DataOutputStream) { o.writeInt(1); o.writeInt(next); o.writeInt(today); val l = all.toList(); o.writeInt(l.size); for (e in l) { o.writeInt(e.id); o.writeLong(e.from); o.writeLong(e.to); o.writeUTF(e.name); o.writeUTF(e.big); o.writeInt(e.way); o.writeInt(e.who.size); for (n in e.who) { o.writeUTF(n.name); o.writeInt(n.trade.ordinal); o.writeInt(n.look) }; goods(o, e.want); goods(o, e.got); o.writeInt(e.state); o.writeFloat(e.since); o.writeFloat(e.until) } }
    fun read(i: DataInputStream) { all.clear(); i.readInt(); next = i.readInt(); today = i.readInt(); repeat(i.readInt()) { val e = Envoy(i.readInt(), i.readLong(), i.readLong(), i.readUTF(), i.readUTF(), i.readInt(), (0 until i.readInt()).map { Npc(i.readUTF(), Trade.entries[i.readInt().coerceIn(0, Trade.entries.size - 1)], i.readInt(), 0, 0, true) }, goods(i)); e.got = goods(i); e.state = i.readInt(); e.since = i.readFloat(); e.until = i.readFloat(); all += e } }
}
