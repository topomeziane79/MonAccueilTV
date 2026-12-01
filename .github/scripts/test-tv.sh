#!/bin/bash
mkdir -p test-output
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n com.monlauncher.tv/.MainActivity
sleep 60
adb exec-out screencap -p > test-output/accueil.png
if adb shell pidof com.monlauncher.tv; then echo "RESULTAT ACCUEIL: APP EN VIE"; else echo "RESULTAT ACCUEIL: APP MORTE"; fi

echo "== Écran Réglages =="
adb shell am start -n com.monlauncher.tv/.ReglagesActivity
sleep 8
adb exec-out screencap -p > test-output/reglages.png
if adb shell pidof com.monlauncher.tv; then echo "RESULTAT REGLAGES: OK"; else echo "RESULTAT REGLAGES: APP MORTE"; fi
echo "== Adhan avec la fenêtre du direct (télé allumée) =="
adb shell am start -n com.monlauncher.tv/.MainActivity
sleep 4
adb shell am broadcast -n com.monlauncher.tv/.AdhanReceiver --es priere Test
sleep 30
adb exec-out screencap -p > test-output/adhan-live.png
adb shell dumpsys activity activities | grep -m1 -i "topResumedActivity" | sed 's/^/ECRAN LIVE: /'
adb shell input keyevent KEYCODE_BACK
sleep 3
adb shell input keyevent KEYCODE_HOME
sleep 3

echo "== Test adhan avec la TV en veille =="
adb shell input keyevent KEYCODE_SLEEP
sleep 5
adb shell dumpsys power | grep -m1 mWakefulness= | sed 's/^/AVANT: /'
adb shell am broadcast -n com.monlauncher.tv/.AdhanReceiver --es priere Test
sleep 8
adb shell dumpsys power | grep -m1 mWakefulness= | sed 's/^/APRES: /'
sleep 20
adb exec-out screencap -p > test-output/adhan.png
adb shell dumpsys activity services com.monlauncher.tv | grep -m1 AdhanService && echo "RESULTAT ADHAN: SERVICE EN COURS" || echo "RESULTAT ADHAN: SERVICE ABSENT"
adb shell dumpsys activity activities | grep -m1 -i "topResumedActivity" | sed 's/^/ECRAN: /'

adb logcat -d > test-output/logcat.txt
echo "===== ERREURS ====="
grep -A40 "FATAL EXCEPTION" test-output/logcat.txt | head -80 || true
grep "MonAccueil" test-output/logcat.txt | grep -v "Live:" | head -40 || true
echo "===== DIRECT ====="
grep "Live:" test-output/logcat.txt | tail -15 || true
