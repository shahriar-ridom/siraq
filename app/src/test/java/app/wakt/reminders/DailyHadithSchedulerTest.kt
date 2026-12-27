package app.wakt.reminders

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.ZonedDateTime

class DailyHadithSchedulerTest {
    private fun until(t: String) = DailyHadithScheduler.untilNext(ZonedDateTime.parse("2026-12-27T$t+06:00[Asia/Dhaka]"))

    @Test fun `waits for ten this morning or tomorrow`() {
        assertEquals(Duration.ofHours(2), until("08:00:00"))
        assertEquals(Duration.ofHours(24), until("10:00:00"))
        assertEquals(Duration.ofHours(13), until("21:00:00"))
    }
}
