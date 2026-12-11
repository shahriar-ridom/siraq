package app.wakt.domain.engine

import java.time.LocalDate

data class DaySnapshot(
    val date: LocalDate,
    val fardCount: Int,
    val deedCount: Int,
    val excused: Boolean,
)

data class Streaks(val strictFard: Int, val activeIbadah: Int)

/**
 * Walks back from [today]. Rules:
 *  - Today never breaks a streak (the day is still in progress); it only adds if it already qualifies.
 *  - Excused days (stored flag, or on/after [excusedSince]) neither add nor break: a freeze.
 *  - Any other non-qualifying or missing day ends the streak.
 */
object StreakCalculator {

    fun calculate(days: List<DaySnapshot>, today: LocalDate, excusedSince: LocalDate? = null): Streaks {
        val byDate = days.associateBy { it.date }
        fun isExcused(date: LocalDate) =
            byDate[date]?.excused == true || (excusedSince != null && !date.isBefore(excusedSince))

        // Nothing before this date can qualify, so the walk always terminates.
        val earliest = listOfNotNull(days.minOfOrNull { it.date }, excusedSince).minOrNull() ?: today

        fun walk(qualifies: (DaySnapshot) -> Boolean): Int {
            var count = 0
            var date = today
            while (!date.isBefore(earliest)) {
                val day = byDate[date]
                when {
                    day != null && qualifies(day) -> count++
                    isExcused(date) -> Unit
                    date == today -> Unit
                    else -> return count
                }
                date = date.minusDays(1)
            }
            return count
        }

        return Streaks(
            strictFard = walk { it.fardCount >= 5 },
            activeIbadah = walk { it.fardCount + it.deedCount > 0 },
        )
    }
}
