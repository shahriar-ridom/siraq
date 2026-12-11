package app.wakt.ui.journey

import app.wakt.ui.tour.tourTarget
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.ui.deeds.DeedsScreen
import app.wakt.ui.squads.SquadsScreen

/** Tab indexes for [JourneyScreen]. */
const val JOURNEY_DEEDS = 0
const val JOURNEY_SQUADS = 1

/**
 * Your progress in one place: the deeds you log and the squads you rank in. Both were
 * top-level tabs before; together they read as one journey and free a slot in the toolbar.
 * Logging a deed is the main action here, so the toolbar shows its FAB only on this tab.
 */
@Composable
fun JourneyScreen(tab: Int, onTab: (Int) -> Unit) {
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = top + 8.dp)) {
            Row(
                Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // One line that shrinks rather than wraps: large fonts and Bangla share the row with the switch.
                Text(
                    stringResource(R.string.nav_journey), style = MaterialTheme.typography.headlineLarge, maxLines = 1,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = MaterialTheme.typography.headlineLarge.fontSize),
                    modifier = Modifier.weight(1f),
                )
                SingleChoiceSegmentedButtonRow(Modifier.tourTarget(app.wakt.ui.tour.TourSpot.JOURNEY_SWITCH)) {
                    listOf(R.string.nav_deeds, R.string.nav_squads).forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = tab == i,
                            onClick = { onTab(i) },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                            icon = {},
                        ) { Text(stringResource(label)) }
                    }
                }
            }
            when (tab) {
                JOURNEY_SQUADS -> SquadsScreen(embedded = true)
                else -> DeedsScreen(embedded = true)
            }
        }
    }
}
