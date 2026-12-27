package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.RayHit
import com.spyderrex.sigilwild.engine.Raycast
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** What spells have left on something: how long each has to run. */
class Hex {
    var chill = 0; var chillT = 0f; var frozen = 0f; var shock = 0f; var sap = 0f; var sapD = 0f; var bright = 0f; var curse = 0f; var curseD = 0f; var fray = 0f
    var fear = 0f; var kin = 0f; var hare = 0f; var held = 0f; var reel = 0f; var lift = 0f; var acc = 0f; var kinCd = 0f; var numb = 0f
    val any get() = chillT > 0f || frozen > 0f || shock > 0f || sap > 0f || bright > 0f || curse > 0f || fray > 0f || fear > 0f || kin > 0f || hare > 0f || held > 0f || reel > 0f || lift > 0f || numb > 0f
}
/** One casting of a spell: how strong, how wide, how long, and what's been set into it. */
class Cast(val s: Sigil, val rank: Int, val might: Float, val wide: Float, val long: Float, val runes: Int, val echo: Boolean) { fun has(r: Rune) = runes and (1 shl r.ordinal) != 0; fun but(k: Float) = Cast(s, rank, might * k, wide, long, runes, true) }
/** What a flying spell does when it gets there. */
class Flight(val c: Cast, val kind: Int, val dmg: Float, var seek: Mob? = null) { val met = HashSet<Int>(); companion object { const val HIT = 0; const val BURST = 1; const val THROUGH = 2; const val LEAP = 3 } }
/** Something a spell has left on the ground, or in the air, or going along with you. */
class Zone(val kind: Int, var x: Float, var y: Float, var z: Float, val r: Float, var life: Float, val dmg: Float, val c: Cast?, var vx: Float = 0f, var vz: Float = 0f) {
    val full = life; var t = 0f; var tick = 0f; var done = false; val met = HashSet<Int>(); var by = 0f
    companion object { const val WALL = 0; const val HAIL = 1; const val WINTER = 2; const val BRIAR = 3; const val GROVE = 4; const val PLAGUE = 5; const val MAW = 6; const val WHIRL = 7; const val BEACON = 8; const val COMET = 9; const val SPIKES = 10; const val ROCK = 11; const val PILLAR = 12; const val RING = 13; const val QUAKE = 14 }
}
/** Lightning, daylight, and other things that are only there for a moment. */
class Streak(val x0: Float, val y0: Float, val z0: Float, val x1: Float, val y1: Float, val z1: Float, val color: Long, val w: Float, val jag: Boolean, var life: Float) { val full = life; val seed = (Math.random() * 1000).toInt() }
/** Something you've called. It fights for you for a while, and then it goes back. */
class Spirit(val kind: Int, x: Float, y: Float, z: Float, var life: Float, val dmg: Float, val c: Cast) : Body(x, y, z, 0.35f, 1.2f) {
    var hp = 1f; var cd = 0.6f; var swing = 0f; var phase = 0f; var foe: Mob? = null; val full = life; var stuck = 0f; val id = next++
    companion object { private var next = 1; const val LIZARD = 0; const val BEAR = 1; const val GOLEM = 2; const val WOLF = 3; const val KNIGHT = 4; const val TWIN = 5; const val BONES = 6; const val MIRROR = 7 }
    val far get() = kind == LIZARD || kind == TWIN
    /** Foes go for these before they go for you. */
    val loud get() = kind == BEAR || kind == GOLEM || kind == MIRROR
}

/**
 * Magic: seventy-two sigils in eight schools. Each gets better the more it's cast. Runes change how a spell behaves. What one spell leaves
 * behind, another can set off. And every sigil you learn gives you a thread, to tie into the Loom.
 */
class Arcana(private val g: Game) {
    companion object {
        const val SLOTS = 8; const val TOP = 10
        const val HASTE = 0; const val STONE = 1; const val HOAR = 2; const val VEIL = 3; const val WINGS = 4; const val AEGIS = 5; const val PHOENIX = 6; const val BRAND = 7; const val WILD = 8; const val HALO = 9; const val SUN = 10; const val CROWN = 11; const val ECLIPSE = 12; const val STILL = 13; const val SLOW = 14; const val WIND = 15; const val FEATHER = 16
        val NAMES = listOf("Quick", "Stoneskin", "Frost armor", "Unseen", "Skywalk", "Aegis", "Second Morning", "Burning blade", "Wildheart", "Halo", "Little Sun", "Storm Crown", "Eclipse", "The Long Quiet", "Slow time", "", "")
        val HUES = longArrayOf(0xFFB8F0E0, 0xFFC8B8A0, 0xFFCFF4FF, 0xFF9A8AC8, 0xFFE0F8FF, 0xFFF8F0D0, 0xFFFF7A4A, 0xFFFFB04A, 0xFF6AE070, 0xFFFFF0B0, 0xFFFFE070, 0xFFFFF060, 0xFF9A70E0, 0xFFD8F0FF, 0xFFC8A0F0, 0, 0)
        fun need(rank: Int) = 6 + rank * 6
        private val UNRAVELED = setOf(MobType.HOLLOW, MobType.CRAWLER, MobType.SHADE, MobType.HOLLOW_KING, MobType.BONEGUARD, MobType.BONE_MATRIARCH, MobType.HEXER)
    }
    private val r get() = g.rnd; private val p get() = g.player; private val n = Sigil.all.size
    /** How much each has been cast since it last got better; which runes are set in it (bits); which you know; and what's tied into the Loom. */
    val used = IntArray(n); val set = IntArray(n); @Volatile var runes = 0; val nodes = IntArray(School.entries.size)
    /** Eight spells to hand: the first is on the big button, the next two on the small ones, and the rest on the wheel. */
    val slots = IntArray(SLOTS) { -1 }
    private val cds = FloatArray(n); private var gcd = 0f
    val buffs = FloatArray(17); private val amt = FloatArray(17); private val runT = FloatArray(17)
    val zones = CopyOnWriteArrayList<Zone>(); val spirits = CopyOnWriteArrayList<Spirit>(); val streaks = CopyOnWriteArrayList<Streak>()
    private val later = ArrayList<Pair<Float, () -> Unit>>(); private var clock = 0f
    private val past = java.util.ArrayDeque<FloatArray>(); private var pastT = 0f
    private val fallen = java.util.ArrayDeque<FloatArray>()
    private var knot: FloatArray? = null; private var knotW = 0L
    private var wells = 0f; private var hush = false
    /** Somebody's changed something, and the pages should be drawn again. */
    @Volatile var stamp = 0

    // ------------------------------------------------------------------ what you know
    fun rank(s: Sigil) = g.ranks[s.ordinal]
    fun knows(s: Sigil) = rank(s) > 0
    val known get() = g.ranks.count { it > 0 }
    fun has(ru: Rune) = runes and (1 shl ru.ordinal) != 0
    fun node(s: School, i: Int) = nodes[s.ordinal] and (1 shl i) != 0
    fun holes(s: Sigil) = when { rank(s) >= 8 -> 3; rank(s) >= 5 -> 2; rank(s) >= 2 -> 1; else -> 0 }
    fun inset(s: Sigil) = Rune.entries.filter { set[s.ordinal] and (1 shl it.ordinal) != 0 }
    fun fit(s: Sigil, ru: Rune) {
        val b = 1 shl ru.ordinal; if (set[s.ordinal] and b != 0) { set[s.ordinal] = set[s.ordinal] and b.inv(); g.sound(Sfx.CLICK) }
        else if (!has(ru) || !ru.fits(s)) return else if (inset(s).size >= holes(s)) { g.say(if (holes(s) == 0) "${s.title} has nowhere to set a rune yet. It will at rank 2." else "Every setting in ${s.title} is full. Take one out first."); return }
        else { set[s.ordinal] = set[s.ordinal] or b; g.sound(Sfx.CHIME, pitch = 1.3f); g.bump("runes_set") }; stamp++; g.saveRequested = true
    }
    /** Threads: one for every sigil, one for every two ranks past the first, one for every three levels. */
    val threads get() = known + g.ranks.sumOf { max(0, it - 1) } / 2 + g.level / 3
    val spent get() = School.entries.sumOf { s -> (0..4).sumOf { if (node(s, it)) School.COST[it] else 0 } }
    fun can(s: School, i: Int) = !node(s, i) && (i == 0 || node(s, i - 1)) && threads - spent >= School.COST[i]
    fun tie(s: School, i: Int) {
        if (node(s, i)) { nodes[s.ordinal] = nodes[s.ordinal] and ((1 shl i) - 1); g.sound(Sfx.CLICK) } else if (can(s, i)) { nodes[s.ordinal] = nodes[s.ordinal] or (1 shl i); g.sound(Sfx.LEVEL, pitch = 1.3f); g.bump("loom_ties") } else return
        stamp++; g.saveRequested = true
    }
    /** Puts a spell on a button. If it's on one already, the two change places. */
    fun place(s: Sigil, at: Int) { if (!knows(s) || at !in 0 until SLOTS) return; val was = slots.indexOf(s.ordinal); val o = slots[at]; if (was >= 0) slots[was] = o; slots[at] = s.ordinal; if (slots[0] < 0) { val k = slots.indexOfFirst { it >= 0 }; slots[0] = slots[k]; slots[k] = -1 }; g.spell = slots[0]; stamp++; g.saveRequested = true }
    fun turn(by: Int) { val l = slots.indices.filter { slots[it] >= 0 }; if (l.size < 2) return; if (by > 0) { val f = slots[l[0]]; for (k in 0 until l.size - 1) slots[l[k]] = slots[l[k + 1]]; slots[l.last()] = f } else { val f = slots[l.last()]; for (k in l.size - 1 downTo 1) slots[l[k]] = slots[l[k - 1]]; slots[l[0]] = f }; g.spell = slots[0]; g.sound(Sfx.CLICK); stamp++ }
    fun ready(s: Sigil) = (1f - cds[s.ordinal] / s.cooldown).coerceIn(0f, 1f)

    // ------------------------------------------------------------------ finding them
    /** Which this could give you, best first: what's kept here, then anything not too grand. */
    private fun pool(w: Where, top: Int): List<Sigil> { val u = Sigil.all.filter { !knows(it) }; return u.filter { it.where == w && it.tier <= top }.ifEmpty { u.filter { it.where == w } }.ifEmpty { u.filter { it.where == Where.ALTAR || it.tier <= 2 } }.ifEmpty { u.filter { it.tier <= top } } }
    private val waiting = java.util.ArrayDeque<Dialog>(); private var calmT = 0f
    fun learn(s: Sigil, from: String = "") {
        if (knows(s)) { deepen(s, 1); return }; g.ranks[s.ordinal] = 1; g.bump("sigils"); if (!s.first) g.bump("lost_sigils"); val k = slots.indexOf(-1); if (g.spell < 0) { slots[0] = s.ordinal; g.spell = s.ordinal } else if (k >= 0) slots[k] = s.ordinal
        stamp++; g.gainXp(10 + s.tier * 6); g.saveRequested = true; g.kin.tell("You know the sigil of ${s.title}.")
        waiting += Dialog("The Sigil of ${s.title}", (if (from.isEmpty()) "" else "$from\n\n") + "${s.spell}. ${s.desc}\n\n${s.school.title}: ${s.school.says}\n\n(${s.cost} will. ${if (k in 1..2) "It's on one of the small buttons beside Cast." else if (k > 2) "It's on your spell wheel: press and hold Cast." else "It's in your Spellbook."} It gets better the more you cast it.)", listOf("Use it now" to { z: Game -> z.dialog = null; z.arcana.place(s, 0) }, "Good" to { z: Game -> z.dialog = null }), s.color)
        if (known == 10) waiting += Dialog("More than nine", "You'd thought there were nine. Everybody thought there were nine: the Weavers carved nine, and stopped.\n\nBut the Loom didn't stop. Everything it's dreamed since has left a mark somewhere: on altars, in the keeping of guardians, at the bottom of the sea, under other suns. There are sixty-three of them, as far as anybody can tell. Nobody carved them. They're nobody's. They might as well be yours.\n\n(Your Spellbook shows them all, and says where each is waiting. Each one you learn gives you a thread to tie into the Loom, on the page called The Loom.)", listOf("Sixty-three" to { z: Game -> z.dialog = null }), 0xFFD8B0FF)
    }
    fun deepen(s: Sigil, by: Int) { val was = holes(s); if (!knows(s)) return; if (rank(s) >= TOP && s.ordinal >= Sigil.FIRST) { g.give(I.AETHER, 2); return }; g.ranks[s.ordinal] += by; used[s.ordinal] = 0; stamp++; g.sound(Sfx.LEVEL, pitch = 1.2f); g.say("${s.title} is rank ${rank(s)} now." + (if (holes(s) > was) " There's a place in it for ${if (holes(s) == 1) "a" else "another"} rune: open your Spellbook." else "")); if (holes(s) > was && runes != 0) g.tip("holes", "A sigil with a place for a rune can be changed. Open Spells, tap the sigil, and set a rune in it."); g.saveRequested = true }
    fun rune(from: String = "") {
        val l = Rune.entries.filter { !has(it) }; if (l.isEmpty()) { g.give(I.AETHER, 3); g.give(I.GLIMMER, 4); return }; val q = l.random(r); runes = runes or (1 shl q.ordinal); g.bump("runes"); stamp++; g.saveRequested = true; g.sound(Sfx.CHIME, pitch = 0.8f)
        waiting += Dialog("The rune of ${q.title}", (if (from.isEmpty()) "" else "$from\n\n") + "${q.icon}  ${q.desc}\n\n(A rune changes how a spell behaves. Open your Spellbook, tap a sigil of rank 2 or better, and set it there. Once you have a rune, you can use it in as many sigils as you like, and take it out whenever you like.)", listOf("Good" to { z: Game -> z.dialog = null }), q.color)
    }
    /** Something has given up what it was keeping. */
    fun find(w: Where, from: String, top: Int = 5) { val l = pool(w, top); if (l.isEmpty()) { rune(from); return }; learn(l.random(r), from) }
    /** An altar shows you three, and you take one. */
    fun altar(deep: Int) {
        val u = Sigil.all.filter { !knows(it) }; val l = (u.filter { it.where == Where.ALTAR && it.tier <= 1 + deep }.shuffled(r) + u.filter { it.where == Where.ALTAR }.shuffled(r) + u.filter { it.tier <= 3 && it.where != Where.ALTAR }.shuffled(r)).distinct().take(3)
        val o = ArrayList<Pair<String, (Game) -> Unit>>(); for (s in l) o += "${s.title} (${s.school.title}): ${s.spell}. ${s.desc}" to { z: Game -> z.dialog = null; z.arcana.learn(s) }
        val b = slots.filter { it >= 0 }.map { Sigil.all[it] }.filter { rank(it) < TOP }.sortedByDescending { rank(it) }.firstOrNull(); if (b != null) o += "None of them. Make ${b.title} stronger (rank ${rank(b)} to ${rank(b) + 1})" to { z: Game -> z.dialog = null; z.arcana.deepen(b, 1) }
        if (o.isEmpty()) { rune(); return }
        g.dialog = Dialog(if (l.size > 1) "The altar shows you ${if (l.size == 3) "three" else "two"}" else "The altar", (if (l.isEmpty()) "It has nothing left to show you that you don't know." else "They hang over the stone, turning. You can only take one. The rest will turn up on some other altar.") + "\n\n(Your Spellbook shows every sigil there is, and where each one is waiting.)", o, 0xFFD8B0FF, must = true)
        if (r.nextFloat() < 0.35f) later += (clock + 0.5f) to { rune("There was something else, in a crack in the altar.") }
    }
    /** What a Mystic in one of your towns can show you today. */
    fun lesson(): Pair<Sigil, List<Pair<Int, Int>>>? { val l = Sigil.all.filter { !knows(it) && (it.where == Where.MYSTIC || known >= 24 && it.where == Where.ALTAR && it.tier <= 2) }.sortedWith(compareBy({ if (it.where == Where.MYSTIC) 0 else 1 }, { it.tier }, { it.ordinal })); val s = l.firstOrNull() ?: return null; return s to listOf(I.GLIMMER to 4 + s.tier * 2, I.AETHER to 1 + s.tier) }
    fun teach(who: String) {
        val (s, c) = lesson() ?: return; val ok = c.all { g.craftHave(it.first) >= it.second }
        g.dialog = Dialog("What $who can teach you", "${s.spell}. ${s.desc}\n\n${s.school.title}: ${s.school.says}\n\n(For the lesson: ${c.joinToString(", ") { "${it.second} ${I.name(it.first)} (you have ${g.craftHave(it.first)})" }}.)", listOf((if (ok) "Teach me ${s.title}" else "✗ Teach me ${s.title}") to { z: Game -> if (ok) { for ((i, k) in c) z.takeForCraft(i, k); z.dialog = null; learn(s, "$who draws it in the air, and then again in your palm, and the second time it stays.") } else z.say("Bring what's needed for the lesson, and come back.") }, "Another day" to { z: Game -> z.dialog = null }), s.color)
    }
    /** For a game that was well under way before there were more than nine: what you'd have been given along the way. */
    fun makeUp() {
        fun st(k: String) = g.stat(k)
        val l = ArrayList<Pair<Where, Int>>(); l += Where.CATACOMB to min(2, st("kill_HOLLOW_KING") + st("kill_BONE_MATRIARCH") + st("kill_THORN_MOTHER")); l += Where.BEAST to min(1, st("beasts")); l += Where.WORLD to min(2, st("heart")); l += Where.PEOPLE to min(1, st("alliances") + st("star_allies")); l += Where.SHEAR to min(2, st("worlds_freed")); l += Where.SEA to min(1, st("sea_boss")); l += Where.RIDDLE to min(1, g.wits.rank / 2); l += Where.ALTAR to min(3, max(0, g.solved.size - 9))
        val got = ArrayList<Sigil>(); for ((w, k) in l) repeat(k) { if (got.size < 8) { val s = pool(w, 3).filter { it !in got }.randomOrNull(r); if (s != null) got += s } }
        for (i in 0 until n) if (g.ranks[i] > 0) { if (g.spell < 0) g.spell = i }; if (g.spell >= 0) slots[0] = g.spell; for (i in 0 until Sigil.FIRST) if (g.ranks[i] > 0 && i != g.spell) { val k = slots.indexOf(-1); if (k >= 0) slots[k] = i }
        if (known == 0 && got.isEmpty()) return
        for (s in got) { g.ranks[s.ordinal] = 1; g.bump("lost_sigils") }; if (got.isNotEmpty()) { for ((k, s) in got.sortedByDescending { it.tier }.withIndex()) if (k < 4) { val at = slots.size - 1 - k; slots[at] = s.ordinal } }
        repeat(min(3, known / 4)) { val u = Rune.entries.filter { !has(it) }; if (u.isNotEmpty()) runes = runes or (1 shl u.random(r).ordinal) }; stamp++
        waiting += Dialog("Something has been keeping count", (if (got.isEmpty()) "There are more sigils than nine." else "You wake with marks on your hands that weren't there last night. ${got.size} of them: ${got.joinToString(", ") { it.title }}.\n\nEverything you've beaten, and freed, and made friends with, was keeping something for you. Nobody had thought to mention it.") + "\n\n(There are seventy-two sigils now, in eight schools, and your Spellbook shows them all, and says where each one is waiting. Press and hold Cast for your spell wheel. Runes change how a spell behaves. The Loom page is where you spend threads: you have $threads.)", listOf("Show me" to { z: Game -> z.dialog = null; z.wantSpells = true }, "Later" to { z: Game -> z.dialog = null }), 0xFFD8B0FF)
    }

    // ------------------------------------------------------------------ casting
    /** How strong your spells are, before anything else is taken into account. */
    fun might() = (9f + g.level * 0.95f) * (1f + (g.wandPower() - 1f) * 0.7f)
    fun price(s: Sigil): Float { val w = g.wandPower(); var c = s.cost / sqrt(w.coerceAtLeast(1f)) * 1.1f * (1f + g.level * 0.018f) * (1f - g.skillLv(Skill.SORCERY) * 0.01f).coerceAtLeast(0.6f) * (if (g.perk(Skill.SORCERY, 20)) 0.85f else 1f); val b = set[s.ordinal]; if (b and (1 shl Rune.THRIFT.ordinal) != 0) c *= 0.67f; if (b and (1 shl Rune.FURY.ordinal) != 0) c *= 1.25f; if (node(s.school, 2)) c *= 0.75f; return c }
    private fun rest(s: Sigil): Float { var c = s.cooldown * (if (g.perk(Skill.SORCERY, 30)) 0.5f else 1f); if (set[s.ordinal] and (1 shl Rune.SWIFT.ordinal) != 0) c *= 0.6f; if (node(School.THREAD, 3)) c *= 0.85f; if (s.school == School.FLAME && node(School.FLAME, 4) && r.nextInt(3) == 0) c = 0.25f; return c }
    private fun make(s: Sigil, k: Float = 1f, echo: Boolean = false): Cast { val rk = max(1, rank(s)); val b = set[s.ordinal]; fun h(x: Rune): Boolean { return b and (1 shl x.ordinal) != 0 }; return Cast(s, rk, might() * (1f + min(rk - 1, 9) * 0.1f + max(0, rk - 10) * 0.03f) * (if (h(Rune.FURY)) 1.4f else 1f) * k, (1f + min(rk - 1, 9) * 0.03f) * (if (h(Rune.VAST)) 1.4f else 1f), (1f + min(rk - 1, 9) * 0.05f) * (if (h(Rune.LINGER)) 1.6f else 1f) * (if (s.school == School.LIGHT && node(School.LIGHT, 1) && s.has('L')) 1.5f else 1f), b, echo) }
    fun castSlot(i: Int) { val k = slots.getOrElse(i) { -1 }; if (k >= 0) cast(Sigil.all[k]) }
    fun cast(s: Sigil) {
        if (!knows(s) || g.dead) return; if (cds[s.ordinal] > 0f || gcd > 0f) return
        val cost = price(s); if (g.mana < cost) { if (clock - wells > 1.2f) { wells = clock; g.say("Not enough will.") }; return }
        if (!go(make(s))) return
        g.mana -= cost; g.bump("cast"); g.bump("cast_${s.school.name}"); g.train(Skill.SORCERY, 2 + s.tier); cds[s.ordinal] = rest(s); gcd = 0.4f; hush = false
        if (s != Sigil.VEIL && (s.has('H'))) buffs[VEIL] = 0f
        if (s.school == School.STORM && node(School.STORM, 3)) buffs[WIND] = 4f
        if (s.school == School.LIGHT && node(School.LIGHT, 3)) mend(g.maxHp * 0.04f)
        val c = make(s); if (c.has(Rune.ECHO)) later += (clock + 0.55f) to { go(make(s, 0.5f, true)) }
        if (node(School.THREAD, 4) && (s.has('H') || s == Sigil.MEND) && r.nextInt(8) == 0) { later += (clock + 0.3f) to { go(make(s, 1f, true)) }; g.pop(p.x, p.y + 2.5f, p.z, "Twice!", 0xFFFF9AC8.toInt()) }
        if (s.school == School.STORM && node(School.STORM, 4) && s.has('H') && r.nextInt(4) == 0) later += (clock + 0.25f) to { go(make(s, 1f, true)) }
        used[s.ordinal]++; if (rank(s) < TOP && used[s.ordinal] >= need(rank(s))) deepen(s, 1)
        val col = s.color.toInt(); for (i in 0 until 12) { val a = r.nextFloat() * 6.283f; g.particles.add(Particle(p.x + cos(a) * 0.5f, p.y + 1.2f, p.z + sin(a) * 0.5f, cos(a) * 1.5f, r.nextFloat() * 2f, sin(a) * 1.5f, 0.8f, col, 0.09f, -1f, true)) }
    }
    private fun snd(id: Int, pitch: Float = 1f, vol: Float = 1f) = g.sound(id, pitch = pitch)

    // ---- where it goes
    private val hit = RayHit()
    private fun eye(): FloatArray { val b = if (g.fpView) 0.6f else g.camBack; return floatArrayOf(g.camPos[0] + g.camDir[0] * b, g.camPos[1] + g.camDir[1] * b, g.camPos[2] + g.camDir[2] * b) }
    private fun foe(m: Mob) = !m.dead && !m.tame && !m.type.person && m.side != 1 && (m.hex?.kin ?: 0f) <= 0f && (m.type.hostile || m.aggro)
    fun foes(x: Float, z: Float, rr: Float, y: Float = p.y, up: Float = 7f) = g.mobs.filter { foe(it) && g.dist2(it.x, it.z, x, z) < (rr + it.halfW) * (rr + it.halfW) && it.y < y + up && it.y + it.height > y - up }
    /** Whatever you're looking at, more or less: a thumb isn't a mouse. Animals too, if you're looking right at them. */
    fun aimed(range: Float, wide: Float = 0.3f): Mob? {
        val e = eye(); var best: Mob? = null; var bs = 1e9f
        for (m in g.mobs) { if (m.dead || m.tame || m.type.person || m.side == 1 || (m.hex?.kin ?: 0f) > 0f) continue; val dx = m.x - e[0]; val dy = m.y + m.height * 0.55f - e[1]; val dz = m.z - e[2]; val d = sqrt(dx * dx + dy * dy + dz * dz); if (d > range + m.halfW || d < 0.05f) continue
            // side to side it has to be about right; up and down, it's forgiven a good deal
            val flat = sqrt(dx * dx + dz * dz).coerceAtLeast(0.05f); var side = atan2(dz, dx) - atan2(g.camDir[2], g.camDir[0]); while (side > PI) side -= 2 * PI.toFloat(); while (side < -PI) side += 2 * PI.toFloat(); val up = atan2(dy, flat) - atan2(g.camDir[1], sqrt(g.camDir[0] * g.camDir[0] + g.camDir[2] * g.camDir[2]).coerceAtLeast(0.001f))
            val s1 = max(0f, abs(side) - m.halfW / flat); val u1 = max(0f, abs(up) - m.height * 0.5f / d); val w = if (foe(m)) wide else 0.07f; if (s1 > w || u1 > (if (foe(m)) 0.62f else 0.08f)) continue; if (!clear(e[0], e[1], e[2], m)) continue; val s = s1 * 16f + u1 * 4f + d * 0.14f - if (m.id == last && System.nanoTime() - lastAt < 5_000_000_000L) 1.8f else 0f; if (s < bs) { bs = s; best = m } }
        return best
    }
    private fun nearest(x: Float, z: Float, range: Float, y: Float = p.y, not: Set<Int>? = null) = foes(x, z, range, y).filter { not == null || it.id !in not }.minByOrNull { g.dist2(it.x, it.z, x, z) }
    private fun clear(x: Float, y: Float, z: Float, m: Mob): Boolean { val dx = m.x - x; val dy = m.y + m.height * 0.6f - y; val dz = m.z - z; val d = sqrt(dx * dx + dy * dy + dz * dz); if (d < 0.6f) return true; Raycast.cast(g.world, x, y, z, dx / d, dy / d, dz / d, d - m.halfW, hit) { _, _, _, id, _ -> !B.solid[id and 255] }; return !hit.hit }
    private fun floorAt(x: Float, y: Float, z: Float): Float { val bx = floor(x).toInt(); val bz = floor(z).toInt(); var by = floor(y).toInt() + 2; var k = 0; while (by > 1 && k++ < 24) { val id = g.world.get(bx, by - 1, bz); if (id > 0 && B.solid[id]) return by.toFloat(); by-- }; return y }
    /** A spot out in front: at the foe you're looking at, or on the ground you're looking at. */
    private fun spot(range: Float): FloatArray {
        aimed(range, 0.2f)?.let { return floatArrayOf(it.x, floorAt(it.x, it.y + 0.5f, it.z), it.z) }
        val e = eye(); Raycast.cast(g.world, e[0], e[1], e[2], g.camDir[0], g.camDir[1], g.camDir[2], range, hit) { _, _, _, id, _ -> !B.solid[id and 255] }
        if (hit.hit) return floatArrayOf(hit.x + hit.nx + 0.5f, floorAt(hit.x + hit.nx + 0.5f, hit.y + hit.ny + 0.5f, hit.z + hit.nz + 0.5f), hit.z + hit.nz + 0.5f)
        val f = flat(); val d = range * 0.55f; val x = p.x + f[0] * d; val z = p.z + f[1] * d; return floatArrayOf(x, floorAt(x, p.y + 1f, z), z)
    }
    private fun flat(): FloatArray { val l = sqrt(g.camDir[0] * g.camDir[0] + g.camDir[2] * g.camDir[2]).coerceAtLeast(0.01f); return floatArrayOf(g.camDir[0] / l, g.camDir[2] / l) }

    // ---- what it does
    private fun shoot(c: Cast, dmg: Float, speed: Float, kind: Int = Flight.HIT, spread: Float = 0f, n0: Int = 1, home: Boolean = false, from: FloatArray? = null, at: Mob? = null) {
        val e = from ?: eye(); val m = at ?: aimed(26f, 0.16f); var dx = g.camDir[0]; var dy = g.camDir[1]; var dz = g.camDir[2]
        if (m != null) { val ax = m.x - e[0]; val ay = m.y + m.height * 0.55f - e[1]; val az = m.z - e[2]; val l = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(0.1f); dx = ax / l; dy = ay / l; dz = az / l }
        val fork = c.has(Rune.FORK); val k = if (fork) n0 + 2 else n0; val each = if (fork) dmg * 0.62f else dmg; val sp = if (fork) max(spread, 0.13f) else spread
        for (i in 0 until k) { val a = if (k == 1) 0f else (i - (k - 1) / 2f) * sp; val ca = cos(a); val sa = sin(a); val vx = dx * ca - dz * sa; val vz = dx * sa + dz * ca
            g.projectiles.add(Projectile(e[0], e[1], e[2], vx * speed, dy * speed, vz * speed, max(1, each.toInt()), c.s.color).also { it.flight = Flight(c, kind, each, if (home || c.has(Rune.SEEK)) m ?: nearest(p.x, p.z, 20f) else null); it.life = 1.9f }) }
    }
    /** A flying spell has met something. True if it stops there. */
    fun met(q: Projectile, m: Mob): Boolean { val f = q.flight ?: return true; if (!f.met.add(m.id)) return false; if (f.kind == Flight.BURST) return true; hurt(m, f.dmg, f.c); return f.kind != Flight.THROUGH || f.met.size >= 4 }
    fun spent(q: Projectile) {
        val f = q.flight ?: return; val s = f.c.s; val col = s.color
        if (f.kind == Flight.BURST) { val rr = 3.2f * f.c.wide; area(q.x, q.y, q.z, rr, f.dmg, f.c, 4f); boom(q.x, q.y, q.z, rr, col); snd(Sfx.EXPLODE, 1.1f) } else { g.glows.add(glow(q.x, q.y, q.z, 0.6f, col, 4f)); spray(q.x, q.y, q.z, 8, col, 3f) }
    }
    fun steer(q: Projectile, dt: Float) { val f = q.flight ?: return; var m = f.seek ?: return; if (m.dead || m.id in f.met) { m = nearest(q.x, q.z, 12f, q.y, f.met) ?: return; f.seek = m }; val v = sqrt(q.vx * q.vx + q.vy * q.vy + q.vz * q.vz); val dx = m.x - q.x; val dy = m.y + m.height * 0.55f - q.y; val dz = m.z - q.z; val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f); val k = min(1f, dt * 9f); q.vx += (dx / l * v - q.vx) * k; q.vy += (dy / l * v - q.vy) * k; q.vz += (dz / l * v - q.vz) * k }
    private fun area(x: Float, y: Float, z: Float, rr: Float, dmg: Float, c: Cast, push: Float = 0f, status: Boolean = true) { for (m in foes(x, z, rr, y, max(3f, rr))) { val d = sqrt(g.dist2(m.x, m.z, x, z)); hurt(m, dmg * (1f - (d / rr).coerceIn(0f, 1f) * 0.35f), c, status = status); if (push != 0f && !g.foes.moves(m) && !m.type.boss) { val l = d.coerceAtLeast(0.3f); m.vx += (m.x - x) / l * push; m.vz += (m.z - z) / l * push; m.vy = max(m.vy, abs(push) * 0.7f) } } }
    private fun hexOf(m: Mob) = m.hex ?: Hex().also { m.hex = it }
    private fun bigOne(m: Mob) = m.type.boss || g.foes.moves(m)
    /** One spell, landing on one thing. */
    private var last = -1; private var lastAt = 0L       // who you hit last: they move about now, and a second spell should find the same one
    fun struck(m: Mob) { last = m.id; lastAt = System.nanoTime() }
    fun hurt(m: Mob, base: Float, c: Cast, school: School = c.s.school, status: Boolean = true, quiet: Boolean = false) {
        struck(m)
        if (m.dead || m.hid || m.tame || m.type.person || m.side == 1 || (m.hex?.kin ?: 0f) > 0f) return; val h = hexOf(m); var d = base * (0.92f + r.nextFloat() * 0.16f)
        if (node(school, 0)) d *= 1.15f; val wk = Weak.mul(m.type, school.elem); d *= wk; d *= g.foes.soften(m, true); if (m.type == MobType.WARDEN && school != School.THREAD && school != School.STONE) d *= 0.8f
        if (h.frozen > 0f && node(School.FROST, 3)) d *= 1.5f; if (h.curse > 0f) d *= 1.2f; if (buffs[WILD] > 0f) d *= 1.25f
        val w = if (status) react(m, h, school, d, c) else null
        if (w != null) d *= when (w) { Weft.THAW, Weft.SUNBURN -> 1.5f; Weft.SHATTER -> 2f; Weft.TWILIGHT -> 1.8f; Weft.UNRAVEL -> 1.33f; else -> 1.1f } * (if (node(School.THREAD, 1)) 1.25f else 1f)
        // the great ones aren't put down by a handful of spells
        if (m.type.boss) d = min(d * 0.75f, m.maxHp * 0.07f); val k = max(1, d.toInt()); m.hp -= k; m.hurt = 0.3f; m.flee = 4f; m.aggro = m.type.hostile || m.type.neutral
        if (!quiet || w != null) g.pop(m.x + r.nextFloat() * 0.6f - 0.3f, m.y + m.height + 0.2f + r.nextFloat() * 0.3f, m.z, if (w != null) "$k ${w.title}!" else if (wk > 1f) "$k weak!" else "$k", if (w != null) w.color.toInt() else if (wk > 1f) 0xFFFF9A40.toInt() else if (wk < 1f) 0xFF9AA8B8.toInt() else school.color.toInt())
        g.burst.add((k * 0.1f).coerceIn(0.3f, 4f)); if (!quiet) g.score.hurt(m); var back = 0f; if (c.has(Rune.THIRST)) back += k * 0.1f; if (school == School.SHADOW && node(School.SHADOW, 1)) back += k * 0.08f; if (buffs[ECLIPSE] > 0f) back += k * 0.12f; if (back > 0f) mend(min(back, g.maxHp * 0.08f), true)
        if (m.hp <= 0) { g.kill(m); g.train(Skill.SORCERY, 3 + m.level); return }
        if (status) { mark(m, h, school, c); if (c.has(Rune.EMBER)) mark(m, h, School.FLAME, c); if (c.has(Rune.BITE)) mark(m, h, School.FROST, c); if (c.has(Rune.VOLT)) mark(m, h, School.STORM, c) }
    }
    /** What each school leaves behind it. */
    private fun mark(m: Mob, h: Hex, s: School, c: Cast) { when (s) {
        School.FLAME -> m.burned = max(m.burned, if (node(School.FLAME, 1)) 8f else 4f)
        School.FROST -> if (h.numb <= 0f) { h.chill++; h.chillT = 5f; m.slowT = max(m.slowT, 3f); if (h.chill >= (if (node(School.FROST, 1)) 2 else 3)) freeze(m, 2.4f) }
        School.STORM -> h.shock = 5f
        School.STONE -> if (!bigOne(m)) h.reel = max(h.reel, 0.5f + (if (node(School.STONE, 3)) 1f else 0f)) else m.attackCd = max(m.attackCd, 0.8f)
        School.LIFE -> { h.sap = max(h.sap, 5f * (if (node(School.LIFE, 1)) 1.5f else 1f)); h.sapD = max(h.sapD, c.might * 0.12f) }
        School.LIGHT -> h.bright = 6f; School.SHADOW -> { h.curse = max(h.curse, 6f); h.curseD = max(h.curseD, 0f) }; School.THREAD -> h.fray = 6f } }
    fun freeze(m: Mob, t: Float) { val h = hexOf(m); if (h.numb > 0f) return; h.chill = 0; h.chillT = 0f; if (bigOne(m)) { m.slowT = max(m.slowT, 5f); m.attackCd = max(m.attackCd, 1.4f); h.numb = 9f; return }; h.frozen = max(h.frozen, t); h.numb = t + 5f; m.vx = 0f; m.vz = 0f; spray(m.x, m.y + m.height * 0.5f, m.z, 10, 0xFFE0F6FF, 2f); g.sound(Sfx.ICE, m.x, m.z, 1.3f); if (node(School.FROST, 4)) { g.mana = min(g.maxMana.toFloat(), g.mana + 6f); mend(g.maxHp * 0.03f, true) } }
    /** One spell setting off what another left. */
    private fun react(m: Mob, h: Hex, s: School, d: Float, c: Cast): Weft? {
        val cold = h.frozen > 0f || h.chillT > 0f; fun near(rr: Float): List<Mob> { return foes(m.x, m.z, rr, m.y).filter { it !== m } }
        val w = when {
            h.frozen > 0f && s == School.STONE -> { h.frozen = 0f; h.chillT = 0f; spray(m.x, m.y + m.height * 0.5f, m.z, 18, 0xFFD8F4FF, 6f); for (o in near(4f)) hurt(o, d * 0.5f, c, School.FROST, false); Weft.SHATTER }
            cold && s == School.FLAME -> { h.frozen = 0f; h.chill = 0; h.chillT = 0f; Weft.THAW }
            (cold || m.inWater) && s == School.STORM -> { for (o in near(7f).take(4)) { bolt(m.x, m.y + m.height * 0.6f, m.z, o.x, o.y + o.height * 0.6f, o.z, School.STORM.color, 0.08f); hurt(o, d * 0.6f, c, School.STORM, false) }; h.chillT = 0f; h.chill = 0; Weft.CONDUCT }
            m.burned > 0f && s == School.STORM -> { for (o in near(5f)) { o.burned = max(o.burned, 5f); hurt(o, d * 0.4f, c, School.FLAME, false) }; boom(m.x, m.y + 0.8f, m.z, 2.4f, 0xFFFFA040); Weft.FIRESTORM }
            m.burned > 0f && s == School.FROST -> { m.burned = 0f; for (o in near(4f) + m) { hexOf(o).bright = 3f; if (!bigOne(o)) hexOf(o).reel = max(hexOf(o).reel, 1.5f) }; spray(m.x, m.y + 1f, m.z, 20, 0xFFE8F4F4, 3f); g.sound(Sfx.STEAM, m.x, m.z, 1f); Weft.STEAM }
            h.sap > 0f && s == School.FLAME -> { h.sap = 0f; boom(m.x, m.y + 0.8f, m.z, 3.4f, 0xFFFFD050); for (o in near(3.6f)) hurt(o, d * 0.8f, c, School.FLAME, false); Weft.WILDFIRE }
            h.sap > 0f && s == School.SHADOW -> { val t = h.sap * h.sapD; h.sap = 0f; m.hp -= t.toInt(); mend(min(t * 0.5f, g.maxHp * 0.12f), true); Weft.WITHER }
            h.curse > 0f && s == School.LIGHT -> { h.curse = 0f; Weft.TWILIGHT }; h.bright > 0f && s == School.SHADOW -> { h.bright = 0f; Weft.TWILIGHT }
            h.bright > 0f && s == School.FLAME -> { h.bright = 0f; m.burned = max(m.burned, 8f); Weft.SUNBURN }
            h.shock > 0f && s == School.STONE -> { h.shock = 0f; for (o in near(6f)) if (!bigOne(o)) { val l = sqrt(g.dist2(o.x, o.z, m.x, m.z)).coerceAtLeast(0.4f); o.vx = (m.x - o.x) / l * 9f; o.vz = (m.z - o.z) / l * 9f; o.vy = 3f; hexOf(o).reel = 1.4f }; Weft.MAGNET }
            (cold || h.shock > 0f) && s == School.LIFE -> { h.shock = 0f; if (!bigOne(m)) h.held = max(h.held, 3.5f) else m.slowT = max(m.slowT, 4f); spray(m.x, m.y + 0.2f, m.z, 12, 0xFF70B050, 2f); Weft.OVERGROW }
            h.fray > 0f && s != School.THREAD -> { h.fray = 0f; g.mana = min(g.maxMana.toFloat(), g.mana + c.s.cost * 0.25f); Weft.UNRAVEL }
            else -> null }
        if (w != null) { g.bump("weaves"); val k = "weave_${w.name}"; if (g.stat(k) == 0) { g.say("${w.title}! ${w.desc}"); g.gainXp(12); g.tip("weave", "Two spells, one after the other, just did something neither does alone. There are twelve of these. The Loom page in your Spellbook keeps a list of the ones you've found."); stamp++ }; g.bump(k) }
        return w
    }
    fun mend(k0: Float, quiet: Boolean = false) { if (g.dead) return; val k = k0 * (if (!quiet && node(School.LIFE, 0)) 1.15f else 1f); val top = g.maxHp.toFloat(); val over = g.hp + k - top; g.hp = min(top, g.hp + k); if (over > 0f && node(School.LIFE, 4)) { amt[STONE] = min(top * 0.25f, amt[STONE] + over * 0.5f); if (amt[STONE] > 1f) buffs[STONE] = max(buffs[STONE], 20f) }; if (!quiet && k >= 1f) g.pop(p.x, p.y + 2.2f, p.z, "+${k.toInt()}", 0xFF9AF09A.toInt()) }
    private fun buff(b: Int, secs: Float, a: Float = 0f) { buffs[b] = max(buffs[b], secs); amt[b] = max(if (buffs[b] > secs) amt[b] else 0f, a) }
    private fun call(kind: Int, c: Cast, secs: Float, dmg: Float, n0: Int, hp: Float) {
        val k = if (c.has(Rune.FORK) && kind != Spirit.MIRROR) (if (n0 > 1) n0 + 2 else 2) else n0; val each = if (c.has(Rune.FORK) && kind != Spirit.MIRROR) dmg * 0.65f else dmg
        if (!c.echo) spirits.removeAll { it.kind == kind }; while (spirits.size > 7) spirits.removeAt(0); val f = flat()
        for (i in 0 until k) { val a = atan2(f[1], f[0]) + (i - (k - 1) / 2f) * 0.9f; var x = p.x + cos(a) * 1.8f; var z = p.z + sin(a) * 1.8f; var y = floorAt(x, p.y + 0.6f, z); val s = Spirit(kind, x, y, z, secs * c.long, each, c); if (abs(y - p.y) > 3f || !s.free(g.world, x, y, z)) { x = p.x; z = p.z; y = p.y }; s.x = x; s.y = y; s.z = z; s.hp = hp; s.yaw = a; spirits += s; spray(x, y + 0.7f, z, 14, c.s.color, 3f); g.glows.add(glow(x, y + 1f, z, 0.8f, c.s.color, 6f)) }
    }
    private fun glow(x: Float, y: Float, z: Float, life: Float, c: Long, rr: Float) = Glow(x, y, z, life, ((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f, rr)
    private fun spray(x: Float, y: Float, z: Float, k: Int, c: Long, v: Float) { if (g.particles.size > 620) return; for (i in 0 until k) g.particles.add(Particle(x, y, z, (r.nextFloat() - 0.5f) * 2f * v, r.nextFloat() * v, (r.nextFloat() - 0.5f) * 2f * v, 0.4f + r.nextFloat() * 0.5f, c.toInt() or 0xFF000000.toInt(), 0.1f, 4f, true)) }
    private fun boom(x: Float, y: Float, z: Float, rr: Float, c: Long) { spray(x, y, z, 22, c, 2f + rr); g.glows.add(glow(x, y + 0.6f, z, 0.9f, c, rr * 2.4f)); zones += Zone(Zone.RING, x, y, z, rr, 0.45f, 0f, null).also { it.by = java.lang.Float.intBitsToFloat((c and 0xFFFFFF).toInt()) } }
    private fun bolt(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, c: Long, w: Float, jag: Boolean = true, life: Float = 0.28f) { if (streaks.size > 26) streaks.removeAt(0); streaks += Streak(x0, y0, z0, x1, y1, z1, c, w, jag, life); g.glows.add(glow(x1, y1, z1, 0.35f, c, 5f)) }
    private fun chain(first: Mob, c: Cast, dmg: Float, jumps: Int, from: FloatArray) { var x = from[0]; var y = from[1]; var z = from[2]; var m: Mob? = first; val met = HashSet<Int>(); var d = dmg; var k = jumps + (if (node(School.STORM, 1)) 2 else 0) + (if (c.has(Rune.VAST)) 1 else 0); while (m != null && k-- >= 0) { bolt(x, y, z, m.x, m.y + m.height * 0.6f, m.z, c.s.color, 0.09f); hurt(m, d, c); met += m.id; x = m.x; y = m.y + m.height * 0.6f; z = m.z; d *= 0.82f; m = nearest(x, z, 7f, y, met) } }

    /** Does the thing. False if there was nothing for it to do, and then it costs nothing. */
    private fun go(c: Cast): Boolean {
        val s = c.s; val m0 = c.might; val e = eye(); val f = flat(); val a = atan2(f[1], f[0]); val rk = c.rank
        when (s) {
            // ---- the nine
            Sigil.LUMEN -> { g.wispT = (120f + 60f * rk) * c.long; g.say("A wisp of light kindles at your shoulder."); snd(Sfx.CAST) }
            Sigil.KINDLE -> { shoot(c, m0 * 1.2f, 24f); snd(Sfx.FIRE) }
            Sigil.MEND -> { mend((22f + m0 * 0.9f) * (if (c.echo) 0.6f else 1f)); g.hunger = min(100f, g.hunger + 6f); snd(Sfx.HEAL) }
            Sigil.STRIDE -> { val q = min(1.6f, 1f + (rk - 1) * 0.1f); p.vx = g.camDir[0] * 15f * q; p.vz = g.camDir[2] * 15f * q; p.vy = 7.5f; p.onGround = false; snd(Sfx.SWING) }
            Sigil.ROOT -> { if (!g.rootBridge(min(rk, 10))) { g.say("Point at the ground or a wall."); return false }; snd(Sfx.RUSTLE) }
            Sigil.RIME -> { val rr = (4.5f + min(rk, 10) * 0.4f) * c.wide; g.iceOver(rr.toInt()); area(p.x, p.y, p.z, rr + 1f, m0 * 1.3f, c); for (m in foes(p.x, p.z, rr + 1f)) if (!bigOne(m)) { m.vx = 0f; m.vz = 0f; m.attackCd = max(m.attackCd, 1.5f) }; ring(rr, 0xFFE0F4FF); snd(Sfx.ICE) }
            Sigil.SIGHT -> { g.sightT = 60f * min(rk, 10) * c.long; g.sightText = g.computeSight(); snd(Sfx.CAST) }
            Sigil.WARD -> { g.wardT = (30f + 15f * min(rk, 10)) * c.long; g.wardX = p.x; g.wardZ = p.z; g.say("A circle of violet light. The unraveled cannot cross it."); snd(Sfx.WARD) }
            Sigil.UNMAKE -> { if (!g.unmake(min(rk, 6))) { g.say("Point at something to unmake."); return false }; snd(Sfx.PORTAL) }
            // ---- flame
            Sigil.CINDER -> { val rr = 6.5f * c.wide; for (m in cone(a, rr, 0.75f)) { hurt(m, m0 * 1.05f, c) }; for (k in 0 until 34) { val b = a + (r.nextFloat() - 0.5f) * 1.4f; val v = 6f + r.nextFloat() * 8f; g.particles.add(Particle(e[0], e[1] - 0.2f, e[2], cos(b) * v, r.nextFloat() * 3f - 0.5f + g.camDir[1] * v, sin(b) * v, 0.5f, if (k % 3 == 0) 0xFFFFE08A.toInt() else 0xFFFF8A30.toInt(), 0.12f, 5f, true)) }; g.glows.add(glow(p.x + f[0] * 2.5f, p.y + 1f, p.z + f[1] * 2.5f, 0.5f, s.color, 8f)); snd(Sfx.FIRE, 1.3f) }
            Sigil.BLAZE -> { shoot(c, m0 * 1.5f, 20f, Flight.BURST); snd(Sfx.FIRE, 0.8f) }
            Sigil.PYRE -> { val q = spot(16f * 1f); zones += Zone(Zone.WALL, q[0], q[1], q[2], 4.2f * c.wide, 9f * c.long, m0 * 0.55f, c).also { it.by = a + PI.toFloat() / 2f }; snd(Sfx.FIRE, 0.7f) }
            Sigil.BRAND -> { buff(BRAND, 28f * c.long, m0 * 0.5f); snd(Sfx.FIRE, 1.2f); g.say("Your hands catch fire. It doesn't seem to mind you.") }
            Sigil.EMBERLING -> { call(Spirit.LIZARD, c, 28f, m0 * 0.95f, 1, 60f + m0 * 2f); snd(Sfx.FIRE, 0.9f) }
            Sigil.COMET -> { val q = spot(28f); zones += Zone(Zone.COMET, q[0], q[1], q[2], 5.5f * c.wide, 1.15f, m0 * 4.2f, c); snd(Sfx.WARP, 0.7f) }
            Sigil.NOON -> { buff(SUN, 22f * c.long, m0 * 1.1f); snd(Sfx.CHIME, 0.6f) }
            Sigil.PHOENIX -> { buff(PHOENIX, 240f * c.long, m0 * 4f); snd(Sfx.HEAL, 0.7f); g.say("Something warm settles behind your ribs, and waits.") }
            // ---- frost
            Sigil.ICICLE -> { shoot(c, m0 * 1.25f, 30f, Flight.THROUGH); snd(Sfx.ICE, 1.4f) }
            Sigil.HOAR -> { buff(HOAR, 32f * c.long, m0 * 0.5f); snd(Sfx.ICE, 0.8f) }
            Sigil.SLEET -> { val q = spot(24f); zones += Zone(Zone.HAIL, q[0], q[1], q[2], 4.4f * c.wide, 6f * c.long, m0 * 0.6f, c); snd(Sfx.ICE, 0.9f) }
            Sigil.TOMB -> { val m = aimed(20f) ?: nearest(p.x, p.z, 9f) ?: return none(); hexOf(m).numb = 0f; hurt(m, m0 * 1.2f, c, status = false); if (!m.dead) { freeze(m, 6f * min(1.5f, c.long)); bolt(e[0], e[1], e[2], m.x, m.y + m.height * 0.6f, m.z, s.color, 0.12f, false) }; snd(Sfx.ICE, 0.6f) }
            Sigil.GLASS -> { call(Spirit.MIRROR, c, 11f, m0 * 2.6f, 1, 1f); for (m in foes(p.x, p.z, 14f)) m.attackCd = max(m.attackCd, 0.8f); p.vx = -f[0] * 7f; p.vz = -f[1] * 7f; p.vy = max(p.vy, 3f); snd(Sfx.ICE, 1.6f) }
            Sigil.BOREAL -> { call(Spirit.BEAR, c, 32f, m0 * 1.5f, 1, 160f + m0 * 6f); snd(Sfx.BEAR) }
            Sigil.WINTER -> { zones.removeAll { it.kind == Zone.WINTER }; zones += Zone(Zone.WINTER, p.x, p.y, p.z, 8.5f * c.wide, 14f * c.long, m0 * 0.6f, c); snd(Sfx.ICE, 0.5f) }
            Sigil.STILL -> { val rr = 15f * c.wide; buff(STILL, 5f * c.long); for (m in foes(p.x, p.z, rr, p.y, 12f)) { hurt(m, m0 * 1.6f, c, status = false); hexOf(m).numb = 0f; if (!m.dead) freeze(m, 5f * c.long) }; ring(rr, 0xFFD8F0FF); g.flash = max(g.flash, 0.4f); snd(Sfx.ICE, 0.35f) }
            // ---- storm
            Sigil.SPARK -> { val m = aimed(17f) ?: nearest(p.x, p.z, 7f) ?: return none(); chain(m, c, m0 * 0.95f, 1, e); snd(Sfx.THUNDER, 2f) }
            Sigil.GUST -> { val rr = 9f * c.wide; for (m in cone(a, rr, 0.8f)) { hurt(m, m0 * 0.6f, c); if (!bigOne(m)) { m.vx += f[0] * 17f; m.vz += f[1] * 17f; m.vy = 8f } }; for (q in g.projectiles) if (q.hostile && g.dist2(q.x, q.z, p.x, p.z) < rr * rr) { q.vx = f[0] * 20f; q.vz = f[1] * 20f }; for (k in 0 until 24) { val b = a + (r.nextFloat() - 0.5f) * 1.3f; g.particles.add(Particle(p.x + cos(b), p.y + r.nextFloat() * 2f, p.z + sin(b), cos(b) * 16f, 0.6f, sin(b) * 16f, 0.5f, 0xFFE0F4F0.toInt(), 0.08f, 0f, true)) }; snd(Sfx.SWING, 0.6f) }
            Sigil.ARC -> { val m = aimed(20f) ?: nearest(p.x, p.z, 9f) ?: return none(); chain(m, c, m0 * 1.25f, 4, e); snd(Sfx.THUNDER, 1.5f) }
            Sigil.QUICKEN -> { buff(HASTE, 22f * c.long); snd(Sfx.SWING, 1.4f) }
            Sigil.CYCLONE -> { zones += Zone(Zone.WHIRL, p.x + f[0] * 2.5f, p.y, p.z + f[1] * 2.5f, 3f * c.wide, 8f * c.long, m0 * 0.75f, c, f[0] * 3.4f, f[1] * 3.4f); snd(Sfx.SWING, 0.4f) }
            Sigil.BOLT -> { val q = spot(30f); strikeAt(q[0], q[1], q[2], c, m0 * 3.2f, 2.4f * c.wide); snd(Sfx.THUNDER) }
            Sigil.WINGS -> { buff(WINGS, 14f * c.long); buff(FEATHER, 14f * c.long + 5f); p.vy = max(p.vy, 7f); snd(Sfx.WINGS) }
            Sigil.CROWN -> { buff(CROWN, 24f * c.long, m0 * 2f); snd(Sfx.THUNDER, 0.7f) }
            // ---- stone
            Sigil.FLINT -> { shoot(c, m0 * 0.42f, 26f, spread = 0.09f, n0 = 5); snd(Sfx.STONES, 1.4f) }
            Sigil.LODE -> { val rr = (14f + rk * 2f) * c.wide; var k = 0; for (d in g.drops) if (g.dist2(d.x, d.z, p.x, p.z) < rr * rr && abs(d.y - p.y) < 14f) { spray(d.x, d.y + 0.2f, d.z, 2, s.color, 1f); d.x = p.x + (r.nextFloat() - 0.5f) * 0.6f; d.y = p.y + 0.4f; d.z = p.z + (r.nextFloat() - 0.5f) * 0.6f; k++ }; if (k == 0) { g.say("There's nothing lying about."); return false }; snd(Sfx.PICKUP, 0.8f) }
            Sigil.SPIKE -> { zones += Zone(Zone.SPIKES, p.x, p.y, p.z, 11f * c.wide, 1.1f, m0 * 1.45f, c, f[0], f[1]); snd(Sfx.STONES, 0.8f) }
            Sigil.HIDE -> { buff(STONE, 60f * c.long, 30f + m0 * 1.6f); snd(Sfx.STONES, 0.6f) }
            Sigil.QUAKE -> { val rr = 10f * c.wide; zones += Zone(Zone.QUAKE, p.x, p.y, p.z, rr, 0.9f, 0f, c); area(p.x, p.y, p.z, rr, m0 * 1.6f, c); for (m in foes(p.x, p.z, rr)) if (!bigOne(m)) { m.vy = 7f; hexOf(m).reel = max(hexOf(m).reel, 2.2f + (if (node(School.STONE, 3)) 1f else 0f)) }; g.shake = max(g.shake, 0.6f); snd(Sfx.BOOM, 0.7f); snd(Sfx.STONES) }
            Sigil.DELVE -> { if (!tunnel(4 + min(rk, 8))) { g.say("Point at a wall, or a hillside, or the ground in front of you."); return false }; snd(Sfx.STONES, 0.6f); snd(Sfx.THUD, 0.8f) }
            Sigil.GOLEM -> { call(Spirit.GOLEM, c, 50f, m0 * 2.4f, 1, 400f + m0 * 14f); g.shake = max(g.shake, 0.3f); snd(Sfx.STONES, 0.5f); snd(Sfx.STOMP) }
            Sigil.MOUNTAIN -> { zones += Zone(Zone.ROCK, p.x + f[0] * 3.5f, p.y, p.z + f[1] * 3.5f, 2.8f * c.wide, 4.2f, m0 * 4.6f, c, f[0] * 11f, f[1] * 11f); g.shake = max(g.shake, 0.4f); snd(Sfx.STONES, 0.4f) }
            // ---- life
            Sigil.THORN -> { shoot(c, m0 * 0.95f, 30f); snd(Sfx.BOLT, 1.4f) }
            Sigil.BRAMBLE -> { val q = spot(20f); zones += Zone(Zone.BRIAR, q[0], q[1], q[2], 3.8f * c.wide, 7f * c.long * (if (node(School.LIFE, 1)) 1.5f else 1f), m0 * 0.4f, c); snd(Sfx.RUSTLE, 0.7f) }
            Sigil.GROVE -> { zones += Zone(Zone.GROVE, p.x, p.y, p.z, 4.6f * c.wide, 14f * c.long, 3f + m0 * 0.14f, c); snd(Sfx.HEAL, 0.8f) }
            Sigil.HARVEST -> { val k = g.ripen((9f * c.wide).toInt() + rk); if (k == 0) { g.say("Nothing's planted near here."); return false }; g.say("$k ${if (k == 1) "plant is" else "plants are"} ready to pick."); ring(6f, s.color); snd(Sfx.RUSTLE, 1.2f) }
            Sigil.VENOM -> { val q = spot(22f); zones += Zone(Zone.PLAGUE, q[0], q[1], q[2], 4.6f * c.wide, 9f * c.long * (if (node(School.LIFE, 1)) 1.5f else 1f), m0 * 0.5f, c); snd(Sfx.STEAM, 0.7f) }
            Sigil.PACK -> { call(Spirit.WOLF, c, 26f, m0 * 0.75f, 3, 50f + m0 * 2f); snd(Sfx.HOWL) }
            Sigil.KINSHIP -> { val m = aimed(18f)?.takeIf { foe(it) } ?: nearest(p.x, p.z, 9f) ?: return none(); if (bigOne(m)) { g.say("${m.title} is too set in its ways."); return false }; for (o in g.mobs) o.hex?.let { if (it.kin > 0f) it.kin = 0f }; val h = hexOf(m); h.frozen = 0f; h.kin = 32f * c.long; m.hp = max(m.hp, m.maxHp / 2); m.aggro = false; g.say("${m.title} stops, and looks at you, and turns round."); spray(m.x, m.y + m.height, m.z, 12, 0xFFFFA0C0, 2f); snd(Sfx.HEARTS) }
            Sigil.WILDHEART -> { buff(WILD, 45f * c.long, m0); snd(Sfx.HEAL, 0.6f); snd(Sfx.ROAR, 0.8f) }
            // ---- light
            Sigil.DAWN -> { ray(c, m0 * 1.25f, 24f, 0.9f * c.wide); snd(Sfx.LASER, 1.2f) }
            Sigil.HALO -> { buff(HALO, 26f * c.long, m0 * 0.7f); snd(Sfx.CHIME, 1.1f) }
            Sigil.MERCY -> { val k = 1f - g.hp / g.maxHp; mend(g.maxHp * (0.15f + 0.45f * k) + m0 * 0.4f); g.slowT = 0f; g.warmth = 100f; ring(3f, s.color); snd(Sfx.HEAL, 1.2f) }
            Sigil.BEACON -> { val q = spot(9f); zones.removeAll { it.kind == Zone.BEACON && !c.echo }; zones += Zone(Zone.BEACON, q[0], q[1], q[2], 7.5f * c.wide, 26f * c.long, m0 * 0.4f, c); snd(Sfx.CHIME, 0.7f) }
            Sigil.AEGIS -> { buff(AEGIS, 4.5f * c.long, m0 * 1.5f); snd(Sfx.WARD) }
            Sigil.HERALD -> { call(Spirit.KNIGHT, c, 38f, m0 * 2f, 1, 220f + m0 * 7f); g.flash = max(g.flash, 0.25f); snd(Sfx.CHIME, 0.5f) }
            Sigil.JUDGE -> { val l = foes(p.x, p.z, 26f * min(1.3f, c.wide), p.y, 20f).sortedBy { it.distTo(p) }.take(14); if (l.isEmpty()) return none(); for ((i, m) in l.withIndex()) later += (clock + 0.12f + i * 0.09f) to { if (!m.dead) { zones += Zone(Zone.PILLAR, m.x, m.y, m.z, 1.2f, 0.6f, 0f, null); g.glows.add(glow(m.x, m.y + 1f, m.z, 0.5f, s.color, 6f)); hurt(m, m0 * 3.4f, c); g.sound(Sfx.LASER, m.x, m.z, 0.8f) } }; g.flash = max(g.flash, 0.4f); snd(Sfx.CHIME, 0.4f) }
            // ---- shadow
            Sigil.DUSK -> { shoot(c, m0 * 1.15f, 22f); snd(Sfx.BOLT, 0.7f) }
            Sigil.LEECH -> { val m = aimed(15f) ?: nearest(p.x, p.z, 7f) ?: return none(); val was = m.hp; hurt(m, m0 * 1.7f, c); mend(min((was - max(0, m.hp)) * 0.5f, g.maxHp * 0.25f)); bolt(m.x, m.y + m.height * 0.6f, m.z, e[0], e[1] - 0.3f, e[2], s.color, 0.1f, false, 0.5f); snd(Sfx.PORTAL, 1.4f) }
            Sigil.VEIL -> { buff(VEIL, 12f * c.long); for (m in g.mobs) if (!m.type.boss && m.type.hostile && !m.raider) m.aggro = false; spray(p.x, p.y + 1f, p.z, 20, s.color, 2f); snd(Sfx.SWING, 0.5f) }
            Sigil.DREAD -> { val rr = 11f * c.wide; val l = foes(p.x, p.z, rr).filter { !bigOne(it) }; if (l.isEmpty()) return none(); for (m in l) { hexOf(m).fear = 5f * c.long; hexOf(m).curse = max(hexOf(m).curse, 5f) }; ring(rr, s.color); snd(Sfx.GHOST, 0.7f) }
            Sigil.HEX -> { val m = aimed(22f) ?: nearest(p.x, p.z, 10f) ?: return none(); for (o in foes(m.x, m.z, 4.5f * c.wide, m.y) + m) { val h = hexOf(o); h.curse = max(h.curse, 14f * c.long); h.curseD = max(h.curseD, m0 * 0.32f); o.slowT = max(o.slowT, 5f); spray(o.x, o.y + o.height, o.z, 8, s.color, 1.5f) }; snd(Sfx.PORTAL, 0.6f) }
            Sigil.TWIN -> { call(Spirit.TWIN, c, 30f, m0 * 0.9f, 1, 80f + m0 * 2f); snd(Sfx.GHOST) }
            Sigil.GRAVE -> { val l = fallen.filter { clock - it[3] < 90f && g.dist2(it[0], it[2], p.x, p.z) < 24f * 24f }.takeLast(2 + rk / 4); if (l.isEmpty()) { g.say("Nothing has fallen near here lately."); return false }; for (q in l) fallen.remove(q); call(Spirit.BONES, c, 32f, m0 * 1f, l.size, 90f + m0 * 3f); for ((k, q) in l.withIndex()) spirits.getOrNull(spirits.size - 1 - k)?.let { it.x = q[0]; it.y = q[1] + 0.1f; it.z = q[2]; if (!it.free(g.world, it.x, it.y, it.z)) { it.x = p.x; it.y = p.y; it.z = p.z } }; snd(Sfx.BONES) }
            Sigil.MAW -> { val q = spot(22f); zones += Zone(Zone.MAW, q[0], q[1] + 1.6f, q[2], 8f * c.wide, 5.5f * min(1.4f, c.long), m0 * 0.85f, c); snd(Sfx.WARP, 0.4f) }
            Sigil.ECLIPSE -> { buff(ECLIPSE, 30f * c.long); for (m in foes(p.x, p.z, 24f, p.y, 14f)) { hexOf(m).curse = max(hexOf(m).curse, 12f); m.slowT = max(m.slowT, 3f) }; g.flash = 0f; snd(Sfx.WARP, 0.3f); g.say("Somebody has put a hand over the sun.") }
            // ---- thread
            Sigil.DART -> { shoot(c, m0 * 0.5f, 22f, spread = 0.3f, n0 = 3, home = true); snd(Sfx.BOLT, 1.7f) }
            Sigil.BLINK -> { if (!blink(9f + rk)) { g.say("There's something in the way."); return false }; snd(Sfx.WARP, 1.6f) }
            Sigil.KNOT -> { val k = knot; val w = g.worlds.id; if (k == null || knotW != w || g.dist2(k[0], k[2], p.x, p.z) < 25f) { if (g.deep.active) { g.say("The Deep won't hold a knot."); return false }; knot = floatArrayOf(p.x, p.y, p.z); knotW = w; g.say("A knot, tied here. Cast it again from anywhere on this world to come back.") }
                else { if (g.deep.active || g.raiding && g.mobs.any { it.raider }) { g.say("Not just now."); return false }; g.leaveMount(); g.cancelAct(); spray(p.x, p.y + 1f, p.z, 16, s.color, 3f); p.x = k[0]; p.y = k[1]; p.z = k[2]; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f; g.started = false; g.graceT = max(g.graceT, 3f); g.flash = max(g.flash, 0.6f); g.say("The knot pulls tight, and you're there."); for (m in g.mobs) if (m.npc?.let { it.following && !it.wait } == true || m.tame && !m.herd && !m.sitting) { m.x = p.x - 1.2f; m.z = p.z; m.y = p.y; m.settle() } }; snd(Sfx.WARP, 1.1f) }
            Sigil.SLOW -> { buff(SLOW, 10f * c.long); snd(Sfx.CLOCK); snd(Sfx.WARP, 0.5f) }
            Sigil.UNSHAPE -> { val m = aimed(18f)?.takeIf { foe(it) } ?: nearest(p.x, p.z, 9f) ?: return none(); if (bigOne(m)) { g.say("${m.title} looks a little like a hare for a moment. Then it doesn't."); return false }; val h = hexOf(m); h.frozen = 0f; h.hare = 10f * c.long; h.fray = 10f; spray(m.x, m.y + 0.7f, m.z, 18, s.color, 3f); snd(Sfx.CUTE) }
            Sigil.REWIND -> { val q = past.peekFirst() ?: return none(); spray(p.x, p.y + 1f, p.z, 20, s.color, 3f); if (g.dist2(q[2], q[4], p.x, p.z) < 60f * 60f) { p.x = q[2]; p.y = q[3]; p.z = q[4]; p.vx = 0f; p.vy = 0f; p.vz = 0f; p.fallSpeed = 0f }; g.hp = max(g.hp, q[0]); g.mana = max(g.mana, q[1]); g.slowT = 0f; g.graceT = max(g.graceT, 0.8f); past.clear(); g.flash = max(g.flash, 0.3f); snd(Sfx.WARP, 1.9f) }
            Sigil.TENTH -> { val l = listOf(Sigil.BLAZE, Sigil.ICICLE, Sigil.ARC, Sigil.SPIKE, Sigil.SLEET, Sigil.DART, Sigil.DUSK, Sigil.THORN, Sigil.DAWN, Sigil.PYRE, Sigil.BOLT, Sigil.VENOM, Sigil.BRAMBLE, Sigil.CYCLONE, Sigil.HALO, Sigil.QUAKE).shuffled(r).take(6); if (foes(p.x, p.z, 24f).isEmpty()) return none(); for ((i, q) in l.withIndex()) later += (clock + i * 0.22f) to { go(Cast(q, rk, m0 * 1.3f, c.wide, c.long, 0, true)) }; snd(Sfx.WARP, 0.9f) }
        }
        return true
    }
    private fun none(): Boolean { if (clock - wells > 1.2f) { wells = clock; g.say("There's nothing near enough.") }; return false }
    private fun cone(a: Float, rr: Float, half: Float) = foes(p.x, p.z, rr).filter { m -> var d = atan2(m.z - p.z, m.x - p.x) - a; while (d > PI) d -= 2 * PI.toFloat(); while (d < -PI) d += 2 * PI.toFloat(); abs(d) < half || m.distTo(p) < 1.6f + m.halfW }
    private fun ring(rr: Float, c: Long) { zones += Zone(Zone.RING, p.x, p.y + 0.1f, p.z, rr, 0.5f, 0f, null).also { it.by = java.lang.Float.intBitsToFloat((c and 0xFFFFFF).toInt()) }; g.glows.add(glow(p.x, p.y + 1f, p.z, 0.6f, c, rr + 2f)) }
    private fun strikeAt(x: Float, y: Float, z: Float, c: Cast, dmg: Float, rr: Float) { bolt(x + r.nextFloat() * 4 - 2, y + 26f, z + r.nextFloat() * 4 - 2, x, y, z, 0xFFFFF8C0, 0.2f, true, 0.4f); area(x, y, z, rr, dmg, c, 2f); g.glows.add(glow(x, y + 1f, z, 0.6f, 0xFFFFF8D0, 14f)); spray(x, y + 0.3f, z, 14, 0xFFFFF4A0, 5f); if (g.dist2(x, z, p.x, p.z) < 500f) g.shake = max(g.shake, 0.18f) }
    /** Straight through everything, as far as the first wall. */
    private fun ray(c: Cast, dmg: Float, range: Float, w: Float) {
        val e = eye(); var dx = g.camDir[0]; var dy = g.camDir[1]; var dz = g.camDir[2]; aimed(range, 0.2f)?.let { m -> val ax = m.x - e[0]; val ay = m.y + m.height * 0.55f - e[1]; val az = m.z - e[2]; val l = sqrt(ax * ax + ay * ay + az * az).coerceAtLeast(0.1f); dx = ax / l; dy = ay / l; dz = az / l }
        Raycast.cast(g.world, e[0], e[1], e[2], dx, dy, dz, range, hit) { _, _, _, id, _ -> !B.solid[id and 255] }; val far = if (hit.hit) sqrt((hit.x + 0.5f - e[0]) * (hit.x + 0.5f - e[0]) + (hit.y + 0.5f - e[1]) * (hit.y + 0.5f - e[1]) + (hit.z + 0.5f - e[2]) * (hit.z + 0.5f - e[2])) else range
        bolt(e[0], e[1] - 0.15f, e[2], e[0] + dx * far, e[1] + dy * far, e[2] + dz * far, c.s.color, 0.13f * c.wide, false, 0.35f)
        for (m in g.mobs) { if (m.dead || m.tame || m.type.person || m.side == 1) continue; val ax = m.x - e[0]; val ay = m.y + m.height * 0.5f - e[1]; val az = m.z - e[2]; val t = ax * dx + ay * dy + az * dz; if (t < 0f || t > far + m.halfW) continue; val qx = ax - dx * t; val qy = ay - dy * t; val qz = az - dz * t; if (qx * qx + qz * qz < (w * 0.5f + m.halfW) * (w * 0.5f + m.halfW) && abs(qy) < m.height * 0.5f + w * 0.6f) hurt(m, dmg, c) }
    }
    private fun blink(range: Float): Boolean { val dx = g.camDir[0]; val dz = g.camDir[2]; val dy = g.camDir[1].coerceIn(-0.6f, 0.7f); val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f); var x = p.x; var y = p.y; var z = p.z; var ok = false; var t = 0.5f
        while (t <= range) { val nx = p.x + dx / l * t; val nz = p.z + dz / l * t; var ny = p.y + 0.05f + max(0f, dy / l * t); var k = 0; while (k < 2 && !p.free(g.world, nx, ny, nz)) { ny += 1f; k++ }; if (!g.world.ready(floor(nx).toInt(), floor(nz).toInt())) break; if (p.free(g.world, nx, ny, nz)) { x = nx; y = ny; z = nz; ok = t > 1f } else break; t += 0.5f }
        if (!ok) return false; spray(p.x, p.y + 1f, p.z, 14, 0xFFF0A0FF, 3f); p.x = x; p.y = y; p.z = z; p.vy = 0f; p.fallSpeed = 0f; spray(x, y + 1f, z, 14, 0xFFF0A0FF, 3f); g.graceT = max(g.graceT, 0.35f); return true }
    private fun tunnel(len: Int): Boolean {
        val f = if (abs(g.camDir[0]) > abs(g.camDir[2])) intArrayOf(if (g.camDir[0] > 0) 1 else -1, 0) else intArrayOf(0, if (g.camDir[2] > 0) 1 else -1); val down = if (g.camDir[1] < -0.75f) -1 else 0; var k = 0; val x0 = floor(p.x).toInt(); val z0 = floor(p.z).toInt(); val y0 = floor(p.y + 0.01f).toInt(); g.hush = true
        for (d in 1..len) for (w in -1..1) for (h in 0..2) { val x = x0 + f[0] * d + (if (f[0] == 0) w else 0); val z = z0 + f[1] * d + (if (f[1] == 0) w else 0); val y = y0 + h + down * d; val id = g.world.get(x, y, z); if (id > 0 && id != B.WATER && id != B.LAVA && B.def(id).breakable && !g.keepsafe(x, y, z, id) && g.buildingAt(x, z) == null) { g.breakBlock(x, y, z, true); k++ } }
        g.hush = false; return k > 0
    }

    // ------------------------------------------------------------------ every moment
    fun on(b: Int) = buffs[b] > 0f
    /** How quickly other things get to move, while time's not quite itself. */
    val pace get() = if (on(SLOW)) 0.32f else 1f
    val haste get() = (if (on(HASTE)) 1.35f else 1f) * (if (node(School.STORM, 3)) 1.08f else 1f) * (if (on(WIND)) 1.12f else 1f) * (if (on(WILD)) 1.12f else 1f)
    val unseen get() = if (on(VEIL)) 0.12f else 1f
    private var auraT = 0f; private var haloT = 0f; private var crownT = 0f; var spin = 0f
    fun step(dt: Float) {
        clock += dt; gcd -= dt; for (i in 0 until n) if (cds[i] > 0f) cds[i] -= dt; for (i in buffs.indices) if (buffs[i] > 0f) { buffs[i] -= dt; if (buffs[i] <= 0f) { buffs[i] = 0f; amt[i] = 0f; if (i == VEIL || i == WINGS || i == ECLIPSE) snd(Sfx.CLICK) } }; spin += dt
        if (later.isNotEmpty()) { val l = later.filter { it.first <= clock }; if (l.isNotEmpty()) { later.removeAll(l); for (q in l) q.second() } }
        pastT -= dt; if (pastT <= 0f) { pastT = 0.5f; past.addLast(floatArrayOf(g.hp, g.mana, p.x, p.y, p.z)); while (past.size > 12) past.pollFirst() }
        for (s in streaks) { s.life -= dt; if (s.life <= 0f) streaks.remove(s) }
        // on you
        if (node(School.LIFE, 3) && g.hp < g.maxHp) g.hp = min(g.maxHp.toFloat(), g.hp + g.maxHp * 0.004f * dt)
        if (on(WILD)) { mend(g.maxHp * 0.02f * dt, true); g.hunger = max(g.hunger, 60f); g.thirst = max(g.thirst, 60f); g.warmth = max(g.warmth, 70f) }
        if (on(HASTE)) g.attackCd -= dt * 0.4f; if (on(WINGS)) { if (g.input.jump) p.vy = 5.4f else p.vy = max(p.vy, -1.6f); p.fallSpeed = 0f; if (r.nextFloat() < dt * 24) g.particles.add(Particle(p.x + r.nextFloat() - 0.5f, p.y + 0.2f, p.z + r.nextFloat() - 0.5f, 0f, -1.4f, 0f, 0.7f, 0xFFE0F8FF.toInt(), 0.09f, 0f, true)) } else if (on(FEATHER)) { p.fallSpeed = 0f; p.vy = max(p.vy, -9f) }
        if (on(BRAND) && r.nextFloat() < dt * 16) g.particles.add(Particle(p.x + cos(p.yaw + 0.9f) * 0.5f, p.y + 1f + r.nextFloat() * 0.5f, p.z + sin(p.yaw + 0.9f) * 0.5f, 0f, 1.4f, 0f, 0.4f, 0xFFFF9030.toInt(), 0.08f, -1f, true))
        if (on(HOAR) && r.nextFloat() < dt * 7) g.particles.add(Particle(p.x + r.nextFloat() - 0.5f, p.y + r.nextFloat() * 1.8f, p.z + r.nextFloat() - 0.5f, 0f, -0.3f, 0f, 0.8f, 0xFFE0F8FF.toInt(), 0.06f, 0f, true))
        haloT -= dt; if (haloT <= 0f) { haloT = 0.45f; if (on(HALO)) for (m in foes(p.x, p.z, 3.1f).take(3)) { hurt(m, amt[HALO], make(Sigil.HALO).but(1f)); spray(m.x, m.y + 0.8f, m.z, 4, 0xFFFFF0B0, 2f) }; if (on(SUN)) for (m in foes(p.x, p.z, 6f)) hurt(m, amt[SUN] * 0.55f, make(Sigil.NOON).but(1f), quiet = m.type.boss) }
        if (on(CROWN)) { crownT -= dt; if (crownT <= 0f) { crownT = 1.1f; foes(p.x, p.z, 16f, p.y, 12f).randomOrNull(r)?.let { strikeAt(it.x, it.y, it.z, make(Sigil.CROWN), amt[CROWN], 2.2f); g.sound(Sfx.THUNDER, it.x, it.z, 1.4f) } } }
        if (node(School.LIGHT, 4)) { auraT -= dt; if (auraT <= 0f) { auraT = 1.5f; for (m in foes(p.x, p.z, 5f)) if (m.type in UNRAVELED) { m.burned = max(m.burned, 2f); hexOf(m).bright = 3f } } }
        for (z in zones) { stepZone(z, dt); if (z.done || z.life <= 0f) zones.remove(z) }
        for (s in spirits) stepSpirit(s, dt)
        // what's been found is told when there's a moment to hear it
        if (waiting.isNotEmpty() && g.dialog == null && g.reading == null) { calmT -= dt; if (calmT <= 0f) { calmT = 0.4f; if (g.mobs.none { foe(it) && it.aggro && it.distTo(p) < 13f }) { g.dialog = waiting.poll(); g.sound(Sfx.LEVEL, pitch = 0.9f) } } }
    }
    private fun stepZone(z: Zone, dt: Float) {
        z.life -= dt; z.t += dt; z.tick -= dt; val c = z.c; val beat = z.tick <= 0f; if (beat) z.tick = 0.5f
        when (z.kind) {
            Zone.WALL -> { val cx = cos(z.by); val sz = sin(z.by); if (beat) for (m in foes(z.x, z.z, z.r + 1f, z.y, 4f)) { val dx = m.x - z.x; val dz = m.z - z.z; if (abs(dx * cx + dz * sz) < z.r + m.halfW && abs(-dx * sz + dz * cx) < 1f + m.halfW) hurt(m, z.dmg, c!!) }; if (r.nextFloat() < dt * 34) { val k = (r.nextFloat() - 0.5f) * 2f * z.r; val x = z.x + cx * k; val zz = z.z + sz * k; g.particles.add(Particle(x, z.y + 0.2f, zz, 0f, 2.6f + r.nextFloat() * 2f, 0f, 0.6f, if (r.nextBoolean()) 0xFFFFB040.toInt() else 0xFFFF6A20.toInt(), 0.15f, -1f, true)) }; if (beat) g.glows.add(glow(z.x, z.y + 1f, z.z, 0.6f, 0xFFFF8A30, 9f)) }
            Zone.HAIL, Zone.WINTER -> { if (z.kind == Zone.WINTER) { z.x = p.x; z.y = p.y; z.z = p.z }; if (beat) area(z.x, z.y, z.z, z.r, z.dmg, c!!); var k = (dt * (if (z.kind == Zone.WINTER) 46f else 34f) + r.nextFloat()).toInt(); while (k-- > 0 && g.particles.size < 640) { val a = r.nextFloat() * 6.283f; val d = sqrt(r.nextFloat()) * z.r; g.particles.add(Particle(z.x + cos(a) * d, z.y + 6f + r.nextFloat() * 2f, z.z + sin(a) * d, if (z.kind == Zone.WINTER) 4f else 0f, -11f, 0f, 0.7f, 0xFFE4F6FF.toInt(), if (z.kind == Zone.WINTER) 0.08f else 0.13f, 6f, true)) } }
            Zone.BRIAR -> if (beat) for (m in foes(z.x, z.z, z.r, z.y, 3f)) { hurt(m, z.dmg, c!!); if (!bigOne(m)) hexOf(m).held = max(hexOf(m).held, 0.9f) else m.slowT = max(m.slowT, 1.5f) }
            Zone.GROVE -> { if (beat && g.dist2(p.x, p.z, z.x, z.z) < z.r * z.r && abs(p.y - z.y) < 3f) mend(z.dmg, true); if (beat) for (m in g.mobs) if ((m.tame || m.npc?.following == true || m.side == 1) && !m.dead && m.hp < m.maxHp && g.dist2(m.x, m.z, z.x, z.z) < z.r * z.r) m.hp = min(m.maxHp, m.hp + z.dmg.toInt()); if (r.nextFloat() < dt * 12) { val a = r.nextFloat() * 6.283f; val d = r.nextFloat() * z.r; g.particles.add(Particle(z.x + cos(a) * d, z.y + 0.2f, z.z + sin(a) * d, 0f, 0.9f, 0f, 1.2f, 0xFFA8F0A0.toInt(), 0.08f, -0.2f, true)) } }
            Zone.PLAGUE -> { if (beat) for (m in foes(z.x, z.z, z.r, z.y, 4f)) hurt(m, z.dmg, c!!); if (r.nextFloat() < dt * 26) { val a = r.nextFloat() * 6.283f; val d = r.nextFloat() * z.r; g.particles.add(Particle(z.x + cos(a) * d, z.y + 0.3f + r.nextFloat(), z.z + sin(a) * d, r.nextFloat() - 0.5f, 0.3f, r.nextFloat() - 0.5f, 1.4f, 0xFF9AB838.toInt(), 0.24f, -0.1f, false)) } }
            Zone.MAW -> { for (m in foes(z.x, z.z, z.r, z.y, 8f)) if (!bigOne(m)) { val dx = z.x - m.x; val dz = z.z - m.z; val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.2f); val k = (1.2f - l / z.r * 0.6f) * 42f * dt; m.vx += dx / l * k; m.vz += dz / l * k; hexOf(m).lift = max(hexOf(m).lift, 0.12f); if (l < 1.6f) { m.vx *= 0.7f; m.vz *= 0.7f } }; if (beat) area(z.x, z.y - 1.4f, z.z, z.r * 0.6f, z.dmg, c!!); if (r.nextFloat() < dt * 40) { val a = r.nextFloat() * 6.283f; val d = z.r * 0.8f; g.particles.add(Particle(z.x + cos(a) * d, z.y + r.nextFloat() - 0.5f, z.z + sin(a) * d, -cos(a) * 9f + sin(a) * 3f, 0f, -sin(a) * 9f - cos(a) * 3f, 0.65f, 0xFFB080FF.toInt(), 0.09f, 0f, true)) }; if (z.life - dt <= 0f) { area(z.x, z.y - 1f, z.z, 5f, z.dmg * 3f, c!!, 9f); boom(z.x, z.y, z.z, 5f, 0xFF9A60FF); g.sound(Sfx.EXPLODE, z.x, z.z, 0.6f) } }
            Zone.WHIRL -> { val nx = z.x + z.vx * dt; val nz = z.z + z.vz * dt; val fy = floorAt(nx, z.y + 1.2f, nz); if (fy - z.y > 1.6f) { z.vx = -z.vx; z.vz = -z.vz } else { z.x = nx; z.z = nz; z.y += (fy - z.y) * min(1f, dt * 6f) }; nearest(z.x, z.z, 9f, z.y)?.let { m -> val l = m.distTo2(z.x, z.z).coerceAtLeast(0.5f); z.vx += (m.x - z.x) / l * 5f * dt; z.vz += (m.z - z.z) / l * 5f * dt; val v = sqrt(z.vx * z.vx + z.vz * z.vz); if (v > 4f) { z.vx *= 4f / v; z.vz *= 4f / v } }
                for (m in foes(z.x, z.z, z.r, z.y, 6f)) if (!bigOne(m)) { val a = atan2(m.z - z.z, m.x - z.x) + 1.4f; m.vx = cos(a) * 8f + z.vx; m.vz = sin(a) * 8f + z.vz; m.vy = max(m.vy, 3.4f); hexOf(m).lift = max(hexOf(m).lift, 0.2f) }; if (beat) area(z.x, z.y, z.z, z.r, z.dmg, c!!) }
            Zone.BEACON -> { if (beat) { if (g.dist2(p.x, p.z, z.x, z.z) < z.r * z.r) mend(1f + z.dmg * 0.18f, true); for (m in foes(z.x, z.z, z.r, z.y, 6f)) { hurt(m, z.dmg * (if (m.type in UNRAVELED) 1.8f else 1f), c!!, quiet = true); bolt(z.x, z.y + 3.2f, z.z, m.x, m.y + m.height * 0.6f, m.z, 0xFFFFF0B0, 0.05f, false, 0.3f) }; g.glows.add(glow(z.x, z.y + 3f, z.z, 0.6f, 0xFFFFE890, 11f)) } }
            Zone.COMET -> { val k = (z.life / z.full).coerceIn(0f, 1f); if (r.nextFloat() < dt * 60) g.particles.add(Particle(z.x + k * 14f, z.y + k * 34f, z.z + k * 9f, 2f, 4f, 2f, 0.7f, 0xFFFFA050.toInt(), 0.2f, 0f, true)); if (z.life <= 0f && !z.done) { z.done = true; area(z.x, z.y, z.z, z.r, z.dmg, c!!, 8f); boom(z.x, z.y + 0.5f, z.z, z.r, 0xFFFFA040); spray(z.x, z.y + 0.5f, z.z, 24, 0xFFFFE0A0, 8f); g.shake = max(g.shake, 0.7f); g.sound(Sfx.EXPLODE, z.x, z.z, 0.6f); g.sound(Sfx.BOOM, z.x, z.z, 0.8f) } }
            Zone.SPIKES -> { val reach = z.t / (z.full * 0.7f) * z.r; for (m in foes(p.x, p.z, z.r + 3f, z.y, 5f)) { if (m.id in z.met) continue; val dx = m.x - z.x; val dz = m.z - z.z; val along = dx * z.vx + dz * z.vz; if (along < reach && along > 0f && abs(-dx * z.vz + dz * z.vx) < 1.3f * c!!.wide + m.halfW) { z.met += m.id; hurt(m, z.dmg, c); if (!bigOne(m)) m.vy = 8f } }; if (beat) { g.shake = max(g.shake, 0.15f) } }
            Zone.ROCK -> { val nx = z.x + z.vx * dt; val nz = z.z + z.vz * dt; val fy = floorAt(nx, z.y + 1.5f, nz); if (fy - z.y > 2.2f || !g.world.ready(floor(nx).toInt(), floor(nz).toInt())) z.done = true else { z.x = nx; z.z = nz; z.y += (fy - z.y) * min(1f, dt * 7f) }; for (m in foes(z.x, z.z, z.r, z.y, 6f)) if (z.met.add(m.id)) { hurt(m, z.dmg, c!!); if (!bigOne(m) && !m.dead) { m.vx += z.vx * 1.3f; m.vz += z.vz * 1.3f; m.vy = 9f } }; if (beat) { g.sound(Sfx.STONES, z.x, z.z, 0.5f); g.shake = max(g.shake, 0.2f) }; if (z.done || z.life <= 0f) { z.done = true; spray(z.x, z.y + 1.5f, z.z, 26, 0xFFA08868, 7f); g.sound(Sfx.BOOM, z.x, z.z, 0.7f); area(z.x, z.y, z.z, z.r + 2f, z.dmg * 0.4f, c!!, 7f) } }
            Zone.QUAKE -> g.shake = max(g.shake, 0.25f * z.life)
        }
    }
    private fun Mob.distTo2(x0: Float, z0: Float) = sqrt((x - x0) * (x - x0) + (z - z0) * (z - z0))
    private fun stepSpirit(s: Spirit, dt: Float) {
        s.life -= dt; s.cd -= dt; s.swing = max(0f, s.swing - dt * 3f); val d2p = g.dist2(s.x, s.z, p.x, p.z)
        if (s.life <= 0f || s.hp <= 0f || g.dead) { spirits.remove(s); spray(s.x, s.y + 0.8f, s.z, 16, s.c.s.color, 3f); if (s.kind == Spirit.MIRROR) { area(s.x, s.y, s.z, 4.5f * s.c.wide, s.dmg, s.c, 5f); boom(s.x, s.y + 0.8f, s.z, 4.5f, 0xFFE0F8FF); g.sound(Sfx.ICE, s.x, s.z, 1.2f) }; return }
        if (s.kind == Spirit.MIRROR) return
        if (d2p > 26f * 26f || abs(s.y - p.y) > 14f || s.stuck > 2.5f) { s.stuck = 0f; val a = r.nextFloat() * 6.283f; val x = p.x + cos(a) * 1.6f; val z = p.z + sin(a) * 1.6f; val y = floorAt(x, p.y + 0.6f, z); if (s.free(g.world, x, y, z) && abs(y - p.y) < 3f) { s.x = x; s.y = y; s.z = z } else { s.x = p.x; s.y = p.y; s.z = p.z }; s.vx = 0f; s.vz = 0f; s.vy = 0f }
        val m = s.foe?.takeIf { foe(it) && g.dist2(it.x, it.z, p.x, p.z) < 22f * 22f } ?: foes(s.x, s.z, 15f, s.y, 9f).filter { g.dist2(it.x, it.z, p.x, p.z) < 20f * 20f && (it.aggro || it.distTo(p) < 12f) }.minByOrNull { g.dist2(it.x, it.z, s.x, s.z) }; s.foe = m
        val gx: Float; val gz: Float; val stop: Float; if (m != null) { gx = m.x; gz = m.z; stop = if (s.far) 8f else 1.1f + m.halfW } else { val a = p.yaw + 2.4f + (s.id % 4) * 0.7f; gx = p.x + cos(a) * 2.2f; gz = p.z + sin(a) * 2.2f; stop = 0.7f }
        val dx = gx - s.x; val dz = gz - s.z; val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f); val v = when (s.kind) { Spirit.WOLF -> 8.4f; Spirit.GOLEM -> 4.6f; Spirit.BEAR -> 6.2f; else -> 6.4f }; val w = if (d > stop) v else 0f
        s.vx += (dx / d * w - s.vx) * min(1f, dt * 9f); s.vz += (dz / d * w - s.vz) * min(1f, dt * 9f); if (d > 0.4f) { var q = atan2(dz, dx) - s.yaw; while (q > PI) q -= 2 * PI.toFloat(); while (q < -PI) q += 2 * PI.toFloat(); s.yaw += q * min(1f, dt * 10f) }
        s.vy -= 26f * dt; val stopd = s.move(g.world, dt); if (s.inWater) s.vy = max(s.vy, 2.5f); if (stopd && w > 0f) { s.stuck += dt; if (s.onGround) s.vy = 8.5f } else s.stuck = 0f; if (!g.world.ready(floor(s.x).toInt(), floor(s.z).toInt())) s.vy = 0f; s.phase += sqrt(s.vx * s.vx + s.vz * s.vz) * dt * 2.4f
        if (m != null && s.cd <= 0f) {
            if (s.far && d < 15f) { s.cd = 1.25f; s.swing = 1f; shoot(s.c, s.dmg, 22f, from = floatArrayOf(s.x, s.y + 1f, s.z), at = m); g.sound(if (s.kind == Spirit.LIZARD) Sfx.FIRE else Sfx.BOLT, s.x, s.z, 1.2f) }
            else if (!s.far && d < stop + 0.9f && abs(m.y - s.y) < 3.5f) { s.cd = if (s.kind == Spirit.WOLF) 0.8f else if (s.kind == Spirit.GOLEM) 1.7f else 1.15f; s.swing = 1f; hurt(m, s.dmg, s.c); g.sound(if (s.kind == Spirit.GOLEM) Sfx.THUD else Sfx.SLASH, m.x, m.z, 0.9f); if (s.kind == Spirit.GOLEM && !bigOne(m) && !m.dead) { m.vy = 6f; m.vx += dx / d * 8f; m.vz += dz / d * 8f; for (o in foes(m.x, m.z, 2.6f, m.y)) if (o !== m) hurt(o, s.dmg * 0.5f, s.c) } } }
    }
    /** What a foe goes for: usually you. */
    fun prey(m: Mob): Body { if (spirits.isEmpty() || m.type.boss) return p; var b: Body = p; var bd = m.distTo(p) - (if (on(VEIL)) -30f else 0f); for (s in spirits) { val k = sqrt(g.dist2(s.x, s.z, m.x, m.z)); if (k > 15f || abs(s.y - m.y) > 6f) continue; val q = if (s.loud) k * 0.45f - 2f else k + 4f; if (q < bd) { bd = q; b = s } }; return b }
    fun bitten(s: Spirit, m: Mob, d: Int) { s.hp -= if (s.kind == Spirit.MIRROR) 99f else d.toFloat(); spray(s.x, s.y + 0.9f, s.z, 5, s.c.s.color, 2f); if (s.kind == Spirit.MIRROR) s.life = min(s.life, 0.01f) }
    /** What spells are doing to something, this moment. True if it isn't going to be doing anything else. */
    fun hold(m: Mob, dt: Float): Boolean {
        val h = m.hex ?: return false; if (m.dead) return false; if (!h.any) { m.hex = null; return false }
        h.chillT -= dt; if (h.chillT <= 0f) h.chill = 0; h.shock -= dt; h.bright -= dt; h.fray -= dt; h.numb -= dt; h.held -= dt; h.reel -= dt; h.lift -= dt; h.fear -= dt; h.curse -= dt; h.sap -= dt; val wasF = h.frozen; h.frozen -= dt; if (wasF > 0f && h.frozen <= 0f) spray(m.x, m.y + m.height * 0.5f, m.z, 8, 0xFFD8F4FF, 2f)
        if (h.sap > 0f && h.sapD > 0f || h.curse > 0f && h.curseD > 0f) { h.acc += dt * ((if (h.sap > 0f) h.sapD else 0f) + (if (h.curse > 0f) h.curseD else 0f)); if (h.acc >= 1f && clock % 0.5f < dt) { val k = h.acc.toInt(); h.acc -= k; m.hp -= k; m.hurt = 0.08f; g.pop(m.x, m.y + m.height + 0.1f, m.z, "$k", if (h.sap > 0f) 0xFFA0D050.toInt() else 0xFFB080E0.toInt()); if (m.hp <= 0) { g.kill(m); return false } } } else h.acc = 0f
        if (r.nextFloat() < dt * 7f && g.particles.size < 500) { val col = if (h.curse > 0f) 0xFF8A5AD0 else if (h.sap > 0f) 0xFF8AC040 else if (h.shock > 0f) 0xFFFFF070 else if (h.bright > 0f) 0xFFFFF4C0 else if (h.fray > 0f) 0xFFFF90C8 else 0L; if (col != 0L) g.particles.add(Particle(m.x + (r.nextFloat() - 0.5f) * m.halfW * 2.4f, m.y + r.nextFloat() * m.height, m.z + (r.nextFloat() - 0.5f) * m.halfW * 2.4f, 0f, 1f, 0f, 0.5f, col.toInt(), 0.07f, -0.5f, true)) }
        if (on(STILL) && foe(m) && !bigOne(m)) h.frozen = max(h.frozen, 0.2f)
        if (g.foes.moves(m)) return false
        fun drift(k: Float) { m.hurt -= dt; m.attackAnim = (m.attackAnim - dt * 3f).coerceAtLeast(0f); m.vx *= 1f - min(1f, dt * k); m.vz *= 1f - min(1f, dt * k); if (!m.type.flier || h.lift <= 0f) m.vy -= 24f * dt; if (m.inWater) m.vy = max(m.vy, -1.5f); m.move(g.world, dt) }
        if (h.frozen > 0f) { drift(9f); return true }
        if (h.kin > 0f) { h.kin -= dt; h.kinCd -= dt; m.aggro = false; m.hurt -= dt; m.attackAnim = (m.attackAnim - dt * 3f).coerceAtLeast(0f); val t = foes(m.x, m.z, 15f, m.y).filter { it !== m }.minByOrNull { g.dist2(it.x, it.z, m.x, m.z) }; val gx = t?.x ?: (p.x - cos(p.yaw) * 2.4f); val gz = t?.z ?: (p.z - sin(p.yaw) * 2.4f); walk(m, gx, gz, m.type.speed * 1.15f, if (t != null) 0.7f + t.halfW + m.halfW else 1.6f, dt)
            if (t != null && h.kinCd <= 0f && m.distTo(t) < 1.5f + t.halfW + m.halfW) { h.kinCd = 1.1f; m.attackAnim = 1f; hurt(t, max(m.type.damage * 2.2f, might() * 0.8f), make(Sigil.KINSHIP), status = false); if (!t.dead) t.target = m }; if (r.nextFloat() < dt * 3) g.particles.add(Particle(m.x, m.y + m.height + 0.3f, m.z, 0f, 0.8f, 0f, 0.9f, 0xFFFF90B8.toInt(), 0.1f, 0f, true)); if (h.kin <= 0f) { g.say("${m.title} remembers itself."); m.aggro = true }; return true }
        if (h.hare > 0f) { h.hare -= dt; m.hurt -= dt; m.wanderT -= dt; if (m.wanderT <= 0f) { m.wanderT = 0.5f + r.nextFloat(); m.wanderYaw = r.nextFloat() * 6.283f }; walk(m, m.x + cos(m.wanderYaw) * 4f, m.z + sin(m.wanderYaw) * 4f, 3f, 0f, dt); if (m.onGround && r.nextFloat() < dt * 3) m.vy = 5f; if (h.hare <= 0f) spray(m.x, m.y + 0.8f, m.z, 14, 0xFFFFC0E8, 3f); return true }
        if (h.lift > 0f) { m.hurt -= dt; m.vy -= 9f * dt; m.move(g.world, dt); m.yaw += dt * 9f; return true }
        if (h.reel > 0f) { drift(5f); return true }
        if (h.held > 0f) { m.vx = 0f; m.vz = 0f; if (m.distTo(p) > 2.2f + m.halfW) { drift(12f); return true } }
        if (h.fear > 0f) { m.hurt -= dt; val dx = m.x - p.x; val dz = m.z - p.z; val l = sqrt(dx * dx + dz * dz).coerceAtLeast(0.2f); walk(m, m.x + dx / l * 5f, m.z + dz / l * 5f, m.type.speed * 1.3f, 0f, dt); return true }
        return false
    }
    private fun walk(m: Mob, x: Float, z: Float, v: Float, stop: Float, dt: Float) { val dx = x - m.x; val dz = z - m.z; val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f); val w = if (d > stop) v * (if (m.slowT > 0f) 0.6f else 1f) else 0f; m.vx += (dx / d * w - m.vx) * min(1f, dt * 8f); m.vz += (dz / d * w - m.vz) * min(1f, dt * 8f); m.yaw = atan2(dz, dx); m.vy -= 24f * dt; val b = m.move(g.world, dt); if (b && m.onGround && w > 0f) m.vy = 8f; if (m.inWater) m.vy = max(m.vy, 2f); m.walkPhase += sqrt(m.vx * m.vx + m.vz * m.vz) * dt * 2.4f }
    /** Something is about to hurt you. What gets through? */
    fun shield(d0: Float, by: String): Float {
        var d = d0; if (on(AEGIS)) { nearest(p.x, p.z, 7f)?.let { m -> hurt(m, amt[AEGIS], make(Sigil.AEGIS)); bolt(p.x, p.y + 1.1f, p.z, m.x, m.y + m.height * 0.6f, m.z, 0xFFFFF4D0, 0.08f, false) }; g.sound(Sfx.CLANG, pitch = 1.4f); g.pop(p.x, p.y + 2.2f, p.z, "Aegis!", 0xFFFFF4D0.toInt()); return 0f }
        if (node(School.STONE, 1)) d *= 0.92f; if (node(School.STONE, 4) && g.hp < g.maxHp / 3f) d *= 0.5f
        if (on(HOAR)) { d *= 0.65f; nearest(p.x, p.z, 4f)?.let { val c = make(Sigil.HOAR); hurt(it, amt[HOAR], c) } }
        if (on(STONE) && amt[STONE] > 0f) { val k = min(d, amt[STONE]); amt[STONE] -= k; d -= k; g.sound(Sfx.STONES, pitch = 1.3f); if (amt[STONE] <= 0f) { buffs[STONE] = 0f; g.say("The last of the stone comes away.") } }
        return d
    }
    val stone get() = if (on(STONE)) amt[STONE].toInt() else 0
    /** Would have died. Did you? */
    fun saved(): Boolean { if (!on(PHOENIX)) return false; val a = amt[PHOENIX]; buffs[PHOENIX] = 0f; g.hp = g.maxHp * 0.7f; g.mana = max(g.mana, g.maxMana * 0.5f); g.graceT = max(g.graceT, 2.5f); val c = make(Sigil.PHOENIX); area(p.x, p.y, p.z, 9f, a, c, 10f); boom(p.x, p.y + 1f, p.z, 9f, 0xFFFF9040); g.flash = max(g.flash, 0.7f); g.shake = max(g.shake, 0.4f); snd(Sfx.EXPLODE, 0.7f); snd(Sfx.HEAL, 0.6f); g.say("Second Morning. You get up."); return true }
    /** A blow from what's in your hand, with whatever's burning on it. */
    fun blade(m: Mob): Float { buffs[VEIL] = 0f; val h = m.hex; var k = 1f; if (h != null) { if (h.frozen > 0f && node(School.FROST, 3)) k *= 1.5f; if (h.curse > 0f) k *= 1.2f }; if (on(WILD)) k *= 1.25f; return k }
    fun struck(m: Mob, dealt: Int) { if (on(BRAND) && !m.dead) hurt(m, amt[BRAND], make(Sigil.BRAND)); if (on(ECLIPSE)) mend(min(dealt * 0.12f, g.maxHp * 0.06f), true) }
    /** Something has fallen. */
    fun fell(m: Mob) {
        if (m.type.animal || m.type.person) return; fallen.addLast(floatArrayOf(m.x, m.y, m.z, clock)); while (fallen.size > 10) fallen.pollFirst(); val near = m.distTo(p) < 24f; if (!near) return
        if (node(School.SHADOW, 4)) g.mana = min(g.maxMana.toFloat(), g.mana + 5f)
        val h = m.hex; if (h != null && h.curse > 0f && node(School.SHADOW, 3)) foes(m.x, m.z, 7f, m.y).filter { it !== m && (it.hex?.curse ?: 0f) <= 0f }.minByOrNull { g.dist2(it.x, it.z, m.x, m.z) }?.let { o -> val q = hexOf(o); q.curse = max(6f, h.curse); q.curseD = h.curseD; bolt(m.x, m.y + 1f, m.z, o.x, o.y + 1f, o.z, 0xFF9A70E0, 0.07f, false) }
        if (m.burned > 0f && node(School.FLAME, 3) && !hush) { val c = make(Sigil.CINDER); later += (clock + 0.12f) to { for (o in foes(m.x, m.z, 3.6f, m.y)) { hurt(o, might() * 0.8f, c, School.FLAME, false); o.burned = max(o.burned, 4f) }; boom(m.x, m.y + 0.8f, m.z, 3f, 0xFFFF9040) } }
        if (m.champion && r.nextFloat() < 0.09f) { if (r.nextFloat() < 0.6f) rune("${m.title} was wearing it round its neck.") else find(Where.CACHE, "${m.title} was carrying something it didn't understand.", 3) }
    }
    /** Everything that goes when you go somewhere else. */
    fun clear() { zones.clear(); spirits.clear(); streaks.clear(); later.clear(); past.clear(); fallen.clear() }
    fun status(): List<Triple<String, Int, Long>> { val l = ArrayList<Triple<String, Int, Long>>(); for (i in 0 until WIND) if (buffs[i] > 0f && i != STONE) l += Triple(NAMES[i], (buffs[i] + 0.99f).toInt(), HUES[i]); if (stone > 0) l += Triple("Stoneskin $stone", 0, HUES[STONE]); return l }

    // ------------------------------------------------------------------ kept
    fun write(o: DataOutputStream) { o.writeInt(1); o.writeInt(n); for (v in used) o.writeInt(v); for (v in set) o.writeInt(v); o.writeInt(runes); o.writeInt(nodes.size); for (v in nodes) o.writeInt(v); o.writeInt(SLOTS); for (v in slots) o.writeInt(v); val k = knot; o.writeBoolean(k != null); if (k != null) { for (v in k) o.writeFloat(v); o.writeLong(knotW) }; o.writeFloat(buffs[PHOENIX]); o.writeFloat(amt[PHOENIX]) }
    var loaded = false
    fun read(i: DataInputStream) { loaded = true; i.readInt(); val k = i.readInt(); for (q in 0 until k) { val v = i.readInt(); if (q < n) used[q] = v }; for (q in 0 until k) { val v = i.readInt(); if (q < n) set[q] = v }; runes = i.readInt(); repeat(i.readInt()) { q -> val v = i.readInt(); if (q < nodes.size) nodes[q] = v }; repeat(i.readInt()) { q -> val v = i.readInt(); if (q < SLOTS) slots[q] = if (v in 0 until n && g.ranks[v] > 0) v else -1 }; if (i.readBoolean()) { knot = floatArrayOf(i.readFloat(), i.readFloat(), i.readFloat()); knotW = i.readLong() }; buffs[PHOENIX] = i.readFloat(); amt[PHOENIX] = i.readFloat(); if (slots[0] < 0 && g.spell >= 0) slots[0] = g.spell }
}
