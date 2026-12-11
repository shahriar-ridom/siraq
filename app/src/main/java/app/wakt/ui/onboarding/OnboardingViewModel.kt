package app.wakt.ui.onboarding

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.location.LocationRepository
import app.wakt.data.preferences.ThemeMode
import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.reminders.AdhanScheduler
import app.wakt.reminders.WaktNotifier
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SetupPermissions(
    val location: Boolean = false,
    /** The phone's own location switch (quick settings), separate from the app's permission. */
    val locationServices: Boolean = true,
    val notifications: Boolean = false,
    /** Null where the phone doesn't gate exact alarms (before Android 12). */
    val exactAlarms: Boolean? = null,
)

data class OnboardingState(
    val prefs: UserPreferences = UserPreferences(),
    val permissions: SetupPermissions = SetupPermissions(),
    val locating: Boolean = false,
    /** True when a location fix was asked for and none came (GPS off, indoors). */
    val locationFailed: Boolean = false,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: UserPreferencesRepository,
    private val location: LocationRepository,
    private val notifier: WaktNotifier,
    private val scheduler: AdhanScheduler,
) : ViewModel() {
    private val local = MutableStateFlow(OnboardingState())

    val state: StateFlow<OnboardingState> = combine(local, preferences.preferences) { s, p -> s.copy(prefs = p) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingState())

    init { refreshPermissions() }

    fun refreshPermissions() = local.update {
        it.copy(permissions = SetupPermissions(
            location = location.hasPermission(),
            locationServices = location.servicesEnabled(),
            notifications = notifier.canPost(),
            exactAlarms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) scheduler.canScheduleExact() else null,
        ))
    }

    /** After the location permission is granted: one fix, saved, which schedules every wakt. */
    fun locate() = viewModelScope.launch {
        refreshPermissions()
        if (!location.hasPermission()) return@launch
        local.update { it.copy(locating = true, locationFailed = false) }
        val point = location.refreshFromDevice()
        local.update { it.copy(locating = false, locationFailed = point == null) }
    }

    /** [tag] "en" or "bn". Android recreates the activity in the new language. */
    fun setLanguage(tag: String) {
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.forLanguageTags(tag))
        notifier.ensureChannels()
    }

    fun setMethod(m: CalculationMethodPref) = viewModelScope.launch { preferences.setCalculationMethod(m) }
    fun setMadhab(m: AsrMadhab) = viewModelScope.launch { preferences.setAsrMadhab(m) }
    fun setTheme(m: ThemeMode) = viewModelScope.launch { preferences.setThemeMode(m) }
    fun setNightWatch(on: Boolean) = viewModelScope.launch { preferences.setNightWatchEnabled(on) }
    fun setJumuah(on: Boolean) = viewModelScope.launch { preferences.setJumuahEnabled(on) }
    fun setName(name: String) = viewModelScope.launch { if (name.isNotBlank()) preferences.setDisplayName(name) }

    /** Leaves setup. [tour] false marks the tour as seen, so it never starts by itself. */
    fun finish(tour: Boolean) = viewModelScope.launch {
        preferences.setTourSeen(!tour)
        preferences.setOnboarded(true)
    }
}
