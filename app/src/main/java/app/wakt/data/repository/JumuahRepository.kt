package app.wakt.data.repository

import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.domain.friday.Friday
import app.wakt.domain.friday.FridayPhase
import app.wakt.domain.friday.FridaySunnah
import app.wakt.domain.friday.JumuahEngine
import app.wakt.domain.model.Prayer
import app.wakt.domain.prayer.PrayerTimeEngine
import app.wakt.domain.prayer.WaktWindow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the screens need to react to Friday. */
data class JumuahState(
    val enabled: Boolean = false,
    val friday: Friday? = null,
    val now: Instant = Instant.EPOCH,
    val phase: FridayPhase = FridayPhase.CALM,
    /** Prays Jumu'ah at a masjid; off means Dhuhr at home (or travelling) with the other Friday sunnahs. */
    val attend: Boolean = true,
    /** Excused mode is on: no prayer or ghusl prompts, only salawat, dua and dhikr. */
    val excused: Boolean = false,
    val done: Set<FridaySunnah> = emptySet(),
    /** Friday's Dhuhr slot (Jumu'ah) is logged. */
    val prayed: Boolean = false,
) {
    val active: Boolean get() = enabled && friday != null && phase != FridayPhase.CALM

    /** The sunnahs worth showing: ghusl and going early only for someone heading to the masjid. */
    val checklist: List<FridaySunnah>
        get() = FridaySunnah.entries.filter { !it.forAttendeesOnly || (attend && !excused) }
}

@Singleton
class JumuahRepository @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val ibadah: IbadahRepository,
    private val clock: Clock,
) {
    /** The Friday [now] belongs to (Thursday Maghrib to Friday Maghrib), else the next one. */
    fun fridayAt(prefs: UserPreferences, now: Instant): Friday {
        val zone = clock.zone
        val today = now.atZone(zone).toLocalDate()
        val date = JumuahEngine.fridayDateFor(today, now) { maghribOn(prefs, it, zone) }
        return build(prefs, date, zone)
    }

    fun fridayAfter(prefs: UserPreferences, friday: Friday): Friday = build(prefs, friday.date.plusWeeks(1), clock.zone)

    private fun build(prefs: UserPreferences, date: LocalDate, zone: ZoneId): Friday {
        val w = windows(prefs, date, zone)
        fun start(p: Prayer) = w.first { it.prayer == p }.start
        return JumuahEngine.friday(
            date = date,
            thursdayMaghrib = maghribOn(prefs, date.minusDays(1), zone),
            fajr = start(Prayer.FAJR),
            sunrise = w.first { it.prayer == Prayer.FAJR }.end,
            dhuhr = start(Prayer.DHUHR),
            asr = start(Prayer.ASR),
            maghrib = start(Prayer.MAGHRIB),
            khutbahTime = prefs.khutbahTime,
            zone = zone,
        )
    }

    /** Friday's Dhuhr wakt, the slot Jumu'ah is logged in. */
    fun jumuahWindow(prefs: UserPreferences, friday: Friday): WaktWindow =
        windows(prefs, friday.date, clock.zone).first { it.prayer == Prayer.DHUHR }

    private fun maghribOn(prefs: UserPreferences, date: LocalDate, zone: ZoneId): Instant =
        windows(prefs, date, zone).first { it.prayer == Prayer.MAGHRIB }.start

    /** Real wakts when there's a location; otherwise plain stand-in times so reminders still make sense. */
    private fun windows(prefs: UserPreferences, date: LocalDate, zone: ZoneId): List<WaktWindow> {
        prefs.location?.let { return PrayerTimeEngine.windows(it, date, prefs.calculationMethod, prefs.asrMadhab) }
        fun t(h: Int, m: Int = 0) = LocalTime.of(h, m).atDate(date).atZone(zone).toInstant()
        return listOf(
            WaktWindow(date, Prayer.FAJR, t(5), t(6, 15)),
            WaktWindow(date, Prayer.DHUHR, t(12), t(15, 30)),
            WaktWindow(date, Prayer.ASR, t(15, 30), t(18)),
            WaktWindow(date, Prayer.MAGHRIB, t(18), t(19, 15)),
            WaktWindow(date, Prayer.ISHA, t(19, 15), t(5).plus(Duration.ofDays(1))),
        )
    }

    private val ticks: Flow<Instant> = flow {
        while (true) {
            emit(clock.instant())
            delay(TICK_MS - (System.currentTimeMillis() % TICK_MS))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<JumuahState> = combine(preferences.preferences, ticks) { prefs, now -> prefs to now }
        .flatMapLatest { (prefs, now) ->
            val friday = fridayAt(prefs, now)
            ibadah.observeDay(friday.date).map { day ->
                JumuahState(
                    enabled = prefs.jumuahEnabled,
                    friday = friday,
                    now = now,
                    phase = friday.phaseAt(now),
                    attend = prefs.jumuahAttend,
                    excused = prefs.excusedSince != null,
                    done = prefs.jumuahDoneOn(friday.date).mapNotNull { n -> FridaySunnah.entries.firstOrNull { it.name == n } }.toSet(),
                    prayed = day?.dhuhr?.isPrayed == true,
                )
            }
        }
        .distinctUntilChanged()

    suspend fun setDone(friday: Friday, sunnah: FridaySunnah, done: Boolean) =
        preferences.setJumuahDone(friday.date, sunnah.name, done)

    private companion object {
        const val TICK_MS = 30_000L
    }
}
