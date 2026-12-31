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
if [ "${FLOWING:-}" = "1" ]; then
  # The flowing text: every word, every page (412 dp, the whole page), every press.
  timeout 65m adb shell am instrument -w -r -e class dev.rattil.ProofTest#everyWord,dev.rattil.ProofTest#everyPage,dev.rattil.ProofTest#everyPress \
    "$APP.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/instrument.log" 2>&1
  adb pull "/sdcard/Android/data/$APP/files/proof" "$OUT/" > /dev/null 2>&1 || true
else
  timeout 50m adb shell am instrument -w -r -e class dev.rattil.PrintedProofTest "$APP.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/instrument.log" 2>&1
  adb pull "/sdcard/Android/data/$APP/files/printed-proof" "$OUT/" > /dev/null 2>&1 || true
fi
# Android 11 keeps other apps' folders from the shell: as root, where they truly are.
if [ ! -d "$OUT/printed-proof" ] && [ ! -d "$OUT/proof" ]; then
  adb root > /dev/null 2>&1; sleep 4
  for d in printed-proof proof; do adb pull "/data/media/0/Android/data/$APP/files/$d" "$OUT/" > /dev/null 2>&1 || true; done
fi
grep -q "^OK (" "$OUT/instrument.log" || { tail -40 "$OUT/instrument.log"; exit 1; }
