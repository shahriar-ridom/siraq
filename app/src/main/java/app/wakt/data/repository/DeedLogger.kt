package app.wakt.data.repository

import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.Encouragements
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Deed writes from any screen, published to [XpEvents]. */
@Singleton
class DeedLogger @Inject constructor(
    private val repository: IbadahRepository,
    private val events: XpEvents,
) {
    suspend fun log(date: LocalDate, category: DeedCategory, quantity: Int = 1, label: String? = null): LogResult =
        repository.logDeed(date, category, quantity, label).also { events.emit(it, Encouragements.forDeed(category)) }

    suspend fun remove(id: Long): LogResult? = repository.removeDeed(id)?.also { events.emit(it) }
}
