package app.wakt.ui.squads

import app.wakt.core.designsystem.motion.bouncy
import app.wakt.ui.components.sharedKey
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.ui.res.stringResource
import app.wakt.R
import app.wakt.core.i18n.L10n
import app.wakt.ui.components.title
import app.wakt.ui.components.meaning
import app.wakt.ui.components.description
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import app.wakt.data.remote.GoalKind
import app.wakt.ui.components.MihrabArchShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.core.designsystem.theme.HeroCardShape
import app.wakt.core.designsystem.theme.WaktMorphSpring
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.local.entity.SquadEntity
import app.wakt.data.local.entity.SquadMemberCacheEntity
import app.wakt.domain.engine.RankEngine
import app.wakt.domain.model.Rank
import app.wakt.domain.model.RankTier
import app.wakt.reminders.displayName
import app.wakt.ui.components.MiniHeatmapStrip
import app.wakt.ui.components.RankCrest
import app.wakt.ui.components.displayName

@Composable
fun SquadsScreen(vm: SquadsViewModel = hiltViewModel(), embedded: Boolean = false) {
    val state by vm.state.collectAsStateWithLifecycle()
    val form by vm.form.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = if (embedded) 4.dp else insets.calculateTopPadding() + 8.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Embedded in Journey the title is the parent's; only the actions stay, at the end.
                if (embedded) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                else Text(stringResource(R.string.squads_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                if (state.backendConfigured && state.squads.isNotEmpty()) {
                    IconButton(modifier = Modifier.bouncy(), onClick = { vm.refresh() }, enabled = !state.sync.running) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh_squads))
                    }
                    IconButton(modifier = Modifier.bouncy(), onClick = { vm.openForm(joining = false) }) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = stringResource(R.string.cd_create_or_join))
                    }
                }
            }
        }
        item {
            val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
            val seasonLabel = remember(state.seasonId, locale) { L10n.season(state.seasonId) }
            RankBanner(state.rank, state.seasonal, seasonLabel, vm::setSeasonal)
        }
        state.sync.error?.let { error -> item { SyncErrorRow(error, onRetry = { vm.refresh() }) } }
        if (state.backendConfigured) item { app.wakt.ui.components.AccountCard(compact = true) }

        if (state.squads.isEmpty()) {
            item {
                EmptySquads(
                    configured = state.backendConfigured,
                    showDemo = state.showDemoSeed,
                    onCreate = { vm.openForm(joining = false) },
                    onJoin = { vm.openForm(joining = true) },
                    onSeedDemo = vm::seedDemo,
                )
            }
        } else {
            if (state.squads.size > 1) item { SquadSwitcher(state.squads, state.selected, vm::select) }
            state.selected?.let { squad ->
                item {
                    CoopGoalCard(
                        squad = squad,
                        onShare = { shareInvite(context, squad) },
                        onLeave = if (state.backendConfigured) ({ vm.leave(squad) }) else null,
                    )
                }
            }
            itemsIndexed(state.members, key = { _, m -> m.squadId + m.userId }) { index, member ->
                val isMe = member.userId == state.myUserId
                MemberCard(
                    place = index + 1,
                    member = member,
                    isMe = isMe,
                    seasonal = state.seasonal,
                    nudgeWaktName = state.activeWakt?.prayer?.displayName?.takeUnless { isMe },
                    alreadyNudged = state.activeWakt?.let { member.lastNudgedWakt == it.key } ?: false,
                    onNudge = { vm.nudge(member) },
                )
            }
        }
    }

    if (form.open) SquadFormSheet(form, onChange = vm::updateForm, onSubmit = vm::submitForm, onDismiss = vm::closeForm)
}

private fun shareInvite(context: Context, squad: SquadEntity) {
    val text = context.getString(R.string.invite_text, squad.name, squad.inviteCode)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_invite)))
}

@Composable
private fun SyncErrorRow(error: String, onRetry: () -> Unit) {
    // Quiet status row, not an alarm: sync retries on its own and local data still works.
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.CloudOff, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
            Text(error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(modifier = Modifier.bouncy(), onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
private fun RankBanner(rank: Rank, seasonal: Boolean, seasonLabel: String, onSeasonal: (Boolean) -> Unit) {
    val accent = WaktTheme.colors.rankAccent(rank.tier)
    val progress by animateFloatAsState(rank.progress, WaktMorphSpring, label = "rankProgress")
    Card(border = rimBorder(), elevation = sheetElevation(), shape = HeroCardShape, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(seasonal, { onSeasonal(true) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.season)) }
                SegmentedButton(!seasonal, { onSeasonal(false) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.lifetime)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                RankCrest(rank.tier, rank.division, Modifier.sharedKey(app.wakt.ui.components.RANK_CREST_KEY), size = 72.dp)
                Column {
                    Text(rank.title, style = MaterialTheme.typography.headlineSmall)
                    Text(rank.tier.meaning, style = MaterialTheme.typography.labelLarge, color = accent)
                    Text(stringResource(R.string.xp_amount, rank.xp), style = WaktTheme.numerals.xpDelta, color = WaktTheme.colors.gold)
                    Text(if (seasonal) seasonLabel else stringResource(R.string.lifetime_prestige), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(rank.tier.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearWavyProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = accent,
                trackColor = accent.copy(alpha = 0.2f),
            )
            Text(
                if (rank.isMax) stringResource(R.string.highest_rank) else stringResource(R.string.xp_to_next, rank.xpToNext, nextRankName(rank)),
                style = WaktTheme.numerals.tooltip,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun nextRankName(rank: Rank): String {
    val next = RankEngine.rankFor(rank.nextDivisionXp ?: rank.xp)
    return next.title
}

@Composable
private fun SquadSwitcher(squads: List<SquadEntity>, selected: SquadEntity?, onSelect: (String) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        squads.forEachIndexed { i, s ->
            SegmentedButton(
                selected = s.id == selected?.id,
                onClick = { onSelect(s.id) },
                shape = SegmentedButtonDefaults.itemShape(i, squads.size),
            ) { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun CoopGoalCard(squad: SquadEntity, onShare: () -> Unit, onLeave: (() -> Unit)?) {
    var confirmLeave by remember { mutableStateOf(false) }
    // Localized here, not at sync, so the card follows a language switch.
    val title = when (squad.goalKind) {
        GoalKind.QURAN_PAGES -> stringResource(R.string.goal_quran_title, squad.goalTarget)
        GoalKind.FAJR_WEEK -> stringResource(R.string.goal_fajr_title)
        else -> squad.goalTitle ?: return
    }
    val fraction = if (squad.goalTarget > 0) squad.goalProgress.toFloat() / squad.goalTarget else 0f
    val progress by animateFloatAsState(fraction.coerceIn(0f, 1f), WaktMorphSpring, label = "coop")
    Card(border = rimBorder(), elevation = sheetElevation(), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.coop_goal), style = MaterialTheme.typography.labelLarge)
            Text(title, style = MaterialTheme.typography.titleLarge)
            LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.goal_progress, squad.goalProgress, squad.goalTarget), style = WaktTheme.numerals.tooltip)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.code_label, squad.inviteCode), style = WaktTheme.numerals.tooltip, modifier = Modifier.weight(1f))
                if (onLeave != null) TextButton(modifier = Modifier.bouncy(), onClick = { confirmLeave = true }) { Text(stringResource(R.string.leave)) }
                FilledTonalButton(modifier = Modifier.bouncy(), onClick = onShare) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.invite))
                }
            }
        }
    }
    if (confirmLeave && onLeave != null) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.leave_title, squad.name)) },
            text = { Text(stringResource(R.string.leave_body, squad.inviteCode)) },
            confirmButton = { TextButton(modifier = Modifier.bouncy(), onClick = { confirmLeave = false; onLeave() }) { Text(stringResource(R.string.leave_squad)) } },
            dismissButton = { TextButton(modifier = Modifier.bouncy(), onClick = { confirmLeave = false }) { Text(stringResource(R.string.stay)) } },
        )
    }
}

@Composable
private fun MemberCard(
    place: Int,
    member: SquadMemberCacheEntity,
    isMe: Boolean,
    seasonal: Boolean,
    nudgeWaktName: String?,
    alreadyNudged: Boolean,
    onNudge: () -> Unit,
) {
    val rank = RankEngine.rankFor(if (seasonal) member.seasonXp else member.lifetimeXp)
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = if (isMe) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.progress_count, place), style = WaktTheme.numerals.xpDelta, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Avatar(member.displayName, rank.tier)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isMe) stringResource(R.string.member_you, member.displayName) else member.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    RankCrest(rank.tier, rank.division, size = 22.dp)
                    Icon(Icons.Rounded.LocalFireDepartment, stringResource(R.string.streak_fard), tint = WaktTheme.colors.ember, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.progress_count, member.strictFardStreak), style = WaktTheme.numerals.tooltip)
                }
                MiniHeatmapStrip(member.last7Levels)
                Text(stringResource(R.string.xp_amount, if (seasonal) member.seasonXp else member.lifetimeXp), style = WaktTheme.numerals.tooltip, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (nudgeWaktName != null) {
                FilledTonalIconButton(modifier = Modifier.bouncy(), onClick = onNudge, enabled = !alreadyNudged) {
                    Icon(
                        if (alreadyNudged) Icons.Rounded.Check else Icons.Rounded.NotificationsActive,
                        contentDescription = if (alreadyNudged) stringResource(R.string.cd_nudged_for, nudgeWaktName) else stringResource(R.string.cd_remind_member, member.displayName, nudgeWaktName),
                    )
                }
            }
        }
    }
}

@Composable
private fun Avatar(name: String, tier: RankTier) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(WaktTheme.colors.rankAccent(tier).copy(alpha = 0.3f)),
        contentAlignment = Alignment.Center,
    ) { Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun EmptySquads(configured: Boolean, showDemo: Boolean, onCreate: () -> Unit, onJoin: () -> Unit, onSeedDemo: () -> Unit) {
    Card(border = rimBorder(), elevation = sheetElevation(), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(width = 64.dp, height = 80.dp).clip(MihrabArchShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Groups, null, Modifier.size(32.dp).padding(top = 4.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            Text(stringResource(R.string.squads_empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                if (configured) stringResource(R.string.squads_empty_body)
                else stringResource(R.string.squads_unconfigured),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (configured) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(modifier = Modifier.bouncy(), onClick = onJoin) { Text(stringResource(R.string.join_with_code)) }
                    Button(modifier = Modifier.bouncy(), onClick = onCreate) { Text(stringResource(R.string.create_squad)) }
                }
            }
            if (showDemo) TextButton(modifier = Modifier.bouncy(), onClick = onSeedDemo) { Text("Load demo squads (debug)") }
        }
    }
}

@Composable
private fun SquadFormSheet(form: SquadForm, onChange: ((SquadForm) -> SquadForm) -> Unit, onSubmit: () -> Unit, onDismiss: () -> Unit) {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(!form.joining, { onChange { it.copy(joining = false) } }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.create)) }
                SegmentedButton(form.joining, { onChange { it.copy(joining = true) } }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.join)) }
            }
            OutlinedTextField(
                value = form.displayName,
                onValueChange = { v -> onChange { it.copy(displayName = v.take(40)) } },
                label = { Text(stringResource(R.string.your_name)) },
                supportingText = { Text(stringResource(R.string.your_name_help)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            if (form.joining) {
                OutlinedTextField(
                    value = form.code,
                    onValueChange = { v -> onChange { it.copy(code = v.take(64)) } },
                    label = { Text(stringResource(R.string.invite_code)) },
                    supportingText = { Text(stringResource(R.string.invite_code_help)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (!form.busy) onSubmit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    value = form.squadName,
                    onValueChange = { v -> onChange { it.copy(squadName = v.take(40)) } },
                    label = { Text(stringResource(R.string.squad_name)) },
                    placeholder = { Text(stringResource(R.string.squad_name_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.weekly_goal), style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(form.goalKind == GoalKind.FAJR_WEEK, { onChange { it.copy(goalKind = GoalKind.FAJR_WEEK) } }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.goal_fajr_option)) }
                    SegmentedButton(form.goalKind == GoalKind.QURAN_PAGES, { onChange { it.copy(goalKind = GoalKind.QURAN_PAGES) } }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.goal_quran_option)) }
                }
            }
            form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Button(onClick = onSubmit, enabled = !form.busy, modifier = Modifier.fillMaxWidth().bouncy()) {
                if (form.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                else Text(stringResource(if (form.joining) R.string.join_squad else R.string.create_squad))
            }
        }
    }
}
