package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import kotlin.math.abs

/** DESIGN §8's voice-note waveform: 28 bars, 3 dp wide. */
internal const val WAVEFORM_BARS = 28
private const val REST_ALPHA = 0.38f
private val BarWidth = 3.dp
private val BarMinHeight = 3.dp
private val BarRange = 25.dp
private val RowHeight = 28.dp

/**
 * The level samples as 28 bars, each 0..1 (spec 005): the loudest sample of each of 28 equal parts when there are at
 * least 28, the nearest sample when there are fewer, and flat bars when there are none.
 */
internal fun resampleTo28(samples: List<Float>): List<Float> {
    if (samples.isEmpty()) return List(WAVEFORM_BARS) { 0f }
    val levels = samples.map { it.coerceIn(0f, 1f) }
    val n = levels.size
    return List(WAVEFORM_BARS) { i ->
        if (n >= WAVEFORM_BARS) {
            val from = i * n / WAVEFORM_BARS
            val to = maxOf((i + 1) * n / WAVEFORM_BARS, from + 1)
            levels.subList(from, to).max()
        } else {
            levels[i * n / WAVEFORM_BARS]
        }
    }
}

/**
 * The waveform seek bar (DESIGN §8; item 14): 28 bars, played part in `primary`, the rest in `onSurfaceVariant` at
 * 38 %.
 * Tapping or dragging seeks; each bar crossed while dragging plays Segment tick. A slider to accessibility services,
 * with the position text the caller gives.
 */
@Composable
fun WaveformSeekBar(
    samples: List<Float>,
    progress: Float,
    onSeek: (Float) -> Unit,
    positionText: String,
    modifier: Modifier = Modifier
) {
    val bars = remember(samples) { resampleTo28(samples) }
    // The gestures outlive a composition: they read the latest callbacks.
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val latestSeek by rememberUpdatedState(onSeek)
    val played = MaterialTheme.colorScheme.primary
    val rest = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = REST_ALPHA)
    var lastBar by remember { mutableIntStateOf(-1) }
    fun barAt(fraction: Float) = (fraction * WAVEFORM_BARS).toInt().coerceIn(0, WAVEFORM_BARS - 1)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(RowHeight)
            .pointerInput(Unit) {
                detectTapGestures { latestSeek((it.x / size.width).coerceIn(0f, 1f)) }
            }.pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { lastBar = barAt(it.x / size.width) }
                ) { change, _ ->
                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    val bar = barAt(fraction)
                    repeat(abs(bar - lastBar)) { haptics(ZapHaptic.SegmentTick) }
                    lastBar = bar
                    latestSeek(fraction)
                }
            }.semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
                stateDescription = positionText
                setProgress { target ->
                    onSeek(target.coerceIn(0f, 1f))
                    true
                }
            }
    ) {
        val barWidth = BarWidth.toPx()
        val gap = (size.width - WAVEFORM_BARS * barWidth) / (WAVEFORM_BARS - 1)
        bars.forEachIndexed { i, level ->
            val x = i * (barWidth + gap)
            val height = BarMinHeight.toPx() + level * BarRange.toPx()
            drawRoundRect(
                color = if (x + barWidth / 2 < progress * size.width) played else rest,
                topLeft = Offset(x, (size.height - height) / 2),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2)
            )
        }
    }
}
