package app.wakt

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.launch
import app.wakt.core.designsystem.theme.WaktTheme
import app.wakt.data.preferences.UserPreferences
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.data.repository.SquadRepository
import app.wakt.data.repository.XpEvents
import app.wakt.ui.navigation.WaktNavigation
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : androidx.appcompat.app.AppCompatActivity() {
    @Inject lateinit var preferences: UserPreferencesRepository
    @Inject lateinit var xpEvents: XpEvents
    @Inject lateinit var squads: SquadRepository
    @Inject lateinit var nightWatch: app.wakt.data.repository.NightWatchRepository
    private var openSquadsRequest by mutableIntStateOf(0)
    private var openQuranRequest by mutableIntStateOf(0)
    private var hadithRequest by androidx.compose.runtime.mutableStateOf<app.wakt.ui.navigation.HadithRequest?>(null)
    private var fridayLinkRequest by androidx.compose.runtime.mutableStateOf<app.wakt.ui.navigation.FridayLinkRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleInvite(intent)
        handleOpenQuran(intent)
        handleFridayLink(intent)
        handleHadith(intent)
        setContent {
            // Wait for the stored theme before the first frame: composing once with defaults and
            // again with the real theme costs a full extra composition at cold start, and flashes.
            val settled by androidx.compose.runtime.produceState(false) { preferences.settleOnboarding(); value = true }
            val loaded by preferences.preferences.collectAsStateWithLifecycle<UserPreferences?>(null)
            if (!settled) return@setContent
            val prefs = loaded ?: return@setContent
            val dark = when (prefs.themeMode) {
                app.wakt.data.preferences.ThemeMode.SUN -> rememberSunIsDown(prefs)
                app.wakt.data.preferences.ThemeMode.LIGHT -> false
                app.wakt.data.preferences.ThemeMode.DARK -> true
                app.wakt.data.preferences.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            // Status and navigation bar icons follow the app's theme, not only the phone's.
            androidx.compose.runtime.LaunchedEffect(dark) {
                val style = if (dark) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            // The night tint changes the whole colour scheme, so every frame of its animation
            // recomposes the app. Opening the app starts at the right tint, the small steps as
            // the night deepens snap, and only a big jump (the night watch starting) fades.
            val nightAnim = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(-1f) }
            androidx.compose.runtime.LaunchedEffect(Unit) {
                nightWatch.intensity.collect { target ->
                    if (nightAnim.value < 0f || kotlin.math.abs(target - nightAnim.value) < 0.15f) nightAnim.snapTo(target)
                    else nightAnim.animateTo(target, androidx.compose.animation.core.tween(1_200))
                }
            }
            val night = nightAnim.value.coerceAtLeast(0f)
            WaktTheme(darkTheme = dark, dynamicColor = prefs.dynamicColor, nightIntensity = night) {
                Surface(Modifier.fillMaxSize()) {
                    // First run: setup, then the app (whose tour starts by itself if it was asked for).
                    androidx.compose.animation.AnimatedContent(
                        targetState = prefs.onboarded,
                        transitionSpec = {
                            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(450)) togetherWith
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(250))
                        },
                        label = "onboarding",
                    ) { onboarded ->
                        if (!onboarded) app.wakt.ui.onboarding.OnboardingScreen()
                        else WaktNavigation(
                            xpEvents, openSquadsRequest, openQuranRequest, fridayLinkRequest, hadithRequest,
                            autoTour = !prefs.tourSeen,
                            onTourSeen = { lifecycleScope.launch { preferences.setTourSeen(true) } },
                        )
                    }
                }
            }
        }
    }

    /** Whether it's between Maghrib and sunrise where the person is; checked a few times a minute. */
    @androidx.compose.runtime.Composable
    private fun rememberSunIsDown(prefs: UserPreferences): Boolean {
        fun check(): Boolean {
            val zone = java.time.ZoneId.systemDefault()
            val windows = prefs.location?.let {
                app.wakt.domain.prayer.PrayerTimeEngine.windowsAround(it, java.time.LocalDate.now(zone), prefs.calculationMethod, prefs.asrMadhab)
            }.orEmpty()
            return app.wakt.domain.sky.Sky.isNight(windows, java.time.Instant.now(), zone)
        }
        // Worked out before the first frame, so the app never opens in the wrong look.
        val state = androidx.compose.runtime.remember(prefs.location, prefs.calculationMethod, prefs.asrMadhab) { androidx.compose.runtime.mutableStateOf(check()) }
        androidx.compose.runtime.LaunchedEffect(state) { while (true) { state.value = check(); kotlinx.coroutines.delay(15_000) } }
        return state.value
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleInvite(intent)
        handleOpenQuran(intent)
        handleFridayLink(intent)
        handleHadith(intent)
    }

    /** Tapping the daily hadith opens it in the hadith section. */
    private fun handleHadith(intent: Intent?) {
        if (intent?.action != ACTION_OPEN_HADITH) return
        hadithRequest = app.wakt.ui.navigation.HadithRequest(intent.getIntExtra(EXTRA_HADITH, 0))
    }

    /** A Friday reminder's "Read Al-Kahf", "Salawat" or "Duas" button. */
    private fun handleFridayLink(intent: Intent?) {
        if (intent?.action != ACTION_OPEN_FRIDAY) return
        val link = app.wakt.reminders.FridayLink.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_FRIDAY_LINK) } ?: return
        fridayLinkRequest = app.wakt.ui.navigation.FridayLinkRequest(link)
    }

    /** Tapping the recitation notification lands on the Quran tab. */
    private fun handleOpenQuran(intent: Intent?) {
        if (intent?.action == app.wakt.playback.RecitationService.ACTION_OPEN_QURAN) openQuranRequest++
    }

    /** wakt://join/<code> from a shared invite. */
    private fun handleInvite(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "wakt" || uri.host != "join") return
        val code = uri.lastPathSegment ?: return
        squads.offerInvite(code)
        openSquadsRequest++
    }

    companion object {
        const val ACTION_OPEN_FRIDAY = "app.wakt.action.OPEN_FRIDAY"
        const val ACTION_OPEN_HADITH = "app.wakt.action.OPEN_HADITH"
        const val EXTRA_HADITH = "wakt.hadith"
        const val EXTRA_FRIDAY_LINK = "wakt.fridayLink"
    }
}
