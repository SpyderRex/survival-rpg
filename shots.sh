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
sc realmset 6; sc closed 1; sc cities 4; shot 01_cities; adb shell input swipe 700 600 700 200 400; sleep 2; shot 02_cities2; sc closed 1
sc realms 4; shot 03_realms; adb shell input swipe 700 600 700 200 400; sleep 2; shot 04_realms2; adb shell input swipe 500 550 500 200 600; sleep 2; shot 05_realms3; adb shell input swipe 600 600 600 150 400; sleep 2; shot 06_realms4; sc closed 1
sc capital 45; sc closed 1; shot 07_capital; sc turn 3; shot 08_capital2; sc turn 3; shot 09_capital3; sc say 1; sc leave 6
sc beast2 18; sc closed 1; sc face 1; shot 10_wyrm; sleep 3; sc face 1; shot 11_wyrm2; sleep 5; sc face 1; shot 12_wyrm3; sc leave 6; sc closed 1
sc beast3 22; sc closed 1; sc face 1; shot 13_hill; sleep 3; sc face 1; shot 14_hill2; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
