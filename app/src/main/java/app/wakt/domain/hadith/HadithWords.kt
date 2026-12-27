package app.wakt.domain.hadith

/**
 * Everyday words that mean the same thing, in English, Bangla and the Arabic terms both borrow,
 * so a search finds what the text calls by another name. This is vocabulary, not judgement: which
 * hadith belongs to which topic stays the publisher's own filing.
 */
object HadithWords {
    private val GROUPS: List<List<String>> = """
        patience patient patiently sabr sobor ধৈর্য ধৈর্যশীল সবর সবরকারী
        parents parent mother father mothers fathers পিতামাতা পিতা মাতা মা বাবা মায়ের বাবার বাবামা
        charity sadaqah sadaqa sadqa alms সদকা সাদাকা সাদকা দান দানশীলতা
        zakat zakah zakaat যাকাত
        prayer pray prayers salah salat salaat namaz সালাত নামায নামাজ
        fasting fast fasts sawm siyam roza rozah সিয়াম সাওম রোযা রোজা
        ramadan ramadhan ramzan রমযান রমজান রামাদান
        hajj haj pilgrimage হজ হজ্জ হজ্ব
        umrah umra উমরা ওমরা উমরাহ
        quran koran কুরআন কোরআন কোরান
        supplication supplications supplicate dua duaa invocation দোয়া দুআ দুয়া দোআ
        remembrance dhikr zikr zikir যিকির জিকির যিকর
        repentance repent tawbah tauba tawba তাওবা তওবা তাওবাহ
        forgiveness forgive forgiven istighfar pardon ক্ষমা মাফ মাগফিরাত ইস্তিগফার ইস্তেগফার
        paradise jannah jannat heaven জান্নাত বেহেশত
        hell hellfire jahannam জাহান্নাম দোযখ দোজখ
        marriage marry married wedding nikah nikkah বিবাহ বিয়ে নিকাহ
        divorce talaq তালাক
        wife wives husband spouse স্ত্রী স্বামী
        knowledge ilm learning ইলম জ্ঞান
        neighbor neighbour neighbors neighbours প্রতিবেশী
        anger angry rage রাগ ক্রোধ রাগান্বিত
        lying lie lies liar falsehood মিথ্যা মিথ্যাবাদী মিথ্যাচার
        truthfulness truthful truth honesty honest সত্য সত্যবাদী সত্যবাদিতা সততা
        backbiting backbite gheebah ghibah gossip slander গীবত গিবত পরনিন্দা চোগলখোরী
        envy jealousy envious hasad হিংসা হাসাদ ঈর্ষা
        pride arrogance arrogant proud kibr অহংকার অহঙ্কার অহমিকা
        kindness kind gentleness gentle দয়া কোমলতা নম্রতা সদাচরণ
        mercy merciful compassion রহমত দয়া
        manners character morals akhlaq adab চরিত্র আখলাক শিষ্টাচার আদব
        modesty shyness haya লজ্জা হায়া লজ্জাশীলতা
        intention intentions niyyah niyyat নিয়ত নিয়্যত
        faith belief iman ঈমান বিশ্বাস
        death dying die মৃত্যু মরণ মাউত
        grave graves কবর
        ablution wudu wudhu wuzu ওযু অযু উযূ ওজু অজু
        ghusl bath bathing গোসল
        purification cleanliness purity taharah পবিত্রতা তাহারাত পরিচ্ছন্নতা
        mosque masjid mosques মসজিদ
        friday jumuah jummah juma জুমা জুমআ জুমুআ শুক্রবার
        usury interest riba সুদ রিবা
        debt loan loans ঋণ কর্জ দেনা
        trade business selling sale ব্যবসা বেচাকেনা ক্রয়বিক্রয়
        orphan orphans ইয়াতীম এতিম
        poor needy poverty দরিদ্র গরীব মিসকীন অভাবী
        illness sickness sick disease ill অসুস্থ রোগ অসুখ রোগী
        kinship relatives relative family আত্মীয় আত্মীয়তা পরিবার
        children child kids শিশু সন্তান বাচ্চা
        women woman নারী মহিলা
        eid ঈদ
        judgment resurrection qiyamah কিয়ামত কেয়ামত হাশর
        angels angel ফেরেশতা মালাইকা
        satan shaytan devil শয়তান
        greeting greetings salam সালাম
        eating food eat drinking খাবার খাওয়া আহার পানাহার
        sleep sleeping ঘুম নিদ্রা
        travel journey traveler traveller সফর ভ্রমণ মুসাফির
        gratitude thankful thanks thank shukr শুকরিয়া কৃতজ্ঞতা শোকর কৃতজ্ঞ
        tahajjud qiyam তাহাজ্জুদ
        sin sins গুনাহ পাপ
        hypocrisy hypocrite hypocrites নিফাক মুনাফিক মুনাফেক
        shirk polytheism শিরক শির্ক
        tawheed tawhid monotheism oneness তাওহীদ তাওহিদ
        trust reliance tawakkul তাওয়াক্কুল ভরসা
        justice just oppression injustice zulm ন্যায়বিচার যুলুম জুলুম
        brotherhood brother ভ্রাতৃত্ব ভাই
        guest guests hospitality মেহমান অতিথি
        animals animal পশু প্রাণী জন্তু
    """.trimIndent().lines().map { HadithSearch.words(it).distinct() }

    private val groupOf: Map<String, List<Int>> = HashMap<String, MutableList<Int>>().apply {
        GROUPS.forEachIndexed { i, g -> g.forEach { getOrPut(it) { ArrayList(1) }.add(i) } }
    }

    /**
     * Each word of a search with its equals after it: the word as typed comes first. A misspelt
     * everyday word is taken for the one it's closest to.
     */
    fun concepts(typed: List<String>): List<List<String>> {
        val seen = HashSet<Int>()
        return typed.distinct().mapNotNull { w ->
            val groups = groupOf[w] ?: nearest(w)?.let(groupOf::get) ?: return@mapNotNull listOf(w)
            // "Mother father" is one thing asked for twice.
            if (groups.all { it in seen }) return@mapNotNull null
            seen += groups
            (listOf(w) + groups.flatMap { GROUPS[it] }).distinct()
        }
    }

    private fun nearest(w: String): String? = groupOf.keys.map { it to HadithSearch.misspelt(w, it) }.filter { it.second > 0f }
        // Ties go to the word that starts the same way: people rarely miss the first letter.
        .maxWithOrNull(compareBy({ it.second }, { it.first.first() == w.first() }, { it.first }))?.takeIf { it.first.first() == w.first() }?.first
}
