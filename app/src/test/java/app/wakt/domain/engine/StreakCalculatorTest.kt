package app.wakt.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {
    private val today = LocalDate.of(2026, 12, 10)
    private fun d(daysAgo: Long, fard: Int, deeds: Int = 0, excused: Boolean = false) =
        DaySnapshot(today.minusDays(daysAgo), fard, deeds, excused)

    @Test fun `no history means no streak`() {
        assertEquals(Streaks(0, 0), StreakCalculator.calculate(emptyList(), today))
    }

    @Test fun `unfinished today does not break yesterday's streak`() {
        val days = listOf(d(0, 2), d(1, 5), d(2, 5))
        assertEquals(Streaks(strictFard = 2, activeIbadah = 3), StreakCalculator.calculate(days, today))
    }

    @Test fun `missing day breaks both streaks`() {
        val days = listOf(d(0, 5), d(1, 5), d(3, 5))
        assertEquals(Streaks(2, 2), StreakCalculator.calculate(days, today))
    }

    @Test fun `deeds alone keep the active streak but not the fard streak`() {
        val days = listOf(d(0, 5), d(1, 0, deeds = 1), d(2, 5))
        assertEquals(Streaks(strictFard = 1, activeIbadah = 3), StreakCalculator.calculate(days, today))
    }

    @Test fun `excused days freeze without breaking or adding`() {
        val days = listOf(d(0, 5), d(1, 0, excused = true), d(2, 0, excused = true), d(3, 5), d(4, 5))
        assertEquals(Streaks(3, 3), StreakCalculator.calculate(days, today))
    }

    @Test fun `active travel mode covers days with no rows`() {
        val days = listOf(d(5, 5), d(6, 5))
        val result = StreakCalculator.calculate(days, today, excusedSince = today.minusDays(4))
        assertEquals(Streaks(2, 2), result)
    }
}
