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
quick() { adb shell "input tap $1 $2; sleep $4; screencap -p /sdcard/q.png"; adb pull /sdcard/q.png shots/$3.png >/dev/null; }
sc ci_door_TAVERN 12; sc ci_walk_9 3; shot 05doorway; sc ci_walk_7 3; shot 06inside; sc ci_in_CABIN_16 9; shot 09cabin; sc ci_in_HOUSE_18 9; shot 09house; sc ci_in_SHOP_25 9; shot 09shop; sc ci_fps_house 1
sc ci_counter 4; for q in 1 2 3 4 5 6; do quick 1180 276 lit$q 0.$q; done; sc ci_shut 1; sc ci_market 4; for q in 1 2 3 4 5; do quick 1510 262 mk$q 0.$q; done; sleep 4; tap 130 142 2; for q in 2 4 6; do quick 1400 262 sell$q 0.$q; done; sc ci_shut 1; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
