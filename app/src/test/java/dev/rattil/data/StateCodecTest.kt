package dev.rattil.data

import dev.rattil.model.AppState
import dev.rattil.model.CompletedKhatma
import dev.rattil.model.Look
import dev.rattil.model.Plans
import dev.rattil.model.Settings
import dev.rattil.model.StateRepair
import dev.rattil.model.markRead
import dev.rattil.model.portion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateCodecTest {
    private val khatma = Plans.finishBy(20_000, 20_029, 1).markRead(1, 20_000).markRead(2, 20_001)
    private val state = AppState(
        settings = Settings(look = Look.Night, readerName = "عبد الله", introSeen = true),
        khatma = khatma,
        completed = listOf(CompletedKhatma(startedOn = 19_900, finishedOn = 19_960, name = "عبد الله")),
        lastPage = 3,
    )

    @Test
    fun aSoundFileReadsAsWritten() {
        val read = StateCodec.decode(StateCodec.encode(state))!!
        assertEquals(state, read.state)
        assertFalse(read.lost)
    }

    @Test
    fun aFileFromBeforeVersionsReadsWithEveryNewFieldAtItsDefault() {
        val old = """{"settings":{"look":"Sepia"},"khatma":null,"completed":[],"lastPage":40}"""
        val read = StateCodec.decode(old)!!
        assertEquals(Look.Sepia, read.state.settings.look)
        assertEquals(40, read.state.lastPage)
        assertEquals(StateRepair.VERSION, read.state.version)
        assertNull(read.state.secondsPerPage)
        assertFalse(read.lost)
    }

    @Test
    fun anUnknownValueFromANewerBuildKeepsEverythingElse() {
        val text = StateCodec.encode(state).replace("\"Night\"", "\"Holographic\"")
        val read = StateCodec.decode(text)!!
        assertEquals(Look.Paper, read.state.settings.look)
        assertEquals(state.khatma, read.state.khatma)
        assertEquals(state.completed, read.state.completed)
    }

    @Test
    fun anUnreadableSettingCostsOnlyItself() {
        // A list of enums is not coerced: one unknown prayer breaks the settings.
        val text = StateCodec.encode(state).replace("\"sittingPrayers\":[\"Fajr\"", "\"sittingPrayers\":[\"Tahajjud\"")
        val read = StateCodec.decode(text)!!
        assertTrue(read.lost)
        assertEquals(state.khatma, read.state.khatma)
        assertEquals(state.completed, read.state.completed)
        assertEquals("عبد الله", read.state.settings.readerName)
    }

    @Test
    fun aBrokenKhatmaStillKeepsTheSealedLetters() {
        val text = StateCodec.encode(state).replace("\"mode\":\"FinishBy\"", "\"mode\":\"Moonwise\"")
        val read = StateCodec.decode(text)!!
        assertTrue(read.lost)
        assertNull(read.state.khatma)
        assertEquals(state.completed, read.state.completed)
    }

    /** Damage in two places (the Khatma's day marker, one sealed letter) costs only those. */
    @Test
    fun twoDamagedPlacesCostOnlyThemselves() {
        val two = state.copy(
            khatma = khatma.copy(dayMark = dev.rattil.model.DayMark(20_001, 1)),
            completed = state.completed + CompletedKhatma(startedOn = 19_970, finishedOn = 19_999),
        )
        val text = StateCodec.encode(two)
            .replace("\"doneAtStart\":1", "\"doneAtStart\":20E405")
            .replace("\"startedOn\":19970", "\"startedOn\":{}")
        val read = StateCodec.decode(text)!!
        assertTrue(read.lost)
        assertEquals(two.khatma!!.copy(dayMark = null), read.state.khatma)
        assertEquals(state.completed, read.state.completed)
        assertEquals("عبد الله", read.state.settings.readerName)
        assertEquals(Look.Night, read.state.settings.look)
    }

    @Test
    fun impossibleValuesAreRepairedNotFatal() {
        val text = StateCodec.encode(state.copy(khatma = Plans.dailyPortion(20_000, pace = 5), lastPage = 3))
            .replace("\"pace\":5", "\"pace\":0").replace("\"lastPage\":3", "\"lastPage\":99999")
        val read = StateCodec.decode(text)!!
        assertEquals(1, read.state.khatma!!.pace)
        assertEquals(604, read.state.lastPage)
        assertNotNull(read.state.khatma!!.portion(20_001)) // no divide by zero
    }

    @Test
    fun notJsonAtAllReadsAsNothing() {
        assertNull(StateCodec.decode("\u0000\u0001garbage"))
    }
}
