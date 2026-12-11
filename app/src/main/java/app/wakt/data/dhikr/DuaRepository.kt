package app.wakt.data.dhikr

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

/** Text in both app languages. Pick at display time; never store the picked string. */
@Serializable
data class Localized(val en: String, val bn: String) {
    fun pick(language: String): String = if (language == "bn") bn else en
}

/** A hadith collection (or the Quran) and the number in it. Book names are string resources. */
@Serializable
data class DuaSource(val book: String, val ref: String)

@Serializable
data class Dua(
    val id: String,
    val title: Localized,
    /** When or how to say it. */
    val note: Localized? = null,
    val ar: String,
    /** Latin transliteration. */
    val tr: String,
    /** Bangla pronunciation (উচ্চারণ), shown instead of [tr] in Bangla. */
    @SerialName("tr_bn") val trBn: String? = null,
    val meaning: Localized,
    val sources: List<DuaSource>,
    /** How many times it is said; above 1 offers counting it on the tasbih. */
    val repeat: Int = 1,
    /** A [app.wakt.domain.dhikr.TasbihRoutine] key that goes with this dua. */
    val routine: String? = null,
) {
    /** Transliteration in the script of the app language. */
    fun transliteration(language: String): String = if (language == "bn") trBn ?: tr else tr
}

@Serializable
data class DuaCategory(val id: String, val icon: String, val name: Localized, val duas: List<String>)

@Serializable
data class DuaLibrary(val categories: List<DuaCategory>, val duas: List<Dua>) {
    private val byId by lazy { duas.associateBy { it.id } }
    fun dua(id: String): Dua? = byId[id]
    fun duasIn(category: DuaCategory): List<Dua> = category.duas.mapNotNull(::dua)
}

/** The bundled dua library (assets/duas/duas.json) and the user's saved duas. */
@Singleton
class DuaRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var cached: DuaLibrary? = null

    suspend fun library(): DuaLibrary = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) {
            context.assets.open(ASSET).bufferedReader().use { json.decodeFromString<DuaLibrary>(it.readText()) }
        }.also { cached = it }
    }

    val favorites: Flow<Set<String>> = dataStore.data.map { it[FAVORITES] ?: emptySet() }

    suspend fun toggleFavorite(id: String) = dataStore.edit {
        val now = it[FAVORITES] ?: emptySet()
        it[FAVORITES] = if (id in now) now - id else now + id
    }

    companion object {
        const val ASSET = "duas/duas.json"
        private val FAVORITES = stringSetPreferencesKey("dua_favorites")

        /** Lowercase, without Arabic harakat or Latin accents/apostrophes, for forgiving search. */
        fun normalize(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("[\\u0300-\\u036f\\u064b-\\u065f\\u0670\\u06d6-\\u06ed\\u0640'’`\\-]"), "")
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
    }
}

/** Search across every language a dua has, so Bangla users can type English and vice versa. */
fun Dua.matches(normalizedQuery: String): Boolean {
    if (normalizedQuery.isBlank()) return true
    val hay = listOfNotNull(title.en, title.bn, meaning.en, meaning.bn, tr, trBn, ar).joinToString(" ")
    return normalizedQuery.split(' ').filter { it.isNotBlank() }.all { DuaRepository.normalize(hay).contains(it) }
}
