package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.Society
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Peoples
import com.spyderrex.sigilwild.game.Settlement
import com.spyderrex.sigilwild.game.WorldNote

private val Warm = Color(0xFF9AE08A)
private val Cold = Color(0xFFFF8A7A)
private val Path = Color(0xFF5AE0F0)

/** The peoples of other worlds: how far along they are, how they feel about you, and what each world still needs doing. */
@Composable
internal fun PeoplesTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val pp = g.peoples; val known = pp.known()
    // the world underfoot
    g.worlds.planet?.let { p -> if (pp.errands.on(p)) {
        Text("${p.name.uppercase()}: ${p.goal.title.uppercase()}", color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        val o = g.worlds.objective(); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (o == null) "✓ Done. ${pp.errands.after(p)}" else o.first, color = if (o == null) Warm else Bone, fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
            o?.second?.let { q -> CardButton("Show me", Path) { vm.audio.click(); val nm = o.first.substringBefore(" ("); vm.post { it.guideTo(nm, q[0], q[1]) }; vm.closeMenu() } }
        }
    } }
    if (known.isEmpty()) Text("Nobody yet. Some of the worlds out there have people on them, and no two are alike: some still sit around a fire and could do with a lesson or two, some were sailing between the stars before you had a door, and some would like your world as well as their own.\n\nLand on a world with a city, walk in, and talk to anyone.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 6.dp))
    else { Head("THE PEOPLES YOU KNOW"); if (!pp.embassies) Text("Build an Embassy in one of your towns, and you can speak with all of them from there.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp) }
    for ((p, n) in known) PeopleCard(vm, g, p, n)
    if (pp.arts.isNotEmpty()) { Head("WHAT YOU'VE BEEN TAUGHT"); for (a in pp.arts.sortedBy { it.ordinal }) Text("✦ ${a.title}: ${a.desc}", color = Bone, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp)) }
    // what every world you've stood on wanted, and whether it's had it
    val seen = g.worlds.notes.values.filter { it.id != 0L && !Cosmos.isDeck(it.id) }.sortedBy { it.firstDay }.mapNotNull { q -> Cosmos.planet(g.homeSeed, q.id)?.let { it to q } }
    if (seen.isNotEmpty()) { Head("THE WORLDS, AND WHAT THEY NEED")
        for ((p, n) in seen) { val old = p.goal == com.spyderrex.sigilwild.engine.Goal.STONES || n.v[Peoples.STONES] == 1; val done = if (old) n.healed else pp.errands.over(p)
            Text((if (done) "✓ " else "· ") + "${p.name}: ${if (old) "wake the three obelisks, and then its Heart" else p.goal.title}" + (if (done || old) "" else ". ${pp.errands.gist(p)}") + (if (n.level >= 0) "  Your town there: ${n.colony}, a ${Settlement.levels[n.level.coerceAtLeast(0)].lowercase()} of ${n.pop}." else ""), color = if (done) Dim else Bone, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp)) } }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Head(t: String) { Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)) }

@Composable
private fun Gauge(v: Int, wide: Int = 130) {
    Row(Modifier.width(wide.dp).height(7.dp).background(Color(0x66000000), RoundedCornerShape(4.dp)), verticalAlignment = Alignment.CenterVertically) {
        val h = wide / 2f; val k = h * kotlin.math.abs(v).coerceAtMost(100) / 100f
        if (v < 0) { Spacer(Modifier.width((h - k).dp)); Box(Modifier.width(k.dp).fillMaxHeight().background(Cold, RoundedCornerShape(4.dp))) } else { Spacer(Modifier.width(h.dp)); Box(Modifier.width(k.dp).fillMaxHeight().background(Warm, RoundedCornerShape(4.dp))) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleCard(vm: GameVM, g: Game, p: Planet, n: WorldNote) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val pp = g.peoples; val s = p.soc ?: return; val c = Color(0xFF000000 or s.color); val war = n.v[Peoples.WAR] > 0; val here = g.worlds.id == p.id && !g.space.active; val e = pp.era(p); val m = n.v[Peoples.MOOD]; val mine = n.v[Peoples.JOINED] > 0
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(if (war) Color(0x33802020) else Color(0x22000000), RoundedCornerShape(10.dp)).border(1.dp, c.copy(alpha = 0.7f), RoundedCornerShape(10.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(14.dp).background(Color(0xFF000000 or s.race.skin), RoundedCornerShape(7.dp)))
            Column(Modifier.weight(1f)) {
                Text(pp.cap(s.name), color = Bone, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Serif)
                Text("${s.race.folk} of ${p.name}  ·  ${s.city}" + (if (here) "  ·  you're here" else ""), color = Dim, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) { Text(pp.word(p).replaceFirstChar { it.uppercase() }, color = if (war || m <= -15) Cold else if (mine || m >= 15) Warm else Bone, fontSize = 13.sp, fontWeight = FontWeight.Bold); if (!mine) Gauge(m) }
        }
        // how far along the ladder they are
        Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) { for (k in 0..6) Box(Modifier.padding(end = 3.dp).size(width = 22.dp, height = 6.dp).background(if (k <= e) Color(0xFFE8C46A) else Color(0x44FFFFFF), RoundedCornerShape(3.dp))); Text("  " + Society.ERAS[e], color = Color(0xFFE8C46A), fontSize = 12.sp) }
        val said = ArrayList<String>()
        if (war) { val f = Integer.bitCount(n.v[Peoples.FORTS]); if (p.goal == com.spyderrex.sigilwild.engine.Goal.WAR) said += "You hold $f of their 3 forts."; said += if (n.v[Peoples.FLEET] > 0 && n.v[Peoples.FLEET] + 8 > g.day) "Their fleet is beaten." else "Their fleet hangs over ${p.name}." }
        if (n.v[Peoples.TRADE] > 0 && !war) said += "Every day: " + pp.goods(p).joinToString(", ") { "${it.second} ${I.name(it.first).lowercase()}" } + "."
        if (n.v[Peoples.ALLY] > 0) said += "They'll fight beside you, on the ground and in space."
        if (e < 6 && pp.ahead() > e && !war) said += "You could teach them ${Peoples.LESSONS[e].title.lowercase()}."
        if (e >= 5 && !pp.knows(s.art)) said += "They know the secret of ${s.art.title.lowercase()}."
        if (said.isNotEmpty()) Text(said.joinToString(" "), color = Bone, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
        FlowRow(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (here) p.site(Planet.CITY)?.let { q -> CardButton("Show me", Path) { vm.audio.click(); vm.post { it.guideTo(s.city, q.x + 0.5f, q.z + 0.5f) }; vm.closeMenu() } }
            if (war) CardButton("Make peace: ${pp.peacePrice(p)} silver", Warm) { vm.audio.click(); vm.post { it.peoples.peace(p) } }
            else if (pp.embassies) CardButton("Speak with them", Gold) { vm.audio.click(); vm.closeMenu(); vm.post { it.peoples.audience(p) } }
        }
        if (!war && !mine && n.v[Peoples.ALLY] == 0) Text(if (n.v[Peoples.TRADE] == 0 && m < 10) "They'd trade with you at 10. They're at $m. Gifts, lessons and help all count." else if (m < 50) "They'd be your allies at 50. They're at $m." else if (n.v[Peoples.TRADE] == 0) "They'd trade with you, and stand with you. Go and ask." else "They'd stand with you. Go and ask.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 3.dp))
    }
}
