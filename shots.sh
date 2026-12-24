#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc city 20; sc closed 1
sc sigils 3; adb shell input swipe 800 600 800 100 500; sleep 2; shot 01_sigils; sc warn 1; adb shell input tap 700 420; sleep 1; shot 02_tapped; sc warn 1; adb shell input tap 700 560; sleep 1; shot 03_tapped2; sc warn 1
sc market 3; shot 04_market; adb shell input tap 1500 95; sleep 2; sc closed 1
sc pack 3; adb shell input tap 590 140; sleep 1; adb shell input tap 62 350; sleep 1; adb shell input tap 230 350; sleep 1; shot 05_choose; adb shell input tap 440 140; sleep 2; shot 06_stashed
sc stores 3; adb shell input tap 1560 215; sleep 1; shot 07_take; sc closed 1; sc camp 2; shot 08_camp
sc found 25; sc found2 3; sc found3 4; shot 09_reading; sc closed 1; sc found4 9; sc closed 2; shot 10_desert; sc say 1
sc found 25; sc found2 3; sc found3 4; sc closed 1; sc found4 9; sc closed 2; shot 11_forest; sc say 1
sc found 25; sc found2 3; sc found3 4; sc closed 1; sc found4 9; sc closed 2; shot 12_snow; sc say 1
sc found 25; sc found2 3; sc found3 4; sc closed 1; sc found4 9; sc closed 2; shot 13_blossom; sc cities 4; shot 14_cities; adb shell input swipe 800 600 800 200 400; sleep 2; shot 15_cities2; sc closed 1; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
