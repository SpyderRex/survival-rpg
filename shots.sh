#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12; shot 00_title
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc shore 14; sc closed 1; sleep 5; shot 01_coming; sc feed 5; sc feed 4; sc closed 1
sc dry 3; sc pasture 6; sc closed 1; shot 02_pasture; sc picture 22; sc closed 2; shot 03_shows; sleep 6; adb shell input tap 566 232; sleep 1; shot 04_tapped; sc tap3 1; shot 05_drawing; sc wrong 1; shot 06_wrong; sleep 7; sc wrong 1; sleep 7; shot 07_outline; sc log 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
