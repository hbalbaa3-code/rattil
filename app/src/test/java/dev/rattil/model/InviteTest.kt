package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InviteTest {
    @Test
    fun nothingShowsUntilAKhatmaIsSealed() {
        // A reader who had sealed Khatmas before this build starts here too: no card at the update.
        val before: Invite? = null
        assertFalse(before?.showing ?: false)
        assertEquals(Invite.Due, Invite.sealed(before))
        assertTrue(Invite.sealed(before).showing)
    }

    @Test
    fun notNowWaitsForTheNextSealThenGoesForGood() {
        val once = Invite.putOff(Invite.sealed(null))
        assertEquals(Invite.PutOff, once)
        assertFalse(once!!.showing)
        val again = Invite.sealed(once)
        assertEquals(Invite.DueAgain, again)
        assertTrue(again.showing)
        val twice = Invite.putOff(again)
        assertEquals(Invite.Done, twice)
        // At most twice in all: later seals never bring it back.
        assertEquals(Invite.Done, Invite.sealed(twice))
        assertFalse(Invite.sealed(twice).showing)
    }

    @Test
    fun eitherButtonEndsItForGood() {
        for (shown in listOf(Invite.Due, Invite.DueAgain)) {
            val done = Invite.answered(shown)
            assertEquals(Invite.Done, done)
            assertEquals(Invite.Done, Invite.sealed(done))
        }
    }

    @Test
    fun sealingAgainWhileItIsShowingChangesNothing() {
        assertEquals(Invite.Due, Invite.sealed(Invite.Due))
        assertEquals(Invite.DueAgain, Invite.sealed(Invite.DueAgain))
        assertNull(Invite.putOff(null))
    }
}
