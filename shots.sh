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
sc nowp 3
sc start 8; sc play 50; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc sea_set 3; sc clr 5; sc nowp 1
s() { sc $1 ${3:-10}; shot $2; mem $2; }
sc sea_port 28; sc sea_port 12; sc clr 3; shot 01port
sc sea_rig_SEAOIL 40; sc sea_rig_SEAOIL 20; sc clr 2; shot 02rig; mem 02rig; sc sea_rig_FISHERY 36; sc clr 2; shot 03fish; sc eyes 4; shot 04fisheyes
sc sea_ship_1 16; sc sea_aboard 5; shot 05ship; sc sea_sub_deep 62; sc sea_stop 3; shot 06deep; mem 06deep
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
