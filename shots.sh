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
sc co_skim_9 8; shot 01skim; sc co_off 4; sc co_fire 26; sc co_sit 7; shot 02fire
sc co_camp 16; shot 02camp; sc co_light 4; shot 02light; sc co_just 4; shot 02town; sc clr 3; sc co_watch 4; shot 02walk; sc co_watch 5; shot 02walk2; sc co_page_9 4; shot 02page; sc clr 9; sc co_watch 9; shot 02here
sc co_ship 3; sc co_take 7; sc co_near_0 6; sc co_near_0 3; sc co_drop 3; shot 03who; sc co_pick_3 4; shot 04picked; sc co_page_18 4; shot 05page; sc co_stars 4; shot 06stars
sc co_days_9 5; shot 07letter; sc co_days_6 5; shot 08letter; sc co_page_18 4; shot 09page; sc co_land 32; shot 10greet; sc co_look_3 7; shot 11colony; mem 11colony; sc co_look_6 5; shot 12colony; sc co_look_0 5; shot 13street
sc co_stop 1
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
