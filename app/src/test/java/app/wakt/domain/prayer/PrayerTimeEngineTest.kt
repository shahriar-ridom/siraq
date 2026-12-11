package app.wakt.domain.prayer

import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.domain.model.GeoPoint
import app.wakt.domain.model.Prayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class PrayerTimeEngineTest {
    private val dhaka = GeoPoint(23.8103, 90.4125)
    private val zone = ZoneId.of("Asia/Dhaka")
    private val date = LocalDate.of(2026, 12, 11)
    private val windows = PrayerTimeEngine.windows(dhaka, date, CalculationMethodPref.ISLAMIC_FOUNDATION_BANGLADESH, AsrMadhab.HANAFI)

    private fun local(p: Prayer) = windows.first { it.prayer == p }.start.atZone(zone).toLocalTime()
    private fun assertNear(expected: LocalTime, actual: LocalTime, toleranceMin: Long = 6) =
        assertTrue("$actual not within $toleranceMin min of $expected", Duration.between(expected, actual).abs().toMinutes() <= toleranceMin)

    @Test fun `dhaka december times are plausible`() {
        // Reference: published Dhaka timetables for mid-December (Hanafi Asr).
        assertNear(LocalTime.of(5, 13), local(Prayer.FAJR))
        assertNear(LocalTime.of(11, 53), local(Prayer.DHUHR))
        assertNear(LocalTime.of(15, 37), local(Prayer.ASR))
        assertNear(LocalTime.of(17, 14), local(Prayer.MAGHRIB))
        assertNear(LocalTime.of(18, 34), local(Prayer.ISHA))
    }

    @Test fun `windows are ordered and contiguous after dhuhr`() {
        assertEquals(Prayer.entries, windows.map { it.prayer })
        windows.zipWithNext().drop(1).forEach { (a, b) -> assertEquals(a.end, b.start) }
        windows.forEach { assertTrue(it.end.isAfter(it.start)) }
    }

    @Test fun `fajr ends at sunrise before dhuhr starts`() {
        val fajr = windows[0]
        assertTrue(fajr.end.isBefore(windows[1].start))
        assertTrue(fajr.duration.toMinutes() in 60..100)
    }

    @Test fun `isha runs until the next day's fajr`() {
        val next = PrayerTimeEngine.windows(dhaka, date.plusDays(1), CalculationMethodPref.KARACHI, AsrMadhab.HANAFI)
        assertEquals(next[0].start, windows[4].end)
    }

    @Test fun `hanafi asr is later than shafi`() {
        val shafi = PrayerTimeEngine.windows(dhaka, date, CalculationMethodPref.KARACHI, AsrMadhab.SHAFI)
        val gap = Duration.between(shafi[2].start, windows[2].start).toMinutes()
        assertTrue("gap $gap", gap in 30..90)
    }

    @Test fun `active window spans midnight for isha`() {
        val around = PrayerTimeEngine.windowsAround(dhaka, date, CalculationMethodPref.KARACHI, AsrMadhab.HANAFI)
        val justAfterMidnight = date.atStartOfDay(zone).plusMinutes(30).toInstant()
        val active = PrayerTimeEngine.activeWindow(around, justAfterMidnight)!!
        assertEquals(Prayer.ISHA, active.prayer)
        assertEquals(date.minusDays(1), active.date)
        assertNull(PrayerTimeEngine.activeWindow(around, windows[0].end.plusSeconds(60))) // after sunrise: no wakt
    }

    @Test fun `pills keep the previous day until Fajr`() {
        val around = PrayerTimeEngine.windowsAround(dhaka, date, CalculationMethodPref.ISLAMIC_FOUNDATION_BANGLADESH, AsrMadhab.HANAFI)
        val fajr = around.first { it.date == date && it.prayer == Prayer.FAJR }.start
        assertEquals(date.minusDays(1), PrayerTimeEngine.salahDay(around, date, date.atStartOfDay(zone).plusMinutes(60).toInstant()))
        assertEquals(date.minusDays(1), PrayerTimeEngine.salahDay(around, date, fajr.minusSeconds(1)))
        assertEquals(date, PrayerTimeEngine.salahDay(around, date, fajr))
    }

    @Test fun `encouragement for the fifth prayer is a whole-day line`() {
        val line = app.wakt.domain.model.Encouragements.forPrayer(Prayer.ISHA, completesDay = true, random = kotlin.random.Random(1))
        assertTrue(line.textRes == app.wakt.R.string.enc_river || line.verse == (4 to 103))
    }
}
