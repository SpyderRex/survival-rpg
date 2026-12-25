#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc city 20; sc closed 1
sc newtown 16; sc closed 1; sc say 1
sc starset 14; sc closed 1; sc stars 4; shot 01_stars; adb shell input swipe 700 600 700 200 400; sleep 2; shot 02_stars2; sc closed 1
sc atgate 9; shot 03_gate; sc gatedlg 3; shot 04_gatedlg; sc closed 1; sc athangar 6; shot 05_hangar; sc atgun 6; shot 06_gun; sc atspire 6; shot 07_shield; sc say 1
sc atgate 4; sc crossmoon 30; sc closed 1; shot 08_moon; sc map 4; shot 09_moonmap; sc closed 1; sc crosshome 25; sc closed 1; shot 10_home; sc say 1
sc fleet3 6; shot 11_fleet; sc shootsp 3; shot 12_fight; sc shootsp 4; shot 13_fight2
sc fleet4 6; sc shootsp 2; sc closeup 2; shot 14_cap; sc shootsp 2; shot 15_cap2
sc tospire 40; sc closed 1; shot 16_down; sc atspire2 12; sc closed 1; shot 17_spire; sc in 4; sc closed 1; sc face 1; shot 18_warden; sc gunon 3; shot 19_rifle; sc gunoff 1; sc face 1; shot 20_after; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
