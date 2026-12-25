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
sc ask 3; shot 01_ask; sc closed 1; adb shell input keyevent 4; sleep 1; sc family 4; shot 02_family; adb shell input swipe 800 600 800 200 400; sleep 2; shot 03_family2; sc business 4; shot 04_business; sc closed 1
sc pack 3; shot 05_pack; sc closed 1
sc her 3; shot 06_her; sc marry 3; shot 07_ring; sc closed 1; sc wed 3; shot 08_vows; sc closed 1; sleep 2; shot 09_wedding; sc say 1
sc shopfront 4; shot 10_shop; sc counter 3; shot 11_counter; sc closed 1
sc square 4; shot 12_square; sc kid 8; shot 13_home; sc kid2 3; shot 14_kid; sc closed 1
sc overview 3; shot 15_over; sc eyes 1; sc skim 6; sc up 4; shot 16_skim; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
