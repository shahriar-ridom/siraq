package app.wakt.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import app.wakt.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** What `update.json` on the latest GitHub release says. Written by the release workflow. */
@Serializable
data class ReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val url: String,
    val sha256: String,
    val size: Long = 0,
    val notes: String = "",
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    /** [progress] is 0..1, or null while the size is unknown. */
    data class Downloading(val release: ReleaseInfo, val progress: Float?) : UpdateState
    /** Downloaded and checked; installing needs the user's go-ahead (and, once, the permission). */
    data class ReadyToInstall(val release: ReleaseInfo, val needsPermission: Boolean) : UpdateState
    data class Installing(val release: ReleaseInfo) : UpdateState
    /** Android's own confirmation screen, to be shown by the activity. */
    data class Confirm(val release: ReleaseInfo, val intent: Intent) : UpdateState
    data class Failed(val release: ReleaseInfo, val reason: Reason) : UpdateState

    enum class Reason { DOWNLOAD, CORRUPT, INSTALL }
}

/**
 * Checks GitHub for a newer release, downloads its APK into the app's cache and installs it
 * with [PackageInstaller], so the user never leaves the app (Android still shows its own
 * one-tap confirmation, and the first time asks to allow installs from Siraq).
 *
 * The version check reads `releases/latest/download/update.json`, a plain file redirect, and
 * not GitHub's API, which allows only 60 requests an hour per IP address: on a mobile network
 * many phones share one.
 */
@Singleton
class UpdateRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val http = HttpClient(OkHttp)
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val dir get() = File(context.cacheDir, "updates").apply { mkdirs() }

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val enabled: Boolean get() = BuildConfig.UPDATES_ENABLED

    /**
     * Looks for a newer release. Automatic checks run at most every few hours and stay quiet
     * about a version the user put off; [manual] checks always ask and always show it.
     * Returns the newer release, or null when this is the latest (or the check failed).
     */
    suspend fun check(manual: Boolean = false): ReleaseInfo? = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext null
        if (_state.value !is UpdateState.Idle && _state.value !is UpdateState.Available) return@withContext null
        val now = System.currentTimeMillis()
        if (!manual && now - prefs.getLong(KEY_CHECKED, 0) < CHECK_EVERY_MS) return@withContext null
        val release = runCatching {
            val response = http.get(BuildConfig.UPDATE_URL)
            if (!response.status.isSuccess()) return@runCatching null
            json.decodeFromString<ReleaseInfo>(response.bodyAsText())
        }.getOrNull()
        prefs.edit().putLong(KEY_CHECKED, now).apply()
        cleanUp(keep = null)
        val newer = release?.takeIf { it.versionCode > BuildConfig.VERSION_CODE } ?: return@withContext null
        val snoozed = prefs.getInt(KEY_SNOOZED_CODE, 0) == newer.versionCode && now < prefs.getLong(KEY_SNOOZED_UNTIL, 0)
        if (manual || !snoozed) _state.value = UpdateState.Available(newer)
        newer
    }

    /** "Later": hide this version for a day. A newer one still shows straight away. */
    fun snooze() {
        val release = (_state.value as? UpdateState.Available)?.release ?: (_state.value as? UpdateState.Failed)?.release
        if (release != null) prefs.edit()
            .putInt(KEY_SNOOZED_CODE, release.versionCode)
            .putLong(KEY_SNOOZED_UNTIL, System.currentTimeMillis() + SNOOZE_MS)
            .apply()
        _state.value = UpdateState.Idle
    }

    /** Downloads the APK (progress in [state]), checks its hash, then moves on to installing. */
    suspend fun download(release: ReleaseInfo) = withContext(Dispatchers.IO) {
        val file = apkFile(release)
        _state.value = UpdateState.Downloading(release, 0f)
        val ok = runCatching {
            if (file.exists() && sha256(file).equals(release.sha256, ignoreCase = true)) return@runCatching true
            val part = File(dir, file.name + ".part")
            http.prepareGet(release.url).execute { response ->
                if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
                val total = response.contentLength()?.takeIf { it > 0 } ?: release.size.takeIf { it > 0 }
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(64 * 1024)
                var read = 0L
                var lastEmit = 0L
                part.outputStream().use { out ->
                    while (true) {
                        val n = channel.readAvailable(buffer)
                        if (n < 0) break
                        if (n == 0) { if (channel.isClosedForRead) break else continue }
                        out.write(buffer, 0, n)
                        read += n
                        val t = SystemClock.elapsedRealtime()
                        if (t - lastEmit > 100) {
                            lastEmit = t
                            _state.value = UpdateState.Downloading(release, total?.let { (read.toFloat() / it).coerceIn(0f, 1f) })
                        }
                    }
                }
            }
            _state.value = UpdateState.Downloading(release, 1f)
            // A cut-off or tampered download never reaches the installer.
            if (!sha256(part).equals(release.sha256, ignoreCase = true)) {
                part.delete()
                _state.value = UpdateState.Failed(release, UpdateState.Reason.CORRUPT)
                return@runCatching false
            }
            part.renameTo(file)
        }.getOrElse {
            if (it is kotlinx.coroutines.CancellationException) { _state.value = UpdateState.Available(release); throw it }
            _state.value = UpdateState.Failed(release, UpdateState.Reason.DOWNLOAD)
            false
        }
        if (ok) _state.value = UpdateState.ReadyToInstall(release, needsPermission = !canInstall())
    }

    /** Whether Android lets Siraq install packages; the user allows it once in system settings. */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Called when the user is back from the "install unknown apps" setting. */
    fun refreshPermission() = _state.update { s ->
        if (s is UpdateState.ReadyToInstall) s.copy(needsPermission = !canInstall()) else s
    }

    /** Hands the verified APK to Android's installer. Its answer arrives in [UpdateInstallReceiver]. */
    suspend fun install(release: ReleaseInfo) = withContext(Dispatchers.IO) {
        val file = apkFile(release)
        if (!file.exists()) { _state.value = UpdateState.Available(release); return@withContext }
        _state.value = UpdateState.Installing(release)
        runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(file.length())
                // Once Siraq is the app that installed itself, later updates can skip the prompt.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val callback = Intent(context, UpdateInstallReceiver::class.java).setAction(UpdateInstallReceiver.ACTION)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(context, id, callback, flags).intentSender)
            }
        }.onFailure { _state.value = UpdateState.Failed(release, UpdateState.Reason.INSTALL) }
    }

    /** From [UpdateInstallReceiver]: what the installer made of the session. */
    internal fun onInstallStatus(status: Int, confirm: Intent?) {
        val release = when (val s = _state.value) {
            is UpdateState.Installing -> s.release
            is UpdateState.Confirm -> s.release
            else -> return
        }
        _state.value = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                if (confirm != null) UpdateState.Confirm(release, confirm) else UpdateState.Failed(release, UpdateState.Reason.INSTALL)
            // On success Android restarts nothing: the old process is simply gone.
            PackageInstaller.STATUS_SUCCESS -> UpdateState.Idle
            // Backed out of Android's confirmation: offer the same install again.
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateState.ReadyToInstall(release, needsPermission = !canInstall())
            else -> UpdateState.Failed(release, UpdateState.Reason.INSTALL)
        }
    }

    /** The activity has shown Android's confirmation; wait for its answer. */
    fun confirmShown() = _state.update { if (it is UpdateState.Confirm) UpdateState.Installing(it.release) else it }

    fun dismissFailure() { _state.value = UpdateState.Idle }

    private fun apkFile(release: ReleaseInfo) = File(dir, "siraq-${release.versionCode}.apk")

    /** Drops downloads of versions that are already installed or no longer wanted. */
    private fun cleanUp(keep: ReleaseInfo?) {
        dir.listFiles()?.filter { keep == null || it.name != apkFile(keep).name }?.forEach { it.delete() }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val KEY_CHECKED = "checked_at"
        const val KEY_SNOOZED_CODE = "snoozed_code"
        const val KEY_SNOOZED_UNTIL = "snoozed_until"
        const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L
        const val SNOOZE_MS = 24 * 60 * 60 * 1000L
    }
}
