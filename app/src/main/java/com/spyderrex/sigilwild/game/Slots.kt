package com.spyderrex.sigilwild.game

import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.util.Properties

/** What's known about a saved game without waking it up. */
class SlotInfo(val n: Int, val used: Boolean, val title: String, val who: String, val where: String, val last: Long, val difficulty: String)

/** Four games, side by side. Each has files of its own, and nothing one of them does can touch another. */
object Slots {
    const val COUNT = 4
    fun file(dir: File, n: Int) = File(dir, "world$n.sav")
    private fun card(f: File) = File(f.path + ".info")

    /** Writes a card for the front of the drawer: who, where, and how far along. */
    @Synchronized fun note(g: Game, f: File) {
        val p = read(f); val home = g.worlds.notes[0L]; val main = if (!g.worlds.away) g.towns.main()?.name ?: (if (g.hasHome) g.townName() else "") else home?.colony ?: ""; val lv = g.stat("town_level"); val out = g.colonies.list.count { it.due == 0 }
        p["who"] = "${g.hero.name}, ${g.hero.calling.title}"; p["level"] = g.level.toString(); p["day"] = g.day.toString(); p["town"] = main; p["size"] = if (main.isEmpty()) "" else Settlement.levels[lv.coerceIn(0, Settlement.MAX)]; p["people"] = g.towns.allPeople().toString(); p["towns"] = g.towns.allTowns().toString(); p["worlds"] = out.toString(); p["difficulty"] = Difficulty.names[g.difficulty.coerceIn(0, 3)]; p["last"] = System.currentTimeMillis().toString()
        val t = File(card(f).path + ".tmp"); t.outputStream().use { p.store(it, null) }; if (!t.renameTo(card(f))) { card(f).delete(); t.renameTo(card(f)) }
    }
    private fun read(f: File): Properties { val p = Properties(); val c = card(f); if (c.exists()) try { c.inputStream().use { p.load(it) } } catch (e: Exception) { }; return p }
    fun rename(f: File, name: String) { val p = read(f); p["name"] = name.trim().take(24); card(f).outputStream().use { p.store(it, null) } }

    fun look(dir: File, n: Int): SlotInfo {
        val f = file(dir, n); if (!f.exists()) return SlotInfo(n, false, "Empty", "", "", 0L, "")
        val p = read(f); fun s(k: String): String { return p.getProperty(k) ?: "" }
        val named = s("name")
        if (s("day").isEmpty()) { // from before there were cards: the first page of the save says a little
            val (day, lv) = peek(f); return SlotInfo(n, true, named.ifEmpty { "Your game" }, if (lv > 0) "Level $lv" else "", if (day >= 0) "Day $day" else "", f.lastModified(), "") }
        val towns = s("towns").toIntOrNull() ?: 0; val worlds = s("worlds").toIntOrNull() ?: 0; val people = s("people").toIntOrNull() ?: 0
        val where = "Day ${s("day")}" + (if (s("town").isEmpty()) ", and no home yet" else "  ·  ${s("town")}, ${s("size")}") + (if (people > 1) "  ·  $people people" else "") + (if (towns > 1) "  ·  $towns towns" else "") + (if (worlds > 0) "  ·  $worlds other ${if (worlds == 1) "world" else "worlds"}" else "")
        return SlotInfo(n, true, named.ifEmpty { s("who").substringBefore(",").ifEmpty { "Your game" } }, "${s("who").substringAfter(", ", "")}, level ${s("level")}".removePrefix(", "), where, s("last").toLongOrNull() ?: f.lastModified(), s("difficulty"))
    }
    private fun peek(f: File): Pair<Int, Int> = try { DataInputStream(FileInputStream(f).buffered()).use { i -> i.readInt(); i.readInt(); i.readInt(); i.readFloat(); val d = i.readInt(); repeat(10) { i.readFloat() }; d to i.readInt() } } catch (e: Exception) { -1 to 0 }
    /** Gone, and everything that went with it: its other worlds, its map, its card. */
    fun clear(dir: File, n: Int) { val b = "world$n.sav"; dir.listFiles { q -> q.name == b || q.name.startsWith("$b.") }?.forEach { it.delete() } }
    fun ago(t: Long): String { if (t <= 0) return ""; val m = (System.currentTimeMillis() - t) / 60000; return when { m < 2 -> "played just now"; m < 60 -> "played $m minutes ago"; m < 120 -> "played an hour ago"; m < 60 * 24 -> "played ${m / 60} hours ago"; m < 60 * 48 -> "played yesterday"; else -> "played ${m / (60 * 24)} days ago" } }
}
