package app.wakt.ui.hadith

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.data.hadith.Hadith
import app.wakt.data.hadith.HadithEntry
import app.wakt.ui.components.hideKeyboardOnDrag
import app.wakt.ui.dhikr.currentLanguage
import app.wakt.ui.dhikr.currentLocale
import app.wakt.ui.dhikr.grouped

/** Every bundled hadith: search, the source's own topics, and each one with its explanation. */
@Composable
fun HadithScreen(open: Int, onBack: () -> Unit, vm: HadithViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val language = currentLanguage
    LaunchedEffect(language) { vm.setLanguage(language, open) }
    val listState = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf<Int?>(null) }
    val reading = state.open
    // Opened from the card or a notification, back returns there; from the list, to the list.
    var fromList by rememberSaveable { mutableStateOf(open == 0) }
    val back = { if (reading != null && fromList) vm.close() else onBack() }
    BackHandler(onBack = back)
    when {
        state.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        reading != null -> HadithReader(reading, hadithSource(state.version), back, onAll = { fromList = true; vm.close() })
        else -> HadithList(
            state, query, { query = it }, topic, { topic = it }, listState, onBack = onBack,
            onOpen = { fromList = true; vm.open(it) },
        )
    }
}

@Composable
private fun HadithList(
    state: HadithListState,
    query: String,
    onQuery: (String) -> Unit,
    topic: Int?,
    onTopic: (Int?) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val focus = LocalFocusManager.current
    val language = currentLanguage
    val shown = remember(state.entries, query, topic) { state.entries.search(query, topic) }
    LazyColumn(
        Modifier.fillMaxSize().hideKeyboardOnDrag(),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(modifier = Modifier.bouncy(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                Text(stringResource(R.string.hadith_title), style = MaterialTheme.typography.headlineLarge)
            }
        }
        item(key = "search") {
            OutlinedTextField(
                value = query, onValueChange = { onQuery(it.take(60)) },
                placeholder = { Text(stringResource(R.string.hadith_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(modifier = Modifier.bouncy(), onClick = { onQuery("") }) { Icon(Icons.Rounded.Clear, stringResource(R.string.duas_clear_search)) }
                },
                singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "topics") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.topics, key = { it.id }) { t ->
                    FilterChip(selected = topic == t.id, onClick = { onTopic(if (topic == t.id) null else t.id) }, label = { Text(if (language == "bn") t.bn else t.en) })
                }
            }
        }
        item(key = "count") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.hadith_count, shown.size.grouped(currentLocale)), style = MaterialTheme.typography.labelMedium)
                Text(hadithSource(state.version), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(shown, key = { it.ref.id }) { HadithRow(it) { onOpen(it.ref.id) } }
    }
}

@Composable
private fun HadithRow(entry: HadithEntry, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().bouncy()) {
        Text(entry.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun HadithReader(hadith: Hadith, source: String, onBack: () -> Unit, onAll: () -> Unit) {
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
            TextButton(modifier = Modifier.bouncy(), onClick = onAll) { Text(stringResource(R.string.hadith_all)) }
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
