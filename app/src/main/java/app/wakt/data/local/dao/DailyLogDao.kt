package app.wakt.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import app.wakt.data.local.entity.DailyLogEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface DailyLogDao {
    @Query("SELECT * FROM daily_log WHERE date = :date")
    suspend fun get(date: LocalDate): DailyLogEntity?

    @Query("SELECT * FROM daily_log WHERE date = :date")
    fun observe(date: LocalDate): Flow<DailyLogEntity?>

    /** Heatmap window, inclusive. Days without a row render as level 0. */
    @Query("SELECT * FROM daily_log WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<DailyLogEntity>>

    @Query("SELECT * FROM daily_log ORDER BY date")
    suspend fun getAll(): List<DailyLogEntity>

    @Query("SELECT COALESCE(SUM(total_xp), 0) FROM daily_log")
    suspend fun lifetimeXp(): Int

    @Query("SELECT COALESCE(SUM(total_xp), 0) FROM daily_log WHERE season_id = :seasonId")
    suspend fun seasonXp(seasonId: Int): Int

    @Query("SELECT * FROM daily_log WHERE synced_at IS NULL OR synced_at < updated_at")
    suspend fun pendingSync(): List<DailyLogEntity>

    /** Emits whenever something is waiting to be pushed; drives on-change sync. */
    @Query("SELECT COUNT(*) FROM daily_log WHERE synced_at IS NULL OR synced_at < updated_at")
    fun observePendingCount(): Flow<Int>

    /** Only marks the version that was pushed; an edit made during the upload stays pending. */
    @Query("UPDATE daily_log SET synced_at = :updatedAt WHERE date = :date AND updated_at = :updatedAt")
    suspend fun markSynced(date: LocalDate, updatedAt: Long)

    /** After switching accounts: every day goes up again, to the new account. */
    @Query("UPDATE daily_log SET synced_at = NULL")
    suspend fun markAllPending()

    /** Changes whenever any day is edited; the widget redraws on it. */
    @Query("SELECT MAX(updated_at) FROM daily_log")
    fun observeLastEdit(): Flow<Long?>

    @Upsert
    suspend fun upsert(entity: DailyLogEntity)

    @Upsert
    suspend fun upsertAll(entities: List<DailyLogEntity>)
}
