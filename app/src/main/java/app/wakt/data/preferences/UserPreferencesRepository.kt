package app.wakt.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.wakt.domain.model.AsrMadhab
import app.wakt.domain.model.CalculationMethodPref
import app.wakt.domain.model.GeoPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton


data class UserPreferences(
    val calculationMethod: CalculationMethodPref = CalculationMethodPref.ISLAMIC_FOUNDATION_BANGLADESH,
    val asrMadhab: AsrMadhab = AsrMadhab.HANAFI,
    val nudgeMinutesBeforeEnd: Int = 20,
    val dynamicColor: Boolean = false, // brand palette by default; wallpaper colors are opt-in
    /** Follows the sun until another look is picked. */
    val themeMode: ThemeMode = ThemeMode.SUN,
    /** Non-null while Excused / Travel mode is on: streaks are frozen from this date. */
    val excusedSince: LocalDate? = null,
    /** Null until the user grants location or picks a city; no reminders are scheduled without it. */
    val location: GeoPoint? = null,
    val locationLabel: String? = null,
    /** Silence wakt reminders while Excused / Travel mode is on. */
    val muteRemindersWhenExcused: Boolean = true,
    /** Name squadmates see. Empty until the user sets it when creating or joining a squad. */
    val displayName: String = "",
    /** Night watch: phased sleep reminders and the red evening tint. */
    val nightWatchEnabled: Boolean = true,
    /** Bedtime as minutes after local midnight; values before noon mean after midnight. */
    val bedtimeMinutes: Int = 22 * 60 + 30,
    /** Epoch day of the evening the user said "going to sleep" on; quiets that one night. */
    val restedEvening: Long? = null,
    /** Jumu'ah: Friday reminders, the Friday card and the Jumu'ah name on Friday's Dhuhr. */
    val jumuahEnabled: Boolean = true,
    /** Prays Jumu'ah at a masjid: adds ghusl, go-early and khutbah reminders. */
    val jumuahAttend: Boolean = true,
    /** The local khutbah time, as minutes after midnight. */
    val khutbahMinutes: Int = 13 * 60,
    /** Epoch day of the Friday [jumuahDone] belongs to; a new Friday starts empty. */
    val jumuahDay: Long? = null,
    /** [app.wakt.domain.friday.FridaySunnah] names ticked off on [jumuahDay]. */
    val jumuahDone: Set<String> = emptySet(),
    /** Days added to the Umm al-Qura Hijri date to match the local moon sighting, −2..2. */
    val hijriOffset: Int = 0,
    /** A notification with one of the day's hadiths each morning; off until asked for. */
    val dailyHadith: Boolean = false,
    /** First-run setup (account, permissions, preferences) is done. */
    val onboarded: Boolean = false,
    /** The guided tour has been shown (finished or skipped). */
    val tourSeen: Boolean = false,
) {
    val khutbahTime: java.time.LocalTime get() = java.time.LocalTime.of(khutbahMinutes / 60 % 24, khutbahMinutes % 60)

    /** Sunnahs ticked off for [friday]; empty for any other Friday. */
    fun jumuahDoneOn(friday: LocalDate): Set<String> = if (jumuahDay == friday.toEpochDay()) jumuahDone else emptySet()

    val bedtime: java.time.LocalTime get() = java.time.LocalTime.of(bedtimeMinutes / 60 % 24, bedtimeMinutes % 60)
}

/**
 * Light or dark appearance. SUN is light from sunrise to Maghrib and dark from Maghrib to sunrise;
 * SYSTEM follows the phone's dark theme setting.
 */
enum class ThemeMode { SUN, SYSTEM, LIGHT, DARK }

@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val CALC_METHOD = stringPreferencesKey("calc_method")
        val MADHAB = stringPreferencesKey("asr_madhab")
        val NUDGE_MINUTES = intPreferencesKey("nudge_minutes_before_end")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val THEME_MODE = androidx.datastore.preferences.core.stringPreferencesKey("theme_mode")
        val EXCUSED_SINCE = longPreferencesKey("excused_since_epoch_day")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val LOCATION_LABEL = stringPreferencesKey("location_label")
        val MUTE_WHEN_EXCUSED = booleanPreferencesKey("mute_reminders_when_excused")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val NIGHT_WATCH = booleanPreferencesKey("night_watch_enabled")
        val BEDTIME = intPreferencesKey("bedtime_minutes")
        val RESTED_EVENING = longPreferencesKey("rested_evening_epoch_day")
        val JUMUAH = booleanPreferencesKey("jumuah_enabled")
        val JUMUAH_ATTEND = booleanPreferencesKey("jumuah_attend")
        val KHUTBAH = intPreferencesKey("khutbah_minutes")
        val JUMUAH_DAY = longPreferencesKey("jumuah_day_epoch_day")
        val JUMUAH_DONE = stringSetPreferencesKey("jumuah_done")
        val HIJRI_OFFSET = intPreferencesKey("hijri_offset_days")
        val DAILY_HADITH = booleanPreferencesKey("daily_hadith_enabled")
        val RESTORED_FOR = stringPreferencesKey("history_restored_for_user")
        val SYNCED_FOR = stringPreferencesKey("synced_for_user")
        val GOOGLE_ACCOUNT = booleanPreferencesKey("google_account")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val TOUR_SEEN = booleanPreferencesKey("tour_seen")
    }

    val preferences: Flow<UserPreferences> = dataStore.data.map { p ->
        val defaults = UserPreferences()
        UserPreferences(
            calculationMethod = p[Keys.CALC_METHOD]?.let { enumOrNull<CalculationMethodPref>(it) } ?: defaults.calculationMethod,
            asrMadhab = p[Keys.MADHAB]?.let { enumOrNull<AsrMadhab>(it) } ?: defaults.asrMadhab,
            nudgeMinutesBeforeEnd = p[Keys.NUDGE_MINUTES] ?: defaults.nudgeMinutesBeforeEnd,
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: defaults.dynamicColor,
            themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: defaults.themeMode,
            excusedSince = p[Keys.EXCUSED_SINCE]?.let(LocalDate::ofEpochDay),
            location = p[Keys.LATITUDE]?.let { lat -> p[Keys.LONGITUDE]?.let { lng -> GeoPoint(lat, lng) } },
            locationLabel = p[Keys.LOCATION_LABEL],
            muteRemindersWhenExcused = p[Keys.MUTE_WHEN_EXCUSED] ?: defaults.muteRemindersWhenExcused,
            displayName = p[Keys.DISPLAY_NAME] ?: defaults.displayName,
            nightWatchEnabled = p[Keys.NIGHT_WATCH] ?: defaults.nightWatchEnabled,
            bedtimeMinutes = p[Keys.BEDTIME] ?: defaults.bedtimeMinutes,
            restedEvening = p[Keys.RESTED_EVENING],
            jumuahEnabled = p[Keys.JUMUAH] ?: defaults.jumuahEnabled,
            jumuahAttend = p[Keys.JUMUAH_ATTEND] ?: defaults.jumuahAttend,
            khutbahMinutes = p[Keys.KHUTBAH] ?: defaults.khutbahMinutes,
            jumuahDay = p[Keys.JUMUAH_DAY],
            jumuahDone = p[Keys.JUMUAH_DONE] ?: emptySet(),
            hijriOffset = p[Keys.HIJRI_OFFSET] ?: defaults.hijriOffset,
            dailyHadith = p[Keys.DAILY_HADITH] ?: defaults.dailyHadith,
            // Installs from before onboarding existed already chose a location: they're set up.
            onboarded = p[Keys.ONBOARDED] ?: false,
            tourSeen = p[Keys.TOUR_SEEN] ?: false,
        )
    }

    suspend fun current(): UserPreferences = preferences.first()

    suspend fun setCalculationMethod(method: CalculationMethodPref) = dataStore.edit { it[Keys.CALC_METHOD] = method.name }
    suspend fun setAsrMadhab(madhab: AsrMadhab) = dataStore.edit { it[Keys.MADHAB] = madhab.name }
    suspend fun setNudgeMinutesBeforeEnd(minutes: Int) =
        dataStore.edit { it[Keys.NUDGE_MINUTES] = minutes.coerceIn(5, 60) }
    suspend fun setLocation(point: GeoPoint, label: String?) = dataStore.edit {
        it[Keys.LATITUDE] = point.latitude
        it[Keys.LONGITUDE] = point.longitude
        if (label == null) it.remove(Keys.LOCATION_LABEL) else it[Keys.LOCATION_LABEL] = label
    }
    suspend fun setMuteRemindersWhenExcused(mute: Boolean) = dataStore.edit { it[Keys.MUTE_WHEN_EXCUSED] = mute }
    suspend fun setDisplayName(name: String) = dataStore.edit { it[Keys.DISPLAY_NAME] = name.trim().take(40) }
    /** The server account whose own history has already been merged into Room (once per account). */
    suspend fun historyRestoredFor(): String? = dataStore.data.first()[Keys.RESTORED_FOR]
    suspend fun setHistoryRestoredFor(userId: String?) = dataStore.edit {
        if (userId == null) it.remove(Keys.RESTORED_FOR) else it[Keys.RESTORED_FOR] = userId
    }
    /** Whether the person signed in with Google and hasn't signed out since. */
    val googleAccount: Flow<Boolean> = dataStore.data.map { it[Keys.GOOGLE_ACCOUNT] ?: false }.distinctUntilChanged()
    suspend fun hasGoogleAccount(): Boolean = googleAccount.first()
    suspend fun setGoogleAccount(signedIn: Boolean) = dataStore.edit { it[Keys.GOOGLE_ACCOUNT] = signedIn }

    /** The server account that this phone's "synced" marks refer to. */
    suspend fun syncedFor(): String? = dataStore.data.first()[Keys.SYNCED_FOR]
    suspend fun setSyncedFor(userId: String?) = dataStore.edit {
        if (userId == null) it.remove(Keys.SYNCED_FOR) else it[Keys.SYNCED_FOR] = userId
    }
    /**
     * Run once at startup, before any screen: an install from before onboarding existed (it
     * already has a location) counts as set up. Deciding this later would let a location found
     * mid-setup skip the rest of it.
     */
    suspend fun settleOnboarding() = dataStore.edit {
        if (it[Keys.ONBOARDED] == null) it[Keys.ONBOARDED] = it[Keys.LATITUDE] != null
    }
    suspend fun setOnboarded(done: Boolean) = dataStore.edit { it[Keys.ONBOARDED] = done }
    suspend fun setTourSeen(seen: Boolean) = dataStore.edit { it[Keys.TOUR_SEEN] = seen }
    suspend fun setDynamicColor(enabled: Boolean) = dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }

    suspend fun setNightWatchEnabled(enabled: Boolean) = dataStore.edit { it[Keys.NIGHT_WATCH] = enabled }
    suspend fun setBedtimeMinutes(minutes: Int) = dataStore.edit { it[Keys.BEDTIME] = Math.floorMod(minutes, 24 * 60) }
    suspend fun setRestedEvening(evening: LocalDate?) = dataStore.edit {
        if (evening == null) it.remove(Keys.RESTED_EVENING) else it[Keys.RESTED_EVENING] = evening.toEpochDay()
    }

    suspend fun setJumuahEnabled(enabled: Boolean) = dataStore.edit { it[Keys.JUMUAH] = enabled }
    suspend fun setJumuahAttend(attend: Boolean) = dataStore.edit { it[Keys.JUMUAH_ATTEND] = attend }
    suspend fun setKhutbahMinutes(minutes: Int) = dataStore.edit { it[Keys.KHUTBAH] = minutes.coerceIn(11 * 60, 15 * 60) }

    /** Ticks [sunnah] on or off for [friday]; a different Friday starts a fresh list. */
    suspend fun setJumuahDone(friday: LocalDate, sunnah: String, done: Boolean) = dataStore.edit {
        val day = friday.toEpochDay()
        val current = if (it[Keys.JUMUAH_DAY] == day) it[Keys.JUMUAH_DONE].orEmpty() else emptySet()
        it[Keys.JUMUAH_DAY] = day
        it[Keys.JUMUAH_DONE] = if (done) current + sunnah else current - sunnah
    }

    suspend fun setHijriOffset(days: Int) = dataStore.edit { it[Keys.HIJRI_OFFSET] = days.coerceIn(-2, 2) }

    suspend fun setDailyHadith(enabled: Boolean) = dataStore.edit { it[Keys.DAILY_HADITH] = enabled }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[Keys.THEME_MODE] = mode.name }

    /** Prefer [app.wakt.data.repository.IbadahRepository.setExcusedMode], which also persists the frozen days. */
    internal suspend fun setExcusedSince(date: LocalDate?) = dataStore.edit {
        if (date == null) it.remove(Keys.EXCUSED_SINCE) else it[Keys.EXCUSED_SINCE] = date.toEpochDay()
    }
}

private inline fun <reified E : Enum<E>> enumOrNull(name: String): E? =
    enumValues<E>().firstOrNull { it.name == name }
