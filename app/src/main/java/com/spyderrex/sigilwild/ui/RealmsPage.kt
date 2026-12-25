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
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Realm
import kotlin.math.sqrt

private val Friend = Color(0xFF9AE08A)
private val Foe = Color(0xFFFF8A7A)
private val Way = Color(0xFF5AE0F0)

/** The other powers of the land, how they feel about you, and the Great Beasts. */
@Composable
internal fun RealmsTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val w = g.realms
    if (g.worlds.away) { Text("The realms are at home, on your own world. They'll keep.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp); return }
    Text("${w.soldiers()} soldiers of yours  ·  strength ${w.mine()}", color = Dim, fontSize = 12.sp)
    w.coming?.let { Text("⚔ $it", color = Foe, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (w.called) Text("The banners are called: ${w.muster()} fighters will come wherever you make a stand, until tomorrow night.", color = Gold, fontSize = 13.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
        else { Text("Call the banners, and your soldiers and your friends' fight beside you in the next big battle. ${w.muster()} would come.", color = Bone, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f)); if (w.muster() > 0) CardButton("Call the banners", Gold) { vm.audio.click(); vm.post { it.realms.call() } } }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (w.peril) "Others may start wars with you, if they come to dislike you enough." else "Nobody will start a war with you. You can still start one.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f))
        CardButton(if (w.peril) "Wars: on" else "Wars: off", if (w.peril) Foe else Friend) { vm.audio.click(); val on = !w.peril; vm.post { it.realms.peril = on } }
    }

    Cap("THE REALMS")
    val met = w.all.filter { it.met }
    if (met.isEmpty()) Text("There are other powers in the land, each with a capital, a ruler and soldiers. When your home is a town, one will send word. Or you may walk into a capital first.", color = Bone, fontSize = 13.sp, lineHeight = 17.sp)
    for (q in met) RealmCard(vm, g, q)
    val unmet = w.all.size - met.size
    if (met.isNotEmpty() && unmet > 0) Text("$unmet more ${if (unmet == 1) "is" else "are"} out there, and will send word in time.", color = Dim, fontSize = 12.sp)

    Cap("THE GREAT BEASTS")
    val known = w.beasts.filter { it.known }
    if (known.isEmpty()) Text("Old, and very large, and asleep. None of them stirs unless somebody goes to it. Shepherds bring word of where they lie.", color = Bone, fontSize = 13.sp, lineHeight = 17.sp)
    for (b in known) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x55FFC070), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val up = b.back <= g.day; val d = sqrt(g.dist2(b.x.toFloat(), b.z.toFloat(), g.player.x, g.player.z)).toInt()
        Column(Modifier.weight(1f)) {
            Text(b.name + (if (b.fallen > 0) "  ·  beaten ${if (b.fallen == 1) "once" else "${b.fallen} times"}" else ""), color = Color(0xFFFFC070), fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
            Text(b.about, color = Bone, fontSize = 12.sp, lineHeight = 15.sp)
            Text(if (up) "Asleep ${d}m ${g.dirName(b.x - g.player.x, b.z - g.player.z)}  ·  bring about ${b.need} fighters" else if (b.fallen > 0) "Gone. Another will come in ${b.back - g.day} ${if (b.back - g.day == 1) "day" else "days"}." else "Stirring. Try again tomorrow.", color = if (up) Gold else Dim, fontSize = 12.sp)
        }
        if (up) { Spacer(Modifier.width(8.dp)); CardButton("Show me", Way) { vm.audio.click(); vm.post { it.guideTo(b.name, b.x + 0.5f, b.z + 0.5f) }; vm.closeMenu() } }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Cap(t: String) { Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)) }

/** A bar with zero in the middle: friends to the right, enemies to the left. */
@Composable
private fun Mood(v: Int, wide: Int = 150) {
    Row(Modifier.width(wide.dp).height(7.dp).background(Color(0x66000000), RoundedCornerShape(4.dp)), verticalAlignment = Alignment.CenterVertically) {
        val h = wide / 2f; val k = h * kotlin.math.abs(v).coerceAtMost(100) / 100f
        if (v < 0) { Spacer(Modifier.width((h - k).dp)); Box(Modifier.width(k.dp).fillMaxHeight().background(Foe, RoundedCornerShape(4.dp))) } else { Spacer(Modifier.width(h.dp)); Box(Modifier.width(k.dp).fillMaxHeight().background(Friend, RoundedCornerShape(4.dp))) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealmCard(vm: GameVM, g: Game, q: Realm) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val w = g.realms; val c = Color(0xFF000000 or q.color); val d = sqrt(g.dist2(q.x.toFloat(), q.z.toFloat(), g.player.x, g.player.z)).toInt()
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(if (q.war) Color(0x33802020) else Color(0x22000000), RoundedCornerShape(10.dp)).border(1.dp, c.copy(alpha = 0.7f), RoundedCornerShape(10.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(14.dp).background(c, RoundedCornerShape(3.dp)))
            Column(Modifier.weight(1f)) {
                Text(q.name, color = Bone, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Serif)
                Text("${q.ruler}  ·  ${q.seat}, ${d}m ${g.dirName(q.x - g.player.x, q.z - g.player.z)}", color = Dim, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) { Text(q.word.replaceFirstChar { it.uppercase() }, color = if (q.war || q.mood <= -15) Foe else if (q.joined || q.mood >= 15) Friend else Bone, fontSize = 13.sp, fontWeight = FontWeight.Bold); if (!q.joined) Mood(q.mood) }
        }
        if (q.joined) return@Column
        Text(if (q.war) "About ${q.might / 4} soldiers. The war is ${when { q.score >= 100 -> "won"; q.score > 30 -> "going well"; q.score > -10 -> "even"; q.score > -50 -> "going badly"; else -> "going very badly" }}." else "About ${q.might / 4} soldiers. " + (if (q.trade) "You trade with them. " else "") + (if (q.ally) "They'll fight beside you." else ""), color = Bone, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        FlowRow(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CardButton("Show me", Way) { vm.audio.click(); vm.post { it.guideTo(q.seat, q.x + 0.5f, q.z + 0.5f) }; vm.closeMenu() }
            if (q.war) {
                if (q.score >= 100) CardButton("Name your terms", Gold) { vm.audio.click(); vm.closeMenu(); vm.post { it.realms.settleUp(q) } }
                else { if (w.soldiers() >= 4 && g.stat("sent") != g.day) CardButton("Send the army", Foe) { vm.audio.click(); vm.post { it.realms.send(q) } }
                    val p = w.price(q); CardButton(if (p == 0) "Make peace" else "Make peace: $p silver", Friend) { vm.audio.click(); vm.post { it.realms.peace(q) } } }
            } else {
                if (q.gift != g.day) CardButton("Send a gift: 100 silver", Gold) { vm.audio.click(); vm.post { it.realms.gift(q) } }
                if (!q.trade && q.mood >= 10) CardButton("Trade with them", Friend) { vm.audio.click(); vm.post { it.realms.trade(q) } }
                if (!q.ally && q.mood >= 55) CardButton("Become allies", Friend) { vm.audio.click(); vm.post { it.realms.ally(q) } }
                CardButton("Declare war…", Foe) { vm.audio.click(); vm.closeMenu(); vm.post { it.realms.askWar(q) } }
            }
        }
        if (!q.war && !q.ally) Text(if (q.mood < 10) "They'd trade with you at 10. They're at ${q.mood}. They're fond of ${I.name(q.likes).lowercase()}: bring some to ${q.seat}." else if (q.mood < 55) "They'd be your allies at 55. They're at ${q.mood}. Gifts, trade, and beating Great Beasts all help." else "", color = Dim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 3.dp))
    }
}
