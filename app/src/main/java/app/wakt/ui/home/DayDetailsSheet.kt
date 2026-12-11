package app.wakt.ui.home

import app.wakt.ui.deeds.displayLabel

import androidx.compose.ui.res.stringResource
import app.wakt.R
import app.wakt.core.i18n.L10n
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.domain.engine.LunarSeason
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import app.wakt.reminders.displayName
import app.wakt.ui.deeds.label
import java.time.format.DateTimeFormatter


/** Heatmap tile inspection: date, the five prayers, deeds and XP for that day. */
@Composable
fun DayDetailsSheet(details: DayDetails, onDismiss: () -> Unit) {
    val mono = WaktTheme.numerals.tooltip
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(L10n.date(stringResource(R.string.date_full_pattern), details.date), style = MaterialTheme.typography.titleLarge)
            Text(L10n.hijriDate(details.date), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val log = details.log
            Text(stringResource(R.string.xp_amount, log?.totalXp ?: 0), style = WaktTheme.numerals.xpDelta, color = WaktTheme.colors.gold)
            if (log?.excused == true) Text(stringResource(R.string.day_excused), style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            Prayer.entries.forEach { p ->
                val status = log?.fard?.get(p) ?: PrayerStatus.NONE
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.displayName, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(when (status) { PrayerStatus.NONE -> R.string.status_not_logged; PrayerStatus.PRAYED -> R.string.status_prayed; PrayerStatus.ON_TIME -> R.string.status_on_time }),
                        style = mono,
                        color = if (status.isPrayed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider()
            if (details.deeds.isEmpty()) {
                Text(stringResource(R.string.no_deeds_logged), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else details.deeds.forEach { d ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(d.displayLabel, style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.times_n, d.quantity), style = mono)
                }
            }
        }
    }
}
