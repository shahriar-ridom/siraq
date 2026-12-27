package app.wakt.ui.components

import androidx.compose.ui.res.stringResource
import app.wakt.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.wakt.domain.model.Prayer
import app.wakt.reminders.isJumuah
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Quiet Islamic visual vocabulary. Each motif also carries information or structure:
// the moon is tonight's actual phase, the sun glyph is where the sun stands for that wakt.

/** Friday's Dhuhr is Jumu'ah. */
val app.wakt.domain.prayer.WaktWindow.arabicName: String
    get() = if (isJumuah) "الجمعة" else prayer.arabicName

val Prayer.arabicName: String
    get() = when (this) {
        Prayer.FAJR -> "الفجر"
        Prayer.DHUHR -> "الظهر"
        Prayer.ASR -> "العصر"
        Prayer.MAGHRIB -> "المغرب"
        Prayer.ISHA -> "العشاء"
    }

/** Points of an eight-pointed star (two squares at 45°, the Rub el Hizb), centred on [c]. */
private fun eightPointStar(c: Offset, outer: Float, inner: Float = outer * 0.76f): Path = Path().apply {
    for (i in 0 until 16) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / 8
        val p = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

/** The eight-pointed star as a clip shape, for small ornaments. */
object EightPointStarShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(eightPointStar(Offset(size.width / 2, size.height / 2), minOf(size.width, size.height) / 2, minOf(size.width, size.height) / 2 * 0.80f))
}

/**
 * Mihrab silhouette: straight sides rising into a pointed (two-centred) arch. Used for icon
 * niches on empty and setup states.
 */
object MihrabArchShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val spring = h * 0.42f // where the arch begins
        return Outline.Generic(Path().apply {
            moveTo(0f, h)
            lineTo(0f, spring)
            cubicTo(0f, spring * 0.45f, w * 0.38f, spring * 0.18f, w / 2, 0f)
            cubicTo(w * 0.62f, spring * 0.18f, w, spring * 0.45f, w, spring)
            lineTo(w, h)
            close()
        })
    }
}

/**
 * A faint lattice of eight-pointed stars, fading out from the top-end corner so it never sits
 * under text that needs contrast. [color] should already be low-alpha.
 */
fun Modifier.girihLattice(color: Color, cell: Dp = 34.dp, strokeWidth: Dp = 1.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val step = cell.toPx()
        val stroke = Stroke(width = strokeWidth.toPx())
        val width = size.width
        val height = size.height
        val stars = buildList {
            var y = -step / 2
            var row = 0
            while (y < height + step) {
                var x = if (row % 2 == 0) 0f else step / 2
                x -= step / 2
                while (x < width + step) {
                    add(eightPointStar(Offset(x, y), step * 0.34f))
                    x += step
                }
                y += step / 2
                row++
            }
        }
        val fade = Brush.radialGradient(
            0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.5f), 1f to Color.Transparent,
            center = Offset(size.width, 0f),
            radius = size.maxDimension * 0.85f,
        )
        onDrawBehind {
            stars.forEach { drawPath(it, color, style = stroke) }
            drawRect(fade, blendMode = BlendMode.DstIn)
        }
    }

/**
 * Tonight's moon for a Hijri [day] of the month (1 = thin crescent after the new moon, ~14 = full).
 * The lit part is drawn as the union of a half-disc and a terminator ellipse.
 */
@Composable
fun MoonPhase(day: Int, color: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val description = stringResource(R.string.cd_moon, day)
    Canvas(modifier.size(size).semantics { contentDescription = description }) { drawMoon(center, this.size.minDimension / 2, day, color) }
}

/** The moon of Hijri [day] with radius [r] at [c]; see [MoonPhase]. */
fun DrawScope.drawMoon(c: Offset, r: Float, day: Int, color: Color) {
    // 0 new → 0.5 full → 1 new. Clamped so the first and last nights still read as a crescent.
    val phase = ((day - 0.5f) / 29.53f).coerceIn(0.09f, 0.91f)
    drawCircle(color.copy(alpha = 0.22f), r, c)
    val waxing = phase < 0.5f
    val k = cos(phase * 2 * PI).toFloat() // 1 at new moon, -1 at full
    val rect = androidx.compose.ui.geometry.Rect(c, r)
    // Lit half: right while waxing, left while waning (as seen from the northern hemisphere).
    val half = Path().apply {
        moveTo(c.x, c.y - r)
        arcTo(rect, -90f, if (waxing) 180f else -180f, false)
        close()
    }
    val terminator = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(c.x - r * kotlin.math.abs(k), c.y - r, c.x + r * kotlin.math.abs(k), c.y + r))
    }
    // Crescent: carve the terminator out of the half. Gibbous: add it to the half.
    val lit = Path().apply {
        op(half, terminator, if (k > 0) androidx.compose.ui.graphics.PathOperation.Difference else androidx.compose.ui.graphics.PathOperation.Union)
    }
    drawPath(lit, color)
}

/**
 * Where the sun stands at each wakt, on a shared horizon: below it before Fajr's light, high at
 * Dhuhr, lowering through Asr, touching it at Maghrib, gone at Isha (a crescent instead).
 */
@Composable
fun SunPathGlyph(prayer: Prayer, color: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier.size(size)) { drawSunPath(prayer, color) }
}

private fun DrawScope.drawSunPath(prayer: Prayer, color: Color) {
    val w = size.width
    val h = size.height
    val horizonY = h * 0.78f
    val stroke = 1.4.dp.toPx()
    val sunR = w * 0.15f
    // Faint dotted arc of the sun's daily path.
    drawArc(
        color.copy(alpha = 0.35f), 180f, 180f, false,
        topLeft = Offset(w * 0.1f, horizonY - w * 0.62f), size = Size(w * 0.8f, w * 1.24f),
        style = Stroke(stroke * 0.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke, stroke * 1.6f)), cap = StrokeCap.Round),
    )
    drawLine(color, Offset(0f, horizonY), Offset(w, horizonY), stroke, StrokeCap.Round)
    val pathAt = { t: Float -> // t: 0 east horizon → 1 west horizon
        val a = PI * (1 - t)
        Offset(w / 2 + w * 0.4f * cos(a).toFloat(), horizonY - w * 0.62f * sin(a).toFloat())
    }
    when (prayer) {
        Prayer.FAJR -> {
            // First light: a glow on the eastern horizon, the sun still below it.
            drawArc(color, 180f, 180f, true, topLeft = Offset(w * 0.1f - sunR, horizonY - sunR * 0.6f), size = Size(sunR * 2, sunR * 1.2f))
        }
        Prayer.DHUHR -> drawCircle(color, sunR, pathAt(0.52f))
        Prayer.ASR -> drawCircle(color, sunR, pathAt(0.78f))
        Prayer.MAGHRIB -> drawArc(color, 180f, 180f, true, topLeft = Offset(w * 0.9f - sunR, horizonY - sunR), size = Size(sunR * 2, sunR * 2))
        Prayer.ISHA -> {
            val c = Offset(w / 2, horizonY - w * 0.34f)
            val r = w * 0.2f
            val crescent = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(c, r))
                val cut = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(c.x + r * 0.45f, c.y - r * 0.2f), r * 0.85f)) }
                op(this, cut, androidx.compose.ui.graphics.PathOperation.Difference)
            }
            drawPath(crescent, color)
        }
    }
}
