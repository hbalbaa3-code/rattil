# رتّل — ختمة على مُكث
**Rattil — Khatma, at your own pace**

A calm, ad-free Khatma app for Android: a sharp Madinah Mushaf, a plan that adapts when you
miss a day, and five reading looks including E-Ink. Arabic and English. Offline, no account,
no tracking. Two permissions only: the internet, for the one Mushaf download, and notifications,
for the optional reminders.

## Install

Install `rattil.apk` from the latest `build-N` release of this repo. On first launch, tap
**Download** to fetch the Mushaf once (about 110 MB, best on Wi-Fi). It is kept inside the app,
and a stopped download continues where it left off. Every push to `main` publishes a new
`rattil.apk`; it installs over the previous version and keeps your Khatma.

The Mushaf data comes from the public repo
[rattil-data](https://github.com/hbalbaa3-code/rattil-data), which builds and checks it.

## What it does (v0.1)

- **Mushaf**: every page drawn from its own QPC V2 page font with the printed line
  breaks, justified like the paper Mushaf. Vector text, crisp at any size and in any colour.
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
- **Like a printed Mushaf**: the rub' al-hizb star in the margin where each quarter begins,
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
  (download, Khatma, reading, every look, Arabic, then a tour of every screen in both
  languages) and publishes its screenshots as the `ui-shots` pre-release. A release comes out
  only when the bot passes.

## Project map

```
app/src/main/java/dev/rattil/
  model/Khatma.kt          plan arithmetic: daily portion, catch-up, progress (unit-tested)
  data/MushafData.kt       one-time Mushaf download (Android's DownloadManager), verified
  data/MushafInstaller.kt  checks and unpacks the download (unit-tested)
  data/                    stored state, Quran index, page parser
  ui/reader/               pager, page renderer (MushafCanvas), line layout (unit-tested)
  ui/home|plan|index|settings|download
  ui/MushafPen.kt          measures and draws a page's words, placed as printed (data/PrintPlaces.kt)
  ui/MushafGlyphs.kt       GlyphRun: Quran words in the page font, for screens and widgets
  ui/SurahNames.kt         the surahs' Arabic names as the print draws them (assets/surah)
  widget/                  home-screen widgets (Glance): WidgetModel, WidgetArt, Widgets
app/src/main/assets/quran-index.json   surahs, juz' and page→surah (from rattil-data)
app/src/androidTest/       the test bot
ci/ui-test.sh              runs the bot on the CI emulator (workflow ui-test.yml)
```

## Mushaf data and credits

- Text and fonts: the Madinah Mushaf, Hafs 'an 'Asim, in the QPC V2 fonts of the
  **King Fahd Glorious Quran Printing Complex**; every glyph is
  unchanged, though the files were converted from WOFF2 to TTF. In the few
  places where the Complex's print sets a stop sign or a word otherwise, the app draws it as printed
  (`data/PrintPlaces.kt`). The surah names are the Complex's drawings, from its print files.
- Page layout: [Quran.com](https://quran.com) v2 layout, via the
  [mushaf-layout](https://github.com/zonetecde/mushaf-layout) dataset (pinned commit).
- [rattil-data](https://github.com/hbalbaa3-code/rattil-data) re-checks every build of the data:
  604 pages, 6,236 verses, 15 lines a page (8 on the two opening pages), the 30 juz' on their
  printed pages, and every glyph present in its page font.

- Typography: [Amiri](https://github.com/aliftype/amiri) by Khaled Hosny, SIL Open Font
  License 1.1 (`licenses/Amiri-OFL.txt`), for titles and numbers.

The Complex publishes no terms for these page fonts; its written permission was asked for in
November 2026 (see `store/checklist.md`).
