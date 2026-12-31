package dev.rattil.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.model.TextSteps
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh

/**
 * How large the Mushaf's words are: a small letter to make them smaller, a large one to make them
 * larger, and between them a dot for each size, filled up to the one chosen.
 */
@Composable
fun TextSizeRow(step: Int, onStep: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val now = step.coerceIn(0, TextSteps.COUNT - 1)
    val said = stringResource(R.string.text_size_now, now + 1, TextSteps.COUNT)
    Row(
        modifier.fillMaxWidth().testTag("text-size"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        SizeButton(16.dp, stringResource(R.string.text_size_smaller), said, now > 0, "text-smaller") { onStep(now - 1) }
        Row(
            Modifier.weight(1f).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(TextSteps.COUNT) { i ->
                Box(Modifier.size((5 + i).dp).clip(CircleShape).background(if (i > now) p.track else if (p.eink) p.ink else p.accent))
            }
        }
        SizeButton(28.dp, stringResource(R.string.text_size_larger), said, now < TextSteps.COUNT - 1, "text-larger") { onStep(now + 1) }
    }
}

@Composable
private fun SizeButton(letter: Dp, label: String, state: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = state
            }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        // Drawn at its own size, not the phone's text size: it stands for the size of the words.
        val size = with(LocalDensity.current) { letter.toSp() }
        Text(
            "\u0623",
            style = TextStyle(fontFamily = Naskh, fontSize = size, lineHeight = size * 1.4f),
            color = p.ink.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** The printed page or the flowing words, side by side: in Settings and at the top of the reader's bar. */
@Composable
fun MushafViewChoice(view: dev.rattil.model.MushafView, onView: (dev.rattil.model.MushafView) -> Unit, modifier: Modifier = Modifier) {
    val views = dev.rattil.model.MushafView.entries
    Segmented(
        labels = listOf(stringResource(R.string.mushaf_view_printed), stringResource(R.string.mushaf_view_flowing)),
        selected = views.indexOf(view),
        onSelect = { onView(views[it]) },
        modifier = modifier,
        tags = listOf("view-printed", "view-flowing"),
    )
}
