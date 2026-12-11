package app.wakt.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Single-row aggregate (id = 0), derived from daily_log. Ranks are computed from XP, never stored. */
@Entity(tableName = "user_stats")
data class UserStatsEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "lifetime_xp") val lifetimeXp: Int = 0,
    @ColumnInfo(name = "season_id") val seasonId: Int,
    @ColumnInfo(name = "season_xp") val seasonXp: Int = 0,
    @ColumnInfo(name = "strict_fard_streak") val strictFardStreak: Int = 0,
    @ColumnInfo(name = "active_ibadah_streak") val activeIbadahStreak: Int = 0,
    @ColumnInfo(name = "best_strict_fard_streak") val bestStrictFardStreak: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0,
    @ColumnInfo(name = "synced_at") val syncedAt: Long? = null,
) {
    companion object { const val SINGLETON_ID = 0 }
}
