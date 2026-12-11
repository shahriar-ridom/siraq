package app.wakt.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

/** Read-only cache of squad members pulled from the backend; lets the Squads screen work offline. */
@Entity(tableName = "squad_member_cache", primaryKeys = ["squad_id", "user_id"])
data class SquadMemberCacheEntity(
    @ColumnInfo(name = "squad_id") val squadId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "avatar_url") val avatarUrl: String?,
    @ColumnInfo(name = "lifetime_xp") val lifetimeXp: Int,
    @ColumnInfo(name = "season_xp") val seasonXp: Int,
    @ColumnInfo(name = "strict_fard_streak") val strictFardStreak: Int,
    /** Contribution levels for the last 7 days, oldest first. */
    @ColumnInfo(name = "last7_levels") val last7Levels: List<Int>,
    /** "2026-12-10:ASR" style key of the wakt this member was last nudged for (rate limit). */
    @ColumnInfo(name = "last_nudged_wakt") val lastNudgedWakt: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
