# Rattil — working notes

Personal Khatma app ("رتّل — ختمة على مُكث") for the owner's Samsung Galaxy A56. Kotlin +
Jetpack Compose, Arabic and English. See README.md for features and the project map.

## The owner's rule

Build a thing once, bulletproof, and take the time that needs; where the hard route is a must, take
it (owner, 7 Dec 2026). No shortcut that has to be redone, no "good enough for now". It goes with
"Ask first" (below): lay the change out, wait for the go, then do it properly.

## How changes ship

- No local Android SDK is needed. Every push to `main` runs `.github/workflows/build.yml`:
  1. **build**: unit tests, lint (errors fail the build), release APK, and a check that the
     bundled Quran index matches the rattil-data release.
  2. **ui-test** (`ui-test.yml`, in parallel), **only when asked** (owner, build 158: a push is
     gated by the build and release-smoke; Actions → Build → Run workflow with "bot" before a
     tester build, or Actions → Test bot by hand): the test bot, every part on its own fresh
     emulator at once (about 45 minutes in all; the emulator's own launcher is switched off, its "isn't responding" box covered the screenshots): the journey (`JourneyTest`: first launch, Mushaf
     download, a Khatma, reading, every look, Arabic and a phone set to 0–9, then `SmoothnessTest`; on Android 15 a screen closed by a language switch can stay on Compose test's list with a layout it never does, so after 20 s `Settle.kt` lays it out once and writes settle.txt, 11 Dec) on
     Android 15 as on the A56; the journey again on Android 10 (API 29, the oldest Rattil
     supports); and the tour's six passes (`TourTest` with `-e passes en|ar|ar200|en200|ar130|en130`, each
     downloading the Mushaf at its start). An emulator that never boots is tried once more (`ui-shots/booted.txt`
     marks a boot); a part that fails is never retried. The `report` job gathers every part's
     screenshots into the rolling pre-release `ui-shots` (`ui-shots.zip`; Android 10's under
     `oldest/`), pass or fail. Can also be run by hand from Actions.
  3. **release-smoke** (after **build**, beside the bot): the release APK as published (R8) on its
     own emulator (`ci/release-smoke.sh`), in three parts: the **update** (the build published
     before is installed, Skip, today's portion marked read on paper; this build installed over
     it must open on Home, no intro, with every figure Home showed still there: "Update"
     notice); a **first install**, offline first (page 1 at once, "Read now", page 2 and no further, a
     cold start with no first page again), then online (Yes, the intro, Skip, a cold start on Home, the
     reader; audit L-01);
     then ten minutes of **random taps** (`monkey`, seed = run number, printed): any crash or
     freeze fails; last, the **Play install** (the bundle's universal APK, throwaway key, offline:
     page 1 at once and page 3 from the pack). The update is checked offline (the download's progress, and the verse of the
     moment, are not compared); the emulator launcher's "isn't responding" box is waited out. The bot runs the debug build, so this is the only check of what R8 ships.
     Gates publishing.
  4. **publish**: after **build** and **release-smoke** pass (and **ui-test**, when it ran), GitHub Release `build-N` with
     `rattil.apk` (to install directly) and `rattil.aab` (for Google Play). A failing bot means
     no release (owner's choice since build 14).
- The bot runs on Android 15 (API 35, as on the A56), notifications granted up front.
- The repository is public, so Actions cost nothing (owner, 1 Dec 2026): every push checks
  everything; the only cost is waiting, hence the parallel parts. Pushes touching only
  `*.md`/`store/` build nothing; a run overtaken by a newer push stops itself.
- Strict mode in the bot's build (`RattilApp`, debug only): a write or network call on the main
  thread, or a file or receiver left open, from Rattil's own code fails the bot (`strict.txt`,
  the "Strict mode" notice).
- Saved files are guarded by unit tests: `SavedFilesTest` reads a full saved state and backup
  as each version wrote them (`app/src/test/resources/saved/`, value for value) and fails when
  the format changes until a file of the new format is added (never edit an old one);
  `DamagedFilesTest` reads thousands of damaged copies (cut, changed, junk, wrong types): never
  a crash, whatever is read is sound, the Khatma and the record kept whenever their own part
  is whole.
- After a passing journey the bot measures page turns (`SmoothnessTest`: sixteen volume-key
  turns with animations on, frame times from the window) and posts them as the "Page turns"
  notice (`frames.txt` in ui-shots). Emulator, software drawing: compare builds, never gates.
- The bot also lists anything tappable with no name for TalkBack (`a11y.txt`, the "TalkBack"
  annotation) on every screenshot, runs Android's own accessibility checks (the Accessibility
  Test Framework, as Accessibility Scanner does: `A11yChecks`, `checks.txt`, the "Accessibility
  checks" warning, never gating) on every shot, and tours Arabic at the largest Display size
  (`arbig`: CI sets the density so the short side is 320 dp; accessibility review, 11 Dec 2026), and shoots Home, the plan, Settings, the reader's
  controls and the phone on its side (one large page, two pages) at 130 % and 200 % text
  (`17*-text*`). The bot turns the phone only on the main thread (`JourneyTest.turn`): asked from its own thread the rebuilt screen raced it and the bot waited for ever (runs 32–38). The tour does not turn the phone. The tour runs every screen four times: English
  and Arabic, then both again at 200 % text (`ar200-`, `en200-`), each pass on its own emulator. Every
  shot's words are checked (`TextAudit`): a line dropped or ellipsized, text clipped by its box,
  or words over other words (Home's greeting and reader cards only within their own layer),
  listed in `text.txt` and the "Words" notice (fitted labels too: `FitText` exposes what it drew, and one wider than its room even at its smallest is "too wide"); any at all fails the bot (no release). Short labels in fixed places use `FitText`
  (`ui/Components.kt`: its own small Layout, measured for its room and drawn; Compose's auto-size
  hung the bot and BoxWithConstraints breaks inside intrinsic rows): at large text they step down to fit, never cut or break a word; the
  record's figures go to two rows above 115 % text. Choices are `selectable` (Role.RadioButton),
  screen titles are headings, and the reader offers next/previous page and the controls as
  TalkBack actions.
- The proof: Actions → Test bot → Run workflow with "proof" draws all 604 pages as the reader
  does (`ProofTest`) and publishes them as the `mushaf-proof` pre-release, to look through.
- Publishing on Google Play: `store/` (listing texts, Data safety answers, checklist). The
  privacy policy is `PRIVACY.md` in the public rattil-data repo. The developer on Play is
  **Retrofit Labs**. Owner's decision (30 Nov 2026): no production release until the closed test
  is done and the King Fahd Complex has answered in writing about the fonts (it did, 6 Dec 2026).
- Look at the bot's screenshots after any UI change, not only at the test result.
- This repository is public (free Actions minutes). Its history began clean on 28 Nov 2026; the
  builds up to 76 live in the private `rattil-private`. Never commit a key, a password or a
  token here.
- Signed with the owner's key, which is never in the repository: the Actions secrets
  `RATTIL_KEYSTORE` (the .jks, base64) and `RATTIL_KEY_PASSWORD`, decoded by the "Signing key"
  step; without them the build fails rather than publish an APK that cannot update. The owner
  keeps the file. Updates install over the previous version and keep the Khatma. Never change
  the key, the `applicationId` (`dev.rattil.app`) or its password.
- `versionCode` is the Actions run number plus 100 (above the private repo's builds); don't
  hard-code it. Releases are `build-N` with that number.

## The Mushaf data

The 604 QPC V2 page fonts and page layouts (~110 MB zip, ~160 MB unpacked) are downloaded by
the app on first use into `files/mushaf/vN` (`data/MushafData.kt`) through Android's
DownloadManager (goes on with the app closed, no permission), then checked against the SHA-256
pinned in `gradle.properties` (`rattil.mushafSha256` → `BuildConfig.MUSHAF_DATA_SHA256`; the
release's own manifest must carry the same hash and version, `MushafInstaller.trusted`, so a
replaced release is refused) and unpacked all-or-nothing (`data/MushafInstaller.kt`, unit-tested), either
by `data/MushafDownloadDone` (DOWNLOAD_COMPLETE) or the next time the app opens.

- **Updates fetch only what changed** (owner, 7 Dec 2026; `data/MushafUpdater.kt`, `FilesManifest.kt`,
  `MushafFolders`; tested in `MushafUpdaterTest`, `FilesManifestTest`). The full zip is only for a
  first install. A later data release also ships `mushaf-vN.files.json` (every file's path, size,
  SHA-256 and place in the zip). A build that pins newer data than the folder it reads
  (`rattil.mushafFilesSha256`, the manifest's SHA-256, pinned like the zip's; the build refuses data
  v2 or later without it) fetches that manifest in the background, hashes the files it has, and reads
  only the changed ones out of the new zip by byte range (`HttpMushafSource`; neighbouring files in
  one request, because GitHub throttles bursts with 429 and `Retry-After`: measured, about 40
  requests in a few seconds), each checked against its hash. Everything goes into `files/mushaf/vN.upd`
  beside the folder being read (kept files hard-linked, else copied), is hashed once more, gets its
  marker last, and the folder is renamed to `vN`. Rules that must not be broken:
  - the folder being read is never touched; it is read all through the session, and `vN` from the
    next start (older folders and stale `.upd` ones go then, `MushafFolders.leftovers`);
  - nothing becomes `vN` unless every file in it was verified; a stop at any moment leaves `vN.upd`
    with the verified files, which the next run keeps; a file that will not verify twice wipes it;
  - a reader who has any whole Mushaf is never asked to download again (`MushafFolders.readable`:
    the target's folder, else the newest older whole one; a higher version is never read);
  - the manifest is trusted only as the pinned hash, every path is checked (no `..`, no marker name),
    a format this build does not know is refused; a refused or damaged update is tried at most three
    times per build (a hotel's sign-in page can stand in for the manifest), network and storage
    failures never count;
  - small updates (up to 15 MB, `QUIET_UPDATE_BYTES`) are silent; a larger one shows one quiet line on
    Home (`MushafUpdateLine`, `mushaf_updating`); never a button or a wait;
  - fonts are copied or fetched as they are, never converted or re-saved on the phone.
  `RangeFetchTest` (the bot's journey part, Android 15 and 10) reads real entries of the published v1
  zip back by byte range through the phone's own HTTP stack.
- **Google Play carries it inside the app, in the base module** (owner, 9 Dec 2026; build 177): CI
  fills `mushaf-bundle/assets/mushaf/vN` from the verified zip (`ci/fill-mushaf-pack.sh`, never
  committed) and builds the bundle alone with `-Prattil.mushafInBundle=true`, which adds that folder
  to the app module's assets; `:app:assembleRelease` runs before it without, so `rattil.apk` on GitHub
  stays small and downloads in the app (an APK installed by hand always downloads whole).
  `MushafData.bundled` (the files in the app's assets, `mushaf/vN/…`) means Ready at once, everything
  read from there, no download and no update in the app; a copy downloaded earlier is left alone.
  Whole on the phone when Play's install ends (owner: non-negotiable), and in the base APK, the part
  Play patches file by file, so a code-only update should send only code. History: as an install-time
  asset pack (builds 172–176, deflated up to 143) Play sent all of it, 114–164 MB, with every update,
  though CI proved it byte for byte unchanged (owner's A56 and a Pixel 8 emulator, build 175); a
  fast-follow pack (build 177's first try, never released) came after the install, so not taken.
  Files stored uncompressed (`androidResources.noCompress` ttf, json); CI's "Check the Mushaf pack"
  fails unless the bundle's base module holds the release byte for byte, every file stored in the
  base APK Play would give an A56 (bundletool, device spec), the same bytes as the previous release's
  while the pin is unchanged, and no separate pack remains ("Mushaf pack" notice). The verdict is a
  code-only update's size on Play (178 after 177; Play Console, App bundle explorer: update size). The
  release check installs the bundle's universal APK offline and reads pages 1 to 3 ("Play install").
  The store listing, PRIVACY.md and the Play Console answers say the Play copy carries the Mushaf
  inside and downloads nothing; only the GitHub copy downloads it (corrected 14 Dec 2026).
- The data is built and published by the separate **public** repo `hbalbaa3-code/rattil-data`
  (release `mushaf-vN`: `mushaf-vN.zip`, `mushaf-vN.json`, `quran-index.json`). Public because
  the phone downloads it without a login.
- `rattil.mushafData` in `gradle.properties` is the version the app downloads. To ship new data:
  change the pipeline or dataset in rattil-data, bump its `VERSION`, let it publish (its run's summary
  lists what changed against the last release and the three pins; it stops if most fonts would change
  unless `MASS_CHANGE_OK` names the version), then bump `rattil.mushafData`, `rattil.mushafSha256` (the
  zip's) and `rattil.mushafFilesSha256` (the file manifest's) here and replace
  `app/src/main/assets/quran-index.json` with the release's. CI fails if the index, the zip's hash or
  the manifest's hash differ from the release's ("Check the pinned file manifest"). The index stays
  bundled, so an index change always rides an app release together with its pages.
  rattil-data keeps the previous release's exact font bytes for every unchanged font (a saved font
  carries the time of the save, so a rebuilt one never matches; without this every release would look
  changed in every font and each update would be the whole Mushaf again). A full phone while unpacking is told as
  "storage", and the download starts clean next time.
- The fonts' glyphs are the Complex's, unchanged; the files are not byte for byte its originals
  (converted from WOFF2), so never write "the files are unmodified". Every place that draws the Mushaf's words does it through
  `ui/MushafPen.kt` (reader, Home, search, widgets; never a paint of its own): hinting off (the fonts'
  hint programs blot glyphs at phone sizes), kerning off (on seven pages a kerning pair pulls a stop
  sign off its word), and `data/PrintPlaces.kt`: twenty stop signs after «بِهِۦ» and one word's width
  (page 250, line 8) that the print sets otherwise than the fonts, measured on the Complex's print.
- **As printed** (owner, 25 Dec 2026: a mistake in the Quran is never acceptable). All 604 pages were
  compared with the Complex's print files, word by word and stroke by stroke. Data v2 corrects what
  the layout dataset had wrong (`tools/corrections.py` in rattil-data: five words a line off on pages
  27, 177, 254, 400 and 443, the number of 84:21 on page 589, four surah names' spelling: إبراهيم,
  الإنسان, الانفطار, الانشقاق); `ayat.txt` was rebuilt with it (`tools/build_ayat_index.py`). Tests:
  `PrintedMushafTest`. After any change to the data or to how pages are drawn, compare them all again.
- **Surah names are the print's own drawings** (owner, 25 Dec 2026, an exception to the feature
  freeze): `assets/surah/NNN.txt`, the exact curves of each heading from the Complex's print files
  (`tools/build_surah_names.py`), «سورة» and the name apart. The heading on the page, and every Arabic
  surah name on screen, go through `ui/SurahNames.kt`: `SurahText` (or `FitText` with `surah`) finds
  the typed name in the line and draws it there; TalkBack and the tests still read the typed one.
  Text alone (reminders, content descriptions, search) keeps the typed name. Never show an Arabic
  surah name in a plain `Text`.
- The page canvas is its own layer (offscreen, for smooth turns), which cuts anything drawn past
  it: it reaches over the page's margins (`overMargins`, `PAGE_MARGIN` 16 dp, `PAGE_MARGIN_Y` 6 dp)
  and keeps them inside (`PagePainter` `inset`/`insetY`), so a first letter's stroke and the
  quarter stars are whole (owner, build 153: letters cut on pages 12, 14, 15; strokes reach about
  7 dp past a line). After the journey, `PageEdgesTest` draws all 604 pages at 360 and 412 dp (`PageEdges`) and fails if
  any ink touches the layer's edge (`edges.txt`). The proof, drawn on a larger sheet, never showed it.

## Checking a build from a cloud session

```
API=https://api.github.com/repos/hbalbaa3-code/rattil
curl -sS "$API/actions/runs?per_page=1"              # latest run id/status
curl -sS "$API/actions/runs/<RUN>/jobs"              # job ids (build, ui-test, publish)
curl -sS "$API/check-runs/<JOB>/annotations"         # errors, test and bot summaries
curl -sS "$API/releases/tags/ui-shots"               # screenshots asset id
curl -sSL -H "Accept: application/octet-stream" "$API/releases/assets/<ID>" -o ui-shots.zip
```

Push, wait for the run, fix any errors, repeat until green. Only report a change as done once
a release with `rattil.apk` exists for it.

## Conventions

- Planning logic stays pure Kotlin in `model/` with unit tests in `app/src/test`; add a test
  with any change to it. Page layout math is in `ui/reader/LineLayout.kt`, also tested.
- New screens or flows get a step in the test bot, with a screenshot.
- Personality: «على مُكث», steady through the day. Home has a sky that follows the light
  (`ui/home/Sky.kt`), one strong green card for today, and quiet rows. The app's name is the
  word «وَرَتِّلِ» drawn from the Mushaf (page 574), and a handful of Quran lines are chosen by the
  moment (`ui/QuranLines.kt`; `momentAt` on the prayer times, not the sky: the Fajr line from
  Fajr until sunrise only, though the sky's dawn glows an hour past it; owner, 22 Dec 2026). Quran text in the UI is ALWAYS glyphs from the Mushaf data
  (word locations noted in QuranLines), never typed Arabic. Keep the lines few.
- The day: prayer times (`model/PrayerTimes.kt`, Egyptian angles, pure and tested; from 48° on,
  the seventh-of-the-night rule for Fajr and Isha) for a city (`model/Cities.kt`, about 120,
  default from the phone's time zone; no location permission). A chosen city's times, "now" and
  "today" are on its own clock (`Cities.zoneOf`, `dayClockAt`, `Cities.dayOf`/`today(cityId)`:
  Home, the reader's counting, reminders and widgets all count the same day), summer time included; a zone with no city
  of its own gets the nearest by the clock and Home asks once (`Settings.cityAsked`). These shape the
  sky. How the day's portion is read («كيف تقرأ وِردك؟», `Settings.mode`, `ReadingMode`; asked in
  the intro and in Settings): after the prayers the reader picks, one to five
  (`Settings.sittingPrayers`), once a day, or at one to five times of their own
  (`Settings.sittingTimes`, `clockTimes`). A sitting's `Slot` is `After(prayer)` or `At(minute)`;
  `Settings.sittingsOf`, `nextShare`, `slotNow` and `slotName` (the prayer's name or the time) serve
  both, so Home's beads, the widget, the reader's "sitting ends here" and reminders work either
  way (`model/Day.kt`, tested). `sittings` stays the on/off switch (older state and backups:
  `readingMode` null means prayers). Prayer times are for pacing only, never to call the athan.
  Reminders follow the prayers or the set times; once a day there is one, at
  `Settings.reminderMinute` (null: after Asr). Scheduled on the city's clock; one that comes
  more than 90 minutes late is let go; a reader who is behind hears at most two a day
  (`Reminders.tooLate`, `mayRemind`). Two ways bring each reminder, and «Later» (audit, 11 Dec
  2026: WorkManager alone came late on Samsung): an inexact alarm allowed while the phone dozes
  (`SittingReminders.Ring`, `setAndAllowWhileIdle`, no permission; far off, it rings halfway
  there first, `Reminders.nextRing`, as Android may deliver it up to three quarters of the wait
  late), and WorkManager 20 minutes after the time, which outlasts a restart of the phone; the
  first to come reminds (`claim`, by the time it was meant for), the other only sets up the next.
  One that comes 20 minutes late or more is noted by day (`Reminders.heldBack`, prefs
  "reminders"); after two such days in a week, while Rattil is not let off the battery saver,
  Home says once how to let them through (`reminders-held`, again a month on if it goes on) and
  Settings says it whenever Rattil is held back.
- Quarters (owner, 4 Dec 2026; `model/Quarters.kt`, tested in `QuartersTest`): a plan of half a
  juz' a day or more (`Quarters.MIN_A_DAY`, 4) can be read in quarters of a hizb
  (`Khatma.quarters`, `inQuarters`; new plans default to it, older Khatmas keep pages): the day is
  whole quarters (`DayPortion.quarters`, a finish-by plan sharing what is left, missed days too),
  each sitting takes whole quarters (the earlier ones the extra) and ends where its last quarter
  ends (`Quarters.endPage`); with fewer quarters than sittings the last chosen sittings are free
  that day (left out of the list, «—» in the setup). The 240 starts come from quran-meta's Hafs list
  (MIT) placed on our layout; the 199 with a printed ۞ match `QuarterMarks` line for line, the 41
  that open a surah begin at its header. A share ending partway down a page says so at its foot
  («… عند علامة الربع», or «عند سورة …»); going on opens that page with the next quarter's first
  ayah lit (`Khatma.resumeAyah`, `MainViewModel.openReader`), as does «تابع القراءة» on the
  sitting's card. Asked as «أرباعًا أم صفحات؟» in the setup's reading page and on the plan screen;
  English "quarter" (rub' has no settled English spelling; juz' and hizb stay).
- A finish date never gives more days than pages left (owner, 8 Dec 2026; `Plans.finishBy`): page
  600 with a month to go is a page a day ending on the fifth day, not "a page a day until …". In the
  intro a picked date shows once, in its field (it opens the calendar); the answer says the pages.
  Before any of the day is read, the card says only the share («ربعان، نحو …», `readOfCount`).
- Plans: a finish date, a daily pace in pages (owner, build 158: quarters are how a day is split,
  not a pace; the quarters/hizbs/juz' chips are gone, `PaceUnit` stays only so older state
  reads, saved as `Page`), or Ramadan (`model/Ramadan.kt`, tested): as many Khatmas
  as the reader picks, one to ten (not one a night, owner's decision after al-Bukhari 5054), the last due on Ramadan's last day by Umm
  al-Qura; each is a finish-by plan with a `Series`, and sealing one starts the next the
  following day. A plan that has not begun (`planStart` ahead) is `DayPortion.waiting`: Home
  shows when it begins, nothing is asked, reading does not count, no reminders.
- Two or more Khatmas by a date of the reader's own (owner, 11 Dec 2026; `model/Spans.kt`, tested in
  `SpansTest`): under "Finish in days", «كم ختمة إلى ذلك اليوم؟»: ختمة واحدة، ختمتان، ٣ ختمات and «عدد آخر» /
  Other, which opens − and + from four to ten (owner, 11 Dec 2026: three presets and your own number;
  never more than days, `Spans.range`/`choices`/`others`); a span set before at 4, 5 or 10 opens on Other. The same `Series` with `span = true` (saved since build 182), so sealing one starts
  the next the following day (`Ramadan.next`) and missed pages are spread as in any finish-by plan;
  Home and the widget say «الختمة ١ من ٢». A span is never resized as Ramadan's (`Ramadan.edit`
  starts Ramadan anew), and like Ramadan it takes no break (its last day is the reader's date).
- The intention (owner, 7 Dec 2026): the plan screen's last field, «نيّتك في هذه الختمة (اختيارية)»,
  optional like the name and visibly so (the word sits in the title's own line). `Khatma.intention`
  (at most `StateRepair.MAX_INTENTION`, 120), carried into `CompletedKhatma.intention` on sealing and on
  to the next Khatma of a Ramadan series; the letter shows it under the ordinal («وكانت نيّتكم حين
  بدأتم»). On the phone only, in backups.
- The year's letter (owner, 7 Dec 2026; `model/YearLetters.kt`, tested): when a Hijri year ends, a
  letter of what it held, from the Khatmas' logs alone (nothing stored but `AppState.yearLetterSeen`):
  Khatmas sealed, days read, the longest run, pages, the month with most reading days. Home offers it
  once in Muharram (`YearLetters.due`, a `Notice` above the card, never with another notice); the
  record keeps a row for every ended year (`Screen.YearLetter`).
- Ramadan with the imam (owner, 7 Dec 2026; `Ramadan.imamJuz`, tested in `ImamTest`): offered in
  Settings → Reading only in Ramadan (`imamSeason`); on, Home shows a quiet second card with the juz'
  tonight's Taraweeh reads (night n, juz' n, from the eve of the first day; `Settings.imamShift` a
  night either way), its bar where the reader is in it (from `lastPage`). Reading it never moves the
  Khatma (`markRead`). `Occasions.testDay` lets the tour show Muharram and Ramadan in any month;
  nothing in the app sets it.
- A break (owner, 1 Dec 2026): the plan screen's «استراحة» pauses the plan for 3, 7 or 14 days
  from today (`Khatma.pauseFor`, `Pause`, `pausedOn`; tested in `PauseTest`): the plan begins
  again the day after (`planStart`), a finish-by plan keeps its pace and finishes later by the
  days paused, no reminders and no missed-days question, what is read meanwhile still counts,
  and a streak goes on over the break. Home shows «متوقفة حتى …» with «استأنف الآن»
  (`resume`: the unused days given back); the widget says it is paused. Not for a Ramadan series.
  A kinder monthly break (owner, 11 Dec 2026): the hint names «العذر الشرعي» / "the monthly ʿudhr"
  beside travel and illness, and a reader who is behind (`Khatma.breakOffered`: missed days, a
  catch-up share or past the date, today's share unread, no series, not paused) has «استراحة
  لبضعة أيام» as its own row under Home's card links; it asks 3, 7 or 14 days in a dialog with
  the plan screen's words, and is hidden while Home asks about the missed days.
- The record (`readingRecord`, tested): each `CompletedKhatma` keeps its days read, longest
  streak, the days its plan gave it (`plannedDays`) and its day-by-day `log`; the history screen
  opens with the totals (Khatmas, pages, days read, longest streak), then «قراءتك» (`Stats`,
  tested) told the same way, numbers only (owner chose it over a dot grid, a calendar and bars:
  "simplicity"): reading days this month, pages on a reading day, minutes a juz' takes, a figure
  left out until it is known, then one line «تقرأ غالبًا بعد الفجر». No targets, grades,
  comparisons or charts. Each Khatma's row tells its story (planned days, days read), on the shelf one date, the day it was sealed (Hijri in Arabic, as in the colophon;
  Gregorian in English; build 175, owner: four grey lines under each letter were too many); the
  letter keeps the whole span in both calendars (`Hijri.range`: the year once when both ends share it). Before the first
  seal, Home's row opens the same screen as «قراءتك».
- Design: minimal but with character. Amiri (Naskh, `ui/theme/Type.kt`) for the name,
  headlines, big numbers and surah names; system font for body text and buttons. One
  ornament only, the hizb star (`ui/StarGeometry.kt`, `ui/Ornament.kt`): juz' ribbon
  marker, the day's seal, the reader's surah frames. Don't add more ornaments. The wax seal
  (the icon) appears in the app only where a Khatma is sealed: its letter and the record.
- Hadith (`model/Hadith.kt`, texts in strings): from Sahih al-Bukhari and Sahih Muslim first;
  where both have a hadith and its wording differs, al-Bukhari's wording and number (owner's
  rule). After them (owner, 11 Dec 2026): the Sunan of al-Tirmidhi, Abu Dawud and Ibn Majah, only
  a hadith graded sahih or hasan sahih, its grade and grader cited after the number
  («رواه الترمذي (٢٩١٠)، وصححه الألباني»; `Hadith.grade`, checked by HadithTest). Each with its number, the wording taken from the books themselves
  (al-Bukhari: Dar Tawq al-Najat after the Sultaniyya; Muslim: the Istanbul edition, Abd
  al-Baqi's numbers; al-Tirmidhi: Shakir's; Abu Dawud: Muhyi al-Din Abd al-Hamid's; Ibn Majah:
  Abd al-Baqi's; the OpenITI/Shamela texts of them, never a website's quotation), fully
  voweled, cited as the scholars do: «عن {narrator} رضي الله عنه/عنها/عنهما، عن النبي صلى الله
  عليه وسلم قال:» then «the words» then «رواه البخاري (٥٠٢٥)» (`hadith_*_chain`/`_source`,
  checked by HadithTest, which also pins each matn letter for letter against the books' text;
  a `dialogue` like 5054 opens «…قال: قال رسول الله ﷺ:» and carries its
  own quotation marks; a `qudsi` like 6491 says «…فيما يروي عن ربه عز وجل قال:»). Hadith are typed text (they may go in notifications); the Quran is
  never typed. Each has its place, one hadith to a moment and none on the reading page (owner, 11 Dec 2026:
  placed with care, not crammed in): reminders take turns (`Hadith.rotation`: 5027, Muslim 804,
  5033, 5020, 6464, 5031, Muslim 817, al-Tirmidhi 2910); a reader who is behind hears Muslim 747
  at the Fajr reminder and 4937 (the two rewards) at the others; the streak card 6464; the card
  after a single page 6491 (its good deeds only); the plan screen 5054, and under Ramadan 1970 in
  its place; Home's missed-days notice 39 (its spread answer says how much the day's reading
  goes up, «نوزّعها؟ يزيد مقدار القراءة ربعين يوميًا», against the portion before the missed days,
  `Gap.spreadMore`; owner, 14 Dec 2026), and after a long absence («مرحبًا بعودتك») 7405;
  Home's paused card 2996; under the opened sealed letter (never on the paper) 6689 (the intention
  hadith in full; al-Bukhari 1 leaves out «إلى الله ورسوله») when the reader wrote an intention,
  else Ibn Majah 215; the top of Settings, the first thing seen (owner, 14 Dec 2026; the source of
  the name «رتّل»), Abu Dawud 1464; the record of sealed Khatmas 5025. Held back, no place yet (owner
  saw them): Abu Dawud 1398 (ten ayat at night) and Ibn Hibban 124 (the Quran as intercessor).
- Hadith English (owner, 21 Dec 2026, after the review "Rattil: hadith English review"): Rattil's own
  faithful rendering of each hadith, checked line by line against Muhammad Muhsin Khan (al-Bukhari),
  Abdul Hamid Siddiqui (Muslim) and sunnah.com's English of the Sunan; no published translation is
  quoted verbatim (none found under an open licence). Credited in Licences (`credit_hadith_*`). A
  change to a hadith's English is checked against those translations again before it goes in.
- A hadith, once added, is never removed or swapped out (owner: "a Hadith is a Hadith"). New
  ones are shown to the owner in full, from the books, before they go in.
- Ask first: whenever the owner suggests or discusses a change, lay out what will be done and
  wait for an explicit go before writing code.
- Feature freeze (owner, 11 Dec 2026): from 20 December 2026 until the release on 1 Sha'ban,
  only fixes go in. A new idea, however good, is written in the ideas list and waits for 1.1;
  that includes the tafsir if the Complex's permission and its text are not in hand by then.
  A fix is something a tester or the bot found broken, or a check that fails; a new screen,
  setting or flow is not a fix.
  The owner made one exception himself on 20 Dec 2026: reading past the day's portion (below).
- Reading past the day's portion (owner, 20 Dec 2026; `model/Ahead.kt`, tested in `AheadTest`; build
  210). Inside the day nothing changes (a sitting done is its margin word). Once the day's portion is
  done, the reader brings a card (`Closing.Extra`, «تمّت جلسة زائدة») at the end of each further
  stretch the size of the reader's own sittings (`Ahead.stretch`: the first sitting's share in pages
  or quarters, or the whole portion when the day is read at once): «أكتفي هنا» (Home), «جلسة أخرى»
  (asked again at the next stretch's end) or «أواصل دون توقّف» (no more cards until the reader is
  left). Back on Home, when what was read past the day saves at least one whole day, one notice
  (`AheadNotice`, after missed days, before suggestions): keep the finish date with lighter days, or
  keep the daily portion and finish sooner, the plan's own way first. A finish-by plan already keeps
  its date and a daily pace already ends sooner, so one answer only notes it (`Khatma.aheadAnswered`)
  and the other makes the plan anew from today while today keeps the portion it was read against
  (`Khatma.kept`, `KeptDay`; `portion` returns it for that day, any `replan` drops it). Asked again
  for pages read after an answer; unanswered, it lapses with the reading day and the plan goes on as
  it is. Not for a series (Ramadan or a span), a plan past its date, a break, a plan not begun, a
  sealed Khatma, or in quarters where the new plan would fall under half a juz' a day. Saved format
  `state-b210.json`.
- Milestones (`model/Milestones.kt`, tested): little goals keep a reader going. In the reader,
  one quiet card per step, the largest if several land together: a sitting, the day's portion
  (its ayah), each juz' (54:17; a juz' that ends partway down a page is done when that page is
  read: pages 62, 121, 201, 502, `SHARED_JUZ_PAGES`, checked against ayat.txt), a streak of days with the whole portion read (3, then every 7;
  `Khatma.daysDone`, al-Bukhari 6464). One haptic tick, two for a juz', three for a
  streak. No confetti: «على مُكث».
- Small signs for each step (owner, 11 Dec 2026: "small rewards for each step"; no points, badges or
  sounds). A sitting's reminder or the away reminder opens the reader with `EXTRA_GREET`
  (`Greeting`, `Screen.Reader.greet`): the first page's foot says «أهلًا يا {name}، جلسة العصر: ٤ صفحات»
  (what is left of the share, in its unit; «أهلًا بعودتك…، صفحة واحدة تكفي الآن» after days away) for six
  seconds or until the page is turned, while the page number fades under it; no card, no tick,
  never over the words, said once (`rememberSaveable`; widgets open without it). One line, never
  wrapped or under 14 sp at the usual size (`GreetingText`, laid out at the foot's whole width): the
  first that fits of with the name, without it, the share alone. Every page of the
  share being read carries its star at the foot (`StepStar`), the gold growing from its heart page by
  page; on the share's last page it stands beside «هنا تنتهي…», and `MarginMoment` fills it from there.
  Read in quarters, the margin's quarter stars are filled for the quarters read and outlined ahead
  (`MushafCanvas` `quartersDone`, `Quarters.at`; the proof and `PageEdges` draw them all filled).
  The tour shows `reader-sitting-step`, `reader-greeting`, `reader-greeting-away`.
- The sealed letter (`ui/khatma/KhatmaScreens.kt`; E-Ink: the same moves as stop-motion, owner 6
  Dec 2026): finishing a Khatma brings a letter, «بارك
  الله فيكم يا {name}، لقد منّ الله عليكم بختم كتابه الكريم», from the second Khatma on «وهذه
  ختمتكم {ordinal}» (`model/Ordinals.kt`, feminine words to thirty), with 38:29 and the days it took.
  Then, as owner asked (Nov 2026): the colophon is written in at its foot as a pen would, from
  where the line begins (Arabic: «تمّ بحمد الله» in the letter's own bold Naskh, as large as
  the blessing, and the Hijri date under it, no Gregorian, owner 1 Dec 2026, after a Ruq'ah
  mock-up; English: the closing with both dates; a thin rule above, no box: one ornament only), a tick; the sheet folds, slides into an envelope, the flap closes
  and the seal, in the wax of the chosen icon, is pressed on the flap with a second tick
  (`SealingLetter`). The seal is never on the paper. The record shows each Khatma as a small sealed
  envelope; opened (`LetterScreen`), its seal breaks in two, the flap opens and the letter comes
  out and unfolds. E-Ink: the sealed envelope still (the letter open when read). The
  name is optional, asked once in the intro (and used once there, in the question right after it:
  repeating it in every question read as a script) and kept in Settings, on the phone (`Settings.readerName`, in backups);
  each `CompletedKhatma` keeps the name and wax it was sealed with. Dates there carry the Hijri
  date too (`model/Hijri.kt`, Umm al-Qura from java.time, tested). The record shows sealed
  letters that open again (`Screen.Letter`). Reminders carry a hadith in their expanded text
  (`Hadith.forReminder`: the two-rewards one when the reader is behind).
- App icon: a wax seal rendered in Blender (Cycles, one soft key light from the top left; owner chose
  it on 21 Dec 2026 over the FLUX pictures) with the name «وَرَتِّلِ» stamped into it in relief (glyphs
  from page 574, never redrawn: the stamp and its gold follow the original glyph's own outline,
  traced and smoothed so the 512 px source's wobble is gone), in five waxes: Emerald (default),
  Oxblood (shown as Carnelian, «عقيق») and Sapphire (gold on the raised letters), Gold, Pearl (no
  gold on their letters: darkened in the wax's own tone for contrast, owner 14 Dec 2026; the
  sealed letter's seals are the same Blender seal since build 212, owner: the new seal everywhere);
  each on a background in its own colour (default) or frameless (Settings → App icon: the
  seals, then "Background in the seal's colour"). Framed is an adaptive icon (owner's choice,
  14 Dec 2026, after the matte black plate sank on dark wallpapers): background
  `ic_seal_<name>_bg`, a velvet of the wax's own tone lit from the top left; foreground
  `ic_seal_<name>_fg`, the seal at 83% of the visible square with a soft and a contact shadow
  on transparent; themed icons and glyph launchers get the word alone, `ic_seal_mono`. The
  same on every launcher. Frameless
  is a plain picture (`ic_seal_<name>_plain`, no adaptive XML): One UI on the owner's A56 and
  Console draw it straight on the wallpaper, One UI on an S26 Ultra puts it on a white plate,
  hence not the default (owner: "no other way"). A layer must never share its icon's name, or
  the icon points at itself and launchers show the Android robot (build 26). Ten
  `activity-alias`es (`.Icon<Name>` and `.Icon<Name>Plain`, only `.IconEmerald` enabled in the
  manifest); `Settings.iconAlias` picks one and `AppIcons.apply` switches them in
  `MainActivity.onStop` (some launchers close the task when its alias is disabled). The
  stored value `EmeraldPlain` (the "No frame" test of builds 29 to 32) reads as frameless
  emerald. The letter's seals (`seal_letter_<name>`, 512 px, edge to edge) come straight down
  from each wax's 4096 px Blender render (owner, 21 Dec 2026: build 212's were the 288 px
  previews enlarged, and looked soft). Never enlarge a smaller picture into them; and keep them
  512, not larger: the letter draws the seal at 32 % of its width (about 250-440 px on phones),
  sampled without mipmaps, so a much larger file would shimmer. Licences credits Blender. The feature graphics carry the same seal; the store icon is
  `store/icon-512.png` (Play needs a full square: the emerald on its own colour).
- The reader is the heart of the app: it should feel indulgent, calm and smooth, never like
  an app screen. Full screen; only the outer strips (22 %) turn pages, a tap in the middle
  shows the controls over the page (the page never moves: it pads only for the camera
  cut-out). The page takes the light of the moment (`Palette.inLight`), turns settle without
  a bounce, a soft shadow marks the seam while turning, the hizb star marks where the sitting
  ends. Moments have a scale (design pass, 11 Dec 2026): finishing a sitting is a word in the
  page's margin at its foot, its star filling, with one haptic tick and no card (`MarginMoment`;
  in quarters, where reading on goes back up the page, the sitting keeps its card); the day, a
  juz' (its part of the ribbon closing, `JuzClosing`) and a streak keep a card over a lighter
  wash (0.6), the page behind still readable, the filled button always on the right. Nothing is
  ever laid over the page's words unasked: on the last page the margin says «اقلب الصفحة لإتمام
  الختمة», and turning on (tap, volume key or a swipe past the end) brings no card: the last line
  holds a soft light for a breath, the words give way to the paper and the ceremony's letter
  rises (`ending`; E-Ink: a still moment, then the letter). Opening it from Home
  carries the card's words to their line on the page (`ui/reader/Opening.kt`). E-Ink: none of
  the motion, still black and white.
- Wide screens: a screen on its side (phone, tablet, open foldable) always shows one large page
  (owner, build 158: what a reader turning the phone expects; the two-page spread's setting,
  `Settings.sideways`, is kept only so older state reads, and `ReaderBody`'s `leaves = 2` is no
  longer used). Other screens keep a 640 dp reading width in the middle (`ReadingWidth`; Home's
  sky stays full width). The large page: the page at the full width (`mushafPageHeight`), scrolled
  down; the volume keys and TalkBack's actions read down the page before turning
  (`ReaderBody.step`), each page opens at its top, and leaving keeps the place (`stopPage`/
  `stopAt` in the "session" preferences): coming back scrolls there with a soft wash for a
  moment. The dimmer's edge slide is lost to the scroll there. In portrait two fingers enlarge
  a page up to 3× (`PageZoom`, `pinchZoom`): one finger moves it, a double tap gives it back,
  edges and swipes do not turn while enlarged, a volume key or a new page resets it.
  Larger words (audit, 11 Dec 2026; `model/LargePrint.kt`, tested): the reader counts pages
  enlarged (`zooms`) and notes a read on the phone's side (`sideways`, both in "session"); Home
  says once («كلمات أكبر», `large-print`) that the phone on its side shows one large page, to a
  reader who has enlarged three pages or whose phone is at 130 % text or more, and has not
  turned the phone yet.
  No verse sharing: Rattil is for the Khatma, not for socialising (owner's decision).
- Search (`model/QuranSearch.kt`, tested; `ui/search/SearchScreen.kt`): a 🔍 on Home beside ⚙️
  and in the reader's controls beside the index. What is typed is matched, tashkeel and hamza
  forms ignored, against Tanzil's Simple Clean text (`assets/search/`, fetched by the
  `fetch-tanzil` workflow, kept unchanged as its CC BY 3.0 licence asks, credited with
  tanzil.net in Licences); «٢:٢٥٥» goes straight to the ayah (not advertised), the phrase as typed
  comes first. The field is the app's own quiet shape, its hint only «كلمات من آية».
  Results are drawn from the Mushaf glyphs (`assets/ayat.txt`: each ayah's page, line and
  tokens, `tools/build_ayat_index.py`), never typed; before the download only the references
  show. A tap opens the page with the ayah washed softly behind its words, then let go
  (`ReaderScreen` `Mark`, `PagePainter`; E-Ink: still, grey).
- Reader details: the rub' al-hizb star in the margin where a quarter begins
  (`ui/reader/QuarterMarks.kt`, the 199 printed signs, generated from the layout data); a
  night dimmer slid along either edge (`Settings.dim`, not on E-Ink); an optional page-turn
  sound (`res/raw/page_turn.ogg`, off by default): a real recording, "10 Book Page Flips" by
  StarNinjas on OpenGameArt, CC0, flip 5 (public domain, so not listed in Licences since build
  154). Never a synthesised one (owner tried it: no).
- «أنذكّرك؟» (owner, 3 Dec 2026): a setup page after the reading page, «نذكّرك بوِردك كل يوم،
  ونأخذ بيدك إن طال الغياب.», «نعم، ذكّرني» (asks for notifications on Android 13+, then turns the
  reminders on, the away reminder with them) or «ليس الآن». The journey says not now, the tour yes.
- Read at once, plan after (owner, 7 Dec 2026; `ui/intro/FirstPage.kt`, the intro's second frame
  since 8 Dec, after the language): the Mushaf's first page at the reader's own size, width and
  height (build 175: the reader's page height worked out from the window as `PageFrame` lays it
  out; the lines, half the page's height, brought up under the furniture so only empty paper passes
  out of sight; smaller only when the room is shorter than the lines), its furniture right to left, from the Play pack or else from pages 1–2 shipped inside the app (`assets/start/`: their
  fonts and layouts and the basmala's font, the pinned release's own bytes, checked by CI's "Check the
  pages shipped inside"; `MUSHAF_START_PAGES`, `MushafData.canRead`), the download starting under it,
  and a sheet under the page (never over its words): «أتجعلها ختمة؟», «نعم، رتّبها لي» (the
  introduction's questions) or «أقرأ الآن، وأرتّبها لاحقًا»
  (`readFirst`: the first launch over without a Khatma, the reader on page 1; Home's start card offers
  the plan). Before the download the reader holds pages 1–2 only (`ReaderScreen` `readable`), page 2's
  foot saying the rest is on its way (`reader_rest_coming`), and never seals. The release check
  reads pages 1–2 offline from the release APK.
- The introduction (`ui/intro/IntroScreen.kt`, `model/Intro.kt`, tested; once,
  `Settings.introSeen`) is how a new reader starts: first the name written in with its verse and the
  tagline, over the language («العربية» / «English», each written in itself; Arabic unless the phone
  is in English, a phone in neither gets Arabic; a choice switches the whole intro at once through
  AppCompat's per-app language, Settings can change it later; owner, 8 Dec 2026: language first,
  the name shown once), then the first page (above), then «بماذا نناديك؟» (optional, «لاحقًا»), «أين وصلت في ختمتك يا {name}؟»
  (`WherePanel`), «متى تحب أن تختم؟» (a month, a date, pages a day; Ramadan only during it),
  «كيف تقرأ وِردك؟» (after the prayers, once a day or at set times, today's portion shared out
  live), and the letter that waits at the end,
  written to them, signed, folded into its envelope and sealed. «ابدأ» makes the
  Khatma, name and sittings; «تخطَّ» on every frame makes a month from page 1. A real button on
  every frame, never "tap to continue". The Mushaf download starts at the first frame (GitHub
  APK), a quiet line shows it. E-Ink: still frames, the letter open.
- Ramadan is offered (plan screen and intro) only while it is Ramadan (`Ramadan.Month.isNow`,
  Hijri shift included), or while a Ramadan series is running (owner: asking about it the rest
  of the year makes no sense). The plan screen also offers it from the middle of Sha'ban
  (`Ramadan.ahead`, 15 days before; audit, 11 Dec 2026). With a Khatma under way it goes on and
  Ramadan's plan waits (owner: "It goes on, Ramadan's waits"): saved as `AppState.ramadanAhead`
  (Hijri year, how many, quarters), shown under Home's card («تبدأ خطة رمضان يوم …») and on the
  plan screen with a way to take it back; on 1 Ramadan (`Ramadan.settle`, applied by `AppStore`
  to every read and write, so reminders and widgets see it too) the Khatma under way carries on
  as Ramadan's first, its days, streak and intention kept, from the page it reached. With no
  Khatma, or once it is sealed, the plan begins at once and waits for the month; a month gone by
  unopened lets it go. Tested in `RamadanTest`; saved format in `state-b187.json`.
- Moments: a first-launch introduction (above); the Khatma's
  sealed letter and the record of completed Khatmas (`ui/khatma`). Starting a Khatma asks
  "Where are you now?" (from the start, a juz', a surah or a page) since most people install a
  Khatma app partway through one; editing the plan offers the same choice (`WherePanel`,
  applied on save). Home's block under the green card is only the juz' ribbon and
  one line. Page 574's font ships
  in `assets/fonts` (unmodified) so the name and its verse are drawn before the download;
  page 455's too (the downloaded file, byte for byte; p574 also since build 175, both checked
  by CI's "Check the pages shipped inside"), for the letter's verse (Sad 38:29), so the
  intro's letter has no hole while the Mushaf downloads (`MushafData.canDraw`).
- Counting what was read: a forward turn counts the page(s) turned past (a spread counts two;
  the pace learns per page), but only a page that was on screen at least 2 s
  (`Pace.MIN_TURN_MILLIS`, `Pace.turnCounts`, owner 7 Dec 2026 after the outside audits): a quick
  flick moves the place and reads nothing. The bot dwells just past it before each counting turn
  (`JourneyTest.dwell`, `TourTest.turn`). Leaving the reader without turning counts the page on screen if
  the reader stayed on it long enough (`Pace.pagesStayed`: 20 s, or half their usual page time
  if longer; never the last page, which is sealed on its turn). Time with the app in the back
  is not reading time (`MainViewModel.arrive`/`leave`). «قرأتُ وِردي في مصحف ورقي» under the
  card marks today's portion read in one tap (`Khatma.readOnPaper`), with «تراجع» the same day.
  The journey bot runs as a slow reader (`secondsPerPage` at its most) so its counts never
  depend on the emulator's speed.
- The weekly folder copy (builds 133–157) is gone (owner, build 158: Android's own backup takes
  the Khatma to the cloud and to a new phone; nobody copies by hand). `AutoBackup.retire` cancels
  its work on a phone that had it, gives the folder's grant back and clears
  `Settings.autoBackupFolder` (kept so older state reads); the copies already made stay.
- The screen stays on in the reader always (owner, build 158; `Settings.keepScreenOn` is no
  longer read): ten minutes after the last turn or tap. The volume-keys switch stays.
- Days away (owner, 1 Dec 2026; `model/Away.kt`, tested; `notify/AwayReminder.kt`): leaving the
  app sets a reminder for three days later, then seven, then silence; opening Rattil puts it off.
  At the reader's usual time (the middle of their first sessions) or after Asr; never during a
  break, without a Khatma, or with reminders off. «ختمتك بانتظارك», «جدد العهد بصفحة واحدة», where
  reading stopped, and a hadith: 6464 at three days, Muslim 804 at seven. A tap opens the reader
  for one page (`MainActivity.EXTRA_ONE_PAGE`). Its own channel, «حين تغيب».
- A card in the reader (a sitting, the day, a juz', a streak, one page, the seal) holds the page
  until one of its buttons is pressed: taps, swipes, the volume keys and TalkBack's turns wait
  (owner, build 153: a quick tap read past «تمّت الجلسة» unseen).
- A damaged download (wrong size or hash, or an archive that will not open) is fetched once more
  quietly before «Corrupt» is told (`MushafData.CORRUPT_RETRIES`); a release this build was not
  made for (`refused`) is told at once.
- A reminder has «لاحقًا»/"Later" (`SittingReminders.Later`): it goes and comes back in an hour
  if the reading is still due; that one is not held back by the two-a-day limit.
- The sealed screen has no chores beside it (design pass, 11 Dec 2026): saving a backup file is in
  Settings → Backup, which shows the last copy's date («آخر نسخة», `lastBackup` in the "session" preferences).
- Ramadan and Hijri dates may be moved a day either way from Umm al-Qura (`Settings.hijriShift`,
  chips on the plan screen's Ramadan panel; `Ramadan.of(day, shift)`, `Hijri.of(day, shift)`,
  `LocalHijriShift`), since Egypt often begins a day apart.
- Habits (`model/Habits.kt`, tested; owner: improve the experience, not add features): Home's
  card says what is left of the sitting in this reader's own minutes (`Pace`, learnt from
  page turns 15 s to 8 min apart, `AppState.secondsPerPage`; also in reminders). Missed days
  in a finish-by plan are asked about once, under the card (`Gaps`, `Khatma.gapAnswered`):
  share them over the days left, or add them to the end; after seven days or more, going on at
  the usual portion comes first. While that question is open, neither the welcome nor the card
  answers it for the reader (no "shared out" line, no «يشمل ما فاتك»). Not for a Ramadan series. On a day behind (or at Isha) with
  nothing read, «أو صفحة واحدة الآن» under the button opens the reader for one page
  (`Screen.Reader.onePage`, `Closing.OnePage`). Back on Home from the reader: «تقبّل الله» and
  what was read in how long, with what is left (`Arrival.reading`, the welcome's motion
  without the card rising). Streaks forgive one missed day a week (`GRACE_EVERY`). When the
  reader reads (`AppState.readingTimes`, two weeks of session starts) can suggest, once a
  fortnight, the reminder at their time or dropping a sitting they never keep
  (`Habits.hint`, `hintAnswered`). One question at most under the card, missed days first.
  The launcher's long-press offers «تابع القراءة» (a dynamic shortcut, published on each
  start since the icon's alias can change).
- Coming back (`model/Welcome.kt`, tested; `ui/home/Welcome.kt`): after three hours away or
  on a new day (`lastSeen` in the "session" preferences, not in backups), Home writes
  «السلام عليكم يا {name}» into the sky over the tagline and the verse, with one line (today
  done, back after days with where reading goes on, a streak, what is left), the card rises
  under it, and after 3.6 s the greeting gives way to the tagline. A tap ends it; E-Ink holds
  it still for 3 s. When a taller greeting goes, the sky eases back to the verse's height during
  the same fade (`greetingSettle`, read in layout only), not after it; on E-Ink in the same redraw
  as the swap (owner, 11 Dec 2026: «تقبّل الله» to the verse felt rough; it was a 500 ms
  `animateContentSize` after the fade, a smear on E-Ink). Never at the first opening, nor when a widget or reminder opens a page.
- One clock for the screens (`LocalDayClock`, from `RattilRoot`), moved on by the system's own minute tick
  (`ACTION_TIME_TICK`, time and zone changes, and each return to the screen; build 176: no waiting loop of
  its own, which kept the bot's Compose from ever settling after a language switch on Android 15); the welcome's motion is read
  only in `graphicsLayer`, so Home is not recomposed every frame. In the reader the screen stays
  on for ten minutes after the last turn or tap, a held volume key turns one page, and widgets
  catch up when the reader is left (not on every page). Search draws the first 200 results.
  TalkBack hears each page's surah and its ayah range (`AyahIndex.range`), never the ayat.
- After an update, Home says once what is new (`whats_new_*` strings, `WHATS_NEW_ID` in
  `MainViewModel`: change both with each release worth telling; never after a fresh install).
  About has «أرسل ملاحظة» (the email app, with the version; `feedback_email`). Settings says when
  Android has notifications switched off for Rattil, with a way to its settings.
- Build 207: after the first sealed Khatma, Home offers once, quietly, to pass Rattil on (`Invite`
  in AppState: Due → «لاحقًا» PutOff → due again after the next seal → Done; share or rate ends it),
  with the hadith «من دلّ على خير» (Muslim 1893). Settings keeps it as «لمن تحبّ» above About. Rate
  opens the Play listing and shows only on the Play copy (`mushaf.bundled`); no In-App Review, no stars.
- The reading day ends at Fajr, not midnight (`ReadingDay`; earlier if the reader set a time before
  Fajr): screens, widgets, reminders and the Ramadan settle all read `DayClock.day`/`dayMinute`.
- CI also checks 16 KB alignment and lists the merged permissions ("Permissions" notice; a
  warning for any beyond INTERNET, POST_NOTIFICATIONS and WorkManager's own). WorkManager's
  FOREGROUND_SERVICE and its SystemForegroundService are removed in the manifest: Rattil never
  runs work in the foreground. Workflow actions are pinned by commit SHA (tag in a comment) and
  the bundletool jar is checked against its SHA-256; the key password reaches bundletool through
  a private file, never the command line.
- Screens fade into each other (`RattilRoot`, AnimatedContent), except Home to the reader
  (carried by Opening) and on E-Ink. The splash keeps the page colour until the state is read,
  then fades (`MainActivity.calmStart`).
- Looks: Paper, Sepia, Night, E-Ink, and Auto (AMOLED merged into Night in build 158: `Look.Amoled`
  stays so older state reads, `StateRepair` turns it into Night, `Look.choices` leaves it out) (`Look.at`: Paper by day, Night from
  Isha to Fajr). The coloured sky moves through the day without steps (`DayTimes.skyBlendAt`,
  `SkyBlend`, tested): dawn from Fajr to sunrise, day, warmer from 100 minutes before Maghrib,
  night until Isha, deeper over the night's second half; its light travels an arc (`sunAt`),
  rising on the right, the east, and setting on the left in both languages, never mirrored with the
  layout (`arcAngle`; owner, 14 Dec 2026: "the sun must always rise from east"; the English
  widget's rose on the left, its dawn glow stood in the west), and the moon comes in as the dusk goes. Words on it turn light once night
  is the larger part (`SkyBlend.dark`). The widget keeps the four looks (`skyColors`). E-Ink's sky
  is a drawn horizon with the sun or crescent on its arc (`DayTimes.sunAt`).
- Widgets (`widget/`, Glance): today's card (4×2) and the small sky (2×2, `RingWidget` by its
  old class name: placed widgets keep working): Home's sky of the moment (`skyColors`,
  `glowOf`), the sun or crescent on its arc, the next sitting in Amiri and five beads.
  `WidgetModel.load` works out what Home shows (same
  `nextShare`, same hero colours); words and pictures are bitmaps (`GlyphRun`, `WidgetArt`),
  since a widget cannot use the page fonts. `MainViewModel` refreshes them after each change;
  a tap opens `MainActivity` with `EXTRA_PAGE`. The bot saves their pictures (`08a-widget`). Reading steps in the bot reach Home through the controls (`goHome`).
  Words drawn into the pictures follow the phone's text size and are never cut (13 Dec 2026): the
  sitting names share one size stepped down until the widest fits (`thread`), the small widget's
  line steps down, then keeps its first part (the share without the surah), else is left out
  (`WidgetArt.fitWhole`).
- Two one-time hints at the first page's foot, in the welcome's place and way (`FootWord`, never a
  pill over the page): a tap in the middle shows the controls (`controls_hint_seen`, first), and,
  with the tafsir in the build, holding an ayah shows its meaning (`meaning_hint_seen`, a later
  opening; tag `meaning-hint`). Neither while a card, the controls or the meaning sheet is up
  (13 Dec 2026: the meaning's pill covered the page number and a juz' card at large text).
- **Design rules** (owner, 6 Dec 2026, "9.8 at least"; full text in the claude.ai project's
  `claude/rattil-design-rules.md`, screen scores in `claude/rattil-design-audit.md`): refine, never
  redesign the identity. Solid accent only for the one main action on a screen; a chosen chip,
  segment or marker is a light tint with an accent edge and ink words (`OptionChip`, `chosenTint`,
  `Segmented` in `ui/Components.kt`); a mode of two or three ways is a `Segmented`; a choice between
  answers is buttons (`SecondaryButton`), never gold sentences; choices sit in equal-width rows
  (`ChipGrid`), none alone on a line. No sentence below 14 sp (`bodySmall` is 14 sp); a hint under
  a setting only when it is not obvious or has a consequence. Spacing in steps of 4 (4, 8, 12, 16,
  24, 32), screen edge 16; corners 16 cards, 14 buttons, 12 chips and fields. Settings: the day
  first, then reading, the look, the icon, the name, the language, backup, about; flat sections
  with a rule between, not cards; switches show a tick when on. The plan screen opens with its
  answer (`PlanAnswer`); where reading goes on is one row when editing. Home's Khatma line is
  thirty beads, one for each juz' in three tens like the card's sitting beads (`JuzBeads`; owner, 12
  Dec 2026, after eleven rounds of mock-ups: words, stars, rosettes, strokes, a hairline, an arc):
  read ones gold, the juz' being read gold with a ring, the rest the track's colour (E-Ink: black, a
  ring, outlines), no ornament; TalkBack hears how many are finished and which is being read
  (`juz_beads`). They fill from where they stood when Home was last seen (`ribbonSeen`, in memory). The reader's
  look button is the swatch alone. Below Home's card: the juz' in words in Amiri («الجزء الحادي عشر»,
  "Eleventh juz'", `juz_named`, `Ordinals.englishWord`) with «تعديل الخطة» at the row's end (under it
  when the title would not fit whole, `TitleBesideButton`), the beads, when it ends; then «حيث توقفت» (the
  surah in Amiri, page and juz', `PlaceRow`, `place-row`), then the record. The card's sitting line
  names the sitting only (`sitting_name`): its size is the line under the bar; its two quiet ways
  sit side by side in one voice (one page only on a day behind or late). The index opens from the reader
  and from Home's header, beside search (`home-index`, owner 7 Dec 2026). When a Khatma starts
  somewhere new (a new plan, the next of a series, a new place), Home's place row shows that page
  until the reader is opened (`MainViewModel.begin`), not where the last one ended. The
  card's line says pages with their unit (`today_read_pages`). The record is a shelf of sealed
  letters, two to a row (`ShelfLetter`), its second row of figures smaller than the totals. On
  E-Ink a link is underlined (`linkDecoration`) and the sealing is stop-motion: a few hard frames
  per move, about six a second, with rests (`frames`), never a smooth glide.
- Every colour comes from `LocalPalette` so all five looks work. On E-Ink: black and white
  only, no ripples, no animated page turns.
- Words in the UI never explain the obvious or talk down (owner, build 61: «no need for
  tashkeel» under search treated people as fools). A word is never split: loose chips in a row
  step down to fit (`FitText`); in a `ChipGrid` or a `Segmented` the words wrap whole
  (`FitWrapText`) and the group shares one size (`FitShare`, `fitCap`), so no label looks smaller
  than its neighbours.
- **One unit for a share of the day** (owner, 7 Dec 2026, after the outside audits; `model/Counts.kt`,
  tested in `CountsTest`): read in quarters, Home's card header names the sitting's quarters and
  the line under the bar counts whole quarters read of them (`Sitting.count`, `DayPortion.count`,
  `Quarters.readOf`; «قرأت ١ من ٣ أرباع», `today_read_quarters`), the reader bar and the widget
  the same; in pages, pages. Minutes and the bars still go by pages. The pace stays pages: the
  plan's answer is the day's pages and the finish date, with today's split under it in quarters
  mode («وِرد اليوم: ٨ أرباع», `plan_today_split`), never a second pace. In the intro, pages a day
  answers with the days and the finish date (today's whole quarters could read 21 under a stepper
  of 20). No «أو صفحة واحدة الآن» while the missed-days question is open.
- **Design pass of 7 Dec 2026** (audit `claude/rattil-design-audit-7dec.md`): `ChipGrid` lives in
  `ui/Components.kt`: equal cells, one row when every label fits whole (`oneRow`, the prayers),
  else three (or two) to a row with a shorter last row centred, 48 dp tall. `Segmented` cells take
  the tallest one's height. How the day is read and the intro's «متى تحب أن تختم؟» are `Segmented`
  (four ways in Ramadan: a 2 × 2 grid). Home's prayer names share one size (`SharedFit`). Bars have
  their own `Palette.track` (about 1.8:1 on the page, fill near 3:1 on it; `Hero.track` on the
  card); `line` stays for rules and frames. Home's header is laid out right to left in both
  languages: «وَرَتِّلِ» is an ayah's word, on the right, tagline and greeting under it (owner); the
  sky keeps its Arabic side. Search, the index and Settings are three small marks above, on the
  left (design pass, 11 Dec 2026; `home-search`, `home-index`, `home-settings`): the sky is the name,
  the moon and the verse, not a search bar (builds 175–182 had one wide field under the verse).
  A welcome after time away starts at the top of Home, the name whole.
  Under the status bar (owner, 21 Dec 2026): while the sky is behind the clock and the icons, Home
  lays the sky itself there (`drawSkyBehindBar`: its colours and the day's light where they stand,
  no moon; it comes in over the first 24 dp, its foot melts over 6 dp below the bar), so the name,
  the verse and the moon pass under it, never under the icons; 12 dp before the first card's top
  reaches the bar (`pageUnderBar`) it turns to the page's colour in one step, and the icons turn
  light to dark at that same point. Never a grey band, never light icons on the page. E-Ink: the
  paper from the first pixel of scroll. The tour's `home-gap` shots catch both sides.
  The moon (and the E-Ink arc) sits in the open sky left of the name, level with its middle, placed
  from where the name is actually drawn (`Sky(name = …)`, `moonAt`), so nothing above the name (the
  status bar coming back after the reader, the welcome) can move it onto a button; the arc's top
  stays within the name's height. A Play install's About is one paragraph with
  nothing about downloading (`about_body_inside`). The card's two quiet ways are `CardLink`s (whole width, 48 dp, words
  wrap: Material's TextButton cut them at 200 %). The record row is a Body line, no subtitle. The
  record's list pads for the navigation bar (its hadith's source was under it); a Khatma begun and
  sealed the same day shows one date; dates wrap between parts, a number kept with its word
  (`breakable`, never "144 / 8 AH"); a lone letter sits in the middle. The plan screen: the answer
  is the one card, in the Figure style; the rest are flat sections under rules; the missed-days line
  only when editing (or Ramadan); the page field is named and shows the UI's digits
  (`ArabicDigits`). Ending a Khatma: «إبقاء الختمة» filled, ending quiet. Hadith chain and source
  at 14 sp. Screen fades and the intro's frames: 300 ms, `EmphasizedDecelerate` in, standard out
  (rules §8). Spacing on the 4 dp grid in the screens touched; the bead line's 9 dp is geometry.
- **Background text speaks the app's language** (owner's Note 9, Android 10, build 153: an
  English reminder in an Arabic app): Android 12 and older give AppCompat's per-app language only
  to the screens, so `MainActivity` keeps the choice (`UiLanguage`) and `Context.uiContext()` /
  `uiResources()` (reminders, the away reminder, widgets, the download's notification, `slotName`)
  use it. The journey posts the away reminder from the application in Arabic and fails on any
  Latin letter (both the Android 15 and the Android 10 run). On Android 13 and later
  `uiContext()` reads the choice from the system (`LocaleManager.applicationLocales`, else its
  `systemLocales`), not from the application's resources, which can lag behind a switch while
  the process lives (owner, 14 Dec 2026: the widgets kept the phone's language). Every switch
  goes through `UiLanguage.choose` (Settings, the intro), which also redraws the widgets a
  moment later in the app's scope. A widget session still running when a redraw is asked
  reloads its model (`Widgets.latest`, `asked`): `provideGlance` runs once per session. On a
  phone whose direction differs from Rattil's language, today's card starts its words from the
  language's side and draws its bar (`WidgetArt.bar`), as Glance's bar fills from the phone's.
  The journey also loads the widget from the application in Arabic (`rtl`, no Latin).
  Notifications follow too (owner, 14 Dec 2026: "not only the widgets but the notifications"):
  each carries the language it was written in, and `notify/Notices.relabel` (after
  `UiLanguage.choose`, and on every start for a switch made in the phone's settings) renames the
  channels Android's settings list for Rattil (only those already made) and says again, silently,
  with its time and hadith kept, any reminder still showing in another language. The journey posts
  an English reminder, switches to Arabic and fails on any Latin left in it or its channel.
- The finish date is picked on Rattil's own calendar (`ui/plan/FinishCalendar.kt`, owner, 3 Dec
  2026: the Arabic better than the English): the week from Saturday in Arabic (the phone's first
  day in English), day names whole (`weekdays_short`), the Hijri date under each day and the
  month's Hijri span in Arabic, today ringed, the reading days banded, the day gold, and under it
  the date (weekday always, any year), the days and the day's share. Not Material's DatePicker,
  which took the phone's digits and one-letter days.
- **Digits follow the UI language, never the phone** (owner, 1 Dec 2026): Arabic-Indic in
  Arabic, references included, 0–9 in English. `UiDigits` (around RattilRoot) and
  `Context.uiResources()` (notifications, widgets) give every format a locale with `nu=arab` or
  `nu=latn`; a Samsung set to 0–9 had mixed «110» and «١١٠». The journey checks Home on
  `ar-u-nu-latn`.
- **Play gets both languages in every install** (`bundle.language.enableSplit = false`; CI
  checks the bundle's config). With the split on, Play gives a phone only its own language, so on
  an English phone the in-app Arabic choice did nothing (owner's Note 9, build 146). The bot
  installs APKs with every language and could not see this.
- Every user-facing string goes in both `values/strings.xml` and `values-ar/strings.xml`
  (lint fails on a missing translation). Arabic plurals need zero/one/two/few/many/other.
- Each language is written in itself, never translated from the other (owner, 1 Dec 2026, after
  «حين يكون الهاتف على جنبه»): the Arabic as an Arabic writer would put it («في الوضع الأفقي»).
  Before every push, read every new or changed Arabic string as Arabic, aloud in the head, and
  rewrite anything that reads like a translation.
- Words and their direction (owner, build 216: in English, Home's greeting read "pages · the Isha
  sitting is next 7"; `ui/Direction.kt`). Compose lays a Text out in the direction of the layout
  around it, not of its words. Inside a block forced right to left (Home's name, tagline and
  greeting; the Mushaf's page frame and its foot) or left to right (the closing card's buttons), the
  app's own words take `wordsDirection(app)`, read before the block forces its own; never Content
  for the app's sentences. The reader's own words set in a sentence (name, intention) go in an
  isolate (`isolated()`), only where shown; fields they type in follow what is typed
  (`ReaderTyping`); quoted licence texts follow their own words; the tafsir is always right to left.
  TextAudit fails any line whose words are all one script and could show it (a figure or a mark)
  laid out in the other direction ("reads right to left"), on every screen of the tour and journey;
  the tour's direction steps check the greeting's order, the letter's intention and the intention
  field in the other language.
- Joining parts of a line: `R.string.list_separator` («، » in Arabic, " · " in English), never a
  typed «·»: beside Arabic-Indic digits it reads as a zero («٤٥ ·» looks like ٤٥٠).
  «وِرد» always with its kasra. A choice question in Arabic is «أ… أم …؟».
- Mushaf furniture (surah titles, juz', page numbers on the page) is always Arabic
  (`ui/Util.kt` `MushafText`).
- Never format file names, hashes or keys with `String.format`/`%d`/`%x` in the default locale:
  Arabic turns digits into Arabic-Indic ones.
- The reader's controls are one quiet bar floating above the page's foot (build 175): the look's
  swatch on the left, «وِرد اليوم» with its figure (in the UI's direction: the label right of the figure in Arabic) (`reader_today_short`, 14 sp and up) and the
  track, search and the index, Home on the physical right in both languages (thumb reach; above
  130 % text the house alone, its word left to TalkBack), hairlines between (`BarRule`). The
  index replaces the reader it came from (`openFromIndex`). The share's note at the page's foot is
  14 sp beside the page number: «تنتهي الجلسة بانتهاء الربع» (owner's words: everyone knows the
  quarter's sign).
- Permissions: INTERNET (only the Mushaf download) and POST_NOTIFICATIONS (only the opt-in
  sitting reminders, `notify/SittingReminders.kt`, WorkManager). While reminders are on and
  the phone still restricts Rattil's battery, Settings says so and opens the app's page (no
  permission). No new third-party
  dependencies, permissions or network use without asking the owner.
- Saved state (`data/AppStore.kt`, `data/StateCodec.kt`, `model/StateRepair.kt`, tested): never
  silently reset. A file that does not read whole is salvaged field by field (the Khatma and the
  record first), else yesterday's copy (`rattil.prev.json`) is used; the unreadable file is kept
  aside (`rattil.json.bad-*`, the last three) and Home says once what happened
  (`AppStore.Recovery`). Values are clamped (`StateRepair.sanitized`); `AppState.version` for
  future migrations. A backup with impossible values is refused whole, the current state kept.
- Backup: Android's auto backup takes only `files/datastore/` (never the Mushaf data:
  `res/xml/*backup*`); Settings → Backup saves/restores a file (`data/KhatmaFile.kt`, tested).
  A new field in `AppState` must keep a default, so old backups and stored state still read.
- Licences and credits (Settings → About → `ui/settings/LicencesScreen.kt`): add any new font,
  data or sound there, with its licence text in `assets/licences/` when it has one (OFL, Apache
  2.0, ISC, Tanzil's block with the CC BY 3.0 link). Credits say only what is true. The Complex
  gave written permission on 6 Dec 2026 (comm@qurancomplex.gov.sa): its electronic releases from
  its official site, its usage policy, no change to the version used, its rights kept and the
  font credited to it, no commercial use or income of any kind. The credit says the Complex's
  release, used with its permission, every glyph unchanged and only the file format converted, the surah names its drawings from its
  print (that permission names its electronic releases, not the print), all rights the Complex's, Rattil independent,
  free, earning nothing (also on the Play listing). Still to check: that our 604 fonts are the
  ones the Complex publishes (only inside its Windows program, nashr.qurancomplex.gov.sa); if
  not, ship the Complex's own (owner, 6 Dec 2026). A backup from a newer Rattil says so (`KhatmaFile.isNewer`).
