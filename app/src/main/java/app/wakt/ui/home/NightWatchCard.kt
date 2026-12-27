package app.wakt.ui.home

import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.core.i18n.L10n
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.repository.NightWatchState
import app.wakt.domain.night.Night
import app.wakt.domain.night.NightPhase
import app.wakt.domain.night.NightWatchEngine
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import kotlinx.coroutines.launch
import java.time.Instant

/** The warning colour for each phase, warm amber at wind-down to deep red in the last third. */
@Composable
private fun phaseAccent(phase: NightPhase): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (phase) {
        NightPhase.CALM -> MaterialTheme.colorScheme.primary
        NightPhase.WIND_DOWN -> if (dark) Color(0xFFF2A33A) else Color(0xFF8A5300)
        NightPhase.BEDTIME -> if (dark) Color(0xFFF27B50) else Color(0xFFA33A12)
        NightPhase.LATE -> if (dark) Color(0xFFFF6B6B) else Color(0xFFB3261E)
        NightPhase.LAST_THIRD -> if (dark) Color(0xFFFF4F5A) else Color(0xFF93000A)
    }
}

/** Text that sits on [phaseAccent]. Dark ink on the bright night accents, white on the deep day ones. */
@Composable
private fun onPhaseAccent(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF2A0A0C) else Color.White

/** True when the phone's animations are switched off; the warning pulse then stays still. */
@Composable
private fun reducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

@Composable
fun NightWatchCard(
    state: NightWatchState,
    onSleep: () -> Unit,
    onStillUp: () -> Unit,
    onTahajjudDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val night = state.night ?: return
    val accent = phaseAccent(state.phase)
    val urgent = !state.rested && state.phase >= NightPhase.LATE

    // A slow breathing border once it's properly late, so the card reads as a warning.
    // The pulse is read only in the draw phase (a layer's alpha), so it redraws one border per
    // frame instead of recomposing the whole card.
    val pulsing = urgent && !reducedMotion()
    val pulse = if (pulsing) {
        rememberInfiniteTransition(label = "night-pulse").animateFloat(
            0.35f, 0.95f, infiniteRepeatable(tween(1_400, easing = LinearEasing), RepeatMode.Reverse), label = "pulse",
        )
    } else null
    val border = when {
        state.rested -> rimBorder()
        pulsing -> null
        urgent -> BorderStroke(2.dp, accent.copy(alpha = 0.6f))
        else -> rimBorder()
    }
    val glow = accent.copy(alpha = if (state.rested) 0.08f else 0.10f + 0.18f * state.intensity)

    Box(modifier) {
    Card(
        border = border,
        elevation = sheetElevation(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(
            Modifier.drawBehind {
                drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width, 0f), radius = size.width * 0.9f))
            },
        ) {
            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = state.rested,
                transitionSpec = { fadeIn(motion.slowEffectsSpec()) togetherWith fadeOut(motion.defaultEffectsSpec()) },
                label = "rested",
            ) { rested ->
                if (rested) RestedContent(night, onStillUp)
                else AwakeContent(state, night, accent, onSleep, onTahajjudDone)
            }
        }
    }
    if (pulse != null) {
        val shape = MaterialTheme.shapes.extraLarge
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { alpha = pulse.value }
                .border(2.dp, accent, shape),
        )
    }
    }
}

@Composable
private fun AwakeContent(state: NightWatchState, night: Night, accent: Color, onSleep: () -> Unit, onTahajjudDone: () -> Unit) {
    val phase = state.phase
    val offerTahajjud = phase == NightPhase.LAST_THIRD && !state.excused
    var praying by rememberSaveable(night.evening) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                if (phase >= NightPhase.LATE) Icons.Rounded.WarningAmber else Icons.Rounded.Bedtime,
                contentDescription = null, tint = accent, modifier = Modifier.size(22.dp),
            )
            Surface(shape = MaterialTheme.shapes.small, color = accent.copy(alpha = 0.16f), contentColor = accent) {
                Text(
                    stringResource(phaseLabel(phase)),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(
                stringResource(R.string.night_fajr_at, night.fajr.localTime()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }

        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(titleFor(state, praying)), style = MaterialTheme.typography.headlineSmall)
            Text(bodyFor(state, night, praying), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (!praying) NightTrack(night, state.now, accent)

        when {
            praying -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { praying = false }, modifier = Modifier.heightIn(min = 48.dp).bouncy()) { Text(stringResource(R.string.back)) }
                FilledTonalButton(
                    onClick = { praying = false; onTahajjudDone() },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).bouncy(),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = accent, contentColor = onPhaseAccent()),
                ) { Text(stringResource(R.string.night_tahajjud_done)) }
            }
            // Side by side they stay the same height, however far a label wraps at large text sizes.
            offerTahajjud && !state.tahajjudLogged -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { praying = true },
                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp).bouncy(),
                    border = BorderStroke(1.dp, accent),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                ) {
                    Icon(Icons.Rounded.NightsStay, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.night_pray_tahajjud), Modifier.padding(start = 6.dp), textAlign = TextAlign.Center)
                }
                HoldToSleepButton(accent, onSleep, Modifier.weight(1f).fillMaxHeight(), short = true)
            }
            else -> HoldToSleepButton(accent, onSleep, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RestedContent(night: Night, onStillUp: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.NightsStay, null, tint = WaktTheme.colors.gold, modifier = Modifier.size(28.dp))
        Text(stringResource(R.string.night_rested_title), style = MaterialTheme.typography.titleLarge)
        Text(
            "بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.quote_with_source, stringResource(R.string.night_sleep_dua), stringResource(R.string.src_bukhari)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.night_rested_body, night.fajr.localTime()),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onStillUp, modifier = Modifier.heightIn(min = 48.dp).bouncy()) { Text(stringResource(R.string.night_still_up)) }
    }
}

/**
 * Maghrib on the left, Fajr on the right, coloured from calm to red by phase. The bright dot is
 * now. Drag or tap ahead of it to see how much sleep you'd get by lying down then; let go and
 * it springs back to now.
 */
@Composable
private fun NightTrack(night: Night, now: Instant, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val nowF = night.fraction(now)
    val preview = remember(night) { Animatable(nowF) }
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(nowF) { if (!dragging) preview.snapTo(nowF) }

    val at = night.at(preview.value)
    val sleep = night.sleepIfAt(at)
    val cycles = NightWatchEngine.cycles(sleep)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant)
    val maghribLabel = stringResource(R.string.prayer_maghrib) + " " + night.maghrib.localTime()
    val fajrLabel = stringResource(R.string.prayer_fajr) + " " + night.fajr.localTime()
    val thirdLabel = stringResource(R.string.night_track_third)
    val segments = listOf(
        night.windDown to (if (dark) Color(0xFFF2A33A) else Color(0xFFC97A00)),
        night.bedtime to (if (dark) Color(0xFFF27B50) else Color(0xFFD0532A)),
        night.late to (if (dark) Color(0xFFFF6B6B) else Color(0xFFD93A3F)),
        night.lastThird to (if (dark) Color(0xFFFF4F5A) else Color(0xFF93000A)),
    )
    val calm = scheme.primary.copy(alpha = 0.55f)
    val trackDescription = stringResource(
        R.string.night_track_cd, night.maghrib.localTime(), night.fajr.localTime(), at.localTime(), L10n.duration(sleep),
    )

    fun moveTo(x: Float, width: Float) {
        val f = (x / width).coerceIn(nowF, 1f)
        scope.launch { preview.snapTo(f) }
    }
    /** After a tap the preview lingers long enough to read; after a drag it springs straight back. */
    val releaseJob = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    fun release(linger: Long) {
        releaseJob[0] = scope.launch {
            kotlinx.coroutines.delay(linger)
            dragging = false
            preview.animateTo(nowF, spring(dampingRatio = 0.7f, stiffness = 300f))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .semantics {
                    contentDescription = trackDescription
                    progressBarRangeInfo = ProgressBarRangeInfo(preview.value, 0f..1f)
                    setProgress { v -> scope.launch { preview.snapTo(v.coerceIn(nowF, 1f)) }; true }
                }
                .pointerInput(night, nowF) {
                    // One detector for both: a tap previews that moment, a sideways drag scrubs.
                    // A vertical swipe is left to the list, so the screen still scrolls.
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        releaseJob[0]?.cancel()
                        dragging = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        moveTo(down.position.x, size.width.toFloat())
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        if (start != null) {
                            horizontalDrag(start.id) { moveTo(it.position.x, size.width.toFloat()); it.consume() }
                            release(0)
                        } else {
                            release(2_500)
                        }
                    }
                },
        ) {
            val h = 10.dp.toPx()
            val top = 22.dp.toPx()
            val w = size.width
            val r = CornerRadius(h / 2)
            fun x(t: Instant) = night.fraction(t) * w

            // Track: calm until wind-down, then one colour per phase. The part already gone is full colour.
            clipRoundRect(top, h, w) {
                drawRect(calm, Offset(0f, top), Size(x(night.windDown), h))
                segments.forEachIndexed { i, (start, color) ->
                    val end = segments.getOrNull(i + 1)?.first ?: night.fajr
                    drawRect(color, Offset(x(start), top), Size(x(end) - x(start), h))
                }
                // Ahead of now: dimmed, like the night still to come.
                drawRect(scheme.surfaceContainerLow.copy(alpha = 0.55f), Offset(nowF * w, top), Size(w - nowF * w, h))
            }
            drawRoundRect(scheme.outlineVariant, Offset(0f, top), Size(w, h), r, style = Stroke(1.dp.toPx()))

            // Last-third marker and label above the track.
            val thirdX = x(night.lastThird)
            drawLine(scheme.onSurfaceVariant.copy(alpha = 0.6f), Offset(thirdX, top - 6.dp.toPx()), Offset(thirdX, top + h + 2.dp.toPx()), 1.dp.toPx())
            val third = measurer.measure(thirdLabel, labelStyle)
            drawText(third, topLeft = Offset((thirdX + 4.dp.toPx()).coerceAtMost(w - third.size.width), 0f))

            // Preview ghost, then the bright "now" dot with a soft halo.
            val cy = top + h / 2
            if (preview.value > nowF + 0.002f) {
                val px = preview.value * w
                drawLine(accent.copy(alpha = 0.6f), Offset(nowF * w, cy), Offset(px, cy), 2.dp.toPx())
                drawCircle(accent, 9.dp.toPx(), Offset(px, cy), style = Stroke(2.5.dp.toPx()))
            }
            drawCircle(accent.copy(alpha = 0.25f), 14.dp.toPx(), Offset(nowF * w, cy))
            drawCircle(accent, 7.dp.toPx(), Offset(nowF * w, cy))
            drawCircle(Color.White, 2.5.dp.toPx(), Offset(nowF * w, cy))

            // End labels under the track.
            val left = measurer.measure(maghribLabel, labelStyle)
            val right = measurer.measure(fajrLabel, labelStyle)
            val ly = top + h + 6.dp.toPx()
            drawText(left, topLeft = Offset(0f, ly))
            drawText(right, topLeft = Offset(w - right.size.width, ly))
        }

        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(accent.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (preview.value > nowF + 0.002f) stringResource(R.string.night_if_sleep_at, at.localTime()) else stringResource(R.string.night_if_sleep_now),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                L10n.duration(sleep) + if (cycles > 0) " · " + stringResource(R.string.night_cycles, cycles) else "",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
            )
        }
        Text(stringResource(R.string.night_track_hint), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.clipRoundRect(top: Float, h: Float, w: Float, block: () -> Unit) {
    val path = androidx.compose.ui.graphics.Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, top, w, top + h, CornerRadius(h / 2)))
    }
    drawContext.canvas.save()
    drawContext.canvas.clipPath(path)
    block()
    drawContext.canvas.restore()
}

/**
 * Press and hold to say goodnight. The fill grows under the finger and confirms at the end, so
 * it can't be hit by accident while scrolling. TalkBack users get a plain double-tap action.
 */
@Composable
private fun HoldToSleepButton(accent: Color, onConfirm: () -> Unit, modifier: Modifier = Modifier, short: Boolean = false) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val label = stringResource(if (short) R.string.night_hold_sleep_short else R.string.night_hold_sleep)
    val ink = onPhaseAccent()

    Box(
        modifier
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(accent.copy(alpha = 0.35f))
            .semantics {
                role = Role.Button
                onClick(label) { onConfirm(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val fill = scope.launch {
                        progress.animateTo(1f, tween(HOLD_MS, easing = LinearEasing))
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onConfirm()
                    }
                    waitForUpOrCancellation()
                    if (progress.value < 1f) {
                        fill.cancel()
                        scope.launch { progress.animateTo(0f, tween(250)) }
                    }
                }
            }
            .drawBehind { drawRect(accent, size = Size(size.width * progress.value, size.height)) },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Bedtime, null, tint = if (progress.value > 0.45f) ink else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (progress.value > 0.45f) ink else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val HOLD_MS = 1_100

private fun phaseLabel(phase: NightPhase): Int = when (phase) {
    NightPhase.CALM, NightPhase.WIND_DOWN -> R.string.night_phase_wind
    NightPhase.BEDTIME -> R.string.night_phase_bed
    NightPhase.LATE -> R.string.night_phase_late
    NightPhase.LAST_THIRD -> R.string.night_phase_third
}

private fun titleFor(state: NightWatchState, praying: Boolean): Int = when {
    praying -> R.string.night_praying_title
    state.phase == NightPhase.LAST_THIRD && state.tahajjudLogged -> R.string.night_after_tahajjud_title
    state.phase == NightPhase.LAST_THIRD && !state.excused -> R.string.night_third_title
    state.phase == NightPhase.LAST_THIRD -> R.string.night_late_title
    state.phase == NightPhase.LATE -> R.string.night_late_title
    state.phase == NightPhase.BEDTIME -> R.string.night_bed_title
    else -> R.string.night_wind_title
}

@Composable
private fun bodyFor(state: NightWatchState, night: Night, praying: Boolean): String {
    val fajr = night.fajr.localTime()
    val sleep = L10n.duration(night.sleepIfAt(state.now))
    val isha = if (!state.ishaPrayed && state.phase <= NightPhase.BEDTIME) " " + stringResource(R.string.night_isha_first) else ""
    return when {
        praying -> stringResource(R.string.night_praying_body)
        state.phase == NightPhase.LAST_THIRD && state.tahajjudLogged -> stringResource(R.string.night_after_tahajjud_body, fajr)
        state.phase == NightPhase.LAST_THIRD && !state.excused -> stringResource(R.string.night_third_body, fajr)
        state.phase >= NightPhase.LATE -> stringResource(R.string.night_late_body, sleep, fajr)
        state.phase == NightPhase.BEDTIME -> stringResource(R.string.night_bed_body, sleep) + isha
        else -> stringResource(R.string.night_wind_body, night.bedtime.localTime()) + isha
    }
}
