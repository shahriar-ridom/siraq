package app.wakt.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LunarSeasonTest {
    @Test fun `ramadan 1447 starts around 18-19 Feb 2026`() {
        val id = LunarSeason.idFor(LocalDate.of(2026, 3, 1))
        assertEquals("Ramadan 1447 AH", LunarSeason.label(id))
    }

    @Test fun `season ids increase monotonically`() {
        val a = LunarSeason.idFor(LocalDate.of(2026, 1, 1))
        val b = LunarSeason.idFor(LocalDate.of(2026, 6, 1))
        assertTrue(b > a)
    }
}
