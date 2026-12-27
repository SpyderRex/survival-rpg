package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Arcana
import com.spyderrex.sigilwild.game.Aspect
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Hud
import com.spyderrex.sigilwild.game.Rune
import com.spyderrex.sigilwild.game.School
import com.spyderrex.sigilwild.game.Sigil
import com.spyderrex.sigilwild.game.Weft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.withTimeoutOrNull

private val Lilac = Color(0xFFD8B0FF)
private val Card = Color(0x26FFFFFF)

/** Every sigil's own mark: its school's shape, and what makes it different from its brothers and sisters. */
internal fun DrawScope.glyph(s: Sigil, col: Color, r: Float, w: Float) {
    val c = center; val st = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun at(x: Float, y: Float) = Offset(c.x + x * r, c.y + y * r)
    fun line(vararg p: Float) { val q = Path(); q.moveTo(at(p[0], p[1]).x, at(p[0], p[1]).y); var i = 2; while (i < p.size) { val o = at(p[i], p[i + 1]); q.lineTo(o.x, o.y); i += 2 }; drawPath(q, col, style = st) }
    fun ring(x: Float, y: Float, k: Float) { drawCircle(col, k * r, at(x, y), style = st) }
    fun dot(x: Float, y: Float) { drawCircle(col, w * 1.05f, at(x, y)) }
    fun arc(x: Float, y: Float, k: Float, a: Float, b: Float) = drawArc(col, a, b, false, Offset(c.x + (x - k) * r, c.y + (y - k) * r), Size(k * 2 * r, k * 2 * r), style = st)
    when (s.school) {
        School.FLAME -> { line(-0.42f, 0.42f, -0.34f, -0.1f, -0.12f, 0.08f, 0f, -0.62f, 0.14f, 0.02f, 0.36f, -0.12f, 0.42f, 0.42f) }
        School.FROST -> for (k in 0..2) { val a = k * PI.toFloat() / 3f + PI.toFloat() / 6f; line(cos(a) * 0.56f, sin(a) * 0.56f, -cos(a) * 0.56f, -sin(a) * 0.56f) }
        School.STORM -> line(0.2f, -0.6f, -0.24f, 0.02f, 0.2f, 0.02f, -0.2f, 0.6f)
        School.STONE -> line(0f, -0.56f, 0.5f, 0f, 0f, 0.56f, -0.5f, 0f, 0f, -0.56f)
        School.LIFE -> { val q = Path(); val a = at(0f, -0.6f); val b = at(0f, 0.6f); val e = at(0.62f, 0f); val f = at(-0.62f, 0f); q.moveTo(a.x, a.y); q.quadraticBezierTo(e.x, e.y, b.x, b.y); q.quadraticBezierTo(f.x, f.y, a.x, a.y); drawPath(q, col, style = st) }
        School.LIGHT -> { ring(0f, 0f, 0.24f); for (k in 0..3) { val a = k * PI.toFloat() / 2f + PI.toFloat() / 4f; line(cos(a) * 0.4f, sin(a) * 0.4f, cos(a) * 0.62f, sin(a) * 0.62f) } }
        School.SHADOW -> { arc(0.04f, 0f, 0.5f, 50f, 260f); arc(0.22f, 0f, 0.36f, 80f, 200f) }
        School.THREAD -> { ring(-0.26f, 0f, 0.26f); ring(0.26f, 0f, 0.26f) }
    }
    when (Sigil.bySchool[s.school]!!.indexOf(s)) { 0 -> {}; 1 -> dot(0f, 0.8f); 2 -> line(-0.34f, 0.76f, 0.34f, 0.76f); 3 -> { dot(-0.74f, 0f); dot(0.74f, 0f) }; 4 -> line(-0.26f, -0.72f, 0f, -0.86f, 0.26f, -0.72f); 5 -> { line(-0.3f, 0.74f, 0f, 0.88f, 0.3f, 0.74f); dot(0f, -0.82f) }; 6 -> { arc(0f, 0f, 0.82f, 200f, 140f) }; 7 -> { arc(0f, 0f, 0.82f, 200f, 140f); arc(0f, 0f, 0.82f, 20f, 140f) }; else -> { ring(0f, 0f, 0.84f); dot(0f, 0f) } }
}

/** A sigil, as a round stone with its mark cut in it. */
@Composable
internal fun SigilStone(s: Sigil, size: Int, known: Boolean, modifier: Modifier = Modifier, bright: Boolean = true) {
    Canvas(modifier.size(size.dp)) {
        val col = Color(s.color); val r = this.size.minDimension / 2f
        if (known) { drawCircle(Brush.radialGradient(listOf(col.copy(red = col.red * 0.55f, green = col.green * 0.55f, blue = col.blue * 0.55f, alpha = if (bright) 1f else 0.5f), Color(0xFF14101C)), center, r * 1.15f), r); drawCircle(col.copy(alpha = if (bright) 0.9f else 0.35f), r * 0.95f, style = Stroke(r * 0.07f)); glyph(s, Color(0xCC000000), r * 0.66f, r * 0.2f); glyph(s, if (bright) Color.White else Color(0x88FFFFFF), r * 0.66f, r * 0.105f) }
        else { drawCircle(Color(0xFF16181F), r); drawCircle(Color(0x33FFFFFF), r * 0.95f, style = Stroke(r * 0.05f)); glyph(s, Color(0x2AFFFFFF), r * 0.62f, r * 0.08f) }
    }
}

@Composable
internal fun SpellPage(vm: GameVM) {
    val g = vm.game ?: return; @Suppress("UNUSED_VARIABLE") val t = vm.tick
    FullPanel("Spellbook", onClose = { vm.closeMenu() }, head = {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) { for ((i, n) in listOf("Sigils", "The Loom", "Runes", "Reactions", "Threadburst").withIndex()) Text(n, color = if (vm.spellTab == i) Gold else Dim, fontWeight = if (vm.spellTab == i) FontWeight.Bold else FontWeight.Normal, fontSize = 15.sp, maxLines = 1, modifier = Modifier.clickable { vm.audio.click(); vm.spellTab = i }.padding(horizontal = 8.dp, vertical = 7.dp)) }
    }) {
        when (vm.spellTab) { 0 -> SigilsTab(vm, g); 1 -> LoomTab(vm, g); 2 -> RunesTab(vm, g); 3 -> WeavesTab(vm, g); else -> BurstTab(vm, g) }
    }
}

@Composable
private fun SigilsTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val a = g.arcana
    val pick = vm.spellPick ?: (if (g.spell >= 0) Sigil.all[g.spell] else Sigil.KINDLE)
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(end = 6.dp)) {
            for (sc in School.entries) Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(58.dp)) { Text(sc.title, color = Color(sc.color), fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold); Text("${Sigil.bySchool[sc]!!.count { a.knows(it) }} of 9", color = Dim, fontSize = 10.sp, lineHeight = 12.sp) }
                for (s in Sigil.bySchool[sc]!!) { val on = s == pick; val k = a.slots.indexOf(s.ordinal)
                    Box(Modifier.weight(1f).height(39.dp).clickable { vm.audio.click(); vm.spellPick = s }, contentAlignment = Alignment.Center) {
                        SigilStone(s, 36, a.knows(s)); if (on) Canvas(Modifier.size(39.dp)) { drawCircle(Gold, size.minDimension / 2f - 2f, style = Stroke(4f)) }
                        if (k >= 0) Text("${k + 1}", color = Color.Black, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.TopEnd).background(Lilac, CircleShape).size(13.dp))
                        if (a.rank(s) > 1) Text("${a.rank(s)}", color = Color.White, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.BottomEnd).background(Color(0xEE000000), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp)) } }
            }
            Text("${a.known} of 72. The number at the top of a stone is the button it's on; the one at the bottom is its rank.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 5.dp, bottom = 8.dp))
        }
        Column(Modifier.width(312.dp).fillMaxHeight().background(Color(0x33000000), RoundedCornerShape(10.dp)).border(1.dp, Color(pick.color).copy(alpha = 0.4f), RoundedCornerShape(10.dp)).verticalScroll(rememberScrollState()).padding(10.dp)) { Detail(vm, g, pick) }
    }
}

@Composable
private fun Detail(vm: GameVM, g: Game, s: Sigil) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val a = g.arcana; val known = a.knows(s); val col = Color(s.color)
    Row(verticalAlignment = Alignment.CenterVertically) { SigilStone(s, 50, known); Spacer(Modifier.width(10.dp)); Column { Text(s.title, color = col, fontSize = 19.sp, lineHeight = 22.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold); Text("${s.spell}  ·  ${s.school.title}  ·  ${"★".repeat(s.tier)}", color = Dim, fontSize = 12.sp, lineHeight = 15.sp) } }
    Text(s.desc, color = Bone, fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
    if (s.has('H') || s.school == School.LIFE) Text("${s.school.title}: ${s.school.says}", color = Color(s.school.color), fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
    if (!known) { Text("NOT YOURS YET", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)); Text(s.where.hint, color = Bone, fontSize = 14.sp, lineHeight = 18.sp); return }
    Text("${a.price(s).toInt()} will. Ready again in ${"%.1f".format(s.cooldown).removeSuffix(".0")} ${if (s.cooldown == 1f) "second" else "seconds"}.", color = Color(0xFFC8A8F0), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
    val rk = a.rank(s); val need = Arcana.need(rk)
    if (rk < Arcana.TOP) { Text("Rank $rk. ${need - a.used[s.ordinal]} more casts to rank ${rk + 1}.", color = Bone, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)); Box(Modifier.padding(top = 3.dp).fillMaxWidth().height(4.dp).background(Color(0x33FFFFFF), RoundedCornerShape(2.dp))) { Box(Modifier.fillMaxHeight().fillMaxWidth((a.used[s.ordinal].toFloat() / need).coerceIn(0f, 1f)).background(col, RoundedCornerShape(2.dp))) } } else Text("Rank $rk: as good as it gets.", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
    Text("PUT IT ON A BUTTON", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 9.dp, bottom = 3.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until Arcana.SLOTS) { val o = a.slots[i]; val mine = o == s.ordinal
            Column(Modifier.weight(1f).background(if (mine) Color(0x55A060FF) else Card, RoundedCornerShape(6.dp)).border(if (mine) 2.dp else 1.dp, if (mine) Lilac else Color(0x22FFFFFF), RoundedCornerShape(6.dp)).clickable { vm.audio.click(); vm.post { it.arcana.place(s, i) } }.padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (o >= 0) SigilStone(Sigil.all[o], 26, true) else Box(Modifier.size(26.dp)); Text(if (i == 0) "Cast" else if (i < 3) "Side" else "Wheel", color = if (mine) Color.White else Dim, fontSize = 9.sp, lineHeight = 11.sp) } }
    }
    Text("RUNES", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 9.dp)); val h = a.holes(s); val l = Rune.entries.filter { it.fits(s) }
    Text(if (h == 0) "At rank 2 there'll be a place in it for a rune." else "${a.inset(s).size} of $h set." + (if (h < 3) " Another place at rank ${if (h == 1) 5 else 8}." else ""), color = Dim, fontSize = 12.sp, lineHeight = 15.sp)
    for (q in l) { val on = q in a.inset(s); val has = a.has(q); if (!has) continue
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).background(if (on) Color(q.color).copy(alpha = 0.25f) else Card, RoundedCornerShape(7.dp)).border(if (on) 2.dp else 1.dp, if (on) Color(q.color) else Color(0x18FFFFFF), RoundedCornerShape(7.dp)).clickable { vm.post { it.arcana.fit(s, q) } }.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Text(q.icon, color = Color(q.color), fontSize = 17.sp, lineHeight = 20.sp, modifier = Modifier.width(26.dp)); Column(Modifier.weight(1f)) { Text(q.title, color = Bone, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold); Text(q.desc, color = Dim, fontSize = 11.sp, lineHeight = 14.sp) }; if (on) Text("SET", color = Color(q.color), fontSize = 11.sp, fontWeight = FontWeight.Bold) } }
    val un = l.count { !a.has(it) }; if (un > 0) Text("$un more would fit it, when you find ${if (un == 1) "it" else "them"}.", color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun LoomTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val a = g.arcana; var sc by remember { mutableStateOf(School.FLAME) }
    var i by remember { mutableIntStateOf(0) }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(end = 8.dp)) {
            Text("${a.threads - a.spent} of your ${a.threads} threads are loose.", color = Lilac, fontFamily = FontFamily.Serif, fontSize = 16.sp); Text("One for every sigil you learn, and more as your sigils and you get better. You can untie them whenever you like.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
            for (q in School.entries) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(q.title, color = Color(q.color), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(54.dp))
                for (k in 0..4) { val on = a.node(q, k); val can = a.can(q, k); val sel = q == sc && k == i
                    if (k > 0) Box(Modifier.width(5.dp).height(2.dp).background(if (on) Color(q.color) else Color(0x33FFFFFF)))
                    Box(Modifier.weight(1f).height(33.dp).background(if (on) Color(q.color).copy(alpha = 0.38f) else Color(0x22000000), RoundedCornerShape(7.dp)).border(if (sel) 2.dp else 1.dp, if (sel) Gold else if (on) Color(q.color) else if (can) Color(0x88FFFFFF) else Color(0x18FFFFFF), RoundedCornerShape(7.dp)).clickable { vm.audio.click(); sc = q; i = k }.padding(horizontal = 3.dp), contentAlignment = Alignment.Center) { Text(q.nodes[k].first, color = if (on) Color.White else if (can) Bone else Color(0xFF7A7A84), fontSize = 10.sp, lineHeight = 11.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) } } }
            Spacer(Modifier.height(10.dp))
        }
        Column(Modifier.width(236.dp).fillMaxHeight().background(Color(0x33000000), RoundedCornerShape(10.dp)).border(1.dp, Color(sc.color).copy(alpha = 0.4f), RoundedCornerShape(10.dp)).verticalScroll(rememberScrollState()).padding(12.dp)) {
            val (n, d) = sc.nodes[i]; val on = a.node(sc, i); Text(sc.title.uppercase(), color = Color(sc.color), fontSize = 12.sp); Text(n, color = Bone, fontSize = 19.sp, lineHeight = 23.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold); Text(d, color = Bone, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 6.dp))
            val c = School.COST[i]; val w = if (c == 1) "1 thread" else "$c threads"
            if (on) { Text("Tied in.", color = Color(sc.color), fontSize = 13.sp); Spacer(Modifier.height(6.dp)); CardButton("Untie it", Dim) { vm.post { it.arcana.tie(sc, i) } }; if (i < 4 && a.node(sc, i + 1)) Text("What's tied after it comes loose too.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 5.dp)) }
            else if (a.can(sc, i)) CardButton("Tie it in: $w", Color(sc.color)) { vm.post { it.arcana.tie(sc, i) } } else Text(if (i > 0 && !a.node(sc, i - 1)) "Tie in ${sc.nodes[i - 1].first} first." else "It takes $w.", color = Dim, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun RunesTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val a = g.arcana
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("A rune changes how a spell behaves. Tap a sigil of rank 2 or better on the first page, and set one in it. Once you've found a rune, you can use it in as many sigils as you like.", color = Bone, fontSize = 13.sp, lineHeight = 17.sp); Text("They turn up in the cracks of altars, under guardians, in the Deep, at the bottom of the sea, and round the necks of champions. The Riddlemaster has a few.", color = Dim, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp, bottom = 6.dp))
        for (r in Rune.entries.chunked(2)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (q in r) { val has = a.has(q); val n = Sigil.all.count { q in a.inset(it) }
            Row(Modifier.weight(1f).background(if (has) Color(q.color).copy(alpha = 0.14f) else Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, if (has) Color(q.color).copy(alpha = 0.6f) else Color(0x18FFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Text(if (has) q.icon else "?", color = if (has) Color(q.color) else Dim, fontSize = 22.sp, modifier = Modifier.width(34.dp)); Column(Modifier.weight(1f)) { Text(if (has) q.title else "Not found yet", color = if (has) Bone else Dim, fontSize = 14.sp, fontWeight = FontWeight.Bold); if (has) Text(q.desc + (if (n > 0) " Set in $n ${if (n == 1) "sigil" else "sigils"}." else ""), color = Dim, fontSize = 12.sp, lineHeight = 15.sp) } } } }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun WeavesTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val found = Weft.entries.count { g.stat("weave_${it.name}") > 0 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Every spell leaves something behind it. Hit the same foe with another kind within a few seconds, and the two of them react. You've found $found of ${Weft.entries.size}.", color = Bone, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 5.dp))
        for (r in Weft.entries.chunked(2)) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (q in r) { val has = g.stat("weave_${q.name}") > 0
            Column(Modifier.weight(1f).background(if (has) Color(q.color).copy(alpha = 0.14f) else Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, if (has) Color(q.color).copy(alpha = 0.6f) else Color(0x18FFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp)) { Text(if (has) q.title else "Try this", color = if (has) Color(q.color) else Dim, fontSize = 14.sp, fontWeight = FontWeight.Bold); Text(q.how + ".", color = Bone, fontSize = 12.sp, lineHeight = 15.sp); if (has) Text(q.desc, color = Dim, fontSize = 12.sp, lineHeight = 15.sp) } } }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BurstTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Fighting fills the gauge (${g.burst.gauge.toInt()}% now). When it's full, tap the glowing button. Choose what answers:", color = Bone, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 5.dp))
        for (a in Aspect.entries) { val has = g.burst.known(a); val on = g.burst.chosen == a
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (on) Color(0x55E8C46A) else Color(0x22000000), RoundedCornerShape(8.dp)).border(if (on) 2.dp else 1.dp, if (on) Gold else Color(0x18FFFFFF), RoundedCornerShape(8.dp)).clickable(enabled = has) { vm.audio.click(); vm.post { it.burst.chosen = a } }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).background(if (has) Color(a.color) else Color(0xFF333333), CircleShape), contentAlignment = Alignment.Center) { Text(if (has) (if (on) "✓" else "✦") else "?", color = Color.Black, fontWeight = FontWeight.Bold) }; Spacer(Modifier.width(10.dp))
                Column { Text(if (has) "${a.title}: ${a.move}" else a.title, color = if (has) Bone else Dim, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(if (has) a.desc else a.how, color = Dim, fontSize = 12.sp, lineHeight = 15.sp) } } }
    }
}

/** A spell under your thumb. The big one: tap to cast, press and hold for the wheel. */
@Composable
internal fun SpellButton(vm: GameVM, g: Game, i: Int, s: Sigil, ready: Float, size: Int, will: Int) {
    var down by remember { mutableStateOf(false) }
    val can = g.arcana.price(s) <= will + 0.5f
    Box(Modifier.size(size.dp).pointerInput(i) { detectTapGestures(onPress = {
        down = true
        if (i > 0) { g.input.taps.add("cast$i"); tryAwaitRelease() }
        else { val up = withTimeoutOrNull(300) { tryAwaitRelease() }; if (up == null) { vm.openWheel(); tryAwaitRelease() } else if (up) g.input.taps.add("cast") }
        down = false }) }, contentAlignment = Alignment.Center) {
        SigilStone(s, if (down) size - 5 else size, true, bright = can)
        if (ready < 1f) Canvas(Modifier.fillMaxSize()) { drawArc(Color(0xB4000000), -90f, 360f * (1f - ready), true) }
        Text(s.title, color = Color.White, fontSize = if (i == 0) 11.sp else 9.sp, lineHeight = if (i == 0) 12.sp else 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.BottomCenter).offset(y = 3.dp).background(Color(0xAA000000), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp))
    }
}

/** Eight spells in a ring. The world waits while you choose. */
@Composable
internal fun SpellWheel(vm: GameVM, g: Game, h: Hud) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val a = g.arcana
    Box(Modifier.fillMaxSize().background(Color(0x99060810)).pointerInput(Unit) { detectTapGestures { vm.closeWheel() } }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(330.dp).background(Brush.radialGradient(listOf(Color(0xCC1A1428), Color(0x331A1428), Color.Transparent)), CircleShape))
        for (i in 0 until Arcana.SLOTS) { val an = (-90f + i * 45f) * PI.toFloat() / 180f; val k = a.slots[i]; val x = (cos(an) * 124f).dp; val y = (sin(an) * 118f).dp
            if (k < 0) Box(Modifier.offset(x, y).size(50.dp).border(1.dp, Color(0x33FFFFFF), CircleShape).clickable { vm.audio.click(); vm.closeWheel(); vm.spellTab = 0; vm.openMenu(Menu.SPELLS) }, contentAlignment = Alignment.Center) { Text("+", color = Dim, fontSize = 20.sp) }
            else { val s = Sigil.all[k]; Column(Modifier.offset(x, y).clickable { vm.audio.click(); vm.post { it.arcana.place(s, 0) }; vm.closeWheel() }, horizontalAlignment = Alignment.CenterHorizontally) { Box(contentAlignment = Alignment.Center) { SigilStone(s, if (i == 0) 62 else 54, true, bright = a.price(s) <= h.mana + 0.5f); if (a.ready(s) < 1f) Canvas(Modifier.size((if (i == 0) 62 else 54).dp)) { drawArc(Color(0xB4000000), -90f, 360f * (1f - a.ready(s)), true) } }; Text(s.spell, color = if (i == 0) Lilac else Bone, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = Modifier.background(Color(0xAA000000), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp)) } } }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${h.mana} will", color = Color(0xFFC8A8F0), fontSize = 13.sp); Spacer(Modifier.height(5.dp)); CardButton("Spellbook", Gold) { vm.audio.click(); vm.closeWheel(); vm.openMenu(Menu.SPELLS) } }
    }
}

/** What magic has hold of you, and for how much longer. */
@Composable
internal fun Boons(h: Hud) {
    if (h.boons.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { for (r in h.boons.take(9).chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for ((n, s, c) in r) Text(if (s > 0) "$n ${if (s >= 90) "${(s + 30) / 60}m" else "$s"}" else n, color = Color(c), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Color(0xAA0E1118), RoundedCornerShape(7.dp)).border(1.dp, Color(c).copy(alpha = 0.45f), RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 3.dp)) } }
}
