package com.xenostar.zapfast.core.designsystem.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * The haptics of DESIGN §7. A component plays its own state change; a screen plays an outcome once. Android supplies
 * the nearest older feedback on API 31–33 and plays nothing when the phone's touch feedback is off.
 */
enum class ZapHaptic(internal val type: HapticFeedbackType) {
    /** An outcome: sent, linked, copied. */
    Confirm(HapticFeedbackType.Confirm),

    /** Selecting by long press. */
    LongPress(HapticFeedbackType.LongPress),

    /** Crossing a threshold (swipe to reply, swipe actions, pull to refresh). */
    Threshold(HapticFeedbackType.GestureThresholdActivate),

    /** A selection changing, or scrubbing past a step. */
    SegmentTick(HapticFeedbackType.SegmentTick),

    /** A failed action. */
    Reject(HapticFeedbackType.Reject),

    /** A switch or toggle button turned on. */
    ToggleOn(HapticFeedbackType.ToggleOn),

    /** A switch or toggle button turned off. */
    ToggleOff(HapticFeedbackType.ToggleOff)
}

/** Plays a [ZapHaptic]. */
@Composable
fun rememberZapHaptics(): (ZapHaptic) -> Unit {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { { haptic -> feedback.performHapticFeedback(haptic.type) } }
}
