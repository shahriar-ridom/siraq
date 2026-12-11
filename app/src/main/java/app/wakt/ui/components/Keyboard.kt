package app.wakt.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager

/**
 * Closes the keyboard when the user drags the list with a finger, like most Android apps.
 *
 * It watches the finger itself rather than scroll events: when the keyboard opens, the list
 * scrolls on its own to keep the focused field visible, and that scroll must not close it again.
 * Events are only observed (never consumed), so the list still scrolls normally.
 */
@Composable
fun Modifier.hideKeyboardOnDrag(): Modifier {
    val focus = LocalFocusManager.current
    return pointerInput(focus) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var closed = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!closed && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    focus.clearFocus()
                    closed = true
                }
                if (!change.pressed) break
            }
        }
    }
}
