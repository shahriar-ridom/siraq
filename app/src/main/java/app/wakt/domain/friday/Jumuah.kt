package app.wakt.domain.friday

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Where we are in Jumu'ah, from Thursday's Maghrib (when Friday begins) to Friday's Maghrib.
 * Ordered: each phase comes later in the day than the one before.
 */
enum class FridayPhase {
    /** Any other time. Nothing to say. */
    CALM,
    /** Thursday Maghrib until Friday sunrise: Friday has begun. Salawat, and Al-Kahf may be started. */
    EVE,
    /** Sunrise until it's time to get ready: ghusl, clean clothes, perfume, Al-Kahf. */
    MORNING,
    /** An hour before the khutbah: finish ghusl and go early to the masjid. */
    PREPARE,
    /** Ten minutes before the khutbah until the prayer is over: phone away, listen. */
    KHUTBAH,
    /** After the prayer: sunnah prayers, dhikr, salawat, the rest of Al-Kahf. */
    AFTER,
    /** The last hour before Maghrib: the hour hoped for the answering of dua. */
    LAST_HOUR,
}

/** Small acts of Friday that the card can tick off. Stored by [name]. */
enum class FridaySunnah {
    GHUSL, KAHF, EARLY, SALAWAT, DUA;

    /** Ghusl and going early are about attending the prayer. */
    val forAttendeesOnly: Boolean get() = this == GHUSL || this == EARLY
}

/** One Friday and the moments its phases begin. [date] is the Friday itself. */
data class Friday(
    val date: LocalDate,
    /** Thursday's Maghrib. */
    val eve: Instant,
    val fajr: Instant,
    val sunrise: Instant,
    val prepare: Instant,
    val khutbah: Instant,
    /** When the khutbah and prayer are expected to be over. */
    val prayerEnd: Instant,
    val asr: Instant,
    val lastHour: Instant,
    val maghrib: Instant,
) {
    /** Phase boundaries in order, for alarms. */
    val transitions: List<Pair<FridayPhase, Instant>>
        get() = listOf(
            FridayPhase.EVE to eve,
            FridayPhase.MORNING to sunrise,
            FridayPhase.PREPARE to prepare,
            FridayPhase.KHUTBAH to khutbah.minus(JumuahEngine.KHUTBAH_LEAD),
            FridayPhase.AFTER to prayerEnd,
            FridayPhase.LAST_HOUR to lastHour,
            FridayPhase.CALM to maghrib,
        )

    fun phaseAt(t: Instant): FridayPhase =
        if (t.isBefore(eve) || !t.isBefore(maghrib)) FridayPhase.CALM
        else transitions.last { (_, at) -> !t.isBefore(at) }.first

    /** Where [t] sits between Fajr (0) and Maghrib (1), for the day track. */
    fun fraction(t: Instant): Float {
        val span = Duration.between(fajr, maghrib).toMillis().coerceAtLeast(1)
        return (Duration.between(fajr, t).toMillis().toFloat() / span).coerceIn(0f, 1f)
    }
}

object JumuahEngine {
    val PREPARE_LEAD: Duration = Duration.ofMinutes(60)
    val KHUTBAH_LEAD: Duration = Duration.ofMinutes(10)
    val PRAYER_LENGTH: Duration = Duration.ofMinutes(45)
    val LAST_HOUR: Duration = Duration.ofMinutes(60)

    /**
     * Builds Friday [date]. [khutbahTime] is the local masjid's khutbah; it is clamped into the
     * Dhuhr wakt, and every later boundary is clamped so the phases always come in order.
     */
    fun friday(
        date: LocalDate,
        thursdayMaghrib: Instant,
        fajr: Instant,
        sunrise: Instant,
        dhuhr: Instant,
        asr: Instant,
        maghrib: Instant,
        khutbahTime: LocalTime,
        zone: ZoneId,
    ): Friday {
        val khutbah = khutbahTime.atDate(date).atZone(zone).toInstant()
            .coerceIn(dhuhr, asr.minus(PRAYER_LENGTH).coerceAtLeast(dhuhr))
        val prepare = khutbah.minus(PREPARE_LEAD).coerceIn(sunrise, khutbah)
        val prayerEnd = khutbah.plus(PRAYER_LENGTH).coerceAtMost(asr)
        val lastHour = maghrib.minus(LAST_HOUR).coerceIn(asr.coerceAtLeast(prayerEnd), maghrib)
        return Friday(date, thursdayMaghrib, fajr, sunrise, prepare, khutbah, prayerEnd, asr, lastHour, maghrib)
    }

    /**
     * The Friday that [now] belongs to, or the next one. On Thursday before Maghrib and on Friday
     * after Maghrib this is the coming Friday, whose phase at [now] is [FridayPhase.CALM].
     * [maghribOn] gives Maghrib for a date.
     */
    fun fridayDateFor(today: LocalDate, now: Instant, maghribOn: (LocalDate) -> Instant): LocalDate = when (today.dayOfWeek) {
        DayOfWeek.THURSDAY -> today.plusDays(1)
        DayOfWeek.FRIDAY -> if (now.isBefore(maghribOn(today))) today else today.plusWeeks(1)
        else -> today.with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
    }

    private fun Instant.coerceIn(lo: Instant, hi: Instant): Instant = when {
        isBefore(lo) -> lo
        isAfter(hi) -> hi
        else -> this
    }
    private fun Instant.coerceAtLeast(lo: Instant): Instant = if (isBefore(lo)) lo else this
    private fun Instant.coerceAtMost(hi: Instant): Instant = if (isAfter(hi)) hi else this
}
