package app.wakt.data.hadith

import android.content.Context
import app.wakt.BuildConfig
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.IbadahRepository
import app.wakt.domain.day.DayGuide
import app.wakt.domain.hadith.HadithGuide
import app.wakt.domain.hadith.HadithPick
import app.wakt.domain.hadith.HadithSearch
import app.wakt.domain.hadith.SearchTopic
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** The bundled hadiths, and which of them today offers. Everything here stays on the phone. */
@Singleton
class HadithRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val ibadah: IbadahRepository,
    private val preferences: UserPreferencesRepository,
) {
    /**
     * Null while no hadith files are bundled; the card, the section and the reminder then stay
     * hidden. Debug builds fall back to placeholder cards, so the screens can be tried.
     */
    private val text: HadithText? by lazy {
        fun has(root: String) = "editions.json" in context.assets.list(root).orEmpty()
        when {
            has("hadith") -> HadithText("hadith") { context.assets.open(it) }
            BuildConfig.DEBUG && has("hadith_sample") -> HadithText("hadith_sample") { context.assets.open(it) }
            else -> null
        }
    }
    private val mutex = Mutex()
    private var cached: Pair<String, List<HadithEntry>>? = null

    suspend fun available(): Boolean = withContext(Dispatchers.IO) { text != null }

    suspend fun entries(language: String): List<HadithEntry> = mutex.withLock {
        val lang = HadithText.folder(language)
        cached?.takeIf { it.first == lang }?.second
            ?: withContext(Dispatchers.IO) { text?.entries(lang).orEmpty() }.also { cached = lang to it }
    }

    private val searchMutex = Mutex()
    private var searcher: Pair<String, HadithSearch>? = null

    /** The search for [language], built on first use (a moment on a slow phone) and then kept. */
    suspend fun search(language: String): HadithSearch? = searchMutex.withLock {
        val lang = HadithText.folder(language)
        searcher?.takeIf { it.first == lang }?.second ?: withContext(Dispatchers.Default) {
            val text = text ?: return@withContext null
            val docs = text.searchDocs(lang)
            val sizes = HashMap<Int, Int>()
            docs.forEach { d -> d.topics.forEach { sizes.merge(it, 1, Int::plus) } }
            // The seven main categories hold a bit of everything, so their names say little.
            val topics = text.topics().filter { it.parent != null }.map { SearchTopic(it.id, listOf(it.en, it.bn).filter(String::isNotEmpty), sizes[it.id] ?: 0) }
            HadithSearch(docs, topics).also { searcher = lang to it }
        }
    }

    suspend fun topics(): List<HadithTopicName> = withContext(Dispatchers.IO) { text?.topics().orEmpty() }

    suspend fun edition(language: String): HadithEdition? = withContext(Dispatchers.IO) { text?.edition(language) }

    suspend fun hadith(id: Int, language: String): Hadith? {
        val entry = entries(language).firstOrNull { it.ref.id == id } ?: return null
        return withContext(Dispatchers.IO) { text?.hadith(entry, language) }
    }

    /** The hadiths for [date], chosen from the day and from what this phone logged in the last week. */
    suspend fun deck(date: LocalDate, language: String): List<HadithPick> {
        val all = entries(language).map { it.ref }
        if (all.isEmpty()) return emptyList()
        val week = (1..HadithGuide.LOOKBACK_DAYS).map { date.minusDays(it.toLong()) }
        val deeds = ibadah.getDeeds(week).groupingBy { it.category }.eachCount()
        val prayed = week.sumOf { ibadah.getDay(it)?.fard?.prayedCount ?: 0 }
        val occasions = DayGuide.occasions(date, preferences.current().hijriOffset)
        return withContext(Dispatchers.Default) { HadithGuide.deck(date, all, occasions, deeds, prayed) }
    }
}
