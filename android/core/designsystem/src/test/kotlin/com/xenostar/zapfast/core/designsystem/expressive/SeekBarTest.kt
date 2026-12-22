package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.haptics.RecordingHaptics
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val BAR = "bar"

/** AC-8 (spec 023): dragging the seek bar ticks at each twentieth of the video; a tap does not. */
@RunWith(AndroidJUnit4::class)
class SeekBarTest {
    @get:Rule
    val rule = createComposeRule()

    private val haptics = RecordingHaptics()

    private fun show() = rule.setContent {
        ZapTheme(source = SchemeSource.Preview) {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                ZapWavySeekBar(0L, 100_000L, "0:00", {}, {}, Modifier.width(300.dp).testTag(BAR))
            }
        }
    }

    private fun TouchInjectionScope.at(share: Float) = Offset(width * share, centerY)

    @Test
    fun aDragTicksAtEachTwentiethCrossed() {
        show()
        rule.onNodeWithTag(BAR).performTouchInput {
            down(at(0.51f))
            // The drag starts past the touch slop, at 0.57; then three twentieths are crossed: 0.60, 0.65 and 0.70.
            for (share in listOf(0.54f, 0.58f, 0.63f, 0.68f, 0.73f)) moveTo(at(share))
            up()
        }
        rule.waitForIdle()
        assertEquals(List(3) { HapticFeedbackType.SegmentTick }, haptics.played)
    }

    @Test
    fun aTapIsSilent() {
        show()
        rule.onNodeWithTag(BAR).performClick()
        rule.waitForIdle()
        assertEquals(emptyList<HapticFeedbackType>(), haptics.played)
    }
}
