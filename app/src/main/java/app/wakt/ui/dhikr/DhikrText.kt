package app.wakt.ui.dhikr

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import app.wakt.R
import app.wakt.data.dhikr.DuaSource
import app.wakt.domain.dhikr.Dhikr
import app.wakt.domain.dhikr.TasbihRoutine
import java.util.Locale

/** The app language code ("en" or "bn"), read where the text is shown. */
val currentLanguage: String
    @Composable @ReadOnlyComposable get() = LocalConfiguration.current.locales[0].language

val currentLocale: Locale
    @Composable @ReadOnlyComposable get() = LocalConfiguration.current.locales[0]

/** Arabic is set a size up with room for its marks, right-aligned like the Quran reader. */
val DuaArabicStyle = TextStyle(fontFamily = app.wakt.core.designsystem.theme.AmiriQuran, fontSize = 26.sp, lineHeight = 52.sp, textAlign = TextAlign.Right, textDirection = TextDirection.Rtl)

/** "1,234" in the app's digits. */
fun Long.grouped(locale: Locale): String = String.format(locale, "%,d", this)
fun Int.grouped(locale: Locale): String = toLong().grouped(locale)

/** Swaps Latin digits for Bengali ones in Bangla, for references such as "2:255". */
fun localizeDigits(s: String, language: String): String =
    if (language != "bn") s else s.map { c -> if (c in '0'..'9') '০' + (c - '0') else c }.joinToString("")

@Composable
fun Dhikr.transliteration(): String = stringResource(
    when (this) {
        Dhikr.SUBHANALLAH -> R.string.dhikr_tr_subhanallah
        Dhikr.ALHAMDULILLAH -> R.string.dhikr_tr_alhamdulillah
        Dhikr.ALLAHU_AKBAR -> R.string.dhikr_tr_allahu_akbar
        Dhikr.TAHLIL -> R.string.dhikr_tr_tahlil
        Dhikr.ASTAGHFIRULLAH -> R.string.dhikr_tr_astaghfirullah
        Dhikr.SUBHANALLAHI_WA_BIHAMDIHI -> R.string.dhikr_tr_subhanallahi_wa_bihamdihi
        Dhikr.HAWQALA -> R.string.dhikr_tr_hawqala
        Dhikr.SALAWAT -> R.string.dhikr_tr_salawat
        Dhikr.TAHLIL_FULL -> R.string.dhikr_tr_tahlil_full
    },
)

@Composable
fun Dhikr.meaning(): String = stringResource(
    when (this) {
        Dhikr.SUBHANALLAH -> R.string.dhikr_meaning_subhanallah
        Dhikr.ALHAMDULILLAH -> R.string.dhikr_meaning_alhamdulillah
        Dhikr.ALLAHU_AKBAR -> R.string.dhikr_meaning_allahu_akbar
        Dhikr.TAHLIL -> R.string.dhikr_meaning_tahlil
        Dhikr.ASTAGHFIRULLAH -> R.string.dhikr_meaning_astaghfirullah
        Dhikr.SUBHANALLAHI_WA_BIHAMDIHI -> R.string.dhikr_meaning_subhanallahi_wa_bihamdihi
        Dhikr.HAWQALA -> R.string.dhikr_meaning_hawqala
        Dhikr.SALAWAT -> R.string.dhikr_meaning_salawat
        Dhikr.TAHLIL_FULL -> R.string.dhikr_meaning_tahlil_full
    },
)

/** Short chip label: the opening words of the transliteration. */
@Composable
fun Dhikr.chipLabel(): String = when (this) {
    Dhikr.TAHLIL_FULL -> stringResource(R.string.dhikr_chip_tahlil_full)
    Dhikr.SALAWAT -> stringResource(R.string.dhikr_chip_salawat)
    else -> transliteration()
}

@Composable
fun TasbihRoutine.label(): String = stringResource(
    when (this) {
        TasbihRoutine.AFTER_SALAH -> R.string.tasbih_routine_after_salah
        TasbihRoutine.BEFORE_SLEEP -> R.string.tasbih_routine_before_sleep
    },
)

@Composable
fun DuaSource.label(language: String): String {
    val book = when (book) {
        "quran" -> R.string.dua_src_quran
        "bukhari" -> R.string.dua_src_bukhari
        "muslim" -> R.string.dua_src_muslim
        "abudawud" -> R.string.dua_src_abudawud
        "tirmidhi" -> R.string.dua_src_tirmidhi
        "nasai_kubra" -> R.string.dua_src_nasai_kubra
        "ibnmajah" -> R.string.dua_src_ibnmajah
        "ahmad" -> R.string.dua_src_ahmad
        "malik" -> R.string.dua_src_malik
        "hakim" -> R.string.dua_src_hakim
        else -> null
    }?.let { stringResource(it) } ?: book
    return "$book ${localizeDigits(ref, language)}"
}

fun categoryIcon(key: String): ImageVector = when (key) {
    "sun" -> Icons.Rounded.WbTwilight
    "moon" -> Icons.Rounded.Bedtime
    "salah" -> Icons.Rounded.SelfImprovement
    "masjid" -> Icons.Rounded.Mosque
    "friday" -> Icons.Rounded.AutoAwesome
    "food" -> Icons.Rounded.Restaurant
    "home" -> Icons.Rounded.Home
    "travel" -> Icons.Rounded.FlightTakeoff
    "heart" -> Icons.Rounded.Favorite
    "forgive" -> Icons.Rounded.Spa
    "health" -> Icons.Rounded.Healing
    "people" -> Icons.Rounded.People
    "weather" -> Icons.Rounded.Cloud
    else -> Icons.AutoMirrored.Rounded.MenuBook
}
