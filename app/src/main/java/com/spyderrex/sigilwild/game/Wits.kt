package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.Sanctum
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class Question(val ask: String, val answers: List<String>, val right: Int, val why: String)

/**
 * Everything that wants an answer: the Hall of Riddles, the Thinking Stones out in the wild, and anybody in town with a question and
 * nothing better to do. Sums are made up as they're asked, puzzles are built fresh each time, so there's always another.
 */
class Wits(private val g: Game) {
    companion object {
        val topics = listOf("Numbers", "Nature and science", "The sky and beyond", "Lands and seas", "Long ago", "Books, words and myths", "Riddles", "This world of yours")
        val ranks = listOf("Asker of Questions" to 0, "Apprentice" to 60, "Scholar" to 180, "Reader of Runes" to 400, "Magister" to 800, "Loremaster" to 1500, "Sage" to 2600, "Oracle" to 4200)
        const val CELL = 150
    }
    /** What you've earned by thinking, all told; how many of each; and the longest run without a slip. */
    @Volatile var insight = 0; var best = 0; val right = IntArray(9); val asked = IntArray(9)
    val rank get() = ranks.indexOfLast { insight >= it.second }.coerceAtLeast(0)
    /** What a good head is worth in the field: a little more learned from everything. */
    val lift get() = 1f + rank * 0.03f
    fun tier() = min(6, 1 + rank)
    private fun earn(n: Int) { val was = rank; insight += n; if (rank > was) { if (rank % 2 == 0) g.arcana.find(Where.RIDDLE, "The Riddlemaster has been waiting to see if anybody would get this far.") else g.arcana.rune("The Riddlemaster gives it to you without a word, which isn't like him."); g.sound(Sfx.LEVEL); g.say("They call you ${ranks[rank].first} now. You learn ${rank * 3}% faster from everything you do."); g.give(I.AETHER, rank); g.saveRequested = true } }

    // ------------------------------------------------------------------ questions
    private val seen = ArrayDeque<String>()
    private fun lines(t: Int) = when (t) { 1 -> Trivia.science; 2 -> Trivia.space; 3 -> Trivia.lands; 4 -> Trivia.past; 5 -> Trivia.books; else -> Trivia.riddles }.lines()
    private fun shuffled(ask: String, right: String, wrong: List<String>, why: String, r: Random): Question { val l = (wrong.filter { it != right }.distinct().take(3) + right).shuffled(r); return Question(ask, l, l.indexOf(right), why) }
    fun make(topic: Int, tier: Int, r: Random = g.rnd): Question {
        if (topic == 0) return sum(tier, r); if (topic == 7) return world(r)
        val hard = when { tier <= 1 -> if (r.nextFloat() < 0.7f) 1 else 2; tier <= 3 -> if (r.nextFloat() < 0.65f) 2 else if (r.nextBoolean()) 1 else 3; else -> if (r.nextFloat() < 0.6f) 3 else 2 }
        val all = lines(topic).map { it.split("|") }; val pool = all.filter { it[0].toInt() == hard }.ifEmpty { all }; val fresh = pool.filter { it[1] !in seen }.ifEmpty { all.filter { it[1] !in seen } }.ifEmpty { pool }
        val q = fresh.random(r); seen.addLast(q[1]); while (seen.size > 160) seen.removeFirst()
        if (topic == 6) return shuffled("\"${q[1]}\"\n\nWhat is it?", q[2], all.filter { it[2] != q[2] }.shuffled(r).map { it[2] }, "", r)
        return shuffled(q[1], q[2], q.subList(3, 6), q.getOrElse(6) { "" }, r)
    }
    /** A sum nobody has ever been asked before, probably. */
    private fun sum(tier: Int, r: Random): Question {
        fun num(ask: String, a: Int, why: String = "", near: List<Int> = emptyList()): Question { val s = max(1, abs(a) / 10); val w = (near + listOf(a + 1, a - 1, a + 2 * s, a - 2 * s, a + 10, a - 10, a + s, a - s, a + 3).shuffled(r)).filter { it != a && (it >= 0 || a < 0) }.distinct(); return shuffled(ask, "$a", w.take(3).map { "$it" }, why, r) }
        val who = listOf("Ada", "Bram", "Nell", "Tobin", "Ulla", "Osk", "Wren", "Jory").random(r); val kinds = when { tier <= 1 -> 0..5; tier <= 3 -> 2..12; else -> 6..17 }
        return when (kinds.random(r)) {
            0 -> { val a = r.nextInt(12, 90); val b = r.nextInt(8, 60); num("What is $a + $b?", a + b) }
            1 -> { val a = r.nextInt(30, 99); val b = r.nextInt(6, 29); num("What is $a − $b?", a - b) }
            2 -> { val a = r.nextInt(3, 13); val b = r.nextInt(3, 13); num("What is $a × $b?", a * b, near = listOf(a * (b + 1), (a - 1) * b)) }
            3 -> { val a = r.nextInt(3, 12); val b = r.nextInt(3, 12); num("$who shares ${a * b} loaves evenly between $a families. How many does each get?", b) }
            4 -> { val a = r.nextInt(2, 20); val d = r.nextInt(2, 9); num("What comes next?  $a, ${a + d}, ${a + 2 * d}, ${a + 3 * d}, …", a + 4 * d, "It goes up by $d each time.") }
            5 -> { val a = r.nextInt(3, 9); val b = r.nextInt(5, 13); val c = r.nextInt(2, 9); num("$who fills $a crates with $b apples each, and eats $c on the way. How many apples arrive?", a * b - c, near = listOf(a * b, a * b + c)) }
            6 -> { val a = r.nextInt(1, 5); val m = r.nextInt(2, 4); val l = generateSequence(a) { it * m }.take(6).toList(); num("What comes next?  ${l.take(5).joinToString(", ")}, …", l[5], "Each is $m times the one before.") }
            7 -> { val p = listOf(10, 20, 25, 50, 75, 5, 30, 40).random(r); val b = r.nextInt(2, 21) * 20; num("What is $p% of $b?", b * p / 100) }
            8 -> { val h = r.nextInt(2, 9); val m = listOf(15, 20, 35, 40, 45, 50).random(r); val add = listOf(25, 35, 50, 70, 85).random(r); val t = h * 60 + m + add; val f = { q: Int -> "${q / 60}:${(q % 60).toString().padStart(2, '0')}" }; shuffled("The train leaves at ${f(h * 60 + m)} and takes $add minutes. When does it arrive?", f(t), listOf(f(t + 10), f(t - 10), f(t + 60), f(t - 5)).shuffled(r), "", r) }
            9 -> { val x = r.nextInt(2, 13); val a = r.nextInt(2, 9); val b = r.nextInt(3, 30); num("I think of a number, multiply it by $a and add $b. I get ${a * x + b}. What was the number?", x, "(${a * x + b} − $b) ÷ $a.") }
            10 -> { val a = r.nextInt(4, 15); val b = r.nextInt(3, 12); if (r.nextBoolean()) num("A field is $a paces long and $b paces wide. How many paces of fence go all the way round?", 2 * (a + b), near = listOf(a * b, a + b)) else num("A floor is $a paces by $b paces. How many square tiles, one pace each, will cover it?", a * b, near = listOf(2 * (a + b), a + b)) }
            11 -> { val l = List(3) { r.nextInt(4, 22) }; val s = l.sum(); val c = (3 - s % 3) % 3; val q = listOf(l[0], l[1], l[2] + c); num("Three people are ${q[0]}, ${q[1]} and ${q[2]} days from home. What's the average?", q.sum() / 3) }
            12 -> { val a = r.nextInt(17, 90); val b = r.nextInt(3, 10); num("$a eggs go into boxes of $b. How many are left over?", a % b, near = listOf(a / b, b - a % b)) }
            13 -> { val a = r.nextInt(1, 6); val b = a + r.nextInt(1, 6); val l = arrayListOf(a, b); while (l.size < 7) l += l[l.size - 1] + l[l.size - 2]; num("What comes next?  ${l.take(6).joinToString(", ")}, …", l[6], "Each is the two before it, added together.") }
            14 -> { val n = r.nextInt(4, 13); if (r.nextBoolean()) num("What is $n squared?", n * n, "$n × $n.", listOf(n * 2, n * (n + 1))) else num("What is the square root of ${n * n}?", n) }
            15 -> { val a = r.nextInt(12, 40); val b = r.nextInt(11, 30); num("What is $a × $b?", a * b, near = listOf(a * b + 10, a * b - a, a * b + b)) }
            16 -> { val a = r.nextInt(2, 8); val b = r.nextInt(2, 8); val q = r.nextInt(2, 7); num("What is $a + $b × $q?", a + b * q, "The multiplying comes first.", listOf((a + b) * q)) }
            else -> { val v = r.nextInt(3, 9) * 10; val t = r.nextInt(2, 6); if (r.nextBoolean()) num("A skimmer flies $v paces a second. How far does it go in $t minutes?", v * t * 60, near = listOf(v * t, v * t * 6)) else { val f = r.nextInt(2, 6); shuffled("You roll one fair six-sided die. What's the chance of rolling $f or higher?", odds(7 - f), listOf(odds(6 - f), odds(8 - f), odds(f), "1 in 12").filter { it != odds(7 - f) }, "", r) } }
        }
    }
    private fun odds(n: Int): String { val k = n.coerceIn(1, 6); val d = listOf(6, 3, 2, 1).first { k % it == 0 && 6 % it == 0 }; return if (k == 6) "Certain" else "${k / d} in ${6 / d}" }
    /** Things you'd know if you'd been paying attention out there. */
    private fun world(r: Random): Question {
        val rec = Recipes.all.filter { it.inputs.size >= 2 }
        return when (r.nextInt(5)) {
            0, 1 -> { val q = rec.random(r); val need = q.inputs.map { it.first }; val a = need.random(r); val no = rec.flatMap { it.inputs.map { p -> p.first } }.distinct().filter { it !in need }.shuffled(r).take(3); shuffled("Which of these goes into making ${g.towns.article(I.name(q.out).lowercase())}?", I.name(a), no.map { I.name(it) }, "It takes ${q.inputs.joinToString(", ") { (i, n) -> "$n ${I.name(i)}" }}.", r) }
            2 -> { val p = Plan.entries.filter { it.housing > 0 }.random(r); shuffled("How many people does ${g.towns.article(p.title)} house?", "${p.housing}", listOf(p.housing + 1, p.housing + 2, p.housing * 2, max(1, p.housing - 1), p.housing + 5).filter { it != p.housing }.shuffled(r).map { "$it" }, "", r) }
            3 -> { val t = Trade.entries.random(r); shuffled("Who does this for a town: \"${t.desc}\"", t.title, Trade.entries.filter { it != t }.shuffled(r).map { it.title }, "", r) }
            else -> { val k = r.nextInt(1, Settlement.levels.size - 1); shuffled("What does ${g.towns.article(Settlement.levels[k])} grow into?", Settlement.levels[k + 1], Settlement.levels.filterIndexed { i, _ -> i != k + 1 && i != k }.shuffled(r), "", r) }
        }
    }

    // ------------------------------------------------------------------ being asked
    private var run = 0; private var candles = 0; private var won = 0
    private fun prize(tier: Int, streak: Int) = 3 + tier * 2 + min(12, streak)
    /** An answer in the middle of a sentence. */
    private fun soft(s: String) = if (listOf("A ", "An ", "The ", "Your ").any { s.startsWith(it) }) s.replaceFirstChar { it.lowercase() } else s
    /** The Hall of Riddles. */
    fun hall() {
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); g.bump("hall")
        if (g.stat("wits_day") != g.day) opts += "✦ Today's three questions" to { _: Game -> begin(8, true) }
        opts += "Ask me something" to { _: Game -> subjects() }
        opts += "Give me a puzzle to solve" to { _: Game -> puzzles() }
        opts += "How am I doing?" to { _: Game -> report() }
        opts += "Another time" to { q: Game -> q.dialog = null }
        val open = listOf("\"Sit, sit. Not there, that's an unfinished one.\"", "\"Ah. You've got the look. Somebody's asked you something and it's still rattling about.\"", "\"I've been asking questions in this room for a very long time. I've been right about nearly half of them.\"")[g.day % 3]
        g.dialog = Dialog("The Hall of Riddles", "Light comes down through the glass in one long piece. The Riddlemaster doesn't look up.\n\n$open\n\n(${ranks[rank].first}  ·  $insight insight" + (if (rank < ranks.size - 1) "  ·  ${ranks[rank + 1].first} at ${ranks[rank + 1].second}" else "") + ")", opts, 0xFFC8A8FF)
    }
    private fun subjects() { g.dialog = Dialog("What about?", "\"Pick your ground. Three candles: one goes out for every wrong answer. When they're all out, so are you.\"\n\nEach right answer is worth more than the last.", (listOf("A bit of everything" to { _: Game -> begin(8, false) }) + topics.mapIndexed { i, s -> s to { _: Game -> begin(i, false) } } + ("Back" to { _: Game -> hall() })), 0xFFC8A8FF) }
    private fun puzzles() { g.dialog = Dialog("Something for the hands", "\"These don't talk. I find that restful.\"\n\nThere's a shelf of them, and every time you look there's a new one on it.", (listOf("Surprise me" to { q: Game -> q.dialog = null; open(q.rnd.nextInt(Board.KINDS), tier(), HALL) }) + Board.names.mapIndexed { i, s -> s to { q: Game -> q.dialog = null; open(i, tier(), HALL) } } + ("Back" to { _: Game -> hall() })), 0xFFC8A8FF) }
    private fun report() { val a = asked.sum(); g.dialog = Dialog("How you're doing", "${ranks[rank].first}, with $insight insight.\n\n" + (if (rank > 0) "You learn ${rank * 3}% faster from everything you do.\n\n" else "") + "Questions answered: ${right.take(8).sum()} right of $a.\nPuzzles solved: ${right[8]}.\nLongest run without a slip: $best." + topics.indices.filter { asked[it] >= 4 }.maxByOrNull { right[it] * 100 / asked[it] }?.let { "\n\n\"You're strongest on ${topics[it].lowercase()}. I'd have guessed something else.\"" }.orEmpty(), listOf("Back" to { _: Game -> hall() }), 0xFFC8A8FF) }
    /** topic 8: anything. `day`: the three for today, and no more. */
    private var topic = 8; private var daily = false; private var left = 0
    private fun begin(t: Int, day: Boolean) { topic = t; daily = day; run = 0; won = 0; candles = 3; left = if (day) 3 else 999; if (day) g.stats["wits_day"] = g.day; next() }
    private fun next() {
        val t = if (topic == 8) g.rnd.nextInt(8) else topic; val lv = min(6, tier() + run / 5); val q = make(t, lv); left--
        val head = if (daily) "Question ${3 - left} of 3" else topics[t]; val tell = if (daily) "" else "${"🕯".repeat(candles)}   ${if (run > 0) "$run in a row" else ""}\n\n"
        g.dialog = Dialog(head, tell + q.ask, q.answers.mapIndexed { i, s -> s to { _: Game -> judge(t, lv, q, i) } } + ("Enough for now" to { _: Game -> finish() }), 0xFFC8A8FF)
    }
    private fun judge(t: Int, lv: Int, q: Question, i: Int) {
        asked[t]++; val ok = i == q.right
        if (ok) { right[t]++; run++; best = max(best, run); val p = prize(lv, run) * (if (daily) 3 else 1); won += p; g.give(I.SILVER, p); earn(2 + lv); g.sound(Sfx.CHIME, pitch = 1f + min(12, run) * 0.05f) } else { run = 0; if (!daily) candles--; g.sound(Sfx.NO) }
        val say = if (ok) listOf("\"Yes.\"", "\"Just so.\"", "\"Quick. I like quick.\"", "\"Hm! Yes.\"", "\"That's the one.\"").random(g.rnd) else "\"No. ${listOf("Good, though.", "I'd have liked it to be.", "Everybody says that.", "Not even on a holiday.").random(g.rnd)}\"\n\nIt's ${soft(q.answers[q.right])}."
        val more = if (daily) left > 0 else candles > 0
        g.dialog = Dialog(if (ok) "Right" else "Not that", say + (if (q.why.isNotEmpty()) "\n\n${q.why}" else ""), if (more) listOf("Next question" to { _: Game -> next() }, "Enough for now" to { _: Game -> finish() }) else listOf("And that's that" to { _: Game -> finish() }), if (ok) 0xFF9AE08A else 0xFFFF9A8A)
    }
    private fun finish() { g.saveRequested = true; g.dialog = if (won == 0 && asked.sum() > 0) null else Dialog("The Hall of Riddles", "You go away with $won silver, and something to think about.\n\n\"Come back when you've forgotten the easy ones.\"", listOf("I will" to { q: Game -> q.dialog = null }), 0xFFC8A8FF); if (daily && won > 0) g.give(I.GLIMMER, 2) }

    /** Somebody in town has been saving one up. */
    private val told = HashMap<Int, Int>()
    fun fromNeighbor(n: Npc): Pair<String, (Game) -> Unit>? { if (told[n.look] == g.day || n.small) return null; return "Go on, ask me something" to { q: Game -> told[n.look] = q.day; one(n.first, 0xFF7AD86A, if (g.rnd.nextFloat() < 0.5f) 6 else listOf(0, 1, 2, 3, 4, 5, 7).random(g.rnd), "I've been saving this one.") { q.give(I.SILVER, 8 + tier() * 2); if (g.rnd.nextFloat() < 0.3f) q.give(listOf(I.HONEYCAKE, I.BREAD, I.GLIMMER, I.STEW).random(g.rnd), 1); g.love.bond(n)?.let { it.hearts = min(100, it.hearts + 1) } } } }
    fun fromChild(name: String) = one(name, 0xFFFFC890, if (g.rnd.nextFloat() < 0.7f) 6 else 0, "This one's REALLY hard.", 1) { g.gainXp(3); g.give(I.DUSKBERRY, 2) }
    /** Somebody with a question of their own, and something to give for the answer. */
    fun put(name: String, color: Long, t: Int, lead: String, prize: () -> Unit) = one(name, color, t, lead, tier(), prize)
    private fun one(name: String, color: Long, t: Int, lead: String, lv: Int = tier(), prize: () -> Unit) {
        val q = make(t, lv)
        g.dialog = Dialog(name, "\"$lead\"\n\n${q.ask}", q.answers.mapIndexed { i, s -> s to { _: Game -> asked[t]++; val ok = i == q.right; if (ok) { right[t]++; earn(2); g.sound(Sfx.CHIME); prize() } else g.sound(Sfx.NO)
            g.dialog = Dialog(name, (if (ok) "\"${listOf("How did you KNOW that?", "Oh, you've heard it.", "Yes! I'll have to find a better one.").random(g.rnd)}\"" else "\"Ha! No. It's ${soft(q.answers[q.right])}.\"") + (if (q.why.isNotEmpty()) "\n\n${q.why}" else ""), listOf("Good one" to { z: Game -> z.dialog = null }), color) } } + ("I give up" to { z: Game -> z.dialog = Dialog(name, "\"It's ${soft(q.answers[q.right])}!\"", listOf("Of course it is" to { y: Game -> y.dialog = null }), color) }), color)
    }

    // ------------------------------------------------------------------ puzzles
    @Volatile var board: Board? = null; private var where = 0L; private var hints = 0; private var paid = false; private var kind = 0
    private val HALL = 0L
    fun open(k: Int, tier: Int, at: Long) { kind = k; where = at; hints = 0; paid = false; board = Board.make(k, tier, Random(g.rnd.nextInt())) }
    val hintCost get() = if (hints == 0) 0 else 4 * hints
    fun hint() { val b = board ?: return; if (b.solved || b.lost) return; val c = hintCost; if (c > 0 && g.craftHave(I.SILVER) < c) { g.say("Another hint is $c silver."); return }; if (b.hint()) { if (c > 0) g.takeForCraft(I.SILVER, c); hints++; g.sound(Sfx.CHIME, pitch = 0.8f); check() } }
    fun tap(i: Int) { val b = board ?: return; b.tap(i); g.sound(Sfx.CLICK); check() }
    fun press(i: Int) { val b = board ?: return; b.press(i); g.sound(Sfx.CLICK); check() }
    private fun check() {
        val b = board ?: return; if (!b.solved || paid) return; paid = true; right[8]++; g.sound(Sfx.LEVEL); g.bump("puzzles")
        val k = max(1, 3 - hints); val s = (6 + b.tier * 5) * k / (if (where == HALL) 2 else 1); g.give(I.SILVER, s); earn(k * (2 + b.tier)); g.gainXp(4 + b.tier * 2)
        if (where != HALL) { asleep[where] = g.day + 3; val r = g.rnd; val gift = listOf(I.GLIMMER to 2 + b.tier, I.AETHER to 1 + b.tier / 2, I.ECHO to 1, I.STARGLASS to 1, I.CHART to 1, I.HEAL_DRAUGHT to 2).let { l -> if (b.tier < 3) l.filter { it.first != I.STARGLASS } else l }.random(r); g.give(gift.first, gift.second); g.bump("thinking_stones"); if (r.nextFloat() < 0.18f + b.tier * 0.03f) { val (id, m) = Gear.loot(r, g.levelHere() + b.tier); g.give(id, 1, false, m) }; g.saveRequested = true }
    }
    fun again() { val b = board ?: return; if (where != HALL && b.solved) { close(); return }; hints = 0; paid = false; board = Board.make(kind, b.tier, Random(g.rnd.nextInt())) }
    fun close() { board = null }

    // ------------------------------------------------------------------ the stones that think
    /** Stones set down so far, and when each will wake again. */
    val stones = ConcurrentHashMap.newKeySet<Long>(); private val asleep = ConcurrentHashMap<Long, Int>(); private val tried = HashSet<Long>(); private var last: Any? = null
    fun rested(k: Long) = (asleep[k] ?: 0) <= g.day
    private var tick = 3f
    fun step(dt: Float) {
        if (board != null) return
        tick -= dt; if (tick > 0f) return; tick = 1.5f
        if (last !== g.world) { last = g.world; tried.clear(); if (g.worlds.id != home) { home = g.worlds.id; stones.clear(); asleep.clear() } }
        if (g.underground || g.deep.active || g.space.active || g.aloft || !g.started) return
        // one stands somewhere in every stretch of country, and is set down a little before you come upon it
        val cx = Math.floorDiv(floor(g.player.x).toInt(), CELL); val cz = Math.floorDiv(floor(g.player.z).toInt(), CELL)
        for (dz in -1..1) for (dx in -1..1) { val gx = cx + dx; val gz = cz + dz; val k = (gx.toLong() shl 32) or (gz.toLong() and 0xffffffffL); if (k in tried) continue
            val h = Noise.hashInt(gx, 31, gz, g.seed + 4021); if (h % 100 > 62) { tried += k; continue }
            val x = gx * CELL + 12 + (h ushr 7) % (CELL - 24); val z = gz * CELL + 12 + (h ushr 15) % (CELL - 24); if (!g.world.ready(x - 1, z - 1) || !g.world.ready(x + 1, z + 1)) continue
            tried += k; if (stones.any { val (sx, _, sz) = Game.unpack(it); g.dist2(sx.toFloat(), sz.toFloat(), x.toFloat(), z.toFloat()) < 40f * 40f }) continue
            var found: IntArray? = null
            for (t in 0 until 12) { val px = x + (t % 4) * 3 - 4; val pz = z + (t / 4) * 3 - 3; if (!g.world.ready(px - 1, pz - 1) || !g.world.ready(px + 1, pz + 1)) continue; val y = g.world.surfaceY(px, pz); val top = g.world.get(px, y, pz)
                if (top == B.THINKER || g.world.get(px, y + 1, pz) == B.THINKER) { stones.add(Game.pack(px, if (top == B.THINKER) y else y + 1, pz)); return }
                if (y < 30 || !B.solid[max(0, top)] || Timber.crown[top] || Timber.trunk[top] || g.world.get(px, y + 1, pz).let { it != B.AIR && it != B.TALL_GRASS && it != B.FLOWER_RED && it != B.DUST } || g.world.waterY(px, pz) > 0) continue
                if (abs(g.world.surfaceY(px + 1, pz) - y) > 1 || abs(g.world.surfaceY(px, pz + 1) - y) > 1 || g.folk.touched(px, pz, y + 1) || g.roads.on(px, pz)) continue
                if (g.hasHome && g.dist2(px.toFloat(), pz.toFloat(), g.homeX.toFloat(), g.homeZ.toFloat()) < (g.townRadius() + 8f).let { it * it } || g.towns.others.any { g.dist2(it.cx, it.cz, px.toFloat(), pz.toFloat()) < (it.radius + 8f).let { q -> q * q } } || g.towns.free.values.any { g.dist2(it.town.cx, it.town.cz, px.toFloat(), pz.toFloat()) < 60f * 60f }) continue
                if (Sanctum.near(g.seed, px, pz) != null || !g.worlds.away && Dungeon.at(g.seed, px, pz, g.world.gen) != null) continue
                found = intArrayOf(px, y + 1, pz); break }
            val f = found ?: continue; g.world.set(f[0], f[1], f[2], B.THINKER); g.lights.add(Game.pack(f[0], f[1], f[2])); stones.add(Game.pack(f[0], f[1], f[2])); return }
        val p = g.player; val n = stones.firstOrNull { val (x, _, z) = Game.unpack(it); g.dist2(x + 0.5f, z + 0.5f, p.x, p.z) < 18f * 18f } ?: return
        if (g.stats.putIfAbsent("stone_$n", 1) == null) { g.bump("stones_found"); g.tip("stone", "That standing stone is thinking. Tap it and it will show you a puzzle. Solve it for a gift, and in three days it will have thought of another. Every one you find goes on your map.") }
    }
    private var home = 0L
    fun knownStones() = stones.filter { g.stat("stone_$it") > 0 }
    fun touch(x: Int, y: Int, z: Int) {
        val k = Game.pack(x, y, z); stones.add(k); g.stats.putIfAbsent("stone_$k", 1)
        if (!rested(k)) { val d = (asleep[k] ?: 0) - g.day; g.say("The stone is quiet. It's thinking of another. (${g.love.many(d, "day")})"); return }
        val h = Noise.hashInt(x, g.day / 3, z, g.seed); val far = min(3, (floor(kotlin.math.sqrt(g.dist2(x.toFloat(), z.toFloat(), 0f, 0f))) / 700f).toInt()); g.sound(Sfx.CHIME, pitch = 0.7f)
        open(h % Board.KINDS, min(6, max(1, tier() - 1 + far + (h ushr 6) % 2)), k)
    }
    fun dawn() { if (g.hasHome && g.buildings.any { it.plan == Plan.RIDDLEHALL && it.done } && g.day % 3 == 0) g.say("The Riddlemaster has three new questions for you, at the Hall.") }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) { o.writeInt(1); o.writeInt(insight); o.writeInt(best); for (v in right) o.writeInt(v); for (v in asked) o.writeInt(v); o.writeLong(home); val s = stones.toList(); o.writeInt(s.size); for (k in s) { o.writeLong(k); o.writeInt(asleep[k] ?: 0) } }
    fun read(i: DataInputStream) { i.readInt(); insight = i.readInt(); best = i.readInt(); for (k in right.indices) right[k] = i.readInt(); for (k in asked.indices) asked[k] = i.readInt(); home = i.readLong(); stones.clear(); asleep.clear(); repeat(i.readInt()) { val k = i.readLong(); stones.add(k); asleep[k] = i.readInt() } }
}
