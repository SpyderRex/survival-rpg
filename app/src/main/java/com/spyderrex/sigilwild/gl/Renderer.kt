package com.spyderrex.sigilwild.gl

import android.content.Context
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.util.Log
import com.spyderrex.sigilwild.engine.Atlas
import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Chunk
import com.spyderrex.sigilwild.engine.Shaders
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.FloatList
import com.spyderrex.sigilwild.game.Models
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import com.spyderrex.sigilwild.engine.Under
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class RenderSettings {
    @Volatile var radius = 4
    @Volatile var quality = 0           // 0 auto, 1 fast, 2 sharp
    @Volatile var brightness = 1f
    @Volatile var fov = 70f
    @Volatile var fps = 0f
    @Volatile var scaleNow = 0.7f
    @Volatile var errors = 0
    /** Soft style: rounded land, painted textures, gentler colors. Classic: crisp blocks and pixels. */
    @Volatile var soft = true
    @Volatile var atlasDirty = false
    /** Which of the levels it's at, whether it finds its own, and whether you've set things by hand. */
    @Volatile var perf = Level.AUTO
    @Volatile var at = 1
    val level: Level get() = Level.ALL[(if (perf in Level.ALL.indices) perf else at).coerceIn(0, Level.ALL.size - 1)]
}

class GameView(ctx: Context, holder: () -> Game?, settings: RenderSettings) : GLSurfaceView(ctx) {
    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        setRenderer(WorldRenderer(holder, settings))
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}

private class Prog(vs: String, fs: String, extra: String = "") {
    val id: Int
    private val locs = HashMap<String, Int>()
    init {
        val v = sh(GL_VERTEX_SHADER, Shaders.ES_HEADER + extra + vs); val f = sh(GL_FRAGMENT_SHADER, Shaders.ES_HEADER + extra + fs)
        id = glCreateProgram(); glAttachShader(id, v); glAttachShader(id, f); glLinkProgram(id)
        val ok = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) throw RuntimeException("link: " + glGetProgramInfoLog(id))
        glDeleteShader(v); glDeleteShader(f)
    }
    private fun sh(t: Int, src: String): Int {
        val s = glCreateShader(t); glShaderSource(s, src); glCompileShader(s)
        val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) throw RuntimeException("compile: " + glGetShaderInfoLog(s))
        return s
    }
    fun use() = glUseProgram(id)
    fun loc(n: String) = locs.getOrPut(n) { glGetUniformLocation(id, n) }
    fun f(n: String, v: Float) { val l = loc(n); if (l >= 0) glUniform1f(l, v) }
    fun i(n: String, v: Int) { val l = loc(n); if (l >= 0) glUniform1i(l, v) }
    fun v2(n: String, a: Float, b: Float) { val l = loc(n); if (l >= 0) glUniform2f(l, a, b) }
    fun v3(n: String, a: Float, b: Float, c: Float) { val l = loc(n); if (l >= 0) glUniform3f(l, a, b, c) }
    fun v4(n: String, a: Float, b: Float, c: Float, d: Float) { val l = loc(n); if (l >= 0) glUniform4f(l, a, b, c, d) }
    fun m4(n: String, m: FloatArray) { val l = loc(n); if (l >= 0) glUniformMatrix4fv(l, 1, false, m, 0) }
    fun v4a(n: String, a: FloatArray, count: Int) { val l = loc(n); if (l >= 0 && count > 0) glUniform4fv(l, count, a, 0) }
}

private class GpuChunk(val key: Long) {
    var vbo = 0; var quads = 0; var solid = 0
    var tvbo = 0; var tquads = 0; var lit = 0; var darkFrom = 0
    var version = -1
    val cx = Chunk.keyX(key); val cz = Chunk.keyZ(key)
}

class WorldRenderer(private val holder: () -> Game?, private val settings: RenderSettings) : GLSurfaceView.Renderer {
    private lateinit var solidP: Prog; private lateinit var waterP: Prog; private lateinit var brightP: Prog; private lateinit var blurP: Prog; private var markP: Prog? = null
    private var full: Array<Prog>? = null; private var plainer: Array<Prog>? = null; private var plainBad = false; private var litely = false
    private var ridgeTex = 0; private var ridgeStamp = -1; private val ridgeBuf: java.nio.FloatBuffer = ByteBuffer.allocateDirect(com.spyderrex.sigilwild.game.Skyline.N * 4).order(ByteOrder.nativeOrder()).asFloatBuffer(); private val ridgeMask = LongArray(64)
    private var noiseTex = 0; private val glowFbo = IntArray(2); private val glowTex = IntArray(2); private var glowW = 0; private var glowH = 0; private var markVbo = 0; private val marks = FloatList(512); private val soft = FloatList(); private var glowing = true
    private lateinit var chunkP: Prog; private lateinit var boxP: Prog; private lateinit var partP: Prog; private var shadeP: Prog? = null
    private lateinit var alienP: Prog; private lateinit var spaceP: Prog; private lateinit var worldP: Prog; private lateinit var ringP: Prog; private lateinit var sunP: Prog; private lateinit var holeP: Prog; private lateinit var rainP: Prog
    private var rainIds = 0; private var rainVbo = 0; private var rainStamp = -1; private var firstLoad = 0
    private var nebTex = 0; private var nebKey = 0L
    private var lastWorld: com.spyderrex.sigilwild.engine.World? = null
    private val dirVp = FloatArray(16); private val dirInv = FloatArray(16)
    private lateinit var skyP: Prog; private lateinit var lineP: Prog; private lateinit var blitP: Prog
    private var atlasTex = 0; private var indexBuf = 0
    private var cubeVbo = 0; private var quadVbo = 0; private var fsVbo = 0; private var lineVbo = 0
    private var instVbo = 0; private var partVbo = 0
    private var fbo = 0; private var fboTex = 0; private var fboDepth = 0; private var fbW = 0; private var fbH = 0
    private var vw = 1; private var vh = 1
    private val chunks = HashMap<Long, GpuChunk>()
    private var lastGame: Game? = null
    private val inst = FloatList(); private val parts = FloatList(); private val shades = FloatList(512); private var shadeVbo = 0
    private var scratch: ByteBuffer = ByteBuffer.allocateDirect(1 shl 20).order(ByteOrder.nativeOrder())
    private var fscratch: FloatBuffer = ByteBuffer.allocateDirect(1 shl 18).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var last = 0L; private var fpsT = 0f; private var fpsN = 0
    private var scale = 0.7f; private var perfT = 0f; private var perfN = 0; private var locked = false
    private var failed = false
    private val vp = FloatArray(16); private val invVp = FloatArray(16)
    private var hurtFlash = 0f; private var lastHp = -1f
    private val dyn = FloatArray(16); private val dynCol = FloatArray(16)

    companion object { const val MAXQ = 16384 }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        fbo = 0; fboTex = 0; fboDepth = 0; fbW = 0; chunks.clear(); lastGame = null; nebTex = 0; lastWorld = null; glowW = 0; glowTex[0] = 0; noiseTex = 0; ridgeTex = 0; ridgeStamp = -1
        try {
            chunkP = Prog(Shaders.CHUNK_VS, Shaders.CHUNK_FS); solidP = Prog(Shaders.CHUNK_VS, Shaders.SOLID_FS); waterP = Prog(Shaders.CHUNK_VS, Shaders.WATER_FS); brightP = Prog(Shaders.BLIT_VS, Shaders.BRIGHT_FS); blurP = Prog(Shaders.BLIT_VS, Shaders.BLUR_FS); boxP = Prog(Shaders.BOX_VS, Shaders.BOX_FS)
            full = arrayOf(chunkP, solidP, waterP); plainer = null; plainBad = false
            shadeP = try { Prog(Shaders.SHADE_VS, Shaders.SHADE_FS) } catch (e: Exception) { Log.e("Sigilwild", "shade", e); null }
            markP = try { Prog(Shaders.MARK_VS, Shaders.MARK_FS) } catch (e: Exception) { Log.e("Sigilwild", "mark", e); null }
            partP = Prog(Shaders.PART_VS, Shaders.PART_FS); skyP = Prog(Shaders.SKY_VS, Shaders.SKY_FS)
            lineP = Prog(Shaders.LINE_VS, Shaders.LINE_FS); blitP = Prog(Shaders.BLIT_VS, Shaders.BLIT_FS)
            alienP = Prog(Shaders.SKY_VS, Shaders.ALIEN_SKY_FS); spaceP = Prog(Shaders.SKY_VS, Shaders.SPACE_FS); worldP = Prog(Shaders.CARD_VS, Shaders.WORLD_FS)
            ringP = Prog(Shaders.CARD_VS, Shaders.RING_FS); sunP = Prog(Shaders.CARD_VS, Shaders.SUN_FS); rainP = Prog(Shaders.RAIN_VS, Shaders.RAIN_FS); holeP = Prog(Shaders.CARD_VS, Shaders.HOLE_FS)
        } catch (e: Exception) { Log.e("Sigilwild", "shader", e); failed = true; com.spyderrex.sigilwild.ui.CrashLog.nonFatal("shaders", e); return }
        // atlas
        val ids = IntArray(1)
        glGenTextures(1, ids, 0); atlasTex = ids[0]
        uploadAtlas()
        glGenTextures(1, ids, 0); ridgeTex = ids[0]; ridgeStamp = -1
        glBindTexture(GL_TEXTURE_2D, ridgeTex); glTexImage2D(GL_TEXTURE_2D, 0, GL_R16F, com.spyderrex.sigilwild.game.Skyline.N, 1, 0, GL_RED, GL_FLOAT, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glGenTextures(1, ids, 0); noiseTex = ids[0]
        run { val n = 128; val bytes = Atlas.noise(n); val bb = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()); bb.put(bytes); bb.flip(); glPixelStorei(GL_UNPACK_ALIGNMENT, 1)
            glBindTexture(GL_TEXTURE_2D, noiseTex); glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, n, n, 0, GL_RED, GL_UNSIGNED_BYTE, bb); glGenerateMipmap(GL_TEXTURE_2D)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_NEAREST); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT); glPixelStorei(GL_UNPACK_ALIGNMENT, 4) }
        // shared quad index buffer
        val ib = ByteBuffer.allocateDirect(MAXQ * 6 * 2).order(ByteOrder.nativeOrder())
        for (q in 0 until MAXQ) { val b = q * 4; for (k in intArrayOf(0, 1, 2, 0, 2, 3)) ib.putShort((b + k).toShort()) }
        ib.flip()
        indexBuf = buf(); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuf); glBufferData(GL_ELEMENT_ARRAY_BUFFER, ib.capacity(), ib, GL_STATIC_DRAW)
        // unit cube with normals (36 verts)
        val cube = FloatList()
        val faces = arrayOf(
            floatArrayOf(1f, 0f, 0f), floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, -1f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f))
        for (n in faces) {
            val (u, v) = if (n[0] != 0f) floatArrayOf(0f, 1f, 0f) to floatArrayOf(0f, 0f, 1f) else if (n[1] != 0f) floatArrayOf(1f, 0f, 0f) to floatArrayOf(0f, 0f, 1f) else floatArrayOf(1f, 0f, 0f) to floatArrayOf(0f, 1f, 0f)
            val corners = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to -1f, 1f to 1f, -1f to 1f)
            for ((a, b) in corners) {
                for (k in 0 until 3) cube.add(n[k] + u[k] * a + v[k] * b)
                // normals lean toward the corner: boxes shade like rounded pebbles instead of flat crates
                val cx = n[0] + u[0] * a + v[0] * b; val cy = n[1] + u[1] * a + v[1] * b; val cz = n[2] + u[2] * a + v[2] * b
                val rx = n[0] * 0.75f + cx * 0.35f; val ry = n[1] * 0.75f + cy * 0.35f; val rz = n[2] * 0.75f + cz * 0.35f
                val rl = kotlin.math.sqrt(rx * rx + ry * ry + rz * rz)
                cube.add(rx / rl); cube.add(ry / rl); cube.add(rz / rl)
            }
        }
        cubeVbo = buf(); upload(cubeVbo, cube.a, cube.n)
        quadVbo = buf(); upload(quadVbo, floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f), 12)
        fsVbo = quadVbo
        val L = floatArrayOf(0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 0f,
            0f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 1f, 0f,
            0f, 0f, 0f, 0f, 1f, 0f, 1f, 0f, 0f, 1f, 1f, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 0f, 0f, 1f, 0f, 1f, 1f)
        lineVbo = buf(); upload(lineVbo, L, L.size)
        instVbo = buf(); partVbo = buf(); shadeVbo = buf(); markVbo = buf()
        rainIds = buf(); upload(rainIds, FloatArray(18) { it.toFloat() }, 18); rainVbo = buf(); rainStamp = -1
        last = System.nanoTime()
    }

    private fun buf(): Int { val b = IntArray(1); glGenBuffers(1, b, 0); return b[0] }
    private fun upload(b: Int, a: FloatArray, n: Int, usage: Int = GL_STATIC_DRAW) {
        if (fscratch.capacity() < n) fscratch = ByteBuffer.allocateDirect(n * 8).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fscratch.clear(); fscratch.put(a, 0, n); fscratch.flip()
        glBindBuffer(GL_ARRAY_BUFFER, b); glBufferData(GL_ARRAY_BUFFER, max(4, n * 4), if (n > 0) fscratch else null, usage)
    }
    private fun uploadBytes(b: Int, a: ByteArray) {
        if (scratch.capacity() < a.size) scratch = ByteBuffer.allocateDirect(a.size * 2).order(ByteOrder.nativeOrder())
        scratch.clear(); scratch.put(a); scratch.flip()
        glBindBuffer(GL_ARRAY_BUFFER, b); glBufferData(GL_ARRAY_BUFFER, max(4, a.size), if (a.isNotEmpty()) scratch else null, GL_STATIC_DRAW)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { vw = max(1, width); vh = max(1, height); fbW = 0 }

    private fun ensureFbo() {
        val w = max(1, (vw * scale).toInt()); val h = max(1, (vh * scale).toInt())
        if (w == fbW && h == fbH && fbo != 0) return
        if (fbo != 0) { glDeleteFramebuffers(1, intArrayOf(fbo), 0); glDeleteTextures(1, intArrayOf(fboTex), 0); glDeleteRenderbuffers(1, intArrayOf(fboDepth), 0) }
        val ids = IntArray(1)
        glGenTextures(1, ids, 0); fboTex = ids[0]
        glBindTexture(GL_TEXTURE_2D, fboTex)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glGenRenderbuffers(1, ids, 0); fboDepth = ids[0]
        glBindRenderbuffer(GL_RENDERBUFFER, fboDepth); glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT16, w, h)
        glGenFramebuffers(1, ids, 0); fbo = ids[0]
        glBindFramebuffer(GL_FRAMEBUFFER, fbo)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, fboTex, 0)
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, fboDepth)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        fbW = w; fbH = h
    }
    /** Two very small pictures, for the glow to be made in. */
    private fun ensureGlow() {
        val w = max(1, fbW / 4); val h = max(1, fbH / 4); if (w == glowW && h == glowH && glowTex[0] != 0) return
        if (glowTex[0] != 0) { glDeleteFramebuffers(2, glowFbo, 0); glDeleteTextures(2, glowTex, 0) }
        glGenTextures(2, glowTex, 0); glGenFramebuffers(2, glowFbo, 0)
        for (k in 0..1) { glBindTexture(GL_TEXTURE_2D, glowTex[k]); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
            glBindFramebuffer(GL_FRAMEBUFFER, glowFbo[k]); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, glowTex[k], 0) }
        glowW = w; glowH = h
    }

    private var atlasPx: IntArray? = null
    private fun uploadAtlas() {
        val base = atlasPx ?: Atlas.build().also { atlasPx = it }
        val soft = settings.soft
        val side = if (soft) Atlas.TILE * 2 else Atlas.TILE; val all = Atlas.layers(if (soft) Atlas.painted(base) else base, side)
        glBindTexture(GL_TEXTURE_2D_ARRAY, atlasTex); var s = side
        for ((level, px) in all.withIndex()) { val bb = ByteBuffer.allocateDirect(px.size * 4).order(ByteOrder.nativeOrder()); val row = IntArray(px.size) { k -> val c = px[k]; (c and 0xFF00FF00.toInt()) or ((c shr 16) and 255) or ((c and 255) shl 16) }; bb.asIntBuffer().put(row)
            glTexImage3D(GL_TEXTURE_2D_ARRAY, level, GL_RGBA8, s, s, Atlas.COLS * Atlas.ROWS, 0, GL_RGBA, GL_UNSIGNED_BYTE, bb); s = max(1, s / 2) }
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MAX_LEVEL, all.size - 1)
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MIN_FILTER, if (soft) GL_LINEAR_MIPMAP_NEAREST else GL_NEAREST_MIPMAP_NEAREST); glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MAG_FILTER, if (soft) GL_LINEAR else GL_NEAREST)
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        settings.atlasDirty = false
    }

    override fun onDrawFrame(gl: GL10?) {
        if (settings.atlasDirty && atlasTex != 0) uploadAtlas()
<<<<<<< HEAD
        try { frame() } catch (e: Throwable) {
            if (settings.errors < 4 || settings.errors % 20 == 0) android.util.Log.e("SigilTest", "ERR " + android.util.Log.getStackTraceString(e)); com.spyderrex.sigilwild.ui.CrashLog.nonFatal("render", e); settings.errors++
=======
        try { frame(); Pace.whole = Pace.whole * 0.95f + (System.nanoTime() - last) / 1e6f * 0.05f; Pace.frameAt = 0L } catch (e: Throwable) {
            Pace.frameAt = 0L
            com.spyderrex.sigilwild.ui.CrashLog.nonFatal("render", e); settings.errors++
>>>>>>> v30
            try { glBindFramebuffer(GL_FRAMEBUFFER, 0); glDepthMask(true); glDisable(GL_BLEND) } catch (_: Throwable) {}
        }
    }

    private var bad = 0; private var fine = 0f; private var patience = 60f; private var settle = 6f
    /** Watches how it's going, and asks more or less of the phone. A level that turned out to be too much isn't tried again for a good while. */
    private fun adapt(dt: Float, g: Game, busy: Float) {
        val l = settings.level
        if (settings.perf == Level.OWN && settings.quality != 0) { scale = if (settings.quality == 1) 0.5f else 0.9f; settings.scaleNow = scale; glowing = settings.quality == 2; return }
        glowing = l.glow; if (settings.perf != Level.OWN) scale = scale.coerceIn(l.lo, l.hi) else scale = scale.coerceIn(0.4f, 0.9f)
        settings.scaleNow = scale
        if (g.paused || !g.started || firstLoad < 40) { perfT = 0f; perfN = 0; settle = 5f; return }
        if (settle > 0f) { settle -= dt; perfT = 0f; perfN = 0; return }
        perfT += dt; perfN++; work += busy; if (perfT < 3f) return
        val fps = perfN / perfT; val spent = work / perfN; perfT = 0f; perfN = 0; work = 0f
        val lo = if (settings.perf == Level.OWN) 0.4f else l.lo; val hi = if (settings.perf == Level.OWN) 0.9f else l.hi
        if (fps < min(l.cap * 0.75f, 28f)) { fine = 0f; if (++bad < 2) return; bad = 0
            if (scale > lo + 0.02f) scale = max(lo, scale - 0.08f) else if (settings.perf == Level.AUTO && settings.at > 0) { settings.at--; patience = min(1200f, patience * 2.5f); settle = 6f; scale = settings.level.hi } }
        else { bad = 0; if (fps > l.cap * 0.93f || fps > 56f) fine += 3f else fine = max(0f, fine - 1f)
            if (fine >= 15f && scale < hi - 0.02f && spent < 0.5f / l.cap) { scale = min(hi, scale + 0.05f); fine = 0f }
            else if (fine >= patience && settings.perf == Level.AUTO && settings.at < Level.ALL.size - 2 && spent < 0.3f / l.cap) { settings.at++; fine = 0f; settle = 6f; scale = settings.level.lo } }
        settings.scaleNow = scale
    }
    private var work = 0f

    private fun frame() {
        // no more pictures than are wanted: the rest of the time the phone can cool down
        run { val g0 = holder(); val cap = if (g0 == null || g0.paused || g0.held) 20 else if (settings.perf == Level.OWN) 60 else settings.level.cap; val left = 1_000_000_000L / cap - 1_500_000L - (System.nanoTime() - last); if (left in 1_000_000L..60_000_000L) try { Thread.sleep(left / 1_000_000L, (left % 1_000_000L).toInt()) } catch (_: InterruptedException) {} }
        val now = System.nanoTime(); val dt = min(0.1f, (now - last) / 1e9f); Pace.gap = Pace.gap * 0.95f + (now - last) / 1e6f * 0.05f; Pace.frame(now - last, settings) { holder()?.let { g -> "land ${chunks.size}, ${g.mobs.size} about" + (if (g.paused) ", menu open" else "") + (if (g.underground) ", underground" else "") } ?: "title" }; Pace.frameAt = now; last = now
        fpsT += dt; fpsN++; if (fpsT > 1f) { settings.fps = fpsN / fpsT; fpsT = 0f; fpsN = 0 }
        if (failed) { glClearColor(0.3f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT); return }
        val g = holder()
        if (g !== lastGame) { for (c in chunks.values) free(c); chunks.clear(); lastGame = g; firstLoad = 0 }
        if (g == null) { glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, vw, vh); glClearColor(0.03f, 0.035f, 0.05f, 1f); glClear(GL_COLOR_BUFFER_BIT); return }
        if (settings.perf != Level.OWN) settings.radius = settings.level.radius
        g.world.radius = settings.radius; g.world.hands = if (settings.perf == Level.OWN) 3 else settings.level.hands
        g.update(dt); Pace.update = Pace.update * 0.95f + (System.nanoTime() - now) / 1e6f * 0.05f
        litely = settings.perf != Level.OWN && settings.level.lite
        if (litely && plainer == null && !plainBad) try { val x = "#define LITE\n"; plainer = arrayOf(Prog(Shaders.CHUNK_VS, Shaders.CHUNK_FS, x), Prog(Shaders.CHUNK_VS, Shaders.SOLID_FS, x), Prog(Shaders.CHUNK_VS, Shaders.WATER_FS, x)) } catch (e: Exception) { plainBad = true; com.spyderrex.sigilwild.ui.CrashLog.nonFatal("plain", e) }
        (if (litely) plainer ?: full else full)?.let { chunkP = it[0]; solidP = it[1]; waterP = it[2] }
        if (g.held) { glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, vw, vh); glClearColor(0.03f, 0.035f, 0.05f, 1f); glClear(GL_COLOR_BUFFER_BIT); return }
        // stepping onto another world: the old one's land goes, all at once
        val w0 = g.world; if (w0 !== lastWorld) { for (c in chunks.values) free(c); chunks.clear(); lastWorld = w0; firstLoad = 0; w0.radius = settings.radius }
        adapt(dt, g, Pace.whole / 1000f)
        ensureFbo()
        if (g.space.active) { spaceFrame(g, now, dt); return }
        // ---- upload finished meshes (a few per frame to avoid hitches)
        // (once you're up and about, only a little is handed over each frame, so new land never costs you a step)
        var uploads = 0; var bytes = 0
        while (uploads < 6 && (firstLoad < 60 || bytes < 180_000)) {
            val m = g.world.meshOut.poll() ?: break; if (!g.world.loaded(m.key)) continue
            val gc = chunks.getOrPut(m.key) { GpuChunk(m.key) }
            if (gc.vbo == 0) { gc.vbo = buf(); gc.tvbo = buf() }
            uploadBytes(gc.vbo, m.opaque); gc.quads = m.opaqueQuads; gc.solid = m.solidQuads; gc.lit = m.litQuads; gc.darkFrom = m.darkFrom
            uploadBytes(gc.tvbo, m.trans); gc.tquads = m.transQuads
            uploads++; bytes += m.opaque.size + m.trans.size; firstLoad++
        }
        while (true) { val k = g.world.unloaded.poll() ?: break; chunks.remove(k)?.let { free(it) } }

        // ---- camera
        val aspect = vw.toFloat() / vh
        val fovy = (settings.fov * PI / 180f).toFloat() / aspect.coerceAtLeast(1f) * 1.25f
        val proj = perspective(fovy.coerceIn(0.7f, 1.3f), aspect, 0.08f, settings.radius * 16f + 24f + g.camBack)
        val cp = g.camPos; val cd = g.camDir
        val view = lookAt(cp[0], cp[1], cp[2], cp[0] + cd[0], cp[1] + cd[1], cp[2] + cd[2])
        mul(proj, view, vp)
        invert(vp, invVp)
        System.arraycopy(invVp, 0, g.invVP, 0, 16)
        // the sky turns with you but never comes nearer: directions only
        mul(perspective(fovy.coerceIn(0.7f, 1.3f), aspect, 0.5f, 50f), lookAt(0f, 0f, 0f, cd[0], cd[1], cd[2]), dirVp); invert(dirVp, dirInv)
        // floating numbers: project them for the UI to draw
        run {
            val out = ArrayList<com.spyderrex.sigilwild.game.PopScreen>()
            for (pp in g.pops) {
                val cx = vp[0] * pp.x + vp[4] * pp.y + vp[8] * pp.z + vp[12]
                val cy = vp[1] * pp.x + vp[5] * pp.y + vp[9] * pp.z + vp[13]
                val cw = vp[3] * pp.x + vp[7] * pp.y + vp[11] * pp.z + vp[15]
                if (cw <= 0.1f) continue
                out.add(com.spyderrex.sigilwild.game.PopScreen(0.5f + cx / cw * 0.5f, 0.5f - cy / cw * 0.5f, pp.text, pp.color, (1f - pp.t / 1.1f).coerceIn(0f, 1f)))
            }
            g.popScreen = out
            // the ghostly signs over things and people
            val so = ArrayList<com.spyderrex.sigilwild.game.SignScreen>()
            fun sign(x: Float, y: Float, z: Float, text: String, color: Int, a: Float, plaque: Boolean) {
                val cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12]; val cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13]; val cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15]
                if (cw <= 0.3f) return
                val fx = 0.5f + cx / cw * 0.5f; val fy = 0.5f - cy / cw * 0.5f
                if (fx < -0.1f || fx > 1.1f || fy < -0.1f || fy > 1.1f) return
                so.add(com.spyderrex.sigilwild.game.SignScreen(fx, fy, text, color, a, (9f / cw).coerceIn(0.78f, 1.1f), plaque))
            }
            for (s in g.signs.list) if (s.a > 0.03f) sign(s.x, s.y, s.z, s.text, s.color, s.a, true)
            for (m in g.signs.people()) if (g.townlife.speech.none { it.who === m }) sign(m.x, m.y + m.height + 0.3f, m.z, g.signs.personName(m), 0xFFB8E8B0.toInt(), 0.8f * (1f - ((m.distTo(g.player) - 6f) / 3f).coerceIn(0f, 1f)), false)
            for (s in g.townlife.speech) if (s.who.perch != com.spyderrex.sigilwild.game.Riders.INSIDE && !g.signs.apart(s.who.x, s.who.y, s.who.z)) sign(s.who.x, s.who.y + (if (s.who.rest == 2) 1.75f else 2.25f), s.who.z, s.text, 0xFFFFF0D0.toInt(), s.a, false)
            g.tutor.card?.takeIf { g.tutor.on && it.praise == null }?.view?.let { v -> val at = v.at; if (at != null && v.label != null) sign(at[0], at[1] + 0.55f, at[2], "▼ ${v.label}", 0xFFFFD27A.toInt(), 1f, true) }
            for (n in g.wild.notes()) if (!g.signs.apart(n.x, n.y - 1f, n.z)) sign(n.x, n.y, n.z, n.text, n.color, n.a, false)
            g.signScreen = so
        }
        val dl = g.daylight
        val hv = g.worlds.planet?.let { com.spyderrex.sigilwild.game.Heavens(g, it) }
        val sunA = (g.time * 2 * PI).toFloat()
        val sunX = hv?.sun?.get(0) ?: cos(sunA); val sunY = hv?.sun?.get(1) ?: sin(sunA); val sunZ = hv?.sun?.get(2) ?: 0.25f
        val sl = sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ)
        val dusk = (1f - kotlin.math.abs(sunY) * 3f).coerceIn(0f, 1f) * (if (sunY > -0.2f) 1f else 0f)
        var zen = mix3(floatArrayOf(0.02f, 0.025f, 0.06f), floatArrayOf(0.28f, 0.5f, 0.86f), dl)
        var hor = mix3(floatArrayOf(0.05f, 0.06f, 0.1f), floatArrayOf(0.66f, 0.78f, 0.92f), dl)
        hor = mix3(hor, floatArrayOf(0.95f, 0.55f, 0.35f), dusk * 0.6f)
        // weather grays the sky
        val wa = g.weatherAmt
        if (wa > 0f) {
            val gray = if (g.weather == com.spyderrex.sigilwild.game.Weather.SNOW || g.weather == com.spyderrex.sigilwild.game.Weather.FOG) floatArrayOf(0.62f, 0.64f, 0.68f) else floatArrayOf(0.36f, 0.38f, 0.42f)
            val gd = mix3(floatArrayOf(0.03f, 0.03f, 0.04f), gray, dl)
            val k = wa * (if (g.weather == com.spyderrex.sigilwild.game.Weather.STORM) 0.9f else 0.7f)
            zen = mix3(zen, gd, k); hor = mix3(hor, gd, k)
        }
        if (hv != null) { zen = hv.zen; hor = hv.hor }
        // is there any sky to see from here, and what's the land doing in front of it?
        val tun = g.rail.tunnel; val tanY = kotlin.math.tan(fovy.coerceIn(0.7f, 1.3f) / 2f); g.skyline.look(dt, cp, cd, tanY * aspect, tanY)
        g.skyline.step(dt, cp) { ridgeMask.fill(0L); for (c in chunks.values) { val z = c.cz and 63; ridgeMask[z] = ridgeMask[z] or (1L shl (c.cx and 63)) }; ridgeMask.copyOf() }
        val day = if (tun) 0f else g.skyline.light; val underground = tun || day < 0.5f
        // land a long way off goes the blue of the air between, a shade darker than the sky behind it
        val away = if (g.skyline.land) mix3(hor, zen, 0.26f).let { floatArrayOf(it[0] * 0.95f, it[1] * 0.96f, it[2] * 0.98f) } else hor
        val eyeWet = g.sea.eyeWet; val murk = g.sea.murk(dl); val fogCol = if (tun) floatArrayOf(0.015f, 0.02f, 0.035f) else if (eyeWet) murk else if (day < 1f) mix3(floatArrayOf(0.02f, 0.02f, 0.03f), away, day) else away
        var sunLight = mix3(floatArrayOf(0.21f, 0.25f, 0.40f), floatArrayOf(1.0f, 0.98f, 0.92f), dl).let { mix3(it, floatArrayOf(1f, 0.7f, 0.5f), dusk * 0.35f) }
        if (hv != null) sunLight = hv.sunLight
        if (wa > 0f) { val k = 1f - wa * (if (g.weather == com.spyderrex.sigilwild.game.Weather.STORM) 0.45f else 0.25f); sunLight = floatArrayOf(sunLight[0] * k, sunLight[1] * k, sunLight[2] * k * 1.03f) }
        if (g.flash > 0f) sunLight = mix3(sunLight, floatArrayOf(1.6f, 1.6f, 1.8f), g.flash.coerceIn(0f, 1f))
        val weatherFog = when (g.weather) { com.spyderrex.sigilwild.game.Weather.FOG -> 0.75f; com.spyderrex.sigilwild.game.Weather.STORM -> 0.5f; com.spyderrex.sigilwild.game.Weather.SNOW -> 0.45f; com.spyderrex.sigilwild.game.Weather.RAIN -> 0.3f; else -> 0f } * wa
        val fogEnd = if (tun) 62f else if (eyeWet) g.sea.sight + g.camBack * 0.6f else (settings.radius * 16f - 4f) * (1f - weatherFog) + g.camBack * 0.85f
        val fogStart = if (eyeWet) 1.5f + g.camBack * 0.6f else fogEnd * 0.55f + g.camBack * 0.3f

        // ---- dynamic lights (nearest four)
        var dn = 0
        fun light(x: Float, y: Float, z: Float, r: Float, cr: Float, cg: Float, cb: Float) {
            if (dn >= (if (litely) settings.level.lights else 4)) return
            dyn[dn * 4] = x; dyn[dn * 4 + 1] = y; dyn[dn * 4 + 2] = z; dyn[dn * 4 + 3] = r
            dynCol[dn * 4] = cr; dynCol[dn * 4 + 1] = cg; dynCol[dn * 4 + 2] = cb; dynCol[dn * 4 + 3] = 1f
            dn++
        }
        val p = g.player
        if (g.wispT > 0f) light(p.x, p.y + 2.1f, p.z, 11f, 1.0f, 0.92f, 0.7f)
        val held = g.hotbarItem()
        if (held == B.TORCH || held == B.LANTERN) light(p.x, p.y + 1.3f, p.z, 9f, 1.0f, 0.72f, 0.4f)
        // the thread in your chest: a soft glow of your own, so no maze is ever pitch black
        else if (g.indoors.k > 0.3f) light(p.x, p.y + 2f, p.z, 10f, 0.5f * g.indoors.k, 0.45f * g.indoors.k, 0.37f * g.indoors.k)
        else if (g.underground && g.wispT <= 0f) light(p.x, p.y + 1.4f, p.z, 9f, 0.62f, 0.55f, 0.46f)
        for (pr in g.projectiles) if (!pr.arrow) { if (pr.src == com.spyderrex.sigilwild.game.WClass.WAND) light(pr.x, pr.y, pr.z, 5f, 0.75f, 0.55f, 1f) else if (pr.flight != null) { val c = pr.color; light(pr.x, pr.y, pr.z, 6f, ((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f) } else light(pr.x, pr.y, pr.z, 6f, 1f, 0.55f, 0.2f) }
        for (d in g.drops) if (com.spyderrex.sigilwild.game.Gear.isGear(d.id) && com.spyderrex.sigilwild.game.Gear.rarity(d.meta) >= 3) { val c = com.spyderrex.sigilwild.game.Rarity.colors[com.spyderrex.sigilwild.game.Gear.rarity(d.meta)]; light(d.x, d.y + 0.6f, d.z, 4f, ((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f) }
        g.sea.lamps { x, y, z, r, cr, cg, cb -> light(x, y, z, r, cr, cg, cb) }
        g.caves.glow { x, y, z, r, cr, cg, cb -> light(x, y, z, r, cr, cg, cb) }
        for (gl in g.glows) light(gl.x, gl.y, gl.z, gl.radius * min(1f, gl.life), gl.r, gl.g, gl.b)

        // ---- render scene into the scaled buffer
        glBindFramebuffer(GL_FRAMEBUFFER, fbo)
        glViewport(0, 0, fbW, fbH)
        glClearColor(fogCol[0], fogCol[1], fogCol[2], 1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL); glDisable(GL_BLEND)
        glEnable(GL_CULL_FACE); glCullFace(GL_BACK); glFrontFace(GL_CCW)
        // which way the light comes from, how much sun there is, and what the air looks like toward it
        val sx = sunX / sl; val sy = sunY / sl; val sz = sunZ / sl; val up = sy > 0.02f || hv != null
        val kx = if (up) sx else -sx; val ky = max(0.12f, if (up) sy else -sy); val kz = if (up) sz else -sz; val kl = sqrt(kx * kx + ky * ky + kz * kz)
        val gloom = if (wa > 0f && hv == null) wa * (if (g.weather == com.spyderrex.sigilwild.game.Weather.STORM) 1f else 0.75f) else 0f
        val cover = if (hv != null) 0f else 0.40f + 0.08f * sin(g.day * 2.3f + g.time * 5f) + gloom * 0.42f
        val sunny = (if (hv != null) 0.6f else 0.18f + 0.82f * dl) * (1f - gloom * 0.75f); val shadows = if (hv != null || underground || g.sea.layer > 0) 0f else 0.24f * dl * (1f - gloom)
        val hz = if (hv != null || eyeWet) 0f else day * (0.3f + dl) * (1f - gloom * 0.8f) * (if (sy > -0.25f) 1f else 0f)
        val clock = now / 1e9f % 1000f
        val lifted = g.indoors.k > 0.02f      // somebody's roof is off
        fun lightUniforms(pr: Prog) {
            pr.v3("uKey", kx / kl, ky / kl, kz / kl); pr.v3("uSunAt", sx, sy, sz); pr.v3("uHaze", 1.0f * hz, 0.45f * hz, 0.25f * hz); pr.v3("uAir", sunny, shadows, clock)
            pr.f("uDaylight", dl); pr.v3("uSunLight", sunLight[0], sunLight[1], sunLight[2]); pr.v3("uFogCol", fogCol[0], fogCol[1], fogCol[2])
            pr.v2("uFog", fogStart, fogEnd); pr.v3("uCam", cp[0], cp[1], cp[2]); pr.i("uDynCount", dn); pr.v4a("uDyn", dyn, 4); pr.v4a("uDynCol", dynCol, 4)
            pr.f("uBright", settings.brightness); pr.f("uCutY", g.cutY); if (lifted) { val r = g.indoors; val e = com.spyderrex.sigilwild.game.Indoors.EAVE; pr.v4("uCutBox", r.x0 - e, r.z0 - e, r.x1 + e, r.z1 + e); pr.v4("uCutWay", r.ux, r.uz, r.drop, r.clear) } else { pr.v4("uCutBox", -1e9f, -1e9f, 1e9f, 1e9f); pr.v4("uCutWay", 0f, 0f, 0f, 0f) }; val sq = g.sea.water; pr.v4("uSea", sq[0], sq[1], sq[2] * (0.3f + dl), sq[3]); pr.v3("uSeaK", sq[4], sq[5], sq[6])
        }
        // chunks: plain ground first, then everything with holes in it
        val st = g.seasonTints; val pw = hv?.p
        fun ground(pr: Prog) {
            pr.use(); pr.m4("uViewProj", vp); lightUniforms(pr); pr.f("uTime", clock)
            pr.f("uWet", if (hv != null) 0f else g.rain.wet); pr.v3("uEye", cp[0], cp[1], cp[2]); pr.v4("uSee", p.x, p.y + 1.1f, p.z, g.seeRadius)
            pr.v3("uLeafTint", st[0], st[1], st[2]); pr.v3("uGrassTint", st[3], st[4], st[5]); pr.f("uSnow", st[6]); pr.f("uWarp", if (settings.soft && !litely) 1f else 0f)
            fun tint(n: String, c: FloatArray?) { if (c == null) pr.v3(n, 1f, 1f, 1f) else pr.v3(n, c[0], c[1], c[2]) }
            tint("uRockTint", pw?.rock); tint("uSoilTint", pw?.soil); tint("uWaterTint", pw?.water); tint("uLeafTint2", pw?.leaf); tint("uSeaTint", g.sea.flora); pr.i("uAtlas", 0)
        }
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D_ARRAY, atlasTex)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuf)
        glDisable(GL_CULL_FACE)   // cross plants are double sided; faces are already culled on the CPU
        val visible = ArrayList<GpuChunk>()
        if (!tun) for (c in chunks.values) if (inFrustum(c) && (!eyeWet || abs(c.cx * 16 + 8 - cp[0]) < fogEnd + 12f && abs(c.cz * 16 + 8 - cp[2]) < fogEnd + 12f)) visible.add(c)
        visible.sortBy { val dx = it.cx * 16 + 8 - cp[0]; val dz = it.cz * 16 + 8 - cp[2]; dx * dx + dz * dz }
        val whole = g.cutY < 1000f && !lifted      // with the top off the world, everything has to be asked whether it's there; with the roof off one house, only what's round it
        fun opened(c: GpuChunk) = lifted && c.cx * 16 <= g.indoors.x1 + 1 && c.cx * 16 + 16 >= g.indoors.x0 - 1 && c.cz * 16 <= g.indoors.z1 + 1 && c.cz * 16 + 16 >= g.indoors.z0 - 1
        // caves shut away under the ground are only drawn once you're down among them
        val below = underground || day < 0.99f || g.underground || whole || g.sea.layer > 0 || g.deep.active || cp[1] < g.world.surfaceY(floor(cp[0]).toInt(), floor(cp[2]).toInt()) - 0.5f
        if (!whole) { ground(solidP); for (c in visible) if (!opened(c)) { if (c.solid > 0) drawChunk(solidP, c, c.vbo, 0, c.solid); if (below && c.quads > c.darkFrom) drawChunk(solidP, c, c.vbo, c.darkFrom, c.quads) } }
        ground(chunkP); for (c in visible) { val all = whole || opened(c); val from = if (all) 0 else c.solid; val to = if (all) c.quads else if (below) c.darkFrom else c.lit; if (to > from) drawChunk(chunkP, c, c.vbo, from, to) }
        // near the join between one stretch of the deep and the next, the other one is drawn where it belongs, so the walls never stop
        beside.clear(); g.sea.beside?.let { b -> if (eyeWet && (if (b[2] > 0) cp[1] < fogEnd + 3f else cp[1] + fogEnd > Under.STEP - 1f)) { val ax = b[0] * 16f; val az = b[1] * 16f
            for (c in chunks.values) if (c.quads > 0 && abs(c.cx * 16 + 8 - ax - cp[0]) < fogEnd + 10f && abs(c.cz * 16 + 8 - az - cp[2]) < fogEnd + 10f) beside.add(c)
            if (beside.isNotEmpty()) { val sq = g.sea.water; chunkP.v4("uSea", sq[0], 1f, sq[2] * (0.3f + dl), sq[3]); for (c in beside) drawChunk(chunkP, c, c.vbo, 0, c.quads, -ax, -b[2].toFloat(), -az); chunkP.v4("uSea", sq[0], sq[1], sq[2] * (0.3f + dl), sq[3]) } } }
        // creatures and player
        run { val t = System.nanoTime(); Models.build(g, inst, cp[0], cp[2], if (settings.perf == Level.OWN) settings.radius * 16f else min(settings.level.far + g.camBack, settings.radius * 16f)); Pace.models = Pace.models * 0.95f + (System.nanoTime() - t) / 1e6f * 0.05f }
        if (inst.n > 0) {
            boxP.use(); boxP.m4("uViewProj", vp); lightUniforms(boxP); boxP.v3("uSunDir", sunX / sl, max(0.2f, sunY / sl), sunZ / sl)
            upload(instVbo, inst.a, inst.n, GL_STREAM_DRAW)
            glBindBuffer(GL_ARRAY_BUFFER, cubeVbo)
            fa(0, 3, 6, 0, 0); fa(1, 3, 6, 3, 0)
            glBindBuffer(GL_ARRAY_BUFFER, instVbo)
            fa(2, 4, 16, 0, 1); fa(3, 4, 16, 4, 1); fa(4, 4, 16, 8, 1); fa(5, 4, 16, 12, 1)
            glDrawArraysInstanced(GL_TRIANGLES, 0, 36, inst.n / 16)
            off(6)
        }
        // the sky goes in behind it all: nothing's painted that you couldn't see
        if (!tun && day > 0.01f && !eyeWet) {
            glDepthMask(false)
            // the far hills, as far as they're known: 0 up there means whatever's in the sky can be seen
            glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, ridgeTex)
            if (ridgeStamp != g.skyline.stamp) { ridgeStamp = g.skyline.stamp; ridgeBuf.clear(); ridgeBuf.put(g.skyline.ring); ridgeBuf.flip(); glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, com.spyderrex.sigilwild.game.Skyline.N, 1, GL_RED, GL_FLOAT, ridgeBuf) }
            fun rise(q: Prog) { q.i("uRidge", 1); q.v3("uRise", g.skyline.top, day, 0.004f); q.v3("uHaze", 1.0f * hz, 0.45f * hz, 0.25f * hz); q.v3("uLand", away[0], away[1], away[2]) }
            val bl = g.sea.below(dl); val blT = max(1f, cp[1] - g.sea.top) / fogEnd
            if (hv != null) { alienP.use(); rise(alienP); alienP.v4("uBelow", bl[0], bl[1], bl[2], bl[3]); alienP.f("uBelowT", blT); alienSky(hv, zen, hor, now) } else {
            skyP.use(); rise(skyP); skyP.m4("uInvVP", dirInv); skyP.v3("uZenith", zen[0], zen[1], zen[2]); skyP.v3("uHorizon", hor[0], hor[1], hor[2])
            skyP.v3("uSunDir", sunX / sl, sunY / sl, sunZ / sl); skyP.f("uDaylight", dl); skyP.f("uTime", now / 1e9f % 1000f)
            skyP.v4("uBelow", bl[0], bl[1], bl[2], bl[3]); skyP.f("uBelowT", blT); val by = g.rain.bowYaw; skyP.v4("uBow", cos(by) * 0.989f, -0.148f, sin(by) * 0.989f, g.rain.bow)
            glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, noiseTex); skyP.i("uNoise", 0); val wind = (g.day + g.time) * 1.7f; skyP.v4("uCloud", cover, gloom, wind % 32f, wind * 0.37f % 32f) }
            drawQuad(); glDepthMask(true); glActiveTexture(GL_TEXTURE0)
        }
        // what they stand on is a little darker for it
        shadeP?.let { sp -> com.spyderrex.sigilwild.game.Shades.build(g, shades, cp[0], cp[2]); if (shades.n > 0 && !tun) {
            sp.use(); sp.m4("uViewProj", vp); sp.f("uWarp", if (settings.soft && !litely) 1f else 0f)
            glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA); glDepthMask(false); glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(-3f, -3f)
            upload(shadeVbo, shades.a, shades.n, GL_STREAM_DRAW)
            glBindBuffer(GL_ARRAY_BUFFER, quadVbo); fa(0, 2, 2, 0, 0)
            glBindBuffer(GL_ARRAY_BUFFER, shadeVbo); fa(1, 4, 8, 0, 1); fa(2, 4, 8, 4, 1)
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, shades.n / 8); off(3)
            glDisable(GL_POLYGON_OFFSET_FILL); glDepthMask(true); glDisable(GL_BLEND) } }
        // danger, marked on the ground: plainly where you can see it, and faintly through whatever's in the way
        markP?.let { mp -> if (g.hazards.list.isNotEmpty()) { marks.clear(); com.spyderrex.sigilwild.game.Marks.build(g, marks); if (marks.n > 0) {
            mp.use(); mp.m4("uViewProj", vp); mp.f("uTime", clock); glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA); glDepthMask(false); glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(-6f, -6f)
            upload(markVbo, marks.a, marks.n, GL_STREAM_DRAW); glBindBuffer(GL_ARRAY_BUFFER, quadVbo); fa(0, 2, 2, 0, 0); glBindBuffer(GL_ARRAY_BUFFER, markVbo); fa(1, 4, 12, 0, 1); fa(2, 4, 12, 4, 1); fa(3, 4, 12, 8, 1)
            mp.f("uFaint", 1f); glDrawArraysInstanced(GL_TRIANGLES, 0, 6, marks.n / 12); glDepthFunc(GL_GREATER); mp.f("uFaint", 0.3f); glDrawArraysInstanced(GL_TRIANGLES, 0, 6, marks.n / 12); glDepthFunc(GL_LEQUAL); off(4)
            glDisable(GL_POLYGON_OFFSET_FILL); glDepthMask(true); glDisable(GL_BLEND) } } }
        // selection outline
        if (g.ray.hit && g.targetMob == null && !g.dead) {
            lineP.use(); lineP.m4("uViewProj", vp); lineP.v3("uOffset", g.ray.x.toFloat(), g.ray.y.toFloat(), g.ray.z.toFloat()); lineP.v3("uScale", 1f, 1f, 1f)
            lineP.v4("uColor", 0.05f, 0.05f, 0.06f, 1f)
            glBindBuffer(GL_ARRAY_BUFFER, lineVbo); fa(0, 3, 3, 0, 0)
            glLineWidth(2f); glDrawArrays(GL_LINES, 0, 24); off(1)
        }
        // where a held block will land, and a building's footprint while planning
        if (!g.dead && (g.ghostY > -999 || g.planMode != null)) {
            lineP.use(); lineP.m4("uViewProj", vp)
            glBindBuffer(GL_ARRAY_BUFFER, lineVbo); fa(0, 3, 3, 0, 0)
            val pm = g.planMode
            if (pm != null) {
                lineP.v3("uOffset", g.planX.toFloat(), g.planY.toFloat(), g.planZ.toFloat()); lineP.v3("uScale", pm.footW(g.planRot).toFloat(), pm.h.toFloat(), pm.footD(g.planRot).toFloat())
                if (g.planOk) lineP.v4("uColor", 0.45f, 1f, 0.45f, 1f) else lineP.v4("uColor", 1f, 0.4f, 0.35f, 1f)
                glLineWidth(3f); glDrawArrays(GL_LINES, 0, 24)
                lineP.v3("uScale", pm.footW(g.planRot).toFloat(), 0.05f, pm.footD(g.planRot).toFloat()); glDrawArrays(GL_LINES, 0, 24)
            } else {
                lineP.v3("uOffset", g.ghostX.toFloat(), g.ghostY.toFloat(), g.ghostZ.toFloat()); lineP.v3("uScale", 1f, 1f, 1f)
                lineP.v4("uColor", 1f, 0.92f, 0.55f, 1f)
                glLineWidth(2f); glDrawArrays(GL_LINES, 0, 24)
            }
            off(1)
        }
        // translucent: water, ice, seals (far to near)
        glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA); glDepthMask(false)
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D_ARRAY, atlasTex); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuf)
        ground(waterP); waterP.v3("uZen", zen[0], zen[1], zen[2]); waterP.v3("uHor", hor[0], hor[1], hor[2]); val gl0 = if (sy > -0.05f) (0.25f + dl) * (1f - gloom) else 0.22f; waterP.v3("uGlint", sunLight[0] * gl0, sunLight[1] * gl0 * 0.92f, sunLight[2] * gl0 * 0.8f)
        for (k in visible.indices.reversed()) { val c = visible[k]; if (c.tquads > 0) drawChunk(waterP, c, c.tvbo, 0, c.tquads) }
        g.sea.beside?.let { b -> for (c in beside) if (c.tquads > 0) drawChunk(waterP, c, c.tvbo, 0, c.tquads, -b[0] * 16f, -b[2].toFloat(), -b[1] * 16f) }
        // rain and snow: the columns are only sent again when you've moved on, the falling happens on the chip
        val rn = g.rain.count
        if (rn > 0 && !eyeWet) {
            if (rainStamp != g.rain.stamp) { rainStamp = g.rain.stamp; upload(rainVbo, g.rain.columns, rn * 4, GL_DYNAMIC_DRAW) }
            val snow = g.rain.snow; val lit = 0.3f + 0.7f * dl + g.flash.coerceIn(0f, 1f) * 0.5f
            rainP.use(); rainP.m4("uViewProj", vp); rainP.v3("uEye", cp[0], cp[1], cp[2]); rainP.v3("uRight", -sin(g.camYaw), 0f, cos(g.camYaw))
            rainP.f("uTime", now / 1e9f % 1000f); rainP.f("uSnow", if (snow) 1f else 0f); rainP.f("uSplash", 0f)
            if (snow) rainP.v4("uColor", 0.95f * lit, 0.97f * lit, 1f * lit, 0.9f) else rainP.v4("uColor", 0.68f * lit, 0.76f * lit, 0.88f * lit, 0.48f)
            glBindBuffer(GL_ARRAY_BUFFER, rainIds); fa(0, 1, 1, 0, 0)
            glBindBuffer(GL_ARRAY_BUFFER, rainVbo); fa(1, 4, 4, 0, 1)
            glDrawArraysInstanced(GL_TRIANGLES, 0, 18, rn)
            if (!snow) { rainP.f("uSplash", 1f); rainP.v4("uColor", 0.8f * lit, 0.87f * lit, 0.96f * lit, 0.5f); glDrawArraysInstanced(GL_TRIANGLES, 0, 6, rn) }
            off(2)
        }
        // particles: chips and dust first, then the lights, which add up
        parts.clear(); soft.clear(); val bright = if (g.underground) 0.9f else 0.9f - 0.42f * dl      // sunlight drowns small lights
        for (pt in g.particles) {
            val a = (pt.life / pt.maxLife).coerceIn(0f, 1f); val c = pt.color; val o = if (pt.glow) soft else parts
            o.add(pt.x); o.add(pt.y); o.add(pt.z); o.add(if (pt.glow) -pt.size * 1.7f * (0.5f + 0.5f * a) else pt.size * (0.5f + 0.5f * a))
            val lit = if (pt.glow) 1f else Models.lightAt(g, pt.x, pt.y, pt.z)
            o.add(((c shr 16) and 255) / 255f * lit); o.add(((c shr 8) and 255) / 255f * lit); o.add((c and 255) / 255f * lit); o.add(if (pt.glow) a * bright else 1f)
        }
        // a soft halo round every flame and lamp, once it's dark enough to need one
        val dim = if (g.underground) 0.85f else (1f - dl * 1.25f).coerceIn(0f, 1f)
        if (dim > 0.05f && !eyeWet) com.spyderrex.sigilwild.game.Marks.halos(g, soft, cp, dim, clock)
        for (pr in g.projectiles) if (!pr.arrow) { val c = pr.color.toInt(); soft.add(pr.x); soft.add(pr.y); soft.add(pr.z); soft.add(-0.75f); soft.add(((c shr 16) and 255) / 255f); soft.add(((c shr 8) and 255) / 255f); soft.add((c and 255) / 255f); soft.add(0.6f) }
        val plain = parts.n / 8; for (k in 0 until soft.n) parts.add(soft.a[k])
        if (parts.n > 0) {
            partP.use(); partP.m4("uViewProj", vp)
            val rx = -sin(g.camYaw); val rz = cos(g.camYaw)
            partP.v3("uRight", rx, 0f, rz)
            partP.v3("uUp", -cd[0] * cd[1] / max(0.01f, sqrt(cd[0] * cd[0] + cd[2] * cd[2])), sqrt(cd[0] * cd[0] + cd[2] * cd[2]), -cd[2] * cd[1] / max(0.01f, sqrt(cd[0] * cd[0] + cd[2] * cd[2])))
            upload(partVbo, parts.a, parts.n, GL_STREAM_DRAW)
            glBindBuffer(GL_ARRAY_BUFFER, quadVbo); fa(0, 2, 2, 0, 0)
            glBindBuffer(GL_ARRAY_BUFFER, partVbo); fa(1, 4, 8, 0, 1); fa(2, 4, 8, 4, 1)
            if (plain > 0) glDrawArraysInstanced(GL_TRIANGLES, 0, 6, plain)
            if (soft.n > 0) { fa(1, 4, 8, plain * 8, 1); fa(2, 4, 8, plain * 8 + 4, 1); glBlendFunc(GL_SRC_ALPHA, GL_ONE); glDrawArraysInstanced(GL_TRIANGLES, 0, 6, soft.n / 8); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA) }
            off(3)
        }
        glDepthMask(true); glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST)

        finish(g, dt)
    }

    private fun finish(g: Game, dt: Float) {
        // ---- upscale to the screen with vignette, hurt flash and underwater tint
        if (lastHp >= 0f && g.hp < lastHp - 0.5f || g.hurtFlashAsk) { hurtFlash = 0.6f; g.hurtFlashAsk = false }
        lastHp = g.hp
        hurtFlash = max(0f, hurtFlash - dt * 1.5f)
        glInvalidateFramebuffer(GL_FRAMEBUFFER, 1, intArrayOf(GL_DEPTH_ATTACHMENT), 0)      // how far away things were is nobody's business now: don't write it down
        // the glow: a quarter of the size, brightest parts only, softened once each way
        val glow = glowing && settings.quality != 1
        if (glow) { ensureGlow(); glDisable(GL_DEPTH_TEST); glDisable(GL_BLEND); glDisable(GL_CULL_FACE); glActiveTexture(GL_TEXTURE0); glViewport(0, 0, glowW, glowH)
            glBindFramebuffer(GL_FRAMEBUFFER, glowFbo[0]); glClear(GL_COLOR_BUFFER_BIT); brightP.use(); glBindTexture(GL_TEXTURE_2D, fboTex); brightP.i("uTex", 0); brightP.v2("uStep", 1f / fbW, 1f / fbH); drawQuad()
            blurP.use(); blurP.i("uTex", 0); glBindFramebuffer(GL_FRAMEBUFFER, glowFbo[1]); glClear(GL_COLOR_BUFFER_BIT); glBindTexture(GL_TEXTURE_2D, glowTex[0]); blurP.v2("uStep", 1.6f / glowW, 0f); drawQuad()
            glBindFramebuffer(GL_FRAMEBUFFER, glowFbo[0]); glClear(GL_COLOR_BUFFER_BIT); glBindTexture(GL_TEXTURE_2D, glowTex[1]); blurP.v2("uStep", 0f, 1.6f / glowH); drawQuad() }
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glViewport(0, 0, vw, vh)
        blitP.use(); blitP.f("uGlow", if (glow) 0.26f + 0.16f * (1f - g.daylight) else 0f); blitP.f("uRed", if (g.space.active) 0f else g.nights.red); if (glow) { glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, glowTex[0]); blitP.i("uGlowTex", 1) } else blitP.i("uGlowTex", 0)
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, fboTex); blitP.i("uTex", 0)
        blitP.f("uHurt", hurtFlash + (if (g.dead) 0.5f else 0f)); blitP.f("uWater", if (g.sea.eyeWet && !g.space.active) 0.22f else 0f); blitP.f("uSoft", if (settings.soft) 1f else 0f)
        drawQuad()
    }

    private fun alienSky(v: com.spyderrex.sigilwild.game.Heavens, zen: FloatArray, hor: FloatArray, now: Long) {
        val q = alienP; q.use(); q.m4("uInvVP", dirInv); q.v3("uZenith", zen[0], zen[1], zen[2]); q.v3("uHorizon", hor[0], hor[1], hor[2]); q.v3("uSunDir", v.sun[0], v.sun[1], v.sun[2]); q.v3("uSunCol", v.sunCol[0], v.sunCol[1], v.sunCol[2])
        q.f("uSunSize", v.sunSize); q.f("uTwin", v.twin); q.f("uStars", v.stars); q.f("uTime", now / 1e9f % 1000f)
        q.v4("uBig", v.big[0], v.big[1], v.big[2], v.big[3]); q.v3("uBigA", v.bigA[0], v.bigA[1], v.bigA[2]); q.v3("uBigB", v.bigB[0], v.bigB[1], v.bigB[2]); q.f("uBigRing", v.bigRing)
        q.v4("uMoon", v.moon[0], v.moon[1], v.moon[2], v.moon[3]); q.v4("uMoon2", v.moon2[0], v.moon2[1], v.moon2[2], v.moon2[3]); q.v3("uMoonCol", v.moonCol[0], v.moonCol[1], v.moonCol[2])
        q.v3("uRing", v.ring[0], v.ring[1], v.ring[2]); q.v4("uAurora", v.aurora[0], v.aurora[1], v.aurora[2], v.aurora[3])
    }

    /** Out between the worlds: the painted heavens first, then everything solid. */
    private fun spaceFrame(g: Game, now: Long, dt: Float) {
        val s = g.space; val aspect = vw.toFloat() / vh; val cp = g.camPos; val cd = g.camDir; val warp = if (s.warpT > 0f) min(1f, s.warpT) else 0f; val time = now / 1e9f % 1000f
        val fov = 0.98f + min(0.22f, s.speed / 2200f) + warp * 0.35f
        mul(perspective(fov, aspect, 1.2f, 7000f), lookAt(cp[0], cp[1], cp[2], cp[0] + cd[0], cp[1] + cd[1], cp[2] + cd[2]), vp)
        mul(perspective(fov, aspect, 0.5f, 50f), lookAt(0f, 0f, 0f, cd[0], cd[1], cd[2]), dirVp); invert(dirVp, dirInv)
        // names over what's out there, for the UI
        val out = ArrayList<com.spyderrex.sigilwild.game.SpaceLabel>()
        if (warp <= 0f) for (b in s.bodies) {
            val cx = vp[0] * b.x + vp[4] * b.y + vp[8] * b.z + vp[12]; val cy = vp[1] * b.x + vp[5] * b.y + vp[9] * b.z + vp[13]; val cw = vp[3] * b.x + vp[7] * b.y + vp[11] * b.z + vp[15]
            if (cw <= 2f || s.hidden(b.x, b.y, b.z) && b.kind > 1) continue
            val fx = 0.5f + cx / cw * 0.5f; val fy = 0.5f - cy / cw * 0.5f; if (fx < 0.02f || fx > 0.98f || fy < 0.03f || fy > 0.97f) continue
            val d = max(0f, sqrt((b.x - s.x) * (b.x - s.x) + (b.y - s.y) * (b.y - s.y) + (b.z - s.z) * (b.z - s.z)) - b.r)
            if (b.kind == com.spyderrex.sigilwild.game.Orb.ROCKS && b !== s.target && s.bodies.any { it.post?.kind == com.spyderrex.sigilwild.game.Berth.ROCKS }) continue
            out.add(com.spyderrex.sigilwild.game.SpaceLabel(fx, fy, b.tag, if (d >= 1000f) "${(d / 100f).toInt() / 10f}k" else "${d.toInt()}", s.colorOf(b), b, b === s.target))
        }
        s.labels = out
        g.signScreen = emptyList(); g.popScreen = emptyList()
        glBindFramebuffer(GL_FRAMEBUFFER, fbo); glViewport(0, 0, fbW, fbH); glClearColor(0f, 0f, 0f, 1f); glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glDisable(GL_BLEND); glDepthMask(false)
        val nb = s.sys.nebula
        if (nebTex == 0 || nebKey != s.sys.key) {
            if (nebTex == 0) { val ids = IntArray(1); glGenTextures(1, ids, 0); nebTex = ids[0] }
            val px = com.spyderrex.sigilwild.game.Nebula.paint(nb); val nw = com.spyderrex.sigilwild.game.Nebula.W; val nh = com.spyderrex.sigilwild.game.Nebula.H
            val bb = ByteBuffer.allocateDirect(px.size * 4).order(ByteOrder.nativeOrder()); for (c in px) { bb.put(((c shr 16) and 255).toByte()); bb.put(((c shr 8) and 255).toByte()); bb.put((c and 255).toByte()); bb.put(-1) }; bb.flip()
            glBindTexture(GL_TEXTURE_2D, nebTex); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, nw, nh, 0, GL_RGBA, GL_UNSIGNED_BYTE, bb)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE); nebKey = s.sys.key
        }
        spaceP.use(); glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, nebTex); spaceP.i("uSky", 0); spaceP.m4("uInvVP", dirInv); spaceP.v3("uNeb", nb[0], nb[1], nb[2]); spaceP.f("uTime", time); spaceP.f("uWarp", warp); drawQuad()
        if (warp <= 0f) {
            glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
            for (c in com.spyderrex.sigilwild.game.Card.all(s, cp)) {
                val q = when (c.type) { com.spyderrex.sigilwild.game.Card.WORLD -> worldP; com.spyderrex.sigilwild.game.Card.RING -> ringP; com.spyderrex.sigilwild.game.Card.SUN -> sunP; else -> holeP }
                q.use(); q.m4("uViewProj", vp); q.v3("uC", c.x, c.y, c.z); q.v3("uRight", c.right[0], c.right[1], c.right[2]); q.v3("uUp", c.up[0], c.up[1], c.up[2]); q.f("uHalf", c.half); q.f("uTime", time); q.v3("uCam", cp[0], cp[1], cp[2]); q.f("uR", c.r)
                q.v3("uA", c.a[0], c.a[1], c.a[2]); q.v3("uB", c.b[0], c.b[1], c.b[2]); q.v3("uAtm", c.atm[0], c.atm[1], c.atm[2]); if (c.type == com.spyderrex.sigilwild.game.Card.SUN) q.v3("uSunCol", c.a[0], c.a[1], c.a[2]) else q.v3("uSunCol", c.sun[0], c.sun[1], c.sun[2])
                q.f("uKind", c.kind); q.f("uSeed", c.seed); q.f("uSpin", c.spin); q.f("uLights", c.extra); q.f("uWide", c.extra); q.f("uBeam", c.extra)
                drawQuad()
            }
            glDisable(GL_BLEND)
        }
        // ships, stations, rocks, whales
        glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL); glDepthMask(true); glDisable(GL_CULL_FACE)
        com.spyderrex.sigilwild.game.Strange.space(s, inst, cp) { a, b, c -> s.hidden(a, b, c) }
        if (inst.n > 0) {
            val sx = -s.x; val sy = -s.y + 300f; val sz = -s.z; val l = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1f)
            boxP.use(); boxP.m4("uViewProj", vp); boxP.f("uDaylight", 1f); boxP.v3("uSunLight", 1f, 0.98f, 0.94f); boxP.v3("uFogCol", 0f, 0f, 0f); boxP.v2("uFog", 5000f, 6000f); boxP.v4("uCutBox", -1e9f, -1e9f, 1e9f, 1e9f); boxP.v3("uCam", cp[0], cp[1], cp[2]); boxP.i("uDynCount", 0); boxP.v4a("uDyn", dyn, 4); boxP.v4a("uDynCol", dynCol, 4); boxP.f("uBright", settings.brightness); boxP.f("uCutY", 1e6f); boxP.v3("uHaze", 0f, 0f, 0f); boxP.v3("uSunAt", 0f, 1f, 0f); boxP.v3("uAir", 1f, 0f, 0f)
            boxP.v3("uSunDir", sx / l, sy / l, sz / l)
            upload(instVbo, inst.a, inst.n, GL_STREAM_DRAW)
            glBindBuffer(GL_ARRAY_BUFFER, cubeVbo); fa(0, 3, 6, 0, 0); fa(1, 3, 6, 3, 0)
            glBindBuffer(GL_ARRAY_BUFFER, instVbo); fa(2, 4, 16, 0, 1); fa(3, 4, 16, 4, 1); fa(4, 4, 16, 8, 1); fa(5, 4, 16, 12, 1)
            glDrawArraysInstanced(GL_TRIANGLES, 0, 36, inst.n / 16); off(6)
        }
        parts.clear()
        for (pt in s.dust) { val a = (pt.life / pt.maxLife).coerceIn(0f, 1f); val c = pt.color; parts.add(pt.x); parts.add(pt.y); parts.add(pt.z); parts.add(-pt.size * 1.5f); parts.add(((c shr 16) and 255) / 255f); parts.add(((c shr 8) and 255) / 255f); parts.add((c and 255) / 255f); parts.add(a * 0.8f) }
        if (parts.n > 0) {
            glEnable(GL_BLEND); glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA); glDepthMask(false); glDisable(GL_CULL_FACE)
            partP.use(); partP.m4("uViewProj", vp); val h = max(0.01f, sqrt(cd[0] * cd[0] + cd[2] * cd[2])); partP.v3("uRight", -cd[2] / h, 0f, cd[0] / h); partP.v3("uUp", -cd[0] * cd[1] / h, h, -cd[2] * cd[1] / h)
            upload(partVbo, parts.a, parts.n, GL_STREAM_DRAW)
            glBindBuffer(GL_ARRAY_BUFFER, quadVbo); fa(0, 2, 2, 0, 0); glBindBuffer(GL_ARRAY_BUFFER, partVbo); fa(1, 4, 8, 0, 1); fa(2, 4, 8, 4, 1)
            glDrawArraysInstanced(GL_TRIANGLES, 0, 6, parts.n / 8); off(3)
        }
        glDepthMask(true); glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST)
        finish(g, dt)
    }

    private val beside = ArrayList<GpuChunk>()
    private fun drawChunk(pr: Prog, c: GpuChunk, vbo: Int, from: Int, quads: Int, ox: Float = 0f, oy: Float = 0f, oz: Float = 0f) {
        pr.v3("uChunk", c.cx * 16f + ox, oy, c.cz * 16f + oz)
        glBindBuffer(GL_ARRAY_BUFFER, vbo)
        glEnableVertexAttribArray(0); glEnableVertexAttribArray(1)
        var done = from
        while (done < quads) {
            val n = min(MAXQ, quads - done)
            val base = done * 4 * 12
            glVertexAttribIPointer(0, 4, GL_UNSIGNED_SHORT, 12, base)
            glVertexAttribIPointer(1, 4, GL_UNSIGNED_BYTE, 12, base + 8)
            glDrawElements(GL_TRIANGLES, n * 6, GL_UNSIGNED_SHORT, 0)
            done += n
        }
        glDisableVertexAttribArray(0); glDisableVertexAttribArray(1)
    }

    private fun fa(loc: Int, size: Int, stride: Int, off: Int, div: Int) {
        glEnableVertexAttribArray(loc); glVertexAttribPointer(loc, size, GL_FLOAT, false, stride * 4, off * 4); glVertexAttribDivisor(loc, div)
    }
    private fun off(n: Int) { for (i in 0 until n) { glVertexAttribDivisor(i, 0); glDisableVertexAttribArray(i) } }
    private fun drawQuad() { glBindBuffer(GL_ARRAY_BUFFER, quadVbo); fa(0, 2, 2, 0, 0); glDrawArrays(GL_TRIANGLES, 0, 6); off(1) }
    private fun free(c: GpuChunk) { if (c.vbo != 0) glDeleteBuffers(2, intArrayOf(c.vbo, c.tvbo), 0) }

    private fun inFrustum(c: GpuChunk): Boolean {
        val x0 = c.cx * 16f; val z0 = c.cz * 16f
        // test the 8 corners against each clip plane
        var allOut: Boolean
        for (plane in 0 until 6) {
            allOut = true
            for (k in 0 until 8) {
                val x = x0 + (if (k and 1 != 0) 16f else 0f); val y = if (k and 2 != 0) Chunk.H.toFloat() else 0f; val z = z0 + (if (k and 4 != 0) 16f else 0f)
                val cx = vp[0] * x + vp[4] * y + vp[8] * z + vp[12]
                val cy = vp[1] * x + vp[5] * y + vp[9] * z + vp[13]
                val cz = vp[2] * x + vp[6] * y + vp[10] * z + vp[14]
                val cw = vp[3] * x + vp[7] * y + vp[11] * z + vp[15]
                val inside = when (plane) { 0 -> cx >= -cw; 1 -> cx <= cw; 2 -> cy >= -cw; 3 -> cy <= cw; 4 -> cz >= -cw; else -> cz <= cw }
                if (inside) { allOut = false; break }
            }
            if (allOut) return false
        }
        return true
    }

    private fun mix3(a: FloatArray, b: FloatArray, t: Float) = floatArrayOf(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t)

    private fun perspective(fovy: Float, aspect: Float, n: Float, f: Float): FloatArray {
        val t = 1f / tan(fovy / 2); val m = FloatArray(16)
        m[0] = t / aspect; m[5] = t; m[10] = (f + n) / (n - f); m[11] = -1f; m[14] = 2 * f * n / (n - f); return m
    }
    private fun lookAt(ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float): FloatArray {
        var fx = cx - ex; var fy = cy - ey; var fz = cz - ez
        val fl = sqrt(fx * fx + fy * fy + fz * fz); fx /= fl; fy /= fl; fz /= fl
        var sx = fy * 0f - fz * 1f; var sy = fz * 0f - fx * 0f; var sz = fx * 1f - fy * 0f
        val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-5f); sx /= sl; sy /= sl; sz /= sl
        val ux = sy * fz - sz * fy; val uy = sz * fx - sx * fz; val uz = sx * fy - sy * fx
        val m = FloatArray(16)
        m[0] = sx; m[4] = sy; m[8] = sz
        m[1] = ux; m[5] = uy; m[9] = uz
        m[2] = -fx; m[6] = -fy; m[10] = -fz
        m[12] = -(sx * ex + sy * ey + sz * ez); m[13] = -(ux * ex + uy * ey + uz * ez); m[14] = fx * ex + fy * ey + fz * ez; m[15] = 1f
        return m
    }
    private fun mul(a: FloatArray, b: FloatArray, o: FloatArray) {
        for (c in 0 until 4) for (r in 0 until 4) { var s = 0f; for (k in 0 until 4) s += a[k * 4 + r] * b[c * 4 + k]; o[c * 4 + r] = s }
    }
    private fun invert(m: FloatArray, inv: FloatArray) { android.opengl.Matrix.invertM(inv, 0, m, 0) }
}
