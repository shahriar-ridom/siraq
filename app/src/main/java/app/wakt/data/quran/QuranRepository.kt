package app.wakt.data.quran

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
)

/** Where the reader last stopped: surah and ayah numbers, both 1-based. */
data class ReadingPosition(val surah: Int, val ayah: Int)

/**
 * Quran text, translation and verse-by-verse recitation (Mishary Alafasy) from the free
 * alquran.cloud API. Every response is kept on disk, so a surah opened once reads offline.
 */
@Singleton
class QuranRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val files: QuranFiles,
) {
    private val http = HttpClient(OkHttp)
    private val json = Json { ignoreUnknownKeys = true }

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

    suspend fun surahs(): List<SurahInfo> {
        val body = cached("surahs.json", "$API/surah")
        return json.decodeFromString<Envelope<List<SurahDto>>>(body).data.map {
            SurahInfo(it.number, it.name, it.englishName, it.englishNameTranslation, it.numberOfAyahs, it.revelationType == "Meccan")
        }
    }

    /** Ayahs of [surah] with the translation in [translationEdition] (an alquran.cloud edition id). */
    suspend fun surah(surah: Int, translationEdition: String): List<Ayah> {
        val body = cached("surah_${surah}_$translationEdition.json", "$API/surah/$surah/editions/$RECITER,$translationEdition")
        val editions = json.decodeFromString<Envelope<List<SurahEditionDto>>>(body).data
        val arabic = editions.first { it.edition.identifier == RECITER }.ayahs
        val translation = editions.first { it.edition.identifier == translationEdition }.ayahs.associateBy { it.numberInSurah }
        return arabic.map { a ->
            Ayah(
                numberInSurah = a.numberInSurah,
                arabic = if (a.numberInSurah == 1) stripBasmala(surah, a.text) else a.text.trim(),
                translation = translation[a.numberInSurah]?.text.orEmpty(),
                audioUrl = a.audio.orEmpty(),
            )
        }
    }

    private suspend fun cached(name: String, url: String): String = withContext(Dispatchers.IO) {
        val file = files.text(name)
        if (file.exists() && file.length() > 0) return@withContext file.readText()
        val response = http.get(url)
        if (!response.status.isSuccess()) throw IOException("HTTP ${response.status.value}")
        val text = response.bodyAsText()
        writeAtomically(file) { it.writeText(text) }
        text
    }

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

    companion object {
        private const val API = "https://api.alquran.cloud/v1"
        private const val RECITER = "ar.alafasy"
        /** Both translations the app offers, so a downloaded surah reads offline in either language. */
        val TRANSLATIONS = listOf("en.sahih", "bn.bengali")

        /** Translation edition for a language tag: Bangla gets Muhiuddin Khan, others Saheeh International. */
        fun translationFor(language: String): String = if (language == "bn") "bn.bengali" else "en.sahih"

        /**
         * The source puts the basmala in front of ayah 1 of every surah but Al-Fatiha (where it is
         * ayah 1) and At-Tawbah (which has none). The reader shows it as a header instead.
         */
        fun stripBasmala(surah: Int, text: String): String {
            val clean = text.removePrefix("﻿").trim()
            if (surah == 1 || surah == 9) return clean
            val words = clean.split(' ')
            return if (words.size > 4 && words[0].startsWith("بِسْمِ")) words.drop(4).joinToString(" ") else clean
        }
    }
}

@Serializable private data class Envelope<T>(val data: T)

@Serializable private data class SurahDto(
    val number: Int,
    val name: String,
    val englishName: String,
    val englishNameTranslation: String,
    val numberOfAyahs: Int,
    val revelationType: String,
)

@Serializable private data class EditionDto(val identifier: String)

@Serializable private data class AyahDto(
    val numberInSurah: Int,
    val text: String,
    val audio: String? = null,
)

@Serializable private data class SurahEditionDto(
    val edition: EditionDto,
    val ayahs: List<AyahDto>,
    @SerialName("number") val number: Int,
)
