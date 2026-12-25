package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Dig
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Settlement
import kotlin.math.sqrt

private val Good = Color(0xFF9AE08A)
private val Warm = Color(0xFFFFC070)
private val Bad = Color(0xFFFF8A7A)
private val Sky = Color(0xFF7AC8F0)

/** Everything your people dig, dam, burn and make; what's in the Yard; and who else has an eye on it. */
@Composable
internal fun WorksTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val w = g.works; val lvl = w.level
    if (g.worlds.away || g.space.active) { Text(if (g.frontier.stores) "The mines and the dams are on your home world, getting along without you. But the freighters have been, and everything in the Yard can be had here." else "The mines, the dams and the Yard are all on your home world. They're getting along without you. (On a space station of yours, you can get at everything in the Yard.)", color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp); if (g.frontier.stores) Yard(vm, g); Spacer(Modifier.height(14.dp)); return }
    if (lvl < 2) { Text("Once your home is a village, your people will start looking for what's in the ground, and digging it up by themselves. Coal and iron to begin with, then oil and gas, and machines as big as the town hall.\n\nIf you'd like a head start, craft a Seeker's Rod at a workbench: it leans toward whatever's down there.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp); return }
    w.raid?.let { q -> w.dig(q.dig)?.let { d -> Text("⚠ ${g.realms.all[q.realm].name} is on the way to ${d.name}: ${q.n} of them, by dusk${if (q.day > g.day) " tomorrow" else ""}. Be there, or trust to the watch.", color = Bad, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 3.dp)) } }
    val mine = w.mine; val busy = w.busy()
    Text(when { mine.isEmpty() && w.digs.none { it.known } -> "Your prospectors are out looking. There's coal, iron, oil and more within a day's walk, and they'll find it."
        mine.isEmpty() -> "Something's been found, and your people are getting their boots on."
        else -> "Your people dig it up, and it all goes to the Yard. Whatever's in the Yard counts as yours in any of your towns: craft with it, build with it, or tap something to take a stack of it." }, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp)
    // ---- power
    val p = w.power; val made = w.made; val used = w.used
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("⚡ Power", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
        Box(Modifier.weight(1f).height(12.dp).background(Color(0x55000000), RoundedCornerShape(6.dp)).border(1.dp, Color(0x44E8C46A), RoundedCornerShape(6.dp))) { val top = maxOf(made, used, 1); Box(Modifier.fillMaxHeight().fillMaxWidth(made / top.toFloat()).background(if (p >= 1f) Good else Warm, RoundedCornerShape(6.dp))) }
        Text("  $made made, $used wanted", color = if (p >= 1f) Good else Warm, fontSize = 12.sp)
    }
    Text(when { made == 0 && used == 0 -> "Nothing needs it yet. Wind Towers, Power Houses, Ley Wells, dams and Star Engines all make it."
        p >= 1f -> "Enough for everything. Your people build a quarter faster with the lights on."
        else -> "Not enough: the big machines are running slow. Your people will build more wind towers, wells, power houses and dams, and you can too." } + (if (w.golems > 0) " You have ${w.golems} golems." else ""), color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
    Yard(vm, g)
    // ---- the works
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) { Text("YOUR WORKS", color = Gold, fontSize = 13.sp, modifier = Modifier.weight(1f)); if (w.digs.any { !it.known && it.owner <= 1 }) CardButton("Send prospectors: 40 silver", Warm) { vm.audio.click(); vm.post { it.works.send() } } }
    if (mine.isEmpty()) Text("None yet.", color = Dim, fontSize = 12.sp)
    for (d in w.digs.filter { it.mine }.sortedWith(compareBy({ -it.stage }, { it.ore.ordinal }))) Site(vm, g, d, d in busy)
    for (d in w.dams) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Sky.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("≋ ${d.name}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif); Text(if (d.done) "A dam, with a lake behind it. ${d.power} power, day and night." else "A dam, going up: ${(d.work / 3f * 100).toInt().coerceIn(0, 99)}%.", color = Sky, fontSize = 12.sp) }
        CardButton("Show me", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.guideTo(d.name, d.cx, d.cz) }; vm.closeMenu() } }
    // ---- waiting, and other people's
    val idle = w.digs.filter { it.known && it.owner == 0 }
    if (idle.isNotEmpty()) { Text("FOUND, AND NOT STARTED", color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
        for (d in idle) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(11.dp).background(Color(0xFF000000 or d.ore.color), CircleShape).border(1.dp, Bone, CircleShape)); Text("  ${d.name}: ${d.ore.title}. " + (if (d.ore.level > lvl) "It needs a ${Settlement.levels[d.ore.level]}." else "They'll get to it."), color = Bone, fontSize = 13.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f)); if (d.ore.level <= lvl) { CardButton("Start", Good) { vm.audio.click(); vm.post { it.works.claim(d) } }; Spacer(Modifier.size(6.dp)) }; CardButton("Show me", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.guideTo(d.name, d.cx, d.cz) }; vm.closeMenu() } } }
    val theirs = w.digs.filter { it.known && it.owner >= 2 }
    if (theirs.isNotEmpty()) { Text("OTHER PEOPLE'S", color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
        for (d in theirs) { val q = g.realms.all.getOrNull(d.owner - 2) ?: continue; Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(11.dp).background(Color(0xFF000000 or q.color), CircleShape)); Text("  ${d.name}: ${d.ore.title}, held by ${q.name}.", color = Bone, fontSize = 13.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f)); CardButton("Show me", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.guideTo(d.name, d.cx, d.cz) }; vm.closeMenu() } } }
        Text("Go there and talk to the foreman to buy it, or to take it.", color = Dim, fontSize = 11.sp) }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Site(vm: GameVM, g: Game, d: Dig, busy: Boolean) {
    val w = g.works; val c = Color(0xFF000000 or d.ore.color); val m = g.towns.main()
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x55E8C46A), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(13.dp).background(c, CircleShape).border(1.dp, Bone, CircleShape))
            Text("  ${d.name}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
            Text("  ·  " + (if (d.stage == 0) "being staked out" else d.form.lowercase()), color = Warm, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("●".repeat(d.stage) + "○".repeat(4 - d.stage), color = Gold, fontSize = 12.sp)
        }
        val out = w.daily(d).joinToString(", ") { "${it.second} ${I.name(it.first)}" }
        Text((if (out.isEmpty()) "${d.ore.title.replaceFirstChar { it.uppercase() }}. Work starts soon." else "$out a day.") + (if (m != null) " ${sqrt(g.dist2(m.cx, m.cz, d.cx, d.cz)).toInt()} paces ${g.dirName(d.cx - m.cx, d.cz - m.cz)} of ${m.name}." else ""), color = Bone, fontSize = 12.sp, lineHeight = 15.sp)
        val more = listOfNotNull(if (d.share > 0) "Half goes to ${g.realms.all[d.share - 1].name}." else null, if (d.guard > 0) "A watch of ${d.guard * 3}." else null, if (busy) "They're making it bigger: ${(d.work / com.spyderrex.sigilwild.game.Works.need[d.stage.coerceAtMost(3)] * 100).toInt().coerceIn(0, 99)}%." else w.waits(d))
        if (more.isNotEmpty()) Text(more.joinToString(" "), color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
        Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CardButton("Show me", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.guideTo(d.name, d.cx, d.cz) }; vm.closeMenu() }
            if (d.stage < w.top(d)) CardButton("Finish it now: ${w.price(d)} silver", Good) { vm.audio.click(); vm.post { it.works.hurry(d) } }
            if (d.guard < 3 && d.stage > 0) CardButton("Watch: ${50 + d.guard * 50} silver", Warm) { vm.audio.click(); vm.post { it.works.watch(d) } }
            if (d.share > 0) CardButton("Stop sharing", Bad) { vm.audio.click(); vm.post { it.works.stop(d) } }
        }
    }
}

/** Everything your people have dug, made and been paid, wherever in the sky they did it. */
@Composable
private fun Yard(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val w = g.works
    val inc = (w.income() + g.frontier.income()).groupBy { it.first }.mapValues { e -> e.value.sumOf { it.second } }; val have = (0 until w.yard.size).filter { w.yard.counts[it] > 0 }.sortedByDescending { w.yard.counts[it] }
    if (have.isNotEmpty() || inc.isNotEmpty()) {
        Text("THE YARD", color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
        for (row in have.chunked(4)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in row) { val id = w.yard.ids[i]
                Row(Modifier.weight(1f).padding(vertical = 2.dp).background(Color(0x33000000), RoundedCornerShape(7.dp)).border(1.dp, Color(0x33E8C46A), RoundedCornerShape(7.dp)).clickable { vm.post { it.works.fetch(id) } }.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(vm.icon(id), null, Modifier.size(20.dp), filterQuality = FilterQuality.None)
                    Column(Modifier.padding(start = 5.dp)) { Text("${w.yard.counts[i]}" + (inc[id]?.let { "  +$it" } ?: ""), color = Bone, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1); Text(I.name(id), color = Dim, fontSize = 10.sp, lineHeight = 11.sp) }
                } }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
        Text(if (w.open) "Tap one to take a stack. (+ is what comes in each day.)" else "Go to any of your towns, or a space station of yours, to take things out. (+ is what comes in each day.)", color = Dim, fontSize = 11.sp)
    }
}
