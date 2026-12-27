package dev.rattil.data

import dev.rattil.model.AyahIndex
import dev.rattil.model.AyahSpan
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * The King Fahd Complex's own text of the Mushaf, "KFGQPC Hafs V30.docx", read as it is. The app
 * carries the Complex's document and its font byte for byte (their licence allows no alteration),
 * so nothing is converted beforehand: the pages, their lines and their words are read out of the
 * document here, each time the app starts, and never normalised or respelt.
 *
 * A page ends at the document's page break and a line at its line break; words are parted by the
 * ordinary space. What the Complex ties to a word with a no-break space stays part of that word:
 * the ayah's number after its last word, and the quarter's sign (۞) before its first.
 *
 * The document is refused whole, never read in part, unless it has every page, surah and ayah in
 * its order.
 */
object MushafDocument {
    const val TEXT_FILE = "hafs/KFGQPC Hafs V30.docx"
    const val FONT_FILE = "hafs/KFGQPC Hafs V30.ttf"

    /** The two files as the Complex published them (KFGQPC Hafs 3.0). */
    const val TEXT_SHA256 = "6e54d8811c82d586fadc1558fede6170954508ec2456db52fe545646d6515676"
    const val FONT_SHA256 = "c9dd7e71a454565b13d89e5e6f2663a918acb0a20a23eea31eccb32a3aeec47a"

    const val PAGES = 604
    const val SURAHS = 114
    const val AYAT = 6236

    /** Ayah end sign (۝), before the ayah's number. */
    const val AYAH_END = '\u06DD'

    /** A quarter of a hizb begins (۞). */
    const val QUARTER = '\u06DE'
    const val TIE = '\u00A0'

    // By their codes, so that no editor can put two marks of a letter in another order.
    private const val SURAH = "\u0633\u064F\u0648\u0631\u064E\u0629\u064F "

    /** The basmala over a surah; over at-Tin and al-Qadr its first letter is doubled, joined to the surah before. */
    private val BASMALAS = setOf(
        "\u0628\u0650\u0633\u06E1\u0645\u0650" + REST,
        "\u0628\u0651\u0650\u0633\u06E1\u0645\u0650" + REST,
    )
    private const val REST = " \u0671\u0644\u0644\u0651\u064E\u0647\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u06E1\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650"

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }

    /** The document's bytes, read: throws if they are not the Complex's file, or not the whole Mushaf. */
    fun open(bytes: ByteArray): List<MushafPage> {
        if (sha256(bytes) != TEXT_SHA256) throw IOException("not the Complex's document")
        return pages(lines(bytes.inputStream()))
    }

    /** The lines of every page, as the document breaks them. */
    fun lines(docx: InputStream): List<List<String>> {
        ZipInputStream(docx).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: throw IOException("no text in the document")
                if (entry.name == "word/document.xml") return Scanner(zip).read()
            }
        }
    }

    /** What each line is: a surah's name, the basmala that opens it, or words of the Quran. */
    fun pages(lines: List<List<String>>): List<MushafPage> {
        if (lines.size != PAGES) throw IOException("${lines.size} pages")
        var surah = 0
        var opening = false
        val pages = lines.mapIndexed { p, page ->
            MushafPage(
                p + 1,
                page.map { line ->
                    when {
                        line.startsWith(SURAH) && AYAH_END !in line -> MushafLine.SurahHeader(++surah).also { opening = true }
                        opening && line in BASMALAS -> MushafLine.Basmala(line).also { opening = false }
                        else -> MushafLine.Text(line.split(' ').filter { it.isNotEmpty() }).also { opening = false }
                    }
                },
            )
        }
        if (surah != SURAHS) throw IOException("$surah surahs")
        return pages
    }

    /**
     * Where every ayah is: page, line, and its words' places in the line. Follows the numbers the
     * document writes at each ayah's end, and throws if one is missing or out of its order.
     */
    fun index(pages: List<MushafPage>): AyahIndex {
        val spans = LinkedHashMap<Pair<Int, Int>, List<AyahSpan>>(AYAT * 2)
        var surah = 0
        var ayah = 0
        var open = ArrayList<AyahSpan>()
        for (page in pages) page.lines.forEachIndexed { l, line ->
            when (line) {
                is MushafLine.SurahHeader -> {
                    if (open.isNotEmpty()) throw IOException("surah $surah has words after its last ayah")
                    surah = line.surah
                    ayah = 0
                }
                is MushafLine.Basmala -> {}
                is MushafLine.Text -> {
                    var first = 0
                    line.tokens.forEachIndexed { t, word ->
                        val number = numberIn(word) ?: return@forEachIndexed
                        if (number != ++ayah) throw IOException("surah $surah: ayah $number where $ayah was due")
                        open.add(AyahSpan(page.number, l, first, t))
                        spans[surah to ayah] = open
                        open = ArrayList()
                        first = t + 1
                    }
                    if (first < line.tokens.size) open.add(AyahSpan(page.number, l, first, line.tokens.lastIndex))
                }
            }
        }
        if (open.isNotEmpty() || spans.size != AYAT) throw IOException("${spans.size} ayat")
        return AyahIndex.of(spans)
    }

    /** The line drawn over the words of a prostration: the font joins it from word to word. */
    private const val OVERLINE = '\u06E4'

    /** Whether [word], after [before], shares the line over them: the two are never parted. */
    fun joined(before: String, word: String): Boolean = OVERLINE in word && OVERLINE in before && AYAH_END !in before

    /** [words] with those that share a line over them as one, the font's own space between. */
    fun units(words: List<String>): List<String> {
        val out = ArrayList<String>(words.size)
        words.forEachIndexed { i, w -> if (i > 0 && joined(words[i - 1], w)) out[out.lastIndex] = out.last() + " " + w else out += w }
        return out
    }

    /** The number of the ayah that ends with [word], or null within an ayah. */
    fun numberIn(word: String): Int? {
        val at = word.indexOf(AYAH_END)
        if (at < 0) return null
        var n = 0
        for (i in at + 1 until word.length) {
            val d = word[i] - '٠'
            if (d !in 0..9) throw IOException("a word after the ayah's number")
            n = n * 10 + d
        }
        return n
    }

    /**
     * Reads the text of a Word document as it streams past, holding only the text: the runs'
     * text (`w:t`), the line and page breaks (`w:br`) and the paragraphs' ends.
     */
    private class Scanner(private val input: InputStream) {
        private val pages = ArrayList<List<String>>()
        private var page = ArrayList<String>()
        private var line = Bytes()

        fun read(): List<List<String>> {
            val buffer = ByteArray(1 shl 16)
            val tag = Bytes()
            var inTag = false
            var inText = false
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                for (i in 0 until n) {
                    val b = buffer[i]
                    if (inTag) {
                        if (b == GT) {
                            inTag = false
                            when (val t = tag.text()) {
                                "w:t" -> inText = true
                                "/w:t" -> inText = false
                                "/w:p" -> endLine()
                                else -> if (t.startsWith("w:t ") && !t.endsWith("/")) {
                                    inText = true
                                } else if (t == "w:br/" || t.startsWith("w:br ")) {
                                    endLine()
                                    if ("w:type=\"page\"" in t) endPage()
                                }
                            }
                            tag.clear()
                        } else {
                            tag.add(b)
                        }
                    } else if (b == LT) {
                        inTag = true
                    } else if (inText) {
                        // The document writes every character plainly; a coded one would be read wrongly.
                        if (b == AMP) throw IOException("a coded character in the text")
                        line.add(b)
                    }
                }
            }
            endLine()
            endPage()
            return pages
        }

        private fun endLine() {
            val text = line.text().trim(' ')
            if (text.isNotEmpty()) page.add(text)
            line.clear()
        }

        private fun endPage() {
            pages.add(page)
            page = ArrayList()
        }
    }

    private class Bytes {
        private var a = ByteArray(1024)
        private var n = 0

        fun add(b: Byte) {
            if (n == a.size) a = a.copyOf(n * 2)
            a[n++] = b
        }

        fun clear() {
            n = 0
        }

        fun text() = String(a, 0, n, Charsets.UTF_8)
    }

    private const val LT = '<'.code.toByte()
    private const val GT = '>'.code.toByte()
    private const val AMP = '&'.code.toByte()
}
