package app.wakt.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.di.ApplicationScope
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.prayer.WaktEventType
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Clock

/** Receivers pull dependencies through an entry point rather than relying on field injection. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun scheduler(): AdhanScheduler
    fun nightScheduler(): NightWatchScheduler
    fun jumuahScheduler(): JumuahScheduler
    fun notifier(): WaktNotifier
    fun checkIn(): PrayerCheckIn
    fun preferences(): UserPreferencesRepository
    fun clock(): Clock
    fun sync(): app.wakt.sync.SyncScheduler
    @ApplicationScope fun scope(): CoroutineScope
}

private fun Context.reminders(): ReminderEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)

/** Runs [block] off the main thread while keeping the broadcast alive until it finishes. */
private fun BroadcastReceiver.runAsync(graph: ReminderEntryPoint, block: suspend () -> Unit) {
    val pending = goAsync()
    graph.scope().launch {
        try { block() } finally { pending.finish() }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val graph = context.reminders()
        val uri = intent.data ?: return
        if (uri.toString() == AdhanScheduler.REFRESH_URI) {
            runAsync(graph) { graph.scheduler().refreshOngoing() }
            return
        }
        if (uri.toString().startsWith(NightWatchScheduler.URI_PREFIX)) {
            val phase = app.wakt.domain.night.NightPhase.entries.firstOrNull { it.name == uri.lastPathSegment } ?: return
            runAsync(graph) { graph.nightScheduler().onAlarm(phase) }
            return
        }
        if (uri.toString().startsWith(JumuahScheduler.URI_PREFIX)) {
            val phase = app.wakt.domain.friday.FridayPhase.entries.firstOrNull { it.name == uri.lastPathSegment } ?: return
            runAsync(graph) { graph.jumuahScheduler().onAlarm(phase) }
            return
        }
        val type = uri.lastPathSegment?.let { s -> WaktEventType.entries.firstOrNull { it.name == s } } ?: return
        val window = intent.getWindow() ?: return

        runAsync(graph) {
            val now = graph.clock().instant()
            val notifier = graph.notifier()
            val logged = graph.checkIn().isLogged(window.date, window.prayer)
            when (type) {
                WaktEventType.START -> {
                    if (!logged) notifier.showWaktStart(window, now)
                    graph.sync().syncNow() // squad standings + any reminders for this wakt
                    graph.scheduler().rescheduleAll() // rolls the horizon + posts the ongoing pill
                    app.wakt.widget.WaktWidget.refresh(context)
                }
                WaktEventType.SNOOZE -> if (!logged && now.isBefore(window.end)) notifier.showWaktStart(window, now)
                WaktEventType.PRE_END -> {
                    if (!logged) notifier.showUrgencyNudge(window, now)
                    graph.sync().syncNow()
                }
                WaktEventType.END -> {
                    notifier.clear(window)
                    graph.scheduler().rescheduleAll()
                    app.wakt.widget.WaktWidget.refresh(context)
                }
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val graph = context.reminders()
        if (intent.action == ACTION_SLEEP) {
            runAsync(graph) { graph.nightScheduler().goToSleep() }
            return
        }
        if (intent.action == ACTION_FRIDAY_DONE) {
            val sunnah = app.wakt.domain.friday.FridaySunnah.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_SUNNAH) } ?: return
            runAsync(graph) { graph.jumuahScheduler().markDone(sunnah) }
            return
        }
        val window = intent.getWindow() ?: return
        runAsync(graph) {
            when (intent.action) {
                ACTION_PRAYED, ACTION_ON_TIME -> {
                    val status = if (intent.action == ACTION_ON_TIME) PrayerStatus.ON_TIME else PrayerStatus.PRAYED
                    val event = graph.checkIn().checkIn(window.date, window.prayer, status)
                    graph.notifier().showCheckInConfirmation(window.prayer, status, event.result, event.encouragement)
                }
                ACTION_SNOOZE -> {
                    graph.notifier().cancelStart(window)
                    graph.scheduler().scheduleSnooze(window)
                }
            }
        }
    }

    companion object {
        const val ACTION_PRAYED = "app.wakt.action.PRAYED"
        const val ACTION_ON_TIME = "app.wakt.action.ON_TIME"
        const val ACTION_SNOOZE = "app.wakt.action.SNOOZE"
        const val ACTION_SLEEP = "app.wakt.action.SLEEP"
        const val ACTION_FRIDAY_DONE = "app.wakt.action.FRIDAY_DONE"
        const val EXTRA_SUNNAH = "wakt.sunnah"
    }
}

/** Alarms don't survive reboot, and clock/timezone changes move every wakt. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in TRIGGERS) return
        val graph = context.reminders()
        runAsync(graph) {
            graph.scheduler().rescheduleAll()
            graph.nightScheduler().schedule()
            graph.jumuahScheduler().schedule()
        }
    }

    private companion object {
        val TRIGGERS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
