package app.wakt.data.dhikr

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.wakt.domain.dhikr.TasbihMode
import app.wakt.domain.dhikr.TasbihProgress
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** How much the phone vibrates while counting. */
enum class TasbihHapticsMode { EVERY_BEAD, MILESTONES, OFF }

data class TasbihSaved(
    val mode: TasbihMode = TasbihMode.Default,
    val progress: TasbihProgress = TasbihProgress(),
    /** Chosen target for a single dhikr or dua; null = its default, 0 = open-ended. */
    val targetOverride: Int? = null,
    val haptics: TasbihHapticsMode = TasbihHapticsMode.EVERY_BEAD,
    val todayDate: LocalDate? = null,
    val todayCount: Int = 0,
    val total: Long = 0,
)

/** Tasbih state in DataStore, so a count survives leaving the tab or closing the app. */
@Singleton
class TasbihRepository @Inject constructor(private val dataStore: DataStore<Preferences>) {
    private object Keys {
        val MODE = stringPreferencesKey("tasbih_mode")
        val STEP = intPreferencesKey("tasbih_step")
        val COUNT = intPreferencesKey("tasbih_count")
        val ROUNDS = intPreferencesKey("tasbih_rounds")
        val TARGET = intPreferencesKey("tasbih_target")
        val HAPTICS = stringPreferencesKey("tasbih_haptics")
        val TODAY_DATE = longPreferencesKey("tasbih_today_epoch_day")
        val TODAY_COUNT = intPreferencesKey("tasbih_today_count")
        val TOTAL = longPreferencesKey("tasbih_total")
    }

    suspend fun load(): TasbihSaved {
        val p = dataStore.data.first()
        return TasbihSaved(
            mode = TasbihMode.fromKey(p[Keys.MODE]),
            progress = TasbihProgress(p[Keys.STEP] ?: 0, p[Keys.COUNT] ?: 0, p[Keys.ROUNDS] ?: 0),
            targetOverride = p[Keys.TARGET],
            haptics = p[Keys.HAPTICS]?.let { runCatching { TasbihHapticsMode.valueOf(it) }.getOrNull() } ?: TasbihHapticsMode.EVERY_BEAD,
            todayDate = p[Keys.TODAY_DATE]?.let(LocalDate::ofEpochDay),
            todayCount = p[Keys.TODAY_COUNT] ?: 0,
            total = p[Keys.TOTAL] ?: 0,
        )
    }

    suspend fun save(s: TasbihSaved) = dataStore.edit {
        it[Keys.MODE] = s.mode.key
        it[Keys.STEP] = s.progress.step
        it[Keys.COUNT] = s.progress.count
        it[Keys.ROUNDS] = s.progress.rounds
        if (s.targetOverride == null) it.remove(Keys.TARGET) else it[Keys.TARGET] = s.targetOverride
        it[Keys.HAPTICS] = s.haptics.name
        if (s.todayDate == null) it.remove(Keys.TODAY_DATE) else it[Keys.TODAY_DATE] = s.todayDate.toEpochDay()
        it[Keys.TODAY_COUNT] = s.todayCount
        it[Keys.TOTAL] = s.total
    }
}
