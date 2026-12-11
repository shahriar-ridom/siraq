package app.wakt.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.wakt.data.local.WaktDatabase
import app.wakt.data.local.dao.DailyLogDao
import app.wakt.data.local.dao.DeedLogDao
import app.wakt.data.local.dao.NudgeOutboxDao
import app.wakt.data.local.dao.UserStatsDao
import app.wakt.data.local.dao.SquadDao
import app.wakt.data.local.dao.SquadMemberDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WaktDatabase =
        Room.databaseBuilder(context, WaktDatabase::class.java, WaktDatabase.NAME).build()

    @Provides
    fun provideSquadMemberDao(db: WaktDatabase): SquadMemberDao = db.squadMemberDao()

    @Provides
    fun provideSquadDao(db: WaktDatabase): SquadDao = db.squadDao()

    @Provides
    fun provideDailyLogDao(db: WaktDatabase): DailyLogDao = db.dailyLogDao()

    @Provides
    fun provideDeedLogDao(db: WaktDatabase): DeedLogDao = db.deedLogDao()

    @Provides
    fun provideUserStatsDao(db: WaktDatabase): UserStatsDao = db.userStatsDao()

    @Provides
    fun provideNudgeOutboxDao(db: WaktDatabase): NudgeOutboxDao = db.nudgeOutboxDao()

    @Provides @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("wakt_settings") }

    /** Injected so day boundaries and timestamps are testable. */
    @Provides @Singleton
    fun provideClock(): Clock = SystemDefaultZoneClock

    /** Unlike Clock.systemDefaultZone(), re-reads the zone on every call so a timezone change takes effect. */
    private object SystemDefaultZoneClock : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()
        override fun withZone(zone: ZoneId): Clock = Clock.system(zone)
        override fun instant(): Instant = Instant.now()
    }
}
