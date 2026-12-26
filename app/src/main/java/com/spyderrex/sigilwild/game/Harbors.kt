package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Basin
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.SeaSpot
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.CopyOnWriteArrayList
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

/** Your ship, for the top of the water. */
class Ship3 {
    var mark = 0; var x = 0f; var y = 0f; var z = 0f; var yaw = 0f; var speed = 0f; var spin = 0f; var bob = 0f; var cd = 0f; var at = 0L; var lean = 0f
    @Volatile var hull = 100f; @Volatile var here = false
    val name get() = names[mark]; val len get() = lens[mark]; val hullMax get() = hulls[mark]
    companion object {
        val names = listOf("a ship", "the Gannet", "the Thistledown", "the Evenstar"); val kinds = listOf("", "Cutter", "Paddle steamer", "Aether liner")
        fun beam(k: Int) = floatArrayOf(1f, 1.9f, 2.6f, 3.4f)[k]
        val speeds = floatArrayOf(0f, 11f, 16f, 23f); val lens = floatArrayOf(1f, 5.6f, 8.6f, 12.8f); val needs = intArrayOf(3, 3, 4, 5); val hulls = floatArrayOf(100f, 160f, 320f, 640f); val shot = intArrayOf(0, 26, 55, 110); val turn = floatArrayOf(1f, 1.25f, 0.95f, 0.8f)
        val seatX = floatArrayOf(0f, -1.75f, 2.5f, 2.7f); val seatY = floatArrayOf(0f, 0.73f, 1.0f, 5.52f); val cam = floatArrayOf(0f, 7f, 11f, 17f)
        val costs = listOf(emptyList(), listOf(B.PLANKS to 40, B.LOG to 10, I.CLOTH to 8, I.IRON to 6), listOf(I.STEEL to 20, B.PLANKS to 60, I.BRASS_INGOT to 10, I.COAL to 40), listOf(I.STEEL to 50, I.STAR_METAL to 10, I.CIRCUIT to 5, I.AETHER to 16, I.PGLASS to 16))
        val about = listOf("", "Small, quick to turn, and wet. She carries one brass gun and a very good compass.", "Two great wheels and a tall red funnel. She doesn't care which way the wind is.", "Three decks of lamps, and nothing touching the water that doesn't have to. She'd cross any ocean there is.")
    }
}

/** Somewhere to tie up. (ax, az) points out to sea. stage: 1 a jetty, 2 a harbor with a light, 3 a shipyard, 4 a great harbor. */
class Port(val id: Int, val world: Long, val x: Int, val z: Int, val ax: Int, val az: Int, val level: Int, val name: String) {
    @Volatile var stage = 0; @Volatile var work = 0f; @Volatile var laid = 0
    fun wx(a: Int, b: Int) = x + ax * a - az * b
    fun wz(a: Int, b: Int) = z + az * a + ax * b
    val cx get() = x + 0.5f; val cz get() = z + 0.5f; val title get() = forms[stage.coerceIn(0, 4)]
    companion object { val forms = listOf("Staked out", "Jetty", "Harbor", "Shipyard", "Great harbor"); val need = floatArrayOf(0.35f, 1f, 2f, 3.5f); val lvl = intArrayOf(2, 3, 4, 5); val price = intArrayOf(80, 220, 500, 1100) }
}

/** Somebody else's ship. kind: 0 fishing, 1 trading, 2 a tanker, 3 one that went down years ago, 4 one that means you no good. */
class Sail(val kind: Int, var x: Float, var z: Float, var yaw: Float, val name: String, val seed: Int) { var speed = 0f; var hp = 100; var maxHp = 100; var t = 0f; var cd = 3f; var met = false; var foe = false; var sink = 0f; var hurt = 0f; val len get() = floatArrayOf(3.6f, 8f, 12f, 8f, 6.6f)[kind] }

/** Harbors, what's built in them, what comes and goes from them, and your own ship. */
class Harbors(private val g: Game) {
    val ship = Ship3(); val all = CopyOnWriteArrayList<Port>(); val sails = CopyOnWriteArrayList<Sail>()
    private val r get() = g.rnd; private val gen get() = g.world.gen; private val s get() = g.sea
    val mine get() = all.filter { it.world == g.worlds.id }
    val best get() = mine.maxOfOrNull { it.stage } ?: 0
    /** The best yard you have anywhere: the people who built it will tell the others how. */
    private val yard get() = all.maxOfOrNull { it.stage } ?: 0
    @Volatile var sailing = false; private set
    @Volatile var auto = false; private var to: FloatArray? = null; private var toName = ""; private var slow = 0f

    // ------------------------------------------------------------------ what's to hand
    /** At a harbor, everything in the Yard and in your main town counts: they'll send for it. */
    fun have(id: Int): Int = g.inv.count(id) + (if (!g.worlds.away) g.works.yard.count(id) else 0) + (if (g.hasHome) g.stockpile.count(id) else 0)
    private fun take(id: Int, n0: Int) { var n = n0; for (v in listOfNotNull(g.inv, if (!g.worlds.away) g.works.yard else null, if (g.hasHome) g.stockpile else null)) { val k = min(n, v.count(id)); if (k > 0) { v.remove(id, k); n -= k }; if (n <= 0) return } }
    fun can(c: List<Pair<Int, Int>>) = c.all { have(it.first) >= it.second }
    private fun pay(c: List<Pair<Int, Int>>) { for ((i, n) in c) take(i, n) }
    fun list(c: List<Pair<Int, Int>>) = c.joinToString("\n") { (i, n) -> (if (have(i) >= n) "✓ " else "· ") + I.name(i) + ": ${min(have(i), n)} of $n" }

    // ------------------------------------------------------------------ choosing where
    private val lv get() = max(Settlement.level(g), if (g.worlds.away) 0 else g.stat("town_level"))
    @Volatile private var looking = false; private var tired = -1
    private fun flat(x: Int, z: Int, ax: Int, az: Int, level: Int): Float? {
        fun wl(a: Int, b: Int) = gen.waterLevel(x + ax * a - az * b, z + az * a + ax * b)
        fun h(a: Int, b: Int) = gen.bed(x + ax * a - az * b, z + az * a + ax * b)
        var bad = 0f
        if (wl(3, 0) != level || wl(15, 0) != level || level - h(15, 0) < 3 || wl(26, 0) != level || level - h(26, 0) < 5 || wl(26, -9) != level || wl(26, 9) != level) return null
        for (a in -12..-2 step 2) for (b in -12..12 step 3) { val q = h(a, b); if (wl(a, b) > 0) { bad += 2.5f; continue }; val e = q - level - 1; if (e < -1 || e > 7) return null; if (e > 3) bad += (e - 3) * 1.2f; val wx = x + ax * a - az * b; val wz = z + az * a + ax * b; if (g.roads.on(wx, wz) || g.folk.touched(wx, wz, q + 1)) return null }
        return bad
    }
    /** The best bit of shore within reach of a town: where, facing which way, and whose sea. */
    private fun find(cx: Float, cz: Float, far: Float): Port? {
        var best: Port? = null; var bs = 1e9f; val seas = gen.seas; val id = (all.maxOfOrNull { it.id } ?: 0) + 1
        fun look(x: Int, z: Int, dx: Float, dz: Float, b: Basin) {
            val ax = if (abs(dx) >= abs(dz)) (if (dx > 0) 1 else -1) else 0; val az = if (ax != 0) 0 else if (dz > 0) 1 else -1; val d = sqrt(g.dist2(x.toFloat(), z.toFloat(), cx, cz)); if (d > far || d > bs) return
            if (g.towns.buildings().any { g.dist2(it.cx, it.cz, x.toFloat(), z.toFloat()) < 34f * 34f }) return; val f = flat(x, z, ax, az, b.level) ?: return; val q = d + f * 9f; if (q < bs) { bs = q; best = Port(id, g.worlds.id, x, z, ax, az, b.level, names[Math.floorMod(b.seed + x, names.size)]) } }
        for (b in seas.around(cx, cz, far + 700f)) { if (b.kind == Basin.LAKE) continue
            if (b.kind == Basin.WIDE) { for (k in 0 until 64) { val a = k * 0.0982f; var d = 10f; while (d < min(far, 420f)) { val x = (cx + cos(a) * d).toInt(); val z = (cz + sin(a) * d).toInt(); if (gen.waterLevel(x, z) > 0) { look(x, z, cos(a), sin(a), b); break }; d += 2f } } }
            else for (k in 0 until 120) { val a = k * 0.05236f; var d = b.r * 1.32f; while (d > b.r * 0.6f) { val x = (b.x + cos(a) * d).toInt(); val z = (b.z + sin(a) * d).toInt(); if (b.inside(x, z) > 0f) { look(x, z, -cos(a), -sin(a), b); break }; d -= 2f } } }
        return best
    }
    private val names = listOf("Gannet Steps", "Lantern Quay", "Saltmouth", "Whistle Bay", "Copper Landing", "Merrow's Rest", "Tidesend", "Barnacle Row", "Hopewell Harbor", "Oarlock", "Long Farewell", "Seven Bollards")
    /** Sends somebody down to the water to choose a place. They know what they're looking for. */
    fun begin(ask: Boolean) {
        if (looking) return; if (!g.hasHome && g.towns.others.isEmpty()) { if (ask) g.say("A harbor wants a town behind it. Light a Hearth first."); return }; if (mine.size >= 3) { if (ask) g.say("Three harbors is as many as anyone can keep painted."); return }; if (!ask && tired == g.day) return
        looking = true; tired = g.day; val h = g.towns.main(); val cx = if (ask && g.hasHome) g.homeX.toFloat() else h?.cx ?: g.homeX.toFloat(); val cz = if (ask && g.hasHome) g.homeZ.toFloat() else h?.cz ?: g.homeZ.toFloat(); val w = g.world
        val go = { val f = runCatching { find(cx, cz, 2600f) }.getOrNull(); g.post { looking = false; if (g.world === w) { if (f == null) { if (ask) g.say("They walked until their boots gave out. There's no shore near enough that would hold a harbor.") } else if (mine.none { abs(it.x - f.x) < 60 && abs(it.z - f.z) < 60 }) { all.add(f); g.sound(Sfx.QUEST); val d = sqrt(g.dist2(f.cx, f.cz, cx, cz)).toInt(); g.say("Your people have been down to the sea. They've put four stakes and a hat in the ground at ${f.name}, $d paces ${g.dirName(f.cx - cx, f.cz - cz)} of town: there's to be a harbor."); g.kin.tell("Work begins on a harbor at ${f.name}."); g.saveRequested = true
            g.tip("harbor", "Your people are building a harbor. It starts as a jetty, and grows with your town: a light, a shipyard, a great harbor. It's where your submersible is rebuilt to go deeper, and where ships are made. The Sea page in the Journal shows how it's coming along.") } else if (ask) g.say("There's a harbor on the best of the shore already.") } } }
        if (g.roads.inline) { go(); g.runPosted() } else Thread({ go() }, "shore").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }
    fun top(p: Port): Int { var t = 0; for (k in 0..3) if (lv >= Port.lvl[k]) t = k + 1; return t }
    fun waits(p: Port): String? = if (p.stage >= 4 || p.stage < top(p)) null else "The next step comes when your town is a ${Settlement.levels[Port.lvl[p.stage]].lowercase()}."
    fun hurry(p: Port) { if (p.stage >= 4) return; if (p.stage >= top(p)) { waits(p)?.let { g.say(it) }; return }; val c = Port.price[p.stage]; if (have(I.SILVER) < c) { g.say("Extra hands would cost $c silver."); return }; take(I.SILVER, c); g.sound(Sfx.COINS); up(p) }
    private fun up(p: Port) {
        p.work = 0f; p.stage++; g.bump("harbor"); if (p.stage == 1) g.bump("harbor_open"); g.sound(Sfx.FANFARE); g.gainXp(25 * p.stage); g.saveRequested = true
        g.say(when (p.stage) { 1 -> "The jetty at ${p.name} is finished. It creaks beautifully."; 2 -> "There's a light at ${p.name} now. You can see it from miles out. That's rather the point."; 3 -> "The shipyard at ${p.name} is open, and there's already something large on the slip."; else -> "${p.name} is a great harbor. Ships are coming in that nobody's ever heard of." }); g.kin.tell("${p.name}: ${p.title.lowercase()}.")
    }

    // ------------------------------------------------------------------ building it
    private val queue = java.util.ArrayDeque<IntArray>(); private var layT = 0f; private var beat = 0f; private var grew = 0f
    fun flush() { while (queue.isNotEmpty()) put(9000) }
    private fun put(n: Int) { var k = n; while (k-- > 0) { val j = queue.poll() ?: return; if (j[3] == -1) { all.firstOrNull { it.id == j[0] && it.world == g.worlds.id }?.laid = j[1]; g.saveRequested = true } else if (j[3] == B.AIR) g.roads.clear(j[0], j[1], j[2]) else g.folk.lay(j[0], j[1], j[2], j[3]) } }
    fun raise(far: Float = 170f) { if (queue.isNotEmpty()) return; for (p in mine) if (p.stage > p.laid && g.dist2(p.cx, p.cz, g.player.x, g.player.z) < far * far) { val s = p.laid + 1; queue.addAll(plan(p, s)); queue += intArrayOf(p.id, s, 0, -1); return } }
    /** Everything one step of a harbor is made of, bottom first. */
    fun plan(p: Port, stage: Int): List<IntArray> {
        val l = ArrayList<IntArray>(); val L = p.level; fun wl(a: Int, b: Int) = gen.waterLevel(p.wx(a, b), p.wz(a, b))
        fun bed(a: Int, b: Int) = gen.bed(p.wx(a, b), p.wz(a, b))
        fun put(a: Int, y: Int, b: Int, id: Int) { if (y in 1..Chunk.H - 2) l += intArrayOf(p.wx(a, b), y, p.wz(a, b), id) }
        fun post(a: Int, b: Int, id: Int, top: Int = L + 2) { for (y in max(1, max(bed(a, b), L - 16))..top) put(a, y, b, id) }
        /** Level ground to build on: whatever's over it goes, whatever's missing under it is filled. */
        fun pad(a0: Int, a1: Int, b0: Int, b1: Int, id: Int, fill: Int) { for (a in a0..a1) for (b in b0..b1) { for (y in L + 2..L + 12) put(a, y, b, B.AIR); val h = bed(a, b); for (y in max(1, max(L - 10, h))..L) if (y >= h) put(a, y, b, fill); put(a, L + 1, b, id) } }
        when (stage) {
            1 -> { pad(-12, -2, -4, 4, B.PLANKS, B.COBBLE); for (a in -3..16) for (b in -1..1) { put(a, L + 1, b, B.PLANKS); put(a, L + 2, b, B.AIR); put(a, L + 3, b, B.AIR) }; for (a in listOf(2, 7, 12, 16)) for (b in listOf(-2, 2)) { post(a, b, B.LOG, L + (if (b == 2 || a == 16) 3 else 2)); if (b == 2 || a == 16) put(a, L + 4, b, B.LANTERN) }
                for (y in L + 2..L + 4) for (a in -11..-5) for (b in -3..3) { val e = a == -11 || a == -5 || abs(b) == 3; val c = (a == -11 || a == -5) && abs(b) == 3; if (e) put(a, y, b, if (c) B.LOG else if (a == -5 && b == 0) B.AIR else if (y == L + 3 && (b == 0 || b == -2 || b == 2 || abs(b) == 3 && a % 2 == 0)) B.GLASS else B.TIMBER) }
                for (k in 0..4) for (a in -12..-4) for (b in listOf(-4 + k, 4 - k)) put(a, L + 5 + k.coerceAtMost(3), b, if (k == 4) B.TIMBER else B.ROOF_TILES); for (a in listOf(-11, -5)) for (k in 1..3) for (b in -3 + k..3 - k) put(a, L + 4 + k, b, B.TIMBER); put(-9, L + 2, -1, B.COUNTER); put(-9, L + 2, 0, B.COUNTER); put(-9, L + 2, 1, B.COUNTER); put(-10, L + 4, 0, B.LANTERN); put(-3, L + 2, 3, B.LOG); put(-3, L + 2, 4, B.THATCH) }
            2 -> { for (a in 17..28) for (b in -1..1) put(a, L + 1, b, B.PLANKS); for (b in -11..11) for (a in 26..28) put(a, L + 1, b, B.PLANKS); for (b in listOf(-11, -6, 6, 11)) for (a in listOf(25, 29)) { post(a, b, B.LOG, L + (if (a == 29) 3 else 2)); if (a == 29) put(a, L + 4, b, B.LANTERN) }; for (a in listOf(21, 25)) for (b in listOf(-2, 2)) post(a, b, B.LOG)
                pad(-12, -4, 7, 15, B.POLISHED_STONE, B.COBBLE); for (y in L + 2..L + 17) { val R = if (y < L + 9) 3 else 2; for (a in -R..R) for (b in -R..R) { val q = a * a + b * b; val lim = R * R + 1; if (q > lim) continue; val e = q > (R - 1) * (R - 1) + 1; val door = y <= L + 3 && a == R && b == 0; put(-8 + a, y, 11 + b, if (door) B.AIR else if (e) (if (y >= L + 15) B.GLASS else if ((y - L) / 3 % 2 == 0) B.BRICK else B.MARBLE) else if (y == L + 14) B.PLANKS else B.AIR) } }
                for (y in L + 2..L + 14) put(-9, y, 11, B.LADDER); put(-8, L + 15, 11, B.AETHER_LAMP); put(-8, L + 16, 11, B.AETHER_LAMP); for (a in -3..3) for (b in -3..3) if (a * a + b * b <= 10) put(-8 + a, L + 18, 11 + b, B.ROOF_TILES); put(-8, L + 19, 11, B.BRASS) }
            3 -> { pad(-14, -1, -24, -8, B.COBBLE, B.COBBLE); for (a in 0..11) for (b in -21..-11) { val y = L + 1 - (a + 1) / 3; if (y > bed(a, b)) put(a, y, b, B.PLANKS); if (b == -21 || b == -11) post(a, b, B.LOG, L + 1) }
                for (a in -12..4) { val w = if (a > 0) 3 - a / 2 else if (a < -10) 2 else 3; put(a, L + 3, -16, B.LOG); if (a % 2 == 0) for (sd in intArrayOf(-1, 1)) { for (k in 0..w) put(a, L + 3 + (if (k == w) 1 else 0), -16 + sd * k, B.TIMBER); for (y in L + 5..L + 7) put(a, y, -16 + sd * w, B.TIMBER) } else if (a < -2) for (sd in intArrayOf(-1, 1)) put(a, L + 4, -16 + sd * w, B.PALE_PLANKS); if (a % 5 == 0) put(a, L + 2, -16, B.LOG) }
                for (y in L + 2..L + 15) { put(-7, y, -23, if (y % 4 == 0) B.BRASS else B.LOG) }; for (a in -10..6) put(a, L + 15, -23, B.TIMBER); for (k in 0..3) { put(-7 + k, L + 11 + k, -23, B.TIMBER); put(-7 - k, L + 11 + k, -23, B.TIMBER) }; for (y in L + 10..L + 14) put(5, y, -23, B.FENCE); put(5, L + 9, -23, B.PLANKS)
                for (y in L + 2..L + 5) for (b in -23..-9) if (b % 4 == 3 || b == -9 || y == L + 5) put(-14, y, b, B.STONE_BRICK); for (a in listOf(-13, -2)) for (b in listOf(-22, -9)) { put(a, L + 2, b, B.STONE_BRICK); put(a, L + 3, b, B.LANTERN) } }
            else -> { for (a in 0..46) for (b in 20..22) { val turn = if (a > 34) (a - 34) / 2 else 0; val h = bed(a, b - turn); if (wl(a, b - turn) > 0 || h <= L) for (y in max(1, max(h, L - 18))..L + 1) put(a, y, b - turn, if ((a * 7 + b * 5 + y * 3) % 6 == 0) B.STONE_BRICK else B.COBBLE); if (b == 21 && a % 9 == 4) { put(a, L + 2, b - turn, B.STONE_BRICK); put(a, L + 3, b - turn, B.AETHER_LAMP) } }
                for (y in L + 2..L + 8) for (a in 44..46) for (b in 13..15) if (a != 45 || b != 14) put(a, y, b, if (y == L + 8) B.GLASS else if (y % 2 == 0) B.BRICK else B.MARBLE); put(45, L + 8, 14, B.AETHER_LAMP); for (a in 43..47) for (b in 12..16) put(a, L + 9, b, B.ROOF_TILES)
                pad(-26, -15, -8, 8, B.POLISHED_STONE, B.COBBLE); for (y in L + 2..L + 9) for (a in -25..-17) for (b in -7..7) { val e = a == -25 || a == -17 || abs(b) == 7; val door = a == -17 && abs(b) <= 1 && y <= L + 4; put(a, y, b, if (door) B.AIR else if (e) (if ((y == L + 3 || y == L + 7) && (b + 20) % 3 == 0) B.GLASS else if (y == L + 5) B.STONE_BRICK else B.BRICK) else if (y == L + 6) B.PLANKS else B.AIR) }; for (k in 0..4) for (b in -8..8) for (a in listOf(-26 + k, -16 - k)) put(a, L + 10 + k, b, B.ROOF_TILES); for (b in listOf(-7, 7)) for (k in 1..4) for (a in -25 + k..-17 - k) put(a, L + 9 + k, b, B.BRICK)
                put(-21, L + 5, 0, B.LANTERN); put(-21, L + 9, 0, B.LANTERN); for (b in listOf(-8, 8)) { put(-15, L + 2, b, B.STONE_BRICK); put(-15, L + 3, b, B.AETHER_LAMP) }; for (b in -19..19) if (abs(b) > 12) for (a in 26..28) if (b < 17) put(a, L + 1, b, B.PLANKS); for (a in listOf(25, 29)) post(a, -17, B.LOG) }
        }
        return l.sortedBy { if (it[3] == B.AIR) 0 else 1 }
    }
    /** Which harbor this spot belongs to, or that something floating here is tied up at. */
    fun at(x: Int, z: Int, far: Int = 30): Port? = mine.filter { it.stage > 0 }.minByOrNull { g.dist2(it.cx, it.cz, x + 0.5f, z + 0.5f) }?.takeIf { val a = (x - it.x) * it.ax + (z - it.z) * it.az; val b = -(x - it.x) * it.az + (z - it.z) * it.ax; a in -28..(20 + far) && abs(b) <= far }
    fun docked(x: Float, z: Float) = at(floor(x).toInt(), floor(z).toInt(), 26) != null

    // ------------------------------------------------------------------ the person who knows
    fun desk() {
        val p = at(floor(g.player.x).toInt(), floor(g.player.z).toInt(), 34) ?: return; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val sb = s.sub; g.sound(Sfx.TALK)
        if (sb.mark < 3) o += (if (sb.mark == 0) "I'd like something to dive in" else "Can ${Craft3.names[sb.mark]} go deeper?") to { _ -> refit(sb.mark + 1) }
        if (ship.mark < 3) o += (if (ship.mark == 0) "I'd like a ship" else "Could you build me a bigger ship?") to { _ -> order(ship.mark + 1) }
        if (p.stage < 4) o += "How's the harbor coming along?" to { _ -> grow(p) }
        o += "Is there anything worth seeing out there?" to { _ -> hint(p) }
        if (ship.mark > 0 && !ship.here) o += "Send for ${ship.name}" to { q -> q.dialog = null; bring(p.wx(37, 0) + 0.5f, p.wz(37, 0) + 0.5f) }
        o += "Fair winds" to { q -> q.dialog = null }
        g.dialog = Dialog("${p.name}, harbormaster", "\"${listOf("Tide's in. Tide's always in, somewhere.", "Mind that plank. Mind that one, too.", "I had a letter from the sea this morning. All blots.", "If it's fish you want, you're early. If it's news, you're late.", "They say it's four hundred blocks from the hat to the bottom. I say, who dropped the hat?")[Math.floorMod(g.day + p.id, 5)]}\"\n\n${p.title}." + (if (sb.mark > 0) " ${Craft3.names[sb.mark].replaceFirstChar { it.uppercase() }} is in good order." else "") + "\n\n(Whatever's in the Yard or your town counts here. They'll send a cart.)", o, 0xFF9AD8F0)
    }
    private val back: Pair<String, (Game) -> Unit> = "Another time" to { _ -> desk() }
    fun stageFor(m: Int) = m
    fun refit(m: Int) {
        val c = Craft3.costs[m]; val ok = yard >= stageFor(m); val o = ArrayList<Pair<String, (Game) -> Unit>>()
        if (ok && can(c)) o += (if (m == 1) "Build it" else "Do it") to { q -> q.dialog = null; pay(c); val p = at(floor(g.player.x).toInt(), floor(g.player.z).toInt(), 40); val a = if ((p?.stage ?: 1) >= 2) 33 else 19; s.build(m, p?.let { it.wx(a, 3) + 0.5f } ?: g.player.x, p?.let { it.wz(a, 3) + 0.5f } ?: g.player.z); g.dialog = Dialog(Craft3.names[m].replaceFirstChar { it.uppercase() }, built(m), listOf("Splendid" to { z: Game -> z.dialog = null }), 0xFF9AF0FF) }; o += back
        g.dialog = Dialog("${Craft3.kinds[m]}: ${Craft3.names[m]}", "Goes down ${Craft3.deeps[m]}. ${listOf("", "One seat, one window, one arm, and a bell to ring for tea.", "Two lamps, a harpoon, sonar that carries, and room to stretch your legs if you haven't many.", "Built to go to the very bottom. It fires things that you'd rather were a long way off when they arrive.")[m]}\n\n${list(c)}" + (if (!ok) "\n\n(This needs a ${Port.forms[stageFor(m)].lowercase()}. Yours is a ${Port.forms[yard.coerceAtLeast(0)].lowercase()}.)" else ""), o, 0xFF9AF0FF)
    }
    private fun built(m: Int) = when (m) { 1 -> "It hangs from the crane like a brass acorn.\n\n\"The Thimble,\" they tell you. \"She'll take you down thirty or so. She won't like it, but she'll take you.\""; 2 -> "They've cut the Thimble in half and put most of a ship in the middle.\n\n\"The Lanternfish. A hundred and thirty, easy. There's a harpoon in the nose. Try not to need it.\""; else -> "Nobody says anything for a moment. She's as long as the shed, and she looks as if she's thinking.\n\n\"The Fathomer,\" says the foreman. \"There isn't a bottom she can't sit on.\"" }
    fun order(m: Int) {
        val c = Ship3.costs[m]; val ok = yard >= stageFor(m); val o = ArrayList<Pair<String, (Game) -> Unit>>()
        if (ok && can(c)) o += "Lay her down" to { q -> pay(c); val first = ship.mark == 0; ship.mark = m; ship.hull = ship.hullMax; g.bump("ships_built"); g.sound(Sfx.FANFARE); g.gainXp(40 * m); val p = at(floor(g.player.x).toInt(), floor(g.player.z).toInt(), 40); bring(p?.let { it.wx(37, 0) + 0.5f } ?: g.player.x, p?.let { it.wz(37, 0) + 0.5f } ?: g.player.z, true); g.saveRequested = true
            q.dialog = Dialog(ship.name.replaceFirstChar { it.uppercase() }, "${Ship3.about[m]}\n\nSomebody hands you a bottle. You break it on the third try, and everyone cheers as if it had been the first.\n\n(${if (first) "Board her from the pier, or tap Call ship on any deep shore. Steer with the stick. She'll carry your submersible, too: tap Dive, and you go down from wherever she is." else "She's tied up at the pier."})", listOf("Bless her, and all who sail in her" to { z: Game -> z.dialog = null }), 0xFFE8D8A0) }; o += back
        g.dialog = Dialog("${Ship3.kinds[m]}: ${Ship3.names[m]}", "${Ship3.about[m]}\n\n${list(c)}" + (if (!ok) "\n\n(This needs a ${Port.forms[stageFor(m)].lowercase()}. Yours is a ${Port.forms[yard.coerceAtLeast(0)].lowercase()}.)" else ""), o, 0xFFE8D8A0)
    }
    private fun grow(p: Port) {
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); val w = waits(p); if (w == null) o += "Here's ${Port.price[p.stage]} silver. By lunchtime?" to { q -> q.dialog = null; hurry(p) }; o += back
        g.dialog = Dialog(p.name, "\"She's a ${p.title.lowercase()} now. Next she'll be a ${Port.forms[p.stage + 1].lowercase()}.\"\n\n" + (w ?: "Your people are working on it: ${(p.work / Port.need[p.stage] * 100).toInt().coerceIn(0, 99)}% done."), o, 0xFF9AD8F0)
    }
    /** Somewhere nobody's told you about. */
    fun hint(p: Port?) {
        val x = p?.x ?: floor(s.mx).toInt(); val z = p?.z ?: floor(s.mz).toInt(); val b = gen.seas.at(x, z); val far = 700; val l = (gen.seas.spots(x, z, far) + (b?.let { gen.seas.specials(it) } ?: emptyList())).filter { it.key !in s.known && it.type != SeaSpot.LAIR }; val q = l.sortedBy { (if (it.deep <= s.sub.deep) 0 else 9000) + sqrt(g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat())).toInt() }.take(4).randomOrNull(r)
        if (q == null) { g.dialog = Dialog("The harbormaster", "\"You've seen more of it than I have,\" they say. \"You tell me.\"", listOf("Another time" to { z0: Game -> z0.dialog = null }), 0xFF9AD8F0); return }
        val what = when (q.type) { SeaSpot.WRECK -> "a ship that never came in"; SeaSpot.CLAMS -> "clams as big as a bath"; SeaSpot.RUIN -> "a floor with nothing standing on it"; SeaSpot.FALL -> "the place the whales go"; SeaSpot.VENTS -> "a bit of sea that boils"; SeaSpot.GARDEN -> "lights, moving, where there's nobody to carry them"; SeaSpot.GEODE -> "a stone that sings back"; SeaSpot.CITY -> "bells on a Sunday, coming up from underneath"; else -> "a bell, down there, with nobody ringing it" }
        g.dialog = Dialog("The harbormaster", "They think about it.\n\n\"There's $what. ${sqrt(g.dist2(q.x.toFloat(), q.z.toFloat(), x.toFloat(), z.toFloat())).toInt()} paces ${g.dirName(q.x - x.toFloat(), q.z - z.toFloat())}, and ${q.deep} down.\"" + (if (q.deep > s.sub.deep) "\n\n(That's deeper than you can go yet.)" else ""), listOf("Show me" to { z0: Game -> z0.dialog = null; g.guideTo("what the harbormaster heard", q.x + 0.5f, q.z + 0.5f) }, "Another time" to { z0: Game -> z0.dialog = null }), 0xFF9AD8F0)
    }

    // ------------------------------------------------------------------ your ship
    private fun deep(x: Float, z: Float, need: Int): Boolean { val bx = floor(x).toInt(); val bz = floor(z).toInt(); val wl = gen.waterLevel(bx, bz); if (wl <= 0 || wl - gen.bed(bx, bz) < need) return false; for (dy in 0..2) { val b = g.world.get(bx, wl + dy, bz); if (b > 0 && B.solid[b] && b != B.ICE) return false }; return true }
    private fun room(x: Float, z: Float, yaw: Float, len: Float, need: Int): Boolean { val c = cos(yaw); val n = sin(yaw); return deep(x + c * len, z + n * len, need) && deep(x, z, need) && deep(x - c * len * 0.7f, z - n * len * 0.7f, max(2, need - 1)) && deep(x - n * 2f + c * len * 0.4f, z + c * 2f + n * len * 0.4f, max(2, need - 1)) && deep(x + n * 2f + c * len * 0.4f, z - c * 2f + n * len * 0.4f, max(2, need - 1)) }
    fun bring(x: Float, z: Float, quiet: Boolean = false): Boolean {
        val v = ship; var got: FloatArray? = null; look@ for (q in 0..60 step 3) for (k in 0 until max(1, q)) { val a = k * 6.283f / max(1, q); val px = x + cos(a) * q; val pz = z + sin(a) * q; for (y in 0 until 8) if (room(px, pz, y * 0.785f, v.len, Ship3.needs[v.mark])) { got = floatArrayOf(px, pz, y * 0.785f); break@look } }
        val f = got ?: run { if (!quiet) g.say("There isn't water enough here for ${v.name}."); return false }; v.x = f[0]; v.z = f[1]; v.yaw = f[2]; v.speed = 0f; v.at = g.worlds.id; v.here = true; v.y = s.top; if (!quiet) { g.sound(if (v.mark == 1) Sfx.BELL else Sfx.WHISTLE, v.x, v.z, 0.7f); g.say("${v.name.replaceFirstChar { it.uppercase() }} comes round the point.") }; return true
    }
    val callable get() = ship.mark > 0 && !s.aboard && !g.flying && s.layer == 0 && !g.underground && !g.rail.riding && g.riding == null && s.basin != null && s.basin!!.kind != Basin.LAKE && s.out > -34f && (!g.worlds.away || best > 0 || g.stat("star_ferry") > 0 || g.voyage.tier >= 2) && !canBoard
    fun call() { if (callable) bring(g.player.x, g.player.z) }
    val canBoard get() = ship.mark > 0 && ship.here && !s.aboard && !g.flying && s.layer == 0 && g.mount == null && g.dist2(ship.x, ship.z, g.player.x, g.player.z) < (ship.len + 6f).let { it * it } && abs(g.player.y - s.top) < 7f
    fun board() { if (ship.mark <= 0) return; g.leaveMount(); g.cancelAct(); g.riding = null; sailing = true; auto = false; ship.speed = 0f; ship.here = true; ship.at = g.worlds.id; seat(); g.sound(if (ship.mark == 1) Sfx.BELL else Sfx.WHISTLE, pitch = 0.8f); g.bump("ship_board"); g.say("You step aboard ${ship.name}. Somebody pipes, badly."); g.tip("ship3", "Push the stick the way you want to go, and she'll come round to it. Tap Dive to go down in your submersible from wherever she is, and Ashore near any beach. She can sail herself to your pin, or back to harbor.") }
    private fun seat() { val p = g.player; val v = ship; val c = cos(v.yaw); val n = sin(v.yaw); val k = v.mark; p.x = v.x + c * Ship3.seatX[k]; p.z = v.z + n * Ship3.seatX[k]; p.y = v.y + Ship3.seatY[k] + sin(v.bob * 0.9f) * 0.12f; p.vx = c * v.speed; p.vz = n * v.speed; p.vy = 0f; p.onGround = true; p.inWater = false; p.headInWater = false; p.fallSpeed = 0f; if (!g.fpView) p.yaw = v.yaw }
    private var turnT = 0f; private var steer = 0f
    private var iceT = 0f
    fun sail(dt: Float, wantX: Float, wantZ: Float, mag: Float) {
        s.crack -= dt
        val v = ship; val k = v.mark; var want = v.yaw; var go = 0f; iceT -= dt; if (iceT <= 0f) { iceT = 0.14f; if (s.icy) { val c = cos(v.yaw); val n = sin(v.yaw); var q = -v.len * 0.8f; while (q <= v.len + 2.5f) { s.thaw(v.x + c * q, v.z + n * q, Ship3.beam(k), 0f); q += 2f } } }
        if (mag > 0.1f) { auto = false; want = atan2(wantZ, wantX); go = mag }
        else if (auto) { val t = to; if (t == null) auto = false else { val dx = t[0] - v.x; val dz = t[1] - v.z; val d = sqrt(dx * dx + dz * dz); if (d < 16f + v.len) { auto = false; g.say("Here's $toName.") } else { turnT -= dt; if (turnT <= 0f) { turnT = 0.3f; val a0 = atan2(dz, dx); var best = Float.NaN; for (o in floatArrayOf(0f, 0.3f, -0.3f, 0.65f, -0.65f, 1.05f, -1.05f, 1.5f, -1.5f, 2.1f, -2.1f)) { val a = a0 + o; if ((1..5).all { q -> deep(v.x + cos(a) * (v.len + q * min(9f, d / 5f)), v.z + sin(a) * (v.len + q * min(9f, d / 5f)), Ship3.needs[k]) }) { best = a; break } }
                steer = best; slow = if (best.isNaN() || abs(best - a0) > 1f) slow + 0.3f else max(0f, slow - 0.1f); if (best.isNaN() && d < 90f || slow > 26f) { auto = false; slow = 0f; g.say(if (d < 140f) "This is as near as she can get to $toName." else "She can't find a way through to $toName from here.") } }; if (!steer.isNaN()) { want = steer; go = 1f } } } }
        var da = want - v.yaw; while (da > PI) da -= (2 * PI).toFloat(); while (da < -PI) da += (2 * PI).toFloat(); val rate = Ship3.turn[k] * (0.45f + 0.55f * min(1f, v.speed / 5f)); val was = v.yaw; if (go > 0f) { val q = v.yaw + da.coerceIn(-rate * dt, rate * dt); if (room(v.x, v.z, q, v.len * 0.8f, 2) || !room(v.x, v.z, v.yaw, v.len * 0.8f, 2)) v.yaw = q }
        v.lean += (((v.yaw - was) / max(dt, 0.001f) * -0.09f).coerceIn(-0.12f, 0.12f) - v.lean) * min(1f, dt * 2f)
        var top = Ship3.speeds[k] * go * (0.25f + 0.75f * max(0f, cos(da))) * (if (v.hull <= 0f) 0.35f else 1f) * (if (g.hero.calling == Calling.TIDECALLER) 1.15f else 1f); val c = cos(v.yaw); val n = sin(v.yaw)
        if (!g.world.ready(floor(v.x + c * 34f).toInt(), floor(v.z + n * 34f).toInt())) top *= 0.45f
        v.speed += (top - v.speed) * min(1f, dt * (if (top > v.speed) 0.55f else 0.9f)); val nx = v.x + c * v.speed * dt; val nz = v.z + n * v.speed * dt
        if (room(nx, nz, v.yaw, v.len, Ship3.needs[k]) || !room(v.x, v.z, v.yaw, v.len, Ship3.needs[k]) && deep(nx + c * v.len, nz + n * v.len, 2)) { v.x = nx; v.z = nz } else { if (v.speed > 4f) { g.sound(Sfx.CREAK, pitch = 1.2f); g.shake = 0.15f }; v.speed *= 0.3f }
        v.spin += dt * v.speed * 0.55f; if (v.speed > 2f) { foam -= dt * v.speed; if (foam <= 0f) { foam = 1.6f; for (sd in intArrayOf(-1, 1)) g.particles.add(Particle(v.x + c * v.len * 0.8f - n * sd * 1.2f, s.top + 0.05f, v.z + n * v.len * 0.8f + c * sd * 1.2f, -n * sd * 1.6f, 0.7f, c * sd * 1.6f, 1.2f, 0xFFE8F4FA.toInt(), 0.14f, 2f)); g.particles.add(Particle(v.x - c * v.len * 0.8f, s.top + 0.05f, v.z - n * v.len * 0.8f, 0f, 0.4f, 0f, 1.8f, 0xFFE8F4FA.toInt(), 0.2f, 1f)) }
            netT += dt; if (netT > 24f) { netT = 0f; g.give(I.RAW_FISH, 1 + r.nextInt(1 + v.mark)) }; val d = v.speed * dt; far += d; if (far > 100f) { g.bump("sailed", far.toInt()); far = 0f } }
        v.y += (s.top - v.y) * min(1f, dt * 3f); seat()
    }
    private var foam = 0f; private var netT = 0f; private var far = 0f
    fun goto(pin: Boolean) { if (auto) { auto = false; return }; val p = if (pin && g.hasPin) null else mine.filter { it.stage > 0 }.minByOrNull { g.dist2(it.cx, it.cz, ship.x, ship.z) }; if (p != null) { to = floatArrayOf(p.wx(44, 0) + 0.5f, p.wz(44, 0) + 0.5f); toName = p.name } else if (g.hasPin) { to = floatArrayOf(g.pinX, g.pinZ); toName = g.pinName } else return; slow = 0f; turnT = 0f; auto = true; g.say("\"${toName.replaceFirstChar { it.uppercase() }} it is.\"") }
    fun drop() { sailing = false; auto = false; ship.speed = 0f; ship.here = false; sails.clear(); shells.clear() }
    fun act(): Game.WorldAct? {
        val v = ship; hail(v.x, v.z, 24f + v.len)?.let { q -> return Game.WorldAct("Hail") { meet(q) } }
        val f = s.ashore(v.x + cos(v.yaw) * v.len * 0.6f, v.z + sin(v.yaw) * v.len * 0.6f, 9 + v.mark * 2) ?: s.ashore(v.x, v.z, 9 + v.mark * 2)
        if (f != null) return Game.WorldAct("Ashore") { sailing = false; auto = false; v.speed = 0f; val p = g.player; p.x = f[0]; p.y = f[1]; p.z = f[2]; p.vx = 0f; p.vz = 0f; p.vy = 0f; g.sound(Sfx.STEP_WOOD); g.say("You go ashore. ${v.name.replaceFirstChar { it.uppercase() }} swings at anchor."); g.saveRequested = true }
        return if (g.isNight) Game.WorldAct("Sleep") { g.time = 0.02f; g.day++; g.hp = min(g.maxHp.toFloat(), g.hp + 40f); g.say("You sleep to the sound of the hull talking to the water. Morning comes up out of the sea.") } else null
    }
    /** Over the side, and down. */
    fun dive() { if (!sailing || s.sub.mark <= 0) return; val v = ship; val a = v.yaw + 1.571f; val q = s.berth(v.x + cos(a) * 5f, v.z + sin(a) * 5f, 4, 30, 0) ?: run { g.say("It's too shallow here to put anything over the side."); return }; sailing = false; auto = false; v.speed = 0f; val b = s.sub; b.x = q[0]; b.z = q[1]; b.y = s.top - Craft3.draft[b.k]; b.yaw = v.yaw; s.splash(b.x, b.z, 2.2f); s.board() }
    fun near(): Game.WorldAct? {
        if (canBoard) return Game.WorldAct("Board\nship") { board() }; if (g.riding != null || g.mount != null) return null; val p = g.player
        val q = mine.firstOrNull { it.stage > 0 && it.laid > 0 && g.dist2(it.wx(-9, 0) + 0.5f, it.wz(-9, 0) + 0.5f, p.x, p.z) < 20f && abs(p.y - it.level - 2) < 4f } ?: return null; return if (q.stage > 0) Game.WorldAct("Harbor\nmaster") { desk() } else null
    }
    fun hud() = SeaHud(2, 0, 0, 0f, ship.hull / ship.hullMax, false, ship.name, if (ship.hull <= 0f) "Holed: get to harbor" else null, if (auto) "Sailing to $toName ✕" else if (g.hasPin) "Sail to ${g.pinName}" else if (best > 0) "Sail to harbor" else null, true, false, s.sub.mark > 0)

    // ------------------------------------------------------------------ everyone else's
    private class Shell(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val dmg: Int, val ours: Boolean) { var t = 0f }
    private val shells = CopyOnWriteArrayList<Shell>(); private var comeT = 14f
    fun hail(x: Float, z: Float, far: Float): Sail? = sails.filter { it.sink <= 0f && !(it.foe && it.met) }.minByOrNull { g.dist2(it.x, it.z, x, z) }?.takeIf { g.dist2(it.x, it.z, x, z) < (far + it.len) * (far + it.len) }
    private val called = listOf("the Second Helping", "the Patient Margaret", "the Wet Hen", "the Sooner or Later", "the Good Intention", "the Three Aunts", "the Marmalade", "the Unlikely", "the Early Bath", "the Bishop's Umbrella", "the Quiet Word", "the Duchess of Damp")
    private fun come() {
        val b = s.basin ?: return; if (b.kind == Basin.LAKE || s.layer > 0 || s.out < 24f || sails.size >= 2) return; if (g.worlds.away && g.worlds.planet?.soc == null && best == 0) return; if (!g.worlds.away && g.stat("town_level") < 2 && best == 0) return
        val a = r.nextFloat() * 6.283f; val d = min(92f, g.world.radius * 16f + 14f); val x = g.player.x + cos(a) * d; val z = g.player.z + sin(a) * d; if (!deep(x, z, 8)) return
        val rigs = !g.worlds.away && g.works.mine.any { it.ore.sea }; val afloat = s.aboard && !s.diving || s.diving && s.depth(s.sub.y) < 5f; val q = r.nextFloat(); val peril = g.difficulty > 0 && g.realms.peril && afloat
        val k = if (g.isNight && q < 0.22f && g.stat("ghost") != g.day) 3 else if (peril && q < 0.34f && g.stat("raider") < g.day - 1) 4 else if (rigs && q < 0.52f) 2 else if (q < 0.75f) 0 else 1; if (k == 3) g.stats["ghost"] = g.day; if (k == 4) g.stats["raider"] = g.day
        val v = Sail(k, x, z, a + PI.toFloat() + (if (k == 4) 0f else (r.nextFloat() - 0.5f) * 1.5f), if (k == 3) "the Long Farewell" else if (k == 4) listOf("the Magpie", "the Black Kettle", "the Rude Awakening", "the Tax Collector").random(r) else called.random(r), r.nextInt(1 shl 20)); v.maxHp = 150 + g.level * 8; v.hp = v.maxHp; sails.add(v)
        if (k == 4) { g.sound(Sfx.DRUMS); g.say("A ship with black sails has come round to look at you.") } else if (k == 3) { g.sound(Sfx.GHOST, v.x, v.z, 0.6f); g.say("There's a ship out there with no wake.") }
    }
    private fun others(dt: Float) {
        comeT -= dt; if (comeT <= 0f) { comeT = 7f + r.nextFloat() * 9f; if (r.nextFloat() < 0.6f) come() }
        for (v in sails) {
            v.t += dt; v.cd -= dt; v.hurt -= dt; val p = g.player; val d = sqrt(g.dist2(v.x, v.z, p.x, p.z)); if (d > 190f || s.layer > 0 && d > 60000f || v.kind == 3 && !g.isNight && !v.met) { sails.remove(v); continue }
            if (v.sink > 0f) { v.sink += dt; v.speed = 0f; if (r.nextFloat() < dt * 12f) s.bubble(v.x + r.nextFloat() * 6f - 3f, s.top, v.z + r.nextFloat() * 6f - 3f, 4); if (v.sink > 7f) sails.remove(v); continue }
            var want = v.yaw; var sp = floatArrayOf(2.4f, 5f, 4f, 4.6f, 8.5f)[v.kind]; val me = s.aboard || g.riding != null
            if (v.foe) { val dx = p.x - v.x; val dz = p.z - v.z; val a = atan2(dz, dx); val low = s.diving && s.depth(s.sub.y) > 9f; if (low || !me) { v.t += dt; if (v.t > 60f) v.foe = false }; want = if (d > 34f) a else a + 1.4f * (if (v.seed % 2 == 0) 1f else -1f); sp = if (d > 30f) 9.5f else 5.5f; if (v.cd <= 0f && d < 52f && !low && me) { v.cd = 3.2f; shoot(v.x, s.top + 2.2f, v.z, p.x + p.vx * 1.1f, p.z + p.vz * 1.1f, (15 * Difficulty.dmg[g.difficulty]).toInt().coerceAtLeast(4), false) } }
            else if (v.kind == 4 && !v.met) { want = atan2(p.z - v.z, p.x - v.x); if (d < 38f && g.dialog == null && me) meet(v) }
            else if (v.met && d < 26f && v.kind != 4) sp = 0.4f
            var ok = false; for (o in floatArrayOf(0f, 0.4f, -0.4f, 0.9f, -0.9f, 1.6f, -1.6f, 2.6f)) { val a = want + o; if (deep(v.x + cos(a) * (v.len + 9f), v.z + sin(a) * (v.len + 9f), 5) && deep(v.x + cos(a) * (v.len + 20f), v.z + sin(a) * (v.len + 20f), 5)) { want = a; ok = true; break } }; if (!ok) { want = v.yaw + 1.2f; sp *= 0.3f }
            if (sailing && d < ship.len + v.len + 3f) { sp *= 0.2f; v.x += (v.x - p.x) / d * dt * 4f; v.z += (v.z - p.z) / d * dt * 4f }
            var da = want - v.yaw; while (da > PI) da -= (2 * PI).toFloat(); while (da < -PI) da += (2 * PI).toFloat(); v.yaw += da.coerceIn(-0.6f * dt, 0.6f * dt); v.speed += (sp - v.speed) * min(1f, dt * 0.6f); val nx = v.x + cos(v.yaw) * v.speed * dt; val nz = v.z + sin(v.yaw) * v.speed * dt; if (deep(nx, nz, 3)) { v.x = nx; v.z = nz } else v.yaw += dt
            for (q in g.projectiles) if (!q.hostile && !q.dead && abs(q.y - s.top) < 6f && g.dist2(q.x, q.z, v.x, v.z) < v.len * v.len * 0.5f) { q.dead = true; hit(v, q.damage) }
        }
        for (q in shells) { q.t += dt; q.vy -= 14f * dt; q.x += q.vx * dt; q.y += q.vy * dt; q.z += q.vz * dt; if (r.nextFloat() < 0.8f) g.particles.add(Particle(q.x, q.y, q.z, 0f, 0.3f, 0f, 0.5f, if (q.ours) 0xFFFFE0A0.toInt() else 0xFF5A5058.toInt(), 0.15f, 0f))
            if (q.ours) { val v = sails.firstOrNull { it.sink <= 0f && g.dist2(it.x, it.z, q.x, q.z) < it.len * it.len * 0.45f && q.y < s.top + 7f }; if (v != null) { shells.remove(q); burst(q); hit(v, q.dmg); continue }; val m = g.mobs.firstOrNull { !it.dead && it.fin != null && !it.type.person && abs(it.x - q.x) < it.halfW + 1.5f && abs(it.z - q.z) < it.halfW + 1.5f && abs(it.y + it.height / 2 - q.y) < it.height / 2 + 2f }; if (m != null) { shells.remove(q); burst(q); g.strike(m, q.dmg.toFloat(), WClass.GUN, true); continue } }
            else if (q.y < s.top + 3.5f && q.vy < 0f && g.dist2(q.x, q.z, g.player.x, g.player.z) < (if (sailing) ship.len * ship.len * 0.4f else 5f)) { shells.remove(q); burst(q); struck(q.dmg.toFloat()); continue }
            if (q.y < s.top) { shells.remove(q); s.splash(q.x, q.z, 3f) } }
    }
    private fun burst(q: Shell) { g.sound(Sfx.EXPLODE, q.x, q.z, 1.1f); g.glows.add(Glow(q.x, q.y, q.z, 5f, 1f, 0.6f, 0.25f, 4f)); for (k in 0 until 18) { val a = r.nextFloat() * 6.283f; g.particles.add(Particle(q.x, q.y, q.z, cos(a) * 5f, 2f + r.nextFloat() * 4f, sin(a) * 5f, 0.7f, if (k % 2 == 0) 0xFFFFB050.toInt() else 0xFF9A7448.toInt(), 0.13f, 7f, k % 2 == 0)) } }
    private fun shoot(x: Float, y: Float, z: Float, tx: Float, tz: Float, dmg: Int, ours: Boolean) { val dx = tx - x; val dz = tz - z; val t = (sqrt(dx * dx + dz * dz) / 34f).coerceIn(0.5f, 2.2f); shells.add(Shell(x, y, z, dx / t, 7f * t + (s.top + 1f - y) / t, dz / t, dmg, ours)); g.sound(Sfx.CANNON, x, z, 0.9f); for (k in 0 until 8) g.particles.add(Particle(x, y, z, dx / t * 0.12f + r.nextFloat() - 0.5f, 0.8f + r.nextFloat(), dz / t * 0.12f + r.nextFloat() - 0.5f, 1.2f, 0xFFD8D4CC.toInt(), 0.24f, -0.3f)) }
    private fun struck(d: Float) { g.shake = 0.5f; if (sailing) { ship.hull = max(0f, ship.hull - d); if (ship.hull <= 0f) { val v = sails.firstOrNull { it.foe }; if (v != null) { v.foe = false; v.met = true; val k = min(120, have(I.SILVER)); take(I.SILVER, k); g.say("She's holed, and low in the water. They come alongside, take $k silver and your second-best hat, and wish you a pleasant evening.") } } } else if (s.diving) { s.sub.hull = max(1f, s.sub.hull - d); g.tip("undership", "They can't hit what they can't see. Go down.") } else g.hurt(d * 0.7f, "a cannonball") }
    private fun hit(v: Sail, d: Int) {
        v.hp -= d; v.hurt = 0.3f; g.pop(v.x, s.top + 5f, v.z, "$d", 0xFFFFFFFF.toInt()); if (v.kind == 3) { v.hp = v.maxHp; g.say("It goes straight through, and out the other side. Somebody aboard tuts."); return }
        if (v.kind != 4 && !v.foe) { v.hp = v.maxHp; g.say("\"Oi!\" says ${v.name}."); return }; v.foe = true; v.met = true
        if (v.hp <= 0) { v.sink = 0.01f; g.sound(Sfx.VICTORY); g.sound(Sfx.BOOM, v.x, v.z, 0.7f); g.bump("raiders_sunk"); g.gainXp(60); g.give(I.SILVER, 120 + r.nextInt(80)); g.give(I.GOLD, 3 + r.nextInt(4)); g.give(I.PEARL, 1 + r.nextInt(3)); g.say("${v.name.replaceFirstChar { it.uppercase() }} goes down by the head. The crew are already in the boats, and arguing about whose fault it was.") }
    }
    /** One of your guns, at whatever's in front of it. */
    fun fire() {
        val v = ship; if (v.cd > 0f) return; v.cd = floatArrayOf(1f, 1.5f, 1.2f, 0.8f)[v.mark]; val c = g.camDir; val a = atan2(c[2], c[0]); fun front(x: Float, z: Float): Float { var q = atan2(z - v.z, x - v.x) - a; while (q > PI) q -= (2 * PI).toFloat(); while (q < -PI) q += (2 * PI).toFloat(); return abs(q) }
        val t = sails.filter { it.sink <= 0f && (it.foe || it.kind == 4) && g.dist2(it.x, it.z, v.x, v.z) < 72f * 72f && front(it.x, it.z) < 0.9f }.minByOrNull { front(it.x, it.z) }; val m = if (t != null) null else g.mobs.filter { !it.dead && it.fin != null && (it.type.hostile || it.aggro) && it.distTo(g.player) < 50f && s.depth(it.y + it.height) < 4f && front(it.x, it.z) < 0.7f }.minByOrNull { front(it.x, it.z) }
        val x = if (t != null) t.x + cos(t.yaw) * t.speed else if (m != null) m.x + m.vx else v.x + cos(a) * 40f; val z = if (t != null) t.z + sin(t.yaw) * t.speed else if (m != null) m.z + m.vz else v.z + sin(a) * 40f; val sd = if (sin(a - v.yaw) > 0f) 1f else -1f
        shoot(v.x - sin(v.yaw) * sd * 1.8f + cos(v.yaw) * 2f, s.top + 2f, v.z + cos(v.yaw) * sd * 1.8f + sin(v.yaw) * 2f, x, z, Ship3.shot[v.mark], true)
    }
    private fun meet(v: Sail) {
        v.met = true; val o = ArrayList<Pair<String, (Game) -> Unit>>(); fun bye(t: String) { o += t to { q: Game -> q.dialog = null } }; val col = 0xFF9AD8F0; g.sound(if (v.kind == 3) Sfx.GHOST else Sfx.BELL, v.x, v.z)
        when (v.kind) {
            0 -> { if (g.stat("fished") != g.day) o += "How's the fishing?" to { q -> q.dialog = null; g.stats["fished"] = g.day; g.give(I.RAW_FISH, 4 + r.nextInt(4)); if (r.nextFloat() < 0.4f) g.give(I.PEARL, 1); g.say("\"Take some! Go on. It only goes to the cat.\"") }; o += "Seen anything odd?" to { q -> q.dialog = null; hint(null) }; bye("Good luck to you"); g.dialog = Dialog(v.name.replaceFirstChar { it.uppercase() }, "Two people in one enormous sweater wave at you from the stern.\n\n\"You're scaring the fish,\" they say. \"It's all right. They were frightened already.\"", o, col) }
            1 -> { fun buy(id: Int, n: Int, c: Int) { o += "${I.many(n, id)}, $c silver" to { _ -> if (have(I.SILVER) >= c) { take(I.SILVER, c); g.give(id, n); g.sound(Sfx.COINS) } else g.say("That's $c silver. They wait, politely, while you look in your other pocket."); meet(v) } }; buy(I.PGLASS, 4, 60); if (g.equip[Slot.HEAD] != I.DIVE_HELM && g.craftHave(I.DIVE_HELM) == 0) buy(I.DIVE_HELM, 1, 140); buy(I.STAR_JAM, 2, 30)
                val k = g.inv.count(I.PEARL); if (k > 0) o += "Sell $k pearl${if (k > 1) "s" else ""} (${k * 45} silver)" to { _ -> val n = g.inv.count(I.PEARL); g.inv.remove(I.PEARL, n); g.give(I.SILVER, n * 45); g.sound(Sfx.COINS); g.bump("orders"); meet(v) }; o += "Have you a chart of these waters?" to { q -> q.dialog = null; hint(null) }; bye("Not today"); g.dialog = Dialog(v.name.replaceFirstChar { it.uppercase() }, "She's hung all over with pots, carpets and one surprised goat.\n\n\"Everything you see is for sale,\" calls her captain, \"except the goat. The goat is a partner.\"", o, 0xFFE8D8A0) }
            2 -> { if (g.stat("tanked") != g.day) o += "Could you spare any fuel?" to { q -> q.dialog = null; g.stats["tanked"] = g.day; g.give(I.FUEL, 3); g.say("They lower three cans on a rope, very slowly, and somebody salutes.") }; bye("Safe home"); g.dialog = Dialog(v.name.replaceFirstChar { it.uppercase() }, "One of yours, low in the water with what the rigs have sent up.\n\n\"All well, all full, all bored,\" they report.", o, 0xFFC8A060) }
            3 -> { o += "It's day ${g.day}. You've been gone a long time" to { q -> val b = s.basin; val c = b?.let { gen.seas.specials(it).firstOrNull { z -> z.key !in s.known } }; g.give(I.PEARL, 2); g.give(I.GOLD, 4); g.bump("ghost_ship"); v.sink = 0.01f; q.dialog = Dialog("The Long Farewell", "He shuts the book. You hadn't noticed the book.\n\n\"Ah,\" he says. \"Then we needn't hurry.\"\n\nThe lamps go out, one at a time, from the bow to the stern. Something is left turning on the water where she was.", listOf((if (c != null) "There's a chart" else "Rest well") to { z: Game -> z.dialog = null; if (c != null) g.guideTo("the mark on the dead man's chart", c.x + 0.5f, c.z + 0.5f) }), 0xFF9AFFE0) }; o += "Nearly there. Keep on" to { q -> q.dialog = null; g.say("\"Thank you,\" says the captain. He's said it before. He'll say it again.") }
                g.dialog = Dialog("The Long Farewell", "She makes no sound, and leaves no wake. You can see the stars through her.\n\nThe captain leans over the rail. He's very polite, and there's weed in his cuffs.\n\n\"I wonder if you could tell me what day it is,\" he says. \"We're expected.\"", o, 0xFF9AFFE0) }
            else -> { v.foe = false; val c = 60 + g.level * 3; if (have(I.SILVER) >= c) o += "Here's $c silver. Go away" to { q -> q.dialog = null; take(I.SILVER, c); g.sound(Sfx.COINS); g.say("\"A pleasure!\" They mean it. They've got a little receipt book.") }; o += "Come and take it" to { q -> q.dialog = null; v.foe = true; v.t = 0f; g.sound(Sfx.DRUMS); g.say(if (ship.mark > 0 && sailing) "Fire with the big red button. Keep moving: they aim at where you're going to be." else "They've run out the guns. ${if (s.diving) "Go down, where they can't follow." else "Get to shore!"}") }; o += "Isn't that your cook, overboard?" to { q -> q.dialog = null; if (r.nextFloat() < 0.5f) g.say("They all look. By the time they've counted the cook, you're a good way off.") else { v.foe = true; v.t = 0f; g.say("\"We ate the cook,\" they say, and run out the guns.") } }
                g.dialog = Dialog(v.name.replaceFirstChar { it.uppercase() }, "\"Good evening!\" bawls somebody with a speaking trumpet. \"This is a robbery! Please have your valuables ready, and form an orderly line!\"", o, 0xFFFF7A6A) }
        }
    }

    // ------------------------------------------------------------------ every moment
    fun step(dt: Float) {
        val v = ship; v.here = v.mark > 0 && v.at == g.worlds.id && s.layer == 0 && !g.deep.active; v.bob += dt; if (v.cd > 0f) v.cd -= dt; if (v.mark > 0) { if (docked(v.x, v.z)) v.hull = min(v.hullMax, v.hull + dt * 30f) else if (sails.none { it.foe }) v.hull = min(v.hullMax, v.hull + dt * 1.2f); if (!sailing) { v.speed = 0f; v.lean *= 1f - min(1f, dt) ; if (v.here) v.y = s.top } }
        layT += dt; if (layT > 0.1f) { layT = 0f; if (queue.isNotEmpty() && s.layer == 0) { val j = queue.peek(); val seen = j[3] >= 0 && g.dist2(j[0].toFloat(), j[2].toFloat(), g.player.x, g.player.z) < 70f * 70f; put(if (seen) 34 else 260); if (seen && r.nextFloat() < 0.3f) g.sound(Sfx.HAMMER, j[0].toFloat(), j[2].toFloat()) } }
        beat -= dt; if (beat <= 0f) { beat = 1f; if (s.layer == 0) raise() }
        grew += dt; if (grew > 5f) { val days = grew / (g.dayLength * g.dayMul()); grew = 0f; val pace = 0.7f + g.towns.people() / 60f; for (p in mine) if (p.stage < top(p)) { p.work += days * pace; if (p.work >= Port.need[p.stage]) up(p) }; if (mine.isEmpty() && lv >= 3 && g.folk.on && gen.seas.any && (g.hasHome || g.towns.others.isNotEmpty())) begin(false) }
        if (s.near && s.layer == 0) others(dt) else if (sails.isNotEmpty()) { sails.clear(); shells.clear() }
    }
    /** Days that went by without you. */
    fun dawn(days: Int) { val pace = 0.7f + g.towns.people() / 60f; for (p in mine) { var d = days * pace; while (p.stage < top(p) && d > 0f) { val need = Port.need[p.stage] - p.work; if (d >= need) { d -= need; up(p) } else { p.work += d; d = 0f } } } }
    fun places(o: MutableList<Game.Place>) { for (p in mine) o.add(Game.Place("${p.name} (${if (p.stage == 0) "a harbor, staked out" else p.title.lowercase()})", "⚓", p.cx, p.cz, 0xFF9AD8F0, Game.PlaceKind.CACHE)); if (ship.mark > 0 && ship.at == g.worlds.id && !sailing) o.add(Game.Place("${ship.name.replaceFirstChar { it.uppercase() }}, your ship", "⛵", ship.x, ship.z, 0xFFE8D8A0, Game.PlaceKind.BOAT)) }
    fun write(o: DataOutputStream) { o.writeInt(ship.mark); for (v in floatArrayOf(ship.x, ship.z, ship.yaw, ship.hull)) o.writeFloat(v); o.writeLong(ship.at); o.writeBoolean(sailing); val l = all.toList(); o.writeInt(l.size); for (p in l) { o.writeInt(p.id); o.writeLong(p.world); for (v in intArrayOf(p.x, p.z, p.ax, p.az, p.level, p.stage, p.laid)) o.writeInt(v); o.writeUTF(p.name); o.writeFloat(p.work) } }
    fun read(i: DataInputStream) { ship.mark = i.readInt().coerceIn(0, 3); ship.x = i.readFloat(); ship.z = i.readFloat(); ship.yaw = i.readFloat(); ship.hull = i.readFloat(); ship.at = i.readLong(); sailing = i.readBoolean() && ship.mark > 0; ship.here = sailing; all.clear(); repeat(i.readInt()) { val id = i.readInt(); val w = i.readLong(); val v = IntArray(7) { i.readInt() }; all.add(Port(id, w, v[0], v[1], v[2], v[3], v[4], i.readUTF()).also { it.stage = v[5]; it.laid = v[6]; it.work = i.readFloat() }) } }
    val shot: List<FloatArray> get() = shells.map { floatArrayOf(it.x, it.y, it.z) }
}
