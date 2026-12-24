package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.haptics.ZapHaptic
import com.xenostar.zapfast.core.designsystem.haptics.rememberZapHaptics
import com.xenostar.zapfast.core.designsystem.icons.painter
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapSpatial
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

private const val DISABLED_ALPHA = 0.38f
private val BarButtonSize = 48.dp
private val TonalButtonSize = 56.dp
private val SmallPressed = 12.dp
private val LargePressed = 16.dp

/**
 * A button's corners between rest and pressed (DESIGN §6): [progress] 0 is [rest], 1 is [pressed]. A null [rest] is
 * full: half of the button's real height, so it stays a pill when large text makes the button taller.
 */
internal class PressShape(private val progress: Float, private val rest: Dp?, private val pressed: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val full = size.minDimension / 2
        val corner = with(density) { lerp(rest?.toPx() ?: full, pressed.toPx(), progress) }.coerceIn(0f, full)
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(corner)))
    }
}

/**
 * 0 → 1 while [source] is pressed, on the fast spring; always 0 under reduced motion. The library's own press shapes
 * run on its default effects spring, so ZapFast animates the corner itself (plan 023).
 */
@Composable
internal fun pressProgress(source: InteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val target = if (pressed && !ZapTheme.state.reduceMotion) 1f else 0f
    val progress by animateFloatAsState(target, zapSpatial(ZapSpeed.Fast), label = "press")
    return progress
}

/**
 * A 48 dp icon button for bars (DESIGN §6). [tint] fades when disabled; [container] is its background and [rest] its
 * corners, a full circle for null.
 */
@Suppress("LongParameterList")
@Composable
fun ZapIconButton(
    icon: ZapIcon,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = LocalContentColor.current,
    container: Color = Color.Transparent,
    iconModifier: Modifier = Modifier,
    rest: Dp? = null,
    filledIcon: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.size(BarButtonSize),
        enabled = enabled,
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = container,
                contentColor = tint,
                disabledContainerColor = container,
                disabledContentColor = tint.copy(alpha = DISABLED_ALPHA)
            ),
        interactionSource = source,
        shape = PressShape(pressProgress(source), rest = rest, pressed = SmallPressed)
    ) {
        Icon(icon.painter(filledIcon), label, iconModifier)
    }
}

/** The 56 dp tonal icon button of title rows (DESIGN §6). */
@Composable
fun ZapTonalIconButton(
    icon: ZapIcon,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val source = remember { MutableInteractionSource() }
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier.size(TonalButtonSize),
        enabled = enabled,
        interactionSource = source,
        shape = PressShape(pressProgress(source), rest = null, pressed = LargePressed)
    ) {
        Icon(icon.painter(), label)
    }
}

/**
 * A sound on and off button: a [ZapIconButton] that plays Toggle on or Toggle off as the sound changes. It stays a
 * plain button to TalkBack, whose [label] says what a tap does.
 */
@Composable
fun ZapSoundButton(
    soundOn: Boolean,
    soundOnIcon: ZapIcon,
    soundOffIcon: ZapIcon,
    label: String,
    onClick: () -> Unit,
    tint: Color
) {
    val haptics = rememberZapHaptics()
    ZapIconButton(
        icon = if (soundOn) soundOnIcon else soundOffIcon,
        label = label,
        onClick = {
            haptics(if (soundOn) ZapHaptic.ToggleOff else ZapHaptic.ToggleOn)
            onClick()
        },
        tint = tint
    )
}

/** DESIGN §6's button heights with their corners; a null [rest] is full. */
enum class ZapButtonSize(internal val height: Dp, internal val rest: Dp?, internal val pressed: Dp) {
    Small(40.dp, null, 12.dp),
    Medium(56.dp, null, 16.dp),
    Primary(64.dp, 32.dp, 16.dp)
}

/** How a [ZapButton] is filled. */
enum class ZapButtonStyle { Filled, Tonal, Text }

/** A text button (DESIGN §6): its corners spring to a squarer shape while pressed. */
@Composable
fun ZapButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ZapButtonSize = ZapButtonSize.Small,
    style: ZapButtonStyle = ZapButtonStyle.Filled,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val shape = PressShape(pressProgress(source), size.rest, size.pressed)
    val sized = modifier.heightIn(min = size.height)
    when (style) {
        ZapButtonStyle.Filled ->
            Button(onClick, sized, enabled = enabled, shape = shape, interactionSource = source, content = content)

        ZapButtonStyle.Tonal ->
            FilledTonalButton(
                onClick,
                sized,
                enabled = enabled,
                shape = shape,
                interactionSource = source,
                content = content
            )

        ZapButtonStyle.Text ->
            TextButton(onClick, sized, enabled = enabled, shape = shape, interactionSource = source, content = content)
    }
}
