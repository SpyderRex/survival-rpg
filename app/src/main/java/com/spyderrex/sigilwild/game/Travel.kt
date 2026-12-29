package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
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
 * Getting about once your towns have grown: the Waygates that fold the distance between them, and the things a town gives itself
 * as it grows (a gate, a deck for its flyers) without being asked.
 */
class Travel(private val g: Game) {
    // ------------------------------------------------------------------ gates
    fun gateOf(t: Town?): Building? = (t?.buildings ?: g.buildings).firstOrNull { it.plan == Plan.WAYGATE && it.done }
    /** Every other town a gate here can open onto. */
    fun doors(): List<Town> = g.towns.others.filter { gateOf(it) != null }
    /** Standing in a town with a gate, with another gate to step out of. */
    fun canWarp(t: Town) = g.hasHome && !g.underground && !g.aloft && !g.rail.riding && !g.raiding && g.atCamp() && gateOf(null) != null && gateOf(t) != null
    /** Just in front of a building: where you'd stand to use it. */
    fun front(b: Building, out: Float = 1.6f): FloatArray {
        val dx = intArrayOf(0, -1, 0, 1)[b.rot and 3]; val dz = intArrayOf(1, 0, -1, 0)[b.rot and 3]
        val hx = b.plan.footW(b.rot) / 2f; val hz = b.plan.footD(b.rot) / 2f
        return floatArrayOf(b.cx + dx * (hx + out), b.y.toFloat(), b.cz + dz * (hz + out))
    }
    fun gateDialog() {
        val here = gateOf(null); val near = here != null && g.dist2(here.cx, here.cz, g.player.x, g.player.z) < 20f * 20f; val sky = if (g.raiding) emptyList() else g.stars.doors()
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val l = doors().sortedBy { g.dist2(it.cx, it.cz, g.player.x, g.player.z) }
        if (near && !g.raiding) for (t in l) opts += "${if (g.towns.isMain(t)) "★ " else ""}${t.name}, ${g.towns.article(Settlement.levels[t.level])} of ${t.pop}  ·  ${sqrt(g.dist2(t.cx, t.cz, g.player.x, g.player.z)).toInt()}m" to { q: Game -> q.dialog = null; warp(t) }
        for (id in sky) opts += "✦ ${g.stars.place(id)}" to { q: Game -> q.dialog = null; q.stars.cross(id) }
        if (g.stars.canCall) opts += "Send for my ship" to { q: Game -> q.dialog = null; q.stars.callShip() }
        opts += "Step away" to { q: Game -> q.dialog = null }
        if (sky.isNotEmpty()) { g.dialog = Dialog(if (g.worlds.away) "The gate" else "Star Gate", "The light in the ring turns over, and there's somebody else's weather in it.\n\nWhere to?", opts, 0xFF7AE8FF); return }
        val wait = g.towns.others.filter { gateOf(it) == null }.maxByOrNull { it.level * 1000 + it.pop }
        g.dialog = Dialog("Waygate", if (g.raiding) "The light in the ring has drawn itself small. It won't open while there are raiders in the streets." else if (!near) "The ring is dark." else if (l.isNotEmpty()) "The light in the ring turns over, slowly, like something asleep. Through it you can smell other people's cooking.\n\nWhere to?"
            else "The light in the ring shows you your own face. It needs another gate to open onto.\n\n" + (if (wait == null) "Found another town. Once it's a village, its people will raise a Waygate too." else if (wait.level >= Plan.WAYGATE.minLevel) "${wait.name} has room for one. Its people will raise it soon, or you can build it there yourself." else "${wait.name} is ${g.towns.article(Settlement.levels[wait.level])}. Once it's a village, its people will raise one. It ${wait.next}."), opts, 0xFF7AE8FF)
    }
    fun warp(t: Town) {
        val b = gateOf(t) ?: return; if (!canWarp(t)) { g.say(if (g.raiding) "Not while there are raiders about." else "You need to be in a town with a Waygate."); return }
        sparkle(); val name = t.name; g.sound(Sfx.PORTAL); g.leaveMount(); g.cancelAct()
        val s = front(b); g.flash = 1.4f; shut = true
        g.goTo(Towns.Seat(name, t.x, t.y, t.z, t)); val p = g.player; p.x = s[0]; p.z = s[2]; p.y = s[1]; p.yaw = atan2(s[2] - b.cz, s[0] - b.cx); g.camYaw = p.yaw
        if (g.world.ready(floor(p.x).toInt(), floor(p.z).toInt())) { var n = 0; while (!p.free(g.world, p.x, p.y, p.z) && n++ < 20) p.y += 1f } else g.started = false
        for (m in g.mobs) if (m.npc?.let { it.following && !it.wait } == true || m.tame && !m.herd && !m.sitting) { m.x = p.x - cos(p.yaw); m.z = p.z - sin(p.yaw); m.y = p.y; m.settle() }
        sparkle(); g.bump("warp"); g.bump("travel"); g.graceT = max(g.graceT, 3f)
    }
    private fun sparkle() { val p = g.player; for (k in 0 until 34) g.particles.add(Particle(p.x, p.y + 1f, p.z, g.rnd.nextFloat() * 5 - 2.5f, g.rnd.nextFloat() * 4 - 0.5f, g.rnd.nextFloat() * 5 - 2.5f, 1f, if (k % 3 == 0) 0xFFC8A8FF.toInt() else 0xFF7AE8FF.toInt(), 0.1f, 1f, true)) }
    /** So that arriving through a gate doesn't at once ask where you'd like to go. */
    private var shut = false
    fun hold() { shut = true }

    // ------------------------------------------------------------------ what a town gives itself
    private val gifts = listOf(Plan.WAYGATE to 2, Plan.SKYPORT to 3)
    private val tried = HashMap<Long, Int>()
    private var tick = 4f
    fun step(dt: Float) {
        val p = g.player
        if (!g.aloft && !g.rail.riding && g.mount == null) { val on = g.world.get(floor(p.x).toInt(), floor(p.y + 0.05f).toInt(), floor(p.z).toInt()) == B.WAYGATE
            if (!on) shut = false else if (!shut && g.dialog == null && !g.dead) { shut = true; gateDialog() } }
        tick -= dt; if (tick > 0f) return; tick = 2f
        if (!g.hasHome || g.underground || g.deep.active || g.space.active || g.raiding || g.voyage.lifting || g.voyage.landing || g.rail.riding || !g.started) return
        for (t in listOf<Town?>(null) + g.towns.others) if (give(t)) return
        // no level ground anywhere for a deck? Then they put it together in the square
        if (!g.skim.built && Settlement.level(g) >= 3 && g.atCamp() && g.buildings.none { it.plan == Plan.SKYPORT } && tried[key(null, Plan.SKYPORT)] == g.day) { g.skim.built = true; g.skim.unpack(g.homeX + 0.5f, g.homeY.toFloat(), g.homeZ - 3f); present() }
    }
    private fun key(t: Town?, p: Plan) = (t?.key ?: Game.pack(g.homeX, g.homeY, g.homeZ)) * 64 + p.ordinal
    private fun give(t: Town?): Boolean {
        val lvl = t?.level ?: Settlement.level(g); val b = t?.buildings ?: g.buildings; if (lvl < 2 || (t?.off ?: g.stat("folk_off")) != 0) return false
        for ((p, at) in gifts) { if (lvl < at || b.any { it.plan == p } || tried[key(t, p)] == g.day) continue
            if (!g.ahead.walked("give ${t?.key ?: 0L}", t?.x ?: g.homeX, t?.z ?: g.homeZ, (t?.radius ?: g.townRadius()).toInt() + 24)) return true
            tried[key(t, p)] = g.day
            if (t == null) { val s = g.folk.site(p) ?: return true
                if (g.dist2(s[0].toFloat(), s[2].toFloat(), g.player.x, g.player.z) < 70f * 70f && g.world.ready(s[0], s[2]) && g.world.ready(s[0] + p.w, s[2] + p.d)) { g.startBuilding(p, s[0], s[1], s[2], s[3]); g.say("The people of ${g.townName()} start on ${g.towns.article(p.title)}. Nobody asked them to.") } else g.folk.raise(p, s) }
            else { val up = g.towns.visit(t) { g.folk.site(p)?.let { g.folk.raise(p, it) } != null }; if (up && p == Plan.WAYGATE) g.say("Word from ${t.name}: they've raised a Waygate.") }
            return true }
        return false
    }
    /** Something that does more than stand there has been finished. */
    fun built(b: Building) {
        when (b.plan) {
            Plan.SKYDOCK -> if (!g.towns.elsewhere || !g.sky.built) g.sky.moor(b)
            Plan.SKYPORT -> if (!g.skim.built && (!g.towns.elsewhere || Settlement.level(g) >= 3)) { g.skim.moor(b); present() }
            Plan.WAYGATE -> g.tip("waygate", "A Waygate! Any two of your towns that have one are a step apart. Walk into the light, or tap it, and choose where to go. A town raises its own once it's a village. You can also warp from the Journal, under Cities, whenever you're in a town with a gate.")
            Plan.MAGLEV, Plan.UNDERTRAIN -> g.rail.stale()
            Plan.STARGATE, Plan.HANGAR, Plan.TURRET, Plan.SHIELDSPIRE -> g.stars.built(b)
            Plan.SHOP -> g.biz.open()
            Plan.EMBASSY -> { g.bump("embassies"); g.say("The Embassy is open. Go to the counter to speak with anyone you've met, on any world.") }
            Plan.OUTPOST -> g.tip("outpost", "A Field Base! You'll wake here if you fall, wounds close by its fire, and if there's fighting on this world, four more fighters will come from it.")
            Plan.WINDTOWER, Plan.POWERHOUSE, Plan.LEYWELL, Plan.GOLEMWORKS, Plan.WEATHERSPIRE, Plan.ELEVATOR, Plan.SIGNAL, Plan.SKYISLE -> if (!g.towns.stranger) g.works.built(b)
            Plan.HOMESTEAD -> g.tip("homestead", if (g.love.spouse != null) "Your house is finished! You and ${g.love.spouse!!.first} live here now." else "Your own house! If you marry, this is where you'll live, and where children will grow up.")
            else -> {}
        }
    }
    private var gift = false
    private fun present() { gift = true }
    /** Good news waits until your hands are free. */
    fun news(): Dialog? {
        if (!gift || !g.skim.built) return null; gift = false
        return Dialog("For you", "They've been whispering for days, and stopping when you came by. Now they pull off the sheet.\n\nIt's long and low, brass and blue, and it hangs a hand's width off the ground, humming to itself. It's called a skimmer. They've all had a go already, and they're only a little sorry.\n\n(It goes wherever you go. Tap Skimmer, beside the map, and it comes to you: anywhere in the open, day or night. It's far faster than the airship, and it follows the ground by itself.)",
            listOf("Take it up now" to { q: Game -> q.dialog = null; if (q.skim.callable) q.skim.call() }, "Later. Thank you, all of you" to { q: Game -> q.dialog = null }), 0xFF9AE8F0)
    }
}

/** One end of a railway: the platform, and the town around it (null: the one you're in). */
class Stop(val name: String, val town: Town?, val b: Building) { val x get() = b.cx; val z get() = b.cz; val y get() = b.y + 11.6f; val key get() = Game.pack(b.x, b.y, b.z) }

/** A stretch of guideway between two stations. It keeps its own height over hills, and takes no notice of roads. */
class Guideway(val a: Stop, val b: Stop, gen: com.spyderrex.sigilwild.engine.WorldGen) {
    val len = max(1f, sqrt((b.x - a.x) * (b.x - a.x) + (b.z - a.z) * (b.z - a.z))); val ux = (b.x - a.x) / len; val uz = (b.z - a.z) / len; val yaw = atan2(uz, ux)
    private val n = max(2, (len / STEP).toInt() + 1); private val h = FloatArray(n); val low = FloatArray(n)
    init {
        for (i in 0 until n) { val s = i * len / (n - 1); val x = floor(a.x + ux * s).toInt(); val z = floor(a.z + uz * s).toInt(); low[i] = max(gen.height(x, z), gen.waterLevel(x, z)) + 1f; h[i] = low[i] + 10.5f }
        val step = len / (n - 1) * 0.2f
        for (i in 1 until n) h[i] = max(h[i], h[i - 1] - step); for (i in n - 2 downTo 0) h[i] = max(h[i], h[i + 1] - step)
        repeat(3) { var p = h[0]; for (i in 1 until n - 1) { val v = max((p + h[i] * 2 + h[i + 1]) / 4f, low[i] + 7.5f); p = h[i]; h[i] = v } }
        // down (or up) to the platforms at either end
        val k = min(6, n / 2); for (i in 0 until k) { val f = i / k.toFloat(); val e = f * f * (3 - 2 * f); h[i] = a.y + (h[i] - a.y) * e; h[n - 1 - i] = b.y + (h[n - 1 - i] - b.y) * e }
    }
    private fun at(v: FloatArray, s: Float): Float { val q = (s / len * (n - 1)).coerceIn(0f, n - 1.001f); val i = q.toInt(); return v[i] + (v[min(n - 1, i + 1)] - v[i]) * (q - i) }
    fun y(s: Float) = at(h, s); fun ground(s: Float) = at(low, s)
    fun x(s: Float) = a.x + ux * s; fun z(s: Float) = a.z + uz * s
    fun slope(s: Float) = atan2(y(min(len, s + 2f)) - y(max(0f, s - 2f)), min(len, s + 2f) - max(0f, s - 2f))
    companion object { const val STEP = 8f; const val CRUISE = 26f; const val WAIT = 14f }
}

/** The trains: magnetic lines strung over the hills between your cities, and the quiet ones that run beneath everything. */
class Rail(private val g: Game) {
    @Volatile var lines: List<Guideway> = emptyList(); private set
    private var sig = 0L; private var tick = 1f; private var known = HashSet<Long>()
    val cam = 8f
    fun stale() { tick = 0f; sig = -1L }
    private fun stops(p: Plan): List<Stop> {
        val l = ArrayList<Stop>(); if (g.hasHome) g.buildings.firstOrNull { it.plan == p && it.done }?.let { l += Stop(g.townName(), null, it) }
        for (t in g.towns.others) t.buildings.firstOrNull { it.plan == p && it.done }?.let { l += Stop(t.name, t, it) }
        return l
    }
    fun has(t: Town?) = (t?.buildings ?: g.buildings).any { (it.plan == Plan.MAGLEV || it.plan == Plan.UNDERTRAIN) && it.done }
    /** Towns a train from here can reach: by the high line, or by the low one. */
    fun reach(p: Plan): List<Stop> { val s = stops(p); return if (s.none { it.town == null }) emptyList() else s.filter { it.town != null } }
    fun canGo(t: Town) = g.hasHome && !g.underground && !g.aloft && !riding && !g.raiding && g.atCamp() && (reach(Plan.MAGLEV) + reach(Plan.UNDERTRAIN)).any { it.town === t }
    /** Joined to the town you're in by rail of either kind. */
    fun joined(t: Town) = listOf(Plan.MAGLEV, Plan.UNDERTRAIN).any { p -> g.buildings.any { it.plan == p && it.done } && t.buildings.any { it.plan == p && it.done } }

    fun step(dt: Float) {
        tick -= dt; if (tick > 0f || riding) return; tick = 2.5f
        val s = stops(Plan.MAGLEV); var k = 7L; for (q in s.sortedBy { it.key }) k = k * 31 + q.key + q.name.hashCode() + (if (q.town == null) 1 else 0); if (k == sig) return
        // each new station joins the nearest that's already on the line
        val had = lines; val gen = g.world.gen
        val told = g.ahead.ask("rail $k") { val out = ArrayList<Guideway>(); val left = s.sortedBy { it.key }.toMutableList(); val on = ArrayList<Stop>(); if (left.isNotEmpty()) on += left.removeAt(0)
        while (left.isNotEmpty()) { var bd = 1e18f; var ba = on[0]; var bb = left[0]; for (a in on) for (b in left) { val d = g.dist2(a.x, a.z, b.x, b.z); if (d < bd) { bd = d; ba = a; bb = b } }; out += had.firstOrNull { it.a.key == ba.key && it.b.key == bb.key }?.takeIf { it.a.town === ba.town && it.b.town === bb.town } ?: Guideway(ba, bb, gen); on += bb; left -= bb }; out } ?: return
        @Suppress("UNCHECKED_CAST") val out = told.v as? List<Guideway> ?: return; sig = k; lines = out
        for (t in out) { val id = "rail_${abs((t.a.key * 31 + t.b.key).hashCode())}"; if (g.stat(id) == 0) { g.stats[id] = 1; g.bump("rail"); opened = Dialog("The line opens", "They cut the ribbon three times, because the first two times somebody was looking the wrong way.\n\nThe first train lifts off its cradle without a sound and leans into the hills toward ${if (t.a.town == null) t.b.name else t.a.name}. There's nothing under it but light.\n\n(${t.a.name} and ${t.b.name} are joined by maglev. They share their stockpiles, trade brings silver every dawn, and you can ride: go to the station, or tap Train in the Journal, under Cities.)", listOf("All aboard" to { q: Game -> q.dialog = null }), 0xFF7AE8FF) } }
    }
    private var opened: Dialog? = null
    fun news(): Dialog? { val d = opened; opened = null; return d }

    fun stationDialog(near: Building?) {
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val up = near?.plan != Plan.UNDERTRAIN; val p = if (up) Plan.MAGLEV else Plan.UNDERTRAIN
        val l = reach(p); fun far(s: Stop) = sqrt(g.dist2(s.x, s.z, g.player.x, g.player.z)).toInt()
        if (!g.raiding) for (s in l.sortedBy { far(it) }) opts += "${if (g.towns.isMain(s.town)) "★ " else ""}${s.name}  ·  ${far(s)}m" to { q: Game -> q.dialog = null; go(s.town!!, p) }
        opts += "Not today" to { q: Game -> q.dialog = null }
        g.dialog = Dialog(p.title, if (g.raiding) "The boards all say the same thing: DELAYED. It's the raiders." else if (l.isEmpty()) (if (up) "The platform is swept, the lamps are lit, and there's nowhere to go yet.\n\nA line opens by itself once another of your towns has a Maglev Station." else "Cool air comes up the stairs. There's only the one station so far.\n\nThe tunnel opens once another of your towns has an Undertrain Station.") + "\n\n(Once one of your towns is ${if (up) "a city" else "a town"}, any of your villages can have a station.)"
            else if (up) "The next train is already coming in, without a sound. Where to?" else "The next train is due in a moment. Where to?", opts, 0xFF7AE8FF)
    }

    // ------------------------------------------------------------------ riding
    @Volatile var riding = false; private set
    /** Below ground: the world goes away, and there's only the tunnel. */
    @Volatile var tunnel = false; private set
    private class Leg(val t: Guideway, val fwd: Boolean)
    private var legs: List<Leg> = emptyList(); private var dest: Town? = null; private var s = 0f; private var v = 0f; private var total = 0f; private var clock = 0f; private var moved = false; private var skipIt = false; private var name = ""; private var hum = 0f
    var yaw = 0f; private set; var pitch = 0f; private set; val rushing get() = v; var roll = 0f; private set; val time get() = clock
    var x = 0f; private set; var y = 0f; private set; var z = 0f; private set
    fun line(): String? = if (!riding) null else if (tunnel) "Undertrain to $name" else "To $name  ·  ${max(0f, total - s).toInt()}m"
    fun skip() { if (riding) skipIt = true }

    fun go(t: Town, p: Plan = if (reach(Plan.MAGLEV).any { it.town === t }) Plan.MAGLEV else Plan.UNDERTRAIN) {
        if (!canGo(t)) { g.say(if (g.raiding) "Nothing runs while there are raiders about." else "The trains leave from the station in a town of yours."); return }
        if (p == Plan.MAGLEV) { stale(); step(0f); legs = route(t) ?: return; total = legs.sumOf { it.t.len.toDouble() }.toFloat(); s = 0.5f }
        else { val b = g.buildings.first { it.plan == Plan.UNDERTRAIN && it.done }; val o = t.buildings.first { it.plan == Plan.UNDERTRAIN && it.done }; yaw = atan2(o.cz - b.cz, o.cx - b.cx); total = 11f; s = 0f }
        g.leaveMount(); g.cancelAct(); dest = t; name = t.name; v = 0f; clock = 0f; moved = false; skipIt = false; roll = 0f; tunnel = p == Plan.UNDERTRAIN; riding = true
        g.sound(Sfx.SCI_DOOR); g.sound(Sfx.WHISTLE); g.bump("train"); g.bump(if (tunnel) "undertrain" else "maglev"); if (!tunnel) place(); g.camYaw = yaw + (if (tunnel) 0f else 0.45f); g.camPitch = if (tunnel) -0.08f else -0.14f
        g.tip("train", "Sit back and look around: drag to turn your head. Tap Arrive now if you're in a hurry.")
    }
    /** The way there, changing trains without getting up. */
    private fun route(t: Town): List<Leg>? {
        val l = lines; val from = l.flatMap { listOf(it.a, it.b) }.firstOrNull { it.town == null } ?: return null
        val seen = hashSetOf(from.key); val q = ArrayDeque<Pair<Stop, List<Leg>>>(); q += from to emptyList()
        while (q.isNotEmpty()) { val (at, way) = q.removeFirst(); if (at.town === t) return way
            for (e in l) { val o = if (e.a.key == at.key) e.b else if (e.b.key == at.key) e.a else continue; if (seen.add(o.key)) q += o to (way + Leg(e, e.a.key == at.key)) } }
        return null
    }
    private fun place(at: Float = s, set: Boolean = true): FloatArray {
        var r = at.coerceIn(0f, total); var leg = legs.last(); for (l in legs) { if (r <= l.t.len) { leg = l; break }; if (l !== legs.last()) r -= l.t.len }
        val q = if (leg.fwd) r.coerceAtMost(leg.t.len) else leg.t.len - r.coerceAtMost(leg.t.len); val o = floatArrayOf(leg.t.x(q), leg.t.y(q), leg.t.z(q), if (leg.fwd) leg.t.yaw else leg.t.yaw + PI.toFloat(), leg.t.slope(q) * (if (leg.fwd) 1f else -1f))
        if (set) { x = o[0]; y = o[1]; z = o[2]; yaw = o[3]; pitch = o[4] }; return o
    }
    /** Where the cars behind the first one are. */
    fun car(k: Int): FloatArray = place(s - k * 4.3f, false)
    fun ride(dt: Float) {
        val p = g.player; clock += dt; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; p.onGround = true; p.inWater = false; p.headInWater = false; g.graceT = max(g.graceT, 2f)
        val t = dest ?: run { stop(); return }
        if (tunnel) {
            v = min(1f, clock * 0.5f) * 24f * (if (clock > total - 2f && ready(t)) max(0.12f, (total - clock) / 2f) else 1f); s += v * dt
            if (!moved && clock > 1.2f) { moved = true; p.x = t.cx; p.z = t.cz; p.y = t.y + 1f }
            if (moved && (clock >= total || skipIt) && ready(t)) arrive(t)
            return
        }
        val far = total - s; var want = min(30f, sqrt(max(0f, far) * 2f * 5.5f) + 0.8f); val o = place()
        // no faster than the land can be made ready ahead of it
        val hx = cos(o[3]); val hz = sin(o[3]); fun there(d: Float) = g.world.ready(floor(o[0] + hx * d).toInt(), floor(o[2] + hz * d).toInt())
        if (far > 20f) { if (!there(14f)) want = min(want, 5f) else if (!there(32f)) want = min(want, 12f) else if (!there(46f)) want = min(want, 21f) }
        v += (want - v).coerceIn(-14f * dt, 6.5f * dt); s += v * dt; val was = yaw; place(); var da = yaw - was; while (da > PI) da -= (2 * PI).toFloat(); while (da < -PI) da += (2 * PI).toFloat(); if (abs(da) > 0.01f) g.camYaw += da
        p.x = x; p.z = z; p.y = y + 0.5f; p.yaw = yaw
        if (skipIt || s >= total - 0.6f) arrive(t)
    }
    private fun ready(t: Town) = g.world.readyAround(t.cx, t.cz, 2)
    private fun arrive(t: Town) {
        val under = tunnel; val b = t.buildings.firstOrNull { it.plan == (if (under) Plan.UNDERTRAIN else Plan.MAGLEV) }; riding = false; tunnel = false; dest = null; legs = emptyList()
        g.goTo(Towns.Seat(t.name, t.x, t.y, t.z, t)); val p = g.player
        if (b != null) { val f = g.travel.front(b); p.x = f[0]; p.y = f[1]; p.z = f[2]; p.yaw = atan2(f[2] - b.cz, f[0] - b.cx); g.camYaw = p.yaw
            if (g.world.ready(floor(p.x).toInt(), floor(p.z).toInt())) { var n = 0; while (!p.free(g.world, p.x, p.y, p.z) && n++ < 20) p.y += 1f } else g.started = false }
        for (m in g.mobs) if (m.npc?.let { it.following && !it.wait } == true || m.tame && !m.herd && !m.sitting) { m.x = p.x - cos(p.yaw); m.z = p.z - sin(p.yaw); m.y = p.y; m.settle() }
        g.sound(Sfx.CHIME)
    }
    fun stop() { riding = false; tunnel = false; dest = null; legs = emptyList() }
}
