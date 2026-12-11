package app.wakt.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

class HeatmapGridTest {
    private val today = LocalDate.of(2026, 12, 11) // a Friday
    private val grid = HeatmapGrid(today)

    @Test fun `starts on a sunday 52 weeks before this week`() {
        assertEquals(DayOfWeek.SUNDAY, grid.start.dayOfWeek)
        assertEquals(LocalDate.of(2025, 12, 7), grid.start)
    }

    @Test fun `today sits in the last column on its weekday row`() {
        assertEquals(52 to 5, grid.position(today))
        assertEquals(today, grid.dateAt(52, 5))
        assertNull(grid.dateAt(52, 6)) // tomorrow is not drawn
        assertNull(grid.position(today.plusDays(1)))
    }

    @Test fun `round trips every drawn date`() {
        var d = grid.start
        while (!d.isAfter(today)) {
            val (c, r) = grid.position(d)!!
            assertEquals(d, grid.dateAt(c, r))
            d = d.plusDays(1)
        }
    }

    @Test fun `month labels are unique and ordered`() {
        val labels = grid.monthLabels()
        assertTrue(labels.zipWithNext().all { (a, b) -> a.first < b.first })
        assertEquals(Month.DECEMBER, labels.first().second)
        assertEquals(13, labels.size) // Dec 2025 … Dec 2026
    }
}
