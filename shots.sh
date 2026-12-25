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
sc wset 14; sc closed 1; sc works 4; shot 01_works; adb shell input swipe 700 600 700 200 400; sleep 2; shot 02_works2; adb shell input swipe 700 600 700 150 400; sleep 2; shot 03_works3; adb shell input swipe 700 600 700 150 400; sleep 2; shot 04_works4; sc closed 1; shot 05_hud
sc unfold 2; shot 06_unfold; sc unfoldq 2; shot 07_unfoldq; sc folded 1
sc at_COAL 22; sc closed 1; sc down 9; sc closed 1; shot 08_coal; sleep 3; shot 09_coal2
sc fman 3; shot 10_foreman; sc closed 1
sc at_RIVER 22; sc closed 1; sc down 8; sc closed 1; shot 11_dredge
sc at_OIL 22; sc closed 1; sc down 8; sc closed 1; shot 12_oil
sc at_DAM 24; sc closed 1; sc down 14; sc closed 1; shot 13_dam
sc letter 5; shot 14_letter; sc closed 1; sc say 1
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
