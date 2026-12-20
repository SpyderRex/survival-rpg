package com.spyderrex.sigilwild.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spyderrex.sigilwild.engine.Atlas
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Hud
import com.spyderrex.sigilwild.game.ItemArt
import com.spyderrex.sigilwild.game.Save
import com.spyderrex.sigilwild.gl.RenderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

enum class Screen { TITLE, INTRO, PLAY }
enum class Menu { NONE, PACK, CRAFT, HERO, SPELLS, JOURNAL, MAP, SETTINGS, HELP }

class GameVM(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("sigilwild", Context.MODE_PRIVATE)
    private val saveFile = File(app.filesDir, "world1.sav")
    val settings = RenderSettings()

    @Volatile var game: Game? = null
        private set

    var screen by mutableStateOf(Screen.TITLE)
    var menu by mutableStateOf(Menu.NONE)
    var hud by mutableStateOf<Hud?>(null)
    var tick by mutableIntStateOf(0)
    var hasSave by mutableStateOf(saveFile.exists())
    var loading by mutableStateOf(false)
    var introPage by mutableIntStateOf(0)
    var chestOpen by mutableStateOf(false)
    var reading by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)
    var crashReport by mutableStateOf(CrashLog.read())
    var craftTab by mutableIntStateOf(0)
    var seenSkillUps by mutableIntStateOf(0)

    var radius by mutableIntStateOf(prefs.getInt("radius", 4))
    var quality by mutableIntStateOf(prefs.getInt("quality", 0))
    var brightness by mutableFloatStateOf(prefs.getFloat("bright", 1f))
    var lookSpeed by mutableFloatStateOf(prefs.getFloat("look", 1f))
    var firstPerson by mutableStateOf(prefs.getBoolean("fp", false))
    var camDist by mutableFloatStateOf(prefs.getFloat("camdist", 4.2f))

    val atlas: IntArray = Atlas.build()
    private val icons = HashMap<Int, ImageBitmap>()

    fun icon(id: Int): ImageBitmap = icons.getOrPut(id) {
        val px = ItemArt.icon(id, atlas)
        Bitmap.createBitmap(px, 16, 16, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    init {
        settings.radius = radius; settings.quality = quality; settings.brightness = brightness
        viewModelScope.launch {
            while (true) {
                delay(100)
                val g = game ?: continue
                hud = g.hud
                tick++
                if (g.openCraft) { g.openCraft = false; craftTab = 0; openMenu(Menu.CRAFT) }
                if (g.openChest != Long.MIN_VALUE && !chestOpen) { chestOpen = true; g.paused = true }
                g.reading?.let { reading = it; g.reading = null; g.paused = true }
                if (g.saveRequested) { g.saveRequested = false; save() }
            }
        }
    }

    private fun applyTo(g: Game) {
        g.lookSpeed = lookSpeed; g.firstPerson = firstPerson; g.camDist = camDist
    }

    // ---------------------------------------------------------------- title
    fun newGame() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            val g = withContext(Dispatchers.Default) { Game(Random.nextInt(1, Int.MAX_VALUE / 4)).also { it.newGame() } }
            game?.world?.shutdown()
            applyTo(g)
            game = g
            loading = false
            introPage = 0
            screen = Screen.INTRO
            g.paused = true
        }
    }

    fun continueGame() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            val g = withContext(Dispatchers.IO) { try { Save.read(saveFile) } catch (e: Exception) { CrashLog.nonFatal("load", e); null } }
            loading = false
            if (g == null) { toast = "That save could not be read."; return@launch }
            game?.world?.shutdown()
            applyTo(g)
            game = g
            screen = Screen.PLAY
            g.paused = false
        }
    }

    fun nextIntro(pages: Int) {
        if (introPage < pages - 1) introPage++ else { screen = Screen.PLAY; game?.let { it.introSeen = true; it.paused = false }; save() }
    }

    fun toTitle() {
        save()
        game?.world?.shutdown()
        game = null
        menu = Menu.NONE
        screen = Screen.TITLE
        hasSave = saveFile.exists()
    }

    fun save() {
        val g = game ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try { Save.write(g, saveFile); hasSave = true } catch (e: Exception) { CrashLog.nonFatal("save", e) }
        }
    }

    fun saveNow() {
        val g = game ?: return
        try { Save.write(g, saveFile); hasSave = true } catch (e: Exception) { CrashLog.nonFatal("save", e) }
    }

    // ---------------------------------------------------------------- menus
    fun openMenu(m: Menu) { menu = m; game?.paused = true }
    fun closeMenu() { menu = Menu.NONE; game?.paused = chestOpen || reading != null }
    fun closeChest() { chestOpen = false; game?.let { it.openChest = Long.MIN_VALUE; it.paused = menu != Menu.NONE || reading != null } }
    fun closeReading() { reading = null; game?.paused = menu != Menu.NONE || chestOpen }
    fun dismissCrash() { crashReport = null; CrashLog.clear() }

    fun post(a: (Game) -> Unit) { game?.post(a) }

    // ---------------------------------------------------------------- settings
    fun changeRadius(r: Int) { radius = r; settings.radius = r; prefs.edit().putInt("radius", r).apply() }
    fun changeQuality(q: Int) { quality = q; settings.quality = q; prefs.edit().putInt("quality", q).apply() }
    fun changeBrightness(b: Float) { brightness = b; settings.brightness = b; prefs.edit().putFloat("bright", b).apply() }
    fun changeLook(v: Float) { lookSpeed = v; game?.lookSpeed = v; prefs.edit().putFloat("look", v).apply() }
    fun changeFirstPerson(v: Boolean) { firstPerson = v; game?.firstPerson = v; prefs.edit().putBoolean("fp", v).apply() }
    fun changeCamDist(v: Float) { camDist = v; game?.camDist = v; prefs.edit().putFloat("camdist", v).apply() }

    override fun onCleared() { game?.world?.shutdown() }
}
