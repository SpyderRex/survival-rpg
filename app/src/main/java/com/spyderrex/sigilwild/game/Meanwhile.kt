package com.spyderrex.sigilwild.game

import kotlin.math.max
import kotlin.math.min

/**
 * Life goes on while the game's shut. There's no server, and nothing runs while you're away: the save remembers when you left, and when
 * you come back the days since are lived through all at once, in every town of yours, on every world, at every works and aboard every ship.
 * Nobody comes to any harm in it. No raids, no wars, no hunger, and nothing you dropped goes missing; anything that needs you waits for you.
 */
class Meanwhile(private val g: Game) {
    companion object {
        const val NORMAL = 0; const val SLOW = 1; const val FAST = 2; const val OFF = 3
        val NAMES = listOf("Normal", "Slow", "Fast", "Off"); val ORDER = listOf(OFF, SLOW, NORMAL, FAST)
        val SAYS = listOf("About a day for every hour you're away, for the first eight. After that, days go by more and more slowly.", "About half as much happens as at Normal.", "About twice as much happens as at Normal.", "Everything waits exactly as you left it.")
        /** How many days have gone by in so many hours. A night away is worth a good deal, and a week is worth more, but never so much that there's nothing left for you to do. */
        fun days(hours: Float, pace: Int): Int {
            if (pace == OFF || hours < 0.7f) return 0; val h = min(hours, 24f * 400f)
            val d = if (h <= 8f) h else if (h <= 24f) 8f + (h - 8f) / 2f else if (h <= 168f) 16f + (h - 24f) / 8f else 34f + (h - 168f) / 24f
            return (d * (if (pace == SLOW) 0.5f else if (pace == FAST) 2f else 1f) + 0.3f).toInt().coerceIn(0, 60)
        }
        private fun some(k: Int, s: String) = if (k == 1) "${if (s == "hour") "an" else "a"} $s" else "$k ${s}s"
        fun span(h: Float): String { val m = (h * 60).toInt(); return if (m < 100) "about $m minutes" else if (h < 36f) "about ${some((h + 0.5f).toInt(), "hour")}" else if (h < 24f * 13) "about ${some((h / 24f + 0.5f).toInt(), "day")}" else if (h < 24f * 60) "about ${some((h / 168f + 0.5f).toInt(), "week")}" else "a long time" }
    }
    var pace: Int get() = g.stat("away_pace").coerceIn(0, 3); set(v) { g.stats["away_pace"] = v }
    /** True while the days are going by: nobody's at the door, nothing's said aloud, and nobody picks a fight. */
    @Volatile var on = false; private set
    /** Hours between the last time this was saved and now. */
    @Volatile var hours = 0f
    /** Good news of all kinds, kept back a little so that it doesn't all come at once. */
    @Volatile var hold = 0f
    @Volatile var trouble: Exception? = null
    /** Told how it's getting on: which day, and out of how many. */
    @Volatile var going: ((Int, Int) -> Unit)? = null
    private val heard = ArrayList<String>(); private var xp = 0
    fun hear(s: String) { if (heard.size < 90 && !s.startsWith("+") && !s.startsWith("Day ") && s !in heard) heard += s }
    fun learn(n: Int) { xp += n }

    /** How things stood. */
    private class Town1(val name: String, val level: Int, val pop: Int, val built: Map<Plan, Int>)
    private class Then(g: Game) {
        val towns = LinkedHashMap<Long, Town1>().also { m ->
            if (g.hasHome) m[Game.pack(g.homeX, g.homeY, g.homeZ)] = Town1(g.townName(), Settlement.level(g), g.pop(), g.buildings.filter { it.done }.groupingBy { it.plan }.eachCount())
            for (t in g.towns.others) m[t.key] = Town1(t.name, t.level, t.pop, t.buildings.filter { it.done }.groupingBy { it.plan }.eachCount()) }
        val goods = HashMap<Int, Int>().also { m -> fun add(i: Inventory) { for (k in 0 until i.size) if (i.counts[k] > 0 && !Gear.isGear(i.ids[k])) m.merge(i.ids[k], i.counts[k], Int::plus) }; if (g.hasHome) add(g.stockpile); for (t in g.towns.others) add(t.stock); if (g.works.here || g.works.yard.size > 0) add(g.works.yard) }
        val out = g.colonies.list.associate { it.id to (it.stage to it.pop) }; val posts = g.frontier.posts.associate { it.id to it.stage }; val ships = g.ships.all.filter { !it.hired }.map { it.id }.toSet(); val digs = g.works.digs.associate { it.id to it.stage }
        val silver = g.inv.count(I.SILVER); val season = g.season; val stats = listOf("weddings", "births", "grown", "supply_runs", "charted", "dams", "roads_built", "envoys_home").associateWith { g.stat(it) }
        val lines = g.kin.news.size
    }

    /** Is there anybody anywhere for time to pass for? */
    private val anyone get() = g.hasHome || g.towns.others.isNotEmpty() || g.colonies.list.isNotEmpty() || g.frontier.posts.isNotEmpty()
    /** You're back. */
    fun returned(h: Float = hours): Int {
        hours = 0f; val n = days(h, pace); if (n < 1 || !anyone || g.tutor.on || g.needsHero || g.space.foes.isNotEmpty() && g.space.active || g.raiding || g.realms.field != null || g.rail.riding) return 0
        synchronized(g.saveLock) { pass(n, h) }; return n
    }
    fun pass(n: Int, h: Float) {
        val was = Then(g); val t0 = g.time; val d0 = g.day; val xp0 = g.dialog; val ground = !g.space.active && !g.deep.active && !g.voyage.lifting && !g.voyage.landing; heard.clear(); xp = 0; on = true
        try {
            holdOff(n); if (ground) survey(); var since = 0
            for (k in 1..n) {
                g.day++; since++; try { going?.invoke(k, n) } catch (_: Exception) {}
                // ships and the people aboard them keep hours; everything else is done by nightfall
                for (q in 0 until 4) { g.time = 0.02f + q * 0.25f; g.ships.pass(q == 0); g.colonies.pass(q == 0); if (ground) g.envoys.pass(q == 0) }
                g.time = t0; g.frontier.pass(); g.peoples.pass(); g.stars.pass(); if (ground) { g.neighbors.pass(); g.overnight() }
                if (since == 4 || k == n) { if (ground) live(since); since = 0 }
                g.dialog = null; g.reading = null
            }
        } catch (e: Exception) { trouble = e } finally { on = false; g.time = t0; g.dialog = xp0 }
        // what you'd have learned from it, up to a point: there have to be some levels left for you to earn yourself
        if (xp > 0) g.gainXp(min(xp, 6 + g.level * 7)); xp = 0
        // whatever was creeping up on you has lost interest
        g.mobs.removeAll { m -> m.type.hostile && !m.type.boss && !m.dead && m.npc == null }; g.graceT = max(g.graceT, 8f)
        for (q in g.npcs) q.lastWorkDay = g.day; g.needs.stale(); hold = 25f; g.saveRequested = true
        report(was, n, h, d0)
    }
    /** What the country's like around every town, found out by several people at once, so that nobody building there has to stop and look. */
    private fun survey() {
        val w = g.world; val c = com.spyderrex.sigilwild.engine.Grottos.CELL; val s = LinkedHashSet<Long>(); fun round(x: Float, z: Float) { val cx = Math.floorDiv(x.toInt(), c); val cz = Math.floorDiv(z.toInt(), c); for (dz in -1..1) for (dx in -1..1) s += com.spyderrex.sigilwild.engine.Chunk.key(cx + dx, cz + dz) }
        if (g.hasHome) round(g.homeX.toFloat(), g.homeZ.toFloat()); for (t in g.towns.others) round(t.cx, t.cz); val l = s.toList(); val at = java.util.concurrent.atomic.AtomicInteger()
        val hands = List(Runtime.getRuntime().availableProcessors().coerceIn(1, 4)) { Thread { try { while (true) { val k = l.getOrNull(at.getAndIncrement()) ?: break; w.gen.grottos.of((k shr 32).toInt(), k.toInt()) } } catch (_: Throwable) {} }.also { it.start() } }; for (h in hands) h.join()
    }
    /** So many days in the life of every town on this world. */
    private fun live(days: Int) {
        if (g.hasHome) { g.folk.simulate(days); g.clearJobs(); g.needs.dawn(days)?.let { hear(it) } }
        g.towns.settleAll()
        if (g.hasHome) g.townMoved()
    }
    private fun holdOff(n: Int) { g.realms.holdOff(n); g.stars.holdOff(n); g.frontier.holdOff(n); g.works.holdOff(n); g.peoples.holdOff(n); g.trials.holdOff(n); if (g.stat("red_next") >= g.day) g.bump("red_next", n); if (g.stat("ev_kind") > 0) g.bump("ev_day", n); if (g.stat("banners") >= g.day) g.bump("banners", n) }

    // ------------------------------------------------------------------ and then they tell you about it
    private fun many(k: Int, one: String, more: String = one + "s") = if (k == 1) "${if (one[0] in "aeiou") "an" else "a"} $one" else "$k $more"
    private fun and(l: List<String>) = if (l.size < 2) l.firstOrNull() ?: "" else l.dropLast(1).joinToString(", ") + " and " + l.last()
    private fun report(was: Then, n: Int, h: Float, d0: Int) {
        val now = Then(g); val p = ArrayList<String>()
        // each town of yours on this world
        class Row(val text: String, val much: Int); val rows = ArrayList<Row>()
        for ((k, t) in now.towns) { val o = was.towns[k]; val b = t.built.mapNotNull { (pl, c) -> val d = c - (o?.built?.get(pl) ?: 0); if (d > 0) pl to d else null }.sortedByDescending { it.first.minLevel * 10 + it.second }
            val more = t.pop - (o?.pop ?: 0); val up = t.level > (o?.level ?: -1); val s = ArrayList<String>()
            if (b.isNotEmpty()) s += "They've built " + and(b.take(6).map { (pl, c) -> if (c > 1) "$c × ${pl.title}" else g.towns.article(pl.title) }) + (if (b.size > 6) ", and more besides" else "") + "."
            if (more > 0) s += "${if (more == 1) "One more person lives" else "$more more people live"} there now: ${t.pop} in all."
            if (up && t.level >= 0) s += "It's ${g.towns.article(Settlement.levels[t.level])} now!"
            if (s.isNotEmpty()) rows += Row("◆ ${t.name}. ${s.joinToString(" ")}", b.sumOf { it.second } * 2 + more + (if (up) 30 else 0)) }
        val best = rows.sortedByDescending { it.much }; p += best.take(4).map { it.text }; if (best.size > 4) p += "◆ And ${best.size - 4} more of your towns have grown."
        // people on other worlds
        val far = ArrayList<String>()
        for (c in g.colonies.list.sortedByDescending { it.folk }) { val pl = g.colonies.planet(c)?.name ?: continue; val o = was.out[c.id]; if (c.world == g.worlds.id && !g.space.active && c.real) continue
            if (o == null) far += "${c.name}, on $pl, is a new town: people went there by themselves" else if (c.stage > o.first) far += "${c.name}, on $pl, is ${c.form} now, with ${c.pop} people" else if (c.pop > o.second) far += "${c.name}, on $pl, has grown to ${c.pop} people" }
        if (g.worlds.id != 0L && !g.space.active || g.space.active) (g.worlds.notes[0L])?.takeIf { it.level >= 0 && it.colony.isNotEmpty() }?.let { far += "home has been busy too, and you'll see how much when you land" }
        if (far.isNotEmpty()) p += "◆ Other worlds: " + far.take(6).joinToString("; ") + (if (far.size > 6) "; and ${far.size - 6} more" else "") + "."
        // what's been opened, launched and laid
        val w = ArrayList<String>(); fun d(k: String) = (now.stats[k] ?: 0) - (was.stats[k] ?: 0)
        for (q in g.works.digs) if (q.mine) { val o = was.digs[q.id] ?: 0; if (q.stage > o) w += "${q.name} is ${g.towns.article(q.form.lowercase())} now" }
        for (q in g.frontier.posts) { val o = was.posts[q.id] ?: 0; if (q.stage > o) w += "${q.name} is ${g.towns.article(q.form.lowercase())} now" }
        val launched = g.ships.all.filter { !it.hired && it.id !in was.ships }; if (launched.isNotEmpty()) w += "${and(launched.take(3).map { it.name })}${if (launched.size > 3) " and others" else ""} ${if (launched.size > 1) "have" else "has"} been launched"
        if (d("roads_built") > 0) w += "${many(d("roads_built"), "road")} ${if (d("roads_built") > 1) "are" else "is"} finished"; if (d("dams") > 0) w += "a river has been dammed"; if (d("supply_runs") > 0) w += "ships made ${many(d("supply_runs"), "supply run")}"; if (d("envoys_home") > 0) w += "${many(d("envoys_home"), "envoy")} came home with supplies"; if (d("charted") > 0) w += "${many(d("charted"), "new star")} ${if (d("charted") > 1) "are" else "is"} on your map"
        if (w.isNotEmpty()) p += "◆ Works and ships: " + w.take(7).joinToString("; ") + (if (w.size > 7) "; and more" else "") + "."
        val fam = listOfNotNull(if (d("weddings") > 0) many(d("weddings"), "wedding") else null, if (d("births") > 0) (if (d("births") == 1) "one baby" else "${d("births")} babies") else null, if (d("grown") > 0) (if (d("grown") == 1) "one child grown up" else "${d("grown")} children grown up") else null)
        if (fam.isNotEmpty()) p += "◆ Families: ${and(fam)}."
        val got = now.goods.mapNotNull { (i, c) -> val q = c - (was.goods[i] ?: 0); if (q > 0) Triple(i, q, if (i == I.SILVER) 999999 else q) else null }.sortedByDescending { it.third }
        if (got.isNotEmpty()) p += "◆ In the stores: " + got.take(9).joinToString(", ") { "+${it.second} ${I.name(it.first)}" } + (if (got.size > 9) ", and ${got.size - 9} other things" else "") + "."
        if (now.season != was.season) p += "◆ It's ${Seasons.names[now.season].lowercase()} now."
        if (p.isEmpty()) p += "It's been quiet. Everything's just as you left it, only a little older."
        val told = g.kin.news.filter { it.first > d0 }.reversed()
        val o = ArrayList<Pair<String, (Game) -> Unit>>()
        if (told.isNotEmpty() || heard.isNotEmpty()) o += "Tell me everything" to { q: Game -> val l = told.map { "Day ${it.first}.  ${it.second}" } + heard.filter { s -> told.none { it.second.contains(s.take(24)) } }.takeLast(24); q.dialog = null; q.reading = "WHILE YOU WERE AWAY\n\n" + l.joinToString("\n\n") }
        o += "Good to be back" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("While you were away", "You were gone ${span(h)}. Here, ${if (n == 1) "a day has" else "$n days have"} gone by, and nobody sat still.\n\n" + p.joinToString("\n\n") + "\n\n(Nothing bad ever happens while the game is closed. You can change how quickly time goes by, or stop it, in Settings.)", o, 0xFFFFB060)
    }
}
