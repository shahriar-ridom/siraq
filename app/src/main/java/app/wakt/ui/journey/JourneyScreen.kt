package app.wakt.ui.journey

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.ui.components.TitleTabs
import app.wakt.ui.deeds.DeedsScreen
import app.wakt.ui.progress.ProgressScreen
import app.wakt.ui.squads.SquadsScreen
import app.wakt.ui.tour.TourSpot
import app.wakt.ui.tour.tourTarget

/** Tab indexes for [JourneyScreen]. */
const val JOURNEY_DEEDS = 0
const val JOURNEY_PROGRESS = 1
const val JOURNEY_SQUADS = 2

/**
 * Your progress in one place: the deeds you log, how the year has gone, and the squads you rank
 * in. Logging a deed is the main action here, so the toolbar shows its FAB only on this tab.
 */
@Composable
fun JourneyScreen(tab: Int, onTab: (Int) -> Unit) {
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    Column(Modifier.fillMaxSize().padding(top = top + 8.dp)) {
        TitleTabs(listOf(R.string.nav_deeds, R.string.nav_progress, R.string.nav_squads), tab, onTab, Modifier.tourTarget(TourSpot.JOURNEY_SWITCH))
        when (tab) {
            JOURNEY_SQUADS -> SquadsScreen(embedded = true)
            JOURNEY_PROGRESS -> ProgressScreen()
            else -> DeedsScreen(embedded = true)
        }
    }
}
