package app.wakt.data.hadith

import app.wakt.domain.hadith.HadithRef
import app.wakt.domain.hadith.SearchDoc
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream

/** A hadith exactly as HadeethEnc publishes it. */
data class Hadith(
    val id: Int,
    val title: String,
    val arabic: String,
    val text: String,
    /** The grade in the source's words, such as "[Authentic hadith]". */
    val grade: String,
    /** Who recorded it, such as "[Narrated by Muslim]". */
    val takhrij: String,
    val explanation: String,
    /** Points drawn from it; often empty. */
    val benefits: String,
    /** The hadith's page at the source. */
    val url: String,
)

/** One line of the hadith list. */
data class HadithEntry(val ref: HadithRef, val title: String)

/** A HadeethEnc category. [bn] is empty where the publisher has no Bangla name yet. */
@Serializable data class HadithTopicName(val id: Int, val parent: Int? = null, val en: String, val bn: String) {
    fun name(language: String): String = if (language == "bn" && bn.isNotEmpty()) bn else en
}

/** The file a language's hadiths came from. [info] is the publisher's own version note, kept whole. */
@Serializable data class HadithEdition(val version: String, val source: String, val info: String, val updated: String? = null)

/**
 * Reads the hadiths bundled in assets/[root]. The files are written by tools/content/build.py
 * from HadeethEnc's own files and hold them unchanged. [open] takes an asset path.
 */
class HadithText(private val root: String = "hadith", private val open: (String) -> InputStream) {
    private val json = Json { ignoreUnknownKeys = true }

    private inline fun <reified T> read(path: String): T =
        open("$root/$path").bufferedReader().use { json.decodeFromString<T>(it.readText()) }

    fun topics(): List<HadithTopicName> = read("topics.json")
    fun edition(language: String): HadithEdition = read<Map<String, HadithEdition>>("editions.json").getValue(folder(language))

    fun entries(language: String): List<HadithEntry> =
        read<List<EntryDto>>("${folder(language)}/index.json").map { HadithEntry(HadithRef(it.id, it.topics.toSet(), it.graded, it.length), it.title) }

    /** The hadith [entry] in [language], with its Arabic. */
    fun hadith(entry: HadithEntry, language: String): Hadith {
        val id = entry.ref.id
        val lang = folder(language)
        val t = read<Map<String, TextDto>>("$lang/${id % SHARDS}.json").getValue(id.toString())
        val ar = read<Map<String, ArabicDto>>("ar/${id % SHARDS}.json").getValue(id.toString())
        return Hadith(id, entry.title, ar.text, t.text, t.grade, t.takhrij, t.explanation, t.benefits, "https://hadeethenc.com/$lang/browse/hadith/$id")
    }

    /** Everything the search looks in, read once for the whole language. */
    fun searchDocs(language: String): List<SearchDoc> {
        val lang = folder(language)
        val entries = entries(language)
        val texts = HashMap<String, SearchDto>()
        entries.map { it.ref.id % SHARDS }.distinct().forEach { texts += read<Map<String, SearchDto>>("$lang/$it.json") }
        return entries.map { e ->
            val t = texts.getValue(e.ref.id.toString())
            SearchDoc(e.ref.id, e.title, t.text, t.benefits, e.ref.topics)
        }
    }

    companion object {
        /** Matches tools/content/build.py. */
        const val SHARDS = 64
        fun folder(language: String) = if (language == "bn") "bn" else "en"
    }
}

@Serializable private data class EntryDto(val id: Int, val title: String, val topics: List<Int>, val graded: Boolean, val length: Int)
@Serializable private data class TextDto(val text: String, val grade: String, val takhrij: String, val explanation: String = "", val benefits: String = "")
/** Only the parts the search needs; the rest of the file is skipped over. */
@Serializable private data class SearchDto(val text: String, val benefits: String = "")
@Serializable private data class ArabicDto(val text: String)
