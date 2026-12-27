#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
mem() { adb shell dumpsys meminfo com.spyderrex.sigilwild | grep -E "TOTAL PSS|TOTAL:|Ashmem|Native Heap" | head -4 | sed "s/^/$1 /" >> shots/mem.txt; adb shell top -b -n 1 -H -p $(adb shell pidof com.spyderrex.sigilwild) | grep -i "sigil-\|SoundPool\|spyderrex" | head -12 | sed "s/^/$1 /" >> shots/mem.txt; }
adb shell am start -n $A; sleep 12
adb shell cmd statusbar collapse
tap() { adb shell input tap $1 $2; sleep ${3:-2}; }
sw() { adb shell input swipe $1 $2 $3 $4 $5; sleep ${6:-1}; }
sc start 10; sc play 45; adb shell cmd statusbar collapse; sc tu_yes 4
sc mg_set 5; sc mg_foes_5 5; shot 01hud; sc mg_cast_PYRE_WINTER 3; shot 02fire; sc mg_foes_5 4; sc mg_cast_VENOM_BRAMBLE 2; sc mg_cast_ARC 0.4; shot 03arc; sc mg_say 1
sc mg_foes_5 4; sc mg_cast_GOLEM_PACK 3; shot 04golem; sc mg_foes_5_night 4; sc mg_cast_HERALD_BOREAL_EMBERLING 3; shot 05herald; sc mg_foes_5_night 4; sc mg_cast_MAW_HALO_NOON_CROWN 3; shot 06maw; sc mg_foes_4 4; sc mg_cast_STILL_AEGIS_HIDE 2; shot 07still; sc mg_foes_4 4; sc mg_cast_BEACON_GROVE_TWIN 3; shot 08beacon
sc mg_foes_4 4; sc mg_cast_SPIKE_CYCLONE 1; shot 09spike; sc mg_foes_4 4; sc mg_cast_JUDGE_COMET 1; shot 10judge; sc mg_foes_3 4; sc mg_cast_UNSHAPE_KINSHIP_DREAD_GLASS 2; shot 11hare; sc mg_say 1
sc mg_book_0_BLAZE 5; shot 12book; sc mg_book_0_PHOENIX 3; shot 13unknown; sc mg_book_1 3; shot 14loom; sc mg_book_2 3; shot 15runes; sc mg_book_3 3; shot 16react; sc mg_wheel 3; shot 17wheel; sc mg_altar 3; shot 18altar; sc sp_pick_0 5; shot 19learned; sc sp_pick_1 2
sc mg_foes_3 3; adb shell input swipe 1484 440 1484 440 900; sleep 2; shot 20hold; tap 300 100 1; tap 1484 440 1; shot 21tap; sc mg_say 1
sc mg_ships 14; sc mg_ship_0 6; shot 22prospector; sc mg_ship_1 5; shot 23builder; sc mg_ship_2 5; shot 24warship; sc mg_page 4; shot 25page; sc mg_table 3; shot 26table; sc mg_dig 3; shot 27dig; mem end
sc nowp 1; adb shell input keyevent 3; sleep 4; adb shell am start -n $A; sleep 5; shot 28back
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
