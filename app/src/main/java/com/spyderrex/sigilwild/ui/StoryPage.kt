package com.spyderrex.sigilwild.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** What this is, where it all comes from, and how to go about it: for reading before you start, or on a rainy day. */
@Composable
internal fun StoryMenu(vm: GameVM) {
    var tab by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0E12)))
    FullPanel("Sigilwild", onClose = { vm.closeMenu() }) {
        Row { for ((i, n) in listOf("The game", "The story", "How to play", "Everything, in detail").withIndex()) Text(n, color = if (tab == i) Gold else Dim, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, fontSize = 15.sp, modifier = Modifier.clickable { vm.audio.click(); tab = i }.padding(horizontal = 12.dp, vertical = 9.dp)) }
        val sc = rememberScrollState(); LaunchedEffect(tab) { sc.scrollTo(0) }
        Box(Modifier.fillMaxSize().verticalScroll(sc), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 660.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                when (tab) {
                    0 -> Pages(ABOUT, false)
                    1 -> { Text("As it's told round fires. It stops at the morning you wake, and gives away nothing you'll find out for yourself.", color = Dim, fontSize = 13.sp, fontStyle = FontStyle.Italic, lineHeight = 18.sp); Pages(STORY, true) }
                    2 -> Pages(BASICS, false)
                    else -> Text(HELP, color = Bone, fontSize = 14.sp, lineHeight = 20.sp, fontFamily = FontFamily.Serif)
                }
                if (tab < 3) Row(Modifier.padding(top = 18.dp, bottom = 26.dp)) { CardButton(listOf("Read the story", "How to play", "Everything, in detail")[tab], Gold) { vm.audio.click(); tab++ } } else Spacer(Modifier.height(26.dp))
            }
        }
    }
}

/** Lines that begin with # are headings; ones that begin with · are things in a list. */
@Composable
private fun Pages(text: String, tale: Boolean) {
    for (p in text.trim().split("\n")) { when {
        p.isBlank() -> Spacer(Modifier.height(if (tale) 9.dp else 6.dp))
        p.startsWith("# ") -> { Spacer(Modifier.height(16.dp)); if (tale) Box(Modifier.width(54.dp).height(1.dp).background(Color(0x88E8C46A))); Text(p.drop(2), color = Gold, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = if (tale) 20.sp else 17.sp, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)) }
        p.startsWith("· ") -> Row(Modifier.padding(vertical = 3.dp)) { Text("·", color = Gold, fontSize = 15.sp, modifier = Modifier.width(14.dp)); val k = p.drop(2); val i = k.indexOf(": "); if (i in 1..34) Column { Text(k.take(i), color = Color(0xFFF2E6C8), fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(k.drop(i + 2), color = Bone, fontSize = 14.sp, lineHeight = 20.sp) } else Text(k, color = Bone, fontSize = 14.sp, lineHeight = 20.sp) }
        else -> Text(p, color = Bone, fontFamily = if (tale) FontFamily.Serif else FontFamily.Default, fontSize = if (tale) 16.sp else 14.sp, lineHeight = if (tale) 25.sp else 20.sp)
    } }
}

private const val ABOUT = """
Sigilwild is an endless world to survive in, build on, and one day leave.

It begins as a survival game: you, a field, and about ten minutes of daylight. It turns into a role-playing game, with magic and gear and labyrinths, and then into a game about towns, because people keep turning up at your fire. After that there's a sky to see to.

# What you'll do
· Stay alive: Gather, hunt, fish and cook. Keep warm. Be somewhere with a light in it by dark.
· Build: A hut, then a house, then a village. People come to live in it, and after a while they build without you, until there are streets and trains and towers.
· Explore: The land has no edge. There are forests, glass deserts, marshes, mountains and oceans, with ruins and strangers all through them, and caves in the hills with people living in them.
· Fight: In real time, with blades, bows, axes, wands and spells. Dodge, look for weak spots, and find better gear.
· Work things out: The Weavers' labyrinths are full of puzzles, and there are riddles all over the wild.
· Meet people: They have names, trades and opinions. Some will travel with you. You can fall in love, marry and raise a family, or never bring it up.
· Leave: Ships, other worlds, other peoples, other stars. Everything you can do at home, you can do out there.

# How it goes
· The first evening: Wood, tools, a fire, a roof. Then a long night with things walking about in it.
· The first few days: A Hearth of your own, the first people to share it, and the first stairs going down.
· After that: A village, then a town. Better gear, stranger places, more spells. A horse, if you count something with feathers.
· Later: Cities joined by roads and rail. Rivals, treaties and trade. Something falls out of the sky, and there's somebody in it.
· Much later: Other worlds, with towns of yours on them, and ships going round between them that you never had to ask for.

# What to expect
· It doesn't end: There's a story to follow, about the nine Weavers and the Sigils they left, and it finishes. The world doesn't, and there are sixty-three more Sigils in it that nobody carved.
· It waits for you: Nothing has to be done today, and nothing is lost by putting it off.
· Falling isn't the end: You wake at your Hearth. Some of what you were carrying may be waiting for you where you fell. How much is up to you: it's part of the difficulty.
· Your people are safe: Towns can be raided, and lose some of their stores. Nobody who lives in one is ever killed.
· It carries on: Your towns grow and work while you're away from them, and even while the game is closed. They'll tell you all about it.
· As hard as you like: Peaceful, Easy, Normal or Hard. Change it whenever you want, in Settings.
· Nothing to buy: No ads, no timers to pay your way past, no account. It doesn't need a connection.
· It saves itself: Every minute or two, and whenever you leave. There's room for four games.

It's a big game. You don't have to do all of it, or do it in any order. If you only ever want a cabin by a lake and a cat, that's a perfectly good way to play.
"""

private const val STORY = """
# The Nine

Before there was a world there was thread, a great deal of it, and nobody had asked it to be anything.

No one can tell you where the Nine came from. They had a Loom with them as big as a hillside, and they sat down at it the way people sit down to supper, and when they got up again there was a river. They thought it looked lonely. So they sat down again.

Each of them had a way with thread that the others hadn't. Lumen wove light, and was always the first one up. Kindle wove fire, and hearths to keep it in. Mend went round afterward, putting right whatever the others had done in a hurry. Stride wove the wind, and never once finished a cup of tea. Root wove everything that stays where it is. Rime wove winter, and wouldn't hear a word against it. Sight could see what a thing was going to be before it was woven, and was tactful about it. Ward drew the edges: doors, shores, the place where the field stops and the wood begins.

And Unmake, who was the youngest, was given the shears. Somebody has to cut the thread, or nothing's ever finished.

# The Woven Age

For a long time it was a good place to live.

There were people in it by then. They may have been woven, or they may just have turned up; they've never been able to agree. The Nine walked about among them, and there are inns that will still show you the chair. If a bridge came down in the night it was back by morning. If a village wanted a hill on its north side, to keep the wind off, somebody would go and ask, and there'd be a hill.

There were cities, with lamps that burned aether, and towers built so that the wind would play them. There were roads you could start down in spring and still be on at harvest. And under certain hills, inside rings of standing stones, the Nine made rooms of their own, where they kept what they couldn't carry about in their heads. These were the Sanctums. They put labyrinths in front of them, because they were fond of puzzles, and because they didn't like to be interrupted.

# The night the singing stopped

It was an ordinary evening. Everybody whose grandmother was there says so. The lamps were lit. Somebody was burning the onions.

The Nine used to sing while they worked. People had lived with it so long that no one could have told you it was there. Then it wasn't, and every dog in the world sat up.

In the morning a few of them went to look. There were nine stools, pushed back from the Loom quite neatly, and nine cups, still warm. There was nobody there.

And the Loom was still going.

Ask why at any fire, and you'll be told. They quarreled. They were called away. They were tired, a world being a heavy thing to hold. They died, and nobody has liked to say. There are people called the Gray Pilgrims who set out three generations ago to walk to the place where the Weavers are sleeping, and ask. The place moves. So they're still walking.

The answer was written down. It's in the Sanctums, in the Weavers' own hands, behind doors that won't open for anybody.

# A Loom with no one at it

A loom that runs by itself has no way of knowing when it's done.

The land used to have an edge, and the edge had a railing. Now past the last village there's a forest, and past the forest there's a desert of green glass, and after that marsh, and mountains, and snow, and another forest that wasn't there on Tuesday. It's all quite real. You could walk for the rest of your life, and it would go on being woven a step or two ahead of your boots.

A good deal of it's beautiful. Some of it's wrong. There were trees that came up already on fire. There was a river that ran uphill, and was very hard on the people who lived at the top. A man in the east woke to find that his house had been woven twice, side by side, and that there was somebody in the other one who looked like him and wouldn't meet his eye.

And out at the edges, where the weave is loosest, things began to come through that hadn't been meant as anything at all.

# The unraveled

They walk at night. People call them Hollows, for what you see if you get close enough to look in. They come when the light goes, and when it comes back they burn. They aren't clever. They come toward a lit window the way moths do, and they don't know how to knock.

There are worse things than Hollows. There are things in the caves with too many legs. There are bones that have kept their armor on. There are the ones that glow violet, who remember who they used to be, and have never forgiven it. And there's a story about one, a long way down, that wears a crown made of other people's names.

The great cities went in about a year. Nobody conquered them. Their walls came undone, stitch by stitch, with the watch still standing on them. If you come across a tower in a wood, with half a stair and no roof, that's how far it had got.

# The ones who stayed

People are stubborn, though.

They found that a fire helped. Then they found that a certain sort of stone, kindled in a certain way, helped a great deal more, and that nothing unraveled would come within thirty paces of it. They say that's Ward's doing. When there was only one town left, she walked all the way round it, dragging a stick, and told the dark: not here. Wherever anybody lights a Hearth and means to stay by it, the line's still there.

So there are people. They're camped in the wild in twos and threes and fives, and they'll tell you they're only stopping for the night. Some of them have been stopping for the night for six years. They've got a trade each, and most of them have got a cough, and what they'd like, if anybody asked, is a chimney.

There are peddlers, who'd go anywhere. There's the Lamplighter, tall and pale, who walks about after dark with a lantern that has no wick, looking for whoever's lost. There are the Thread-Cutters, in their red hoods, who worked out that if the world was coming to pieces they might as well have the good ones.

And a long way off there are four realms that have got back on their feet. The Sunward League counts things. The Veiled Court knows things, and wishes you'd ask. The Iron Compact makes things, most of them sharp. The Ashen Crown has a king who lost his country to the Loom, and has decided on somebody else's.

# What's overhead

There used to be threads between the worlds.

Hardly anyone remembers that. The Nine had woven other worlds before this one, and hung them round the same two suns, and round other suns a long way out, and tied them all together so that you could go from one to the next like going next door. The Selenai used to come for the singing. The Grumm came for the beer. It wasn't thought of as the sky. It was where your cousins lived.

Then something began to cut the threads. It goes about in black ships, without a sound, and when it's been past a world, that world's on its own; and in a generation or two it thinks it always has been. The few who've met it and got away call it the Shear. As far as anybody can make out, it isn't angry. It thinks everything would be tidier apart.

So on a clear night, when you look up, there are lights. On a good many of them there's somebody looking back, who's been told there isn't anyone here.

# What's underneath

There are gates, in old places, that all open onto the same stairs.

People who've gone down them tell you odd things: rooms that weren't there yesterday, and a way back up that was longer than the way down. Nobody's found the bottom. The Pilgrims won't talk about it. The Lamplighter will, if you ask her nicely, but all she says is that she's never had enough oil.

# You

You wake beside a cold hearth, in the morning, in an ordinary field.

You don't know your name. You'll think of one. You've a stone blade, a hat, a coat that nearly fits, some bread, and a blanket that somebody must have put over you. And there's a light in your chest: a single thread of it, very fine and very bright, about where you'd put your hand if you were promising something. It doesn't hurt. Near a ring of mossy stones, it pulls a little, downward.

Nobody can tell you what it's for. The old ones go quiet when they see it. One of them took his hat off.

There's a wood over there, and a stream, and the sun's well up. You've got until dark.

What comes after that hasn't been woven yet.
"""

private const val BASICS = """
Hold the phone sideways. When you start a new game, a small light called Glim offers to show you how it all works, one thing at a time, while you play. (It's in Settings too, under Lessons.) After that, a card at the top left always says what to do next. Here's enough to begin with.

# Your hands
· Left thumb: The stick walks. Push it all the way to run, and only partway to creep.
· Right thumb: Drag anywhere to look around. Pinch to see the land from high above.
· Tap anything: A tree to chop it, a stone or a bush to pick it, an animal or a Hollow to go for it, a person to talk, a chest or a door to open it, the ground to walk there.
· Strike: The big button. Hold it to chop, dig or fight whatever's in the middle of the screen.
· The green button: It changes its name to whatever you could do just now: Talk, Open, Climb, Drink.
· Quick: At the bottom left. Food, drink, tools and things to place, ready to hand.
· Along the top: Pack is what you're carrying. Craft makes things. Build puts up whole buildings. Hero is your gear and skills. Spells is your magic. Quests opens the Journal.

# Your first day
· Get wood: Tap a tree. Every kind falls the same way, and gives you logs.
· Make a Workbench: Open Craft. Logs make planks, planks make sticks and a Workbench. Put it down and tap it.
· Make tools: An axe, a pickaxe, a sword. Loose stones and sticks are lying about everywhere.
· Eat and drink: Berries are safe. Look down at water, and the green button says Drink. Cook meat before you eat it.
· Be ready for dark: Torches and a campfire keep Hollows off. A Lean-to Tent, from the Build menu, gives you somewhere to sleep until morning.
· If you aren't sure what's next: Look at the card at the top left, and tap Show me. A blue line leads the way.

# Your first home
· Make a Hearthstone: Cobblestone, logs and plant fiber, in Craft. Set it down near water and trees, with room round it. Nothing unraveled comes near a Hearth, and it's where you wake if you fall.
· Light it near a camp: Anyone camped within 220 paces sees the smoke, and comes to live with you.
· Find more people: Tap your Hearth and ask who's been seen out there.
· Put up buildings: Build has cabins, farms, wells and much more. Choose one, point at the ground, and tap Build here. Your people help.
· Let them get on with it: Anyone who lives at your Hearth finds work to do. They gather, carry and build, starting with a roof. Tap the Hearth to say what you'd like first.
· Use the stockpile: Tap the Hearth. Whatever's in it, or in chests nearby, counts when you craft and build.

# Staying alive
· Life, food, water, warmth: They're at the top left. When one of them is low, see to it. You can't starve to death on Peaceful or Easy.
· Will: The purple bar. Spells use it, and it comes back by itself.
· Dodge: A red mark shows over anything that's about to swing. Roll just as it does, and it loses its footing. Nothing can touch you while you roll.
· Marks on the ground: They fill up, and when they're full, something lands there. Be somewhere else.
· If you fall: You'll wake at home. What you left behind is marked on your map, with a thread of light over it. Go back for it, or ask at the Hearth for somebody to fetch it.
· Better gear: Wear it from your Pack. The color shows how fine it is.

# Going down
Rings of mossy pillars mark the Sanctums. Take torches, food and a weapon. A thread of light shows the way, the little map keeps track of where you've been, and the puzzle at the end explains itself. At the bottom there's an altar, and a Sigil: a new spell, for good.

# Getting on
· A village: Five people, three homes, a farm and a well.
· Further than that: The Journal's Cities page shows what each town still wants.
· Getting about: Tame a Strider, build an airship or a skimmer, ride the trains, or step through a Waygate.
· Look in the hills: There are caves you can walk into. Ask at your Hearth, and somebody will know of one.
· Something will fall out of the sky: Go and look. That's how the rest of it starts.

# When you're stuck
· What do I need, and where is it?: Journal, then Needs.
· Where is that place?: Open the map, tap a place in the list, and follow the blue line.
· I'm in a hole: Push against the wall, and you'll climb. If that won't do it, Settings has a button that says I'm stuck: take me home.
· Anything else: The next page has all of it.
"""
