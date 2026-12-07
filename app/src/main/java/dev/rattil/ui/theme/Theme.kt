@file:OptIn(ExperimentalMaterial3Api::class)

package dev.rattil.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.rattil.model.Look
import dev.rattil.model.SkyPhase
import dev.rattil.ui.findActivity

/** The colours of one reading look. Every screen and the Mushaf page read from it. */
@Immutable
data class Palette(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val line: Color,
    val dark: Boolean,
    /** The home screen's one strong card: deep Mushaf-cover green with gold. */
    val hero: Hero,
    /** A faint paper grain behind the screens (Paper and Sepia). */
    val grain: Boolean = false,
    /** E-Ink: pure black on white, no ripples, no sky, no animation. */
    val eink: Boolean = false,
    /**
     * The empty part of a progress bar: about 1.8:1 against the page so a bar at nought still reads
     * as a bar, with the accent fill near 3:1 against it (design audit, 7 Dec 2026). [line] stays
     * for rules and frames, which should stay faint.
     */
    val track: Color = line,
)

@Immutable
data class Hero(val card: Color, val ink: Color, val muted: Color, val gold: Color, val track: Color)

private val GreenHero = Hero(
    card = Color(0xFF1E3A31), ink = Color(0xFFF5EFE0), muted = Color(0xFFC9D3C9),
    gold = Color(0xFFD9B86C), track = Color(0xFF4B685D),
)

fun paletteOf(look: Look): Palette = when (look) {
    // Auto is resolved to Paper or Night by the time of day (Look.at); Paper if it is not.
    Look.Paper, Look.Auto -> Palette(
        background = Color(0xFFFBF8F1), surface = Color(0xFFF3EEE2), ink = Color(0xFF1E1B16),
        muted = Color(0xFF6B6256), accent = Color(0xFF866530), line = Color(0xFFE2D9C7), dark = false,
        hero = GreenHero, grain = true, track = Color(0xFFC4BBAB),
    )
    Look.Sepia -> Palette(
        background = Color(0xFFF3E9D2), surface = Color(0xFFEADCBE), ink = Color(0xFF3A2E20),
        muted = Color(0xFF6D5D48), accent = Color(0xFF815824), line = Color(0xFFD9C8A4), dark = false,
        hero = GreenHero.copy(card = Color(0xFF243A2F)), grain = true, track = Color(0xFFBEAD8D),
    )
    Look.Night, Look.Amoled -> Palette(
        background = Color(0xFF17181B), surface = Color(0xFF222428), ink = Color(0xFFE8E3D7),
        muted = Color(0xFFA29C90), accent = Color(0xFFCDAA6B), line = Color(0xFF2E3035), dark = true,
        hero = GreenHero.copy(card = Color(0xFF1F3B32), muted = Color(0xFFC3CEC5), track = Color(0xFF4F6B61)),
        track = Color(0xFF515050),
    )
    Look.EInk -> Palette(
        background = Color.White, surface = Color.White, ink = Color.Black,
        muted = Color(0xFF3A3A3A), accent = Color.Black, line = Color.Black, dark = false,
        hero = Hero(card = Color.Black, ink = Color.White, muted = Color(0xFFDDDDDD), gold = Color.White, track = Color(0xFF666666)),
        eink = true,
    )
}

/**
 * The page in the light of the moment, for the reader: a touch brighter by day, warmer as the
 * evening comes, candle-warm at night. Subtle on purpose; felt more than seen. E-Ink stays
 * black and white, and the dark look keeps its background.
 */
fun Palette.inLight(phase: SkyPhase): Palette {
    if (eink) return this
    return if (dark) {
        val warm = when (phase) {
            SkyPhase.Dawn -> 0.10f
            SkyPhase.Day -> 0f
            SkyPhase.Dusk -> 0.18f
            SkyPhase.Night -> 0.26f
        }
        copy(ink = lerp(ink, Color(0xFFF2DDBA), warm))
    } else {
        val (tint, amount) = when (phase) {
            SkyPhase.Dawn -> Color(0xFFF7E6DA) to 0.22f
            SkyPhase.Day -> Color(0xFFFFFFFF) to 0.18f
            SkyPhase.Dusk -> Color(0xFFF4DEC0) to 0.26f
            SkyPhase.Night -> Color(0xFFEFD8B8) to 0.32f
        }
        val inkWarmth = if (phase == SkyPhase.Night || phase == SkyPhase.Dusk) 0.18f else 0f
        copy(
            background = lerp(background, tint, amount),
            surface = lerp(surface, tint, amount * 0.6f),
            ink = lerp(ink, Color(0xFF3B2814), inkWarmth),
        )
    }
}

val LocalPalette = staticCompositionLocalOf { paletteOf(Look.Paper) }

/** A screen whose top is darker or lighter than its look (Home's sky) says so here: light status icons or not. */
val LocalLightStatusIcons = staticCompositionLocalOf { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }

@Composable
fun RattilTheme(look: Look, content: @Composable () -> Unit) {
    val palette = paletteOf(look)
    val view = LocalView.current
    val statusIcons = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
    val lightStatusIcons = statusIcons.value ?: palette.dark
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !lightStatusIcons
                isAppearanceLightNavigationBars = !palette.dark
            }
            // No system scrim behind the buttons (a white band on Paper and Sepia, a grey one
            // over the lists on the dark looks: owner's A56, 1 Dec 2026): the page's own colour
            // is drawn there instead (below).
            if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        }
    }
    MaterialTheme(colorScheme = palette.colorScheme(), typography = RattilTypography) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalLightStatusIcons provides statusIcons,
            LocalRippleConfiguration provides if (palette.eink) null else RippleConfiguration(),
        ) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                content()
                // Behind the system buttons, the page: lists end above them, not under them.
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier
                        .align(androidx.compose.ui.Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsBottomHeight(androidx.compose.foundation.layout.WindowInsets.navigationBars)
                        .background(palette.background),
                )
            }
        }
    }
}

private fun Palette.colorScheme(): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = background,
        primaryContainer = surface,
        onPrimaryContainer = ink,
        secondary = accent,
        onSecondary = background,
        secondaryContainer = surface,
        onSecondaryContainer = ink,
        background = background,
        onBackground = ink,
        surface = background,
        onSurface = ink,
        surfaceVariant = surface,
        onSurfaceVariant = muted,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surface,
        outline = line,
        outlineVariant = line,
    )
}
