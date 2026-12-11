package app.wakt.ui.components

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * GitHub-style geometry: columns are weeks (oldest left), rows are Sun(0)..Sat(6).
 * The last column is the current, possibly partial, week.
 */
class HeatmapGrid(val today: LocalDate, val weeks: Int = 53) {
    val start: LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).minusWeeks(weeks - 1L)

    fun dateAt(col: Int, row: Int): LocalDate? {
        if (col !in 0 until weeks || row !in 0..6) return null
        return start.plusDays(col * 7L + row).takeIf { !it.isAfter(today) }
    }

    fun position(date: LocalDate): Pair<Int, Int>? {
        if (date.isBefore(start) || date.isAfter(today)) return null
        val days = ChronoUnit.DAYS.between(start, date).toInt()
        return days / 7 to days % 7
    }

    /** Column → month, for columns where a month begins (first week only gets a label if mostly in-month). */
    fun monthLabels(): List<Pair<Int, Month>> = (0 until weeks).mapNotNull { col ->
        val sunday = start.plusDays(col * 7L)
        val firstOfMonthThisWeek = (0..6).map { sunday.plusDays(it.toLong()) }.firstOrNull { it.dayOfMonth == 1 }
        when {
            firstOfMonthThisWeek != null && col < weeks - 1 -> col to firstOfMonthThisWeek.month
            col == 0 && sunday.dayOfMonth <= 14 -> col to sunday.month
            else -> null
        }
    }
}
