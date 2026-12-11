package app.wakt.ui.deeds

import app.wakt.core.designsystem.motion.springItem
import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import app.wakt.R
import app.wakt.core.i18n.L10n
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import app.wakt.ui.components.hideKeyboardOnDrag
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.domain.model.DeedCategory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle


@Composable
fun DeedsScreen(vm: DeedsViewModel = hiltViewModel(), embedded: Boolean = false) {
    val state by vm.state.collectAsStateWithLifecycle()
    val pending by vm.pendingRemovals.collectAsStateWithLifecycle()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    LazyColumn(
        Modifier.fillMaxSize().hideKeyboardOnDrag(),
        // Embedded in Journey: the parent draws the title and owns the top inset.
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = if (embedded) 12.dp else insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column {
                if (!embedded) Text(stringResource(R.string.deeds_title), style = MaterialTheme.typography.headlineLarge)
                Text(stringResource(R.string.deed_xp_today, state.deedXpToday), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { MultiplierBanner(state.fard.prayedCount, state.multiplierActive, Modifier.padding(top = 8.dp)) }
        item { Text(stringResource(R.string.daily_quests), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 24.dp, bottom = 4.dp)) }
        items(state.quests.filter { it.category != DeedCategory.CUSTOM }, key = { it.category.name }) { quest ->
            QuestCard(quest, onLog = { qty -> vm.log(quest.category, qty) }, modifier = springItem())
        }
        item(key = "custom") { CustomDeedCard(state.quests.firstOrNull { it.category == DeedCategory.CUSTOM }, onAdd = { vm.log(DeedCategory.CUSTOM, label = it) }) }
        if (state.deeds.isNotEmpty()) {
            item { Text(stringResource(R.string.logged_today), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
            items(state.deeds, key = { it.id }) { deed ->
                val removing = deed.id in pending
                ListItem(
                    modifier = springItem().alpha(if (removing) 0.55f else 1f),
                    headlineContent = {
                        Text(
                            deed.displayLabel,
                            textDecoration = if (removing) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                        )
                    },
                    supportingContent = {
                        Text(
                            L10n.time(Instant.ofEpochMilli(deed.loggedAt)) +
                                if (deed.quantity > 1) stringResource(R.string.n_pages_suffix, deed.quantity) else "",
                            style = WaktTheme.numerals.tooltip,
                        )
                    },
                    leadingContent = { Icon(deed.category.icon, null) },
                    trailingContent = {
                        if (removing) TextButton(modifier = Modifier.bouncy(), onClick = { vm.undoRemove(deed.id) }) { Text(stringResource(R.string.undo)) }
                        else IconButton(modifier = Modifier.bouncy(), onClick = {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            vm.remove(deed.id)
                        }) { Icon(Icons.Rounded.Delete, stringResource(R.string.remove)) }
                    },
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                )
            }
        }
    }
}

@Composable
fun CustomDeedCard(quest: Quest?, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val submit = { if (text.isNotBlank()) { onAdd(text); text = ""; focus.clearFocus() } }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The XP hint sits beside the heading, not under the field: when the keyboard opens the
        // field is the lowest thing here, so keeping it in view keeps everything in view.
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.deed_custom), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            quest?.let { Text(stringResource(R.string.earn_xp_today, it.done, it.category.dailyCap), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(60) },
                placeholder = { Text(stringResource(R.string.custom_placeholder)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Button(modifier = Modifier.bouncy(), onClick = submit, enabled = text.isNotBlank()) {
                Text(if (quest == null || quest.capped) stringResource(R.string.add) else stringResource(R.string.plus_n, quest.nextXp), style = WaktTheme.numerals.xpDelta)
            }
        }
    }
}
