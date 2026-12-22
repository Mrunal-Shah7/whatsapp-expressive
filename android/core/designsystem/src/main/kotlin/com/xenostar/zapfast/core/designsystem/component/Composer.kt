package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.expressive.ZapIconButton
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.MorphShape
import com.xenostar.zapfast.core.designsystem.shape.SendSquarePolygon
import com.xenostar.zapfast.core.designsystem.shape.polygon
import com.xenostar.zapfast.core.designsystem.shape.rememberMorphProgress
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
private val ActionSize = 56.dp
private val PreviewPictureSize = 56.dp
private val PreviewPictureRadius = 12.dp

internal const val COMPOSER_FIELD_TAG = "zap-composer-field"

/**
 * The floating composer (DESIGN §6, §8; item 10): a pill with the emoji button, the text field (up to six lines, then
 * it scrolls; spec 005, question 6), and attach and camera while there is no text; the caller's [action] (the mic↔send
 * button) beside it. Cards stack on top: the reply (or edit) card, then the link preview. [extras] false hides emoji,
 * attach and camera (change 018: not built yet). It sits above the keyboard or the navigation bar. [fieldModifier]
 * goes on the text field, for focus. Typing the first letter or deleting the last plays Segment tick, as the mic↔send
 * button turns; [ticks] false when it does not turn (editing).
 */
@Composable
fun ComposerPill(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onEmoji: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    modifier: Modifier = Modifier,
    replyCard: (@Composable () -> Unit)? = null,
    previewCard: (@Composable () -> Unit)? = null,
    extras: Boolean = true,
    enabled: Boolean = true,
    fieldModifier: Modifier = Modifier,
    ticks: Boolean = true,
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
        val outer = if (cards) ReplyCardRadius else PillRadius
        // One line round the pill and the cards on it (DESIGN §3.5).
        val outline = RoundedCornerShape(outer, outer, PillRadius, PillRadius)
        Column(Modifier.weight(1f).contrastOutline(outline)) {
            ComposerCards(replyCard, previewCard)
            val top = if (cards) SquaredRadius else PillRadius
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(top, top, PillRadius, PillRadius),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = PillElevation
            ) {
                PillRow(value, typed, onEmoji, onAttach, onCamera, extras, enabled, fieldModifier)
            }
        }
        action()
    }
}

/** The reply card on top (top corners 22), the preview under it (top corners 22 when alone), both 8 at the bottom. */
@Composable
private fun ComposerCards(replyCard: (@Composable () -> Unit)?, previewCard: (@Composable () -> Unit)?) {
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    if (replyCard != null) {
        Surface(Modifier.fillMaxWidth(), shape = cardShape(ReplyCardRadius), color = color) { replyCard() }
    }
    if (previewCard != null) {
        val top = if (replyCard != null) SquaredRadius else ReplyCardRadius
        Surface(Modifier.fillMaxWidth(), shape = cardShape(top), color = color) { previewCard() }
    }
}

private fun cardShape(top: Dp) = RoundedCornerShape(top, top, SquaredRadius, SquaredRadius)

@Suppress("LongParameterList")
@Composable
private fun PillRow(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onEmoji: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    extras: Boolean,
    enabled: Boolean,
    fieldModifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val inPill = Modifier.padding(vertical = 4.dp)
    Row(Modifier.heightIn(min = PillMinHeight).padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
        if (extras) {
            ZapIconButton(ZapIcons.Mood, stringResource(R.string.zap_emoji), onEmoji, inPill, enabled)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = if (extras) 0.dp else 16.dp, end = if (extras) 0.dp else 12.dp)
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
                            stringResource(R.string.zap_composer_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant
                        )
                    }
                    field()
                }
            }
        )
        if (extras && value.text.isEmpty()) {
            ZapIconButton(
                ZapIcons.AttachFile,
                stringResource(R.string.zap_attach),
                onAttach,
                inPill,
                enabled,
                iconModifier = Modifier.rotate(ATTACH_TILT)
            )
            ZapIconButton(ZapIcons.PhotoCamera, stringResource(R.string.zap_camera), onCamera, inPill, enabled)
        }
    }
}

/**
 * The content of the reply and edit cards (change 018): an icon, a title in the primary colour, one line of body and a
 * close button.
 */
@Composable
fun ComposerCard(icon: ZapIcon, title: String, body: String, closeLabel: String, onClose: () -> Unit) {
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
        ZapIconButton(ZapIcons.Close, closeLabel, onClose)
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

/**
 * The mic↔send button (DESIGN §6, §7; items 10 and 14): a Cookie4Sided mic while [hasText] is false, morphing to the
 * send button's rounded square when it is true ([ComposerPill] ticks when typing turns it). Send plays Confirm and
 * calls [onSend]; the mic's own gestures come from the caller in [micModifier]. [editing] shows the save check in the
 * send shape (change 018), taken only with text. With [micAvailable] false the mic takes nothing and reads as
 * unavailable. With text and [enabled] false, send takes nothing and is drawn faded.
 */
@Composable
fun MorphingActionButton(
    hasText: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    micModifier: Modifier = Modifier,
    enabled: Boolean = true,
    editing: Boolean = false,
    micAvailable: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberZapHaptics()
    val sendShape = hasText || editing
    val progress by rememberMorphProgress(sendShape)
    val morph = remember { Morph(HeroShape.Cookie4.polygon(), SendSquarePolygon) }
    val label =
        stringResource(
            when {
                editing -> R.string.zap_save_edit
                hasText -> R.string.zap_send
                else -> R.string.zap_record_voice
            }
        )
    val unavailable = stringResource(R.string.zap_unavailable)
    val takesClick = enabled && hasText
    val gestures =
        when {
            sendShape && takesClick ->
                Modifier.clickable(role = Role.Button) {
                    haptics(ZapHaptic.Confirm)
                    onSend()
                }

            sendShape -> Modifier.alpha(DISABLED_ALPHA).semantics { disabled() }

            !enabled -> Modifier.alpha(DISABLED_ALPHA).semantics { disabled() }

            !micAvailable ->
                Modifier.semantics {
                    stateDescription = unavailable
                    disabled()
                }

            else -> micModifier
        }
    Box(
        modifier
            .size(ActionSize)
            .semantics {
                contentDescription = label
                this[ZapMorphProgressKey] = progress
            }.clip(MorphShape(morph, progress))
            .background(colors.primary)
            .then(gestures),
        contentAlignment = Alignment.Center
    ) {
        val icon = if (editing) {
            ZapIcons.Check
        } else if (hasText) {
            ZapIcons.Send
        } else {
            ZapIcons.Mic
        }
        Crossfade(icon, animationSpec = zapEffects(ZapSpeed.Fast), label = "mic, send or save") { shown ->
            Icon(shown.painter(filled = true), contentDescription = null, tint = colors.onPrimary)
        }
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
