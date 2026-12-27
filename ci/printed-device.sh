#!/usr/bin/env bash
# On the booted emulator: the app draws all 604 printed pages (PrintedProofTest), then they are pulled.
set -uo pipefail
APP=dev.rattil.app
OUT=device
mkdir -p "$OUT"
adb logcat -c || true
adb logcat -v time > "$OUT/logcat.txt" 2>&1 &
adb install -r apks/app-debug.apk
adb install -r apks/app-debug-androidTest.apk
adb shell pm clear "$APP" > /dev/null
timeout 50m adb shell am instrument -w -r -e class dev.rattil.PrintedProofTest "$APP.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/instrument.log" 2>&1
adb pull "/sdcard/Android/data/$APP/files/printed-proof" "$OUT/" > /dev/null 2>&1 || true
grep -q "^OK (" "$OUT/instrument.log" || { tail -40 "$OUT/instrument.log"; exit 1; }
