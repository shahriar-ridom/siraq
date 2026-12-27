package app.wakt.ui.settings

import app.wakt.core.i18n.L10n
import app.wakt.R
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.location.LocationRepository
import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.IbadahRepository
import app.wakt.data.repository.SquadRepository
import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.domain.prayer.PrayerTimeEngine
import app.wakt.domain.prayer.WaktEventType
import app.wakt.domain.prayer.WaktWindow
import app.wakt.reminders.AdhanScheduler
import app.wakt.reminders.WaktNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject

data class Permissions(val notifications: Boolean, val location: Boolean, val exactAlarms: Boolean, val promoted: Boolean?)

/** Bangla then English. [hadith] is empty while no hadith files are bundled. */
data class Sources(val quran: List<app.wakt.data.quran.TranslationEdition>, val hadith: List<app.wakt.data.hadith.HadithEdition>)

data class SettingsState(
    val prefs: UserPreferences = UserPreferences(),
    val permissions: Permissions = Permissions(false, false, false, null),
    val summary: AdhanScheduler.Summary? = null,
    val message: String? = null,
    val sources: Sources? = null,
    /** Debug: the Friday reminder the next preview tap posts. */
    val nextFridayPhase: app.wakt.domain.friday.FridayPhase = app.wakt.domain.friday.FridayPhase.EVE,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: UserPreferencesRepository,
    private val location: LocationRepository,
    private val scheduler: AdhanScheduler,
    private val notifier: WaktNotifier,
    private val repository: IbadahRepository,
    private val squads: SquadRepository,
    private val clock: Clock,
    private val nightWatch: app.wakt.data.repository.NightWatchRepository,
    private val jumuahScheduler: app.wakt.reminders.JumuahScheduler,
    private val quran: app.wakt.data.quran.QuranRepository,
    private val hadiths: app.wakt.data.hadith.HadithRepository,
) : ViewModel() {

    private val local = MutableStateFlow(SettingsState())

    /** Every bundled text with its publisher and version, for the Sources sheet. */
    fun loadSources() = viewModelScope.launch {
        val quranEditions = listOf("bn", "en").map { quran.edition(it) }
        val hadithEditions = listOf("bn", "en").mapNotNull { hadiths.edition(it) }
        local.update { it.copy(sources = Sources(quranEditions, hadithEditions)) }
    }

    val state: StateFlow<SettingsState> = combine(local, preferences.preferences) { s, p -> s.copy(prefs = p) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState())

    init {
        viewModelScope.launch {
            preferences.preferences
                .map { listOf(it.location, it.calculationMethod, it.asrMadhab, it.excusedSince, it.nudgeMinutesBeforeEnd, it.muteRemindersWhenExcused) }
                .distinctUntilChanged()
                .collect { refreshSummary() }
        }
    }

    fun onResume() {
        val nm = context.getSystemService(NotificationManager::class.java)
        local.update {
            it.copy(permissions = Permissions(
                notifications = notifier.canPost(),
                location = location.hasPermission(),
                exactAlarms = scheduler.canScheduleExact(),
                promoted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) nm.canPostPromotedNotifications() else null,
            ))
        }
    }

    fun useDeviceLocation() = viewModelScope.launch {
        val point = location.refreshFromDevice()
        say(L10n.str(if (point == null) R.string.location_failed else R.string.location_updated))
    }

    /** [tag] is "" for the phone's language, else "en" or "bn". Android recreates the screens itself. */
    fun setLanguage(tag: String) {
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.forLanguageTags(tag))
        notifier.ensureChannels() // rename the notification channels into the new language
        viewModelScope.launch { app.wakt.widget.WaktWidget.refresh(context) }
    }

    fun setMethod(m: CalculationMethodPref) = viewModelScope.launch { preferences.setCalculationMethod(m) }
    fun setMadhab(m: AsrMadhab) = viewModelScope.launch { preferences.setAsrMadhab(m) }
    fun setNudgeMinutes(minutes: Int) = viewModelScope.launch { preferences.setNudgeMinutesBeforeEnd(minutes) }
    fun setExcused(on: Boolean) = viewModelScope.launch { repository.setExcusedMode(on) }
    fun setMuteWhenExcused(on: Boolean) = viewModelScope.launch { preferences.setMuteRemindersWhenExcused(on) }
    fun setDynamicColor(on: Boolean) = viewModelScope.launch { preferences.setDynamicColor(on) }
    fun setNightWatch(on: Boolean) = viewModelScope.launch { preferences.setNightWatchEnabled(on) }
    fun setJumuah(on: Boolean) = viewModelScope.launch { preferences.setJumuahEnabled(on) }
    fun setJumuahAttend(on: Boolean) = viewModelScope.launch { preferences.setJumuahAttend(on) }
    fun setDailyHadith(on: Boolean) = viewModelScope.launch { preferences.setDailyHadith(on) }
    fun setHijriOffset(days: Int) = viewModelScope.launch { preferences.setHijriOffset(days) }
    fun setKhutbah(minutes: Int) = viewModelScope.launch { preferences.setKhutbahMinutes(minutes) }

    /** Debug: posts each Friday reminder in turn, one per tap. */
    fun previewFriday() = viewModelScope.launch {
        val phase = local.value.nextFridayPhase
        jumuahScheduler.preview(phase)
        val reminders = app.wakt.domain.friday.FridayPhase.entries.drop(1)
        local.value = local.value.copy(nextFridayPhase = reminders[(reminders.indexOf(phase) + 1) % reminders.size])
    }
    fun setBedtime(minutes: Int) = viewModelScope.launch { preferences.setBedtimeMinutes(minutes) }
    fun setThemeMode(mode: app.wakt.data.preferences.ThemeMode) = viewModelScope.launch { preferences.setThemeMode(mode) }

    // ── Developer (debug builds) ──

    private suspend fun refreshSummary() {
        val summary = scheduler.rescheduleAll()
        local.update { it.copy(summary = summary) }
    }

    fun reschedule() = viewModelScope.launch { refreshSummary() }
    fun previewStart() = withPreviewWindow { notifier.showWaktStart(it, clock.instant()) }
    fun previewNudge() = withPreviewWindow { notifier.showUrgencyNudge(it, clock.instant()) }
    fun previewOngoing() = withPreviewWindow { notifier.showOngoing(it, clock.instant(), state.value.prefs.nudgeMinutesBeforeEnd) }
    /** The night reminder for the current phase, or the last-third one by day. */
    fun previewNight() = viewModelScope.launch {
        val prefs = preferences.current()
        val now = clock.instant()
        val night = nightWatch.nightAt(prefs, now)
        val phase = night.phaseAt(now).takeIf { it != app.wakt.domain.night.NightPhase.CALM } ?: app.wakt.domain.night.NightPhase.LAST_THIRD
        notifier.showNight(phase, night, now, excused = prefs.excusedSince != null)
    }
    fun seedDemoSquads() = viewModelScope.launch { squads.seedDemoSquad(); say("Demo squads loaded") }

    /** A real START alarm in 60 s through AlarmManager → AlarmReceiver. */
    fun fireStartAlarmSoon() = withPreviewWindow { w ->
        val now = clock.instant()
        val window = w.copy(start = now.plusSeconds(60), end = now.plus(Duration.ofMinutes(30)))
        scheduler.scheduleTestEvent(window, WaktEventType.START, window.start)
        say("START alarm for ${window.prayer.name} in 60 s")
    }

    /** The real active wakt, or the next prayer squeezed into a 30-min window around now. */
    private fun withPreviewWindow(show: (WaktWindow) -> Unit) {
        val prefs = state.value.prefs
        val point = prefs.location ?: return say("Set a location first")
        val now = clock.instant()
        val windows = PrayerTimeEngine.windows(point, LocalDate.now(clock), prefs.calculationMethod, prefs.asrMadhab)
        val window = windows.firstOrNull { now in it }
            ?: (windows.firstOrNull { it.start.isAfter(now) } ?: windows.last())
                .copy(start = now.minus(Duration.ofMinutes(5)), end = now.plus(Duration.ofMinutes(25)))
        show(window)
    }

    private fun say(message: String) = local.update { it.copy(message = message) }
}
