package app.wakt.ui.deeds

import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.layout.height
import androidx.compose.ui.res.stringResource
import app.wakt.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.domain.model.DeedCategory

/** FAB target: one-tap logging for every category, with the live multiplier. */
@Composable
fun DeedsBottomSheet(
    onDismiss: () -> Unit,
    xpEvents: kotlinx.coroutines.flow.Flow<app.wakt.data.repository.XpEvent>,
    vm: DeedsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
      // The sheet is its own window, so it carries the celebration while open; the app-level one pauses.
      androidx.compose.foundation.layout.Box {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column {
                Text(stringResource(R.string.log_good_deed), style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (state.multiplierActive) stringResource(R.string.mult_active_body) else stringResource(R.string.mult_locked_body, state.fard.prayedCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Fixed 3-column grid: every tile the same size, no ragged wrap.
            val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.quests.filter { it.category != DeedCategory.CUSTOM }.chunked(3).forEach { row ->
                    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { q ->
                            androidx.compose.material3.Surface(
                                onClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm); vm.log(q.category) },
                                enabled = !q.capped,
                                shape = MaterialTheme.shapes.large,
                                color = if (q.capped) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f).height(96.dp).bouncy(),
                            ) {
                                Column(
                                    Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp, androidx.compose.ui.Alignment.CenterVertically),
                                ) {
                                    Icon(if (q.capped) androidx.compose.material.icons.Icons.Rounded.Check else q.category.icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(q.category.shortLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    if (!q.capped) Text(stringResource(R.string.plus_n, q.nextXp), style = WaktTheme.numerals.xpDelta, color = WaktTheme.colors.gold)
                                }
                            }
                        }
                        repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            CustomDeedCard(state.quests.firstOrNull { it.category == DeedCategory.CUSTOM }, onAdd = { vm.log(DeedCategory.CUSTOM, label = it) })
        }
        app.wakt.ui.components.XpCelebrationHost(xpEvents, Modifier.align(androidx.compose.ui.Alignment.TopCenter))
      }
    }
}
