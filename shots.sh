#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc city 20; sc closed 1
sc found 25; sc found2 3; sc found3 4; sc closed 1; sc found4 14; sc closed 2; sc lines 14; sc closed 1; sc say 1
sc tohome 25; sc closed 1; sc say 1
sc closed 1; sc map 5; shot 01_map; sc cities 4; shot 02_cities; adb shell input swipe 800 600 800 200 400; sleep 2; shot 03_cities2; sc closed 1
sc gate 3; shot 04_gate
sc ride 9; shot 05_ride; sc skipride 14; sc closed 1; sc say 1; sc tohome 14; sc closed 1
sc tube 3; shot 06_tunnel; sleep 1; shot 07_tunnel; shot 08_cavern; sleep 1; shot 09_cavern; shot 10_cavern; sleep 20; sc closed 1; sc say 1
sc wild 22; sc wild2 4; sc tree 0; shot 11_tree; shot 12_tree; shot 13_tree; sleep 3; shot 14_tree; sc say 1
sc skim 6; sc up 3; shot 15_skim; sc stop 1; sc land 7; shot 16_landed; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
