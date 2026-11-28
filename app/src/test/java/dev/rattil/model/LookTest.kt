package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LookTest {
    @Test
    fun autoIsPaperByDayAndNightAfterIsha() {
        assertEquals(Look.Paper, Look.Auto.at(Prayer.Fajr))
        assertEquals(Look.Paper, Look.Auto.at(Prayer.Asr))
        assertEquals(Look.Paper, Look.Auto.at(Prayer.Maghrib))
        assertEquals(Look.Night, Look.Auto.at(Prayer.Isha))
    }

    @Test
    fun chosenLooksStayAsChosen() {
        for (look in Look.entries - Look.Auto) {
            for (prayer in Prayer.entries) assertEquals(look, look.at(prayer))
        }
    }
}
