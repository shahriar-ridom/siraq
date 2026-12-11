package app.wakt.domain.model

enum class Prayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA }

/** Stored as [code] in Room so renaming an enum constant never corrupts history. */
enum class PrayerStatus(val code: Int) {
    NONE(0),
    /** Prayed, within or after its wakt. */
    PRAYED(1),
    /** Prayed on time or in congregation: earns the +50 bonus. */
    ON_TIME(2);

    val isPrayed: Boolean get() = this != NONE

    companion object {
        fun fromCode(code: Int): PrayerStatus = entries.firstOrNull { it.code == code } ?: NONE
    }
}

/** One day's five fard prayers. Missing entries count as [PrayerStatus.NONE]. */
data class FardDay(val statuses: Map<Prayer, PrayerStatus> = emptyMap()) {
    operator fun get(prayer: Prayer): PrayerStatus = statuses[prayer] ?: PrayerStatus.NONE
    val prayedCount: Int get() = Prayer.entries.count { get(it).isPrayed }
    val onTimeCount: Int get() = Prayer.entries.count { get(it) == PrayerStatus.ON_TIME }
    val isComplete: Boolean get() = prayedCount == Prayer.entries.size

    fun with(prayer: Prayer, status: PrayerStatus) = FardDay(statuses + (prayer to status))
}
