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
sc start 8; sc play 50; adb shell cmd statusbar collapse; sc closed 2; sc notips 1; sc pset 2; sc clr 8; sc nowp 1
go() { sc $1 ${3:-22}; sc clr 5; shot $2; mem $2; }
go in_4_city 01thalla; sc teach 7; sc clr 1; sc teach 7; sc clr 1; sc teach 7; sc clr 9; shot 02thalla3
go in_2_city 03rustmoon; go in_3_city 04glimmer; go in_5_city 05oroth; go in_1_engine 06engine; go in_1_heart 07tower 12
go in_WAR_city 08war; go in_here_fort 09fort 14; sc folkA 4; shot 10folkA; sc folkB 4; shot 11folkB; sc army6 4; shot 12army; sc clr 1; sc base 5; shot 13base; sc embassy 5; shot 14embassy; sc embdlg 3; shot 15embdlg; sc clr 1
go in_KESH_city 16kesh; go in_AUREL_city 17aurel; go in_SKARN_city 18skarn; go in_THRENN_city 19threnn; go in_MYCELLE_city 20mycelle; go in_ORRIN_city 21orrin; go in_COGNI_city 22cogni
go in_GARDEN_grove 23grove; go in_HUNT_nest 24nest; go in_WRECK_fallen 25fallen; go in_VAULT_vault 26vault; go in_LAMPS_light 27light; go in_THRENN_city_n 28night; sc smap2 4; shot 29map; sc shut 1
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
