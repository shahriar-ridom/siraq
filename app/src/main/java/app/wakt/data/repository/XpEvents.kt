package app.wakt.data.repository

import app.wakt.domain.model.Encouragement
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** App-wide stream of XP changes, so any check-in (screen, sheet, notification) can trigger the celebration UI. */
@Singleton
class XpEvents @Inject constructor() {
    private val events = MutableSharedFlow<XpEvent>(extraBufferCapacity = 8)
    val flow: SharedFlow<XpEvent> = events.asSharedFlow()
    fun emit(result: LogResult, encouragement: Encouragement? = null) { events.tryEmit(XpEvent(result, encouragement)) }
}

/** An XP change plus, when something was completed, a line of encouragement to show with it. */
data class XpEvent(val result: LogResult, val encouragement: Encouragement? = null)
