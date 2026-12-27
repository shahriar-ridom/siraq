package app.wakt.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.theme.HeatmapCardShape
import app.wakt.core.designsystem.theme.Space
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.ui.components.ContributionHeatmap
import app.wakt.ui.components.EightPointStarShape
import app.wakt.ui.components.HeatmapLegend
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import app.wakt.ui.home.DayDetailsSheet
import app.wakt.ui.tour.TourSpot
import app.wakt.ui.tour.tourTarget

/** Journey's look back: the two streaks and the year of salah, a square a day. */
@Composable
fun ProgressScreen(vm: ProgressViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val details by vm.details.collectAsStateWithLifecycle()
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.m, bottom = insets.calculateBottomPadding() + 112.dp),
        verticalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        item(key = "streak") { StreakRow(state) }
        item(key = "heatmap") {
            Card(modifier = Modifier.tourTarget(TourSpot.HEATMAP), border = rimBorder(), elevation = sheetElevation(), shape = HeatmapCardShape, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.home_year_title), style = MaterialTheme.typography.titleMedium)
                    ContributionHeatmap(levels = state.levels, today = state.today, selected = details?.date, onDayClick = vm::openDay)
                    // Under the squares, on its own line, so large fonts never squeeze it.
                    Box(Modifier.align(Alignment.End)) { HeatmapLegend() }
                }
            }
        }
        item(key = "verse") { VerseFooter() }
    }
    details?.let { DayDetailsSheet(it, onDismiss = vm::closeDay) }
}

@Composable
private fun StreakRow(state: ProgressState) {
    val stats = state.stats
    if (!state.excused && (stats?.strictFardStreak ?: 0) == 0 && (stats?.activeIbadahStreak ?: 0) == 0) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxWidth().padding(Space.screen), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(WaktTheme.colors.ember.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = WaktTheme.colors.ember, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.streak_empty_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.streak_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StreakCard(stringResource(R.string.streak_fard), stringResource(R.string.streak_fard_caption), stats?.strictFardStreak ?: 0, Icons.Rounded.LocalFireDepartment, WaktTheme.colors.ember, state.excused, Modifier.weight(1f))
        StreakCard(stringResource(R.string.streak_ibadah), stringResource(R.string.streak_ibadah_caption), stats?.activeIbadahStreak ?: 0, Icons.Rounded.Spa, WaktTheme.colors.gold, state.excused, Modifier.weight(1f))
    }
}

@Composable
private fun StreakCard(title: String, caption: String, days: Int, icon: ImageVector, accent: androidx.compose.ui.graphics.Color, frozen: Boolean, modifier: Modifier) {
    Card(modifier, border = rimBorder(), elevation = sheetElevation(), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (frozen) Icons.Rounded.AcUnit else icon,
                    contentDescription = if (frozen) stringResource(R.string.frozen) else null,
                    tint = if (frozen) MaterialTheme.colorScheme.primary else accent,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(6.dp))
                app.wakt.core.designsystem.motion.RollingText(stringResource(R.string.progress_count, days), style = WaktTheme.numerals.streak)
            }
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(if (frozen) stringResource(R.string.frozen_caption) else caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Start)
        }
    }
}

/** Surah An-Nisa 4:103, the verse behind the word "wakt". Closes the look back. */
@Composable
private fun VerseFooter() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(10.dp).clip(EightPointStarShape).background(WaktTheme.colors.gold.copy(alpha = 0.6f)))
        Text(
            "إِنَّ ٱلصَّلَوٰةَ كَانَتْ عَلَى ٱلْمُؤْمِنِينَ كِتَٰبًا مَّوْقُوتًا",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.verse_4_103),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
