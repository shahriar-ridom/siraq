package app.wakt.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.IbadahRepository
import app.wakt.data.repository.JumuahRepository
import app.wakt.domain.friday.FridayPhase
import app.wakt.domain.friday.FridaySunnah
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One alarm per Friday phase (wakt://friday/<PHASE>), each set to that phase's next start. Every
 * alarm posts its reminder and calls [schedule] again, so the chain rolls week to week. The
 * switch, khutbah time and anything that moves a wakt also call [schedule].
 */
@Singleton
class JumuahScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: UserPreferencesRepository,
    private val fridays: JumuahRepository,
    private val ibadah: IbadahRepository,
    private val notifier: WaktNotifier,
    private val scheduler: AdhanScheduler,
    private val clock: Clock,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    suspend fun schedule() = mutex.withLock {
        FridayPhase.entries.forEach(::cancel)
        val prefs = preferences.current()
        val now = clock.instant()
        val friday = fridays.fridayAt(prefs, now)
        if (!prefs.jumuahEnabled || friday.phaseAt(now) == FridayPhase.CALM) notifier.clearFriday()
        if (!prefs.jumuahEnabled) return@withLock

        val upcoming = (friday.transitions + fridays.fridayAfter(prefs, friday).transitions)
            .filter { (_, at) -> at.isAfter(now) }
        for (p in FridayPhase.entries) {
            val at = upcoming.firstOrNull { it.first == p }?.second ?: continue
            val pi = PendingIntent.getBroadcast(context, 0, intent(p), FLAGS)
            if (scheduler.canScheduleExact()) alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
            else alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        }
    }

    /** An alarm fired: post that phase's reminder if it still applies, then roll on. */
    suspend fun onAlarm(phase: FridayPhase) {
        val prefs = preferences.current()
        val now = clock.instant().plus(SLACK)
        val friday = fridays.fridayAt(prefs, now)
        if (prefs.jumuahEnabled && friday.phaseAt(now) == phase) post(prefs, phase) else if (phase == FridayPhase.CALM) notifier.clearFriday()
        schedule()
    }

    /** Debug: posts the reminder for [phase] of the current or coming Friday, whatever the time. */
    suspend fun preview(phase: FridayPhase) = post(preferences.current(), phase, force = true)

    private suspend fun post(prefs: UserPreferences, phase: FridayPhase, force: Boolean = false) {
        val friday = fridays.fridayAt(prefs, clock.instant())
        val done = prefs.jumuahDoneOn(friday.date)
        val excused = prefs.excusedSince != null
        val attend = prefs.jumuahAttend && !excused
        val window = fridays.jumuahWindow(prefs, friday)
        val prayed = ibadah.getDay(friday.date)?.dhuhr?.isPrayed == true
        val skip = when (phase) {
            FridayPhase.CALM -> true
            FridayPhase.PREPARE, FridayPhase.KHUTBAH -> !attend
            FridayPhase.AFTER -> !attend || prayed
            FridayPhase.LAST_HOUR -> FridaySunnah.DUA.name in done
            else -> false
        }
        if (skip && !force) return notifier.clearFriday()
        notifier.showFriday(phase, friday, attend, window, ghuslDone = FridaySunnah.GHUSL.name in done)
    }

    /** "Ghusl done" and similar from a notification. */
    suspend fun markDone(sunnah: FridaySunnah) {
        val friday = fridays.fridayAt(preferences.current(), clock.instant())
        fridays.setDone(friday, sunnah, true)
        notifier.clearFriday()
    }

    private fun cancel(phase: FridayPhase) {
        PendingIntent.getBroadcast(context, 0, intent(phase), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let { alarmManager.cancel(it); it.cancel() }
    }

    private fun intent(phase: FridayPhase) =
        Intent(context, AlarmReceiver::class.java).setData(Uri.parse("$URI_PREFIX${phase.name}"))

    companion object {
        const val URI_PREFIX = "wakt://friday/"
        /** Alarms can fire a moment early; read the phase as of a few seconds on. */
        private val SLACK: Duration = Duration.ofSeconds(5)
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
