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
sc ng_set 6; sc ng_look_18_60_-10 6; shot 01day; sc ng_fps_day 1; sc ng_look_3_20_5 4; shot 02morning; sc ng_look_47_314_8 4; shot 03dusk; sc ng_look_62_60_-12 4; shot 04night; sc ng_look_20_60_10_storm 5; shot 05storm
sc ng_sea_16 16; shot 06sea; sc ng_fps_sea 1; sc ng_look_47_0_-8 3; sc ng_look_46_314_-10 4; shot 07seadusk; sc ng_set 4
sc ng_zoo_96-97-98-99-100 3; shot 08zooa; sc ng_zoo_101-102-103-104-105 3; shot 09zoob; sc ng_zoo_106-107-108-109-110 3; shot 10zooc; sc ng_zoo_112-114-115-116-117_night 3; shot 11zood; sc ng_unpause 1
sc ng_haz 1.2; shot 12haz; sc ng_haz_night 1.6; shot 13haznight; sc ng_fight_112 5; shot 14chandler; sc ng_fight_113 4; shot 15toller; sc ng_fight_114 3; shot 16loom; mem fight
sc ng_menu 3; shot 17menu; sc ng_red 4; sc ng_look_60_60_-10 4; shot 18red; sc ng_trial_1 14; shot 19ring; sc ng_wave 5; shot 20wave; sc ng_fps_wave 1
sc ng_die 1; shot 21fall; sleep 8; shot 22woke; sc ng_bundle 6; shot 23bundle; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
