package com.spyderrex.sigilwild.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.game.CityMap
import com.spyderrex.sigilwild.game.Game
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val MapBlue = Color(0xFF5AE0F0)

/** The two maps, side by side at the top: the world, and whichever town you're in. */
@Composable
internal fun MapTabs(vm: GameVM, town: CityMap.Ref?, city: Boolean) {
    if (town == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable fun tab(label: String, on: Boolean, go: () -> Unit) = Text(label, color = if (on) Color.Black else Bone, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.background(if (on) Gold else Color(0x33FFFFFF), RoundedCornerShape(9.dp)).clickable { vm.audio.click(); go() }.padding(horizontal = 14.dp, vertical = 7.dp))
        tab("The world", !city) { vm.showCity(false) }
        tab("⌂ ${town.name}", city) { vm.showCity(true) }
    }
}

/** Closer, further, and back to where you are: in the corner, where a thumb can find them. */
@Composable
internal fun BoxScope.MapButtons(vararg l: Pair<String, () -> Unit>) {
    Column(Modifier.align(Alignment.BottomEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((n, f) in l) Box(Modifier.size(40.dp).background(Color(0xCC14181E), RoundedCornerShape(10.dp)).border(1.dp, Color(0x66E8C46A), RoundedCornerShape(10.dp)).clickable { f() }, contentAlignment = Alignment.Center) { Text(n, color = Bone, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
    }
}

/** One town, street by street: every place in it with its name, a list of them by kind, and the way there. */
@Composable
internal fun CityMenu(vm: GameVM, g: Game, ref: CityMap.Ref, here: CityMap.Ref?) {
    var city by remember(ref.key) { mutableStateOf<CityMap.City?>(null) }
    var land by remember(ref.key) { mutableStateOf<ImageBitmap?>(null) }
    val x0 = floor(ref.cx - ref.r).toInt() - 14; val z0 = floor(ref.cz - ref.r).toInt() - 14; val w = (ref.r * 2f).toInt() + 28
    LaunchedEffect(ref.key) { while (true) { vm.post { q -> city = runCatching { q.city.draw(ref) }.getOrNull() ?: city }
        land = withContext(Dispatchers.Default) { runCatching { picture(g, x0, z0, w) }.getOrNull() } ?: land; delay(2200) } }
    val inside = here?.key == ref.key
    var zoom by vm::cityZoom
    var pan by remember(ref.key) { mutableStateOf(if (inside) Offset(g.mapX, g.mapZ) else Offset(ref.cx, ref.cz)) }
    var sort by remember(ref.key) { mutableStateOf<CityMap.Sort?>(null) }
    var pick by remember(ref.key) { mutableStateOf<CityMap.Spot?>(null) }
    DisposableEffect(Unit) { onDispose { vm.keepZoom() } }
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD; strokeJoin = android.graphics.Paint.Join.ROUND } }
    fun away(s: CityMap.Spot) = sqrt((s.gx - g.mapX) * (s.gx - g.mapX) + (s.gz - g.mapZ) * (s.gz - g.mapZ))
    fun go(s: CityMap.Spot) { vm.audio.click(); vm.post { it.city.go(s) }; vm.closeMenu() }
    FullPanel(if (here == null || !inside) ref.name else "Map", onClose = { vm.closeMenu() }, head = { MapTabs(vm, here ?: ref, true); Spacer(Modifier.weight(1f)) }) {
        val beat = vm.tick
        Row(Modifier.fillMaxSize().padding(top = 4.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF0A0C10), RoundedCornerShape(6.dp)).clipToBounds()
                .pointerInput(ref.key) { detectTransformGestures { _, p, z, _ -> val low = min(size.width, size.height) / (ref.r * 2f + 30f); zoom = (zoom * z).coerceIn(min(low, 3f), 30f); pan = Offset((pan.x - p.x / zoom).coerceIn(ref.cx - ref.r, ref.cx + ref.r), (pan.y - p.y / zoom).coerceIn(ref.cz - ref.r, ref.cz + ref.r)) } }
                .pointerInput(ref.key) { detectTapGestures(
                    onTap = { o -> val wx = pan.x + (o.x - size.width / 2) / zoom; val wz = pan.y + (o.y - size.height / 2) / zoom; val reach = 22.dp.toPx() / zoom
                        val l = city?.spots?.filter { sort == null && it.npc == null || it.sort == sort } ?: emptyList()
                        // the building your finger's on; or else whatever's nearest to it
                        pick = l.filter { it.holds(wx, wz, 0f) }.minByOrNull { it.w * it.d } ?: l.filter { it.holds(wx, wz, reach) }.minByOrNull { (it.cx - wx) * (it.cx - wx) + (it.cz - wz) * (it.cz - wz) }; if (pick != null) vm.audio.click() },
                    onLongPress = { o -> val wx = pan.x + (o.x - size.width / 2) / zoom; val wz = pan.y + (o.y - size.height / 2) / zoom; vm.audio.click(); vm.post { it.guideTo("your pin", wx, wz) } }) }) {
                val c = city
                Canvas(Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_VARIABLE") val live = beat
                    fun scr(wx: Float, wz: Float) = Offset((wx - pan.x) * zoom + size.width / 2, (wz - pan.y) * zoom + size.height / 2)
                    fun seen(o: Offset, by: Float = 60f) = o.x > -by && o.y > -by && o.x < size.width + by && o.y < size.height + by
                    land?.let { b -> val o = scr(x0.toFloat(), z0.toFloat()); drawImage(b, dstOffset = IntOffset(o.x.toInt(), o.y.toInt()), dstSize = IntSize((w * zoom).toInt(), (w * zoom).toInt()), filterQuality = FilterQuality.None) }
                    drawRect(Color(0x42080A10))
                    // the streets
                    if (!g.worlds.away) for (r in g.roads.all) { val n = r.laid; if (n < 2) continue; val wd = max(2f, (r.wide * 2 + 1) * zoom * 0.82f); var i = 2; while (i < n + 1) { val j = min(i, n - 1); val a = scr(r.x(i - 2) + 0.5f, r.z(i - 2) + 0.5f); if (seen(a, 30f + zoom * 2)) drawLine(Color(0xD8CFC2A4), a, scr(r.x(j) + 0.5f, r.z(j) + 0.5f), wd, StrokeCap.Round); i += 2 } }
                    val all = c?.spots ?: emptyList(); val nc = drawContext.canvas.nativeCanvas; val dp1 = 1.dp.toPx()
                    fun wanted(s: CityMap.Spot) = sort == null || s.sort == sort
                    for (s in all) { if (s.npc != null || s.w < 2f) continue; val o = scr(s.x, s.z); val sz = Size(s.w * zoom, s.d * zoom); if (o.x > size.width || o.y > size.height || o.x + sz.width < 0 || o.y + sz.height < 0) continue
                        val k = Color(s.sort.color); val on = wanted(s); drawRect(if (on) k.copy(alpha = if (sort != null) 0.5f else 0.30f) else Color(0x55101418), o, sz)
                        drawRect(if (on) k else Color(0x55A0A0A0), o, sz, style = Stroke(if (s === pick) 3f * dp1 else 1.1f * dp1, pathEffect = if (s.done) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))) }
                    // the quarters, large and faint, underneath everything
                    val big = ArrayList<Rect>(); if (c != null && zoom < 9f) for (q in c.quarters) { val o = scr(q.x, q.z); if (!seen(o, 200f)) continue; paint.textSize = (if (zoom < 3.2f) 12f else 16f).sp.toPx(); paint.style = android.graphics.Paint.Style.FILL; paint.color = 0x90FFFFFF.toInt()
                        val nm = q.name.uppercase(); val hw = paint.measureText(nm) / 2f + 6f; val y = o.y - (if (zoom < 3.2f) 12f else 24f) * dp1; val r = Rect(o.x - hw, y - paint.textSize, o.x + hw, y + 4f); if (big.any { it.overlaps(r) }) continue; big += r; nc.drawText(nm, o.x, y, paint) }
                    // the way there
                    val way = g.way.path; if (way.size >= 6 && g.hasPin) { var a = scr(g.mapX, g.mapZ); var i = 0; while (i < way.size) { val e = scr(way[i], way[i + 2]); drawLine(Color(0xFF103840), a, e, 6f * dp1 / 1.6f, StrokeCap.Round); a = e; i += 3 }; a = scr(g.mapX, g.mapZ); i = 0; while (i < way.size) { val e = scr(way[i], way[i + 2]); drawLine(MapBlue, a, e, 2.4f * dp1, StrokeCap.Round); a = e; i += 3 }
                        if (!g.way.whole) drawLine(MapBlue.copy(alpha = 0.6f), a, scr(g.pinX, g.pinZ), 1.6f * dp1, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f))) }
                    else if (g.hasPin) drawLine(MapBlue.copy(alpha = 0.5f), scr(g.mapX, g.mapZ), scr(g.pinX, g.pinZ), 1.6f * dp1, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f)))
                    // people out and about
                    if (sort == null || sort == CityMap.Sort.PEOPLE) for (m in g.mobs) if (!m.dead && m.type.person && m.perch == 0) { val o = scr(m.x + g.mapX - g.player.x, m.z + g.mapZ - g.player.z); if (seen(o)) { val dear = g.love.close(m.npc); drawCircle(Color.Black, (if (dear) 4.4f else 3.2f) * dp1, o); drawCircle(if (dear) Color(0xFFFF7A9A) else Color(0xFF9AE8B0), (if (dear) 3.4f else 2.2f) * dp1, o) } }
                    // signs and names, the ones that matter most first, and none on top of another
                    val taken = ArrayList<Rect>(); val from = if (sort != null || zoom >= 8.5f) 0 else if (zoom >= 6f) 14 else if (zoom >= 4f) 30 else if (zoom >= 2.6f) 52 else 70
                    for (s in all.sortedByDescending { if (it === pick) 1000 else it.rank }) { if (!wanted(s) || s.npc != null && sort != CityMap.Sort.PEOPLE && s.rank < 40) continue; if (s !== pick && s.rank < from) continue
                        val o = scr(s.cx, s.cz); if (!seen(o)) continue; val big = s === pick || s.rank >= 80; val rr = (if (big) 9f else 7.5f) * dp1; val box = Rect(o.x - rr, o.y - rr, o.x + rr, o.y + rr); if (s !== pick && taken.any { it.overlaps(box) }) continue; taken += box
                        val k = Color(s.sort.color); drawCircle(Color.Black, rr + 1.4f * dp1, o); drawCircle(if (s.done) k else k.copy(alpha = 0.55f), rr, o); if (s === pick) drawCircle(Color.White, rr + 3f * dp1, o, style = Stroke(1.6f * dp1))
                        paint.style = android.graphics.Paint.Style.FILL; paint.color = android.graphics.Color.BLACK; paint.textSize = rr * 1.45f; nc.drawText(s.icon, o.x, o.y + rr * 0.5f, paint)
                        paint.textSize = (if (big) 12.5f else 11f).sp.toPx(); val tw = paint.measureText(s.name) / 2f; val th = paint.textSize
                        for (ty in floatArrayOf(o.y + rr + th * 1.02f, o.y - rr - th * 0.35f)) { val t = Rect(o.x - tw, ty - th * 0.85f, o.x + tw, ty + th * 0.25f); if (s !== pick && taken.any { it !== box && it.overlaps(t) }) continue; taken += t
                            paint.style = android.graphics.Paint.Style.STROKE; paint.strokeWidth = 3f * dp1; paint.color = 0xE0000000.toInt(); nc.drawText(s.name, o.x, ty, paint); paint.style = android.graphics.Paint.Style.FILL; paint.color = if (s === pick) android.graphics.Color.WHITE else (s.sort.color and 0xFFFFFFFFL).toInt(); nc.drawText(s.name, o.x, ty, paint); break } }
                    if (g.hasPin) { val o = scr(g.pinX, g.pinZ); drawCircle(Color.Black, 5.6f * dp1, o); drawCircle(MapBlue, 4f * dp1, o) }
                    val p = scr(g.mapX, g.mapZ); val a = g.camYaw; drawLine(Color.Black, p, p + Offset(cos(a) * 15f * dp1, sin(a) * 15f * dp1), 3.6f * dp1, StrokeCap.Round); drawLine(Color.White, p, p + Offset(cos(a) * 14f * dp1, sin(a) * 14f * dp1), 1.8f * dp1, StrokeCap.Round); drawCircle(Color.Black, 6f * dp1, p); drawCircle(Color.White, 4.2f * dp1, p)
                }
                Text("N ↑", color = Bone, fontSize = 12.sp, modifier = Modifier.align(Alignment.TopCenter).padding(4.dp))
                if (c == null) Text("Unrolling the plan...", color = Dim, fontFamily = FontFamily.Serif, modifier = Modifier.align(Alignment.Center))
                MapButtons("+" to { zoom = (zoom * 1.5f).coerceAtMost(30f) }, "−" to { zoom = (zoom / 1.5f).coerceAtLeast(1f) }, (if (inside) "◎" to { pan = Offset(g.mapX, g.mapZ) } else "⌂" to { pan = Offset(ref.cx, ref.cz) }))
                // whatever's been picked, and how to get to it
                pick?.let { s -> Column(Modifier.align(Alignment.BottomStart).padding(8.dp).widthIn(max = 330.dp).background(Color(0xEE14181E), RoundedCornerShape(10.dp)).border(1.dp, Color(s.sort.color), RoundedCornerShape(10.dp)).padding(horizontal = 11.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("${s.icon}  ${s.name}", color = Color(s.sort.color), fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false)); Text("✕", color = Dim, fontSize = 15.sp, modifier = Modifier.clickable { pick = null }.padding(start = 12.dp, end = 4.dp)) }
                    Text(s.about, color = Bone, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("${away(s).toInt()}m ${g.dirName(s.gx - g.mapX, s.gz - g.mapZ)} of you" + (if (s.where.isNotEmpty()) ", in ${s.where}" else ""), color = Dim, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp)); CardButton(if (inside) "Take me there" else "Guide me there", MapBlue) { go(s) } } }
            }
            Spacer(Modifier.width(10.dp))
            val state = rememberLazyListState()
            val list = remember(city, sort, beat / 20) { val l = city?.spots ?: emptyList(); (if (sort == null) l.filter { it.npc == null && it.rank >= 30 } else l.filter { it.sort == sort }).sortedWith(if (sort == CityMap.Sort.PEOPLE) compareByDescending<CityMap.Spot> { it.rank }.thenBy { it.name } else compareBy<CityMap.Spot> { away(it) }) }
            LazyColumn(Modifier.width(226.dp).fillMaxHeight(), state = state) {
                item { Column { Text(ref.name, color = Gold, fontFamily = FontFamily.Serif, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(ref.word + (city?.let { q -> (if (q.people > 0) "  ·  ${q.people} people" else "") + "  ·  ${q.built} buildings" } ?: ""), color = Dim, fontSize = 11.sp)
                    if (g.hasPin) Text("✕ Stop guiding (${g.pinName})", color = MapBlue, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp).background(Color(0x225AE0F0), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); vm.post { it.hasPin = false } }.padding(horizontal = 9.dp, vertical = 5.dp)) } }
                item { val sorts = listOf<CityMap.Sort?>(null) + (city?.sorts() ?: emptyList())
                    Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { for (row in sorts.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (s in row) { val on = sort == s; val k = s?.let { Color(it.color) } ?: Bone
                        Text(s?.title ?: "All", color = if (on) Color.Black else k, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.background(if (on) k else Color(0x22FFFFFF), RoundedCornerShape(8.dp)).border(1.dp, k.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).clickable { vm.audio.click(); sort = s; pick = null }.padding(horizontal = 9.dp, vertical = 5.dp)) } } } }
                if (city != null && list.isEmpty()) item { Text("Nothing here yet.", color = Dim, fontSize = 12.sp) }
                items(list) { s -> Row(Modifier.fillMaxWidth().padding(vertical = 1.dp).background(if (s === pick || pick != null && pick!!.name == s.name && pick!!.x == s.x && pick!!.z == s.z) Color(0x44FFFFFF) else Color.Transparent, RoundedCornerShape(6.dp)).clickable { vm.audio.click(); pick = s; pan = Offset(s.cx, s.cz); if (zoom < 4f) zoom = 5f }.padding(vertical = 3.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.icon, color = Color(s.sort.color), fontSize = 14.sp, modifier = Modifier.width(21.dp))
                    Column(Modifier.weight(1f)) { Text(s.name, color = Bone, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis); Text((if (s.sort == CityMap.Sort.PEOPLE) s.about.substringBefore('.') + "  ·  " else "") + "${away(s).toInt()}m ${g.dirName(s.gx - g.mapX, s.gz - g.mapZ)}" + (if (s.where.isNotEmpty() && s.sort != CityMap.Sort.PEOPLE) "  ·  ${s.where}" else ""), color = Dim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Text("Go", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(MapBlue, RoundedCornerShape(8.dp)).clickable { go(s) }.padding(horizontal = 10.dp, vertical = 5.dp)) } }
                item { Text(if (sort == null) "Homes, wells and people have lists of their own, above. Pinch to zoom, and more names appear. Tap a building to see what it is; press and hold to be guided to that spot." else "Pinch to zoom, drag to look around.", color = Dim, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(vertical = 8.dp)) }
            }
        }
    }
}

/** The ground and the rooftops, as they'd look from a kite. */
private fun picture(g: Game, x0: Int, z0: Int, w: Int): ImageBitmap {
    val px = IntArray(w * w) { 0xFF12151B.toInt() }
    for (cz in Math.floorDiv(z0, 16)..Math.floorDiv(z0 + w - 1, 16)) for (cx in Math.floorDiv(x0, 16)..Math.floorDiv(x0 + w - 1, 16)) { val c = g.mapColors[Chunk.key(cx, cz)] ?: continue
        for (z in max(z0, cz * 16) until min(z0 + w, cz * 16 + 16)) for (x in max(x0, cx * 16) until min(x0 + w, cx * 16 + 16)) px[(z - z0) * w + x - x0] = c[(z and 15) * 16 + (x and 15)] }
    return Bitmap.createBitmap(px, w, w, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Bought it, sold it, or couldn't: a slip of paper over whatever else is on the screen. */
@Composable
internal fun SlipLayer(vm: GameVM) {
    @Suppress("UNUSED_VARIABLE") val beat = vm.tick
    val s = vm.game?.deals?.slip ?: return; val age = System.currentTimeMillis() - s.at; if (age > 3200) return
    val pop = remember { Animatable(1f) }; LaunchedEffect(s.serial) { pop.snapTo(1.16f); pop.animateTo(1f, tween(260)) }
    val k = if (s.good) Color(0xFF8AE07A) else Color(0xFFFFB070)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Row(Modifier.statusBarsPadding().padding(top = 10.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = ((3200 - age) / 450f).coerceIn(0f, 1f) }.widthIn(max = 480.dp).background(Color(0xFA10161A), RoundedCornerShape(12.dp)).border(2.dp, k, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (s.id != 0) { Image(vm.icon(s.id), null, Modifier.size(32.dp), filterQuality = FilterQuality.None); Spacer(Modifier.width(10.dp)) }
            Column { Text((if (s.good) "✓  " else "") + s.title, color = if (s.good) k else Bone, fontSize = 15.sp, fontWeight = FontWeight.Bold); if (s.note.isNotEmpty()) Text(s.note, color = Bone, fontSize = 12.sp) }
        }
    }
}
