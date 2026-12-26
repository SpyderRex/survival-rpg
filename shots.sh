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
sc nowp 3
sc start 8; sc play 50; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc sea_set 3; sc clr 5; sc nowp 1
s() { sc $1 ${3:-10}; shot $2; mem $2; }
sc co_set 14; sc clr 3; sc nowp 1
sc co_skim_9 8; shot 01skim; mem 01skim; sc co_go 5; sc co_stop 1; shot 02fly; sc co_skim_20 4; shot 03front; sc co_off 5
sc co_deck 9; shot 04deck; sc co_off 6
sc co_fire 26; sc co_sit 7; shot 05fire; sc co_bare 4; shot 06bare; sc co_full 2; mem 06fire
sc co_ship 4; shot 07ship; sc co_take 7; sc co_crew 3; shot 08crew; sc co_near_0 6; sc co_near_0 3; shot 09space; mem 09space
sc co_drop 3; shot 10who; sc co_pick_0 4; shot 11down; sc co_page_18 4; shot 12page; sc co_stars 4; shot 13stars
sc co_days_9 4; sc co_days_6 4; shot 14letter; sc co_page_18 4; shot 15page2; sc co_land 30; shot 16greet; sc co_look_3 6; shot 17colony; mem 17colony; sc co_look_6 5; shot 18colony; sc co_page_10 4; shot 19family; sc co_stop 1
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
