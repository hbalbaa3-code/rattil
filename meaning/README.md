# The ayah meaning (al-Tafsir al-Muyassar)

Hold on an ayah in the reader and its meaning from **al-Tafsir al-Muyassar** (King Fahd Glorious
Quran Printing Complex) opens over the half of the page away from it, the ayah lit behind. Sideways
moves to the next or previous ayah; towards the screen's edge, ✕, Back or a tap on the page close
it. Nothing turns and nothing counts as read. TalkBack: the reader's actions include "Meaning of the
first ayah on this page"; the sheet's actions move and close it.

## Status

On hold for the Complex's permission (asked 11 Dec 2026). On for the closed test so testers can try
it (owner, 11 Dec 2026). **If the Complex refuses, or has not answered by the release (1 Sha'ban
1448, about 10 Jan 2027), turn it off.**

The text here is a stand-in: the copy the Tanzil Project publishes from the Complex's edition
(`ar.muyassar`, `surah|ayah|text`), kept unchanged. When the Complex sends its own file, put it in
`assets/meaning/muyassar.txt` in the same form and update the credit strings
(`credit_meaning_body`, `meaning_credit`).

## Where it lives

- `gradle.properties`: `rattil.meaning=true`, the one switch.
- `meaning/assets/meaning/muyassar.txt`: the text. Added to the app's assets only when the switch is on.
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
