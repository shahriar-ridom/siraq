package app.wakt.data.repository

import androidx.room.withTransaction
import app.wakt.data.local.WaktDatabase
import app.wakt.data.local.entity.DailyLogEntity
import app.wakt.data.local.entity.DeedLogEntity
import app.wakt.data.local.entity.UserStatsEntity
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.domain.engine.ContributionLevel
import app.wakt.domain.engine.DaySnapshot
import app.wakt.domain.engine.LunarSeason
import app.wakt.domain.engine.RankEngine
import app.wakt.domain.engine.StreakCalculator
import app.wakt.domain.engine.XpEngine
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.model.Rank
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** One day of this user's own history as the server holds it. */
data class RemoteDay(
    val date: LocalDate,
    val statuses: Map<Prayer, PrayerStatus>,
    val excused: Boolean,
    val deeds: Map<DeedCategory, Int>,
)

/** Result of any write, so the UI can fire XP-delta chips and rank-up bursts. */
data class LogResult(val xpDelta: Int, val rankBefore: Rank, val rankAfter: Rank) {
    val rankedUp: Boolean get() = rankAfter.ordinal > rankBefore.ordinal
}

/**
 * Offline-first write path: every log commits to Room in one transaction that also
 * recomputes the day's cached XP/level and the user's aggregate stats.
 */
@Singleton
class IbadahRepository @Inject constructor(
    private val db: WaktDatabase,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) {
    private val dailyDao = db.dailyLogDao()
    private val deedDao = db.deedLogDao()
    private val statsDao = db.userStatsDao()

    fun today(): LocalDate = LocalDate.now(clock)

    fun observeDay(date: LocalDate): Flow<DailyLogEntity?> = dailyDao.observe(date)
    fun observeDeeds(date: LocalDate): Flow<List<DeedLogEntity>> = deedDao.observeForDate(date)
    fun observeHeatmap(from: LocalDate, to: LocalDate): Flow<List<DailyLogEntity>> = dailyDao.observeRange(from, to)
    fun observeStats(): Flow<UserStatsEntity?> = statsDao.observe()

    suspend fun getDay(date: LocalDate): DailyLogEntity? = dailyDao.get(date)
    suspend fun getDeeds(date: LocalDate): List<DeedLogEntity> = deedDao.forDate(date)
    suspend fun getDeeds(dates: List<LocalDate>): List<DeedLogEntity> = deedDao.forDates(dates)

    suspend fun logPrayer(date: LocalDate, prayer: Prayer, status: PrayerStatus): LogResult = write(date) {
        val day = dailyDao.get(date) ?: emptyDay(date)
        dailyDao.upsert(day.withStatus(prayer, status))
    }

    suspend fun logDeed(
        date: LocalDate,
        category: DeedCategory,
        quantity: Int = 1,
        customLabel: String? = null,
    ): LogResult {
        require(quantity > 0) { "quantity must be positive" }
        return write(date) {
            deedDao.insert(DeedLogEntity(date = date, category = category, quantity = quantity, customLabel = customLabel, loggedAt = clock.millis()))
        }
    }

    suspend fun removeDeed(id: Long): LogResult? {
        val deed = deedDao.get(id) ?: return null
        return write(deed.date) { deedDao.delete(id) }
    }

    /**
     * Turning on freezes streaks from today. Turning off writes `excused = true` onto every day
     * in the frozen range, so history stays correct after [UserPreferences.excusedSince] is cleared.
     */
    suspend fun setExcusedMode(enabled: Boolean) {
        val today = today()
        val since = preferences.current().excusedSince
        if (enabled) {
            if (since == null) preferences.setExcusedSince(today)
            return
        }
        if (since == null) return
        db.withTransaction {
            var date: LocalDate = since
            while (!date.isAfter(today)) {
                dailyDao.upsert((dailyDao.get(date) ?: emptyDay(date)).copy(excused = true, updatedAt = clock.millis()))
                date = date.plusDays(1)
            }
        }
        preferences.setExcusedSince(null)
        db.withTransaction { refreshStats() }
    }

    /**
     * Merges this account's history from the server into Room, e.g. after a reinstall and
     * Google sign-in. Nothing logged on this phone is lost: a prayer already marked here keeps
     * its status, and a day that already has deeds keeps them. Returns how many days changed.
     */
    suspend fun mergeRemoteHistory(days: List<RemoteDay>): Int = db.withTransaction {
        var changed = 0
        days.forEach { remote ->
            val local = dailyDao.get(remote.date)
            val base = local ?: emptyDay(remote.date)
            var merged = base.copy(excused = base.excused || remote.excused)
            Prayer.entries.forEach { prayer ->
                val mine = merged.fard.statuses[prayer] ?: PrayerStatus.NONE
                val theirs = remote.statuses[prayer] ?: PrayerStatus.NONE
                if (mine == PrayerStatus.NONE && theirs != PrayerStatus.NONE) merged = merged.withStatus(prayer, theirs)
            }
            val addDeeds = remote.deeds.isNotEmpty() && deedDao.forDate(remote.date).isEmpty()
            if (merged == base && !addDeeds && local != null) return@forEach
            dailyDao.upsert(merged)
            if (addDeeds) remote.deeds.forEach { (category, quantity) ->
                // Quran pages are one row with a page count; every other deed is one row per time.
                val rows = if (category == DeedCategory.QURAN_PAGE) listOf(quantity) else List(quantity) { 1 }
                rows.forEach { q ->
                    deedDao.insert(DeedLogEntity(date = remote.date, category = category, quantity = q, loggedAt = clock.millis(), syncedAt = clock.millis()))
                }
            }
            recomputeDay(remote.date)
            // A day that only came from the server is already there; a merged one goes back up.
            if (local == null) dailyDao.get(remote.date)?.let { dailyDao.markSynced(it.date, it.updatedAt) }
            changed++
        }
        if (changed > 0) refreshStats()
        changed
    }

    // ── internals ──

    private suspend fun write(date: LocalDate, mutation: suspend () -> Unit): LogResult = db.withTransaction {
        val before = statsDao.get()?.lifetimeXp ?: 0
        mutation()
        recomputeDay(date)
        val after = refreshStats().lifetimeXp
        LogResult(after - before, RankEngine.rankFor(before), RankEngine.rankFor(after))
    }

    private suspend fun recomputeDay(date: LocalDate) {
        val day = dailyDao.get(date) ?: emptyDay(date)
        val deeds = deedDao.forDate(date)
        val xp = XpEngine.calculateDay(day.fard, deeds.map { it.toEntry() })
        dailyDao.upsert(
            day.copy(
                deedCount = deeds.size,
                totalXp = xp.total,
                contributionLevel = ContributionLevel.of(day.fard, deeds.size),
                updatedAt = clock.millis(),
            ),
        )
    }

    private suspend fun refreshStats(): UserStatsEntity {
        val today = today()
        val seasonId = LunarSeason.idFor(today)
        val days = dailyDao.getAll()
        val streaks = StreakCalculator.calculate(
            days = days.map { DaySnapshot(it.date, it.fard.prayedCount, it.deedCount, it.excused) },
            today = today,
            excusedSince = preferences.current().excusedSince,
        )
        val previous = statsDao.get()
        val stats = UserStatsEntity(
            lifetimeXp = dailyDao.lifetimeXp(),
            seasonId = seasonId,
            seasonXp = dailyDao.seasonXp(seasonId),
            strictFardStreak = streaks.strictFard,
            activeIbadahStreak = streaks.activeIbadah,
            bestStrictFardStreak = maxOf(previous?.bestStrictFardStreak ?: 0, streaks.strictFard),
            updatedAt = clock.millis(),
            syncedAt = previous?.syncedAt,
        )
        statsDao.upsert(stats)
        return stats
    }

    private fun emptyDay(date: LocalDate) = DailyLogEntity(date = date, seasonId = LunarSeason.idFor(date))
}
