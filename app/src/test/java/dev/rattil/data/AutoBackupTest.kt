package dev.rattil.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AutoBackupTest {
    @Test
    fun namedWithIsoDigits() {
        assertEquals("rattil-auto-2026-11-30.json", AutoBackup.name(LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun removesOnlyItsOwnOldestCopies() {
        val names = listOf(
            "rattil-auto-2026-10-05.json",
            "rattil-auto-2026-11-30.json",
            "rattil-auto-2026-11-02.json",
            "rattil-auto-2026-11-23.json",
            "rattil-auto-2026-11-09.json",
            "rattil-auto-2026-11-16.json",
            // The reader's own backups and anything else in the folder stay.
            "rattil-2026-01-01.json",
            "rattil-auto-notes.json",
            "photo.jpg",
        )
        assertEquals(listOf("rattil-auto-2026-11-02.json", "rattil-auto-2026-10-05.json"), AutoBackup.stale(names))
    }

    @Test
    fun keepsAllWhenFew() {
        assertEquals(emptyList<String>(), AutoBackup.stale(listOf("rattil-auto-2026-11-30.json")))
    }
}
