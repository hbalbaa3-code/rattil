package dev.rattil.data

import java.io.IOException
import java.nio.ByteBuffer

/**
 * How wide each word of the Mushaf is, and how far its ink reaches, in the units of the Complex's
 * font: measured outside Android, by another program (tools/build_word_shapes.py), for every
 * different word of the document. A phone whose own text engine measures a word otherwise would
 * draw it otherwise, so the word is not shown at all ([MushafData]).
 *
 * The file lists the words by where they first stand in the document, not by their letters, so
 * it holds no text of the Quran.
 */
class WordShapes private constructor(private val shapes: Map<String, Shape>) {
    /** In font units, right to left from the pen's start: advance, and the ink's box about the baseline (up is positive). */
    class Shape(val advance: Int, val left: Int, val top: Int, val right: Int, val bottom: Int)

    val size: Int get() = shapes.size

    fun of(word: String): Shape? = shapes[word]

    companion object {
        const val FILE = "words.bin"
        const val UNITS_PER_EM = 2048

        /** The text engines round differently by a unit or two; a mark lost or moved shows far beyond it. */
        const val WIDTH_TOLERANCE = 3
        const val INK_TOLERANCE = 24

        fun read(bytes: ByteArray, pages: List<MushafPage>): WordShapes {
            val words = LinkedHashSet<String>(40_000)
            for (page in pages) for (line in page.lines) when (line) {
                is MushafLine.SurahHeader -> {}
                is MushafLine.Basmala -> words += line.text
                is MushafLine.Text -> words += line.tokens
            }
            val b = ByteBuffer.wrap(bytes)
            if (bytes.size != 4 + words.size * 10 || b.int != words.size) throw IOException("the measures are not of this text")
            return WordShapes(
                words.associateWith {
                    Shape(b.short.toInt(), b.short.toInt(), b.short.toInt(), b.short.toInt(), b.short.toInt())
                },
            )
        }

        /**
         * The size, in pixels, a word is drawn at to be measured: its ink's box comes in whole
         * pixels, each of them finer than [INK_TOLERANCE].
         */
        const val MEASURE_SIZE = 256f
        private const val UNITS_PER_PIXEL = 8

        /** Whether what the phone measured at [MEASURE_SIZE] (y down, as it gives it) is the word as the font has it. */
        fun same(shape: Shape, advance: Float, left: Int, top: Int, right: Int, bottom: Int): Boolean =
            off(shape, advance, left, top, right, bottom).let { o ->
                kotlin.math.abs(o[0]) <= WIDTH_TOLERANCE && (1..4).all { kotlin.math.abs(o[it]) <= INK_TOLERANCE }
            }

        /** How far that is from the font, in font units: advance, left, top, right, bottom. */
        fun off(shape: Shape, advance: Float, left: Int, top: Int, right: Int, bottom: Int) = floatArrayOf(
            advance * UNITS_PER_PIXEL - shape.advance,
            left * UNITS_PER_PIXEL - shape.left + 0f,
            -top * UNITS_PER_PIXEL - shape.top + 0f,
            right * UNITS_PER_PIXEL - shape.right + 0f,
            -bottom * UNITS_PER_PIXEL - shape.bottom + 0f,
        )
    }
}