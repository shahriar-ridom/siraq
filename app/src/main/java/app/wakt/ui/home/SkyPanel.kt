package app.wakt.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.core.designsystem.motion.RollingText
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.core.designsystem.theme.Space
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.core.i18n.L10n
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.prayer.WaktWindow
import app.wakt.domain.sky.Moon
import app.wakt.domain.sky.Sky
import app.wakt.domain.sky.SkyTone
import app.wakt.reminders.displayName
import app.wakt.ui.components.RANK_CREST_KEY
import app.wakt.ui.components.RankCrest
import app.wakt.ui.components.SunPathGlyph
import app.wakt.ui.components.sharedKey
import app.wakt.ui.tour.TourSpot
import app.wakt.ui.tour.tourTarget
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * The top of Today: the date, the prayer dial with the time left in its middle, and the two ends
 * of the sun's or moon's crossing. It is always the real sky, whichever theme is chosen.
 */
@Composable
internal fun SkyPanel(
    state: HomeState,
    topInset: Dp,
    onOpenSettings: () -> Unit,
    onOpenRanks: () -> Unit,
    onAllowLocation: () -> Unit,
    onCheckIn: (WaktWindow, PrayerStatus) -> Unit,
    visible: () -> Boolean,
    scrolled: () -> Int,
) {
    val clock = rememberNow(visible)
    val arc = state.arc
    // The wash moves with the minutes, not with every tick of the countdown.
    val tone by remember(arc) {
        derivedStateOf {
            val now = clock.value.truncatedTo(ChronoUnit.MINUTES)
            if (arc != null) Sky.tone(arc, now) else SkyTone(if (Sky.isNight(emptyList(), now, ZoneId.systemDefault())) 0f else 1f, 0f)
        }
    }
    val colors = SkyColors.of(tone, WaktTheme.nightIntensity)
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(Modifier.fillMaxWidth().skyBackground(colors, tone).padding(top = topInset + Space.s)) {
            Column(Modifier.fadeUnderStatusBar(topInset, colors, scrolled)) {
                Header(state, onOpenSettings, onOpenRanks)
                Column(Modifier.tourTarget(TourSpot.HERO)) {
                    SkyDial(
                        arc = arc, now = { clock.value }, colors = colors,
                        // One shape for the whole night: the moon as it is in the middle of it.
                        moonPhase = remember(arc) { if (arc == null || arc.isDay) 0.5f else Moon.phase(arc.start.plus(Duration.between(arc.start, arc.end).dividedBy(2))) },
                        modifier = Modifier.padding(start = Space.xl, end = Space.xl, top = Space.m),
                    ) { DialText(state, clock, onAllowLocation) }
                    if (arc != null) {
                        Row(Modifier.fillMaxWidth().padding(start = Space.xl, end = Space.xl, top = Space.m), horizontalArrangement = Arrangement.SpaceBetween) {
                            HorizonEnd(sunrise = arc.isDay, arc.start, end = false)
                            HorizonEnd(sunrise = !arc.isDay, arc.end, end = true)
                        }
                    } else if (state.needsLocation) {
                        Text(
                            stringResource(R.string.home_setup_location_body),
                            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.xxl, vertical = Space.m),
                        )
                    }
                    CheckIn(state, clock, onCheckIn)
                }
            }
            Spacer(Modifier.height(Space.l))
            // The page slides up over the sky with a rounded edge.
            Box(Modifier.fillMaxWidth().height(SHEET_EDGE).background(MaterialTheme.colorScheme.background, RoundedCornerShape(topStart = SHEET_EDGE, topEnd = SHEET_EDGE)))
        }
    }
}

private val SHEET_EDGE = 28.dp

@Composable
private fun Header(state: HomeState, onOpenSettings: () -> Unit, onOpenRanks: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = Space.xl, end = Space.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        Column(Modifier.weight(1f)) {
            Text(L10n.date(stringResource(R.string.date_header_pattern), state.today), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(state.locationLabel, L10n.hijriDate(state.today, state.hijriOffset)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        val rank = state.rank
        val hasanah = stringResource(R.string.xp_amount, rank.xp)
        val openRanks = stringResource(R.string.cd_open_ranks)
        // Tapping the rank opens it in full: Journey's Squads side, where the crest lands in the rank card.
        Surface(
            onClick = onOpenRanks,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f),
            contentColor = Color.White,
            modifier = Modifier.tourTarget(TourSpot.HASANAH).semantics(mergeDescendants = true) {
                contentDescription = hasanah
                onClick(label = openRanks, action = null)
            }.bouncy(),
        ) {
            Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RankCrest(rank.tier, rank.division, Modifier.sharedKey(RANK_CREST_KEY), size = 24.dp)
                RollingText(String.format(L10n.locale, "%,d", rank.xp), style = WaktTheme.numerals.xpDelta)
            }
        }
        IconButton(modifier = Modifier.tourTarget(TourSpot.SETTINGS).bouncy(), onClick = onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings), tint = Color.White.copy(alpha = 0.9f))
        }
    }
}

/** The middle of the dial: whose time it is and how long is left, or what comes next. */
@Composable
private fun DialText(state: HomeState, clock: State<Instant>, onAllowLocation: () -> Unit) {
    if (state.needsLocation) {
        Text(stringResource(R.string.home_setup_location_title), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Button(
            onClick = onAllowLocation, modifier = Modifier.padding(vertical = Space.xs).bouncy(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0C4A48)),
        ) { Text(stringResource(R.string.allow)) }
        return
    }
    // Recomposes only when the wakt opens or closes, not on every tick.
    val active by remember(state.active) { derivedStateOf { state.active?.takeIf { clock.value in it } } }
    val now = active
    val next = state.next
    if (now != null) {
        Text(
            if (state.status(now).isPrayed) stringResource(R.string.hero_logged, now.displayName) else now.displayName,
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Countdown { Duration.between(clock.value, now.end).hms() }
        Text(stringResource(R.string.hero_left_until, now.end.localTime()), style = MaterialTheme.typography.bodySmall, maxLines = 1)
    } else if (next != null) {
        Text(stringResource(R.string.hero_begins_in, next.displayName), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Countdown { Duration.between(clock.value, next.start).hms() }
        Text(stringResource(R.string.at_time, next.start.localTime()), style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

/** Scrolled up, the sky's own words fade out before they reach the phone's clock and icons. */
private fun Modifier.fadeUnderStatusBar(inset: Dp, colors: SkyColors, scrolled: () -> Int) = drawWithContent {
    drawContent()
    val by = scrolled().toFloat()
    if (by <= 0f) return@drawWithContent
    val from = by - (inset + Space.s).toPx()
    val height = (inset + Space.l).toPx()
    // The wash behind is a gradient too: match it where the bar is now.
    val sky = lerp(colors.top, colors.bottom, (by / size.height).coerceIn(0f, 1f))
    val seen = (by / Space.xl.toPx()).coerceAtMost(1f)
    drawRect(
        Brush.verticalGradient(0f to sky.copy(alpha = seen), 0.7f to sky.copy(alpha = seen), 1f to sky.copy(alpha = 0f), startY = from, endY = from + height),
        topLeft = Offset(0f, from), size = Size(size.width, height),
    )
}

/**
 * Logging the running wakt, right under its countdown. Up here the two buttons are in reach the
 * moment the app opens, whichever wakt it is; in the list Isha's would sit under the bottom bar.
 */
@Composable
private fun CheckIn(state: HomeState, clock: State<Instant>, onCheckIn: (WaktWindow, PrayerStatus) -> Unit) {
    val active by remember(state.active) { derivedStateOf { state.active?.takeIf { clock.value in it } } }
    val window = active?.takeIf { !state.status(it).isPrayed }
    val haptics = LocalHapticFeedback.current
    AnimatedVisibility(window != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        val log = { s: PrayerStatus -> window?.let { haptics.performHapticFeedback(HapticFeedbackType.Confirm); onCheckIn(it, s) } }
        Row(Modifier.fillMaxWidth().padding(start = Space.xl, end = Space.xl, top = Space.l).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            // On time is the expected answer, so it leads and carries the solid fill.
            Button(
                onClick = { log(PrayerStatus.ON_TIME) }, modifier = Modifier.weight(1.2f).fillMaxHeight().heightIn(min = 48.dp).bouncy(), contentPadding = PaddingValues(horizontal = Space.m, vertical = Space.s),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0C4A48)),
            ) { Text(stringResource(R.string.action_on_time_xp), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center) }
            Button(
                onClick = { log(PrayerStatus.PRAYED) }, modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).bouncy(), contentPadding = PaddingValues(horizontal = Space.m, vertical = Space.s),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = Color.White),
            ) { Text(stringResource(R.string.action_prayed_xp), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center) }
        }
    }
}

/** One end of the crossing: sunrise, or Maghrib, with its time. */
@Composable
private fun HorizonEnd(sunrise: Boolean, at: Instant, end: Boolean) {
    val glyph: @Composable () -> Unit = { SunPathGlyph(if (sunrise) Prayer.FAJR else Prayer.MAGHRIB, Color.White.copy(alpha = 0.9f), size = 24.dp) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        if (!end) glyph()
        Column(horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
            Text(if (sunrise) stringResource(R.string.sky_sunrise) else Prayer.MAGHRIB.displayName, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            Text(at.localTime(), style = MaterialTheme.typography.titleSmall)
        }
        if (end) glyph()
    }
}

/**
 * Ticks every second, aligned to the wall-clock second. Returned as a State so only what reads it
 * (the countdown, the sun's place) updates each second, not the whole panel.
 */
@Composable
private fun rememberNow(visible: () -> Boolean): State<Instant> = produceState(Instant.now()) {
    // Watched as a snapshot flow, not passed as a parameter: an item the list keeps composed
    // off screen isn't recomposed from outside, but this still sees the change.
    snapshotFlow(visible).collectLatest { shown ->
        while (shown) {
            value = Instant.now()
            delay(1_000 - (System.currentTimeMillis() % 1_000))
        }
    }
}

/** One line always: wider digit sets (Bengali) shrink to fit the dial instead of wrapping. */
@Composable
private fun Countdown(text: () -> String) {
    val style: TextStyle = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum")
    RollingText(
        text(),
        style,
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
            val scale = if (placeable.width > constraints.maxWidth) constraints.maxWidth.toFloat() / placeable.width else 1f
            layout((placeable.width * scale).toInt(), (placeable.height * scale).toInt()) {
                placeable.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
            }
        },
        countDown = true,
    )
}

private fun Duration.hms(): String {
    val s = seconds.coerceAtLeast(0)
    return if (s >= 3600) String.format(L10n.locale, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    else String.format(L10n.locale, "%02d:%02d", s / 60, s % 60)
}
