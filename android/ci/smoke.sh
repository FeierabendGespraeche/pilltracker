#!/bin/bash
# Installs the version that is on the phone, updates it with the new build, starts the app
# and fails on a crash. Usage: smoke.sh NEW.apk PREVIOUS.apk
set -euo pipefail
NEW=$1; OLD=$2; PKG=com.einnahme.tracker
adb install "$OLD"
adb shell dumpsys package $PKG | grep -m1 versionName
# Must succeed as an update: same package and signing key, higher version. Data stays.
adb install -r "$NEW"
adb shell dumpsys package $PKG | grep -m1 versionName
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n $PKG/.LaunchActivity
sleep 15
adb exec-out screencap -p > screenshot-android.png
adb logcat -d > logcat.txt
if grep -q "FATAL EXCEPTION" logcat.txt; then grep -A40 "FATAL EXCEPTION" logcat.txt; exit 1; fi
PID=$(adb shell pidof $PKG || true)
if [ -z "$PID" ]; then echo "App läuft nicht mehr"; tail -100 logcat.txt; exit 1; fi
echo "App läuft (pid $PID), kein Absturz."
