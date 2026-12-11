package app.wakt.ui.dhikr

import app.wakt.core.designsystem.motion.springItem
import app.wakt.core.designsystem.motion.bouncy
import androidx.compose.animation.togetherWith
import app.wakt.ui.components.sharedKey
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import app.wakt.ui.components.hideKeyboardOnDrag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.dhikr.Dua
import app.wakt.data.dhikr.DuaCategory
import app.wakt.data.dhikr.DuaRepository
import app.wakt.data.dhikr.matches
import app.wakt.domain.dhikr.TasbihMode
import app.wakt.domain.dhikr.TasbihRoutine
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import kotlinx.coroutines.delay

private const val SAVED = "__saved"
private const val MORNING_EVENING = "morning_evening"

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun DuasPane(
    vm: DuasViewModel,
    onCount: (TasbihMode) -> Unit,
    modifier: Modifier = Modifier,
    openCategory: String? = null,
    onCategoryOpened: () -> Unit = {},
    onReadingChanged: (Boolean) -> Unit = {},
) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val lib = ui.library
    val language = currentLanguage
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openCategory) { if (openCategory != null) { selected = openCategory; query = ""; onCategoryOpened() } }
    // The tiles keep their scroll while a category is open; each category starts at its top.
    val homeState = rememberLazyListState()
    val focus = LocalFocusManager.current
    LaunchedEffect(selected) { focus.clearFocus() }

    val normalized = remember(query) { DuaRepository.normalize(query.trim()) }
    // A picked category (or Saved) reads as its own screen: no search, no chips, no app toolbar.
    val reading = selected != null && normalized.isBlank()
    LaunchedEffect(reading) { onReadingChanged(reading) }
    app.wakt.ui.navigation.ImmersiveWhile(reading)
    androidx.activity.compose.BackHandler(enabled = reading) { selected = null }
    val motion = MaterialTheme.motionScheme

    // Two panes: the tiles (with search) and an open category. Each pane reads what to show from
    // its own key, never from live state, so the outgoing pane keeps its content while it fades
    // and the category's icon and name can glide between the tile and the heading.
    androidx.compose.animation.SharedTransitionLayout(modifier) {
    androidx.compose.animation.AnimatedContent(
        targetState = if (reading) selected else null,
        transitionSpec = {
            androidx.compose.animation.fadeIn(motion.defaultEffectsSpec()) togetherWith
                androidx.compose.animation.fadeOut(motion.fastEffectsSpec())
        },
        label = "duasPane",
    ) { paneKey ->
    androidx.compose.runtime.CompositionLocalProvider(
        app.wakt.ui.components.LocalSharedScopes provides app.wakt.ui.components.SharedScopes(this@SharedTransitionLayout, this),
    ) {
    val paneReading = paneKey != null
    val category = lib?.categories?.firstOrNull { it.id == paneKey }
    val shown: List<Dua>? = when {
        lib == null -> null
        paneKey == SAVED -> lib.duas.filter { it.id in ui.favorites }
        category != null -> lib.duasIn(category)
        normalized.isNotBlank() -> lib.duas.filter { it.matches(normalized) }
        else -> null
    }
    val listState = if (paneReading) rememberLazyListState() else homeState

    LazyColumn(
        Modifier.fillMaxSize().hideKeyboardOnDrag(),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = if (paneReading) 32.dp else 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!paneReading) item(key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(60) },
                placeholder = { Text(stringResource(R.string.duas_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(modifier = Modifier.bouncy(), onClick = { query = "" }) { Icon(Icons.Rounded.Clear, stringResource(R.string.duas_clear_search)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (lib != null && !paneReading) {
            // Categories are the tiles below; the only shortcut worth a chip is Saved.
            item(key = "chips") {
                FilterChip(modifier = Modifier.bouncy(), 
                    selected = false,
                    onClick = { selected = SAVED },
                    label = { Text(stringResource(R.string.duas_saved)) },
                    leadingIcon = { Icon(Icons.Rounded.Favorite, null, Modifier.padding(0.dp)) },
                )
            }
        }

        if (shown == null) {
            if (lib != null) {
                lib.categories.chunked(2).forEach { row ->
                    item(key = "row-${row.first().id}") {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { c -> CategoryCard(c, lib.duasIn(c).size, Modifier.weight(1f)) { selected = c.id } }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            item(key = "heading") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (paneReading) {
                        IconButton(onClick = { selected = null }, modifier = Modifier.offset(x = (-12).dp).bouncy()) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                    }
                    if (category != null) {
                        CategoryIcon(category, Modifier.padding(end = 8.dp))
                    }
                    Text(
                        when {
                            paneKey == SAVED -> stringResource(R.string.duas_saved)
                            category != null -> category.name.pick(language)
                            else -> stringResource(R.string.duas_results, shown.size.grouped(currentLocale))
                        },
                        style = if (paneReading) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        modifier = if (category != null) Modifier.sharedKey("dua-cat-name-${category.id}") else Modifier,
                    )
                }
            }
            if (paneKey == MORNING_EVENING) {
                item(key = "adhkar") { AdhkarLogCard(ui, vm::logAdhkar) }
            }
            if (shown.isEmpty()) {
                item(key = "empty") {
                    // An empty state says what is missing and how to fill it, with a quiet glyph.
                    val searching = !paneReading
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (searching) Icons.Rounded.Search else Icons.Rounded.Favorite, null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            stringResource(if (searching) R.string.duas_no_results_title else R.string.duas_saved_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (searching) stringResource(R.string.duas_no_results, query.trim()) else stringResource(R.string.duas_saved_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
            items(shown, key = { "dua-${it.id}" }) { dua ->
                androidx.compose.foundation.layout.Box(springItem()) {
                    DuaCard(dua, favorite = dua.id in ui.favorites, onFavorite = { vm.toggleFavorite(dua.id) }, onCount = onCount)
                }
            }
        }
    }
    }
    }
    }
}

@Composable
private fun CategoryCard(c: DuaCategory, count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        modifier = modifier.bouncy(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryIcon(c)
            Column {
                Text(c.name.pick(currentLanguage), style = MaterialTheme.typography.titleMedium, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.sharedKey("dua-cat-name-${c.id}"))
                Text(stringResource(R.string.duas_count, count.grouped(currentLocale)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A category's glyph in a tonal circle; the same element on the tile and the category heading. */
@Composable
private fun CategoryIcon(c: DuaCategory, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.sharedKey("dua-cat-icon-${c.id}").size(40.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(categoryIcon(c.icon), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp)) }
}

/** Ties the morning/evening adhkar to the Adhkar deed, so reciting them earns its XP. */
@Composable
private fun AdhkarLogCard(ui: DuasUi, onLog: () -> Unit) {
    val locale = currentLocale
    val capped = ui.adhkarDone >= ui.adhkarCap
    Card(
        Modifier.fillMaxWidth(),
        // Opaque on purpose: a translucent fill on an elevated card shows its own shadow through it.
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (capped) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.SelfImprovement, null, tint = WaktTheme.colors.gold)
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (capped) R.string.dua_adhkar_done else R.string.dua_adhkar_log_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.dua_adhkar_log_body, ui.adhkarDone.grouped(locale), ui.adhkarCap.grouped(locale)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (capped) {
                Icon(Icons.Rounded.Check, stringResource(R.string.daily_cap_reached), tint = MaterialTheme.colorScheme.primary)
            } else {
                Button(modifier = Modifier.bouncy(), onClick = onLog, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary)) { Text(stringResource(R.string.plus_n, ui.adhkarNextXp), style = WaktTheme.numerals.xpDelta) }
            }
        }
    }
}

@Composable
private fun DuaCard(dua: Dua, favorite: Boolean, onFavorite: () -> Unit, onCount: (TasbihMode) -> Unit) {
    val language = currentLanguage
    val locale = currentLocale
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }

    val title = dua.title.pick(language)
    val sources = dua.sources.map { it.label(language) }
    val shareText = buildString {
        appendLine(title); appendLine(); appendLine(dua.ar); appendLine(); appendLine(dua.transliteration(language)); appendLine()
        appendLine(dua.meaning.pick(language)); appendLine(); append(sources.joinToString(" · "))
    }
    val routine = dua.routine?.let(TasbihRoutine::fromKey)

    Card(
        Modifier.fillMaxWidth(),
        border = rimBorder(),
        elevation = sheetElevation(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(top = 8.dp))
                if (dua.repeat > 1) {
                    Text(
                        stringResource(R.string.dua_repeat, dua.repeat.grouped(locale)),
                        style = WaktTheme.numerals.xpDelta,
                        color = WaktTheme.colors.gold,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                IconButton(modifier = Modifier.bouncy(), onClick = onFavorite) {
                    Icon(
                        if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        stringResource(if (favorite) R.string.dua_unsave else R.string.dua_save),
                        tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(Modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                dua.note?.let { Text(it.pick(language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(dua.ar, style = DuaArabicStyle.copy(color = MaterialTheme.colorScheme.onSurface), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                Text(dua.transliteration(language), style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.primary)
                Text(dua.meaning.pick(language), style = MaterialTheme.typography.bodyMedium)
                Text(sources.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(modifier = Modifier.bouncy(), onClick = { clipboard.setText(AnnotatedString(shareText)); copied = true }) {
                    Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, stringResource(if (copied) R.string.dua_copied else R.string.dua_copy))
                }
                IconButton(modifier = Modifier.bouncy(), onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText)
                    context.startActivity(Intent.createChooser(send, title))
                }) { Icon(Icons.Rounded.Share, stringResource(R.string.dua_share)) }
                Spacer(Modifier.weight(1f))
                when {
                    routine != null -> FilledTonalButton(modifier = Modifier.bouncy(), onClick = { onCount(TasbihMode.Routine(routine)) }) {
                        Icon(Icons.Rounded.TouchApp, null, Modifier.padding(end = 6.dp))
                        Text(routine.label())
                    }
                    dua.repeat > 1 -> FilledTonalButton(modifier = Modifier.bouncy(), onClick = { onCount(TasbihMode.Dua(dua.id)) }) {
                        Icon(Icons.Rounded.TouchApp, null, Modifier.padding(end = 6.dp))
                        Text(stringResource(R.string.dua_count_on_tasbih, dua.repeat.grouped(locale)))
                    }
                }
            }
        }
    }
}
