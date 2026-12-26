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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.engine.Basin
import com.spyderrex.sigilwild.engine.SeaSpot
import com.spyderrex.sigilwild.game.Craft3
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Port
import com.spyderrex.sigilwild.game.SeaHud
import com.spyderrex.sigilwild.game.Ship3
import kotlin.math.sqrt

private val Tide = Color(0xFF7AE0F0)
private val Good = Color(0xFF9AE08A)
private val Warm = Color(0xFFFFC070)
private val Bad = Color(0xFFFF8A7A)

/** How deep you are, how deep you could be, and how what you're sitting in feels about it. */
@Composable
internal fun SeaGauge(h: SeaHud, modifier: Modifier) {
    Column(modifier.background(Color(0xAA07141C), RoundedCornerShape(12.dp)).border(1.dp, Tide.copy(alpha = 0.55f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (h.kind != 2) {
            Row(verticalAlignment = Alignment.Bottom) { Text("${h.depth}", color = if (h.depth > h.deepest * 0.9f) Warm else Color.White, fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold); Text(" / ${h.deepest} deep", color = Color(0xFFA8C8D0), fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp)) }
        } else Text(h.name.replaceFirstChar { it.uppercase() }, color = Color.White, fontSize = 13.sp, fontFamily = FontFamily.Serif)
        if (h.kind == 1) Meter("Charge", h.charge, if (h.charge < 0.25f) Warm else Tide)
        if (h.kind != 0) Meter("Hull", h.hull, if (h.hull < 0.35f) Bad else Good)
        h.warn?.let { Text(it, color = Bad, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp)) }
    }
}
@Composable
private fun Meter(n: String, v: Float, c: Color) = Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(n, color = Color(0xFFA8C8D0), fontSize = 10.sp, lineHeight = 11.sp, modifier = Modifier.width(38.dp))
    Box(Modifier.width(74.dp).height(7.dp).background(Color(0x66000000), RoundedCornerShape(4.dp))) { Box(Modifier.fillMaxHeight().fillMaxWidth(v.coerceIn(0f, 1f)).background(c, RoundedCornerShape(4.dp))) }
}

@Composable
private fun Card(color: Color = Tide, content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) { content() }
@Composable
private fun Head(t: String) = Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
@Composable
private fun Parts(g: Game, c: List<Pair<Int, Int>>) = Text(c.joinToString("   ") { (i, n) -> val h = g.sea.port.have(i); (if (h >= n) "✓ " else "") + "${I.name(i)} ${minOf(h, n)}/$n" }, color = if (g.sea.port.can(c)) Good else Bone, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))

/** Everything to do with the deep water: your harbor, what you dive in, what you sail, what you've found and who you've met. */
@Composable
internal fun SeaTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val s = g.sea; val seas = g.world.gen.seas
    if (!seas.any || g.space.active) { Text(if (g.space.active) "There's no sea out here, unless you count the dark." else "There isn't any deep water on this world.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp); return }
    val b = seas.near
    if (b != null) {
        val far = if (b.kind == Basin.WIDE) null else s.shore(b)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(b.name.replaceFirstChar { it.uppercase() }, color = Tide, fontWeight = FontWeight.Bold, fontSize = 19.sp, fontFamily = FontFamily.Serif)
                Text(if (far == null) "It's nearly the whole world." else if (s.near) "You're on it, in it or beside it." else "Its nearest shore is ${sqrt(g.dist2(far[0], far[1], g.mapX, g.mapZ)).toInt()}m ${g.dirName(far[0] - g.mapX, far[1] - g.mapZ)}.", color = Dim, fontSize = 12.sp)
            }
            if (far != null) CardButton("Show me", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.guideTo("the shore of ${b.name}", far[0], far[1]) }; vm.closeMenu() }
        }
    }
    Text("Swim, and you'll reach the reefs. For anything deeper you need something to sit in. Your people build harbors on the best bits of shore; harbors build ships, and rebuild your submersible to go deeper.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
    s.quest()?.let { (t, p) -> Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text("▸ $t", color = Color(0xFFFFD070), fontSize = 14.sp, modifier = Modifier.weight(1f)); if (p != null) CardButton("Guide me", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.guideTo(t.removePrefix("Ring ").substringBefore(','), p[0], p[1]) }; vm.closeMenu() } } }

    // ---- what you dive in
    Head("YOUR SUBMERSIBLE")
    val m = s.sub
    Card {
        Text(if (m.mark == 0) "None yet" else "${m.name.replaceFirstChar { it.uppercase() }}  ·  ${Craft3.kinds[m.k].lowercase()}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
        if (m.mark == 0) { Text("Make the Thimble at a workbench, hold it, aim at the sea and tap Launch. It goes down ${Craft3.deeps[1]}. A harbor will build you one, too.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp); Parts(g, Craft3.costs[1])
            Row(Modifier.padding(top = 5.dp)) { CardButton("Keep this on my list", Warm) { vm.audio.click(); vm.post { it.needs.pin("make|${I.SUB}", 1, "The Thimble") } } } }
        else {
            Text("Goes down ${m.deep}. The deepest you've been is ${g.stat("dived")}.", color = Dim, fontSize = 12.sp)
            if (m.mark < 3) { val c = Craft3.costs[m.mark + 1]; Text("Next: ${Craft3.names[m.mark + 1]}, which goes down ${Craft3.deeps[m.mark + 1]}. It needs a ${Port.forms[s.port.stageFor(m.mark + 1)].lowercase()}, and:", color = Warm, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)); Parts(g, c)
                val at = s.port.docked(g.player.x, g.player.z) || s.port.docked(m.x, m.z) && s.diving
                Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { if (at) CardButton("Talk to the harbor about it", Good) { vm.audio.click(); vm.closeMenu(); vm.post { it.sea.port.refit(it.sea.sub.mark + 1) } }; for ((k, q) in c.withIndex()) if (k == c.size - 1 && !s.port.can(c)) CardButton("Keep this on my list", Warm) { vm.audio.click(); vm.post { z -> for ((i, n) in c) if (z.sea.port.have(i) < n) z.needs.pin("make|$i", n, I.name(i)) } } } }
            if (g.stat("horn") > 0) Row(Modifier.padding(top = 6.dp)) { CardButton(if (m.skin == 1) "Take ${Craft3.names[m.mark]} instead" else "Call the Hearthback instead", Tide) { vm.audio.click(); vm.post { val q = it.sea.sub; if (!it.sea.diving) { q.skin = 1 - q.skin; q.hull = q.hullMax } else it.say("Come up first.") } } }
        }
    }
    Card(Color(0xFFD8A850)) {
        val helm = I.DIVE_HELM; val suit = I.DEEP_SUIT
        Text("Swimming", color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
        Text("As you are, you can hold your breath for ${s.breath.toInt()} seconds and go down ${s.swimDeep}. Use Dive and Jump to go down and up." + (if (g.equip[com.spyderrex.sigilwild.game.Slot.HEAD] != helm) " A Diving Helmet (workbench: 6 iron, 1 pressure glass, 2 leather) lasts ten times as long." else "") + (if (g.equip[com.spyderrex.sigilwild.game.Slot.BODY] != suit) " A Deep Suit with it takes you to 160." else ""), color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
    }

    // ---- harbors
    Head("HARBORS")
    if (s.port.mine.isEmpty()) Text(if (g.hasHome || g.towns.others.isNotEmpty()) "None yet. When your main town is a real town, its people will go down to the shore and start one by themselves. Or you can send them now." else "A harbor needs a town behind it.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
    for (p in s.port.mine) Card(Color(0xFF9AD8F0)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("⚓ ${p.name}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif); Text("  ·  ${p.title.lowercase()}", color = Warm, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text("●".repeat(p.stage) + "○".repeat(4 - p.stage), color = Gold, fontSize = 12.sp) }
        Text((if (p.stage >= 4) "As big as a harbor gets." else s.port.waits(p) ?: "Becoming a ${Port.forms[p.stage + 1].lowercase()}: ${(p.work / Port.need[p.stage] * 100).toInt().coerceIn(0, 99)}% done.") + " ${sqrt(g.dist2(p.cx, p.cz, g.mapX, g.mapZ)).toInt()}m ${g.dirName(p.cx - g.mapX, p.cz - g.mapZ)}.", color = Dim, fontSize = 12.sp)
        Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { CardButton("Show me", Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.guideTo(p.name, p.cx, p.cz) }; vm.closeMenu() }; if (p.stage < s.port.top(p)) CardButton("Finish this step now: ${Port.price[p.stage]} silver", Good) { vm.audio.click(); vm.post { it.sea.port.hurry(p) } } }
    }
    if (s.port.mine.size < 3 && (g.hasHome || g.towns.others.isNotEmpty())) Row(Modifier.padding(top = 4.dp)) { CardButton(if (s.port.mine.isEmpty()) "Send someone to choose a place" else "Start another harbor from ${if (g.hasHome) g.townName() else "here"}", Good) { vm.audio.click(); vm.post { it.sea.port.begin(true) } } }

    // ---- ships
    Head("YOUR SHIP")
    val v = s.ship
    Card(Color(0xFFE8D8A0)) {
        Text(if (v.mark == 0) "None yet" else "${v.name.replaceFirstChar { it.uppercase() }}  ·  ${Ship3.kinds[v.mark].lowercase()}", color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
        if (v.mark > 0) Text(Ship3.about[v.mark] + " Tap Sail on any deep shore and she'll come to you.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp)
        if (v.mark < 3) { val c = Ship3.costs[v.mark + 1]; Text("Next: ${Ship3.names[v.mark + 1]}, ${g.towns.article(Ship3.kinds[v.mark + 1].lowercase())}. It needs a ${Port.forms[s.port.stageFor(v.mark + 1)].lowercase()}, and:", color = Warm, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)); Parts(g, c); Text("Ask the harbormaster.", color = Dim, fontSize = 11.sp) }
    }
    if (!g.worlds.away) {
        val sea = g.works.digs.filter { it.ore.sea && it.known }
        Text(if (sea.isEmpty()) "With a harbor, your people will fish the banks and drill for oil, gas and metal out at sea. It'll all show on the Works page." else "Out at sea: " + sea.joinToString(", ") { "${it.name} (${if (it.stage > 0) it.form.lowercase() else it.ore.title})" } + ". The Works page has them all.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
    }

    // ---- what you've found
    val sp = b?.let { seas.specials(it) } ?: emptyList()
    if (sp.isNotEmpty()) { Head("THE THREE BELLS  ·  ${s.bells} of 3")
        for (q in sp.filter { it.type == SeaSpot.BELL }.sortedBy { it.k }) { val r = g.stat("bell_${g.worlds.id}_${q.k}") > 0; Text((if (r) "✓ " else "· ") + "The ${listOf("Shallow", "Twilight", "Midnight")[q.k]} Bell, ${q.deep} down", color = if (r) Dim else Bone, fontSize = 13.sp, modifier = Modifier.clickable { vm.audio.click(); vm.post { it.guideTo("the bell", q.x + 0.5f, q.z + 0.5f) }; vm.closeMenu() }.padding(vertical = 3.dp)) }
        val c = sp.firstOrNull { it.type == SeaSpot.CITY }; if (c != null) Text(if (c.key in s.known) "✓ The drowned city, ${c.deep} down" else "· Something with lamps, somewhere below fifty", color = if (c.key in s.known) Tide else Dim, fontSize = 13.sp, modifier = Modifier.clickable(enabled = c.key in s.known) { vm.audio.click(); vm.post { it.guideTo("the drowned city", c.x + 0.5f, c.z + 0.5f) }; vm.closeMenu() }.padding(vertical = 3.dp))
        Text("Places found under the water here: ${s.known.size}. In a submersible, tap Sonar to find the next.", color = Dim, fontSize = 12.sp) }

    // ---- who you've met
    val l = s.life.here; Head("WHO LIVES HERE  ·  ${s.life.met} of ${l.size}")
    for (f in l) { val seen = s.life.seen(f); Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).background(if (seen) Color(0xFF000000 or f.a) else Color(0xFF20242A), CircleShape).border(1.dp, if (seen) Color(0xFF000000 or f.b) else Color(0x33FFFFFF), CircleShape), contentAlignment = Alignment.Center) { if (!seen) Text("?", color = Dim, fontSize = 11.sp) else if (f.lit > 0.3f) Box(Modifier.size(7.dp).background(Color(0xFF000000 or f.glow), CircleShape)) }
        Column(Modifier.padding(start = 8.dp)) { Text(if (seen) f.name.trim() + "  ·  ${if (f.len < 1f) "small" else if (f.len < 2f) "a pace long" else "${f.len.toInt()} paces long"}" else "Something, between ${f.from} and ${if (f.to >= 300) "the bottom" else "${f.to}"} down", color = if (seen) Bone else Dim, fontSize = 13.sp, fontWeight = if (seen) FontWeight.Bold else FontWeight.Normal); if (seen) Text(f.about, color = Dim, fontSize = 11.sp, lineHeight = 14.sp) } } }
    Spacer(Modifier.height(14.dp))
}
