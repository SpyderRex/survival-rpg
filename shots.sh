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
sc nowp 1; shot 00title
sc music 4; shot 01music; sc listen 5; shot 02listen; sc nowp 1; sc listen 3; sc nowp 1; sc leaveout 1; sc shut 2
sc start 8; sc play 50; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc nowp 1; mem start
sc settings 4; shot 03settings; sc help 3; shot 04help; sc shut 2; sc nowp 1
sc mob3 3; sc nowp 1; sc nowp 4; sc nowp 1; mem fight; sc nowp 30; sc nowp 1; shot 05play
sc city 25; sc closed 1; sc nowp 1; mem city; shot 06city
sc spset 6; sc closed 1; sc lift 12; sc nowp 1; mem space; shot 07space
sc audiotest 90; sc nowp 1; mem end; sleep 60; sc nowp 1; sc nowp 1
adb shell input keyevent KEYCODE_HOME; sleep 5; adb shell am start -n $A; sleep 6; sc nowp 1
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
