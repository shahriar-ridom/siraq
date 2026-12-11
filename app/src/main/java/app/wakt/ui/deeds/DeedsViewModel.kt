package app.wakt.ui.deeds

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.data.local.entity.DeedLogEntity
import app.wakt.data.repository.DeedLogger
import app.wakt.data.repository.IbadahRepository
import app.wakt.domain.engine.XpEngine
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.DeedEntry
import app.wakt.domain.model.FardDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class Quest(
    val category: DeedCategory,
    val done: Int,
    /** XP one more unit would earn now (0 = capped). */
    val nextXp: Int,
) {
    val capped: Boolean get() = done >= category.dailyCap
    val progress: Float get() = (done.toFloat() / category.dailyCap).coerceIn(0f, 1f)
}

data class DeedsState(
    val date: LocalDate = LocalDate.now(),
    val fard: FardDay = FardDay(),
    val deeds: List<DeedLogEntity> = emptyList(),
    val quests: List<Quest> = emptyList(),
    val deedXpToday: Int = 0,
) {
    val multiplierActive: Boolean get() = fard.isComplete
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DeedsViewModel @Inject constructor(
    private val repository: IbadahRepository,
    private val logger: DeedLogger,
    private val clock: Clock,
    @app.wakt.di.ApplicationScope private val appScope: kotlinx.coroutines.CoroutineScope,
) : ViewModel() {

    private val today = flow { while (true) { emit(LocalDate.now(clock)); delay(60_000) } }.distinctUntilChanged()

    val state: StateFlow<DeedsState> = today.flatMapLatest { date ->
        combine(repository.observeDay(date), repository.observeDeeds(date)) { day, deeds ->
            val fard = day?.fard ?: FardDay()
            val entries = deeds.map { it.toEntry() }
            DeedsState(
                date = date,
                fard = fard,
                deeds = deeds,
                quests = DeedCategory.entries.filter { it.manual }.map { c ->
                    Quest(c, entries.filter { it.category == c }.sumOf { it.quantity }, XpEngine.marginalXp(fard, entries, DeedEntry(c)))
                },
                deedXpToday = XpEngine.calculateDay(fard, entries).deedXp,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DeedsState())

    fun log(category: DeedCategory, quantity: Int = 1, label: String? = null) = viewModelScope.launch {
        logger.log(state.value.date, category, quantity, label?.trim()?.takeIf { it.isNotEmpty() })
    }

    /** Deeds tapped for removal, still undoable. The row stays, struck through, until it commits. */
    val pendingRemovals = kotlinx.coroutines.flow.MutableStateFlow<Set<Long>>(emptySet())
    private val removalJobs = mutableMapOf<Long, kotlinx.coroutines.Job>()

    /**
     * Removes a logged deed after a short grace period, so a mis-tap can be undone. The wait runs
     * in the app scope: leaving the screen still commits the removal rather than silently dropping it.
     */
    fun remove(id: Long) {
        if (id in removalJobs) return
        pendingRemovals.value = pendingRemovals.value + id
        removalJobs[id] = appScope.launch {
            delay(UNDO_WINDOW_MS)
            logger.remove(id)
            removalJobs.remove(id)
            pendingRemovals.value = pendingRemovals.value - id
        }
    }

    fun undoRemove(id: Long) {
        removalJobs.remove(id)?.cancel()
        pendingRemovals.value = pendingRemovals.value - id
    }

    private companion object {
        const val UNDO_WINDOW_MS = 4_000L
    }
}
