package dev.rattil

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasScrollToNodeAction
import dev.rattil.model.markRead
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.MushafData
import dev.rattil.model.AppIcon
import dev.rattil.model.AppState
import dev.rattil.model.CompletedKhatma
import dev.rattil.model.DayMark
import dev.rattil.model.Khatma
import dev.rattil.model.Look
import dev.rattil.model.PlanMode
import dev.rattil.model.Settings
import dev.rattil.model.nextPage
import dev.rattil.model.isNow
import dev.rattil.ui.nameRes
import dev.rattil.notify.SittingReminders
import dev.rattil.widget.WidgetModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import dev.rattil.model.pausedOn
import dev.rattil.model.portion
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * The tour: every screen of the app (never the Mushaf pages themselves, which the proof
 * covers) in every state worth seeing, in English and then in Arabic, photographed into
 * `shots/tour/` for a careful look. States are set straight in the store, so each one is the
 * same on every run. Runs after the journey; never decides the build.
 */
@RunWith(AndroidJUnit4::class)
class TourTest {
    private val effects = MainEffects()
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule(order = 0)
    val compose = createAndroidComposeRule<MainActivity>(effects.dispatcher)
    @get:Rule(order = 2)
    val effectsOnMain = effects.rule(compose)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app get() = compose.activity.application as RattilApp
    private val vm get() = ViewModelProvider(compose.activity)[MainViewModel::class.java]
    private val today = LocalDate.now().toEpochDay()
    private var lang = "en"
    /** The screenshots' prefix: the language, and the text size when it is not the usual. */
    private var prefix = "en"
    private var n = 0

    /**
     * The parts of the app this run looks at (ci/scope.sh: only what a push changed, to save
     * GitHub minutes), from the runner's "areas" argument; "all" or none given: every part.
     */
    private val areas: Set<String>? = InstrumentationRegistry.getArguments().getString("areas")
        ?.takeIf { it.isNotBlank() && it != "all" }?.split(',')?.map { it.trim() }?.toSet()

    /**
     * Every screen in both languages, then again in both at 200 % text, as older readers set
     * their phones (`ar200-`, `en200-`), and at 130 %, a common middle setting (`ar130-`,
     * `en130-`; audit round 2, owner 11 Dec 2026). Every shot is also checked for words cut short,
     * clipped or lying over other words (TextAudit, text.txt).
     */
    @Test
    fun everyScreenInBothLanguages() {
        // CI runs each pass on its own emulator at once ("passes" argument: en, ar, ar200, en200, ar130, en130, arbig).
        val only = InstrumentationRegistry.getArguments().getString("passes")
            ?.takeIf { it.isNotBlank() && it != "all" }?.split(',')?.map { it.trim() }?.toSet()
        try {
            // "arbig": Arabic at the phone's largest Display size (CI sets the screen's density so
            // it is 320 dp wide, Android's own limit for it), the usual text size (accessibility
            // review, 11 Dec 2026: text size was checked, display size never). Only when asked.
            val passes = listOf("en" to 1f, "ar" to 1f, "ar" to 2f, "en" to 2f, "ar" to 1.3f, "en" to 1.3f).map { (tag, scale) ->
                Triple(tag, scale, if (scale == 1f) tag else "$tag${kotlin.math.round(scale * 100).toInt()}")
            } + Triple("ar", 1f, "arbig")
            for ((tag, scale, name) in passes) {
                if (name == "arbig" && only?.contains(name) != true) continue
                if (only != null && name !in only) continue
                lang = tag
                prefix = name
                n = 0
                // CI sets a pass's language and text size before the app opens (ci/ui-test.sh), so
                // the first screen is not torn down and built again right away.
                val config = compose.activity.resources.configuration
                if (kotlin.math.abs(config.fontScale - scale) > 0.01f) fontScale(scale)
                if (config.locales[0]?.language != tag) {
                    reopening(InstrumentationRegistry.getInstrumentation()) { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
                    compose.waitForIdle()
                }
                tour()
            }
        } finally {
            fontScale(1f)
            reopening(InstrumentationRegistry.getInstrumentation()) { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("")) }
        }
    }

    private fun fontScale(scale: Float) {
        instrumentation.uiAutomation.executeShellCommand("settings put system font_scale $scale").close()
        Thread.sleep(2_500)
        compose.waitForIdle()
    }

    private fun tour() {
        // Past the introduction unless it is looked at (a fresh install would show it on Home).
        if (areas != null && "intro" !in areas) {
            set { it.copy(settings = it.settings.copy(introSeen = true)) }
            compose.runOnUiThread { app.container.mushaf.showForTour(MushafData.Status.Ready) }
            home()
        }
        // The first launch.
        step("section 1", "intro") {
            // The very first launch: the name with its verse over the language, then page 1 at the
            // reader's own size with «أتجعلها ختمة؟» under it.
            set { AppState(settings = it.settings.copy(introSeen = false, readerName = "")) }
            home()
            waitFor(30_000) { has("intro-lang-$lang") }
            compose.mainClock.advanceTimeBy(6_000)
            compose.waitForIdle()
            shot("intro-language")
            introNext()
            waitFor(30_000) { has("first-page-mushaf") }
            shot("first-page")
            // Read now, plan later: page 1, page 2.
            // The reader's first page, the first time ever: its foot says once that a tap in the
            // middle shows the controls (polish, 13 Dec 2026), then gives the foot back.
            // Each pass sees it as a first reader would (passes can share an emulator).
            compose.activity.getSharedPreferences("session", android.content.Context.MODE_PRIVATE).edit().remove("controls_hint_seen").commit()
            compose.mainClock.autoAdvance = false
            try {
                compose.onNodeWithTag("first-read").performClick()
                var tries = 0
                while (!(has("mushaf-page-1") && has("reader-hint")) && tries++ < 600) {
                    compose.mainClock.advanceTimeBy(50)
                    Thread.sleep(20)
                }
                check(has("reader-hint")) { "$prefix: the first page did not say how to bring the controls" }
                compose.mainClock.advanceTimeBy(900)
                shot("first-read-hint")
                compose.mainClock.advanceTimeBy(8_000)
                check(!has("reader-hint")) { "$prefix: the hint about the controls stayed" }
            } finally {
                compose.mainClock.autoAdvance = true
                compose.waitForIdle()
            }
            waitFor(30_000) { has("mushaf-page-1") }
            shot("first-read-page-1")
            turn(1)
            waitFor { has("mushaf-page-2") }
            shot("first-read-page-2")
            val after = runBlocking { app.container.store.state.first() }
            check(after.khatma == null && after.settings.introSeen) { "$prefix: read now made a Khatma, or the first launch was not over" }
            home()
            shot("first-read-home")

            // Skipped from the language: a month from the first page.
            set { AppState(settings = it.settings.copy(introSeen = false, readerName = "")) }
            home()
            waitFor(30_000) { has("intro-skip") }
            compose.onNodeWithTag("intro-skip").performClick()
            waitFor { !has("intro") }
            check(runBlocking { app.container.store.state.first() }.khatma?.targetDay == today + 29) { "skipping the intro makes a month from page 1" }
            shot("intro-skipped")

            // Every frame, as a reader who gives their name.
            set { AppState(settings = it.settings.copy(introSeen = false, readerName = "")) }
            home()
            // The language first: the other one at once (the whole intro turns), then back.
            waitFor(30_000) { has("intro-lang-ar") }
            val other = if (lang == "ar") "en" else "ar"
            compose.onNodeWithTag("intro-lang-$other").performClick()
            Thread.sleep(2_000)
            compose.waitForIdle()
            waitFor { has("intro-lang-$other") }
            shot("intro-language-switched")
            compose.onNodeWithTag("intro-lang-$lang").performClick()
            Thread.sleep(2_000)
            compose.waitForIdle()
            waitFor { has("intro-lang-$lang") }
            introNext()
            // The first page, and yes: the questions.
            waitFor(30_000) { has("first-plan") }
            compose.onNodeWithTag("first-plan").performClick()
            compose.waitForIdle()
            waitFor { has("intro-name") }
            shot("intro-name")
            compose.onNodeWithTag("intro-name").performTextInput(if (lang == "ar") "عبد الله" else "Abdullah")
            shot("intro-name-typed")
            introNext()
            waitFor { shown(R.string.plan_by_juz) }
            compose.onNodeWithText(text(R.string.plan_by_juz)).performClick()
            // The name's keyboard has gone, even one that was still coming up as the question
            // changed (build 184: it finished showing over «أين وصلت»).
            waitFor(5_000) { !keyboardShown() }
            shot("intro-where")
            compose.onNodeWithText(text(R.string.plan_from_start)).performClick()
            introNext()
            waitFor { has("intro-finish-summary") }
            shot("intro-finish")
            // Ramadan is offered only during the month.
            if (!dev.rattil.model.Ramadan.of(today).isNow(today)) {
                check(compose.onAllNodesWithText(text(R.string.intro_ramadan)).fetchSemanticsNodes().isEmpty()) { "Ramadan offered outside Ramadan" }
            }
            compose.onNodeWithText(text(R.string.intro_pages)).performClick()
            shot("intro-finish-pages")
            compose.onNodeWithText(text(R.string.intro_in_month)).performClick()
            introNext()
            waitFor { has("intro-split") }
            shot("intro-day")
            val dhuhr = text(dev.rattil.model.Prayer.Dhuhr.nameRes())
            compose.onAllNodesWithText(dhuhr)[0].performClick()
            compose.waitForIdle()
            shot("intro-day-four")
            compose.onAllNodesWithText(dhuhr)[0].performClick()
            // Once a day, and at times of the reader's own.
            compose.onNodeWithTag("mode-once").performClick()
            compose.waitForIdle()
            shot("intro-day-once")
            compose.onNodeWithTag("mode-times").performClick()
            compose.waitForIdle()
            shot("intro-day-times")
            compose.onNodeWithTag("mode-prayers").performClick()
            // In quarters (a month is a juz' a day), then in pages: the same day, cut two ways.
            compose.onNodeWithTag("split-pages").performScrollTo().performClick()
            compose.waitForIdle()
            shot("intro-day-pages")
            compose.onNodeWithTag("split-quarters").performScrollTo().performClick()
            introNext()
            // «أنذكّرك؟», answered yes: the reminders are on (notifications are allowed up front).
            waitFor { has("intro-remind") }
            shot("intro-remind")
            compose.onNodeWithTag("remind-yes").performClick()
            waitFor { has("intro-letter") }
            compose.mainClock.advanceTimeBy(1_500)
            compose.waitForIdle()
            shot("intro-letter-open")
            compose.mainClock.advanceTimeBy(8_000)
            compose.waitForIdle()
            shot("intro-letter")
            compose.onNodeWithTag("intro-begin").performClick()
            waitFor { !has("intro") }
            compose.mainClock.advanceTimeBy(1_000)
            shot("intro-home")
            check(runBlocking { app.container.store.state.first() }.settings.readerName.isNotEmpty()) { "the name was not kept" }
            check(runBlocking { app.container.store.state.first() }.settings.reminders) { "«نعم، ذكّرني» did not turn the reminders on" }
            check(runBlocking { app.container.store.state.first() }.khatma?.quarters == true) { "the Khatma was not read in quarters" }
            // Home with the day in quarters, its first sitting two of them.
            shot("intro-home-quarters")
            // The parts after begin as before: no Khatma yet, no name.
            set { it.copy(khatma = null, settings = it.settings.copy(readerName = "")) }
            home()
        }

        // The Mushaf closed, for each reason (only the panel is shown).
        step("section 2", "home") {
            for ((name, status) in listOf(
                "closed-files" to MushafData.Status.Failed(MushafData.Reason.Files),
                "closed-drawing" to MushafData.Status.Failed(MushafData.Reason.Drawing),
            )) {
                compose.runOnUiThread { app.container.mushaf.showForTour(status) }
                shot(name)
            }
            compose.runOnUiThread { vm.openReader(1) }
            shot("closed-from-reader")
            compose.runOnUiThread { app.container.mushaf.showForTour(MushafData.Status.Ready) }
            home()
        }

        // No Khatma yet, then starting one: every way to say where you are.
        step("section 3", "plan") {
            // No Khatma yet, whichever parts ran before (the other language ends with one).
            set { it.copy(khatma = null) }
            home()
            shot("home-start")
            scrollTo(R.string.place_label)
            shot("home-start-bottom")
            home()
            compose.onNode(hasText(text(R.string.start_button)) and hasClickAction()).performScrollTo().performClick()
            waitFor { shown(R.string.plan_where) }
            shot("plan-new")
            compose.onNodeWithText(text(R.string.plan_by_juz)).performClick()
            shot("plan-new-juz")
            compose.onNodeWithText(text(R.string.plan_by_surah)).performClick()
            waitFor { has("plan-surahs") }
            shot("plan-new-surah-dialog")
            compose.onNodeWithText(index().surah(2).let { if (lang == "ar") it.ar else it.en }).performScrollTo().performClick()
            shot("plan-new-surah-chosen")
            compose.onNodeWithText(text(R.string.plan_by_page)).performClick()
            shot("plan-new-page")
            // A page past the last is said, not quietly taken as another (tester 218 #56).
            compose.onNodeWithTag("plan-page-field").performTextReplacement("700")
            waitFor { compose.onAllNodesWithTag("plan-page-range", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            shot("plan-new-page-range")
            compose.onNodeWithTag("plan-page-field").performTextReplacement("2")
            compose.waitForIdle()
            // Rattil's own calendar: this month, the next, a day chosen, then kept.
            compose.onNodeWithText(text(R.string.plan_pick_date)).performScrollTo().performClick()
            waitFor { has("calendar") }
            shot("plan-calendar")
            compose.onNodeWithTag("calendar-next").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("calendar-day-15").performClick()
            compose.waitForIdle()
            shot("plan-calendar-next")
            compose.onNodeWithTag("calendar-ok").performScrollTo().performClick()
            waitFor { !has("calendar") }
            // Half a juz' a day or more: in quarters or pages.
            compose.onNodeWithTag("split-quarters").performScrollTo()
            shot("plan-new-split")
            // Two Khatmas by the same date, sharing its days (owner, 11 Dec 2026).
            compose.onNodeWithTag("span-2").performScrollTo().performClick()
            compose.waitForIdle()
            shot("plan-new-span")
            // A number of the reader's own: «عدد آخر» opens − and + from four.
            compose.onNodeWithTag("span-other").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("span-stepper").performScrollTo()
            shot("plan-new-span-other")
            compose.onNodeWithTag("span-1").performScrollTo().performClick()
            compose.onNodeWithText(text(R.string.plan_mode_pace)).performScrollTo().performClick()
            shot("plan-new-pace")
            compose.onNodeWithText(text(R.string.plan_start)).performScrollTo()
            shot("plan-new-bottom")
            compose.onNodeWithTag("plan-hadith").performScrollTo()
            shot("plan-hadith")
            // Changes not saved: the way out asks first (tester 218 #48).
            compose.onNodeWithTag("top-back").performClick()
            waitFor { has("plan-leave-keep") }
            shot("plan-leave-dialog")
            compose.onNodeWithTag("plan-leave-keep").performClick()
            compose.waitForIdle()
            back()
        }

        // A Khatma in its days: fresh, part read, behind, overdue, done, without sittings.
        step("section 4", "home") {
                set { it.copy(khatma = fresh(), completed = emptyList(), settings = it.settings.copy(readerName = if (lang == "ar") "عبد الله" else "Abdullah")) }
            home()
            // For the store's art: no keyboard left over from the page before.
            if (keyboardShown()) compose.runOnUiThread {
                androidx.core.view.WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView)
                    .hide(androidx.core.view.WindowInsetsCompat.Type.ime())
            }
            waitFor(10_000) { !keyboardShown() }
            shot("home-reading")
            scrollTo(R.string.place_label)
            shot("home-reading-bottom")
            set { it.copy(khatma = fresh().copy(pagesDone = 46, dayMark = DayMark(today, 40))) }
            home()
            shot("home-part-read")
            set { it.copy(khatma = behind()) }
            home()
            shot("home-behind")
            // Behind, the missed days answered: the break from Home's card, its days, then paused.
            set { it.copy(khatma = behind().copy(gapAnswered = today)) }
            home()
            compose.onNodeWithTag("home-break").performScrollTo()
            shot("home-break")
            compose.onNodeWithTag("home-break").performClick()
            waitFor { has("break-dialog") }
            shot("home-break-dialog")
            compose.onNodeWithTag("break-7").performClick()
            waitFor { has("paused-card") }
            check(!has("home-break")) { "$prefix: the break still offered while paused" }
            shot("home-break-paused")
            set { it.copy(khatma = behind().copy(targetDay = today - 1)) }
            home()
            shot("home-overdue")
            set { it.copy(khatma = doneToday()) }
            home()
            shot("home-day-done")
            set { it.copy(khatma = fresh(), settings = it.settings.copy(sittings = false)) }
            home()
            shot("home-no-sittings")
            set { it.copy(settings = it.settings.copy(sittings = true)) }
            for ((name, look) in listOf("home-night" to Look.Night, "home-eink" to Look.EInk, "home-sepia" to Look.Sepia)) {
                set { it.copy(settings = it.settings.copy(look = look)) }
                home()
                shot(name)
            }
            set { it.copy(settings = it.settings.copy(look = Look.Paper)) }
        }

        // Coming back after a while: the greeting, the card rising, Home settled.
        step("welcome", "home") {
            set { it.copy(khatma = fresh().copy(pagesDone = 46, dayMark = DayMark(today, 40))) }
            welcome(listOf(500L to "welcome-1-greeting", 1_400L to "welcome-2-rising", 2_400L to "welcome-3-both", 4_000L to "welcome-4-settled"))
            for ((name, state) in listOf<Pair<String, (AppState) -> AppState>>(
                "welcome-streak" to { it.copy(khatma = fresh().copy(mode = PlanMode.DailyPortion, pace = 5, planStart = today - 6, planStartDone = 10, pagesDone = 40, daysDone = (today - 5 until today).toSet())) },
                "welcome-back" to { it.copy(khatma = behind()) },
                "welcome-back-long" to { it.copy(khatma = behind().copy(planStart = today - 12, startedOn = today - 12)) },
                "welcome-day-done" to { it.copy(khatma = doneToday()) },
                "welcome-no-khatma" to { it.copy(khatma = null) },
                "welcome-no-name" to { it.copy(khatma = fresh(), settings = it.settings.copy(readerName = "")) },
            )) {
                set(state)
                val away = if (name.startsWith("welcome-back-long")) 12 else if (name.startsWith("welcome-back")) 4 else 0
                welcome(listOf(2_400L to name), awayDays = away)
            }
            set { it.copy(khatma = fresh(), settings = it.settings.copy(readerName = if (lang == "ar") "عبد الله" else "Abdullah")) }
        }

        // The greeting stays on the right in both languages but reads in the app's own direction
        // (owner, build 216: in English "pages · the Isha sitting is next 7"). Back from a sitting
        // of seven pages, then after a while away with an Arabic name, in either language.
        step("greeting-order", "home") {
            val name = "عبد الله"
            set { it.copy(khatma = fresh().copy(mode = PlanMode.DailyPortion, pace = 35, planStartDone = 44, pagesDone = 44), settings = it.settings.copy(sittings = true, readerName = name)) }
            reader(45)
            for (page in 45..51) {
                turn(page)
                if (page == 51 || has("closing-card")) break
                waitFor(20_000) { has("mushaf-page-${page + 1}") }
            }
            greetingOrder({ compose.runOnUiThread { vm.back() } }, "greeting-order-reading") { line ->
                // The line under «تقبّل الله»: what was read comes first, "7 pages" in English
                // («٧ صفحات» in Arabic), its figure and its word.
                if (line == text(R.string.after_reading)) return@greetingOrder null
                val two = Regex("\\p{Nd}+|\\p{L}+").findAll(line).take(2).map { it.value }.toList()
                if (two.size == 2) two[0] to two[1] else null
            }
            home()
            val now = System.currentTimeMillis()
            compose.activity.getSharedPreferences("session", android.content.Context.MODE_PRIVATE).edit().putLong("lastSeen", now - 5 * 60 * 60 * 1000L).commit()
            greetingOrder({ compose.runOnUiThread { vm.arrive(now) } }, "greeting-order-name") { line ->
                text(R.string.welcome_hello).takeIf { line.contains(it) && line.contains(name) }?.let { it to name }
            }
            set { it.copy(khatma = fresh(), settings = it.settings.copy(readerName = if (lang == "ar") "عبد الله" else "Abdullah")) }
        }

        // Ramadan: the plan, a Khatma waiting for the month, the second of three under way.
        step("ramadan", "plan") {
            val month = dev.rattil.model.Ramadan.of(today)!!
            set { it.copy(khatma = null) }
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            // Outside the month, a new plan does not offer it at all.
            if (!month.isNow(today)) {
                check(compose.onAllNodesWithText(text(R.string.plan_mode_ramadan)).fetchSemanticsNodes().isEmpty()) { "Ramadan offered outside Ramadan" }
                shot("plan-no-ramadan")
                back()
                // A Ramadan plan already made keeps its panel, to be changed.
                set { it.copy(khatma = dev.rattil.model.Ramadan.first(month, 3, today)) }
                open(Screen.Plan)
                waitFor { shown(R.string.plan_where) }
                compose.onNodeWithText(text(R.string.plan_save)).performScrollTo()
            } else {
                compose.onNodeWithText(text(R.string.plan_mode_ramadan)).performScrollTo().performClick()
                compose.onNodeWithText(text(R.string.plan_start)).performScrollTo()
            }
            shot("plan-ramadan")
            // The month a day later, where the moon is sighted apart from Umm al-Qura.
            compose.onNodeWithText(text(R.string.ramadan_shift_later)).performScrollTo().performClick()
            compose.waitForIdle()
            shot("plan-ramadan-day-later")
            compose.onNodeWithText(text(R.string.ramadan_shift_none)).performScrollTo().performClick()
            back()
            set { it.copy(khatma = dev.rattil.model.Ramadan.first(month, 3, today)) }
            home()
            shot(if (today < month.first) "home-ramadan-waiting" else "home-ramadan")
            saveWidget("widget-ramadan", runBlocking { WidgetModel.load(compose.activity) })
            set { s ->
                val first = dev.rattil.model.Plans.finishBy(today - 3, today + 7).copy(
                    series = dev.rattil.model.Series(3, 2, today + 17),
                    pagesDone = 200,
                    planStartDone = 0,
                )
                s.copy(khatma = first)
            }
            home()
            shot("home-ramadan-second")
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            compose.onNodeWithText(text(R.string.plan_save)).performScrollTo()
            shot("plan-ramadan-running")
            back()
            set { it.copy(khatma = dev.rattil.model.Plans.finishBy(today + 1, today + 15).copy(series = dev.rattil.model.Series(2, 2, today + 15))) }
            home()
            shot("home-next-tomorrow")

            // Set ahead from mid-Sha'ban: the Khatma under way goes on, Ramadan's plan waits for
            // its day (not while Ramadan is under way, when it begins at once).
            if (!month.isNow(today)) {
                set { it.copy(khatma = fresh(), ramadanAhead = dev.rattil.model.RamadanAhead(month.year, 2)) }
                home()
                waitFor { has("ramadan-ahead") }
                compose.onNodeWithTag("ramadan-ahead").performScrollTo()
                shot("home-ramadan-ahead")
                open(Screen.Plan)
                waitFor { has("plan-ramadan-ahead") }
                compose.onNodeWithTag("plan-ramadan-ahead").performScrollTo()
                shot("plan-ramadan-ahead")
                compose.onNodeWithTag("plan-ramadan-cancel").performScrollTo().performClick()
                waitFor { runBlocking { store().state.first() }.ramadanAhead == null }
                home()
                check(!has("ramadan-ahead")) { "Ramadan's plan still shown after it was taken back" }
                set { it.copy(khatma = fresh()) }
            }
        }

        // Two Khatmas of the reader's own by one date: the first under way, then the second
        // waiting for tomorrow, and the plan with it, the date being the span's last day.
        step("span", "plan") {
            set { it.copy(khatma = dev.rattil.model.Spans.first(today - 3, today + 26, 2).copy(pagesDone = 160, planStartDone = 0)) }
            home()
            shot("home-span")
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            compose.onNodeWithTag("plan-span").performScrollTo()
            shot("plan-span-running")
            back()
            // A span of five, set before the presets were one to three: «عدد آخر» with its five.
            set { it.copy(khatma = dev.rattil.model.Spans.first(today - 3, today + 26, 5).copy(pagesDone = 60, planStartDone = 0)) }
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            compose.onNodeWithTag("span-stepper").performScrollTo()
            shot("plan-span-five")
            back()
            set { s -> s.copy(khatma = dev.rattil.model.Ramadan.next(dev.rattil.model.Spans.first(today - 10, today + 19, 2), today)) }
            home()
            shot("home-span-next-tomorrow")
            saveWidget("widget-span-waiting", runBlocking { WidgetModel.load(compose.activity) })
        }

        // A daily pace, in pages.
        step("pace", "plan") {
            set { it.copy(khatma = fresh().copy(mode = PlanMode.DailyPortion, pace = 10)) }
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            shot("plan-pace-pages")
            back()
        }

        // Two sittings (after Fajr and Isha), and a reminder at a chosen time without sittings.
        step("sittings", "settings") {
            set { it.copy(khatma = fresh(), settings = it.settings.copy(sittingPrayers = listOf(dev.rattil.model.Prayer.Fajr, dev.rattil.model.Prayer.Isha))) }
            home()
            shot("home-two-sittings")
            open(Screen.SettingsPage(dev.rattil.ui.settings.SettingsPart.Day))
            waitFor { has("settings-page-day") }
            compose.onNodeWithText(text(R.string.settings_sittings_after)).performScrollTo()
            compose.onRoot().performTouchInput { swipeUp() }
            shot("settings-two-sittings")
            back()
            set { it.copy(settings = it.settings.copy(sittingPrayers = dev.rattil.model.Prayer.entries, sittings = false, reminders = true, reminderMinute = 21 * 60)) }
            open(Screen.SettingsPage(dev.rattil.ui.settings.SettingsPart.Day))
            waitFor { has("settings-page-day") }
            compose.onNodeWithText(text(R.string.settings_reminder_time)).performScrollTo()
            compose.onRoot().performTouchInput { swipeUp() }
            shot("settings-reminder-time")
            back()
            // At times of the reader's own: the beads carry the times, Settings lists them.
            set { it.copy(settings = it.settings.withMode(dev.rattil.model.ReadingMode.Times).copy(sittingTimes = listOf(7 * 60, 14 * 60, 21 * 60), reminders = false, reminderMinute = null)) }
            // For the store's art: the question about reminders answered ("Not now"), so Home is itself.
            compose.runOnUiThread { vm.answerRemind(false) }
            home()
            shot("home-times")
            open(Screen.SettingsPage(dev.rattil.ui.settings.SettingsPart.Day))
            waitFor { has("settings-page-day") }
            compose.onNodeWithTag("time-add").performScrollTo()
            shot("settings-times")
            back()
            set { it.copy(settings = it.settings.withMode(dev.rattil.model.ReadingMode.Prayers).copy(reminders = false, reminderMinute = null)) }
        }

        // The record: three Khatmas, two of which kept count, and the reader's own reading.
        step("record", "record") {
            fun log(from: Long, to: Long) = (from..to).filter { it % 5 != 0L }.associateWith { 15 + (it % 9).toInt() }
            set {
                it.copy(
                    khatma = fresh().copy(log = log(today - 20, today - 1)),
                    completed = listOf(
                        CompletedKhatma(today - 200, today - 141, it.settings.readerName, AppIcon.Emerald),
                        CompletedKhatma(today - 130, today - 91, it.settings.readerName, AppIcon.Gold, daysRead = 38, longestStreak = 21, plannedDays = 40),
                        CompletedKhatma(today - 80, today - 51, it.settings.readerName, AppIcon.Oxblood, daysRead = 24, longestStreak = 18, plannedDays = 30, log = log(today - 80, today - 51)),
                    ),
                    readingTimes = (0L..6L).associate { d -> (today - d) to listOf(5 * 60 + 10, 21 * 60) },
                    secondsPerPage = 84f,
                )
            }
            open(Screen.History)
            waitFor { has("history") }
            shot("history-record")
            compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag("history-letter-3"))
            shot("history-story")
            compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag("history-hadith"))
            shot("history-hadith")
            back()
            // Before the first seal: the record holds the reader's own reading.
            set { it.copy(completed = emptyList()) }
            home()
            shot("home-reading-row")
            open(Screen.History)
            waitFor { has("reading") }
            shot("history-reading-only")
            back()
            set { it.copy(khatma = fresh().copy(log = emptyMap()), readingTimes = emptyMap(), secondsPerPage = null) }

            // After an update: what is new, once.
            compose.runOnUiThread { vm.whatsNew = true }
            home()
            waitFor { has("whats-new") }
            shot("home-whats-new")
            compose.runOnUiThread { vm.whatsNew = false }

            // The phone held reminders back this week: how to let them through, once.
            compose.runOnUiThread { vm.remindersHeld = true }
            home()
            waitFor { has("reminders-held") }
            compose.onNodeWithTag("reminders-held").performScrollTo()
            shot("home-reminders-held")
            compose.runOnUiThread { vm.remindersHeld = false }


            // Larger words: where their size is chosen, said once to a reader who keeps enlarging pages.
            compose.runOnUiThread { vm.largePrint = true }
            home()
            waitFor { has("large-print") }
            compose.onNodeWithTag("large-print").performScrollTo()
            shot("home-large-print")
            compose.runOnUiThread { vm.largePrint = false }

            // After the first sealed Khatma: a quiet word on passing Rattil on, once, and "Later" puts it off.
            set { it.copy(invite = dev.rattil.model.Invite.Due) }
            home()
            waitFor { has("invite-notice") }
            compose.onNodeWithTag("invite-notice").performScrollTo()
            shot("home-invite")
            compose.onNodeWithTag("notice-later").performScrollTo().performClick()
            waitFor { !has("invite-notice") }
            check(runBlocking { app.container.store.state.first() }.invite == dev.rattil.model.Invite.PutOff) { "$prefix: «Later» did not put the invitation off" }
            set { it.copy(invite = null) }

            // Read on paper: one tap, and the day can be taken back.
            home()
            compose.onNodeWithTag("paper").performScrollTo()
            shot("home-paper")
            compose.onNodeWithTag("paper").performClick()
            waitFor { has("paper-undo") }
            compose.onNodeWithTag("paper-undo").performScrollTo()
            shot("home-paper-done")
            compose.onNodeWithTag("paper-undo").performClick()
            waitFor { has("paper") }
            set { it.copy(khatma = fresh()) }
        }

        // The widgets in those states.
        step("section 5", "widgets") {
            for ((name, khatma) in listOf("widget-start" to null, "widget-reading" to fresh(), "widget-part-read" to fresh().copy(pagesDone = 46, dayMark = DayMark(today, 40)), "widget-done" to doneToday())) {
                set { it.copy(khatma = khatma) }
                saveWidget(name, runBlocking { WidgetModel.load(compose.activity) })
            }
        }

        // Editing the plan, and ending the Khatma (not confirmed).
        step("section 6", "plan") {
            set { it.copy(khatma = fresh()) }
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            shot("plan-edit")
            compose.onNodeWithText(text(R.string.plan_end)).performScrollTo()
            compose.onRoot().performTouchInput { swipeUp() }
            shot("plan-edit-bottom")
            compose.onNodeWithText(text(R.string.plan_end)).performClick()
            shot("plan-end-dialog")
            compose.onNodeWithText(text(R.string.plan_end_keep)).performClick()
            // A break: the choice, Home while it lasts, and back to the plan before its end.
            compose.onNodeWithTag("plan-pause").performScrollTo()
            shot("plan-pause")
            compose.onNodeWithTag("pause-7").performClick()
            waitFor { has("paused-card") }
            check(runBlocking { store().state.first() }.khatma?.pausedOn(today) == true) { "the break did not start" }
            shot("home-paused")
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            compose.onNodeWithTag("plan-pause").performScrollTo()
            shot("plan-paused")
            compose.onNodeWithTag("plan-resume").performClick()
            waitFor { !has("paused-card") }
            check(runBlocking { store().state.first() }.khatma?.pausedOn(today) == false) { "resume did not end the break" }
        }

        // The index: surahs, juz', a search.
        step("section 7", "index") {
            open(Screen.Index)
            shot("index-surahs")
            compose.onNodeWithText(text(R.string.tab_juz)).performClick()
            shot("index-juz")
            compose.onNodeWithText(text(R.string.tab_surahs)).performClick()
            compose.onNode(hasSetTextAction()).performTextInput(if (lang == "ar") "يس" else "yasin")
            shot("index-search")
            compose.onNode(hasSetTextAction()).performTextClearance()
            compose.onNode(hasSetTextAction()).performTextInput("zzz")
            shot("index-search-nothing")
            back()
        }

        // Habits: the minutes on the card, missed days asked about, one page now and its card,
        // the line on the way back from the reader, and a suggestion from when the reader reads.
        step("habits", "home") {
            fun readOn(k: Khatma, pages: Int, day: Long): Khatma {
                var x = k
                repeat(pages) { x = x.markRead(x.pagesDone + 1, day) }
                return x
            }
            // Three days missed: share them out or add them on; "one page now" under the button.
            val missed = readOn(dev.rattil.model.Plans.finishBy(today - 4, today + 25, 41), 21, today - 4)
            set { it.copy(khatma = missed, secondsPerPage = 75f, settings = it.settings.copy(sittings = true)) }
            home()
            waitFor { has("gap-notice") }
            compose.onNodeWithTag("gap-notice").performScrollTo()
            // For the store's art, on the 7-inch: on until the sky's words have left the screen and
            // the card stands under the status bar.
            if (compose.activity.resources.configuration.smallestScreenWidthDp in 560..700) {
                val on = (if (lang == "ar") 146 else 106) * compose.activity.resources.displayMetrics.density
                compose.onNode(hasScrollAction() and SemanticsMatcher("holds the gap notice") { holdsGap(it) })
                    .fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!.let { by -> compose.runOnUiThread { by(0f, on) } }
                compose.waitForIdle()
                // The status bar's Wi-Fi without its "!": the connection checked, and the icon given time to follow.
                for (i in 1..60) {
                    val net = android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("dumpsys connectivity")).bufferedReader().use { it.readText() }
                    if (Regex("Transports: WIFI Capabilities: [^ ]*\\bVALIDATED\\b").containsMatchIn(net)) break
                    Thread.sleep(2_000)
                }
                Thread.sleep(8_000)
            }
            shot("home-gap")
            // After a long absence, going on at the usual portion comes first.
            set { it.copy(khatma = readOn(dev.rattil.model.Plans.finishBy(today - 10, today + 49, 41), 10, today - 10)) }
            waitFor { has("gap-notice") }
            compose.onNodeWithTag("gap-notice").performScrollTo()
            shot("home-gap-long")
            // Answered: the days added on.
            set { it.copy(khatma = missed) }
            compose.onNodeWithTag("gap-notice").performScrollTo()
            compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("gap-notice")))[1].performClick()
            compose.waitForIdle()
            shot("home-gap-answered")
            // One page now: its card once the page is read. The missed days answered first: while
            // Home asks about them, "one page now" waits.
            set { it.copy(khatma = missed.copy(gapAnswered = today)) }
            compose.onNodeWithTag("one-page").performScrollTo().performClick()
            val page = missed.pagesDone + 1
            waitFor(30_000) { has("mushaf-page-$page") }
            turn(page)
            waitFor(10_000) { has("closing-card") }
            shot("reader-one-page")
            // Back to Home: «تقبّل الله» and what was read, for a moment.
            compose.mainClock.autoAdvance = false
            try {
                compose.runOnUiThread { vm.back() }
                compose.mainClock.advanceTimeBy(1_400)
                shot("home-after-reading")
            } finally {
                compose.mainClock.autoAdvance = true
                compose.runOnUiThread { vm.welcomed() }
                compose.waitForIdle()
            }
            // Reading after Fajr and at night only, a week long: drop the Dhuhr sitting?
            val times = (1L..7L).associate { today - it to listOf(7 * 60, 21 * 60 + 30) }
            set { it.copy(khatma = fresh(), readingTimes = times, hintAnswered = null) }
            waitFor { has("hint-notice") }
            compose.onNodeWithTag("hint-notice").performScrollTo()
            shot("home-hint")
            set { it.copy(readingTimes = emptyMap(), secondsPerPage = null) }
            // Read past the day's portion (Ahead, owner 20 Dec 2026): 40 pages past a day of 19
            // with the finish 29 days off. Keep the date (18 a day), or the 19 and two days sooner.
            val readingDay = dev.rattil.ui.today(runBlocking { store().state.first() }.settings)
            val ahead = readOn(dev.rattil.model.Plans.finishBy(readingDay, readingDay + 29, 41), 59, readingDay)
            set { it.copy(khatma = ahead) }
            home()
            waitFor { has("ahead-notice") }
            compose.onNodeWithTag("ahead-notice").performScrollTo()
            shot("home-ahead")
            compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("ahead-notice")))[1].performClick()
            waitFor { !has("ahead-notice") }
            val sooner = runBlocking { store().state.first() }.khatma!!
            check(sooner.targetDay == readingDay + 27) { "$prefix: finishing sooner left the finish ${sooner.targetDay - readingDay} days off" }
            check(sooner.portion(readingDay).goal == 19 && sooner.portion(readingDay).done) { "$prefix: finishing sooner changed today's portion" }
            shot("home-ahead-answered")
        }

        // The Mushaf's words at each size, a surah opening on the page (106) and one of verses (76),
        // the top and the foot of the page, and the controls with the size's own row.
        step("text sizes", "reader") {
            set { it.copy(khatma = fresh()) }
            for (step in 0 until dev.rattil.model.TextSteps.COUNT) {
                set { it.copy(settings = it.settings.copy(textStep = step, mushafView = dev.rattil.model.MushafView.Flowing)) }
                for (page in listOf(1, 76, 106)) {
                    reader(page)
                    shot("size-$step-page-$page")
                    if (step > 0) {
                        repeat(3) { compose.onNodeWithTag("large-page-$page").performTouchInput { swipeUp() } }
                        shot("size-$step-page-$page-foot")
                    }
                }
                compose.onNodeWithTag("reader-page-106").performTouchInput { click(center) }
                waitFor { has("text-size") }
                shot("size-$step-controls")
                home()
            }
            set { it.copy(settings = it.settings.copy(textStep = 0, mushafView = null)) }
        }

        // Search: empty, words, a reference, nothing found; an ayah opened and lit on its page;
        // and search from the reader's controls.
        step("search", "search") {
            set { it.copy(khatma = fresh()) }
            home()
            // At large text Home may be scrolled down from the step before: back up to the header.
            compose.onNodeWithTag("home-search").performScrollTo().performClick()
            waitFor { has("search-field") }
            shot("search-empty")
            val field = compose.onNodeWithTag("search-field")
            field.performTextInput("الصلاة")
            waitFor(20_000) { has("search-result") }
            Thread.sleep(800)
            shot("search-words")
            field.performTextClearance()
            field.performTextInput(if (lang == "ar") "٢:٢٥٥" else "2:255")
            waitFor { compose.onAllNodesWithTag("search-result").fetchSemanticsNodes().size == 1 }
            shot("search-reference")
            field.performTextClearance()
            field.performTextInput("ززززز")
            waitFor { !has("search-result") && shown(R.string.search_none) }
            shot("search-nothing")
            field.performTextClearance()
            field.performTextInput("2:255")
            waitFor { has("search-result") }
            compose.mainClock.autoAdvance = false
            try {
                compose.onNodeWithTag("search-result").performClick()
                var tries = 0
                while (!has("mushaf-page-42") && tries++ < 200) {
                    compose.mainClock.advanceTimeBy(50)
                    Thread.sleep(20)
                }
                compose.mainClock.advanceTimeBy(1_200)
                shot("reader-ayah-lit")
            } finally {
                compose.mainClock.autoAdvance = true
                compose.waitForIdle()
            }
            compose.onNodeWithTag("reader-page-42").performTouchInput { click(center) }
            waitFor { has("reader-search") }
            compose.onNodeWithTag("reader-search").performClick()
            waitFor { has("search-field") }
            shot("search-from-reader")
            home()
        }

        // The reader's own screens: the controls, the night dimmer.
        step("section 8", "reader") {
            reader(50)
            compose.onNodeWithTag("reader-page-50").performTouchInput { click(center) }
            waitFor { has("reader-bar") }
            shot("reader-controls")
            set { it.copy(settings = it.settings.copy(dim = 0.5f)) }
            shot("reader-controls-dimmed")
            set { it.copy(settings = it.settings.copy(dim = 0f)) }
            compose.onNodeWithTag("reader-page-50").performTouchInput { click(center) }
            waitFor { !has("reader-bar") }
            // Two fingers enlarge the page; a double tap gives it back.
            compose.onNodeWithTag("reader-page-50").performTouchInput {
                pinch(center - Offset(40f, 0f), center - Offset(260f, 0f), center + Offset(40f, 0f), center + Offset(260f, 0f), 400)
            }
            compose.waitForIdle()
            shot("reader-zoomed")
            compose.onNodeWithTag("reader-page-50").performTouchInput { doubleClick(center) }
            compose.waitForIdle()
            // An ayah held: its meaning, in every language and text size (audit, 14 Dec 2026).
            if (dev.rattil.BuildConfig.MEANING) {
                compose.onNodeWithTag("reader-page-50").performTouchInput { longClick(center) }
                waitFor { has("meaning-sheet") }
                compose.waitForIdle()
                shot("reader-meaning")
                compose.onNodeWithTag("meaning-close").performClick()
                waitFor { !has("meaning-sheet") }
            }
            home()
        }

        // «توقفتُ هنا»: the ribbon of where the reader stopped (owner, 31 Dec 2026), in both readers.
        if (dev.rattil.BuildConfig.MEANING) step("section 8b", "ribbon") {
            fun saved() = runBlocking { store().state.first() }
            // Set straight in the store: the bot's own set() starts with no ribbon.
            fun change(f: (Settings) -> Settings) {
                runBlocking { store().update { s -> s.copy(settings = f(s.settings)) } }
                val want = saved().settings
                waitFor { vm.state.value?.settings == want }
                compose.waitForIdle()
                Thread.sleep(400)
                compose.waitForIdle()
            }
            val before = saved().settings
            try {
                set { it.copy(khatma = fresh().copy(mode = PlanMode.DailyPortion, pace = 20, quarters = false, planStartDone = 41, pagesDone = 41)) }
                val place = saved().khatma!!.nextPage
                val done = saved().khatma!!.pagesDone
                check(place != 50) { "$prefix: the ribbon step needs a Khatma whose place is not page 50" }
                for ((view, step) in listOf(dev.rattil.model.MushafView.Printed to 0) + (0 until dev.rattil.model.TextSteps.COUNT).map { dev.rattil.model.MushafView.Flowing to it }) {
                    val name = if (view == dev.rattil.model.MushafView.Printed) "printed" else "size-$step"
                    change { it.copy(mushafView = view, textStep = step, look = Look.Paper) }
                    reader(50)
                    compose.onNodeWithTag("reader-page-50").performTouchInput { longClick(center) }
                    waitFor { has("meaning-sheet") && has("ribbon-set") }
                    compose.waitForIdle()
                    shot("ribbon-$name-sheet")
                    compose.onNodeWithTag("ribbon-set").performClick()
                    waitFor { !has("meaning-sheet") }
                    val set = vm.ribbon
                    check(set != null && set.byHand && set.page == 50) { "$prefix $name: «I stopped here» put no ribbon on page 50 ($set)" }
                    // TalkBack hears it on its page.
                    val spoken = compose.onNodeWithTag("mushaf-page-50").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty()
                    check(text(R.string.a11y_ribbon).substringBefore("%").trim() in spoken) { "$prefix $name: the page does not say its ribbon: $spoken" }
                    shot("ribbon-$name")
                    home()
                    check(vm.ribbon == set) { "$prefix $name: leaving the page moved the ribbon (${vm.ribbon})" }
                    if (step == 0) shot("ribbon-$name-home")
                    // Home's card opens the page it names: the ribbon's, not the Khatma's next one.
                    compose.runOnUiThread { vm.openReader(place, goingOn = true) }
                    waitFor(30_000) { has("reader-page-50") && has("mushaf-page-50") }
                    Thread.sleep(600)
                    compose.waitForIdle()
                    shot("ribbon-$name-opened")
                    if (view == dev.rattil.model.MushafView.Printed || step == 2) {
                        for (look in listOf(Look.Sepia, Look.Night, Look.EInk, Look.Auto)) {
                            change { it.copy(look = look) }
                            shot("ribbon-$name-${look.name.lowercase()}")
                        }
                        change { it.copy(look = Look.Paper) }
                    }
                    // The index and "one page now" open what they were asked for.
                    home()
                    compose.runOnUiThread { vm.openReader(place) }
                    waitFor(30_000) { has("reader-page-$place") && has("mushaf-page-$place") }
                    home()
                    compose.runOnUiThread { vm.openReader(place, onePage = true, goingOn = true) }
                    waitFor(30_000) { has("reader-page-$place") && has("mushaf-page-$place") }
                    home()
                    // The same ayah's button takes it off.
                    check(vm.ribbon == set) { "$prefix $name: opening elsewhere lost the ribbon" }
                    compose.runOnUiThread { vm.open(Screen.Search) }
                    waitFor { has("search-field") }
                    compose.runOnUiThread { vm.openAyah(set!!.surah, set.ayah) }
                    waitFor(30_000) { has("mushaf-page-50") }
                    home()
                    compose.runOnUiThread { vm.toggleRibbon(50, set!!.surah, set.ayah) }
                    compose.waitForIdle()
                    check(vm.ribbon == null) { "$prefix $name: the ribbon did not come off" }
                }
                // Taken off by hand, from the sheet.
                change { it.copy(mushafView = dev.rattil.model.MushafView.Printed, textStep = 0) }
                reader(50)
                compose.onNodeWithTag("reader-page-50").performTouchInput { longClick(center) }
                waitFor { has("ribbon-set") }
                compose.onNodeWithTag("ribbon-set").performClick()
                waitFor { !has("meaning-sheet") }
                compose.onNodeWithTag("reader-page-50").performTouchInput { longClick(center) }
                waitFor { has("ribbon-remove") }
                compose.waitForIdle()
                shot("ribbon-remove")
                compose.onNodeWithTag("ribbon-remove").performClick()
                waitFor { has("ribbon-set") }
                check(vm.ribbon == null) { "$prefix: the sheet did not take the ribbon off (${vm.ribbon})" }
                compose.onNodeWithTag("meaning-close").performClick()
                waitFor { !has("meaning-sheet") }
                home()
                check(saved().khatma?.pagesDone == done) { "$prefix: the ribbon counted as reading (${saved().khatma?.pagesDone}, was $done)" }
                // Read past, it goes.
                compose.runOnUiThread { vm.toggleRibbon(50, 2, 285) }
                compose.runOnUiThread { vm.openReader(place, goingOn = true) }
                waitFor(30_000) { has("mushaf-page-50") && has("reader-page-50") }
                turn(50)
                waitFor(20_000) { has("reader-page-51") }
                check(vm.ribbon == null) { "$prefix: read past, the ribbon stayed (${vm.ribbon})" }
                home()
                // The Khatma's place moved: it goes.
                compose.runOnUiThread { vm.toggleRibbon(50, 2, 285) }
                compose.runOnUiThread { vm.moveKhatma(100) }
                waitFor { vm.ribbon == null }
            } finally {
                home()
                set { it.copy(settings = before) }
            }
        }

        // The quiet cards, each set up to land on one turn.
        step("section 9", "reader") {
            // A sitting done is a word in the margin, its star filling, not a card (design pass, 11 Dec 2026).
            card("margin-sitting", fresh().copy(mode = PlanMode.DailyPortion, pace = 5, planStartDone = 44, pagesDone = 44), sittings = true, tag = "margin-moment")
            card("card-day", fresh().copy(mode = PlanMode.DailyPortion, pace = 1, planStartDone = 44, pagesDone = 44), sittings = false)
            card("card-juz", fresh().copy(mode = PlanMode.DailyPortion, pace = 30, planStartDone = 20, pagesDone = 20), sittings = false)
            card("card-streak", fresh().copy(mode = PlanMode.DailyPortion, pace = 1, planStartDone = 44, pagesDone = 44, daysDone = setOf(today - 1, today - 2)), sittings = false)
            // Past the day's portion (Ahead, owner 20 Dec 2026): a card at the end of each stretch the
            // size of the reader's sittings (here the day, one page); "no more stops" reads on
            // without them until the reader leaves.
            val readingDay = dev.rattil.ui.today(runBlocking { store().state.first() }.settings)
            val pastDay = fresh().copy(
                mode = PlanMode.DailyPortion, pace = 1, planStart = readingDay, planStartDone = 44, pagesDone = 45,
                dayMark = DayMark(readingDay, 44), daysDone = setOf(readingDay),
            )
            card("card-extra", pastDay, sittings = false)
            set { it.copy(khatma = pastDay, settings = it.settings.copy(sittings = false)) }
            reader(46)
            turn(46)
            waitFor(20_000) { has("closing-card") && has("ahead-no-stops") }
            compose.onNodeWithTag("ahead-no-stops").performClick()
            waitFor(10_000) { !has("closing-card") && has("mushaf-page-47") }
            turn(47)
            compose.mainClock.advanceTimeBy(2_000)
            check(!has("closing-card")) { "$prefix: a card came after no more stops" }
            check(runBlocking { store().state.first() }.khatma?.pagesDone == 47) { "$prefix: reading on with no more stops was not counted" }
            home()
            // Read in quarters: the Fajr sitting holds quarters 17 and 18 and ends partway down
            // page 46, at the sign of the 19th. Its end marked there; reading on goes back to
            // that sign, the 19th quarter's first ayah lit.
            val quarters = fresh().copy(
                mode = PlanMode.DailyPortion, pace = 20, quarters = true, planStartDone = 41, pagesDone = 45, dayMark = DayMark(today, 41),
            )
            set { it.copy(khatma = quarters, settings = it.settings.withMode(dev.rattil.model.ReadingMode.Prayers).copy(sittingPrayers = dev.rattil.model.Prayer.entries)) }
            home()
            shot("home-quarters")
            compose.runOnUiThread { vm.open(Screen.Reader(46)) }
            waitFor(30_000) { has("mushaf-page-46") }
            shot("reader-quarter-ends")
            turn(46)
            waitFor(20_000) { has("closing-card") }
            shot("card-sitting-quarters")
            compose.onNodeWithText(text(R.string.moment_continue)).performClick()
            waitFor(10_000) { !has("closing-card") && has("reader-page-46") }
            compose.mainClock.advanceTimeBy(900)
            shot("reader-quarter-begins")
            home()
            // Each page of a sitting read fills its star a little at the page's foot: the Fajr
            // sitting holds pages 45 to 48, one read, and page 46 is open.
            val steps = fresh().copy(mode = PlanMode.DailyPortion, pace = 20, quarters = false, planStartDone = 44, pagesDone = 45, dayMark = DayMark(today, 44))
            set { it.copy(khatma = steps, settings = it.settings.withMode(dev.rattil.model.ReadingMode.Prayers).copy(sittingPrayers = dev.rattil.model.Prayer.entries)) }
            home()
            compose.runOnUiThread { vm.open(Screen.Reader(46)) }
            waitFor(30_000) { has("mushaf-page-46") && has("step-star") }
            compose.mainClock.advanceTimeBy(900)
            shot("reader-sitting-step")
            home()
            // Left partway through that sitting: its page is marked by itself, and going on opens
            // there with a word at the foot (owner, 31 Dec 2026).
            check(vm.ribbon == dev.rattil.model.Ribbon(46)) { "$prefix: leaving mid-sitting did not mark page 46 (${vm.ribbon})" }
            compose.mainClock.autoAdvance = false
            try {
                compose.runOnUiThread { vm.openReader(46, goingOn = true) }
                var tries = 0
                while (!(has("mushaf-page-46") && has("reader-greeting")) && tries++ < 300) {
                    compose.mainClock.advanceTimeBy(50)
                    Thread.sleep(20)
                }
                check(has("reader-greeting")) { "$prefix: no word at the foot of the page marked by itself" }
                compose.mainClock.advanceTimeBy(900)
                shot("ribbon-page-marked")
                compose.mainClock.advanceTimeBy(8_000)
                check(!has("reader-greeting")) { "$prefix: the word at the marked page's foot stayed" }
            } finally {
                compose.mainClock.autoAdvance = true
                compose.waitForIdle()
            }
            home()
            // A reminder's tap: a word of welcome at the foot of the page it opens, for a while.
            greeting("reader-greeting", 46, dev.rattil.ui.reader.Greeting.Sitting)
            greeting("reader-greeting-away", 46, dev.rattil.ui.reader.Greeting.Away)
        }

        // The end: the last page, its card, the letter folding and sealed, the record.
        step("section 10", "record") {
            set {
                it.copy(
                    khatma = fresh().copy(
                        mode = PlanMode.DailyPortion, pace = 5, planStartDone = 603, pagesDone = 603, startedOn = today - 40,
                        intention = if (lang.startsWith("ar")) "أن أختمه قبل رمضان" else "To finish it before Ramadan",
                    ),
                    completed = listOf(CompletedKhatma(today - 120, today - 61, it.settings.readerName, AppIcon.Gold)),
                    settings = it.settings.copy(sittings = false),
                )
            }
            reader(604)
            shot("last-page")
            // Turned past it: no card. The last line holds a soft light for a breath, the words give
            // way to the paper, and the letter rises (design pass, 11 Dec 2026).
            compose.mainClock.autoAdvance = false
            try {
                turn(604)
                compose.mainClock.advanceTimeBy(1_100)
                shot("khatma-end-light")
                check(!has("closing-card")) { "$prefix: a card came at the Khatma's end" }
                compose.mainClock.advanceTimeBy(1_600)
            } finally {
                compose.mainClock.autoAdvance = true
            }
            waitFor { has("completion") }
            shot("letter-rising")
            compose.mainClock.advanceTimeBy(2_900)
            shot("letter-signing")
            compose.mainClock.advanceTimeBy(2_000)
            shot("letter-signed")
            // At every text size the signature sits on the paper, not below its edge.
            run {
                // Positions, not bounds: bounds in root are clipped by the paper itself. The sheet is
                // drawn twice (the halves that fold), laid out alike, so the first of each will do.
                val sheet = compose.onAllNodesWithTag("letter", useUnmergedTree = true)[0].fetchSemanticsNode()
                val sign = compose.onAllNodesWithTag("letter-colophon", useUnmergedTree = true)[0].fetchSemanticsNode()
                val sheetBottom = sheet.positionInRoot.y + sheet.size.height
                val signBottom = sign.positionInRoot.y + sign.size.height
                check(signBottom <= sheetBottom + 1f) { "$prefix: the letter's signature runs off the paper ($signBottom > $sheetBottom)" }
            }
            compose.mainClock.advanceTimeBy(3_400)
            shot("letter-folded")
            compose.mainClock.advanceTimeBy(1_000)
            shot("letter-envelope")
            compose.mainClock.advanceTimeBy(1_000)
            shot("letter-flap")
            compose.mainClock.advanceTimeBy(4_000)
            shot("letter-sealed")
            // Every line under the envelope is above the buttons (English on a phone lost the dates'
            // second line, 31 Dec 2026). Large text scrolls.
            if (compose.activity.resources.configuration.fontScale <= 1f) {
                val days = compose.onNodeWithTag("completion-days").fetchSemanticsNode()
                val read = compose.onNodeWithTag("letter-read").fetchSemanticsNode()
                check(days.positionInRoot.y + days.size.height <= read.positionInRoot.y) { "$prefix: the finish screen's last line is cut by the buttons" }
            }
            set { it.copy(settings = it.settings.copy(sittings = true)) }
            home()
            open(Screen.History)
            waitFor { has("history") }
            shot("history")
            // At large text the first Khatma's row may be below the fold, not yet laid out.
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("history-letter-1"))
            compose.onNodeWithTag("history-letter-1").performClick()
            waitFor { has("letter-screen") }
            shot("letter-envelope-sealed")
            compose.mainClock.advanceTimeBy(1_300)
            shot("letter-seal-broken")
            compose.mainClock.advanceTimeBy(1_400)
            shot("letter-coming-out")
            compose.mainClock.advanceTimeBy(4_000)
            shot("letter-reopened")
            back()
            back()
        }

        // The Khatma's intention: optional, and said so beside its title (owner, 7 Dec 2026).
        step("intention", "plan") {
            set { it.copy(khatma = fresh()) }
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            compose.onNodeWithTag("plan-intention").performScrollTo()
            shot("plan-intention-empty")
            compose.onNodeWithTag("plan-intention-field").performTextInput(
                if (lang.startsWith("ar")) "أن أختمه قبل رمضان، وأهب ثوابه لوالديّ" else "To finish it before Ramadan, its reward for my parents",
            )
            compose.onNodeWithTag("plan-intention").performScrollTo()
            shot("plan-intention")
            back()
        }

        // The reader's own words in the other language read in their own direction (owner, build
        // 216): typed into the intention, and on the letter, where an Arabic intention's full stop
        // stays at its end in the English app (and an English one's in the Arabic app).
        step("direction-intention", "plan") {
            val other = if (lang == "ar") "To finish it before Ramadan." else "أن أختمه قبل رمضان."
            set { it.copy(khatma = fresh()) }
            open(Screen.Plan)
            waitFor { shown(R.string.plan_where) }
            compose.onNodeWithTag("plan-intention-field").performScrollTo().performTextInput(other)
            waitFor { layoutOf(compose.onNodeWithTag("plan-intention-field").fetchSemanticsNode())?.layoutInput?.text?.text == other }
            shot("direction-intention-field")
            val typed = TextAudit.drawn(compose.onNodeWithTag("plan-intention-field").fetchSemanticsNode())?.getParagraphDirection(0)
            val want = if (lang == "ar") ResolvedTextDirection.Ltr else ResolvedTextDirection.Rtl
            check(typed == want) { "$prefix: «$other» typed into the intention lies $typed, $want expected" }
            back()
        }
        step("direction-letter", "record") {
            val other = if (lang == "ar") "To finish it before Ramadan." else "أن أختمه قبل رمضان."
            set { it.copy(completed = listOf(CompletedKhatma(today - 40, today - 1, it.settings.readerName, AppIcon.Gold, intention = other))) }
            open(Screen.Letter(1))
            waitFor(20_000) { compose.onAllNodesWithTag("letter-intention", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            shot("direction-letter")
            val node = compose.onNodeWithTag("letter-intention", useUnmergedTree = true).fetchSemanticsNode()
            val line = node.config[SemanticsProperties.Text].joinToString("") { it.text }
            // Its first word, then its full stop: left to right for English, right to left for Arabic.
            val first = Regex("\\p{L}+").find(line)?.value ?: error("$prefix: no words in «$line»")
            readsInOrder(node, line, first, ".", ltr = lang == "ar", what = "the intention on the letter")
            back()
            set { it.copy(completed = emptyList()) }
        }

        // The year's letter: offered once in Muharram, read on its paper, kept on the record.
        step("year letter", "record") {
            val year = java.time.chrono.HijrahDate.from(java.time.LocalDate.ofEpochDay(today)).get(java.time.temporal.ChronoField.YEAR)
            fun hday(y: Int, m: Int, d: Int) = java.time.LocalDate.from(java.time.chrono.HijrahDate.of(y, m, d)).toEpochDay()
            val ramadan = (1..20).associate { hday(year - 1, 9, it) to 20 }
            val shawwal = (1..6).associate { hday(year - 1, 10, it * 3) to 6 }
            // The test day first: the state change after it redraws Home on that day (build 170's
            // bot set it after, and Home raced it in three passes of four).
            dev.rattil.model.Occasions.testDay = hday(year, 1, 3)
            set {
                it.copy(
                    khatma = fresh().copy(log = shawwal),
                    completed = listOf(CompletedKhatma(hday(year - 1, 8, 20), hday(year - 1, 9, 20), it.settings.readerName, AppIcon.Emerald, log = ramadan)),
                    yearLetterSeen = 0,
                )
            }
            try {
                home()
                waitFor { has("year-letter-notice") }
                shot("home-year-letter")
                compose.onNodeWithText(text(R.string.year_letter_open)).performScrollTo().performClick()
                waitFor { has("year-letter") }
                shot("year-letter")
                back()
                home()
                check(!has("year-letter-notice")) { "$prefix: the year's letter was offered again after it was opened" }
                open(Screen.History)
                waitFor { has("history") }
                compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag("history-year-${year - 1}"))
                shot("history-year")
                back()
            } finally {
                dev.rattil.model.Occasions.testDay = null
            }
            set { it.copy(khatma = fresh(), completed = emptyList()) }
        }

        // Ramadan with the imam: tonight's juz' on Home, and a masjid a night ahead or behind.
        step("imam", "settings") {
            val month = dev.rattil.model.Ramadan.of(today)!!
            // The evening of the tenth day: the eleventh night, the eleventh juz'.
            dev.rattil.model.Occasions.testDay = month.first + 9
            try {
                set { it.copy(khatma = fresh(), lastPage = index().juz[10] + 4, settings = it.settings.copy(imam = true, imamShift = 0)) }
                home()
                waitFor { has("imam-card") }
                compose.onNodeWithTag("imam-card").performScrollTo()
                shot("home-imam")
                open(Screen.SettingsPage(dev.rattil.ui.settings.SettingsPart.Reading))
                waitFor { has("settings-page-reading") }
                compose.onNodeWithTag("settings-imam-shift").performScrollTo()
                shot("settings-imam")
                back()
            } finally {
                dev.rattil.model.Occasions.testDay = null
                set { it.copy(settings = it.settings.copy(imam = false)) }
            }
        }

        // Settings: the first page, then each page behind it, its city list, reminders on, and the credits.
        step("section 11", "settings") {
            set { it.copy(khatma = fresh(), settings = it.settings.copy(reminders = false)) }
            // Settings as on a Play install, so the Google Play row is in the shots.
            dev.rattil.ui.InviteActions.testPlayCopy = true
            try {
                open(Screen.Settings)
                waitFor { has("settings-first") }
                shot("settings-1")
                for ((i, part) in dev.rattil.ui.settings.SettingsPart.entries.withIndex()) {
                    compose.onNodeWithTag("settings-row-${part.name.lowercase()}").performScrollTo().performClick()
                    waitFor { has("settings-page-${part.name.lowercase()}") }
                    shot("settings-${i + 2}")
                    back()
                    waitFor { has("settings-first") }
                }
                // For someone you love, at the foot of the first page: the share, Google Play, and the
                // hadith under them (owner, 22 Dec 2026).
                compose.onNodeWithTag("settings-share").performScrollTo()
                check(has("settings-rate")) { "$prefix: no Google Play row under the share on a Play install" }
                shot("settings-share")
                compose.onNodeWithTag("invite-hadith").performScrollTo()
                shot("settings-invite")
            } finally {
                dev.rattil.ui.InviteActions.testPlayCopy = null
            }
            open(Screen.SettingsPage(dev.rattil.ui.settings.SettingsPart.Day))
            waitFor { has("settings-page-day") }
            compose.onNodeWithText(text(R.string.settings_city)).performScrollTo().performClick()
            shot("settings-city-dialog")
            compose.onNodeWithText(text(R.string.cancel)).performClick()
            set { it.copy(settings = it.settings.copy(reminders = true)) }
            compose.onNodeWithText(text(R.string.settings_reminders)).performScrollTo()
            shot("settings-reminders-on")
            back()
            open(Screen.SettingsPage(dev.rattil.ui.settings.SettingsPart.About))
            waitFor { has("settings-page-about") }
            compose.onNodeWithText(text(R.string.licences_title)).performScrollTo().performClick()
            waitFor { has("licences") }
            shot("licences-1")
            compose.onNodeWithTag("licences").performTouchInput { swipeUp() }
            shot("licences-2")
            compose.onNodeWithTag("licences").performTouchInput { swipeUp() }
            shot("licences-3")
            // A licence's own text, quoted in English, reads left to right in the Arabic app too
            // (TextAudit's direction check looks at it; owner, build 216).
            compose.onAllNodesWithText(text(R.string.licence_show))[0].performScrollTo().performClick()
            // The credit is one tappable block, so its text's tag is in the unmerged tree only.
            waitFor { compose.onAllNodesWithTag("licence-text", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("licence-text", useUnmergedTree = true).performScrollTo()
            shot("licence-text")
            back()
            back()
            back()
        }

        // A reminder as it arrives, opened out in the notification shade.
        step("section 12", "notify") {
            runCatching {
                shell("pm grant ${compose.activity.packageName} android.permission.POST_NOTIFICATIONS")
                set { it.copy(khatma = fresh()) }
                SittingReminders.remind(compose.activity, runBlocking { store().state.first() })
                Thread.sleep(1_000)
                shell("cmd statusbar expand-notifications")
                Thread.sleep(1_500)
                shot("notification", window = false)
                shell("cmd statusbar collapse")
                // After days away: «ختمتك بانتظارك», «جدد العهد بصفحة واحدة», the hadith.
                compose.activity.getSystemService(android.app.NotificationManager::class.java).cancelAll()
                dev.rattil.notify.AwayReminder.showForTour(compose.activity, runBlocking { store().state.first() }, 3)
                Thread.sleep(1_000)
                shell("cmd statusbar expand-notifications")
                Thread.sleep(1_500)
                shot("notification-away", window = false)
                shell("cmd statusbar collapse")
                compose.activity.getSystemService(android.app.NotificationManager::class.java).cancelAll()
            }
            home()
        }
    }

    /** One part of the tour, in [area]; a failure is written down and the tour goes on from Home. */
    private fun step(name: String, area: String, block: () -> Unit) {
        if (areas != null && area !in areas) return
        runCatching(block).onFailure { e ->
            val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "shots/tour").apply { mkdirs() }
            File(dir, "errors.txt").appendText("$prefix $name (after shot $n): ${e.toString().take(400)}\n")
            runCatching {
                compose.runOnUiThread { app.container.mushaf.showForTour(MushafData.Status.Ready) }
                home()
            }
        }
    }

    // ---- States.

    private fun fresh() = Khatma(
        mode = PlanMode.FinishBy,
        planStart = today,
        planStartDone = 40,
        targetDay = today + 29,
        pace = 0,
        pagesDone = 40,
        startedOn = today - 3,
    )

    private fun behind() = Khatma(
        mode = PlanMode.FinishBy,
        planStart = today - 6,
        planStartDone = 0,
        targetDay = today + 23,
        pace = 0,
        pagesDone = 40,
        startedOn = today - 6,
    )

    private fun doneToday() = fresh().copy(mode = PlanMode.DailyPortion, pace = 10, pagesDone = 50, dayMark = DayMark(today, 40), daysDone = setOf(today))

    private fun card(name: String, khatma: Khatma, sittings: Boolean, tag: String = "closing-card") {
        set { it.copy(khatma = khatma, settings = it.settings.copy(sittings = sittings)) }
        val page = khatma.pagesDone + 1
        reader(page)
        turn(page)
        waitFor(20_000) { has(tag) }
        if (tag != "closing-card") check(!has("closing-card")) { "$prefix: $name came with a card" }
        shot(name)
        home()
    }

    /** Home as it is after being away ([awayDays] days, or five hours), photographed at [moments] (ms). */
    private fun welcome(moments: List<Pair<Long, String>>, awayDays: Int = 0) {
        home()
        val now = System.currentTimeMillis()
        val last = if (awayDays > 0) now - awayDays * 24 * 60 * 60 * 1000L else now - 5 * 60 * 60 * 1000L
        compose.activity.getSharedPreferences("session", android.content.Context.MODE_PRIVATE).edit().putLong("lastSeen", last).commit()
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread { vm.arrive(now) }
            var at = 0L
            for ((ms, name) in moments) {
                compose.mainClock.advanceTimeBy(ms - at)
                at = ms
                shot(name)
            }
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnUiThread { vm.welcomed() }
            compose.waitForIdle()
        }
    }

    /**
     * Home's greeting as [arrive] brings it, held still a moment in and photographed as [name]: in
     * the line where [words] finds two words, the first is drawn left of the second in English and
     * right of it in Arabic, though the greeting sits on the right in both (owner, build 216).
     */
    private fun greetingOrder(arrive: () -> Unit, name: String, words: (String) -> Pair<String, String>?) {
        compose.mainClock.autoAdvance = false
        try {
            arrive()
            compose.mainClock.advanceTimeBy(1_400)
            val lines = compose.onAllNodes(
                hasAnyAncestor(hasTestTag("greeting")) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),
                useUnmergedTree = true,
            ).fetchSemanticsNodes().map { n -> n to n.config[SemanticsProperties.Text].joinToString("") { it.text } }
            val (node, line, pair) = lines.firstNotNullOfOrNull { (n, l) -> words(l)?.let { Triple(n, l, it) } }
                ?: error("$prefix: no greeting line for $name in ${lines.map { it.second }}")
            shot(name)
            readsInOrder(node, line, pair.first, pair.second, ltr = lang == "en", what = "Home's greeting")
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnUiThread { vm.welcomed() }
            compose.waitForIdle()
        }
    }

    /**
     * In [line] as [node] draws it, [first] comes before [second] in reading order: left of it when
     * [ltr], right of it otherwise; broken over two lines at large text, on the earlier line.
     */
    private fun readsInOrder(node: SemanticsNode, line: String, first: String, second: String, ltr: Boolean, what: String) {
        val layout = TextAudit.drawn(node) ?: error("$prefix: $what is not laid out")
        val a = line.indexOf(first)
        val b = line.indexOf(second, a + first.length)
        check(a >= 0 && b >= 0) { "$prefix: «$first» then «$second» not found in «$line»" }
        val (lineA, lineB) = layout.getLineForOffset(a) to layout.getLineForOffset(b)
        val (left, right) = layout.getBoundingBox(a).left to layout.getBoundingBox(b).left
        check(if (lineA != lineB) lineA < lineB else if (ltr) left < right else left > right) {
            "$prefix: $what «$line» drawn out of order: «$first» at $left (line $lineA), «$second» at $right (line $lineB), ${if (ltr) "left to right" else "right to left"} expected"
        }
    }

    private fun layoutOf(node: SemanticsNode): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        runCatching { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results) }
        return results.firstOrNull()
    }

    // ---- Moving about.

    private fun store() = app.container.store

    private fun index() = app.container.index

    private fun set(change: (AppState) -> AppState) {
        runBlocking { store().update(change) }
        // A state set by hand starts with no ribbon, as a moved place does in the app.
        compose.runOnUiThread { vm.dropRibbon() }
        compose.waitForIdle()
    }

    private fun introNext() {
        compose.onNodeWithTag("intro-next").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
    }

    private fun home() {
        compose.runOnUiThread { vm.home() }
        compose.waitForIdle()
    }

    private fun open(screen: Screen) {
        compose.runOnUiThread { vm.open(screen) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { vm.back() }
        compose.waitForIdle()
    }

    /** The reader as a reminder's tap opens it, photographed while its welcome shows. */
    private fun greeting(name: String, page: Int, greet: dev.rattil.ui.reader.Greeting) {
        home()
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread { vm.openFromWidget(page, onePage = greet == dev.rattil.ui.reader.Greeting.Away, greet = greet) }
            var tries = 0
            while (!(has("mushaf-page-$page") && has("reader-greeting")) && tries++ < 300) {
                compose.mainClock.advanceTimeBy(50)
                Thread.sleep(20)
            }
            check(has("reader-greeting")) { "$prefix: no welcome when a reminder opened the page" }
            compose.mainClock.advanceTimeBy(900)
            shot(name)
            // It lets go by itself: the foot as it was.
            compose.mainClock.advanceTimeBy(8_000)
            check(!has("reader-greeting")) { "$prefix: the welcome stayed" }
        } finally {
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
        home()
    }

    private fun reader(page: Int) {
        compose.runOnUiThread { vm.openReader(page) }
        waitFor(30_000) { has("reader-page-$page") && has("mushaf-page-$page") }
    }

    private fun turn(page: Int) {
        // A forward turn reads the page only after it was on screen a moment (Pace.turnCounts).
        Thread.sleep(dev.rattil.model.Pace.MIN_TURN_MILLIS + 400)
        compose.onNodeWithTag("mushaf-page-$page").performTouchInput { click(Offset(width * 0.1f, height / 2f)) }
        compose.waitForIdle()
    }

    private fun scrollTo(id: Int) {
        runCatching { compose.onNodeWithText(text(id)).performScrollTo() }
    }

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).close()
    }

    private fun text(id: Int): String = compose.activity.getString(id)

    private fun holdsGap(x: SemanticsNode): Boolean =
        x.config.getOrNull(SemanticsProperties.TestTag) == "gap-notice" || x.children.any { holdsGap(it) }

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun shown(id: Int) = compose.onAllNodesWithText(text(id)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(timeout: Long = 15_000, condition: () -> Boolean) = compose.waitUntil(timeout, condition)

    private fun keyboardShown(): Boolean {
        var shown = false
        compose.runOnUiThread {
            val insets = compose.activity.window.decorView.rootWindowInsets
            shown = insets != null && androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(insets)
                .isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
        }
        return shown
    }

    // ---- Pictures.

    private fun shot(name: String, window: Boolean = true) {
        if (window) compose.waitForIdle()
        Thread.sleep(600)
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        save(name, bitmap)
        if (window) {
            val screen = String.format(java.util.Locale.ROOT, "%s-%02d-%s", prefix, n, name)
            val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "shots/tour")
            TextAudit.check(compose, screen, dir)
            A11yChecks.check(instrumentation.uiAutomation, instrumentation.targetContext, screen, dir)
        }
    }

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

    private fun save(name: String, bitmap: Bitmap) {
        n++
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "shots/tour").apply { mkdirs() }
        File(dir, String.format(java.util.Locale.ROOT, "%s-%02d-%s.jpg", prefix, n, name)).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)
        }
    }
}
