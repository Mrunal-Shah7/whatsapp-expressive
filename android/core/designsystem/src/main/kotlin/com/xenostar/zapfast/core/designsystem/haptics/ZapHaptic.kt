package com.xenostar.zapfast.core.designsystem.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * The five haptics of PRD §10.5. Android supplies the nearest older feedback on API 31–33 and plays nothing when the
 * phone's touch feedback is off.
 */
enum class ZapHaptic(internal val type: HapticFeedbackType) {
    /** Sending. */
    Confirm(HapticFeedbackType.Confirm),

    /** Selecting by long press. */
    LongPress(HapticFeedbackType.LongPress),

    /** Crossing a swipe threshold (swipe to reply, swipe actions). */
    Threshold(HapticFeedbackType.GestureThresholdActivate),

    /** Scrubbing past a step. */
    SegmentTick(HapticFeedbackType.SegmentTick),

    /** A failed action. */
    Reject(HapticFeedbackType.Reject)
}

/** Plays a [ZapHaptic]. */
@Composable
fun rememberZapHaptics(): (ZapHaptic) -> Unit {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { { haptic -> feedback.performHapticFeedback(haptic.type) } }
}
