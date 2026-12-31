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
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
import dev.rattil.ui.TAG_CLOSED
import dev.rattil.ui.settings.label
import dev.rattil.widget.WidgetModel
import kotlinx.coroutines.flow.first
import dev.rattil.ui.uiResources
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
    private val effects = MainEffects()
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule(order = 0)
    val compose = createAndroidComposeRule<MainActivity>(effects.dispatcher)
    @get:Rule(order = 2)
    val effectsOnMain = effects.rule(compose)

    @get:Rule(order = 1)
    val screenshotOnFailure = object : TestWatcher() {
        override fun failed(e: Throwable?, description: Description?) = shot("zz-failed")
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun firstLaunchToReading() {
        // The bot's clock stands at a fixed time of day (ci/ui-test.sh): after Fajr and before Dhuhr,
        // so one sitting is due. By the hour of the run, Fajr's unread share joined the next (9 pages).
        val hour = java.time.ZonedDateTime.now(java.time.ZoneId.of("Africa/Cairo")).hour
        assertTrue("the emulator's clock reads $hour o'clock in Cairo, not the bot's morning", hour in 8..10)
        // 0. The introduction, once: the name written in with its verse and what Rattil is, over
        // the language; then the Mushaf's first page with «أتجعلها ختمة؟» under it; yes leads into the questions.
        waitFor(30_000) { has("intro-lang-en") }
        // Its pauses are coroutine delays on the test's clock, which idling does not move.
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
        shot("00-intro-language")
        compose.onNodeWithTag("intro-next").performClick()
        waitFor(30_000) { has("first-page-mushaf") }
        shot("00-first-page")
        compose.onNodeWithTag("first-plan").performClick()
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

        // 1. Home, the Khatma made, the Mushaf inside from the first moment.
        waitFor { readShown() }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        shot("01-first-launch")
        assertTrue("the Mushaf is closed", (compose.activity.application as RattilApp).container.mushaf.status.value == MushafData.Status.Ready)
        assertFalse(has(TAG_CLOSED))
        // 21 pages a day over five sittings: the first sitting is 5 pages.
        compose.onAllNodesWithText(compose.activity.resources.getQuantityString(R.plurals.pages_in_portion, 5, 5), substring = true).onFirst().performScrollTo().assertIsDisplayed()
        shot("05-khatma-started")
        // A slow reader (eight minutes a page): leaving a page counts it only after four
        // minutes on it (Pace.pagesStayed), so the counts below never hang on how fast the
        // emulator happens to be. Turns this quick are never learnt, so the pace stays.
        runBlocking {
            (compose.activity.application as RattilApp).container.store.update { it.copy(secondsPerPage = dev.rattil.model.Pace.MAX_SECONDS) }
        }

        // 4. Read: page 1, then the volume key, then a tap on the left edge.
        readButton().performClick()
        waitForPage(1)
        shot("06-page-1")
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(2)
        dwell()
        compose.onNodeWithTag("mushaf-page-2").performTouchInput { click(Offset(width * 0.1f, height / 2f)) }
        waitForPage(3)
        shot("07-page-3")
        // A tap in the middle brings the controls over the page; another hides them.
        tapMiddle(3)
        waitFor { has("reader-bar") }
        shot("07a-controls")
        // The printed page first; the flowing words from the controls, the bar still open for their
        // size (owner, 28 Dec 2026).
        assertFalse("the printed page has a size of words", has("text-larger"))
        compose.onNodeWithTag("view-flowing").performClick()
        waitFor { has("text-larger") }
        waitForPage(3)
        assertTrue("choosing the flowing words closed the reader's bar", has("reader-bar"))
        // Larger words, from the controls: the same page, taller than the screen, and back.
        compose.onNodeWithTag("text-larger").performClick()
        waitFor { has("large-page-3") }
        waitForPage(3)
        shot("07a2-larger")
        // The bar stays open, so the next size is one more tap (owner, 27 Dec 2026).
        assertTrue("the first larger size closed the reader's bar", has("reader-bar"))
        compose.onNodeWithTag("text-smaller").performClick()
        waitFor { !has("large-page-3") }
        waitForPage(3)
        compose.onNodeWithTag("view-printed").performClick()
        waitFor { !has("text-larger") }
        waitForPage(3)
        assertTrue("choosing the printed page closed the reader's bar", has("reader-bar"))
        if (has("reader-bar")) tapMiddle(3)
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
        compose.onNodeWithText(compose.activity.resources.getQuantityString(R.plurals.today_read_pages, 5, 2, 5), substring = true).performScrollTo().assertIsDisplayed()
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
        for (look in Look.choices) {
            chooseLook(look)
            // Home too where it differs most: E-Ink's drawn sky, and Auto's choice for now.
            if (look == Look.EInk || look == Look.Auto) shot("09-home-${look.name.lowercase()}")
            compose.onNodeWithTag("place-row").performScrollTo().performClick()
            waitForPage(3)
            shot("09-look-${look.ordinal}-${look.name.lowercase()}")
            // The controls in this look: the bar keeps one height whatever the look's name.
            barShot("09c-bar-en-${look.ordinal}-${look.name.lowercase()}", 3)
            goHome(3)
        }
        chooseLook(Look.Paper)

        // 8. The rest of the first sitting (pages 3 to 5): the star marks where it ends, and
        // turning past it closes the sitting with a card.
        readButton().performClick()
        waitForPage(3)
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(4)
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(5)
        waitFor { has("ends-here") }
        shot("09a-sitting-ends-here")
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        waitForPage(6)
        // A sitting done: a word in the margin at the page's foot, its star filling; no card.
        waitFor { has("margin-moment") }
        shot("09b-sitting-done")
        check(!has("closing-card")) { "a sitting done came with a card" }
        goHome(6)

        // On its side: one large page across the width (owner, build 158: no two-page spread).
        // The volume key reads down the page before it turns, and coming back finds the place
        // where reading stopped.
        turn(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        waitFor { readShown() }
        val sideVm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val sidePage = 6
        compose.runOnUiThread { sideVm.openReader(sidePage) }
        waitForPage(sidePage)
        waitFor { has("large-page-$sidePage") }
        shot("09f1-large-page")
        pressKey(KeyEvent.KEYCODE_VOLUME_DOWN)
        compose.waitForIdle()
        assertTrue("the volume key turned instead of reading down", has("reader-page-$sidePage"))
        shot("09f2-large-page-down")
        goHome(sidePage)
        // Home first, the reader gone: reopened while it was still fading out, the same reader
        // came back (the same screen), with nothing left behind to find (the stall of builds
        // 163-174: its controls were still showing in the failure's shot).
        waitFor { readShown() && !has("reader-bar") && !has("large-page-$sidePage") }
        compose.waitForIdle()
        // The wash lasts 1.6 s of the test's own clock, which runs ahead whenever the test waits
        // for Compose to settle: waited for that way, it had come and gone unseen (builds 163-174).
        // So the clock is moved by hand, a frame at a time, until the wash is there.
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread { sideVm.openReader(sidePage) }
            var washed = false
            val until = System.currentTimeMillis() + 30_000
            while (!washed && System.currentTimeMillis() < until) {
                compose.mainClock.advanceTimeByFrame()
                washed = has("stopped-here")
                if (!washed) Thread.sleep(16)
            }
            assertTrue("coming back to the large page showed no mark of where reading stopped", washed)
            shot("09f3-large-page-back")
        } finally {
            compose.mainClock.autoAdvance = true
        }
        waitForPage(sidePage)
        goHome(sidePage)
        waitFor { readShown() && !has("reader-bar") && !has("large-page-$sidePage") }
        // On its side, the ribbon on the page's last ayah: going on comes down to it (owner, 31 Dec 2026).
        if (dev.rattil.BuildConfig.MEANING) {
            val last = sideVm.ayat.range(sidePage)!!.second
            for (view in listOf(dev.rattil.model.MushafView.Flowing, dev.rattil.model.MushafView.Printed)) {
                compose.runOnUiThread { sideVm.setMushafView(view) }
                waitFor { sideVm.state.value?.settings?.mushafViewNow == view }
                compose.runOnUiThread {
                    sideVm.toggleRibbon(sidePage, last.first, last.second)
                    sideVm.openReader(1, goingOn = true)
                }
                waitForPage(sidePage)
                waitFor { has("large-page-$sidePage") }
                fun at() = compose.onNodeWithTag("large-page-$sidePage").fetchSemanticsNode().config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke() ?: 0f
                waitFor { at() > 0f }
                compose.waitForIdle()
                shot("09f4-ribbon-sideways-${view.name.lowercase()}")
                compose.onNodeWithTag("reader-page-$sidePage").performTouchInput { longClick(center) }
                waitFor { has("meaning-sheet") }
                shot("09f5-ribbon-sheet-sideways-${view.name.lowercase()}")
                compose.onNodeWithTag("meaning-close").performClick()
                waitFor { !has("meaning-sheet") }
                goHome(sidePage)
                waitFor { readShown() && !has("reader-bar") && !has("large-page-$sidePage") }
                compose.runOnUiThread { sideVm.dropRibbon() }
            }
        }
        turn(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        waitFor { readShown() }

        // Settings: the app icon (a seal in five waxes; chosen here, applied on leaving),
        // then further down reminders, backup, and the licences and credits.
        // Settings is a short first page now, each row opening its own page (owner, 19 Dec 2026).
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        waitFor { has("settings-first") }
        shot("09b-settings-first")
        // The reader's name, for the letter that seals a Khatma.
        settingsPage("you")
        compose.onNodeWithTag("reader-name").performScrollTo().performTextInput("عبد الله")
        shot("09i-settings-name")
        // Done on the keyboard puts it away (it used to follow the reader into the Mushaf).
        compose.onNodeWithTag("reader-name").performImeAction()
        back()
        // The first page says what each page is set to: the name is on it now.
        waitFor { compose.onAllNodesWithText("عبد الله", substring = true).fetchSemanticsNodes().isNotEmpty() }
        settingsPage("look")
        compose.onNodeWithTag("icon-sapphire").performScrollTo().performClick()
        shot("09g-settings-icon")
        compose.onNodeWithText(text(R.string.settings_icon_frame)).performScrollTo().performClick()
        shot("09h-settings-icon-frameless")
        compose.onNodeWithText(text(R.string.settings_icon_frame)).performClick()
        compose.onNodeWithTag("icon-emerald").performScrollTo().performClick()
        back()
        settingsPage("backup")
        compose.onNodeWithText(text(R.string.backup_export)).performScrollTo()
        shot("09c-settings-backup")
        back()
        settingsPage("about")
        compose.onNodeWithText(text(R.string.licences_title)).performScrollTo().performClick()
        waitFor { has("licences") }
        shot("09d-licences")
        back()
        back()
        back()

        // 9. Index, from inside the Mushaf (the controls' index button): An-Nisa, then one page
        // back to the surah frame at the foot of page 76.
        val index = QuranIndex.load(compose.activity.assets)
        readButton().performScrollTo().performClick()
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

        // 10. Arabic. A reminder still showing from before the switch, written in English, is
        // said again in Arabic, its channel renamed too (owner, 14 Dec 2026: "not only the widgets
        // but the notifications too"). Posted from the application as the alarm posts it, on a day
        // whose reading is due; "later" so it counts as no reminder of the day.
        val reminderApp = compose.activity.applicationContext
        val notices = reminderApp.getSystemService(android.app.NotificationManager::class.java)
        val reminderStore = (reminderApp as RattilApp).container.store
        // Said again from the saved state, which must have a reading due for it: once a day, as the
        // posted one, so the hour of the run does not matter (sittings after the prayers have
        // nothing due between a read Fajr sitting and Dhuhr: run of 19 Dec 2026 at 07:39 Cairo).
        val settingsBefore = runBlocking { reminderStore.state.first() }.settings
        runBlocking { reminderStore.update { it.copy(settings = it.settings.withMode(dev.rattil.model.ReadingMode.Once)) } }
        run {
            val s = runBlocking { reminderStore.state.first() }
            val day = today(s.settings)
            val due = s.copy(
                khatma = dev.rattil.model.Khatma(
                    mode = dev.rattil.model.PlanMode.FinishBy, planStart = day, planStartDone = 40, targetDay = day + 29,
                    pace = 0, pagesDone = 40, startedOn = day - 3,
                ),
                settings = s.settings.withMode(dev.rattil.model.ReadingMode.Once),
            )
            dev.rattil.notify.SittingReminders.remind(reminderApp, due, later = true)
            // Posting reaches the list a moment later (Android 10 the slowest).
            fun shown() = notices.activeNotifications.firstOrNull { it.id == dev.rattil.notify.SittingReminders.NOTIFICATION }
            val posted = System.currentTimeMillis() + 10_000
            while (shown() == null && System.currentTimeMillis() < posted) Thread.sleep(200)
            val english = shown()
            check(english != null && english.notification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString().any { it in 'a'..'z' }) {
                "no English reminder to switch from"
            }
        }
        setLanguage("ar")
        waitFor { shown(R.string.edit_plan) }
        run {
            fun words(): List<String> {
                val n = notices.activeNotifications.firstOrNull { it.id == dev.rattil.notify.SittingReminders.NOTIFICATION } ?: return listOf("(the reminder is gone)")
                val e = n.notification.extras
                val channel = notices.getNotificationChannel(n.notification.channelId)
                return listOfNotNull(
                    e.getCharSequence(android.app.Notification.EXTRA_TITLE),
                    e.getCharSequence(android.app.Notification.EXTRA_TEXT),
                    e.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT),
                    channel?.name,
                    channel?.description,
                ).map { it.toString() } + n.notification.actions.orEmpty().map { it.title.toString() }
            }
            fun english(t: String) = t.any { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }
            // Opening the app says it again (MainViewModel.arrive), off the main thread.
            val until = System.currentTimeMillis() + 15_000
            while (words().any(::english) && System.currentTimeMillis() < until) Thread.sleep(250)
            val left = words().filter(::english)
            notices.cancel(dev.rattil.notify.SittingReminders.NOTIFICATION)
            val gone = System.currentTimeMillis() + 5_000
            while (notices.activeNotifications.any { it.id == dev.rattil.notify.SittingReminders.NOTIFICATION } && System.currentTimeMillis() < gone) Thread.sleep(200)
            check(left.isEmpty()) { "after switching to Arabic the reminder or its channel still has English or 0–9 in it: $left" }
        }
        runBlocking { reminderStore.update { it.copy(settings = settingsBefore) } }
        compose.waitForIdle()
        shot("12-home-arabic")
        // A phone set to 0–9 (the owner's Samsung, build 152) still shows Arabic digits in Arabic.
        setLanguage("ar-u-nu-latn")
        waitFor { shown(R.string.edit_plan) }
        val latin = allTexts().filter { t -> t.any { it in '0'..'9' } }
        check(latin.isEmpty()) { "Arabic Home shows 0–9 on a phone set to them: $latin" }
        check(allTexts().any { t -> t.any { it in '٠'..'٩' } }) { "Arabic Home shows no Arabic digits" }
        setLanguage("ar")
        waitFor { shown(R.string.edit_plan) }
        // Text made in the background (reminders, widgets) from the application, as a worker
        // makes it, is in Arabic too: Android 12 and older gave it the phone's language (owner's
        // Note 9). Read as a reminder reads it, without posting one over the screen.
        run {
            val app = compose.activity.applicationContext
            val res = app.uiResources()
            val words = listOf(
                res.getString(R.string.away_title),
                res.getString(R.string.away_renew),
                dev.rattil.ui.slotName(app, dev.rattil.model.Slot.After(dev.rattil.model.Prayer.Maghrib)),
                res.getString(R.string.page_n, 14),
            )
            val english = words.filter { t -> t.any { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } }
            check(english.isEmpty()) { "background text in Arabic has English or 0–9 in it: $english" }
            // The widgets too, made from the application as their worker makes them, in Rattil's
            // language whatever the phone's (owner, 14 Dec 2026).
            val widget = runBlocking { WidgetModel.load(app) }
            val latin = listOf(widget.title, widget.subtitle, widget.detail).filter { t -> t.any { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } }
            check(widget.rtl && latin.isEmpty()) { "the widget made in the background is not in Arabic (rtl ${widget.rtl}): $latin" }
        }
        // The reader's controls in every look, in Arabic: the same height as in English.
        val lookArabic = runBlocking { (compose.activity.application as RattilApp).container.store.state.first().settings.look }
        for (look in Look.choices) {
            chooseLook(look)
            compose.onNodeWithTag("place-row").performScrollTo().performClick()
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
        waitFor { has("settings-first") }
        shot("13c-settings-ar-1")
        settingsPage("look")
        compose.onNodeWithText(text(R.string.settings_icon_frame)).performScrollTo()
        shot("13d-settings-ar-2")
        back()
        settingsPage("day")
        shot("13e-settings-ar-3")
        back()
        settingsPage("backup")
        shot("13f-settings-ar-4")
        back()
        settingsPage("about")
        shot("13g-settings-ar-5")
        compose.onNodeWithText(text(R.string.licences_title)).performScrollTo().performClick()
        waitFor { has("licences") }
        shot("13h-licences-ar")
        back()
        back()
        back()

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
        dwell()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithTag("mushaf-page-604").performTouchInput { click(Offset(width * 0.1f, height / 2f)) }
            compose.mainClock.advanceTimeBy(1_100)
            shot("14a-khatma-end")
            compose.mainClock.advanceTimeBy(1_600)
        } finally {
            compose.mainClock.autoAdvance = true
        }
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
        waitFor { has("history-row") }
        compose.onNodeWithTag("history-row").performScrollTo().performClick()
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
        } catch (t: Throwable) {
            // What went wrong is what the run says, not what putting the text size back then ran into.
            runCatching { fontScale(1.0f) }
            throw t
        }
        fontScale(1.0f)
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
        waitFor { has("settings-first") }
        shot("$name-3-settings")
        settingsPage("day")
        compose.onNodeWithText(text(R.string.settings_reminders)).performScrollTo()
        shot("$name-4-settings-reminders")
        back()
        back()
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
            compose.runOnUiThread { vm.openReader(50) }
            waitForPage(50)
            waitFor { has("large-page-50") }
            shot("$name-6-sideways-large")
            goHome(50)
        } finally {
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

    /** From Settings' first page, one of the pages behind it ("day", "reading", "look", "you", "backup", "about"). */
    private fun settingsPage(name: String) {
        waitFor { has("settings-first") }
        compose.onNodeWithTag("settings-row-$name").performScrollTo().performClick()
        waitFor { has("settings-page-$name") && !has("settings-first") }
    }

    /** The top bar's back arrow, once the screen before it has gone. */
    /** Home's gold button: "Start reading" before anything is read of the Khatma, "Keep reading" after. */
    private fun readShown() = shown(R.string.continue_reading) || shown(R.string.start_reading)

    private fun readButton() =
        if (shown(R.string.continue_reading)) compose.onNodeWithText(text(R.string.continue_reading)) else compose.onNodeWithText(text(R.string.start_reading))

    private fun back() {
        compose.waitForIdle()
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.waitForIdle()
    }

    private fun shown(id: Int) = compose.onAllNodesWithText(text(id)).fetchSemanticsNodes().isNotEmpty()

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
        // A forward turn reads the page only after it was on screen a moment (Pace.turnCounts).
        if (code == KeyEvent.KEYCODE_VOLUME_DOWN) dwell()
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }

    private fun chooseLook(look: Look) {
        // Settings, then its Look page (owner, 19 Dec 2026), the look, and back to Home.
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        settingsPage("look")
        compose.onNodeWithText(text(look.label())).performScrollTo().performClick()
        back()
        back()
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
        reopening(instrumentation) { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
        settle(instrumentation, "after switching the language to \"$tag\"") { compose.waitForIdle() }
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
        A11yChecks.check(instrumentation.uiAutomation, instrumentation.targetContext, name, File(instrumentation.targetContext.getExternalFilesDir(null), "shots"))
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
    /** On the page long enough for a forward turn to read it (Pace.MIN_TURN_MILLIS, with room). */
    private fun dwell() = Thread.sleep(dev.rattil.model.Pace.MIN_TURN_MILLIS + 400)

    private fun talkBack(page: Int, label: Int) {
        if (label == R.string.a11y_next_page) dwell()
        val actions = compose.onNodeWithTag("reader-page-$page").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        val action = actions.firstOrNull { it.label == text(label) } ?: error("no \"${text(label)}\" action on page $page: ${actions.map { it.label }}")
        compose.runOnUiThread { action.action() }
        compose.waitForIdle()
    }

}
