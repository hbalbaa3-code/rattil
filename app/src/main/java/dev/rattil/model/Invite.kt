package dev.rattil.model

/**
 * The invitation to send Rattil to someone the reader loves, and to write a few words about it
 * on Google Play (owner, 18 Dec 2026: "it doesn't look like begging and isn't intrusive"). A
 * quiet card on Home after a sealed Khatma, under «مَنْ دَلَّ عَلَى خَيْرٍ فَلَهُ مِثْلُ أَجْرِ
 * فَاعِلِهِ» (Muslim 1893), and always in Settings («لمن تحبّ»).
 *
 * Shown on Home at most twice in all: after the next Khatma sealed (for a reader who had sealed
 * some before this build, the next one, never at the update itself), and if put off with "Not
 * now", once more after the Khatma sealed after that. Either of its buttons ends it for good.
 * Never on the seal itself, in the reader, or as a notification. Saved as [AppState.invite]
 * (null: no Khatma sealed since it came). Pure (InviteTest).
 */
enum class Invite {
    /** A Khatma was sealed: the card is on Home. */
    Due,

    /** Put off once with "Not now": it waits for the next Khatma sealed. */
    PutOff,

    /** The Khatma after that was sealed: shown this last time. */
    DueAgain,

    /** Answered, or put off twice: never shown again. */
    Done;

    /** Whether Home shows the card. */
    val showing: Boolean get() = this == Due || this == DueAgain

    companion object {
        /** A Khatma has just been sealed. */
        fun sealed(invite: Invite?): Invite = when (invite) {
            null -> Due
            PutOff -> DueAgain
            else -> invite
        }

        /** "Not now": once more after the next seal, the second time never again. */
        fun putOff(invite: Invite?): Invite? = when (invite) {
            Due -> PutOff
            DueAgain -> Done
            else -> invite
        }

        /** Either button, sending it or writing about it: done with for good. */
        fun answered(@Suppress("UNUSED_PARAMETER") invite: Invite?): Invite = Done
    }
}
