#!/bin/bash
mkdir -p test-output
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n com.monlauncher.tv/.MainActivity
sleep 60
adb exec-out screencap -p > test-output/ecran.png
adb logcat -d > test-output/logcat.txt
adb logcat -d -b crash > test-output/crash.txt || true
if adb shell pidof com.monlauncher.tv; then echo "RESULTAT: APP EN VIE"; else echo "RESULTAT: APP MORTE"; fi
echo "===== ERREURS ====="
grep -A40 "FATAL EXCEPTION" test-output/logcat.txt | head -80 || true
grep "MonAccueil" test-output/logcat.txt | head -40 || true
