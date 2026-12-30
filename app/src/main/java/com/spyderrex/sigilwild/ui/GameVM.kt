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
import com.spyderrex.sigilwild.game.Sfx
import com.spyderrex.sigilwild.game.Hud
import com.spyderrex.sigilwild.game.ItemArt
import com.spyderrex.sigilwild.game.Save
import com.spyderrex.sigilwild.game.Slots
import com.spyderrex.sigilwild.gl.RenderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

enum class Screen { TITLE, CREATE, INTRO, PLAY }
enum class Menu { NONE, PACK, CRAFT, BUILD, HERO, SPELLS, JOURNAL, MAP, SETTINGS, HELP, SHOP, STARS, MUSIC, STORY }

class GameVM(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("sigilwild", Context.MODE_PRIVATE)
    private val dir: File = app.filesDir
    /** Which of your games was played last (or is being played now). */
    var slot by mutableIntStateOf(prefs.getInt("slot", 1).coerceIn(1, Slots.COUNT))
        private set
    /** Where the game being played keeps itself: each game knows its own place, whatever's chosen on the title page. */
    private val saveFile: File get() = game?.saveBase ?: Slots.file(dir, slot)
    private fun choose(n: Int) { slot = n.coerceIn(1, Slots.COUNT); prefs.edit().putInt("slot", slot).apply() }
    private fun anySave() = (1..Slots.COUNT).any { Slots.file(dir, it).exists() }
    private var writing: kotlinx.coroutines.Job? = null
    /** Goes up when a game has been written or thrown away, so that the title page looks again. */
    var slotsRead by mutableIntStateOf(0)
    fun slotInfo(n: Int) = Slots.look(dir, n)
    fun emptySlot(): Int = (1..Slots.COUNT).firstOrNull { !Slots.file(dir, it).exists() } ?: 0
    fun playSlot(n: Int) { if (loading) return; choose(n); continueGame() }
    /** A new game, in a place of its own. */
    fun startIn(n: Int) { if (loading || Slots.file(dir, n).exists()) return; choose(n); startCreate() }
    fun renameSlot(n: Int, name: String) { Slots.rename(Slots.file(dir, n), name); slotsRead++ }
    fun deleteSlot(n: Int, then: () -> Unit) { viewModelScope.launch { writing?.join(); withContext(Dispatchers.IO) { Slots.clear(dir, n) }; hasSave = anySave(); if (!Slots.file(dir, slot).exists()) (1..Slots.COUNT).firstOrNull { Slots.file(dir, it).exists() }?.let { choose(it) }; slotsRead++; then() } }
    val settings = RenderSettings()

    @Volatile var game: Game? = null
        private set

    var screen by mutableStateOf(Screen.TITLE)
    var menu by mutableStateOf(Menu.NONE)
    var hud by mutableStateOf<Hud?>(null)
    var tick by mutableIntStateOf(0)
    var hasSave by mutableStateOf(anySave())
    var loading by mutableStateOf(false)
    var introPage by mutableIntStateOf(0)
    /** What the title screen is showing: the front page, your games, or a new one. */
    var titlePage by mutableIntStateOf(0)
    var chestOpen by mutableStateOf(false)
    var reading by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)
    var crashReport by mutableStateOf(CrashLog.read())
    var craftTab by mutableIntStateOf(0)
    var dialog by mutableStateOf<com.spyderrex.sigilwild.game.Dialog?>(null)
    var craftStation by mutableIntStateOf(-1)
    var tipsOn by mutableStateOf(prefs.getBoolean("tips", true))
    var guideOn by mutableStateOf(prefs.getBoolean("guide", true))
    var tapToAct by mutableStateOf(prefs.getBoolean("taptoact", true))
    fun changeTapToAct(v: Boolean) { tapToAct = v; prefs.edit().putBoolean("taptoact", v).apply(); if (!v) game?.post { it.cancelAct() } }
    var showCross by mutableStateOf(prefs.getBoolean("cross", true))
    fun changeShowCross(v: Boolean) { showCross = v; prefs.edit().putBoolean("cross", v).apply() }
    fun changeGuide(v: Boolean) { guideOn = v; prefs.edit().putBoolean("guide", v).apply() }
    var newDifficulty by mutableIntStateOf(prefs.getInt("newdiff", 1))
    var musicVol by mutableFloatStateOf(prefs.getFloat("music", 0.55f))
    var sfxVol by mutableFloatStateOf(prefs.getFloat("sfx", 0.8f))
    /** Birds, wind, water, crowds, engines: the sounds of a place. */
    var bedVol by mutableFloatStateOf(prefs.getFloat("beds", 0.7f))
    /** Tunes that are left out of the game. */
    var skipTunes by mutableStateOf<Set<String>>(prefs.getStringSet("skiptunes", null)?.toSet() ?: emptySet())
    val audio = Audio(app)
    var seenSkillUps by mutableIntStateOf(0)

    var radius by mutableIntStateOf(prefs.getInt("radius", 4))
    var quality by mutableIntStateOf(prefs.getInt("quality", 0))
    /** How much to ask of the phone: -1 it finds out for itself, 0 to 4 the levels, 5 set by hand. */
    var perf by mutableIntStateOf(prefs.getInt("perf", com.spyderrex.sigilwild.gl.Level.AUTO))
    var perfAt by mutableIntStateOf(1)
    fun changePerf(p: Int) { perf = p; settings.perf = p; if (p == com.spyderrex.sigilwild.gl.Level.OWN) settings.radius = radius; prefs.edit().putInt("perf", p).apply() }
    private fun byHand() { if (perf != com.spyderrex.sigilwild.gl.Level.OWN) { radius = settings.level.radius; changePerf(com.spyderrex.sigilwild.gl.Level.OWN) } }
    fun paceReport(): String = com.spyderrex.sigilwild.gl.Pace.report(try { getApplication<Application>().packageManager.getPackageInfo(getApplication<Application>().packageName, 0).versionName ?: "?" } catch (_: Exception) { "?" }, (if (perf == -1) "automatic" else if (perf == 5) "set by hand" else "chosen") + ", " + (CrashLog.about?.let { try { it() } catch (_: Exception) { "" } } ?: ""))
    var softStyle by mutableStateOf(prefs.getBoolean("soft", true))
    var brightness by mutableFloatStateOf(prefs.getFloat("bright", 1f))
    var lookSpeed by mutableFloatStateOf(prefs.getFloat("look", 1f))
    var firstPerson by mutableStateOf(prefs.getBoolean("fp", false))
    var board by mutableStateOf<com.spyderrex.sigilwild.game.Board?>(null)
    var camDist by mutableFloatStateOf(prefs.getFloat("camdist", 4.2f))
    var camZoom by mutableFloatStateOf(prefs.getFloat("camzoom", 0f))

    val atlas: IntArray = Atlas.build()
    private val icons = HashMap<Int, ImageBitmap>()

    fun icon(id: Int): ImageBitmap = icons.getOrPut(id) {
        val px = ItemArt.icon(id, atlas)
        Bitmap.createBitmap(px, 16, 16, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    init {
        settings.perf = perf; settings.at = prefs.getInt("perfat", -1).let { if (it < 0) com.spyderrex.sigilwild.gl.Level.guess(app) else it }; perfAt = settings.at
        settings.radius = radius; settings.quality = quality; settings.brightness = brightness; settings.soft = softStyle; com.spyderrex.sigilwild.engine.Mesher.smooth = softStyle
        audio.musicVol = musicVol; audio.sfxVol = sfxVol; audio.bedVol = bedVol; audio.skipped = skipTunes
        CrashLog.about = { game?.let { "map ${it.chart.size}, ${it.buildings.size} buildings and ${it.towns.others.size} more towns, day ${it.day}" } ?: "at the title" }
        viewModelScope.launch {
            while (true) {
                delay(if (perf == com.spyderrex.sigilwild.gl.Level.OWN) 100L else settings.level.hud)
                if (settings.at != perfAt) { perfAt = settings.at; prefs.edit().putInt("perfat", perfAt).apply() }
                audio.game = if (screen == Screen.PLAY) game else null; game?.score?.left = skipTunes
                val g = game ?: continue
                hud = g.hud
                tick++
                if (g.openCraft) { g.openCraft = false; craftTab = 0; craftStation = g.craftStation; g.craftStation = -1; craftItemFocus = g.craftFocus; g.craftFocus = 0; openMenu(Menu.CRAFT) }
                val u = g.tutor; if (u.on) { u.taps = tapToAct
                    u.ui = if (screen != Screen.PLAY || reading != null) "READ" else if (board != null) "PUZZLE" else if (dialog != null) "DIALOG" else if (chestOpen) "CHEST" else if (menu != Menu.NONE) menu.name else "PLAY"
                    if (u.want != 0 && menu == Menu.CRAFT && craftItemFocus != u.want) { craftItemFocus = u.want; craftTab = 0 }; u.plan?.let { if (menu == Menu.BUILD && buildFocus != it) buildFocus = it } }
                if (g.wantStars) { g.wantStars = false; openMenu(Menu.STARS) }
                if (g.wantSpells) { g.wantSpells = false; spellTab = 0; openMenu(Menu.SPELLS) }
                if (g.openShop) { g.openShop = false; openMenu(Menu.SHOP) }
                if (g.openBuild) { g.openBuild = false; buildFocus = g.buildFocus; g.buildFocus = null; openMenu(Menu.BUILD) }
                g.tipsOn = tipsOn; g.plain = bare
                if (g.openChest != Long.MIN_VALUE && !chestOpen) { if (g.openBox() == null) g.openChest = Long.MIN_VALUE else { chestOpen = true; g.paused = true } }
                g.reading?.let { reading = it; g.remember(it, true); g.reading = null; g.paused = true }
                val d = g.dialog
                val bd = g.wits.board; if (bd !== board) { board = bd; g.paused = bd != null || g.dialog != null || menu != Menu.NONE || chestOpen || reading != null }
                if (d !== dialog) { dialog = d; g.paused = d != null || bd != null || menu != Menu.NONE || chestOpen || reading != null }
                // one thing after another worth remembering: they can share a page
                if (g.saveRequested && System.currentTimeMillis() - savedAt > (if (settings.level.lite) 60_000L else 25_000L)) { g.saveRequested = false; save() }
                if (tick % 20 == 0) mind(g)
            }
        }
    }

    /** Keeps an eye on how much of the phone's memory is spoken for, and lets go of whatever can be worked out again before there's any trouble. */
    private fun mind(g: Game) { val rt = Runtime.getRuntime(); val used = rt.totalMemory() - rt.freeMemory(); if (used < rt.maxMemory() * 8 / 10) return; val now = System.currentTimeMillis(); if (now - minded < 20_000L) return; minded = now
        viewModelScope.launch(Dispatchers.Default) { try { g.chart.tidy(5); g.world.gen.grottos.lighten(); com.spyderrex.sigilwild.engine.Sanctum.forget() } catch (_: Exception) {} } }
    private var minded = 0L

    private fun applyTo(g: Game) {
        g.lookSpeed = lookSpeed; g.firstPerson = firstPerson; g.camDist = camDist; g.camZoom = camZoom; g.delve.threadOn = threadOn; g.autoEat = autoEat; g.signs.on = signsOn; g.indoors.lifts = roofsOff
    }

    // ---------------------------------------------------------------- character
    var pendingHero = com.spyderrex.sigilwild.game.Hero()
    var createForExisting = false
    var craftItemFocus by mutableIntStateOf(0)
    var craftSearch by mutableStateOf("")
    var buildSearch by mutableStateOf("")
    /** How close in each map was when you last looked at it, and whether you'd turned to the plan of the town. */
    var mapZoom by mutableFloatStateOf(prefs.getFloat("mapzoom", 2.5f)); var cityZoom by mutableFloatStateOf(prefs.getFloat("cityzoom", 4.5f)); var caveZoom by mutableFloatStateOf(prefs.getFloat("cavezoom", 1.6f))
    fun keepZoom() { prefs.edit().putFloat("mapzoom", mapZoom).putFloat("cityzoom", cityZoom).putFloat("cavezoom", caveZoom).apply() }
    var cityMap by mutableStateOf(prefs.getBoolean("citymap", false)); /** A town you aren't in, whose plan you've asked for. */ var cityOf by mutableStateOf<com.spyderrex.sigilwild.game.CityMap.Ref?>(null)
    fun showCity(v: Boolean) { if (cityOf != null) { cityOf = null; if (v) { cityMap = true } } else cityMap = v; prefs.edit().putBoolean("citymap", cityMap).apply() }
    var roofsOff by mutableStateOf(prefs.getBoolean("roofs", true))
    fun changeRoofs(v: Boolean) { roofsOff = v; prefs.edit().putBoolean("roofs", v).apply(); game?.indoors?.lifts = v }
    var threadOn by mutableStateOf(prefs.getBoolean("thread", true))
    fun changeThread(v: Boolean) { threadOn = v; prefs.edit().putBoolean("thread", v).apply(); game?.delve?.threadOn = v }
    var autoEat by mutableStateOf(prefs.getBoolean("autoeat", true))
    fun changeAutoEat(v: Boolean) { autoEat = v; prefs.edit().putBoolean("autoeat", v).apply(); game?.autoEat = v }
    var signsOn by mutableStateOf(prefs.getBoolean("signs", true))
    fun changeSigns(v: Boolean) { signsOn = v; prefs.edit().putBoolean("signs", v).apply(); game?.signs?.on = v }
    /** Quick access: tucked away until you open it, unless you'd rather keep it on screen. */
    var quickPinned by mutableStateOf(prefs.getBoolean("quickpin", false))
    fun changeQuickPinned(v: Boolean) { quickPinned = v; prefs.edit().putBoolean("quickpin", v).apply(); quickOpen = v }
    var quickOpen by mutableStateOf(quickPinned)
    var buildFocus by mutableStateOf<com.spyderrex.sigilwild.game.Plan?>(null)
    var lookOnly = false
    fun startLookEdit() { val g = game ?: return; pendingHero = com.spyderrex.sigilwild.game.Hero().also { it.copyFrom(g.hero) }; createForExisting = true; lookOnly = true; menu = Menu.NONE; g.paused = true; screen = Screen.CREATE }
    fun startCreate() { pendingHero = com.spyderrex.sigilwild.game.Hero(); createForExisting = false; lookOnly = false; screen = Screen.CREATE }
    fun finishCreate() {
        if (createForExisting) {
            val h = pendingHero
            val only = lookOnly
            game?.let { g -> g.post { if (only) { val c = it.hero.calling; it.hero.copyFrom(h); it.hero.calling = c } else { it.hero.copyFrom(h); it.needsHero = false; it.hero.kit(it); it.say("You are ${h.name}, ${h.calling.title}.") } }; g.paused = false }
            lookOnly = false
            screen = Screen.PLAY
            save()
        } else newGame()
    }

    // ---------------------------------------------------------------- title
    fun newGame() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            val diff = newDifficulty
            val g = withContext(Dispatchers.Default) { Game(Random.nextInt(1, Int.MAX_VALUE / 4)).also { it.hero.copyFrom(pendingHero); it.difficulty = diff; it.applyDifficulty(); it.saveBase = Slots.file(dir, slot); it.newGame() } }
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
        loading = true; catching = "Finding your place..."
        viewModelScope.launch {
            if (!Slots.file(dir, slot).exists()) (1..Slots.COUNT).firstOrNull { Slots.file(dir, it).exists() }?.let { choose(it) }
            writing?.join(); val from = Slots.file(dir, slot)
            val g = withContext(Dispatchers.IO) { try { Save.read(from) { catching = it } } catch (e: Exception) { CrashLog.nonFatal("load", e); null } }
            if (g != null) { val n = com.spyderrex.sigilwild.game.Meanwhile.days(g.meanwhile.hours, g.meanwhile.pace); if (n > 0) { catching = gone(n); withContext(Dispatchers.Default) { catchUp(g, g.meanwhile.hours) } } }
            loading = false; catching = ""
            if (g == null) { toast = "That save could not be read."; return@launch }
            game?.world?.shutdown()
            applyTo(g)
            game = g
            if (g.needsHero) { pendingHero = com.spyderrex.sigilwild.game.Hero().also { it.copyFrom(g.hero) }; createForExisting = true; screen = Screen.CREATE; g.paused = true }
            else { screen = Screen.PLAY; g.paused = false }
        }
    }

    /** What's said over the dark while the days you missed go by. */
    var catching by mutableStateOf("")
    private fun gone(n: Int) = if (n == 1) "A day has gone by. Catching up with everybody..." else "$n days have gone by. Catching up with everybody..."
    private fun catchUp(g: Game, h: Float) { try { g.meanwhile.going = { k, n -> catching = if (n == 1) gone(1) else "$n days have gone by. Catching up with everybody...\n\nDay $k of $n" }; g.meanwhile.returned(h); g.meanwhile.trouble?.let { CrashLog.nonFatal("meanwhile", it); g.meanwhile.trouble = null } } catch (e: Exception) { CrashLog.nonFatal("meanwhile", e) } }
    private var leftAt = 0L
    /** The phone's been put down with the game still open. */
    fun putDown() { if (screen == Screen.PLAY) leftAt = System.currentTimeMillis() }
    /** And picked up again. Hours may have passed, and life has gone on. */
    fun pickedUp() {
        val t = leftAt; leftAt = 0L; val g = game ?: return; if (t == 0L || screen != Screen.PLAY || loading) return; val h = (System.currentTimeMillis() - t) / 3_600_000f; val n = com.spyderrex.sigilwild.game.Meanwhile.days(h, g.meanwhile.pace); if (n < 1) return
        loading = true; catching = gone(n)
        // the world stands still, and nobody draws it, while somebody else goes through the days
        g.post { q -> q.held = true; viewModelScope.launch { try { withContext(Dispatchers.Default) { catchUp(q, h) } } finally { q.held = false; loading = false; catching = ""; save() } } }
    }

    fun nextIntro(pages: Int) {
        if (introPage < pages - 1) introPage++ else { screen = Screen.PLAY; game?.let { it.introSeen = true; it.paused = false; it.worlds.forgetAll(); it.tutor.offer() }; save() }
    }

    fun toTitle() {
        save()
        game?.world?.shutdown()
        game = null
        menu = Menu.NONE; titlePage = 0
        screen = Screen.TITLE
        hasSave = anySave(); slotsRead++
    }

    private var savedAt = 0L
    fun save() {
        val g = game ?: return; if (g.held) return; savedAt = System.currentTimeMillis()
        val to = g.saveBase ?: Slots.file(dir, slot); val before = writing
        writing = viewModelScope.launch(Dispatchers.IO) {
            before?.join()
            try { Save.write(g, to); Slots.note(g, to); hasSave = true; if (game == null) slotsRead++ } catch (e: Exception) { CrashLog.nonFatal("save", e) }
        }
    }

    fun saveNow() {
        val g = game ?: return; if (g.held) return
        try { val to = g.saveBase ?: Slots.file(dir, slot); Save.write(g, to); Slots.note(g, to); hasSave = true } catch (e: Exception) { CrashLog.nonFatal("save", e) }
    }

    // ---------------------------------------------------------------- menus
    // a search never outlives the menu it was typed in
    fun openMenu(m: Menu) { craftSearch = ""; buildSearch = ""; storeSearch = ""; packTab = 0; storeShelf = 0; cityOf = null; menu = m; game?.paused = true
        audio.ui(when (m) { Menu.MAP, Menu.STARS -> Sfx.MAP; Menu.JOURNAL, Menu.HELP -> Sfx.PAGE; Menu.SPELLS -> Sfx.BOOK; else -> Sfx.MENU_OPEN }) }
    /** Which page of the Journal is open. */
    var journalTab by mutableIntStateOf(0)
    var spellTab by mutableIntStateOf(0); var spellPick by mutableStateOf<com.spyderrex.sigilwild.game.Sigil?>(null); var wheel by mutableStateOf(false)
    /** Your eight spells, in a ring. The world waits while it's open. */
    fun openWheel() { val g = game ?: return; if (menu != Menu.NONE || dialog != null) return; audio.ui(Sfx.MENU_OPEN); wheel = true; g.paused = true }
    fun closeWheel() { if (!wheel) return; wheel = false; game?.let { it.paused = menu != Menu.NONE || chestOpen || reading != null || dialog != null } }
    /** Nothing on the screen but the world, for taking a picture. A tap brings it all back. */
    var bare by mutableStateOf(false)
    /** Which of the small cards beside your stats is opened out to be read in full: "quest", "camp", "goal", or none. */
    var unfolded by mutableStateOf<String?>(null)
    /** Pack page: 0 what you carry, 1 what's in your chests; and what you're looking for there. */
    var packTab by mutableIntStateOf(0); var storeSearch by mutableStateOf(""); var storeShelf by mutableIntStateOf(0)
    fun openNeeds() { journalTab = 1; openMenu(Menu.JOURNAL) }
    fun closeMenu() { if (menu != Menu.NONE) audio.ui(Sfx.MENU_CLOSE); craftSearch = ""; buildSearch = ""; menu = Menu.NONE; game?.paused = chestOpen || reading != null || dialog != null }
    fun closeChest() { if (chestOpen) audio.ui(Sfx.CHEST_CLOSE); chestOpen = false; game?.let { it.openChest = Long.MIN_VALUE; it.paused = menu != Menu.NONE || reading != null || dialog != null } }
    fun closeDialog() { game?.let { it.dialog = null; it.paused = menu != Menu.NONE || chestOpen || reading != null }; dialog = null }
    /** Walks away from whatever is being asked: no answer given, nothing bought. A story with only one way on simply goes on. */
    fun leaveDialog() { val d = dialog ?: return; if (d.options.size == 1) chooseDialog(0) else if (!d.must) { audio.click(); post { g -> if (g.dialog === d) g.dialog = null; g.paused = g.dialog != null || menu != Menu.NONE || chestOpen || reading != null } } }
    fun chooseDialog(i: Int) { val d = dialog ?: return; val opt = d.options.getOrNull(i) ?: return; audio.click(); post { g -> g.deals.run { opt.second(g) }; g.paused = g.dialog != null || menu != Menu.NONE || chestOpen || reading != null } }
    fun changeTips(v: Boolean) { tipsOn = v; prefs.edit().putBoolean("tips", v).apply(); game?.tipsOn = v; if (!v) game?.tipNow = null }
    fun changeMusic(v: Float) { musicVol = v; audio.musicVol = v; prefs.edit().putFloat("music", v).apply() }
    fun changeSfx(v: Float) { sfxVol = v; audio.sfxVol = v; prefs.edit().putFloat("sfx", v).apply() }
    fun changeBeds(v: Float) { bedVol = v; audio.bedVol = v; prefs.edit().putFloat("beds", v).apply() }
    fun toggleTune(id: String) {
        val off = id !in skipTunes; skipTunes = if (off) skipTunes + id else skipTunes - id; audio.skipped = skipTunes; prefs.edit().putStringSet("skiptunes", skipTunes).apply()
        if (off && audio.playing == id && audio.listening == null) audio.skipNow()
    }
    fun changeNewDifficulty(d: Int) { newDifficulty = d; prefs.edit().putInt("newdiff", d).apply() }
    fun changeDifficulty(d: Int) { post { it.turnTo(d) } }
    fun closeReading() { reading = null; game?.paused = menu != Menu.NONE || chestOpen || dialog != null }
    fun dismissCrash() { crashReport = null; CrashLog.clear() }

    fun post(a: (Game) -> Unit) { game?.post(a) }

    // ---------------------------------------------------------------- settings
    fun changeRadius(r: Int) { byHand(); radius = r; settings.radius = r; prefs.edit().putInt("radius", r).apply() }
    fun changeSoft(v: Boolean) { softStyle = v; settings.soft = v; settings.atlasDirty = true; com.spyderrex.sigilwild.engine.Mesher.smooth = v; prefs.edit().putBoolean("soft", v).apply(); game?.world?.remeshAll() }
    fun changeQuality(q: Int) { byHand(); quality = q; settings.quality = q; prefs.edit().putInt("quality", q).apply() }
    fun changeBrightness(b: Float) { brightness = b; settings.brightness = b; prefs.edit().putFloat("bright", b).apply() }
    fun changeLook(v: Float) { lookSpeed = v; game?.lookSpeed = v; prefs.edit().putFloat("look", v).apply() }
    fun changeFirstPerson(v: Boolean) { firstPerson = v; game?.firstPerson = v; prefs.edit().putBoolean("fp", v).apply() }
    /** Pinching in pulls the camera back, up to a high overhead view; pinching out brings it close again. */
    fun pinchZoom(scale: Float) {
        if (scale <= 0f) return
        val z = (camZoom + (1f / scale - 1f) * 0.85f).coerceIn(0f, 1f)
        setZoom(if (z < 0.015f) 0f else z)
    }
    fun setZoom(z: Float) {
        val old = camZoom
        camZoom = z; game?.camZoom = z
        if ((old == 0f) != (z == 0f) || kotlin.math.abs(old - z) > 0.08f || z == 1f) prefs.edit().putFloat("camzoom", z).apply()
    }
    fun changeCamDist(v: Float) { camDist = v; game?.camDist = v; prefs.edit().putFloat("camdist", v).apply() }

    override fun onCleared() { game?.world?.shutdown(); audio.release() }
}
