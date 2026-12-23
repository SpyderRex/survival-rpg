#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12; shot 00_title
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc notips 1; sc closed 2; sc wren 5; shot 01_wren; sc log 1
sc board 3; shot 02_board; sc closed 1; sc lift 5; shot 03_lift; sleep 20; shot 04_space; sc log 1
sc stars 4; shot 05_system; adb shell input tap 330 130; sleep 3; shot 06_stars; adb shell input tap 470 130; sleep 3; shot 07_galaxies; adb shell input tap 600 130; sleep 3; shot 08_worlds; adb shell input keyevent BACK; sleep 2
sc flyto1 12; shot 09_flying; sleep 15; sc log 1; sc land 30; shot 10_moon; sc closed 4; shot 11_moon; sc log 1
sc journal 3; shot 12_journal; adb shell input keyevent BACK; sleep 1; sc settle 6; sc days 5; shot 13_days; sc closed 3; sc high 5; shot 14_colony; sc log 1
sc lift 30; sc starship 2; sc flyto2 14; shot 15_oroth; sc foes 4; shot 16_fight; sleep 3; shot 17_fight; sc calm 1; sc log 1
sc land 30; sc closed 4; shot 18_oroth; sc village 30; shot 19_village; sc talkto 3; shot 20_talk; sc closed 1; sc log 1; sc lift 30
sc hole 3; shot 21_warp; sleep 22; shot 22_hole; sc tohole 30; shot 23_hole; sc log 1
sc knot 45; sc closed 2; shot 24_galaxy; sc stars 3; shot 25_sys; adb shell input tap 470 130; sleep 3; shot 26_galaxies; adb shell input keyevent BACK; sleep 1; sc landon 35; sc closed 4; shot 27_far; sc log 1
sc closed 1; adb shell input keyevent HOME; sleep 4; adb shell am force-stop com.spyderrex.sigilwild; sleep 2; adb shell am start -n $A; sleep 12; shot 28_title; adb shell input tap 1296 252; sleep 40; shot 29_back; sc log 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
