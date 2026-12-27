package app.wakt.ui.home

import app.wakt.core.designsystem.theme.Space
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.AnimatedVisibility
import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.core.designsystem.theme.HeroCardShape
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.core.i18n.L10n
import app.wakt.domain.day.DayDeed
import app.wakt.domain.day.DayPlan
import app.wakt.domain.day.Occasion
import app.wakt.domain.day.OccasionTone
import app.wakt.domain.day.TonightNote
import app.wakt.reminders.FridayLink
import app.wakt.ui.components.EightPointStarShape
import app.wakt.ui.components.MoonPhase
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation

/**
 * The day on Today: what makes it special (or the sunnah of the day when nothing does) and deeds
 * to tick for Hasanah. Its other occasions, tonight and the next big day wait behind one line.
 */
@Composable
fun DayCard(
    state: DayCardState,
    onToggle: (DayDeed) -> Unit,
    onOpen: (FridayLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = state.plan ?: return
    val main = plan.main
    val scheme = MaterialTheme.colorScheme
    val tone = main?.tone
    val gold = WaktTheme.colors.gold
    // Gold is kept for the great days; ordinary days and weekdays wear the teal.
    val accent = if (tone == OccasionTone.FESTIVE || tone == OccasionTone.SACRED || tone == OccasionTone.LUNAR) gold else scheme.primary
    val festive = tone == OccasionTone.FESTIVE
    // The two Eids open by themselves; every other day is one row until it's tapped.
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(plan.date) { androidx.compose.runtime.mutableStateOf(festive) }

    var more by androidx.compose.runtime.saveable.rememberSaveable(plan.date) { androidx.compose.runtime.mutableStateOf(false) }

    Card(
        modifier = modifier,
        shape = HeroCardShape,
        border = if (festive) BorderStroke(2.dp, accent.copy(alpha = 0.8f)) else rimBorder(),
        elevation = sheetElevation(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
    ) {
        Box {
            Column {
                state.preview?.let { Text("Preview: $it · ${plan.date} · ${plan.hijri.day}/${plan.hijri.month}", style = WaktTheme.numerals.tooltip, color = scheme.error, modifier = Modifier.padding(start = 20.dp, top = 12.dp)) }
                Header(plan, accent, plan.deeds.count { it in state.done }, expanded, onToggleExpanded = { expanded = !expanded })
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(),
                ) {
                    Column(Modifier.padding(bottom = Space.s)) {
                        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(main?.let(::occasionBody) ?: plan.tip?.let(::tipBody) ?: R.string.day_tip_label), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                            (main?.let(::occasionSource) ?: plan.tip?.let(::tipSource))?.let {
                                Text(stringResource(it), style = MaterialTheme.typography.labelMedium, color = accent)
                            }
                            if (state.excused) Text(stringResource(R.string.day_card_excused), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(Space.s))
                        plan.deeds.forEach { deed ->
                            // The card is already named after the day's sunnah, so its own row only asks whether it's done.
                            DeedRow(
                                label = stringResource(if (deed == plan.tip) R.string.day_did_it else dayDeedLabel(deed)), name = stringResource(dayDeedLabel(deed)),
                                done = deed in state.done, xp = state.nextXp[deed] ?: 0, accent = accent,
                                onToggle = { onToggle(deed) }, onOpen = deed.link?.let { l -> { onOpen(FridayLink.of(l)) } },
                            )
                        }
                        if (plan.others.isNotEmpty() || plan.tonight != null || plan.comingUp != null) MoreRow(plan) { more = true }
                    }
                }
            }
        }
    }
    if (more) DaySheet(plan, accent) { more = false }
}

/** The whole row opens the card. Closed, it says what the day is and how many of its deeds are done. */
@Composable
private fun Header(plan: DayPlan, accent: Color, done: Int, expanded: Boolean, onToggleExpanded: () -> Unit) {
    val main = plan.main
    val rotation by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 400f), label = "chevron")
    Row(
        Modifier.clickable(onClick = onToggleExpanded).heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Badge(plan, accent)
        Column(Modifier.weight(1f)) {
            Text(stringResource(main?.let(::occasionName) ?: plan.tip?.let(::tipTitle) ?: R.string.day_tip_label), style = MaterialTheme.typography.titleMedium)
            val label = if (main == null) stringResource(R.string.day_tip_label) else stringResource(R.string.day_today_label, L10n.date("EEEE", plan.date))
            val count = if (expanded || plan.deeds.isEmpty()) "" else " · " + stringResource(R.string.day_deeds_count, done, plan.deeds.size)
            Text(label + count, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expanded) main?.arabic?.let { Text(it, style = app.wakt.core.designsystem.theme.ArabicLabelStyle, color = accent, maxLines = 1) }
        Icon(
            Icons.Rounded.ExpandMore,
            contentDescription = stringResource(if (expanded) R.string.day_collapse else R.string.day_expand),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { rotationZ = rotation },
        )
    }
}

/** Eids get the star; lunar days the night's moon; weekdays and ordinary days a quiet leaf. */
@Composable
private fun Badge(plan: DayPlan, accent: Color) {
    val tone = plan.main?.tone
    val box = Modifier.size(40.dp)
    when (tone) {
        OccasionTone.FESTIVE -> Box(box.clip(EightPointStarShape).background(accent))
        OccasionTone.SACRED, OccasionTone.LUNAR -> Box(box.clip(CircleShape).background(accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            MoonPhase(plan.hijri.day, accent, size = 24.dp)
        }
        else -> Box(box.clip(CircleShape).background(accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Spa, null, tint = accent, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * One deed. The row ticks it (and logs its Hasanah); the arrow, when there is one, opens it. What
 * it earns sits under the name, so long names and large text have the whole width to wrap in.
 */
@Composable
private fun DeedRow(label: String, name: String, done: Boolean, xp: Int, accent: Color, onToggle: () -> Unit, onOpen: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val description = stringResource(if (done) R.string.cd_day_deed_done else R.string.cd_day_deed_open, name)
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = description }
            .heightIn(min = 56.dp)
            .padding(start = 20.dp, end = Space.s, top = Space.s, bottom = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
            tint = if (done) accent else scheme.outline, modifier = Modifier.size(26.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (!done && xp > 0) Text(stringResource(R.string.xp_amount, xp), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        if (onOpen != null) IconButton(modifier = Modifier.bouncy(), onClick = onOpen) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.day_open_deed, name), tint = scheme.primary)
        }
    }
}

/** One quiet line for everything else the day holds; tapping it tells the rest. */
@Composable
private fun MoreRow(plan: DayPlan, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tonight = plan.tonight
    val coming = plan.comingUp
    val text = when {
        tonight != null -> tonightShort(tonight)
        coming != null -> stringResource(R.string.day_coming, stringResource(occasionName(coming.occasion)), inDays(coming.inDays))
        else -> stringResource(R.string.day_more)
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = Space.xs), color = scheme.outlineVariant.copy(alpha = 0.6f))
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(start = 20.dp, end = 20.dp, top = Space.s, bottom = Space.s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(if (tonight != null) Icons.Rounded.NightsStay else Icons.Rounded.Event, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp).padding(1.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = scheme.onSurfaceVariant)
    }
}

/** Everything the day holds: its other occasions, what tonight calls for, and the next big day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaySheet(plan: DayPlan, accent: Color, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = scheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Space.xl, end = Space.xl, bottom = Space.xxl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            Text(stringResource(R.string.day_more), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            plan.others.forEach { o -> DaySection(stringResource(R.string.day_also), stringResource(occasionName(o)), stringResource(occasionBody(o)), stringResource(occasionSource(o)), accent) }
            plan.tonight?.let { t ->
                val occasion = t.occasion
                val text = if (t.note == TonightNote.FAST_AHEAD && occasion != null) stringResource(R.string.tonight_fast_ahead, stringResource(occasionName(occasion))) else stringResource(tonightText(t.note))
                DaySection(stringResource(R.string.day_tonight), null, text, stringResource(tonightSource(t.note)), accent)
            }
            plan.comingUp?.let { c -> DaySection(stringResource(R.string.day_next), stringResource(occasionName(c.occasion)), inDays(c.inDays), null, accent) }
        }
    }
}

@Composable
private fun DaySection(label: String, title: String?, body: String, source: String?, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = accent)
        title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        source?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun inDays(n: Int): String = if (n == 1) stringResource(R.string.day_tomorrow) else stringResource(R.string.day_in_days, n)

@Composable
private fun tonightShort(t: app.wakt.domain.day.Tonight): String = when (t.note) {
    TonightNote.EID_FITR_EVE, TonightNote.EID_ADHA_EVE -> stringResource(R.string.tonight_short_eid, stringResource(occasionName(t.occasion ?: Occasion.EID_FITR)))
    TonightNote.QADR_NIGHT -> stringResource(R.string.tonight_short_qadr)
    TonightNote.RAMADAN_NIGHT -> stringResource(R.string.tonight_short_ramadan)
    TonightNote.FAST_AHEAD -> stringResource(R.string.tonight_short_fast, stringResource(occasionName(t.occasion ?: Occasion.MONDAY)))
}

fun occasionName(o: Occasion): Int = when (o) {
    Occasion.EID_FITR -> R.string.occ_eid_fitr
    Occasion.EID_ADHA -> R.string.occ_eid_adha
    Occasion.ARAFAH -> R.string.occ_arafah
    Occasion.TASHRIQ -> R.string.occ_tashriq
    Occasion.RAMADAN_LAST_TEN -> R.string.occ_ramadan_last_ten
    Occasion.RAMADAN -> R.string.occ_ramadan
    Occasion.DHUL_HIJJAH_TEN -> R.string.occ_dhul_hijjah_ten
    Occasion.ASHURA -> R.string.occ_ashura
    Occasion.TASUA -> R.string.occ_tasua
    Occasion.WHITE_DAYS -> R.string.occ_white_days
    Occasion.SHAWWAL -> R.string.occ_shawwal
    Occasion.MUHARRAM -> R.string.occ_muharram
    Occasion.SHABAN -> R.string.occ_shaban
    Occasion.SACRED_MONTH -> R.string.occ_sacred_month
    Occasion.MONDAY -> R.string.occ_monday
    Occasion.THURSDAY -> R.string.occ_thursday
    Occasion.FRIDAY -> R.string.occ_friday
}

private fun occasionBody(o: Occasion): Int = when (o) {
    Occasion.EID_FITR -> R.string.occ_eid_fitr_body
    Occasion.EID_ADHA -> R.string.occ_eid_adha_body
    Occasion.ARAFAH -> R.string.occ_arafah_body
    Occasion.TASHRIQ -> R.string.occ_tashriq_body
    Occasion.RAMADAN_LAST_TEN -> R.string.occ_ramadan_last_ten_body
    Occasion.RAMADAN -> R.string.occ_ramadan_body
    Occasion.DHUL_HIJJAH_TEN -> R.string.occ_dhul_hijjah_ten_body
    Occasion.ASHURA -> R.string.occ_ashura_body
    Occasion.TASUA -> R.string.occ_tasua_body
    Occasion.WHITE_DAYS -> R.string.occ_white_days_body
    Occasion.SHAWWAL -> R.string.occ_shawwal_body
    Occasion.MUHARRAM -> R.string.occ_muharram_body
    Occasion.SHABAN -> R.string.occ_shaban_body
    Occasion.SACRED_MONTH -> R.string.occ_sacred_month_body
    Occasion.MONDAY -> R.string.occ_monday_body
    Occasion.THURSDAY -> R.string.occ_thursday_body
    Occasion.FRIDAY -> R.string.occ_friday_body
}

private fun occasionSource(o: Occasion): Int = when (o) {
    Occasion.EID_FITR -> R.string.occ_eid_fitr_src
    Occasion.EID_ADHA -> R.string.occ_eid_adha_src
    Occasion.ARAFAH -> R.string.occ_arafah_src
    Occasion.TASHRIQ -> R.string.occ_tashriq_src
    Occasion.RAMADAN_LAST_TEN -> R.string.occ_ramadan_last_ten_src
    Occasion.RAMADAN -> R.string.occ_ramadan_src
    Occasion.DHUL_HIJJAH_TEN -> R.string.occ_dhul_hijjah_ten_src
    Occasion.ASHURA -> R.string.occ_ashura_src
    Occasion.TASUA -> R.string.occ_tasua_src
    Occasion.WHITE_DAYS -> R.string.occ_white_days_src
    Occasion.SHAWWAL -> R.string.occ_shawwal_src
    Occasion.MUHARRAM -> R.string.occ_muharram_src
    Occasion.SHABAN -> R.string.occ_shaban_src
    Occasion.SACRED_MONTH -> R.string.occ_sacred_month_src
    Occasion.MONDAY -> R.string.occ_monday_src
    Occasion.THURSDAY -> R.string.occ_thursday_src
    Occasion.FRIDAY -> R.string.occ_friday_src
}

/** Short name of a day deed; also names DAY_DEED rows in the Deeds log. */
fun dayDeedLabel(d: DayDeed): Int = when (d) {
    DayDeed.FAST -> R.string.dd_fast
    DayDeed.RAMADAN_FAST -> R.string.dd_ramadan_fast
    DayDeed.TARAWEEH -> R.string.dd_taraweeh
    DayDeed.QIYAM -> R.string.dd_qiyam
    DayDeed.QURAN -> R.string.dd_quran
    DayDeed.SADAQAH -> R.string.dd_sadaqah
    DayDeed.ADHKAR -> R.string.dd_adhkar
    DayDeed.TAKBIR -> R.string.dd_takbir
    DayDeed.QURBANI -> R.string.dd_qurbani
    DayDeed.EID_PRAYER -> R.string.dd_eid_prayer
    DayDeed.ZAKAT_FITR -> R.string.dd_zakat_fitr
    DayDeed.DATES_BEFORE_EID -> R.string.dd_dates_before_eid
    DayDeed.DUA_ARAFAH -> R.string.dd_dua_arafah
    DayDeed.QADR_DUA -> R.string.dd_qadr_dua
    DayDeed.KAHF -> R.string.dd_kahf
    DayDeed.SALAWAT -> R.string.dd_salawat
    DayDeed.ISTIGHFAR -> R.string.dd_istighfar
    DayDeed.SUBHANALLAH -> R.string.dd_subhanallah
    DayDeed.MULK -> R.string.dd_mulk
    DayDeed.DUHA -> R.string.dd_duha
    DayDeed.RAWATIB -> R.string.dd_rawatib
    DayDeed.AYATUL_KURSI -> R.string.dd_ayatul_kursi
    DayDeed.SMILE -> R.string.dd_smile
    DayDeed.VISIT_SICK -> R.string.dd_visit_sick
}

/** Tips exist for the rotation's deeds only; anything else falls back to its label. */
private fun tipTitle(d: DayDeed): Int = when (d) {
    DayDeed.DUHA -> R.string.tip_duha
    DayDeed.AYATUL_KURSI -> R.string.tip_ayatul_kursi
    DayDeed.SUBHANALLAH -> R.string.tip_subhanallah
    DayDeed.RAWATIB -> R.string.tip_rawatib
    DayDeed.SMILE -> R.string.tip_smile
    DayDeed.ISTIGHFAR -> R.string.tip_istighfar
    DayDeed.MULK -> R.string.tip_mulk
    DayDeed.SALAWAT -> R.string.tip_salawat
    DayDeed.SADAQAH -> R.string.tip_sadaqah
    DayDeed.VISIT_SICK -> R.string.tip_visit_sick
    DayDeed.ADHKAR -> R.string.tip_adhkar
    else -> dayDeedLabel(d)
}

private fun tipBody(d: DayDeed): Int? = when (d) {
    DayDeed.DUHA -> R.string.tip_duha_body
    DayDeed.AYATUL_KURSI -> R.string.tip_ayatul_kursi_body
    DayDeed.SUBHANALLAH -> R.string.tip_subhanallah_body
    DayDeed.RAWATIB -> R.string.tip_rawatib_body
    DayDeed.SMILE -> R.string.tip_smile_body
    DayDeed.ISTIGHFAR -> R.string.tip_istighfar_body
    DayDeed.MULK -> R.string.tip_mulk_body
    DayDeed.SALAWAT -> R.string.tip_salawat_body
    DayDeed.SADAQAH -> R.string.tip_sadaqah_body
    DayDeed.VISIT_SICK -> R.string.tip_visit_sick_body
    DayDeed.ADHKAR -> R.string.tip_adhkar_body
    else -> null
}

private fun tipSource(d: DayDeed): Int? = when (d) {
    DayDeed.DUHA -> R.string.tip_duha_src
    DayDeed.AYATUL_KURSI -> R.string.tip_ayatul_kursi_src
    DayDeed.SUBHANALLAH -> R.string.tip_subhanallah_src
    DayDeed.RAWATIB -> R.string.tip_rawatib_src
    DayDeed.SMILE -> R.string.tip_smile_src
    DayDeed.ISTIGHFAR -> R.string.tip_istighfar_src
    DayDeed.MULK -> R.string.tip_mulk_src
    DayDeed.SALAWAT -> R.string.tip_salawat_src
    DayDeed.SADAQAH -> R.string.tip_sadaqah_src
    DayDeed.VISIT_SICK -> R.string.tip_visit_sick_src
    DayDeed.ADHKAR -> R.string.tip_adhkar_src
    else -> null
}

private fun tonightText(n: TonightNote): Int = when (n) {
    TonightNote.EID_FITR_EVE -> R.string.tonight_eid_fitr_eve
    TonightNote.EID_ADHA_EVE -> R.string.tonight_eid_adha_eve
    TonightNote.QADR_NIGHT -> R.string.tonight_qadr_night
    TonightNote.RAMADAN_NIGHT -> R.string.tonight_ramadan_night
    TonightNote.FAST_AHEAD -> R.string.tonight_fast_ahead
}

private fun tonightSource(n: TonightNote): Int = when (n) {
    TonightNote.EID_FITR_EVE -> R.string.tonight_eid_fitr_eve_src
    TonightNote.EID_ADHA_EVE -> R.string.tonight_eid_adha_eve_src
    TonightNote.QADR_NIGHT -> R.string.tonight_qadr_night_src
    TonightNote.RAMADAN_NIGHT -> R.string.tonight_ramadan_night_src
    TonightNote.FAST_AHEAD -> R.string.tonight_fast_ahead_src
}
