package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Basin
import com.spyderrex.sigilwild.engine.SeaSpot
import com.spyderrex.sigilwild.engine.Under
import com.spyderrex.sigilwild.engine.WorldKind
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** The shapes things take when nothing has to stand up. */
enum class Body3 { FISH, RAY, JELLY, EEL, SQUID, SHARK, WHALE, DOLPHIN, TURTLE, CRAB, ANGLER, CHAIN, DRAGON, SERPENT, NAUTILUS, STAR, MERROW }

/** One kind of creature of the sea: how it's made, how deep it keeps, and what it thinks of you. */
class Fin(
    val id: Int, val name: String, val plan: Body3, val len: Float, val a: Long, val b: Long, val glow: Long, val lit: Float,
    val speed: Float, val hp: Int, val dmg: Int, val mood: Int, val from: Int, val to: Int, val herd: Int, val rare: Float, val about: String, val drops: List<Pair<Int, Int>>, val twist: Int = 0,
) {
    val giant get() = len >= 9f
    companion object { const val CALM = 0; const val SHY = 1; const val PROUD = 2; const val HUNTER = 3; const val PLAYFUL = 4; const val BOSS = 5 }
}

/** Everything that swims: what there is on each world, where it lives, and how it goes about. */
class SeaLife(private val g: Game) {
    private val r get() = g.rnd
    private var forWorld = Long.MIN_VALUE; private var list: List<Fin> = emptyList()
    /** What lives in this world's seas. */
    val here: List<Fin> get() { if (forWorld != g.worlds.id) { list = of(g); forWorld = g.worlds.id }; return list }
    private var spawnT = 2f; private var songT = 40f
    fun seen(f: Fin) = g.stat("fin_${g.worlds.id}_${f.id}") > 0
    val met get() = here.count { seen(it) }

    companion object {
        private val home = listOf(
            Fin(0, "Silverling", Body3.FISH, 0.5f, 0xC8D8E8, 0x7A9AB8, 0xFFFFFF, 0f, 3.2f, 6, 0, Fin.SHY, 2, 60, 14, 1f, "They move like one thing that hasn't made up its mind.", listOf(I.RAW_FISH to 2)),
            Fin(1, "Sunfin", Body3.FISH, 0.62f, 0xFFB030, 0xF06A2A, 0xFFFFFF, 0f, 2.6f, 6, 0, Fin.SHY, 3, 30, 8, 1f, "Bright as a dropped orange. Every reef has its own, and they don't visit.", listOf(I.RAW_FISH to 1)),
            Fin(2, "Violet Tang", Body3.FISH, 0.6f, 0x6A4AD8, 0xF0E050, 0xFFFFFF, 0f, 2.6f, 6, 0, Fin.SHY, 4, 34, 7, 0.8f, "Painted by somebody who had two pots of color left and used both.", listOf(I.RAW_FISH to 1)),
            Fin(3, "Tidefin", Body3.FISH, 1.7f, 0x4A6A8A, 0xD8E0E4, 0xFFFFFF, 0f, 6.5f, 22, 0, Fin.SHY, 8, 70, 3, 0.8f, "All muscle and appointments. It's never been late for anything.", listOf(I.RAW_FISH to 4)),
            Fin(4, "Veil Ray", Body3.RAY, 3.2f, 0x2A3448, 0xE4E8EC, 0xFFFFFF, 0f, 2.6f, 60, 0, Fin.CALM, 6, 70, 1, 0.8f, "It doesn't swim so much as remember how to fly.", listOf(I.LEATHER to 2)),
            Fin(5, "Old Turtle", Body3.TURTLE, 1.8f, 0x4A6A3A, 0xB8A060, 0xFFFFFF, 0f, 1.6f, 70, 0, Fin.CALM, 2, 40, 1, 0.6f, "Older than your town. Older than some mountains, if you ask it.", listOf(I.SHELL to 3)),
            Fin(6, "Brinkdolphin", Body3.DOLPHIN, 2.3f, 0x6A8298, 0xE8ECF0, 0xFFFFFF, 0f, 9f, 60, 0, Fin.PLAYFUL, 1, 40, 4, 0.55f, "It thinks your boat is a slow, sad sort of dolphin, and it's come to cheer it up.", listOf(I.RAW_FISH to 3)),
            Fin(7, "Kelp Dragon", Body3.DRAGON, 1.2f, 0x9AAA3A, 0xE0C850, 0xFFFFC0, 0.1f, 0.9f, 14, 0, Fin.SHY, 5, 34, 1, 0.6f, "Most of it is trying to be a leaf. The rest has a face.", listOf(I.KELP to 3)),
            Fin(8, "Bell Jelly", Body3.JELLY, 1.1f, 0xF0B8D8, 0xD87AB8, 0xFFE0F4, 0.35f, 0.5f, 10, 4, Fin.CALM, 3, 70, 4, 0.7f, "It has no heart, no brain and no plans, and it's been fine for five hundred million years.", listOf(I.GEL to 1)),
            Fin(9, "Razorfin", Body3.SHARK, 3.4f, 0x5A6A78, 0xD8DCE0, 0xFFFFFF, 0f, 6.2f, 90, 13, Fin.HUNTER, 8, 80, 1, 0.5f, "It goes round you once to see what you are, and once more to see what you're made of.", listOf(I.LEATHER to 3, I.TUSK to 2, I.RAW_FISH to 3)),
            Fin(10, "Ribbon Eel", Body3.EEL, 2.6f, 0x2A5AD0, 0xF0E060, 0xFFFFFF, 0f, 2.4f, 30, 8, Fin.PROUD, 4, 50, 1, 0.5f, "It lives in a hole and is very proud of the hole.", listOf(I.RAW_FISH to 2)),
            Fin(11, "Hearthback Whale", Body3.WHALE, 17f, 0x3A4A5C, 0xC8CCD0, 0xFFFFFF, 0f, 3.2f, 1600, 26, Fin.PROUD, 6, 90, 1, 0.3f, "As long as a street, and gentler than anybody who lives on one. It sings, and other whales a thousand miles off hum along.", emptyList()),
            Fin(12, "Moon Whale", Body3.WHALE, 21f, 0xE4E8EE, 0xB8C8E0, 0xD8F0FF, 0.22f, 3.6f, 2400, 30, Fin.PROUD, 10, 160, 1, 0.06f, "White all over. There may only be one. Sailors take their hats off.", emptyList()),
            Fin(13, "Lanternfish", Body3.FISH, 0.5f, 0x2A3A5A, 0x1A2438, 0x7AF0FF, 0.9f, 2.2f, 6, 0, Fin.SHY, 45, 300, 12, 1f, "Each one carries a small light, in case one of the others is lost.", listOf(I.RAW_FISH to 1, I.GEL to 1)),
            Fin(14, "Chandelier", Body3.CHAIN, 8f, 0x9AE8FF, 0xC88AF0, 0xE8FFFF, 0.85f, 0.6f, 40, 6, Fin.CALM, 50, 300, 1, 0.5f, "Not one animal but several hundred, holding hands.", listOf(I.GEL to 5)),
            Fin(15, "Cloakling", Body3.SQUID, 1.4f, 0x7A2430, 0xC04A4A, 0xFF9A7A, 0.4f, 3f, 24, 0, Fin.SHY, 55, 240, 2, 0.7f, "When it's frightened it turns itself inside out, and then it's embarrassed as well.", listOf(I.GEL to 2)),
            Fin(16, "Candlewife", Body3.ANGLER, 2.4f, 0x2A2228, 0x4A3A3A, 0xAAFFD0, 1f, 3.4f, 80, 15, Fin.HUNTER, 70, 300, 1, 0.6f, "She leaves a light on. It isn't for you. Well: it is.", listOf(I.GEL to 3, I.TUSK to 2)),
            Fin(17, "Long Swallow", Body3.EEL, 5.5f, 0x181820, 0x3A3448, 0xFF7AC0, 0.6f, 3.4f, 110, 14, Fin.HUNTER, 90, 300, 1, 0.4f, "It's mostly mouth. What isn't mouth is optimism.", listOf(I.GEL to 4, I.LEATHER to 2)),
            Fin(18, "Plate Crab", Body3.CRAB, 2.6f, 0xA8502A, 0xE0A070, 0xFFE0A0, 0.1f, 1.6f, 150, 16, Fin.PROUD, 30, 300, 1, 0.5f, "Walks sideways through its whole long life, and has never once bumped into anything.", listOf(I.SHELL to 5, I.RAW_FISH to 3)),
            Fin(19, "Nautilus Clock", Body3.NAUTILUS, 1.2f, 0xE8D0B0, 0xB05A30, 0xFFF0C8, 0.15f, 1f, 24, 0, Fin.CALM, 30, 160, 2, 0.6f, "It adds a room to its house every month and then moves into it.", listOf(I.SHELL to 2)),
            Fin(20, "Sleeper", Body3.SHARK, 7.5f, 0x3A3A44, 0x5A5A68, 0xFFFFFF, 0f, 2.6f, 340, 24, Fin.HUNTER, 100, 300, 1, 0.22f, "Blind, slow, four hundred years old, and still hungry.", listOf(I.LEATHER to 8, I.TUSK to 5, I.PEARL to 1)),
            Fin(21, "Brittle Star", Body3.STAR, 0.9f, 0xE0683A, 0xF0C060, 0xFFFFFF, 0f, 0.3f, 8, 0, Fin.CALM, 3, 300, 3, 0.6f, "Five arms, no middle to speak of, and a very fixed idea of where it's going.", listOf(I.SHELL to 1)),
            Fin(22, "The Old Arm", Body3.SQUID, 14f, 0x6A1A28, 0xA83A40, 0xFFB08A, 0.25f, 4.4f, 2600, 26, Fin.BOSS, 120, 300, 1, 0f, "Ships' logs mention it. The entries are short.", listOf(I.PEARL to 5, I.GEL to 12, I.AETHER to 8)),
            Fin(23, "The Underneath", Body3.SERPENT, 26f, 0x16323A, 0x4A8A7A, 0x7AFFE0, 0.5f, 5.4f, 4200, 32, Fin.BOSS, 130, 300, 1, 0f, "There's a story that the sea has a bottom. There's another story that the bottom has a head.", listOf(I.PEARL to 8, I.SCALE to 6, I.AETHER to 12)),
        )
        private fun hue(h0: Float, s: Float, v: Float): Long { val h = ((h0 % 1f) + 1f) % 1f; val i = (h * 6).toInt() % 6; val q = h * 6 - (h * 6).toInt(); val p = v * (1 - s); val a = v * (1 - s * q); val b = v * (1 - s * (1 - q)); val (x, y, z) = when (i) { 0 -> Triple(v, b, p); 1 -> Triple(a, v, p); 2 -> Triple(p, v, b); 3 -> Triple(p, a, v); 4 -> Triple(b, p, v); else -> Triple(v, p, a) }; return ((x * 255).toLong() shl 16) or ((y * 255).toLong() shl 8) or (z * 255).toLong() }
        private val adj = listOf("Glass", "Bell", "Velvet", "Lantern", "Thistle", "Slow", "Moon", "Ribbon", "Hush", "Copper", "Pepper", "Salt", "Paper", "Window", "Honey", "Winter", "Button", "Ink", "Candle", "Sorrow", "Feather", "Clock", "Marrow", "Opal")
        private val nouns = mapOf(Body3.FISH to listOf("fin", "darter", "scale", "minnow"), Body3.RAY to listOf("ray", "veil", "wing"), Body3.JELLY to listOf("jelly", "bell", "drifter"), Body3.EEL to listOf("eel", "lash", "ribbon"), Body3.SQUID to listOf("arm", "cloak", "squid"), Body3.SHARK to listOf("jaw", "reaver", "maw"), Body3.WHALE to listOf(" Whale", " Leviathan", " Giant", "back"), Body3.DOLPHIN to listOf("leaper", "runner"), Body3.TURTLE to listOf("shell", "turtle", "back"), Body3.CRAB to listOf("crab", "claw", "plate"), Body3.ANGLER to listOf("wife", "lurker", "lamp"), Body3.CHAIN to listOf(" Garland", " Chandelier", " Necklace"), Body3.DRAGON to listOf("dragon", "leaf"), Body3.SERPENT to listOf(" Serpent", " Wyrm"), Body3.NAUTILUS to listOf("horn", "spiral"), Body3.STAR to listOf("star", "wheel"), Body3.MERROW to listOf("folk"))
        private val odd = listOf("It turned to look at you, and then it turned again, with a different face.", "It hums. The note is a little different each time, as though it's asking.", "Nobody's named it yet. You could. It won't mind.", "It's following a trail that only it can see.", "It has clearly never been afraid of anything.", "There's something written along its side, in a very small hand.", "It keeps to the edge of your light, and politely doesn't blink.", "It opens like a door, and there's another one inside.", "Everything else down here makes room for it.", "When it passes, the water stays warm for a while.")

        fun of0(k: Int) = home[k]
        /** Worked out from the world itself, so it's the same whenever you come back. */
        fun of(g: Game): List<Fin> {
            val p = g.worlds.planet ?: return home; val q = Random(p.seed * 7907L + 5); val out = ArrayList<Fin>(); val base = q.nextFloat(); val used = HashSet<String>()
            fun f(a: Float, b: Float) = a + q.nextFloat() * (b - a)
            fun name(pl: Body3): String { repeat(20) { val n = adj[q.nextInt(adj.size)] + nouns[pl]!!.let { it[q.nextInt(it.size)] }; if (used.add(n)) return n }; return "Nameless" }
            fun put(plans: List<Body3>, len: Float, mood: Int, from: Int, to: Int, herd: Int, rare: Float, lit: Float, hp: Int, dmg: Int, speed: Float, drops: List<Pair<Int, Int>>) { val pl = plans[q.nextInt(plans.size)]; val h = base + f(-0.18f, 0.18f) + (if (q.nextFloat() < 0.3f) 0.5f else 0f)
                out += Fin(out.size, name(pl), pl, len, hue(h, f(0.35f, 0.8f), if (from > 60) f(0.2f, 0.45f) else f(0.55f, 0.95f)), hue(h + f(0.08f, 0.5f), f(0.3f, 0.8f), f(0.5f, 1f)), hue(base + q.nextFloat() * 0.5f, 0.35f, 1f), lit, speed, hp, dmg, mood, from, to, herd, rare, odd[q.nextInt(odd.size)], drops, 1 + q.nextInt(1000)) }
            val any = listOf(Body3.FISH, Body3.RAY, Body3.EEL, Body3.SQUID, Body3.NAUTILUS, Body3.DRAGON, Body3.JELLY); val dg = 1f + p.danger * 0.08f
            put(listOf(Body3.FISH, Body3.FISH, Body3.SQUID, Body3.DRAGON), f(0.4f, 0.8f), Fin.SHY, 2, 60, 12, 1f, f(0f, 0.5f), 6, 0, f(2f, 3.6f), listOf(I.RAW_FISH to 2))
            put(any, f(0.5f, 1f), Fin.SHY, 3, 50, 7, 0.9f, f(0f, 0.5f), 8, 0, f(1.5f, 3f), listOf(I.RAW_FISH to 1))
            put(listOf(Body3.JELLY, Body3.CHAIN, Body3.NAUTILUS), f(1f, 4f), Fin.CALM, 3, 120, 3, 0.8f, f(0.4f, 1f), 20, 5, f(0.4f, 0.9f), listOf(I.GEL to 2))
            put(listOf(Body3.RAY, Body3.TURTLE, Body3.DRAGON, Body3.NAUTILUS), f(2f, 5f), Fin.CALM, 5, 80, 2, 0.8f, f(0f, 0.4f), 80, 0, f(1.4f, 3f), listOf(I.LEATHER to 2, I.SHELL to 2))
            put(listOf(Body3.DOLPHIN, Body3.RAY, Body3.EEL), f(1.6f, 3f), Fin.PLAYFUL, 1, 50, 4, 0.6f, f(0f, 0.4f), 60, 0, 9f, listOf(I.RAW_FISH to 3))
            put(listOf(Body3.SHARK, Body3.EEL, Body3.SQUID, Body3.ANGLER), f(2.6f, 4.6f), Fin.HUNTER, 6, 90, 1, 0.55f, f(0f, 0.4f), (100 * dg).toInt(), (14 * dg).toInt(), f(4.5f, 6.5f), listOf(I.LEATHER to 3, I.TUSK to 2))
            put(listOf(Body3.WHALE, Body3.WHALE, Body3.RAY, Body3.TURTLE, Body3.JELLY, Body3.SERPENT), f(13f, 24f), Fin.PROUD, 8, 140, 1, 0.34f, f(0.05f, 0.6f), 2000, 28, f(2f, 3.6f), emptyList())
            put(listOf(Body3.FISH, Body3.JELLY, Body3.SQUID), f(0.45f, 0.9f), Fin.SHY, 45, 300, 11, 1f, 1f, 6, 0, f(1.6f, 2.8f), listOf(I.GEL to 1))
            put(listOf(Body3.CHAIN, Body3.JELLY, Body3.STAR), f(4f, 11f), Fin.CALM, 50, 300, 1, 0.6f, 0.9f, 60, 6, f(0.4f, 0.8f), listOf(I.GEL to 5))
            put(listOf(Body3.ANGLER, Body3.EEL, Body3.SHARK, Body3.SQUID), f(3f, 6f), Fin.HUNTER, 70, 300, 1, 0.6f, f(0.4f, 1f), (140 * dg).toInt(), (17 * dg).toInt(), f(3f, 4.4f), listOf(I.GEL to 3, I.TUSK to 3))
            put(listOf(Body3.CRAB, Body3.STAR, Body3.CRAB), f(2f, 4.5f), Fin.PROUD, 10, 300, 1, 0.5f, f(0f, 0.5f), (170 * dg).toInt(), (16 * dg).toInt(), f(1.2f, 2f), listOf(I.SHELL to 5))
            put(listOf(Body3.SERPENT, Body3.SQUID, Body3.SHARK, Body3.WHALE), f(18f, 30f), Fin.BOSS, 90, 300, 1, 0f, f(0.3f, 0.8f), (3600 * dg).toInt(), (30 * dg).toInt(), f(4f, 5.6f), listOf(I.PEARL to 7, I.SCALE to 6, I.STAR_METAL to 10))
            return out
        }
    }

    // ------------------------------------------------------------------ turning up
    fun make(f: Fin, x: Float, y: Float, z: Float): Mob {
        val t = if (f.mood == Fin.BOSS) MobType.DEEPKING else if (f.mood == Fin.HUNTER) MobType.SEAHUNTER else MobType.SEALIFE; val m = Mob(t, x, y, z, if (t.hostile) g.levelHere().coerceAtMost(6) else 0); m.fin = f; m.epithet = f.name
        m.halfW = max(0.3f, f.len * (if (f.plan == Body3.RAY) 0.34f else if (f.plan == Body3.WHALE) 0.2f else if (f.plan == Body3.SERPENT || f.plan == Body3.EEL || f.plan == Body3.CHAIN) 0.12f else 0.26f)); m.height = max(0.35f, f.len * (if (f.plan == Body3.CHAIN) 0.8f else if (f.plan == Body3.JELLY) 0.7f else 0.24f))
        m.maxHp = ((f.hp + (if (t.hostile) m.level * 12 else 0)) * (if (t.hostile) Difficulty.hp[g.difficulty] else 1f)).toInt().coerceAtLeast(1); m.hp = m.maxHp; m.yaw = r.nextFloat() * 6.283f; m.wanderYaw = m.yaw; m.homeX = x; m.homeZ = z; m.shoal = f.herd; m.onGround = false; return m
    }
    private fun wet(x: Float, y: Float, z: Float): Boolean { val b = g.world.get(floor(x).toInt(), floor(y).toInt(), floor(z).toInt()); return b >= 0 && B.wet[b] }

    fun step(dt: Float) {
        val s = g.sea; if (!s.near) { return }
        spawnT -= dt; if (spawnT > 0f) return; spawnT = 0.7f
        val p = g.player; val mine = g.mobs.filter { it.fin != null && !it.dead }; if (mine.size >= 17) return
        val a = (if (r.nextFloat() < 0.6f) g.camYaw + (r.nextFloat() - 0.5f) * 1.6f else r.nextFloat() * 6.283f); val far = s.sight + 3f + r.nextFloat() * 14f; val x = p.x + cos(a) * far; val z = p.z + sin(a) * far; val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (!g.world.ready(bx, bz)) return
        val top = s.top; val fl = g.world.surfaceY(bx, bz).coerceAtLeast(0); if (top - fl < 2.5f) return
        val y0 = if (s.under || p.y < top - 3f) p.y + (r.nextFloat() - 0.45f) * 26f else top - 2f - r.nextFloat() * r.nextFloat() * 22f; val y = y0.coerceIn(fl + 1.4f, top - 1f); if (!wet(x, y, z)) return
        val d = s.depth(y); val lake = s.basin?.kind == Basin.LAKE
        val here2 = here.filter { f -> f.rare > 0f && d >= f.from - 1 && d <= f.to && (!f.giant || top - fl > f.len * 0.75f && !lake) && !(lake && f.from > 40) && !(f.mood == Fin.HUNTER && (g.difficulty == 0 || lake && f.len > 3f)) && mine.count { it.fin === f } < (if (f.giant) 1 else if (f.mood == Fin.HUNTER) (if (g.difficulty >= 2) 2 else 1) else if (f.herd > 4) 3 else 2) }
        if (here2.isEmpty() || mine.count { it.fin!!.giant } >= 1 && r.nextFloat() < 0.5f && here2.all { it.giant }) return
        var w = here2.sumOf { it.rare.toDouble() }.toFloat() * r.nextFloat(); var f = here2.last(); for (q in here2) { w -= q.rare; if (w <= 0f) { f = q; break } }
        if (f.giant && mine.any { it.fin!!.giant }) return
        if (f.plan == Body3.CRAB || f.plan == Body3.STAR && !f.giant) { if (fl < 2 || abs(fl - p.y) > 34f) return; g.mobs.add(make(f, x, fl + 1f, z)); return }
        val n = if (f.mood == Fin.PLAYFUL) 2 + r.nextInt(2) else if (f.herd in 2..4) 1 + r.nextInt(f.herd) else 1
        repeat(n) { k -> val ox = x + (k % 2) * 2.2f; val oz = z + (k / 2) * 2.2f; if (wet(ox, y, oz)) g.mobs.add(make(f, ox, y, oz).also { it.shoal = if (f.herd > 4) f.herd - r.nextInt(4) else 1 }) }
    }

    // ------------------------------------------------------------------ getting about
    private fun turn(m: Mob, a: Float, k: Float) { var d = a - m.yaw; while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat(); m.yaw += d * min(1f, k); m.bank += ((d * 0.6f).coerceIn(-0.5f, 0.5f) - m.bank) * min(1f, k) }
    /** One step for one of them. Returns what it did to you. */
    fun swim(m: Mob, dt: Float): Int {
        val f = m.fin ?: return 0; val p = g.player; val s = g.sea; if (f.plan == Body3.MERROW) { s.idle(m, dt); return 0 }; if (m.dead) { m.deathT += dt * (if (f.giant) 0.25f else 0.7f); m.y -= dt * 0.8f; return 0 }
        m.hurt -= dt; m.attackAnim = (m.attackAnim - dt * 2f).coerceAtLeast(0f); m.skillA -= dt; m.skillB -= dt; m.attackCd -= dt; m.slowT -= dt; m.hoverPhase += dt; m.wanderT -= dt; m.flee -= dt; m.inWater = true
        val tx = p.x; val ty = p.y + (if (s.diving) 0.2f else 0.8f); val tz = p.z; val dx = tx - m.x; val dy = ty - m.y; val dz = tz - m.z; val d = sqrt(dx * dx + dy * dy + dz * dz) + 0.01f; val reach = m.halfW + (if (s.diving) 1.9f else 0.9f)
        if (!seen(f) && d < s.sight * 0.72f + m.halfW) meet(f, m)
        if (f.plan == Body3.CRAB || f.plan == Body3.STAR && !f.giant) return walk(m, f, d, dt, reach)
        val inIt = p.inWater || s.diving || s.near && f.mood == Fin.PLAYFUL; var hit = 0
        // hurt something proud and it minds; hurt anything else and it's off
        if (m.hurt > 0f && !m.aggro) { if (f.mood == Fin.PROUD) { m.aggro = true; m.dashT = 14f; m.flee = 0f } else if (f.mood != Fin.HUNTER && f.mood != Fin.BOSS) m.flee = 7f }
        if ((f.mood == Fin.HUNTER || f.mood == Fin.BOSS) && g.difficulty > 0 && !g.dead) { val eye = if (f.mood == Fin.BOSS) 40f else if (s.quiet) 11f else 19f; if (!m.aggro && inIt && d < eye && s.safeT <= 0f) { m.aggro = true; if (f.mood == Fin.BOSS) { g.sound(Sfx.ROAR_BIG, m.x, m.z, 0.5f); g.shake = 0.5f; g.say("${f.name} turns, and keeps on turning, and comes.") } else g.pop(m.x, m.y + m.height + 0.4f, m.z, "!", 0xFFFFE0A0.toInt()) }; if (m.aggro && (d > eye * 2.2f || !inIt && !g.sea.sailing)) m.aggro = false }
        if (f.mood == Fin.PROUD && m.aggro) { m.dashT -= dt; if (m.dashT <= 0f || d > 60f) m.aggro = false }
        var gx: Float; var gy: Float; var gz: Float; var v = f.speed * 0.45f
        if (m.aggro && inIt) {
            // round and round, and then straight in
            if (m.act == 1) { gx = tx; gy = ty; gz = tz; v = f.speed * 1.55f; m.tele -= dt; if (d < reach) { if (m.attackCd <= 0f) { m.attackCd = 1.5f; m.attackAnim = 1f; hit = f.dmg }; m.act = 0; m.skillA = (if (f.mood == Fin.BOSS) 2.6f else 3.6f) + r.nextFloat() * 1.5f; m.orbit = m.yaw + (r.nextFloat() - 0.5f) } else if (m.tele <= 0f) { m.act = 0; m.skillA = 2.2f } }
            else if (m.act == 2) { m.tele -= dt; gx = m.x; gy = m.y; gz = m.z; v = 0.4f; turn(m, atan2(dz, dx), dt * 7f); if (r.nextFloat() < dt * 14f) g.sea.bubble(m.x, m.y + 0.5f, m.z, 1); if (m.tele <= 0f) { m.act = 1; m.tele = 2.2f; g.sound(Sfx.SWING, m.x, m.z, 0.5f) } }
            else { m.orbit += dt * f.speed / (7f + m.halfW * 2.2f) * (if (m.id % 2 == 0) 1f else -1f); val R = 7f + m.halfW * 2.2f; gx = tx + cos(m.orbit) * R; gz = tz + sin(m.orbit) * R; gy = ty + sin(m.hoverPhase * 0.6f) * 2.4f; v = f.speed
                if (m.skillA <= 0f && d < R * 1.9f) { m.act = 2; m.tele = if (f.mood == Fin.BOSS) 0.85f else 0.6f }
                if (f.mood == Fin.BOSS && m.skillB <= 0f && d < 26f) { m.skillB = 8f; if (f.plan == Body3.SQUID) { s.inky(); g.say("Everything goes black. It's ink.") } else if (d < 15f) { hit = max(hit, f.dmg / 2); g.shake = 0.6f; for (k in 0 until 26) { val a = k * 0.2417f; g.particles.add(Particle(m.x + cos(a) * 2f, m.y, m.z + sin(a) * 2f, cos(a) * 11f, 0.3f, sin(a) * 11f, 0.8f, 0xFFBFEFFF.toInt(), 0.16f, 0f, true)) }; g.sound(Sfx.BOOM, m.x, m.z, 0.6f); s.shove(dx / d * 9f, dy / d * 6f, dz / d * 9f) } } }
        } else if (m.flee > 0f || f.mood == Fin.SHY && d < (if (s.quiet) 2.6f else 5f)) { if (m.flee < 0f) m.flee = 1.4f; gx = m.x - dx; gy = m.y - dy * 0.5f; gz = m.z - dz; v = f.speed * 1.5f }
        else if (f.mood == Fin.PLAYFUL && s.near && d < 46f) { val sp = s.pace; val lead = 3.4f + (m.id % 3) * 1.6f; val side = (if (m.id % 2 == 0) 1f else -1f) * (3f + (m.id % 3) * 1.4f); val c = cos(s.heading); val n = sin(s.heading); gx = tx + c * lead - n * side; gz = tz + n * lead + c * side; val up = if (sin(m.hoverPhase * 0.9f + m.id) > 0.82f) 3f else -1.2f; gy = if (s.under || p.y < s.top - 5f) ty + sin(m.hoverPhase + m.id) * 1.6f else s.top + up; v = max(f.speed * 0.5f, sp * 1.15f + 1.2f) }
        else { if (m.wanderT <= 0f) { m.wanderT = 3f + r.nextFloat() * 6f; m.wanderYaw = m.yaw + (r.nextFloat() - 0.5f) * (if (f.giant) 0.7f else 2.2f); m.goalR = (r.nextFloat() - 0.5f) * (if (f.giant) 6f else 9f); if (f.giant && r.nextFloat() < 0.35f && s.basin?.kind != Basin.LAKE) m.goalR = 9f }
            gx = m.x + cos(m.wanderYaw) * 9f; gz = m.z + sin(m.wanderYaw) * 9f; gy = m.y + m.goalR * 0.4f; if (f.giant && g.dist2(m.x, m.z, p.x, p.z) > 55f * 55f) { gx = p.x; gz = p.z } }
        // it stays in the water, off the floor and out of the rock
        val L = max(m.halfW, 0.5f); val hx = cos(m.yaw); val hz = sin(m.yaw); if (!wet(m.x + hx * (L + 1.6f), m.y + m.height * 0.4f, m.z + hz * (L + 1.6f))) { m.wanderYaw += 2.4f * dt * (if (m.id % 2 == 0) 3f else -3f); m.wanderT = 1.5f; gx = m.x + cos(m.wanderYaw) * 6f; gz = m.z + sin(m.wanderYaw) * 6f; if (m.act == 0 && !m.aggro) v *= 0.6f; gy = max(gy, m.y + 1.5f) }
        val fl = g.world.surfaceY(floor(m.x).toInt(), floor(m.z).toInt()); val roof = s.top - (if (f.mood == Fin.PLAYFUL && !m.aggro) -2.6f else if (f.giant) 0.6f else 0.8f) - m.height * 0.7f
        val d0 = s.depth(m.y); if (!m.aggro && f.mood != Fin.PLAYFUL) { if (d0 < f.from) gy = min(gy, m.y - 1.4f) else if (d0 > f.to) gy = max(gy, m.y + 1.4f) }
        gy = min(gy, roof); if (fl >= 0) gy = max(gy, fl + 1.5f + m.height * 0.3f)
        val ex = gx - m.x; val ey = gy - m.y; val ez = gz - m.z; val l = sqrt(ex * ex + ey * ey + ez * ez).coerceAtLeast(0.01f); if (m.slowT > 0f) v *= 0.45f; val slow = if (l < 1.4f) l / 1.4f else 1f
        turn(m, atan2(ez, ex), dt * (if (f.giant) 0.9f else if (m.act == 1) 5f else 3.2f)); val along = (if (f.plan == Body3.JELLY || f.plan == Body3.CHAIN || f.plan == Body3.NAUTILUS) 1f else max(0.25f, cos(atan2(ez, ex) - m.yaw)))
        val k = min(1f, dt * (if (f.giant) 0.8f else 2.6f)); val hs = v * slow * along * (if (f.plan == Body3.JELLY) 0.5f else 1f); m.vx += (cos(m.yaw) * hs - m.vx) * k; m.vz += (sin(m.yaw) * hs - m.vz) * k
        val air = m.y > s.top - 0.2f && !s.under; if (air) m.vy -= 14f * dt else m.vy += ((ey / l * v * (if (f.giant) 0.7f else 1f)) - m.vy) * min(1f, dt * (if (f.mood == Fin.PLAYFUL) 5f else 1.8f))
        val nx = m.x + m.vx * dt; val ny = m.y + m.vy * dt; val nz = m.z + m.vz * dt; val mid = m.height * 0.4f
        fun ok(x: Float, y: Float, z: Float) = wet(x, y + mid, z) || y + mid > s.top - 0.3f && !s.under && y < s.top + 4f
        if (ok(nx, m.y, m.z)) m.x = nx else m.vx *= -0.3f; if (ok(m.x, m.y, nz)) m.z = nz else m.vz *= -0.3f; if (ny > 0.4f && ok(m.x, ny, m.z)) m.y = ny else m.vy *= -0.2f
        val pace = sqrt(m.vx * m.vx + m.vz * m.vz + m.vy * m.vy); m.walkPhase += dt * (1.6f + pace * 6f / max(0.6f, sqrt(f.len))); m.onGround = false
        if (air && !m.wasWet) { m.wasWet = true; g.sea.splash(m.x, m.z, min(3f, f.len * 0.5f)) } else if (!air) m.wasWet = false
        // whales come up for air, and everybody knows about it
        if (f.plan == Body3.WHALE) { if (!s.under && m.y + m.height > s.top - 1.2f && m.skillB <= 0f) { m.skillB = 9f + r.nextFloat() * 8f; g.sound(Sfx.STEAM, m.x, m.z, 0.6f); for (q in 0 until 26) g.particles.add(Particle(m.x + cos(m.yaw) * f.len * 0.3f, s.top + 0.2f, m.z + sin(m.yaw) * f.len * 0.3f, r.nextFloat() * 1.6f - 0.8f, 6f + r.nextFloat() * 5f, r.nextFloat() * 1.6f - 0.8f, 1.5f, 0xFFE4F2FA.toInt(), 0.16f, 7f)) }
            m.allyCd -= dt; if (m.allyCd <= 0f) { m.allyCd = 22f + r.nextFloat() * 24f; if (d < 70f) g.sound(Sfx.WHALE, m.x, m.z, if (f.len > 19f) 0.8f else 1f) } }
        // a sting, if you blunder into it
        if (f.dmg > 0 && (f.plan == Body3.JELLY || f.plan == Body3.CHAIN) && p.inWater && !s.diving && d < reach && m.attackCd <= 0f) { m.attackCd = 1.4f; hit = f.dmg }
        return hit
    }
    /** Along the bottom, on however many legs. */
    private fun walk(m: Mob, f: Fin, d: Float, dt: Float, reach: Float): Int {
        val p = g.player; val s = g.sea; if (m.hurt > 0f && f.mood == Fin.PROUD) m.aggro = true; if (m.aggro && d > 26f) m.aggro = false
        val want = if (m.aggro && (p.inWater || s.diving)) atan2(p.z - m.z, p.x - m.x) else { if (m.wanderT <= 0f) { m.wanderT = 2f + r.nextFloat() * 5f; m.wanderYaw = r.nextFloat() * 6.283f }; m.wanderYaw }; val v = f.speed * (if (m.aggro) 1.3f else 0.35f); m.yaw = want + (if (f.plan == Body3.CRAB) 1.57f else 0f)
        val nx = m.x + cos(want) * v * dt; val nz = m.z + sin(want) * v * dt; val h = g.world.surfaceY(floor(nx).toInt(), floor(nz).toInt()); if (abs(h + 1f - m.y) < 2.2f && h > 0 && wet(nx, h + 1.4f, nz)) { m.x = nx; m.z = nz } else m.wanderT = 0f
        val fl = g.world.surfaceY(floor(m.x).toInt(), floor(m.z).toInt()) + 1f; m.y += (fl - m.y) * min(1f, dt * 6f); m.walkPhase += dt * v * 5f; m.vx = 0f; m.vz = 0f; m.vy = 0f; m.onGround = true
        if (m.aggro && d < reach + 0.8f && m.attackCd <= 0f) { m.attackCd = 1.6f; m.attackAnim = 1f; return f.dmg }; return 0
    }

    private fun meet(f: Fin, m: Mob) {
        g.stats["fin_${g.worlds.id}_${f.id}"] = 1; g.bump("fins"); g.gainXp(if (f.giant) 30 else 6); g.pop(m.x, m.y + m.height + 0.5f, m.z, f.name, 0xFFBFF4FF.toInt()); g.say("New to you: the ${f.name.trim()}."); if (f.giant) g.sound(if (f.plan == Body3.WHALE) Sfx.WHALE else Sfx.CHIME, pitch = 0.8f)
        g.tip("fins", "You've met something that lives in the sea. Everything you meet goes into the Sea page in your Journal, with a word or two about it. Every world's seas have their own.")
    }
    fun caught(m: Mob) {
        val f = m.fin ?: return; if (f.herd > 4 && m.shoal > 3) { m.shoal -= 3; m.hp = m.maxHp; m.dead = false; m.flee = 6f }
        for ((id, n) in f.drops) { val k = if (n <= 2) n else max(1, n - r.nextInt(n / 2 + 1)); g.give(id, k) }
        if (f.plan == Body3.FISH || f.plan == Body3.EEL) g.bump("fish"); g.gainXp(if (f.mood == Fin.BOSS) 160 else if (f.giant) 20 else if (f.mood == Fin.HUNTER) 12 else 2)
        if (f.mood == Fin.BOSS) { if (g.stat("sea_boss") < 3 || g.rnd.nextFloat() < 0.4f) g.arcana.find(Where.SEA, "It had been lying on it for longer than there've been boats.") else g.arcana.rune("It was among the stones, where it slept."); g.bump("boss"); g.bump("sea_boss"); g.sound(Sfx.VICTORY); g.shake = 0.6f; g.say("${f.name} sinks, a coil at a time, and the dark lets go of it."); g.kin.tell("${f.name} is dead. They're singing about it in the harbor already.") }
        else if (f.plan == Body3.WHALE) { g.say("The singing stops. For a long way round, nothing down here will look at you."); g.stats["whales_killed"] = g.stat("whales_killed") + 1 }
    }
}
