package app.wakt.domain.day

import app.wakt.domain.engine.XpEngine
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.DeedEntry
import app.wakt.domain.model.FardDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DayGuideTest {
    private val start = LocalDate.of(2026, 1, 1)

    /** The Gregorian date of a Hijri date (Umm al-Qura, no offset). */
    private fun g(month: Int, day: Int, year: Int = 1448): LocalDate =
        generateSequence(start) { it.plusDays(1) }.take(2000).first { HijriDay.of(it) == HijriDay(year, month, day) }

    /** First date in [month] (1448) matching [pred]. */
    private fun find(pred: (LocalDate, HijriDay) -> Boolean): LocalDate =
        generateSequence(start) { it.plusDays(1) }.take(2000).first { pred(it, HijriDay.of(it)) }

    @Test fun `eid al-fitr forbids fasting and drops weekday fasts`() {
        val eid = g(HijriDay.SHAWWAL, 1)
        val plan = DayGuide.plan(eid)
        assertEquals(Occasion.EID_FITR, plan.main)
        assertFalse(Occasion.MONDAY in plan.occasions || Occasion.THURSDAY in plan.occasions || Occasion.SHAWWAL in plan.occasions)
        assertFalse(DayDeed.FAST in plan.deeds)
        assertTrue(DayDeed.EID_PRAYER in plan.deeds)
    }

    @Test fun `arafah offers the fast, except in excused mode`() {
        val arafah = g(HijriDay.DHU_AL_HIJJAH, 9)
        assertEquals(Occasion.ARAFAH, DayGuide.plan(arafah).main)
        assertTrue(DayDeed.FAST in DayGuide.plan(arafah).deeds)
        assertFalse(DayDeed.FAST in DayGuide.plan(arafah, excused = true).deeds)
    }

    @Test fun `13 dhu al-hijjah is tashriq, not a white day`() {
        val occ = DayGuide.occasions(g(HijriDay.DHU_AL_HIJJAH, 13))
        assertEquals(Occasion.TASHRIQ, occ.first())
        assertFalse(Occasion.WHITE_DAYS in occ)
    }

    @Test fun `ramadan has no white days or monday fast`() {
        val monday = find { d, h -> h.month == HijriDay.RAMADAN && h.day < 21 && d.dayOfWeek == DayOfWeek.MONDAY }
        assertEquals(listOf(Occasion.RAMADAN), DayGuide.occasions(monday))
        assertEquals(listOf(Occasion.RAMADAN), DayGuide.occasions(g(HijriDay.RAMADAN, 14)))
        assertEquals(Occasion.RAMADAN_LAST_TEN, DayGuide.occasions(g(HijriDay.RAMADAN, 21)).first())
    }

    @Test fun `white days in rajab also mark the sacred month, with one fast`() {
        val plan = DayGuide.plan(g(HijriDay.RAJAB, 13))
        assertEquals(Occasion.WHITE_DAYS, plan.main)
        assertTrue(Occasion.SACRED_MONTH in plan.occasions)
        assertEquals(1, plan.deeds.count { it == DayDeed.FAST })
        assertTrue(plan.deeds.size <= DayGuide.MAX_DEEDS)
    }

    @Test fun `seasons headline only on their first day`() {
        val first = DayGuide.plan(g(HijriDay.RAJAB, 1))
        val firstIsWeekday = first.occasions.any { it.tone == OccasionTone.WEEKDAY }
        if (!firstIsWeekday) assertEquals(Occasion.SACRED_MONTH, first.main)
        val later = find { d, h -> h.month == HijriDay.RAJAB && h.day in 4..12 && d.dayOfWeek == DayOfWeek.SATURDAY }
        val plan = DayGuide.plan(later)
        assertNull(plan.main)
        assertEquals(listOf(Occasion.SACRED_MONTH), plan.others)
        assertNotNull(plan.tip)
        assertEquals(DayGuide.MIN_DEEDS, plan.deeds.size)
        assertEquals(plan.deeds.distinct(), plan.deeds)
    }

    @Test fun `shawwal keeps its fast in the list after day one`() {
        val plan = DayGuide.plan(find { d, h -> h.month == HijriDay.SHAWWAL && h.day in 4..12 && d.dayOfWeek == DayOfWeek.SATURDAY })
        assertNull(plan.main)
        assertTrue(DayDeed.FAST in plan.deeds)
        assertEquals(plan.tip, plan.deeds.first())
    }

    @Test fun `the headline's deeds come first`() {
        val monday = find { d, h -> h.month == HijriDay.RAJAB && h.day in 4..12 && d.dayOfWeek == DayOfWeek.MONDAY }
        val plan = DayGuide.plan(monday)
        assertEquals(Occasion.MONDAY, plan.main)
        assertEquals(DayDeed.FAST, plan.deeds.first())
    }

    @Test fun `quiet headline days are topped up to three deeds`() {
        val monday = find { d, h -> h.month == 2 && h.day !in 13..15 && d.dayOfWeek == DayOfWeek.MONDAY }
        val plan = DayGuide.plan(monday)
        assertEquals(Occasion.MONDAY, plan.main)
        assertEquals(DayGuide.MIN_DEEDS, plan.deeds.size)
    }

    @Test fun `ordinary days feature a rotating sunnah`() {
        val day = find { d, h -> h.month == 2 && h.day !in 13..15 && d.dayOfWeek == DayOfWeek.TUESDAY }
        val plan = DayGuide.plan(day)
        assertTrue(plan.occasions.isEmpty())
        assertNotNull(plan.tip)
        assertEquals(3, plan.deeds.size)
        assertEquals(plan.tip, plan.deeds.first())
        assertNotEquals(plan.tip, DayGuide.plan(day.plusDays(7)).tip)
    }

    @Test fun `excused ordinary days skip prayers that need purity`() {
        val duhaDay = find { d, h -> h.month == 2 && h.day !in 13..15 && d.dayOfWeek !in setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY) && DayGuide.plan(d).tip == DayDeed.DUHA }
        val plan = DayGuide.plan(duhaDay, excused = true)
        assertTrue(plan.deeds.none { it.needsPurity })
        assertEquals(plan.deeds.first(), plan.tip)
    }

    @Test fun `friday hides behind its own card`() {
        val friday = find { d, h -> h.month == 2 && h.day !in 13..15 && d.dayOfWeek == DayOfWeek.FRIDAY }
        assertEquals(Occasion.FRIDAY, DayGuide.plan(friday).main)
        val hidden = DayGuide.plan(friday, hideFriday = true)
        assertNull(hidden.main)
        assertTrue(hidden.occasions.isEmpty())
        assertNotNull(hidden.tip)
    }

    @Test fun `tonight notes`() {
        assertEquals(TonightNote.QADR_NIGHT, DayGuide.tonight(g(HijriDay.RAMADAN, 21))?.note)
        assertEquals(TonightNote.RAMADAN_NIGHT, DayGuide.tonight(g(HijriDay.RAMADAN, 22))?.note)
        assertEquals(TonightNote.EID_FITR_EVE, DayGuide.tonight(g(HijriDay.SHAWWAL, 1))?.note)
        assertEquals(TonightNote.EID_FITR_EVE, DayGuide.tonight(g(HijriDay.SHAWWAL, 1), excused = true)?.note)
        val monday = find { d, h -> h.month == 2 && h.day !in 13..15 && d.dayOfWeek == DayOfWeek.MONDAY }
        assertEquals(Tonight(TonightNote.FAST_AHEAD, Occasion.MONDAY), DayGuide.tonight(monday))
        assertNull(DayGuide.tonight(monday, excused = true))
        assertNull(DayGuide.tonight(g(HijriDay.DHU_AL_HIJJAH, 11)))
    }

    @Test fun `a monday fast is offered inside a season, but the season alone isn't`() {
        val monday = find { d, h -> h.month == HijriDay.RAJAB && h.day in 4..12 && d.dayOfWeek == DayOfWeek.MONDAY }
        assertEquals(Tonight(TonightNote.FAST_AHEAD, Occasion.MONDAY), DayGuide.tonight(monday))
        val saturday = find { d, h -> h.month == HijriDay.MUHARRAM && h.day in 15..25 && d.dayOfWeek == DayOfWeek.SATURDAY }
        assertNull(DayGuide.tonight(saturday))
    }

    @Test fun `plan carries the night ahead`() {
        val eve = g(HijriDay.RAMADAN, 20)
        assertEquals(TonightNote.QADR_NIGHT, DayGuide.plan(eve, nightAhead = eve.plusDays(1)).tonight?.note)
        assertNull(DayGuide.plan(eve).tonight)
    }

    @Test fun `coming up finds the next big day`() {
        assertEquals(ComingUp(Occasion.ARAFAH, 8), DayGuide.comingUp(g(HijriDay.DHU_AL_HIJJAH, 1)))
        assertEquals(Occasion.RAMADAN, DayGuide.comingUp(g(HijriDay.SHABAN, 20))?.occasion)
    }

    @Test fun `offset shifts the hijri date`() {
        val d = g(HijriDay.SHAWWAL, 1)
        assertEquals(HijriDay.of(d.minusDays(1)), HijriDay.of(d, -1))
        // A day late locally: Umm al-Qura's Eid is still Ramadan here.
        assertEquals(Occasion.RAMADAN_LAST_TEN, DayGuide.occasions(d, -1).first())
        assertEquals(Occasion.EID_FITR, DayGuide.occasions(d.plusDays(1), -1).first())
    }

    @Test fun `day deeds earn hasanah up to the daily cap`() {
        val four = List(5) { DeedEntry(DeedCategory.DAY_DEED) }
        assertEquals(4 * 40, XpEngine.calculateDay(FardDay(), four).deedBaseXp)
        assertEquals(0, XpEngine.marginalXp(FardDay(), four.take(4), DeedEntry(DeedCategory.DAY_DEED)))
        assertTrue(DayDeed.entries.filter { it.category != DeedCategory.DAY_DEED }.all { it.category.manual })
    }
}
