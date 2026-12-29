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
adb shell getprop | grep "dalvik.vm.heap" > shots/mem.txt
sc metro 1; for q in 1 2 3 4 5 6; do shot load$q; sleep 1; done; sleep 60; adb shell cmd statusbar collapse; shot back; sc ci_heap_loaded 1; sc ci_shut 2; sc ci_set 4; shot play1
sc ci_zoom_250 1; sc ci_world 1; shot map1; sleep 2; shot map2; sc ci_heap_map 1; sc ci_zoom_60 2; shot map3; sc ci_zoom_90 2; shot map3b; sc ci_zoom_25 2; shot map4; sc ci_zoom_15 2; shot map5; sw 900 300 500 300 300 1; shot map6; sc ci_zoom_800 2; shot map7; sc ci_zoom_250 4; sc ci_heap_mapped 1; mem map
sc ci_shut 2; sc ci_city_45 4; shot city; sc ci_shut 1; sc ci_home 6; shot play2; sc ci_heap_before 1
sc ci_away 1; for q in 1 2 3 4; do shot away$q; sleep 1; done; sleep 30; shot back2; sc ci_shut 5; shot play3; sc ci_heap_after 1; adb shell input keyevent HOME; sleep 6; adb shell am start -n $A --activity-single-top; sleep 10; shot play4; sc ci_heap_end 1; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
