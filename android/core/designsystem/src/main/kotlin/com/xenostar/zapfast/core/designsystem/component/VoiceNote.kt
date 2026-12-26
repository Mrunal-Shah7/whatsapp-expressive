package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.expressive.ZapPlayPauseButton
import com.xenostar.zapfast.core.designsystem.expressive.ZapWavyCircularProgress
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.type.tabular

private val ButtonSize = 44.dp
private val PlayingRadius = 14.dp
private val GlyphSize = 24.dp
private val RingSize = 36.dp
private val RingGlyphSize = 16.dp
private val NoteWidth = 260.dp
private val DotSize = 6.dp
private val ChipRadius = 10.dp
private val LineHeight = 4.dp
private val LineTouch = 24.dp
private const val LINE_STEPS = 20
private const val REST_ALPHA = 0.38f

/** What a sound's button does now (spec 029, "The voice note bubble"). */
sealed interface VoiceButton {
    data object Play : VoiceButton

    data object Pause : VoiceButton

    data object Download : VoiceButton

    /** On its way: [fraction] null while it is not known; [turning] false while it only waits. */
    data class Busy(val fraction: Float?, val cancel: Boolean = true, val turning: Boolean = true) : VoiceButton

    /** Also for a file its phone no longer has: a tap asks for it again. */
    data object Retry : VoiceButton
}

/**
 * A voice note in its bubble (DESIGN §8): the button, 28 bars to seek on, the time with a dot while it is [unplayed],
 * the meta line, and the chat's speed. [progress] is read while drawing. The bubble says it to TalkBack.
 */
@Suppress("LongParameterList")
@Composable
fun VoiceNoteContent(
    levels: List<Float>,
    progress: () -> Float,
    button: VoiceButton,
    time: String,
    unplayed: Boolean,
    speed: String?,
    onButton: () -> Unit,
    onSeek: (Float) -> Unit,
    onSpeed: () -> Unit,
    meta: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier.widthIn(max = NoteWidth).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SoundButton(button, enabled, onButton)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            WaveformSeekBar(levels, progress, onSeek, time, enabled = enabled)
            Ends({ TimeAndDot(time, unplayed) }, meta)
        }
        if (speed != null) SpeedChip(speed, enabled, onSpeed)
    }
}

/** An audio file in its bubble: its [name], a line to seek on, the time and the size. */
@Suppress("LongParameterList")
@Composable
fun AudioContent(
    name: String,
    progress: () -> Float,
    button: VoiceButton,
    time: String,
    size: String?,
    onButton: () -> Unit,
    onSeek: (Float) -> Unit,
    meta: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier.widthIn(max = NoteWidth).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SoundButton(button, enabled, onButton)
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            SeekLine(progress, onSeek, time, enabled)
            Ends({ TimeAndDot(listOfNotNull(time, size).joinToString(" · "), unplayed = false) }, meta)
        }
    }
}

@Composable
private fun SoundButton(button: VoiceButton, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (button == VoiceButton.Play || button == VoiceButton.Pause) {
        val playing = button == VoiceButton.Pause
        ZapPlayPauseButton(
            playing,
            stringResource(if (playing) R.string.zap_pause else R.string.zap_play),
            onClick,
            size = ButtonSize,
            playingRadius = PlayingRadius,
            iconSize = GlyphSize,
            container = colors.primary,
            content = colors.onPrimary,
            enabled = enabled
        )
        return
    }
    val takesTap = enabled && (button as? VoiceButton.Busy)?.cancel != false
    Box(
        Modifier
            .size(ButtonSize)
            .clip(CircleShape)
            .background(colors.primary)
            .clickable(takesTap, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val icon = when (button) {
            VoiceButton.Download -> ZapIcons.Download
            VoiceButton.Retry -> ZapIcons.Autorenew
            else -> ZapIcons.Close
        }
        if (button is VoiceButton.Busy) {
            val fraction = button.fraction ?: if (button.turning) null else 0f
            ZapWavyCircularProgress(fraction, Modifier.size(RingSize), colors.onPrimary)
        }
        if (button !is VoiceButton.Busy || button.cancel) {
            val size = if (button is VoiceButton.Busy) RingGlyphSize else GlyphSize
            Icon(icon.painter(), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(size))
        }
    }
}

@Composable
private fun TimeAndDot(time: String, unplayed: Boolean) = Row(
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    // With the speed chip and large text there is little room: it is cut, never broken.
    Text(
        time,
        style = MaterialTheme.typography.bodySmall.tabular(),
        color = LocalMetaColor.current.takeIf { it != Color.Unspecified } ?: LocalContentColor.current,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    if (unplayed) Box(Modifier.size(DotSize).background(MaterialTheme.colorScheme.primary, CircleShape))
}

/** [start] and the meta line at the two ends of one row, or the meta line under it when they do not fit. */
@Composable
private fun Ends(start: @Composable () -> Unit, meta: @Composable () -> Unit) {
    val color = LocalMetaColor.current.takeIf { it != Color.Unspecified } ?: LocalContentColor.current
    Layout(
        contents = listOf(
            { Box { start() } },
            { CompositionLocalProvider(LocalContentColor provides color) { Box { meta() } } }
        )
    ) { (startPart, metaPart), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val line = metaPart.single().measure(loose)
        val first = startPart.single().measure(loose)
        val width = constraints.maxWidth
        val oneRow = first.width + EndsGap.roundToPx() + line.width <= width
        val height = if (oneRow) maxOf(first.height, line.height) else first.height + line.height
        layout(width, height) {
            first.placeRelative(0, if (oneRow) (height - first.height) / 2 else 0)
            line.placeRelative(width - line.width, height - line.height)
        }
    }
}

private val EndsGap = 6.dp

@Composable
private fun SpeedChip(speed: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        speed,
        // "1.5×" in every direction.
        style = MaterialTheme.typography.labelMedium.tabular().copy(textDirection = TextDirection.Ltr),
        color = LocalContentColor.current,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(ChipRadius))
            .background(colors.onSurface.copy(alpha = CHIP_ALPHA))
            .clickable(enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

private const val CHIP_ALPHA = 0.1f

/** An audio file's line: straight, 4 dp, with room for a finger. */
@Composable
private fun SeekLine(progress: () -> Float, onSeek: (Float) -> Unit, positionText: String, enabled: Boolean) {
    val played = MaterialTheme.colorScheme.primary
    val rest = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = REST_ALPHA)
    val scrub = rememberScrub()
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(LineTouch)
            .seekable(scrub, progress, onSeek, LINE_STEPS, positionText, enabled)
    ) {
        val at = scrub.floatValue.takeUnless { it.isNaN() } ?: progress()
        val tall = LineHeight.toPx()
        val top = Offset(0f, (size.height - tall) / 2)
        val round = CornerRadius(tall / 2)
        drawRoundRect(rest, top, Size(size.width, tall), round)
        if (at > 0f) drawRoundRect(played, top, Size(size.width * at.coerceAtMost(1f), tall), round)
    }
}
