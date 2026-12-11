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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import app.wakt.core.designsystem.theme.WaktPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The app's window background: a soft wash with three light glows (teal above, a faint
 * dawn ember top-right, teal below) and two large Rub el Hizb rosettes drawn in hairlines
 * that fade out from their centres. Static and decorative, so it stays out of the
 * accessibility tree and never competes with content.
 */
@Composable
fun WaktBackdrop(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val night = app.wakt.core.designsystem.theme.WaktTheme.nightIntensity
    val accent = lerp(if (dark) WaktPalette.Teal else WaktPalette.TealDeep, if (dark) app.wakt.core.designsystem.theme.NightPalette.Coral else app.wakt.core.designsystem.theme.NightPalette.Crimson, night)
    val top = lerp(scheme.background, accent, if (dark) 0.05f else 0.03f)
    val bottom = if (dark) lerp(scheme.background, Color.Black, 0.22f) else lerp(scheme.background, accent, 0.07f)
    // By night the "dawn" glow turns into a red warning that grows with the hour.
    val dawn = lerp(
        if (dark) WaktPalette.Ember.copy(alpha = 0.07f) else WaktPalette.Gold.copy(alpha = 0.22f),
        Color(0xFFE5484D).copy(alpha = if (dark) 0.30f else 0.22f),
        night,
    )
    val glowTop = accent.copy(alpha = if (dark) 0.15f else 0.14f)
    val glowBottom = accent.copy(alpha = if (dark) 0.09f else 0.10f)
    val line = accent.copy(alpha = if (dark) 0.14f else 0.16f)

    Box(
        modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val wash = Brush.verticalGradient(listOf(top, bottom))
                fun glow(c: Color, at: Offset, r: Float) = Brush.radialGradient(listOf(c, Color.Transparent), center = at, radius = r)
                val glows = listOf(
                    glow(glowTop, Offset(w * 0.08f, h * 0.10f), w * 0.95f),
                    glow(dawn, Offset(w * 0.90f, 0f), w * 0.80f),
                    glow(glowBottom, Offset(w * 0.70f, h * 1.04f), w * 1.0f),
                )
                val big = Rosette(Offset(w * 0.96f, h * 0.06f), w * 0.62f)
                val small = Rosette(Offset(w * 0.02f, h * 0.86f), w * 0.40f)
                val stroke = Stroke(width = 1.2.dp.toPx())
                onDrawBehind {
                    drawRect(wash)
                    glows.forEach { drawRect(it) }
                    drawRosette(big, line, stroke)
                    drawRosette(small, line.copy(alpha = line.alpha * 0.75f), stroke)
                }
            },
    )
}

private class Rosette(val center: Offset, val radius: Float) {
    /** Outer and inner Rub el Hizb (two overlapping squares), turned 22.5° apart. */
    val stars = listOf(rubElHizb(center, radius * 0.94f, 0.0), rubElHizb(center, radius * 0.56f, PI / 8))
    val rings = listOf(1f, 0.74f, 0.40f, 0.16f).map { it * radius }

    /** Sixteen short rays between the two middle rings, like the spokes of a girih rose. */
    val rays = Path().apply {
        for (i in 0 until 16) {
            val a = i * PI / 8 + PI / 16
            moveTo(center.x + (radius * 0.74f * cos(a)).toFloat(), center.y + (radius * 0.74f * sin(a)).toFloat())
            lineTo(center.x + (radius * cos(a)).toFloat(), center.y + (radius * sin(a)).toFloat())
        }
    }

    val fade = Brush.radialGradient(
        0f to Color.Black, 0.6f to Color.Black.copy(alpha = 0.7f), 1f to Color.Transparent,
        center = center, radius = radius * 1.05f,
    )
}

private fun rubElHizb(c: Offset, r: Float, turn: Double): Path = Path().apply {
    for (square in 0..1) {
        for (i in 0..3) {
            val a = turn + square * PI / 4 + i * PI / 2
            val x = c.x + (r * cos(a)).toFloat()
            val y = c.y + (r * sin(a)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private fun DrawScope.drawRosette(r: Rosette, color: Color, stroke: Stroke) {
    // Lines go to their own layer first so the fade mask only touches the rosette, not the wash.
    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint())
    r.stars.forEach { drawPath(it, color, style = stroke) }
    r.rings.forEach { drawCircle(color, it, r.center, style = stroke) }
    drawPath(r.rays, color, style = stroke)
    drawRect(r.fade, blendMode = BlendMode.DstIn)
    drawContext.canvas.restore()
}

/** Frost "rim": a hairline that is bright at the top edge and fades away, as if lit from above. */
@Composable
fun rimBorder(onAccent: Boolean = false): BorderStroke {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val light = when {
        onAccent -> Color.White.copy(alpha = 0.45f)
        dark -> Color.White.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.95f)
    }
    return BorderStroke(1.dp, Brush.verticalGradient(0f to light, 0.35f to light.copy(alpha = 0f)))
}

/** Low, soft lift for cards so they sit above the backdrop. */
@Composable
fun sheetElevation(): CardElevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
