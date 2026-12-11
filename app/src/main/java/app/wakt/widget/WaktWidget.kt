package app.wakt.widget

import app.wakt.core.i18n.L10n
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.wakt.MainActivity
import app.wakt.R
import app.wakt.core.designsystem.theme.WaktDarkColors
import app.wakt.core.designsystem.theme.WaktLightColors
import app.wakt.core.designsystem.theme.waktExtendedColors
import app.wakt.data.local.entity.DailyLogEntity
import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.IbadahRepository
import app.wakt.domain.model.Prayer
import app.wakt.domain.model.PrayerStatus
import app.wakt.domain.prayer.PrayerTimeEngine
import app.wakt.domain.prayer.WaktWindow
import app.wakt.reminders.PrayerCheckIn
import app.wakt.reminders.displayName
import app.wakt.ui.components.arabicName
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun preferences(): UserPreferencesRepository
    fun repository(): IbadahRepository
    fun checkIn(): PrayerCheckIn
    fun clock(): Clock
}

private fun Context.widgetGraph() = EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** What the widget shows, gathered once per update. */
private data class WidgetModel(
    val active: WaktWindow?,
    val activeStatus: PrayerStatus,
    val next: WaktWindow?,
    val heatmap: Bitmap?,
    val hasLocation: Boolean,
    val dynamicColor: Boolean,
)

/**
 * Home-screen widget. Small: the current wakt, when it ends and one-tap check-in.
 * Wide: the same plus the last 14 weeks of the heatmap.
 */
class WaktWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, TALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = load(context)
        provideContent {
            // Same rule as the app: brand palette unless wallpaper colours are switched on.
            GlanceTheme(colors = if (model.dynamicColor) GlanceTheme.colors else BrandColors) { Content(model) }
        }
    }

    private suspend fun load(context: Context): WidgetModel {
        val graph = context.widgetGraph()
        val prefs = graph.preferences().current()
        val clock = graph.clock()
        val now = clock.instant()
        val today = LocalDate.now(clock)
        val windows = prefs.location?.let { PrayerTimeEngine.windowsAround(it, today, prefs.calculationMethod, prefs.asrMadhab) }.orEmpty()
        val active = PrayerTimeEngine.activeWindow(windows, now)
        val next = windows.filter { it.start.isAfter(now) }.minByOrNull { it.start }
        val status = active?.let { graph.repository().getDay(it.date)?.fard?.get(it.prayer) } ?: PrayerStatus.NONE
        val from = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).minusWeeks(WEEKS - 1L)
        val days = graph.repository().observeHeatmap(from, today).first()
        return WidgetModel(active, status, next, renderHeatmap(context, prefs, days, from, today), prefs.location != null, prefs.dynamicColor)
    }

    @Composable
    private fun Content(model: WidgetModel) {
        // Room for the heatmap once the widget is two cells tall (or wide); it scales to fit.
        val roomy = LocalSize.current.height >= TALL.height || LocalSize.current.width >= WIDE.width
        val colors = GlanceTheme.colors
        Column(
            GlanceModifier.fillMaxSize().background(colors.surface).cornerRadius(28.dp).padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            val active = model.active
            when {
                !model.hasLocation -> {
                    Text(L10n.str(R.string.w_set_location), style = TextStyle(color = colors.onSurface, fontSize = 14.sp))
                }
                active != null -> {
                    Title(active, colors)
                    Text(
                        L10n.str(if (model.activeStatus.isPrayed) R.string.w_logged_ends else R.string.w_ends_at, active.end.short()),
                        style = TextStyle(color = colors.onSurfaceVariant, fontSize = 13.sp),
                    )
                    Spacer(GlanceModifier.height(10.dp))
                    if (!model.activeStatus.isPrayed) {
                        Row(GlanceModifier.fillMaxWidth()) {
                            Pill(L10n.str(R.string.w_prayed), colors.secondaryContainer, colors.onSecondaryContainer, active, PrayerStatus.PRAYED, GlanceModifier.defaultWeight())
                            Spacer(GlanceModifier.width(8.dp))
                            Pill(L10n.str(R.string.w_on_time), colors.primary, colors.onPrimary, active, PrayerStatus.ON_TIME, GlanceModifier.defaultWeight())
                        }
                    } else model.next?.let { Text(L10n.str(R.string.w_next, it.displayName, it.start.short()), style = TextStyle(color = colors.onSurface, fontSize = 13.sp)) }
                }
                model.next != null -> {
                    Title(model.next, colors)
                    Text(L10n.str(R.string.w_begins_at, model.next.start.short()), style = TextStyle(color = colors.onSurfaceVariant, fontSize = 13.sp))
                }
                else -> Text(L10n.str(R.string.no_wakt_now), style = TextStyle(color = colors.onSurface, fontSize = 14.sp))
            }
            if (roomy && model.heatmap != null) {
                Spacer(GlanceModifier.height(10.dp))
                Image(ImageProvider(model.heatmap), contentDescription = L10n.str(R.string.cd_widget_heatmap, WEEKS), modifier = GlanceModifier.fillMaxWidth().defaultWeight())
            }
        }
    }

    @Composable
    private fun Title(window: WaktWindow, colors: androidx.glance.color.ColorProviders) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(
                ImageProvider(R.drawable.ic_stat_wakt), contentDescription = null,
                modifier = GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(colors.primary),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(window.displayName, style = TextStyle(color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight())
            Text(window.arabicName, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 16.sp))
        }
    }

    @Composable
    private fun Pill(
        label: String,
        bg: androidx.glance.unit.ColorProvider,
        fg: androidx.glance.unit.ColorProvider,
        window: WaktWindow,
        status: PrayerStatus,
        modifier: GlanceModifier,
    ) {
        Box(
            modifier.height(40.dp).background(bg).cornerRadius(20.dp)
                .clickable(actionRunCallback<CheckInAction>(actionParametersOf(KEY_DAY to window.date.toEpochDay(), KEY_PRAYER to window.prayer.name, KEY_STATUS to status.name))),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)) }
    }

    companion object {
        private val BrandColors = androidx.glance.material3.ColorProviders(light = WaktLightColors, dark = WaktDarkColors)
        const val WEEKS = 14
        val SMALL = DpSize(160.dp, 100.dp)
        val TALL = DpSize(160.dp, 150.dp)
        val WIDE = DpSize(250.dp, 160.dp)
        private fun Instant.short(): String = L10n.time(this)

        internal val KEY_DAY = ActionParameters.Key<Long>("day")
        internal val KEY_PRAYER = ActionParameters.Key<String>("prayer")
        internal val KEY_STATUS = ActionParameters.Key<String>("status")

        /** Redraw every placed widget; called after check-ins and wakt changes. */
        suspend fun refresh(context: Context) = runCatching { WaktWidget().updateAll(context) }

        /** 14×7 heatmap as a bitmap: Glance rows can't hold 98 children. */
        private fun renderHeatmap(context: Context, prefs: UserPreferences, days: List<DailyLogEntity>, from: LocalDate, today: LocalDate): Bitmap {
            val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val scheme: ColorScheme = when {
                prefs.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (night) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                night -> WaktDarkColors
                else -> WaktLightColors
            }
            val ramp = waktExtendedColors(scheme, night).heatmap.map { it.toArgb() }
            val levels = days.associate { it.date to it.contributionLevel }
            val density = context.resources.displayMetrics.density
            val cell = 9f * density
            val gap = 3f * density
            val bitmap = Bitmap.createBitmap(((cell + gap) * WEEKS - gap).toInt(), ((cell + gap) * 7 - gap).toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (week in 0 until WEEKS) for (dow in 0 until 7) {
                val date = from.plusDays(week * 7L + dow)
                if (date.isAfter(today)) continue
                paint.color = ramp[(levels[date] ?: 0).coerceIn(0, 4)]
                val x = week * (cell + gap)
                val y = dow * (cell + gap)
                canvas.drawRoundRect(RectF(x, y, x + cell, y + cell), 2f * density, 2f * density, paint)
            }
            return bitmap
        }
    }
}

class CheckInAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val day = parameters[WaktWidget.KEY_DAY] ?: return
        val prayer = parameters[WaktWidget.KEY_PRAYER]?.let { n -> Prayer.entries.firstOrNull { it.name == n } } ?: return
        val status = parameters[WaktWidget.KEY_STATUS]?.let { n -> PrayerStatus.entries.firstOrNull { it.name == n } } ?: return
        context.widgetGraph().checkIn().checkIn(LocalDate.ofEpochDay(day), prayer, status)
        WaktWidget.refresh(context)
    }
}

class WaktWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WaktWidget()
}
