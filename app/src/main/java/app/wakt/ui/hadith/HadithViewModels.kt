package app.wakt.ui.hadith

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.dhikr.DuaRepository
import app.wakt.data.hadith.Hadith
import app.wakt.data.hadith.HadithEntry
import app.wakt.data.hadith.HadithRepository
import app.wakt.data.hadith.HadithTopicName
import app.wakt.domain.hadith.HadithReason
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class HadithCardItem(val hadith: Hadith, val reason: HadithReason)

/** The Today card's hadiths; empty (and the card hidden) while none are bundled. */
data class HadithDeck(val cards: List<HadithCardItem> = emptyList(), val version: String = "", val date: LocalDate? = null)

@HiltViewModel
class HadithDeckViewModel @Inject constructor(private val repository: HadithRepository, private val clock: Clock) : ViewModel() {
    private val language = MutableStateFlow<String?>(null)
    private val today = flow { while (true) { emit(LocalDate.now(clock)); delay(60_000) } }.distinctUntilChanged()

    /** Chosen once a day, so the cards don't reshuffle under a thumb when a deed is logged. */
    val state: StateFlow<HadithDeck> = combine(today, language) { date, lang ->
        if (lang == null) return@combine HadithDeck()
        val cards = repository.deck(date, lang).mapNotNull { p -> repository.hadith(p.id, lang)?.let { HadithCardItem(it, p.reason) } }
        HadithDeck(cards, repository.edition(lang)?.version.orEmpty(), date)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HadithDeck())

    fun setLanguage(tag: String) { language.value = tag }
}

data class HadithListState(
    val loading: Boolean = true,
    val entries: List<HadithEntry> = emptyList(),
    val topics: List<HadithTopicName> = emptyList(),
    val version: String = "",
    /** Null on the list; set while reading. */
    val open: Hadith? = null,
)

@HiltViewModel
class HadithViewModel @Inject constructor(private val repository: HadithRepository) : ViewModel() {
    private val _state = MutableStateFlow(HadithListState())
    val state: StateFlow<HadithListState> = _state
    private var language = ""
    private var job: Job? = null

    /** Loads the list in [tag]; a hadith that is open is reopened in it. */
    fun setLanguage(tag: String, first: Int) {
        if (tag == language) return
        val reopen = if (language.isEmpty()) first else _state.value.open?.id ?: 0
        language = tag
        viewModelScope.launch {
            val entries = repository.entries(tag)
            val topics = repository.topics()
            val version = repository.edition(tag)?.version.orEmpty()
            val open = if (reopen != 0) repository.hadith(reopen, tag) else null
            _state.value = HadithListState(loading = false, entries = entries, topics = topics, version = version, open = open)
        }
    }

    fun open(id: Int) {
        job?.cancel()
        job = viewModelScope.launch { repository.hadith(id, language)?.let { h -> _state.update { it.copy(open = h) } } }
    }

    fun close() { job?.cancel(); _state.update { it.copy(open = null) } }
}

/** Entries under [topic] (all when null) whose title or number matches [query]. */
fun List<HadithEntry>.search(query: String, topic: Int?): List<HadithEntry> {
    val words = DuaRepository.normalize(query.trim()).split(' ').filter { it.isNotBlank() }
    return filter { e -> (topic == null || topic in e.ref.topics) && words.all { it in e.searchable || it == e.ref.id.toString() } }
}
