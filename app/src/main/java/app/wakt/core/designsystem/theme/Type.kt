package app.wakt.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.wakt.R

/** Debug read-outs only (Developer card). Never in user-facing copy. */
val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun jakarta(weight: FontWeight) = Font(
    R.font.plus_jakarta_sans,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/**
 * Plus Jakarta Sans (variable). Bangla and Arabic glyphs are not in the font, so Android falls
 * back to the system Noto faces per glyph, keeping the requested weight.
 */
val Jakarta = FontFamily(
    jakarta(FontWeight.Normal),
    jakarta(FontWeight.Medium),
    jakarta(FontWeight.SemiBold),
    jakarta(FontWeight.Bold),
    jakarta(FontWeight.ExtraBold),
)

/** Amiri Quran: Uthmani-friendly naskh for ayat and duas. */
val AmiriQuran = FontFamily(Font(R.font.amiri_quran, FontWeight.Normal))

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = Jakarta,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
)

/** One family, weight carries hierarchy: 800 for the countdown, 700 headlines, 600 titles, 400 body. */
val WaktTypography = Typography(
    displayLarge = style(64, 68, FontWeight.ExtraBold, -0.02),
    displayMedium = style(44, 52, FontWeight.Bold, -0.015),
    displaySmall = style(36, 44, FontWeight.Bold, -0.01),
    headlineLarge = style(30, 38, FontWeight.Bold, -0.01),
    headlineMedium = style(26, 34, FontWeight.Bold),
    headlineSmall = style(22, 30, FontWeight.SemiBold),
    titleLarge = style(20, 28, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.SemiBold, 0.01),
    titleSmall = style(14, 20, FontWeight.SemiBold, 0.01),
    bodyLarge = style(16, 26, FontWeight.Normal, 0.01),
    bodyMedium = style(14, 22, FontWeight.Normal, 0.015),
    bodySmall = style(12, 18, FontWeight.Normal, 0.02),
    labelLarge = style(14, 20, FontWeight.SemiBold, 0.01),
    labelMedium = style(12, 16, FontWeight.SemiBold, 0.04),
    labelSmall = style(11, 16, FontWeight.Medium, 0.05),
)

/** Arabic needs about 1.8× line height so its marks never touch the line above. */
val QuranAyahStyle = TextStyle(
    fontFamily = AmiriQuran, fontSize = 30.sp, lineHeight = 60.sp,
    textAlign = TextAlign.Right, textDirection = TextDirection.Rtl,
)
val QuranTitleStyle = QuranAyahStyle.copy(fontSize = 34.sp, lineHeight = 64.sp, textAlign = TextAlign.Center)
val ArabicLabelStyle = TextStyle(fontFamily = AmiriQuran, fontSize = 20.sp, lineHeight = 32.sp, textDirection = TextDirection.Rtl)

/** Numeric styles outside the M3 scale. Tabular figures keep counts from jittering. */
@Immutable
data class WaktNumerals(
    /** Hero countdown "41:07". */
    val countdown: TextStyle,
    /** Streak flame count. */
    val streak: TextStyle,
    /** "+150" Hasanah deltas. */
    val xpDelta: TextStyle,
    /** Small counts: pill times, progress "1 of 10", codes. */
    val tooltip: TextStyle,
)

val DefaultWaktNumerals = WaktNumerals(
    countdown = WaktTypography.displayLarge.copy(fontFeatureSettings = "tnum"),
    streak = WaktTypography.displayMedium.copy(fontFeatureSettings = "tnum"),
    xpDelta = WaktTypography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    tooltip = WaktTypography.bodySmall.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
)

val LocalWaktNumerals = staticCompositionLocalOf { DefaultWaktNumerals }
