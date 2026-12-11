package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StateRepairTest {
    @Test
    fun aSoundStateHasNoProblemsAndStaysAsItIs() {
        val s = AppState(khatma = Plans.finishBy(20_000, 20_029, 41), lastPage = 41)
        assertTrue(StateRepair.problems(s).isEmpty())
        assertEquals(s, StateRepair.sanitized(s))
    }

    @Test
    fun impossibleValuesAreNamedAndRepaired() {
        val k = Plans.dailyPortion(20_000, pace = 5).copy(pace = 0, pagesDone = 900, series = Series(total = 3, number = 7, endDay = 20_020))
        val s = AppState(khatma = k, lastPage = 0, settings = Settings(reminderMinute = 5000, dim = Float.NaN))
        assertEquals(5, StateRepair.problems(s).size) // lastPage, pace, pagesDone, series, reminderMinute
        val fixed = StateRepair.sanitized(s)
        assertTrue(StateRepair.problems(fixed).isEmpty())
        assertEquals(1, fixed.khatma!!.pace)
        assertEquals(604, fixed.khatma!!.pagesDone)
        assertEquals(3, fixed.khatma!!.series!!.number)
        assertEquals(null, fixed.settings.reminderMinute)
        assertEquals(0f, fixed.settings.dim)
    }

    @Test
    fun anOlderStateIsBroughtUpToDate() {
        assertEquals(StateRepair.VERSION, StateRepair.migrate(AppState(version = 0)).version)
        assertEquals(StateRepair.VERSION + 1, StateRepair.migrate(AppState(version = StateRepair.VERSION + 1)).version)
    }

    @Test
    fun ramadanSetAheadIsKeptInRange() {
        val sound = AppState(ramadanAhead = RamadanAhead(1448, 2))
        assertTrue(StateRepair.problems(sound).isEmpty())
        for (total in listOf(0, -3, StateRepair.MAX_SERIES + 1)) {
            val bad = AppState(ramadanAhead = RamadanAhead(1448, total))
            assertFalse(StateRepair.problems(bad).isEmpty())
            val fixed = StateRepair.sanitized(bad)
            assertTrue(StateRepair.problems(fixed).isEmpty())
            assertEquals(1448, fixed.ramadanAhead!!.year)
        }
    }
}
