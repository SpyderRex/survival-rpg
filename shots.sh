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
sc nowp 3; sc nowp 1; shot 00title
sc music 4; shot 01music; sc listen 5; shot 02listen; sc nowp 1; sc listen 3; sc nowp 1; sc leaveout 2; sc nowp 1; sc nowp 1; adb shell input tap 620 60; sleep 2; shot 02thanks; sc leaveout 2; sc shut 2
sc start 8; sc play 50; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc nowp 1
sc settings 4; shot 03settings; sc music 3; adb shell input swipe 900 600 900 200 300; sleep 2; shot 04music; sc shut 2; sc nowp 1
sc city 25; sc closed 1; sc nowp 1; shot 06city; sleep 20; sc nowp 1; sc nowp 1
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
