package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Grotto
import com.spyderrex.sigilwild.engine.Grottos
import com.spyderrex.sigilwild.engine.World
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What's become of one cave. `state`: 0 nobody knows, 1 you've been told of it, 2 you've seen the way in, 3 you've been inside, 4 whatever was the matter with it is over. */
class CaveNote { @Volatile var state = 0; /** Who has left it, and what's been killed in it: one bit each. */ var gone = 0; var slain = 0; var day = 0; var flags = 0; var asked = 0 }

/**
 * The caves in the hillsides: who lives in them, what they've got, and what they think of visitors. Three peoples live down there
 * that nobody up top believes in. Besides them there are hermits, robbers, bears, and something asleep on a great deal of gold.
 */
class Caves(private val g: Game) {
    companion object {
        const val TAG = -88002L; const val HEARD = 1; const val SEEN = 2; const val BEEN = 3; const val DONE = 4
        const val AWAKE = 1; const val FREED = 2; const val TOLD = 4; const val MET = 8; const val OLD = 16
        const val LANTERN = 1; const val SLOW = 2; const val HARK = 3
        val peoples = listOf("", "the Lanternfolk", "the Slow", "the Harken"); val one = listOf("", "one of the Lanternfolk", "one of the Slow", "one of the Harken")
        val terms = listOf("Strangers" to 0, "Welcome" to 10, "Friends" to 30, "Family" to 60)
        /** Which people of the caves somebody belongs to, from the way they look. */
        fun kindOf(look: Int): Int = ((look ushr 24) - 100).let { if (it in 1..3) it else 0 }
        private val names = listOf(emptyList(), listOf("Ooma", "Lull", "Pim", "Noo", "Fennimoth", "Ollo", "Wick", "Tallow", "Mee", "Luma", "Ember-Ann", "Dwindle", "Gloam", "Tiss", "Halfpenny Moon", "Oolie"),
            listOf("Moss-on-the-North-Side", "Gorm", "Patience", "Boulder", "Old Tuesday", "Hush", "Lichen", "Dun", "Sediment", "Aunt Granite", "Grit", "Still", "Wait-and-See", "Umber"), listOf("Tikka", "Skree", "Pip-Pip", "Rustle", "Overheard", "Zizz", "Flit", "Hearsay", "Quirrup", "Nib", "Eave", "Whisk", "Echo-Boy", "Tatter"))
        /** What each people wants, what they'll give for it. */
        private val want = listOf(emptyList(), listOf(I.DUSKBERRY to 8, I.HONEYCAKE to 1, I.FEATHER to 6, B.FLOWER_RED to 4, I.EGG to 4, I.CLOTH to 2, I.WOOL to 3), listOf(I.COAL to 10, B.LOG to 8, B.CAMPFIRE to 2, I.STEW to 2, I.IRON to 4, B.TORCH to 8, I.FUR to 3), listOf(I.SILVER to 12, B.GLASS to 6, I.BRASS_INGOT to 2, I.ARROW to 12, I.JERKY to 4, I.BREAD to 3, I.CLOTH to 2))
        private val have = listOf(emptyList(), listOf(I.GLIMMER to 3, I.AETHER to 1, I.GEL to 4, I.MANA_TONIC to 2, B.LANTERN to 3, I.HEAL_DRAUGHT to 1), listOf(I.IRON to 6, I.GOLD to 1, I.STEEL to 1, I.AETHER to 1, B.POLISHED_STONE to 24, I.FLINT to 8), listOf(I.CHART to 1, I.SILVER to 14, I.ARROW to 20, I.HEARTH_TOKEN to 1, I.LEATHER to 3, I.DRIED_FISH to 5))
    }
    class Slot(val i: Int, val type: MobType, val room: Int, val x: Float, val y: Float, val z: Float, val npc: Npc? = null, val foe: Boolean = false, val dress: (Mob) -> Unit = {})

    private val r get() = g.rnd
    private val notes = ConcurrentHashMap<Long, ConcurrentHashMap<Long, CaveNote>>()
    private val calms = HashMap<Long, LongArray>(); private val pending = HashSet<Long>(); private var loaded = false
    private fun all(w: Long = g.worlds.id) = notes.getOrPut(w) { ConcurrentHashMap() }
    fun note(q: Grotto): CaveNote = all().getOrPut(q.key) { CaveNote() }
    private fun peek(q: Grotto): CaveNote? = notes[g.worlds.id]?.get(q.key)
    private val grottos get() = g.world.gen.grottos
    /** The cave you're in, and the one you're near enough to for it to matter who's home. */
    @Volatile var here: Grotto? = null; private set
    @Volatile private var near: Grotto? = null
    private var slots: List<Slot> = emptyList(); private val crew = HashMap<Int, Mob>()

    // ------------------------------------------------------------------ worlds that were lived in before there were caves
    /** Each world's land is told which parts of it to leave alone. */
    fun mind(w: World) { val id = w.planet?.id ?: 0L; if (id in pending) w.gen.grottos.on = false else w.gen.grottos.keep(calms[id]?.toList() ?: emptyList()) }
    /** A save has just been read. If it's from before there were caves, everywhere anybody has lived or dug stays as it was. */
    fun opened() { if (!loaded) { pending += 0L; pending += g.worlds.notes.keys; pending += g.worlds.id }; loaded = true; settle(); mind(g.world) }
    /** Everything about this world has been read back: work out what not to touch, if that still has to be done. */
    fun settle() { val id = g.worlds.id; if (!pending.remove(id)) return; calms[id] = lived(); val gr = g.world.gen.grottos; gr.on = Grottos(g.world.gen).on; gr.keep(calms[id]!!.toList()) }
    private fun lived(): LongArray {
        val s = HashSet<Long>(); fun round(x: Float, z: Float, d: Float) { for (cz in floor((z - d) / 16f).toInt()..floor((z + d) / 16f).toInt()) for (cx in floor((x - d) / 16f).toInt()..floor((x + d) / 16f).toInt()) s.add(Chunk.key(cx, cz)) }
        for ((k, m) in g.world.edits) if (m.isNotEmpty()) { val cx = (k shr 32).toInt(); val cz = k.toInt(); for (dz in -2..2) for (dx in -2..2) s.add(Chunk.key(cx + dx, cz + dz)) }
        round(g.player.x, g.player.z, 40f); round(g.spawnX, g.spawnZ, 40f); if (g.hasHome) round(g.homeX.toFloat(), g.homeZ.toFloat(), g.townRadius() + 40f)
        for (t in g.towns.others) round(t.cx, t.cz, t.radius + 40f); for (b in g.boats) round(b.x, b.z, 16f); for (k in g.marks.keys) { val (x, _, z) = Game.unpack(k); round(x.toFloat(), z.toFloat(), 24f) }
        if (!g.worlds.away) { for (f in g.towns.free.values) round(f.town.cx, f.town.cz, 52f); for (q in g.realms.all) round(q.x.toFloat(), q.z.toFloat(), 90f); for (d in g.works.digs) round(d.cx, d.cz, 44f); for (c in g.camps.all) if (c.state < 3) round(c.cx, c.cz, 18f)
            round(g.voyage.wx.toFloat(), g.voyage.wz.toFloat(), 34f); for (q in g.roads.all) for (i in 0 until q.n) round(q.x(i).toFloat(), q.z(i).toFloat(), 14f) }
        return s.toLongArray()
    }

    // ------------------------------------------------------------------ coming and going
    private var tick = 0f; private var slowTick = 0f; private var today = -1; private var stir = 0f; private var heard = 0; private var snoreT = 0f
    /** How near the sleeper is to waking, from 0 to 1. Less than nothing if there isn't one. */
    val stirring: Float get() = here?.takeIf { it.kind == Grottos.SLEEPER && asleep(it) }?.let { stir / 100f } ?: -1f
    fun asleep(q: Grotto) = q.kind == Grottos.SLEEPER && peek(q).let { it == null || it.state < DONE && it.flags and AWAKE == 0 }
    /** The cave whose sleeper is close enough to be seen. */
    val bed: Grotto? get() = near?.takeIf { asleep(it) }
    fun step(dt: Float) {
        if (!g.started || g.space.active || g.deep.active || g.sea.layer > 0) { if (near != null) leave(); here = null; return }
        here?.let { inside(it, dt) }
        tick -= dt; if (tick > 0f) return; tick = 0.25f; val p = g.player; val gr = grottos; if (!gr.on) { if (near != null) leave(); here = null; return }
        val q = gr.near(p.x, p.z, 1) { it.near(p.x, p.z, 46f) }
        if (q !== near) { leave(); near = q; if (q != null) { slots = people(q); if (peek(q)?.flags?.and(AWAKE) == AWAKE && peek(q)?.day != g.day) note(q).flags = note(q).flags and AWAKE.inv(); stir = 0f; heard = 0 } }
        val was = here; here = q?.takeIf { it.inside(p.x, p.y, p.z) }
        if (q != null) {
            val n = peek(q)?.state ?: 0; val d = g.dist2(p.x, p.z, q.mx + 0.5f, q.mz + 0.5f)
            if (n < SEEN && d < 26f * 26f && abs(p.y - q.my) < 14f) seen(q)
            if (here != null && was == null) enter(q)
            crowd(q)
        }
        slowTick -= 0.25f; if (slowTick <= 0f) { slowTick = 1f; if (today < 0) today = g.day else if (today != g.day) { today = g.day; dawn() }; if (q != null) living(q) }
    }
    private fun leave() { for (m in crew.values) if (!m.dead && m.npc?.recruited != true) g.mobs.remove(m); crew.clear(); slots = emptyList(); near = null; if (here != null) here = null }
    /** Off to somewhere else altogether. */
    fun clear() { leave(); today = -1 }
    fun wipe() { clear(); notes.clear(); calms.clear(); pending.clear(); loaded = false }

    fun title(q: Grotto) = q.name
    fun icon(q: Grotto) = if (q.kind == Grottos.FOLK && (peek(q)?.state ?: 0) >= BEEN) "☗" else "∩"
    private fun seen(q: Grotto) {
        val n = note(q); val told = n.state == HEARD; n.state = SEEN; g.bump("caves_seen"); g.gainXp(4); g.sound(Sfx.CHIME, pitch = 0.7f); g.saveRequested = true
        g.say("${if (told) "There it is" else "There's a cave in the hillside"}: ${outside(q)}")
        g.tip("cave", "A cave! You can walk straight in. Every one is different: there may be somebody living in it, or something, or a thing worth having. Take a torch if you like, though most have light of their own. While you're inside, the way out is always shown beside the little map.")
    }
    private fun outside(q: Grotto) = when (q.kind) {
        Grottos.DEN -> "there are claw marks on both sides of the way in."; Grottos.GLOW -> "blue light, a long way back, and the sound of water."; Grottos.HERMIT -> "somebody's hung a lantern by the door. It hasn't got a door, but it's that kind of lantern."
        Grottos.FOLK -> "lamps on either side, and somebody humming inside."; Grottos.HIDEOUT -> "red rags on a post, and a torch still burning."; Grottos.NEST -> "there's web across half the way in, as thick as rope."
        Grottos.PAINTED -> "a cairn beside it, very old, and handprints on the rock."; Grottos.CRYSTAL -> "it's ringing, very quietly, like a glass."; Grottos.SLEEPER -> "warm air comes out of it. Then it goes back in."; else -> "there's a sheet of metal by the way in, and nobody's made metal like that around here." }
    private fun enter(q: Grotto) {
        val n = note(q); if (n.state >= BEEN) { if (n.state == BEEN || n.day != g.day) g.say(q.name + "."); n.day = if (q.kind == Grottos.SLEEPER) g.day else n.day; return }
        n.state = BEEN; if (q.kind == Grottos.SLEEPER) n.day = g.day; if (n.flags and OLD == 0) { n.flags = n.flags or OLD; g.bump("caves_found"); g.bump("cave_k${q.kind}"); g.gainXp(12 + q.tier * 4) }; g.sound(Sfx.QUEST, pitch = 0.8f); g.saveRequested = true; if (g.hasPin && g.dist2(g.pinX, g.pinZ, q.mx.toFloat(), q.mz.toFloat()) < 36f) g.hasPin = false
        g.say("${q.name}. " + when (q.kind) { Grottos.DEN -> "It smells of wet fur, and of whatever it had for dinner."; Grottos.GLOW -> "The roof is full of stars, and the stars are worms."; Grottos.HERMIT -> "\"Wipe your feet!\" somebody shouts, from a long way in."
            Grottos.FOLK -> "There are houses in here, small ones, and somebody has just stopped singing."; Grottos.HIDEOUT -> "Voices. Somebody's laughing, and it isn't a nice laugh."; Grottos.NEST -> "Something ran along the wall. Something else ran along it after that, and then a good many more."
            Grottos.PAINTED -> "Every wall is painted. Look closely at any of them: they're telling a story."; Grottos.CRYSTAL -> "Your footsteps come back as notes."; Grottos.SLEEPER -> "Somebody very large is asleep in here. There's gold. Go quietly, and don't be greedy."; else -> "This wasn't always a cave. Some of it was a ship." })
        when (q.kind) { Grottos.SLEEPER -> g.tip("sleeper", "It's asleep on its treasure. Every heap you take makes it stir, and so does running. Stand still and it settles again. Take one, wait, take another. If it wakes, it's the biggest thing in the hill, and it will want its things back."); Grottos.FOLK -> g.tip("cavefolk", "People live down here. Talk to them, trade with them, and find them what they ask for. As they get to know you, they'll teach you things, and some of them will come and live in your town."); Grottos.PAINTED -> g.tip("painted", "Tap the painted rock to look at each picture. When you've seen them all, the stone in the last room wants the story told, from the beginning.") }
    }

    // ------------------------------------------------------------------ who's in there
    private fun person(q: Random, kind: Int): Npc { val n = names[kind]; val t = when (kind) { LANTERN -> listOf(Trade.FORAGER, Trade.MYSTIC, Trade.COOK); SLOW -> listOf(Trade.MASON, Trade.GUARD, Trade.SMITH); else -> listOf(Trade.HUNTER, Trade.FORAGER, Trade.COOK) }; return Npc(n.random(q), t.random(q), ((100 + kind) shl 24) or q.nextInt(1 shl 20), 0, 0) }
    private fun people(q: Grotto): List<Slot> {
        val out = ArrayList<Slot>(); val s = Random(q.seed); val alien = g.worlds.away; val lv = if (alien) g.worlds.danger() else g.levelHere() + q.tier; val f = if (alien) g.worlds.fauna else emptyList()
        fun put(t: MobType, room: Int, npc: Npc? = null, foe: Boolean = false, k: Float = 0.62f, dress: (Mob) -> Unit = {}) { val i = out.size; val rm = q.rooms[room.coerceIn(0, q.rooms.size - 1)]; var x = rm.x; var z = rm.z; for (v in 0 until 30) { val a = s.nextFloat() * 6.283f; val d = rm.r * k * sqrt(s.nextFloat()); x = rm.x + cos(a) * d; z = rm.z + sin(a) * d; if (q.props.none { it[1] in rm.y..rm.y + 2 && abs(it[0] + 0.5f - x) < 1.1f && abs(it[2] + 0.5f - z) < 1.1f }) break }; if (i < 31) out += Slot(i, t, room.coerceIn(0, q.rooms.size - 1), x, rm.y + 1.05f, z, npc, foe, dress) }
        val last = q.rooms.size - 1
        when (q.kind) {
            Grottos.DEN -> if (alien) { repeat(1 + min(2, q.tier)) { put(MobType.STALKER, last, foe = true) { m -> m.epithet = f[4].name; m.genome = f[4]; m.way = g.worlds.wayOf(f[4]) } } } else if (g.world.gen.biome(q.mx, q.mz) == Biome.TUNDRA) repeat(3) { put(MobType.FROSTWOLF, last, foe = true) } else { put(MobType.BEAR, last, foe = true); if (q.tier > 0) put(MobType.BEAR, last, foe = true); put(MobType.BEAR, last) { m -> m.build = 0.5f; m.young = true } }
            Grottos.GLOW -> { repeat(3) { put(if (alien) MobType.GLIDER else MobType.MOTH, last) { m -> if (alien) { m.epithet = f[1].name; m.genome = f[1] } } }; repeat(2) { put(if (alien) MobType.GRAZER else MobType.NEWT, last) { m -> if (alien) { m.epithet = f[3].name; m.genome = f[3] } } }; if (!alien) put(MobType.TOAD, 1); put(MobType.WISP, 1) }
            Grottos.HERMIT -> { put(MobType.SURVIVOR, last, hermit(q)); put(if (q.odd % 2 == 0) MobType.CAT else MobType.TOAD, last) }
            Grottos.FOLK -> { val n = 5 + s.nextInt(3); val taken = HashSet<String>(); repeat(n) { i -> var c = person(s, q.folk); var t = 0; while (!taken.add(c.name) && t++ < 20) c = person(s, q.folk); put(MobType.SURVIVOR, if (i > 2 && i % 3 == 0) last - 1 else last, c, k = 0.5f) }; repeat(2) { val c = person(s, q.folk); put(MobType.SURVIVOR, last, Npc("Little " + c.name.substringBefore(' ').substringBefore('-'), c.trade, c.look, 0, 0), k = 0.5f) { m -> m.build = 0.6f } }; if (q.folk == LANTERN) repeat(2) { put(if (alien) MobType.GLIDER else MobType.MOTH, last) { m -> if (alien) { m.epithet = f[1].name; m.genome = f[1] } } } }
            Grottos.HIDEOUT -> { put(MobType.BRUTE, last, foe = true, dress = { m -> m.epithet = listOf("Big Marrow", "Mother Shears", "Snip Senior", "The Red Uncle")[q.odd % 4] }); repeat(1 + min(3, q.tier + 1)) { i -> put(MobType.CUTTER, if (i == 0) 0 else 1, foe = true) { m -> m.archer = i % 2 == 1 } }; if (q.tier > 0) put(MobType.FIREBRAND, 1, foe = true)
                val c = q.cage; if (c != null) { val n = Npcs.make(s); n.wantN = 0; out += Slot(out.size, MobType.SURVIVOR, last, c[0] + 0.5f, c[1] + 0.05f, c[2] + 0.5f, n) } }
            Grottos.NEST -> { repeat(4) { put(MobType.SKITTERLING, if (it < 2) 0 else 1, foe = true) }; put(MobType.CRAWLER, 1, foe = true); put(MobType.CRAWLER, last, foe = true); put(MobType.CRAWLER, last, foe = true) { m -> m.epithet = "The Mother of Eight Hundred"; m.build = 1.35f } }
            Grottos.PAINTED -> repeat(3) { put(MobType.WISP, last) }
            Grottos.CRYSTAL -> { repeat(2) { put(MobType.WISP, last) }; if (q.tier > 0 || alien) { if (alien) repeat(2) { put(MobType.STALKER, last, foe = true) { m -> m.epithet = f[2].name; m.genome = f[2]; m.way = g.worlds.wayOf(f[2]) } } else { put(MobType.SKITTERLING, 1, foe = true); put(MobType.SKITTERLING, last, foe = true); put(MobType.SKITTERLING, last, foe = true) } } }
            Grottos.WRECK -> { repeat(2 + min(2, q.tier)) { put(MobType.DRONE, if (it == 0) 1 else last, foe = true) { m -> m.epithet = "Old Watch Drone" } }; if (q.odd % 5 < 3) { val n = Npcs.make(s); n.wantN = 0; put(MobType.SURVIVOR, 0, n) } }
        }
        level = lv; return out
    }
    private var level = 0
    private fun crowd(q: Grotto) {
        val p = g.player; val n = peek(q); val gone = n?.gone ?: 0; val slain = n?.slain ?: 0
        for (s in slots) { val bit = 1 shl s.i; if (gone and bit != 0 || slain and bit != 0 || s.foe && g.difficulty == 0) continue
            val was = crew[s.i]; if (was != null) { if (was.dead) { crew.remove(s.i); if (s.foe) { note(q).slain = slain or bit; fell(q) }; return }; if (g.mobs.contains(was)) continue; crew.remove(s.i) }
            if (g.dist2(p.x, p.z, s.x, s.z) > 58f * 58f || !g.world.ready(floor(s.x).toInt(), floor(s.z).toInt())) continue
            // a bear that's been killed stays killed, but the hill doesn't stay empty for ever
            val m = Mob(s.type, s.x, s.y, s.z, if (s.foe) level else 0, champion = s.foe && s.i == 0 && q.kind == Grottos.HIDEOUT && q.tier > 1); m.homeX = s.x; m.homeZ = s.z; m.quarry = TAG; m.npc = s.npc; m.yaw = r.nextFloat() * 6.283f; s.dress(m); if (s.type == MobType.FIREBRAND || s.type == MobType.CUTTER) m.coat = -1L; crew[s.i] = m; g.mobs.add(m) }
        if (q.kind == Grottos.SLEEPER && n != null && n.flags and AWAKE != 0 && n.state < DONE && here === q && g.mobs.none { it.quarry == TAG && it.type == MobType.TROLL && !it.dead }) rouse(q)
    }
    private fun fell(q: Grotto) {
        val n = note(q); val foes = slots.filter { it.foe }; if (foes.isEmpty() || foes.any { n.slain and (1 shl it.i) == 0 } || n.state >= DONE) return
        n.state = DONE; n.day = g.day; g.bump("caves_cleared"); g.gainXp(20 + q.tier * 8); g.sound(Sfx.VICTORY); g.saveRequested = true
        g.say(when (q.kind) { Grottos.DEN -> "The den is quiet. The little one has gone out the front, in no great hurry."; Grottos.HIDEOUT -> "That's the last of the red hoods in ${q.name}." + (if (q.cage != null && n.flags and FREED == 0) " Somebody in a cage says, \"Hello?\"" else ""); Grottos.NEST -> "Nothing moves on the walls anymore. ${q.name} is only a cave now."; Grottos.WRECK -> "The last of the drones comes down. The old ship ticks once, and is quiet."; else -> "${q.name} is safe." })
    }
    /** They get up, wander about, sit down again, and talk to each other. */
    private fun living(q: Grotto) {
        for (s in slots) { val m = crew[s.i] ?: continue; if (m.npc == null || m.dead) continue; m.hp = m.maxHp; if (q.cage != null && s.i == slots.size - 1) { m.hasGoal = false; m.rest = 1; if (note(q).flags and FREED == 0 && g.dist2(m.x, m.z, s.x, s.z) > 0.12f) { m.x = s.x; m.y = s.y; m.z = s.z; m.settle() }; continue }; if (m.attend > 0f) { m.hasGoal = false; continue }; if (m.noWay > 3f) { m.hasGoal = false; m.noWay = 0f }
            val roll = r.nextFloat(); if (m.rest == 2) { if (roll < 0.08f) m.rest = 0; continue }; if (roll < 0.05f && q.kind != Grottos.WRECK) { m.rest = 2; m.restYaw = m.yaw; m.hasGoal = false; continue }
            if (roll < (if (m.build < 1f) 0.4f else 0.17f)) { val rm = q.rooms[s.room]; val a = r.nextFloat() * 6.283f; val d = rm.r * 0.6f * sqrt(r.nextFloat()); val x = rm.x + cos(a) * d; val z = rm.z + sin(a) * d; val bx = floor(x).toInt(); val bz = floor(z).toInt(); if (g.world.get(bx, rm.y + 1, bz) == B.AIR && B.solid[max(0, g.world.get(bx, rm.y, bz))]) { m.goalX = x; m.goalZ = z; m.goalR = 0.8f; m.hasGoal = true } }
            else if (here === q && r.nextFloat() < 0.018f && m.distTo(g.player) < 14f) g.townlife.say(m, chatter(q).random(r))
        }
    }
    private fun chatter(q: Grotto): List<String> = when (q.kind) {
        Grottos.FOLK -> when (q.folk) { LANTERN -> listOf("Mmm-mm-mmm.", "It's got a face!", "Is it the weather? Did the weather come in?", "Don't shine at it. It's rude.", "Hum the long one.", "It smells of sky."); SLOW -> listOf("…", "Hm.", "I was going to say something. In spring.", "Is it Tuesday?", "Good… moss.", "There was a river here."); else -> listOf("I heard that!", "Heard you coming since yesterday!", "Big boots. Left one squeaks.", "Shh! No. It's nothing. SHH!", "Somebody's burning toast, in a town, west of here.", "Is that glass? Is that GLASS?") }
        Grottos.HERMIT -> listOf("Now where did I put it.", "Twelve. No. Eleven.", "It's not lonely. There's an echo."); Grottos.HIDEOUT -> listOf("Psst!", "Is somebody there?"); else -> listOf("Hello? Is it you?", "I'd nearly stopped listening for footsteps.") }
    /** What it's like in here, moment by moment. */
    private fun inside(q: Grotto, dt: Float) {
        val p = g.player; val x = floor(p.x).toInt(); val z = floor(p.z).toInt(); val y = floor(p.y + 0.2f).toInt()
        if (g.world.get(x, y, z) == B.WEB || g.world.get(x, y + 1, z) == B.WEB) g.slowT = max(g.slowT, 0.25f)
        if (q.kind == Grottos.GLOW && p.inWater && !g.dead) { if (g.hp < g.maxHp) { g.hp = min(g.maxHp.toFloat(), g.hp + dt * (3f + g.level * 0.25f)); if (r.nextFloat() < dt * 9f) g.particles.add(Particle(p.x + r.nextFloat() - 0.5f, p.y + 0.6f, p.z + r.nextFloat() - 0.5f, 0f, 1.1f, 0f, 1f, 0xFF9AF4FF.toInt(), 0.05f, -0.4f, true)) }; g.warmth = min(100f, g.warmth + dt * 12f); g.tip("warmpool", "The water's warm, and it hums a little. Stand in it a while: it mends you.") }
        if (q.kind == Grottos.SLEEPER && asleep(q)) snooze(q, dt)
        // dust in the light, and drips
        if (r.nextFloat() < dt * 2.2f && g.particles.size < 400) { val a = r.nextFloat() * 6.283f; val d = 2f + r.nextFloat() * 7f; val c = when (q.kind) { Grottos.GLOW -> 0xFF8AF0FF; Grottos.CRYSTAL -> 0xFFD0B8FF; Grottos.FOLK -> 0xFFFFD890; Grottos.SLEEPER -> 0xFFFFD060; else -> 0xFFB8B0A0 }.toInt(); g.particles.add(Particle(p.x + cos(a) * d, p.y + 0.6f + r.nextFloat() * 2.4f, p.z + sin(a) * d, r.nextFloat() * 0.3f - 0.15f, 0.08f, r.nextFloat() * 0.3f - 0.15f, 3.5f, c, 0.03f, 0f, q.kind != Grottos.DEN)) }
    }

    /** The light of the place itself: the room you're in, and the one nearest it. */
    fun glow(f: (Float, Float, Float, Float, Float, Float, Float) -> Unit) {
        val q = here ?: return; val p = g.player; val c = tone(q)
        for (rm in q.rooms.sortedBy { g.dist2(it.x, it.z, p.x, p.z) }.take(2)) f(rm.x, rm.y + rm.h * 0.62f, rm.z, rm.r * 1.55f + 5f, c[0], c[1], c[2])
    }
    private fun tone(q: Grotto): FloatArray = when (q.kind) { Grottos.GLOW -> floatArrayOf(0.22f, 0.72f, 0.95f); Grottos.CRYSTAL -> floatArrayOf(0.72f, 0.44f, 1.05f); Grottos.FOLK -> if (q.folk == LANTERN) floatArrayOf(0.62f, 0.72f, 0.9f) else if (q.folk == SLOW) floatArrayOf(0.8f, 0.7f, 0.42f) else floatArrayOf(0.95f, 0.66f, 0.38f)
        Grottos.HERMIT -> floatArrayOf(0.95f, 0.66f, 0.38f); Grottos.PAINTED -> floatArrayOf(0.46f, 0.33f, 0.2f); Grottos.HIDEOUT -> floatArrayOf(0.9f, 0.46f, 0.24f); Grottos.NEST -> floatArrayOf(0.3f, 0.46f, 0.24f); Grottos.SLEEPER -> floatArrayOf(0.9f, 0.7f, 0.28f); Grottos.WRECK -> floatArrayOf(0.34f, 0.62f, 0.82f); else -> floatArrayOf(0.42f, 0.36f, 0.3f) }
    /** The same for whoever's standing in it. */
    fun shine(x: Float, y: Float, z: Float): Float { val q = here ?: return 0f; val i = q.room(x, y, z); if (i < 0) return 0f; val c = tone(q); val rm = q.rooms[i]; return max(c[0], max(c[1], c[2])) * (0.72f - 0.3f * sqrt(g.dist2(x, z, rm.x, rm.z)) / rm.r) }

    // ------------------------------------------------------------------ something asleep
    private fun snooze(q: Grotto, dt: Float) {
        val p = g.player; val l = q.last; val d = sqrt(g.dist2(p.x, p.z, l.x, l.z)); val sp = sqrt(p.vx * p.vx + p.vz * p.vz); val n = note(q)
        if (d < l.r + 3f && sp > 4.2f) stir += dt * 7f else if (sp < 1.2f) stir -= dt * 4.5f else stir -= dt * 1.2f; if (d < 3.6f) stir += dt * 16f; stir = stir.coerceIn(0f, 110f)
        snoreT -= dt; if (snoreT <= 0f && d < 34f) { snoreT = if (stir > 60f) 5.5f else 3.6f; g.sound(Sfx.MONSTER, l.x, l.z, 0.42f, if (stir > 60f) 0.25f else 0.5f); g.pop(l.x, l.y + 3.4f, l.z, if (stir > 75f) "…?" else if (stir > 45f) "Hrrmf" else "Zzz", 0xFFD8D0F0.toInt()) }
        val h = if (stir >= 82f) 3 else if (stir >= 60f) 2 else if (stir >= 34f) 1 else 0
        if (h > heard) { g.say(when (h) { 1 -> "It mutters something, and turns over."; 2 -> "The snoring has stopped."; else -> "One eye is open. It's looking at the ceiling, for now. Don't move." }); g.sound(Sfx.STONES, l.x, l.z, 0.7f) }; if (h < heard && h == 0) g.say("It settles down again."); heard = h
        if (stir >= 100f) { if (g.difficulty == 0) { stir = 40f; g.say("\"Mmf,\" it says. \"Five more minutes.\" And it puts a pillow of gold over its head."); return }; n.flags = n.flags or AWAKE; n.day = g.day; g.say("It's awake!"); rouse(q) }
    }
    private fun rouse(q: Grotto) {
        val l = q.last; if (!g.world.ready(l.fx, l.fz)) return; val m = Mob(MobType.TROLL, l.x, l.y + 1.05f, l.z, level + 1, champion = q.tier > 0); m.epithet = "The Hoarder"; m.quarry = TAG; m.homeX = l.x; m.homeZ = l.z; m.aggro = true; g.mobs.add(m); g.sound(Sfx.ROAR_BIG, l.x, l.z, 0.8f)
        for (i in 0 until 40) { val a = r.nextFloat() * 6.283f; g.particles.add(Particle(l.x + cos(a) * 1.5f, l.y + 1.3f, l.z + sin(a) * 1.5f, cos(a) * 3f, 2f + r.nextFloat() * 3f, sin(a) * 3f, 1.1f, 0xFFFFD050.toInt(), 0.09f, 8f, true)) }
    }
    /** Something of theirs has died: was it the big one? */
    fun killed(m: Mob) { if (m.quarry != TAG || m.type != MobType.TROLL) return; val q = near ?: return; val n = note(q); n.state = DONE; n.day = g.day; n.flags = n.flags and AWAKE.inv(); g.bump("caves_cleared"); g.bump("hoarder"); g.gainXp(60); g.sound(Sfx.VICTORY); g.say("The Hoarder sits down, heavily, and doesn't get up. All of it is yours now."); g.give(I.GOLD, 2 + q.tier); g.saveRequested = true }
    /** A heap of gold, and whatever's in it. */
    fun treasure(x: Int, y: Int, z: Int) {
        val q = here ?: near; g.world.set(x, y, z, B.AIR); val t = q?.tier ?: 0; g.give(I.SILVER, 8 + r.nextInt(12) + t * 5, true); if (r.nextFloat() < 0.5f) g.give(I.GOLD, 1, true); val u = r.nextFloat()
        if (u < 0.3f) g.give(I.GLIMMER, 2 + r.nextInt(3), true) else if (u < 0.5f) g.give(I.AETHER, 1 + r.nextInt(2), true) else if (u < 0.72f) { val (a, m) = Gear.loot(Random(r.nextInt()), (t + 1 + g.level / 8).coerceAtMost(6), 1, 1); g.give(a, 1, meta = m) }
        g.sound(Sfx.COINS); for (i in 0 until 14) g.particles.add(Particle(x + r.nextFloat(), y + 0.4f, z + r.nextFloat(), r.nextFloat() * 2 - 1, 1.5f + r.nextFloat() * 2, r.nextFloat() * 2 - 1, 0.8f, 0xFFFFD050.toInt(), 0.07f, 7f, true)); g.bump("treasure"); if (q != null && asleep(q)) stir += 26f + r.nextFloat() * 14f
    }

    // ------------------------------------------------------------------ paint on the walls
    private class Story(val name: String, val parts: List<Pair<String, String>>, val end: String)
    private val stories = listOf(
        Story("The First Fire", listOf("They sit in the dark" to "People sit close together in the dark. There's nothing in the middle. All around them are eyes.", "One reaches up to a burning tree" to "One of them is outside, alone, reaching up. There's a tree, and lightning is standing in it.", "Everything with teeth runs away" to "Somebody runs, holding something bright out in front. Everything with teeth is running the other way.", "They sit around the light" to "People sit close together. In the middle there's a small bright thing, and every hand is held out to it."), "And that was the first fire, and the last night anybody was afraid of the dark by themselves."),
        Story("The Great Water", listOf("The river is small" to "A river, no wider than your hand. Children are jumping over it.", "It rains on everyone" to "Lines and lines, straight down. Under them people are standing in the river, looking up. It's at their knees now.", "They climb the hill with their goats" to "A hill, with people going up it, one behind another, each with a goat. The river is as wide as the wall.", "They paint this cave" to "Somebody's painted themselves, painting. Behind them, through the mouth of the cave, there's sun, and wet grass."), "So they stayed, until it dried. It took a while. They had a lot of paint."),
        Story("The Star That Fell", listOf("Everyone is asleep" to "A row of sleepers under a sky full of dots. One child is awake, and pointing.", "A line of light comes down" to "The same sky. One of the dots has a long tail, and the tail reaches the ground.", "They find someone in the hole" to "People stand around a hole. Someone is in it, and has too many arms, and has been drawn very carefully.", "The stranger waves from above" to "A dot in the sky, with a small arm sticking out of it. Everyone below has an arm up, too."), "It only wanted directions. They gave it soup as well."),
        Story("The Long Walk", listOf("Snow covers the houses" to "White, with the tops of roofs sticking out. A family is tying things onto a sled.", "The mountains are in the way" to "Sharp shapes, from the floor to the roof. Very small people, halfway up.", "One of them is carried" to "Down the far side. The oldest is on somebody's back, and is pointing the way.", "There is grass, and they stop" to "Green, all along the bottom. Everybody's lying down on it, with their arms out."), "The oldest one had been here before, you see. She'd only wanted to be sure."))
    private fun story(q: Grotto) = stories[q.odd % stories.size]
    private var step = 0; private val saw = HashSet<Int>()
    /** Looking closely at one of the paintings. */
    fun look(x: Int, y: Int, z: Int) {
        val q = here ?: near?.takeIf { it.kind == Grottos.PAINTED }; if (q == null || q.kind != Grottos.PAINTED) { g.say("Somebody painted this, a very long time ago."); return }
        val s = story(q); val l = q.props.filter { it[3] == B.PAINT_HUNT || it[3] == B.PAINT_HANDS || it[3] == B.PAINT_STARS }; val i = l.indexOfFirst { it[0] == x && it[2] == z }.coerceAtLeast(0) % 4; saw += i + (q.key.toInt() shl 3); g.sound(Sfx.PAGE)
        val k = (0..3).count { it + (q.key.toInt() shl 3) in saw }; g.dialog = Dialog("Painted on the rock", s.parts[i].second + "\n\n(" + (if (k < 4) "You've seen $k of 4 pictures." else if (note(q).state >= DONE) "You know how this one goes." else "You've seen all four. The stone in the last room wants to hear it.") + ")", listOf("Step back" to { z2: Game -> z2.dialog = null }), 0xFFE0A060)
    }
    /** The stone at the end of a painted cave. False if this isn't one. */
    fun stone(x: Int, y: Int, z: Int): Boolean {
        val q = grottos.near(x + 0.5f, z + 0.5f, 1) { it.kind == Grottos.PAINTED && it.props.any { v -> v[0] == x && v[1] == y && v[2] == z } } ?: return false; val n = note(q)
        if (n.state >= DONE) { g.dialog = Dialog(story(q).name, story(q).parts.joinToString("\n\n") { it.second } + "\n\n" + story(q).end, listOf("It's a good one" to { v: Game -> v.dialog = null }), 0xFFE0A060); return true }
        step = 0; tell(q); return true
    }
    private fun tell(q: Grotto) {
        val s = story(q); val o = s.parts.indices.shuffled(Random(q.seed + step)).filter { it >= step }.map { i -> s.parts[i].first to { _: Game -> if (i == step) { step++; g.sound(Sfx.CHIME, pitch = 1f + step * 0.12f); if (step >= 3) told(q) else tell(q) } else { step = 0; g.sound(Sfx.NO); g.dialog = Dialog("The stone goes dark", "That isn't how it goes. Somewhere in the dark, very faintly, somebody clicks their tongue.\n\n(Look at the painted rock again. Each picture has something in it that tells you what came before.)", listOf("From the beginning" to { _: Game -> tell(q) }, "Let me look again" to { v: Game -> v.dialog = null }), 0xFFE0A060) } } } + ("Not yet" to { v: Game -> v.dialog = null })
        g.dialog = Dialog("A stone that listens", (if (step == 0) "It's warm, and when you put your hand on it, it goes very quiet, the way children do.\n\nWhat happened first?" else "\"${s.parts[step - 1].first}…\" The stone glows a little.\n\nAnd then?"), o, 0xFFE0A060)
    }
    private fun told(q: Grotto) {
        val s = story(q); val n = note(q); n.state = DONE; n.day = g.day; g.bump("stories"); g.bump("caves_cleared"); g.gainXp(35 + q.tier * 10); g.sound(Sfx.LEVEL); g.saveRequested = true
        g.dialog = Dialog(s.name, s.end + "\n\nAll along the walls the paint wakes up, a little at a time, and for a moment the whole cave is moving. Something falls out of the stone, into your hand.", listOf("Thank you" to { v: Game -> v.dialog = null; if (v.arcana.known > 0) { if (r.nextFloat() < 0.45f) v.arcana.find(Where.CACHE, "The painters put it here for whoever still knew the story.") else v.arcana.rune("The painters put it here for whoever still knew the story.") }; v.give(I.GOLD, 2 + q.tier); v.give(I.GLIMMER, 5); v.give(I.ECHO, 1) }), 0xFFE0A060)
    }

    // ------------------------------------------------------------------ talking
    fun talk(m: Mob, n: Npc) {
        val q = near ?: return; val s = slots.firstOrNull { it.npc === n } ?: return; m.attend = 5f; m.rest = 0; m.hasGoal = false; n.talks++
        when (q.kind) { Grottos.FOLK -> if (m.build < 1f) child(q, n) else folk(q, s, m, n); Grottos.HERMIT -> hermitTalk(q, s, m, n); Grottos.HIDEOUT -> captive(q, s, m, n); else -> castaway(q, s, m, n) }
    }
    private fun bye(s: String = "Farewell") = s to { q: Game -> q.dialog = null }
    /** They come and live with you. */
    private fun join(q: Grotto, s: Slot, m: Mob, n: Npc, words: String) {
        if (!g.hasHome) { g.dialog = Dialog(n.name, if (g.worlds.away) "\"Where, though? You haven't got a Hearth on this world. Light one, and ask me again.\"" else "\"I'd like that. But you haven't got a home yet, have you? Light a Hearth somewhere, and ask me again.\"", listOf(bye("I will"))); return }
        note(q).gone = note(q).gone or (1 shl s.i); crew.remove(s.i); n.recruited = true; n.wantN = 0; n.lastWorkDay = g.day; g.npcs.add(n); g.bump("recruit"); if (kindOf(n.look) > 0) g.bump("cavefolk_home"); m.dead = true; m.deathT = 0.79f; g.sound(Sfx.QUEST); g.gainXp(15); g.saveRequested = true
        g.dialog = Dialog(n.name, "$words\n\n(${n.name}, ${g.towns.article(n.trade.title.lowercase())}, is going to live in ${g.townName()}. ${n.trade.desc})", listOf(bye("Welcome")), 0xFF7AD86A)
    }
    private fun captive(q: Grotto, s: Slot, m: Mob, n: Npc) {
        val note = note(q); val foes = slots.filter { it.foe }.any { note.slain and (1 shl it.i) == 0 } && g.difficulty > 0
        if (note.flags and FREED == 0) { if (foes) { g.dialog = Dialog("${n.name}, in a cage", "\"Shh! They'll hear you. The big one's got the key. I don't want to seem ungrateful, but could you come back when they're all dead?\"", listOf(bye("Hold on")), 0xFFE8C46A); return }
            g.dialog = Dialog("${n.name}, in a cage", "\"They're gone? All of them? Even the one who whistles?\"\n\nThe lock is mostly rust.", listOf("Break it open" to { v: Game -> val c = q.cage; if (c != null) for (dz in -1..1) for (dx in -1..1) if ((dx != 0 || dz != 0) && v.world.get(c[0] + dx, c[1], c[2] + dz) == B.FENCE) { v.world.set(c[0] + dx, c[1], c[2] + dz, B.AIR); v.chips(c[0] + dx + 0.5f, c[1] + 0.5f, c[2] + dz + 0.5f, B.FENCE, 4) }; note.flags = note.flags or FREED; v.sound(Sfx.WOOD_BREAK); v.bump("freed"); v.gainXp(25); captive(q, s, m, n) }, bye("In a moment")), 0xFFE8C46A); return }
        g.dialog = Dialog(n.name, "\"Eleven weeks,\" says ${n.first}, stretching everything. \"They never even asked for a ransom. I think they'd forgotten what I was for.\"", listOf("Come and live in my town" to { _: Game -> join(q, s, m, n, "\"Has it got a door? One that opens from the inside?\" says ${n.first}. \"Then yes. Yes. Lead on.\"") },
            "You're free. Go wherever you like" to { v: Game -> note(q).gone = note(q).gone or (1 shl s.i); crew.remove(s.i); m.dead = true; m.deathT = 0.79f; v.give(I.SILVER, 30 + v.level * 2); v.give(I.GLIMMER, 3); v.gainXp(15); v.dialog = Dialog(n.name, "\"Then I'm going to go and stand in a field.\"\n\nThey press something into your hand on the way past: it was in their boot the whole time.", listOf(bye())) }, bye("Catch your breath")), 0xFF7AD86A)
    }
    private fun castaway(q: Grotto, s: Slot, m: Mob, n: Npc) {
        g.dialog = Dialog("${n.name}, a castaway", "Three months of beard, or it might be a scarf.\n\n\"You're real, aren't you? I ask because the last one wasn't. I came in to get out of the wind. Then those things woke up, farther in, and I've been sitting very still ever since.\"", listOf("Come and live with my people" to { _: Game -> join(q, s, m, n, "\"People,\" says ${n.first}. \"More than one of them. Good heavens. Do I look all right?\"") },
            "What is this place?" to { v: Game -> v.dialog = Dialog(n.first, "\"It was a ship. Older than anybody's. It came down so long ago that the hill grew over it. There's still something ticking in there, at the back. I shouldn't touch it. But you've got the look of somebody who will.\"", listOf("Go on" to { _: Game -> castaway(q, s, m, n) })) }, bye("Sit tight")), 0xFF7AD86A)
    }

    // ---- hermits
    private fun hermit(q: Grotto): Npc { val s = Random(q.seed + 3); val n = Npcs.make(s); val t = listOf(Trade.FORAGER, Trade.COOK, Trade.MYSTIC, Trade.GUARD)[q.odd % 4]; return Npc(n.name, t, n.look, 0, 0) }
    private fun hermitTalk(q: Grotto, s: Slot, m: Mob, n: Npc) {
        val note = note(q); val first = note.flags and MET == 0; note.flags = note.flags or MET; val k = q.odd % 4; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val fresh = note.asked != g.day
        when (k) {
            0 -> o += (if (fresh) "May I see your maps?" else "(You've seen today's map)") to { v: Game -> v.dialog = null; if (fresh) { note.asked = v.day; val l = chart(2); v.sound(Sfx.MAP); v.dialog = Dialog(n.first, if (l.isEmpty()) "\"You've seen all of them. All the ones that keep still, anyway.\"" else "\"Here, and here. I've not been in either. I just listen at them.\"\n\n(${l.joinToString(" and ") { "${it.name}, ${way(it)}" }}. Marked on your map.)", listOf(bye("Thank you")), 0xFFE8C46A) } }
            1 -> o += (if (fresh) "Something smells good" else "(You've had your soup)") to { v: Game -> v.dialog = null; if (fresh) { note.asked = v.day; v.give(I.STEW, 2); v.hunger = 100f; v.thirst = 100f; v.warmth = 100f; v.sound(Sfx.EAT); v.dialog = Dialog(n.first, "\"It's mushroom. It's always mushroom. There's one in it I've not tried before, so do say if you go blue.\"\n\n(You're full, and warm, and not blue.)", listOf(bye("Delicious")), 0xFFE8C46A) } }
            2 -> o += (if (note.flags and TOLD == 0) "Will you teach me?" else "How's the thread today?") to { v: Game -> if (note.flags and TOLD != 0) v.dialog = Dialog(n.first, "\"Fraying. It's always fraying. That's how you know there's cloth.\"", listOf(bye())) else v.wits.put(n.first, 0xFFC8A8FF, 6, "Answer me this first. If you can't, no hard feelings, and come back tomorrow.") { note.flags = note.flags or TOLD; v.gainXp(20); if (v.arcana.known > 0) v.arcana.find(Where.CACHE, "\"The Weavers taught it to somebody who taught it to me,\" says ${n.first}. \"I was a slow pupil. I've had forty years to practice.\"") else { v.give(I.AETHER, 4); v.give(I.MANA_TONIC, 3) } } }
            else -> o += (if (note.flags and TOLD == 0) "Were you a red hood?" else "Any regrets?") to { v: Game -> if (note.flags and TOLD != 0) v.dialog = Dialog(n.first, "\"The singing. They made us sing.\"", listOf(bye())) else { note.flags = note.flags or TOLD; val (a, mt) = Gear.loot(Random(q.seed), (q.tier + 2 + v.level / 8).coerceAtMost(6), 2, 2); v.give(a, 1, meta = mt); v.give(I.SILVER, 20); val h = grottos.near(v.player.x, v.player.z, 5) { it.kind == Grottos.HIDEOUT && (peek(it)?.state ?: 0) < SEEN }; h?.let { mark(it) }; v.dialog = Dialog(n.first, "\"Nine years. I was good at it. That's the part I don't like.\"\n\n${n.first} goes to the back, and comes back with something wrapped in a red cloth. \"I've kept this sharp in case they found me. You have it. You'll use it on the right people.\"" + (if (h != null) "\n\n\"They've a place ${way(h)}. Mind the big one.\"" else ""), listOf(bye("Thank you")), 0xFFE8C46A) } }
        }
        o += "Why live in a cave?" to { v: Game -> v.dialog = Dialog(n.first, listOf("\"I drew a map of everywhere, and it was very good, and when it was done I found I'd nowhere left to go. So I came in here. Nobody's drawn this.\"", "\"I ran an inn. Forty covers a night, and every one of them wanted it hotter. In here nobody wants it hotter.\"", "\"It's the quiet. The Loom's very loud, if you've the ear for it. In here it's only a hum, and I can think over a hum.\"", "\"There's one way in. You'd be surprised how well you sleep, with one way in.\"")[k], listOf("I see" to { _: Game -> hermitTalk(q, s, m, n) })) }
        if (n.talks > 2 || note.asked > 0 && note.asked != g.day || note.flags and TOLD != 0) o += "There's room for you in my town" to { v: Game -> val sure = v.stat("hermit_${q.key}"); if (sure == 0) { v.stats["hermit_${q.key}"] = v.day + 1; v.dialog = Dialog(n.first, "${n.first} opens their mouth, and shuts it again.\n\n\"Ask me tomorrow,\" they say. \"I'd have to pack. I don't know what I've got. I'd have to look at it all.\"", listOf(bye("Tomorrow, then"))) } else if (v.day < sure) v.dialog = Dialog(n.first, "\"It isn't tomorrow yet. I've got one. It's scratched on the wall.\"", listOf(bye())) else join(q, s, m, n, "There's a pack by the bed. It's been there a while, by the look of it.\n\n\"I thought you'd forgotten,\" says ${n.first}. \"I've said goodbye to the echo. It took it well.\"") }
        o += bye()
        g.dialog = Dialog("${n.name}, a hermit", if (first) "\"A visitor,\" says ${n.first}, to nobody, and then, after a bit of thought, to you. \"Well. Sit. Not on that, that's Gerald.\"\n\nGerald is a mushroom." else listOf("\"Back again? I've moved Gerald.\"", "\"Oh, it's you. I'd just got used to you not being here.\"", "\"In or out! You're letting the dark out.\"")[n.talks % 3], o, 0xFFE8C46A)
    }

    // ---- the peoples of the caves
    fun standing(k: Int) = g.stat("cavefolk_$k")
    fun terms(k: Int): Int = terms.indexOfLast { standing(k) >= it.second }.coerceAtLeast(0)
    private fun warm(k: Int, n: Int) { val was = terms(k); g.bump("cavefolk_$k", n); val now = terms(k); if (now > was) { g.sound(Sfx.FANFARE); g.say("${peoples[k].replaceFirstChar { it.uppercase() }} call you ${if (now == 1) "welcome" else if (now == 2) "a friend" else "family"} now."); if (now == 1) g.bump("cave_peoples") } }
    private fun wish(q: Grotto): Pair<Int, Int> { val s = Random(q.seed * 7 + note(q).asked * 131); val (i, n) = want[q.folk].random(s); return i to n * (if (note(q).asked > 2) 2 else 1) }
    private val hello = listOf(emptyList(),
        listOf("The light on the end of its stalk swings over and looks at you, and then the rest of ${"$"} does.\n\n\"Mmm,\" it hums. \"Mm-mmm?\" And then, as if trying on somebody else's shoes: \"Hello?\"", "\"Mmm-mm! You came back! We hummed about you. It was the short hum, but we did it twice.\"", "\"Come in, come in. Turn your eyes down, they're very loud.\""),
        listOf("You'd taken it for part of the wall. Then it blinks, one eye at a time, and a little gravel falls off.\n\n\"…Good,\" says ${"$"}, after about a minute. You wait. \"…morning,\" it says.", "\"You… again,\" says ${"$"}, and the rock around you seems pleased about it. \"So… soon.\"", "\"Sit,\" says ${"$"}. \"We are… in the middle… of a conversation. It is… very exciting. It should be done… by autumn.\""),
        listOf("Somebody drops out of the roof, turns over twice on the way down, and lands in front of you, all ears.\n\n\"Heard you! Heard you at the river! You hum when you think nobody's there. ${"$"}, that's me, what've you got?\"", "\"It's Squeaky Boot! Squeaky Boot's back! Told you it was the left one!\"", "\"Shh. Shh! …No, go on, I was only listening to a mole.\""))
    private fun folk(q: Grotto, s: Slot, m: Mob, n: Npc) {
        val k = q.folk; val note = note(q); val t = terms(k); val elder = s.i == 0; val o = ArrayList<Pair<String, (Game) -> Unit>>(); val first = note.flags and MET == 0
        if (first) { note.flags = note.flags or MET; if (standing(k) == 0) warm(k, 2) }
        run { if (note.day > g.day) o += "(They've all they need until day ${note.day})" to { v: Game -> v.dialog = null } else { val (id, c) = wish(q); val got = g.inv.count(id); o += "Is there anything you need?" to { v: Game -> v.dialog = Dialog(n.name, asks(k, c, id) + "\n\n(You have $got.)", if (got >= c) listOf("Here you are" to { _: Game -> grant(q, n, id, c) }, bye("Not now")) else listOf(bye("I'll see what I can find") .let { it.first to { w: Game -> w.dialog = null; w.needs.forCave(n.name, q.name, id, c, q.mx, q.mz) } }, bye("Not now"))) } }
            if (t >= 2 && g.stat("cavegift_$k") == 0) o += "✦ You said you had something for me" to { v: Game -> v.stats["cavegift_$k"] = 1; gift(k, n) }
            if (t >= 3 && g.stat("cavekin_$k") == 0) o += "✦ You wanted to see me?" to { v: Game -> v.stats["cavekin_$k"] = 1; kin(k, n) } }
        o += (if (t >= 1) "Let's trade" else "(They don't trade with strangers. Bring them what they need)") to { v: Game -> if (terms(k) >= 1) trade(q, s, m, n) else v.dialog = null }
        o += "What's it like, living down here?" to { v: Game -> v.dialog = Dialog(n.name, lore(k, (n.look + n.talks) % 4), listOf("Go on" to { _: Game -> folk(q, s, m, n) })) }
        val moved = Integer.bitCount(note.gone); if (!elder && t >= 1) o += "Come up and live in my town" to { _: Game -> if (moved >= (if (t >= 2) 3 else 1)) g.dialog = Dialog(n.name, listOf("", "\"Mmm. Somebody has to stay and keep the lights lit. Ask when we've hummed about it longer.\"", "\"One… at a time,\" they say. \"We don't want… to rush.\"", "\"One's gone already! Everybody can't go! Who'd I listen to?\"")[k] + (if (t < 2) "\n\n(When you're friends with them, more will come.)" else ""), listOf(bye())) else join(q, s, m, n, listOf("", "The light goes very bright, and then very small.\n\n\"Is it true about the ceiling?\" hums ${n.first}. \"That there isn't one?\"", "${n.first} thinks about it for so long that you start to wonder.\n\n\"Yes,\" it says, and stands up, and the wall is a different shape.", "\"YES. Yes yes. I've heard your town. I've heard ALL of it. I know what you had for breakfast. When do we go? Now?\"")[k]) }
        o += bye()
        g.dialog = Dialog("${n.name}, ${one[k]}", hello[k][if (first) 0 else 1 + n.talks % 2].replace("$", n.first) + (if (g.worlds.away && first) "\n\n(You've seen their cousins at home, or at home you've seen the cousins of these. Nobody down here can agree which.)" else "") + "\n\n(${peoples[k].replaceFirstChar { it.uppercase() }}: ${terms[t].first.lowercase()}" + (if (t < 3) ", ${standing(k)}/${terms[t + 1].second} toward ${terms[t + 1].first.lowercase()}" else "") + ")", o, listOf(0L, 0xFF9AE8FF, 0xFFA8C888, 0xFFFFC890)[k])
    }
    private fun asks(k: Int, c: Int, id: Int): String { val s = "$c ${I.name(id)}"; return listOf("", "\"We've only ever had the word for it,\" it hums. \"$s. From up there, where it's loud. We'd put it in the middle, and look at it.\"", "\"There is… a thing,\" it says. \"We have wanted it… since my mother was sand. $s. If it isn't… any trouble.\"", "\"$s! I heard somebody say they had it, in a town, and I heard them put it on a shelf, and I've thought about that shelf every day since.\"")[k] }
    private fun grant(q: Grotto, n: Npc, id: Int, c: Int) {
        if (!g.inv.remove(id, c)) { g.dialog = null; return }; g.needs.caveDone(n.name, q.name); val k = q.folk; val note = note(q); note.asked++; note.day = g.day + 2; val s = Random(q.seed + note.asked * 17); val (hi, hn) = have[k].random(s); val m = 1 + min(2, note.asked / 2); g.give(hi, hn * m + 1); g.give(if (k == SLOW) I.GOLD else I.SILVER, if (k == SLOW) 1 else 10 + g.level); g.gainXp(18 + q.tier * 5); g.bump("cave_favors"); g.sound(Sfx.QUEST); warm(k, 9 + r.nextInt(3)); g.saveRequested = true
        g.dialog = Dialog(n.name, listOf("", "Every light in the cave comes over to look. Nobody hums at all, for a moment, and then everybody does.", "It holds it, very carefully, in both hands.\n\n\"Oh,\" says ${n.first}. That's all. But you feel it in the floor.", "\"It's REAL! Listen to it! Listen! It goes tk!\" It goes round the whole cave, from hand to hand, and everybody listens to it, and it goes tk.")[k] + "\n\n(${I.name(hi)} ×${hn * m + 1}, for your trouble. They'll have thought of something else in a couple of days.)", listOf(bye("You're welcome")), 0xFF7AD86A)
    }
    private fun trade(q: Grotto, s: Slot, m: Mob, n: Npc) {
        val k = q.folk; val rr = Random(q.seed + g.day * 7919 + s.i * 31); val t = terms(k); val w = want[k].shuffled(rr).take(3); val h = have[k].shuffled(rr).take(3)
        val o = w.indices.map { i -> val (a, x) = w[i]; val (b, y) = h[i]; val yy = if (t >= 2) y + max(1, y / 3) else y; "$x ${I.name(a)} (you have ${g.inv.count(a)}) for $yy ${I.name(b)}" to { v: Game -> if (v.inv.count(a) < x) { v.sound(Sfx.NO); v.say("You need $x ${I.name(a)} for that.") } else { v.inv.remove(a, x); v.give(b, yy); v.sound(Sfx.COINS); v.bump("cave_trades"); if (v.stat("cavetrade_day") != v.day) { v.stats["cavetrade_day"] = v.day; warm(k, 2) }; trade(q, s, m, n) } } }
        g.dialog = Dialog("${n.first}'s trades", listOf("", "It lays everything out on a cap, by how brightly it glows.", "It turns over one hand. There's something in it. It might have been in there for years.", "\"Look with your ears. No? All right, look with your eyes, then. Weird.\"")[k] + (if (t >= 2) "\n\n(A little extra, for a friend.)" else ""), o + bye("That's all"), 0xFFE8C46A)
    }
    private fun gift(k: Int, n: Npc) {
        when (k) { LANTERN -> { if (g.arcana.known > 0) g.arcana.find(Where.CACHE, "\"It's a hum,\" says ${n.first}, \"but if you hum it with your hands…\"") else { g.give(I.AETHER, 6); g.give(I.MANA_TONIC, 4) }; g.give(B.LANTERN, 8); g.dialog = Dialog(n.name, "They stand around you in a ring, and all their lights go the same color. They hum something with a great many parts, and at the end of it you find you know it.\n\n(And eight lanterns, in case it's dark where you live.)", listOf(bye("Thank you")), 0xFF9AE8FF) }
            SLOW -> { g.arcana.rune("${n.first} has been keeping it in a hand since before there were people. It takes a while to open."); g.give(I.STEEL, 6); g.give(I.GOLD, 4); g.dialog = Dialog(n.name, "\"This was… left here,\" says ${n.first}. \"By the ones who wove. They said… give it to somebody… who comes twice.\"\n\nIt opens its hand. That takes most of an hour. You don't mind.", listOf(bye("Thank you")), 0xFFA8C888) }
            else -> { val l = chart(8); g.give(I.HEARTH_TOKEN, 3); g.sound(Sfx.MAP); g.dialog = Dialog(n.name, "\"Everything,\" says ${n.first}. \"Everything we can hear from here. Ready? Get a pen.\"\n\n(${l.size} caves, marked on your map.)", listOf(bye("Thank you")), 0xFFFFC890) } }
    }
    private fun kin(k: Int, n: Npc) {
        val (id, meta) = Gear.loot(Random(g.seed + k * 97), 6, 4, 4); g.give(id, 1, meta = meta); g.give(I.ECHO, 3); g.give(I.STAR_METAL, 3); g.gainXp(80); g.sound(Sfx.VICTORY)
        g.dialog = Dialog(n.name, listOf("", "\"There's a place in the hum,\" says ${n.first}, \"where somebody's missing. It's always been there. We tried you in it, last night, and it fits.\"", "\"There is… a stone,\" says ${n.first}, \"with all our names. We have… started on yours. The first line… is done.\"\n\nYou look. It's a very straight line.", "\"We took a vote! It was loud! You're one of us now. You've got the wrong ears, and nobody's going to mention it.\"")[k] + "\n\n(They've given you something their best makers have been working on since the day you first walked in.)", listOf(bye("I'd be honored")), 0xFFFFD27A)
    }
    private fun lore(k: Int, i: Int) = listOf(emptyList(), listOf("\"Quiet, and blue. We've a hundred and six words for dark. You've only got the one, haven't you? You poor thing.\"", "\"One of us went up, once. She came back and hummed about it for a year. She said it was very tall, and there was a hot thing in it, looking at everybody.\"", "\"The light's called a wick. You're born with it. If it goes out you've only got to ask somebody for a bit of theirs.\"", "\"We don't sleep. We dim.\""), listOf("\"It is… all right,\" they say, and think about it. \"There was… an earthquake. That was… nice.\"", "\"We were… the hill,\" they say. \"Then somebody… asked us a question. And we thought… it would be rude… not to answer.\"", "\"You are… very fast,\" they say, kindly. \"Is it… tiring?\"", "\"I had… a bird on me… once,\" they say. They don't say anything else, but they're smiling. It'll be there all day."), listOf("\"LOUD. You wouldn't know. You've got those little ears. There's a beetle, three rooms back, and he will not stop.\"", "\"We know everything! Everything that's been said, anyway. People don't say the important bits, mostly. They sort of breathe them.\"", "\"Never go out in the day. It's not the light. It's the BIRDS. All at once! With nobody in charge!\"", "\"Your old cat, in town? She says the same thing about you every night. It's nice. I shouldn't tell you. It's nice, though.\""))[k][i]
    private val small = listOf(emptyList(), listOf("\"Are you broken? Your light's gone out.\" It leans over, very serious, and touches its own light to your forehead. \"There.\"", "\"I can hum my whole name. Want to hear? It takes till bedtime.\""), listOf("\"I'm four,\" it says. \"Four… hundred.\"", "\"Tag,\" it says, and touches your knee, and is off, at a tremendous crawl."), listOf("\"What's a horse? I've heard one. Is it a kind of door?\"", "\"I know a secret about you! I know it! I'm not telling!\" It looks like it might burst."))
    private fun child(q: Grotto, n: Npc) { g.sound(Sfx.GIGGLE, g.player.x, g.player.z, 1.2f); g.dialog = Dialog(n.name, small[q.folk][n.talks % 2], listOf(bye(if (q.folk == SLOW) "Run away, slowly" else "Oh, really?")), 0xFFFFC890) }

    // ------------------------------------------------------------------ hearing about them
    private fun way(q: Grotto) = "${sqrt(g.dist2(q.mx.toFloat(), q.mz.toFloat(), g.player.x, g.player.z)).toInt()} paces to the ${g.dirName(q.mx - g.player.x, q.mz - g.player.z)}"
    private fun mark(q: Grotto) { val n = note(q); if (n.state < HEARD) n.state = HEARD; g.saveRequested = true }
    /** Puts the nearest few you haven't heard of on your map. */
    private fun chart(k: Int): List<Grotto> { val out = ArrayList<Grotto>(); repeat(k) { grottos.near(g.player.x, g.player.z, 5) { q -> (peek(q)?.state ?: 0) == 0 && q !in out }?.let { out += it; mark(it) } }; return out }
    /** From the Hearth: has anybody seen one? */
    fun ask() {
        g.dialog = null; if (!grottos.on) { g.say(if (g.worlds.away) "Nobody's found a cave on this world. There may not be any: it isn't that kind of place." else "Nobody's found one."); return }
        val p = g.player; val q = grottos.near(p.x, p.z, 3) { (peek(it)?.state ?: 0) in HEARD..SEEN } ?: grottos.near(p.x, p.z, 5) { (peek(it)?.state ?: 0) < BEEN }
        if (q == null) { g.say("Nobody knows of any you haven't been in already. Try asking from another town."); return }
        mark(q); g.sound(Sfx.CHIME); g.guideTo(q.name, q.mx + 0.5f, q.mz + 0.5f); g.say("There's a cave, ${way(q)}. ${g.npcs.randomOrNull(r)?.first ?: "Somebody"} calls it ${q.name}. It's marked on your map.")
    }
    private fun dawn() {
        if (!g.hasHome || g.tutor.on || !grottos.on) return
        val x = g.homeX.toFloat(); val z = g.homeZ.toFloat()
        // somebody's been out walking
        if (g.npcs.size > 1 && r.nextFloat() < (if (g.stat("caves_seen") + g.stat("caves_told") == 0) 0.8f else 0.16f) && all().values.count { it.state == HEARD } < 2) grottos.near(x, z, 3) { (peek(it)?.state ?: 0) == 0 }?.let { q -> mark(q); g.bump("caves_told"); val who = g.npcs.randomOrNull(r)?.first ?: "Somebody"; g.say("$who was out walking, and found a cave: ${q.name}, ${way(q)}. It's on your map."); g.kin.tell("$who found a cave in the hills, and calls it ${q.name}.") }
        // and somebody's come up to see what all the noise is about
        val k = (1..3).filter { terms(it) >= 2 }.randomOrNull(r); if (k != null && r.nextFloat() < 0.14f && g.npcs.count { kindOf(it.look) > 0 } < 4 + Settlement.level(g) * 2 && (g.housing() > g.pop() || g.pop() < 12)) { val n = person(Random(r.nextInt()), k); n.recruited = true; n.lastWorkDay = g.day; g.npcs.add(n); g.bump("recruit"); g.bump("cavefolk_home"); g.say("${n.name}, ${one[k]}, has come up out of the hills to live in ${g.townName()}. They'd heard about you."); g.kin.tell("${n.name}, ${one[k]}, came up out of the hills to live here.") }
        // a den doesn't stay empty for ever
        for (n in all().values) if (n.state == DONE && n.slain != 0 && g.day - n.day > 14 && r.nextFloat() < 0.12f && n.flags and FREED == 0) { n.slain = 0; n.state = SEEN }
    }
    fun markers(out: ArrayList<Game.Place>) { val l = notes[g.worlds.id] ?: return; if (!grottos.on) return; for ((k, n) in l) { if (n.state == 0) continue; val q = grottos.of((k shr 32).toInt(), k.toInt()) ?: continue; out += Game.Place(q.name + (if (n.state == DONE) " (quiet now)" else if (n.state < BEEN) " (not explored)" else ""), icon(q), q.mx + 0.5f, q.mz + 0.5f, if (n.state < BEEN) 0xFFFFD890 else if (q.kind == Grottos.FOLK) 0xFF9AE8FF else 0xFFB8A890, Game.PlaceKind.CACHE) } }

    // ------------------------------------------------------------------ what's in the chest
    fun loot(q: Grotto, x: Int, y: Int, z: Int): Inventory {
        val c = Inventory(18); val s = Random(q.seed + x * 31 + z); val t = q.tier; val alien = g.worlds.away; fun some(id: Int, n: Int, p: Float = 1f) { if (s.nextFloat() < p) c.add(id, n) }
        some(I.SILVER, 10 + s.nextInt(16) + t * 8); fun gear(up: Int, rare: Int) { val (a, m) = Gear.loot(s, (t + up + (if (alien) 2 else 0)).coerceAtMost(6), rare, rare); c.add(a, 1, m) }
        when (q.kind) {
            Grottos.DEN -> { some(I.BONE, 4); some(I.HIDE, 3); some(I.FUR, 3); gear(1, 1); some(I.HEAL_DRAUGHT, 2, 0.6f) }
            Grottos.GLOW -> { some(I.GEL, 5); some(I.GLIMMER, 4); some(I.MANA_TONIC, 2); some(I.PEARL, 1 + s.nextInt(2)); some(I.AETHER, 2, 0.6f); gear(0, 1) }
            Grottos.FOLK -> { some(I.GLIMMER, 3); some(I.AETHER, 2); some(I.GOLD, 2, 0.6f); some(I.HONEYCAKE, 1, 0.4f); g.say("They watch you open it. Nobody minds. It turns out it was always for visitors.") }
            Grottos.HIDEOUT -> { some(I.SILVER, 25); some(I.GOLD, 1 + s.nextInt(3)); some(I.STEEL, 3); some(I.ARROW, 20); gear(1, 1); gear(1, 2) }
            Grottos.NEST -> { some(I.CLOTH, 3); some(I.FIBER, 12); some(I.HEAL_DRAUGHT, 2); gear(1, 1); gear(2, 2); some(I.EMBER_GLAND, 2, 0.5f) }
            Grottos.CRYSTAL -> { some(if (alien) I.STARGLASS else I.GLIMMER, 4 + s.nextInt(4)); some(I.AETHER, 3 + t); some(I.GOLD, 2); gear(1, 1) }
            Grottos.SLEEPER -> { some(I.GOLD, 4 + t); some(I.AETHER, 3); some(I.ECHO, 1); gear(3, 2); gear(3, 3); if (asleep(q)) { stir += 45f; g.say("The lid creaks. It would.") } }
            Grottos.WRECK -> { some(I.STAR_METAL, 4 + s.nextInt(4)); some(I.STARFUEL, 3); some(I.CIRCUIT, 2); some(I.STARGLASS, 3); gear(2, 2) }
            else -> { some(I.GLIMMER, 3); gear(1, 1) }
        }
        if (alien) some(I.STARFUEL, 2, 0.5f); g.bump("cave_chests"); return c
    }

    // ------------------------------------------------------------------ kept in the save
    fun write(o: DataOutputStream) {
        o.writeInt(1); val c = calms.toMap(); o.writeInt(c.size); for ((k, v) in c) { o.writeLong(k); o.writeInt(v.size); for (q in v) o.writeLong(q) }; val pd = pending.toList(); o.writeInt(pd.size); for (k in pd) o.writeLong(k)
        val n = notes.toMap(); o.writeInt(n.size); for ((w, l) in n) { o.writeLong(w); val e = l.toMap(); o.writeInt(e.size); for ((k, v) in e) { o.writeLong(k); for (q in intArrayOf(v.state, v.gone, v.slain, v.day, v.flags, v.asked)) o.writeInt(q) } }
    }
    fun read(i: DataInputStream) {
        i.readInt(); calms.clear(); pending.clear(); notes.clear(); repeat(i.readInt()) { val k = i.readLong(); calms[k] = LongArray(i.readInt()) { i.readLong() } }; repeat(i.readInt()) { pending += i.readLong() }
        repeat(i.readInt()) { val w = i.readLong(); val l = ConcurrentHashMap<Long, CaveNote>(); repeat(i.readInt()) { val k = i.readLong(); val v = CaveNote(); v.state = i.readInt(); v.gone = i.readInt(); v.slain = i.readInt(); v.day = i.readInt(); v.flags = i.readInt(); v.asked = i.readInt(); l[k] = v }; notes[w] = l }; loaded = true
    }
}
