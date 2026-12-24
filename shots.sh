#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc city 20; sc closed 1; shot 01_city; sc say 1
sc ontheroof 9; sc closed 1; sc atpad 7; shot 02_pad; sc say 1
sc camp 3; shot 03_camp; sc cities 4; shot 04_cities; adb shell input swipe 800 600 800 150 400; sleep 2; shot 05_cities2; adb shell input swipe 800 600 800 150 400; sleep 2; shot 06_cities3
sc pack 3; shot 07_pack; adb shell input tap 250 230; sleep 1; shot 08_packsel; sc stores 3; shot 09_stores; sc meat 3; shot 10_meat
sc closed 1; sc market 3; shot 11_market; sc say 1; adb shell input keyevent 4; sleep 2; sc say 1; shot 12_left
sc found 25; sc found2 3; shot 13_foundask; sc found3 4; shot 14_founded; sc found4 9; shot 15_desert; sc say 1
sc found 25; sc found2 3; sc found3 4; sc found4 9; shot 16_forest; sc say 1
sc found 25; sc found2 3; sc found3 4; sc found4 9; shot 17_snow; sc say 1
sc found 25; sc found2 3; sc found3 4; sc found4 9; shot 18_blossom; sc cities 4; shot 19_cities; sc closed 1
sc free 25; sc free2 18; shot 20_free; sc free3 3; shot 21_freetalk; sc backout 1; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
