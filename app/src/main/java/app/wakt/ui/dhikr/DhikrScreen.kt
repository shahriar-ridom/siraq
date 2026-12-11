package app.wakt.ui.dhikr

import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.wakt.R

/** The Dhikr tab: a tasbih counter and a library of everyday duas. */
@Composable
fun DhikrScreen(
    tasbih: TasbihViewModel = hiltViewModel(),
    duas: DuasViewModel = hiltViewModel(),
    link: app.wakt.reminders.FridayLink? = null,
    onLinkOpened: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var duaCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var readingDuas by androidx.compose.runtime.remember { mutableStateOf(false) }
    // Friday links: the salawat counter, or the Jumu'ah duas.
    androidx.compose.runtime.LaunchedEffect(link) {
        when (link) {
            app.wakt.reminders.FridayLink.SALAWAT -> { tasbih.select(app.wakt.domain.dhikr.TasbihMode.Single(app.wakt.domain.dhikr.Dhikr.SALAWAT)); tab = 0 }
            app.wakt.reminders.FridayLink.DUAS -> { duaCategory = JUMUAH_DUAS; tab = 1 }
            app.wakt.reminders.FridayLink.ADHKAR -> { duaCategory = MORNING_EVENING_DUAS; tab = 1 }
            app.wakt.reminders.FridayLink.TASBIH -> { tasbih.select(single(app.wakt.domain.dhikr.Dhikr.SUBHANALLAHI_WA_BIHAMDIHI)); tab = 0 }
            app.wakt.reminders.FridayLink.ISTIGHFAR -> { tasbih.select(single(app.wakt.domain.dhikr.Dhikr.ASTAGHFIRULLAH)); tab = 0 }
            app.wakt.reminders.FridayLink.TAHLIL -> { tasbih.select(single(app.wakt.domain.dhikr.Dhikr.TAHLIL_FULL)); tab = 0 }
            app.wakt.reminders.FridayLink.TAKBIR -> { tasbih.select(single(app.wakt.domain.dhikr.Dhikr.ALLAHU_AKBAR)); tab = 0 }
            app.wakt.reminders.FridayLink.QADR -> { tasbih.select(app.wakt.domain.dhikr.TasbihMode.Dua(QADR_DUA)); tab = 0 }
            else -> return@LaunchedEffect
        }
        onLinkOpened()
    }
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    BackHandler(enabled = tab == 1) { tab = 0 }

    Column(Modifier.fillMaxSize().padding(top = top + 8.dp)) {
      androidx.compose.animation.AnimatedVisibility(visible = !(tab == 1 && readingDuas)) {
        Row(
            Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // One line that shrinks rather than wraps: large fonts and Bangla share the row with the switch.
                Text(
                    stringResource(R.string.dhikr_title), style = MaterialTheme.typography.headlineLarge, maxLines = 1,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = MaterialTheme.typography.headlineLarge.fontSize),
                    modifier = Modifier.weight(1f),
                )
            SingleChoiceSegmentedButtonRow {
                listOf(R.string.dhikr_tab_tasbih, R.string.dhikr_tab_duas).forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = tab == i,
                        onClick = { tab = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                        icon = {},
                    ) { Text(stringResource(label)) }
                }
            }
        }
      }
        when (tab) {
            0 -> TasbihPane(tasbih, Modifier.weight(1f))
            else -> DuasPane(duas, onCount = { mode -> tasbih.select(mode); tab = 0 }, modifier = Modifier.weight(1f), openCategory = duaCategory, onCategoryOpened = { duaCategory = null }, onReadingChanged = { readingDuas = it })
        }
    }
}

/** The dua category the Friday card and reminders open. */
const val JUMUAH_DUAS = "jumuah"
const val MORNING_EVENING_DUAS = "morning_evening"
/** "Allahumma innaka 'afuwwun…", the dua taught for Laylat al-Qadr (Tirmidhi 3513). */
private const val QADR_DUA = "afuwwun"

private fun single(d: app.wakt.domain.dhikr.Dhikr) = app.wakt.domain.dhikr.TasbihMode.Single(d)
