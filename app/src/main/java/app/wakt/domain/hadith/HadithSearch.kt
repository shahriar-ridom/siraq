package app.wakt.domain.hadith

import java.text.Normalizer
import kotlin.math.ln
import kotlin.math.min

/** What one hadith is searched by. */
data class SearchDoc(val id: Int, val title: String, val text: String, val lessons: String, val topics: Collection<Int>)

/** A topic as its publisher names it, in every language it has a name in, with how many hadiths it holds. */
data class SearchTopic(val id: Int, val names: List<String>, val size: Int)

data class SearchResult(val hadiths: List<Int> = emptyList(), val topics: List<Int> = emptyList())

/**
 * Finds hadiths about something, not only hadiths containing a word. It runs on the phone, over
 * the bundled texts, and:
 *  - looks in the publisher's own topic names as well as the title, the text and the lessons;
 *  - knows everyday words for the same thing ([HadithWords]): charity and sadaqah, namaz and salah;
 *  - matches other forms of a word (fast, fasting; রোজা, রোজার) and forgives misspellings.
 * Only what is found is decided here; the hadiths themselves are shown as they are.
 */
class HadithSearch(private val docs: List<SearchDoc>, topics: List<SearchTopic>) {
    /** Word → where it stands: the document's index and the fields holding it, packed together. */
    private val postings = HashMap<String, MutableList<Int>>()
    private val vocabulary: Array<String>
    private val topicWords: List<Pair<SearchTopic, Set<String>>> = topics.filter { it.size > 0 }.map { t -> t to t.names.flatMap(::words).toSet() - VAGUE }
    /** Documents by index of each topic. */
    private val topicDocs = HashMap<Int, MutableList<Int>>()

    init {
        docs.forEachIndexed { i, d ->
            val fields = HashMap<String, Int>()
            words(d.title).forEach { fields.merge(it, TITLE, Int::or) }
            words(d.text).forEach { fields.merge(it, TEXT, Int::or) }
            words(d.lessons).forEach { fields.merge(it, LESSONS, Int::or) }
            fields.forEach { (w, f) -> postings.getOrPut(w) { ArrayList(2) }.add(i shl FIELD_BITS or f) }
            d.topics.forEach { topicDocs.getOrPut(it) { ArrayList() }.add(i) }
        }
        val all = HashSet(postings.keys)
        topicWords.forEach { all += it.second }
        vocabulary = all.toTypedArray()
    }

    fun search(query: String): SearchResult {
        val typed = words(query)
        val terms = HadithWords.concepts(typed.filterNot { it in STOP }.ifEmpty { typed })
        if (terms.isEmpty()) return SearchResult()

        val scores = FloatArray(docs.size)
        val matched = IntArray(docs.size)
        val topicScores = HashMap<Int, Float>()
        val topicMatched = HashMap<Int, Int>()
        for (term in terms) {
            val forms = forms(term)
            val best = FloatArray(docs.size)
            for ((word, close) in forms) postings[word]?.forEach { p ->
                val f = p and FIELD_MASK
                val weight = (if (f and TITLE != 0) 3f else 0f) + (if (f and TEXT != 0) 2f else 0f) + (if (f and LESSONS != 0) 0.7f else 0f)
                val i = p shr FIELD_BITS
                best[i] = maxOf(best[i], weight * close)
            }
            for ((topic, names) in topicWords) {
                val close = names.maxOf { forms[it] ?: 0f }
                if (close == 0f) continue
                // A topic of thirty hadiths says more about each of them than one of a thousand.
                val weight = close * 8f / (1f + ln(1f + topic.size / 12f))
                topicScores.merge(topic.id, close, Float::plus)
                topicMatched.merge(topic.id, 1, Int::plus)
                topicDocs[topic.id]?.forEach { i -> best[i] = maxOf(best[i], weight + min(best[i], 5f) * 0.6f) }
            }
            val found = best.count { it > 0f }
            if (found == 0) continue
            // A rarer word tells more; one found nearly everywhere tells little.
            val rarity = ln(1f + docs.size.toFloat() / found)
            for (i in best.indices) if (best[i] > 0f) { scores[i] += best[i] * rarity; matched[i]++ }
        }
        // Everything asked for, if any hadith has it; otherwise the most of it.
        val most = matched.max()
        if (most == 0) return SearchResult()
        val hits = docs.indices.filter { matched[it] == most }
        val top = hits.maxOf { scores[it] }
        val hadiths = hits.filter { scores[it] >= top * CUT }.sortedByDescending { scores[it] }.map { docs[it].id }
        val mostTopic = topicMatched.values.maxOrNull() ?: 0
        val found = if (mostTopic < most) emptyList() else topicMatched.keys.filter { topicMatched[it] == mostTopic }
            .sortedWith(compareByDescending<Int> { topicScores.getValue(it) }.thenByDescending { topicDocs[it]?.size ?: 0 }).take(MAX_TOPICS)
        return SearchResult(hadiths, found)
    }

    /** The words in the texts that stand for one [term], with how close each is (0..1). */
    private fun forms(term: List<String>): Map<String, Float> {
        val out = HashMap<String, Float>()
        fun add(w: String, c: Float) { if (c > (out[w] ?: 0f)) out[w] = c }
        term.forEachIndexed { i, wanted ->
            val weight = if (i == 0) 1f else 0.85f
            for (w in vocabulary) { val c = related(wanted, w); if (c > 0f) add(w, c * weight) }
        }
        // Spelling is only forgiven when the word as typed leads nowhere: otherwise a rare but
        // correct word would drag in its neighbours.
        if (out.isEmpty()) {
            val typed = term.first()
            for (w in vocabulary) { val c = misspelt(typed, w); if (c > 0f) add(w, c) }
            val closest = out.values.maxOrNull() ?: return out
            out.values.removeAll { it < closest }
        }
        return out
    }

    companion object {
        private const val TITLE = 1
        private const val TEXT = 2
        private const val LESSONS = 4
        private const val FIELD_BITS = 3
        private const val FIELD_MASK = 7
        /** Results scoring under this share of the best one are only passing mentions. */
        private const val CUT = 0.25f
        private const val MAX_TOPICS = 4

        /** 1 for the same word, a little less for another form of it, 0 for anything else. */
        internal fun related(wanted: String, word: String): Float {
            if (wanted == word) return 1f
            val short = min(wanted.length, word.length)
            if (short < 3) return 0f
            var same = 0
            while (same < short && wanted[same] == word[same]) same++
            val long = maxOf(wanted.length, word.length)
            // Dropping letters is riskier than adding them: "hasad" isn't "has", nor "backbite" "back".
            if (same == word.length) return if (short >= 4 && long - short <= 3) 0.9f else 0f
            return when {
                // One is the other plus an ending: fast, fasting; রোজা, রোজার.
                same == short && long - short <= (if (short <= 3) 2 else 4) -> 0.9f
                // The endings differ: patience, patient; marriage, married.
                same >= 5 && same * 3 >= long * 2 && short - same <= 3 -> 0.7f
                else -> 0f
            }
        }

        /** How close a misspelling comes: one slip in a short word, two in a long one. */
        internal fun misspelt(typed: String, word: String): Float {
            val allowed = when { typed.length >= 8 -> 2; typed.length >= 4 -> 1; else -> 0 }
            if (allowed == 0 || kotlin.math.abs(typed.length - word.length) > allowed) return 0f
            val slips = distance(typed, word, allowed)
            return if (slips > allowed) 0f else 0.8f - 0.2f * slips
        }

        /** Letters added, dropped, changed or swapped to get from [a] to [b]; stops past [limit]. */
        private fun distance(a: String, b: String, limit: Int): Int {
            var before = IntArray(b.length + 1)
            var last = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val row = IntArray(b.length + 1)
                row[0] = i
                var least = i
                for (j in 1..b.length) {
                    val change = if (a[i - 1] == b[j - 1]) 0 else 1
                    row[j] = minOf(row[j - 1] + 1, last[j] + 1, last[j - 1] + change)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) row[j] = min(row[j], before[j - 2] + 1)
                    least = min(least, row[j])
                }
                if (least > limit) return limit + 1
                before = last
                last = row
            }
            return last[b.length]
        }

        /** Splits [text] into words, spelt one way: see [fold]. */
        fun words(text: String): List<String> = fold(text).split(' ').filter { it.isNotEmpty() }

        /**
         * One spelling for what is written several ways: no case, no accents (Tirmidhī), and in
         * Bangla the letters that sound alike (নামায and নামাজ, দোয়া and দুআ's long and short vowels).
         * Everything that isn't a letter or digit becomes a space, except the marks inside a word.
         */
        internal fun fold(text: String): String {
            val out = StringBuilder(text.length)
            for (c in Normalizer.normalize(text, Normalizer.Form.NFD).lowercase()) when (c) {
                in 'a'..'z', in '0'..'9' -> out.append(c)
                in '০'..'৯' -> out.append('0' + (c - '০'))
                // Apostrophes and half rings stand inside a word: Qur'an, ‘Umar.
                '\'', '‘', '’', 'ʻ', 'ʼ', 'ʿ', 'ʾ', '`', '\u200B', '\u200C', '\u200D' -> Unit
                'ী' -> out.append('ি')
                'ূ' -> out.append('ু')
                'ঊ' -> out.append('উ')
                'ঈ' -> out.append('ই')
                'ণ' -> out.append('ন')
                'শ', 'ষ', 'ছ' -> out.append('স')
                'য' -> out.append('জ')
                'ৎ' -> out.append('ত')
                'ঁ', 'ঃ', '\u09BC' -> Unit
                in '\u0980'..'\u09FF', in 'ء'..'ي' -> out.append(c)
                else -> if (Character.getType(c) != Character.NON_SPACING_MARK.toInt() && (out.isEmpty() || out.last() != ' ')) out.append(' ')
            }
            // Long vowels and doubled endings: Ramadaan, Qiyaam, ধৈর্য্য.
            return out.toString().replace("aa", "a").replace("্জ্জ", "্জ").trim()
        }

        /** Means charity in a sentence, but only "giving" in a topic's name (giving preference). */
        private val VAGUE = setOf("দান")

        private val STOP: Set<String> = words(
            "a an the of on in to and or for with about by is are be do does how what when who his her my your our their from at as it that this i you we " +
                "hadith hadiths hadeeth hadis ও এবং আর এর করা করার কি কী কে সম্পর্কে বিষয়ে নিয়ে জন্য থেকে উপর হাদিস হাদীস সংক্রান্ত",
        ).toSet()
    }
}
