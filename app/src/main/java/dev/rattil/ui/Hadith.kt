package dev.rattil.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.model.Hadith
import dev.rattil.model.Ordinals

/** The hadith's text, in the UI language (Arabic in values-ar, English in values). */
val Hadith.text: Int
    get() = when (this) {
        Hadith.Learn -> R.string.hadith_learn
        Hadith.Intercessor -> R.string.hadith_intercessor
        Hadith.TwoRewards -> R.string.hadith_two_rewards
        Hadith.Consistency -> R.string.hadith_consistency
        Hadith.Missed -> R.string.hadith_missed
        Hadith.Pace -> R.string.hadith_pace
        Hadith.Keep -> R.string.hadith_keep
        Hadith.Tethered -> R.string.hadith_tethered
        Hadith.Citron -> R.string.hadith_citron
        Hadith.TwoOnly -> R.string.hadith_two_only
        Hadith.Raised -> R.string.hadith_raised
        Hadith.Intention -> R.string.hadith_intention
        Hadith.Bearable -> R.string.hadith_bearable
        Hadith.Ease -> R.string.hadith_ease
        Hadith.Excused -> R.string.hadith_excused
        Hadith.Intended -> R.string.hadith_intended
        Hadith.Near -> R.string.hadith_near
        Hadith.Letters -> R.string.hadith_letters
        Hadith.People -> R.string.hadith_people
        Hadith.Ascend -> R.string.hadith_ascend
        Hadith.Guide -> R.string.hadith_guide
    }

/** «عن عائشة رضي الله عنها، عن النبي صلى الله عليه وسلم قال:» — the companion who narrated it. */
val Hadith.chain: Int
    get() = when (this) {
        Hadith.Learn -> R.string.hadith_learn_chain
        Hadith.Intercessor -> R.string.hadith_intercessor_chain
        Hadith.TwoRewards -> R.string.hadith_two_rewards_chain
        Hadith.Consistency -> R.string.hadith_consistency_chain
        Hadith.Missed -> R.string.hadith_missed_chain
        Hadith.Pace -> R.string.hadith_pace_chain
        Hadith.Keep -> R.string.hadith_keep_chain
        Hadith.Tethered -> R.string.hadith_tethered_chain
        Hadith.Citron -> R.string.hadith_citron_chain
        Hadith.TwoOnly -> R.string.hadith_two_only_chain
        Hadith.Raised -> R.string.hadith_raised_chain
        Hadith.Intention -> R.string.hadith_intention_chain
        Hadith.Bearable -> R.string.hadith_bearable_chain
        Hadith.Ease -> R.string.hadith_ease_chain
        Hadith.Excused -> R.string.hadith_excused_chain
        Hadith.Intended -> R.string.hadith_intended_chain
        Hadith.Near -> R.string.hadith_near_chain
        Hadith.Letters -> R.string.hadith_letters_chain
        Hadith.People -> R.string.hadith_people_chain
        Hadith.Ascend -> R.string.hadith_ascend_chain
        Hadith.Guide -> R.string.hadith_guide_chain
    }

/** «رواه مسلم (٧٩٨)» — the collection and the hadith's number. */
val Hadith.source: Int
    get() = when (this) {
        Hadith.Learn -> R.string.hadith_learn_source
        Hadith.Intercessor -> R.string.hadith_intercessor_source
        Hadith.TwoRewards -> R.string.hadith_two_rewards_source
        Hadith.Consistency -> R.string.hadith_consistency_source
        Hadith.Missed -> R.string.hadith_missed_source
        Hadith.Pace -> R.string.hadith_pace_source
        Hadith.Keep -> R.string.hadith_keep_source
        Hadith.Tethered -> R.string.hadith_tethered_source
        Hadith.Citron -> R.string.hadith_citron_source
        Hadith.TwoOnly -> R.string.hadith_two_only_source
        Hadith.Raised -> R.string.hadith_raised_source
        Hadith.Intention -> R.string.hadith_intention_source
        Hadith.Bearable -> R.string.hadith_bearable_source
        Hadith.Ease -> R.string.hadith_ease_source
        Hadith.Excused -> R.string.hadith_excused_source
        Hadith.Intended -> R.string.hadith_intended_source
        Hadith.Near -> R.string.hadith_near_source
        Hadith.Letters -> R.string.hadith_letters_source
        Hadith.People -> R.string.hadith_people_source
        Hadith.Ascend -> R.string.hadith_ascend_source
        Hadith.Guide -> R.string.hadith_guide_source
    }

/**
 * The words in quotation marks, each language's own: «…» in Arabic, “…” in English (audit,
 * 14 Dec 2026). A [Hadith.dialogue] carries its own around the Prophet's ﷺ words.
 */
fun Hadith.quoted(text: String, arabic: Boolean): String = when {
    dialogue -> text
    arabic -> "«$text»"
    else -> "\u201C$text\u201D"
}

/** A hadith as it is cited: its narrator, the words in quotation marks, then who reported it. */
@Composable
fun HadithView(hadith: Hadith, ink: Color, muted: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // Who narrated it and who reported it are read, not glanced at: never below 14 sp (rules §1).
        Text(stringResource(hadith.chain), style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            hadith.quoted(stringResource(hadith.text), isArabicUi()),
            style = MaterialTheme.typography.bodyLarge,
            color = ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(hadith.source), style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.Center)
    }
}

/** The UI is in Arabic. */
@Composable
fun isArabicUi(): Boolean = LocalConfiguration.current.locales[0]?.language == "ar"

/** «تمّ الجزء الخامس» / "Juz' 5 is complete". */
@Composable
fun juzDoneTitle(juz: Int): String {
    val word = if (isArabicUi()) Ordinals.arabicMasculine(juz) else null
    return stringResource(R.string.moment_juz_done, word ?: rememberNumberFormat()(juz))
}
