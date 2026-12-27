package app.wakt.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.wakt.domain.sky.Moon
import app.wakt.domain.sky.SkyArc
import app.wakt.domain.sky.SkyTone
import app.wakt.ui.components.drawMoon
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The colours of the sky panel. White text keeps at least 4.5:1 on every one of them. */
@Stable
data class SkyColors(val top: Color, val bottom: Color, val dome: Color, val passed: Color) {
    companion object {
        private val Day = SkyColors(Color(0xFF0C4A48), Color(0xFF12625D), Color(0xFF17806F), Color(0xFFFFCB4D))
        private val Night = SkyColors(Color(0xFF07121C), Color(0xFF10283A), Color(0xFF1B3B52), Color(0xFFC9D8EA))
        /** The sun on the horizon warms the lower sky. */
        private val Horizon = SkyColors(Color(0xFF17323F), Color(0xFF8F4A2C), Color(0xFFA0552C), Color(0xFFFFB347))
        /** On its way between the two the sky turns violet: teal straight into amber would go through mud. */
        private val Dusk = SkyColors(Color(0xFF1B3350), Color(0xFF5E4668), Color(0xFF6E5078), Color(0xFFFFC06A))
        /** The night watch's late red, so the panel warns together with the rest of the app. */
        private val Late = SkyColors(Color(0xFF1C080A), Color(0xFF3A1417), Color(0xFF5E1D22), Color(0xFFFF8A80))

        fun of(tone: SkyTone, nightIntensity: Float): SkyColors =
            Night.to(Day, tone.light).to(Dusk, (tone.warmth * 2).coerceAtMost(1f)).to(Horizon, (tone.warmth * 2 - 1).coerceAtLeast(0f)).to(Late, nightIntensity.coerceIn(0f, 1f))
    }

    private fun to(o: SkyColors, f: Float) = SkyColors(lerp(top, o.top, f), lerp(bottom, o.bottom, f), lerp(dome, o.dome, f), lerp(passed, o.passed, f))
}

/** The sky behind the top of Today: a plain wash by day, a few still stars once it's dark. */
fun Modifier.skyBackground(colors: SkyColors, tone: SkyTone): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(colors.top, colors.bottom)))
    val stars = (1f - tone.light * 2f).coerceIn(0f, 1f)
    if (stars > 0f) STARS.forEach { (x, y, r) ->
        drawCircle(Color.White.copy(alpha = stars * (0.25f + 0.4f * r)), (0.6f + r).dp.toPx(), Offset(x * size.width, y * size.height))
    }
}

/** Fixed places (fractions of the panel) and sizes, kept to the sides so none sits behind text. */
private val STARS = listOf(
    Triple(0.05f, 0.36f, 0.6f), Triple(0.13f, 0.27f, 0.2f), Triple(0.24f, 0.31f, 0.5f), Triple(0.38f, 0.245f, 0.3f),
    Triple(0.55f, 0.26f, 0.7f), Triple(0.71f, 0.245f, 0.2f), Triple(0.82f, 0.32f, 0.5f), Triple(0.93f, 0.28f, 0.3f),
    Triple(0.96f, 0.43f, 0.6f), Triple(0.03f, 0.52f, 0.3f), Triple(0.09f, 0.45f, 0.3f), Triple(0.90f, 0.52f, 0.2f),
)

/**
 * The prayer clock as a dial: the sun rises at the left horizon, stands highest around Dhuhr and
 * sets at the right one; by night the moon makes the same crossing. The bright part of the arc is
 * the part already crossed, and the small dots are the wakts that begin on the way.
 *
 * With no [arc] (no location yet) the track is empty. The sun glides to its place when the screen
 * opens; Compose skips that when the phone's animations are off. The drawing says nothing the
 * text beside it doesn't, so it stays out of the accessibility tree.
 */
@Composable
fun SkyDial(
    arc: SkyArc?,
    now: () -> Instant,
    colors: SkyColors,
    moonPhase: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val rise = remember { Animatable(0f) }
    // Again whenever the sun hands over to the moon.
    LaunchedEffect(arc?.start) {
        if (arc != null) { rise.snapTo(0f); rise.animateTo(1f, tween(1_100, easing = FastOutSlowInEasing)) }
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        // Wide screens keep a dial, not a banner.
        val dialWidth = minOf(maxWidth, 400.dp)
        val radius = dialWidth / 2 - BODY
        Canvas(Modifier.width(dialWidth).height(radius + BODY + BASE)) {
            val r = radius.toPx()
            val c = Offset(size.width / 2, BODY.toPx() + r)
            val stroke = TRACK.toPx()
            val box = Offset(c.x - r, c.y - r)
            val full = Size(r * 2, r * 2)
            val domeR = r - GAP.toPx()

            drawArc(
                Brush.verticalGradient(listOf(lerp(colors.dome, Color.White, 0.08f), colors.dome), c.y - domeR, c.y),
                180f, 180f, true, Offset(c.x - domeR, c.y - domeR), Size(domeR * 2, domeR * 2),
            )
            drawArc(Color.White.copy(alpha = 0.14f), 180f, 180f, false, box, full, style = Stroke(stroke, cap = StrokeCap.Round))
            if (arc != null) {
                // Read here, in the draw phase: the tick redraws the dial and recomposes nothing.
                val f = arc.fraction(now()) * rise.value
                if (f > 0f) drawArc(colors.passed, 180f, 180f * f, false, box, full, style = Stroke(stroke, cap = StrokeCap.Round))
                arc.marks.forEach { m ->
                    val mf = arc.fraction(m.at)
                    drawCircle(if (mf <= f) colors.bottom else Color.White.copy(alpha = 0.75f), stroke * 0.28f, on(c, r, mf))
                }
                if (arc.isDay) drawSun(on(c, r, f), colors.passed) else drawMoonOnArc(on(c, r, f), moonPhase, colors)
            }
        }
        // The dome has a fixed size, so very large fonts stop growing inside it; every time shown
        // here is also in the list below, which follows the font size all the way.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
            Column(
                Modifier.width((radius - GAP) * 1.62f).padding(bottom = BASE + 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) { content() }
        }
    }
}

/** Room around the track for the sun, the track's own width, and the gap to the dome inside it. */
private val BODY = 24.dp
private val TRACK = 10.dp
private val GAP = 26.dp
/** Half a track of room below the horizon for the round ends. */
private val BASE = 8.dp

/** The point [f] of the way over a half circle, left horizon to right. */
private fun on(c: Offset, r: Float, f: Float): Offset {
    val a = PI * (1 - f)
    return Offset(c.x + (r * cos(a)).toFloat(), c.y - (r * sin(a)).toFloat())
}

private fun DrawScope.drawSun(at: Offset, color: Color) {
    val r = 11.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), at, r * 2.6f), r * 2.6f, at)
    for (i in 0 until 8) {
        val a = i * PI / 4
        val d = Offset(cos(a).toFloat(), sin(a).toFloat())
        drawLine(color, at + d * (r * 1.35f), at + d * (r * 1.75f), 2.dp.toPx(), StrokeCap.Round)
    }
    drawCircle(Color.White, r * 1.12f, at)
    drawCircle(color, r, at)
}

/** Tonight's own moon in its phase, large enough on the track to tell a half from a full one. */
private fun DrawScope.drawMoonOnArc(at: Offset, phase: Float, colors: SkyColors) {
    val r = 17.dp.toPx()
    // The fuller the moon, the more it glows.
    val glow = 0.18f + 0.32f * Moon.lit(phase)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = glow), Color.Transparent), at, r * 2f), r * 2f, at)
    drawCircle(colors.top, r * 1.16f, at)
    drawMoon(at, r, phase, color = Color(0xFFFBF6E3), shade = lerp(colors.top, Color.White, 0.16f), seas = Color(0xFFE3DBBF))
    // A hair of rim closes the dark side's edge.
    drawCircle(Color.White.copy(alpha = 0.30f), r, at, style = Stroke(1.dp.toPx()))
}
