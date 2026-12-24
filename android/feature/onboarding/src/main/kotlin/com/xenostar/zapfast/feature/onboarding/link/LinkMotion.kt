package com.xenostar.zapfast.feature.onboarding.link

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.xenostar.zapfast.core.designsystem.motion.ZapSpeed
import com.xenostar.zapfast.core.designsystem.motion.zapEffects
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import kotlin.math.floor

private const val FULL_TURN = 360f

/**
 * [content] opens from [height], the height of what it takes the place of: it grows and fades in without a bounce, so
 * what is below only moves down (DESIGN §7, change 027). Without a height, or under reduced motion, it is simply there.
 * Only the first height counts: what changes later changes at once.
 */
@Composable
internal fun OpeningFrom(height: Int?, content: @Composable () -> Unit) {
    val from = remember { height }
    val shown = remember { MutableTransitionState(from == null).apply { targetState = true } }
    if (from == null || ZapTheme.state.reduceMotion) {
        content()
    } else {
        AnimatedVisibility(
            shown,
            enter = expandVertically(zapEffects(), expandFrom = Alignment.Top) { from } + fadeIn(zapEffects())
        ) { content() }
    }
}

/** The QR code last seen on screen; null while the user is away. Only [refreshTurn] reads and writes it. */
private class SeenQr(var payload: String? = null)

/**
 * The angle of the refresh icon: one full turn when the QR code on screen is replaced by [payload] (DESIGN §7, change
 * 027). The first code does not turn it, nor one that came while the user was away: on coming back, two frames pass
 * before a code counts as seen.
 */
@Composable
internal fun refreshTurn(payload: String): State<Float> {
    val still = ZapTheme.state.reduceMotion
    val spec = zapEffects<Float>(ZapSpeed.Slow)
    val angle = remember { Animatable(0f) }
    val seen = remember { SeenQr() }
    val current by rememberUpdatedState(payload)
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val here = lifecycle == Lifecycle.State.RESUMED
    LaunchedEffect(here) {
        seen.payload = null
        if (!here) return@LaunchedEffect
        repeat(2) { withFrameNanos { } }
        seen.payload = current
    }
    LaunchedEffect(payload) {
        val before = seen.payload ?: return@LaunchedEffect
        seen.payload = payload
        if (before != payload && !still) {
            angle.animateTo((floor(angle.value / FULL_TURN) + 1) * FULL_TURN, spec)
        }
    }
    val reduced by rememberUpdatedState(still)
    return remember { derivedStateOf { if (reduced) 0f else angle.value % FULL_TURN } }
}
