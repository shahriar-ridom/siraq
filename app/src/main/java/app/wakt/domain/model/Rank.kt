package app.wakt.domain.model

/** [ceilingXp] is exclusive; null for the open-ended top tier. */
enum class RankTier(val floorXp: Int, val ceilingXp: Int?) {
    SALIK(0, 1_500),
    MURABIT(1_500, 4_500),
    MUSALLI(4_500, 10_000),
    MUHSIN(10_000, 20_000),
    SABIQUN(20_000, 35_000),
    MUTTAQI(35_000, null),
}

/** Competitive convention: III is the entry division, I the highest. */
enum class Division(val label: String) { III("III"), II("II"), I("I") }

data class Rank(
    val tier: RankTier,
    val division: Division,
    val xp: Int,
    /** XP at which the current division began. */
    val divisionFloorXp: Int,
    /** XP needed for the next division, or null at Muttaqi I. */
    val nextDivisionXp: Int?,
) {
    val isMax: Boolean get() = nextDivisionXp == null

    /** 0f..1f toward [nextDivisionXp]; 1f at max rank. */
    val progress: Float
        get() = nextDivisionXp?.let { (xp - divisionFloorXp).toFloat() / (it - divisionFloorXp) } ?: 1f

    val xpToNext: Int get() = nextDivisionXp?.let { it - xp } ?: 0

    /** Total ordering across tiers and divisions, for rank-up detection. */
    val ordinal: Int get() = tier.ordinal * Division.entries.size + division.ordinal
}
