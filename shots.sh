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
sc spset 6; sc closed 1; sc somebody 8; shot 01_met; sc closed 1; shot 02_hud
sc sppage 4; shot 03_space; adb shell input swipe 700 600 700 200 400; sleep 2; shot 04_space2; adb shell input swipe 700 600 700 100 400; sleep 2; shot 05_space3; adb shell input swipe 700 600 700 100 400; sleep 2; shot 06_space4; sc closed 1
sc family 4; shot 07_family; adb shell input swipe 700 600 700 200 400; sleep 2; shot 08_family2; sc closed 1
sc cities 4; adb shell input swipe 700 600 700 100 400; sleep 2; shot 09_cities; sc closed 1
sc camp 24; sc closed 1; shot 10_camp; sc camptalk 3; shot 11_camptalk; sc closed 1
sc lift 11; sc closed 1; sc near 3; shot 12_station; sc dock 3; shot 13_dock; sc closed 1; sc sppage 4; shot 14_page_up; sc closed 1; sc smap 5; shot 15_map; sc closed 1; sc big 2; sc near 4; shot 16_big
sc board 26; shot 17_deckread; sc closed 1; sc stroll 6; shot 18_deck; sleep 4; shot 19_deck2; sc sppage 3; shot 20_deckpage; sc closed 1; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
