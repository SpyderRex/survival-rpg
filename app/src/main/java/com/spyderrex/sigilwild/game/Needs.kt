package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Cosmos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** One thing a job calls for: how many in all, and how many have already been put in. */
class Need(val id: Int, val n: Int, val put: Int = 0, val fresh: Boolean = false) { val left get() = max(0, n - put) }

/** A job that needs things gathered. `carry`: they have to be in your pack when you get there; otherwise your camp's stores count too. */
class Project(val key: String, val title: String, val short: String, val then: String, val items: List<Need>, val carry: Boolean, val pinned: Boolean, val x: Float = Float.NaN, val z: Float = Float.NaN, val place: String = "") {
    val hasSpot get() = !x.isNaN()
}

/** Somewhere a thing is lying in store. */
class Stored(val what: String, val n: Int, val x: Float, val z: Float, val home: Boolean)

/** The job shown beside your stats: what it still lacks. */
class Track(val title: String, val items: List<IntArray>, val more: Int, val line: String?, val ready: Boolean)

/**
 * Everything you still have to gather, for the fallen ship, a building, an upgrade, someone who asked: one list you can open anywhere.
 * It knows what you carry, what's lying in which chest, and where to find the rest. Kept in the game's counters, so older saves need no change.
 */
class Needs(private val g: Game) {
    companion object {
        private const val PIN = "need_"; private const val SEE = "see_"
        /** What a settled person can fetch in a day's spare time, and how much of the day each one takes. */
        private val WORTH = mapOf(B.LOG to 0.5f, B.PALE_LOG to 0.7f, B.PLANKS to 0.4f, I.STICK to 0.2f, B.COBBLE to 0.3f, B.STONE_BRICK to 0.5f, B.SAND to 0.3f, B.CLAY to 0.4f, B.GRAVEL to 0.3f, B.DIRT to 0.2f, B.THATCH to 0.4f, B.TIMBER to 0.5f, B.ROOF_TILES to 0.6f,
            I.FIBER to 0.4f, I.FLINT to 0.6f, I.COAL to 0.9f, B.IRON_ORE to 1.4f, I.IRON to 1.9f, B.GLASS to 1f, I.CLOTH to 2f, I.HIDE to 1.4f, I.LEATHER to 2f, I.WOOL to 1.4f, I.FEATHER to 0.8f, I.BONE to 0.8f, I.WHEAT to 0.6f, I.DUSKBERRY to 0.4f, B.TORCH to 0.4f, I.GLIMMER to 3.5f)
        const val DAY = 8f
        private const val TIP = "Everything you still have to gather is in your Journal, on the Needs page, wherever you are. It knows what you carry and what's in your chests, and shows where to find the rest. Tap the list under your stats to open it."
    }

    // ------------------------------------------------------------------ the jobs
    private fun name(id: Int) = I.name(id)
    fun list(): List<Project> {
        val out = ArrayList<Project>(); val v = g.voyage
        if (v.stage == 2) out += Project("wren", "Mend the Wren", "the Wren", "Take it to the fallen ship and tap Mend.", v.mending(), true, false, if (g.worlds.away) Float.NaN else v.wx + 0.5f, v.wz + 0.5f, "the fallen ship")
        if (v.tier == 1 && g.stat("harbor_up") == 1) { val (nm, c) = v.nextPart(); val b = if (g.worlds.away) null else g.buildings.firstOrNull { it.plan == Plan.STARHARBOR && it.done }
            out += Project("harbor", "Build the starship: $nm", "the starship", "Go to your Star Harbor and tell them to build it.", c.map { Need(it.first, it.second) }, false, false, b?.let { it.x + it.plan.footW(it.rot) / 2f } ?: Float.NaN, b?.let { it.z + it.plan.footD(it.rot) / 2f } ?: 0f, "your Star Harbor") }
        if (g.worlds.away) { val n = g.worlds.here; val t = g.worlds.tale; if (t != null && n.step == 1) { val h = g.worlds.heartSpot(); out += Project("heart", t.ask, "the World's Heart", "Take it to the World's Heart.", listOf(Need(t.item, t.n)), true, false, h?.get(0) ?: Float.NaN, h?.get(1) ?: 0f, "the World's Heart") } }
        g.worlds.planet?.let { p -> out += g.peoples.errands.needs(p) }
        g.peoples.wanted()?.let { out += it }
        if (!g.worlds.away) for (f in g.towns.free.values) if (f.state == 4 && f.trouble != Towns.BEASTS) out += Project("free|${f.key}", "For ${f.town.name}: ${f.t.short.replaceFirstChar { it.lowercase() }}", f.town.name, "Take it to ${f.town.name} and talk to anyone there.", listOf(Need(f.item, f.n)), true, false, f.town.cx, f.town.cz, f.town.name)
        if (!g.worlds.away) for (c in g.camps.all) if (c.state == 2 && c.trouble in Camps.HUNGRY..Camps.COLD) out += Project("camp|${c.id}", "For the people at ${c.title.replaceFirstChar { it.lowercase() }}: ${Camps.TROUBLES[c.trouble].replaceFirstChar { it.lowercase() }}", "the camp", "Take it to their fire and talk to anyone there.", listOf(Need(c.item, c.n)), true, false, c.cx, c.cz, "the camp")
        for ((k, n) in g.stats) {
            if (!k.startsWith(PIN) || n <= 0) continue
            val a = k.substring(PIN.length).split("|")
            when (a[0]) {
                "plan" -> Plan.entries.getOrNull(a[1].toIntOrNull() ?: -1)?.let { p -> out += Project(k, "Build: ${p.title}" + (if (n > 1) " ×$n" else ""), "the ${p.title.lowercase()}", "Open Build, choose it, and tap the ground.", p.cost.map { Need(it.first, it.second * n) }, false, true) }
                "make" -> { val id = a[1].toIntOrNull() ?: 0; recipe(id)?.let { r -> out += Project(k, "Make: ${name(id)}" + (if (n * r.count > 1) " ×${n * r.count}" else ""), "the ${name(id).lowercase()}", if (r.station == Recipes.HAND) "Open Craft and make it." else "Make it at a ${Recipes.stationNames[r.station]}.", r.inputs.map { Need(it.first, it.second * n) }, false, true) } }
                "fit" -> Fit.entries.getOrNull(a[1].toIntOrNull() ?: -1)?.let { f -> val l = v.fit[f.ordinal]; if (l < 3 && v.tier >= 2) out += Project(k, "Ship: ${f.title} ${Cosmos.roman(l + 1)}", "the ship's ${f.title.lowercase()}", "Go to your Star Harbor and have it fitted.", f.cost[l].map { Need(it.first, it.second) }, false, true) }
                "berth", "fitting", "vessel", "hull" -> g.frontier.project(k.substring(PIN.length))?.let { (t, c) -> out += Project(k, t, "what you're building out there", "Do it from the Space page in your Journal, or at a station of yours.", c.map { Need(it.first, it.second) }, false, true) }
                "up" -> { val sl = a[1].toIntOrNull() ?: -1; if (sl in 0 until Slot.COUNT && g.equip[sl] != 0 && Gear.upgrade(g.equipMeta[sl]) < Gear.MAX_UPGRADE) out += Project(k, "Reinforce: ${Gear.name(g.equip[sl], g.equipMeta[sl])}", "your ${I.name(g.equip[sl]).lowercase()}", "Open Hero near a ${Recipes.stationNames[g.forgeStation(g.equip[sl])]} and tap Reinforce.", Gear.upgradeCost(g.equip[sl], g.equipMeta[sl]).map { Need(it.first, it.second) }, false, true) }
                "cave" -> if (a.size >= 7) { val at = a[6] == g.worlds.id.toString(); val id = a[3].toIntOrNull() ?: continue; out += Project(k, "${a[1]} asked for this", a[1].substringBefore(' '), "Take it to ${a[1]}, in ${a[2]}." + (if (at) "" else " (That's on another world.)"), listOf(Need(id, n)), true, true, if (at) a[4].toFloat() else Float.NaN, a[5].toFloat(), a[2]) }
                "ask" -> if (a.size >= 9) { val here = a[7] == g.worlds.id.toString(); val id = a[2].toIntOrNull() ?: continue
                    out += Project(k, "${a[1]} asked for this", a[1].substringBefore(' '), "Take it to ${a[1].substringBefore(' ')}. They said they'd wait." + (if (here) "" else " (They're on another world.)"), listOf(Need(id, n)), true, true, if (here) a[5].toFloat() else Float.NaN, a[6].toFloat(), a[1]) }
            }
        }
        for (t in g.tasks) if (!t.done && t.key.startsWith("gather_")) { val id = t.key.substring(7).toIntOrNull() ?: continue; out += Project("task_${t.key}", "Hearth task: ${t.title.replaceFirstChar { it.lowercase() }}", "today's task", "", listOf(Need(id, t.target, (g.stat(t.key) - t.start).coerceIn(0, t.target), true)), true, false) }
        return out.sortedBy { if (it.key.startsWith("task_")) 2 else if (it.pinned) 1 else 0 }
    }
    /** For something you put on the list to make: what makes it, and how many times. */
    fun recipeOf(p: Project): Pair<Recipe, Int>? = if (!p.key.startsWith("${PIN}make|")) null else recipe(p.key.substringAfterLast('|').toInt())?.let { it to max(1, g.stat(p.key)) }
    private fun recipe(id: Int) = Recipes.all.filter { it.out == id }.minByOrNull { it.station }

    // ------------------------------------------------------------------ putting things on the list
    fun has(key: String) = g.stat(PIN + key) > 0
    fun pin(key: String, n: Int = 1, title: String) {
        val fresh = !has(key); g.stats[PIN + key] = if (fresh) n else g.stat(PIN + key) + n; show(PIN + key); stale()
        g.sound(Sfx.PICKUP); g.say(if (fresh) "$title is on your list." else "$title: ${g.stat(PIN + key)} on your list now.")
        g.tip("needs", TIP)
    }
    fun drop(key: String) { g.stats.remove(if (key.startsWith(PIN)) key else PIN + key); g.stats.remove(SEE + (if (key.startsWith(PIN)) key else PIN + key)); stale() }
    /** Done with one of these: it comes off the list by itself. */
    fun finished(key: String, n: Int = 1) { val k = PIN + key; val had = g.stat(k); if (had <= 0) return; if (had > n) g.stats[k] = had - n else drop(k); stale() }

    /** Someone told you what they lack. They'll stay about there, and you'll find them again. */
    fun asked(n: Npc, m: Mob) {
        if (g.stats.keys.any { it.startsWith("${PIN}ask|${n.name}|") }) return
        val k = "ask|${n.name}|${n.wantId}|${n.trade.ordinal}|${n.look}|${m.x.toInt()}.5|${m.z.toInt()}.5|${g.worlds.id}|${g.day}"
        g.stats[PIN + k] = n.wantN; show(PIN + k); stale(); g.say("${n.name.substringBefore(' ')}'s ${name(n.wantId).lowercase()}: it's on your list.")
        g.tip("needs", TIP)
    }
    /** Somebody in a cave would like something. */
    fun forCave(who: String, cave: String, id: Int, n: Int, x: Int, z: Int) { val k = "cave|$who|$cave|$id|$x.5|$z.5|${g.worlds.id}"; g.stats[PIN + k] = n; show(PIN + k); stale(); g.say("$who's ${name(id).lowercase()}: it's on your list."); g.tip("needs", TIP) }
    fun caveDone(who: String, cave: String) { for (k in g.stats.keys.filter { it.startsWith("${PIN}cave|$who|$cave|") }) drop(k) }
    fun answered(name: String) { for (k in g.stats.keys.filter { it.startsWith("${PIN}ask|$name|") }) drop(k) }
    private fun keepWaiting() {
        for (k in g.stats.keys.filter { it.startsWith("${PIN}ask|") }) {
            val a = k.substring(PIN.length).split("|"); if (a.size < 9) { drop(k); continue }
            if (a[7] != g.worlds.id.toString()) continue
            if (g.day > (a[8].toIntOrNull() ?: 0) + 5) { g.say("${a[1]} couldn't wait any longer, and has moved on."); drop(k); continue }
            val x = a[5].toFloat(); val z = a[6].toFloat(); if (g.dist2(x, z, g.player.x, g.player.z) > 34f * 34f || g.underground || !g.world.ready(floor(x).toInt(), floor(z).toInt())) continue
            if (g.mobs.any { it.npc?.name == a[1] }) continue
            val npc = Npc(a[1], Trade.entries[a[3].toInt().coerceIn(0, Trade.entries.size - 1)], a[4].toInt(), a[2].toInt(), g.stat(k))
            val m = Mob(MobType.SURVIVOR, x, g.world.surfaceY(floor(x).toInt(), floor(z).toInt()) + 1f, z).also { it.npc = npc; it.homeX = x; it.homeZ = z }
            if (!Sense.ground(g.world, x, z)) { val s = Sense.dry(g.world, m, x, m.y, z); if (s != null) { m.x = s[0]; m.y = s[1]; m.z = s[2] } }
            g.mobs.add(m)
        }
    }

    // ------------------------------------------------------------------ what you have, and where
    /** Every chest of yours on this world, the stockpile and the ship's hold: where this thing lies outside your pack. */
    fun stored(id: Int): List<Stored> {
        val out = ArrayList<Stored>(); val r = max(48f, g.townRadius()).let { it * it }
        fun camp(x: Float, z: Float) = g.hasHome && !x.isNaN() && g.dist2(x, z, g.homeX + 0.5f, g.homeZ + 0.5f) < r
        if (g.hasHome) { val n = g.stockpile.count(id); if (n > 0) out += Stored("your stockpile", n, g.homeX + 0.5f, g.homeZ + 0.5f, true) }
        if (!g.works.here && g.frontier.posts.isNotEmpty()) { val n = g.works.yard.count(id); if (n > 0) out += Stored("the Yard", n, Float.NaN, 0f, false) }
        if (g.works.here) { val n = g.works.yard.count(id); val m = g.towns.main(); if (n > 0 && m != null) out += Stored("the Yard", n, m.cx, m.cz, true) }
        val near = g.towns.linked(); for (t in g.towns.others) { val n = t.stock.count(id); if (n > 0) out += Stored("${t.name}'s stockpile", n, t.cx, t.cz, t in near) }
        if (g.voyage.tier > 0) { val n = g.voyage.hold.count(id); val sx = if (g.voyage.parkedHere) g.voyage.x else Float.NaN; if (n > 0) out += Stored("your ship's hold", n, sx, g.voyage.z, camp(sx, g.voyage.z)) }
        for ((k, c) in g.chests) {
            if (k == Game.HOME_KEY || k == Game.HOLD_KEY || k == Game.ARMORY_KEY || !g.marks.containsKey(k)) continue
            val n = c.count(id); if (n <= 0) continue
            val x = Game.upX(k) + 0.5f; val z = Game.upZ(k) + 0.5f; val home = camp(x, z); out += Stored("a chest" + (if (home) " in camp" else ""), n, x, z, home)
        }
        val px = g.player.x; val pz = g.player.z; return out.sortedBy { if (it.x.isNaN()) 1e12f else g.dist2(it.x, it.z, px, pz) }
    }
    fun got(p: Project, n: Need): Int = if (n.fresh) n.put else n.put + g.inv.count(n.id) + (if (p.carry) 0 else stored(n.id).sumOf { it.n })
    fun ready(p: Project) = p.items.all { got(p, it) >= it.n }

    /** The next thing to do about one line of the list. */
    fun how(p: Project, n: Need): Guide.Step {
        val pack = g.inv.count(n.id); if (n.fresh) return Guide.have(g, n.id, g.have(n.id) + n.left, 0, true) ?: Guide.Step("", null, Guide.NONE)
        if (pack >= n.left) return Guide.Step(if (n.left == 0) "Already put in." else "You have this with you.", null, Guide.NONE)
        val st = stored(n.id); val all = st.sumOf { it.n }
        if (all > 0 && p.carry) { val s = st.first(); val k = min(all, n.left - pack)
            val txt = "$k more ${if (k == 1) "is" else "are"} in ${s.what}" + (if (st.size > 1) " and ${st.size - 1} other place${if (st.size > 2) "s" else ""}" else "") + ". Take ${if (k == 1) "it" else "them"} along." + (if (all < n.left - pack) " That leaves ${n.left - pack - all} still to find or make." else "")
            return Guide.Step(txt, if (s.x.isNaN()) null else "Show me", Guide.GO, s.x, s.z, name = s.what) }
        if (pack + st.sumOf { if (it.home) it.n else 0 } >= n.left) return Guide.Step("You have this in store.", null, Guide.NONE)
        if (pack + all >= n.left) { val s = st.first { !it.home }; return Guide.Step("${s.n} in ${s.what} away from camp. Bring ${if (s.n == 1) "it" else "them"} home.", if (s.x.isNaN()) null else "Show me", Guide.GO, s.x, s.z, name = s.what) }
        val s = Guide.have(g, n.id, g.have(n.id) + n.left - pack - all, 0, true) ?: return Guide.Step("", null, Guide.NONE)
        // something you make: say from what, then where to start
        val r = recipe(n.id); if (r == null || s.kind == Guide.CRAFT || s.text.startsWith("Gather") && s.text.contains(" ${name(n.id)}")) return s
        return Guide.Step("Made ${if (r.station == Recipes.HAND) "by hand" else "at a ${Recipes.stationNames[r.station]}"} from ${r.inputs.joinToString(" and ") { I.many(it.second, it.first) }}${if (r.count > 1) " (makes ${r.count})" else ""}. ${s.text}", s.button, s.kind, s.x, s.z, s.item, s.station, s.plan, s.name)
    }

    /** Fills your pack from the camp's stores with what a job wants carried. */
    fun takeAlong(p: Project): Int {
        var moved = 0
        for (n in p.items) { if (n.fresh) continue; var want = n.left - g.inv.count(n.id)
            for (c in g.campStores()) { if (want <= 0) break; val k = min(c.count(n.id), want); if (k <= 0) continue; val left = g.inv.add(n.id, k); c.remove(n.id, k - left); moved += k - left; want -= k - left; if (left > 0) break } }
        g.sound(Sfx.PICKUP); g.say(if (moved > 0) "You pack $moved thing${if (moved > 1) "s" else ""} for ${p.short}." else "Nothing here to take, or your pack is full."); stale(); return moved
    }
    fun canTake(p: Project) = p.carry && p.items.any { n -> !n.fresh && g.inv.count(n.id) < n.left && g.campStores().any { it.count(n.id) > 0 } }

    /** What in this chest your list is missing: slot numbers don't matter, only what and how many. */
    fun wantedFrom(c: Inventory): List<Pair<Int, Int>> {
        val out = LinkedHashMap<Int, Int>(); val home = g.campStores().any { it === c } && g.atCamp()
        for (p in now) { if (!p.carry && home) continue; for (n in p.items) { if (n.fresh) continue; val k = min(c.count(n.id), n.left - g.inv.count(n.id)); if (k > 0) out[n.id] = max(out[n.id] ?: 0, k) } }
        return out.toList()
    }
    fun takeWanted(c: Inventory) { var k = 0; for ((id, n) in wantedFrom(c)) { val left = g.inv.add(id, n); c.remove(id, n - left); k += n - left }; g.sound(Sfx.PICKUP); g.say(if (k > 0) "You take $k thing${if (k > 1) "s" else ""} from your list." else "Your pack is full."); stale() }
    /** Things in your pack that a job needs carried stay there when you stash the rest. */
    fun keep(id: Int) = now.any { p -> p.carry && !p.key.startsWith("task_") && p.items.any { it.id == id && it.left > 0 } }

    // ------------------------------------------------------------------ on the screen
    /** Looked over twice a second. */
    @Volatile var now: List<Project> = emptyList(); private set
    @Volatile var track: Track? = null; private set
    @Volatile var trackKey: String? = null; private set
    private var t = 0f; private var slow = 0f; private val done = HashSet<String>(); private var first = true
    fun stale() { t = 0f }
    fun shown(key: String) = trackKey == key
    fun show(key: String) { g.stats[SEE + key] = (g.stats.filterKeys { it.startsWith(SEE) }.values.maxOrNull() ?: 1) + 1; stale() }
    fun hide(key: String) { g.stats[SEE + key] = 0; stale() }

    /** Looks the list over right now, even while the game stands still behind a menu. */
    fun look() { t = 0f; step(0f) }
    fun step(dt: Float) {
        carry(dt)
        t -= dt; if (t > 0f) return; t = 0.5f
        if (!g.worlds.away) { val up = g.voyage.tier == 1 && g.buildings.any { it.plan == Plan.STARHARBOR && it.done }; if (up) g.stats["harbor_up"] = 1 else g.stats.remove("harbor_up") }
        slow -= 0.5f; if (slow <= 0f) { slow = 2f; keepWaiting() }
        val l = list(); now = l
        // that's everything: say so once
        for (p in l) { val r = ready(p) && !p.key.startsWith("task_") && p.items.isNotEmpty(); if (r && done.add(p.key) && !first) { g.sound(Sfx.CHIME); g.say("That's everything for ${p.short}! ${p.then}") } else if (!r) done.remove(p.key) }
        first = false
        if (l.any { !it.key.startsWith("task_") }) g.tip("needs", TIP)
        val p = l.filter { !it.key.startsWith("task_") }.maxByOrNull { g.stats[SEE + it.key] ?: if (it.pinned) 0 else 1 }?.takeIf { (g.stats[SEE + it.key] ?: if (it.pinned) 0 else 1) > 0 }
        trackKey = p?.key
        track = p?.let { pr ->
            val miss = pr.items.filter { got(pr, it) < it.n }; val spot = if (pr.hasSpot) "${sqrt(g.dist2(g.player.x, g.player.z, pr.x, pr.z)).toInt()}m ${g.dirName(pr.x - g.player.x, pr.z - g.player.z)}" else null
            Track(pr.title, miss.take(6).map { intArrayOf(it.id, got(pr, it), it.n, if (pr.carry) stored(it.id).sumOf { s -> s.n } else 0) }, max(0, miss.size - 6), if (miss.isEmpty()) pr.then else null, miss.isEmpty()).let { tr -> if (spot != null) Track("${pr.title}  ·  $spot", tr.items, tr.more, tr.line, tr.ready) else tr }
        }
    }

    /** What picking this up means for your list, in a few words. */
    fun note(id: Int): String {
        val p = now.firstOrNull { it.key == trackKey && it.items.any { n -> n.id == id && n.left > 0 } } ?: now.firstOrNull { it.items.any { n -> n.id == id && n.left > 0 && !n.fresh } } ?: return ""
        val n = p.items.first { it.id == id }; if (n.fresh) return ""; val k = got(p, n)
        return if (k >= n.n) (if (k - n.n > 24) "" else "  ·  enough for ${p.short}") else "  ·  $k of ${n.n} for ${p.short}"
    }

    // ------------------------------------------------------------------ help from your people
    var help: Boolean get() = g.stat("needs_alone") == 0; set(v) { g.stats["needs_alone"] = if (v) 0 else 1 }
    fun hands() = if (g.hasHome) g.npcs.count { !it.following } else 0
    fun canFetch(id: Int) = id in WORTH
    /** Each dawn, whoever lives by your Hearth has gathered a few of the plainer things on your list. */
    fun dawn(days: Int = 1): String? {
        if (!help || !g.hasHome) return null
        var time = hands() * DAY * min(days, 6); if (time <= 0f) return null
        val news = ArrayList<String>()
        for (p in list().sortedBy { if (it.key == trackKey) 0 else 1 }) { if (p.key.startsWith("task_")) continue; val out = ArrayList<String>()
            for (n in p.items) { val w = WORTH[n.id] ?: continue; val lack = n.left - g.inv.count(n.id) - stored(n.id).sumOf { it.n }; val k = min(lack, (time / w).toInt()); if (k <= 0) continue
                val left = g.stockpile.add(n.id, k); if (k - left <= 0) continue; time -= (k - left) * w; out += I.many(k - left, n.id) }
            if (out.isNotEmpty()) news += "${out.joinToString(", ")} for ${p.short}" }
        stale(); if (news.isEmpty()) return null
        return "Your people gathered ${news.joinToString("; ")}. It's in the stockpile."
    }

    /** Somebody carries what's in store out to the fallen ship for you. */
    private var runT = -1f
    private fun carry(dt: Float) {
        val left = g.stat("run_t"); if (left <= 0) { runT = -1f; return }
        if (runT < 0f) runT = left / 10f
        runT -= dt; if (runT <= 0f) { runT = -1f; g.stats.remove("run_t"); arrive() } else g.stats["run_t"] = max(1, (runT * 10).toInt())
    }
    fun running() = g.stat("run_t") > 0
    fun runLeft() = g.stat("run_t") / 10
    fun canSend(p: Project) = p.key == "wren" && !running() && hands() > 0 && !g.worlds.away && p.items.any { n -> n.left > g.inv.count(n.id) && stored(n.id).any { it.what != "your ship's hold" && !it.what.endsWith("'s stockpile") } }
    fun send(p: Project) {
        if (!canSend(p)) return
        val took = ArrayList<String>()
        for ((i, n) in p.items.withIndex()) { val ask = max(0, n.left - g.inv.count(n.id)); var want = ask; val a = min(want, g.stockpile.count(n.id)); g.stockpile.remove(n.id, a); want -= a
            for ((k, c) in g.chests) { if (want <= 0) break; if (k == Game.HOME_KEY || k == Game.HOLD_KEY || k == Game.ARMORY_KEY || !g.marks.containsKey(k)) continue; val b = min(c.count(n.id), want); if (b > 0) { c.remove(n.id, b); want -= b } }
            val k = ask - want; if (k > 0) { g.bump("run_$i", k); took += I.many(k, n.id) } }
        val far = sqrt(g.dist2(g.homeX.toFloat(), g.homeZ.toFloat(), p.x, p.z)); runT = (far / 3.5f).coerceIn(40f, 240f); g.stats["run_t"] = (runT * 10).toInt()
        val who = g.npcs.filter { !it.following }.random(g.rnd).name.substringBefore(' ')
        g.sound(Sfx.TALK); g.say("$who sets off for the ship with ${took.joinToString(", ")}."); stale()
    }
    private fun arrive() {
        val v = g.voyage; for ((i, n) in v.mending().withIndex()) { val k = g.stat("run_$i"); if (k > 0) { g.stats.remove("run_$i"); g.bump("mend_$i", k); val over = max(0, n.put + k - n.n); if (over > 0) g.stockpile.add(n.id, over) } }
        stale(); val left = v.mending().filter { it.left > 0 }
        g.sound(Sfx.CHIME); g.say(if (left.isEmpty()) "Everything has reached the ship. Go to her and tap Mend: she's ready to wake." else "Your things have reached the ship. She still needs ${left.joinToString(", ") { I.many(it.left, it.id) }}.")
    }

    // ------------------------------------------------------------------ where did I put it?
    class Found(val id: Int, val total: Int, val pack: Int, val at: List<Stored>)
    fun search(q: String): List<Found> { val s = q.trim().lowercase(); return if (s.length < 2) emptyList() else holdings(s, 0).take(12) }
    /** Everything you own that isn't on you (and how much of it is), each thing once, with every place it lies. `shelf` 0 is all of them. */
    fun holdings(q: String, shelf: Int, withPack: Boolean = true): List<Found> {
        val s = q.trim().lowercase(); val pack = HashMap<Int, Int>(); val at = HashMap<Int, ArrayList<Stored>>(); val r = max(48f, g.townRadius()).let { it * it }
        fun fits(id: Int) = (shelf == 0 || I.shelf(id) == shelf) && (s.isEmpty() || I.name(id).lowercase().contains(s) || s.length > 3 && s.endsWith("s") && I.name(id).lowercase().contains(s.dropLast(1)))
        fun tally(c: Inventory): Map<Int, Int> { val m = HashMap<Int, Int>(); for (i in 0 until c.size) if (c.counts[i] > 0 && c.ids[i] != 0 && fits(c.ids[i])) m[c.ids[i]] = (m[c.ids[i]] ?: 0) + c.counts[i]; return m }
        fun camp(x: Float, z: Float) = g.hasHome && !x.isNaN() && g.dist2(x, z, g.homeX + 0.5f, g.homeZ + 0.5f) < r
        fun lies(c: Inventory, what: String, x: Float, z: Float, home: Boolean) { for ((id, n) in tally(c)) at.getOrPut(id) { ArrayList() }.add(Stored(what, n, x, z, home)) }
        if (withPack) pack.putAll(tally(g.inv))
        if (g.hasHome) lies(g.stockpile, "your stockpile", g.homeX + 0.5f, g.homeZ + 0.5f, true)
        if (g.army.built()) lies(g.army.racks, "the Armory", g.homeX + 0.5f, g.homeZ + 0.5f, true)
        g.towns.main()?.let { m -> if (g.works.here) lies(g.works.yard, "the Yard", m.cx, m.cz, g.hasHome && g.atCamp()) }
        val near = g.towns.linked(); for (t in g.towns.others) lies(t.stock, "${t.name}'s stockpile", t.cx, t.cz, t in near)
        if (g.voyage.tier > 0) { val x = if (g.voyage.parkedHere) g.voyage.x else Float.NaN; lies(g.voyage.hold, "your ship's hold", x, g.voyage.z, camp(x, g.voyage.z)) }
        for ((k, c) in g.chests) { if (k == Game.HOME_KEY || k == Game.HOLD_KEY || k == Game.ARMORY_KEY || !g.marks.containsKey(k)) continue; val x = Game.upX(k) + 0.5f; val z = Game.upZ(k) + 0.5f; val h = camp(x, z); lies(c, "a chest" + (if (h) " in camp" else ""), x, z, h) }
        val px = g.player.x; val pz = g.player.z; return (pack.keys + at.keys).toSet().map { id -> val st = at[id]?.sortedBy { if (it.x.isNaN()) 1e12f else g.dist2(it.x, it.z, px, pz) } ?: emptyList(); val pk = pack[id] ?: 0; Found(id, pk + st.sumOf { it.n }, pk, st) }.sortedBy { I.name(it.id) }
    }
}
