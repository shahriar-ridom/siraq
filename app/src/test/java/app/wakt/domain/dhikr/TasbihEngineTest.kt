package app.wakt.domain.dhikr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TasbihEngineTest {
    private fun tapN(targets: List<Int>, n: Int, from: TasbihProgress = TasbihProgress()): Pair<TasbihProgress, List<TasbihPulse>> {
        var p = from
        val pulses = mutableListOf<TasbihPulse>()
        repeat(n) { TasbihEngine.tap(targets, p).also { p = it.progress; pulses += it.pulse } }
        return p to pulses
    }

    @Test fun `single target ticks then completes and holds the count`() {
        val (p, pulses) = tapN(listOf(33), 33)
        assertEquals(TasbihProgress(count = 33, rounds = 1), p)
        assertEquals(32, pulses.count { it == TasbihPulse.TICK })
        assertEquals(TasbihPulse.DONE, pulses.last())
        assertTrue(TasbihEngine.isFinished(listOf(33), p))
    }

    @Test fun `tap after done starts a new round`() {
        val (p, _) = tapN(listOf(33), 34)
        assertEquals(TasbihProgress(count = 1, rounds = 1), p)
    }

    @Test fun `routine advances through steps`() {
        val targets = TasbihRoutine.AFTER_SALAH.steps.map { it.second }
        val (afterFirst, pulses) = tapN(targets, 33)
        assertEquals(TasbihProgress(step = 1, count = 0), afterFirst)
        assertEquals(TasbihPulse.STEP, pulses.last())
        val (end, endPulses) = tapN(targets, 100)
        assertEquals(TasbihProgress(step = 3, count = 1, rounds = 1), end)
        assertEquals(TasbihPulse.DONE, endPulses.last())
        assertEquals(3, endPulses.count { it == TasbihPulse.STEP })
    }

    @Test fun `before sleep routine totals one hundred`() {
        assertEquals(100, TasbihRoutine.BEFORE_SLEEP.steps.sumOf { it.second })
        assertEquals(100, TasbihRoutine.AFTER_SALAH.steps.sumOf { it.second })
    }

    @Test fun `open ended count pulses every 33`() {
        val (p, pulses) = tapN(listOf(0), 99)
        assertEquals(99, p.count)
        assertEquals(3, pulses.count { it == TasbihPulse.MILESTONE })
        assertFalse(TasbihEngine.isFinished(listOf(0), p))
    }

    @Test fun `undo steps back across a routine boundary and out of done`() {
        val targets = listOf(3, 3)
        assertEquals(TasbihProgress(step = 0, count = 2), TasbihEngine.undo(targets, TasbihProgress(step = 1, count = 0)))
        assertEquals(TasbihProgress(step = 1, count = 2, rounds = 0), TasbihEngine.undo(targets, TasbihProgress(step = 1, count = 3, rounds = 1)))
        assertEquals(TasbihProgress(), TasbihEngine.undo(targets, TasbihProgress()))
    }

    @Test fun `fraction spans the whole routine`() {
        val targets = listOf(33, 33, 34)
        assertEquals(0.5f, TasbihEngine.fraction(targets, TasbihProgress(step = 1, count = 17)), 0.001f)
        assertEquals(1f, TasbihEngine.fraction(targets, TasbihProgress(step = 2, count = 34)), 0.001f)
    }

    @Test fun `mode keys round trip`() {
        listOf(
            TasbihMode.Free,
            TasbihMode.Single(Dhikr.HAWQALA),
            TasbihMode.Routine(TasbihRoutine.BEFORE_SLEEP),
            TasbihMode.Dua("leave_home"),
        ).forEach { assertEquals(it, TasbihMode.fromKey(it.key)) }
        assertEquals(TasbihMode.Default, TasbihMode.fromKey("d:nonsense"))
    }
}
