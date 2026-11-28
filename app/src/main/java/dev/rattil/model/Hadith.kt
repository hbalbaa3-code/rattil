package dev.rattil.model

/**
 * The few hadith Rattil quotes, about the Quran and its reading. Only from Sahih al-Bukhari and
 * Sahih Muslim (owner's rule; where both have it and the wording differs, al-Bukhari's), each with its number, the wording checked against the collections
 * (the printed editions: al-Bukhari, Dar Tawq al-Najat after the Sultaniyya; Muslim, the Istanbul
 * edition of 1334, numbered by Muhammad Fuad Abd al-Baqi). Hadith are typed text; the Quran never is (see ui/QuranLines).
 * Their texts are string resources (ui/Hadith.kt): Arabic in values-ar, English in values,
 * shown as the scholars cite them: «عن {narrator} عن النبي صلى الله عليه وسلم قال: «…» رواه {book} ({number})».
 * HadithTest checks the strings against [book], [number] and [narrator].
 */
enum class Hadith(val book: Book, val number: Int, val narrator: Narrator, val dialogue: Boolean = false) {
    /** خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ — al-Bukhari 5027. Reminders. */
    Learn(Book.Bukhari, 5027, Narrator.Uthman),

    /** اقْرَؤُوا الْقُرْآنَ؛ فَإِنَّهُ يَأْتِي يَوْمَ الْقِيَامَةِ شَفِيعًا لِأَصْحَابِهِ — Muslim 804 (its first sentence). Reminders. */
    Intercessor(Book.Muslim, 804, Narrator.AbuUmamah),

    /** مَثَلُ الَّذِي يَقْرَأُ الْقُرْآنَ وَهُوَ حَافِظٌ لَهُ … فَلَهُ أَجْرَانِ — al-Bukhari 4937 (Muslim 798). A reader who is behind. */
    TwoRewards(Book.Bukhari, 4937, Narrator.Aisha),

    /** سَدِّدُوا وَقَارِبُوا … وَأَنَّ أَحَبَّ الْأَعْمَالِ إِلَى اللَّهِ أَدْوَمُهَا وَإِنْ قَلَّ — al-Bukhari 6464 (Muslim 782). The streak card, reminders. */
    Consistency(Book.Bukhari, 6464, Narrator.Aisha),

    /** مَنْ نَامَ عَنْ حِزْبِهِ … كُتِبَ لَهُ كَأَنَّمَا قَرَأَهُ مِنَ اللَّيْلِ — Muslim 747. The morning reminder of a reader who is behind. */
    Missed(Book.Muslim, 747, Narrator.Umar),

    /** «اقْرَإِ الْقُرْآنَ فِي شَهْرٍ» … «فَاقْرَأْهُ فِي سَبْعٍ وَلَا تَزِدْ عَلَى ذَلِكَ» — al-Bukhari 5054. The plan screen (not Ramadan). */
    Pace(Book.Bukhari, 5054, Narrator.AbdullahIbnAmr, dialogue = true),

    /** تَعَاهَدُوا الْقُرْآنَ … أَشَدُّ تَفَصِّيًا مِنَ الْإِبِلِ فِي عُقُلِهَا — al-Bukhari 5033 (Muslim 791). Reminders. */
    Keep(Book.Bukhari, 5033, Narrator.AbuMusa),

    /** إِنَّمَا مَثَلُ صَاحِبِ الْقُرْآنِ كَمَثَلِ صَاحِبِ الْإِبِلِ الْمُعَقَّلَةِ … — al-Bukhari 5031. Reminders. */
    Tethered(Book.Bukhari, 5031, Narrator.IbnUmar),

    /** مَثَلُ الَّذِي يَقْرَأُ الْقُرْآنَ كَالْأُتْرُجَّةِ … — al-Bukhari 5020 (its first two likenesses). Reminders. */
    Citron(Book.Bukhari, 5020, Narrator.AbuMusa),

    /** لَا حَسَدَ إِلَّا عَلَى اثْنَتَيْنِ … — al-Bukhari 5025. The record of sealed Khatmas. */
    TwoOnly(Book.Bukhari, 5025, Narrator.IbnUmar),

    /** إِنَّ اللَّهَ يَرْفَعُ بِهَذَا الْكِتَابِ أَقْوَامًا، وَيَضَعُ بِهِ آخَرِينَ — Muslim 817. Reminders. */
    Raised(Book.Muslim, 817, Narrator.Umar);

    enum class Book(val arabic: String, val english: String) {
        Bukhari("البخاري", "al-Bukhari"),
        Muslim("مسلم", "Muslim"),
    }

    /**
     * The companion who narrated it from the Prophet ﷺ, as named in the chain (after «عن»), and
     * the prayer said for them: «عنه», «عنها», or «عنهما» for a companion whose father was one too.
     */
    enum class Narrator(val arabic: String, val english: String, val honour: String) {
        Uthman("عثمان بن عفان", "Uthman ibn Affan", "رضي الله عنه"),
        AbuUmamah("أبي أمامة الباهلي", "Abu Umamah al-Bahili", "رضي الله عنه"),
        Aisha("عائشة", "Aisha", "رضي الله عنها"),
        Umar("عمر بن الخطاب", "Umar ibn al-Khattab", "رضي الله عنه"),
        AbuMusa("أبي موسى الأشعري", "Abu Musa al-Ash'ari", "رضي الله عنه"),
        IbnUmar("عبد الله بن عمر", "Abdullah ibn Umar", "رضي الله عنهما"),
        AbdullahIbnAmr("عبد الله بن عمرو", "Abdullah ibn Amr", "رضي الله عنهما"),
    }

    companion object {
        /** Under reminders, taking turns through the day and from day to day. */
        val rotation = listOf(Learn, Intercessor, Keep, Citron, Consistency, Tethered, Raised)

        /**
         * The hadith under a reminder. A reader who has fallen behind, or is catching up on missed
         * days, hears in the morning (the Fajr sitting, before Dhuhr) that a portion read then is
         * written as if read in the night, and otherwise of the two rewards for whoever finds
         * reading hard; anyone else gets the rotation.
         */
        fun forReminder(day: Long, prayer: Prayer, behind: Boolean): Hadith = when {
            behind && prayer == Prayer.Fajr -> Missed
            behind -> TwoRewards
            else -> rotation[((day * Prayer.entries.size + prayer.ordinal) % rotation.size).toInt()]
        }
    }
}
