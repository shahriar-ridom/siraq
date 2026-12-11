package app.wakt.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import app.wakt.data.local.entity.SquadMemberCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SquadMemberDao {
    @Query("SELECT * FROM squad_member_cache WHERE squad_id = :squadId ORDER BY season_xp DESC")
    fun observeSeasonLeaderboard(squadId: String): Flow<List<SquadMemberCacheEntity>>

    @Query("SELECT * FROM squad_member_cache WHERE squad_id = :squadId ORDER BY lifetime_xp DESC")
    fun observeLifetimeLeaderboard(squadId: String): Flow<List<SquadMemberCacheEntity>>

    @Query("UPDATE squad_member_cache SET last_nudged_wakt = :waktKey WHERE squad_id = :squadId AND user_id = :userId")
    suspend fun markNudged(squadId: String, userId: String, waktKey: String)

    @Query("SELECT DISTINCT user_id, display_name FROM squad_member_cache WHERE user_id IN (:userIds)")
    suspend fun namesFor(userIds: List<String>): List<MemberName>

    @Upsert
    suspend fun upsertAll(members: List<SquadMemberCacheEntity>)

    @Query("DELETE FROM squad_member_cache")
    suspend fun clear()

    @Query("DELETE FROM squad_member_cache WHERE squad_id = :squadId")
    suspend fun clearSquad(squadId: String)

    /** Swap a squad's roster atomically so removed members disappear. */
    @Transaction
    suspend fun replaceSquad(squadId: String, members: List<SquadMemberCacheEntity>) {
        clearSquad(squadId)
        upsertAll(members)
    }
}

data class MemberName(
    @androidx.room.ColumnInfo(name = "user_id") val userId: String,
    @androidx.room.ColumnInfo(name = "display_name") val displayName: String,
)
