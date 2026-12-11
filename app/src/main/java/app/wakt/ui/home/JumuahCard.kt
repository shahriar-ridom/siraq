package app.wakt.ui.home

import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.core.designsystem.theme.HeroCardShape
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.repository.JumuahState
import app.wakt.domain.friday.Friday
import app.wakt.domain.friday.FridayPhase
import app.wakt.domain.friday.FridaySunnah
import app.wakt.reminders.FridayLink
import app.wakt.ui.components.MihrabArchShape
import app.wakt.ui.components.girihLattice
import app.wakt.ui.components.sheetElevation
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Friday on Today, from Thursday's Maghrib to Friday's Maghrib. The guidance follows the phase,
 * the day track shows where the khutbah and the last hour fall, and the chips tick off the sunnahs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JumuahCard(
    state: JumuahState,
    onToggle: (FridaySunnah) -> Unit,
    onPrayed: () -> Unit,
    onOpen: (FridayLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val friday = state.friday ?: return
    val gold = WaktTheme.colors.gold
    val scheme = MaterialTheme.colorScheme
    // The two moments that matter most get a firmer gold edge.
    val emphasis = state.phase == FridayPhase.LAST_HOUR || (state.phase == FridayPhase.PREPARE && state.attend && !state.excused)
    val copy = copyFor(state, friday)

    Card(
        modifier = modifier,
        shape = HeroCardShape,
        border = BorderStroke(if (emphasis) 2.dp else 1.dp, gold.copy(alpha = if (emphasis) 0.8f else 0.35f)),
        elevation = sheetElevation(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerHigh),
    ) {
        Box {
            Box(Modifier.matchParentSize().girihLattice(gold.copy(alpha = 0.08f)))
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Header(state.phase, gold)

                AnimatedContent(copy, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "friday-copy") { c ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(c.title), style = MaterialTheme.typography.headlineSmall)
                        Text(c.body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        c.source?.let { Text(stringResource(it), style = MaterialTheme.typography.labelSmall, color = gold) }
                    }
                }

                if (state.phase != FridayPhase.EVE) DayTrack(friday, state.now, state.phase, gold)

                Checklist(state, onToggle)

                Actions(state, onPrayed, onOpen)
            }
        }
    }
}

@Composable
private fun Header(phase: FridayPhase, gold: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(width = 34.dp, height = 40.dp).clip(MihrabArchShape).background(gold),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Mosque, null, tint = Color.Black.copy(alpha = 0.75f), modifier = Modifier.padding(top = 8.dp).size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.fri_card_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(phaseLabel(phase)), style = MaterialTheme.typography.labelMedium, color = gold)
        }
        Text("الجمعة", style = MaterialTheme.typography.titleLarge, color = gold.copy(alpha = 0.85f))
    }
}

/**
 * Fajr to Maghrib as a line. The part already lived is filled, the khutbah is a small star, Asr a
 * tick, and the last hour a gold band: the one place the eye should land.
 */
@Composable
private fun DayTrack(friday: Friday, now: Instant, phase: FridayPhase, gold: Color) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant)
    val strong = label.copy(color = scheme.onSurface)
    val fajr = stringResource(R.string.fri_track_fajr)
    val khutbah = stringResource(R.string.fri_track_khutbah)
    val asr = stringResource(R.string.fri_track_asr)
    val maghrib = stringResource(R.string.fri_track_maghrib)
    val description = stringResource(R.string.cd_fri_track, friday.khutbah.localTime(), friday.lastHour.localTime())
    val nowF = friday.fraction(now)
    val khutbahF = friday.fraction(friday.khutbah)
    val asrF = friday.fraction(friday.asr)
    val lastF = friday.fraction(friday.lastHour)

    Canvas(Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = description }) {
        val w = size.width
        val cy = 24.dp.toPx()
        val h = 6.dp.toPx()
        val r = CornerRadius(h / 2)
        fun x(f: Float) = f * w

        // Above the line: Asr. Below: Fajr, the khutbah and Maghrib, each with its time.
        drawLabel(measurer, asr, x(asrF), 0f, label, center = true)
        drawRoundRect(scheme.onSurfaceVariant.copy(alpha = 0.18f), Offset(0f, cy - h / 2), Size(w, h), r)
        drawRoundRect(scheme.primary.copy(alpha = 0.75f), Offset(0f, cy - h / 2), Size(x(nowF), h), r)

        val bandGlow = phase == FridayPhase.LAST_HOUR
        if (bandGlow) drawRoundRect(gold.copy(alpha = 0.25f), Offset(x(lastF), cy - h * 1.6f), Size(w - x(lastF), h * 3.2f), CornerRadius(h * 1.6f))
        drawRoundRect(gold, Offset(x(lastF), cy - h / 2), Size(w - x(lastF), h), r)

        drawLine(scheme.onSurfaceVariant.copy(alpha = 0.7f), Offset(x(asrF), cy - h * 1.4f), Offset(x(asrF), cy + h * 1.4f), 1.5.dp.toPx())
        drawStar(Offset(x(khutbahF), cy), 9.dp.toPx(), gold, scheme.surfaceContainerHigh)

        if (phase >= FridayPhase.MORNING) {
            drawCircle(scheme.primary.copy(alpha = 0.25f), 11.dp.toPx(), Offset(x(nowF), cy))
            drawCircle(scheme.primary, 6.dp.toPx(), Offset(x(nowF), cy))
        }

        // Ends get names only (the pills carry their times); the khutbah label is kept clear of both.
        val below = cy + 14.dp.toPx()
        val gap = 8.dp.toPx()
        val left = drawLabel(measurer, fajr, 0f, below, label)
        val right = drawLabel(measurer, maghrib, w, below, label, end = true)
        drawLabel(measurer, "$khutbah ${friday.khutbah.localTime()}", x(khutbahF), below, strong, center = true, within = (left.second + gap)..(right.first - gap))
    }
}

private fun DrawScope.drawLabel(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    style: TextStyle,
    center: Boolean = false,
    end: Boolean = false,
    within: ClosedFloatingPointRange<Float> = 0f..size.width,
): Pair<Float, Float> {
    val m = measurer.measure(text, style)
    val left = when {
        end -> x - m.size.width
        center -> x - m.size.width / 2f
        else -> x
    }.coerceIn(within.start, (within.endInclusive - m.size.width).coerceAtLeast(within.start))
    drawText(m, topLeft = Offset(left, y))
    return left to left + m.size.width
}

/** Eight-pointed star with a ring of the card colour around it, so it reads over the line. */
private fun DrawScope.drawStar(c: Offset, r: Float, color: Color, ring: Color) {
    fun path(outer: Float) = androidx.compose.ui.graphics.Path().apply {
        for (i in 0 until 16) {
            val rr = if (i % 2 == 0) outer else outer * 0.76f
            val a = -PI / 2 + i * PI / 8
            val p = Offset(c.x + rr * cos(a).toFloat(), c.y + rr * sin(a).toFloat())
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(path(r * 1.3f), ring)
    drawPath(path(r), Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f), color), c, r))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Checklist(state: JumuahState, onToggle: (FridaySunnah) -> Unit) {
    val items = state.checklist
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.fri_sunnah_count, items.count { it in state.done }, items.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { s ->
                val done = s in state.done
                FilterChip(modifier = Modifier.bouncy(), 
                    selected = done,
                    onClick = { onToggle(s) },
                    label = { Text(stringResource(sunnahLabel(s))) },
                    leadingIcon = if (done) ({ Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                )
            }
        }
    }
}

@Composable
private fun Actions(state: JumuahState, onPrayed: () -> Unit, onOpen: (FridayLink) -> Unit) {
    val prayerDay = state.attend && !state.excused
    val (primary, secondary) = when (state.phase) {
        FridayPhase.EVE -> FridayAction.SALAWAT to FridayAction.KAHF
        FridayPhase.MORNING, FridayPhase.PREPARE -> FridayAction.KAHF to FridayAction.SALAWAT
        FridayPhase.KHUTBAH -> if (prayerDay) return else FridayAction.SALAWAT to FridayAction.KAHF
        FridayPhase.AFTER -> if (prayerDay && !state.prayed) FridayAction.PRAYED to FridayAction.SALAWAT else FridayAction.SALAWAT to FridayAction.KAHF
        FridayPhase.LAST_HOUR -> FridayAction.DUAS to FridayAction.SALAWAT
        FridayPhase.CALM -> return
    }
    fun run(a: FridayAction) = when (a) {
        FridayAction.PRAYED -> onPrayed()
        FridayAction.KAHF -> onOpen(FridayLink.KAHF)
        FridayAction.SALAWAT -> onOpen(FridayLink.SALAWAT)
        FridayAction.DUAS -> onOpen(FridayLink.DUAS)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(modifier = Modifier.bouncy(), onClick = { run(primary) }) { Text(stringResource(primary.label)) }
        OutlinedButton(modifier = Modifier.bouncy(), onClick = { run(secondary) }) { Text(stringResource(secondary.label)) }
    }
}

private enum class FridayAction(val label: Int) {
    PRAYED(R.string.fri_action_prayed),
    KAHF(R.string.fri_action_kahf),
    SALAWAT(R.string.fri_action_salawat),
    DUAS(R.string.fri_action_duas),
}

private data class FridayCopy(val title: Int, val body: String, val source: Int?)

@Composable
private fun copyFor(state: JumuahState, friday: Friday): FridayCopy {
    val khutbah = friday.khutbah.localTime()
    val prayerDay = state.attend && !state.excused
    return when (state.phase) {
        FridayPhase.EVE -> FridayCopy(R.string.fri_eve_title, stringResource(R.string.fri_eve_body), R.string.fri_eve_src)
        FridayPhase.MORNING ->
            if (prayerDay) FridayCopy(R.string.fri_morning_title, stringResource(R.string.fri_morning_body, khutbah), R.string.fri_morning_src)
            else FridayCopy(R.string.fri_morning_title, stringResource(R.string.fri_morning_home_body), R.string.fri_morning_home_src)
        FridayPhase.PREPARE, FridayPhase.KHUTBAH, FridayPhase.AFTER -> when {
            state.excused -> FridayCopy(R.string.fri_excused_title, stringResource(R.string.fri_excused_body), null)
            !state.attend -> FridayCopy(R.string.fri_home_title, stringResource(R.string.fri_home_body), null)
            state.phase == FridayPhase.PREPARE -> FridayCopy(R.string.fri_prepare_title, stringResource(R.string.fri_prepare_body, khutbah), R.string.fri_prepare_src)
            state.phase == FridayPhase.KHUTBAH -> FridayCopy(R.string.fri_khutbah_title, stringResource(R.string.fri_khutbah_body), R.string.fri_khutbah_src)
            state.prayed -> FridayCopy(R.string.fri_after_done_title, stringResource(R.string.fri_after_done_body), R.string.fri_after_src)
            else -> FridayCopy(R.string.fri_after_title, stringResource(R.string.fri_after_body), R.string.fri_after_src)
        }
        FridayPhase.LAST_HOUR -> FridayCopy(R.string.fri_last_title, stringResource(R.string.fri_last_body, friday.maghrib.localTime()), R.string.fri_last_src)
        FridayPhase.CALM -> FridayCopy(R.string.fri_card_title, "", null)
    }
}

private fun phaseLabel(phase: FridayPhase): Int = when (phase) {
    FridayPhase.EVE -> R.string.fri_phase_eve
    FridayPhase.MORNING -> R.string.fri_phase_morning
    FridayPhase.PREPARE -> R.string.fri_phase_prepare
    FridayPhase.KHUTBAH -> R.string.fri_phase_khutbah
    FridayPhase.AFTER -> R.string.fri_phase_after
    FridayPhase.LAST_HOUR -> R.string.fri_phase_last
    FridayPhase.CALM -> R.string.fri_card_title
}

private fun sunnahLabel(s: FridaySunnah): Int = when (s) {
    FridaySunnah.GHUSL -> R.string.fri_sunnah_ghusl
    FridaySunnah.KAHF -> R.string.fri_sunnah_kahf
    FridaySunnah.EARLY -> R.string.fri_sunnah_early
    FridaySunnah.SALAWAT -> R.string.fri_sunnah_salawat
    FridaySunnah.DUA -> R.string.fri_sunnah_dua
}
