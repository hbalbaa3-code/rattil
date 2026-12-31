package dev.rattil.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth

/**
 * The ways a line with whole dates in it (their spaces unbreakable) may be set, the first that
 * fits its room being the one used: each date whole; then broken between its parts, a number still
 * with the word after it ("Wednesday / 29 September / 2026"); then at any space. A tie before a
 * mark ("2026 ·") always holds, so no line begins with it.
 */
internal fun dateBreaks(text: String): List<String> = listOf(
    text,
    text.replace(Regex("(?<![0-9\u0660-\u0669])\u00A0(?=[\\p{L}\\p{N}])|\u00A0(?=\\p{N})"), " "),
    text.replace(Regex("\u00A0(?=[\\p{L}\\p{N}])"), " "),
).distinct()

/**
 * A Text with whole dates in it. Android splits a date too wide for its line wherever the room
 * ends, inside a word ("Septembe / r": the letter at 200 % text, 31 Dec 2026); this breaks it
 * between its words instead, never at a smaller size. Where the date fits, it is as Text sets it.
 */
@Composable
fun DateText(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, textAlign: TextAlign = TextAlign.Unspecified) {
    val measurer = rememberTextMeasurer()
    val set = LocalTextStyle.current.merge(style).merge(TextStyle(color = color, textAlign = textAlign))
    val drawn = remember { DateDrawn() }
    val policy = remember(measurer, text, set) {
        object : MeasurePolicy {
            val ways = dateBreaks(text)

            fun widest(way: String) =
                way.split(' ').filter { it.isNotEmpty() }.maxOfOrNull { measurer.measure(it, set, softWrap = false, maxLines = 1).size.width } ?: 0

            fun laidOut(constraints: Constraints): TextLayoutResult {
                val way = if (!constraints.hasBoundedWidth) text else ways.firstOrNull { widest(it) <= constraints.maxWidth } ?: ways.last()
                return measurer.measure(way, set, constraints = constraints)
            }

            override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
                val result = laidOut(constraints.copy(minHeight = 0))
                drawn.result = result
                return layout(constraints.constrainWidth(result.size.width), constraints.constrainHeight(result.size.height)) {}
            }

            fun height(width: Int) = laidOut(Constraints(maxWidth = width)).size.height

            override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = widest(ways.last())
            override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurer.measure(text, set, softWrap = false).size.width
            override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = height(width)
            override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = height(width)
        }
    }
    Layout(
        content = {},
        modifier = modifier
            .semantics {
                this.text = AnnotatedString(text)
                getTextLayoutResult { out -> drawn.result?.let { out.add(it); true } ?: false }
            }
            .drawBehind { drawn.result?.let { drawText(it) } },
        measurePolicy = policy,
    )
}

/** What DateText measured, for its drawing. */
private class DateDrawn {
    var result by mutableStateOf<TextLayoutResult?>(null)
}
