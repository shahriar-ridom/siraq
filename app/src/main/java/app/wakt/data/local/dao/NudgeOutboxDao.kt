package app.wakt.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.wakt.data.local.entity.NudgeOutboxEntity

@Dao
interface NudgeOutboxDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(nudge: NudgeOutboxEntity)

    @Query("SELECT * FROM nudge_outbox ORDER BY created_at")
    suspend fun all(): List<NudgeOutboxEntity>

    @Query("DELETE FROM nudge_outbox")
    suspend fun clear()

    @Query("DELETE FROM nudge_outbox WHERE to_user = :toUser AND wakt_key = :waktKey")
    suspend fun remove(toUser: String, waktKey: String)
}
