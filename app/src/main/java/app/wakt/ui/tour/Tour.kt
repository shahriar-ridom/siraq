package app.wakt.ui.tour

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy

/** Places on screen the tour can point at. Each is marked with [tourTarget] where it's drawn. */
enum class TourSpot { HERO, PILLS, HASANAH, NIGHT, DAY, HEATMAP, NAV_QURAN, NAV_DHIKR, NAV_JOURNEY, FAB, JOURNEY_SWITCH, SETTINGS }

/** Which tab a step needs on screen. */
enum class TourTab { TODAY, QURAN, DHIKR, JOURNEY_DEEDS, JOURNEY_PROGRESS, JOURNEY_SQUADS }

data class TourStep(val spot: TourSpot, val tab: TourTab, @param:StringRes val title: Int, @param:StringRes val body: Int)

val TOUR_STEPS = listOf(
    TourStep(TourSpot.HERO, TourTab.TODAY, R.string.tour_hero_title, R.string.tour_hero_body),
    TourStep(TourSpot.PILLS, TourTab.TODAY, R.string.tour_pills_title, R.string.tour_pills_body),
    TourStep(TourSpot.HASANAH, TourTab.TODAY, R.string.tour_hasanah_title, R.string.tour_hasanah_body),
    TourStep(TourSpot.NIGHT, TourTab.TODAY, R.string.tour_night_title, R.string.tour_night_body),
    TourStep(TourSpot.DAY, TourTab.TODAY, R.string.tour_day_title, R.string.tour_day_body),
    TourStep(TourSpot.NAV_QURAN, TourTab.QURAN, R.string.tour_quran_title, R.string.tour_quran_body),
    TourStep(TourSpot.NAV_DHIKR, TourTab.DHIKR, R.string.tour_dhikr_title, R.string.tour_dhikr_body),
    TourStep(TourSpot.NAV_JOURNEY, TourTab.JOURNEY_DEEDS, R.string.tour_deeds_title, R.string.tour_deeds_body),
    TourStep(TourSpot.FAB, TourTab.JOURNEY_DEEDS, R.string.tour_fab_title, R.string.tour_fab_body),
    TourStep(TourSpot.HEATMAP, TourTab.JOURNEY_PROGRESS, R.string.tour_heatmap_title, R.string.tour_heatmap_body),
    TourStep(TourSpot.JOURNEY_SWITCH, TourTab.JOURNEY_SQUADS, R.string.tour_squads_title, R.string.tour_squads_body),
    TourStep(TourSpot.SETTINGS, TourTab.TODAY, R.string.tour_settings_title, R.string.tour_settings_body),
)

/** Where each [TourSpot] currently is (root coordinates), and which step is showing. */
@Stable
class TourState {
    internal val bounds = mutableStateMapOf<TourSpot, Rect>()
    var step by mutableStateOf<Int?>(null)
        private set
    val current: TourStep? get() = step?.let(TOUR_STEPS::getOrNull)
    val active: Boolean get() = step != null

    private var forward = true

    fun start() { forward = true; step = 0 }
    fun next() { forward = true; step = step?.let { if (it + 1 < TOUR_STEPS.size) it + 1 else null } }
    fun back() { forward = false; step = step?.let { (it - 1).coerceAtLeast(0) } }

    /**
     * The current step's element doesn't exist right now (no hero before a location is set, no
     * night card in the morning): move on in the direction the user was going.
     */
    fun skipCurrent() {
        val s = step ?: return
        if (forward || s == 0) next() else back()
    }
    fun stop() { step = null }
}

val LocalTour = staticCompositionLocalOf<TourState?> { null }

/** Marks this element as [spot] for the tour. Does nothing outside a tour host. */
fun Modifier.tourTarget(spot: TourSpot): Modifier = composed {
    val tour = LocalTour.current ?: return@composed this
    DisposableEffect(tour, spot) { onDispose { tour.bounds.remove(spot) } }
    onGloballyPositioned { tour.bounds[spot] = it.boundsInRoot() }
}

/**
 * Scrolls a LazyColumn until the item with [key] is in view and brings it to the top. Items
 * below the fold aren't composed yet, so it walks down a screen at a time until one appears.
 */
suspend fun LazyListState.revealKey(key: Any, headroomPx: Int = 0): Boolean {
    layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let { animateScrollToItem(it.index, -headroomPx); return true }
    scrollToItem(0)
    repeat(24) {
        layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let { animateScrollToItem(it.index, -headroomPx); return true }
        if (!canScrollForward) return false
        scrollBy(layoutInfo.viewportSize.height * 0.7f)
    }
    return false
}

/**
 * Dims everything except the current step's element, rings it, and shows the step's card
 * beside it. Touches don't reach the app underneath while the tour runs. A step whose element
 * doesn't exist right now is skipped by the screen that owns it ([TourState.skipCurrent]);
 * until then its card shows centred.
 */
@Composable
fun TourOverlay(tour: TourState, onFinish: () -> Unit) {
    val step = tour.step ?: return
    val spec = TOUR_STEPS[step]
    val target = tour.bounds[spec.spot]
    val density = LocalDensity.current
    val pad = with(density) { 10.dp.toPx() }
    val hole = target?.let { Rect(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad) }
    val animated by animateRectAsState(hole ?: Rect.Zero, tween(380), label = "tourHole")
    val last = step == TOUR_STEPS.lastIndex
    val finish = { tour.stop(); onFinish() }
    BackHandler { if (step == 0) finish() else tour.back() }

    val scrim = Color.Black.copy(alpha = 0.72f)
    val ring = MaterialTheme.colorScheme.primary
    val pulse by rememberInfiniteTransition(label = "tourPulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Restart), label = "pulse",
    )

    Box(
        Modifier.fillMaxSize()
            // Being hit at all stops touches reaching the app underneath (siblings below aren't
            // hit-tested). Nothing is consumed: a consumed move makes the card's buttons cancel
            // their click, so a real finger, which always moves a little, could never press Next.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(scrim)
            if (hole != null) {
                val radius = CornerRadius(28.dp.toPx())
                drawRoundRect(Color.Transparent, animated.topLeft, animated.size, radius, blendMode = BlendMode.Clear)
                drawRoundRect(ring, animated.topLeft, animated.size, radius, style = Stroke(2.dp.toPx()))
                // A soft ring breathing outwards draws the eye without moving anything.
                val grow = 14.dp.toPx() * pulse
                drawRoundRect(
                    ring.copy(alpha = 0.5f * (1f - pulse)),
                    Offset(animated.left - grow, animated.top - grow),
                    Size(animated.width + 2 * grow, animated.height + 2 * grow),
                    CornerRadius(28.dp.toPx() + grow),
                    style = Stroke(2.dp.toPx()),
                )
            }
        }

        val safe = WindowInsets.safeDrawing
        CardPlacement(hole, gap = with(density) { 16.dp.roundToPx() }, safeTop = safe.getTop(density), safeBottom = safe.getBottom(density)) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.padding(horizontal = 20.dp).widthIn(max = 420.dp).fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = { fadeIn(tween(220, 60)) togetherWith fadeOut(tween(120)) },
                        label = "tourText",
                    ) { s ->
                        val st = TOUR_STEPS[s]
                        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                stringResource(R.string.tour_counter, s + 1, TOUR_STEPS.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(stringResource(st.title), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(st.body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        if (!last) TextButton(onClick = finish, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.tour_skip)) }
                        Spacer(Modifier.weight(1f))
                        if (step > 0) TextButton(onClick = tour::back, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back)) }
                        Button(
                            onClick = { if (last) finish() else tour.next() },
                            modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp).bouncy(),
                        ) { Text(stringResource(if (last) R.string.tour_done else R.string.tour_next)) }
                    }
                }
            }
        }
    }
}

/** Puts the card under the highlighted element, or above it when the element sits low. */
@Composable
private fun CardPlacement(hole: Rect?, gap: Int, safeTop: Int, safeBottom: Int, content: @Composable () -> Unit) {
    Layout(content, Modifier.fillMaxSize()) { measurables, constraints ->
        val card = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth))
        val height = constraints.maxHeight
        val x = (constraints.maxWidth - card.width) / 2
        val y = when {
            hole == null -> (height - card.height) / 2
            hole.center.y > height / 2f -> (hole.top.toInt() - gap - card.height).coerceAtLeast(safeTop + gap)
            else -> (hole.bottom.toInt() + gap).coerceAtMost(height - safeBottom - gap - card.height)
        }
        layout(constraints.maxWidth, height) { card.place(x, y) }
    }
}
