package dev.rattil.data

/** One line of a Mushaf page, as the Complex's document has it (top to bottom). */
sealed interface MushafLine {
    /** A surah's name: drawn as the print draws it (SurahDrawing). */
    data class SurahHeader(val surah: Int) : MushafLine

    /** The basmala that opens a surah. */
    data class Basmala(val text: String) : MushafLine

    /**
     * Words of the Quran, in reading order. A word carries what the document ties to it: the
     * quarter's sign before it, the ayah's number after it.
     */
    data class Text(val tokens: List<String>) : MushafLine
}

data class MushafPage(val number: Int, val lines: List<MushafLine>)