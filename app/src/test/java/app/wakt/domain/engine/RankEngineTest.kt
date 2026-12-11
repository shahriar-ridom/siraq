package app.wakt.domain.engine

import app.wakt.domain.model.Division
import app.wakt.domain.model.RankTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RankEngineTest {
    @Test fun `zero xp is Salik III`() {
        val r = RankEngine.rankFor(0)
        assertEquals(RankTier.SALIK, r.tier)
        assertEquals(Division.III, r.division)
        assertEquals(500, r.nextDivisionXp)
        assertEquals(0f, r.progress, 0f)
    }

    @Test fun `negative xp clamps to zero`() {
        assertEquals(0, RankEngine.rankFor(-40).xp)
    }

    @Test fun `tier boundaries`() {
        assertEquals(RankTier.SALIK, RankEngine.rankFor(1_499).tier)
        assertEquals(RankTier.MURABIT, RankEngine.rankFor(1_500).tier)
        assertEquals(RankTier.MUSALLI, RankEngine.rankFor(4_500).tier)
        assertEquals(RankTier.MUHSIN, RankEngine.rankFor(10_000).tier)
        assertEquals(RankTier.SABIQUN, RankEngine.rankFor(20_000).tier)
        assertEquals(RankTier.MUTTAQI, RankEngine.rankFor(35_000).tier)
    }

    @Test fun `divisions split each tier in thirds`() {
        assertEquals(listOf(0, 500, 1_000), RankEngine.divisionFloors(RankTier.SALIK))
        assertEquals(listOf(4_500, 6_333, 8_166), RankEngine.divisionFloors(RankTier.MUSALLI))
        assertEquals(Division.I, RankEngine.rankFor(1_499).division)
        assertEquals(1_500, RankEngine.rankFor(1_499).nextDivisionXp)
    }

    @Test fun `progress within division`() {
        val r = RankEngine.rankFor(2_000) // Murabit III: 1500..2500
        assertEquals(Division.III, r.division)
        assertEquals(0.5f, r.progress, 0.0001f)
        assertEquals(500, r.xpToNext)
    }

    @Test fun `vanguard I is max`() {
        val r = RankEngine.rankFor(1_000_000)
        assertEquals(Division.I, r.division)
        assertNull(r.nextDivisionXp)
        assertTrue(r.isMax)
        assertEquals(1f, r.progress, 0f)
    }

    @Test fun `rank up detection crosses divisions and tiers`() {
        assertTrue(RankEngine.isRankUp(499, 500))
        assertTrue(RankEngine.isRankUp(1_400, 1_600))
        assertFalse(RankEngine.isRankUp(500, 999))
    }
}
