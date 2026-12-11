package app.wakt.domain.engine

import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.DeedEntry
import app.wakt.domain.model.FardDay
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XpEngineTest {
    private fun day(vararg s: Pair<Prayer, PrayerStatus>) = FardDay(s.toMap())
    private val allPrayed = FardDay(Prayer.entries.associateWith { PrayerStatus.PRAYED })
    private val allOnTime = FardDay(Prayer.entries.associateWith { PrayerStatus.ON_TIME })

    @Test fun `empty day earns nothing`() {
        assertEquals(0, XpEngine.calculateDay(FardDay(), emptyList()).total)
    }

    @Test fun `fard base and on-time bonus`() {
        val xp = XpEngine.calculateDay(day(Prayer.FAJR to PrayerStatus.PRAYED, Prayer.ASR to PrayerStatus.ON_TIME), emptyList())
        assertEquals(250, xp.fardXp)
    }

    @Test fun `perfect day is 750 fard xp`() {
        assertEquals(750, XpEngine.calculateDay(allOnTime, emptyList()).fardXp)
    }

    @Test fun `quran pages are capped at 10`() {
        val xp = XpEngine.calculateDay(FardDay(), listOf(DeedEntry(DeedCategory.QURAN_PAGE, 7), DeedEntry(DeedCategory.QURAN_PAGE, 8)))
        assertEquals(200, xp.deedBaseXp)
    }

    @Test fun `spamming one category cannot exceed its cap`() {
        val spam = List(50) { DeedEntry(DeedCategory.CUSTOM) }
        assertEquals(3 * 25, XpEngine.calculateDay(FardDay(), spam).deedXp)
    }

    @Test fun `multiplier needs all five fard`() {
        val deeds = listOf(DeedEntry(DeedCategory.SADAQAH), DeedEntry(DeedCategory.ADHKAR))
        val four = XpEngine.calculateDay(FardDay(Prayer.entries.drop(1).associateWith { PrayerStatus.PRAYED }), deeds)
        assertFalse(four.multiplierActive)
        assertEquals(90, four.deedXp)

        val five = XpEngine.calculateDay(allPrayed, deeds)
        assertTrue(five.multiplierActive)
        assertEquals(135, five.deedXp)
        assertEquals(500 + 135, five.total)
    }

    @Test fun `multiplier applies after caps and does not touch fard`() {
        val xp = XpEngine.calculateDay(allOnTime, listOf(DeedEntry(DeedCategory.QURAN_PAGE, 30)))
        assertEquals(750, xp.fardXp)
        assertEquals(300, xp.deedXp) // 10 pages * 20 * 1.5
    }

    @Test fun `odd deed totals round down under multiplier`() {
        val xp = XpEngine.calculateDay(allPrayed, listOf(DeedEntry(DeedCategory.CUSTOM))) // 25 * 1.5
        assertEquals(37, xp.deedXp)
    }
}

class XpEngineMarginalTest {
    private val allPrayed = FardDay(Prayer.entries.associateWith { PrayerStatus.PRAYED })

    @Test fun `marginal xp reflects multiplier and caps`() {
        val sadaqah = DeedEntry(DeedCategory.SADAQAH)
        assertEquals(60, XpEngine.marginalXp(FardDay(), emptyList(), sadaqah))
        assertEquals(90, XpEngine.marginalXp(allPrayed, emptyList(), sadaqah))
        assertEquals(0, XpEngine.marginalXp(allPrayed, listOf(sadaqah), sadaqah))
        val pages = listOf(DeedEntry(DeedCategory.QURAN_PAGE, 9))
        assertEquals(30, XpEngine.marginalXp(allPrayed, pages, DeedEntry(DeedCategory.QURAN_PAGE, 5))) // only 1 page left
    }
}
