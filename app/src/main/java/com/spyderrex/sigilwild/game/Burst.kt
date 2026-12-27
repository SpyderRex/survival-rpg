package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Threadburst: fighting fills the gauge; when it's full you unleash your weapon's finisher, or call
 * an Aspect, the woven memory of something great that you've beaten or found.
 */
enum class Aspect(val title: String, val move: String, val desc: String, val how: String, val color: Long) {
    WEAPON("Your weapon", "Weapon finisher", "Blades dance through every foe near you. Axes and maces crack the ground. Bows call a rain of arrows. Wands bring down stars.", "", 0xFFE8C46A),
    KING("The Hollow King", "King's Verdict", "The crowned giant rises and brings his fist down on everything around you.", "Defeat the Hollow King in a Catacomb.", 0xFFB48AFF),
    MATRIARCH("Matriarch of Bone", "Bone Choir", "Bones burst from the ground and wound your foes, then wrap you in a shield that soaks up harm.", "Defeat the Matriarch of Bone in a Catacomb.", 0xFF9AE0FF),
    THORN("The Thornmother", "Green Cradle", "Heals you fully, eases hunger and thirst, and roots every foe around you to the spot.", "Defeat the Thornmother in a Catacomb.", 0xFF8AE07A),
    STAG("The Starfall Stag", "Comet Charge", "A stag of white fire falls from the sky and burns everything in its path.", "Find a fallen star. Watch for the ravens' letters.", 0xFFFFE8A0);
}

class Burst(private val g: Game) {
    @Volatile var gauge = 0f
    var cinema = 0f                          // slow motion left
    @Volatile var shield = 0f                // Bone Choir's shield
    // an Aspect standing in the world right now
    @Volatile var show: Aspect? = null; var showT = 0f; var sx = 0f; var sy = 0f; var sz = 0f; var syaw = 0f
    private var fired = false
    private var danceT = 0f; private var danceCd = 0f; private var rainT = 0f; private var rainCd = 0f; private var rx = 0f; private var rz = 0f; private var stars = false

    fun known(a: Aspect) = when (a) {
        Aspect.WEAPON -> true; Aspect.KING -> g.stat("kill_HOLLOW_KING") > 0; Aspect.MATRIARCH -> g.stat("kill_BONE_MATRIARCH") > 0
        Aspect.THORN -> g.stat("kill_THORN_MOTHER") > 0; Aspect.STAG -> g.stat("star") > 0
    }
    var chosen: Aspect
        get() = Aspect.entries.getOrElse(g.stat("burst_pick")) { Aspect.WEAPON }.takeIf { known(it) } ?: Aspect.WEAPON
        set(v) { g.stats["burst_pick"] = v.ordinal }

    fun add(n: Float) {
        if (danceT > 0f || rainT > 0f || show != null) return
        val was = gauge
        gauge = min(100f, gauge + n)
        if (was < 100f && gauge >= 100f) { g.sound(Sfx.CHIME, pitch = 1.4f); g.pop(g.player.x, g.player.y + 2.3f, g.player.z, "Threadburst ready!", 0xFFFFE070.toInt()); g.tip("burst", "Your Threadburst gauge is full! Tap the glowing Burst button for a mighty finisher. In Spells you can choose to call an Aspect instead, once you've earned one.") }
    }

    private fun foes(r: Float) = g.mobs.filter { !it.dead && !it.hid && !it.tame && !it.type.person && (it.type.hostile || it.aggro) && it.distTo(g.player) < r }
    private fun wound(m: Mob, d: Float, col: Long) {
        val dmg = max(1, (if (m.type.boss) min(d, m.maxHp * 0.22f) else d).toInt())
        m.hp -= dmg; m.hurt = 0.35f; m.aggro = true
        g.pop(m.x, m.y + m.height + 0.3f, m.z, "$dmg!", col.toInt())
        if (m.hp <= 0) g.kill(m)
    }

    fun unleash() {
        if (gauge < 100f || g.dead || g.delve.climbing || g.climb.on) { if (gauge < 100f) g.say("Threadburst fills as you fight (${gauge.toInt()}%)."); return }
        gauge = 0f; fired = false; cinema = 0.5f; g.bump("burst")
        g.flash = max(g.flash, 0.5f)
        val a = chosen
        val near = foes(16f).minByOrNull { it.distTo(g.player) }
        if (near != null) g.player.yaw = atan2(near.z - g.player.z, near.x - g.player.x)
        for (k in 0 until 40) { val an = k * 0.157f; g.particles.add(Particle(g.player.x + cos(an), g.player.y + 0.2f, g.player.z + sin(an), cos(an) * 3f, 2.5f, sin(an) * 3f, 0.8f, a.color.toInt(), 0.1f, 0f, true)) }
        g.glows.add(Glow(g.player.x, g.player.y + 1.5f, g.player.z, 1.5f, 1f, 0.9f, 0.6f, 12f))
        if (a != Aspect.WEAPON) {
            show = a; showT = 0f
            val d = if (a == Aspect.STAG) -7f else 2.6f
            sx = g.player.x + cos(g.player.yaw) * d; sz = g.player.z + sin(g.player.yaw) * d; sy = g.player.y; syaw = g.player.yaw
            g.sound(Sfx.ROAR_BIG, pitch = 1.1f); g.sound(Sfx.WARP, pitch = 1.3f)
            g.pop(g.player.x, g.player.y + 2.6f, g.player.z, a.move, a.color.toInt())
            g.say("${a.title} answers. ${a.move}!")
            return
        }
        g.sound(Sfx.CRIT, pitch = 0.7f)
        val name: String
        when {
            WClass.isBlade(g.gs.wclass) || g.gs.wclass == WClass.NONE -> { danceT = 1.3f; danceCd = 0f; name = "Threadcutter's Dance" }
            WClass.isHeavy(g.gs.wclass) -> {
                name = "Earthbreaker"
                for (m in foes(7.5f)) { wound(m, g.gs.damage * 4.5f + g.level * 2, 0xFFFFB050); m.attackCd = 2.5f; m.slowT = 3f; m.vy = 7f }
                for (k in 0 until 60) { val an = k * 0.105f; g.particles.add(Particle(g.player.x, g.player.y + 0.2f, g.player.z, cos(an) * 11f, 2.5f, sin(an) * 11f, 0.7f, 0xFFC8A070.toInt(), 0.13f)) }
                g.sound(Sfx.EXPLODE, pitch = 0.8f)
            }
            else -> {
                stars = g.gs.wclass == WClass.WAND; name = if (stars) "Starfall" else "Rain of Arrows"
                rainT = 2.2f; rainCd = 0f
                rx = near?.x ?: (g.player.x + cos(g.player.yaw) * 8f); rz = near?.z ?: (g.player.z + sin(g.player.yaw) * 8f)
            }
        }
        g.pop(g.player.x, g.player.y + 2.6f, g.player.z, name, 0xFFFFE070.toInt()); g.say("$name!")
    }

    fun step(dt: Float) {
        if (shield > 0f) shield = max(0f, shield - dt * 4f)
        if (danceT > 0f) {
            danceT -= dt; danceCd -= dt
            g.graceT = max(g.graceT, 0.2f)
            if (danceCd <= 0f) {
                danceCd = 0.14f; g.sound(Sfx.SWING, pitch = 1.3f)
                foes(5.5f).minByOrNull { if (it.hurt > 0f) 10f + it.distTo(g.player) else it.distTo(g.player) }?.let { m -> wound(m, g.gs.damage * 1.3f + g.level, 0xFFFFE070); g.sound(Sfx.HIT, m.x, m.z, 1.2f); g.player.yaw = atan2(m.z - g.player.z, m.x - g.player.x) }
                val a0 = danceT * 22f
                for (k in 0 until 10) { val an = a0 + k * 0.16f; g.particles.add(Particle(g.player.x + cos(an) * 2.6f, g.player.y + 0.7f + k * 0.07f, g.player.z + sin(an) * 2.6f, 0f, 0f, 0f, 0.3f, 0xFFFFF0B0.toInt(), 0.12f, 0f, true)) }
            }
        }
        if (rainT > 0f) {
            rainT -= dt; rainCd -= dt
            if (rainCd <= 0f) {
                rainCd = if (stars) 0.28f else 0.09f
                val an = g.rnd.nextFloat() * 6.283f; val r = sqrt(g.rnd.nextFloat()) * 5f
                val foe = foes(22f).filter { g.dist2(it.x, it.z, rx, rz) < 49f }.randomOrNull(g.rnd)
                val x = foe?.x ?: (rx + cos(an) * r); val z = foe?.z ?: (rz + sin(an) * r); val y = foe?.y ?: g.player.y
                for (k in 0 until 8) g.particles.add(Particle(x, y + k * 0.7f, z, 0f, -6f, 0f, 0.35f, if (stars) 0xFFD8B0FF.toInt() else 0xFFE8D8B0.toInt(), if (stars) 0.14f else 0.05f, 0f, stars))
                if (stars) { g.glows.add(Glow(x, y + 1f, z, 0.5f, 0.8f, 0.6f, 1f, 6f)); g.sound(Sfx.BOLT, x, z, 0.7f); for (m in foes(26f)) if (g.dist2(m.x, m.z, x, z) < 6.5f) wound(m, g.gs.damage * 1.6f + g.level * 1.5f, 0xFFD8B0FF) }
                else { g.sound(Sfx.BOW, x, z, 1.3f); foe?.let { wound(it, g.gs.damage * 0.75f + g.level * 0.5f, 0xFFFFE070) } }
            }
        }
        val a = show ?: return
        showT += dt
        if (a == Aspect.STAG) { sx += cos(syaw) * 13f * dt; sz += sin(syaw) * 13f * dt; for (k in 0 until 3) g.particles.add(Particle(sx + g.rnd.nextFloat() * 2 - 1, sy + g.rnd.nextFloat() * 3, sz + g.rnd.nextFloat() * 2 - 1, 0f, 1f, 0f, 0.7f, 0xFFFFE8A0.toInt(), 0.13f, 0f, true))
            for (m in foes(30f)) if (m.hurt <= 0f && g.dist2(m.x, m.z, sx, sz) < 16f) { wound(m, g.gs.damage * 4f + g.level * 4, a.color); m.burned = 4f } }
        if (!fired && showT > 0.9f && a != Aspect.STAG) {
            fired = true; g.flash = max(g.flash, 0.6f); g.sound(Sfx.BOOM)
            for (k in 0 until 70) { val an = k * 0.09f; g.particles.add(Particle(sx, sy + 0.2f, sz, cos(an) * 12f, 3f, sin(an) * 12f, 0.8f, a.color.toInt(), 0.14f, 4f, true)) }
            when (a) {
                Aspect.KING -> for (m in foes(11f)) { wound(m, g.gs.damage * 6f + g.level * 6, a.color); m.attackCd = 2.5f; m.vy = 8f }
                Aspect.MATRIARCH -> { for (m in foes(10f)) { wound(m, g.gs.damage * 3.5f + g.level * 4, a.color); m.slowT = 3f }; shield = 60f + g.level * 6; g.say("Bone wraps around you: a shield of ${shield.toInt()}.") }
                Aspect.THORN -> { g.hp = g.maxHp.toFloat(); g.hunger = max(g.hunger, 75f); g.thirst = max(g.thirst, 75f); g.warmth = 100f; for (m in foes(13f)) { m.slowT = 7f; m.attackCd = 5f; m.vx = 0f; m.vz = 0f; wound(m, g.gs.damage * 1.5f + g.level * 2, a.color) } }
                else -> {}
            }
        }
        if (showT > (if (a == Aspect.STAG) 1.8f else 2.4f)) show = null
    }
}
