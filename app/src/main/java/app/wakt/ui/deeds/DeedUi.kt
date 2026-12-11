package app.wakt.ui.deeds

import app.wakt.core.i18n.L10n
import app.wakt.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NoFood
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import app.wakt.domain.model.DeedCategory

val DeedCategory.label: String
    get() = when (this) {
        DeedCategory.SUNNAH_RAWATIB -> R.string.deed_sunnah
        DeedCategory.TAHAJJUD_WITR -> R.string.deed_tahajjud
        DeedCategory.QURAN_PAGE -> R.string.deed_quran
        DeedCategory.ADHKAR -> R.string.deed_adhkar
        DeedCategory.SADAQAH -> R.string.deed_sadaqah
        DeedCategory.VOLUNTARY_FAST -> R.string.deed_fast
        DeedCategory.CUSTOM -> R.string.deed_custom
        DeedCategory.DAY_DEED -> R.string.deed_day
    }.let(L10n::str)

val DeedCategory.shortLabel: String
    get() = when (this) {
        DeedCategory.SUNNAH_RAWATIB -> R.string.deed_short_sunnah
        DeedCategory.TAHAJJUD_WITR -> R.string.deed_short_tahajjud
        DeedCategory.QURAN_PAGE -> R.string.deed_short_quran
        DeedCategory.ADHKAR -> R.string.deed_short_adhkar
        DeedCategory.SADAQAH -> R.string.deed_short_sadaqah
        DeedCategory.VOLUNTARY_FAST -> R.string.deed_short_fast
        DeedCategory.CUSTOM -> R.string.deed_short_custom
        DeedCategory.DAY_DEED -> R.string.deed_short_day
    }.let(L10n::str)

val DeedCategory.icon: ImageVector
    get() = when (this) {
        DeedCategory.SUNNAH_RAWATIB -> Icons.Rounded.WbTwilight
        DeedCategory.TAHAJJUD_WITR -> Icons.Rounded.NightsStay
        DeedCategory.QURAN_PAGE -> Icons.Rounded.AutoStories
        DeedCategory.ADHKAR -> Icons.Rounded.SelfImprovement
        DeedCategory.SADAQAH -> Icons.Rounded.VolunteerActivism
        DeedCategory.VOLUNTARY_FAST -> Icons.Rounded.NoFood
        DeedCategory.CUSTOM -> Icons.Rounded.Favorite
        DeedCategory.DAY_DEED -> Icons.Rounded.WbSunny
    }

/** "3/5 prayers", "4/10 pages" … */
fun DeedCategory.progressLabel(done: Int): String = when (this) {
    DeedCategory.QURAN_PAGE -> L10n.str(R.string.progress_pages, done, dailyCap)
    DeedCategory.SUNNAH_RAWATIB -> L10n.str(R.string.progress_prayers, done, dailyCap)
    DeedCategory.ADHKAR -> L10n.str(R.string.progress_sessions, done, dailyCap)
    else -> L10n.str(R.string.progress_plain, done, dailyCap)
}

/** What a logged deed is called: day deeds store their DayDeed key and are named in the current language. */
val app.wakt.data.local.entity.DeedLogEntity.displayLabel: String
    get() = when (category) {
        DeedCategory.DAY_DEED -> app.wakt.domain.day.DayDeed.fromKey(customLabel)?.let { L10n.str(app.wakt.ui.home.dayDeedLabel(it)) } ?: category.label
        else -> customLabel ?: category.label
    }
