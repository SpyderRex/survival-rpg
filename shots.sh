#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12; shot 00_title
sc start 8; sc play 65; adb shell cmd statusbar collapse; shot 01_play
sc notips 2; sc camp 25; shot 02_camp; sc log 1
sc quick 2; shot 03_quick
# tap Choose items area is hard to hit by number; open the pack directly
sc pack 4; shot 04_pack; adb shell input tap 420 330; sleep 2; shot 05_packsel
sc hold 5; shot 06_hold; sc log 1
sc ship 20
sc fly 16; shot 09_fly; adb shell input tap 1350 560; sleep 14; shot 10_land; sc log 1
sc deep 4; sc deepgo 4; sc gift 3; sc gift 30; shot 13_deep; sc log 1; sc deeplook 3; shot 13b_deep
sc deepend 25; shot 15_deepend; sc high 5; shot 16_deephigh; sc log 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
