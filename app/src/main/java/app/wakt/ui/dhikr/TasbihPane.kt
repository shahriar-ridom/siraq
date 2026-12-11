package app.wakt.ui.dhikr

import androidx.compose.ui.graphics.graphicsLayer
import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.dhikr.TasbihHapticsMode
import app.wakt.domain.dhikr.Dhikr
import app.wakt.domain.dhikr.TasbihMode
import app.wakt.domain.dhikr.TasbihPulse
import app.wakt.domain.dhikr.TasbihRoutine
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val ChipModes: List<TasbihMode> =
    TasbihRoutine.entries.map { TasbihMode.Routine(it) } +
        Dhikr.entries.map { TasbihMode.Single(it) } +
        TasbihMode.Free

@Composable
fun TasbihPane(vm: TasbihViewModel, modifier: Modifier = Modifier) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val locale = currentLocale
    var confirmReset by rememberSaveable { mutableStateOf(false) }

    // Counting is often done without looking: keep the screen awake while the counter is open.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var pickMode by rememberSaveable { mutableStateOf(false) }
    var showOptions by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(bottom = 124.dp)) {
        PresetButton(modeLabel(ui.mode, ui.current?.dua?.title?.pick(currentLanguage)), Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { pickMode = true }
        DhikrCard(ui, Modifier.padding(horizontal = 20.dp))

        // The whole middle of the screen counts, not just the dial: counting is done by feel.
        BeadCounter(ui, vm, Modifier.weight(1f).fillMaxWidth())

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalIconButton(onClick = vm::undo, modifier = Modifier.size(48.dp).bouncy()) {
                Icon(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.tasbih_undo))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val today = if (ui.saved.todayDate == java.time.LocalDate.now()) ui.saved.todayCount else 0
                Text(stringResource(R.string.tasbih_today, today.grouped(locale)), style = StatStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.tasbih_total, ui.saved.total.grouped(locale)), style = StatStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalIconButton(onClick = { if (ui.progress.count > 0 || ui.progress.step > 0 || ui.progress.rounds > 0) confirmReset = true }, modifier = Modifier.size(48.dp).bouncy()) {
                Icon(Icons.Rounded.RestartAlt, stringResource(R.string.tasbih_reset))
            }
            if (ui.targetEditable || ui.hapticsAvailable) {
                androidx.compose.material3.IconButton(onClick = { showOptions = true }, modifier = Modifier.size(48.dp).bouncy()) {
                    Icon(androidx.compose.material.icons.Icons.Rounded.MoreVert, stringResource(R.string.tasbih_options))
                }
            }
        }
    }

    if (pickMode) ModeSheet(ui.mode, ui.current?.dua?.title?.pick(currentLanguage), onSelect = vm::select) { pickMode = false }
    if (showOptions) OptionsSheet(ui, vm::setTarget, vm::setHaptics) { showOptions = false }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.tasbih_reset_title)) },
            text = { Text(stringResource(R.string.tasbih_reset_body)) },
            confirmButton = { TextButton(modifier = Modifier.bouncy(), onClick = { vm.reset(); confirmReset = false }) { Text(stringResource(R.string.tasbih_reset)) } },
            dismissButton = { TextButton(modifier = Modifier.bouncy(), onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun modeLabel(m: TasbihMode, duaTitle: String?): String = when (m) {
    is TasbihMode.Routine -> m.routine.label()
    is TasbihMode.Single -> m.dhikr.chipLabel()
    is TasbihMode.Dua -> duaTitle ?: ""
    TasbihMode.Free -> stringResource(R.string.tasbih_free)
}

/** The current preset as one quiet pill; tapping it opens the full list. */
@Composable
private fun PresetButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.heightIn(min = 48.dp).bouncy(),
    ) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(androidx.compose.material.icons.Icons.Rounded.ExpandMore, stringResource(R.string.tasbih_choose), Modifier.size(20.dp))
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ModeSheet(mode: TasbihMode, duaTitle: String?, onSelect: (TasbihMode) -> Unit, onDismiss: () -> Unit) {
    val modes = if (mode is TasbihMode.Dua) listOf(mode) + ChipModes else ChipModes
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text(stringResource(R.string.tasbih_choose), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(modes, key = { it.key }) { m ->
                SheetRadio(modeLabel(m, duaTitle), m == mode) { onSelect(m); onDismiss() }
            }
        }
    }
}

/** Target and vibration: set once, rarely touched, so they live behind the overflow. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun OptionsSheet(ui: TasbihUi, onTarget: (Int?) -> Unit, onHaptics: (TasbihHapticsMode) -> Unit, onDismiss: () -> Unit) {
    val locale = currentLocale
    val target = ui.current?.target ?: 0
    val overridden = ui.saved.targetOverride != null
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (ui.targetEditable) {
                SheetHeader(stringResource(R.string.tasbih_target))
                SheetRadio(stringResource(R.string.tasbih_target_default), !overridden) { onTarget(null) }
                listOf(33, 99, 100).forEach { n -> SheetRadio(n.grouped(locale), overridden && target == n) { onTarget(n) } }
                SheetRadio(stringResource(R.string.tasbih_target_open), overridden && target == 0) { onTarget(0) }
            }
            if (ui.hapticsAvailable) {
                SheetHeader(stringResource(R.string.tasbih_haptics))
                TasbihHapticsMode.entries.forEach { m ->
                    SheetRadio(
                        stringResource(when (m) {
                            TasbihHapticsMode.EVERY_BEAD -> R.string.tasbih_haptics_every
                            TasbihHapticsMode.MILESTONES -> R.string.tasbih_haptics_milestones
                            TasbihHapticsMode.OFF -> R.string.tasbih_haptics_off
                        }),
                        m == ui.saved.haptics,
                    ) { onHaptics(m) }
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp))

@Composable
private fun SheetRadio(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(label) },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 8.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    )
}

/** What to say now: Arabic, transliteration and meaning, plus the routine's step dots. */
@Composable
private fun DhikrCard(ui: TasbihUi, modifier: Modifier = Modifier) {
    val step = ui.current
    val language = currentLanguage
    androidx.compose.material3.Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        val motion = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = Triple(ui.mode, ui.progress.step, step?.dua?.id),
            transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
            label = "dhikr",
        ) { _ ->
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val arabic = step?.dhikr?.arabic ?: step?.dua?.ar
                val translit = step?.dhikr?.transliteration() ?: step?.dua?.transliteration(language)
                val meaning = step?.dhikr?.meaning() ?: step?.dua?.meaning?.pick(language)
                if (arabic == null) {
                    Text(stringResource(R.string.tasbih_free_hint), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 12.dp))
                } else {
                    Text(
                        arabic,
                        style = DuaArabicStyle.copy(fontSize = if (arabic.length > 60) 20.sp else 28.sp, lineHeight = if (arabic.length > 60) 38.sp else 50.sp, color = MaterialTheme.colorScheme.onSurface),
                        maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    translit?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    meaning?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
                if (ui.steps.size > 1) StepDots(ui.steps.size, ui.progress.step, Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun StatStyle() = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")

@Composable
private fun StepDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.outlineVariant
    val label = stringResource(R.string.tasbih_step, (current + 1).grouped(currentLocale), count.grouped(currentLocale))
    Row(modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val w by animateFloatAsState(if (i == current) 22f else 8f, spring(), label = "dot")
            Canvas(Modifier.size(width = w.dp, height = 8.dp)) {
                drawRoundRect(if (i <= current) on else off, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            }
        }
    }
}

/**
 * The counter itself: one ring that fills toward the target, with the number in the middle.
 * The whole area around it is the button, so a thumb that drifts still counts. An open
 * target fills the ring once per 33.
 */
@Composable
private fun BeadCounter(ui: TasbihUi, vm: TasbihViewModel, modifier: Modifier = Modifier) {
    val locale = currentLocale
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Both animations are read in the draw phase (layer scale, Canvas), so a burst of taps
    // redraws the ring instead of recomposing the counter on every frame.
    val scale = animateFloatAsState(if (pressed) 0.965f else 1f, if (pressed) app.wakt.core.designsystem.motion.WaktMotion.press else spring(dampingRatio = 0.5f, stiffness = 700f), label = "press")
    val flash = remember { Animatable(0f) }
    LaunchedEffect(vm) {
        vm.pulses.collect { pulse ->
            flash.snapTo(if (pulse == TasbihPulse.DONE) 1f else 0.6f)
            flash.animateTo(0f, tween(if (pulse == TasbihPulse.DONE) 900 else 500))
        }
    }

    val target = ui.current?.target ?: 0
    val count = ui.progress.count
    val fraction = when {
        ui.finished -> 1f
        target > 0 -> (count.toFloat() / target).coerceIn(0f, 1f)
        else -> (count % 33) / 33f
    }
    val ring = animateFloatAsState(fraction, spring(dampingRatio = 0.8f, stiffness = 400f), label = "ring")

    val primary = MaterialTheme.colorScheme.primary
    val gold = WaktTheme.colors.gold
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val face = MaterialTheme.colorScheme.surfaceContainer

    val cd = if (target > 0) stringResource(R.string.cd_tasbih_counter, count.grouped(locale), target.grouped(locale))
    else stringResource(R.string.cd_tasbih_counter_open, count.grouped(locale))
    val doneLabel = stringResource(R.string.tasbih_done)

    BoxWithConstraints(
        modifier
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = stringResource(R.string.tasbih_tap_label), onClick = vm::tap)
            .semantics {
                contentDescription = cd
                if (ui.finished) stateDescription = doneLabel
            },
        contentAlignment = Alignment.Center,
    ) {
      val side = (min(maxWidth.value, maxHeight.value).dp - 16.dp).coerceAtMost(300.dp)
      if (side > 120.dp) Box(Modifier.size(side).graphicsLayer { scaleX = scale.value; scaleY = scale.value }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val r = size.minDimension / 2 - stroke / 2
            val c = Offset(size.width / 2, size.height / 2)
            drawCircle(face, r - stroke, c)
            if (flash.value > 0f) drawCircle(gold.copy(alpha = 0.28f * flash.value), r - stroke, c)
            val tl = Offset(c.x - r, c.y - r)
            drawArc(track, -90f, 360f, false, tl, Size(r * 2, r * 2), style = Stroke(stroke))
            if (ring.value > 0f) drawArc(if (ui.finished) gold else primary, -90f, 360f * ring.value, false, tl, Size(r * 2, r * 2), style = Stroke(stroke, cap = StrokeCap.Round))
        }
        // A fixed width inside the face: the number centres in it instead of sizing to its own
        // measured width, which comes out too narrow for Bangla digits in the bold display font.
        Column(Modifier.fillMaxWidth(0.62f), horizontalAlignment = Alignment.CenterHorizontally) {
            // One line that never wraps; it steps down in size as the number gets longer.
            val digits = count.toString().length
            val size = when {
                digits <= 2 -> 72.sp
                digits == 3 -> 64.sp
                digits == 4 -> 52.sp
                else -> 42.sp
            }
            // Digits roll up with each count.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                app.wakt.core.designsystem.motion.RollingText(
                    count.grouped(locale),
                    style = WaktTheme.numerals.countdown.copy(fontSize = size, lineHeight = size * 1.06f),
                    color = if (ui.finished) gold else MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                when {
                    ui.finished -> doneLabel
                    target > 0 -> stringResource(R.string.tasbih_of, target.grouped(locale))
                    else -> stringResource(R.string.tasbih_target_open)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (ui.progress.rounds > 0) {
                Text(stringResource(R.string.tasbih_round, ui.progress.rounds.grouped(locale)), style = WaktTheme.numerals.tooltip, color = gold, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
      }
}
