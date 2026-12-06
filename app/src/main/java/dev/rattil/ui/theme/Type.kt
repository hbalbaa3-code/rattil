package dev.rattil.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.rattil.R

/**
 * Amiri, a classical Naskh (SIL Open Font License, see licenses/Amiri-OFL.txt). It sets the
 * app's voice in the places that carry it: the name, headlines, big numbers, surah names.
 * Body text and buttons stay in the system font for plain legibility.
 */
val Naskh = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_bold, FontWeight.Bold),
)

// Naskh has tall ascenders and deep descenders: give it the line height it needs.
private fun TextStyle.naskh(size: Int, line: Int) = copy(
    fontFamily = Naskh,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = line.sp,
)

val RattilTypography: Typography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.naskh(40, 64),
        headlineLarge = base.headlineLarge.naskh(34, 54),
        headlineMedium = base.headlineMedium.naskh(28, 46),
        headlineSmall = base.headlineSmall.naskh(24, 40),
        titleLarge = base.titleLarge.naskh(22, 36),
        // No sentence below 14 sp (design rules §1): the small grey lines were 12.
        bodySmall = base.bodySmall.copy(fontSize = 14.sp, lineHeight = 20.sp),
    )
}
