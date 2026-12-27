package app.wakt.ui.settings

import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.TimePicker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItem
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.ui.res.stringResource
import app.wakt.R
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import app.wakt.ui.components.RankCrest
import app.wakt.ui.components.isPrestige
import app.wakt.ui.components.meaning
import app.wakt.ui.components.displayName as tierName
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.BuildConfig
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.reminders.displayName
import app.wakt.ui.home.localTime

@Composable
fun SettingsScreen(onBack: () -> Unit, onReplayTour: () -> Unit = {}, vm: SettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) { vm.onResume(); onPauseOrDispose { } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.onResume()
        if (it[Manifest.permission.ACCESS_COARSE_LOCATION] == true) vm.useDeviceLocation()
    }
    val prefs = state.prefs
    val p = state.permissions

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var sheet by rememberSaveable { mutableStateOf<SettingsSheet?>(null) }
    LaunchedEffect(Unit) { vm.loadSources() }
    var timeTarget by rememberSaveable { mutableStateOf<TimeTarget?>(null) }
    val needsNotifications = !p.notifications && Build.VERSION.SDK_INT >= 33
    val needsExact = !p.exactAlarms && Build.VERSION.SDK_INT >= 31

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(modifier = Modifier.bouncy(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) } },
                scrollBehavior = scroll,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Permissions only take space when something is missing.
            if (needsNotifications || needsExact) {
                Group(
                    stringResource(R.string.permissions_title),
                    if (needsNotifications) ({
                        NavRow(stringResource(R.string.perm_notifications), stringResource(R.string.off), warn = true, action = stringResource(R.string.permissions_fix)) {
                            launcher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                        }
                    }) else null,
                    if (needsExact) ({
                        NavRow(stringResource(R.string.perm_exact), stringResource(R.string.off), warn = true, action = stringResource(R.string.permissions_fix)) {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                        }
                    }) else null,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.account_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp),
                )
                app.wakt.ui.components.AccountCard()
            }

            Group(
                stringResource(R.string.prayer_times),
                {
                    NavRow(
                        stringResource(R.string.location),
                        prefs.locationLabel ?: prefs.location?.let { "%.3f, %.3f".format(it.latitude, it.longitude) } ?: stringResource(R.string.not_set),
                        action = stringResource(R.string.settings_update),
                    ) {
                        if (p.location) vm.useDeviceLocation() else launcher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                },
                { NavRow(stringResource(R.string.calc_method), stringResource(methodFull(prefs.calculationMethod))) { sheet = SettingsSheet.METHOD } },
                { NavRow(stringResource(R.string.prayer_asr), stringResource(madhabLabel(prefs.asrMadhab))) { sheet = SettingsSheet.ASR } },
                {
                    NavRow(
                        stringResource(R.string.hijri_adjust),
                        app.wakt.core.i18n.L10n.hijriDate(java.time.LocalDate.now(), prefs.hijriOffset) + " · " + hijriShiftLabel(prefs.hijriOffset),
                    ) { sheet = SettingsSheet.HIJRI }
                },
            )

            Group(
                stringResource(R.string.reminders),
                { NavRow(stringResource(R.string.nudge_label), stringResource(R.string.nudge_value, prefs.nudgeMinutesBeforeEnd)) { sheet = SettingsSheet.NUDGE } },
                { SwitchRow(stringResource(R.string.night_watch_switch), stringResource(R.string.night_watch_body), prefs.nightWatchEnabled, vm::setNightWatch) },
                if (prefs.nightWatchEnabled) ({
                    NavRow(stringResource(R.string.bedtime_label), minutesLabel(prefs.bedtimeMinutes)) { timeTarget = TimeTarget.BEDTIME }
                }) else null,
                if (state.sources?.hadith.orEmpty().isNotEmpty()) ({
                    SwitchRow(stringResource(R.string.hadith_daily_switch), stringResource(R.string.hadith_daily_body), prefs.dailyHadith) { on ->
                        vm.setDailyHadith(on)
                        if (on && needsNotifications) launcher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    }
                }) else null,
            )

            Group(
                stringResource(R.string.jumuah_settings),
                { SwitchRow(stringResource(R.string.jumuah_switch), stringResource(R.string.jumuah_body), prefs.jumuahEnabled, vm::setJumuah) },
                if (prefs.jumuahEnabled) ({
                    SwitchRow(stringResource(R.string.jumuah_attend), stringResource(R.string.jumuah_attend_body), prefs.jumuahAttend, vm::setJumuahAttend)
                }) else null,
                if (prefs.jumuahEnabled && prefs.jumuahAttend) ({
                    NavRow(stringResource(R.string.khutbah_label), minutesLabel(prefs.khutbahMinutes)) { timeTarget = TimeTarget.KHUTBAH }
                }) else null,
            )

            Group(
                stringResource(R.string.excused_section),
                { SwitchRow(stringResource(R.string.freeze_streaks), stringResource(R.string.freeze_streaks_body), prefs.excusedSince != null, vm::setExcused) },
                { SwitchRow(stringResource(R.string.silence_excused), null, prefs.muteRemindersWhenExcused, vm::setMuteWhenExcused) },
            )

            Group(
                stringResource(R.string.appearance),
                { NavRow(stringResource(R.string.theme_label), stringResource(themeLabel(prefs.themeMode))) { sheet = SettingsSheet.THEME } },
                { NavRow(stringResource(R.string.language), languageLabel(currentLanguageTag())) { sheet = SettingsSheet.LANGUAGE } },
                { SwitchRow(stringResource(R.string.wallpaper_colors), stringResource(R.string.wallpaper_colors_body), prefs.dynamicColor, vm::setDynamicColor) },
            )

            Group(
                stringResource(R.string.help_section),
                { NavRow(stringResource(R.string.tour_replay), stringResource(R.string.tour_replay_body), onClick = onReplayTour) },
                { NavRow(stringResource(R.string.sources_title), stringResource(R.string.sources_body)) { sheet = SettingsSheet.SOURCES } },
                { UpdateRow() },
            )

            var showBadges by rememberSaveable { mutableStateOf(false) }
            if (BuildConfig.DEBUG) Section("Developer") {
                val s = state.summary
                Text(
                    if (s == null) "…" else buildString {
                        append("${s.scheduled} alarms pending (${if (s.exact) "exact" else "inexact"})\n")
                        append("Next: ").append(s.next?.let { "${it.window.prayer.displayName} ${it.type} at ${it.at.localTime()}" } ?: "none").append('\n')
                        append("Active: ").append(s.active?.prayer?.displayName ?: "none")
                    },
                    style = WaktTheme.numerals.tooltip,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::reschedule) { Text("Reschedule") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::previewStart) { Text("Wakt start") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::previewNudge) { Text("Nudge") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::previewOngoing) { Text("Live pill") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::previewNight) { Text("Night reminder") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::previewFriday) { Text("Friday: ${state.nextFridayPhase}") }
                    val dayPreview by app.wakt.ui.home.DayPreview.selected.collectAsStateWithLifecycle()
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = app.wakt.ui.home.DayPreview::cycle) { Text("Day card: ${dayPreview?.let { app.wakt.ui.home.DayPreview.samples[it].label } ?: "off"}") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::fireStartAlarmSoon) { Text("Real alarm in 60s") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = vm::seedDemoSquads) { Text("Demo squads") }
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = { showBadges = !showBadges }) { Text(if (showBadges) "Hide rank badges" else "Rank badges") }
                    val context = androidx.compose.ui.platform.LocalContext.current
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = {
                        context.getSystemService(android.appwidget.AppWidgetManager::class.java).requestPinAppWidget(
                            android.content.ComponentName(context, app.wakt.widget.WaktWidgetReceiver::class.java), null, null,
                        )
                    }) { Text("Add widget") }
                }
                if (showBadges) RankBadgeGallery()
            }

            state.message?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
        }
    }

    when (sheet) {
        SettingsSheet.METHOD -> {
            val methods = CalculationMethodPref.entries
            ChoiceSheet(
                stringResource(R.string.calc_method),
                methods.map { stringResource(methodFull(it)) },
                methods.indexOf(prefs.calculationMethod),
                onSelect = { vm.setMethod(methods[it]) },
                onDismiss = { sheet = null },
            )
        }
        SettingsSheet.ASR -> ChoiceSheet(
            stringResource(R.string.prayer_asr),
            AsrMadhab.entries.map { stringResource(madhabLabel(it)) },
            AsrMadhab.entries.indexOf(prefs.asrMadhab),
            onSelect = { vm.setMadhab(AsrMadhab.entries[it]) },
            onDismiss = { sheet = null },
        )
        SettingsSheet.HIJRI -> {
            val offsets = (-2..2).toList()
            ChoiceSheet(
                stringResource(R.string.hijri_adjust),
                offsets.map { o -> app.wakt.core.i18n.L10n.hijriDate(java.time.LocalDate.now(), o) + " · " + hijriShiftLabel(o) },
                offsets.indexOf(prefs.hijriOffset),
                footer = stringResource(R.string.hijri_adjust_body, app.wakt.core.i18n.L10n.hijriDate(java.time.LocalDate.now(), prefs.hijriOffset)),
                onSelect = { vm.setHijriOffset(offsets[it]) },
                onDismiss = { sheet = null },
            )
        }
        SettingsSheet.NUDGE -> NudgeSheet(prefs.nudgeMinutesBeforeEnd, vm::setNudgeMinutes) { sheet = null }
        SettingsSheet.THEME -> {
            val modes = app.wakt.data.preferences.ThemeMode.entries
            ChoiceSheet(
                stringResource(R.string.theme_label),
                modes.map { stringResource(themeLabel(it)) },
                modes.indexOf(prefs.themeMode),
                onSelect = { vm.setThemeMode(modes[it]) },
                onDismiss = { sheet = null },
            )
        }
        SettingsSheet.SOURCES -> state.sources?.let { SourcesSheet(it) { sheet = null } }
        SettingsSheet.LANGUAGE -> {
            val tags = listOf("", "en", "bn")
            val current = currentLanguageTag()
            ChoiceSheet(
                stringResource(R.string.language),
                tags.map { languageLabel(it) },
                tags.indexOf(current).coerceAtLeast(0),
                onSelect = { if (tags[it] != current) vm.setLanguage(tags[it]) },
                onDismiss = { sheet = null },
            )
        }
        null -> Unit
    }

    when (timeTarget) {
        TimeTarget.BEDTIME -> TimeDialog(stringResource(R.string.bedtime_label), prefs.bedtimeMinutes, null, vm::setBedtime) { timeTarget = null }
        TimeTarget.KHUTBAH -> TimeDialog(stringResource(R.string.khutbah_label), prefs.khutbahMinutes, stringResource(R.string.khutbah_range), vm::setKhutbah) { timeTarget = null }
        null -> Unit
    }
}

private enum class SettingsSheet { METHOD, ASR, HIJRI, NUDGE, THEME, LANGUAGE, SOURCES }
private enum class TimeTarget { BEDTIME, KHUTBAH }

internal fun methodFull(m: CalculationMethodPref) = when (m) {
    CalculationMethodPref.ISLAMIC_FOUNDATION_BANGLADESH -> R.string.method_ifb_full
    CalculationMethodPref.KARACHI -> R.string.method_karachi_full
    CalculationMethodPref.MUSLIM_WORLD_LEAGUE -> R.string.method_mwl_full
}

internal fun madhabLabel(m: AsrMadhab) = if (m == AsrMadhab.HANAFI) R.string.madhab_hanafi else R.string.madhab_shafi

internal fun themeLabel(m: app.wakt.data.preferences.ThemeMode) = when (m) {
    app.wakt.data.preferences.ThemeMode.SUN -> R.string.theme_sun
    app.wakt.data.preferences.ThemeMode.SYSTEM -> R.string.theme_system
    app.wakt.data.preferences.ThemeMode.LIGHT -> R.string.theme_light
    app.wakt.data.preferences.ThemeMode.DARK -> R.string.theme_dark
}

@Composable
private fun hijriShiftLabel(offset: Int): String =
    if (offset == 0) stringResource(R.string.hijri_no_shift) else stringResource(R.string.hijri_shift, offset)

private fun minutesLabel(minutes: Int): String {
    val m = Math.floorMod(minutes, 24 * 60)
    return app.wakt.core.i18n.L10n.time(java.time.LocalTime.of(m / 60, m % 60))
}

internal fun currentLanguageTag(): String =
    androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')

/** Each language is named in itself so anyone can find their own. */
@Composable
internal fun languageLabel(tag: String): String = when (tag) {
    "en" -> stringResource(R.string.language_english)
    "bn" -> stringResource(R.string.language_bangla)
    else -> stringResource(R.string.language_system)
}

/**
 * A titled group of rows drawn as one segmented surface: outer corners large, inner corners
 * small, 2.dp gaps instead of dividers. Null rows are skipped.
 */
@Composable
private fun Group(title: String, vararg rows: (@Composable () -> Unit)?) {
    val items = rows.filterNotNull()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        items.forEachIndexed { i, row ->
            val big = 24.dp
            val small = 6.dp
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = if (i == 0) big else small, topEnd = if (i == 0) big else small,
                bottomStart = if (i == items.lastIndex) big else small, bottomEnd = if (i == items.lastIndex) big else small,
            )
            Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) { row() }
        }
    }
}

/** The installed version, and a check for a newer one (found versions open in the update dialog). */
@Composable
private fun UpdateRow(vm: app.wakt.ui.update.UpdateViewModel = androidx.hilt.navigation.compose.hiltViewModel()) {
    val manual by vm.manual.collectAsStateWithLifecycle()
    val version = stringResource(R.string.update_current, BuildConfig.VERSION_NAME)
    if (!vm.enabled) { NavRow(stringResource(R.string.update_check), version, onClick = {}); return }
    NavRow(
        stringResource(R.string.update_check),
        when (manual) {
            app.wakt.ui.update.ManualCheck.CHECKING -> stringResource(R.string.update_checking)
            app.wakt.ui.update.ManualCheck.LATEST -> stringResource(R.string.update_latest, BuildConfig.VERSION_NAME)
            else -> version
        },
        onClick = vm::checkNow,
    )
}

@Composable
private fun NavRow(title: String, value: String, warn: Boolean = false, action: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
        supportingContent = {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingContent = {
            if (action != null) TextButton(modifier = Modifier.bouncy(), onClick = onClick) { Text(action) }
            else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = if (action == null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

@Composable
private fun SwitchRow(title: String, caption: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
        supportingContent = caption?.let { { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.toggleable(value = checked, role = Role.Switch) {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onChange(it)
        },
    )
}

/** Single choice in a sheet: tap a row to pick it and close. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceSheet(title: String, options: List<String>, selected: Int, footer: String? = null, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            options.forEachIndexed { i, label ->
                ListItem(
                    headlineContent = { Text(label) },
                    leadingContent = { RadioButton(selected = i == selected, onClick = null) },
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    modifier = Modifier.padding(horizontal = 8.dp).selectable(selected = i == selected, role = Role.RadioButton) {
                        onSelect(i)
                        onDismiss()
                    },
                )
            }
            footer?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            }
        }
    }
}

/** Where every bundled text comes from, in the words its publisher asks for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourcesSheet(sources: Sources, onDismiss: () -> Unit) {
    val language = app.wakt.ui.dhikr.currentLanguage
    @Composable
    fun line(title: Int, body: String) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.sources_title), style = MaterialTheme.typography.headlineSmall)
            line(R.string.sources_arabic, stringResource(R.string.sources_arabic_body))
            listOf(R.string.sources_quran_bn, R.string.sources_quran_en).zip(sources.quran).forEach { (title, e) ->
                line(title, stringResource(R.string.quran_translation_credit, e.publisher, app.wakt.ui.dhikr.localizeDigits(e.version, language), e.source))
            }
            listOf(R.string.sources_hadith_bn, R.string.sources_hadith_en).zip(sources.hadith).forEach { (title, e) ->
                line(title, stringResource(R.string.hadith_source, app.wakt.ui.dhikr.localizeDigits(e.version, language)))
            }
            line(R.string.sources_recitation, stringResource(R.string.sources_recitation_body))
            line(R.string.sources_duas, stringResource(R.string.sources_duas_body))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NudgeSheet(current: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var minutes by remember { mutableFloatStateOf(current.toFloat()) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.nudge_label), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.nudge_value, minutes.toInt()), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Slider(
                value = minutes, onValueChange = { minutes = it }, valueRange = 5f..60f, steps = 10,
                onValueChangeFinished = { onSave(minutes.toInt()) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, minutes: Int, note: String?, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    val m = Math.floorMod(minutes, 24 * 60)
    val context = LocalContext.current
    val picker = rememberTimePickerState(initialHour = m / 60, initialMinute = m % 60, is24Hour = android.text.format.DateFormat.is24HourFormat(context))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimePicker(state = picker)
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.bouncy(), onClick = { onSave(picker.hour * 60 + picker.minute); onDismiss() }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(modifier = Modifier.bouncy(), onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Debug: every tier's badge, large with its name and at the small sizes the app uses. */
@Composable
private fun RankBadgeGallery() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        app.wakt.domain.model.RankTier.entries.reversed().forEach { tier ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RankCrest(tier, app.wakt.domain.model.Division.I, size = if (tier.isPrestige) 96.dp else 72.dp)
                Column(Modifier.weight(1f)) {
                    Text(tier.tierName, style = MaterialTheme.typography.titleMedium)
                    Text(tier.meaning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        app.wakt.domain.model.Division.entries.forEach { RankCrest(tier, it, size = 48.dp) }
                        RankCrest(tier, app.wakt.domain.model.Division.II, size = 28.dp)
                        RankCrest(tier, app.wakt.domain.model.Division.II, size = 22.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), border = app.wakt.ui.components.rimBorder(), elevation = app.wakt.ui.components.sheetElevation(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}




