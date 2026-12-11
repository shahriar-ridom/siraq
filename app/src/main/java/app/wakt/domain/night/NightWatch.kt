package app.wakt.domain.night

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * How deep into the night it is, as far as sleep is concerned. Ordered: each phase is later
 * (and louder) than the one before.
 */
enum class NightPhase {
    /** Daytime and early evening. Nothing to say. */
    CALM,
    /** 30 minutes before bedtime: pray Isha and Witr, get ready. */
    WIND_DOWN,
    /** Bedtime has come. */
    BEDTIME,
    /** An hour past bedtime: a firmer warning. */
    LATE,
    /** The last third of the night: rise for Tahajjud, or sleep now. Ends at Fajr. */
    LAST_THIRD,
}

/**
 * One night, from Maghrib to the next Fajr, with the moments the phases change.
 * [evening] is the date the night starts on; it is also the date Tahajjud is logged under,
 * matching how the Today screen keeps the previous day's pills on screen until Fajr.
 */
data class Night(
    val evening: LocalDate,
    val maghrib: Instant,
    val fajr: Instant,
    val windDown: Instant,
    val bedtime: Instant,
    val late: Instant,
    val lastThird: Instant,
    /** The Islamic midnight, halfway from Maghrib to Fajr. Shown on the night track. */
    val midnight: Instant,
) {
    val length: Duration get() = Duration.between(maghrib, fajr)

    /** Phase boundaries in order, for alarms. */
    val transitions: List<Pair<NightPhase, Instant>>
        get() = listOf(
            NightPhase.WIND_DOWN to windDown,
            NightPhase.BEDTIME to bedtime,
            NightPhase.LATE to late,
            NightPhase.LAST_THIRD to lastThird,
            NightPhase.CALM to fajr,
        )

    fun phaseAt(t: Instant): NightPhase = when {
        t.isBefore(windDown) || !t.isBefore(fajr) -> NightPhase.CALM
        t.isBefore(bedtime) -> NightPhase.WIND_DOWN
        t.isBefore(late) -> NightPhase.BEDTIME
        t.isBefore(lastThird) -> NightPhase.LATE
        else -> NightPhase.LAST_THIRD
    }

    /**
     * 0 in the day, rising smoothly to 1 at the last third. Drives how red the app turns.
     * Each phase owns a band so the colour never jumps backwards.
     */
    fun intensityAt(t: Instant): Float {
        fun ramp(from: Instant, to: Instant, a: Float, b: Float): Float {
            val span = Duration.between(from, to).toMillis()
            if (span <= 0) return b
            val f = Duration.between(from, t).toMillis().toFloat() / span
            return a + (b - a) * f.coerceIn(0f, 1f)
        }
        return when (phaseAt(t)) {
            NightPhase.CALM -> 0f
            NightPhase.WIND_DOWN -> ramp(windDown, bedtime, 0.08f, 0.30f)
            NightPhase.BEDTIME -> ramp(bedtime, late, 0.30f, 0.60f)
            NightPhase.LATE -> ramp(late, lastThird, 0.60f, 0.90f)
            NightPhase.LAST_THIRD -> ramp(lastThird, fajr, 0.90f, 1.00f)
        }
    }

    /** Where [t] sits between Maghrib (0) and Fajr (1), for the night track. */
    fun fraction(t: Instant): Float =
        (Duration.between(maghrib, t).toMillis().toFloat() / length.toMillis().coerceAtLeast(1)).coerceIn(0f, 1f)

    fun at(fraction: Float): Instant = maghrib.plusMillis((length.toMillis() * fraction.coerceIn(0f, 1f)).toLong())

    /** Sleep left if you lie down at [t] and wake at Fajr. */
    fun sleepIfAt(t: Instant): Duration = Duration.between(t, fajr).let { if (it.isNegative) Duration.ZERO else it }
}

object NightWatchEngine {
    val WIND_DOWN_LEAD: Duration = Duration.ofMinutes(30)
    val LATE_AFTER: Duration = Duration.ofMinutes(60)
    /** A full sleep cycle; shown as "about N cycles" in the sleep preview. */
    val SLEEP_CYCLE: Duration = Duration.ofMinutes(90)

    /**
     * Builds the night that starts on [evening]. [bedtime] before noon (e.g. 00:30) is read as
     * after midnight. Later boundaries are clamped so the phases always come in order, even when
     * the chosen bedtime falls inside the last third.
     */
    fun night(evening: LocalDate, maghrib: Instant, fajr: Instant, bedtime: LocalTime, zone: ZoneId): Night {
        val bedDate = if (bedtime.isBefore(LocalTime.NOON)) evening.plusDays(1) else evening
        val third = Duration.between(maghrib, fajr).dividedBy(3)
        val lastThird = fajr.minus(third)
        val bed = bedtime.atDate(bedDate).atZone(zone).toInstant().coerceIn(maghrib, lastThird)
        val windDown = bed.minus(WIND_DOWN_LEAD).coerceIn(maghrib, bed)
        val late = bed.plus(LATE_AFTER).coerceIn(bed, lastThird)
        return Night(
            evening = evening,
            maghrib = maghrib,
            fajr = fajr,
            windDown = windDown,
            bedtime = bed,
            late = late,
            lastThird = lastThird,
            midnight = maghrib.plus(Duration.between(maghrib, fajr).dividedBy(2)),
        )
    }

    fun cycles(sleep: Duration): Int = (sleep.toMinutes() / SLEEP_CYCLE.toMinutes()).toInt()

    private fun Instant.coerceIn(lo: Instant, hi: Instant): Instant = when {
        isBefore(lo) -> lo
        isAfter(hi) -> hi
        else -> this
    }
}
