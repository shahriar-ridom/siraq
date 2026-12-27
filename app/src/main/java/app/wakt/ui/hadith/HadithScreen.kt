package app.wakt.ui.hadith

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.EmojiObjects
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.core.designsystem.theme.Space
import app.wakt.data.hadith.Hadith
import app.wakt.data.hadith.HadithEntry
import app.wakt.data.hadith.HadithTopicName
import app.wakt.ui.components.hideKeyboardOnDrag
import app.wakt.ui.dhikr.currentLanguage
import app.wakt.ui.dhikr.currentLocale
import app.wakt.ui.dhikr.grouped
import app.wakt.ui.navigation.ImmersiveWhile

/** One hadith opened from Today or a notification: back returns there. */
@Composable
fun HadithScreen(open: Int, onBack: () -> Unit, onAll: () -> Unit, vm: HadithViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val language = currentLanguage
    LaunchedEffect(language) { vm.setLanguage(language, open) }
    val reading = state.open
    if (reading == null) Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
    else HadithReader(reading, hadithSource(state.version), onBack, onAll)
}

/**
 * The hadith side of the reading tab. At rest it is a search field and a few common topics;
 * the list only appears once something is asked for.
 */
@Composable
fun HadithSection(vm: HadithViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val language = currentLanguage
    LaunchedEffect(language) { vm.setLanguage(language) }
    LaunchedEffect(language, state.loading) { if (!state.loading) vm.warmUp() }
    var allTopics by rememberSaveable { mutableStateOf(false) }
    val results = rememberLazyListState()
    val reading = state.open
    ImmersiveWhile(reading != null)
    val asking = state.query.isNotEmpty() || state.topic != null
    BackHandler(enabled = reading != null || asking || allTopics) {
        when {
            reading != null -> vm.close()
            asking -> vm.clear()
            else -> allTopics = false
        }
    }
    LaunchedEffect(state.query, state.topic) { if (reading == null) results.scrollToItem(0) }
    when {
        state.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        reading != null -> HadithReader(reading, hadithSource(state.version), vm::close, onAll = null)
        else -> Column(Modifier.fillMaxSize()) {
            SearchField(state.query, vm::ask, vm::clear, Modifier.padding(horizontal = Space.l, vertical = Space.xs))
            when {
                asking -> Results(state, results, vm)
                allTopics -> AllTopics(state, vm::browse) { allTopics = false }
                else -> Start(state, vm) { allTopics = true }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onClear: () -> Unit, modifier: Modifier) {
    val focus = LocalFocusManager.current
    val container = MaterialTheme.colorScheme.surfaceContainerLow
    TextField(
        value = query, onValueChange = { onQuery(it.take(60)) },
        placeholder = { Text(stringResource(R.string.hadith_search_topic)) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            if (query.isNotEmpty()) IconButton(modifier = Modifier.bouncy(), onClick = onClear) { Icon(Icons.Rounded.Clear, stringResource(R.string.duas_clear_search)) }
        },
        singleLine = true, shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = container, unfocusedContainerColor = container,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = modifier.fillMaxWidth(),
    )
}

/** A common subject: a short name of ours for one of HadeethEnc's own categories. */
private enum class Common(val topic: Int, val label: Int, val icon: ImageVector) {
    PRAYER(134, R.string.topic_prayer, Icons.Rounded.Mosque),
    FASTING(137, R.string.topic_fasting, Icons.Rounded.NightsStay),
    CHARITY(511, R.string.topic_charity, Icons.Rounded.VolunteerActivism),
    QURAN(12, R.string.topic_quran, Icons.AutoMirrored.Rounded.MenuBook),
    DUA(268, R.string.topic_dua, Icons.Rounded.Spa),
    PARENTS(273, R.string.topic_parents, Icons.Rounded.People),
    CHARACTER(282, R.string.topic_character, Icons.Rounded.Handshake),
    REPENTANCE(321, R.string.topic_repentance, Icons.Rounded.Refresh),
    MARRIAGE(191, R.string.topic_marriage, Icons.Rounded.FavoriteBorder),
    KNOWLEDGE(270, R.string.topic_knowledge, Icons.Rounded.EmojiObjects),
}

private val ListPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.m, bottom = 160.dp)

@Composable
private fun Start(state: HadithListState, vm: HadithViewModel, onAllTopics: () -> Unit) {
    val known = state.topics.associate { it.first.id to it.first }
    val common = Common.entries.filter { it.topic in known }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ListPadding), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        if (common.isNotEmpty()) {
            Text(stringResource(R.string.hadith_topics), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Space.xs, top = Space.s).semantics { heading() })
            common.chunked(2).forEach { pair ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    pair.forEach { c -> TopicTile(c, Modifier.weight(1f).fillMaxHeight()) { vm.browse(known.getValue(c.topic)) } }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
        if (state.topics.isNotEmpty()) TextButton(onClick = onAllTopics, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).bouncy()) { Text(stringResource(R.string.hadith_all_topics)) }
        Text(
            stringResource(R.string.hadith_count, state.entries.size.grouped(currentLocale)) + " · " + hadithSource(state.version),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Space.xs),
        )
    }
}

@Composable
private fun TopicTile(c: Common, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.bouncy()) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = Space.m, vertical = Space.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), modifier = Modifier.matchParentSize()) {}
                Icon(c.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Text(stringResource(c.label), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        }
    }
}

/** HadeethEnc's topics as it groups them: each main category with the ones right under it. */
@Composable
private fun AllTopics(state: HadithListState, onOpen: (HadithTopicName) -> Unit, onBack: () -> Unit) {
    val language = currentLanguage
    // Names the publisher hasn't translated yet stay out of the Bangla list; search still finds them.
    val shown = state.topics.filter { language != "bn" || it.first.bn.isNotEmpty() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        item(key = "back") { BackTitle(stringResource(R.string.hadith_all_topics), onBack) }
        shown.filter { it.first.parent == null }.forEach { (main, _) ->
            item(key = main.id) {
                Text(
                    main.name(language), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = Space.xs, top = Space.xl, bottom = Space.xs).semantics { heading() },
                )
            }
            items(shown.filter { it.first.parent == main.id }, key = { it.first.id }) { (t, n) -> TopicRow(t.name(language), n) { onOpen(t) } }
        }
    }
}

@Composable
private fun TopicRow(name: String, count: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = Space.xs, vertical = Space.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(count.grouped(currentLocale), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BackTitle(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(modifier = Modifier.bouncy(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    }
}

/** What a search or a topic holds, best first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Results(state: HadithListState, listState: LazyListState, vm: HadithViewModel) {
    val language = currentLanguage
    val found = state.found
    LazyColumn(Modifier.fillMaxSize().hideKeyboardOnDrag(), state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(Space.s)) {
        state.topic?.let { t -> item(key = "topic") { BackTitle(t.name(language), vm::clear) } }
        if (state.foundTopics.isNotEmpty()) item(key = "topics") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                state.foundTopics.forEach { t ->
                    Surface(onClick = { vm.browse(t) }, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.bouncy()) {
                        Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = Space.s), contentAlignment = Alignment.Center) {
                            Text(t.name(language), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        if (found == null) {
            item(key = "looking") { Box(Modifier.fillMaxWidth().padding(Space.xxl), Alignment.Center) { CircularProgressIndicator() } }
            return@LazyColumn
        }
        item(key = "count") {
            Text(
                if (found.isEmpty()) stringResource(R.string.hadith_none) else stringResource(R.string.hadith_count, found.size.grouped(currentLocale)),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Space.xs, top = Space.xs).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        items(found, key = { it.ref.id }) { HadithRow(it) { vm.open(it.ref.id) } }
        if (found.isNotEmpty()) item(key = "source") {
            Text(hadithSource(state.version), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Space.xs))
        }
    }
}

@Composable
private fun HadithRow(entry: HadithEntry, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().bouncy()) {
        Text(entry.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(Space.l))
    }
}

@Composable
private fun HadithReader(hadith: Hadith, source: String, onBack: () -> Unit, onAll: (() -> Unit)?) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(modifier = Modifier.bouncy(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.hadith_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(modifier = Modifier.bouncy(), onClick = { shareHadith(context, hadith, source) }) { Icon(Icons.Rounded.Share, stringResource(R.string.dua_share)) }
            if (onAll != null) IconButton(modifier = Modifier.bouncy(), onClick = onAll) { Icon(Icons.Rounded.Search, stringResource(R.string.hadith_search)) }
        }
        HadithBody(hadith, source)
        if (hadith.explanation.isNotBlank()) Section(stringResource(R.string.hadith_explanation), hadith.explanation)
        if (hadith.benefits.isNotBlank()) Section(stringResource(R.string.hadith_benefits), hadith.benefits)
        TextButton(modifier = Modifier.bouncy(), onClick = { runCatching { uri.openUri(hadith.url) } }) { Text(stringResource(R.string.hadith_open_source)) }
    }
}

@Composable
private fun Section(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
