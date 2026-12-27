package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.game.Colony
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Settlement
import kotlin.math.min

private val Leafy = Color(0xFF9AE8B0)
private val Skyish = Color(0xFF9AE8FF)
private val Poor = Color(0xFFE0B080)

@Composable
private fun Heading(t: String) { Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) }

private fun tint(p: Planet): Color { val c = p.colA; return Color(c[0].coerceIn(0.15f, 1f), c[1].coerceIn(0.15f, 1f), c[2].coerceIn(0.15f, 1f)) }

/** Everywhere people of yours have gone to live, how they are, what they could use, and where else they might go. */
@Composable
internal fun ColoniesTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val c = g.colonies
    Text("➜ " + c.next(), color = Leafy, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    if (!c.open) { Text("Once you have a ship that flies, you can take people up with you and set them down on other worlds, or send a colony ship from home. They'll build, dig, trade and write to you, wherever you are.", color = Bone, fontSize = 14.sp, lineHeight = 19.sp); return }
    if (c.aboard.isNotEmpty()) {
        Heading("SETTLERS ABOARD YOUR SHIP  ·  ${c.aboard.size} OF ${c.room}")
        Text(c.aboard.joinToString(", ") { it.first } + ".", color = Bone, fontSize = 13.sp, lineHeight = 17.sp)
        c.below()?.let { p -> Row(Modifier.padding(top = 4.dp)) { CardButton("Send them down to ${p.name}", Leafy) { vm.audio.click(); vm.closeMenu(); vm.post { it.colonies.drop(p) } } } }
    }
    val inc = c.income(); if (inc.isNotEmpty()) Text("Every day, to the Yard:  " + inc.joinToString(", ") { "${it.second} ${I.name(it.first)}" } + ".", color = Leafy, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
    if (c.list.isNotEmpty()) { Heading("YOUR PEOPLE OUT THERE  ·  ${c.people()} ON ${c.list.size} ${if (c.list.size == 1) "WORLD" else "WORLDS"}"); for (q in c.list) ColonyCard(vm, g, q) }
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (c.going) "People and supplies go out from home by themselves, whenever a colony has room or is short of something." else "Nobody goes out, and nothing's sent, unless you say so.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f)); Spacer(Modifier.width(8.dp))
        CardButton(if (c.going) "● By themselves" else "○ Only when I ask", if (c.going) Leafy else Dim) { vm.audio.click(); vm.post { it.colonies.going = !it.colonies.going; it.saveRequested = true } }
    }
    if (g.riders.travelers.isNotEmpty()) { Heading("GONE HOME BY THEMSELVES"); for (t in g.riders.travelers) Text("${t.npc.first} ${g.riders.wayOf(t)}.", color = Bone, fontSize = 13.sp) }
    // ---- where next
    Heading("FOUND ANOTHER")
    val no = c.grounded(); Text(no ?: "A colony ship can leave from ${g.townName()}. Pick a world.", color = if (no == null) Bone else Dim, fontSize = 13.sp, lineHeight = 17.sp)
    var all by remember { mutableStateOf(false) }; val l = remember(g.day, c.list.size, g.worlds.id, g.space.active) { c.worlds() }
    for (p in if (all) l.take(60) else l.take(6)) WorldRow(vm, g, p, no == null)
    if (!all && l.size > 6) Row(Modifier.padding(top = 4.dp)) { CardButton("${l.size - 6} more ${if (l.size == 7) "world" else "worlds"}", Skyish) { vm.audio.click(); all = true } }
    Text("You can also take settlers yourself: board your ship at one of your towns and choose Take settlers aboard. ${if (g.voyage.tier >= 1) "Yours has room for ${c.room}." else ""}", color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun ColonyCard(vm: GameVM, g: Game, c: Colony) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val k = g.colonies; val p = k.planet(c) ?: return; val note = g.worlds.notes[c.world]; val hue = if (c.post) Color(0xFFFFD890) else Leafy; val here = g.worlds.id == c.world && !g.space.active
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, hue.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).background(tint(p), CircleShape)); Spacer(Modifier.width(7.dp)); Named(vm, c.name, hue) { q, s -> q.colonies.rename(c, s) }
            Text("  " + (if (c.due > 0) "on the way to" else if (c.real && note != null && note.level >= 0) "${g.towns.article(Settlement.levels[note.level].lowercase())} on" else "${c.form} on") + " ${p.name}", color = Bone, fontSize = 12.sp, modifier = Modifier.weight(1f)); if (c.due == 0) Text("●".repeat(c.stage) + "○".repeat(5 - c.stage), color = Gold, fontSize = 11.sp)
        }
        if (c.due > 0) { val d = c.due - g.day; Text("${c.pop} people. They'll be there ${if (d <= 1) "tomorrow" else "in $d days"}.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp)); return@Column }
        val mood = when { c.heart >= 80 -> "They love it"; c.heart >= 62 -> "Spirits are good"; c.heart >= 45 -> "Getting by"; c.heart >= 28 -> "A bit low"; else -> "Homesick" }
        Text(if (c.pop < 1) "A Hearth, and nobody living round it yet." else "${c.pop} ${if (c.pop == 1) "person" else "people"}" + (c.lead?.let { ", ${it.first} speaking for them" } ?: "") + ".  $mood.  ${g.colonies.easeSays(p).replaceFirstChar { it.uppercase() }}.", color = Bone, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))
        val out = k.daily(c); Text(if (c.hurt >= g.day) "Putting things right: back at work on day ${c.hurt + 1}." else if (out.isEmpty()) "Nothing to send home yet." else out.joinToString(", ") { "${it.second} ${I.name(it.first)}" } + " a day, to the Yard." + (if (c.total > 0) "  ${c.total} silver so far." else ""), color = if (c.hurt >= g.day) Color(0xFFFF8A7A) else Leafy, fontSize = 12.sp, lineHeight = 15.sp)
        val w = k.wants(c); if (w.isNotEmpty()) {
            val left = w.indices.filter { !k.has(c, it) }; val nxt = (if (c.post) Colony.POSTS else Colony.FORMS)[c.stage + 1]
            Text(if (c.pop < k.needs(c)) "To be $nxt: ${k.needs(c)} people" + (if (left.isEmpty()) "." else ", and sooner with these:") else if (left.isEmpty()) "They've everything they need to be $nxt." else "They'd be $nxt sooner with these:", color = Dim, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
            if (left.isNotEmpty()) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (i in left) { val h = g.frontier.have(w[i].first); CardButton("Send ${w[i].second} ${I.name(w[i].first)} (${min(h, w[i].second)})", if (h >= w[i].second) Leafy else Poor) { vm.audio.click(); vm.post { it.colonies.supply(c, i) } } } }
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("First:", color = Dim, fontSize = 12.sp); for (i in 0..2) CardButton((if (c.aim == i) "● " else "") + Colony.AIMS[i], if (c.aim == i) Gold else Dim) { vm.audio.click(); vm.post { c.aim = i; it.stats["aim_${c.id}"] = 1; it.saveRequested = true } }
        }
        Text(Colony.AIM_SAYS[c.aim], color = Dim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 2.dp))
        g.neighbors.line(p)?.let { Text(it, color = Color(0xFFFFD890), fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp)) }
        for (v in k.waves) if (v.world == c.world) { val d = v.at - g.day - g.time; Text("➜ ${v.folk.size} more on the way: ${v.folk.joinToString(", ") { it.first }}. ${if (d < 0.35f) "Down within a few hours." else if (d < 1f) "Down within a day." else "Down in about ${(d + 0.5f).toInt()} days."}", color = Skyish, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (here || !g.worlds.away && !g.space.active) Row(Modifier.padding(top = 5.dp)) { CardButton(if (here) "Send for people from home" else "Send more people", if (k.cant(c) == null) Leafy else Dim) { vm.audio.click(); vm.closeMenu(); vm.post { it.colonies.more(c) } }; Spacer(Modifier.width(6.dp)); CardButton(if (here) "Ask home for supplies" else "Send supplies", Color(0xFFE0B060)) { vm.audio.click(); vm.closeMenu(); vm.post { it.ships.orderFor(c.world) } } }
        if (!here) Row(Modifier.padding(top = 5.dp)) {
            val b = if (g.space.active) g.space.bodies.firstOrNull { it.planet?.id == c.world } else null
            if (b != null) CardButton("Fly there", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.space.flyTo(b) }; vm.closeMenu() }
            else Text(if (g.space.active) "${Cosmos.system(g.homeSeed, Cosmos.galaxyOf(c.world), Cosmos.sxOf(c.world), Cosmos.syOf(c.world))?.name ?: "Another star"}: find it on the star map." else "Lift off to visit.", color = Dim, fontSize = 11.sp)
        }
    }
}

@Composable
private fun WorldRow(vm: GameVM, g: Game, p: Planet, can: Boolean) {
    val k = g.colonies; val why = k.why(p); val d = k.trip(p)
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).background(tint(p), CircleShape)); Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name + "  ·  " + p.kind.title.lowercase(), color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Rich in ${g.frontier.rich(p)}: ${k.easeSays(p)}." + (p.soc?.let { " Home of ${it.name}." } ?: ""), color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
            if (p.id in g.ships.finds) Text("★ Found by ${g.ships.by[p.id] ?: "one of yours"}. Good place to live, they say.", color = Leafy, fontSize = 11.sp, lineHeight = 14.sp)
            if (why != null) Text(why, color = Poor, fontSize = 11.sp, lineHeight = 14.sp)
        }
        Spacer(Modifier.width(8.dp)); if (why == null && can) CardButton("Send people: ${if (d == 1) "1 day" else "$d days"}", Leafy) { vm.audio.click(); vm.closeMenu(); vm.post { it.colonies.send(p) } }
    }
}

/** On the star map: who's there, or who could be. */
@Composable
internal fun ColonyLine(vm: GameVM, g: Game, p: Planet) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    if (p.isHome || !g.colonies.open) return; val c = g.colonies.at(p.id)
    if (c != null) Text("⌂ ${c.name}: " + (if (c.due > 0) "settlers on the way" else "${c.form}, ${c.pop} ${if (c.pop == 1) "person" else "people"}"), color = Leafy, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
    if (g.space.active) { if (g.colonies.below()?.id == p.id) Row(Modifier.padding(top = 6.dp)) { CardButton("Send settlers down (${g.colonies.aboard.size})", Leafy) { vm.audio.click(); vm.closeMenu(); vm.post { it.colonies.drop(p) } } } }
    else if (c == null && (g.worlds.notes[p.id]?.level ?: -1) < 0 && g.colonies.why(p) == null) Row(Modifier.padding(top = 6.dp)) { CardButton("Send settlers…", Leafy) { vm.audio.click(); vm.closeMenu(); vm.post { val w = it.colonies.grounded(); if (w != null) it.say(w) else it.colonies.send(p) } } }
}
