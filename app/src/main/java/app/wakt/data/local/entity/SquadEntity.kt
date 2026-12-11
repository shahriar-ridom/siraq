package app.wakt.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Cached squad the user belongs to, including its weekly co-op goal. Pulled from the backend. */
@Entity(tableName = "squad_cache")
data class SquadEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "invite_code") val inviteCode: String,
    /** Pre-v4 cache: localized at sync time. Kept only as a fallback until the next sync fills [goalKind]. */
    @ColumnInfo(name = "goal_title") val goalTitle: String? = null,
    /** GoalKind code; the title is localized when shown so it follows the app language. */
    @ColumnInfo(name = "goal_kind", defaultValue = "") val goalKind: String = "",
    @ColumnInfo(name = "goal_target") val goalTarget: Int = 0,
    @ColumnInfo(name = "goal_progress") val goalProgress: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
