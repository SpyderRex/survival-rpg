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
sc realmset 6; sc closed 1; sc realms 4; shot 01_realms; adb shell input swipe 800 600 800 150 300; sleep 2; shot 02_realms2; adb shell input swipe 800 600 800 150 300; sleep 2; shot 03_realms3; sc closed 1
sc audience 3; shot 04_audience; sc closed 1; sc map 4; shot 05_map; sc closed 1
sc lineup 3; shot 06_lineup; sleep 5
sc capital 40; sc closed 1; shot 07_capital; sleep 6; shot 08_capital2; sc say 1
sc gates 22; shot 09_gates; sc attack 5; sc face 1; shot 10_siege; sleep 3; sc face 1; shot 11_siege2; sc face 1; sc leave 6; sc closed 1
sc beast3 18; sc closed 1; sc face 1; shot 12_hill; sleep 3; sc face 1; shot 13_hill2; sc leave 6; sc closed 1
sc beast2 18; sc closed 1; sc face 1; shot 14_wyrm; sleep 4; sc face 1; shot 15_wyrm2; sc leave 6; sc closed 1
sc beast1 16; sc closed 1; sc face 1; shot 16_brood; sc leave 6; sc closed 1
sc beast0 16; sc closed 1; sc face 1; shot 17_horn; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
