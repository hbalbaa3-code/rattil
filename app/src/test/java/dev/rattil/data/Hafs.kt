package dev.rattil.data

import dev.rattil.model.AyahIndex
import java.io.File

/** The Mushaf as the app carries it, for the tests: the Complex's two files and the words' measures. */
object Hafs {
    val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first(File::isDirectory)
    val docx: ByteArray by lazy { File(assets, MushafDocument.TEXT_FILE).readBytes() }
    val font: ByteArray by lazy { File(assets, MushafDocument.FONT_FILE).readBytes() }
    val lines: List<List<String>> by lazy { MushafDocument.lines(docx.inputStream()) }
    val pages: List<MushafPage> by lazy { MushafDocument.open(docx) }
    val ayat: AyahIndex by lazy { MushafDocument.index(pages) }
    val shapes: WordShapes by lazy { WordShapes.read(File(assets, WordShapes.FILE).readBytes(), pages) }

    val index: QuranIndex by lazy { QuranIndex.parse(File(assets, "quran-index.json").readText()) }

    const val SPACE = 450f / WordShapes.UNITS_PER_EM

    /** A text's width in ems, from its words' own measures (a word's shape never depends on its neighbours). */
    fun ems(text: String): Float = shapes.of(text)?.let { it.advance.toFloat() / WordShapes.UNITS_PER_EM } ?: run {
        val words = text.split(' ')
        if (words.all { it.isEmpty() }) return SPACE * (words.size - 1)
        var sum = SPACE * (words.size - 1)
        for (w in words) sum += shapes.of(w)!!.advance.toFloat() / WordShapes.UNITS_PER_EM
        sum
    }

    fun words(surah: Int, ayah: Int): List<String> = ayat.of(surah, ayah).flatMap { s ->
        (pages[s.page - 1].lines[s.line] as MushafLine.Text).tokens.subList(s.first, s.last + 1)
    }

    /** Letters only, as the plain text spells them closely enough to compare. */
    fun bare(word: String) = word.filter { it in '\u0621'..'\u064A' || it == '\u0671' }.replace('\u0671', '\u0627')
}
