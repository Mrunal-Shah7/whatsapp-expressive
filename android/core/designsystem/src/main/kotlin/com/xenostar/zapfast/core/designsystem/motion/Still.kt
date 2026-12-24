package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * For content on its way in or out (change 027). While [still], no touch reaches it, and a finger already on it loses
 * its tap: so it listens all the time, not only from the start of a move. While [silent], TalkBack does not find it: it
 * is leaving.
 *
 * A screen of a `NavDisplay` is on its way as long as its lifecycle is not RESUMED. Its transition does not tell: after
 * a back gesture let go early, or Back during a move, it never says that it has ended.
 */
@Composable
fun Modifier.zapStill(still: Boolean, silent: Boolean): Modifier {
    val deaf by rememberUpdatedState(still)
    val listening =
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (deaf) event.changes.forEach { it.consume() }
                }
            }
        }
    return this.then(if (silent) Modifier.clearAndSetSemantics {} else Modifier).then(listening)
}
