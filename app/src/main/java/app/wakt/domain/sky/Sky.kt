package app.wakt.domain.sky

import app.wakt.domain.model.Prayer
import app.wakt.domain.prayer.WaktWindow
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** A wakt that begins while the arc is being crossed: Dhuhr and Asr by day, Isha and Fajr by night. */
data class SkyMark(val prayer: Prayer, val at: Instant)

/**
 * One crossing of the sky, from horizon to horizon: the sun's from sunrise to Maghrib, or the
 * moon's from Maghrib to the next sunrise.
 */
data class SkyArc(val isDay: Boolean, val start: Instant, val end: Instant, val marks: List<SkyMark>) {
    /** Where [t] falls on the arc: 0 rising, 0.5 at the top, 1 setting. */
    fun fraction(t: Instant): Float =
        (Duration.between(start, t).toMillis().toFloat() / Duration.between(start, end).toMillis()).coerceIn(0f, 1f)
}

/**
 * How the sky looks: [light] is 0 in the night and 1 in full day, [warmth] peaks at 1 when the
 * sun is on the horizon.
 */
data class SkyTone(val light: Float, val warmth: Float)

/**
 * The sun and moon behind the prayer dial and the day and night look. Everything follows the
 * prayer times already worked out for the person's place; nothing here looks anything up.
 */
object Sky {
    /** How long the light takes to change on each side of sunrise and sunset. */
    private const val TWILIGHT_MINUTES = 40f
    /** Day and night when there is no location yet, so no sunrise to go by. */
    private const val FALLBACK_SUNRISE_HOUR = 6
    private const val FALLBACK_SUNSET_HOUR = 18

    /** The crossing [now] is in, or null when [windows] don't cover it (no location yet). */
    fun arc(windows: List<WaktWindow>, now: Instant): SkyArc? {
        val sorted = windows.sortedBy { it.start }
        val sunrises = sorted.filter { it.prayer == Prayer.FAJR }.map { it.end }
        val sunsets = sorted.filter { it.prayer == Prayer.MAGHRIB }.map { it.start }
        val rise = sunrises.lastOrNull { !it.isAfter(now) }
        val set = sunsets.lastOrNull { !it.isAfter(now) }
        val isDay = rise != null && (set == null || rise.isAfter(set))
        val start = (if (isDay) rise else set) ?: return null
        val end = (if (isDay) sunsets else sunrises).firstOrNull { it.isAfter(now) } ?: return null
        val marks = sorted.filter { it.start.isAfter(start) && it.start.isBefore(end) }.map { SkyMark(it.prayer, it.start) }
        return SkyArc(isDay, start, end, marks)
    }

    fun tone(arc: SkyArc, now: Instant): SkyTone {
        val toEdge = minOf(Duration.between(arc.start, now).abs(), Duration.between(now, arc.end).abs())
        val away = (toEdge.toMillis() / 60_000f / TWILIGHT_MINUTES).coerceIn(0f, 1f)
        return SkyTone(light = if (arc.isDay) 0.5f + away / 2 else 0.5f - away / 2, warmth = 1f - away)
    }

    /** Whether the app should wear its night look: from Maghrib to sunrise. */
    fun isNight(windows: List<WaktWindow>, now: Instant, zone: ZoneId): Boolean =
        arc(windows, now)?.let { !it.isDay }
            ?: (now.atZone(zone).hour !in FALLBACK_SUNRISE_HOUR until FALLBACK_SUNSET_HOUR)
}
