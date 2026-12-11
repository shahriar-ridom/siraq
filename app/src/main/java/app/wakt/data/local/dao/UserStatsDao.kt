package app.wakt.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import app.wakt.data.local.entity.UserStatsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserStatsDao {
    @Query("SELECT * FROM user_stats WHERE id = 0")
    fun observe(): Flow<UserStatsEntity?>

    @Query("SELECT * FROM user_stats WHERE id = 0")
    suspend fun get(): UserStatsEntity?

    @Upsert
    suspend fun upsert(entity: UserStatsEntity)
}
