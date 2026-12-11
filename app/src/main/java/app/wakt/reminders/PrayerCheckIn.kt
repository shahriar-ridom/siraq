package app.wakt.reminders

import app.wakt.data.repository.IbadahRepository
import app.wakt.data.repository.LogResult
import app.wakt.data.repository.XpEvent
import app.wakt.data.repository.XpEvents
import app.wakt.domain.model.Encouragements
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single entry point for logging a fard prayer, from a notification or (later) the UI.
 * It writes to Room and clears that wakt's reminders so nothing nags after check-in.
 */
@Singleton
class PrayerCheckIn @Inject constructor(
    private val repository: IbadahRepository,
    private val notifier: WaktNotifier,
    private val events: XpEvents,
) {
    suspend fun checkIn(date: LocalDate, prayer: Prayer, status: PrayerStatus): XpEvent {
        val wasComplete = repository.getDay(date)?.fard?.isComplete == true
        val result = repository.logPrayer(date, prayer, status)
        if (status.isPrayed) notifier.clear("${date.toEpochDay()}:${prayer.name}")
        val completesDay = !wasComplete && repository.getDay(date)?.fard?.isComplete == true
        val event = XpEvent(result, if (status.isPrayed) Encouragements.forPrayer(prayer, completesDay) else null)
        events.emit(event.result, event.encouragement)
        return event
    }

    suspend fun isLogged(date: LocalDate, prayer: Prayer): Boolean =
        repository.observeDay(date).first()?.fard?.get(prayer)?.isPrayed == true
}
