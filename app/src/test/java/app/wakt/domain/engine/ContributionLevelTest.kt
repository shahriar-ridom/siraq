package app.wakt.domain.engine

import app.wakt.domain.model.FardDay
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ContributionLevelTest {
    private fun prayed(n: Int, status: PrayerStatus = PrayerStatus.PRAYED) =
        FardDay(Prayer.entries.take(n).associateWith { status })

    @Test fun levels() {
        assertEquals(0, ContributionLevel.of(prayed(0), deedCount = 3))
        assertEquals(1, ContributionLevel.of(prayed(1), 0))
        assertEquals(1, ContributionLevel.of(prayed(2), 0))
        assertEquals(2, ContributionLevel.of(prayed(3), 0))
        assertEquals(2, ContributionLevel.of(prayed(4), 0))
        assertEquals(3, ContributionLevel.of(prayed(5), 0))
        assertEquals(3, ContributionLevel.of(prayed(5), 2)) // deeds but not all on time
        assertEquals(3, ContributionLevel.of(prayed(5, PrayerStatus.ON_TIME), 0)) // on time but no deeds
        assertEquals(4, ContributionLevel.of(prayed(5, PrayerStatus.ON_TIME), 1))
    }
}
