package dev.rattil.ui

import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.ui.theme.LocalPalette

private val PanelShape = RoundedCornerShape(18.dp)
private val InkShape = RoundedCornerShape(4.dp)

/** A grouped block of content. On E-Ink it is a plain black-ruled box. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = if (p.eink) InkShape else PanelShape
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.surface)
            .border(1.dp, p.line, shape)
            .padding(18.dp),
        content = content,
    )
}

/** A thin progress bar that reads clearly on every look, E-Ink included. */
@Composable
fun InkBar(fraction: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(3.dp)
    val track = if (p.eink) Modifier.border(1.dp, p.ink, shape) else Modifier.background(p.line)
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(shape)
            .then(track),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(p.accent),
        )
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = if (p.eink) InkShape else RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.background),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** One choice in a row of options (plan mode, presets, language). */
@Composable
fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = if (p.eink) InkShape else RoundedCornerShape(12.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) p.accent else p.background)
            .border(1.dp, if (selected) p.accent else p.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        // A word never breaks inside a chip ("المغر / ب", build 61), and at large text it is
        // never cut either: it steps down to fit.
        FitText(label, MaterialTheme.typography.labelLarge, if (selected) p.background else p.ink)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(bottom = 10.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = LocalPalette.current.muted,
    )
}

/** Back arrow and title for the inner screens. */
@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = p.ink,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = p.ink, modifier = Modifier.semantics { heading() })
    }
}

/**
 * One line that always shows whole, at any text size the phone is set to: when it would not
 * fit, it steps its size down only as far as it must (never below [min]), instead of being cut
 * or breaking a word. For short labels in fixed places: the prayer beads, chips, a look's name.
 * Measured once for the room it has (not resized frame by frame).
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Unspecified,
    min: TextUnit = 8.sp,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val room = constraints.maxWidth
        val size = remember(text, style, room) {
            val full = style.fontSize
            if (!full.isSp || room == Constraints.Infinity) {
                full
            } else {
                var s = full.value
                while (s > min.value && measurer.measure(text, style.copy(fontSize = s.sp), softWrap = false, maxLines = 1).size.width > room) s -= 0.5f
                s.sp
            }
        }
        Text(text, style = style.copy(fontSize = size), color = color, textAlign = textAlign, maxLines = 1, softWrap = false)
    }
}
