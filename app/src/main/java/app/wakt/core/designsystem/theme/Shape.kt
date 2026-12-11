package app.wakt.core.designsystem.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

val WaktShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Active Wakt hero. */
val HeroCardShape = RoundedCornerShape(28.dp)

val HeatmapCardShape = RoundedCornerShape(24.dp)

/** 4.dp grid spacing tokens. */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    /** Horizontal screen margin on phones. */
    val screen = 20.dp
}

/** Detached floating toolbar + FAB. */
val FloatingToolbarShape = RoundedCornerShape(percent = 50)

/** Spring used for the pending → completed wakt pill morph and check-in bursts. */
val WaktMorphSpring = spring<Float>(dampingRatio = 0.65f, stiffness = 400f)

/** Bouncier spring for rank-up scale bursts. */
val RankUpBurstSpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)

/**
 * Rounded rectangle whose corner radius interpolates from [pendingRadius] (progress 0) to a
 * full stadium (progress 1). Interpolating in pixels avoids the dp→percent jump that swapping
 * RoundedCornerShape(16.dp) for CircleShape would cause.
 */
class MorphingPillShape(private val progress: Float, private val pendingRadius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val start = with(density) { pendingRadius.dp.toPx() }
        val radius = lerp(start, size.minDimension / 2f, progress.coerceIn(0f, 1.2f))
            .coerceAtMost(size.minDimension / 2f)
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
    }
}

/** Wakt pill shape: 16.dp rounded rect while pending, CircleShape-equivalent once completed. */
@Composable
fun animatedWaktPillShape(completed: Boolean): Shape {
    val progress by animateFloatAsState(
        targetValue = if (completed) 1f else 0f,
        animationSpec = WaktMorphSpring,
        label = "waktPillMorph",
    )
    return MorphingPillShape(progress, pendingRadius = 16f)
}
