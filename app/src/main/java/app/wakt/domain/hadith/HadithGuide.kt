package app.wakt.domain.hadith

import app.wakt.domain.day.Occasion
import app.wakt.domain.model.DeedCategory
import java.time.LocalDate
import kotlin.random.Random

/** What choosing needs to know about a hadith; the text itself is read only when it's shown. */
data class HadithRef(
    val id: Int,
    /** HadeethEnc category numbers the hadith is filed under. */
    val topics: Set<Int>,
    /** The source itself grades it authentic (sahih) or good (hasan). */
    val graded: Boolean,
    /** Letters in the text, in the language being read. */
    val length: Int,
)

/** Why a hadith is in today's deck, shown above it. */
enum class HadithReason {
    // The day.
    FRIDAY, RAMADAN, LAST_TEN, EID, DHUL_HIJJAH, FASTING,
    // The person: what they logged this week.
    YOU_QURAN, YOU_CHARITY, YOU_NIGHT, YOU_FAST, YOU_DHIKR, YOU_SALAH,
    /** Neither: the day's turn through virtues and manners. */
    DAILY,
}

data class HadithPick(val id: Int, val reason: HadithReason)

/**
 * Pure rules for the hadiths offered each day. Which hadith fits which day or deed is
 * HadeethEnc's own filing (its category numbers below), never a judgement made here. The deck
 * depends only on the date and what the phone already knows, so it holds still all day and
 * nothing about the person leaves the phone.
 */
object HadithGuide {
    const val DECK_SIZE = 12
    /** A card shows a hadith whole or not at all: longer ones stay in the hadith section. */
    const val MAX_CARD_LENGTH = 450
    /** The days looked back over for "you" hadiths. */
    const val LOOKBACK_DAYS = 7
    /** "Virtues and Manners", the category everyday hadiths come from. */
    private const val EVERYDAY = 5

    /** HadeethEnc categories for an occasion, or null when none is filed for it. */
    private fun day(o: Occasion): Pair<HadithReason, Set<Int>>? = when (o) {
        Occasion.FRIDAY -> HadithReason.FRIDAY to setOf(472)
        Occasion.RAMADAN -> HadithReason.RAMADAN to setOf(726, 512, 513, 514, 521)
        Occasion.RAMADAN_LAST_TEN -> HadithReason.LAST_TEN to setOf(526, 525)
        Occasion.EID_FITR -> HadithReason.EID to setOf(721, 486, 509)
        Occasion.EID_ADHA, Occasion.TASHRIQ -> HadithReason.EID to setOf(721, 486, 551)
        Occasion.ARAFAH, Occasion.DHUL_HIJJAH_TEN -> HadithReason.DHUL_HIJJAH to setOf(533, 532)
        Occasion.ASHURA, Occasion.TASUA, Occasion.WHITE_DAYS, Occasion.SHAWWAL, Occasion.MUHARRAM, Occasion.SHABAN,
        Occasion.MONDAY, Occasion.THURSDAY -> HadithReason.FASTING to setOf(524)
        Occasion.SACRED_MONTH -> null
    }

    private val PERSON = listOf(
        Triple(DeedCategory.QURAN_PAGE, HadithReason.YOU_QURAN, setOf(12)),
        Triple(DeedCategory.SADAQAH, HadithReason.YOU_CHARITY, setOf(511)),
        Triple(DeedCategory.TAHAJJUD_WITR, HadithReason.YOU_NIGHT, setOf(484)),
        Triple(DeedCategory.VOLUNTARY_FAST, HadithReason.YOU_FAST, setOf(524)),
        Triple(DeedCategory.ADHKAR, HadithReason.YOU_DHIKR, setOf(278)),
    )
    private val SALAH = setOf(457, 469)

    /**
     * Today's hadiths, best first: one for the day, one or two for what the person has been
     * doing, then everyday ones. [occasions] come in the order [app.wakt.domain.day.DayGuide]
     * gives them; [deeds] counts what was logged in the last [LOOKBACK_DAYS] days and [prayed]
     * the fard prayers.
     */
    fun deck(date: LocalDate, all: List<HadithRef>, occasions: List<Occasion>, deeds: Map<DeedCategory, Int>, prayed: Int): List<HadithPick> {
        val usable = all.filter { it.graded && it.length <= MAX_CARD_LENGTH }.sortedBy { it.id }
        val day = date.toEpochDay()
        val picks = LinkedHashMap<Int, HadithReason>()

        /** The next [n] of [topics] in turn: a fixed shuffle, walked [step] further each day. */
        fun add(reason: HadithReason, topics: Set<Int>, n: Int, step: Int = n) {
            val pool = usable.filter { h -> h.topics.any(topics::contains) }.shuffled(Random(reason.ordinal + 1))
            if (pool.isEmpty()) return
            val start = Math.floorMod(day * step, pool.size.toLong()).toInt()
            pool.indices.asSequence().map { pool[(start + it) % pool.size] }
                .filter { it.id !in picks }.take(n).forEach { picks[it.id] = reason }
        }

        occasions.firstNotNullOfOrNull(::day)?.let { (reason, topics) -> add(reason, topics, 1) }
        PERSON.filter { (deeds[it.first] ?: 0) > 0 }
            // The deed logged most leads; ties keep the order above.
            .sortedByDescending { deeds.getValue(it.first) }
            .take(2).forEach { (_, reason, topics) -> add(reason, topics, 1) }
        if (prayed > 0) add(HadithReason.YOU_SALAH, SALAH, 1)
        add(HadithReason.DAILY, setOf(EVERYDAY), DECK_SIZE - picks.size, step = DECK_SIZE)
        return picks.map { (id, reason) -> HadithPick(id, reason) }
    }
}
