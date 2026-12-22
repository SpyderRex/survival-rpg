package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Drag and drop between item slots. Owners: 0 pack, 1 the open chest, 2 what you wear. */
class DragState {
    var owner by mutableIntStateOf(-1)
    var index by mutableIntStateOf(-1)
    var item by mutableIntStateOf(0)
    var count by mutableIntStateOf(0)
    var pos by mutableStateOf(Offset.Zero)
    var over by mutableIntStateOf(-1)
    var origin = Offset.Zero
    val rects = HashMap<Int, Rect>()
    fun key(o: Int, i: Int) = o * 1000 + i
    fun hit(p: Offset): Int = rects.entries.firstOrNull { it.value.contains(p) }?.key ?: -1
    val dragging get() = owner >= 0
    fun end() { owner = -1; index = -1; item = 0; over = -1 }
}

/** Holds the slots, and draws the item under your finger on top of everything while you drag it. */
@Composable
fun DragLayer(vm: GameVM, st: DragState, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().onGloballyPositioned { st.origin = it.positionInRoot() }) {
        content()
        if (st.dragging && st.item != 0) {
            Box(Modifier.offset { IntOffset((st.pos.x - st.origin.x - 28.dp.toPx()).toInt(), (st.pos.y - st.origin.y - 44.dp.toPx()).toInt()) }.size(56.dp).background(Color(0xCC1E2329), RoundedCornerShape(10.dp)).border(2.dp, Gold, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                Image(vm.icon(st.item), null, Modifier.size(42.dp), filterQuality = FilterQuality.None)
                if (st.count > 1) Text("${st.count}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp))
            }
        }
    }
}

/** One slot you can tap (to see what's in it) or drag (to move it). */
@Composable
fun DragSlot(vm: GameVM, st: DragState, owner: Int, i: Int, size: Int, id: Int, n: Int, meta: Int, wear: Int, selected: Boolean, placeholder: String = "", onTap: () -> Unit) {
    val key = st.key(owner, i)
    val idNow by rememberUpdatedState(id); val nNow by rememberUpdatedState(n); val tapNow by rememberUpdatedState(onTap)
    DisposableEffect(key) { onDispose { st.rects.remove(key) } }
    Box(Modifier.onGloballyPositioned { st.rects[key] = it.boundsInRoot() }.pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(); down.consume()
            var moved = Offset.Zero; var drag = false
            try {
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    val root = (st.rects[key]?.topLeft ?: Offset.Zero) + c.position
                    if (!c.pressed) {
                        c.consume()
                        if (drag) { val h = st.hit(root); st.end(); drag = false; if (h >= 0 && h != key) vm.post { it.moveStack(owner, i, h / 1000, h % 1000) } }
                        else tapNow()
                        break
                    }
                    moved += c.positionChange()
                    if (!drag && idNow != 0 && moved.getDistance() > 8.dp.toPx()) { drag = true; st.item = idNow; st.count = nNow; st.index = i; st.owner = owner }
                    if (drag) { st.pos = root; st.over = st.hit(root) }
                    c.consume()
                }
            } finally { if (drag) st.end() }
        }
    }) {
        val lifted = st.owner == owner && st.index == i
        ItemBox(vm, if (lifted) 0 else id, if (lifted) 0 else n, meta, wear, size, selected || (st.dragging && st.over == key), placeholder, null)
    }
}
