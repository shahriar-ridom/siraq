package app.wakt.data.quran

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.wakt.MainActivity
import app.wakt.R
import app.wakt.core.i18n.L10n
import app.wakt.playback.RecitationService
import app.wakt.reminders.WaktNotifier
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/** Offline state of one surah's recitation. */
sealed interface DownloadStatus {
    /** In the queue, waiting its turn (or for a connection). */
    data object Queued : DownloadStatus
    /** Downloading now; [progress] is 0..1. */
    data class Downloading(val progress: Float) : DownloadStatus
    data object Downloaded : DownloadStatus
}

/**
 * A queue of surahs to save for offline use: recitation plus both translations. One worker
 * takes them in order as a foreground job, with a progress notification, so the queue keeps
 * going when the app is closed. The queue is saved to disk and resumes after a restart; files
 * already saved are skipped, so a retry picks up where it stopped.
 */
@Singleton
class QuranDownloads @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val files: QuranFiles,
) {
    private val work get() = WorkManager.getInstance(context)
    private val queueFile get() = files.text("download_queue.txt")
    private val downloaded = MutableStateFlow(files.downloadedSurahs())
    private val _queue = MutableStateFlow(readQueue())
    /** Surahs waiting or downloading, in order. */
    val queue: StateFlow<List<Int>> = _queue.asStateFlow()
    /** The surah being downloaded now and how far along it is. */
    private val current = MutableStateFlow<Pair<Int, Float>?>(null)

    val status: Flow<Map<Int, DownloadStatus>> = combine(downloaded, _queue, current) { done, queue, now ->
        val map = HashMap<Int, DownloadStatus>()
        done.forEach { map[it] = DownloadStatus.Downloaded }
        queue.forEach { map[it] = DownloadStatus.Queued }
        now?.let { (surah, p) -> if (surah in queue) map[surah] = DownloadStatus.Downloading(p) }
        map
    }

    init {
        // Pick an interrupted queue back up (the app was killed, or the phone restarted).
        if (_queue.value.isNotEmpty()) startWorker()
    }

    fun isDownloaded(surah: Int) = surah in downloaded.value

    fun download(surah: Int) = enqueue(listOf(surah))

    /** Queues every surah that isn't saved yet, in mushaf order. */
    fun downloadAll() = enqueue((1..114).toList())

    private fun enqueue(surahs: List<Int>) {
        val added = surahs.filter { it !in downloaded.value }
        if (added.isEmpty()) return
        updateQueue { q -> q + added.filter { it !in q } }
        startWorker()
    }

    /**
     * Appends rather than keeps: a worker that is just finishing has already looked at the
     * queue, so a fresh one follows it and picks up whatever was added since.
     */
    private fun startWorker() {
        val request = OneTimeWorkRequestBuilder<QuranDownloadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG)
            .build()
        work.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Drops [surah] from the queue; the worker notices between ayahs and moves on. */
    fun cancel(surah: Int) = updateQueue { q -> q - surah }

    fun cancelAll() {
        updateQueue { emptyList() }
        work.cancelUniqueWork(WORK_NAME)
    }

    fun delete(surah: Int) {
        cancel(surah)
        files.deleteAudio(surah)
        downloaded.value = files.downloadedSurahs()
    }

    // Called by the worker.
    internal fun next(): Int? = _queue.value.firstOrNull()
    internal fun isQueued(surah: Int) = surah in _queue.value
    internal fun progress(surah: Int, p: Float) { current.value = surah to p }
    internal fun finished(surah: Int) {
        downloaded.value = files.downloadedSurahs()
        updateQueue { q -> q - surah }
        current.update { if (it?.first == surah) null else it }
    }
    internal fun stopped() { current.value = null }

    @Synchronized
    private fun updateQueue(change: (List<Int>) -> List<Int>) {
        val q = change(_queue.value)
        _queue.value = q
        runCatching {
            if (q.isEmpty()) queueFile.delete()
            else { queueFile.parentFile?.mkdirs(); queueFile.writeText(q.joinToString(",")) }
        }
    }

    private fun readQueue(): List<Int> = runCatching {
        queueFile.takeIf { it.exists() }?.readText()?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.filter { it in 1..114 }
    }.getOrNull().orEmpty().distinct().filter { !files.completeMarker(it).exists() }

    companion object {
        const val TAG = "quran_download"
        const val WORK_NAME = "quran_downloads"
        const val NOTIFICATION_ID = 40
        const val DONE_NOTIFICATION_ID = 41
    }
}

/** The surah left the queue while it was downloading. */
private class SurahCancelled : Exception()

@HiltWorker
class QuranDownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: QuranRepository,
    private val files: QuranFiles,
    private val downloads: QuranDownloads,
    private val notifier: WaktNotifier,
) : CoroutineWorker(context, params) {

    private val manager = context.getSystemService(NotificationManager::class.java)
    private var foreground = false

    override suspend fun doWork(): Result {
        var saved = 0
        try {
            val names = runCatching { repository.surahs().map { it.localized() }.associate { it.number to it.displayName } }.getOrDefault(emptyMap())
            while (true) {
                val surah = downloads.next() ?: break
                val name = names[surah] ?: surah.toString()
                show(name, 0, downloads.queue.value.size - 1)
                try {
                    downloadSurah(surah) { p -> show(name, (p * 100).toInt(), downloads.queue.value.size - 1) }
                    files.completeMarker(surah).writeText("")
                    saved++
                } catch (_: SurahCancelled) {
                    // Cancelled from the app; the queue already moved past it.
                }
                downloads.finished(surah)
            }
            downloads.stopped()
            manager.cancel(QuranDownloads.NOTIFICATION_ID)
            if (saved > 0) showDone(saved)
            return Result.success()
        } catch (e: CancellationException) {
            downloads.stopped()
            manager.cancel(QuranDownloads.NOTIFICATION_ID)
            // "Cancel" on the notification or in the app empties the queue; a lost connection keeps it.
            if (stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP) downloads.cancelAll()
            throw e
        } catch (e: Exception) {
            downloads.stopped()
            manager.cancel(QuranDownloads.NOTIFICATION_ID)
            return if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }

    private suspend fun downloadSurah(surah: Int, onProgress: suspend (Float) -> Unit) {
        // Text first, both languages, so switching language offline still works.
        var ayahs: List<Ayah> = emptyList()
        QuranRepository.TRANSLATIONS.forEach { ayahs = repository.surah(surah, it) }
        val done = AtomicInteger(0)
        val gate = Semaphore(4)
        var lastPercent = -1
        downloads.progress(surah, 0f)
        coroutineScope {
            ayahs.map { a ->
                async {
                    gate.withPermit {
                        if (!downloads.isQueued(surah)) throw SurahCancelled()
                        repository.download(a.audioUrl, files.audioFile(surah, a.numberInSurah))
                    }
                    val p = done.incrementAndGet().toFloat() / ayahs.size
                    downloads.progress(surah, p)
                    // The notification only needs whole percents.
                    val percent = (p * 100).toInt()
                    if (percent != lastPercent) { lastPercent = percent; onProgress(p) }
                }
            }.awaitAll()
        }
    }

    private suspend fun show(name: String, percent: Int, remaining: Int) {
        val text = if (remaining > 0) L10n.str(R.string.quran_dl_notif_text, percent, remaining) else L10n.str(R.string.quran_dl_percent, percent)
        val notification = NotificationCompat.Builder(applicationContext, WaktNotifier.CH_DOWNLOAD)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(L10n.str(R.string.quran_dl_notif_title, name))
            .setContentText(text)
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            // Nothing private in a surah name, so show it on the lock screen too.
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openQuran())
            .addAction(0, L10n.str(R.string.cancel_label), WorkManager.getInstance(applicationContext).createCancelPendingIntent(id))
            .build()
        if (!foreground) {
            // Not allowed when the job starts in the background (say, when the connection
            // comes back); the queue still runs, just without the foreground promise.
            foreground = runCatching { setForeground(foregroundInfo(notification)) }.isSuccess
        }
        if (notifier.canPost()) manager.notify(QuranDownloads.NOTIFICATION_ID, notification)
    }

    private fun foregroundInfo(n: Notification) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ForegroundInfo(QuranDownloads.NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(QuranDownloads.NOTIFICATION_ID, n)

    private fun showDone(saved: Int) {
        if (!notifier.canPost()) return
        manager.cancel(QuranDownloads.NOTIFICATION_ID)
        val n = NotificationCompat.Builder(applicationContext, WaktNotifier.CH_DOWNLOAD)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(L10n.str(R.string.quran_dl_done_title))
            .setContentText(L10n.context.resources.getQuantityString(R.plurals.quran_dl_done_text, saved, saved))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openQuran())
            .build()
        manager.notify(QuranDownloads.DONE_NOTIFICATION_ID, n)
    }

    private fun openQuran(): PendingIntent = PendingIntent.getActivity(
        applicationContext, 1,
        Intent(applicationContext, MainActivity::class.java).setAction(RecitationService.ACTION_OPEN_QURAN).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
