package app.wakt.data.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import app.wakt.BuildConfig
import app.wakt.MainActivity
import app.wakt.R
import app.wakt.core.i18n.L10n
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Android's installer reports here on the session [UpdateRepository.install] committed. */
@AndroidEntryPoint
class UpdateInstallReceiver : BroadcastReceiver() {
    @Inject lateinit var updates: UpdateRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
        updates.onInstallStatus(status, confirm)
    }

    companion object {
        const val ACTION = "app.wakt.UPDATE_INSTALL_STATUS"
    }
}

/**
 * Installing an update ends the old process and Android doesn't reopen the app, so the new
 * version says it's ready and opens with a tap.
 */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED || !BuildConfig.UPDATES_ENABLED) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, L10n.str(R.string.ch_updates), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = L10n.str(R.string.ch_updates_desc)
            },
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        runCatching {
            nm.notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_wakt)
                    .setContentTitle(L10n.str(R.string.update_done, BuildConfig.VERSION_NAME))
                    .setContentText(L10n.str(R.string.update_done_body))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setTimeoutAfter(6 * 60 * 60 * 1000L)
                    .build(),
            )
        }
    }

    private companion object {
        const val CHANNEL = "updates"
        const val NOTIFICATION_ID = 7_301
    }
}
