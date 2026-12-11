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
            ActivityScenario.launch(MainActivity::class.java).use {
                settle(instrumentation, "on opening in Arabic with 0–9") { compose.waitForIdle() }
                compose.waitUntil(30_000) { allTexts().any { t -> t.any { it in '٠'..'٩' } } }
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
