package dev.rattil.ui

import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection

/*
 * Words and their direction (owner, build 216: in English, Home's greeting read "pages · the Isha
 * sitting is next 7"). Compose lays a Text out in the direction of the layout around it, not of
 * its words. Where a block is laid out right to left in both languages (Home's name and greeting,
 * the Mushaf's page frame), the app's own words still take the app's direction: read it before the
 * block forces its own, and never Content, which would lay an English line that opens with an
 * Arabic name right to left. The tour checks every line of every screen (TextAudit, "direction").
 */

/** The direction the app's own words are read in: its language's, whatever the layout around them. */
fun wordsDirection(app: LayoutDirection): TextDirection =
    if (app == LayoutDirection.Rtl) TextDirection.Rtl else TextDirection.Ltr

/**
 * The reader's own words (a name, an intention) set inside one of the app's sentences, in a
 * Unicode isolate: written in either language they keep their own direction and punctuation, and
 * the sentence around them keeps its own (an Arabic intention's full stop stays at its end in an
 * English letter). Only where the words are shown, never in what is saved.
 */
@androidx.compose.runtime.Composable
fun String.isolated(): String =
    if (isEmpty() || (!isArabicUi() && none { it.isRightToLeft() })) this else "\u2068$this\u2069"

/**
 * Written right to left: Arabic and Hebrew letters. In the English app, words of left-to-right
 * letters only are left bare, as they keep their order there; isolated, the full stop after an
 * English name was drawn as an Arabic one (tester 218 #81).
 */
private fun Char.isRightToLeft(): Boolean = when (Character.getDirectionality(this)) {
    Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> true
    else -> false
}

/** A field the reader writes in follows what is written in it, Arabic or English, whatever the app's language. */
val ReaderTyping: TextDirection = TextDirection.Content
