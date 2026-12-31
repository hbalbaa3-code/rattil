package dev.rattil.meaning

import dev.rattil.data.Hafs
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tafsir's own files, as they ship: the Complex's, byte for byte (simplified-tafsir-data-3.0.zip,
 * meaning/README.md), with every one of the 6,236 ayat the Mushaf has, each once, none empty, none
 * that is not an ayah, and every word of it shown. Ayat are as the reader knows them.
 */
class MeaningFileTest {
    private val dir = listOf("../meaning/assets/meaning", "meaning/assets/meaning").map(::File).first { it.exists() }
    private val file = File(dir, "tafseerMouaser_v03.txt")
    private val rows by lazy {
        file.readText(Charsets.UTF_8).split('\n').filter { it.isNotEmpty() }.drop(1).map { it.split('\t') }
    }
    private val text by lazy { file.bufferedReader().useLines { MeaningText.parse(it) } }

    private val ayat: Set<Pair<Int, Int>> = (1..114).flatMap { s ->
        generateSequence(1) { it + 1 }.takeWhile { Hafs.ayat.of(s, it).isNotEmpty() }.map { s to it }
    }.toSet()

    private fun sha(f: File) = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }

    @Test fun theComplexsFilesUnaltered() {
        assertEquals("df92e4e2c86b0a57cf67c31e710b55db00f04ba0ee6f18c497bb5f8b1b1be0cc", sha(file))
        assertEquals("d560bbbc7a90a4f4d416d206a5ac48bd8a1ad00273d64d232f16ca54941bd041", sha(File(dir, "uthmanic_hafs_v20.ttf")))
    }

    @Test fun everyAyahOnceAndNoOther() {
        rows.forEach { assertEquals("not twelve columns: ${it.take(5)}", 12, it.size) }
        assertEquals(6236, ayat.size)
        assertEquals(6236, rows.size)
        assertEquals(ayat, rows.map { it[3].toInt() to it[8].toInt() }.toSet())
        assertEquals(6236, text.size)
        rows.forEach { r ->
            assertTrue("empty meaning at ${r[3]}:${r[8]}", r[11].isNotBlank())
            assertEquals(r[11], text.of(r[3].toInt(), r[8].toInt()))
        }
    }

    /** What the reader sees at each ayah: all the file has for it, word for word, and no tag. */
    @Test fun everyWordIsShown() {
        for (r in rows) {
            val s = r[3].toInt()
            val a = r[8].toInt()
            val shown = text.pieces(s, a)!!.joinToString("") { it.text }
            val own = r[11].replace("<span class='aya'>", "").replace("</span>", "").trim()
            val (start, end) = text.place(s, a)
            assertEquals("$s:$a is not where the sheet opens", own, shown.substring(start, end))
            assertFalse("$s:$a shows a tag", '<' in shown || '>' in shown)
            assertTrue("$s:$a", a in text.passage(s, a))
            assertTrue("$s:$a: a passage of ${text.passage(s, a)}", text.passage(s, a).count() <= 12)
        }
        // Al Imran 3 and 4: one sentence, whole at both.
        assertEquals(3..4, text.passage(3, 3))
        assertEquals(3..4, text.passage(3, 4))
    }
}
