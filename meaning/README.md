# The ayah meaning (al-Tafsir al-Muyassar)

Hold on an ayah in the reader and its meaning from **al-Tafsir al-Muyassar** (King Fahd Glorious
Quran Printing Complex) opens over the half of the page away from it, the ayah lit behind. Sideways
moves to the next or previous ayah; towards the screen's edge, ✕, Back or a tap on the page close
it. Nothing turns and nothing counts as read. TalkBack: the reader's actions include "Meaning of the
first ayah on this page"; the sheet's actions move and close it.

## Status

Approved and staying (owner, 13 Dec 2026). The Complex's letter of 6 Dec 2026 lets Rattil use its
electronic releases unmodified, under its usage policy, with its rights kept and credit given, and
never for any income; its reply of 13 Dec 2026 to the tafsir request points back to that letter.

The text is the Complex's own data file, byte for byte (owner, 31 Dec 2026): `tafseerMouaser_v03.txt`
from [simplified-tafsir-data-3.0.zip](https://qurancomplex.gov.sa/files/simplified-tafsir-data-3.0.zip)
(SHA-256 443a6927…9c86, as the Complex publishes it), with the font it gives for the ayat the tafsir
quotes, `uthmanic_hafs_v20.ttf`. `MeaningFileTest` holds both to their SHA-256. Neither may ever be
edited: a slip in the text is the Complex's to correct, in a new version of the file. Until build 225
Rattil carried the Tanzil Project's copy of an older edition, which lacked the meaning of ten ayat
and had over fifty misprints.

The Complex often carries one sentence over several ayat. Holding any of them shows the whole
passage, with the Complex's own ayah numbers (`MeaningText.passage`: up to a full stop, question or
exclamation mark). Only the display joins them.

## Where it lives

- `gradle.properties`: `rattil.meaning=true`, the one switch.
- `meaning/assets/meaning/`: the text and its Quran font. Added to the app's assets only when the switch is on.
- `app/src/main/java/dev/rattil/meaning/`: reading the text (`Meaning`, `MeaningText`) and the sheet.
- Hooks, each doing nothing unless `Meaning.enabled`: the long press and the sheet in
  `ui/reader/ReaderScreen.kt`, the word hit test in `ui/reader/MushafCanvas.kt` (`PageHits`,
  `PagePainter.tokenAt`), and the credit in `ui/settings/LicencesScreen.kt`.

## Turning it off

Set `rattil.meaning=false` in `gradle.properties`. The build then carries no tafsir text, and the
app has no long press, no sheet, no hint, no TalkBack action and no credit. Nothing else changes.

## Removing it entirely

After turning it off: delete this folder and `app/src/main/java/dev/rattil/meaning/`, then remove
the hooks listed above, the `meaning_*`, `credit_meaning_*` and `a11y_meaning` strings (both
languages), the `rattil.meaning` lines in `gradle.properties` and `app/build.gradle.kts`, and
`MeaningTextTest`. `AyahIndex.at` and `LineLayout.indexAt` are general and may stay.
