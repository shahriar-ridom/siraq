package app.wakt.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.DeedEntry
import java.time.LocalDate

@Entity(tableName = "deed_log", indices = [Index("date")])
data class DeedLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val category: DeedCategory,
    /** Pages for QURAN_PAGE, otherwise 1. */
    val quantity: Int = 1,
    /** Name of a CUSTOM deed. */
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    @ColumnInfo(name = "logged_at") val loggedAt: Long,
    @ColumnInfo(name = "synced_at") val syncedAt: Long? = null,
) {
    fun toEntry() = DeedEntry(category, quantity)
}
