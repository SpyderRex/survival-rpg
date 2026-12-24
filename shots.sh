#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc need0 6; sc closed 1; sc need1 2; shot 01_hud
sc logs 3; sc pins 2; sc needs 3; shot 02_needs; adb shell input swipe 800 600 800 180 400; sleep 2; shot 03_needs2; sc tools 3; shot 04_tools; sc closed 1; sc make 2; shot 05_made; sc fps 1
sc shore 10; sc closed 1; sc fps 1; sc rain 9; shot 06_rain; sleep 2; shot 07_rain; sc fps 1; sc roof 3; shot 08_roof; sc storm 5; shot 09_storm; sc fps 1; sc clear 1; sc bow 12; shot 10_bow; sc fps 1; sc snow 10; shot 11_snow; sc fps 1; sc log 3; shot 12_log
sc closed 2; sc fps 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
