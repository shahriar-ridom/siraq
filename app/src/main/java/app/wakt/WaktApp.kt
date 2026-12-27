package app.wakt

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.wakt.data.local.dao.DailyLogDao
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.sync.SyncScheduler
import app.wakt.widget.WaktWidget
import app.wakt.di.ApplicationScope
import app.wakt.reminders.AdhanScheduler
import app.wakt.reminders.WaktNotifier
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class WaktApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notifier: WaktNotifier
    @Inject lateinit var scheduler: AdhanScheduler
    @Inject lateinit var preferences: UserPreferencesRepository
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope
    @Inject lateinit var syncScheduler: SyncScheduler
    @Inject lateinit var dailyLogDao: DailyLogDao
    @Inject lateinit var nightScheduler: app.wakt.reminders.NightWatchScheduler
    @Inject lateinit var jumuahScheduler: app.wakt.reminders.JumuahScheduler
    @Inject lateinit var hadithScheduler: app.wakt.reminders.DailyHadithScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        app.wakt.core.i18n.L10n.init(this)
        notifier.ensureChannels()
        // Reschedule on process start and whenever a setting that moves a wakt changes.
        appScope.launch {
            preferences.preferences
                .map { listOf(it.location, it.calculationMethod, it.asrMadhab, it.nudgeMinutesBeforeEnd, it.excusedSince, it.muteRemindersWhenExcused) }
                .distinctUntilChanged()
                .collect {
                    scheduler.rescheduleAll()
                    WaktWidget.refresh(this@WaktApp)
                }
        }
        // Night watch alarms follow bedtime, the switch, "going to sleep" and anything that moves Maghrib or Fajr.
        appScope.launch {
            preferences.preferences
                .map { listOf(it.nightWatchEnabled, it.bedtimeMinutes, it.restedEvening, it.location, it.calculationMethod, it.excusedSince) }
                .distinctUntilChanged()
                .collect { nightScheduler.schedule() }
        }
        // Jumu'ah alarms follow the switch, khutbah time and anything that moves a wakt.
        appScope.launch {
            preferences.preferences
                .map { listOf(it.jumuahEnabled, it.jumuahAttend, it.khutbahMinutes, it.location, it.calculationMethod, it.asrMadhab, it.excusedSince) }
                .distinctUntilChanged()
                .collect { jumuahScheduler.schedule() }
        }
        appScope.launch {
            preferences.preferences.map { it.dailyHadith }.distinctUntilChanged().collect { hadithScheduler.set(it) }
        }
        appScope.launch {
            preferences.preferences.map { it.hijriOffset }.distinctUntilChanged().collect { app.wakt.core.i18n.L10n.hijriOffset = it }
        }
        appScope.launch {
            preferences.preferences.map { it.jumuahEnabled }.distinctUntilChanged().collect {
                app.wakt.reminders.JumuahNaming.enabled = it
                WaktWidget.refresh(this@WaktApp)
            }
        }
        // Push local edits shortly after they happen; a burst of check-ins becomes one upload.
        syncScheduler.schedulePeriodic()
        syncScheduler.syncNow()
        appScope.launch {
            dailyLogDao.observePendingCount().filter { it > 0 }.debounce(3_000).collect { syncScheduler.syncNow() }
        }
        appScope.launch {
            dailyLogDao.observeLastEdit().distinctUntilChanged().collect { WaktWidget.refresh(this@WaktApp) }
        }
        appScope.launch {
            preferences.preferences.map { it.displayName }.distinctUntilChanged().drop(1).collect { syncScheduler.syncNow() }
        }
    }
}
