package app.wakt.ui.deeds

import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Add
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Surface
import androidx.compose.ui.res.stringResource
import app.wakt.R
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import app.wakt.core.designsystem.theme.WaktMorphSpring
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.domain.model.DeedCategory

/** Live 1.5x indicator: dim with "n/5 fard" until all five are in, then gold and springy. */
@Composable
fun MultiplierBanner(fardCount: Int, active: Boolean, modifier: Modifier = Modifier) {
    val gold = WaktTheme.colors.gold
    val container by animateColorAsState(if (active) gold.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh, label = "multBg")
    val scale by animateFloatAsState(if (active) 1f else 0.97f, WaktMorphSpring, label = "multScale")
    Card(modifier.fillMaxWidth().scale(scale), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = container)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.Bolt, null, tint = if (active) gold else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (active) R.string.mult_active else R.string.mult_locked), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (active) stringResource(R.string.mult_active_body) else stringResource(R.string.mult_locked_body, fardCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (active) {
                Text(stringResource(R.string.mult_badge), style = MaterialTheme.typography.titleLarge, color = gold)
            } else {
                // One dot per fard: progress at a glance instead of a dim badge.
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(5) { i ->
                        Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(
                            if (i < fardCount) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        ))
                    }
                }
            }
        }
    }
}

/**
 * One quest row. The task leads; its reward is quiet metadata. A leading ring shows progress
 * toward the daily cap and a single "+" logs one more.
 */
@Composable
fun QuestCard(quest: Quest, onLog: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = quest.category
    val scheme = MaterialTheme.colorScheme
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val progress by androidx.compose.animation.core.animateFloatAsState(
        quest.progress, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 300f), label = "questProgress",
    )
    val container by animateColorAsState(
        if (quest.capped) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainer, label = "questBg",
    )
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = container) {
      Column {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.matchParentSize(),
                    color = scheme.primary,
                    trackColor = scheme.surfaceContainerHighest,
                    strokeWidth = 3.dp,
                    gapSize = 0.dp,
                )
                Icon(if (quest.capped) Icons.Rounded.Check else c.icon, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(c.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.progressLabel(quest.done), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    if (!quest.capped) {
                        Text(" · ", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        Text(stringResource(R.string.plus_n, quest.nextXp), style = WaktTheme.numerals.xpDelta, color = WaktTheme.colors.gold)
                    }
                }
            }
            if (quest.capped) {
                Text(stringResource(R.string.daily_cap_reached), style = MaterialTheme.typography.labelMedium, color = scheme.primary, modifier = Modifier.padding(end = 8.dp))
            } else {
                androidx.compose.material3.FilledTonalIconButton(
                    onClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick); onLog(1) },
                    modifier = Modifier.size(48.dp).bouncy(),
                ) { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.quest_log_one, c.label)) }
            }
        }
        // Quran pages come in runs: a second, labelled step under the row instead of beside it.
        if (!quest.capped && c == DeedCategory.QURAN_PAGE && c.dailyCap - quest.done >= 5) {
            androidx.compose.material3.TextButton(
                onClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm); onLog(5) },
                modifier = Modifier.padding(start = 68.dp, bottom = 8.dp).bouncy(),
            ) { Text(stringResource(R.string.quest_add_five)) }
        }
      }
    }
}
