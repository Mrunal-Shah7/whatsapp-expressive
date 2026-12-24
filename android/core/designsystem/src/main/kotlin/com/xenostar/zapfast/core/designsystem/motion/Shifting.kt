package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** Longer than any glide takes: the default speed's effects spring is at rest in about a fifth of a second. */
private const val GLIDE_MS = 400L

/** The keys last seen and how often they changed; only composition reads and writes it. */
private class SeenKeys(var keys: List<String>) {
    var changes = 0
}

/**
 * Whether a list's items have just come, gone or changed place, so that the others glide to their new place: from the
 * composition in which [keys] change until [GLIDE_MS] after the last change, also when a change restores the old order.
 * When only a size changes, items follow at once: gliding after it, one would slide over the next.
 */
@Composable
fun rememberShifting(keys: List<String>): Boolean {
    val seen = remember { SeenKeys(keys) }
    if (seen.keys != keys) {
        seen.keys = keys
        seen.changes++
    }
    val changes = seen.changes
    var settled by remember { mutableIntStateOf(0) }
    LaunchedEffect(changes) {
        delay(GLIDE_MS)
        settled = changes
    }
    return changes != settled
}
