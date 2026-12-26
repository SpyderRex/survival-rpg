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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.game.Berth
import com.spyderrex.sigilwild.game.Fitting
import com.spyderrex.sigilwild.game.Frontier
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Post
import com.spyderrex.sigilwild.game.Vessel
import kotlin.math.min

private val Sky = Color(0xFF9AE8FF)
private val Leaf = Color(0xFF9AE08A)
private val Bad = Color(0xFFFF8A7A)
private val Warm = Color(0xFFFFE8A0)
private val Go = Color(0xFF5AE0F0)

@Composable
private fun Head(t: String) { Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) }

/** What something takes, with what you have of each: green when there's enough. */
@Composable
private fun Takes(g: Game, c: List<Pair<Int, Int>>) {
    for (row in c.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { for ((id, n) in row) { val h = g.frontier.have(id); Text("${I.name(id)} ${min(h, n)}/$n", color = if (h >= n) Leaf else Color(0xFFE0B080), fontSize = 11.sp, lineHeight = 15.sp) } }
}

/** A name you can change by typing over it. */
@Composable
internal fun Named(vm: GameVM, name: String, col: Color, save: (Game, String) -> Unit) {
    var edit by remember(name) { mutableStateOf(name) }; val focus = LocalFocusManager.current
    fun keep() { val v = edit; if (v.isNotBlank() && v.trim() != name) { vm.audio.click(); vm.post { save(it, v) } }; focus.clearFocus() }
    BasicTextField(value = edit, onValueChange = { edit = it.take(20) }, singleLine = true, cursorBrush = SolidColor(Gold), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { keep() }),
        textStyle = TextStyle(color = col, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Serif), modifier = Modifier.width(176.dp).background(Color(0x33000000), RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 4.dp))
    if (edit.trim() != name && edit.isNotBlank()) { Spacer(Modifier.width(6.dp)); CardButton("Save name", Gold) { keep() } }
}

/** Everything of yours between the worlds: your ship, what you've built and where, what could be built here, and who wants what done. */
@Composable
internal fun SpaceTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val f = g.frontier; val v = g.voyage
    Text("➜ " + f.next(), color = Sky, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    if (!f.open) { Text("Once you have a ship that flies, there's no end to it. Space stations you can walk about in. Mines in the asteroids. Cables let down onto other worlds, and mirrors round their suns. Bigger ships, and fleets of small ones. And every star there is.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp); return }
    f.strike?.let { s -> f.post(s.post)?.let { p -> Text("⚠ ${s.n} black ships at ${p.name}, ${f.sys(p.key)?.let { if (it.isHome) "under your own suns" else "at ${it.name}" }}.", color = Bad, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp) } }
    // ---- the ship
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Color(0x22FFE8A0), RoundedCornerShape(10.dp)).border(1.dp, Color(0x55FFE8A0), RoundedCornerShape(10.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (v.tier >= 2) Named(vm, v.shipName.replaceFirstChar { it.uppercase() }, Warm) { q, s -> q.frontier.rename(s) } else Text("The Wren", color = Warm, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Serif)
            Text("  " + when (v.tier) { 4 -> "your worldship"; 3 -> "your cruiser"; 2 -> "your starship"; else -> "for the worlds of your own suns" }, color = Bone, fontSize = 12.sp)
        }
        Text("Star fuel ${v.fuel} of ${v.tank}  ·  Hull ${v.hull.toInt()} of ${v.hullMax.toInt()}  ·  " + (if (v.range > 0) "Reach ${"%.1f".format(v.range)} light-years" else "Can't cross between stars"), color = Bone, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        if (f.fleet.any { it > 0 }) Text(Vessel.entries.filter { f.fleet[it.ordinal] > 0 }.joinToString("  ·  ") { "${f.fleet[it.ordinal]} ${if (f.fleet[it.ordinal] == 1) it.title.lowercase() else it.plural.lowercase()}" }, color = Sky, fontSize = 12.sp)
    }
    // ---- what comes of it all
    val inc = f.income(); if (inc.isNotEmpty()) Text("Every day, to the Yard:  " + inc.joinToString(", ") { "${it.second} ${I.name(it.first)}" } + ".", color = Leaf, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
    // ---- somebody wants something
    f.job?.let { j -> Head("THE JOB IN HAND"); Text(j.title, color = Warm, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(f.how(j), color = Bone, fontSize = 12.sp, lineHeight = 16.sp); Text("Pays ${j.silver} silver and ${I.many(j.gifts, j.gift)}.", color = Dim, fontSize = 11.sp) } ?: Text("There's always work going at any space station: dock, and tap Work going.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    // ---- here
    val here = f.here; val sites = f.sites(here); var all by remember(here.key) { mutableStateOf(false) }
    if (sites.isNotEmpty()) {
        Head(if (here.isHome) "BUILD UNDER YOUR OWN SUNS" else "BUILD AT ${here.name.uppercase()}")
        Text("Your people do the building: you can order it from anywhere at this star, on the ground or off it. They'll use what's in the Yard, your stockpiles, the ship's hold and your pack.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
        // one of each sort, and the rest of the skyhooks when asked for
        val hooks = sites.filter { it.first == Berth.HOOK }; for ((k, p) in sites.filter { it.first != Berth.HOOK } + (if (all) hooks else hooks.take(1))) SiteCard(vm, g, k, p)
        if (!all && hooks.size > 1) Row(Modifier.padding(top = 3.dp)) { CardButton("Skyhooks for ${hooks.size - 1} more ${if (hooks.size == 2) "world" else "worlds"}", Sky) { vm.audio.click(); all = true } }
    }
    // ---- yours, star by star
    if (f.posts.isNotEmpty()) { val by = f.posts.groupBy { it.key }; Head("YOURS  ·  ${by.size} ${if (by.size == 1) "star" else "stars"}, ${f.crew} people")
        for ((k, l) in by.entries.sortedBy { if (it.key == here.key) 0 else 1 }) { val s = f.sys(k) ?: continue
            Text((if (s.isHome) "Your own suns" else "${s.name}, ${s.star.title.lowercase()}") + (if (k == here.key) "  ·  you're here" else ""), color = Color(0xFF000000 or s.star.color), fontSize = 14.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 6.dp))
            for (p in l.sortedBy { it.kind.ordinal }) PostCard(vm, g, p, k == here.key) } }
    // ---- the yards
    if (f.yards() > 0) { Head("THE SHIPYARDS")
        val h = f.nextHull(); if (h != null) Order("${h.first.replaceFirstChar { it.uppercase() }}, part ${g.stat("yard_parts") + 1} of ${Frontier.HULLS[v.tier - 2].third.size}", Frontier.HULLS[v.tier - 2].second, g, h.second, "Build it", vm) { it.frontier.lay() } else if (v.tier < 2) Text("They can build the Longthread for you, a starship: dock at the station and ask.", color = Bone, fontSize = 12.sp)
        for (k in Vessel.entries) if (f.room(k) > 0) Order(k.title + (if (f.fleet[k.ordinal] > 0) "  ·  you have ${f.fleet[k.ordinal]}" else ""), k.desc + ".", g, k.cost, "Build one", vm) { it.frontier.build(k) } else Text("${k.plural}: ${f.fleet[k.ordinal]}. Another Shipyard could look after more.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp)) }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun Order(title: String, text: String, g: Game, cost: List<Pair<Int, Int>>, verb: String, vm: GameVM, act: (Game) -> Unit) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(text, color = Dim, fontSize = 11.sp, lineHeight = 14.sp); Takes(g, cost) }
        Spacer(Modifier.width(8.dp)); val can = g.frontier.can(cost)
        CardButton(if (can) verb else "Put it on my list", if (can) Leaf else Dim) { vm.audio.click(); vm.post { act(it) } }
    }
}

@Composable
private fun SiteCard(vm: GameVM, g: Game, k: Berth, p: Planet?) = Order(k.title + (p?.let { "  ·  ${it.name}, ${it.kind.title.lowercase()}" } ?: ""), k.blurb + (p?.let { " ${it.name} is rich in ${g.frontier.rich(it)}." } ?: ""), g, k.cost, "Build it", vm) { it.frontier.found(k, p); if (it.dialog != null) vm.closeMenu() }

@Composable
private fun PostCard(vm: GameVM, g: Game, p: Post, here: Boolean) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val f = g.frontier; val c = Color(0xFF000000 or p.kind.color); var more by remember(p.id) { mutableIntStateOf(0) }; val station = p.kind == Berth.STATION; val hurt = p.hurt >= g.day
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, c.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(11.dp).background(c, CircleShape)); Spacer(Modifier.width(7.dp))
            if (station) Named(vm, p.name, c) { q, s -> q.frontier.rename(p, s) } else Text(p.name, color = c, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
            Text("  ${p.form.lowercase()}" + (if (station) ", ${f.people(p)} people" else ""), color = Bone, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text("●".repeat(p.stage) + "○".repeat(5 - p.stage), color = Gold, fontSize = 11.sp)
        }
        val out = f.daily(p); Text(if (hurt) "Being mended: back at work on day ${p.hurt + 1}." else out.joinToString(", ") { "${it.second} ${I.name(it.first)}" } + " a day.", color = if (hurt) Bad else Bone, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
        val w = f.waits(p); if (w != null) Text(w, color = Dim, fontSize = 11.sp, lineHeight = 14.sp) else if (p.stage < 5) Row(verticalAlignment = Alignment.CenterVertically) { Text("Growing  ", color = Dim, fontSize = 11.sp); Box(Modifier.width(120.dp).height(6.dp).background(Color(0x55000000), RoundedCornerShape(3.dp))) { Box(Modifier.fillMaxHeight().fillMaxWidth((p.work / Frontier.days[p.stage]).coerceIn(0.02f, 1f)).background(c, RoundedCornerShape(3.dp))) } }
        if (station && p.fits != 0) Text("Has: " + Fitting.entries.filter { p.has(it) }.joinToString(", ") { it.title.lowercase() } + ".", color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
        Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (g.space.active && here) CardButton("Fly there", Go) { vm.audio.click(); vm.post { q -> q.space.bodies.firstOrNull { it.post === p }?.let { q.space.flyTo(it) } }; vm.closeMenu() }
            else if (g.space.active) CardButton("Star map", Go) { vm.audio.click(); vm.openMenu(Menu.STARS) }
            if (p.stage < f.top(p) && !hurt) CardButton("Finish growing: ${f.price(p)} silver", if (f.have(I.SILVER) >= f.price(p)) Leaf else Dim) { vm.audio.click(); vm.post { it.frontier.hurry(p) } }
            if (station && p.fitted < Fitting.entries.size) CardButton(if (more == 0) "Add to it ▾" else "Close ▴", Sky) { vm.audio.click(); more = 1 - more }
        }
        if (station && more == 1) for (q in Fitting.entries) { if (p.has(q)) continue
            if (p.stage < q.least) Text("${q.title}: ${q.desc.replaceFirstChar { it.lowercase() }}. (Once it's ${g.towns.article(Berth.STATION.forms[q.least - 1].lowercase())}.)", color = Dim, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(vertical = 3.dp))
            else Order(q.title, q.desc + ".", g, q.cost, "Add it", vm) { it.frontier.add(p, q) } }
    }
}
