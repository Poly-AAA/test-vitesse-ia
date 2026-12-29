#!/bin/bash
# Démarre la vraie appli sur un téléphone virtuel et regarde si elle tient.
P=fr.sou.testvitesse
photo(){ adb exec-out screencap -p > /tmp/$1.png; convert /tmp/$1.png -resize 300x -quality 62 /tmp/$1.jpg; echo "PHOTO $1 $(base64 -w0 /tmp/$1.jpg)"; }
curl -fsSLo a.apk https://github.com/$GITHUB_REPOSITORY/releases/download/test/MonIA.apk
adb shell getprop ro.product.cpu.abilist
adb install -r a.apk || exit 1
adb logcat -c
adb shell am start -W -n $P/.HubActivity
sleep 14; photo depart
W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); X=${W%x*}; Y=${W#*x}
adb shell am start -W -n $P/.HubActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "Lampe_en_carbone"
sleep 5; photo partage
adb shell input tap $((X*76/100)) $((Y*905/1000)); sleep 3; photo ia
adb shell input tap $((X*30/100)) $((Y*21/100)); sleep 3; photo membre
adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 2; photo retour
echo "== processus"; adb shell pidof $P
echo "== moteurs"; D=$(adb shell pm path $P | sed 's/package://;s/base.apk//' | tr -d '\r'); adb shell "ls $D/lib/*/ | head -40"
adb shell "run-as $P sh -c 'L=\$(ls -d $D/lib/*); LD_LIBRARY_PATH=\$L \$L/libtranscribe_cli.so --help 2>&1 | head -3; LD_LIBRARY_PATH=\$L \$L/libllama_server.so --version 2>&1 | tail -4'"
echo "== journal"; adb logcat -d | grep -E "AndroidRuntime|page +:|FATAL|I page|chromium.*(ERROR|Uncaught)" | tail -40
adb logcat -d | grep -q "FATAL EXCEPTION.*" && adb logcat -d | grep -A12 "FATAL EXCEPTION" | grep -q $P && exit 1
adb shell pidof $P >/dev/null || exit 1
