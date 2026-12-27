package app.wakt.domain.sky

import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin

/**
 * The shape of the moon at a moment. It is worked out from the moon's and the sun's motion (Meeus,
 * Astronomical Algorithms, ch. 48), so it matches the moon outside within about an hour, wherever
 * the Hijri calendar in use puts the start of the month.
 */
object Moon {
    /** Lit this much or more, the moon looks full: the exact night and about one on either side. */
    private const val FULL = 0.975f
    /** The thinnest crescent that can still be seen at the size of the dial's moon. */
    private const val THINNEST = 0.085f

    /** Through its month: 0 new, 0.25 half and growing, 0.5 full, 0.75 half and shrinking. */
    fun phase(at: Instant): Float {
        val t = (at.epochSecond / 86_400.0 + 2_440_587.5 - 2_451_545.0) / 36_525.0
        val elongation = 297.8501921 + 445_267.1114034 * t
        val sun = Math.toRadians(357.5291092 + 35_999.0502909 * t)
        val moon = Math.toRadians(134.9633964 + 477_198.8675055 * t)
        val d = Math.toRadians(elongation)
        val angle = elongation + 6.289 * sin(moon) - 2.100 * sin(sun) + 1.274 * sin(2 * d - moon) +
            0.658 * sin(2 * d) + 0.214 * sin(2 * moon) + 0.110 * sin(d)
        return (((angle % 360) + 360) % 360 / 360).toFloat()
    }

    /** How much of the disc is lit at [phase], 0..1. */
    fun lit(phase: Float): Float = ((1 - cos(phase * 2 * Math.PI)) / 2).toFloat()

    /**
     * The phase to draw. The eye sees a full disc a night either side of the exact moment, and the
     * darkest nights keep a thin crescent so there is still a moon to see.
     */
    fun drawn(phase: Float): Float = when {
        lit(phase) >= FULL -> 0.5f
        else -> phase.coerceIn(THINNEST, 1 - THINNEST)
    }
}
