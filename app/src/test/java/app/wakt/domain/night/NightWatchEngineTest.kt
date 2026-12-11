package app.wakt.domain.night

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class NightWatchEngineTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val evening = LocalDate.of(2026, 12, 11)
    private fun at(date: LocalDate, h: Int, m: Int = 0) = LocalDateTime.of(date, LocalTime.of(h, m)).atZone(zone).toInstant()
    private val tomorrow = evening.plusDays(1)

    // Dhaka in December: Maghrib ~17:15, Fajr ~05:15 → a 12 h night, last third from 01:15.
    private fun night(bed: LocalTime = LocalTime.of(22, 30)) =
        NightWatchEngine.night(evening, at(evening, 17, 15), at(tomorrow, 5, 15), bed, zone)

    @Test fun `phases follow bedtime and the last third`() {
        val n = night()
        assertEquals(at(evening, 22, 0), n.windDown)
        assertEquals(at(evening, 22, 30), n.bedtime)
        assertEquals(at(evening, 23, 30), n.late)
        assertEquals(at(tomorrow, 1, 15), n.lastThird)
        assertEquals(at(evening, 23, 15), n.midnight)

        assertEquals(NightPhase.CALM, n.phaseAt(at(evening, 21, 59)))
        assertEquals(NightPhase.WIND_DOWN, n.phaseAt(at(evening, 22, 0)))
        assertEquals(NightPhase.BEDTIME, n.phaseAt(at(evening, 22, 45)))
        assertEquals(NightPhase.LATE, n.phaseAt(at(tomorrow, 0, 30)))
        assertEquals(NightPhase.LAST_THIRD, n.phaseAt(at(tomorrow, 3, 0)))
        assertEquals(NightPhase.CALM, n.phaseAt(at(tomorrow, 5, 15)))
    }

    @Test fun `bedtime after midnight is read as the next morning`() {
        val n = night(LocalTime.of(0, 30))
        assertEquals(at(tomorrow, 0, 30), n.bedtime)
        // An hour later would be 01:30, past the last third, so it is clamped to it.
        assertEquals(n.lastThird, n.late)
    }

    @Test fun `a bedtime inside the last third keeps the phases in order`() {
        val n = night(LocalTime.of(3, 0))
        val order = listOf(n.maghrib, n.windDown, n.bedtime, n.late, n.lastThird, n.fajr)
        assertEquals(order, order.sorted())
    }

    @Test fun `intensity rises through the night and never steps back`() {
        val n = night()
        var last = 0f
        var t = at(evening, 18, 0)
        while (t.isBefore(n.fajr)) {
            val i = n.intensityAt(t)
            assertTrue("intensity fell at $t", i >= last)
            last = i
            t = t.plus(Duration.ofMinutes(5))
        }
        assertEquals(0f, n.intensityAt(at(evening, 20, 0)))
        assertEquals(0.9f, n.intensityAt(n.lastThird), 0.001f)
        assertEquals(0f, n.intensityAt(n.fajr))
    }

    @Test fun `sleep preview counts down to Fajr`() {
        val n = night()
        assertEquals(Duration.ofHours(6).plusMinutes(45), n.sleepIfAt(at(evening, 22, 30)))
        assertEquals(4, NightWatchEngine.cycles(n.sleepIfAt(at(evening, 22, 30))))
        assertEquals(Duration.ZERO, n.sleepIfAt(at(tomorrow, 6, 0)))
        assertEquals(0.5f, n.fraction(n.midnight), 0.001f)
    }
}
