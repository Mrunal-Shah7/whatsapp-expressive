package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.Morph
import com.xenostar.zapfast.core.designsystem.R
import com.xenostar.zapfast.core.designsystem.expressive.pressProgress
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

/** A disabled control, as Material draws one (change 016: the composer before sending exists). */
private const val DISABLED_ALPHA = 0.38f

/** The send button while a finger is on it (DESIGN §7). */
private const val PRESSED_SCALE = 0.92f
private val ActionSize = 56.dp

/**
 * The mic↔send button (DESIGN §6, §7; items 10 and 14): a Cookie4Sided mic while [hasText] is false, morphing to the
 * send button's rounded square when it is true ([ComposerPill] ticks when typing turns it). A tap on send calls
 * [onSend], whose answer it plays: Confirm for true, Reject for false (refused at once), nothing for null (nothing to
 * send; change 025); the mic's own gestures come from the caller in [micModifier]. [editing] shows the save check in
 * the send shape (change 018), taken only with text. With [micAvailable] false the mic takes nothing and reads as
 * unavailable. With text and [enabled] false, send takes nothing and is drawn faded. Send and save shrink to 92 %
 * while a finger is on them (change 025).
 */
@Composable
fun MorphingActionButton(
    hasText: Boolean,
    onSend: () -> Boolean?,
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
    val label = stringResource(actionLabel(hasText, editing))
    val unavailable = stringResource(R.string.zap_unavailable)
    val takesClick = sendShape && enabled && hasText
    // Only the click has the source, so the mic and a switched-off button stay at rest.
    val source = remember { MutableInteractionSource() }
    val press = pressProgress(source)
    // Outside the scale, so a finger on the button's edge stays on it as it shrinks.
    val click =
        if (takesClick) {
            Modifier.clickable(source, indication = null, role = Role.Button) {
                when (onSend()) {
                    true -> haptics(ZapHaptic.Confirm)
                    false -> haptics(ZapHaptic.Reject)
                    null -> Unit
                }
            }
        } else {
            Modifier
        }
    val gestures =
        when {
            takesClick -> Modifier.indication(source, LocalIndication.current)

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
            }.then(click)
            .graphicsLayer {
                val scale = lerp(1f, PRESSED_SCALE, press)
                scaleX = scale
                scaleY = scale
            }.clip(MorphShape(morph, progress))
            .background(colors.primary)
            .then(gestures),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(
            actionIcon(hasText, editing),
            animationSpec = zapEffects(ZapSpeed.Fast),
            label = "mic, send or save"
        ) { shown ->
            Icon(shown.painter(filled = true), contentDescription = null, tint = colors.onPrimary)
        }
    }
}

private fun actionLabel(hasText: Boolean, editing: Boolean): Int = when {
    editing -> R.string.zap_save_edit
    hasText -> R.string.zap_send
    else -> R.string.zap_record_voice
}

private fun actionIcon(hasText: Boolean, editing: Boolean): ZapIcon = when {
    editing -> ZapIcons.Check
    hasText -> ZapIcons.Send
    else -> ZapIcons.Mic
}
