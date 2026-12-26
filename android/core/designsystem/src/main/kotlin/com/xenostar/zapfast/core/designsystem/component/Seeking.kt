package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import kotlin.math.abs

/** Where a finger drags along a sound, 0 to 1; not a number while none does. */
@Composable
internal fun rememberScrub(): MutableFloatState = remember { mutableFloatStateOf(Float.NaN) }

/** A sound's line to seek on, in [steps] that tick (change 029). [onSeek] comes with a tap, or as the finger lifts. */
@Suppress("LongParameterList")
@Composable
internal fun Modifier.seekable(
    scrub: MutableFloatState,
    progress: () -> Float,
    onSeek: (Float) -> Unit,
    steps: Int,
    positionText: String,
    enabled: Boolean
): Modifier {
    // The gestures outlive a composition: they read the latest callbacks.
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val latestSeek by rememberUpdatedState(onSeek)
    val latestProgress by rememberUpdatedState(progress)
    if (!enabled) return this
    fun stepAt(fraction: Float) = (fraction * steps).toInt().coerceIn(0, steps - 1)
    return pointerInput(Unit) {
        detectTapGestures { latestSeek((it.x / size.width).coerceIn(0f, 1f)) }
    }.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragStart = { scrub.floatValue = (it.x / size.width).coerceIn(0f, 1f) },
            onDragEnd = {
                latestSeek(scrub.floatValue)
                scrub.floatValue = Float.NaN
            },
            onDragCancel = { scrub.floatValue = Float.NaN }
        ) { change, _ ->
            val to = (change.position.x / size.width).coerceIn(0f, 1f)
            repeat(abs(stepAt(to) - stepAt(scrub.floatValue))) { haptics(ZapHaptic.SegmentTick) }
            scrub.floatValue = to
        }
    }.semantics {
        progressBarRangeInfo = ProgressBarRangeInfo(latestProgress().coerceIn(0f, 1f), 0f..1f)
        stateDescription = positionText
        setProgress { target ->
            latestSeek(target.coerceIn(0f, 1f))
            true
        }
    }
}
