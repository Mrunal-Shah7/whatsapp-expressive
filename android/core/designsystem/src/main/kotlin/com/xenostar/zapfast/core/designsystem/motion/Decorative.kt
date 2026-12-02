package com.xenostar.zapfast.core.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

private const val FULL_TURN = 360f
private const val BREATH_MILLIS = 2_200
private const val BREATH_SCALE = 1.06f

/** Whether decorative loops may run: motion is on and the screen is at least started (spec 005, "Motion"). */
@Composable
private fun decorativeRunning(): Boolean {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    return !ZapTheme.state.reduceMotion && state.isAtLeast(Lifecycle.State.STARTED)
}

/**
 * A slow rotation in degrees, one turn per [periodMillis] (DESIGN §7: 14–40 s). Read it in `graphicsLayer`. It holds
 * its angle under reduced motion and while the screen is stopped.
 */
@Composable
fun rememberZapRotation(periodMillis: Int): State<Float> {
    val angle = remember { Animatable(0f) }
    val running = decorativeRunning()
    LaunchedEffect(running, periodMillis) {
        while (running) {
            angle.animateTo(angle.value + FULL_TURN, tween(periodMillis, easing = LinearEasing))
            angle.snapTo(angle.value % FULL_TURN)
        }
    }
    return angle.asState()
}

/** Breathing, a scale of 1.00 ↔ 1.06 over 2.2 s each way (DESIGN §7). 1 under reduced motion or when stopped. */
@Composable
fun rememberZapBreathing(): State<Float> {
    val scale = remember { Animatable(1f) }
    val running = decorativeRunning()
    LaunchedEffect(running) {
        if (!running) scale.snapTo(1f)
        while (running) {
            scale.animateTo(BREATH_SCALE, tween(BREATH_MILLIS))
            scale.animateTo(1f, tween(BREATH_MILLIS))
        }
    }
    return scale.asState()
}
