package app.wakt.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.local.entity.UserStatsEntity
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.IbadahRepository
import app.wakt.ui.components.HeatmapGrid
import app.wakt.ui.home.DayDetails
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
import java.time.LocalDate
import javax.inject.Inject

data class ProgressState(
    val today: LocalDate = LocalDate.now(),
    /** Contribution level (0..4) of each day of the past year that has a log. */
    val levels: Map<LocalDate, Int> = emptyMap(),
    val stats: UserStatsEntity? = null,
    val excused: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProgressViewModel @Inject constructor(
    preferences: UserPreferencesRepository,
    private val repository: IbadahRepository,
    clock: Clock,
) : ViewModel() {
    private val today = flow { while (true) { emit(LocalDate.now(clock)); delay(15_000) } }.distinctUntilChanged()
    private val year = today.flatMapLatest { date ->
        repository.observeHeatmap(HeatmapGrid(date).start, date).map { logs -> date to logs.associate { it.date to it.contributionLevel } }
    }

    val state: StateFlow<ProgressState> = combine(year, repository.observeStats(), preferences.preferences) { (date, levels), stats, prefs ->
        ProgressState(date, levels, stats, prefs.excusedSince != null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState())

    private val _details = MutableStateFlow<DayDetails?>(null)
    val details: StateFlow<DayDetails?> = _details

    fun openDay(date: LocalDate) = viewModelScope.launch {
        _details.value = DayDetails(date, repository.getDay(date), repository.getDeeds(date))
    }

    fun closeDay() { _details.value = null }
}
