// The gesture and its events belong together; the file is named for the gesture.
@file:Suppress("MatchingDeclarationName")

package com.xenostar.zapfast.feature.conversation.voice

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** What a finger on the mic does (spec 029, "Recording"). */
sealed interface HoldEvent {
    data object Down : HoldEvent

    /** How far it is towards each target, 0 to 1. Only the larger counts, the other is 0. */
    data class Moved(val cancel: Float, val lock: Float) : HoldEvent

    /** It lifted before either. */
    data object Released : HoldEvent

    data object Cancelled : HoldEvent

    /** Slid up, or taken away by the system: the recording goes on without a finger. */
    data object Locked : HoldEvent
}

/** A third of the window's width, nearly, and 80 dp up (TRD §7.5). */
private const val CANCEL_SHARE = 0.3f
private val LockWay = 80.dp

/**
 * Hold to record. Measured in the window, so that nothing that moves the mic moves the limits; one finger, from down to
 * up. TalkBack's double tap starts a locked recording.
 */
@Composable
internal fun Modifier.holdToRecord(onEvent: (HoldEvent) -> Unit): Modifier {
    // The gesture outlives a composition: it reads the latest callback (change 005).
    val latest by rememberUpdatedState(onEvent)
    val window by rememberUpdatedState(LocalWindowInfo.current.containerSize.width)
    val away by rememberUpdatedState(if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1 else -1)
    var origin by remember { mutableStateOf(Offset.Zero) }
    return systemGestureExclusion()
        .onGloballyPositioned { origin = it.positionInWindow() }
        .pointerInput(Unit) {
            val lockWay = LockWay.toPx()
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                val from = origin + down.position
                latest(HoldEvent.Down)
                var over: HoldEvent? = null
                try {
                    over = follow(down, { latest(it) }) { at ->
                        val moved = origin + at - from
                        val cancel = (moved.x * away / (window * CANCEL_SHARE)).coerceIn(0f, 1f)
                        val lock = (-moved.y / lockWay).coerceIn(0f, 1f)
                        if (cancel >= lock) HoldEvent.Moved(cancel, 0f) else HoldEvent.Moved(0f, lock)
                    }
                } finally {
                    // The mic itself went, with the finger on it: nothing is sent by that.
                    latest(over ?: HoldEvent.Locked)
                }
            }
        }.semantics {
            onClick {
                latest(HoldEvent.Down)
                latest(HoldEvent.Locked)
                true
            }
        }
}

/** Until the hold is over, and how. */
@Suppress("ReturnCount") // One for each way it ends.
private suspend fun AwaitPointerEventScope.follow(
    down: PointerInputChange,
    onMoved: (HoldEvent.Moved) -> Unit,
    measure: (Offset) -> HoldEvent.Moved
): HoldEvent {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return HoldEvent.Locked
        // The system takes a touch away as an up that is used already.
        if (!change.pressed && change.isConsumed) return HoldEvent.Locked
        change.consume()
        if (!change.pressed) return HoldEvent.Released
        val moved = measure(change.position)
        onMoved(moved)
        if (moved.cancel >= 1f) return HoldEvent.Cancelled
        if (moved.lock >= 1f) return HoldEvent.Locked
    }
}
