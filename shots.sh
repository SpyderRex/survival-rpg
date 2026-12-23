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
sc talk 4; shot 07_talk; sc log 1
sc ship 22; shot 08_ship
sc fly 14; shot 09_fly; sleep 8; shot 10_fly2; sc log 1
sc deep 4; shot 11_gate; sc deepgo 4; shot 12_gift; sc gift 3; sc gift 3; sc gift 3; sc gift 40; shot 13_deep; sc log 1
sc settings 4; shot 14_settings
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
