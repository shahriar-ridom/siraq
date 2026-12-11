package app.wakt.domain.engine

import app.wakt.domain.model.FardDay
import app.wakt.domain.model.Prayer

/** GitHub-style tile intensity, 0..4. */
object ContributionLevel {
    const val MAX = 4

    fun of(fard: FardDay, deedCount: Int): Int = when {
        fard.prayedCount == 0 -> 0
        fard.prayedCount <= 2 -> 1
        fard.prayedCount <= 4 -> 2
        fard.onTimeCount == Prayer.entries.size && deedCount > 0 -> 4
        else -> 3
    }
}
