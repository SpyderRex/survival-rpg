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
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.spyderrex.sigilwild.engine.Biome
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Sanctum
import com.spyderrex.sigilwild.engine.Caches
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.game.Affix
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Gear
import com.spyderrex.sigilwild.game.Rarity
import com.spyderrex.sigilwild.game.Skill
import com.spyderrex.sigilwild.game.Slot as GSlot
import com.spyderrex.sigilwild.game.WClass
import com.spyderrex.sigilwild.game.Hud
import com.spyderrex.sigilwild.game.I
import com.spyderrex.sigilwild.game.Inventory
import com.spyderrex.sigilwild.game.Kind
import com.spyderrex.sigilwild.game.Lore
import com.spyderrex.sigilwild.game.Recipes
import com.spyderrex.sigilwild.game.Sigil
import com.spyderrex.sigilwild.game.Slots
import com.spyderrex.sigilwild.gl.GameView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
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
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, onPrimary = Color.Black, background = Ink, surface = Panel, onSurface = Bone, secondary = Aether)) {
        // text packs tightly: this is a phone held sideways
        androidx.compose.material3.ProvideTextStyle(androidx.compose.ui.text.TextStyle(lineHeight = androidx.compose.ui.unit.TextUnit(1.28f, androidx.compose.ui.unit.TextUnitType.Em), letterSpacing = 0.sp), content = content)
    }
}

internal fun Modifier.blockTouches(): Modifier = this.clickable(interactionSource = MutableInteractionSource(), indication = null) {}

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
            Screen.CREATE -> CreateScreen(vm)
            Screen.INTRO -> IntroScreen(vm)
            Screen.PLAY -> PlayLayer(vm)
        }
        when (vm.menu) {
            Menu.PACK -> PackMenu(vm)
            Menu.CRAFT -> CraftMenu(vm)
            Menu.HERO -> HeroMenu(vm)
            Menu.BUILD -> BuildMenu(vm)
            Menu.SHOP -> ShopMenu(vm)
            Menu.SPELLS -> SpellPage(vm)
            Menu.JOURNAL -> JournalMenu(vm)
            Menu.MAP -> MapMenu(vm)
            Menu.SETTINGS -> SettingsMenu(vm)
            Menu.HELP -> HelpMenu(vm)
            Menu.STARS -> StarMenu(vm)
            Menu.MUSIC -> MusicMenu(vm)
            Menu.STORY -> StoryMenu(vm)
            Menu.NONE -> {}
        }
        if (vm.chestOpen) ChestOverlay(vm)
        vm.board?.let { PuzzleOverlay(vm, it) }
        vm.dialog?.let { DialogOverlay(vm, it) }
        vm.reading?.let { ReadingOverlay(vm, it) }
        SlipLayer(vm)
        TutorLayer(vm)
        vm.crashReport?.let { CrashCard(vm, it) }
        vm.toast?.let { msg ->
            LaunchedEffect(msg) { delay(2500); vm.toast = null }
            Box(Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.BottomCenter) {
                Text(msg, color = Bone, modifier = Modifier.background(Panel2, RoundedCornerShape(8.dp)).padding(12.dp))
            }
        }
        if (vm.loading) Box(Modifier.fillMaxSize().background(Color(0xDD000000)).blockTouches(), contentAlignment = Alignment.Center) {
            Text(vm.catching.ifEmpty { "The Loom weaves a world..." }, color = Dim, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

// ===================================================================== title / intro
@Composable
private fun TitleScreen(vm: GameVM) {
    // 0 the front page; 1 your four games; 2 straight on to a new one
    val page = vm.titlePage
    if (page > 0) { GamesPage(vm, if (page == 2) max(1, vm.emptySlot()) else 0) { vm.titlePage = 0 }; return }
    Row(Modifier.fillMaxSize().background(Color(0xFF07090C)).padding(32.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("SIGILWILD", color = Gold, fontSize = 52.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 8.sp)
            Text("an endless world, unwoven", color = Bone, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp)
            Spacer(Modifier.height(12.dp))
            Text("Survive the nights. Build a home, and then a city. Go down into the dark after the lost Sigils, and up to the stars after everybody else.", color = Dim, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.width(420.dp))
        }
        Column(Modifier.width(280.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            val m = Modifier.fillMaxWidth(); val dark = ButtonDefaults.buttonColors(containerColor = Panel2, contentColor = Bone)
            if (vm.hasSave) {
                val s = remember(vm.slotsRead, vm.slot) { vm.slotInfo(vm.slot).takeIf { it.used } ?: (1..Slots.COUNT).map { vm.slotInfo(it) }.firstOrNull { it.used } }
                Button(onClick = { vm.continueGame() }, modifier = m.heightIn(min = 60.dp)) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("Continue", fontSize = 18.sp, fontWeight = FontWeight.Bold); if (s != null) Text("${s.title}  ·  ${s.where.substringBefore("  ·  ")}", fontSize = 11.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } }
                Button(onClick = { vm.audio.click(); vm.titlePage = 1 }, modifier = m.height(46.dp), colors = dark) { Text("Your games, and new ones", fontSize = 15.sp) }
            } else Button(onClick = { vm.audio.click(); vm.titlePage = 2 }, modifier = m.height(56.dp)) { Text("Begin", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Button(onClick = { vm.openMenu(Menu.STORY) }, modifier = m.height(46.dp), colors = dark) { Text("The story, and how to play", fontSize = 15.sp) }
            OutlinedButton(onClick = { vm.openMenu(Menu.MUSIC) }, modifier = m.height(42.dp)) { Text("Music", color = Bone) }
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
    hud.space?.let { SpaceLayer(vm, g, hud, it); return }
    Box(Modifier.fillMaxSize()) {
        // look pad: drag anywhere that isn't a control
        // one finger looks around; two fingers pinch the camera in and out (out to a high overhead view)
        Box(Modifier.fillMaxSize().pointerInput(g) {
            awaitEachGesture {
                val first = awaitFirstDown()
                val start = first.position
                var pinched = false; var moved = 0f; var last = start
                do {
                    val ev = awaitPointerEvent()
                    val down = ev.changes.filter { it.pressed }
                    if (down.size >= 2) {
                        pinched = true
                        val z = ev.calculateZoom()
                        if (z != 1f) vm.pinchZoom(z)
                        ev.changes.forEach { it.consume() }
                    } else if (down.size == 1 && !pinched) {
                        val c = down[0]; val d = c.positionChange()
                        moved += kotlin.math.abs(d.x) + kotlin.math.abs(d.y); last = c.position
                        // a little slop before looking, so a tap doesn't nudge the camera
                        if (d != Offset.Zero && moved > 14f) { g.input.look(d.x, d.y); c.consume() }
                    }
                } while (ev.changes.any { it.pressed })
                // a quick tap that didn't drag: act on whatever was tapped
                if (!pinched && moved <= 14f && vm.bare) vm.bare = false
                else if (!pinched && moved <= 14f && vm.tapToAct) {
                    val nx = last.x / size.width * 2f - 1f; val ny = 1f - last.y / size.height * 2f
                    vm.post { it.tap(nx, ny) }
                }
            }
        })
        if (hud.loading) {
            Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) { Text("The land is being woven around you...", color = Dim, fontFamily = FontFamily.Serif) }
            return@Box
        }
        if (vm.bare && !hud.dead) { BareHint(); return@Box }
        Pops(g)
        if (vm.showCross) Crosshair(hud, g.indoors.k > 0.5f)
        hud.act?.let { Text("➜ $it  ·  move to stop", color = Color(0xFF5AE0F0), fontSize = 12.sp, modifier = Modifier.align(Alignment.Center).offset(y = 78.dp).background(Glass, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 3.dp)) }
        hud.talk?.takeIf { !vm.signsOn }?.let { Text(it, color = Color(0xFF9AE08A), fontSize = 13.sp, modifier = Modifier.align(Alignment.Center).offset(y = 52.dp).background(Glass, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) }
        Column(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Cover("bars") { Bars(vm, hud, Modifier) }; if (!g.tutor.on || g.tutor.card == null) Cover("chip") { QuestChip(vm, hud) } }
            Boons(hud)
            if (!g.tutor.on || g.tutor.card == null) Cover("tracker") { Column { QuestTracker(vm, hud) } }
        }
        TopInfo(hud, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 46.dp))
        vm.unfolded?.let { Unfolded(vm, hud, it, Modifier.align(Alignment.TopStart).zIndex(5f).statusBarsPadding()) }
        Column(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(6.dp), horizontalAlignment = Alignment.End) {
            Cover("buttons") { TopButtons(vm, hud, Modifier) }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(hud.timeText, color = Dim, fontSize = 10.sp, modifier = Modifier.background(Glass, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                    Text(hud.place, color = Bone, fontSize = 11.sp, fontFamily = FontFamily.Serif, modifier = Modifier.background(Glass, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                    hud.homeText?.let { Text((if (g.underground && g.exitName != null) "⇧ " else "⌂ ") + it, color = if (g.underground && g.exitName != null) Color(0xFF7AE07A) else Color(0xFFFF9A40), fontSize = 10.sp, lineHeight = 12.sp, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 170.dp).background(Glass, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                        hud.callName?.let { nm -> Pill("Call $nm", Color(0xFF9AC8E8)) { vm.audio.click(); vm.post { it.callStrider() } } }
                        if (hud.shipCall) Pill(if (hud.skimCall) "Airship" else "Call ship", Color(0xFFE8D8A0)) { vm.audio.click(); vm.post { it.sky.call() } }
                        if (hud.skimCall) Pill("Skimmer", Color(0xFF9AE8F0)) { vm.audio.click(); vm.post { it.skim.call() } }
                        if (hud.subCall) Pill(if (g.sea.sub.skin == 1) "Whale" else "Call sub", Color(0xFF7AE0F0)) { vm.audio.click(); vm.post { it.sea.call() } }
                        if (hud.sailCall) Pill("Sail", Color(0xFFE8D8A0)) { vm.audio.click(); vm.post { it.sea.port.call() } }
                        val z = vm.camZoom
                        Pill(if (z < 0.12f) "◎ Near" else if (z < 0.6f) "◎ High" else "◎ Far", Gold) { vm.audio.click(); vm.setZoom(if (z < 0.12f) 0.4f else if (z < 0.6f) 0.85f else 0f) }
                    }
                    if (hud.sneaking) Text(if (hud.hidden) "Sneaking · unseen" else "Sneaking · seen!", color = if (hud.hidden) Color(0xFFB8A8FF) else Color(0xFFE08A6A), fontSize = 11.sp, modifier = Modifier.background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Cover("map") { Minimap(vm, g, hud) }
            }
        }
        Messages(hud, Modifier.align(Alignment.BottomStart).padding(start = 190.dp, bottom = if (vm.quickOpen) 92.dp else 62.dp))
        hud.sea?.let { SeaGauge(it, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = if (hud.areaText != null || hud.bossName != null) 84.dp else 34.dp)) }
        if (!hud.riding) Stick(g, Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 26.dp, bottom = 22.dp).size(150.dp).mark("stick"))
        if (hud.planTitle == null && !hud.riding && (hud.sea == null || hud.sea.kind == 0)) QuickAccess(vm, g, hud, Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 192.dp, bottom = 6.dp))
        hud.planTitle?.let { pt -> PlanBar(vm, hud, pt, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp)) }
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = if (hud.bossName != null) 58.dp else 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            hud.bossName?.let { bn ->
                Text(bn, color = Color(0xFFE05AFF), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Box(Modifier.width(260.dp).height(9.dp).background(Color(0xAA000000), RoundedCornerShape(4.dp)).border(1.dp, Color(0x88E05AFF), RoundedCornerShape(4.dp))) { Box(Modifier.fillMaxHeight().fillMaxWidth(hud.bossFrac.coerceIn(0f, 1f)).background(Color(0xFFB03A6A), RoundedCornerShape(4.dp))) }
            }
            hud.areaText?.takeIf { !hud.below }?.let { Text(it, color = if (it.startsWith("RAID") || it.startsWith("RED NIGHT") || it.startsWith("WAVE")) Color(0xFFE06A6A) else if (it.endsWith("at dusk")) Color(0xFFFFB0A0) else Color(0xFFB8A8E8), fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp).background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) }
            hud.tip?.let { tp ->
                Row(Modifier.padding(top = 30.dp).widthIn(max = 310.dp).background(Color(0xE8141820), RoundedCornerShape(10.dp)).border(1.dp, Color(0x88E8C46A), RoundedCornerShape(10.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("✦ ", color = Gold, fontSize = 16.sp)
                    Text(tp, color = Bone, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.post { it.tipNow = null } }) { Text("Got it") }
                }
            }
        }
        hud.townText?.let { Text(it, color = Color(0xFFFF9A40), fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center, fontFamily = FontFamily.Serif, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp).widthIn(max = 176.dp).background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) }
        if (!hud.riding) ActionButtons(vm, g, hud, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 14.dp, bottom = 10.dp))
        hud.train?.let { tr ->
            Column(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 24.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr, color = Color(0xFF9AE8F0), fontSize = 14.sp, fontFamily = FontFamily.Serif, modifier = Modifier.background(Glass, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 4.dp))
                CardButton("Arrive now", Gold) { vm.audio.click(); vm.post { it.rail.skip() } }
            }
        }
        if (vm.wheel && !hud.dead) SpellWheel(vm, g, hud)
        if (hud.dead) Box(Modifier.fillMaxSize().background(Color(0xDD0A0608)).blockTouches(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 40.dp)) {
                Text(g.falls.words, color = Color(0xFFE8A090), fontFamily = FontFamily.Serif, fontSize = 22.sp)
                Spacer(Modifier.height(8.dp))
                Text("The thread pulls you back...", color = Bone, fontFamily = FontFamily.Serif, fontSize = 24.sp, fontStyle = FontStyle.Italic)
                Spacer(Modifier.height(10.dp))
                Text(g.falls.after, color = Dim, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** What's behind a panel stays unsaid: names and signs over the world aren't drawn across the things you need to read. */
internal object Covers { val at = HashMap<String, androidx.compose.ui.geometry.Rect>(); fun over(r: androidx.compose.ui.geometry.Rect) = at.values.any { it.overlaps(r) } }
@Composable internal fun Cover(key: String, content: @Composable () -> Unit) {
    androidx.compose.runtime.DisposableEffect(key) { onDispose { Covers.at.remove(key) } }
    Box(Modifier.onGloballyPositioned { Covers.at[key] = it.boundsInRoot() }) { content() }
}

/** Said once, and then out of the way. */
@Composable
internal fun BoxScope.BareHint() {
    var on by remember { mutableStateOf(true) }; LaunchedEffect(Unit) { delay(2200); on = false }
    if (on) Text("Drag to look, pinch to zoom. Tap to bring everything back.", color = Bone, fontSize = 13.sp, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp).background(Glass, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 5.dp))
}

@Composable
private fun BoxScope.Crosshair(h: Hud, room: Boolean) {      // looking down into a room, the middle of the picture is you
    Canvas(Modifier.align(Alignment.Center).size(36.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        val col = Color(0xCCFFFFFF)
        if (!room) { drawLine(col, c - Offset(7f, 0f), c + Offset(7f, 0f), 2.5f); drawLine(col, c - Offset(0f, 7f), c + Offset(0f, 7f), 2.5f) }
        if (h.mining > 0f) drawArc(Gold, -90f, 360f * h.mining, false, topLeft = Offset(4f, 4f), size = Size(size.width - 8f, size.height - 8f), style = Stroke(4f))
    }
    if (h.target.isNotEmpty() && (!room || h.targetFrac >= 0f || h.mining > 0f)) Column(Modifier.align(Alignment.Center).offset(y = 34.dp).background(Glass, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(h.target, color = if (h.targetChampion) Color(0xFFE05AFF) else Bone, fontSize = 12.sp)
        if (h.targetFrac >= 0f) Box(Modifier.width(90.dp).height(4.dp).background(Color(0x66000000), RoundedCornerShape(2.dp))) { Box(Modifier.fillMaxHeight().fillMaxWidth(h.targetFrac).background(Color(0xFFD9473F), RoundedCornerShape(2.dp))) }
    }
}

@Composable
internal fun Bar(label: String, v: Float, max: Float, col: Color, w: Int = 120) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Bone, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(44.dp))
        Box(Modifier.width(w.dp).height(8.dp).background(Color(0x55000000), RoundedCornerShape(4.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((v / max).coerceIn(0f, 1f)).background(col, RoundedCornerShape(4.dp)))
        }
    }
}

/** A small gauge with its name inside. */
@Composable
internal fun Mini(label: String, v: Float, col: Color) {
    val low = v < 25f
    Box(Modifier.width(54.dp).height(13.dp).background(if (low) Color(0x88902020) else Color(0x66000000), RoundedCornerShape(4.dp)), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxHeight().fillMaxWidth((v / 100f).coerceIn(0f, 1f)).background(col.copy(alpha = 0.85f), RoundedCornerShape(4.dp)))
        Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, lineHeight = 9.sp, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Bars(vm: GameVM, h: Hud, modifier: Modifier) {
    Column(modifier.background(Glass, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Bar("LIFE", h.hp.toFloat(), h.maxHp.toFloat(), Color(0xFFD9473F))
        Bar("WILL", h.mana.toFloat(), h.maxMana.toFloat(), Violet)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Mini("FOOD", h.hunger.toFloat(), Color(0xFFC07A20)); Mini("WATER", h.thirst.toFloat(), Color(0xFF2F7AC0)); Mini("WARM", h.warmth.toFloat(), if (h.warmth < 30) Color(0xFF5AA0D0) else Color(0xFFB09030))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("LV ${h.level}", color = Gold, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(44.dp))
            Box(Modifier.width(120.dp).height(3.dp).background(Color(0x55000000))) { Box(Modifier.fillMaxHeight().fillMaxWidth(h.xpFrac.coerceIn(0f, 1f)).background(Gold)) }
        }
        if (h.shield > 0) Text("SHIELD ${h.shield}", color = Aether, fontSize = 10.sp)
        if (h.breath >= 0f) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { Mini("BREATH", h.breath * 100f, Color(0xFF5AC8E8)); Text(if (h.breath < 0.25f) "Back to the ship!" else "no air here", color = if (h.breath < 0.25f) Color(0xFFFF8A7A) else Dim, fontSize = 10.sp) }
        if (h.underwater) Text("AIR " + "●".repeat((h.air * 1.0f).toInt().coerceIn(0, 10)), color = Aether, fontSize = 10.sp)
        if (h.party.isNotEmpty()) Text("♥ " + (if (h.party.size > 1) h.party.joinToString(", ") { if (it.endsWith("(waiting)")) it else it.substringBefore(" (") } else h.party[0]) + "  ▸", color = Color(0xFF9AE08A), fontSize = 11.sp, maxLines = 2, lineHeight = 14.sp, modifier = Modifier.widthIn(max = 172.dp).clickable { vm.audio.click(); vm.post { it.riders.dialog() } }.padding(vertical = 3.dp))
    }
}

/** What to do down here, step by step. */
@Composable
private fun ObjectiveCard(vm: GameVM, o: com.spyderrex.sigilwild.game.Objective) {
    Column(Modifier.padding(top = 6.dp).width(250.dp).background(Color(0xBB0E0B16), RoundedCornerShape(8.dp)).border(1.dp, Color(0x88C89BFF), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); vm.unfolded = if (vm.unfolded == "goal") null else "goal" }.padding(horizontal = 9.dp, vertical = 6.dp)) {
        // the buttons sit at the top, clear of the thumb stick
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(o.title, color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (o.canHint) CardButton("Hint", Gold) { vm.audio.click(); vm.post { it.delve.hint() } }
            if (o.canLeave) CardButton("⇧ Surface", Color(0xFF9AE08A)) { vm.audio.click(); vm.post { it.delve.toSurface() } }
        }
        o.now?.let { Text("➜ ${it.text}", color = Bone, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 2.dp)) }
        o.steps.filter { !it.done && it !== o.now }.firstOrNull()?.let { Text("Next: ${it.text.substringBefore(". ").substringBefore(" (")}", color = Dim, fontSize = 10.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
    }
}

/** The picture wall, small enough to see all at once: gold while it shows, blue for what you've drawn. Tap here or on the wall itself. */
@Composable
private fun PictureGrid(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val live = vm.tick
    val g = vm.game ?: return; val s = g.picture.wall ?: return; val lit = g.picture.lit(s)
    Column(Modifier.padding(start = 6.dp, top = 6.dp).background(Color(0xBB0E0B16), RoundedCornerShape(8.dp)).border(1.dp, Color(0x88C89BFF), RoundedCornerShape(8.dp)).padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (r in 0..3) Row { for (c in 0..3) { val i = r * 4 + c; val on = lit and (1 shl i) != 0; val o = g.picture.over(s, i)
            Box(Modifier.padding(1.5.dp).size(23.dp).background(if (on) Color(0xFF7AE0FF) else when (o) { com.spyderrex.sigilwild.game.Picture.GOLD -> Color(0xFFFFC840); com.spyderrex.sigilwild.game.Picture.RED -> Color(0xFFE0503A); else -> Color(0xFF2A2C3C) }, RoundedCornerShape(4.dp))
                .border(1.dp, if (!on && o == com.spyderrex.sigilwild.game.Picture.FAINT) Color(0xFFFFC840) else Color(0x44FFFFFF), RoundedCornerShape(4.dp)).clickable { vm.audio.click(); vm.post { p -> p.picture.wall?.let { w -> p.picture.touch(w, i) } } }) } }
        Text(if (g.picture.showT > 0f) "Look!" else "Draw it", color = if (g.picture.showT > 0f) Color(0xFFFFC840) else Aether, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun CardButton(label: String, col: Color, onClick: () -> Unit) =
    Text(label, color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(col, RoundedCornerShape(10.dp)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 6.dp))

/** The main quest, as a small line beside your stats. */
@Composable
private fun QuestChip(vm: GameVM, h: Hud) {
    if (h.objective != null) return
    val q = h.quest ?: return
    Column(Modifier.widthIn(max = 150.dp).background(Glass, RoundedCornerShape(8.dp)).border(1.dp, Color(0x33E8C46A), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); vm.unfolded = if (vm.unfolded == "quest") null else "quest" }.padding(horizontal = 7.dp, vertical = 4.dp)) {
        Text("◆ $q" + (h.questPointer?.let { "  ·  $it" } ?: ""), color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        h.questGoal?.let { Clipped(it, 10, 2) }
    }
}

@Composable
private fun QuestTracker(vm: GameVM, h: Hud) {
    h.objective?.let { Row { ObjectiveCard(vm, it); PictureGrid(vm) }
        if (vm.game?.picture?.wall == null) h.need?.let { n -> NeedCard(vm, n) }
        h.gifts?.let { gf -> Text("✦ $gf", color = Color(0xFFC8A8FF), fontSize = 10.sp, lineHeight = 13.sp, modifier = Modifier.padding(top = 4.dp).widthIn(max = 250.dp).background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp)) }
        return }
    h.event?.let { Text(it, color = Color(0xFFFFD070), fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp).background(Glass, RoundedCornerShape(8.dp)).border(1.dp, Color(0x44FFD070), RoundedCornerShape(8.dp)).clickable { vm.openMenu(Menu.MAP) }.padding(horizontal = 8.dp, vertical = 4.dp)) }
    h.skyQuest?.let { Text("✺ $it", color = Color(0xFF9EC8E8), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp).widthIn(max = 262.dp).background(Glass, RoundedCornerShape(8.dp)).border(1.dp, Color(0x449EC8E8), RoundedCornerShape(8.dp)).clickable { vm.openMenu(if (vm.game?.voyage?.stage ?: 0 >= 3) Menu.STARS else Menu.MAP) }.padding(horizontal = 8.dp, vertical = 4.dp)) }
    h.need?.let { NeedCard(vm, it) }
    h.camp?.let { c ->
        Column(Modifier.padding(top = 5.dp).width(262.dp).background(Glass, RoundedCornerShape(8.dp)).border(1.dp, Color(0x33FF9A40), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); vm.unfolded = if (vm.unfolded == "camp") null else "camp" }.padding(horizontal = 8.dp, vertical = 5.dp)) {
            val st = if (vm.guideOn) h.guide else null
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⌂ " + c, color = Color(0xFFFFB070), fontSize = 11.sp, modifier = Modifier.weight(1f))
                // up here, clear of the thumb stick
                st?.button?.let { b -> Spacer(Modifier.width(6.dp)); CardButton(b, Color(0xFF5AE0F0)) { vm.audio.click(); vm.post { it.doGuide(st) } } }
            }
            st?.let { Clipped("➜ " + it.text, 11, if ((h.need?.items?.size ?: 0) > 3) 1 else if (h.need != null) 2 else 3, Modifier.padding(top = 3.dp)) }
        }
    }
}

@Composable
private fun TopInfo(h: Hud, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        (h.sight ?: h.chart)?.let { Text(it, color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp).background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) }
    }
}

@Composable
private fun TopButtons(vm: GameVM, h: Hud, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for ((label, m) in listOf("Pack" to Menu.PACK, "Craft" to Menu.CRAFT, "Build" to Menu.BUILD, "Hero" to Menu.HERO, "Spells" to Menu.SPELLS, "Quests" to Menu.JOURNAL, "☰" to Menu.SETTINGS)) {
            Box {
                Text(label, color = Bone, fontSize = 12.sp, modifier = Modifier.mark(when (m) { Menu.PACK -> "pack"; Menu.CRAFT -> "craft"; Menu.BUILD -> "build"; Menu.HERO -> "hero"; Menu.SPELLS -> "spells"; Menu.JOURNAL -> "quests"; else -> "menu" }).background(Glass, RoundedCornerShape(8.dp)).border(1.dp, Color(0x44E8C46A), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); if (m == Menu.CRAFT) vm.craftStation = -1; vm.openMenu(m) }.padding(horizontal = 8.dp, vertical = 7.dp))
                if (m == Menu.HERO && h.skillUps > vm.seenSkillUps) Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(10.dp).background(Gold, CircleShape))
            }
        }
    }
}

/** A floor plan of the passages around you underground: only what you have explored. */
private fun undergroundBitmap(g: Game, r: Int): androidx.compose.ui.graphics.ImageBitmap {
    val px = floor(g.player.x).toInt(); val pz = floor(g.player.z).toInt(); val fy = floor(g.player.y + 0.1f).toInt()
    val w = 2 * r + 1
    val out = IntArray(w * w)
    val w0 = g.world
    for (dz in -r..r) for (dx in -r..r) {
        val x = px + dx; val z = pz + dz
        var c = 0xFF050608.toInt()
        // look at your level, and a step up or down, so stairs and slopes still read
        var found = false
        for (oy in intArrayOf(0, 1, -1, 2, -2)) {
            val y = fy + oy
            if (!g.isExplored(x, y, z)) continue
            val feet = w0.get(x, y, z); val head = w0.get(x, y + 1, z); val floorB = w0.get(x, y - 1, z)
            if (feet < 0) break
            val open = !B.solid[feet] && head >= 0 && !B.solid[head]
            c = when {
                feet == B.LADDER || head == B.LADDER -> 0xFFF0D060.toInt()
                feet == B.CHEST -> 0xFFE08A3A.toInt()
                feet == B.URN -> 0xFFB0663C.toInt()
                feet == B.WATER -> 0xFF3A6AB0.toInt()
                head == B.LANTERN || feet == B.LANTERN -> 0xFFFFE8A0.toInt()
                open && floorB >= 0 && !B.solid[floorB] && floorB != B.WATER -> 0xFF2A2420.toInt()      // a drop
                open -> { val shade = 0x8A - abs(oy) * 18; (0xFF shl 24) or (shade shl 16) or ((shade - 10) shl 8) or (shade - 26) }
                else -> if (oy == 0) 0xFF3E3832.toInt() else continue
            }
            found = true; break
        }
        if (!found && c == 0xFF050608.toInt()) c = 0xFF050608.toInt()
        out[(dz + r) * w + (dx + r)] = c
    }
    return Bitmap.createBitmap(out, w, w, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Points along the edge of a map toward something off it. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.edgeArrow(dx: Float, dz: Float, col: Color) {
    val c = Offset(size.width / 2, size.height / 2); val a = atan2(dz, dx)
    val r = size.width / 2 - 8f
    val tip = c + Offset(cos(a) * r, sin(a) * r)
    val l = c + Offset(cos(a + 0.12f) * (r - 12f), sin(a + 0.12f) * (r - 12f)); val rr = c + Offset(cos(a - 0.12f) * (r - 12f), sin(a - 0.12f) * (r - 12f))
    val path = androidx.compose.ui.graphics.Path().apply { moveTo(tip.x, tip.y); lineTo(l.x, l.y); lineTo(rr.x, rr.y); close() }
    drawPath(path, Color.Black, style = Stroke(5f)); drawPath(path, col)
}

/** The underground map: you in the middle, north up, the way out marked. */
@Composable
private fun UndergroundMapCanvas(g: Game, bmp: androidx.compose.ui.graphics.ImageBitmap, r: Int, modifier: Modifier, zoom: Float = 1f, pan: Offset = Offset.Zero) {
    Canvas(modifier.clipToBounds()) {
        val s = size.width / (2 * r + 1) * zoom
        val o = Offset(size.width / 2 - (r + 0.5f) * s - pan.x * s, size.height / 2 - (r + 0.5f) * s - pan.y * s)
        drawImage(bmp, dstOffset = IntOffset(o.x.toInt(), o.y.toInt()), dstSize = androidx.compose.ui.unit.IntSize(((2 * r + 1) * s).toInt(), ((2 * r + 1) * s).toInt()), filterQuality = FilterQuality.None)
        val pcx = size.width / 2 - pan.x * s; val pcz = size.height / 2 - pan.y * s
        fun at(wx: Float, wz: Float) = Offset(pcx + (wx - g.player.x) * s, pcz + (wz - g.player.z) * s)
        g.exitName?.let {
            val e = at(g.exitX, g.exitZ)
            if (e.x in 0f..size.width && e.y in 0f..size.height) { drawCircle(Color.Black, 9f, e); drawCircle(Color(0xFF7AE07A), 6.5f, e); drawLine(Color.Black, e + Offset(0f, 4f), e - Offset(0f, 4f), 2.5f) }
            else edgeArrow(g.exitX - g.player.x, g.exitZ - g.player.z, Color(0xFF7AE07A))
        }
        g.dungeon?.let { d -> val (bx, bz) = d.roomCentre(d.bossI, d.bossJ); if (g.isExplored(bx.toInt(), com.spyderrex.sigilwild.engine.Dungeon.FY, bz.toInt()) && d.key !in g.bossesDown) { val b = at(bx, bz); drawCircle(Color.Black, 8f, b); drawCircle(Color(0xFFE05AFF), 5.5f, b) } }
        for (m in g.mobs) if (!m.dead && m.type.hostile && kotlin.math.abs(m.y - g.player.y) < 4f) { val p = at(m.x, m.z); if (p.x in 0f..size.width && p.y in 0f..size.height) drawCircle(if (m.type.boss || m.champion) Color(0xFFE05AFF) else Color(0xFFD9473F), 3f, p) }
        val c = Offset(pcx, pcz); val a = g.camYaw
        drawCircle(Color.Black, 6f, c); drawCircle(Color.White, 4f, c)
        drawLine(Color.White, c, c + Offset(cos(a) * 12f, sin(a) * 12f), 2.5f)
    }
}

/** Something that takes working out: it's done elsewhere, and shown once it's ready, so that no button ever has to wait for it. */
@Composable
private fun <T : Any> aside(key: Any?, first: T, f: () -> T): T {
    val s = remember { mutableStateOf(first) }
    LaunchedEffect(key) { val v = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching(f).getOrNull() }; if (v != null) s.value = v }
    return s.value
}

/** A small map of the land around you; tap it for the big one. */
@Composable
private fun Minimap(vm: GameVM, g: Game, h: Hud) {
    val r = 3   // chunks each way
    val bmp = remember(vm.tick / 5) {
        val w = (2 * r + 1) * 16
        val pcx = floor(g.mapX / 16f).toInt(); val pcz = floor(g.mapZ / 16f).toInt()
        chartImage(g.chart.picture((pcx - r) * 16, (pcz - r) * 16, w, w, 1), w, w)
    }
    val under = g.underground && g.sea.layer == 0; val mdx = g.mapX - g.player.x; val mdz = g.mapZ - g.player.z
    val near = aside(g to vm.tick / 20, emptyList<Game.Place>()) { g.places().filter { it.kind == Game.PlaceKind.STATION || it.kind == Game.PlaceKind.BUILDING || it.kind == Game.PlaceKind.BOAT || it.kind == Game.PlaceKind.MARK || it.kind == Game.PlaceKind.CATACOMB } }
    val srx = Sanctum.regionOf(g.mapX.toInt()); val srz = Sanctum.regionOf(g.mapZ.toInt())
    val sanctums = aside(Triple(g.world, srx, srz), emptyList<Sanctum>()) { (-1..1).flatMap { b -> (-1..1).mapNotNull { a -> Sanctum.of(g.seed, srx + a, srz + b) } } }
    val stashes = aside(g.world to vm.tick / 20, emptyList<com.spyderrex.sigilwild.engine.Cache>()) { val a0 = Math.floorDiv(floor(g.mapX).toInt(), Caches.CELL); val b0 = Math.floorDiv(floor(g.mapZ).toInt(), Caches.CELL); (-1..1).flatMap { b -> (-1..1).mapNotNull { a -> Caches.of(g.world.gen, a0 + a, b0 + b) } } }
    val ubmp = if (under) remember(vm.tick / 3) { undergroundBitmap(g, 20) } else null
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(108.dp).background(Color.Black, RoundedCornerShape(8.dp)).border(1.dp, if (under) Color(0xAA7AE07A) else Color(0x88E8C46A), RoundedCornerShape(8.dp)).clickable { vm.openMenu(Menu.MAP) }.padding(2.dp)) {
            if (under && ubmp != null) UndergroundMapCanvas(g, ubmp, 20, Modifier.fillMaxSize())
            else Canvas(Modifier.fillMaxSize().clipToBounds()) {
                val w = (2 * r + 1) * 16f
                val s = size.width / 72f          // show 72 blocks across, centered on you
                val pcx = floor(g.mapX / 16f).toInt(); val pcz = floor(g.mapZ / 16f).toInt()
                val ox = (pcx - r) * 16f; val oz = (pcz - r) * 16f
                val cx = (g.mapX - ox) * s; val cz = (g.mapZ - oz) * s
                val shift = Offset(size.width / 2 - cx, size.height / 2 - cz)
                drawImage(bmp, dstOffset = IntOffset(shift.x.toInt(), shift.y.toInt()), dstSize = androidx.compose.ui.unit.IntSize((w * s).toInt(), (w * s).toInt()), filterQuality = FilterQuality.None)
                fun mark(wx: Float, wz: Float, col: Color, rad: Float) {
                    val o = Offset((wx - ox) * s + shift.x, (wz - oz) * s + shift.y)
                    if (o.x in 0f..size.width && o.y in 0f..size.height) { drawCircle(Color.Black, rad + 2f, o); drawCircle(col, rad, o) }
                }
                val rx = Sanctum.regionOf(g.mapX.toInt()); val rz = Sanctum.regionOf(g.mapZ.toInt())
                for (sn in sanctums) { mark(sn.shaftX0 + 2.5f, sn.shaftZ0 + 2.5f, if (g.solved.contains(Chunk.key(sn.rx, sn.rz))) Gold else Violet, 5f) }
                val ccx = Math.floorDiv(g.mapX.toInt(), Caches.CELL); val ccz = Math.floorDiv(g.mapZ.toInt(), Caches.CELL)
                for (c in stashes) { if (c.key in g.cachesKnown) mark(c.x + 0.5f, c.z + 0.5f, if (g.opened.contains(Game.pack(c.x, c.y, c.z))) Dim else Color(0xFFE08A3A), 3.5f) }
                for (pl in near) { val o = Offset((pl.x - ox) * s + shift.x, (pl.z - oz) * s + shift.y); if (o.x in 0f..size.width && o.y in 0f..size.height) { drawRect(Color.Black, o - Offset(4f, 4f), Size(8f, 8f)); drawRect(Color(pl.color), o - Offset(2.5f, 2.5f), Size(5f, 5f)) } }
                g.towns.main()?.let { h -> val ho = Offset((h.cx - ox) * s + shift.x, (h.cz - oz) * s + shift.y); if (ho.x in 0f..size.width && ho.y in 0f..size.height) { drawCircle(Color.Black, 6.5f, ho); drawCircle(Color(0xFFFF9A40), 4.5f, ho) } else edgeArrow(h.cx - g.mapX, h.cz - g.mapZ, Color(0xFFFF9A40)) }
                g.questTarget?.let { qt -> val qo = Offset((qt[0] - ox) * s + shift.x, (qt[1] - oz) * s + shift.y); if (qo.x in 0f..size.width && qo.y in 0f..size.height) { drawCircle(Color.Black, 6.5f, qo); drawCircle(Gold, 4.5f, qo) } else edgeArrow(qt[0] - g.mapX, qt[1] - g.mapZ, Gold) }
                run { val wy = g.way.path; if (g.hasPin && wy.size >= 6) { var a = Offset(size.width / 2, size.height / 2); var i = 0; while (i < wy.size) { val e = Offset((wy[i] - ox) * s + shift.x, (wy[i + 2] - oz) * s + shift.y); drawLine(Color(0xFF5AE0F0), a, e, 3f); a = e; i += 6 } } }
                if (g.hasPin) { val po = Offset((g.pinX - ox) * s + shift.x, (g.pinZ - oz) * s + shift.y); if (po.x in 0f..size.width && po.y in 0f..size.height) { drawCircle(Color.Black, 6.5f, po); drawCircle(Color(0xFF5AE0F0), 4.5f, po) } else edgeArrow(g.pinX - g.mapX, g.pinZ - g.mapZ, Color(0xFF5AE0F0)) }
                for (m in g.mobs) if (!m.dead && m.type.person) { val dear = g.love.close(m.npc); mark(m.x + mdx, m.z + mdz, if (dear) Color(0xFFFF7A9A) else if (m.type == com.spyderrex.sigilwild.game.MobType.SURVIVOR && m.npc?.recruited == false && m.npc?.town == 0L && m.side == 0) Color(0xFFFFC850) else Color(0xFF9AE08A), if (dear) 4f else 3f) }
                for (m in g.mobs) if (!m.dead && m.type.hostile) mark(m.x + mdx, m.z + mdz, if (m.champion) Color(0xFFE05AFF) else Color(0xFFD9473F), if (m.champion) 3.5f else 2f)
                val c = Offset(size.width / 2, size.height / 2); val a = g.camYaw
                drawCircle(Color.Black, 6f, c); drawCircle(Color.White, 4f, c)
                drawLine(Color.White, c, c + Offset(cos(a) * 12f, sin(a) * 12f), 2.5f)
                drawLine(Color(0x66FFFFFF), Offset(size.width / 2, 2f), Offset(size.width / 2, 9f), 2f)
            }
            Text(if (under) "BELOW" else "N", color = if (under) Color(0xFF7AE07A) else Bone, fontSize = 9.sp, modifier = Modifier.align(Alignment.TopCenter).offset(y = if (under) 1.dp else 8.dp))
        }
    }
}

@Composable
internal fun Pill(label: String, col: Color, onClick: () -> Unit) =
    Text(label, color = col, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Glass, RoundedCornerShape(10.dp)).border(1.dp, col.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).clickable { onClick() }.padding(horizontal = 10.dp, vertical = 6.dp))

@Composable
internal fun Messages(h: Hud, modifier: Modifier) {
    Column(modifier.width(300.dp)) {
        for (m in h.messages.takeLast(4)) Text(m, color = Bone, fontSize = 12.sp, fontFamily = FontFamily.Serif, lineHeight = 15.sp, modifier = Modifier.padding(vertical = 1.dp).background(Color(0x66000000), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/** Analog thumb stick. */
@Composable
internal fun Stick(g: Game, modifier: Modifier) {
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
internal fun HoldButton(label: String, size: Int, color: Color, modifier: Modifier = Modifier, small: Boolean = false, onDown: () -> Unit, onUp: () -> Unit = {}) {
    var pressed by remember { mutableStateOf(false) }
    Box(modifier.size(size.dp).background(if (pressed) color.copy(alpha = 0.85f) else color.copy(alpha = 0.45f), CircleShape).border(2.dp, Color(0x88FFFFFF), CircleShape)
        .pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; onDown(); tryAwaitRelease(); pressed = false; onUp() }) },
        contentAlignment = Alignment.Center) { Text(label, color = Color.White, fontSize = if (small) 12.sp else 14.sp, lineHeight = if (small) 13.sp else 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

@Composable
private fun ActionButtons(vm: GameVM, g: Game, h: Hud, modifier: Modifier) {
    // everything fans out around Strike, within a thumb's reach. dx, dy: center, measured from the bottom right corner
    Box(modifier.size(250.dp, 206.dp)) {
        @Composable fun at(dx: Int, dy: Int, size: Int, key: String = "", content: @Composable () -> Unit) = Box(Modifier.align(Alignment.BottomEnd).offset(x = -(dx - size / 2).dp, y = -(dy - size / 2).dp).size(size.dp).mark(key)) { content() }
        at(44, 44, 88, "strike") { HoldButton(h.attackLabel, 88, Color(0xFF8A3A2A), onDown = { g.input.attack = true }, onUp = { g.input.attack = false }) }
        // the world's button: talk, open, climb, board. It never touches what you carry, and it's quiet when there's nothing there
        at(120, 104, 64, "use") {
            val use = h.useLabel
            if (use != null) HoldButton(use, 64, Color(0xFF4A8A3A), onDown = { g.input.taps.add("use") })
            else Box(Modifier.fillMaxSize().border(1.dp, Color(0x22FFFFFF), CircleShape).pointerInput(Unit) { detectTapGestures { } })      // a late tap lands here, not on the world behind it
        }
        val sea = h.sea
        if (sea != null && sea.kind != 0) {
            if (sea.kind == 1) {
                at(138, 34, 64) { HoldButton("Rise", 64, Color(0xFF2A7A9A), onDown = { g.input.jump = true }, onUp = { g.input.jump = false }) }
                at(198, 80, 64) { HoldButton("Sink", 64, Color(0xFF1E4A7A), onDown = { g.input.sink = true }, onUp = { g.input.sink = false }) }
                at(44, 122, 50) { HoldButton(if (sea.lamps) "Lamps\noff" else "Lamps", 50, if (sea.lamps) Color(0xFF9A8A3A) else Color(0xFF3A3A44), small = true, onDown = { vm.audio.click(); vm.post { it.sea.sub.lamps = !it.sea.sub.lamps } }) }
                at(44, 176, 50) { HoldButton("Sonar", 50, Color(0xFF2A6A6A), small = true, onDown = { vm.post { it.sea.sonar() } }) }
            } else {
                if (sea.dive) at(138, 34, 64) { HoldButton("Dive", 64, Color(0xFF1E4A7A), onDown = { vm.post { it.sea.port.dive() } }) }
                sea.auto?.let { ap -> Box(Modifier.align(Alignment.TopEnd).padding(top = 20.dp)) { CardButton(ap, if (ap.startsWith("Sailing")) Color(0xFF7AE07A) else Gold) { vm.audio.click(); vm.post { it.sea.port.goto(it.hasPin) } } } }
            }
            return@Box
        }
        if (h.flying) {
            at(138, 34, 64) { HoldButton("Rise", 64, Color(0xFF3A5A7A), onDown = { g.input.jump = true }, onUp = { g.input.jump = false }) }
            at(192, 84, 58) { HoldButton("Sink", 58, Color(0xFF4A4A6A), onDown = { g.input.sink = true }, onUp = { g.input.sink = false }) }
            h.autopilot?.let { ap -> Box(Modifier.align(Alignment.TopEnd).padding(top = 20.dp)) { CardButton(ap, if (ap.startsWith("Flying")) Color(0xFF7AE07A) else Gold) { vm.audio.click(); vm.post { it.craft.auto = !it.craft.auto; it.craft.landing = false } } } }
            return@Box
        }
        at(138, 34, 64, "jump") { HoldButton("Jump", 64, Color(0xFF3A5A7A), onDown = { g.input.jump = true }, onUp = { g.input.jump = false }) }
        if (sea != null) at(188, 92, 58) { HoldButton("Dive", 58, Color(0xFF1E4A7A), onDown = { g.input.sink = true }, onUp = { g.input.sink = false }) }
        else at(188, 92, 54, "dodge") { HoldButton("Dodge", 54, if (h.dodgeReady) Color(0xFF5A5A6A) else Color(0xFF2A2A30), small = true, onDown = { g.input.taps.add("dodge") }) }
        // what's in your hand has a button of its own, only while you hold something
        h.item?.let { hand -> at(206, 32, 60, "hand") { HandButton(vm, g, hand) } }
        // three spells within reach; the rest are on the wheel
        h.spells.getOrNull(0)?.let { (s, r) -> if (s != null) at(48, 134, 62, "cast") { SpellButton(vm, g, 0, s, r, 62, h.mana) } }
        h.spells.getOrNull(1)?.let { (s, r) -> if (s != null) at(170, 152, 46) { SpellButton(vm, g, 1, s, r, 46, h.mana) } }
        h.spells.getOrNull(2)?.let { (s, r) -> if (s != null) at(222, 142, 46) { SpellButton(vm, g, 2, s, r, 46, h.mana) } }
        // the Threadburst gauge fills around its button, which glows when it's ready
        val full = h.burst >= 100f
        if (h.burst > 0.5f) at(112, 172, 56) {
            HoldButton(if (full) h.burstName else "${h.burst.toInt()}%", 56, if (full) Color(0xFFE0A020) else Color(0xFF3A3420), small = true, onDown = { g.input.taps.add("burst") })
            Canvas(Modifier.fillMaxSize()) { drawArc(if (full) Color(0xFFFFF0B0) else Color(0xFFE8C46A), -90f, 3.6f * h.burst, false, style = Stroke(if (full) 9f else 6f)) }
        }
    }
}

/** The thing in your hand: tap to use it, ✕ to put it away. */
@Composable
private fun HandButton(vm: GameVM, g: Game, hand: Game.ItemAct) {
    var pressed by remember { mutableStateOf(false) }
    val col = if (hand.ready) Color(0xFF9A7A2A) else Color(0xFF3A3830)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(col.copy(alpha = if (pressed) 0.95f else 0.6f), CircleShape).border(2.dp, if (hand.ready) Gold else Color(0x55FFFFFF), CircleShape)
            .pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; g.input.taps.add("item"); tryAwaitRelease(); pressed = false }) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(vm.icon(hand.id), I.name(hand.id), modifier = Modifier.size(26.dp), filterQuality = FilterQuality.None)
            Text(hand.label, color = Color.White, fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (hand.n > 1) Text("${hand.n}", color = Color.White, fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp))
        Box(Modifier.align(Alignment.TopStart).offset(x = (-14).dp, y = (-10).dp).size(30.dp).clickable { vm.audio.click(); vm.post { it.putAway() } }, contentAlignment = Alignment.Center) {
            Text("✕", color = Color.White, fontSize = 11.sp, lineHeight = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.background(Color(0xDD5A2A2A), CircleShape).size(20.dp).padding(top = 3.dp))
        }
    }
}

/** Quick access: a small tab that opens into eight slots you choose. It closes by itself, so nothing is ever tapped by accident. */
@Composable
private fun QuickAccess(vm: GameVM, g: Game, h: Hud, modifier: Modifier) {
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    var touched by remember { mutableIntStateOf(0) }
    if (!vm.quickOpen) {
        Row(modifier.mark("quick").background(Glass, RoundedCornerShape(12.dp)).border(1.dp, Color(0x66E8C46A), RoundedCornerShape(12.dp)).clickable { vm.audio.click(); vm.quickOpen = true; touched++ }.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("▴ Quick", color = Gold, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
        }
        return
    }
    if (!vm.quickPinned) LaunchedEffect(touched) { delay(6000); vm.quickOpen = false }
    Column(modifier.background(Color(0xCC0E1118), RoundedCornerShape(10.dp)).border(1.dp, Color(0x66E8C46A), RoundedCornerShape(10.dp)).padding(4.dp)) {
        Row(Modifier.width(373.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (h.item != null) "In hand: ${I.name(h.item.id)}. Tap it again to put it away." else "Tap to eat, drink, wear or hold.", color = Dim, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 4.dp))
            Text("Choose items", color = Gold, fontSize = 11.sp, lineHeight = 13.sp, modifier = Modifier.clickable { vm.audio.click(); vm.openMenu(Menu.PACK) }.padding(horizontal = 8.dp, vertical = 5.dp))
            if (!vm.quickPinned) Text("▾ Close", color = Bone, fontSize = 11.sp, lineHeight = 13.sp, modifier = Modifier.clickable { vm.audio.click(); vm.quickOpen = false }.padding(horizontal = 8.dp, vertical = 5.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 0 until 8) Box(Modifier.mark("q$i")) { Slot(vm, g.inv, i, 44, selected = h.item != null && h.selected == i) {
                touched++
                if (g.inv.counts[i] > 0) {
                    vm.audio.click()
                    val d = I.def(g.inv.ids[i]); val stay = d.kind == Kind.FOOD || d.kind == Kind.POTION
                    vm.post { it.quickTap(i) }
                    // something to hold: the tray gets out of the way so you can use it
                    if (!stay && !vm.quickPinned) vm.quickOpen = false
                } else vm.openMenu(Menu.PACK)
            } }
        }
    }
}

@Composable
private fun Slot(vm: GameVM, inv: Inventory, i: Int, size: Int, selected: Boolean = false, onClick: () -> Unit) {
    // read the tick here so this slot redraws as its contents change (the inventory object itself never changes)
    @Suppress("UNUSED_VARIABLE") val live = vm.tick
    val id = inv.ids[i]; val n = inv.counts[i]
    ItemBox(vm, if (n > 0) id else 0, n, inv.meta[i], inv.wear[i], size, selected, onClick = onClick)
}

@Composable
fun ItemBox(vm: GameVM, id: Int, n: Int, meta: Int, wear: Int, size: Int, selected: Boolean = false, placeholder: String = "", onClick: (() -> Unit)? = null) {
    @Suppress("UNUSED_VARIABLE") val live = vm.tick
    // flash when something arrives in this slot
    val flash = remember { androidx.compose.animation.core.Animatable(0f) }
    val last = remember { intArrayOf(n, id) }
    LaunchedEffect(id, n) {
        val grew = id != 0 && (n > last[0] || id != last[1])
        last[0] = n; last[1] = id
        if (grew) { flash.snapTo(1f); flash.animateTo(0f, androidx.compose.animation.core.tween(650)) }
    }
    val gear = id != 0 && Gear.isGear(id)
    val rc = if (gear) Color(Rarity.colors[Gear.rarity(meta)]) else Color(0x44FFFFFF)
    val border = if (selected) Gold else if (gear && Gear.rarity(meta) > 0) rc.copy(alpha = 0.9f) else Color(0x44FFFFFF)
    Box(Modifier.size(size.dp).graphicsLayer { val f = flash.value; scaleX = 1f + f * 0.18f; scaleY = 1f + f * 0.18f }.background(if (flash.value > 0.01f) Gold.copy(alpha = 0.25f + flash.value * 0.5f) else if (selected) Color(0x88E8C46A) else if (gear && Gear.rarity(meta) > 0) rc.copy(alpha = 0.16f) else Color(0x66000000), RoundedCornerShape(6.dp)).border(if (selected || (gear && Gear.rarity(meta) > 0)) 2.dp else 1.dp, border, RoundedCornerShape(6.dp)).then(if (onClick != null) Modifier.clickable { onClick() } else Modifier), contentAlignment = Alignment.Center) {
        if (id != 0) {
            Image(vm.icon(id), I.name(id), modifier = Modifier.size((size * 0.72f).dp), filterQuality = FilterQuality.None)
            if (n > 1) Text("$n", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp))
            if (gear && Gear.upgrade(meta) > 0) Text("+${Gear.upgrade(meta)}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).padding(end = 2.dp))
            if (gear && Gear.affix(meta) != 0) Text("✦", color = Aether, fontSize = 8.sp, modifier = Modifier.align(Alignment.TopStart).padding(start = 3.dp))
            val dur = Gear.durability(id, meta)
            if (dur > 0 && wear > 0) Box(Modifier.align(Alignment.BottomStart).padding(start = 4.dp, bottom = 3.dp).width(((size - 10) * (1f - wear / dur.toFloat()).coerceIn(0f, 1f)).dp).height(2.dp).background(if (wear > dur * 0.8f) Color(0xFFE06A4A) else Color(0xFF6AE06A)))
        } else if (placeholder.isNotEmpty()) Text(placeholder, color = Color(0x55FFFFFF), fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

/** Name, rarity and stats for a piece of gear (or any item). */
@Composable
private fun ItemDetail(g: Game, id: Int, meta: Int, wear: Int, compare: Boolean = true) {
    val d = I.def(id)
    val gear = Gear.isGear(id)
    Text(if (gear) Gear.name(id, meta) else d.name, color = if (gear) Color(Rarity.colors[Gear.rarity(meta)]) else Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    if (gear) {
        for (line in Gear.describe(id, meta)) Text(line, color = if (line.startsWith("✦")) Aether else Bone, fontSize = 12.sp, lineHeight = 15.sp)
        val dur = Gear.durability(id, meta)
        if (dur > 0) Text("Durability ${dur - wear} / $dur", color = if (wear > dur * 0.8f) Color(0xFFE06A4A) else Dim, fontSize = 11.sp)
        if (compare) {
            val k = d.slot
            val eq = g.equip[k]
            if (eq != 0) {
                val delta = Gear.score(id, meta) - Gear.score(eq, g.equipMeta[k])
                Text(if (delta >= 0) "▲ better than your ${I.name(eq)} (+${delta.toInt()})" else "▼ worse than your ${I.name(eq)} (${delta.toInt()})", color = if (delta >= 0) Color(0xFF7AD86A) else Color(0xFFD08080), fontSize = 11.sp)
            } else Text("Nothing worn in this slot.", color = Color(0xFF7AD86A), fontSize = 11.sp)
        }
    } else {
        val extra = buildList {
            if (d.damage > 0) add("Damage ${d.damage}"); if (d.tier > 0) add("Tier ${d.tier}")
            if (d.hunger > 0) add("Food +${d.hunger}"); if (d.thirst > 0) add("Water +${d.thirst}"); if (d.heal > 0) add("Heals ${d.heal}"); if (d.mana > 0) add("Will +${d.mana}")
        }
        if (extra.isNotEmpty()) Text(extra.joinToString("  ·  "), color = Bone, fontSize = 12.sp)
    }
    if (d.desc.isNotEmpty()) Text(d.desc, color = Dim, fontSize = 11.sp, fontStyle = FontStyle.Italic, lineHeight = 14.sp)
}

// ===================================================================== menus
@Composable
internal fun FullPanel(title: String, onClose: () -> Unit, head: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Panel).blockTouches().statusBarsPadding().navigationBarsPadding().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = if (head == null) Modifier.weight(1f) else Modifier.padding(end = 14.dp))
            head?.invoke(this)
            TextButton(onClick = onClose, modifier = Modifier.mark("close")) { Text("Close", fontSize = 16.sp) }
        }
        content()
    }
}

@Composable
private fun PackMenu(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    var sel by remember { mutableIntStateOf(-1) }
    // trading places: the item waiting for you to choose where it goes
    var trade by remember { mutableIntStateOf(-1) }
    val st = remember { DragState() }
    // choosing several things to put away: the slots tapped so far
    var picks by remember { mutableStateOf<Set<Int>?>(null) }
    FullPanel("Pack", onClose = { vm.closeMenu() }, head = {
            for ((i, n) in listOf("With you", "In your chests").withIndex()) Text(n, color = if (vm.packTab == i) Gold else Dim, fontWeight = if (vm.packTab == i) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, modifier = Modifier.clickable { vm.audio.click(); vm.packTab = i; sel = -1; trade = -1; picks = null }.padding(horizontal = 10.dp, vertical = 5.dp))
            Spacer(Modifier.weight(1f))
            // finding something always looks everywhere
            SearchBox(vm.storeSearch) { vm.storeSearch = it; if (it.isNotEmpty()) vm.packTab = 1 }
        }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        if (vm.packTab == 1) { StoresPage(vm, g); return@FullPanel }
        DragLayer(vm, st) { Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(392.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pk = picks
                    if (pk != null) {
                        Text(if (pk.isEmpty()) "Tap everything you want to put away." else "${pk.size} chosen.", color = Aether, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        if (pk.isNotEmpty()) { CardButton("⇩ Stash these", Color(0xFF9AE08A)) { vm.audio.click(); vm.post { it.stashThese(pk.sorted()) }; picks = null }; Spacer(Modifier.width(6.dp)) }
                        CardButton("Cancel", Color(0xFFB8B0A0)) { vm.audio.click(); picks = null }
                    } else {
                        val camp = g.campStores().isNotEmpty()
                        Text(if (camp) "Tap for more, or drag." else "Drag to move or wear. Tap to see what it is.", color = Dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        if (camp) { CardButton("⇩ Stash all", Color(0xFF9AE08A)) { vm.audio.click(); vm.post { it.stashInCamp() }; sel = -1 }; Spacer(Modifier.width(5.dp)); CardButton("⇩ Choose…", Color(0xFF9AE08A)) { vm.audio.click(); picks = emptySet(); sel = -1; trade = -1 }; Spacer(Modifier.width(5.dp)) }
                        CardButton("Sort", Gold) { vm.audio.click(); vm.post { it.sortPack() }; sel = -1 }
                    }
                }
                for (row in 0 until 4) {
                    val quick = row == 0
                    if (row < 2) Text(if (quick) "Quick access" + (if (trade >= 8) ": tap the one to trade with" else "") else if (trade in 0..7) "Pack: tap the one to trade with" else "Pack", color = if (quick) Gold else Bone, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                    val lit = trade >= 0 && quick == (trade >= 8)
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 1.dp).then(if (quick || lit) Modifier.background(if (lit) Color(0x55E8C46A) else Color(0x22E8C46A), RoundedCornerShape(6.dp)) else Modifier)) {
                        for (c in 0 until 8) { val i = row * 8 + c
                            DragSlot(vm, st, 0, i, 42, if (g.inv.counts[i] > 0) g.inv.ids[i] else 0, g.inv.counts[i], g.inv.meta[i], g.inv.wear[i], sel == i || trade == i || picks?.contains(i) == true) {
                                val tr = trade; val pk = picks
                                if (pk != null) { if (g.inv.counts[i] > 0) { vm.audio.click(); picks = if (i in pk) pk - i else pk + i }; return@DragSlot }
                                if (tr >= 0) { if ((tr >= 8) != (i >= 8)) { vm.audio.click(); vm.post { it.inv.swap(tr, i) }; sel = i }; trade = -1 } else sel = if (sel == i) -1 else i
                            }
                        }
                    }
                }
                Text("Equipped", color = Gold, fontSize = 11.sp, lineHeight = 13.sp, modifier = Modifier.padding(top = 3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (k in 0 until GSlot.COUNT) DragSlot(vm, st, 2, k, 42, g.equip[k], 1, g.equipMeta[k], g.equipWear[k], false, GSlot.names[k]) { vm.openMenu(Menu.HERO) }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (sel >= 0 && g.inv.counts[sel] > 0) {
                    val id = g.inv.ids[sel]; val d = I.def(id)
                    ItemDetail(g, id, g.inv.meta[sel], g.inv.wear[sel])
                    Spacer(Modifier.height(6.dp))
                    val s = sel
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { vm.post { it.holdInHand(s) }; vm.closeMenu() }) { Text(if (I.isPlaceable(id)) "Place it" else "Hold in hand") }
                        if (d.slot != GSlot.NONE) Button(onClick = { vm.post { it.equipFrom(s) }; sel = -1 }) { Text(if (d.slot == GSlot.WEAPON) "Wield" else "Equip") }
                        if (d.kind == Kind.FOOD || d.kind == Kind.POTION) OutlinedButton(onClick = { vm.post { it.useFromPack(s) } }) { Text(if (d.kind == Kind.POTION || (d.thirst > 0 && d.hunger == 0)) "Drink" else "Eat", color = Bone) }
                        if (g.inv.counts[sel] > 1) OutlinedButton(onClick = { vm.post { it.splitStack(0, s) } }) { Text("Split", color = Bone) }
                    }
                    if (g.campStores().isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 5.dp)) { CardButton("⇩ Stash this in camp", Color(0xFF9AE08A)) { vm.audio.click(); vm.post { it.stashThese(listOf(s)) }; sel = -1 } }
                    // quick access: put it there, take it out, or trade it for something else
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        if (s >= 8) CardButton("＋ Add to quick access", Gold) { vm.audio.click(); if ((0..7).any { g.inv.counts[it] <= 0 }) { vm.post { it.toQuick(s) }; sel = -1 } else trade = s }
                        else { CardButton("－ Remove from quick access", Gold) { vm.audio.click(); vm.post { it.fromQuick(s) }; sel = -1 }; CardButton("⇄ Swap", Color(0xFF9AC8E8)) { vm.audio.click(); trade = s } }
                    }
                    if (trade >= 0) Text(if (trade >= 8) "Quick access is full. Tap the item in it that this should trade places with." else "Tap the thing in your pack that should take its place.", color = Aether, fontSize = 12.sp, lineHeight = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (Gear.isGear(id)) TextButton(onClick = { vm.post { it.salvage(s) }; sel = -1 }) { Text("Salvage") }
                        TextButton(onClick = { vm.post { it.dropSlot(s) }; sel = -1 }) { Text("Discard", color = Color(0xFFD08080)) }
                    }
                    if (I.isPlaceable(id)) Text("Place it puts it in your hand and closes the pack: aim where it should go (a gold outline shows the spot) and tap the gold Place button. The ✕ on it puts the thing away again.", color = Dim, fontSize = 11.sp)
                    if (Gear.isGear(id)) Text("Salvage at a Workbench: " + Gear.salvage(id, g.inv.meta[sel]).joinToString(", ") { (rid, n) -> "$n ${I.name(rid)}" }, color = Dim, fontSize = 11.sp)
                } else {
                    Text("Your pack", color = Gold, fontWeight = FontWeight.Bold)
                    Text("The gold row is your quick access: the eight things the Quick button opens. Tap anything to add it, take it out or swap it, or just drag it there.", color = Bone, fontSize = 12.sp, lineHeight = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Weapons, armor, shields and charms have a rarity, shown by their border:", color = Dim, fontSize = 12.sp)
                    Row { for (r in 0 until 5) Text(Rarity.names[r] + "  ", color = Color(Rarity.colors[r]), fontSize = 12.sp) }
                    Text("✦ marks a magical trait. +N is how far it has been reinforced.", color = Dim, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Tap gear and Equip it, or open Hero to see everything you wear, reinforce it and enchant it.", color = Dim, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    if (g.campStores().isNotEmpty()) { Text("Stash all puts everything except your quick access into your chests and stockpile, each thing beside others of its kind. Choose… lets you pick what goes. Or tap one thing and stash just that. It all still counts for crafting and building at home.\n\nLooking for something? In your chests (above) lists everything you've stored and where it is.", color = Dim, fontSize = 12.sp); Spacer(Modifier.height(8.dp)) }
                    Text("${g.inv.free()} empty slots", color = Bone, fontSize = 12.sp)
                }
            }
        } }
    }
}

/** A search field with a ✕ to clear it. */
@Composable
internal fun SearchBox(value: String, onChange: (String) -> Unit) {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    Row(Modifier.width(170.dp).background(Color(0x33FFFFFF), RoundedCornerShape(12.dp)), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.text.BasicTextField(value = value, onValueChange = { onChange(it.take(20)) }, singleLine = true,
            // Done puts the keyboard away so you can see what was found
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focus.clearFocus() }),
            textStyle = androidx.compose.ui.text.TextStyle(color = Bone, fontSize = 13.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(Gold),
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 7.dp),
            decorationBox = { inner -> if (value.isEmpty()) Text("Search…", color = Dim, fontSize = 13.sp); inner() })
        if (value.isNotEmpty()) Text("✕", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(end = 4.dp).size(28.dp).background(Gold, CircleShape).clickable { onChange(""); focus.clearFocus() }.padding(top = 4.dp))
    }
}

private val craftTabs = listOf("All", "Weapons", "Armor", "Tools", "Food", "Building", "Magic")
private fun craftCategory(id: Int): Int {
    val d = I.def(id)
    return when {
        d.slot == GSlot.WEAPON || id == I.ARROW -> 1
        d.slot != GSlot.NONE -> 2
        d.kind == Kind.TOOL -> 3
        d.kind == Kind.FOOD || d.kind == Kind.POTION -> 4
        d.kind == Kind.BLOCK -> 5
        id == I.CHART || id == com.spyderrex.sigilwild.engine.B.MOONBLOOM || d.kind == Kind.WAND -> 6
        else -> 3
    }
}

@Composable
private fun CraftMenu(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    val st = vm.craftStation
    FullPanel(if (st >= 0) "Crafting at the ${Recipes.stationNames[st]}" else "Craft", onClose = { vm.craftStation = -1; vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) { for ((i, n) in craftTabs.withIndex()) Text(n, color = if (vm.craftTab == i) Gold else Dim, fontWeight = if (vm.craftTab == i) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp, modifier = Modifier.clickable { vm.craftTab = i }.padding(horizontal = 9.dp, vertical = 6.dp)) }
            SearchBox(vm.craftSearch) { vm.craftSearch = it }
        }
        if (g.atCamp() || g.campStores().isNotEmpty()) Text("In camp: materials in your chests and stockpile count too.", color = Color(0xFF9AE08A), fontSize = 11.sp)
        CraftList(vm, g, Modifier.fillMaxSize(), vm.craftTab)
    }
}

@Composable
private fun CraftList(vm: GameVM, g: Game, modifier: Modifier, tab: Int) {
    val stations = remember(vm.tick / 10) { g.stationsNear() }
    Column(modifier) {
        Text("Nearby: " + stations.sorted().joinToString(", ") { Recipes.stationNames[it] } + if (Recipes.BENCH !in stations) "   (build a Workbench for more)" else "", color = Dim, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        val focus = vm.craftStation
        val want = vm.craftItemFocus
        val q = vm.craftSearch.trim().lowercase()
        // what could be made from what you have, parts and all
        val chains = remember(vm.tick / 8, stations) { val have = g.making.stock(); val m = HashMap<com.spyderrex.sigilwild.game.Recipe, com.spyderrex.sigilwild.game.Making.Chain>(); for (r in Recipes.all) if (r.station in stations && !r.inputs.all { (id, n) -> (have[id] ?: 0) >= n }) g.making.chain(r, 1, stations, have)?.let { m[r] = it }; m }
        val list = Recipes.all.filter { if (q.isNotEmpty()) I.name(it.out).lowercase().contains(q) else (tab == 0 || craftCategory(it.out) == tab || it.out == want) }.sortedWith(compareBy({ if (want != 0 && it.out == want) 0 else 1 }, { if (focus >= 0 && it.station == focus) 0 else 1 }, { !g.canCraft(it, stations) && it !in chains }, { it.station !in stations }, { it.station }))
        LazyColumn(Modifier.fillMaxSize()) {
            items(list) { r ->
                @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
                val ok = g.canCraft(r, stations); val chain = if (ok) null else chains[r]
                val here = r.station in stations
                val flash = remember { androidx.compose.animation.core.Animatable(0f) }
                val scope = rememberCoroutineScope()
                fun doCraft(n: Int) { vm.audio.click(); if (chain != null) vm.post { it.making.make(chain) } else vm.post { it.craftMany(r, n) }; scope.launch { flash.snapTo(1f); flash.animateTo(0f, androidx.compose.animation.core.tween(600)) } }
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (flash.value > 0.01f) Color(0xFF7AD86A).copy(alpha = flash.value * 0.5f) else if (ok || chain != null) Color(0x332A4A2A) else Color(0x22000000), RoundedCornerShape(6.dp)).border(if (want != 0 && r.out == want) 2.dp else 0.dp, if (want != 0 && r.out == want) Color(0xFF5AE0F0) else Color.Transparent, RoundedCornerShape(6.dp)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(vm.icon(r.out), null, Modifier.size(30.dp), filterQuality = FilterQuality.None)
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${I.name(r.out)}" + (if (r.count > 1) " x${r.count}" else ""), color = if (ok || chain != null) Bone else Dim, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        if (Gear.isGear(r.out)) Text(Gear.describe(r.out, 0).drop(1).take(2).joinToString("  ·  "), color = Dim, fontSize = 10.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            for ((id, n) in r.inputs) {
                                Image(vm.icon(id), null, Modifier.size(16.dp), filterQuality = FilterQuality.None)
                                val hv = g.craftHave(id)
                                Text(" $hv/$n  ", color = if (hv >= n) Bone else Color(0xFFD08080), fontSize = 11.sp)
                            }
                            if (!here) Text("needs a " + Recipes.stationNames[r.station], color = Gold, fontSize = 11.sp)
                        }
                        if (chain != null) Text("Makes ${chain.before()} first, from what you have", color = Color(0xFF9AE08A), fontSize = 11.sp)
                    }
                    Button(onClick = { doCraft(1) }, enabled = ok || chain != null, modifier = Modifier.mark(if (r.out == g.tutor.want) "make" else ""), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text("Craft", fontSize = 12.sp) }
                    Spacer(Modifier.width(4.dp))
                    if (chain == null && !ok && r.inputs.any { (id, n) -> g.craftHave(id) < n }) ListButton(vm, g, "make|${r.out}", I.name(r.out))
                    else OutlinedButton(onClick = { doCraft(5) }, enabled = ok, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) { Text("×5", fontSize = 12.sp, color = Bone) }
                }
            }
        }
    }
}

@Composable
private fun HeroMenu(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    var tab by remember { mutableIntStateOf(0) }
    var slot by remember { mutableIntStateOf(GSlot.WEAPON) }
    LaunchedEffect(Unit) { vm.seenSkillUps = g.skillUps }
    FullPanel("${g.hero.name}  ·  ${g.hero.calling.title}  ·  level ${g.level}", onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row(verticalAlignment = Alignment.CenterVertically) {
            for ((i, n) in listOf("Equipment", "Skills").withIndex()) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.clickable { tab = i }.padding(horizontal = 10.dp, vertical = 6.dp))
            Spacer(Modifier.weight(1f))
            Text("Change look", color = Dim, fontSize = 12.sp, modifier = Modifier.clickable { vm.startLookEdit() }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        Text(g.hero.calling.perks.joinToString("  ·  "), color = Color(0xFF000000 or g.hero.calling.accent), fontSize = 11.sp)
        if (tab == 0) Row(Modifier.fillMaxSize()) {
            // the paper doll
            Column(Modifier.width(200.dp).verticalScroll(rememberScrollState())) {
                for (k in 0 until GSlot.COUNT) {
                    val id = g.equip[k]
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (slot == k) Color(0x33E8C46A) else Color(0x22000000), RoundedCornerShape(6.dp)).clickable { slot = k }.padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        ItemBox(vm, id, 1, g.equipMeta[k], g.equipWear[k], 42, slot == k, GSlot.names[k]) { slot = k }
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(GSlot.names[k], color = Dim, fontSize = 10.sp)
                            Text(if (id != 0) Gear.name(id, g.equipMeta[k]) else "—", color = if (id != 0) Color(Rarity.colors[Gear.rarity(g.equipMeta[k])]) else Dim, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            // totals
            val s = g.gs
            Column(Modifier.width(170.dp).verticalScroll(rememberScrollState())) {
                Text("ATTRIBUTES", color = Gold, fontSize = 12.sp)
                @Composable fun stat(n: String, v: String) = Row { Text(n, color = Dim, fontSize = 12.sp, modifier = Modifier.weight(1f)); Text(v, color = Bone, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                stat("Life", "${g.hp.toInt()} / ${g.maxHp}")
                stat("Will", "${g.mana.toInt()} / ${g.maxMana}")
                stat("Weapon", if (s.wclass == 0) "Fists" else WClass.names[s.wclass])
                stat("Damage", "%.0f".format(s.damage))
                stat("Attacks / s", "%.1f".format(1f / s.interval))
                stat("Critical", "%.0f%%".format(s.crit * 100))
                stat("Armor", "%.1f".format(s.armor))
                stat("Damage taken", "-%.0f%%".format(g.armorHolds() * 100))
                if (s.block > 0f) stat("Block", "%.0f%%".format(s.block * 100))
                stat("Spell power", "x%.2f".format(g.wandPower()))
                if (s.move != 0f) stat("Speed", "%+.0f%%".format(s.move * 100))
                stat("Warmth", "${s.warmth.toInt()}")
                if (s.lifesteal > 0f) stat("Lifesteal", "%.0f%%".format(s.lifesteal * 100))
                if (s.fire > 0f) stat("Fire", "+%.0f%%".format(s.fire * 100))
                if (s.slow > 0f) stat("Frost", "slows")
                if (s.vsAnimal > 0f) stat("vs animals", "+%.0f%%".format(s.vsAnimal * 100))
                if (s.vsHollow > 0f) stat("vs unraveled", "+%.0f%%".format(s.vsHollow * 100))
            }
            Spacer(Modifier.width(10.dp))
            // the selected slot: details, smithing, and what you could wear instead
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val id = g.equip[slot]
                if (id != 0) {
                    val m = g.equipMeta[slot]
                    ItemDetail(g, id, m, g.equipWear[slot], compare = false)
                    val st = remember(vm.tick / 10) { g.stationsNear() }
                    val forge = g.forgeStation(id)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val cost = Gear.upgradeCost(id, m)
                        val can = forge in st && g.canPay(cost) && Gear.upgrade(m) < Gear.MAX_UPGRADE
                        Button(onClick = { vm.post { it.reinforce(true, slot) } }, enabled = can, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) { Text("Reinforce", fontSize = 12.sp) }
                        CostRow(vm, g, cost)
                        if (!g.canPay(cost) && Gear.upgrade(m) < Gear.MAX_UPGRADE) ListButton(vm, g, "up|$slot", "Reinforcing your ${I.name(id).lowercase()}")
                    }
                    if (g.equipWear[slot] > 0) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val cost = Gear.repairCost(id)
                        OutlinedButton(onClick = { vm.post { it.repair(true, slot) } }, enabled = forge in st && g.canPay(cost), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) { Text("Repair", fontSize = 12.sp, color = Bone) }
                        CostRow(vm, g, cost)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { vm.post { it.enchant(true, slot) } }, enabled = Recipes.ALTAR in st && g.canPay(Gear.enchantCost), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) { Text(if (Gear.affix(m) == 0) "Enchant" else "Re-enchant", fontSize = 12.sp, color = Aether) }
                        CostRow(vm, g, Gear.enchantCost)
                    }
                    Text("Reinforce at a ${Recipes.stationNames[forge]}. Enchant at a Sanctum altar." + (if (forge !in st) "  (none nearby)" else ""), color = Dim, fontSize = 10.sp)
                    TextButton(onClick = { vm.post { it.unequip(slot) } }) { Text("Take off") }
                } else Text("Nothing in your ${GSlot.names[slot].lowercase()} slot.", color = Dim, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                val options = (0 until g.inv.size).filter { g.inv.counts[it] > 0 && I.def(g.inv.ids[it]).slot == slot }
                Text(if (options.isEmpty()) "Nothing in your pack fits here." else "FROM YOUR PACK", color = Gold, fontSize = 11.sp)
                for (i in options) {
                    val oid = g.inv.ids[i]; val om = g.inv.meta[i]
                    val delta = Gear.score(oid, om) - (if (id != 0) Gear.score(id, g.equipMeta[slot]) else 0f)
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(Color(0x22000000), RoundedCornerShape(6.dp)).clickable { vm.post { it.equipFrom(i) } }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ItemBox(vm, oid, 1, om, g.inv.wear[i], 34) { vm.post { it.equipFrom(i) } }
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Gear.name(oid, om), color = Color(Rarity.colors[Gear.rarity(om)]), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(Gear.describe(oid, om).drop(1).take(2).joinToString("  ·  "), color = Dim, fontSize = 10.sp)
                        }
                        Text(if (delta >= 0) "▲${delta.toInt()}" else "▼${(-delta).toInt()}", color = if (delta >= 0) Color(0xFF7AD86A) else Color(0xFFD08080), fontSize = 12.sp)
                    }
                }
            }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Text("Skills grow as you use them: fight with a weapon to train it, take blows in armor to train Guard, cast to train Sorcery, and gather, cook, fish and hunt to train Survival.", color = Dim, fontSize = 12.sp)
            for (sk in Skill.entries) {
                val xp = g.skillXp[sk.ordinal]; val lv = Skill.level(xp)
                val a = Skill.need(lv); val b = Skill.need(lv + 1)
                Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).padding(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sk.title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.width(120.dp))
                        Text("Level $lv", color = Bone, fontSize = 13.sp, modifier = Modifier.width(70.dp))
                        Box(Modifier.weight(1f).height(6.dp).background(Color(0x55000000), RoundedCornerShape(3.dp))) { Box(Modifier.fillMaxHeight().fillMaxWidth(if (lv >= 50) 1f else ((xp - a).toFloat() / (b - a)).coerceIn(0f, 1f)).background(Gold, RoundedCornerShape(3.dp))) }
                    }
                    Text(sk.desc, color = Dim, fontSize = 11.sp)
                    Row { for ((need, txt) in sk.perks) Text((if (lv >= need) "● " else "○ ") + "$need: $txt   ", color = if (lv >= need) Aether else Color(0xFF5A5A60), fontSize = 10.sp, lineHeight = 13.sp, modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun CostRow(vm: GameVM, g: Game, cost: List<Pair<Int, Int>>) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    Row(verticalAlignment = Alignment.CenterVertically) {
        for ((id, n) in cost) {
            Image(vm.icon(id), null, Modifier.size(16.dp), filterQuality = FilterQuality.None)
            val hv = g.craftHave(id)
            Text(" $hv/$n  ", color = if (hv >= n) Bone else Color(0xFFD08080), fontSize = 11.sp)
        }
    }
}

/** Your companions and your herd: how close you are, where they are, and a whistle for each. */
@Composable
private fun AnimalsTab(vm: GameVM, g: com.spyderrex.sigilwild.game.Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val w = g.wild; val friends = w.friends; val herd = w.herd
    if (friends.isEmpty() && herd.isEmpty()) {
        Text("No animals yet.", color = Bone, fontSize = 15.sp)
        Text("Wild cats and stray hounds wander the meadows and forests, otters live by rivers and ponds, and Striders run on open ground. Hold out what they like, stand still, and let them come to you. Two or three meals and they're yours.\n\nCats and otters: any fish.  Hounds: any meat.  Striders: berries, wheat or bread.\n\nRams and duskfowl can be led home with wheat or seeds, for wool and eggs. A fence keeps them in; so does a Pasture (Build menu).", color = Dim, fontSize = 13.sp, lineHeight = 19.sp)
        return
    }
    @Composable fun row(m: com.spyderrex.sigilwild.game.Mob) {
        var name by remember(m.id, m.petName) { mutableStateOf(m.petName) }
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.text.BasicTextField(value = name, onValueChange = { name = it.take(14) }, singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(Gold),
                        textStyle = androidx.compose.ui.text.TextStyle(color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp), modifier = Modifier.width(120.dp).background(Color(0x33000000), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 3.dp))
                    if (name.trim() != m.petName && name.isNotBlank()) Text("Save name", color = Gold, fontSize = 12.sp, modifier = Modifier.clickable { val n = name; vm.audio.click(); vm.post { it.wild.rename(m, n) } }.padding(horizontal = 8.dp, vertical = 4.dp))
                    else Text("  ${m.type.title.substringAfterLast(' ')}  ${w.heartsOf(m)}", color = Color(0xFFFFA8C0), fontSize = 13.sp)
                }
                Text(w.where(m).replaceFirstChar { it.uppercase() } + (if (m.herd) "" else "  ·  health ${maxOf(0, m.hp)}/${m.maxHp}"), color = Aether, fontSize = 12.sp)
                Text(w.helps(m.type), color = Dim, fontSize = 11.sp)
            }
            val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
            OutlinedButton(onClick = { vm.audio.click(); vm.post { it.wild.call(m) }; vm.closeMenu() }, contentPadding = pad) { Text("Call", color = Bone, fontSize = 12.sp) }
            Spacer(Modifier.width(6.dp))
            if (g.hasHome) OutlinedButton(onClick = { vm.audio.click(); vm.post { it.wild.sendHome(m) } }, contentPadding = pad) { Text("Send home", color = Bone, fontSize = 12.sp) }
        }
    }
    if (friends.isNotEmpty()) { Text("COMPANIONS", color = Gold, fontSize = 13.sp); for (m in friends) row(m); Text("Once a day, hold a companion's favorite food and tap Treat. Tap a name to change it.", color = Dim, fontSize = 12.sp); Spacer(Modifier.height(10.dp)) }
    if (herd.isNotEmpty()) { Text("HERD  ·  ${herd.size}", color = Gold, fontSize = 13.sp); for (m in herd) row(m) }
}

@Composable
private fun JournalMenu(vm: GameVM) {
    val g = vm.game ?: return
    var tab by vm::journalTab
    FullPanel("Journal", onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        val tabs = rememberScrollState(); var tabX by remember { mutableStateOf(-1f) }
        LaunchedEffect(tab, tabX) { if (tabX >= 0f) tabs.animateScrollTo((tabX - tabs.viewportSize * 0.4f).toInt().coerceAtLeast(0)) }
        Row(Modifier.horizontalScroll(tabs)) { for ((i, n) in listOf("Quests", "Needs", "Camp", "Animals", "Bestiary", "Tablets", "Riddles", "The World", "Log", "Cities", "Family", "Business", "Realms", "Stars", "Works", "Space", "Peoples", "Sea", "Colonies", "Ships").withIndex().sortedBy { if (it.index >= 9) 2f + (it.index - 8) * 0.1f else it.index.toFloat() }) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, modifier = (if (tab == i) Modifier.onGloballyPositioned { tabX = it.positionInParent().x } else Modifier).clickable { tab = i }.padding(10.dp)) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (tab) {
                0 -> {
                    WorldStory(g)
                    val q = g.currentQuest()
                    if (q != null) {
                        Text("MAIN QUEST ${g.questIndex + 1} of ${com.spyderrex.sigilwild.game.Quests.main.size}", color = Dim, fontSize = 11.sp)
                        Text(q.title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = FontFamily.Serif)
                        Text(q.text, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp)
                        Text("${q.goal}: ${q.progress(g).coerceAtMost(q.target)} / ${q.target}", color = Aether, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                        if (q.reward.isNotEmpty()) Text("Reward: " + q.reward.joinToString(", ") { (id, n) -> "$n ${I.name(id)}" }, color = Dim, fontSize = 12.sp)
                    } else Text(com.spyderrex.sigilwild.game.Quests.FINALE, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp)
                    Spacer(Modifier.height(14.dp))
                    g.events.line()?.let { Text("LETTER", color = Gold, fontSize = 13.sp); Text(it, color = Color(0xFFFFD070), fontSize = 14.sp); Spacer(Modifier.height(14.dp)) }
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
                1 -> NeedsTab(vm, g)
                2 -> {
                    val cl = g.campLevel
                    Text("YOUR CAMP · level ${minOf(cl + 1, g.campLevels.size)} of ${g.campLevels.size}", color = Dim, fontSize = 11.sp)
                    val c = g.campCurrent()
                    if (c == null) Text(g.towns.line()?.let { "Every camp task is done.\n\nNext: $it.\n\nSee Cities for all your towns, and how to found another." } ?: "Every camp task is done. Keep building: the world is endless.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp)
                    else {
                        Text(c.title, color = Color(0xFFFFB070), fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = FontFamily.Serif)
                        Text(c.intro, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp)
                        Spacer(Modifier.height(6.dp))
                        for (t in c.tasks) { val p = g.campDone(c, t); val done = p >= t.target
                            Text((if (done) "✓ " else "· ") + g.campText(c, t) + (if (!done && t.goal is com.spyderrex.sigilwild.game.Guide.Goal.Settle) "" else "  ($p/${t.target})"), color = if (done) Dim else Bone, fontSize = 14.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                        Text("Reward: " + c.reward.joinToString(", ") { (id, n) -> I.many(n, id) } + " · ${c.xp} xp", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("ALL CAMP LEVELS", color = Gold, fontSize = 13.sp)
                    for ((i, lv) in g.campLevels.withIndex()) Text((if (i < cl) "✓ " else if (i == cl) "▸ " else "· ") + "${i + 1}. ${lv.title}", color = if (i < cl) Dim else if (i == cl) Color(0xFFFFB070) else Bone, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Stations: Workbench, Furnace, Smelter (steel), Tanning Rack (leather), Drying Rack (jerky, dried fish), Loom (cloth). Stand near one and open Craft, or tap it.", color = Dim, fontSize = 12.sp)
                }
                3 -> AnimalsTab(vm, g)
                9 -> CitiesTab(vm, g)
                10 -> FamilyTab(vm, g)
                11 -> BusinessTab(vm, g)
                12 -> RealmsTab(vm, g)
                13 -> StarsTab(vm, g)
                14 -> WorksTab(vm, g)
                15 -> SpaceTab(vm, g)
                16 -> PeoplesTab(vm, g)
                17 -> SeaTab(vm, g)
                18 -> ColoniesTab(vm, g)
                19 -> ShipsTab(vm, g)
                4 -> {
                    Text("What you've beaten, and what it fears. Hitting a weakness does half again as much.", color = Dim, fontSize = 12.sp)
                    for (mt in com.spyderrex.sigilwild.game.MobType.entries) {
                        if (mt.person || mt.swimmer) continue
                        val k = g.stat("kill_${mt.name}"); if (k == 0) continue
                        Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).padding(8.dp)) {
                            Text("${mt.title}  ·  $k", color = if (mt.boss) Color(0xFFE05AFF) else if (mt.hostile) Color(0xFFE09A8A) else Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(com.spyderrex.sigilwild.game.Weak.note(mt), color = Aether, fontSize = 12.sp)
                            com.spyderrex.sigilwild.game.Weak.lore[mt]?.let { Text(it, color = Dim, fontSize = 12.sp, fontStyle = FontStyle.Italic) }
                        }
                    }
                }
                5 -> if (g.tablets.isEmpty()) Text("No tablets yet. They wait in the puzzle chambers at the heart of each Sanctum.", color = Dim)
                     else for (i in g.tablets.reversed()) { Text(Lore.fragment(i), color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp); Spacer(Modifier.height(14.dp)) }
                6 -> if (g.riddlesRead.isEmpty()) Text("Riddles you read on rune tablets are copied here.", color = Dim)
                     else for (r in g.riddlesRead.values) { Text(r, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp); Spacer(Modifier.height(14.dp)) }
                8 -> LogTab(vm, g)
                else -> {
                    Text("Day ${g.day}  ·  Attunement level ${g.level}", color = Bone)
                    Text("Sanctums solved: ${g.solved.size}  ·  Sigils known: ${g.ranks.count { it > 0 }} of 72", color = Bone)
                    Spacer(Modifier.height(8.dp))
                    Text("Lands you have walked:", color = Gold)
                    for (b in g.biomesSeen.sorted()) Text("· ${Biome.nameOf(b)}", color = Bone)
                    Spacer(Modifier.height(8.dp))
                    Text("Tips", color = Gold)
                    Text("Hollows hunt at night and in the dark; they burn in sunlight. Torches keep them from gathering. Drink from water by tapping Use while aiming at it. Cook meat at a furnace. A bedroll sets where you wake.", color = Dim, fontSize = 13.sp)
                }
            }
        }
    }
}

/** The world map: everything you have explored, which keeps growing. Drag to pan, pinch to zoom. */
@Composable
private fun MapMenu(vm: GameVM) {
    val g = vm.game ?: return
    val pic = remember(g.chart) { MapPicture(g.chart) }
    LaunchedEffect(pic) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { while (true) { try { pic.look() } catch (_: Exception) {} catch (_: OutOfMemoryError) { delay(4000) }; delay(120) } } }
    var zoom by vm::mapZoom          // screen pixels per block, as you left it
    DisposableEffect(Unit) { onDispose { vm.keepZoom() } }
    var pan by remember { mutableStateOf(Offset.Zero) }    // world offset of the view center from the player, in blocks
    if (g.underground && g.sea.layer == 0) { UndergroundMapMenu(vm, g); return }
    // in a town there's a plan of the town as well
    val town = remember(vm.tick / 10) { runCatching { g.city.here() }.getOrNull() }
    (vm.cityOf ?: town?.takeIf { vm.cityMap })?.let { CityMenu(vm, g, it, town); return }
    val places = aside(g to vm.tick / 20, emptyList<Game.Place>()) { val px = g.mapX; val pz = g.mapZ; g.places().sortedBy { (it.x - px) * (it.x - px) + (it.z - pz) * (it.z - pz) } }
    val msx = Sanctum.regionOf(g.mapX.toInt()); val msz = Sanctum.regionOf(g.mapZ.toInt())
    val mapSanctums = aside(Triple(g.world, msx, msz), emptyMap<Long, Sanctum>()) { val m = HashMap<Long, Sanctum>(); for (b in -8..8) for (a in -8..8) Sanctum.of(g.seed, msx + a, msz + b)?.let { m[Chunk.key(msx + a, msz + b)] = it }; m }
    val mapStashes = aside(g.world to vm.tick / 40, emptyList<com.spyderrex.sigilwild.engine.Cache>()) { val a0 = Math.floorDiv(floor(g.mapX).toInt(), Caches.CELL); val b0 = Math.floorDiv(floor(g.mapZ).toInt(), Caches.CELL); (-20..20).flatMap { b -> (-20..20).mapNotNull { a -> Caches.of(g.world.gen, a0 + a, b0 + b) } }.filter { it.key in g.cachesKnown } }
    var selected by remember { mutableStateOf<Game.Place?>(null) }
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD } }
    FullPanel(if (town != null) "Map" else g.worlds.planet?.let { "Map of ${it.name}" } ?: "World Map", onClose = { vm.closeMenu() }, head = if (town == null) null else ({ MapTabs(vm, town, false); Spacer(Modifier.weight(1f)) })) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight().background(Color.Black, RoundedCornerShape(6.dp)).clipToBounds()
                .pointerInput(Unit) { detectTransformGestures { _, p, z, _ -> zoom = (zoom * z).coerceIn(0.15f, 8f); pan -= p / zoom } }
                .pointerInput(Unit) { detectTapGestures(
                    onTap = { o ->
                        // tap an icon to pick that place
                        var best: Game.Place? = null; var bd = (28.dp.toPx()) * (28.dp.toPx())
                        for (pl in places) { val sx = (pl.x - g.mapX - pan.x) * zoom + size.width / 2 - o.x; val sz = (pl.z - g.mapZ - pan.y) * zoom + size.height / 2 - o.y; val d = sx * sx + sz * sz; if (d < bd) { bd = d; best = pl } }
                        selected = best
                    },
                    onLongPress = { o -> val wx = g.mapX + pan.x + (o.x - size.width / 2) / zoom; val wz = g.mapZ + pan.y + (o.y - size.height / 2) / zoom; vm.post { it.guideTo("your pin", wx, wz) } }) }) {
                Canvas(Modifier.fillMaxSize()) {
                    val cxw = g.mapX + pan.x; val czw = g.mapZ + pan.y
                    fun scr(wx: Float, wz: Float) = Offset((wx - cxw) * zoom + size.width / 2, (wz - czw) * zoom + size.height / 2)
                    pic.cx = cxw; pic.cz = czw; pic.zoom = zoom; pic.vw = size.width; pic.vh = size.height
                    with(pic) { draw(::scr) }
                    fun mark(wx: Float, wz: Float, col: Color, r: Float) { val o = scr(wx, wz); if (o.x in -20f..size.width + 20f && o.y in -20f..size.height + 20f) { drawCircle(Color.Black, r + 2.5f, o); drawCircle(col, r, o) } }
                    // roads and streets, as far as they've been laid
                    if (!g.worlds.away) for (r in g.roads.all) { val st = if (r.street) 5 else 7; var i = st; val n = r.laid; val col = if (r.street) Color(0xFFB8AC94) else Color(0xFFE8D8B0); val wd = maxOf(if (r.street) 1.5f else 3f, (r.wide * 2 + 1) * zoom * 0.8f)
                        while (i < n) { val a = scr(r.x(i - st) + 0.5f, r.z(i - st) + 0.5f); val e = scr(r.x(i) + 0.5f, r.z(i) + 0.5f); if (a.x > -200f && a.x < size.width + 200f && a.y > -200f && a.y < size.height + 200f) drawLine(col, a, e, wd); i += st } }
                    // sanctums seen
                    val rx = Sanctum.regionOf(g.mapX.toInt()); val rz = Sanctum.regionOf(g.mapZ.toInt())
                    if (zoom >= 0.7f) for (dz in -8..8) for (dx in -8..8) {
                        val sn = mapSanctums[Chunk.key(rx + dx, rz + dz)] ?: continue
                        if (!g.chart.knowsAt(sn.shaftX0, sn.shaftZ0)) continue
                        mark(sn.shaftX0 + 2.5f, sn.shaftZ0 + 2.5f, if (g.solved.contains(Chunk.key(sn.rx, sn.rz))) Gold else Violet, 7f)
                    }
                    val ccx = Math.floorDiv(g.mapX.toInt(), Caches.CELL); val ccz = Math.floorDiv(g.mapZ.toInt(), Caches.CELL)
                    if (zoom >= 0.7f) for (c in mapStashes) { if (c.key in g.cachesKnown) mark(c.x + 0.5f, c.z + 0.5f, if (g.opened.contains(Game.pack(c.x, c.y, c.z))) Dim else Color(0xFFE08A3A), 5f) }
                    for (b in g.towns.buildings()) { val o = scr(b.x.toFloat(), b.z.toFloat()); drawRect(Color(0xFFD8B080), o, Size(maxOf(3f, b.plan.footW(b.rot) * zoom), maxOf(3f, b.plan.footD(b.rot) * zoom))) }
                    // everything you built or found, with its name when there's room
                    val nc = drawContext.canvas.nativeCanvas
                    // no name on top of another: the ones you'd look for first get their say, and the rest wait till you come closer
                    val taken = ArrayList<androidx.compose.ui.geometry.Rect>()
                    fun rank(p: Game.Place) = if (p === selected) 9 else if (p.kind == Game.PlaceKind.HOME) 8 else if (p.name == "Your ship") 7 else if (p.kind == Game.PlaceKind.MARK) 6 else 0
                    // from far off there isn't room for everything, either: whatever would sit on top of something else waits till you come closer
                    val shown = ArrayList<Pair<Game.Place, Offset>>(); val gap = if (zoom >= 1f) 0f else if (zoom >= 0.5f) 16f else 26f
                    for (pl in places.sortedByDescending { rank(it) }) { val o = scr(pl.x, pl.z); if (o.x !in -30f..size.width + 30f || o.y !in -30f..size.height + 30f) continue
                        if (rank(pl) == 0 && gap > 0f && shown.any { (q, u) -> val need = if (rank(q) > 0) gap * 1.5f else gap; val dx = u.x - o.x; val dy = u.y - o.y; dx * dx + dy * dy < need * need }) continue; shown += pl to o }
                    for ((pl, o) in shown.asReversed()) { val rr = if (rank(pl) > 0) 11f else 8.5f
                        drawCircle(Color.Black, rr + 2.5f, o); drawCircle(Color(pl.color), rr, o)
                        paint.color = android.graphics.Color.BLACK; paint.textSize = rr * 1.5f
                        nc.drawText(pl.icon, o.x, o.y + rr * 0.52f, paint) }
                    for ((pl, o) in shown) { val big = rank(pl) > 0; if (!big && zoom < 1.4f) continue; val rr = if (big) 11f else 8.5f
                        paint.textSize = 26f; paint.color = android.graphics.Color.BLACK
                        val hw = paint.measureText(pl.name) / 2f; val box = androidx.compose.ui.geometry.Rect(o.x - hw, o.y + rr + 2f, o.x + hw, o.y + rr + 30f); if (pl !== selected && taken.any { it.overlaps(box) }) continue; taken += box
                        nc.drawText(pl.name, o.x + 1.5f, o.y + rr + 25.5f, paint); nc.drawText(pl.name, o.x - 1.5f, o.y + rr + 22.5f, paint)
                        paint.color = pl.color.toInt(); nc.drawText(pl.name, o.x, o.y + rr + 24f, paint) }
                    selected?.let { val o = scr(it.x, it.z); drawCircle(Color.White, 17f, o, style = Stroke(3f)) }
                    if (g.hasPin) { val o = scr(g.pinX, g.pinZ); drawCircle(Color.Black, 9f, o); drawCircle(Color(0xFF5AE0F0), 6.5f, o); drawLine(Color(0x885AE0F0), scr(g.mapX, g.mapZ), o, 3f) }
                    val p = scr(g.mapX, g.mapZ); val a = g.camYaw
                    drawCircle(Color.Black, 9f, p); drawCircle(Color.White, 6f, p)
                    drawLine(Color.White, p, p + Offset(cos(a) * 20f, sin(a) * 20f), 3f)
                }
                Text("N ↑", color = Bone, fontSize = 12.sp, modifier = Modifier.align(Alignment.TopCenter).padding(4.dp))
                MapButtons("+" to { zoom = (zoom * 1.5f).coerceIn(0.15f, 8f) }, "−" to { zoom = (zoom / 1.5f).coerceIn(0.15f, 8f) }, "◎" to { pan = Offset.Zero })
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.width(200.dp).verticalScroll(rememberScrollState())) {
                Text("You: ${vm.hud?.coords ?: ""}", color = Bone, fontSize = 13.sp)
                val explored = g.chart.size
                Text("Explored: ${explored * 256 / 1000}k square paces (${explored} chunks)", color = Dim, fontSize = 11.sp)
                Text("The map grows as you explore. Drag to look around, pinch to zoom. Tap an icon to pick a place; press and hold anywhere to be guided there.", color = Dim, fontSize = 11.sp)
                if (g.voyage.tier > 0 || g.worlds.away || g.buildings.any { it.plan == com.spyderrex.sigilwild.game.Plan.OBSERVATORY && it.done }) OutlinedButton(onClick = { vm.openMenu(Menu.STARS) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) { Text("✺ The star map", color = Color(0xFF9EC8E8), fontSize = 12.sp) }
                selected?.let { pl ->
                    Spacer(Modifier.height(4.dp))
                    Column(Modifier.fillMaxWidth().background(Color(0x33FFFFFF), RoundedCornerShape(6.dp)).padding(6.dp)) {
                        Text("${pl.icon} ${pl.name}", color = Color(pl.color), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("${kotlin.math.sqrt((pl.x - g.mapX) * (pl.x - g.mapX) + (pl.z - g.mapZ) * (pl.z - g.mapZ)).toInt()}m ${g.dirName(pl.x - g.mapX, pl.z - g.mapZ)} of you", color = Bone, fontSize = 12.sp)
                        val plan = remember(pl) { runCatching { g.city.at(pl.x, pl.z, -8f)?.takeIf { c -> g.dist2(c.cx, c.cz, pl.x, pl.z) < 9f } }.getOrNull() }
                        if (plan != null) OutlinedButton(onClick = { vm.audio.click(); vm.cityOf = plan }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("See its streets", color = Gold, fontSize = 12.sp) }
                        Row {
                            Button(onClick = { vm.post { it.guideTo(pl.name, pl.x, pl.z) }; vm.closeMenu() }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("Guide me", fontSize = 12.sp) }
                            if (pl.kind == Game.PlaceKind.MARK) { Spacer(Modifier.width(4.dp)); OutlinedButton(onClick = { val i = pl.ref.toInt(); vm.post { it.waypoints.getOrNull(i)?.let { w -> it.waypoints.remove(w) } }; selected = null }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)) { Text("Remove", color = Bone, fontSize = 12.sp) } }
                        }
                    }
                }
                if (g.voyage.tier > 0) MapShip(vm, g)
                if (g.hasPin) OutlinedButton(onClick = { vm.post { it.hasPin = false } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) { Text("Stop guiding (${g.pinName})", color = Color(0xFF5AE0F0), fontSize = 11.sp) }
                OutlinedButton(onClick = { vm.post { it.markHere() } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) { Text("◆ Mark this spot", color = Color(0xFF5AE0F0), fontSize = 11.sp) }
                Spacer(Modifier.height(6.dp))
                Text("PLACES (nearest first)", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (places.isEmpty()) Text("Nothing yet. Your towns, your ships and boats, places you mark, and the Sanctums, Catacombs and caches you find all appear here.", color = Dim, fontSize = 11.sp)
                for (pl in places.take(40)) {
                    val d = kotlin.math.sqrt((pl.x - g.mapX) * (pl.x - g.mapX) + (pl.z - g.mapZ) * (pl.z - g.mapZ)).toInt()
                    Row(Modifier.fillMaxWidth().clickable { selected = pl; pan = Offset(pl.x - g.mapX, pl.z - g.mapZ) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(pl.icon, color = Color(pl.color), fontSize = 14.sp, modifier = Modifier.width(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pl.name, color = Bone, fontSize = 12.sp, maxLines = 1)
                            Text("${d}m ${g.dirName(pl.x - g.mapX, pl.z - g.mapZ)}", color = Dim, fontSize = 10.sp)
                        }
                        Text("Go", color = Color(0xFF5AE0F0), fontSize = 12.sp, modifier = Modifier.clickable { vm.post { it.guideTo(pl.name, pl.x, pl.z) }; vm.closeMenu() }.padding(6.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Spacer(Modifier.height(4.dp))
                if (g.towns.main() != null) OutlinedButton(onClick = { g.towns.main()?.let { h -> pan = Offset(h.cx - g.mapX, h.cz - g.mapZ) } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) { Text("Show my home", color = Bone, fontSize = 11.sp) }
                Spacer(Modifier.height(6.dp))
                Text((if (g.towns.others.isEmpty()) "⌂ Orange: your Hearth" else "★ Orange: your main town") + (g.towns.main()?.let { " (${it.name})" } ?: ""), color = Color(0xFFFF9A40), fontSize = 12.sp)
                Text("● Violet: a sealed Sanctum", color = Violet, fontSize = 12.sp)
                Text("● Gold: a solved Sanctum", color = Gold, fontSize = 12.sp)
                Text("● Orange: a cache you have found", color = Color(0xFFE08A3A), fontSize = 12.sp)
                Text("● Gray: an emptied cache", color = Dim, fontSize = 12.sp)
                Text("◆ Cyan: your pin", color = Color(0xFF5AE0F0), fontSize = 12.sp)
            }
        }
    }
}

/** Below ground the map shows the passages you have walked, and the way out. */
@Composable
private fun UndergroundMapMenu(vm: GameVM, g: Game) {
    val r = 56
    val bmp = remember(vm.tick / 10) { undergroundBitmap(g, r) }
    var zoom by vm::caveZoom
    DisposableEffect(Unit) { onDispose { vm.keepZoom() } }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val title = g.dungeon?.let { "Catacomb map" } ?: if (g.exitName != null) "Sanctum map" else "Cave map"
    FullPanel(title, onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight().background(Color.Black, RoundedCornerShape(6.dp)).clipToBounds()
                .pointerInput(Unit) { detectTransformGestures { _, p, z, _ -> zoom = (zoom * z).coerceIn(0.6f, 6f); pan -= p / (zoom * 3f) } }) {
                UndergroundMapCanvas(g, bmp, r, Modifier.fillMaxSize(), zoom, pan)
                Text("N ↑", color = Bone, fontSize = 12.sp, modifier = Modifier.align(Alignment.TopCenter).padding(4.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.width(210.dp).verticalScroll(rememberScrollState())) {
                g.exitName?.let { Text("$it: ${vm.hud?.homeText ?: ""}", color = Color(0xFF7AE07A), fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                Text("This map shows the level you're standing on, and only the passages you have seen. It switches back to the world map when you return to the surface.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
                Spacer(Modifier.height(6.dp))
                Row { OutlinedButton(onClick = { pan = Offset.Zero }, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) { Text("Center", color = Bone, fontSize = 11.sp) }; Spacer(Modifier.width(4.dp)); for ((n, zv) in listOf("−" to 0.7f, "+" to 1.4f)) { OutlinedButton(onClick = { zoom = (zoom * zv).coerceIn(0.6f, 6f) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) { Text(n, color = Bone) }; Spacer(Modifier.width(4.dp)) } }
                Spacer(Modifier.height(6.dp))
                Text("● Green: the way out (an arrow points to it from the edge)", color = Color(0xFF7AE07A), fontSize = 12.sp)
                Text("■ Yellow: ladders", color = Color(0xFFF0D060), fontSize = 12.sp)
                Text("■ Orange: chests", color = Color(0xFFE08A3A), fontSize = 12.sp)
                Text("■ Pale: lanterns", color = Color(0xFFFFE8A0), fontSize = 12.sp)
                Text("■ Dark: a drop", color = Color(0xFF8A7A6A), fontSize = 12.sp)
                Text("● Violet: a guardian or champion", color = Color(0xFFE05AFF), fontSize = 12.sp)
                Text("● Red: enemies near your level", color = Color(0xFFD9473F), fontSize = 12.sp)
            }
        }
    }
}

/** Shown while placing a building: rotate, build, or cancel. */
@Composable
private fun PlanBar(vm: GameVM, h: Hud, title: String, modifier: Modifier) {
    Column(modifier.width(440.dp).background(Color(0xE0121519), RoundedCornerShape(10.dp)).border(1.dp, if (h.planOk) Color(0xFF7AD86A) else Color(0xFFD08080), RoundedCornerShape(10.dp)).padding(8.dp)) {
        Text("Placing: $title", color = Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(h.planWhy, color = if (h.planOk) Color(0xFF9AE08A) else Color(0xFFE0A0A0), fontSize = 12.sp, lineHeight = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { vm.post { it.planRot = (it.planRot + 1) % 4 } }) { Text("Rotate", color = Bone) }
            Button(onClick = { vm.post { it.placePlan() } }, enabled = h.planOk, modifier = Modifier.mark("here")) { Text("Build here") }
            TextButton(onClick = { vm.post { it.planMode = null } }) { Text("Cancel", color = Color(0xFFD08080)) }
        }
    }
}

/** Blueprints, and the state of your settlement. */
@Composable
private fun ShopMenu(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    var tab by remember { mutableIntStateOf(0) }
    val lvl = g.shopLevel()
    // the row you've just dealt with lights up
    var litId by remember { mutableIntStateOf(-1) }; var litT by remember { mutableStateOf(0L) }
    fun light(id: Int) { litId = id; litT = System.currentTimeMillis() }
    FullPanel("Market shop  ·  ${g.inv.count(I.SILVER)} silver", onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row { for ((i, n) in listOf("Buy", "Sell").withIndex()) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.clickable { tab = i }.padding(horizontal = 10.dp, vertical = 6.dp)) }
        if (tab == 0) {
            Text("The shop grows with your settlement: towns, cities and Aether Cities bring finer wares.", color = Dim, fontSize = 11.sp)
            LazyColumn(Modifier.fillMaxSize()) {
                items(com.spyderrex.sigilwild.game.Shop.wares) { w ->
                    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
                    val open = w.minLevel <= lvl
                    val ok = open && g.inv.count(I.SILVER) >= w.price; val lit = if (litId == w.id) shine(litT, vm.tick) else 0f; val have = if (com.spyderrex.sigilwild.game.Gear.isGear(w.id)) 0 else g.craftHave(w.id)
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(androidx.compose.ui.graphics.lerp(if (ok) Color(0x332A4A2A) else Color(0x22000000), Color(0xCC4A9A4A), lit), RoundedCornerShape(6.dp)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(vm.icon(w.id), null, Modifier.size(28.dp), filterQuality = FilterQuality.None)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${I.name(w.id)}" + (if (w.count > 1) " x${w.count}" else ""), color = if (open) Bone else Dim, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(if (open) "${w.price} silver" + (if (have > 0) "  ·  you have $have" else "") else "Sold once your home is a ${com.spyderrex.sigilwild.game.Settlement.levels[w.minLevel]}", color = if (open) Color(0xFFD8DCE4) else Gold, fontSize = 11.sp)
                        }
                        Button(onClick = { vm.audio.click(); light(w.id); vm.post { it.deals.run(over = true) { it.buy(w) } } }, enabled = ok, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text("Buy", fontSize = 12.sp) }
                    }
                }
            }
        } else {
            Text("Sell what you don't need. Prices are fair; gear sells by its rarity.", color = Dim, fontSize = 11.sp)
            val slots = (0 until g.inv.size).filter { g.inv.ids[it] != 0 && g.inv.ids[it] != I.SILVER && com.spyderrex.sigilwild.game.Shop.sellPrice(g.inv.ids[it], g.inv.meta[it]) > 0 }
            LazyColumn(Modifier.fillMaxSize()) {
                items(slots) { sl ->
                    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
                    val id = g.inv.ids[sl]; val n = g.inv.counts[sl]; val p = com.spyderrex.sigilwild.game.Shop.sellPrice(id, g.inv.meta[sl])
                    val lit = if (litId == id) shine(litT, vm.tick) else 0f
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(androidx.compose.ui.graphics.lerp(Color(0x22000000), Color(0xCC4A9A4A), lit), RoundedCornerShape(6.dp)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(vm.icon(id), null, Modifier.size(28.dp), filterQuality = FilterQuality.None)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${I.name(id)} x$n", color = Bone, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("$p silver each", color = Color(0xFFD8DCE4), fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { vm.audio.click(); light(id); vm.post { it.deals.run(over = true) { it.sell(sl, false) } } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) { Text("Sell 1", color = Bone, fontSize = 12.sp) }
                        Spacer(Modifier.width(4.dp))
                        if (n > 1) Button(onClick = { vm.audio.click(); light(id); vm.post { it.deals.run(over = true) { it.sell(sl, true) } } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) { Text("All (${p * n})", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuildMenu(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    var tab by remember { mutableIntStateOf(0) }
    val lvl = com.spyderrex.sigilwild.game.Settlement.level(g)
    FullPanel(if (g.hasHome) "Build  ·  ${g.townName()}" else "Build", onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row(verticalAlignment = Alignment.CenterVertically) {
            for ((i, n) in listOf("Plans", "Settlement", "Other worlds").withIndex()) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.clickable { tab = i }.padding(horizontal = 10.dp, vertical = 6.dp))
            Spacer(Modifier.weight(1f))
            if (tab == 0) SearchBox(vm.buildSearch) { vm.buildSearch = it }
        }
        val bq = vm.buildSearch.trim().lowercase()
        if (tab == 0) {
            Text("Choose a plan, then tap the ground (or aim): a green outline means it fits. Materials come from your pack, the Hearth stockpile and your chests in camp. Your people raise it block by block.", color = Dim, fontSize = 11.sp)
            Text("Looking for a chest, bed, workbench or other furniture? Those are made in Craft → Building. Tap here.", color = Color(0xFF5AE0F0), fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp).clickable { vm.craftTab = 5; vm.craftSearch = ""; vm.openMenu(Menu.CRAFT) })
            LazyColumn(Modifier.fillMaxSize()) {
                items(com.spyderrex.sigilwild.game.Plan.entries.filter { p0 -> p0 != com.spyderrex.sigilwild.game.Plan.GATHERWORKS || g.worlds.away }.filter { bq.isEmpty() || it.title.lowercase().contains(bq) || it.desc.lowercase().contains(bq) }.sortedBy { if (it == vm.buildFocus) 0 else 1 }) { p ->
                    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
                    val unlocked = p.open(g, lvl); val built = if (p.once) g.buildings.count { it.plan == p } else 0
                    val afford = g.canAfford(p.cost)
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (unlocked && afford) Color(0x332A4A2A) else Color(0x22000000), RoundedCornerShape(6.dp)).border(if (p == vm.buildFocus) 2.dp else 0.dp, if (p == vm.buildFocus) Color(0xFF5AE0F0) else Color.Transparent, RoundedCornerShape(6.dp)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.title + "  ·  ${p.w}×${p.d}" + (if (p.housing > 0) "  ·  houses ${p.housing}" else ""), color = if (unlocked) Bone else Dim, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(p.desc, color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
                            if (built > 0) Text("✓ ${g.townName()} has ${if (built > 1) "$built of these" else "this"}. One is all a town needs.", color = Color(0xFF9AE08A), fontSize = 11.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                for ((id, n) in p.cost) { Image(vm.icon(id), null, Modifier.size(16.dp), filterQuality = FilterQuality.None); Text(" ${g.have(id)}/$n  ", color = if (g.have(id) >= n) Bone else Color(0xFFD08080), fontSize = 11.sp) }
                            }
                            if (!unlocked) Text("Unlocks when your home becomes a ${com.spyderrex.sigilwild.game.Settlement.levels[p.minLevel]}.", color = Gold, fontSize = 11.sp)
                        }
                        if (!afford || g.needs.has("plan|${p.ordinal}")) { ListButton(vm, g, "plan|${p.ordinal}", p.title); Spacer(Modifier.width(6.dp)) }
                        Button(onClick = { vm.post { it.planMode = p; it.planRot = 0 }; vm.closeMenu() }, enabled = unlocked, modifier = Modifier.mark(if (p == g.tutor.plan) "plan" else "")) { Text("Plan") }
                    }
                }
            }
        } else if (tab == 2) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { WorldsList(vm, g) }
        else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (!g.hasHome) { Text("You have no home yet. Craft a Hearthstone (cobblestone, logs, fiber) and place it where you want your settlement to grow.", color = Bone); return@Column }
            Text("${g.townName()}, a ${com.spyderrex.sigilwild.game.Settlement.levels[lvl]}", color = Color(0xFFFF9A40), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("People: ${g.pop()}  ·  Beds for ${g.housing()}  ·  Safe ground: ${g.safeRadius().toInt()} paces  ·  Building ground: ${g.townRadius().toInt()} paces", color = Bone, fontSize = 13.sp)
            if (g.housing() > g.pop() && lvl >= 1) Text("There is room for ${g.housing() - g.pop()} more. New people arrive at dawn; a tavern and a town hall bring them faster.", color = Dim, fontSize = 12.sp)
            else if (lvl >= 1) Text("Every bed is taken, so nobody new can come. Build more houses.", color = Dim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            if (lvl < com.spyderrex.sigilwild.game.Settlement.MAX) {
                Text("TO BECOME ${g.towns.article(com.spyderrex.sigilwild.game.Settlement.levels[lvl + 1]).uppercase()}", color = Gold, fontSize = 12.sp)
                for ((txt, ok) in com.spyderrex.sigilwild.game.Settlement.requirements(g, lvl + 1)) Text((if (ok) "✓ " else "○ ") + txt, color = if (ok) Color(0xFF9AE08A) else Bone, fontSize = 13.sp)
            } else Text("A true city of the Sigilwild. The Loom itself takes notice.", color = Gold, fontSize = 13.sp)
            Text("All your towns, and how to found another  ▸", color = Color(0xFF5AE0F0), fontSize = 13.sp, modifier = Modifier.clickable { vm.audio.click(); vm.journalTab = 9; vm.openMenu(Menu.JOURNAL) }.padding(vertical = 6.dp))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Your people build on their own", color = Bone, fontSize = 13.sp); Text("They decide what's needed, gather it themselves, and keep at it while you're away. They never use your stores or touch what you've built.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp) }
                Switch(checked = g.folk.on, onCheckedChange = { v -> vm.post { it.folk.on = v } })
            }
            Spacer(Modifier.height(8.dp))
            Text("PEOPLE", color = Gold, fontSize = 12.sp)
            if (g.npcs.isEmpty()) Text("No one yet. Other people are camped out in the wild: ask where they've been seen.", color = Dim, fontSize = 12.sp)
            if (!g.worlds.away) Row(Modifier.padding(vertical = 3.dp)) { CardButton("Ask where people have been seen", Color(0xFFFFC890)) { vm.audio.click(); vm.closeMenu(); vm.post { it.camps.ask() } } }
            if (g.npcs.isNotEmpty()) Text("Tap a job to change it. People work at the building that suits their job.", color = Dim, fontSize = 11.sp)
            for (n in g.npcs.filter { it.home == 0L }) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                Text("· ${n.name}" + (if (n.following) " (with you)" else ""), color = Bone, fontSize = 13.sp, modifier = Modifier.width(200.dp))
                Text(n.trade.title + "  ▸", color = Gold, fontSize = 13.sp, modifier = Modifier.background(Color(0x22E8C46A), RoundedCornerShape(6.dp)).clickable { vm.audio.click(); vm.post { val e = com.spyderrex.sigilwild.game.Trade.entries; n.trade = e[(n.trade.ordinal + 1) % e.size] } }.padding(horizontal = 8.dp, vertical = 3.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text("BUILDINGS", color = Gold, fontSize = 12.sp)
            if (g.buildings.isEmpty()) Text("None yet. Choose a plan.", color = Dim, fontSize = 12.sp)
            for (b in g.buildings) Text("· ${b.plan.title}" + (if (!b.done) "  (being built, ${b.remaining} blocks to go)" else ""), color = if (b.done) Bone else Gold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SettingsMenu(vm: GameVM) {
    var fps by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { while (true) { fps = "%.0f fps  ·  render scale %.0f%%".format(vm.settings.fps, vm.settings.scaleNow * 100); delay(500) } }
    FullPanel("Settings", onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val lv = com.spyderrex.sigilwild.gl.Level.ALL
                Text("Performance", color = Gold, fontWeight = FontWeight.Bold)
                val now = lv[vm.perfAt.coerceIn(0, lv.size - 1)]
                Text(if (vm.perf == -1) "Automatic: it finds what suits your phone, and changes as you play. Just now: ${now.name}." else if (vm.perf == 5) "Set by hand, below." else lv[vm.perf].says, color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
                for (row in listOf(listOf(-1, 0, 1), listOf(2, 3, 4))) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (p in row) OutlinedButton(onClick = { vm.audio.click(); vm.changePerf(p) }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp)) { Text(if (p < 0) "Automatic" else lv[p].name, color = if (vm.perf == p) Gold else Bone, fontSize = 12.sp, maxLines = 1) } }
                val seeing = if (vm.perf == 5) vm.radius else vm.settings.radius
                Text("How far you can see: $seeing (set it yourself)", color = Bone, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (r in 3..7) OutlinedButton(onClick = { vm.changeRadius(r) }, modifier = Modifier.weight(1f)) { Text("$r", color = if (vm.perf == 5 && vm.radius == r) Gold else Bone) } }
                Text("Picture (set it yourself)", color = Bone, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for ((q, n) in listOf(0 to "Adjusts", 1 to "Fast", 2 to "Sharp")) OutlinedButton(onClick = { vm.changeQuality(q) }, modifier = Modifier.weight(1f)) { Text(n, color = if (vm.perf == 5 && vm.quality == q) Gold else Bone, fontSize = 12.sp) } }
                Text(fps, color = Dim, fontSize = 11.sp)
                val clip = androidx.compose.ui.platform.LocalClipboardManager.current
                OutlinedButton(onClick = { vm.audio.click(); clip.setText(androidx.compose.ui.text.AnnotatedString(vm.paceReport())); vm.toast = "Copied. Paste it wherever you're asking for help." }, modifier = Modifier.fillMaxWidth()) { Text("Running badly? Copy a speed report", color = Bone, fontSize = 12.sp) }
                Spacer(Modifier.height(8.dp))
                Text("Music", color = Bone); Slider(value = vm.musicVol, onValueChange = { vm.changeMusic(it) }, valueRange = 0f..1f)
                Text("Sound effects", color = Bone); Slider(value = vm.sfxVol, onValueChange = { vm.changeSfx(it) }, valueRange = 0f..1f)
                Text("Surroundings", color = Bone); Text("Birds, wind, rain, water, crowds and engines.", color = Dim, fontSize = 11.sp); Slider(value = vm.bedVol, onValueChange = { vm.changeBeds(it) }, valueRange = 0f..1f)
                NowPlaying(vm)
                OutlinedButton(onClick = { vm.openMenu(Menu.MUSIC) }, modifier = Modifier.fillMaxWidth()) { Text("Music and sounds: every tune, and who made it", color = Bone) }
                Spacer(Modifier.height(10.dp))
                Text("Brightness", color = Bone); Slider(value = vm.brightness, onValueChange = { vm.changeBrightness(it) }, valueRange = 0.7f..1.8f)
                Text("Look speed", color = Bone); Slider(value = vm.lookSpeed, onValueChange = { vm.changeLook(it) }, valueRange = 0.4f..2.2f)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val g = vm.game
                if (g != null) {
                    Text("Difficulty (this world)", color = Bone)
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (d in 0..3) OutlinedButton(onClick = { vm.changeDifficulty(d) }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp)) { Text(com.spyderrex.sigilwild.game.Difficulty.names[d], color = if (g.difficulty == d) Gold else Bone, fontSize = 10.sp) } }
                    Spacer(Modifier.height(4.dp)); Levels(g.difficulty)
                    Spacer(Modifier.height(8.dp))
                    Text("While the game is closed, life goes on", color = Bone)
                    val away = g.meanwhile.pace.also { vm.tick }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (k in com.spyderrex.sigilwild.game.Meanwhile.ORDER) OutlinedButton(onClick = { vm.audio.click(); g.meanwhile.pace = k; g.saveRequested = true; vm.saveNow() }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(2.dp)) { Text(com.spyderrex.sigilwild.game.Meanwhile.NAMES[k], color = if (away == k) Gold else Bone, fontSize = 10.sp) } }
                    Text(com.spyderrex.sigilwild.game.Meanwhile.SAYS[away] + (if (away == 3) "" else " Nothing bad ever happens in it: no raids, no hunger, nothing lost."), color = Dim, fontSize = 11.sp, lineHeight = 14.sp)
                    Spacer(Modifier.height(8.dp))
                }
                Text("Camera", color = Bone)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { vm.changeFirstPerson(false) }, modifier = Modifier.weight(1f)) { Text("Third person", color = if (!vm.firstPerson) Gold else Bone, fontSize = 12.sp) }
                    OutlinedButton(onClick = { vm.changeFirstPerson(true) }, modifier = Modifier.weight(1f)) { Text("First person", color = if (vm.firstPerson) Gold else Bone, fontSize = 12.sp) }
                }
                Text("Camera distance", color = Bone); Slider(value = vm.camDist, onValueChange = { vm.changeCamDist(it) }, valueRange = 2.5f..7f)
                Spacer(Modifier.height(10.dp))
                LessonSettings(vm)
                Button(onClick = { vm.save(); vm.toast = "Saved." }, modifier = Modifier.fillMaxWidth()) { Text("Save now") }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { vm.post { it.unstuck() }; vm.closeMenu() }, modifier = Modifier.fillMaxWidth()) { Text("I'm stuck: take me home" + (if (g == null || g.towns.others.isEmpty()) "" else g.towns.main()?.let { " to ${it.name}" } ?: ""), color = Bone) }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Helpful tips", color = Bone, modifier = Modifier.weight(1f)); Switch(checked = vm.tipsOn, onCheckedChange = { vm.changeTips(it) }) }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Step-by-step guide (the ➜ line on the camp card)", color = Bone, modifier = Modifier.weight(1f)); Switch(checked = vm.guideOn, onCheckedChange = { vm.changeGuide(it) }) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Tap to act", color = Bone); Text("Tap a tree, rock, animal, person, chest or patch of ground and your character goes and does it.", color = Dim, fontSize = 11.sp) }
                    Switch(checked = vm.tapToAct, onCheckedChange = { vm.changeTapToAct(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Lift the roof off indoors", color = Bone); Text("Go into a building and you look down into the room from above. Off: the view stays behind you.", color = Dim, fontSize = 11.sp) }
                    Switch(checked = vm.roofsOff, onCheckedChange = { vm.changeRoofs(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Thread of light", color = Bone); Text("Beads of light run along the ground to wherever you're going: what comes next, underground, and the way through the streets in town.", color = Dim, fontSize = 11.sp) }
                    Switch(checked = vm.threadOn, onCheckedChange = { vm.changeThread(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Eat and drink for me", color = Bone); Text("When you're running low, you eat cooked food or drink a waterskin from your pack.", color = Dim, fontSize = 11.sp) }
                    Switch(checked = vm.autoEat, onCheckedChange = { vm.changeAutoEat(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Signs over things", color = Bone); Text("Faint labels float over stations, chests, buildings and people when you're near.", color = Dim, fontSize = 11.sp) }
                    Switch(checked = vm.signsOn, onCheckedChange = { vm.changeSigns(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Keep quick access open", color = Bone); Text("Off: it stays tucked away and closes by itself.", color = Dim, fontSize = 11.sp) }
                    Switch(checked = vm.quickPinned, onCheckedChange = { vm.changeQuickPinned(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Show the aiming cross", color = Bone, modifier = Modifier.weight(1f)); Switch(checked = vm.showCross, onCheckedChange = { vm.changeShowCross(it) }) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Soft style", color = Bone); Text("Rounded hills and trees, painted textures, dusk colors. Off: crisp blocks and pixels.", color = Dim, fontSize = 11.sp) }
                    Switch(checked = vm.softStyle, onCheckedChange = { vm.changeSoft(it) })
                }
                Spacer(Modifier.height(6.dp))
                if (vm.game != null) { OutlinedButton(onClick = { vm.closeMenu(); vm.bare = true }, modifier = Modifier.fillMaxWidth()) { Text("Hide everything, to take a picture", color = Bone) }; Spacer(Modifier.height(6.dp)) }
                OutlinedButton(onClick = { vm.openMenu(Menu.STORY) }, modifier = Modifier.fillMaxWidth()) { Text("The story, and how to play", color = Bone) }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { vm.toTitle() }, modifier = Modifier.fillMaxWidth()) { Text("Save and quit to title", color = Bone) }
            }
        }
    }
}

const val HELP = """NEW IN THIS VERSION
· Fixed: after you founded a new city, the whole game slowed down, wherever you went.
· Performance (☰, at the top): Automatic finds what suits your phone and changes as you play, or choose from Lightest to Best.
· If it ever runs badly, "Copy a speed report" says why. It stays on your phone unless you paste it somewhere.
· Big worlds take far less of your phone's memory: about a sixth of what they did. Loading, saving and catching up on the days you missed are quicker, and you can see which day they've got to.
· The big map opens at once, however far you've been, and it's sharp close up.
· Every town and city has a map of its own. Open the map while you're in one and tap its name at the top. Every place is on it, with its name, and lights along the street will take you to the door. Read THE CITY MAP, below.
· Go into a building and the roof lifts off, so you look down into the room. Doors open when you walk into them. Read INDOORS, below.
· Whatever you tap in a shop lights up, and a slip at the top of the screen says what you bought or sold, what it came to, and how many you have.
· Maps stay as close in, or as far out, as you left them.
· There are caves in the hills, with a way in you can walk through, on your own world and on most others. No two are alike. Some have people in them. Read CAVES IN THE HILLS, below.
· Life goes on while the game is closed. When you come back, you're told what's been built, who's arrived and what's come home, in every town you have, on every world. Settings has a switch for how quickly.
· Colonies look after themselves. Shuttles bring more people out, a few at a time, with what they need from home; they build a Gathering Works, and bring in whatever their world has that yours hasn't.
· The goal about living on another world counts what you've really done, and says exactly what's still missing.
· Young towns send envoys to your big cities for what they're short of, once there's a road, a railway, wagon yards or a pair of Waygates between them. You can meet them on the way.
· You can see the far hills before you reach them, as shapes in the haze, and the suns and moons go behind them like they should. Below ground there's no sky, and no names from the world above.
· Four clear levels of difficulty, many new creatures, red nights, trials, and a say in what happens when you fall. Change the difficulty in Settings, whenever you like.

THE CITY MAP
Open the map in any town or city, yours or anybody else's, on any world. Two buttons at the top switch between The world and the town you're in, and it remembers which you chose.
Tap a building to see what it is. The colored buttons on the right show one kind of place at a time: Shops, Services, Travel, Works, Homes, Gardens, Defenses, Yours and People. Pinch in and more names appear.
Tap Go, or Take me there, and a trail of blue lights runs along the streets to the door. The way is drawn on the map and on the little map too. When you arrive, it says so, and stops.
On the world map, tap one of your other towns and choose See its streets to look at its plan from wherever you are.

INDOORS
When you walk into a building, the roof and the floors above lift away, and the walls on your side drop to the waist. You can still turn and tilt the view, and pinch it in and out. Go up a ladder and the picture goes up with you. Step outside and it all goes back.
Walk at a door and it opens, and closes behind you. If you're not quite lined up with a doorway, you're eased into it.
You walk around furniture and not over it. Jump if you want to stand on it. Indoors, the buttons work on whatever you're facing.
If you'd rather the roof stayed on, Settings has a switch.

CAVES IN THE HILLS
Look for a dark way in, at the foot of a crag, or tap a Hearth and choose Has anyone found a cave? It'll be marked on your map with ∩. Now and then somebody out for a walk finds one, and tells you.
Walk in. Most caves have some light of their own. While you're inside, the way out is shown beside the little map.
What's in there depends on the cave: bears; warm water that heals you, under a roof of glowworms; a hermit with opinions; robbers with somebody in a cage; a nest you'd rather not have found; rooms of singing crystal; the wreck of something that fell out of the sky; and something very large, asleep on a great deal of gold.
Painted caves tell a story. Tap the painted rock to look at each picture. When you've seen all four, the stone in the last room asks you to tell it, from the beginning.
If something's asleep, go gently. Push the stick only partway. Each heap of gold you take makes it stir, and so does running, or standing too close. Keep still and it settles.
Three peoples live down there. The Lanternfolk are small, and carry their own light. The Slow are made of rock, and take their time. The Harken are mostly ears. Bring them what they ask for and they'll call you welcome, then a friend, then family. They'll trade, teach you things, and come and live in your towns.
Other worlds have caves of their own, in their own rock, with their own animals in them.

WHILE THE GAME IS CLOSED
The game doesn't run when it's shut, so it costs no battery. When you open it again it looks at how long you've been gone, and works out what everybody has been doing. A few hours is a few days in your towns. Longer than a day, and it slows down, so you never miss years.
Nothing bad happens while you're away. Nobody raids you, nobody goes hungry, and anything that needs a decision waits for you.
Turn it off, or make it slower or faster, in Settings.

ENVOYS
A town that's just been founded needs more than it can find. Once there's a way for a cart to get there, two people set out for the biggest town that can spare it, and come home with a full load, which goes straight into the next building. They're on your map as ➜. Give them a hand, and you'll have made two friends.
The Cities page in the Journal shows who's on the road, and lets you send somebody yourself.

A TOWN AT WORK
Every town of yours starts working as soon as there's somebody in it. A new one goes up quickly: the first roof as soon as people come, then a well, a farm and enough beds. It slows down as it fills in. Bigger towns build bigger things.
What people carry home goes into the stockpile, and brings the next building closer. Each town only fells a few trees a day.
If you'd like to be in charge, tap the Hearth and choose What should everybody work on? You can ask for homes, for food and water, for workshops and walls, or for them to fill the stockpile and leave the building to you. Anything you plan yourself from the Build menu, they'll come and help with. You can also ask them to stop building altogether.
They go on with it while you're away. At night, and in a downpour, they go indoors, if there's a bed for everybody.

SHIPS OF YOUR CITIES
Once you have a starship of your own, your cities will want some too. Each needs a Landing Pad and a Star Harbor. Your people build both by themselves, or you can, from the Build menu. A City looks after one ship, and bigger cities look after more, up to five. They build them for nothing, a few days each. On the Ships page you can also pay to have one sooner, and choose what sort.
A Hauler carries timber, stone, bread and anything else that's needed out to your other worlds, and comes home with whatever's under the ground there. If the Yard has plenty of something that would help a colony grow, she takes that too.
A Pathfinder looks for new stars, and for good places to live. If you'd rather choose where she goes, turn off Pathfinders go where they like, and tap Choose where she goes.
An Ark takes eight people at a time from any city that can spare them.
Towns on other worlds build ships as well, when they're big enough, and start towns of their own.
On the star map, your ships are the small lights moving between the worlds.
Now and then one is late. Nobody aboard is ever lost.

SENDING THINGS TO ANOTHER WORLD
From there: tap the Hearth and choose Ask home for supplies. From home: open the Journal, choose Ships, and tap Send something. Crates of building stone, food, metal and cloth come from your towns at home, and cost nothing. You can also send anything out of the Yard. Under the same sun it takes a few hours; other stars take longer. If you aren't there when it lands, it waits for you by the pad.
Your people build in whatever their world is made of: hull plate and glass on a gray moon, basalt under a volcano, coral by the sea.

LIVING BESIDE ANOTHER PEOPLE
On a world with people on it, they'll come over the hill to look at you. Be kind. The better they like you, the faster your town goes up, because they help. Every fifth day is market day: they bring food, goods and silver. They ask for things now and then, and what you say matters. A people who've shut their gates won't come, until you've made friends with them.

FOUR GAMES
Title page, Your games, and new ones. Tap Play to go on with one, or Start a new game here in an empty slot. Tap a name to change it. Delete asks you twice, because it can't be undone. Continue always takes you back to the last one you played.

COMPANIONS, WHEREVER YOU GO
Tap somebody who lives in your town and choose Come with me. Two can come, or three once you have a town, as well as the one you love and a squad of soldiers. Get into anything and they get in too. Get out, and they climb down beside you.
Wait here for me leaves them where they are until you say Come along. If you leave the world, they run for the ship.
On another world, Go home to... sends them back to the town they came from. It takes them a day or so. Settle here makes them one of that town's people.
Out in space, tap With you to talk to whoever's aboard. If you've asked somebody out, being up among the stars counts.

COLONIES AND TRADING POSTS
Open the Journal and choose Colonies.
Once a colony has a roof up, more people follow by themselves, and crates of what they're short of go out from your Yard every few days. If you'd rather decide each time, choose Only when I ask on the Colonies page.
They build a Gathering Works, which brings in what's native to that world: star metal, starglass, basalt, coral, whatever there is. You can put up more of them from the Build menu.
To take people yourself: board your ship at one of your towns, choose Take settlers aboard, and lift off. Fly up to a world and tap Send settlers down. Or land first, find a place you like, and choose Found a settlement here from the ship's menu.
To send a ship from home: pick a world on the Colonies page, or on the star map, and tap Send people. They need planks, bread and star fuel, and it takes them a day or more to get there.
Somebody speaks for each one. A forager brings more people, a cook keeps spirits up, a mason builds faster, a guard keeps them safe, a smith or a hunter brings in more, and a mystic gets on with the neighbors. One of the friends who's with you can take the job.
A colony sends home whatever its world is rich in. A trading post, in a city that isn't yours, earns silver and goodwill. Send them the things they could use and they'll grow sooner. You can also choose what they put first: growing, working or standing guard.
They'll write to you now and then. How you answer matters.
Towns you've founded yourself on other worlds are on the page too.

THE SEA
Open the Journal and choose Sea, then Show me. Swim with the stick, hold Dive to go down and Jump to come up. Your breath shows under your health. A Diving Helmet lets you stay down much longer, and a Deep Suit lets you go deeper.
Make the Thimble at a workbench: iron, brass, leather and pressure glass (from the smelter). Hold it, aim at the water and tap Launch. Stand next to it and tap Board. The stick steers, Sink goes down, Rise comes up. The window at the top shows how deep you are, how deep it can go, and its charge.
It charges up at the surface, and beside smoking vents. If it runs flat or gets holed, it floats up by itself. It's never lost. Tap Call sub on any shore, or while swimming, and it comes to you.
The Lamps make it easier to see and harder to hide. Sonar points a blue light at the nearest place worth seeing. Use the button that lights up to gather, open, ring or dock.
Your people start a harbor by themselves once your main town is a real town. You can also send them from the Sea page, and pay silver to finish each step today. Talk to the harbormaster to have your submersible rebuilt or a ship built.
Aboard a ship, the stick points where you want to go. Set a pin on the map and tap the Sail to button, and she'll find her own way. Dive takes you down from the ship, wherever it is. Ashore puts you on the nearest land.

OTHER PEOPLES
Land on a world with a city, walk in, and talk to anyone: they'll take you to whoever's in charge. The Peoples page in your Journal keeps track of everybody.
Gifts, lessons, trade and help all make them like you better. At 10 they'll trade: goods come to your Yard every morning. At 50 they'll be your allies, with fighters on the ground and in the sky.
There are seven steps, from Fire-keepers to Star-farers. You can teach a people anything your own towns have already learned, one lesson a day. Bring what the lesson needs. A people on the fifth step or higher may teach you a secret of theirs, for good.
A city with its gates shut won't talk. You can pay to come in, and make friends slowly. Or you can declare war, and stop whenever you like for some silver. Before a big fight, found a town or a Field Base on that world, make allies, and send for your soldiers at home. If the Realms page says Wars: off, they won't come after what you've taken.

STATIONS, MINES AND SKYHOOKS
Once you've flown the Wren, open the Journal and choose Space (or tap Build, when you're out there). It shows what could be built at the star you're at, what it takes, and what you have. Tap Build it and your people do the rest. If you're short of something, it goes on your list.
A Space Station can be docked with, lived in, and added to. Every few things you add, it grows. Go aboard to walk about: the desk by the landing circle runs it, and you can set down a Hearthstone and build there too.
An Asteroid Mine gives iron, coal and star metal. A Skyhook gives whatever its world is rich in: the star map says what. A Sun Harvester brews star fuel, and round your own suns it sends power home. They grow by themselves, and faster with a station at the same star.
What they make goes to the Yard every day, wherever you are. On a station of yours, or aboard the Everhome, you can get at everything in the Yard: Journal, Works.

BIGGER SHIPS, AND OTHER STARS
A Shipyard on a station builds the Lodestar and then the Everhome. They never land: when you go down to a world, you go in the Longthread. Freighters make everything you have out there give more. Surveyors chart stars and send word of what they find. Escorts guard your works and fly with you in a fight.
Two stations with a Star Road Gate are a step apart, however far away they are. Any station, yours or anybody's, has work going: maps to fill in, black ships to see off, parcels, people who've broken down.
Now and then black ships will come for something of yours. You'll be told, and you'll have until the next night. Go and see them off, or trust to its guns. Nobody is hurt, and nothing is ever lost for good: at worst it's three days being mended.

FINDING PEOPLE
Tap your Hearth and choose Has anyone seen people out there, or open the Journal, Cities, and tap Ask. You'll be shown to the nearest fire. Smoke and tents are on your map as well, and a survivor walking alone is a gold dot on the little map. Talk to anyone at a fire and choose Come and live in my town, all of you. Some of them need something first: food, a bandage, something warm, or a hand with whatever's hunting them.

MINES, WELLS AND THE YARD
What your people find shows on your map, and on the Works page. They start on the nearest by themselves, or tap Start. A Seeker's Rod (a workbench, sticks, iron and glimmer) leans toward the nearest thing nobody's found.
Every place has four sizes. The first comes with a Village, machines come with a Town, the giant ones with an Aether City, and golems with a Metropolis and a Golem Works. Silver gets it done today: talk to the foreman there, or use the Works page.
You can craft and build with what's in the Yard from any of your towns on this world, just as if it were in your stockpile. To put some in your pack, tap it on the Works page. The Yard holds 3,000 of each thing, and sells the rest.

POWER
Big machines, factories and trains need power. Wind Towers make 8, Ley Wells 22, Power Houses 30, Star Engines 60, and a dam 50 or more. Power Houses burn gas, coal or oil from the Yard. With enough for everything, your people build a quarter faster. Without it, the big machines run slow, and nothing worse than that.
Refineries turn oil into fuel and plastic, and gas into starfuel. Factories make steel, glass, brass and Thinking Plates. All of it goes back to the Yard.

WHEN SOMEBODY ELSE WANTS IT
A realm that isn't fond of you may ask for one of your works. Share it, pay them, or say no. If they come for it, you'll have until dusk. Be there and you'll fight beside the watch; if you aren't, they'll hold it or they won't. Hire a watch on the Works page to make it likelier. Nobody who works there is ever hurt, and anything lost can be taken back: go there, and talk to whoever's in charge. Turning Wars off on the Realms page stops the raids, but not the orders for coal.

THE WAR FOR THE SKY
It begins when your home is a town and you've flown. There's no hurry: held worlds wait for you, and any towns you have there are safe.
In space, hold Fire and your ship turns toward the nearest enemy. Tap Torpedo when it's ready. A carrier can't be hurt until every blue shield lamp on it is out. If it goes badly, hold Boost and fly well away: what you've already beaten stays beaten until you land.
On the ground, the spire is marked on your map. Its Warden goes down for a few seconds when you've hurt it enough, and that's when to hit it. Call the banners first (Journal, Realms) and your fighters come too, whatever world you're on.
After that, every few days, the Shear may come down on one of your towns at dusk. You're warned that morning. Turning Wars off on the Realms page stops this as well.

MODERN WEAPONS
Shear machines leave Shear Cores behind. Take them to an Aether Forge. Guns need no ammunition, but they get hot: fire in bursts. A Spark Pistol needs no cores at all, only steel, brass and glimmer, at a workbench. Wearing Jump Boots, hold Jump in the air to rise, and keep holding it to come down gently.

GATES BETWEEN WORLDS
A Star Gate needs a City, and one is enough for everybody: after that, every Waygate you have opens onto every free world, and onto any world where you have a town. Your ship follows you through by itself, and comes down where you are.
Your ship is always wherever you last got out of it, and nobody else ever takes it. If it isn't on the pad, stand on the pad and tap Call ship. You can also send for it from the Journal, under Ships or Stars, wherever you're standing.

REALMS, WAR AND PEACE
When your home is a town, envoys start to arrive. How each realm feels about you runs from -100 to 100. At 10 they'll trade, which is worth silver every day. At 55 they'll be your allies, and come when you call the banners. Gifts help, and so does beating a Great Beast. Every ruler is fond of something in particular.
If a realm comes to hate you, it may declare war. You always get a day's warning before an attack, and nobody in your towns is ever killed: a town that can't hold loses a quarter of its stockpile. If you'd rather nobody started a war with you, turn Wars off on the Realms page.
To win a war, hold your towns, send your army, or go to their capital and sound the attack. Then you choose: friendship, silver, or the city itself.
Train soldiers at an Armory, and leave your spare gear on its racks for them.

FIGHTING BIG THINGS
A ! above something means it's about to do its worst: roll. Hurt a Great Beast enough and it goes down for a few seconds, and everything you do then counts for much more. Thunderhorn runs into rock if there's rock behind you. The Ashwyrm has to land sometimes.
Rust Knights keep their shield toward you: get behind them, or use an axe, a mace or magic. A Gravemaw charges in a straight line, and walls hurt it. Hexers step away when you get close, so be quick. Shades drink your will.

RIDDLES AND PUZZLES
Build a Hall of Riddles (or wait: a town of any size builds its own) and step up to the Riddlemaster's counter. Ask to be asked, about anything or about one subject: you have three candles, and one goes out for each wrong answer. Every right one pays silver, and more the longer your run. Three questions a day are worth three times as much.
Thinking Stones stand about in open country, on every world. Tap one and it shows you a puzzle. Solve it for a gift; in three days it will have thought of another. The ones you've found are on your map, marked with a question mark.
Stuck? The first hint is free, and there's no shame in New one. Everything you solve earns insight, and as it adds up you're given a better title and learn faster from everything you do.

METROPOLIS
You don't have to plan any of it. When a town becomes a City it opens its first new quarter, and then more as it grows. People come to live in it, and children are born in it, for as long as there are beds. If you'd like to help, build homes: Tall Houses, Skytowers and, in a Metropolis, Arcologies. A Star Engine makes aether and silver every day, and a Sky Garden grows as much as three farms.
To tell your people to stop building, ask them at the Hearth.

LOVE AND FAMILY
The Family page in the Journal has every step on it, and a Find button for everyone you know. Say who you'd like to meet, and within a day somebody comes to town. (Or talk to anyone single: choose Sit with them a while.) Sit together once a day, give a present once a day, and go out together once a day. At 20 hearts you're friends, at 45 you can say how you feel, and at 80 you can give a Promise Ring.
Talk to someone and choose Sit a while: once a day, you learn something about them. Choose Give something for a present; everyone has things they love, and flowers, honeycakes and books are never wrong. When you're friends, choose Come out with me, then stand still together somewhere lovely: under the stars, by water, among blossom, up high, in a tavern, in a forest, on a train, or in the air. The orange line at the top reminds you where they'd like to be.
When your hearts are far enough along, say how you feel. Later, a Promise Ring (made at a workbench, or bought from a jeweler), a question, and a wedding at the Shrine. The one you marry can travel with you without taking up a place in your party, and has something for you each morning.
Children need a Family House. A baby sleeps in the cradle upstairs for a few days, then runs about for eight or so, then is nearly grown, and at twenty days old takes up a trade in your town. Play with them once a day, and bring them treats. Mornings at school give them better trades.
Everything about it can wait as long as you like, and if it isn't for you, nobody will bring it up again.

SHOPS AND SCHOOLS
Step up to a shop's counter to see what it sells. Half of what each shop takes goes into the town's stockpile every day. Shops do better in bigger towns, with a school nearby, with time, and when your towns are joined by wagon road or rail. The Journal's Business page lists all of them. Silver you put into a shop pays you a share each morning, and you can take it out whenever you like.

GETTING ABOUT
The skimmer: the stick steers. It follows the ground by itself and rises over trees and roofs. Hold Rise or Sink to fly higher or lower, and tap Land to step off. With a pin on your map, or after tapping Fly beside a town in the Journal, it flies there by itself. It goes with you to other worlds, folded into your ship's hold.
Waygates: walk into the light, or tap it, and choose a town. In any town with a gate, you can also tap Warp in the Journal, under Cities.
Trains: tap the board at a station, or Train in the Journal, under Cities. A line opens by itself once two of your towns have the same kind of station. Undertrains need one of your towns to be a town, and maglevs need a city; after that, any village of yours can have a station too. While you ride, drag to look around, or tap Arrive now.

THE ARMORY AND YOUR SOLDIERS
Tap the counter in the Armory. You can put your spare gear on the racks, look through them, melt down the plainest pieces, train people as soldiers, and ask a squad of four to march with you. Soldiers take the best of what's on the racks by themselves, and get better every day and with every fight. About one in three of your people can be spared for it. What you're wearing, and what's in Quick, is never put away.

YOUR TOWNS
The town you're nearest to is the one your Hearth, your people, your stockpile and your Build menu belong to. Walk, fly or ride to another and it takes over by itself. A friend traveling with you belongs to the town they came from, until you ask them to settle somewhere else. A town grows when it has enough people and the right buildings: Build, then Settlement, lists what's missing. People come at dawn to any town with an empty bed. A Hearth token asks which town you mean, and so does your ship.

WHAT YOU NEED, AND WHERE IT IS
The Needs page in the Journal keeps every job that wants things gathered. Orange numbers are what's missing. "With you" is your pack; "at home" is your stockpile and the chests in your camp; "elsewhere" is any other chest of yours. Things for the ship, for a world's Heart and for people have to be in your pack when you get there. For building, crafting and upgrades, what's in your camp counts where it lies. The blue button points the way or opens the right page. Tap On screen to choose which job is shown while you play.

THE SKY AND YOUR SHIP
Stand beside your ship and tap Board, then Lift off. Lifting off uses one star fuel; brew more at a workbench (aether, coal and glimmer) or buy it from people out there. In space the stick steers, or drag the screen. Hold Boost to go fast, Slow to stop. The ship slows down by itself near a world, so you can't crash. The easiest way to travel: tap Where to?, pick a place, and it flies itself there. When you're close, the green button says Land, Dock, Search or Listen.
The hold is a chest that goes with you. Pack food, water, a pickaxe, wood and cobblestone for a new Hearth, and something to fight with. If your fuel runs out on another world, the ship can always follow the old thread home, slowly.

BLACK SHIPS AND OTHER COMPANY
Sometimes the Shear's black ships find you. Hold Fire: your ship turns toward the nearest one by itself. Or hold Boost and leave. If your hull gives out you come to in quiet orbit; you never lose your ship or your things. Shoot asteroids for iron, star metal and star glass. Stations sell fuel, mend your hull and have news. And if something very large is singing, go and listen.

OTHER WORLDS
Each world has something that needs doing, and no two worlds of one sun ask for the same thing. The top of the screen says what's next, and the places that matter are marked on your map there. See it through and you gain 8 life for good, a gift that depends on the world, and a World Heart, which starships are built around. A few of the oldest worlds still have three obelisks to wake, and a Heart that asks for something.
Some worlds have no air. Your suit holds a few minutes of breath; it fills again near your ship, by your Hearth, and beside glowing Lantern Bulbs. Low gravity lets you leap. Molten rock burns. Fall off a sky island and the clouds put you back.
Creatures there are like nothing at home, and no two worlds have the same ones. Pod fruit and strange meat are good to eat; cook the meat.

THE STARSHIP
A Star Harbor needs a village. Your people build the ship in three parts, from hull plates (made at a Smelter), star metal (smelted from ore on other worlds), star glass, a little brass and skyglass, and one World Heart. If your town has no Aether Forge yet, the Cogni sell brass and the Lumen sell skyglass. After that the Harbor makes it better: a drive that jumps farther, a stronger hull, better lances, a better suit, a bigger hold.
To jump, open the Star map from space, choose The stars, tap one inside the blue ring, and tap Jump. An Observatory on the ground lets you look at the maps any time.

TOWNS THAT GROW BY THEMSELVES
People who live by your Hearth build what the town needs next: homes, farms, wells, lamps, workshops, and later halls and towers. They gather what it takes themselves, pick open ground, and never touch your chests or anything you've placed. The more people, the faster. When you come back from a journey they tell you what they've done.

HANDS AND QUICK ACCESS
Your hands are empty unless you choose something. Open Quick at the bottom left and tap: food and drink are used at once, gear is put on, and anything else goes in your hand. The gold button then says what it will do (Place, Fish, Till, Plant, Launch) and lights up when it can. Tap ✕ to put it away. If you like it always on screen, turn on Keep quick access open in Settings.

THE AIRSHIP
Climb the Skydock and tap Board, or tap Airship (or Call ship) beside the map and it comes to you. The stick steers, Rise and Sink change height, and it always stays above the ground, so you can't crash. Land brings it down on the nearest open ground. With a pin on your map, Fly to takes you there by itself.

THE DEEP
Step into a Deepgate. On every floor something keeps the way down shut: a Warden to beat, three runes to wake in the right order, three shards to find, or a guardian. The thread of light shows the way. Nothing follows you into the first room of a floor, so rest there if you need to. Between floors you choose one of three gifts, which last until you leave. Go up through the gate behind you, or tap Surface, whenever you like: you keep everything you found, and lose nothing if you fall. Every fifth floor you pass becomes a place you can start from.

THE WORLD
Sigilwild goes on forever. Every direction holds new land: meadows, old forests, glass deserts, frozen wastes, drowned marshes, mountain spines, and the strange violet Weirdwood.

MOVING
Left thumb stick: walk (push all the way to run). Drag anywhere on the right to look around. Jump with the blue button.

GATHERING AND BUILDING
TAP TO ACT: tap anything you see. Tap a tree to chop it, a loose stone or bush to gather it, an animal or Hollow to hunt or fight it, a person to talk, a chest, bench or door to use it, or a patch of ground to walk there. Holding a block, seeds or a hoe, tap where you want to place, plant or till. A small blue marker shows your target; touch the stick to stop. You can still aim with the center cross: hold Strike to break or hit what it points at (with nothing under it, Strike swings at the nearest creature in front of you), and tap the green button to talk, open, climb or drink (with nothing under it, it reaches for the nearest person, chest, bench or door). Open Quick to hold something; any item in your Pack can be put in your hand.
Punch trees for logs. Logs make planks, planks make sticks and a Workbench. A Workbench unlocks tools; a Furnace (from cobblestone) smelts ore, cooks food and makes glass. Coal and sticks make torches.

QUESTS
The tracker at the top left shows your current quest; tap it for the full Journal. The main quests walk you from your first tree to the Sanctums and the Weavers' own nine Sigils. Each dawn brings three Hearth tasks with rewards.

HUNTING AND FOOD
Hares, duskfowl, elk, boar, foxes, toads, skinks and great ashen bears roam different lands. Boar and bears fight back. Craft a Hunting Bow (sticks and fiber) and arrows (stick and flint, from gravel; feathers make more). With the bow in hand, hold Strike to shoot where you aim. A fishing rod catches fish: hold it, aim at water and tap Fish, then wait. Cook at a campfire or furnace.

WEAPONS, ARMOR AND GEAR
Open Pack to see what you carry and Hero to see what you wear. You have six slots: weapon, shield, head, body, feet and a charm. Tap gear in your Pack and choose Equip, or tap it in quick access.
Weapons fight differently. Daggers are fast and crit often; swords are balanced; axes and maces hit hard and break Warden plate; spears reach far; bows shoot arrows; wands shoot bolts of will and strengthen your spells. With a bow or wand, Strike shoots at anything under the cross; up close to a block it still mines.
Gear comes in five rarities: Common, Fine, Rare, Epic and Legendary. Rarer gear is stronger and may carry a magical trait (✦): fire, frost, lifesteal, swiftness, warding and more.
At a Workbench, open Hero to Reinforce gear (up to +10, and it repairs it too) or Repair it. Aether gear needs an altar. At a Sanctum's altar you can Enchant gear with a new trait. Salvage unwanted gear at a Workbench for materials.

SKILLS
Six skills grow as you use them: Blades, Heavy Arms, Archery, Sorcery, Guard and Survival. Each level makes you better, and every few levels unlocks a perk. See them in Hero.

DODGING, SNEAKING AND WEAKNESSES
Dodge rolls you the way you're moving (or backward): nothing can touch you mid-roll. Push the stick only partway to sneak: foes notice you from much less far away, and a blow on something that hasn't seen you hits three times as hard (twice for bows and wands). Some creatures fear fire, some frost, some axes and maces: watch for Weak! over their heads. The Journal's Bestiary remembers what each one fears.

THREADBURST AND ASPECTS
Dealing and taking blows, and dodging them, fills your Threadburst gauge. When its button glows, tap it. Your weapon decides the finisher: blades dance through every foe near you, axes and maces break the ground, bows call a rain of arrows, wands bring down stars. Beat a Catacomb's guardian, or find a fallen star, and you can call that Aspect instead. Choose in Spells.

LETTERS FROM THE WILD
Every day or so a raven finds you with a letter. Tap it to read it. It might tell of a wrecked caravan, a fallen star, a named beast, a traveler in trouble, or a bounty. The place is marked on your map for two days. All of them pay in silver and more.

STRIDERS
Tall slate-blue birds with coral crests roam meadows, blossom valleys, shores and deserts. Hold out berries, wheat or bread and wait for one to come to you; feed it two or three times and it trusts you. Tap it to ride: fast, high-jumping, and you can fight from the saddle. Tap Call by the minimap to whistle for it from anywhere above ground.

YOUR PARTY
Ask people at your home to come with you: two at a time, three once your home is a town. Wardens and Masons soften the blows you take, Hunters shoot, Mystics heal you, Cooks feed you, Smiths make you hit harder, and Foragers find extra when you gather.

TOOLS AND WHAT YOU'VE BUILT
The best axe, pick or shovel you're carrying is used by itself: you don't need to hold it. Taps never damage what you've built. To take something down, aim at it and hold Strike. Chests with things in them can't be broken, and your Hearth moves only if you tap it and choose Pack up the Hearth.

LOOT, CACHES AND CHAMPIONS
Creatures drop gear, which glows on the ground by its rarity; walk over it to pick it up. Champions (glowing violet, with a name) are far stronger and always drop fine things.
The wild hides caches: abandoned camps, broken watchtowers, and waycairns (stacked stones marked with an X) with a hoard buried three blocks beneath. Some cairns mark a forgotten vault deep underground: dig down. Break old urns for small finds. Far Sight points to the nearest cache. The minimap (top right) shows what you have found; tap it for the big map.

HOME: THE HEARTH
Pick a good spot: near water and trees, with room to build. Craft a Hearthstone (cobblestone, logs, fiber) and place it. That is home: you wake there, it warms you and cooks food, and nothing unraveled comes within thirty paces. Tap it for the stockpile and your people. A Hearth Token (glimmer, bone, cobblestone) brings you home from anywhere. Roof tiles, timber frame, paleheart planks, polished stone and bookshelves help make it yours.

OTHER PEOPLE
People are camped all over the wild, and some walk it alone. Tap one, or aim at them and tap Talk. Ask them to live at your Hearth (some want something first): they will build a hut, leave their work in the stockpile each dawn, and two can travel with you and fight beside you. Smiths repair your gear, cooks feed you, mystics bless you, wardens guard your home.
Peddlers trade. Gray Pilgrims ignore the world, but will point you to hidden things if you ask. At night the Lamplighter may find you: sit by her light. Beware the red-hooded Thread-Cutters far from home; they fight, and carry loot.

BUILDING AND SETTLEMENTS
Anything you craft that can be placed goes straight into your hand. A gold outline shows where a block will land; tap the gold Place button. In the Pack, "Place it" puts any block or tool in your hand.
Open Build for plans: tents, cabins, farms, wells, walls, lamp posts, then houses, workshops, storehouses and watchtowers, then taverns, shrines and markets, and a town hall. Choose one, aim at the ground (green outline: it fits), rotate it, and tap Build here. Materials come from your pack and the stockpile; your people raise it block by block, faster the more of them there are.
Your home grows from a Camp to a Hamlet, Village, Town and City as people and buildings come. Each level unlocks new plans and widens the ground you can build on. When there are empty homes, new people arrive at dawn. Your people work at the buildings that suit them: foragers on the farms, smiths at the workshop, wardens on the towers.

GETTING UNSTUCK
Jump into a wall to scramble up ledges up to three blocks high. Every Sanctum stairwell has a lit ladder straight up its west side: tap it, or tap Climb, and you go all the way up. If you are ever trapped, open ☰ and choose "I'm stuck: take me home". When you fall, you wake by your Hearth (never in the place you died), and nothing can touch you for a few seconds.

CATACOMBS AND GUARDIANS
Ruined arches over ladder shafts lead down to Catacombs: halls of old brick full of Boneguards, Hollows and crawlers, with chests in some rooms. In the deepest hall waits a guardian (the Hollow King, the Matriarch of Bone or the Thornmother). Step out of the ring of light before it slams, and watch for its other tricks. Its chest opens only once it falls. Catacomb walls can be dug through.

THE GUIDE
Under the orange camp card is a ➜ line: the very next thing to do, worked out for you. Its blue button does the fiddly part: Show me (a pillar of light marks the nearest stones, trees, grass, animals or station), Open Craft (with the right recipe at the top, outlined in blue), Hold it (puts the thing in your hand, ready to place), or Open Build (with the right blueprint first). You can turn it off in Settings.

CAMP STORAGE
In your camp (near your Hearth), everything in your chests and the stockpile counts when you craft or build, and every station you've built in camp counts as nearby, so you don't have to carry it all or run between benches. Away from home, a chest you're standing beside counts too. In the Pack, "Stash in camp" puts what you're carrying (except quick access) into camp storage. Chests are made by hand from 8 planks (Craft → Building, or search "chest").

WAYSTONES
Build a Waystone at a workbench (12 cobblestone, 2 flint and a glimmer) and place it anywhere. Tap a waystone to step to any other waystone, or straight home to your Hearth. Your pets come with you.

STONE AND STICKS
Loose stones and fallen branches lie on the ground everywhere: strike them by hand for cobblestone (and sometimes flint) and sticks. Gray boulders and cliffs need a pickaxe: make a wooden one from planks and sticks.

MARKETS AND SILVER
Once your home is a village, build a Market: a peddler keeps a shop there. Talk to them and choose Browse the shop. Sell what you don't need for silver, and buy seeds, tools, glass, iron, armor and more. A town, a city and an Aether City each bring finer wares. Markets also put silver into your stockpile every day (twice as much with a Clocktower).

THE AETHER AGE
A city can raise an Aether Forge Hall. Its forge makes brass, skyglass, aether lenses, aether lamps, clock faces and the Stormbrand. Then come streetlamps, a Clocktower (doubles market income), an Academy (you learn 25% faster) and, for an Aether City, the Aether Spire: nothing hostile walks within its great light.

TIME
A day lasts twenty minutes and each season ten days. Fair weather lasts most of a day; showers and storms pass in a few minutes.

YOUR CAMP, LEVEL BY LEVEL
The orange card under your stats is your camp: a list of things to build, level by level, from a fire and a lean-to on your first night to a cabin, a garden, neighbors, a market, a town, a city and finally an Aether City. Open the Journal's Camp tab to see every task and its reward.

STATIONS
Workbench: tools, weapons, furniture. Furnace: iron, glass, bricks. Smelter: more iron from the same ore, and steel (iron and coal) for steel swords and helms. Tanning Rack: hide into leather, and leather armor. Drying Rack: jerky and dried fish that fill you up and never spoil. Loom: cloth from fiber or wool, quilted tunics (very warm), bandages and better beds. Well: tap it to drink your fill and fill every empty waterskin.

GARDENS
Make a hoe (sticks and flint, or sticks and cobblestone at a bench). Aim at grass or dirt and tap Till. Hold Duskwheat Seeds (from tall grass, or wheat) or an Emberroot, aim at the farmland and tap Plant. Crops ripen in about half a day: faster in rain or with water (or a well) within four blocks, slowly in winter. Strike ripe crops to harvest: wheat gives seeds back. Fence your garden; gates open and close with Use.

DEFENSES
Fences and gates keep beasts out, and keep your own animals in. Cinder hounds and crawlers won't cross water, so a stream is a fair hiding place. Spike Traps hurt and slow anything hostile that walks over them, but never you or your people.

RIVERS, PONDS AND FISH
Rivers and creeks wind through the land, and ponds lie in the meadows. Silverfin swim in them (fish with a rod, or strike them from the bank). Herons and turtles live by the water.

PETS
Wild cats and stray hounds wander the meadows and forests, and otters live by rivers and ponds. Hold what they like (any fish for cats and otters, any meat for hounds) and stand still, or push the stick only partway. They grow curious and come to you a few steps at a time; tap Feed when they're close. Cooked food wins them over faster: two meals instead of three. Rushing scares them off, but they tire if you keep after them. The words over a wild one tell you how it feels.
A hound fights beside you. A cat purrs and slowly heals you when you rest near it, hisses when danger comes, and rides on your shoulder over water. An otter brings you fish. Tap one to make it stay or follow. Once a day, hold its favorite food and tap Treat: the more hearts, the more it helps. Open the Journal's Animals page to call them from anywhere, send them home, or change their names. Up to five, and a Strider besides.

THE HERD
Hold wheat, seeds or (for rams) berries, and a ram or duskfowl will follow you. Feed it twice and it's yours. It stays where you leave it, so lead it into a fenced yard or a Pasture (Build menu). Tap it to shear wool every two days or take eggs every day; if people live at your home, they gather both into the stockpile. Two of a kind may have young. In a finished Pasture, your people bring in animals themselves.

THE SKY
This is not our world. A great red sun and a small blue one cross the sky by day; three moons rise at night, and a ringed giant hangs always in the north-east.

SEASONS AND WEATHER
Each season lasts ten days: spring, summer, autumn, winter. The top of the screen shows the day, season and weather. Rain refills your thirst when you stand out in it, but wet clothes chill you; storms bring lightning and thunder. Winter turns rain to snow, tints the land white and makes farms yield little, so store food and wear a wool cloak (from ram's wool). Autumn harvests are rich. Deserts and the Ashlands stay dry.

FAR LANDS
Travel more than about 300 paces from where you woke to find stranger country. The Ashlands: black basalt and ash, ember vents that glow and warm you, and cinder hounds at night. The Fungal Grove: giant red and blue mushrooms, glowing caps, shamblers and owls. Blossom Vale: pink trees, flowers, rams and crabs by the water. Ember glands from cinder hounds make torches by the handful.

SANCTUM PUZZLES
Every Sanctum's seal is bound to a puzzle; the tablet in its chamber tells you which. Picture Wall: the wall shines a picture in gold, then hides it; touch the same stones to draw it again (a wrong touch costs nothing, and it shows you again). Rune Riddle: touch the runes the riddle names, in order. Wandering Echoes: lift all three echoes from their pedestals and the seal opens. Singing Stones: touch a stone to hear their song, then touch them back in the same order (a wrong note starts it over). Rune Wheels: tap each wheel to turn it until all four match the tablet's clue.

BOATS
Craft a boat at a workbench (6 planks, 2 sticks, 2 fiber). Hold it, aim at open water and tap Launch. Steer with the stick: boats are fast. Tap Ashore to step onto the nearest land; the boat stays where you left it. Walk up to it and tap Board to sail again. Strike an empty boat to pick it up. You can fish from a boat: hold the rod and aim at the water.

RAIDS
Once your home is a Hamlet, raiders may come at dusk. You'll hear drums. Your wardens and companion fight beside you; break the raid to win its spoils.

CRAFTING STATIONS
Tap a workbench, furnace, campfire or altar to craft there: its recipes come first. Each recipe has Craft and ×5 buttons.

THE WORLD MAP AND FINDING YOUR WAY
Tap the minimap. The map keeps everything you have explored, and grows as you travel. Drag to pan, pinch to zoom. Your towns, your ships and boats, the places you mark, and the Sanctums, Catacombs and caches you find are marked with icons and names, and listed under Places, nearest first. Tap one and choose Guide me: a blue pillar of light rises over it, an arrow on the minimap points the way, and the distance shows under the minimap. In a town, a button at the top switches to the town's own map. "Mark this spot" saves where you stand. Press and hold on the map to be guided anywhere. Your Hearth always has a faint orange pillar. A gold arrow points to your current quest.

THE CAMERA
Pinch with two fingers on the open screen to pull the camera back, all the way up to a high view looking down on the land; pinch outward to come close again, or tap "Near view" under the minimap. Pulled back, you can still drag up and down to tilt between looking straight down and a low angle. Underground or in a Catacomb, pulling back cuts away the rock above your head so you can see the rooms and passages around you. Settings still chooses first or third person for the close view.

UNDERGROUND MAPS
Below ground the minimap turns into a floor plan of the passages you have walked (it says BELOW). Green marks the way out, and an arrow on the edge points to it; the distance shows under the minimap. Ladders are yellow, chests orange. Tap it for the full underground map. Back on the surface, the world map returns.

DIFFICULTY
Peaceful, Easy, Normal or Hard. Change it any time in Settings. It decides how many monsters there are, how strong and how quick, how fast hunger, thirst and cold come on, and what it costs to fall. Harder levels teach you more and turn up finer things.

IF YOU FALL
You wake at your Hearth. On Peaceful you keep everything. On Easy your pack stays where you fell, and you keep what you wear and your quick access. On Normal everything you carry stays there. On Hard, so does what you're wearing. It's tied up in a bundle, marked on your map, with a thread of light over it. Walk up to it and it all goes back where it was. You can send somebody from home to fetch it instead: tap the Hearth. Things in chests and your stockpile are always safe, so leave at home what you can't bear to lose.

FIGHTING
Nearly everything winds up before it hits you: a red mark shows over its head. Step back, or roll just as it swings, and it loses its footing. Hit it while there are stars over it, and it hurts far more. Heavy weapons and lucky blows can break a swing off halfway. Big attacks are marked on the ground first, and the mark fills up: when it's full, don't be there. Rings that roll outward can be jumped.

RED NIGHTS
Every week or so the sun comes up red. That night everything in the dark is stronger, there's more of it, and it carries more. By your Hearth you're as safe as ever, and you can sleep through it. See it through to dawn outside, and there's a prize. Sooner or later somebody comes riding.

TRIALS
Tap your Hearth and ask if there's anything worth fighting. The Ring of Stones sends wave after wave for as long as you can stand it, with something bigger every tenth. Red hood strongholds have a chest and a prisoner. At the Undone Place, put out the three black candles. Ravens bring word of them too.

GUARDIANS
There are seven who might be waiting at the bottom of a Catacomb, or on every fifth floor of the Deep, and somebody you know on the twenty-fifth. Each has a trick to it. The first time you beat any great thing, it leaves its mark: more life and more will, for good.

SHELTER
Campfires warm you, cook, and keep Hollows away. Thatch, planks, logs, stone bricks and doors (two blocks tall, tap to open) make a home. Tap a ladder to climb it from end to end; push the stick back to change direction.

SURVIVAL
You start with a stone blade, hide cap, coat and boots, a buckler, a bow with arrows, a knife, torches, a campfire and some food. Rain and night only make you chilly; real cold comes in the snow, high peaks, icy water and winter, and a roof over your head halves it. On Peaceful and Easy, hunger, thirst and cold can weaken you but never kill you.
Watch your life, food, water, warmth and will. Drink by aiming at water and tapping Use, or carry a waterskin. Cook meat at a furnace. Cold lands and nights chill you; stand near a torch to warm up. A bedroll sets where you wake if you fall, and lets you sleep through the night.

THE NIGHT
When the sun sets, the Hollows walk. They burn in daylight and avoid torchlight. Caves and labyrinths are dark at every hour.

SANCTUMS
Beneath rings of mossy pillars, spiral stairs lead down into labyrinths. At the heart of each is a sealed altar and a puzzle:
· Picture walls: watch the gold picture, then touch the same stones. Wait, and it shows again.
· Runes: a tablet's riddle names the order to wake them. Read the rune names as you aim at them.
· Echoes: three echoes sit on pedestals in the maze's dead ends. Lift all three and the seal opens by itself.
Beware the pressure plates. The first nine altars give you the Weavers' own Sigils. After that, an altar shows you three, and you choose one, or make one you know stronger.

MAGIC
There are seventy-two Sigils, in eight schools, and each is a different spell. Your Spellbook shows them all. Tap one to read about it; if it isn't yours yet, it says where it's waiting.
· Casting: the big spell button casts the first of your eight. The two small ones beside it cast the second and third. Press and hold the big one for the wheel, with all eight: the world waits while you choose.
· To put a spell on a button, tap it in the Spellbook, and then tap a place under Put it on a button.
· Spells cost will, which comes back by itself. A wand makes them stronger and cheaper.
· A sigil gets better the more you cast it. At ranks 2, 5 and 8 there's a place in it for a rune, which changes how it behaves: splits it, echoes it, makes it wider, cheaper or stronger.
· Spells react. Freeze something, then hit it with Stone. Poison it, then set it alight. There are twelve of these, on the page called Reactions.
· The Loom is where you spend threads. You get one for every sigil you learn, and more as you get better.
· Sigils are kept in Sanctums, by the guardians of the Catacombs, in the Deep, at the bottom of the sea, on other worlds, by your allies, by the Riddlemaster, and by things too big to fight alone. A Mystic in one of your towns can teach you some."""

@Composable
private fun HelpMenu(vm: GameVM) {
    FullPanel("How to play", onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Column(Modifier.verticalScroll(rememberScrollState())) { Text(HELP, color = Bone, fontSize = 14.sp, lineHeight = 20.sp, fontFamily = FontFamily.Serif) }
    }
}

// ===================================================================== overlays
@Composable
private fun ChestOverlay(vm: GameVM) {
    val g = vm.game ?: return
    @Suppress("UNUSED_VARIABLE") val t = vm.tick
    val c = g.openBox() ?: return
    val st = remember { DragState() }
    var selO by remember { mutableIntStateOf(-1) }; var selI by remember { mutableIntStateOf(-1) }
    var page by remember { mutableIntStateOf(0) }
    val pages = (c.size + 17) / 18
    if (page >= pages) page = 0
    Column(Modifier.fillMaxSize().background(Panel).blockTouches().statusBarsPadding().navigationBarsPadding().padding(10.dp)) {
        @Suppress("UNUSED_VARIABLE") val liveTick = vm.tick
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (g.openChest == Game.HOME_KEY) "Stockpile" else if (g.openChest == Game.HOLD_KEY) "Ship's hold" else if (g.openChest == Game.ARMORY_KEY) "The Armory" else "Chest", color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("   Drag to move. Tap to see what it is.", color = Dim, fontSize = 12.sp, modifier = Modifier.weight(1f))
            val wanted = remember(vm.tick / 5, g.openChest) { g.needs.wantedFrom(c).sumOf { it.second } }
            if (wanted > 0) { Button(onClick = { vm.audio.click(); selO = -1; vm.post { p -> p.openBox()?.let { b -> p.needs.takeWanted(b) } } }) { Text("Take what I need ($wanted)") }; Spacer(Modifier.width(6.dp)) }
            OutlinedButton(onClick = { vm.audio.click(); selO = -1; vm.post { it.chestStoreAll() } }, modifier = Modifier.mark("store")) { Text("Store all", color = Bone) }
            Spacer(Modifier.width(6.dp))
            val any = (0 until c.size).any { c.counts[it] > 0 }
            Button(onClick = { vm.audio.click(); selO = -1; vm.post { it.chestTakeAll() } }, enabled = any) { Text(if (any) "Take all" else "Empty") }
            TextButton(onClick = { vm.closeChest() }, modifier = Modifier.mark("close")) { Text("Close", fontSize = 16.sp) }
        }
        DragLayer(vm, st) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(Modifier.width(290.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (g.openChest == Game.HOME_KEY) "In the stockpile" else if (g.openChest == Game.HOLD_KEY) "In the hold" else if (g.openChest == Game.ARMORY_KEY) "On the racks" else "In the chest", color = Gold, fontSize = 13.sp)
                        if (pages > 1) for (p in 0 until pages) Text("${p + 1}", color = if (page == p) Color.Black else Bone, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(start = 6.dp).width(26.dp).background(if (page == p) Gold else Color(0x33FFFFFF), RoundedCornerShape(6.dp)).clickable { page = p; selO = -1 }.padding(vertical = 3.dp))
                    }
                    for (row in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                        for (col in 0 until 6) { val i = page * 18 + row * 6 + col
                            if (i < c.size) DragSlot(vm, st, 1, i, 44, if (c.counts[i] > 0) c.ids[i] else 0, c.counts[i], c.meta[i], c.wear[i], selO == 1 && selI == i) { if (c.counts[i] > 0 && !(selO == 1 && selI == i)) { selO = 1; selI = i } else selO = -1 } }
                    }
                }
                Column {
                    Text("In your pack (the top row is quick access)", color = Gold, fontSize = 13.sp)
                    for (row in 0 until 4) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                        for (col in 0 until 8) { val i = row * 8 + col
                            DragSlot(vm, st, 0, i, 42, if (g.inv.counts[i] > 0) g.inv.ids[i] else 0, g.inv.counts[i], g.inv.meta[i], g.inv.wear[i], selO == 0 && selI == i) { if (g.inv.counts[i] > 0 && !(selO == 0 && selI == i)) { selO = 0; selI = i } else selO = -1 } }
                    }
                }
            }
            // what you tapped: a card about it
            val box = if (selO == 1) c else g.inv
            if (selO >= 0 && !st.dragging && selI in 0 until box.size && box.counts[selI] > 0) {
                val o = selO; val i = selI; val id = box.ids[i]
                Column(Modifier.align(if (o == 1) Alignment.BottomEnd else Alignment.BottomStart).width(300.dp).heightIn(max = 190.dp).background(Color(0xF81A1E26), RoundedCornerShape(12.dp)).border(1.dp, Gold.copy(alpha = 0.7f), RoundedCornerShape(12.dp)).blockTouches().padding(10.dp)) {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { Row { Image(vm.icon(id), null, Modifier.size(34.dp), filterQuality = FilterQuality.None); Spacer(Modifier.width(8.dp)); Column { ItemDetail(g, id, box.meta[i], box.wear[i]) } } }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                        SmallButton(if (o == 1) "Take" else "Store", true) { vm.audio.click(); vm.post { it.chestMove(o == 1, i) }; selO = -1 }
                        if (box.counts[i] > 1) SmallButton("Half", false) { vm.audio.click(); vm.post { it.splitStack(o, i) }; selO = -1 }
                        if (Gear.isGear(id)) SmallButton("Wear", false) { vm.audio.click(); val sl = I.def(id).slot; vm.post { it.moveStack(o, i, 2, sl) }; selO = -1 }
                        Spacer(Modifier.weight(1f))
                        Text("✕", color = Dim, fontSize = 16.sp, modifier = Modifier.clickable { selO = -1 }.padding(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun SmallButton(label: String, strong: Boolean, onClick: () -> Unit) =
    Text(label, color = if (strong) Color.Black else Bone, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(if (strong) Gold else Color(0x33FFFFFF), RoundedCornerShape(10.dp)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 7.dp))

/** How brightly something you tapped at [t] is still lit. Kept by the clock, and not as an animation, so it shows even on a phone that's been told not to have any. */
private fun shine(t: Long, @Suppress("UNUSED_PARAMETER") beat: Int): Float { val a = System.currentTimeMillis() - t; return if (a < 450) 1f else (1f - (a - 450) / 650f).coerceIn(0f, 1f) }

@Composable
private fun DialogOverlay(vm: GameVM, d: com.spyderrex.sigilwild.game.Dialog) {
    // some peoples' colors come without their own opacity, or too dark to read by
    val tint = remember(d.color) { val c = Color(d.color or 0xFF000000L); val l = c.red * 0.3f + c.green * 0.59f + c.blue * 0.11f; if (l >= 0.45f) c else androidx.compose.ui.graphics.lerp(c, Color.White, 0.55f) }
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).blockTouches(), contentAlignment = Alignment.BottomCenter) {
        Row(Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.8f).padding(bottom = 10.dp).background(Color(0xF0181614), RoundedCornerShape(12.dp)).border(1.dp, tint.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(14.dp)) {
            // every new thing said starts at its beginning, and says so when there's more of it below
            val words = rememberScrollState()
            LaunchedEffect(d) { words.scrollTo(0) }
            Column(Modifier.weight(1.1f)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(words)) {
                    Text(d.title, color = tint, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(d.text, color = Color(0xFFE8DCC0), fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 21.sp)
                }
                if (words.canScrollForward) Text("▾  there's more: swipe up", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(12.dp))
            // whatever you tap lights up, so you know it heard you
            var litAt by remember { mutableIntStateOf(-1) }; var litT by remember { mutableStateOf(0L) }; val beat = vm.tick
            // the last choice is the way out, and it never leaves the screen, however long the list above it is
            @Composable fun choice(i: Int) {
                val o = d.options[i]; val dim = o.first.startsWith("✗") || o.first.startsWith("("); val lit = if (litAt == i) shine(litT, beat) else 0f
                Text(o.first, color = androidx.compose.ui.graphics.lerp(if (dim) Dim else Bone, if (dim) Color.White else Color.Black, lit), fontSize = 14.sp, modifier = Modifier.mark(if (vm.game?.tutor?.card?.view?.opt?.let { o.first.startsWith(it) } == true) "opt" else "").fillMaxWidth().background(androidx.compose.ui.graphics.lerp(if (dim) Color(0x22000000) else Color(0x33E8C46A), if (dim) Color(0xAAC06A4A) else Color(0xE0E8C46A), lit), RoundedCornerShape(8.dp)).border((1f + lit).dp, androidx.compose.ui.graphics.lerp(Color(0x33FFFFFF), Color.White, lit), RoundedCornerShape(8.dp)).clickable { litAt = i; litT = System.currentTimeMillis(); vm.chooseDialog(i) }.padding(horizontal = 10.dp, vertical = 9.dp))
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (!d.must) Text("✕", color = Bone, fontSize = 18.sp, modifier = Modifier.align(Alignment.End).background(Color(0x33FFFFFF), RoundedCornerShape(8.dp)).clickable { vm.leaveDialog() }.padding(horizontal = 13.dp, vertical = 5.dp))
                Spacer(Modifier.height(6.dp))
                val long = d.options.size > 1; val sc = rememberScrollState()
                LaunchedEffect(d.title) { sc.scrollTo(0) }
                Column(Modifier.weight(1f, fill = false).verticalScroll(sc), verticalArrangement = Arrangement.spacedBy(5.dp)) { for (i in 0 until (if (long) d.options.size - 1 else d.options.size)) choice(i) }
                if (sc.canScrollForward) Text("▾  more: swipe up", color = Gold, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp))
                if (long) { Spacer(Modifier.height(5.dp)); choice(d.options.size - 1) }
            }
        }
    }
}

/** Damage numbers and words floating over the world, drawn every frame. */
@Composable
private fun Pops(g: Game) {
    var frame by remember { mutableStateOf(0L) }
    LaunchedEffect(g) { while (true) androidx.compose.runtime.withFrameNanos { frame = it } }
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD } }
    Canvas(Modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE") val f = frame
        val nc = drawContext.canvas.nativeCanvas
        // signs first, faint, under everything else
        val said = ArrayList<androidx.compose.ui.geometry.Rect>()
        for (s in g.signScreen.sortedByDescending { it.scale }) {
            val x = s.fx * size.width; val y = s.fy * size.height
            paint.textSize = 12.dp.toPx() * s.scale
            val wide = paint.measureText(s.text) / 2; val spot = androidx.compose.ui.geometry.Rect(x - wide, y - paint.textSize, x + wide, y + paint.textSize * 0.3f)
            if (Covers.over(spot) || !s.plaque && said.any { it.overlaps(spot) }) continue; if (!s.plaque) said += spot
            val a = (s.alpha * 255).toInt().coerceIn(0, 255)
            if (s.plaque) {
                val w = paint.measureText(s.text) + 14.dp.toPx() * s.scale; val h = 17.dp.toPx() * s.scale
                val tl = Offset(x - w / 2, y - h * 0.74f); val r = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                drawRoundRect(Color(0xFF0C0E14).copy(alpha = 0.42f * s.alpha), tl, Size(w, h), r)
                drawRoundRect(Color(s.color).copy(alpha = 0.38f * s.alpha), tl, Size(w, h), r, style = Stroke(1.dp.toPx()))
                // a wisp of a cord down to the thing it names
                drawLine(Color(s.color).copy(alpha = 0.3f * s.alpha), Offset(x, tl.y + h), Offset(x, tl.y + h + 6.dp.toPx() * s.scale), 1.dp.toPx())
            } else { paint.color = android.graphics.Color.argb(a * 3 / 4, 0, 0, 0); nc.drawText(s.text, x + 1.5f, y + 1.5f, paint) }
            paint.color = (s.color and 0xFFFFFF) or (a shl 24); nc.drawText(s.text, x, y, paint)
        }
        val list = g.popScreen
        if (list.isEmpty()) return@Canvas
        paint.textSize = 17.dp.toPx()
        for (p in list) {
            val x = p.fx * size.width; val y = p.fy * size.height
            val a = (p.alpha * 255).toInt().coerceIn(0, 255)
            paint.color = android.graphics.Color.argb(a * 3 / 4, 0, 0, 0); nc.drawText(p.text, x + 2f, y + 2f, paint)
            paint.color = (p.color and 0xFFFFFF) or (a shl 24); nc.drawText(p.text, x, y, paint)
        }
    }
}

@Composable
private fun ReadingOverlay(vm: GameVM, text: String) {
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).blockTouches(), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth(0.7f).fillMaxHeight(0.88f).background(Color(0xFF1C1A16), RoundedCornerShape(10.dp)).border(1.dp, Color(0x66E8C46A), RoundedCornerShape(10.dp)).padding(20.dp)) {
            val sc = rememberScrollState(); LaunchedEffect(text) { sc.scrollTo(0) }
            Column(Modifier.weight(1f).verticalScroll(sc)) {
                Text(text, color = Color(0xFFE8DCC0), fontFamily = FontFamily.Serif, fontSize = 16.sp, lineHeight = 23.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (sc.canScrollForward) "▾  there's more: swipe up" else "", color = Gold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Button(onClick = { vm.closeReading() }) { Text("Close") }
            }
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
