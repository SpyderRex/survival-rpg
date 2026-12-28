package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.AlienGen
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Race
import com.spyderrex.sigilwild.engine.World
import com.spyderrex.sigilwild.engine.WorldKind
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What you know of a world you've set foot on. */
class WorldNote(val id: Long, val name: String) {
    var lastDay = 0; var firstDay = 0
    /** Which obelisks are awake (bits), what's been brought, and whether the guardian has fallen and the Heart has woken. */
    var obelisks = 0; var brought = 0; var titan = false; var healed = false
    var colony = ""; var level = -1; var pop = 0; var works = 0
    /** People who have set out for it while you were elsewhere. */
    var newcomers = 0
    /** How it stands between you and its people, and what's been done here (see Peoples); whether it's been laid out yet; and ground of yours that nothing's to be put on. */
    val v = IntArray(Peoples.LEN); var laid = false; var keep: List<IntArray> = emptyList()
    val step: Int get() = if (healed) 4 else if (Integer.bitCount(obelisks) < 3) 0 else if (brought == 0) 1 else if (!titan) 2 else 3
}

/** The body plan of a creature: worked out from its world, so every world has animals of its own. */
class Genome(seed: Int, val role: Int) {
    private val r = java.util.Random(seed * 48271L + role * 7919L)
    private fun f(a: Float, b: Float) = a + r.nextFloat() * (b - a)
    val legs = if (role == FLYER) 0 else intArrayOf(2, 4, 4, 6, 8)[r.nextInt(5)]
    val len = f(0.26f, 0.5f); val wide = f(0.16f, 0.3f); val tall = f(0.13f, 0.26f); val leg = f(0.22f, 0.62f)
    val neck = if (r.nextFloat() < 0.45f) f(0.15f, 0.6f) else 0.05f; val head = f(0.12f, 0.22f); val eyes = intArrayOf(1, 2, 2, 3, 5)[r.nextInt(5)]
    val horns = r.nextInt(4); val tail = f(0f, 0.7f); val fins = r.nextInt(3); val segs = 1 + r.nextInt(3); val glow = r.nextFloat() < 0.45f; val spots = r.nextBoolean()
    val c1 = hue(r.nextFloat(), f(0.35f, 0.7f), f(0.5f, 0.95f)); val c2 = hue(r.nextFloat(), f(0.3f, 0.8f), f(0.45f, 1f)); val eye = hue(r.nextFloat(), 0.5f, 1f)
    val name = A[r.nextInt(A.size)] + (if (role == HUNTER) H else if (role == FLYER) F else G).let { it[r.nextInt(it.size)] }
    private fun hue(h: Float, s: Float, v: Float): Long { val i = (h * 6).toInt() % 6; val q = h * 6 - (h * 6).toInt(); val p = v * (1 - s); val a = v * (1 - s * q); val b = v * (1 - s * (1 - q))
        val (x, y, z) = when (i) { 0 -> Triple(v, b, p); 1 -> Triple(a, v, p); 2 -> Triple(p, v, b); 3 -> Triple(p, a, v); 4 -> Triple(b, p, v); else -> Triple(v, p, a) }
        return ((x * 255).toLong() shl 16) or ((y * 255).toLong() shl 8) or (z * 255).toLong() }
    companion object { const val GRAZER = 0; const val FLYER = 1; const val HUNTER = 2
        private val A = listOf("Glass", "Moss", "Bell", "Dust", "Velvet", "Lantern", "Thistle", "Ember", "Slow", "Moon", "Ribbon", "Hush", "Copper", "Pepper", "Violet", "Salt")
        private val G = listOf("back", "hoof", "grazer", "lope", "waddler", "strider", "browser", "calf"); private val F = listOf("wing", "drifter", "kite", "moth", "sail", "flit"); private val H = listOf("jaw", "stalker", "fang", "lash", "creeper", "maw", "reaver") }
}

/** The world under your feet, and every other world you've been to. Only the one you stand on is awake; the rest are kept, whole, for when you come back. */
class Worlds(private val g: Game) {
    @Volatile var planet: Planet? = null          // null: the first world
    var id = 0L
    val notes = ConcurrentHashMap<Long, WorldNote>()
    val standing = ConcurrentHashMap<String, Int>()
    val away get() = planet != null
    val here: WorldNote get() = notes.getOrPut(id) { WorldNote(id, planet?.name ?: "Sigilwild").also { it.firstDay = g.day } }
    val tale: Tale? get() = planet?.takeIf { it.stones }?.let { Tales.of(it.kind) }
    val fauna: List<Genome> by object { var k = Long.MIN_VALUE; var v = emptyList<Genome>(); operator fun getValue(t: Any?, p: Any?): List<Genome> { if (k != id) { val s = planet?.seed ?: 1; v = listOf(Genome(s, 0), Genome(s, 1), Genome(s, 2), Genome(s + 5, 0), Genome(s + 5, 2)); k = id }; return v } }
    val healedCount get() = notes.values.count { it.healed }
    private val r get() = g.rnd

    fun gravity() = planet?.gravity ?: 1f
    fun placeName(): String? = planet?.let { "${it.name} · ${Biome.nameOf(g.world.gen.biome(floor(g.player.x).toInt(), floor(g.player.z).toInt()))}" }

    // ------------------------------------------------------------------ going from one world to another
    private fun file(w: Long): File? = g.saveBase?.let { File(it.path + ".w" + java.lang.Long.toHexString(w)) }
    fun known(w: Long) = notes.containsKey(w)

    /** Leaves this world as it is and steps onto another. The caller decides where you stand. */
    fun go(to: Long) { synchronized(g.saveLock) {
        if (to == id) return
        if (g.deep.active) g.deep.leave(true)
        g.arcana.clear(); g.realms.quit(); g.envoys.leaving(); g.caves.clear(); noteDown(); g.space.left()?.let { here.lastDay = it }; g.sea.drop()
        val crew = g.npcs.filter { it.following }
        val pets = g.mobs.filter { it.tame && !it.herd && !it.sitting && !it.dead }
        g.riders.leaving(crew); g.npcs.removeAll(crew.toSet()); if (id == 0L && g.hasHome) g.colonies.leavingHome(); g.mobs.removeAll(pets.toSet())
        file(id)?.let { try { stash(it) } catch (e: Exception) { g.say("(${e.javaClass.simpleName})") } }
        clear()
        become(if (to == 0L) null else Cosmos.planet(g.homeSeed, to))
        val f = file(to); val back = f != null && f.exists()
        if (back) try { restore(f!!) } catch (e: Exception) { clear() }
        g.sea.settle(back); g.peoples.arrive()
        g.npcs.addAll(crew); for (m in pets) { m.x = g.player.x; m.z = g.player.z; m.perch = 0; m.settle(); g.mobs.add(m) }
        g.riders.landed(crew); g.kin.relink(); val n = here
        if (!back) { val sp = g.world.gen.spawnPoint(); g.player.x = sp[0] + 0.5f; g.player.y = sp[1] + 0.1f; g.player.z = sp[2] + 0.5f; g.spawnX = g.player.x; g.spawnY = g.player.y; g.spawnZ = g.player.z }
        g.started = false; g.graceT = max(g.graceT, 5f); val laid = g.colonies.arrive()
        if (back && !laid && g.hasHome) { val d = g.day - n.lastDay; if (d >= 1) { g.folk.whileAway(d, n); g.towns.dawn(d); if (!away) g.works.dawn(d); g.sea.port.dawn(d) } }
        n.lastDay = g.day; g.saveRequested = true
        if (!Cosmos.isDeck(to)) { g.bump("world_visit"); if (!back && to != 0L) g.bump("world_new") }
    } }
    fun noteDown() { val n = here; n.lastDay = g.day; if (g.hasHome) { n.colony = g.townName(); n.level = Settlement.level(g); n.pop = g.npcs.count { !it.following } + g.towns.others.sumOf { it.pop }; g.stats["towns_$id"] = g.towns.count; n.works = g.buildings.count { it.done } } else { n.level = -1; n.pop = 0 }; if (id == 0L) g.stats["men_home"] = g.realms.soldiers() }

    /** Makes a world the one under your feet (its own land, weather and weight). */
    fun become(p: Planet?) {
        val old = g.world
        planet = p; id = p?.id ?: 0L
        g.seed = p?.seed ?: g.homeSeed
        if (p != null && p.soc != null || p?.goal != com.spyderrex.sigilwild.engine.Goal.STONES) p?.let { q -> notes[q.id]?.let { g.peoples.dress(q, it) } }
        g.world = World(g.seed, p).also { it.radius = old.radius }
        g.roads.mind(g.world); g.caves.mind(g.world); old.shutdown()
        safe = null; breath = 1f; spawnT = 0f
    }
    /** A save that was made on another world: hand the edits read from it to the right land. */
    fun adopt(w: Long) { if (w == 0L) return; val p = Cosmos.planet(g.homeSeed, w) ?: return; val e = g.world.edits; val dry = g.world.gen.dryZones.toList(); become(p); g.world.edits.putAll(e); g.world.gen.dryZones.addAll(dry); g.peoples.arrive() }

    private fun clear() {
        g.envoys.clear()
        g.solved.clear(); g.tabletBySanctum.clear(); g.riddlesRead.clear(); g.chests.clear(); g.lights.clear(); g.opened.clear(); g.cachesKnown.clear(); g.bossesDown.clear(); g.explored.clear()
        g.hasHome = false; g.homeX = 0; g.homeY = 0; g.homeZ = 0; g.towns.clear(); g.lampNight = -1; g.npcs.clear(); g.buildings.clear(); g.boats.clear(); g.riding = null; g.marks.clear(); g.waypoints.clear(); g.hasPin = false; g.planted.clear(); g.campLevel = 0; g.mapColors.clear(); g.mapStamp++
        g.mobs.clear(); g.drops.clear(); g.projectiles.clear(); g.particles.clear(); g.glows.clear(); g.clearJobs(); g.mount = null; g.planMode = null; g.openChest = Long.MIN_VALUE; g.cancelAct()
        g.sky.built = false; g.sky.flying = false; g.skim.drop(); g.rail.stop(); for (k in g.stats.keys) if (k.startsWith("ship") || k.startsWith("ev_")) g.stats.remove(k)
        g.dungeon = null; g.weather = Weather.CLEAR; g.weatherAmt = 0f; g.blessT = 0f; g.wardT = 0f
    }

    private fun inv(o: DataOutputStream, i: Inventory) { o.writeInt(i.size); for (k in 0 until i.size) { o.writeShort(i.ids[k]); o.writeShort(i.counts[k]); o.writeShort(i.wear[k]); o.writeInt(i.meta[k]) } }
    private fun inv(i: DataInputStream): Inventory { val n = i.readInt(); val v = Inventory(n); for (k in 0 until n) { v.ids[k] = i.readShort().toInt(); v.counts[k] = i.readShort().toInt(); v.wear[k] = i.readShort().toInt(); v.meta[k] = i.readInt() }; return v }

    fun stash(f: File) {
        g.sky.store()
        val tmp = File(f.path + ".tmp")
        DataOutputStream(BufferedOutputStream(java.util.zip.GZIPOutputStream(FileOutputStream(tmp)), 1 shl 16)).use { o ->
            o.writeInt(3); val p = g.player
            for (v in floatArrayOf(p.x, p.y, p.z, g.spawnX, g.spawnY, g.spawnZ)) o.writeFloat(v)
            for (s in listOf(g.solved, g.opened, g.cachesKnown, g.bossesDown, g.lights)) { val l = s.toList(); o.writeInt(l.size); for (k in l) o.writeLong(k) }
            val tb = g.tabletBySanctum.toMap(); o.writeInt(tb.size); for ((k, v) in tb) { o.writeLong(k); o.writeInt(v) }
            val rr = g.riddlesRead.toMap(); o.writeInt(rr.size); for ((k, v) in rr) { o.writeLong(k); o.writeUTF(v) }
            val ch = g.chests.toMap(); o.writeInt(ch.size); for ((k, v) in ch) { o.writeLong(k); inv(o, v) }
            val ed = g.world.edits.toMap(); o.writeInt(ed.size); for ((k, m) in ed) { val l = m.toMap(); o.writeLong(k); o.writeInt(l.size); for ((i, b) in l) { o.writeInt(i); o.writeByte(b.toInt()) } }
            o.writeBoolean(g.hasHome); o.writeInt(g.homeX); o.writeInt(g.homeY); o.writeInt(g.homeZ); o.writeInt(g.campLevel)
            val np = g.npcs.toList(); o.writeInt(np.size); for (n in np) { o.writeUTF(n.name); o.writeInt(n.trade.ordinal); o.writeInt(n.look); o.writeBoolean(n.hutBuilt); o.writeInt(n.lastWorkDay); o.writeInt(n.lastServiceDay); o.writeInt(n.talks) }
            val bs = g.buildings.toList(); o.writeInt(bs.size); for (b in bs) { o.writeUTF(b.plan.name); o.writeInt(b.x); o.writeInt(b.y); o.writeInt(b.z); o.writeInt(b.rot); o.writeInt(b.remaining) }
            val bo = g.boats.toList(); o.writeInt(bo.size); for (b in bo) { o.writeFloat(b.x); o.writeFloat(b.y); o.writeFloat(b.z); o.writeFloat(b.yaw) }
            val mk = g.marks.toMap(); o.writeInt(mk.size); for ((k, v) in mk) { o.writeLong(k); o.writeInt(v) }
            val wp = g.waypoints.toList(); o.writeInt(wp.size); for (w in wp) { o.writeUTF(w.name); o.writeFloat(w.x); o.writeFloat(w.y); o.writeFloat(w.z) }
            o.writeBoolean(g.hasPin); o.writeFloat(g.pinX); o.writeFloat(g.pinZ); o.writeUTF(g.pinName)
            val pl = g.planted.toMap(); o.writeInt(pl.size); for ((k, v) in pl) { o.writeLong(k); o.writeFloat(v) }
            val pt = g.pets.toList(); o.writeInt(pt.size); for (m in pt) { o.writeUTF(m.type.name); o.writeFloat(m.x); o.writeFloat(m.y); o.writeFloat(m.z); o.writeInt(m.hp); o.writeUTF(m.petName) }
            val dz = g.world.gen.dryZones.toList(); o.writeInt(dz.size); for (z in dz) for (v in z) o.writeFloat(v)
            val st = g.stats.filterKeys { it.startsWith("ship") || it.startsWith("ev_") }; o.writeInt(st.size); for ((k, v) in st) { o.writeUTF(k); o.writeInt(v) }
            val mc = g.mapColors.toMap(); o.writeInt(mc.size); for ((k, c) in mc) { o.writeLong(k); for (v in c) { o.writeShort(((v shr 8) and 0xF800) or ((v shr 5) and 0x7E0) or ((v shr 3) and 0x1F)) } }
            g.towns.write(o); g.kin.write(o)
        }
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    private fun restore(f: File) {
        DataInputStream(BufferedInputStream(java.util.zip.GZIPInputStream(FileInputStream(f)), 1 shl 16)).use { i ->
            val ver = i.readInt(); val p = g.player; p.x = i.readFloat(); p.y = i.readFloat(); p.z = i.readFloat(); g.spawnX = i.readFloat(); g.spawnY = i.readFloat(); g.spawnZ = i.readFloat()
            for (s in listOf(g.solved, g.opened, g.cachesKnown, g.bossesDown, g.lights)) repeat(i.readInt()) { s.add(i.readLong()) }
            repeat(i.readInt()) { val k = i.readLong(); g.tabletBySanctum[k] = i.readInt() }
            repeat(i.readInt()) { val k = i.readLong(); g.riddlesRead[k] = i.readUTF() }
            repeat(i.readInt()) { val k = i.readLong(); g.chests[k] = inv(i) }
            repeat(i.readInt()) { val k = i.readLong(); val n = i.readInt(); val m = ConcurrentHashMap<Int, Byte>(n * 2 + 1); repeat(n) { val q = i.readInt(); m[q] = i.readByte() }; g.world.edits[k] = m }
            g.hasHome = i.readBoolean(); g.homeX = i.readInt(); g.homeY = i.readInt(); g.homeZ = i.readInt(); g.campLevel = i.readInt()
            repeat(i.readInt()) { val n = Npc(i.readUTF(), Trade.entries[i.readInt().coerceIn(0, Trade.entries.size - 1)], i.readInt(), 0, 0, true); n.hutBuilt = i.readBoolean(); n.lastWorkDay = i.readInt(); n.lastServiceDay = i.readInt(); n.talks = i.readInt(); g.npcs.add(n) }
            repeat(i.readInt()) { val b = Building(Plan.valueOf(i.readUTF()), i.readInt(), i.readInt(), i.readInt(), i.readInt()); b.remaining = i.readInt(); g.buildings.add(b); if (b.remaining > 0) g.resumeBuilding(g.buildings.size - 1) }
            repeat(i.readInt()) { g.boats.add(Game.Boat(i.readFloat(), i.readFloat(), i.readFloat(), i.readFloat())) }
            repeat(i.readInt()) { val k = i.readLong(); g.marks[k] = i.readInt() }
            repeat(i.readInt()) { g.waypoints.add(Game.Waypoint(i.readUTF(), i.readFloat(), i.readFloat(), i.readFloat())) }
            g.hasPin = i.readBoolean(); g.pinX = i.readFloat(); g.pinZ = i.readFloat(); g.pinName = i.readUTF()
            repeat(i.readInt()) { val k = i.readLong(); g.planted[k] = i.readFloat() }
            repeat(i.readInt()) { val m = Mob(MobType.valueOf(i.readUTF()), i.readFloat(), i.readFloat(), i.readFloat()); m.hp = i.readInt().coerceAtLeast(1); m.petName = i.readUTF(); m.sitting = true; m.tame = true; m.homeX = m.x; m.homeZ = m.z; g.mobs.add(m) }
            repeat(i.readInt()) { g.world.gen.dryZones.add(floatArrayOf(i.readFloat(), i.readFloat(), i.readFloat())) }
            repeat(i.readInt()) { val k = i.readUTF(); g.stats[k] = i.readInt() }
            repeat(i.readInt()) { val k = i.readLong(); val c = IntArray(256); for (q in 0 until 256) { val v = i.readShort().toInt() and 0xFFFF; c[q] = (0xFF shl 24) or (((v shr 11) and 31) * 255 / 31 shl 16) or (((v shr 5) and 63) * 255 / 63 shl 8) or ((v and 31) * 255 / 31) }; g.mapColors[k] = c }
            if (ver >= 2) { g.towns.read(i); g.reworkAll() }
            if (ver >= 3) g.kin.read(i, false)
            g.caves.settle()
            g.sky.load(); g.towns.tidy()
        }
    }
    fun forgetAll() { val b = g.saveBase ?: return; b.absoluteFile.parentFile?.listFiles { q -> q.name.startsWith(b.name + ".w") }?.forEach { it.delete() } }

    // ---- kept in the main save
    fun write(o: DataOutputStream) {
        noteDown(); o.writeLong(id); val l = notes.values.toList(); o.writeInt(l.size)
        for (n in l) { o.writeLong(n.id); o.writeUTF(n.name); o.writeInt(n.lastDay); o.writeInt(n.firstDay); o.writeInt(n.obelisks); o.writeInt(n.brought); o.writeBoolean(n.titan); o.writeBoolean(n.healed); o.writeUTF(n.colony); o.writeInt(n.level); o.writeInt(n.pop); o.writeInt(n.works); o.writeInt(n.newcomers) }
        val s = standing.toMap(); o.writeInt(s.size); for ((k, v) in s) { o.writeUTF(k); o.writeInt(v) }
    }
    fun read(i: DataInputStream): Long {
        val cur = i.readLong()
        repeat(i.readInt()) { val n = WorldNote(i.readLong(), i.readUTF()); n.lastDay = i.readInt(); n.firstDay = i.readInt(); n.obelisks = i.readInt(); n.brought = i.readInt(); n.titan = i.readBoolean(); n.healed = i.readBoolean(); n.colony = i.readUTF(); n.level = i.readInt(); n.pop = i.readInt(); n.works = i.readInt(); n.newcomers = i.readInt(); notes[n.id] = n }
        repeat(i.readInt()) { val k = i.readUTF(); standing[k] = i.readInt() }
        // worlds you knew before their people had cities keep who they had, and the lie of their land
        if (g.stat("peoples") == 0) { g.stats["peoples"] = 1; for (n in notes.values) if (n.id != 0L) g.stats["old_${n.id}"] = 1 } else for (n in notes.values) if (g.stat("old_${n.id}") == 0) n.laid = true
        Cosmos.remember(notes.keys.filter { g.stat("old_$it") > 0 }.toSet())
        return cur
    }

    // ------------------------------------------------------------------ living on another world
    /** Breath left in your suit, 0..1, on worlds without air. */
    @Volatile var breath = 1f
    private var safe: FloatArray? = null; private var safeT = 0f; private var burnT = 0f; private var spawnT = 0f; private var chokeT = 0f
    val airless get() = planet?.breathable == false && planet?.kind != WorldKind.ORBIT && !g.deep.active
    private fun sheltered(): Boolean {
        if (g.sea.aboard || g.sea.indoors) return true
        val v = g.voyage; if (v.parkedHere && g.dist2(v.x, v.z, g.player.x, g.player.z) < 15f * 15f) return true
        if (g.hasHome && g.dist2(g.homeX + 0.5f, g.homeZ + 0.5f, g.player.x, g.player.z) < g.safeRadius().let { it * it }) return true
        val px = floor(g.player.x).toInt(); val py = floor(g.player.y).toInt(); val pz = floor(g.player.z).toInt()
        for (dy in 0..1) for (dz in -2..2) for (dx in -2..2) { val b = g.world.get(px + dx, py + dy, pz + dz); if (b == B.BULB || b == B.OBELISK_LIT) return true }
        return false
    }

    fun step(dt: Float) {
        Mob.grav = gravity(); val p = planet ?: return; val pl = g.player
        if (g.deep.active) return
        // ---- air
        if (airless) {
            if (sheltered() || g.voyage.suit >= 3) breath = min(1f, breath + dt * 0.35f)
            else { breath = max(0f, breath - dt / (150f * (1 + g.voyage.suit))); g.tip("air", "There's no air here. Your suit holds a few minutes of breath, shown under your gauges. It fills again near your ship, by your Hearth, and beside glowing Lantern Bulbs, which breathe out.") }
            if (breath < 0.2f) g.tip("air_low", "Your air is running low. Go back to your ship, or find a glowing Lantern Bulb.")
            if (breath <= 0f) { chokeT += dt; if (chokeT > 1.2f) { chokeT = 0f; g.hurt(5f, "the airless dark") } }
        } else breath = 1f
        // ---- the ground itself
        val under = g.world.get(floor(pl.x).toInt(), floor(pl.y - 0.1f).toInt(), floor(pl.z).toInt())
        if (under == B.LAVA && pl.onGround) { burnT -= dt; if (burnT <= 0f) { burnT = 0.7f; g.hurt(if (g.voyage.suit >= 2) 3f else 8f, "molten rock"); pl.vy = 6f; for (i in 0 until 8) g.particles.add(Particle(pl.x, pl.y + 0.2f, pl.z, r.nextFloat() * 4 - 2, 2f + r.nextFloat() * 3, r.nextFloat() * 4 - 2, 0.6f, 0xFFFF9A30.toInt(), 0.09f, 6f, true)) } }
        safeT -= dt
        if (safeT <= 0f) { safeT = 0.8f; if (pl.onGround && under > 0 && under != B.LAVA && under != B.CLOUD && !g.voyage.lifting) safe = floatArrayOf(pl.x, pl.y, pl.z) }
        if (p.kind == WorldKind.ORBIT && pl.y < 33f && g.started && !g.voyage.lifting && !g.voyage.landing) { val s = safe ?: floatArrayOf(g.spawnX, g.spawnY, g.spawnZ); pl.x = s[0]; pl.y = s[1] + 0.3f; pl.z = s[2]; pl.vx = 0f; pl.vy = 0f; pl.vz = 0f; pl.fallSpeed = 0f; g.sound(Sfx.PORTAL); g.say("The line on your belt snaps tight, thinks about it, and reels you in.") }
        if (p.kind == WorldKind.ISLES && pl.y < 7f && g.started) { val s = safe ?: floatArrayOf(g.spawnX, g.spawnY, g.spawnZ); pl.x = s[0]; pl.y = s[1] + 0.3f; pl.z = s[2]; pl.vx = 0f; pl.vy = 0f; pl.vz = 0f; pl.fallSpeed = 0f; g.hp = max(1f, g.hp - 4f); g.sound(Sfx.PORTAL); g.say("The clouds catch you, consider you, and put you back.") }
        // ---- drifting motes of the world's own color
        if (p.kind != WorldKind.ORBIT && r.nextFloat() < dt * 7f) { val c = p.leaf; val a = r.nextFloat() * 6.283f; val d = 3f + r.nextFloat() * 11f; val col = (0xFF shl 24) or ((c[0] * 200).toInt().coerceIn(0, 255) shl 16) or ((c[1] * 200).toInt().coerceIn(0, 255) shl 8) or (c[2] * 200).toInt().coerceIn(0, 255)
            when (p.kind) { WorldKind.EMBER -> g.particles.add(Particle(pl.x + cos(a) * d, pl.y + r.nextFloat() * 4, pl.z + sin(a) * d, 0.3f, 0.8f, 0f, 3f, 0xFFFF8A3A.toInt(), 0.04f, -0.2f, true)); WorldKind.ICE -> g.particles.add(Particle(pl.x + cos(a) * d, pl.y + 5f, pl.z + sin(a) * d, 0.5f, -0.8f, 0.2f, 4f, 0xFFF0F8FF.toInt(), 0.04f, 0.1f)); WorldKind.DUST, WorldKind.AXIOM -> {}
                else -> g.particles.add(Particle(pl.x + cos(a) * d, pl.y + 0.5f + r.nextFloat() * 3, pl.z + sin(a) * d, r.nextFloat() * 0.5f - 0.25f, 0.12f, r.nextFloat() * 0.5f - 0.25f, 4f, col, 0.045f, 0f, true)) } }
        spawnT -= dt; if (spawnT <= 0f) { spawnT = 1.1f; spawn(p) }
        heart(p)
    }

    // ------------------------------------------------------------------ creatures and people
    private fun spawn(p: Planet) {
        if (p.kind == WorldKind.ORBIT || g.sea.layer > 0 || g.sea.diving) return
        if (g.caves.here != null) return
        if (g.underground && p.kind != WorldKind.ISLES) { cave(); return }
        val pl = g.player
        val calm = g.mobs.count { it.type == MobType.GRAZER || it.type == MobType.GLIDER }; val foes = g.mobs.count { it.type.hostile }
        val a = r.nextFloat() * 6.283f; val d = 20f + r.nextFloat() * 18f; val x = floor(pl.x + cos(a) * d).toInt(); val z = floor(pl.z + sin(a) * d).toInt()
        if (!g.world.ready(x, z)) return
        val y = top(x, z); if (y < 8) return
        val ground = g.world.get(x, y - 1, z); if (ground == B.LAVA || ground == B.CLOUD) return
        val wet = ground == B.WATER; val f = fauna
        if (p.sites.any { (it.type == Planet.CITY || it.type == Planet.HAMLET) && g.dist2(it.x.toFloat(), it.z.toFloat(), x.toFloat(), z.toFloat()) < (it.r + 6f) * (it.r + 6f) } || g.peoples.base(x.toFloat(), z.toFloat())) return
        if (g.hasHome && g.dist2(x.toFloat(), z.toFloat(), g.homeX.toFloat(), g.homeZ.toFloat()) < g.safeRadius().let { it * it }) return
        val q = r.nextFloat()
        if (q < 0.16f && calm < 12) { val ge = f[1]; repeat(1 + r.nextInt(3)) { g.mobs.add(Mob(MobType.GLIDER, x + r.nextFloat() * 3, y + 2.5f + r.nextFloat() * 3, z + r.nextFloat() * 3).also { it.epithet = ge.name; it.genome = ge }) }; return }
        if (wet || p.kind == WorldKind.DUST && q > 0.6f) return
        if (q < 0.55f) { if (calm < 9) { val ge = if (r.nextFloat() < 0.65f) f[0] else f[3]; repeat(1 + r.nextInt(3)) { g.mobs.add(Mob(MobType.GRAZER, x + 0.5f + it, y.toFloat(), z + 0.5f).also { m -> m.epithet = ge.name; m.genome = ge }) } } }
        else { val cap = Difficulty.hostileCap[g.difficulty] / (if (here.healed) (if (p.goal == com.spyderrex.sigilwild.engine.Goal.HUNT && !p.stones) 4 else 2) else 1); val night = g.daylight < 0.3f; if (foes < cap && (night || r.nextFloat() < 0.35f) && d > 24f) { val ge = if (r.nextFloat() < 0.7f) f[2] else f[4]; g.mobs.add(Mob(MobType.STALKER, x + 0.5f, y.toFloat(), z + 0.5f, danger(), champion = r.nextFloat() < 0.05f * g.rule.champ).also { it.epithet = ge.name; it.genome = ge; it.way = wayOf(ge) }) } }
    }
    private fun cave() {
        if (g.mobs.count { it.type.hostile } >= min(5, Difficulty.hostileCap[g.difficulty])) return
        val a = r.nextFloat() * 6.283f; val d = 12f + r.nextFloat() * 10f; val x = floor(g.player.x + cos(a) * d).toInt(); val z = floor(g.player.z + sin(a) * d).toInt(); val py = floor(g.player.y).toInt()
        for (dy in -5..5) { val y = py + dy; if (g.world.get(x, y, z) == B.AIR && g.world.get(x, y + 1, z) == B.AIR && g.world.get(x, y - 1, z).let { it > 0 && B.solid[it] }) { val ge = fauna[4]; g.mobs.add(Mob(MobType.STALKER, x + 0.5f, y.toFloat(), z + 0.5f, danger()).also { it.epithet = ge.name; it.genome = ge; it.way = wayOf(ge) }); return } }
    }
    /** Each kind of hunter goes about it one way, and it's never the same on two worlds. */
    fun wayOf(ge: Genome): Int = kotlin.math.abs(ge.name.hashCode() / 13) % 6
    fun danger() = (planet?.danger ?: 0) + ((g.level - 1) * g.rule.pace * 0.7f).toInt()
    private fun top(x: Int, z: Int): Int { for (y in 90 downTo 4) { val b = g.world.get(x, y, z); if (b < 0) return -1; if (b != B.AIR && (B.solid[b] || b == B.WATER)) return y + 1 }; return -1 }

    fun native(race: Race, rr: Random): Npc {
        val syl = when (race) { Race.SELENAI -> listOf("Ixa", "Sel", "Oru", "Nae", "Vii", "Lio"); Race.GRUMM -> listOf("Bod", "Krug", "Omm", "Dra", "Hod", "Gar"); Race.MYCELLE -> listOf("Pim", "Tup", "Mush", "Oolo", "Bim", "Nup"); Race.COGNI -> listOf("Tock", "Escap", "Fuse", "Verd", "Pend", "Cam"); Race.VESHI -> listOf("Kir", "Sii", "Tchi", "Ruu", "Wen", "Aki"); Race.LUMEN -> listOf("Glow", "Ah", "Hmm", "Lull", "Bright", "Soft")
            Race.SKARN -> listOf("Hrolf", "Ygg", "Bersi", "Skadi", "Thok", "Una"); Race.KESH -> listOf("Tiz", "Sef", "Nim", "Rahi", "Zu", "Pasha"); Race.AUREL -> listOf("Prime", "Theta", "Corol", "Axi", "Euclid", "Sum"); Race.THRENN -> listOf("Alder", "Moss", "Rowan", "Fen", "Birk", "Haw"); Race.VASK -> listOf("Drax", "Korr", "Vhen", "Zhul", "Tarn", "Ursk"); Race.ORRIN -> listOf("Maren", "Tolly", "Bess", "Corin", "Isla", "Wick") }
        val e = when (race) { Race.SELENAI -> listOf("ra", "wen", "iel"); Race.GRUMM -> listOf("dun", "ack", "ro"); Race.MYCELLE -> listOf("pin", "kins", "o"); Race.COGNI -> listOf("-Nine", "-Forty", "-Two"); Race.VESHI -> listOf("rik", "aya", "ss"); Race.LUMEN -> listOf("", "er", "ling")
            Race.SKARN -> listOf("ssen", "vald", "dottir"); Race.KESH -> listOf("ri", "", "mek"); Race.AUREL -> listOf("-Exact", "-and-a-Half", "us"); Race.THRENN -> listOf("root", "wise", "down"); Race.VASK -> listOf(" the Second", "a", "ok"); Race.ORRIN -> listOf("", " Hale", " Wray") }
        val n = Npc(syl[rr.nextInt(syl.size)] + e[rr.nextInt(e.size)], Trade.entries[rr.nextInt(Trade.entries.size)], ((race.ordinal + 1) shl 24) or rr.nextInt(1 shl 20), 0, 0)
        val w = Tales.asks[race]!!; val (i, k) = w[rr.nextInt(w.size)]; n.wantId = i; n.wantN = k; return n
    }
    fun friends(race: Race) = standing[race.name] ?: 0
    fun befriend(race: Race, k: Int) { val before = friends(race); standing[race.name] = before + k; for (t in listOf(3, 8, 15)) if (before < t && before + k >= t) g.say("The ${race.folk} ${if (t == 3) "have started saving you a seat" else if (t == 8) "count you as a friend" else "tell stories about you"}.") }

    /** Someone from another people. */
    fun nativeDialog(m: Mob, n: Npc) {
        val race = n.race ?: return; val col = race.skin; val f = friends(race)
        val opts = ArrayList<Pair<String, (Game) -> Unit>>()
        val done = g.stat("gift_${n.name}_$id") > 0
        if (n.wantN > 0 && !done) opts += "Is there anything you need?" to { _ -> g.dialog = Dialog(n.name, "\"${n.wantN} ${I.name(n.wantId)}, if you can spare it. We'd remember it.\"\n\nYou have ${g.inv.count(n.wantId)}.", if (g.inv.count(n.wantId) >= n.wantN) listOf("Here you are" to { _: Game ->
                g.inv.remove(n.wantId, n.wantN); g.needs.answered(n.name); g.bump("gift_${n.name}_$id"); g.bump("alien_gift"); befriend(race, 2); planet?.let { if (it.race == race) g.peoples.feel(it, 5) }; g.give(I.SILVER, 10 + n.wantN * 3 + f); g.give(if (r.nextBoolean()) I.STARFUEL else I.GLIMMER, 2); g.gainXp(12); g.sound(Sfx.QUEST)
                g.dialog = Dialog(n.name, "\"You kept your word. That's rarer than star metal out here.\"\n\nThe ${race.folk} think well of you.", listOf("Good" to { _: Game -> g.dialog = null }), col) }, "Not now" to { _: Game -> g.dialog = null }) else listOf("I'll look for some" to { _: Game -> g.dialog = null; g.needs.asked(n, m) }), col) }
        opts += "Trade" to { _ -> trade(n, race) }
 
        val pl = planet; if (pl?.soc != null && pl.race == race && !g.peoples.shut(pl)) opts += "Take me to ${pl.soc!!.leader}" to { _ -> g.dialog = null; g.peoples.audience(pl) }
        if (pl != null && g.peoples.errands.on(pl)) opts += "Tell me about this world" to { _ -> val q = g.peoples.errands.objective(pl); g.dialog = Dialog(n.name, "\"${pl.kind.blurb}\"\n\n" + (if (g.peoples.errands.over(pl)) "\"And you've put it right. We talk about it all the time. It's getting a bit much, honestly.\"" else g.peoples.errands.intro(pl)), listOf("Thank you" to { _: Game -> g.dialog = null; q?.second?.let { g.guideTo(q.first.substringBefore(" ("), it[0], it[1]) } }), col) }
        else opts += "Tell me about this world" to { _ -> val t = tale; g.dialog = Dialog(n.name, "\"${planet?.kind?.blurb ?: "It's the one with the good bread."}\"\n\n" + (if (t == null) "" else "\"The old stones remember more than we do. There are three, and then there's the Heart. " + (if (here.healed) "You woke it! We all felt it.\"" else "Nobody's been able to wake it.\"")) + "\n\nThey mark the nearest one on your map.", listOf("Thank you" to { _: Game -> g.dialog = null }), col) }
        opts += (if (f >= 3 || done) "Would you come and live with us?" else "(They don't know you well enough to join you yet)") to { _ -> if (f >= 3 || done) {
            if (g.friends() >= g.partyMax()) g.dialog = Dialog(n.name, "\"I would. But look at all of you already! Let someone settle down first, and ask me again.\"\n\n(Your party is full.)", listOf("Fair enough" to { _: Game -> g.dialog = null }), col)
            else { g.needs.answered(n.name); n.recruited = true; n.wantN = 0; n.following = true; n.hutBuilt = true; g.npcs.add(n); g.bump("recruit"); g.bump("alien_recruit"); m.dead = true; m.deathT = 0.79f; g.sound(Sfx.QUEST); g.dialog = Dialog(n.name, "\"Yes. Show me everything.\"\n\n${n.name} joins your party. Take them to any world where you've kindled a Hearth, and tell them to go home: they'll settle there. ${n.trade.desc}", listOf("Welcome aboard" to { _: Game -> g.dialog = null }), col) } } else g.dialog = null }
        opts += "Farewell" to { _ -> g.dialog = null }
        val gr = Tales.greetings[race]!!; g.dialog = Dialog("${n.name}, one of the ${race.folk}", "${race.blurb}\n\n\"${gr[(n.look + n.talks) % gr.size]}\"", opts, col)
    }

    /** What each people sells, for silver or in kind. The better they know you, the kinder the price. */
    fun trade(n: Npc?, race: Race) {
        val f = friends(race); val soft = if (g.peoples.knows(com.spyderrex.sigilwild.engine.Art.STARTONGUE)) 0.75f else 1f; val e = planet?.takeIf { it.race == race }?.let { g.peoples.era(it) } ?: 3
        fun p(k: Int) = max(1, ((k - f / 3) * soft).toInt())
        val goods = listOf(I.STARFUEL to 6, I.POD_FRUIT to 2, I.HEAL_DRAUGHT to 7) + when (race) { Race.SELENAI -> listOf(B.TELESCOPE to 30, I.STARGLASS to 5, B.CRYSTAL to 4, I.MANA_TONIC to 6); Race.GRUMM -> listOf(I.STEEL to 8, I.STAR_METAL to 12, I.IRON to 4, B.OBSIDIAN to 3); Race.MYCELLE -> listOf(I.STEW to 6, I.BREAD to 3, I.SEEDS to 2, B.CAP_BLUE to 3); Race.COGNI -> listOf(I.BRASS_INGOT to 7, B.GEAR to 5, B.AETHER_LAMP to 12, I.AETHER_LENS to 9); Race.VESHI -> listOf(I.CLOTH to 5, I.FEATHER to 1, I.LEATHER to 4, B.CLOUD to 3); Race.LUMEN -> listOf(I.AETHER to 10, I.GLIMMER to 4, B.SKYGLASS to 6, I.ECHO to 25)
            Race.SKARN -> listOf(I.FUR to 4, I.COOKED_FISH to 2, I.STEEL to 9, B.ICE to 1); Race.KESH -> listOf(I.CLOTH to 4, B.SANDSTONE to 1, I.GLIMMER to 5, B.LANTERN to 4); Race.AUREL -> listOf(B.MARBLE to 1, B.SKYGLASS to 6, I.STARGLASS to 6, B.CLOCK to 20); Race.THRENN -> listOf(I.SEEDS to 1, B.MOONBLOOM to 3, I.HEAL_DRAUGHT to 5, B.PALE_LOG to 1); Race.VASK -> listOf(I.STEEL to 7, B.OBSIDIAN to 2, I.IRON to 3, I.STAR_METAL to 13); Race.ORRIN -> listOf(I.BREAD to 2, B.TIMBER to 2, I.CLOTH to 5, I.COOKED_FISH to 2) } + (if (e >= 5) listOf(I.CIRCUIT to 22, I.STAR_METAL to 11) else if (e <= 1) listOf(I.FIBER to 1, I.HIDE to 2) else emptyList())
        val opts = ArrayList<Pair<String, (Game) -> Unit>>(); val have = g.inv.count(I.SILVER) + (if (g.atCamp()) g.stockpile.count(I.SILVER) else 0)
        for ((id2, c) in goods) { val cost = p(c); opts += ((if (have < cost) "✗ " else "") + "${I.name(id2)}: $cost silver") to { _ -> if (g.inv.count(I.SILVER) >= cost) { g.inv.remove(I.SILVER, cost); g.give(id2, 1); g.sound(Sfx.PICKUP); befriendSlowly(race) } else g.say("Not enough silver in your pack."); trade(n, race) } }
        // they buy what they like
        for ((id2, k) in Tales.asks[race]!!) if (g.inv.count(id2) >= k) opts += "Sell $k ${I.name(id2)} for ${6 + f / 2 + k} silver" to { _ -> if (g.inv.remove(id2, k)) { g.give(I.SILVER, 6 + f / 2 + k); befriendSlowly(race) }; trade(n, race) }
        opts += "Done" to { _ -> g.dialog = null }
        g.dialog = Dialog(if (n != null) "Trading with ${n.name}" else "${race.folk} market", "You have ${g.inv.count(I.SILVER)} silver.\n\nThe ${race.folk} like ${Tales.asks[race]!!.joinToString(", ") { I.name(it.first).lowercase() }}.", opts, race.skin)
    }
    private var pennies = 0
    private fun befriendSlowly(race: Race) { if (++pennies % 4 == 0) befriend(race, 1) }

    // ------------------------------------------------------------------ the story of a world
    /** Handles obelisks, Hearts and old tablets. True if it was one of them. */
    fun interact(x: Int, y: Int, z: Int, bid: Int): Boolean {
        if (planet == null || g.deep.active) return false; if (g.peoples.errands.interact(x, y, z)) return true
        if (bid == B.TABLET) { val k = abs(x * 31 + z * 17 + planet!!.seed) % Tales.ruins.size; if (g.stats.put("ruin_$k", 1) == null) { g.gainXp(6); g.bump("ruin_read") }; g.reading = "A tablet, older than the wall around it:\n\n\"${Tales.ruins[k]}\""; return true }
        val p = planet ?: return false; val t = tale ?: return false; val n = here
        when (bid) {
            B.OBELISK, B.OBELISK_LIT -> {
                val k = p.sites.filter { it.type == Planet.OBELISK }.indexOfFirst { it.x == x && it.z == z }; if (k < 0) return true
                if (n.obelisks and (1 shl k) == 0) { n.obelisks = n.obelisks or (1 shl k); g.world.set(x, y, z, B.OBELISK_LIT); g.sound(Sfx.CHIME, x + 0.5f, z + 0.5f, 0.7f + k * 0.15f); g.gainXp(10); g.bump("obelisk")
                    for (i in 0 until 40) g.particles.add(Particle(x + 0.5f, y + 1f + r.nextFloat() * 3, z + 0.5f, r.nextFloat() * 3 - 1.5f, 1f + r.nextFloat() * 2, r.nextFloat() * 3 - 1.5f, 1.4f, 0xFF9AE8FF.toInt(), 0.08f, -0.5f, true)) }
                val c = Integer.bitCount(n.obelisks)
                g.reading = "${t.title.uppercase()}\n\n\"${t.lines[k]}\"\n\n" + (if (c < 3) "$c of 3 obelisks awake. The others are marked on your map." else if (n.brought == 0) "All three are awake, and they ask one thing of you: ${t.ask.replaceFirstChar { it.lowercase() }} (${t.n} ${I.name(t.item)}). Bring it to the World's Heart." else "The stone hums, content.")
            }
            B.HEART -> {
                val c = Integer.bitCount(n.obelisks)
                when {
                    n.healed -> g.say("The Heart of ${p.name} beats slowly under your hand. It knows you.")
                    c < 3 -> g.reading = "THE HEART OF ${p.name.uppercase()}\n\nIt's asleep. Three obelisks stand somewhere on this world, and none of them has been read in a very long time. ($c of 3 awake.)"
                    n.brought == 0 -> if (g.inv.count(t.item) >= t.n) { g.inv.remove(t.item, t.n); n.brought = 1; g.sound(Sfx.CHIME, pitch = 0.5f); titan(p, t, x, y, z) } else g.reading = "THE HEART OF ${p.name.uppercase()}\n\nThe obelisks are awake, and the Heart is listening. ${t.ask}.\n\nIt needs ${t.n} ${I.name(t.item)}. You have ${g.inv.count(t.item)}."
                    !n.titan -> { if (g.mobs.none { it.type == MobType.TITAN && !it.dead }) titan(p, t, x, y, z) else g.say("${t.titan} stands between you and the Heart.") }
                    else -> wake(p, t, n, x, y, z)
                }
            }
            else -> return false
        }
        return true
    }
    private fun titan(p: Planet, t: Tale, x: Int, y: Int, z: Int) {
        val a = r.nextFloat() * 6.283f; val m = Mob(MobType.TITAN, x + 0.5f + cos(a) * 6f, y.toFloat() + 0.2f, z + 0.5f + sin(a) * 6f, danger()); m.epithet = t.titan; m.genome = Genome(p.seed + 77, Genome.HUNTER); m.homeX = x + 0.5f; m.homeZ = z + 0.5f; m.aggro = true
        g.mobs.add(m); g.say("${t.titan} rises to see who's asking."); g.sound(Sfx.ROAR_BIG, m.x, m.z, 0.8f)
    }
    private fun wake(p: Planet, t: Tale, n: WorldNote, x: Int, y: Int, z: Int) {
        if (!n.healed) g.arcana.find(Where.WORLD, "${p.name} is well again. It's given you something to remember it by."); n.healed = true; g.bump("heart"); g.give(I.WORLD_HEART, 1); g.give(I.STARFUEL, 6); g.give(I.SILVER, 60 + p.danger * 10); g.gainXp(80 + p.danger * 10); g.sound(Sfx.LEVEL); p.race?.let { befriend(it, 5) }
        val (id2, m) = Gear.loot(r, 3, 2, 3); g.give(id2, 1, false, m); g.stats.merge("gift_${p.kind.name}", 1, Int::plus); g.refreshGear(); g.hp = g.maxHp.toFloat()
        for (i in 0 until 90) { val a = r.nextFloat() * 6.283f; g.particles.add(Particle(x + 0.5f, y + 1.5f, z + 0.5f, cos(a) * (2 + r.nextFloat() * 6), 1f + r.nextFloat() * 6, sin(a) * (2 + r.nextFloat() * 6), 2.2f, 0xFFFF9AD0.toInt(), 0.1f, 1f, true)) }
        g.reading = "${t.title.uppercase()}\n\n${t.heart}\n\nThe Heart of ${p.name} is awake, and gives you a thread of itself. +8 life.\n${t.gift}."
        g.saveRequested = true
    }
    private fun heart(p: Planet) { if (here.brought == 1 && !here.titan) { val h = p.sites.firstOrNull { it.type == Planet.HEART } ?: return; val d = g.dist2(h.x.toFloat(), h.z.toFloat(), g.player.x, g.player.z); if (d < 14f * 14f && g.mobs.none { it.type == MobType.TITAN && !it.dead } && g.world.ready(h.x, h.z)) tale?.let { titan(p, it, h.x, g.world.gen.height(h.x, h.z) + 1, h.z) } } }
    fun onKill(m: Mob) {
        when (m.type) {
            MobType.GRAZER -> { g.give(I.STRANGE_MEAT, 1 + r.nextInt(2)); g.give(I.HIDE, 1); if (r.nextFloat() < 0.4f) g.give(I.FUR, 1); g.gainXp(2) }
            MobType.GLIDER -> { g.give(I.FEATHER, 1 + r.nextInt(2)); if (m.genome?.glow == true) g.give(I.GLIMMER, 1); g.gainXp(1) }
            MobType.STALKER -> { g.give(I.BONE, 1); if (r.nextFloat() < 0.4f) g.give(I.GLIMMER, 1); if (r.nextFloat() < 0.2f) g.give(I.STARFUEL, 1); if (r.nextFloat() < 0.35f) g.give(I.STRANGE_MEAT, 1); g.gainXp(5 + m.level) }
            MobType.TITAN -> if (tale == null || m.side == 2) { g.gainXp(60 + m.level * 6); g.give(I.STAR_METAL, 3); repeat(2) { val (a, b) = Gear.loot(r, 3, 1, 2); g.dropAt(m.x + it, m.y + 0.6f, m.z, a, 1, b) } } else { here.titan = true; g.gainXp(60 + m.level * 6); g.give(I.STAR_METAL, 3); repeat(2) { val (a, b) = Gear.loot(r, 3, 1, 2); g.dropAt(m.x + it, m.y + 0.6f, m.z, a, 1, b) }; g.say("${m.title} kneels, and is still. The Heart is waiting for you."); g.sound(Sfx.VICTORY) }
            else -> {}
        }
    }
    fun loot(x: Int, y: Int, z: Int): Inventory? {
        val p = planet ?: return null; val c = Inventory(18); val q = Random(p.seed * 31 + x * 7 + z)
        val st = p.sites.firstOrNull { abs(it.x - x) <= it.r && abs(it.z - z) <= it.r }; val village = st != null && (st.type == Planet.CITY || st.type == Planet.HAMLET); val best = st?.type == Planet.VAULTS || st?.type == Planet.LAIR; if (best) { val (a, b) = Gear.loot(q, min(6, 3 + p.danger / 2), 2, min(4, 2 + p.danger / 4)); c.add(a, 1, b); c.add(I.STAR_METAL, 3 + q.nextInt(4)); c.add(I.AETHER, 3); c.add(I.SILVER, 60 + q.nextInt(80)) }
        c.add(I.SILVER, 6 + q.nextInt(14)); c.add(I.STARFUEL, 1 + q.nextInt(3)); c.add(listOf(I.POD_FRUIT, I.STAR_JAM, I.BREAD).random(q), 2 + q.nextInt(3)); c.add(listOf(I.STARGLASS, I.STAR_METAL, I.AETHER, I.GLIMMER, I.BRASS_INGOT).random(q), 1 + q.nextInt(4))
        if (!village) { val (a, b) = Gear.loot(q, min(3, 1 + p.danger / 2), 1, min(3, p.danger / 3)); c.add(a, 1, b); if (q.nextFloat() < 0.3f) c.add(I.HEAL_DRAUGHT, 2) }
        return c
    }

    fun heartSpot(): FloatArray? = planet?.sites?.firstOrNull { it.type == Planet.HEART }?.let { floatArrayOf(it.x + 0.5f, it.z + 0.5f) }
    /** What to do on this world, and where. */
    fun objective(): Pair<String, FloatArray?>? {
        val p = planet ?: return null; if (g.peoples.errands.on(p)) return g.peoples.errands.objective(p); val t = tale ?: return null; val n = here
        fun site(ty: Int) = p.sites.filter { it.type == ty }
        val h = site(Planet.HEART).firstOrNull()?.let { floatArrayOf(it.x + 0.5f, it.z + 0.5f) }
        return when (n.step) {
            0 -> { val o = site(Planet.OBELISK).filterIndexed { i, _ -> n.obelisks and (1 shl i) == 0 }.minByOrNull { g.dist2(it.x.toFloat(), it.z.toFloat(), g.player.x, g.player.z) }; "Wake the three obelisks (${Integer.bitCount(n.obelisks)}/3)" to o?.let { floatArrayOf(it.x + 0.5f, it.z + 0.5f) } }
            1 -> { val k = g.inv.count(t.item); (if (k < t.n) "${t.ask}: ${I.name(t.item)} $k/${t.n}" else "Take it to the World's Heart") to (if (k < t.n) null else h) }
            2 -> "Face ${t.titan} at the World's Heart" to h
            3 -> "Lay your hand on the World's Heart" to h
            else -> null
        }
    }
    fun markers(): List<Game.Place> {
        val p = planet ?: return emptyList(); val n = here; val out = ArrayList<Game.Place>()
        g.peoples.places(p, out)
        if (p.stones) p.sites.filter { it.type == Planet.OBELISK }.forEachIndexed { i, s -> out.add(Game.Place(if (n.obelisks and (1 shl i) != 0) "Obelisk (awake)" else "Silent obelisk", "▮", s.x + 0.5f, s.z + 0.5f, 0xFF9AD0FF, Game.PlaceKind.SANCTUM)) }
        if (p.stones) p.sites.firstOrNull { it.type == Planet.HEART }?.let { if (Integer.bitCount(n.obelisks) >= 1) out.add(Game.Place("The World's Heart", "❤", it.x + 0.5f, it.z + 0.5f, 0xFFFF7AB0, Game.PlaceKind.CATACOMB)) }
        if (g.voyage.parkedHere) out.add(Game.Place("Your ship", "▲", g.voyage.x, g.voyage.z, 0xFFFFE8A0, Game.PlaceKind.BOAT))
        return out
    }
}
