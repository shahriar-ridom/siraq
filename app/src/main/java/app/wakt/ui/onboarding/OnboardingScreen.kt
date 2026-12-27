package app.wakt.ui.onboarding

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.colorResource
import androidx.compose.foundation.Image
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.preferences.ThemeMode
import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.ui.components.AccountViewModel
import app.wakt.ui.components.GoogleSignInButton
import app.wakt.ui.components.MoonPhase
import app.wakt.ui.components.WaktBackdrop
import app.wakt.ui.components.findActivity
import app.wakt.ui.components.girihLattice
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import app.wakt.ui.settings.currentLanguageTag
import app.wakt.ui.settings.madhabLabel
import app.wakt.ui.settings.methodFull
import app.wakt.ui.settings.themeLabel

private const val PAGES = 4

/**
 * First run: account → permissions → preferences → ready. Each step can be passed without
 * granting or choosing anything; Settings covers it all later. The step survives a language
 * switch (which recreates the activity).
 */
@Composable
fun OnboardingScreen(vm: OnboardingViewModel = hiltViewModel(), account: AccountViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var forward by rememberSaveable { mutableStateOf(true) }
    fun go(to: Int) { forward = to > page; page = to.coerceIn(0, PAGES - 1) }
    BackHandler(enabled = page > 0) { go(page - 1) }
    LifecycleResumeEffect(Unit) { vm.refreshPermissions(); onPauseOrDispose { } }

    Box(Modifier.fillMaxSize()) {
        WaktBackdrop(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            // Progress and a way back; nothing on the welcome step, which stands on its own.
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) {
                    IconButton(onClick = { go(page - 1) }, modifier = Modifier.bouncy()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                    val progress by animateFloatAsState(page / (PAGES - 1f), label = "setupProgress")
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp).clip(CircleShape),
                    )
                    Text(
                        stringResource(R.string.setup_step, page, PAGES - 1),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                    LanguageSwitch(onPick = vm::setLanguage)
                }
            }
            AnimatedContent(
                targetState = page,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally { it / 5 * dir } + fadeIn()) togetherWith (slideOutHorizontally { -it / 5 * dir } + fadeOut())
                },
                label = "setupPage",
            ) { p ->
                when (p) {
                    0 -> WelcomeStep(account, onNext = { go(1) })
                    1 -> PermissionsStep(state, vm, onNext = { go(2) })
                    2 -> PreferencesStep(state, vm, onNext = { go(3) })
                    else -> ReadyStep(onTour = { vm.finish(tour = true) }, onSkip = { vm.finish(tour = false) })
                }
            }
        }
    }
}

// ───────────────────────── Steps ─────────────────────────

@Composable
private fun WelcomeStep(account: AccountViewModel, onNext: () -> Unit) {
    val acc by account.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Move on by itself once Google sign-in succeeds; a cancel or an error stays here.
    var waiting by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(acc.account.google, acc.busy) {
        if (waiting && !acc.busy && acc.account.google) { waiting = false; onNext() }
        if (waiting && !acc.busy && !acc.account.google) waiting = false
    }

    StepLayout(
        actions = {
            when {
                acc.account.google -> Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).bouncy()) {
                    Text(stringResource(R.string.setup_continue))
                }
                else -> {
                    if (acc.available) GoogleSignInButton(busy = acc.busy, onClick = {
                        waiting = true
                        account.signIn(context.findActivity() ?: context)
                    })
                    TextButton(onClick = onNext, enabled = !acc.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(if (acc.available) R.string.setup_guest else R.string.setup_get_started))
                    }
                }
            }
        },
        footnote = when {
            acc.message != null && acc.error -> acc.message
            acc.account.google -> stringResource(R.string.setup_signed_in_as, acc.account.email ?: acc.account.name.orEmpty())
            acc.available -> stringResource(R.string.setup_guest_note)
            else -> null
        },
        footnoteError = acc.error && acc.message != null,
    ) {
        Spacer(Modifier.height(12.dp))
        Emblem(Modifier.align(Alignment.CenterHorizontally))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displayMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.setup_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Highlight(Icons.Rounded.NotificationsActive, R.string.setup_point_reminders)
        Highlight(Icons.Rounded.CalendarMonth, R.string.setup_point_year)
        Highlight(Icons.Rounded.Groups, R.string.setup_point_squads)
    }
}

@Composable
private fun PermissionsStep(state: OnboardingState, vm: OnboardingViewModel, onNext: () -> Unit) {
    val context = LocalContext.current
    val p = state.permissions
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.locate() }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    // Granted (here, earlier, or the location switch just turned on): get the fix now.
    LaunchedEffect(p.location, p.locationServices) {
        if (p.location && p.locationServices && state.prefs.location == null && !state.locating) vm.locate()
    }
    val servicesOff = p.location && !p.locationServices && state.prefs.location == null

    StepLayout(
        actions = {
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).bouncy()) {
                Text(stringResource(R.string.setup_continue))
            }
        },
        footnote = if (state.prefs.location == null) stringResource(R.string.setup_perm_later) else null,
    ) {
        StepTitle(R.string.setup_perm_title, R.string.setup_perm_body)
        PermissionRow(
            icon = Icons.Rounded.LocationOn,
            title = R.string.setup_perm_location,
            body = when {
                state.locating -> stringResource(R.string.setup_locating)
                state.prefs.location != null -> state.prefs.locationLabel ?: stringResource(R.string.setup_location_set)
                servicesOff -> stringResource(R.string.setup_location_off)
                state.locationFailed -> stringResource(R.string.location_failed)
                else -> stringResource(R.string.setup_perm_location_body)
            },
            granted = state.prefs.location != null,
            busy = state.locating,
            action = when {
                servicesOff -> R.string.setup_turn_on
                p.location -> R.string.setup_retry
                else -> R.string.setup_allow
            },
            onGrant = {
                when {
                    servicesOff -> context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    p.location -> vm.locate()
                    else -> locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
        )
        if (Build.VERSION.SDK_INT >= 33) PermissionRow(
            icon = Icons.Rounded.NotificationsActive,
            title = R.string.setup_perm_notif,
            body = stringResource(R.string.setup_perm_notif_body),
            granted = p.notifications,
            onGrant = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
        )
        if (p.exactAlarms != null) PermissionRow(
            icon = Icons.Rounded.AlarmOn,
            title = R.string.setup_perm_exact,
            body = stringResource(R.string.setup_perm_exact_body),
            granted = p.exactAlarms,
            // A system screen with one switch; we re-check when the user comes back.
            onGrant = { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) },
        )
    }
}

@Composable
private fun PreferencesStep(state: OnboardingState, vm: OnboardingViewModel, onNext: () -> Unit) {
    val prefs = state.prefs
    var name by rememberSaveable { mutableStateOf(prefs.displayName) }
    StepLayout(
        actions = {
            Button(onClick = { vm.setName(name); onNext() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).bouncy()) {
                Text(stringResource(R.string.setup_continue))
            }
        },
    ) {
        StepTitle(R.string.setup_prefs_title, R.string.setup_prefs_body)

        Section(R.string.setup_name) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                placeholder = { Text(stringResource(R.string.setup_name_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Section(R.string.calc_method) {
            CalculationMethodPref.entries.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                        .selectable(selected = prefs.calculationMethod == m, role = Role.RadioButton) { vm.setMethod(m) }
                        .heightIn(min = 48.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = prefs.calculationMethod == m, onClick = null)
                    Text(stringResource(methodFull(m)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }

        Section(R.string.prayer_asr) {
            Segmented(AsrMadhab.entries, prefs.asrMadhab, { stringResource(madhabLabel(it)) }, vm::setMadhab)
        }

        Section(R.string.theme_label) {
            ThemeMode.entries.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                        .selectable(selected = prefs.themeMode == m, role = Role.RadioButton) { vm.setTheme(m) }
                        .heightIn(min = 48.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = prefs.themeMode == m, onClick = null)
                    Text(stringResource(themeLabel(m)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }

        SwitchCard(R.string.night_watch_switch, R.string.night_watch_body, prefs.nightWatchEnabled, vm::setNightWatch)
        SwitchCard(R.string.jumuah_switch, R.string.jumuah_body, prefs.jumuahEnabled, vm::setJumuah)
    }
}

@Composable
private fun ReadyStep(onTour: () -> Unit, onSkip: () -> Unit) {
    StepLayout(
        centered = true,
        actions = {
            Button(onClick = onTour, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).bouncy()) { Text(stringResource(R.string.setup_tour)) }
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.setup_skip_tour)) }
        },
    ) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).size(112.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(56.dp))
        }
        Text(stringResource(R.string.setup_ready_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.setup_ready_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ───────────────────────── Pieces ─────────────────────────

/** Scrolling content above, actions pinned to the bottom. */
@Composable
private fun StepLayout(
    actions: @Composable ColumnScope.() -> Unit,
    footnote: String? = null,
    footnoteError: Boolean = false,
    /** Short content sits in the middle of the screen instead of at the top. */
    centered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth()
                // Content scrolling under the buttons fades out instead of ending on a hard edge.
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Black, 0.94f to Color.Black, 1f to Color.Transparent),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                }
                .then(if (centered) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(horizontal = 24.dp, vertical = 8.dp)
                .align(Alignment.CenterHorizontally).widthIn(max = 560.dp),
            verticalArrangement = if (centered) Arrangement.spacedBy(16.dp, Alignment.CenterVertically) else Arrangement.spacedBy(16.dp),
            content = content,
        )
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            footnote?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (footnoteError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            actions()
        }
    }
}

@Composable
private fun StepTitle(title: Int, body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A crescent in a lattice medallion: the app's emblem for the welcome step. */
@Composable
private fun Emblem(modifier: Modifier) {
    // The mark on its own paper colour, as on the launcher icon: its deep green needs a light
    // ground to read in dark mode too.
    Box(
        modifier.size(128.dp).clip(CircleShape).background(colorResource(R.color.wakt_launcher_bg)),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.siraq_mark), contentDescription = null, modifier = Modifier.size(84.dp))
    }
}

@Composable
private fun Highlight(icon: ImageVector, text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
        }
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: Int, body: String, granted: Boolean, busy: Boolean = false, action: Int = R.string.setup_allow, onGrant: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        border = rimBorder(),
        elevation = sheetElevation(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                busy -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                granted -> Icon(Icons.Rounded.CheckCircle, stringResource(R.string.setup_allowed), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                else -> FilledTonalButton(onClick = onGrant, modifier = Modifier.heightIn(min = 44.dp).bouncy()) { Text(stringResource(action)) }
            }
        }
    }
}

@Composable
private fun Section(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onPick(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label(option), maxLines = 1) }
        }
    }
}

@Composable
private fun SwitchCard(title: Int, body: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).clickable { onChange(!checked) },
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

/** English / বাংলা, each named in itself. */
@Composable
private fun LanguageSwitch(onPick: (String) -> Unit) {
    // The live configuration, so the highlight follows a switch made on this screen.
    val current = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    val tags = listOf("en", "bn")
    SingleChoiceSegmentedButtonRow(Modifier.padding(end = 8.dp)) {
        tags.forEachIndexed { i, tag ->
            SegmentedButton(
                selected = current == tag,
                onClick = { if (current != tag) onPick(tag) },
                shape = SegmentedButtonDefaults.itemShape(i, tags.size),
                icon = {},
            ) { Text(stringResource(if (tag == "en") R.string.language_english else R.string.language_bangla)) }
        }
    }
}
