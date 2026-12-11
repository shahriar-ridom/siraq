package app.wakt.ui.home

import app.wakt.domain.day.DayGuide
import app.wakt.domain.day.HijriDay
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Debug only: shows the Today card for another day (Settings → Developer → "Day card"), since
 * the phone's date can't be moved. Ticking is off while a preview is up, so nothing is logged
 * on a made-up date.
 */
object DayPreview {
    class Sample(val label: String, val night: Boolean = false, val excused: Boolean = false, val find: (LocalDate) -> LocalDate)

    private fun next(from: LocalDate, pred: (LocalDate, HijriDay) -> Boolean): LocalDate =
        generateSequence(from.plusDays(1)) { it.plusDays(1) }.take(800).firstOrNull { pred(it, HijriDay.of(it)) } ?: from.plusDays(1)

    private fun hijri(month: Int, day: Int) = { from: LocalDate -> next(from) { _, h -> h.month == month && h.day == day } }
    private fun ordinary(dow: DayOfWeek) = { from: LocalDate -> next(from) { d, _ -> d.dayOfWeek == dow && DayGuide.plan(d).main?.tone == app.wakt.domain.day.OccasionTone.WEEKDAY } }

    val samples = listOf(
        Sample("Ordinary", find = { from -> next(from) { d, _ -> DayGuide.plan(d).main == null } }),
        Sample("Monday", find = ordinary(DayOfWeek.MONDAY)),
        Sample("Sunday night", night = true, find = { from -> next(from) { d, _ -> d.dayOfWeek == DayOfWeek.SUNDAY && DayGuide.plan(d.plusDays(1)).main == app.wakt.domain.day.Occasion.MONDAY } }),
        Sample("White day", find = { from -> next(from) { _, h -> h.day == 13 && h.month !in setOf(HijriDay.RAMADAN, HijriDay.DHU_AL_HIJJAH) } }),
        Sample("Sha'ban", find = hijri(HijriDay.SHABAN, 5)),
        Sample("Ramadan", find = hijri(HijriDay.RAMADAN, 10)),
        Sample("Ramadan night", night = true, find = hijri(HijriDay.RAMADAN, 11)),
        Sample("Qadr night", night = true, find = hijri(HijriDay.RAMADAN, 26)),
        Sample("Eid eve", night = true, find = hijri(HijriDay.RAMADAN, 29)),
        Sample("Eid al-Fitr", find = hijri(HijriDay.SHAWWAL, 1)),
        Sample("Shawwal", find = hijri(HijriDay.SHAWWAL, 4)),
        Sample("Dhu al-Hijjah", find = hijri(HijriDay.DHU_AL_HIJJAH, 3)),
        Sample("Arafah", find = hijri(HijriDay.DHU_AL_HIJJAH, 9)),
        Sample("Arafah, excused", excused = true, find = hijri(HijriDay.DHU_AL_HIJJAH, 9)),
        Sample("Eid al-Adha", find = hijri(HijriDay.DHU_AL_HIJJAH, 10)),
        Sample("Tashriq", find = hijri(HijriDay.DHU_AL_HIJJAH, 12)),
        Sample("Ashura", find = hijri(HijriDay.MUHARRAM, 10)),
    )

    /** Index into [samples], or null for the real day. */
    val selected = MutableStateFlow<Int?>(null)

    fun cycle() {
        val i = selected.value
        selected.value = when {
            i == null -> 0
            i + 1 < samples.size -> i + 1
            else -> null
        }
    }

    val label: String get() = selected.value?.let { samples[it].label } ?: "off"
}
