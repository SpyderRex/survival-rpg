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
import com.spyderrex.sigilwild.game.Bond
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Kid
import com.spyderrex.sigilwild.game.Love
import com.spyderrex.sigilwild.game.Plan
import com.spyderrex.sigilwild.game.Settlement
import com.spyderrex.sigilwild.game.Shopfront
import com.spyderrex.sigilwild.game.Town
import kotlin.math.max
import kotlin.math.min

private val Rose = Color(0xFFFFA8B8)
private val Leaf = Color(0xFF9AE08A)
private val Sky = Color(0xFF5AE0F0)

@Composable
private fun Title(t: String) { Text(t, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 3.dp)) }

/** Who matters to you: the one you're with, the friends you've made, and the children. */
@Composable
internal fun FamilyTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val l = g.love; val d = l.dear
    Text("➜ " + l.next(), color = Rose, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    if (d != null) BondCard(vm, g, d, true)
    if (l.kids.isNotEmpty() || l.expecting) {
        Title("THE CHILDREN")
        if (l.expecting) Text("Someone is on the way.", color = Rose, fontSize = 13.sp)
        for (k in l.kids) KidRow(vm, g, k)
    }
    for (q0 in l.friends()) { val m = g.together.with(q0.name); if (m.isNotEmpty()) { Title("WHERE YOU AND ${q0.first.uppercase()} HAVE BEEN TOGETHER"); for (q in m.sortedByDescending { it.day }) Text("♥ ${q.title}  ·  day ${q.day}", color = Rose, fontSize = 13.sp, lineHeight = 17.sp) } }
    if (d != null) { if (g.together.with(d.name).isEmpty()) Text("Take ${d.first} with you: Come with me, or Come out with me. On the skimmer, out to sea, up to the stars. The first time you do a thing together is worth stopping for.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp)) }
    val fr = l.friends().filter { it !== d }
    if (fr.isNotEmpty()) { Title("PEOPLE YOU'RE GETTING TO KNOW"); for (b in fr.take(8)) BondCard(vm, g, b, false) }
    val pr = l.prospects()
    if (pr.isNotEmpty()) { Title("PEOPLE YOU MIGHT GET ON WITH")
        for (n in pr) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(n.name, color = Bone, fontSize = 14.sp); Text("  ${n.trade.title.lowercase()}, in ${g.towns.others.firstOrNull { n in it.npcs }?.name ?: g.townName()}", color = Dim, fontSize = 12.sp, modifier = Modifier.weight(1f))
            CardButton("Find ${if (l.she(n)) "her" else "him"}", Sky) { vm.audio.click(); vm.closeMenu(); vm.post { it.love.find(n) } } } }
    Title("WHO YOU'D LIKE TO MEET")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(when (l.taste) { 1 -> "A woman."; 2 -> "A man."; 3 -> "Anyone, if you got on."; 4 -> "It isn't for you."; else -> "You haven't said yet." }, color = Bone, fontSize = 13.sp, modifier = Modifier.weight(1f))
        if (d == null) CardButton(if (l.taste == 0) "Say so now" else "Change", Rose) { vm.audio.click(); vm.closeMenu(); vm.post { it.dialog = it.love.ask(true) } }
    }
    Title("HOW IT GOES")
    val b = d ?: l.friends().firstOrNull(); val s = b?.stage ?: 0; val k = b?.hearts ?: 0
    fun step(done: Boolean, t: String) = (if (done) "✓ " else "○ ") + t
    Text(listOf(step(l.taste in 1..3, "Say who you'd like to meet, just above."), step(b != null, "Somebody comes to town, and says hello. (Or find somebody yourself: anyone single in your towns will do.)"),
        step(s >= 1, "Tap them and choose Sit together, once a day. Give a present once a day: flowers, food, anything they've said they love. At 20 hearts you're friends."),
        step(k >= 45 || s >= 2, "Now you can choose Come out with me. Go somewhere lovely, and stand still a moment."), step(s >= 2, "At 45 hearts, choose Say how you feel."),
        step(s >= 3, "At 80 hearts, give a Promise Ring: make one at a workbench, or buy one at a jeweler's."), step(s >= 4, "Have the wedding at a Shrine in your town."),
        step(g.buildings.any { it.plan == Plan.HOMESTEAD && it.done } || g.towns.others.any { t -> t.buildings.any { it.plan == Plan.HOMESTEAD } }, "Build a Family House. If you'd both like children, talk about it.")).joinToString("\n"), color = Bone, fontSize = 12.sp, lineHeight = 18.sp)
    Text("People close to you have a pink heart over their heads, and a pink dot on the little map. Once a day they'll come looking for you.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
    if (d != null) { Spacer(Modifier.height(10.dp)); CardButton("Part ways with ${d.first}…", Dim) { vm.audio.click(); vm.closeMenu(); vm.post { q -> q.dialog = com.spyderrex.sigilwild.game.Dialog("You and ${d.first}", "Are you sure? There's no way of saying it that won't hurt.", listOf("Yes. It's over between us" to { z: Game -> z.love.part() }, "No. Of course not" to { z: Game -> z.dialog = null }), 0xFFB8A8B0) } } }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun BondCard(vm: GameVM, g: Game, b: Bond, big: Boolean) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val l = g.love; val h = l.heart(b); val she = l.sheIs(b)
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(if (big) Color(0x22FF7A9A) else Color(0x22000000), RoundedCornerShape(10.dp)).border(1.dp, if (big) Color(0x66FF7A9A) else Color(0x33FFFFFF), RoundedCornerShape(10.dp)).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text((if (b.stage >= Love.SWEET) "♥ " else "") + b.name, color = Rose, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = if (big) 18.sp else 15.sp)
                Text("${l.word(b).replaceFirstChar { it.uppercase() }}, ${h.title}", color = Bone, fontSize = 13.sp)
            }
            CardButton("Find ${if (she) "her" else "him"}", Sky) { vm.audio.click(); vm.closeMenu(); vm.post { q -> q.love.find(b) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Box(Modifier.width(240.dp).height(9.dp).background(Color(0x66000000), RoundedCornerShape(5.dp))) { Box(Modifier.fillMaxHeight().fillMaxWidth((b.hearts / 100f).coerceIn(0.02f, 1f)).background(Color(0xFFF07A9A), RoundedCornerShape(5.dp))) }
            Text("  ${b.hearts} of 100", color = Dim, fontSize = 11.sp)
        }
        val know = ArrayList<String>()
        if (b.known and 1 != 0) know += "Loves ${h.loves.joinToString(", ") { I.name(it).lowercase() }}."
        if (b.known and 2 != 0) know += "Would like to be ${com.spyderrex.sigilwild.game.Love.spots[h.spot]}."
        if (b.known and 4 != 0) know += "Dreams of ${l.say(h.dream, b.first, she).removePrefix("to ").let { if (h.dream.startsWith("to ")) "the day ${if (she) "she" else "he"} can $it" else it }}."
        Text(if (know.isEmpty()) "You don't know much about ${if (she) "her" else "him"} yet. Sit together a while." else know.joinToString("\n"), color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 5.dp))
        Text(listOf(if (b.talked == g.day) "✓ talked" else "○ talk", if (b.gifted == g.day) "✓ gave something" else "○ give something", if (b.stage < 1) "" else if (b.walked == g.day) "✓ went out" else "○ go out").filter { it.isNotEmpty() }.joinToString("   ", prefix = "Today:  "), color = Bone, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun KidRow(vm: GameVM, g: Game, k: Kid) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val l = g.love; val s = l.stage(k)
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x44FFC8A0), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(k.first, color = Color(0xFFFFC8A0), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(if (k.grown) "Grown, and ${g.towns.article(k.npc.trade.title.lowercase())}." else "${l.stageName[s].replaceFirstChar { it.uppercase() }}, ${l.many(l.age(k), "day")} old." + (if (k.lessons > 0) " ${l.many(k.lessons, "morning")} at school." else ""), color = Bone, fontSize = 12.sp)
        }
        if (!k.grown && s > 0) Text(if (k.played == g.day) "✓ played today" else "○ play today", color = Dim, fontSize = 12.sp)
        if (!k.grown && s == 0) Text("asleep, for now", color = Dim, fontSize = 12.sp)
    }
}

/** Every shop in every town, what it takes, and what's yours in it. */
@Composable
internal fun BusinessTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val b = g.biz; val towns = listOf<Town?>(null) + g.towns.others.toList(); val all = towns.sumOf { b.of(it).size }
    if (!g.hasHome && g.towns.others.isEmpty()) { Text("You have no town yet.", color = Bone, fontSize = 14.sp); return }
    val stake = towns.sumOf { t -> b.of(t).sumOf { it.stake } }
    Text("$all ${if (all == 1) "shop" else "shops"}" + (if (stake > 0) "  ·  $stake silver of yours in them" else ""), color = Dim, fontSize = 12.sp)
    Text("Build a Shop in any town, and somebody opens a business in it. Half of what it earns goes into the town's stockpile each day. Shops earn more in bigger towns, in towns with a school, and in towns joined by road or rail. Put silver of your own into one and it pays you a share every morning.", color = Bone, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))
    for (t in towns) {
        if (t == null && !g.hasHome) continue
        val pop = t?.pop ?: g.pop(); val lvl = t?.level ?: max(0, Settlement.level(g)); val l = b.of(t); val key = t?.key ?: Game.pack(g.homeX, g.homeY, g.homeZ)
        val school = (t?.buildings ?: g.buildings).any { it.plan == Plan.SCHOOL && it.done }
        Title("${(t?.name ?: g.townName()).uppercase()}  ·  ${Settlement.levels[lvl]} of $pop")
        Text((if (l.isEmpty()) "No shops yet." else "Takes about ${l.sumOf { b.daily(it, pop, lvl) }} silver a day.") + "  " + (if (school) (b.learned[key] ?: 0).let { m -> if (m == 0) "The school opens in the morning. The more it teaches, the more the shops earn." else "The school has taught for ${g.love.many(m, "morning")}: shops earn ${min(40, m)}% more." } else "No school yet."), color = Dim, fontSize = 12.sp)
        for (s in l) ShopRow(vm, g, s, pop, lvl, t == null)
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun ShopRow(vm: GameVM, g: Game, s: Shopfront, pop: Int, lvl: Int, here: Boolean) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val b = g.biz
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, Color(0x44E8D0A0), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(s.title + "  " + "★".repeat(b.grade(s, pop)), color = Color(0xFFE8D0A0), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Sells ${s.firm.goods.joinToString(", ") { I.name(it.first).lowercase() }}.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
            Text("About ${b.daily(s, pop, lvl)} silver a day" + (if (s.stake > 0) "  ·  ${s.stake} of yours in it, about ${max(1, s.stake * b.rate(s, pop) / 100)} back each day (${s.paid} so far)" else ""), color = Bone, fontSize = 12.sp)
        }
        if (here) CardButton(if (s.stake > 0) "Silver…" else "Invest", Leaf) { vm.audio.click(); vm.closeMenu(); vm.post { it.biz.invest(s) {} } }
    }
}
