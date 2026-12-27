#!/bin/bash
mkdir -p shots
A=com.spyderrex.sigilwild/.MainActivity
adb shell wm size 720x1600; adb shell wm density 300
adb install -r app/build/outputs/apk/release/*.apk
shot() { adb exec-out screencap -p > shots/$1.png; }
sc() { adb shell am start -n $A --activity-single-top --es scene $1 >/dev/null; sleep ${2:-4}; }
mem() { adb shell dumpsys meminfo com.spyderrex.sigilwild | grep -E "TOTAL PSS|TOTAL:|Ashmem|Native Heap" | head -4 | sed "s/^/$1 /" >> shots/mem.txt; adb shell top -b -n 1 -H -p $(adb shell pidof com.spyderrex.sigilwild) | grep -i "sigil-\|SoundPool\|spyderrex" | head -12 | sed "s/^/$1 /" >> shots/mem.txt; }
adb shell am start -n $A; sleep 12
adb shell cmd statusbar collapse
tap() { adb shell input tap $1 $2; sleep ${3:-2}; }
sw() { adb shell input swipe $1 $2 $3 $4 $5; sleep ${6:-1}; }
sc start 10; sc play 45; adb shell cmd statusbar collapse; sc tu_yes 4; sw 700 400 1100 400 500; sw 700 400 1100 400 500; sw 700 400 1100 400 500; sleep 4
sw 190 540 190 440 6000 1; sc tu_say 1; shot 05next; sw 190 540 190 440 6000 1; sleep 3; sc tu_say 1; shot 06jump; tap 1315 636 3; sc tu_say 1; shot 06b
sc tu_to_tree 5; shot 09tree; sc tu_stand 6
sc tu_to_bench 5; tap 1120 38 4; shot 12bench; sc tu_say 1; tap 1440 230 4; shot 12made; sc tu_say 1; sleep 3; shot 13close; tap 1555 45 4; shot 13put; sc tu_down 2; tap 800 430 5; sc tu_say 1; shot 14placed; sleep 5; shot 15tools; sc tu_say 1
tap 1475 612 4; shot 15axe; sc tu_say 1
sc tu_to_hearth 4; tap 1120 38 4; shot 17hearth; sc tu_home 5; sc tu_to_store 5; sc tu_hearth 4; tap 800 420 5; shot 18dialog; sc tu_say 1; sc tu_yes 4; shot 18chest; sc tu_to_cabin 5; tap 1206 38 4; shot 19cabin; sc tu_say 1; tap 1500 250 4; shot 19plan; sc tu_say 1
sc tu_to_meet 25; shot 20meet; sc tu_say 1; sc tu_to_hero 4; tap 1291 38 4; shot 21hero; sc tu_to_quests 4; tap 1483 38 4; shot 23quests; sc tu_say 1; tap 1555 45 8; shot 24end; sc tu_say 1; tap 1100 215 4; shot 25after
sc tu_folk_9 40; sc notips 1; sc tu_wide 5; shot 30town; sleep 15; sc tu_wide_2.4 5; shot 32town; sleep 20; sc tu_wide_4 5; shot 37town; sleep 20; sc tu_wide_1 5; shot 38town; sc tu_look_1 2
sc tu_hearth 3; mem end; tap 1566 38 4; shot 40settings; adb shell input swipe 1200 600 1200 250 300; sleep 2; shot 41settings
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
