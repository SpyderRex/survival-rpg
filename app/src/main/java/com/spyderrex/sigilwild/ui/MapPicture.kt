package com.spyderrex.sigilwild.ui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.spyderrex.sigilwild.engine.Chart
import java.nio.ShortBuffer
import kotlin.math.floor
import kotlin.math.max

/** A picture out of sixteen-bit colors: half the size of the other kind, and the map's kept that way already. */
internal fun chartImage(px: ShortArray, w: Int, h: Int): ImageBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565).also { it.copyPixelsFromBuffer(ShortBuffer.wrap(px, 0, w * h)) }.asImageBitmap()

/**
 * What the big map's made of: one picture of everywhere you've been, from far enough off to be a sensible size however far that is, and
 * a sharp one of the part you're looking at laid over it. Both are drawn away from the screen's own thread, so the map opens at once.
 */
internal class MapPicture(val chart: Chart) {
    class Part(val img: ImageBitmap, val x: Int, val z: Int, val step: Int, val w: Int, val h: Int) { fun covers(x0: Float, z0: Float, x1: Float, z1: Float) = x0 >= x && z0 >= z && x1 <= x + w * step && z1 <= z + h * step }
    var whole by mutableStateOf<Part?>(null); private set
    var close by mutableStateOf<Part?>(null); private set
    private var wholeAt = 0L; private var wholeStamp = -1; private var closeAt = 0L; private var closeStamp = -1; private var buf = ShortArray(0)
    @Volatile var cx = 0f; @Volatile var cz = 0f; @Volatile var vw = 0f; @Volatile var vh = 0f; @Volatile var zoom = 1f

    private fun take(x: Int, z: Int, w: Int, h: Int, step: Int): Part { if (buf.size < w * h) buf = ShortArray(w * h); chart.picture(x, z, w, h, step, buf); return Part(chartImage(buf, w, h), x, z, step, w, h) }
    /** Call now and then, from anywhere but the screen's own thread. */
    fun look() {
        val now = System.currentTimeMillis(); val s = chart.stamp
        if (whole == null || s != wholeStamp && now - wholeAt > 5000L) { wholeAt = now; wholeStamp = s; val b = chart.bounds(); whole = if (b == null) null else { var step = 1; while (max(b[2] - b[0], b[3] - b[1]) / step > 1024) step *= 2
            val x = Math.floorDiv(b[0], step) * step; val z = Math.floorDiv(b[1], step) * step; take(x, z, (b[2] - x + step - 1) / step, (b[3] - z + step - 1) / step, step) } }
        val f = whole ?: return; if (vw < 2f || vh < 2f) return
        // how many blocks to a dot, for it to be worth drawing: never finer than can be seen, and never a picture too big to be quick
        val bw = vw / zoom; val bh = vh / zoom; var step = 1; while (max(bw, bh) * 1.4f / step > 1400f) step *= 2
        if (step >= f.step) { close = null; return }
        val x0 = cx - bw / 2; val z0 = cz - bh / 2; val c = close; if (c != null && c.step == step && c.covers(x0, z0, x0 + bw, z0 + bh) && (s == closeStamp || now - closeAt < 2500L)) return
        closeAt = now; closeStamp = s; val x = Math.floorDiv(floor(x0 - bw * 0.2f).toInt(), step) * step; val z = Math.floorDiv(floor(z0 - bh * 0.2f).toInt(), step) * step
        close = take(x, z, (bw * 1.4f / step).toInt() + 2, (bh * 1.4f / step).toInt() + 2, step)
    }
    fun DrawScope.draw(at: (Float, Float) -> androidx.compose.ui.geometry.Offset) { for (p in listOfNotNull(whole, close)) { val a = at(p.x.toFloat(), p.z.toFloat()); val b = at((p.x + p.w * p.step).toFloat(), (p.z + p.h * p.step).toFloat()); val ax = floor(a.x).toInt(); val az = floor(a.y).toInt()
        drawImage(p.img, dstOffset = IntOffset(ax, az), dstSize = IntSize(floor(b.x).toInt() - ax, floor(b.y).toInt() - az), filterQuality = FilterQuality.None) } }
}
