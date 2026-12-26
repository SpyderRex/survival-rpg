package com.spyderrex.sigilwild.game

import com.spyderrex.sigilwild.engine.B
import com.spyderrex.sigilwild.engine.Dungeon
import com.spyderrex.sigilwild.engine.Sanctum
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Animals and you: winning the trust of wild ones, the friends who travel with you (by land, on your shoulder, in your boat),
 * and the herd that lives in your pasture.
 */
class Wild(private val g: Game) {
    private val foods: Map<MobType, IntArray> = mapOf(
        MobType.CAT to intArrayOf(I.RAW_FISH, I.COOKED_FISH, I.DRIED_FISH), MobType.OTTER to intArrayOf(I.RAW_FISH, I.COOKED_FISH, I.DRIED_FISH),
        MobType.DOG to intArrayOf(I.RAW_MEAT, I.COOKED_MEAT, I.JERKY), MobType.STRIDER to intArrayOf(I.DUSKBERRY, I.WHEAT, I.BREAD, I.EMBERROOT),
        MobType.RAM to intArrayOf(I.WHEAT, I.DUSKBERRY, I.SEEDS), MobType.DUSKFOWL to intArrayOf(I.SEEDS, I.WHEAT))
    private val none = IntArray(0)
    fun food(t: MobType): IntArray = foods[t] ?: none
    /** Animals that will travel with you once they trust you. */
    fun friend(t: MobType) = t == MobType.CAT || t == MobType.DOG || t == MobType.STRIDER || t == MobType.OTTER
    fun herdKind(t: MobType) = t == MobType.RAM || t == MobType.DUSKFOWL
    val friends: List<Mob> get() = g.mobs.filter { it.tame && !it.dead && !it.herd }
    val herd: List<Mob> get() = g.mobs.filter { it.herd && !it.dead }

    private val names = listOf("Ash", "Bramble", "Cinder", "Dusk", "Ember", "Fen", "Grim", "Hollow", "Ivy", "Juniper", "Kestrel", "Loam", "Moth", "Nettle", "Onyx", "Pip", "Quill", "Rook", "Soot", "Thistle", "Umber", "Vesper", "Wick", "Yarrow",
        "Barley", "Clover", "Fidget", "Gorse", "Hazel", "Inkwell", "Jasper", "Kettle", "Linden", "Marrow", "Nutmeg", "Oats", "Pebble", "Quince", "Rowan", "Sorrel", "Tansy", "Velvet", "Willow", "Bracken", "Copper", "Dapple", "Flint", "Mallow", "Pudding", "Burdock")
    private fun newName(): String { val free = names.filter { n -> g.stat("bond_$n") == 0 && g.mobs.none { it.petName == n } }; if (free.isNotEmpty()) return free.random(g.rnd); var k = 2; while (true) { val n = names.random(g.rnd) + " $k"; if (g.stat("bond_$n") == 0) return n; k++ } }
    fun bond(m: Mob) = g.stat("bond_${m.petName}").coerceIn(0, 5)
    private fun forget(n: String) { for (k in listOf("bond_", "fed_", "wool_", "born_")) g.stats.remove(k + n) }
    private fun hearts(n: Int, of: Int) = "♥".repeat(n.coerceIn(0, of)) + "♡".repeat((of - n).coerceAtLeast(0))
    private fun product(m: Mob) = g.day - g.stat("wool_${m.petName}") >= (if (m.type == MobType.RAM) 2 else 1) && !m.young

    /** Which slot holds something it would eat: what's in your hand first, then the pack. */
    private fun slot(t: MobType, handOnly: Boolean = false): Int {
        val list = food(t); if (list.isEmpty()) return -1
        if (g.hotbarItem() in list) return g.selected
        return if (handOnly) -1 else (0 until g.inv.size).firstOrNull { g.inv.counts[it] > 0 && g.inv.ids[it] in list } ?: -1
    }
    fun has(t: MobType) = slot(t) >= 0
    /** Before the animals think: who can see their favorite food in your hand? */
    fun baits(m: Mob, held: Int): Boolean = held != 0 && (!m.tame || m.herd) && !g.dead && g.riding == null && !g.aloft && !g.rail.riding && food(m.type).let { f -> f.isNotEmpty() && held in f }

    // ------------------------------------------------------------------ what the green button does with an animal
    fun act(m: Mob): Game.WorldAct? {
        if (m.dead || food(m.type).isEmpty() || m.perch > 0 || g.dist2(m.x, m.z, g.player.x, g.player.z) > 20f) return null
        val inHand = slot(m.type, true) >= 0
        val label = when {
            m.herd -> if (product(m)) (if (m.type == MobType.RAM) "Shear" else "Eggs") else if (m.hp < m.maxHp && inHand || inHand && canTreat(m)) "Feed" else "Pat"
            m.tame -> if (m.hp < m.maxHp && has(m.type)) "Feed" else if (m.type == MobType.STRIDER) "Ride" else if (inHand && canTreat(m)) "Treat" else if (m.sitting) "Follow" else "Stay"
            herdKind(m.type) -> if (inHand) "Feed" else return null
            else -> "Feed"
        }
        return Game.WorldAct(label) { use(m) }
    }
    /** Close to a wild one with its food on you, but not aiming right at it: still offer. */
    fun near(): Game.WorldAct? {
        val m = g.mobs.filter { !it.dead && !it.tame && !it.aggro && it.perch == 0 && (friend(it.type) && has(it.type) || herdKind(it.type) && slot(it.type, true) >= 0) && it.distTo(g.player) < 4.2f }.minByOrNull { it.distTo(g.player) } ?: return null
        return act(m)
    }
    private fun canTreat(m: Mob) = g.stat("fed_${m.petName}") != g.day && bond(m) < 5

    fun use(m: Mob): Boolean {
        if (food(m.type).isEmpty() || g.dist2(m.x, m.z, g.player.x, g.player.z) > 20f) return false
        return if (m.tame) mine(m) else tame(m)
    }

    private fun mine(m: Mob): Boolean {
        val fs = slot(m.type); val inHand = slot(m.type, true) >= 0
        if (fs >= 0 && m.hp < m.maxHp && (!m.herd || inHand)) { g.inv.takeFrom(fs); m.hp = m.maxHp; m.eatT = 1.4f; g.sound(Sfx.EAT, m.x, m.z); love(m, 3); g.say("${m.petName} eats happily and looks healthier."); return true }
        if (m.herd) {
            if (product(m)) {
                g.stats["wool_${m.petName}"] = g.day
                if (m.type == MobType.RAM) { g.give(I.WOOL, 2 + g.rnd.nextInt(2)); g.say("You shear ${m.petName}, who looks lighter, and slightly offended."); g.bump("shear") }
                else { g.give(I.EGG, 1 + g.rnd.nextInt(2)); g.say("${m.petName} was sitting on something warm."); g.bump("eggs") }
                g.sound(Sfx.PICKUP, m.x, m.z); return true
            }
            if (inHand && canTreat(m)) { treat(m); return true }
            love(m, 2); m.eatT = 0.6f
            g.say(if (m.young) "${m.petName} is still small. Give it a day or two." else if (m.type == MobType.RAM) "${m.petName} leans on you, hard. The wool will be ready in a day or so." else "${m.petName} settles under your hand. More eggs tomorrow.")
            return true
        }
        if (m.type == MobType.STRIDER) return g.ride(m)
        if (inHand && canTreat(m)) { treat(m); return true }
        m.sitting = !m.sitting; m.hasGoal = false; m.noWay = 0f
        g.score.say(m)
        g.say(if (m.sitting) "${m.petName} sits and stays here." else "${m.petName} gets up to follow you.")
        g.pop(m.x, m.y + 1f, m.z, if (m.sitting) "stay" else "follow", 0xFFE8E0C8.toInt())
        return true
    }
    /** One treat a day brings you closer. */
    private fun treat(m: Mob) {
        g.inv.takeFrom(g.selected); g.stats["fed_${m.petName}"] = g.day; g.stats["bond_${m.petName}"] = min(5, bond(m) + 1); m.eatT = 1.6f
        g.sound(Sfx.EAT, m.x, m.z); love(m, 6)
        g.say("${m.petName} takes it from your hand. ${hearts(bond(m), 5)}" + (if (m.herd) "" else when (m.type) { MobType.DOG -> " Closer friends bite harder for you."; MobType.CAT -> " Closer friends purr you well faster."; else -> " Closer friends bring more fish." }))
        g.bump("treat")
    }
    private fun love(m: Mob, n: Int) { for (i in 0 until n) g.particles.add(Particle(m.x + g.rnd.nextFloat() * 0.6f - 0.3f, m.y + m.height + g.rnd.nextFloat() * 0.3f, m.z + g.rnd.nextFloat() * 0.6f - 0.3f, 0f, 1.1f, 0f, 0.9f, 0xFFFF7AA0.toInt(), 0.07f, -0.5f, true)) }

    private fun tame(m: Mob): Boolean {
        val fs = slot(m.type, herdKind(m.type)); val r = kindName(m.type)
        if (fs < 0) {
            if (herdKind(m.type)) return false
            g.say(when (m.type) { MobType.CAT -> "The wild cat watches you. It would like some fish."; MobType.OTTER -> "The otter eyes your hands. It would like some fish."; MobType.DOG -> "The stray hound eyes you. It would like some meat."; else -> "The Strider tilts its long head at you. It might like berries, wheat or bread." }); return true
        }
        if (m.eatT > 0f) { g.say("It's still chewing. Give it a moment."); return true }
        if (m.type != MobType.STRIDER && friend(m.type) && friends.count { it.type != MobType.STRIDER } >= 5) { g.say("You already have five companions to feed."); return true }
        if (herdKind(m.type) && herd.size >= 14) { g.say("Your herd is as large as you can look after."); return true }
        val id = g.inv.ids[fs]; g.inv.takeFrom(fs); g.sound(Sfx.EAT, m.x, m.z)
        val good = id == I.COOKED_FISH || id == I.COOKED_MEAT || id == I.JERKY || id == I.DRIED_FISH || id == I.BREAD || herdKind(m.type)
        m.trust += (if (good) 0.5f else 0.34f) + g.skillLv(Skill.SURVIVAL) * 0.012f
        m.flee = 0f; m.aggro = false; m.calmT = 30f; m.eatT = 2.2f; m.lure = 1f; m.spent = false; m.wind = 1f
        if (m.trust < 0.985f) {
            val n = (m.trust * 3f + 0.4f).toInt().coerceIn(1, 2)
            g.pop(m.x, m.y + m.height + 0.5f, m.z, hearts(n, 3), 0xFFFF9AB8.toInt()); love(m, 2)
            g.say("$r eats from your hand, and stays. ${hearts(n, 3)} It trusts you a little more. Feed it again."); return true
        }
        adopt(m, newName()); g.sound(Sfx.HEARTS, m.x, m.z); love(m, 10); g.bump("tame"); g.gainXp(5)
        when (m.type) {
            MobType.STRIDER -> g.say("The Strider lowers its neck and lets you touch its crest. You name it ${m.petName}. Tap it to ride.")
            MobType.CAT -> g.say("The cat curls around your legs. You name her ${m.petName}. Cats purr and heal you a little when you rest near them, and hiss when danger comes.")
            MobType.OTTER -> g.say("The otter puts a small wet stone in your hand. You name her ${m.petName}. Near water, she'll bring you fish.")
            MobType.DOG -> g.say("The hound wags its tail. You name him ${m.petName}. Hounds fight beside you.")
            else -> g.say("${if (m.type == MobType.RAM) "The ram" else "The duskfowl"} is yours now. You name it ${m.petName}. It stays where you leave it: hold its food to lead it home.")
        }
        if (m.herd) g.tip("herd", "Farm animals stay where you leave them. Hold wheat, seeds or berries and they follow you, so you can lead them into a fenced yard or a Pasture. Rams give wool every two days and duskfowl lay eggs every day; if you have people at home, they gather both for you.")
        else g.tip("pets", "Tap your companion to make it stay or follow. Once a day, hold its favorite food and give it a treat: the closer you are, the more it helps. Cats don't care for water, so they ride on your shoulder when you swim. You can keep up to five.")
        return true
    }
    private fun adopt(m: Mob, name: String) {
        m.tame = true; m.aggro = false; m.flee = 0f; m.sitting = false; m.hp = m.maxHp; m.petName = name; m.homeX = m.x; m.homeZ = m.z
        m.skillA = 60f; m.settle()
        if (m.young && m.herd) g.stats["born_$name"] = g.day
        m.leader = null; m.prey = null; g.stats["bond_$name"] = 1; g.stats["fed_$name"] = g.day; if (m.herd) g.stats["wool_$name"] = g.day - 1
    }
    private fun kindName(t: MobType) = when (t) { MobType.CAT -> "The cat"; MobType.DOG -> "The hound"; MobType.OTTER -> "The otter"; MobType.STRIDER -> "The Strider"; MobType.RAM -> "The ram"; else -> "The duskfowl" }

    // ------------------------------------------------------------------ every moment
    private var hissT = 0f; private var landT = 0f; private var slowTick = 0f
    fun step(dt: Float) {
        hissT -= dt; slowTick -= dt
        val p = g.player
        landT = if (p.onGround && !p.inWater && g.riding == null && g.mount == null && !g.aloft && !g.rail.riding) landT + dt else 0f
        if (slowTick <= 0f) { slowTick = 1f; second() }
        var shoulder = 0; var seat = 0
        for (m in g.mobs) if (!m.dead && m.npc?.following == true && aboard(m, seat, dt)) seat++
        for (m in g.mobs) {
            if (m.dead || m === g.mount || !m.tame) continue
            m.petCd -= dt
            if (m.herd) { hurtBy(m, dt); continue }
            val d2p = g.dist2(m.x, m.z, p.x, p.z)
            if (m.type == MobType.CAT) { if (shoulders(m, d2p, shoulder, dt)) { shoulder++; purr(m, d2p, dt); continue } }
            else if (m.type != MobType.STRIDER && !m.sitting && aboard(m, seat, dt)) { seat++; continue }
            // never lose them: they catch up when left far behind, or when there's no way across
            if (!m.sitting && !(m.type == MobType.STRIDER && g.underground)) catchUp(m, d2p)
            m.hasGoal = false
            if (m.type == MobType.DOG && !m.sitting) fight(m)
            if (m.type == MobType.CAT) purr(m, d2p, dt)
            if (m.type == MobType.OTTER) fishing(m, d2p, dt)
            hurtBy(m, dt)
        }
    }

    /** Puts a companion who can't reach you beside you, on dry ground. */
    fun catchUp(m: Mob, d2p: Float) {
        val p = g.player
        val lost = d2p > 30f * 30f || abs(m.y - p.y) > 12f || m.noWay > 5f && d2p > 36f
        if (!lost || g.riding != null || g.aloft || g.rail.riding || g.voyage.lifting || g.voyage.landing) return
        if (p.inWater && m.wade == Wade.AVOID) { if (m.type == MobType.CAT) hop(m) ; return }
        if (!p.inWater && !p.onGround) return
        val s = Sense.dry(g.world, m, p.x - cos(g.camYaw) * 2.2f, p.y, p.z - sin(g.camYaw) * 2.2f)
        m.x = s[0]; m.y = s[1]; m.z = s[2]; m.vx = 0f; m.vy = 0f; m.vz = 0f; m.settle()
    }

    /** People and hounds climb into the boat with you. True while they're aboard. */
    private fun aboard(m: Mob, seat: Int, dt: Float): Boolean {
        val b = g.riding; val p = g.player; val d2 = g.dist2(m.x, m.z, p.x, p.z)
        // beside you as you push off, or left far behind
        if (b == null || seat > 1 || !(m.perch > 1 || d2 < 100f || d2 > 900f)) {
            if (m.perch > 1) { m.perch = 0; val s = Sense.dry(g.world, m, p.x, p.y, p.z); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.vy = 0f; m.settle() }
            return false
        }
        if (m.perch == 0) { m.perch = 2 + seat; start(m) }
        val f = if (seat == 0) -0.72f else 0.8f
        ride(m, b.x + cos(b.yaw) * f, b.y - 0.1f, b.z + sin(b.yaw) * f, b.yaw, dt)
        return true
    }

    /** Cats and water don't mix: when you swim, sail or ride, yours sits on your shoulder. True while it's up there. */
    private fun shoulders(m: Mob, d2p: Float, n: Int, dt: Float): Boolean {
        val p = g.player; val up = p.inWater || g.riding != null || g.mount != null
        if (m.perch == 0) { if (!up || m.sitting || d2p > (if (g.riding != null) 81f else 12.5f) || abs(m.y - p.y) > 4f || g.delve.climbing || g.climb.on) return false; hop(m) }
        else if (landT > 0.45f) {
            val s = Sense.dry(g.world, m, p.x + cos(p.yaw + 1.6f) * 1.1f, p.y, p.z + sin(p.yaw + 1.6f) * 1.1f)
            m.perch = 0; m.x = s[0]; m.y = s[1]; m.z = s[2]; m.vx = 0f; m.vy = 0f; m.vz = 0f; m.settle(); return false
        }
        val c = cos(p.yaw); val s = sin(p.yaw); val side = if (n % 2 == 0) 0.27f else -0.27f
        if (g.mount != null) ride(m, p.x - c * (0.42f + n * 0.3f), p.y + 1.42f, p.z - s * (0.42f + n * 0.3f), p.yaw, dt)
        else {
            // never under water, even if you are
            var y = p.y + 1.4f; if (p.headInWater) { val t = g.waterTop(p.x, p.z, p.y + 2f); if (!t.isNaN() && t - 0.08f > y) y = t - 0.08f }
            ride(m, p.x - s * side - c * 0.04f, y, p.z + c * side - s * 0.04f, p.yaw, dt)
        }
        return true
    }
    private fun hop(m: Mob) {
        m.perch = 1; start(m)
        if (m.petCd <= 0f) { m.petCd = 25f; g.pop(m.x, m.y + 0.9f, m.z, if (g.player.inWater) "mrrow!" else "prrp", 0xFFFFE0B0.toInt()) }
        g.tip("shoulder", "${m.petName} won't set foot in water, so she rides on your shoulder until you're back on dry ground.")
    }
    private fun start(m: Mob) { m.hop = 1f; m.hopX = m.x; m.hopY = m.y; m.hopZ = m.z; if (g.dist2(m.x, m.z, g.player.x, g.player.z) > 60f) m.hop = 0f }
    /** Carries it along; the first moment is a leap. */
    private fun ride(m: Mob, x: Float, y: Float, z: Float, yaw: Float, dt: Float) {
        if (m.hop > 0f) {
            m.hop -= dt / 0.42f; val t = 1f - m.hop.coerceAtLeast(0f)
            m.x = m.hopX + (x - m.hopX) * t; m.z = m.hopZ + (z - m.hopZ) * t; m.y = m.hopY + (y - m.hopY) * t + sin(t * PI.toFloat()) * 0.7f
            m.yaw = atan2(z - m.hopZ, x - m.hopX)
        } else { m.x = x; m.y = y; m.z = z; m.yaw = yaw }
        m.vx = 0f; m.vy = 0f; m.vz = 0f; m.dip = 0f; m.inWater = false; m.noWay = 0f; m.hasGoal = false
    }

    private fun fight(m: Mob) {
        val p = g.player
        val foe = g.mobs.filter { !it.dead && it.type.hostile && g.dist2(it.x, it.z, m.x, m.z) < 144f && g.dist2(it.x, it.z, p.x, p.z) < 324f }.minByOrNull { g.dist2(it.x, it.z, m.x, m.z) } ?: return
        m.hasGoal = true; m.goalX = foe.x; m.goalZ = foe.z
        if (g.dist2(foe.x, foe.z, m.x, m.z) < 2.4f * 2.4f && m.petCd <= 0f) {
            m.petCd = 0.9f; m.attackAnim = 1f
            foe.hp -= 5 + g.level / 2 + bond(m) * 2; foe.hurt = 0.3f; foe.aggro = true
            g.sound(Sfx.HIT, foe.x, foe.z, 1.2f); if (foe.hp <= 0) g.kill(foe)
        }
    }
    private fun purr(m: Mob, d2p: Float, dt: Float) {
        val p = g.player
        if (d2p < 36f && g.mobs.none { it.type.hostile && it.aggro && !it.dead && g.dist2(it.x, it.z, p.x, p.z) < 400f }) g.hp = min(g.maxHp.toFloat(), g.hp + (0.3f + bond(m) * 0.08f) * dt)
        // only a cat who's here with you has anything to tell you, and only about something that means it
        if (hissT <= 0f && d2p < 14f * 14f && abs(m.y - p.y) < 8f && !g.aloft) g.mobs.firstOrNull { it.type.hostile && !it.dead && (it.aggro || g.dist2(it.x, it.z, m.x, m.z) < 15f * 15f) && abs(it.y - m.y) < 9f && g.dist2(it.x, it.z, p.x, p.z).let { d -> d < 484f && d > 64f } }?.let {
            hissT = 75f; g.pop(m.x, m.y + 0.8f, m.z, "hiss!", 0xFFFFB060.toInt())
            g.say("${m.petName} hisses toward the ${g.dirName(it.x - p.x, it.z - p.z)}. Something is coming.")
        }
    }
    private fun fishing(m: Mob, d2p: Float, dt: Float) {
        if (d2p > 200f) return
        if (m.inWater || g.player.inWater) m.skillA -= dt else if (g.rnd.nextFloat() < dt * 0.5f && Sense.drink(g.world, m, g.rnd) != null) m.skillA -= 1.2f
        if (m.skillA > 0f) return
        m.skillA = 150f - bond(m) * 18f + g.rnd.nextFloat() * 30f
        val gem = g.rnd.nextFloat() < 0.05f + bond(m) * 0.01f
        g.give(if (gem) I.GLIMMER else I.RAW_FISH, if (gem) 1 else 1 + (if (bond(m) >= 4) 1 else 0)); love(m, 4); g.sound(Sfx.SPLASH, m.x, m.z); g.bump("otter_fish")
        g.say(if (gem) "${m.petName} dives, and comes up with something that shines." else "${m.petName} dives, and drops a silverfin at your feet.")
    }
    /** Hostiles that reach an animal of yours wound it a little. */
    private fun hurtBy(m: Mob, dt: Float) {
        for (f in g.mobs) if (f.type.hostile && !f.dead && f.aggro && g.dist2(f.x, f.z, m.x, m.z) < 2f && f.attackCd > 0.9f && g.rnd.nextFloat() < dt * 2) {
            m.hp -= f.damage / 2; m.hurt = 0.3f; if (m.hp <= 0) { m.dead = true; forget(m.petName); g.say("${m.petName} has fallen. You will miss them."); return }
        }
    }

    /** Now and then a mother has her young with her. */
    fun family(m: Mob) {
        val n = when (m.type) { MobType.DUSKFOWL -> if (g.rnd.nextFloat() < 0.45f) 2 + g.rnd.nextInt(3) else 0; MobType.BOAR -> if (g.rnd.nextFloat() < 0.35f) 2 + g.rnd.nextInt(2) else 0; MobType.ELK, MobType.RAM, MobType.FOX, MobType.OTTER, MobType.BEAR -> if (g.rnd.nextFloat() < 0.3f) 1 + g.rnd.nextInt(2) else 0; else -> 0 }
        var before = m
        repeat(n) { val k = Mob(m.type, m.x + g.rnd.nextFloat() * 1.6f - 0.8f, m.y + 0.2f, m.z + g.rnd.nextFloat() * 1.6f - 0.8f); k.young = true; k.hp = k.maxHp / 2; k.leader = if (m.type == MobType.DUSKFOWL) before else m; g.mobs.add(k); before = k }
    }
    /** Where the ground opens into Sanctums and Catacombs near you and near home. */
    private fun holes() {
        val out = ArrayList<IntArray>()
        if (!g.worlds.away && !g.deep.active) for ((x, z) in listOf(g.player.x to g.player.z, g.homeX.toFloat() to g.homeZ.toFloat())) {
            val rx = Sanctum.regionOf(floor(x).toInt()); val rz = Sanctum.regionOf(floor(z).toInt())
            for (b in -1..1) for (a in -1..1) Sanctum.of(g.seed, rx + a, rz + b)?.let { s -> if (g.dist2(s.shaftX0 + 2f, s.shaftZ0 + 2f, x, z) < 130f * 130f) out += intArrayOf(s.shaftX0 - 1, s.shaftZ0 - 1, s.shaftX0 + 5, s.shaftZ0 + 5) }
            Dungeon.nearest(g.seed, x, z, g.world.gen, 1)?.let { d -> out += intArrayOf(d.ex - 2, d.ez - 2, d.ex + 2, d.ez + 2) }
            if (!g.hasHome) break
        }
        Sense.holes = out
    }
    private fun hunts(h: MobType, q: MobType) = when (h) { MobType.FOX -> q == MobType.RABBIT || q == MobType.DUSKFOWL || q == MobType.SKINK; MobType.FROSTWOLF -> q == MobType.RABBIT || q == MobType.ELK; else -> false }
    /** Foxes and wolves hunt; what they hunt bolts when it sees them coming. */
    private fun hunting() {
        for (h in g.mobs) {
            if (h.dead || h.tame || h.young || h.inWater || h.type != MobType.FOX && h.type != MobType.FROSTWOLF) continue
            val q = h.prey
            if (q != null) { for (o in g.mobs) if (!o.dead && !o.tame && o.flee <= 0f && hunts(h.type, o.type) && g.dist2(o.x, o.z, h.x, h.z) < (if (o === q) 20f else 36f)) { o.flee = 2.4f; o.scare = h } }
            else if (h.fed <= 0f && h.flee <= 0f && !h.aggro && !h.bait && g.rnd.nextFloat() < 0.07f) h.prey = g.mobs.filter { !it.dead && !it.tame && hunts(h.type, it.type) && (it.type != MobType.ELK || it.young) && abs(it.y - h.y) < 4f && g.dist2(it.x, it.z, h.x, h.z) < 150f }.minByOrNull { g.dist2(it.x, it.z, h.x, h.z) }
        }
    }

    // ------------------------------------------------------------------ calling, sending home, naming
    /** They come running, from wherever they are. */
    fun call(m: Mob) {
        if (m.dead || !m.tame) return
        if (m.type == MobType.STRIDER) { g.callStrider(); return }
        if (g.riding == null && g.aloft) { g.say("Land first. ${m.petName} can't fly."); return }
        m.sitting = false; g.sound(Sfx.CHIME, pitch = 1.8f); val p = g.player
        if (g.dist2(m.x, m.z, p.x, p.z) > 14f * 14f || abs(m.y - p.y) > 6f) { val s = Sense.dry(g.world, m, p.x - cos(g.camYaw) * 3f, p.y, p.z - sin(g.camYaw) * 3f); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.vx = 0f; m.vy = 0f; m.vz = 0f; m.settle(); if (m.herd) { m.homeX = m.x; m.homeZ = m.z } }
        g.say("You whistle, and ${m.petName} comes running.")
    }
    fun sendHome(m: Mob) {
        if (!g.hasHome) { g.say("You have no Hearth to send them to yet."); return }
        if (m === g.mount || m.perch > 0) return
        val a = g.rnd.nextFloat() * 6.283f; val yard = if (m.herd) g.buildings.firstOrNull { it.plan == Plan.PASTURE && it.done } else null
        val s = if (yard != null) Sense.dry(g.world, m, yard.cx + 0.5f, yard.y.toFloat(), yard.cz + 1f) else Sense.dry(g.world, m, g.homeX + 0.5f + cos(a) * 3f, g.homeY.toFloat(), g.homeZ + 0.5f + sin(a) * 3f)
        m.x = s[0]; m.y = s[1]; m.z = s[2]; m.vx = 0f; m.vy = 0f; m.vz = 0f; m.settle(); m.homeX = m.x; m.homeZ = m.z; if (!m.herd) m.sitting = true
        g.say("${m.petName} trots off ${if (yard != null) "to the pasture" else "home, and waits by the Hearth"}.")
    }
    fun rename(m: Mob, to: String) {
        val n = to.trim().take(14); if (n.isEmpty() || n == m.petName || g.mobs.any { it.petName == n && it.tame }) return
        for (k in listOf("bond_", "fed_", "wool_", "born_")) { g.stats.remove(k + m.petName)?.let { g.stats[k + n] = it } }
        m.petName = n
    }
    /** What it's doing and where, for the Journal. */
    fun where(m: Mob): String {
        val d = m.distTo(g.player); val far = if (d < 12f) "beside you" else "${d.toInt()} paces ${g.dirName(m.x - g.player.x, m.z - g.player.z)}"
        return when { m === g.mount -> "carrying you"; m.perch == 1 -> "on your shoulder"; m.perch > 1 -> "in the boat"; m.herd -> (if (inTown(m)) "at home, " else "") + far + (if (m.young) " · still small" else if (product(m)) (if (m.type == MobType.RAM) " · wool ready" else " · eggs ready") else ""); m.sitting -> "waiting, $far"; d < 12f -> "with you"; else -> "on the way, $far" }
    }
    fun heartsOf(m: Mob) = if (m.type == MobType.STRIDER) "" else hearts(bond(m), 5)
    fun helps(t: MobType) = when (t) { MobType.CAT -> "Purrs you well, warns of danger, rides your shoulder over water"; MobType.DOG -> "Fights beside you"; MobType.OTTER -> "Brings you fish near water"; MobType.STRIDER -> "Carries you fast"; MobType.RAM -> "Wool every two days"; else -> "Eggs every day" }

    /** Once a second: who's young, who's hunting, and a word about any wild friend nearby. */
    private fun second() {
        hunting(); holes()
        for (m in g.mobs) {
            if (m.herd) m.young = g.stat("born_${m.petName}").let { it > 0 && g.day - it < 2 }
            else if (!m.tame && !m.dead && friend(m.type) && m.distTo(g.player) < 15f && !g.underground) when (m.type) {
                MobType.CAT -> g.tip("wild_cat", "A wild cat! Rush at it and it bolts, though it tires if you keep after it. The gentle way: hold a fish where it can see, stand still or push the stick only partway, and wait. It comes to you a few steps at a time. When it's close, tap Feed. Two or three meals and it's yours.")
                MobType.OTTER -> g.tip("wild_otter", "A river otter! Hold a fish by the water's edge and stand still: it will swim over to look. Tap Feed when it's close. A tame otter brings you fish.")
                MobType.DOG -> g.tip("wild_dog", "A stray hound! Hold some meat and wait: it will come to you. Tap Feed. Two or three meals and it's yours.")
                else -> {}
            }
        }
    }

    // ------------------------------------------------------------------ words
    fun label(m: Mob): String? = when {
        m.herd -> "${m.petName} · ${if (m.type == MobType.RAM) "ram" else "duskfowl"}  ${hearts(bond(m), 5)}" + (if (product(m)) (if (m.type == MobType.RAM) "  · wool ready" else "  · eggs ready") else "")
        m.tame -> "${m.petName} · ${m.type.title.substringAfterLast(' ').lowercase()}" + (if (m.type == MobType.STRIDER) "" else "  ${hearts(bond(m), 5)}") + "  ${maxOf(0, m.hp)}/${m.maxHp}"
        friend(m.type) || herdKind(m.type) && (m.bait || m.trust > 0f) -> "${m.type.title} · ${m.mood}" + (if (m.trust > 0f) "  ${hearts((m.trust * 3f + 0.4f).toInt().coerceIn(1, 2), 3)}" else "")
        else -> null
    }
    class Note(val x: Float, val y: Float, val z: Float, val text: String, val color: Int, val a: Float)
    /** Small words over animals that matter to you just now. */
    fun notes(): List<Note> {
        if (!g.signs.on) return emptyList()
        val out = ArrayList<Note>()
        for (m in g.mobs) {
            if (m.dead || m.perch > 0 || m === g.mount || !(friend(m.type) || herdKind(m.type))) continue
            val d = m.distTo(g.player); val far = if (m.tame) 6f else 13f; if (d > far) continue
            val t = when {
                m.tame -> m.petName + (if (m.herd && product(m)) (if (m.type == MobType.RAM) "  · wool" else "  · eggs") else if (m.hp < m.maxHp / 2) "  · hurt" else "")
                friend(m.type) || m.bait || m.trust > 0f -> m.mood + (if (m.trust > 0f) "  ${hearts((m.trust * 3f + 0.4f).toInt().coerceIn(1, 2), 3)}" else "")
                else -> continue
            }
            out += Note(m.x, m.y + m.height * (if (m.young) 0.6f else 1f) + 0.35f, m.z, t, if (m.tame) 0xFFFFC8D8.toInt() else if (m.lure > 0.05f || m.calmT > 0f) 0xFFFFE0A0.toInt() else 0xFFD8D8D0.toInt(), 0.85f * (1f - ((d - far + 3f) / 3f).coerceIn(0f, 1f)))
        }
        return out
    }

    // ------------------------------------------------------------------ every dawn
    private fun inTown(m: Mob) = g.hasHome && g.dist2(m.x, m.z, g.homeX + 0.5f, g.homeZ + 0.5f) < g.townRadius().let { it * it }
    /** Your people look after the herd: wool and eggs go to the stockpile, a pasture draws animals, and lambs are born. */
    fun dawn(days: Int = 1) {
        if (!g.hasHome) return
        val home = herd.filter { inTown(it) }
        if (g.npcs.any { !it.following } && home.isNotEmpty()) {
            var wool = 0; var eggs = 0
            for (m in home) if (product(m)) {
                val ram = m.type == MobType.RAM; val n = if (ram) 2 * min(5, (days + 1) / 2) else min(8, days)
                if (g.stockpile.add(if (ram) I.WOOL else I.EGG, n) == n) continue      // no room: it keeps till there is
                if (ram) wool += n else eggs += n; g.stats["wool_${m.petName}"] = g.day
            }
            if (wool + eggs > 0 && days == 1) g.say("Your people bring in " + listOfNotNull(if (wool > 0) "$wool wool" else null, if (eggs > 0) "$eggs egg${if (eggs > 1) "s" else ""}" else null).joinToString(" and ") + " from the herd.")
        }
        val yards = g.buildings.filter { it.plan == Plan.PASTURE && it.done }
        // strays are walked back to their yard
        if (g.npcs.any { !it.following }) for (m in home) yards.firstOrNull { g.dist2(m.homeX, m.homeZ, it.cx, it.cz) < 40f }?.let { b -> if (abs(m.x - b.cx) > 4.6f || abs(m.z - b.cz) > 4.6f) { val s = Sense.dry(g.world, m, b.cx + 0.5f, b.y.toFloat(), b.cz + 1f); m.x = s[0]; m.y = s[1]; m.z = s[2]; m.settle() } }
        for (b in yards) {
            val here = home.count { g.dist2(it.x, it.z, b.cx, b.cz) < 49f }
            if (here < 3 && home.size < 12 && g.rnd.nextFloat() < 0.7f && g.world.ready(b.cx.toInt(), b.cz.toInt())) {
                val t = if (home.count { it.type == MobType.RAM } <= home.count { it.type == MobType.DUSKFOWL }) MobType.RAM else MobType.DUSKFOWL
                val m = Mob(t, b.cx + 0.5f, b.y + 0.05f, b.cz + 1f); val s = Sense.dry(g.world, m, m.x, m.y, m.z); m.x = s[0]; m.y = s[1]; m.z = s[2]
                adopt(m, newName()); g.mobs.add(m)
                if (days == 1) g.say("Your people have brought a ${if (t == MobType.RAM) "ram" else "duskfowl"} to the pasture. They call it ${m.petName}.")
                return
            }
        }
        // two of a kind, well looked after
        if (home.size < 12) for (t in listOf(MobType.RAM, MobType.DUSKFOWL)) {
            val pair = home.filter { it.type == t && !it.young }; if (pair.size < 2 || g.rnd.nextFloat() > 0.3f) continue
            val mum = pair.random(g.rnd); val m = Mob(t, mum.x, mum.y, mum.z); adopt(m, newName()); m.homeX = mum.homeX; m.homeZ = mum.homeZ; m.young = true
            g.stats["born_${m.petName}"] = g.day; g.stats["wool_${m.petName}"] = g.day + 1; g.mobs.add(m)
            if (days == 1) g.say(if (t == MobType.RAM) "A lamb was born in the night. Your people have named it ${m.petName}." else "An egg hatched in the night. The chick is called ${m.petName}.")
            break
        }
        // a cat who loves you leaves something by your boots
        if (days == 1) friends.firstOrNull { it.type == MobType.CAT && bond(it) >= 3 && it.distTo(g.player) < 40f }?.let { c -> if (g.rnd.nextFloat() < 0.45f) {
            val gift = when (g.rnd.nextInt(5)) { 0 -> I.GLIMMER to 1; 1 -> I.FEATHER to 2; 2 -> I.SEEDS to 3; 3 -> I.FLINT to 1; else -> I.RAW_FISH to 1 }
            g.give(gift.first, gift.second); g.say("${c.petName} has left something by your boots, and is waiting to be thanked.") } }
    }
}
