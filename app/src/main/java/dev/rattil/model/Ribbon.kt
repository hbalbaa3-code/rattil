package dev.rattil.model

/**
 * Where the reader stopped (owner, 31 Dec 2026; build 225): one ribbon only. Set by hand on an
 * ayah, from the sheet that opens when an ayah is held («توقفتُ هنا»), or put on the page by itself
 * when the reader is left partway through a sitting ([page] alone: the app cannot know the ayah).
 * Going on opens on it, and Home, the widgets and the reminders name its page. It clears once it is
 * read past, or the Khatma's place moves. It never counts as reading: nothing here touches the
 * Khatma. Pure (RibbonTest); kept in the "session" preferences (data/RibbonNote.kt), never in the
 * saved state or a backup.
 */
data class Ribbon(val page: Int, val surah: Int = 0, val ayah: Int = 0) {
    /** Set by hand on an ayah; else put on the page by itself. */
    val byHand: Boolean get() = surah > 0 && ayah > 0

    /** Whether this is the hand ribbon on ayah [surah]:[ayah]. */
    fun on(surah: Int, ayah: Int): Boolean = byHand && this.surah == surah && this.ayah == ayah

    /** The surah to name with its page, going on in [khatma]; null: the page's own. */
    fun surahIn(khatma: Khatma?): Int? = when {
        byHand -> surah
        khatma?.resumePage == page -> khatma.resumeSurah
        else -> null
    }

    fun encode(): String = "$page:$surah:$ayah"

    companion object {
        /** A stored ribbon, or null for nothing or anything that does not read as one. */
        fun decode(text: String?): Ribbon? {
            val parts = text?.split(':') ?: return null
            if (parts.size != 3) return null
            val (page, surah, ayah) = parts.map { it.toIntOrNull() ?: return null }
            if (page !in 1..TOTAL_PAGES || surah !in 0..114 || ayah !in 0..286 || (surah == 0) != (ayah == 0)) return null
            return Ribbon(page, surah, ayah)
        }

        /**
         * «توقفتُ هنا» on ayah [surah]:[ayah], on [page]: the ribbon goes there, wherever it was;
         * on the ayah that already has it, it is taken off.
         */
        fun toggle(current: Ribbon?, page: Int, surah: Int, ayah: Int): Ribbon? =
            if (current?.on(surah, ayah) == true) null else Ribbon(page, surah, ayah)

        /**
         * The reader settled on [to] after [from] ([leaves] pages a view); [read]: the turn counted
         * as reading (Pace.turnCounts). Read on from the ribbon's page, or from the page right
         * after it, it has been read past and clears. A quick flick, a turn back or a jump leaves it.
         */
        fun afterTurn(current: Ribbon?, from: Int, to: Int, leaves: Int, read: Boolean): Ribbon? {
            if (current == null || !read || to != from + leaves) return current
            return if (current.page in from - 1 until to) null else current
        }

        /**
         * Partway through a sitting on [page]: one begun and not finished holds it (with no
         * sittings, the day's portion), and reading has reached it: a page only flicked ahead to is
         * no place to go on from. [portion] and [sittings] as they stand once the page left on is
         * counted, if it is.
         */
        fun midSitting(portion: DayPortion?, sittings: List<Sitting>?, page: Int): Boolean {
            if (portion == null || portion.waiting || portion.done) return false
            if (page !in portion.firstPage..portion.lastPage || page > portion.firstPage + portion.read) return false
            if (sittings.isNullOrEmpty()) return portion.read > 0
            return sittings.any { page in it.firstPage..it.lastPage && it.read > 0 && !it.done }
        }

        /** The sitting (or the day's portion) that [page] belongs to is read to its end. */
        private fun finished(portion: DayPortion?, sittings: List<Sitting>?, page: Int): Boolean {
            if (portion == null || portion.done) return true
            val holding = sittings.orEmpty().filter { page in it.firstPage..it.lastPage }
            return holding.isNotEmpty() && holding.all { it.done }
        }

        /**
         * The reader is left on [page]. A hand ribbon stays where it was set. Else the page is
         * marked when it was left partway through a sitting; a mark already there goes only once
         * its sitting is finished. [looking]: a search result opened just to look at marks nothing.
         */
        fun onLeave(current: Ribbon?, portion: DayPortion?, sittings: List<Sitting>?, page: Int, looking: Boolean = false): Ribbon? = when {
            current?.byHand == true -> current
            !looking && midSitting(portion, sittings, page) -> Ribbon(page)
            else -> current?.takeUnless { finished(portion, sittings, it.page) }
        }

        /**
         * The ribbon that going on opens on, if any. A hand ribbon is the reader's own word: it
         * leads wherever it is. A page marked by itself leads only from at or just behind the
         * Khatma's place: one the place has moved away from is no guide.
         */
        fun leading(current: Ribbon?, khatma: Khatma?): Ribbon? = when {
            current == null -> null
            current.byHand -> current
            khatma != null && khatma.nextPage - current.page in 0..AUTO_REACH -> current
            else -> null
        }

        /** How far behind the Khatma's next page a page's own mark is still gone back to: a sitting's length and more. */
        const val AUTO_REACH = 30
    }
}
