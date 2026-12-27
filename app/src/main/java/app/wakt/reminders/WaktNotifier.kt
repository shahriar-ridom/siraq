package app.wakt.reminders

import app.wakt.core.i18n.L10n
import app.wakt.core.i18n.text
import app.wakt.core.i18n.source
import app.wakt.ui.components.displayName
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.wakt.MainActivity
import app.wakt.R
import app.wakt.data.repository.LogResult
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.friday.Friday
import app.wakt.domain.friday.FridayPhase
import app.wakt.domain.friday.FridaySunnah
import app.wakt.domain.night.Night
import app.wakt.domain.night.NightPhase
import app.wakt.domain.prayer.WaktEventPlanner
import app.wakt.domain.prayer.WaktWindow
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * All wakt notifications. Each one is tagged with [WaktWindow.key], so clearing Asr never
 * touches a still-pending Dhuhr and vice versa.
 */
@Singleton
class WaktNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val manager = NotificationManagerCompat.from(context)
    private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

    fun ensureChannels() {
        val chime = Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.wakt_chime}")
        val audio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channels = listOf(
            NotificationChannel(CH_START, L10n.str(R.string.ch_start), NotificationManager.IMPORTANCE_HIGH).apply {
                description = L10n.str(R.string.ch_start_desc)
                setSound(chime, audio)
            },
            NotificationChannel(CH_NUDGE, L10n.str(R.string.ch_nudge), NotificationManager.IMPORTANCE_HIGH).apply {
                description = L10n.str(R.string.ch_nudge_desc)
            },
            // DEFAULT (not LOW) so Android 16 can promote it to a Live Update / Now Bar chip.
            NotificationChannel(CH_ONGOING, L10n.str(R.string.ch_ongoing), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = L10n.str(R.string.ch_ongoing_desc)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
            NotificationChannel(CH_CONFIRM, L10n.str(R.string.ch_confirm), NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CH_SQUAD, L10n.str(R.string.ch_squad), NotificationManager.IMPORTANCE_HIGH).apply {
                description = L10n.str(R.string.ch_squad_desc)
            },
            // DEFAULT, not HIGH: a bedtime nudge shouldn't pop over whatever is on screen.
            NotificationChannel(CH_NIGHT, L10n.str(R.string.ch_night), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = L10n.str(R.string.ch_night_desc)
            },
            // DEFAULT: Friday reminders should be heard, but not pop over the screen.
            NotificationChannel(CH_FRIDAY, L10n.str(R.string.ch_friday), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = L10n.str(R.string.ch_friday_desc)
            },
            // LOW: progress bars shouldn't buzz or pop up.
            NotificationChannel(CH_HADITH, L10n.str(R.string.ch_hadith), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = L10n.str(R.string.ch_hadith_desc)
            },
            NotificationChannel(CH_DOWNLOAD, L10n.str(R.string.ch_download), NotificationManager.IMPORTANCE_LOW).apply {
                description = L10n.str(R.string.ch_download_desc)
                setShowBadge(false)
            },
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(channels)
    }

    fun canPost(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Tier 1: the wakt has begun. */
    fun showWaktStart(window: WaktWindow, now: Instant) {
        val name = window.displayName
        val notification = NotificationCompat.Builder(context, CH_START)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setContentTitle(L10n.str(R.string.n_begun_title, name))
            .setContentText(L10n.str(R.string.n_begun_text, format(window.end)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setTimeoutAfter(Duration.between(now, window.end).toMillis().coerceAtLeast(1))
            .addAction(0, L10n.str(R.string.action_prayed_xp), actionIntent(window, NotificationActionReceiver.ACTION_PRAYED))
            .addAction(0, L10n.str(R.string.n_action_on_time), actionIntent(window, NotificationActionReceiver.ACTION_ON_TIME))
            .addAction(0, L10n.str(R.string.n_snooze), actionIntent(window, NotificationActionReceiver.ACTION_SNOOZE))
            .build()
        post(window.key, ID_START, notification)
    }

    /** Tier 2: the wakt ends soon and the prayer isn't logged. */
    fun showUrgencyNudge(window: WaktWindow, now: Instant) {
        val minutes = Duration.between(now, window.end).toMinutes().coerceAtLeast(1)
        val name = window.displayName
        val notification = NotificationCompat.Builder(context, CH_NUDGE)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setContentTitle(L10n.str(R.string.n_ends_title, name, minutes))
            .setContentText(L10n.str(R.string.n_ends_text, name, format(window.end)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setTimeoutAfter(Duration.between(now, window.end).toMillis().coerceAtLeast(1))
            .addAction(0, L10n.str(R.string.action_prayed_xp), actionIntent(window, NotificationActionReceiver.ACTION_PRAYED))
            .addAction(0, L10n.str(R.string.n_action_on_time), actionIntent(window, NotificationActionReceiver.ACTION_ON_TIME))
            .build()
        manager.cancel(window.key, ID_START)
        post(window.key, ID_NUDGE, notification)
    }

    /** A squadmate reminded us about [window]. Same check-in actions as the wakt reminders. */
    fun showSquadNudge(window: WaktWindow, fromNames: List<String>) {
        val name = window.displayName
        val who = when (fromNames.size) {
            1 -> fromNames[0]
            2 -> L10n.str(R.string.n_two_names, fromNames[0], fromNames[1])
            else -> L10n.str(R.string.n_many_names, fromNames[0], fromNames.size - 1)
        }
        val notification = NotificationCompat.Builder(context, CH_SQUAD)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setContentTitle(L10n.str(R.string.n_nudge_title, who, name))
            .setContentText(L10n.str(R.string.n_nudge_text, name, format(window.end)))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setTimeoutAfter(Duration.between(Instant.now(), window.end).toMillis().coerceAtLeast(1))
            .addAction(0, L10n.str(R.string.action_prayed_xp), actionIntent(window, NotificationActionReceiver.ACTION_PRAYED))
            .addAction(0, L10n.str(R.string.n_action_on_time), actionIntent(window, NotificationActionReceiver.ACTION_ON_TIME))
            .build()
        post(window.key, ID_SQUAD, notification)
    }

    /**
     * The persistent "active wakt pill": live countdown chronometer + ProgressStyle bar, requested
     * as a promoted ongoing notification (Android 16 Live Updates, Samsung Now Bar).
     */
    fun showOngoing(window: WaktWindow, now: Instant, minutesBeforeEnd: Int) {
        val total = window.duration.toMinutes().toInt().coerceAtLeast(1)
        val elapsed = Duration.between(window.start, now).toMinutes().toInt().coerceIn(0, total)
        val primary = ContextCompat.getColor(context, R.color.wakt_progress)
        val accent = ContextCompat.getColor(context, R.color.wakt_progress_nudge)

        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(total).setColor(primary)))
            .setProgress(elapsed)
        WaktEventPlanner.preEndAt(window, minutesBeforeEnd)?.let {
            val at = Duration.between(window.start, it).toMinutes().toInt()
            style.setProgressPoints(listOf(NotificationCompat.ProgressStyle.Point(at).setColor(accent)))
        }

        val name = window.displayName
        val builder = NotificationCompat.Builder(context, CH_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setContentTitle(name)
            .setContentText(L10n.str(R.string.n_ongoing_text, format(window.end)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(true)
            .setWhen(window.end.toEpochMilli())
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setStyle(style)
            .setRequestPromotedOngoing(true)
            .setContentIntent(openAppIntent())
            .addAction(0, L10n.str(R.string.action_prayed_xp), actionIntent(window, NotificationActionReceiver.ACTION_PRAYED))
            .addAction(0, L10n.str(R.string.n_action_on_time), actionIntent(window, NotificationActionReceiver.ACTION_ON_TIME))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) builder.setProgress(total, elapsed, false)
        post(window.key, ID_ONGOING, builder.build())
    }

    fun showCheckInConfirmation(prayer: Prayer, status: PrayerStatus, result: LogResult, encouragement: app.wakt.domain.model.Encouragement? = null) {
        val rankLine = if (result.rankedUp) {
            L10n.str(R.string.n_rank_up, L10n.str(R.string.rank_name, result.rankAfter.tier.displayName, result.rankAfter.division.label))
        } else ""
        val how = L10n.str(if (status == PrayerStatus.ON_TIME) R.string.n_how_on_time else R.string.n_how_prayed)
        val notification = NotificationCompat.Builder(context, CH_CONFIRM)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setContentTitle(L10n.str(R.string.n_logged_title, prayer.displayName, how))
            .setContentText(L10n.str(R.string.n_xp_line, result.xpDelta, rankLine))
            .apply {
                if (encouragement != null) setStyle(
                    NotificationCompat.BigTextStyle().bigText(L10n.str(R.string.n_xp_line, result.xpDelta, rankLine) + "\n" + L10n.str(R.string.quote_with_source, encouragement.text(), encouragement.source())),
                )
            }
            .setTimeoutAfter(if (encouragement != null) CONFIRM_TIMEOUT_MS * 2 else CONFIRM_TIMEOUT_MS)
            .setAutoCancel(true)
            .build()
        post(null, ID_CONFIRM, notification)
    }

    /**
     * Night watch: one notification that is replaced as the night deepens. Each phase is firmer
     * than the last; in the last third it offers Tahajjud (unless excused) or sleep.
     */
    fun showNight(phase: NightPhase, night: Night, now: Instant, excused: Boolean) {
        val fajr = format(night.fajr)
        val sleep = L10n.duration(night.sleepIfAt(now))
        val (title, text) = when (phase) {
            NightPhase.WIND_DOWN -> R.string.n_night_wind_title to L10n.str(R.string.n_night_wind_text, format(night.bedtime))
            NightPhase.BEDTIME -> R.string.n_night_bed_title to L10n.str(R.string.n_night_bed_text, sleep, fajr)
            NightPhase.LATE -> R.string.n_night_late_title to L10n.str(R.string.n_night_late_text, sleep, fajr)
            NightPhase.LAST_THIRD ->
                if (excused) R.string.n_night_late_title to L10n.str(R.string.n_night_late_text, sleep, fajr)
                else R.string.n_night_third_title to L10n.str(R.string.n_night_third_text, fajr)
            NightPhase.CALM -> return clearNight()
        }
        val sleepAction = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, NotificationActionReceiver::class.java).setAction(NotificationActionReceiver.ACTION_SLEEP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CH_NIGHT)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setColor(ContextCompat.getColor(context, R.color.wakt_night))
            .setContentTitle(L10n.str(title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setTimeoutAfter(Duration.between(now, night.fajr).toMillis().coerceAtLeast(1))
            .addAction(0, L10n.str(R.string.n_action_sleep), sleepAction)
            .build()
        post(null, ID_NIGHT, notification)
    }

    fun clearNight() = manager.cancel(ID_NIGHT)

    /**
     * Jumu'ah: one notification, replaced as Friday goes on. [attend] is false for someone praying
     * Dhuhr at home or excused; they get no ghusl, go-early or khutbah prompts.
     */
    fun showFriday(phase: FridayPhase, friday: Friday, attend: Boolean, jumuah: WaktWindow, ghuslDone: Boolean) {
        val (title, text) = when (phase) {
            FridayPhase.EVE -> R.string.n_fri_eve_title to L10n.str(R.string.n_fri_eve_text)
            FridayPhase.MORNING -> R.string.n_fri_morning_title to L10n.str(if (attend) R.string.n_fri_morning_text else R.string.n_fri_morning_text_home)
            FridayPhase.PREPARE -> R.string.n_fri_prepare_title to
                L10n.str(if (ghuslDone) R.string.n_fri_prepare_text_ghusl else R.string.n_fri_prepare_text, format(friday.khutbah))
            FridayPhase.KHUTBAH -> R.string.n_fri_khutbah_title to L10n.str(R.string.n_fri_khutbah_text)
            FridayPhase.AFTER -> R.string.n_fri_after_title to L10n.str(R.string.n_fri_after_text)
            FridayPhase.LAST_HOUR -> R.string.n_fri_last_title to L10n.str(R.string.n_fri_last_text, format(friday.maghrib))
            FridayPhase.CALM -> return clearFriday()
        }
        val builder = NotificationCompat.Builder(context, CH_FRIDAY)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setColor(ContextCompat.getColor(context, R.color.wakt_friday))
            .setContentTitle(L10n.str(title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setTimeoutAfter(Duration.between(Instant.now(), friday.maghrib).toMillis().coerceAtLeast(60_000))
        when (phase) {
            FridayPhase.EVE -> {
                builder.addAction(0, L10n.str(R.string.n_action_salawat), fridayLink(FridayLink.SALAWAT))
                builder.addAction(0, L10n.str(R.string.n_action_kahf), fridayLink(FridayLink.KAHF))
            }
            FridayPhase.MORNING -> {
                builder.addAction(0, L10n.str(R.string.n_action_kahf), fridayLink(FridayLink.KAHF))
                if (attend && !ghuslDone) builder.addAction(0, L10n.str(R.string.n_action_ghusl), fridayDone(FridaySunnah.GHUSL))
            }
            FridayPhase.PREPARE -> if (!ghuslDone) builder.addAction(0, L10n.str(R.string.n_action_ghusl), fridayDone(FridaySunnah.GHUSL))
            FridayPhase.AFTER -> builder.addAction(0, L10n.str(R.string.n_action_jumuah_prayed), actionIntent(jumuah, NotificationActionReceiver.ACTION_ON_TIME))
            FridayPhase.LAST_HOUR -> builder.addAction(0, L10n.str(R.string.n_action_duas), fridayLink(FridayLink.DUAS))
            else -> Unit
        }
        post(null, ID_FRIDAY, builder.build())
    }

    fun clearFriday() = manager.cancel(ID_FRIDAY)

    /** One of today's hadiths, whole; a tap opens it with its explanation. */
    fun showHadith(hadith: app.wakt.data.hadith.Hadith, version: String) {
        val source = L10n.str(R.string.hadith_source, app.wakt.ui.dhikr.localizeDigits(version, L10n.locale.language))
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_HADITH).putExtra(MainActivity.EXTRA_HADITH, hadith.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CH_HADITH)
            .setSmallIcon(R.drawable.ic_stat_wakt)
            .setContentTitle(L10n.str(R.string.hadith_card_title))
            .setContentText(hadith.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("${hadith.text}\n\n${hadith.takhrij} ${hadith.grade}\n$source"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        post(null, ID_HADITH, notification)
    }

    private fun fridayLink(link: FridayLink): PendingIntent = PendingIntent.getActivity(
        context, 100 + link.ordinal,
        Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_FRIDAY)
            .putExtra(MainActivity.EXTRA_FRIDAY_LINK, link.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun fridayDone(sunnah: FridaySunnah): PendingIntent = PendingIntent.getBroadcast(
        context, 200 + sunnah.ordinal,
        Intent(context, NotificationActionReceiver::class.java)
            .setAction(NotificationActionReceiver.ACTION_FRIDAY_DONE)
            .putExtra(NotificationActionReceiver.EXTRA_SUNNAH, sunnah.name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Clears every notification belonging to [window]. */
    fun clear(window: WaktWindow) = clear(window.key)

    fun clear(key: String) {
        manager.cancel(key, ID_START)
        manager.cancel(key, ID_NUDGE)
        manager.cancel(key, ID_ONGOING)
        manager.cancel(key, ID_SQUAD)
    }

    fun cancelStart(window: WaktWindow) = manager.cancel(window.key, ID_START)

    /** Removes ongoing pills except the one for [keep], e.g. after the wakt rolls over. */
    fun clearOngoingExcept(keep: String?) {
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.id == ID_ONGOING && it.tag != keep }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    @Suppress("MissingPermission") // canPost() checks POST_NOTIFICATIONS
    private fun post(tag: String?, id: Int, notification: android.app.Notification) {
        if (canPost()) manager.notify(tag, id, notification)
    }

    private fun format(instant: Instant): String = L10n.time(instant)

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun actionIntent(window: WaktWindow, action: String): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("wakt://action/${window.key}"))
            .putWindow(window)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val CH_START = "wakt_start_v1"
        const val CH_NUDGE = "wakt_nudge_v1"
        const val CH_ONGOING = "wakt_ongoing_v1"
        const val CH_CONFIRM = "wakt_confirm_v1"
        const val CH_SQUAD = "wakt_squad_v1"
        const val CH_NIGHT = "wakt_night_v1"
        const val CH_FRIDAY = "wakt_friday_v1"
        const val CH_HADITH = "daily_hadith_v1"
        const val CH_DOWNLOAD = "quran_download_v1"
        private const val ID_START = 1
        private const val ID_NUDGE = 2
        private const val ID_ONGOING = 3
        private const val ID_CONFIRM = 4
        private const val ID_SQUAD = 5
        private const val ID_NIGHT = 6
        private const val ID_FRIDAY = 7
        private const val ID_HADITH = 8
        private const val CONFIRM_TIMEOUT_MS = 6_000L
    }
}

val Prayer.displayName: String
    get() = L10n.str(
        when (this) {
            Prayer.FAJR -> R.string.prayer_fajr
            Prayer.DHUHR -> R.string.prayer_dhuhr
            Prayer.ASR -> R.string.prayer_asr
            Prayer.MAGHRIB -> R.string.prayer_maghrib
            Prayer.ISHA -> R.string.prayer_isha
        },
    )

/** Mirrors the Jumu'ah setting for code that names a wakt without reading preferences. Set by WaktApp. */
object JumuahNaming {
    @Volatile var enabled: Boolean = true
}

/** Friday's Dhuhr, prayed as Jumu'ah. */
val WaktWindow.isJumuah: Boolean
    get() = JumuahNaming.enabled && prayer == Prayer.DHUHR && date.dayOfWeek == java.time.DayOfWeek.FRIDAY

/** The wakt's name; Friday's Dhuhr is called Jumu'ah. */
val WaktWindow.displayName: String
    get() = if (isJumuah) L10n.str(R.string.prayer_jumuah) else prayer.displayName
