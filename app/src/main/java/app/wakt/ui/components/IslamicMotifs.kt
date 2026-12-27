package app.wakt.ui.components

import androidx.compose.ui.res.stringResource
import app.wakt.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.wakt.domain.model.Prayer
import app.wakt.domain.sky.Moon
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
 * Tonight's moon for a Hijri [day] of the month (1 = thin crescent after the new moon, ~14 = full).
 * The lit part is drawn as the union of a half-disc and a terminator ellipse.
 */
@Composable
fun MoonPhase(day: Int, color: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val description = stringResource(R.string.cd_moon, day)
    Canvas(modifier.size(size).semantics { contentDescription = description }) { drawMoon(center, this.size.minDimension / 2, (day - 0.5f) / 29.53f, color) }
}

/**
 * The moon at [phase] (see [Moon.phase]) with radius [r] at [c]. The unlit part stays visible in
 * [shade], so a half moon reads as half of a disc and not as a shape of its own.
 */
fun DrawScope.drawMoon(c: Offset, r: Float, phase: Float, color: Color, shade: Color = color.copy(alpha = 0.22f), seas: Color? = null) {
    val p = Moon.drawn(phase)
    drawCircle(shade, r, c)
    val waxing = p < 0.5f
    val k = cos(p * 2 * PI).toFloat() // 1 at new moon, 0 at half, -1 at full
    val rect = androidx.compose.ui.geometry.Rect(c, r)
    // Down the lit rim (right while growing, left while shrinking, as seen from the northern
    // hemisphere), then back up along the terminator: half an ellipse bulging into the dark or the light.
    val lit = Path().apply {
        if (p == 0.5f) { addOval(rect); return@apply }
        moveTo(c.x, c.y - r)
        arcTo(rect, -90f, if (waxing) 180f else -180f, false)
        val w = r * kotlin.math.abs(k)
        if (w > r * 0.01f) {
            arcTo(androidx.compose.ui.geometry.Rect(c.x - w, c.y - r, c.x + w, c.y + r), 90f, if (waxing == k > 0) -180f else 180f, false)
        }
        close()
    }
    if (shade.alpha == 1f && p != 0.5f) {
        // Simple shapes over each other keep a smooth edge where some GPUs leave steps on a crescent.
        val w = r * kotlin.math.abs(k)
        drawArc(color, -90f, if (waxing) 180f else -180f, useCenter = false, rect.topLeft, rect.size)
        drawOval(if (k > 0) shade else color, Offset(c.x - w, c.y - r), androidx.compose.ui.geometry.Size(2 * w, 2 * r))
    } else {
        drawPath(lit, color)
    }
    // The dark seas, where there is light to see them by.
    if (seas != null) clipPath(lit) {
        SEAS.forEach { (x, y, size) -> drawCircle(seas, r * size, Offset(c.x + r * x, c.y + r * y)) }
    }
}

/** A few of the moon's seas: place from the centre and size, in radii. */
private val SEAS = listOf(
    Triple(-0.38f, -0.30f, 0.26f), Triple(0.22f, -0.36f, 0.19f), Triple(0.46f, -0.04f, 0.15f),
    Triple(-0.48f, 0.18f, 0.15f), Triple(0.10f, 0.42f, 0.12f),
)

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
