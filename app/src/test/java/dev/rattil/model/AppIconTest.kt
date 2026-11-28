package dev.rattil.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppIconTest {

    private val res = listOf("src/main/res", "app/src/main/res").map(::File).first { it.exists() }
    private val densities = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun framedEmeraldIsTheDefault() {
        assertEquals(AppIcon.Emerald, Settings().icon)
        assertTrue(Settings().iconFramedNow)
        assertEquals(".IconEmerald", Settings().iconAlias)
    }

    @Test
    fun storedStateFromBeforeTheIconsStillReads() {
        val old = json.decodeFromString<Settings>("""{"look":"Night","pageSound":true}""")
        assertEquals(".IconEmerald", old.iconAlias)
        assertEquals(Look.Night, old.look)
    }

    /** A phone that picked the "No frame" test (builds 29 to 32) keeps the frameless emerald. */
    @Test
    fun theRetiredTestChoiceReadsAsFramelessEmerald() {
        val stored = json.decodeFromString<Settings>("""{"icon":"EmeraldPlain"}""")
        assertFalse(stored.iconFramedNow)
        assertEquals(".IconEmeraldPlain", stored.iconAlias)
        assertEquals(AppIcon.Emerald, stored.icon.current)
        assertFalse(AppIcon.EmeraldPlain in AppIcon.choices)
    }

    @Test
    fun colourAndFrameMakeTheAlias() {
        assertEquals(".IconSapphire", Settings(icon = AppIcon.Sapphire).iconAlias)
        assertEquals(".IconSapphirePlain", Settings(icon = AppIcon.Sapphire, iconFramed = false).iconAlias)
        assertEquals(10, AppIcon.aliases.toSet().size)
    }

    @Test
    fun theChosenAliasIsEnabledBeforeAnyOtherIsDisabled() {
        for (alias in AppIcon.aliases) {
            val steps = AppIcon.switchTo(alias)
            assertEquals(alias to true, steps.first())
            assertEquals(AppIcon.aliases.toSet(), steps.map { it.first }.toSet())
            assertEquals(1, steps.count { it.second })
        }
    }

    @Test
    fun everyAliasIsInTheManifestAndOnlyFramedEmeraldStartsEnabled() {
        val manifest = listOf("src/main/AndroidManifest.xml", "app/src/main/AndroidManifest.xml")
            .map(::File).first { it.exists() }.readText()
        val aliases = Regex("""<activity-alias(.*?)>""", RegexOption.DOT_MATCHES_ALL).findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(AppIcon.aliases.size, aliases.size)
        for (icon in AppIcon.choices) for (framed in listOf(true, false)) {
            val name = icon.alias(framed)
            val alias = aliases.single { "android:name=\"$name\"" in it }
            val picture = "ic_seal_${icon.name.lowercase()}" + if (framed) "" else "_plain"
            assertTrue("$name icon", "@mipmap/$picture\"" in alias)
            assertEquals("$name enabled", icon == AppIcon.Default && framed, "android:enabled=\"true\"" in alias)
        }
    }

    /**
     * Framed icons are adaptive, and their layers are pictures under other names: a layer named
     * like its own icon resolves back to the icon and launchers show Android's robot (build 26).
     */
    @Test
    fun everyFramedIconIsAdaptiveWithRealPictures() {
        for (icon in AppIcon.choices) {
            val name = "ic_seal_${icon.name.lowercase()}"
            val xml = File(res, "mipmap-anydpi/$name.xml").readText()
            assertTrue("$name background", "@color/seal_plate_${icon.name.lowercase()}" in xml)
            val layers = Regex("""@mipmap/(\w+)""").findAll(xml).map { it.groupValues[1] }.toList()
            assertEquals("$name layers", listOf("${name}_fg", "ic_seal_mono"), layers)
            for (layer in layers) for (density in densities) {
                assertTrue("$layer in $density", File(res, "mipmap-$density/$layer.webp").exists())
            }
        }
    }

    /** Frameless icons stay plain pictures: an adaptive XML would bring the plate back. */
    @Test
    fun everyFramelessIconIsAPlainPicture() {
        for (icon in AppIcon.choices) {
            val name = "ic_seal_${icon.name.lowercase()}_plain"
            assertFalse("$name must not be adaptive", File(res, "mipmap-anydpi/$name.xml").exists())
            for (density in densities) assertTrue("$name in $density", File(res, "mipmap-$density/$name.webp").exists())
        }
    }
}
