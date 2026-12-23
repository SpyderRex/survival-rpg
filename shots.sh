#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12; shot 00_title
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc notips 1; sc closed 2; sc wren 5; sc lift 28; shot 01_enter; sc starship 1; adb shell input tap 1510 100; sleep 2; shot 02_where; adb shell input tap 1510 100; sleep 1
sc hole 3; sleep 20; shot 03_hole; sc tohole 20; sc knot 35; sc closed 2; shot 04_galaxy; sc stars 3; shot 05_sys; adb shell input keyevent BACK; sleep 1; sc landon 35; sc closed 4; shot 06_far; sc log 1
adb shell input tap 1340 24; sleep 1; adb shell input keyevent HOME; sleep 6; adb shell am force-stop com.spyderrex.sigilwild; sleep 2; adb shell am start -n $A; sleep 12; adb shell input tap 1296 178; sleep 45; shot 07_back; sc log 1
sc board 2; adb shell input tap 1170 280; sleep 4; shot 08_hold; adb shell input keyevent BACK; sleep 2; sc lift 28; adb shell input keyevent HOME; sleep 6; adb shell am force-stop com.spyderrex.sigilwild; sleep 2; adb shell am start -n $A; sleep 12; adb shell input tap 1296 178; sleep 20; shot 09_backspace; sc log 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
