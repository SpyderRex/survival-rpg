#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
sc start 8; sc play 60; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc closed 1; sc city 20; sc closed 1
sc found 25; sc found2 3; sc found3 4; sc closed 1; sc found4 14; sc closed 2; sc lines 14; sc closed 1; sc say 1
sc tohome 25; sc closed 1; sc say 1
sc gate 3; shot 01_gate; sc gate2 3; shot 02_gatedialog
sc map 4; shot 03_map; sc cities 4; shot 04_cities
sc armory 4; shot 05_armory; sc train 2; sc racks 3; shot 06_racks; sc closed 1
sc pack 3; shot 07_pack; sc closed 1
sc station 8; shot 08_station; sc say 1
sc skim 5; sc up 6; shot 09_skim; sleep 3; shot 10_skim2; sc stop 2; sc land 6; shot 11_landed; sc say 1
sc tohome 14; sc closed 1; sc ride 6; shot 12_ride; sleep 5; shot 13_ride2; sleep 30; shot 14_arrived; sc say 1
sc closed 1; sc tube 2; shot 15_tunnel; sleep 1; shot 16_cavern; sleep 14; sc say 1
sc closed 1; sc warp 14; sc closed 1; shot 17_warped; sc say 1
sc tree 0; shot 18_tree; shot 19_tree; sleep 2; shot 20_tree; sc say 1
sc build 3; shot 21_build; sc closed 1; sc overview 3; shot 22_over; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
