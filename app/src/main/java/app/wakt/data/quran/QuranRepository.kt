package app.wakt.data.quran

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class SurahInfo(
    val number: Int,
    val arabicName: String,
    val englishName: String,
    val meaning: String,
    val ayahCount: Int,
    val meccan: Boolean,
    /** Name and meaning in the app language; the English ones when there is no translation. */
    val displayName: String = englishName,
    val displayMeaning: String = meaning,
)

/** This surah with its name and meaning in the app language, when the language has them. */
fun SurahInfo.localized(): SurahInfo {
    val res = app.wakt.core.i18n.L10n.context.resources
    val names = res.getStringArray(app.wakt.R.array.surah_names)
    val meanings = res.getStringArray(app.wakt.R.array.surah_meanings)
    if (names.size != 114 || meanings.size != 114) return copy(displayName = englishName, displayMeaning = meaning)
    return copy(displayName = names[number - 1], displayMeaning = meanings[number - 1])
}

data class Ayah(
    val numberInSurah: Int,
    val arabic: String,
    val translation: String,
    val audioUrl: String,
    /** The translator's notes, keyed in the translation by [1], [2]…; empty when there are none. */
    val notes: String = "",
)

/** Where the reader last stopped: surah and ayah numbers, both 1-based. */
data class ReadingPosition(val surah: Int, val ayah: Int)

/**
 * The Quran: text and translations ship inside the app ([QuranText]), so every surah reads
 * offline. Only the recitation (Mishary Alafasy, verse by verse) comes over the network.
 */
@Singleton
class QuranRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>,
    private val files: QuranFiles,
) {
    private val http = HttpClient(OkHttp)
    private val text = QuranText { context.assets.open(it) }

    private object Keys {
        val LAST_SURAH = intPreferencesKey("quran_last_surah")
        val LAST_AYAH = intPreferencesKey("quran_last_ayah")
    }

    val lastPosition: Flow<ReadingPosition?> = dataStore.data.map { p ->
        val surah = p[Keys.LAST_SURAH] ?: return@map null
        ReadingPosition(surah, p[Keys.LAST_AYAH] ?: 1)
    }

    suspend fun savePosition(position: ReadingPosition) {
        dataStore.edit {
            it[Keys.LAST_SURAH] = position.surah
            it[Keys.LAST_AYAH] = position.ayah
        }
    }

    suspend fun surahs(): List<SurahInfo> = withContext(Dispatchers.IO) {
        // Text saved by versions that fetched it: replaced by what the app now carries.
        files.deleteFetchedText()
        text.surahs()
    }

    /** Ayahs of [surah] with the translation for [language] ("bn", or English for anything else). */
    suspend fun surah(surah: Int, language: String): List<Ayah> = withContext(Dispatchers.IO) { text.ayahs(surah, language) }

    /** Who translated the text for [language], and which version the app carries. */
    suspend fun edition(language: String): TranslationEdition = withContext(Dispatchers.IO) { text.edition(language) }

    /** Saves [url] to [target] unless it is already there. */
    suspend fun download(url: String, target: File) = withContext(Dispatchers.IO) {
        if (target.exists() && target.length() > 0) return@withContext
        val response = http.get(url)
        if (!response.status.isSuccess()) throw IOException("HTTP ${response.status.value}")
        val bytes = response.readRawBytes()
        writeAtomically(target) { it.writeBytes(bytes) }
    }

    /** Write then rename, so a cut-off write never leaves a half file that looks complete. */
    private fun writeAtomically(target: File, write: (File) -> Unit) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        write(tmp)
        if (!tmp.renameTo(target)) { tmp.delete(); throw IOException("Couldn't save ${target.name}") }
    }
}
