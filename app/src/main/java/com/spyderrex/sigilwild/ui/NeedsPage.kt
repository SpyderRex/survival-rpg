package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Guide
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Need
import com.spyderrex.sigilwild.game.Project
import com.spyderrex.sigilwild.game.Track
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

private val Green = Color(0xFF9AE08A)
private val Cyan = Color(0xFF5AE0F0)
private val Short = Color(0xFFFFB070)

/** The job you're gathering for, small, beside your stats: only what's still missing. Tap it for the whole list. */
@Composable
internal fun NeedCard(vm: GameVM, t: Track) {
    Column(Modifier.padding(top = 5.dp).width(262.dp).background(Glass, RoundedCornerShape(8.dp)).border(1.dp, if (t.ready) Color(0x889AE08A) else Color(0x449EC8E8), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); vm.openNeeds() }.padding(horizontal = 8.dp, vertical = 5.dp)) {
        Text((if (t.ready) "✓ " else "☰ ") + t.title, color = if (t.ready) Green else Color(0xFF9EC8E8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        for (row in t.items.chunked(3)) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            for (i in row) Row(Modifier.width(82.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(vm.icon(i[0]), null, Modifier.size(16.dp), filterQuality = FilterQuality.None)
                Text(" ${i[1]}/${i[2]}", color = Bone, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                if (i[3] > 0) Text(" +${i[3]}⌂", color = Green, fontSize = 10.sp, maxLines = 1, softWrap = false)
            }
        }
        if (t.more > 0) Text("and ${t.more} more", color = Dim, fontSize = 10.sp)
        t.line?.let { Text(it, color = Bone, fontSize = 11.sp) }
    }
}

/** Everything you still have to gather, whatever it's for. */
@Composable
internal fun NeedsTab(vm: GameVM, g: Game) {
    val beat = vm.tick / 8
    val jobs = remember(beat, vm.game) { g.needs.list() }
    if (jobs.isEmpty()) {
        Text("Nothing to gather right now.", color = Bone, fontSize = 15.sp)
        Text("Jobs that need things show up here by themselves: mending a ship, raising a starship, waking a world, something somebody asked you for. To add your own, tap ＋ List beside anything in Craft or Build, or under a piece of gear in Hero.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
    }
    val near = remember(beat) { g.stationsNear() to g.making.stock() }
    for (p in jobs) JobCard(vm, g, p, beat, near)
    if (g.needs.hands() > 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Your people help gather", color = Bone, fontSize = 13.sp)
            Text("Each dawn they leave some of the plainer things on this list in your stockpile: wood, stone, iron, cloth, glass, a little glimmer. The more people, the more they bring.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
        }
        Switch(checked = g.needs.help, onCheckedChange = { v -> vm.post { it.needs.help = v } })
    }
    Spacer(Modifier.height(14.dp))
    Finder(vm, g, beat)
}

@Composable
private fun JobCard(vm: GameVM, g: Game, p: Project, beat: Int, near: Pair<Set<Int>, Map<Int, Int>>) {
    val whole = remember(beat, p.key) { g.needs.recipeOf(p)?.let { (r, n) -> g.making.chain(r, n, near.first, near.second) } }
    val task = p.key.startsWith("task_")
    val rows = remember(beat, p.key) { p.items.map { n -> Triple(n, g.needs.got(p, n), if (g.needs.got(p, n) >= n.n && !(p.carry && g.inv.count(n.id) < n.left)) null else g.needs.how(p, n)) } }
    val ready = rows.all { it.second >= it.first.n }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Color(0x22000000), RoundedCornerShape(10.dp)).border(1.dp, if (ready) Color(0x889AE08A) else Color(0x33FFFFFF), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text((if (ready) "✓ " else "") + p.title, color = if (ready) Green else Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
                val far = if (p.hasSpot) "  ·  ${sqrt(g.dist2(g.player.x, g.player.z, p.x, p.z)).toInt()}m ${g.dirName(p.x - g.player.x, p.z - g.player.z)}" else ""
                if (ready && p.then.isNotEmpty()) Text("You have it all. ${p.then}$far", color = Bone, fontSize = 12.sp)
                else if (far.isNotEmpty()) Text("${p.place.replaceFirstChar { it.uppercase() }}$far", color = Dim, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (whole != null) CardButton("Make it", Green) { vm.audio.click(); vm.post { it.making.make(whole); it.needs.look() } }
                if (g.needs.canTake(p)) CardButton("Take from camp", Green) { vm.audio.click(); vm.post { it.needs.takeAlong(p) } }
                if (p.hasSpot) CardButton("Show the way", Cyan) { vm.audio.click(); vm.post { it.guideTo(p.place.ifEmpty { p.title }, p.x, p.z) }; vm.closeMenu() }
                if (!task) { val on = g.needs.shown(p.key) || remember(beat) { g.stat("see_${p.key}") > 0 && g.needs.trackKey == p.key }
                    Text(if (on) "◉ On screen" else "○ On screen", color = if (on) Gold else Dim, fontSize = 12.sp, modifier = Modifier.border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(10.dp)).clickable { vm.audio.click(); vm.post { if (on) it.needs.hide(p.key) else it.needs.show(p.key); it.needs.look() } }.padding(horizontal = 9.dp, vertical = 5.dp)) }
                if (p.pinned) Text("✕", color = Dim, fontSize = 15.sp, modifier = Modifier.clickable { vm.audio.click(); vm.post { it.needs.drop(p.key); it.needs.look() } }.padding(horizontal = 8.dp, vertical = 5.dp))
            }
        }
        for ((n, got, st) in rows) if (st != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Image(vm.icon(n.id), null, Modifier.size(28.dp), filterQuality = FilterQuality.None)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(I.name(n.id), color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("   ${min(got, n.n)} of ${n.n}", color = Short, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("   " + whereText(g, p, n), color = Aether, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(st.text, color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
            }
            // enough here to make some of it on the spot
            val make = if (n.fresh || whole != null) null else remember(beat, p.key, n.id) { val lack = n.left - g.inv.count(n.id) - g.needs.stored(n.id).sumOf { it.n }; if (lack > 0) g.making.most(n.id, lack, near.first, near.second) else null }
            if (make != null) { Spacer(Modifier.width(8.dp)); CardButton("Make ${make.made}", Green) { vm.audio.click(); vm.post { it.making.make(make); it.needs.look() } } }
            st.button?.let { b -> Spacer(Modifier.width(8.dp)); CardButton(b, Cyan) { vm.audio.click(); vm.post { it.doGuide(st) }; if (st.kind == Guide.GO || st.kind == Guide.HOLD) vm.closeMenu() } }
        }
        val have = rows.filter { it.third == null }
        if (have.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            for ((n, _, _) in have) { Text("✓", color = Green, fontSize = 12.sp); Image(vm.icon(n.id), null, Modifier.padding(start = 3.dp).size(18.dp), filterQuality = FilterQuality.None); Text(" ${n.n} ${I.name(n.id)}    ", color = Dim, fontSize = 12.sp) }
        }
        // somebody to carry it
        if (p.key == "wren") {
            if (g.needs.running()) { val s = g.needs.runLeft(); Text("Someone is on the way to the ship with your things: ${if (s >= 60) "about ${(s + 30) / 60} min" else "${max(1, s)}s"} to go.", color = Green, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            else if (g.needs.canSend(p)) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Text("One of your people can carry what's in store out to the ship.", color = Dim, fontSize = 12.sp, modifier = Modifier.weight(1f)); CardButton("Send it", Green) { vm.audio.click(); vm.post { it.needs.send(p) } } }
        }
        if (g.worlds.away && !task && p.key != "heart") Text("Counting what you carry and what's in your ship's hold. What's stored at home isn't counted from out here.", color = Dim, fontSize = 11.sp, fontStyle = FontStyle.Italic, modifier = Modifier.padding(top = 4.dp))
    }
}

private fun whereText(g: Game, p: Project, n: Need): String {
    if (n.fresh) return ""
    val out = ArrayList<String>(); if (n.put > 0) out += "${n.put} put in"; val k = g.inv.count(n.id); if (k > 0) out += "$k with you"
    val st = g.needs.stored(n.id); st.filter { it.home }.sumOf { it.n }.let { if (it > 0) out += "$it at home" }; st.filter { !it.home }.sumOf { it.n }.let { if (it > 0) out += "$it elsewhere" }
    return out.joinToString(", ")
}

/** Everything you've put away, on every shelf of every chest: look for it, see where it is, and take it without walking over. */
@Composable
internal fun StoresPage(vm: GameVM, g: Game) {
    val beat = vm.tick / 5; var sel by remember { mutableStateOf(0) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        for ((i, n) in I.shelves.withIndex()) Text(n, color = if (vm.storeShelf == i) Color.Black else Bone, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 5.dp).background(if (vm.storeShelf == i) Gold else Color(0x33FFFFFF), RoundedCornerShape(12.dp)).clickable { vm.audio.click(); vm.storeShelf = i }.padding(horizontal = 11.dp, vertical = 5.dp))
        Spacer(Modifier.weight(1f))
        Text(if (g.campStores().isNotEmpty()) "Take brings it to your pack from here." else "You're away from camp: Show me points to it.", color = Dim, fontSize = 11.sp)
    }
    val found = remember(beat, vm.storeSearch, vm.storeShelf) { g.needs.holdings(vm.storeSearch, vm.storeShelf).filter { it.at.isNotEmpty() || vm.storeSearch.isNotBlank() } }
    val near = remember(beat) { g.campStores() }
    if (found.isEmpty()) { Text(if (vm.storeSearch.isNotEmpty()) "You don't have any of that." else "Nothing here yet.", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp)); return }
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        items(found.size, key = { found[it].id }) { k -> @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val f = found[k]; val on = sel == f.id; val reach = near.sumOf { it.count(f.id) }
            Column(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (on) Color(0x33E8C46A) else Color(0x22000000), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); sel = if (on) 0 else f.id }.padding(horizontal = 8.dp, vertical = 5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(vm.icon(f.id), null, Modifier.size(28.dp), filterQuality = FilterQuality.None); Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${I.name(f.id)}   ${f.total}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(places(g, f, if (on) 12 else 2), color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
                    }
                    f.at.firstOrNull { !it.x.isNaN() }?.let { s -> Spacer(Modifier.width(6.dp)); CardButton("Show me", Cyan) { vm.audio.click(); vm.post { it.guideTo(s.what, s.x, s.z) }; vm.closeMenu() } }
                    if (reach > 0) { Spacer(Modifier.width(6.dp)); CardButton("Take", Green) { vm.audio.click(); if (reach == 1) vm.post { it.fetch(f.id, 1) } else sel = if (on) 0 else f.id } }
                }
                if (on && reach > 0) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Take:", color = Dim, fontSize = 12.sp)
                    for (n in listOf(1, 5, 10, 20, 64).filter { it < reach } + reach) CardButton(if (n == reach) "All $reach" else "$n", Green) { vm.audio.click(); vm.post { it.fetch(f.id, n) } }
                }
            }
        }
    }
}
private fun places(g: Game, f: com.spyderrex.sigilwild.game.Needs.Found, most: Int): String {
    val l = listOfNotNull(if (f.pack > 0) "${f.pack} with you" else null) + f.at.take(most).map { s -> val d = if (s.x.isNaN()) 0 else sqrt(g.dist2(s.x, s.z, g.player.x, g.player.z)).toInt(); "${s.n} in ${s.what}" + (if (s.x.isNaN()) "" else if (d < 3) " (right here)" else " (${d}m ${g.dirName(s.x - g.player.x, s.z - g.player.z)})") }
    return l.joinToString(",  ") + (if (f.at.size > most) ",  and ${f.at.size - most} more" else "")
}

/** "Where did I put it?" Looks through your pack, every chest, the stockpile and the ship. */
@Composable
private fun Finder(vm: GameVM, g: Game, beat: Int) {
    var q by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("WHERE DID I PUT IT?", color = Gold, fontSize = 13.sp); Text("Type part of a name to look through your pack, every chest of yours, the stockpile and your ship.", color = Dim, fontSize = 11.sp) }
        SearchBox(q) { q = it }
    }
    if (q.trim().length < 2) return
    val found = remember(beat, q) { g.needs.search(q) }
    if (found.isEmpty()) Text("You don't have any.", color = Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    for (f in found) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Image(vm.icon(f.id), null, Modifier.size(26.dp), filterQuality = FilterQuality.None)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("${I.name(f.id)}   ${f.total}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text((listOfNotNull(if (f.pack > 0) "${f.pack} with you" else null) + f.at.take(4).map { s -> "${s.n} in ${s.what}" + (if (s.x.isNaN()) "" else " (${sqrt(g.dist2(s.x, s.z, g.player.x, g.player.z)).toInt()}m ${g.dirName(s.x - g.player.x, s.z - g.player.z)})") }).joinToString(",  "), color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
        }
        f.at.firstOrNull { !it.x.isNaN() }?.let { s -> CardButton("Show me", Cyan) { vm.audio.click(); vm.post { it.guideTo(s.what, s.x, s.z) }; vm.closeMenu() } }
    }
}

/** What's been said and read lately. */
@Composable
internal fun LogTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val lines = g.log.toList().asReversed()
    if (lines.isEmpty()) { Text("Messages and letters are kept here, so you can read them again.", color = Dim, fontSize = 13.sp); return }
    for (l in lines) Row(Modifier.padding(vertical = if (l.read) 5.dp else 2.dp)) {
        Text("Day ${l.day}  ${l.at}", color = Dim, fontSize = 11.sp, modifier = Modifier.width(92.dp).padding(top = 1.dp))
        Text(l.text, color = if (l.read) Gold else Bone, fontSize = 13.sp, lineHeight = 18.sp, fontFamily = if (l.read) FontFamily.Serif else FontFamily.Default)
    }
}

/** "＋ List" beside something you can't afford yet; tap again to take it off. */
@Composable
internal fun ListButton(vm: GameVM, g: Game, key: String, title: String) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val on = g.needs.has(key)
    Text(if (on) "✓ Listed" else "＋ List", color = if (on) Green else Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.border(1.dp, if (on) Color(0x889AE08A) else Color(0x885AE0F0), RoundedCornerShape(14.dp)).clickable { vm.audio.click(); vm.post { if (it.needs.has(key)) it.needs.drop(key) else it.needs.pin(key, 1, title) } }.padding(horizontal = 11.dp, vertical = 8.dp))
}
