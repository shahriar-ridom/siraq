package app.wakt.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import app.wakt.R
import app.wakt.domain.day.HijriDay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.time.temporal.ChronoField
import java.util.Locale

/**
 * Strings and formats in the app's chosen language, for code that runs outside Compose
 * (notifications, the widget, receivers) and for names shared by both. Compose screens use
 * stringResource, which already follows the per-app language.
 */
object L10n {
    private lateinit var app: Context
    private var cached: Pair<String, Context>? = null

    fun init(context: Context) { app = context.applicationContext }

    /** The app context in the language picked in Settings (or the phone's, when none is picked). */
    val context: Context
        get() {
            val picked = AppCompatDelegate.getApplicationLocales()
            if (picked.isEmpty) return app
            val tags = picked.toLanguageTags()
            cached?.let { (t, c) -> if (t == tags) return c }
            val config = Configuration(app.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tags)) }
            return app.createConfigurationContext(config).also { cached = tags to it }
        }

    val locale: Locale get() = context.resources.configuration.locales[0]

    /** Formats only when [args] are given, so strings with a literal "%" (like "100%") stay as written. */
    fun str(@StringRes id: Int, vararg args: Any): String =
        if (args.isEmpty()) context.getString(id) else context.getString(id, *args)

    /** Short clock time such as "5:09 AM", with the language's own digits. */
    fun time(instant: Instant): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))
        .format(instant.atZone(ZoneId.systemDefault()))

    /** "6 h 10 m" (or just "40 m") in the chosen language and digits. */
    fun duration(d: java.time.Duration): String {
        val m = d.toMinutes().coerceAtLeast(0)
        return if (m >= 60) str(R.string.duration_hm, (m / 60).toInt(), (m % 60).toInt()) else str(R.string.duration_m, m.toInt())
    }

    fun time(t: java.time.LocalTime): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(locale).withDecimalStyle(DecimalStyle.of(locale)).format(t)

    fun date(pattern: String, date: LocalDate): String =
        DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale)).format(date)

    /** The Hijri adjustment from Settings, kept in sync by WaktApp. */
    @Volatile var hijriOffset: Int = 0

    /** "2 Rajab 1448 AH" in the chosen language, shifted by [offset] days for the local moon sighting. */
    fun hijriDate(date: LocalDate, offset: Int = hijriOffset): String {
        val h = HijriDay.of(date, offset)
        val month = context.resources.getStringArray(R.array.hijri_months)[h.month - 1]
        return str(R.string.hijri_date, h.day, month, h.year)
    }

    /** "Rajab 1448 AH" for a season id (months since the Hijri epoch). */
    fun season(seasonId: Int): String {
        val month = context.resources.getStringArray(R.array.hijri_months)[seasonId % 12]
        return str(R.string.season_label, month, seasonId / 12)
    }
}

/** The encouragement's text and source in the app's language. */
fun app.wakt.domain.model.Encouragement.text(): String = L10n.str(textRes)
fun app.wakt.domain.model.Encouragement.source(): String =
    verse?.let { (s, a) -> L10n.str(sourceRes, s, a) } ?: L10n.str(sourceRes)
