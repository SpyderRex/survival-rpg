package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Board
import com.spyderrex.sigilwild.game.Tile
import kotlinx.coroutines.delay

/** A puzzle, filling the screen: the board on the left, what it wants on the right. */
@Composable
internal fun PuzzleOverlay(vm: GameVM, b: Board) {
    val g = vm.game ?: return
    var beat by remember(b) { mutableIntStateOf(0) }
    // some puzzles move by themselves, and the world outside is standing still
    LaunchedEffect(b) { while (true) { delay(40); vm.post { it.wits.board?.tick(0.04f) }; beat = b.stamp } }
    val gold = Color(0xFFE8C46A); val bone = Color(0xFFE8DCC0); val dim = Color(0xFF9A98A4)
    Row(Modifier.fillMaxSize().background(Color(0xF4101420)).blockTouches().padding(horizontal = 14.dp, vertical = 10.dp)) {
        @Suppress("UNUSED_VARIABLE") val now = beat
        val pads = b.pads()
        BoxWithConstraints(Modifier.weight(1.35f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            val cell = min((maxWidth - 8.dp) / b.w, (maxHeight - 8.dp) / b.h).let { if (it > 92.dp) 92.dp else it }
            Column { for (y in 0 until b.h) Row { for (x in 0 until b.w) Cell(b.tile(y * b.w + x), cell) { vm.post { it.wits.tap(y * b.w + x) } } } }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.title, color = gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 21.sp, modifier = Modifier.weight(1f))
                Text("✕", color = bone, fontSize = 18.sp, modifier = Modifier.background(Color(0x33FFFFFF), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); vm.post { it.wits.close() } }.padding(horizontal = 13.dp, vertical = 5.dp))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (b.how.isNotEmpty()) Text(b.how, color = bone, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
                Text(b.status(), color = if (b.solved) Color(0xFF9AE08A) else gold, fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                if (b.solved) Text("Solved!", color = Color(0xFF9AE08A), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(top = 6.dp))
                if (b.lost) Text("Not this time. ${b.answer()}", color = Color(0xFFFF9A8A), fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
            }
            if (pads.isNotEmpty() && !b.solved && !b.lost) { for ((r, line) in pads.withIndex().chunked(5).withIndex()) Row(Modifier.padding(top = if (r == 0) 0.dp else 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { for ((i, p) in line) {
                Text(p.text, color = if (p.on) Color(0xFF14100C) else Color(0x66FFFFFF), fontWeight = FontWeight.Bold, fontSize = if (p.text.length > 2) 14.sp else 19.sp, textAlign = TextAlign.Center, maxLines = 1,
                    modifier = Modifier.background(if (p.on) Color(p.color) else Color(0x22FFFFFF), RoundedCornerShape(9.dp)).clickable(enabled = p.on) { vm.post { it.wits.press(i) } }.widthIn(min = 28.dp).padding(horizontal = 10.dp, vertical = 9.dp)) } } }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!b.solved && !b.lost) { val c = g.wits.hintCost; SmallButton(if (c == 0) "Hint" else "Hint · $c silver", false) { vm.post { it.wits.hint() } }; SmallButton("New one", false) { vm.audio.click(); vm.post { it.wits.again() } } }
                else { SmallButton(if (b.solved) "Another" else "Try another", !b.solved) { vm.audio.click(); vm.post { it.wits.again() } }; SmallButton("Done", b.solved) { vm.audio.click(); vm.post { it.wits.close() } } }
            }
        }
    }
}

@Composable
private fun Cell(t: Tile, s: Dp, onTap: () -> Unit) {
    val shape = RoundedCornerShape(s * 0.14f)
    Box(Modifier.size(s).padding(s * 0.035f).background(Color(t.color), shape).then(if (t.glow) Modifier.border(2.dp, Color(t.ink).copy(alpha = 0.9f), shape) else Modifier.border(1.dp, Color(0x22FFFFFF), shape)).clickable { onTap() }, contentAlignment = Alignment.Center) {
        if (t.pipe != 0) Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height / 2); val w = size.width * 0.2f; val ink = Color(t.ink)
            val ends = listOf(Offset(c.x, 0f), Offset(size.width, c.y), Offset(c.x, size.height), Offset(0f, c.y))
            if (t.glow) for (d in 0..3) if (t.pipe and (1 shl d) != 0) drawLine(ink.copy(alpha = 0.25f), c, ends[d], w * 1.9f, StrokeCap.Round)
            for (d in 0..3) if (t.pipe and (1 shl d) != 0) drawLine(ink, c, ends[d], w)
            drawCircle(ink, if (Integer.bitCount(t.pipe) == 1) w * 1.15f else w * 0.5f, c); if (Integer.bitCount(t.pipe) == 1) drawCircle(Color(t.color), w * 0.55f, c)
        }
        if (t.text.isNotEmpty()) Text(t.text, color = Color(t.ink), fontWeight = FontWeight.Bold, fontSize = (s.value * (if (t.text.length > 3) 0.2f else if (t.text.length > 2) 0.3f else 0.42f)).sp, textAlign = TextAlign.Center, maxLines = 1)
    }
}
