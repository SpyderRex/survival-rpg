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
sc start 10; sc play 45; adb shell cmd statusbar collapse; sc tu_say 1; shot 01offer
sc tu_yes 4; shot 02look; sw 700 400 1100 400 500; sw 700 400 1100 400 500; sw 700 400 1100 400 500; sc tu_say 1; shot 03praise; sleep 4; shot 04walk
sw 190 540 190 440 5000 1; sc tu_say 1; sleep 5; sc tu_say 1; shot 05next
sc tu_to_stones 5; shot 06stones; sc tu_stand 6; shot 07near; sc tu_say 1; tap 800 400 6; sc tu_say 1; shot 08after
sc tu_to_tree 5; shot 09tree; sc tu_stand 6; shot 10tree
sc tu_to_bench 5; shot 11craft; tap 1010 38 4; shot 12bench; sc tu_say 1
sc tu_to_put 4; shot 13put; sc tu_down 2; tap 800 430 5; sc tu_say 1; shot 14placed
sc tu_to_eat 5; shot 15eat; tap 420 690 3; shot 16quick; sc tu_say 1
sc tu_to_hearth 4; shot 17hearth; sc tu_home 5; sc tu_to_store 5; sc tu_hearth 4; shot 18store; sc tu_to_cabin 5; tap 1075 38 4; shot 19cabin; sc tu_say 1
sc tu_to_meet 5; shot 20meet; sc tu_to_fight 6; shot 21fight; sc tu_to_map 4; shot 22map; sc tu_to_quests 4; shot 23quests; sc tu_say 1
sc tu_folk_9 30; sc tu_wide 4; shot 30town; sc tu_look_1 3; shot 31hammer; sleep 12; sc tu_wide_2.4 4; shot 32town; sc tu_look_2 3; shot 33axe; sc tu_look_9 2; shot 34carry; sleep 20; sc tu_look_4 3; shot 35hoe; sc tu_look_9 2; shot 36carry; sleep 25; sc tu_wide_4 4; shot 37town; sc tu_look_3 3; shot 38pick
sc tu_hearth 3; sc tu_plans 3; shot 39plans; tap 1560 60 2; sc tu_look_1 2; mem end
adb shell am start -n $A --activity-single-top --es scene shut >/dev/null; sleep 1; tap 1420 38 4; shot 40settings
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
