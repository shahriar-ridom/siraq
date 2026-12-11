package app.wakt.ui.components

import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import app.wakt.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.wakt.core.designsystem.theme.WaktMorphSpring
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.core.designsystem.theme.animatedWaktPillShape
import app.wakt.domain.model.PrayerStatus

/**
 * One of the five daily wakt pills. Pending: 16.dp rounded rect. Completed: springs into a
 * stadium, fills with primary, and does a scale burst + haptic tick on the transition.
 */
@Composable
fun WaktPill(
    prayer: app.wakt.domain.model.Prayer,
    name: String,
    time: String,
    status: PrayerStatus,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val completed = status.isPrayed
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        when {
            completed -> scheme.primary
            active -> scheme.secondaryContainer
            enabled -> scheme.surfaceContainerHighest
            else -> scheme.surfaceContainerLow
        },
        label = "pillColor",
    )
    val content = when {
        completed -> scheme.onPrimary
        active -> scheme.onSecondaryContainer
        enabled -> scheme.onSurface
        else -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
    }

    val scale = remember { Animatable(1f) }
    val haptics = LocalHapticFeedback.current
    val wasCompleted = remember { booleanArrayOf(completed) }
    LaunchedEffect(completed) {
        if (completed && !wasCompleted[0]) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            scale.animateTo(1.14f, spring(dampingRatio = 0.5f, stiffness = 800f))
            scale.animateTo(1f, WaktMorphSpring)
        }
        wasCompleted[0] = completed
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = animatedWaktPillShape(completed),
        color = container,
        contentColor = content,
        border = if (active && !completed) BorderStroke(2.dp, scheme.secondary) else null,
        modifier = modifier
            .height(84.dp)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }.bouncy(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SunPathGlyph(prayer, LocalContentColor.current.copy(alpha = if (completed) 0.9f else 0.7f), size = 18.dp)
            Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Clip, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize))
            when (status) {
                PrayerStatus.NONE -> Text(time, style = WaktTheme.numerals.tooltip, maxLines = 1, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = WaktTheme.numerals.tooltip.fontSize))
                PrayerStatus.PRAYED -> Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.cd_prayed), Modifier.size(18.dp))
                PrayerStatus.ON_TIME -> Icon(Icons.Rounded.Star, contentDescription = stringResource(R.string.cd_prayed_on_time), Modifier.size(18.dp), tint = WaktTheme.colors.gold)
            }
        }
    }
}
