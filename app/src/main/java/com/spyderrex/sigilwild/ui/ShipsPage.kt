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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Settlement
import com.spyderrex.sigilwild.game.ShipKind
import com.spyderrex.sigilwild.game.Skyship
import com.spyderrex.sigilwild.game.Slip
import kotlin.math.max
import kotlin.math.min

private val Amber = Color(0xFFE0B060)
private val Leaf3 = Color(0xFF9AE8B0)

@Composable
private fun Title(t: String) { Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) }

/** Something they do by themselves, unless you'd rather they didn't. */
@Composable
private fun Habit(on: Boolean, title: String, says: String, set: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { set() }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp).background(if (on) Leaf3 else Color(0xFF2A2E38), RoundedCornerShape(5.dp)).border(1.dp, Color(0x88FFFFFF), RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) { if (on) Text("✓", color = Color(0xFF10201A), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(9.dp)); Column { Text(title, color = Bone, fontSize = 13.sp); Text(says, color = Dim, fontSize = 11.sp, lineHeight = 14.sp) }
    }
}

/** Your own ship: where you left it, and how to get it back. */
@Composable
internal fun MyShip(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val v = g.voyage; Title("YOUR OWN SHIP")
    Text("${v.shipName.replaceFirstChar { it.uppercase() }} is ${v.whereabouts()}.", color = Bone, fontSize = 14.sp, lineHeight = 19.sp)
    if (v.far) Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (g.stars.canCall) CardButton("Send for it", Gold) { vm.audio.click(); vm.post { it.stars.callShip() }; vm.closeMenu() }
        if (v.at == g.worlds.id) CardButton("Guide me to it", Color(0xFF7AD8F0)) { vm.audio.click(); vm.post { it.guideTo("your ship", it.voyage.x, it.voyage.z) }; vm.closeMenu() }
    }
    if (v.sendable) Row(Modifier.padding(top = 5.dp)) { CardButton("Send it to a landing pad", Color(0xFFFFE8A0)) { vm.audio.click(); vm.closeMenu(); vm.post { it.voyage.padDialog() } } }
}

/** The same, beside the map. */
@Composable
internal fun MapShip(vm: GameVM, g: Game) {
    val v = g.voyage; Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(Color(0x22FFE8A0), RoundedCornerShape(8.dp)).border(1.dp, Color(0x66FFE8A0), RoundedCornerShape(8.dp)).padding(8.dp)) {
        Text("▲ Your ship", color = Color(0xFFFFE8A0), fontSize = 13.sp, fontWeight = FontWeight.Bold); Text("It's ${v.whereabouts()}.", color = Bone, fontSize = 12.sp, lineHeight = 15.sp)
        if (v.far) Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (g.stars.canCall) CardButton("Send for it", Gold) { vm.audio.click(); vm.post { it.stars.callShip() }; vm.closeMenu() }
            if (v.at == g.worlds.id) CardButton("Guide me", Color(0xFF7AD8F0)) { vm.audio.click(); vm.post { it.guideTo("your ship", it.voyage.x, it.voyage.z) }; vm.closeMenu() } }
        if (v.sendable) Row(Modifier.padding(top = 5.dp)) { CardButton("Send to a pad", Color(0xFFFFE8A0)) { vm.audio.click(); vm.closeMenu(); vm.post { it.voyage.padDialog() } } }
    }
}

/** Every ship your cities have built, where it's got to, the towns they sail from, and what they do without being told. */
@Composable
internal fun ShipsTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val s = g.ships
    Text("➜ " + s.next(), color = Amber, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    if (g.voyage.tier > 0) MyShip(vm, g)
    if (!s.open) { Text("Your cities will build ships of their own one day: haulers to carry things between your worlds, pathfinders to go and look, arks to take people to live out there, prospectors to dig, builders to build, and warships to look after everybody.", color = Bone, fontSize = 14.sp, lineHeight = 19.sp); return }
    val mine = s.all.filter { !it.hired }; val lent = s.all.filter { it.hired }
    if (mine.isNotEmpty()) { Title("SHIPS  ·  ${mine.size}")
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Text("Tap a ship's button to tell it what to do. Otherwise they all get on with it by themselves.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); CardButton("War table", Color(ShipKind.WARSHIP.color)) { vm.audio.click(); vm.closeMenu(); vm.post { it.ships.crews.table() } } }
        for (q in mine.sortedBy { it.kind }) ShipCard(vm, g, q) }
    if (lent.isNotEmpty()) { Title("BORROWED FOR ONE TRIP"); for (q in lent) Text("${s.cap(q.name)}: ${s.line(q).replaceFirstChar { it.lowercase() }}.", color = Bone, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(vertical = 2.dp)) }
    val w = s.worlds().filter { it != 0L }
    if (w.isNotEmpty()) {
        Title("SEND SUPPLIES")
        Text("Whatever a town of yours on another world needs, home can send. It comes down on a ship, and goes into the stockpile there.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
        for (id in w.take(12)) { val wait = s.waiting(id); Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("${s.townOn(id)}, on ${s.worldName(id)}", color = Bone, fontSize = 13.sp); if (wait.isNotEmpty()) Text("Waiting there for you: ${wait.take(4).joinToString(", ") { "${it.second} ${I.name(it.first)}" }}${if (wait.size > 4) "…" else ""}", color = Dim, fontSize = 11.sp, lineHeight = 14.sp) }
            Spacer(Modifier.width(8.dp)); CardButton("Send something", Amber) { vm.audio.click(); vm.closeMenu(); vm.post { it.ships.orderFor(id) } } } }
        for (a in s.asks) Text("On the board: ${a.goods.take(3).joinToString(", ") { "${it.second} ${I.name(it.first)}" }}${if (a.goods.size > 3) "…" else ""}, for ${s.townOn(a.world)}.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
    }
    Title("WHAT THEY DO BY THEMSELVES")
    Habit(s.hauling, "Haulers make supply runs", "Round and round between your worlds, with whatever's short, and home again with what each world's rich in.") { vm.audio.click(); vm.post { it.ships.hauling = !it.ships.hauling; it.saveRequested = true } }
    Habit(s.roaming, "Pathfinders go where they like", "Off, they wait in port for you to choose a star.") { vm.audio.click(); vm.post { it.ships.roaming = !it.ships.roaming; it.saveRequested = true } }
    Habit(s.free, "Arks may found towns without asking", "Off, they'll come and ask you first, and you choose the world.") { vm.audio.click(); vm.post { it.ships.free = !it.ships.free; it.saveRequested = true } }
    Habit(s.crews.digging, "Prospectors dig where they like", "They go after whatever you've least of. Off, they wait to be told.") { vm.audio.click(); vm.post { it.ships.crews.digging = !it.ships.crews.digging; it.saveRequested = true } }
    Habit(s.crews.building, "Builders build without asking", "Mines, stations, skyhooks and mirrors, at stars where you have people. Then they help your colonies grow.") { vm.audio.click(); vm.post { it.ships.crews.building = !it.ships.crews.building; it.saveRequested = true } }
    Habit(s.crews.guarding, "Warships hunt black ships by themselves", "Only when they're likely to win. They never start a war with anybody: that's for you to decide, at the war table.") { vm.audio.click(); vm.post { it.ships.crews.guarding = !it.ships.crews.guarding; it.saveRequested = true } }
    if (s.slips.isNotEmpty()) { Title("WHERE THEY SAIL FROM"); for (p in s.slips.sortedWith(compareByDescending<Slip> { s.cap(it) }.thenByDescending { it.level }).take(14)) PortCard(vm, g, p) }
    if (s.finds.isNotEmpty()) { Title("GOOD PLACES THEY'VE FOUND"); for (id in s.finds) com.spyderrex.sigilwild.engine.Cosmos.planet(g.homeSeed, id)?.let { p -> Text("★ ${p.name}: ${p.kind.title.lowercase()}, ${g.colonies.easeSays(p)}. Found by ${s.by[id] ?: "one of yours"}.", color = Leaf3, fontSize = 12.sp, lineHeight = 16.sp) } }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun ShipCard(vm: GameVM, g: Game, q: Skyship) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val s = g.ships; val col = Color(q.kind.color); val now = g.day + g.time
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, col.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(10.dp).background(Color(0xFF000000 or q.paint), CircleShape)); Spacer(Modifier.width(7.dp)); Named(vm, s.cap(q.name), col) { z, t -> z.ships.rename(q, t) }; Text("  ${q.kind.title.lowercase()}, Captain ${q.captain.name}", color = Dim, fontSize = 12.sp, modifier = Modifier.weight(1f)); if (q.trips > 0) Text("${q.trips} ${if (q.trips == 1) "trip" else "trips"}", color = Dim, fontSize = 11.sp) }
        Text(s.line(q) + "." + (if (q.late) " She's late." else ""), color = Bone, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        if (q.state == 1 || q.state == 3) { val u = ((now - q.since) / max(0.001f, q.until - q.since)).coerceIn(0f, 1f); Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(4.dp).background(Color(0x44FFFFFF), RoundedCornerShape(2.dp))) { Box(Modifier.fillMaxWidth(if (q.state == 1) u else 1f - u).fillMaxHeight().background(col, RoundedCornerShape(2.dp))) } }
        val order = when (q.kind) { ShipKind.PROSPECTOR -> "Choose where they dig"; ShipKind.BUILDER -> "Choose what they build"; else -> null }
        if (order != null) Row(Modifier.padding(top = 5.dp)) { CardButton(order, col) { vm.audio.click(); vm.closeMenu(); vm.post { if (q.kind == ShipKind.PROSPECTOR) it.ships.crews.pickLode(q) else it.ships.crews.pickSite(q) } } }
        if (q.kind == ShipKind.WARSHIP && s.crews.ready(q)) Row(Modifier.padding(top = 5.dp)) { CardButton("Give them orders", col) { vm.audio.click(); vm.closeMenu(); vm.post { it.ships.crews.table() } } }
        if (q.kind == ShipKind.PATHFINDER && q.state == 0) Row(Modifier.padding(top = 5.dp)) { CardButton("Choose where she goes", col) { vm.audio.click(); vm.closeMenu(); vm.post { it.ships.point(q) } } }
    }
}

@Composable
private fun PortCard(vm: GameVM, g: Game, p: Slip) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val s = g.ships; val n = s.at(p).size; val c = s.cap(p); val lack = s.lacks(p)
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text("${p.name}  ·  ${if (p.key < 0 && p.level >= 4 && p.pads.firstOrNull()?.get(1) == 0f) "colony town" else Settlement.levels[p.level.coerceIn(0, Settlement.MAX)]}${if (p.world != 0L) " on ${s.worldName(p.world)}" else ""}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text((if (p.pads.isNotEmpty()) "${p.pads.size} landing ${if (p.pads.size == 1) "pad" else "pads"}" else "No landing pad yet") + (if (p.harbor) ", and a Star Harbor. $n of $c ships." else "."), color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
        if (lack != null) Text(lack, color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
        else if (p.order >= 0) Text("Building ${g.towns.article(ShipKind.entries[p.order].title.lowercase())}: ready ${s.inTime(p.ready - g.day - g.time)}.", color = Amber, fontSize = 12.sp)
        else if (n < c) { Text("They're building ${g.towns.article(s.fancies(p).title.lowercase())} by themselves.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
            var open by remember { mutableStateOf(false) }
            Row(Modifier.padding(top = 5.dp)) { CardButton(if (open) "Never mind" else "Order one now", Amber) { vm.audio.click(); open = !open } }
            if (open) for (k in ShipKind.entries) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(k.title, color = Color(k.color), fontSize = 13.sp); Text("${k.desc}. ${k.cost.joinToString(", ") { "${it.second} ${I.name(it.first)} (${min(g.frontier.have(it.first), it.second)})" }}", color = Dim, fontSize = 11.sp, lineHeight = 14.sp) }; Spacer(Modifier.width(8.dp)); CardButton("Build", if (g.frontier.can(k.cost)) Color(k.color) else Dim) { vm.audio.click(); vm.post { it.ships.order(p, k) } } } }
        else Text("That's as many as it can look after. It'll have room for more as it grows.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
    }
}
