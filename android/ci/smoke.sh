#!/bin/bash
# Usage: smoke.sh NEW.apk LEGACY_ONLY.apk PREVIOUS.apk...
# 1. Installs the earlier versions one after another, like on the user's phone.
# 2. Installs the new build as an update (must work: same app, data is kept).
# 3. With the new key (ROTATED=true): an APK signed only with the old, public key must be refused.
# 4. Starts the app and fails on a crash.
set -euo pipefail
NEW=$1; LEGACY=$2; shift 2
PKG=com.einnahme.tracker
for OLD in "$@"; do
  adb install -r "$OLD"
  adb shell dumpsys package $PKG | grep -m1 versionName
done
adb install -r "$NEW"
adb shell dumpsys package $PKG | grep -m1 versionName
echo "Update über die bisherige Version: OK"
if [ "${ROTATED:-false}" = "true" ]; then
  if adb install -r "$LEGACY" 2>&1 | tee legacy.txt | grep -q "Success"; then
    echo "FEHLER: Eine nur mit dem alten Schlüssel signierte APK wurde angenommen."; exit 1
  fi
  cat legacy.txt
  echo "Nur mit altem Schlüssel signierte APK wird abgelehnt: OK"
fi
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
