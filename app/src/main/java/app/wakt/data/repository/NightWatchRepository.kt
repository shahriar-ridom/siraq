package app.wakt.data.repository

import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.Prayer
import app.wakt.domain.night.Night
import app.wakt.domain.night.NightPhase
import app.wakt.domain.night.NightWatchEngine
import app.wakt.domain.prayer.PrayerTimeEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the screens need to react to the night. */
data class NightWatchState(
    val enabled: Boolean = false,
    val night: Night? = null,
    val now: Instant = Instant.EPOCH,
    val phase: NightPhase = NightPhase.CALM,
    /** 0..1 after the user's choices are applied. Drives the red tint. */
    val intensity: Float = 0f,
    /** The user said "going to sleep" for this night. */
    val rested: Boolean = false,
    /** Excused mode is on: no Tahajjud suggestion, just sleep. */
    val excused: Boolean = false,
    val ishaPrayed: Boolean = false,
    val tahajjudLogged: Boolean = false,
) {
    val active: Boolean get() = enabled && night != null && phase != NightPhase.CALM
}

@Singleton
class NightWatchRepository @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val ibadah: IbadahRepository,
    private val deeds: DeedLogger,
    private val clock: Clock,
) {
    /** The night [now] belongs to: tonight after Fajr, last night before it. */
    fun nightAt(prefs: UserPreferences, now: Instant): Night {
        val zone = clock.zone
        val today = now.atZone(zone).toLocalDate()
        val todayFajr = timesFor(prefs, today, zone).second
        val evening = if (now.isBefore(todayFajr)) today.minusDays(1) else today
        val (maghrib, _) = timesFor(prefs, evening, zone)
        val fajr = timesFor(prefs, evening.plusDays(1), zone).second
        return NightWatchEngine.night(evening, maghrib, fajr, prefs.bedtime, zone)
    }

    /** The night after [night], for scheduling the next round of alarms. */
    fun nightAfter(prefs: UserPreferences, night: Night): Night {
        val zone = clock.zone
        val evening = night.evening.plusDays(1)
        val maghrib = timesFor(prefs, evening, zone).first
        val fajr = timesFor(prefs, evening.plusDays(1), zone).second
        return NightWatchEngine.night(evening, maghrib, fajr, prefs.bedtime, zone)
    }

    /** Maghrib on [date] and Fajr on [date]. Without a location, a plain 18:00 / 05:00 stands in. */
    private fun timesFor(prefs: UserPreferences, date: LocalDate, zone: ZoneId): Pair<Instant, Instant> {
        val point = prefs.location
            ?: return LocalTime.of(18, 0).atDate(date).atZone(zone).toInstant() to LocalTime.of(5, 0).atDate(date).atZone(zone).toInstant()
        val w = PrayerTimeEngine.windows(point, date, prefs.calculationMethod, prefs.asrMadhab)
        return w.first { it.prayer == Prayer.MAGHRIB }.start to w.first { it.prayer == Prayer.FAJR }.start
    }

    private val ticks: Flow<Instant> = flow {
        while (true) {
            emit(clock.instant())
            delay(TICK_MS - (System.currentTimeMillis() % TICK_MS))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<NightWatchState> = combine(preferences.preferences, ticks) { prefs, now -> prefs to now }
        .flatMapLatest { (prefs, now) ->
            val night = nightAt(prefs, now)
            combine(ibadah.observeDay(night.evening), ibadah.observeDeeds(night.evening)) { day, deedList ->
                val phase = night.phaseAt(now)
                val rested = prefs.restedEvening == night.evening.toEpochDay()
                val tahajjud = deedList.any { it.category == DeedCategory.TAHAJJUD_WITR }
                val raw = night.intensityAt(now)
                NightWatchState(
                    enabled = prefs.nightWatchEnabled,
                    night = night,
                    now = now,
                    phase = phase,
                    intensity = when {
                        !prefs.nightWatchEnabled -> 0f
                        rested -> raw.coerceAtMost(RESTED_CAP)
                        tahajjud && phase == NightPhase.LAST_THIRD -> raw.coerceAtMost(TAHAJJUD_CAP)
                        else -> raw
                    },
                    rested = rested,
                    excused = prefs.excusedSince != null,
                    ishaPrayed = day?.isha?.isPrayed == true,
                    tahajjudLogged = tahajjud,
                )
            }
        }
        .distinctUntilChanged()

    /** Just the tint, for the theme; changes slowly so the whole UI doesn't recompose each tick. */
    val intensity: Flow<Float> = state.map { (it.intensity * 100).toInt() / 100f }.distinctUntilChanged()

    suspend fun goToSleep(night: Night) = preferences.setRestedEvening(night.evening)
    suspend fun stillUp() = preferences.setRestedEvening(null)
    suspend fun logTahajjud(night: Night) = deeds.log(night.evening, DeedCategory.TAHAJJUD_WITR)

    private companion object {
        const val TICK_MS = 30_000L
        const val RESTED_CAP = 0.15f
        const val TAHAJJUD_CAP = 0.55f
    }
}
