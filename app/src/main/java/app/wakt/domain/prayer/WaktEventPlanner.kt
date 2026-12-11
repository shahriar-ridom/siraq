package app.wakt.domain.prayer

import java.time.Duration
import java.time.Instant

enum class WaktEventType { START, PRE_END, END, SNOOZE }

data class WaktEvent(val window: WaktWindow, val type: WaktEventType, val at: Instant)

/** Turns wakt windows into the alarms that should be pending right now. */
object WaktEventPlanner {
    /** A nudge closer than this to the wakt start would just duplicate the start alert. */
    val MIN_NUDGE_GAP: Duration = Duration.ofMinutes(5)

    fun preEndAt(window: WaktWindow, minutesBeforeEnd: Int): Instant? =
        window.end.minus(Duration.ofMinutes(minutesBeforeEnd.toLong()))
            .takeIf { it.isAfter(window.start.plus(MIN_NUDGE_GAP)) }

    fun plan(windows: List<WaktWindow>, now: Instant, minutesBeforeEnd: Int): List<WaktEvent> =
        windows.flatMap { w ->
            listOfNotNull(
                WaktEvent(w, WaktEventType.START, w.start),
                preEndAt(w, minutesBeforeEnd)?.let { WaktEvent(w, WaktEventType.PRE_END, it) },
                WaktEvent(w, WaktEventType.END, w.end),
            )
        }.filter { it.at.isAfter(now) }.sortedBy { it.at }

    /** Snooze 15 min, but never past the last minute of the wakt. Null if there's no room left. */
    fun snoozeAt(window: WaktWindow, now: Instant, snooze: Duration = Duration.ofMinutes(15)): Instant? {
        val latest = window.end.minus(Duration.ofMinutes(1))
        return minOf(now.plus(snooze), latest).takeIf { it.isAfter(now) }
    }
}
