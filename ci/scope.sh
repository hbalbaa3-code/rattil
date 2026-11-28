#!/usr/bin/env bash
# What the test bot checks for one push: only what the push changed (owner: GitHub minutes
# are limited). Reads the files changed between BASE and HEAD and writes to $GITHUB_OUTPUT:
#   bot      true when the emulator is needed at all
#   journey  the full first-launch journey (download, a Khatma, reading, looks, Arabic)
#   areas    tour areas to shoot in both languages ("all", a comma list, or "none")
#   smooth   page-turn timing (reader changes only)
#   bundled  the Play install (the Mushaf inside)
# FULL=1 (a hand run, or "[full]" in the commit message) checks everything.
set -euo pipefail
BASE=${1:-}
HEAD=${2:-HEAD}
OUT=${GITHUB_OUTPUT:-/dev/stdout}
ALL="intro,home,plan,record,widgets,index,search,reader,settings,notify"

emit() { # bot journey areas smooth bundled why
  { echo "bot=$1"; echo "journey=$2"; echo "areas=${3:-none}"; echo "smooth=$4"; echo "bundled=$5"; } >> "$OUT"
  echo "::notice title=Bot scope::journey $2, tour: ${3:-none}, page turns $4, Play install $5 ($6)"
}

if [ "${FULL:-}" = "1" ] || [ -z "$BASE" ] || [ "$BASE" = "0000000000000000000000000000000000000000" ] \
  || ! git cat-file -e "$BASE^{commit}" 2>/dev/null; then
  emit true true all true true "a full run"
  exit 0
fi

files=$(git diff --name-only "$BASE" "$HEAD")
journey=false; smooth=false; bundled=false; areas=""
add() { for a in "$@"; do case ",$areas," in *",$a,"*) ;; *) areas="${areas:+$areas,}$a" ;; esac; done; }

M=app/src/main/java/dev/rattil
for f in $files; do
  case "$f" in
    # The bot itself, or how it runs: everything.
    ci/*|.github/workflows/*)
      emit true true all true true "the bot changed"; exit 0 ;;
    app/src/androidTest/*/TourTest.kt) add ${ALL//,/ } ;;
    app/src/androidTest/*/JourneyTest.kt) journey=true ;;
    app/src/androidTest/*/SmoothnessTest.kt) journey=true; smooth=true ;;
    app/src/androidTest/*/BundledTest.kt) bundled=true ;;
    app/src/androidTest/*) journey=true ;;
    $M/model/Stats.kt) add record ;;
    $M/model/QuranSearch.kt) add search reader ;;
    # The app's heart and its data: the journey walks through all of it.
    $M/model/*|$M/data/*|$M/MainViewModel.kt|$M/MainActivity.kt|$M/RattilApp.kt|$M/ui/RattilRoot.kt)
      journey=true ;;
    $M/ui/theme/*|$M/ui/Components.kt|$M/ui/Util.kt|$M/ui/Grain.kt|$M/ui/Ornament.kt|$M/ui/StarGeometry.kt)
      journey=true; add ${ALL//,/ } ;;
    $M/ui/DayClock.kt|$M/ui/QuranLines.kt|$M/ui/MushafGlyphs.kt|$M/ui/Hadith.kt)
      journey=true; add home reader plan ;;
    $M/ui/intro/*) journey=true; add intro ;;
    $M/ui/home/*) journey=true; add home ;;
    $M/ui/reader/*) journey=true; smooth=true; add reader ;;
    $M/ui/download/*) journey=true; bundled=true; add home ;;
    $M/ui/plan/*) add plan ;;
    $M/ui/khatma/*) add record ;;
    $M/ui/settings/*) add settings ;;
    $M/ui/search/*) add search ;;
    $M/ui/index/*) add index ;;
    $M/widget/*) journey=true; add widgets ;;
    $M/notify/*) add notify settings ;;
    app/src/main/assets/*|mushaf/*|gradle.properties) journey=true; bundled=true ;;
    app/src/main/AndroidManifest.xml|app/build.gradle.kts|build.gradle.kts|settings.gradle.kts|gradle/*)
      journey=true; bundled=true ;;
    app/src/main/res/values*/strings.xml) ;;  # by the strings themselves, below
    app/src/main/res/*) journey=true; add settings ;;
    app/src/test/*) ;;  # unit tests run in the build
    *) ;;
  esac
done

# Strings: the screens whose words changed, by each string's name.
for key in $(git diff -U0 "$BASE" "$HEAD" -- 'app/src/main/res/values*/strings.xml' \
  | grep -E '^[+-] *<(string|plurals) name="' | sed -E 's/.*name="([^"]+)".*/\1/' | sort -u); do
  case "$key" in
    intro_*) add intro ;;
    plan_*|ramadan_*|pace_*|unit_*|where_*) add plan ;;
    history_*|record_*|reading_*|completed_*|completion_*|letter_*|khatma_*|ordinal*) add record ;;
    settings_*|backup_*|feedback*|licence*|icon_*|look_*|city_*) add settings ;;
    search_*) add search ;;
    index_*) add index ;;
    reader_*|moment_*|closing_*|a11y_page*|a11y_ayat*) add reader ;;
    reminder_*|notification_*|notify_*) add notify ;;
    hadith_*) add notify plan record ;;
    widget_*) add widgets ;;
    welcome_*|gap_*|hint_*|today_*|home_*|paper_*|catch_up*|one_page*|whats_new*|recovery_*|after_reading*|keep_reading*|start_*|seal_*|a11y_sittings*)
      add home ;;
    *) add ${ALL//,/ } ;;  # a word used everywhere
  esac
done

bot=false
{ [ "$journey" = true ] || [ -n "$areas" ] || [ "$bundled" = true ]; } && bot=true
emit "$bot" "$journey" "$areas" "$smooth" "$bundled" "$(echo "$files" | wc -l | tr -d ' ') files changed"
