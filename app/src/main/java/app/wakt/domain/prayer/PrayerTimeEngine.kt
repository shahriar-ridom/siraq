package app.wakt.domain.prayer

import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.domain.model.GeoPoint
import app.wakt.domain.model.Prayer
import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.time.ExperimentalTime

/** A fard prayer's wakt: [start] inclusive, [end] exclusive. [date] is the day the wakt starts on. */
data class WaktWindow(val date: LocalDate, val prayer: Prayer, val start: Instant, val end: Instant) {
    operator fun contains(t: Instant): Boolean = !t.isBefore(start) && t.isBefore(end)
    val duration: Duration get() = Duration.between(start, end)
    /** Stable id for notification tags and alarm URIs, e.g. "20432:ASR". */
    val key: String get() = "${date.toEpochDay()}:${prayer.name}"
}

/**
 * Offline astronomical prayer times (adhan2). Wakt ends:
 * Fajr → sunrise, Dhuhr → Asr, Asr → Maghrib, Maghrib → Isha, Isha → next day's Fajr.
 */
object PrayerTimeEngine {

    fun windows(point: GeoPoint, date: LocalDate, method: CalculationMethodPref, madhab: AsrMadhab): List<WaktWindow> {
        val today = times(point, date, method, madhab)
        val nextFajr = times(point, date.plusDays(1), method, madhab).fajr
        return listOf(
            WaktWindow(date, Prayer.FAJR, today.fajr, today.sunrise),
            WaktWindow(date, Prayer.DHUHR, today.dhuhr, today.asr),
            WaktWindow(date, Prayer.ASR, today.asr, today.maghrib),
            WaktWindow(date, Prayer.MAGHRIB, today.maghrib, today.isha),
            WaktWindow(date, Prayer.ISHA, today.isha, nextFajr),
        )
    }

    /** Windows for yesterday..tomorrow: enough to cover an Isha still running after midnight. */
    fun windowsAround(point: GeoPoint, today: LocalDate, method: CalculationMethodPref, madhab: AsrMadhab): List<WaktWindow> =
        (-1L..1L).flatMap { windows(point, today.plusDays(it), method, madhab) }

    fun activeWindow(windows: List<WaktWindow>, now: Instant): WaktWindow? = windows.firstOrNull { now in it }

    /**
     * The day whose five prayers the pills should show. Between midnight and Fajr the previous
     * day's Isha is still running, so that day's set stays on screen until Fajr begins.
     */
    fun salahDay(windows: List<WaktWindow>, today: LocalDate, now: Instant): LocalDate {
        val fajr = windows.firstOrNull { it.date == today && it.prayer == app.wakt.domain.model.Prayer.FAJR } ?: return today
        return if (now.isBefore(fajr.start)) today.minusDays(1) else today
    }

    @OptIn(ExperimentalTime::class)
    private fun times(point: GeoPoint, date: LocalDate, method: CalculationMethodPref, madhab: AsrMadhab): Times {
        val base = when (method) {
            CalculationMethodPref.ISLAMIC_FOUNDATION_BANGLADESH, CalculationMethodPref.KARACHI -> CalculationMethod.KARACHI
            CalculationMethodPref.MUSLIM_WORLD_LEAGUE -> CalculationMethod.MUSLIM_WORLD_LEAGUE
        }
        val params = base.parameters.copy(
            madhab = if (madhab == AsrMadhab.HANAFI) Madhab.HANAFI else Madhab.SHAFI,
        )
        val t = PrayerTimes(Coordinates(point.latitude, point.longitude), DateComponents(date.year, date.monthValue, date.dayOfMonth), params)
        fun kotlin.time.Instant.j(): Instant = Instant.ofEpochMilli(toEpochMilliseconds())
        return Times(t.fajr.j(), t.sunrise.j(), t.dhuhr.j(), t.asr.j(), t.maghrib.j(), t.isha.j())
    }

    private data class Times(val fajr: Instant, val sunrise: Instant, val dhuhr: Instant, val asr: Instant, val maghrib: Instant, val isha: Instant)
}
