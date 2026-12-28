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
sc cv_set 6; sc cv_away_9 9; shot 01away; sc cv_settings 3; tap 360 800 1; shot 02settings; sc cv_colonies_9 4; shot 03cities; sc cv_colonies_18 4; shot 04colonies; sc cv_cart 4; shot 05cart; sc cv_nocart 1; sc cv_map 5; shot 06map
sc cv_go_2_out 14; shot 11hermit; sc cv_go_2_in 9; shot 12hermitin; sc cv_talk 3; shot 13talk
sc cv_go_11_out 14; shot 14lantern; sc cv_go_11_in 9; shot 15lanternin; sc cv_talk 3; shot 16lanterntalk; sc cv_shut 1; mem folk
sc cv_go_12_in 14; shot 17slow; sc cv_go_13_in 14; shot 18hark; sc cv_zoom_60 4; shot 19harkzoom; sc cv_zoom_0 1
sc cv_go_1_in 14; shot 20glow; sc cv_go_7_out 12; shot 21crystalout; sc cv_go_7_in 9; shot 22crystal; sc cv_go_8_in 14; shot 23sleeper; sc cv_sleep 9; shot 24sleeper2
sc cv_go_6_in 14; shot 25painted; sc cv_paint 3; shot 26paint; sc cv_go_4_in 14; shot 27hideout; sc cv_go_5_in 14; shot 28nest; sc cv_go_0_in 14; shot 29den; mem caves; sc cv_fps_a 1
sc cv_world_EMBER 18; sc cv_shut 2; sc cv_go_3_out 12; shot 31ember; sc cv_go_3_in 9; shot 32emberin; sc cv_world_DUST 18; sc cv_shut 2; sc cv_go_9_out 12; shot 33dust; sc cv_go_9_in 9; shot 34wreck; sc cv_fps_b 1; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
