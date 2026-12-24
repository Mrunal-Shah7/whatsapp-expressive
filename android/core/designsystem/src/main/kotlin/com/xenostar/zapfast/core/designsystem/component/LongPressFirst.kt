package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput

/**
 * A long press anywhere inside, whatever is under the finger (change 022): links, cards, pictures and pills take taps
 * of their own and would keep it. It listens before them, and once the press is long it takes the rest of the gesture,
 * so nothing under the finger is tapped as well. A finger that stops a moving list is the list's, however long it
 * rests.
 */
@Composable
fun Modifier.longPressFirst(enabled: Boolean = true, onLongPress: () -> Unit): Modifier {
    val latest by rememberUpdatedState(onLongPress)
    if (!enabled) return this
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.isConsumed) return@awaitEachGesture
            val ended =
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    awaitEnd(down)
                    true
                }
            // The time is up with the finger still there.
            if (ended == null) {
                latest()
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }
}

/** Until the finger lifts or moves away, or another joins it: then it is a tap, a swipe or a scroll. */
private suspend fun AwaitPointerEventScope.awaitEnd(down: PointerInputChange) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val finger = event.changes.singleOrNull()?.takeIf { it.id == down.id && it.pressed } ?: return
        if ((finger.position - down.position).getDistance() > viewConfiguration.touchSlop) return
    }
}
