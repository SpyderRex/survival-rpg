package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spyderrex.sigilwild.game.Game
import com.spyderrex.sigilwild.game.Plan

private val Lit = Color(0xFF7AE8FF)
private val Shut = Color(0xFFFF8A9A)
private val Half = Color(0xFFFFC070)

/** The worlds of your own sun: who holds each of them, and how to get there. */
@Composable
internal fun StarsTab(vm: GameVM, g: Game) {
    @Suppress("UNUSED_VARIABLE") val fresh = vm.tick
    val w = g.stars; val st = w.stage
    val next = when {
        g.voyage.stage == 0 -> "Something will fall out of the sky before long. Go and look at it when it does."
        g.voyage.stage < 3 -> "Mend the ship that fell. Everything up there starts with that."
        g.stat("launches") == 0 -> "Your ship is ready. Go and have a look at the sky."
        st == 0 -> "The sky is quiet. When your home is a town, and you've been up there, there'll be more to say."
        st == 1 -> w.fronts.firstOrNull { w.state(it) == 2 }?.let { "Next: land on ${w.name(it)}, and find the spire. It's marked on your map there." } ?: w.fronts.firstOrNull { w.state(it) == 1 }?.let { "Next: lift off, tap Where to?, and choose The blockade of ${w.name(it)}." } ?: "The worlds you know of are free. The Shear isn't finished."
        st == 2 -> "The Severance, the Shear's flagship, is waiting near home. Lift off when you're ready, and put out its shield lamps first."
        else -> "The Shear is broken here. Out at other stars, some worlds are still being cut loose: when you jump, look for black ships. They always leave something worth having."
    }
    w.landing?.let { Text("⚠ The Shear comes down on ${it.name} at dusk: ${it.n} troopers. Be there, or lift off and stop them first.", color = Shut, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 3.dp)) }
    w.quarrel?.let { q -> if (q.side >= 0) { val foe = if (q.side == 0) q.b else q.a; Text("⚔ The ${foe.folk} fleet is waiting near its world for you, until day ${q.day + 3}.", color = Half, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) } }
    Text(next, color = Bone, fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 20.sp)
    if (g.voyage.tier > 0) {
        val all = g.buildings + g.towns.others.flatMap { it.buildings }; val guns = all.count { it.plan == Plan.TURRET && it.done }; val shield = all.count { it.plan == Plan.SHIELDSPIRE && it.done }
        Text("Your wing: ${w.wing()} ${if (w.wing() == 1) "fighter" else "fighters"}  ·  Lamp Cannons: $guns  ·  Shield Spires: $shield  ·  Star Gate: ${if (w.gated) "open" else "none yet"}", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
        if (w.wing() == 0 && st in 1..2) Text("Build a Hangar (Build menu, in a City), and two fighters will fly with you.", color = Half, fontSize = 12.sp)
        Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CardButton("Star map", Lit) { vm.audio.click(); vm.openMenu(Menu.STARS) }
            if (w.canCall) CardButton("Send for my ship", Gold) { vm.audio.click(); vm.post { it.stars.callShip() }; vm.closeMenu() }
        }
    }
    if (st > 0) {
        Text("THE WORLDS OF YOUR SUN", color = Gold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
        val doors = w.doors()
        for (f in w.fronts) { val s = w.state(f); val c = when (s) { 1 -> Shut; 2 -> Half; 3 -> Lit; else -> Dim }
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(Color(0x22000000), RoundedCornerShape(8.dp)).border(1.dp, c.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(14.dp).background(c, CircleShape))
                Column(Modifier.weight(1f)) {
                    Text(w.name(f) + (w.race(f)?.let { "  ·  home of the ${it.folk}" } ?: "  ·  nobody lives there"), color = Bone, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = FontFamily.Serif)
                    Text(when (s) { 1 -> "The Shear holds it. Beat the fleet above it, then the spire on the ground."; 2 -> "The sky is open. Land, and take the spire."; 3 -> "Free" + (w.race(f)?.let { ". The ${it.folk} fight beside you." } ?: "."); else -> "Quiet, so far." }, color = c, fontSize = 12.sp, lineHeight = 15.sp)
                }
                if (f.id == g.worlds.id && !g.space.active) Text("you're here", color = Dim, fontSize = 12.sp) else if (f.id in doors && w.canStep) CardButton("Step through", Lit) { vm.audio.click(); vm.closeMenu(); vm.post { it.stars.cross(f.id) } }
            }
        }
        val more = doors.filter { d -> w.fronts.none { it.id == d } }
        for (d in more) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Text("⌂ ${w.place(d)}", color = Bone, fontSize = 13.sp, modifier = Modifier.weight(1f)); if (w.canStep) CardButton("Step through", Lit) { vm.audio.click(); vm.closeMenu(); vm.post { it.stars.cross(d) } } }
        if (w.gated && !w.canStep && doors.isNotEmpty()) Text("Stand in a town with a gate to step across from here.", color = Dim, fontSize = 12.sp)
        if (!w.gated) Text("Build a Star Gate in a City at home, and you can step to any free world, without the ship.", color = Dim, fontSize = 12.sp)
    }
    Spacer(Modifier.height(14.dp))
}
