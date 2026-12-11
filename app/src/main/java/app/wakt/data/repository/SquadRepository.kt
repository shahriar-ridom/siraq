package app.wakt.data.repository

import app.wakt.data.remote.GoalKind
import app.wakt.data.local.dao.NudgeOutboxDao
import app.wakt.data.local.dao.SquadDao
import app.wakt.data.local.dao.SquadMemberDao
import app.wakt.data.local.entity.NudgeOutboxEntity
import app.wakt.data.local.entity.SquadEntity
import app.wakt.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import app.wakt.data.local.entity.SquadMemberCacheEntity
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Offline view of squads; SquadSync fills these tables from Supabase. */
@Singleton
class SquadRepository @Inject constructor(
    private val squadDao: SquadDao,
    private val memberDao: SquadMemberDao,
    private val outbox: NudgeOutboxDao,
    private val syncScheduler: SyncScheduler,
    private val clock: Clock,
) {
    private val _pendingInvite = MutableStateFlow<String?>(null)
    /** Invite code from a wakt://join/<code> link, waiting for the Squads screen to offer it. */
    val pendingInvite: StateFlow<String?> = _pendingInvite.asStateFlow()

    fun offerInvite(code: String) { _pendingInvite.value = code }
    fun consumeInvite() { _pendingInvite.value = null }

    fun observeSquads(): Flow<List<SquadEntity>> = squadDao.observeAll()

    fun observeMembers(squadId: String, seasonal: Boolean): Flow<List<SquadMemberCacheEntity>> =
        if (seasonal) memberDao.observeSeasonLeaderboard(squadId) else memberDao.observeLifetimeLeaderboard(squadId)

    /** Records the nudge (rate limit: one per member per wakt) and queues it for delivery. */
    suspend fun nudge(squadId: String, userId: String, waktKey: String) {
        memberDao.markNudged(squadId, userId, waktKey)
        outbox.enqueue(NudgeOutboxEntity(squadId, userId, waktKey, clock.millis()))
        syncScheduler.syncNow()
    }

    /** Debug builds only: a sample squad so the screen can be exercised before the backend exists. */
    suspend fun seedDemoSquad() {
        val now = clock.millis()
        squadDao.upsert(SquadEntity("demo", "Masjid Brothers", "WAKT-7Q2", goalKind = GoalKind.FAJR_WEEK, goalTarget = 35, goalProgress = 23, updatedAt = now))
        squadDao.upsert(SquadEntity("demo2", "Family", "WAKT-F4M", goalKind = GoalKind.QURAN_PAGES, goalTarget = 300, goalProgress = 112, updatedAt = now))
        fun m(squad: String, id: String, name: String, life: Int, season: Int, streak: Int, levels: List<Int>) =
            SquadMemberCacheEntity(squad, id, name, null, life, season, streak, levels, updatedAt = now)
        memberDao.replaceSquad("demo", listOf(
            m("demo", "u1", "Rafi", 12_400, 2_150, 21, listOf(3, 4, 3, 3, 4, 4, 3)),
            m("demo", "u2", "Tanvir", 5_300, 1_720, 9, listOf(2, 3, 3, 1, 3, 3, 2)),
            m("demo", "u3", "Neel", 1_900, 980, 2, listOf(1, 0, 2, 3, 2, 1, 3)),
            m("demo", "u4", "Rakib", 37_800, 2_900, 64, listOf(4, 4, 4, 4, 4, 3, 4)),
        ))
        memberDao.replaceSquad("demo2", listOf(
            m("demo2", "f1", "Ammu", 22_000, 1_400, 40, listOf(3, 3, 4, 3, 3, 3, 3)),
            m("demo2", "f2", "Abbu", 8_800, 1_100, 12, listOf(3, 2, 3, 3, 1, 3, 3)),
        ))
    }
}
