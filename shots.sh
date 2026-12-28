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
sc metro 40; adb shell cmd statusbar collapse; sc ci_set 5; sc ci_home 12; shot 00start
sc ci_world 5; shot 01world; sc ci_city_45 6; shot 02city; sc ci_city_24 5; shot 03cityfar; sc ci_city_110 5; shot 04citynear
sc ci_city_45 5; tap 1262 214 2; shot 05tapchip; tap 500 330 2; shot 06taphere; tap 640 420 2; shot 07taphere
sc ci_shut 1; sc ci_go_Teahouse 3; sc ci_face 3; shot 08way; sc ci_city_60 5; shot 09waymap; sc ci_shut 2
sc ci_door_TAVERN 12; shot 11door; sc ci_walk_12 3; shot 12inside; sc ci_walk_6 2; shot 13inside; sc ci_fps_tavern 1
sc ci_in_HOUSE_18 8; shot 14house; sc ci_in_TOWNHALL_30 8; shot 15hall; sc ci_in_ARCOLOGY_40 8; shot 16arcology; sc ci_in_SHOP_16 9; shot 17shop; sc ci_fps_shop 1; mem rooms
sc ci_counter 4; shot 18counter; tap 1180 276 0; shot 19bought; tap 1180 276 1; tap 1180 276 0; shot 20bought3; sc ci_shut 1; sc ci_market 4; shot 21market; tap 1510 262 0; shot 22marketbuy; tap 130 118 2; shot 23sell; tap 1480 205 0; shot 24sold; sc ci_shut 1; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
