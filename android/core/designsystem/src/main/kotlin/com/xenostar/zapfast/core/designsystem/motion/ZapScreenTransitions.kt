package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

private const val THROUGH_SCALE = 0.92f
private val AxisDistance = 30.dp

/**
 * DESIGN §7's screen changes, for `NavDisplay`'s transition specs: [fadeThrough] between top-level tabs, [forward] and
 * [back] on the shared X axis for sub-screens. `NavDisplay` moves [back] with the predictive back gesture itself.
 */
class ZapScreenTransitions(
    val fadeThrough: () -> ContentTransform,
    val forward: () -> ContentTransform,
    val back: () -> ContentTransform
)

/**
 * The transitions, mirrored in right-to-left: tabs at the default speed, sub-screens at the slow one (DESIGN §7). Under
 * reduced motion the screens just change.
 */
@Composable
fun rememberZapScreenTransitions(): ZapScreenTransitions {
    if (ZapTheme.state.reduceMotion) return remember { ZapScreenTransitions(::cut, ::cut, ::cut) }
    val move = zapSpatial<IntOffset>(ZapSpeed.Slow)
    val fade = zapEffects<Float>(ZapSpeed.Slow)
    val tabScale = zapSpatial<Float>()
    val tabFade = zapEffects<Float>()
    val toEnd = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val distance = with(LocalDensity.current) { AxisDistance.roundToPx() } * toEnd
    return remember(move, fade, tabScale, tabFade, distance) {
        fun axis(from: Int) = (slideInHorizontally(move) { from } + fadeIn(fade)) togetherWith
            (slideOutHorizontally(move) { -from } + fadeOut(fade))
        ZapScreenTransitions(
            fadeThrough = { (fadeIn(tabFade) + scaleIn(tabScale, THROUGH_SCALE)) togetherWith fadeOut(tabFade) },
            forward = { axis(distance) },
            back = { axis(-distance) }
        )
    }
}

private fun cut(): ContentTransform = EnterTransition.None togetherWith ExitTransition.None
