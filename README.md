# رتّل — ختمة على مُكث
**Rattil — Khatma, at your own pace**

A calm, ad-free Khatma app for Android: a sharp Madinah Mushaf, a plan that adapts when you
miss a day, and five reading looks including E-Ink. Arabic and English. Offline, no account,
no tracking, no internet permission. One permission only: notifications, for the optional reminders.

## Install

Install `rattil.apk` from the latest `build-N` release of this repo. The whole Mushaf is inside. Every push to `main` publishes a new
`rattil.apk`; it installs over the previous version and keeps your Khatma.

## What it does (v0.1)

- **Mushaf**: the 604 pages of the Madinah Mushaf in the King Fahd Complex's Hafs 3.0 font, each page's words
  set in lines of the screen's width, in five sizes: the whole page at once, or larger and scrolled.
  Swipe, tap the left/right edge, or use the volume keys to turn pages. A bar under the
  page shows today's progress, switches the look and has a Home button.
- **Khatma plan**: finish in a number of days (missed pages are spread over the days left) or
  read a fixed number of pages a day, e.g. one juz' (missed days move the finish date), or
  one to ten Khatmas in Ramadan (its start a day either side of Umm al-Qura if you like).
  Start from any page; a finish date can still be picked. Missed days are asked about once.
- **Home**: a sky that follows the day (dawn after Fajr, day, dusk, night), the app's name
  drawn from the Mushaf («وَرَتِّلِ», Al-Muzzammil 4) with a line of the Quran for the moment,
  one green card for today that opens with the first words of the next page in the Mushaf
  script, a 30-segment juz' ribbon, and a seal (۞, «وَرَتِّلِ ٱلْقُرْءَانَ تَرْتِيلًا») when the
  day's portion is read.
- **Sittings**: today's portion shared out after the prayers you choose (one to five), with
  prayer times worked out on the phone for your city (about 120 cities, on the city's own
  clock; default from your time zone; no location access). Optional reminders after them.
- **Search**: words from an ayah (no need to type them exactly), shown in the Mushaf's script.
- **Automatic progress**: turning forward from the next unread page counts it as read, and
  leaving a page you stayed on counts it too. Browsing elsewhere in the Mushaf never moves your
  Khatma. Read your portion from a paper Mushaf? One tap under the card («قرأتُ وِردي في مصحف
  ورقي»), or set the page you continue from in the plan.
- **Reading**: full screen, just the page. The sides turn pages; a tap in the middle brings the
  controls over the page. The page takes the light of the moment, turns settle like paper, a
  star marks where the sitting ends, and finishing one is marked with a quiet card. Opening
  from Home carries the card's words onto the page.
- **On its side**: turned sideways, the reader shows one large page across the width, scrolled
  down; on tablets and foldables the other screens keep a comfortable width.
- **Like a printed Mushaf**: the rub' al-hizb sign where each quarter begins,
  a night dimmer along the page's edge, and an optional page-turn sound (a real recording).
- **Moments**: a short introduction on first launch; a quiet ceremony when a Khatma is
  complete (with an offer to save a backup file), and the record of every Khatma completed:
  the totals, each Khatma's story, and «قراءتك», twelve weeks of your own reading.
- **Safe keeping**: a damaged save is repaired, never silently reset; backups to a file.
- **Looks**: Paper, Sepia, Night, E-Ink (pure black on white, no ripples, instant
  page turns, a drawn horizon with the sun for the sky) and Auto (Paper by day, Night after
  Isha).
- **Little goals**: a quiet card for each sitting, the day's portion, each juz' and streaks of
  days, with an ayah or a hadith (from Sahih al-Bukhari and Muslim, and a few graded sahih
  from the Sunan of al-Tirmidhi, Abu Dawud and Ibn Majah, each cited with its grade).
- **The sealed letter**: finishing a Khatma brings a letter of blessing, by name if you give
  one, that folds and is sealed in your icon's wax; the record keeps every letter.
- **App icon**: a wax seal with the name engraved, in five waxes (emerald, oxblood, sapphire,
  gold, pearl), on a background in its own colour or frameless (straight on the wallpaper, where the
  launcher allows it), chosen in Settings.
- **Widgets**: today's card (4×2: the five sittings, where the next one begins in the Mushaf,
  progress) and the small sky (2×2). A tap opens the reader at your next page.
- **Index**: 114 surahs (searchable in Arabic or English) and 30 juz'.
- **Test bot**: every build runs the app on an Android 15 emulator from a fresh install
  (Khatma, reading, every look, Arabic, then a tour of every screen in both
  languages) and publishes its screenshots as the `ui-shots` pre-release. A release comes out
  only when the bot passes.

## Project map

```
app/src/main/java/dev/rattil/
  model/Khatma.kt          plan arithmetic: daily portion, catch-up, progress (unit-tested)
  data/MushafDocument.kt   reads the Complex's document: pages, lines, words (unit-tested)
  data/MushafData.kt       opens the Mushaf, whole and right or not at all
  data/WordShapes.kt       every word's measures in the font, to hold the phone's drawing to
  data/                    stored state, Quran index
  ui/reader/               pager, page renderer (MushafCanvas), lines (PageFlow, unit-tested)
  ui/home|plan|index|settings
  ui/MushafPen.kt          measures and draws the Mushaf's words, exactly as the font has them
  ui/MushafGlyphs.kt       GlyphRun: Quran words in the Mushaf's font, for screens and widgets
  ui/SurahNames.kt         the surahs' Arabic names as the print draws them (assets/surah)
  widget/                  home-screen widgets (Glance): WidgetModel, WidgetArt, Widgets
app/src/main/assets/quran-index.json   surahs, juz' and page→surah
app/src/main/assets/hafs/  the Complex's two files, as published
app/src/androidTest/       the test bot
ci/ui-test.sh              runs the bot on the CI emulator (workflow ui-test.yml)
```

## Mushaf data and credits

- Text and font: the Madinah Mushaf, Hafs 'an 'Asim: "KFGQPC Hafs" version 3.0 of the
  **King Fahd Glorious Quran Printing Complex**, its document and its font, both byte for byte as
  published (`assets/hafs`, their SHA-256 checked by the app at every start). The surah names are
  the Complex's drawings, from the print files of its 1441H Mushaf.

- Typography: [Amiri](https://github.com/aliftype/amiri) by Khaled Hosny, SIL Open Font
  License 1.1 (`licenses/Amiri-OFL.txt`), for titles and numbers.
