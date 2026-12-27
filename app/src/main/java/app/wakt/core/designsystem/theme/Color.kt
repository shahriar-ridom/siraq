package app.wakt.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import app.wakt.domain.model.RankTier
import com.google.android.material.color.MaterialColors

// ── Brand palette ──
// Night  #182B2D · Teal #75BFC0 · White #FFFFFF · Slate #474747 · Gold #FDD661 · Ember #FF8505
// Dark theme uses the swatches as-is. Light theme keeps them as containers and uses deeper
// tones of the same hues for text and icons, so contrast stays at 4.5:1 or better on white.

object WaktPalette {
    val Night = Color(0xFF182B2D)
    val Teal = Color(0xFF75BFC0)
    val White = Color(0xFFFFFFFF)
    val Slate = Color(0xFF474747)
    val Gold = Color(0xFFFDD661)
    val Ember = Color(0xFFFF8505)

    // Deeper tones for text on light surfaces.
    val TealDeep = Color(0xFF2F7F81)
    val GoldDeep = Color(0xFF7A5C00)
    val EmberDeep = Color(0xFFA24F00)
}

val WaktLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF1F6E70),
    onPrimary = WaktPalette.White,
    primaryContainer = Color(0xFFBFE3E3),
    onPrimaryContainer = Color(0xFF0B2A2B),
    inversePrimary = WaktPalette.Teal,
    // Teal-family secondary: selection indicators, segmented buttons, chips. Never grey.
    secondary = Color(0xFF2F6B6C),
    onSecondary = WaktPalette.White,
    secondaryContainer = Color(0xFFCBE6E6),
    onSecondaryContainer = Color(0xFF0E3637),
    // Tertiary is reward (Hasanah) gold, nothing else.
    tertiary = WaktPalette.GoldDeep,
    onTertiary = WaktPalette.White,
    tertiaryContainer = Color(0xFFFFF0C2),
    onTertiaryContainer = Color(0xFF3D2E00),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    // White cards on a barely tinted page: the cards need no shadow or outline to stand out.
    background = Color(0xFFF2F6F5),
    onBackground = Color(0xFF14262A),
    surface = Color(0xFFF2F6F5),
    onSurface = Color(0xFF14262A),
    surfaceVariant = Color(0xFFD9E5E5),
    onSurfaceVariant = Color(0xFF4A5D5F),
    outline = Color(0xFF768586),
    outlineVariant = Color(0xFFC6D5D5),
    inverseSurface = WaktPalette.Night,
    inverseOnSurface = Color(0xFFE6EFEF),
    surfaceDim = Color(0xFFD5E2E2),
    surfaceBright = WaktPalette.White,
    surfaceContainerLowest = WaktPalette.White,
    // Low and plain are cards and sheets; high and highest are what sits inside them.
    surfaceContainerLow = WaktPalette.White,
    surfaceContainer = WaktPalette.White,
    surfaceContainerHigh = Color(0xFFEAF1F0),
    surfaceContainerHighest = Color(0xFFDFE9E8),
)

val WaktDarkColors: ColorScheme = darkColorScheme(
    primary = WaktPalette.Teal,
    onPrimary = Color(0xFF0B2A2B),
    primaryContainer = Color(0xFF1E4446),
    onPrimaryContainer = Color(0xFFBDE9E9),
    inversePrimary = WaktPalette.TealDeep,
    secondary = Color(0xFF9CCFCF),
    onSecondary = Color(0xFF0B2A2B),
    secondaryContainer = Color(0xFF234547),
    onSecondaryContainer = Color(0xFFCDEDED),
    tertiary = WaktPalette.Gold,
    onTertiary = Color(0xFF2B2200),
    tertiaryContainer = Color(0xFF3A3418),
    onTertiaryContainer = WaktPalette.Gold,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1A16),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0B1416),
    onBackground = Color(0xFFE6EFEF),
    surface = Color(0xFF0B1416),
    onSurface = Color(0xFFE6EFEF),
    surfaceVariant = Color(0xFF263D3F),
    onSurfaceVariant = Color(0xFFA9BDBD),
    outline = Color(0xFF6F8484),
    outlineVariant = Color(0xFF2C4244),
    inverseSurface = Color(0xFFE6EFEF),
    inverseOnSurface = WaktPalette.Night,
    surfaceDim = Color(0xFF081012),
    surfaceBright = Color(0xFF2E4648),
    surfaceContainerLowest = Color(0xFF081012),
    surfaceContainerLow = Color(0xFF142225),
    surfaceContainer = Color(0xFF142225),
    surfaceContainerHigh = Color(0xFF1E3134),
    surfaceContainerHighest = Color(0xFF283E41),
)

// ── Night watch tint ──
// As the night deepens the whole scheme slides from teal toward an ember red, so the app itself
// says "it's late". Targets keep the brand schemes' contrast pairs (text roles stay at 4.5:1 or
// better against their containers at every step). A container and its text must keep the same
// polarity as the base scheme (dark container + light text in dark mode), or the two lerps cross
// mid-way and the pair collapses to ~1.5:1 around half intensity.

object NightPalette {
    val Coral = Color(0xFFFF8A80)
    /** Dark-mode container: deep ember, so light text stays at ~7.7:1 through the whole lerp. */
    val EmberContainer = Color(0xFF7A2427)
    val OnEmberContainer = Color(0xFFFFDAD6)
    val Crimson = Color(0xFFB3261E)
    val Ink = Color(0xFF2A0A0C)
    val Oxblood = Color(0xFF2A1215)
    val Blush = Color(0xFFFFF1EF)
}

/** [intensity] 0 leaves the scheme as is; 1 is the full late-night red. */
fun ColorScheme.nightTinted(intensity: Float, dark: Boolean): ColorScheme {
    val i = intensity.coerceIn(0f, 1f)
    if (i == 0f) return this
    fun Color.to(target: Color) = lerp(this, target, i)
    return if (dark) copy(
        primary = primary.to(NightPalette.Coral),
        onPrimary = onPrimary.to(NightPalette.Ink),
        primaryContainer = primaryContainer.to(NightPalette.EmberContainer),
        onPrimaryContainer = onPrimaryContainer.to(NightPalette.OnEmberContainer),
        secondaryContainer = secondaryContainer.to(Color(0xFF5C2A2D)),
        onSecondaryContainer = onSecondaryContainer.to(Color(0xFFFFDAD6)),
        background = background.to(NightPalette.Oxblood),
        surface = surface.to(NightPalette.Oxblood),
        surfaceDim = surfaceDim.to(NightPalette.Oxblood),
        surfaceBright = surfaceBright.to(Color(0xFF5A2C2F)),
        surfaceVariant = surfaceVariant.to(Color(0xFF4A2427)),
        onSurfaceVariant = onSurfaceVariant.to(Color(0xFFE3BFC0)),
        surfaceContainerLowest = surfaceContainerLowest.to(Color(0xFF1F0C0E)),
        surfaceContainerLow = surfaceContainerLow.to(Color(0xFF331618)),
        surfaceContainer = surfaceContainer.to(Color(0xFF331618)),
        surfaceContainerHigh = surfaceContainerHigh.to(Color(0xFF452023)),
        surfaceContainerHighest = surfaceContainerHighest.to(Color(0xFF512629)),
        outline = outline.to(Color(0xFFA07C7E)),
        outlineVariant = outlineVariant.to(Color(0xFF5C3A3C)),
    ) else copy(
        primary = primary.to(NightPalette.Crimson),
        primaryContainer = primaryContainer.to(Color(0xFFFF9C93)),
        onPrimaryContainer = onPrimaryContainer.to(NightPalette.Ink),
        secondaryContainer = secondaryContainer.to(Color(0xFFFFC9C3)),
        background = background.to(Color(0xFFFBE6E3)),
        surface = surface.to(Color(0xFFFBE6E3)),
        surfaceVariant = surfaceVariant.to(Color(0xFFF3D6D3)),
        onSurfaceVariant = onSurfaceVariant.to(Color(0xFF5E3A3B)),
        surfaceContainerLowest = surfaceContainerLowest.to(NightPalette.Blush),
        surfaceContainerLow = surfaceContainerLow.to(Color(0xFFFFF7F5)),
        surfaceContainer = surfaceContainer.to(Color(0xFFFFF7F5)),
        surfaceContainerHigh = surfaceContainerHigh.to(Color(0xFFF8D8D4)),
        surfaceContainerHighest = surfaceContainerHighest.to(Color(0xFFF3D0CB)),
        outline = outline.to(Color(0xFF8F6F6E)),
        outlineVariant = outlineVariant.to(Color(0xFFE6C5C2)),
    )
}

// ── Semantic seeds, harmonized at runtime against whatever primary is active ──

private val HeatmapSeedLight = WaktPalette.TealDeep
private val HeatmapSeedDark = WaktPalette.Teal

private val RankSeeds: Map<RankTier, Color> = mapOf(
    RankTier.SALIK to Color(0xFF9E8E7E),    // stone
    RankTier.MURABIT to Color(0xFFB87333),  // copper
    RankTier.MUSALLI to Color(0xFF8FA3B8), // steel
    RankTier.MUHSIN to Color(0xFF2E9E6B),  // emerald
    RankTier.SABIQUN to Color(0xFF5B7CFA),  // sapphire
    RankTier.MUTTAQI to Color(0xFFE0B13A),  // gold
)

/** Blend-hue toward [primary] (Material's harmonize: ≤15° hue shift, tone/chroma kept). */
fun Color.harmonizeWith(primary: Color): Color =
    Color(MaterialColors.harmonize(toArgb(), primary.toArgb()))

/** Intensity fractions for heatmap levels 1–4, from the empty tile toward the full seed. */
private val HeatmapStops = floatArrayOf(0.30f, 0.55f, 0.80f, 1.00f)

@Immutable
data class WaktExtendedColors(
    /** Exactly 5 entries: index == contribution level (0..4). */
    val heatmap: List<Color>,
    val rankAccents: Map<RankTier, Color>,
    /** XP deltas, ornaments, rank-up bursts. */
    val gold: Color,
    /** Streak flames: the one warm accent. */
    val ember: Color,
) {
    fun heatmapLevel(level: Int): Color = heatmap[level.coerceIn(0, heatmap.lastIndex)]
    fun rankAccent(tier: RankTier): Color = rankAccents.getValue(tier)
}

fun waktExtendedColors(scheme: ColorScheme, darkTheme: Boolean): WaktExtendedColors {
    val primary = scheme.primary
    val empty = scheme.surfaceContainerHighest
    val full = (if (darkTheme) HeatmapSeedDark else HeatmapSeedLight).harmonizeWith(primary)
    return WaktExtendedColors(
        heatmap = listOf(empty) + HeatmapStops.map { lerp(empty, full, it) },
        rankAccents = RankSeeds.mapValues { (_, seed) -> seed.harmonizeWith(primary) },
        gold = (if (darkTheme) WaktPalette.Gold else WaktPalette.GoldDeep).harmonizeWith(primary),
        ember = (if (darkTheme) WaktPalette.Ember else WaktPalette.EmberDeep).harmonizeWith(primary),
    )
}

val LocalWaktColors = staticCompositionLocalOf {
    waktExtendedColors(WaktLightColors, darkTheme = false)
}
