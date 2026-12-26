package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.expressive.zapPressScale
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.rememberZapPulse
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline
import com.xenostar.zapfast.core.designsystem.type.tabular
import kotlin.math.roundToInt

private val PanelRadius = 32.dp
private val DotSize = 10.dp
private val WaveHeight = 56.dp
private val WaveBar = 4.dp
private val WaveGap = 3.dp
private val WaveLeast = 4.dp
private val ActionSize = 56.dp
private val SendSize = 64.dp
private val PairWidth = 72.dp
private val PairInner = 8.dp
private val PairOuter = 28.dp
private val PauseRadius = 18.dp
private val SlideFar = 72.dp
private val LockWidth = 48.dp
private val LockHeight = 72.dp
private const val PRESSED = 0.92f
private const val DISABLED = 0.38f

/** The recording heard back in its panel: [progress] is read while drawing. */
class PreviewLook(val playing: Boolean, val progress: () -> Float)

/** What the panel's buttons do. */
class RecordingActions(
    val onDiscard: () -> Unit = {},
    val onPreview: () -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onSend: () -> Unit = {}
)

/**
 * A locked recording, in the composer's place (DESIGN §11 "VoiceRec"): the [time], the [bars] of the voice, discard,
 * preview and pause, and send. While [recording] the preview is off; paused, the pause is a mic that goes on, unless it
 * is as long as may be.
 */
@Suppress("LongParameterList")
@Composable
fun RecordingPanel(
    time: String,
    bars: List<Float>,
    recording: Boolean,
    canResume: Boolean,
    preview: PreviewLook?,
    actions: RecordingActions,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(PanelRadius)
    Surface(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(start = 8.dp, end = 8.dp, bottom = 14.dp)
            .contrastOutline(shape),
        shape = shape,
        color = colors.surfaceContainerHigh
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RecordingDot(pulsing = recording)
                Spacer(Modifier.width(10.dp))
                Text(time, style = MaterialTheme.typography.titleLarge.tabular())
                Spacer(Modifier.weight(1f))
                HandsFree()
            }
            LiveWaveform(bars, live = recording, progress = preview?.progress)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PanelButton(
                    ZapIcons.Delete,
                    stringResource(R.string.zap_discard_recording),
                    actions.onDiscard,
                    CircleShape,
                    colors.errorContainer,
                    colors.onErrorContainer
                )
                PreviewAndPause(recording, canResume, preview?.playing == true, actions)
                PanelButton(
                    ZapIcons.Send,
                    stringResource(R.string.zap_send_voice),
                    actions.onSend,
                    CircleShape,
                    colors.primary,
                    colors.onPrimary,
                    width = SendSize,
                    height = SendSize
                )
            }
            Text(
                stringResource(R.string.zap_recording_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** The connected pair in the middle: listen, and pause or go on. */
@Composable
private fun PreviewAndPause(recording: Boolean, canResume: Boolean, playing: Boolean, actions: RecordingActions) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PanelButton(
            if (playing) ZapIcons.Pause else ZapIcons.PlayArrow,
            stringResource(if (playing) R.string.zap_pause_playback else R.string.zap_play_recording),
            actions.onPreview,
            RoundedCornerShape(
                topStart = PairOuter,
                bottomStart = PairOuter,
                topEnd = PairInner,
                bottomEnd = PairInner
            ),
            colors.secondaryContainer,
            colors.onSecondaryContainer,
            enabled = !recording,
            width = PairWidth
        )
        PanelButton(
            if (recording) ZapIcons.Pause else ZapIcons.Mic,
            stringResource(if (recording) R.string.zap_pause_recording else R.string.zap_continue_recording),
            if (recording) actions.onPause else actions.onResume,
            RoundedCornerShape(PauseRadius),
            colors.primaryContainer,
            colors.onPrimaryContainer,
            enabled = recording || canResume,
            width = PairWidth
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PanelButton(
    icon: ZapIcon,
    label: String,
    onClick: () -> Unit,
    shape: Shape,
    container: Color,
    content: Color,
    enabled: Boolean = true,
    width: Dp = ActionSize,
    height: Dp = ActionSize
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .alpha(if (enabled) 1f else DISABLED)
            .size(width, height)
            .zapPressScale(source, PRESSED)
            .clip(shape)
            .background(container)
            .clickable(source, LocalIndication.current, enabled, role = Role.Button) {
                onClick()
            },
        contentAlignment = Alignment.Center
    ) { Icon(icon.painter(filled = true), label, tint = content) }
}

@Composable
private fun HandsFree() {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(CircleShape)
            .background(colors.secondaryContainer)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(ZapIcons.Lock.painter(filled = true), null, Modifier.size(18.dp), colors.onSecondaryContainer)
        Text(
            stringResource(R.string.zap_hands_free),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSecondaryContainer
        )
    }
}

/** The red dot of a running recording; still while it is paused, and under reduced motion. */
@Composable
private fun RecordingDot(pulsing: Boolean) {
    val pulse = rememberZapPulse(pulsing)
    val color = MaterialTheme.colorScheme.error
    Canvas(Modifier.size(DotSize)) { drawCircle(color, alpha = pulse.value) }
}

/** The voice as bars, the newest at the end; paused, all of it, with what was heard back of it in full colour. */
@Composable
private fun LiveWaveform(bars: List<Float>, live: Boolean, progress: (() -> Float)?) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(WaveHeight)) {
        val bar = WaveBar.toPx()
        val step = if (live) bar + WaveGap.toPx() else size.width / bars.size.coerceAtLeast(1)
        val room = (size.width / step).toInt()
        val shown = if (live) bars.takeLast(room) else bars
        val heard = progress?.invoke()
        shown.forEachIndexed { index, level ->
            val x = index * step
            val tall = WaveLeast.toPx() + level.coerceIn(0f, 1f) * (size.height - WaveLeast.toPx())
            val waiting = heard != null && x / size.width >= heard
            drawRoundRect(
                color,
                Offset(x, (size.height - tall) / 2),
                Size(minOf(bar, step * BAR_SHARE), tall),
                CornerRadius(bar / 2),
                alpha = if (waiting) DISABLED else 1f
            )
        }
    }
}

private const val BAR_SHARE = 0.7f

/**
 * What lies over the message box while the mic is held: the dot, the [time], and the way to cancel, which moves with
 * the finger and fades. [cancel] is 0 to 1, read while drawing.
 */
@Composable
fun HoldStrip(time: String, cancel: () -> Float, modifier: Modifier = Modifier) = Row(
    modifier.padding(horizontal = 20.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    RecordingDot(pulsing = true)
    Spacer(Modifier.width(10.dp))
    Text(time, style = MaterialTheme.typography.titleMedium.tabular())
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.zap_slide_to_cancel),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier
                .offset { IntOffset((-cancel() * SlideFar.toPx()).roundToInt(), 0) }
                .graphicsLayer { alpha = 1f - cancel() }
        )
    }
}

/** The lock above the held mic, coming to meet the finger as it slides up; [lock] is 0 to 1. */
@Composable
fun HoldLock(lock: () -> Float, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(LockWidth / 2)
    Surface(
        modifier
            .size(LockWidth, LockHeight)
            .graphicsLayer { translationY = -lock() * LockHeight.toPx() / 2 }
            .contrastOutline(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(ZapIcons.Lock.painter(filled = true), null, Modifier.size(20.dp), LocalContentColor.current)
            Icon(ZapIcons.KeyboardArrowUp.painter(), null, Modifier.size(20.dp), LocalContentColor.current)
        }
    }
}
