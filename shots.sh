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
sc ng_set 6; sc ng_bare_1 1; sc ng_look_18_60_-10 6; shot 01day; sc ng_look_4_20_6 4; shot 02morning; sc ng_look_12_250_35 4; shot 03clouds; sc ng_look_62_60_-12 4; shot 04night; sc ng_q_2 1; sc ng_look_18_60_-10 9; sc ng_fps_daysharp 1; sc ng_q_0 1
sc ng_sea_16 16; shot 06sea; sc ng_q_2 9; sc ng_fps_seasharp 1; sc ng_q_0 1; sc ng_set 4
sc ng_zoo_59-60-61-62-63 3; shot 08zooa; sc ng_zoo_64-65-66-67-68 3; shot 09zoob; sc ng_zoo_69-70-71-72-74 3; shot 10zooc; sc ng_zoo_73-75-76-77-78 3; shot 11zood; sc ng_zoo_79-80-1 3; shot 12zooe; sc ng_unpause 1
sc ng_haz 1; shot 13haz; shot 13hazb; sc ng_haz_night 1; shot 14haznight; sc ng_bare_0 1; sc ng_fight_73 4; shot 15chandler; sc ng_fight_75 3; shot 16toller; shot 16tollerb; sc ng_fight_76 2; shot 17loom; shot 17loomb; sc ng_fight_72_night 4; shot 18gazer
sc ng_bare_1 1; sc ng_red 4; sc ng_look_60_60_-10 4; shot 19red; sc ng_bare_0 1; sc ng_menu 3; shot 20menu; sc ng_trial_2 16; shot 21hold; mem fight; sc ng_die 1; shot 22fall; sleep 10; shot 23woke; sc ng_bundle 6; shot 24bundle; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
