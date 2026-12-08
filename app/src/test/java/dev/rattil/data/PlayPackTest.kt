package dev.rattil.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** What Play's error codes mean for the reader (PlayPack.resultFor). */
class PlayPackTest {

    private fun of(code: Int) = PlayPack.resultFor(code)

    @Test
    fun aConnectionProblemIsToldAndTriedAgain() {
        for (code in listOf(-6, -12, -4, -100)) {
            assertEquals("code $code", PlayPack.Result.Failed(MushafData.Reason.Network), of(code))
        }
    }

    @Test
    fun aFullPhoneIsToldAsStorage() {
        assertEquals(PlayPack.Result.Failed(MushafData.Reason.Storage), of(-10))
    }

    @Test
    fun aPackThatIsNotPlaysToGiveHandsTheDownloadToRattil() {
        // App or pack unavailable, bad request, no API, access denied, not owned, no Play Store,
        // confirmation not needed, an unrecognised install: a GitHub install or a phone without Play.
        for (code in listOf(-1, -2, -3, -5, -7, -11, -13, -14, -15)) {
            assertEquals("code $code", PlayPack.Result.Unavailable, of(code))
        }
    }
}
