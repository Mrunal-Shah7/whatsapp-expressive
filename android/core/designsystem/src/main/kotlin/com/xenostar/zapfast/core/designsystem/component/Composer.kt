package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.Crossfade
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.shape.HeroShape
import com.xenostar.zapfast.core.designsystem.shape.MorphShape
import com.xenostar.zapfast.core.designsystem.shape.SendSquarePolygon
import com.xenostar.zapfast.core.designsystem.shape.polygon
import com.xenostar.zapfast.core.designsystem.shape.rememberMorphProgress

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

internal const val COMPOSER_FIELD_TAG = "zap-composer-field"

/**
 * The floating composer (DESIGN §6, §8; item 10): a pill with the emoji button, the text field (up to six lines, then
 * it
 * scrolls; spec 005, question 6), and attach and camera while there is no text; the caller's [action] (the mic↔send
 * button) beside it; an optional reply card on top. It sits above the keyboard or the navigation bar.
 */
@Composable
fun ComposerPill(
    text: String,
    onTextChange: (String) -> Unit,
    onEmoji: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    modifier: Modifier = Modifier,
    replyCard: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    action: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA).semantics { disabled() })
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(start = 8.dp, end = 8.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(Modifier.weight(1f)) {
            if (replyCard != null) {
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(ReplyCardRadius, ReplyCardRadius, SquaredRadius, SquaredRadius),
                    color = colors.surfaceContainerHighest
                ) { replyCard() }
            }
            val top = if (replyCard != null) SquaredRadius else PillRadius
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(top, top, PillRadius, PillRadius),
                color = colors.surfaceContainerHigh,
                shadowElevation = PillElevation
            ) {
                Row(
                    Modifier.heightIn(min = PillMinHeight).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(onClick = onEmoji, modifier = Modifier.padding(vertical = 4.dp), enabled = enabled) {
                        Icon(ZapIcons.Mood.painter(), stringResource(R.string.zap_emoji))
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        enabled = enabled,
                        modifier = Modifier.weight(1f).padding(vertical = 16.dp).testTag(COMPOSER_FIELD_TAG),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        minLines = 1,
                        maxLines = MAX_LINES,
                        cursorBrush = SolidColor(colors.primary),
                        decorationBox = { field ->
                            Box {
                                if (text.isEmpty()) {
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
                    if (text.isEmpty()) {
                        IconButton(
                            onClick = onAttach,
                            modifier = Modifier.padding(vertical = 4.dp),
                            enabled = enabled
                        ) {
                            Icon(
                                ZapIcons.AttachFile.painter(),
                                stringResource(R.string.zap_attach),
                                Modifier.rotate(ATTACH_TILT)
                            )
                        }
                        IconButton(
                            onClick = onCamera,
                            modifier = Modifier.padding(vertical = 4.dp),
                            enabled = enabled
                        ) {
                            Icon(ZapIcons.PhotoCamera.painter(), stringResource(R.string.zap_camera))
                        }
                    }
                }
            }
        }
        action()
    }
}

/**
 * The mic↔send button (DESIGN §6, §7; items 10 and 14): a Cookie4Sided mic while [hasText] is false, morphing to the
 * send button's rounded square when it is true. Send plays Confirm and calls [onSend]; the mic's own gestures come
 * from the caller in [micModifier].
 */
@Composable
fun MorphingActionButton(
    hasText: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    micModifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberZapHaptics()
    val progress by rememberMorphProgress(hasText)
    val morph = remember { Morph(HeroShape.Cookie4.polygon(), SendSquarePolygon) }
    val label = stringResource(if (hasText) R.string.zap_send else R.string.zap_record_voice)
    val gestures =
        if (!enabled) {
            Modifier.alpha(DISABLED_ALPHA).semantics { disabled() }
        } else if (hasText) {
            Modifier.clickable(role = Role.Button) {
                haptics(ZapHaptic.Confirm)
                onSend()
            }
        } else {
            micModifier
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
        Crossfade(hasText, animationSpec = zapEffects(), label = "mic or send") { send ->
            Icon(
                (if (send) ZapIcons.Send else ZapIcons.Mic).painter(filled = true),
                contentDescription = null,
                tint = colors.onPrimary
            )
        }
    }
}
