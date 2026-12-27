package app.wakt.domain.hadith

import app.wakt.domain.day.Occasion
import app.wakt.domain.model.DeedCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HadithGuideTest {
    private val day = LocalDate.of(2026, 12, 27)
    private fun refs(ids: IntRange, topic: Int, graded: Boolean = true, length: Int = 200) = ids.map { HadithRef(it, setOf(topic), graded, length) }

    private val library = refs(1..300, 5) + refs(301..310, 472) + refs(311..320, 524) + refs(321..330, 511) + refs(331..340, 457) + refs(341..350, 12)

    private fun deck(date: LocalDate = day, all: List<HadithRef> = library, occasions: List<Occasion> = emptyList(), deeds: Map<DeedCategory, Int> = emptyMap(), prayed: Int = 0) =
        HadithGuide.deck(date, all, occasions, deeds, prayed)

    @Test fun `a plain day is a full deck of everyday hadiths`() {
        val d = deck()
        assertEquals(HadithGuide.DECK_SIZE, d.size)
        assertEquals(d.size, d.map { it.id }.toSet().size)
        assertTrue(d.all { it.reason == HadithReason.DAILY })
    }

    @Test fun `the deck holds still all day and changes the next`() {
        assertEquals(deck(), deck())
        assertTrue(deck().none { p -> p.id in deck(day.plusDays(1)).map { it.id } })
    }

    @Test fun `everyday hadiths go round before one repeats`() {
        val days = 300 / HadithGuide.DECK_SIZE
        val seen = (0 until days).flatMap { i -> deck(day.plusDays(i.toLong())).map { it.id } }
        assertEquals(300, seen.toSet().size)
    }

    @Test fun `the day leads, then the person, then everyday`() {
        val d = deck(occasions = listOf(Occasion.FRIDAY), deeds = mapOf(DeedCategory.SADAQAH to 1, DeedCategory.QURAN_PAGE to 3), prayed = 20)
        assertEquals(listOf(HadithReason.FRIDAY, HadithReason.YOU_QURAN, HadithReason.YOU_CHARITY, HadithReason.YOU_SALAH), d.take(4).map { it.reason })
        assertTrue(d.first().id in 301..310)
        assertTrue(d.drop(4).all { it.reason == HadithReason.DAILY })
        assertEquals(HadithGuide.DECK_SIZE, d.size)
    }

    @Test fun `an occasion without its own hadiths gives way to the next`() {
        assertEquals(HadithReason.FASTING, deck(occasions = listOf(Occasion.SACRED_MONTH, Occasion.MONDAY)).first().reason)
    }

    @Test fun `ungraded and long hadiths are never suggested`() {
        val all = refs(1..5, 5, graded = false) + refs(6..10, 5, length = HadithGuide.MAX_CARD_LENGTH + 1) + refs(11..13, 5)
        assertEquals(setOf(11, 12, 13), deck(all = all).map { it.id }.toSet())
    }

    @Test fun `no hadiths, no deck`() = assertTrue(deck(all = emptyList(), occasions = listOf(Occasion.FRIDAY), prayed = 5).isEmpty())
}
