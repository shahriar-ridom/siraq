package app.wakt.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.core.designsystem.theme.Space
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.core.i18n.L10n
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.prayer.WaktWindow
import app.wakt.reminders.displayName
import app.wakt.ui.components.SunPathGlyph

/**
 * The day's five prayers, one roomy row each. The running wakt opens up with its two buttons;
 * any wakt that has begun can be tapped to log it, late ones too.
 */
@Composable
internal fun PrayerList(
    state: HomeState,
    isStarted: (WaktWindow) -> Boolean,
    onCheckIn: (WaktWindow, PrayerStatus) -> Unit,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Row(Modifier.fillMaxWidth().padding(start = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.home_prayers), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            StreakChip(state.stats?.strictFardStreak ?: 0, onOpenProgress)
        }
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(Space.s)) {
                state.windows.forEach { w ->
                    PrayerRow(w, state.status(w), active = state.active == w, started = isStarted(w)) { onCheckIn(w, it) }
                }
            }
        }
    }
}

/** The fard streak in one small mark; tapping it opens the year of salah. */
@Composable
private fun StreakChip(days: Int, onClick: () -> Unit) {
    val description = stringResource(R.string.cd_streak_open, days)
    Surface(onClick = onClick, shape = CircleShape, color = Color.Transparent, modifier = Modifier.bouncy()) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = Space.m).clearAndSetSemantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Icon(Icons.Rounded.LocalFireDepartment, null, tint = WaktTheme.colors.ember, modifier = Modifier.size(20.dp))
            Text(String.format(L10n.locale, "%d", days), style = WaktTheme.numerals.xpDelta)
        }
    }
}

@Composable
private fun PrayerRow(window: WaktWindow, status: PrayerStatus, active: Boolean, started: Boolean, onCheckIn: (PrayerStatus) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    val container by animateColorAsState(if (active) scheme.secondaryContainer else scheme.surfaceContainerLow, label = "wakt-row")
    val ink = if (active) scheme.onSecondaryContainer else scheme.onSurface
    val log = { s: PrayerStatus -> haptics.performHapticFeedback(HapticFeedbackType.Confirm); onCheckIn(s) }
    Surface(shape = MaterialTheme.shapes.large, color = container, contentColor = ink) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    .clickable(enabled = started, role = Role.Button, onClickLabel = stringResource(R.string.cd_log_prayer)) { menu = true }
                    .heightIn(min = 64.dp).padding(horizontal = Space.m, vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Surface(shape = MaterialTheme.shapes.medium, color = scheme.primary.copy(alpha = if (active) 0.16f else 0.08f), modifier = Modifier.matchParentSize()) {}
                    SunPathGlyph(window.prayer, scheme.primary, size = 26.dp)
                }
                Column(Modifier.weight(1f)) {
                    Text(window.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.time_range, window.start.localTime(), window.end.localTime()),
                        style = MaterialTheme.typography.bodySmall, color = if (active) ink.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                    )
                }
                Box {
                    StatusMark(status, started)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_on_time)) }, onClick = { menu = false; log(PrayerStatus.ON_TIME) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_prayed)) }, onClick = { menu = false; log(PrayerStatus.PRAYED) })
                        if (status.isPrayed) DropdownMenuItem(text = { Text(stringResource(R.string.menu_not_prayed)) }, onClick = { menu = false; onCheckIn(PrayerStatus.NONE) })
                    }
                }
            }
            if (active && !status.isPrayed) {
                Row(Modifier.padding(start = Space.m, end = Space.m, bottom = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    // On time is the expected answer, so it leads and carries the solid fill.
                    Button(onClick = { log(PrayerStatus.ON_TIME) }, modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).bouncy()) {
                        Text(stringResource(R.string.action_on_time_xp), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                    }
                    FilledTonalButton(
                        onClick = { log(PrayerStatus.PRAYED) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).bouncy(),
                        colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = scheme.surfaceContainerLow, contentColor = scheme.primary),
                    ) { Text(stringResource(R.string.action_prayed_xp), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center) }
                }
            } else if (active) {
                Text(
                    stringResource(if (status == PrayerStatus.ON_TIME) R.string.hero_prayed_on_time else R.string.hero_prayed),
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 70.dp, end = Space.m, bottom = Space.m),
                )
            }
        }
    }
}

/** A star for on time, a tick for prayed, an open ring once the wakt has begun, nothing before. */
@Composable
private fun StatusMark(status: PrayerStatus, started: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
        when {
            status == PrayerStatus.ON_TIME -> Surface(shape = CircleShape, color = scheme.primary, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Star, stringResource(R.string.cd_prayed_on_time), tint = if (scheme.primary.luminanceIsDark()) app.wakt.core.designsystem.theme.WaktPalette.Gold else scheme.onPrimary, modifier = Modifier.padding(5.dp))
            }
            status == PrayerStatus.PRAYED -> Surface(shape = CircleShape, color = scheme.primary, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Check, stringResource(R.string.cd_prayed), tint = scheme.onPrimary, modifier = Modifier.padding(5.dp))
            }
            started -> Icon(Icons.Rounded.RadioButtonUnchecked, null, tint = scheme.outline, modifier = Modifier.size(28.dp))
        }
    }
}

private fun Color.luminanceIsDark(): Boolean = luminance() < 0.4f
