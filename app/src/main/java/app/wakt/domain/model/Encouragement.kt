package app.wakt.domain.model

import androidx.annotation.StringRes
import app.wakt.R
import kotlin.random.Random

/**
 * A short line shown after a check-in: a verse, hadith or dua, with where it comes from.
 * Held as string resources so it shows in the app's language; [verse] is the Quran
 * chapter and verse when [sourceRes] is the Quran.
 */
data class Encouragement(@StringRes val textRes: Int, @StringRes val sourceRes: Int, val verse: Pair<Int, Int>? = null)

/**
 * Lines matched to what was just done. Quran lines follow common English renderings (mostly
 * Sahih International); hadith lines closely paraphrase the cited collection. Keep any new line
 * just as sourced: no invented sayings.
 */
object Encouragements {
    private fun quran(text: Int, surah: Int, ayah: Int) = Encouragement(text, R.string.src_quran, surah to ayah)

    private val acceptance = Encouragement(R.string.enc_accept, R.string.src_dua)
    private val consistent = Encouragement(R.string.enc_consistent, R.string.src_bukhari_muslim)
    private val remember = quran(R.string.enc_2_152, 2, 152)

    private val anyPrayer = listOf(
        acceptance,
        quran(R.string.enc_29_45, 29, 45),
        quran(R.string.enc_20_14, 20, 14),
        quran(R.string.enc_2_45, 2, 45),
        remember,
        consistent,
    )

    private val byPrayer = mapOf(
        Prayer.FAJR to Encouragement(R.string.enc_fajr, R.string.src_muslim),
        Prayer.ASR to Encouragement(R.string.enc_two_cool, R.string.src_bukhari),
        Prayer.ISHA to quran(R.string.enc_2_238, 2, 238),
    )

    private val dayComplete = listOf(
        Encouragement(R.string.enc_river, R.string.src_bukhari_muslim),
        quran(R.string.enc_4_103, 4, 103),
    )

    private val byDeed = mapOf(
        DeedCategory.SUNNAH_RAWATIB to listOf(Encouragement(R.string.enc_twelve, R.string.src_muslim)),
        DeedCategory.TAHAJJUD_WITR to listOf(Encouragement(R.string.enc_night, R.string.src_muslim)),
        DeedCategory.QURAN_PAGE to listOf(
            Encouragement(R.string.enc_learn_quran, R.string.src_bukhari),
            Encouragement(R.string.enc_tenfold, R.string.src_tirmidhi),
        ),
        DeedCategory.ADHKAR to listOf(quran(R.string.enc_13_28, 13, 28), remember),
        DeedCategory.SADAQAH to listOf(Encouragement(R.string.enc_charity, R.string.src_muslim)),
        DeedCategory.VOLUNTARY_FAST to listOf(Encouragement(R.string.enc_fasting, R.string.src_bukhari)),
        DeedCategory.CUSTOM to listOf(quran(R.string.enc_99_7, 99, 7), consistent),
        DeedCategory.DAY_DEED to listOf(quran(R.string.enc_99_7, 99, 7), consistent),
    )

    /** [completesDay]: this check-in made it 5/5, which gets its own line. */
    fun forPrayer(prayer: Prayer, completesDay: Boolean, random: Random = Random.Default): Encouragement = when {
        completesDay -> dayComplete.random(random)
        else -> (anyPrayer + listOfNotNull(byPrayer[prayer], byPrayer[prayer])).random(random) // prayer-specific line weighted up
    }

    fun forDeed(category: DeedCategory, random: Random = Random.Default): Encouragement =
        byDeed.getValue(category).random(random)
}
