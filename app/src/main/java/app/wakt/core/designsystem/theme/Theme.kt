package app.wakt.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
fun WaktTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** Material You wallpaper colors on Android 12+; emerald/gold fallback otherwise. */
    dynamicColor: Boolean = true,
    /** Night watch: 0 by day, up to 1 in the last third of the night. Tints everything red. */
    nightIntensity: Float = 0f,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> WaktDarkColors
        else -> WaktLightColors
    }
    val colorScheme = remember(base, nightIntensity, darkTheme) { base.nightTinted(nightIntensity, darkTheme) }
    val extended = remember(colorScheme, darkTheme) { waktExtendedColors(colorScheme, darkTheme) }

    CompositionLocalProvider(
        LocalWaktColors provides extended,
        LocalWaktNumerals provides DefaultWaktNumerals,
        LocalNightIntensity provides nightIntensity,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = app.wakt.core.designsystem.motion.WaktMotionScheme,
            shapes = WaktShapes,
            typography = WaktTypography,
            content = content,
        )
    }
}

/** Access app-specific tokens alongside MaterialTheme: `WaktTheme.colors.heatmapLevel(3)`. */
object WaktTheme {
    val colors: WaktExtendedColors
        @Composable @ReadOnlyComposable get() = LocalWaktColors.current
    val numerals: WaktNumerals
        @Composable @ReadOnlyComposable get() = LocalWaktNumerals.current
    /** 0..1, how deep into the night it is (after the user's choices). */
    val nightIntensity: Float
        @Composable @ReadOnlyComposable get() = LocalNightIntensity.current
}

val LocalNightIntensity = androidx.compose.runtime.compositionLocalOf { 0f }
