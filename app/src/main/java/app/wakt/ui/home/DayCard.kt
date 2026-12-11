package app.wakt.ui.home

import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Surface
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
import app.wakt.ui.components.girihLattice
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation

/**
 * The day on Today: what makes it special (or the sunnah of the day when nothing does), deeds
 * to tick for Hasanah, what tonight calls for, and the next big day.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    // Great days open expanded; ordinary days stay a single line under the wakt.
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(plan.date) { androidx.compose.runtime.mutableStateOf(main != null && tone != OccasionTone.SACRED) }

    Card(
        modifier = modifier,
        shape = HeroCardShape,
        border = if (main == null) rimBorder() else BorderStroke(if (festive) 2.dp else 1.dp, accent.copy(alpha = if (festive) 0.8f else 0.35f)),
        elevation = sheetElevation(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerHigh),
    ) {
        Box {
            if (festive || tone == OccasionTone.SACRED) Box(Modifier.matchParentSize().girihLattice(accent.copy(alpha = 0.08f)))
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                state.preview?.let { Text("Preview: $it · ${plan.date} · ${plan.hijri.day}/${plan.hijri.month}", style = WaktTheme.numerals.tooltip, color = scheme.error) }
                Header(plan, accent, expanded, onToggleExpanded = { expanded = !expanded })
                if (!expanded) {
                    // Collapsed: one quiet line with the deed count, so the wakt stays the hero.
                    val done = plan.deeds.count { it in state.done }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.day_deeds_count, done, plan.deeds.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.TextButton(modifier = Modifier.bouncy(), onClick = { expanded = true }) { Text(stringResource(R.string.day_expand)) }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = expanded,
                    enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)) + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMedium)) + androidx.compose.animation.fadeOut(),
                ) {
                  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(main?.let(::occasionBody) ?: plan.tip?.let(::tipBody) ?: R.string.day_tip_label), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        (main?.let(::occasionSource) ?: plan.tip?.let(::tipSource))?.let {
                            Text(stringResource(it), style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }

                    val others = plan.others
                    if (others.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.day_also), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                others.forEach { o ->
                                    Surface(shape = CircleShape, color = accent.copy(alpha = 0.12f)) {
                                        Text(stringResource(occasionName(o)), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (state.excused) Text(stringResource(R.string.day_card_excused), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

                    Deeds(state, plan, accent, onToggle, onOpen)

                    plan.tonight?.let { t -> Tonight(t.note, t.occasion, accent) }

                    plan.comingUp?.let { c ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Event, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            val whenText = if (c.inDays == 1) stringResource(R.string.day_tomorrow) else stringResource(R.string.day_in_days, c.inDays)
                            Text(
                                stringResource(R.string.day_coming, stringResource(occasionName(c.occasion)), whenText),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                  }
                }
            }
        }
    }
}

@Composable
private fun Header(plan: DayPlan, accent: Color, expanded: Boolean, onToggleExpanded: () -> Unit) {
    val main = plan.main
    val rotation by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 400f), label = "chevron")
    Row(
        Modifier.clickable(onClick = onToggleExpanded),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Badge(plan, accent)
        Column(Modifier.weight(1f)) {
            // The Arabic name rides on the small label line, so the title keeps the full width.
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = if (main == null) stringResource(R.string.day_tip_label)
                else stringResource(R.string.day_today_label, L10n.date("EEEE", plan.date))
                Text(label, style = MaterialTheme.typography.labelMedium, color = accent, modifier = Modifier.weight(1f))
                main?.arabic?.let { Text(it, style = app.wakt.core.designsystem.theme.ArabicLabelStyle, color = accent.copy(alpha = 0.85f), maxLines = 1) }
            }
            Text(
                stringResource(main?.let(::occasionName) ?: plan.tip?.let(::tipTitle) ?: R.string.day_tip_label),
                style = if (main != null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
            )
        }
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

@Composable
private fun Deeds(state: DayCardState, plan: DayPlan, accent: Color, onToggle: (DayDeed) -> Unit, onOpen: (FridayLink) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.day_deeds_count, plan.deeds.count { it in state.done }, plan.deeds.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        plan.deeds.forEach { deed ->
            DeedRow(deed, done = deed in state.done, xp = state.nextXp[deed] ?: 0, accent = accent, onToggle = { onToggle(deed) }, onOpen = deed.link?.let { l -> { onOpen(FridayLink.of(l)) } })
        }
    }
}

/** The whole row ticks the deed (and logs its Hasanah); the arrow, when there is one, opens it. */
@Composable
private fun DeedRow(deed: DayDeed, done: Boolean, xp: Int, accent: Color, onToggle: () -> Unit, onOpen: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(dayDeedLabel(deed))
    val bg by animateColorAsState(if (done) accent.copy(alpha = 0.16f) else scheme.surfaceContainer, label = "deed-bg")
    val state = stringResource(if (done) R.string.cd_day_deed_done else R.string.cd_day_deed_open, label)
    Surface(shape = MaterialTheme.shapes.large, color = bg) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() })
                .semantics { contentDescription = state }
                .padding(start = 12.dp, end = if (onOpen != null) 0.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                null,
                tint = if (done) accent else scheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (!done && xp > 0) Text(stringResource(R.string.plus_n, xp), style = WaktTheme.numerals.xpDelta, color = WaktTheme.colors.gold)
            if (onOpen != null) IconButton(modifier = Modifier.bouncy(), onClick = onOpen) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.day_open), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Tonight(note: TonightNote, occasion: Occasion?, accent: Color) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = scheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.NightsStay, null, tint = accent, modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.day_tonight), style = MaterialTheme.typography.labelMedium, color = accent)
                val text = if (note == TonightNote.FAST_AHEAD && occasion != null) stringResource(R.string.tonight_fast_ahead, stringResource(occasionName(occasion)))
                else stringResource(tonightText(note))
                Text(text, style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(tonightSource(note)), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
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
