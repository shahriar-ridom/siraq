package app.wakt.ui.read

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.wakt.R
import app.wakt.ui.components.TitleTabs
import app.wakt.ui.hadith.HadithSection
import app.wakt.ui.navigation.LocalImmersiveMode
import app.wakt.ui.quran.QuranScreen

/** Sections of [ReadScreen]. */
const val READ_QURAN = 0
const val READ_HADITH = 1

/**
 * The reading tab: the Quran and the hadiths side by side under one icon, so the bottom bar keeps
 * its four. The titles step aside while a surah or a hadith is open.
 */
@Composable
fun ReadScreen(section: Int, onSection: (Int) -> Unit, openSurah: Int?, onOpened: () -> Unit) {
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val reading = LocalImmersiveMode.current.value
    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = !reading) {
            TitleTabs(listOf(R.string.nav_quran, R.string.hadith_title), section, onSection, Modifier.padding(top = top + 8.dp))
        }
        Box(Modifier.weight(1f)) {
            if (section == READ_HADITH) HadithSection() else QuranScreen(openSurah = openSurah, onOpened = onOpened)
        }
    }
}
