#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc city 20; sc closed 1
sc newtown 16; sc closed 1; sc say 1
sc family 4; adb shell input swipe 800 600 800 100 300; sleep 1; adb shell input swipe 800 600 800 100 300; sleep 2; shot 01_family; sc business 4; adb shell input swipe 800 200 800 600 300; sleep 2; shot 02_business; sc closed 1
sc her 3; adb shell input swipe 1300 560 1300 200 300; sleep 2; shot 03_her; sc marry 3; shot 04_ring; sc closed 1; sc wed 3; sc closed 1; sleep 1; shot 05_wedding
sc school 6; shot 06_school; sc tower 6; shot 07_tower; sc child 4; shot 08_child; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
