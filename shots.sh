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
sc metro 22; sc closed 1; sc cities 4; shot 01_cities; adb shell input swipe 800 600 800 200 300; sleep 2; shot 02_cities2; sc closed 1
sc hall 3; shot 03_hall; sc pick0 3; shot 04_question; sc pick1 3; shot 05_judged; sc closed 1
sc pz0 3; shot 06_lamps; sc pz2 3; shot 07_runes; sc pz3 3; shot 08_thread; sc pz4 3; shot 09_square; sc pz5 2; shot 10_stones; sc pz7 3; shot 11_letters; sc pz9 2; shot 12_pairs; sc pzwin 3; shot 13_win; sc pzx 2
sc street 8; shot 14_street; sc stone 3; shot 15_stone; sc map 4; shot 16_map; sc closed 1
sc pit 8; shot 17_pit; sc climbout 3; shot 18_climb; sleep 4; shot 19_out; sc build 4; shot 20_build; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
