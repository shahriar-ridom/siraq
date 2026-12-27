package app.wakt.domain.sky

import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.domain.model.GeoPoint
import app.wakt.domain.model.Prayer
import app.wakt.domain.prayer.PrayerTimeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

class SkyTest {
    private val dhaka = GeoPoint(23.8103, 90.4125)
    private val zone = ZoneId.of("Asia/Dhaka")
    private val date = LocalDate.of(2026, 12, 29)
    private val windows = PrayerTimeEngine.windowsAround(dhaka, date, CalculationMethodPref.KARACHI, AsrMadhab.HANAFI)
    private fun at(h: Int, m: Int = 0) = date.atTime(h, m).atZone(zone).toInstant()
    private fun window(p: Prayer) = windows.first { it.date == date && it.prayer == p }

    @Test fun `the sun crosses from sunrise to Maghrib and passes Dhuhr and Asr`() {
        val arc = Sky.arc(windows, at(14))!!
        assertTrue(arc.isDay)
        assertEquals(window(Prayer.FAJR).end, arc.start)
        assertEquals(window(Prayer.MAGHRIB).start, arc.end)
        assertEquals(listOf(Prayer.DHUHR, Prayer.ASR), arc.marks.map { it.prayer })
        // The sun is highest close to Dhuhr.
        assertEquals(0.5f, arc.fraction(window(Prayer.DHUHR).start), 0.02f)
    }

    @Test fun `the moon crosses from Maghrib to the next sunrise, over midnight`() {
        for (now in listOf(at(20), at(23, 59))) {
            val arc = Sky.arc(windows, now)!!
            assertFalse(arc.isDay)
            assertEquals(window(Prayer.MAGHRIB).start, arc.start)
            assertEquals(listOf(Prayer.ISHA, Prayer.FAJR), arc.marks.map { it.prayer })
        }
        // Fajr's wakt is still night: the sun has not risen.
        val fajr = Sky.arc(windows, at(5, 45))!!
        assertFalse(fajr.isDay)
        assertEquals(window(Prayer.FAJR).end, fajr.end)
        assertTrue(fajr.fraction(at(5, 45)) > 0.9f)
    }

    @Test fun `day turns to night exactly at Maghrib and back at sunrise`() {
        val sunset = window(Prayer.MAGHRIB).start
        val sunrise = window(Prayer.FAJR).end
        assertFalse(Sky.isNight(windows, sunset.minusMillis(1), zone))
        assertTrue(Sky.isNight(windows, sunset, zone))
        assertTrue(Sky.isNight(windows, sunrise.minusMillis(1), zone))
        assertFalse(Sky.isNight(windows, sunrise, zone))
    }

    @Test fun `without a place, the clock decides`() {
        assertNull(Sky.arc(emptyList(), at(14)))
        assertFalse(Sky.isNight(emptyList(), at(6), zone))
        assertFalse(Sky.isNight(emptyList(), at(17, 59), zone))
        assertTrue(Sky.isNight(emptyList(), at(18), zone))
        assertTrue(Sky.isNight(emptyList(), at(5, 59), zone))
    }

    @Test fun `the light changes without a jump at the horizon`() {
        val sunset = window(Prayer.MAGHRIB).start
        val before = Sky.arc(windows, sunset.minusSeconds(1))!!.let { Sky.tone(it, sunset.minusSeconds(1)) }
        val after = Sky.tone(Sky.arc(windows, sunset)!!, sunset)
        assertEquals(before.light, after.light, 0.01f)
        assertEquals(1f, after.warmth, 0.01f)
        val noon = at(12)
        assertEquals(SkyTone(1f, 0f), Sky.tone(Sky.arc(windows, noon)!!, noon))
        val midnight = sunset.plus(Duration.ofHours(6))
        assertEquals(SkyTone(0f, 0f), Sky.tone(Sky.arc(windows, midnight)!!, midnight))
    }
}
