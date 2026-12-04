package dev.rattil

import androidx.compose.ui.test.onRoot
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.model.AppIcon
import dev.rattil.model.CompletedKhatma
import dev.rattil.ui.today
import dev.rattil.model.Look
import dev.rattil.ui.download.TAG_PANEL
import dev.rattil.ui.settings.label
import dev.rattil.widget.WidgetModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import java.io.File

/**
 * The test bot: walks through Rattil like a first-time user on a fresh install and saves a
 * screenshot at every step (CI pulls them from the device; see ci/ui-test.sh).
 */
@RunWith(AndroidJUnit4::class)
class JourneyTest {
    @get:Rule(order = 0)
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule(order = 1)
    val screenshotOnFailure = object : TestWatcher() {
        override fun failed(e: Throwable?, description: Description?) = shot("zz-failed")
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun firstLaunchToReading() {
        // 0. The introduction, once: the name written in, its verse and what Rattil is; then
        // the questions, as a new reader answers them; the Mushaf download starts at once.
        waitFor { has("intro-lang-en") }
        shot("00-intro-language")
        compose.onNodeWithTag("intro-next").performClick()
        // Its pauses are coroutine delays on the test's clock, which idling does not move.
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
        shot("00-intro")
        compose.onNodeWithTag("intro-next").performClick()
        waitFor { has("intro-name") }
        shot("00a-intro-name")
        compose.onNodeWithTag("intro-later").performClick()
        waitFor { shown(R.string.intro_where) }
        shot("00b-intro-where")
        compose.onNodeWithTag("intro-next").performClick()
        // A month: 604 pages over thirty days, 21 a day.
        waitFor { shown(R.string.intro_finish) }
        compose.onNodeWithTag("intro-finish-summary").assertTextContains(compose.activity.resources.getQuantityString(R.plurals.intro_pages_daily, 21, digits(21)), substring = true)
        shot("00c-intro-finish")
        compose.onNodeWithTag("intro-next").performClick()
        waitFor { has("intro-split") }
        // A month is a juz' a day: read in quarters unless pages are chosen (owner, 4 Dec 2026).
        compose.onNodeWithTag("split-quarters").performScrollTo().assertIsSelected()
        shot("00d-intro-day")
        // The journey goes on in pages, as its counts below are.
        compose.onNodeWithTag("split-pages").performScrollTo().performClick()
        compose.waitForIdle()
        shot("00d-intro-day-pages")
        compose.onNodeWithTag("intro-next").performClick()
        // «أنذكّرك؟»: the journey says not now (the tour says yes).
        waitFor { has("intro-remind") }
        shot("00d2-intro-remind")
        compose.onNodeWithTag("remind-later").performClick()
        waitFor { has("intro-letter") }
        compose.mainClock.advanceTimeBy(9_000)
        compose.waitForIdle()
        shot("00e-intro-letter")
        compose.onNodeWithTag("intro-begin").performClick()

        // 1. Home, the Khatma made, while the Mushaf comes down.
        waitFor { has(TAG_PANEL) || shown(R.string.continue_reading) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        shot("01-first-launch")
        val status = waitForMushaf()
        shot("03-mushaf-ready")
        assertTrue("the Mushaf download ended as $status", status == MushafData.Status.Ready)
        // All 604 pages as a phone draws them: no stroke or star at the edge of its layer.
        val cut = runBlocking {
            PageEdges.cut(compose.activity.application as RattilApp, File(instrumentation.targetContext.getExternalFilesDir(null), "shots"))
        }
        assertTrue("strokes cut at the page's edge (edges.txt): ${cut.take(8)}", cut.isEmpty())
        assertFalse(has(TAG_PANEL))
        // 21 pages a day over five sittings: the first sitting is 5 pages.
        compose.onNodeWithText(text(R.string.today_read, 0, 5), substring = true).performScrollTo().assertIsDisplayed()
        shot("05-khatma-started")
        // A slow reader (eight minutes a page): leaving a page counts it only after four
        // minutes on it (Pace.pagesStayed), so the counts below never hang on how fast the
        // emulator happens to be. Turns this quick are never learnt, so the pace stays.
        runBlocking {
            (compose.activity.application as RattilApp).container.store.update { it.copy(secondsPerPage = dev.rattil.model.Pace.MAX_SECONDS) }
        }

        // 4. Read: page 1, then the volume key, then a tap on the left edge.
        compose.onNodeWithText(text(R.string.continue_reading)).performClick()
        waitForPage(1)
        shot("06-page-1")
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(2)
        compose.onNodeWithTag("mushaf-page-2").performTouchInput { click(Offset(width * 0.1f, height / 2f)) }
        waitForPage(3)
        shot("07-page-3")
        // A tap in the middle brings the controls over the page; another hides them.
        tapMiddle(3)
        waitFor { has("reader-bar") }
        shot("07a-controls")
        tapMiddle(3)
        waitFor { !has("reader-bar") }
        // Two fingers enlarge the page; enlarged, its edge does not turn; a double tap gives it back.
        compose.onNodeWithTag("reader-page-3").performTouchInput {
            pinch(center - Offset(40f, 0f), center - Offset(260f, 0f), center + Offset(40f, 0f), center + Offset(260f, 0f), 400)
        }
        compose.waitForIdle()
        shot("07c-zoomed")
        compose.onNodeWithTag("reader-page-3").performTouchInput { click(Offset(width * 0.05f, height / 2f)) }
        compose.waitForIdle()
        Thread.sleep(600)
        assertTrue("an enlarged page turned", has("reader-page-3"))
        compose.onNodeWithTag("reader-page-3").performTouchInput { doubleClick(center) }
        compose.waitForIdle()
        // TalkBack: the page says which page it is, and turns by its actions, not by its edges.
        val spoken = compose.onNodeWithTag("mushaf-page-3").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        assertTrue("page 3 is not announced: $spoken", spoken != null && (spoken.contains("3") || spoken.contains("٣")))
        talkBack(3, R.string.a11y_previous_page)
        waitForPage(2)
        talkBack(2, R.string.a11y_next_page)
        waitForPage(3)
        // The night dimmer: down along the edge dims, up brings the light back.
        compose.onNodeWithTag("mushaf-page-3").performTouchInput {
            swipe(Offset(width * 0.95f, height * 0.25f), Offset(width * 0.95f, height * 0.6f), 500)
        }
        compose.waitForIdle()
        shot("07b-dimmed")
        compose.onNodeWithTag("mushaf-page-3").performTouchInput {
            swipe(Offset(width * 0.95f, height * 0.9f), Offset(width * 0.95f, height * 0.05f), 500)
        }
        compose.waitForIdle()

        // 5. Home button: the two pages turned past are counted.
        goHome(3)
        compose.onNodeWithText(text(R.string.today_read, 2, 5), substring = true).performScrollTo().assertIsDisplayed()
        shot("08-progress")

        // 6. Widgets: their pictures, then a tap opens the reader at the next page.
        val widget = runBlocking { WidgetModel.load(compose.activity) }
        assertEquals(3, widget.openPage)
        saveWidget("08a-widget", widget)
        compose.activity.startActivity(
            Intent(compose.activity, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_PAGE, 3)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        waitForPage(3)
        shot("08b-widget-tap")
        goHome(3)

        // 7. Every look, on the page where reading stopped.
        for (look in Look.entries) {
            chooseLook(look)
            // Home too where it differs most: E-Ink's drawn sky, and Auto's choice for now.
            if (look == Look.EInk || look == Look.Auto) shot("09-home-${look.name.lowercase()}")
            compose.onNodeWithText(text(R.string.mushaf)).performClick()
            waitForPage(3)
            shot("09-look-${look.ordinal}-${look.name.lowercase()}")
            // The controls in this look: the bar keeps one height whatever the look's name.
            barShot("09c-bar-en-${look.ordinal}-${look.name.lowercase()}", 3)
            goHome(3)
        }
        chooseLook(Look.Paper)

        // 8. The rest of the first sitting (pages 3 to 5): the star marks where it ends, and
        // turning past it closes the sitting with a card.
        compose.onNodeWithText(text(R.string.continue_reading)).performClick()
        waitForPage(3)
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(4)
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(5)
        waitFor { has("ends-here") }
        shot("09a-sitting-ends-here")
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(6)
        waitFor { has("closing-card") }
        shot("09b-sitting-done")
        compose.onNodeWithText(text(R.string.moment_continue)).performClick()
        waitFor { !has("closing-card") }
        goHome(6)

        // On its side (a tablet, an open foldable): the open Mushaf, two pages at once, the
        // odd page on the right. The edge of the spread turns both.
        turn(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        waitFor { shown(R.string.continue_reading) }
        compose.onNodeWithText(text(R.string.continue_reading)).performScrollTo().performClick()
        waitForPage(5)
        waitFor { has("mushaf-page-6") }
        shot("09e-open-mushaf")
        compose.onNodeWithTag("mushaf-page-6").performTouchInput { click(Offset(width * 0.05f, height / 2f)) }
        waitForPage(7)
        shot("09f-open-mushaf-turned")
        goHome(7)
        // Or one large page (Settings): the volume key reads down the page before it turns, and
        // coming back finds the place where reading stopped.
        runBlocking { (compose.activity.application as RattilApp).container.store.update { it.copy(settings = it.settings.copy(sideways = dev.rattil.model.Sideways.LargePage)) } }
        compose.onNodeWithText(text(R.string.continue_reading)).performScrollTo().performClick()
        waitForPage(7)
        waitFor { has("large-page-7") }
        shot("09f1-large-page")
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        compose.waitForIdle()
        assertTrue("the volume key turned instead of reading down", has("reader-page-7"))
        shot("09f2-large-page-down")
        goHome(7)
        compose.onNodeWithText(text(R.string.continue_reading)).performScrollTo().performClick()
        waitForPage(7)
        waitFor { has("stopped-here") }
        shot("09f3-large-page-back")
        goHome(7)
        runBlocking { (compose.activity.application as RattilApp).container.store.update { it.copy(settings = it.settings.copy(sideways = dev.rattil.model.Sideways.TwoPages)) } }
        turn(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        waitFor { shown(R.string.continue_reading) }

        // Settings: the app icon (a seal in five waxes; chosen here, applied on leaving),
        // then further down reminders, backup, and the licences and credits.
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        // The reader's name, for the letter that seals a Khatma.
        compose.onNodeWithTag("reader-name").performScrollTo().performTextInput("عبد الله")
        shot("09i-settings-name")
        // Done on the keyboard puts it away (it used to follow the reader into the Mushaf).
        compose.onNodeWithTag("reader-name").performImeAction()
        compose.onNodeWithTag("icon-sapphire").performScrollTo().performClick()
        shot("09g-settings-icon")
        compose.onNodeWithText(text(R.string.settings_icon_frame)).performClick()
        shot("09h-settings-icon-frameless")
        compose.onNodeWithText(text(R.string.settings_icon_frame)).performClick()
        compose.onNodeWithTag("icon-emerald").performClick()
        compose.onNodeWithText(text(R.string.backup_export)).performScrollTo()
        shot("09c-settings-backup")
        compose.onNodeWithText(text(R.string.licences_title)).performScrollTo().performClick()
        waitFor { has("licences") }
        shot("09d-licences")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()

        // 9. Index, from inside the Mushaf (the controls' index button): An-Nisa, then one page
        // back to the surah frame at the foot of page 76.
        val index = QuranIndex.load(compose.activity.assets)
        compose.onNodeWithText(text(R.string.continue_reading)).performScrollTo().performClick()
        val anyPage = SemanticsMatcher("a reader page") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("reader-page-") == true }
        compose.waitUntil(30_000) { compose.onAllNodes(anyPage).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(anyPage).performTouchInput { click(center) }
        waitFor { has("reader-index") }
        shot("09j-reader-controls-index")
        compose.onNodeWithTag("reader-index").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("4")
        compose.onNodeWithText(index.surah(4).en).performClick()
        waitForPage(77)
        shot("10-an-nisa")
        pressKey(KeyEvent.KEYCODE_VOLUME_UP)
        waitForPage(76)
        shot("11-surah-frame")

        // 9a. Search, from the reader's controls: words of Ayat al-Kursi as remembered, without
        // tashkeel; the one ayah found opens its page (42).
        tapMiddle(76)
        waitFor { has("reader-search") }
        compose.onNodeWithTag("reader-search").performClick()
        waitFor { has("search-field") }
        compose.onNodeWithTag("search-field").performTextInput("الحي القيوم لا تاخذه سنه")
        waitFor { compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().size == 1 }
        shot("11a-search")
        compose.onNodeWithTag("search-result").performClick()
        waitForPage(42)
        shot("11b-ayah-found")
        goHome(42)

        // 10. Arabic.
        setLanguage("ar")
        waitFor { shown(R.string.edit_plan) }
        shot("12-home-arabic")
        // A reminder made in the background, from the application as a worker makes it, is in
        // Arabic too: Android 12 and older gave it the phone's language (owner's Note 9).
        run {
            val app = compose.activity.applicationContext
            val manager = app.getSystemService(android.app.NotificationManager::class.java)
            manager.cancelAll()
            dev.rattil.notify.AwayReminder.showForTour(app, runBlocking { (compose.activity.application as RattilApp).container.store.state.first() }, 3)
            Thread.sleep(500)
            val words = manager.activeNotifications.map { n ->
                val extras = n.notification.extras
                listOf(android.app.Notification.EXTRA_TITLE, android.app.Notification.EXTRA_TEXT, android.app.Notification.EXTRA_BIG_TEXT)
                    .joinToString(" ") { extras.getCharSequence(it)?.toString().orEmpty() }
            }
            manager.cancelAll()
            check(words.isNotEmpty()) { "the away reminder was not posted" }
            val english = words.filter { t -> t.any { it in 'A'..'Z' || it in 'a'..'z' } }
            check(english.isEmpty()) { "a background reminder in Arabic has English in it: $english" }
            check(words.all { t -> t.any { it in '\u0600'..'\u06FF' } }) { "a background reminder has no Arabic: $words" }
        }
        // A phone set to 0–9 (the owner's Samsung, build 152) still shows Arabic digits in Arabic.
        setLanguage("ar-u-nu-latn")
        waitFor { shown(R.string.edit_plan) }
        val latin = allTexts().filter { t -> t.any { it in '0'..'9' } }
        check(latin.isEmpty()) { "Arabic Home shows 0–9 on a phone set to them: $latin" }
        check(allTexts().any { t -> t.any { it in '٠'..'٩' } }) { "Arabic Home shows no Arabic digits" }
        setLanguage("ar")
        waitFor { shown(R.string.edit_plan) }
        // The reader's controls in every look, in Arabic: the same height as in English.
        val lookArabic = runBlocking { (compose.activity.application as RattilApp).container.store.state.first().settings.look }
        for (look in Look.entries) {
            chooseLook(look)
            compose.onNodeWithText(text(R.string.mushaf)).performScrollTo().performClick()
            val page = shownPage()
            barShot("12d-bar-ar-${look.ordinal}-${look.name.lowercase()}", page)
            goHome(page)
        }
        chooseLook(lookArabic)
        assertEquals("the reader's bar keeps one height in every look and both languages: $barHeights", 1, barHeights.distinct().size)
        waitFor { shown(R.string.edit_plan) }
        // The widgets in Arabic, then as they look with the Night and E-Ink looks.
        val looks = (compose.activity.application as RattilApp).container.store
        saveWidget("12a-widget-arabic", runBlocking { WidgetModel.load(compose.activity) })
        val lookBefore = runBlocking { looks.state.first().settings.look }
        for ((name, look) in listOf("12b-widget-night" to Look.Night, "12c-widget-eink" to Look.EInk, "" to lookBefore)) {
            runBlocking { looks.update { s -> s.copy(settings = s.settings.copy(look = look)) } }
            if (name.isNotEmpty()) saveWidget(name, runBlocking { WidgetModel.load(compose.activity) })
        }
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.edit_plan)).performClick()
        shot("13-plan-arabic")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        // The settings in Arabic, panel by panel, so their wording is read on the screen too.
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        waitFor { shown(R.string.settings_look) }
        shot("13c-settings-ar-1")
        compose.onNodeWithText(text(R.string.settings_icon_frame)).performScrollTo()
        shot("13d-settings-ar-2")
        compose.onNodeWithText(text(R.string.reading_mode_question)).performScrollTo()
        shot("13e-settings-ar-3")
        compose.onNodeWithText(text(R.string.backup_export)).performScrollTo()
        shot("13f-settings-ar-4")
        compose.onNodeWithText(text(R.string.about_title)).performScrollTo()
        shot("13g-settings-ar-5")
        compose.onNodeWithText(text(R.string.licences_title)).performScrollTo().performClick()
        waitFor { has("licences") }
        shot("13h-licences-ar")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()

        // 10a. Milestones (pages jumped to): a third day in a row with the portion read, then a
        // finished juz'. Each closes with its own card.
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val store = (compose.activity.application as RattilApp).container.store
        val day = today()
        runBlocking { store.update { s -> s.copy(khatma = s.khatma?.copy(pagesDone = 20, daysDone = setOf(day - 2, day - 1))) } }
        compose.runOnUiThread { vm.openReader(21) }
        waitForPage(21)
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(22)
        waitFor { has("closing-card") }
        shot("13a-streak")
        compose.onNodeWithText(text(R.string.moment_continue)).performClick()
        waitFor { !has("closing-card") }
        runBlocking { store.update { s -> s.copy(khatma = s.khatma?.copy(pagesDone = 40)) } }
        compose.runOnUiThread { vm.openReader(41) }
        waitForPage(41)
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(42)
        waitFor { has("closing-card") }
        shot("13b-juz-done")
        compose.onNodeWithText(text(R.string.moment_continue)).performClick()
        waitFor { !has("closing-card") }

        // 11. The last page of a Khatma (jumped to: the bot does not read 600 pages), its
        // ceremony (this is the second: one earlier Khatma, sealed in gold, is already on
        // record), the letter read again, and the record of completed Khatmas.
        runBlocking {
            store.update { s ->
                s.copy(
                    khatma = s.khatma?.copy(pagesDone = 603),
                    completed = listOf(CompletedKhatma(day - 70, day - 41, name = "عبد الله", seal = AppIcon.Gold)),
                )
            }
        }
        compose.runOnUiThread { vm.openReader(604) }
        waitForPage(604)
        // Nothing over the page's words: the margin says to turn, and turning on brings the card.
        waitFor { shown(R.string.seal_turn) }
        shot("14-last-page")
        compose.onNodeWithTag("mushaf-page-604").performTouchInput { click(Offset(width * 0.1f, height / 2f)) }
        waitFor { has("closing-card") }
        shot("14a-seal-card")
        compose.onNodeWithText(text(R.string.complete_khatma)).performClick()
        waitFor { has("completion") }
        compose.mainClock.advanceTimeBy(2_500)
        compose.waitForIdle()
        shot("15-letter")
        waitFor(20_000) { has("letter-seal") }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        shot("15a-sealed")
        compose.onNodeWithText(text(R.string.letter_read)).performClick()
        shot("15b-letter-open")
        compose.onNodeWithText(text(R.string.letter_close)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.home)).performClick()
        waitFor { shown(R.string.history_sub) }
        compose.onNodeWithText(text(R.string.history_sub)).performScrollTo().performClick()
        waitFor { has("history") }
        shot("16-history")
        compose.onNodeWithTag("history-letter-1").performClick()
        waitFor { has("letter-screen") }
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        shot("16a-letter-again")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()

        // 17. Large text, as many older readers set their phones: Arabic at 130 % and 200 %,
        // English at 200 % (longer words). Home, the plan, Settings and the reader's controls.
        try {
            largeText(1.3f, "17a-text130-ar", vm)
            largeText(2.0f, "17b-text200-ar", vm)
            setLanguage("")
            largeText(2.0f, "17c-text200-en", vm)
        } finally {
            fontScale(1.0f)
        }
        setLanguage("")
    }

    private fun fontScale(scale: Float) {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("settings put system font_scale $scale").close()
        Thread.sleep(2_500)
        compose.waitForIdle()
    }

    private fun largeText(scale: Float, name: String, vm: MainViewModel) {
        fontScale(scale)
        waitFor { shown(R.string.start_button) }
        shot("$name-1-home")
        compose.onNodeWithText(text(R.string.start_button)).performScrollTo().performClick()
        waitFor { shown(R.string.plan_where) }
        shot("$name-2-plan")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        waitFor { shown(R.string.settings_look) }
        shot("$name-3-settings")
        compose.onNodeWithTag("sideways-two").performScrollTo()
        shot("$name-3b-settings-sideways")
        compose.onNodeWithText(text(R.string.settings_reminders)).performScrollTo()
        shot("$name-4-settings-reminders")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.runOnUiThread { vm.openReader(50) }
        waitForPage(50)
        tapMiddle(50)
        waitFor { has("reader-home") }
        shot("$name-5-reader-controls")
        goHome(50)
        waitFor { shown(R.string.start_button) }
        // On its side, both ways (the tour cannot turn the phone: it stalls after a turn back).
        turn(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        try {
            waitFor { shown(R.string.start_button) }
            shot("$name-6a-home-sideways")
            sideways(dev.rattil.model.Sideways.LargePage)
            compose.runOnUiThread { vm.openReader(50) }
            waitForPage(50)
            waitFor { has("large-page-50") }
            shot("$name-6-sideways-large")
            goHome(50)
            sideways(dev.rattil.model.Sideways.TwoPages)
            compose.runOnUiThread { vm.openReader(51) }
            waitForPage(51)
            shot("$name-7-sideways-two")
            goHome(51)
        } finally {
            sideways(dev.rattil.model.Sideways.TwoPages)
            turn(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        }
        waitFor { shown(R.string.start_button) }
    }

    /**
     * Turns the phone: asked on the main thread, as an app would (asked from the bot's own
     * thread, the screen being rebuilt raced the bot, which then waited for ever), then a moment
     * for the screen to be rebuilt.
     */
    private fun turn(orientation: Int) {
        val activity = compose.activity
        compose.runOnUiThread { activity.requestedOrientation = orientation }
        Thread.sleep(1_500)
    }

    private fun sideways(way: dev.rattil.model.Sideways) {
        runBlocking { (compose.activity.application as RattilApp).container.store.update { it.copy(settings = it.settings.copy(sideways = way)) } }
    }

    // ---- helpers

    private fun text(id: Int, vararg args: Any): String = compose.activity.getString(id, *args)

    /** The page the reader shows now (the one on screen, not a neighbour the pager keeps ready). */
    private fun shownPage(): Int {
        var page = -1
        waitFor(30_000) {
            val width = compose.onRoot().fetchSemanticsNode().size.width
            page = compose.onAllNodes(SemanticsMatcher("a reader page") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("reader-page-") == true })
                .fetchSemanticsNodes()
                .firstOrNull { it.boundsInRoot.left >= -1f && it.boundsInRoot.right <= width + 1f && it.boundsInRoot.width > width / 2f }
                ?.config?.getOrNull(SemanticsProperties.TestTag)?.removePrefix("reader-page-")?.toIntOrNull() ?: -1
            page > 0
        }
        waitForPage(page)
        return page
    }

    /** The reader bar's height in each look and language, to be all the same. */
    private val barHeights = mutableListOf<Int>()

    /** The controls over [page], measured and shot, then hidden again. */
    private fun barShot(name: String, page: Int) {
        tapMiddle(page)
        waitFor { has("reader-bar") }
        compose.waitForIdle()
        barHeights += compose.onNodeWithTag("reader-bar-row").fetchSemanticsNode().size.height
        shot(name)
        tapMiddle(page)
        waitFor { !has("reader-bar") }
    }

    private fun plural(id: Int, n: Int): String = compose.activity.resources.getQuantityString(id, n, n)

    /** Digits as the app writes them (Arabic-Indic in Arabic). */
    private fun digits(n: Int): String = java.text.NumberFormat.getIntegerInstance(compose.activity.resources.configuration.locales[0]).apply { isGroupingUsed = false }.format(n)

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun shown(id: Int) = compose.onAllNodesWithText(text(id)).fetchSemanticsNodes().isNotEmpty()

    /**
     * Waits for the download by reading its status directly. Polling the screen instead would
     * query Compose many times a second while the progress bar redraws.
     */
    private fun waitForMushaf(): MushafData.Status {
        val mushaf = (compose.activity.application as RattilApp).container.mushaf
        val deadline = System.currentTimeMillis() + 10 * 60_000
        while (System.currentTimeMillis() < deadline) {
            val status = mushaf.status.value
            if (status == MushafData.Status.Ready || status is MushafData.Status.Failed) {
                compose.waitForIdle()
                return status
            }
            Thread.sleep(1_000)
        }
        return mushaf.status.value
    }

    private fun waitFor(timeout: Long = 15_000, condition: () -> Boolean) = compose.waitUntil(timeout, condition)

    /** The page is current, drawn, and nothing failed to load. */
    private fun waitForPage(n: Int) {
        waitFor(30_000) { has("reader-page-$n") && has("mushaf-page-$n") }
        compose.onAllNodesWithText(text(R.string.reader_page_error)).assertCountEquals(0)
    }

    /** A tap in the middle of the page: shows or hides the reader's controls. */
    private fun tapMiddle(page: Int) {
        // The middle of the whole reader: on an open Mushaf that is the spine, not a page.
        compose.onNodeWithTag("reader-page-$page").performTouchInput { click(center) }
        compose.waitForIdle()
    }

    /** Home from the reader, the way a user gets there: controls first, then Home. */
    private fun goHome(page: Int) {
        if (!has("reader-home")) tapMiddle(page)
        waitFor { has("reader-home") }
        compose.onNodeWithTag("reader-home").performClick()
    }

    /** A key press delivered to the app's window the way the system delivers one. */
    private fun pressKey(code: Int) {
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }

    private fun chooseLook(look: Look) {
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        compose.onNodeWithText(text(look.label())).performClick()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
    }

    /** Every text and description on screen, unmerged. */
    private fun allTexts(): List<String> {
        val out = mutableListOf<String>()
        fun walk(n: androidx.compose.ui.semantics.SemanticsNode) {
            n.config.getOrNull(SemanticsProperties.Text)?.forEach { out += it.text }
            n.config.getOrNull(SemanticsProperties.ContentDescription)?.let { out += it }
            n.children.forEach(::walk)
        }
        walk(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return out
    }

    private fun setLanguage(tag: String) {
        compose.runOnUiThread { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
        compose.waitForIdle()
    }

    /** The widget's drawn parts on its card colour, as the bot cannot screenshot a launcher. */
    private fun saveWidget(name: String, m: WidgetModel) {
        // The two widgets as a launcher shows them: today's card (4x2) and, apart from it, the
        // small sky (2x2), each a rounded card of its own on a plain wallpaper.
        val pad = 24
        val gap = 40
        val parts = listOfNotNull(m.thread, m.words)
        val sky = m.skyBack.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(sky).drawBitmap(m.skyFront, 0f, 0f, null)
        val cardW = (parts.maxOfOrNull { it.width } ?: 0) + 2 * pad
        val cardH = parts.sumOf { it.height + pad } + pad
        val width = maxOf(cardW, sky.width) + 2 * gap
        val height = gap + cardH + gap + sky.height + gap
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.rgb(58, 63, 68))
        val radius = 48f
        fun rounded(x: Float, y: Float, w: Int, h: Int, draw: () -> Unit) {
            canvas.save()
            canvas.clipPath(android.graphics.Path().apply { addRoundRect(android.graphics.RectF(x, y, x + w, y + h), radius, radius, android.graphics.Path.Direction.CW) })
            draw()
            canvas.restore()
        }
        val cx = ((width - cardW) / 2).toFloat()
        rounded(cx, gap.toFloat(), cardW, cardH) {
            canvas.drawColor(m.hero.card.toArgb())
            var y = gap + pad.toFloat()
            for (part in parts) {
                canvas.drawBitmap(part, cx + (cardW - part.width) / 2, y, null)
                y += part.height + pad
            }
        }
        val sx = ((width - sky.width) / 2).toFloat()
        val sy = (gap + cardH + gap).toFloat()
        rounded(sx, sy, sky.width, sky.height) { canvas.drawBitmap(sky, sx, sy, null) }
        save(name, out)
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(500) // let the last frame reach the screen
        save(name, instrumentation.uiAutomation.takeScreenshot() ?: return)
        auditLabels(name)
        TextAudit.check(compose, name, File(instrumentation.targetContext.getExternalFilesDir(null), "shots"))
    }

    /**
     * What TalkBack would find unnamed on this screen: anything that can be tapped but has no
     * words (its own or its children's) and no description. Listed in a11y.txt next to the
     * screenshots, with the test tag when there is one, for the summary to report.
     */
    private fun auditLabels(screen: String) {
        val nodes = runCatching {
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()
        }.getOrDefault(emptyList())
        val unnamed = nodes.filter { node ->
            val c = node.config
            c.getOrNull(SemanticsProperties.Text).isNullOrEmpty() &&
                c.getOrNull(SemanticsProperties.EditableText) == null &&
                c.getOrNull(SemanticsProperties.ContentDescription).isNullOrEmpty() &&
                c.getOrNull(SemanticsProperties.StateDescription) == null &&
                c.getOrNull(SemanticsProperties.ToggleableState) == null
        }
        if (unnamed.isEmpty()) return
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
        File(dir, "a11y.txt").appendText(
            unnamed.joinToString("") { node ->
                val tag = node.config.getOrNull(SemanticsProperties.TestTag) ?: "-"
                "$screen\t$tag\t${node.boundsInRoot}\n"
            },
        )
    }

    private fun save(name: String, bitmap: Bitmap) {
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Runs the reader's TalkBack action [label] on page [page], as TalkBack's actions menu would. */
    private fun talkBack(page: Int, label: Int) {
        val actions = compose.onNodeWithTag("reader-page-$page").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        val action = actions.firstOrNull { it.label == text(label) } ?: error("no \"${text(label)}\" action on page $page: ${actions.map { it.label }}")
        compose.runOnUiThread { action.action() }
        compose.waitForIdle()
    }

}
