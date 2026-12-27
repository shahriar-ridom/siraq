package app.wakt.reminders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.wakt.core.i18n.L10n
import app.wakt.data.hadith.HadithRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Posts the first hadith of the day's deck, the same one the Today card opens on. */
@HiltWorker
class DailyHadithWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val hadiths: HadithRepository,
    private val notifier: WaktNotifier,
    private val clock: Clock,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val language = L10n.locale.language
        val pick = hadiths.deck(LocalDate.now(clock), language).firstOrNull() ?: return Result.success()
        val hadith = hadiths.hadith(pick.id, language) ?: return Result.success()
        notifier.showHadith(hadith, hadiths.edition(language)?.version.orEmpty())
        return Result.success()
    }
}

/** Runs [DailyHadithWorker] about 10 each morning while the setting is on. Needs no exact alarm. */
@Singleton
class DailyHadithScheduler @Inject constructor(@param:ApplicationContext private val context: Context, private val clock: Clock) {
    fun set(enabled: Boolean) {
        val work = WorkManager.getInstance(context)
        if (!enabled) { work.cancelUniqueWork(WORK); return }
        val request = PeriodicWorkRequestBuilder<DailyHadithWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(untilNext(ZonedDateTime.now(clock)))
            .build()
        work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    companion object {
        private const val WORK = "daily-hadith"
        val TIME: LocalTime = LocalTime.of(10, 0)

        /** From [now] to the next [TIME], today or tomorrow. */
        fun untilNext(now: ZonedDateTime): Duration {
            val today = now.with(TIME)
            return Duration.between(now, if (today.isAfter(now)) today else today.plusDays(1))
        }
    }
}
