package dev.rattil

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A phone set to 0–9 (the owner's Samsung, build 152) still shows Arabic digits in Arabic.
 * Run after the journey (ci/ui-test.sh), on the Khatma it left: the language is set before
 * Rattil opens, so nothing is switched while a screen is up (part of the journey until 11 Dec,
 * where switching to it and back left the bot's Compose never settling on Android 15).
 */
@RunWith(AndroidJUnit4::class)
class LatinDigitsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun arabicHomeKeepsArabicDigitsOnAPhoneSetTo09() {
        instrumentation.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar-u-nu-latn")) }
        try {
            // Android 13 and later hand the language to the system, which gives it back to the app
            // a moment later: opened before then, Rattil came up in English (bot, 11 Dec).
            val app = instrumentation.targetContext.applicationContext
            val until = System.currentTimeMillis() + 15_000
            while (app.resources.configuration.locales[0].language != "ar" && System.currentTimeMillis() < until) Thread.sleep(100)
            ActivityScenario.launch(MainActivity::class.java).use {
                settle(instrumentation, "on opening in Arabic with 0–9") { compose.waitForIdle() }
                try {
                    compose.waitUntil(30_000) { allTexts().any { t -> t.any { it in '٠'..'٩' } } }
                } catch (e: Throwable) {
                    // What was on screen instead, beside the journey's screenshots.
                    val dir = java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
                    instrumentation.uiAutomation.takeScreenshot()?.let { shot ->
                        java.io.File(dir, "zz-digits-failed.png").outputStream().use { shot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                    }
                    val texts = runCatching { allTexts().take(25) }.getOrElse { listOf("(no texts: $it)") }
                    throw AssertionError("no Arabic digits on screen in 30 s; it showed: $texts", e)
                }
                val latin = allTexts().filter { t -> t.any { it in '0'..'9' } }
                check(latin.isEmpty()) { "Arabic Home shows 0–9 on a phone set to them: $latin" }
            }
        } finally {
            instrumentation.runOnMainSync { AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) }
        }
    }

    private fun allTexts(): List<String> {
        val out = mutableListOf<String>()
        fun walk(n: SemanticsNode) {
            n.config.getOrNull(SemanticsProperties.Text)?.forEach { out += it.text }
            n.config.getOrNull(SemanticsProperties.ContentDescription)?.let { out += it }
            n.children.forEach(::walk)
        }
        walk(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return out
    }
}
