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
s sea_pack 01pack 4; sc shut 1
s sea_shore 02shore 22; s sea_swim 03swim 18; sc sea_stop 1
sc sea_sub_bell 14; sc sea_stop 3; shot 04sub; mem 04sub; sc sea_whale 5; shot 05whale; mem 05whale; sleep 6; shot 05whaleb
sc sea_sub_city 30; sc sea_stop 3; shot 06city; mem 06city; sc sea_sub_deep 62; sc sea_stop 3; shot 07deep; mem 07deep; sc nowp 1; sc sea_map 5; shot 08map; sc shut 1; sc sea_page 5; shot 09page
adb shell input swipe 800 600 800 150 400; sleep 2; shot 10page; adb shell input swipe 800 600 800 100 400; sleep 2; shot 11page; adb shell input swipe 800 600 800 100 400; sleep 2; shot 12page; sc shut 1
sc sea_port 25; sc clr 3; shot 13port; mem 13port; s sea_port_n 14night 14; s sea_desk 15desk 4; sc clr 1
sc sea_ship_2 16; sc sea_aboard 6; shot 16ship; mem 16ship; sc nowp 1; sc sea_ship_3_n 14; sc sea_aboard 6; shot 17liner
sc sea_rig_SEAOIL 30; sc clr 2; shot 18rig; mem 18rig; sc sea_rig_FISHERY 20; sc clr 2; shot 19fish
sc sea_go_OCEAN 30; sc clr 3; shot 20ocean; mem 20ocean; sc sea_sub_bell 14; sc sea_stop 3; shot 21oceansub; mem 21oceansub
sc sea_go_EMBER 26; sc sea_sub_mid 34; sc sea_stop 3; shot 22ember; mem 22ember; sc sea_go_ICE 26; sc sea_shore 14; shot 23ice; sc sea_sub_bell 14; sc sea_stop 3; shot 24icesub; mem 24icesub
adb logcat -d | grep "SigilTest\|SigilAudio" > shots/test.txt
adb logcat -d | grep -i "sigilwild\|AndroidRuntime\|SoundPool\|MediaPlayer" | tail -120 > shots/log.txt
cat shots/mem.txt >> shots/test.txt
exit 0
