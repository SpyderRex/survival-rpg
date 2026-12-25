#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
adb shell am start -n $A; sleep 12
for r in 1 2 3 4; do
sc start 8; sc play 50; adb shell cmd statusbar collapse; sc closed 2; sc say 1; sc notips 1; sc closed 1; sc city 20; sc closed 1; sc say 1
sc newtown 16; sc closed 1; sc say 1
sc spset 6; sc closed 1; sc somebody 8; sc closed 1; sc say 1
sc smoke 20; sc closed 1; sc closed 1; shot 0$r; sc fell 4; sc say 1
adb logcat -d | grep SigilTest > shots/test$r.txt
adb shell pm clear com.spyderrex.sigilwild; adb logcat -c; adb shell am start -n $A; sleep 12
done
adb logcat -d | grep SigilTest > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime" | tail -60 > shots/log.txt
exit 0
