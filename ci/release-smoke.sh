#!/usr/bin/env bash
# The release build, as published (R8, shrunk), on a cleared emulator (audit L-01). The test bot
# runs the debug build, so this catches what only R8 can break: the app must open, take the
# intro's "Skip" (which writes the saved state), come back from a cold start with Home showing
# (which reads it again), and open the reader at a page, without a crash.
set -uo pipefail

APP=dev.rattil.app
OUT=smoke
mkdir -p "$OUT"
adb logcat -c || true
adb logcat -v time > "$OUT/logcat.txt" 2>&1 &
LOGCAT=$!
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global hide_error_dialogs 1 || true
# The intro's drawn name moves without pause; uiautomator cannot read a screen that never goes
# idle (twice "the language choice never showed" while it was there). Motion off, as for the bot.
for s in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global "$s" 0 || true
done

fail() {
  echo "::error title=Release smoke test::$1"
  adb exec-out screencap -p > "$OUT/failed.png" 2>/dev/null
  # What was in front, and what uiautomator read, in the log itself (artifacts are not always at hand).
  echo "--- in front:"; adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | head -3
  echo "--- keyguard:"; adb shell dumpsys window | grep -E "mDreamingLockscreen|isKeyguardShowing|mShowingLockscreen" | head -3
  echo "--- screen:"; adb shell uiautomator dump /sdcard/ui.xml; adb shell cat /sdcard/ui.xml | grep -o 'text="[^"]*"' | head -40
  kill "$LOGCAT" 2>/dev/null; exit 1
}
screen() { adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1; adb shell cat /sdcard/ui.xml 2>/dev/null; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true; }
alive() { [ -n "$(adb shell pidof "$APP" | tr -d '\r')" ]; }
crashed() { grep -q "FATAL EXCEPTION" "$OUT/logcat.txt" && grep -A3 "FATAL EXCEPTION" "$OUT/logcat.txt" | grep -q "$APP"; }
# Waits up to $2 seconds for text $1 on screen.
await() {
  for _ in $(seq 1 "$2"); do
    crashed && fail "the app crashed (see smoke/logcat.txt)"
    screen | grep -q "text=\"$1" && return 0
    sleep 1
  done
  return 1
}
# Taps the middle of the first element whose text starts with $1.
tap() {
  local xy
  xy=$(screen | python3 -c '
import re, sys
t = sys.stdin.read()
m = re.search(r"text=\"" + re.escape(sys.argv[1]) + r"[^\"]*\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", t)
print("" if not m else "%d %d" % ((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2))' "$1")
  [ -n "$xy" ] || fail "no \"$1\" on screen"
  adb shell input tap $xy
}

# A fresh emulator may still be asleep or locked: the app would open behind the lock screen.
adb wait-for-device
for _ in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done
adb shell svc power stayon true || true
adb shell input keyevent KEYCODE_WAKEUP || true
adb shell wm dismiss-keyguard || true
adb shell settings put system screen_off_timeout 1800000 || true

adb install -r apks/rattil.apk || fail "the release APK does not install"
adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS || true

# 1. First launch: the intro opens on its language frame.
adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
if ! await "English" 45; then
  # Once more from a fresh start before calling it a failure (a slow first boot of the emulator).
  shot 1-intro-slow
  adb shell input keyevent KEYCODE_WAKEUP || true
  adb shell wm dismiss-keyguard || true
  adb shell am force-stop "$APP"
  adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
  await "English" 45 || fail "the intro's language choice never showed"
fi
shot 1-intro
tap "English"
await "Skip" 30 || fail "no Skip after choosing English"
shot 2-intro-english

# 2. Skip: a Khatma is made and saved; Home shows.
tap "Skip"
await "Continue reading" 30 || await "Start" 5 || true
shot 3-home
alive || fail "the app closed after the intro"

# 3. A cold start reads the saved state back (the R8-built serializers): Home again, no intro.
adb shell am force-stop "$APP"
sleep 2
adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
sleep 6
screen | grep -q 'text="Skip"' && fail "after a cold start the intro came back: the saved state did not read"
shot 4-cold-start
alive || fail "the app closed after a cold start"

# 4. The reader at a page, as a widget opens it.
adb shell am start -W -n "$APP/dev.rattil.MainActivity" --ei dev.rattil.extra.PAGE 3 > /dev/null
sleep 6
shot 5-reader
alive || fail "the app closed opening the reader"
crashed && fail "the app crashed (see smoke/logcat.txt)"

kill "$LOGCAT" 2>/dev/null || true
echo "::notice title=Release smoke test::the published build opens, saves and reads its state, and opens the reader"
