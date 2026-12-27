package app.wakt.core.designsystem.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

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

/** Spring for progress bars and check-in bursts. */
val WaktMorphSpring = spring<Float>(dampingRatio = 0.65f, stiffness = 400f)

/** Bouncier spring for rank-up scale bursts. */
val RankUpBurstSpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
