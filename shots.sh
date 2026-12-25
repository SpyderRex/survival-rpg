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
sc starset 14; sc closed 1; sc stars 4; shot 01_stars; adb shell input swipe 700 600 700 200 400; sleep 2; shot 02_stars2; sc closed 1; shot 03_alert
sc atgate 9; sc crossmoon 30; sc closed 1; shot 04_moon; sc turn 3; shot 05_moon2; sc crosshome 25; sc closed 1; shot 06_home; sc say 1
sc fleet3 6; shot 07_fleet; sc shootsp 3; shot 08_fight; sc shootsp 4; shot 09_fight2; sc shootsp 1; shot 10_fight3
sc fleet4 6; sc shootsp 2; sc closeup 1; shot 11_cap; sc shootsp 2; shot 12_cap2; sc closeup 1; sc shootsp 1; shot 13_cap3
sc tospire 40; sc closed 1; sc atspire2 12; sc closed 1; sc in 4; sc closed 1; sc gunon 2; shot 14_rifle; sc gunoff 1; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
