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
sc spset 6; sc closed 1; sc somebody 8; sc closed 1
sc camp 26; sc closed 1; shot 01_camp; sleep 3; shot 02_camp2; sc camptalk 3; shot 03_camptalk; sc closed 1
sc fell 1; shot 04_fell; shot 05_fell2; sleep 2; shot 06_fell3; sleep 2; shot 07_fell4
sc lift 11; sc closed 1; sc near 3; sc addto 3; shot 08_addto; sc closed 1; sc jobs 3; shot 09_jobs; sc closed 1; sc smap 4; adb shell input tap 304 144; sleep 3; shot 10_stars; adb shell input tap 850 144; sleep 3; shot 11_yours; sc closed 1
sc board 26; sc closed 1; sc stroll 5; sc crew 3; shot 12_crew; sc closed 1; shot 13_deck; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
