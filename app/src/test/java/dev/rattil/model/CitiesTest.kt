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

    @Test
    fun theDayIsCountedOnTheChosenCitysClock() {
        val cairo = java.time.ZoneId.of("Africa/Cairo")
        // 00:30 in Cairo on 1 Dec 2026 is still 22:30 on 30 Nov in London.
        val at = java.time.ZonedDateTime.of(2026, 12, 1, 0, 30, 0, 0, cairo).toInstant()
        val nov30 = java.time.LocalDate.of(2026, 11, 30).toEpochDay()
        assertEquals(nov30, Cities.dayOf("london", at, cairo))
        assertEquals(nov30 + 1, Cities.dayOf(null, at, cairo))
        assertEquals(nov30 + 1, Cities.dayOf("no-such-city", at, cairo))
    }

    @Test
    fun citiesAreFoundByAnyWordOfTheirName() {
        assertEquals(listOf("alexandria"), Cities.matching("alex").map { it.id })
        assertEquals(listOf("alexandria"), Cities.matching("الاسكندرية").map { it.id })
        assertEquals(listOf("alexandria"), Cities.matching("اسكندر").map { it.id })
        assertEquals("makkah", Cities.matching("مكه").first().id)
        assertEquals("port-said", Cities.matching("said").first().id)
        assertEquals(Cities.all.size, Cities.matching("  ").size)
        assertEquals(0, Cities.matching("zzz").size)
    }
}
