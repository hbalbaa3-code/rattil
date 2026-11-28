package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CitiesTest {
    @Test
    fun defaultsFollowTheTimeZone() {
        assertEquals("cairo", Cities.defaultFor("Africa/Cairo").id)
        assertEquals("makkah", Cities.defaultFor("Asia/Riyadh").id)
        assertEquals("makkah", Cities.defaultFor("Not/AZone").id)
        assertEquals("cairo", Cities.defaultFor("Egypt").id)
    }

    @Test
    fun aChosenCityWins() {
        assertEquals("aswan", Cities.resolve("aswan", "Africa/Cairo").id)
        assertEquals("cairo", Cities.resolve("gone-city", "Africa/Cairo").id)
    }

    @Test
    fun idsAreUniqueAndCoordinatesSane() {
        assertEquals(Cities.all.size, Cities.all.map { it.id }.toSet().size)
        Cities.all.forEach {
            assert(it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0) { it.id }
        }
        Cities.all.forEach { java.time.ZoneId.of(it.zone) }
        val zones = Cities.all.filter { it.default }.map { it.zone }
        assertEquals("one default city per zone", zones.size, zones.toSet().size)
    }
}
