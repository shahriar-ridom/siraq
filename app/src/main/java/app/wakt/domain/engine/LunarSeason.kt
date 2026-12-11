package app.wakt.domain.engine

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * A season is one Hijri (Umm al-Qura) month, 29–30 days. The id is monotonic, so
 * "current season" queries are a plain equality and seasons sort naturally.
 */
object LunarSeason {
    private val MONTHS = listOf(
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Thani",
        "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah",
    )

    fun idFor(date: LocalDate): Int {
        val hijri = HijrahDate.from(date)
        return hijri.get(ChronoField.YEAR) * 12 + (hijri.get(ChronoField.MONTH_OF_YEAR) - 1)
    }

    /** e.g. "20 Jumada al-Thani 1448 AH". */
    fun hijriDate(date: LocalDate): String {
        val h = HijrahDate.from(date)
        return "${h.get(ChronoField.DAY_OF_MONTH)} ${MONTHS[h.get(ChronoField.MONTH_OF_YEAR) - 1]} ${h.get(ChronoField.YEAR)} AH"
    }

    fun hijriDay(date: LocalDate): Int = HijrahDate.from(date).get(ChronoField.DAY_OF_MONTH)

    fun label(seasonId: Int): String = "${MONTHS[seasonId % 12]} ${seasonId / 12} AH"
}
