package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Hud

/** A few lines of something longer. If any of it doesn't fit, it says so, and a tap on the card shows the rest. */
@Composable
internal fun Clipped(text: String, size: Int, lines: Int, modifier: Modifier = Modifier) {
    var cut by remember(text, lines) { mutableStateOf(false) }
    Column(modifier) {
        Text(text, color = Bone, fontSize = size.sp, maxLines = lines, overflow = TextOverflow.Ellipsis, onTextLayout = { if (it.hasVisualOverflow != cut) cut = it.hasVisualOverflow })
        if (cut) Text("Tap to read it all", color = Color(0xFF5AE0F0), fontSize = 9.sp, lineHeight = 11.sp)
    }
}

/** One of the small cards beside your stats, opened out: every word of it, with its buttons. The game goes on behind it. */
@Composable
internal fun Unfolded(vm: GameVM, h: Hud, which: String, modifier: Modifier) {
    val st = if (vm.guideOn) h.guide else null; val o = h.objective
    val title = when (which) { "quest" -> h.quest; "goal" -> o?.title; else -> h.camp }
    // whatever it was about is finished with
    if (title == null) { LaunchedEffect(which) { vm.unfolded = null }; return }
    val tint = when (which) { "quest" -> Gold; "goal" -> Color(0xFFC89BFF); else -> Color(0xFFFFB070) }
    Column(modifier.padding(start = 8.dp, top = 8.dp).width(430.dp).pointerInput(Unit) { detectTapGestures { } }.background(Color(0xF4121519), RoundedCornerShape(12.dp)).border(1.dp, tint.copy(alpha = 0.7f), RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = tint, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, modifier = Modifier.weight(1f))
            Text("✕", color = Bone, fontSize = 18.sp, modifier = Modifier.clickable { vm.audio.click(); vm.unfolded = null }.padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Column(Modifier.padding(top = 4.dp).heightIn(max = 190.dp).verticalScroll(rememberScrollState())) {
            when (which) {
                "quest" -> { h.questGoal?.let { Text(it, color = Bone, fontSize = 14.sp, lineHeight = 19.sp) }; h.questPointer?.let { Text(it, color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp)) } }
                "goal" -> for (s in o!!.steps) Text((if (s.done) "✓ " else if (s === o.now) "➜ " else "· ") + s.text, color = if (s.done) Color(0xFF9AE08A) else if (s === o.now) Bone else Dim, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = if (s === o.now) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(vertical = 2.dp))
                else -> st?.let { Text(it.text, color = Bone, fontSize = 14.sp, lineHeight = 19.sp) } ?: Text("The Journal has more about this.", color = Dim, fontSize = 13.sp)
            }
        }
        Row(Modifier.padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (which == "camp") st?.button?.let { b -> CardButton(b, Color(0xFF5AE0F0)) { vm.audio.click(); vm.unfolded = null; vm.post { it.doGuide(st) } } }
            if (which != "goal") CardButton("Open the Journal", tint) { vm.audio.click(); vm.unfolded = null; vm.journalTab = if (which == "quest") 0 else if (vm.game?.campCurrent() == null) 9 else 2; vm.openMenu(Menu.JOURNAL) }
            CardButton("Close", Color(0xFFB8B0A0)) { vm.audio.click(); vm.unfolded = null }
        }
    }
}
