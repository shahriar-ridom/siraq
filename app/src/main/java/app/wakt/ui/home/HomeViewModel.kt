package app.wakt.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.local.entity.DailyLogEntity
import app.wakt.data.local.entity.DeedLogEntity
import app.wakt.data.local.entity.UserStatsEntity
import app.wakt.data.location.LocationRepository
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.IbadahRepository
import app.wakt.domain.engine.RankEngine
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.model.Rank
import app.wakt.domain.prayer.PrayerTimeEngine
import app.wakt.domain.prayer.WaktWindow
import app.wakt.reminders.PrayerCheckIn
import app.wakt.reminders.WaktNotifier
import app.wakt.ui.components.HeatmapGrid
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

data class HomeState(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    /** Today's five wakts, for the pills. */
    val windows: List<WaktWindow> = emptyList(),
    /** May be yesterday's Isha after midnight. */
    val active: WaktWindow? = null,
    val next: WaktWindow? = null,
    val logs: Map<LocalDate, DailyLogEntity> = emptyMap(),
    val stats: UserStatsEntity? = null,
    val locationLabel: String? = null,
    val needsLocation: Boolean = false,
    val needsNotifications: Boolean = false,
    val excused: Boolean = false,
    val hijriOffset: Int = 0,
) {
    fun status(window: WaktWindow): PrayerStatus = logs[window.date]?.fard?.get(window.prayer) ?: PrayerStatus.NONE
    val levels: Map<LocalDate, Int> get() = logs.mapValues { it.value.contributionLevel }
    val rank: Rank get() = RankEngine.rankFor(stats?.lifetimeXp ?: 0)
}

/** The Today card: the day's plan and which of its deeds are done. */
data class DayCardState(
    val plan: app.wakt.domain.day.DayPlan? = null,
    /** Done deeds and the log entry that made them so (removed when unticked). */
    val done: Map<app.wakt.domain.day.DayDeed, Long> = emptyMap(),
    /** Hasanah ticking each open deed adds right now, after caps and the 5/5 multiplier. */
    val nextXp: Map<app.wakt.domain.day.DayDeed, Int> = emptyMap(),
    val excused: Boolean = false,
    /** Debug preview label; ticking is off while it's set. */
    val preview: String? = null,
) {
    /** On a Friday whose own card is up and nothing else is on, the Friday card says it all. */
    val visible: Boolean get() = plan != null && plan.deeds.isNotEmpty()
}

data class DayDetails(val date: LocalDate, val log: DailyLogEntity?, val deeds: List<DeedLogEntity>)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val repository: IbadahRepository,
    private val checkIn: PrayerCheckIn,
    private val location: LocationRepository,
    private val notifier: WaktNotifier,
    private val clock: Clock,
    private val nightWatch: app.wakt.data.repository.NightWatchRepository,
    private val nightScheduler: app.wakt.reminders.NightWatchScheduler,
    private val jumuah: app.wakt.data.repository.JumuahRepository,
    private val deedLogger: app.wakt.data.repository.DeedLogger,
) : ViewModel() {

    /** Coarse tick: wakt boundaries and date rollover. The hero countdown ticks on its own each second. */
    private val now = flow { while (true) { emit(clock.instant()); delay(15_000) } }

    val friday: StateFlow<app.wakt.data.repository.JumuahState> = jumuah.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), app.wakt.data.repository.JumuahState())

    fun toggleSunnah(sunnah: app.wakt.domain.friday.FridaySunnah) = viewModelScope.launch {
        val s = friday.value
        s.friday?.let { jumuah.setDone(it, sunnah, sunnah !in s.done) }
    }

    /** "I prayed Jumu'ah" on the Friday card: logs Friday's Dhuhr slot as prayed in congregation. */
    fun jumuahPrayed() = viewModelScope.launch {
        val date = friday.value.friday?.date ?: return@launch
        checkIn.checkIn(date, app.wakt.domain.model.Prayer.DHUHR, PrayerStatus.ON_TIME)
    }

    val day: StateFlow<DayCardState> = combine(preferences.preferences, now, DayPreview.selected) { prefs, instant, previewIndex ->
            val sample = previewIndex?.let { DayPreview.samples[it] }
            if (sample != null) {
                val d = sample.find(LocalDate.now(clock))
                return@combine Triple(app.wakt.domain.day.DayGuide.plan(d, 0, sample.excused, d.plusDays(1).takeIf { sample.night }), sample.excused, sample.label)
            }
            val date = LocalDate.now(clock)
            val zone = clock.zone
            val windows = prefs.location?.let { PrayerTimeEngine.windows(it, date, prefs.calculationMethod, prefs.asrMadhab) }.orEmpty()
            fun start(p: app.wakt.domain.model.Prayer, fallbackHour: Int) =
                windows.firstOrNull { it.prayer == p }?.start ?: java.time.LocalTime.of(fallbackHour, 0).atDate(date).atZone(zone).toInstant()
            // Night belongs to the day ahead: after Maghrib that's tomorrow, before Fajr it's today.
            val nightAhead = when {
                !instant.isBefore(start(app.wakt.domain.model.Prayer.MAGHRIB, 18)) -> date.plusDays(1)
                instant.isBefore(start(app.wakt.domain.model.Prayer.FAJR, 5)) -> date
                else -> null
            }
            val excused = prefs.excusedSince != null
            // Friday has its own card when Jumu'ah is on; and after Maghrib, Friday is over.
            Triple(app.wakt.domain.day.DayGuide.plan(date, prefs.hijriOffset, excused, nightAhead, hideFriday = prefs.jumuahEnabled || nightAhead == date.plusDays(1)), excused, null)
        }
        // The tick only matters when it changes the plan (new day, Maghrib, Fajr): don't re-query on every one.
        .distinctUntilChanged()
        .flatMapLatest { (plan, excused, preview) ->
            val date = if (preview != null) LocalDate.now(clock) else plan.date
            combine(repository.observeDay(date), repository.observeDeeds(date)) { log, deeds ->
                val fard = log?.fard ?: app.wakt.domain.model.FardDay()
                val entries = deeds.map { it.toEntry() }
                val done = plan.deeds.mapNotNull { d ->
                    deeds.lastOrNull { it.category == d.category && (d.category != app.wakt.domain.model.DeedCategory.DAY_DEED || it.customLabel == d.name) }
                        ?.let { d to it.id }
                }.toMap()
                DayCardState(
                    plan = plan,
                    done = done,
                    nextXp = plan.deeds.associateWith { app.wakt.domain.engine.XpEngine.marginalXp(fard, entries, app.wakt.domain.model.DeedEntry(it.category)) },
                    excused = excused,
                    preview = preview,
                )
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayCardState())

    /** Ticks a day deed (logging its Hasanah) or unticks it (removing that log). */
    fun toggleDayDeed(deed: app.wakt.domain.day.DayDeed) = viewModelScope.launch {
        val s = day.value
        if (s.preview != null) return@launch
        val date = s.plan?.date ?: return@launch
        val id = s.done[deed]
        if (id != null) deedLogger.remove(id)
        else deedLogger.log(date, deed.category, label = deed.name.takeIf { deed.category == app.wakt.domain.model.DeedCategory.DAY_DEED })
    }

    val night: StateFlow<app.wakt.data.repository.NightWatchState> = nightWatch.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), app.wakt.data.repository.NightWatchState())

    fun goToSleep() = viewModelScope.launch { nightScheduler.goToSleep() }
    fun stillUp() = viewModelScope.launch { nightWatch.stillUp() }
    fun tahajjudDone() = viewModelScope.launch { night.value.night?.let { nightWatch.logTahajjud(it) } }

    private val today = now.map { LocalDate.now(clock) }.distinctUntilChanged()
    private val logs = today.flatMapLatest { repository.observeHeatmap(HeatmapGrid(it).start.minusDays(1), it) }
        .map { list -> list.associateBy { it.date } }
    private val permissions = MutableStateFlow(notifier.canPost())

    val state: StateFlow<HomeState> = combine(preferences.preferences, now, logs, repository.observeStats(), permissions) { prefs, instant, logs, stats, canNotify ->
        val date = LocalDate.now(clock)
        val around = prefs.location?.let { PrayerTimeEngine.windowsAround(it, date, prefs.calculationMethod, prefs.asrMadhab) }.orEmpty()
        HomeState(
            loaded = true,
            today = date,
            windows = around.filter { it.date == PrayerTimeEngine.salahDay(around, date, instant) },
            active = PrayerTimeEngine.activeWindow(around, instant),
            next = around.firstOrNull { it.start.isAfter(instant) },
            logs = logs,
            stats = stats,
            locationLabel = prefs.locationLabel,
            needsLocation = prefs.location == null,
            needsNotifications = !canNotify,
            excused = prefs.excusedSince != null,
            hijriOffset = prefs.hijriOffset,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    private val _details = MutableStateFlow<DayDetails?>(null)
    val details: StateFlow<DayDetails?> = _details

    fun onResume() { permissions.value = notifier.canPost() }

    fun checkIn(window: WaktWindow, status: PrayerStatus) = viewModelScope.launch {
        checkIn.checkIn(window.date, window.prayer, status)
    }

    fun useDeviceLocation() = viewModelScope.launch { location.refreshFromDevice() }

    fun openDay(date: LocalDate) = viewModelScope.launch {
        _details.value = DayDetails(date, repository.getDay(date), repository.getDeeds(date))
    }

    fun closeDay() { _details.value = null }

    fun isStarted(window: WaktWindow): Boolean = !Instant.now(clock).isBefore(window.start)
}
