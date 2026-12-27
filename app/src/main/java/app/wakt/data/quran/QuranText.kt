package app.wakt.data.quran

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream

/** A bundled translation: its publisher, version and source, as the publisher asks to be credited. */
@Serializable
data class TranslationEdition(val publisher: String, val version: String, val source: String, val updated: String? = null)

/**
 * Reads the Quran text bundled in assets/quran. The files are written by tools/content/build.py
 * from the published originals in content/ and hold them unchanged. [open] takes an asset path.
 */
class QuranText(private val open: (String) -> InputStream) {
    private val json = Json { ignoreUnknownKeys = true }

    private inline fun <reified T> read(path: String): T =
        open(path).bufferedReader().use { json.decodeFromString<T>(it.readText()) }

    private val surahs: List<SurahInfo> by lazy {
        read<List<SurahDto>>("quran/surahs.json").map {
            SurahInfo(it.number, it.name, it.englishName, it.englishNameTranslation, it.numberOfAyahs, it.revelationType == "Meccan")
        }
    }
    private val editions: Map<String, TranslationEdition> by lazy { read("quran/editions.json") }

    fun surahs(): List<SurahInfo> = surahs

    fun edition(language: String): TranslationEdition = editions.getValue(folder(language))

    fun ayahs(surah: Int, language: String): List<Ayah> {
        val arabic = read<List<String>>("quran/ar/$surah.json")
        val translation = read<TranslationDto>("quran/${folder(language)}/$surah.json")
        // Recitation files are numbered through the whole Quran, 1 to 6236.
        val before = surahs.take(surah - 1).sumOf { it.ayahCount }
        return arabic.mapIndexed { i, text ->
            Ayah(
                numberInSurah = i + 1,
                arabic = if (i == 0) stripBasmala(surah, text) else text.trim(),
                translation = translation.text[i],
                audioUrl = "$AUDIO/${before + i + 1}.mp3",
                notes = translation.notes[i],
            )
        }
    }

    companion object {
        private const val AUDIO = "https://cdn.islamic.network/quran/audio/128/ar.alafasy"

        private fun folder(language: String) = if (language == "bn") "bn" else "en"

        /**
         * The source puts the basmala in front of ayah 1 of every surah but Al-Fatiha (where it is
         * ayah 1) and At-Tawbah (which has none). The reader shows it as a header instead.
         */
        fun stripBasmala(surah: Int, text: String): String {
            val clean = text.removePrefix("\uFEFF").trim()
            if (surah == 1 || surah == 9) return clean
            val words = clean.split(' ')
            return if (words.size > 4 && words[0].startsWith("بِسْمِ")) words.drop(4).joinToString(" ") else clean
        }
    }
}

@Serializable private data class SurahDto(
    val number: Int,
    val name: String,
    val englishName: String,
    val englishNameTranslation: String,
    val numberOfAyahs: Int,
    val revelationType: String,
)

/** One surah of a translation: a text and the notes (or "") for each ayah, in order. */
@Serializable private data class TranslationDto(val text: List<String>, val notes: List<String>)
