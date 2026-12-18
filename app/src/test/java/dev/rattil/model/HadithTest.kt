package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HadithTest {
    @Test
    fun aReaderWhoIsBehindHearsOfTheMorningThenOfTheTwoRewards() {
        assertEquals(Hadith.Missed, Hadith.forReminder(20_000, Prayer.Fajr, behind = true))
        for (prayer in Prayer.entries - Prayer.Fajr) assertEquals(Hadith.TwoRewards, Hadith.forReminder(20_000, prayer, behind = true))
    }

    @Test
    fun otherwiseTheOthersTakeTurns() {
        val seen = (20_000L..20_006L).flatMap { day -> Prayer.entries.map { Hadith.forReminder(day, it, behind = false) } }
        assertEquals(Hadith.rotation.toSet(), seen.toSet())
        assertTrue(Hadith.Missed !in seen && Hadith.TwoRewards !in seen && Hadith.Pace !in seen && Hadith.TwoOnly !in seen)
        // Never the same one twice in a row through the day.
        assertTrue(seen.zipWithNext().none { (a, b) -> a == b })
    }

    private val res = listOf("src/main/res", "app/src/main/res").map(::File).first { it.exists() }

    private fun strings(folder: String): Map<String, String> =
        Regex("""<string name="([^"]+)">(.*?)</string>""").findAll(File(res, "$folder/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2].replace("\\'", "'") }

    private val Hadith.key get() = name.replace(Regex("(?<=.)([A-Z])"), "_$1").lowercase()

    private fun arabicDigits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")

    @Test
    fun theHonourFitsTheCompanion() {
        assertEquals("رضي الله عنها", Hadith.Narrator.Aisha.honour)
        // Sons of companions: «رضي الله عنهما».
        assertEquals("رضي الله عنهما", Hadith.Narrator.IbnUmar.honour)
        assertEquals("رضي الله عنهما", Hadith.Narrator.AbdullahIbnAmr.honour)
        assertEquals("رضي الله عنهما", Hadith.Narrator.IbnAbbas.honour)
    }

    @Test
    fun theTwoSahihsNeedNoGradeAndTheSunanAlwaysCarryOne() {
        for (h in Hadith.entries) {
            val sahih = h.book == Hadith.Book.Bukhari || h.book == Hadith.Book.Muslim
            assertEquals(h.name, sahih, h.grade == null)
        }
    }

    @Test
    fun eachIsCitedWithItsNarratorBookAndNumber() {
        val ar = strings("values-ar")
        val en = strings("values")
        for (h in Hadith.entries) {
            val k = "hadith_${h.key}"
            val chain = when {
                h.dialogue || h.excerpt -> "عن ${h.narrator.arabic} ${h.narrator.honour} قال: قال رسول الله صلى الله عليه وسلم:"
                // A hadith qudsi: the Prophet ﷺ narrating from his Lord.
                h.qudsi -> "عن ${h.narrator.arabic} ${h.narrator.honour}، عن النبي صلى الله عليه وسلم فيما يروي عن ربه عز وجل قال:"
                else -> "عن ${h.narrator.arabic} ${h.narrator.honour}، عن النبي صلى الله عليه وسلم قال:"
            }
            assertEquals("$k (ar)", chain, ar["${k}_chain"])
            // A dialogue carries its own quotation marks around the Prophet's ﷺ words.
            assertEquals("$k (ar)", h.dialogue, ar[k]!!.startsWith("«"))
            // Outside the two Sahihs, the grade and its grader follow the number.
            val gradeAr = h.grade?.let { "، ${it.arabic}" } ?: ""
            val gradeEn = h.grade?.let { ", ${it.english}" } ?: ""
            assertEquals("$k (ar)", "رواه ${h.book.arabic} (${arabicDigits(h.number)})$gradeAr", ar["${k}_source"])
            assertTrue("$k (en)", en["${k}_chain"]!!.startsWith(h.narrator.english + " ("))
            assertEquals("$k (en)", "Reported by ${h.book.english} (${h.number})$gradeEn", en["${k}_source"])
        }
    }

    /**
     * Each matn as the books print it (al-Bukhari, Dar Tawq al-Najat; Muslim, the Istanbul
     * edition, Abd al-Baqi's numbers; al-Tirmidhi, Shakir's edition; Abu Dawud, Muhyi al-Din Abd
     * al-Hamid's; Ibn Majah, Abd al-Baqi's), copied from the OpenITI text of those editions. The
     * app's voweled words, without their vowels, must be found in it letter for letter.
     */
    private val books = mapOf(
        Hadith.Learn to "خيركم من تعلم القرآن وعلمه",
        Hadith.Intercessor to "اقرؤوا القرآن فإنه يأتي يوم القيامة شفيعا لأصحابه ، اقرؤوا الزهراوين البقرة ، وسورة آل عمران",
        Hadith.TwoRewards to "مثل الذي يقرأ القرآن، وهو حافظ له مع السفرة الكرام البررة، ومثل الذي يقرأ، وهو يتعاهده، وهو عليه شديد فله أجران",
        Hadith.Consistency to "سددوا وقاربوا، واعلموا أن لن يدخل أحدكم عمله الجنة، وأن أحب الأعمال إلى الله أدومها وإن قل",
        Hadith.Missed to "من نام عن حزبه ، أو عن شيء منه ، فقرأه فيما بين صلاة الفجر ، وصلاة الظهر ، كتب له كأنما قرأه من الليل",
        Hadith.Pace to "«اقرإ القرآن في شهر» قلت: إني أجد قوة حتى قال: «فاقرأه في سبع ولا تزد على ذلك»",
        Hadith.Keep to "تعاهدوا القرآن، فوالذي نفسي بيده لهو أشد تفصيا من الإبل في عقلها",
        Hadith.Tethered to "إنما مثل صاحب القرآن، كمثل صاحب الإبل المعقلة، إن عاهد عليها أمسكها، وإن أطلقها ذهبت",
        Hadith.Citron to "مثل الذي يقرأ القرآن: كالأترجة طعمها طيب، وريحها طيب، والذي لا يقرأ القرآن: كالتمرة طعمها طيب ولا ريح لها، ومثل الفاجر الذي يقرأ القرآن",
        Hadith.TwoOnly to "لا حسد إلا على اثنتين: رجل آتاه الله الكتاب، وقام به آناء الليل، ورجل أعطاه الله مالا، فهو يتصدق به آناء الليل والنهار",
        Hadith.Raised to "إن الله يرفع بهذا الكتاب أقواما ، ويضع به آخرين",
        Hadith.Intention to "إنما الأعمال بالنية، وإنما لامرئ ما نوى، فمن كانت هجرته إلى الله ورسوله، فهجرته إلى الله ورسوله، ومن كانت هجرته إلى دنيا يصيبها أو امرأة يتزوجها، فهجرته إلى ما هاجر إليه",
        Hadith.Bearable to "خذوا من العمل ما تطيقون، فإن الله لا يمل حتى تملوا",
        Hadith.Ease to "إن الدين يسر، ولن يشاد الدين أحد إلا غلبه، فسددوا وقاربوا، وأبشروا، واستعينوا بالغدوة والروحة وشيء من الدلجة",
        Hadith.Excused to "إذا مرض العبد، أو سافر، كتب له مثل ما كان يعمل مقيما صحيحا",
        Hadith.Intended to "إن الله كتب الحسنات والسيئات ثم بين ذلك، فمن هم بحسنة فلم يعملها كتبها الله له عنده حسنة كاملة، فإن هو هم بها فعملها كتبها الله له عنده عشر حسنات إلى سبع مائة ضعف إلى أضعاف كثيرة، ومن هم بسيئة",
        Hadith.Near to "يقول الله تعالى: أنا عند ظن عبدي بي، وأنا معه إذا ذكرني، فإن ذكرني في نفسه ذكرته في نفسي، وإن ذكرني في ملإ ذكرته في ملإ خير منهم، وإن تقرب إلي بشبر تقربت إليه ذراعا، وإن تقرب إلي ذراعا تقربت إليه باعا، وإن أتاني يمشي أتيته هرولة",
        Hadith.Letters to "من قرأ حرفا من كتاب الله فله به حسنة، والحسنة بعشر أمثالها، لا أقول الم حرف، ولكن ألف حرف ولام حرف وميم حرف",
        Hadith.People to "«إن لله أهلين من الناس» قالوا: يا رسول الله، من هم؟ قال: «هم أهل القرآن، أهل الله وخاصته»",
        Hadith.Ascend to "يقال لصاحب القرآن: اقرأ، وارتق، ورتل كما كنت ترتل في الدنيا، فإن منزلك عند آخر آية تقرؤها",
        Hadith.Guide to "فقال رسول الله صلى الله عليه وسلم: «من دل على خير فله مثل أجر فاعله»",
    )

    /** Letters only: no vowels or marks, no punctuation, one spelling of the hamza's seat. */
    private fun letters(text: String) = QuranSearch.plain(text.replace(Regex("[«»،؛:,.…\"!؟]"), " "))

    @Test
    fun everyMatnIsWordForWordAsInTheBooks() {
        val ar = strings("values-ar")
        assertEquals(Hadith.entries.toSet(), books.keys)
        for ((h, book) in books) {
            val app = letters(ar.getValue("hadith_${h.key}"))
            assertTrue("${h.name}: «$app» is not in the book's «${letters(book)}»", app.isNotEmpty() && letters(book).contains(app))
        }
    }
}
