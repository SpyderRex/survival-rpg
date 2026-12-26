package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Mood
import com.spyderrex.sigilwild.game.Tune
import com.spyderrex.sigilwild.game.Tunes
import kotlinx.coroutines.delay

/** The tune you're hearing, and a way on to another. */
@Composable
internal fun NowPlaying(vm: GameVM) {
    var id by remember { mutableStateOf(vm.audio.playing) }
    LaunchedEffect(Unit) { while (true) { id = vm.audio.playing; delay(300) } }
    val t = Tunes.of(id); @Suppress("UNUSED_VARIABLE") val fresh = vm.tick; val where = vm.game?.takeIf { it.score.theme != null && it.score.theme == id }?.score?.spotName
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (t == null) (if (vm.musicVol <= 0.01f) "The music is off." else "A quiet moment between tunes.") else "♪ ${t.title}", color = if (t == null) Dim else Gold, fontSize = 13.sp, maxLines = 1)
            if (t != null) Text(where ?: t.by, color = Dim, fontSize = 11.sp, maxLines = 1)
        }
        OutlinedButton(onClick = { vm.audio.click(); vm.audio.skipNow() }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(if (t == null) "Play one" else if (where != null) "Change it" else "Another", color = Bone, fontSize = 12.sp) }
    }
}

/** Every tune in the game: listen, leave out, and see who made it. */
@Composable
internal fun MusicMenu(vm: GameVM) {
    var tab by remember { mutableIntStateOf(0) }; var pick by remember { mutableStateOf<Pair<String, String>?>(null) }
    FullPanel("Music and sounds", onClose = { if (vm.game != null && vm.screen == Screen.PLAY) vm.openMenu(Menu.SETTINGS) else vm.closeMenu() }, head = {
        for ((i, n) in listOf("The music", "Who made it all").withIndex()) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, modifier = Modifier.clickable { vm.audio.click(); tab = i }.padding(horizontal = 10.dp, vertical = 8.dp))
        Spacer(Modifier.weight(1f))
    }) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.width(210.dp).verticalScroll(rememberScrollState())) {
                NowPlaying(vm)
                vm.game?.let { g ->
                    Text("YOUR WORLD'S THEMES", color = Gold, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    for ((k, n) in listOf("w:d" to "Day", "w:n" to "Night")) { val on = pick?.first == k; Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (on) Color(0x33E8C46A) else Color(0x14FFFFFF), RoundedCornerShape(6.dp)).clickable { vm.audio.click(); tab = 0; pick = if (on) null else k to "Your world's theme by ${n.lowercase()}" }.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Text("$n  ", color = Dim, fontSize = 12.sp); Text(Tunes.of(g.score.chosen(k))?.title ?: (if (k == "w:d") "Medieval: Exploration" else "Midnight Whispers"), color = Bone, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f)); Text(if (on) "Choosing" else "Change", color = Aether, fontSize = 11.sp) } }
                    Spacer(Modifier.height(6.dp))
                }
                Text("Music", color = Bone, fontSize = 13.sp); Slider(value = vm.musicVol, onValueChange = { vm.changeMusic(it) }, valueRange = 0f..1f)
                Text("Sound effects", color = Bone, fontSize = 13.sp); Slider(value = vm.sfxVol, onValueChange = { vm.changeSfx(it) }, valueRange = 0f..1f)
                Text("Surroundings", color = Bone, fontSize = 13.sp); Slider(value = vm.bedVol, onValueChange = { vm.changeBeds(it) }, valueRange = 0f..1f)
            }
            if (tab == 0) TuneList(vm, pick) { pick = null } else Thanks()
        }
    }
}

@Composable
private fun TuneList(vm: GameVM, pick: Pair<String, String>?, done: () -> Unit) {
    var on by remember { mutableStateOf(vm.audio.listening) }; var now by remember { mutableStateOf(vm.audio.playing) }
    LaunchedEffect(Unit) { while (true) { on = vm.audio.listening; now = vm.audio.playing; delay(200) } }
    // each under the first place it plays
    val rows = remember { val seen = HashSet<String>(); val l = ArrayList<Any>(); for (m in Mood.entries) { val t = m.tunes.filter { seen.add(it) }.mapNotNull { Tunes.of(it) }; if (t.isNotEmpty()) { l += m; l.addAll(t) } }; l }
    LazyColumn(Modifier.fillMaxSize()) {
        item { Text(if (pick != null) "${pick.second}: tap ▶ to listen, and \"Use this\" to choose." else "Your world has a theme by day and another by night. Every city, planet and star has its own, too. Tap ▶ to hear one all through. Tap \"In the game\" to leave it out, or put it back.", color = if (pick != null) Gold else Dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp)) }
        items(rows) { r ->
            if (r is Mood) Text(r.place.uppercase(), color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
            else if (r is Tune) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (now == r.id) Color(0x22E8C46A) else Color.Transparent, RoundedCornerShape(6.dp)), verticalAlignment = Alignment.CenterVertically) {
                Text(if (on == r.id) "■" else "▶", color = Gold, fontSize = 17.sp, modifier = Modifier.clickable { vm.audio.listen(r.id) }.padding(horizontal = 14.dp, vertical = 8.dp))
                Column(Modifier.weight(1f)) {
                    val also = remember(r.id) { Tunes.places[r.id].orEmpty().drop(1).joinToString(", ") { it.place.lowercase() } }
                    Text(r.title, color = if (r.id in vm.skipTunes) Dim else Bone, fontSize = 14.sp, maxLines = 1)
                    Text(r.by + (if (also.isEmpty()) "" else "  ·  also: $also"), color = Dim, fontSize = 11.sp, maxLines = 1)
                }
                val off = r.id in vm.skipTunes
                if (pick != null) Text("Use this", color = Gold, fontSize = 13.sp, modifier = Modifier.clickable { vm.audio.click(); if (off) vm.toggleTune(r.id); val k = pick.first; vm.audio.hurry = true; vm.post { it.score.choose(k, r.id) }; done() }.padding(horizontal = 12.dp, vertical = 10.dp))
                else Text(if (off) "Left out" else "In the game", color = if (off) Dim else Color(0xFF9AE8B0), fontSize = 12.sp, modifier = Modifier.clickable { vm.audio.click(); vm.toggleTune(r.id) }.padding(horizontal = 12.dp, vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun Link(text: String, url: String, size: Int = 12) {
    val h = LocalUriHandler.current
    Text(text, color = Aether, fontSize = size.sp, modifier = Modifier.clickable { try { h.openUri(url) } catch (_: Exception) {} }.padding(vertical = 5.dp))
}

@Composable
private fun Thanks() {
    val by4 = remember { Tunes.all.filter { it.by4 } }; val rest = remember { Tunes.all.filter { !it.by4 && it.page.isNotEmpty() }.sortedBy { it.by.lowercase() } }
    LazyColumn(Modifier.fillMaxSize()) {
        item { Text("Nearly everything you hear was made by people who share their work so that anyone can build with it. Thank you, all of you. Tap a line to see where it came from.", color = Bone, fontSize = 13.sp, lineHeight = 18.sp) }
        item { Text("MUSIC BY TSORTHAN GROVE", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) }
        item { Text("These are used under the Creative Commons Attribution 4.0 license (CC BY 4.0). They've been shortened, faded and made equally loud for this game.", color = Dim, fontSize = 12.sp) }
        item { Link("The license: creativecommons.org/licenses/by/4.0", "https://creativecommons.org/licenses/by/4.0/") }
        items(by4) { Link("\"${it.title}\" by ${it.by}  ·  CC BY 4.0", it.link, 13) }
        item { Text("MORE MUSIC", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) }
        item { Text("Given to everyone (CC0). These too have been shortened and made equally loud.", color = Dim, fontSize = 12.sp) }
        items(rest) { Link("\"${it.title}\" by ${it.by}" + (if (it.from.isEmpty()) "" else ", from ${it.from}"), it.link, 13) }
        item { Text("SOUNDS", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) }
        item { Text("Given to everyone (CC0), and cut, faded and leveled for this game.", color = Dim, fontSize = 12.sp) }
        item { Link("A great many by Kenney (kenney.nl)", Tunes.KENNEY, 13) }
        items(Tunes.packs) { Link("\"${it.title}\" by ${it.by}", it.link, 13) }
        item { Text("From freesound.org, by way of the FSD50K collection: sounds " + Tunes.freesound.joinToString(", ") + ".", color = Dim, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 6.dp)) }
        item { Text("A few tunes and sounds were made for Sigilwild itself.", color = Dim, fontSize = 12.sp); Spacer(Modifier.height(20.dp)) }
    }
}
