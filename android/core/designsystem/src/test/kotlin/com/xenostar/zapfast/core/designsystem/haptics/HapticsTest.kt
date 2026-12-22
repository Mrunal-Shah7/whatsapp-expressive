package com.xenostar.zapfast.core.designsystem.haptics

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records the haptics a test requests, in place of the platform's. */
class RecordingHaptics : HapticFeedback {
    val played = mutableListOf<HapticFeedbackType>()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        played += hapticFeedbackType
    }
}

/** AC-8 (spec 005), DESIGN §7 (spec 023): each named haptic requests its Android feedback type. */
@RunWith(AndroidJUnit4::class)
class HapticsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun eachHapticRequestsItsType() {
        val recorder = RecordingHaptics()
        rule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recorder) {
                val play = rememberZapHaptics()
                ZapHaptic.entries.forEach(play)
            }
        }
        rule.waitForIdle()
        assertEquals(
            listOf(
                HapticFeedbackType.Confirm,
                HapticFeedbackType.LongPress,
                HapticFeedbackType.GestureThresholdActivate,
                HapticFeedbackType.SegmentTick,
                HapticFeedbackType.Reject,
                HapticFeedbackType.ToggleOn,
                HapticFeedbackType.ToggleOff
            ),
            recorder.played
        )
    }
}
