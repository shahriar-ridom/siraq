package app.wakt.domain.prayer

import app.wakt.domain.model.Prayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class WaktEventPlannerTest {
    private val t0 = Instant.parse("2026-12-11T09:00:00Z")
    private fun window(prayer: Prayer, startMin: Long, lengthMin: Long) =
        WaktWindow(LocalDate.of(2026, 12, 11), prayer, t0.plus(Duration.ofMinutes(startMin)), t0.plus(Duration.ofMinutes(startMin + lengthMin)))

    @Test fun `start, pre-end and end per window, past events dropped`() {
        val asr = window(Prayer.ASR, 0, 100)
        val maghrib = window(Prayer.MAGHRIB, 100, 80)
        val events = WaktEventPlanner.plan(listOf(asr, maghrib), now = t0.plusSeconds(1), minutesBeforeEnd = 20)
        assertEquals(
            listOf(Prayer.ASR to WaktEventType.PRE_END, Prayer.ASR to WaktEventType.END, Prayer.MAGHRIB to WaktEventType.START,
                Prayer.MAGHRIB to WaktEventType.PRE_END, Prayer.MAGHRIB to WaktEventType.END),
            events.map { it.window.prayer to it.type },
        )
        assertEquals(asr.end.minus(Duration.ofMinutes(20)), events.first().at)
    }

    @Test fun `no nudge when the wakt is too short for the offset`() {
        assertNull(WaktEventPlanner.preEndAt(window(Prayer.MAGHRIB, 0, 24), minutesBeforeEnd = 20))
    }

    @Test fun `snooze is clamped to the last minute of the wakt`() {
        val w = window(Prayer.ASR, 0, 30)
        assertEquals(t0.plus(Duration.ofMinutes(15)), WaktEventPlanner.snoozeAt(w, t0))
        assertEquals(w.end.minus(Duration.ofMinutes(1)), WaktEventPlanner.snoozeAt(w, t0.plus(Duration.ofMinutes(25))))
        assertNull(WaktEventPlanner.snoozeAt(w, w.end.minusSeconds(30)))
    }
}
