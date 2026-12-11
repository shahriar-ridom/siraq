package app.wakt.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.domain.model.Prayer
import app.wakt.domain.prayer.PrayerTimeEngine
import app.wakt.domain.prayer.WaktEvent
import app.wakt.domain.prayer.WaktEventPlanner
import app.wakt.domain.prayer.WaktEventType
import app.wakt.domain.prayer.WaktWindow
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps a rolling ~36 h horizon of wakt alarms (START, PRE_END, END) registered with
 * AlarmManager. Every START/END alarm calls [rescheduleAll] again, so the horizon rolls forward
 * on its own; boot, clock changes and settings changes call it too.
 *
 * Each alarm is identified by a data URI (wakt://event/<epochDay>:<PRAYER>/<TYPE>), so
 * rescheduling overwrites rather than duplicates, and cancelling is exact.
 */
@Singleton
class AdhanScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: UserPreferencesRepository,
    private val checkIn: PrayerCheckIn,
    private val notifier: WaktNotifier,
    private val clock: Clock,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    data class Summary(val scheduled: Int, val next: WaktEvent?, val active: WaktWindow?, val exact: Boolean)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun rescheduleAll(): Summary = mutex.withLock {
        val prefs = preferences.current()
        val today = LocalDate.now(clock)
        val now = clock.instant()

        cancelEvents(today.minusDays(2), today.plusDays(1), WaktEventType.START, WaktEventType.PRE_END, WaktEventType.END)
        cancelRefresh()

        val windows = windowsFor(prefs, today)
        if (windows == null) {
            cancelEvents(today.minusDays(2), today.plusDays(1), WaktEventType.SNOOZE)
            notifier.clearOngoingExcept(keep = null)
            return Summary(0, null, null, canScheduleExact())
        }

        val events = WaktEventPlanner.plan(windows, now, prefs.nudgeMinutesBeforeEnd)
        events.forEach(::setAlarm)
        val active = PrayerTimeEngine.activeWindow(windows, now)
        updateOngoing(active, now, prefs.nudgeMinutesBeforeEnd)
        Summary(events.size, events.firstOrNull(), active, canScheduleExact())
    }

    /** Called every few minutes while a wakt is active, to move the Live Update progress bar. */
    suspend fun refreshOngoing() = mutex.withLock {
        val prefs = preferences.current()
        val now = clock.instant()
        val active = windowsFor(prefs, LocalDate.now(clock))?.let { PrayerTimeEngine.activeWindow(it, now) }
        updateOngoing(active, now, prefs.nudgeMinutesBeforeEnd)
    }

    fun scheduleSnooze(window: WaktWindow): Instant? {
        val at = WaktEventPlanner.snoozeAt(window, clock.instant()) ?: return null
        setAlarm(WaktEvent(window, WaktEventType.SNOOZE, at))
        return at
    }

    /** Debug hook: registers a real exact alarm so the AlarmReceiver path can be tested on demand. */
    fun scheduleTestEvent(window: WaktWindow, type: WaktEventType, at: Instant) = setAlarm(WaktEvent(window, type, at))

    /** Today's windows for the UI, or null without a location. */
    suspend fun todaysWindows(): List<WaktWindow>? {
        val prefs = preferences.current()
        val today = LocalDate.now(clock)
        return windowsFor(prefs, today)?.filter { it.date == today }
    }

    private fun windowsFor(prefs: UserPreferences, today: LocalDate): List<WaktWindow>? {
        val point = prefs.location ?: return null
        if (prefs.muteRemindersWhenExcused && prefs.excusedSince != null) return null
        return PrayerTimeEngine.windowsAround(point, today, prefs.calculationMethod, prefs.asrMadhab)
    }

    private suspend fun updateOngoing(active: WaktWindow?, now: Instant, minutesBeforeEnd: Int) {
        if (active == null || checkIn.isLogged(active.date, active.prayer)) {
            notifier.clearOngoingExcept(keep = null)
            return
        }
        notifier.clearOngoingExcept(keep = active.key)
        notifier.showOngoing(active, now, minutesBeforeEnd)
        val next = now.plus(REFRESH_INTERVAL)
        if (next.isBefore(active.end)) {
            // Non-wakeup and inexact: the bar only needs to be current when the screen is on.
            alarmManager.set(AlarmManager.RTC, next.toEpochMilli(), refreshIntent(PendingIntent.FLAG_UPDATE_CURRENT)!!)
        }
    }

    private fun setAlarm(event: WaktEvent) {
        val pi = PendingIntent.getBroadcast(context, 0, eventIntent(event.window.key, event.type).putWindow(event.window), FLAGS)
        val at = event.at.toEpochMilli()
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            // Without the exact-alarm grant, Android may defer by several minutes in Doze.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancelEvents(from: LocalDate, to: LocalDate, vararg types: WaktEventType) {
        var day = from
        while (!day.isAfter(to)) {
            for (prayer in Prayer.entries) for (type in types) {
                val key = "${day.toEpochDay()}:${prayer.name}"
                PendingIntent.getBroadcast(context, 0, eventIntent(key, type), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                    ?.let { alarmManager.cancel(it); it.cancel() }
            }
            day = day.plusDays(1)
        }
    }

    private fun cancelRefresh() {
        refreshIntent(PendingIntent.FLAG_NO_CREATE)?.let { alarmManager.cancel(it); it.cancel() }
    }

    private fun eventIntent(key: String, type: WaktEventType) =
        Intent(context, AlarmReceiver::class.java).setData(Uri.parse("wakt://event/$key/${type.name}"))

    private fun refreshIntent(flag: Int): PendingIntent? = PendingIntent.getBroadcast(
        context, 0, Intent(context, AlarmReceiver::class.java).setData(Uri.parse(REFRESH_URI)), flag or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val REFRESH_URI = "wakt://refresh"
        private val REFRESH_INTERVAL: Duration = Duration.ofMinutes(5)
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
