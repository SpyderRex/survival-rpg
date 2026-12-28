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
sc cv_set 6
sc cv_hill_35_10 5; shot 01sunrise; sleep 12; shot 02sunrise; sc cv_time_60 3; shot 03morning; sc cv_time_200 3; shot 04day; sc cv_time_535 3; shot 05moon; sc cv_time_700 3; shot 06night; sc cv_time_450 3; sc cv_look_314_10 3; shot 07evening
sc cv_top_470_314 16; shot 08top; sc cv_look_157_0 3; shot 09top; sc cv_time_200 3; sc cv_look_0_0 3; shot 10top; sc cv_fps_top 1
sc cv_town 14; sc cv_build 5; sc cv_shut 1; sc cv_look_140_-15 3; shot 11town; sc cv_tilt_60_90 4; shot 12townzoom; sc cv_cellar 6; shot 13cellarzoom; sc cv_tilt_100_70 4; shot 14cellarzoom; sc cv_tilt_0_10 4; shot 15cellar; sc cv_fps_cellar 1
sc cv_mouth_2 14; shot 16mouth; sc cv_mouth_7 12; shot 17mouth; sc cv_tilt_60_80 4; shot 18mouthzoom; sc cv_tilt_0_0 1
sc cv_go_5_in 14; shot 19nest; sc cv_tilt_50_80 4; shot 20nestzoom; sc cv_tilt_0_10 1; mem home
sc cv_world_EMBER 20; sc cv_shut 2; shot 21ember; sc cv_time_40 3; sc cv_look_0_8 3; shot 22ember; sc cv_time_530 3; shot 23embernight; sc cv_go_3_out 12; shot 24ember
sc cv_world_ISLES 20; sc cv_shut 2; sc cv_look_0_5 3; shot 25isles; sc cv_look_300_-10 3; shot 26isles; sc cv_world_DUST 20; sc cv_shut 2; sc cv_look_0_8 3; shot 27dust; sc cv_look_157_8 3; shot 28dust; sc cv_world_OCEAN 20; sc cv_shut 2; sc cv_look_0_5 3; shot 29ocean; sc cv_fps_b 1; mem end
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
