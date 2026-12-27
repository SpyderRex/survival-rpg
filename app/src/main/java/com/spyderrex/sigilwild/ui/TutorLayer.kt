package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Tutor
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Spark = Color(0xFFFFD27A)

/** Where things are on the screen right now, so that Glim can point at them. */
internal object Marks {
    private class Held(val who: Any, val at: Rect)
    private val held = HashMap<String, Held>()
    fun put(key: String, who: Any, r: Rect) { held[key] = Held(who, r) }
    fun drop(key: String, who: Any) { if (held[key]?.who === who) held.remove(key) }
    fun at(key: String): Rect? = (held[key]?.at ?: if (key == "map") Covers.at["map"] else null)?.takeIf { it.width > 2f && it.height > 2f }
}
/** Something Glim might want to show you. */
internal fun Modifier.mark(key: String): Modifier = if (key.isEmpty()) this else composed {
    val me = remember { Any() }
    DisposableEffect(key) { onDispose { Marks.drop(key, me) } }
    Modifier.onGloballyPositioned { Marks.put(key, me, it.boundsInRoot()) }
}

/** The lesson: a card that says what to do, a ring of light round the thing to do it with, and an arrow when it's behind you. */
@Composable
internal fun TutorLayer(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val live = vm.tick
    val g = vm.game ?: return; val u = g.tutor; if (!u.on || vm.bare || vm.hud?.loading != false || vm.screen != Screen.PLAY) return
    val c = u.card ?: return; val play = vm.menu == Menu.NONE && !vm.chestOpen && vm.dialog == null && vm.reading == null && vm.board == null
    if (vm.reading != null || vm.board != null) return
    if (c.praise == null) Pointer(vm, g, c)
    Box(Modifier.fillMaxSize()) {
        if (play) LessonCard(vm, u, c, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 8.dp, top = 88.dp).width(304.dp), true)
        else if (vm.dialog != null) LessonCard(vm, u, c, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp).widthIn(max = 520.dp), false)
        else LessonCard(vm, u, c, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 6.dp).widthIn(max = 560.dp), false)
    }
}

@Composable
private fun LessonCard(vm: GameVM, u: Tutor, c: Tutor.Card, modifier: Modifier, wide: Boolean) {
    val done = c.praise != null
    Column(modifier.background(Color(0xF0141820), RoundedCornerShape(12.dp)).border(1.5.dp, if (done) Color(0xFF7AE07A) else Spark, RoundedCornerShape(12.dp)).padding(horizontal = 11.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (done) "✓ " else "✦ ", color = if (done) Color(0xFF7AE07A) else Spark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(c.title, color = if (done) Color(0xFF9AE89A) else Spark, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (c.view.of > 0) Text("  ${c.view.got} / ${c.view.of}", color = Bone, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (wide) Spacer(Modifier.weight(1f)) else Spacer(Modifier.width(14.dp))
            Text("${c.n} of ${c.of}", color = Dim, fontSize = 11.sp)
            Text("Skip", color = Bone, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp).background(Color(0x33FFFFFF), RoundedCornerShape(7.dp)).clickable { vm.audio.click(); vm.post { it.tutor.skip() } }.padding(horizontal = 9.dp, vertical = 5.dp))
            Text("End", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(start = 5.dp).background(Color(0x22FFFFFF), RoundedCornerShape(7.dp)).clickable { vm.audio.click(); vm.post { it.tutor.stop() } }.padding(horizontal = 9.dp, vertical = 5.dp))
        }
        Text(c.praise ?: c.view.text, color = Color(0xFFF4EEE0), fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

/** Rings, arrows, and a ghost of a thumb. None of it takes a touch: they all go through to what's underneath. */
@Composable
private fun Pointer(vm: GameVM, g: Game, c: Tutor.Card) {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(g) { while (true) withFrameNanos { frame = it } }
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD } }
    val play = vm.menu == Menu.NONE && !vm.chestOpen && vm.dialog == null
    Canvas(Modifier.fillMaxSize()) {
        val t = frame / 1e9f; val s = c.view.spot
        if (s != null) {
            val key = if (s.startsWith("quick:")) { val id = s.substringAfter(':').toInt(); val i = (0..7).firstOrNull { g.inv.ids[it] == id && g.inv.counts[it] > 0 }; if (vm.quickOpen && i != null) "q$i" else "quick" } else s.substringBefore('=')
            when (key) {
                "look" -> if (play) {
                    // a thumb, sliding across the open part of the screen
                    val k = (t * 0.55f) % 1f; val x = size.width * (0.44f + 0.2f * (if (k < 0.8f) k / 0.8f else 1f)); val y = size.height * 0.56f; val a = if (k < 0.12f) k / 0.12f else if (k > 0.8f) (1f - k) / 0.2f else 1f
                    drawLine(Spark.copy(alpha = 0.35f * a), Offset(size.width * 0.44f, y), Offset(x, y), 6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round); thumb(x, y, a)
                }
                "stick" -> Marks.at("stick")?.let { r -> ring(r, t, true); val a = t * 1.1f; val go = 0.5f + 0.5f * sin(a); thumb(r.center.x, r.center.y - r.height * 0.32f * go, 0.9f) }
                "use" -> if (vm.hud?.useLabel == s.substringAfter('=')) Marks.at(key)?.let { r -> ring(r, t, true); chevron(r, t) }
                else -> Marks.at(key)?.let { r -> val round = key in setOf("strike", "jump", "dodge", "hand"); ring(r, t, round); chevron(r, t) }
            }
        }
        // it's behind you
        if (play) g.tutor.off()?.let { d ->
            val left = d < 0f; val x = if (left) size.width * 0.30f else size.width * 0.70f; val y = size.height * 0.6f; val b = (if (left) -1f else 1f) * (6.dp.toPx() * (0.5f + 0.5f * sin(t * 6f))); val w = 17.dp.toPx()
            val p = Path().apply { moveTo(x + b + (if (left) -w else w), y); lineTo(x + b, y - w * 0.8f); lineTo(x + b, y + w * 0.8f); close() }; drawPath(p, Color(0xAA000000), style = Stroke(5f)); drawPath(p, Spark)
            paint.textSize = 12.dp.toPx(); val nc = drawContext.canvas.nativeCanvas; val say = "${c.view.label ?: "Glim"}: ${if (abs(d) > 2.2f) "behind you" else "this way"}"
            paint.color = 0xCC000000.toInt(); nc.drawText(say, x + 2f, y + w * 1.9f + 2f, paint); paint.color = 0xFFFFE6B0.toInt(); nc.drawText(say, x, y + w * 1.9f, paint)
        }
    }
}
private fun DrawScope.ring(r: Rect, t: Float, round: Boolean) {
    val k = (t * 0.9f) % 1f; val g0 = 3.dp.toPx(); val g1 = g0 + 15.dp.toPx() * k; val beat = 0.72f + 0.28f * sin(t * 6f)
    for ((grow, a, w) in listOf(Triple(g0, beat, 3.5.dp.toPx()), Triple(g1, (1f - k) * 0.75f, 2.5.dp.toPx()))) {
        val tl = Offset(r.left - grow, r.top - grow); val sz = Size(r.width + grow * 2, r.height + grow * 2); val cr = if (round) CornerRadius(sz.width / 2, sz.height / 2) else CornerRadius(11.dp.toPx() + grow * 0.6f)
        drawRoundRect(Color(0x66000000).copy(alpha = 0.4f * a), tl, sz, cr, style = Stroke(w + 3f)); drawRoundRect(Spark.copy(alpha = a), tl, sz, cr, style = Stroke(w)) }
}
/** A little arrow bobbing over it, or under it when there's no room above. */
private fun DrawScope.chevron(r: Rect, t: Float) {
    val up = r.top < 60.dp.toPx(); val b = 5.dp.toPx() * abs(sin(t * 4f)); val x = r.center.x; val w = 10.dp.toPx(); val y = if (up) r.bottom + 9.dp.toPx() + b else r.top - 9.dp.toPx() - b; val h = if (up) w * 1.15f else -w * 1.15f
    val p = Path().apply { moveTo(x, y); lineTo(x - w, y + h); lineTo(x + w, y + h); close() }; drawPath(p, Color(0xAA000000), style = Stroke(5f)); drawPath(p, Spark)
}
private fun DrawScope.thumb(x: Float, y: Float, a: Float) { val r = 19.dp.toPx(); drawCircle(Color.White.copy(alpha = 0.28f * a), r, Offset(x, y)); drawCircle(Color.White.copy(alpha = 0.85f * a), r, Offset(x, y), style = Stroke(2.5.dp.toPx())); drawCircle(Color.White.copy(alpha = 0.5f * a), r * 0.45f, Offset(x, y)) }

/** The lessons, in Settings: go on, start over, or stop. */
@Composable
internal fun LessonSettings(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val live = vm.tick
    val g = vm.game ?: return; val u = g.tutor
    Text("Lessons", color = Bone); Text(if (u.on) "Glim is showing you how it all works: lesson ${u.step + 1} of ${u.count}." else "A small light called Glim goes with you, and shows you how it all works as you play.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
    Row(Modifier.padding(top = 5.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (u.on) { CardButton("Skip this one", Gold) { vm.audio.click(); vm.post { it.tutor.skip() } }; CardButton("End the lessons", Color(0xFFB0A890)) { vm.audio.click(); vm.post { it.tutor.stop() } } }
        else { if (u.left) CardButton("Go on with them", Gold) { vm.audio.click(); vm.post { it.tutor.resume() }; vm.closeMenu() }
            CardButton(if (u.left || u.state == Tutor.DONE) "Start from the beginning" else "Show me", if (u.left) Color(0xFFB0A890) else Gold) { vm.audio.click(); vm.post { it.tutor.start() }; vm.closeMenu() } }
    }
}
