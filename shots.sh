#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12; shot 00_title
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc shore 14; shot 01_wary; sc closed 1; sleep 6; shot 02_coming; sc feed 4; shot 03_ate; sc feed 5; sc closed 1; shot 04_tamed; sc log 1
sc swim 4; shot 05_swim; sleep 3; sc stop 4; sc closed 1; shot 06_across; sc journal 2; adb shell input tap 330 118; sleep 2; shot 07_journal; adb shell input keyevent BACK; sleep 1
sc pasture 6; sc closed 1; shot 08_pasture; sc journal 2; adb shell input tap 330 118; sleep 2; shot 09_animals; adb shell input keyevent BACK; sleep 1; sc log 1
sc picture 22; shot 10_explain; sc closed 3; shot 11_shows; sleep 5; sc tap3 1; shot 12_drawing; sc wrong 1; shot 13_wrong; sleep 6; sc wrong 1; sleep 6; shot 14_outline; sc log 1
adb shell input keyevent HOME; sleep 6; adb shell am force-stop com.spyderrex.sigilwild; sleep 2; adb shell am start -n $A; sleep 12; adb shell input tap 1296 178; sleep 25; shot 15_back; sc log 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
