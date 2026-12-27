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
shot 00title; tap 1277 373 3; shot 00about; tap 274 146 2; shot 00story; adb shell input swipe 800 600 800 150 300; sleep 2; shot 00story2; tap 457 146 2; shot 00guide; adb shell input keyevent 4; sleep 2
sc nowp 3
sc start 8; sc play 50; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc sea_set 3; sc clr 5; sc nowp 1
s() { sc $1 ${3:-10}; shot $2; mem $2; }
sc co_set 14; sc clr 3; sc nowp 1
sc sh_set 12; sc sh_pad_0 7; shot 01hauler; sc sh_pad_1 7; shot 02pathfinder; sc sh_pad_2 7; shot 03ark; sc sh_pad_0 6; sc sh_lift 3; shot 04lift; sc sh_page_19 4; shot 05ships; adb shell input swipe 800 600 800 200 300; sleep 2; shot 05ships2; sc sh_page_18 4; shot 06colonies; sc sh_hail_1 4; shot 07hail; sc sh_order 4; shot 08order
sc sh_ride 28; sc clr 4; sc sh_town_0 14; shot 09town; sc sh_say 1; sc clr 4; sc sh_town_3 14; shot 10town; sc sh_say 1; mem 10town
sc sh_space 8; shot 11space; sc sh_stars 4; shot 12stars
sc ti_quit 9; shot 13title; tap 1277 325 3; shot 14games; tap 947 375 3; shot 15new; adb shell input keyevent 4; sleep 2
sc ti_new2 3; shot 16create; sc ti_make 14; sc play 25; sc ti_log 2; sc ti_quit 9; sc ti_games 3; shot 17games; sc ti_play1 30; sc clr 3; shot 18back; sc ti_log 2
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
