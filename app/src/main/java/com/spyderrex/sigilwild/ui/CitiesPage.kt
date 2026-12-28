package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Guide
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Settlement
import com.spyderrex.sigilwild.game.Town
import com.spyderrex.sigilwild.game.Towns
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

private val Hearth = Color(0xFFFFB070)
private val Leaf = Color(0xFF9AE08A)
private val Sky = Color(0xFF5AE0F0)

/** Every town of yours, how it's getting on and how to reach it; the free towns you've heard of; and what the realm is working toward. */
@Composable
internal fun CitiesTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val w = g.towns
    if (!g.hasHome && w.others.isEmpty()) {
        Text("You have no town yet. Craft a Hearthstone (cobblestone, logs and fiber) and set it down where you'd like one to grow.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp); return
    }
    val n = w.allTowns(); val ppl = w.allPeople()
    Text("$n ${if (n == 1) "town" else "towns"}  ·  $ppl people", color = Dim, fontSize = 12.sp)
    if (w.others.isNotEmpty()) Text("★ marks your main town. Home always takes you there, wherever you are.", color = Dim, fontSize = 11.sp)
    if (g.hasHome) TownCard(vm, g, null)
    for (t in w.others.sortedBy { g.dist2(it.cx, it.cz, g.mapX, g.mapZ) }) TownCard(vm, g, t)
    val far = g.worlds.notes.values.filter { it.id != g.worlds.id && it.level >= 0 }
    if (far.isNotEmpty()) { Head("ON OTHER WORLDS"); for (f in far) Text("⌂ ${f.colony}, on ${f.name}: ${w.article(Settlement.levels[f.level])}, ${f.pop} ${if (f.pop == 1) "person" else "people"}", color = Bone, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) }

    if (!g.worlds.away) { val r = g.roads.all.filter { !it.street }
        if (r.isNotEmpty()) { Head("ROADS"); for (e in r) Text((if (e.done) "✓ " else "○ ") + e.name.replaceFirstChar { it.uppercase() } + (if (e.done) ": ${e.n} paces" else ": ${e.laid * 100 / e.n}% laid"), color = if (e.done) Leaf else Bone, fontSize = 12.sp) } }
    if (w.others.isNotEmpty()) { Head("ENVOYS"); val e = g.envoys.all
        if (e.isEmpty()) Text("Nobody's on the road just now. A young town sends somebody to a bigger one, a Town or better, for whatever it's short of. It takes a road, a railway or a pair of Caravan Yards between them.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
        for (q in e) Text((if (q.state == 2) "⬅ " else "➜ ") + g.envoys.line(q) + ".", color = Leaf, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(vertical = 1.dp))
        val low = (listOf<Town?>(null) + w.others).filter { (it?.level ?: Settlement.level(g)) <= 4 && (it != null || g.hasHome) && e.none { q -> q.name == (it?.name ?: g.townName()) } }.sortedBy { it?.level ?: Settlement.level(g) }.take(3)
        if (low.isNotEmpty()) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (q in low) CardButton("Send from ${q?.name ?: g.townName()}", Leaf) { vm.audio.click(); vm.post { it.envoys.ask(q) } } } }
    val news = g.kin.news.take(12)
    if (news.isNotEmpty()) { Head("NEWS FROM YOUR TOWNS"); for ((day, s) in news) Text("Day $day  ·  $s", color = Bone, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(vertical = 1.dp)) }

    if (!g.worlds.away) {
        Head("PEOPLE OUT THERE")
        val l = g.camps.known(); val on = g.camps.coming()
        for (c in on.take(6)) Text("➜ ${g.camps.many(c)}, on the way to ${g.camps.boundFor(c)}  ·  ${sqrt(g.dist2(c.wx, c.wz, g.mapX, g.mapZ)).toInt()}m ${g.dirName(c.wx - g.mapX, c.wz - g.mapZ)}", color = Leaf, fontSize = 13.sp, lineHeight = 17.sp)
        Text("Anyone camped within ${com.spyderrex.sigilwild.game.Camps.REACH.toInt()} paces of a new Hearth sees its smoke and walks to it. Bigger towns are seen from farther off.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
        Text(if (l.isEmpty()) "People are camped in the wild, in twos and threes and fives. Ask, and somebody will know where there's been smoke." else "Go and talk to anyone at the fire. Most will come and live with you if you ask.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
        for (c in l.take(6)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x44FFC890), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text((if (c.state == 1) "Smoke" else c.title) + "  ·  ${sqrt(g.dist2(c.cx, c.cz, g.mapX, g.mapZ)).toInt()}m ${g.dirName(c.cx - g.mapX, c.cz - g.mapZ)}", color = Color(0xFFFFC890), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(g.camps.many(c) + (if (c.state == 2 && c.trouble > 0) ". ${com.spyderrex.sigilwild.game.Camps.TROUBLES[c.trouble]}" + (if (c.item > 0) ": bring ${I.many(c.n, c.item)}." else ".") else if (c.state == 2) ". They'd come, if you asked." else ", as far as anyone can tell."), color = Bone, fontSize = 12.sp, lineHeight = 15.sp)
            }
            Ways(vm, g, if (c.state == 1) "Smoke" else c.title, c.cx, c.cz, null)
        }
        Row(Modifier.padding(top = 5.dp)) { CardButton("Ask where people have been seen", Color(0xFFFFC890)) { vm.audio.click(); vm.closeMenu(); vm.post { it.camps.ask() } } }
    }

    Head("FOUND ANOTHER TOWN")
    Text("Carry a Hearthstone well away from your other towns (${w.apart(g.townRadius()).toInt()} paces or more from here) and set it down. You can send settlers and a wagon of supplies. The new town is built in the style of the land, is known for something of its own, and has its own people and stockpile. Your other towns keep growing while you're away.", color = Bone, fontSize = 12.sp, lineHeight = 16.sp)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 5.dp)) {
        val has = g.inv.count(B.HEARTH) > 0
        Text(if (has) "You have a Hearthstone with you." else "You need a Hearthstone.", color = if (has) Leaf else Dim, fontSize = 12.sp, modifier = Modifier.weight(1f))
        if (has) CardButton("Hold it", Sky) { vm.audio.click(); vm.post { it.holdItem(B.HEARTH) }; vm.closeMenu() }
        else CardButton("Make one", Sky) { vm.audio.click(); vm.openMenu(Menu.CRAFT); vm.craftTab = 0; vm.craftSearch = "Hearthstone" }
    }

    if (!g.worlds.away) {
        Head("FREE TOWNS")
        val l = w.heard()
        if (l.isEmpty()) Text("There are towns out there that were here before you. Explore, or fly over the land. Once your home is a village, travelers bring word of them too.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
        else Text("Help a free town with its trouble, and it may ask to join you.", color = Dim, fontSize = 12.sp)
        for (f in l.take(8)) { val t = f.town; val d = sqrt(g.dist2(t.cx, t.cz, g.mapX, g.mapZ)).toInt()
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x449AE0B0), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${t.name}  ·  ${d}m ${g.dirName(t.cx - g.mapX, t.cz - g.mapZ)}", color = Color(0xFF9AE0B0), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(when { f.state >= 5 -> "They'd like to join you. Talk to anyone there."; f.state == 4 && f.trouble == Towns.BEASTS -> "${f.t.short}. Find it and end it."; f.state == 4 -> "${f.t.short}. Bring ${I.many(f.n, f.item)}."; f.state == 3 -> "You've been there. Ask what's wrong."; else -> "You've heard of it. Nobody's sure what it's like." }, color = Bone, fontSize = 12.sp, lineHeight = 15.sp)
                }
                Ways(vm, g, t.name, t.cx, t.cz, null)
            }
        }
    }

    Head("THE REALM")
    if (!w.open) Text("Once your home is a village, or you have a second town, your towns together become a realm, with goals of its own.", color = Dim, fontSize = 12.sp)
    else {
        for ((i, a) in w.aims.withIndex()) { val met = w.met(i); val p = min(a.progress(g), a.target)
            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text((if (met) "✓ " else "○ ") + a.title + (if (met) "" else "   $p / ${a.target}"), color = if (met) Dim else Gold, fontSize = 14.sp, fontWeight = if (met) FontWeight.Normal else FontWeight.Bold)
                if (!met) { Text(a.text, color = Bone, fontSize = 12.sp, lineHeight = 15.sp); Text("Reward: " + a.reward.joinToString(", ") { (id, k) -> if (k == 1) I.name(id) else I.many(k, id) }, color = Dim, fontSize = 11.sp) }
            }
        }
        if (w.aims.indices.all { w.met(it) }) Text("○ A feast at ${w.crown()} people   $ppl / ${w.crown()}", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Head(t: String) { Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) }

/** How to get there from here: the arrow, the airship, the wagon. */
@Composable
private fun Ways(vm: GameVM, g: Game, name: String, x: Float, z: Float, t: Town?) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (t != null && g.travel.canWarp(t)) CardButton("Warp", Color(0xFFC8A8FF)) { vm.audio.click(); vm.post { it.travel.warp(t) }; vm.closeMenu() }
        if (t != null && g.rail.canGo(t)) CardButton("Train", Color(0xFF7AE8FF)) { vm.audio.click(); vm.post { it.rail.go(t) }; vm.closeMenu() }
        else if (t != null && g.towns.canRide(t)) CardButton("Wagon", Leaf) { vm.audio.click(); vm.post { it.towns.ride(t) }; vm.closeMenu() }
        if ((g.sky.built || g.skim.built) && !g.aloft && !g.rail.riding && !g.underground) CardButton("Fly", Color(0xFFE8D8A0)) { vm.audio.click(); vm.post { it.towns.flyTo(name, x, z) }; vm.closeMenu() }
        CardButton("Show me", Sky) { vm.audio.click(); vm.post { it.guideTo(name, x, z) }; vm.closeMenu() }
    }
}

/** One of your towns; null is the one you're in (or were in last). */
@Composable
private fun TownCard(vm: GameVM, g: Game, t: Town?) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val here = t == null; val name = t?.name ?: g.townName(); val lvl = t?.level ?: max(0, Settlement.level(g)); val pop = t?.pop ?: g.pop(); val beds = t?.beds ?: g.housing(); val style = t?.style ?: g.towns.style
    val x = t?.cx ?: (g.homeX + 0.5f); val z = t?.cz ?: (g.homeZ + 0.5f); val d = sqrt(g.dist2(x, z, g.mapX, g.mapZ)).toInt(); val inIt = here && g.atCamp()
    var edit by remember(name) { mutableStateOf(name) }; val focus = LocalFocusManager.current
    fun save() { val v = edit; if (v.isNotBlank() && v.trim() != name) { vm.audio.click(); vm.post { it.towns.rename(t, v) } }; focus.clearFocus() }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(if (inIt) Color(0x22FF9A40) else Color(0x22000000), RoundedCornerShape(10.dp)).border(1.dp, if (inIt) Color(0x66FF9A40) else Color(0x33FFFFFF), RoundedCornerShape(10.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(value = edit, onValueChange = { edit = it.take(18) }, singleLine = true, cursorBrush = SolidColor(Gold), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }),
                textStyle = TextStyle(color = Hearth, fontWeight = FontWeight.Bold, fontSize = 17.sp, fontFamily = FontFamily.Serif), modifier = Modifier.width(170.dp).background(Color(0x33000000), RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 4.dp))
            Spacer(Modifier.width(8.dp))
            if (edit.trim() != name && edit.isNotBlank()) CardButton("Save name", Gold) { save() }
            else Text(Settlement.levels[lvl] + (if (inIt) "  ·  you're here" else "  ·  ${d}m ${g.dirName(x - g.mapX, z - g.mapZ)}"), color = Bone, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            if (!inIt) Ways(vm, g, name, x, z, t)
        }
        if (g.towns.others.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 5.dp)) {
            if (g.towns.isMain(t)) Text("★ Your main town: Home brings you here", color = Gold, fontSize = 12.sp) else CardButton("☆ Make this my main town", Gold) { vm.audio.click(); vm.post { it.towns.makeMain(t) } }
        }
        Text("$pop ${if (pop == 1) "person" else "people"}, beds for $beds  ·  ${style.title}  ·  known for ${style.good}", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
        // who lives with whom, and how far it has spread
        val folk = if (t != null) t.npcs.toList() else g.npcs.filter { it.home == 0L }; val pairs = g.kin.couples(folk); val young = g.kin.children(folk)
        if (pairs > 0) Text("$pairs ${if (pairs == 1) "couple" else "couples"}" + (if (young > 0) "  ·  $young ${if (young == 1) "child" else "children"}" else ""), color = Color(0xFFF2B4CC), fontSize = 12.sp)
        if (!g.worlds.away) { val q = g.roads.quarters(t?.key ?: Game.pack(g.homeX, g.homeY, g.homeZ)); if (q.isNotEmpty()) Text("Quarters: ${q.joinToString(", ") { it.name }}", color = Color(0xFFD8C8A8), fontSize = 12.sp, lineHeight = 15.sp) }
        val next = if (lvl >= Settlement.MAX) "" else t?.next ?: Settlement.lacking(g, lvl + 1)
        Text(if (next.isEmpty()) "A World City. There's nothing it lacks, and it's still growing." else "To become ${g.towns.article(Settlement.levels[lvl + 1])}, it $next.", color = Bone, fontSize = 12.sp, lineHeight = 15.sp)
        if (lvl >= 2 || t == null && g.travel.gateOf(null) != null) { val w = g.travel.gateOf(t) != null; val r = g.rail.has(t); Text((if (w) "✓ Waygate" else "○ No Waygate yet") + (if (r) "  ·  ✓ Railway station" else ""), color = if (w) Color(0xFFC8A8FF) else Dim, fontSize = 11.sp, lineHeight = 14.sp) }
        if (g.towns.others.isNotEmpty()) { val y = t?.yard ?: g.towns.yard(); Text(if (y) "✓ On the wagon road: it shares its stockpile with your other towns that have a Caravan Yard." else "○ No Caravan Yard yet. With one in two towns, they share what they have and you can ride between them.", color = if (y) Leaf else Dim, fontSize = 11.sp, lineHeight = 14.sp) }
    }
}
