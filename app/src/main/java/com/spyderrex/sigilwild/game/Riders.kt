package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.WorldKind
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Somebody on their way home from another world by themselves: they know the way, and somebody's always going. */
class Traveler(val npc: Npc, val world: Long, val town: Long, val day: Int)

/**
 * Whoever's with you goes how you go: behind you on the skimmer, on the deck of a ship, in the other end of the boat, in the
 * next seat of a starship. And wherever that turns out to be, there's always a way home for them.
 */
class Riders(private val g: Game) {
    companion object {
        /** Astride behind you, holding on. On a bench. Standing on a deck. Aboard, and out of sight. On a machine of their own. In the sidecar. Climbing down. */
        const val BEHIND = 10; const val BENCH = 11; const val DECK = 12; const val INSIDE = 13; const val OWN = 14; const val CAR = 15; const val DOWN = 16
        /** From the soles of somebody's feet to the seat of their trousers. */
        const val HIP = 0.68f
        private val airship = arrayOf(floatArrayOf(1.1f, -0.55f), floatArrayOf(1.4f, 0.55f), floatArrayOf(0.1f, 0.68f), floatArrayOf(0.1f, -0.68f), floatArrayOf(2.3f, 0f), floatArrayOf(-2.5f, 0.6f), floatArrayOf(-2.5f, -0.6f), floatArrayOf(2.1f, 0.72f), floatArrayOf(2.1f, -0.72f), floatArrayOf(0.7f, 0f))
        private val cutter = arrayOf(floatArrayOf(-0.3f, 0.9f), floatArrayOf(-0.4f, -0.9f), floatArrayOf(1.7f, 0.7f), floatArrayOf(1.9f, -0.7f), floatArrayOf(2.6f, 0.55f), floatArrayOf(2.7f, -0.55f), floatArrayOf(0.4f, 1.0f), floatArrayOf(0.4f, -1.0f), floatArrayOf(1.4f, 0f), floatArrayOf(-1.1f, 1.05f))
        private val steamer = arrayOf(floatArrayOf(2.1f, 1.1f), floatArrayOf(2.2f, -1.1f), floatArrayOf(3.3f, 1.5f), floatArrayOf(3.4f, -1.5f), floatArrayOf(4.6f, 0.9f), floatArrayOf(4.7f, -0.9f), floatArrayOf(-4.8f, 1.0f), floatArrayOf(-4.9f, -1.0f), floatArrayOf(4.4f, 0f), floatArrayOf(-4.6f, 0f))
        private val liner = arrayOf(floatArrayOf(2.5f, 0.9f), floatArrayOf(2.5f, -0.9f), floatArrayOf(1.1f, 0.95f), floatArrayOf(1.1f, -0.95f), floatArrayOf(0.3f, 0.5f), floatArrayOf(0.3f, -0.5f), floatArrayOf(-0.2f, 1.0f), floatArrayOf(-0.2f, -1.0f), floatArrayOf(3.4f, 0.5f), floatArrayOf(3.4f, -0.5f))
        private val deckY = floatArrayOf(0f, 0.71f, 1.05f, 5.52f)
        /** Where the others fly, beside you and behind. */
        private val slots = arrayOf(floatArrayOf(-2.6f, 3.0f), floatArrayOf(-2.6f, -3.0f), floatArrayOf(-5.8f, 0.6f), floatArrayOf(-5.6f, 5.2f), floatArrayOf(-5.6f, -5.2f))
        private const val TAU = 6.2831855f
    }
    enum class Way { FOOT, MOUNT, SKIM, BOAT, AIRSHIP, SHIP, SUB, WHALE, TRAIN, STAR }
    /** How you're getting about just now. */
    val way: Way get() = when {
        g.dead -> Way.FOOT
        g.space.active || g.voyage.lifting || g.voyage.landing -> Way.STAR
        g.rail.riding -> Way.TRAIN
        g.sea.diving -> if (g.sea.sub.skin == 1) Way.WHALE else Way.SUB
        g.sea.sailing -> Way.SHIP
        g.sky.flying -> Way.AIRSHIP
        g.skim.flying -> Way.SKIM
        g.riding != null -> Way.BOAT
        g.mount != null -> Way.MOUNT
        else -> Way.FOOT
    }

    /** Somebody else's skimmer, keeping up with yours. */
    class Wing(@Volatile var x: Float, @Volatile var y: Float, @Volatile var z: Float, @Volatile var yaw: Float, val paint: Int) { var vx = 0f; var vz = 0f; @Volatile var bank = 0f; @Volatile var speed = 0f; var bob = 0f; var top = 0f; var topT = 0f; var going = -1f }
    /** A second rowboat, on a line behind the first. */
    class Tow(@Volatile var x: Float, @Volatile var y: Float, @Volatile var z: Float, @Volatile var yaw: Float) { @Volatile var bob = 0f }
    val wings = CopyOnWriteArrayList<Wing>(); val tows = CopyOnWriteArrayList<Tow>()
    /** Is there a hound beside you that wants somewhere to sit? */
    @Volatile var sidecar = false; private set

    private val aboard = ArrayList<Mob>(); private val downTo = java.util.IdentityHashMap<Mob, FloatArray>()
    private var was = Way.FOOT; private var petN = 0; private var clock = 0f; private var whoT = 0f; private var carN = 0
    /** Is there somebody holding on behind you? */
    val pillion get() = aboard.isNotEmpty() && (was == Way.SKIM || was == Way.MOUNT)

    /** Who sits nearest: the one you love, then whoever you're getting to know, then friends, then soldiers. */
    private fun rank(n: Npc): Float { if (g.love.isDear(n) || g.love.date === n) return 0f; val h = g.love.bond(n)?.hearts ?: 0; return if (h > 0) 1f - h / 200f else if (g.army.of(n) == null) 2f else 3f }
    /** The one who walks at your side. */
    @Volatile var closest: Npc? = null; private set

    // ------------------------------------------------------------------ every moment
    fun step(dt: Float) {
        clock += dt; whoT -= dt; if (whoT <= 0f) { whoT = 0.5f; closest = g.npcs.filter { it.following && !it.wait }.minByOrNull { rank(it) }?.takeIf { rank(it) < 2f } }
        val w = way; petN = 0; sidecar = carN > 0 && w == Way.SKIM; carN = 0
        if (w != was) { change(w); was = w }
        if (w == Way.FOOT) aboard.clear()
        else {
            aboard.removeAll { it.dead || it.npc?.following != true || it.npc?.wait == true }
            for (m in g.mobs) if (!m.dead && m.npc?.following == true && m.npc?.wait != true && m !in aboard) aboard += m
        }
        when (w) {
            Way.SKIM -> fleet(dt); Way.BOAT -> tow()
            else -> { if (tows.isNotEmpty()) tows.clear(); trail.clear() }
        }
        if (wings.isNotEmpty()) for ((i, q) in wings.withIndex()) wing(q, i, dt)
        for ((i, m) in aboard.withIndex()) seat(m, i, w, dt)
        for (m in g.mobs) if (m.npc != null && m.perch >= BEHIND && (w == Way.FOOT || m !in aboard)) down(m, dt)
        orders(); talk(dt)
    }
    private fun change(w: Way) {
        for (m in g.mobs) if (!m.dead && m.npc?.following == true && m.npc?.wait != true && m !in aboard) aboard += m
        aboard.sortBy { m -> m.npc?.let { rank(it) } ?: 9f }
        if (w != Way.SKIM) for (q in wings) if (q.going < 0f) q.going = 0f
        if (w == Way.SKIM || w == Way.AIRSHIP || w == Way.SHIP) said(w)
        if (w == Way.STAR && !g.space.active) for (n in g.npcs) if (n.wait) { n.wait = false; if (!g.voyage.landing) g.say("${n.first} sees the lamps come on, and runs for the ship.") }
    }

    /** Where this one goes, and how they hold themselves. */
    private fun seat(m: Mob, i: Int, w: Way, dt: Float) {
        val p = g.player; val legs = m.npc?.race == null
        when (w) {
            Way.SKIM -> { val k = g.skim
                if (i == 0) at(m, BEHIND, k.x, k.y + sin(k.bob * 2.2f) * 0.05f, k.z, k.yaw, k.bank, -0.66f, 0.64f - hip(m), 0f, dt)
                else { val q = wings.getOrNull((i - 1) / 2) ?: return hide(m, dt); val back = (i - 1) % 2 == 1; at(m, if (back) BEHIND else OWN, q.x, q.y + sin(q.bob * 2.2f) * 0.05f, q.z, q.yaw, q.bank, if (back) -0.66f else -0.05f, 0.64f - hip(m), 0f, dt) } }
            Way.MOUNT -> { val b = g.mount; if (i == 0 && b != null) at(m, BEHIND, p.x, p.y, p.z, p.yaw, 0f, -0.44f, 1.36f - hip(m), 0f, dt) else down(m, dt) }
            Way.BOAT -> { val b = g.riding ?: return
                if (i < 2) { val up = if (legs) 0.18f - HIP else -0.06f; at(m, BENCH, b.x, b.y + sin(b.bob * 2f) * 0.03f, b.z, b.yaw, 0f, if (i == 0) -0.7f else 0.78f, up, 0f, dt, if (i == 0 || !legs) 0f else PI.toFloat()) }
                else { val q = tows.getOrNull((i - 2) / 3) ?: return down(m, dt); val s = (i - 2) % 3; at(m, BENCH, q.x, q.y + sin(q.bob * 2f) * 0.03f, q.z, q.yaw, 0f, floatArrayOf(-0.6f, 0.15f, 0.82f)[s], if (legs) 0.18f - HIP else -0.06f, 0f, dt, if (s == 2 && legs) PI.toFloat() else 0f) } }
            Way.AIRSHIP -> deck(m, i, dt); Way.SHIP -> deck(m, i, dt)
            Way.WHALE -> if (i < 4) { val s = g.sea.sub; at(m, BEHIND, s.x, s.y + Craft3.seat[s.k] + sin(s.bob * 1.3f) * 0.05f, s.z, s.yaw, 0f, -1.15f * (i + 1), 0.14f - hip(m) - i * 0.05f, 0f, dt) } else hide(m, dt)
            Way.SUB, Way.TRAIN, Way.STAR -> hide(m, dt)
            Way.FOOT -> down(m, dt)
        }
    }
    /** Hounds, otters and cats, when there's room for them. True while they're aboard. */
    fun pet(m: Mob, dt: Float): Boolean {
        val w = was; val cat = m.type == MobType.CAT; val small = cat || m.type == MobType.DOG || m.type == MobType.OTTER
        if (m.sitting && m.perch < BEHIND || !small && w != Way.STAR) { if (m.perch >= BEHIND) down(m, dt); return m.perch >= BEHIND }
        val j = petN
        when (w) {
            Way.FOOT, Way.MOUNT -> { if (m.perch >= BEHIND) down(m, dt); return m.perch >= BEHIND }
            Way.SKIM -> { if (cat) return false; if (carN >= 2) { if (m.perch >= BEHIND) down(m, dt); return m.perch >= BEHIND }; val k = g.skim; at(m, CAR, k.x, k.y + sin(k.bob * 2.2f) * 0.05f, k.z, k.yaw, k.bank, if (carN == 0) 0.02f else -0.42f, 0.17f, 0.98f, dt); carN++; sidecar = true; return true }
            Way.BOAT -> { if (cat) return false; val b = g.riding ?: return false; val f = aboard.size + j; if (f > 1) { if (m.perch >= BEHIND) down(m, dt); return m.perch >= BEHIND }; at(m, CAR, b.x, b.y, b.z, b.yaw, 0f, if (f == 0) -0.72f else 0.8f, -0.1f, 0f, dt) }
            Way.AIRSHIP, Way.SHIP -> deck(m, aboard.size + j, dt)
            Way.WHALE, Way.SUB, Way.TRAIN, Way.STAR -> hide(m, dt)
        }
        petN++; return true
    }
    /** How far it is from their feet to where they sit. */
    private fun hip(m: Mob) = when (m.npc?.race) { null -> HIP; Race.MYCELLE -> 0.24f; Race.GRUMM -> 0.42f; Race.LUMEN -> 0.24f; Race.KESH -> 0.4f; else -> 0.62f }

    private fun deck(m: Mob, i: Int, dt: Float) {
        val sky = g.sky.flying; val v = g.sea.port.ship; val l = if (sky) airship else when (v.mark) { 1 -> cutter; 2 -> steamer; else -> liner }
        val s = l.getOrNull(i) ?: return hide(m, dt)
        // now and then they look round: ahead, over the side, at you
        val p = g.player; val yaw = if (sky) g.sky.yaw else v.yaw; val t = ((clock + (m.id % 97) * 1.7f) / 6.5f).toInt() + m.id; val look = if (m.npc == null) 0f else when (Math.floorMod(t, 5)) { 0, 3 -> 0f; 1 -> if (s[1] >= 0f) 1.35f else -1.35f; 2 -> if (s[1] >= 0f) 0.8f else -0.8f; else -> atan2(p.z - m.z, p.x - m.x) - yaw }
        if (sky) at(m, DECK, g.sky.x, g.sky.y + sin(g.sky.bob * 0.9f) * 0.12f, g.sky.z, yaw, g.sky.bank, s[0], 0.46f, s[1], dt, look)
        else at(m, DECK, v.x, v.y + sin(v.bob * 0.9f) * 0.12f, v.z, yaw, v.lean, s[0], deckY[v.mark], s[1], dt, look)
    }
    private fun hide(m: Mob, dt: Float) {
        val p = g.player; val v = g.voyage; val s = g.sea.sub
        when (was) { Way.STAR -> if (g.space.active) at(m, INSIDE, p.x, p.y, p.z, 0f, 0f, 0f, 0f, 0f, dt) else at(m, INSIDE, v.x, p.y + 0.8f, v.z, v.yaw, 0f, 0f, 0f, 0f, dt); Way.SUB, Way.WHALE -> at(m, INSIDE, s.x, s.y + 0.3f, s.z, s.yaw, 0f, 0f, 0f, 0f, dt); else -> at(m, INSIDE, p.x, p.y + 0.3f, p.z, p.yaw, 0f, 0f, 0f, 0f, dt) }
    }
    /** Fixed to something that moves: (lx, ly, lz) is where they are on it, `look` which way they're facing. The first moment is a leap. */
    private fun at(m: Mob, how: Int, ox: Float, oy: Float, oz: Float, yaw: Float, bank: Float, lx: Float, ly: Float, lz: Float, dt: Float, look: Float = 0f) {
        val cr = cos(bank); val sr = sin(bank); val yy = ly * cr - lz * sr; val zz = ly * sr + lz * cr; val c = cos(yaw); val s = sin(yaw)
        go(m, how, ox + lx * c - zz * s, oy + yy, oz + lx * s + zz * c, dt)
        if (m.hop <= 0f) m.yaw = if (look == 0f && how != DECK) yaw else turn(m.yaw, yaw + look, dt * 2.6f)
        m.bank = if (how == DECK || how == BENCH || how == INSIDE) 0f else bank
    }
    private fun go(m: Mob, how: Int, x: Float, y: Float, z: Float, dt: Float) {
        if (m.perch != how) { val far = g.dist2(m.x, m.z, x, z) > 80f || abs(m.y - y) > 9f; if (m.perch < BEHIND || how == DOWN || how == INSIDE) { m.hop = if (far) 0f else 1f; m.hopX = m.x; m.hopY = m.y; m.hopZ = m.z }; m.perch = how }
        if (m.hop > 0f) {
            m.hop -= dt / 0.42f; val t = 1f - m.hop.coerceAtLeast(0f)
            m.x = m.hopX + (x - m.hopX) * t; m.z = m.hopZ + (z - m.hopZ) * t; m.y = m.hopY + (y - m.hopY) * t + sin(t * PI.toFloat()) * 0.7f
            if (g.dist2(x, z, m.hopX, m.hopZ) > 0.2f) m.yaw = atan2(z - m.hopZ, x - m.hopX)
        } else { m.x = x; m.y = y; m.z = z }
        m.vx = 0f; m.vy = 0f; m.vz = 0f; m.dip = 0f; m.inWater = false; m.noWay = 0f; m.hasGoal = false; m.fallSpeed = 0f
    }
    /** Off again, on to dry ground beside you. */
    private fun down(m: Mob, dt: Float) {
        if (m.perch < BEHIND) return
        if (m.perch != DOWN) {
            val p = g.player; val i = max(0, g.mobs.count { it.perch == DOWN }); val a = p.yaw + 1.9f + i * 1.13f; val r = 1.5f + (i % 3) * 0.35f
            downTo[m] = Sense.dry(g.world, m, p.x + cos(a) * r, p.y, p.z + sin(a) * r)
        }
        val s = downTo[m] ?: floatArrayOf(m.x, m.y, m.z)
        go(m, DOWN, s[0], s[1], s[2], dt); m.bank = 0f
        if (m.hop <= 0f) { m.perch = 0; downTo.remove(m); m.settle() }
    }
    private fun turn(a: Float, b: Float, k: Float): Float { var d = (b - a) % TAU; if (d > PI) d -= TAU; if (d < -PI) d += TAU; return a + d.coerceIn(-k, k) }

    // ------------------------------------------------------------------ the others, on machines of their own
    private fun fleet(dt: Float) {
        val need = min(slots.size, aboard.size / 2); val k = g.skim
        while (wings.count { it.going < 0f } < need) { val c = cos(k.yaw); val s = sin(k.yaw); val n = wings.size; val side = if (n % 2 == 0) 5f else -5f; wings.add(Wing(k.x - c * 15f - s * side, k.y + 6f, k.z - s * 15f + c * side, k.yaw, (Math.floorMod(g.homeSeed, 5) + n * 2 + 1) % 6)) }
        for (q in wings.filter { it.going < 0f }.drop(need)) q.going = 0f
    }
    private fun wing(q: Wing, i: Int, dt: Float) {
        q.bob += dt; val k = g.skim; val p = g.player; val was = q.yaw
        if (q.going >= 0f) { q.going += dt; q.vx += cos(q.yaw) * 14f * dt; q.vz += sin(q.yaw) * 14f * dt; q.y += (3f + q.going * 6f) * dt; q.x += q.vx * dt; q.z += q.vz * dt; q.speed = sqrt(q.vx * q.vx + q.vz * q.vz); if (q.going > 4f) wings.remove(q); return }
        val s0 = slots[i % slots.size]; val c = cos(k.yaw); val s = sin(k.yaw); val tx = k.x + c * s0[0] - s * s0[1]; val tz = k.z + s * s0[0] + c * s0[1]
        val ex = tx - q.x; val ez = tz - q.z; var wx = p.vx + ex * 2.1f; var wz = p.vz + ez * 2.1f; val l = sqrt(wx * wx + wz * wz); if (l > 46f) { wx *= 46f / l; wz *= 46f / l }
        q.vx += (wx - q.vx) * min(1f, dt * 5f); q.vz += (wz - q.vz) * min(1f, dt * 5f); q.x += q.vx * dt; q.z += q.vz * dt; q.speed = sqrt(q.vx * q.vx + q.vz * q.vz)
        if (ex * ex + ez * ez > 3600f) { q.x = tx; q.z = tz; q.y = k.y + 3f }
        q.yaw = turn(q.yaw, if (q.speed > 2f) atan2(q.vz, q.vx) else k.yaw, dt * 4f); var da = q.yaw - was; if (da > PI) da -= TAU; if (da < -PI) da += TAU
        q.bank += ((da / max(dt, 0.001f) * 0.24f).coerceIn(-0.45f, 0.45f) - q.bank) * min(1f, dt * 3f)
        q.topT -= dt; if (q.topT <= 0f) { q.topT = 0.13f; q.top = max(k.top(q.x, q.z), k.top(q.x + q.vx * 0.4f, q.z + q.vz * 0.4f)) }
        val ty = max(q.top + (if (k.landing) 0.55f else 1.7f), if (k.landing) min(k.y, q.top + 2f) else k.y + sin(clock * 0.8f + i * 2f) * 0.35f)
        q.y += ((ty - q.y) * min(1f, dt * 4f)).coerceIn(-13f * dt, 30f * dt)
    }

    // ------------------------------------------------------------------ and the others in boats
    private val trail = java.util.ArrayDeque<FloatArray>()
    private fun tow() {
        val b = g.riding ?: return; val last = trail.peekFirst()
        if (last == null || g.dist2(b.x, b.z, last[0], last[1]) > 0.09f) { if (last != null && g.dist2(b.x, b.z, last[0], last[1]) > 25f) trail.clear(); trail.addFirst(floatArrayOf(b.x, b.z, b.y, b.yaw)); while (trail.size > 40) trail.removeLast() }
        val need = (max(0, aboard.size - 2) + 2) / 3
        for (j in 0 until need) {
            var left = 2.7f * (j + 1); var px = b.x; var pz = b.z; var hit: FloatArray? = null
            for (q in trail) { val d = sqrt(g.dist2(q[0], q[1], px, pz)); left -= d; px = q[0]; pz = q[1]; if (left <= 0f) { hit = q; break } }
            val h = hit ?: break; val t = tows.getOrNull(j) ?: Tow(h[0], h[2], h[1], h[3]).also { tows.add(it) }
            t.x += (h[0] - t.x) * 0.3f; t.z += (h[1] - t.z) * 0.3f; t.y = b.y; t.yaw = turn(t.yaw, h[3], 0.08f); t.bob += 0.016f
        }
        while (tows.size > need) tows.removeAt(tows.size - 1)
    }
    /** How much lower than standing you are, for whoever's drawing you. */
    val low: Float get() = when (was) { Way.SKIM -> -0.24f; Way.MOUNT -> -0.2f; Way.BOAT -> 0.33f - HIP; Way.WHALE -> -0.52f; else -> 0f }

    // ------------------------------------------------------------------ stay here; come along; go home
    fun party(): List<Npc> = g.npcs.filter { it.following }.sortedBy { rank(it) }
    fun body(n: Npc): Mob = g.mobs.firstOrNull { it.npc === n && !it.dead } ?: Mob(MobType.SURVIVOR, g.player.x, g.player.y, g.player.z).also { it.npc = n }
    /** Everyone who's with you, and what you'd like them to do. */
    fun dialog() {
        val l = party(); if (l.isEmpty()) return; if (l.size == 1 && !l[0].wait) { g.talkTo(body(l[0])); return }
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val up = g.space.active || way != Way.FOOT
        for (n in l.take(9)) o += (if (g.love.isDear(n)) "♥ " else "") + "${n.first}, ${(g.love.bond(n)?.takeIf { g.love.isDear(n) }?.let { g.love.word(it) }) ?: n.trade.title.lowercase()}" + (if (n.wait) " (waiting)" else "") to { q: Game -> q.talkTo(q.riders.body(n)) }
        if (!up && !g.townlife.sitting) o += "Sit down here for a while" to { q: Game -> q.townlife.sit() }
        if (!up) { if (l.any { !it.wait }) o += "Wait here, all of you" to { q: Game -> q.dialog = null; for (n in l) if (!n.wait) q.riders.stay(n, false); q.say("They find somewhere to sit.") } }
        if (l.any { it.wait }) o += "Come along, all of you" to { q: Game -> q.dialog = null; for (n in l) n.wait = false; q.say("They get up, and come after you.") }
        o += "Never mind" to { q: Game -> q.dialog = null }
        g.dialog = Dialog("With you", l.joinToString("\n") { n -> "${n.name}: " + (if (n.wait) "waiting for you" else if (g.space.active) "aboard" else if (up) "riding along" else "right behind you") + (from(n)?.let { ", from $it" } ?: "") + "." }, o, 0xFF7AD86A)
    }
    fun stay(n: Npc, tell: Boolean = true) { val m = body(n); n.wait = true; n.wx = m.x; n.wy = m.y; n.wz = m.z; if (tell) g.say("${n.first} will wait here for you.") }
    /** What can be said to somebody who's with you about where they should be. */
    fun orders(n: Npc): List<Pair<String, (Game) -> Unit>> {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); if (g.space.active || g.voyage.lifting || g.voyage.landing) return o
        val foot = way == Way.FOOT
        if (foot && !n.wait && !g.townlife.sitting) o += "Let's sit down for a bit" to { q: Game -> q.townlife.sit() }
        if (n.wait) o += "Come along" to { q: Game -> n.wait = false; q.dialog = null; q.say("${n.first} gets up, and falls in beside you.") } else if (foot) o += "Wait here for me" to { q: Game -> q.riders.stay(n); q.dialog = null }
        if (!foot) return o
        if (g.hasHome && (n.abroad || n.home != 0L)) o += "Settle here, in ${g.townName()}" to { q: Game -> n.home = 0L; n.abroad = false; n.wait = false; n.following = false; n.hutBuilt = true; q.say("${n.name} looks around ${q.townName()}, and puts down their pack."); q.dialog = null }
        val away = abroad(n)
        if (away) o += "Go home to ${home(n)}" to { q: Game -> q.dialog = Dialog(n.name, "\"Back to ${home(n)}? All right.\" ${n.first} looks up, to see whether it can be seen from here. It can't.\n\n\"There's always somebody going that way. I'll be home the day after tomorrow, if I don't talk to anybody.\"", listOf("Safe journey" to { z: Game -> z.dialog = null; z.riders.goHome(n) }, "No, stay with me" to { z: Game -> z.dialog = null }), 0xFF7AD86A) }
        else if (n.home != 0L) o += "Go home to ${g.towns.homeOf(n) ?: "your people"}" to { q: Game -> q.towns.sendBack(n); q.dialog = null }
        else o += "Go home and rest" to { q: Game -> n.following = false; n.wait = false; q.say("${n.name} heads back to the Hearth."); q.dialog = null }
        return o
    }
    /** Do they belong on some other world than this one? */
    fun abroad(n: Npc) = n.abroad || g.worlds.away && !g.hasHome && g.towns.others.isEmpty()
    private fun home(n: Npc): String { val w = if (n.abroad) n.world else 0L; val t = g.worlds.notes[w]; val c = t?.colony?.takeIf { it.isNotEmpty() }; return if (c == null) (if (w == 0L) "your own world" else t?.name ?: "their own world") else if (w == 0L) c else "$c, on ${t.name}" }
    private fun from(n: Npc): String? = if (n.abroad) home(n) else null

    // ------------------------------------------------------------------ going home by themselves
    val travelers = CopyOnWriteArrayList<Traveler>()
    fun goHome(n: Npc) {
        val w = if (n.abroad) n.world else 0L; val t = if (n.abroad) n.seat else 0L; val where = home(n)
        n.following = false; n.wait = false; n.home = 0L; g.npcs.remove(n); g.mobs.removeAll { it.npc === n }
        travelers.add(Traveler(n, w, t, g.day + 1)); g.say("${n.first} sets off for $where."); g.saveRequested = true
    }
    fun traveling(name: String, look: Int): Traveler? = travelers.firstOrNull { it.npc.name == name && it.npc.look == look }
    fun wayOf(t: Traveler): String { val nm = g.worlds.notes[t.world]; val c = nm?.colony?.ifEmpty { null } ?: nm?.name ?: "your own world"; return if (g.day >= t.day) "is at home in $c" + (if (t.world == 0L) ", on your own world" else ", on ${nm?.name}") else "is on the way home to $c" }
    /** Leaving a world: remember where everybody with you is from. */
    fun leaving(crew: List<Npc>) { for (n in crew) { n.wait = false; if (!n.abroad) { n.abroad = true; n.world = g.worlds.id; n.seat = if (n.home != 0L) n.home else if (g.hasHome) Game.pack(g.homeX, g.homeY, g.homeZ) else 0L }; n.home = 0L } }
    /** Come to a world: anybody from here is back where they belong, and anybody who came home by themselves is waiting. */
    fun landed(crew: List<Npc>) {
        for (n in crew) if (n.abroad && n.world == g.worlds.id) { n.abroad = false; n.home = if (g.hasHome && n.seat == Game.pack(g.homeX, g.homeY, g.homeZ)) 0L else if (g.towns.others.any { it.key == n.seat }) n.seat else 0L }
        if (g.worlds.away && crew.isNotEmpty() && !Cosmos.isDeck(g.worlds.id)) g.bump("crew_world")
        arrivals(true)
        // left behind, once, on a world with nowhere to live
        if (g.worlds.away && !g.hasHome && !Cosmos.isDeck(g.worlds.id)) { val l = g.npcs.filter { !it.following && it.recruited && it !in crew }; for (n in l) { n.following = true; n.wait = false }; if (l.isNotEmpty()) found = l.joinToString(" and ") { it.first } }
    }
    private var found: String? = null
    private fun arrivals(quiet: Boolean) {
        for (t in travelers) { if (t.world != g.worlds.id || g.day < t.day) continue; travelers.remove(t); val n = t.npc; n.abroad = false; n.home = 0L; n.following = false; n.hutBuilt = true
            val o = g.towns.others.firstOrNull { it.key == t.town && !(g.hasHome && t.town == Game.pack(g.homeX, g.homeY, g.homeZ)) }
            if (o != null) { o.npcs.add(n); o.pop++ } else { g.npcs.add(n); if (!g.hasHome && g.worlds.away) n.following = true }
            if (!quiet) g.say("${n.first} is home.") }
    }
    private fun orders() {
        // from before anybody was asked where they were from: whoever's out here with you came from home
        if (g.stat("riders_v") == 0) { g.stats["riders_v"] = 1; if (g.worlds.away) for (n in g.npcs) if (n.following && !n.abroad) { n.abroad = true; n.world = 0L; n.seat = 0L } }
        if (travelers.isNotEmpty() && g.started && !g.space.active) arrivals(false)
        val f = found; if (f != null && g.started && !g.voyage.landing && g.dialog == null && g.reading == null && g.player.onGround) { found = null; g.dialog = Dialog("You came back", "Somebody's running. You know that run.\n\n$f ${if (" and " in f) "have" else "has"} been here since you left: there wasn't anywhere to go home to. There's a neat little camp, and a very long tally of days on a very flat stone.\n\n\"We weren't worried,\" says somebody. \"We were a bit worried.\"", listOf("Come on. Let's go" to { q: Game -> q.dialog = null }), 0xFF7AD86A) }
    }

    // ------------------------------------------------------------------ what they say about it
    private var quiet = 14f; private var lastKind = -1
    private fun someone(): Npc? = aboard.filter { it.npc != null && !it.npc!!.small }.randomOrNull(g.rnd)?.npc
    private fun said(w: Way) {
        val m = aboard.firstOrNull() ?: return; val n = m.npc ?: return; val dear = rank(n) < 0.97f; val she = g.love.she(n)
        if (g.stat("ride_${w.name}") == 0 || dear && g.stat("ride2_${w.name}") != n.look) { g.stats["ride_${w.name}"] = 1; if (dear) g.stats["ride2_${w.name}"] = n.look
            g.say(when (w) { Way.SKIM -> if (dear) "${n.first} climbs on behind you, takes hold of your coat, and then thinks better of it and takes hold of you." else "${n.first} climbs on behind you, and finds something to hold on to."; Way.AIRSHIP -> "${n.first} goes straight to the rail, and leans out much too far."; else -> "${n.first} finds the best place on the deck, and stands there as if ${if (she) "she" else "he"} built it." }) }
        else if (g.rnd.nextFloat() < 0.5f) { val t = if (w == Way.SKIM) (if (dear) listOf("Holding on!", "Go on, then!", "Faster!", "Don't you dare. Do.") else listOf("Ready!", "Not too fast.", "Mind the trees!", "Go!")) else listOf("Lovely day for it.", "Where to?", "I'll keep a lookout.", "Mind the birds."); line = t.random(g.rnd); lineOf = m; lineT = 0.8f }
    }
    private var line: String? = null; private var lineOf: Mob? = null; private var lineT = 0f
    private fun talk(dt: Float) {
        val s = line; if (s != null) { lineT -= dt; if (lineT <= 0f) { line = null; lineOf?.takeIf { !it.dead }?.let { g.townlife.say(it, s) } } }
        if (was == Way.FOOT || was == Way.STAR || aboard.isEmpty() || g.dialog != null || g.raiding) return
        quiet -= dt; if (quiet > 0f) return; quiet = 45f + g.rnd.nextFloat() * 50f; val m = aboard.filter { it.npc != null && it.perch != INSIDE }.randomOrNull(g.rnd) ?: return
        val t = when (was) {
            Way.SKIM -> listOf("I can see our roof!", "Left! No, other left!", "My hat!", "Is it meant to hum?", "Look at the river!", "Again! Do that again!")
            Way.AIRSHIP -> listOf("It's all so small.", "You could just keep going.", "Somebody's waving. Wave!", "I don't look straight down.", "Is that a cloud? We're in a cloud.", "Mind the birds.")
            Way.SHIP -> listOf("Something just went under us.", "Smell that. That's salt.", "I had a boat, once. Smaller.", "Land! No. Cloud.", "How deep is it here?", "I'm not seasick. I'm resting.")
            Way.BOAT -> listOf("Shall I row a bit?", "Fish! There, look!", "My feet are wet.", "It's quiet out here.", "Don't rock it.")
            Way.WHALE -> listOf("It's warm!", "It's looking at me.", "Do we steer it, or does it steer us?", "It's singing. Feel that?")
            Way.MOUNT -> listOf("It's a tall one, this.", "Does it bite?", "Easy, easy.")
            else -> return }
        g.townlife.say(m, t.random(g.rnd))
    }

    /** Out between the worlds, with company. */
    private var aloneT = 22f; private var seen = 0f
    fun adrift(dt: Float) {
        was = Way.STAR; val l = g.npcs.filter { it.following && !it.small }; if (l.isEmpty()) return
        val s = g.space; if (s.foes.isNotEmpty() || s.warpT > 0f || g.dialog != null || g.reading != null) { seen = 0f; return }
        seen += dt; if (seen > 5f) g.together.who()?.let { if (g.together.space(it)) return }
        g.love.adrift(dt)
        aloneT -= dt; if (aloneT > 0f) return; aloneT = 70f + g.rnd.nextFloat() * 80f; val n = l.random(g.rnd); val b = s.near ?: s.target; val p = b?.planet
        val t = if (p != null && g.rnd.nextFloat() < 0.6f) when (p.kind) {
            WorldKind.HOME -> listOf("That's us. All of us. I could cover it with my thumb.", "Somebody down there's hanging out washing.", "I left a pot on. I'm nearly sure I didn't leave a pot on.")
            WorldKind.DUST -> listOf("It looks like something somebody forgot to finish.", "One footprint would last forever, down there. I'd want it to be a good one.")
            WorldKind.EMBER -> listOf("It's on fire. Is it supposed to be on fire?", "I can feel that on my face. Through the window.")
            WorldKind.CRYSTAL -> listOf("It's ringing. Listen. No, with your teeth.", "Somebody's dropped a chandelier the size of a world.")
            WorldKind.FUNGAL -> listOf("Don't let me eat anything down there. I'll want to.", "I'd like it noted that I was the one who said mushrooms.")
            WorldKind.ICE -> listOf("I'm putting my other coat on over this coat.", "It's very quiet, isn't it? Even from here.")
            WorldKind.OCEAN -> listOf("All that water, and nobody's skipped a stone on it.", "Where do they keep the ground?")
            WorldKind.ISLES -> listOf("If you drop something there, does it just keep going?", "The islands have shadows. On the clouds. Look.")
            WorldKind.CLOCKWORK -> listOf("It ticks. The whole thing ticks.", "Whoever wound that up had a very strong wrist.")
            WorldKind.AXIOM -> listOf("I had a teacher who'd have cried.", "It's so tidy. I don't trust it.")
            WorldKind.WATCHER -> listOf("It blinked. I'm telling you. It blinked.", "Don't wave. All right. A small wave.")
            else -> listOf("Is that ours? That's ours.") }
        else when (n.trade) {
            Trade.COOK -> listOf("Soup's on. It keeps trying to leave the bowl.", "I've worked out how to bake up here. The secret is to catch it.")
            Trade.SMITH -> listOf("There's a rattle in the port side. I've named it.", "She pulls a hair to the left. I like that in a ship.")
            Trade.HUNTER -> listOf("Nothing to track up here. I keep looking for prints anyway.", "I counted four things that weren't stars.")
            Trade.GUARD -> listOf("All quiet. I don't mean that in the bad way.", "I walked the length of her twice. We're all right.")
            Trade.MYSTIC -> listOf("The thread goes all the way out here. I wasn't sure it would.", "It's humming the same note as the Hearth. Did you notice?")
            Trade.MASON -> listOf("No ground. No ground anywhere. I'm fine.", "You couldn't build a wall out here. I've been thinking about it for an hour.")
            Trade.FORAGER -> listOf("I brought seeds. I don't know why. I'd just feel silly if we needed some.", "It smells of tin, space. And a bit of us.") }
        g.say("${n.first}: \"${t.random(g.rnd)}\"")
    }

    // ------------------------------------------------------------------ kept
    private var told: List<Array<Any>>? = null
    fun write(o: DataOutputStream) {
        o.writeInt(1); val l = g.npcs.filter { it.following }; o.writeInt(l.size)
        for (n in l) { o.writeUTF(n.name); o.writeInt(n.look); o.writeLong(n.home); o.writeBoolean(n.abroad); o.writeLong(n.world); o.writeLong(n.seat); o.writeBoolean(n.wait); o.writeFloat(n.wx); o.writeFloat(n.wy); o.writeFloat(n.wz) }
        val t = travelers.toList(); o.writeInt(t.size); for (q in t) { person(o, q.npc); o.writeLong(q.world); o.writeLong(q.town); o.writeInt(q.day) }
    }
    fun read(i: DataInputStream) {
        i.readInt()
        repeat(i.readInt()) { val nm = i.readUTF(); val lk = i.readInt(); val n = g.npcs.firstOrNull { it.name == nm && it.look == lk } ?: Npc(nm, Trade.GUARD, lk, 0, 0); n.home = i.readLong(); n.abroad = i.readBoolean(); n.world = i.readLong(); n.seat = i.readLong(); n.wait = i.readBoolean(); n.wx = i.readFloat(); n.wy = i.readFloat(); n.wz = i.readFloat() }
        travelers.clear(); repeat(i.readInt()) { val n = person(i); travelers.add(Traveler(n, i.readLong(), i.readLong(), i.readInt())) }
    }
    fun person(o: DataOutputStream, n: Npc) { o.writeUTF(n.name); o.writeInt(n.trade.ordinal); o.writeInt(n.look); o.writeInt(n.lastWorkDay); o.writeInt(n.lastServiceDay); o.writeInt(n.talks); o.writeBoolean(n.homegrown) }
    fun person(i: DataInputStream): Npc { val n = Npc(i.readUTF(), Trade.entries[i.readInt().coerceIn(0, Trade.entries.size - 1)], i.readInt(), 0, 0, true); n.hutBuilt = true; n.lastWorkDay = i.readInt(); n.lastServiceDay = i.readInt(); n.talks = i.readInt(); n.homegrown = i.readBoolean(); return n }
}
