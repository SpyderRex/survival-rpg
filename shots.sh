#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12; shot 00_title
sc start 8; sc play 65; adb shell cmd statusbar collapse; shot 01_play
sc notips 2; sc camp 25; sc hold 5; sc log 1; adb shell input tap 1348 506; sleep 3; shot 20_talkdialog; sc log 1
adb shell input tap 1176 600; sleep 1; adb shell am start -n $A >/dev/null; sleep 1; shot 21_after
sc closed 2; adb shell input tap 420 672; sleep 2; shot 22_quick; adb shell input tap 890 650; sleep 2; shot 23_torch; sc log 1
adb shell input tap 1186 636; sleep 3; shot 24_placed; sc log 1
sc ship 20; sc deep 4; adb shell input tap 1176 204; sleep 25; shot 25_deep; sc log 1
sc deepdown 4; shot 26_gifts; adb shell input tap 1176 204; sleep 25; shot 27_floor2; sc log 1
adb shell input tap 890 200; sleep 1; adb shell input tap 395 200; sleep 20; shot 28_surface; sc log 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
