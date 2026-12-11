package app.wakt.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.wakt.data.local.dao.DailyLogDao
import app.wakt.data.local.dao.DeedLogDao
import app.wakt.data.local.dao.NudgeOutboxDao
import app.wakt.data.local.dao.SquadDao
import app.wakt.data.local.dao.SquadMemberDao
import app.wakt.data.local.dao.UserStatsDao
import app.wakt.data.local.entity.DailyLogEntity
import app.wakt.data.local.entity.DeedLogEntity
import app.wakt.data.local.entity.NudgeOutboxEntity
import app.wakt.data.local.entity.SquadEntity
import app.wakt.data.local.entity.SquadMemberCacheEntity
import app.wakt.data.local.entity.UserStatsEntity

@Database(
    entities = [DailyLogEntity::class, DeedLogEntity::class, UserStatsEntity::class, SquadMemberCacheEntity::class, SquadEntity::class, NudgeOutboxEntity::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
@TypeConverters(Converters::class)
abstract class WaktDatabase : RoomDatabase() {
    abstract fun dailyLogDao(): DailyLogDao
    abstract fun deedLogDao(): DeedLogDao
    abstract fun userStatsDao(): UserStatsDao
    abstract fun squadMemberDao(): SquadMemberDao
    abstract fun squadDao(): SquadDao
    abstract fun nudgeOutboxDao(): NudgeOutboxDao

    companion object { const val NAME = "wakt.db" }
}
