package dev.rattil.ui.reader

import dev.rattil.data.MushafDocument
import dev.rattil.data.MushafLine
import dev.rattil.data.MushafPage
import dev.rattil.model.TextSteps
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A page of the Mushaf set in lines of the screen's own width: the page's words in the document's
 * order, broken only where the document has a space, never inside a word, between an ayah's last
 * word and its number, or inside the words that share a line drawn over them (the places of
 * prostration). Nothing is stretched, squeezed or moved: only the spaces between words widen, to
 * bring the lines straight at both edges. How far they must widen depends on where the lines
 * happen to break, so each page is set at the size, near the one asked for, that needs it least
 * (owner, 30 Dec 2026: "massive spacing specially between words").
 *
 * Pure arithmetic on the words' widths, so every page can be tested at every size.
 */
class PageFlow private constructor(
    val rows: List<Row>,
    /** The size of the letters, in pixels. */
    val textSize: Float,
    /** From one line to the next. */
    val pitch: Float,
    /** The top of the first line. */
    val top: Float,
    /** The height all the lines take. */
    val height: Float,
) {
    /** A word and where it stands in the document's page: line [line], word [token] of that line. */
    class Word(val text: String, val line: Int, val token: Int)

    /** Words never parted (usually one), with its left edge and width in pixels. */
    class Piece(val words: List<Word>, val x: Float, val width: Float) {
        /** As drawn: one run, its own spaces the font's. */
        val text: String = words.joinToString(" ") { it.text }
    }

    sealed interface Row {
        data class Header(val surah: Int) : Row
        data class Basmala(val text: String) : Row
        class Words(val pieces: List<Piece>, val justified: Boolean) : Row
    }

    fun rowTop(i: Int): Float = top + i * pitch

    /** The row at height [y], or null above the first and below the last. */
    fun rowAt(y: Float): Int? = floor((y - top) / pitch).toInt().takeIf { it in rows.indices }

    companion object {
        /** The piece at [x], or the nearest within [reach] of it. */
        fun nearest(pieces: List<Piece>, x: Float, reach: Float): Piece? = pieces.minByOrNull { away(it, x) }?.takeIf { away(it, x) <= reach }

        private fun away(p: Piece, x: Float) = max(0f, max(p.x - x, x - (p.x + p.width)))

        /** The Complex's font: the room its highest and lowest marks need, in ems. */
        const val MIN_PITCH = 1.84f

        /** Lines read at a chosen larger size, down a page that scrolls. */
        const val READING_PITCH = 1.95f

        /** The opening pages' lines, in the middle of theirs, are not spread further apart than this. */
        private const val MAX_PITCH = 2.35f

        /** The other pages' lines are spread to the foot of the screen, but on a sliver of one. */
        private const val WIDEST_PITCH = 3.4f

        /** The sizes tried for a page, from the largest: this many, evenly from MOST to LEAST. */
        private const val TRIES = 25

        /** Lines further apart than this weigh against a size, by the square of what is over. */
        private const val EASY_PITCH = 2.4f
        private const val APART = 0.03

        /** What a line too bare to reach both edges weighs, against the cube of the spaces' width. */
        private const val BARE = 0.05

        /**
         * The line's width in ems at the usual size: every page then fits an ordinary phone, the
         * letters as large as that allows. [PAGE_EMS] is the room, in square ems, the fullest page needs.
         */
        private const val LINE_EMS = 17.3f
        private const val PAGE_EMS = 605f

        /** The widest words that may not be parted (17:107's, with their number) are 7.1 ems. */
        const val WIDEST_EMS = TextSteps.NARROWEST_LINE

        /** The widest a line's spaces are opened to reach both edges, in ems. */
        private const val WIDEST_SPACE = 0.75f

        /** A last line this full is brought to both edges like the others. */
        private const val FULL = 0.9f

        /** The size that fills a line [width] wide, whatever the height (one large page, scrolled). */
        fun widestSize(width: Float): Float = width / LINE_EMS

        /** The margin beside lines at [size]: [least], or what the strokes that pass a line's end need. */
        fun side(least: Float, size: Float): Float = max(least, size * TextSteps.MOST * TextSteps.OVERHANG)

        /** The usual size for a page [width] by [height]. */
        fun usualSize(width: Float, height: Float): Float = min(widestSize(width), sqrt(width * height / PAGE_EMS))

        /**
         * [page] set [width] wide, at [size] or a little beside it ([TextSteps.LEAST] to
         * [TextSteps.MOST]), whichever leaves its spaces narrowest. [measure] gives a text's width
         * in ems. [height]: the whole page within it, its lines spread over all of it, the letters
         * smaller still where they need to be; null: as tall as its lines are.
         */
        fun of(page: MushafPage, width: Float, height: Float?, size: Float, measure: (String) -> Float): PageFlow {
            val blocks = blocks(page, measure)
            val space = measure(" ")
            val largest = min(size, width / WIDEST_EMS)
            val centred = page.number <= 2
            fun fits(rows: List<Row>, s: Float) = height == null || rows.size * s * MIN_PITCH <= height
            var s = largest
            var rows: List<Row>? = null
            if (centred) {
                rows = rows(blocks, width, s, true, space).takeIf { fits(it, s) }
            } else {
                var least = Double.MAX_VALUE
                for (k in 0 until TRIES) {
                    val t = min(size * (TextSteps.MOST - (TextSteps.MOST - TextSteps.LEAST) * k / (TRIES - 1)), width / WIDEST_EMS)
                    val set = rows(blocks, width, t, false, space)
                    // A page of few lines, spread over the height: rather one line more than wider ones.
                    val apart = if (height == null) 0f else max(0f, height / max(1, set.size) / t - EASY_PITCH)
                    val weight = looseness(set, t, space) + APART * apart * apart
                    if (weight < least && fits(set, t)) {
                        least = weight
                        s = t
                        rows = set
                    }
                }
                if (rows == null) s *= TextSteps.LEAST
            }
            while (rows == null) {
                s *= 0.985f
                rows = rows(blocks, width, s, centred, space).takeIf { fits(it, s) || s < 1f }
            }
            if (height == null) {
                val pitch = s * READING_PITCH
                return PageFlow(rows, s, pitch, 0f, pitch * rows.size)
            }
            val pitch = (height / max(1, rows.size)).coerceIn(s * MIN_PITCH, s * if (centred) MAX_PITCH else WIDEST_PITCH)
            val tall = pitch * rows.size
            return PageFlow(rows, s, pitch, max(0f, (height - tall) / 2f), tall)
        }

        /** How wide the spaces of [rows] stand open: the wide ones weigh far more than the many. */
        private fun looseness(rows: List<Row>, size: Float, space: Float): Double {
            var sum = 0.0
            var lines = 0
            rows.forEachIndexed { i, row ->
                if (row !is Row.Words) return@forEachIndexed
                lines++
                val gap = if (row.justified) (row.pieces[0].x - row.pieces[1].x - row.pieces[1].width) / size else space
                sum += (gap * gap * gap).toDouble()
                if (!row.justified && rows.getOrNull(i + 1) is Row.Words) sum += BARE
            }
            return if (lines == 0) 0.0 else sum / lines
        }

        private sealed interface Block {
            class Header(val surah: Int) : Block
            class Basmala(val text: String) : Block
            class Paragraph(val units: MutableList<MutableList<Word>>) : Block {
                /** Each unit's width in ems, once the paragraph is whole. */
                var ems = FloatArray(0)
            }
        }

        /** The page's lines joined into paragraphs, a surah's name and basmala between them. */
        private fun blocks(page: MushafPage, measure: (String) -> Float): List<Block> {
            val out = ArrayList<Block>()
            page.lines.forEachIndexed { l, line ->
                when (line) {
                    is MushafLine.SurahHeader -> out += Block.Header(line.surah)
                    is MushafLine.Basmala -> out += Block.Basmala(line.text)
                    is MushafLine.Text -> {
                        val units = (out.lastOrNull() as? Block.Paragraph ?: Block.Paragraph(ArrayList()).also { out += it }).units
                        line.tokens.forEachIndexed { t, text ->
                            val word = Word(text, l, t)
                            val before = units.lastOrNull()?.last()?.text
                            if (before != null && MushafDocument.joined(before, text)) {
                                units.last() += word
                            } else {
                                units += mutableListOf(word)
                            }
                        }
                    }
                }
            }
            for (b in out) if (b is Block.Paragraph) b.ems = FloatArray(b.units.size) { i -> measure(b.units[i].joinToString(" ") { it.text }) }
            return out
        }

        private fun rows(blocks: List<Block>, width: Float, size: Float, centred: Boolean, spaceEms: Float): List<Row> {
            val rows = ArrayList<Row>()
            val space = spaceEms * size
            for (b in blocks) when (b) {
                is Block.Header -> rows += Row.Header(b.surah)
                is Block.Basmala -> rows += Row.Basmala(b.text)
                is Block.Paragraph -> {
                    val widths = FloatArray(b.ems.size) { b.ems[it] * size }
                    val ends = breaks(widths, space, width, size)
                    var from = 0
                    ends.forEachIndexed { k, to ->
                        rows += place(b.units.subList(from, to), widths.copyOfRange(from, to), space, width, size, k == ends.lastIndex, centred)
                        from = to
                    }
                }
            }
            return rows
        }

        /**
         * Where each line ends (one past its last unit). The whole paragraph is weighed at once,
         * so that no line is left with wide gaps for the sake of a fuller one before it.
         */
        internal fun breaks(widths: FloatArray, space: Float, width: Float, size: Float): List<Int> {
            val n = widths.size
            val best = DoubleArray(n + 1) { Double.MAX_VALUE }
            val from = IntArray(n + 1)
            best[0] = 0.0
            for (j in 1..n) {
                var used = 0f
                var i = j - 1
                while (i >= 0) {
                    used += widths[i] + if (i < j - 1) space else 0f
                    // A unit wider than the line stands alone on its own.
                    if (used > width && i < j - 1) break
                    val gaps = j - 1 - i
                    val g = (max(0f, width - used) / size / if (gaps > 0) gaps.toFloat() else 0.5f).toDouble()
                    val cost = best[i] + if (j == n) 0.0 else g * g * g * 10 + g * g
                    if (cost < best[j]) {
                        best[j] = cost
                        from[j] = i
                    }
                    i--
                }
            }
            val ends = ArrayList<Int>()
            var j = n
            while (j > 0) {
                ends += j
                j = from[j]
            }
            return ends.asReversed()
        }

        /** Right to left from the right edge; the spaces widened to reach the left, unless it is centred or too bare. */
        private fun place(
            units: List<List<Word>>,
            widths: FloatArray,
            space: Float,
            width: Float,
            size: Float,
            last: Boolean,
            centred: Boolean,
        ): Row.Words {
            val natural = widths.sum()
            val gaps = widths.size - 1
            val stretched = if (gaps > 0) (width - natural) / gaps else space
            val justified = !centred && gaps > 0 && stretched <= size * WIDEST_SPACE &&
                (!last || natural + gaps * space >= width * FULL)
            val gap = if (justified) stretched else space
            var x = if (centred) (width + natural + gaps * space) / 2f else width
            return Row.Words(
                units.mapIndexed { i, words ->
                    x -= widths[i]
                    Piece(words, x, widths[i]).also { x -= gap }
                },
                justified,
            )
        }
    }
}
