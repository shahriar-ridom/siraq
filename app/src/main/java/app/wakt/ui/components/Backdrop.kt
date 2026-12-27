package app.wakt.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import app.wakt.core.designsystem.theme.WaktTheme

/**
 * The app's window background: one quiet colour, so the content is all there is to look at.
 * Late at night a red glow grows from the top with the hour, the night watch's warning.
 */
@Composable
fun WaktBackdrop(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val warning = Color(0xFFE5484D).copy(alpha = (if (dark) 0.30f else 0.22f) * WaktTheme.nightIntensity)
    Box(
        modifier.drawWithCache {
            val glow = Brush.radialGradient(listOf(warning, Color.Transparent), center = Offset(size.width * 0.9f, 0f), radius = size.width * 0.8f)
            onDrawBehind {
                drawRect(scheme.background)
                if (warning.alpha > 0f) drawRect(glow)
            }
        },
    )
}

/** A hairline that keeps a card's edge visible where its colour is close to the page's. */
@Composable
fun rimBorder(onAccent: Boolean = false): BorderStroke {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return BorderStroke(
        1.dp,
        when {
            onAccent -> Color.White.copy(alpha = 0.18f)
            dark -> Color.White.copy(alpha = 0.05f)
            else -> Color.Black.copy(alpha = 0.04f)
        },
    )
}

/** Cards lie flat on the page: their colour sets them apart, not a shadow. */
@Composable
fun sheetElevation(): CardElevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
