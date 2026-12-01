package dev.rattil.ui

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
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
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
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
 * Its own small layout: measured for the room it is given, drawn once, and fine inside rows
 * that ask for intrinsic sizes (Compose's auto-size and BoxWithConstraints were not).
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
    val base = style.copy(color = color)
    val drawn = remember { FitDrawn() }
    val policy = remember(text, base, min, textAlign) {
        object : MeasurePolicy {
            fun natural() = measurer.measure(text, base, softWrap = false, maxLines = 1)

            override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
                var result = natural()
                if (base.fontSize.isSp && constraints.hasBoundedWidth) {
                    var size = base.fontSize.value
                    // [min] is the smallest it may look, whatever the phone's text size: at 200 %
                    // a label may step down to the size [min] has at 100 %, so it always fits.
                    val floor = min.value / fontScale.coerceAtLeast(1f)
                    while (result.size.width > constraints.maxWidth && size > floor) {
                        size -= 0.5f
                        result = measurer.measure(text, base.copy(fontSize = size.sp), softWrap = false, maxLines = 1)
                    }
                }
                val w = result.size.width.coerceIn(constraints.minWidth, constraints.maxWidth)
                val h = result.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                val spare = (w - result.size.width).coerceAtLeast(0).toFloat()
                drawn.result = result
                drawn.x = when {
                    textAlign == TextAlign.Center -> spare / 2f
                    layoutDirection == LayoutDirection.Rtl -> spare
                    else -> 0f
                }
                return layout(w, h) {}
            }

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = natural().size.width
            override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = natural().size.width
            override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = natural().size.height
            override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = natural().size.height
        }
    }
    Layout(
        content = {},
        modifier = modifier
            .semantics {
                this.text = AnnotatedString(text)
                // The word check (TextAudit) reads what was drawn: a label wider than its room
                // even at its smallest is a fault it reports.
                getTextLayoutResult { out -> drawn.result?.let { out.add(it); true } ?: false }
            }
            .drawBehind { drawn.result?.let { drawText(it, topLeft = Offset(drawn.x, 0f)) } },
        measurePolicy = policy,
    )
}

/** What FitText measured, for its drawing (state: new words of the same size are drawn again). */
private class FitDrawn {
    var result by mutableStateOf<TextLayoutResult?>(null)
    var x by mutableFloatStateOf(0f)
}
