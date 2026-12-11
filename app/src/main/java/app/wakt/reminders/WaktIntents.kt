package app.wakt.reminders

import android.content.Intent
import app.wakt.domain.model.Prayer
import app.wakt.domain.prayer.WaktWindow
import java.time.Instant
import java.time.LocalDate

private const val EXTRA_EPOCH_DAY = "wakt.epochDay"
private const val EXTRA_PRAYER = "wakt.prayer"
private const val EXTRA_START = "wakt.start"
private const val EXTRA_END = "wakt.end"

fun Intent.putWindow(window: WaktWindow): Intent = apply {
    putExtra(EXTRA_EPOCH_DAY, window.date.toEpochDay())
    putExtra(EXTRA_PRAYER, window.prayer.name)
    putExtra(EXTRA_START, window.start.toEpochMilli())
    putExtra(EXTRA_END, window.end.toEpochMilli())
}

fun Intent.getWindow(): WaktWindow? {
    val prayer = getStringExtra(EXTRA_PRAYER)?.let { name -> Prayer.entries.firstOrNull { it.name == name } } ?: return null
    if (!hasExtra(EXTRA_EPOCH_DAY)) return null
    return WaktWindow(
        date = LocalDate.ofEpochDay(getLongExtra(EXTRA_EPOCH_DAY, 0)),
        prayer = prayer,
        start = Instant.ofEpochMilli(getLongExtra(EXTRA_START, 0)),
        end = Instant.ofEpochMilli(getLongExtra(EXTRA_END, 0)),
    )
}

/**
 * Places a reminder or a Today card can open. Started with Friday; the day card added the rest.
 * [surah] links open the Quran reader, the others the Dhikr tab.
 */
enum class FridayLink(val surah: Int? = null) {
    KAHF(18), SALAWAT, DUAS,
    MULK(67), TASBIH, ISTIGHFAR, TAHLIL, TAKBIR, QADR, ADHKAR;

    companion object {
        fun of(link: app.wakt.domain.day.DayLink): FridayLink = valueOf(link.name)
    }
}
