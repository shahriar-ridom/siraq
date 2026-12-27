package app.wakt.ui.navigation

import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import app.wakt.core.designsystem.motion.WaktMotion
import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.border
import app.wakt.reminders.FridayLink
import kotlinx.coroutines.flow.first
import androidx.compose.ui.res.stringResource
import app.wakt.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.wakt.data.repository.XpEvents
import app.wakt.ui.components.XpCelebrationHost
import app.wakt.ui.deeds.DeedsBottomSheet
import app.wakt.ui.dhikr.DhikrScreen
import app.wakt.ui.home.HomeScreen
import app.wakt.ui.settings.SettingsScreen
import app.wakt.ui.tour.tourTarget
import kotlinx.serialization.Serializable

@Serializable data object TodayRoute
@Serializable data object QuranRoute
@Serializable data object JourneyRoute
@Serializable data object DhikrRoute
@Serializable data object SettingsRoute
/** One hadith, opened from Today or its notification; the section itself lives beside the Quran. */
@Serializable data class HadithRoute(val open: Int)

private enum class TopLevel(val route: Any, val label: Int, val icon: ImageVector, val spot: app.wakt.ui.tour.TourSpot? = null) {
    Today(TodayRoute, R.string.nav_today, Icons.Rounded.WbSunny),
    Quran(QuranRoute, R.string.nav_quran, Icons.AutoMirrored.Rounded.MenuBook, app.wakt.ui.tour.TourSpot.NAV_QURAN),
    Dhikr(DhikrRoute, R.string.nav_dhikr, Icons.Rounded.Spa, app.wakt.ui.tour.TourSpot.NAV_DHIKR),
    Journey(JourneyRoute, R.string.nav_journey, Icons.Rounded.AutoAwesome, app.wakt.ui.tour.TourSpot.NAV_JOURNEY),
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun WaktNavigation(
    xpEvents: XpEvents,
    openSquadsRequest: Int = 0,
    openQuranRequest: Int = 0,
    fridayLinkRequest: FridayLinkRequest? = null,
    hadithRequest: HadithRequest? = null,
    autoTour: Boolean = false,
    onTourSeen: () -> Unit = {},
) {
    val nav = rememberNavController()
    val tour = androidx.compose.runtime.remember { app.wakt.ui.tour.TourState() }
    // A Friday link waiting for its screen to pick it up: Al-Kahf in the reader, salawat or Jumu'ah duas.
    var pendingLink by rememberSaveable { mutableStateOf<FridayLink?>(null) }
    var readSection by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(app.wakt.ui.read.READ_QURAN) }
    val openFriday: (FridayLink) -> Unit = { link ->
        pendingLink = link
        if (link.surah != null) readSection = app.wakt.ui.read.READ_QURAN
        nav.navigateTopLevel(if (link.surah != null) QuranRoute else DhikrRoute)
    }
    androidx.compose.runtime.LaunchedEffect(fridayLinkRequest) {
        val request = fridayLinkRequest ?: return@LaunchedEffect
        // On a cold start the graph isn't set yet; wait for the first destination before navigating.
        nav.currentBackStackEntryFlow.first()
        openFriday(request.link)
    }
    val openHadiths = { readSection = app.wakt.ui.read.READ_HADITH; nav.navigateTopLevel(QuranRoute) }
    // Bumped by MainActivity when an invite link arrives.
    var journeyTab by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(app.wakt.ui.journey.JOURNEY_DEEDS) }
    androidx.compose.runtime.LaunchedEffect(openSquadsRequest) {
        if (openSquadsRequest > 0) { journeyTab = app.wakt.ui.journey.JOURNEY_SQUADS; nav.navigateTopLevel(JourneyRoute) }
    }
    // Bumped when the recitation notification is tapped.
    androidx.compose.runtime.LaunchedEffect(openQuranRequest) { if (openQuranRequest > 0) { readSection = app.wakt.ui.read.READ_QURAN; nav.navigateTopLevel(QuranRoute) } }
    // A tap on the daily hadith notification.
    androidx.compose.runtime.LaunchedEffect(hadithRequest) {
        val request = hadithRequest ?: return@LaunchedEffect
        nav.currentBackStackEntryFlow.first()
        nav.navigate(HadithRoute(request.id)) { launchSingleTop = true }
    }
    val entry by nav.currentBackStackEntryAsState()
    val current = TopLevel.entries.firstOrNull { tl -> entry?.destination?.hierarchy?.any { it.hasRoute(tl.route::class) } == true }
    var showDeedSheet by rememberSaveable { mutableStateOf(false) }
    val immersive = androidx.compose.runtime.remember { mutableStateOf(false) }
    val skyOnTop = androidx.compose.runtime.remember { mutableStateOf(false) }
    StatusBarIcons(light = skyOnTop.value)

    // First launch after setup (or first launch of an update that added the tour): start once
    // the first screen has laid out, so the spotlight has something to land on.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (autoTour) { nav.currentBackStackEntryFlow.first(); kotlinx.coroutines.delay(700); tour.start() }
    }
    // Each step brings its tab on screen.
    androidx.compose.runtime.LaunchedEffect(tour.step) {
        val step = tour.current ?: return@LaunchedEffect
        when (step.tab) {
            app.wakt.ui.tour.TourTab.TODAY -> if (current != TopLevel.Today) nav.navigateTopLevel(TodayRoute)
            app.wakt.ui.tour.TourTab.QURAN -> { readSection = app.wakt.ui.read.READ_QURAN; nav.navigateTopLevel(QuranRoute) }
            app.wakt.ui.tour.TourTab.DHIKR -> nav.navigateTopLevel(DhikrRoute)
            app.wakt.ui.tour.TourTab.JOURNEY_DEEDS -> { journeyTab = app.wakt.ui.journey.JOURNEY_DEEDS; nav.navigateTopLevel(JourneyRoute) }
            app.wakt.ui.tour.TourTab.JOURNEY_PROGRESS -> { journeyTab = app.wakt.ui.journey.JOURNEY_PROGRESS; nav.navigateTopLevel(JourneyRoute) }
            app.wakt.ui.tour.TourTab.JOURNEY_SQUADS -> { journeyTab = app.wakt.ui.journey.JOURNEY_SQUADS; nav.navigateTopLevel(JourneyRoute) }
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalImmersiveMode provides immersive, LocalSkyOnTop provides skyOnTop, app.wakt.ui.tour.LocalTour provides tour) {
    Box(Modifier.fillMaxSize()) {
        app.wakt.ui.components.WaktBackdrop(Modifier.matchParentSize())
        // One shared layout over every destination, so an element (the rank crest) can travel
        // from one tab to another.
        androidx.compose.animation.SharedTransitionLayout {
        val sharedLayout = this
        NavHost(
            navController = nav,
            startDestination = TodayRoute,
            // Edge-to-edge apps aren't resized for the keyboard: keep content (and focused fields) above it.
            modifier = Modifier.fillMaxSize().imePadding(),
            // Tabs swap with a quick zoom-fade; Settings pushes in from the side and pops back
            // the way it came (and follows the finger with predictive back).
            enterTransition = {
                if (targetState.destination.hasRoute(SettingsRoute::class)) slideInHorizontally(WaktMotion.smooth(IntOffset.VisibilityThreshold)) { it } + fadeIn(WaktMotion.fade())
                else fadeIn(WaktMotion.fade()) + scaleIn(WaktMotion.snappy(), initialScale = 0.97f)
            },
            exitTransition = {
                if (targetState.destination.hasRoute(SettingsRoute::class)) slideOutHorizontally(WaktMotion.smooth(IntOffset.VisibilityThreshold)) { -it / 4 } + fadeOut(WaktMotion.fade())
                else fadeOut(spring(stiffness = 1_400f))
            },
            popEnterTransition = {
                if (initialState.destination.hasRoute(SettingsRoute::class)) slideInHorizontally(WaktMotion.smooth(IntOffset.VisibilityThreshold)) { -it / 4 } + fadeIn(WaktMotion.fade())
                else fadeIn(WaktMotion.fade()) + scaleIn(WaktMotion.snappy(), initialScale = 0.97f)
            },
            popExitTransition = {
                if (initialState.destination.hasRoute(SettingsRoute::class)) slideOutHorizontally(WaktMotion.smooth(IntOffset.VisibilityThreshold)) { it } + fadeOut(WaktMotion.fade())
                else fadeOut(spring(stiffness = 1_400f))
            },
        ) {
            composable<TodayRoute> {
                withShared(sharedLayout) {
                    HomeScreen(
                        onOpenSettings = { nav.navigate(SettingsRoute) },
                        onOpenFriday = openFriday,
                        onOpenHadith = { if (it == 0) openHadiths() else nav.navigate(HadithRoute(it)) },
                        onOpenProgress = { journeyTab = app.wakt.ui.journey.JOURNEY_PROGRESS; nav.navigateTopLevel(JourneyRoute) },
                        onOpenRanks = { journeyTab = app.wakt.ui.journey.JOURNEY_SQUADS; nav.navigateTopLevel(JourneyRoute) },
                    )
                }
            }
            composable<QuranRoute> {
                withShared(sharedLayout) { app.wakt.ui.read.ReadScreen(readSection, { readSection = it }, openSurah = pendingLink?.surah, onOpened = { pendingLink = null }) }
            }
            composable<JourneyRoute> {
                withShared(sharedLayout) { app.wakt.ui.journey.JourneyScreen(tab = journeyTab, onTab = { journeyTab = it }) }
            }
            composable<DhikrRoute> {
                withShared(sharedLayout) { DhikrScreen(link = pendingLink?.takeIf { it.surah == null }, onLinkOpened = { pendingLink = null }) }
            }
            composable<HadithRoute> { entry ->
                app.wakt.ui.hadith.HadithScreen(open = entry.toRoute<HadithRoute>().open, onBack = { nav.popBackStack() }, onAll = { nav.popBackStack(); openHadiths() })
            }
            composable<SettingsRoute> {
                SettingsScreen(onBack = { nav.popBackStack() }, onReplayTour = { nav.popBackStack(); tour.start() })
            }
        }
        }

        // Content fades out under the toolbar, so the bar floats on calm ground instead of on
        // whatever card happens to scroll beneath it.
        val chromeVisible = current != null && !WindowInsets.isImeVisible && (!immersive.value || tour.active)
        val bottomScrim = MaterialTheme.colorScheme.background
        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(WaktMotion.fade()),
            exit = fadeOut(WaktMotion.fade()),
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.navigationBars.add(WindowInsets(bottom = 112.dp)))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to bottomScrim.copy(alpha = 0f), 0.45f to bottomScrim.copy(alpha = 0.75f), 1f to bottomScrim.copy(alpha = 0.95f),
                    )),
            )
        }

        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
            enter = slideInVertically(WaktMotion.snappy(IntOffset.VisibilityThreshold)) { it } + fadeIn(WaktMotion.fade()),
            exit = slideOutVertically(WaktMotion.smooth(IntOffset.VisibilityThreshold)) { it } + fadeOut(WaktMotion.fade()),
        ) {
            // Logging a deed belongs with deeds: the toolbar's FAB only appears on Journey, and
            // reading screens (Quran, duas) get a toolbar that is navigation only.
            val colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            // A floating island, not part of the page: a real shadow, plus a 1.dp rim that is
            // brighter on top (light catching the edge) so it reads even over same-tone cards.
            val rim = androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f), MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)),
            )
            val island = Modifier.border(1.dp, rim, androidx.compose.foundation.shape.CircleShape)
            val items: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                TopLevel.entries.forEach { item ->
                    ToolbarItem(
                        stringResource(item.label), item.icon, selected = item == current,
                        modifier = item.spot?.let { Modifier.tourTarget(it) } ?: Modifier,
                    ) { nav.navigateTopLevel(item.route) }
                }
            }
            // The FAB sits beside the bar, not inside it, so the bar keeps one shape (and one
            // rim) on every tab; it springs in only on Journey, where deeds live.
            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = colors,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    modifier = island,
                    expandedShadowElevation = 8.dp,
                    content = items,
                )
                AnimatedVisibility(
                    visible = current == TopLevel.Journey,
                    // Slides out from behind the bar and fades in; the slot opens with it, so the
                    // bar glides aside instead of jumping. Leaving reverses the same path.
                    enter = expandHorizontally(WaktMotion.snappy(IntSize.VisibilityThreshold), expandFrom = Alignment.Start) +
                        slideInHorizontally(WaktMotion.bouncy(IntOffset.VisibilityThreshold)) { -it } +
                        fadeIn(WaktMotion.fade()),
                    exit = shrinkHorizontally(WaktMotion.smooth(IntSize.VisibilityThreshold), shrinkTowards = Alignment.Start) +
                        slideOutHorizontally(WaktMotion.smooth(IntOffset.VisibilityThreshold)) { -it } +
                        fadeOut(WaktMotion.fade()),
                ) {
                    androidx.compose.material3.FloatingActionButton(
                        onClick = { showDeedSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = MaterialTheme.shapes.large,
                        // The gap travels with the FAB, so it opens and closes smoothly too.
                        modifier = Modifier.padding(start = 8.dp).tourTarget(app.wakt.ui.tour.TourSpot.FAB).bouncy().size(64.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.log_a_deed))
                    }
                }
            }
        }

        // Soft fade under the status bar: content dissolves instead of being cut by a hard band.
        // Today's sky runs all the way up, so it does without.
        val scrim = MaterialTheme.colorScheme.background
        AnimatedVisibility(visible = !skyOnTop.value, modifier = Modifier.align(Alignment.TopCenter), enter = fadeIn(WaktMotion.fade()), exit = fadeOut(WaktMotion.fade())) {
        Box(
            Modifier.fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars.add(WindowInsets(top = 24.dp)))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to scrim.copy(alpha = 0.96f), 0.55f to scrim.copy(alpha = 0.85f), 1f to scrim.copy(alpha = 0f),
                )),
        )
        }

        app.wakt.ui.tour.TourOverlay(tour, onFinish = onTourSeen)
        // A new version waits until the tour is over.
        app.wakt.ui.update.UpdateHost(suppressed = tour.active)

        if (!showDeedSheet) XpCelebrationHost(xpEvents.flow, Modifier.align(Alignment.TopCenter).statusBarsPadding())

        if (showDeedSheet) {
            DeedsBottomSheet(
                onDismiss = { showDeedSheet = false },
                xpEvents = xpEvents.flow,
            )
        }
    }
}
}

/**
 * Every slot has the same width, so the toolbar never changes size between tabs. The selected
 * destination gets a tonal indicator pill; labels stay available to TalkBack.
 */
@Composable
private fun ToolbarItem(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val indicator by androidx.compose.animation.animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent,
        animationSpec = WaktMotion.fade(),
        label = "navIndicator",
    )
    // The icon of the tab you land on pops, like a spring-loaded key.
    val pop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(selected) {
        if (selected && pop.value == 1f) {
            pop.animateTo(1.18f, spring(dampingRatio = 1f, stiffness = 2_200f))
            pop.animateTo(1f, WaktMotion.bouncy())
        }
    }
    Surface(
        onClick = {
            if (!selected) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
            onClick()
        },
        shape = MaterialTheme.shapes.extraLarge,
        color = indicator,
        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.bouncy().size(width = 56.dp, height = 48.dp).semantics {
            this.selected = selected
            role = Role.Tab
            contentDescription = label
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value })
        }
    }
}

/** True while a reading screen (Quran reader, a dua category) wants the bottom chrome hidden. */
val LocalImmersiveMode = androidx.compose.runtime.staticCompositionLocalOf { mutableStateOf(false) }

/** True while Today's sky is under the status bar, whatever the theme. */
val LocalSkyOnTop = androidx.compose.runtime.staticCompositionLocalOf { mutableStateOf(false) }

/** Light status bar icons over the sky; everywhere else they follow the theme. */
@Composable
private fun StatusBarIcons(light: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    val window = androidx.activity.compose.LocalActivity.current?.window ?: return
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    androidx.compose.runtime.LaunchedEffect(light, dark) {
        // The activity sets the bars' style when the theme changes; this comes after it.
        kotlinx.coroutines.yield()
        androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark && !light
    }
}

/** Hides the floating toolbar while [active] and this composable is on screen. */
@Composable
fun ImmersiveWhile(active: Boolean) {
    val state = LocalImmersiveMode.current
    androidx.compose.runtime.DisposableEffect(active) {
        state.value = active
        onDispose { state.value = false }
    }
}

/** Gives a destination's content the scopes it needs for elements shared across tabs. */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
private fun androidx.compose.animation.AnimatedContentScope.withShared(
    layout: androidx.compose.animation.SharedTransitionScope,
    content: @Composable () -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(
        app.wakt.ui.components.LocalSharedScopes provides app.wakt.ui.components.SharedScopes(layout, this),
        content = content,
    )
}

/** A Friday link from a notification; a new instance each time, so the same link can open twice. */
class FridayLinkRequest(val link: FridayLink)

/** A hadith from a notification; a new instance each time, like [FridayLinkRequest]. */
class HadithRequest(val id: Int)


private fun NavHostController.navigateTopLevel(route: Any) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
