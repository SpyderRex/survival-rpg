package com.spyderrex.sigilwild.game

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/** Binary save: the seed plus everything that differs from a freshly generated world. */
object Save {
    private const val MAGIC = 0x53494757  // "SIGW"
    private const val VERSION = 14

    /**
     * The game goes on while this happens. Everything small is copied out at once, while nothing can change; the land, which is most of it,
     * is written afterwards, and nobody has to stand still for it.
     */
    fun write(g: Game, file: File) = synchronized(g.fileLock) {
        val first = java.io.ByteArrayOutputStream(1 shl 16); val last = java.io.ByteArrayOutputStream(1 shl 17)
        val land = synchronized(g.saveLock) { DataOutputStream(first).use { before(g, it) }; DataOutputStream(last).use { after(g, it) }; g.world.edits }
        val tmp = File(file.path + ".tmp")
        DataOutputStream(BufferedOutputStream(FileOutputStream(tmp), 1 shl 16)).use { o ->
            first.writeTo(o)
            val all = land.entries.toList(); o.writeInt(all.size); var at = IntArray(512); var id = ByteArray(512)
            for ((key, m) in all) {
                // counted as they're copied: somebody may be building here this very moment
                var n = 0; for ((i, b) in m) { if (n == at.size) { at = at.copyOf(n * 2); id = id.copyOf(n * 2) }; at[n] = i; id[n] = b; n++ }
                o.writeLong(key); o.writeInt(n); for (k in 0 until n) { o.writeInt(at[k]); o.writeByte(id[k].toInt()) }
            }
            last.writeTo(o)
        }
        writeMap(g, File(file.path + ".map"))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
    private fun before(g: Game, o: DataOutputStream) {
            o.writeInt(MAGIC); o.writeInt(VERSION); o.writeInt(g.homeSeed)
            o.writeFloat(g.time); o.writeInt(g.day)
            // on a train, you're as good as home: nobody should wake up hanging in the air
            val p = g.player; val rail = g.rail.riding
            o.writeFloat(if (rail) g.spawnX else p.x); o.writeFloat(if (rail) g.spawnY else p.y); o.writeFloat(if (rail) g.spawnZ else p.z); o.writeFloat(g.camYaw); o.writeFloat(g.camPitch)
            o.writeFloat(g.hp); o.writeFloat(g.hunger); o.writeFloat(g.thirst); o.writeFloat(g.warmth); o.writeFloat(g.mana)
            o.writeInt(g.level); o.writeInt(g.xp)
            o.writeFloat(g.spawnX); o.writeFloat(g.spawnY); o.writeFloat(g.spawnZ)
            o.writeInt(g.armor); o.writeInt(g.selected); o.writeInt(g.spell); o.writeBoolean(g.introSeen)
            writeInv(o, g.inv)
            o.writeInt(g.ranks.size); for (r in g.ranks) o.writeInt(r)
            o.writeInt(g.solved.size); for (k in g.solved) o.writeLong(k)
            o.writeInt(g.tablets.size); for (t in g.tablets) o.writeInt(t)
            o.writeInt(g.tabletBySanctum.size); for ((k, v) in g.tabletBySanctum) { o.writeLong(k); o.writeInt(v) }
            o.writeInt(g.riddlesRead.size); for ((k, v) in g.riddlesRead) { o.writeLong(k); o.writeUTF(v) }
            val ch = g.chests.filterKeys { it != Game.HOLD_KEY }; o.writeInt(ch.size); for ((k, inv) in ch) { o.writeLong(k); writeInv(o, inv) }
            o.writeInt(g.lights.size); for (k in g.lights) o.writeLong(k)
            o.writeInt(g.biomesSeen.size); for (b in g.biomesSeen) o.writeInt(b)
    }
    // (between the two comes the land)
    private fun after(g: Game, o: DataOutputStream) {
            // v2: quests and counters
            o.writeInt(g.questIndex); o.writeInt(g.taskDay); o.writeInt(g.tasksDone)
            g.sky.store(); g.skim.store()
            o.writeInt(g.stats.size); for ((k, v) in g.stats) { o.writeUTF(k); o.writeInt(v) }
            o.writeInt(g.tasks.size)
            for (t in g.tasks) { o.writeUTF(t.title); o.writeUTF(t.key); o.writeInt(t.target); o.writeInt(t.start); o.writeInt(t.xp); o.writeInt(t.rewardId); o.writeInt(t.rewardN); o.writeBoolean(t.done) }
            // v3: equipment, skills, caches
            o.writeInt(Slot.COUNT); for (k in 0 until Slot.COUNT) { o.writeInt(g.equip[k]); o.writeInt(g.equipMeta[k]); o.writeInt(g.equipWear[k]) }
            o.writeInt(g.skillXp.size); for (x in g.skillXp) o.writeInt(x)
            o.writeInt(g.opened.size); for (k in g.opened) o.writeLong(k)
            o.writeInt(g.cachesKnown.size); for (k in g.cachesKnown) o.writeLong(k)
            // v4: home, people, difficulty
            o.writeInt(g.difficulty); o.writeBoolean(g.hasHome); o.writeInt(g.homeX); o.writeInt(g.homeY); o.writeInt(g.homeZ); o.writeInt(g.lampNight)
            o.writeInt(g.npcs.size)
            for (n in g.npcs) { o.writeUTF(n.name); o.writeInt(n.trade.ordinal); o.writeInt(n.look); o.writeBoolean(n.hutBuilt); o.writeBoolean(n.following); o.writeInt(n.lastWorkDay); o.writeInt(n.lastServiceDay); o.writeInt(n.talks) }
            // v5: buildings
            o.writeInt(g.buildings.size)
            for (b in g.buildings) { o.writeInt(b.plan.ordinal); o.writeInt(b.x); o.writeInt(b.y); o.writeInt(b.z); o.writeInt(b.rot); o.writeInt(b.remaining) }
            // v6: guardians slain, tips seen, raids
            o.writeInt(g.bossesDown.size); for (k in g.bossesDown) o.writeLong(k)
            o.writeInt(g.tipsShown.size); for (t in g.tipsShown) o.writeUTF(t)
            o.writeInt(g.raidsWon)
            // v7: the underground map, and your pin
            o.writeInt(g.explored.size); for (k in g.explored) o.writeLong(k)
            o.writeBoolean(g.hasPin); o.writeFloat(g.pinX); o.writeFloat(g.pinZ)
            // v8: boats
            val bl = g.boats.toList()
            o.writeInt(bl.size); for (b in bl) { o.writeFloat(b.x); o.writeFloat(b.y); o.writeFloat(b.z); o.writeFloat(b.yaw) }
            o.writeInt(bl.indexOf(g.riding))
            // v9: places you built and marked
            o.writeInt(g.marks.size); for ((k, v) in g.marks) { o.writeLong(k); o.writeInt(v) }
            val wl = g.waypoints.toList(); o.writeInt(wl.size); for (w in wl) { o.writeUTF(w.name); o.writeFloat(w.x); o.writeFloat(w.y); o.writeFloat(w.z) }
            o.writeUTF(g.pinName); o.writeFloat(g.camZoom)
            // v10: gardens, pets, camp level, land kept dry for old homes
            o.writeInt(g.planted.size); for ((k, v) in g.planted) { o.writeLong(k); o.writeFloat(v) }
            val pl = g.pets; o.writeInt(pl.size); for (m in pl) { o.writeUTF(m.type.name); o.writeFloat(m.x); o.writeFloat(m.y); o.writeFloat(m.z); o.writeInt(m.hp); o.writeUTF(m.petName); o.writeBoolean(m.sitting) }
            o.writeInt(g.campLevel)
            val dz = g.world.gen.dryZones.toList(); o.writeInt(dz.size); for (z in dz) { o.writeFloat(z[0]); o.writeFloat(z[1]); o.writeFloat(z[2]) }
            // v11: who you are
            val h = g.hero; o.writeUTF(h.name); o.writeInt(h.body); o.writeInt(h.skin); o.writeInt(h.hair); o.writeInt(h.hairColor); o.writeInt(h.eye); o.writeUTF(h.calling.name)
            // v12: other worlds, your ship, and where you are in the sky
            g.worlds.write(o); g.voyage.write(o); g.space.write(o); o.writeLong(System.currentTimeMillis())
            // v13: your other towns, and the free ones you know of
            g.towns.write(o)
            // v14: everything newer keeps a page of its own, so that nothing after it is ever lost
            val pages = g.pages(); o.writeInt(pages.size); for ((nm, w, _) in pages) { val b = java.io.ByteArrayOutputStream(); DataOutputStream(b).use { w(it) }; o.writeUTF(nm); o.writeInt(b.size()); o.write(b.toByteArray()) }
    }

    private fun writeInv(o: DataOutputStream, inv: Inventory) {
        o.writeInt(inv.size)
        for (i in 0 until inv.size) { o.writeShort(inv.ids[i]); o.writeShort(inv.counts[i]); o.writeShort(inv.wear[i]); o.writeInt(inv.meta[i]) }
    }

    private fun readInv(i: DataInputStream, inv: Inventory, version: Int) {
        val n = i.readInt()
        for (k in 0 until n) {
            val id = i.readShort().toInt(); val c = i.readShort().toInt(); val w = i.readShort().toInt()
            val m = if (version >= 3) i.readInt() else 0
            if (k < inv.size) { inv.ids[k] = id; inv.counts[k] = c; inv.wear[k] = w; inv.meta[k] = m }
        }
    }

    private fun readInvSized(i: DataInputStream, version: Int): Inventory {
        val n = i.readInt()
        val inv = Inventory(maxOf(18, n))
        for (k in 0 until n) {
            val id = i.readShort().toInt(); val c = i.readShort().toInt(); val w = i.readShort().toInt()
            val m = if (version >= 3) i.readInt() else 0
            inv.ids[k] = id; inv.counts[k] = c; inv.wear[k] = w; inv.meta[k] = m
        }
        return inv
    }

    /** The explored map, kept beside the save: 16-bit color per column, gzipped. */
    private fun writeMap(g: Game, f: File) {
        // nothing new seen since last time: it's as it was
        val stamp = g.mapStamp; if (g.mapWritten == stamp && f.exists() && g.mapFile == f.path) return
        try {
            val tmp = File(f.path + ".tmp")
            DataOutputStream(BufferedOutputStream(java.util.zip.GZIPOutputStream(FileOutputStream(tmp), 1 shl 16))).use { o ->
                val entries = g.mapColors.entries.toList()
                o.writeInt(entries.size)
                for ((k, cols) in entries) {
                    o.writeLong(k)
                    for (c in cols) { val r = (c shr 19) and 31; val gg = (c shr 10) and 63; val b = (c shr 3) and 31; o.writeShort((r shl 11) or (gg shl 5) or b) }
                }
            }
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
            g.mapWritten = stamp; g.mapFile = f.path
        } catch (_: Exception) {}
    }

    private fun readMap(g: Game, f: File) {
        if (!f.exists()) return
        try {
            DataInputStream(BufferedInputStream(java.util.zip.GZIPInputStream(FileInputStream(f), 1 shl 16))).use { i ->
                repeat(i.readInt()) {
                    val k = i.readLong(); val cols = IntArray(256)
                    for (j in 0 until 256) { val v = i.readShort().toInt() and 0xFFFF; val r = (v shr 11) and 31; val gg = (v shr 5) and 63; val b = v and 31; cols[j] = (0xFF shl 24) or ((r * 255 / 31) shl 16) or ((gg * 255 / 63) shl 8) or (b * 255 / 31) }
                    g.mapColors[k] = cols
                }
            }
        } catch (_: Exception) {}
    }

    fun read(file: File): Game? {
        if (!file.exists()) return null
        return DataInputStream(BufferedInputStream(FileInputStream(file), 1 shl 16)).use { i ->
            if (i.readInt() != MAGIC) return null
            val version = i.readInt()
            if (version < 1 || version > VERSION) return null
            val g = Game(i.readInt()); var left = 0L
            g.time = i.readFloat(); g.day = i.readInt()
            val p = g.player
            p.x = i.readFloat(); p.y = i.readFloat(); p.z = i.readFloat(); g.camYaw = i.readFloat(); g.camPitch = i.readFloat()
            g.hp = i.readFloat(); g.hunger = i.readFloat(); g.thirst = i.readFloat(); g.warmth = i.readFloat(); g.mana = i.readFloat()
            g.level = i.readInt(); g.xp = i.readInt()
            g.spawnX = i.readFloat(); g.spawnY = i.readFloat(); g.spawnZ = i.readFloat()
            g.equip[Slot.BODY] = i.readInt(); val hadInHand = i.readInt(); g.spell = i.readInt(); g.introSeen = i.readBoolean()
            readInv(i, g.inv, version)
            val nr = i.readInt(); for (k in 0 until nr) { val r = i.readInt(); if (k < g.ranks.size) g.ranks[k] = r }
            repeat(i.readInt()) { g.solved.add(i.readLong()) }
            repeat(i.readInt()) { g.tablets.add(i.readInt()) }
            repeat(i.readInt()) { val k = i.readLong(); g.tabletBySanctum[k] = i.readInt() }
            repeat(i.readInt()) { val k = i.readLong(); g.riddlesRead[k] = i.readUTF() }
            repeat(i.readInt()) { val k = i.readLong(); g.chests[k] = readInvSized(i, version) }
            repeat(i.readInt()) { g.lights.add(i.readLong()) }
            repeat(i.readInt()) { g.biomesSeen.add(i.readInt()) }
            repeat(i.readInt()) {
                val key = i.readLong(); val n = i.readInt()
                val m = ConcurrentHashMap<Int, Byte>(n * 2)
                repeat(n) { val idx = i.readInt(); m[idx] = i.readByte() }
                g.world.edits[key] = m
            }
            if (version >= 2) {
                g.questIndex = i.readInt(); g.taskDay = i.readInt(); g.tasksDone = i.readInt()
                repeat(i.readInt()) { val k = i.readUTF(); g.stats[k] = i.readInt() }
                repeat(i.readInt()) {
                    val t = Task(i.readUTF(), i.readUTF(), i.readInt(), i.readInt(), i.readInt(), i.readInt(), i.readInt())
                    t.done = i.readBoolean(); g.tasks.add(t)
                }
            } else {
                // an older world: count what has clearly been done so early quests don't ask again
                if (g.ranks.any { it > 0 }) g.questIndex = 14
            }
            if (version >= 3) {
                val ns = i.readInt(); for (k in 0 until ns) { val id = i.readInt(); val m = i.readInt(); val w = i.readInt(); if (k < Slot.COUNT) { g.equip[k] = id; g.equipMeta[k] = m; g.equipWear[k] = w } }
                val nk = i.readInt(); for (k in 0 until nk) { val x = i.readInt(); if (k < g.skillXp.size) g.skillXp[k] = x }
                repeat(i.readInt()) { g.opened.add(i.readLong()) }
                repeat(i.readInt()) { g.cachesKnown.add(i.readLong()) }
                if (version >= 4) {
                    g.difficulty = i.readInt().coerceIn(0, 3); g.hasHome = i.readBoolean(); g.homeX = i.readInt(); g.homeY = i.readInt(); g.homeZ = i.readInt(); g.lampNight = i.readInt()
                    repeat(i.readInt()) {
                        val n = Npc(i.readUTF(), Trade.entries[i.readInt().coerceIn(0, Trade.entries.size - 1)], i.readInt(), 0, 0, true)
                        n.hutBuilt = i.readBoolean(); n.following = i.readBoolean(); n.lastWorkDay = i.readInt(); n.lastServiceDay = i.readInt(); n.talks = i.readInt()
                        g.npcs.add(n)
                    }
                    if (version >= 5) repeat(i.readInt()) {
                        val pl = Plan.entries[i.readInt().coerceIn(0, Plan.entries.size - 1)]
                        val b = Building(pl, i.readInt(), i.readInt(), i.readInt(), i.readInt()); b.remaining = i.readInt()
                        g.buildings.add(b)
                        if (b.remaining > 0) g.resumeBuilding(g.buildings.size - 1)
                    }
                    if (version >= 6) {
                        repeat(i.readInt()) { g.bossesDown.add(i.readLong()) }
                        repeat(i.readInt()) { g.tipsShown.add(i.readUTF()) }
                        g.raidsWon = i.readInt()
                    }
                    if (version >= 7) {
                        repeat(i.readInt()) { g.explored.add(i.readLong()) }
                        g.hasPin = i.readBoolean(); g.pinX = i.readFloat(); g.pinZ = i.readFloat()
                    }
                    if (version >= 8) {
                        repeat(i.readInt()) { g.boats.add(Game.Boat(i.readFloat(), i.readFloat(), i.readFloat(), i.readFloat())) }
                        val ri = i.readInt(); g.riding = g.boats.getOrNull(ri)
                    }
                    if (version >= 9) {
                        repeat(i.readInt()) { g.marks[i.readLong()] = i.readInt() }
                        repeat(i.readInt()) { g.waypoints.add(Game.Waypoint(i.readUTF(), i.readFloat(), i.readFloat(), i.readFloat())) }
                        g.pinName = i.readUTF(); i.readFloat()
                    } else { g.needsMarkScan = true; g.giveStarterKit() }
                    if (version < 11) g.needsHero = true
                    if (version >= 10) {
                        repeat(i.readInt()) { g.planted[i.readLong()] = i.readFloat() }
                        repeat(i.readInt()) {
                            val t = MobType.valueOf(i.readUTF()); val m = Mob(t, i.readFloat(), i.readFloat(), i.readFloat())
                            m.hp = i.readInt().coerceAtLeast(1); m.petName = i.readUTF(); m.sitting = i.readBoolean(); m.tame = true; m.homeX = m.x; m.homeZ = m.z
                            g.mobs.add(m)
                        }
                        g.campLevel = i.readInt()
                        repeat(i.readInt()) { g.world.gen.dryZones.add(floatArrayOf(i.readFloat(), i.readFloat(), i.readFloat())) }
                        if (version >= 11) { val h = g.hero; h.name = i.readUTF(); h.body = i.readInt(); h.skin = i.readInt(); h.hair = i.readInt(); h.hairColor = i.readInt(); h.eye = i.readInt(); h.calling = runCatching { Calling.valueOf(i.readUTF()) }.getOrDefault(Calling.THORNWARDEN) }
                        if (version >= 12) { val w = g.worlds.read(i); g.voyage.read(i); g.space.read(i); left = i.readLong(); if (version >= 13) g.towns.read(i); if (version >= 14) { val pages = g.pages(); repeat(i.readInt()) { val nm = i.readUTF(); val b = ByteArray(i.readInt()); i.readFully(b); pages.firstOrNull { it.first == nm }?.let { runCatching { it.third(DataInputStream(java.io.ByteArrayInputStream(b))) } } } }; g.worlds.adopt(w); if (version >= 13) g.reworkAll(); if (!g.arcana.loaded) runCatching { g.arcana.makeUp() }; g.falls.news() }
                    } else {
                        // keep the land around an older home as it was: no new rivers or ponds through it
                        if (g.hasHome) g.world.gen.dryZones.add(floatArrayOf(g.homeX.toFloat(), g.homeZ.toFloat(), 110f))
                        for ((k, _) in g.marks) { val (x, _, z) = Game.unpack(k); if (g.world.gen.dryZones.none { (x - it[0]) * (x - it[0]) + (z - it[1]) * (z - it[1]) < it[2] * it[2] * 0.5f }) g.world.gen.dryZones.add(floatArrayOf(x.toFloat(), z.toFloat(), 60f)) }
                    }
                } else g.difficulty = 1
            } else {
                g.difficulty = 1
                // chests already opened before caches existed keep what they hold
                g.opened.addAll(g.chests.keys)
            }
            // you begin with an empty hand; a blade you fought with from the old hotbar is properly equipped
            if (g.equip[Slot.WEAPON] == 0 && hadInHand in 0 until g.inv.size && I.def(g.inv.ids[hadInHand]).slot == Slot.WEAPON && g.inv.counts[hadInHand] > 0) g.equipFrom(hadInHand)
            g.deep.load(); g.sky.load(); g.skim.load(); g.saveBase = file; g.towns.tidy()
            g.refreshGear(); g.applyDifficulty()
            readMap(g, File(file.path + ".map"))
            // and the sea is told where not to go, before a stone of the land is laid
            g.sea.wake()
            g.say("You remember where you were.")
            // your people keep busy while the game is closed
            val hours = if (left > 0L) (System.currentTimeMillis() - left) / 3_600_000L else 0L
            if (hours >= 3 && g.hasHome && !g.space.active && g.npcs.any { !it.following }) g.folk.whileAway((hours / 3).toInt().coerceAtMost(4), g.worlds.here, asleep = true)
            g
        }
    }
}
