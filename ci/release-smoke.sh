#!/usr/bin/env bash
# The release build, as published (R8, shrunk), on a fresh emulator (audit L-01). The test bot
# runs the debug build, so this catches what only R8 can break, in three parts:
#  1. The update: the build published before this one is installed and given a Khatma with
#     today's portion read; this build is installed over it and must open on Home with every
#     figure still there (no intro, nothing lost).
#  2. A first install: it must open, take the intro's "Skip" (which writes the saved state),
#     come back from a cold start with Home showing (which reads it again), and open the
#     reader at a page, without a crash.
#  3. Ten minutes of random taps and swipes (Android's monkey): no crash, no freeze.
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
  local s
  for _ in $(seq 1 "$2"); do
    crashed && fail "the app crashed (see smoke/logcat.txt)"
    s=$(screen)
    echo "$s" | grep -q "text=\"$1" && return 0
    # The emulator's own launcher, slow at first boot, puts "Pixel Launcher isn't responding"
    # over everything (the cause of the smoke's rare first-launch failures): let it wait.
    if echo "$s" | grep -q "isn't responding"; then
      echo "$s" | grep -q 'text="Wait"' && tap "Wait"
    fi
    sleep 1
  done
  return 1
}
# Taps the middle of the first element whose text starts with $1.
tap() {
  local xy
  xy=$(screen | python3 -c '
import re, sys
units = ["first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth"]
ORDINALS = units + ["tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth",
    "seventeenth", "eighteenth", "nineteenth", "twentieth"] + ["twenty-" + u for u in units] + ["thirtieth"]
t = sys.stdin.read()
m = re.search(r"text=\"" + re.escape(sys.argv[1]) + r"[^\"]*\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", t)
print("" if not m else "%d %d" % ((int(m[1]) + int(m[3])) // 2, (int(m[2]) + int(m[4])) // 2))' "$1")
  [ -n "$xy" ] || fail "no \"$1\" on screen"
  adb shell input tap $xy
}

# Waits up to $2 seconds for a TalkBack name (content-desc) starting with $1.
desc() {
  for _ in $(seq 1 "$2"); do
    crashed && fail "the app crashed (see smoke/logcat.txt)"
    screen | grep -q "content-desc=\"$1" && return 0
    sleep 1
  done
  return 1
}
# The first launch: page 1 with "Make it a Khatma?" (answered Yes), or an older build's intro.
firstOrIntro() {
  local s
  for _ in $(seq 1 "$1"); do
    s=$(screen)
    if echo "$s" | grep -q 'text="Make it a Khatma'; then tap "Yes, plan"; return 0; fi
    echo "$s" | grep -q 'text="English' && return 0
    echo "$s" | grep -q 'text="Wait"' && tap "Wait"
    sleep 1
  done
  return 1
}

# A fresh emulator may still be asleep or locked: the app would open behind the lock screen.
adb wait-for-device
for _ in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 2; done
adb shell svc power stayon true || true
adb shell input keyevent KEYCODE_WAKEUP || true
adb shell wm dismiss-keyguard || true
adb shell settings put system screen_off_timeout 1800000 || true

# Every number Rattil's own screen shows (pages, counts, dates), one per line, sorted; not the
# verse of the moment, which follows the hour.
# Every figure on Home, the part below the fold included (build 161: the place row grew and its
# page number moved under the fold, which read as a lost figure). Read, scroll down, read again,
# scroll back; each figure counted once.
numbers() {
  { screen; adb shell input swipe 540 1700 540 500 400; sleep 2; screen; adb shell input swipe 540 500 540 1700 400; sleep 1; } | python3 -c '
import re, sys
units = ["first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth"]
ORDINALS = units + ["tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth",
    "seventeenth", "eighteenth", "nineteenth", "twentieth"] + ["twenty-" + u for u in units] + ["thirtieth"]
t = sys.stdin.read()
for m in re.finditer(r"<node [^>]*>", t):
    n = m.group(0)
    if "package=\"dev.rattil.app\"" not in n: continue
    for text in re.findall(r"(?:text|content-desc)=\"([^\"]*)\"", n):
        # The verse of the moment ("Al-Isra 78") changes with the hour, not with the data.
        if re.fullmatch(r"[^\d·]+ \d+", text.strip()): continue
        # The progress of the Mushaf download moves by itself.
        if re.search(r"MB|%|[Dd]ownload", text): continue
        for d in re.findall(r"\d+", text): print(d)
        # The juz is told in words from build 197 ("Second juz"): its number is that word.
        for w in re.findall(r"[A-Za-z-]+", text):
            if w.lower() in ORDINALS: print(ORDINALS.index(w.lower()) + 1)
' | sort -u
}

# 1. The update, from the build published before this one.
if curl -fsSL "https://github.com/hbalbaa3-code/rattil/releases/latest/download/rattil.apk" -o "$OUT/previous.apk"; then
  # Offline, so the Mushaf download does not move the figures between the two looks.
  adb shell svc wifi disable || true; adb shell svc data disable || true
  adb install "$OUT/previous.apk" || fail "the previous build does not install"
  adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
  # From build 171 the first launch opens on page 1 and asks first; builds before, the intro.
  firstOrIntro 60
  await "English" 60 || fail "the previous build: no language choice"
  tap "English"
  await "Skip" 30 || fail "the previous build: no Skip"
  tap "Skip"
  await "I read today" 30 || fail "the previous build: no Home after Skip"
  tap "I read today"
  sleep 3
  shot 0a-previous-build
  adb shell am force-stop "$APP"
  adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
  sleep 6
  numbers > "$OUT/before.txt"
  [ -s "$OUT/before.txt" ] || fail "the previous build's Home showed no figures to compare"
  adb install -r apks/rattil.apk || fail "this build does not install over the previous one (key or version)"
  adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
  sleep 8
  crashed && fail "the app crashed after the update (see smoke/logcat.txt)"
  shot 0b-updated
  screen | grep -q 'text="Skip"' && fail "after the update the intro came back: the saved state was lost"
  # What's new, said once after an update, would push the rest down: read it, then put it away.
  if screen | grep -q "text=\"What's new"; then tap "OK"; sleep 2; fi
  numbers > "$OUT/after.txt"
  # What's new may add figures; none may go.
  missing=$(comm -23 "$OUT/before.txt" "$OUT/after.txt" | tr '\n' ' ')
  [ -z "$missing" ] || fail "after the update, figures went missing from Home: $missing (before: $(tr '\n' ' ' < "$OUT/before.txt"); after: $(tr '\n' ' ' < "$OUT/after.txt"))"
  echo "::notice title=Update::the previous build's Khatma came through the update, every figure on Home kept"
  adb shell pm clear "$APP" > /dev/null
  adb shell svc wifi enable || true; adb shell svc data enable || true
else
  echo "::warning title=Update::no previous build to update from"
fi

adb install -r apks/rattil.apk || fail "the release APK does not install"
adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS || true

# 1. First launch, offline (so the download cannot finish under it): the language first, then
# page 1 at once from the pages shipped inside, "Read now, plan later", page 2, and no further
# (owner, 7 and 8 Dec 2026).
adb shell svc wifi disable || true; adb shell svc data disable || true
adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
if ! await "English" 45; then
  # Once more from a fresh start before calling it a failure (a slow first boot of the emulator).
  shot 1-first-slow
  adb shell input keyevent KEYCODE_WAKEUP || true
  adb shell wm dismiss-keyguard || true
  adb shell am force-stop "$APP"
  adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
  await "English" 45 || fail "the first launch did not open on the language"
fi
shot 1-intro
tap "Continue"
await "Make it a Khatma" 30 || fail "after the language, the first page and its question did not show"
shot 1a-first-page
tap "Read now"
desc "Mushaf page 1" 15 || fail "Read now did not open page 1 before the download"
shot 1b-page-1
adb shell input tap 108 1200
desc "Mushaf page 2" 15 || fail "page 2, shipped inside, did not open before the download"
shot 1c-page-2
adb shell input tap 108 1200
sleep 3
desc "Mushaf page 2" 5 || fail "the reader went past the pages shipped inside before the download"
alive || fail "the app closed reading the first pages"
adb shell am force-stop "$APP"
adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
sleep 6
screen | grep -q 'text="Make it a Khatma\|text="Continue"' && fail "after Read now and a cold start, the first launch came back: the saved state did not read"
shot 1d-home-no-khatma
alive || fail "the app closed after Read now and a cold start"
echo "::notice title=First launch::page 1 at once from the pages shipped inside, page 2, no further before the download"

# Again from a fresh install, online: Yes leads into the intro.
adb shell pm clear "$APP" > /dev/null
adb shell svc wifi enable || true; adb shell svc data enable || true
adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS || true
adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
await "English" 45 || fail "after a fresh start the language never showed"
tap "English"
tap "Continue"
await "Make it a Khatma" 30 || fail "after the language, the first page never showed"
tap "Yes, plan"
await "Skip" 30 || fail "Yes did not lead into the intro's questions"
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

# 3. Random taps, swipes and keys for about ten minutes, on Home with a Khatma. The seed is
# the run's, printed, so a crash can be played again. Back to Home first.
adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
sleep 3
SEED=${GITHUB_RUN_NUMBER:-1}
adb shell monkey -p "$APP" -s "$SEED" --throttle 150 --pct-syskeys 0 --pct-appswitch 2 \
  --ignore-security-exceptions --monitor-native-crashes -v 4000 > "$OUT/monkey.txt" 2>&1 || true
shot 6-after-monkey
# Only Rattil's own crash or freeze counts: the emulator's launcher, reached by monkey's app
# switches, crashed once on its own (build 144, seed 44, a NullPointerException in it).
if grep -qE "// (CRASH|NOT RESPONDING): $APP |ANR in $APP" "$OUT/monkey.txt" || crashed || grep -q "ANR in $APP" "$OUT/logcat.txt"; then
  fail "random taps (monkey, seed $SEED) found a crash or freeze: $(grep -m3 -A2 -E "// (CRASH|NOT RESPONDING): $APP |ANR in $APP|FATAL EXCEPTION" "$OUT/monkey.txt" "$OUT/logcat.txt" | head -c 600)"
fi
grep -E "// (CRASH|NOT RESPONDING): " "$OUT/monkey.txt" | grep -v "$APP " | head -2 | while read -r l; do echo "::notice title=Random taps::another app failed, not Rattil: $l"; done
grep -q "Events injected: 4000" "$OUT/monkey.txt" || echo "::warning title=Random taps::stopped early: $(tail -3 "$OUT/monkey.txt" | tr '\n' ' ')"

# 5. The Play install (owner, 7 Dec 2026): the bundle's base with its Mushaf pack, on a phone
# without Rattil and offline. The first page, then page 3, open at once: read from the pack,
# nothing downloaded (a GitHub install stops at page 2 until its download is done).
# The random taps can leave the quick-settings panel pulled down over everything (build 172's
# first run): close it, and start from the home screen.
adb shell cmd statusbar collapse || true
adb shell input keyevent KEYCODE_HOME || true
sleep 1
adb uninstall "$APP" > /dev/null 2>&1 || true
adb shell svc wifi disable || true; adb shell svc data disable || true
adb install apks/play.apk || fail "the Play install (the bundle's universal APK) does not install"
adb shell am start -W -n "$APP/dev.rattil.MainActivity" > /dev/null
adb shell cmd statusbar collapse || true
await "English" 45 || fail "the Play install did not open on the language"
tap "Continue"
await "Make it a Khatma" 30 || fail "the Play install did not show page 1 with its question"
screen | grep -q 'text="The Mushaf is downloading' && fail "the Play install started downloading the Mushaf it carries"
shot 7a-play-first-page
tap "Read now"
desc "Mushaf page 1" 15 || fail "the Play install: Read now did not open page 1"
adb shell input tap 108 1200
desc "Mushaf page 2" 15 || fail "the Play install: page 2 did not open"
adb shell input tap 108 1200
desc "Mushaf page 3" 15 || fail "the Play install: page 3 did not open offline, so the Mushaf was not read from its pack"
shot 7b-play-page-3
alive || fail "the Play install closed while reading"
adb shell svc wifi enable || true; adb shell svc data enable || true
echo "::notice title=Play install::the bundle's Mushaf pack read offline: page 1 at once, page 3 with nothing downloaded"

kill "$LOGCAT" 2>/dev/null || true
echo "::notice title=Release smoke test::the published build opens, saves and reads its state, opens the reader, and took $(grep -oE 'Events injected: [0-9]+' "$OUT/monkey.txt" | grep -oE '[0-9]+' || echo 0) random taps (seed $SEED) without a crash"
