package app.wakt.data.remote

import app.wakt.core.i18n.L10n
import app.wakt.R
import app.wakt.data.local.dao.DailyLogDao
import app.wakt.data.local.dao.DeedLogDao
import app.wakt.data.local.dao.NudgeOutboxDao
import app.wakt.data.local.dao.SquadDao
import app.wakt.data.local.dao.SquadMemberDao
import app.wakt.data.local.dao.UserStatsDao
import app.wakt.data.local.entity.SquadEntity
import app.wakt.data.local.entity.SquadMemberCacheEntity
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.domain.engine.LunarSeason
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import app.wakt.data.repository.IbadahRepository
import app.wakt.data.repository.RemoteDay
import app.wakt.domain.prayer.PrayerTimeEngine
import app.wakt.domain.prayer.WaktWindow
import app.wakt.reminders.PrayerCheckIn
import app.wakt.reminders.WaktNotifier
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class SyncStatus(val running: Boolean = false, val lastSuccess: Instant? = null, val error: String? = null)

/**
 * Two-way reconciliation with Supabase. Room stays authoritative for this user's own data:
 * we push raw statuses/deed counts (the server recomputes XP) and pull only squad views.
 */
@Singleton
class SquadSync @Inject constructor(
    private val backend: Backend,
    private val dailyDao: DailyLogDao,
    private val deedDao: DeedLogDao,
    private val statsDao: UserStatsDao,
    private val squadDao: SquadDao,
    private val memberDao: SquadMemberDao,
    private val outbox: NudgeOutboxDao,
    private val preferences: UserPreferencesRepository,
    private val checkIn: PrayerCheckIn,
    private val notifier: WaktNotifier,
    private val clock: Clock,
    private val ibadah: IbadahRepository,
) {
    private val mutex = Mutex()
    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    /** Full round trip. Returns false on a failure worth retrying (network, server). */
    suspend fun sync(): Boolean = mutex.withLock {
        if (!backend.isConfigured) return true
        _status.value = _status.value.copy(running = true)
        try {
            val uid = backend.userId()
            adoptAccount(uid)
            restoreHistory(uid)
            pushProfile(uid)
            pushDailyLogs()
            sendNudges()
            pullSquads(uid)
            deliverNudges(uid)
            _status.value = SyncStatus(lastSuccess = clock.instant())
            true
        } catch (e: SignInNeededException) {
            // Trying again can't help; the account card asks the person to sign in.
            _status.value = _status.value.copy(running = false, error = describe(e))
            true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            _status.value = _status.value.copy(running = false, error = describe(e))
            false
        }
    }

    /**
     * The signed-in account changed (Google sign-in to an account that already existed, or sign
     * out). Squads belonged to the old account, so their cache goes; every local day is pushed
     * again to the new one, and its own history is merged in on the next sync.
     */
    suspend fun onAccountChanged() = mutex.withLock {
        squadDao.clear()
        memberDao.clear()
        outbox.clear()
        dailyDao.markAllPending()
        preferences.setHistoryRestoredFor(null)
        _status.value = SyncStatus()
    }

    /**
     * "Synced" marks only mean something for the account they were pushed to. A different
     * account (new server, sign-in to an existing account, sign-out) gets every day again,
     * and the old account's squads leave the cache.
     */
    private suspend fun adoptAccount(uid: String) {
        if (preferences.syncedFor() == uid) return
        squadDao.clear()
        memberDao.clear()
        outbox.clear()
        dailyDao.markAllPending()
        preferences.setSyncedFor(uid)
    }

    /** Once per account: pull every day it has on the server and merge it into Room. */
    private suspend fun restoreHistory(uid: String) {
        if (preferences.historyRestoredFor() == uid) return
        val rows = backend.requireClient().from("daily_logs")
            .select { filter { eq("user_id", uid) } }
            .decodeList<OwnDailyLogRemote>()
        ibadah.mergeRemoteHistory(rows.mapNotNull { r ->
            val date = runCatching { LocalDate.parse(r.day) }.getOrNull() ?: return@mapNotNull null
            RemoteDay(
                date = date,
                statuses = mapOf(
                    Prayer.FAJR to PrayerStatus.fromCode(r.fajr), Prayer.DHUHR to PrayerStatus.fromCode(r.dhuhr),
                    Prayer.ASR to PrayerStatus.fromCode(r.asr), Prayer.MAGHRIB to PrayerStatus.fromCode(r.maghrib),
                    Prayer.ISHA to PrayerStatus.fromCode(r.isha),
                ),
                excused = r.excused,
                deeds = r.deeds.mapNotNull { (code, qty) ->
                    val category = code.toIntOrNull()?.let { c -> DeedCategory.entries.firstOrNull { it.code == c } }
                    if (category == null || qty <= 0) null else category to qty
                }.toMap(),
            )
        })
        preferences.setHistoryRestoredFor(uid)
    }

    suspend fun createSquad(name: String, goalKind: String): SquadRemote {
        val client = backend.requireClient()
        backend.userId()
        pushProfile(backend.userId())
        val target = if (goalKind == GoalKind.QURAN_PAGES) 300 else 7
        val squad = client.postgrest.rpc("create_squad", buildJsonObject {
            put("p_name", name.trim())
            put("p_goal_kind", goalKind)
            put("p_goal_target", target)
        }).decodeAs<SquadRemote>()
        sync()
        return squad
    }

    suspend fun joinSquad(code: String): SquadRemote {
        val client = backend.requireClient()
        pushProfile(backend.userId())
        val squad = try {
            client.postgrest.rpc("join_squad", buildJsonObject { put("p_code", normalizeCode(code)) }).decodeAs<SquadRemote>()
        } catch (e: PostgrestRestException) {
            throw IllegalArgumentException(
                when {
                    e.message.orEmpty().contains("invalid invite code") -> L10n.str(R.string.err_no_squad)
                    e.message.orEmpty().contains("squad is full") -> L10n.str(R.string.err_full)
                    else -> describe(e)
                },
            )
        }
        sync()
        return squad
    }

    suspend fun leaveSquad(squadId: String) {
        val client = backend.requireClient()
        val uid = backend.userId()
        client.from("squad_members").delete { filter { eq("squad_id", squadId); eq("user_id", uid) } }
        memberDao.clearSquad(squadId)
        squadDao.delete(squadId)
    }

    private suspend fun pushProfile(uid: String) {
        val prefs = preferences.current()
        val stats = statsDao.get()
        backend.requireClient().from("profiles").update(
            ProfileUpdate(
                displayName = prefs.displayName.ifBlank { L10n.str(R.string.friend) },
                strictFardStreak = stats?.strictFardStreak ?: 0,
                activeIbadahStreak = stats?.activeIbadahStreak ?: 0,
            ),
        ) { filter { eq("id", uid) } }
    }

    private suspend fun pushDailyLogs() {
        val pending = dailyDao.pendingSync()
        if (pending.isEmpty()) return
        val deedsByDay = deedDao.forDates(pending.map { it.date }).groupBy { it.date }
        pending.chunked(200).forEach { chunk ->
            val rows = chunk.map { day ->
                DailyLogUpload(
                    day = day.date.toString(),
                    seasonId = day.seasonId,
                    fajr = day.fajr.code, dhuhr = day.dhuhr.code, asr = day.asr.code,
                    maghrib = day.maghrib.code, isha = day.isha.code,
                    excused = day.excused,
                    deeds = deedsByDay[day.date].orEmpty()
                        .groupBy { it.category.code.toString() }
                        .mapValues { (_, logs) -> logs.sumOf { it.quantity } },
                )
            }
            backend.requireClient().from("daily_logs").upsert(rows) { onConflict = "user_id,day" }
            chunk.forEach { dailyDao.markSynced(it.date, it.updatedAt) }
        }
    }

    private suspend fun sendNudges() {
        val client = backend.requireClient()
        outbox.all().forEach { n ->
            try {
                client.from("nudges").upsert(NudgeUpload(n.squadId, n.toUser, n.waktKey)) {
                    onConflict = "from_user,to_user,wakt_key"
                    ignoreDuplicates = true
                }
            } catch (e: PostgrestRestException) {
                // Rejected for good (e.g. they left the squad): drop it rather than retry forever.
            }
            outbox.remove(n.toUser, n.waktKey)
        }
    }

    private suspend fun pullSquads(uid: String) {
        val client = backend.requireClient()
        val squads = client.from("squads").select().decodeList<SquadRemote>()
        val members = client.from("squad_members").select().decodeList<SquadMemberRemote>()
        val userIds = members.map { it.userId }.distinct()
        val today = LocalDate.now(clock)
        val weekStart = today.minusDays(6)
        val profiles = if (userIds.isEmpty()) emptyMap() else
            client.from("profiles").select { filter { isIn("id", userIds) } }.decodeList<ProfileRemote>().associateBy { it.id }
        val logs = if (userIds.isEmpty()) emptyList() else
            client.from("daily_logs").select { filter { isIn("user_id", userIds); gte("day", weekStart.toString()) } }
                .decodeList<DailyLogRemote>()
        val logsByUser = logs.groupBy { it.userId }
        // Who we already nudged, so the button stays "done" across reinstalls and devices.
        val sent = client.from("nudges").select { filter { eq("from_user", uid) } }.decodeList<NudgeRemote>()
            .groupBy { it.toUser }.mapValues { (_, list) -> list.maxBy { it.id }.waktKey }
        val queued = outbox.all().associate { it.toUser to it.waktKey }

        val seasonId = LunarSeason.idFor(today)
        val now = clock.millis()
        squads.forEach { squad ->
            val roster = members.filter { it.squadId == squad.id }.map { it.userId }
            val rosterLogs = roster.flatMap { logsByUser[it].orEmpty() }
            val (target, progress) = when (squad.goalKind) {
                GoalKind.QURAN_PAGES -> squad.goalTarget to rosterLogs.sumOf { it.deeds[DeedCategory.QURAN_PAGE.code.toString()] ?: 0 }
                else -> roster.size * 7 to rosterLogs.count { it.fajr > 0 }
            }
            squadDao.upsert(
                SquadEntity(
                    id = squad.id, name = squad.name, inviteCode = squad.inviteCode,
                    goalTarget = target, goalProgress = progress.coerceAtMost(target), updatedAt = now,
                    goalKind = squad.goalKind,
                ),
            )
            memberDao.replaceSquad(squad.id, roster.map { userId ->
                val p = profiles[userId]
                val byDay = logsByUser[userId].orEmpty().associateBy { it.day }
                SquadMemberCacheEntity(
                    squadId = squad.id,
                    userId = userId,
                    displayName = p?.displayName ?: L10n.str(R.string.friend),
                    avatarUrl = null,
                    lifetimeXp = p?.lifetimeXp ?: 0,
                    // A profile last active in an earlier season has no XP in this one.
                    seasonXp = if (p?.seasonId == seasonId) p.seasonXp else 0,
                    strictFardStreak = p?.strictFardStreak ?: 0,
                    last7Levels = (0..6).map { byDay[weekStart.plusDays(it.toLong()).toString()]?.level ?: 0 },
                    lastNudgedWakt = queued[userId] ?: sent[userId],
                    updatedAt = now,
                )
            })
        }
        val live = squads.map { it.id }.toSet()
        squadDao.ids().filterNot { it in live }.forEach { gone ->
            memberDao.clearSquad(gone)
            squadDao.delete(gone)
        }
    }

    /** Shows unseen reminders that are still useful (wakt in progress, prayer not logged), then marks all seen. */
    private suspend fun deliverNudges(uid: String) {
        val client = backend.requireClient()
        val inbox = client.from("nudges").select { filter { eq("to_user", uid); exact("seen_at", null) } }.decodeList<NudgeRemote>()
        if (inbox.isEmpty()) return
        val names = memberDao.namesFor(inbox.map { it.fromUser }.distinct()).associate { it.userId to it.displayName }
        val now = clock.instant()
        inbox.groupBy { it.waktKey }.forEach { (key, nudges) ->
            val window = windowFor(key) ?: return@forEach
            if (now !in window || checkIn.isLogged(window.date, window.prayer)) return@forEach
            notifier.showSquadNudge(window, nudges.map { names[it.fromUser] ?: L10n.str(R.string.a_squadmate) }.distinct())
        }
        client.from("nudges").update(buildJsonObject { put("seen_at", now.toString()) }) {
            filter { isIn("id", inbox.map { it.id }) }
        }
    }

    private suspend fun windowFor(key: String): WaktWindow? {
        val (day, prayerName) = key.split(":").takeIf { it.size == 2 } ?: return null
        val prayer = Prayer.entries.firstOrNull { it.name == prayerName } ?: return null
        val date = day.toLongOrNull()?.let(LocalDate::ofEpochDay) ?: return null
        val prefs = preferences.current()
        val location = prefs.location ?: return null
        return PrayerTimeEngine.windows(location, date, prefs.calculationMethod, prefs.asrMadhab).firstOrNull { it.prayer == prayer }
    }

    companion object {
        /** Accepts "abcd 1234", "wakt://join/ABCD1234" or a pasted share message. */
        fun normalizeCode(input: String): String {
            val tail = input.trim().substringAfterLast('/')
            return Regex("[A-Fa-f0-9]{8}").find(tail.replace(" ", ""))?.value?.uppercase() ?: tail.uppercase()
        }

        fun describe(e: Throwable): String = when (e) {
            is BackendNotConfiguredException -> e.message!!
            is SessionUnavailableException -> L10n.str(R.string.err_session)
            is SignInNeededException -> L10n.str(R.string.account_ended_body)
            is HttpRequestException -> L10n.str(R.string.err_network)
            is PostgrestRestException -> e.message?.substringBefore('\n') ?: L10n.str(R.string.err_rejected)
            else -> e.message?.substringBefore('\n') ?: e.javaClass.simpleName
        }
    }
}
