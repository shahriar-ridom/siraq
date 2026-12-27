package app.wakt.data.hadith

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class HadithTextTest {
    private val sample = HadithText("hadith_sample") { File("src/debug/assets", it).inputStream() }

    @Test fun `a hadith is put together from its files`() {
        val entries = sample.entries("bn")
        val h = sample.hadith(entries.first { it.ref.id == 7 }, "bn")
        assertEquals("নমুনা কার্ড 7", h.title)
        assertEquals("نص تجريبي 7", h.arabic)
        assertEquals("https://hadeethenc.com/bn/browse/hadith/7", h.url)
        assertEquals(entries.first { it.ref.id == 7 }.ref.length, h.text.length)
    }

    @Test fun `the search is given every hadith with its text`() {
        val docs = sample.searchDocs("en")
        assertEquals(sample.entries("en").map { it.ref.id }, docs.map { it.id })
        assertEquals(sample.hadith(sample.entries("en").first(), "en").text, docs.first().text)
    }

    @Test fun `a topic without a Bangla name shows its English one`() {
        val topics = sample.topics().associateBy { it.id }
        assertEquals("নমুনা বিষয়", topics.getValue(5).name("bn"))
        assertEquals("Another sample topic", topics.getValue(472).name("bn"))
    }

    /** Runs once the HadeethEnc files are in: every listed hadith opens, in both languages. */
    @Test fun `every bundled hadith can be read`() {
        assumeTrue(File("src/main/assets/hadith/editions.json").exists())
        val text = HadithText { File("src/main/assets", it).inputStream() }
        for (l in listOf("bn", "en")) {
            val edition = text.edition(l)
            assertTrue(edition.info.contains("v${edition.version}"))
            text.entries(l).forEach { e ->
                val h = text.hadith(e, l)
                assertTrue("$l ${e.ref.id}", listOf(h.title, h.arabic, h.text, h.grade, h.takhrij).all { it.isNotBlank() })
            }
        }
    }
}
