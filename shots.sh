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
sc tu_to_put 4; sc tu_down 2; shot 01put; tap 1190 640 4; sc tu_say 1; shot 02put; sleep 5; sc tu_stand 4; shot 03tools; sc tu_say 1; tap 1348 506 4; sc tu_say 1; shot 04axe; tap 1395 266 3; shot 05pick; tap 1395 266 4; sc tu_say 1; shot 06done
sc tu_to_grass 3; sc tu_home 5; sc tu_to_store 5; sc tu_stand 4; shot 07store; sc tu_say 1; tap 1348 506 4; shot 08dialog; sc tu_yes 4; shot 09chest; sc tu_say 1; tap 1300 45 2; tap 1555 45 4; sc tu_say 1; shot 10after
sc tu_to_cabin 5; tap 1206 38 4; tap 1493 334 4; shot 11plan; sc tu_down 3; sc tu_say 1; shot 12plan
sc tu_to_meet 30; sc tu_stand 3; shot 13meet; sc tu_say 1; mem end
sc nowp 1; adb shell input keyevent 3; sleep 4; adb shell am start -n $A; sleep 5; shot 14back
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
