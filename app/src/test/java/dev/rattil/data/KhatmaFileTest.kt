package dev.rattil.data

import dev.rattil.model.AppState
import dev.rattil.model.Look
import dev.rattil.model.Plans
import dev.rattil.model.Settings
import dev.rattil.model.markRead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class KhatmaFileTest {
    @Test
    fun aBackupComesBackAsItWent() {
        val state = AppState(
            settings = Settings(look = Look.Sepia, city = "cairo", dim = 0.3f, introSeen = true),
            khatma = Plans.finishBy(20_000, 20_029, 1).markRead(1, 20_000),
            lastPage = 2,
        )
        assertEquals(state, KhatmaFile.read(KhatmaFile.write(state)))
    }

    @Test
    fun otherFilesAreRefused() {
        assertNull(KhatmaFile.read("""{"app":"other","format":1,"state":{}}"""))
        assertNull(KhatmaFile.read("""{"app":"rattil","format":99,"state":{}}"""))
        assertNull(KhatmaFile.read("not json"))
    }

    @Test
    fun aBackupWithImpossibleValuesIsRefusedWhole() {
        val good = KhatmaFile.write(AppState(khatma = Plans.dailyPortion(20_000, pace = 5)))
        assertNull(KhatmaFile.read(good.replace("\"pace\": 5", "\"pace\": 0")))
        assertNull(KhatmaFile.read(good.replace("\"lastPage\": 1", "\"lastPage\": 99999")))
        assertNull(KhatmaFile.read(good.replace("\"format\": 1", "\"format\": 0")))
    }

    @Test
    fun aValueFromANewerBuildFallsBackToItsDefault() {
        val text = KhatmaFile.write(AppState(settings = Settings(look = Look.Sepia, introSeen = true)))
        val read = KhatmaFile.read(text.replace("\"Sepia\"", "\"Holographic\""))!!
        assertEquals(Look.Paper, read.settings.look)
        assertEquals(true, read.settings.introSeen)
    }

    @Test
    fun fileNamesUseIsoDigits() {
        assertEquals("rattil-2026-11-18.json", KhatmaFile.name(LocalDate.of(2026, 11, 18)))
    }

    @Test
    fun aBackupFromANewerRattilIsToldApart() {
        val newer = """{"app":"rattil","format":99,"state":{}}"""
        assertNull(KhatmaFile.read(newer))
        org.junit.Assert.assertTrue(KhatmaFile.isNewer(newer))
        org.junit.Assert.assertFalse(KhatmaFile.isNewer("""{"app":"other","format":99,"state":{}}"""))
        org.junit.Assert.assertFalse(KhatmaFile.isNewer(KhatmaFile.write(dev.rattil.model.AppState())))
        org.junit.Assert.assertFalse(KhatmaFile.isNewer("not json"))
    }
}
