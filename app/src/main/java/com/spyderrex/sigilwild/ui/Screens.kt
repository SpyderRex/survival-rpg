package com.spyderrex.sigilwild.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Sanctum
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Hud
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Inventory
import com.spyderrex.sigilwild.game.Kind
import com.spyderrex.sigilwild.game.Lore
import com.spyderrex.sigilwild.game.Recipes
import com.spyderrex.sigilwild.game.Sigil
import com.spyderrex.sigilwild.gl.GameView
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

val Ink = Color(0xFF07090C)
val Panel = Color(0xF0121519)
val Panel2 = Color(0xFF1E2329)
val Glass = Color(0x99000000)
val Bone = Color(0xFFE8E2D4)
val Dim = Color(0xFF8C8A84)
val Gold = Color(0xFFE8C46A)
val Violet = Color(0xFFC89BFF)
val Aether = Color(0xFF7AE0FF)

@Composable
fun SigilTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, onPrimary = Color.Black, background = Ink, surface = Panel, onSurface = Bone, secondary = Aether), content = content)
}

private fun Modifier.blockTouches(): Modifier = this.clickable(interactionSource = MutableInteractionSource(), indication = null) {}

@Composable
fun App(vm: GameVM) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var view by remember { mutableStateOf<GameView?>(null) }
    DisposableEffect(lifecycle, view) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) { Lifecycle.Event.ON_PAUSE -> view?.onPause(); Lifecycle.Event.ON_RESUME -> view?.onResume(); else -> {} }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    Box(Modifier.fillMaxSize().background(Ink)) {
        AndroidView(factory = { ctx -> GameView(ctx, { vm.game }, vm.settings).also { view = it } }, modifier = Modifier.fillMaxSize())
        when (vm.screen) {
            Screen.TITLE -> TitleScreen(vm)
            Screen.INTRO -> IntroScreen(vm)
            Screen.PLAY -> PlayLayer(vm)
        }
        when (vm.menu) {
            Menu.PACK -> PackMenu(vm)
            Menu.SPELLS -> SpellMenu(vm)
            Menu.JOURNAL -> JournalMenu(vm)
            Menu.MAP -> MapMenu(vm)
            Menu.SETTINGS -> SettingsMenu(vm)
            Menu.HELP -> HelpMenu(vm)
            Menu.NONE -> {}
        }
        if (vm.chestOpen) ChestOverlay(vm)
        vm.reading?.let { ReadingOverlay(vm, it) }
        vm.crashReport?.let { CrashCard(vm, it) }
        vm.toast?.let { msg ->
            LaunchedEffect(msg) { delay(2500); vm.toast = null }
            Box(Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.BottomCenter) {
                Text(msg, color = Bone, modifier = Modifier.background(Panel2, RoundedCornerShape(8.dp)).padding(12.dp))
            }
        }
        if (vm.loading) Box(Modifier.fillMaxSize().background(Color(0xDD000000)).blockTouches(), contentAlignment = Alignment.Center) {
            Text("The Loom weaves a world...", color = Dim, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp)
        }
    }
}

// ===================================================================== title / intro
@Composable
private fun TitleScreen(vm: GameVM) {
    Row(Modifier.fillMaxSize().background(Color(0xFF07090C)).padding(32.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("SIGILWILD", color = Gold, fontSize = 52.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 8.sp)
            Text("an endless world, unwoven", color = Bone, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp)
            Spacer(Modifier.height(12.dp))
            Text("Survive the nights. Build. Descend into the labyrinths, solve the Weavers' puzzles, and take back the nine Sigils.", color = Dim, fontSize = 14.sp, modifier = Modifier.width(420.dp))
        }
        Column(Modifier.width(260.dp)) {
            val m = Modifier.fillMaxWidth().height(50.dp)
            if (vm.hasSave) { Button(onClick = { vm.continueGame() }, modifier = m) { Text("Continue", fontSize = 17.sp) }; Spacer(Modifier.height(10.dp)) }
            Button(onClick = { vm.newGame() }, modifier = m, colors = ButtonDefaults.buttonColors(containerColor = Panel2, contentColor = Bone)) { Text(if (vm.hasSave) "New world" else "Begin", fontSize = 17.sp) }
            if (vm.hasSave) Text("A new world replaces your saved one.", color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { vm.openMenu(Menu.HELP) }, modifier = m) { Text("How to play", color = Bone) }
        }
    }
}

@Composable
private fun IntroScreen(vm: GameVM) {
    val pages = Lore.intro
    Column(Modifier.fillMaxSize().background(Color(0xF0000000)).blockTouches().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Text(pages[vm.introPage.coerceIn(0, pages.size - 1)], color = Bone, fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 28.sp, textAlign = TextAlign.Center, modifier = Modifier.width(560.dp))
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${vm.introPage + 1} / ${pages.size}", color = Dim)
            Button(onClick = { vm.nextIntro(pages.size) }) { Text(if (vm.introPage < pages.size - 1) "Next" else "Wake") }
        }
    }
}

// ===================================================================== play
@Composable
private fun PlayLayer(vm: GameVM) {
    val g = vm.game ?: return
    val hud = vm.hud ?: return
    Box(Modifier.fillMaxSize()) {
        // look pad: drag anywhere that isn't a control
        Box(Modifier.fillMaxSize().pointerInput(g) {
            detectDragGestures { change, amount -> change.consume(); g.input.look(amount.x, amount.y) }
        })
        if (hud.loading) {
            Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) { Text("The land is being woven around you...", color = Dim, fontFamily = FontFamily.Serif) }
            return@Box
        }
        Crosshair(hud)
        Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) {
            Bars(hud, Modifier)
            QuestTracker(vm, hud)
        }
        TopInfo(hud, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp))
        TopButtons(vm, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(6.dp))
        Messages(hud, Modifier.align(Alignment.BottomStart).padding(start = 190.dp, bottom = 70.dp))
        Stick(g, Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 26.dp, bottom = 22.dp).size(150.dp))
        Hotbar(vm, g, hud, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 6.dp))
        ActionButtons(vm, g, hud, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 14.dp))
        if (hud.dead) Box(Modifier.fillMaxSize().background(Color(0x88000000)).blockTouches(), contentAlignment = Alignment.Center) {
            Text("The thread pulls you back...", color = Bone, fontFamily = FontFamily.Serif, fontSize = 24.sp, fontStyle = FontStyle.Italic)
        }
    }
}

@Composable
private fun BoxScope.Crosshair(h: Hud) {
    Canvas(Modifier.align(Alignment.Center).size(36.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        val col = Color(0xCCFFFFFF)
        drawLine(col, c - Offset(7f, 0f), c + Offset(7f, 0f), 2.5f); drawLine(col, c - Offset(0f, 7f), c + Offset(0f, 7f), 2.5f)
        if (h.mining > 0f) drawArc(Gold, -90f, 360f * h.mining, false, topLeft = Offset(4f, 4f), size = Size(size.width - 8f, size.height - 8f), style = Stroke(4f))
    }
    if (h.target.isNotEmpty()) Text(h.target, color = Bone, fontSize = 12.sp, modifier = Modifier.align(Alignment.Center).offset(y = 30.dp).background(Glass, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
}

@Composable
private fun Bar(label: String, v: Float, max: Float, col: Color, w: Int = 120) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Bone, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(44.dp))
        Box(Modifier.width(w.dp).height(8.dp).background(Color(0x55000000), RoundedCornerShape(4.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((v / max).coerceIn(0f, 1f)).background(col, RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
private fun Bars(h: Hud, modifier: Modifier) {
    Column(modifier.background(Glass, RoundedCornerShape(8.dp)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Bar("LIFE", h.hp.toFloat(), h.maxHp.toFloat(), Color(0xFFD9473F))
        Bar("FOOD", h.hunger.toFloat(), 100f, Color(0xFFE09A3A))
        Bar("WATER", h.thirst.toFloat(), 100f, Color(0xFF4A9AE0))
        Bar("WARM", h.warmth.toFloat(), 100f, if (h.warmth < 30) Color(0xFF9AD8FF) else Color(0xFFF0D070))
        Bar("WILL", h.mana.toFloat(), h.maxMana.toFloat(), Violet)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("LV ${h.level}", color = Gold, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(44.dp))
            Box(Modifier.width(120.dp).height(3.dp).background(Color(0x55000000))) { Box(Modifier.fillMaxHeight().fillMaxWidth(h.xpFrac.coerceIn(0f, 1f)).background(Gold)) }
        }
        if (h.underwater) Text("AIR " + "●".repeat((h.air * 1.0f).toInt().coerceIn(0, 10)), color = Aether, fontSize = 10.sp)
    }
}

@Composable
private fun QuestTracker(vm: GameVM, h: Hud) {
    val q = h.quest ?: return
    Column(Modifier.padding(top = 6.dp).width(220.dp).background(Glass, RoundedCornerShape(8.dp)).border(1.dp, Color(0x33E8C46A), RoundedCornerShape(8.dp)).clickable { vm.openMenu(Menu.JOURNAL) }.padding(8.dp)) {
        Text(q, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        h.questGoal?.let { Text(it, color = Bone, fontSize = 11.sp, lineHeight = 14.sp) }
        h.questPointer?.let { Text("◆ $it", color = Violet, fontSize = 11.sp) }
        if (h.tasks.isNotEmpty()) Text("${h.tasks.size} Hearth task${if (h.tasks.size > 1) "s" else ""} today", color = Dim, fontSize = 10.sp)
    }
}

@Composable
private fun TopInfo(h: Hud, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${h.place}  ·  ${h.timeText}", color = Bone, fontSize = 12.sp, fontFamily = FontFamily.Serif, modifier = Modifier.background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
        (h.sight ?: h.chart)?.let { Text(it, color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp).background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) }
    }
}

@Composable
private fun TopButtons(vm: GameVM, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((label, m) in listOf("Craft" to Menu.PACK, "Spells" to Menu.SPELLS, "Quests" to Menu.JOURNAL, "Map" to Menu.MAP, "☰" to Menu.SETTINGS)) {
            Text(label, color = Bone, fontSize = 13.sp, modifier = Modifier.background(Glass, RoundedCornerShape(8.dp)).border(1.dp, Color(0x44E8C46A), RoundedCornerShape(8.dp)).clickable { vm.openMenu(m) }.padding(horizontal = 10.dp, vertical = 7.dp))
        }
    }
}

@Composable
private fun Messages(h: Hud, modifier: Modifier) {
    Column(modifier.width(300.dp)) {
        for (m in h.messages.takeLast(4)) Text(m, color = Bone, fontSize = 12.sp, fontFamily = FontFamily.Serif, lineHeight = 15.sp, modifier = Modifier.padding(vertical = 1.dp).background(Color(0x66000000), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/** Analog thumb stick. */
@Composable
private fun Stick(g: Game, modifier: Modifier) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.pointerInput(g) {
        val r = size.width / 2f
        awaitEachGesture {
            val down = awaitFirstDown(); down.consume()
            fun upd(p: Offset) {
                var v = p - Offset(r, r); val l = v.getDistance(); if (l > r) v = v * (r / l)
                knob = v; g.input.moveX = v.x / r; g.input.moveY = -v.y / r
            }
            upd(down.position)
            while (true) {
                val ev = awaitPointerEvent()
                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) break
                c.consume(); upd(c.position)
            }
            knob = Offset.Zero; g.input.moveX = 0f; g.input.moveY = 0f
        }
    }) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.width / 2f; val c = Offset(r, r)
            drawCircle(Color(0x55000000), r, c)
            drawCircle(Color(0x55E8C46A), r, c, style = Stroke(2.dp.toPx()))
            drawCircle(Color(0xAA2A2E36), r * 0.4f, c + knob)
            drawCircle(Color(0xAAE8C46A), r * 0.4f, c + knob, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun HoldButton(label: String, size: Int, color: Color, modifier: Modifier = Modifier, onDown: () -> Unit, onUp: () -> Unit = {}) {
    var pressed by remember { mutableStateOf(false) }
    Box(modifier.size(size.dp).background(if (pressed) color.copy(alpha = 0.85f) else color.copy(alpha = 0.45f), CircleShape).border(2.dp, Color(0x88FFFFFF), CircleShape)
        .pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; onDown(); tryAwaitRelease(); pressed = false; onUp() }) },
        contentAlignment = Alignment.Center) { Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

@Composable
private fun ActionButtons(vm: GameVM, g: Game, h: Hud, modifier: Modifier) {
    Box(modifier.size(250.dp, 210.dp)) {
        HoldButton("Strike\nMine", 92, Color(0xFF8A3A2A), Modifier.align(Alignment.BottomEnd), onDown = { g.input.attack = true }, onUp = { g.input.attack = false })
        HoldButton("Jump", 66, Color(0xFF3A5A7A), Modifier.align(Alignment.BottomStart).offset(x = 40.dp), onDown = { g.input.jump = true }, onUp = { g.input.jump = false })
        HoldButton("Use", 66, Color(0xFF4A6A3A), Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 14.dp), onDown = { g.input.taps.add("use") })
        val sp = h.spell
        if (sp != null) {
            val col = Color(sp.color)
            Box(Modifier.align(Alignment.TopStart).offset(x = 54.dp, y = 30.dp).size(66.dp)) {
                HoldButton(sp.title, 66, col.copy(red = col.red * 0.6f, green = col.green * 0.6f, blue = col.blue * 0.6f), onDown = { g.input.taps.add("cast") })
                if (h.spellReady < 1f) Canvas(Modifier.fillMaxSize()) { drawArc(Color(0xAA000000), -90f, 360f * (1f - h.spellReady), true) }
            }
        }
    }
}

@Composable
private fun Hotbar(vm: GameVM, g: Game, h: Hud, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    Row(modifier.background(Glass, RoundedCornerShape(8.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until 8) Slot(vm, g.inv, i, 44, selected = h.selected == i) { g.selected = i }
    }
}

@Composable
private fun Slot(vm: GameVM, inv: Inventory, i: Int, size: Int, selected: Boolean = false, onClick: () -> Unit) {
    val id = inv.ids[i]; val n = inv.counts[i]
    Box(Modifier.size(size.dp).background(if (selected) Color(0x88E8C46A) else Color(0x66000000), RoundedCornerShape(6.dp)).border(if (selected) 2.dp else 1.dp, if (selected) Gold else Color(0x44FFFFFF), RoundedCornerShape(6.dp)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        if (n > 0 && id != 0) {
            Image(vm.icon(id), I.name(id), modifier = Modifier.size((size * 0.72f).dp), filterQuality = FilterQuality.None)
            if (n > 1) Text("$n", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp))
            val d = I.def(id)
            if (d.durability > 0 && inv.wear[i] > 0) Box(Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 3.dp).width(((size - 10) * (1f - inv.wear[i] / d.durability.toFloat())).dp).height(2.dp).background(Color(0xFF6AE06A)))
        }
    }
}

// ===================================================================== menus
@Composable
private fun FullPanel(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Panel).blockTouches().statusBarsPadding().navigationBarsPadding().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close", fontSize = 16.sp) }
        }
        content()
    }
}

@Composable
private fun PackMenu(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    var sel by remember { mutableIntStateOf(-1) }
    FullPanel("Craft & Pack", onClose = { vm.closeMenu() }) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(390.dp)) {
                Text("Tap a slot, then another to swap. The top row is your hotbar.", color = Dim, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                for (row in 0 until 4) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                    for (c in 0 until 8) { val i = row * 8 + c
                        Slot(vm, g.inv, i, 44, selected = sel == i) { if (sel < 0) sel = i else if (sel == i) sel = -1 else { val a = sel; vm.post { it.inv.swap(a, i) }; sel = -1 } }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Worn: ", color = Dim, fontSize = 12.sp)
                    if (g.armor != 0) { Image(vm.icon(g.armor), null, Modifier.size(28.dp), filterQuality = FilterQuality.None); Text(" ${I.name(g.armor)}", color = Bone, fontSize = 12.sp); TextButton(onClick = { vm.post { it.unequip() } }) { Text("Take off") } }
                    else Text("nothing", color = Dim, fontSize = 12.sp)
                }
                if (sel >= 0 && g.inv.counts[sel] > 0) {
                    val d = I.def(g.inv.ids[sel])
                    Text(d.name, color = Gold, fontWeight = FontWeight.Bold)
                    if (d.desc.isNotEmpty()) Text(d.desc, color = Dim, fontSize = 12.sp)
                    val extra = buildList {
                        if (d.damage > 0) add("Damage ${d.damage}"); if (d.tier > 0) add("Tier ${d.tier}")
                        if (d.hunger > 0) add("Food +${d.hunger}"); if (d.thirst > 0) add("Water +${d.thirst}"); if (d.heal > 0) add("Heals ${d.heal}"); if (d.mana > 0) add("Will +${d.mana}")
                        if (d.armor > 0) add("Armour ${d.armor}"); if (d.power > 1f) add("Spell power x${d.power}")
                    }
                    if (extra.isNotEmpty()) Text(extra.joinToString("  ·  "), color = Bone, fontSize = 12.sp)
                    Row {
                        if (d.kind == Kind.FOOD || d.kind == Kind.POTION || d.kind == Kind.ARMOR) { val s = sel; TextButton(onClick = { vm.post { it.useFromPack(s) }; sel = -1 }) { Text(if (d.kind == Kind.ARMOR) "Wear" else "Consume") } }
                        val s = sel; TextButton(onClick = { vm.post { it.dropSlot(s) }; sel = -1 }) { Text("Discard", color = Color(0xFFD08080)) }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            CraftList(vm, g, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CraftList(vm: GameVM, g: Game, modifier: Modifier) {
    val stations = remember(vm.tick / 10) { g.stationsNear() }
    Column(modifier) {
        Text("Nearby: " + stations.sorted().joinToString(", ") { Recipes.stationNames[it] } + if (Recipes.BENCH !in stations) "   (build a Workbench for more)" else "", color = Dim, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        val list = Recipes.all.sortedWith(compareBy({ !g.canCraft(it, stations) }, { it.station !in stations }, { it.station }))
        LazyColumn(Modifier.fillMaxSize()) {
            items(list) { r ->
                val ok = g.canCraft(r, stations)
                val here = r.station in stations
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (ok) Color(0x332A4A2A) else Color(0x22000000), RoundedCornerShape(6.dp)).clickable(enabled = ok) { vm.post { it.craft(r) } }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(vm.icon(r.out), null, Modifier.size(30.dp), filterQuality = FilterQuality.None)
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${I.name(r.out)}" + (if (r.count > 1) " x${r.count}" else ""), color = if (ok) Bone else Dim, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            for ((id, n) in r.inputs) {
                                Image(vm.icon(id), null, Modifier.size(16.dp), filterQuality = FilterQuality.None)
                                Text(" ${g.inv.count(id)}/$n  ", color = if (g.inv.count(id) >= n) Bone else Color(0xFFD08080), fontSize = 11.sp)
                            }
                            if (!here) Text(Recipes.stationNames[r.station], color = Gold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpellMenu(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    FullPanel("Spellbook", onClose = { vm.closeMenu() }) {
        Text("Sigils are won from the altars at the heart of each Sanctum. Tap a known sigil to ready it.", color = Dim, fontSize = 12.sp)
        LazyColumn(Modifier.fillMaxSize()) {
            items(Sigil.entries.toList()) { s ->
                val rank = g.ranks[s.ordinal]
                val active = g.spell == s.ordinal
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(if (active) Color(0x44C89BFF) else Color(0x22000000), RoundedCornerShape(8.dp)).clickable(enabled = rank > 0) { vm.post { it.spell = s.ordinal } }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(if (rank > 0) Color(s.color) else Color(0xFF333333), CircleShape), contentAlignment = Alignment.Center) { Text(if (rank > 0) s.title.take(1) else "?", color = Color.Black, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        if (rank > 0) {
                            Text("${s.title}: ${s.spell}" + (if (rank > 1) "  (rank $rank)" else ""), color = Bone, fontWeight = FontWeight.Bold)
                            Text(s.desc, color = Dim, fontSize = 12.sp)
                        } else Text("An unknown sigil. A Sanctum still holds it.", color = Dim)
                    }
                    if (rank > 0) Text("${s.cost} will", color = Violet, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun JournalMenu(vm: GameVM) {
    val g = vm.game ?: return
    var tab by remember { mutableIntStateOf(0) }
    FullPanel("Journal", onClose = { vm.closeMenu() }) {
        Row { for ((i, n) in listOf("Quests", "Tablets", "Riddles", "The World").withIndex()) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.clickable { tab = i }.padding(10.dp)) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (tab) {
                0 -> {
                    val q = g.currentQuest()
                    if (q != null) {
                        Text("MAIN QUEST ${g.questIndex + 1} of ${com.spyderrex.sigilwild.game.Quests.main.size}", color = Dim, fontSize = 11.sp)
                        Text(q.title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = FontFamily.Serif)
                        Text(q.text, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp)
                        Text("${q.goal}: ${q.progress(g).coerceAtMost(q.target)} / ${q.target}", color = Aether, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                        if (q.reward.isNotEmpty()) Text("Reward: " + q.reward.joinToString(", ") { (id, n) -> "$n ${I.name(id)}" }, color = Dim, fontSize = 12.sp)
                    } else Text(com.spyderrex.sigilwild.game.Quests.FINALE, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp)
                    Spacer(Modifier.height(14.dp))
                    Text("HEARTH TASKS (new each dawn)", color = Gold, fontSize = 13.sp)
                    if (g.tasks.isEmpty()) Text("None yet.", color = Dim)
                    for (t in g.tasks) {
                        val prog = (g.stat(t.key) - t.start).coerceIn(0, t.target)
                        Text((if (t.done) "✓ " else "· ") + "${t.title}  ($prog/${t.target})  —  reward: ${t.rewardN} ${I.name(t.rewardId)}", color = if (t.done) Dim else Bone, fontSize = 14.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                    Text("Tasks completed: ${g.tasksDone}", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("COMPLETED", color = Gold, fontSize = 13.sp)
                    for (i in (g.questIndex - 1).coerceAtMost(com.spyderrex.sigilwild.game.Quests.main.size - 1) downTo 0) Text("✓ ${com.spyderrex.sigilwild.game.Quests.main[i].title}", color = Dim, fontSize = 13.sp)
                }
                1 -> if (g.tablets.isEmpty()) Text("No tablets yet. They wait in the puzzle chambers at the heart of each Sanctum.", color = Dim)
                     else for (i in g.tablets.reversed()) { Text(Lore.fragment(i), color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp); Spacer(Modifier.height(14.dp)) }
                2 -> if (g.riddlesRead.isEmpty()) Text("Riddles you read on rune tablets are copied here.", color = Dim)
                     else for (r in g.riddlesRead.values) { Text(r, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp); Spacer(Modifier.height(14.dp)) }
                else -> {
                    Text("Day ${g.day}  ·  Attunement level ${g.level}", color = Bone)
                    Text("Sanctums solved: ${g.solved.size}  ·  Sigils known: ${g.ranks.count { it > 0 }}/9", color = Bone)
                    Spacer(Modifier.height(8.dp))
                    Text("Lands you have walked:", color = Gold)
                    for (b in g.biomesSeen.sorted()) Text("· ${Biome.names[b]}", color = Bone)
                    Spacer(Modifier.height(8.dp))
                    Text("Tips", color = Gold)
                    Text("Hollows hunt at night and in the dark; they burn in sunlight. Torches keep them from gathering. Drink from water by tapping Use while aiming at it. Cook meat at a furnace. A bedroll sets where you wake.", color = Dim, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun MapMenu(vm: GameVM) {
    val g = vm.game ?: return
    val r = 11
    val bmp = remember(vm.tick / 10) {
        val pcx = floor(g.player.x / 16f).toInt(); val pcz = floor(g.player.z / 16f).toInt()
        val w = (2 * r + 1) * 16
        val px = IntArray(w * w) { 0xFF0A0C10.toInt() }
        for (dz in -r..r) for (dx in -r..r) {
            val cols = g.mapColors[Chunk.key(pcx + dx, pcz + dz)] ?: continue
            val ox = (dx + r) * 16; val oz = (dz + r) * 16
            for (z in 0 until 16) for (x in 0 until 16) px[(oz + z) * w + ox + x] = cols[z * 16 + x]
        }
        Bitmap.createBitmap(px, w, w, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    FullPanel("Map", onClose = { vm.closeMenu() }) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)) {
                Image(bmp, "map", Modifier.fillMaxSize(), filterQuality = FilterQuality.None)
                Canvas(Modifier.fillMaxSize()) {
                    val w = (2 * r + 1) * 16f
                    val s = size.width / w
                    val pcx = floor(g.player.x / 16f).toInt(); val pcz = floor(g.player.z / 16f).toInt()
                    val ox = (pcx - r) * 16f; val oz = (pcz - r) * 16f
                    // sanctums you have seen
                    val rx = Sanctum.regionOf(g.player.x.toInt()); val rz = Sanctum.regionOf(g.player.z.toInt())
                    for (dz in -2..2) for (dx in -2..2) {
                        val sn = Sanctum.of(g.seed, rx + dx, rz + dz) ?: continue
                        val k = Chunk.key(Math.floorDiv(sn.shaftX0, 16), Math.floorDiv(sn.shaftZ0, 16))
                        if (!g.mapColors.containsKey(k)) continue
                        val c = Offset((sn.shaftX0 + 2 - ox) * s, (sn.shaftZ0 + 2 - oz) * s)
                        val solved = g.solved.contains(Chunk.key(sn.rx, sn.rz))
                        drawCircle(Color.Black, 9f, c); drawCircle(if (solved) Gold else Violet, 7f, c)
                    }
                    val p = Offset((g.player.x - ox) * s, (g.player.z - oz) * s)
                    val a = g.camYaw
                    drawCircle(Color.Black, 9f, p); drawCircle(Color.White, 6f, p)
                    drawLine(Color.White, p, p + Offset(cos(a) * 18f, sin(a) * 18f), 3f)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("You: ${vm.hud?.coords ?: ""}", color = Bone)
                Text("North is up.", color = Dim, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Text("● Violet: a Sanctum still sealed", color = Violet, fontSize = 13.sp)
                Text("● Gold: a Sanctum you have solved", color = Gold, fontSize = 13.sp)
                Text("Only land you have seen is drawn.", color = Dim, fontSize = 12.sp)
            }
        }
    }
}


@Composable
private fun SettingsMenu(vm: GameVM) {
    var fps by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { while (true) { fps = "%.0f fps  ·  render scale %.0f%%".format(vm.settings.fps, vm.settings.scaleNow * 100); delay(500) } }
    FullPanel("Settings", onClose = { vm.closeMenu() }) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text("View distance: ${vm.radius} chunks", color = Bone)
                Text("Lower is faster on older phones.", color = Dim, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (r in 3..7) OutlinedButton(onClick = { vm.changeRadius(r) }, modifier = Modifier.weight(1f)) { Text("$r", color = if (vm.radius == r) Gold else Bone) } }
                Spacer(Modifier.height(8.dp))
                Text("Speed", color = Bone)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for ((q, n) in listOf(0 to "Automatic", 1 to "Fast", 2 to "Sharp")) OutlinedButton(onClick = { vm.changeQuality(q) }, modifier = Modifier.weight(1f)) { Text(n, color = if (vm.quality == q) Gold else Bone, fontSize = 12.sp) } }
                Text(fps, color = Dim, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                Text("Brightness", color = Bone); Slider(value = vm.brightness, onValueChange = { vm.changeBrightness(it) }, valueRange = 0.7f..1.8f)
                Text("Look speed", color = Bone); Slider(value = vm.lookSpeed, onValueChange = { vm.changeLook(it) }, valueRange = 0.4f..2.2f)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text("Camera", color = Bone)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { vm.changeFirstPerson(false) }, modifier = Modifier.weight(1f)) { Text("Third person", color = if (!vm.firstPerson) Gold else Bone, fontSize = 12.sp) }
                    OutlinedButton(onClick = { vm.changeFirstPerson(true) }, modifier = Modifier.weight(1f)) { Text("First person", color = if (vm.firstPerson) Gold else Bone, fontSize = 12.sp) }
                }
                Text("Camera distance", color = Bone); Slider(value = vm.camDist, onValueChange = { vm.changeCamDist(it) }, valueRange = 2.5f..7f)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { vm.save(); vm.toast = "Saved." }, modifier = Modifier.fillMaxWidth()) { Text("Save now") }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { vm.openMenu(Menu.HELP) }, modifier = Modifier.fillMaxWidth()) { Text("How to play", color = Bone) }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { vm.toTitle() }, modifier = Modifier.fillMaxWidth()) { Text("Save and quit to title", color = Bone) }
            }
        }
    }
}

const val HELP = """THE WORLD
Sigilwild goes on forever. Every direction holds new land: meadows, old forests, glass deserts, frozen wastes, drowned marshes, mountain spines, and the strange violet Weirdwood.

MOVING
Left thumb stick: walk (push all the way to run). Drag anywhere on the right to look around. Jump with the blue button.

GATHERING AND BUILDING
Aim with the centre cross. Hold Strike/Mine to break blocks or hit creatures. Tap Use to place the block in your hand, open things, eat, drink, or pick things up. Pick a hotbar slot along the bottom.
Punch trees for logs. Logs make planks, planks make sticks and a Workbench. A Workbench unlocks tools; a Furnace (from cobblestone) smelts ore, cooks food and makes glass. Coal and sticks make torches.

QUESTS
The tracker at the top left shows your current quest; tap it for the full Journal. The main quests walk you from your first tree to the Sanctums and all nine Sigils. Each dawn brings three Hearth tasks with rewards.

HUNTING AND FOOD
Hares, duskfowl, elk, boar, foxes, toads, skinks and great ashen bears roam different lands. Boar and bears fight back. Craft a Hunting Bow (sticks and fiber) and arrows (stick and flint, from gravel; feathers make more). With the bow in hand, hold Strike to shoot where you aim. A fishing rod catches fish: aim at water and tap Use, then wait. Cook at a campfire or furnace.

SHELTER
Campfires warm you, cook, and keep Hollows away. Thatch, planks, logs, stone bricks and doors (two blocks tall, tap Use to open) make a home. Ladders let you climb: push forward or hold Jump.

SURVIVAL
Watch your life, food, water, warmth and will. Drink by aiming at water and tapping Use, or carry a waterskin. Cook meat at a furnace. Cold lands and nights chill you; stand near a torch to warm up. A bedroll sets where you wake if you fall, and lets you sleep through the night.

THE NIGHT
When the sun sets, the Hollows walk. They burn in daylight and avoid torchlight. Caves and labyrinths are dark at every hour.

SANCTUMS
Beneath rings of mossy pillars, spiral stairs lead down into labyrinths. At the heart of each is a sealed altar and a puzzle:
· Glyph panels: touching a glyph flips it and its four neighbours. Light them all.
· Runes: a tablet's riddle names the order to wake them. Read the rune names as you aim at them.
· Echoes: three echo shards lie in the maze's dead ends. Bring them to the seal.
Beware the pressure plates. Each altar gives you a Sigil: a new spell. Further Sanctums are harder, and deepen the spells you know.

MAGIC
Open the Spellbook to choose a spell, then tap its button. Spells cost will, which returns over time. A wand makes them stronger and cheaper."""

@Composable
private fun HelpMenu(vm: GameVM) {
    FullPanel("How to play", onClose = { vm.closeMenu() }) {
        Column(Modifier.verticalScroll(rememberScrollState())) { Text(HELP, color = Bone, fontSize = 14.sp, lineHeight = 20.sp, fontFamily = FontFamily.Serif) }
    }
}

// ===================================================================== overlays
@Composable
private fun ChestOverlay(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    val c = g.chests[g.openChest] ?: return
    FullPanel("Chest", onClose = { vm.closeChest() }) {
        Text("Tap a stack to move it across.", color = Dim, fontSize = 12.sp)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column {
                Text("Chest", color = Gold)
                for (row in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 2.dp)) { for (col in 0 until 6) { val i = row * 6 + col; Slot(vm, c, i, 44) { vm.post { it.chestMove(true, i) } } } }
            }
            Column {
                Text("Pack", color = Gold)
                for (row in 0 until 4) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 2.dp)) { for (col in 0 until 8) { val i = row * 8 + col; Slot(vm, g.inv, i, 40) { vm.post { it.chestMove(false, i) } } } }
            }
        }
    }
}

@Composable
private fun ReadingOverlay(vm: GameVM, text: String) {
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).blockTouches(), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth(0.7f).fillMaxHeight(0.88f).background(Color(0xFF1C1A16), RoundedCornerShape(10.dp)).border(1.dp, Color(0x66E8C46A), RoundedCornerShape(10.dp)).padding(20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(text, color = Color(0xFFE8DCC0), fontFamily = FontFamily.Serif, fontSize = 16.sp, lineHeight = 23.sp)
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { vm.closeReading() }, modifier = Modifier.align(Alignment.End)) { Text("Close") }
        }
    }
}

@Composable
private fun CrashCard(vm: GameVM, report: String) {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).blockTouches(), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth(0.8f).fillMaxHeight(0.85f).background(Panel, RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFD9473F), RoundedCornerShape(12.dp)).padding(14.dp)) {
            Text("Something went wrong last time", color = Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Tap Copy and paste this to Claude so it can be fixed.", color = Dim, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.weight(1f).fillMaxWidth().background(Color.Black).padding(8.dp).verticalScroll(rememberScrollState())) {
                Text(report, color = Bone, fontSize = 10.sp, fontFamily = FontFamily.Monospace, lineHeight = 12.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Sigilwild crash", report)); vm.toast = "Copied."
                }) { Text("Copy") }
                OutlinedButton(onClick = { vm.dismissCrash() }) { Text("Dismiss", color = Bone) }
            }
        }
    }
}

@Suppress("unused") private val keepImports = listOf(abs(0f), IntOffset.Zero, heightInRef())
private fun heightInRef() = Modifier.heightIn(max = 1.dp)
