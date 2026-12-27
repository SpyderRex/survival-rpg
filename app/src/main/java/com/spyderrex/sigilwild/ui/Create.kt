package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Calling
import com.spyderrex.sigilwild.game.Hero
import com.spyderrex.sigilwild.game.Looks

private fun c(l: Long) = Color(0xFF000000 or l)

/** Choose who you are: a name, a body, a face, and a calling. */
@Composable
fun CreateScreen(vm: GameVM) {
    val h = vm.pendingHero
    var ver by remember { mutableIntStateOf(0) }     // bump to redraw after a change
    fun set(f: Hero.() -> Unit) { h.f(); ver++ }
    var name by remember { mutableStateOf(h.name) }
    @Suppress("UNUSED_EXPRESSION") ver
    Row(Modifier.fillMaxSize().background(Color(0xFF07090C)).padding(16.dp)) {
        // preview
        Column(Modifier.width(220.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (vm.lookOnly) "YOUR LOOK" else if (vm.createForExisting) "WHO ARE YOU?" else "A NEW WANDERER", color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 3.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.width(200.dp).weight(1f).background(Color(0xFF12161B), RoundedCornerShape(10.dp)).border(1.dp, c(h.calling.accent).copy(alpha = 0.5f), RoundedCornerShape(10.dp))) {
                val v = ver
                Canvas(Modifier.fillMaxSize()) { if (v >= 0) drawHero(h) }
            }
            Spacer(Modifier.height(8.dp))
            Text(h.calling.title, color = c(h.calling.accent), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(h.calling.tagline, color = Dim, fontStyle = FontStyle.Italic, fontSize = 12.sp, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!vm.createForExisting) Text("Back", color = Bone, fontSize = 15.sp, modifier = Modifier.clickable { vm.audio.click(); vm.screen = Screen.TITLE }.padding(horizontal = 14.dp, vertical = 12.dp))
                Button(onClick = { h.name = name.trim().ifEmpty { "Wanderer" }.take(18); vm.finishCreate() }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text(if (vm.createForExisting) "This is me" else "Begin", fontSize = 17.sp)
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
            if (vm.createForExisting && !vm.lookOnly) Text("Your world is older than this choice. Pick how you look and your calling: its starting gear will be waiting in your pack.", color = Bone, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            OutlinedTextField(value = name, onValueChange = { name = it.take(18) }, label = { Text("Name") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Bone, unfocusedTextColor = Bone, focusedBorderColor = Gold, unfocusedBorderColor = Dim, focusedLabelColor = Gold, unfocusedLabelColor = Dim),
                modifier = Modifier.width(260.dp))
            if (!vm.lookOnly) Label("CALLING")
            if (!vm.lookOnly) for (cl in Calling.entries) {
                val sel = h.calling == cl
                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(if (sel) c(cl.cloak).copy(alpha = 0.55f) else Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                    .border(1.dp, if (sel) c(cl.accent) else Color.Transparent, RoundedCornerShape(8.dp)).clickable { set { calling = cl } }.padding(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(c(cl.accent), CircleShape))
                        Text("  ${cl.title}", color = if (sel) c(cl.accent) else Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("  ·  ${cl.tagline}", color = Dim, fontSize = 11.sp, maxLines = 1)
                    }
                    if (sel) {
                        Text(cl.desc, color = Bone, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))
                        for (p in cl.perks) Text("• $p", color = c(cl.accent), fontSize = 12.sp)
                    }
                }
            }
            Label("BODY")
            Chips(Looks.bodies, h.body) { i -> set { body = i } }
            Label("SKIN")
            Swatches(Looks.skins, Looks.skinNames, h.skin) { i -> set { skin = i } }
            Label("HAIR")
            Chips(Looks.hairs, h.hair) { i -> set { hair = i } }
            Swatches(Looks.hairColors, Looks.hairColorNames, h.hairColor) { i -> set { hairColor = i } }
            Label("EYES")
            Swatches(Looks.eyes, Looks.eyeNames, h.eye) { i -> set { eye = i } }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable private fun Label(t: String) = Text(t, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))

@Composable
private fun Chips(names: List<String>, sel: Int, pick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((i, n) in names.withIndex()) Text(n, color = if (i == sel) Color.Black else Bone, fontSize = 13.sp,
            modifier = Modifier.background(if (i == sel) Gold else Color(0x33FFFFFF), RoundedCornerShape(14.dp)).clickable { pick(i) }.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

@Composable
private fun Swatches(cols: List<Long>, names: List<String>, sel: Int, pick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for ((i, col) in cols.withIndex()) Box(Modifier.size(if (i == sel) 34.dp else 28.dp).background(c(col), CircleShape).border(if (i == sel) 3.dp else 1.dp, if (i == sel) Gold else Color(0x55FFFFFF), CircleShape).clickable { pick(i) })
        Text(names.getOrElse(sel) { "" }, color = Dim, fontSize = 12.sp)
    }
}

/** A simple front view of the hero, in the same colors and shapes the game draws. */
private fun DrawScope.drawHero(h: Hero) {
    val u = size.height / 2.3f           // pixels per game unit (the hero is ~2 units tall)
    val cx = size.width / 2f; val base = size.height - 14f
    fun r(x: Float, y: Float, hw: Float, hh: Float, col: Long, a: Float = 1f) = drawRoundRect(c(col).copy(alpha = a), Offset(cx + (x - hw) * u, base - (y + hh) * u), Size(hw * 2 * u, hh * 2 * u), CornerRadius(hw * u * 0.35f))
    val cl = h.calling
    val skin = Looks.skins[h.skin]; val hair = Looks.hairColors[h.hairColor]
    val shZ = when (h.body) { 1 -> 0.2f; 2 -> 0.29f; 3 -> 0.19f; else -> 0.24f }
    val legZ = when (h.body) { 1, 3 -> 0.1f; 2 -> 0.14f; else -> 0.12f }
    val limbW = when (h.body) { 2 -> 0.115f; 1, 3 -> 0.085f; else -> 0.1f }
    val hipZ = when (h.body) { 1 -> 0.25f; 2 -> 0.28f; 3 -> 0.2f; else -> 0.25f }
    // cloak behind
    r(0f, 1.02f, shZ + 0.06f, 0.44f, cl.cloak)
    if (h.hair == 1) r(0f, 1.42f, 0.23f, 0.24f, hair)
    if (h.hair == 2) r(0.16f, 1.1f, 0.04f, 0.28f, hair)
    // legs and boots
    r(-legZ, 0.4f, limbW, 0.39f, 0x2A2420L); r(legZ, 0.4f, limbW, 0.39f, 0x2A2420L)
    r(-legZ, 0.06f, 0.11f, 0.06f, 0x2A2018L); r(legZ, 0.06f, 0.11f, 0.06f, 0x2A2018L)
    // body, belt, arms
    r(0f, 1.1f, shZ, 0.32f, cl.tunic)
    if (h.body == 1) r(0f, 1.22f, shZ * 0.75f, 0.07f, cl.tunic or 0x101010L)
    r(0f, 0.84f, hipZ, 0.05f, cl.accent)
    r(-shZ - 0.09f, 1.05f, limbW * 0.8f, 0.33f, cl.tunic); r(shZ + 0.09f, 1.05f, limbW * 0.8f, 0.33f, cl.tunic)
    r(-shZ - 0.09f, 0.7f, limbW * 0.75f, 0.06f, skin); r(shZ + 0.09f, 0.7f, limbW * 0.75f, 0.06f, skin)
    // head and face
    r(0f, 1.62f, 0.19f, 0.19f, skin)
    val eye = if (cl == Calling.EMBERSAGE) 0xFFA040L else Looks.eyes[h.eye]
    r(-0.07f, 1.66f, 0.03f, 0.03f, eye); r(0.07f, 1.66f, 0.03f, 0.03f, eye)
    when (h.hair) {
        0 -> r(0f, 1.79f, 0.2f, 0.05f, hair)
        1 -> { r(0f, 1.79f, 0.205f, 0.05f, hair); r(-0.2f, 1.6f, 0.03f, 0.17f, hair); r(0.2f, 1.6f, 0.03f, 0.17f, hair) }
        2 -> r(0f, 1.79f, 0.2f, 0.05f, hair)
        3 -> { r(0f, 1.79f, 0.2f, 0.04f, hair); r(0f, 1.92f, 0.07f, 0.07f, hair) }
        4 -> {}
        else -> { r(0f, 1.81f, 0.22f, 0.07f, hair); for (k in 0 until 4) r(-0.15f + k * 0.1f, 1.9f, 0.04f, 0.06f, hair) }
    }
    // a mark of the calling
    when (cl) {
        Calling.THORNWARDEN -> { r(-shZ - 0.02f, 1.44f, 0.08f, 0.05f, 0x4A7A2AL); r(shZ + 0.02f, 1.44f, 0.08f, 0.05f, 0x4A7A2AL) }
        Calling.EMBERSAGE -> r(-0.32f, 1.95f, 0.04f, 0.04f, 0xFFA040L)
        Calling.THREADRUNNER -> r(0f, 1.3f, shZ + 0.01f, 0.02f, 0x6AD0C8L)
        Calling.HEARTHWRIGHT -> r(shZ - 0.04f, 1.0f, 0.06f, 0.08f, 0x8A6438L)
        Calling.BONECHANTER -> r(-shZ - 0.02f, 1.45f, 0.09f, 0.06f, 0xE0D8C0L)
        Calling.TIDECALLER -> r(shZ + 0.02f, 1.44f, 0.08f, 0.05f, 0x6AE0E0L)
    }
}
