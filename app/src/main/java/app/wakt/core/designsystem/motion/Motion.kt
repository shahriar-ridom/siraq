package app.wakt.core.designsystem.motion

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.node.requireDensity
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Wakt's motion language: springs everywhere, tuned the way iOS tunes them. Movement settles
 * with a hint of overshoot ("snappy"), fades never bounce, and anything the finger touches
 * answers within a frame. Springs keep their velocity when interrupted, so a tap mid-animation
 * redirects it instead of restarting it.
 */
object WaktMotion {
    /** Default for things that move or resize: quick, with a small overshoot (iOS `.snappy`). */
    fun <T> snappy(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.86f, stiffness = 520f, visibilityThreshold = visibilityThreshold)

    /** Small things that should feel springy: icons, pills, a FAB arriving (iOS `.bouncy`). */
    fun <T> bouncy(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.62f, stiffness = 560f, visibilityThreshold = visibilityThreshold)

    /** Large surfaces (screens, sheets): no overshoot, so the edge never wobbles. */
    fun <T> smooth(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        spring(dampingRatio = 1f, stiffness = 340f, visibilityThreshold = visibilityThreshold)

    /** Fades and colour changes: critically damped and fast. */
    fun <T> fade(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 900f)

    /** One digit rolling over: quick, with a little settle at the end. */
    internal val digitRoll = spring<Float>(dampingRatio = 0.85f, stiffness = 900f, visibilityThreshold = 0.004f)

    /** A finger going down: immediate, no overshoot. */
    internal val press = spring<Float>(dampingRatio = 1f, stiffness = 1_600f)

    /** A finger lifting: the surface springs back past its size and settles. */
    internal val release = spring<Float>(dampingRatio = 0.48f, stiffness = 520f)
}

/** The Material motion scheme with iOS-like tuning; every M3 component (sheets, switches, chips) uses it. */
@Immutable
object WaktMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(0.86f, 520f)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(0.78f, 1_000f)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(0.9f, 300f)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 900f)
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, Spring.StiffnessHigh * 1.5f)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 420f)
}

/**
 * Press feedback: the element sinks slightly under the finger and springs back when released.
 * The depth is a fixed distance, so a small icon and a full-width card feel equally deep.
 *
 * It only observes touches (it never consumes them), so it works on top of any clickable, and
 * scale is applied in a graphics layer: no recomposition or relayout per frame. A quick tap still
 * plays the full press so it never feels dead; a touch that turns into a scroll lets go at once.
 */
fun Modifier.bouncy(depth: Dp = 5.dp): Modifier = this then BouncyElement(depth)

private data class BouncyElement(val depth: Dp) : ModifierNodeElement<BouncyNode>() {
    override fun create() = BouncyNode(depth)
    override fun update(node: BouncyNode) { node.depth = depth }
    override fun InspectorInfo.inspectableProperties() { name = "bouncy"; properties["depth"] = depth }
}

private class BouncyNode(var depth: Dp) :
    Modifier.Node(), PointerInputModifierNode, LayoutModifierNode, CompositionLocalConsumerModifierNode {

    private val scale = Animatable(1f)
    private var tracking = false
    private var pressedAt = 0L
    private var pressJob: Job? = null
    private var reduced = false

    override fun onAttach() {
        val resolver = currentValueOf(LocalContext).contentResolver
        reduced = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
        }
    }

    private fun pressedScale(bounds: IntSize): Float {
        val longest = maxOf(bounds.width, bounds.height).coerceAtLeast(1)
        val shrink = (depth.value * requireDensity().density * 2f) / longest
        return 1f - shrink.coerceIn(0.018f, 0.1f)
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (reduced || pass != PointerEventPass.Final) return
        val change = pointerEvent.changes.firstOrNull() ?: return
        when (pointerEvent.type) {
            PointerEventType.Press -> if (!tracking && pointerEvent.changes.size == 1) {
                tracking = true
                pressedAt = change.uptimeMillis
                val target = pressedScale(bounds)
                // A short wait, so the start of a scroll doesn't make every card flinch.
                pressJob = coroutineScope.launch {
                    delay(PRESS_DELAY_MS)
                    scale.animateTo(target, WaktMotion.press)
                }
            }
            // A scroll (or another gesture) took the pointer: let go without a bounce.
            PointerEventType.Move -> if (tracking && change.isConsumed && !change.changedToUpIgnoringConsumed()) {
                tracking = false
                pressJob?.cancel()
                coroutineScope.launch { scale.animateTo(1f, WaktMotion.press) }
            }
            PointerEventType.Release -> if (tracking) {
                tracking = false
                pressJob?.cancel()
                val inside = change.position.x in 0f..bounds.width.toFloat() && change.position.y in 0f..bounds.height.toFloat()
                val target = pressedScale(bounds)
                val held = change.uptimeMillis - pressedAt
                coroutineScope.launch {
                    // A quick tap gets a full, if brief, press before the spring back.
                    if (inside && held < PRESS_DELAY_MS + MIN_PRESS_MS) scale.animateTo(target, WaktMotion.press)
                    scale.animateTo(1f, if (inside) WaktMotion.release else WaktMotion.press)
                }
            }
        }
    }

    override fun onCancelPointerInput() {
        if (!tracking) return
        tracking = false
        pressJob?.cancel()
        coroutineScope.launch { scale.animateTo(1f, WaktMotion.press) }
    }

    private companion object {
        const val PRESS_DELAY_MS = 40L
        const val MIN_PRESS_MS = 60L
    }
}

private fun androidx.compose.ui.input.pointer.PointerInputChange.changedToUpIgnoringConsumed() = previousPressed && !pressed

/**
 * Text whose digits roll as they change, like iOS numeric content transitions: a bigger digit
 * rolls in from below, a smaller one from above, and a countdown always from above. Only the
 * characters that changed move. TalkBack reads the whole string once.
 *
 * Each character is drawn straight onto a canvas and the roll runs in the draw phase, so a
 * ticking countdown costs one small redraw per frame, with no recomposition or layout.
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    countDown: Boolean = false,
) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 24)
    val ink = color.takeOrElse { style.color.takeOrElse { androidx.compose.material3.LocalContentColor.current } }
    val resolved = remember(style, ink) { style.copy(color = ink) }
    // Keyed by position from the right, so "9" -> "10" adds a digit on the left instead of
    // shifting every digit along.
    val slots = remember(text) { text.reversed().mapIndexed { i, c -> i to c }.reversed() }
    Row(modifier.clearAndSetSemantics { contentDescription = text }, verticalAlignment = Alignment.CenterVertically) {
        slots.forEach { (slot, char) ->
            androidx.compose.runtime.key(slot) { RollingChar(char, resolved, measurer, countDown) }
        }
    }
}

@Composable
private fun RollingChar(char: Char, style: TextStyle, measurer: androidx.compose.ui.text.TextMeasurer, countDown: Boolean) {
    var shown by remember { androidx.compose.runtime.mutableStateOf(char) }
    var previous by remember { androidx.compose.runtime.mutableStateOf<Char?>(null) }
    var fromBelow by remember { androidx.compose.runtime.mutableStateOf(true) }
    val progress = remember { Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(char) {
        if (char == shown) return@LaunchedEffect
        val digits = char.isDigit() && shown.isDigit()
        fromBelow = !countDown && digits && Character.getNumericValue(char) > Character.getNumericValue(shown)
        previous = shown
        shown = char
        progress.snapTo(0f)
        progress.animateTo(1f, WaktMotion.digitRoll)
        previous = null
    }
    val now = remember(shown, style) { measurer.measure(shown.toString(), style, maxLines = 1, softWrap = false) }
    val before = previous?.let { p -> remember(p, style) { measurer.measure(p.toString(), style, maxLines = 1, softWrap = false) } }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val width = with(density) { now.size.width.toDp() }
    val height = with(density) { now.size.height.toDp() }
    // At rest the glyph is plain text: nothing reads animation state while drawing, so a
    // countdown kept composed off screen by a lazy list never asks for frames.
    if (before == null) {
        androidx.compose.foundation.text.BasicText(shown.toString(), Modifier.size(width, height), style = style, maxLines = 1, softWrap = false)
        return
    }
    // While rolling, the progress is read only here, in the draw phase: no recomposition or
    // layout per frame.
    androidx.compose.foundation.Canvas(Modifier.size(width, height)) {
        val p = progress.value
        if (before == null || p >= 1f) {
            drawText(now)
            return@Canvas
        }
        val travel = size.height * 0.42f
        val dir = if (fromBelow) 1f else -1f
        drawText(before, topLeft = androidx.compose.ui.geometry.Offset((size.width - before.size.width) / 2f, -dir * travel * p), alpha = (1f - p * 1.8f).coerceIn(0f, 1f))
        drawText(now, topLeft = androidx.compose.ui.geometry.Offset(0f, dir * travel * (1f - p)), alpha = (p * 1.6f).coerceIn(0f, 1f))
    }
}

/**
 * List item animation in Wakt's springs: rows glide to their new place with a small settle and
 * fade without bouncing. Use in place of `Modifier.animateItem()` inside a lazy list item.
 */
fun androidx.compose.foundation.lazy.LazyItemScope.springItem(): Modifier = Modifier.animateItem(
    fadeInSpec = WaktMotion.fade(),
    placementSpec = WaktMotion.snappy(androidx.compose.ui.unit.IntOffset.VisibilityThreshold),
    fadeOutSpec = WaktMotion.fade(),
)
