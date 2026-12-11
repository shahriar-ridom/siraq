package app.wakt.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.NightWatchRepository
import app.wakt.domain.night.NightPhase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One alarm per night phase (wakt://night/<PHASE>), each set to that phase's next start.
 * Every alarm posts its reminder and calls [schedule] again, so the chain rolls night to night.
 * Bedtime, the on/off switch, "going to sleep" and clock changes also call [schedule].
 */
@Singleton
class NightWatchScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: UserPreferencesRepository,
    private val nights: NightWatchRepository,
    private val notifier: WaktNotifier,
    private val scheduler: AdhanScheduler,
    private val clock: Clock,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    suspend fun schedule() = mutex.withLock {
        NightPhase.entries.forEach(::cancel)
        val prefs = preferences.current()
        val now = clock.instant()
        val tonight = nights.nightAt(prefs, now)
        val phase = tonight.phaseAt(now)
        val rested = prefs.restedEvening == tonight.evening.toEpochDay()
        if (!prefs.nightWatchEnabled || rested || phase == NightPhase.CALM) notifier.clearNight()
        if (!prefs.nightWatchEnabled) return@withLock

        val upcoming = (tonight.transitions + nights.nightAfter(prefs, tonight).transitions)
            .filter { (_, at) -> at.isAfter(now) }
        for (p in NightPhase.entries) {
            val at = upcoming.firstOrNull { it.first == p }?.second ?: continue
            val pi = PendingIntent.getBroadcast(context, 0, intent(p), FLAGS)
            if (scheduler.canScheduleExact()) alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
            else alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        }
    }

    /** An alarm fired: post that phase's reminder if it still applies, then roll on. */
    suspend fun onAlarm(phase: NightPhase) {
        val prefs = preferences.current()
        val now = clock.instant()
        val night = nights.nightAt(prefs, now.plus(SLACK))
        val rested = prefs.restedEvening == night.evening.toEpochDay()
        val current = night.phaseAt(now.plus(SLACK))
        if (prefs.nightWatchEnabled && !rested && current == phase && phase != NightPhase.CALM) {
            notifier.showNight(phase, night, now, excused = prefs.excusedSince != null)
        }
        schedule()
    }

    /** "Going to sleep" from the notification or the Today card. */
    suspend fun goToSleep() {
        val night = nights.nightAt(preferences.current(), clock.instant())
        nights.goToSleep(night)
        schedule()
    }

    private fun cancel(phase: NightPhase) {
        PendingIntent.getBroadcast(context, 0, intent(phase), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let { alarmManager.cancel(it); it.cancel() }
    }

    private fun intent(phase: NightPhase) =
        Intent(context, AlarmReceiver::class.java).setData(Uri.parse("$URI_PREFIX${phase.name}"))

    companion object {
        const val URI_PREFIX = "wakt://night/"
        /** Alarms can fire a moment early; read the phase as of a few seconds on. */
        private val SLACK: Duration = Duration.ofSeconds(5)
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
