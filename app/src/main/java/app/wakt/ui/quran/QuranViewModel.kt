package app.wakt.ui.quran

import android.text.format.Formatter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.R
import app.wakt.core.i18n.L10n
import app.wakt.data.quran.Ayah
import app.wakt.data.quran.DownloadStatus
import app.wakt.data.quran.PlaybackState
import app.wakt.data.quran.QuranDownloads
import app.wakt.data.quran.QuranFiles
import app.wakt.data.quran.QuranRepository
import app.wakt.data.quran.ReadingPosition
import app.wakt.data.quran.RecitationPlayer
import app.wakt.data.quran.SurahInfo
import app.wakt.data.quran.TranslationEdition
import app.wakt.data.quran.localized
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class QuranState(
    val surahs: List<SurahInfo> = emptyList(),
    val loadingList: Boolean = true,
    val listFailed: Boolean = false,
    val lastPosition: ReadingPosition? = null,
    /** Null on the surah list; set while reading. */
    val open: SurahInfo? = null,
    /** Ayah to bring into view when a surah opens (1-based). */
    val startAyah: Int = 1,
    val ayahs: List<Ayah> = emptyList(),
    /** Whose translation is on screen, for the credit line. */
    val edition: TranslationEdition? = null,
    val loadingSurah: Boolean = false,
    val surahFailed: Boolean = false,
    /** "Offline: 3 surahs · 42 MB", or null when nothing is downloaded. */
    val storageLabel: String? = null,
)

@HiltViewModel
class QuranViewModel @Inject constructor(
    private val repository: QuranRepository,
    private val player: RecitationPlayer,
    private val downloads: QuranDownloads,
    private val files: QuranFiles,
) : ViewModel() {
    private val _state = MutableStateFlow(QuranState())
    val state: StateFlow<QuranState> = _state.asStateFlow()

    /** Lives in the recitation service: keeps playing when this screen or the app is closed. */
    val playback: StateFlow<PlaybackState> = player.state

    val downloadStatus: StateFlow<Map<Int, DownloadStatus>> = downloads.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private var raw: List<SurahInfo> = emptyList()
    private var language = ""
    private var surahJob: Job? = null

    init {
        player.connect()
        loadList()
        viewModelScope.launch { repository.lastPosition.collect { p -> _state.update { it.copy(lastPosition = p) } } }
        viewModelScope.launch {
            downloads.status.map { m -> m.count { it.value == DownloadStatus.Downloaded } }.collect { count ->
                val label = if (count == 0) null else withContext(Dispatchers.IO) {
                    L10n.context.resources.getQuantityString(R.plurals.quran_offline_storage, count, count, Formatter.formatShortFileSize(L10n.context, files.audioBytes()))
                }
                _state.update { it.copy(storageLabel = label) }
            }
        }
    }

    fun loadList() {
        _state.update { it.copy(loadingList = true, listFailed = false) }
        viewModelScope.launch {
            val list = runCatching { repository.surahs() }.getOrNull()
            raw = list.orEmpty()
            _state.update { it.copy(surahs = localize(raw), loadingList = false, listFailed = list == null) }
        }
    }

    private fun localize(list: List<SurahInfo>): List<SurahInfo> = list.map { it.localized() }

    /** The app language picks the translation and names; a switch while reading reloads the open surah. */
    fun setLanguage(tag: String) {
        if (tag == language) return
        val changed = language.isNotEmpty()
        language = tag
        if (!changed) return
        val surahs = localize(raw)
        _state.update { s -> s.copy(surahs = surahs, open = s.open?.let { o -> surahs.firstOrNull { it.number == o.number } ?: o }) }
        _state.value.open?.let { openSurah(it, _state.value.startAyah) }
    }

    fun openSurah(surah: SurahInfo, startAyah: Int = 1) {
        _state.update { it.copy(open = surah, startAyah = startAyah, ayahs = emptyList(), loadingSurah = true, surahFailed = false) }
        surahJob?.cancel()
        surahJob = viewModelScope.launch {
            val ayahs = runCatching { repository.surah(surah.number, language) }.getOrNull()
            val edition = runCatching { repository.edition(language) }.getOrNull()
            _state.update { it.copy(ayahs = ayahs.orEmpty(), edition = edition, loadingSurah = false, surahFailed = ayahs == null) }
            repository.savePosition(ReadingPosition(surah.number, startAyah))
        }
    }

    fun resume() {
        val p = _state.value.lastPosition ?: return
        val surah = _state.value.surahs.firstOrNull { it.number == p.surah } ?: return
        openSurah(surah, p.ayah)
    }

    /** Opens the surah that is playing, at the ayah being recited. */
    fun openPlaying() {
        val p = playback.value
        val surah = _state.value.surahs.firstOrNull { it.number == p.surah } ?: return
        openSurah(surah, p.index + 1)
    }

    fun retrySurah() { _state.value.open?.let { openSurah(it, _state.value.startAyah) } }

    /** Back to the list. Recitation keeps playing; the player bar stays on the list. */
    fun closeSurah() {
        surahJob?.cancel()
        _state.update { it.copy(open = null, ayahs = emptyList()) }
    }

    /** Called as the reader scrolls, so "Continue reading" lands on the last ayah in view. */
    fun markRead(ayah: Int) {
        val surah = _state.value.open ?: return
        viewModelScope.launch { repository.savePosition(ReadingPosition(surah.number, ayah)) }
    }

    fun playAyah(index: Int) {
        val s = _state.value
        val surah = s.open ?: return
        val p = playback.value
        if (p.surah == surah.number && p.index == index && !p.failed) player.toggle()
        else player.play(surah.number, surah.displayName, s.ayahs, index, L10n.str(R.string.quran_reciter_name)) { ayah ->
            L10n.str(R.string.quran_continue_at, surah.displayName, ayah)
        }
    }

    fun togglePlay() = player.toggle()
    fun next() = player.next()
    fun previous() = player.previous()
    fun stopAudio() = player.stop()

    /** Surahs waiting or downloading, for the "N left" line and the Cancel button. */
    val downloadQueue: StateFlow<List<Int>> = downloads.queue

    fun download(surah: Int) = downloads.download(surah)
    fun cancelDownload(surah: Int) = downloads.cancel(surah)
    fun downloadAll() = downloads.downloadAll()
    fun cancelAllDownloads() = downloads.cancelAll()

    fun deleteDownload(surah: Int) {
        // The queue points at the files about to go; stop rather than fail mid-ayah.
        if (playback.value.surah == surah) player.stop()
        downloads.delete(surah)
    }
}
