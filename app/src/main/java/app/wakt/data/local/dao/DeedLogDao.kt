package app.wakt.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.wakt.data.local.entity.DeedLogEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface DeedLogDao {
    @Insert
    suspend fun insert(entity: DeedLogEntity): Long

    @Query("SELECT * FROM deed_log WHERE id = :id")
    suspend fun get(id: Long): DeedLogEntity?

    @Query("DELETE FROM deed_log WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM deed_log WHERE date = :date ORDER BY logged_at")
    suspend fun forDate(date: LocalDate): List<DeedLogEntity>

    @Query("SELECT * FROM deed_log WHERE date = :date ORDER BY logged_at")
    fun observeForDate(date: LocalDate): Flow<List<DeedLogEntity>>

    @Query("SELECT * FROM deed_log WHERE synced_at IS NULL")
    suspend fun pendingSync(): List<DeedLogEntity>

    @Query("SELECT * FROM deed_log WHERE date IN (:dates)")
    suspend fun forDates(dates: List<LocalDate>): List<DeedLogEntity>
}
