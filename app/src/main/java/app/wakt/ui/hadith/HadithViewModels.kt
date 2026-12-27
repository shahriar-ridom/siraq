package app.wakt.ui.hadith

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.hadith.Hadith
import app.wakt.data.hadith.HadithEntry
import app.wakt.data.hadith.HadithRepository
import app.wakt.data.hadith.HadithTopicName
import app.wakt.domain.hadith.HadithReason
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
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
    /** Topics that hold at least one hadith in this language, with how many. */
    val topics: List<Pair<HadithTopicName, Int>> = emptyList(),
    val version: String = "",
    val query: String = "",
    /** The topic being browsed, or null. */
    val topic: HadithTopicName? = null,
    /** What the query or the topic holds; null while nothing is asked for, or while looking. */
    val found: List<HadithEntry>? = null,
    /** Topics whose own names fit the query. */
    val foundTopics: List<HadithTopicName> = emptyList(),
    /** Null on the list; set while reading. */
    val open: Hadith? = null,
)

@HiltViewModel
class HadithViewModel @Inject constructor(private val repository: HadithRepository) : ViewModel() {
    private val _state = MutableStateFlow(HadithListState())
    val state: StateFlow<HadithListState> = _state
    private var language = ""
    private var opening: Job? = null
    private var looking: Job? = null

    /** Loads the list in [tag]; a hadith that is open is reopened in it, and a search run again. */
    fun setLanguage(tag: String, first: Int = 0) {
        if (tag == language) return
        val before = _state.value
        val reopen = if (language.isEmpty()) first else before.open?.id ?: 0
        language = tag
        viewModelScope.launch {
            val entries = repository.entries(tag)
            val sizes = HashMap<Int, Int>()
            entries.forEach { e -> e.ref.topics.forEach { sizes.merge(it, 1, Int::plus) } }
            val topics = repository.topics().mapNotNull { t -> sizes[t.id]?.let { t to it } }
            val open = if (reopen != 0) repository.hadith(reopen, tag) else null
            _state.value = HadithListState(
                loading = false, entries = entries, topics = topics, version = repository.edition(tag)?.version.orEmpty(),
                query = before.query, topic = before.topic, open = open,
            )
            look()
        }
    }

    /** Builds the search while the person is still choosing a word, so the first answer is quick. */
    fun warmUp() { viewModelScope.launch { repository.search(language) } }

    fun ask(query: String) { _state.update { it.copy(query = query, topic = null) }; look() }

    /** Shows everything the publisher files under [topic]. */
    fun browse(topic: HadithTopicName) { _state.update { it.copy(query = "", topic = topic) }; look() }

    fun clear() { looking?.cancel(); _state.update { it.copy(query = "", topic = null, found = null, foundTopics = emptyList()) } }

    private fun look() {
        looking?.cancel()
        val s = _state.value
        val topic = s.topic
        when {
            topic != null -> _state.update { st -> st.copy(found = st.entries.filter { topic.id in it.ref.topics }, foundTopics = emptyList()) }
            s.query.isBlank() -> _state.update { it.copy(found = null, foundTopics = emptyList()) }
            else -> looking = viewModelScope.launch {
                // Wait for a pause in the typing.
                delay(180)
                val result = withContext(Dispatchers.Default) { repository.search(language)?.search(s.query) } ?: return@launch
                val entries = s.entries.associateBy { it.ref.id }
                val names = s.topics.associate { it.first.id to it.first }
                _state.update { it.copy(found = result.hadiths.mapNotNull(entries::get), foundTopics = result.topics.mapNotNull(names::get)) }
            }
        }
    }

    fun open(id: Int) {
        opening?.cancel()
        opening = viewModelScope.launch { repository.hadith(id, language)?.let { h -> _state.update { it.copy(open = h) } } }
    }

    fun close() { opening?.cancel(); _state.update { it.copy(open = null) } }
}
