package dev.rattil.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/** One line of a Mushaf page, in print order (top to bottom). */
sealed interface MushafLine {
    /** A surah title frame. */
    data class SurahHeader(val surah: Int) : MushafLine

    /** The basmala, as glyphs of the QPC basmala font. */
    data class Basmala(val glyphs: String) : MushafLine

    /**
     * A line of verses. Each token is one word (or verse-end marker) as glyphs of the page's
     * QPC font, in reading order: the first token is the rightmost.
     */
    data class Text(val tokens: List<String>, val verses: String) : MushafLine
}

data class MushafPage(val number: Int, val lines: List<MushafLine>)

/** Reads the compact page files of the Mushaf pack (see tools/build_mushaf.py). */
object MushafPageParser {
    @Serializable
    private class RawPage(val lines: List<RawLine>)

    @Serializable
    private class RawLine(val t: String, val s: Int = 0, val g: JsonElement? = null, val v: String = "")

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(number: Int, text: String): MushafPage {
        val raw = json.decodeFromString(RawPage.serializer(), text)
        val lines = raw.lines.map { line ->
            when (line.t) {
                "h" -> MushafLine.SurahHeader(line.s)
                "b" -> MushafLine.Basmala((line.g as JsonPrimitive).content)
                "x" -> MushafLine.Text((line.g as JsonArray).map { (it as JsonPrimitive).content }, line.v)
                else -> error("page $number: unknown line type '${line.t}'")
            }
        }
        return MushafPage(number, lines)
    }
}
