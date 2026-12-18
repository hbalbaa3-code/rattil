package dev.rattil.meaning

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tafsir's own file, as it ships: every one of the 6,236 ayat the Mushaf has, each once, none
 * empty, none that is not an ayah (audit of build 205). Ayat are as the reader knows them, from
 * assets/ayat.txt. The text itself is never checked against anything but itself: it is kept as
 * the Tanzil Project publishes it (meaning/README.md).
 */
class MeaningFileTest {
    private val file = listOf("../meaning/assets/meaning/muyassar.txt", "meaning/assets/meaning/muyassar.txt")
        .map(::File).firstOrNull { it.exists() }

    private val ayat: Set<Pair<Int, Int>> = File("src/main/assets/ayat.txt").readLines()
        .filter { it.isNotBlank() }
        .map { line -> line.split('|').let { it[0].toInt() to it[1].toInt() } }
        .toSet()

    @Test fun theSwitchHasItsFile() {
        val on = File("../gradle.properties").readLines().any { it.trim() == "rattil.meaning=true" }
        if (on) assertTrue("rattil.meaning is on but meaning/assets/meaning/muyassar.txt is missing", file != null)
    }

    @Test fun everyAyahOnceAndNoOther() {
        val f = file ?: return
        val lines = f.readLines(Charsets.UTF_8)
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.startsWith("#") }
        val keys = lines.map { line ->
            val parts = line.split('|', limit = 3)
            assertEquals("not surah|ayah|text: ${line.take(40)}", 3, parts.size)
            assertTrue("empty meaning at ${parts[0]}:${parts[1]}", parts[2].isNotBlank())
            parts[0].trim().toInt() to parts[1].trim().toInt()
        }
        val twice = keys.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertTrue("given more than once: ${twice.take(10)}", twice.isEmpty())
        assertEquals(6236, ayat.size)
        val missing = ayat - keys.toSet()
        val strange = keys.toSet() - ayat
        assertTrue("no meaning for: ${missing.take(10)} (${missing.size} in all)", missing.isEmpty())
        assertTrue("not ayat of the Mushaf: ${strange.take(10)}", strange.isEmpty())

        // And as the app reads it.
        val text = MeaningText.parse(f.readLines(Charsets.UTF_8).asSequence())
        assertEquals(6236, text.size)
        ayat.forEach { (s, a) -> assertTrue("$s:$a", !text.of(s, a).isNullOrBlank()) }
    }
}
