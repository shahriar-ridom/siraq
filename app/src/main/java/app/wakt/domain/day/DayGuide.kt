package app.wakt.domain.day

import app.wakt.domain.model.DeedCategory
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** A Hijri (Umm al-Qura) date, shifted by the user's sighting adjustment. */
data class HijriDay(val year: Int, val month: Int, val day: Int) {
    companion object {
        const val MUHARRAM = 1
        const val RAJAB = 7
        const val SHABAN = 8
        const val RAMADAN = 9
        const val SHAWWAL = 10
        const val DHU_AL_QADAH = 11
        const val DHU_AL_HIJJAH = 12

        /** [offset] is in days: −1 when the local moon is sighted a day after Umm al-Qura. */
        fun of(date: LocalDate, offset: Int = 0): HijriDay {
            val h = HijrahDate.from(date.plusDays(offset.toLong()))
            return HijriDay(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
        }
    }
}

enum class FastAdvice { FORBIDDEN, OBLIGATORY, SUNNAH, NONE }

/** How an occasion looks: festive days glow gold, the rest stay quiet. */
enum class OccasionTone { FESTIVE, SACRED, LUNAR, WEEKDAY }

/**
 * Days and seasons the card knows about. Declaration order is priority: the first match is the
 * day's headline, the rest show as "also today".
 */
enum class Occasion(val fast: FastAdvice, val tone: OccasionTone, val arabic: String, val deeds: List<DayDeed>) {
    EID_FITR(FastAdvice.FORBIDDEN, OccasionTone.FESTIVE, "عيد الفطر", listOf(DayDeed.DATES_BEFORE_EID, DayDeed.ZAKAT_FITR, DayDeed.EID_PRAYER, DayDeed.TAKBIR)),
    EID_ADHA(FastAdvice.FORBIDDEN, OccasionTone.FESTIVE, "عيد الأضحى", listOf(DayDeed.EID_PRAYER, DayDeed.QURBANI, DayDeed.TAKBIR, DayDeed.SADAQAH)),
    ARAFAH(FastAdvice.SUNNAH, OccasionTone.FESTIVE, "يوم عرفة", listOf(DayDeed.FAST, DayDeed.DUA_ARAFAH, DayDeed.TAKBIR, DayDeed.ISTIGHFAR)),
    TASHRIQ(FastAdvice.FORBIDDEN, OccasionTone.FESTIVE, "أيام التشريق", listOf(DayDeed.TAKBIR, DayDeed.SADAQAH, DayDeed.ADHKAR)),
    RAMADAN_LAST_TEN(FastAdvice.OBLIGATORY, OccasionTone.SACRED, "العشر الأواخر", listOf(DayDeed.RAMADAN_FAST, DayDeed.QIYAM, DayDeed.QADR_DUA, DayDeed.SADAQAH)),
    RAMADAN(FastAdvice.OBLIGATORY, OccasionTone.SACRED, "رمضان", listOf(DayDeed.RAMADAN_FAST, DayDeed.QURAN, DayDeed.TARAWEEH, DayDeed.SADAQAH)),
    DHUL_HIJJAH_TEN(FastAdvice.SUNNAH, OccasionTone.SACRED, "عشر ذي الحجة", listOf(DayDeed.TAKBIR, DayDeed.FAST, DayDeed.SADAQAH, DayDeed.QURAN)),
    ASHURA(FastAdvice.SUNNAH, OccasionTone.LUNAR, "عاشوراء", listOf(DayDeed.FAST, DayDeed.ISTIGHFAR)),
    TASUA(FastAdvice.SUNNAH, OccasionTone.LUNAR, "تاسوعاء", listOf(DayDeed.FAST, DayDeed.ISTIGHFAR)),
    WHITE_DAYS(FastAdvice.SUNNAH, OccasionTone.LUNAR, "الأيام البيض", listOf(DayDeed.FAST, DayDeed.SUBHANALLAH)),
    SHAWWAL(FastAdvice.SUNNAH, OccasionTone.LUNAR, "ست من شوال", listOf(DayDeed.FAST)),
    MUHARRAM(FastAdvice.SUNNAH, OccasionTone.LUNAR, "شهر الله المحرم", listOf(DayDeed.FAST, DayDeed.ISTIGHFAR)),
    SHABAN(FastAdvice.SUNNAH, OccasionTone.LUNAR, "شعبان", listOf(DayDeed.FAST, DayDeed.QURAN)),
    SACRED_MONTH(FastAdvice.NONE, OccasionTone.LUNAR, "الأشهر الحرم", listOf(DayDeed.ISTIGHFAR, DayDeed.SADAQAH)),
    MONDAY(FastAdvice.SUNNAH, OccasionTone.WEEKDAY, "الاثنين", listOf(DayDeed.FAST, DayDeed.ISTIGHFAR)),
    THURSDAY(FastAdvice.SUNNAH, OccasionTone.WEEKDAY, "الخميس", listOf(DayDeed.FAST, DayDeed.ISTIGHFAR)),
    FRIDAY(FastAdvice.NONE, OccasionTone.WEEKDAY, "الجمعة", listOf(DayDeed.KAHF, DayDeed.SALAWAT)),
    ;

    /**
     * Month-long backdrops. They headline only on their first day; after that the sunnah of the
     * day leads and the season rides along as "also today", so a month doesn't repeat one card.
     */
    val season: Boolean get() = this in setOf(SHAWWAL, MUHARRAM, SHABAN, SACRED_MONTH)

    /** Occasions worth a "coming up" line: the big days and the start of the big seasons. */
    val headline: Boolean get() = this in setOf(EID_FITR, EID_ADHA, ARAFAH, RAMADAN, RAMADAN_LAST_TEN, DHUL_HIJJAH_TEN, ASHURA, WHITE_DAYS)
}

/** In-app places a deed can open. Mirrors [app.wakt.reminders.FridayLink] without depending on it. */
enum class DayLink { KAHF, SALAWAT, MULK, TASBIH, ISTIGHFAR, TAHLIL, TAKBIR, QADR, ADHKAR }

/**
 * Something to do today. [category] says how ticking it earns Hasanah: deeds that match an
 * existing category log that category (a fast is a fast wherever it's ticked); the rest log
 * [DeedCategory.DAY_DEED] with the deed's [name] as the label.
 */
enum class DayDeed(
    val category: DeedCategory = DeedCategory.DAY_DEED,
    val link: DayLink? = null,
    /** Not offered in excused mode. */
    val needsPurity: Boolean = false,
) {
    FAST(DeedCategory.VOLUNTARY_FAST, needsPurity = true),
    RAMADAN_FAST(needsPurity = true),
    TARAWEEH(needsPurity = true),
    QIYAM(DeedCategory.TAHAJJUD_WITR, needsPurity = true),
    QURAN,
    SADAQAH(DeedCategory.SADAQAH),
    ADHKAR(DeedCategory.ADHKAR, link = DayLink.ADHKAR),
    TAKBIR(link = DayLink.TAKBIR),
    QURBANI,
    EID_PRAYER(needsPurity = true),
    ZAKAT_FITR,
    DATES_BEFORE_EID,
    DUA_ARAFAH(link = DayLink.TAHLIL),
    QADR_DUA(link = DayLink.QADR),
    KAHF(link = DayLink.KAHF),
    SALAWAT(link = DayLink.SALAWAT),
    ISTIGHFAR(link = DayLink.ISTIGHFAR),
    SUBHANALLAH(link = DayLink.TASBIH),
    MULK(link = DayLink.MULK),
    DUHA(needsPurity = true),
    RAWATIB(needsPurity = true),
    AYATUL_KURSI,
    SMILE,
    VISIT_SICK,
    ;

    companion object {
        fun fromKey(key: String?): DayDeed? = entries.firstOrNull { it.name == key }
    }
}

/** What to keep in mind tonight, for the day ahead (or the night itself). */
enum class TonightNote { EID_FITR_EVE, EID_ADHA_EVE, QADR_NIGHT, RAMADAN_NIGHT, FAST_AHEAD }

data class Tonight(val note: TonightNote, val occasion: Occasion? = null)

data class ComingUp(val occasion: Occasion, val inDays: Int)

/** Everything the Today card says about one day. */
data class DayPlan(
    val date: LocalDate,
    val hijri: HijriDay,
    /** The day's headline, or null when the sunnah of the day leads. */
    val main: Occasion?,
    /** Everything the date holds, in priority order, [main] included. */
    val occasions: List<Occasion>,
    /** When nothing headlines: the featured sunnah, also first in [deeds]. */
    val tip: DayDeed?,
    val deeds: List<DayDeed>,
    val tonight: Tonight?,
    val comingUp: ComingUp?,
) {
    /** Shown as "also today". */
    val others: List<Occasion> get() = occasions - setOfNotNull(main)
}

/** Pure rules for the Today card: which occasions a date holds, and what to do on it. */
object DayGuide {
    const val MAX_DEEDS = 4
    const val MIN_DEEDS = 3
    private const val LOOKAHEAD_DAYS = 45

    /** Sunnahs for ordinary days, one featured a day in turn. */
    val ROTATION = listOf(
        DayDeed.DUHA, DayDeed.AYATUL_KURSI, DayDeed.SUBHANALLAH, DayDeed.RAWATIB, DayDeed.SMILE, DayDeed.ISTIGHFAR,
        DayDeed.MULK, DayDeed.SALAWAT, DayDeed.SADAQAH, DayDeed.VISIT_SICK, DayDeed.ADHKAR,
    )

    fun occasions(date: LocalDate, offset: Int = 0): List<Occasion> = occasions(date, HijriDay.of(date, offset))

    fun occasions(date: LocalDate, h: HijriDay): List<Occasion> = buildList {
        val m = h.month
        val d = h.day
        when {
            m == HijriDay.SHAWWAL && d == 1 -> add(Occasion.EID_FITR)
            m == HijriDay.DHU_AL_HIJJAH && d == 10 -> add(Occasion.EID_ADHA)
            m == HijriDay.DHU_AL_HIJJAH && d == 9 -> add(Occasion.ARAFAH)
            m == HijriDay.DHU_AL_HIJJAH && d in 11..13 -> add(Occasion.TASHRIQ)
            m == HijriDay.RAMADAN && d >= 21 -> add(Occasion.RAMADAN_LAST_TEN)
            m == HijriDay.RAMADAN -> add(Occasion.RAMADAN)
            m == HijriDay.DHU_AL_HIJJAH && d <= 8 -> add(Occasion.DHUL_HIJJAH_TEN)
            m == HijriDay.MUHARRAM && d == 10 -> add(Occasion.ASHURA)
            m == HijriDay.MUHARRAM && d == 9 -> add(Occasion.TASUA)
        }
        val forbidden = firstOrNull()?.fast == FastAdvice.FORBIDDEN
        val ramadan = m == HijriDay.RAMADAN
        if (!forbidden && !ramadan && d in 13..15) add(Occasion.WHITE_DAYS)
        when (m) {
            HijriDay.SHAWWAL -> if (d > 1) add(Occasion.SHAWWAL)
            HijriDay.MUHARRAM -> if (d !in 9..10) add(Occasion.MUHARRAM)
            HijriDay.SHABAN -> add(Occasion.SHABAN)
            HijriDay.RAJAB, HijriDay.DHU_AL_QADAH -> add(Occasion.SACRED_MONTH)
        }
        if (!forbidden && !ramadan) when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> add(Occasion.MONDAY)
            DayOfWeek.THURSDAY -> add(Occasion.THURSDAY)
            else -> {}
        }
        if (date.dayOfWeek == DayOfWeek.FRIDAY) add(Occasion.FRIDAY)
    }.sortedBy { it.ordinal }

    /**
     * The plan for [date]. [nightAhead] is the date whose night it is, when it's night: after
     * Maghrib that's tomorrow, before Fajr it's today. [hideFriday] drops Friday when its own
     * card is showing.
     */
    fun plan(
        date: LocalDate,
        offset: Int = 0,
        excused: Boolean = false,
        nightAhead: LocalDate? = null,
        hideFriday: Boolean = false,
    ): DayPlan {
        val hijri = HijriDay.of(date, offset)
        val all = occasions(date, hijri).filter { !(hideFriday && it == Occasion.FRIDAY) }
        val yesterday = occasions(date.minusDays(1), offset).toSet()
        val main = all.firstOrNull { !it.season || it !in yesterday }
        val allowed = { d: DayDeed -> !(excused && d.needsPurity) }
        val start = Math.floorMod(date.toEpochDay(), ROTATION.size.toLong()).toInt()
        val rotation = ROTATION.indices.map { ROTATION[(start + it) % ROTATION.size] }.filter(allowed)
        val deeds = if (main != null) {
            // The headline's deeds first, then the rest merged in, so a white Monday lists the
            // fast once; quiet occasions are topped up from the rotation to MIN_DEEDS.
            val own = (listOf(main) + (all - main)).flatMap { it.deeds }.distinct().filter(allowed).take(MAX_DEEDS)
            if (own.size >= MIN_DEEDS) own else (own + rotation).distinct().take(MIN_DEEDS)
        } else {
            // The sunnah of the day first, then the season's own deeds (its fast), then more sunnahs.
            val seasonal = all.flatMap { it.deeds }.filter(allowed)
            (rotation.take(1) + seasonal + rotation.drop(1)).distinct().take(MIN_DEEDS)
        }
        return DayPlan(
            date = date,
            hijri = hijri,
            main = main,
            occasions = all,
            tip = if (main == null) deeds.firstOrNull() else null,
            deeds = deeds,
            tonight = nightAhead?.let { tonight(it, offset, excused) },
            comingUp = comingUp(date, offset)?.takeIf { it.occasion !in all },
        )
    }

    /** What the night before [day] calls for. */
    fun tonight(day: LocalDate, offset: Int = 0, excused: Boolean = false): Tonight? {
        val h = HijriDay.of(day, offset)
        val all = occasions(day, h)
        val main = all.firstOrNull()
        // Seasons don't remind every night of the month; a day's own fast (Monday, a white day,
        // Arafah) does, even inside a season.
        val fast = all.firstOrNull { it.fast == FastAdvice.SUNNAH && !it.season }
        return when {
            main == Occasion.EID_FITR -> Tonight(TonightNote.EID_FITR_EVE, main)
            main == Occasion.EID_ADHA -> Tonight(TonightNote.EID_ADHA_EVE, main)
            h.month == HijriDay.RAMADAN && h.day >= 21 && h.day % 2 == 1 -> Tonight(TonightNote.QADR_NIGHT, main)
            excused -> null
            h.month == HijriDay.RAMADAN -> Tonight(TonightNote.RAMADAN_NIGHT, main)
            main?.fast == FastAdvice.FORBIDDEN -> null
            fast != null -> Tonight(TonightNote.FAST_AHEAD, fast)
            else -> null
        }
    }

    /** The next headline occasion after [date], counted from the day it begins. */
    fun comingUp(date: LocalDate, offset: Int = 0): ComingUp? {
        var before = occasions(date, offset).toSet()
        for (i in 1..LOOKAHEAD_DAYS) {
            val now = occasions(date.plusDays(i.toLong()), offset).toSet()
            (now - before).firstOrNull { it.headline }?.let { return ComingUp(it, i) }
            before = now
        }
        return null
    }
}
