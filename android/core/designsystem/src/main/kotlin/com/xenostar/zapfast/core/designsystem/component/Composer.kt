package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.theme.contrastOutline

private const val MAX_LINES = 6
private const val ATTACH_TILT = -45f

/** A disabled control, as Material draws one (change 016: the composer before sending exists). */
private const val DISABLED_ALPHA = 0.38f
private val PillMinHeight = 56.dp
private val PillRadius = 28.dp
private val SquaredRadius = 8.dp
private val ReplyCardRadius = 22.dp
private val PillElevation = 3.dp

private val PreviewPictureSize = 56.dp
private val PreviewPictureRadius = 12.dp

internal const val COMPOSER_FIELD_TAG = "zap-composer-field"

/**
 * The floating composer (DESIGN §6, §8; item 10): a pill with the emoji button, the text field (up to six lines, then
 * it scrolls; spec 005, question 6), attach, and the camera while there is no text; the caller's [action] (the
 * mic↔send button) beside it. Without its callback a button is left out. Attach stays beside a text, which can become
 * a caption (change 028); [attachSelected] while its sheet is open. [trailing] stands last in the pill. Cards grow out
 * of its top: the reply (or edit) card, then the link preview. It sits above the keyboard or the navigation bar.
 * [fieldModifier] goes on the text field, for focus. Typing the first letter or deleting the last plays Segment tick,
 * as the mic↔send button turns; [ticks] false when it does not turn (editing).
 */
@Composable
fun ComposerPill(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onEmoji: (() -> Unit)?,
    onAttach: (() -> Unit)?,
    onCamera: (() -> Unit)?,
    modifier: Modifier = Modifier,
    replyCard: (@Composable () -> Unit)? = null,
    previewCard: (@Composable () -> Unit)? = null,
    attachSelected: Boolean = false,
    hint: String = stringResource(R.string.zap_composer_hint),
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    fieldModifier: Modifier = Modifier,
    ticks: Boolean = true,
    cover: (@Composable () -> Unit)? = null,
    action: @Composable () -> Unit
) {
    val typed = tickOnTyping(value, ticks, onValueChange)
    Row(
        modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA).semantics { disabled() })
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(start = 8.dp, end = 8.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val cards = replyCard != null || previewCard != null
        // Everything the cards move ends without a bounce: the messages above move with it (change 025).
        val outer by animateDpAsState(if (cards) ReplyCardRadius else PillRadius, zapEffects(), label = "outline")
        // One line round the pill and the cards on it (DESIGN §3.5).
        val outline = RoundedCornerShape(outer, outer, PillRadius, PillRadius)
        Column(Modifier.weight(1f).contrastOutline(outline)) {
            ComposerCards(replyCard, previewCard)
            val top by animateDpAsState(if (cards) SquaredRadius else PillRadius, zapEffects(), label = "pill corners")
            Pill(RoundedCornerShape(top, top, PillRadius, PillRadius), cover) {
                PillRow(
                    value,
                    typed,
                    onEmoji,
                    onAttach,
                    onCamera.takeIf { value.text.isEmpty() },
                    attachSelected,
                    hint,
                    trailing,
                    enabled,
                    fieldModifier
                )
            }
        }
        action()
    }
}

/**
 * The pill, and what lies over it while the mic is held (change 029): the field stays under the [cover], so that the
 * keyboard stays, and takes neither touches nor TalkBack.
 */
@Composable
private fun Pill(shape: Shape, cover: (@Composable () -> Unit)?, content: @Composable () -> Unit) {
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    Box {
        Surface(
            Modifier.fillMaxWidth().then(if (cover != null) Modifier.clearAndSetSemantics {} else Modifier),
            shape = shape,
            color = color,
            shadowElevation = PillElevation,
            content = content
        )
        if (cover != null) Surface(Modifier.matchParentSize(), shape = shape, color = color, content = cover)
    }
}

/** The reply card on top (top corners 22), the preview under it (top corners 22 when alone), both 8 at the bottom. */
@Composable
private fun ComposerCards(replyCard: (@Composable () -> Unit)?, previewCard: (@Composable () -> Unit)?) {
    val top by animateDpAsState(
        if (replyCard != null) SquaredRadius else ReplyCardRadius,
        zapEffects(),
        label = "preview corners"
    )
    CardSlot(replyCard, cardShape(ReplyCardRadius))
    CardSlot(previewCard, cardShape(top))
}

/** What a card shows while it folds away. Outside the snapshot system: only the slot itself writes and reads it. */
private class LastCard(var content: (@Composable () -> Unit)?)

/** A card that grows out of the pill and folds back into it (change 025); one there from the start is simply there. */
@Composable
private fun CardSlot(card: (@Composable () -> Unit)?, shape: Shape) {
    val last = remember { LastCard(card) }
    if (card != null) last.content = card
    AnimatedVisibility(
        visible = card != null,
        enter = expandVertically(zapEffects(), expandFrom = Alignment.Top) + fadeIn(zapEffects()),
        exit = shrinkVertically(zapEffects(), shrinkTowards = Alignment.Top) + fadeOut(zapEffects())
    ) {
        Surface(
            Modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) { Box(Modifier.animateContentSize(zapEffects())) { last.content?.invoke() } }
    }
}

private fun cardShape(top: Dp) = RoundedCornerShape(top, top, SquaredRadius, SquaredRadius)

@Suppress("LongParameterList")
@Composable
private fun PillRow(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onEmoji: (() -> Unit)?,
    onAttach: (() -> Unit)?,
    onCamera: (() -> Unit)?,
    attachSelected: Boolean,
    hint: String,
    trailing: (@Composable () -> Unit)?,
    enabled: Boolean,
    fieldModifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val inPill = Modifier.padding(vertical = 4.dp)
    val buttons = onAttach != null || onCamera != null || trailing != null
    Row(Modifier.heightIn(min = PillMinHeight).padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
        if (onEmoji != null) {
            ZapIconButton(ZapIcons.Mood, stringResource(R.string.zap_emoji), onEmoji, inPill, enabled)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = if (onEmoji != null) 0.dp else 16.dp, end = if (buttons) 0.dp else 12.dp)
                    .padding(vertical = 16.dp)
                    .then(fieldModifier)
                    .testTag(COMPOSER_FIELD_TAG),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            minLines = 1,
            maxLines = MAX_LINES,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { field ->
                Box {
                    if (value.text.isEmpty()) {
                        Text(
                            hint,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant
                        )
                    }
                    field()
                }
            }
        )
        if (onAttach != null) {
            ZapIconButton(
                ZapIcons.AttachFile,
                stringResource(R.string.zap_attach),
                onAttach,
                inPill,
                enabled,
                tint = if (attachSelected) colors.onSecondaryContainer else LocalContentColor.current,
                container = if (attachSelected) colors.secondaryContainer else Color.Transparent,
                iconModifier = Modifier.rotate(ATTACH_TILT)
            )
        }
        if (onCamera != null) {
            ZapIconButton(ZapIcons.PhotoCamera, stringResource(R.string.zap_camera), onCamera, inPill, enabled)
        }
        trailing?.invoke()
    }
}

/**
 * The content of the reply and edit cards (change 018): an icon, a title in the primary colour, one line of body and a
 * close button, unless there is no [onClose].
 */
@Composable
fun ComposerCard(icon: ZapIcon, title: String, body: String, closeLabel: String?, onClose: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon.painter(), contentDescription = null, Modifier.size(24.dp), tint = colors.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = colors.primary, maxLines = 1)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClose != null) ZapIconButton(ZapIcons.Close, closeLabel, onClose)
    }
}

/**
 * The composer's link preview (change 018): "Loading preview…" while [loading], otherwise the card's picture, title,
 * description and domain; and a close button.
 */
@Composable
fun LinkPreviewCard(
    loading: Boolean,
    title: String?,
    description: String?,
    domain: String,
    picture: Painter?,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!loading && picture != null) {
            Image(
                picture,
                contentDescription = null,
                Modifier.size(PreviewPictureSize).clip(RoundedCornerShape(PreviewPictureRadius)),
                contentScale = ContentScale.Crop
            )
        }
        Column(Modifier.weight(1f).padding(start = if (loading || picture == null) 8.dp else 0.dp)) {
            if (loading) {
                Text(
                    stringResource(R.string.zap_loading_preview),
                    style = type.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            } else {
                if (title != null) {
                    Text(
                        title,
                        style = type.titleSmall,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (description != null) {
                    Text(
                        description,
                        style = type.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(domain, style = type.labelSmall, color = colors.primary, maxLines = 1)
            }
        }
        ZapIconButton(ZapIcons.Close, stringResource(R.string.zap_remove_preview), onClose)
    }
}

/** Whether the field was last blank, outside the snapshot system: it is only read in the field's callback. */
private class LastBlank(var blank: Boolean)

/**
 * [onValueChange] with a tick when the owner's own input takes the field between blank and not blank. The field calls
 * it only for that input, so a sent message, a restored draft or a text handed back is silent.
 */
@Composable
private fun tickOnTyping(
    value: TextFieldValue,
    ticks: Boolean,
    onValueChange: (TextFieldValue) -> Unit
): (TextFieldValue) -> Unit {
    val haptics = rememberZapHaptics()
    val last = remember { LastBlank(value.text.isBlank()) }
    SideEffect { last.blank = value.text.isBlank() }
    return { next ->
        val blank = next.text.isBlank()
        if (ticks && blank != last.blank) haptics(ZapHaptic.SegmentTick)
        last.blank = blank
        onValueChange(next)
    }
}
