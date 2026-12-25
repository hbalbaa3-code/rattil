package dev.rattil.model

/**
 * Where the reader stopped (owner, 25 Dec 2026; build 220): one ribbon only. Set by hand on an
 * ayah, from the sheet that opens when an ayah is held («توقفتُ هنا»), or put on the page by itself
 * when the reader is left partway through a sitting ([page] alone: the app cannot know the ayah).
 * The reader opens on it when going on, an ayah's ribbon lit softly under its words. It clears once
 * it is read past, and it never counts as reading: setting or moving it reads nothing, and the
 * page a hand ribbon is on is not counted on the way out (it was left unfinished). Pure, for tests
 * (RibbonTest); kept in the "session" preferences, not in the saved state or backups.
 */
data class Ribbon(val page: Int, val surah: Int = 0, val ayah: Int = 0) {
    /** Set by hand on an ayah; else put on the page by itself. */
    val byHand: Boolean get() = surah > 0 && ayah > 0

    /** Whether this is the hand ribbon on ayah [surah]:[ayah]. */
    fun on(surah: Int, ayah: Int): Boolean = byHand && this.surah == surah && this.ayah == ayah

    fun encode(): String = "$page:$surah:$ayah"

    companion object {
        /** A stored ribbon, or null for nothing or anything that does not read as one. */
        fun decode(text: String?): Ribbon? {
            val parts = text?.split(':') ?: return null
            if (parts.size != 3) return null
            val (page, surah, ayah) = parts.map { it.toIntOrNull() ?: return null }
            if (page !in 1..TOTAL_PAGES || surah !in 0..114 || ayah < 0 || (surah == 0) != (ayah == 0)) return null
            return Ribbon(page, surah, ayah)
        }

        /**
         * «توقفتُ هنا» on ayah [surah]:[ayah], which begins on [page]: the ribbon moves there,
         * whatever it was; on the ayah that already has it, it is taken off.
         */
        fun toggle(current: Ribbon?, page: Int, surah: Int, ayah: Int): Ribbon? =
            if (current?.on(surah, ayah) == true) null else Ribbon(page, surah, ayah)

        /**
         * The reader settled on [to] after [from] ([leaves] pages a view); [read]: the turn
         * counted as reading (Pace.turnCounts). A forward turn read off the ribbon's page reads
         * past it, and it clears; a quick flick past it, or a turn back, leaves it.
         */
        fun afterTurn(current: Ribbon?, from: Int, to: Int, leaves: Int, read: Boolean): Ribbon? {
            if (current == null || !read || to != from + leaves) return current
            return if (current.page in from until to) null else current
        }

        /**
         * Partway through a sitting on [page]: the page is in today's portion, in a sitting begun
         * and not yet finished (with no sittings, the day's portion begun and not finished).
         * [portion] and [sittings] are as they stand once the page left on is counted, if it is.
         */
        fun midSitting(portion: DayPortion?, sittings: List<Sitting>?, page: Int): Boolean {
            if (portion == null || portion.waiting || portion.done) return false
            if (page !in portion.firstPage..portion.lastPage) return false
            if (sittings.isNullOrEmpty()) return portion.read > 0
            return sittings.any { page in it.firstPage..it.lastPage && it.read > 0 && !it.done }
        }

        /**
         * The reader is left on [page]: a hand ribbon stays where it was set; with none, the page
         * is marked when it was left partway through a sitting ([mid]), and any older mark goes.
         */
        fun onLeave(current: Ribbon?, page: Int, mid: Boolean): Ribbon? = when {
            current?.byHand == true -> current
            mid -> Ribbon(page)
            else -> null
        }

        /** Whether leaving the reader on [page] must not count it: a hand ribbon is on it. */
        fun keepsUnread(current: Ribbon?, page: Int): Boolean = current?.byHand == true && current.page == page

        /**
         * The reader is opened at [page] to go on: from Home's card or its "where you stopped" row,
         * a widget, a reminder or the launcher ([page] is the Khatma's next page, [nextPage], or
         * the last place, [lastPage]). With a ribbon it opens there instead; null: as asked.
         */
        fun opening(current: Ribbon?, page: Int, nextPage: Int?, lastPage: Int): Ribbon? {
            if (current == null || (page != nextPage && page != lastPage)) return null
            // A page's own mark is where a sitting was left: at or just behind the Khatma's place.
            // One the place has since moved away from (a new plan, a restored copy) is no guide.
            if (!current.byHand && (nextPage == null || current.page > nextPage || nextPage - current.page > AUTO_REACH)) return null
            return current
        }

        /** How far behind the Khatma's next page a page's own mark may still be gone back to: a sitting's length and more. */
        const val AUTO_REACH = 30
    }
}
