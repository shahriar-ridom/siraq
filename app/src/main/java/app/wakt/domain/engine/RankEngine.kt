package app.wakt.domain.engine

import app.wakt.domain.model.Division
import app.wakt.domain.model.Rank
import app.wakt.domain.model.RankTier

object RankEngine {
    /** Muttaqi has no ceiling; its divisions are spaced by this much XP. */
    const val TOP_TIER_DIVISION_SPAN = 10_000

    fun rankFor(xp: Int): Rank {
        val safeXp = xp.coerceAtLeast(0)
        val tier = RankTier.entries.last { safeXp >= it.floorXp }
        val floors = divisionFloors(tier)
        val index = floors.indexOfLast { safeXp >= it }
        val next = floors.getOrNull(index + 1) ?: tier.ceilingXp
        return Rank(
            tier = tier,
            division = Division.entries[index],
            xp = safeXp,
            divisionFloorXp = floors[index],
            nextDivisionXp = next,
        )
    }

    /** Floors of divisions III, II, I. Uneven spans (e.g. Musalli's 5,500) round down. */
    fun divisionFloors(tier: RankTier): List<Int> {
        val span = tier.ceilingXp?.minus(tier.floorXp) ?: (TOP_TIER_DIVISION_SPAN * 3)
        return List(3) { i -> tier.floorXp + span * i / 3 }
    }

    fun isRankUp(beforeXp: Int, afterXp: Int): Boolean =
        rankFor(afterXp).ordinal > rankFor(beforeXp).ordinal
}
