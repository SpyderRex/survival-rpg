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
sc mg_set 5; tap 1010 210 1; sc mg_foes_4_night 5; tap 1010 210 1; sc mg_cast_NOON_HALO 3; shot 01sun; sc mg_foes_4 4; sc mg_cast_AEGIS_WINTER 2; shot 02aegis; sc mg_foes_4 4; sc mg_cast_DAWN 0.3; shot 03dawn; sc mg_foes_5 4; sc mg_cast_WINGS_BRAND_CYCLONE 2; shot 04wings
sc mg_foes_4 4; sc mg_cast_MOUNTAIN 1; shot 05rock; sc mg_foes_4 4; sc mg_cast_GLASS 1; shot 06mirror; sc mg_altar 3; shot 07altar; sc sp_pick_0 5; shot 08learned; sc sp_pick_1 2; sc mg_say 1; mem end
sc sp_set 14; shot 09pad; sc sp_pick_0 6; shot 10flown; sc nowp 1; adb shell input keyevent 3; sleep 4; adb shell am start -n $A; sleep 5; shot 11back
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
