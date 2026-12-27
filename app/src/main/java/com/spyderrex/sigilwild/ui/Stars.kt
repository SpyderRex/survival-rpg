package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.engine.Cosmos
import com.spyderrex.sigilwild.engine.Noise
import com.spyderrex.sigilwild.engine.Planet
import com.spyderrex.sigilwild.engine.StarKind
import com.spyderrex.sigilwild.engine.StarSystem
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Hud
import com.spyderrex.sigilwild.game.Orb
import com.spyderrex.sigilwild.game.Settlement
import com.spyderrex.sigilwild.game.SpaceHud
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private val Sky = Color(0xFF9EC8E8)
private fun hue(c: FloatArray) = Color(c[0].coerceIn(0f, 1f), c[1].coerceIn(0f, 1f), c[2].coerceIn(0f, 1f))
private fun far(d: Float) = if (d >= 1000f) "%.1fk".format(d / 1000f) else "${d.toInt()}"

// ===================================================================== flying
/** Everything on screen while you're out between the worlds. */
@Composable
internal fun SpaceLayer(vm: GameVM, g: Game, h: Hud, s: SpaceHud) {
    @Suppress("UNUSED_VARIABLE") val live = vm.tick
    var list by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth; val ht = maxHeight
        // drag anywhere to steer with your thumb
        Box(Modifier.fillMaxSize().pointerInput(g) {
            awaitEachGesture { awaitFirstDown(); do { val ev = awaitPointerEvent(); val c = ev.changes.firstOrNull { it.pressed }; if (c != null) { val d = c.positionChange(); if (d != Offset.Zero) { g.input.look(d.x, d.y); c.consume() } } } while (ev.changes.any { it.pressed }) }
        })
        if (vm.bare) { Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { vm.bare = false } }) { BareHint() }; return@BoxWithConstraints }
        val px = androidx.compose.ui.platform.LocalDensity.current.density
        if (!s.warping) for (l in g.space.labels) { if (s.foes > 0 && !l.aimed) continue
            val x = w * l.fx; val y = ht * l.fy; val col = Color(l.color)
            if (Covers.over(androidx.compose.ui.geometry.Rect((x.value - 34f) * px, (y.value - 34f) * px, (x.value + 34f) * px, y.value * px))) continue
            Column(Modifier.offset(x = x - 60.dp, y = y - 34.dp).width(120.dp).clickable { vm.audio.click(); vm.post { it.space.aim(l.body) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(l.text, color = col, fontSize = if (l.aimed) 13.sp else 11.sp, fontWeight = if (l.aimed) FontWeight.Bold else FontWeight.Normal, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.background(Color(0x77000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
                Text((if (l.aimed) "◇ " else "") + l.sub, color = col.copy(alpha = 0.75f), fontSize = 9.sp, lineHeight = 10.sp)
            }
        }
        // where you're pointing
        Canvas(Modifier.align(Alignment.Center).offset(y = (-6).dp).size(46.dp)) { val c = Offset(size.width / 2, size.height / 2); val k = if (s.foes > 0) Color(0xCCFF8A6A) else Color(0x99FFFFFF); drawCircle(k, size.width * 0.34f, c, style = Stroke(2f)); for (a in 0 until 4) { val x = cos(a * 1.5708f); val y = sin(a * 1.5708f); drawLine(k, c + Offset(x, y) * (size.width * 0.34f), c + Offset(x, y) * (size.width * 0.48f), 2f) } }
        s.foeAt?.let { v -> Canvas(Modifier.align(Alignment.Center).offset(y = (-6).dp).size(130.dp)) { val l = sqrt(v[0] * v[0] + v[1] * v[1]).coerceAtLeast(0.01f); val dx = v[0] / l; val dy = -v[1] / l; val c = Offset(size.width / 2, size.height / 2); val r = size.width / 2; val tip = c + Offset(dx, dy) * r
            val path = androidx.compose.ui.graphics.Path().apply { moveTo(tip.x, tip.y); val b = c + Offset(dx, dy) * (r - 24f); lineTo(b.x - dy * 13f, b.y + dx * 13f); lineTo(b.x + dy * 13f, b.y - dx * 13f); close() }; drawPath(path, Color(0xFFFF5A7A)) } }
        // the ship, and you
        Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) { Cover("bars") { Column(Modifier.background(Glass, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Bar("HULL", s.hull, s.hullMax, Color(0xFF6AB0E0)); Bar("LIFE", h.hp.toFloat(), h.maxHp.toFloat(), Color(0xFFD9473F))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { Mini("FOOD", h.hunger.toFloat(), Color(0xFFC07A20)); Mini("WATER", h.thirst.toFloat(), Color(0xFF2F7AC0)) }
            Text("Star fuel ${s.fuel}   ·   Speed ${s.speed.toInt()}", color = Bone, fontSize = 11.sp)
            if (h.party.isNotEmpty()) Text("With you: " + h.party.joinToString(", ") { it.substringBefore(" (") } + "  ▸", color = Color(0xFF9AE08A), fontSize = 11.sp, modifier = Modifier.clickable { vm.audio.click(); vm.post { it.riders.dialog() } }.padding(vertical = 3.dp))
            if (g.colonies.aboard.isNotEmpty()) Text("Settlers aboard: ${g.colonies.aboard.size}", color = Color(0xFF9AE8B0), fontSize = 10.sp)
        } } }
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.system, color = Sky, fontSize = 13.sp, fontFamily = FontFamily.Serif, modifier = Modifier.background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 2.dp))
            s.line?.let { ln -> Text(ln, color = Color(0xFFFF8AB0), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp).background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) }
            s.big?.let { (k, up, of) -> Column(Modifier.padding(top = 4.dp).background(Glass, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(210.dp).height(8.dp).background(Color(0x66000000), RoundedCornerShape(4.dp))) { Box(Modifier.fillMaxWidth(k.coerceIn(0f, 1f)).fillMaxHeight().background(if (up > 0) Color(0xFF6A7A9A) else Color(0xFFE05A7A), RoundedCornerShape(4.dp))) }
                Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { for (q in 0 until of) Box(Modifier.size(9.dp).background(if (q < up) Color(0xFF7AE8FF) else Color(0xFF2A3040), CircleShape)); Text(if (up > 0) "Put out the shield lamps" else "Its shield is down!", color = if (up > 0) Color(0xFF9AE8FF) else Color(0xFFFFB0A0), fontSize = 11.sp) } } }
            h.tip?.let { tp -> Row(Modifier.padding(top = 6.dp).widthIn(max = 330.dp).background(Color(0xE8141820), RoundedCornerShape(10.dp)).border(1.dp, Color(0x88E8C46A), RoundedCornerShape(10.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) { Text(tp, color = Bone, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f)); TextButton(onClick = { vm.post { it.tipNow = null } }) { Text("Got it") } } }
        }
        Column(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(6.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Pill("Build", Color(0xFF9AE8B0)) { vm.audio.click(); vm.journalTab = 15; vm.openMenu(Menu.JOURNAL) }; Pill("Star map", Sky) { vm.audio.click(); vm.openMenu(Menu.STARS) }; Pill("Pack", Bone) { vm.audio.click(); vm.openMenu(Menu.PACK) }; Pill("Hold", Bone) { vm.audio.click(); vm.post { it.openChest = Game.HOLD_KEY } }; Pill("☰", Bone) { vm.audio.click(); vm.openMenu(Menu.SETTINGS) }
            }
            Pill(if (list) "Close ▴" else "Where to? ▾", Gold) { vm.audio.click(); list = !list }
            if (list) Column(Modifier.width(210.dp).heightIn(max = 170.dp).background(Color(0xDD0C1018), RoundedCornerShape(8.dp)).border(1.dp, Color(0x449EC8E8), RoundedCornerShape(8.dp)).verticalScroll(rememberScrollState()).padding(4.dp)) {
                for (b in s.bodies.sortedBy { (it.x - g.space.x) * (it.x - g.space.x) + (it.z - g.space.z) * (it.z - g.space.z) }) { if (b.kind == Orb.STAR) continue
                    val d = sqrt((b.x - g.space.x) * (b.x - g.space.x) + (b.y - g.space.y) * (b.y - g.space.y) + (b.z - g.space.z) * (b.z - g.space.z)) - b.r
                    Row(Modifier.fillMaxWidth().clickable { vm.audio.click(); vm.post { it.space.flyTo(b) }; list = false }.padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(Color(g.space.colorOf(b)), CircleShape)); Spacer(Modifier.width(7.dp)); Text(b.name, color = Bone, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f)); Text(far(max(0f, d)), color = Dim, fontSize = 10.sp); Text("  Fly", color = Color(0xFF5AE0F0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } }
            }
            else if (s.target != null && !s.warping && s.foes == 0) Cover("card") { Column(Modifier.width(212.dp).background(Color(0xBB0C1018), RoundedCornerShape(8.dp)).border(1.dp, Color(0x449EC8E8), RoundedCornerShape(8.dp)).padding(8.dp)) {
                for ((i, t) in s.card.withIndex()) Text(t, color = if (i == 0) Sky else if (i == 1) Bone else Dim, fontSize = if (i == 0) 14.sp else 11.sp, lineHeight = if (i == 0) 17.sp else 14.sp, fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
                Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(far(s.dist), color = Gold, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    val t = g.space.target
                    if (s.auto) CardButton("Flying itself ✕", Color(0xFF7AE07A)) { vm.audio.click(); vm.post { it.space.auto = false } }
                    else if (t != null && s.dist > 40f) CardButton("Fly there", Gold) { vm.audio.click(); vm.post { it.space.flyTo(t) } }
                }
            } }
            if (!list && !s.warping) g.colonies.below()?.let { p -> CardButton("Send settlers down to ${p.name} (${g.colonies.aboard.size})", Color(0xFF9AE8B0)) { vm.audio.click(); vm.post { it.colonies.drop(p) } } }
        }
        Messages(h, Modifier.align(Alignment.BottomStart).padding(start = 190.dp, bottom = 16.dp))
        if (!s.warping) {
            Stick(g, Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 26.dp, bottom = 22.dp).size(150.dp))
            Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 14.dp, bottom = 10.dp).size(250.dp, 206.dp)) {
                @Composable fun at(dx: Int, dy: Int, size: Int, content: @Composable () -> Unit) = Box(Modifier.align(Alignment.BottomEnd).offset(x = -(dx - size / 2).dp, y = -(dy - size / 2).dp).size(size.dp)) { content() }
                at(46, 46, 90) { HoldButton("Boost", 90, Color(0xFF2A6A9A), onDown = { g.input.jump = true }, onUp = { g.input.jump = false }) }
                at(136, 34, 68) { HoldButton("Fire", 68, if (s.foes > 0) Color(0xFFB04030) else Color(0xFF6A3A2A), onDown = { g.input.attack = true }, onUp = { g.input.attack = false }) }
                at(196, 84, 54) { HoldButton("Slow", 54, Color(0xFF4A4A6A), small = true, onDown = { g.input.sink = true }, onUp = { g.input.sink = false }) }
                if (s.foes > 0) at(46, 126, 62) { HoldButton(if (s.torp > 0f) "${kotlin.math.ceil(s.torp).toInt()}" else "Torpedo", 62, if (s.torp > 0f) Color(0xFF3A3030) else Color(0xFFC07A20), small = true, onDown = { g.input.taps.add("torp") }) }
                s.act?.let { a -> at(112, 116, 78) { HoldButton(a, 78, Color(0xFF3A9A4A), onDown = { g.input.taps.add("use") }) } }
            }
        } else Text("Between the stars...", color = Bone, fontFamily = FontFamily.Serif, fontSize = 18.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 60.dp))
    }
}

// ===================================================================== maps of the sky
/** The star map: this system, the stars around it, the galaxies, and every world you've set foot on. */
@Composable
internal fun StarMenu(vm: GameVM) {
    val g = vm.game ?: return
    var tab by remember { mutableIntStateOf(0) }
    val here = remember(vm.tick / 10) { if (g.space.active) g.space.sys else Cosmos.system(g.homeSeed, Cosmos.galaxyOf(g.worlds.id), Cosmos.sxOf(g.worlds.id), Cosmos.syOf(g.worlds.id))!! }
    FullPanel("The Star Map", onClose = { vm.closeMenu() }) {
        @Suppress("UNUSED_VARIABLE") val live = vm.tick
        Row(verticalAlignment = Alignment.CenterVertically) {
            for ((i, n) in listOf("This system", "The stars", "Galaxies", "Your worlds", "Yours in space").withIndex()) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.clickable { vm.audio.click(); tab = i }.padding(horizontal = 10.dp, vertical = 6.dp))
            Spacer(Modifier.weight(1f)); if (g.voyage.tier > 0) Text("Star fuel ${g.voyage.fuel}/${g.voyage.tank}", color = Bone, fontSize = 12.sp)
        }
        when (tab) { 0 -> SystemMap(vm, g, here); 1 -> StarField(vm, g, here); 2 -> Galaxies(g, here); 4 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { SpaceTab(vm, g) }; else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { WorldsList(vm, g) } }
    }
}

private fun DrawScope.label(p: android.graphics.Paint, t: String, x: Float, y: Float, c: Color, s: Float) { p.textSize = s; p.color = android.graphics.Color.argb(200, 0, 0, 0); drawContext.canvas.nativeCanvas.drawText(t, x + 1.5f, y + 1.5f, p); p.color = android.graphics.Color.argb((c.alpha * 255).toInt(), (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()); drawContext.canvas.nativeCanvas.drawText(t, x, y, p) }
@Composable private fun ink() = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.SERIF } }
private fun DrawScope.backdrop(seed: Int, neb: Color) {
    drawRect(Color(0xFF05060C)); drawCircle(Brush.radialGradient(listOf(neb.copy(alpha = 0.45f), Color.Transparent), Offset(size.width * 0.72f, size.height * 0.28f), size.width * 0.5f), size.width * 0.5f, Offset(size.width * 0.72f, size.height * 0.28f))
    for (i in 0 until 140) drawCircle(Color.White.copy(alpha = 0.15f + Noise.hash(i, 3, 1, seed) * 0.5f), 0.6f + Noise.hash(i, 4, 1, seed) * 1.4f, Offset(Noise.hash(i, 1, 1, seed) * size.width, Noise.hash(i, 2, 1, seed) * size.height))
}
/** A little painted ball: day side toward the star. */
private fun DrawScope.ball(o: Offset, r: Float, p: Planet, toStar: Offset) {
    val l = toStar.getDistance().coerceAtLeast(1f); val lit = o + toStar / l * r * 0.45f
    if (p.ring) drawOval(hue(p.colA).copy(alpha = 0.6f), Offset(o.x - r * 2f, o.y - r * 0.55f), Size(r * 4f, r * 1.1f), style = Stroke(max(2f, r * 0.22f)))
    drawCircle(Brush.radialGradient(listOf(hue(p.colA), hue(p.colB), Color(0xFF0A0A12)), lit, r * 1.7f), r, o); if (p.air) drawCircle(hue(p.horizon).copy(alpha = 0.5f), r + 1.5f, o, style = Stroke(1.8f))
}

@Composable
private fun SystemMap(vm: GameVM, g: Game, sys: StarSystem) {
    var sel by remember(sys.key) { mutableStateOf<Planet?>(sys.planets.firstOrNull { it.id == g.worlds.id }) }
    val paint = ink(); val t = g.day + g.time
    val span = remember(sys.key) { (sys.planets.filter { it.parent < 0 }.maxOfOrNull { it.orbit } ?: 800f) * 1.12f }
    // moons are drawn close round their world, evenly spaced, so you can see and tap them
    fun scr(p: Planet, w: Float, h: Float, u: Float): Offset {
        val k = min(w / 1.9f, h) / 2f / span; val c = Offset(w / 2f, h / 2f)
        if (p.parent < 0) { val q = Cosmos.place(sys, p, t); return c + Offset(q[0] * k * 1.9f, q[2] * k) }
        val o = scr(sys.planets[p.parent], w, h, u); val n = sys.planets.filter { it.parent == p.parent }.indexOf(p); val a = n * 2.09f + t * 0.35f + 0.6f; val r = (46f + n * 13f) * u; return o + Offset(cos(a) * r * 1.35f, sin(a) * r * 0.8f)
    }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds().pointerInput(sys.key) { detectTapGestures { o -> sel = sys.planets.minByOrNull { (scr(it, size.width.toFloat(), size.height.toFloat(), density) - o).getDistance() }?.takeIf { (scr(it, size.width.toFloat(), size.height.toFloat(), density) - o).getDistance() < 60.dp.toPx() } } }) {
            Canvas(Modifier.fillMaxSize()) {
                backdrop(sys.key.toInt() * 31 + 7, hue(sys.nebula)); val k = min(size.width / 1.9f, size.height) / 2f / span; val c = Offset(size.width / 2, size.height / 2)
                val sc = Color(0xFF000000 or sys.star.color); drawCircle(Brush.radialGradient(listOf(sc, sc.copy(alpha = 0.25f), Color.Transparent), c, 60f), 60f, c)
                if (sys.star == StarKind.HOLE) { drawCircle(Color.Black, 15f, c); drawOval(sc, Offset(c.x - 32f, c.y - 7f), Size(64f, 14f), style = Stroke(3f)) } else { drawCircle(Color.White, 13f * sys.star.size, c); if (sys.star == StarKind.TWIN) drawCircle(Color(0xFF9AC8FF), 6f, c + Offset(24f, -6f)) }
                for (p in sys.planets) if (p.parent < 0) drawOval(Color(0x33FFFFFF), Offset(c.x - p.orbit * k * 1.9f, c.y - p.orbit * k), Size(p.orbit * k * 3.8f, p.orbit * k * 2f), style = Stroke(1.2f))
                for (p in sys.planets) { val o = scr(p, size.width, size.height, density); val r = (6f + p.radius * 0.16f).coerceAtMost(26f); ball(o, r, p, c - o); if (p === sel) drawCircle(Gold, r + 7f, o, style = Stroke(2.5f))
                    label(paint, p.name, o.x, o.y + r + 22f, if (p.id == g.worlds.id && !g.space.active) Color(0xFF9AE8B0) else if (g.worlds.known(p.id)) Bone else Color(0xFFB0B4C0), if (p.parent < 0) 22f else 18f)
                    if (p.id == g.worlds.id && !g.space.active) label(paint, "▼ you are here", o.x, o.y - r - 8f, Color(0xFF9AE8B0), 20f) }
                // your own ships, on their way between
                for (q in g.ships.all) { if (q.state != 1 && q.state != 3) continue; val a0 = if (q.state == 1) q.world else q.to; val b0 = if (q.state == 1) q.to else q.world; val pa = sys.planets.firstOrNull { it.id == a0 && !(q.adrift && q.state == 3) }; val pb = sys.planets.firstOrNull { it.id == b0 && !(q.adrift && q.state == 1) }; if (pa == null && pb == null) continue
                    val e = Offset(size.width * 0.96f, size.height * 0.06f); val oa = pa?.let { scr(it, size.width, size.height, density) } ?: e; val ob = pb?.let { scr(it, size.width, size.height, density) } ?: e; val u = ((t - q.since) / (q.until - q.since).coerceAtLeast(0.001f)).coerceIn(0f, 1f); val col = Color(q.kind.color); val o = oa + (ob - oa) * u
                    drawLine(col.copy(alpha = 0.22f), oa, ob, 1.5f); drawCircle(Color.Black, 6f, o); drawCircle(col, 4.5f, o) }
                if (g.space.active) { val near = sys.planets.firstOrNull { p -> val b = g.space.bodies.firstOrNull { it.planet === p }; b != null && (b.x - g.space.x) * (b.x - g.space.x) + (b.z - g.space.z) * (b.z - g.space.z) < (b.r * 2.4f + 60f) * (b.r * 2.4f + 60f) }; val o = if (near != null) scr(near, size.width, size.height, density) + Offset(-26f, -22f) else c + Offset(g.space.x * k * 1.9f, g.space.z * k); drawCircle(Color.Black, 9f, o); drawCircle(Color(0xFFFFE8A0), 6f, o); label(paint, "you", o.x, o.y - 12f, Color(0xFFFFE8A0), 20f) }
            }
            Text("${sys.name}  ·  ${sys.star.title.lowercase()}", color = Sky, fontFamily = FontFamily.Serif, fontSize = 14.sp, modifier = Modifier.padding(6.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.width(220.dp).verticalScroll(rememberScrollState())) {
            val p = sel
            if (p == null) { Text("Tap a world to read about it.", color = Dim, fontSize = 13.sp); for (q in g.frontier.at(sys.key)) Text("⌂ ${q.name}: your ${q.form.lowercase()}", color = Color(0xFF9AE8FF), fontSize = 12.sp, lineHeight = 15.sp); sys.station?.let { Text("There's a ${it.one} station here: fuel, a market, and news.", color = Bone, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }; if (sys.wrecks) Text("Something is drifting out past the asteroids.", color = Bone, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            else {
                Text(p.name, color = Gold, fontSize = 18.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold); Text(p.kind.title, color = Sky, fontSize = 13.sp); Text(p.kind.blurb, color = Bone, fontSize = 13.sp, lineHeight = 17.sp, fontFamily = FontFamily.Serif)
                Spacer(Modifier.height(4.dp))
                Text("Gravity: ${if (p.gravity < 0.6f) "very light" else if (p.gravity < 0.85f) "light" else "much like home"}\nAir: ${if (p.air) "good to breathe" else "none. Watch your breath"}\nWarmth: ${if (p.heat >= 2) "burning" else if (p.heat == 1) "warm" else if (p.heat == 0) "mild" else if (p.heat == -1) "cold" else "bitter"}" + (if (p.isHome) "" else "\nDanger: ${"●".repeat(p.danger.coerceAtMost(8))}"), color = Bone, fontSize = 12.sp, lineHeight = 16.sp)
                if (!p.isHome) Text("Rich in ${g.frontier.rich(p)}." + (if (g.frontier.at(sys.key).any { it.kind == com.spyderrex.sigilwild.game.Berth.HOOK && it.world == p.id }) " Your Skyhook lifts it out." else ""), color = Color(0xFF9AE08A), fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
                Text(p.race?.let { "The ${it.folk} live here. ${it.blurb}" } ?: if (p.isHome) "This is where you woke." else "Nobody has lived here for a long time.", color = Dim, fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
                g.worlds.notes[p.id]?.let { n -> NoteLines(g, n) }
                ColonyLine(vm, g, p)
                Go(vm, g, p.id)
            }
        }
    }
}

/** The way there, from wherever you are now. */
@Composable
private fun Go(vm: GameVM, g: Game, id: Long) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val pad = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    if (g.space.active) {
        val b = g.space.bodies.firstOrNull { it.planet?.id == id }
        if (b != null) Button(onClick = { vm.audio.click(); vm.post { it.space.flyTo(b) }; vm.closeMenu() }, contentPadding = pad, modifier = Modifier.padding(top = 6.dp)) { Text("Fly there") }
        else { val s = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(id), Cosmos.sxOf(id), Cosmos.syOf(id)); if (s != null && s.galaxy == g.space.sys.galaxy) Jump(vm, g, s) else Text("It's in another galaxy. The way there is through the black holes.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
    } else if (id == g.worlds.id) Text("You're standing on it.", color = Color(0xFF9AE8B0), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    else Text(if (g.voyage.tier == 0) "You'd need something that flies between worlds." else "Board your ship and lift off to go there.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
}
@Composable
private fun Jump(vm: GameVM, g: Game, s: StarSystem) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val why = g.space.canJump(s)
    if (why == null) Button(onClick = { vm.audio.click(); vm.post { it.space.jump(s) }; vm.closeMenu() }, modifier = Modifier.padding(top = 6.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text("Jump to ${s.name}  (${g.space.cost(s)} fuel)") }
    else Text(why, color = Color(0xFFE0A080), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun NoteLines(g: Game, n: com.spyderrex.sigilwild.game.WorldNote) {
    Column(Modifier.padding(top = 5.dp)) {
        val hereNow = n.id == g.worlds.id
        val lvl = if (hereNow && g.hasHome) Settlement.level(g) else n.level; val pop = if (hereNow) g.npcs.count { !it.following } + g.towns.others.sumOf { it.pop } else n.pop
        if (lvl >= 0) Text("⌂ ${if (hereNow) g.townName() else n.colony}: a ${Settlement.levels[lvl]}, $pop ${if (pop == 1) "person" else "people"}", color = Color(0xFFFFB070), fontSize = 12.sp)
        if (n.id != 0L && !Cosmos.isDeck(n.id)) Cosmos.planet(g.homeSeed, n.id)?.let { p -> for ((k, l) in g.peoples.card(p).withIndex()) Text(l, color = if (l.startsWith("✓")) Color(0xFFFF9AC0) else if (k == 0) Bone else Dim, fontSize = 12.sp, lineHeight = 15.sp) }
        if (!hereNow) { val d = g.day - n.lastDay; Text(if (d <= 0) "You left today" else "$d day${if (d > 1) "s" else ""} since you left", color = Dim, fontSize = 11.sp) }
    }
}

/** Every world you've set foot on, and how it fares. */
@Composable
internal fun WorldsList(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val live = vm.tick
    val l = g.worlds.notes.values.sortedBy { it.firstDay }
    if (l.size < 2) Text(if (g.voyage.tier == 0) "So far there's only this one. But look up some night: those lights are places. Sooner or later one of them is bound to come down to you." else "You have a ship and a sky full of worlds. The ones you visit are kept here.", color = Bone, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 6.dp))
    else Text("Kindle a Hearth on any world to settle there. Your people keep building while you're gone.", color = Dim, fontSize = 12.sp)
    for (n in l) {
        val p = Cosmos.planet(g.homeSeed, n.id) ?: continue
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22FFFFFF), RoundedCornerShape(8.dp)).padding(8.dp)) {
            Canvas(Modifier.size(44.dp)) { ball(Offset(size.width / 2, size.height / 2), size.width * 0.32f, p, Offset(-10f, -10f)) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name + (if (n.id == g.worlds.id && !g.space.active) "  ·  you are here" else ""), color = Gold, fontSize = 15.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                val s = Cosmos.system(g.homeSeed, Cosmos.galaxyOf(n.id), Cosmos.sxOf(n.id), Cosmos.syOf(n.id))!!
                Text("${p.kind.title}  ·  ${if (s.isHome) "home system" else s.name}, ${Cosmos.galaxyName(s.galaxy, g.homeSeed)}", color = Sky, fontSize = 11.sp); NoteLines(g, n)
            }
            if (g.space.active) Go(vm, g, n.id)
        }
    }
    val fr = com.spyderrex.sigilwild.engine.Race.entries.filter { g.worlds.friends(it) > 0 }
    if (fr.isNotEmpty()) { Text("PEOPLES WHO KNOW YOU", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)); for (r in fr) { val f = g.worlds.friends(r); Text("${r.folk}: ${if (f >= 15) "they tell stories about you" else if (f >= 8) "a friend" else if (f >= 3) "welcome" else "acquainted"}  ($f)", color = Color(0xFF000000 or r.skin), fontSize = 13.sp) } }
}

@Composable
private fun StarField(vm: GameVM, g: Game, here: StarSystem) {
    var zoom by remember { mutableStateOf(0f) }; var pan by remember { mutableStateOf(Offset.Zero) }; var sel by remember { mutableStateOf<StarSystem?>(null) }; val paint = ink()
    fun near(cx: Float, cy: Float, r: Int): List<StarSystem> { val x0 = kotlin.math.floor(cx).toInt(); val y0 = kotlin.math.floor(cy).toInt(); val out = ArrayList<StarSystem>(); for (y in y0 - r..y0 + r) for (x in x0 - r..x0 + r) Cosmos.system(g.homeSeed, here.galaxy, x, y)?.let { out.add(it) }; return out }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()
            .pointerInput(here.key) { detectTransformGestures { _, p, z, _ -> val z0 = if (zoom == 0f) size.height / 6f else zoom; zoom = (z0 * z).coerceIn(size.height / 14f, size.height / 2.5f); pan -= p / zoom } }
            .pointerInput(here.key) { detectTapGestures { o -> val z = if (zoom == 0f) size.height / 6f else zoom; val cx = here.x + pan.x; val cy = here.y + pan.y; sel = near(cx + (o.x - size.width / 2f) / z, cy + (o.y - size.height / 2f) / z, 1).minByOrNull { val dx = (it.x - cx) * z + size.width / 2f - o.x; val dy = (it.y - cy) * z + size.height / 2f - o.y; dx * dx + dy * dy } } }) {
            Canvas(Modifier.fillMaxSize()) {
                backdrop(here.galaxy * 77 + 5, hue(here.nebula)); val z = if (zoom == 0f) size.height / 6f else zoom; val cx = here.x + pan.x; val cy = here.y + pan.y
                fun at(s: StarSystem) = Offset((s.x - cx) * z + size.width / 2, (s.y - cy) * z + size.height / 2)
                val me = at(here)
                if (g.voyage.range > 0f) { drawCircle(Color(0x1A5AE0F0), g.voyage.range * z, me); drawCircle(Color(0x885AE0F0), g.voyage.range * z, me, style = Stroke(2f)) }
                val r = min(12, (size.width / z / 2f).toInt() + 2)
                for (s in near(cx, cy, r)) { val o = at(s); if (o.x !in -30f..size.width + 30f || o.y !in -30f..size.height + 30f) continue; val c = Color(0xFF000000 or s.star.color); val q = 5f + s.star.size * 4f
                    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.7f), Color.Transparent), o, q * 3.2f), q * 3.2f, o)
                    if (s.star == StarKind.HOLE) { drawCircle(Color.Black, q, o); drawCircle(c, q + 2f, o, style = Stroke(2.5f)) } else drawCircle(Color.White, q * 0.62f, o)
                    val seen = s.isHome || g.stat("sys_${s.key}") > 0; if (seen) drawCircle(Color(0xFF9AE8B0), q + 5f, o, style = Stroke(1.6f)); if (g.frontier.station(s.key) != null) { drawCircle(Color(0xFF9AE8FF), q + 5f, o, style = Stroke(4f)); label(paint, "⌂", o.x, o.y - q - 10f, Color(0xFF9AE8FF), 24f) }; if (g.frontier.strike?.let { k -> g.frontier.post(k.post)?.key == s.key } == true) { drawCircle(Color(0xFFFF6A6A), q + 13f, o, style = Stroke(3f)); label(paint, "black ships", o.x, o.y - q - 32f, Color(0xFFFF8A7A), 20f) }; if (g.frontier.job?.let { (it.kind == com.spyderrex.sigilwild.game.Frontier.CHART || it.kind == com.spyderrex.sigilwild.game.Frontier.LOST) && it.key == s.key } == true) { drawCircle(Color(0xFFFFE070), q + 13f, o, style = Stroke(3f)); label(paint, "your job", o.x, o.y - q - 32f, Color(0xFFFFE070), 20f) }; if (s === sel || s.key == sel?.key) { drawCircle(Gold, q + 9f, o, style = Stroke(2.6f)); drawLine(Color(0x99E8C46A), me, o, 2f) }
                    if (z > size.height / 9f || seen || s.key == sel?.key) label(paint, s.name, o.x, o.y + q + 20f, if (seen) Color(0xFF9AE8B0) else Color(0xFFC0C4D0), 20f) }
                drawCircle(Color(0xFFFFE8A0), 5f, me); label(paint, "you", me.x, me.y - 16f, Color(0xFFFFE8A0), 20f)
            }
            Text(Cosmos.galaxyName(here.galaxy, g.homeSeed), color = Sky, fontFamily = FontFamily.Serif, fontSize = 14.sp, modifier = Modifier.padding(6.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.width(220.dp).verticalScroll(rememberScrollState())) {
            val s = sel
            if (s == null) { Text("Every light is a sun with worlds of its own. Drag to look around, pinch to zoom, tap a star to pick it.", color = Dim, fontSize = 13.sp, lineHeight = 17.sp); if (g.voyage.range > 0f) Text("The blue ring is as far as your ship can jump.", color = Color(0xFF5AE0F0), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)); Text("Green ring: you've been there.  Dark with a bright rim: a black hole, the way to another galaxy.", color = Bone, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            else {
                Text(s.name, color = Gold, fontSize = 18.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold); Text(s.star.title, color = Color(0xFF000000 or s.star.color), fontSize = 13.sp)
                val dx = s.x - here.x; val dy = s.y - here.y; Text("%.1f light-years away".format(sqrt(dx * dx + dy * dy)), color = Bone, fontSize = 12.sp)
                if (s.star == StarKind.HOLE) Text("A knot in the sky. Fly into it and you'll come out in ${Cosmos.galaxyName(s.galaxy + 1, g.homeSeed)}.", color = Color(0xFFFFB060), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(vertical = 4.dp))
                Spacer(Modifier.height(4.dp)); for (p in s.planets) Row(verticalAlignment = Alignment.CenterVertically) { Canvas(Modifier.size(18.dp)) { ball(Offset(size.width / 2, size.height / 2), size.width * 0.3f, p, Offset(-10f, -10f)) }; Text(" ${p.name}: ${p.kind.title.lowercase()}" + (p.race?.let { r -> " (${r.folk}${if (g.worlds.notes[p.id] == null && p.soc?.stance == com.spyderrex.sigilwild.engine.Stance.HOSTILE) ", unfriendly" else ""})" } ?: ""), color = if (g.worlds.notes[p.id]?.v?.get(com.spyderrex.sigilwild.game.Peoples.WAR) == 1) Color(0xFFFF8A7A) else Bone, fontSize = 12.sp, lineHeight = 15.sp) }
                s.station?.let { Text("◎ ${it.one} station", color = Sky, fontSize = 12.sp) }
                for (q in g.frontier.at(s.key)) Text("⌂ ${q.name}: your ${q.form.lowercase()}", color = Color(0xFF9AE8FF), fontSize = 12.sp, lineHeight = 15.sp)
                if (s.key != here.key) { if (g.space.active) Jump(vm, g, s) else Text(if (g.voyage.tier < 2) "Too far for anything but a starship." else "Lift off first, then jump from space.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            }
        }
    }
}

@Composable
private fun Galaxies(g: Game, here: StarSystem) {
    val paint = ink(); val far = max(here.galaxy, g.worlds.notes.keys.maxOfOrNull { Cosmos.galaxyOf(it) } ?: 0)
    Box(Modifier.fillMaxSize().clipToBounds()) {
        Canvas(Modifier.fillMaxSize()) {
            backdrop(991, Color(0xFF3A2A6A)); val n = far + 2
            for (i in 0..n) {
                // each one a little farther along a rising thread
                val k = if (n == 0) 0.5f else i / n.toFloat(); val o = Offset(size.width * (0.13f + 0.74f * k), size.height * (0.62f - 0.24f * sin(k * 5f + 0.6f))); val r = size.height * (if (i == here.galaxy) 0.23f else 0.16f)
                if (i < n) { val k2 = (i + 1) / n.toFloat(); drawLine(Color(if (i < far) 0x88FFE8A0 else 0x33FFFFFF), o, Offset(size.width * (0.13f + 0.74f * k2), size.height * (0.62f - 0.24f * sin(k2 * 5f + 0.6f))), 2f) }
                val known = i <= far; val a = Color.hsv((Noise.hash(3, 7, 2, g.homeSeed) + i * 0.382f) % 1f * 360f, 0.5f, 1f); val arms = 2 + Noise.hashInt(i, 8, 2, g.homeSeed) % 3; val tilt = 0.35f + Noise.hash(i, 9, 2, g.homeSeed) * 0.4f
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = if (known) 0.9f else 0.3f), a.copy(alpha = if (known) 0.35f else 0.12f), Color.Transparent), o, r * 0.55f), r * 0.55f, o)
                for (q in 0 until 260) { val f = q / 260f; val th = f * 7f + (q % arms) * 6.283f / arms + Noise.hash(q, i, 5, 3) * 0.7f; val rr = r * (0.12f + f * 0.95f); drawCircle((if (q % 5 == 0) Color.White else a).copy(alpha = (if (known) 0.85f else 0.25f) * (1f - f * 0.6f)), 1.2f + Noise.hash(q, i, 6, 3) * 1.6f, o + Offset(cos(th) * rr, sin(th) * rr * tilt)) }
                label(paint, if (known) Cosmos.galaxyName(i, g.homeSeed) else "?", o.x, o.y + r + 26f, if (i == here.galaxy) Gold else if (known) Bone else Color(0xFF8A8A98), 24f)
                if (i == here.galaxy) label(paint, "you are here", o.x, o.y + r + 48f, Color(0xFF9AE8B0), 20f)
            }
        }
        Text("Black holes tie one galaxy to the next. Nobody has ever found the last one.", color = Dim, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp))
    }
}

/** For the Journal: the story of the world you're standing on, and the thread that leads to the sky. */
@Composable
internal fun WorldStory(g: Game) {
    val p = g.worlds.planet; val t = g.worlds.tale
    if (p != null && g.peoples.errands.on(p)) {
        val o = g.worlds.objective(); Text("${p.name.uppercase()} · ${p.kind.title.uppercase()}", color = Sky, fontSize = 11.sp); Text(p.goal.title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = FontFamily.Serif)
        Text(g.peoples.errands.intro(p), color = if (o == null) Dim else Bone, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp)
        Text(if (o == null) "✓ Done. ${g.peoples.errands.after(p)}" else "→ ${o.first}", color = if (o == null) Color(0xFF9AE08A) else Gold, fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 4.dp))
        Spacer(Modifier.height(14.dp))
    } else if (p != null && t != null) {
        val n = g.worlds.here
        Text("${p.name.uppercase()} · ${p.kind.title.uppercase()}", color = Sky, fontSize = 11.sp); Text(t.title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = FontFamily.Serif)
        for (k in 0..2) Text(if (n.obelisks and (1 shl k) != 0) "\"${t.lines[k]}\"" else "· An obelisk you haven't woken", color = if (n.obelisks and (1 shl k) != 0) Bone else Dim, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 2.dp))
        if (n.step >= 1) Text((if (n.brought > 0) "✓ " else "· ") + "${t.ask} (${t.n} ${com.spyderrex.sigilwild.game.I.name(t.item)})", color = if (n.brought > 0) Dim else Bone, fontSize = 14.sp)
        if (n.step >= 2) Text((if (n.titan) "✓ " else "· ") + "Face ${t.titan} at the World's Heart", color = if (n.titan) Dim else Bone, fontSize = 14.sp)
        if (n.healed) { Text("❤ ${t.heart}", color = Color(0xFFFFB0D0), fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp); Text("${t.gift}.", color = Color(0xFF9AE08A), fontSize = 13.sp) }
        Spacer(Modifier.height(14.dp))
    } else g.voyage.quest()?.let { (q, _) -> Text("SOMETHING IN THE SKY", color = Sky, fontSize = 11.sp); Text(q, color = Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = FontFamily.Serif); Spacer(Modifier.height(14.dp)) }
}
