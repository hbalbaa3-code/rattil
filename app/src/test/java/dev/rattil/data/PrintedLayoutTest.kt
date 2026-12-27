package dev.rattil.data

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The printed page's layout as the app carries it, held to the Complex's document and fonts. */
class PrintedLayoutTest {
    private val layout by lazy { File(Hafs.assets, PrintedLayout.FILE).inputStream().use { PrintedLayout.read(it) } }

    @Test
    fun everyPageHoldsTheDocumentsAyatInOrder() {
        assertNull(layout.fault(Hafs.ayat::range))
    }

    @Test
    fun theComplexsFontsAreNamedWithTheirHashes() {
        assertEquals(48, layout.fonts.size)
        assertEquals("QCF4_QBSML", layout.fonts[0].name)
        assertEquals((1..47).map { "QCF4_Hafs_%02d_W".format(it) }, layout.fonts.drop(1).map { it.name })
    }

    /** The fonts the build carries (fetched from the Complex) are its files byte for byte. */
    @Test
    fun theFontsCarriedAreTheComplexs() {
        val missing = layout.fonts.filterNot { File(Hafs.assets, it.file).isFile }
        if (missing.size == layout.fonts.size) return // a build without them: the app stays closed, checked there
        assertTrue("fonts missing: ${missing.map { it.name }}", missing.isEmpty())
        for (f in layout.fonts) {
            val sha = MessageDigest.getInstance("SHA-256").digest(File(Hafs.assets, f.file).readBytes())
            assertTrue("${f.name} is not the Complex's file", sha.contentEquals(f.sha256))
        }
    }

    @Test
    fun aPageMayNotDifferFromTheDocument() {
        val other = layout.fault { page -> Hafs.ayat.range(if (page == 300) 301 else page) }
        assertEquals("page 300: other ayat than the document's", other)
    }

    @Test
    fun theOpeningPagesAreSmallerAndCentred() {
        for (n in 1..2) {
            val page = layout.pages[n - 1]
            assertTrue(page.lines.all { it.em < 1000 && it.centred })
            assertEquals(PrintedLayout.Kind.SurahName, page.lines.first().kind)
        }
        assertTrue(layout.pages[2].lines.filter { it.kind == PrintedLayout.Kind.Words }.all { it.em == 1000 })
    }

    @Test
    fun everyGlyphStandsInsideTheColumn() {
        for (page in layout.pages) for (line in page.lines) for (g in line.glyphs) {
            val right = g.x - g.advance * line.em / 1000
            assertTrue("page ${page.number}: a glyph past the column's right edge (${right})", right >= -1000)
            assertTrue("page ${page.number}: a glyph past the column's left edge (${g.x})", g.x <= layout.column + 1000)
        }
    }
}
