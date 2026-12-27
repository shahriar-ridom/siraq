package app.wakt.ui.home

import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import app.wakt.core.designsystem.motion.springItem
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.ui.components.sharedKey
import app.wakt.ui.components.RANK_CREST_KEY
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import app.wakt.core.designsystem.theme.ArabicLabelStyle
import app.wakt.core.designsystem.theme.Space
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import app.wakt.R
import app.wakt.core.i18n.L10n
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import app.wakt.ui.components.EightPointStarShape
import app.wakt.ui.components.MoonPhase
import app.wakt.ui.components.SunPathGlyph
import app.wakt.ui.components.arabicName
import app.wakt.ui.components.girihLattice
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.core.designsystem.theme.HeatmapCardShape
import app.wakt.core.designsystem.theme.HeroCardShape
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.prayer.WaktWindow
import app.wakt.reminders.displayName
import app.wakt.ui.components.ContributionHeatmap
import app.wakt.ui.components.HeatmapLegend
import app.wakt.ui.components.RankCrest
import app.wakt.ui.components.WaktPill
import app.wakt.ui.tour.revealKey
import app.wakt.ui.tour.tourTarget
import app.wakt.ui.components.displayName
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun Instant.localTime(): String = L10n.time(this)

@Composable
fun HomeScreen(onOpenSettings: () -> Unit, onOpenFriday: (app.wakt.reminders.FridayLink) -> Unit = {}, onOpenRanks: () -> Unit = {}, onOpenHadith: (Int) -> Unit = {}, vm: HomeViewModel = hiltViewModel(), hadithVm: app.wakt.ui.hadith.HadithDeckViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val details by vm.details.collectAsStateWithLifecycle()
    val night by vm.night.collectAsStateWithLifecycle()
    val friday by vm.friday.collectAsStateWithLifecycle()
    val day by vm.day.collectAsStateWithLifecycle()
    val hadiths by hadithVm.state.collectAsStateWithLifecycle()
    val language = app.wakt.ui.dhikr.currentLanguage
    androidx.compose.runtime.LaunchedEffect(language) { hadithVm.setLanguage(language) }
    LifecycleResumeEffect(Unit) { vm.onResume(); onPauseOrDispose { } }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        vm.onResume()
        if (granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true) vm.useDeviceLocation()
    }
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // The list keeps an item composed after it scrolls away; the hero's clock only ticks (and
    // its digits only roll) while the hero is actually on screen.
    // The tour brings each Today card into view before pointing at it.
    val tour = app.wakt.ui.tour.LocalTour.current
    val tourSpot = tour?.current?.spot
    val tourHeadroom = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.roundToPx() }
    androidx.compose.runtime.LaunchedEffect(tourSpot) {
        val key = when (tourSpot) {
            app.wakt.ui.tour.TourSpot.HERO -> "hero"
            app.wakt.ui.tour.TourSpot.PILLS -> "pills"
            app.wakt.ui.tour.TourSpot.NIGHT -> "night"
            app.wakt.ui.tour.TourSpot.DAY -> "day"
            app.wakt.ui.tour.TourSpot.HEATMAP -> "heatmap"
            app.wakt.ui.tour.TourSpot.HASANAH, app.wakt.ui.tour.TourSpot.SETTINGS -> "header"
            else -> null
        } ?: return@LaunchedEffect
        // Header and hero read best from the very top of the list.
        // Others stop a little below the top, clear of the status bar, with the card beneath.
        // A card that isn't on Today right now (no location yet, daytime) is skipped.
        when (key) {
            "header" -> listState.animateScrollToItem(0)
            "hero" -> if (listState.revealKey(key)) listState.animateScrollToItem(0) else tour?.skipCurrent()
            else -> if (!listState.revealKey(key, tourHeadroom)) tour?.skipCurrent()
        }
    }
    val heroVisible by remember { androidx.compose.runtime.derivedStateOf { listState.layoutInfo.visibleItemsInfo.any { it.key == "hero" && it.offset + it.size > 0 } } }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = insets.calculateTopPadding() + Space.s, bottom = insets.calculateBottomPadding() + 104.dp),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        item(key = "header") { Header(state, onOpenSettings, onOpenRanks) }

        if (state.loaded && (state.needsLocation || state.needsNotifications)) item {
            SetupCard(state.needsLocation, state.needsNotifications) {
                launcher.launch(buildList {
                    if (state.needsLocation) add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (state.needsNotifications && Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                }.toTypedArray())
            }
        }

        if (!state.loaded && state.windows.isEmpty()) {
            item(key = "hero-skeleton") { app.wakt.ui.components.HeroSkeleton() }
        }
        if (state.windows.isNotEmpty()) {
            item(key = "hero") { Box(Modifier.tourTarget(app.wakt.ui.tour.TourSpot.HERO)) { HeroCard(state, vm::checkIn, visible = { heroVisible }) } }
            item(key = "pills") { Box(Modifier.tourTarget(app.wakt.ui.tour.TourSpot.PILLS)) { PillRow(state, vm) } }
        }

        if (night.active) item(key = "night") {
            NightWatchCard(night, onSleep = vm::goToSleep, onStillUp = vm::stillUp, onTahajjudDone = vm::tahajjudDone, modifier = springItem().tourTarget(app.wakt.ui.tour.TourSpot.NIGHT))
        }

        // The wakt comes first every day; Friday and the day's sunnah follow it.
        if (friday.active) item(key = "friday") {
            JumuahCard(friday, onToggle = vm::toggleSunnah, onPrayed = vm::jumuahPrayed, onOpen = onOpenFriday, modifier = springItem())
        }

        // The day itself: occasions, the sunnah of the day, deeds that earn Hasanah.
        if (day.visible) item(key = "day") {
            DayCard(day, onToggle = vm::toggleDayDeed, onOpen = onOpenFriday, modifier = springItem().tourTarget(app.wakt.ui.tour.TourSpot.DAY))
        }

        // The day's hadiths, one at a time.
        if (hadiths.cards.isNotEmpty()) item(key = "hadith") {
            app.wakt.ui.hadith.HadithCard(hadiths, onOpen = onOpenHadith, modifier = springItem())
        }

        item(key = "streak") { StreakRow(state) }
        item(key = "heatmap") {
            Card(modifier = Modifier.tourTarget(app.wakt.ui.tour.TourSpot.HEATMAP), border = rimBorder(), elevation = sheetElevation(), shape = HeatmapCardShape, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.home_year_title), style = MaterialTheme.typography.titleMedium)
                        HeatmapLegend()
                    }
                    ContributionHeatmap(
                        levels = state.levels,
                        today = state.today,
                        selected = details?.date,
                        onDayClick = vm::openDay,
                    )
                }
            }
        }
        item { VerseFooter() }
    }

    details?.let { DayDetailsSheet(it, onDismiss = vm::closeDay) }
}

@Composable
private fun Header(state: HomeState, onOpenSettings: () -> Unit, onOpenRanks: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = Space.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Column(Modifier.weight(1f)) {
            Text(
                L10n.date(stringResource(R.string.date_header_pattern), state.today),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MoonPhase(app.wakt.domain.day.HijriDay.of(state.today, state.hijriOffset).day, WaktTheme.colors.gold, size = 12.dp)
                Text(
                    listOfNotNull(L10n.hijriDate(state.today, state.hijriOffset), state.locationLabel).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
        val rank = state.rank
        val hasanah = stringResource(R.string.xp_amount, rank.xp)
        val openRanks = stringResource(R.string.cd_open_ranks)
        // Tapping the rank opens it in full: Journey's Squads side, where the crest lands in the rank card.
        Surface(
            onClick = onOpenRanks,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.tourTarget(app.wakt.ui.tour.TourSpot.HASANAH).semantics(mergeDescendants = true) {
                contentDescription = hasanah
                onClick(label = openRanks, action = null)
            }.bouncy(),
        ) {
            Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RankCrest(rank.tier, rank.division, Modifier.sharedKey(RANK_CREST_KEY), size = 24.dp)
                // Number only: the gold pill already says "Hasanah", and the date needs the width.
                app.wakt.core.designsystem.motion.RollingText(String.format(L10n.locale, "%,d", rank.xp), style = WaktTheme.numerals.xpDelta)
            }
        }
        IconButton(modifier = Modifier.tourTarget(app.wakt.ui.tour.TourSpot.SETTINGS).bouncy(), onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun SetupCard(needsLocation: Boolean, needsNotifications: Boolean, onGrant: () -> Unit) {
    Card(border = rimBorder(), elevation = sheetElevation(), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(if (needsLocation) Icons.Rounded.LocationOn else Icons.Rounded.NotificationsActive, null)
                Text(stringResource(if (needsLocation) R.string.home_setup_location_title else R.string.home_setup_notif_title), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                buildString {
                    if (needsLocation) append(stringResource(R.string.home_setup_location_body))
                    if (needsNotifications) append(stringResource(R.string.home_setup_notif_body))
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(modifier = Modifier.bouncy(), onClick = onGrant) { Text(stringResource(R.string.allow)) }
        }
    }
}

/**
 * Ticks every second, aligned to the wall-clock second. Returned as a State so only the
 * composables that read it (the countdown) recompose each second, not the whole hero card.
 */
@Composable
private fun rememberNow(visible: () -> Boolean): androidx.compose.runtime.State<Instant> = produceState(Instant.now()) {
    // Watched as a snapshot flow, not passed as a parameter: an item the list keeps composed
    // off screen isn't recomposed from outside, but this still sees the change.
    androidx.compose.runtime.snapshotFlow(visible).collectLatest { shown ->
        while (shown) {
            value = Instant.now()
            delay(1_000 - (System.currentTimeMillis() % 1_000))
        }
    }
}

/**
 * One line always: wider digit sets (Bengali) shrink to fit instead of wrapping. Digits roll
 * as they change, like a departure board.
 */
@Composable
private fun Countdown(text: () -> String) {
    val style = WaktTheme.numerals.countdown
    val minScale = 32f / style.fontSize.value
    val fitScale = remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    app.wakt.core.designsystem.motion.RollingText(
        text(),
        style,
        // Measured at full size, then scaled down at draw time if it doesn't fit: no
        // subcomposition, and no re-measuring the text at other sizes every second.
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
            val room = constraints.maxWidth
            val scale = if (placeable.width > room) (room.toFloat() / placeable.width).coerceAtLeast(minScale) else 1f
            fitScale.floatValue = scale
            val height = (placeable.height * scale).toInt()
            layout(room, height) { placeable.place(0, (height - placeable.height) / 2) }
        }.drawWithContent {
            // A draw-time transform rather than a layer: no extra render node to keep in sync.
            val s = fitScale.floatValue
            if (s == 1f) drawContent()
            else scale(s, pivot = androidx.compose.ui.geometry.Offset(0f, size.height / 2f)) { this@drawWithContent.drawContent() }
        },
        countDown = true,
    )
}

private fun Duration.hms(): String {
    val s = seconds.coerceAtLeast(0)
    return if (s >= 3600) String.format(L10n.locale, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
    else String.format(L10n.locale, "%02d:%02d", s / 60, s % 60)
}

@Composable
private fun HeroCard(state: HomeState, onCheckIn: (WaktWindow, PrayerStatus) -> Unit, visible: () -> Boolean = { true }) {
    val clock = rememberNow(visible)
    // Recomposes only when the wakt opens or closes, not on every tick.
    val active by remember(state.active) { androidx.compose.runtime.derivedStateOf { state.active?.takeIf { clock.value in it } } }
    val scheme = MaterialTheme.colorScheme
    Card(border = rimBorder(onAccent = true), elevation = sheetElevation(), shape = HeroCardShape, colors = CardDefaults.cardColors(containerColor = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer)) {
      Box {
        Box(Modifier.matchParentSize().girihLattice(scheme.onPrimaryContainer.copy(alpha = 0.07f), strokeWidth = 1.2.dp))
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val active = active
            if (active != null) {
                val status = state.status(active)
                HeroTitle(active, stringResource(if (status.isPrayed) R.string.hero_logged else R.string.hero_wakt, active.displayName))
                Countdown { Duration.between(clock.value, active.end).hms() }
                Text(stringResource(R.string.hero_left_until, active.end.localTime()), style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current.copy(alpha = 0.8f))
                LinearWavyProgressIndicator(
                    // Read in the draw phase, so the tick only redraws the bar.
                    progress = { (Duration.between(active.start, clock.value).toMillis().toFloat() / active.duration.toMillis()).coerceIn(0f, 1f) },
                    // A still wave: a constantly moving one keeps the GPU busy for no information.
                    waveSpeed = 0.dp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = scheme.onPrimaryContainer,
                    trackColor = scheme.onPrimaryContainer.copy(alpha = 0.18f),
                )
                if (!status.isPrayed) {
                    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
                    Row(Modifier.padding(top = Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        // On time is the expected answer, so it leads and carries the solid fill.
                        Button(
                            onClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm); onCheckIn(active, PrayerStatus.ON_TIME) },
                            modifier = Modifier.weight(1.4f).heightIn(min = 56.dp).bouncy(),
                            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        ) { Text(stringResource(R.string.action_on_time_xp), style = MaterialTheme.typography.titleSmall, maxLines = 1, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = MaterialTheme.typography.titleSmall.fontSize)) }
                        FilledTonalButton(
                            onClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm); onCheckIn(active, PrayerStatus.PRAYED) },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp).bouncy(),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = scheme.onPrimaryContainer.copy(alpha = 0.10f), contentColor = scheme.onPrimaryContainer),
                        ) { Text(stringResource(R.string.action_prayed_xp), style = MaterialTheme.typography.titleSmall, maxLines = 1, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = MaterialTheme.typography.titleSmall.fontSize)) }
                    }
                } else {
                    Text(
                        stringResource(if (status == PrayerStatus.ON_TIME) R.string.hero_prayed_on_time else R.string.hero_prayed),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                val next = state.next
                if (next != null) HeroTitle(next, stringResource(R.string.hero_begins_in, next.displayName))
                else Text(stringResource(R.string.no_wakt_now), style = MaterialTheme.typography.titleMedium)
                if (next != null) {
                    Countdown { Duration.between(clock.value, next.start).hms() }
                    Text(stringResource(R.string.at_time, next.start.localTime()), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
      }
    }
}

/** Wakt name with its sun-position glyph and, quietly, its Arabic name. */
@Composable
private fun HeroTitle(window: WaktWindow, title: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SunPathGlyph(window.prayer, LocalContentColor.current, size = 22.dp)
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        Text(window.arabicName, style = ArabicLabelStyle, color = LocalContentColor.current.copy(alpha = 0.7f))
    }
}

@Composable
private fun PillRow(state: HomeState, vm: HomeViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        state.windows.forEach { window ->
            var menu by remember { mutableStateOf(false) }
            val status = state.status(window)
            Box(Modifier.weight(1f)) {
                WaktPill(
                    prayer = window.prayer,
                    name = window.displayName,
                    time = window.start.localTime(),
                    status = status,
                    active = state.active == window,
                    enabled = vm.isStarted(window),
                    onClick = { menu = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.menu_prayed)) }, onClick = { menu = false; vm.checkIn(window, PrayerStatus.PRAYED) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.menu_on_time)) }, onClick = { menu = false; vm.checkIn(window, PrayerStatus.ON_TIME) })
                    if (status.isPrayed) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_not_prayed)) }, onClick = { menu = false; vm.checkIn(window, PrayerStatus.NONE) })
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakRow(state: HomeState) {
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

/** Surah An-Nisa 4:103, the verse behind the word "wakt". Closes the Today screen. */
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
