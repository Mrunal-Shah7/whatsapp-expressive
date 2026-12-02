package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.haptics.RecordingHaptics
import com.xenostar.zapfast.core.designsystem.theme.SchemeSource
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC-15 (spec 005): always 28 bars; dragging seeks with a Segment tick per bar crossed. */
@RunWith(AndroidJUnit4::class)
class WaveformTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun anyNumberOfSamplesMakes28Bars() {
        assertEquals(List(28) { 0f }, resampleTo28(emptyList()))
        val seven = listOf(0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f)
        assertEquals(28, resampleTo28(seven).size)
        assertEquals(0.1f, resampleTo28(seven).first())
        assertEquals(0.7f, resampleTo28(seven).last())
        val exact = List(28) { it / 27f }
        assertEquals(exact, resampleTo28(exact))
        val many = List(500) { if (it == 499) 2f else 0.25f }
        assertEquals(28, resampleTo28(many).size)
        assertEquals(1f, resampleTo28(many).last()) // clamped
        assertEquals(0.25f, resampleTo28(many).first())
    }

    @Test
    fun draggingAcrossSeeksAndTicksPerBar() {
        val haptics = RecordingHaptics()
        val seeks = mutableListOf<Float>()
        rule.setContent {
            ZapTheme(source = SchemeSource.Preview) {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    WaveformSeekBar(List(40) { 0.5f }, 0f, { seeks += it }, "0:00", Modifier.testTag("wave"))
                }
            }
        }
        rule.onNodeWithTag("wave").performTouchInput {
            down(Offset(1f, centerY))
            moveTo(Offset(viewConfiguration.touchSlop + 2f, centerY))
            repeat(STEPS) { moveTo(Offset(width * (it + 1) / STEPS - 1f, centerY)) }
            up()
        }
        rule.waitForIdle()
        assertTrue(seeks.size > 2)
        assertEquals(seeks.sorted(), seeks)
        assertTrue("last ${seeks.last()}", seeks.last() > 0.99f)
        // One tick per bar between where the drag began (past the touch slop) and where it ended.
        fun bar(fraction: Float) = (fraction * WAVEFORM_BARS).toInt().coerceIn(0, WAVEFORM_BARS - 1)
        val crossed = bar(seeks.last()) - bar(seeks.first())
        assertTrue("crossed $crossed", crossed >= WAVEFORM_BARS - 2)
        assertEquals(List(crossed) { HapticFeedbackType.SegmentTick }, haptics.played)
    }

    private companion object {
        const val STEPS = 20
    }
}
