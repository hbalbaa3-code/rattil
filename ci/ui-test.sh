#!/usr/bin/env bash
# Runs one part of the test bot (app/src/androidTest) on the booted emulator, then pulls its
# screenshots. CI runs the parts side by side, each on its own emulator (ui-test.yml):
#   MODE=journey       the journey (first launch, the Mushaf download, a Khatma, reading, every
#                      look, Arabic), then page-turn timing
#   MODE=journey-only  the journey alone (the oldest Android Rattil supports)
#   MODE=tour PASS=en  one pass of the tour (en, ar, ar200, en200, ar130 or en130)
#   PROOF=1            all 604 pages for proofreading, nothing else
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

# The emulator's Wi-Fi sometimes comes up with no DNS server ("DnsAddresses: [ ]"): nothing
# resolves, the Mushaf cannot download and the journey fails though the app is fine (run of
# 11 Dec 2026 on Android 15). Wait for a DNS server; if none comes, Wi-Fi off and on once; if
# still none, stop before booted.txt, so the workflow tries again on a fresh emulator.
has_dns() { adb shell dumpsys connectivity 2>/dev/null | grep -q 'DnsAddresses: \[ /'; }
wait_dns() { # seconds
  local waited=0
  while [ "$waited" -lt "$1" ]; do has_dns && return 0; sleep 5; waited=$((waited + 5)); done
  has_dns
}
if ! wait_dns 120; then
  echo "No DNS server after 2 minutes; Wi-Fi off and on once"
  adb shell svc wifi disable || true; sleep 5; adb shell svc wifi enable || true
  if ! wait_dns 90; then
    echo "::warning title=Test bot::the emulator never got a DNS server (no network); trying a fresh emulator"
    echo "no DNS server on the emulator's network" > "$OUT/no-network.txt"
    kill "$LOGCAT" 2>/dev/null || true
    exit 1
  fi
fi
echo "Network: $(adb shell dumpsys connectivity | grep -o 'DnsAddresses: \[[^]]*\]' | head -1)"

# The emulator is up and online: a failure from here on is the bot's, not a boot or a network
# that went wrong (the workflow retries only those).
touch "$OUT/booted.txt"

# Each run of the bot has a time limit, so the screenshots are pulled even if one hangs;
# then what the screen showed is kept too.
run() { # name, minutes, class, [extra instrument arguments]
  timeout "$2m" adb shell am instrument -w -r ${4:-} -e class "$3" "$APP.test/androidx.test.runner.AndroidJUnitRunner" > "$OUT/$1.log" 2>&1
  local code=$?
  if [ "$code" -eq 124 ]; then
    echo "TIMED OUT after $2 minutes" >> "$OUT/$1.log"
    adb exec-out screencap -p > "$OUT/$1-timeout.png" 2>/dev/null || true
    # What every thread of the app (and the bot, in the same process) was waiting on.
    adb root > /dev/null 2>&1; sleep 3
    local pid; pid=$(adb shell pidof "$APP" | tr -d '\r')
    [ -n "$pid" ] && adb shell debuggerd -j "$pid" > "$OUT/$1-stacks.txt" 2>&1 || true
    # Is the screen still drawing with nobody touching it (an endless animation or layout)?
    { adb shell dumpsys gfxinfo "$APP" | grep -E "Total frames rendered|Janky"; sleep 5
      adb shell dumpsys gfxinfo "$APP" | grep -E "Total frames rendered|Janky"; } > "$OUT/$1-frames.txt" 2>&1 || true
  fi
  return $code
}
passed() { grep -q "^OK (" "$OUT/$1.log" 2>/dev/null; }
fresh() { # a cleared phone, ready for the bot
  adb shell pm clear "$APP" > /dev/null
  # Android 13+ asks before notifications; the tour posts a reminder, so allow them up front.
  adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS 2>/dev/null || true
}
pull() { adb pull "/sdcard/Android/data/$APP/files/$1/." "$OUT/$2" > /dev/null 2>&1 || true; }

MODE=${MODE:-journey}; PASS=${PASS:-all}

adb install -r apks/app-debug.apk
adb install -r apks/app-debug-androidTest.apk
fresh                                            # a true first launch every run
# Android's one-time "Viewing full screen" tip would cover the reader in every screenshot.
adb shell settings put secure immersive_mode_confirmations confirmed
# The emulator's own launcher sometimes stalls and its "isn't responding" box would cover the
# screenshots: system error boxes off (the app's own errors still fail tests), and the launcher
# itself off (it covered almost every Arabic 200 % shot, run 40; the bot never needs it).
adb shell settings put global hide_error_dialogs 1 || true
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher > /dev/null 2>&1 || true

if [ "${PROOF:-}" = "1" ]; then
  run instrument 50 dev.rattil.ProofTest
  pull proof ""
  kill "$LOGCAT" 2>/dev/null || true
  passed instrument
  exit $?
fi

ok=0
case "$MODE" in
  journey|journey-only)
    run instrument 45 dev.rattil.JourneyTest
    passed instrument || ok=1
    # Every page as a phone draws it: no stroke cut at the page's edge (edges.txt).
    run edges 20 dev.rattil.PageEdgesTest
    passed edges || ok=1
    # Updates read single files out of the release's zip by byte range: the phone's own HTTP stack
    # must really do it, through GitHub's redirect (Android 10's too: this part runs there as well).
    run rangefetch 5 dev.rattil.RangeFetchTest
    passed rangefetch || ok=1
    if [ "$MODE" = journey ]; then
      # How smoothly pages turn (frames.txt), after a passing journey. Measured, never gating.
      [ "$ok" -eq 0 ] && { run smoothness 5 dev.rattil.SmoothnessTest || true; }
    fi
    pull shots ""
    ;;
  tour)
    # The tour downloads the Mushaf once as a reader would (TourTest waits for it), then looks.
    fresh
    # The pass's language and text size before the app opens (the tour then leaves them).
    case "$PASS" in ar*) adb shell cmd locale set-app-locales "$APP" --locales ar || true ;; esac
    case "$PASS" in *200) adb shell settings put system font_scale 2.0 ;; *130) adb shell settings put system font_scale 1.3 ;; esac
    # The largest Display size: the density at which the screen's short side is 320 dp, as
    # Android's own Display size setting allows at most (accessibility review, 11 Dec 2026).
    if [ "$PASS" = arbig ]; then
      short=$(adb shell wm size | sed -n 's/.*: *\([0-9]*\)x\([0-9]*\).*/\1 \2/p' | tail -1 | awk '{print ($1<$2)?$1:$2}')
      [ -n "$short" ] && adb shell wm density $(( short * 160 / 320 )) && adb shell wm density
    fi
    run tour 60 dev.rattil.TourTest "-e passes $PASS" || true
    mkdir -p "$OUT/tour"
    pull shots/tour tour/
    passed tour || ok=1
    [ -s "$OUT/tour/errors.txt" ] && ok=1
    [ -f "$OUT/tour/a11y.txt" ] && cat "$OUT/tour/a11y.txt" >> "$OUT/a11y.txt"
    [ -f "$OUT/tour/text.txt" ] && cat "$OUT/tour/text.txt" >> "$OUT/text.txt"
    [ -f "$OUT/tour/checks.txt" ] && cat "$OUT/tour/checks.txt" >> "$OUT/checks.txt"
    ;;
esac

kill "$LOGCAT" 2>/dev/null || true

# Strict mode (the bot's build only): a write or network call on the main thread, or a file or
# receiver left open, from Rattil's own code fails the run (strict.txt).
python3 - "$OUT/logcat.txt" "$OUT/strict.txt" <<'PY'
import re, sys
lines = open(sys.argv[1], errors="replace").read().splitlines()
found, block = [], None
def close(b):
    if not b: return
    ours = [l for l in b["frames"] if "at dev.rattil." in l and "Test" not in l and ".test." not in l]
    if ours:
        found.append(f'{b["kind"]}\t{ours[0].strip()}')
for l in lines:
    m = re.search(r"/StrictMode\(\s*\d+\):\s?(.*)$", l)
    if not m:
        close(block); block = None; continue
    body = m.group(1)
    if "StrictMode policy violation" in body or body.startswith("A resource was acquired"):
        close(block)
        kind = re.search(r"(\w+Violation)", body)
        block = {"kind": kind.group(1) if kind else body[:60], "frames": []}
    elif block is not None:
        block["frames"].append(body)
close(block)
found = sorted(set(found))
if found:
    open(sys.argv[2], "w").write("\n".join(found) + "\n")
PY
[ -s "$OUT/strict.txt" ] && ok=1
# Words cut short, clipped or over other words, at any text size (TextAudit): no release.
[ -s "$OUT/text.txt" ] && ok=1
ls -R "$OUT" | head -40
exit $ok
