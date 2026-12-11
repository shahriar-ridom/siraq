package app.wakt.data.local

import androidx.room.TypeConverter
import app.wakt.domain.model.DeedCategory
import app.wakt.domain.model.PrayerStatus
import java.time.LocalDate

class Converters {
    @TypeConverter fun dateToEpochDay(date: LocalDate): Long = date.toEpochDay()
    @TypeConverter fun epochDayToDate(day: Long): LocalDate = LocalDate.ofEpochDay(day)

    @TypeConverter fun statusToCode(status: PrayerStatus): Int = status.code
    @TypeConverter fun codeToStatus(code: Int): PrayerStatus = PrayerStatus.fromCode(code)

    @TypeConverter fun categoryToCode(category: DeedCategory): Int = category.code
    @TypeConverter fun codeToCategory(code: Int): DeedCategory = DeedCategory.fromCode(code)

    /** Compact list of heatmap levels, e.g. "0,3,4,2,3,3,1". */
    @TypeConverter fun levelsToString(levels: List<Int>): String = levels.joinToString(",")
    @TypeConverter fun stringToLevels(raw: String): List<Int> =
        if (raw.isEmpty()) emptyList() else raw.split(',').map(String::toInt)
}
