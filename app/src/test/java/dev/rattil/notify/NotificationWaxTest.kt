package dev.rattil.notify

import dev.rattil.model.AppIcon
import dev.rattil.model.AppState
import dev.rattil.model.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A reminder takes the colour of the wax chosen for the icon (owner, 2 Jan 2027). */
class NotificationWaxTest {
    private val colors: Map<String, String> by lazy {
        val xml = File("src/main/res/values/colors.xml").readText()
        Regex("""<color name="(notification_\w+)">(#[0-9A-Fa-f]{6})</color>""").findAll(xml)
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
    }

    @Test
    fun everyWaxHasItsOwnColour() {
        for (icon in AppIcon.choices) {
            assertTrue("no notification colour for $icon", "notification_${icon.name.lowercase()}" in colors)
        }
        val values = AppIcon.choices.map { colors.getValue("notification_${it.name.lowercase()}") }
        assertEquals("two waxes share a colour: $values", values.size, values.toSet().size)
        // Emerald stays the green reminders always had.
        assertEquals("#1E3A31", colors["notification_emerald"])
    }

    @Test
    fun eachWaxPointsAtItsOwnColour() {
        val ids = AppIcon.choices.map(Notices::colorOf)
        assertEquals(ids.size, ids.toSet().size)
        // The retired frameless test reads as emerald, as the icon does.
        assertEquals(Notices.colorOf(AppIcon.Emerald), Notices.colorOf(AppIcon.EmeraldPlain))
    }

    @Test
    fun theWaxKeptIsTheWaxShown() {
        for (icon in AppIcon.entries) {
            val state = AppState(settings = Settings(icon = icon))
            assertEquals(icon.current.name, Notices.waxOf(state))
        }
    }
}
