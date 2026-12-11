package app.wakt.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

/** A nudge tapped while offline (or not yet sent). The SyncWorker delivers and deletes it. */
@Entity(tableName = "nudge_outbox", primaryKeys = ["to_user", "wakt_key"])
data class NudgeOutboxEntity(
    @ColumnInfo(name = "squad_id") val squadId: String,
    @ColumnInfo(name = "to_user") val toUser: String,
    @ColumnInfo(name = "wakt_key") val waktKey: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
