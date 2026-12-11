package app.wakt.ui.squads

import app.wakt.core.i18n.L10n
import app.wakt.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wakt.BuildConfig
import app.wakt.data.local.entity.SquadEntity
import app.wakt.data.local.entity.SquadMemberCacheEntity
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.remote.Backend
import app.wakt.data.remote.SquadSync
import app.wakt.data.remote.SyncStatus
import app.wakt.data.repository.IbadahRepository
import app.wakt.data.repository.SquadRepository
import app.wakt.domain.engine.LunarSeason
import app.wakt.domain.engine.RankEngine
import app.wakt.domain.model.Rank
import app.wakt.domain.prayer.PrayerTimeEngine
import app.wakt.domain.prayer.WaktWindow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class SquadsState(
    val squads: List<SquadEntity> = emptyList(),
    val selected: SquadEntity? = null,
    val members: List<SquadMemberCacheEntity> = emptyList(),
    val seasonal: Boolean = true,
    val rank: Rank = RankEngine.rankFor(0),
    /** Formatted on screen, so the label follows a language switch. */
    val seasonId: Int = 0,
    /** Key of the wakt in progress; nudges are allowed once per member per key. */
    val activeWakt: WaktWindow? = null,
    val backendConfigured: Boolean = false,
    val myUserId: String? = null,
    val sync: SyncStatus = SyncStatus(),
    val showDemoSeed: Boolean = BuildConfig.DEBUG,
)

/** State of the create / join sheet. */
data class SquadForm(
    val open: Boolean = false,
    val joining: Boolean = false,
    val displayName: String = "",
    val squadName: String = "",
    val goalKind: String = app.wakt.data.remote.GoalKind.FAJR_WEEK,
    val code: String = "",
    val busy: Boolean = false,
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SquadsViewModel @Inject constructor(
    private val squads: SquadRepository,
    private val squadSync: SquadSync,
    private val backend: Backend,
    accounts: app.wakt.data.remote.AccountRepository,
    repository: IbadahRepository,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) : ViewModel() {

    private val selectedId = MutableStateFlow<String?>(null)
    private val seasonal = MutableStateFlow(true)
    private val myUserId = MutableStateFlow<String?>(null)
    private val tick = flow { while (true) { emit(clock.instant()); delay(60_000) } }

    private val _form = MutableStateFlow(SquadForm())
    val form: StateFlow<SquadForm> = _form.asStateFlow()

    private val squadList = squads.observeSquads()
    private val selectedSquad = combine(squadList, selectedId) { list, id -> list.firstOrNull { it.id == id } ?: list.firstOrNull() }
    private val members = combine(selectedSquad, seasonal) { s, seasonal -> s to seasonal }
        .flatMapLatest { (s, seasonal) -> if (s == null) flowOf(emptyList()) else squads.observeMembers(s.id, seasonal) }
    private val activeWakt = combine(preferences.preferences, tick) { prefs, now ->
        prefs.location?.let { PrayerTimeEngine.activeWindow(PrayerTimeEngine.windowsAround(it, LocalDate.now(clock), prefs.calculationMethod, prefs.asrMadhab), now) }
    }
    private val header = combine(squadList, selectedSquad, seasonal, repository.observeStats(), activeWakt) { list, selected, seasonal, stats, wakt ->
        SquadsState(
            squads = list,
            selected = selected,
            seasonal = seasonal,
            rank = RankEngine.rankFor(if (seasonal) stats?.seasonXp ?: 0 else stats?.lifetimeXp ?: 0),
            seasonId = LunarSeason.idFor(LocalDate.now(clock)),
            activeWakt = wakt,
            backendConfigured = backend.isConfigured,
        )
    }

    val state: StateFlow<SquadsState> = combine(header, members, squadSync.status, myUserId) { h, m, sync, me ->
        h.copy(members = m, sync = sync, myUserId = me)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SquadsState(backendConfigured = backend.isConfigured))

    init {
        // Follows sign-in and sign-out, so "you" stays marked on the right member card.
        viewModelScope.launch { accounts.account.collect { myUserId.value = runCatching { backend.userIdOrNull() }.getOrNull() } }
        viewModelScope.launch {
            squads.pendingInvite.collect { code ->
                if (code != null) {
                    openForm(joining = true, code = code)
                    squads.consumeInvite()
                }
            }
        }
    }

    fun select(id: String) { selectedId.value = id }
    fun setSeasonal(value: Boolean) { seasonal.value = value }

    fun nudge(member: SquadMemberCacheEntity) = viewModelScope.launch {
        val wakt = state.value.activeWakt ?: return@launch
        squads.nudge(member.squadId, member.userId, wakt.key)
    }

    fun refresh() = viewModelScope.launch {
        squadSync.sync()
        myUserId.value = backend.userIdOrNull()
    }

    fun openForm(joining: Boolean, code: String = "") = viewModelScope.launch {
        _form.value = SquadForm(open = true, joining = joining, displayName = preferences.current().displayName, code = code)
    }

    fun closeForm() { _form.value = _form.value.copy(open = false) }
    fun updateForm(change: (SquadForm) -> SquadForm) { _form.value = change(_form.value).copy(error = null) }

    fun submitForm() = viewModelScope.launch {
        val f = _form.value
        val error = when {
            f.displayName.isBlank() -> L10n.str(R.string.err_name)
            !f.joining && f.squadName.isBlank() -> L10n.str(R.string.err_squad_name)
            f.joining && SquadSync.normalizeCode(f.code).length != 8 -> L10n.str(R.string.err_code)
            else -> null
        }
        if (error != null) { _form.value = f.copy(error = error); return@launch }
        _form.value = f.copy(busy = true, error = null)
        preferences.setDisplayName(f.displayName)
        runCatching {
            if (f.joining) squadSync.joinSquad(f.code) else squadSync.createSquad(f.squadName, f.goalKind)
        }.onSuccess { squad ->
            selectedId.value = squad.id
            myUserId.value = backend.userIdOrNull()
            _form.value = SquadForm()
        }.onFailure { e ->
            _form.value = f.copy(busy = false, error = if (e is IllegalArgumentException) e.message else SquadSync.describe(e))
        }
    }

    fun leave(squad: SquadEntity) = viewModelScope.launch {
        runCatching { squadSync.leaveSquad(squad.id) }
        selectedId.value = null
    }

    fun seedDemo() = viewModelScope.launch { squads.seedDemoSquad() }
}
