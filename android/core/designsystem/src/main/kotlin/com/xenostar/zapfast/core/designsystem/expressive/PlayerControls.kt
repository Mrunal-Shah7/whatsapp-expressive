@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import kotlin.math.abs
import kotlin.math.roundToInt

private val PlaySize = 88.dp
private val PlayingRadius = 28.dp
private val ThumbSize = 16.dp

private val PlayIconSize = 40.dp

/** Dragging ticks at each twentieth of the video (spec 023, question 2). */
private const val SEEK_STEPS = 20

/**
 * The player's play and pause button (DESIGN §11 "Video player"): 88 dp in `primaryContainer`, a rounded square while
 * playing that springs to a circle when paused (at once under reduced motion). [label] is "Play" or "Pause". Voice
 * notes have it smaller and in `primary` (change 029).
 */
@Suppress("LongParameterList")
@Composable
fun ZapPlayPauseButton(
    playing: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = PlaySize,
    playingRadius: Dp = PlayingRadius,
    iconSize: Dp = PlayIconSize,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    enabled: Boolean = true
) {
    val radius by animateDpAsState(if (playing) playingRadius else size / 2, zapSpatial(), label = "play")
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(radius))
            .background(container)
            .clickable(enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { stateDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            (if (playing) ZapIcons.Pause else ZapIcons.PlayArrow).painter(filled = true),
            contentDescription = label,
            tint = content,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * The player's seek bar: the wavy linear indicator with a thumb. Tapping or dragging calls [onSeek] with the position;
 * [onSeekFinished] when the finger lifts. A drag plays Segment tick at each twentieth. A slider to accessibility
 * services, with [positionText] as its state.
 */
@Composable
fun ZapWavySeekBar(
    positionMs: Long,
    durationMs: Long,
    positionText: String,
    onSeek: (Long) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val latestSeek by rememberUpdatedState(onSeek)
    val latestFinished by rememberUpdatedState(onSeekFinished)
    val latestDuration by rememberUpdatedState(durationMs)
    var width by remember { mutableIntStateOf(0) }
    val thumbPx = with(LocalDensity.current) { ThumbSize.toPx() }
    var lastStep by remember { mutableIntStateOf(0) }
    fun stepAt(x: Float, size: Int) = (x / size * SEEK_STEPS).toInt().coerceIn(0, SEEK_STEPS - 1)
    fun seekTo(x: Float, size: Int) = latestSeek(((x / size).coerceIn(0f, 1f) * latestDuration).toLong())
    Box(
        modifier
            .fillMaxWidth()
            .height(ThumbSize * 2)
            .onSizeChanged { width = it.width }
            .pointerInput(Unit) {
                detectTapGestures {
                    seekTo(it.x, size.width)
                    latestFinished()
                }
            }.pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { lastStep = stepAt(it.x, size.width) },
                    onDragEnd = { latestFinished() }
                ) { change, _ ->
                    val step = stepAt(change.position.x, size.width)
                    repeat(abs(step - lastStep)) { haptics(ZapHaptic.SegmentTick) }
                    lastStep = step
                    seekTo(change.position.x, size.width)
                }
            }.semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                stateDescription = positionText
                setProgress { target ->
                    onSeek((target.coerceIn(0f, 1f) * durationMs).toLong())
                    onSeekFinished()
                    true
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        LinearWavyProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        Box(
            Modifier
                .offset { IntOffset(((width - thumbPx) * fraction).roundToInt(), 0) }
                .size(ThumbSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
