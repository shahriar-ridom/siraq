package app.wakt.domain.engine

import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.DeedEntry
import app.wakt.domain.model.FardDay
import app.wakt.domain.model.PrayerStatus

data class DayXp(
    val fardXp: Int,
    /** Deed XP after per-category caps, before the multiplier. */
    val deedBaseXp: Int,
    val multiplierActive: Boolean,
    /** Deed XP after the multiplier. */
    val deedXp: Int,
) {
    val total: Int get() = fardXp + deedXp
}

/**
 * Pure XP rules. A day's XP is always recomputed from its full log rather than accumulated
 * as deltas, so the 5/5 multiplier applies to deeds logged before Isha too, and un-logging a
 * prayer cleanly removes what it unlocked.
 */
object XpEngine {
    const val FARD_BASE_XP = 100
    const val ON_TIME_BONUS_XP = 50
    // 1.5x as an integer ratio: no float rounding drift between devices and the server.
    private const val MULTIPLIER_NUM = 3
    private const val MULTIPLIER_DEN = 2

    fun fardXp(status: PrayerStatus): Int = when (status) {
        PrayerStatus.NONE -> 0
        PrayerStatus.PRAYED -> FARD_BASE_XP
        PrayerStatus.ON_TIME -> FARD_BASE_XP + ON_TIME_BONUS_XP
    }

    /** Units of [category] that earn XP, given everything logged that day. */
    fun cappedUnits(category: DeedCategory, deeds: List<DeedEntry>): Int =
        deeds.filter { it.category == category }.sumOf { it.quantity }.coerceAtMost(category.dailyCap)

    fun calculateDay(fard: FardDay, deeds: List<DeedEntry>): DayXp {
        val fardXp = fard.statuses.values.sumOf(::fardXp)
        val deedBase = DeedCategory.entries.sumOf { cappedUnits(it, deeds) * it.xpPerUnit }
        val active = fard.isComplete
        val deedXp = if (active) deedBase * MULTIPLIER_NUM / MULTIPLIER_DEN else deedBase
        return DayXp(fardXp, deedBase, active, deedXp)
    }

    /** XP that logging [deed] right now would add, after caps and the multiplier. 0 means capped. */
    fun marginalXp(fard: FardDay, deeds: List<DeedEntry>, deed: DeedEntry): Int =
        calculateDay(fard, deeds + deed).total - calculateDay(fard, deeds).total
}
