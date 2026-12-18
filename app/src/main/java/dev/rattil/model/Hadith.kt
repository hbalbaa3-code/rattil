package dev.rattil.model

/**
 * The few hadith Rattil quotes, about the Quran, its reading and the reader's effort. From Sahih
 * al-Bukhari and Sahih Muslim first (where both have it and the wording differs, al-Bukhari's);
 * after them, from the Sunan of al-Tirmidhi, Abu Dawud and Ibn Majah only when graded sahih or
 * hasan sahih, the [grade] and its grader cited with it (owner, 11 Dec 2026). Each with its
 * number, the wording checked against the collections (the printed editions: al-Bukhari, Dar
 * Tawq al-Najat after the Sultaniyya; Muslim, the Istanbul edition of 1334, numbered by Muhammad
 * Fuad Abd al-Baqi; al-Tirmidhi, Shakir's edition; Abu Dawud, Muhyi al-Din Abd al-Hamid's; Ibn
 * Majah, Abd al-Baqi's). Hadith are typed text; the Quran never is (see ui/QuranLines).
 * Their texts are string resources (ui/Hadith.kt): Arabic in values-ar, English in values,
 * shown as the scholars cite them: «عن {narrator} عن النبي صلى الله عليه وسلم قال: «…» رواه {book} ({number})».
 * HadithTest checks the strings against [book], [number], [narrator] and [grade].
 * One hadith to a moment, and none on the reading page.
 */
enum class Hadith(
    val book: Book,
    val number: Int,
    val narrator: Narrator,
    val dialogue: Boolean = false,
    /**
     * His ﷺ words at the end of a story the companion tells: the chain reads «قال: قال رسول الله
     * صلى الله عليه وسلم:», as a [dialogue]'s does, and only his words are given, in quotation marks.
     */
    val excerpt: Boolean = false,
    /** Hadith qudsi: the Prophet ﷺ narrating from his Lord, «فيما يروي عن ربه عز وجل». */
    val qudsi: Boolean = false,
    /** For a hadith outside the two Sahihs: how al-Albani graded it, cited after the number. */
    val grade: Grade? = null,
) {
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
    Raised(Book.Muslim, 817, Narrator.Umar),

    /**
     * إِنَّمَا الْأَعْمَالُ بِالنِّيَّةِ … فَمَنْ كَانَتْ هِجْرَتُهُ إِلَى اللَّهِ وَرَسُولِهِ … — al-Bukhari 6689, in full: al-Bukhari 1
     * leaves out «إلى الله ورسوله» (owner, 11 Dec 2026). The sealed letter, under the reader's intention.
     */
    Intention(Book.Bukhari, 6689, Narrator.Umar),

    /** خُذُوا مِنَ الْعَمَلِ مَا تُطِيقُونَ … — al-Bukhari 1970. The plan screen under Ramadan, where 5054 is not shown. */
    Bearable(Book.Bukhari, 1970, Narrator.Aisha),

    /** إِنَّ الدِّينَ يُسْرٌ … — al-Bukhari 39. Home's notice of a few missed days. */
    Ease(Book.Bukhari, 39, Narrator.AbuHurayra),

    /** إِذَا مَرِضَ الْعَبْدُ أَوْ سَافَرَ … — al-Bukhari 2996. Home's card while the Khatma is paused. */
    Excused(Book.Bukhari, 2996, Narrator.AbuMusa),

    /** فَمَنْ هَمَّ بِحَسَنَةٍ … — al-Bukhari 6491 (its good deeds only). The card after a single page. */
    Intended(Book.Bukhari, 6491, Narrator.IbnAbbas, qudsi = true),

    /** أَنَا عِنْدَ ظَنِّ عَبْدِي بِي … — al-Bukhari 7405. Home's welcome back after a long gap. */
    Near(Book.Bukhari, 7405, Narrator.AbuHurayra),

    /** مَنْ قَرَأَ حَرْفًا مِنْ كِتَابِ اللَّهِ … — al-Tirmidhi 2910, sahih (al-Albani). Reminders. */
    Letters(Book.Tirmidhi, 2910, Narrator.IbnMasud, grade = Grade.Sahih),

    /** «إِنَّ لِلَّهِ أَهْلِينَ مِنَ النَّاسِ» … — Ibn Majah 215, sahih (al-Albani). The sealed letter of a reader who wrote no intention. */
    People(Book.IbnMajah, 215, Narrator.Anas, dialogue = true, grade = Grade.Sahih),

    /** يُقَالُ لِصَاحِبِ الْقُرْآنِ: اقْرَأْ، وَارْتَقِ، وَرَتِّلْ … — Abu Dawud 1464, hasan sahih (al-Albani). Settings, at the top (owner, 14 Dec 2026). */
    Ascend(Book.AbuDawud, 1464, Narrator.AbdullahIbnAmr, grade = Grade.HasanSahih),

    /**
     * مَنْ دَلَّ عَلَى خَيْرٍ فَلَهُ مِثْلُ أَجْرِ فَاعِلِهِ — Muslim 1893, the Prophet's ﷺ words that close
     * the story of the man who asked for a mount. The invitation to send Rattil to someone (owner,
     * 18 Dec 2026: Muslim's, al-Bukhari not having it), on Home and in Settings.
     */
    Guide(Book.Muslim, 1893, Narrator.AbuMasud, excerpt = true);

    enum class Book(val arabic: String, val english: String) {
        Bukhari("البخاري", "al-Bukhari"),
        Muslim("مسلم", "Muslim"),
        Tirmidhi("الترمذي", "al-Tirmidhi"),
        AbuDawud("أبو داود", "Abu Dawud"),
        IbnMajah("ابن ماجه", "Ibn Majah"),
    }

    /** Al-Albani's grading, cited after the number: «رواه الترمذي (٢٩١٠)، وصححه الألباني». */
    enum class Grade(val arabic: String, val english: String) {
        Sahih("وصححه الألباني", "graded sahih by al-Albani"),
        HasanSahih("وقال الألباني: حسن صحيح", "graded hasan sahih by al-Albani"),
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
        AbuHurayra("أبي هريرة", "Abu Hurayra", "رضي الله عنه"),
        IbnAbbas("عبد الله بن عباس", "Abdullah ibn Abbas", "رضي الله عنهما"),
        IbnMasud("عبد الله بن مسعود", "Abdullah ibn Mas'ud", "رضي الله عنه"),
        Anas("أنس بن مالك", "Anas ibn Malik", "رضي الله عنه"),
        AbuMasud("أبي مسعود الأنصاري", "Abu Mas’ud al-Ansari", "رضي الله عنه"),
    }

    companion object {
        /** Under reminders, taking turns through the day and from day to day. */
        val rotation = listOf(Learn, Intercessor, Keep, Citron, Consistency, Tethered, Raised, Letters)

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
