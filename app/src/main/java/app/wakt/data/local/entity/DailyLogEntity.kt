package app.wakt.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.wakt.domain.model.FardDay
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import java.time.LocalDate

/**
 * One row per calendar day. Prayer statuses are the source of truth; [totalXp], [deedCount]
 * and [contributionLevel] are a cache of the engines' output so the heatmap renders straight
 * from this table.
 */
@Entity(tableName = "daily_log", indices = [Index("season_id")])
data class DailyLogEntity(
    @PrimaryKey val date: LocalDate,
    val fajr: PrayerStatus = PrayerStatus.NONE,
    val dhuhr: PrayerStatus = PrayerStatus.NONE,
    val asr: PrayerStatus = PrayerStatus.NONE,
    val maghrib: PrayerStatus = PrayerStatus.NONE,
    val isha: PrayerStatus = PrayerStatus.NONE,
    val excused: Boolean = false,
    @ColumnInfo(name = "season_id") val seasonId: Int,
    @ColumnInfo(name = "deed_count") val deedCount: Int = 0,
    @ColumnInfo(name = "total_xp") val totalXp: Int = 0,
    @ColumnInfo(name = "contribution_level") val contributionLevel: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0,
    /** Null until the SyncWorker pushes this version. */
    @ColumnInfo(name = "synced_at") val syncedAt: Long? = null,
) {
    val fard: FardDay
        get() = FardDay(mapOf(Prayer.FAJR to fajr, Prayer.DHUHR to dhuhr, Prayer.ASR to asr, Prayer.MAGHRIB to maghrib, Prayer.ISHA to isha))

    fun withStatus(prayer: Prayer, status: PrayerStatus): DailyLogEntity = when (prayer) {
        Prayer.FAJR -> copy(fajr = status)
        Prayer.DHUHR -> copy(dhuhr = status)
        Prayer.ASR -> copy(asr = status)
        Prayer.MAGHRIB -> copy(maghrib = status)
        Prayer.ISHA -> copy(isha = status)
    }
}
