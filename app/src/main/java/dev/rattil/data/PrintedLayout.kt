package dev.rattil.data

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/**
 * The printed Madinah page (owner, 27 Dec 2026): every page of the Complex's 1441H print, line for
 * line, drawn in the Complex's own QCF4 page fonts. One glyph is one word, an ayah's number, a
 * quarter's sign, the basmala or a surah's name, each drawn whole as the font has it.
 *
 * From `assets/printed/pages.bin` (tools/printed/build_layout.py): which glyph of which font, on
 * which page and line and in which order, is the Complex's own word table (Mushaf Publisher 3.16,
 * Quran.mdb), unchanged; where each glyph stands on its line was measured on the Complex's 1441H
 * print. The fonts are not in the file, only their names and SHA-256: they are read from the
 * app's assets as the Complex published them, and checked against these before they are drawn.
 * Pure; tested in PrintedLayoutTest.
 */
class PrintedLayout(
    val fonts: List<Font>,
    /** The text's width on the page, in font units. */
    val column: Int,
    /** The pitch between lines, in font units. */
    val pitch: Int,
    val pages: List<Page>,
) {
    class Font(val name: String, val sha256: ByteArray) {
        val file get() = "$DIR/fonts/$name.ttf"
    }

    class Page(val number: Int, val lines: List<Line>) {
        /** The ayat whose words are on this page, in order (an ayah across two pages is on both). */
        val ayat: List<Pair<Int, Int>> by lazy {
            lines.flatMap { it.glyphs }.filter { it.type == WORD }.map { it.surah to it.ayah }.distinct()
        }

        /** The fonts this page is drawn in (their indexes in [fonts]). */
        val fonts: Set<Int> by lazy { lines.flatMapTo(HashSet()) { l -> l.glyphs.map { it.font } } }
    }

    class Line(
        val kind: Kind,
        /** Set in the middle of the line, as the Complex's program does, not across it. */
        val centred: Boolean,
        /** The baseline, in font units below the page's top ([TOP] above the first line's ink). */
        val baseline: Int,
        /** The glyphs' size, of 1000 of the page's usual size (the two opening pages are set smaller). */
        val em: Int,
        val glyphs: List<Glyph>,
    )

    enum class Kind { Words, Basmala, SurahName }

    class Glyph(
        /** The Complex's own kind of glyph: [WORD], [BASMALA], [SURAH], [AYAH], [QUARTER], [SAJDA]. */
        val type: Int,
        /** Its font, an index in [fonts]. */
        val font: Int,
        /** Its character in that font. */
        val code: Int,
        /**
         * Its advance in the font, in units of an em of [UNITS_PER_EM] (QCF4_QBSML has 2048 to its em,
         * the page fonts 2500): what the phone must measure too, at that size.
         */
        val advance: Int,
        val surah: Int,
        val ayah: Int,
        /**
         * Where it is drawn from (its left end; it runs [advance] to the right), left of the
         * column's right edge, in font units of the page's usual size (as [Line.baseline]).
         */
        val x: Int,
    ) {
        val text: String get() = String(Character.toChars(code))
    }

    /**
     * Why this layout may not be shown, or null: every page holds its 15 lines (the two opening
     * pages 8), every ayah is there once, in order, with its number, and each page begins and ends
     * on the very ayat the Complex's document has on it ([document]: the first and last ayah of a
     * page), so a Khatma's pages, its bookmarks and its plan are the same in both readers.
     */
    fun fault(document: (page: Int) -> Pair<Pair<Int, Int>, Pair<Int, Int>>?): String? {
        if (pages.size != PAGES) return "${pages.size} pages"
        var last = 0 to 0
        var count = 0
        val numbers = HashSet<Pair<Int, Int>>()
        for (page in pages) {
            val lines = if (page.number <= 2) 8 else 15
            if (page.lines.size != lines) return "page ${page.number}: ${page.lines.size} lines"
            if (page.lines.any { it.glyphs.isEmpty() }) return "page ${page.number}: an empty line"
            val ayat = page.ayat
            if (ayat.isEmpty()) return "page ${page.number}: no words"
            if (document(page.number) != ayat.first() to ayat.last()) return "page ${page.number}: other ayat than the document's"
            for (a in ayat) {
                if (a == last) continue
                val next = a.first == last.first && a.second == last.second + 1 || a.first == last.first + 1 && a.second == 1
                if (!next) return "page ${page.number}: ${a.first}:${a.second} after ${last.first}:${last.second}"
                last = a
                count++
            }
            for (line in page.lines) for (g in line.glyphs) {
                if (g.type !in KINDS) return "page ${page.number}: a glyph of kind ${g.type}"
                if (g.advance <= 0) return "page ${page.number}: a glyph of no width"
                if (g.type == AYAH && !numbers.add(g.surah to g.ayah)) return "page ${page.number}: ${g.surah}:${g.ayah} numbered twice"
            }
        }
        if (count != AYAT || last != 114 to 6) return "$count ayat"
        if (numbers.size != AYAT) return "${numbers.size} ayah numbers"
        return null
    }

    companion object {
        const val DIR = "printed"
        const val FILE = "$DIR/pages.bin"
        const val PAGES = 604
        const val UNITS_PER_EM = 2500

        /** The page's top, in font units above the reference the baselines are measured from. */
        const val TOP = 600

        /** The page's height, from [TOP], in font units: the last line's tails included. */
        const val HEIGHT = 67_200

        const val WORD = 1
        const val BASMALA = 4
        const val SURAH = 5
        const val AYAH = 6
        const val QUARTER = 7
        const val SAJDA = 8
        private val KINDS = setOf(WORD, BASMALA, SURAH, AYAH, QUARTER, SAJDA)

        const val AYAT = 6236

        fun read(input: InputStream): PrintedLayout {
            val d = DataInputStream(input.buffered())
            val magic = ByteArray(4).also { d.readFully(it) }
            if (String(magic, Charsets.US_ASCII) != "RTLP") throw IOException("not the printed layout")
            if (d.readUnsignedShort() != 1) throw IOException("another version of the printed layout")
            val fonts = List(d.readUnsignedShort()) {
                val name = ByteArray(d.readUnsignedByte()).also { d.readFully(it) }.toString(Charsets.UTF_8)
                Font(name, ByteArray(32).also { d.readFully(it) })
            }
            val column = d.readInt()
            d.readInt() // the even pages' shift on the print: the app sets every page alike
            val pitch = d.readInt()
            val pages = List(PAGES) { p ->
                Page(p + 1, List(d.readUnsignedByte()) {
                    val kind = Kind.entries.getOrNull(d.readUnsignedByte()) ?: throw IOException("a line of no kind")
                    val centred = d.readUnsignedByte() == 1
                    val count = d.readUnsignedShort()
                    val baseline = d.readInt()
                    val em = d.readUnsignedShort()
                    Line(kind, centred, baseline + TOP, em, List(count) {
                        val type = d.readUnsignedByte()
                        val font = d.readUnsignedByte()
                        if (font >= fonts.size) throw IOException("a glyph of no font")
                        Glyph(type, font, d.readUnsignedShort(), d.readUnsignedShort(), d.readUnsignedByte(), d.readUnsignedShort(), d.readInt())
                    })
                })
            }
            if (d.read() != -1) throw IOException("more than the printed layout")
            return PrintedLayout(fonts, column, pitch, pages)
        }
    }
}
