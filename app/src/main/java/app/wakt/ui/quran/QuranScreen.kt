package app.wakt.ui.quran

import app.wakt.core.designsystem.motion.springItem
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.ui.components.LocalSharedScopes
import app.wakt.ui.components.SharedScopes
import app.wakt.ui.components.sharedKey
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.rounded.MoreVert
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import app.wakt.ui.components.hideKeyboardOnDrag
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.wakt.R
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.quran.Ayah
import app.wakt.data.quran.DownloadStatus
import app.wakt.data.quran.PlaybackState
import app.wakt.data.quran.SurahInfo
import app.wakt.ui.components.rimBorder
import app.wakt.ui.components.sheetElevation
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

private const val BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"

/** Arabic needs room above and below for its marks, and reads better a size up from body text. */
private val ArabicStyle = app.wakt.core.designsystem.theme.QuranAyahStyle

/** Clears the floating toolbar at the bottom of every tab. */
private val ToolbarClearance = 104.dp

/** A number in the app language's digits (১২৩ in Bangla). */
private fun Int.digits(locale: Locale): String = String.format(locale, "%d", this)

/** Bangla digits typed into search mean the same as Latin ones. */
private fun String.latinDigits(): String = map { c -> if (c in '০'..'৯') '0' + (c - '০') else c }.joinToString("")

/** Player commands, shared by the bar on the list and in the reader. */
private class PlayerActions(
    val onToggle: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onStop: () -> Unit,
    val onOpenPlaying: () -> Unit,
)

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun QuranScreen(openSurah: Int? = null, onOpened: () -> Unit = {}, vm: QuranViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Opened from a link (e.g. Friday's Al-Kahf): wait for the surah list, then open the reader.
    LaunchedEffect(openSurah, state.surahs.isNotEmpty()) {
        val surah = openSurah?.let { n -> state.surahs.firstOrNull { it.number == n } } ?: return@LaunchedEffect
        if (state.open?.number != surah.number) vm.openSurah(surah)
        onOpened()
    }
    val playback by vm.playback.collectAsStateWithLifecycle()
    val downloads by vm.downloadStatus.collectAsStateWithLifecycle()
    val queue by vm.downloadQueue.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    // The progress notification needs this on Android 13+; downloads run either way.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val askForNotifications = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    var confirmAll by remember { mutableStateOf(false) }
    LaunchedEffect(locale.language) { vm.setLanguage(locale.language) }
    val actions = remember(vm) { PlayerActions(vm::togglePlay, vm::next, vm::previous, vm::stopAudio, vm::openPlaying) }
    var confirmDelete by remember { mutableStateOf<SurahInfo?>(null) }
    val onDownloadTap: (SurahInfo) -> Unit = { surah ->
        when (downloads[surah.number]) {
            null -> { askForNotifications(); vm.download(surah.number) }
            DownloadStatus.Queued, is DownloadStatus.Downloading -> vm.cancelDownload(surah.number)
            DownloadStatus.Downloaded -> confirmDelete = surah
        }
    }

    Box(Modifier.fillMaxSize()) {
        val open = state.open
        // Reading is focus time: the app toolbar steps aside while a surah is open.
        app.wakt.ui.navigation.ImmersiveWhile(open != null)
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val motion = MaterialTheme.motionScheme
        androidx.compose.animation.SharedTransitionLayout {
        androidx.compose.animation.AnimatedContent(
            targetState = open,
            contentKey = { it?.number },
            transitionSpec = {
                androidx.compose.animation.fadeIn(motion.defaultEffectsSpec()) togetherWith
                    androidx.compose.animation.fadeOut(motion.fastEffectsSpec())
            },
            label = "quranPane",
        ) { open ->
        androidx.compose.runtime.CompositionLocalProvider(LocalSharedScopes provides SharedScopes(this@SharedTransitionLayout, this)) {
        if (open == null) {
            SurahList(
                state, downloads, queue.size, locale, listState = listState,
                onOpen = { vm.openSurah(it) }, onResume = vm::resume, onRetry = vm::loadList, onDownloadTap = onDownloadTap,
                onDownloadAll = { confirmAll = true }, onCancelAll = vm::cancelAllDownloads,
            )
        } else {
            BackHandler(onBack = vm::closeSurah)
            Reader(
                surah = open, state = state, playback = playback, locale = locale,
                download = downloads[open.number], onDownloadTap = { onDownloadTap(open) },
                onBack = vm::closeSurah, onRetry = vm::retrySurah, onPlayAyah = vm::playAyah, onVisibleAyah = vm::markRead,
            )
        }
        }
        }
        }

        AnimatedVisibility(
            visible = playback.active,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = if (open != null) 16.dp else ToolbarClearance),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            // On the list, or while reading another surah, the bar names what is playing and opens it.
            PlayerBar(playback, showSurah = open?.number != playback.surah, actions)
        }
    }

    if (confirmAll) {
        val remaining = state.surahs.count { downloads[it.number] != DownloadStatus.Downloaded }
        AlertDialog(
            onDismissRequest = { confirmAll = false },
            title = { Text(stringResource(R.string.quran_download_all_title)) },
            text = { Text(stringResource(R.string.quran_download_all_body, remaining)) },
            confirmButton = {
                TextButton(modifier = Modifier.bouncy(), onClick = { confirmAll = false; askForNotifications(); vm.downloadAll() }) { Text(stringResource(R.string.quran_download_all_confirm)) }
            },
            dismissButton = { TextButton(modifier = Modifier.bouncy(), onClick = { confirmAll = false }) { Text(stringResource(R.string.cancel_label)) } },
        )
    }

    confirmDelete?.let { surah ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.quran_delete_title, surah.displayName)) },
            text = { Text(stringResource(R.string.quran_delete_body)) },
            confirmButton = { TextButton(modifier = Modifier.bouncy(), onClick = { confirmDelete = null; vm.deleteDownload(surah.number) }) { Text(stringResource(R.string.quran_delete)) } },
            dismissButton = { TextButton(modifier = Modifier.bouncy(), onClick = { confirmDelete = null }) { Text(stringResource(R.string.cancel_label)) } },
        )
    }
}

@Composable
private fun SurahList(
    state: QuranState,
    downloads: Map<Int, DownloadStatus>,
    queued: Int,
    locale: Locale,
    onOpen: (SurahInfo) -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDownloadTap: (SurahInfo) -> Unit,
    onDownloadAll: () -> Unit,
    onCancelAll: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val filtered = remember(state.surahs, query) {
        val q = query.trim().latinDigits()
        if (q.isEmpty()) state.surahs
        else state.surahs.filter { s ->
            s.number.toString() == q || s.englishName.contains(q, ignoreCase = true) || s.meaning.contains(q, ignoreCase = true) ||
                s.displayName.contains(q, ignoreCase = true) || s.displayMeaning.contains(q, ignoreCase = true) || s.arabicName.contains(q)
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().hideKeyboardOnDrag(),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = insets.calculateTopPadding() + 8.dp, bottom = 220.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Stable keys: the Continue card disappears once you type, and an unkeyed search field would
        // then be recreated at its new index, dropping focus and closing the keyboard.
        val allSaved = state.surahs.isNotEmpty() && state.surahs.all { downloads[it.number] == DownloadStatus.Downloaded }
        item(key = "title") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.quran_title), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                if (state.surahs.isNotEmpty()) QuranOverflow(state.storageLabel, downloading = queued > 0, allSaved = allSaved, onDownloadAll = onDownloadAll, onCancelAll = onCancelAll)
            }
        }
        val last = state.lastPosition
        val lastSurah = last?.let { p -> state.surahs.firstOrNull { it.number == p.surah } }
        if (last != null && lastSurah != null && query.isBlank()) {
            item(key = "continue") { ContinueCard(lastSurah, last.ayah, onResume) }
        }
        item(key = "search") {
            androidx.compose.material3.TextField(
                value = query, onValueChange = { query = it.take(40) },
                placeholder = { Text(stringResource(R.string.quran_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(modifier = Modifier.bouncy(), onClick = { query = "" }) { Icon(Icons.Rounded.Clear, stringResource(R.string.duas_clear_search)) }
                },
                singleLine = true, shape = androidx.compose.foundation.shape.CircleShape,
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
        // The queue only earns a row while it is running; otherwise it lives in the overflow.
        if (queued > 0) {
            item(key = "offline") {
                OfflineRow(
                    label = if (queued > 0) stringResource(R.string.quran_dl_queue, queued) else state.storageLabel,
                    downloading = queued > 0, allSaved = allSaved, onDownloadAll = onDownloadAll, onCancelAll = onCancelAll,
                )
            }
        }
        when {
            state.loadingList -> items(8, key = { "skeleton-$it" }) { app.wakt.ui.components.SurahRowSkeleton() }
            state.listFailed -> item(key = "error") { ErrorBlock(onRetry) }
            else -> items(filtered, key = { it.number }) { surah ->
                Box(springItem()) {
                    SurahRow(surah, locale, downloads[surah.number], onClick = { onOpen(surah) }, onDownloadTap = { onDownloadTap(surah) })
                }
            }
        }
    }
}

/** Offline controls behind the title's overflow: storage used, then Download all or Cancel. */
@Composable
private fun QuranOverflow(storage: String?, downloading: Boolean, allSaved: Boolean, onDownloadAll: () -> Unit, onCancelAll: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(modifier = Modifier.bouncy(), onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more)) }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            storage?.let { androidx.compose.material3.DropdownMenuItem(text = { Text(it, style = MaterialTheme.typography.bodySmall) }, onClick = {}, enabled = false) }
            when {
                downloading -> androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.quran_cancel_all)) },
                    leadingIcon = { Icon(Icons.Rounded.Close, null) },
                    onClick = { open = false; onCancelAll() },
                )
                !allSaved -> androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(R.string.quran_download_all)) },
                    leadingIcon = { Icon(Icons.Rounded.Download, null) },
                    onClick = { open = false; onDownloadAll() },
                )
            }
        }
    }
}

/** Storage used or the queue size, with "Download all" or "Cancel downloads" beside it. */
@Composable
private fun OfflineRow(label: String?, downloading: Boolean, allSaved: Boolean, onDownloadAll: () -> Unit, onCancelAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label.orEmpty(), style = WaktTheme.numerals.tooltip, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        when {
            downloading -> TextButton(modifier = Modifier.bouncy(), onClick = onCancelAll) {
                Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.quran_cancel_all))
            }
            !allSaved -> TextButton(modifier = Modifier.bouncy(), onClick = onDownloadAll) {
                Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.quran_download_all))
            }
        }
    }
}

@Composable
private fun ContinueCard(surah: SurahInfo, ayah: Int, onClick: () -> Unit) {
    Card(modifier = Modifier.bouncy(), 
        onClick = onClick, shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.AutoMirrored.Rounded.MenuBook, null, Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.quran_continue), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.quran_continue_at, surah.displayName, ayah), style = MaterialTheme.typography.titleLarge)
            }
            Text(surah.arabicName.shortArabicName(), style = app.wakt.core.designsystem.theme.ArabicLabelStyle, maxLines = 1)
        }
    }
}

@Composable
private fun SurahRow(surah: SurahInfo, locale: Locale, status: DownloadStatus?, onClick: () -> Unit, onDownloadTap: () -> Unit) {
    Surface(modifier = Modifier.bouncy(), onClick = onClick, shape = MaterialTheme.shapes.large, color = Color.Transparent) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(surah.number, locale, active = false)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(surah.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.sharedKey("surah-name-${surah.number}"))
                Text(
                    "${surah.displayMeaning} · ${stringResource(R.string.quran_ayahs, surah.ayahCount)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(surah.arabicName.shortArabicName(), style = app.wakt.core.designsystem.theme.ArabicLabelStyle, color = MaterialTheme.colorScheme.primary, maxLines = 1, modifier = Modifier.sharedKey("surah-ar-${surah.number}"))
            DownloadButton(status, onDownloadTap)
        }
    }
}

/** Download, queued or progress (tap to cancel), or downloaded (tap to remove), in one 48 dp target. */
@Composable
private fun DownloadButton(status: DownloadStatus?, onClick: () -> Unit) {
    when (status) {
        null -> IconButton(modifier = Modifier.bouncy(), onClick = onClick) {
            Icon(Icons.Rounded.Download, stringResource(R.string.quran_download), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        }
        DownloadStatus.Queued -> IconButton(modifier = Modifier.bouncy(), onClick = onClick) {
            Icon(Icons.Rounded.Schedule, stringResource(R.string.quran_queued), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        is DownloadStatus.Downloading -> {
            val cd = stringResource(R.string.quran_downloading, (status.progress * 100).toInt())
            Box(Modifier.size(48.dp).clickable(onClick = onClick).semantics { contentDescription = cd }, Alignment.Center) {
                if (status.progress <= 0f) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                else CircularProgressIndicator(progress = { status.progress }, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                Icon(Icons.Rounded.Close, null, Modifier.size(12.dp))
            }
        }
        DownloadStatus.Downloaded -> IconButton(modifier = Modifier.bouncy(), onClick = onClick) {
            Icon(Icons.Rounded.DownloadDone, stringResource(R.string.quran_downloaded), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** "سُورَةُ ٱلْفَاتِحَةِ" reads as "ٱلْفَاتِحَةِ" in lists: the word "surah" repeats 114 times otherwise. */
private fun String.shortArabicName(): String = substringAfter(' ', this)

@Composable
private fun NumberBadge(n: Int, locale: Locale, active: Boolean) {
    val bg by animateColorAsState(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh, label = "badge")
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Box(Modifier.size(40.dp).background(bg, MaterialTheme.shapes.small), Alignment.Center) {
        Text(n.digits(locale), style = WaktTheme.numerals.tooltip, color = fg)
    }
}

@Composable
private fun ErrorBlock(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.quran_load_failed), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        FilledTonalButton(modifier = Modifier.bouncy(), onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun Reader(
    surah: SurahInfo,
    state: QuranState,
    playback: PlaybackState,
    locale: Locale,
    download: DownloadStatus?,
    onDownloadTap: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayAyah: (Int) -> Unit,
    onVisibleAyah: (Int) -> Unit,
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val listState = rememberLazyListState()
    val playingHere = playback.active && playback.surah == surah.number
    // Header takes the first item, so ayah N sits at list index N.
    LaunchedEffect(surah.number, state.ayahs.isNotEmpty()) {
        if (state.ayahs.isNotEmpty() && state.startAyah > 1) listState.scrollToItem(state.startAyah.coerceAtMost(state.ayahs.size))
    }
    LaunchedEffect(playingHere, playback.index, state.ayahs.isNotEmpty()) {
        if (playingHere && state.ayahs.isNotEmpty()) listState.animateScrollToItem(playback.index + 1)
    }
    LaunchedEffect(listState, state.ayahs.size) {
        snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().collect { i ->
            if (state.ayahs.isNotEmpty()) onVisibleAyah(i.coerceIn(1, state.ayahs.size))
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 120.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ReaderHeader(surah, state.edition, locale, download, onDownloadTap, onBack, canListen = state.ayahs.isNotEmpty() && !playingHere, onListen = { onPlayAyah(0) })
        }
        when {
            state.loadingSurah -> items(4) { app.wakt.ui.components.AyahSkeleton(Modifier.padding(vertical = 12.dp)) }
            state.surahFailed -> item { ErrorBlock(onRetry) }
            else -> itemsIndexed(state.ayahs, key = { _, a -> a.numberInSurah }) { index, ayah ->
                val active = playingHere && index == playback.index
                AyahItem(ayah, locale, active = active, playing = active && playback.playing) { onPlayAyah(index) }
            }
        }
    }
}

@Composable
private fun ReaderHeader(
    surah: SurahInfo,
    edition: app.wakt.data.quran.TranslationEdition?,
    locale: Locale,
    download: DownloadStatus?,
    onDownloadTap: () -> Unit,
    onBack: () -> Unit,
    canListen: Boolean,
    onListen: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(modifier = Modifier.bouncy(), onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(surah.displayName, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.sharedKey("surah-name-${surah.number}"))
                Text(
                    "${surah.displayMeaning} · ${stringResource(R.string.quran_ayahs, surah.ayahCount)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            DownloadButton(download, onDownloadTap)
            if (canListen) {
                FilledTonalButton(modifier = Modifier.bouncy(), onClick = onListen) {
                    Icon(Icons.Rounded.Headphones, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.quran_listen))
                }
            }
        }
        Text(
            surah.arabicName, style = app.wakt.core.designsystem.theme.QuranTitleStyle, color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 24.dp).wrapContentWidth().sharedKey("surah-ar-${surah.number}"),
        )
        if (surah.number != 1 && surah.number != 9) {
            Text(BASMALA, style = ArabicStyle.copy(textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
        }
        Text(
            stringResource(R.string.quran_reciter), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        edition?.let {
            Text(
                stringResource(R.string.quran_translation_credit, it.publisher, app.wakt.ui.dhikr.localizeDigits(it.version, locale.language), it.source),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun AyahItem(ayah: Ayah, locale: Locale, active: Boolean, playing: Boolean, onPlay: () -> Unit) {
    val bg by animateColorAsState(
        if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
        androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
        label = "ayahBg",
    )
    // The ayah number rides inline as the mushaf's end-of-ayah mark, so the text leads.
    val marker = " \uFD3F" + ayah.numberInSurah.toArabicIndic() + "\uFD3E"
    Column(Modifier.fillMaxWidth().background(bg, MaterialTheme.shapes.large).padding(horizontal = 4.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(ayah.arabic + marker, style = ArabicStyle.copy(color = MaterialTheme.colorScheme.onSurface), modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(ayah.translation, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (ayah.notes.isNotBlank()) AyahNotes(ayah.notes)
            }
            IconButton(modifier = Modifier.bouncy(), onClick = onPlay) {
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playing) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play_ayah, ayah.numberInSurah),
                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
    }
}

/** The translator's notes, folded away until asked for; the numbers in the translation point here. */
@Composable
private fun AyahNotes(notes: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(modifier = Modifier.bouncy(), contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp), onClick = { open = !open }) {
        Text(stringResource(if (open) R.string.quran_notes_hide else R.string.quran_notes_show))
    }
    AnimatedVisibility(visible = open) {
        Text(notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Int.toArabicIndic(): String = toString().map { '\u0660' + (it - '0') }.joinToString("")

@Composable
private fun PlayerBar(playback: PlaybackState, showSurah: Boolean, actions: PlayerActions) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp, shadowElevation = 6.dp, border = rimBorder(), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f).padding(start = 8.dp)
                    .then(if (showSurah) Modifier.clickable(onClick = actions.onOpenPlaying) else Modifier),
            ) {
                when {
                    playback.failed -> Text(stringResource(R.string.quran_audio_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    showSurah -> Text(
                        stringResource(R.string.quran_now_playing_in, playback.surahName, playback.index + 1, playback.total),
                        style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    else -> Text(stringResource(R.string.quran_now_playing, playback.index + 1, playback.total), style = WaktTheme.numerals.xpDelta)
                }
            }
            IconButton(modifier = Modifier.bouncy(), onClick = actions.onPrevious, enabled = playback.index > 0) { Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous_ayah)) }
            FilledIconButton(modifier = Modifier.bouncy(), onClick = actions.onToggle) {
                if (playback.buffering && playback.playing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Icon(if (playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (playback.playing) R.string.cd_pause else R.string.cd_play))
            }
            IconButton(modifier = Modifier.bouncy(), onClick = actions.onNext, enabled = playback.index < playback.total - 1) { Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next_ayah)) }
            IconButton(modifier = Modifier.bouncy(), onClick = actions.onStop) { Icon(Icons.Rounded.Close, stringResource(R.string.cd_stop)) }
        }
    }
}

