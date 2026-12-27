package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.StarKind
import com.spyderrex.sigilwild.engine.StarSystem
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Something you can fly to: a world, a star, a station, a field of rocks, a wreck, or something alive. */
class Orb(val kind: Int, val name: String, val r: Float, val planet: Planet? = null, val race: Race? = null, val seed: Int = 0, val fleet: Armada? = null, val post: Post? = null) {
    var x = 0f; var y = 0f; var z = 0f; var used = false
    /** A short name, for over its head. */
    val tag get() = if (fleet?.kind == Armada.BLOCKADE) "Shear blockade" else post?.name ?: name
    /** What a fight has already cost a fleet: darts, gunships, and how much is left of the big one and its lamps. */
    var worn: IntArray? = null
    companion object { const val STAR = 0; const val WORLD = 1; const val STATION = 2; const val ROCKS = 3; const val HULK = 4; const val WHALE = 5; const val HOLE = 6; const val FLEET = 7; const val POST = 8; const val LAMP = 9 }
}
class Rock(var x: Float, var y: Float, var z: Float, val r: Float, val ore: Int, val spin: Float) { var hp = (3 + r * 2.5f).toInt() }
/** Something that flies and fights. Kinds: 0 a dart, 1 a gunship, 2 a carrier, 3 a flagship; the last two have shield lamps along them. */
class Foe(var x: Float, var y: Float, var z: Float, val big: Boolean, val seed: Int = 0, val kind: Int = if (big) 1 else 0, val col: Long = 0xFF3A6AL, val nodes: IntArray = IntArray(0)) { var hp = if (big) 130 else 48; var max = hp; var yaw = 0f; var cd = 2f; var t = 0f; var vx = 0f; var vy = 0f; var vz = 0f; var hurt = 0f; var aim: Foe? = null }
class Shot(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val dmg: Int, val mine: Boolean) { var life = 2.4f; var aim: Any? = null; var boom = 0f; var friend = false }
class Float3(var x: Float, var y: Float, var z: Float, val id: Int, val n: Int) { var t = 0f }
/** What the space view needs drawn over it. */
class SpaceLabel(val fx: Float, val fy: Float, val text: String, val sub: String, val color: Int, val body: Orb, val aimed: Boolean)
class SpaceHud(val system: String, val target: String?, val dist: Float, val speed: Float, val hull: Float, val hullMax: Float, val fuel: Int, val act: String?, val bodies: List<Orb>, val auto: Boolean, val warping: Boolean, val foes: Int, val card: List<String>, val foeAt: FloatArray? = null, val line: String? = null, val big: Triple<Float, Int, Int>? = null, val torp: Float = 0f)

/** Flight between the worlds. Your ship flies like a kite and stops like a cat: point it, push it, or name a place and let it take you there. */
class Space(private val g: Game) {
    @Volatile var active = false
    @Volatile var sys: StarSystem = Cosmos.system(g.homeSeed, 0, 0, 0)!!
    var x = 0f; var y = 0f; var z = 0f; var yaw = 0f; var pitch = 0f; var roll = 0f; var speed = 0f
    @Volatile var bodies: List<Orb> = emptyList()
    @Volatile var target: Orb? = null
    @Volatile var auto = false
    val rocks = CopyOnWriteArrayList<Rock>(); val foes = CopyOnWriteArrayList<Foe>(); val shots = CopyOnWriteArrayList<Shot>(); val loot = CopyOnWriteArrayList<Float3>()
    val dust = CopyOnWriteArrayList<Particle>()
    @Volatile var warpT = 0f; private var warpTo: LongArray? = null; private var knot = false
    var clock = 0f; val fight = Dogfight(g, this); val wing get() = fight.wing; private var calmT = 0f; private var hitT = 0f; var near: Orb? = null; private var humT = 0f
    @Volatile var labels: List<SpaceLabel> = emptyList()
    /** Where the camera hangs, trailing a little behind your turns. */
    var camYaw = 0f; var camPitch = 0f
    private val r get() = g.rnd
    val v get() = g.voyage

    // ------------------------------------------------------------------ arriving
    /** The day you left the ground, if you haven't touched it since: life goes on down there without you. */
    fun left(): Int? = g.stats.remove("up_day")?.let { it - 1 }?.takeIf { it >= 0 }
    fun enter(from: Long) { if (g.stat("up_day") == 0) g.stats["up_day"] = g.day + 1

        g.realms.quit()
        sys = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(from), Cosmos.sxOf(from), Cosmos.syOf(from))!!
        build(); val b = bodies.firstOrNull { it.planet?.id == from } ?: bodies.firstOrNull { it.post?.kind == Berth.STATION && it.post.deck == from } ?: bodies.first()
        // on the bright side, with the world you've just left filling half the window
        val q = dayside(b, 1.6f, 30f, 0.9f); place(q[0], q[1], q[2]); yaw = atan2(b.z - z, b.x - x) + 0.62f; camYaw = yaw
        start(); g.say("The sky lets go of you."); g.tip("space", "You're flying! The stick steers; hold Boost to go faster, and the ship slows by itself near a world. Or tap a name on the screen, then Fly there, and it takes you. When you're close to a world, tap Land.")
    }
    /** A place near a body, on the side its sun lights, a little round to one side. */
    private fun dayside(b: Orb, k: Float, d: Float, turn: Float): FloatArray { val l = sqrt(b.x * b.x + b.z * b.z).coerceAtLeast(1f); val a = atan2(-b.z / l, -b.x / l) + turn; val r = b.r * k + d; return floatArrayOf(b.x + cos(a) * r, b.y + b.r * 0.35f, b.z + sin(a) * r) }
    private var faceT = 0f
    private fun place(px: Float, py: Float, pz: Float) { x = px; y = py; z = pz }
    private fun start() { active = true; pitch = 0f; roll = 0f; speed = 14f; target = null; auto = false; fight.fresh(); loot.clear(); dust.clear(); faceT = 0f; near = null; g.input.jump = false; g.input.attack = false; g.input.sink = false }

    private fun build() {
        val s = Noise.hashInt(sys.sx, sys.sy, 91 + sys.galaxy, g.homeSeed); val out = ArrayList<Orb>(); fun h(k: Int) = Noise.hash(k, 1, 1, s)
        out += Orb(if (sys.star == StarKind.HOLE) Orb.HOLE else Orb.STAR, sys.name.let { if (sys.star == StarKind.HOLE) "The Knot of $it" else if (sys.isHome) "Your suns" else it }, 130f * sys.star.size)
        for (p in sys.planets) out += Orb(Orb.WORLD, p.name, p.radius, p)
        fun at(b: Orb, k: Int, d: Float) { val a = h(k) * 6.283f; b.x = cos(a) * d; b.z = sin(a) * d; b.y = (h(k + 1) - 0.5f) * d * 0.12f; out += b }
        sys.station?.let { at(Orb(Orb.STATION, "${it.folk} station", 22f, race = it, seed = s), 10, if (sys.isHome) 1650f else 800f + h(12) * 700f) }
        at(Orb(Orb.ROCKS, "Asteroid field", 90f, seed = s + 1), 13, 1000f + h(15) * 1300f)
        if (sys.wrecks) at(Orb(Orb.HULK, "Drifting hulk", 12f, seed = s + 2), 16, 900f + h(18) * 1500f)
        if (h(19) < 0.45f) at(Orb(Orb.WHALE, "Something large", 40f, seed = s + 3), 20, 1200f + h(22) * 900f)
        for (b in out) if (b.kind == Orb.HULK && g.stat("hulk_${sys.key}") > 0) b.used = true
        fleets = g.stars.fleets(sys).map { Orb(Orb.FLEET, it.title, if (it.great > 0) 40f else 24f, seed = it.key.hashCode() and 0xFFFF, fleet = it) }; bodies = out + yours() + fleets; orbit(); rocks.clear()
        val f = out.firstOrNull { it.kind == Orb.ROCKS }; if (f != null) { val q = java.util.Random(f.seed.toLong()); repeat(34) { rocks.add(Rock(f.x + (q.nextFloat() - 0.5f) * 230f, f.y + (q.nextFloat() - 0.5f) * 80f, f.z + (q.nextFloat() - 0.5f) * 230f, 2.2f + q.nextFloat() * q.nextFloat() * 9f, q.nextInt(4), q.nextFloat() - 0.5f)) } }
    }
    private var fleets: List<Orb> = emptyList()
    /** What you've built round this star, and anybody waiting to be found here. */
    private fun yours(): List<Orb> = g.frontier.at(sys.key).map { p -> Orb(Orb.POST, p.name, when (p.kind) { Berth.STATION -> 8f + p.stage * 5.5f; Berth.ROCKS -> 7f + p.stage; Berth.HOOK -> 4f + p.stage; Berth.SUN -> 7f }, seed = p.id, post = p) } + (if (g.frontier.job?.let { it.kind == Frontier.LOST && it.key == sys.key } == true) listOf(Orb(Orb.LAMP, "A blinking lamp", 5f, seed = 5)) else emptyList())
    fun posted() { if (!active) return; val t = target?.post; bodies = bodies.filter { it.kind != Orb.POST && it.kind != Orb.LAMP && it.kind != Orb.FLEET } + yours() + fleets; if (target != null && target !in bodies) target = if (t != null) bodies.firstOrNull { it.post === t } else null; orbit() }
    /** The station of yours you're close enough to touch. */
    val alongside: Post? get() = near?.post?.takeIf { it.kind == Berth.STATION }
    fun fleet() = g.frontier.fleet
    fun day() = g.day
    /** Ships of yours, going about their business. */
    fun traffic() = g.ships.lanes()
    private fun settle(b: Orb) {
        val sun = bodies.firstOrNull() ?: return; val p = b.post
        if (p == null) { val f = bodies.firstOrNull { it.kind == Orb.ROCKS }; b.x = (f?.x ?: 900f) * 0.8f; b.y = 60f; b.z = (f?.z ?: 0f) * 0.8f; return }
        when (p.kind) {
            Berth.STATION, Berth.HOOK -> { val w = (if (p.kind == Berth.HOOK) bodies.firstOrNull { it.planet?.id == p.world } else if (sys.isHome) bodies.firstOrNull { it.planet?.isHome == true } else bodies.firstOrNull { it.kind == Orb.WORLD && it.planet!!.parent < 0 }) ?: sun; val a0 = atan2(sun.z - w.z, sun.x - w.x); val a = if (w === sun) p.id * 1.3f else a0 + (if (p.kind == Berth.HOOK) 1.9f else -0.95f); val d = if (w === sun) w.r * 2.6f + 120f else if (p.kind == Berth.HOOK) w.r * 1.3f + 14f + b.r else w.r * 1.5f + 85f + b.r
                b.x = w.x + cos(a) * d; b.y = w.y + (if (p.kind == Berth.HOOK) w.r * 0.18f else 16f); b.z = w.z + sin(a) * d }
            Berth.ROCKS -> { val f = bodies.firstOrNull { it.kind == Orb.ROCKS } ?: sun; b.x = f.x; b.y = f.y + 58f; b.z = f.z }
            Berth.SUN -> { val d = sun.r * 2.3f + 16f; b.x = sun.x + cos(p.id * 0.9f + 0.4f) * d; b.y = sun.y + 26f; b.z = sun.z + sin(p.id * 0.9f + 0.4f) * d }
        }
    }
    /** Somebody has arrived, or gone. */
    fun refresh() { if (!active) return; val now = g.stars.fleets(sys); if (now.map { it.key } == fleets.map { it.fleet!!.key } && fleets.none { it.used }) return; val old = fleets; fleets = now.map { a -> old.firstOrNull { it.fleet!!.key == a.key && !it.used } ?: Orb(Orb.FLEET, a.title, if (a.great > 0) 40f else 24f, seed = a.key.hashCode() and 0xFFFF, fleet = a) }; bodies = bodies.filter { it.kind != Orb.FLEET } + fleets; if (target?.kind == Orb.FLEET && target !in bodies) target = null; orbit() }
    private fun orbit() {  val t = g.day + g.time; for (b in bodies) { val p = b.planet; if (p != null) { val q = Cosmos.place(sys, p, t); b.x = q[0]; b.y = q[1]; b.z = q[2] } else if (b.kind == Orb.WHALE) { val a = clock * 0.01f + b.seed % 7; b.x += cos(a) * 0.12f; b.z += sin(a) * 0.12f } else if (b.kind == Orb.POST || b.kind == Orb.LAMP) settle(b) }; for (b in fleets) { if (b.fleet!!.kind == Armada.RAID) { val q = bodies.firstOrNull { it.post?.id?.toLong() == -b.fleet.near } ?: bodies.first(); val l = sqrt(q.x * q.x + q.z * q.z).coerceAtLeast(1f); b.x = q.x + q.x / l * 230f - q.z / l * 60f; b.y = q.y + 24f; b.z = q.z + q.z / l * 230f + q.x / l * 60f; continue }; val w = bodies.firstOrNull { it.planet?.id == b.fleet.near } ?: continue; val home = w.planet!!.parent.takeIf { it >= 0 }?.let { q -> bodies.firstOrNull { it.planet?.id == sys.planets[q].id } }; val a = if (home != null) atan2(w.z - home.z, w.x - home.x) else b.seed % 628 / 100f; val far = w.r * 1.7f + 210f; b.x = w.x + cos(a) * far; b.y = w.y + 14f; b.z = w.z + sin(a) * far } }

    // ------------------------------------------------------------------ flying
    fun fwd() = floatArrayOf(cos(yaw) * cos(pitch), sin(pitch), sin(yaw) * cos(pitch))
    private fun d(b: Orb) = sqrt((b.x - x) * (b.x - x) + (b.y - y) * (b.y - y) + (b.z - z) * (b.z - z))
    fun reach(b: Orb) = b.r + when (b.kind) { Orb.WORLD -> b.r * 0.95f + 44f; Orb.STATION -> 34f; Orb.HULK -> 26f; Orb.WHALE -> 40f; Orb.HOLE -> 170f; Orb.ROCKS -> 60f; Orb.FLEET -> 200f; Orb.POST -> 40f; Orb.LAMP -> 26f; else -> 120f }

    fun step(dt: Float) {
        clock += dt; orbit()
        if (warpT > 0f) { warpT -= dt; streaks(dt, 14f); camera(); if (warpT <= 0f) emerge(); return }
        val (lx, ly) = g.input.takeLook(); val mx = g.input.moveX; val my = g.input.moveY
        val steer = abs(mx) + abs(my) > 0.12f || abs(lx) + abs(ly) > 2f
        if (steer && auto && abs(mx) + abs(my) > 0.25f) { auto = false; g.say("You take the wheel.") }
        val t = target
        var want = 26f
        if (auto && t != null) {
            // straight there, but never through a sun or a world
            val spot = if (t.kind == Orb.WORLD) dayside(t, 1.85f, 18f, 0.7f) else floatArrayOf(t.x, t.y, t.z)
            var tx = spot[0]; var ty = spot[1]; var tz = spot[2]; val dist = sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z)).coerceAtLeast(0.1f); val ux = (tx - x) / dist; val uy = (ty - y) / dist; val uz = (tz - z) / dist
            for (b in bodies) { if (b === t && t.kind != Orb.WORLD || b.kind != Orb.STAR && b.kind != Orb.WORLD && b.kind != Orb.HOLE) continue; val k = (b.x - x) * ux + (b.y - y) * uy + (b.z - z) * uz; if (k < 0f || k > dist) continue
                val ox = x + ux * k - b.x; val oy = y + uy * k - b.y; val oz = z + uz * k - b.z; val m = sqrt(ox * ox + oy * oy + oz * oz); val clear = if (b === t) b.r * 1.3f + 12f else b.r * 1.6f + 40f
                if (m < clear) { val q = if (m > 1f) 1f / m else 0f; tx = b.x + (if (q == 0f) 0f else ox * q) * clear * 1.25f; ty = b.y + (if (q == 0f) 1f else oy * q) * clear * 1.25f; tz = b.z + (if (q == 0f) 0f else oz * q) * clear * 1.25f; break } }
            val wy = atan2(tz - z, tx - x); val wp = asin(((ty - y) / sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z)).coerceAtLeast(0.1f)).coerceIn(-1f, 1f))
            val da = wrap(wy - yaw); yaw += da * min(1f, dt * 2.2f); pitch += (wp - pitch) * min(1f, dt * 2.2f); roll += ((da * 1.2f).coerceIn(-0.7f, 0.7f) - roll) * min(1f, dt * 3f)
            want = if (abs(da) > 0.6f) 40f else 460f
            if (if (t.kind == Orb.WORLD) dist < 11f + speed * 0.08f else dist < reach(t) * 0.92f) { auto = false; want = 12f; faceT = 3f; g.say(when (t.kind) { Orb.WORLD -> "You slide into orbit around ${t.name}."; Orb.HOLE -> "The light bends. The Knot turns slowly in front of you."; else -> "You've reached ${t.name.replaceFirstChar { it.lowercase() }}." }) }
        } else {
            // having arrived, turn to look at it
            faceT -= dt; if (faceT > 0f && (steer || g.input.jump || g.input.attack || t == null)) faceT = 0f
            if (faceT > 0f && t != null) { run { val l = d(t).coerceAtLeast(1f); yaw += wrap(atan2(t.z - z, t.x - x) + 0.16f - yaw) * min(1f, dt * 1.8f); pitch += (asin(((t.y - y) / l).coerceIn(-1f, 1f)) - pitch) * min(1f, dt * 1.8f); want = 0f } }
            // with Fire held and your thumb off the stick, the ship leans toward the nearest black ship by itself
            if (g.input.attack && !steer) nearFoe()?.let { e -> val l = sqrt((e.x - x) * (e.x - x) + (e.y - y) * (e.y - y) + (e.z - z) * (e.z - z)).coerceAtLeast(1f); val da = wrap(atan2(e.z - z, e.x - x) - yaw); yaw += da.coerceIn(-1f, 1f) * dt * 1.8f; pitch += (asin(((e.y - y) / l).coerceIn(-1f, 1f)) - pitch) * min(1f, dt * 1.6f); roll += ((da * 0.8f).coerceIn(-0.7f, 0.7f) - roll) * min(1f, dt * 3f) }
            yaw += mx * 1.5f * dt + lx * 0.0035f * g.lookSpeed; pitch = (pitch + my * 1.15f * dt - ly * 0.003f * g.lookSpeed).coerceIn(-1.3f, 1.3f)
            roll += ((mx * 0.75f + lx * 0.02f).coerceIn(-0.9f, 0.9f) - roll) * min(1f, dt * 4f)
            want = if (faceT > 0f) 3f else if (g.input.jump) 460f else if (g.input.sink) 0f else 26f
        }
        // the ship won't let you hit anything big, nor hurry past it
        var lim = 460f; var nb: Orb? = null; var nd = 1e9f
        for (b in bodies) { val e = d(b) - b.r; if (b.kind != Orb.ROCKS && b.kind != Orb.FLEET) lim = min(lim, max(if (e < 14f && toward(b)) 3f else 22f, (e - b.r * 0.35f) * 0.85f)); if (d(b) < reach(b) && b.kind != Orb.ROCKS && e < nd) { nd = e; nb = b } }
        if (foes.isNotEmpty()) lim = min(lim, 95f)
        near = nb
        speed += (min(want, lim) - speed) * min(1f, dt * (if (want < speed) 2.4f else 1.1f))
        val f = fwd(); x += f[0] * speed * dt; y += f[1] * speed * dt; z += f[2] * speed * dt
        for (b in bodies) if (b.kind != Orb.ROCKS && b.kind != Orb.FLEET) { val m = d(b); val mn = b.r * 1.08f + 3f; if (m < mn) { val k = mn / m.coerceAtLeast(0.1f); x = b.x + (x - b.x) * k; y = b.y + (y - b.y) * k; z = b.z + (z - b.z) * k } }
        camYaw += wrap(yaw - camYaw) * min(1f, dt * 3.2f); camPitch += (pitch - camPitch) * min(1f, dt * 3.2f)
        streaks(dt, speed / 130f); camera()
        // too near a sun is too near a sun
        bodies.firstOrNull { it.kind == Orb.STAR }?.let { if (d(it) < it.r * 1.45f) { harm(dt * 9f); if (r.nextFloat() < dt) g.say("The hull is blistering. Turn away from the sun!") } }
        fight.step(dt); lootStep(dt)
        // life aboard: slower than on the ground
        g.hunger = max(0f, g.hunger - dt / 34f * Difficulty.drain[g.difficulty]); g.thirst = max(0f, g.thirst - dt / 26f * Difficulty.drain[g.difficulty]); g.lookAfterYourself(dt); g.warmth = min(100f, g.warmth + dt)
        if (g.hunger > 40f && g.thirst > 40f) g.hp = min(g.maxHp.toFloat(), g.hp + dt * 0.8f)
        g.mana = min(g.maxMana.toFloat(), g.mana + dt)
        calmT += dt; if (calmT > 7f && v.hull < v.hullMax) v.hull = min(v.hullMax, v.hull + dt * (if (v.fit[Fit.HULL.ordinal] >= 3) 8f else 2.2f))
        
        while (true) { when (g.input.taps.poll() ?: break) { "use" -> act()?.second?.invoke(); "torp" -> fight.torpedo() } }
    }
    /** Hangs the camera behind the ship, trailing a little on the turns, and never inside anything. */
    fun camera() {
        val big = v.tier >= 2; val back = (if (v.tier >= 4) 58f else if (v.tier == 3) 30f else if (big) 19f else 11.5f) * (1f + min(0.35f, speed / 1300f)); val cp = cos(camPitch); val fx = cos(camYaw) * cp; val fy = sin(camPitch); val fz = sin(camYaw) * cp
        var cx = x - fx * back; var cy = y - fy * back + (if (v.tier >= 4) 17f else if (v.tier == 3) 8f else if (big) 5.2f else 3.1f); var cz = z - fz * back
        for (b in bodies) if (b.kind == Orb.WORLD || b.kind == Orb.STAR || b.kind == Orb.HOLE) { val dx = cx - b.x; val dy = cy - b.y; val dz = cz - b.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f); val m = b.r * 1.03f + 1.5f; if (l < m) { cx = b.x + dx / l * m; cy = b.y + dy / l * m; cz = b.z + dz / l * m } }
        g.camPos[0] = cx; g.camPos[1] = cy; g.camPos[2] = cz; val tilt = camPitch - 0.09f; g.camDir[0] = cos(camYaw) * cos(tilt); g.camDir[1] = sin(tilt); g.camDir[2] = sin(camYaw) * cos(tilt); g.camBack = 0f
    }
    /** Is this spot behind a world or a sun, seen from the camera? */
    fun hidden(px: Float, py: Float, pz: Float): Boolean {
        val c = g.camPos; val dx = px - c[0]; val dy = py - c[1]; val dz = pz - c[2]; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        for (b in bodies) { if (b.kind != Orb.WORLD && b.kind != Orb.STAR && b.kind != Orb.HOLE) continue; val k = ((b.x - c[0]) * dx + (b.y - c[1]) * dy + (b.z - c[2]) * dz) / l; if (k < 0f || k > l) continue
            val ox = c[0] + dx / l * k - b.x; val oy = c[1] + dy / l * k - b.y; val oz = c[2] + dz / l * k - b.z; if (ox * ox + oy * oy + oz * oz < b.r * b.r) return true }
        return false
    }
    private fun toward(b: Orb): Boolean { val f = fwd(); return (b.x - x) * f[0] + (b.y - y) * f[1] + (b.z - z) * f[2] > 0f }
    private fun wrap(a0: Float): Float { var a = a0; while (a > PI_F) a -= 2 * PI_F; while (a < -PI_F) a += 2 * PI_F; return a }
    private fun streaks(dt: Float, k: Float) {
        for (p in dust) { p.life -= dt; if (p.life <= 0f || (p.x - x) * (p.x - x) + (p.y - y) * (p.y - y) + (p.z - z) * (p.z - z) > 160f * 160f) dust.remove(p) else { p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt } }
        val f = fwd(); if (dust.size < 90 && r.nextFloat() < 0.35f + k) repeat(1 + (k * 2).toInt().coerceAtMost(5)) { val a = r.nextFloat() * 6.283f; val q = 8f + r.nextFloat() * 42f; val fx = -sin(yaw); val fz = cos(yaw)
            dust.add(Particle(x + f[0] * 95f + fx * cos(a) * q, y + f[1] * 95f + sin(a) * q, z + f[2] * 95f + fz * cos(a) * q, if (warpT > 0f) -f[0] * 150f else 0f, if (warpT > 0f) -f[1] * 150f else 0f, if (warpT > 0f) -f[2] * 150f else 0f, 5f, 0xFFCFE0FF.toInt(), 0.12f + k * 0.03f, 0f, true)) }
    }

    // ------------------------------------------------------------------ company out here
    fun nearFoe(): Foe? = foes.minByOrNull { (it.x - x) * (it.x - x) + (it.y - y) * (it.y - y) + (it.z - z) * (it.z - z) }
    /** Alongside somebody who'd rather there was no shooting. */
    val docking get() = near?.kind == Orb.STATION
    fun stir() { calmT = 0f }
    fun shove(dx: Float, dy: Float, dz: Float) { x += dx; y += dy; z += dz }
    companion object {
        /** The shield lamps on a big ship: where they are along it. */
        private val NODES = arrayOf(floatArrayOf(17f, 3.6f, 0f), floatArrayOf(-18f, 4.8f, 0f), floatArrayOf(-4f, 1.4f, 13f), floatArrayOf(-4f, 1.4f, -13f), floatArrayOf(10f, -5f, 0f), floatArrayOf(-10f, -5f, 0f))
        fun node(i: Int) = NODES[i % NODES.size]
        fun size(e: Foe) = if (e.kind == 3) 1.55f else 1f
        fun nodeAt(e: Foe, i: Int): FloatArray { val q = node(i); val k = size(e); val c = cos(e.yaw); val s = sin(e.yaw); return floatArrayOf(e.x + (q[0] * c - q[2] * s) * k, e.y + (q[1] + (if (q[1] > 0) 0.9f else -0.9f)) * k, e.z + (q[0] * s + q[2] * c) * k) }
    }
    internal fun sparks(s: Shot, c: Int, n: Int) = burst(s.x, s.y, s.z, c, n, 14f)
    internal fun burst(bx: Float, by: Float, bz: Float, c: Int, n: Int, k: Float) { repeat(n) { dust.add(Particle(bx, by, bz, (r.nextFloat() - 0.5f) * 2 * k, (r.nextFloat() - 0.5f) * 2 * k, (r.nextFloat() - 0.5f) * 2 * k, 0.5f + r.nextFloat() * 0.6f, c, 0.25f + r.nextFloat() * 0.3f, 0f, true)) } }
    internal fun harm(h: Float) { calmT = 0f; v.hull -= h; hitT = 0.4f; if (h > 1f) { g.sound(Sfx.METAL, pitch = 0.6f); g.hurtFlashAsk = true }; if (v.hull <= 0f) lost() }
    internal fun down(e: Foe) { foes.remove(e); if (e.kind >= 2) { for (k in 0..5) { val q = nodeAt(e, k); burst(q[0], q[1], q[2], if (k % 2 == 0) 0xFFFFB050.toInt() else 0xFFFFF0C0.toInt(), 30, 30f) }; g.sound(Sfx.BOOM); g.bump("capitals"); g.gainXp(120); loot.add(Float3(e.x, e.y + 4f, e.z, I.SHEAR_CORE, 3 + e.kind)); loot.add(Float3(e.x + 6f, e.y, e.z, I.STAR_METAL, 6)) } else if (r.nextFloat() < (if (e.big) 0.5f else 0.14f)) loot.add(Float3(e.x, e.y + 2f, e.z, I.SHEAR_CORE, 1)); burst(e.x, e.y, e.z, 0xFFFF9A40.toInt(), 34, 22f); g.sound(Sfx.EXPLODE); g.bump("shears"); g.gainXp(if (e.big) 24 else 10); loot.add(Float3(e.x, e.y, e.z, I.SILVER, 6 + r.nextInt(10))); loot.add(Float3(e.x + 2, e.y, e.z, listOf(I.STARFUEL, I.STEEL, I.AETHER, I.STAR_METAL).random(r), 1 + r.nextInt(2))); if (foes.isEmpty() && fight.fray == null) g.say("Quiet again.") }
    internal fun crack(k: Rock) { rocks.remove(k); burst(k.x, k.y, k.z, 0xFFB8AE9A.toInt(), 16, 12f); g.sound(Sfx.ROCK_BREAK, pitch = 0.8f); val id = when (k.ore) { 0 -> I.IRON; 1 -> I.STAR_METAL; 2 -> I.COAL; else -> if (r.nextFloat() < 0.5f) I.STARGLASS else I.AETHER }; loot.add(Float3(k.x, k.y, k.z, id, 1 + (k.r / 3.5f).toInt())) ; g.bump("rocks") }
    private fun lootStep(dt: Float) { for (q in loot) { q.t += dt; val dx = x - q.x; val dy = y - q.y; val dz = z - q.z; val l = sqrt(dx * dx + dy * dy + dz * dz); if (l < 5f) { loot.remove(q); g.give(q.id, q.n); g.sound(Sfx.PICKUP) } else if (l < 90f) { val s = (110f - l) * 0.9f; q.x += dx / l * s * dt; q.y += dy / l * s * dt; q.z += dz / l * s * dt } else if (q.t > 90f) loot.remove(q) } }
    private fun lost() { v.hull = v.hullMax * 0.5f; fight.clear(); g.sound(Sfx.BOOM, pitch = 0.7f); val home = bodies.firstOrNull { it.planet?.id == v.at } ?: bodies.firstOrNull { it.kind == Orb.WORLD }
        if (home != null) { place(home.x + home.r * 1.6f, home.y + 8f, home.z + home.r * 1.2f) }; auto = false; speed = 0f; g.say("The hull gives, and then a thread you'd forgotten pulls tight. You come to in quiet orbit, a little singed.") }

    // ------------------------------------------------------------------ what you can do where you are
    fun act(): Pair<String, () -> Unit>? {
        val b = near ?: return if (v.tier >= 4 && foes.isEmpty()) "Go\nbelow" to { below() } else null
        return when (b.kind) {
            Orb.WORLD -> "Land" to { land(b.planet!!) }
            Orb.STATION -> "Dock" to { dock(b) }
            Orb.HULK -> if (b.used) null else "Search" to { hulk(b) }
            Orb.WHALE -> "Listen" to { whale(b) }
            Orb.HOLE -> "Enter\nthe Knot" to { knotDialog(b) }
            Orb.POST -> "Dock" to { g.frontier.dock(b.post!!) }
            Orb.LAMP -> "Answer" to { b.used = true; g.frontier.answer(); posted() }
            else -> null
        }
    }
    fun land(p: Planet) { active = false; fight.clear(); labels = emptyList(); g.dialog = null; g.input.jump = false; g.input.attack = false; g.input.sink = false; val same = p.id == g.worlds.id; if (!same) g.worlds.go(p.id) else again(); v.arrive(); g.sound(Sfx.THRUST, pitch = 0.7f); g.bump("landings") }

    /** Down again where you started from. The days you spent up here were days down there as well. */
    private fun again() { g.started = false; val d = g.day - (left() ?: g.day); val laid = g.colonies.arrive(); if (d >= 1 && !laid && g.hasHome) { g.folk.whileAway(d, g.worlds.here); g.towns.dawn(d); if (!g.worlds.away) g.works.dawn(d); g.sea.port.dawn(d) }; g.worlds.here.lastDay = g.day }

    /** Onto the deck of a station of yours. */
    fun board(p: Post) { val id = p.deck; active = false; fight.clear(); labels = emptyList(); g.dialog = null; g.input.jump = false; g.input.attack = false; g.input.sink = false; if (id != g.worlds.id) g.worlds.go(id) else g.started = false; v.arrive(); g.sound(Sfx.SCI_DOOR); g.bump("boarded")
        if (g.stat("deck_${p.id}") == 0) { g.stats["deck_${p.id}"] = 1; g.gainXp(20); g.reading = "${p.name.uppercase()}\n${p.form}\n\nThe lock opens, and there's a street.\n\nIt isn't a long one. It goes from the landing circle to a window, and on the other side of the window there isn't anything at all, for a very long way, and then there's a star.\n\nSomebody has planted flowers.\n\n(The desk by the landing circle runs the station. What you add to it, you'll find here. You can set down a Hearthstone and build, too, as you would anywhere.)" } }
    /** Along the star road: no fuel, no distance. */
    fun road(s: StarSystem) { warpTo = longArrayOf(s.galaxy.toLong(), s.sx.toLong(), s.sy.toLong()); knot = false; roadTo = s.key; warpT = 2.6f; target = null; auto = false; dust.clear(); g.sound(Sfx.WARP, pitch = 1.1f); g.say("The ring fills up with somebody else's evening, and you fly into it.") }
    private var roadTo = -1L
    /** What the big ship has aboard, wherever it is. */
    private fun below() {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val need = v.tank - v.fuel; val got = min(need, g.frontier.have(I.STARFUEL))
        if (need > 0 && got > 0) o += "Fill the tanks from your stores ($got)" to { _ -> var k = got; for (i in listOf(g.works.yard, v.hold, g.stockpile, g.inv)) { val q = min(k, i.count(I.STARFUEL)); if (q > 0) { i.remove(I.STARFUEL, q); k -= q; v.fuel += q } }; g.sound(Sfx.POUR); below() }
        o += "Supper" to { _ -> g.hunger = 100f; g.thirst = 100f; g.hp = g.maxHp.toFloat(); g.mana = g.maxMana.toFloat(); g.say("Somebody has laid the long table, and somebody else has already started."); g.dialog = null }
        o += "Work going" to { _ -> g.frontier.board { below() } }
        if (g.isNight) o += "Sleep until morning" to { _ -> g.dialog = null; g.time = 0.02f; g.day++; g.hp = g.maxHp.toFloat(); g.say("You sleep in your own bed, going very fast.") }
        o += "Back to the wheel" to { _ -> g.dialog = null }
        g.dialog = Dialog(v.shipName.replaceFirstChar { it.uppercase() }, "There's bread in the oven, and washing on a line between two bulkheads, and a great many stars going by the garden.\n\n(Everything in the Yard at home can be had here: Journal, Works.)", o, 0xFFFFE8A0)
    }

    private fun dock(b: Orb) {
        val race = b.race!!; val f = g.worlds.friends(race); val cost = max(1, 5 - f / 4); val room = v.tank - v.fuel; val afford = min(room, g.inv.count(I.SILVER) / cost)
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        if (room > 0) opts += (if (afford > 0) "Fill the tanks: $afford cells for ${afford * cost} silver" else "✗ Fill the tanks ($cost silver a cell)") to { _ -> if (afford > 0) { g.inv.remove(I.SILVER, afford * cost); v.fuel += afford; g.sound(Sfx.POUR) }; dock(b) }
        if (v.hull < v.hullMax) opts += "Mend the hull (free)" to { _ -> v.hull = v.hullMax; g.sound(Sfx.HAMMER); dock(b) }
        opts += "Visit the market" to { _ -> g.worlds.trade(null, race) }
        opts += "Ask for news" to { _ -> rumor(b, race) }
        opts += "Work going" + (g.frontier.job?.let { "  ·  ${it.title}" } ?: "") to { _ -> g.frontier.board { dock(b) } }
        opts += "Eat something hot (3 silver)" to { _ -> if (g.inv.count(I.SILVER) >= 3) { g.inv.remove(I.SILVER, 3); g.hunger = 100f; g.thirst = 100f; g.hp = g.maxHp.toFloat(); g.say("You couldn't say what it was. You have seconds.") }; dock(b) }
        opts += "Cast off" to { _ -> g.dialog = null }
        g.dialog = Dialog(b.name, "A ring of lamps, turning slowly. The ${race.folk} at the lock look you up and down.\n\n\"${Tales.greetings[race]!!.let { it[(g.day) % it.size] }}\"\n\nFuel: ${v.fuel}/${v.tank}   Silver: ${g.inv.count(I.SILVER)}", opts, race.skin)
    }
    private fun rumor(b: Orb, race: Race) {
        val near = ArrayList<StarSystem>(); for (dy in -2..2) for (dx in -2..2) Cosmos.system(g.homeSeed, sys.galaxy, sys.sx + dx, sys.sy + dy)?.let { if (it.key != sys.key) near.add(it) }
        val p = sys.planets.firstOrNull { !it.isHome && g.worlds.notes[it.id]?.healed != true }
        val s = when (r.nextInt(4)) { 0 -> p?.let { "${it.name}? ${it.kind.blurb} ${if (g.peoples.errands.on(it)) "They say: \"${it.goal.title}\". ${g.peoples.errands.gist(it)}" else "Somebody ought to go and read the stones."}" }; 1 -> near.firstOrNull { it.star == StarKind.HOLE }?.let { "There's a knot in the sky at ${it.name}. Ships go in. Now and then a different one comes out, and waves." }; 2 -> near.filter { it.planets.any { q -> q.race != null } }.randomOrNull(r)?.let { q -> val w = q.planets.first { it.race != null }; "The ${w.race!!.folk} have a city on ${w.name}, by the star ${q.name}. ${when (w.soc?.stance) { com.spyderrex.sigilwild.engine.Stance.HOSTILE -> "I wouldn't knock."; com.spyderrex.sigilwild.engine.Stance.PROUD -> "They'll expect you to be impressed."; com.spyderrex.sigilwild.engine.Stance.SHY -> "Don't shout."; else -> "Tell them we sent you." }}" }; else -> null } ?: "Quiet, lately. The good sort of quiet."
        g.dialog = Dialog(b.name, "\"$s\"", listOf("Thanks" to { _: Game -> dock(b) }), race.skin)
    }
    private fun hulk(b: Orb) {
        val k = b.seed and 3; val logs = listOf("The last page of the log is a drawing of a dog, and under it: \"She'd have loved it here.\"", "Everything has been put away neatly. There's a note on the galley door: \"Gone to look at the whales. Back soon.\" The kettle is four hundred years cold.", "The crew left together. Eleven pairs of boots by the lock, in a row, smallest to largest.", "Someone has scratched a map on the bulkhead: nine worlds, joined by lines. Every line but one has been cut through, hard, from the outside.")
        g.dialog = Dialog("A drifting hulk", "No lights. No answer. Your lamp goes in ahead of you.\n\n${logs[k]}", listOf("Take what's useful" to { _: Game -> b.used = true; g.bump("hulk_${sys.key}"); g.bump("hulks"); g.give(I.SILVER, 15 + r.nextInt(25)); g.give(listOf(I.STAR_METAL, I.STARGLASS, I.AETHER).random(r), 2 + r.nextInt(3)); g.give(I.STARFUEL, 1 + r.nextInt(4)); if (r.nextFloat() < 0.4f) { val (a, m) = Gear.loot(r, 3, 1, 2); g.give(a, 1, false, m) }; g.gainXp(15); g.dialog = null },
            "Leave it be" to { _: Game -> b.used = true; g.bump("hulk_${sys.key}"); g.gainXp(20); g.dialog = null; g.say("You close the door gently behind you.") }), 0xFF9AA8B8)
    }
    private fun whale(b: Orb) { val first = g.stat("whales") == 0; val today = g.stat("whale_day") == g.day; if (!today) { g.stats["whale_day"] = g.day; g.bump("whales"); g.gainXp(if (first) 40 else 10); v.fuel = min(v.tank, v.fuel + 3); g.hp = g.maxHp.toFloat(); g.mana = g.maxMana.toFloat(); g.burst.add(50f) }; g.sound(Sfx.HUM, pitch = 0.7f)
        g.dialog = Dialog("Star whales", (if (first) "They're enormous. They're quiet, and then they aren't: a note so low you feel it in your teeth before you hear it.\n\nA calf comes over to look at you with an eye the size of a barn door, decides you're all right, and rolls away under its mother.\n\n" else "The herd slows to let you keep pace a while.\n\n") + (if (today) "They sing, and you just listen." else "The song shakes daylight loose into your tanks. (+3 star fuel, and you feel wonderful.)"), listOf("Stay a little longer" to { _: Game -> g.dialog = null }), 0xFF8AB8FF) }

    // ------------------------------------------------------------------ between the stars
    fun distance(s: StarSystem) = sqrt((s.x - sys.x) * (s.x - sys.x) + (s.y - sys.y) * (s.y - sys.y))
    fun cost(s: StarSystem) = max(1, ceil(distance(s) * (if (g.peoples.knows(com.spyderrex.sigilwild.engine.Art.FOLDSAIL)) 1f else 1.5f)).toInt())
    fun canJump(s: StarSystem): String? = when { !active -> "You have to be in space."; s.key == sys.key -> "You're already here."; v.tier < 2 -> "The Wren can't cross between stars. You need a starship."; foes.isNotEmpty() -> "Not with the Shear so close."; distance(s) > v.range -> "Out of reach: ${"%.1f".format(distance(s))} light-years, and your drive can do ${"%.1f".format(v.range)}."; v.fuel < cost(s) -> "Needs ${cost(s)} star fuel, and you have ${v.fuel}."; else -> null }
    fun jump(s: StarSystem) { canJump(s)?.let { g.say(it); return }; v.fuel -= cost(s); warpTo = longArrayOf(s.galaxy.toLong(), s.sx.toLong(), s.sy.toLong()); knot = false; warpT = 4.2f; target = null; auto = false; dust.clear(); g.sound(Sfx.WARP); g.say("The drive takes hold of a thread, and pulls.") ; g.bump("jumps") }
    private fun knotDialog(b: Orb) { g.dialog = Dialog(b.name, "Up close it isn't black. It's every color at once, going round and round, too tired to be seen.\n\nThe ship's drive hums along with it, as if it knows the tune. On the other side is another galaxy: ${Cosmos.galaxyName(sys.galaxy + 1, g.homeSeed)}." + (if (sys.galaxy > 0) "\n\nOr you could turn the way the thread came from, back toward ${Cosmos.galaxyName(sys.galaxy - 1, g.homeSeed)}." else ""),
        listOf("Go in" to { _: Game -> through(sys.galaxy + 1) }) + (if (sys.galaxy > 0) listOf("Go back" to { _: Game -> through(sys.galaxy - 1) }) else emptyList()) + listOf("Not yet" to { _: Game -> g.dialog = null }), 0xFFFFB060) }
    private fun through(gal: Int) { if (v.tier < 2) { g.dialog = Dialog("Too small", "The Wren shudders and backs away by herself. She'd come out in pieces. This needs a real ship.", listOf("All right" to { _: Game -> g.dialog = null }), 0xFFFFB060); return }; g.dialog = null; warpTo = longArrayOf(gal.toLong(), 0, 0); knot = true; warpT = 6f; target = null; auto = false; g.sound(Sfx.WARP, pitch = 0.7f); g.bump("knots") }
    private fun emerge() {
        val w = warpTo ?: return; warpTo = null; var s = Cosmos.system(g.homeSeed, w[0].toInt(), w[1].toInt(), w[2].toInt())
        if (s == null) { loop@ for (q in 0..6) for (dy in -q..q) for (dx in -q..q) { s = Cosmos.system(g.homeSeed, w[0].toInt(), dx, dy); if (s != null && s!!.star != StarKind.HOLE) break@loop } }
        sys = s ?: return; build(); val p = bodies.firstOrNull { it.kind == Orb.WORLD }; val hole = bodies.firstOrNull { it.kind == Orb.HOLE }
        // you come out where there's something to see: the Knot, or the bright side of the nearest world
        if (hole != null && !knot || p == null) { place(980f, 130f, 0f); yaw = PI_F + 0.12f } else { val q = dayside(p, 3.2f, 90f, 0.8f); place(q[0], q[1], q[2]); yaw = atan2(p.z - z, p.x - x) + 0.2f }; camYaw = yaw
        start(); speed = 60f; if (roadTo == sys.key) bodies.firstOrNull { it.post?.kind == Berth.STATION }?.let { q -> val a = atan2(q.z, q.x) + 0.5f; place(q.x + cos(a) * (q.r + 62f), q.y + 12f, q.z + sin(a) * (q.r + 62f)); yaw = atan2(q.z - z, q.x - x); camYaw = yaw; speed = 14f; target = q }; roadTo = -1L
        val first = g.stat("sys_${sys.key}") == 0; if (first) { g.stats["sys_${sys.key}"] = 1; g.bump("systems"); g.gainXp(12) }
        g.sound(Sfx.LEVEL, pitch = 0.7f); if (knot) g.reading = "${Cosmos.galaxyName(sys.galaxy, g.homeSeed).uppercase()}\n\nEvery constellation you know is gone. In their place are ten thousand you don't, and not one of them has a name yet.\n\nBehind you, the Knot turns slowly, keeping your place."
        g.say("${sys.name}: ${sys.star.title.lowercase()}, ${sys.planets.size} world${if (sys.planets.size == 1) "" else "s"}." + (if (first) " Nobody from home has ever been here." else "")); g.saveRequested = true
    }

    // ------------------------------------------------------------------ for the screen
    fun colorOf(b: Orb): Int = 0xFF000000.toInt() or when (b.kind) { Orb.STAR, Orb.HOLE -> 0xFFD890; Orb.STATION -> b.race!!.skin.toInt(); Orb.ROCKS -> 0xC8B8A0; Orb.HULK -> 0x9AA8B8; Orb.WHALE -> 0x9AC8FF; Orb.POST -> b.post!!.kind.color.toInt(); Orb.LAMP -> 0xFFE070; Orb.FLEET -> b.fleet!!.col.toInt() or 0x606060; else -> if (b.planet!!.isHome) 0x9AE8B0 else 0xE8ECF4 }
    fun aim(b: Orb) { target = b; auto = false }
    fun flyTo(b: Orb) { target = b; auto = true; g.say("Course set for ${b.name}.") }
    fun card(b: Orb): List<String> {
        b.post?.let { p -> return listOf(p.name, "Yours: ${p.form.lowercase()}" + (if (p.kind == Berth.STATION) ", ${g.frontier.people(p)} people" else ""), if (p.hurt >= g.day) "Being mended" else g.frontier.daily(p).take(4).joinToString(", ") { "${it.second} ${I.name(it.first).lowercase()}" } + " a day") }
        if (b.kind == Orb.LAMP) return listOf(b.name, "Long, short, short.", "Somebody's out there.")
        b.fleet?.let { a -> return listOf(b.name, a.about, "${a.darts} fighters, ${a.guns} gunships" + (if (a.great == 2) ", and the flagship" else if (a.great == 1) ", and a carrier" else ""), "Your wing: ${g.stars.wing()}") }; val p = b.planet ?: return listOf(b.name, when (b.kind) { Orb.STAR -> sys.star.title; Orb.STATION -> "Fuel, a market, news and a hot meal"; Orb.ROCKS -> "Shoot the rocks for metal and crystal"; Orb.HULK -> if (b.used) "Searched" else "Dark and silent"; Orb.WHALE -> "Very large, and singing"; else -> "A black hole. The way to another galaxy" })
        val n = g.worlds.notes[p.id]; val out = arrayListOf(p.name, p.kind.title + " · gravity ${"%.1f".format(p.gravity)}" + (if (!p.air && !(p.goal == com.spyderrex.sigilwild.engine.Goal.SKY && g.peoples.errands.over(p))) " · no air" else "") + (if (p.heat > 1) " · burning hot" else if (p.heat < -1) " · freezing" else ""))
        out += if (p.race != null) g.peoples.below(p) else if (p.isHome) "Home" else "No lights below"
        if (n != null) out += (if (n.level >= 0) "${n.colony}: ${Settlement.levels[max(0, n.level)]}, ${n.pop} people. " else "") + (if (p.isHome) "" else g.peoples.brief(p)) else out += "No one from home has set foot here"
        g.stars.word(p.id)?.let { out += it }
        return out
    }
    fun hud(): SpaceHud { val t = target ?: near; return SpaceHud(sys.name + " · " + Cosmos.galaxyName(sys.galaxy, g.homeSeed), t?.name, t?.let { max(0f, d(it) - it.r) } ?: 0f, speed, v.hull, v.hullMax, v.fuel, if (warpT > 0f) null else act()?.first, bodies, auto, warpT > 0f, foes.size, t?.let { card(it) } ?: emptyList(), foeBearing(), fight.line(), fight.big(), fight.torpT) }
    /** Which way to turn for the nearest black ship: right (+) and up (+), or null when it's ahead of you. */
    private fun foeBearing(): FloatArray? { val e = nearFoe() ?: return null; val l = sqrt((e.x - x) * (e.x - x) + (e.y - y) * (e.y - y) + (e.z - z) * (e.z - z)).coerceAtLeast(1f); val a = wrap(atan2(e.z - z, e.x - x) - yaw); val p = asin(((e.y - y) / l).coerceIn(-1f, 1f)) - pitch; return if (abs(a) < 0.45f && abs(p) < 0.35f) null else floatArrayOf(a, p) }

    fun write(o: DataOutputStream) { o.writeBoolean(active); o.writeInt(sys.galaxy); o.writeInt(sys.sx); o.writeInt(sys.sy); o.writeFloat(x); o.writeFloat(y); o.writeFloat(z); o.writeFloat(yaw) }
    fun read(i: DataInputStream) { val a = i.readBoolean(); val gx = i.readInt(); val sx = i.readInt(); val sy = i.readInt(); val px = i.readFloat(); val py = i.readFloat(); val pz = i.readFloat(); val yw = i.readFloat(); if (a) { Cosmos.system(g.homeSeed, gx, sx, sy)?.let { sys = it }; build(); start(); place(px, py, pz); yaw = yw; camYaw = yw; camera() } }
    private val PI_F = Math.PI.toFloat()
}
