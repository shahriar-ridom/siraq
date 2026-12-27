package app.wakt.domain.sky

import app.wakt.domain.day.HijriDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MoonTest {
    private fun at(s: String) = Moon.phase(Instant.parse(s))
    private val dhaka = ZoneId.of("Asia/Dhaka")

    /** The moments published for the months around New Year 2027. */
    @Test fun `new, half and full fall when they really do`() {
        val near = 0.006f // about four hours of a month
        assertEquals(0.25f, at("2026-12-17T05:43:00Z"), near)
        assertEquals(0.50f, at("2026-12-24T01:28:00Z"), near)
        assertEquals(0.25f, at("2027-01-15T20:34:00Z"), near)
        assertEquals(0.50f, at("2027-01-22T12:17:00Z"), near)
        assertEquals(0.75f, at("2027-01-29T10:55:00Z"), near)
        assertTrue(at("2026-12-09T00:52:00Z").let { it < near || it > 1 - near })
    }

    @Test fun `a full moon is drawn full, a half one half`() {
        assertEquals(0.5f, Moon.drawn(at("2026-12-24T16:00:00Z")), 0f)
        assertEquals(0.5f, Moon.lit(Moon.drawn(at("2026-12-17T14:00:00Z"))), 0.07f)
        assertEquals(1f, Moon.lit(0.5f), 0.001f)
    }

    @Test fun `it grows, then shrinks, and never vanishes`() {
        val start = Instant.parse("2026-12-09T15:00:00Z")
        val nights = (0L..29L).map { Moon.drawn(Moon.phase(start.plus(Duration.ofDays(it)))) }
        val full = nights.indexOfFirst { it == 0.5f }
        assertTrue(nights.take(full).zipWithNext().all { (a, b) -> b >= a } && nights.take(full).all { it < 0.5f })
        assertTrue(nights.all { Moon.lit(it) > 0.05f })
    }

    /** The shape has to agree with the Hijri date beside it, on every night of five years. */
    @Test fun `the shape fits the Hijri day`() {
        var date = LocalDate.of(2026, 1, 1)
        repeat(365 * 5) {
            val day = HijriDay.of(date).day
            val lit = Moon.lit(Moon.phase(date.atTime(21, 0).atZone(dhaka).toInstant()))
            when (day) {
                1, 2, 28, 29 -> assertTrue("$date day $day $lit", lit < 0.20f)
                7 -> assertTrue("$date day $day $lit", lit in 0.30f..0.75f)
                14 -> assertTrue("$date day $day $lit", lit > 0.95f)
                22 -> assertTrue("$date day $day $lit", lit in 0.25f..0.75f)
            }
            date = date.plusDays(1)
        }
    }
}
