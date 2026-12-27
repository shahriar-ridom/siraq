package app.wakt.ui.hadith

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.hadith.Hadith
import app.wakt.domain.hadith.HadithReason
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import app.wakt.ui.dhikr.DuaArabicStyle
import app.wakt.ui.dhikr.currentLanguage
import app.wakt.ui.dhikr.localizeDigits
import kotlinx.coroutines.launch

/** Today's hadiths, one at a time: swipe, or use the arrows. A hadith is always shown whole. */
@Composable
fun HadithCard(deck: HadithDeck, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val pager = rememberPagerState { deck.cards.size }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val source = hadithSource(deck.version)
    // A new day starts from its first hadith.
    LaunchedEffect(deck.date) { pager.scrollToPage(0) }
    val page = pager.currentPage.coerceIn(0, deck.cards.lastIndex)

    Card(
        modifier.fillMaxWidth(),
        border = rimBorder(),
        elevation = sheetElevation(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainer),
    ) {
        Column(Modifier.padding(top = 20.dp, bottom = 8.dp)) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.AutoStories, null, tint = WaktTheme.colors.gold)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hadith_card_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(reasonLabel(deck.cards[page].reason)), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                TextButton(modifier = Modifier.bouncy(), onClick = { onOpen(0) }) { Text(stringResource(R.string.hadith_all)) }
            }
            HorizontalPager(
                state = pager,
                verticalAlignment = Alignment.Top,
                key = { deck.cards[it].hadith.id },
                modifier = Modifier.animateContentSize(),
            ) { i ->
                HadithBody(deck.cards[i].hadith, source, Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            }
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(modifier = Modifier.bouncy(), enabled = page > 0, onClick = { scope.launch { pager.animateScrollToPage(page - 1) } }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.hadith_previous))
                }
                Text(
                    stringResource(R.string.hadith_position, page + 1, deck.cards.size),
                    style = WaktTheme.numerals.tooltip, color = scheme.onSurfaceVariant,
                    // Read out after a swipe or an arrow, so the change is heard as well as seen.
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                IconButton(modifier = Modifier.bouncy(), enabled = page < deck.cards.lastIndex, onClick = { scope.launch { pager.animateScrollToPage(page + 1) } }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.hadith_next))
                }
                IconButton(modifier = Modifier.bouncy(), onClick = { shareHadith(context, deck.cards[page].hadith, source) }) {
                    Icon(Icons.Rounded.Share, stringResource(R.string.dua_share), tint = scheme.onSurfaceVariant)
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                TextButton(modifier = Modifier.bouncy(), onClick = { onOpen(deck.cards[page].hadith.id) }) { Text(stringResource(R.string.hadith_explanation)) }
            }
        }
    }
}

/** Arabic, translation, who recorded it, its grade and the source: everything unshortened. */
@Composable
internal fun HadithBody(hadith: Hadith, source: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(hadith.arabic, style = DuaArabicStyle.copy(fontSize = 22.sp, lineHeight = 42.sp, color = scheme.onSurface), modifier = Modifier.fillMaxWidth())
        Text(hadith.text, style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${hadith.takhrij} ${hadith.grade}", style = MaterialTheme.typography.labelMedium, color = scheme.primary)
            Text(source, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
    }
}

/** "Source: HadeethEnc.com, version 1.59.0", as the publisher asks. */
@Composable
internal fun hadithSource(version: String): String = stringResource(R.string.hadith_source, localizeDigits(version, currentLanguage))

internal fun shareHadith(context: android.content.Context, h: Hadith, source: String) {
    val text = "${h.arabic}\n\n${h.text}\n\n${h.takhrij} ${h.grade}\n$source\n${h.url}"
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
    context.startActivity(android.content.Intent.createChooser(send, null))
}

private fun reasonLabel(r: HadithReason): Int = when (r) {
    HadithReason.FRIDAY -> R.string.hadith_for_friday
    HadithReason.RAMADAN -> R.string.hadith_for_ramadan
    HadithReason.LAST_TEN -> R.string.hadith_for_last_ten
    HadithReason.EID -> R.string.hadith_for_eid
    HadithReason.DHUL_HIJJAH -> R.string.hadith_for_dhul_hijjah
    HadithReason.FASTING -> R.string.hadith_for_fasting
    HadithReason.YOU_QURAN -> R.string.hadith_you_quran
    HadithReason.YOU_CHARITY -> R.string.hadith_you_charity
    HadithReason.YOU_NIGHT -> R.string.hadith_you_night
    HadithReason.YOU_FAST -> R.string.hadith_you_fast
    HadithReason.YOU_DHIKR -> R.string.hadith_you_dhikr
    HadithReason.YOU_SALAH -> R.string.hadith_you_salah
    HadithReason.DAILY -> R.string.hadith_daily
}
