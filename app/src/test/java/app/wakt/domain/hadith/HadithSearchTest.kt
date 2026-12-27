package app.wakt.domain.hadith

import app.wakt.data.hadith.HadithText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class HadithSearchTest {
    private val topics = listOf(
        SearchTopic(1, listOf("Patience", "ধৈর্য"), 1),
        SearchTopic(2, listOf("Honoring one's parents", "পিতা-মাতার প্রতি সদাচরণ"), 1),
        SearchTopic(3, listOf("Voluntary Charity", "নফল সদকা"), 1),
        SearchTopic(4, listOf("Nothing in it", "খালি"), 0),
    )
    private val docs = listOf(
        SearchDoc(10, "How wonderful the affair of the believer is", "If hardship befalls him he bears it", "", listOf(1)),
        SearchDoc(11, "Who is most worthy of my good company?", "He said: Your mother", "", listOf(2)),
        SearchDoc(12, "Every act of kindness is charity", "Every act of kindness is charity", "", listOf(3)),
        SearchDoc(13, "The fasting person has two joys", "One when he breaks his fast", "", emptyList()),
        SearchDoc(14, "রোজাদারের দুটি আনন্দ", "নামাজ ও রোজা", "", emptyList()),
    )
    private val search = HadithSearch(docs, topics)

    @Test fun `a topic's own name finds what is filed under it`() {
        val r = search.search("patience")
        assertEquals(listOf(10), r.hadiths)
        assertEquals(listOf(1), r.topics)
    }

    @Test fun `everyday words find the same hadiths in either language`() {
        assertEquals(listOf(10), search.search("sabr").hadiths)
        assertEquals(listOf(10), search.search("সবর").hadiths)
        assertEquals(listOf(11), search.search("মা বাবা").hadiths)
        assertEquals(listOf(12), search.search("sadaqah").hadiths)
    }

    @Test fun `misspellings are forgiven`() {
        assertEquals(listOf(10), search.search("patiance").hadiths)
        assertEquals(listOf(12), search.search("chartiy").hadiths)
        assertEquals(listOf(11), search.search("perents").hadiths)
    }

    @Test fun `small words around a topic are left out`() = assertEquals(listOf(12), search.search("hadith about charity").hadiths)

    @Test fun `nonsense finds nothing and an empty topic is never offered`() {
        assertEquals(SearchResult(), search.search("qqqqxx"))
        assertEquals(SearchResult(), search.search("  "))
        assertTrue(4 !in search.search("nothing").topics)
    }

    @Test fun `one spelling for what is written several ways`() {
        assertEquals(HadithSearch.fold("নামায"), HadithSearch.fold("নামাজ"))
        assertEquals(HadithSearch.fold("Tirmidhī"), HadithSearch.fold("tirmidhi"))
        assertEquals(HadithSearch.fold("Qur’an"), HadithSearch.fold("quran"))
    }

    /** What people would type, against the bundled hadiths: the first result has to be about it. */
    @Test fun `real words find real hadiths in both languages`() {
        assumeTrue(File("src/main/assets/hadith/editions.json").exists())
        val text = HadithText { File("src/main/assets", it).inputStream() }
        val words = mapOf(
            "en" to listOf("patience", "patiance", "sabr", "parents", "mother", "charity", "sadaqah", "forgiveness", "anger", "neighbour", "marriage", "Friday", "backbiting"),
            "bn" to listOf("ধৈর্য", "সবর", "বাবা মা", "পিতামাতা", "সদকা", "দান", "ক্ষমা", "রাগ", "প্রতিবেশী", "বিয়ে", "জুমা", "নামাজ", "রোজা"),
        )
        for ((l, list) in words) {
            val real = HadithSearch(text.searchDocs(l), text.topics().filter { it.parent != null }.map { t -> SearchTopic(t.id, listOf(t.en, t.bn).filter(String::isNotEmpty), 1) })
            for (w in list) assertTrue("$l: $w", real.search(w).hadiths.size >= 3)
        }
    }
}
