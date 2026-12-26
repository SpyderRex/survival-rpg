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
go to_4_city 01thalla0; sc teach 9; shot 02taught; sc clr 3; sc teach 6; sc clr 1; sc teach 6; sc clr 8; shot 03thalla3
sc face1 3; shot 04native; sc lead 3; shot 05leader; sc clr 1; sc ppl 3; shot 06peoples; sc jq 3; shot 07story
go to_2_city 08rustmoon; go to_3_city 09glimmer; go to_5_city 10oroth; go to_1_engine 11engine; sc nowp 1
go to_WAR_city 12war; go to_here_fort 13fort 12; go to_KESH_city 14kesh; go to_AUREL_city 15aurel; go to_SKARN_city 16skarn; go to_THRENN_city_n 17threnn
go to_GARDEN_grove 18grove; go to_HUNT_nest 19nest; go to_WRECK_fallen 20fallen; go to_VAULT_vault 21vault; go to_LAMPS_light 22light
go to_MYCELLE_city 23mycelle; go to_ORRIN_city 24orrin; go to_COGNI_city 25cogni
sc folk12 4; shot 26folk; sc army6 4; shot 27army; sc clr 1; sc ppl 3; shot 28peoples; sc stars 3; shot 29stars; sc shut 1; sc music 4; shot 30music; sc shut 1; sc help 3; shot 31help; sc shut 1; sc clr 1; sc nowp 1
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
