package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Difficulty
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Settlement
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
        val p = read(f); fun s(k: String) = p.getProperty(k) ?: ""; val named = s("name")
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

private val Ink = Color(0xFF07090C)

/** Your games: four places to keep one. */
@Composable
internal fun GamesPage(vm: GameVM, start: Int, done: () -> Unit) {
    var fresh by remember { mutableIntStateOf(0) }
    val l = remember(fresh, vm.slotsRead) { (1..Slots.COUNT).map { vm.slotInfo(it) } }
    var making by remember { mutableIntStateOf(start) }
    var sure by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Ink).blockTouches().padding(horizontal = 28.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (making > 0) "A new game" else "Your games", color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { vm.audio.click(); if (making > 0 && start == 0) making = 0 else done() }) { Text("Back", color = Bone) }
        }
        Spacer(Modifier.height(8.dp))
        if (making > 0) { NewGame(vm, making); return@Column }
        Text("Each game is its own world, with its own towns and its own story. Playing one never changes another.", color = Dim, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        for (row in l.chunked(2)) Row(Modifier.fillMaxWidth().weight(1f).padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { for (s in row) Box(Modifier.weight(1f).fillMaxHeight()) { SlotCard(vm, s, sure == s.n, { sure = it }, { making = s.n }) { fresh++ } } }
    }
}

@Composable
private fun SlotCard(vm: GameVM, s: SlotInfo, sure: Boolean, ask: (Int) -> Unit, make: () -> Unit, changed: () -> Unit) {
    val last = s.used && vm.slot == s.n; val edge = if (sure) Color(0xFFD9473F) else if (last) Gold else if (s.used) Color(0x66E8C46A) else Color(0x33FFFFFF)
    var naming by remember(s.n, s.title) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(Color(0xFF12161C), RoundedCornerShape(12.dp)).border(if (last) 2.dp else 1.dp, edge, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 9.dp)) {
        if (!s.used) { Text("Slot ${s.n}", color = Dim, fontSize = 12.sp); Text("Empty", color = Dim, fontFamily = FontFamily.Serif, fontSize = 18.sp); Spacer(Modifier.weight(1f)); Button(onClick = { vm.audio.click(); make() }) { Text("Start a new game here") }; return@Column }
        if (sure) {
            Text("Delete \"${s.title}\"?", color = Color(0xFFFF9A8A), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${s.where}. All of it will be gone, and it can't be brought back.", color = Bone, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 3); Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { vm.audio.click(); ask(0) }) { Text("Keep it") }; OutlinedButton(onClick = { vm.audio.click(); ask(0); vm.deleteSlot(s.n) { changed() } }) { Text("Delete it for good", color = Color(0xFFFF9A8A)) } }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Slot ${s.n}" + (if (last) "  ·  last played" else ""), color = if (last) Gold else Dim, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text(if (last) Slots.ago(s.last).removePrefix("played ") else Slots.ago(s.last), color = Dim, fontSize = 11.sp) }
        val n = naming
        if (n != null) Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(value = n, onValueChange = { naming = it.take(24) }, singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Bone, fontSize = 17.sp, fontFamily = FontFamily.Serif), cursorBrush = androidx.compose.ui.graphics.SolidColor(Gold), modifier = Modifier.weight(1f).background(Color(0xFF1E242E), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 5.dp))
            Text("Save", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { vm.audio.click(); vm.renameSlot(s.n, n); naming = null; changed() }.padding(10.dp)) }
        else Row(Modifier.clickable { vm.audio.click(); naming = s.title }, verticalAlignment = Alignment.CenterVertically) { Text(s.title, color = Bone, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("  ✎", color = Dim, fontSize = 13.sp) }
        Text(listOf(s.who, s.difficulty).filter { it.isNotEmpty() }.joinToString("  ·  "), color = Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(s.where, color = Bone, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) { Button(onClick = { vm.audio.click(); vm.playSlot(s.n) }, modifier = Modifier.width(130.dp)) { Text("Play") }; Spacer(Modifier.weight(1f)); Text("Delete", color = Dim, fontSize = 13.sp, modifier = Modifier.clickable { vm.audio.click(); ask(s.n) }.padding(10.dp)) }
    }
}

/** How hard it should be, and then who you are. */
@Composable
private fun NewGame(vm: GameVM, n: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("In slot $n. How hard should it be? You can change your mind at any time, in Settings.", color = Dim, fontSize = 13.sp); Spacer(Modifier.height(8.dp))
        for (row in (0..3).chunked(2)) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { for (d in row) { val on = vm.newDifficulty == d
            Column(Modifier.weight(1f).height(84.dp).background(if (on) Color(0xFF1C2028) else Color(0xFF12161C), RoundedCornerShape(12.dp)).border(if (on) 2.dp else 1.dp, if (on) Gold else Color(0x33FFFFFF), RoundedCornerShape(12.dp)).clickable { vm.audio.click(); vm.changeNewDifficulty(d) }.padding(horizontal = 14.dp, vertical = 9.dp)) {
                Text(Difficulty.names[d], color = if (on) Gold else Bone, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp); Text(Difficulty.desc[d], color = if (on) Bone else Dim, fontSize = 12.sp, lineHeight = 15.sp) } } }
        Spacer(Modifier.height(10.dp)); Button(onClick = { vm.audio.click(); vm.startIn(n) }, modifier = Modifier.height(48.dp)) { Text("Next: choose who you are", fontSize = 16.sp) }
    }
}
