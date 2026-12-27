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
sc start 10; sc play 45; adb shell cmd statusbar collapse; sc tu_yes 4
sc ng_set 6; sc ng_bare_1 1; sc ng_look_62_60_-12 5; shot 01night; sc ng_look_44_190_4 4; shot 02evening; sc ng_haz 1.2; shot 03haz; sc ng_fight_82 5; shot 04gallow; sc ng_fight_83 5; shot 05winter; sc ng_fight_81 7; shot 06sandmaw; sc ng_fight_80_night 4; shot 07hunts; sc ng_fight_66_night 4; shot 08troll
sc ng_deep_20 12; shot 09deep; sc ng_hall 5; shot 10hall; sc ng_deep_25 10; sc ng_hall 5; shot 11self; sc ng_deep_12 9; shot 12deep; sc ng_up 8; mem fight
sc sea_set 14; sc sea_sub_bell 9; sc sea_stop 2; shot 13sub; sc sea_sub_deep 9; sc sea_stop 2; shot 14subdeep; sc sea_ship_2 8; shot 15ship
sc sea_go_FUNGAL 18; shot 16fungal; sc sea_go_EMBER 18; shot 17ember; sc sh_set 16; sc sh_space 9; shot 18space; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
