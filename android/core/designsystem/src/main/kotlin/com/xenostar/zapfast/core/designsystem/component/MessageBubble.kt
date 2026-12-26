package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.expressive.DIMMED_ALPHA
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.shape.BubblePosition
import com.xenostar.zapfast.core.designsystem.shape.bubbleShape
import com.xenostar.zapfast.core.designsystem.theme.OnBlackColors
import com.xenostar.zapfast.core.designsystem.theme.OwnBubbleColors
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline
import com.xenostar.zapfast.core.designsystem.type.ZapType
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MAX_WIDTH = 0.78f
private const val MAX_WIDTH_MEDIA = 0.85f

/** The time line's share of the text colour (DESIGN §6): the least that keeps WCAG AA in own bubbles. */
internal const val META_ALPHA = 0.85f

/** The ticks of an own message that is not read yet: faint beside the read ones, at 3 to 1 or more (DESIGN §6). */
internal const val TICK_ALPHA = 0.65f

/** An own bubble's text colour, for its ticks; unspecified elsewhere. */
private val LocalOwnText = compositionLocalOf { Color.Unspecified }

/** The bubble follows the finger at this share of its travel (plan 005), up to [MaxTravel]. */
private const val RESISTANCE = 0.6f
private val MaxTravel = 96.dp

/** Finger travel that arms the reply and plays Threshold (DESIGN §7; owner, 2026-12-02: measured on the finger). */
internal val ReplyThreshold = 64.dp
private val ReactionOverlap = 6.dp
private val TickSize = 15.dp
private val StarSize = 12.dp
private val SelectedLine = 2.dp

/** How long a message that was gone to stays pointed out (specs 022 and 033). */
const val HIGHLIGHT_MS = 1_500

internal const val BUBBLE_TAG = "zap-bubble"

/**
 * A message's delivery state as the meta line shows it (DESIGN §6: `done`, `done_all`; change 016: `schedule` while
 * pending, `error` in `error` when it failed). In an own bubble the read ones take the text's full colour and the
 * others are faint (change 024: `primary` is too close to the text there); over a photo the read ones are `primary`.
 */
enum class MessageTicks { None, Pending, Sent, Delivered, Read, Failed }

/**
 * The meta line: a star when [starred] (change 022), the time and, for own messages, the ticks (DESIGN §6). The text
 * is the caller's; a failed message adds "Not sent" (change 018).
 */
@Composable
fun BubbleMeta(
    time: String,
    modifier: Modifier = Modifier,
    ticks: MessageTicks = MessageTicks.None,
    starred: Boolean = false
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ticks == MessageTicks.Failed) {
            Text(
                stringResource(R.string.zap_not_sent),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (starred) Icon(ZapIcons.Star.painter(filled = true), contentDescription = null, Modifier.size(StarSize))
        Text(time, style = MaterialTheme.typography.labelSmall)
        val icon =
            when (ticks) {
                MessageTicks.None -> null
                MessageTicks.Pending -> ZapIcons.Schedule
                MessageTicks.Sent -> ZapIcons.Done
                MessageTicks.Delivered, MessageTicks.Read -> ZapIcons.DoneAll
                MessageTicks.Failed -> ZapIcons.Error
            }
        if (icon != null) {
            val text = LocalOwnText.current
            Icon(
                icon.painter(),
                contentDescription = null,
                modifier = Modifier.size(TickSize),
                tint =
                    when (ticks) {
                        MessageTicks.Read -> text.takeOrElse { MaterialTheme.colorScheme.primary }
                        MessageTicks.Failed -> MaterialTheme.colorScheme.error
                        else -> if (text.isSpecified) text.copy(alpha = TICK_ALPHA) else LocalContentColor.current
                    }
            )
        }
    }
}

/**
 * A message bubble (DESIGN §5.2, §6, §8): the shape by [position], the colours and side by direction, and slots for the
 * sender, a quote, the content, the meta line and reactions. Long press and swipe to reply call the caller; the swipe
 * is also a "Reply" accessibility action (PRD §10.8). The caller builds the spoken summary of the message. With
 * [replyable] false (change 018: a deleted, pending or failed message, or a chat that cannot be written to) there is
 * no swipe and no Reply action. [onClick] is a tap, read as [onClickLabel] (change 018: try a failed
 * message again). [interactive] false turns both off.
 *
 * [mediaContent] (change 019) draws a photo, video or GIF first, inset and with its own corners (DESIGN §8 "Media
 * bubble"); [content] is then the caption. With [metaOnMedia] the meta line sits on a scrim at the media's bottom
 * end and [content] is not drawn (a media message with no caption).
 *
 * [selectable] (change 022) is the long press alone, wherever it lands in the bubble or its reactions; [selected]
 * draws a line round the bubble, [dimmed] fades it while a delete waits, and [highlighted] points it out once.
 */
// One composable keeps the swipe's state beside the bubble it moves; splitting it would only pass that state around.
@Suppress("CyclomaticComplexMethod")
@Composable
fun MessageBubble(
    outgoing: Boolean,
    position: BubblePosition,
    modifier: Modifier = Modifier,
    media: Boolean = false,
    onLongPress: () -> Unit = {},
    onReply: () -> Unit = {},
    sender: (@Composable () -> Unit)? = null,
    quote: (@Composable () -> Unit)? = null,
    meta: @Composable () -> Unit = {},
    reactions: (@Composable () -> Unit)? = null,
    interactive: Boolean = true,
    replyable: Boolean = true,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    mediaContent: (@Composable () -> Unit)? = null,
    metaOnMedia: Boolean = false,
    selectable: Boolean = replyable,
    selected: Boolean = false,
    dimmed: Boolean = false,
    highlighted: Boolean = false,
    metaInContent: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val highlight = if (highlighted) rememberHighlight() else null
    // Taken here, not in the bubble: the line has to stand out from the chat's background.
    val shape = bubbleShape(position, outgoing, highlight?.pulse?.value ?: 0f)
    val outline =
        if (selected) Modifier.border(SelectedLine, colors.primary, shape) else Modifier.contrastOutline(shape)
    val metaAlpha = if (outgoing && ZapTheme.state.raisedContrast) 1f else META_ALPHA
    // The gestures outlive a composition (a list reuses the bubble): they read the latest callbacks.
    val haptics by rememberUpdatedState(rememberZapHaptics())
    val latestReply by rememberUpdatedState(onReply)
    val latestLongPress by rememberUpdatedState(onLongPress)
    val latestClick by rememberUpdatedState(onClick)
    val replies = interactive && replyable
    val taps = interactive && onClick != null
    val selects = interactive && selectable
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val gestureInsets = WindowInsets.systemGestures
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val scope = rememberCoroutineScope()
    val back = zapSpatial<Float>()
    val replyLabel = stringResource(R.string.zap_reply)
    val thresholdPx = with(density) { ReplyThreshold.toPx() }
    val maxOffsetPx = with(density) { MaxTravel.toPx() }
    var travel by remember { mutableFloatStateOf(0f) }
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val springBack = remember { arrayOfNulls<Job>(1) }
    // The end side is right in left-to-right layouts and left in right-to-left ones.
    val endward = if (direction == LayoutDirection.Ltr) 1f else -1f

    val presses =
        Modifier.pointerInput(Unit) {
            detectTapGestures(onTap = { latestClick?.invoke() })
        }.semantics {
            onClick(onClickLabel) {
                latestClick?.invoke()
                true
            }
        }
    val longPresses =
        Modifier.longPressFirst {
            haptics(ZapHaptic.LongPress)
            latestLongPress()
        }.semantics {
            onLongClick {
                latestLongPress()
                true
            }
        }
    // Not drawn for a bubble that cannot be replied to (changes 016, 018): no swipe, long press or Reply action.
    val swipe =
        Modifier.pointerInput(direction) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val x = coordinates[0]?.localToWindow(down.position)?.x ?: down.position.x
                val left = gestureInsets.getLeft(density, direction)
                val right = windowWidth - gestureInsets.getRight(density, direction)
                // The system back gesture owns the screen's edges.
                if (x < left || x > right) return@awaitEachGesture
                springBack[0]?.cancel()
                travel = 0f
                var armed = false
                fun follow(dx: Float) {
                    travel = (travel + dx * endward).coerceAtLeast(0f)
                    if (!armed && travel >= thresholdPx) {
                        armed = true
                        haptics(ZapHaptic.Threshold)
                    }
                }
                val drag =
                    awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                        change.consume()
                        follow(over)
                    } ?: return@awaitEachGesture
                // False when the gesture was cancelled: then it does not reply.
                val completed =
                    horizontalDrag(drag.id) { change ->
                        follow(change.positionChange().x)
                        change.consume()
                    }
                if (completed && travel >= thresholdPx) latestReply()
                springBack[0] =
                    scope.launch { animate(travel, 0f, animationSpec = back) { v, _ -> travel = v } }
            }
        }.semantics {
            customActions = listOf(
                CustomAccessibilityAction(replyLabel) {
                    onReply()
                    true
                }
            )
        }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val maxBubble = maxWidth * if (media) MAX_WIDTH_MEDIA else MAX_WIDTH
        Box(Modifier.fillMaxWidth(), contentAlignment = if (outgoing) Alignment.CenterEnd else Alignment.CenterStart) {
            Icon(
                ZapIcons.Reply.painter(),
                contentDescription = null,
                modifier =
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp)
                        .graphicsLayer {
                            val p = (travel / thresholdPx).coerceIn(0f, 1f)
                            scaleX = p
                            scaleY = p
                            alpha = p
                        },
                tint = colors.onSurfaceVariant
            )
            Column(
                Modifier
                    .offset { IntOffset(min(RESISTANCE * travel, maxOffsetPx).roundToInt(), 0) }
                    .widthIn(max = maxBubble)
                    .then(if (dimmed) Modifier.alpha(DIMMED_ALPHA) else Modifier)
                    .then(if (selects) longPresses else Modifier),
                horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start
            ) {
                BubbleColors(outgoing) { container, onContainer ->
                    Column(
                        Modifier
                            .testTag(BUBBLE_TAG)
                            .onGloballyPositioned { coordinates[0] = it }
                            .then(outline)
                            .clip(shape)
                            .background(container)
                            .then(highlight?.glow(colors.tertiaryContainer) ?: Modifier)
                            .then(if (taps) presses else Modifier)
                            .then(if (replies) swipe else Modifier)
                            .then(
                                if (mediaContent == null) {
                                    Modifier.padding(start = 12.dp, end = 12.dp, top = 7.dp, bottom = 6.dp)
                                } else {
                                    Modifier.padding(MediaInset)
                                }
                            )
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides onContainer,
                            LocalOwnText provides if (outgoing) onContainer else Color.Unspecified,
                            LocalTextStyle provides ZapType.message
                        ) {
                            if (mediaContent == null) {
                                sender?.invoke()
                                quote?.invoke()
                                val metaColor = onContainer.copy(alpha = metaAlpha)
                                if (metaInContent) {
                                    CompositionLocalProvider(LocalMetaColor provides metaColor, content = content)
                                } else {
                                    ContentAndMeta(content, meta, metaColor)
                                }
                            } else {
                                val metaColor = onContainer.copy(alpha = metaAlpha)
                                MediaParts(sender, quote, mediaContent, metaOnMedia, content, meta, metaColor)
                            }
                        }
                    }
                }
                ReactionRoom(reactions)
            }
        }
    }
}

/** A message pointed out once: a glow that fades, and corners that round and come back. */
private class Highlight {
    val strength = Animatable(1f)
    val pulse = Animatable(0f)

    fun glow(color: Color): Modifier = Modifier.drawBehind { drawRect(color, alpha = strength.value.coerceIn(0f, 1f)) }
}

/** Under reduced motion the glow stays for its time and then goes at once, and the corners stay as they are. */
@Composable
private fun rememberHighlight(): Highlight {
    val highlight = remember { Highlight() }
    val reduce = ZapTheme.state.reduceMotion
    val spring = zapSpatial<Float>(ZapSpeed.Fast)
    LaunchedEffect(highlight) {
        if (reduce) {
            delay(HIGHLIGHT_MS.toLong())
            highlight.strength.snapTo(0f)
            return@LaunchedEffect
        }
        launch {
            highlight.pulse.animateTo(1f, spring)
            highlight.pulse.animateTo(0f, spring)
        }
        highlight.strength.animateTo(0f, tween(HIGHLIGHT_MS))
    }
    return highlight
}

/** The bubble's background and text colour; an own bubble and all in it keep the standard scheme (DESIGN §3.5). */
@Composable
private fun BubbleColors(outgoing: Boolean, bubble: @Composable (container: Color, onContainer: Color) -> Unit) {
    if (outgoing) {
        OwnBubbleColors {
            bubble(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        }
    } else {
        bubble(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
    }
}

private val MetaGap = 8.dp
private val MediaInset = 4.dp
private val MediaCorner = RoundedCornerShape(14.dp)

/** The meta line's colour, for a content that has the line in itself: a voice note's (change 029). */
internal val LocalMetaColor = compositionLocalOf { Color.Unspecified }

/** A media bubble's parts (change 019): sender and quote, the media, then the caption with the meta line. */
@Composable
private fun MediaParts(
    sender: (@Composable () -> Unit)?,
    quote: (@Composable () -> Unit)?,
    media: @Composable () -> Unit,
    metaOnMedia: Boolean,
    caption: @Composable () -> Unit,
    meta: @Composable () -> Unit,
    metaColor: Color
) {
    if (sender != null || quote != null) {
        Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 3.dp, bottom = 4.dp)) {
            sender?.invoke()
            quote?.invoke()
        }
    }
    Box(Modifier.clip(MediaCorner)) {
        media()
        if (metaOnMedia) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(MediaScrim)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                OnBlackColors {
                    CompositionLocalProvider(
                        LocalContentColor provides Color.White,
                        LocalOwnText provides Color.Unspecified,
                        content = meta
                    )
                }
            }
        }
    }
    if (!metaOnMedia) {
        Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 5.dp, bottom = 2.dp)) {
            ContentAndMeta(caption, meta, metaColor)
        }
    }
}

/**
 * The content with the meta line at its end: beside it when both fit on one row (a short message, as in DESIGN's
 * Conv and board), otherwise under it, aligned to the end.
 */
@Composable
private fun ContentAndMeta(content: @Composable () -> Unit, meta: @Composable () -> Unit, metaColor: Color) {
    Layout(
        contents =
            listOf(
                { Box { content() } },
                { CompositionLocalProvider(LocalContentColor provides metaColor) { Box { meta() } } }
            )
    ) { (contentPart, metaPart), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val body = contentPart.single().measure(loose)
        val line = metaPart.single().measure(loose)
        val gap = MetaGap.roundToPx()
        val inline = body.width + gap + line.width <= constraints.maxWidth
        val width = if (inline) body.width + gap + line.width else maxOf(body.width, line.width)
        val height = if (inline) maxOf(body.height, line.height) else body.height + line.height
        layout(width, height) {
            body.place(0, 0)
            line.place(width - line.width, height - line.height)
        }
    }
}

/** What a bubble knows of its pill's room; only its own layout writes it. */
private class PillRoom(val thereFromTheStart: Boolean) {
    var used = thereFromTheStart
    var height = 0
}

/**
 * The pill under the bubble. The first reaction makes its room smoothly and the last one gives it back, so the messages
 * above glide (change 025). A bubble that never had one costs nothing more.
 */
@Composable
private fun ReactionRoom(reactions: (@Composable () -> Unit)?) {
    val room = remember { PillRoom(thereFromTheStart = reactions != null) }
    if (reactions != null) room.used = true
    if (!room.used) return
    val share = remember { Animatable(if (room.thereFromTheStart) 1f else 0f) }
    val spec = zapEffects<Float>()
    LaunchedEffect(reactions != null) { share.animateTo(if (reactions != null) 1f else 0f, spec) }
    Layout(
        content = {
            if (reactions != null) {
                Box(Modifier.offset(y = -ReactionOverlap).padding(horizontal = 8.dp)) { reactions() }
            }
        }
    ) { measurables, constraints ->
        val pill = measurables.firstOrNull()?.measure(constraints)
        if (pill != null) room.height = pill.height
        layout(pill?.width ?: 0, (room.height * share.value).roundToInt()) { pill?.place(0, 0) }
    }
}
