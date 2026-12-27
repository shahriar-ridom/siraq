package app.wakt.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.wakt.R

/**
 * A placeholder shape that breathes between two surface tones while content loads. It keeps
 * the layout where the real content will land, so nothing jumps when it arrives.
 */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.small) {
    val scheme = MaterialTheme.colorScheme
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "skeletonPulse",
    )
    Box(modifier.background(lerp(scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, pulse), shape))
}

/** One surah row: number badge, two lines of text, the Arabic name. */
@Composable
fun SurahRowSkeleton(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        SkeletonBlock(Modifier.size(40.dp))
        Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBlock(Modifier.width(120.dp).height(18.dp))
            SkeletonBlock(Modifier.width(180.dp).height(14.dp))
        }
        SkeletonBlock(Modifier.width(64.dp).height(24.dp))
    }
}

/** A few ayat worth of lines, right-aligned like Arabic text. */
@Composable
fun AyahSkeleton(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SkeletonBlock(Modifier.fillMaxWidth().height(28.dp))
        SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(28.dp))
        SkeletonBlock(Modifier.fillMaxWidth(0.9f).height(14.dp).padding(top = 4.dp))
    }
}
