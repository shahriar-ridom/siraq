package app.wakt.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.core.designsystem.motion.springItem
import app.wakt.core.designsystem.theme.Space
import app.wakt.core.i18n.L10n
import app.wakt.ui.navigation.LocalSkyOnTop
import app.wakt.ui.tour.TourSpot
import app.wakt.ui.tour.revealKey
import app.wakt.ui.tour.tourTarget
import java.time.Instant

internal fun Instant.localTime(): String = L10n.time(this)

/**
 * Today: the sky with the prayer dial, the five prayers, and then only what belongs to this day
 * (the night's card, Friday, one sunnah, one hadith). Progress over time lives in Journey.
 */
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenFriday: (app.wakt.reminders.FridayLink) -> Unit = {},
    onOpenRanks: () -> Unit = {},
    onOpenProgress: () -> Unit = {},
    onOpenHadith: (Int) -> Unit = {},
    vm: HomeViewModel = hiltViewModel(),
    hadithVm: app.wakt.ui.hadith.HadithDeckViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val night by vm.night.collectAsStateWithLifecycle()
    val friday by vm.friday.collectAsStateWithLifecycle()
    val day by vm.day.collectAsStateWithLifecycle()
    val hadiths by hadithVm.state.collectAsStateWithLifecycle()
    val language = app.wakt.ui.dhikr.currentLanguage
    LaunchedEffect(language) { hadithVm.setLanguage(language) }
    LifecycleResumeEffect(Unit) { vm.onResume(); onPauseOrDispose { } }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        vm.onResume()
        if (granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true) vm.useDeviceLocation()
    }
    val allow = {
        launcher.launch(buildList {
            if (state.needsLocation) add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (state.needsNotifications && Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray())
    }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val top = insets.calculateTopPadding()

    val listState = rememberLazyListState()
    // The tour brings each Today card into view before pointing at it.
    val tour = app.wakt.ui.tour.LocalTour.current
    val tourSpot = tour?.current?.spot
    val tourHeadroom = with(LocalDensity.current) { 48.dp.roundToPx() }
    LaunchedEffect(tourSpot) {
        val key = when (tourSpot) {
            TourSpot.HERO -> "hero"
            TourSpot.PILLS -> "pills"
            TourSpot.NIGHT -> "night"
            TourSpot.DAY -> "day"
            TourSpot.HASANAH, TourSpot.SETTINGS -> "header"
            else -> null
        } ?: return@LaunchedEffect
        // The sky reads best from the very top of the list. Others stop a little below the top,
        // clear of the status bar. What isn't on Today right now (no location yet, daytime) is skipped.
        when (key) {
            "header" -> listState.animateScrollToItem(0)
            "hero" -> if (state.windows.isNotEmpty()) listState.animateScrollToItem(0) else tour?.skipCurrent()
            else -> if (!listState.revealKey(key, tourHeadroom)) tour?.skipCurrent()
        }
    }
    // The list keeps an item composed after it scrolls away; the dial's clock only ticks (and its
    // digits only roll) while the sky is actually on screen.
    val skyVisible by remember { derivedStateOf { listState.layoutInfo.visibleItemsInfo.any { it.key == "sky" && it.offset + it.size > 0 } } }
    // While the sky reaches under the status bar, the bar's icons stay light and nothing fades over it.
    val statusBar = with(LocalDensity.current) { top.roundToPx() }
    val skyOnTop by remember(statusBar) {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && (listState.layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.offset + it.size > statusBar * 2 } ?: true) }
    }
    val chrome = LocalSkyOnTop.current
    DisposableEffect(skyOnTop) { chrome.value = skyOnTop; onDispose { chrome.value = false } }

    val side = Modifier.padding(horizontal = Space.l)
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = insets.calculateBottomPadding() + 112.dp),
        verticalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        item(key = "sky") { SkyPanel(state, top, onOpenSettings, onOpenRanks, onAllowLocation = allow, onCheckIn = vm::checkIn, visible = { skyVisible }, scrolled = { listState.firstVisibleItemScrollOffset }) }

        if (state.loaded && !state.needsLocation && state.needsNotifications) item(key = "notifications") { NotificationsRow(allow, side) }

        if (state.windows.isNotEmpty()) item(key = "pills") {
            PrayerList(state, vm::isStarted, vm::checkIn, onOpenProgress, (if (state.needsNotifications) side else side.tuckedUp(20.dp)).tourTarget(TourSpot.PILLS))
        }

        if (night.active) item(key = "night") {
            NightWatchCard(night, onSleep = vm::goToSleep, onStillUp = vm::stillUp, onTahajjudDone = vm::tahajjudDone, modifier = springItem().then(side).tourTarget(TourSpot.NIGHT))
        }

        // The wakt comes first every day; Friday and the day's sunnah follow it.
        if (friday.active) item(key = "friday") {
            JumuahCard(friday, onToggle = vm::toggleSunnah, onPrayed = vm::jumuahPrayed, onOpen = onOpenFriday, modifier = springItem().then(side))
        }

        // The day itself: occasions, the sunnah of the day, deeds that earn Hasanah.
        if (day.visible) item(key = "day") {
            DayCard(day, onToggle = vm::toggleDayDeed, onOpen = onOpenFriday, modifier = springItem().then(side).tourTarget(TourSpot.DAY))
        }

        // The day's hadiths, one at a time.
        if (hadiths.cards.isNotEmpty()) item(key = "hadith") {
            app.wakt.ui.hadith.HadithCard(hadiths, onOpen = onOpenHadith, modifier = springItem().then(side))
        }
    }
}

/** Moves an item up into the empty top of the sheet, taking that much less room. */
private fun Modifier.tuckedUp(by: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height - by.roundToPx()) { placeable.place(0, -by.roundToPx()) }
}

/** One quiet line while reminders are off; it goes away once they're allowed. */
@Composable
private fun NotificationsRow(onAllow: () -> Unit, modifier: Modifier) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = modifier) {
        Row(Modifier.fillMaxWidth().padding(start = Space.l, end = Space.s, top = Space.xs, bottom = Space.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Icon(Icons.Rounded.NotificationsActive, null)
            Text(stringResource(R.string.home_setup_notif_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(modifier = Modifier.bouncy(), onClick = onAllow) { Text(stringResource(R.string.allow)) }
        }
    }
}
