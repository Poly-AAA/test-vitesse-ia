#!/bin/bash
# Démarre la vraie appli sur un téléphone virtuel et regarde si elle tient.
P=fr.sou.testvitesse
photo(){ if timeout 60 adb shell dumpsys window windows | grep -q 'Not Responding'; then timeout 60 adb shell input tap $((X*30/100)) $((Y*568/1000)); sleep 3; fi; timeout 90 adb exec-out screencap -p > /tmp/$1.png; convert /tmp/$1.png -resize 300x -quality 62 /tmp/$1.jpg; echo "PHOTO $1 $(base64 -w0 /tmp/$1.jpg)"; }
curl -fsSLo a.apk "https://github.com/$GITHUB_REPOSITORY/releases/download/test/MonIA.apk?$RANDOM"
timeout 90 adb shell getprop ro.product.cpu.abilist
echo "VERSION $(unzip -p a.apk assets/index.html | grep -c 'fD=-1') $(sha256sum a.apk)"; timeout 300 adb install -r a.apk || exit 1
W=$(timeout 90 adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); X=${W%x*}; Y=${W#*x}
timeout 90 adb shell settings put global hide_error_dialogs 1; timeout 90 adb shell settings put global window_animation_scale 0; sleep 40; timeout 90 adb logcat -c
timeout 90 adb shell am start -W -n $P/.HubActivity
sleep 14; photo depart
timeout 90 adb shell am start -W -n $P/.HubActivity -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "Lampe_en_carbone"
sleep 5; photo partage
A="timeout 90 adb"
pid(){ echo "PID $1 $($A shell pidof $P)"; }
pid avant
$A shell input tap $((X*76/100)) $((Y*905/1000)); sleep 5; photo ia; pid ia
sleep 5; photo ia2; pid ia2
$A shell input tap $((X*30/100)) $((Y*21/100)); sleep 5; photo membre; pid membre
$A shell input keyevent BACK; sleep 2; photo retour1; $A shell input keyevent BACK; sleep 3; photo retour2; pid retour
echo "== processus"; timeout 90 adb shell pidof $P
echo "== moteurs"; D=$(timeout 90 adb shell pm path $P | sed 's/package://;s/base.apk//' | tr -d '\r'); timeout 90 adb shell "ls $D/lib/*/ | head -40"
timeout 90 adb shell "run-as $P sh -c 'L=\$(ls -d $D/lib/*); LD_LIBRARY_PATH=\$L \$L/libtranscribe_cli.so --help 2>&1 | head -3; LD_LIBRARY_PATH=\$L \$L/libllama_server.so --version 2>&1 | tail -4'"
echo "== morts"; $A logcat -d -b all | grep -iE "render.*(gone|crash|process)|am_kill|am_proc_died|am_crash|lowmemory|has died|Fatal signal|backtrace|SIGSEGV|SIGILL|SIGABRT|tombstone" | grep -iE "webview|testvitesse|fatal|signal|gone" | tail -30
echo "== journal"; timeout 90 adb logcat -d | grep -E "AndroidRuntime|page +:|FATAL|I page|chromium.*(ERROR|Uncaught)" | tail -40
timeout 90 adb logcat -d | grep -q "FATAL EXCEPTION.*" && timeout 90 adb logcat -d | grep -A12 "FATAL EXCEPTION" | grep -q $P && exit 1
timeout 90 adb shell pidof $P >/dev/null || exit 1
