package dev.rattil

import android.app.UiAutomation
import android.content.Context
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.uielement.AccessibilityHierarchyAndroid
import java.io.File
import java.util.Locale

/**
 * Android's own accessibility checks (the Accessibility Test Framework, as Accessibility Scanner
 * runs them) on the screen as it is shot, read from what TalkBack itself is given: touch targets,
 * missing or duplicate names, two things TalkBack would stop on for one control, and the rest of
 * the framework's latest set. Written to checks.txt beside the screenshots, one line each:
 * screen, check, error or warning, where, what it found. Reported as a notice, never failing the
 * bot (accessibility review, 11 Dec 2026), so a finding is looked at, not hidden to pass.
 * Contrast is not judged here (it needs the screenshot); the looks' colours were measured instead.
 */
object A11yChecks {
    private val checks by lazy {
        AccessibilityCheckPreset.getAccessibilityHierarchyChecksForPreset(AccessibilityCheckPreset.LATEST)
    }

    fun check(automation: UiAutomation, context: Context, screen: String, dir: File) {
        val found = runCatching {
            val root = automation.rootInActiveWindow ?: return
            val hierarchy = AccessibilityHierarchyAndroid.newBuilder(root, context).build()
            checks.flatMap { check ->
                runCatching { check.runCheckOnHierarchy(hierarchy, null, null) }.getOrDefault(emptyList())
            }.filter { it.type == AccessibilityCheckResultType.ERROR || it.type == AccessibilityCheckResultType.WARNING }
                .map { result ->
                    val where = result.element?.boundsInScreen?.toString() ?: "-"
                    val what = result.getMessage(Locale.ENGLISH).toString().replace('\n', ' ').replace('\t', ' ')
                    "$screen\t${result.sourceCheckClass.simpleName}\t${result.type}\t$where\t$what"
                }
        }.getOrElse { listOf("$screen\t-\tNOT_RUN\t-\t${it.javaClass.simpleName}: ${it.message}") }
        if (found.isNotEmpty()) File(dir.apply { mkdirs() }, "checks.txt").appendText(found.joinToString("") { "$it\n" })
    }
}
