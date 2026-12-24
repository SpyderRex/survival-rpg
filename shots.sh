#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc need0 6; sc closed 1; sc need1 2; shot 01_hud
sc needs 3; shot 02_needs; adb shell input swipe 800 600 800 200 400; sleep 2; shot 03_needs2
sc closed 1; sc pins 2; sc needs 3; adb shell input swipe 800 600 800 150 300; sleep 1; adb shell input swipe 800 600 800 150 300; sleep 2; shot 04_needs3; adb shell input swipe 800 600 800 100 300; sleep 1; adb shell input swipe 800 600 800 100 300; sleep 1;  adb shell input swipe 800 600 800 100 300; sleep 2; shot 05_finder
sc craft 3; shot 06_craft; sc build 3; shot 07_build; sc closed 1; sc box 3; shot 08_chest; sc closed 1; sc take 2; shot 09_took; sc fps 1
sc walk 12; sc fps 1; sc rain 8; shot 10_rain; sc fps 1; sleep 3; shot 11_rain; sc storm 4; shot 12_storm; sc fps 1; sc stop 1; sc snow 10; shot 13_snow; sc fps 1; sc clear 2; sc bow 10; shot 14_bow; sc fps 1; sc log 3; shot 15_log
sc closed 2; sc fps 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
