package app.wakt.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/**
 * The scopes an element needs to travel between two screens: the shared layout it lives in and
 * the animated content (a nav destination or an AnimatedContent pane) it belongs to.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
class SharedScopes(
    val transition: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
)

/** The user's own rank crest: the Today header pill and the rank card on Journey's Squads side. */
const val RANK_CREST_KEY = "rank-crest"

/** Provided by whichever shared layout is nearest: the nav host, the Quran pane, the duas pane. */
val LocalSharedScopes = compositionLocalOf<SharedScopes?> { null }

/**
 * Marks an element that morphs into its twin with the same [key] on the other side of a
 * transition (a surah's names into the reader header, a rank crest into the rank card).
 * A no-op where no shared layout is provided, so components stay usable anywhere.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedKey(key: String): Modifier {
    val scopes = LocalSharedScopes.current ?: return this
    return with(scopes.transition) {
        this@sharedKey.sharedBounds(
            rememberSharedContentState(key),
            animatedVisibilityScope = scopes.visibility,
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
        )
    }
}
