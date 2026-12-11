package app.wakt.domain.friday

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class JumuahEngineTest {
    private val zone = ZoneId.of("Asia/Dhaka")
    private val friday = LocalDate.of(2026, 12, 11)
    private fun at(date: LocalDate, h: Int, m: Int = 0): Instant = LocalTime.of(h, m).atDate(date).atZone(zone).toInstant()

    private fun build(khutbah: LocalTime = LocalTime.of(13, 0)) = JumuahEngine.friday(
        date = friday,
        thursdayMaghrib = at(friday.minusDays(1), 17, 15),
        fajr = at(friday, 5, 9),
        sunrise = at(friday, 6, 30),
        dhuhr = at(friday, 11, 53),
        asr = at(friday, 15, 39),
        maghrib = at(friday, 17, 15),
        khutbahTime = khutbah,
        zone = zone,
    )

    @Test fun `phases follow the day`() {
        val f = build()
        assertEquals(FridayPhase.CALM, f.phaseAt(at(friday.minusDays(1), 17, 0)))
        assertEquals(FridayPhase.EVE, f.phaseAt(at(friday.minusDays(1), 21, 0)))
        assertEquals(FridayPhase.EVE, f.phaseAt(at(friday, 5, 30)))
        assertEquals(FridayPhase.MORNING, f.phaseAt(at(friday, 9, 0)))
        assertEquals(FridayPhase.PREPARE, f.phaseAt(at(friday, 12, 15)))
        assertEquals(FridayPhase.KHUTBAH, f.phaseAt(at(friday, 12, 55)))
        assertEquals(FridayPhase.KHUTBAH, f.phaseAt(at(friday, 13, 30)))
        assertEquals(FridayPhase.AFTER, f.phaseAt(at(friday, 14, 0)))
        assertEquals(FridayPhase.LAST_HOUR, f.phaseAt(at(friday, 16, 30)))
        assertEquals(FridayPhase.CALM, f.phaseAt(at(friday, 17, 15)))
    }

    @Test fun `khutbah before dhuhr is moved to dhuhr`() {
        val f = build(LocalTime.of(11, 0))
        assertEquals(at(friday, 11, 53), f.khutbah)
        assertEquals(at(friday, 10, 53), f.prepare)
    }

    @Test fun `khutbah too close to asr leaves room for the prayer`() {
        val f = build(LocalTime.of(15, 30))
        assertEquals(at(friday, 14, 54), f.khutbah)
        assertTrue(!f.prayerEnd.isAfter(f.asr))
    }

    @Test fun `transitions are in order`() {
        val times = build().transitions.map { it.second }
        assertEquals(times.sorted(), times)
    }

    @Test fun `friday date rolls to the coming friday`() {
        val maghrib = { d: LocalDate -> at(d, 17, 15) }
        assertEquals(friday, JumuahEngine.fridayDateFor(friday.minusDays(1), at(friday.minusDays(1), 9), maghrib))
        assertEquals(friday, JumuahEngine.fridayDateFor(friday, at(friday, 16), maghrib))
        assertEquals(friday.plusWeeks(1), JumuahEngine.fridayDateFor(friday, at(friday, 18), maghrib))
        assertEquals(friday, JumuahEngine.fridayDateFor(friday.minusDays(4), at(friday.minusDays(4), 12), maghrib))
    }
}
