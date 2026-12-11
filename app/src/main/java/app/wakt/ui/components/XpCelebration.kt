package app.wakt.ui.components

import androidx.compose.ui.res.stringResource
import app.wakt.R
import app.wakt.core.i18n.text
import app.wakt.core.i18n.source
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.wakt.core.designsystem.theme.RankUpBurstSpring
import app.wakt.core.designsystem.theme.WaktTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.wakt.data.repository.LogResult
import app.wakt.data.repository.XpEvent
import app.wakt.domain.model.Encouragement
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * Floating "+150 XP" chip for every XP change; a crest burst card when a division is crossed.
 * When something was completed, the chip grows into a card with a short verse, hadith or dua.
 */
@Composable
fun XpCelebrationHost(events: Flow<XpEvent>, modifier: Modifier = Modifier) {
    var current by remember { mutableStateOf<XpEvent?>(null) }
    var visible by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(events) {
        events.collectLatest { event ->
            val result = event.result
            if (result.xpDelta == 0 && !result.rankedUp && event.encouragement == null) return@collectLatest
            current = event
            visible = true
            if (result.rankedUp) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(
                when {
                    event.encouragement != null -> 4_500
                    result.rankedUp -> 2_800
                    else -> 1_400
                },
            )
            visible = false
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { -it } + fadeIn() + scaleIn(initialScale = 0.8f),
        exit = slideOutVertically { -it / 2 } + fadeOut(),
    ) {
        current?.let { event ->
            Column(
                Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 380.dp)
                    .clickable(interactionSource = null, indication = null) { visible = false }
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    event.result.rankedUp -> RankUpCard(event.result)
                    event.encouragement != null -> EncouragementCard(event.result.xpDelta, event.encouragement)
                    else -> XpChip(event.result.xpDelta)
                }
                if (event.result.rankedUp && event.encouragement != null) EncouragementCard(null, event.encouragement)
            }
        }
    }
}

@Composable
private fun EncouragementCard(delta: Int?, encouragement: Encouragement) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 8.dp,
        modifier = Modifier.padding(top = 12.dp),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).clip(EightPointStarShape).background(WaktTheme.colors.gold))
                if (delta != null && delta != 0) Text(stringResource(R.string.xp_delta, delta), style = WaktTheme.numerals.xpDelta, color = WaktTheme.colors.gold)
            }
            Text(encouragement.text(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(encouragement.source(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun XpChip(delta: Int) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 6.dp,
        modifier = Modifier.padding(top = 12.dp),
    ) {
        Text(
            stringResource(R.string.xp_delta, delta),
            style = WaktTheme.numerals.xpDelta,
            color = if (delta >= 0) WaktTheme.colors.gold else MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun RankUpCard(result: LogResult) {
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(result) { scale.snapTo(0.4f); scale.animateTo(1f, RankUpBurstSpring) }
    val rank = result.rankAfter
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 8.dp,
        modifier = Modifier.padding(top = 12.dp),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RankCrest(rank.tier, rank.division, Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }, size = 48.dp)
            Column {
                Text(stringResource(R.string.rank_up), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(rank.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(stringResource(R.string.xp_delta, result.xpDelta), style = WaktTheme.numerals.xpDelta, color = WaktTheme.colors.gold)
            }
        }
    }
}
