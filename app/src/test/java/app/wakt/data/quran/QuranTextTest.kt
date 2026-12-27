package app.wakt.data.quran

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The app must show each translation exactly as published, so it is read back against content/. */
class QuranTextTest {
    private val text = QuranText { File("src/main/assets", it).inputStream() }
    private val content = File("../content")

    private fun published(key: String, surah: Int) =
        Json.parseToJsonElement(File(content, "quranenc/$key/%03d.json".format(surah)).readText()).jsonObject.getValue("result").jsonArray.map { it.jsonObject }

    @Test fun `there are 114 surahs and 6236 ayahs`() {
        assertEquals((1..114).toList(), text.surahs().map { it.number })
        assertEquals(6236, text.surahs().sumOf { it.ayahCount })
    }

    @Test fun `every ayah and note matches the published translation`() {
        for ((language, key) in mapOf("bn" to "bengali_rwwad", "en" to "english_saheeh")) for (s in text.surahs()) {
            val shown = text.ayahs(s.number, language)
            val source = published(key, s.number)
            assertEquals("$language ${s.number}", s.ayahCount, shown.size)
            shown.zip(source).forEach { (a, p) ->
                assertEquals("$language ${s.number}:${a.numberInSurah}", p.getValue("translation").jsonPrimitive.content, a.translation)
                assertEquals("$language ${s.number}:${a.numberInSurah} notes", p.getValue("footnotes").jsonPrimitive.content, a.notes)
            }
        }
    }

    @Test fun `recitation addresses match the ones the source gives`() {
        val source = Json.parseToJsonElement(File(content, "alqurancloud/arabic.json").readText()).jsonObject.getValue("data").jsonObject.getValue("surahs").jsonArray
            .flatMap { it.jsonObject.getValue("ayahs").jsonArray }.map { it.jsonObject.getValue("audio").jsonPrimitive.content }
        assertEquals(source, text.surahs().flatMap { text.ayahs(it.number, "en") }.map { it.audioUrl })
    }

    @Test fun `the basmala is a header, except where it is an ayah or absent`() {
        assertTrue(text.ayahs(1, "en").first().arabic.startsWith("بِسْمِ"))
        for (n in (2..114) - 9) {
            val first = text.ayahs(n, "en").first().arabic
            assertTrue("surah $n", first.isNotBlank())
            assertFalse("surah $n", first.startsWith("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ"))
        }
    }

    @Test fun `each translation names its publisher and version`() {
        assertEquals("Rowwad Translation Center", text.edition("bn").publisher)
        assertEquals("Noor International Center", text.edition("en").publisher)
        for (l in listOf("bn", "en")) {
            assertEquals("QuranEnc.com", text.edition(l).source)
            assertTrue(text.edition(l).version.matches(Regex("\\d+(\\.\\d+)+")))
        }
        // Any other phone language reads English.
        assertEquals(text.edition("en"), text.edition("fr"))
    }
}
