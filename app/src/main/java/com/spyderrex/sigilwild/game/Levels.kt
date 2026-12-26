package com.spyderrex.sigilwild.game

/**
 * How loud everything is next to everything else. The sounds came from many hands and were anything from a whisper to a shout;
 * each was measured the way an ear hears it, and these bring it to where it belongs: footsteps and clicks far down, work and voices
 * in the middle, a fanfare or a falling tree on top, and all of it under the music. Made by a script, one number for each file.
 */
object Levels {
    private val table = """
hit 1.00 1.00 1.00 1.00 1.00
crit 1.00 1.00 1.00 1.00 1.00
swing 0.69 0.65 1.00 0.99
bow 0.54 0.51
bolt 0.77 0.61 0.48
hurt 0.55 0.71 1.00 0.89 0.75
mob_die 0.45 0.46 0.58 0.46
pickup 0.72 0.48 0.75 0.58
break 0.47 0.60 0.40
place 1.00 1.00 1.00 1.00 1.00
chest 0.30 0.85
cast 0.35 0.45 0.37 0.34 0.33 0.40
level 0.47 0.49 0.50
eat 0.59 0.44 0.49 0.47 0.53
splash 0.60 0.41 0.34 0.68 0.39
door 0.62 0.44 0.47 0.48 0.46
urn 0.59 0.53 0.34 0.43 0.49
roar 1.00 1.00 0.47 0.70 0.96
step_soft 1.00 0.78 0.79 1.00 1.00
step_hard 1.00 1.00 0.97 1.00 0.99
block 1.00 1.00 1.00 1.00 1.00
click 1.00 0.97 0.98
zombie 0.53 0.51 0.49 0.48 0.50 0.45
quest 0.71 0.62 0.39 0.57
talk 0.79
coins 0.67 0.46 1.00 0.49 0.58
loot 0.48 0.46 0.71 0.62
thunder 1.00 0.69
chime 0.18
buzz 0.64
paddle 0.47 0.50 0.64 0.34
slash 0.52 0.59 0.57 0.46 0.48
clang 0.64 0.65 0.64 0.60 0.59
metal 0.52 0.46 0.53 0.51 0.49
place_wood 1.00 1.00 0.92 1.00 1.00
place_stone 0.62 0.54 0.64 0.79 0.85
place_glass 0.48 0.47 0.49 0.49
chest_close 0.57 0.77
fanfare 0.37 0.44 0.45
victory 0.39 0.44
drink 1.00 0.60 0.50 0.82 0.66
pour 0.37 0.46
door_close 0.65 0.58 0.49 0.72 0.47
gate 0.36 0.46 0.33
glass 1.00 1.00 1.00 0.69 1.00
roar_big 1.00 0.83 1.00 1.00
step_sand 0.49 0.52 0.45 0.41 0.43 0.46
step_snow 0.82 1.00 1.00 1.00 1.00
step_wood 1.00 1.00 1.00 1.00 1.00
step_metal 0.64 0.63 0.65 0.87 0.84 0.69
step_wet 0.46 0.40 0.48
equip 0.51 0.39 0.72 0.78 0.54
draw 0.50 0.39 0.51 0.52 0.50
chop 0.60 0.49 1.00 0.54 0.87
mine 1.00 1.00 1.00 1.00 1.00
dig 0.43 0.42 0.27
rustle 0.38 0.45 0.44 0.42
wood_break 1.00 0.67 0.45 0.56
rock_break 0.67 0.58 1.00 0.73
timber 0.50 0.49 1.00
treefall 0.95 0.89 0.50
thud 0.50 0.57 0.92 0.47
stones 0.52 0.60 1.00 1.00
fire 0.40 0.41 0.43 0.39 0.39
ice 1.00 1.00 0.31 0.72
heal 0.35 0.33 0.37 0.37 0.31
portal 0.97 0.41 0.44 0.60
ward 1.00 1.00 0.91 0.99
warp 1.00 0.31
launch 0.56
thrust 1.00 1.00 0.99 1.00
laser 0.74 0.58 0.54 0.56 1.00
laser_big 0.99 1.00 0.99 0.99 0.99
laser_foe 0.58 0.76 0.52 0.45 0.50
explode 1.00 0.81 0.57 1.00 1.00
boom 1.00 1.00
cannon 1.00 0.54 0.77 0.65
sci_door 0.43 0.48 0.52
computer 0.45 0.54 0.56 0.55
alarm 0.41 0.38
page 0.60 0.38 0.52
book 0.75 0.68 0.62
map 0.58 0.40
menu_open 0.95 0.76 0.75
menu_close 0.98 0.74 0.77
ok 0.81 0.46 0.53
no 0.83 1.00 1.00
hammer 0.75 0.92 0.66 0.64 0.58
anvil 0.55 0.45
saw 0.60 1.00
steam 0.53 0.50 0.60 0.72
drill 0.46 0.57 0.50
whistle 0.32 0.34
bell 0.57 0.64 0.49
gong 0.41 0.69
drums 1.00
cheer 0.43 0.30
hearts 0.73 0.70 0.79 0.74
baby 0.43 0.31
giggle 0.72 0.43 0.90
cat 0.33 0.57 0.85 0.35
purr 0.60 0.47
dog 0.57 0.77 0.55 0.59
whine 0.81
wolf 0.57 0.90 0.49 0.36
howl 0.30 0.38 0.59
boar 0.79 0.33 0.31 0.33
bear 0.35 0.31 0.25 0.22
sheep 0.34 0.27 0.34 0.32
fowl 0.55 0.55 0.43 0.48
frog 0.44 0.47 0.51 0.47 0.48
owl 0.38 0.86 0.45
crow 0.35 0.35
bird 0.76 0.82 0.78 0.75 0.60
gull 0.53 1.00 0.45 0.43
elk 0.36 0.35
horse 0.33 0.33
hiss 0.48 0.44 0.46 0.54
bug 0.35 0.44 0.41 0.39 0.48 0.39
wings 1.00 1.00 0.48
ghost 1.00 1.00 0.34 0.57
goblin 0.28 0.30 0.32 0.30 0.27
bones 0.45 1.00
monster 0.30 0.33 0.29 0.26 0.29 0.28
slime 0.51 0.52 0.52 0.44 0.44
robot 0.39 0.61 0.69
alien 0.39 1.00 0.78 1.00 1.00 1.00
cute 0.71 0.61 0.63 0.54 0.47 0.59
stomp 1.00 0.86
hum 0.87 0.96 0.98
clock 1.00 1.00 1.00 1.00
lamp 0.80 0.65 1.00
fuse 1.00
sonar 1.00
whale 0.95 0.95 0.96
bubbles 0.96 0.97 0.96
creak 0.95 0.95
"""
    /** For each of [Sfx.names], one number for each way it can sound. */
    val fx: Array<FloatArray> = table.trim().lines().associate { l -> l.split(' ').let { p -> p[0] to FloatArray(p.size - 1) { p[it + 1].toFloat() } } }.let { m -> Array(Sfx.names.size) { m[Sfx.names[it]] ?: floatArrayOf(0.4f) } }
    fun of(id: Int, k: Int) = fx.getOrNull(id)?.getOrNull(k) ?: 0.4f

    private val places = mapOf("rain" to 0.7f, "storm" to 0.78f, "gale" to 0.72f, "birds" to 0.85f, "night" to 0.85f, "crickets" to 0.85f, "sea" to 0.85f, "stream" to 0.85f, "wind" to 0.85f)
    val bed = FloatArray(Bed.COUNT) { places[Bed.names[it]] ?: 1f }

    /** The music slider: halfway along is already most of the way up. */
    fun music(slider: Float): Float { val u = 1f - slider.coerceIn(0f, 1f); return 1f - u * u * kotlin.math.sqrt(kotlin.math.sqrt(u)) }
    /** Two of the oldest tunes were mastered louder than the rest. */
    fun tune(id: String) = when (id) { "day" -> 0.84f; "space" -> 0.87f; else -> 1f }
}
