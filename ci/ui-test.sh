#!/usr/bin/env bash
# Runs the test bot (app/src/androidTest) on the booted emulator, then pulls its screenshots.
# Plain `am instrument` instead of connectedAndroidTest so the app is not uninstalled before
# the screenshots are pulled.
set -uo pipefail

APP=dev.rattil.app
OUT=ui-shots
mkdir -p "$OUT"

# The phone's log as it happens, so a run that is cut short still says why.
adb logcat -c || true
adb logcat -v time > "$OUT/logcat.txt" 2>&1 &
LOGCAT=$!

# Each run of the bot has a time limit, so the screenshots are pulled even if one hangs;
# then what the screen showed is kept too.
run() { # name, minutes, class, [extra instrument arguments]
  timeout "$2m" adb shell am instrument -w -r ${4:-} -e class "$3" "$APP.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/$1.log" 2>&1
  local code=$?
  if [ "$code" -eq 124 ]; then
    echo "TIMED OUT after $2 minutes" >> "$OUT/$1.log"
    adb exec-out screencap -p > "$OUT/$1-timeout.png" 2>/dev/null || true
  fi
  return $code
}
passed() { grep -q "^OK (" "$OUT/$1.log" 2>/dev/null; }
fresh() { # a cleared phone, ready for the bot
  adb shell pm clear "$APP" > /dev/null
  # Android 13+ asks before notifications; the tour posts a reminder, so allow them up front.
  adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS || true
}
pull() { adb pull "/sdcard/Android/data/$APP/files/$1/." "$OUT/$2" > /dev/null 2>&1 || true; }

# What this run checks (ci/scope.sh: only what the push changed; a hand run checks all).
JOURNEY=${JOURNEY:-true}; AREAS=${AREAS:-all}; SMOOTH=${SMOOTH:-true}; BUNDLED=${BUNDLED:-true}

adb install -r apks/app-debug.apk
adb install -r apks/app-debug-androidTest.apk
fresh                                            # a true first launch every run
# Android's one-time "Viewing full screen" tip would cover the reader in every screenshot.
adb shell settings put secure immersive_mode_confirmations confirmed
# The emulator's own launcher sometimes stalls on Android 15 and its "isn't responding" box
# would cover the screenshots: system error boxes off (the app's own errors still fail tests).
adb shell settings put global hide_error_dialogs 1 || true

# PROOF=1 draws all 604 pages (ProofTest) and nothing else.
if [ "${PROOF:-}" = "1" ]; then
  run instrument 50 dev.rattil.ProofTest
  pull proof ""
  kill "$LOGCAT" 2>/dev/null || true
  passed instrument
  exit $?
fi

ok=0
# The journey: first launch, the Mushaf download, a Khatma, reading, every look, Arabic.
if [ "$JOURNEY" = "true" ]; then
  run instrument 45 dev.rattil.JourneyTest
  passed instrument || ok=1
  # How smoothly pages turn (frames.txt), after a passing journey. Measured, never gating.
  [ "$ok" -eq 0 ] && [ "$SMOOTH" = "true" ] && { run smoothness 5 dev.rattil.SmoothnessTest || true; }
  pull shots ""
fi

# The tour: the touched parts of the app in every state, in both languages (shots/tour).
# Without the journey, on the Play install, which has the Mushaf inside: nothing to download.
if [ "$ok" -eq 0 ] && [ "$AREAS" != "none" ]; then
  if [ "$JOURNEY" != "true" ]; then
    adb install -r apks/app-bundled.apk
    fresh
  fi
  run tour 95 dev.rattil.TourTest "-e areas $AREAS" || true
  mkdir -p "$OUT/tour"
  pull shots/tour tour/
  passed tour || ok=1
  [ -s "$OUT/tour/errors.txt" ] && ok=1
  [ -f "$OUT/tour/a11y.txt" ] && cat "$OUT/tour/a11y.txt" >> "$OUT/a11y.txt"
  [ -f "$OUT/tour/text.txt" ] && cat "$OUT/tour/text.txt" >> "$OUT/text.txt"
fi

# The Play install (BundledTest): the app from the bundle on a cleared phone; its pages must
# draw with nothing downloaded.
if [ "$ok" -eq 0 ] && [ "$BUNDLED" = "true" ]; then
  adb install -r apks/app-bundled.apk
  fresh
  run bundled 5 dev.rattil.BundledTest
  passed bundled || ok=1
  mkdir -p "$OUT/bundled"
  pull shots/bundled bundled/
fi
# Words cut short, clipped or over other words, at any text size (TextAudit): no release.
[ -s "$OUT/text.txt" ] && ok=1
kill "$LOGCAT" 2>/dev/null || true
ls -R "$OUT" | head -40
exit $ok
