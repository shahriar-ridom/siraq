package app.wakt.ui.dhikr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.dhikr.Dua
import app.wakt.data.dhikr.DuaLibrary
import app.wakt.data.dhikr.DuaRepository
import app.wakt.data.dhikr.TasbihHaptics
import app.wakt.data.dhikr.TasbihHapticsMode
import app.wakt.data.dhikr.TasbihRepository
import app.wakt.data.dhikr.TasbihSaved
import app.wakt.data.repository.DeedLogger
import app.wakt.data.repository.IbadahRepository
import app.wakt.di.ApplicationScope
import app.wakt.domain.dhikr.Dhikr
import app.wakt.domain.dhikr.TasbihEngine
import app.wakt.domain.dhikr.TasbihMode
import app.wakt.domain.dhikr.TasbihProgress
import app.wakt.domain.dhikr.TasbihPulse
import app.wakt.domain.model.DeedCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** One dhikr in the current routine: what to say and how many times. */
data class TasbihStep(val dhikr: Dhikr?, val dua: Dua?, val target: Int)

data class TasbihUi(
    val loaded: Boolean = false,
    val saved: TasbihSaved = TasbihSaved(),
    val steps: List<TasbihStep> = emptyList(),
    val hapticsAvailable: Boolean = true,
) {
    val mode: TasbihMode get() = saved.mode
    val progress: TasbihProgress get() = saved.progress
    val targets: List<Int> get() = steps.map { it.target }
    val current: TasbihStep? get() = steps.getOrNull(progress.step)
    val finished: Boolean get() = steps.isNotEmpty() && TasbihEngine.isFinished(targets, progress)
    val fraction: Float get() = if (steps.isEmpty()) 0f else TasbihEngine.fraction(targets, progress)
    /** Single dhikr and duas let the user pick a target; routines are fixed. */
    val targetEditable: Boolean get() = mode is TasbihMode.Single || mode is TasbihMode.Dua
}

@HiltViewModel
class TasbihViewModel @Inject constructor(
    private val repository: TasbihRepository,
    private val duas: DuaRepository,
    private val haptics: TasbihHaptics,
    private val clock: Clock,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {
    private val _state = MutableStateFlow(TasbihUi(hapticsAvailable = haptics.available))
    val state: StateFlow<TasbihUi> = _state.asStateFlow()

    /** Fires on each completed target or routine step, for the ring's flash. */
    private val _pulses = MutableSharedFlow<TasbihPulse>(extraBufferCapacity = 8)
    val pulses: SharedFlow<TasbihPulse> = _pulses

    /** Latest state to persist. A StateFlow conflates, so a burst of taps is one write. */
    private val pending = MutableStateFlow<TasbihSaved?>(null)

    /** A mode picked before the saved state finished loading (e.g. from a Friday link); applied once it has. */
    private var requested: TasbihMode? = null

    init {
        viewModelScope.launch {
            val saved = repository.load()
            _state.value = TasbihUi(loaded = true, saved = saved, steps = stepsFor(saved), hapticsAvailable = haptics.available)
            requested?.let { requested = null; select(it) }
        }
        viewModelScope.launch { pending.filterNotNull().collect { repository.save(it) } }
    }

    /** A count made just before leaving the screen still gets written. */
    override fun onCleared() {
        pending.value?.let { last -> appScope.launch { repository.save(last) } }
    }

    fun tap() {
        val s = _state.value
        if (!s.loaded || s.steps.isEmpty()) return
        val result = TasbihEngine.tap(s.targets, s.progress)
        haptics.play(result.pulse, s.saved.haptics)
        if (result.pulse != TasbihPulse.TICK) _pulses.tryEmit(result.pulse)
        val today = LocalDate.now(clock)
        val todayCount = if (s.saved.todayDate == today) s.saved.todayCount + 1 else 1
        commit(s.saved.copy(progress = result.progress, todayDate = today, todayCount = todayCount, total = s.saved.total + 1))
    }

    fun undo() {
        val s = _state.value
        if (!s.loaded || s.steps.isEmpty()) return
        val back = TasbihEngine.undo(s.targets, s.progress)
        if (back == s.progress) return
        haptics.light(s.saved.haptics)
        val today = LocalDate.now(clock)
        val todayCount = if (s.saved.todayDate == today) (s.saved.todayCount - 1).coerceAtLeast(0) else 0
        commit(s.saved.copy(progress = back, todayDate = today, todayCount = todayCount, total = (s.saved.total - 1).coerceAtLeast(0)))
    }

    fun reset() {
        val s = _state.value
        if (!s.loaded) return
        haptics.light(s.saved.haptics)
        commit(s.saved.copy(progress = TasbihProgress()))
    }

    fun select(mode: TasbihMode) {
        val s = _state.value
        if (!s.loaded) { requested = mode; return }
        if (mode == s.mode) return
        viewModelScope.launch {
            val next = s.saved.copy(mode = mode, progress = TasbihProgress(), targetOverride = null)
            _state.update { it.copy(saved = next, steps = stepsFor(next)) }
            pending.value = next
        }
    }

    /** null = the dhikr's own default; 0 = no limit. */
    fun setTarget(target: Int?) {
        if (!_state.value.loaded) return
        val next = _state.value.saved.copy(targetOverride = target, progress = TasbihProgress())
        viewModelScope.launch {
            _state.update { it.copy(saved = next, steps = stepsFor(next)) }
            pending.value = next
        }
    }

    fun setHaptics(mode: TasbihHapticsMode) {
        commit(_state.value.saved.copy(haptics = mode))
        haptics.play(TasbihPulse.MILESTONE, mode) // a sample of how it feels
    }

    /** Every write starts from the loaded state; before it loads, [TasbihUi.saved] is an empty default and must never be persisted. */
    private fun commit(saved: TasbihSaved) {
        if (!_state.value.loaded) return
        _state.update { it.copy(saved = saved) }
        pending.value = saved
    }

    private suspend fun stepsFor(saved: TasbihSaved): List<TasbihStep> = when (val m = saved.mode) {
        is TasbihMode.Routine -> m.routine.steps.map { (d, n) -> TasbihStep(d, null, n) }
        is TasbihMode.Single -> listOf(TasbihStep(m.dhikr, null, saved.targetOverride ?: m.dhikr.defaultTarget))
        is TasbihMode.Dua -> {
            val dua = duas.library().dua(m.duaId)
            if (dua == null) listOf(TasbihStep(null, null, 0))
            else listOf(TasbihStep(null, dua, saved.targetOverride ?: dua.repeat.coerceAtLeast(1)))
        }
        TasbihMode.Free -> listOf(TasbihStep(null, null, 0))
    }
}

data class DuasUi(
    val library: DuaLibrary? = null,
    val favorites: Set<String> = emptySet(),
    /** Morning/evening adhkar sessions logged today, toward the deed's daily cap. */
    val adhkarDone: Int = 0,
    val adhkarNextXp: Int = 0,
) {
    val adhkarCap: Int get() = DeedCategory.ADHKAR.dailyCap
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DuasViewModel @Inject constructor(
    private val repository: DuaRepository,
    ibadah: IbadahRepository,
    private val logger: DeedLogger,
    private val clock: Clock,
) : ViewModel() {
    private val library = flow { emit(repository.library()) }
    private val today = flow { while (true) { emit(LocalDate.now(clock)); delay(60_000) } }.distinctUntilChanged()

    private val adhkar = today.flatMapLatest { date ->
        combine(ibadah.observeDay(date), ibadah.observeDeeds(date)) { day, deeds ->
            val fard = day?.fard ?: app.wakt.domain.model.FardDay()
            val entries = deeds.map { it.toEntry() }
            entries.filter { it.category == DeedCategory.ADHKAR }.sumOf { it.quantity } to
                app.wakt.domain.engine.XpEngine.marginalXp(fard, entries, app.wakt.domain.model.DeedEntry(DeedCategory.ADHKAR))
        }
    }

    val state: StateFlow<DuasUi> = combine(library, repository.favorites, adhkar) { lib, favs, (done, xp) ->
        DuasUi(lib, favs, done, xp)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DuasUi())

    fun toggleFavorite(id: String) = viewModelScope.launch { repository.toggleFavorite(id) }

    fun logAdhkar() = viewModelScope.launch { logger.log(LocalDate.now(clock), DeedCategory.ADHKAR) }
}
